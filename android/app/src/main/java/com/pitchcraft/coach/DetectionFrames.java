package com.pitchcraft.coach;

/** Pixel helpers for detector input: ARGB frame to interleaved RGB, and tile crops. Pure Java. */
final class DetectionFrames {
    private DetectionFrames() { }

    /** ARGB pixels (Bitmap.getPixels layout) to interleaved r,g,b bytes as ints, 3 per pixel. */
    static int[] toRgb(int[] argb) {
        int[] rgb = new int[argb.length * 3];
        for (int i = 0; i < argb.length; i++) {
            int p = argb[i];
            rgb[3 * i] = (p >> 16) & 0xFF;
            rgb[3 * i + 1] = (p >> 8) & 0xFF;
            rgb[3 * i + 2] = p & 0xFF;
        }
        return rgb;
    }

    /** Copies a tileW x tileH crop with top-left (x0, y0) out of an interleaved RGB frame of width w. */
    static int[] crop(int[] rgb, int w, int x0, int y0, int tileW, int tileH) {
        int[] out = new int[tileW * tileH * 3];
        for (int y = 0; y < tileH; y++) {
            System.arraycopy(rgb, ((y0 + y) * w + x0) * 3, out, y * tileW * 3, tileW * 3);
        }
        return out;
    }
}
