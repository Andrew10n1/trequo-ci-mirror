package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.List;

/**
 * R10 pure checks for the analysis workspace: WCAG contrast ratio, minimum
 * touch target and scalable-text floor. Callers pass the colours/sizes a
 * surface actually uses; this class only judges them, it sets no theme.
 */
public final class AnalysisA11yCheck {

    public static final double MIN_CONTRAST_NORMAL_TEXT = 4.5;
    public static final double MIN_CONTRAST_LARGE_TEXT = 3.0;
    public static final double MIN_TOUCH_TARGET_DP = 48.0;
    public static final double MIN_TEXT_SP = 12.0;

    private AnalysisA11yCheck() {}

    /** WCAG 2.x contrast ratio between two 0xRRGGBB colours, 1.0..21.0. */
    public static double contrastRatio(int rgbA, int rgbB) {
        double la = luminance(rgbA), lb = luminance(rgbB);
        double hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static double luminance(int rgb) {
        return 0.2126 * channel((rgb >> 16) & 0xFF)
                + 0.7152 * channel((rgb >> 8) & 0xFF)
                + 0.0722 * channel(rgb & 0xFF);
    }

    private static double channel(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** Empty list means the surface passes all three R10 floors. */
    public static List<String> problems(int textRgb, int backgroundRgb, boolean largeText,
                                        double touchTargetDp, double textSp) {
        List<String> out = new ArrayList<>();
        double ratio = contrastRatio(textRgb, backgroundRgb);
        double needed = largeText ? MIN_CONTRAST_LARGE_TEXT : MIN_CONTRAST_NORMAL_TEXT;
        if (ratio < needed) {
            out.add(String.format(java.util.Locale.ROOT, "Contrast %.2f:1 is below %.1f:1", ratio, needed));
        }
        if (!(touchTargetDp >= MIN_TOUCH_TARGET_DP)) {
            out.add("Touch target " + touchTargetDp + "dp is below 48dp");
        }
        if (!(textSp >= MIN_TEXT_SP)) {
            out.add("Text " + textSp + "sp is below the 12sp floor");
        }
        return List.copyOf(out);
    }
}
