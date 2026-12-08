package org.telegram.ui.Stories.recorder;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CaptionWordSeamTest {
    private static final long CUT = 30_000;

    @Test
    public void keepsOneCopyWhenBothWindowsWouldDiscardTheWord() {
        int[] left = {0, 3, 29_950, 30_130};
        int[] right = {0, 3, 29_820, 30_020};

        assertEquals(1, countAtCut("può", left, "può", right));
    }

    @Test
    public void restoresDroppedWordWithSmallGapBetweenItsTimings() {
        // Relative timings of "può" at the 102.40 s cut in the TEDx sample.
        int[] left = {0, 3, 29_960, 30_120};
        int[] right = {0, 3, 29_900, 29_940};

        assertEquals(1, countAtCut("può", left, "può", right));
    }

    @Test
    public void doesNotRestoreAmbiguousNonOverlappingWords() {
        int[] left = {0, 2, 29_960, 30_120};
        int[] right = {0, 2, 29_890, 29_930, 3, 5, 29_930, 29_950};

        assertEquals(0, countAtCut("no", left, "no no", right));
    }

    @Test
    public void keepsOneCopyWhenBothWindowsWouldShowTheWord() {
        int[] left = {0, 5, 29_900, 30_080};
        int[] right = {0, 6, 29_920, 30_080};

        assertEquals(1, countAtCut("parte", left, "Parte,", right));
    }

    @Test
    public void doesNotMergeTwoSeparateUtterancesOfTheSameWord() {
        int[] left = {0, 2, 29_890, 29_980};
        int[] right = {0, 2, 30_020, 30_130};

        assertEquals(2, countAtCut("no", left, "no", right));
    }

    @Test
    public void doesNotMergeDifferentWordsWithOverlappingTimes() {
        int[] left = {0, 2, 29_900, 30_080};
        int[] right = {0, 2, 29_920, 30_080};

        assertEquals(2, countAtCut("no", left, "lo", right));
    }

    @Test
    public void leavesAmbiguousRepeatsAlone() {
        int[] left = {0, 2, 29_900, 30_060, 3, 5, 29_940, 30_040};
        int[] right = {0, 2, 29_950, 30_100};

        assertEquals(3, countAtCut("no no", left, "no", right));
    }

    @Test
    public void worksWithChunkRelativeTimestamps() {
        int[] left = {0, 3, 29_950, 30_130};
        int[] right = {0, 3, 1_320, 1_520};

        assertEquals(0, CaptionWordSeam.matchLeft("può", left, 0,
                "può", right, 0, 28_500, CUT));
    }

    @Test
    public void restoringAWordDoesNotMoveItAfterTheFollowingWord() {
        StoryCaptions.Chunk left = chunk("no", new int[]{0, 2, 30_010, 30_190}, 0, CUT);
        StoryCaptions.Chunk right = chunk("no va",
                new int[]{0, 2, 29_940, 29_980, 3, 5, 30_000, 30_020}, CUT, Long.MAX_VALUE);

        StoryCaptions.keepWords(left, null);
        StoryCaptions.keepWords(right, left);

        assertEquals("no va", right.keptText);
        assertEquals(29_940, right.keptWords[2]);
        assertEquals(30_000, right.keptWords[6]);
    }

    @Test
    public void doesNotRestoreAWordBeforeTheLastRetainedWordOfThePreviousWindow() {
        StoryCaptions.Chunk left = chunk("ah no",
                new int[]{0, 2, 29_960, 29_990, 3, 5, 30_010, 30_190}, 0, CUT);
        StoryCaptions.Chunk right = chunk("no va",
                new int[]{0, 2, 29_940, 29_980, 3, 5, 30_000, 30_020}, CUT, Long.MAX_VALUE);

        StoryCaptions.keepWords(left, null);
        StoryCaptions.keepWords(right, left);

        assertEquals("va", right.keptText);
    }

    private static StoryCaptions.Chunk chunk(String text, int[] words, long keepFrom, long keepTo) {
        StoryCaptions.Chunk chunk = new StoryCaptions.Chunk();
        chunk.text = text;
        chunk.words = words;
        chunk.keepFrom = keepFrom;
        chunk.keepTo = keepTo;
        return chunk;
    }

    private static int countAtCut(String leftText, int[] left, String rightText, int[] right) {
        int count = 0;
        for (int i = 0; i < left.length; i += 4) {
            if (CaptionWordSeam.midpoint(left, i, 0) < CUT) {
                count++;
            }
        }
        for (int i = 0; i < right.length; i += 4) {
            int match = CaptionWordSeam.matchLeft(leftText, left, 0, rightText, right, i, 0, CUT);
            long midpoint = match < 0 ? CaptionWordSeam.midpoint(right, i, 0)
                    : CaptionWordSeam.midpoint(left, match, 0);
            if (midpoint >= CUT) {
                count++;
            }
        }
        return count;
    }
}
