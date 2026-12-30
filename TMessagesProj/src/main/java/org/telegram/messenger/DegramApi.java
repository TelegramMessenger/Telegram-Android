package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.tgnet.TLRPC;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Client of the DeGram backend (see backend/). Sends only account metadata:
 * Telegram user ids, username, first name, app version, device model. No messages, no phone numbers.
 */
public class DegramApi {

    public static final String BASE_URL = "https://helpful-barracuda-25.eu-west-1.convex.site";
    public static final String APP_VERSION = "degram-1.0";

    private static final String PREFS = "degram_server";
    private static final long REGISTER_INTERVAL = 30 * 60 * 1000L;

    private static boolean scheduled;
    private static long lastRegister;

    public interface Callback {
        void onResult(JSONObject json, String error);
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Cheap, can be called often (e.g. for every loaded account): registers once after a short delay. */
    public static void scheduleRegister() {
        synchronized (DegramApi.class) {
            if (scheduled) {
                return;
            }
            scheduled = true;
        }
        Utilities.globalQueue.postRunnable(() -> {
            synchronized (DegramApi.class) {
                scheduled = false;
            }
            try {
                doRegister(false);
            } catch (Exception e) {
                FileLog.e(e);
            }
        }, 8000);
    }

    /** Forces a registration (e.g. after a purchase) and runs onDone on the UI thread. */
    public static void refresh(Runnable onDone) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                doRegister(true);
            } catch (Exception e) {
                FileLog.e(e);
            }
            if (onDone != null) {
                AndroidUtilities.runOnUIThread(onDone);
            }
        });
    }

    private static void doRegister(boolean force) throws Exception {
        long now = System.currentTimeMillis();
        if (!force && now - lastRegister < REGISTER_INTERVAL) {
            return;
        }
        int primary = -1;
        JSONArray ids = new JSONArray();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            UserConfig config = UserConfig.getInstance(a);
            if (config.isClientActivated()) {
                ids.put(config.getClientUserId());
                if (primary < 0) {
                    primary = a;
                }
            }
        }
        if (primary < 0) {
            return;
        }
        if (UserConfig.selectedAccount >= 0 && UserConfig.selectedAccount < UserConfig.MAX_ACCOUNT_COUNT
                && UserConfig.getInstance(UserConfig.selectedAccount).isClientActivated()) {
            primary = UserConfig.selectedAccount;
        }
        UserConfig config = UserConfig.getInstance(primary);
        TLRPC.User user = config.getCurrentUser();
        JSONObject body = new JSONObject();
        body.put("tgUserId", config.getClientUserId());
        if (user != null) {
            if (user.username != null) {
                body.put("username", user.username);
            }
            if (user.first_name != null) {
                body.put("firstName", user.first_name);
            }
        }
        body.put("appVersion", APP_VERSION);
        body.put("device", Build.MANUFACTURER + " " + Build.MODEL);
        body.put("accountIds", ids);

        JSONObject res = request("/api/register", body);
        lastRegister = now;
        long until = res.optLong("premiumUntil", 0);
        DegramPremium.setUntil(res.optBoolean("premium", false) ? (until == 0 ? -1 : until) : 0);
        prefs().edit().putString("settings", res.toString()).apply();
    }

    public static JSONObject getSettings() {
        try {
            String s = prefs().getString("settings", null);
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    public static JSONArray getPlans() {
        JSONObject s = getSettings();
        return s == null ? null : s.optJSONArray("plans");
    }

    /** method: "stars" or "gram". */
    public static void createPayment(long tgUserId, String planId, String method, Callback cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("tgUserId", tgUserId);
            body.put("planId", planId);
            body.put("method", method);
            post("/api/pay/create", body, cb);
        } catch (Exception e) {
            cb.onResult(null, "bad_request");
        }
    }

    public static void payStatus(String code, Callback cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("code", code);
            post("/api/pay/status", body, cb);
        } catch (Exception e) {
            cb.onResult(null, "bad_request");
        }
    }

    public static void post(String path, JSONObject body, Callback cb) {
        Utilities.globalQueue.postRunnable(() -> {
            JSONObject json = null;
            String error = null;
            try {
                json = request(path, body);
            } catch (Exception e) {
                error = e.getMessage() == null ? "network" : e.getMessage();
            }
            JSONObject finalJson = json;
            String finalError = error;
            AndroidUtilities.runOnUIThread(() -> cb.onResult(finalJson, finalError));
        });
    }

    private static JSONObject request(String path, JSONObject body) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(BASE_URL + path).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            byte[] data = body.toString().getBytes("UTF-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(data);
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            if (is != null) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                is.close();
            }
            JSONObject json = new JSONObject(bos.toString("UTF-8"));
            if (code >= 400) {
                throw new Exception(json.optString("error", "http_" + code));
            }
            return json;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
