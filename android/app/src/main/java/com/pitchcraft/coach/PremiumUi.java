package com.pitchcraft.coach;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Layout;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;
import java.util.Locale;
/**
 * Premium rework foundation (R4, 12 Dec 2026) — owner verdict from renders:
 * "major ui and ux rework… text heavy… basic ui", amplified to a full
 * transformation: Football Manager depth x editorial magazine x broadcast
 * graphics. This class is the shared component/token layer for rework lanes
 * R1–R4. It changes presentation only: no logic, no data, no honesty label
 * is removed — labels get shorter and sit beside the graphic they qualify.
 *
 * <p>Design law encoded here:
 * <ul>
 *   <li>Dark-violet ground {@code #201438}, violet accent {@code #B896FF}, pitch stays green.</li>
 *   <li>Typography is a design element: 44sp display headlines, tracked
 *       11sp kickers, giant numerals. Body text is rationed.</li>
 *   <li>TEXT BUDGET: a surface leads with headline + labels + numbers.
 *       Explanation lives behind a tap or in one caption line, never a
 *       paragraph wall. {@link #withinTextBudget(String, int)} is the check
 *       lanes apply to any copy that stays above the fold.</li>
 *   <li>Data is a graphic first: score bug, momentum bar, stat numerals,
 *       evidence dots, pitch mount. Tables/text sit behind the graphic.</li>
 *   <li>Depth: layered violet surfaces, quiet hairlines, generous negative
 *       space (24dp section rhythm). Zero generic cards-and-text.</li>
 *   <li>Real photography only (existing drawable pipeline); no AI photos.</li>
 * </ul>
 *
 * <p>Token spec for sibling lanes (R1–R3) is published in the lane RECORD.md
 * and mirrored by the constants below — one source, no per-screen literals.
 */
final class PremiumUi {
    /** Mockup primary pill: warm gold fill and the deep violet ink used on it (same values as the lessons Tifo skin). */
    static final int TIFO_GOLD = 0xFFF0C56A;
    static final int GOLD_PALE = 0xFFF6D488; // gold CTA gradient top
    static final int TIFO_INK = 0xFF1B0F47;
    private PremiumUi() {
    }
    // ---- Type scale (sp) — display type is the design element ----
    static final float DISPLAY_SP = 44f;   // masthead headline, one per screen
    static final float HEADLINE_SP = 32f;  // story headline
    static final float NUMERAL_SP = 34f;   // giant stat / score numerals
    static final float TITLE_SP = 22f;
    static final float BODY_SP = 16f;      // rationed: captions, one-liners
    static final float CAPTION_SP = 13f;   // quiet caption under body
    static final float SUBTITLE_SP = 18f;  // card subtitle between title and body
    static final float LABEL_SP = 12f;     // tracked uppercase kicker/label
    static final float LABEL_TRACKING = 0f; // 20/20: mono sentence-case, untracked (was 0.14 tracked caps)
    /** From this font scale up, a third of a phone is too narrow for a tracked label. */
    static final float LARGE_TEXT_SCALE = 1.5f;
    // ---- Type roles (slice 2): the one scale, owned by CraftGate ----
    static final float TYPE_DISPLAY_SP = CraftGate.TYPE_DISPLAY_SP;   // 40, cover only
    static final float TYPE_HEADLINE_SP = CraftGate.TYPE_HEADLINE_SP; // 28
    static final float TYPE_TITLE_SP = CraftGate.TYPE_TITLE_SP;       // 20
    static final float TYPE_BODY_SP = CraftGate.TYPE_BODY_SP;         // 16
    static final float TYPE_CAPTION_SP = CraftGate.TYPE_CAPTION_SP;   // 13
    static final float TYPE_LABEL_SP = CraftGate.TYPE_LABEL_SP;       // 12, tracked
    static final float TYPE_LABEL_TRACKING = CraftGate.TYPE_LABEL_TRACKING;
    // Legacy type declarations, moved here in slice-2 wave 1 so TrequoTheme /
    // EditorialUi / TrequoTokens alias instead of re-declaring. Control and
    // label floors were raised (15->16sp, 11->12sp) in the UI/UX pass; wave 2
    // migrates callers to TYPE_* above and deletes these
    // (and the 8/9/10sp sizes) — see RECORD wave plan.

    // ---- Space / shape (dp) — generous negative space, broadcast radii ----
    // Page pad and radii alias CraftGate (finish-rule authority); the rest are
    // component geometry declared here once.
    static final int PAGE_PAD_DP = CraftGate.PAGE_PAD_DP;
    static final int SECTION_GAP_DP = 32;
    static final int BLOCK_GAP_DP = 16;
    static final int MOUNT_PAD_DP = 12;    // purple frame around pitch/radar
    static final int RADIUS_DP = CraftGate.RADIUS_DP;
    static final int RADIUS_SMALL_DP = CraftGate.RADIUS_SMALL_DP;
    static final int RADIUS_PILL_DP = CraftGate.RADIUS_PILL_DP;
    static final int TOUCH_DP = 56;        // icon-first targets
    static final int NAV_HEIGHT_DP = 68;
    static final int NAV_GLYPH_DP = 24;
    static final int NAV_ACCENT_W_DP = 20;
    static final int NAV_ACCENT_H_DP = 2;
    static final int CHROME_PAIR_CLEAR_DP = 116; // search+profile disc pair end clearance
    static final int SPACE_4_DP = 4;
    static final int SPACE_8_DP = 8;
    static final int SPACE_12_DP = 12;
    static final int SPACE_16_DP = 16;
    static final int SPACE_24_DP = 24;
    static final int SPACE_32_DP = 32;
    static final int SPACE_40_DP = 40;
    static final int SPACE_48_DP = 48;
    static final float ELEVATION_FLAT = 0f;
    static final float ELEVATION_RAISED = 2f;
    // Imagery geometry (was TrequoTokens): hero heights + rail peek.
    static final int HERO_MIN_DP = 230;
    static final int HERO_TALL_DP = 380;
    static final int RAIL_PEEK_DP = 20;

    // ---- Palette: the single declaration site (slice-2 wave 1, 13 Dec 2026).
    // Finish-rule colours alias CraftGate; every other semantic/component/
    // diagram colour is declared here exactly once, at its pre-refactor value.
    // TrequoTheme, EditorialUi and TrequoTokens alias these names and declare
    // no colour of their own. Zero value changes in wave 1: near-duplicate
    // collapses are listed in the slice RECORD, not silently applied.
    static final int GOLD = CraftGate.GOLD;
    static final int GROUND = CraftGate.GROUND;
    static final int CREAM = CraftGate.CREAM;
    static final int MUTED = CraftGate.MUTED;
    static final int INK_ON_GOLD = CraftGate.INK_ON_GOLD;
    // Dark-violet re-token (15 Dec 2026, owner direction, supersedes the same-day paper direction):
    // deep-violet page, lavender-white text, violet accent. RAISED/DEEP are lighter/deeper violet
    // surfaces; photo scrims (FEATURED_*) stay dark. The pitch, chalk instrument and semantic base
    // colours keep their dark-surface values; light text on them goes through PITCH_TEXT/PITCH_MARK.
    static final int RAISED = 0xFF2C1C44;   // lifted violet surface
    static final int DEEP = 0xFF150A20;     // deep violet well
    static final int HAIRLINE = 0xFF4A2E68; // violet hairline, decorative only (~1.5:1)
    /** Boundary of tappable ghost controls in the legacy palette:
     *  clears 3:1 non-text contrast (P2-02) on every surface token,
     *  not only GROUND -- the previous 0xFF706681 measured 2.99:1 on
     *  SURFACE and 2.88:1 on RAISED (proof lane 2026-12-30 train66
     *  contrast matrix); 0xFF7A6F8C measures >=3.30:1 on the
     *  lightest surface (RAISED). Pinned by CraftGateTest. */
    static final int CONTROL_RIM = 0xFF7A6F8C;
    static final int SURFACE = 0xFF281A3E;  // card surface on the violet page
    static final int FIELD_FILL = 0xFF241536;
    static final int FIELD_BORDER = 0xFF4A2E68;
    static final int TEXT = CREAM;
    static final int TEXT_SECONDARY = 0xFFD9CDEA;
    static final int TEXT_MUTED = MUTED;
    static final int TEXT_MUTED_COOL = 0xFFA89BC0;
    static final int SUCCESS = 0xFF2FE37A;
    static final int WARNING = 0xFFFFB03D;
    static final int ERROR = 0xFFFF5470;
    static final int INFO = 0xFF7FB8FF;
    static final int SUCCESS_TINT = 0xFF0D3424;
    static final int ERROR_TINT = 0xFF36121A;
    static final int ERROR_TEXT = 0xFFFF8294;
    static final int SEVERITY_HIGH = 0xFFFF5A7A;
    static final int SEVERITY_MED = 0xFFFF8A3D;
    static final int NAV_ACTIVE_FILL = 0xFF2E1A45;
    static final int CALLOUT_FILL = 0xFF241436;
    static final int CALLOUT_BORDER = HAIRLINE; // quiet hairline, was saturated 0xFF6B4A96 (unslop)
    static final int ICON_STROKE_DARK = 0xFF051811;
    static final int FEATURED_A = 0xFF13272D;
    static final int FEATURED_B = 0xFF0A111E;
    static final int FEATURED_C = 0xFF0C1422;
    static final int FEATURED_BORDER = 0xFF2C504D;
    static final int ARTICLE_BG = 0xFF201438;
    static final int ARTICLE_META = MUTED;
    static final int ARTICLE_SNIPPET = 0xFFD9CDEA;
    static final int ARTICLE_STATUS = GOLD;
    static final int FEATURE_LIME = 0xFFD4F74A;
    static final int FEATURE_LAVENDER = 0xFFBB91FF;
    static final int FEATURE_TEAL = 0xFF52D6CB;
    static final int FEATURE_ROSE = 0xFFFF7089;
    static final int FEATURE_BLUE = 0xFF76A9FF;
    static final int FEATURE_SKY = 0xFF69B9FF;
    static final int GOLD_DEEP = 0xFFB98F4E; // pitch-mark gradient end

