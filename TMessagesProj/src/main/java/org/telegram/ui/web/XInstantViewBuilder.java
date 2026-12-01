package org.telegram.ui.web;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.xpost.XPostModels;
import org.telegram.messenger.xpost.XVideoVariantSelector;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;

import java.util.*;

/** Synthesizes a native Telegram Instant View page for an X.com post. */
public final class XInstantViewBuilder {
    public static final String SITE_NAME = "X";
    private XInstantViewBuilder() {}

    @NonNull public static TLRPC.TL_webPage build(@NonNull XPostModels.XPost post) { return build(post, null); }

    @NonNull
    public static TLRPC.TL_webPage build(@NonNull XPostModels.XPost post, @Nullable String originalUrl) {
        String pageUrl = !blank(originalUrl) ? originalUrl.trim() : post.canonicalUrl;
        WebInstantView iv = new WebInstantView(); iv.url = pageUrl;
        TLRPC.TL_webPage wp = new TLRPC.TL_webPage();
        wp.url = wp.display_url = pageUrl; wp.site_name = SITE_NAME;
        wp.title = wp.author = authorDisplay(post); wp.flags = 2 | 4 | 256 | 1024;
        if (!blank(post.plainText)) { wp.description = post.plainText; wp.flags |= 8; }

        TL_iv.TL_page page = new TL_iv.TL_page();
        page.web = page.v2 = true; page.rtl = post.isRtl; page.url = pageUrl;

        if (post.parentPost != null) addQuote(page, "Replying to " + authorDisplay(post.parentPost), post.parentPost, "View parent post on X");
        TL_iv.pageBlockTitle title = new TL_iv.pageBlockTitle();
        String name = !blank(post.authorName) ? post.authorName : (!blank(post.authorScreenName) ? "@" + post.authorScreenName : SITE_NAME);
        title.text = plain(post.isVerified ? name + " ✓" : name); page.blocks.add(title);

        TL_iv.pageBlockAuthorDate ad = new TL_iv.pageBlockAuthorDate();
        ad.author = !blank(post.authorScreenName) ? link("@" + post.authorScreenName, "https://x.com/" + post.authorScreenName) : plain(SITE_NAME);
        ad.published_date = (int) Math.max(0L, Math.min(Integer.MAX_VALUE, post.createdAtEpochSeconds)); page.blocks.add(ad);

        if (!blank(post.plainText)) addPara(page, buildRichText(post.plainText, post.entities));
        if (post.isTruncatedNoteTweet) addPara(page, concat(italic("Long post truncated — "), link("Read full post on X", post.canonicalUrl)));
        addMedia(iv, page, post);

        if (post.quotedPost != null) {
            addQuote(page, authorDisplay(post.quotedPost), post.quotedPost, "Quoted post on X");
            if (!post.quotedPost.media.isEmpty()) addMedia(iv, page, post.quotedPost);
        }
        if (post.poll != null && !post.poll.choices.isEmpty()) addPoll(page, post.poll);
        if (post.linkCard != null) addLinkCard(iv, page, post.linkCard);

        page.blocks.add(new TL_iv.pageBlockDivider());
        List<TL_iv.RichText> fp = new ArrayList<>();
        if (post.favoriteCount > 0L) fp.add(plain("♥ " + fmtCount(post.favoriteCount)));
        if (post.conversationCount > 0L) { if (!fp.isEmpty()) fp.add(plain("  ·  ")); fp.add(plain("💬 " + fmtCount(post.conversationCount))); }
        if (!fp.isEmpty()) fp.add(plain("  ·  "));
        fp.add(link("View on X", post.canonicalUrl));
        TL_iv.pageBlockFooter footer = new TL_iv.pageBlockFooter(); footer.text = concat(fp); page.blocks.add(footer);

        wp.cached_page = page; iv.webpage = wp;
        synchronized (WebInstantView.instants) { WebInstantView.instants.put(wp, iv); }
        return wp;
    }

    private static void addQuote(TL_iv.TL_page page, String head, XPostModels.XPost p, String capLabel) {
        List<TL_iv.RichText> parts = new ArrayList<>(); parts.add(bold(head));
        if (!blank(p.plainText)) { parts.add(plain("\n")); parts.add(buildRichText(p.plainText, p.entities)); }
        else if (!p.media.isEmpty()) { parts.add(plain("\n")); parts.add(italic("[Media post]")); }
        TL_iv.pageBlockBlockquote q = new TL_iv.pageBlockBlockquote();
        q.text = concat(parts); q.caption = link(capLabel, p.canonicalUrl); page.blocks.add(q);
    }

