package org.telegram.messenger;

import android.app.Activity;

import java.io.File;

/**
 * Telegyou: нажатие на файл плагина (.plugin, .elyx, .eaf) в чате — предложить установку.
 * Плагины — разработка команды exteraGram (exteraSquad). Работают в версии «Telegyou + плагины».
 */
public class TelegyouPluginOpen {

    public static boolean isPlugin(String name) {
        if (name == null) {
            return false;
        }
        String n = name.toLowerCase();
        return n.endsWith(".plugin") || n.endsWith(".elyx") || n.endsWith(".eaf") || n.endsWith(".elyx.zip") || n.endsWith(".eaf.zip");
    }

    public static boolean open(Activity a, File f, String name) {
        if (a == null || f == null || !isPlugin(name)) {
            return false;
        }
        try {
            Class<?> c = Class.forName("org.telegram.messenger.TelegyouPlugins");
            c.getMethod("offerInstall", Activity.class, File.class, String.class).invoke(null, a, f, name);
            return true;
        } catch (ClassNotFoundException e) {
            try {
                org.telegram.ui.ActionBar.AlertDialog.Builder b = new org.telegram.ui.ActionBar.AlertDialog.Builder(a);
                b.setTitle(TelegyouLang.t("Это плагин exteraGram"));
                b.setMessage(TelegyouLang.t("Плагины работают в версии «Telegyou + плагины». Скачайте её в канале мода @telegyoumod."));
                b.setPositiveButton("OK", null);
                b.show();
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        } catch (Throwable t) {
            FileLog.e(t);
            return false;
        }
    }
}