    // ---- Diagram palette (component layer, declared once) ----
    // DIAGRAM_GOLD is the light gold mark that reads on the dark pitch; the
    // page accent is GOLD (violet). DIAGRAM_BOARD is a violet figure panel,
    // drawn with DIAGRAM_TEXT (lavender-white) type.
    static final int PITCH_TEXT = CraftGate.PITCH_TEXT;
    static final int PITCH_MARK = CraftGate.PITCH_MARK;
    static final int DIAGRAM_GOLD = PITCH_MARK;
    static final int DIAGRAM_GROUND = GROUND;
    static final int DIAGRAM_SURFACE = SURFACE;
    static final int DIAGRAM_SURFACE_RAISED = RAISED;
    static final int DIAGRAM_SURFACE_DEEP = DEEP;
    static final int DIAGRAM_BORDER = HAIRLINE;
    static final int DIAGRAM_TEXT = CREAM;
    static final int DIAGRAM_TEXT_SECONDARY = TEXT_SECONDARY;
    static final int DIAGRAM_TEXT_MUTED = MUTED;
    static final int DIAGRAM_ON_GOLD = INK_ON_GOLD;
    static final int DIAGRAM_BOARD = 0xFF22103D;
    static final int DIAGRAM_FRAME_MOUNT_DP = 8;
    static final int TEAM_HOME = 0xFFE3C078; // DESIGN-GATE: gold-on-violet, no lime
    static final int TEAM_OPPONENT = 0xFFFF647A;
    static final int TEAM_NEUTRAL = 0xFFFFC83D;
    static final int TEAM_THIRD = 0xFFB388FF;
    static final int BALL = 0xFFF8FCFF;
    static final int PASS = 0xFF6BDDFF;
    static final int RUN = TEAM_HOME;
    static final int DEFENCE = 0xFFFFB347;
    static final int ZONE = SUCCESS;
    static final int TACTICAL_DANGER = ERROR;
    static final int TACTICAL_SPACE = 0xFF55B0FF;
    static final int TACTICAL_ROTATE = TACTICAL_SPACE;
    static final int TACTICAL_CONE = WARNING;
    static final int TACTICAL_OPPORTUNITY = SUCCESS;
    static final int MARKER_LOCKED = 0xFF263041;
    static final int PITCH_A = CraftGate.PITCH;
    static final int PITCH_B = 0xFF341E5C; // violet board band
    static final int PITCH_C = 0xFF201438; // deep violet board
    static final int PITCH_SURROUND = 0xFF201438;
    static final int PITCH_STRIPE = 0x14B896FF; // violet band wash
    static final int PITCH_LINE = 0xBEF3EDF8; // lavender line
    static final int PITCH_SPOT = 0xFFE3C078; // gold once: spots
    static final int PITCH_GOAL = 0x96F8FCFF;
    // Chalk instrument (lesson player / decision / study overlay only).
    static final int INSTRUMENT_BOARD = 0xFF0C2B1F;
    static final int INSTRUMENT_CHALK = 0xFFF3EDF8;
    static final int INSTRUMENT_CHALK_MUTED = 0xFFCFC9B8;
    static final int INSTRUMENT_LINE = 0x8CF3EDF8;
    static final int CHALK_BOARD = 0xFF2A1848; // chalk green killed, violet board
    static final int CHALK_BOARD_DEEP = 0xFF0C2418;
    static final int CHALK = 0xFFF2EFE3;
    static final int CHALK_DIM = 0xFFCFC9B8;
    // Lightened 2026-12-30 train67 proof: 0xFF8A8578 measured 4.31:1 on
    // CHALK_BOARD and 4.45:1 on CHALK_BOARD_DEEP, under the 4.5:1 text
    // floor for chalk annotation text; 0xFF959082 measures >=4.98:1 on
    // both. Pinned by CraftGateTest intended-pair matrix.
    static final int CHALK_FAINT = 0xFF959082;
    static final int CHALK_UI_BOARD = 0xFF0A3D2C;
    static final int CHALK_UI_BOARD_DEEP = 0xFF062B21;
    static final int CHALK_UI_DIM = 0xFFB9C4B4;
    // Darkened 2026-12-30 train67 proof: magneticDisc draws the disc
    // label in WHITE on these fills; 0xFFE5484D/0xFF4C8DFF measured
    // 3.91:1/3.20:1, under the 4.5:1 text floor. The values below
    // measure >=4.52:1 for the white label while the disc itself
    // still clears 3:1 non-text on every board band (tightest
    // DISC_BLUE on PITCH_B 3.11:1). Pinned by CraftGateTest.
    static final int DISC_RED = 0xFFD34247;
    static final int DISC_BLUE = 0xFF3E74D1;
    static final int DISC_INK = 0xFF20241F;
    static final int WHITE = 0xFFFFFFFF;
    /** Primary gold button tones (moved from TrequoButtons so colour
        literals stay in token files — NoLooseColoursTest). */
    static final int BUTTON_GOLD_TOP = 0xFFF7D894;
    static final int BUTTON_GOLD_FOOT = 0xFFE0AC4E;
    static final int BUTTON_GOLD_RIM = 0xFFFFE9BC;

    // ---- User accent palettes (was inline in AccentPalette) ----
    // Dark-violet re-tune (15 Dec 2026): bright accents read on the deep-violet page,
    // so each keeps its hue at full brightness and every on-accent is deep violet ink.
    static final int ACCENT_ACID_LIME = 0xFFD4F74A;
    static final int ON_ACCENT_ACID_LIME = 0xFF150A20;
    static final int ACCENT_PITCH_GREEN = 0xFF2FE37A;
    static final int ON_ACCENT_PITCH_GREEN = 0xFF150A20;
    static final int ACCENT_ICE_BLUE = 0xFF5CC8FF;
    static final int ON_ACCENT_ICE_BLUE = 0xFF150A20;
    static final int ACCENT_AMBER = 0xFFF2C14E;
    static final int ON_ACCENT_AMBER = 0xFF150A20;
    static final int ACCENT_VIOLET = 0xFFB896FF;
    static final int ON_ACCENT_VIOLET = 0xFF150A20;
    static final int ACCENT_TEAL = 0xFF2DD4C8;
    static final int ON_ACCENT_TEAL = 0xFF150A20;
    static final int ACCENT_ROSE = 0xFFF783B8;
    static final int ON_ACCENT_ROSE = 0xFF150A20;

    // ---- Alpha variants, tokenised (exact pre-refactor values) ----
    static final int TRANSPARENT = 0x00000000;
    static final int RGB_MASK = 0x00FFFFFF; // strip alpha before re-alpha-ing
    static final int ALPHA_08 = 0x14000000;
    static final int ALPHA_15 = 0x26000000;
    static final int ALPHA_20 = 0x33000000;
    static final int ALPHA_25 = 0x40000000;
    static final int ALPHA_33 = 0x55000000;
    static final int ALPHA_50 = 0x80000000;
    static final int ALPHA_53 = 0x88000000;
    static final int ALPHA_75 = 0xBF000000;
    static final int SHADOW_20 = ALPHA_20;
    static final int SHADOW_33 = ALPHA_33;
    static final int SHADOW_40 = 0x66000000;
    static final int BLACK_78 = 0xC8000000;
    static final int BLACK_80 = 0xCC000000;
    static final int BLACK_90 = 0xE6000000;
    // ---- Alpha tints (dark violet, 15 Dec 2026) ----
    // Two families, never mixed:
    //  • Over photographs / dark pitch: dark washes and LIGHT type (the scrim proof holds).
    //  • On the violet page: lifted-violet glass panels and lavender-alpha borders and strokes.
    static final int WHITE_20 = 0x33FFFFFF;
    static final int WHITE_33 = 0x55FFFFFF;
    static final int WHITE_80 = 0xCCFFFFFF;
    static final int OVERLAY_WHITE_16 = 0x14B896FF; // violet warning wash on the page
    static final int GLASS = 0xCC2C1C44;            // lifted-violet glass panel on the page
    static final int GLASS_BORDER = 0x33F3EDF8;     // lavender-alpha hairline
    static final int GROUND_20 = 0x33201438;        // violet page washes (over photos too)
    static final int GROUND_60 = 0x99201438;
    static final int GROUND_65 = 0xA6201438;
    static final int GROUND_67 = 0xAA201438;
    static final int GROUND_70 = 0xB3201438;
    static final int GROUND_80 = GLASS;
    static final int GROUND_93 = 0xEE201438;
    static final int GROUND_95 = 0xF2201438;
    static final int SURFACE_80 = 0xCC281A3E;
    static final int RAISED_20 = 0x332C1C44;
    static final int CREAM_24 = GLASS_BORDER;
    static final int CREAM_33 = 0x33F3EDF8;         // lavender-alpha strokes on page figures
    static final int CREAM_36 = 0x36F3EDF8;
    static final int CREAM_55 = INSTRUMENT_LINE;    // chalk line on the dark board (stays light)
    static final int CREAM_60 = 0x99F3EDF8;         // light type over photos
    static final int CREAM_70 = 0xFFA89BC0; // opaque muted: alpha version failed AA as text         // muted lavender kicker on violet cards
    static final int CREAM_85 = 0xD8F3EDF8;         // lavender dots on page figures
    static final int CREAM_90 = 0xE6F3EDF8;         // light type over photos
    static final int GOLD_33 = 0x55B896FF;
    static final int GOLD_40 = 0x66B896FF;
    static final int GOLD_51 = 0x82B896FF;          // violet marks on page graphs
    static final int HERO_SCRIM_STRONG = GROUND_95; // dark wash over photographs (unchanged)
    static final int HERO_SCRIM_SOFT = 0x66201438;
    static final int STADIUM_GOLD_GLOW = 0x24B896FF;     // violet glow on the page shell
    static final int STADIUM_GOLD_FADE = 0x00B896FF;
    static final int STADIUM_PITCH_LINE_FAINT = 0x26B896FF; // faint pitch arc on page
    static final int STADIUM_SHADE = 0x0F201438;         // whisper of a vignette on page
    static final int DESK_SCRIM_FADE = 0x0004070E;
    static final int CREAM_WARM_80 = 0xCCF3EEE4; // near-dup of CREAM_80; kept exact, collapse listed
    // Remaining hub/screen values (wave 3 replaces the literals with these).
    static final int SURFACE_85 = 0xD91E0F2E;
    static final int GOLD_20 = 0x33E3C078;
    static final int MARK_GOLD = 0xFFE3C078;   // TQ monogram gold (profile/disc)
    static final int PAGE_GROUND = 0xFF201438; // deep-violet page ground
    static final int HERO_SHADOW = 0xFF170E2E; // analyse hero shadow/scrim base
    static final int SCRIM_BLACK_20 = 0x33000000;
    static final int CREAM_20 = 0x33F3EDF8;
    static final int GROUND_90 = 0xE6150A20;
    static final int GROUND_FADE = 0x00150A20;
    static final int GROUND_18 = 0x2E150A20;
    static final int RAISED_LIGHT = 0xFF3A2356;
    static final int FLOOD = 0xFF3B185E;
    static final int FLOOD_DEEP = 0xFF24103C;
    static final int PITCH_MID = 0xFF4A2A8A;
    static final int PITCH_DEEP_2 = 0xFF201438;
    static final int PITCH_DARK_2 = 0xFF2A1848;
    static final int PITCH_DARK_3 = 0xFF2A1848; // D-Jugend panel joins violet board
    static final int PITCH_LINE_18 = 0x2EF3EDF8;
    static final int CREAM_WARM = 0xFFF3E9D2;
    static final int BLACK = 0xFF000000;
    static final int GALLERY_BACKDROP = 0xFF111111; // opaque near-black Netflix gallery backdrop

