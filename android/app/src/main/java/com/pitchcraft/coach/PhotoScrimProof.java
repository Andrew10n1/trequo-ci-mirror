package com.pitchcraft.coach;

/**
 * Scrim/contrast proof for photo heroes (photo-immersion lane,
 * 12 Dec 2026). Type over photography is only premium if it is readable
 * on the worst frame, not the average one. Worst case is a pure-white
 * photograph under the deep-purple scrim: composite the scrim colour at
 * alpha {@code a} over white, then measure WCAG contrast of the text
 * colours against that composite.
 *
 * <p>Coach's Notebook note (15 Dec 2026): the app page re-themed to warm
 * paper, but photo heroes keep a dark scrim with light copy — this file is
 * the light-on-photography set, mirroring PremiumUi.PITCH_TEXT /
 * PITCH_MARK family (light ink on dark washes over photographs). The scrim uses
 * PremiumUi.DEEP, which over a photograph reads as the
 * same dark wash. MEASURED ratios below are re-asserted by the test.
 *
 * <p>Measured 15 Dec 2026 (and asserted in PhotoImmersionTest): at
 * bottom alpha 0.90 over white, cream is 13.6:1, gold 9.0:1, secondary
 * 11.9:1 and even muted 6.0:1 — all pass the 4.5:1 text floor. At 0.80
 * muted falls to 4.3:1 and fails. Hence {@link #MIN_BOTTOM_ALPHA}:
 */
final class PhotoScrimProof {

    static final int DEEP = PremiumUi.PHOTO_DEEP;      // PremiumUi.DEEP over photos: dark wash
    static final int CREAM = PremiumUi.PITCH_TEXT;     // PremiumUi.PITCH_TEXT (light ink on photos)
    static final int SECONDARY = PremiumUi.PHOTO_SECONDARY; // warm light secondary on photos
    static final int MUTED = PremiumUi.PHOTO_MUTED;     // muted warm grey on photos: 6.0:1 at 0.90, 4.3:1 at 0.80 (keeps the floor)
    static final int GOLD = PremiumUi.PITCH_MARK;      // PremiumUi.PITCH_MARK (light gold on photos)

    static final double TEXT_MIN = 4.5;
    static final float MIN_BOTTOM_ALPHA = 0.90f;

    private PhotoScrimProof() {
    }

    /** Scrim colour composited at alpha over a pure-white photograph. */
    static int worstCaseGround(float alpha) {
        float a = Math.max(0f, Math.min(1f, alpha));
        int r = Math.round(a * ((DEEP >> 16) & 0xFF) + (1f - a) * 255f);
        int g = Math.round(a * ((DEEP >> 8) & 0xFF) + (1f - a) * 255f);
        int b = Math.round(a * (DEEP & 0xFF) + (1f - a) * 255f);
        return PremiumUi.ALPHA_100 | (r << 16) | (g << 8) | b;
    }

    static double contrastRatio(int foreground, int background) {
        double a = luminance(foreground);
        double b = luminance(background);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(int argb) {
        return 0.2126 * linear((argb >> 16) & 0xFF)
                + 0.7152 * linear((argb >> 8) & 0xFF)
                + 0.0722 * linear(argb & 0xFF);
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** True when every text colour passes 4.5:1 at this scrim alpha, worst case. */
    static boolean passesAt(float alpha) {
        int ground = worstCaseGround(alpha);
        return contrastRatio(CREAM, ground) >= TEXT_MIN
                && contrastRatio(SECONDARY, ground) >= TEXT_MIN
                && contrastRatio(MUTED, ground) >= TEXT_MIN
                && contrastRatio(GOLD, ground) >= TEXT_MIN;
    }
}
