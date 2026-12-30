package com.pitchcraft.coach;

/**
 * Single source of truth for Trequo's design tokens (UI/UX transformation, Lane F, 3 Dec 2026).
 *
 * <p>Identity — EDITORIAL, IMMERSIVE, IMAGE-FIRST, and now a MAGAZINE (owner direction, 3 Dec
 * 2026, corrected; creative freedom exercised: the magazine concept is BUILD, because the
 * references ARE magazines and Heute should "feel like an issue prepared specifically for
 * today's learner"). The app is a daily football magazine you train from: full-bleed real
 * photography carries each screen, big serif display type sets the headline, each screen
 * gets its own layout rhythm — no single repeated card template — and quiet navigation chrome
 * lets the content dominate. The issue's cover story is always the next learning step, and
 * the reader's progress is an editorial record ("Your file"). Masthead, issue furniture
 * (date line, section labels, kickers, cover lines, standfirsts, bylines), and four
 * templates — feature vs story vs column vs verdict page — are encoded below as tokens.
 *
 * <p>CORRECTION RECORD (3 Dec 2026). Two earlier directions in this lane are superseded and
 * must not be revived: (1) the generic dark-editorial cream/gold theme — replaced by this
 * image-first editorial system; (2) the "board-everywhere" hard rule (chalkboard as the
 * whole app's skin, board surfaces, chalk dust, smudge, board-everywhere self-check) — UNDONE.
 * The chalkboard survives only as a small, separate INSTRUMENT token set below: pitch
 * diagrams, chalk arrows, magnets and chalk handwriting, for use inside the lesson player,
 * decision moments and study overlay only. Instrument tokens must never become the app skin.
 * Gold is likewise corrected: it is no longer "the one decision" rationed across a board —
 * it returns to its original role as the restrained editorial accent (as on Home today):
 * section markers, evidence markers, kickers, used sparingly.
 *
 * <p>ROYAL PURPLE (4 Dec 2026, owner direction) was superseded on 15 Dec 2026 by COACH'S
 * NOTEBOOK (owner direction): the magazine doctrine stays, the page it prints on is now light.
 * The palette is re-tokened: page ink is deep violet {@code #201438}, display text is ink
 * {@code #F3EDF8}, muted text is muted lavender {@code #9C8BB5}, and gold is burnt violet
 * {@code #B896FF} (still named GOLD for its call sites). Gold remains the primary-action accent:
 * the primary action is the icon arrow, a violet circle with an arrow (the fill change itself lives
 * in HomeHub / SmartCoachBand — see RECORD.md in the T1 staging dir — this file only re-tokens the
 * doctrine). The pitch stays green and tactical colours are unchanged: the pitch is the one dark
 * surface on a paper app, like a photograph printed in a notebook. Scrims and the chalk
 * instrument stay dark over photographs and on the pitch, with light type via
 * {@code PITCH_TEXT}/{@code PITCH_MARK}; nothing else in this file moves.
 *
 * <p>REAL PHOTOS ONLY — HARD RULE (owner, 3 Dec 2026, no exceptions). No AI-generated photos
 * anywhere in the transformation. Every photograph must be a real photo, traceable to one of
 * two sources: (a) the app's own real photos already in the APK (see docs/design/tokens.md
 * for the approved inventory — photo_track_t6.webp does NOT exist and must never be
 * referenced); (b) real photography found via the image-search skill, with its source
 * recorded. Diagrams, pitch drawings, chalk work and UI are design and may be drawn — but
 * every photograph must be a real photo. If a screen needs a photo that cannot be sourced as
 * a real photo, FLAG it — never fill it with an AI-generated image, never invent a photo.
 * Every photo must also REPRESENT its menu (same hard rule): Learn looks like learning,
 * Study like studying a match, Decide like a decision moment, Feedback like review/debrief,
 * Coach K like a coach talking, Heute uses hero_heute.webp on that screen only. A photo that
 * does not say its menu at a glance is the wrong photo even if it is real, and must be
 * replaced or flagged — never kept as decoration. The mapping table lives in
 * docs/design/tokens.md and must be followed by every lane.
 *
 * <p>Before this file the tokens lived in two places that disagreed in shape: {@link TrequoTheme}
 * (dark surfaces, text, semantic and tactical colours, type roles, spacing/radius scales, motion)
 * and {@link EditorialUi} (INK / CREAM / GOLD / GLASS, its own SPACE1-8, RADIUS_CARD/SOFT and
 * TYPE_* aliases). This class is the one name every lane builds on. It holds the editorial
 * palette and imagery roles directly and aliases everything else to {@link TrequoTheme}, so no
 * value is defined twice.
 *
 * <p>Rules, in one place so no lane re-decides them:
 * <ul>
 *   <li>Image first. A screen opens on its photograph, full-bleed, with a cinematic crop
 *       ({@link #HERO_MIN_DP}, {@link #HERO_TALL_DP}) and a scrim that keeps light type
 *       readable ({@link #HERO_SCRIM_STRONG}, {@link #HERO_SCRIM_SOFT}). No screen opens on a
 *       card grid or a stats block. Dashboard-of-stats blocks and identical-card catalogues
 *       are removed, not restyled.
 *   <li>Per-screen composition. Each screen gets its own layout rhythm — hero height, rail
 *       peek ({@link #RAIL_PEEK_DP}), feature treatment — chosen for that screen's story.
 *       No single repeated card template: a repeated template is a catalogue, and a catalogue
 *       is the opposite of editorial.
 *   <li>Quiet chrome. The sticky header and the five-tab bar frame the content and recede;
 *       section titles are a short violet rule above a serif title; overlines are 10sp
 *       letterspaced capitals in muted lavender. Chrome never competes with the photograph.
 *   <li>Gold (violet, {@code #B896FF}) is the restrained editorial accent: section rules,
 *       evidence markers, kickers — and, since Royal Purple (4 Dec 2026), the primary-action
 *       accent (the violet icon arrow).
 *       It is used sparingly and never as a fill for a whole surface, never as decoration.
 *   <li>The user-selectable accent ({@link TrequoTheme#accent()}) drives interactive chrome only:
 *       active tab, links, selected segments, focus. It never recolours semantic
 *       (success / warning / error / info) or tactical (team, ball, arrows, zones) colours,
 *       and it never stands in for gold.
 *   <li>Primary action everywhere is the icon arrow: a gold circle with an arrow, 52dp
 *       minimum height (see Lane A HomeHub / SmartCoachBand). One primary treatment app-wide;
 *       the words live in the content description, never on the button. (Assembly correction,
 *       3 Dec 2026: the earlier "cream pill with ink label" doctrine is superseded by the
 *       owner's icon-first direction. Royal Purple, 4 Dec 2026: the circle is gold, not
 *       cream — dark violet, 15 Dec 2026: the circle is violet on paper.)
 *   <li>Touch floor is 48dp ({@link #TOUCH_MIN_DP}) for every tappable view. No label is ever set
 *       below {@link #STEP_LABEL_SP} (9sp): that is the floor for step labels and the smallest
 *       text in the app. Overlines sit at {@link #OVERLINE_SP} (10sp).
 *   <li>One job per screen; Home is the reference standard. Show, don't tell: counts and stored
 *       records first, explanatory paragraphs last and collapsed where possible. Real content
 *       everywhere, never placeholder.
 * </ul>
 *
 * <p>Migration: new and touched code reads tokens from here. {@code TrequoTheme} and
 * {@code EditorialUi} keep their existing constants for now so untouched lanes keep compiling;
 * the coordinator aliases them to these fields (see CONTRACT.md) and deletes the duplicates in
 * a later pass. Imagery-role values below are the values the app already used on main at
 * e6a9a5b38 (hero heights, rail peek, scrim stops); the instrument greens are the only values
 * carried over from the superseded chalkboard direction, kept for the instrument only.
 *
 * <p>Not compiled, run or seen on a device in this lane (no toolchain here).
 */