    // ---- Named literals (design-system pass, 16 Dec 2026): values unchanged, roles named ----
    static final int LAVENDER_SOFT = 0xFFC9B8E8;     // drill preview sub-line
    static final int LAVENDER_BRIGHT = 0xFFE8DEF7;   // drill preview cue
    static final int AMBER_WARN = 0xFFFFB35C;        // soft warning text on violet
    static final int IVORY = 0xFFF4EFE3;             // editorial scene diagram paper
    static final int SCENE_INK = 0xFF1B1D21;         // editorial scene diagram ink
    static final int PHOTO_DEEP = 0xFF10071A;        // dark wash over photos
    static final int PHOTO_SECONDARY = 0xFFE8E0D0;   // warm light secondary on photos
    static final int PHOTO_MUTED = 0xFFA8A090;       // muted warm grey on photos
    static final int ON_GOLD_DARK = 0xFF241305;      // ink on a light mark
    static final int TAG_BOARD = 0xFF2A1848;         // pro-tagging pitch panel
    static final int TAG_CHALK = 0xFFF3E9D2;         // pro-tagging chalk text
    static final int QUIZ_MISS = 0xFFFF8A80;         // quiz check: wrong mark
    static final int QUIZ_IDLE_MARK = 0xFF9A9A94;    // quiz check: unanswered mark
    static final int QUIZ_IDLE_ROW = 0xFFB9B5A8;     // quiz check: unanswered row text
    static final int SEASON_GREEN = 0xFF2FE37A;      // season campaign: pitch green
    static final int SEASON_DANGER = 0xFFFF5A7A;     // season campaign: danger
    static final int SEASON_PLAYOFF = 0xFF5CC8FF;    // season campaign: playoff blue
    static final int CARD_VIOLET = 0xFF2E2150;       // session player card
    static final int MUTED_LAVENDER = 0xFFC8BCD9;    // session player muted text
    static final int SIM_PITCH = 0xFF2A1848; // MatchLab data variant, same violet geometry         // match simulator realism pitch
    static final int STUDY_PITCH_TOP = 0xFF2A1848;   // study overlay pitch gradient top
    static final int STUDY_PITCH_BOTTOM = 0xFF150A20; // study overlay pitch gradient bottom
    static final int STUDY_PITCH_EDGE = 0xFF4A2A8A;  // study reader stage hero edge
    static final int PAPER_CREAM = 0xFFE9E1CF;       // study reader paper text
    static final int NEUTRAL_GREY = 0xFFBDBDBD;      // tracking replay neutral player
    static final int TRACK_HOME_DEFAULT = 0xFF3FA7FF; // tracking replay home default
    static final int TRACK_AWAY_DEFAULT = 0xFFFF6B6B; // tracking replay away default
    static final int NAV_ORB_INK = 0xFF1A0F33;       // ink on the Coach K orb before a world is set
    static final int MARK_ROSE = 0xFFFF5C72;         // video drawing: rose pen
    static final int BLACK_10 = 0x1A000000;
    static final int WHITE_40 = 0x66FFFFFF;
    static final int COVER_PHOTO_SECONDARY = 0xFFD8D2E4; // cover/shared-element subtitle on photos
    static final int SCENE_OURS = 0xFF2563EB;       // Inside Run scene: our players (#7/#8/#10)
    static final int SCENE_OPPONENT = 0xFFDC2626;   // Inside Run scene: opponent players
    static final int SCENE_BALL_INK = 0xFF111827;   // Inside Run scene: ball outline
    static final int SCENE_LANE_CHOSEN = 0xFFFACC15; // Inside Run scene: committed lane
    static final int SCENE_REVEAL = 0xFF22C55E;     // Inside Run scene: reveal ball path
    static final int LESSON_SURFACE_PITCH = 0xFF201438; // Tifo lesson scene: gold-on-violet // lesson surface: tactical pitch fill
    static final int LESSON_SURROUND = 0xFF150A20; // lesson surface: dark surround behind the tactical pitch
    static final int LESSON_SURFACE_SKY = 0xFF38BDF8;   // lesson surface: anchored bar / alternate marker


    // ---- Loose-colour sweep (26 Dec 2026): exact pre-sweep values, roles named.
    // Every colour literal outside the token files now reads through PremiumUi;
    // NoLooseColoursTest guards any-alpha literals, recursively. Zero value changes.
    static final int ALPHA_14 = 0x24000000; // alpha pack: 14% of a token colour
    static final int ALPHA_27 = 0x44000000; // alpha pack: 27%
    static final int ALPHA_35 = 0x59000000; // alpha pack: 35%
    static final int ALPHA_40 = 0x66000000; // alpha pack: 40%
    static final int ALPHA_60 = 0x99000000; // alpha pack: 60%
    static final int ALPHA_80 = 0xCC000000; // alpha pack: 80%
    static final int ALPHA_90 = 0xE6000000; // alpha pack: 90%
    static final int ALPHA_100 = 0xFF000000; // alpha pack / alpha mask: opaque
    static final int BLACK_60 = 0x99000000; // chip / clock plate over video
    static final int BLACK_85 = 0xD9000000; // cover gradient foot
    static final int BOARD_GROUND_70 = 0xB3150C28; // board plate fill
    static final int CLIP_MINT_WASH = 0x1A5EE6CF; // clip-import mint wash
    static final int COACH_ROW_FILL = 0x66140A08; // coach option row fill
    static final int CREAM_25 = 0x40F3EDF8; // dock rim stroke
    static final int CREAM_40 = 0x66F3EDF8; // coach option edge
    static final int DEEP_70 = 0xB3150A20; // study scrim mid stop
    static final int DEEP_95 = 0xF2150A20; // study scrim head stop
    static final int HERO_SHADOW_67 = 0xAA170E2E; // analyse hero title shadow
    static final int HERO_SHADOW_80 = 0xCC170E2E; // analyse hero shadow
    static final int IVORY_20 = 0x33F4EFE3; // reader quiz rule
    static final int LABEL_MUTED_LAVENDER = 0xFF9C8BB5; // owner-palette muted #9C8BB5, mono label over photo
    static final int LESSON_SURROUND_85 = 0xD9150A20; // tactical pitch surround shade
    static final int MARK_GOLD_40 = 0x66E3C078; // study marker, gold at 40%
    static final int PAGE_GROUND_35 = 0x59201438; // hero scrim mid stop
    static final int PAGE_GROUND_80 = 0xCC201438; // hero scrim foot
    static final int PAGE_GROUND_90 = 0xE6201438; // hero scrim foot, deep
    static final int PAGE_GROUND_FADE = 0x00201438; // scrim fade stop (transparent ground)
    static final int PITCH_SKY_67 = 0xAA38BDF8; // tactical pitch sky marker
    static final int SESSION_SHADOW_67 = 0xAA120A22; // session cover title shadow
    static final int SHADOW_INK_20 = 0x330A0713; // session row fill
    static final int SHADOW_INK_80 = 0xCC0A0713; // headline shadow over photo
    static final int SHADOW_INK_90 = 0xE60A0713; // session scrim foot
    static final int STUDY_WASH_20 = 0x332A173D; // study reader wash
    static final int SURFACE_DEEP_80 = 0xCC1E0F2E; // session secondary action fill
    static final int VIGNETTE_INK_80 = 0xCC040807; // match-video vignette
    static final int WHITE_05 = 0x0DFFFFFF; // quiet glass fill
    static final int WHITE_08 = 0x14FFFFFF; // glass row fill on violet
    static final int WHITE_10 = 0x1AFFFFFF; // glass fill, stronger
    static final int WHITE_12 = 0x1FFFFFFF; // training-day cell fill
    static final int WHITE_15 = 0x26FFFFFF; // diagram band / pitch mark
    static final int WHITE_18 = 0x2EFFFFFF; // pitch line, faint
    static final int WHITE_27 = 0x44FFFFFF; // progress track
    static final int WHITE_67 = 0xAAFFFFFF; // pitch line, strong
    static final int WHITE_70 = 0xB3FFFFFF; // pitch line / label
    static final int WHITE_90 = 0xE6FFFFFF; // scene label


