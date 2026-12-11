package org.telegram.messenger.xpost;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.GZIPInputStream;

/** First-party X Syndication client with V8-exact token, bounded LRU cache, and in-flight deduplication. */
public final class XPostSyndicationClient {
    public static final String DEFAULT_BASE_URL = "https://cdn.syndication.twimg.com";
    private static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024;
    private static final char[] BASE36 = "0123456789abcdefghijklmnopqrstuvwxyz".toCharArray();
    private static final XPostSyndicationClient INSTANCE = new XPostSyndicationClient();
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "xpost-syndication"); t.setDaemon(true); return t;
    });

    public interface Callback { void onResult(@Nullable XPostModels.XPost post); }

    private static final class CacheEntry {
        @Nullable final XPostModels.XPost post;
        final long expiresAt;
        CacheEntry(@Nullable XPostModels.XPost p, long exp) { post = p; expiresAt = exp; }
    }

    private static final class InFlight {
        final CountDownLatch latch = new CountDownLatch(1);
        volatile XPostModels.XPost post;
    }

    private final Object lock = new Object();
    private final String baseUrl;
    private final int maxCache, timeoutMs;
    private final long posTtlMs, negTtlMs;
    private final LinkedHashMap<String, CacheEntry> cache;
    private final Map<String, InFlight> inFlight = new HashMap<>();

    public XPostSyndicationClient() { this(DEFAULT_BASE_URL, 128, 10 * 60_000L, 60_000L, 10_000); }

    public XPostSyndicationClient(@NonNull String baseUrl, int maxCache, long posTtlMs, long negTtlMs, int timeoutMs) {
        String b = baseUrl.trim().replaceAll("/+$", "");
        this.baseUrl = b.isEmpty() ? DEFAULT_BASE_URL : b;
        this.maxCache = Math.max(0, maxCache); this.posTtlMs = Math.max(0L, posTtlMs);
        this.negTtlMs = Math.max(0L, negTtlMs); this.timeoutMs = Math.max(100, timeoutMs);
        this.cache = new LinkedHashMap<String, CacheEntry>(16, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> e) { return size() > XPostSyndicationClient.this.maxCache; }
        };
    }

    @NonNull public static XPostSyndicationClient getInstance() { return INSTANCE; }

    /** Exact V8 token: ((Number(id) / 1e15) * Math.PI).toString(36).replace(/(0+|\.)/g, ''). */
    @NonNull
    public static String computeToken(@Nullable String tweetId) {
        if (!XPostUrlParser.isValidTweetId(tweetId)) return "";
        double v = (Double.parseDouble(tweetId) / 1e15d) * Math.PI;
        if (!Double.isFinite(v) || v <= 0.0d) return "";
        double intPart = Math.floor(v), frac = v - intPart, delta = Math.max(Double.MIN_VALUE, 0.5d * Math.ulp(v));
        long iv = (long) intPart;
        StringBuilder sb = new StringBuilder(32).append(Long.toString(iv, 36));
        if (frac >= delta) {
            int dot = sb.length(); sb.append('.');
            do {
                frac *= 36.0d; delta *= 36.0d;
                int d = Math.min(35, Math.max(0, (int) frac));
                sb.append(BASE36[d]); frac -= d;
                if ((frac > 0.5d || (frac == 0.5d && (d & 1) != 0)) && frac + delta > 1.0d) {
                    for (int i = sb.length() - 1; ; i--) {
                        if (i == dot) { sb = new StringBuilder(Long.toString(iv + 1L, 36)); break; }
                        char c = sb.charAt(i); int cur = c <= '9' ? c - '0' : c - 'a' + 10;
                        if (cur + 1 < 36) { sb.setCharAt(i, BASE36[cur + 1]); break; }
                        sb.setLength(i);
                    }
                    break;
                }
            } while (frac >= delta);
        }
        StringBuilder out = new StringBuilder(sb.length());
        for (int i = 0; i < sb.length(); i++) { char c = sb.charAt(i); if (c != '0' && c != '.') out.append(c); }
        return out.length() > 0 ? out.toString() : "1";
    }

    @Nullable
    public XPostModels.XPost getCached(@Nullable String tweetId) {
        if (!XPostUrlParser.isValidTweetId(tweetId) || maxCache <= 0) return null;
        synchronized (lock) {
            CacheEntry e = cache.get(tweetId);
            if (e == null || System.nanoTime() - e.expiresAt >= 0L) { if (e != null) cache.remove(tweetId); return null; }
            return e.post;
        }
    }

    @Nullable
    public XPostModels.XPost fetchSync(@Nullable String tweetId, @Nullable String lang) {
        if (!XPostUrlParser.isValidTweetId(tweetId)) return null;
        InFlight existing, mine = null;
        synchronized (lock) {
            CacheEntry e = maxCache > 0 ? cache.get(tweetId) : null;
            if (e != null) { if (System.nanoTime() - e.expiresAt < 0L) return e.post; cache.remove(tweetId); }
            existing = inFlight.get(tweetId);
            if (existing == null) { mine = new InFlight(); inFlight.put(tweetId, mine); }
        }
        if (existing != null) {
            try { existing.latch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return existing.post;
        }
        XPostModels.XPost post = null;
        try {
            boolean[] neg = new boolean[1];
            post = executeRequest(tweetId, (lang != null && lang.matches("[A-Za-z0-9_-]{1,16}")) ? lang : "en", neg);
            long ttl = post != null ? posTtlMs : (neg[0] ? negTtlMs : 0L);
            if (maxCache > 0 && ttl > 0L) synchronized (lock) { cache.put(tweetId, new CacheEntry(post, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(ttl))); }
            return post;
        } finally {
            synchronized (lock) { if (inFlight.get(tweetId) == mine) inFlight.remove(tweetId); }
            mine.post = post; mine.latch.countDown();
        }
    }

    public void fetch(@Nullable String tweetId, @Nullable String lang, @NonNull Callback cb) {
        EXECUTOR.execute(() -> cb.onResult(fetchSync(tweetId, lang)));
    }

    @Nullable
    private XPostModels.XPost executeRequest(String tweetId, String lang, boolean[] neg) {
        HttpURLConnection conn = null;
        try {
            String url = baseUrl + "/tweet-result?id=" + URLEncoder.encode(tweetId, "UTF-8")
                    + "&lang=" + URLEncoder.encode(lang, "UTF-8") + "&token=" + URLEncoder.encode(computeToken(tweetId), "UTF-8");
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setInstanceFollowRedirects(true); conn.setUseCaches(false);
            conn.setConnectTimeout(timeoutMs); conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("Accept", "application/json"); conn.setRequestProperty("Accept-Encoding", "gzip");
            conn.setRequestProperty("User-Agent", "Telegram/13.4"); conn.setRequestProperty("Cookie", "");
            int status = conn.getResponseCode();
            if (status == 404) { neg[0] = true; return null; }
            if (status != 200) return null;
            try (InputStream raw = conn.getInputStream();
                 InputStream in = "gzip".equalsIgnoreCase(conn.getContentEncoding()) ? new GZIPInputStream(raw) : raw) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int n, total = 0; (n = in.read(buf)) != -1; ) {
                    if ((total += n) > MAX_RESPONSE_BYTES) throw new IOException("Too large");
                    out.write(buf, 0, n);
                }
                return XPostSyndicationParser.parse(new String(out.toByteArray(), StandardCharsets.UTF_8), neg);
            }
        } catch (Exception e) { return null; }
        finally { if (conn != null) conn.disconnect(); }
    }
}