final class TrequoTokens {

    private TrequoTokens() {
    }

    // ---- Editorial palette (Coach's Notebook paper, 15 Dec 2026; was Royal Purple) ----
    /** Page ink: app background, header and navigation bar. Warm deep-violet ground. */
    static final int INK = PremiumUi.GROUND;
    /** Primary text: display text, active nav label, hero kickers. Ink. */
    static final int CREAM = PremiumUi.CREAM;
    /** Muted text: secondary text on ink, kickers at reduced emphasis. Muted ink. */
    static final int CREAM_MUTED = PremiumUi.MUTED;
    /**
     * Gold (burnt violet, {@code #B896FF}): the restrained editorial accent — section rules,
     * evidence markers, kickers — and, since Royal Purple (4 Dec 2026), the primary-action accent
     * (the violet icon arrow).
     * Used sparingly; never a fill for a whole surface, never decoration. (Corrected 3 Dec 2026:
     * no longer the rationed "one decision" of the superseded board direction.)
     */
    static final int GOLD = PremiumUi.GOLD;
    /** Translucent ink fill for glass cards over photography. */
    static final int GLASS = PremiumUi.GLASS;
    /** Hairline text-colour border for glass cards. */
    static final int GLASS_BORDER = PremiumUi.GLASS_BORDER;

