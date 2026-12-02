//! Rust implementation of the SQLite JNI layer that sits under the offline message cache.
//!
//! It replaces `jni/SqliteWrapper.cpp` one to one: the same 23 `native` methods of
//! `org.telegram.SQLite.SQLiteDatabase`, `SQLitePreparedStatement` and `SQLiteCursor`, with the same
//! return values and the same `SQLiteException` on failure. The Java side (`MessagesStorage` and
//! everything above it) does not change.
//!
//! Behavioural differences from the C++ version, all of them fixes of latent faults:
//! * `opendb` no longer leaves `sqlite3_temp_directory` dangling when the directory changes;
//! * `opendb` closes the half-open handle on failure instead of leaking it, and returns 0;
//! * `prepare` returns 0 after throwing instead of an uninitialised handle;
//! * a null Java string passed to `bindString` binds SQL NULL instead of crashing the VM;
//! * `columnByteBufferValue` reads the blob before its length, the order SQLite documents as safe.

mod jni;
mod schema;
mod sqlite;

use jni::{Env, JByte, JByteArray, JInt, JLong, JObject, JSize, JString, Utf};
use sqlite::*;
use std::ffi::{c_void, CStr};
use std::os::raw::{c_char, c_int};
use std::ptr::{addr_of_mut, null, null_mut};

#[cfg(not(feature = "host-test"))]
extern "C" {
    /// Provided by `jni/SqliteRustShim.cpp`: takes a `NativeByteBuffer` of `length` bytes from the
    /// tgnet `BuffersStorage` pool, stores its data pointer in `*bytes` and returns the buffer's
    /// address as the handle Java wraps with `NativeByteBuffer.wrap`. Returns 0 when it cannot.
    fn tg_native_buffer_alloc(length: u32, bytes: *mut *mut u8) -> JLong;
}

/// Stand-in for the tgnet allocator so a plain JVM can load the library in tests.
#[cfg(feature = "host-test")]
#[no_mangle]
pub unsafe extern "C" fn tg_native_buffer_alloc(length: u32, bytes: *mut *mut u8) -> JLong {
    let block = Box::leak(vec![0u8; length as usize].into_boxed_slice());
    *bytes = block.as_mut_ptr();
    block.as_mut_ptr() as JLong
}

#[inline]
fn stmt_of(handle: JLong) -> *mut Stmt {
    handle as isize as *mut Stmt
}

#[inline]
fn db_of(handle: JLong) -> *mut Sqlite3 {
    handle as isize as *mut Sqlite3
}

/// Throws `org.telegram.SQLite.SQLiteException` carrying SQLite's message for `db`.
pub(crate) unsafe fn throw_sqlite(env: Env, db: *mut Sqlite3) {
    let message = sqlite3_errmsg(db);
    let class = jni::find_class(env, c"org/telegram/SQLite/SQLiteException".as_ptr());
    jni::throw_new(env, class, message);
}

/// Throws when `code` is not SQLITE_OK, with the message of the statement's database.
unsafe fn check_stmt(env: Env, stmt: *mut Stmt, code: c_int) {
    if code != SQLITE_OK {
        throw_sqlite(env, sqlite3_db_handle(stmt));
    }
}

