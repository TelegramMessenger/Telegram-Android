package org.telegram.messenger.lan;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import org.telegram.messenger.ApplicationLoader;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.io.File;
import java.io.FileInputStream;
import java.util.List;

public final class LanClientManager {
    private static volatile LanClientManager instance;

    public static LanClientManager getInstance() {
        LanClientManager result = instance;
        if (result == null) {
            synchronized (LanClientManager.class) {
                result = instance;
                if (result == null) {
                    result = instance = new LanClientManager(ApplicationLoader.applicationContext);
                }
            }
        }
        return result;
    }

    public static final class Message {
        public String id;
        public String userId;
        public String name;
        public String text;
        public long createdAt;
        public String kind;
        public String mediaId;
        public String mediaName;
        public String mediaMime;
        public long mediaSize;
        public long duration;
        public String giftName;
    }

    public static final class Gift {
        public String id;
        public String name;
        public long price;
        public String emoji;
        public String description;
    }

    public static final class Community {
        public String id;
        public String type;
        public String title;
        public String username;
        public String description;
        public String ownerId;
        public java.util.List<String> memberIds;
    }

    private final Context context;
    private final Gson gson = new Gson();

    private LanClientManager(Context context) {
        this.context = context.getApplicationContext();
    }

    private SharedPreferences preferences() {
        return context.getSharedPreferences("lan_client", Context.MODE_PRIVATE);
    }

    public String getServerUrl() {
        return preferences().getString("server_url", "");
    }

    public String getToken() {
        return preferences().getString("token", "");
    }

    public void setServerUrl(String url) {
        preferences().edit().putString("server_url", normalizeUrl(url)).apply();
    }

    public void clearSession() {
        preferences().edit().remove("token").remove("name").remove("user_id").apply();
    }

    public String getName() {
        return preferences().getString("name", "");
    }