    // ---- Imagery roles: full-bleed photography carries the screen ----
    /** Minimum hero height in dp (Profile hero). */
    static final int HERO_MIN_DP = PremiumUi.HERO_MIN_DP;
    /** Tall hero height in dp (Coach hero). */
    static final int HERO_TALL_DP = PremiumUi.HERO_TALL_DP;
    /** Rail peek in dp: the horizontal rail shows 20dp of the next card, inviting the swipe. */
    static final int RAIL_PEEK_DP = PremiumUi.RAIL_PEEK_DP;
    /** Strong hero scrim (top and bottom of the gradient): light type over the photograph must stay readable. */
    static final int HERO_SCRIM_STRONG = PremiumUi.HERO_SCRIM_STRONG;
    /** Soft hero scrim (middle of the gradient). */
    static final int HERO_SCRIM_SOFT = PremiumUi.HERO_SCRIM_SOFT;
    /** Photo thumbnail corner radius in dp. */
    static final int THUMB_RADIUS_DP = PremiumUi.RADIUS_SMALL_DP;

    // ---- Surfaces, text and semantic colours (aliased: TrequoTheme owns the values) ----
    static final int BG = PremiumUi.GROUND;
    static final int SURFACE = PremiumUi.SURFACE;
    static final int SURFACE_RAISED = PremiumUi.RAISED;
    static final int SURFACE_DEEP = PremiumUi.DEEP;
    static final int BORDER = PremiumUi.HAIRLINE;
    static final int FIELD_FILL = PremiumUi.FIELD_FILL;
    static final int FIELD_BORDER = PremiumUi.FIELD_BORDER;
    static final int TEXT = PremiumUi.TEXT;
    static final int TEXT_SECONDARY = PremiumUi.TEXT_SECONDARY;
    static final int TEXT_MUTED = PremiumUi.TEXT_MUTED;
    static final int SUCCESS = PremiumUi.SUCCESS;
    static final int WARNING = PremiumUi.WARNING;
    static final int ERROR = PremiumUi.ERROR;
    static final int INFO = PremiumUi.INFO;
    static final int SUCCESS_TINT = PremiumUi.SUCCESS_TINT;
    static final int ERROR_TINT = PremiumUi.ERROR_TINT;
    static final int ERROR_TEXT = PremiumUi.ERROR_TEXT;

    /** The user-selected accent. Interactive chrome only; see the class doc. */
    static int accent() {
        return TrequoTheme.accent();
    }

    /** Text/icon colour on top of a filled accent surface. */
    static int onAccent() {
        return TrequoTheme.onAccent();
    }

