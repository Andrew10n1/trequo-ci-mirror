package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;


/**
 * Create hub as one exhibit room (whole-family redesign 2026-12-30,
 * owner: redesign phase, no polish): framed board artwork fills the first
 * viewport, then the tools continue below the fold as a numbered plaque
 * index in the same room -- no bento grid, no photo/flat tiles, no second
 * genre under the exhibit shell.
 * Dark system (VIDEO-CHECK 2026-12-21, gap 7): every tile sits on graphite; a tool's colour
 * survives only as ink, art tint, hairline and the arrow badge — never as a full bright fill
 * (the D-Jugend tile was solid orange, Game Model solid purple, the one screen breaking the
 * dark premium system). Every tile is one tap to its tool and carries a spoken label. Counts
 * shown are the coach's own saved data, never placeholders.
 *
 * Premium restraint (26 Dec 2026, after Home/Analyse/Learn/Coach K/
 * dock): the board is the one hero and gold the one accent (home
 * discs, run arrows, primary pill); labels are quiet mono
 * sentence-case muted, the peek is a hairline row not a second card,
 * photo tiles keep their saturation (light desat, no violet wash)
 * and flat tiles wear a hairline rim. Geometry, routes, copy and
 * spoken labels unchanged.
 */
final class CreateBentoView {
    interface Go { void to(String page); }

    private final MainActivity a;
    private final Go go;

    // First-frame fit (run-867 rd-new-create, 411x891dp): nominal tile
    // rows 176+190+190+140 put the New drill / Coach K subtitles at
    // ~828dp and the primary "Start a session" top at ~858dp, both
    // behind the floating dock (clear top 891-92=799dp) -- the one
    // primary action was invisible in the first frame. Tile rows now
    // shrink proportionally so head + rows + gaps + primary + caption
    // end above the dock; tall viewports keep the nominal rows, very
    // short ones stop at MIN_SCALE and scroll (copy never crushed).
    // Heights are pre-font-scale dp: scaledPx still grows them at
    // large font scales, where the page scrolls as before.
    // Below-hero density slice (2026-12-25): grid rows were 190/190/140
    // of mostly empty graphite under sparse copy; 168/168/124 keeps
    // kicker+title+sub (~80dp) with air and brings Coach K/New drill
    // into the second viewport. First viewport geometry untouched.
    static final int[] TILE_NOMINAL_DP = {176, 168, 168, 124};
    /** Plaque index below the fold: one numbered hairline row per tool. */
    static final int PLAQUE_COUNT = 6;
    /** Hub rooms (iteration 14): tools, plan/problem, reference/week. */
    static final int ROOM_COUNT = 3;
    static final int PLAQUE_ROW_DP = 72;
    /** Catalogue painting in every index row (iteration 18):
     *  84x56dp framed work beside its wall label. Height stays
     *  under the text column, so hero/peek geometry is unchanged
     *  at 411/320/XL and DE copy wraps whole beside it. */
    static final int CATALOGUE_W_DP = 84;
    static final int CATALOGUE_H_DP = 56;
    /** Pure: plaque rows never shrink under the 48dp touch floor. */
    static int plaqueRowDp(float fontScale) {
        return Math.max(48, Math.round(PLAQUE_ROW_DP * Math.max(1f, fontScale)));
    }
    static final int HEAD_RESERVE_DP = 124;      // measured: board top
    static final int ROW_GAPS_DP = 8 + 8 + 12 + 8;
    static final int PRIMARY_RESERVE_DP = 94;    // button + caption + margins
    static final float MIN_TILE_SCALE = 0.70f;

    /** Pure: tile row heights (dp) that fit the first frame above the dock. */
    static int[] tileHeightsDp(int viewportDp, int topInsetDp) {
        int nominal = 0;
        for (int h : TILE_NOMINAL_DP) nominal += h;
        int available = viewportDp - HeroState.dockClearDp()
                - HEAD_RESERVE_DP - Math.max(0, topInsetDp)
                - ROW_GAPS_DP - PRIMARY_RESERVE_DP;
        float scale = Math.min(1f, Math.max(MIN_TILE_SCALE,
                available / (float) nominal));
        int[] out = new int[TILE_NOMINAL_DP.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = (int) (TILE_NOMINAL_DP[i] * scale); // floor: rounding up overflows the fit by 1dp at 891
        }
        return out;
    }

    /** First-viewport composition (layout fix 5, Create 5/10): head +
     *  board hero + one pill + labelled peek end whole above the dock;
     *  the tool grid lives below the fold. Hero takes what remains,
     *  clamped so short viewports scroll instead of crushing copy. Pure. */
    static final int PRIMARY_PILL_DP = 56;
    static int heroHeightDp(int viewportDp, int topInsetDp) {
        return heroHeightDp(viewportDp, topInsetDp, 1f);
    }

    /**
     * Pure: hero height at a font scale, from the actual layout
     * below it (proof matrix 2026-12-29, create 411/XL): hero
     * margin 16 + primary 56 (fixed height at every font scale)
     * + margin 16 + peek (PEEK_DP scaled) + section margin 40.
     * The old reserve modelled a font-grown pill, a grown head
     * and the retired floating-dock reserve, so the hero shrank
     * to its floor at XL and the photo-thumb row peeked sliced
     * under the dock (93dp of thumb at XL, 15dp at 411). Now
     * the hero takes exactly what remains so the thumb row
     * starts below the dock band top (24dp air absorbs
     *  the hero margin being raw px, not dp, in build()) -- whole on scroll,
     * never sliced -- and the peek label ends whole above it.
     * Short viewports stop at the floor and scroll.
     */
    /** Rooms head ("Three rooms" + itinerary + guided line) as a
     *  serif plaque head, not a 92dp scaled peek void: the old peek
     *  left a bold-sans label over empty room and sliced plaque
     *  row 01 under the dock. Iteration 14 adds the itinerary line,
     *  so the reserve grows 56 -> 76 and the hero yields it. Pure. */
    // Iteration 15 (unit-512 R4): reserve is the measured head
    // (rule + paddings + serif title + itinerary + guided line
    // ~= 140dp at 1f), not the 76dp the copy outgrew -- the
    // under-reserve is what sliced plaque row 01 under the dock
    // at 411 (2760px > dockTop 2469px). Hero yields the truth.
    static final int INDEX_HEAD_DP = 140;
    static int indexHeadDp(float fontScale) {
        float fs = Math.min(1.5f, Math.max(1f, fontScale));
        return Math.round(INDEX_HEAD_DP * fs);
    }

    /** First plaque row peeks whole above the dock (Learn Build.
     *  grammar); reserve caps at 1.3x so XL keeps a hero and the
     *  row grows by scrolling instead of crushing the artwork. */
    static int indexPeekDp(float fontScale) {
        // Measured row: 72dp floor + rule + line paddings the
        // floor does not cover (~88dp at 1f, unit-512 R4).
        return plaqueRowDp(Math.min(1.3f, fontScale)) + 16;
    }

    /** Pure: headline never clips at 320dp / XL / DE ("Erstellen."
     *  at 64sp overflows a 320dp room); the framed board, not the
     *  type size, is the hero. */
    static int headlineSp(int screenWidthDp, float fontScale) {
        if (screenWidthDp > 0 && screenWidthDp < 360) return 44;
        if (fontScale > 1.3f) return 48;
        return 64;
    }

    /** Pure: wall-label reserve under the framed painting
     *  (iteration 17): serif title + board line + sub + pads,
     *  scaled with the type it holds (cap 1.5x, the hero floor
     *  scrolls past that) and a wrap allowance at 320dp where
     *  the German sub takes a second line. */
    static int heroCopyReserveDp(int screenWidthDp, float fontScale) {
        float fs = Math.min(1.5f, Math.max(1f, fontScale));
        int title = Math.round(headlineSp(screenWidthDp, fontScale)
                * 0.95f * fs);
        int lines = Math.round((20 + 4 + 18) * fs);
        return title + lines + 18 + 11 + (screenWidthDp > 0
                && screenWidthDp < 360 ? 20 : 0);
    }

    /** Pure: framed-painting height (iteration 17, hero-void
     *  fix). The old frame was heroTotal-268 capped at 240: at
     *  411x891 a 199dp photo strip inside a 467dp hero, and
     *  when the photo asset is a stub/missing MockUi.Photo
     *  draws ground colour only -- the mirror frames showed a
     *  framed void. The painting now takes everything the
     *  kicker band (64) and the wall label do not, so the
     *  artwork, not empty wall, is the hero plane. Floor
     *  112 keeps a painting at XL/short viewports (the page
     *  scrolls; copy is never crushed into the frame). */
    static int frameHeightDp(int heroTotalDp, int topInsetDp,
                             int screenWidthDp, float fontScale) {
        int frame = heroTotalDp - Math.max(0, topInsetDp) - 64
                - heroCopyReserveDp(screenWidthDp, fontScale) - 16;
        return Math.max(112, Math.min(300, frame));
    }

    static int belowHeroDp(float fontScale) {
        return TrequoTokens.SPACE_ROW_DP + PRIMARY_PILL_DP
                + TrequoTokens.SPACE_ROW_DP
                + indexHeadDp(fontScale)
                + TrequoTokens.SPACE_SECTION_DP
                + indexPeekDp(fontScale);
    }

    static int heroHeightDp(int viewportDp, int topInsetDp, float fontScale) {
        // No +24 fudge (iteration 15): it targeted the plaque
        // end 24dp inside the dock band. Model total now ends
        // flush at the dock top (891 -> 823 = 891 - NAV_PILL).
        int heroDp = viewportDp - TrequoTokens.NAV_PILL_DP
                - belowHeroDp(fontScale);
        return Math.max(220, Math.min(560, heroDp - HEAD_RESERVE_DP));
    }