    // ---- Loose-colour sweep, scene/visual tuples (26 Dec 2026): literal
    // Color.rgb/argb tuples tokenised at exact value. Zero value changes.
    static final int BALL_92 = 0xEBF8FCFF; // scene ball at 92%
    static final int FEEDBACK_TRACK = 0xFF343A42; // feedback loop track
    static final int PDF_BODY_INK = 0xFF212D36; // PDF export body ink
    static final int PDF_HEADING_INK = 0xFF0B1927; // PDF export heading ink
    static final int SCENE_BALL_GLOW = 0x46BEEBFF; // animated scene ball glow
    static final int SCENE_BOARD_INK = 0xFF08140E; // animated scene board ink
    static final int SCENE_DEEP_INK = 0xFF05120F; // animated scene deep ink
    static final int SCENE_DEEP_INK_82 = 0xD205120F; // scene label ink plate
    static final int SCENE_LABEL_PLATE = 0x96EBF5F0; // animated scene label plate
    static final int SCENE_NODE_INK = 0xFF0E1A2B; // animated scene node ink
    static final int SCENE_PITCH_INK = 0xFF051C14; // animated scene pitch ink
    static final int SCENE_PRESS_ORANGE = 0xFFFF783D; // animated scene press orange
    static final int SCENE_ZONE_WASH = 0x0CFFFFFF; // animated scene zone wash
    static final int VIOLET_15 = 0x26B896FF; // violet glow, faint
    static final int VIOLET_25 = 0x40B896FF; // violet glow
    static final int VISUAL_CREAM_WASH = 0x54F3EDF8; // premium visuals cream wash
    static final int VISUAL_GLOW_DEEP = 0x503A245C; // premium visuals glow depth
    static final int VISUAL_GLOW_WHITE = 0x2DFFFFFF; // premium visuals glow white
    static final int VISUAL_MINT_LINE = 0x9BD6F4E0; // premium visuals mint line
    static final int VISUAL_MINT_WASH = 0x14DCFFE8; // premium visuals mint wash
    static final int VISUAL_PALE_92 = 0xEBF5FFFA; // premium visuals pale mark
    static final int WARNING_20 = 0x34FFB03D; // scene warning ring, faint
    static final int WARNING_51 = 0x82FFB03D; // scene warning ring
    static final int WARNING_78 = 0xC8FFB03D; // scene warning ring, strong
    static final int WHITE_07 = 0x12FFFFFF; // scene node wash
    static final int WHITE_09 = 0x18FFFFFF; // scene node wash, stronger
    static final int WHITE_35 = 0x5AFFFFFF; // chalk / scene white at 35%
    static final int WHITE_39 = 0x64FFFFFF; // scene node fill
    static final int WHITE_45 = 0x73FFFFFF; // scene edge line
    static final int WHITE_50 = 0x80FFFFFF; // scene line at 50%
    static final int WHITE_59 = 0x96FFFFFF; // scene label white
    static final int WHITE_69 = 0xAFFFFFFF; // scene node title
    static final int WHITE_71 = 0xB4FFFFFF; // scene label white, strong
    static final int WHITE_86 = 0xDCFFFFFF; // scene line, strong
    static final int WHITE_92 = 0xEBFFFFFF; // scene ball white
    static final int WHITE_94 = 0xF0FFFFFF; // scene title white
    static final int WHITE_96 = 0xF5FFFFFF; // scene title white, near-opaque

    // ---- Pure helpers (unit-tested) ----

    /** Clamp a share to [0,1]; NaN reads as even. Graphics never lie by overflow. */
    static float clampShare(float share) {
        if (Float.isNaN(share)) return 0.5f;
        return Math.max(0f, Math.min(1f, share));
    }

    /** Momentum (-5..5 in the simulator) as a home share for the bar graphic. */
    static float momentumShare(int momentum) {
        int m = Math.max(-5, Math.min(5, momentum));
        return clampShare(0.5f + m * 0.07f);
    }

    /** Words in a string; the text-budget check lanes run on above-fold copy. */
    static int wordCount(String s) {
        if (s == null) return 0;
        String t = s.trim();
        if (t.isEmpty()) return 0;
        int words = 0;
        for (String token : t.split("\\s+")) {
            // Separator glyphs ("—", "·") ride between words; they are not words.
            if (token.codePoints().anyMatch(Character::isLetterOrDigit)) words++;
        }
        return words;
    }

    /** Above-fold copy budget: headline + labels + numbers, not paragraphs. */
    static boolean withinTextBudget(String s, int maxWords) {
        return wordCount(s) <= maxWords;
    }

    /** Evidence dots filled for n of total, clamped; never negative, never over. */
    static int dotsFilled(int n, int total) {
        if (total <= 0) return 0;
        return Math.max(0, Math.min(total, n));
    }

    // ---- Components ----

