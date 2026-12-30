package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Analyse world for the Study index (VIDEO-CHECK 2026-12-21, gap 6):
 * the rendered "analyse" audit page is this screen (the alias lands
 * on Study), and it was card-on-page — masthead, chip row, bordered
 * pitch card with its caption clipped by the dock. The Awwwards
 * grammar the analysehome tab already has (MockAnalyse) now leads
 * Study too: the film is the page, one ringed landmark subject,
 * hard type occlusion, and the story's real figures anchored to
 * landmarks instead of a stat row inside a card.
 *
 * <p>Data honesty: every figure is passed in from the loaded sample
 * (pass share, passes, full time, all counted by MatchLabScreen
 * from the bundled StatsBomb asset). When the sample is not loaded
 * the caller passes nulls and no figure is drawn — nothing is
 * invented to fill the world. Figures are match-level and labelled
 * as such; the landmark is their composition anchor (they travel
 * with the world through the two-push camera), not a claim about
 * the ringed player.
 *
 * <p>Geometry mirrors MockAnalyse so the two Analyse surfaces read
 * as one system: full-bleed 0.80-viewport world, photo focus on the
 * subject pivot, tracks + ring glow scaling about that pivot,
 * one foot stack (title, story, controls; UI lane B removed the
 * occluder and per-scale magic margins), data blocks staggering
 * 250ms apart from the push-1 landing. The next section peeks below
 * the world; nothing settled sits under the dock.
 */
final class AnalyseStudyWorld {
    private AnalyseStudyWorld() {
    }

    private static final TrequoWorld W = TrequoWorld.ANALYSE;

    /** Genre: Exhibit/Atmosphere only (2026-12-30 exact-head
     *  judge): gold once = the frame hairline painted by
     *  AnalyseExhibitRoom, nothing else. No gold Story slab
     *  (1.85% of frame), no gold number/action; verdict first,
     *  the counted number labelled as a museum plaque, every
     *  figure/label/chrome in lavender white or muted. The
     *  pitch photo keeps near-true colour (no violet wash);
     *  the bottom scrim alone carries type contrast. GOLD is
     *  kept only for MockAnalyse's play disc (analysehome's
     *  one gold); this world paints none of it. */
    static final int GOLD = TrequoWorld.HOME.accent; // gold token
    static final float HERO_DESAT = 0.88f, HERO_LIFT = 0.94f; // green photo killed: near-mono violet-grey film, plaque label carries the meaning
    /** Figure value shrink floor (sp): autosize stops here, the
     *  counted token wraps never and clips never. */
    static final int FIGURE_VALUE_FLOOR_SP = 24;
    /** Frame margin + inter-figure gap reserved by the collision
     *  guard: 12 + 12 margins, 12 between the two boxes. */
    static final int FIGURE_GUTTER_DP = 36;

    /** Figure box the slots are clamped for (value + label, glass). */
    static final int FIGURE_W_DP = 148;
    static final int FIGURE_H_DP = 72; // layout: 40sp numeral + micro label
    /** Figure anchor offsets (dp) from their landmarks. CI978
     *  rd-new-analyse (411x713dp world, subject 238,293, player2
     *  284,342): the old offsets still put the ring through the
     *  share label and the passes figure -- the 148dp passes box
     *  clamped left to 251dp, deep inside the ring. With the
     *  0.125H ring (r=89dp, top 204dp): share -176dp settles
     *  117..171dp, wholly above the ring; passes uses a narrower
     *  118dp box (value "554-292" fits, label wraps as before)
     *  at +34/-180dp, settling x=282..400dp, y=162..216dp, right
     *  of every ring point at those heights. Both stay clear of
     *  leader (151,247) and player2 trail (322,310). */
    static final int SHARE_OFFSET_X_DP = -FIGURE_W_DP - 18;
    static final int SHARE_OFFSET_Y_DP = -176;
    static final int PASSES_FIGURE_W_DP = 118;
    static final int PASSES_OFFSET_X_DP = 34;
    static final int PASSES_OFFSET_Y_DP = -168;
    /** Figures never enter the title/controls zone at the world foot. */
    // Renders-943: 196dp was controls-only; the two-line 76sp title
    // box (120dp foot margin + kicker + ~190dp display) tops out
    // ~376dp above the foot, so the passes figure below player2
    // (bottom 420dp on a 713dp world) struck "Read the" and its
    // label was halved by the display glyphs. 336dp keeps figure
    // bottoms above the kicker line with margin at every height.
    static final int TITLE_ZONE_DP = 336;
    /** First-viewport reserve below the world: session line (48dp)
     *  + journey pill row (48dp) + next-card top margin (4dp) +
     *  the whole 96dp next card, so all of it clears the
     *  floating dock in the settled first frame. Run-867: world at
     *  0.80H pushed the pill row behind the dock. CI978/987 seam:
     *  at 104 the card top sat ~8dp above the dock top -- a sliced
     *  border with ~248px of card hidden under the dock; the 172
     *  peek still slid a purple card under it (rd-new-analyse).
     *  The next card is now a compact world-token row (~87dp at
     *  1.0x) and the reserve holds it whole. The dock itself is
     *  counted once, in HeroState.dockClearDp -- no double reserve.
     *  Cost: world 627 -> 603dp at 411x891 (67.7%H); title,
     *  occluder and controls are foot-anchored and figures re-slot
     *  from the new height, so only the subject/ring scale moves. */
    // CI #1000 measured card bottom 24px (8dp) under dock top:
    // the compact card is ~104dp, not 96, so reserve 208.
    // UI lane B (2026-12-27): session row deleted from the index
    // (tabs + session + dock was triple chrome); reserve is now
    // journey 48 + whole next card ~104 + 8 breathing = 160, so
    // the film grows and the headline clears the dock by design.
    // Whole-screen redesign (owner 2026-12-28, refs 4/8/10): below
    // the world sit the journey index row (48) + the guided
    // next-match hairline row (~84) + the debrief row peek, whole
    // above the dock. 168 = 48 + 84 + 36 breathing/peek.
    // Proof matrix 2026-12-29 hard fail: reserving 168dp put the
    // journey tabs + Guided block above the fold (~37 words > 25)
    // and, at 320dp, squeezed the foot stack up into the kicker/
    // search chrome with the gold Story CTA below the fold. The
    // world now fills the first viewport (tabs/Guided scroll
    // below, hero words ~24 incl. dock, gold in frame at 320).
    static final int BELOW_WORLD_RESERVE_DP = 0;

