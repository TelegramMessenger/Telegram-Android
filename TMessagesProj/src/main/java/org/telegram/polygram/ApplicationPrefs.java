package org.telegram.polygram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/** Prefs мода: имя "polygram". */
public class ApplicationPrefs {

    public static final String NAME = "polygram";
    public static final String DEFAULT_KEY = "190679";

    private static SharedPreferences sp() {
        return ApplicationLoader.applicationContext
                .getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String getString(String k, String def) {
        try {
            return sp().getString(k, def);
        } catch (Throwable t) {
            return def;
        }
    }

    public static void putString(String k, String v) {
        try {
            sp().edit().putString(k, v).apply();
        } catch (Throwable ignored) {}
    }

    public static long getLong(String k, long def) {
        try {
            return sp().getLong(k, def);
        } catch (Throwable t) {
            return def;
        }
    }

    public static void putLong(String k, long v) {
        try {
            sp().edit().putLong(k, v).apply();
        } catch (Throwable ignored) {}
    }

    public static boolean getBool(String k, boolean def) {
        try {
            return sp().getBoolean(k, def);
        } catch (Throwable t) {
            return def;
        }
    }

    public static void putBool(String k, boolean v) {
        try {
            sp().edit().putBoolean(k, v).apply();
        } catch (Throwable ignored) {}
    }

    // --- конкретные ключи ---

    public static String getKey() {
        String k = getString("pg_key", DEFAULT_KEY);
        return (k == null || k.isEmpty()) ? DEFAULT_KEY : k;
    }

    public static void setKey(String key) {
        putString("pg_key", key);
    }

    public static long getLastGift() {
        return getLong("pg_last_gift", 0L);
    }

    public static void setLastGift(long time) {
        putLong("pg_last_gift", time);
    }

    public static String getGiftId() {
        String id = getString("pg_giftid", "");
        return id == null ? "" : id;
    }

    public static void setGiftId(String id) {
        putString("pg_giftid", id == null ? "" : id);
    }
}
