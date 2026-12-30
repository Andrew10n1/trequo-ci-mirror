package com.pitchcraft.coach;

/** Pure Learn sizing reserves, extracted from LearnHub (god-file gate). Values identical; LearnHub delegates. */
final class LearnHubSizing {
    private LearnHubSizing() {
    }

    /** Scene-card peek reserved above the floating dock in the
     *  first viewport: stage top margin 14dp + word strip ~78dp
     *  (8dp pad + 58sp line) + 24dp of pitch art + 12dp air, so
     *  the big word ("Build.") and a labelled slice of the board
     *  sit WHOLE above the dock. The old 84dp reserve ended
     *  exactly at the word's baseline: video check 22 Dec showed
     *  the word kissing the dock top with the green stage sliced
     *  behind the pill. */
    // Whole-screen redesign (ref 11): artwork hero taller, scene
    // card peeks as a labelled word strip only (76 = 14 margin +
    // 48 word + 14 air), not a sliced dark stage + void.
    // Proof matrix 2026-12-28: 92dp peek showed only the pitch
    // top line + one marker at 320, sliced by the dock. 140 =
    // 14 margin + 48 word + 66 pitch slice + 12 air above dock.
    // Proof matrix 2026-12-29: the 156dp peek sliced the
    // mini-pitch at the dock on every width. Word strip only
    // (14 margin + 48 word + 26 air): the pitch plate (top at
    // 14+84=98dp) starts below the dock and scrolls in whole.
    static final int SCENE_PEEK_DP = 88;
    /** Word-strip part of the scene peek (pad + display line) at
     *  normal text; it is type, so it grows with the font scale. */
    static final int SCENE_WORD_STRIP_DP = 48;
    /** Track row reserve at normal text (MockLearn.addTop). */
    static final int TRACK_ROW_RESERVE_DP = 52;

    /** First-viewport reserve under the Learn hero, in the order
     *  the page actually builds (hero, plaque CTA, scene stage):
     *  plaque zone 69 (12 rule margin + 1 rule + 56 CTA) + scene
     *  word bottom 68 (14 stage margin + 20 word pad + 34 word
     *  line) = 137. HeroState adds its 16dp dock-clear air, so
     *  the whole "Build." word sits above the dock and the pitch
     *  plate (top at stage + 84) starts below it, scrolling in
     *  whole. The old hardcoded 84 reserve ignored the plaque
     *  zone: at 320x640 the word was orphan-sliced by the dock
     *  (rp-320-learn, exact head 3fc99386), and the stage frame
     *  edge read as a sliced box at 411. Pure. */
    static final int PLAQUE_ZONE_DP = 69;
    static final int SCENE_WORD_BOTTOM_DP = 68;
    static final int FIRST_VIEWPORT_RESERVE_DP =
            PLAQUE_ZONE_DP + SCENE_WORD_BOTTOM_DP;

    /** Below-fold plaque action grammar (whole-family residual
     *  2026-12-30): square hairline row, never a boxed button. */
    static final int PLAQUE_ACTION_RADIUS_DP = 0;
    static final int PLAQUE_ACTION_MIN_DP = 56;

    /** Catalogue room (Learn2 whole-family, 2026-12-30, base
     *  dbd4a51a): the track catalogue under the hero was still an
     *  FM data table (Track/Progress column header, gold segment
     *  bars repeated per track, play glyph, mono fraction) with
     *  English-only chrome. It is now the same exhibit index as
     *  the hero plaque: square, hairline rows, serif titles and
     *  numerals, one cream progress rule per track, no gold
     *  below the hero frame, EN+DE copy from resources. */
    static final int CATALOGUE_RADIUS_DP = 0;
    static final int CATALOGUE_TOGGLE_MIN_DP = 56;
    static final int CATALOGUE_RULE_DP = 2;

    /** Cover + expanded-track room (Learn3 whole-family,
     *  2026-12-30, base b0b7d0b2): the catalogue covers and the
     *  expanded track structure were the last dashboard grammar
     *  in Learn (ghost numeral, proficiency ring and percent,
     *  accent top bar, uppercase English TRACK/PROFICIENT, mono
     *  fraction, boxed disclosure cards, pill button). They now
     *  speak the hero plaque grammar: square framed plate,
     *  hairline inset frame, display numerals/titles, one cream
     *  progress rule, plaque disclosure rows, EN+DE copy. */
    /** Graded artefact room (Learn4 whole-family, 2026-12-30,
     *  base 5aa46c44): the artefact editor, rubric self-check,
     *  save/Coach K actions and mastery map inside the expanded
     *  track were the last generic shared chrome in Learn
     *  (addDisclosure/button/edit/addButtonTo). They now speak
     *  the same plaque grammar as the structure panel above
     *  them: square hairline rows at the 56dp floor, display
     *  titles, no box, no pill, no gold below the hero frame. */
    static final int ARTEFACT_RADIUS_DP = 0;
    static final int ARTEFACT_ROW_MIN_DP = 56;

    /** Recall room (Learn5 whole-family, 2026-12-30, base
     *  787e614f): quick recall was the last generic card in
     *  Learn (glass card, accent label, boxed pill options,
     *  green/red verdict, English-only chrome). It now speaks
     *  the plaque grammar: square hairline room, A-D plaque
     *  rows at the 56dp floor, display question/verdict, no
     *  gold below the hero frame, EN+DE copy. */
    static final int RETRIEVAL_RADIUS_DP = 0;
    static final int RETRIEVAL_ROW_MIN_DP = 56;

