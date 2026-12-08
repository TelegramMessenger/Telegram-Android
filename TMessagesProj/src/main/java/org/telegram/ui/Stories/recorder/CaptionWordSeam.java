package org.telegram.ui.Stories.recorder;

/** Resolves disagreement about which window owns a word heard by both windows. */
final class CaptionWordSeam {
    private static final long CUT_TOLERANCE_MS = 250;
    private static final long DROPPED_WORD_GAP_MS = 40;

    private CaptionWordSeam() {
    }

    static long midpoint(int[] words, int word, long offset) {
        return offset + ((long) words[word + 2] + words[word + 3]) / 2;
    }

    /**
     * Returns the unambiguous corresponding word in the earlier window, or -1.
     * With no match, the caller keeps the original midpoint rule.
     */
    static int matchLeft(String leftText, int[] left, long leftOffset,
                         String rightText, int[] right, int rightWord, long rightOffset, long cut) {
        if (Math.abs(midpoint(right, rightWord, rightOffset) - cut) > CUT_TOLERANCE_MS) {
            return -1;
        }
        final int leftWord = uniqueMatch(rightText, right, rightWord, rightOffset,
                leftText, left, leftOffset, cut, true);
        if (leftWord < 0 || (midpoint(left, leftWord, leftOffset) < cut)
                == (midpoint(right, rightWord, rightOffset) < cut)) {
            return -1;
        }
        return uniqueMatch(leftText, left, leftWord, leftOffset, rightText, right, rightOffset, cut, false)
                == rightWord ? leftWord : -1;
    }

    private static int uniqueMatch(String text, int[] words, int word, long offset,
                                   String otherText, int[] other, long otherOffset, long cut, boolean fromRight) {
        final String token = token(text, words, word);
        if (token.isEmpty()) return -1;
        final long start = offset + words[word + 2], end = offset + words[word + 3];
        final boolean beforeCut = midpoint(words, word, offset) < cut;
        int match = -1;
        for (int i = 0; i + 3 < other.length; i += 4) {
            final long otherMiddle = midpoint(other, i, otherOffset);
            if (Math.abs(otherMiddle - cut) > CUT_TOLERANCE_MS) continue;
            final long gap = Math.max(start, otherOffset + other[i + 2]) - Math.min(end, otherOffset + other[i + 3]);
            // Allow one recognition frame of gap only to rescue a word otherwise discarded by both sides.
            final boolean bothDropped = fromRight ? beforeCut && otherMiddle >= cut
                    : !beforeCut && otherMiddle < cut;
            if (gap >= 0 && (!bothDropped || gap > DROPPED_WORD_GAP_MS)) continue;
            if (!token.equalsIgnoreCase(token(otherText, other, i))) continue;
            if (match >= 0) return -1; // more than one overlapping occurrence, e.g. repeated words
            match = i;
        }
        return match;
    }

    private static String token(String text, int[] words, int word) {
        int start = words[word], end = words[word + 1];
        if (start < 0 || end > text.length() || start >= end) return "";
        while (start < end && isPunctuation(text.codePointAt(start))) {
            start += Character.charCount(text.codePointAt(start));
        }
        while (end > start && isPunctuation(text.codePointBefore(end))) {
            end -= Character.charCount(text.codePointBefore(end));
        }
        return text.substring(start, end);
    }

    private static boolean isPunctuation(int codePoint) {
        switch (Character.getType(codePoint)) {
            case Character.CONNECTOR_PUNCTUATION:
            case Character.DASH_PUNCTUATION:
            case Character.START_PUNCTUATION:
            case Character.END_PUNCTUATION:
            case Character.INITIAL_QUOTE_PUNCTUATION:
            case Character.FINAL_QUOTE_PUNCTUATION:
            case Character.OTHER_PUNCTUATION:
                return true;
            default:
                return false;
        }
    }
}
