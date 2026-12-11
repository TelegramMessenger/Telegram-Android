package org.telegram.ui.Components;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

/** A streaming GIF89a encoder with a fixed 3:3:2 palette and binary transparency. */
public final class StickerGifEncoder implements AutoCloseable {
    private final OutputStream out;
    private final int width, height;
    private boolean closed;

    public StickerGifEncoder(OutputStream out, int width, int height) throws IOException {
        this.out = out;
        this.width = width;
        this.height = height;
        bytes("GIF89a".getBytes("US-ASCII"));
        word(width); word(height);
        out.write(0xf7); out.write(0); out.write(0);
        for (int i = 0; i < 256; i++) {
            if (i == 1) { out.write(0); out.write(0); out.write(0); continue; }
            out.write(((i >> 5) & 7) * 255 / 7);
            out.write(((i >> 2) & 7) * 255 / 7);
            out.write((i & 3) * 255 / 3);
        }
        bytes(new byte[] {0x21, (byte) 0xff, 11});
        bytes("NETSCAPE2.0".getBytes("US-ASCII"));
        bytes(new byte[] {3, 1, 0, 0, 0});
    }

    public void addFrame(int[] pixels, int delayCentiseconds) throws IOException {
        if (closed || pixels.length != width * height) throw new IOException("Invalid GIF frame");
        bytes(new byte[] {0x21, (byte) 0xf9, 4, 9}); // restore background, transparent index 0
        word(delayCentiseconds); out.write(0); out.write(0);
        out.write(0x2c); word(0); word(0); word(width); word(height); out.write(0);
        out.write(8); // LZW minimum code size; periodic clears keep codes at 9 bits
        BlockWriter bits = new BlockWriter(out);
        bits.code(256);
        // Keep the dictionary below 512 entries so all LZW codes remain 9 bits.
        // Resetting it periodically still compresses large areas of flat color.
        int[] keys = new int[1024], values = new int[1024];
        int nextCode = 258, prefix = -1;
        for (int pixel : pixels) {
            int index = 0;
            if ((pixel >>> 24) >= 128) {
                index = (((pixel >> 16) & 255) >> 5) << 5;
                index |= (((pixel >> 8) & 255) >> 5) << 2;
                index |= (pixel & 255) >> 6;
                if (index == 0) index = 1;
            }
            if (prefix < 0) { prefix = index; continue; }
            int key = (prefix << 8 | index) + 1;
            int slot = (key * 31) & 1023;
            while (keys[slot] != 0 && keys[slot] != key) slot = (slot + 1) & 1023;
            if (keys[slot] == key) {
                prefix = values[slot];
            } else {
                bits.code(prefix);
                if (nextCode < 511) {
                    keys[slot] = key;
                    values[slot] = nextCode++;
                } else {
                    bits.code(256);
                    Arrays.fill(keys, 0);
                    nextCode = 258;
                }
                prefix = index;
            }
        }
        if (prefix >= 0) bits.code(prefix);
        bits.code(257);
        bits.finish();
    }

    private void word(int n) throws IOException { out.write(n & 255); out.write((n >> 8) & 255); }
    private void bytes(byte[] data) throws IOException { out.write(data); }
    @Override public void close() throws IOException {
        if (!closed) { closed = true; out.write(0x3b); out.close(); }
    }
    private static final class BlockWriter {
        private final OutputStream out;
        private final byte[] block = new byte[255];
        private int size, accumulator, count;
        BlockWriter(OutputStream out) { this.out = out; }
        void code(int value) throws IOException {
            accumulator |= value << count;
            count += 9;
            while (count >= 8) {
                put(accumulator & 255);
                accumulator >>>= 8;
                count -= 8;
            }
        }
        void put(int value) throws IOException {
            block[size++] = (byte) value;
            if (size == block.length) flush();
        }
        void flush() throws IOException {
            if (size != 0) { out.write(size); out.write(block, 0, size); size = 0; }
        }
        void finish() throws IOException {
            if (count > 0) put(accumulator & 255);
            flush(); out.write(0);
        }
    }
}
