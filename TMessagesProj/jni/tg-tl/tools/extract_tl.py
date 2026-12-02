#!/usr/bin/env python3
"""Derives the TL constructor schema of this client (layer in TLRPC.LAYER) from the Java TL classes.

The repository carries no api.tl, but every constructor class spells its wire format twice:
readParams() and serializeToStream(). This tool extracts both, requires them to agree, and writes
schema/layer.tl. A class whose methods contain anything it cannot read with certainty, or whose
read and write halves disagree, is written as a manual (M) entry with the reason: never guessed.

usage: extract_tl.py TGNET_DIR OUT.tl [REPORT.txt]
"""
import re, sys, pathlib, collections

PRIM_READ = {'readInt32': 'int', 'readInt64': 'long', 'readString': 'string', 'readByteArray': 'bytes',
             'readBool': 'bool', 'readDouble': 'double'}
PRIM_WRITE = {'writeInt32': 'int', 'writeInt64': 'long', 'writeString': 'string', 'writeByteArray': 'bytes',
              'writeBool': 'bool', 'writeDouble': 'double'}
VEC_READ = {'deserializeInt': 'vec(int)', 'deserializeLong': 'vec(long)', 'deserializeString': 'vec(string)'}
VEC_WRITE = {'serializeInt': 'vec(int)', 'serializeLong': 'vec(long)', 'serializeString': 'vec(string)'}


def strip_comments(s):
    out, i, n = [], 0, len(s)
    while i < n:
        c = s[i]
        if c == '"':
            j = i + 1
            while s[j] != '"':
                j += 2 if s[j] == '\\' else 1
            out.append(s[i:j + 1]); i = j + 1
        elif c == "'":
            j = i + 1
            while s[j] != "'":
                j += 2 if s[j] == '\\' else 1
            out.append(s[i:j + 1]); i = j + 1
        elif s.startswith('//', i):
            while i < n and s[i] != '\n': i += 1
        elif s.startswith('/*', i):
            i = s.index('*/', i) + 2
        else:
            out.append(c); i += 1
    return ''.join(out)


def match_brace(s, i):
    """s[i] == '{' -> index after the matching '}' (strings already free of braces that matter)."""
    d = 0
    n = len(s)
    while i < n:
        c = s[i]
        if c == '"':
            i += 1
            while s[i] != '"': i += 2 if s[i] == '\\' else 1
        elif c == "'":
            i += 1
            while s[i] != "'": i += 2 if s[i] == '\\' else 1
        elif c == '{': d += 1
        elif c == '}':
            d -= 1
            if d == 0: return i + 1
        i += 1
    raise ValueError('unbalanced')


CLASS_RE = re.compile(r'(?:public\s+|private\s+|protected\s+)?(?:static\s+)?(?:final\s+)?(?:abstract\s+)?class\s+(\w+)(?:<[^>{]*>)?(?:\s+extends\s+([\w.<>, ?]+?))?(?:\s+implements\s+[\w.<>, ?]+?)?\s*\{')


class Cls:
    def __init__(self, qname, parent_raw, body, ns, file):
        self.qname, self.parent_raw, self.body, self.ns, self.file = qname, parent_raw, body, ns, file
        self.ctor = None
        self.read = self.write = None


def parse_file(path, ns_root):
    src = strip_comments(path.read_text())
    classes = []

    def walk(text, prefix, base_off):
        pos = 0
        while True:
            m = CLASS_RE.search(text, pos)
            if not m: return
            end = match_brace(text, m.end() - 1)
            name = m.group(1)
            q = f'{prefix}.{name}' if prefix else name
            body = text[m.end():end - 1]
            c = Cls(q, (m.group(2) or '').strip(), body, ns_root, path.name)
            classes.append(c)
            # nested classes
            walk(body, q, 0)
            pos = end

    walk(src, '', 0)
    return classes


def method_body(body, name):
    best = None
    for m in re.finditer(r'void\s+' + name + r'\s*\([^)]*\)\s*(?:throws[^{]*)?\{', body):
        text = body[m.end():match_brace(body, m.end() - 1) - 1]
        score = text.count('stream.') + text.count('Vector.')
        if best is None or score > best[0]:
            best = (score, text)
    return None if best is None else best[1]


def statements(text):
    """Yield ('stmt', text) / ('open', header) / ('close', '') in source order."""
    i, n, cur = 0, len(text), []
    while i < n:
        c = text[i]
        if c == '"' or c == "'":
            j = i + 1
            while text[j] != c: j += 2 if text[j] == '\\' else 1
            cur.append(text[i:j + 1]); i = j + 1; continue
        if c == ';':
            s = ''.join(cur).strip()
            if s: yield ('stmt', ' '.join(s.split()))
            cur = []
        elif c == '{':
            yield ('open', ' '.join(''.join(cur).split())); cur = []
        elif c == '}':
            s = ''.join(cur).strip()
            if s: yield ('stmt', ' '.join(s.split()))
            cur = []
            yield ('close', '')
        else:
            cur.append(c)
        i += 1


