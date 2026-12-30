package com.pitchcraft.coach;

import android.content.Context;

/**
 * Alias layer over {@link PremiumUi}/{@link CraftGate} (refactor slice 2 wave 1,
 * 13 Dec 2026): this class declares no colour or type value of its own — every
 * constant below aliases the single authority at its exact pre-refactor value.
 * Motion tokens and accent state remain here. Original doc:
 * Central design tokens for the Trequo dark theme — "Royal Purple" (4 Dec 2026, owner direction:
 * whole app goes editorial magazine + Football Manager style, dark purple with soft gold).
 * Surfaces, text, semantic and tactical colours are fixed. Only {@link #accent()} changes with the
 * user's palette. The pitch stays green and tactical colours are unchanged: the pitch is the one
 * green surface in a purple app, like Football Manager.
 *
 * <p>DARK VIOLET (15 Dec 2026, owner direction, supersedes the same-day Coach's Notebook paper
 * direction) is the app theme: a deep-violet page {@code #201438}, lavender-white text
 * {@code #F3EDF8}, muted lavender {@code #9C8BB5} and a violet accent {@code #B896FF} (still
 * named GOLD for its call sites). The magazine doctrine is unchanged; the page is dark again.
 * The pitch and the chalk instrument keep their dark green surfaces — text on them goes through
 * {@link #PITCH_TEXT} and {@link #PITCH_MARK}. Accent palettes are bright on the violet page.
 * (Nov 26 2026, Instinct: values equalled the colours the app already used, so adopting a token
 * changed nothing visible until the user picked another accent.)
 */
final class TrequoTheme {
    static final String ACCENT_KEY = "appearance.accent.v1";

    // Surfaces — dark violet (15 Dec 2026)
    static final int BG = PremiumUi.GROUND;
    static final int SURFACE = PremiumUi.SURFACE;
    static final int SURFACE_RAISED = PremiumUi.RAISED;
    static final int BORDER = PremiumUi.HAIRLINE;
    /** Royal Purple (4 Dec 2026). Same roles the screens used as literals: card gradient end, input fill and input border. */
    static final int SURFACE_DEEP = PremiumUi.DEEP;
    static final int FIELD_FILL = PremiumUi.FIELD_FILL;
    static final int FIELD_BORDER = PremiumUi.FIELD_BORDER;

    // Text — lavender-white on violet (15 Dec 2026)
    static final int TEXT = PremiumUi.TEXT;
    static final int TEXT_SECONDARY = PremiumUi.TEXT_SECONDARY;
    static final int TEXT_MUTED = PremiumUi.TEXT_MUTED;

    // Semantic: never recoloured by an accent
    static final int SUCCESS = PremiumUi.SUCCESS;
    static final int WARNING = PremiumUi.WARNING;
    static final int ERROR = PremiumUi.ERROR;
    static final int INFO = PremiumUi.INFO;
    // Tints for answer feedback surfaces (values from the quiz buttons: rgb 13,52,36 / 54,18,26 / 255,130,148)
    static final int SUCCESS_TINT = PremiumUi.SUCCESS_TINT;
    static final int ERROR_TINT = PremiumUi.ERROR_TINT;
    static final int ERROR_TEXT = PremiumUi.ERROR_TEXT;

    // Tactical: fixed meaning on the pitch, never recoloured by an accent (values from PitchBoardView)
    static final int TEAM_HOME = PremiumUi.TEAM_HOME;
    static final int TEAM_OPPONENT = PremiumUi.TEAM_OPPONENT;
    /** Neutral (joker) players in drills: a tactical colour, never recoloured by an accent. */
    static final int TEAM_NEUTRAL = PremiumUi.TEAM_NEUTRAL;
    /** Third team in three-team lesson scenes (violet, distinct from lime, pink, neutral amber and the pass cyan): tactical, never recoloured by an accent. */
    static final int TEAM_THIRD = PremiumUi.TEAM_THIRD;
    static final int BALL = PremiumUi.BALL;
    static final int PASS = PremiumUi.PASS;
    static final int RUN = PremiumUi.RUN;
    static final int DEFENCE = PremiumUi.DEFENCE;
    static final int ZONE = PremiumUi.ZONE;
    // Dedicated tactical meanings. They equal today's status values on purpose, but are separate
    // tokens so a status or accessibility change can never alter what a board marking means.
    static final int TACTICAL_DANGER = PremiumUi.TACTICAL_DANGER;
    static final int PITCH_DARK_3 = PremiumUi.PITCH_DARK_3;
    static final int TACTICAL_SPACE = PremiumUi.TACTICAL_SPACE;
    static final int TACTICAL_ROTATE = PremiumUi.TACTICAL_ROTATE;
    static final int TACTICAL_CONE = PremiumUi.TACTICAL_CONE;
    static final int TACTICAL_OPPORTUNITY = PremiumUi.TACTICAL_OPPORTUNITY;

