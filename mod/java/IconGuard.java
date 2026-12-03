package org.telegram.messenger;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.util.ArrayList;

/** Telegyou: на рабочем столе всегда ровно один ярлык приложения. */
public class IconGuard {

    private static final String PREFIX = "org.telegram.messenger.";
    private static final String DEFAULT_ICON = PREFIX + "DefaultIcon";
    private static final String SETTINGS_ICON = PREFIX + "TelegyouSettingsIcon";

    public static void ensureAsync(final Context ctx) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                ensureDefault(ctx);
            }
        }, "telegyou-iconguard").start();
    }

    /** Оставляет включённым один ярлык: выбранный пользователем, иначе стандартный. */
    public static synchronized void ensureDefault(Context ctx) {
        try {
            PackageManager pm = ctx.getPackageManager();
            String pkg = ctx.getPackageName();
            ArrayList<String> all = aliases(pm, pkg);
            if (all.isEmpty()) {
                return;
            }
            String keep = null;
            for (String name : all) {
                if (isOn(pm, pkg, name) && (keep == null || DEFAULT_ICON.equals(keep))) {
                    keep = name;
                }
            }
            select(pm, pkg, all, keep == null ? DEFAULT_ICON : keep);
        } catch (Throwable ignored) {
        }
    }

    /** Включает указанный ярлык и выключает все остальные. */
    public static synchronized void only(Context ctx, String name) {
        try {
            PackageManager pm = ctx.getPackageManager();
            String pkg = ctx.getPackageName();
            ArrayList<String> all = aliases(pm, pkg);
            if (all.contains(name)) {
                select(pm, pkg, all, name);
            }
        } catch (Throwable ignored) {
        }
    }

    private static ArrayList<String> aliases(PackageManager pm, String pkg) throws PackageManager.NameNotFoundException {
        ArrayList<String> out = new ArrayList<>();
        PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES | PackageManager.MATCH_DISABLED_COMPONENTS);
        if (pi.activities != null) {
            for (ActivityInfo ai : pi.activities) {
                if (ai.targetActivity != null && ai.targetActivity.endsWith("LaunchActivity")
                        && ai.name.startsWith(PREFIX) && ai.name.endsWith("Icon")) {
                    out.add(ai.name);
                }
            }
        }
        return out;
    }

    private static boolean isOn(PackageManager pm, String pkg, String name) {
        int st = pm.getComponentEnabledSetting(new ComponentName(pkg, name));
        return st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                || (st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && DEFAULT_ICON.equals(name));
    }

    private static void set(PackageManager pm, String pkg, String name, boolean on) {
        try {
            pm.setComponentEnabledSetting(new ComponentName(pkg, name),
                    on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
        } catch (Throwable ignored) {
        }
    }

    private static void select(PackageManager pm, String pkg, ArrayList<String> all, String keep) {
        // сначала включаем нужный, чтобы приложение ни на миг не осталось без ярлыка
        if (!isOn(pm, pkg, keep)) {
            set(pm, pkg, keep, true);
        }
        for (String name : all) {
            if (!name.equals(keep) && isOn(pm, pkg, name)) {
                set(pm, pkg, name, false);
            }
        }
        try {
            if (pm.getComponentEnabledSetting(new ComponentName(pkg, SETTINGS_ICON))
                    == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                set(pm, pkg, SETTINGS_ICON, false);
            }
        } catch (Throwable ignored) {
        }
    }
}
