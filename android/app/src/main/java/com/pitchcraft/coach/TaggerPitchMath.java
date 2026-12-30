package com.pitchcraft.coach;

import java.util.Locale;

/**
 * Coordinate mapping for the tagger pitch, with no Android classes so it can be unit-tested on the JVM.
 * Positions are normalised 0..1: x runs along the length (attack left to right), y across the width.
 * The centre is the default placement.
 */
final class TaggerPitchMath {
    static final double CENTRE = 0.5;

    private TaggerPitchMath() {
    }

    /**
     * Normalised position of a touch inside the pitch rectangle (left, top, width, height), clamped to 0..1.
     * A zero-size rectangle or a NaN touch returns the centre, so a stray event never places a dot off the pitch.
     */
    static double[] normalise(float touchX, float touchY, float left, float top, float width, float height) {
        if (!(width > 0) || !(height > 0) || Float.isNaN(touchX) || Float.isNaN(touchY)) {
            return new double[] {CENTRE, CENTRE};
        }
        return new double[] {clamp((touchX - left) / width), clamp((touchY - top) / height)};
    }

    /** Pixel coordinate for a normalised position along a span that starts at {@code start} and is {@code length} long. */
    static float toPixel(double normalised, float start, float length) {
        return start + (float) (clamp(normalised) * length);
    }

    /** Clamp to 0..1. NaN reads as the centre. */
    static double clamp(double value) {
        if (Double.isNaN(value)) {
            return CENTRE;
        }
        return Math.max(0, Math.min(1, value));
    }

    /** Plain-language readout for the status line and screen readers. The default placement reads "centre". */
    static String describe(double x, double y) {
        if (clamp(x) == CENTRE && clamp(y) == CENTRE) {
            return "centre";
        }
        return String.format(Locale.ROOT, "%d%% along, %d%% across",
                Math.round(clamp(x) * 100), Math.round(clamp(y) * 100));
    }
}
