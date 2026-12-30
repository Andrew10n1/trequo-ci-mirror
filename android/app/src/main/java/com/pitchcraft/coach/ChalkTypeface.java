package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Handwriting face for chalkboard labels (spec §4.4).
 *
 * <p>Labels on the board are handwritten; numbers are not. The face is Caveat
 * (SIL OFL 1.1 — licence verified 5 Dec 2026 from
 * {@code google/fonts:ofl/caveat/OFL.txt}, "Copyright 2014 The Caveat Project
 * Authors"; the licence text ships at {@code assets/fonts/OFL-Caveat.txt}).
 * The font file itself is NOT in this push: the push route is text-only, so a
 * binary TTF cannot travel with it. Until a lane with binary push adds
 * {@code assets/fonts/Caveat-Regular.ttf} (or the variable
 * {@code Caveat[wght].ttf} from google/fonts), this loader falls back to the
 * face the spec names — the app's serif italic
 * ({@link EditorialUi#italic}, Source Serif 4 Italic, already bundled in
 * {@code res/font}) — at the same sizes. The board never crashes or renders
 * tofu for want of a font file: every load is guarded and the fallback chain
 * ends at the system serif italic.
 */
final class ChalkTypeface {
    /** Bundled Caveat candidates, in order. The variable font keeps its upstream name. */
    private static final String[] BUNDLED_CANDIDATES = {
            "fonts/Caveat-Regular.ttf", "fonts/Caveat[wght].ttf"};

    private static Typeface handwriting;

    private ChalkTypeface() {
    }

    /**
     * The handwriting face for board labels. Tries the bundled Caveat file
     * first, then the app's serif italic, then the system serif italic.
     * Never throws and never returns null.
     */
    static Typeface handwriting(Context context) {
        if (handwriting != null) return handwriting;
        if (context != null) {
            for (String asset : BUNDLED_CANDIDATES) {
                handwriting = tryLoadAsset(context, asset);
                if (handwriting != null) break;
            }
        }
        if (handwriting == null) handwriting = trySerifItalic(context);
        if (handwriting == null) handwriting = Typeface.create(Typeface.SERIF, Typeface.ITALIC);
        return handwriting;
    }

    /** One bundled-font attempt: null when the asset is absent or unreadable. */
    private static Typeface tryLoadAsset(Context context, String asset) {
        try {
            return Typeface.createFromAsset(context.getAssets(), asset);
        } catch (RuntimeException e) {
            return null; // No such asset (or an unreadable one): try the next candidate.
        }
    }

    /** The app's serif italic: null when it cannot load (null context included). */
    private static Typeface trySerifItalic(Context context) {
        if (context == null) return null;
        try {
            return EditorialUi.italic(context);
        } catch (RuntimeException e) {
            return null; // The bundled serif italic could not load; the system serif italic is next.
        }
    }
}
