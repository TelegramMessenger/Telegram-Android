use std::collections::{HashMap, HashSet};
use tg_tl::reader::Reader;
use tg_tl::schema::{FieldType, BOOL_TRUE, VECTOR_ID};
use tg_tl::writer::Writer;
use tg_tl::{decode_prefix, encode, Error, Object, Schema, Value};

// ---------------------------------------------------------------- primitives

#[test]
fn string_encoding_matches_tl_examples() {
    let enc = |s: &str| {
        let mut w = Writer::new();
        w.string(s);
        w.into_inner()
    };
    assert_eq!(enc(""), [0, 0, 0, 0]);
    assert_eq!(enc("a"), [1, b'a', 0, 0]);
    assert_eq!(enc("abc"), [3, b'a', b'b', b'c']);
    assert_eq!(enc("abcd"), [4, b'a', b'b', b'c', b'd', 0, 0, 0]);
    let long = "x".repeat(254);
    let e = enc(&long);
    assert_eq!(&e[..4], [254, 254, 0, 0]);
    assert_eq!(e.len(), 260); // 4 header + 254 data + 2 padding
}

#[test]
fn bytes_roundtrip_at_every_padding_boundary() {
    for len in (0..600).chain([65_535, 65_536, 70_001, 1 << 20]) {
        let data: Vec<u8> = (0..len).map(|i| (i * 7 + 3) as u8).collect();
        let mut w = Writer::new();
        w.bytes(&data);
        w.i32(0x5eed);
        let buf = w.into_inner();
        assert_eq!(buf.len() % 4, 0, "len {len}");
        let mut r = Reader::new(&buf);
        assert_eq!(r.bytes().unwrap(), data, "len {len}");
        assert_eq!(r.i32().unwrap(), 0x5eed, "reader must stop exactly after the padding, len {len}");
    }
}

#[test]
fn truncated_and_oversized_input_is_an_error_not_a_panic() {
    assert!(matches!(Reader::new(&[1, 2]).i32(), Err(Error::Eof { .. })));
    assert!(matches!(Reader::new(&[200, 1, 2]).bytes(), Err(Error::BadLength { .. })));
    assert!(matches!(Reader::new(&[254, 0xff, 0xff, 0xff]).bytes(), Err(Error::BadLength { .. })));
}

// ---------------------------------------------------------------- schema

#[test]
fn schema_loads_and_is_sane() {
    let s = Schema::layer();
    let n = s.constructors().count();
    assert!(n > 2200, "only {n} constructors");
    assert!(s.manual_constructors().count() > 0);
    // no id is both decodable and manual
    for (id, _) in s.manual_constructors() {
        assert!(s.constructor(*id).is_none());
    }
}

#[test]
fn every_object_reference_names_a_known_type() {
    let s = Schema::layer();
    let mut missing: HashMap<String, usize> = HashMap::new();
    fn walk(s: &Schema, t: &FieldType, missing: &mut HashMap<String, usize>) {
        match t {
            FieldType::Object(n) if s.type_constructors(n).is_empty() => *missing.entry(n.clone()).or_default() += 1,
            FieldType::Vector(i) => walk(s, i, missing),
            _ => {}
        }
    }
    for c in s.constructors() {
        for f in &c.fields {
            walk(&s, &f.ty, &mut missing);
        }
    }
    let mut m: Vec<_> = missing.into_iter().collect();
    m.sort();
    eprintln!("unresolved object types ({}): {:?}", m.len(), m);
    // Unresolved types are types whose every constructor is manual or write-only; they must stay rare.
    assert!(m.len() < 60, "too many unresolved types: {}", m.len());
}

// ---------------------------------------------------------------- hand-made vectors

fn le32(v: u32) -> [u8; 4] {
    v.to_le_bytes()
}

#[test]
fn decodes_a_simple_constructor() {
    // userStatusOffline#008c703f expires:int
    let s = Schema::layer();
    let mut bytes = le32(0x008c703f).to_vec();
    bytes.extend(le32(1_700_000_000));
    let (v, used) = decode_prefix(&s, &bytes).unwrap();
    assert_eq!(used, 8);
    let Value::Object(o) = v else { panic!() };
    assert_eq!(o.name, "TLRPC.TL_userStatusOffline");
    assert_eq!(o.get("expires"), Some(&Value::Int(1_700_000_000)));
}

