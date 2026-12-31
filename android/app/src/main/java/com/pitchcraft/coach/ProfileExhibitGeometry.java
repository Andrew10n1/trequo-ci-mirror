package com.pitchcraft.coach;

/** Profile exhibit geometry (whole-family redesign 2026-12-30,
 *  profile2 portrait room; profile4 index-enters-
 *  the-room). Pure, no Android deps, so the targeted lane test
 *  runs standalone before enqueue.
 *
 *  Defect at 349eeb4e (Profile internal 9/20): the room was
 *  stretched to the full scroll viewport, but the artwork frame
 *  was still sized from the old 58% hero (heroDp - 268, capped
 *  200dp). Result on exact-head frames: a small landscape strip
 *  at the top of the room and a large empty void between the
 *  frame and the headline/plaque block at the room floor.
 *
 *  Composition now: the framed work is a portrait gallery piece
 *  sized from the ROOM itself. Frame top, floor/reflection gap
 *  and the plate/headline/plaque block are reserved first; the
 *  artwork takes everything else, capped by frame width so the
 *  crop stays a portrait work, never a strip and never a
 *  full-bleed poster. The void is the museum floor: bounded,
 *  intentional, and asserted in the render test. */
final class ProfileExhibitGeometry {
    private ProfileExhibitGeometry() {
    }

    /** Plaque next-step row height (>=48dp target). Pure. */
    static final int PLAQUE_ROW_DP = 64;

    /** Record-index plaque row height in the next room. Pure. */
    static final int INDEX_ROW_DP = 72;

    /** Artwork desaturation: duotone violet, so the photo's
     *  cyan/red ad board stops being the loudest element on the
     *  screen (genre audit 2026-12-30). Pure. */
    static final float ART_DESAT = 0.85f;

    /** Kicker + air above the frame. Pure. */
    static final int FRAME_TOP_DP = 64;

    /** Floor/reflection zone between frame bottom and plate:
     *  reflection (54dp) + horizon air. Profile4 compresses
     *  104 -> 72; the saved 32dp funds the index peek below
     *  instead of empty wall. Pure. */
    static final int FLOOR_GAP_DP = 72;

    /** Plate + headline + plaque block at 1.0x font scale:
     *  plate 20 + headline 62 + plaque margin 20 + plaque 64 +
     *  bottom pad 18. Pure. */
    static final int TITLE_BLOCK_DP = 184;

    /** Portrait cap: frame height / frame width. The landscape
     *  photo centre-crops to a portrait work (ad-board sides
     *  cropped out). Profile11: 1.18 capped tall rooms (915dp
     *  viewport, 823dp room) at a 428dp frame over a 147dp
     *  void -- the artwork-strip/large-void residual returning
     *  on tall phones. 1.42 lets the work take the room the
     *  reserves leave (503dp frame, 72dp floor) while 411/320
     *  rooms stay reserve-bound and unchanged. Pure. */
    static final float FRAME_MAX_ASPECT = 1.42f;

    /** Labelled index peek: first record row (72dp) + hairline
     *  + next-row air, whole above the dock band. Mirrors
     *  TrequoTokens.PEEK_DP; kept pure here for the lane test.
     *  Pure. */
    static final int INDEX_PEEK_DP = 92;

    /** Gold budget in the first room: the plaque arrow only.
     *  Below the room ProfileDeepExhibit pins zero. Pure. */
    static final int GOLD_IN_ROOM = 1;

    /** Peek actually funded by a viewport: tall rooms show the
     *  whole first index row, short rooms show its labelled
     *  title line, very short rooms keep the plaque whole and
     *  let the index start below the fold rather than squeezing
     *  the artwork back to a strip. Pure. */
    static int indexPeekDp(int viewportDp) {
        if (viewportDp >= 760) return INDEX_PEEK_DP;
        if (viewportDp >= 680) return INDEX_ROW_DP;
        if (viewportDp >= 600) return 48;
        return 0;
    }

    /** Room height: viewport minus the funded index peek, so
     *  the record index enters the first viewport composition
     *  and the plaque no longer sits on the dock band. Never
     *  shorter than the artwork band it contains. Pure. */
    static int roomHeightDp(int viewportDp, int heroDp) {
        int room = Math.max(0, viewportDp) - indexPeekDp(viewportDp);
        return Math.max(room,
                Math.min(heroDp, Math.max(0, viewportDp)));
    }