    /**
     * Canonical dp conversion (refactor slice 7, 13 Dec 2026). The staged
     * overlay carried 74 private {@code dp()} copies in 14 exact bodies;
     * every {@code Math.round(v * density)} copy migrates here unchanged
     * (solve-partials 2026-12-22: 81 definitions -> this class only).
     * The one truncating copy ({@code (int) (v * density + 0.5f)}) differs
     * for negative values, so it keeps its exact semantics as
     * {@link #dpTruncating(Context, int)} instead of being absorbed here.
     * Package-private: same package is the whole app.
     */
    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Float-input twin of {@link #dp(Context, int)}: same Math.round
     *  semantics the 13 private {@code int dp(float)} copies had. */
    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Exact semantics of the former SessionDesignActivity copy:
     *  {@code (int) (v * density + 0.5f)} truncates toward zero, so negative
     *  values round differently from {@link #dp(Context, int)}. Kept as its
     *  own named conversion; do not merge the two. */
    static int dpTruncating(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    /** Canonical transient confirmation. Every short message in the app
     *  lands here or on {@link ActivityStage#banner} directly; both render
     *  the same premium banner plate (TalkBack-announced), never a stock
     *  system toast. Same message, same moment; the plate replaces any
     *  banner already showing instead of queueing behind it. */
    static void toast(Context c, CharSequence text) {
        ActivityStage.banner(c, text == null ? null : text.toString());
    }

    /** Canonical float dp conversion for canvas/art views (26 exact copies in
     *  the staged overlay, parameter name aside). No rounding: callers that
     *  rounded keep {@link #dp(Context, int)}. */
    static float dpFloat(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    /** Canonical float sp conversion (10 exact copies in the staged overlay).
     *  Uses scaledDensity, so user font scale applies. */
    static float spFloat(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().scaledDensity;
    }

    /**
     * Canonical alpha replacement. {@code a} is clamped to [0,1] — the
     * semantics of the ImmersiveJourney/LessonOpener/PhotoPanel copies. The
     * unclamped copies migrate only where every call site passes a literal
     * in [0,1] (proven 13 Dec 2026, see the duplicate register); a caller
     * that can pass out-of-range values keeps its copy until parameterised.
     */
    static int withAlpha(int color, float a) {
        float clamped = Math.max(0f, Math.min(1f, a));
        return Color.argb(Math.round(255 * clamped),
                Color.red(color), Color.green(color), Color.blue(color));
    }

    private static GradientDrawable plate(int fill, int radiusDp, Context c, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, dp(c, 1) / 2), stroke);
        return g;
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = TrequoUi.text(c, s, sp, color, bold);
        // Tabular figures: numbers in a stat column share a width so they align and never
        // jitter during count-ups. Premium tables (FM, Stripe) all do this; no new dependency.
        if (s != null && hasDigit(s)) t.setFontFeatureSettings("tnum");
        return t;
    }

    private static boolean hasDigit(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isDigit(s.charAt(i))) return true;
        return false;
    }

    /** Apply tabular figures to a caller-created numeral (statRow cells, scoreBug). */
    static TextView tabular(TextView view) {
        view.setFontFeatureSettings("tnum");
        return view;
    }

    /**
     * The one tracked-caps kicker, only inside {@link #masthead} (craft-floor:
     * no eyebrow above ordinary headings). Standalone labels use {@link #kicker}.
     */
    /** Sentence-case a label authored in caps ("COACH PROFILE" -> "Coach profile");
     *  mixed-case labels pass through untouched. */
    static String sentenceCase(String s) {
        if (s == null) return "";
        String label = s.trim();
        if (label.isEmpty() || !label.equals(label.toUpperCase(Locale.ROOT))) return label;
        String lower = label.toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    static TextView mastheadKicker(Context c, String s) {
        // 20/20 type: mono sentence-case, no tracked uppercase, muted —
        // gold belongs to the one CTA, not the eyebrow.
        TextView t = text(c, sentenceCase(s), LABEL_SP, TrequoTheme.TEXT_SECONDARY, true);
        t.setTypeface(TrequoType.monoMedium(c));
        t.setLetterSpacing(0f);
        // Worst case (break-ui): a long tracked label truncates on one line
        // instead of wrapping mid-word or shoving the headline down.
        // W5 XL/320: two wrapped lines before ellipsis; a single-line
        // kicker truncated the only label at large font.
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    /**
     * @deprecated Standalone kicker neutralised to a sentence-case 13sp label
     * (craft-floor/T7: tracked caps only via {@link #mastheadKicker}). Signature
     * kept so existing call sites compile unchanged; migrate to a plain label.
     */
    @Deprecated
    static TextView kicker(Context c, String s) {
        String label = s == null ? "" : s.trim();
        // Kick a lowercase label into sentence case. A label authored in caps
        // ("TREQUO · TRAINING FEATURE") or a caps section header with a name
        // suffix ("SKILLGATE LADDER · Pressing as a System") keeps its authored
        // case: headers are data-driven, and lowercasing them broke the
        // case-sensitive text lookups the accessibility and smoke tests read.
        if (!label.isEmpty() && !hasCapsWord(label)) {
            String lower = label.toLowerCase(java.util.Locale.ROOT);
            label = Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
        }
        TextView t = text(c, label, CraftGate.TYPE_FLOOR_SP, TrequoTheme.TEXT_SECONDARY, true);
        t.setTag("trequo-kicker");
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    /** True when the label contains a run of 3+ uppercase letters (TREQUO, LADDER). */
    private static boolean hasCapsWord(String s) {
        int run = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 'A' && ch <= 'Z') {
                if (++run >= 3) return true;
            } else {
                run = 0;
            }
        }
        return false;
    }

    /**
     * Editorial masthead: kicker, 44sp display headline, gold rule, air.
     * One per screen. No paragraph — the headline carries the screen.
     */
    static LinearLayout masthead(Context c, String kick, String headline) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(c, 24), 0, dp(c, BLOCK_GAP_DP));
        if (kick != null && !kick.trim().isEmpty()) box.addView(mastheadKicker(c, kick));
        TextView h = TrequoA11y.heading(text(c, headline, DISPLAY_SP, TrequoTheme.TEXT, true));
        h.setTypeface(EditorialUi.display(c));
        h.setLineSpacing(0, 0.95f);
        // Worst case: a long lesson/match title clamps at 3 lines; the full
        // headline remains the content description below.
        h.setMaxLines(4); // scrolling page: no ellipsis of essential headline
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(c, 8);
        box.addView(h, hp);
        View rule = TrequoA11y.decorative(new View(c));
        rule.setBackgroundColor(HAIRLINE);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(c, 40), dp(c, 2));
        rp.topMargin = dp(c, 12);
        box.addView(rule, rp);
        box.setContentDescription(headline);
        return box;
    }

    /** Default section head, no number (craft-floor: numbers only for real sequence). */
    static LinearLayout sectionHead(Context c, String title) {
        return sectionHead(c, null, title);
    }

    /**
     * Numbered section head — only when the sequence itself carries information
     * the reader needs (steps in order), never as decoration.
     *
     * @deprecated Refactor slice 3 (13 Dec 2026): numbered heads are no longer a
     * default (batch-30 direction). Existing call sites keep exact geometry in
     * the collapse PRs; removing a number is a visual change and lands as its
     * own render-gated PR, never inside a kit collapse. New code uses
     * {@link #sectionHead(Context, String)}.
     */
    @Deprecated
    static LinearLayout sectionHead(Context c, String number, String title) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(c, 24), 0, dp(c, 12));
        boolean numbered = number != null && !number.isEmpty();
        if (numbered) {
            TextView n = text(c, number, TITLE_SP, GOLD, true);
            n.setTypeface(EditorialUi.display(c));
            row.addView(n);
        }
        TextView t = TrequoA11y.heading(text(c, title, TITLE_SP, TrequoTheme.TEXT, true));
        t.setTypeface(EditorialUi.display(c));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.leftMargin = numbered ? dp(c, 12) : 0;
        row.addView(t, tp);
        return row;
    }

    /**
     * Broadcast score bug: deep plate, gold minute, giant score numerals,
     * team labels either side. The scoreline as a graphic, not a sentence.
     */
    static LinearLayout scoreBug(Context c, String left, String score, String right, String minute) {
        LinearLayout bug = new LinearLayout(c);
        bug.setOrientation(LinearLayout.VERTICAL);
        bug.setBackground(plate(DEEP, RADIUS_DP, c, HAIRLINE));
        bug.setPadding(dp(c, PAGE_PAD_DP), dp(c, BLOCK_GAP_DP), dp(c, PAGE_PAD_DP), dp(c, BLOCK_GAP_DP));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = text(c, left, LABEL_SP, TrequoTheme.TEXT_SECONDARY, true);
        l.setLetterSpacing(LABEL_TRACKING);
        l.setGravity(Gravity.START);
        // Team names wrap whole (<=2 lines): a long club name in the
        // weighted third ellipsized mid-word at 320dp/XL.
        l.setSingleLine(false);
        l.setMaxLines(2);
        l.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        l.setEllipsize(null);
        TextView s = text(c, score, NUMERAL_SP, TrequoTheme.TEXT, true);
        s.setTypeface(EditorialUi.display(c));
        s.setGravity(Gravity.CENTER);
        s.setSingleLine(true);
        s.setFontFeatureSettings("tnum");
        s.setAutoSizeTextTypeUniformWithConfiguration(18, (int) NUMERAL_SP, 2,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        TextView r = text(c, right, LABEL_SP, TrequoTheme.TEXT_SECONDARY, true);
        r.setLetterSpacing(LABEL_TRACKING);
        r.setGravity(Gravity.END);
        r.setSingleLine(false);
        r.setMaxLines(2);
        r.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        r.setEllipsize(null);
        row.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(s, new LinearLayout.LayoutParams(0, -2, 1.4f));
        row.addView(r, new LinearLayout.LayoutParams(0, -2, 1f));
        bug.addView(row);
        if (minute != null && !minute.isEmpty()) {
            TextView m = text(c, minute, LABEL_SP, GOLD, true);
            m.setLetterSpacing(LABEL_TRACKING);
            m.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
            mp.topMargin = dp(c, 4);
            bug.addView(m, mp);
        }
        bug.setContentDescription(left + " " + score + " " + right + (minute == null ? "" : ", " + minute));
        return bug;
    }

    /**
     * Momentum as a broadcast bar: gold home share against muted away share,
     * centre tick. One caption line maximum underneath.
     */
    static LinearLayout momentumBar(Context c, float homeShare, String caption) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        float share = clampShare(homeShare);
        View home = new View(c);
        home.setBackground(plate(GOLD, RADIUS_SMALL_DP, c, 0));
        View away = new View(c);
        away.setBackground(plate(HAIRLINE, RADIUS_SMALL_DP, c, 0));
        bar.addView(home, new LinearLayout.LayoutParams(0, dp(c, 10), Math.max(0.02f, share)));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(0, dp(c, 10), Math.max(0.02f, 1f - share));
        ap.leftMargin = dp(c, 3);
        bar.addView(away, ap);
        box.addView(bar);
        if (caption != null && !caption.isEmpty()) {
            // Quiet caption: sentence-case, untracked (see statLabel).
            TextView cap = text(c, sentenceCase(caption), LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            cap.setLetterSpacing(0f);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = dp(c, 8);
            box.addView(cap, cp);
        }
        box.setContentDescription(caption == null ? "Momentum" : caption);
        return box;
    }

    /**
     * Hero-metric waiver (craft-floor): kept only where the number IS the
     * decision input (score, plan shape, evidence count) — never as page
     * furniture repeating a count shown elsewhere. One stat graphic per surface.
     *
     * <p>Giant-numeral stat row: value over quiet sentence-case label, hairline dividers.
     * Replaces sentences like "554 passes, 39% of the ball" with the numbers
     * themselves as the visual. Pairs are {value, label}.
     */
    static LinearLayout statRow(Context c, String[][] pairs) {
        return dataGraphic(c, pairs);
    }

    /** Label step: holds one line and shrinks rather than breaking mid-word (13 Dec 2026).
     * Quiet chrome: sentence-case, untracked, like mastheadKicker/EditorialUi.label --
     * the numeral is the graphic, the label must not shout over it. Mixed-case
     * labels (xG, Check-ins) pass through sentenceCase untouched. */
    private static TextView statLabel(Context c, String s) {
        TextView t = text(c, sentenceCase(s), LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        t.setLetterSpacing(0f);
        t.setSingleLine(true);
        return new FitLabel(c, t);
    }

    /** Delegates to a configured label and shrinks it to the width it is given. */
    private static final class FitLabel extends TextView {
        private final float maxPx;

        FitLabel(Context c, TextView styled) {
            super(c);
            this.maxPx = styled.getTextSize();
            setText(styled.getText());
            setTextColor(styled.getCurrentTextColor());
            setTypeface(styled.getTypeface());
            setLetterSpacing(styled.getLetterSpacing());
            setSingleLine(true);
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, maxPx);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            CharSequence cs = getText();
            if (width > 0 && cs.length() > 0) {
                float floorPx = maxPx * 0.62f;
                float px = maxPx;
                while (px > floorPx && needed(cs, px) > width) px -= 0.5f;
                if (getTextSize() != px) setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }

        /** Tracks letter spacing, which {@code Paint.measureText} leaves out. */
        private float needed(CharSequence cs, float px) {
            android.text.TextPaint p = new android.text.TextPaint(getPaint());
            p.setTextSize(px);
            float spacing = getLetterSpacing() * px * Math.max(0, cs.length() - 1);
            return p.measureText(cs.toString()) + spacing;
        }

        /** True once this label was laid out narrower than its line: it is showing a cut word. */
        boolean isCut() {
            android.text.Layout l = getLayout();
            if (l == null || l.getLineCount() == 0) return false;
            return l.getLineWidth(0) > getMeasuredWidth() + 0.5f;
        }
    }

    /** The one data-graphic (slice 3): stat pairs as giant numerals. See {@link #statRow}. */
    static LinearLayout dataGraphic(Context c, String[][] pairs) {
        return new StatRow(c, pairs);
    }

    /**
     * Stat pairs as a row that stacks into a column when a third of the width cannot hold the
     * label even at its smallest size. At 320dp with a 2.0x font scale the row cut "CHAPTERS" to
     * "CHAPTEI" and "SCENARIOS" to "SCENARI"; the reflow runs at measure time, from the width the
     * row is actually given, so every stat keeps its whole label.
     */
    private static final class StatRow extends LinearLayout {
        private final String[][] pairs;
        private boolean stacked;

        StatRow(Context c, String[][] pairs) {
            super(c);
            this.pairs = pairs;
            fill(false);
        }

        private void fill(boolean vertical) {
            Context c = getContext();
            removeAllViews();
            setOrientation(vertical ? VERTICAL : HORIZONTAL);
            setGravity(vertical ? Gravity.NO_GRAVITY : Gravity.CENTER_VERTICAL);
            setPadding(0, dp(c, BLOCK_GAP_DP), 0, dp(c, BLOCK_GAP_DP));
            for (int i = 0; i < pairs.length; i++) {
                if (i > 0) {
                    View div = new View(c);
                    div.setBackgroundColor(HAIRLINE);
                    addView(div, dividerParams(c, vertical));
                }
                LinearLayout cell = new LinearLayout(c);
                cell.setOrientation(LinearLayout.VERTICAL);
                TextView v = text(c, pairs[i][0], NUMERAL_SP, TrequoTheme.TEXT, true);
                v.setTypeface(EditorialUi.display(c));
                // Worst case: 1,284 / 12,480 / 98.4% never overflow the cell or
                // jitter — tabular figures, autosize down, never truncated.
                v.setSingleLine(true);
                v.setFontFeatureSettings("tnum");
                v.setAutoSizeTextTypeUniformWithConfiguration(16, (int) NUMERAL_SP, 2,
                        android.util.TypedValue.COMPLEX_UNIT_SP);
                TextView l = statLabel(c, pairs[i][1]);
                cell.addView(v);
                cell.addView(l);
                cell.setContentDescription(pairs[i][0] + " " + pairs[i][1]);
                addView(cell, vertical ? new LinearLayout.LayoutParams(-1, -2)
                        : new LinearLayout.LayoutParams(0, -2, 1f));
            }
        }

        private static LinearLayout.LayoutParams dividerParams(Context c, boolean vertical) {
            int hairline = Math.max(1, dp(c, 1) / 2);
            if (vertical) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, hairline);
                p.topMargin = dp(c, 12);
                p.bottomMargin = dp(c, 12);
                return p;
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(hairline, dp(c, 44));
            p.leftMargin = dp(c, 14);
            p.rightMargin = dp(c, 14);
            return p;
        }

        /** True when any label came out of the row narrower than its own text. */
        private boolean hasCutLabel(View v) {
            if (v instanceof FitLabel && ((FitLabel) v).isCut()) return true;
            if (!(v instanceof ViewGroup)) return false;
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (hasCutLabel(g.getChildAt(i))) return true;
            return false;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            if (stacked || MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) return;
            if (MeasureSpec.getSize(widthMeasureSpec) <= 0) return;
            // At large text a third of a phone is too narrow for a tracked label to stay whole
            // (the 320dp 2.0x render cut CHAPTERS to "CHAPTEI"); a cut label is the second signal.
            float scale = getResources().getConfiguration().fontScale;
            if (scale < LARGE_TEXT_SCALE && !hasCutLabel(this)) return;
            stacked = true;
            fill(true);
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    /**
     * Purple mount for the pitch/radar canvas: layered plate, gold hairline,
     * one caption line. The canvas dominates; chrome stays quiet.
     */
    static LinearLayout pitchMount(Context c, View canvas, String caption) {
        LinearLayout mount = new LinearLayout(c);
        mount.setOrientation(LinearLayout.VERTICAL);
        mount.setBackground(plate(RAISED, RADIUS_DP, c, HAIRLINE));
        mount.setPadding(dp(c, MOUNT_PAD_DP), dp(c, MOUNT_PAD_DP), dp(c, MOUNT_PAD_DP), dp(c, MOUNT_PAD_DP));
        mount.addView(canvas, new LinearLayout.LayoutParams(-1, -2));
        if (caption != null && !caption.isEmpty()) {
            // Quiet caption: sentence-case, untracked (see statLabel).
            TextView cap = text(c, sentenceCase(caption), LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            cap.setLetterSpacing(0f);
            cap.setPadding(dp(c, 8), dp(c, 12), dp(c, 8), dp(c, 4));
            mount.addView(cap);
        }
        return mount;
    }

    /** Evidence as dots: filled gold = judged evidence, hollow = not yet. */
    static LinearLayout evidenceDots(Context c, int filled, int total, String label) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int f = dotsFilled(filled, total);
        int shown = Math.min(total, 24); // worst case: huge totals cap the row, counts stay in the description
        for (int i = 0; i < shown; i++) {
            View dot = new View(c);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(i < f ? GOLD : TRANSPARENT);
            g.setStroke(Math.max(1, dp(c, 1)), i < f ? GOLD : HAIRLINE);
            dot.setBackground(g);
            LinearLayout.LayoutParams dpLp = new LinearLayout.LayoutParams(dp(c, 10), dp(c, 10));
            if (i > 0) dpLp.leftMargin = dp(c, 6);
            row.addView(dot, dpLp);
        }
        if (label != null && !label.isEmpty()) {
            TextView l = text(c, label, LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            l.setLetterSpacing(LABEL_TRACKING);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = dp(c, 12);
            row.addView(l, lp);
        }
        row.setContentDescription(f + " of " + total + (label == null ? "" : " " + label));
        return row;
    }

    // =====================================================================
    // Refactor slice 3, wave 1 (13 Dec 2026) — kit collapse into the system.
    // Every value below is ported EXACTLY from its legacy kit and named as a
    // token; nothing is normalised here. Normalisation (radius 22->18,
    // tracking .14/.16->.18, off-scale dp) is a slice-2 wave / separate
    // render-gated PR, never the same PR as a collapse.
    // =====================================================================

    // ---- Layout helpers ported from CompactUi (deleted in this wave) ----
    // PremiumUi.TOUCH_DP was 56 == TOUCH_DP; callers now use TOUCH_DP.


    /** Height in px for an animated pitch scene (ex-CompactUi, exact: 0.62 aspect, 36% screen, 150dp floor). */
    static int sceneHeightPx(Context context, int maxDp) {
        DisplayMetrics m = context.getResources().getDisplayMetrics();
        return fitSceneHeightPx(m.widthPixels, m.heightPixels, m.density, maxDp);
    }

    /** Pure version of {@link #sceneHeightPx} for tests (ex-CompactUi, exact). */
    static int fitSceneHeightPx(int widthPx, int heightPx, float density, int maxDp) {
        float contentWidth = widthPx - 2 * TrequoTheme.PREMIUM_PAGE_PAD_DP * density;
        float byAspect = contentWidth * 0.62f;
        float byScreen = heightPx * 0.36f;
        float cap = maxDp * density;
        float floor = 150 * density;
        float value = Math.min(cap, Math.min(byAspect, byScreen));
        return Math.round(Math.max(floor, value));
    }

    /** Premium page padding in px (ex-CompactUi; ScreenLayout rule unchanged). */
    static int pagePadPx(Context context) {
        int smallestDp = context.getResources().getConfiguration().smallestScreenWidthDp;
        return dp(context, ScreenLayout.pagePadDpForSmallestWidthDp(smallestDp));
    }

    /** Scrolls the nearest ScrollView just enough that the whole view is visible (ex-CompactUi, exact). */
    static void reveal(final View view) {
        view.post(() -> {
            ViewParent parent = view.getParent();
            while (parent != null && !(parent instanceof ScrollView)) parent = parent.getParent();
            if (parent == null) return;
            ScrollView scroll = (ScrollView) parent;
            Rect rect = new Rect(0, 0, view.getWidth(), view.getHeight());
            scroll.offsetDescendantRectToMyCoords(view, rect);
            int pad = dp(view.getContext(), TrequoTheme.PREMIUM_BLOCK_GAP_DP);
            int visibleBottom = scroll.getScrollY() + scroll.getHeight();
            if (rect.bottom + pad > visibleBottom) {
                int target = Math.max(0, rect.bottom + pad - scroll.getHeight());
                if (TrequoTheme.reduceMotion(view.getContext())) scroll.scrollTo(0, target);
                else scroll.smoothScrollTo(0, target);
            }
        });
    }

    /** Two views side by side with equal width (ex-CompactUi.pair, exact margins). */
    static LinearLayout pair(Context context, View left, View right, int gapDp) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, -2, 1);
        a.setMargins(0, 0, dp(context, gapDp) / 2, 0);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, -2, 1);
        b.setMargins(dp(context, gapDp) / 2, 0, 0, 0);
        row.addView(left, a);
        row.addView(right, b);
        return row;
    }

    // ---- Chalk instrument ported from ChalkUi (deleted in this wave) ----
    // Diagram-layer tokens resolve to the declared skin tokens so the board is
    // an instrument inside the editorial frame, never the app skin.
    static final int CHALK_WHITE = EditorialUi.CREAM;
    static final int CHALK_GOLD_DECISION = EditorialUi.GOLD;

    /** Deterministic wobble for hand-drawn chalk strokes (ex-ChalkUi.jitter, exact). */
    static float chalkJitter(int seed, int index, float amount) {
        int h = (seed * 31 + index * 17) ^ 0x5DEECE66;
        h ^= h >>> 13;
        h *= 0x5DEECE66;
        h ^= h >>> 16;
        return ((h & 0xFFFF) / 65535f - 0.5f) * 2f * amount;
    }

    static Paint chalkPaint(Context c, float strokeDp) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CHALK_WHITE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, strokeDp * c.getResources().getDisplayMetrics().density));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setAlpha(230);
        return p;
    }

    static Paint chalkLinePaint(Context c) {
        Paint p = chalkPaint(c, 1.75f);
        p.setAlpha(140);
        return p;
    }

    static Paint goldChalkPaint(Context c, float strokeDp) {
        Paint p = chalkPaint(c, strokeDp);
        p.setColor(CHALK_GOLD_DECISION);
        p.setAlpha(240);
        return p;
    }

    /** The instrument panel: deep green, chalk hairline border (ex-ChalkUi.pitchPanel, exact). */
    static LinearLayout chalkPitchPanel(Context c) {
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        int p = TrequoTheme.space(c, 3);
        panel.setPadding(p, p, p, p);
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{CHALK_BOARD, CHALK_BOARD_DEEP});
        d.setCornerRadius(dp(c, RADIUS_DP));
        d.setStroke(Math.max(1, Math.round(1 * c.getResources().getDisplayMetrics().density)), HAIRLINE);
        panel.setBackground(d);
        panel.setContentDescription(panel.getContext().getString(R.string.cd_tactical_board_diagram));
        return panel;
    }

    static TextView chalkAnnotation(Context c, String value, float sp) {
        TextView t = EditorialUi.italic(c, value, Math.max(sp, BODY_SP), CHALK_WHITE);
        t.setLineSpacing(0, 1.1f);
        return t;
    }

    static void drawChalkDisc(Canvas cv, float x, float y, float r, int fill, Paint paint) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x66000000);
        cv.drawCircle(x + r * 0.12f, y + r * 0.18f, r * 1.02f, paint);
        paint.setColor(Color.argb(255, Color.red(fill) / 2, Color.green(fill) / 2, Color.blue(fill) / 2));
        cv.drawCircle(x, y, r * 1.12f, paint);
        paint.setColor(fill);
        cv.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(WHITE_35);
        paint.setStrokeWidth(Math.max(1f, r * 0.08f));
        cv.drawCircle(x, y, r * 0.92f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    static void drawChalkYouRing(Canvas cv, float x, float y, float r, Paint paint) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(CHALK_WHITE);
        paint.setStrokeWidth(Math.max(1.5f, r * 0.14f));
        paint.setAlpha(235);
        cv.drawCircle(x, y, r * 1.55f, paint);
        paint.setAlpha(255);
    }

    static void drawChalkArrow(Canvas cv, float x1, float y1, float x2, float y2, Paint paint, float density) {
        float mx = (x1 + x2) / 2f + chalkJitter(7, (int) (x1 + y1), 2.5f * density);
        float my = (y1 + y2) / 2f + chalkJitter(8, (int) (x2 + y2), 2.5f * density);
        android.graphics.Path shaft = new android.graphics.Path();
        shaft.moveTo(x1, y1);
        shaft.quadTo(mx, my, x2, y2);
        cv.drawPath(shaft, paint);
        float angle = (float) Math.atan2(y2 - my, x2 - mx);
        float head = 6 * density;
        cv.drawLine(x2, y2, x2 - head * (float) Math.cos(angle - 0.45f), y2 - head * (float) Math.sin(angle - 0.45f), paint);
        cv.drawLine(x2, y2, x2 - head * (float) Math.cos(angle + 0.45f), y2 - head * (float) Math.sin(angle + 0.45f), paint);
    }

    /** Chalk choice mark on the board (ex-ChalkUi.ChalkMark, exact 26dp geometry). */
    static final class ChalkMark extends View {
        static final int BOX = 0;
        static final int CIRCLE = 1;
        private final int kind;
        private boolean marked;
        private final Paint paint;
        private final Paint gold;
        private final android.graphics.Path drawScratch_box = new android.graphics.Path();
        private final android.graphics.Path drawScratch_tick = new android.graphics.Path();

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        ChalkMark(Context c) { this(c, 0); }

        ChalkMark(Context c, int kind) {
            super(c);
            this.kind = kind;
            paint = chalkPaint(c, 1.8f);
            gold = goldChalkPaint(c, 2.2f);
            setContentDescription(kind == BOX ? getContext().getString(R.string.cd_chalk_tick_box) : getContext().getString(R.string.cd_chalk_choice_circle));
        }

        void setMarked(boolean value) {
            marked = value;
            invalidate();
        }

        boolean isMarked() {
            return marked;
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int s = Math.round(26 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(s, s);
        }

        @Override protected void onDraw(Canvas cv) {
            super.onDraw(cv);
            float d = getResources().getDisplayMetrics().density;
            float pad = 4 * d;
            float w = getWidth() - 2 * pad;
            float h = getHeight() - 2 * pad;
            if (kind == BOX) {
                android.graphics.Path box = drawScratch_box; box.reset();
                box.moveTo(pad + chalkJitter(31, 0, d), pad + h * 0.15f);
                box.lineTo(pad + w * 0.5f, pad + chalkJitter(31, 1, d));
                box.lineTo(pad + w, pad + h * 0.2f + chalkJitter(31, 2, d));
                box.lineTo(pad + w * 0.85f, pad + h + chalkJitter(31, 3, d));
                box.lineTo(pad + w * 0.1f, pad + h * 0.9f);
                box.close();
                cv.drawPath(box, paint);
                if (marked) {
                    android.graphics.Path tick = drawScratch_tick; tick.reset();
                    tick.moveTo(pad + w * 0.2f, pad + h * 0.55f);
                    tick.lineTo(pad + w * 0.42f, pad + h * 0.8f);
                    tick.lineTo(pad + w * 0.85f, pad + h * 0.25f);
                    cv.drawPath(tick, paint);
                }
            } else {
                cv.drawCircle(pad + w / 2f, pad + h / 2f, Math.min(w, h) / 2f, paint);
                if (marked) {
                    gold.setStyle(Paint.Style.FILL);
                    cv.drawCircle(pad + w / 2f, pad + h / 2f, Math.min(w, h) * 0.28f, gold);
                    gold.setStyle(Paint.Style.STROKE);
                }
            }
        }
    }

    // ---- Broadcast pieces ported first (critique F2) ----

    /** Anti-mid-word-break rule (ex-BroadcastUi.safeLabel, exact). */
    // LineBreaker.BREAK_STRATEGY_* are compile-time ints inlined at build;
    // setBreakStrategy itself is API 26 (= minSdk), so no API-29 call exists.
    @android.annotation.SuppressLint("InlinedApi")
    static void safeLabel(TextView t) {
        if (t == null) return;
        t.setSingleLine(false);
        t.setMaxLines(3);
        t.setEllipsize(null);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(true);
        t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);
        t.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
    }

    /** Two-column action grid (ex-BroadcastUi.actionGrid, exact 56dp/5dp geometry). */
    static LinearLayout actionGrid(Context c, List<? extends View> actions) {
        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        if (actions == null) return grid;
        for (int i = 0; i < actions.size(); i += 2) {
            LinearLayout r = new LinearLayout(c);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.TOP);
            for (int j = i; j < Math.min(i + 2, actions.size()); j++) {
                View action = actions.get(j);
                if (action instanceof TextView) safeLabel((TextView) action);
                action.setMinimumHeight(dp(c, TOUCH_DP));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.setMargins(j == i ? 0 : dp(c, 4), dp(c, 4), j == i ? dp(c, 4) : 0, dp(c, 4));
                r.addView(action, lp);
            }
            if (i + 1 >= actions.size()) {
                View spacer = new View(c);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, 1, 1f);
                sp.leftMargin = dp(c, 5);
                r.addView(spacer, sp);
            }
            grid.addView(r);
        }
        return grid;
    }

    /** Clamped bar fraction (ex-BroadcastUi.fraction, exact; pure). */
    static double barFraction(double value, double max) {
        if (max <= 0 || Double.isNaN(value) || Double.isInfinite(value)) return 0;
        return Math.max(0, Math.min(1, value / max));
    }

    /** First complete clause, capped (ex-StudyReaderStage.shortCaption, exact 76/24/32 rules). */
    static String shortCaption(String value) {
        String text = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (text.length() <= 76) return text;
        int clause = -1;
        for (String mark : new String[]{". ", "; ", ": ", " — ", " – "}) {
            int at = text.indexOf(mark);
            if (at >= 24 && at <= 76) clause = Math.max(clause, at);
        }
        if (clause > 0) return text.substring(0, clause + 1).trim();
        int cut = text.lastIndexOf(' ', 75);
        if (cut < 32) cut = 75;
        return text.substring(0, cut).trim() + "…";
    }

    enum DisclosureStyle {
        /** ex-PremiumStage.expandable: label + "  +", 48dp head, tracking .14. */
        PLAIN,
        /** ex-BroadcastUi.expandable: plate radius RADIUS_DP, pad 16/16, "▸  " head. */
        PLATE,
        /** ex-StudyReaderStage.detail: kicker + 19sp headline + 56dp +/−. */
        DETAIL,
        /** ex-FeedStage.disclosure: tracked gold "▸ TITLE", 48dp toggle. */
        FEED
    }

    static final int DISCLOSURE_PLATE_RADIUS_DP = RADIUS_DP; // one radius scale, was 22 (unslop)
    static final int DISCLOSURE_PLATE_FILL = 0xCC1E0F2E;

    // Disclosure bodies live in PremiumDisclosure (god-file split); signatures here unchanged.
    static LinearLayout disclosure(Context c, DisclosureStyle style, String title,
                                   String summary, View detail, boolean expandedInitially,
                                   String tag, Runnable onExpand) {
        return PremiumDisclosure.disclosureView(c, style, title, summary, detail,
                expandedInitially, tag, onExpand);
    }
    static TextView disclosureBodyPlain(Context c, String body) {
        return PremiumDisclosure.disclosureBodyPlain(c, body);
    }
    static TextView disclosureBodyFeed(Context c, String body) {
        return PremiumDisclosure.disclosureBodyFeed(c, body);
    }
    // ---- One data-graphic family (critique F1) ----
    // dataGraphic (statRow) above; dataTile replaces BroadcastUi.tile;
    // dataStatCell/dataTileCell replace EditorialUi.statCard/tile.
    // Exact legacy geometry as named tokens; look unification is later.

    static final int DATA_TILE_RADIUS_DP = 0; // square hairline cell (one-piece grammar; was RADIUS_DP)
    static final float DATA_TILE_VALUE_SP = 24f;

    /** Broadcast data tile (ex-BroadcastUi.tile, exact). */
    static LinearLayout dataTile(Context c, String kicker, String value, String detail, int accent) {
        LinearLayout tile = new LinearLayout(c);
        tile.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(); // solid surface + hairline, no hue gradient (unslop)
        bg.setColor(TrequoTheme.SURFACE);
        bg.setCornerRadius(dp(c, DATA_TILE_RADIUS_DP));
        bg.setStroke(Math.max(1, dp(c, 1)), TrequoTheme.BORDER);
        tile.setBackground(bg);
        tile.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        TextView kick = text(c, sentenceCase(kicker),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_SECONDARY, true);
        kick.setTypeface(TrequoType.monoMedium(c));
        kick.setLetterSpacing(0f);
        kick.setIncludeFontPadding(false);
        tile.addView(kick);
        TextView v = new TextView(c);
        v.setText(value == null ? "" : value);
        v.setTextSize(DATA_TILE_VALUE_SP);
        v.setTextColor(EditorialUi.CREAM);
        v.setTypeface(TrequoType.display(c));
        v.setIncludeFontPadding(false);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(c, 8);
        tile.addView(v, vp);
        if (detail != null && !detail.trim().isEmpty()) {
            TextView d = text(c, detail, 12, TrequoTheme.TEXT_SECONDARY, false);
            // Text budget: a tile detail is a caption, never a
            // paragraph tail running under the dock (cd-320xl).
            d.setMaxLines(2);
            d.setEllipsize(TextUtils.TruncateAt.END);
            d.setLineSpacing(dp(c, 4), 1f);
            LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(-1, -2);
            dp2.topMargin = dp(c, 8);
            tile.addView(d, dp2);
        }
        tile.setContentDescription(kicker + ": " + value
                + (detail == null || detail.isEmpty() ? "" : ". " + detail));
        return tile;
    }

    /**

    /** Editorial stat cell (ex-EditorialUi.statCard, exact). */
    static LinearLayout dataStatCell(Context c, String value, String caption) {
        LinearLayout cell = TrequoUi.card(c, TrequoUi.CardSize.STAT);
        TextView number = EditorialUi.text(c, value, TrequoTheme.PREMIUM_NUMERAL_SP, EditorialUi.CREAM);
        number.setTypeface(EditorialUi.display(c));
        cell.addView(number);
        TextView label = EditorialUi.label(c, caption, EditorialUi.CREAM_MUTED);
        label.setPadding(0, dp(c, 4), 0, 0);
        cell.addView(label);
        return cell;
    }

    /** Editorial tile cell (ex-EditorialUi.tile, exact; SPACE1=4 token kept). */
    static LinearLayout dataTileCell(Context c, String kicker, String title, String detail) {
        LinearLayout box = TrequoUi.card(c, TrequoUi.CardSize.TILE);
        box.addView(EditorialUi.label(c, kicker, 0xB3F3EDF8));
        TextView heading = EditorialUi.text(c, title, TrequoTheme.PREMIUM_TITLE_SP, EditorialUi.CREAM);
        heading.setTypeface(EditorialUi.display(c));
        heading.setPadding(0, dp(c, EditorialUi.SPACE1), 0, dp(c, 4));
        box.addView(heading);
        if (detail != null && !detail.isEmpty()) {
            TextView detailView = EditorialUi.body(c, detail, 13, TrequoTheme.TEXT_SECONDARY);
            detailView.setMaxLines(2);
            detailView.setEllipsize(TextUtils.TruncateAt.END);
            box.addView(detailView);
        }
        return box;
    }

    /** Label without a trailing arrow glyph: the pill already draws
     *  its arrow disc, so "Start lesson \u2192" + disc printed the
     *  arrow twice in every gold CTA (renders-1141 Learn/Create).
     *  Pure; a label that is only an arrow is returned unchanged. */
    static String stripTrailingArrow(String label) {
        if (label == null) return "";
        String t = label.trim();
        if (t.length() > 1 && t.endsWith("\u2192")) {
            return t.substring(0, t.length() - 1).trim();
        }
        return label;
    }

    /**
     * The premium primary action (mockup "Next step" pill), shared by every
     * primary button. Delegates to {@link TrequoButtons}: 56dp editorial
     * pill, lit gold tone shift, ink Hanken semibold tracked label, trailing
     * ink arrow disc that nudges forward once on attach, never looping.
     * The label stays the action's name; the arrow is a drawable, so the
     * button is still one TextView.
     */
    static void decorateGoldAction(android.widget.TextView b) {
        // The disc IS the arrow: a label that also ends in a textual
        // arrow showed both ("Start lesson ->" + disc) in renders.
        if (b.getText() != null) {
            b.setText(stripTrailingArrow(b.getText().toString()));
        }
        TrequoButtons.styleAction(b, TrequoButtons.Kind.PRIMARY,
                TIFO_GOLD, TIFO_INK, TrequoTheme.TEXT, TrequoTheme.BORDER);
    }

    /** Ink disc with a gold arrow; nudge (0..1) slides the arrow a few dp forward. */
    static final class ArrowDisc extends android.graphics.drawable.Drawable {
        float nudge;
        private int disc = TIFO_INK, arrow = TIFO_GOLD;
        void recolor(int discColor, int arrowColor) { disc = discColor; arrow = arrowColor; invalidateSelf(); }
        private final float d;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ArrowDisc(float d) { this.d = d; }
        @Override public int getIntrinsicWidth() { return Math.round(TrequoButtons.ARROW_DISC_DP * d); }
        @Override public int getIntrinsicHeight() { return Math.round(TrequoButtons.ARROW_DISC_DP * d); }
        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            // Flat rectangular CTA (DESIGN-GATE): plain arrow, no disc.
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setColor(disc);
            p.setAlpha(alpha);
            p.setStrokeWidth(2.5f * d);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            float x = cx + nudge * 3 * d;
            c.drawLine(x - 7 * d, cy, x + 7 * d, cy, p);
            c.drawLine(x + 2 * d, cy - 5 * d, x + 7 * d, cy, p);
            c.drawLine(x + 2 * d, cy + 5 * d, x + 7 * d, cy, p);
        }
        private int alpha = 255;
        @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); }

        /** One forward nudge on attach (900ms, once, never an ambient loop). */
        void attachNudge(android.view.View host) {
            host.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
                private android.animation.ValueAnimator anim;
                @Override public void onViewAttachedToWindow(android.view.View v) {
                    if (anim != null) anim.cancel();
                    anim = android.animation.ValueAnimator.ofFloat(0f, 1f, 0f);
                    anim.setDuration(MotionTokens.REVEAL_MS);
                    anim.setRepeatCount(0);
                    anim.addUpdateListener(u -> {
                        nudge = (float) u.getAnimatedValue();
                        invalidateSelf();
                    });
                    anim.start();
                }
                @Override public void onViewDetachedFromWindow(android.view.View v) {
                    if (anim != null) anim.cancel();
                    nudge = 0f;
                }
            });
        }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    // ---- Absorbed PremiumComponentKit builders (P1-08/P2-10):
    // one kit fewer; call sites unchanged in behaviour.

