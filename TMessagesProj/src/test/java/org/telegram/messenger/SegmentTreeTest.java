package org.telegram.messenger;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Random;

/**
 * Range max/min queries on arrays long enough to use the tree (30 elements or more) must agree with a plain scan.
 */
public class SegmentTreeTest {

    private static long[] filled(int size, long value) {
        long[] array = new long[size];
        java.util.Arrays.fill(array, value);
        return array;
    }

    @Test
    public void maxOfNegativeValuesInPartialRange() {
        SegmentTree tree = new SegmentTree(filled(64, -7));
        assertEquals(-7, tree.rMaxQ(0, 5));
        assertEquals(-7, tree.rMaxQ(40, 41));
    }

    @Test
    public void minOfValuesAboveIntRange() {
        long big = 5_000_000_000L;
        SegmentTree tree = new SegmentTree(filled(64, big));
        assertEquals(big, tree.rMinQ(0, 5));
        assertEquals(big, tree.rMinQ(40, 41));
    }

    @Test
    public void matchesPlainScan() {
        Random random = new Random(7);
        for (int round = 0; round < 500; round++) {
            int size = 30 + random.nextInt(70);
            long scale = round % 2 == 0 ? 1 : 5_000_000L;
            long[] values = new long[size];
            for (int i = 0; i < size; i++) {
                values[i] = (random.nextInt(2001) - 1000) * scale;
            }
            SegmentTree tree = new SegmentTree(values.clone());
            for (int query = 0; query < 20; query++) {
                int from = random.nextInt(size);
                int to = from + random.nextInt(size - from);
                long max = Long.MIN_VALUE;
                long min = Long.MAX_VALUE;
                for (int i = from; i <= to; i++) {
                    max = Math.max(max, values[i]);
                    min = Math.min(min, values[i]);
                }
                assertEquals("max [" + from + ", " + to + "]", max, tree.rMaxQ(from, to));
                assertEquals("min [" + from + ", " + to + "]", min, tree.rMinQ(from, to));
            }
        }
    }
}
