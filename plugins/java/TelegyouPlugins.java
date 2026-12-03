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

    /** Общий выключатель всех плагинов. */
    public static boolean masterOn() {
        return prefs().getBoolean("master", false);
    }

    public static void setMaster(boolean on) {
        prefs().edit().putBoolean("master", on).apply();
    }

    /** Показывали ли предупреждение про дизайн. */
    public static boolean warned() {
        return prefs().getBoolean("design_warned", false);
    }

    public static void setWarned() {
        prefs().edit().putBoolean("design_warned", true).apply();
    }

    /** Запуск при старте приложения: только если есть хотя бы один плагин. */
    public static void startAsync() {
        if (!masterOn()) {
            return;
        }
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
            String disabled = masterOn() ? prefs().getString("disabled", "[]") : "[\"*\"]";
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
        if (file == null || file.contains("..")) {
            return false;
        }
        if (file.startsWith("ElyxPlugins/") && file.indexOf('/', 12) < 0) {
            return deleteTree(new File(folder(), file));
        }
        if (file.contains("/")) {
            return false;
        }
        return new File(folder(), file).delete();
    }

    private static boolean deleteTree(File f) {
        File[] kids = f.listFiles();
        if (kids != null) {
            for (File k : kids) {
                deleteTree(k);
            }
        }
        return f.delete();
    }

    private static final long MAX_SIZE = 8L * 1024 * 1024;

    static boolean isArchive(String name) {
        return name.endsWith(".elyx") || name.endsWith(".eaf") || name.endsWith(".elyx.zip") || name.endsWith(".eaf.zip");
    }

    /** Распаковка архива .elyx/.eaf в ElyxPlugins/<имя>/ с защитой от выхода за папку. */
    private static boolean unzip(File zip, File dst) {
        long total = 0;
        try {
            String root = dst.getCanonicalPath() + File.separator;
            java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(new java.io.FileInputStream(zip));
            java.util.zip.ZipEntry e;
            byte[] buf = new byte[8192];
            int count = 0;
            while ((e = z.getNextEntry()) != null) {
                if (++count > 2000) {
                    throw new java.io.IOException("too many files");
                }
                File out = new File(dst, e.getName());
                if (!out.getCanonicalPath().startsWith(root)) {
                    throw new java.io.IOException("bad path " + e.getName());
                }
                if (e.isDirectory()) {
                    out.mkdirs();
                    continue;
                }
                out.getParentFile().mkdirs();
                OutputStream o = new FileOutputStream(out);
                int n;
                while ((n = z.read(buf)) > 0) {
                    total += n;
                    if (total > 64L * 1024 * 1024) {
                        o.close();
                        throw new java.io.IOException("archive too big");
                    }
                    o.write(buf, 0, n);
                }
                o.close();
            }
            z.close();
            return true;
        } catch (Throwable t) {
            FileLog.e(t);
            deleteTree(dst);
            return false;
        }
    }

    /** Копирует выбранный файл в папку плагинов. Возвращает имя файла или null. */
    public static String install(Context c, Uri uri) {
        return install(c, uri, null, "Из файла");
    }

    /** Установка: из выбора файла (uri) или из чата Telegram (file). */
    public static String install(Context c, Uri uri, File file, String source) {
        String name = file != null ? file.getName() : null;
        if (uri != null) try {
            Cursor cur = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cur != null) {
                if (cur.moveToFirst()) {
                    name = cur.getString(0);
                }
                cur.close();
            }
        } catch (Throwable ignored) {
        }
        if (name == null && uri != null) {
            name = uri.getLastPathSegment();
        }
        if (name == null) {
            return null;
        }
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        if (!(name.endsWith(".plugin") || name.endsWith(".py") || isArchive(name))) {
            return null;
        }
        final boolean archive = isArchive(name);
        File target = archive ? new File(ApplicationLoader.applicationContext.getCacheDir(), "plugin_upload.zip") : new File(folder(), name);
        try (InputStream in = file != null ? new java.io.FileInputStream(file) : c.getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(target)) {
            if (in == null) {
                return null;
            }
            byte[] buf = new byte[8192];
            int n;
            long total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_SIZE) {
                    throw new java.io.IOException("too big");
                }
                out.write(buf, 0, n);
            }
            out.close();
            if (archive) {
                String dir = name.replaceAll("(\\.zip)$", "").replaceAll("\\.(elyx|eaf)$", "");
                File dst = new File(new File(folder(), "ElyxPlugins"), dir);
                deleteTree(dst);
                dst.mkdirs();
                boolean ok = unzip(target, dst);
                target.delete();
                if (ok) {
                    remember("ElyxPlugins/" + dir, source);
                }
                return ok ? "ElyxPlugins/" + dir : null;
            }
            remember(name, source);
            return name;
        } catch (Throwable t) {
            target.delete();
            FileLog.e(t);
            return null;
        }
    }

    private static void remember(String file, String source) {
        prefs().edit().putString("src_" + file, source).putLong("time_" + file, System.currentTimeMillis()).apply();
    }

    public static String source(String file) {
        return prefs().getString("src_" + file, "");
    }

    public static long installedAt(String file) {
        long t = prefs().getLong("time_" + file, 0);
        if (t == 0) {
            t = new File(folder(), file).lastModified();
        }
        return t;
    }

    private static long sizeOf(File f) {
        if (f.isDirectory()) {
            long n = 0;
            File[] kids = f.listFiles();
            if (kids != null) {
                for (File k : kids) {
                    n += sizeOf(k);
                }
            }
            return n;
        }
        return f.length();
    }

    public static String sizeText(String file) {
        long b = sizeOf(new File(folder(), file));
        if (b < 1024 * 1024) {
            return String.format(java.util.Locale.US, "%.1f KB", b / 1024f);
        }
        return String.format(java.util.Locale.US, "%.2f MB", b / 1048576f);
    }

    public static boolean isPluginName(String name) {
        if (name == null) {
            return false;
        }
        String n = name.toLowerCase();
        return n.endsWith(".plugin") || isArchive(n);
    }

    /** Нажали на файл плагина в чате: спросить и установить. */
    public static void offerInstall(final android.app.Activity a, final File f, final String name) {
        String meta = "";
        try {
            if (name.toLowerCase().endsWith(".plugin")) {
                String txt = new String(readHead(f), "UTF-8");
                for (String k : new String[]{"__name__", "__version__", "__author__", "__description__"}) {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("^" + k + "\\s*=\\s*[\"'](.*?)[\"']", java.util.regex.Pattern.MULTILINE).matcher(txt);
                    if (m.find()) {
                        meta += k.replace("_", "") + ": " + m.group(1) + "\n";
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        org.telegram.ui.ActionBar.AlertDialog.Builder b = new org.telegram.ui.ActionBar.AlertDialog.Builder(a);
        b.setTitle(TelegyouLang.t("Установить плагин?"));
        b.setMessage(name + "\n" + String.format(java.util.Locale.US, "%.1f KB", f.length() / 1024f) + "\n\n" + meta + "\n" + TelegyouLang.t("Плагины — разработка команды exteraGram. Ставьте только плагины от тех, кому доверяете."));
        b.setPositiveButton(TelegyouLang.t("Установить"), new org.telegram.ui.ActionBar.AlertDialog.OnButtonClickListener() {
            @Override
            public void onClick(org.telegram.ui.ActionBar.AlertDialog d, int w) {
                String r = install(a, null, f, TelegyouLang.t("Из чата Telegram"));
                android.widget.Toast.makeText(a, r != null ? TelegyouLang.t("Установлен: ") + r + (masterOn() ? "" : "\n" + TelegyouLang.t("Включите плагины: Настройки → Плагины")) : TelegyouLang.t("Не удалось установить"), android.widget.Toast.LENGTH_LONG).show();
                if (r != null && masterOn()) {
                    reloadAsync(null);
                }
            }
        });
        b.setNegativeButton(TelegyouLang.t("Отмена"), null);
        b.show();
    }

    private static byte[] readHead(File f) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        byte[] buf = new byte[(int) Math.min(f.length(), 65536)];
        int n = in.read(buf);
        in.close();
        return n <= 0 ? new byte[0] : java.util.Arrays.copyOf(buf, n);
    }

    /** Поделиться плагином (архивы .elyx упаковываются обратно в zip). */
    public static void share(android.app.Activity a, Info p) {
        try {
            File src = new File(folder(), p.file);
            File dir = new File(a.getFilesDir(), "cache");
            dir.mkdirs();
            File out;
            if (src.isDirectory()) {
                out = new File(dir, src.getName() + ".elyx");
                java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new FileOutputStream(out));
                zipDir(z, src, "");
                z.close();
            } else {
                out = new File(dir, src.getName());
                InputStream in = new java.io.FileInputStream(src);
                OutputStream o = new FileOutputStream(out);
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) {
                    o.write(b, 0, n);
                }
                in.close();
                o.close();
            }
            Uri uri = androidx.core.content.FileProvider.getUriForFile(a, ApplicationLoader.getApplicationId() + ".provider", out);
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
            i.setType("application/octet-stream");
            i.putExtra(android.content.Intent.EXTRA_STREAM, uri);
            i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(android.content.Intent.createChooser(i, p.name));
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    private static void zipDir(java.util.zip.ZipOutputStream z, File dir, String prefix) throws Exception {
        File[] kids = dir.listFiles();
        if (kids == null) {
            return;
        }
        byte[] b = new byte[8192];
        for (File k : kids) {
            if (k.isDirectory()) {
                zipDir(z, k, prefix + k.getName() + "/");
            } else {
                z.putNextEntry(new java.util.zip.ZipEntry(prefix + k.getName()));
                InputStream in = new java.io.FileInputStream(k);
                int n;
                while ((n = in.read(b)) > 0) {
                    z.write(b, 0, n);
                }
                in.close();
                z.closeEntry();
            }
        }
    }

    /** Настройки плагина (create_settings) в виде JSON. */
    public static String settingsJson(String id) {
        try {
            return (String) bridge("settings", Context.class, String.class).invoke(null, ApplicationLoader.applicationContext, id);
        } catch (Throwable t) {
            return "[]";
        }
    }

    public static void setSetting(String id, String key, String jsonValue) {
        try {
            bridge("setSetting", Context.class, String.class, String.class, String.class).invoke(null, ApplicationLoader.applicationContext, id, key, jsonValue);
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    public static void clickSetting(String id, int index) {
        try {
            bridge("click", Context.class, String.class, int.class).invoke(null, ApplicationLoader.applicationContext, id, index);
        } catch (Throwable t) {
            FileLog.e(t);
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