    // Diagram tokens (three-language diagram system, SPEC-2026-12-05.md §1.1, 5 Dec 2026).
    // DIAGRAM_BOARD is defined with the Coach's Notebook diagram block below (Piece A, PR #25).
    /** The one gold: signal, best values, primary marks. Unified diagram gold (§1.1); equals EditorialUi.GOLD. */
    static final int DIAGRAM_GOLD = PremiumUi.DIAGRAM_GOLD;

    // Pitch surface (fixed, never accent): gradient stops, surround, stripes, markings
    static final int PITCH_A = PremiumUi.PITCH_A;
    // Light text and gold marks on the dark pitch/chalk surfaces (Coach's Notebook, 15 Dec 2026):
    // the paper page re-themed, the pitch did not, so on-pitch text and marks have their own
    // light tokens. Never use TEXT/MUTED/GOLD for anything drawn on green.
    static final int PITCH_TEXT = PremiumUi.PITCH_TEXT;
    static final int PITCH_MARK = PremiumUi.PITCH_MARK;
    static final int PITCH_B = PremiumUi.PITCH_B;
    static final int PITCH_C = PremiumUi.PITCH_C;
    static final int PITCH_SURROUND = PremiumUi.PITCH_SURROUND;
    static final int PITCH_STRIPE = PremiumUi.PITCH_STRIPE;
    static final int PITCH_LINE = PremiumUi.PITCH_LINE;
    static final int PITCH_SPOT = PremiumUi.PITCH_SPOT;
    static final int PITCH_GOAL = PremiumUi.PITCH_GOAL;

    // Named copies of previously inline values (value unchanged, role named). Not accent-driven.
    static final int MARKER_LOCKED = PremiumUi.MARKER_LOCKED;
    static final int FEATURE_LIME = PremiumUi.FEATURE_LIME;
    static final int FEATURE_LAVENDER = PremiumUi.FEATURE_LAVENDER;
    static final int FEATURE_TEAL = PremiumUi.FEATURE_TEAL;
    static final int FEATURE_ROSE = PremiumUi.FEATURE_ROSE;
    static final int FEATURE_BLUE = PremiumUi.FEATURE_BLUE;
    static final int FEATURE_SKY = PremiumUi.FEATURE_SKY;
    static final int NAV_ACTIVE_FILL = PremiumUi.NAV_ACTIVE_FILL;
    static final int CALLOUT_FILL = PremiumUi.CALLOUT_FILL;
    static final int CALLOUT_BORDER = PremiumUi.CALLOUT_BORDER;
    static final int ICON_STROKE_DARK = PremiumUi.ICON_STROKE_DARK;
    // R9 closure E: featured plates are premium purple (was teal-dark, off-identity).
    static final int FEATURED_A = PremiumUi.FEATURED_A;
    static final int FEATURED_B = PremiumUi.FEATURED_B;
    static final int FEATURED_C = PremiumUi.FEATURED_C;
    static final int FEATURED_BORDER = PremiumUi.FEATURED_BORDER;
    static final int SEVERITY_HIGH = PremiumUi.SEVERITY_HIGH;
    static final int SEVERITY_MED = PremiumUi.SEVERITY_MED;
    static final int TEXT_MUTED_COOL = PremiumUi.TEXT_MUTED_COOL;
    static final int OVERLAY_WHITE_16 = PremiumUi.OVERLAY_WHITE_16;
    // R9 closure E: article surfaces sit on the same purple ground, gold status.
    static final int ARTICLE_BG = PremiumUi.ARTICLE_BG;
    static final int ARTICLE_META = PremiumUi.ARTICLE_META;
    static final int ARTICLE_SNIPPET = PremiumUi.ARTICLE_SNIPPET;
    static final int ARTICLE_STATUS = PremiumUi.ARTICLE_STATUS;