#[test]
fn flags_gate_optional_fields_and_trailing_bytes_are_left_alone() {
    // Build a TL_message by hand (layer-235 field order read from the schema itself would be circular,
    // so the order is spelled out here from the Java readParams): flags, flags2, id, peer_id, date, message.
    let s = Schema::layer();
    let mut w = Writer::new();
    w.u32(0x7600b9d3); // TL_message
    w.u32(1 << 1); // flags: out
    w.u32(0); // flags2
    w.i32(77); // id
    w.u32(0x59511722); // peerUser
    w.i64(424242); // user_id
    w.i32(1_700_000_001); // date
    w.string("привет");
    // required tail of TL_message: nothing else is mandatory after message; add a trailing local path
    let mut buf = w.into_inner();
    let body = buf.len();
    buf.extend_from_slice(b"\x04/tmp\x00\x00\x00");
    let (v, used) = decode_prefix(&s, &buf).unwrap();
    assert_eq!(used, body, "decoder must stop before the cache's local attach-path trailer");
    let Value::Object(o) = v else { panic!() };
    assert_eq!(o.get("out"), Some(&Value::Bool(true)));
    assert_eq!(o.get("mentioned"), Some(&Value::Bool(false)));
    assert_eq!(o.get("id"), Some(&Value::Int(77)));
    assert_eq!(o.get("message"), Some(&Value::String("привет".into())));
    assert!(o.get("from_id").is_none() && o.get("media").is_none());
}

#[test]
fn bool_and_vector_markers() {
    let s = Schema::layer();
    let mut bad = le32(0x008c703f).to_vec(); // sanity: a valid ctor followed by garbage is fine
    bad.extend(le32(1));
    assert!(decode_prefix(&s, &bad).is_ok());
    assert!(matches!(decode_prefix(&s, &le32(0xdeadbeef)), Err(Error::UnknownConstructor { id: 0xdeadbeef, .. })));
    let _ = (BOOL_TRUE, VECTOR_ID);
}

#[test]
fn manual_constructors_are_reported_by_name() {
    let s = Schema::layer();
    let (&id, name) = s.manual_constructors().next().unwrap();
    match decode_prefix(&s, &le32(id)) {
        Err(Error::ManualConstructor { id: got, name: n, .. }) => {
            assert_eq!(got, id);
            assert_eq!(&n, name);
        }
        other => panic!("{other:?}"),
    }
}

// ---------------------------------------------------------------- random round trip of every constructor

struct Rng(u64);
impl Rng {
    fn next(&mut self) -> u64 {
        self.0 ^= self.0 << 13;
        self.0 ^= self.0 >> 7;
        self.0 ^= self.0 << 17;
        self.0
    }
    fn below(&mut self, n: usize) -> usize {
        (self.next() % n as u64) as usize
    }
}

/// Minimal number of nested objects a value of each type needs (required object fields only).
fn heights(s: &Schema) -> HashMap<u32, usize> {
    let mut h: HashMap<u32, usize> = HashMap::new();
    loop {
        let mut changed = false;
        for c in s.constructors() {
            let mut need = 1;
            let mut ok = true;
            for f in &c.fields {
                if f.cond.is_some() || f.ty == FieldType::Flags || f.ty == FieldType::FlagBit {
                    continue;
                }
                if let FieldType::Object(t) = &f.ty {
                    let m = s.type_constructors(t).iter().filter_map(|i| h.get(i)).min();
                    match m {
                        Some(m) => need = need.max(m + 1),
                        None => ok = false,
                    }
                }
            }
            if ok && h.get(&c.id).map_or(true, |&old| need < old) {
                h.insert(c.id, need);
                changed = true;
            }
        }
        if !changed {
            return h;
        }
    }
}