    private static void addMedia(WebInstantView iv, TL_iv.TL_page page, XPostModels.XPost post) {
        if (post.media.isEmpty()) return;
        Map<Integer, XPostModels.XSelectedVideo> videos = new HashMap<>();
        for (XPostModels.XSelectedVideo v : XVideoVariantSelector.selectAllVideos(post, false)) if (!v.isFromQuotedPost) videos.put(v.mediaIndex, v);
        List<TL_iv.pageBlockPhoto> pending = new ArrayList<>();
        for (int i = 0; i < post.media.size(); i++) {
            XPostModels.XMedia m = post.media.get(i);
            if (!m.isAvailable) {
                flush(page, pending); addPara(page, italic("[" + (!blank(m.unavailabilityReason) ? m.unavailabilityReason : "Media unavailable") + "]"));
            } else if (m.type == XPostModels.XMediaType.PHOTO) {
                TL_iv.pageBlockPhoto pb = makePhoto(iv, page, m.url, m.width, m.height, m.altText, null);
                if (pb != null) pending.add(pb);
            } else {
                flush(page, pending);
                XPostModels.XSelectedVideo sel = videos.get(i + 1);
                if (sel != null) {
                    TL_iv.pageBlockEmbed e = new TL_iv.pageBlockEmbed();
                    e.url = sel.streamUrl; e.w = sel.width > 0 ? sel.width : 1280; e.h = sel.height > 0 ? sel.height : 720;
                    e.flags = 2 | 32; e.full_width = true;
                    String poster = !blank(sel.posterUrl) ? sel.posterUrl : m.posterUrl;
                    if (!blank(poster)) { e.poster_photo_id = regPhoto(iv, page, poster, e.w, e.h).id; e.flags |= 16; }
                    String cap = sel.isAnimatedGif ? "GIF" : (sel.durationMillis > 0 ? String.format(Locale.US, "%d:%02d", sel.durationMillis / 60000L, (sel.durationMillis / 1000L) % 60L) : "");
                    if (!blank(m.altText)) cap = cap.isEmpty() ? m.altText.trim() : cap + " · " + m.altText.trim();
                    e.caption = cap(cap.isEmpty() ? null : cap); page.blocks.add(e);
                } else {
                    TL_iv.pageBlockPhoto fb = makePhoto(iv, page, !blank(m.posterUrl) ? m.posterUrl : m.url, m.width, m.height, m.altText, post.canonicalUrl);
                    if (fb != null) page.blocks.add(fb);
                }
            }
        }
        flush(page, pending);
    }

    private static void flush(TL_iv.TL_page page, List<TL_iv.pageBlockPhoto> pending) {
        if (pending.size() == 1) page.blocks.add(pending.get(0));
        else if (pending.size() > 1) { TL_iv.pageBlockCollage c = new TL_iv.pageBlockCollage(); c.items.addAll(pending); c.caption = cap(null); page.blocks.add(c); }
        pending.clear();
    }

