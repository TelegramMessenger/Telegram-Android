package org.telegram.messenger.lan;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;

import org.telegram.messenger.R;
import org.telegram.ui.LaunchActivity;

public class LanServerService extends Service {
    public static final String CHANNEL_ID = "lan_server";

    public static void start(Context context) {
        Intent intent = new Intent(context, LanServerService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, LanServerService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        LanServerManager.getInstance().start();
        startForeground(7001, buildNotification());
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        "LAN server",
                        NotificationManager.IMPORTANCE_LOW
                );
                channel.setDescription("Keeps the local LAN server running");
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        LanServerManager server = LanServerManager.getInstance();
        Intent launchIntent = new Intent(this, LaunchActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                7001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        ? PendingIntent.FLAG_IMMUTABLE : 0)
        );
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.call_custom_notification_icon)
                .setContentTitle("LAN server running")
                .setContentText(server.getServerUrl())
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        LanServerManager manager = LanServerManager.getInstance();
        if (!manager.isRunning()) {
            manager.start();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        LanServerManager.getInstance().stop();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
