package org.telegram.messenger;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.HashSet;

/**
 * Keeps copies of messages that were deleted (by the sender or by an admin) so the UI can still show them,
 * marked with a cobweb. Stored in its own SQLite file, independent from Telegram's storage.
 */
public class DeletedMessagesStore extends SQLiteOpenHelper {

    private static DeletedMessagesStore instance;

    private final HashSet<String> keys = new HashSet<>();
    private boolean keysLoaded;

    public static synchronized DeletedMessagesStore getInstance() {
        if (instance == null) {
            instance = new DeletedMessagesStore(ApplicationLoader.applicationContext);
        }
        return instance;
    }

    private DeletedMessagesStore(Context context) {
        super(context, "degram_deleted.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS deleted (account INTEGER, dialog_id INTEGER, msg_id INTEGER, date INTEGER, deleted_at INTEGER, data BLOB, PRIMARY KEY (account, dialog_id, msg_id))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    private static String key(int account, long dialogId, int msgId) {
        return account + ":" + dialogId + ":" + msgId;
    }

    private void ensureKeys() {
        if (keysLoaded) {
            return;
        }
        try (Cursor c = getReadableDatabase().rawQuery("SELECT account, dialog_id, msg_id FROM deleted", null)) {
            while (c.moveToNext()) {
                keys.add(key(c.getInt(0), c.getLong(1), c.getInt(2)));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        keysLoaded = true;
    }

    /** Call BEFORE the message is removed from Telegram's own storage. A second call for the same message is ignored. */
    public synchronized void saveMessage(int account, long dialogId, TLRPC.Message msg) {
        if (msg == null) {
            return;
        }
        try {
            ensureKeys();
            SerializedData data = new SerializedData(msg.getObjectSize());
            msg.serializeToStream(data);
            ContentValues v = new ContentValues();
            v.put("account", account);
            v.put("dialog_id", dialogId);
            v.put("msg_id", msg.id);
            v.put("date", msg.date);
            v.put("deleted_at", System.currentTimeMillis());
            v.put("data", data.toByteArray());
            data.cleanup();
            getWritableDatabase().insertWithOnConflict("deleted", null, v, SQLiteDatabase.CONFLICT_IGNORE);
            keys.add(key(account, dialogId, msg.id));
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public synchronized boolean isDeleted(int account, long dialogId, int msgId) {
        ensureKeys();
        return keys.contains(key(account, dialogId, msgId));
    }

    /** All saved deleted messages of a dialog, oldest first. */
    public synchronized ArrayList<TLRPC.Message> getMessages(int account, long dialogId) {
        ArrayList<TLRPC.Message> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT data FROM deleted WHERE account = ? AND dialog_id = ? ORDER BY date ASC",
                new String[]{String.valueOf(account), String.valueOf(dialogId)})) {
            while (c.moveToNext()) {
                byte[] bytes = c.getBlob(0);
                if (bytes == null) {
                    continue;
                }
                SerializedData d = new SerializedData(bytes);
                TLRPC.Message m = TLRPC.Message.TLdeserialize(d, d.readInt32(false), false);
                d.cleanup();
                if (m != null) {
                    result.add(m);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return result;
    }
}