    // ---- Type scale in sp (roles, never per-screen sizes) ----
    static final float TEXT_DISPLAY = 26f /* audit C-14 authority */; // 26
    static final float TEXT_TITLE = 22f /* audit C-14 authority */;     // 22
    static final float TEXT_HEADING = 16f /* audit C-14 authority */; // 16
    static final float TEXT_BODY = 14f /* audit C-14 authority */;       // 14
    static final float TEXT_CONTROL = 16f /* audit C-14 authority */; // 16, buttons / pills / tabs
    static final float TEXT_CAPTION = 12f /* audit C-14 authority */; // 12
    static final float TEXT_LABEL = 12f /* audit C-14 authority */;     // 12, small uppercase section labels
    /** Overline / kicker size (EditorialUi TYPE_OVERLINE). */
    static final float OVERLINE_SP = 12f /* audit C-14 authority */; // premium label size
    /**
     * Floor for the smallest text in the app: lesson step labels sit at 9sp (the size LearnHub
     * moved to for WCAG AA). Nothing is ever set below this.
     */
    static final float STEP_LABEL_SP = 11f /* audit C-14 authority */;
    /** Quiet navigation label size in sp. */
    static final float NAV_LABEL_SP = 11f /* audit C-14 authority */;

    // ---- Magazine: masthead and issue furniture ----
    /** TREQUO wordmark size in sp (letterspaced 0.30). */
    static final float MASTHEAD_SP = 17f /* audit C-14 authority */;
    /** Masthead letterspacing. */
    static final float MASTHEAD_LETTER_SPACING = 0.30f /* audit C-14 authority */;
    /** Issue date line size in sp, e.g. FREITAG · 3. DEZEMBER 2026. */
    static final float DATE_LINE_SP = 11f /* audit C-14 authority */;
    /** Section kicker size in sp, letterspaced capitals. */
    static final float KICKER_SP = 12f /* audit C-14 authority */; // tracked 0.18, gold
    /** Cover-line size in sp: the next step, in control type. */
    static final float COVER_LINE_SP = 15f /* audit C-14 authority */;
    /** Standfirst size in sp: the serif-italic line under a headline. */
    static final float STAND_FIRST_SP = 17f /* audit C-14 authority */;
    /** Byline / caption size in sp. */
    static final float BYLINE_SP = 12f /* audit C-14 authority */;

    // ---- Magazine: page templates (composition, not a repeated card) ----
    /** Feature: tall hero, full-bleed photo, big serif display headline, standfirst. */
    static final int TEMPLATE_FEATURE = 0;
    /** Story: hero, serif title, ruled body. */
    static final int TEMPLATE_STORY = 1;
    /** Column: no hero — text-led, gold rule, serif heading, ruled rows. */
    static final int TEMPLATE_COLUMN = 2;
    /** Verdict: hero, verdict line, evidence rows (feedback / debrief). */
    static final int TEMPLATE_VERDICT = 3;
    /** Feature hero height in dp (cover story). */
    static final int FEATURE_HERO_DP = PremiumUi.HERO_TALL_DP;
    /** Story hero height in dp. */
    static final int STORY_HERO_DP = PremiumUi.HERO_MIN_DP;
    /** Verdict hero height in dp. */
    static final int VERDICT_HERO_DP = PremiumUi.HERO_MIN_DP;

