package org.telegram.SQLite;
public class SQLiteSchema {
    public static native void createTables(long sqliteHandle, int userVersion) throws SQLiteException;
}
