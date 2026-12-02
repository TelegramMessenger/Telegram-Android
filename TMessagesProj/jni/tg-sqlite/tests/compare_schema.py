#!/usr/bin/env python3
"""Builds the reference schema by running the ORIGINAL Java createTables statements (from the pre-change
MessagesStorage.java, extracted independently with its own regex) and diffs sqlite_master + user_version
against the database the Rust implementation created."""
import re, sqlite3, sys

java_file, rust_db, version = sys.argv[1], sys.argv[2], int(sys.argv[3])
src = open(java_file).read()
body = src[src.index('public static void createTables(SQLiteDatabase database)'):]
body = body[:body.index('\n    }\n')]
stmts = re.findall(r'executeFast\("((?:[^"\\]|\\.)*)"\)', body)
stmts = [s for s in stmts]  # includes everything literal; the PRAGMA is concatenated so it is not matched
ref = sqlite3.connect(':memory:')
for s in stmts:
    ref.execute(s)
ref.execute(f'PRAGMA user_version = {version}')

def dump(c):
    rows = c.execute("SELECT type,name,tbl_name,sql FROM sqlite_master ORDER BY type,name").fetchall()
    return rows, c.execute('PRAGMA user_version').fetchone()[0], c.execute('SELECT * FROM params').fetchall()

got = dump(sqlite3.connect(rust_db)); want = dump(ref)
print(f'objects: reference={len(want[0])} rust={len(got[0])}')
if got != want:
    for g, w in zip(got[0], want[0]):
        if g != w: print('DIFF\n ', g, '\n ', w)
    sys.exit('schema mismatch')
print('schema identical (sqlite_master, user_version, params seed row)')