    private static void addPoll(TL_iv.TL_page page, XPostModels.XPoll poll) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < poll.choices.size(); i++) {
            XPostModels.XPollChoice c = poll.choices.get(i);
            if (i > 0) sb.append('\n');
            int pct = poll.totalVotes > 0L ? (int) Math.round(c.votes * 100.0d / poll.totalVotes) : 0;
            sb.append("• ").append(c.label).append(" — ").append(pct).append("%");
            if (poll.totalVotes > 0L) sb.append(" (").append(fmtCount(c.votes)).append(')');
        }
        sb.append('\n').append(fmtCount(poll.totalVotes)).append(poll.totalVotes == 1L ? " vote · " : " votes · ").append(poll.isFinal ? "Final results" : "Active poll");
        TL_iv.pageBlockBlockquote q = new TL_iv.pageBlockBlockquote(); q.text = plain(sb.toString()); q.caption = plain("Poll"); page.blocks.add(q);
    }

    private static void addLinkCard(WebInstantView iv, TL_iv.TL_page page, XPostModels.XLinkCard c) {
        TL_iv.pageBlockPhoto pb = makePhoto(iv, page, c.imageUrl, c.imageWidth, c.imageHeight, null, c.url);
        if (pb != null) page.blocks.add(pb);
        List<TL_iv.RichText> parts = new ArrayList<>();
        if (!blank(c.title)) { if (!blank(c.url)) { TL_iv.textUrl tu = new TL_iv.textUrl(); tu.text = bold(c.title); tu.url = c.url; parts.add(tu); } else parts.add(bold(c.title)); }
        if (!blank(c.description)) { if (!parts.isEmpty()) parts.add(plain("\n")); parts.add(plain(c.description)); }
        if (!parts.isEmpty() || !blank(c.url)) {
            TL_iv.pageBlockBlockquote q = new TL_iv.pageBlockBlockquote();
            q.text = parts.isEmpty() ? link(c.url, c.url) : concat(parts);
            q.caption = !blank(c.domain) ? (!blank(c.url) ? link(c.domain, c.url) : plain(c.domain)) : (!blank(c.url) ? link(c.url, c.url) : new TL_iv.textEmpty());
            page.blocks.add(q);
        }
    }

    @Nullable
    private static TL_iv.pageBlockPhoto makePhoto(WebInstantView iv, TL_iv.TL_page page, @Nullable String u, int w, int h, @Nullable String cap, @Nullable String click) {
        if (blank(u)) return null;
        TL_iv.pageBlockPhoto b = new TL_iv.pageBlockPhoto(); b.photo_id = regPhoto(iv, page, u, w, h).id; b.caption = cap(cap);
        if (!blank(click)) { b.url = click; b.flags |= 1; }
        return b;
    }

    private static WebInstantView.WebPhoto regPhoto(WebInstantView iv, TL_iv.TL_page page, String u, int w, int h) {
        WebInstantView.WebPhoto p = iv.new WebPhoto(); p.instantView = iv; p.id = -1L - page.photos.size(); p.url = u; p.urls.add(u); p.w = Math.max(0, w); p.h = Math.max(0, h);
        page.photos.add(p); return p;
    }

    @NonNull
    public static TL_iv.RichText buildRichText(@Nullable String text, @Nullable List<XPostModels.XTextEntity> ents) {
        if (blank(text)) return new TL_iv.textEmpty();
        if (ents == null || ents.isEmpty()) return plain(text);
        int len = text.length(), cur = 0;
        List<TL_iv.RichText> parts = new ArrayList<>();
        for (XPostModels.XTextEntity e : ents) {
            if (e.utf16Start < cur || e.utf16Start >= len || e.utf16End <= e.utf16Start || e.utf16End > len) continue;
            if (e.utf16Start > cur) parts.add(plain(text.substring(cur, e.utf16Start)));
            String label = (e.type == XPostModels.XEntityType.URL && !blank(e.displayText)) ? e.displayText : text.substring(e.utf16Start, e.utf16End);
            parts.add(!blank(e.targetUrl) ? link(label, e.targetUrl) : plain(label));
            cur = e.utf16End;
        }
        if (cur < len) parts.add(plain(text.substring(cur)));
        return concat(parts);
    }

    private static void addPara(TL_iv.TL_page page, TL_iv.RichText rt) { TL_iv.pageBlockParagraph p = new TL_iv.pageBlockParagraph(); p.text = rt; page.blocks.add(p); }
    private static TL_iv.PageCaption cap(@Nullable String t) { TL_iv.PageCaption c = new TL_iv.PageCaption(); c.text = !blank(t) ? plain(t) : new TL_iv.textEmpty(); c.credit = new TL_iv.textEmpty(); return c; }
    private static TL_iv.textPlain plain(String s) { TL_iv.textPlain t = new TL_iv.textPlain(); t.text = s; return t; }
    private static TL_iv.textBold bold(String s) { TL_iv.textBold t = new TL_iv.textBold(); t.text = plain(s); return t; }
    private static TL_iv.textItalic italic(String s) { TL_iv.textItalic t = new TL_iv.textItalic(); t.text = plain(s); return t; }
    private static TL_iv.textUrl link(String l, String u) { TL_iv.textUrl t = new TL_iv.textUrl(); t.text = plain(l); t.url = u; return t; }
    private static TL_iv.RichText concat(TL_iv.RichText... ps) { return concat(Arrays.asList(ps)); }
    private static TL_iv.RichText concat(List<TL_iv.RichText> ps) { if (ps.isEmpty()) return new TL_iv.textEmpty(); if (ps.size() == 1) return ps.get(0); TL_iv.textConcat c = new TL_iv.textConcat(); c.texts.addAll(ps); return c; }
    private static String authorDisplay(XPostModels.XPost p) { return !blank(p.authorName) && !blank(p.authorScreenName) ? p.authorName + " (@" + p.authorScreenName + ")" : (!blank(p.authorName) ? p.authorName : (!blank(p.authorScreenName) ? "@" + p.authorScreenName : SITE_NAME)); }
    private static String fmtCount(long n) { return n >= 1_000_000L ? String.format(Locale.US, "%.1fM", n / 1_000_000.0d) : (n >= 1_000L ? String.format(Locale.US, "%.1fK", n / 1_000.0d) : Long.toString(n)); }
    private static boolean blank(@Nullable String s) { return s == null || s.trim().isEmpty(); }
}
