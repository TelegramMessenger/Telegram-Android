package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.ui.ActionBar.Theme;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Telegyou: переключение между двумя дизайнами интерфейса. */
public class TelegyouDesignSwitch {

    public static final String EXPRESSIVE = "expressive"; // мой дизайн (M3 Expressive)
    public static final String LOOK = "look";            // дизайн второго разработчика (Black/look)

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("telegyou_theme", Context.MODE_PRIVATE);
    }

    /** Какой дизайн активен: expressive или look. */
    public static String mode() {
        try {
            return prefs().getString("design_mode", EXPRESSIVE);
        } catch (Throwable t) {
            return EXPRESSIVE;
        }
    }

    public static void setMode(String mode) {
        try {
            prefs().edit().putString("design_mode", EXPRESSIVE.equals(mode) ? EXPRESSIVE : LOOK).apply();
        } catch (Throwable ignored) {
        }
        version++;
    }

    public static boolean expressive() {
        return EXPRESSIVE.equals(mode());
    }

    public static boolean look() {
        return LOOK.equals(mode());
    }

    /** Растёт при смене дизайна, чтобы страницы перерисовывались. */
    public static int version = 0;

    /** Применить выбранный дизайн. Для look — тему Telegyou Black, для expressive — отключить автоночь. */
    public static void apply() {
        try {
            if (look()) {
                File file = new File(ApplicationLoader.getFilesDirFixed(), "telegyou-black-source.attheme");
                try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("telegyou/black.attheme");
                     FileOutputStream out = new FileOutputStream(file)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                }
                Theme.ThemeInfo info = Theme.applyThemeFile(file, "Telegyou Black", null, false);
                if (info != null) {
                    ApplicationLoader.applicationContext.getSharedPreferences("themeconfig", Context.MODE_PRIVATE)
                            .edit().putString("lastDayTheme", info.getKey()).apply();
                    Theme.turnOffAutoNight(null);
                }
            } else {
                Theme.turnOffAutoNight(null);
            }
        } catch (Throwable ignored) {
        }
    }
}
