package org.telegram.messenger.lan;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import org.telegram.messenger.ApplicationLoader;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoWSD;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LanServerManager {
    public static final int DEFAULT_PORT = 8080;

    private static volatile LanServerManager instance;

    public static LanServerManager getInstance() {
        LanServerManager result = instance;
        if (result == null) {
            synchronized (LanServerManager.class) {
                result = instance;
                if (result == null) {
                    result = instance = new LanServerManager(ApplicationLoader.applicationContext);
                }
            }
        }
        return result;
    }

    public static final class User {
        public String id;
        public String name;
        public String passwordSalt;
        public String passwordHash;
        public String status;
        public long createdAt;
        public String token;
        public long stars;
        public String username;
        public String bio;
        public String avatarMediaId;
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

    public static final class StarTransaction {
        public String id;
        public String type;
        public String fromUserId;
        public String toUserId;
        public long amount;
        public long createdAt;
        public String note;
    }

    public static final class Gift {
        public String id;
        public String name;
        public long price;
        public String emoji;
        public String description;
        public long createdAt;
    }

    public static final class Community {
        public String id;
        public String type;
        public String title;
        public String username;
        public String description;
        public String ownerId;
        public final List<String> memberIds = new ArrayList<>();
        public long createdAt;
    }

    private final Context context;
    private final Gson gson = new Gson();
    private final SecureRandom random = new SecureRandom();
    private final Map<String, NanoWSD.WebSocket> sockets = new ConcurrentHashMap<>();
    private final Object stateLock = new Object();
    private final List<User> users = new ArrayList<>();
    private final List<Message> messages = new ArrayList<>();
    private final List<StarTransaction> starTransactions = new ArrayList<>();
    private final List<Gift> gifts = new ArrayList<>();
    private final List<Community> communities = new ArrayList<>();
    private LanHttpServer server;
    private int port = DEFAULT_PORT;
    private File mediaDirectory;

    private LanServerManager(Context context) {
        this.context = context.getApplicationContext();
        mediaDirectory = new File(context.getFilesDir(), "lan_server/media");
        if (!mediaDirectory.exists()) {
            mediaDirectory.mkdirs();
        }
        loadState();
        port = getPreferences().getInt("lan_server_http_port", DEFAULT_PORT);
    }

    private SharedPreferences getPreferences() {
        return context.getSharedPreferences("lan_server", Context.MODE_PRIVATE);
    }

    public boolean isRunning() {
        LanHttpServer current = server;
        return current != null && current.isAlive();
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid port");
        }
        this.port = port;
        getPreferences().edit().putInt("lan_server_http_port", port).apply();
    }

    public String getLanAddress() {
        try {
            ArrayList<InetAddress> addresses = new ArrayList<>();
            java.util.Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                if (networkInterface.isLoopback() || !networkInterface.isUp()) {
                    continue;
                }
                java.util.Enumeration<InetAddress> inetAddresses = networkInterface.getInetAddresses();
                while (inetAddresses.hasMoreElements()) {
                    InetAddress address = inetAddresses.nextElement();
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                        addresses.add(address);
                    }
                }
            }
            for (InetAddress address : addresses) {
                String value = address.getHostAddress();
                if (value != null && (value.startsWith("192.168.") || value.startsWith("10.") || value.startsWith("172."))) {
                    return value;
                }
            }
            if (!addresses.isEmpty()) {
                return addresses.get(0).getHostAddress();
            }
        } catch (Exception ignore) {
        }
        return "127.0.0.1";
    }

    public String getServerUrl() {
        return "http://" + getLanAddress() + ":" + port;
    }

    public synchronized void start() {
        if (isRunning()) {
            return;
        }
        server = new LanHttpServer(port);
        try {
            server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false);
        } catch (IOException e) {
            server = null;
            throw new IllegalStateException("Cannot start LAN server", e);
        }
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop();
            server = null;
        }
        for (NanoWSD.WebSocket socket : sockets.values()) {
            try {
                socket.close(NanoWSD.WebSocketFrame.CloseCode.NormalClosure, "Server stopped", false);
            } catch (IOException ignore) {
            }
        }
        sockets.clear();
    }

    public List<User> getPendingUsers() {
        synchronized (stateLock) {
            List<User> result = new ArrayList<>();
            for (User user : users) {
                if ("pending".equals(user.status)) {
                    result.add(copy(user));
                }
            }
            return result;
        }
    }

    public List<User> getApprovedUsers() {
        synchronized (stateLock) {
            List<User> result = new ArrayList<>();
            for (User user : users) {
                if ("approved".equals(user.status)) {
                    result.add(copy(user));
                }
            }
            return result;
        }
    }

    public List<Gift> getGifts() {
        synchronized (stateLock) {
            ensureDefaultGifts();
            List<Gift> result = new ArrayList<>();
            for (Gift gift : gifts) {
                result.add(copy(gift));
            }
            return result;
        }
    }

    public Gift createGift(String name, long price, String emoji, String description) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Gift name is required");
        }
        if (price <= 0) {
            throw new IllegalArgumentException("Gift price must be positive");
        }
        if (emoji == null || emoji.trim().isEmpty()) {
            throw new IllegalArgumentException("Gift emoji is required");
        }
        synchronized (stateLock) {
            for (Gift gift : gifts) {
                if (gift.name.equalsIgnoreCase(name.trim())) {
                    throw new IllegalArgumentException("Gift name already exists");
                }
            }
            Gift gift = new Gift();
            gift.id = UUID.randomUUID().toString();
            gift.name = name.trim();
            gift.price = price;
            gift.emoji = emoji.trim();
            gift.description = description == null ? "" : description.trim();
            gift.createdAt = System.currentTimeMillis();
            gifts.add(gift);
            saveState();
            broadcast("gift_created", gift.id);
            return copy(gift);
        }
    }

    private void ensureDefaultGifts() {
        if (!gifts.isEmpty()) {
            return;
        }
        addDefaultGift("Red Rose", 5, "🌹", "A red rose");
        addDefaultGift("Gift Box", 10, "🎁", "A surprise gift");
        addDefaultGift("Teddy Bear", 25, "🧸", "A teddy bear");
        addDefaultGift("Cake", 50, "🎂", "A celebration cake");
        addDefaultGift("Gold Star", 100, "⭐", "A golden star");
    }

    private void addDefaultGift(String name, long price, String emoji, String description) {
        Gift gift = new Gift();
        gift.id = UUID.randomUUID().toString();
        gift.name = name;
        gift.price = price;
        gift.emoji = emoji;
        gift.description = description;
        gift.createdAt = System.currentTimeMillis();
        gifts.add(gift);
    }

    public Community createCommunity(String type, String title, String username,
                                      String description, String ownerId) {
        if (!"group".equals(type) && !"channel".equals(type)) {
            throw new IllegalArgumentException("Community type must be group or channel");
        }
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Title is required");
        }
        synchronized (stateLock) {
            String normalizedUsername = normalizeUsername(username);
            if (!normalizedUsername.isEmpty()) {
                for (Community community : communities) {
                    if (normalizedUsername.equalsIgnoreCase(community.username)) {
                        throw new IllegalArgumentException("Community username already exists");
                    }
                }
            }
            Community community = new Community();
            community.id = UUID.randomUUID().toString();
            community.type = type;
            community.title = title.trim();
            community.username = normalizedUsername;
            community.description = description == null ? "" : description.trim();
            community.ownerId = ownerId;
            community.memberIds.clear();
            if (ownerId != null) {
                community.memberIds.add(ownerId);
            }
            community.createdAt = System.currentTimeMillis();
            communities.add(community);
            saveState();
            broadcast("community_created", community.id);
            return copy(community);
        }
    }

    public List<Community> getCommunities() {
        synchronized (stateLock) {
            List<Community> result = new ArrayList<>();
            for (Community community : communities) {
                result.add(copy(community));
            }
            return result;
        }
    }

    public Community joinCommunity(String communityId, String userId) {
        synchronized (stateLock) {
            for (Community community : communities) {
                if (communityId.equals(community.id)) {
                    if (!community.memberIds.contains(userId)) {
                        community.memberIds.add(userId);
                        saveState();
                        broadcast("community_joined", community.id);
                    }
                    return copy(community);
                }
            }
        }
        throw new IllegalArgumentException("Community not found");
    }

    public void updateProfile(User profile) {
        if (profile == null) {
            throw new IllegalArgumentException("Profile is required");
        }
        synchronized (stateLock) {
            for (User user : users) {
                if (profile.id.equals(user.id)) {
                    String normalizedUsername = normalizeUsername(profile.username);
                    if (!normalizedUsername.isEmpty()) {
                        for (User other : users) {
                            if (!other.id.equals(user.id) && normalizedUsername.equalsIgnoreCase(other.username)) {
                                throw new IllegalArgumentException("Username already exists");
                            }
                        }
                        for (Community community : communities) {
                            if (normalizedUsername.equalsIgnoreCase(community.username)) {
                                throw new IllegalArgumentException("Username is used by a community");
                            }
                        }
                    }
                    if (profile.name != null && !profile.name.trim().isEmpty()) {
                        user.name = profile.name.trim();
                    }
                    user.username = normalizedUsername;
                    user.bio = profile.bio == null ? "" : profile.bio.trim();
                    user.avatarMediaId = profile.avatarMediaId;
                    saveState();
                    broadcast("profile_updated", user.id);
                    return;
                }
            }
        }
        throw new IllegalArgumentException("User not found");
    }

    public List<Message> getMessages() {
        synchronized (stateLock) {
            List<Message> result = new ArrayList<>();
            for (Message message : messages) {
                result.add(copy(message));
            }
            return result;
        }
    }

    public void approveUser(String id) {
        synchronized (stateLock) {
            for (User user : users) {
                if (id.equals(user.id)) {
                    user.status = "approved";
                    saveState();
                    broadcast("user_approved", user.id);
                    return;
                }
            }
        }
    }

    public void rejectUser(String id) {
        synchronized (stateLock) {
            User removed = null;
            for (User user : users) {
                if (id.equals(user.id)) {
                    removed = user;
                    break;
                }
            }
            if (removed != null) {
                users.remove(removed);
                saveState();
                broadcast("user_rejected", removed.id);
            }
        }
    }

    private void loadState() {
        String usersJson = getPreferences().getString("users", "[]");
        String messagesJson = getPreferences().getString("messages", "[]");
        String starTransactionsJson = getPreferences().getString("star_transactions", "[]");
        String giftsJson = getPreferences().getString("gifts", "[]");
        String communitiesJson = getPreferences().getString("communities", "[]");
        synchronized (stateLock) {
            users.clear();
            users.addAll(gson.fromJson(usersJson, new TypeToken<List<User>>() { }.getType()));
            messages.clear();
            messages.addAll(gson.fromJson(messagesJson, new TypeToken<List<Message>>() { }.getType()));
            starTransactions.clear();
            starTransactions.addAll(gson.fromJson(starTransactionsJson, new TypeToken<List<StarTransaction>>() { }.getType()));
            gifts.clear();
            gifts.addAll(gson.fromJson(giftsJson, new TypeToken<List<Gift>>() { }.getType()));
            communities.clear();
            communities.addAll(gson.fromJson(communitiesJson, new TypeToken<List<Community>>() { }.getType()));
        }
    }

    private void saveState() {
        getPreferences().edit()
                .putString("users", gson.toJson(users))
                .putString("messages", gson.toJson(messages))
                .putString("star_transactions", gson.toJson(starTransactions))
                .putString("gifts", gson.toJson(gifts))
                .putString("communities", gson.toJson(communities))
                .apply();
    }

    private User register(String name, String password) {
        String normalized = name.trim();
        if (normalized.isEmpty() || normalized.length() > 64) {
            throw new IllegalArgumentException("Invalid name");
        }
        if (password == null || password.length() < 4 || password.length() > 128) {
            throw new IllegalArgumentException("Password must contain 4-128 characters");
        }
        synchronized (stateLock) {
            for (User user : users) {
                if (normalized.equalsIgnoreCase(user.name) && !"rejected".equals(user.status)) {
                    throw new IllegalArgumentException("Name already exists");
                }
            }
            String salt = randomHex(16);
            User user = new User();
            user.id = UUID.randomUUID().toString();
            user.name = normalized;
            user.passwordSalt = salt;
            user.passwordHash = sha256(salt + "\n" + password);
            user.status = "pending";
            user.createdAt = System.currentTimeMillis();
            user.stars = 100;
            users.add(user);
            saveState();
            broadcast("user_pending", user.id);
            return copy(user);
        }
    }

    private User login(String name, String password) {
        String normalized = name.trim();
        synchronized (stateLock) {
            for (User user : users) {
                if (normalized.equalsIgnoreCase(user.name)) {
                    if (!sha256(user.passwordSalt + "\n" + password).equals(user.passwordHash)) {
                        throw new SecurityException("Invalid password");
                    }
                    if (!"approved".equals(user.status)) {
                        throw new IllegalStateException("Account is " + user.status);
                    }
                    user.token = randomHex(32);
                    saveState();
                    return copy(user);
                }
            }
        }
        throw new IllegalArgumentException("Unknown user");
    }

    private User requireUser(NanoHTTPD.IHTTPSession session) {
        String token = session.getHeaders().get("x-lan-token");
        if (token == null) {
            throw new SecurityException("Missing token");
        }
        synchronized (stateLock) {
            for (User user : users) {
                if (token.equals(user.token) && "approved".equals(user.status)) {
                    return user;
                }
            }
        }
        throw new SecurityException("Invalid token");
    }

    private JsonObject starsStatus(NanoHTTPD.IHTTPSession session) {
        User user = requireUser(session);
        JsonObject result = new JsonObject();
        result.addProperty("balance", user.stars);
        result.addProperty("userId", user.id);
        return result;
    }

    private JsonObject transferStars(NanoHTTPD.IHTTPSession session, JsonObject body) {
        User sender = requireUser(session);
        String targetName = body.has("to") ? body.get("to").getAsString().trim() : "";
        long amount = body.has("amount") ? body.get("amount").getAsLong() : 0;
        if (targetName.isEmpty()) {
            throw new IllegalArgumentException("Recipient is required");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        synchronized (stateLock) {
            if (sender.stars < amount) {
                throw new IllegalArgumentException("Insufficient Stars");
            }
            User recipient = null;
            for (User user : users) {
                if ("approved".equals(user.status) && targetName.equalsIgnoreCase(user.name)) {
                    recipient = user;
                    break;
                }
            }
            if (recipient == null) {
                throw new IllegalArgumentException("Recipient not found");
            }
            if (recipient.id.equals(sender.id)) {
                throw new IllegalArgumentException("Cannot transfer to yourself");
            }
            sender.stars -= amount;
            recipient.stars += amount;
            addStarTransaction("transfer", sender.id, recipient.id, amount, "");
            saveState();
            broadcast("stars_update", recipient.id);
            broadcast("stars_update", sender.id);
        }
        JsonObject result = new JsonObject();
        result.addProperty("balance", sender.stars);
        result.addProperty("sent", amount);
        result.addProperty("to", targetName);
        return result;
    }

    private List<StarTransaction> getStarHistory(NanoHTTPD.IHTTPSession session) {
        User user = requireUser(session);
        synchronized (stateLock) {
            List<StarTransaction> result = new ArrayList<>();
            for (StarTransaction transaction : starTransactions) {
                if (user.id.equals(transaction.fromUserId) || user.id.equals(transaction.toUserId)) {
                    result.add(transaction);
                }
            }
            Collections.reverse(result);
            return result;
        }
    }

    public void grantStars(String userId, long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        synchronized (stateLock) {
            for (User user : users) {
                if (userId.equals(user.id)) {
                    user.stars += amount;
                    addStarTransaction("grant", null, user.id, amount, "Admin grant");
                    saveState();
                    broadcast("stars_update", user.id);
                    return;
                }
            }
        }
        throw new IllegalArgumentException("User not found");
    }

    private void addStarTransaction(String type, String fromUserId, String toUserId, long amount, String note) {
        StarTransaction transaction = new StarTransaction();
        transaction.id = UUID.randomUUID().toString();
        transaction.type = type;
        transaction.fromUserId = fromUserId;
        transaction.toUserId = toUserId;
        transaction.amount = amount;
        transaction.createdAt = System.currentTimeMillis();
        transaction.note = note;
        starTransactions.add(transaction);
        while (starTransactions.size() > 1000) {
            starTransactions.remove(0);
        }
    }

    private Message sendMessage(NanoHTTPD.IHTTPSession session, String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Empty message");
        }
        if (text.length() > 4000) {
            throw new IllegalArgumentException("Message is too long");
        }
        User user = requireUser(session);
        synchronized (stateLock) {
            Message message = new Message();
            message.id = UUID.randomUUID().toString();
            message.userId = user.id;
            message.name = user.name;
            message.text = text.trim();
            message.createdAt = System.currentTimeMillis();
            messages.add(message);
            while (messages.size() > 500) {
                messages.remove(0);
            }
            saveState();
            broadcast("message", gson.toJson(copy(message)));
            return copy(message);
        }
    }

    private Message sendTypedMessage(NanoHTTPD.IHTTPSession session, JsonObject body) {
        User user = requireUser(session);
        String kind = body.has("kind") ? body.get("kind").getAsString() : "text";
        if (!isSupportedKind(kind)) {
            throw new IllegalArgumentException("Unsupported message kind");
        }
        long giftCost = 0;
        if ("gift".equals(kind)) {
            String giftName = body.has("giftName") ? body.get("giftName").getAsString() : "";
            giftCost = giftCost(giftName);
            synchronized (stateLock) {
                if (user.stars < giftCost) {
                    throw new IllegalArgumentException("Insufficient Stars");
                }
                user.stars -= giftCost;
                addStarTransaction("gift", user.id, null, giftCost, giftName);
                saveState();
                broadcast("stars_update", user.id);
            }
        }
        synchronized (stateLock) {
            Message message = new Message();
            message.id = UUID.randomUUID().toString();
            message.userId = user.id;
            message.name = user.name;
            message.text = body.has("text") ? body.get("text").getAsString() : "";
            message.kind = kind;
            message.createdAt = System.currentTimeMillis();
            if (body.has("mediaId")) {
                message.mediaId = body.get("mediaId").getAsString();
            }
            if (body.has("mediaName")) {
                message.mediaName = body.get("mediaName").getAsString();
            }
            if (body.has("mediaMime")) {
                message.mediaMime = body.get("mediaMime").getAsString();
            }
            if (body.has("mediaSize")) {
                message.mediaSize = body.get("mediaSize").getAsLong();
            }
            if (body.has("duration")) {
                message.duration = body.get("duration").getAsLong();
            }
            if (body.has("giftName")) {
                message.giftName = body.get("giftName").getAsString();
            }
            if (isMediaKind(kind) && !"sticker".equals(kind) && (message.mediaId == null || !mediaFile(message.mediaId).isFile())) {
                throw new IllegalArgumentException("Media is missing");
            }
            if ("sticker".equals(kind) && message.mediaId != null && !mediaFile(message.mediaId).isFile()) {
                throw new IllegalArgumentException("Media is missing");
            }
            if ("gift".equals(kind) && (message.giftName == null || message.giftName.trim().isEmpty())) {
                throw new IllegalArgumentException("Gift is missing");
            }
            messages.add(message);
            while (messages.size() > 500) {
                messages.remove(0);
            }
            saveState();
            broadcast("message", gson.toJson(copy(message)));
            return copy(message);
        }
    }

    private boolean isSupportedKind(String kind) {
        return "text".equals(kind) || "sticker".equals(kind) || "voice".equals(kind)
                || "video_message".equals(kind) || "photo".equals(kind)
                || "video".equals(kind) || "file".equals(kind) || "gift".equals(kind);
    }

    private long giftCost(String giftName) {
        synchronized (stateLock) {
            ensureDefaultGifts();
            for (Gift gift : gifts) {
                if (giftName.equalsIgnoreCase(gift.name)) {
                    return gift.price;
                }
            }
        }
        throw new IllegalArgumentException("Unknown gift");
    }

    private boolean isMediaKind(String kind) {
        return "sticker".equals(kind) || "voice".equals(kind) || "video_message".equals(kind)
                || "photo".equals(kind) || "video".equals(kind) || "file".equals(kind);
    }

    private File mediaFile(String mediaId) {
        if (mediaId == null || !mediaId.matches("[a-zA-Z0-9_-]{1,128}")) {
            throw new IllegalArgumentException("Invalid media ID");
        }
        return new File(mediaDirectory, mediaId);
    }

    private String saveMedia(NanoHTTPD.IHTTPSession session) throws IOException {
        requireUser(session);
        String mediaId = UUID.randomUUID().toString().replace("-", "");
        String contentLength = session.getHeaders().get("content-length");
        int length = contentLength == null ? 0 : Integer.parseInt(contentLength);
        if (length <= 0 || length > 100 * 1024 * 1024) {
            throw new IllegalArgumentException("Media size must be 1-100 MB");
        }
        File file = mediaFile(mediaId);
        try (FileOutputStream output = new FileOutputStream(file)) {
            byte[] buffer = new byte[8192];
            int remaining = length;
            while (remaining > 0) {
                int count = session.getInputStream().read(buffer, 0, Math.min(buffer.length, remaining));
                if (count < 0) {
                    throw new IOException("Incomplete media body");
                }
                output.write(buffer, 0, count);
                remaining -= count;
            }
        }
        return mediaId;
    }

    private void broadcast(String type, String payload) {
        JsonObject event = new JsonObject();
        event.addProperty("type", type);
        event.addProperty("payload", payload);
        String json = gson.toJson(event);
        for (NanoWSD.WebSocket socket : sockets.values()) {
            try {
                socket.send(json);
            } catch (IOException ignore) {
            }
        }
    }

    private JsonObject readJson(NanoHTTPD.IHTTPSession session) throws IOException {
        int length = 0;
        String value = session.getHeaders().get("content-length");
        if (value != null) {
            length = Integer.parseInt(value);
        }
        if (length <= 0 || length > 65536) {
            throw new IllegalArgumentException("Invalid JSON body");
        }
        byte[] bytes = new byte[length];
        int read = session.getInputStream().read(bytes);
        if (read != length) {
            throw new IOException("Incomplete JSON body");
        }
        return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private NanoHTTPD.Response json(NanoHTTPD.Response.IStatus status, Object value) {
        NanoHTTPD.Response response = NanoHTTPD.newFixedLengthResponse(status, "application/json",
                gson.toJson(value));
        response.addHeader("Access-Control-Allow-Origin", "*");
        response.addHeader("Access-Control-Allow-Headers", "Content-Type, X-LAN-Token");
        return response;
    }

    private NanoHTTPD.Response error(Exception exception) {
        JsonObject result = new JsonObject();
        result.addProperty("error", exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
        NanoHTTPD.Response.IStatus status = exception instanceof SecurityException
                ? NanoHTTPD.Response.Status.UNAUTHORIZED
                : exception instanceof IllegalArgumentException
                ? NanoHTTPD.Response.Status.BAD_REQUEST
                : NanoHTTPD.Response.Status.FORBIDDEN;
        return json(status, result);
    }

    private static User copy(User source) {
        User copy = new User();
        copy.id = source.id;
        copy.name = source.name;
        copy.status = source.status;
        copy.createdAt = source.createdAt;
        copy.token = source.token;
        copy.stars = source.stars;
        copy.username = source.username;
        copy.bio = source.bio;
        copy.avatarMediaId = source.avatarMediaId;
        return copy;
    }

    private static Message copy(Message source) {
        Message copy = new Message();
        copy.id = source.id;
        copy.userId = source.userId;
        copy.name = source.name;
        copy.text = source.text;
        copy.createdAt = source.createdAt;
        copy.kind = source.kind;
        copy.mediaId = source.mediaId;
        copy.mediaName = source.mediaName;
        copy.mediaMime = source.mediaMime;
        copy.mediaSize = source.mediaSize;
        copy.duration = source.duration;
        copy.giftName = source.giftName;
        return copy;
    }

    private static Gift copy(Gift source) {
        Gift copy = new Gift();
        copy.id = source.id;
        copy.name = source.name;
        copy.price = source.price;
        copy.emoji = source.emoji;
        copy.description = source.description;
        copy.createdAt = source.createdAt;
        return copy;
    }

    private static Community copy(Community source) {
        Community copy = new Community();
        copy.id = source.id;
        copy.type = source.type;
        copy.title = source.title;
        copy.username = source.username;
        copy.description = source.description;
        copy.ownerId = source.ownerId;
        copy.createdAt = source.createdAt;
        copy.memberIds.clear();
        copy.memberIds.addAll(source.memberIds);
        return copy;
    }

    private static String normalizeUsername(String username) {
        if (username == null) {
            return "";
        }
        String value = username.trim();
        if (value.startsWith("@")) {
            value = value.substring(1);
        }
        if (!value.isEmpty() && !value.matches("[A-Za-z0-9_]{3,32}")) {
            throw new IllegalArgumentException("Username must contain 3-32 letters, numbers or underscores");
        }
        return value.toLowerCase(Locale.US);
    }

    private static String randomHex(int bytes) {
        byte[] data = new byte[bytes];
        new SecureRandom().nextBytes(data);
        StringBuilder result = new StringBuilder(bytes * 2);
        for (byte value : data) {
            result.append(String.format(Locale.US, "%02x", value & 0xff));
        }
        return result.toString();
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(bytes.length * 2);
            for (byte item : bytes) {
                result.append(String.format(Locale.US, "%02x", item & 0xff));
            }
            return result.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private final class LanHttpServer extends NanoWSD {
        LanHttpServer(int port) {
            super(port);
        }

        @Override
        protected NanoWSD.WebSocket openWebSocket(NanoHTTPD.IHTTPSession handshake) {
            return new NanoWSD.WebSocket(handshake) {
                @Override
                protected void onOpen() {
                    String id = UUID.randomUUID().toString();
                    sockets.put(id, this);
                }

                @Override
                protected void onClose(NanoWSD.WebSocketFrame.CloseCode code, String reason, boolean initiatedByRemote) {
                    sockets.values().remove(this);
                }

                @Override
                protected void onMessage(NanoWSD.WebSocketFrame message) {
                }

                @Override
                protected void onPong(NanoWSD.WebSocketFrame pong) {
                }

                @Override
                protected void onException(IOException exception) {
                    sockets.values().remove(this);
                }
            };
        }

        @Override
        public NanoHTTPD.Response serve(NanoHTTPD.IHTTPSession session) {
            Map<String, String> headers = session.getHeaders();
            if ("websocket".equalsIgnoreCase(headers.get("upgrade"))) {
                return super.serve(session);
            }
            if (NanoHTTPD.Method.OPTIONS.equals(session.getMethod())) {
                NanoHTTPD.Response response = NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.OK, "text/plain", "");
                response.addHeader("Access-Control-Allow-Origin", "*");
                response.addHeader("Access-Control-Allow-Headers", "Content-Type, X-LAN-Token");
                return response;
            }
            String uri = session.getUri();
            try {
                if ("GET".equals(session.getMethod().name()) && "/api/health".equals(uri)) {
                    JsonObject result = new JsonObject();
                    result.addProperty("ok", true);
                    result.addProperty("url", getServerUrl());
                    result.addProperty("users", getApprovedUsers().size());
                    return json(NanoHTTPD.Response.Status.OK, result);
                }
                if ("POST".equals(session.getMethod().name()) && "/api/register".equals(uri)) {
                    JsonObject body = readJson(session);
                    User user = register(body.get("name").getAsString(), body.get("password").getAsString());
                    JsonObject result = new JsonObject();
                    result.addProperty("id", user.id);
                    result.addProperty("status", user.status);
                    return json(NanoHTTPD.Response.Status.OK, result);
                }
                if ("POST".equals(session.getMethod().name()) && "/api/login".equals(uri)) {
                    JsonObject body = readJson(session);
                    User user = login(body.get("name").getAsString(), body.get("password").getAsString());
                    JsonObject result = new JsonObject();
                    result.addProperty("token", user.token);
                    result.addProperty("id", user.id);
                    result.addProperty("name", user.name);
                    result.addProperty("stars", user.stars);
                    result.addProperty("username", user.username == null ? "" : user.username);
                    result.addProperty("bio", user.bio == null ? "" : user.bio);
                    result.addProperty("avatarMediaId", user.avatarMediaId == null ? "" : user.avatarMediaId);
                    return json(NanoHTTPD.Response.Status.OK, result);
                }
                if ("GET".equals(session.getMethod().name()) && "/api/messages".equals(uri)) {
                    requireUser(session);
                    return json(NanoHTTPD.Response.Status.OK, getMessages());
                }
                if ("POST".equals(session.getMethod().name()) && "/api/messages".equals(uri)) {
                    JsonObject body = readJson(session);
                    if (body.has("kind")) {
                        return json(NanoHTTPD.Response.Status.OK, sendTypedMessage(session, body));
                    }
                    return json(NanoHTTPD.Response.Status.OK, sendMessage(session, body.get("text").getAsString()));
                }
                if ("POST".equals(session.getMethod().name()) && "/api/media".equals(uri)) {
                    String mediaId = saveMedia(session);
                    JsonObject result = new JsonObject();
                    result.addProperty("mediaId", mediaId);
                    result.addProperty("url", getServerUrl() + "/api/media/" + mediaId);
                    return json(NanoHTTPD.Response.Status.OK, result);
                }
                if ("GET".equals(session.getMethod().name()) && uri.startsWith("/api/media/")) {
                    String mediaId = uri.substring(uri.lastIndexOf('/') + 1);
                    File file = mediaFile(mediaId);
                    if (!file.isFile()) {
                        return json(NanoHTTPD.Response.Status.NOT_FOUND, Collections.singletonMap("error", "Media not found"));
                    }
                    String mime = session.getHeaders().get("accept");
                    if (mime == null || mime.isEmpty() || "*/*".equals(mime)) {
                        mime = "application/octet-stream";
                    }
                    NanoHTTPD.Response response = NanoHTTPD.newFixedLengthResponse(
                            NanoHTTPD.Response.Status.OK,
                            mime,
                            new FileInputStream(file),
                            file.length()
                    );
                    response.addHeader("Content-Disposition", "attachment");
                    response.addHeader("Access-Control-Allow-Origin", "*");
                    return response;
                }
                if ("GET".equals(session.getMethod().name()) && "/api/catalog/gifts".equals(uri)) {
                    requireUser(session);
                    return json(NanoHTTPD.Response.Status.OK, getGifts());
                }
                if ("GET".equals(session.getMethod().name()) && "/api/stars/balance".equals(uri)) {
                    return json(NanoHTTPD.Response.Status.OK, starsStatus(session));
                }
                if ("GET".equals(session.getMethod().name()) && "/api/stars/history".equals(uri)) {
                    return json(NanoHTTPD.Response.Status.OK, getStarHistory(session));
                }
                if ("POST".equals(session.getMethod().name()) && "/api/stars/transfer".equals(uri)) {
                    return json(NanoHTTPD.Response.Status.OK, transferStars(session, readJson(session)));
                }
                if ("GET".equals(session.getMethod().name()) && "/api/profile/me".equals(uri)) {
                    User user = requireUser(session);
                    return json(NanoHTTPD.Response.Status.OK, copy(user));
                }
                if ("POST".equals(session.getMethod().name()) && "/api/profile".equals(uri)) {
                    User user = requireUser(session);
                    JsonObject body = readJson(session);
                    User profile = copy(user);
                    if (body.has("name")) profile.name = body.get("name").getAsString();
                    if (body.has("username")) profile.username = body.get("username").getAsString();
                    if (body.has("bio")) profile.bio = body.get("bio").getAsString();
                    if (body.has("avatarMediaId")) profile.avatarMediaId = body.get("avatarMediaId").getAsString();
                    updateProfile(profile);
                    return json(NanoHTTPD.Response.Status.OK, copy(requireUser(session)));
                }
                if ("GET".equals(session.getMethod().name()) && "/api/users".equals(uri)) {
                    requireUser(session);
                    return json(NanoHTTPD.Response.Status.OK, getApprovedUsers());
                }
                if ("GET".equals(session.getMethod().name()) && "/api/communities".equals(uri)) {
                    requireUser(session);
                    return json(NanoHTTPD.Response.Status.OK, getCommunities());
                }
                if ("POST".equals(session.getMethod().name()) && "/api/communities".equals(uri)) {
                    User owner = requireUser(session);
                    JsonObject body = readJson(session);
                    Community community = createCommunity(
                            body.get("type").getAsString(),
                            body.get("title").getAsString(),
                            body.has("username") ? body.get("username").getAsString() : "",
                            body.has("description") ? body.get("description").getAsString() : "",
                            owner.id
                    );
                    return json(NanoHTTPD.Response.Status.OK, community);
                }
                if ("POST".equals(session.getMethod().name()) && uri.startsWith("/api/communities/join/")) {
                    User user = requireUser(session);
                    String communityId = uri.substring(uri.lastIndexOf('/') + 1);
                    return json(NanoHTTPD.Response.Status.OK, joinCommunity(communityId, user.id));
                }
                if ("GET".equals(session.getMethod().name()) && "/api/admin/pending".equals(uri)) {
                    requireAdmin(session);
                    return json(NanoHTTPD.Response.Status.OK, getPendingUsers());
                }
                if ("POST".equals(session.getMethod().name()) && uri.startsWith("/api/admin/approve/")) {
                    requireAdmin(session);
                    approveUser(uri.substring(uri.lastIndexOf('/') + 1));
                    return json(NanoHTTPD.Response.Status.OK, Collections.singletonMap("ok", true));
                }
                if ("POST".equals(session.getMethod().name()) && uri.startsWith("/api/admin/reject/")) {
                    requireAdmin(session);
                    rejectUser(uri.substring(uri.lastIndexOf('/') + 1));
                    return json(NanoHTTPD.Response.Status.OK, Collections.singletonMap("ok", true));
                }
                if ("POST".equals(session.getMethod().name()) && uri.startsWith("/api/admin/stars/grant/")) {
                    requireAdmin(session);
                    String[] parts = uri.substring("/api/admin/stars/grant/".length()).split("/");
                    if (parts.length != 2) {
                        throw new IllegalArgumentException("Invalid Stars grant");
                    }
                    grantStars(parts[0], Long.parseLong(parts[1]));
                    return json(NanoHTTPD.Response.Status.OK, Collections.singletonMap("ok", true));
                }
                if ("POST".equals(session.getMethod().name()) && "/api/admin/gifts".equals(uri)) {
                    requireAdmin(session);
                    JsonObject body = readJson(session);
                    Gift gift = createGift(
                            body.get("name").getAsString(),
                            body.get("price").getAsLong(),
                            body.has("emoji") ? body.get("emoji").getAsString() : "🎁",
                            body.has("description") ? body.get("description").getAsString() : ""
                    );
                    return json(NanoHTTPD.Response.Status.OK, gift);
                }
                if ("POST".equals(session.getMethod().name()) && "/api/admin/communities".equals(uri)) {
                    requireAdmin(session);
                    JsonObject body = readJson(session);
                    Community community = createCommunity(
                            body.get("type").getAsString(),
                            body.get("title").getAsString(),
                            body.has("username") ? body.get("username").getAsString() : "",
                            body.has("description") ? body.get("description").getAsString() : "",
                            null
                    );
                    return json(NanoHTTPD.Response.Status.OK, community);
                }
                return json(NanoHTTPD.Response.Status.NOT_FOUND, Collections.singletonMap("error", "Not found"));
            } catch (Exception exception) {
                return error(exception);
            }
        }

        private void requireAdmin(NanoHTTPD.IHTTPSession session) {
            String token = session.getHeaders().get("x-lan-admin-token");
            if (!getPreferences().getString("admin_token", "").equals(token)) {
                throw new SecurityException("Admin authorization required");
            }
        }
    }

    public String getOrCreateAdminToken() {
        SharedPreferences preferences = getPreferences();
        String token = preferences.getString("admin_token", "");
        if (token.isEmpty()) {
            token = randomHex(32);
            preferences.edit().putString("admin_token", token).apply();
        }
        return token;
    }
}