/**
     * Clips to at most {@code maxChars} at a word boundary, with an ellipsis.
     * A single word longer than the budget is returned whole — a label is
     * never cut mid-word.
     */
    static String wordBoundaryClip(String s, int maxChars) {
        if (s == null) return "";
        String t = s.trim();
        if (maxChars <= 0 || t.length() <= maxChars) return t;
        int cut = t.lastIndexOf(' ', maxChars);
        if (cut <= 0) return t;
        return t.substring(0, cut).trim() + "…";
    }

/** Filled segments for a 0..1 share of {@code total}, clamped. */
    static int segmentFilled(float share, int total) {
        if (total <= 0) return 0;
        return Math.max(0, Math.min(total, Math.round(clampShare(share) * total)));
    }

/** Drawer chevron for the open/closed state. */
    static String drawerChevron(boolean open) {
        return open ? "▾" : "▸";
    }

/** Scrim alpha clamped to [0,1]; NaN reads as fully transparent. */
    static float scrimAlpha(float a) {
        if (Float.isNaN(a)) return 0f;
        return Math.max(0f, Math.min(1f, a));
    }

/** Deep broadcast plate: deep fill, gold hairline, 18dp radius. */
    static GradientDrawable plate(Context c) {
        return plate(c, DEEP);
    }

    static GradientDrawable plate(Context c, int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, RADIUS_DP));
        g.setStroke(Math.max(1, dp(c, 1) / 2), HAIRLINE);
        return g;
    }

