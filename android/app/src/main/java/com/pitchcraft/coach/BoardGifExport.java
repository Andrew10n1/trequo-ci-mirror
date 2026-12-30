package com.pitchcraft.coach;

import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal animated-GIF (GIF89a) encoder for board phase export (F-12):
 * 3-3-2 colour cube palette, LZW, NETSCAPE loop. Pure Java over ARGB pixel
 * arrays so it is JVM-testable; no Android types. Frames are the board's own
 * phase renders — nothing is interpolated or invented between phases.
 */
final class BoardGifExport {
    private BoardGifExport() {}

    /** delayCs = per-frame delay in centiseconds (100 = 1s). */
    static byte[] encode(List<int[]> framesArgb, int width, int height, int delayCs) {
        if (framesArgb == null || framesArgb.isEmpty() || width <= 0 || height <= 0
                || width > 0xFFFF || height > 0xFFFF) {
            throw new IllegalArgumentException("no frames");
        }
        for (int[] frame : framesArgb) {
            if (frame == null || frame.length < (long) width * height) {
                throw new IllegalArgumentException("short frame");
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "GIF89a");
        writeShort(out, width);
        writeShort(out, height);
        out.write(0xF7); // global colour table, 256 entries
        out.write(0);
        out.write(0);
        for (int i = 0; i < 256; i++) {
            int r = ((i >> 5) & 7) * 255 / 7;
            int g = ((i >> 2) & 7) * 255 / 7;
            int b = (i & 3) * 255 / 3;
            out.write(r); out.write(g); out.write(b);
        }
        // NETSCAPE2.0 loop forever.
        out.write(0x21); out.write(0xFF); out.write(11);
        writeAscii(out, "NETSCAPE2.0");
        out.write(3); out.write(1); writeShort(out, 0); out.write(0);
        for (int[] frame : framesArgb) {
            // Graphics control extension: delay, no transparency.
            out.write(0x21); out.write(0xF9); out.write(4); out.write(0);
            writeShort(out, Math.max(2, delayCs));
            out.write(0); out.write(0);
            out.write(0x2C);
            writeShort(out, 0); writeShort(out, 0);
            writeShort(out, width); writeShort(out, height);
            out.write(0);
            byte[] indices = new byte[width * height];
            for (int i = 0; i < indices.length && i < frame.length; i++) {
                int px = frame[i];
                int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
                indices[i] = (byte) (((r >> 5) << 5) | ((g >> 5) << 2) | (b >> 6));
            }
            out.write(8); // LZW minimum code size
            byte[] compressed = lzw(indices);
            for (int i = 0; i < compressed.length; i += 255) {
                int n = Math.min(255, compressed.length - i);
                out.write(n);
                out.write(compressed, i, n);
            }
            out.write(0);
        }
        out.write(0x3B);
        return out.toByteArray();
    }

    private static byte[] lzw(byte[] indices) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BitWriter bits = new BitWriter(out);
        int clear = 256, end = 257;
        Map<Long, Integer> table = new HashMap<>();
        int nextCode = 258;
        int codeSize = 9;
        bits.write(clear, codeSize);
        int prefix = indices.length == 0 ? -1 : (indices[0] & 0xFF);
        for (int i = 1; i < indices.length; i++) {
            int k = indices[i] & 0xFF;
            long key = ((long) prefix << 8) | k;
            Integer existing = table.get(key);
            if (existing != null) {
                prefix = existing;
                continue;
            }
            bits.write(prefix, codeSize);
            if (nextCode < 4096) {
                table.put(key, nextCode++);
                if (nextCode > (1 << codeSize) && codeSize < 12) codeSize++;
            } else {
                bits.write(clear, codeSize);
                table.clear();
                nextCode = 258;
                codeSize = 9;
            }
            prefix = k;
        }
        if (prefix >= 0) bits.write(prefix, codeSize);
        bits.write(end, codeSize);
        bits.flush();
        return out.toByteArray();
    }

    private static final class BitWriter {
        private final ByteArrayOutputStream out;
        private int buffer;
        private int bits;
        BitWriter(ByteArrayOutputStream out) { this.out = out; }
        void write(int code, int size) {
            buffer |= code << bits;
            bits += size;
            while (bits >= 8) {
                out.write(buffer & 0xFF);
                buffer >>= 8;
                bits -= 8;
            }
        }
        void flush() {
            if (bits > 0) out.write(buffer & 0xFF);
            buffer = 0; bits = 0;
        }
    }

    private static void writeShort(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
    }

    private static void writeAscii(ByteArrayOutputStream out, String s) {
        for (int i = 0; i < s.length(); i++) out.write((byte) s.charAt(i));
    }
}