    // Diagram tokens — three-language diagram system (5 Dec 2026, spec §1).
    // DIAGRAM_* is the paper figure panel: a light plate drawn with the ink pair
    // (CREAM/MUTED). The chalkboard is the other language — ChalkDiagram binds the dark
    // instrument pair (INSTRUMENT_BOARD / INSTRUMENT_CHALK / INSTRUMENT_CHALK_MUTED), which
    // is the surface chalk lines are actually drawn on; the two families are not
    // interchangeable. EditorialUi re-exports GOLD/CREAM/CREAM_MUTED for its paper surfaces.
    // Contrast (WCAG, recomputed 15 Dec 2026 against the Coach's Notebook palette): ink on
    // DIAGRAM_BOARD 15.56:1; instrument chalk on the instrument board 13.24:1 and on the
    // green pitch 8.04:1 (AAA); instrument muted 9.20:1 on the board, 5.59:1 on the pitch
    // (AA); mark gold on the pitch 5.31:1 (AA). Mark gold on paper is 1.71:1, so gold never
    // carries text on a light plate — the accent does that.
    static final int DIAGRAM_GROUND = PremiumUi.DIAGRAM_GROUND;
    static final int DIAGRAM_SURFACE = PremiumUi.DIAGRAM_SURFACE;
    static final int DIAGRAM_SURFACE_RAISED = PremiumUi.DIAGRAM_SURFACE_RAISED;
    static final int DIAGRAM_SURFACE_DEEP = PremiumUi.DIAGRAM_SURFACE_DEEP;
    static final int DIAGRAM_BORDER = PremiumUi.DIAGRAM_BORDER;
    static final int DIAGRAM_TEXT = PremiumUi.DIAGRAM_TEXT;
    static final int DIAGRAM_TEXT_SECONDARY = PremiumUi.DIAGRAM_TEXT_SECONDARY;
    static final int DIAGRAM_TEXT_MUTED = PremiumUi.DIAGRAM_TEXT_MUTED;
    static final int DIAGRAM_ON_GOLD = PremiumUi.DIAGRAM_ON_GOLD;
    /** Flat plate behind any diagram that is not itself a green pitch (mockup direction;
     * spec §7 Q3 — value to be confirmed against the mockup artifact, one line if it moves). */
    static final int DIAGRAM_BOARD = PremiumUi.DIAGRAM_BOARD;
    /** Purple diagram frame mount around the pitch (spec §1.2): SURFACE_RAISED + BORDER hairline. */
    static final int DIAGRAM_FRAME_MOUNT_DP = PremiumUi.DIAGRAM_FRAME_MOUNT_DP;

    private static volatile AccentPalette current = AccentPalette.ALL[0];

    private TrequoTheme() {
    }

    static AccentPalette palette() {
        return current;
    }

    static int accent() {
        return current.accent;
    }

    static int onAccent() {
        return current.onAccent;
    }

    static int accentDim() {
        return current.dim(BG);
    }

    /** Read the saved palette once at startup. Unknown or missing ids fall back to the default. */
    static void load(KeyValueStore store) {
        current = AccentPalette.byId(store.get(ACCENT_KEY, AccentPalette.DEFAULT_ID));
    }

    /** Persist and apply a palette immediately. Callers re-render to show it. */
    static void setAccent(KeyValueStore store, String id) {
        current = AccentPalette.byId(id);
        store.put(ACCENT_KEY, current.id);
    }

    static void resetAccent(KeyValueStore store) {
        setAccent(store, AccentPalette.DEFAULT_ID);
    }

    /**
     * Resolve Android's built-in widget accent from Trequo's existing additive preference.
     * Call before super.onCreate(); call again after a selection and before rebuilding the screen
     * so native CheckBox, RadioButton, SeekBar and ProgressBar widgets use the selected palette.
     */
    static int accentThemeResource(String id) {
        switch (AccentPalette.byId(id).id) {
            case "royal_gold": return R.style.AppTheme;
            case "acid_lime": return R.style.AppTheme_AcidLime;
            case "pitch_green": return R.style.AppTheme_PitchGreen;
            case "ice_blue": return R.style.AppTheme_IceBlue;
            case "amber": return R.style.AppTheme_Amber;
            case "violet": return R.style.AppTheme_Violet;
            case "teal": return R.style.AppTheme_Teal;
            case "rose": return R.style.AppTheme_Rose;
            default: return R.style.AppTheme;
        }
    }

