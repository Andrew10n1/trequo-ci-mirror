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
    /** One hand for the whole family (coachk25): every
     *  Coach K touch target -- counter, answer, defend,
     *  ask, plaque row/field, suggestion, viva action --
     *  stands at least this tall (and the counter this
     *  wide). Before, the family asked one hand to hit
     *  48 (counter/defend), 56 (plaque rows/fields/ask)
     *  and 60/64 (answers) in the same room. Pure. */
    static final int TOUCH_DP = 64;
    /** One measure for the whole family (coachk26): the
     *  rooms and viva hung at a 24dp wall side with 14dp
     *  plaque-row insets and 12dp row air, while the hero
     *  answers stood at 8/4, the ask row at 2/8 and the
     *  defend row flush -- three measures in one gallery,
     *  so no label edge ever lined up down the wall.
     *  Every row in hero, entrance, rooms and viva now
     *  stands on these pins. Pure. */
    static final int WALL_SIDE_DP = 24;
    static final int ROW_INSET_DP = 14;
    static final int ROW_AIR_DP = 12;
    /** Answer index column (A/B/C) inside the row inset. */
    static final int INDEX_COL_DP = 24;
    /** Everything an answer label cannot use: both wall
     *  sides, both row insets and the index column, so
     *  whole-word line counts measure the real row. */
    static final int OPTION_INSET_DP = 2 * WALL_SIDE_DP
            + 2 * ROW_INSET_DP + INDEX_COL_DP;
    /** Two leadings for the whole family (coachk26):
     *  wall/plaque words breathe at 1.35 and the words
     *  the viewer came to read (verdict, reply passage,
     *  remembered quote) at 1.45 -- the hero rows and
     *  verdict ran font-default beside the rooms' set
     *  leadings, so the same voice changed rhythm at
     *  the hero threshold. Display heads keep their
     *  tight serif leading everywhere. Pure. */
    static final float WALL_LEADING = 1.35f;
    static final float READING_LEADING = 1.45f;
    /** One ink, one rule for the whole family (coachk27):
     *  the hero wrote in four ink strengths (0.85 wall,
     *  0.75 counter, 0.70 verdict, 0.55 index) while the
     *  rooms ruled every wall in solid label lavender and
     *  the hero framed/ruled in the world hairline; the
     *  selected bar was 2dp in the hero (its own comment
     *  said 3) and 3dp in the rooms, the hero alone spent
     *  a 0.14 tint on selection, and the frame mat sat at
     *  10dp, off the 4dp grid every other measure stands
     *  on. Two ink tiers now: wall words at 0.85, label
     *  words (kicker, counter, index) at 0.70, reading
     *  words full ink; one 1dp hairline in the world
     *  hairline ink on every wall; one 3dp bar for the
     *  selected/primary/focused state and no tint, so
     *  gold is spent exactly once; mat = row air. Pure. */
    static final float WALL_INK_ALPHA = 0.85f;
    static final float LABEL_INK_ALPHA = 0.70f;
    static final int HAIRLINE_DP = 1;
    static final int BAR_DP = 3;
    static final int MAT_DP = ROW_AIR_DP;
    /** Caption plaque (theme + counter action), reserved
     *  at the touch floor so the counter never borrows
     *  height from the frame or the question. Pure. */
    static final int CAPTION_DP = TOUCH_DP;
    /** Feedback block under the plaque rows at 1.0x: three
     *  reserved lines plus the defend row (coachk3). The old
     *  62dp reserve was fiction -- the verdict text was
     *  unbounded and the defend row appeared from GONE, so
     *  selecting an answer shoved the ask row down and the
     *  room jumped. Both are now reserved before the frame
     *  is sized, so selection never moves the room. Pure. */
    static final int FEEDBACK_DP = 139;
    /** Defend-in-writing plaque row at the touch floor,
     *  reserved INVISIBLE until an answer is picked, so
     *  choosing an answer still moves nothing. Pure. */
    static final int DEFEND_DP = TOUCH_DP;
    /** Verdict lines shown; the full why/cost stays in the
     *  live region / content description. Pure. */
    static final int FEEDBACK_LINES = 3;
    /** Ask plaque row at the touch floor + its top
     *  margin (24). The frame, never the dock, pays for
     *  the taller hand and the reading leading
     *  (coachk26): at 411x823 1.0x the work hangs
     *  121dp and the ask row still ends whole at the
     *  room foot; at 411 XL the frame holds its 104dp
     *  floor, choices stay whole, and the ask row is
     *  the scroll cue, as on a short room. Pure. */
    static final int ASK_DP = TOUCH_DP + 24;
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
        return Math.round(FEEDBACK_LINES * 14f * f
                * READING_LEADING) + 14;
    }

    /** Verdict text + defend row, reserved whole. Pure. */
    static int feedbackBlockDp(float fontScale) {
        return feedbackTextDp(fontScale) + DEFEND_DP;
    }

    /** Whole-word lines (coachk22): DE options run to 99
     *  chars and verdicts to 185+ while the hero capped
     *  answers at two ellipsised lines and the verdict at
     *  three -- the eye never saw the whole word, only
     *  TalkBack did. Lines are estimated from the actual
     *  longest copy at the stepped size (0.52em mean glyph,
     *  word-wrap slack in the ceiling), so the frame gives
     *  height back instead of the copy being cut. Pure. */
    static int wholeLines(int chars, int widthDp, int sp,
            float fontScale, int insetDp) {
        if (chars <= 0) return 0;
        float f = Math.max(0.85f, Math.min(2f, fontScale));
        float usable = Math.max(80f, widthDp - insetDp);
        float charsPerLine = Math.max(8f,
                usable / (sp * f * 0.52f));
        return Math.max(1,
                (int) Math.ceil(chars / charsPerLine));
    }

    /** Caption plaque with the theme wrapped whole, never
     *  ellipsised beside the counter. Pure. */
    static int captionDp(int themeChars, int widthDp,
            float fontScale) {
        int lines = wholeLines(themeChars, widthDp,
                steppedSp(12, widthDp, fontScale), fontScale, 112);
        float f = Math.max(0.85f, Math.min(2f, fontScale));
        int lineDp = Math.round(steppedSp(12, widthDp, fontScale)
                * f * 1.25f);
        return Math.max(CAPTION_DP, lines * lineDp);
    }

    /** Autosize floor for the hero question: nominal sp
     *  steps down as font scale rises so the effective
     *  floor stays near 20dp and a 72-char DE question
     *  hangs in four whole lines instead of clipping at
     *  a fixed 20sp floor (40dp effective at 2.0x). Pure. */
    static int questionFloorSp(float fontScale) {
        float f = Math.max(1f, Math.min(2f, fontScale));
        return Math.max(12, Math.round(20f / f));
    }

    /** Reserved question block for the actual longest
     *  question, four lines at most, never below the
     *  legacy reserve. Pure. */
    static int wholeQuestionBlockDp(int questionChars,
            int widthDp, float fontScale) {
        int lines = Math.min(4, wholeLines(questionChars,
                widthDp, questionFloorSp(fontScale),
                fontScale, 48));
        float f = Math.max(0.85f, Math.min(2f, fontScale));
        float lineDp = Math.min(
                questionSp(widthDp, fontScale) * f, 44f) * 1.05f;
        return Math.max(questionBlockDp(widthDp, fontScale),
                Math.round(lines * lineDp) + 26);
    }

    /** One answer plaque row holding its label whole:
     *  every line reserved, floor unchanged. Pure. */
    static int optionRowDp(int labelChars, int widthDp,
            float fontScale) {
        int sp = steppedSp(16, widthDp, fontScale);
        int lines = wholeLines(labelChars, widthDp, sp,
                fontScale, OPTION_INSET_DP);
        float f = Math.max(0.85f, Math.min(2f, fontScale));
        int whole = Math.round(lines * sp * f * WALL_LEADING)
                + 2 * ROW_AIR_DP;
        return Math.max(plaqueRowDp(fontScale), whole);
    }

    /** Reserved verdict holding why+cost whole, never
     *  below the legacy three-line reserve. Pure. */
    static int wholeFeedbackTextDp(int verdictChars,
            int widthDp, float fontScale) {
        int sp = steppedSp(14, widthDp, fontScale);
        int lines = wholeLines(verdictChars, widthDp, sp,
                fontScale, 48);
        float f = Math.max(0.85f, Math.min(2f, fontScale));
        int whole = Math.round(lines * sp * f
                * READING_LEADING) + 14;
        return Math.max(feedbackTextDp(fontScale), whole);
    }

    /** Everything except the framed work. Pure. */
    static int reserveDp(int widthDp, float fontScale) {
        return reserveDp(widthDp, fontScale, 0, 0,
                3 * plaqueRowDp(fontScale),
                feedbackTextDp(fontScale));
    }

    /** Whole-word reserve (coachk22): the frame is sized
     *  from the longest theme/question/answer/verdict the
     *  counter can show, so no swap or tap cuts a word or
     *  moves the room. Zero chars = legacy reserve. Pure. */
    static int reserveDp(int widthDp, float fontScale,
            int themeChars, int questionChars,
            int optionRowsDp, int verdictDp) {
        return HEAD_DP + captionDp(themeChars, widthDp, fontScale)
                + wholeQuestionBlockDp(questionChars, widthDp,
                        fontScale)
                + optionRowsDp + verdictDp
                + DEFEND_DP + ASK_DP;
    }

    /** Framed-work height from the room (viewport minus dock).
     *  411x823: 121dp work, ask whole above dock, and the
     *  verdict/defend block already inside the room so a tap
     *  moves nothing. 320x572:
     *  104dp floor, choices A-C whole, ask is scroll cue.
     *  320-XL: floor holds, caption one line, A whole. Pure. */
    static int frameHeightDp(int roomDp, int widthDp, float fontScale) {
        return frameHeightDp(roomDp, widthDp, fontScale, 0, 0,
                3 * plaqueRowDp(fontScale),
                feedbackTextDp(fontScale));
    }

    /** Whole-word frame (coachk22): copy whole first, the
     *  framed work takes what remains, floor unchanged. */
    static int frameHeightDp(int roomDp, int widthDp, float fontScale,
            int themeChars, int questionChars,
            int optionRowsDp, int verdictDp) {
        if (roomDp <= 0) return FRAME_MIN_DP;
        int raw = roomDp - reserveDp(widthDp, fontScale,
                themeChars, questionChars, optionRowsDp,
                verdictDp);
        if (raw < FRAME_MIN_DP) return FRAME_MIN_DP;
        return Math.min(FRAME_MAX_DP, raw);
    }

    /** Bottom of choice C in the room: must stay above the
     *  dock (room bottom) at 411 and 320, 1.0x. Pure. */
    static int choicesBottomDp(int roomDp, int widthDp, float fontScale) {
        return choicesBottomDp(roomDp, widthDp, fontScale, 0, 0,
                3 * plaqueRowDp(fontScale),
                feedbackTextDp(fontScale));
    }

    static int choicesBottomDp(int roomDp, int widthDp, float fontScale,
            int themeChars, int questionChars,
            int optionRowsDp, int verdictDp) {
        return HEAD_DP + frameHeightDp(roomDp, widthDp, fontScale,
                        themeChars, questionChars, optionRowsDp,
                        verdictDp)
                + captionDp(themeChars, widthDp, fontScale)
                + wholeQuestionBlockDp(questionChars, widthDp,
                        fontScale)
                + optionRowsDp;
    }

    /** Bottom of choice A: whole above the dock even at
     *  320-XL, where B/C are the scroll cue. Pure. */
    static int choiceABottomDp(int roomDp, int widthDp, float fontScale) {
        return choiceABottomDp(roomDp, widthDp, fontScale, 0, 0,
                3 * plaqueRowDp(fontScale),
                feedbackTextDp(fontScale), plaqueRowDp(fontScale));
    }

    /** Whole-word choice A: optionRowDp is the tallest
     *  single answer row, optionRowsDp the tallest
     *  three-row total the counter can show. Pure. */
    static int choiceABottomDp(int roomDp, int widthDp, float fontScale,
            int themeChars, int questionChars,
            int optionRowsDp, int verdictDp, int optionRowDp) {
        return HEAD_DP + frameHeightDp(roomDp, widthDp, fontScale,
                        themeChars, questionChars, optionRowsDp,
                        verdictDp)
                + captionDp(themeChars, widthDp, fontScale)
                + wholeQuestionBlockDp(questionChars, widthDp,
                        fontScale)
                + optionRowDp;
    }

    /** Bottom of the ask row: whole above the dock on a tall
     *  room. Pure. */
    static int askBottomDp(int roomDp, int widthDp, float fontScale) {
        return askBottomDp(roomDp, widthDp, fontScale, 0, 0,
                3 * plaqueRowDp(fontScale),
                feedbackTextDp(fontScale));
    }

    static int askBottomDp(int roomDp, int widthDp, float fontScale,
            int themeChars, int questionChars,
            int optionRowsDp, int verdictDp) {
        return choicesBottomDp(roomDp, widthDp, fontScale,
                        themeChars, questionChars, optionRowsDp,
                        verdictDp)
                + verdictDp + DEFEND_DP + ASK_DP;
    }
}
