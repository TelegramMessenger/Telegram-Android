package org.telegram.SQLite;

/**
 * Creates the schema of a fresh message cache. Implemented in Rust (tg-sqlite, schema.rs); the SQL
 * lives in tg-sqlite/src/schema.sql. Throws {@link SQLiteException} at the first failing statement.
 */
public class SQLiteSchema {
    public static native void createTables(long sqliteHandle, int userVersion) throws SQLiteException;
}