    static void applyAccentTheme(android.app.Activity activity) {
        if (activity == null) return;
        // Hardened read: a mistyped accent value in an edited backup used to throw
        // ClassCastException here and crash every launch. PitchCraftStore.get() drops the
        // mistyped key and returns the default instead (F2, deep bug scan Dec 2026).
        String id = new PitchCraftStore(activity).get(ACCENT_KEY, AccentPalette.DEFAULT_ID);
        activity.setTheme(accentThemeResource(id));
    }

    // ---- Premium scale (R4 PremiumUi tokens, mirrored here so the foundation
    // kits need no PremiumUi dependency; values MUST stay equal to PremiumUi) ----
    static final int PREMIUM_GOLD = PremiumUi.GOLD;
    static final int PREMIUM_GROUND = PremiumUi.GROUND;
    static final int PREMIUM_DEEP = PremiumUi.DEEP;
    static final int PREMIUM_RAISED = PremiumUi.RAISED;
    static final int PREMIUM_HAIRLINE = PremiumUi.HAIRLINE;
    static final float PREMIUM_DISPLAY_SP = PremiumUi.DISPLAY_SP;
    static final float PREMIUM_HEADLINE_SP = PremiumUi.HEADLINE_SP;
    static final float PREMIUM_NUMERAL_SP = PremiumUi.NUMERAL_SP;
    static final float PREMIUM_TITLE_SP = PremiumUi.TITLE_SP;
    static final float PREMIUM_BODY_SP = PremiumUi.BODY_SP;
    static final float PREMIUM_LABEL_SP = PremiumUi.LABEL_SP;
    static final float PREMIUM_LABEL_TRACKING = PremiumUi.LABEL_TRACKING;
    static final int PREMIUM_PAGE_PAD_DP = PremiumUi.PAGE_PAD_DP;
    static final int PREMIUM_SECTION_GAP_DP = PremiumUi.SECTION_GAP_DP;
    static final int PREMIUM_BLOCK_GAP_DP = PremiumUi.BLOCK_GAP_DP;
    static final int PREMIUM_MOUNT_PAD_DP = PremiumUi.MOUNT_PAD_DP;
    static final int PREMIUM_RADIUS_DP = PremiumUi.RADIUS_DP;
    static final int PREMIUM_RADIUS_SMALL_DP = PremiumUi.RADIUS_SMALL_DP;
    static final int PREMIUM_TOUCH_DP = PremiumUi.TOUCH_DP;
    static final int PREMIUM_NAV_HEIGHT_DP = PremiumUi.NAV_HEIGHT_DP;
    static final int PREMIUM_NAV_GLYPH_DP = PremiumUi.NAV_GLYPH_DP;

    // Type scale in sp (spec 06). Roles, not per-screen sizes; migrate screens to these as they are touched.
    static final float TEXT_DISPLAY = TrequoTokens.TEXT_DISPLAY;
    static final float TEXT_TITLE = TrequoTokens.TEXT_TITLE;
    static final float TEXT_HEADING = TrequoTokens.TEXT_HEADING;
    static final float TEXT_BODY = TrequoTokens.TEXT_BODY;
    /** Control labels (buttons, pills, segmented tabs). One step above body so a filled button reads as an action, not a sentence. */
    static final float TEXT_CONTROL = TrequoTokens.TEXT_CONTROL;
    static final float TEXT_CAPTION = TrequoTokens.TEXT_CAPTION;
    /** Small uppercase section labels. Keep uppercase to labels only. */
    static final float TEXT_LABEL = TrequoTokens.TEXT_LABEL;

    // Spacing and radius scale in dp: step 1..8
    private static final int[] SPACE = {0, 4, 8, 12, 16, 24, 32, 40, 48};
    private static final int[] RADIUS = {0, 4, 4, 4, 4, 4, 4}; // flat grammar, no pills

    static int space(Context context, int step) {
        return Math.round(SPACE[Math.max(0, Math.min(step, SPACE.length - 1))] * context.getResources().getDisplayMetrics().density);
    }

    /** One radius grammar (owner 2026-12-28): flat plates cap at
     *  4dp, pills are dead. Any legacy radius (incl. 999) snaps to
     *  0..4 so no caller can reintroduce a pill/rounded card. */
    static int snapRadiusDp(int dp) {
        return Math.max(0, Math.min(4, dp));
    }

    static int radius(Context context, int step) {
        return Math.round(RADIUS[Math.max(0, Math.min(step, RADIUS.length - 1))] * context.getResources().getDisplayMetrics().density);
    }

