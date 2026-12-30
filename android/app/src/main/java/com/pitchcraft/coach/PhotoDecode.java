package com.pitchcraft.coach;

/**
 * Decode-size discipline for photography (photo-immersion lane,
 * 12 Dec 2026). Heroes and band photos were decoded at up to 1400px wide
 * regardless of the box they fill, and PhotoPanel used setImageResource
 * (full-size decode). A 2202x1422 press photo in a 360dp band is memory
 * spent on pixels nobody sees.
 *
 * <p>Rule: decode bounds first, then the largest power-of-two sample that
 * still covers the target box (never upscale, never sample below the
 * box). Target boxes are the real display sizes: band 1080x720, hero
 * 1080x1350, slot 1080x720. Pure Java math, unit-tested; the Android
 * decode call sites live in ClubPhotoStrip and PhotoPanel.
 */
final class PhotoDecode {

    static final int BAND_W = 1080, BAND_H = 720;
    static final int HERO_W = 1080, HERO_H = 1350;
    /** Decoded-bitmap cache budget: ~6 band frames at ARGB_8888. */
    static final long CACHE_BUDGET_BYTES = 24L * 1024 * 1024;

    private PhotoDecode() {
    }

    /** Largest power-of-two sample keeping both dimensions >= target. */
    static int sampleSize(int srcW, int srcH, int targetW, int targetH) {
        if (srcW <= 0 || srcH <= 0 || targetW <= 0 || targetH <= 0) return 1;
        int sample = 1;
        while (srcW / (sample * 2) >= targetW && srcH / (sample * 2) >= targetH) {
            sample *= 2;
        }
        return sample;
    }

    /** Estimated ARGB_8888 bytes after sampling. */
    static long decodedBytes(int srcW, int srcH, int sample) {
        if (srcW <= 0 || srcH <= 0 || sample <= 0) return 0;
        long w = Math.max(1, srcW / sample);
        long h = Math.max(1, srcH / sample);
        return w * h * 4L;
    }

    /** True when decoding this source into this box stays in budget. */
    static boolean withinBudget(int srcW, int srcH, int targetW, int targetH) {
        return decodedBytes(srcW, srcH, sampleSize(srcW, srcH, targetW, targetH))
                <= CACHE_BUDGET_BYTES;
    }
}
