package com.pitchcraft.coach;

/** Settings exhibit geometry (settings22 whole-family redesign):
 *  one room per page, framed duotone artwork, numbered plaque
 *  index, wall-label body type. The painting grew and the void
 *  shrank (index frame 240 -> 288dp in a 560 -> 500dp room,
 *  section frame 132 -> 232dp in a 300 -> 460dp room) so the
 *  first viewport is artwork + plate + headline, never a text
 *  list under a strip. Heights letterbox as type grows so XL
 *  never puts the rope through plate/title.
 *
 *  Deterministic type fit replaces autosize trust: train74
 *  frames still broke Erscheinung/sbild, Benachrichti/gungen
 *  and Einstellun/gen mid-word at 320-DE, because the plaque
 *  names had no fit at all and the headline autosize floor
 *  multiplied by fontScale. Every Settings headline, plaque
 *  name and action label now sizes from its longest word, the
 *  real width and the real fontScale, so a German compound
 *  shrinks whole instead of splitting. Pure, gate-tested. */
final class SettingsExhibit {
    static final int ROOM_DP = 500;
    static final int FRAME_DP = 288;
    static final int SECTION_ROOM_DP = 460;
    static final int SECTION_FRAME_DP = 232;
    static final int PLAQUE_ROW_DP = 72;
    static final int ACTION_DP = 64;
    static final float ART_DESAT = 0.85f;

    /** Above-fold word budget (exhibit genre): worst DE index =
     *  back 2 + plate 2 + title 1 + four plaque names 4 + dock
     *  5 = 14; worst DE section = back 2 + plate 3 + title 1 +
     *  kicker 2 + first label lines 8 + dock 5 = 21. */
    static final int ABOVE_FOLD_WORD_BUDGET = 25;
    static final int INDEX_WORDS_ABOVE_FOLD_DE = 14;
    static final int SECTION_WORDS_ABOVE_FOLD_DE = 21;

    private SettingsExhibit() {
    }

    static int roomHeightDp(float fontScale) {
        int shrink = Math.round(80f * Math.max(0f, Math.min(1f, fontScale - 1f)));
        return ROOM_DP - shrink;
    }

    static int frameHeightDp(float fontScale) {
        int shrink = Math.round(64f * Math.max(0f, Math.min(1f, fontScale - 1f)));
        return FRAME_DP - shrink;
    }

    static int sectionRoomHeightDp(float fontScale) {
        int shrink = Math.round(60f * Math.max(0f, Math.min(1f, fontScale - 1f)));
        return SECTION_ROOM_DP - shrink;
    }

    static int sectionFrameHeightDp(float fontScale) {
        int shrink = Math.round(48f * Math.max(0f, Math.min(1f, fontScale - 1f)));
        return SECTION_FRAME_DP - shrink;
    }

    /** Longest whitespace-delimited word: the unit that must
     *  never split. Hyphenated compounds may break at the
     *  hyphen, so they count as their longest part. */
    static int longestWord(String text) {
        int longest = 0;
        if (text == null) return 0;
        for (String word : text.split("[\\s\\-]+")) {
            longest = Math.max(longest, word.length());
        }
        return longest;
    }

    private static float scale(float fontScale) {
        return Math.max(1f, Math.min(2f, fontScale));
    }

    /** Fit sp so the longest word fits whole: estimated serif
     *  advance 0.54em/char (conservative for Bodoni caps and
     *  for the stub-mirror fallback serif), title box padding
     *  24dp each side. Einstellungen: 51sp at 411, 38 at 320,
     *  29 at 320-XL. Benachrichtigungen: 37 / 27 / 21. */
    static int headlineSp(String title, int widthDp, float fontScale, int maxSp) {
        int width = widthDp > 0 ? widthDp : 411;
        int longest = Math.max(1, longestWord(title));
        float fit = (width - 48f) / (longest * 0.54f * scale(fontScale));
        return Math.max(18, Math.min(maxSp, (int) Math.floor(fit)));
    }

    /** Plaque index name fit: row spends 32dp body padding,
     *  40dp numeral and 30dp arrow gutter before the name.
     *  Benachrichtigungen at 320-XL: 17sp whole, never split. */
    static int plaqueNameSp(String name, int widthDp, float fontScale) {
        int width = widthDp > 0 ? widthDp : 411;
        int longest = Math.max(1, longestWord(name));
        float fit = (width - 102f) / (longest * 0.52f * scale(fontScale));
        return Math.max(15, Math.min(21, (int) Math.floor(fit)));
    }

    /** Plaque action label fit (sans semibold, 0.50em/char,
     *  full body width). Long DE labels shrink whole. */
    static int actionSp(String label, int widthDp, float fontScale) {
        int width = widthDp > 0 ? widthDp : 411;
        int longest = Math.max(1, longestWord(label));
        float fit = (width - 32f) / (longest * 0.50f * scale(fontScale));
        return Math.max(14, Math.min(16, (int) Math.floor(fit)));
    }
}
