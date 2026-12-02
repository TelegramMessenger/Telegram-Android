#!/usr/bin/env bash
set -Eeuo pipefail
here=$(cd "$(dirname "$0")" && pwd); crate=$(dirname "$here")
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
(cd "$crate" && cargo build --release --features host-test)
mkdir -p "$work/out" "$work/t1" "$work/t2"
(cd "$here/java" && javac -d "$work/out" org/telegram/SQLite/*.java Test.java)
java -cp "$work/out" Test "$crate/target/release/libtg_sqlite.so" "$work/test.db" "$work/t1" "$work/t2"

# schema: Rust createTables vs. the statements of the original Java method (set JAVA_ORIGINAL to the pre-change file)
if [ -n "${JAVA_ORIGINAL:-}" ]; then
  (cd "$here/java" && javac -cp "$work/out" -d "$work/out" SchemaTest.java)
  rm -f "$work/schema.db"
  java -cp "$work/out" SchemaTest "$crate/target/release/libtg_sqlite.so" "$work/schema.db" "$work/t1" 182 2>&1 | grep -v '^Picked up'
  python3 "$here/compare_schema.py" "$JAVA_ORIGINAL" "$work/schema.db" 182
fi