    /**
     * Motion tokens — ONE language (audit fix, 12 Dec 2026, Area 4 gap 4). Every UI
     * move duration lives in the FEAT-18 vocabulary below (150–250 ms). The older
     * 280 ms tokens (MOTION_PAGE_MS, MOTION_CARD_MS) sat outside that vocabulary, so
     * they are now aliases of the named move they always were — a page change IS
     * "Turn the page", a card entrance IS "Enter" — not separate durations. No UI
     * animator may hard-code a duration outside 150–250 ms; add a named move here
     * instead. Two deliberate non-UI exceptions, neither of them a UI move:
     * MOTION_TACTICAL_MS is content time (user-controlled phase playback, like
     * video), and MOTION_STAGGER_MS is a start delay between Enter moves, not a
     * duration — each card still moves for exactly MOTION_MOVE_ENTER_MS.
     */
    /** Small UI interactions (press feedback): inside the 150–250 ms vocabulary. */
    static final long MOTION_SMALL_MS = 140;
    /** Press-down feedback (Emil: 100–160 ms, scale 0.97). Down is fast, release settles — asymmetric. */
    static final long MOTION_PRESS_DOWN_MS = 100;
    static final long MOTION_PRESS_UP_MS = 160;
    /** Sheet/drawer entrance: documented >300 ms exception class (modals/drawers 200–500 ms). */
    static final long MOTION_SHEET_MS = 380;
    /** Banner (toast-class) entrance on the drawer curve; exit faster than entrance. */
    static final long MOTION_BANNER_ENTER_MS = 220;
    static final long MOTION_BANNER_EXIT_MS = 180;
    /** Active-destination accent settle in the quiet navigation: movement that marks a change, not decoration. */
    static final long MOTION_NAV_MS = 180;
    /** Moving part of one tactical phase change: spec 20 range 400-900 ms. Playback is user controlled (play, pause, speed) — content time, not a UI move. */
    static final long MOTION_TACTICAL_MS = 875;
    /** Start delay between successive Enter moves in a staggered entrance. A delay, not a duration. */
    static final long MOTION_STAGGER_MS = 40;

    /**
     * Motion vocabulary (transform lane 3, FEAT-18, 11 Dec 2026): exactly five named moves,
     * each 150–250 ms, all on the one easing curve in {@link SessionMotion#ease(float)}.
     * Nothing else in the app moves. Every move is skipped — not shortened — when
     * {@link #reduceMotion(Context)} is on; the end state is shown at once instead.
     * <ul>
     *   <li>Enter — a view arrives: fade + 8 dp rise. The first thing a screen shows.</li>
     *   <li>Turn the page — one view's content changes (study mode, board layer): a short fade.</li>
     *   <li>Draw the play — the pitch is drawn in sequence, one step at a time: a phase
     *       blend on the board, one revealed event on the simulator pitch, one chart
     *       stroke on an editorial graphic. Sequenced drawing teaches causality.</li>
     *   <li>Reveal the verdict — a reading or verdict appears after the picture it judges,
     *       paced so the eye cannot skip to "right/wrong" first.</li>
     *   <li>Count once — figures count up exactly once per render, never on every repaint.</li>
     * </ul>
     */
    static final long MOTION_MOVE_ENTER_MS = 220;
    static final long MOTION_MOVE_PAGE_MS = 220;
    static final long MOTION_MOVE_DRAW_MS = 250;
    static final long MOTION_MOVE_VERDICT_MS = 250;
    static final long MOTION_MOVE_COUNT_MS = 250;
    /** Legacy name, re-tokened 12 Dec 2026: a page change is the "Turn the page" move (was 280 ms). */
    static final long MOTION_PAGE_MS = MOTION_MOVE_PAGE_MS;
    /** Legacy name, re-tokened 12 Dec 2026: the signature card entrance is the "Enter" move (was 280 ms). */
    static final long MOTION_CARD_MS = MOTION_MOVE_ENTER_MS;