    public JsonObject register(String url, String name, String password) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("name", name);
        body.addProperty("password", password);
        JsonObject result = request(normalizeUrl(url) + "/api/register", "POST", body, null);
        if (result.has("id")) {
            setServerUrl(url);
        }
        return result;
    }

    public JsonObject login(String url, String name, String password) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("name", name);
        body.addProperty("password", password);
        JsonObject result = request(normalizeUrl(url) + "/api/login", "POST", body, null);
        preferences().edit()
                .putString("server_url", normalizeUrl(url))
                .putString("token", result.get("token").getAsString())
                .putString("name", result.get("name").getAsString())
                .putString("user_id", result.get("id").getAsString())
                .putString("username", result.has("username") ? result.get("username").getAsString() : "")
                .putString("bio", result.has("bio") ? result.get("bio").getAsString() : "")
                .apply();
        return result;
    }

    public JsonObject getProfile() throws Exception {
        return JsonParser.parseString(rawRequest(getServerUrl() + "/api/profile/me", "GET", null, getToken()))
                .getAsJsonObject();
    }

    public JsonObject updateProfile(String name, String username, String bio, String avatarMediaId) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("name", name);
        body.addProperty("username", username);
        body.addProperty("bio", bio);
        if (avatarMediaId != null) {
            body.addProperty("avatarMediaId", avatarMediaId);
        }
        JsonObject result = request(getServerUrl() + "/api/profile", "POST", body, getToken());
        preferences().edit()
                .putString("name", result.get("name").getAsString())
                .putString("username", result.has("username") ? result.get("username").getAsString() : "")
                .apply();
        return result;
    }

    public List<Gift> getGifts() throws Exception {
        String json = rawRequest(getServerUrl() + "/api/catalog/gifts", "GET", null, getToken());
        return gson.fromJson(json, new TypeToken<List<Gift>>() { }.getType());
    }

    public List<Community> getCommunities() throws Exception {
        String json = rawRequest(getServerUrl() + "/api/communities", "GET", null, getToken());
        return gson.fromJson(json, new TypeToken<List<Community>>() { }.getType());
    }

    public JsonObject createCommunity(String type, String title, String username, String description) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("type", type);
        body.addProperty("title", title);
        body.addProperty("username", username);
        body.addProperty("description", description);
        return request(getServerUrl() + "/api/communities", "POST", body, getToken());
    }

    public JsonObject joinCommunity(String communityId) throws Exception {
        return request(getServerUrl() + "/api/communities/join/" + communityId, "POST", null, getToken());
    }

    public List<Message> getMessages() throws Exception {
        JsonObject noBody = null;
        String json = rawRequest(getServerUrl() + "/api/messages", "GET", null, getToken());
        return gson.fromJson(json, new TypeToken<List<Message>>() { }.getType());
    }

    public JsonObject sendMessage(String text) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("text", text);
        return request(getServerUrl() + "/api/messages", "POST", body, getToken());
    }

    public JsonObject uploadMedia(File file, String mime) throws Exception {
        if (!file.isFile() || file.length() <= 0 || file.length() > 100 * 1024 * 1024) {
            throw new IllegalArgumentException("Media must be 1-100 MB");
        }
        HttpURLConnection connection = (HttpURLConnection) new URL(getServerUrl() + "/api/media").openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(120000);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Content-Type", mime == null ? "application/octet-stream" : mime);
        connection.setRequestProperty("X-LAN-Token", getToken());
        connection.setFixedLengthStreamingMode(file.length());
        try (OutputStream output = connection.getOutputStream();
             FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) >= 0) {
                if (count == 0) {
                    continue;
                }
                output.write(buffer, 0, count);
            }
        }
        int code = connection.getResponseCode();
        InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
        if (stream == null) {
            throw new IllegalStateException("HTTP " + code);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder result = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line);
            }
            if (code >= 400) {
                throw new IllegalStateException(result.toString());
            }
            return JsonParser.parseString(result.toString()).getAsJsonObject();
        } finally {
            connection.disconnect();
        }
    }

    public JsonObject sendTypedMessage(String kind, String mediaId, String mediaName,
                                       String mediaMime, long mediaSize, long duration,
                                       String giftName, String text) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("kind", kind);
        if (mediaId != null) body.addProperty("mediaId", mediaId);
        if (mediaName != null) body.addProperty("mediaName", mediaName);
        if (mediaMime != null) body.addProperty("mediaMime", mediaMime);
        if (mediaSize > 0) body.addProperty("mediaSize", mediaSize);
        if (duration > 0) body.addProperty("duration", duration);
        if (giftName != null) body.addProperty("giftName", giftName);
        if (text != null) body.addProperty("text", text);
        return request(getServerUrl() + "/api/messages", "POST", body, getToken());
    }

    public JsonObject getStarsBalance() throws Exception {
        return JsonParser.parseString(rawRequest(getServerUrl() + "/api/stars/balance", "GET", null, getToken()))
                .getAsJsonObject();
    }

    public JsonObject transferStars(String recipientName, long amount) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("to", recipientName);
        body.addProperty("amount", amount);
        return request(getServerUrl() + "/api/stars/transfer", "POST", body, getToken());
    }

    public String getStarsHistoryJson() throws Exception {
        return rawRequest(getServerUrl() + "/api/stars/history", "GET", null, getToken());
    }

    private JsonObject request(String url, String method, JsonObject body, String token) throws Exception {
        return JsonParser.parseString(rawRequest(url, method, body, token)).getAsJsonObject();
    }

    private String rawRequest(String url, String method, JsonObject body, String token) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);
        connection.setRequestMethod(method);
        connection.setRequestProperty("Accept", "application/json");
        if (token != null && !token.isEmpty()) {
            connection.setRequestProperty("X-LAN-Token", token);
        }
        if (body != null) {
            byte[] data = gson.toJson(body).getBytes(StandardCharsets.UTF_8);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setFixedLengthStreamingMode(data.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(data);
            }
        }

        int code = connection.getResponseCode();
        InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
        if (stream == null) {
            throw new IllegalStateException("HTTP " + code);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder result = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line);
            }
            if (code >= 400) {
                throw new IllegalStateException(result.toString());
            }
            return result.toString();
        } finally {
            connection.disconnect();
        }
    }

    public static String normalizeUrl(String url) {
        String value = url == null ? "" : url.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }
}