    /** Pure: first-viewport total = where the thumb row starts. */
    static int firstViewportTotalDp(int viewportDp, int topInsetDp, float fontScale) {
        return heroHeightDp(viewportDp, topInsetDp, fontScale)
                + HEAD_RESERVE_DP + belowHeroDp(fontScale);
    }

    // Board-tile art/copy separation (run-867 rd-new-create): the
    // copy block (label + 30sp title + sub + 16dp bottom padding)
    // measures ~95dp from the tile bottom, but BoardArt drew its
    // formation as fractions of the full tile height, so the white
    // player dots at 0.55/0.62h sat behind "PRO TOOL" and the
    // "Tactical" capitals -- and the first-frame fit above (board
    // row 176 -> 137dp at 891dp) pushes the copy top higher into
    // the formation. Art is now confined to the band above the
    // copy reserve, dot radii scaled to the band, so no dot, run
    // or pitch line can enter the copy block at any tile height.
    static final int BOARD_COPY_RESERVE_DP = 96;
    static final float BOARD_ART_MIN_DP = 24f;
    /** Lowest formation point, as a fraction of the art band. */
    static final float BOARD_LOWEST_DOT_FRACTION = 0.62f;

    /** Photo-tile grade: saturation kept, no violet wash (the
     *  protective scrim under the type is unchanged). Pure. */
    static final float PHOTO_DESAT = 0.10f;
    static final float PHOTO_WASH_ALPHA = 0f;

    /** Away discs on the board hero: lavender white, so gold is
     *  the hero's one accent (home discs + run arrows + primary).
     *  The team pair still reads gold-vs-white. Pure. */
    static int boardAwayInk() {
        return TrequoWorld.CREATE.fg;
    }

    /** Quiet label ink on every Create surface. Pure. */
    static int labelInk() {
        return PremiumUi.LABEL_MUTED_LAVENDER;
    }

    /**
     * Pure: art band height (dp) above the board copy reserve.
     * Tile height and copy both grow with font scale (scaledPx),
     * so the reserve scales the same way (never below 1.0).
     */
    static float boardArtHeightDp(float tileDp, float fontScale) {
        // Reserve scale caps at 1.5: measured copy (label + title +
        // sub + pad) is ~136dp at 2.0x, not the 192dp a linear
        // reserve claimed -- the over-reserve is what starved the
        // art band to a strip on the XL render.
        float reserve = BOARD_COPY_RESERVE_DP
                * Math.min(1.5f, Math.max(1f, fontScale));
        return Math.max(BOARD_ART_MIN_DP, tileDp - reserve);
    }

    /** Pure: player-dot radius (dp), nominal size scaled to the band. */
    static float boardDotRadiusDp(float artDp, float nominalDp) {
        return Math.min(nominalDp, Math.max(2.6f, artDp * 0.095f));
    }

    CreateBentoView(MainActivity activity, Go go) {
        this.a = activity;
        this.go = go;
    }

    // All copy from strings_create_bento.xml (EN/DE): this surface
    // was hardcoded English, so the DE render kept "Create." /
    // "Tactical board" / "Start a session" / "5 tools" verbatim.
    private String s(int id) { return a.getString(id); }
    private String s(int id, Object... args) { return a.getString(id, args); }
    private String q(int id, int n, Object... args) {
        return a.getResources().getQuantityString(id, n, args);
    }