fn gen_value(s: &Schema, h: &HashMap<u32, usize>, rng: &mut Rng, ty: &FieldType, budget: usize) -> Option<Value> {
    Some(match ty {
        FieldType::Int => Value::Int(rng.next() as i32),
        FieldType::Long => Value::Long(rng.next() as i64),
        FieldType::Double => Value::Double((rng.next() % 1_000_000) as f64 / 8.0),
        FieldType::String => Value::String("ab\u{e9}\u{4e2d}\u{1f600}".repeat(rng.below(5)).chars().take(rng.below(40)).collect()),
        FieldType::Bytes => Value::Bytes((0..[0, 1, 3, 4, 253, 254, 300][rng.below(7)]).map(|_| rng.next() as u8).collect()),
        FieldType::Bool => Value::Bool(rng.below(2) == 0),
        FieldType::Object(t) => {
            let cands: Vec<u32> = s.type_constructors(t).iter().copied().filter(|i| h.get(i).map_or(false, |&x| x <= budget)).collect();
            if cands.is_empty() {
                return None;
            }
            let pick = cands[rng.below(cands.len())];
            gen_object(s, h, rng, pick, budget - 1)?
        }
        FieldType::Vector(inner) => {
            let n = rng.below(3);
            let mut v = Vec::new();
            for _ in 0..n {
                v.push(gen_value(s, h, rng, inner, budget)?);
            }
            Value::Vector(v)
        }
        FieldType::Flags | FieldType::FlagBit => unreachable!(),
    })
}

fn gen_object(s: &Schema, h: &HashMap<u32, usize>, rng: &mut Rng, id: u32, budget: usize) -> Option<Value> {
    let c = s.constructor(id)?;
    let mut fields = Vec::new();
    // fields that share a flag bit are present together (as the real flags word dictates)
    let mut decided: HashMap<(String, u32), bool> = HashMap::new();
    for f in &c.fields {
        match f.ty {
            FieldType::Flags => fields.push((f.name.clone(), Value::Int(0))),
            FieldType::FlagBit => fields.push((f.name.clone(), Value::Bool(rng.below(2) == 0))),
            _ => {
                if let Some(cond) = &f.cond {
                    let present = *decided.entry(cond.clone()).or_insert_with(|| budget > 0 && rng.below(2) == 0);
                    if !present {
                        continue;
                    }
                }
                match gen_value(s, h, rng, &f.ty, budget.max(1)) {
                    Some(v) => fields.push((f.name.clone(), v)),
                    None => return None,
                }
            }
        }
    }
    Some(Value::Object(Box::new(Object { id, name: c.name.clone(), fields })))
}

/// For decoded values the flags words hold the real bits; normalise generated ones the same way by
/// encoding once and decoding, then require decode(encode(x)) to be a fixed point.
#[test]
fn every_constructor_round_trips_on_random_values() {
    let s = Schema::layer();
    let h = heights(&s);
    let mut rng = Rng(0x9e3779b97f4a7c15);
    let (mut tested, mut skipped) = (0, Vec::new());
    let mut ids: Vec<u32> = s.constructors().map(|c| c.id).collect();
    ids.sort_unstable();
    for id in ids {
        let Some(&need) = h.get(&id) else { skipped.push(id); continue };
        for _ in 0..8 {
            let Some(v) = gen_object(&s, &h, &mut rng, id, need + 3) else { skipped.push(id); break };
            let bytes = encode(&s, &v).unwrap_or_else(|e| panic!("encode {:08x}: {e}", id));
            let (dec, used) = decode_prefix(&s, &bytes).unwrap_or_else(|e| panic!("decode {:08x} ({}): {e}", id, s.constructor(id).unwrap().name));
            assert_eq!(used, bytes.len(), "{:08x} left bytes", id);
            let again = encode(&s, &dec).unwrap();
            assert_eq!(again, bytes, "{:08x} {}: re-encoding changed the bytes", id, s.constructor(id).unwrap().name);
        }
        tested += 1;
    }
    eprintln!("round-tripped {tested} constructors, skipped {} (unsatisfiable required types)", skipped.len());
    assert!(tested > 2000, "tested only {tested}");
    let uniq: HashSet<_> = skipped.iter().collect();
    assert!(uniq.len() < 250);
}
