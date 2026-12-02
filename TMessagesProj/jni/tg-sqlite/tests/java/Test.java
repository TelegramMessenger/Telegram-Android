import org.telegram.SQLite.*;
import java.nio.ByteBuffer;
import java.util.Arrays;

public class Test {
    static int fails = 0;
    static void check(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) fails++; }

    public static void main(String[] a) throws Exception {
        System.load(a[0]);
        SQLiteDatabase d = new SQLiteDatabase(); SQLitePreparedStatement p = new SQLitePreparedStatement(); SQLiteCursor c = new SQLiteCursor();
        String path = a[1];
        long db = d.opendb(path, a[2]);
        check("opendb returns handle", db != 0);

        long s = p.prepare(db, "CREATE TABLE messages(mid INTEGER PRIMARY KEY, uid INTEGER, txt TEXT, score REAL, data BLOB, n INTEGER)");
        check("create step done", p.step(s) == 1); p.finalize(s);

        d.beginTransaction(db);
        s = p.prepare(db, "INSERT INTO messages VALUES(?,?,?,?,?,?)");
        ByteBuffer bb = ByteBuffer.allocateDirect(5); bb.put(new byte[]{1,2,3,4,5});
        p.bindInt(s, 1, 7); p.bindLong(s, 2, 1L << 40); p.bindString(s, 3, "Привет, мир 😀");
        p.bindDouble(s, 4, 3.25); p.bindByteBuffer(s, 5, bb, 5); p.bindNull(s, 6);
        check("insert step done", p.step(s) == 1);
        p.reset(s);
        p.bindInt(s, 1, 8); p.bindLong(s, 2, 1); p.bindString(s, 3, null); p.bindNull(s, 4); p.bindNull(s, 5); p.bindInt(s, 6, 9);
        check("insert null string step", p.step(s) == 1);
        p.finalize(s);
        d.commitTransaction(db);

        s = p.prepare(db, "SELECT mid,uid,txt,score,data,n FROM messages ORDER BY mid");
        check("columnCount", c.columnCount(s) == 6);
        check("row1", p.step(s) == 0);
        check("int", c.columnIntValue(s, 0) == 7);
        check("long", c.columnLongValue(s, 1) == (1L << 40));
        check("string utf8", "Привет, мир 😀".equals(c.columnStringValue(s, 2)));
        check("double", c.columnDoubleValue(s, 3) == 3.25);
        check("type blob", c.columnType(s, 4) == 4);
        check("byte[]", Arrays.equals(c.columnByteArrayValue(s, 4), new byte[]{1,2,3,4,5}));
        long buf = c.columnByteBufferValue(s, 4);
        check("byteBuffer handle", buf != 0);
        check("isNull false", c.columnIsNull(s, 0) == 0);
        check("isNull true", c.columnIsNull(s, 5) == 1);
        check("null int is 0", c.columnIntValue(s, 5) == 0);
        check("row2", p.step(s) == 0);
        check("null string -> null", c.columnStringValue(s, 2) == null);
        check("null blob -> null", c.columnByteArrayValue(s, 4) == null);
        check("null blob buffer 0", c.columnByteBufferValue(s, 4) == 0);
        check("null double 0", c.columnDoubleValue(s, 3) == 0.0);
        check("end", p.step(s) == 1);
        p.finalize(s);

        try { p.prepare(db, "SELEKT nonsense"); check("bad sql throws", false); }
        catch (SQLiteException e) { check("bad sql throws SQLiteException: " + e.getMessage(), e.getMessage().contains("syntax")); }

        s = p.prepare(db, "INSERT INTO messages(mid) VALUES(7)");
        try { p.step(s); check("constraint throws", false); }
        catch (SQLiteException e) { check("constraint throws: " + e.getMessage(), true); }
        p.finalize(s);

        d.closedb(db);
        // reopen with a different temp dir: used to leave a dangling sqlite3_temp_directory in C++
        long db2 = d.opendb(path, a[3]);
        check("reopen with other temp dir", db2 != 0);
        s = p.prepare(db2, "SELECT count(*) FROM messages"); p.step(s);
        check("data persisted", c.columnIntValue(s, 0) == 2); p.finalize(s);
        d.closedb(db2);

        try { d.opendb("/nonexistent-dir/x.db", a[3]); check("open failure throws", false); }
        catch (SQLiteException e) { check("open failure throws: " + e.getMessage(), true); }

        System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