    /** Headline cap by room width: 60sp is the museum title at
     *  411dp; at 320dp the same cap autosizes down through the
     *  floor zone (DE headline wraps into the plaque), so
     *  narrow rooms cap at 48sp and stay one line. The
     *  ExhibitRoom autosize floor (24sp) is untouched. Pure. */
    static int headlineSp(int widthDp) {
        return headlineSp(widthDp, 1f);
    }

    /** Profile21: the cap steps down as font scale grows.
     *  The old width-only cap let XL multiply it (48sp at
     *  320dp x 1.3 = 62sp effective): "Deine Akte" wrapped
     *  to a second line the title-block reserve never
     *  funded, so the headline rose into the reflection.
     *  Cap / scale^0.75 keeps the effective size growing
     *  for the XL reader (48 -> 51dp at 320, 60 -> 64dp
     *  at 411) while the DE headline stays one whole
     *  line, never mid-word, inside its reserve. Pure. */
    static int headlineSp(int widthDp, float fontScale) {
        int base = widthDp > 0 && widthDp < 360 ? 48 : 60;
        return steppedCap(base, fontScale);
    }

    /** Shared cap step-down: divide by scale^0.75, scale
     *  clamped 1..1.3 so 2.0x cannot shrink type below
     *  the XL step. Pure. */
    static int steppedCap(int baseSp, float fontScale) {
        float scale = Math.max(1f, Math.min(fontScale, 1.3f));
        return Math.round(baseSp
                / (float) Math.pow(scale, 0.75));
    }

    /** Plaque label lines the room must reserve: long DE next
     *  steps wrap at 320dp/XL, and a revisit next step carries
     *  a whole track title (unbounded). Profile20: the reserve
     *  tells the truth -- up to 4 lines reserved, the artwork
     *  gives the height back. The old 2-line cap contradicted
     *  the unwrapped plaque (Profile19): a 3-line DE label
     *  grew past its reserve into the floor/dock. Pure. */
    static int plaqueLines(int labelChars, int widthDp,
            float fontScale) {
        if (labelChars <= 0 || widthDp <= 96) return 1;
        float scale = Math.max(1f, Math.min(fontScale, 1.3f));
        int charsPerLine = Math.max(8,
                Math.round((widthDp - 96) / (8f * scale)));
        int lines = (labelChars + charsPerLine - 1) / charsPerLine;
        return Math.max(1, Math.min(4, lines));
    }

    /** Plaque row height for the reserved lines: 64dp floor,
     *  second line adds its text height, never a sliced label
     *  and never growth into the floor zone. Pure. */
    static int plaqueRowDp(int labelChars, int widthDp,
            float fontScale) {
        float scale = Math.max(1f, Math.min(fontScale, 1.3f));
        int lines = plaqueLines(labelChars, widthDp, fontScale);
        return Math.max(PLAQUE_ROW_DP,
                Math.round(lines * 24f * scale) + 16);
    }

    /** Title block actually reserved for this room: base block
     *  plus plaque growth beyond its 64dp floor. Pure. */
    static int titleBlockDp(int labelChars, int widthDp,
            float fontScale) {
        return TITLE_BLOCK_DP
                + Math.max(0, plaqueRowDp(labelChars, widthDp,
                        fontScale) - PLAQUE_ROW_DP);
    }

    /** Index row floor grows with font scale (24sp title at XL
     *  no longer fits fixed 72dp + padding), capped so the
     *  peek stays a peek. Pure. */
    static int indexRowDp(float fontScale) {
        float scale = Math.max(1f, Math.min(fontScale, 1.3f));
        return Math.round(INDEX_ROW_DP * scale);
    }

    /** Extra title-block growth at XL font scales: headline
     *  wraps/grows and the plaque label wraps, so the artwork
     *  gives that height back instead of the rope/floor striking
     *  through the headline (re-judge 4df93328). Pure. */
    static int xlReserveDp(float fontScale) {
        return Math.round(88f
                * Math.max(0f, Math.min(1f, fontScale - 1f)));
    }

    /** Framed-work height from the room, not the old hero.
     *  411x823 viewport: 731dp room, 411dp portrait work;
     *  411x915: 823dp room, 503dp work, void still 72dp;
     *  320x640: 592dp room, 272dp work; XL and long DE plaque
     *  labels shrink the work, never below a legible framed
     *  piece on a realistic phone room. Pure. */
    static int frameHeightDp(int roomDp, int widthDp,
            float fontScale) {
        return frameHeightDp(roomDp, widthDp, fontScale, 0);
    }