/** Vertical plate layout — the replacement for generic card containers. */
    static LinearLayout plateLayout(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(plate(c));
        int pad = dp(c, PAGE_PAD_DP);
        box.setPadding(pad, dp(c, BLOCK_GAP_DP), pad, dp(c, BLOCK_GAP_DP));
        return box;
    }

/** The 28×3dp gold lower-third rule. */
    static View goldRule(Context c) {
        View rule = new View(c);
        rule.setBackgroundColor(GOLD);
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        rule.setLayoutParams(new LinearLayout.LayoutParams(
                dp(c, NAV_ACCENT_W_DP), dp(c, NAV_ACCENT_H_DP)));
        return rule;
    }

static View hairlineView(Context c) {
        View rule = new View(c);
        rule.setBackgroundColor(HAIRLINE);
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        rule.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, dp(c, 1) / 2)));
        return rule;
    }

/** Kicker + display headline + gold rule. The component's whole argument. */
    static LinearLayout kickerHeadline(Context c, String kicker, String headline, float headlineSp) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        if (kicker != null && !kicker.isEmpty()) box.addView(kicker(c, kicker));
        TextView h = TrequoUi.text(c, headline == null ? "" : headline, headlineSp,
                TrequoTheme.TEXT, true);
        h.setTypeface(EditorialUi.display(c));
        h.setLineSpacing(0, 0.98f);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(c, 8);
        box.addView(h, hp);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                dp(c, NAV_ACCENT_W_DP), dp(c, NAV_ACCENT_H_DP));
        rp.topMargin = dp(c, 12);
        box.addView(goldRule(c), rp);
        return box;
    }