    /**
     * Press feedback that never consumes the touch (taste lane, Emil rules):
     * scale 0.97 + slight alpha dip so the interface feels like it heard the
     * finger — alpha alone read as a flicker. Down 100 ms, release 160 ms
     * (asymmetric), strong ease-out, interruptible: ViewPropertyAnimator
     * retargets from the current scale if the finger lifts mid-press.
     * Reduced motion keeps the opacity cue and drops the movement
     * (gentler, not zero).
     */
    // Listener never consumes (returns false): the View's own performClick path stays intact,
    // so calling performClick here would double-fire every click.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    static void pressFeedback(final android.view.View view) {
        final float[] base = {1f, 1f};
        view.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) return false;
            int action = event.getActionMasked();
            boolean reduced = reduceMotion(v.getContext());
            if (action == android.view.MotionEvent.ACTION_DOWN) {
                base[0] = v.getScaleX(); base[1] = v.getAlpha();
                float widthDp = v.getWidth() / v.getResources().getDisplayMetrics().density;
                float dip = widthDp > 0 ? Math.max(0.01f, Math.min(0.04f, 8f / widthDp)) : 0.03f;
                v.animate().cancel();
                if (reduced) {
                    v.animate().alpha(base[1] * 0.85f).setDuration(MOTION_PRESS_DOWN_MS)
                            .setInterpolator(SessionMotion.interpolator()).start();
                } else {
                    v.animate().scaleX(base[0] * (1f - dip)).scaleY(base[0] * (1f - dip))
                            .alpha(base[1] * 0.96f)
                            .setDuration(MOTION_PRESS_DOWN_MS)
                            .setInterpolator(SessionMotion.interpolator()).start();
                }
            } else if (action == android.view.MotionEvent.ACTION_UP
                    || action == android.view.MotionEvent.ACTION_CANCEL
                    || action == android.view.MotionEvent.ACTION_POINTER_UP
                    || (action == android.view.MotionEvent.ACTION_MOVE
                        && (event.getX() < 0 || event.getY() < 0
                            || event.getX() > v.getWidth() || event.getY() > v.getHeight()))) {
                v.animate().cancel();
                // Release lands with a spring breath (overshoot is a
                // fraction of the tiny dip, so it reads as glass
                // settling, never a bounce); down stays strong ease-out.
                v.animate().scaleX(base[0]).scaleY(base[0]).alpha(base[1])
                        .setDuration(MOTION_PRESS_UP_MS)
                        .setInterpolator(MotionTokens.SPRING_SETTLE).start();
            }
            return false;
        });
    }

    /**
     * True when EITHER system animation scale is 0 (reduce motion; A11Y-4, applied
     * to this branch 12 Dec 2026). Users can zero the transition scale while leaving
     * the animator scale at 1 (and vice versa) in developer options / accessibility
     * settings, so reading only ANIMATOR_DURATION_SCALE missed half the signal.
     * Decorative motion must then be skipped, not just shortened.
     */
    static boolean reduceMotion(Context context) {
        // Owner decision, 16 Dec 2026: the system reduced-motion setting is ignored. The pure rule
        // below stays for its unit test and for any future opt-in switch.
        return false;
    }

    /** Pure rule behind {@link #reduceMotion(Context)}: either scale at 0 means motion off. Unit-tested. */
    static boolean reduceMotionScales(float animatorScale, float transitionScale) {
        return animatorScale <= 0f || transitionScale <= 0f;
    }

    /** Adds press feedback to every tappable view under root (buttons, cards, rows). Skips text inputs, sliders and lists, which own their touches. */
    static void applyPressFeedback(android.view.View root) {
        if (root == null) return;
        boolean skip = root instanceof android.widget.EditText || root instanceof android.widget.AbsSeekBar
                || root instanceof android.widget.AdapterView || root instanceof android.widget.ScrollView;
        if (!skip && root.hasOnClickListeners()) pressFeedback(root);
        if (root instanceof android.view.ViewGroup && !(root instanceof android.widget.AdapterView)) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) applyPressFeedback(g.getChildAt(i));
        }
    }

    /** Opens a screen with one short fade (same 150 ms token as press feedback). With reduce motion there is no transition at all. */
    static void startScreen(Context from, android.content.Intent intent) {
        from.startActivity(intent);
        if (from instanceof android.app.Activity) {
            android.app.Activity a = (android.app.Activity) from;
            if (reduceMotion(a)) a.overridePendingTransition(0, 0);
            else a.overridePendingTransition(R.anim.trequo_enter, R.anim.trequo_exit);
        }
    }

    /** Opens a screen that belongs to the system (settings, another app): there is no Trequo enter/leave to match, so no override. */
    static void startExternal(Context from, android.content.Intent intent) {
        from.startActivity(intent);
    }

    /** Closes a screen with the same short fade it opened with, so leaving matches entering. No transition under reduce motion. */
    static void finishScreen(android.app.Activity activity) {
        activity.finish();
        if (reduceMotion(activity)) activity.overridePendingTransition(0, 0);
        else activity.overridePendingTransition(R.anim.trequo_enter, R.anim.trequo_exit);
    }
}