    /** Index + folio room (Learn6 whole-family, 2026-12-30,
     *  base 0d05f0a6): the journey index current rule and the
     *  scene-folio segments still drew accent/gold below the
     *  hero frame, the folio label was letterspaced English
     *  ("SCENE 02 / 05"), spoken stop state was English-only,
     *  the reader-expand snapshot subtitle stayed English, and
     *  the collections toggle sat at 48dp under the 56dp plaque
     *  floor. Cream rules, sentence-case folio, EN+DE spoken
     *  copy, localised snapshot, one 56dp floor. */
    /** Chapter + entry index room (Learn7 whole-family,
     *  2026-12-30, base cb52742d): the chapter posters under
     *  the scene plate were still a Netflix rail (horizontal
     *  scroll, gradient shade, mono kicker, title over photo,
     *  English spoken label) and the entry rows kept an arrow
     *  column. Framed-plate plaque rows, sentence-case folio,
     *  display titles whole at 320, EN+DE copy, no shade, no
     *  arrow, gold once in the hero frame. */
    static final int CHAPTER_RADIUS_DP = 0;
    static final int CHAPTER_PLATE_DP = 88;
    static final int CHAPTER_ROW_MIN_DP = 112;
    static final int INDEX_RULE_DP = 2;
    static final int FOLIO_SEGMENT_DP = 3;
    static final int COLLECTION_RADIUS_DP = 0;
    static final int COLLECTION_ROW_MIN_DP = 56;

    static final int COVER_FRAME_INSET_DP = 12;
    static final int COVER_RULE_DP = 2;
    static final int PANEL_RADIUS_DP = 0;
    static final int PANEL_TOGGLE_MIN_DP = 56;

    /** Cream progress-rule fill, permille of the row width.
     *  Pure; clamped, empty track reads 0, never negative. */
    static int catalogueProgressPermille(int done, int total) {
        if (total <= 0 || done <= 0) return 0;
        if (done >= total) return 1000;
        return Math.round(1000f * done / total);
    }

    /** Reserve at a font scale: the scene word line grows with
     *  type (28sp line, +36dp at 2.0x, as scenePeekDp), the
     *  plaque zone and margins do not. Pure; normal text is
     *  exactly FIRST_VIEWPORT_RESERVE_DP. */
    static int firstViewportReserveDp(float fontScale) {
        float fs = Math.max(1f, Math.min(2f, fontScale));
        return FIRST_VIEWPORT_RESERVE_DP + Math.round(36f * (fs - 1f));
    }

    /** Scene peek reserve at a font scale: the word strip scales
     *  with type (XL text is taller), the margin/pitch/air do not.
     *  Pure; at normal text this is exactly SCENE_PEEK_DP, so the
     *  settled first viewport is unchanged and only larger text
     *  shrinks the hero instead of sliding the word behind the dock. */
    static int scenePeekDp(float fontScale) {
        float fs = Math.max(1f, Math.min(2f, fontScale));
        // XL: word line doubles and the stage grows 84dp; reserve
        // both or only a thin pitch slice peeks above the dock
        // (proof matrix 2026-12-28 learn XL).
        return SCENE_PEEK_DP + Math.round(36f * (fs - 1f));
    }

    /** Track row reserve at a font scale: the kicker wraps to three
     *  lines at XL (MockLearn caps it there), each line growing with
     *  type. Pure; normal text keeps the proven 52. */
    static int trackRowReserveDp(float fontScale) {
        float fs = Math.max(1f, Math.min(2f, fontScale));
        return TRACK_ROW_RESERVE_DP + Math.round(3 * 11 * 1.2f * (fs - 1f));
    }

    /** Everything reserved under the hero so CTA, track row and the
     *  labelled scene peek sit whole above the floating dock.
     *  Pure; normal text is 56+12+52+10+76. */
    static int belowHeroReserveDp(float fontScale) {
        return belowHeroReserveDp(fontScale, 411);
    }

    /** Width-aware: at 320 the track line wraps to 3 lines
     *  (~80dp, not 52), eating the scene peek and pushing the
     *  mini-pitch under the dock. Reserve the wrapped height. */
    static int belowHeroReserveDp(float fontScale, int widthDp) {
        int track = trackRowReserveDp(fontScale)
                + (widthDp > 0 && widthDp < 360 ? 28 : 0);
        return 56 + 12 + track + 10 + scenePeekDp(fontScale);
    }

    /** Decision pitch height: 72% of width, capped at 46% of screen
     *  height and a 300dp floor at phone widths. Pure, pinned. */
    static int decisionPitchHeightPx(int widthPx, int heightPx, float density) {
        int byWidth = Math.round(widthPx * 0.72f);
        int floor = Math.round(300f * density);
        // 46%-of-window cap, but the 300dp floor wins when the window
        // still leaves >=320dp for the surrounding decision content
        // (320x640dp: cap 883px shrank the board under its floor even
        // though 640-300=340dp remains; short landscape windows keep
        // the 46% cap and cannot overflow).
        int cap = Math.max(Math.round(heightPx * 0.46f),
                Math.min(floor, heightPx - Math.round(320f * density)));
        return Math.max(Math.min(byWidth, cap), Math.min(floor, cap));
    }

    /** Quiz question size: 32sp at 1.0x, 24sp floor at XL. Pure. */
    static float quizQuestionSp(float fontScale) {
        float scale = Math.max(1f, fontScale);
        return Math.max(24f, Math.min(32f, 48f / scale));
    }
}
