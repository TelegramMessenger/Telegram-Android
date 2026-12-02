#!/usr/bin/env python3
"""Regenerates src/schema.sql from git history's former Java createTables, or checks it.

Usage: extract_schema.py JAVA_FILE [--check]   (JAVA_FILE: a MessagesStorage.java that still has createTables)
Every executeFast() call in the method must be a plain string literal followed by .stepThis().dispose(),
except the trailing PRAGMA user_version, which Rust issues itself.
"""
import re, sys, pathlib

java = pathlib.Path(sys.argv[1]).read_text().split('\n')
start = next(i for i, l in enumerate(java) if 'public static void createTables(SQLiteDatabase database)' in l)
end = next(i for i in range(start, len(java)) if java[i] == '    }')
body = java[start + 1:end]
calls = [l for l in body if 'executeFast(' in l]
lits, other = [], []
for l in calls:
    m = re.fullmatch(r'\s*database\.executeFast\("([^"]*)"\)\.stepThis\(\)\.dispose\(\);', l)
    (lits if m else other).append(m.group(1) if m else l.strip())
assert len(other) == 1 and other[0].startswith('database.executeFast("PRAGMA user_version = " +'), other
out = '\n'.join(lits) + '\n'
target = pathlib.Path(__file__).resolve().parent.parent / 'src' / 'schema.sql'
if '--check' in sys.argv:
    sys.exit(0 if target.read_text() == out else 'schema.sql differs from the Java source')
target.write_text(out)
print(len(lits), 'statements')
