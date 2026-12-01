package org.telegram.messenger.xpost;

import androidx.annotation.Nullable;

import com.google.gson.*;

import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.*;

/** Pure-Java parser for X Syndication tweet-result JSON payloads. */
public final class XPostSyndicationParser {
    private static final Set<String> RTL = new HashSet<>(Arrays.asList("ar", "he", "fa", "ur", "ps", "sd", "yi", "ug", "ku"));
    private static final String[] IMG_KEYS = {"photo_image_full_size_large", "summary_photo_image_large", "thumbnail_image_large", "player_image_large", "photo_image_full_size", "summary_photo_image", "thumbnail_image"};
    private static final String[] DATES = {"yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'", "EEE MMM dd HH:mm:ss Z yyyy"};

    private XPostSyndicationParser() {}

    @Nullable public static XPostModels.XPost parse(@Nullable String json) { return parse(json, null); }

    @Nullable
    public static XPostModels.XPost parse(@Nullable String json, @Nullable boolean[] isTombstone) {
        if (json == null || json.trim().isEmpty()) return null;
        final JsonElement root;
        try { root = JsonParser.parseString(json); } catch (Exception e) { return null; }
        if (root == null || !root.isJsonObject()) return null;
        JsonObject o = root.getAsJsonObject();
        if ("TweetTombstone".equalsIgnoreCase(str(o, "__typename", null)) || obj(o, "tombstone") != null) {
            if (isTombstone != null && isTombstone.length > 0) isTombstone[0] = true;
            return null;
        }
        return parsePost(o, 0);
    }

    @Nullable
    private static XPostModels.XPost parsePost(@Nullable JsonObject o, int depth) {
        if (o == null || o.size() == 0 || "TweetTombstone".equalsIgnoreCase(str(o, "__typename", null)) || obj(o, "tombstone") != null) return null;
        String id = str(o, "id_str", null);
        if (empty(id)) return null;
        id = id.trim();

        JsonObject user = obj(o, "user"), entObj = obj(o, "entities");
        String name = str(user, "name", ""), screen = str(user, "screen_name", "");
        boolean verified = user != null && (bool(user, "verified") || bool(user, "is_blue_verified") || !empty(str(user, "verified_type", null)));
        Set<String> selfUrls = new HashSet<>();
        for (JsonArray a : new JsonArray[]{arr(o, "mediaDetails"), arr(entObj, "media")}) {
            if (a != null) for (JsonElement e : a) { String u = e.isJsonObject() ? str(e.getAsJsonObject(), "url", null) : null; if (!empty(u)) selfUrls.add(u); }
        }
        Map<String, String> tco = new HashMap<>();
        JsonArray eu = arr(entObj, "urls");
        if (eu != null) for (JsonElement e : eu) if (e.isJsonObject()) {
            String s = str(e.getAsJsonObject(), "url", null), ex = str(e.getAsJsonObject(), "expanded_url", null);
            if (!empty(s) && !empty(ex)) tco.put(s, ex);
        }

        List<XPostModels.XTextEntity> entities = new ArrayList<>();
        String plain = normalizeText(o, entObj, selfUrls, entities);
        List<XPostModels.XMedia> media = parseMedia(o);
        XPostModels.XPost quoted = depth < 2 ? parsePost(obj(o, "quoted_tweet"), depth + 1) : null;
        XPostModels.XPost parent = depth < 2 ? parsePost(obj(o, "parent"), depth + 1) : null;

        XPostModels.XPoll poll = null; XPostModels.XLinkCard card = null;
        JsonObject cardObj = obj(o, "card"), bv = obj(cardObj, "binding_values");
        if (cardObj != null && bv != null) {
            if (str(cardObj, "name", "").toLowerCase(Locale.ROOT).startsWith("poll") || bv.has("choice1_label")) poll = parsePoll(bv);
            else card = parseCard(cardObj, bv, tco);
        }
        long convs = Math.max(0L, o.has("conversation_count") && !o.get("conversation_count").isJsonNull() ? lng(o, "conversation_count", 0L) : lng(o, "reply_count", 0L));
        return new XPostModels.XPost(id, "https://x.com/" + (screen.isEmpty() ? "i" : screen) + "/status/" + id, name, screen, verified,
                parseDate(str(o, "created_at", null)), isRtl(str(o, "lang", null)), plain, entities, media, quoted, parent, poll, card,
                o.has("note_tweet") && !o.get("note_tweet").isJsonNull(), Math.max(0L, lng(o, "favorite_count", 0L)), convs);
    }