FLAGCOND = re.compile(r'^(?:if|else if)\s*\(\s*hasFlag\(\s*(\w+)\s*,\s*(?:FLAG_(\d+)|(\d+))\s*\)\s*\)$')
FLAGCOND2 = re.compile(r'^if\s*\(\s*\(\s*(\w+)\s*&\s*(?:\(?\s*1\s*<<\s*(\d+)\s*\)?|(\d+))\s*\)\s*!=\s*0\s*\)$')
LHS = r'(?:(?:final\s+)?[\w.<>\[\]]+\s+)?([\w.]+)'


def cond_of(header):
    m = FLAGCOND.match(header) or FLAGCOND2.match(header)
    if not m: return None
    bit = int(m.group(2) or m.group(3))
    if m.group(3) is not None and m.group(2) is None:
        bit = bit.bit_length() - 1  # numeric mask like hasFlag(flags, 4)
    return f'{m.group(1)}.{bit}'


def ns_of(ref, default_ns):
    """'TL_stars.StarGift' / 'TLRPC.Peer' / 'Peer' -> qualified object type name."""
    ref = ref.strip()
    if '.' in ref: return ref
    return f'{default_ns}.{ref}'


def read_ops(body, default_ns):
    """-> (ops, reason). ops: list of (cond, name, type) ; flags words as (None, name, '#')."""
    text = method_body(body, 'readParams')
    if text is None: return None, 'no readParams'
    ops, stack, reason = [], [], None
    for kind, s in statements(text):
        if kind == 'open':
            c = cond_of(s)
            stack.append(c if c else ('other', s))
            continue
        if kind == 'close':
            if stack: stack.pop()
            continue
        if not re.search(r'\bstream\b|\bVector\.', s):
            m = re.fullmatch(LHS + r'\s*=\s*hasFlag\(\s*(\w+)\s*,\s*(?:FLAG_(\d+)|(\d+))\s*\)', s)
            if m:
                bit = int(m.group(3) or m.group(4))
                if m.group(4) is not None and m.group(3) is None: bit = bit.bit_length() - 1
                ops.append((None, m.group(1).replace('.', '_'), f'flag({m.group(2)}.{bit})'))
            continue
        conds = [x for x in stack if isinstance(x, str)]
        others = [x for x in stack if not isinstance(x, str)]
        if others:
            reason = reason or 'stream read inside non-flag block: ' + others[-1][1][:60]; continue
        if len(conds) > 1:
            reason = reason or 'nested flag conditions'; continue
        cond = conds[0] if conds else None
        m = re.fullmatch(LHS + r'\s*=\s*(.*)', s)
        if not m:
            reason = reason or 'unparsed read: ' + s[:70]; continue
        name, rhs = m.group(1).replace('.', '_'), m.group(2)
        mm = re.fullmatch(r'stream\.(\w+)\(exception\)', rhs)
        if mm and mm.group(1) in PRIM_READ:
            t = PRIM_READ[mm.group(1)]
            if cond is None and re.fullmatch(r'flags\d*', name) and t == 'int':
                ops.append((None, name, '#'))
            else:
                ops.append((cond, name, t))
            continue
        mm = re.fullmatch(r'([\w.]+)\.TLdeserialize\(stream,\s*stream\.readInt32\(exception\),\s*exception\)', rhs)
        if mm:
            ops.append((cond, name, 'obj(' + ns_of(mm.group(1), default_ns) + ')')); continue
        mm = re.fullmatch(r'([\w.]+)\.TLdeserialize\(stream,\s*exception\)', rhs)
        if mm:
            ops.append((cond, name, 'obj(' + ns_of(mm.group(1), default_ns) + ')')); continue
        mm = re.fullmatch(r'Vector\.(deserializeInt|deserializeLong|deserializeString)\(stream,\s*exception\)', rhs)
        if mm:
            ops.append((cond, name, VEC_READ[mm.group(1)])); continue
        mm = re.fullmatch(r'Vector\.deserialize\(stream,\s*([\w.]+)::TLdeserialize,\s*exception\)', rhs)
        if mm:
            ops.append((cond, name, 'vec(obj(' + ns_of(mm.group(1), default_ns) + '))')); continue
        reason = reason or 'unrecognised read: ' + s[:70]
    return ops, reason


