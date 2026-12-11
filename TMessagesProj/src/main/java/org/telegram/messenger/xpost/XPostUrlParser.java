package org.telegram.messenger.xpost;

import androidx.annotation.Nullable;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Local parser for X.com and Twitter.com status and article URLs. */
public final class XPostUrlParser {
    private static final Set<String> HOSTS = new HashSet<>(Arrays.asList(
            "x.com", "www.x.com", "mobile.x.com", "m.x.com",
            "twitter.com", "www.twitter.com", "mobile.twitter.com", "m.twitter.com"));
    private static final Set<String> RESERVED = new HashSet<>(Arrays.asList(
            "i", "home", "explore", "search", "notifications", "messages", "settings",
            "hashtag", "compose", "intent", "share", "login", "signup", "tos", "privacy"));
    private static final Set<String> TAILS = new HashSet<>(Arrays.asList(
            "analytics", "likes", "quotes", "retweets", "history", "hidden"));

    private XPostUrlParser() {}

    @Nullable
    public static XPostModels.XPostReference parse(@Nullable String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) return null;
        final URI uri;
        try { uri = new URI(rawUrl.trim()); } catch (Exception e) { return null; }
        if (uri.isOpaque() || uri.getRawUserInfo() != null) return null;

        String scheme = uri.getScheme(), host = uri.getHost();
        if (scheme == null || host == null) return null;
        boolean https = "https".equalsIgnoreCase(scheme);
        if ((!https && !"http".equalsIgnoreCase(scheme)) || !HOSTS.contains(host.toLowerCase(Locale.ROOT))) return null;
        int port = uri.getPort();
        if (port != -1 && !(https && port == 443) && !(!https && port == 80)) return null;

        String path = uri.getRawPath();
        if (path == null || !path.startsWith("/")) return null;
        while (path.length() > 1 && path.endsWith("/")) path = path.substring(0, path.length() - 1);
        if ("/".equals(path)) return null;

        String[] seg = path.substring(1).split("/", -1);
        for (String s : seg) if (s.isEmpty()) return null;

        String user, id;
        boolean isArticle = false;
        int tail;
        if (seg.length >= 3 && "i".equalsIgnoreCase(seg[0]) && isStatus(seg[1])) {
            user = null; id = seg[2]; tail = 3;
        } else if (seg.length >= 4 && "i".equalsIgnoreCase(seg[0]) && "web".equalsIgnoreCase(seg[1]) && isStatus(seg[2])) {
            user = null; id = seg[3]; tail = 4;
        } else if (seg.length >= 3 && isUser(seg[0]) && (isStatus(seg[1]) || "article".equalsIgnoreCase(seg[1]))) {
            user = seg[0]; id = seg[2]; isArticle = "article".equalsIgnoreCase(seg[1]); tail = 3;
        } else return null;
        if (!isValidTweetId(id)) return null;

        XPostModels.MediaTypeHint hint = XPostModels.MediaTypeHint.NONE;
        Integer mediaIdx = null;
        int rem = seg.length - tail;
        if (rem == 1 && !TAILS.contains(seg[tail].toLowerCase(Locale.ROOT))) return null;
        if (rem == 2) {
            String k = seg[tail].toLowerCase(Locale.ROOT);
            if ((!"video".equals(k) && !"photo".equals(k)) || ".".equals(seg[tail + 1]) || "..".equals(seg[tail + 1])) return null;
            if (seg[tail + 1].matches("[1-9][0-9]{0,9}")) {
                try {
                    int idx = Integer.parseInt(seg[tail + 1]);
                    if (idx > 0) { hint = "video".equals(k) ? XPostModels.MediaTypeHint.VIDEO : XPostModels.MediaTypeHint.PHOTO; mediaIdx = idx; }
                } catch (NumberFormatException ignore) {}
            }
        } else if (rem > 2) return null;

        return new XPostModels.XPostReference(id, user, hint, mediaIdx, isArticle,
                "https://x.com/" + (user != null ? user : "i") + "/status/" + id);
    }

    public static boolean isXStatusUrl(@Nullable String rawUrl) { return parse(rawUrl) != null; }

    public static boolean isValidTweetId(@Nullable String id) {
        if (id == null || !id.matches("[1-9][0-9]{0,18}")) return false;
        try { return Long.parseLong(id) > 0L; } catch (NumberFormatException e) { return false; }
    }

    private static boolean isStatus(String s) { return "status".equalsIgnoreCase(s) || "statuses".equalsIgnoreCase(s); }
    private static boolean isUser(String s) { return s.matches("[A-Za-z0-9_]{1,50}") && !RESERVED.contains(s.toLowerCase(Locale.ROOT)); }
}