    private static String normalizeText(JsonObject post, @Nullable JsonObject entObj, Set<String> selfUrls, List<XPostModels.XTextEntity> out) {
        String raw = str(post, "text", "");
        if (raw.isEmpty()) return "";
        int totalCp = raw.codePointCount(0, raw.length());
        int[] cpToU16 = new int[totalCp + 1];
        for (int cp = 0, p = 0; cp < totalCp; cp++) { cpToU16[cp] = p; p += Character.charCount(raw.codePointAt(p)); }
        cpToU16[totalCp] = raw.length();

        int sCp = 0, eCp = totalCp; boolean hasRange = false;
        JsonArray r = arr(post, "display_text_range");
        if (r != null && r.size() >= 2) {
            Integer s = intOrNull(r.get(0)), e = intOrNull(r.get(1));
            if (s != null && e != null) { hasRange = true; sCp = Math.max(0, Math.min(s, totalCp)); eCp = Math.max(sCp, Math.min(e, totalCp)); }
        }
        int sU16 = cpToU16[sCp], eU16 = cpToU16[eCp];
        if (!hasRange && !selfUrls.isEmpty()) {
            boolean stripped;
            do {
                stripped = false; int p = eU16;
                while (p > sU16 && Character.isWhitespace(raw.charAt(p - 1))) p--;
                for (String u : selfUrls) {
                    int l = u.length();
                    if (l > 0 && p - l >= sU16 && raw.regionMatches(p - l, u, 0, l) && (p - l == sU16 || Character.isWhitespace(raw.charAt(p - l - 1)))) {
                        eU16 = p - l; while (eU16 > sU16 && Character.isWhitespace(raw.charAt(eU16 - 1))) eU16--;
                        stripped = true; break;
                    }
                }
            } while (stripped && eU16 > sU16);
            while (eCp > sCp && cpToU16[eCp] > eU16) eCp--;
        }
        String sliced = raw.substring(sU16, eU16);
        if (sliced.isEmpty()) return "";

        int[] map = new int[sliced.length() + 1];
        StringBuilder dec = new StringBuilder(sliced.length());
        for (int i = 0; i < sliced.length(); ) {
            map[i] = dec.length();
            if (sliced.charAt(i) == '&') {
                int semi = sliced.indexOf(';', i + 1);
                if (semi > i + 1 && semi - i <= 12) {
                    String repl = decodeEntity(sliced.substring(i + 1, semi));
                    if (repl != null) { for (int k = i; k <= semi; k++) map[k] = dec.length(); dec.append(repl); i = semi + 1; continue; }
                }
            }
            dec.append(sliced.charAt(i++));
        }
        map[sliced.length()] = dec.length();
        String plain = dec.toString();
        if (entObj == null || plain.isEmpty()) return plain;

        List<XPostModels.XTextEntity> rawEnts = new ArrayList<>();
        collectEnts(arr(entObj, "user_mentions"), XPostModels.XEntityType.MENTION, "screen_name", selfUrls, sCp, eCp, sU16, cpToU16, map, plain.length(), rawEnts);
        collectEnts(arr(entObj, "hashtags"), XPostModels.XEntityType.HASHTAG, "text", selfUrls, sCp, eCp, sU16, cpToU16, map, plain.length(), rawEnts);
        collectEnts(arr(entObj, "symbols"), XPostModels.XEntityType.CASHTAG, "text", selfUrls, sCp, eCp, sU16, cpToU16, map, plain.length(), rawEnts);
        collectEnts(arr(entObj, "urls"), XPostModels.XEntityType.URL, "url", selfUrls, sCp, eCp, sU16, cpToU16, map, plain.length(), rawEnts);
        Collections.sort(rawEnts, (a, b) -> a.utf16Start != b.utf16Start ? Integer.compare(a.utf16Start, b.utf16Start) : Integer.compare(b.utf16End - b.utf16Start, a.utf16End - a.utf16Start));
        int last = 0;
        for (XPostModels.XTextEntity e : rawEnts) if (e.utf16Start >= last) { out.add(e); last = e.utf16End; }
        return plain;
    }

