package org.telegram.messenger.xpost;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Immutable models for X.com / Twitter syndication posts and media. */
public final class XPostModels {
    private XPostModels() {}

    public enum MediaTypeHint { NONE, VIDEO, PHOTO }
    public enum XEntityType { MENTION, HASHTAG, CASHTAG, URL }
    public enum XMediaType { PHOTO, VIDEO, ANIMATED_GIF }

    public static final class XPostReference {
        @NonNull public final String tweetId, canonicalUrl;
        @Nullable public final String username;
        @NonNull public final MediaTypeHint mediaTypeHint;
        @Nullable public final Integer mediaIndex;
        public final boolean isArticlePath;
        public XPostReference(@NonNull String tweetId, @Nullable String username, @NonNull MediaTypeHint hint, @Nullable Integer mediaIndex, boolean isArticlePath, @NonNull String canonicalUrl) {
            this.tweetId = tweetId; this.username = username; this.mediaTypeHint = hint; this.mediaIndex = mediaIndex; this.isArticlePath = isArticlePath; this.canonicalUrl = canonicalUrl;
        }
    }

    public static final class XTextEntity {
        @NonNull public final XEntityType type;
        public final int utf16Start, utf16End;
        @NonNull public final String displayText, targetUrl;
        public XTextEntity(@NonNull XEntityType type, int utf16Start, int utf16End, @NonNull String displayText, @NonNull String targetUrl) {
            this.type = type; this.utf16Start = utf16Start; this.utf16End = utf16End; this.displayText = displayText; this.targetUrl = targetUrl;
        }
    }

    public static final class XVideoVariant {
        @NonNull public final String contentType, url;
        public final int bitrate, width, height;
        public XVideoVariant(@NonNull String contentType, @NonNull String url, int bitrate, int width, int height) {
            this.contentType = contentType; this.url = url; this.bitrate = Math.max(0, bitrate); this.width = Math.max(0, width); this.height = Math.max(0, height);
        }
        public boolean isMp4() { return contentType.toLowerCase(Locale.ROOT).startsWith("video/mp4"); }
        public boolean isHls() { String c = contentType.toLowerCase(Locale.ROOT); return c.startsWith("application/x-mpegurl") || c.startsWith("application/vnd.apple.mpegurl"); }
        public int getMaxEdge() { return Math.max(width, height); }
    }

    public static final class XMedia {
        @NonNull public final XMediaType type;
        @NonNull public final String url;
        @Nullable public final String posterUrl, altText, unavailabilityReason;
        public final int width, height;
        public final long durationMillis;
        @NonNull public final List<XVideoVariant> variants;
        public final boolean isAvailable;
        public XMedia(@NonNull XMediaType type, @NonNull String url, @Nullable String posterUrl, int width, int height, @Nullable String altText, long durationMillis, @Nullable List<XVideoVariant> variants, boolean isAvailable, @Nullable String unavailabilityReason) {
            this.type = type; this.url = url; this.posterUrl = posterUrl; this.width = Math.max(0, width); this.height = Math.max(0, height); this.altText = altText; this.durationMillis = Math.max(0L, durationMillis); this.variants = copy(variants); this.isAvailable = isAvailable; this.unavailabilityReason = unavailabilityReason;
        }
    }

    public static final class XSelectedVideo {
        @NonNull public final String streamUrl, contentType;
        @Nullable public final String fallbackHlsUrl, posterUrl;
        public final int width, height, bitrate, mediaIndex;
        public final long durationMillis;
        public final boolean isHls, isAnimatedGif, isLooping, isMuted, isFromQuotedPost;
        public XSelectedVideo(@NonNull String streamUrl, @NonNull String contentType, boolean isHls, @Nullable String fallbackHlsUrl, @Nullable String posterUrl, int width, int height, long durationMillis, int bitrate, boolean isAnimatedGif, boolean isLooping, boolean isMuted, boolean isFromQuotedPost, int mediaIndex) {
            this.streamUrl = streamUrl; this.contentType = contentType; this.isHls = isHls; this.fallbackHlsUrl = fallbackHlsUrl; this.posterUrl = posterUrl; this.width = Math.max(0, width); this.height = Math.max(0, height); this.durationMillis = Math.max(0L, durationMillis); this.bitrate = Math.max(0, bitrate); this.isAnimatedGif = isAnimatedGif; this.isLooping = isLooping; this.isMuted = isMuted; this.isFromQuotedPost = isFromQuotedPost; this.mediaIndex = mediaIndex;
        }
    }

    public static final class XPollChoice {
        @NonNull public final String label;
        public final long votes;
        public XPollChoice(@NonNull String label, long votes) { this.label = label; this.votes = Math.max(0L, votes); }
    }

    public static final class XPoll {
        @NonNull public final List<XPollChoice> choices;
        public final long totalVotes;
        public final boolean isFinal;
        public XPoll(@Nullable List<XPollChoice> choices, long totalVotes, boolean isFinal) {
            this.choices = copy(choices); this.totalVotes = Math.max(0L, totalVotes); this.isFinal = isFinal;
        }
    }

    public static final class XLinkCard {
        @Nullable public final String title, description, domain, url, imageUrl;
        public final int imageWidth, imageHeight;
        public XLinkCard(@Nullable String title, @Nullable String description, @Nullable String domain, @Nullable String url, @Nullable String imageUrl, int imageWidth, int imageHeight) {
            this.title = title; this.description = description; this.domain = domain; this.url = url; this.imageUrl = imageUrl; this.imageWidth = Math.max(0, imageWidth); this.imageHeight = Math.max(0, imageHeight);
        }
    }

    public static final class XPost {
        @NonNull public final String id, canonicalUrl, authorName, authorScreenName, plainText;
        public final boolean isVerified, isRtl, isTruncatedNoteTweet;
        public final long createdAtEpochSeconds, favoriteCount, conversationCount;
        @NonNull public final List<XTextEntity> entities;
        @NonNull public final List<XMedia> media;
        @Nullable public final XPost quotedPost, parentPost;
        @Nullable public final XPoll poll;
        @Nullable public final XLinkCard linkCard;
        public XPost(@NonNull String id, @NonNull String canonicalUrl, @NonNull String authorName, @NonNull String authorScreenName, boolean isVerified, long createdAtEpochSeconds, boolean isRtl, @NonNull String plainText, @Nullable List<XTextEntity> entities, @Nullable List<XMedia> media, @Nullable XPost quotedPost, @Nullable XPost parentPost, @Nullable XPoll poll, @Nullable XLinkCard linkCard, boolean isTruncatedNoteTweet, long favoriteCount, long conversationCount) {
            this.id = id; this.canonicalUrl = canonicalUrl; this.authorName = authorName; this.authorScreenName = authorScreenName; this.isVerified = isVerified; this.createdAtEpochSeconds = createdAtEpochSeconds; this.isRtl = isRtl; this.plainText = plainText; this.entities = copy(entities); this.media = copy(media); this.quotedPost = quotedPost; this.parentPost = parentPost; this.poll = poll; this.linkCard = linkCard; this.isTruncatedNoteTweet = isTruncatedNoteTweet; this.favoriteCount = Math.max(0L, favoriteCount); this.conversationCount = Math.max(0L, conversationCount);
        }
    }

    private static <T> List<T> copy(@Nullable List<T> list) {
        return (list == null || list.isEmpty()) ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(list));
    }
}