    // ---- Chalkboard as INSTRUMENT ONLY (not the app skin) ----
    // These tokens live inside the lesson player, decision moments and study overlay only:
    // pitch diagrams, chalk arrows, magnets, chalk handwriting where coaching actually happens.
    // They must NEVER become the app skin: no board surfaces, no board cards, no board-everywhere.
    // (The board-everywhere direction of 3 Dec 2026 is superseded; do not revive it.)
    /** Instrument board green: pitch-diagram surface inside the instrument only. */
    static final int INSTRUMENT_BOARD = PremiumUi.INSTRUMENT_BOARD;
    /** Instrument chalk white: pitch lines, arrows and type inside the instrument only. */
    static final int INSTRUMENT_CHALK = PremiumUi.INSTRUMENT_CHALK;
    /** Instrument muted chalk: secondary lines inside the instrument only. */
    static final int INSTRUMENT_CHALK_MUTED = PremiumUi.INSTRUMENT_CHALK_MUTED;
    /** Instrument chalk hairline: pitch lines and disc rings inside the instrument only. */
    static final int INSTRUMENT_LINE = PremiumUi.INSTRUMENT_LINE;
    /** Magnetic disc diameter in dp (instrument only: players, stops, decision points). */
    static final int DISC_DP = 34;
    /** Disc ring stroke width in dp. */
    static final int DISC_STROKE_DP = 2;
    /** Disc drop shadow in dp: the disc sits ON the board inside the instrument. */
    static final int DISC_SHADOW_DP = 3;
    /** Disc shadow colour: black at low alpha, drawn offset below the disc. */
    static final int DISC_SHADOW = PremiumUi.SHADOW_40;

    /**
     * Chalk handwriting face for annotations INSIDE THE INSTRUMENT ONLY (a decision note on a
     * pitch diagram, a margin note in the study overlay). Never app skin, never body text,
     * labels or buttons outside the instrument. Maps to the Source Serif italic already in the
     * app until a licensed handwriting font is added; the role is the contract, not the face.
     */
    static android.graphics.Typeface chalkHand(android.content.Context context) {
        return EditorialUi.italic(context);
    }

    // ---- Spacing (dp steps 1..8) and radii (dp) ----
    /** Spacing step in dp, same 4/8/12/16/24/32/40/48 scale as TrequoTheme.space(). */
    static int space(android.content.Context context, int step) {
        return TrequoTheme.space(context, step);
    }

    /** Glass card corner radius. */
    static final int CORNER_CARD_DP = PremiumUi.RADIUS_DP;
    /** Compact control corner radius. */
    static final int CORNER_SOFT_DP = PremiumUi.RADIUS_SMALL_DP;
    /** Fully-rounded pill radius (pass-through value, never snapped). */
    static final int CORNER_PILL_DP = PremiumUi.RADIUS_PILL_DP;
    /** Section-rule width in dp (the short gold rule above a serif section title). */
    static final int SECTION_RULE_DP = PremiumUi.SPACE_24_DP;

    /** Nearest radius on the scale (8, 12, 16, 20, 28dp); pills and values under 5 pass through. */
    static int snapRadiusDp(int dp) {
        return TrequoTheme.snapRadiusDp(dp);
    }

    // ---- Touch, elevation, motion ----
    /** Minimum touch target for every tappable view, in dp. */
    static final int TOUCH_MIN_DP = PremiumUi.TOUCH_DP;
    /** Minimum height of the primary action (icon arrow / legacy pill), in dp. */
    static final int PRIMARY_MIN_HEIGHT_DP = PremiumUi.TOUCH_DP;
    /** Flat glass card elevation. */
    static final float ELEVATION_FLAT = PremiumUi.ELEVATION_FLAT;
    /** Restrained raised-card elevation. */
    static final float ELEVATION_RAISED = PremiumUi.ELEVATION_RAISED;
    /** Quiet navigation glyph size in dp. */
    /** Nav glyph size — 24dp, matching Lane A's navigation glyphs (assembly, 3 Dec 2026). */
    static final int NAV_GLYPH_DP = PremiumUi.NAV_GLYPH_DP;

