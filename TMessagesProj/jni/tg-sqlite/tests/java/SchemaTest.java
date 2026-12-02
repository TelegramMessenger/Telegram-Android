import org.telegram.SQLite.*;
public class SchemaTest {
    public static void main(String[] a) throws Exception {
        System.load(a[0]);
        SQLiteDatabase d = new SQLiteDatabase();
        long db = d.opendb(a[1], a[2]);
        SQLiteSchema.createTables(db, Integer.parseInt(a[3]));
        d.closedb(db);
        // a second run must fail on the first CREATE TABLE, with SQLiteException (as the Java loop did)
        db = d.opendb(a[1], a[2]);
        try { SQLiteSchema.createTables(db, 1); System.out.println("FAIL no exception"); System.exit(1); }
        catch (SQLiteException e) { System.out.println("PASS repeat throws: " + e.getMessage()); }
        d.closedb(db);
    }
}