// ---------------------------------------------------------------- SQLiteDatabase

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteDatabase_opendb(
    env: Env,
    _this: JObject,
    file_name: JString,
    temp_dir: JString,
) -> JLong {
    let file = Utf::new(env, file_name);
    let temp = Utf::new(env, temp_dir);

    if !temp.is_null() {
        let slot = addr_of_mut!(sqlite3_temp_directory);
        if !(*slot).is_null() && CStr::from_ptr(*slot) != CStr::from_ptr(temp.as_ptr()) {
            sqlite3_free(*slot as *mut c_void);
            *slot = null_mut();
        }
        if (*slot).is_null() {
            *slot = sqlite3_mprintf(c"%s".as_ptr(), temp.as_ptr());
        }
    }

    let mut db: *mut Sqlite3 = null_mut();
    let code = sqlite3_open(file.as_ptr(), &mut db);
    if code != SQLITE_OK {
        throw_sqlite(env, db);
        if !db.is_null() {
            sqlite3_close(db);
        }
        return 0;
    }
    // Since 3.53 a REAL turns into text with 17 significant digits; keep the 15 of earlier versions
    // so values stored or compared as text do not change. Older SQLite answers SQLITE_ERROR; ignored.
    sqlite3_db_config(db, SQLITE_DBCONFIG_FP_DIGITS, 15 as c_int, null_mut::<c_int>());
    db as isize as JLong
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteDatabase_closedb(env: Env, _this: JObject, handle: JLong) {
    let db = db_of(handle);
    if sqlite3_close(db) != SQLITE_OK {
        throw_sqlite(env, db);
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteDatabase_beginTransaction(
    _env: Env,
    _this: JObject,
    handle: JLong,
) {
    sqlite3_exec(db_of(handle), c"BEGIN".as_ptr(), null(), null_mut(), null_mut());
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteDatabase_commitTransaction(
    _env: Env,
    _this: JObject,
    handle: JLong,
) {
    sqlite3_exec(db_of(handle), c"COMMIT".as_ptr(), null(), null_mut(), null_mut());
}

// ---------------------------------------------------------------- SQLitePreparedStatement

/// Returns 0 for a row, 1 when done, -1 when the database is busy; anything else throws.
#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_step(
    env: Env,
    _this: JObject,
    handle: JLong,
) -> JInt {
    let stmt = stmt_of(handle);
    match sqlite3_step(stmt) {
        SQLITE_ROW => 0,
        SQLITE_DONE => 1,
        SQLITE_BUSY => -1,
        _ => {
            throw_sqlite(env, sqlite3_db_handle(stmt));
            0
        }
    }
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_prepare(
    env: Env,
    _this: JObject,
    db_handle: JLong,
    sql: JString,
) -> JLong {
    let db = db_of(db_handle);
    let sql = Utf::new(env, sql);
    let mut stmt: *mut Stmt = null_mut();
    let code = sqlite3_prepare_v2(db, sql.as_ptr(), -1, &mut stmt, null_mut());
    if code != SQLITE_OK {
        throw_sqlite(env, db);
        return 0;
    }
    stmt as isize as JLong
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_reset(
    env: Env,
    _this: JObject,
    handle: JLong,
) {
    let stmt = stmt_of(handle);
    check_stmt(env, stmt, sqlite3_reset(stmt));
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_finalize(
    _env: Env,
    _this: JObject,
    handle: JLong,
) {
    sqlite3_finalize(stmt_of(handle));
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_bindByteBuffer(
    env: Env,
    _this: JObject,
    handle: JLong,
    index: JInt,
    value: JObject,
    length: JInt,
) {
    let stmt = stmt_of(handle);
    let buf = jni::get_direct_buffer_address(env, value);
    // SQLITE_STATIC, as before: the direct buffer stays alive until the statement is stepped.
    check_stmt(env, stmt, sqlite3_bind_blob(stmt, index, buf, length, SQLITE_STATIC));
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_bindString(
    env: Env,
    _this: JObject,
    handle: JLong,
    index: JInt,
    value: JString,
) {
    let stmt = stmt_of(handle);
    let text = Utf::new(env, value);
    let code = if text.is_null() {
        sqlite3_bind_null(stmt, index)
    } else {
        sqlite3_bind_text(stmt, index, text.as_ptr(), -1, SQLITE_TRANSIENT)
    };
    check_stmt(env, stmt, code);
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_bindInt(
    env: Env,
    _this: JObject,
    handle: JLong,
    index: JInt,
    value: JInt,
) {
    let stmt = stmt_of(handle);
    check_stmt(env, stmt, sqlite3_bind_int(stmt, index, value));
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_bindLong(
    env: Env,
    _this: JObject,
    handle: JLong,
    index: JInt,
    value: JLong,
) {
    let stmt = stmt_of(handle);
    check_stmt(env, stmt, sqlite3_bind_int64(stmt, index, value));
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_bindDouble(
    env: Env,
    _this: JObject,
    handle: JLong,
    index: JInt,
    value: f64,
) {
    let stmt = stmt_of(handle);
    check_stmt(env, stmt, sqlite3_bind_double(stmt, index, value));
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLitePreparedStatement_bindNull(
    env: Env,
    _this: JObject,
    handle: JLong,
    index: JInt,
) {
    let stmt = stmt_of(handle);
    check_stmt(env, stmt, sqlite3_bind_null(stmt, index));
}

// ---------------------------------------------------------------- SQLiteCursor

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnCount(
    _env: Env,
    _this: JObject,
    handle: JLong,
) -> JInt {
    sqlite3_column_count(stmt_of(handle))
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnType(
    _env: Env,
    _this: JObject,
    handle: JLong,
    column: JInt,
) -> JInt {
    sqlite3_column_type(stmt_of(handle), column)
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnIsNull(
    _env: Env,
    _this: JObject,
    handle: JLong,
    column: JInt,
) -> JInt {
    (sqlite3_column_type(stmt_of(handle), column) == SQLITE_NULL) as JInt
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnIntValue(
    _env: Env,
    _this: JObject,
    handle: JLong,
    column: JInt,
) -> JInt {
    let stmt = stmt_of(handle);
    if sqlite3_column_type(stmt, column) == SQLITE_NULL {
        return 0;
    }
    sqlite3_column_int(stmt, column)
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnLongValue(
    _env: Env,
    _this: JObject,
    handle: JLong,
    column: JInt,
) -> JLong {
    let stmt = stmt_of(handle);
    if sqlite3_column_type(stmt, column) == SQLITE_NULL {
        return 0;
    }
    sqlite3_column_int64(stmt, column)
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnDoubleValue(
    _env: Env,
    _this: JObject,
    handle: JLong,
    column: JInt,
) -> f64 {
    let stmt = stmt_of(handle);
    if sqlite3_column_type(stmt, column) == SQLITE_NULL {
        return 0.0;
    }
    sqlite3_column_double(stmt, column)
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnStringValue(
    env: Env,
    _this: JObject,
    handle: JLong,
    column: JInt,
) -> JString {
    let text = sqlite3_column_text(stmt_of(handle), column);
    if text.is_null() {
        return null_mut();
    }
    jni::new_string_utf(env, text as *const c_char)
}

#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnByteArrayValue(
    env: Env,
    _this: JObject,
    handle: JLong,
    column: JInt,
) -> JByteArray {
    let stmt = stmt_of(handle);
    let data = sqlite3_column_blob(stmt, column);
    let length = sqlite3_column_bytes(stmt, column);
    if data.is_null() || length <= 0 {
        return null_mut();
    }
    let array = jni::new_byte_array(env, length as JSize);
    if !array.is_null() {
        jni::set_byte_array_region(env, array, 0, length as JSize, data as *const JByte);
    }
    array
}

/// Copies the blob into a pooled `NativeByteBuffer` and returns its address (0 for NULL or empty).
#[no_mangle]
pub unsafe extern "C" fn Java_org_telegram_SQLite_SQLiteCursor_columnByteBufferValue(
    _env: Env,
    _this: JObject,
    handle: JLong,
    column: JInt,
) -> JLong {
    let stmt = stmt_of(handle);
    let data = sqlite3_column_blob(stmt, column);
    let length = sqlite3_column_bytes(stmt, column);
    if data.is_null() || length <= 0 {
        return 0;
    }
    let mut bytes: *mut u8 = null_mut();
    let buffer = tg_native_buffer_alloc(length as u32, &mut bytes);
    if buffer == 0 || bytes.is_null() {
        return 0;
    }
    std::ptr::copy_nonoverlapping(data as *const u8, bytes, length as usize);
    buffer
}
