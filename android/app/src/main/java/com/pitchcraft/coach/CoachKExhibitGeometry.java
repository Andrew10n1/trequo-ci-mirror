package com.pitchcraft.coach;

/** Coach K exhibit geometry (whole-family redesign 2026-12-30,
 *  coachk2). Pure, no Android deps, so the targeted lane test
 *  runs standalone before enqueue.
 *
 *  Defect at 5c81116c (CoachK internal 9/20): the framed work
 *  was a fixed 208dp whatever the room, so on a tall phone the
 *  room was mostly empty wall below the ask row, and at
 *  320-XL the caption wrapped ("Final/third") and choice A was
 *  sliced by the dock (87d2a4df judge). The frame is now sized
 *  from the ROOM: head, one-line caption, autosized question,
 *  three plaque rows, feedback line and ask row are reserved
 *  first and the artwork takes the rest, bounded so it stays a
 *  framed work (never a strip, never a poster). On a short
 *  room the frame gives height back to its floor so choices
 *  A-C stay whole above the dock; the ask row is the scroll
 *  cue there, never a sliced row. */
final class CoachKExhibitGeometry {
    private CoachKExhibitGeometry() {
    }

    /** Room head row + frame top margin. Pure. */
    static final int HEAD_DP = 62;
    /** One-line caption plaque (theme + counter), touch floor. Pure. */
    static final int CAPTION_DP = 48;
    /** Feedback block under the plaque rows at 1.0x: three
     *  reserved lines plus the defend row (coachk3). The old
     *  62dp reserve was fiction -- the verdict text was
     *  unbounded and the defend row appeared from GONE, so
     *  selecting an answer shoved the ask row down and the
     *  room jumped. Both are now reserved before the frame
     *  is sized, so selection never moves the room. Pure. */
    static final int FEEDBACK_DP = 115;
    /** Defend-in-writing plaque row, reserved INVISIBLE
     *  until an answer is picked. Pure. */
    static final int DEFEND_DP = 48;
    /** Verdict lines shown; the full why/cost stays in the
     *  live region / content description. Pure. */
    static final int FEEDBACK_LINES = 3;
    /** Ask plaque row + its top margin. Pure. */
    static final int ASK_DP = 76;
    /** Framed-work floor on short/XL rooms: still a work. Pure. */
    static final int FRAME_MIN_DP = 104;
    /** Framed-work cap on tall rooms: work, not poster. Pure. */
    static final int FRAME_MAX_DP = 300;
    /** Artwork desaturation: duotone violet, same as Profile;
     *  near-true colour (0.10) made the photo the loudest
     *  element in the room. Pure. */
    static final float ART_DESAT = 0.85f;

    /** Question display size cap by room width/font scale; the
     *  view autosizes down from here to at most three lines, so
     *  XL growth is bounded instead of pushing choice A under
     *  the dock. Pure. */
    static int questionSp(int widthDp, float fontScale) {
        if (fontScale >= 1.6f) return 26;
        if (widthDp > 0 && widthDp <= 340) return 28;
        if (fontScale >= 1.15f) return 30;
        return 34;
    }

    /** Stepped family scale (coachk21): only the hero
     *  question stepped at XL -- room numeral 44, title 38,
     *  viva headline 40, exhibit/stage heads and every hero
     *  plaque row stayed fixed, so at 320-DE-XL a door read
     *  57sp effective and DE titles wrapped unreserved
     *  lines over their programmes. 1.0x unchanged at every
     *  width; XL caps keep effective size growing while the
     *  hierarchy (numeral > title > exhibit > stage > row)
     *  holds whole. Pure. */
    static int steppedSp(int baseSp, int widthDp, float fontScale) {
        if (fontScale < 1.15f) return baseSp;
        boolean narrow = widthDp > 0 && widthDp <= 340;
        float cap;
        if (baseSp >= 40) cap = narrow ? 0.72f : 0.78f;
        else if (baseSp >= 34) cap = narrow ? 0.76f : 0.82f;
        else if (baseSp >= 28) cap = narrow ? 0.79f : 0.85f;
        else if (baseSp >= 22) cap = narrow ? 0.80f : 0.86f;
        else if (baseSp >= 17) cap = narrow ? 0.82f : 0.88f;
        else if (baseSp >= 14) cap = narrow ? 0.85f : 0.90f;
        else cap = narrow ? 0.88f : 0.92f;
        return Math.max(10, Math.round(baseSp * cap));
    }

