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

/** Telegyou: постоянное уведомление с питомцем (telegyou_pet_v2). */
public class NotificationsService extends Service {

    private static final String CHANNEL = "telegyou_pet";
    private static final int NOTIF_ID = 7791;
    public static final String ACT_PET = "telegyou.PET";
    public static final String ACT_FEED = "telegyou.FEED";
    public static final String ACT_REFRESH = "telegyou.REFRESH";
    private static final String ACT_REPOST = "telegyou.REPOST";
    public static final String DEFAULT_NAME = "Пипа";

    private final Handler tickHandler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            goForeground();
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

    /** Настроение: {рожица, текст}. */
    public static String[] mood(Context c) {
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
                return new String[]{"(o_o)", "Ночной перекус. Тсс!"};
            }
            if ("pet".equals(act)) {
                return new String[]{"(=_=)", "Сонно ворчит: дай поспать"};
            }
        }
        if ("feed".equals(act) && actMin < 3) {
            if (feedCombo >= 4) {
                return new String[]{"(>_<)", "Больше не лезет!"};
            }
            if (feedCombo >= 2) {
                return new String[]{"(*^ω^*)", "Добавка — это счастье"};
            }
            return new String[]{"(^～^)", "Ням-ням, спасибо!"};
        }
        if ("pet".equals(act) && actMin < 3) {
            if (combo >= 8) {
                return new String[]{"(♥ω♥)", "Тает от нежности"};
            }
            if (combo >= 5) {
                return new String[]{"(^3^) <3", "Обожает тебя"};
            }
            if (combo >= 3) {
                return new String[]{"(^w^)", "Мурлычет"};
            }
            return new String[]{"(^o^)", "Счастье!"};
        }
        if (petMin < 20) {
            return new String[]{"(^‿^)", "Довольно улыбается"};
        }
        if (night) {
            return new String[]{"(-.-) zZ", "Спит"};
        }
        if (feedMin > 12 * 60) {
            return new String[]{"(;_;)", "Очень хочет есть"};
        }
        if (feedMin > 6 * 60) {
            return new String[]{"(._.)", "Урчит животик. Покорми?"};
        }
        if (hour >= 7 && hour < 10 && petMin > 60) {
            return new String[]{"(o^▽^o)", "Доброе утро!"};
        }
        if (petMin > 24 * 60) {
            return new String[]{"(T_T)", "Грустит без тебя"};
        }
        if (petMin > 8 * 60) {
            return new String[]{"(o_O)", "Ждёт, когда погладят"};
        }
        if ((hour + day) % 6 == 0) {
            return new String[]{"(=^･ω･^=)", "Хочет поиграть"};
        }
        if ((hour + day) % 7 == 0) {
            return new String[]{"(・_・?)", "Думает о чём-то важном"};
        }
        if (hour >= 20) {
            return new String[]{"(￣o￣) .zZ", "Зевает, скоро спать"};
        }
        if (petMin > 3 * 60) {
            return new String[]{"(-_-)", "Скучает"};
        }
        return new String[]{"(^_^)", "Всё хорошо"};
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
        b.addAction(0, "Погладить", actionIntent(ACT_PET, 1));
        b.addAction(0, "Покормить", actionIntent(ACT_FEED, 2));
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
