package org.telegram.messenger;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;

import java.util.Calendar;

/** Telegyou: \u043f\u043e\u0441\u0442\u043e\u044f\u043d\u043d\u043e\u0435 \u0443\u0432\u0435\u0434\u043e\u043c\u043b\u0435\u043d\u0438\u0435 \u0441 \u043f\u0438\u0442\u043e\u043c\u0446\u0435\u043c (telegyou_pet_v2). */
public class NotificationsService extends Service {

    private static final String CHANNEL = "telegyou_pet";
    private static final int NOTIF_ID = 7791;
    public static final String ACT_PET = "telegyou.PET";
    public static final String ACT_FEED = "telegyou.FEED";
    public static final String ACT_REFRESH = "telegyou.REFRESH";
    private static final String ACT_REPOST = "telegyou.REPOST";
    public static final String DEFAULT_NAME = "\u041f\u0438\u043f\u0430";

    private final Handler tickHandler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            goForeground();
            if (TelegyouStreak.popupsEnabled()) { TelegyouStreak.tickAll(); } // telegyou:streaktick
            tickHandler.postDelayed(this, 15 * 60 * 1000L);
        }
    };

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("telegyou_pet", Context.MODE_PRIVATE);
    }

    public static String petName(Context c) {
        String n = prefs(c).getString("name", DEFAULT_NAME);
        return n == null || n.trim().length() == 0 ? DEFAULT_NAME : n.trim();
    }

    public static void setPetName(Context c, String name) {
        if (name != null && name.trim().length() > 24) {
            name = name.trim().substring(0, 24);
        }
        prefs(c).edit().putString("name", name == null ? DEFAULT_NAME : name.trim()).apply();
        send(c, ACT_REFRESH);
    }

    public static void send(Context c, String action) {
        try {
            Intent i = new Intent(c, NotificationsService.class);
            i.setAction(action);
            c.startService(i);
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ApplicationLoader.postInitApplication();
        SharedPreferences sp = prefs(this);
        if (sp.getLong("born", 0) == 0) {
            sp.edit().putLong("born", System.currentTimeMillis()).putLong("last_feed", System.currentTimeMillis()).apply();
        }
        tickHandler.postDelayed(tick, 15 * 60 * 1000L);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (intent != null && intent.getAction() != null) {
                handleAction(this, intent.getAction());
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
        goForeground();
        return START_STICKY;
    }

    public void onTimeout(int startId) {
        try {
            stopForeground(true);
        } catch (Throwable ignore) {
        }
        stopSelf();
    }

    public void onTimeout(int startId, int fgsType) {
        onTimeout(startId);
    }

    private static void handleAction(Context c, String a) {
        SharedPreferences sp = prefs(c);
        long now = System.currentTimeMillis();
        if (ACT_PET.equals(a)) {
            long last = sp.getLong("last", 0);
            int combo = sp.getInt("combo", 0);
            combo = (last != 0 && now - last < 3 * 60 * 1000L) ? combo + 1 : 1;
            sp.edit().putLong("last", now).putInt("combo", combo).putString("act", "pet").putLong("act_time", now)
                    .putInt("pets_total", sp.getInt("pets_total", 0) + 1).apply();
        } else if (ACT_FEED.equals(a)) {
            long last = sp.getLong("last_feed", 0);
            int combo = sp.getInt("feed_combo", 0);
            combo = (last != 0 && now - last < 10 * 60 * 1000L) ? combo + 1 : 1;
            sp.edit().putLong("last_feed", now).putInt("feed_combo", combo).putString("act", "feed").putLong("act_time", now)
                    .putInt("feeds_total", sp.getInt("feeds_total", 0) + 1).apply();
        }
    }

    // ---------- \u0445\u0430\u0440\u0430\u043a\u0442\u0435\u0440 ----------
    public static final String[] CHARACTERS = {"\u0414\u043e\u0431\u0440\u044f\u043a", "\u0421\u043e\u043d\u044f", "\u041e\u0437\u043e\u0440\u043d\u0438\u043a", "\u0412\u043e\u0440\u0447\u0443\u043d", "\u041e\u0431\u0436\u043e\u0440\u0430", "\u0421\u043a\u0440\u043e\u043c\u043d\u0438\u043a"};
    public static final String[] CHARACTER_INFO = {
            "\u0412\u0441\u0435\u0433\u0434\u0430 \u0440\u0430\u0434 \u0442\u0435\u0431\u0435 \u0438 \u0440\u0435\u0434\u043a\u043e \u0433\u0440\u0443\u0441\u0442\u0438\u0442",
            "\u041b\u044e\u0431\u0438\u0442 \u043f\u043e\u0441\u043f\u0430\u0442\u044c: \u0440\u0430\u043d\u043e \u0437\u0430\u0441\u044b\u043f\u0430\u0435\u0442, \u043f\u043e\u0437\u0434\u043d\u043e \u0432\u0441\u0442\u0430\u0451\u0442 \u0438 \u0434\u0440\u0435\u043c\u043b\u0435\u0442 \u0434\u043d\u0451\u043c",
            "\u041d\u0435\u043f\u043e\u0441\u0435\u0434\u0430: \u0445\u043e\u0447\u0435\u0442 \u0438\u0433\u0440\u0430\u0442\u044c \u0438 \u0448\u0430\u043b\u0438\u0442",
            "\u0412\u043e\u0440\u0447\u0438\u0442, \u043d\u043e \u043d\u0430 \u0441\u0430\u043c\u043e\u043c \u0434\u0435\u043b\u0435 \u0442\u0435\u0431\u044f \u043b\u044e\u0431\u0438\u0442",
            "\u041f\u043e\u0441\u0442\u043e\u044f\u043d\u043d\u043e \u0434\u0443\u043c\u0430\u0435\u0442 \u043e \u0435\u0434\u0435",
            "\u0421\u0442\u0435\u0441\u043d\u044f\u0435\u0442\u0441\u044f, \u043d\u043e \u043e\u0447\u0435\u043d\u044c \u0446\u0435\u043d\u0438\u0442 \u0432\u043d\u0438\u043c\u0430\u043d\u0438\u0435"
    };
    private static final String[][] CHAR_IDLE = {
            {"\u0423\u043b\u044b\u0431\u0430\u0435\u0442\u0441\u044f \u0442\u0435\u0431\u0435", "\u041e\u0431\u043d\u0438\u043c\u0430\u0448\u043a\u0438?", "\u0421\u0435\u0433\u043e\u0434\u043d\u044f \u043e\u0442\u043b\u0438\u0447\u043d\u044b\u0439 \u0434\u0435\u043d\u044c!"},
            {"\u0414\u0440\u0435\u043c\u043b\u0435\u0442 \u043d\u0430 \u0441\u043e\u043b\u043d\u044b\u0448\u043a\u0435", "\u0417\u0435\u0432\u0430\u0435\u0442 \u0438 \u043f\u043e\u0442\u044f\u0433\u0438\u0432\u0430\u0435\u0442\u0441\u044f", "\u0418\u0449\u0435\u0442, \u0433\u0434\u0435 \u0431\u044b \u043f\u0440\u0438\u043b\u0435\u0447\u044c"},
            {"\u041f\u0440\u044b\u0433\u0430\u0435\u0442 \u043f\u043e \u044d\u043a\u0440\u0430\u043d\u0443!", "\u0427\u0442\u043e-\u0442\u043e \u0437\u0430\u0434\u0443\u043c\u0430\u043b\u2026", "\u0414\u043e\u0433\u043e\u043d\u0438 \u043c\u0435\u043d\u044f!"},
            {"\u0425\u043c\u043c. \u041d\u0443, \u043f\u0440\u0438\u0432\u0435\u0442", "\u041e\u043f\u044f\u0442\u044c \u0442\u044b? \u041b\u0430\u0434\u043d\u043e, \u0441\u0438\u0434\u0438", "\u0412\u043e\u0440\u0447\u0438\u0442 \u0441\u0435\u0431\u0435 \u043f\u043e\u0434 \u043d\u043e\u0441"},
            {"\u041c\u0435\u0447\u0442\u0430\u0435\u0442 \u043e \u043f\u0438\u0440\u043e\u0436\u043a\u0435", "\u0410 \u0447\u0442\u043e \u0443 \u043d\u0430\u0441 \u043d\u0430 \u043e\u0431\u0435\u0434?", "\u0427\u0435\u043c \u044d\u0442\u043e \u043f\u0430\u0445\u043d\u0435\u0442?"},
            {"\u0422\u0438\u0445\u043e\u043d\u044c\u043a\u043e \u0432\u044b\u0433\u043b\u044f\u0434\u044b\u0432\u0430\u0435\u0442", "\u041a\u0440\u0430\u0441\u043d\u0435\u0435\u0442 \u043e\u0442 \u0441\u043c\u0443\u0449\u0435\u043d\u0438\u044f", "\u0420\u0430\u0434, \u0447\u0442\u043e \u0442\u044b \u0437\u0434\u0435\u0441\u044c"}
    };

    public static int character(Context c) {
        int v = prefs(c).getInt("character", 0);
        return v < 0 || v >= CHARACTERS.length ? 0 : v;
    }

    public static void setCharacter(Context c, int v) {
        prefs(c).edit().putInt("character", v).apply();
        send(c, ACT_REFRESH);
    }

    /** \u041d\u0430\u0441\u0442\u0440\u043e\u0435\u043d\u0438\u0435 \u0441 \u0443\u0447\u0451\u0442\u043e\u043c \u0445\u0430\u0440\u0430\u043a\u0442\u0435\u0440\u0430 \u0438 \u0432\u0440\u0435\u043c\u0435\u043d\u0438 \u0441\u0443\u0442\u043e\u043a: \u0432\u0435\u0447\u0435\u0440\u043e\u043c \u0441\u043e\u043d\u043d\u044b\u0439, \u043d\u043e\u0447\u044c\u044e \u0441\u043f\u0438\u0442. */
    public static String[] mood(Context c) {
        SharedPreferences sp = prefs(c);
        int ch = character(c);
        long now = System.currentTimeMillis();
        long actMin = (now - sp.getLong("act_time", 0)) / 60000L;
        long feedMin = (now - sp.getLong("last_feed", now)) / 60000L;
        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int min = cal.get(Calendar.MINUTE);
        boolean active = actMin < 3;
        int sleepFrom = ch == 1 ? 22 : ch == 2 ? 24 : 23;
        int wakeAt = ch == 1 ? 9 : ch == 2 ? 7 : 7;
        boolean asleep = hour >= sleepFrom || hour < wakeAt;
        boolean sleepy = !asleep && (hour >= sleepFrom - 2 || (ch == 1 && hour >= 14 && hour < 15));
        if (!active) {
            if (asleep) {
                String[] t = {"\u0421\u043b\u0430\u0434\u043a\u043e \u0441\u043f\u0438\u0442", "\u041a\u0440\u0435\u043f\u043a\u043e \u0441\u043f\u0438\u0442 \u0438 \u0432\u0438\u0434\u0438\u0442 \u0441\u043d\u044b", "\u0421\u043f\u0438\u0442, \u043d\u043e \u0434\u0451\u0440\u0433\u0430\u0435\u0442 \u043b\u0430\u043f\u043a\u043e\u0439 \u2014 \u0441\u043d\u0438\u0442\u0441\u044f \u0438\u0433\u0440\u0430", "\u0421\u043f\u0438\u0442 \u0438 \u0432\u043e\u0440\u0447\u0438\u0442 \u0432\u043e \u0441\u043d\u0435", "\u0421\u043f\u0438\u0442, \u0438 \u0435\u043c\u0443 \u0441\u043d\u0438\u0442\u0441\u044f \u0442\u043e\u0440\u0442", "\u0421\u043f\u0438\u0442, \u0441\u0432\u0435\u0440\u043d\u0443\u0432\u0448\u0438\u0441\u044c \u043a\u043b\u0443\u0431\u043e\u0447\u043a\u043e\u043c"};
                return new String[]{(min % 2 == 0) ? "(-.-) zZ" : "(-_-) zzZ", t[ch]};
            }
            if (sleepy) {
                String[] t = {"\u0421\u043e\u043d\u043d\u044b\u0439, \u0441\u043a\u043e\u0440\u043e \u0441\u043f\u0430\u0442\u044c", "\u0413\u043b\u0430\u0437\u0430 \u0441\u043b\u0438\u043f\u0430\u044e\u0442\u0441\u044f\u2026", "\u041d\u0435 \u0445\u043e\u0447\u0435\u0442 \u0441\u043f\u0430\u0442\u044c, \u043d\u043e \u0437\u0435\u0432\u0430\u0435\u0442", "\u0421\u043e\u043d\u043d\u044b\u0439 \u0438 \u0435\u0449\u0451 \u0431\u043e\u043b\u0435\u0435 \u0432\u043e\u0440\u0447\u043b\u0438\u0432\u044b\u0439", "\u041f\u0435\u0440\u0435\u0434 \u0441\u043d\u043e\u043c \u043f\u0435\u0440\u0435\u043a\u0443\u0441\u0438\u0442\u044c \u0431\u044b", "\u0422\u0438\u0445\u043e\u043d\u044c\u043a\u043e \u0437\u0435\u0432\u0430\u0435\u0442"};
                return new String[]{"(\uffe3o\uffe3) .zZ", t[ch]};
            }
            if (ch == 4 && feedMin > 3 * 60) {
                return new String[]{"(\u00b0\u30ed\u00b0)", "\u0422\u0440\u0435\u0431\u0443\u0435\u0442 \u0435\u0434\u044b! \u0421\u0440\u043e\u0447\u043d\u043e!"};
            }
        }
        String[] m = moodBase(c);
        if (!active && (org.telegram.messenger.TelegyouLang.t("\u0412\u0441\u0451 \u0445\u043e\u0440\u043e\u0448\u043e").equals(m[1]) || org.telegram.messenger.TelegyouLang.t("\u0421\u043a\u0443\u0447\u0430\u0435\u0442").equals(m[1]) || org.telegram.messenger.TelegyouLang.t("\u0425\u043e\u0447\u0435\u0442 \u043f\u043e\u0438\u0433\u0440\u0430\u0442\u044c").equals(m[1]) || org.telegram.messenger.TelegyouLang.t("\u0414\u0443\u043c\u0430\u0435\u0442 \u043e \u0447\u0451\u043c-\u0442\u043e \u0432\u0430\u0436\u043d\u043e\u043c").equals(m[1]))) {
            String[] idle = CHAR_IDLE[ch];
            return new String[]{m[0], idle[(hour + cal.get(Calendar.DAY_OF_YEAR)) % idle.length]};
        }
        if (active && ch == 3 && "pet".equals(sp.getString("act", ""))) {
            return new String[]{"(\u00ac_\u00ac)", "\u041d\u0443 \u043b\u0430\u0434\u043d\u043e\u2026 \u043c\u043e\u0436\u043d\u043e \u0435\u0449\u0451 \u043f\u043e\u0433\u043b\u0430\u0434\u0438\u0442\u044c"};
        }
        if (active && ch == 5 && "pet".equals(sp.getString("act", ""))) {
            return new String[]{"(\u2044 \u2044>\u2044 \u25bd \u2044<\u2044 \u2044)", "\u0421\u043c\u0443\u0449\u0451\u043d\u043d\u043e \u043c\u0443\u0440\u043b\u044b\u0447\u0435\u0442"};
        }
        return m;
    }

    /** \u0411\u0430\u0437\u043e\u0432\u043e\u0435 \u043d\u0430\u0441\u0442\u0440\u043e\u0435\u043d\u0438\u0435: {\u0440\u043e\u0436\u0438\u0446\u0430, \u0442\u0435\u043a\u0441\u0442}. */
    public static String[] moodBase(Context c) {
        SharedPreferences sp = prefs(c);
        long now = System.currentTimeMillis();
        long lastPet = sp.getLong("last", 0);
        int combo = sp.getInt("combo", 0);
        long lastFeed = sp.getLong("last_feed", now);
        int feedCombo = sp.getInt("feed_combo", 0);
        String act = sp.getString("act", "");
        long actMin = (now - sp.getLong("act_time", 0)) / 60000L;
        long petMin = lastPet == 0 ? Long.MAX_VALUE : (now - lastPet) / 60000L;
        long feedMin = (now - lastFeed) / 60000L;
        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int day = cal.get(Calendar.DAY_OF_YEAR);
        boolean night = hour >= 23 || hour < 7;

        if (night && actMin < 2) {
            if ("feed".equals(act)) {
                return new String[]{"(o_o)", org.telegram.messenger.TelegyouLang.t("\u041d\u043e\u0447\u043d\u043e\u0439 \u043f\u0435\u0440\u0435\u043a\u0443\u0441. \u0422\u0441\u0441!")};
            }
            if ("pet".equals(act)) {
                return new String[]{"(=_=)", org.telegram.messenger.TelegyouLang.t("\u0421\u043e\u043d\u043d\u043e \u0432\u043e\u0440\u0447\u0438\u0442: \u0434\u0430\u0439 \u043f\u043e\u0441\u043f\u0430\u0442\u044c")};
            }
        }
        if ("feed".equals(act) && actMin < 3) {
            if (feedCombo >= 4) {
                return new String[]{"(>_<)", org.telegram.messenger.TelegyouLang.t("\u0411\u043e\u043b\u044c\u0448\u0435 \u043d\u0435 \u043b\u0435\u0437\u0435\u0442!")};
            }
            if (feedCombo >= 2) {
                return new String[]{"(*^\u03c9^*)", org.telegram.messenger.TelegyouLang.t("\u0414\u043e\u0431\u0430\u0432\u043a\u0430 \u2014 \u044d\u0442\u043e \u0441\u0447\u0430\u0441\u0442\u044c\u0435")};
            }
            return new String[]{"(^\uff5e^)", org.telegram.messenger.TelegyouLang.t("\u041d\u044f\u043c-\u043d\u044f\u043c, \u0441\u043f\u0430\u0441\u0438\u0431\u043e!")};
        }
        if ("pet".equals(act) && actMin < 3) {
            if (combo >= 8) {
                return new String[]{"(\u2665\u03c9\u2665)", org.telegram.messenger.TelegyouLang.t("\u0422\u0430\u0435\u0442 \u043e\u0442 \u043d\u0435\u0436\u043d\u043e\u0441\u0442\u0438")};
            }
            if (combo >= 5) {
                return new String[]{"(^3^) <3", org.telegram.messenger.TelegyouLang.t("\u041e\u0431\u043e\u0436\u0430\u0435\u0442 \u0442\u0435\u0431\u044f")};
            }
            if (combo >= 3) {
                return new String[]{"(^w^)", org.telegram.messenger.TelegyouLang.t("\u041c\u0443\u0440\u043b\u044b\u0447\u0435\u0442")};
            }
            return new String[]{"(^o^)", org.telegram.messenger.TelegyouLang.t("\u0421\u0447\u0430\u0441\u0442\u044c\u0435!")};
        }
        if (petMin < 20) {
            return new String[]{"(^\u203f^)", org.telegram.messenger.TelegyouLang.t("\u0414\u043e\u0432\u043e\u043b\u044c\u043d\u043e \u0443\u043b\u044b\u0431\u0430\u0435\u0442\u0441\u044f")};
        }
        if (night) {
            return new String[]{"(-.-) zZ", org.telegram.messenger.TelegyouLang.t("\u0421\u043f\u0438\u0442")};
        }
        if (feedMin > 12 * 60) {
            return new String[]{"(;_;)", org.telegram.messenger.TelegyouLang.t("\u041e\u0447\u0435\u043d\u044c \u0445\u043e\u0447\u0435\u0442 \u0435\u0441\u0442\u044c")};
        }
        if (feedMin > 6 * 60) {
            return new String[]{"(._.)", org.telegram.messenger.TelegyouLang.t("\u0423\u0440\u0447\u0438\u0442 \u0436\u0438\u0432\u043e\u0442\u0438\u043a. \u041f\u043e\u043a\u043e\u0440\u043c\u0438?")};
        }
        if (hour >= 7 && hour < 10 && petMin > 60) {
            return new String[]{"(o^\u25bd^o)", org.telegram.messenger.TelegyouLang.t("\u0414\u043e\u0431\u0440\u043e\u0435 \u0443\u0442\u0440\u043e!")};
        }
        if (petMin > 24 * 60) {
            return new String[]{"(T_T)", org.telegram.messenger.TelegyouLang.t("\u0413\u0440\u0443\u0441\u0442\u0438\u0442 \u0431\u0435\u0437 \u0442\u0435\u0431\u044f")};
        }
        if (petMin > 8 * 60) {
            return new String[]{"(o_O)", org.telegram.messenger.TelegyouLang.t("\u0416\u0434\u0451\u0442, \u043a\u043e\u0433\u0434\u0430 \u043f\u043e\u0433\u043b\u0430\u0434\u044f\u0442")};
        }
        if ((hour + day) % 6 == 0) {
            return new String[]{"(=^\uff65\u03c9\uff65^=)", org.telegram.messenger.TelegyouLang.t("\u0425\u043e\u0447\u0435\u0442 \u043f\u043e\u0438\u0433\u0440\u0430\u0442\u044c")};
        }
        if ((hour + day) % 7 == 0) {
            return new String[]{"(\u30fb_\u30fb?)", org.telegram.messenger.TelegyouLang.t("\u0414\u0443\u043c\u0430\u0435\u0442 \u043e \u0447\u0451\u043c-\u0442\u043e \u0432\u0430\u0436\u043d\u043e\u043c")};
        }
        if (hour >= 20) {
            return new String[]{"(\uffe3o\uffe3) .zZ", org.telegram.messenger.TelegyouLang.t("\u0417\u0435\u0432\u0430\u0435\u0442, \u0441\u043a\u043e\u0440\u043e \u0441\u043f\u0430\u0442\u044c")};
        }
        if (petMin > 3 * 60) {
            return new String[]{"(-_-)", org.telegram.messenger.TelegyouLang.t("\u0421\u043a\u0443\u0447\u0430\u0435\u0442")};
        }
        return new String[]{"(^_^)", org.telegram.messenger.TelegyouLang.t("\u0412\u0441\u0451 \u0445\u043e\u0440\u043e\u0448\u043e")};
    }

    private PendingIntent actionIntent(String action, int code) {
        Intent i = new Intent(this, NotificationsService.class);
        i.setAction(action);
        return PendingIntent.getService(this, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Telegyou", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, org.telegram.ui.LaunchActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String[] m = mood(this);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CHANNEL);
        int telegyouIcon = getResources().getIdentifier("telegyou_notify", "drawable", getPackageName());
        b.setSmallIcon(telegyouIcon != 0 ? telegyouIcon : R.drawable.notification);
        b.setOngoing(true);
        b.setAutoCancel(false);
        b.setOnlyAlertOnce(true);
        b.setShowWhen(false);
        b.setPriority(NotificationCompat.PRIORITY_LOW);
        b.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE);
        b.setContentIntent(openPi);
        b.setDeleteIntent(actionIntent(ACT_REPOST, 3));
        b.setContentTitle(m[0] + "  " + petName(this));
        b.setContentText(m[1]);
        b.addAction(0, org.telegram.messenger.TelegyouLang.t("\u041f\u043e\u0433\u043b\u0430\u0434\u0438\u0442\u044c"), actionIntent(ACT_PET, 1));
        b.addAction(0, org.telegram.messenger.TelegyouLang.t("\u041f\u043e\u043a\u043e\u0440\u043c\u0438\u0442\u044c"), actionIntent(ACT_FEED, 2));
        Notification n = b.build();
        n.flags |= Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR;
        return n;
    }

    private void goForeground() {
        try {
            Notification n = buildNotification();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(NOTIF_ID, n);
            }
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIF_ID, n);
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        tickHandler.removeCallbacks(tick);
        SharedPreferences preferences = MessagesController.getGlobalNotificationsSettings();
        if (preferences.getBoolean("pushService", true)) {
            Intent intent = new Intent("org.telegram.start");
            intent.setPackage(getPackageName());
            sendBroadcast(intent);
        }
    }
}