    /** Hero height: the whole scroll viewport less dock air, so
     *  nothing worded peeks between hero foot and dock. Pure. */
    static int heroHeightDp(int windowDp) {
        return Math.max(0, windowDp - HeroState.dockClearDp());
    }
    /** Share figure slot: calm band under the kicker, clear of
     *  the ring, leader and trail that struck its label when it
     *  was landmark-anchored opposite the passes figure. */
    static final int SHARE_SLOT_X_DP = 20;
    static final int SHARE_SLOT_Y_DP = 92;
    /** Share is a quiet mono line, not a second numeral: two big
     *  figures (35% / 554-292) side by side in the top band read
     *  as a crowded stat row over the hero. The passes figure is
     *  the screen's one number (premium restraint above). */
    static final int SHARE_VALUE_SP = 12;
    /** Passes numeral: the plaque's one huge number, lavender
     *  white under its label (gold stays in the frame only).
     *  It sits in the foot stack full-width, so 64sp cannot crowd
     *  the kicker band or collide with the share line. */
    static final int PASSES_VALUE_SP = 64;
    /** Whole-family exhibit redesign (2026-12-30): the foot is
     *  one centred museum plaque under the framed artwork, not
     *  a left-aligned stat stack. Reflection lives in the floor
     *  band directly under the frame (top offset + height =
     *  floor line), so no photo strip sits behind the verdict. */
    static final int PLAQUE_RULE_W_DP = 56;
    static final int REFLECTION_TOP_DP = 8;
    static final int REFLECTION_H_DP = 28;
    static final int FLOOR_LINE_DP = REFLECTION_TOP_DP + REFLECTION_H_DP;
    static final int STORY_HAIRLINE_W_DP = 120;

