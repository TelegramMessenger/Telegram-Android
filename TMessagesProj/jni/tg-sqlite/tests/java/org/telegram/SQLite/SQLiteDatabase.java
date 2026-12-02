package org.telegram.SQLite;
public class SQLiteDatabase {
    public native long opendb(String fileName, String tempDir) throws SQLiteException;
    public native void closedb(long h) throws SQLiteException;
    public native void beginTransaction(long h);
    public native void commitTransaction(long h);
}
