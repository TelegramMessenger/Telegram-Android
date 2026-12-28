package org.telegram.polygram;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class PolyLic {

    public static final String PREFS = "polygram";

    private static final long TTL = 10L * 60L * 1000L;
    private static final String API =
            "https://wieqpolygram.davidfreudin.workers.dev/api/lic?uid=";

    public static boolean licActive(Context ctx) {
        if (ctx == null) return true;

        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long until = p.getLong("lic_until", 0L);
        long checked = p.getLong("lic_checked", 0L);

        if (now - checked > TTL) {
            final SharedPreferences prefs = p;
            final String uid = p.getString("lic_uid", "");
            if (uid != null && uid.length() > 0) {
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        refresh(prefs, uid);
                    }
                }).start();
            }
        }
        return until > now;
    }

    private static void refresh(SharedPreferences p, String uid) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(API + uid).openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(5000);
            if (c.getResponseCode() != 200) return;

            BufferedReader r = new BufferedReader(
                    new InputStreamReader(c.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();

            String s = sb.toString();

            boolean active = s.contains("\"active\":true");
            long until = 0L;
            int i = s.indexOf("\"until\":");
            if (i >= 0) {
                int j = i + 8;
                int k = j;
                while (k < s.length() && Character.isDigit(s.charAt(k))) k++;
                if (k > j) {
                    long v = Long.parseLong(s.substring(j, k));
                    if (v > 0 && v < 100000000000L) v *= 1000L;
                    until = v;
                }
            }
            if (!active) until = 0L;

            p.edit()
                    .putLong("lic_until", until)
                    .putLong("lic_checked", System.currentTimeMillis())
                    .apply();
        } catch (Throwable ignored) {
            // офлайн — остаётся последний кэш
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