    View build(int scenarios, int blocks, int minutes, int ownDrills) {
        ProToolUi.use(TrequoWorld.CREATE);
        LinearLayout root = ProToolUi.column(a);
        int topInsetDp = Math.round(ShellInsets.lastTopPx
                / a.getResources().getDisplayMetrics().density);
        // Exhibit upgrade (owner reference 2026-12-29, level not
        // copy): dark spatial gallery instead of the flat crowd
        // photo + gold slab. Framed aerial-pitch artwork centre-
        // left with columns, ceiling light, shadow, floor
        // reflection and rope barrier; huge serif low-left; tiny
        // side copy in the right wall; scroll cue low-right.
        // Hero tap still opens the board; height, CTA anatomy,
        // peek and tools grid below the fold unchanged.
        FrameLayout hero = new FrameLayout(a);
        hero.setTag("create-hero");
        int frameTopPx = ShellInsets.lastTopPx + PremiumUi.dp(a, 64);
        // Landscape artwork like the reference painting; frame
        // shrinks on short/XL viewports so reflection, rope and
        // headline never collide (hero total known up front).
        int heroTotalDp = heroHeightDp(HeroState.viewportDp(a), topInsetDp,
                a.getResources().getConfiguration().fontScale)
                + HEAD_RESERVE_DP;
        int frameHeightDp = frameHeightDp(heroTotalDp, topInsetDp,
                a.getResources().getConfiguration().screenWidthDp,
                a.getResources().getConfiguration().fontScale);
        // Floor reflection: the same artwork flipped under the
        // frame, fading into the ground (scrim flips with it).
        MockUi.Photo reflection = MockUi.photo(a, "aerial", TrequoWorld.CREATE)
                .focus(0.5f, 0.5f).grade(0.92f, 0).lift(1.02f)
                .scrim(new int[]{MockUi.alpha(TrequoWorld.CREATE.bg, 0.97f),
                        MockUi.alpha(TrequoWorld.CREATE.bg, 0.30f)},
                        new float[]{0f, 1f});
        MockUi.Photo img = MockUi.photo(a, "aerial", TrequoWorld.CREATE)
                .focus(0.5f, 0.5f)
                .grade(0.92f, PremiumUi.withAlpha(TrequoWorld.CREATE.bg, 0.10f)).lift(1.02f)
                .scrim(new int[]{
                        MockUi.alpha(TrequoWorld.CREATE.bg, 0.16f),
                        MockUi.alpha(TrequoWorld.CREATE.bg, 0f),
                        MockUi.alpha(TrequoWorld.CREATE.bg, 0.26f)},
                        new float[]{0f, 0.4f, 1f});
        ExhibitPainter.mountExhibitBand(hero, a, TrequoWorld.CREATE.bg,
                TrequoWorld.CREATE.fg, frameTopPx, frameHeightDp, img, reflection);
        // Iteration 17: no reflection strip. It was a second
        // photo-dependent plane under the frame (blank ground
        // when the asset is a stub) and it held the frame at
        // strip height; the wall label below the painting
        // replaces it, museum-style, and the painting grows.
        reflection.setVisibility(View.GONE);
        // Guaranteed artwork: the painted board (pitch line-work
        // + formation discs, native drawing, no asset) sits
        // inside the mat over the photo. With the real aerial
        // photo it reads as the tactical overlay on the pitch;
        // with a stub/missing photo it is the painting itself,
        // never a framed void. Decorative: hero speaks once.
        BoardPainting painting = new BoardPainting(a);
        painting.setTag("create-hero-board-painting");
        FrameLayout.LayoutParams paintLp = MockUi.fl(-1,
                PremiumUi.dp(a, frameHeightDp - 16), Gravity.TOP);
        paintLp.setMargins(PremiumUi.dp(a, 32),
                frameTopPx + PremiumUi.dp(a, 8),
                PremiumUi.dp(a, ExhibitRoom.COPY_COL_DP), 0);
        hero.addView(painting, paintLp);
        TextView kicker = quietLabel(s(R.string.create_bento_workshop));
        kicker.setTextColor(TrequoWorld.CREATE.fg);
        // Hero is one TalkBack stop (its board description); the
        // kicker/headline/side copy are the same words visually.
        kicker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams kLp = MockUi.fl(-1, -2, Gravity.TOP);
        kLp.setMargins(PremiumUi.dp(a, 24),
                ShellInsets.lastTopPx + PremiumUi.dp(a, 16),
                PremiumUi.dp(a, 24), 0);
        hero.addView(kicker, kLp);
        // Headline before side copy in traversal order (focal ->
        // headline -> CTA); positioned low-left over the floor.
        LinearLayout copy = ProToolUi.column(a);
        copy.setTag("create-hero-wall-label");
        copy.setPadding(PremiumUi.dp(a, 24), 0, PremiumUi.dp(a, 24),
                PremiumUi.dp(a, 18));
        // Wall label (iteration 17): hairline plaque rule over
        // the serif title, the label a museum hangs under the
        // painting -- headline + board line stand on it whole,
        // never floating on empty floor.
        View labelRule = new View(a);
        labelRule.setBackgroundColor(TrequoWorld.CREATE.hairline());
        labelRule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, 48), Math.max(1, PremiumUi.dp(a, 1)));
        ruleLp.bottomMargin = PremiumUi.dp(a, 10);
        copy.addView(labelRule, ruleLp);
        int headlineSp = headlineSp(
                a.getResources().getConfiguration().screenWidthDp,
                a.getResources().getConfiguration().fontScale);
        TextView createTitle = MockUi.disp(a, s(R.string.create_bento_title), headlineSp, TrequoWorld.CREATE.fg);
        ExhibitRoom.exhibitHeadline(createTitle, headlineSp);
        createTitle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        createTitle.setIncludeFontPadding(false);
        createTitle.setLineSpacing(0f, 0.95f);
        copy.addView(createTitle);
        hero.addView(copy, MockUi.fl(-1, -2, Gravity.BOTTOM | Gravity.START));
        // Tiny side copy in the right wall, beside the frame.
        LinearLayout side = ProToolUi.column(a);
        TextView boardLine = MockUi.disp(a,
                s(R.string.create_bento_tactical_board),
                20, MockUi.alpha(TrequoWorld.CREATE.fg, 0.92f));
        boardLine.setEllipsize(null);
        boardLine.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        side.addView(boardLine);
        TextView boardSub = ProToolUi.text(a,
                scenarios == 0 ? s(R.string.create_bento_map_situation)
                        : q(R.plurals.create_bento_saved_scenarios, scenarios, scenarios),
                14, MockUi.alpha(TrequoWorld.CREATE.fg, 0.82f), false);
        boardSub.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        boardSub.setEllipsize(null);
        boardSub.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        side.addView(boardSub);
        side.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
        copy.addView(side);
        // No floating scroll cue: it clipped at the right edge in
        // exact-head frames and duplicated the index head below.
        open(hero, scenarios == 0 ? s(R.string.create_bento_board_cd_empty)
                : q(R.plurals.create_bento_board_cd_saved, scenarios, scenarios), "boardpro");
        int heroDp = heroTotalDp;
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                -1, PremiumUi.dp(a, heroDp));
        heroLp.setMargins(-a.body.getPaddingLeft(), -a.body.getPaddingTop(),
                -a.body.getPaddingRight(), TrequoTokens.SPACE_ROW_DP);
        root.addView(hero, heroLp);

        // The one primary action, gold: the session is what Create
        // is mostly used for.
        // One gold CTA. It must stay a real Button (HubSmoke
        // hero-action contract), but it rendered grey-brown in
        // every capture: the state-list background settled on
        // its disabled plate. Force enabled + the gold primary
        // background/label explicitly, and clear the primary
        // tag so UiGrammar cannot demote it behind the shell.
        android.widget.Button primary = a.button(
                s(blocks == 0 ? R.string.create_bento_start_session
                        : R.string.create_bento_continue_plan),
                () -> go.to("session"), true);
        primary.setTag(TrequoUi.TAG_PRIMARY_ACTION, null);
        primary.setEnabled(true);
        primary.setAlpha(1f);
        // Exhibit CTA: quiet hairline row, no gold slab (owner
        // reference 2026-12-29). Gold exactly once, on the arrow;
        // 56dp floor + trailing arrow anatomy kept for HubSmoke.
        ExhibitRoom.exhibitCta(primary, TrequoWorld.CREATE.fg,
                TrequoWorld.CREATE.hairline(), true);
        primary.setBackgroundTintList(null);
        primary.refreshDrawableState();
        primary.setTag("create-bento-primary");
        primary.setContentDescription(s(blocks == 0 ? R.string.create_bento_primary_cd_start : R.string.create_bento_primary_cd_continue));
        root.addView(primary, ProToolUi.lp(-1, -2, a, 0, 0, 0, TrequoTokens.SPACE_ROW_DP));

        // Index head: hairline + serif count, plan data on the same
        // line. Plaque row 01 follows whole above the dock, so the
        // first viewport ends on a tool, not on empty room.
        LinearLayout peek = ProToolUi.column(a);
        peek.setTag("create-peek");
        peek.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP));
        View peekRule = new View(a);
        peekRule.setBackgroundColor(TrequoWorld.CREATE.hairline());
        peekRule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        peek.addView(peekRule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1))));
        // Index head stacks (iteration 8): plan data under the
        // serif count, never squeezed beside it at 320dp/DE.
        LinearLayout peekLine = ProToolUi.column(a);
        peekLine.setGravity(Gravity.START);
        peekLine.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP), 0, 0);
        TextView peekTitle = MockUi.disp(a, s(R.string.create_rooms_title),
                28, TrequoWorld.CREATE.fg);
        peekTitle.setEllipsize(null);
        peekLine.addView(peekTitle, new LinearLayout.LayoutParams(-1, -2));
        // Itinerary (iteration 14): the hub below is three rooms
        // in this order, named before the coach scrolls into
        // them -- tools here, then plan/problem, then
        // reference/week. No numbered gold heads carry the
        // sequence any more; the itinerary words do, EN+DE.
        TextView peekRooms = ProToolUi.text(a,
                "01 \u00b7 " + s(R.string.create_bento_tools_count) + " \u00b7 "
                        + s(R.string.create_rooms_line),
                14, ProToolUi.muted(), false);
        peekRooms.setEllipsize(null);
        peekRooms.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        peekLine.addView(peekRooms);
        // Guided index head (iteration 13): the count names
        // the six tools below and the line under it names
        // the one next step in words, EN+DE -- no plan, the
        // session door above; plan standing, continue it
        // there. The index itself never repeats that door.
        TextView peekPlan = ProToolUi.text(a,
                blocks > 0
                        ? q(R.plurals.create_bento_peek_plan, blocks, blocks, minutes)
                                + " \u00b7 " + s(R.string.create_index_next_plan)
                        : s(R.string.create_index_no_plan),
                14, ProToolUi.muted(), false);
        peekPlan.setEllipsize(null);
        peekPlan.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        peekLine.addView(peekPlan);
        peek.addView(peekLine);
        peek.setContentDescription(s(R.string.create_rooms_title) + ". "
                + s(R.string.create_rooms_line) + ". "
                + (blocks > 0
                        ? q(R.plurals.create_bento_peek_cd_plan, blocks, blocks, minutes)
                        : s(R.string.create_bento_peek_cd)));
        // One reachable TalkBack stop for the index head; its
        // visible children would otherwise repeat the same line.
        peek.setFocusable(true);
        peekLine.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.addView(peek, ProToolUi.lp(-1, -2,
                a, 0, 0, 0, TrequoTokens.SPACE_SECTION_DP));

        // Plaque index, below the fold: the next room of the same
        // exhibit. Five numbered hairline rows, serif title, quiet
        // live sub, one arrow -- the bento/photo/flat tile grid was
        // a second genre (Data/Loud) spent under the exhibit shell.
        // Six tools, complete index (iteration 15, unit-512 R4):
        // iteration 13 dropped the Session builder plaque to
        // honour one-door-per-destination, but the index then
        // lied by omission -- the coach's main tool was absent
        // from the tool index and the count read 5. The primary
        // above is the act-now door (start/continue); plaque 01
        // is the named tool in the index. Both open "session";
        // the plan plaque below stays data, not a third door.
        root.addView(plaqueRow("01", s(R.string.create_bento_session_builder),
                blocks == 0 ? s(R.string.create_bento_session_sub)
                        : q(R.plurals.create_bento_plan_sub, blocks, blocks, minutes),
                "session"));
        root.addView(plaqueRow("02", s(R.string.create_bento_analyse_clip),
                s(R.string.create_bento_matches_footage), "clipimport"));
        root.addView(plaqueRow("03", s(R.string.create_bento_djugend),
                s(R.string.create_bento_djugend_sub), "djugend"));
        root.addView(plaqueRow("04", s(R.string.create_bento_game_model),
                s(R.string.create_bento_game_model_sub), "modelstudio"));
        root.addView(plaqueRow("05", s(R.string.create_bento_new_drill),
                ownDrills == 0 ? s(R.string.create_bento_new_drill_sub)
                        : q(R.plurals.create_bento_own_drills, ownDrills, ownDrills),
                "drillnew"));
        root.addView(plaqueRow("06", s(R.string.create_bento_coach_k),
                s(R.string.create_bento_coach_k_sub), "coach"));
        return root;
    }

    /** One plaque-index row: hairline, mono number, serif title,
     *  quiet sub, arrow. Whole row is the >=48dp target; spoken
     *  label carries title + sub (routes/copy unchanged). */
    private View plaqueRow(String number, String title, String sub, String page) {
        LinearLayout row = ProToolUi.column(a);
        row.setTag("create-plaque-" + page);
        View rule = new View(a);
        rule.setBackgroundColor(TrequoWorld.CREATE.hairline());
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(rule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1))));
        LinearLayout line = ProToolUi.row(a);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP), 0,
                PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP));
        // Gallery catalogue (iteration 18): the text-only index
        // was the empty lower room -- six hairlines of type under
        // a framed hero. Every tool now hangs as a small framed
        // native painting (its own line-work, no asset, never a
        // stub void) with the number/title/sub as its wall label
        // beside it, the same grammar as hero + label above.
        CataloguePainting painting = new CataloguePainting(a, page);
        painting.setTag("create-catalogue-" + page);
        LinearLayout.LayoutParams paintLp = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, CATALOGUE_W_DP),
                PremiumUi.dp(a, CATALOGUE_H_DP));
        paintLp.setMarginEnd(PremiumUi.dp(a, 16));
        line.addView(painting, paintLp);
        LinearLayout copyCol = ProToolUi.column(a);
        TextView n = MockUi.mono(a, number, 13, labelInk());
        n.setLetterSpacing(0f);
        n.setEllipsize(null);
        copyCol.addView(n);
        TextView titleView = MockUi.disp(a, title, 24, TrequoWorld.CREATE.fg);
        titleView.setEllipsize(null);
        copyCol.addView(titleView);
        TextView subView = ProToolUi.text(a, sub, 14, ProToolUi.muted(), false);
        subView.setEllipsize(null);
        // No line cap: a long German sub at 320dp/XL wraps whole
        // in the plaque instead of truncating mid-thought.
        // Sub stays visible: a 72dp row holding only a title was
        // the empty lower room judged at 349eeb4e. One quiet line
        // under the serif title is the plaque caption, not density.
        copyCol.addView(subView);
        line.addView(copyCol, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = ProToolUi.text(a, "\u2192", 20,
                TrequoWorld.CREATE.fg, false);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(arrow);
        row.addView(line);
        row.setMinimumHeight(PremiumUi.dp(a, plaqueRowDp(
                a.getResources().getConfiguration().fontScale)));
        // One TalkBack stop per plaque row (number, title, sub
        // and arrow are the words the row speaks).
        line.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        open(row, title + ". " + sub, page);
        return row;
    }

    /** Legacy pure pins kept for palette tests; no tile renders. */
    static int tileFill(String page) { return TrequoWorld.BENTO_GRAPHITE; }
    static int tileInk(String page) { return TrequoWorld.CREATE.fg; }

    // Dead bento tile builders (board/photo/flat tiles + their art)
    // deleted whole-family 2026-12-30: the plaque index is the only
    // tool grammar; keeping tile code invited a second genre back.

    /**
     * Quiet mono sentence-case label, exactly as authored: no
     * uppercase transform, no tracked letterspacing, muted ink.
     * Wraps whole (no line cap, no ellipsize) so 320dp / XL / DE
     * never truncates it. The hero and the gold primary are the
     * loud moments on Create; labels stay quiet.
     */
    private TextView quietLabel(String text) {
        TextView t = MockUi.mono(a, text, PremiumUi.LABEL_SP, labelInk());
        t.setLetterSpacing(0f);
        t.setSingleLine(false);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        return t;
    }

    /** Pure: week load bars normalised to the week's own
     *  peak (iteration 19) -- the load painting draws the
     *  builder's real day loads, never a decorative curve.
     *  Zero/empty weeks draw flat, never divide by zero. */
    static float[] normalizeLoadBars(int[] loads) {
        if (loads == null) return new float[0];
        int peak = 0;
        for (int load : loads) peak = Math.max(peak, load);
        float[] out = new float[loads.length];
        for (int i = 0; i < loads.length; i++) {
            out[i] = peak == 0 ? 0f : loads[i] / (float) peak;
        }
        return out;
    }

    /** Pure: detail painting kind from a chapter/drill's own
     *  words (iteration 20), EN+DE. The session route, drill
     *  cards, plan lead and open chapter were the last
     *  text-only detail surfaces; each now hangs the work its
     *  own name/focus/category describes -- never a generic
     *  tile, never invented content. Unknown reads as the
     *  session timeline, the family's default work. */
    static String detailKind(String... texts) {
        StringBuilder sb = new StringBuilder();
        if (texts != null) {
            for (String s : texts) {
                if (s != null) sb.append(' ').append(s);
            }
        }
        String t = sb.toString().toLowerCase(java.util.Locale.ROOT);
        // Closing rooms (iteration 21): the twelve coaching
        // ideas and four model phases each hang their own
        // work -- past a press is not pressing, compact is
        // not generic defending, build-up/overlap/switching/
        // third-man/scanning/overload were all falling back
        // to the session timeline. EN+DE, order matters:
        // specific phrases before the generic stems below.
        if (t.contains("past a press") || t.contains("pressing \u00fcberspielen")
                || t.contains("durchs pressing")
                || t.contains("pressing l\u00f6sen"))
            return "breakpress";
        if (t.contains("compact") || t.contains("kompakt"))
            return "compact";
        if (t.contains("building up") || t.contains("build-up")
                || t.contains("build up") || t.contains("aufbau")
                || t.contains("spielaufbau")) return "buildup";
        if (t.contains("overlap") || t.contains("hinterlauf")
                || t.contains("fl\u00fcgel")) return "overlap";
        if (t.contains("switching") || t.contains("seitenwechsel")
                || t.contains("spielverlagerung")) return "switching";
        if (t.contains("third-man") || t.contains("third man")
                || t.contains("dritter mann")
                || t.contains("kombination")) return "thirdman";
        if (t.contains("scanning") || t.contains("scannen")
                || t.contains("schulterblick")) return "scanning";
        if (t.contains("overload") || t.contains("\u00fcberzahl")
                || t.contains("ueberzahl")) return "overload";
        if (t.contains("attack") || t.contains("angriff"))
            return "finishing";
        if (t.contains("press")) return "pressing";
        if (t.contains("rondo") || t.contains("possession")
                || t.contains("ballbesitz") || t.contains("pass"))
            return "rondo";
        if (t.contains("finish") || t.contains("abschluss")
                || t.contains("shoot") || t.contains("torschuss"))
            return "finishing";
        if (t.contains("defend") || t.contains("verteidig")
                || t.contains("abwehr")) return "defending";
        if (t.contains("warm") || t.contains("aufw")
                || t.contains("aktivier")) return "activation";
        if (t.contains("sprint") || t.contains("speed")
                || t.contains("schnell")) return "speed";
        if (t.contains("strength") || t.contains("kraft")
                || t.contains("zweikampf") || t.contains("duel"))
            return "strength";
        if (t.contains("transition") || t.contains("umschalt")
                || t.contains("konter") || t.contains("counter"))
            return "endurance";
        if (t.contains("corner") || t.contains("ecke")
                || t.contains("standard") || t.contains("set piece"))
            return "nearpost";
        if (t.contains("recover") || t.contains("regener")
                || t.contains("auslaufen")) return "recovery";
        if (t.contains("match") || t.contains("spiel"))
            return "matchday";
        return "session";
    }

    /** Pure: journey stop work from its place in the day
     *  (iteration 22) -- lesson page, match centre, decision
     *  fork, debrief loop; never one generic disc per stop. */
    static String journeyStopKind(int index) {
        switch (index) {
            case 0: return "journeylesson";
            case 1: return "journeymatch";
            case 2: return "journeydecision";
            case 3: return "journeydebrief";
            default: return "journey";
        }
    }

    /** Pure: journey progress values for the path work --
     *  1 done (filled), 0.5 next (ringed large), 0 upcoming.
     *  Real stored state only; null/short reads upcoming. */
    static float[] journeyStates(boolean[] done, int next) {
        float[] out = new float[4];
        for (int i = 0; i < 4; i++) {
            out[i] = done != null && i < done.length && done[i]
                    ? 1f : i == next ? 0.5f : 0f;
        }
        return out;
    }

    /** Pure: ladder stage work (iteration 22) -- guided
     *  traces a route between guide discs, constrained runs
     *  inside its band, free crosses the open pitch. */
    static String ladderStageKind(int stage) {
        return stage <= 0 ? "guided"
                : stage == 1 ? "constrained" : "free";
    }

    /** Pure: rubric bars from the real 0/1/2 scores
     *  (iteration 22), clamped, never invented. */
    static float[] rubricBars(int[] scores) {
        if (scores == null) return new float[0];
        float[] out = new float[scores.length];
        for (int i = 0; i < scores.length; i++) {
            out[i] = Math.max(0, Math.min(2, scores[i])) / 2f;
        }
        return out;
    }

    /** Pure: choice work from the choice's own words
     *  (iteration 23) -- the five choice indexes (coaching
     *  ideas, model phases, ladder types/predict/constraints)
     *  were the last text-only genre in Create while every
     *  plaque hung its work. Semantic choices hang the work
     *  they name, EN+DE via detailKind. */
    static String choiceKind(String label) {
        return detailKind(label);
    }

    /** Pure: model phase work by position (iteration 23) --
     *  build-up, finishing, defending, transition; the EN
     *  word "transitions" fell back to the session timeline
     *  in detailKind, so phases map by place, not spelling. */
    static String phaseKind(int index) {
        switch (index) {
            case 0: return "buildup";
            case 1: return "finishing";
            case 2: return "defending";
            default: return "endurance";
        }
    }

    /** Pure: ladder chapter-type work by position
     *  (iteration 23) -- warm-up activation, technical
     *  rondo, tactical pressing, game matchday, finishing. */
    static String ladderTypeKind(int index) {
        switch (index) {
            case 0: return "activation";
            case 1: return "rondo";
            case 2: return "pressing";
            case 3: return "matchday";
            default: return "finishing";
        }
    }

    /** Pure: predict-option work by position only
     *  (iteration 23) -- page, centre, fork, loop. The work
     *  must never picture the option's content: a semantic
     *  painting could hint the model answer before the
     *  coach commits a prediction. */
    static String optionKind(int index) {
        return journeyStopKind(Math.max(0, index) % 4);
    }

    /** Pure: writing/reading control work from the control's
     *  own label (iteration 24) -- field plates, drawer heads
     *  and disclosure rows were the last text-only controls
     *  in Create while every plaque and choice hung its work.
     *  Each control hangs the work its label names, EN+DE;
     *  order matters (the focus field's DE label also names
     *  the constraint, routine detail also says detail).
     *  Unknown labels fall back to detailKind, never a
     *  generic tile invented for the control. */
    static String controlKind(String label) {
        String t = label == null ? ""
                : label.toLowerCase(java.util.Locale.ROOT);
        if (t.contains("routine")) return "nearpost";
        if (t.contains("focus") || t.contains("fokus"))
            return "scanning";
        if (t.contains("minutes") || t.contains("minuten")
                || t.contains("load") || t.contains("belastung"))
            return "weekload";
        if (t.contains("objective") || t.contains("lernziel"))
            return "finishing";
        if (t.contains("organisation") || t.contains("players")
                || t.contains("spieler") || t.contains("equipment")
                || t.contains("material"))
            return "free";
        if (t.contains("constraint")
                || t.contains("einschr\u00e4nkung"))
            return "constrained";
        if (t.contains("progression")) return "guided";
        if (t.contains("success") || t.contains("erfolg"))
            return "reveal";
        if (t.contains("drill") || t.contains("\u00fcbung"))
            return "library";
        if (t.contains("principle") || t.contains("prinzip")
                || t.contains("game model")
                || t.contains("spielmodell"))
            return "modelstudio";
        if (t.contains("develop") || t.contains("entwickelt"))
            return "closing";
        if (t.contains("consistency")
                || t.contains("konsistenz"))
            return "rubric";
        if (t.contains("example") || t.contains("beispiel"))
            return "guided";
        if (t.contains("prompt") || t.contains("baust\u00fctz")
                || t.contains("sent") || t.contains("gesendet"))
            return "coach";
        if (t.contains("real here") || t.contains("echt ist"))
            return "reveal";
        if (t.contains("details")) return "session";
        if (t.contains("name") || t.contains("title")
                || t.contains("titel"))
            return "notebook";
        return detailKind(label);
    }

    /** Pure: room-head work from the room's own title
     *  (iteration 25) -- the fifteen room heads were the last
     *  bare text genre in Create: a shared section head over
     *  rooms whose every plaque, choice and control already
     *  hangs its work, and the numbered heads spent gold on
     *  numerals alone. Each room now hangs the work its title
     *  names, EN+DE; order matters (reference-and-week before
     *  teaching week, session design before the session, drills
     *  for this plan before the plan room). Unknown titles fall
     *  back to controlKind, never a generic tile. */
    static String roomKind(String title) {
        String t = title == null ? ""
                : title.toLowerCase(java.util.Locale.ROOT);
        if (t.contains("reference") || t.contains("referenz"))
            return "library";
        if (t.contains("set-piece") || t.contains("set piece")
                || t.contains("standardsituationen"))
            return "nearpost";
        if (t.contains("teaching week")
                || t.contains("trainingswoche"))
            return "weekload";
        if (t.contains("session design")
                || t.contains("einheitenentwurf"))
            return "notebook";
        if (t.contains("the session") || t.contains("die einheit"))
            return "session";
        if (t.contains("just create")
                || t.contains("einfach erstellen"))
            return "drillnew";
        if (t.contains("to the pitch")
                || t.contains("auf den platz"))
            return "matchday";
        if (t.contains("coaching cycle")
                || t.contains("trainerzyklus"))
            return "modelstudio";
        if (t.contains("drills for") || t.contains("\u00fcbungen"))
            return "library";
        if (t.contains("saved") || t.contains("gespeicherte"))
            return "notebook";
        if (t.contains("chapter ladder")
                || t.contains("kapiteltreppe"))
            return "guided";
        if (t.contains("predict") || t.contains("vorhersagen"))
            return "scanning";
        if (t.contains("feedback")
                || t.contains("r\u00fcckmeldung"))
            return "coach";
        if (t.contains("plan") || t.contains("problem"))
            return "problem";
        return controlKind(title);
    }

    /** Pure: door work from the door's own title (iteration
     *  26) -- the seventeen doors were the last text-only
     *  genre in Create: serif title, caption and arrow in
     *  rooms where every plaque, choice, control and room
     *  head already hangs its work. Each door now hangs the
     *  work its title names, EN+DE; order matters (commit
     *  before Coach K, PDF before game model, stores before
     *  model, plan/principle before save). Unknown titles
     *  fall back to controlKind, never a generic tile. */
    static String doorKind(String title) {
        String t = title == null ? ""
                : title.toLowerCase(java.util.Locale.ROOT);
        if (t.contains("\u2190")) return "closing";
        if (t.contains("try again") || t.contains("erneut"))
            return "reveal";
        if (t.contains("commit") || t.contains("festschreiben")
                || t.contains("consistency")
                || t.contains("konsistenz"))
            return "rubric";
        if (t.contains("coach k") || t.contains("coach-k"))
            return "coach";
        if (t.contains("pdf")) return "notebook";
        if (t.contains("stores") || t.contains("ablagen"))
            return "library";
        if (t.contains("library") || t.contains("bibliothek"))
            return "library";
        if (t.contains("lesson") || t.contains("lektion"))
            return "journeylesson";
        if (t.contains("jugend")) return "djugend";
        if (t.contains("sync") || t.contains("synchron"))
            return "closing";
        if (t.contains("plan") || t.contains("principle")
                || t.contains("prinzip")
                || t.contains("game model")
                || t.contains("spielmodell"))
            return "modelstudio";
        if (t.contains("add chapter")
                || t.contains("hinzuf\u00fcgen"))
            return "drillnew";
        if (t.contains("save") || t.contains("speichern"))
            return "notebook";
        return controlKind(title);
    }

    /** Pure: action work from the action's own word
     *  (iteration 27) -- the thirteen icon actions were the
     *  last glyph-only genre in Create: a quiet icon, one
     *  serif word and an arrow in rooms where every plaque,
     *  choice, control, room head and door already hangs its
     *  work. Each action now hangs the work its word names,
     *  EN+DE; order matters (unlink before link, down
     *  before run, decision and open-Learn before lesson).
     *  Unknown words fall back to doorKind, never a generic
     *  tile invented for the action. */
    static String actionKind(String word) {
        String t = word == null ? ""
                : word.toLowerCase(java.util.Locale.ROOT);
        if (t.contains("decision") || t.contains("entscheidung"))
            return "journeydecision";
        if (t.contains("open learn")
                || t.contains("lernen \u00f6ffnen"))
            return "library";
        if (t.contains("lesson") || t.contains("lektion"))
            return "journeylesson";
        if (t.contains("pdf")) return "notebook";
        if (t.contains("unlink") || t.contains("l\u00f6sen"))
            return "gap";
        if (t.contains("link") || t.contains("verkn\u00fcpf"))
            return "thirdman";
        if (t.contains("down") || t.contains("runter"))
            return "recovery";
        if (t.contains("find") || t.contains("finden"))
            return "scanning";
        if (t.contains("run") || t.contains("starten"))
            return "speed";
        if (t.contains("add") || t.contains("hinzuf\u00fcgen")
                || t.contains("drill")
                || t.contains("\u00fcbung"))
            return "drillnew";
        if (t.contains("up") || t.contains("hoch"))
            return "activation";
        if (t.contains("edit") || t.contains("bearbeiten"))
            return "notebook";
        if (t.contains("remove") || t.contains("entfernen"))
            return "over";
        if (t.contains("close")
                || t.contains("schlie\u00dfen"))
            return "closing";
        return doorKind(word);
    }

    /** One catalogue work at the family size, tagged and
     *  decorative -- the single factory every Create room
     *  hangs from, so no room invents its own size/genre. */
    static CataloguePainting cataloguePainting(
            android.content.Context c, String tag, String kind,
            float[] values) {
        CataloguePainting painting =
                new CataloguePainting(c, kind, values);
        painting.setTag(tag);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                PremiumUi.dp(c, CATALOGUE_W_DP),
                PremiumUi.dp(c, CATALOGUE_H_DP));
        lp.setMarginEnd(PremiumUi.dp(c, 16));
        painting.setLayoutParams(lp);
        return painting;
    }

    /**
     * One catalogue work (iteration 18): a small framed native
     * painting per tool/reference door, drawn from the tool's
     * own geometry -- session chapters, clip frame, youth arc,
     * model quadrants, cone slalom, coach dialogue, library
     * shelf, notebook rules, constraint band. No asset, so it
     * can never stub to a void; lavender/violet only, gold
     * stays spent once on the primary arrow. Decorative for
     * TalkBack (the row speaks number/title/sub once), never
     * a target, no motion of its own.
     */
    static final class CataloguePainting extends View {
        private final String kind;
        private final float[] values;
        private final android.graphics.Paint p =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path =
                new android.graphics.Path();
        private final android.graphics.RectF arcRect =
                new android.graphics.RectF();

        CataloguePainting(android.content.Context c) {
            this(c, "");
        }

        CataloguePainting(android.content.Context c, String kind) {
            this(c, kind, null);
        }

        CataloguePainting(android.content.Context c, String kind,
                           float[] values) {
            super(c);
            this.kind = kind;
            this.values = values;
            setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            setClickable(false);
            setFocusable(false);
        }

        private void disc(android.graphics.Canvas c, float x, float y,
                          float r, boolean filled, float u) {
            int fg = TrequoWorld.CREATE.fg;
            p.setStyle(filled ? android.graphics.Paint.Style.FILL
                    : android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, 1.3f * u));
            p.setColor(MockUi.alpha(fg, filled ? 0.95f : 0.9f));
            c.drawCircle(x, y, r, p);
        }

        private void arrow(android.graphics.Canvas c, float x1, float y1,
                           float x2, float y2, float u) {
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, 1.6f * u));
            p.setColor(MockUi.alpha(TrequoWorld.CREATE.fg, 0.9f));
            c.drawLine(x1, y1, x2, y2, p);
            c.drawLine(x2, y2, x2 - 7 * u, y2 - 1 * u, p);
            c.drawLine(x2, y2, x2 - 1 * u, y2 - 7 * u, p);
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            float u = getResources().getDisplayMetrics().density;
            int fg = TrequoWorld.CREATE.fg;
            // Framed plane: deep violet ground, hairline frame,
            // inner mat line -- a hung work, not a tile fill.
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(MockUi.alpha(TrequoWorld.CREATE.bg, 0.72f));
            c.drawRect(0, 0, w, h, p);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, u));
            p.setColor(MockUi.alpha(fg, 0.55f));
            c.drawRect(u / 2f, u / 2f, w - u / 2f, h - u / 2f, p);
            float l = w * 0.10f, r = w * 0.90f;
            float t = h * 0.16f, b = h * 0.84f;
            p.setColor(MockUi.alpha(fg, 0.8f));
            p.setStrokeWidth(Math.max(1f, 1.3f * u));
            switch (kind) {
                case "session": { // chapters on one timeline
                    c.drawLine(l, h * 0.72f, r, h * 0.72f, p);
                    float[] xs = {0.16f, 0.42f, 0.68f};
                    float[] hs = {0.34f, 0.52f, 0.42f};
                    for (int i = 0; i < xs.length; i++) {
                        c.drawRect(w * xs[i], h * (0.72f - hs[i]),
                                w * (xs[i] + 0.18f), h * 0.72f, p);
                    }
                    disc(c, w * 0.86f, h * 0.72f, 3.5f * u, true, u);
                    break;
                }
                case "clipimport": { // viewfinder + play mark
                    float cx = w * 0.30f, cy = h * 0.30f;
                    c.drawLine(l, cy, l, t, p); c.drawLine(l, t, cx, t, p);
                    c.drawLine(w * 0.70f, t, r, t, p);
                    c.drawLine(r, t, r, cy, p);
                    c.drawLine(r, h * 0.70f, r, b, p);
                    c.drawLine(r, b, w * 0.70f, b, p);
                    c.drawLine(cx, b, l, b, p);
                    c.drawLine(l, b, l, h * 0.70f, p);
                    path.reset();
                    path.moveTo(w * 0.44f, h * 0.34f);
                    path.lineTo(w * 0.44f, h * 0.66f);
                    path.lineTo(w * 0.62f, h * 0.50f);
                    path.close();
                    c.drawPath(path, p);
                    break;
                }
                case "djugend": { // small pitch, youth arc of discs
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(w / 2f, t, w / 2f, b, p);
                    float[][] d = {{0.28f, 0.68f}, {0.42f, 0.44f},
                            {0.56f, 0.62f}, {0.70f, 0.38f}};
                    for (float[] q : d) {
                        disc(c, w * q[0], h * q[1], 4f * u, true, u);
                    }
                    disc(c, w * 0.82f, h * 0.58f, 4f * u, false, u);
                    break;
                }
                case "modelstudio": { // four phases, one centre
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(w / 2f, t, w / 2f, b, p);
                    c.drawLine(l, h / 2f, r, h / 2f, p);
                    disc(c, w / 2f, h / 2f, Math.min(w, h) * 0.14f,
                            false, u);
                    disc(c, w * 0.30f, h * 0.33f, 3.5f * u, true, u);
                    disc(c, w * 0.70f, h * 0.67f, 3.5f * u, true, u);
                    break;
                }
                case "drillnew": { // cone slalom + run line
                    float[] xs = {0.22f, 0.40f, 0.58f, 0.76f};
                    for (int i = 0; i < xs.length; i++) {
                        float y = h * (i % 2 == 0 ? 0.66f : 0.36f);
                        path.reset();
                        path.moveTo(w * xs[i], y - 7 * u);
                        path.lineTo(w * xs[i] - 5 * u, y + 5 * u);
                        path.lineTo(w * xs[i] + 5 * u, y + 5 * u);
                        path.close();
                        c.drawPath(path, p);
                    }
                    arrow(c, w * 0.16f, h * 0.82f, w * 0.86f,
                            h * 0.22f, u);
                    break;
                }
                case "coach": { // dialogue arcs over one point
                    for (int i = 0; i < 3; i++) {
                        float rad = Math.min(w, h) * (0.16f + 0.13f * i);
                        arcRect.set(w / 2f - rad, h * 0.78f - rad,
                                w / 2f + rad, h * 0.78f + rad);
                        c.drawArc(arcRect, 200f, 140f, false, p);
                    }
                    disc(c, w / 2f, h * 0.78f, 4f * u, true, u);
                    break;
                }
                case "library": { // shelf of drill spines
                    c.drawLine(l, b, r, b, p);
                    float[] xs = {0.18f, 0.32f, 0.46f, 0.62f, 0.76f};
                    float[] hs = {0.44f, 0.58f, 0.38f, 0.52f, 0.46f};
                    for (int i = 0; i < xs.length; i++) {
                        c.drawRect(w * xs[i], h * (0.84f - hs[i]),
                                w * (xs[i] + 0.09f), b, p);
                    }
                    break;
                }
                case "notebook": { // ruled page, margin line
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(w * 0.26f, t, w * 0.26f, b, p);
                    for (int i = 1; i <= 3; i++) {
                        float y = t + (b - t) * i / 4f;
                        c.drawLine(w * 0.34f, y, w * 0.82f, y, p);
                    }
                    disc(c, w * 0.18f, h * 0.38f, 3f * u, true, u);
                    break;
                }
                case "problem": { // blocked lane, one open lane
                    c.drawRect(l, t, r, b, p);
                    disc(c, w * 0.30f, h * 0.50f, 4f * u, true, u);
                    disc(c, w * 0.52f, h * 0.38f, 4f * u, false, u);
                    disc(c, w * 0.52f, h * 0.62f, 4f * u, false, u);
                    c.drawLine(w * 0.46f, h * 0.32f, w * 0.58f,
                            h * 0.44f, p);
                    c.drawLine(w * 0.58f, h * 0.32f, w * 0.46f,
                            h * 0.44f, p);
                    arrow(c, w * 0.34f, h * 0.66f, w * 0.80f,
                            h * 0.78f, u);
                    disc(c, w * 0.84f, h * 0.50f, 4f * u, false, u);
                    break;
                }
                case "weekload": { // the week's real load bars
                    c.drawLine(l, b, r, b, p);
                    float[] bars = values == null || values.length == 0
                            ? new float[]{0.3f, 0.8f, 0.5f, 1f,
                                    0.4f, 0.2f} : values;
                    float slot = (r - l) / bars.length;
                    for (int i = 0; i < bars.length; i++) {
                        float bh = (b - t) * Math.max(0.06f,
                                Math.min(1f, bars[i]));
                        c.drawRect(l + slot * i + slot * 0.18f,
                                b - bh, l + slot * (i + 1)
                                        - slot * 0.18f, b, p);
                    }
                    break;
                }
                case "strength": { // duel: two discs, one ball
                    c.drawLine(w / 2f, t, w / 2f, b, p);
                    disc(c, w * 0.36f, h * 0.50f, 7f * u, true, u);
                    disc(c, w * 0.64f, h * 0.50f, 7f * u, false, u);
                    disc(c, w / 2f, h * 0.50f, 3f * u, true, u);
                    break;
                }
                case "endurance": { // long game: full pitch runs
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(w / 2f, t, w / 2f, b, p);
                    arrow(c, w * 0.18f, h * 0.72f, w * 0.82f,
                            h * 0.72f, u);
                    arrow(c, w * 0.82f, h * 0.36f, w * 0.18f,
                            h * 0.36f, u);
                    break;
                }
                case "speed": { // sprint lines into space
                    for (int i = 0; i < 3; i++) {
                        float y = h * (0.32f + 0.18f * i);
                        c.drawLine(l, y, w * (0.52f + 0.10f * i),
                                y, p);
                    }
                    arrow(c, w * 0.58f, h * 0.68f, w * 0.86f,
                            h * 0.30f, u);
                    disc(c, w * 0.88f, h * 0.26f, 3.5f * u,
                            true, u);
                    break;
                }
                case "activation": { // rising arc, light discs
                    arcRect.set(l, h * 0.10f, r, h * 1.05f);
                    c.drawArc(arcRect, 200f, 140f, false, p);
                    disc(c, w * 0.30f, h * 0.72f, 3.5f * u,
                            false, u);
                    disc(c, w * 0.50f, h * 0.58f, 3.5f * u,
                            false, u);
                    disc(c, w * 0.70f, h * 0.72f, 3.5f * u,
                            true, u);
                    break;
                }
                case "matchday": { // centre circle, both blocks
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(w / 2f, t, w / 2f, b, p);
                    c.drawCircle(w / 2f, h / 2f,
                            Math.min(w, h) * 0.18f, p);
                    disc(c, w * 0.24f, h * 0.38f, 3.5f * u,
                            true, u);
                    disc(c, w * 0.24f, h * 0.62f, 3.5f * u,
                            true, u);
                    disc(c, w * 0.76f, h * 0.38f, 3.5f * u,
                            false, u);
                    disc(c, w * 0.76f, h * 0.62f, 3.5f * u,
                            false, u);
                    break;
                }
                case "recovery": { // low bars, review page
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(w * 0.26f, t, w * 0.26f, b, p);
                    for (int i = 1; i <= 2; i++) {
                        float y = t + (b - t) * i / 3f;
                        c.drawLine(w * 0.34f, y, w * 0.66f, y, p);
                    }
                    disc(c, w * 0.80f, h * 0.66f, 4f * u,
                            false, u);
                    break;
                }
                case "nearpost": { // corner arc to the near post
                    c.drawRect(w * 0.55f, t, r, b, p);
                    c.drawLine(w * 0.55f, h * 0.34f, r,
                            h * 0.34f, p);
                    arcRect.set(l, h * 0.06f, w * 0.92f,
                            h * 0.94f);
                    c.drawArc(arcRect, 300f, 80f, false, p);
                    disc(c, w * 0.66f, h * 0.30f, 4f * u,
                            true, u);
                    disc(c, w * 0.18f, h * 0.82f, 3.5f * u,
                            false, u);
                    break;
                }
                case "edgeball": { // second ball at the box edge
                    c.drawRect(w * 0.45f, t, r, b, p);
                    c.drawLine(w * 0.45f, h * 0.30f, r,
                            h * 0.30f, p);
                    disc(c, w * 0.72f, h * 0.52f, 4f * u,
                            false, u);
                    arrow(c, w * 0.66f, h * 0.46f, w * 0.30f,
                            h * 0.78f, u);
                    disc(c, w * 0.24f, h * 0.82f, 4f * u,
                            true, u);
                    break;
                }
                case "hybrid": { // near-post run + edge ball
                    c.drawRect(w * 0.50f, t, r, b, p);
                    arcRect.set(l, h * 0.06f, w * 0.88f,
                            h * 0.94f);
                    c.drawArc(arcRect, 300f, 70f, false, p);
                    disc(c, w * 0.62f, h * 0.32f, 4f * u,
                            true, u);
                    disc(c, w * 0.30f, h * 0.80f, 4f * u,
                            false, u);
                    arrow(c, w * 0.36f, h * 0.74f, w * 0.58f,
                            h * 0.52f, u);
                    break;
                }
                case "closing": { // loop back to the session
                    arcRect.set(w * 0.22f, h * 0.14f,
                            w * 0.78f, h * 0.86f);
                    c.drawArc(arcRect, 40f, 300f, false, p);
                    arrow(c, w * 0.72f, h * 0.24f, w * 0.84f,
                            h * 0.38f, u);
                    disc(c, w / 2f, h / 2f, 4f * u, true, u);
                    break;
                }
                case "pressing": { // three converge on the ball
                    disc(c, w * 0.30f, h * 0.30f, 4f * u, true, u);
                    disc(c, w * 0.30f, h * 0.70f, 4f * u, true, u);
                    disc(c, w * 0.52f, h * 0.50f, 4f * u, true, u);
                    disc(c, w * 0.74f, h * 0.50f, 4.5f * u, false, u);
                    arrow(c, w * 0.36f, h * 0.34f, w * 0.66f,
                            h * 0.46f, u);
                    arrow(c, w * 0.36f, h * 0.66f, w * 0.66f,
                            h * 0.54f, u);
                    break;
                }
                case "rondo": { // square, corners keep, centre hunts
                    c.drawRect(w * 0.24f, t, w * 0.76f, b, p);
                    disc(c, w * 0.24f, t, 4f * u, true, u);
                    disc(c, w * 0.76f, t, 4f * u, true, u);
                    disc(c, w * 0.24f, b, 4f * u, true, u);
                    disc(c, w * 0.76f, b, 4f * u, true, u);
                    disc(c, w / 2f, h / 2f, 4f * u, false, u);
                    c.drawLine(w * 0.24f, t, w * 0.76f, b, p);
                    break;
                }
                case "finishing": { // goal frame, ball arrow in
                    c.drawRect(w * 0.62f, h * 0.24f, r, h * 0.76f, p);
                    c.drawLine(w * 0.62f, h * 0.24f, w * 0.74f,
                            h * 0.36f, p);
                    c.drawLine(w * 0.74f, h * 0.36f, w * 0.74f,
                            h * 0.64f, p);
                    c.drawLine(w * 0.74f, h * 0.64f, w * 0.62f,
                            h * 0.76f, p);
                    disc(c, w * 0.24f, h * 0.68f, 4f * u, false, u);
                    arrow(c, w * 0.30f, h * 0.64f, w * 0.80f,
                            h * 0.40f, u);
                    break;
                }
                case "defending": { // back line holds, shield arc
                    c.drawRect(l, t, r, b, p);
                    for (int i = 0; i < 4; i++) {
                        disc(c, w * (0.30f + 0.13f * i), h * 0.62f,
                                4f * u, true, u);
                    }
                    arcRect.set(w * 0.20f, h * 0.18f, w * 0.80f,
                            h * 0.86f);
                    c.drawArc(arcRect, 200f, 140f, false, p);
                    disc(c, w / 2f, h * 0.30f, 3.5f * u, false, u);
                    break;
                }
                case "gap": { // unallocated: empty frame, one point
                    c.drawLine(l, t, w * 0.38f, t, p);
                    c.drawLine(w * 0.62f, t, r, t, p);
                    c.drawLine(l, b, w * 0.38f, b, p);
                    c.drawLine(w * 0.62f, b, r, b, p);
                    c.drawLine(l, t, l, b, p);
                    c.drawLine(r, t, r, b, p);
                    disc(c, w / 2f, h / 2f, 3.5f * u, false, u);
                    break;
                }
                case "over": { // bars crossing the target line
                    c.drawLine(l, h * 0.34f, r, h * 0.34f, p);
                    c.drawLine(l, b, r, b, p);
                    float[] hs = {0.30f, 0.62f, 0.44f};
                    for (int i = 0; i < hs.length; i++) {
                        float x = w * (0.24f + 0.22f * i);
                        c.drawRect(x, b - h * hs[i], x + w * 0.12f,
                                b, p);
                    }
                    break;
                }
                case "breakpress": { // lane through the press line
                    float[] xs = {0.28f, 0.50f, 0.72f};
                    for (float x : xs) disc(c, w * x, h * 0.38f,
                            4f * u, false, u);
                    c.drawLine(l, h * 0.38f, r, h * 0.38f, p);
                    disc(c, w * 0.39f, h * 0.78f, 3.5f * u, true, u);
                    arrow(c, w * 0.39f, h * 0.78f, w * 0.39f,
                            h * 0.18f, u);
                    break;
                }
                case "compact": { // narrow block, lines close
                    c.drawRect(w * 0.34f, t, w * 0.66f, b, p);
                    c.drawLine(w * 0.34f, h * 0.38f, w * 0.66f,
                            h * 0.38f, p);
                    c.drawLine(w * 0.34f, h * 0.62f, w * 0.66f,
                            h * 0.62f, p);
                    disc(c, w * 0.50f, h * 0.50f, 3.5f * u, true, u);
                    disc(c, l, h * 0.50f, 3.5f * u, false, u);
                    disc(c, r, h * 0.50f, 3.5f * u, false, u);
                    break;
                }
                case "buildup": { // back line, arrows step up
                    disc(c, w * 0.24f, h * 0.72f, 4f * u, true, u);
                    disc(c, w * 0.50f, h * 0.78f, 4f * u, true, u);
                    disc(c, w * 0.76f, h * 0.72f, 4f * u, true, u);
                    arrow(c, w * 0.24f, h * 0.68f, w * 0.40f,
                            h * 0.34f, u);
                    arrow(c, w * 0.76f, h * 0.68f, w * 0.60f,
                            h * 0.34f, u);
                    disc(c, w * 0.50f, h * 0.26f, 3.5f * u, false, u);
                    break;
                }
                case "overlap": { // wing run around the holder
                    disc(c, w * 0.36f, h * 0.62f, 4f * u, true, u);
                    disc(c, w * 0.62f, h * 0.62f, 4f * u, false, u);
                    arcRect.set(w * 0.20f, h * 0.14f, w * 0.86f,
                            h * 0.86f);
                    c.drawArc(arcRect, 140f, 190f, false, p);
                    arrow(c, w * 0.80f, h * 0.30f, w * 0.86f,
                            h * 0.20f, u);
                    break;
                }
                case "switching": { // diagonal to the far side
                    disc(c, l, h * 0.78f, 4f * u, true, u);
                    disc(c, w * 0.50f, h * 0.50f, 3.5f * u, false, u);
                    disc(c, r, h * 0.22f, 4f * u, true, u);
                    arrow(c, l, h * 0.74f, r, h * 0.26f, u);
                    c.drawLine(l, t, l, b, p);
                    c.drawLine(r, t, r, b, p);
                    break;
                }
                case "thirdman": { // triangle, third receives
                    disc(c, w * 0.22f, h * 0.72f, 4f * u, true, u);
                    disc(c, w * 0.56f, h * 0.34f, 4f * u, false, u);
                    disc(c, w * 0.82f, h * 0.72f, 4f * u, true, u);
                    c.drawLine(w * 0.22f, h * 0.72f, w * 0.56f,
                            h * 0.34f, p);
                    arrow(c, w * 0.56f, h * 0.38f, w * 0.80f,
                            h * 0.68f, u);
                    break;
                }
                case "scanning": { // shoulder-check arcs
                    disc(c, w * 0.50f, h * 0.56f, 4.5f * u, true, u);
                    arcRect.set(w * 0.22f, h * 0.10f, w * 0.78f,
                            h * 0.92f);
                    c.drawArc(arcRect, 200f, 110f, false, p);
                    arcRect.set(w * 0.30f, h * 0.20f, w * 0.70f,
                            h * 0.82f);
                    c.drawArc(arcRect, 215f, 90f, false, p);
                    disc(c, l, h * 0.30f, 3f * u, false, u);
                    disc(c, r, h * 0.30f, 3f * u, false, u);
                    break;
                }
                case "overload": { // three against two, spare free
                    disc(c, w * 0.20f, h * 0.34f, 4f * u, true, u);
                    disc(c, w * 0.20f, h * 0.70f, 4f * u, true, u);
                    disc(c, w * 0.84f, h * 0.52f, 4f * u, true, u);
                    disc(c, w * 0.52f, h * 0.34f, 4f * u, false, u);
                    disc(c, w * 0.52f, h * 0.70f, 4f * u, false, u);
                    arrow(c, w * 0.26f, h * 0.52f, w * 0.78f,
                            h * 0.52f, u);
                    break;
                }
                case "journey": { // day path, real stop states
                    float[] states = values == null
                            || values.length < 4
                            ? new float[]{0f, 0f, 0f, 0f} : values;
                    float[] xs = {0.16f, 0.38f, 0.62f, 0.84f};
                    float[] ys = {0.68f, 0.38f, 0.62f, 0.34f};
                    for (int i = 0; i < 3; i++) {
                        c.drawLine(w * xs[i], h * ys[i],
                                w * xs[i + 1], h * ys[i + 1], p);
                    }
                    for (int i = 0; i < 4; i++) {
                        float rad = states[i] == 0.5f
                                ? 7f * u : 4.5f * u;
                        disc(c, w * xs[i], h * ys[i], rad,
                                states[i] >= 1f, u);
                    }
                    break;
                }
                case "journeylesson": { // page, marked line
                    c.drawRect(w * 0.30f, t, w * 0.70f, b, p);
                    c.drawLine(w * 0.40f, h * 0.38f,
                            w * 0.60f, h * 0.38f, p);
                    c.drawLine(w * 0.40f, h * 0.56f,
                            w * 0.60f, h * 0.56f, p);
                    disc(c, w * 0.50f, h * 0.74f, 3.5f * u,
                            true, u);
                    break;
                }
                case "journeymatch": { // centre, kick-off
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(w / 2f, t, w / 2f, b, p);
                    c.drawCircle(w / 2f, h / 2f,
                            Math.min(w, h) * 0.16f, p);
                    disc(c, w / 2f, h / 2f, 3.5f * u, true, u);
                    break;
                }
                case "journeydecision": { // fork, one way taken
                    disc(c, w * 0.20f, h * 0.50f, 4f * u,
                            true, u);
                    arrow(c, w * 0.26f, h * 0.46f,
                            w * 0.80f, h * 0.26f, u);
                    c.drawLine(w * 0.26f, h * 0.54f,
                            w * 0.78f, h * 0.74f, p);
                    disc(c, w * 0.84f, h * 0.24f, 4f * u,
                            false, u);
                    disc(c, w * 0.84f, h * 0.76f, 4f * u,
                            false, u);
                    break;
                }
                case "journeydebrief": { // loop back, noted
                    arcRect.set(w * 0.24f, h * 0.16f,
                            w * 0.76f, h * 0.84f);
                    c.drawArc(arcRect, 40f, 300f, false, p);
                    c.drawLine(w * 0.42f, h * 0.44f,
                            w * 0.58f, h * 0.44f, p);
                    c.drawLine(w * 0.42f, h * 0.60f,
                            w * 0.58f, h * 0.60f, p);
                    disc(c, w / 2f, h * 0.52f, 3f * u,
                            true, u);
                    break;
                }
                case "guided": { // traced route, guide discs
                    float[] xs = {0.18f, 0.40f, 0.62f, 0.84f};
                    for (int i = 0; i < xs.length; i++) {
                        float y = i % 2 == 0 ? 0.68f : 0.34f;
                        disc(c, w * xs[i], h * y, 4f * u,
                                i == 0, u);
                        if (i > 0) {
                            float py = (i - 1) % 2 == 0
                                    ? 0.68f : 0.34f;
                            c.drawLine(w * xs[i - 1], h * py,
                                    w * xs[i], h * y, p);
                        }
                    }
                    break;
                }
                case "constrained": { // run inside the band
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(l, h * 0.36f, r, h * 0.36f, p);
                    c.drawLine(l, h * 0.64f, r, h * 0.64f, p);
                    arrow(c, w * 0.20f, h * 0.50f,
                            w * 0.80f, h * 0.50f, u);
                    disc(c, w * 0.50f, h * 0.50f, 4f * u,
                            true, u);
                    break;
                }
                case "free": { // open pitch, own route
                    c.drawRect(l, t, r, b, p);
                    arcRect.set(w * 0.14f, h * 0.18f,
                            w * 0.86f, h * 1.02f);
                    c.drawArc(arcRect, 200f, 140f, false, p);
                    disc(c, w * 0.24f, h * 0.74f, 4f * u,
                            true, u);
                    disc(c, w * 0.76f, h * 0.38f, 4f * u,
                            false, u);
                    break;
                }
                case "reveal": { // frame opening on the point
                    c.drawLine(l, t, w * 0.40f, t, p);
                    c.drawLine(w * 0.60f, t, r, t, p);
                    c.drawLine(l, b, w * 0.40f, b, p);
                    c.drawLine(w * 0.60f, b, r, b, p);
                    c.drawLine(l, t, l, b, p);
                    c.drawLine(r, t, r, b, p);
                    disc(c, w / 2f, h / 2f, 5f * u, true, u);
                    break;
                }
                case "rubric": { // real score bars, full line
                    float[] bars = values == null
                            || values.length == 0
                            ? new float[]{0.5f} : values;
                    c.drawLine(l, t, r, t, p);
                    c.drawLine(l, b, r, b, p);
                    float slot = (r - l) / bars.length;
                    for (int i = 0; i < bars.length; i++) {
                        float bh = (b - t) * Math.max(0.06f,
                                Math.min(1f, bars[i]));
                        c.drawRect(l + slot * i + slot * 0.22f,
                                b - bh, l + slot * (i + 1)
                                        - slot * 0.22f, b, p);
                    }
                    break;
                }
                default: { // constraint: pitch box, narrowed band
                    c.drawRect(l, t, r, b, p);
                    c.drawLine(w * 0.38f, t, w * 0.38f, b, p);
                    c.drawLine(w * 0.62f, t, w * 0.62f, b, p);
                    disc(c, w * 0.50f, h * 0.50f, 4f * u, true, u);
                    disc(c, w * 0.24f, h * 0.36f, 4f * u, false, u);
                    disc(c, w * 0.76f, h * 0.64f, 4f * u, false, u);
                    arrow(c, w * 0.24f, h * 0.64f, w * 0.44f,
                            h * 0.54f, u);
                    break;
                }
            }
        }
    }

    /**
     * The painted board (iteration 17): native pitch line-work
     * and formation discs, drawn over the hero photo inside
     * the mat (hub) and across the session cover's lower band.
     * No asset, so it can never stub to a void; transparent
     * violet wash keeps a real photo readable under it.
     * Lavender/white only -- gold stays spent once, on the
     * primary arrow. Decorative for TalkBack, never a target.
     */
    static final class BoardPainting extends View {
        private final android.graphics.Paint p =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF oval =
                new android.graphics.RectF();
        // Home 4-3-3 (left) and away block (right), fractions
        // of the painting; lowest dot stays above the mat edge.
        private static final float[][] HOME = {
                {0.06f, 0.50f}, {0.20f, 0.18f}, {0.18f, 0.40f},
                {0.18f, 0.62f}, {0.20f, 0.84f}, {0.34f, 0.30f},
                {0.32f, 0.52f}, {0.34f, 0.74f}, {0.46f, 0.16f},
                {0.48f, 0.50f}, {0.46f, 0.86f}};
        private static final float[][] AWAY = {
                {0.94f, 0.50f}, {0.80f, 0.24f}, {0.78f, 0.48f},
                {0.78f, 0.72f}, {0.80f, 0.88f}, {0.66f, 0.38f},
                {0.66f, 0.64f}};

        BoardPainting(android.content.Context c) {
            super(c);
            setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            setClickable(false);
            setFocusable(false);
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            float u = getResources().getDisplayMetrics().density;
            int fg = TrequoWorld.CREATE.fg;
            // Violet wash: a stub photo's blank ground becomes
            // the painted pitch plane; a real photo is graded,
            // not hidden.
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(MockUi.alpha(TrequoWorld.CREATE.bg, 0.42f));
            c.drawRect(0, 0, w, h, p);
            // Pitch line-work, inset from the mat.
            float l = w * 0.04f, r = w * 0.96f;
            float t = h * 0.07f, b = h * 0.93f;
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, 1.4f * u));
            p.setColor(MockUi.alpha(fg, 0.75f));
            c.drawRect(l, t, r, b, p);
            c.drawLine(w / 2f, t, w / 2f, b, p);
            float cr = Math.min(w, h) * 0.16f;
            c.drawCircle(w / 2f, h / 2f, cr, p);
            float boxW = w * 0.13f, boxH = h * 0.46f;
            c.drawRect(l, (h - boxH) / 2f, l + boxW,
                    (h + boxH) / 2f, p);
            c.drawRect(r - boxW, (h - boxH) / 2f, r,
                    (h + boxH) / 2f, p);
            float sixW = w * 0.055f, sixH = h * 0.24f;
            c.drawRect(l, (h - sixH) / 2f, l + sixW,
                    (h + sixH) / 2f, p);
            c.drawRect(r - sixW, (h - sixH) / 2f, r,
                    (h + sixH) / 2f, p);
            // One run arrow, home winger into the half-space.
            p.setColor(MockUi.alpha(fg, 0.9f));
            p.setStrokeWidth(Math.max(1f, 1.8f * u));
            float ax = w * 0.46f, ay = h * 0.16f;
            float bx = w * 0.60f, by = h * 0.30f;
            c.drawLine(ax, ay, bx, by, p);
            c.drawLine(bx, by, bx - 9 * u, by - 1 * u, p);
            c.drawLine(bx, by, bx - 2 * u, by - 9 * u, p);
            // Discs: home lavender-white, away violet ringed.
            float rad = Math.max(5 * u, h * 0.038f);
            for (float[] d : HOME) {
                p.setStyle(android.graphics.Paint.Style.FILL);
                p.setColor(MockUi.alpha(fg, 0.95f));
                c.drawCircle(d[0] * w, d[1] * h, rad, p);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, u));
                p.setColor(MockUi.alpha(TrequoWorld.CREATE.bg, 0.85f));
                c.drawCircle(d[0] * w, d[1] * h, rad, p);
            }
            for (float[] d : AWAY) {
                p.setStyle(android.graphics.Paint.Style.FILL);
                p.setColor(MockUi.alpha(TrequoWorld.CREATE.bg, 0.92f));
                c.drawCircle(d[0] * w, d[1] * h, rad, p);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, 1.4f * u));
                p.setColor(MockUi.alpha(fg, 0.9f));
                c.drawCircle(d[0] * w, d[1] * h, rad, p);
            }
            oval.setEmpty();
        }
    }

    private void open(View tile, String description, String page) {
        tile.setClickable(true);
        TrequoA11y.buttonRole(tile);
        tile.setFocusable(true);
        tile.setContentDescription(description);
        tile.setOnClickListener(v -> go.to(page));
        TrequoTheme.pressFeedback(tile);
    }
}
