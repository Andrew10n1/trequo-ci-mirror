package com.pitchcraft.coach;

/**
 * Lane 6 (2026-12-22): ARGB -> YUV 4:2:0 (BT.601, limited range) for the
 * board MP4 encoder. Pure logic over pixel arrays so the colour maths is
 * JVM-testable without a codec; {@link BoardMp4Export} copies these planes
 * into the codec input image honouring its row/pixel strides.
 *
 * <p>Chroma is sampled from the top-left pixel of each 2x2 block. Board
 * renders are flat colour with hard edges, so averaging would only bleed
 * marker colours into the pitch; sampling keeps edges where they were drawn.
 * Width and height must be even (H.264 macroblock requirement); callers
 * scale/crop before converting.
 */
final class Yuv420 {
    private Yuv420() {}

    static final class Planes {
        final byte[] y;
        final byte[] u;
        final byte[] v;
        final int width;
        final int height;

        Planes(byte[] y, byte[] u, byte[] v, int width, int height) {
            this.y = y;
            this.u = u;
            this.v = v;
            this.width = width;
            this.height = height;
        }
    }

    static Planes fromArgb(int[] argb, int width, int height) {
        if (argb == null || width <= 0 || height <= 0
                || (width & 1) != 0 || (height & 1) != 0
                || argb.length < width * height) {
            throw new IllegalArgumentException("even dimensions and full frame required");
        }
        byte[] y = new byte[width * height];
        byte[] u = new byte[(width / 2) * (height / 2)];
        byte[] v = new byte[(width / 2) * (height / 2)];
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                int px = argb[row * width + col];
                int r = (px >> 16) & 0xFF;
                int g = (px >> 8) & 0xFF;
                int b = px & 0xFF;
                y[row * width + col] = (byte) clamp(
                        ((66 * r + 129 * g + 25 * b + 128) >> 8) + 16);
                if ((row & 1) == 0 && (col & 1) == 0) {
                    int ci = (row / 2) * (width / 2) + (col / 2);
                    u[ci] = (byte) clamp(
                            ((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128);
                    v[ci] = (byte) clamp(
                            ((112 * r - 94 * g - 18 * b + 128) >> 8) + 128);
                }
            }
        }
        return new Planes(y, u, v, width, height);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