def write_sig(body):
    """(cond, name, kind) sequence of the serializer, for the read/write agreement check."""
    text = method_body(body, 'serializeToStream')
    if text is None: return None
    sig, stack, seen_ctor = [], [], False
    for kind, s in statements(text):
        if kind == 'open':
            stack.append(cond_of(s) or '~'); continue
        if kind == 'close':
            if stack: stack.pop()
            continue
        flagc = [x for x in stack if x != '~']
        cond = flagc[0] if len(flagc) == 1 else ('?' if len(flagc) > 1 else ('~' if stack else None))
        m = re.fullmatch(r'stream\.writeInt32\(constructor\)', s)
        if m: continue
        m = re.fullmatch(r'stream\.(\w+)\((.*)\)', s)
        if m and m.group(1) in PRIM_WRITE:
            nm = m.group(2).replace('.', '_') if re.fullmatch(r'[\w.]+', m.group(2)) else '?'
            if m.group(2) == 'constructor': continue
            k = PRIM_WRITE[m.group(1)]
            if cond is None and re.fullmatch(r'flags\d*', nm) and k == 'int': k = '#'
            sig.append((cond, nm, k)); continue
        m = re.fullmatch(r'(?:\([\w.]+\)\s*)?\(?([\w.]+)\)?\.serializeToStream\(stream\)', s)
        if m: sig.append((cond, m.group(1).replace('.', '_'), 'obj')); continue
        m = re.fullmatch(r'Vector\.(serializeInt|serializeLong|serializeString)\(stream,\s*([\w.]+)\)', s)
        if m: sig.append((cond, m.group(2).replace('.', '_'), VEC_WRITE[m.group(1)])); continue
        m = re.fullmatch(r'Vector\.serialize\(stream,\s*(.+)\)', s)
        if m: sig.append((cond, 'v', 'vec(obj)')); continue
        if re.fullmatch(r'writeAttachPath\(stream\)', s): continue  # local-only trailer, not TL wire format
        if re.search(r'\bstream\b|\bVector\.', s): sig.append((cond, s[:50], '??'))
    return sig


# Classes whose read and write halves differ for a reason that is not the wire format, checked by hand.
# The read half is then the schema. Each entry says why.
READ_IS_WIRE = {
    # serializeToStream() has an early `isAndroidTestEnvironment()` branch writing flags + until_date
    # (exactly what readParams reads) before the normal path that normalises derived flag bits.
    'TLRPC.TL_chatBannedRights',
}


def coarse(k):
    return 'obj' if k.startswith('obj') else ('vec(obj)' if k.startswith('vec(obj') else k)