    private static void collectEnts(@Nullable JsonArray arr, XPostModels.XEntityType t, String k, Set<String> selfUrls, int sCp, int eCp, int sU16, int[] cpToU16, int[] map, int pLen, List<XPostModels.XTextEntity> out) {
        if (arr == null) return;
        for (JsonElement el : arr) if (el.isJsonObject()) {
            JsonObject o = el.getAsJsonObject();
            String val = str(o, k, null), disp, url;
            if (t == XPostModels.XEntityType.URL) {
                if (val != null && selfUrls.contains(val)) continue;
                url = first(str(o, "expanded_url", null), val); if (url == null) continue;
                disp = first(str(o, "display_url", null), url);
            } else {
                if (empty(val)) continue;
                disp = (t == XPostModels.XEntityType.MENTION ? "@" : (t == XPostModels.XEntityType.HASHTAG ? "#" : "$")) + val;
                url = t == XPostModels.XEntityType.MENTION ? "https://x.com/" + val : (t == XPostModels.XEntityType.HASHTAG ? "https://x.com/hashtag/" + enc(val) : "https://x.com/search?q=%24" + enc(val));
            }
            JsonArray idx = arr(o, "indices");
            if (idx == null || idx.size() < 2) continue;
            Integer a = intOrNull(idx.get(0)), b = intOrNull(idx.get(1));
            if (a == null || b == null || a < sCp || a >= eCp || b <= a) continue;
            int rs = cpToU16[a] - sU16, re = cpToU16[Math.min(b, eCp)] - sU16;
            if (rs >= 0 && re >= 0 && rs < map.length && re < map.length && map[re] > map[rs] && map[re] <= pLen) {
                out.add(new XPostModels.XTextEntity(t, map[rs], map[re], disp, url));
            }
        }
    }

    @Nullable
    private static String decodeEntity(String n) {
        switch (n) { case "amp": return "&"; case "lt": return "<"; case "gt": return ">"; case "quot": return "\""; case "apos": case "#39": return "'"; case "nbsp": return "\u00A0"; }
        if (n.startsWith("#") && n.length() >= 2) {
            try {
                int cp = (n.charAt(1) == 'x' || n.charAt(1) == 'X') ? Integer.parseInt(n.substring(2), 16) : Integer.parseInt(n.substring(1), 10);
                if (cp > 0 && Character.isValidCodePoint(cp) && !(cp >= 0xD800 && cp <= 0xDFFF)) return new String(Character.toChars(cp));
            } catch (Exception ignore) {}
        }
        return null;
    }