    static int frameHeightDp(int roomDp, int widthDp,
            float fontScale, int plaqueLabelChars) {
        if (roomDp <= 0) return 0;
        int raw = roomDp - FRAME_TOP_DP - FLOOR_GAP_DP
                - titleBlockDp(plaqueLabelChars, widthDp, fontScale)
                - xlReserveDp(fontScale);
        int cap = 540;
        if (widthDp > 48) {
            cap = Math.min(cap, Math.round((widthDp - 48)
                    * FRAME_MAX_ASPECT));
        }
        return Math.max(144, Math.min(cap, raw));
    }

    /** Empty wall/floor between frame bottom and the plate.
     *  Bounded by construction: the floor zone plus at most the
     *  portrait-cap slack on very tall rooms. Pure. */
    static int voidGapDp(int roomDp, int widthDp, float fontScale) {
        if (roomDp <= 0) return 0;
        return roomDp - FRAME_TOP_DP
                - frameHeightDp(roomDp, widthDp, fontScale)
                - TITLE_BLOCK_DP - xlReserveDp(fontScale);
    }

    /** A bundled photograph is usable only when it decodes to
     *  a real plate: missing (0), undecodable and stub-asset
     *  bitmaps (mirror tier) must never hang as a framed void.
     *  Pure. */
    static boolean artworkUsable(int widthPx, int heightPx) {
        return widthPx >= 64 && heightPx >= 64;
    }

    /** Fallback painting horizon: quiet upper plate, pitch
     *  plane below. Pure. */
    static final float PAINTING_HORIZON = 0.38f;

    /** Fallback painting line-work: lavender, never gold --
     *  gold stays spent once, on the plaque arrow. Pure. */
    static final int PAINTING_LINE = 0xFFB896FF;

    /** Fallback painting ground: the room's deep violet. Pure. */
    static final int PAINTING_GROUND = 0xFF201438;

    /** Invitation headline cap by room width: 34sp at 411dp,
     *  30sp at 320dp so the DE invitation stays two whole
     *  lines, never a dock-sliced third. Pure. */
    static int invitationHeadlineSp(int widthDp) {
        return invitationHeadlineSp(widthDp, 1f);
    }

    /** Profile21: same XL step-down as the room headline,
     *  so the DE invitation stays two whole lines at
     *  320-DE-XL, never a dock-sliced third. Pure. */
    static int invitationHeadlineSp(int widthDp,
            float fontScale) {
        int base = widthDp > 0 && widthDp < 360 ? 30 : 34;
        return steppedCap(base, fontScale);
    }

    /** Fold-door settle: the opened room rises into place
     *  (movement, not alpha alone -- the old 180ms fade
     *  read as a blink, no spatial cue which room opened).
     *  16dp rise, 260ms, ease-out cubic, end state exact
     *  (offset 0, alpha 1) so judged stills are unmoved.
     *  Pure. */
    static final int DRAWER_RISE_DP = 16;
    static final int DRAWER_SETTLE_MS = 260;

    /** Remaining rise at a settle fraction 0..1. Pure. */
    static float drawerOffsetDp(float fraction) {
        float f = Math.max(0f, Math.min(1f, fraction));
        float rest = 1f - f;
        return DRAWER_RISE_DP * rest * rest * rest;
    }

    /** Above-fold word budget for the first room: kicker
     *  (1) + plate (2) + headline (2) + plaque next step
     *  + funded index peek. Pure guard, tested worst-case
     *  DE revisit; the room reads in one glance. */
    static final int ABOVE_FOLD_WORD_BUDGET = 25;

    static int wordsAboveFold(String plaque, String peekTitle,
            String peekValue) {
        return 5 + wordCount(plaque) + wordCount(peekTitle)
                + wordCount(peekValue);
    }

    private static int wordCount(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        return s.trim().split("\\s+").length;
    }

    /** Artwork share of the room height. Pure. */
    static float frameShare(int roomDp, int widthDp, float fontScale) {
        if (roomDp <= 0) return 0f;
        return frameHeightDp(roomDp, widthDp, fontScale)
                / (float) roomDp;
    }
}
