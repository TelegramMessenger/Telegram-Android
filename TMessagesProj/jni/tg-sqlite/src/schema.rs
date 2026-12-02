//! Fresh-database schema of the message cache (`MessagesStorage.createTables`).
//!
//! `schema.sql` holds the statements in order, one per line, extracted mechanically from the former
//! Java method (`tests/extract_schema.py` repeats the extraction and checks that nothing is left behind).
//! Java passes `LAST_DB_VERSION`, so the version number keeps a single owner.

use crate::jni::{Env, JClass, JInt, JLong};
use crate::sqlite::*;
use std::ffi::CString;
use std::ptr::{null, null_mut};

const SCHEMA: &str = include_str!("schema.sql");

/// Runs the schema statements in order, then sets `PRAGMA user_version`. Throws `SQLiteException`
/// at the first failing statement, like the Java loop of `stepThis()` calls did.
#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteSchema_createTables(
    env: Env,
    _class: JClass,
    db_handle: JLong,
    user_version: JInt,
) {
    let db = db_handle as isize as *mut Sqlite3;
    let pragma = format!("PRAGMA user_version = {user_version}");
    let statements = SCHEMA.lines().filter(|l| !l.is_empty()).chain(std::iter::once(pragma.as_str()));
    for sql in statements {
        let sql = CString::new(sql).expect("schema statements contain no NUL");
        if sqlite3_exec(db, sql.as_ptr(), null(), null_mut(), null_mut()) != SQLITE_OK {
            crate::throw_sqlite(env, db);
            return;
        }
    }
}
