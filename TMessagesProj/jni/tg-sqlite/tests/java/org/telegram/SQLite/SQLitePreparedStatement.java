package org.telegram.SQLite;
import java.nio.ByteBuffer;
public class SQLitePreparedStatement {
    public native void bindByteBuffer(long s, int i, ByteBuffer v, int len) throws SQLiteException;
    public native void bindString(long s, int i, String v) throws SQLiteException;
    public native void bindInt(long s, int i, int v) throws SQLiteException;
    public native void bindLong(long s, int i, long v) throws SQLiteException;
    public native void bindDouble(long s, int i, double v) throws SQLiteException;
    public native void bindNull(long s, int i) throws SQLiteException;
    public native void reset(long s) throws SQLiteException;
    public native long prepare(long db, String sql) throws SQLiteException;
    public native void finalize(long s) throws SQLiteException;
    public native int step(long s) throws SQLiteException;
}
