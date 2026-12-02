package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;

/**
 * Telegyou + плагины: управление файлами плагинов.
 * Система плагинов и формат .plugin - функция exteraGram (exteraSquad),
 * github.com/exteraSquad/exteraGram, GPL-3.0.
 */
public class TelegyouPlugins {

    public static final String CREDIT = "Плагины — функция exteraGram (exteraSquad), github.com/exteraSquad/exteraGram";

    public static class Info {
        public String file, id, name, author, version, description, error;
        public boolean enabled;
    }

    private static final ArrayList<Info> list = new ArrayList<>();
    private static volatile boolean loading;
    private static String engine = "";
    private static String lastError = "";

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("telegyou_plugins", Context.MODE_PRIVATE);
    }

    public static File folder() {
        File f = new File(ApplicationLoader.applicationContext.getFilesDir(), "plugins");
        if (!f.exists()) {
            f.mkdirs();
        }
        return f;
    }

    private static Method bridge(String name, Class<?>... types) throws Exception {
        Class<?> c = Class.forName("org.telegram.messenger.TelegyouPython");
        return c.getMethod(name, types);
    }

    public static synchronized ArrayList<Info> getList() {
        return new ArrayList<>(list);
    }

    public static String engine() {
        return engine;
    }

    public static String lastError() {
        return lastError;
    }

    public static boolean isLoading() {
        return loading;
    }

    /** Запуск при старте приложения: только если есть хотя бы один плагин. */
    public static void startAsync() {
        try {
            String[] files = folder().list();
            if (files == null || files.length == 0) {
                return;
            }
        } catch (Throwable t) {
            return;
        }
        reloadAsync(null);
    }

    public static void reloadAsync(final Runnable done) {
        if (loading) {
            return;
        }
        loading = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                reloadNow();
                loading = false;
                if (done != null) {
                    AndroidUtilities.runOnUIThread(done);
                }
            }
        }, "telegyou-plugins").start();
    }

    private static void reloadNow() {
        ArrayList<Info> out = new ArrayList<>();
        try {
            Context c = ApplicationLoader.applicationContext;
            engine = (String) bridge("engineInfo", Context.class).invoke(null, c);
            String disabled = prefs().getString("disabled", "[]");
            String json = (String) bridge("loadAll", Context.class, String.class, String.class)
                    .invoke(null, c, folder().getAbsolutePath(), disabled);
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Info p = new Info();
                p.file = o.optString("file");
                p.id = o.optString("id");
                p.name = o.optString("name");
                p.author = o.optString("author");
                p.version = o.optString("version");
                p.description = o.optString("description");
                p.error = o.optString("error");
                p.enabled = o.optBoolean("enabled");
                out.add(p);
            }
            lastError = "";
        } catch (Throwable t) {
            Throwable r = t.getCause() != null ? t.getCause() : t;
            lastError = r.getClass().getSimpleName() + ": " + r.getMessage();
            FileLog.e(t);
        }
        synchronized (TelegyouPlugins.class) {
            list.clear();
            list.addAll(out);
        }
    }

    public static boolean isDisabled(String id) {
        try {
            JSONArray a = new JSONArray(prefs().getString("disabled", "[]"));
            for (int i = 0; i < a.length(); i++) {
                if (id.equals(a.optString(i))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static void setEnabled(String id, boolean enabled) {
        try {
            JSONArray a = new JSONArray(prefs().getString("disabled", "[]"));
            JSONArray b = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                if (!id.equals(a.optString(i))) {
                    b.put(a.optString(i));
                }
            }
            if (!enabled) {
                b.put(id);
            }
            prefs().edit().putString("disabled", b.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    public static boolean delete(String file) {
        if (file == null || file.contains("/")) {
            return false;
        }
        return new File(folder(), file).delete();
    }

    /** Копирует выбранный файл в папку плагинов. Возвращает имя файла или null. */
    public static String install(Context c, Uri uri) {
        String name = null;
        try {
            Cursor cur = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cur != null) {
                if (cur.moveToFirst()) {
                    name = cur.getString(0);
                }
                cur.close();
            }
        } catch (Throwable ignored) {
        }
        if (name == null) {
            name = uri.getLastPathSegment();
        }
        if (name == null) {
            return null;
        }
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        if (!(name.endsWith(".plugin") || name.endsWith(".py"))) {
            return null;
        }
        try (InputStream in = c.getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(new File(folder(), name))) {
            if (in == null) {
                return null;
            }
            byte[] buf = new byte[8192];
            int n;
            long total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > 5L * 1024 * 1024) {
                    throw new java.io.IOException("too big");
                }
                out.write(buf, 0, n);
            }
            return name;
        } catch (Throwable t) {
            new File(folder(), name).delete();
            FileLog.e(t);
            return null;
        }
    }

    public static String logs() {
        try {
            return (String) bridge("logs", Context.class).invoke(null, ApplicationLoader.applicationContext);
        } catch (Throwable t) {
            return "";
        }
    }
}