    /** Title-box bottom margin (dp) at a font scale. The story line is
     *  anchored at 84dp and wraps to two lines at XL font; with the
     *  title box fixed at 120dp the wrapped story struck through
     *  "game." (renders1122b rd-xl-analyse / rd-big-analyse-end).
     *  Grow the gap with the text instead of shrinking the display
     *  type the owner asked for. Pure. */
    static int titleBottomDp(float fontScale) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        // Renders 2026-12-26 (rd-xl-analyse exact head): +240 put
        // the title-box top above the world top -- place line and
        // "Read the" struck the kicker, figures and chrome discs.
        // Story top is ~262dp above the foot at XL, so +165
        // (bottom 285dp) clears it by ~23dp and keeps the title
        // ink below the kicker once the place line yields (below).
        return 120 + Math.round(165f * extra);
    }

    /** Story-line bottom margin (dp) at a font scale: the
     *  controls row below it roughly doubles at XL (pill + wrapped
     *  full-time figure), so the story foot rises with it instead
     *  of sitting at the fixed 84dp the figure wrapped into
     *  (rd-xl-analyse: "FRA 4-2" over "without the ball"). Pure. */
    static int storyBottomDp(float fontScale) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        return 84 + Math.round(90f * extra);
    }

    static int figureHeightDp(float fontScale) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        return FIGURE_H_DP + Math.round(70f * extra);
    }

    static int titleZoneDp(float fontScale) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        return TITLE_ZONE_DP + Math.round(165f * extra);
    }

    /** Vertical room for the anchored figures between the chrome/
     *  kicker band (84dp) and the title zone. At XL the zone leaves
     *  ~18dp of a 603dp world, so the slot clamp stacked both
     *  figures onto the kicker and chrome discs (rd-xl-analyse
     *  2026-12-26). Withheld there instead: the hero content
     *  description still speaks both counted values, and the
     *  full-time figure + story stay visible. Pure. */
    static boolean figuresFitVertically(float fontScale, int heroDp) {
        return heroDp - titleZoneDp(fontScale) - 84
                >= figureHeightDp(fontScale);
    }

    /** Anchored figures only where they can sit whole. The old
     *  guard hid them above 1.3x (rd-xl-analyse labels struck
     *  each other); the gutter cap below keeps both boxes whole
     *  and disjoint at XL instead, so the counted values stay
     *  visible. Pure. */
    static boolean figuresFit(float fontScale) {
        return figuresFit(fontScale, 411);
    }

    /** Collision guard, pure: both boxes plus the gutter fit the
     *  window whole, so the anchored figures cannot meet at
     *  320dp / XL / longer DE labels (labels wrap whole inside
     *  their box, values shrink to the floor). Figures stay
     *  visible at XL instead of vanishing above 1.3x. */
    static boolean figuresFit(float fontScale, int windowDp) {
        return windowDp >= 320 && fontScale <= 2.0f
                && figureWidthDp(FIGURE_W_DP, fontScale, windowDp)
                        + figureWidthDp(PASSES_FIGURE_W_DP, fontScale,
                                windowDp)
                        + FIGURE_GUTTER_DP <= windowDp;
    }

    /** Anchored-figure box width (dp): grows with font scale so a
     *  counted value ("554-292") never wraps mid-number at XL, capped
     *  with the gutter so two figures cannot meet. Pure. */
    static int figureWidthDp(int baseDp, float fontScale, int windowDp) {
        int grown = Math.round(baseDp * Math.max(1f, Math.min(1.6f, fontScale)));
        // Cap leaves the gutter: two capped boxes + margins + gap
        // still fit the window, so they cannot collide (the old
        // half-window cap let them meet in the middle at XL).
        int cap = Math.max(96, (windowDp - FIGURE_GUTTER_DP) / 2);
        return Math.min(grown, cap);
    }

    /**
     * Builds the world and adds it full-bleed to the activity body.
     * {@code passShare}/{@code passes}/{@code fullTime} are the
     * sample's counted figures, or null when it did not load.
     * {@code openStory} may be null (world not tappable then).
     */
    static void addTop(MainActivity a, String passShare, String passes,
                       String fullTime, Runnable openStory) {
        // EN+DE same slice: hero copy follows the Settings language
        // (silent English in DE was a section-D hard fail, proof
        // matrix 2026-12-28). Gold-once: the frame hairline only;
        // verdict/plaque/action are lavender-white.
        boolean german = AppLanguage.german(a);
        FrameLayout vid = new FrameLayout(a);
        vid.setTag("analyse-study-world");
        vid.setClipChildren(true);
        // Exhibit room (owner reference 2026-12-29, level not
        // copy): the floodlit stadium is the framed artwork in a
        // dark room -- mat/frame hairlines, lit side columns,
        // light pool and flipped floor reflection -- verdict
        // first on the floor below the frame, then the huge
        // number as a labelled plaque. Hero height and foot
        // stack geometry are unchanged.
        int widthDp = HeroState.windowWidthDp(a);
        float fontScale = a.getResources().getConfiguration().fontScale;
        int heroDp = heroHeightDp(HeroState.windowHeightDp(a));
        int insetDp = exhibitFrameInsetDp(widthDp);
        int reserveDp = exhibitFloorReserveDp(heroDp, fontScale);
        int frameTopPx = ShellInsets.lastTopPx + PremiumUi.dp(a, 64);
        vid.addView(new AnalyseExhibitRoom(a, PremiumUi.GROUND, W.fg,
                insetDp, frameTopPx, reserveDp, false),
                MockUi.fl(-1, -1));
        MockUi.Photo photo = MockUi.photo(a, "nightstadium", W)
                .focus(0.5f, 0.30f)
                .grade(HERO_DESAT, 0).lift(HERO_LIFT)
                .scrim(HeroState.scrimColors(W.bg, true), HeroState.SCRIM_POS);
        photo.setTag("analyse-study-photo");
        // Frame clip: the camera push scales the photo inside
        // the frame, never spilling over mat, wall or floor.
        FrameLayout frameClip = new FrameLayout(a);
        frameClip.setTag("analyse-study-frame");
        frameClip.setClipChildren(true);
        frameClip.addView(photo, MockUi.fl(-1, -1));
        FrameLayout.LayoutParams frameLp = MockUi.fl(-1, -1);
        frameLp.setMargins(PremiumUi.dp(a, insetDp), frameTopPx,
                PremiumUi.dp(a, insetDp), PremiumUi.dp(a, reserveDp));
        vid.addView(frameClip, frameLp);
        // Floor reflection: the artwork mirrored under the floor line,
        // quiet alpha, fading into the ground (painter bands).
        MockUi.Photo reflection = MockUi.photo(a, "nightstadium", W)
                .focus(0.5f, 0.30f)
                .grade(HERO_DESAT, 0).lift(HERO_LIFT);
        reflection.setTag("analyse-study-reflection");
        reflection.setScaleY(-1f);
        reflection.setAlpha(0.10f);
        reflection.setClickable(false);
        reflection.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        FrameLayout.LayoutParams reflLp = MockUi.fl(-1,
                PremiumUi.dp(a, REFLECTION_H_DP), Gravity.TOP);
        reflLp.setMargins(PremiumUi.dp(a, insetDp),
                PremiumUi.dp(a, heroDp - reserveDp
                        + REFLECTION_TOP_DP),
                PremiumUi.dp(a, insetDp), 0);
        vid.addView(reflection, reflLp);
        vid.addView(new AnalyseExhibitRoom(a, PremiumUi.GROUND, W.fg,
                insetDp, frameTopPx, reserveDp, true),
                MockUi.fl(-1, -1));

        // Floating chrome: story number + competition, avatar. The
        // old header/masthead rows are gone; this is the header.
        FrameLayout head = new FrameLayout(a);
        // One line, no orphan: "Match study" repeated the Analyse
        // tab and wrapped "FINAL" alone under the line
        // (renders-1141). TalkBack keeps the full line via the
        // content description below.
        TextView kicker = quietLabel(a,
                german ? "WM-Finale" : "WC final", W.fg);
        // CI978: the kicker ran under the SK avatar ("FINAL"
        // struck through). Reserve the avatar's 48dp + gap; the
        // line wraps whole (never ellipsised, LargerTextScanTest)
        // and TalkBack keeps the full line.
        kicker.setContentDescription(kicker.getContext().getString(R.string.cd_match_study_wc_final));
        // Sentence-case, untracked at every scale: the old tracked
        // caps pushed "FINAL" alone onto line 2 at XL.
        FrameLayout.LayoutParams kickerLp = MockUi.fl(-1, -2,
                Gravity.CENTER_VERTICAL | Gravity.START);
        kickerLp.setMargins(0, 0, PremiumUi.dp(a, PremiumUi.CHROME_PAIR_CLEAR_DP), 0); // clear chrome pair
        head.addView(kicker, kickerLp);
        // Profile entry is the shell top-chrome disc (26 Dec 2026).
        FrameLayout.LayoutParams hp = MockUi.fl(-1, -2, Gravity.TOP);
        hp.setMargins(PremiumUi.dp(a, 20), ShellInsets.lastTopPx + PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 12), 0);
        vid.addView(head, hp);

        // Window width/hero height computed with the exhibit
        // frame above (window, not display: LargerTextScanTest).
        int maxBottom = heroDp - titleZoneDp(fontScale);

        // Anchored data: pass share above-left of the ringed subject,
        // passes above-right of the second tracked player (cycle 3:
        // below-right put it inside the two-line title, renders-943;
        // cycle 4 offsets above lift both labels clear of ring,
        // leader and trail, renders-950, and the 24dp anchor-travel
        // clamp still cannot push either into the title zone).
        // Slots are
        // landmark fractions (figureSlotDp), translations follow the
        // push (anchorTranslationPx) — never frame-corner floats.
        List<View> data = new ArrayList<>();
        // Whole-screen redesign (ref 8): the counted passes are
        // the screen's one huge plaque number, set in the foot
        // stack under the verdict with a thin rule and one quiet
        // share line -- no anchored stat figures floating on the
        // photo, no crowded top band. Same counted values, same
        // tags and spoken text; autosize keeps the token whole at
        // 320dp/XL/DE instead of withholding it.
        View shareFig = null;
        View passesFig = null;
        LinearLayout numberBlock = null;
        if (passes != null) {
            numberBlock = MockUi.col(a);
            numberBlock.setGravity(Gravity.CENTER_HORIZONTAL);
            // Plaque rules above and below the huge number: the
            // counted figure reads as the exhibit plaque on the
            // floor under the framed stadium, not a stat card.
            View plaqueRule = new View(a);
            plaqueRule.setBackgroundColor(MockUi.alpha(W.fg, 0.55f));
            plaqueRule.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams plaqueLp = new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, PLAQUE_RULE_W_DP),
                    Math.max(1, PremiumUi.dp(a, 2)));
            plaqueLp.gravity = Gravity.CENTER_HORIZONTAL;
            plaqueLp.bottomMargin = PremiumUi.dp(a, 8);
            numberBlock.addView(plaqueRule, plaqueLp);
            // Plaque label: the bare "554-292" was unexplained at
            // exact head. Name what was counted and in which
            // order (CRO first, as spoken) above the numeral.
            TextView plaqueLabel = MockUi.mono(a, german
                    ? "P\u00E4sse \u00B7 CRO\u2013FRA"
                    : "Passes \u00B7 CRO\u2013FRA",
                    SHARE_VALUE_SP, W.fg);
            plaqueLabel.setTag("analyse-study-plaque-label");
            plaqueLabel.setGravity(Gravity.CENTER);
            plaqueLabel.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            plaqueLabel.setMaxLines(2);
            plaqueLabel.setEllipsize(null);
            plaqueLabel.setHyphenationFrequency(
                    android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            plaqueLabel.setShadowLayer(8f, 0f, 2f,
                    PremiumUi.HERO_SHADOW_80);
            plaqueLabel.setPadding(0, 0, 0, PremiumUi.dp(a, 4));
            numberBlock.addView(plaqueLabel);
            TextView num = MockUi.disp(a, passes, PASSES_VALUE_SP, W.fg);
            num.setTag("analyse-study-figure-passes");
            num.setGravity(Gravity.CENTER);
            num.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            num.setSingleLine(false);
            num.setMaxLines(1);
            num.setEllipsize(null);
            num.setText(passes);
            num.setFontFeatureSettings("tnum");
            num.setIncludeFontPadding(false);
            num.setLineSpacing(0f, 0.95f);
            // DIP, not SP: at XL font the SP number doubled and
            // the foot stack struck through the kicker band
            // (rd-xl-analyse 2026-12-28). 64dp is already huge;
            // the spoken description carries the value.
            // At XL the headline/story/controls already double;
            // a 64dp number on top struck through the kicker
            // (rd-xl-analyse). Step the number down there --
            // still the screen's one huge plaque figure.
            int numDp = fontScale > 1.3f ? 44 : PASSES_VALUE_SP;
            num.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,
                    numDp);
            num.setAutoSizeTextTypeUniformWithConfiguration(
                    28, numDp, 1,
                    android.util.TypedValue.COMPLEX_UNIT_DIP);
            num.setShadowLayer(12f, 0f, 3f, PremiumUi.HERO_SHADOW_80);
            num.setContentDescription((german ? "CRO\u2013FRA P\u00E4sse " : "CRO\u2013FRA passes ") + passes);
            numberBlock.addView(num);
            passesFig = num;
            // Thin rule under the number, closing the plaque.
            View rule = new View(a);
            rule.setBackgroundColor(MockUi.alpha(W.fg, 0.55f));
            rule.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, PLAQUE_RULE_W_DP),
                    Math.max(1, PremiumUi.dp(a, 2)));
            ruleLp.gravity = Gravity.CENTER_HORIZONTAL;
            ruleLp.topMargin = PremiumUi.dp(a, 8);
            ruleLp.bottomMargin = PremiumUi.dp(a, 8);
            numberBlock.addView(rule, ruleLp);
            // Above-fold words <=25 (22 EN incl. dock): the
            // plaque label above names the count, so the share
            // line only appears when it was actually counted.
            TextView share = passShare == null ? null
                    : MockUi.mono(a, "FRA " + passShare,
                            SHARE_VALUE_SP, W.fg);
            if (share != null) {
                share.setTag("analyse-study-figure-share");
                share.setGravity(Gravity.CENTER);
                share.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                share.setMaxLines(2);
                share.setEllipsize(null);
                share.setHyphenationFrequency(
                        android.text.Layout.HYPHENATION_FREQUENCY_NONE);
                share.setShadowLayer(8f, 0f, 2f,
                        PremiumUi.HERO_SHADOW_80);
                share.setContentDescription(
                        (german ? "FRA Passanteil " : "FRA pass share ")
                                + passShare);
                numberBlock.addView(share);
                shareFig = share;
            }
        }

        // Foot is ONE stack (verdict, plaque, controls)
        // bottom-anchored as a unit: children cannot overlap at
        // any scale and no silhouette cuts the descenders.
        // Place line joins via TalkBack only (text-heavy cut).
        LinearLayout titleBox = MockUi.col(a);
        titleBox.setTag("analyse-study-title");
        titleBox.setGravity(Gravity.CENTER_HORIZONTAL);
        titleBox.setContentDescription(
                "Luzhniki, Moscow, 15 July 2018");
        titleBox.setPadding(PremiumUi.dp(a, 20), 0,
                PremiumUi.dp(a, 20), PremiumUi.dp(a, 20));
        // Verdict first (genre gate): the sentence the exhibit
        // proves leads the foot stack, before the plaque. The
        // generic "Read the game." headline is cut -- it said
        // nothing the verdict does not, and its 3 words paid
        // for the plaque label inside the <=25 budget.
        TextView story = MockUi.disp(a, openStory != null
                ? (german ? "Frankreich gewann ohne Ball."
                        : "France won without the ball.")
                : (german ? "Geschichten, Werkzeuge und dein Spiel unten."
                        : "Stories, tools and your own match below."),
                44, W.fg);
        story.setTag("analyse-study-story");
        // Genre: huge serif verdict (Exhibit/Atmosphere), centred
        // as the plaque title under the artwork; sans read as a
        // cockpit headline at exact head.
        story.setTypeface(TrequoType.headlineUpright(a));
        story.setGravity(Gravity.CENTER);
        story.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        story.setMaxLines(2);
        story.setEllipsize(null);
        story.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        // DIP autosize: complete at 320dp/XL/DE, never clipped,
        // and the stack cannot grow into the kicker band.
        story.setAutoSizeTextTypeUniformWithConfiguration(
                28, 44, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        story.setLineSpacing(0f, 0.95f);
        story.setShadowLayer(12f, 0f, 3f, PremiumUi.HERO_SHADOW_67);
        story.setPadding(PremiumUi.dp(a, 8), PremiumUi.dp(a, 2),
                PremiumUi.dp(a, 8), PremiumUi.dp(a, 10));
        titleBox.addView(story);
        // Then the labelled plaque under the verdict.
        if (numberBlock != null) {
            LinearLayout.LayoutParams nbLp = new LinearLayout.LayoutParams(-1, -2);
            nbLp.bottomMargin = PremiumUi.dp(a, 10);
            titleBox.addView(numberBlock, nbLp);
        }

        // Controls row, frame-anchored above the occluder: full-time
        // figure as anchored type (no glass pill/card, same grammar
        // as the landmark figures), hairline text action beside it.
        LinearLayout ctl = MockUi.col(a);
        ctl.setTag("analyse-study-controls");
        ctl.setGravity(Gravity.CENTER_HORIZONTAL);
        ctl.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
        if (fullTime != null) {
            TextView ft = MockUi.mono(a, "FRA " + fullTime + " CRO", 12, W.fg);
            ft.setTag("analyse-study-figure-fulltime");
            ft.setGravity(Gravity.CENTER);
            ft.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            ft.setPadding(PremiumUi.dp(a, 2), PremiumUi.dp(a, 4),
                    PremiumUi.dp(a, 2), PremiumUi.dp(a, 4));
            ft.setShadowLayer(8f, 0f, 2f, PremiumUi.HERO_SHADOW_80);
            // Renderfix 2026-12-25: at XL the weighted figure
            // wrapped to three stacked fragments ("FRA / 4-2 /
            // CRO - FT") and grew up into the story line. Two
            // lines max, auto-sized down only as far as needed
            // to keep the counted score whole on those lines.
            ft.setMaxLines(2);
            ft.setEllipsize(null);
            ft.setAutoSizeTextTypeUniformWithConfiguration(
                    10, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            // The figure is the flexible child (was wrap-content +
            // a weighted spacer): since the chip went 10->12sp, at
            // 1.3x font scale figure (~184dp) + chip (~159dp) +
            // 40dp row padding overran the row and pushed
            // "OPEN STORY" past the right edge (CI #974
            // LargerTextScanTest). Weighted, the figure takes the
            // space the chip leaves and wraps its own second line
            // instead of evicting the action; at 1.0x it still
            // sits on one line at the left, chip at the right.
            LinearLayout.LayoutParams ftLp =
                    new LinearLayout.LayoutParams(-2, -2);
            ftLp.gravity = Gravity.CENTER_HORIZONTAL;
            ftLp.bottomMargin = PremiumUi.dp(a, 12);
            ctl.addView(ft, ftLp);
        }
        if (openStory != null) {
            // Hairline/text action, not a gold slab: gold is
            // spent once on the frame hairline (the filled
            // Story pill alone was 1.85% gold at exact head).
            // Lavender-white label over a quiet hairline; the
            // whole hero is the tap target, so this stays
            // decorative for TalkBack (hero description already
            // says "Open the story") and keeps a 48dp height.
            LinearLayout open = MockUi.col(a);
            open.setTag("analyse-study-open");
            open.setClickable(false);
            open.setFocusable(false);
            open.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            open.setMinimumHeight(PremiumUi.dp(a, 48));
            open.setGravity(Gravity.CENTER_HORIZONTAL);
            open.setPadding(0, 0, 0, 0);
            View hairline = new View(a);
            hairline.setBackgroundColor(MockUi.alpha(W.fg, 0.55f));
            hairline.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams hairLp = new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, STORY_HAIRLINE_W_DP),
                    Math.max(1, PremiumUi.dp(a, 2)));
            hairLp.gravity = Gravity.CENTER_HORIZONTAL;
            hairLp.bottomMargin = PremiumUi.dp(a, 8);
            open.addView(hairline, hairLp);
            TextView openLabel = MockUi.sans(a, german
                    ? "\u00D6ffnen \u2192" : "Story \u2192",
                    17, W.fg, true);
            openLabel.setTag("analyse-study-open-label");
            openLabel.setGravity(Gravity.CENTER);
            openLabel.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            openLabel.setEllipsize(null);
            openLabel.setSingleLine(false);
            openLabel.setMaxLines(2);
            openLabel.setHyphenationFrequency(
                    android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            openLabel.setShadowLayer(8f, 0f, 2f,
                    PremiumUi.HERO_SHADOW_80);
            open.addView(openLabel);
            LinearLayout.LayoutParams openLp =
                    new LinearLayout.LayoutParams(-2, -2);
            openLp.gravity = Gravity.CENTER_HORIZONTAL;
            ctl.addView(open, openLp);
        }
        titleBox.addView(ctl);
        vid.addView(titleBox, MockUi.fl(-1, -2, Gravity.BOTTOM | Gravity.START));

        if (openStory != null) {
            vid.setClickable(true);
            TrequoA11y.buttonRole(vid);
            vid.setFocusable(true);
            vid.setContentDescription(german ? "Story \u00F6ffnen: Das Finale, das Frankreich ohne Ball gewann" : "Open the story: The final France won without the ball"
                    + (passShare != null ? ". France pass share " + passShare : "")
                    + (passes != null ? ", passes " + passes : "")
                    + (fullTime != null ? ", full time " + fullTime : "") + ".");
            vid.setOnClickListener(v -> openStory.run());
        }

        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1,
                PremiumUi.dp(a, heroDp));
        vp.setMargins(-a.body.getPaddingLeft(), -a.body.getPaddingTop(),
                -a.body.getPaddingRight(), 0);
        // Full-bleed needs clip-to-padding off (Home/Learn set it;
        // this world did not): the shell reset leaves it true, so
        // the negative-margin world was clipped to the body padding
        // box -- photo inset 20dp both sides in run-859 pixels and
        // the passes figure + SK avatar, laid out for the full
        // width, cut at the right padding edge.
        a.body.setClipToPadding(false);
        a.body.addView(vid, vp);

        // Slow camera push on the photo only; type is pixel-fixed
        // in the foot stack (no anchored figures to travel).
        HeroState.startCameraPush(photo, 0.5f, 0.30f, null, scale -> { });

        // Data phase: foot stack reveals as one quiet unit.
        data.add(titleBox);
        TypeCadence.reveal(data,
                HeroState.driftEnabled(a) ? HeroState.PUSH_DATA_START_MS : 0L);
    }

    /** Exhibit frame inset (dp): wall for columns at 411dp,
     *  thinner mat at 320dp. Pure. */
    static int exhibitFrameInsetDp(int widthDp) {
        return widthDp <= 340 ? 14 : 20;
    }

    /** Floor reserve (dp) under the framed stadium: floor line,
     *  reflection and the plaque/headline/story/controls stack
     *  live there. XL type grows the reserve; the frame keeps
     *  at least ~90dp of artwork at every matrix size. Pure. */
    static int exhibitFloorReserveDp(int heroDp, float fontScale) {
        int reserve = Math.max(300, Math.min(430,
                Math.round(heroDp * 0.52f)));
        if (fontScale > 1.3f) reserve += 40;
        return Math.min(reserve, Math.max(240, heroDp - 190));
    }

    /** Framed artwork height (dp) for a hero/top/reserve. Pure. */
    static int exhibitFrameHeightDp(int heroDp, int frameTopDp,
                                    float fontScale) {
        return heroDp - frameTopDp
                - exhibitFloorReserveDp(heroDp, fontScale);
    }


    /** Mono sentence-case label, no tracked uppercase (premium
     *  restraint): same words and TalkBack, quiet chrome. */
    private static TextView quietLabel(MainActivity a, String text, int color) {
        TextView t = MockUi.kicker(a, text, color);
        t.setText(text);
        t.setLetterSpacing(0f);
        return t;
    }

    /** The screen's one glass surface: translucent world surface
     *  with a specular 1px top edge, no outline card. Used by the
     *  next-match row below the world; everything else is type on
     *  the film or hairline rows. */
    static android.graphics.drawable.Drawable glassRow(MainActivity a) {
        android.graphics.drawable.GradientDrawable fill =
                new android.graphics.drawable.GradientDrawable();
        fill.setColor(MockUi.alpha(W.surface(), 0.72f));
        fill.setCornerRadius(0);
        android.graphics.drawable.GradientDrawable edge =
                new android.graphics.drawable.GradientDrawable();
        edge.setColor(MockUi.alpha(W.fg, 0.55f));
        edge.setCornerRadius(0);
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{fill, edge});
        // Specular edge: a 1px line along the top, inset past
        // the corner radius so it never crosses the curve.
        layers.setLayerHeight(1, Math.max(1, PremiumUi.dp(a, 1) / 2));
        layers.setLayerInset(1, PremiumUi.dp(a, 4), 0,
                PremiumUi.dp(a, 4), 0);
        return layers;
    }

    private static FrameLayout.LayoutParams slotLp(MainActivity a,
            int[] slotDp, int widthDp) {
        // Height wraps: FIGURE_H_DP is the slot-clamp estimate at
        // 1.0x; at large font scales the figure grows instead of
        // clipping its label.
        FrameLayout.LayoutParams lp = MockUi.fl(
                PremiumUi.dp(a, widthDp), -2,
                Gravity.TOP | Gravity.START);
        lp.setMargins(PremiumUi.dp(a, slotDp[0]), PremiumUi.dp(a, slotDp[1]), 0, 0);
        return lp;
    }

    /** Quiet share line: value + label on one mono line (wraps
     *  whole at 320dp/XL), same tag and spoken text as the former
     *  two-line figure. Shadow carries legibility on the photo. */
    private static View shareLine(MainActivity a, String passShare) {
        TextView t = MockUi.mono(a, passShare + " \u00B7 FRA pass share",
                SHARE_VALUE_SP, W.fg);
        t.setTag("analyse-study-figure-share");
        t.setMaxLines(2);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setPadding(PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 2), 0);
        t.setShadowLayer(8f, 0f, 2f, PremiumUi.HERO_SHADOW_80);
        t.setContentDescription("FRA pass share " + passShare);
        return t;
    }

    /** One anchored figure: counted value over its tracked label,
     *  type directly on the film at its landmark -- no glass card
     *  behind it (card-like figures read as stat widgets, not
     *  anchored data). Shadow carries legibility on the photo. */
    private static View figure(MainActivity a, String value, String label, String tag, boolean end, int valueColor) {
        return figure(a, value, label, tag, end, valueColor,
                (int) TrequoTokens.EDITORIAL_TITLE_SP);
    }

    private static View figure(MainActivity a, String value, String label, String tag, boolean end, int valueColor, int valueSp) {
        LinearLayout box = MockUi.col(a);
        box.setTag(tag);
        box.setPadding(PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 2), 0);
        TextView v = MockUi.disp(a, value, valueSp, valueColor);
        // A counted value is one token: never wrap "554-292" mid-number.
        v.setSingleLine(false);
        v.setMaxLines(1);
        v.setEllipsize(null);
        v.setText(value);
        v.setFontFeatureSettings("tnum");
        // Renderfix 2026-12-25 (rd-big-analyse): at 1.3x the
        // 40sp value outgrew its capped box and the last digit
        // was clipped at the frame edge ("554-29"). Auto-size
        // keeps the whole counted token inside its box; at 1.0x
        // the value already fits, so nothing moves.
        v.setAutoSizeTextTypeUniformWithConfiguration(
                Math.min(FIGURE_VALUE_FLOOR_SP, valueSp), valueSp, 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        v.setShadowLayer(10f, 0f, 2f, PremiumUi.HERO_SHADOW_80);
        if (end) { v.setGravity(Gravity.END); lGravity(v); }
        box.addView(v);
        TextView l = quietLabel(a, label, W.fg); // >=4.5:1 on scrim
        // Longer DE labels wrap whole inside the box, never clip.
        l.setMaxLines(3);
        l.setEllipsize(null);
        l.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        if (end) { l.setGravity(Gravity.END); lGravity(l); }
        l.setPadding(0, PremiumUi.dp(a, 3), 0, 0);
        l.setShadowLayer(8f, 0f, 2f, PremiumUi.HERO_SHADOW_80);
        box.addView(l);
        box.setContentDescription(label + " " + value);
        return box;
    }

    private static void lGravity(TextView t) {
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
    }

    private static void anchorAll(MainActivity a, View vid, View share,
                                  View passes, float scale) {
        float w = vid.getWidth(), h = vid.getHeight();
        if (w <= 0 || h <= 0) return;
        // Share is frame-anchored in the calm band: no travel.
        if (passes != null) {
            anchor(a, passes, AnalyseCameraModel.PLAYER2_X,
                    AnalyseCameraModel.PLAYER2_Y, w, h, scale);
        }
    }

    private static void anchor(MainActivity a, View figure, float landmarkX,
                               float landmarkY, float w, float h, float scale) {
        float clamp = PremiumUi.dp(a, 24);
        float[] t = AnalyseCameraModel.anchorTranslationPx(
                landmarkX, landmarkY, w, h, scale, clamp, clamp);
        // Travelling with the landmark stops at the frame margin:
        // the slot already sits there, so the push must not carry
        // the figure's text past the right edge.
        figure.setTranslationX(AnalyseCameraModel.clampFigureTranslationXPx(
                t[0], figure.getLeft(), figure.getWidth(),
                Math.round(w), PremiumUi.dp(a, 12)));
        figure.setTranslationY(t[1]);
    }

    /**
     * Pull a figure's laid-out slot inside the world frame (12dp
     * margin both sides) when the real frame is narrower than the
     * build-time estimate. Margin and bounds move together so the
     * current pass and every later traversal agree. Shared with
     * MockAnalyse, whose figures anchor the same way.
     */
    static void clampFigureInside(MainActivity a, View frame, View figure) {
        if (figure == null || frame.getWidth() <= 0
                || figure.getWidth() <= 0) return;
        int left = AnalyseCameraModel.clampFigureLeftPx(figure.getLeft(),
                figure.getWidth(), frame.getWidth(), PremiumUi.dp(a, 12));
        if (left == figure.getLeft()) return;
        if (figure.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams lp =
                    (FrameLayout.LayoutParams) figure.getLayoutParams();
            lp.leftMargin = left;
            figure.setLayoutParams(lp);
        }
        figure.layout(left, figure.getTop(),
                left + figure.getWidth(), figure.getBottom());
    }
}