    static final long MOTION_PAGE_MS = TrequoTheme.MOTION_PAGE_MS;         // 250 = "Turn the page" move (re-tokened 12 Dec 2026, was 280)
    static final long MOTION_SMALL_MS = TrequoTheme.MOTION_SMALL_MS;       // 150
    static final long MOTION_NAV_MS = TrequoTheme.MOTION_NAV_MS;           // 180
    static final long MOTION_TACTICAL_MS = TrequoTheme.MOTION_TACTICAL_MS; // 875
    static final long MOTION_CARD_MS = TrequoTheme.MOTION_CARD_MS;         // 200 = "Enter" move (re-tokened 12 Dec 2026, was 280)
    static final long MOTION_STAGGER_MS = TrequoTheme.MOTION_STAGGER_MS;   // 45 start delay between Enter moves, not a duration

    // ---- Premium scale (R9 closure E; mirrors PremiumUi, see TrequoTheme) ----
    static final float DISPLAY_SP = PremiumUi.DISPLAY_SP;
    static final float HEADLINE_SP = PremiumUi.HEADLINE_SP;
    static final float NUMERAL_SP = PremiumUi.NUMERAL_SP;
    static final int PAGE_PAD_DP = PremiumUi.PAGE_PAD_DP;
    static final int SECTION_GAP_DP = PremiumUi.SECTION_GAP_DP;
    static final int BLOCK_GAP_DP = PremiumUi.BLOCK_GAP_DP;
    static final int MOUNT_PAD_DP = PremiumUi.MOUNT_PAD_DP;

    // ---- Round-5 design system (16 Dec 2026, owner decisions) ----
    // Gradients and glows are allowed; reduced-motion is ignored by owner decision. Colour comes from
    // the page's TrequoWorld, type from TrequoType (Bodoni Moda / Hanken Grotesk / IBM Plex Mono).

    /** Radii in dp, from the mockups: pill, hero poster, glass card, tile, control. */
    static final int R_PILL_DP = 99;
    static final int R_TILE_DP = 26;
    static final int R_GLASS_DP = 22;
    static final int R_POSTER_DP = 20;
    static final int R_CONTROL_DP = 16;
    static final int R_CHIP_DP = 12;

    /** Spacing in dp: page gutter, rail gap, card gap. */
    static final int GUTTER_DP = 22;
    static final int RAIL_GAP_DP = 12;
    static final int TILE_GAP_DP = 10;

    /** Floating navigation pill: height, bottom inset (before system
     *  insets), K orb size and lift. Side inset is 7% of screen width
     *  each side, capping the pill at 86%W centred (Qatar measured
     *  79%W pixel-fixed; 94%W at the old 12dp margins read as a bar,
     *  not a pill). Five cells stay >=48dp down to 320dp: the
     *  fraction inset yields to that floor. */
    static final int NAV_PILL_DP = 68;
    static final int NAV_INSET_DP = 12;
    static final float NAV_SIDE_INSET_FRACTION = 0.105f;

    /** Pill side inset in dp for a screen width in dp. Pure. */
    static int navSideInsetDp(int widthDp) {
        int fraction = Math.max(NAV_INSET_DP,
                Math.round(widthDp * NAV_SIDE_INSET_FRACTION));
        // Cap retained from the six-cell dock on purpose: at 320dp
        // the pill stays wide (12dp inset) so the five cells widen
        // to ~57dp and DE labels leave the shrink floor, instead of
        // the pill narrowing and eating the freed cell.
        int cellFloorCap = Math.max(NAV_INSET_DP, (widthDp - 6 * 48 - 8) / 2);
        return Math.min(fraction, cellFloorCap);
    }
    static final int K_ORB_DP = 54;
    static final int K_ORB_LIFT_DP = 26;

    /** Display type in sp for the round-5 scale: cover headline, screen title, numeral, tile title. */
    static final float COVER_SP = 56f;
    static final float SCREEN_TITLE_SP = 46f;
    static final float BIG_NUMERAL_SP = 92f;
    static final float TILE_TITLE_SP = 21f;
    /** Mono kicker: 11sp, tracking 0.18em. */
    static final float MONO_KICKER_SP = 11f;
    static final float MONO_KICKER_TRACKING = 0f; // 20/20 untracked