    private static List<XPostModels.XMedia> parseMedia(JsonObject post) {
        List<XPostModels.XMedia> out = new ArrayList<>();
        JsonArray details = arr(post, "mediaDetails");
        if (details != null && details.size() > 0) {
            for (JsonElement el : details) if (el.isJsonObject()) {
                JsonObject m = el.getAsJsonObject(); String ts = str(m, "type", "");
                XPostModels.XMediaType type = "photo".equalsIgnoreCase(ts) ? XPostModels.XMediaType.PHOTO : ("video".equalsIgnoreCase(ts) ? XPostModels.XMediaType.VIDEO : ("animated_gif".equalsIgnoreCase(ts) ? XPostModels.XMediaType.ANIMATED_GIF : null));
                if (type == null) continue;
                String url = str(m, "media_url_https", "");
                JsonObject oi = obj(m, "original_info"), sz = obj(obj(m, "sizes"), "large"); if (sz == null) sz = obj(obj(m, "sizes"), "medium");
                int w = oi != null ? clamp(lng(oi, "width", 0)) : clamp(lng(sz, "w", 0)), h = oi != null ? clamp(lng(oi, "height", 0)) : clamp(lng(sz, "h", 0));
                JsonObject av = obj(m, "ext_media_availability"), vi = obj(m, "video_info");
                String st = str(av, "status", null); boolean avail = empty(st) || "Available".equalsIgnoreCase(st);
                List<XPostModels.XVideoVariant> vars = parseVariants(arr(vi, "variants"));
                long dur = (vi != null && type != XPostModels.XMediaType.ANIMATED_GIF) ? Math.max(0L, lng(vi, "duration_millis", 0L)) : 0L;
                if ((w <= 0 || h <= 0) && !vars.isEmpty()) for (XPostModels.XVideoVariant v : vars) if (v.width > 0 && v.height > 0 && Math.max(v.width, v.height) > Math.max(w, h)) { w = v.width; h = v.height; }
                if (!url.isEmpty() || !vars.isEmpty()) out.add(new XPostModels.XMedia(type, url, type == XPostModels.XMediaType.PHOTO || url.isEmpty() ? null : url, w, h, str(m, "ext_alt_text", null), dur, vars, avail, avail ? null : first(str(av, "reason", null), st)));
            }
            return out;
        }
        JsonArray photos = arr(post, "photos");
        if (photos != null) for (JsonElement el : photos) if (el.isJsonObject()) {
            JsonObject p = el.getAsJsonObject(); String u = str(p, "url", null);
            if (!empty(u)) out.add(new XPostModels.XMedia(XPostModels.XMediaType.PHOTO, u, null, clamp(lng(p, "width", 0)), clamp(lng(p, "height", 0)), null, 0L, null, true, null));
        }
        JsonObject v = obj(post, "video");
        if (v != null) {
            List<XPostModels.XVideoVariant> vars = parseVariants(arr(v, "variants"));
            if (!vars.isEmpty()) {
                boolean gif = "gif".equalsIgnoreCase(str(v, "contentType", "")); String poster = str(v, "poster", null);
                int w = 0, h = 0; for (XPostModels.XVideoVariant vv : vars) if (vv.width > 0 && vv.height > 0 && Math.max(vv.width, vv.height) > Math.max(w, h)) { w = vv.width; h = vv.height; }
                out.add(new XPostModels.XMedia(gif ? XPostModels.XMediaType.ANIMATED_GIF : XPostModels.XMediaType.VIDEO, poster != null ? poster : "", poster, w, h, null, gif ? 0L : Math.max(0L, lng(v, "durationMs", lng(v, "duration_millis", 0L))), vars, true, null));
            }
        }
        return out;
    }

    private static List<XPostModels.XVideoVariant> parseVariants(@Nullable JsonArray a) {
        if (a == null || a.size() == 0) return Collections.emptyList();
        List<XPostModels.XVideoVariant> list = new ArrayList<>(a.size());
        for (JsonElement el : a) if (el.isJsonObject()) {
            JsonObject v = el.getAsJsonObject();
            String ct = first(str(v, "content_type", null), str(v, "type", null)), u = first(str(v, "url", null), str(v, "src", null));
            if (ct != null && u != null) { int[] d = XVideoVariantSelector.parseDimensionsFromUrl(u); list.add(new XPostModels.XVideoVariant(ct, u, clamp(lng(v, "bitrate", 0)), d[0], d[1])); }
        }
        return list;
    }