def main():
    root = pathlib.Path(sys.argv[1]); out = pathlib.Path(sys.argv[2])
    files = [(root / 'TLRPC.java', 'TLRPC')] + [(p, p.stem) for p in sorted((root / 'tl').glob('*.java'))]
    files += [(p, p.stem) for p in sorted((root / 'tl' / 'legacy').glob('*.java'))]
    allc = {}
    for path, ns in files:
        for c in parse_file(path, ns):
            # qualified key: file namespace for TLRPC-style files
            top = c.qname.split('.')[0]
            c.key = c.qname if (ns == 'TLRPC' or top == ns) else f'{ns}.{c.qname}'
            if ns == 'TLRPC': c.key = f'TLRPC.{c.qname}' if not c.qname.startswith('TLRPC') else c.qname
            c.dns = ns if ns == 'TLRPC' else (c.qname.split('.')[0] if '.' in c.qname or c.qname.startswith('TL_') else ns)
            allc[c.key] = c
    # only a class's own body counts for ctor/methods: cut the bodies of its direct nested classes out
    def own_body(c):
        b = c.body
        for o in allc.values():
            if o is not c and o.qname.startswith(c.qname + '.') and o.qname.count('.') == c.qname.count('.') + 1:
                b = b.replace(o.body, '')
        return b
    for c in allc.values():
        c.own = own_body(c)
        m = re.search(r'static\s+final\s+int\s+constructor\s*=\s*(-?(?:0x[0-9A-Fa-f]+|\d+))\s*;', c.own)
        if m: c.ctor = int(m.group(1), 0) & 0xFFFFFFFF
    simple = {}
    for c in allc.values(): simple.setdefault(c.qname.split('.')[-1], []).append(c)

    def resolve_parent(c):
        p = c.parent_raw.split('<')[0].strip()
        if not p: return None
        if p in allc: return allc[p]
        for pre in (f'TLRPC.{p}', f'{c.file[:-5]}.{p}', f'{c.qname.split(".")[0]}.{p}'):
            if pre in allc: return allc[pre]
        if p.startswith('TLRPC.') and p in allc: return allc[p]
        cands = simple.get(p.split('.')[-1], [])
        return cands[0] if len(cands) == 1 else None

    entries, stats = [], collections.Counter()
    manual = []
    for c in allc.values():
        c.parent = resolve_parent(c)
    def type_of(c):
        cur, seen = c, 0
        while cur.parent is not None and cur.parent.ctor is not None or (cur.parent is not None and cur.parent.qname.split('.')[-1].startswith('TL_')):
            cur = cur.parent; seen += 1
            if seen > 20: break
        return cur.parent.key if cur.parent is not None else (cur.parent_raw or '?')
    for c in allc.values():
        if c.ctor is None or not c.qname.split('.')[-1].startswith(('TL_', 'tl_')) and 'serializeToStream' not in c.own:
            continue
        # follow inheritance for methods
        cur, ro, ws = c, None, None
        while cur is not None:
            if ro is None and method_body(cur.own, 'readParams') is not None:
                ro = cur
            if ws is None and method_body(cur.own, 'serializeToStream') is not None:
                ws = cur
            if ro and ws: break
            cur = cur.parent
        if ro is None:
            wsig0 = write_sig(ws.own) if ws is not None else []
            if not wsig0:
                entries.append((c, []))            # constructor without fields
            else:
                stats['write-only (requests)'] += 1  # never deserialized by this client
            continue
        ops, reason = read_ops(ro.own, ro.dns)
        if reason:
            manual.append((c, reason)); continue
        if ws is None:
            manual.append((c, 'no serializeToStream in hierarchy')); continue
        wsig = write_sig(ws.own)
        # compare wire ops (flag-bool fields carry no data)
        rsig = [(cd, n, coarse(t)) for cd, n, t in ops if not t.startswith('flag(')]
        wsig2 = [(cd, n, coarse(t)) for cd, n, t in wsig]
        def same(a, b):
            return len(a) == len(b) and all(t1 == t2 and (c1 == c2 or c2 == '~' or c1 is None and c2 is None) for (c1, _, t1), (c2, _, t2) in zip(a, b))
        if c.key not in READ_IS_WIRE and not same(rsig, wsig2):
            # tolerate differing field names but report type/cond disagreement as manual
            manual.append((c, 'read/write disagree'))
            continue
        entries.append((c, ops))
    # an id shared with a manual class is ambiguous: never decode it by guesswork
    manual_ids = {c.ctor for c, _ in manual if c.ctor is not None}
    clash = [(c, ops) for c, ops in entries if c.ctor in manual_ids]
    for c, ops in clash:
        manual.append((c, 'ambiguous: another class with this constructor id is manual'))
    entries = [(c, ops) for c, ops in entries if c.ctor not in manual_ids]
    # types: a constructor's boxed type = nearest ancestor that is not itself a constructor class
    lines = ['# generated by tools/extract_tl.py -- do not edit', f'# classes: {len(allc)}']
    seen_ids = collections.defaultdict(list)
    for c, ops in entries:
        top = c
        while top.parent is not None and top.parent.ctor is not None:
            top = top.parent
        ty = top.parent.key if top.parent is not None else top.parent_raw
        seen_ids[c.ctor].append((c, ops, ty))
    for ctor in sorted(seen_ids):
        grp = seen_ids[ctor]
        # same wire format in several classes: keep the first, list the others as aliases
        c, ops, ty = grp[0]
        body = ' '.join(f'{n}:{t}' if cd is None else f'{n}:{cd}?{t}' for cd, n, t in ops)
        lines.append(f'C {ctor:08x} {c.key} {ty} {body}'.rstrip())
        for c2, ops2, ty2 in grp[1:]:
            b2 = ' '.join(f'{n}:{t}' if cd is None else f'{n}:{cd}?{t}' for cd, n, t in ops2)
            if b2 != body or ty2 != ty:
                lines.append(f'X {ctor:08x} {c2.key} {ty2} {b2}'.rstrip())  # conflicting redefinition
            else:
                lines.append(f'A {ctor:08x} {c2.key}')
    for c, why in sorted(manual, key=lambda x: x[0].key):
        if c.ctor is not None:
            lines.append(f'M {c.ctor:08x} {c.key} {why}')
    out.write_text('\n'.join(lines) + '\n')
    rep = collections.Counter(w.split(':')[0] for _, w in manual)
    msg = [f'constructors extracted: {len(entries)}', f'write-only (requests, not decoded): {stats["write-only (requests)"]}', f'manual: {len(manual)}'] + [f'  {k}: {v}' for k, v in rep.most_common()]
    print('\n'.join(msg))
    if len(sys.argv) > 3:
        pathlib.Path(sys.argv[3]).write_text('\n'.join(msg) + '\n\n' + '\n'.join(f'{c.key}: {w}' for c, w in manual) + '\n')


main()