    /** Motion (ms): press, enter, exit, sheet, stagger. Press scale 0.97, enter-from scale 0.95. */
    static final long PRESS_MS = 140;
    static final long ENTER_MS = 220;
    static final long EXIT_MS = 180;
    static final long SHEET_MS = 380;
    static final long STAGGER_MS = 40;
    static final float PRESS_SCALE = 0.97f;
    static final float ENTER_FROM_SCALE = 0.95f;

    /** Guaranteed scrim gradient for the photo hero (HeroState owns the stops):
     *  alpha floor 0.72, top type zone 0.84, bottom type zone 0.92+. */
    static final float[] HERO_GRADE_ALPHA = HeroState.SCRIM_ALPHA;
    static final float[] HERO_GRADE_STOPS = HeroState.SCRIM_POS;
    /** Full-bleed hero-state height fraction of the viewport (HeroState). */
    static final float HERO_FULL_BLEED_FRACTION = HeroState.FULL_BLEED_FRACTION;
    /** Display type on the hero state only; DISPLAY_SP stays 44 elsewhere. */
    static final float HERO_DISPLAY_SP = HeroState.DISPLAY_SP;

    // ---- Layout elevation (25 Dec 2026, Pinterest/video bar) ----
    // One rhythm for Analyse/Create/MatchLab/D-Jugend/lesson kits:
    // 8/16/24/40 spacing, 24dp cards / 28dp heroes / pill controls,
    // three reading sizes above the fold (display, 16 body, 12 micro).
    // Values are pins, not suggestions: LayoutElevationTest holds them.
    static final int SPACE_TIGHT_DP = 8;
    static final int SPACE_ROW_DP = 16;
    static final int SPACE_BLOCK_DP = 24;
    static final int SPACE_SECTION_DP = 40;
    static final int CARD_PAD_DP = 24;
    static final int R_CARD_DP = 24;
    static final int R_HERO_DP = 28;
    static final float EDITORIAL_TITLE_SP = 40f;
    static final float EDITORIAL_HEADING_SP = 24f;
    static final float BODY_LEADING = 1.32f;
    /** Dock reserve: pill 68 + inset 12 + 16 air = 96. Content ends here. */
    static final int DOCK_RESERVE_DP = NAV_PILL_DP + NAV_INSET_DP + 16;
    /** Labelled peek height: whole above the dock, never sliced by it. */
    static final int PEEK_DP = 92;
    /** First-viewport word budgets (must-read / total visible). */
    static final int WORD_BUDGET_MUST_READ = 12;
    static final int WORD_BUDGET_VISIBLE = 45;

    /** Words in a visible string; blank/null is zero. Pure. */
    static int wordCount(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        return s.trim().split("\\s+").length;
    }

    /** dp scaled up with the user's font scale (never down), for tiles and bars whose height holds text. */
    static int scaledPx(android.content.Context c, float dp) {
        float fs = Math.max(1f, c.getResources().getConfiguration().fontScale);
        return Math.round(dp * fs * c.getResources().getDisplayMetrics().density);
    }

    /** The world for a page key. */
    static TrequoWorld world(String page) {
        return TrequoWorld.forPage(page);
    }

    static boolean reduceMotion(android.content.Context context) {
        return TrequoTheme.reduceMotion(context);
    }

    // Exhibit room palette (owner reference 2026-12-29): deep-violet
    // gallery ground, gold hairline once, lavender light.
    static final int EXHIBIT_GROUND = 0xFF201438;
    static final int EXHIBIT_WALL = 0xFF261845;
    static final int EXHIBIT_FLOOR = 0xFF180D2C;
    static final int EXHIBIT_MAT = 0xFF120A24;
    static final int EXHIBIT_GOLD = 0xFFE3C078;
    // SVG/export spelling of the same gold token (gold-once: raw
    // gold hex literals live only in token files).
    static final String GOLD_HEX = "#E3C078";
    static final int EXHIBIT_LAVENDER = 0xFFF3EDF8;
    static final int EXHIBIT_MUTED = 0xFF9C8BB5;
}
