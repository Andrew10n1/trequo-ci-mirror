package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Type roles (16 Dec 2026, round-5 mockups). All bundled faces are SIL OFL 1.1; the licence texts
 * ship in {@code assets/fonts/} and {@code brand/}:
 * <ul>
 *   <li>Display: Bodoni Moda, italic, weight 500 (a Bodoni-style didone) for headlines and numerals.</li>
 *   <li>Interface: Hanken Grotesk (variable weight) for body and controls.</li>
 *   <li>Data: IBM Plex Mono for timecodes, coordinates, kickers and measured values.</li>
 *   <li>Reader body: Source Serif 4 Regular for long editorial text (unchanged).</li>
 *   <li>Legacy {@link #display(Context)} stays Noto Serif Display Bold so untouched screens keep their look.</li>
 * </ul>
 * Every loader falls back to a system face if the font cannot be read.
 */
final class TrequoType {
    private static Typeface display;
    private static Typeface body;
    private static Typeface bodoniItalic;
    private static Typeface bodoni;
    private static Typeface sans;
    private static Typeface sansMedium;
    private static Typeface sansSemi;
    private static Typeface mono;
    private static Typeface monoMedium;

    private TrequoType() {
    }

    static Typeface display(Context c) {
        // Lane A redo 2026-12-28 (owner 2/20): legacy display
        // alias is Hanken semibold; serif display retired from UI.
        return sansSemibold(c);
    }

    /** Editorial reader body face (Source Serif 4 Regular). Falls back to the system serif if the font cannot load. */
    static Typeface body(Context c) {
        if (body == null) {
            try {
                body = c.getResources().getFont(R.font.source_serif4_regular);
            } catch (RuntimeException e) {
                body = Typeface.create("serif", Typeface.NORMAL);
            }
        }
        return body;
    }

    /** Bodoni Moda italic 500: the headline and big-numeral face of the round-5 design. */
    static Typeface headline(Context c) {
        // Lane A redo 2026-12-28 (owner 2/20): headline is Hanken
        // semibold; Bodoni display retired from UI chrome.
        // Serif survives only as reader body + TQ mark.
        return sansSemibold(c);
    }

    /** Bodoni Moda upright 500, for wordmark-style text. */
    static Typeface headlineUpright(Context c) {
        if (bodoni == null) {
            bodoni = variable(c, "fonts/BodoniModa-Variable.ttf", "'wght' 500",
                    Typeface.create("serif", Typeface.BOLD));
        }
        return bodoni;
    }

    /** Hanken Grotesk 400: body and control text. */
    static Typeface sans(Context c) {
        if (sans == null) {
            sans = variable(c, "fonts/HankenGrotesk-Variable.ttf", "'wght' 400",
                    Typeface.create("sans-serif", Typeface.NORMAL));
        }
        return sans;
    }

    /** Hanken Grotesk 500: labels and titles. */
    static Typeface sansMedium(Context c) {
        if (sansMedium == null) {
            sansMedium = variable(c, "fonts/HankenGrotesk-Variable.ttf", "'wght' 500",
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return sansMedium;
    }

    /** Hanken Grotesk 600: buttons. */
    static Typeface sansSemibold(Context c) {
        if (sansSemi == null) {
            sansSemi = variable(c, "fonts/HankenGrotesk-Variable.ttf", "'wght' 600",
                    Typeface.create("sans-serif-medium", Typeface.BOLD));
        }
        return sansSemi;
    }

    /** IBM Plex Mono Regular: data. Digits are tabular by design. */
    static Typeface mono(Context c) {
        if (mono == null) {
            mono = asset(c, "fonts/IBMPlexMono-Regular.ttf", Typeface.create("monospace", Typeface.NORMAL));
        }
        return mono;
    }

    /** IBM Plex Mono Medium: kickers, timecodes and measured values. */
    static Typeface monoMedium(Context c) {
        if (monoMedium == null) {
            monoMedium = asset(c, "fonts/IBMPlexMono-Medium.ttf", Typeface.create("monospace", Typeface.BOLD));
        }
        return monoMedium;
    }

    private static Typeface asset(Context c, String path, Typeface fallback) {
        try {
            return Typeface.createFromAsset(c.getAssets(), path);
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static Typeface variable(Context c, String path, String settings, Typeface fallback) {
        try {
            Typeface t = new Typeface.Builder(c.getAssets(), path).setFontVariationSettings(settings).build();
            return t != null ? t : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