/** One caption line under a graphic. Longer prose belongs in a drawer. */
    static TextView caption(Context c, String s) {
        TextView t = TrequoUi.text(c, s == null ? "" : s, BODY_SP,
                TrequoTheme.TEXT_SECONDARY, false);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

/** Segment bar: filled gold segments over hairline segments. */
    static LinearLayout segmentBar(Context c, float share, int total) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int filled = segmentFilled(share, total);
        for (int i = 0; i < Math.max(0, total); i++) {
            View seg = new View(c);
            seg.setBackgroundColor(i < filled ? GOLD : HAIRLINE);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(c, 4), 1f);
            if (i > 0) lp.leftMargin = dp(c, 4);
            row.addView(seg, lp);
        }
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return row;
    }

/**
     * Disclosure drawer: tracked label + one-line summary at rest, the full
     * content behind a 56dp tap target. Content stays in the tree (hidden),
     * the content description carries title + summary + state, exactly the
     * contract the old dashboard drawer had.
     */
    static View drawer(Context c, String title, String summary, View content) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("premium-drawer");

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setMinimumHeight(dp(c, TOUCH_DP));
        head.setBackground(TrequoUi.withStates(TrequoUi.fill(c, Color.TRANSPARENT, 0, 0, 0)));
        TextView chevron = TrequoUi.text(c, drawerChevron(false), 18, GOLD, true);
        chevron.setPadding(0, 0, dp(c, 8), 0);
        head.addView(chevron, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView label = kicker(c, title == null ? "" : title);
        copy.addView(label);
        if (summary != null && !summary.isEmpty()) {
            TextView sum = TrequoUi.text(c, summary, BODY_SP,
                    TrequoTheme.TEXT_SECONDARY, false);
            sum.setMaxLines(1);
            sum.setEllipsize(android.text.TextUtils.TruncateAt.END);
            copy.addView(sum);
        }
        head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        box.addView(head);
        box.addView(hairlineView(c));

        if (content != null) {
            content.setTag("premium-drawer-content");
            content.setVisibility(View.GONE);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = dp(c, 12);
            cp.bottomMargin = dp(c, 8);
            box.addView(content, cp);
        }
        String closed = title + ". " + summary + ". Show detail.";
        String open = title + ". " + summary + ". Hide detail.";
        head.setContentDescription(closed);
        TrequoA11y.heading(head);
        head.setOnClickListener(v -> {
            boolean openNow = content != null && content.getVisibility() != View.VISIBLE;
            if (content != null) content.setVisibility(openNow ? View.VISIBLE : View.GONE);
            chevron.setText(drawerChevron(openNow));
            head.setContentDescription(openNow ? open : closed);
        });
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        return box;
    }

/** Prose drawer: the authored text, whole, behind the label. */
    static View proseDrawer(Context c, String title, String prose) {
        TextView body = caption(c, prose);
        body.setTextColor(TrequoTheme.TEXT_SECONDARY);
        return drawer(c, title, wordBoundaryClip(prose, 64), body);
    }

/** Deep-purple photo scrim (real photos only, existing pipeline). */
    static GradientDrawable photoScrim(float top, float bottom) {
        int deep = DEEP;
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                withAlpha(deep, scrimAlpha(top)),
                withAlpha(deep, scrimAlpha((top + bottom) / 2f)),
                withAlpha(deep, scrimAlpha(bottom))});
    }
}
