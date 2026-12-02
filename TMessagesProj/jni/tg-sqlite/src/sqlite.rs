//! Minimal raw bindings to the SQLite C API: only what the Telegram cache layer calls.
//! Declarations follow `prebuild/include/sqlite/sqlite3.h`.

use std::os::raw::{c_char, c_double, c_int, c_void};

#[repr(C)]
pub struct Sqlite3 {
    _private: [u8; 0],
}
#[repr(C)]
pub struct Stmt {
    _private: [u8; 0],
}

pub const SQLITE_OK: c_int = 0;
pub const SQLITE_BUSY: c_int = 5;
pub const SQLITE_ROW: c_int = 100;
pub const SQLITE_DONE: c_int = 101;
pub const SQLITE_NULL: c_int = 5;
/// SQLITE_DBCONFIG_FP_DIGITS (int, int*), added in SQLite 3.53.
pub const SQLITE_DBCONFIG_FP_DIGITS: c_int = 1023;

/// SQLITE_TRANSIENT is `(sqlite3_destructor_type)-1`: SQLite copies the data at once.
pub const SQLITE_TRANSIENT: isize = -1;
/// SQLITE_STATIC is a null destructor: the data must outlive the statement step.
pub const SQLITE_STATIC: isize = 0;

extern "C" {
    pub static mut sqlite3_temp_directory: *mut c_char;

    pub fn sqlite3_open(filename: *const c_char, db: *mut *mut Sqlite3) -> c_int;
    pub fn sqlite3_close(db: *mut Sqlite3) -> c_int;
    pub fn sqlite3_errmsg(db: *mut Sqlite3) -> *const c_char;
    pub fn sqlite3_exec(
        db: *mut Sqlite3,
        sql: *const c_char,
        callback: *const c_void,
        arg: *mut c_void,
        errmsg: *mut *mut c_char,
    ) -> c_int;
    pub fn sqlite3_db_config(db: *mut Sqlite3, op: c_int, ...) -> c_int;
    pub fn sqlite3_mprintf(fmt: *const c_char, ...) -> *mut c_char;
    pub fn sqlite3_free(ptr: *mut c_void);

    pub fn sqlite3_prepare_v2(
        db: *mut Sqlite3,
        sql: *const c_char,
        n_byte: c_int,
        stmt: *mut *mut Stmt,
        tail: *mut *const c_char,
    ) -> c_int;
    pub fn sqlite3_step(stmt: *mut Stmt) -> c_int;
    pub fn sqlite3_reset(stmt: *mut Stmt) -> c_int;
    pub fn sqlite3_finalize(stmt: *mut Stmt) -> c_int;
    pub fn sqlite3_db_handle(stmt: *mut Stmt) -> *mut Sqlite3;

    pub fn sqlite3_bind_blob(stmt: *mut Stmt, i: c_int, v: *const c_void, n: c_int, d: isize) -> c_int;
    pub fn sqlite3_bind_text(stmt: *mut Stmt, i: c_int, v: *const c_char, n: c_int, d: isize) -> c_int;
    pub fn sqlite3_bind_int(stmt: *mut Stmt, i: c_int, v: c_int) -> c_int;
    pub fn sqlite3_bind_int64(stmt: *mut Stmt, i: c_int, v: i64) -> c_int;
    pub fn sqlite3_bind_double(stmt: *mut Stmt, i: c_int, v: c_double) -> c_int;
    pub fn sqlite3_bind_null(stmt: *mut Stmt, i: c_int) -> c_int;

    pub fn sqlite3_column_count(stmt: *mut Stmt) -> c_int;
    pub fn sqlite3_column_type(stmt: *mut Stmt, i: c_int) -> c_int;
    pub fn sqlite3_column_int(stmt: *mut Stmt, i: c_int) -> c_int;
    pub fn sqlite3_column_int64(stmt: *mut Stmt, i: c_int) -> i64;
    pub fn sqlite3_column_double(stmt: *mut Stmt, i: c_int) -> c_double;
    pub fn sqlite3_column_text(stmt: *mut Stmt, i: c_int) -> *const u8;
    pub fn sqlite3_column_blob(stmt: *mut Stmt, i: c_int) -> *const c_void;
    pub fn sqlite3_column_bytes(stmt: *mut Stmt, i: c_int) -> c_int;
}