    @Nullable
    private static XPostModels.XPoll parsePoll(JsonObject bv) {
        List<XPostModels.XPollChoice> choices = new ArrayList<>(4); long total = 0L;
        for (int i = 1; i <= 4; i++) {
            String l = str(obj(bv, "choice" + i + "_label"), "string_value", null); if (empty(l)) continue;
            JsonObject c = obj(bv, "choice" + i + "_count");
            long votes = Math.max(0L, c != null && c.has("string_value") ? lng(c, "string_value", 0L) : lng(c, "integer_value", 0L));
            choices.add(new XPostModels.XPollChoice(l, votes)); total = Long.MAX_VALUE - total < votes ? Long.MAX_VALUE : total + votes;
        }
        return choices.isEmpty() ? null : new XPostModels.XPoll(choices, total, bool(obj(bv, "counts_are_final"), "boolean_value"));
    }

    @Nullable
    private static XPostModels.XLinkCard parseCard(JsonObject card, JsonObject bv, Map<String, String> tco) {
        String title = str(obj(bv, "title"), "string_value", null), desc = str(obj(bv, "description"), "string_value", null);
        String dom = first(str(obj(bv, "vanity_url"), "string_value", null), str(obj(bv, "domain"), "string_value", null));
        String url = first(str(obj(bv, "card_url"), "string_value", null), str(card, "url", null));
        if (url != null && tco.containsKey(url)) url = tco.get(url);
        String img = null; int iw = 0, ih = 0;
        for (String k : IMG_KEYS) {
            JsonObject iv = obj(obj(bv, k), "image_value"); String c = str(iv, "url", null);
            if (!empty(c)) { img = c; iw = clamp(lng(iv, "width", 0)); ih = clamp(lng(iv, "height", 0)); break; }
        }
        return (empty(title) && empty(desc) && empty(img)) ? null : new XPostModels.XLinkCard(title, desc, dom, url, img, iw, ih);
    }

    private static long parseDate(@Nullable String raw) {
        if (empty(raw)) return 0L;
        for (String f : DATES) try { SimpleDateFormat sdf = new SimpleDateFormat(f, Locale.US); sdf.setTimeZone(TimeZone.getTimeZone("UTC")); return sdf.parse(raw.trim()).getTime() / 1000L; } catch (Exception ignore) {}
        return 0L;
    }

    private static boolean isRtl(@Nullable String l) {
        if (empty(l)) return false;
        String s = l.trim().toLowerCase(Locale.ROOT); int sep = Math.max(s.indexOf('-'), s.indexOf('_'));
        return RTL.contains(sep > 0 ? s.substring(0, sep) : s);
    }
    private static String enc(String v) { try { return URLEncoder.encode(v, "UTF-8"); } catch (Exception e) { return v; } }
    @Nullable private static JsonObject obj(@Nullable JsonObject o, String k) { return o != null && o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : null; }
    @Nullable private static JsonArray arr(@Nullable JsonObject o, String k) { return o != null && o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : null; }
    @Nullable private static String str(@Nullable JsonObject o, String k, @Nullable String d) { if (o == null || !o.has(k) || !o.get(k).isJsonPrimitive()) return d; try { return o.get(k).getAsString(); } catch (Exception e) { return d; } }
    private static boolean bool(@Nullable JsonObject o, String k) { if (o == null || !o.has(k) || !o.get(k).isJsonPrimitive()) return false; try { return o.get(k).getAsBoolean(); } catch (Exception e) { return false; } }
    private static long lng(@Nullable JsonObject o, String k, long d) { if (o == null || !o.has(k) || !o.get(k).isJsonPrimitive()) return d; try { return o.get(k).getAsLong(); } catch (Exception e) { try { return Long.parseLong(o.get(k).getAsString().trim()); } catch (Exception e2) { return d; } } }
    @Nullable private static Integer intOrNull(@Nullable JsonElement el) { if (el == null || !el.isJsonPrimitive()) return null; try { long v = el.getAsLong(); return v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE ? (int) v : null; } catch (Exception e) { return null; } }
    private static int clamp(long v) { return v <= 0 ? 0 : (v > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) v); }
    @Nullable private static String first(@Nullable String... vs) { for (String v : vs) if (!empty(v)) return v; return null; }
    private static boolean empty(@Nullable String s) { return s == null || s.isEmpty(); }
}