    /** Plaque row floor: grows with font scale so a two-line
     *  answer label is never clipped. Pure. */
    static int plaqueRowDp(float fontScale) {
        float f = Math.max(0.85f, Math.min(2f, fontScale));
        return Math.max(64, Math.round(32 + 40 * f));
    }

    /** Reserved question block: three autosized lines max. Pure. */
    static int questionBlockDp(int widthDp, float fontScale) {
        float f = Math.max(0.85f, Math.min(2f, fontScale));
        int sp = questionSp(widthDp, fontScale);
        // Autosize floor 20sp bounds XL: effective line height
        // is capped, the type shrinks instead of the layout.
        float lineDp = Math.min(sp * f, 44f) * 1.05f;
        return Math.round(3 * lineDp) + 26;
    }

    /** Reserved verdict text: FEEDBACK_LINES lines at 14sp,
     *  font scale capped so XL shrinks the frame, not the
     *  choices. Pure. */
    static int feedbackTextDp(float fontScale) {
        float f = Math.max(0.85f, Math.min(1.6f, fontScale));
        return Math.round(FEEDBACK_LINES * 14f * f * 1.25f) + 14;
    }

    /** Verdict text + defend row, reserved whole. Pure. */
    static int feedbackBlockDp(float fontScale) {
        return feedbackTextDp(fontScale) + DEFEND_DP;
    }

    /** Everything except the framed work. Pure. */
    static int reserveDp(int widthDp, float fontScale) {
        return HEAD_DP + CAPTION_DP + questionBlockDp(widthDp, fontScale)
                + 3 * plaqueRowDp(fontScale) + feedbackBlockDp(fontScale) + ASK_DP;
    }

    /** Framed-work height from the room (viewport minus dock).
     *  411x823: 173dp work, ask whole above dock, and the
     *  verdict/defend block already inside the room so a tap
     *  moves nothing. 320x572:
     *  104dp floor, choices A-C whole, ask is scroll cue.
     *  320-XL: floor holds, caption one line, A whole. Pure. */
    static int frameHeightDp(int roomDp, int widthDp, float fontScale) {
        if (roomDp <= 0) return FRAME_MIN_DP;
        int raw = roomDp - reserveDp(widthDp, fontScale);
        if (raw < FRAME_MIN_DP) return FRAME_MIN_DP;
        return Math.min(FRAME_MAX_DP, raw);
    }

    /** Bottom of choice C in the room: must stay above the
     *  dock (room bottom) at 411 and 320, 1.0x. Pure. */
    static int choicesBottomDp(int roomDp, int widthDp, float fontScale) {
        return HEAD_DP + frameHeightDp(roomDp, widthDp, fontScale)
                + CAPTION_DP + questionBlockDp(widthDp, fontScale)
                + 3 * plaqueRowDp(fontScale);
    }

    /** Bottom of choice A: whole above the dock even at
     *  320-XL, where B/C are the scroll cue. Pure. */
    static int choiceABottomDp(int roomDp, int widthDp, float fontScale) {
        return HEAD_DP + frameHeightDp(roomDp, widthDp, fontScale)
                + CAPTION_DP + questionBlockDp(widthDp, fontScale)
                + plaqueRowDp(fontScale);
    }

    /** Bottom of the ask row: whole above the dock on a tall
     *  room. Pure. */
    static int askBottomDp(int roomDp, int widthDp, float fontScale) {
        return choicesBottomDp(roomDp, widthDp, fontScale)
                + feedbackBlockDp(fontScale) + ASK_DP;
    }
}
