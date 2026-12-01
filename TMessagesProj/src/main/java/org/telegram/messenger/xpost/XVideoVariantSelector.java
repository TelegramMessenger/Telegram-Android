package org.telegram.messenger.xpost;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Selects optimal progressive H.264 MP4 or HLS stream variants for X video/GIF posts. */
public final class XVideoVariantSelector {
    public static final int MAX_EDGE_PX = 1920;
    public static final int MAX_BITRATE_BPS = 6_000_000;
    private static final Pattern DIMS = Pattern.compile("/vid/(?:[^/]+/)?(\\d+)x(\\d+)/");

    private XVideoVariantSelector() {}

    @Nullable
    public static XPostModels.XSelectedVideo selectPrimaryVideo(@Nullable XPostModels.XPost post, @Nullable Integer mediaIndex, boolean includeQuoted) {
        if (post == null) return null;
        if (mediaIndex != null && mediaIndex >= 1 && mediaIndex <= post.media.size()) {
            XPostModels.XSelectedVideo t = selectFromMedia(post.media.get(mediaIndex - 1), mediaIndex, false);
            if (t != null) return t;
        }
        List<XPostModels.XSelectedVideo> all = selectAllVideos(post, includeQuoted);
        return all.isEmpty() ? null : all.get(0);
    }

    @NonNull
    public static List<XPostModels.XSelectedVideo> selectAllVideos(@Nullable XPostModels.XPost post, boolean includeQuoted) {
        if (post == null) return Collections.emptyList();
        List<XPostModels.XSelectedVideo> out = new ArrayList<>();
        for (int i = 0; i < post.media.size(); i++) {
            XPostModels.XSelectedVideo v = selectFromMedia(post.media.get(i), i + 1, false);
            if (v != null) out.add(v);
        }
        if (includeQuoted && post.quotedPost != null) {
            for (int i = 0; i < post.quotedPost.media.size(); i++) {
                XPostModels.XSelectedVideo v = selectFromMedia(post.quotedPost.media.get(i), i + 1, true);
                if (v != null) out.add(v);
            }
        }
        return out.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(out);
    }

    @NonNull
    public static int[] parseDimensionsFromUrl(@Nullable String url) {
        if (url != null) {
            Matcher m = DIMS.matcher(url);
            if (m.find()) {
                try {
                    int w = Integer.parseInt(m.group(1)), h = Integer.parseInt(m.group(2));
                    if (w > 0 && h > 0) return new int[]{w, h};
                } catch (NumberFormatException ignore) {}
            }
        }
        return new int[]{0, 0};
    }

    @Nullable
    private static XPostModels.XSelectedVideo selectFromMedia(@Nullable XPostModels.XMedia media, int idx, boolean fromQuoted) {
        if (media == null || media.type == XPostModels.XMediaType.PHOTO || !media.isAvailable || media.variants.isEmpty()) return null;
        List<XPostModels.XVideoVariant> mp4s = new ArrayList<>();
        XPostModels.XVideoVariant hls = null;
        for (XPostModels.XVideoVariant v : media.variants) {
            if (v == null || !isHttp(v.url)) continue;
            if (v.isMp4()) mp4s.add(v);
            else if (v.isHls() && hls == null) hls = v;
        }
        boolean isGif = media.type == XPostModels.XMediaType.ANIMATED_GIF;
        XPostModels.XVideoVariant best = null;
        if (!mp4s.isEmpty()) {
            for (XPostModels.XVideoVariant v : mp4s) {
                if (isGif || ((v.getMaxEdge() == 0 || v.getMaxEdge() <= MAX_EDGE_PX) && v.bitrate <= MAX_BITRATE_BPS)) {
                    if (best == null || v.bitrate > best.bitrate || (v.bitrate == best.bitrate && v.getMaxEdge() > best.getMaxEdge())) best = v;
                }
            }
            if (best == null) {
                for (XPostModels.XVideoVariant v : mp4s) {
                    int vb = v.bitrate > 0 ? v.bitrate : Integer.MAX_VALUE, bb = best != null && best.bitrate > 0 ? best.bitrate : Integer.MAX_VALUE;
                    if (best == null || vb < bb || (vb == bb && v.getMaxEdge() < best.getMaxEdge())) best = v;
                }
            }
        } else best = hls;
        if (best == null) return null;

        String poster = isHttp(media.posterUrl) ? media.posterUrl : (isHttp(media.url) ? media.url : null);
        return new XPostModels.XSelectedVideo(best.url, best.contentType, best.isHls(), hls != null ? hls.url : null,
                poster, media.width > 0 ? media.width : best.width, media.height > 0 ? media.height : best.height,
                isGif ? 0L : media.durationMillis, best.bitrate, isGif, isGif, isGif, fromQuoted, idx);
    }

    private static boolean isHttp(@Nullable String url) {
        if (url == null || url.trim().isEmpty()) return false;
        try {
            URI u = new URI(url.trim());
            return !u.isOpaque() && u.getHost() != null && ("http".equalsIgnoreCase(u.getScheme()) || "https".equalsIgnoreCase(u.getScheme()));
        } catch (Exception e) { return false; }
    }
}
