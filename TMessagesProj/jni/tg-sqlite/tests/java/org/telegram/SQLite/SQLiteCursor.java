package org.telegram.SQLite;
public class SQLiteCursor {
    public native int columnType(long s, int c);
    public native int columnCount(long s);
    public native int columnIsNull(long s, int c);
    public native int columnIntValue(long s, int c);
    public native long columnLongValue(long s, int c);
    public native double columnDoubleValue(long s, int c);
    public native String columnStringValue(long s, int c);
    public native byte[] columnByteArrayValue(long s, int c);
    public native long columnByteBufferValue(long s, int c);
}
