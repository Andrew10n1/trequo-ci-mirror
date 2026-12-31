package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Home as in the round-5 mockup: graded Cruyff cover, one action, a rail of three posters. */
final class MockHome {
    private MockHome() {
    }

    private static final TrequoWorld W = TrequoWorld.HOME;

    // Qatar orbit thumbnails (measured: circular topic thumbs on the right orbit, diameter ~6% of card
    // width). Cycle-2 render check (renders-931): the 28dp floor read as a generic app stack, not small
    // orbit discs, so the disc is the measured 24dp (6.2%W at 390dp, 5.8%W at 411dp) inside the same 48dp
    // touch target; the disc's right edge sits 12dp inside the hero edge, clear of the avatar above and the
    // headline block below. Pure geometry, pinned by test.
    static final int ORBIT_THUMB_DP = 24;
    static final int ORBIT_TOUCH_DP = 48;
    // Critique fix 3 (2026-12-25): discs only was half the bar -- equal 24dp discs read as a settings
    // stack, not an orbit. The current topic disc leads at 36dp, neighbours recede to 20dp, and only the
    // current disc carries a visible label (its own short topic words, no pill, no duplication of the rail
    // posters). Touch target and disc centre never move.
    static final int ORBIT_THUMB_CURRENT_DP = 36;
    static final int ORBIT_THUMB_OTHER_DP = 20;
    static final int ORBIT_LABEL_TEXT_W_DP = 120;

    /** Orbit disc diameter for the current / neighbour topic. Pure. */
    static int orbitThumbDp(boolean current) {
        return current ? ORBIT_THUMB_CURRENT_DP : ORBIT_THUMB_OTHER_DP;
    }
    // Lane D (renders-1141): discs only, no visible label pills -- the pills duplicated the rail posters
    // verbatim directly below ("Understand Football / Pressing analysis / Rondo 5v2" twice in one viewport)
    // and read as a floating menu stack in the hero's dead upper scene. The discs spread through that scene
    // instead: top 88dp (clear of the 48dp avatar row) with 18dp row gaps, stack foot ~268dp, above the
    // raised kicker. Full topic names stay on the TalkBack description and on the rail posters, where they
    // are the card labels.
    static final int ORBIT_TOP_DP = 88;
    static final int ORBIT_ROW_GAP_DP = 18;
    static final int ORBIT_RIGHT_INSET_DP = 12;
    // Run-859 render gap: discs unlabelled, no orbit ring/arc. Each disc now carries a visible short label
    // (the existing session title, shortened at a word boundary) on a translucent pill to its left, and an
    // ellipse arc behind the stack gives the orbit-ring grammar. Label column + 48dp target = stack width;
    // disc position/inset/tap target unchanged. Cycle-2: the 104dp fixed 2-line pill truncated the lead
    // topic to "How to Understand..." -- a right-aligned generic stack. The pill now hugs a single-line
    // topic label (max 120dp, anchored to its disc, rows end-aligned so pills of different lengths share
    // the disc edge, not a left column edge).
    static final int ORBIT_LABEL_W_DP = 176;
    /** Selected-label width for a viewport: full 120dp, narrowed on
     *  small widths so the orbit wrap's left edge stays at/right of
     *  the photo focal x (0.55W) instead of covering the subject
     *  (at 320dp the fixed wrap reached 45%W). Pure. */
    static int orbitLabelWidthDp(int widthDp) {
        int room = Math.round(widthDp * 0.45f)
                - ORBIT_TOUCH_DP - 8;
        return Math.max(64, Math.min(ORBIT_LABEL_TEXT_W_DP, room));
    }
    static final int ORBIT_ARC_BULGE_DP = 20;
    static final int ORBIT_LABEL_MAX_CHARS = 20;
    // Settled occluder geometry (run-867 measured): at 230dp tall with peak x 0.72 the plateau (0.58..0.86)
    // sat below-right of the headline, nominal top 452dp vs glyph bottom ~455dp at the 852dp capture
    // height, and the 24dp cloud feather ate ~12dp more -- effective occlusion ~0, a dark blob touching
    // only the descender. 248dp puts the feathered edge into the lower cap third; peak 0.52 puts the
    // plateau (0.38..0.66) under the headline mass ("the game"), not past its end. 262 = the old 248
    // plateau depth + the occluder's 5.5% headroom (14dp), so the plateau sits at the same absolute height
    // while its bowed, feathered edge is no longer clipped flat by the view top (cycle-2: the flat plateau
    // sliced the "game" descenders like a glyph clip, not a foreground). Cycle 3: 274 with 9.5% headroom
    // keeps the plateau edges at the same ~248dp depth while the deeper bow (14dp centre rise) crosses the
    // headline at varying depth. Cycle 4 (renders-950): that bow sliced "game" at ~60% dim and left a
    // 174px/6.5%H dead band. 256 with the gentler 0.09 bow (11.5dp centre rise) puts the plateau ~27dp past
    // the title bottom -- lower-third occlusion, not a glyph slice -- while the deeper content drop below
    // closes the dead band. Cycle 5 (renders-978, measured): still a glyph wash. The plateau centre sat
    // ~6dp above the headline baseline (y~1626px vs baseline ~1645px at density 3) and the 24dp cloud
    // feather (12dp blur radius) greyed the whole x-height of "ga": max luminance 104-180 in the lower
    // glyph rows vs 238 for every other letter, descender erased. The Qatar foreground must cut type
    // cleanly, not fade it, so Home passes a 10dp settled feather (5dp blur radius; the swap mask keeps
    // MotionTokens.MASK_FEATHER_DP) and drops 6dp to 250: plateau centre lands on the baseline, occlusion
    // kisses the descender/lower edge and the x-height stays cream.
    static final int HOME_OCCLUDER_H_DP = 250;
    static final int HOME_OCCLUDER_FEATHER_DP = 10;
    /** Content drop below the 0.80H anchor line. Cycle 3-4
     *  dropped the anchored group 72dp to close the pill-to-rail
     *  dead band while the rail only peeked 11%H above the dock.
     *  Video check 22 Dec: that peek read as rail cards sliced
     *  by the dock (card foot + photo body hidden behind the
     *  pill), so the rail now sits WHOLE above the dock
     *  (railPeekDp) and the group rises back: drop 12dp puts the
     *  headline into the hero's empty upper scene (kicker ~340dp
     *  at 891dp, orbit stack ends ~248dp), pill bottom 623dp,
     *  rail top 639dp (16dp band), card foot 799dp, dock top
     *  811dp. Relative headline/occluder/pill geometry is
     *  unchanged; only the group anchor moved. */
    static final int CONTENT_DROP_DP = 12;
    /** Headline raise above the CTA reserve. At the old 80 the
     *  occluder plateau peak sat 61dp ABOVE the title bottom at
     *  every cover height (peak = 0.80H-225, title bottom =
     *  0.80H-164), hiding the middle of "see the game." in the
     *  settled frame at 411/320/XL (2026-12-28 renders, owner:
     *  headline occluded). 155 puts the title bottom ~14dp clear
     *  above the peak (feather included); the mound then reads
     *  as foreground ground under fully legible type. CTA,
     *  occluder and rail anchors do not move. */
    static final int HEADLINE_RAISE_DP = 155;
    /** Rail poster height (poster() minimum height). */
    static final int POSTER_H_DP = 160;
    /** Air between the whole rail card foot and the dock top
     *  at full-height viewports. */
    static final int RAIL_DOCK_GAP_DP = 12;
    static final float HOME_OCCLUDER_PEAK_X = 0.52f;
    /** The session headline the hero opens with; swapping back to
     *  the initial orbit topic restores it (run-867 gap: swap-back
     *  left the topic title up instead). */
    static final String INITIAL_HEADLINE = "See the game.";
    // Pinterest restraint (2026-12-26): photo IS the screen, ONE layer --
    // near-true colour (10% desat, no wash, lift 1.06), steep scrim clear
    // over subject (~0.19 at 25%H, was ~0.51), >=0.65 type band (lavender
    // 4.5:1 over #201438), no CinematicBleed on Home. Gold once:
    // the hero frame hairline only (redesign20).
    static final float HERO_DESAT = 0.10f, HERO_LIFT = 1.06f;
    static final float[] HOME_SCRIM_POS = {0f, .14f, .28f, .36f, .52f, .70f, .85f, 1f};
    static final float[] HOME_SCRIM_ALPHA = {.28f, .10f, .02f, .02f, .04f, .10f, .22f, .38f}; // Exhibit 2026-12-29: framed artwork clear, type sits on room floor not photo
    /** Scrim alpha at height fraction; pinned by HomeHeroRestraintTest. */
    static float homeScrimAlphaAt(float fraction) {
        float f = Math.max(0f, Math.min(1f, fraction));
        for (int i = 1; i < HOME_SCRIM_POS.length; i++) if (f <= HOME_SCRIM_POS[i]) {
            float t = (f - HOME_SCRIM_POS[i - 1]) / (HOME_SCRIM_POS[i] - HOME_SCRIM_POS[i - 1]);
            return HOME_SCRIM_ALPHA[i - 1] + t * (HOME_SCRIM_ALPHA[i] - HOME_SCRIM_ALPHA[i - 1]);
        } return HOME_SCRIM_ALPHA[HOME_SCRIM_ALPHA.length - 1];
    }
    static int[] homeScrimColors() {
        int[] colors = new int[HOME_SCRIM_ALPHA.length];
        for (int i = 0; i < colors.length; i++)
            colors[i] = (Math.round(255f * HOME_SCRIM_ALPHA[i]) << 24) | (W.bg & PremiumUi.RGB_MASK);
        return colors; }
    // Qatar first-viewport grammar (measured, square reference
    // transferred to portrait): the photo world fills 100% of the
    // viewport height, the anchored pill is 79% of the width, and
    // the recommended rail peeks 11% of the height above the dock.
    // The old 0.80H hero left the bottom 20%H as flat page ground
    // (rail cards sat mostly on ground, only 54dp straddling the
    // photo), the pill floored at 72%W, and the rail showed
    // ~17%H above the dock -- an app grid, not a peek. Content
    // (headline, occluder, pill) stays anchored to the old 0.80H
    // line via anchorExtensionDp, so only the world extends.
    static final float PILL_WIDTH_FRACTION = 0.79f;

    /** Hero height: 62% of the viewport (Lane A redo
     *  2026-12-28, owner 2/20: the 100%H photo poster pushed
     *  every row below the fold; refs run a ~55-62% hero with
     *  real rows in the first viewport). Pure. */
    static int heroHeightDp(int viewportDp) {
        return Math.max(0, Math.round(viewportDp * 0.62f));
    }

    /** WHOLE-SCREEN REDESIGN (owner 2026-12-30: redesign phase,
     *  no polish/tweaks; genre = Exhibit/Atmosphere only): the
     *  first viewport is ONE room -- framed artwork, huge serif,
     *  one plaque-row next step, >=40% wall/floor. The session
     *  index is the NEXT room below the fold, never rows sharing
     *  the first viewport (that list body was the genre
     *  collision: Exhibit shell over a Data/list screen, genre
     *  audit 2026-12-30). Hero therefore fills the whole scroll
     *  viewport at every size. Pure. */
    static int homeHeroDp(int viewportDp) {
        return Math.max(0, viewportDp);
    }

    /** Plaque-row next step height: hairline + 64dp row (>=48dp
     *  target with air). Pure, pinned by test. */
    static final int HOME_PLAQUE_ROW_DP =
            HomeExhibit.HERO_PLAQUE_MIN_DP;

    /** Session-rows block height at 1.0x font scale, measured
     *  on the 411 frame (proof-judge 2026-12-29: hero 510 +
     *  rows 239 + 40 margin = route section top 789dp against
     *  an 823dp scroll viewport). Deliberately a low model:
     *  taller rows (wrapped titles, larger type) only push the
     *  section further below the dock, never into it. Pure. */
    static final int HOME_ROWS_BLOCK_DP = 239;

    /** Bottom margin under the session rows so the next section
     *  head (first-use route, or the cover when the route is
     *  dismissed) starts whole below the dock instead of
     *  peeking glyph tops above its hairline. 40dp where the
     *  section already starts below the dock (320, XL);
     *  viewport-sized reserve where it would straddle (82dp
     *  at 411x891, section top 831 vs dock top 823). Pure. */
    static int routeDockReserveDp(int viewportDp, float fontScale) {
        // Redesign 2026-12-30: hero fills the viewport and the
        // index starts below the fold whole, so the route section
        // can never straddle the dock; fixed breathing reserve.
        return 40;
    }

    /** Extension below the 0.80H content-anchor line. Pure. */
    static int anchorExtensionDp(int viewportDp) {
        return Math.max(0, heroHeightDp(viewportDp)
                - HeroState.heightDp(viewportDp));
    }

    /** Anchored pill width: 79% of the viewport width. Pure. */
    static int pillWidthDp(int widthDp) {
        return Math.max(0, Math.round(widthDp * PILL_WIDTH_FRACTION));
    }

    /** Narrow/XL pill takes content width (rp-320-home). Pure. */
    static boolean pillContentWidth(int w, float fs) { return w < 360 || fs > 1.15f; }
    static int pillWidthDp(int widthDp, float fontScale) {
        return pillContentWidth(widthDp, fontScale)
                ? Math.max(0, widthDp - 40) : pillWidthDp(widthDp);
    }

    /** Headline sp by width/font scale (rp-320-home). Pure. */
    static float headlineSp(int widthDp, float fontScale) {
        float sp = HeroState.DISPLAY_SP;
        float fs = HomeExhibit.safeFontScale(fontScale);
        if (widthDp > 0 && widthDp < 390) sp *= widthDp / 390f;
        if (fs > 1f) sp /= (float) Math.sqrt(fs);
        return Math.max(30f, sp);
    }

    /** Orbit label only where clear of headline. Pure. */
    static boolean orbitLabelVisible(int w, float fs) { return w >= 360 && fs <= 1.15f; }
    /** Rail peek above dock: whole poster, capped by pill band. Pure. */
    static int railPeekDp(int viewportDp) {
        if (viewportDp <= 0) return 0;
        int whole = POSTER_H_DP + RAIL_DOCK_GAP_DP;
        int pillClear = (int) Math.floor(viewportDp * 0.20f) - 1;
        return Math.max(0, Math.min(whole, pillClear));
    }

    /** Dock footprint from the window bottom: pill + inset + the
     *  system navigation-bar inset the shell adds under the pill
     *  (ShellInsets). Cycle-1 ignored the nav inset, so on a
     *  gesture/3-button bar the peek shrank by that inset and the
     *  rail sat trapped behind the dock (renders-931). Pure. */
    static int dockFootprintDp(int navInsetDp) {
        // Reserved dock band: the hero fills the scroll viewport
        // above the band, so the rail peek clears only the air gap
        // at the hero foot. navInsetDp kept for call-site geometry
        // tests; the system inset now sits under the band itself.
        return RAIL_DOCK_GAP_DP;
    }

    /** Rail top from the window top: exactly railPeekDp of card
     *  visible ABOVE the dock top, whatever the nav inset. Pure. */
    static int railTopDp(int viewportDp, int navInsetDp) {
        return heroHeightDp(viewportDp)
                - dockFootprintDp(navInsetDp)
                - railPeekDp(viewportDp);
    }

    /** Negative top margin pulling the rail over the hero. Pure. */
    static int railOverlapDp(int viewportDp, int navInsetDp) {
        return Math.max(0, heroHeightDp(viewportDp)
                - railTopDp(viewportDp, navInsetDp));
    }

    /** Overlap when the hero was built at coverDp but the laid-out
     *  window is windowDp (first build before layout): rail top
     *  still exactly one peek above the dock top. Pure. */
    static int railOverlapForWindowDp(int coverDp, int windowDp,
                                      int navInsetDp) {
        int railTop = windowDp - dockFootprintDp(navInsetDp)
                - railPeekDp(windowDp);
        return Math.max(0, coverDp - railTop);
    }

    /** Poster label block height (top pad + meta + two title
     *  lines): the label lives inside the rail peek, so a peeked
     *  card is labelled above the dock, not cut by it. Measured
     *  CI #974 at density 3: 287px (95.7dp) with the old 12dp top
     *  pad + 4dp title gap after the kicker went 10->12sp, which
     *  overran the 92dp peek by 11px; the pad/gap trim in poster()
     *  brings it to 263px (87.7dp). The old 72 here understated
     *  the real block, so posterLabelFitsPeek passed on paper
     *  while the dock cut the label on screen. Pure. */
    // Lane D (renders-1141): meta stacks kind over duration
    // (two 12sp mono lines) instead of one line that clipped /
    // orphan-wrapped on the narrower fit-all-three poster, so
    // the block is ~104dp. Still inside the 160dp card and the
    // whole-card peek at every height >=560dp.
    static final int POSTER_LABEL_H_DP = 104;

    /** Whether the poster label fits inside the peek. Pure. */
    static boolean posterLabelFitsPeek(int viewportDp) {
        return POSTER_LABEL_H_DP <= railPeekDp(viewportDp);
    }

    /** Disc diameter as a share of viewport width. Pure. */
    static float orbitThumbShare(float widthDp) {
        return widthDp <= 0f ? 0f : ORBIT_THUMB_DP / widthDp;
    }

    // Orbit topics: the same existing photos, in rail-poster order.
    static final String[] ORBIT_PHOTOS = {"club_cruyff", "nightstadium", "tunnel"};

    /** Orbit index whose photo is the hero art, or -1. Pure. */
    static int orbitIndexForPhoto(String photoName) {
        for (int i = 0; i < ORBIT_PHOTOS.length; i++) {
            if (ORBIT_PHOTOS[i].equals(photoName)) return i;
        }
        return -1;
    }

    /** Honest thumb label: a non-current thumb swaps the hero topic in
     *  place, the current thumb starts the session. Pure. */
    static String orbitLabel(String title, boolean current) {
        // Redesign26/28: an untitled (or literal-null)
        // topic is no door.
        String words = HomeExhibit.cleanWords(title);
        if (words.isEmpty()) return "";
        return "Session topic: " + words + (current
                ? ", current hero topic. Start session" : ". Show in hero");
    }
    /** Orbit thumb label in the device language (hero strings). */
    static String orbitLabel(Context c, String title, boolean current) {
        String words = HomeExhibit.cleanWords(title);
        if (words.isEmpty()) return "";
        return c.getString(current ? R.string.hero_home_orbit_cd_current
                : R.string.hero_home_orbit_cd_other,
                words);
    }

    /** Visible topic label beside an orbit disc / on a rail poster: the
     *  existing session title's own topic words, never invented wording
     *  and never an ellipsis (cycle-2: "How to Understand..." named no
     *  topic). A leading "How to" / "Understanding" frame and a trailing
     *  clause after a comma, colon or dash are dropped; what remains is
     *  cut at a word boundary to the single-line budget. The full title
     *  stays on the TalkBack description and the swapped headline. Pure. */
    static String orbitShortLabel(String title) {
        String t = HomeExhibit.cleanWords(title);
        if (t.isEmpty()) return "";
        String lower = t.toLowerCase(java.util.Locale.ROOT);
        for (String frame : new String[]{"how to ", "understanding "}) {
            if (lower.startsWith(frame) && t.length() > frame.length()) {
                t = t.substring(frame.length()).trim();
                if (!t.isEmpty()) {
                    t = Character.toUpperCase(t.charAt(0))
                            + t.substring(1);
                }
                break;
            }
        }
        for (String sep : new String[]{", ", ": ", " \u2014 ", " - "}) {
            int at = t.indexOf(sep);
            if (at >= 4) {
                t = t.substring(0, at).trim();
                break;
            }
        }
        if (t.length() <= ORBIT_LABEL_MAX_CHARS) return t;
        StringBuilder out = new StringBuilder();
        for (String word : t.split("\\s+")) {
            int next = out.length() == 0 ? word.length()
                    : out.length() + 1 + word.length();
            if (next > ORBIT_LABEL_MAX_CHARS) break;
            if (out.length() > 0) out.append(' ');
            out.append(word);
        }
        // Redesign22: a first word longer than the
        // budget (DE compound) stays whole and wraps
        // on the poster -- never cut mid-word.
        return out.length() == 0
                ? t.split("\\s+")[0] : out.toString();
    }

    /** Stable identity of an orbit topic for the Qatar swap. Pure. */
    static String orbitTopicKey(String photo, String title) {
        return HeroTopicSwap.topicKey("orbit", photo, title);
    }

    /** Headline shown after an orbit swap: swapping back to the initial
     *  topic restores the session headline the hero opened with; any
     *  other topic shows its own existing title. Pure. */
    static String orbitHeadline(String topicTitle, boolean initialTopic) {
        return orbitHeadline(topicTitle, initialTopic, INITIAL_HEADLINE);
    }

    /** Orbit headline with the opening headline in the device language. */
    static String orbitHeadline(String topicTitle, boolean initialTopic, String initialHeadline) {
        String initial = HomeExhibit.cleanWords(
                initialHeadline);
        String topic = HomeExhibit.cleanWords(topicTitle);
        // Redesign26: never a void headline.
        if (initialTopic)
            return initial.isEmpty()
                    ? INITIAL_HEADLINE : initial;
        return topic.isEmpty() ? INITIAL_HEADLINE : topic;
    }

    /** Display size for a swapped-in topic headline: full display
     *  size for short topics, stepped down so a long real session
     *  title wraps inside the hero instead of over the orbit. Pure. */
    static float orbitHeadlineSp(String title) {
        int n = title == null ? 0 : title.length();
        return n <= 24 ? HeroState.DISPLAY_SP : n <= 40 ? 42f : 34f;
    }

    /** Hero art layer (incoming or outgoing): same existing photo,
     *  focus, grade, lift and guaranteed scrim either way. */
    private static MockUi.Photo heroPhoto(MainActivity a, String name) {
        MockUi.Photo photo = MockUi.photo(a, name, W).focus(0.55f, 0.25f)
                .grade(HERO_DESAT, 0).lift(HERO_LIFT)
                .scrim(homeScrimColors(), HOME_SCRIM_POS);
        photo.setTag("home-session-photo");
        return photo;
    }

    /** Hero art, never a void (redesign22): the photo
     *  where its bitmap exists, else the pitch-linework
     *  fallback plate INSTEAD of it -- behind it, the
     *  photo's opaque ground would paint the plate out. */
    private static View heroArt(MainActivity a, String name) {
        return heroArt(a, name, HomeExhibit.fallbackTag("hero"));
    }

    // Redesign24: outgoing swap art carries its own
    // fallback tag, never the incoming hero's.
    private static View heroArt(MainActivity a, String name,
                                String fallbackTag) {
        int res = MockUi.photoRes(a, name);
        if (HomeExhibit.heroFallbackNeeded(res,
                res != 0 && MockUi.bitmap(a, res) != null)) {
            return HomeExhibit.heroFallbackPlate(a, fallbackTag);
        }
        return heroPhoto(a, name);
    }

    // Redesign11: the dead orbit ring/arc grammar is
    // deleted, not restyled -- it was unmounted since the
    // orbit rail went, and its accent ring was a second
    // gold waiting to return. Gold stays once: the hero
    // frame hairline. Orbit topic data/geometry above is
    // kept (topic swap + TalkBack labels still use it).

    static void add(MainActivity a, List<DailySession.Item> plan, Runnable start) {
        // Qatar topic: the session's first item is the hero subject.
        // Its kind picks the existing photo; a changed subject swaps
        // the hero through the mask over the outgoing topic's photo,
        // the same subject re-enters settled (hold, no replay).
        // Redesign24: the hero subject is the first titled
        // item, so pose, caption, plaque and room 01 name
        // the same work; an untitled lead no longer poses
        // settled over an absence caption.
        DailySession.Item lead = null;
        if (plan != null) {
            for (DailySession.Item it : plan) {
                if (it != null
                        && HomeExhibit.titled(it.title)) {
                    lead = it;
                    break;
                }
            }
        }
        String topicKey = lead == null ? "session"
                : HeroTopicSwap.topicKey(lead.kind, lead.lessonId, lead.scenarioId, lead.title);
        // Cinematic subjects only (whole-screen redesign): the
        // bare-trees pitch and bright cones read amateur against
        // the refs; coaching B/W, floodlit bowl, tunnel carry it.
        String photoName = lead == null ? "club_cruyff"
                : DailySession.KIND_DECISION.equals(lead.kind)
                        || DailySession.KIND_TACTICS.equals(lead.kind) ? "nightstadium"
                : DailySession.KIND_MISSION.equals(lead.kind) ? "tunnel"
                : "club_cruyff";
        FrameLayout cover = new FrameLayout(a);
        cover.setTag("home-session-cover");
        cover.setBackgroundColor(ExhibitRoom.GROUND);
        // Exhibit room (owner ref 2026-12-29): framed hero in a
        // dark spatial room, not a flat full-bleed poster. Cover
        // geometry computed here with the same formula the block
        // below uses, so frame/photo/reflection align at build.
        int exhibitViewportDp = HeroState.windowHeightDp(a);
        if ((a.pageScroll == null || a.pageScroll.getHeight() <= 0)
                && !ScreenLayout.useRail(a)) {
            exhibitViewportDp = Math.max(0,
                    exhibitViewportDp - TrequoTokens.NAV_PILL_DP);
        }
        int exhibitWidthDp = Math.round(a.getResources().getDisplayMetrics().widthPixels
                / a.getResources().getDisplayMetrics().density);
        int exhibitCoverDp = homeHeroDp(exhibitViewportDp);
        // Light grade only (was desat 0.9 + 40% purple wash, which
        // with the old blanket scrim rendered the hero near-black):
        // the existing photo itself is the scene now. The holder
        // carries bleed/parallax/drift so an orbit tap can swap the
        // art inside it in place. Framed inset + floor reflection
        // assembly is ExhibitRoom.homeExhibit (shared grammar).
        FrameLayout photoHolder = new FrameLayout(a);
        photoHolder.setTag("home-session-photo-holder");
        photoHolder.addView(heroArt(a, photoName), MockUi.fl(-1, -1));
        // No reflection layer (redesign3): flat quiet room, the
        // framed work and the headline carry the viewport.
        FrameLayout exhibit = ExhibitRoom.homeExhibit(a, photoHolder,
                null, exhibitWidthDp, exhibitCoverDp);
        cover.addView(exhibit, MockUi.fl(-1, -1));

        // No top chrome row (redesign13): the empty 48dp
        // FrameLayout sat in the hero since the wordmark
        // went -- dead grammar like the redesign12 kicker.
        // The shell header is the one masthead; parallax
        // mid layer is null (HeroState null-safe).

        // Window height, not display height: display metrics
        // overstate the laid-out window (system bars, harness
        // crops), which pushed the rail peek behind the dock.
        // First build runs before layout, when windowHeightDp can
        // only return the display height: the scroll viewport is
        // the display minus the reserved dock band (header hidden
        // on Home, portrait), so subtract that band up front --
        // building at display height put the occluder foot 19dp
        // above its anchor line and the plateau over the headline
        // ("see th...e.", CaptureSet build #69 / 2026-12-28
        // renders) until the global-layout re-seat below fired,
        // which a manual-layout render never sees. The re-seat
        // stays as the correction for rail/multi-window sizes.
        // Flat dock (2026-12-28): the reserved band is exactly
        // NAV_PILL_DP tall -- no floating margins. Subtracting
        // DOCK_RESERVE_DP (96 = pill + old 16dp orb air + 12dp
        // float inset) understated the viewport by 28dp and the
        // hero by 17dp (493 vs 510 at 891dp), and neither the
        // global-layout listener nor post() fires under a
        // manual measure/layout render, so the first frame must
        // already be right. DOCK_RESERVE_DP stays the content
        // breathing reserve elsewhere; it is not the band height.
        // A system nav inset still grows the dock padding on
        // device; the re-seat below corrects that on traversal.
        int viewportDp = HeroState.windowHeightDp(a);
        if ((a.pageScroll == null || a.pageScroll.getHeight() <= 0)
                && !ScreenLayout.useRail(a)) {
            viewportDp = Math.max(0,
                    viewportDp - TrequoTokens.NAV_PILL_DP);
        }
        int widthDp = Math.round(a.getResources().getDisplayMetrics().widthPixels
                / a.getResources().getDisplayMetrics().density);
        float fontScale = a.getResources().getConfiguration().fontScale;
        int extensionDp = anchorExtensionDp(viewportDp);
        LinearLayout block = MockUi.col(a);
        // Bottom padding clears the floating nav pill (68dp + 12dp inset)
        // where the hero state runs behind it.
        // Bottom padding clears the floating nav pill (68dp + 12dp
        // inset) AND the anchored CTA pill below the title (52dp +
        // 22dp gap): the CTA itself lives outside the mask/parallax
        // block (see stack overlay), so its space is reserved here
        // and the settled title position does not move.
        // +40dp over the old reserve raises the headline out of the
        // lower third into the scene (render check 21 Dec: title
        // bands 55-68%H); the CTA pill stays anchored where it was.
        // + extensionDp: the block is bottom-anchored in the now
        // 100%H cover, so the reserve grows by the extension and
        // the headline holds its 0.80H-line position exactly.
        // HEADLINE_RAISE_DP (155, was 80): see the constant --
        // at 80 the plateau peak hid the headline's middle.
        // Headline low (ref 2): directly above the CTA, no dome
        // occluder and no raised dead scene between type and action.
        // Redesign4: at 320/XL the plaque label wraps to two
        // whole lines (below); reserve the second line here so
        // the grown plaque never strikes the headline.
        // Redesign21: reserve sized below from the real
        // plaque label's estimated lines at this font scale
        // (a fixed 1/2-line, 24dp reserve let 320-DE/XL
        // labels grow up over the caption). Padding set
        // once the label exists, before the block is added.
        int plaqueLines = HomeExhibit.plaqueLabelMaxLines(
                widthDp, fontScale);
        // No kicker view (redesign12): the fake-time kicker
        // sat GONE in the block since redesign5 -- dead
        // grammar in the first viewport. The plate caption
        // under the headline names today's work instead.
        boolean germanHero = AppLanguage.german(a);
        // Redesign27: headline never a void, never past
        // the ceiling (see HomeExhibit.heroHeadline).
        String headline = HomeExhibit.heroHeadline(
                a.getString(R.string.hero_home_headline),
                germanHero);
        TextView title = MockUi.disp(a, headline,
                HomeExhibit.headlineFitSp(headline, widthDp,
                        fontScale,
                        headlineSp(widthDp, fontScale)), W.fg);
        // Redesign21: headline takes the one text-integrity
        // rule too -- no hyphenation mid-word break on a DE
        // compound at 320/XL, no cap, no ellipsis.
        HomeExhibit.wholeWords(title);
        // Exhibit grammar: huge serif title bottom-left (owner
        // museum ref 2026-12-29); sizing unchanged so the line
        // stays complete at 411/320/XL/320-DE, never ellipsised.
        title.setTypeface(TrequoType.headlineUpright(a));
        title.setLetterSpacing(0f);
        title.setTag("home-cover-title");
        // Redesign19: the framed work's title is Home's
        // first heading; room titles follow it.
        TrequoA11y.heading(title);
        // Renders-978: natural leading measured 232px/77dp
        // line-top to line-top at 52sp, a 147px/49dp empty band
        // between the lines -- taller than the 39dp cap, so the
        // headline read as two floating lines. 0.86 tightens
        // leading to ~66dp; the block is bottom-anchored, so the
        // last baseline (and occluder/CTA geometry) does not move.
        title.setLineSpacing(0f, 0.86f);
        // Redesign5: no poster drop-shadow. The headline sits on
        // the room ground under the framed plate, not on the
        // photograph; shadow was full-bleed poster grammar.
        LinearLayout.LayoutParams tl = MockUi.lp(-1, -2);
        tl.topMargin = PremiumUi.dp(a, 10);
        block.addView(title, tl);
        // Plate caption (redesign11): today's real session
        // title hung directly under the headline like the
        // caption under the framed work -- it names the work
        // in EN+DE (localRowTitle / orbit topic strings, no
        // invented copy, no fake kicker time) and the taller
        // block closes the hero void from below instead of
        // leaving headline and plaque floating apart.
        // Redesign20: no invented topic over an empty
        // plan; the visible caption is budgeted to the
        // 25-word ceiling, full title spoken below.
        String fullTitle = lead != null
                ? HomeExhibit.cleanWords(
                        localRowTitle(a, lead)) : "";
        // Redesign25: the budget is read once, so hero
        // plaque and room 01 can never disagree, and an
        // unproven budget names the door without minutes
        // instead of claiming "0 min" over real work.
        int budgetMinutes = DailySession.budgetMin(
                new StoreKeyValue(a.store));
        // Redesign27: plaque names its state (real work
        // starts even where minutes are unproven) and
        // sits inside the 25-word ceiling by construction.
        String plaqueLabel = HomeExhibit.heroPlaqueWithin(
                HomeExhibit.heroPlaqueLabel(germanHero,
                        !fullTitle.isEmpty(), budgetMinutes,
                        budgetMinutes > 0
                                ? a.getString(R.string
                                        .lint_a_home_start_session,
                                        budgetMinutes)
                                : ""),
                headline, germanHero, !fullTitle.isEmpty());
        String caption = HomeExhibit.heroCaption(fullTitle,
                headline, plaqueLabel, germanHero,
                widthDp, fontScale);
        plaqueLines = HomeExhibit.plaqueReserveLines(
                plaqueLabel, widthDp, fontScale);
        block.setPadding(PremiumUi.dp(a, 20), 0,
                PremiumUi.dp(a, 20), PremiumUi.dp(a,
                        HomeExhibit.heroBlockReserveDp(
                                plaqueLines, fontScale)));
        TextView plateCaption = HomeExhibit.plateCaption(a,
                caption, widthDp, fontScale);
        // Redesign23: a silent caption (real title past
        // both budgets) takes no space under the
        // headline -- no empty gap in the room.
        if (caption.isEmpty()) {
            plateCaption.setVisibility(View.GONE);
        }
        LinearLayout.LayoutParams capLp = MockUi.lp(-1, -2);
        capLp.topMargin = PremiumUi.dp(a,
                HomeExhibit.COPY_GAP_DP);
        capLp.rightMargin = PremiumUi.dp(a,
                HomeExhibit.MEASURE_DP);
        block.addView(plateCaption, capLp);
        // Hero plaque door from the one factory
        // (redesign13): hairline + top-hung plaque words,
        // no slab, no arrow, gold once on the frame.
        // Redesign20: visible words <=25 by construction
        // (heroCaption budget, dock reserved); the plaque
        // speaks the full title and is never disabled --
        // an empty plan opens the session room honestly.
        LinearLayout go = HomeExhibit.heroPlaque(a,
                plaqueLabel, plaqueLines,
                HomeExhibit.heroPlaqueCd(plaqueLabel,
                        fullTitle),
                start);
        go.setTag("home-start");
        cover.addView(block, MockUi.fl(-1, -2, Gravity.BOTTOM));

        // Hero world: 100% of display height (Qatar photo/cloud
        // foreground fills the frame; rail and dock float over it).
        // Photo bg 0.5, top-row chrome mid 1.0, headline block fg
        // 1.6 (layers were inverted).
        int coverDp = homeHeroDp(viewportDp);
        // Spatial depth: whole exhibit room lags as one layer
        // (frame/photo/reflection never separate), headline leads.
        HeroState.startDrift(exhibit);
        HeroState.bindParallax(cover, exhibit, null, block);
        // Qatar topic swap on the MAIN hero: incoming topic uncovered
        // through the feathered mask over the outgoing topic's photo;
        // same topic = settled hold. Dock outside, pixel-fixed.
        boolean swap = a.pilot.heroTopicChanged("home", topicKey);
        String prevArt = a.pilot.previousHeroArt("home");
        View outgoing = swap && !prevArt.isEmpty() && !prevArt.equals(photoName)
                ? heroArt(a, prevArt,
                        HomeExhibit.fallbackTag("outgoing"))
                : null;
        HeroTopicSwap.Stack stack = HeroTopicSwap.stack(a, cover, outgoing, swap);
        stack.mask.setTag("home-hero-mask");
        // Redesign20: one named motion pose per state
        // (settled/swap/empty) on the headline block for
        // capture diffs; stack/mask tags kept for harness.
        stack.root.setTag("home-hero-stack");
        String pose = HomeExhibit.heroPose(
                !fullTitle.isEmpty(), swap);
        block.setTag(pose);
        // Redesign21/23 motion movement: every pose's
        // headline block settles down into place from
        // above (translation only, alpha never blanks a
        // capture frame, plaque and dock pixel-fixed,
        // gap to the plaque only closes to settled).
        int motionDp = HomeExhibit.heroMotionDp(pose);
        if (motionDp > 0 && !TrequoTheme.reduceMotion(a)) {
            block.setTranslationY(-PremiumUi.dp(a, motionDp));
            block.animate().translationY(0f)
                    .setDuration(
                            TrequoTheme.MOTION_MOVE_ENTER_MS)
                    .withEndAction(() ->
                            block.setTranslationY(0f))
                    .start();
        }
        // Hero occupies 0..100%H full width: height is coverDp alone
        // (adding the status inset double-counted it), top margin
        // cancels the body pad so no page-ground strip sits above
        // the photo. The rail below overlaps it by railOverlapDp.
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, coverDp));
        cp.setMargins(-a.body.getPaddingLeft(), -a.body.getPaddingTop(),
                -a.body.getPaddingRight(), 0);
        a.body.addView(stack.root, cp);
        // Settled occlusion + anchored CTA pill, both OUTSIDE the
        // Qatar mask and the FG parallax block: the foreground
        // ground occludes the headline's lower cap third in the held
        // frame (peak HOME_OCCLUDER_H_DP above the hero foot: title
        // bottom 216dp + cap depth + the cloud feather's ~12dp
        // erosion, plateau under the headline mass), and the CTA
        // pill is pixel-fixed through the topic swap and parallax
        // scroll, exactly where it settled in the block (left 20dp,
        // bottom 102dp).
        // No settled occluder/dome (owner: dome shape removed;
        // refs carry headline low on calm scrim, nothing slicing
        // type). CTA pixel-fixed at the hero foot.
        // Layout v3: one focal pill door (reference CTA),
        // neighbour plate peeking at the right edge.
        // Gold stays once on the hero frame hairline.
        if (go.getChildCount() > 0) {
            go.getChildAt(0).setVisibility(View.GONE);
        }
        android.graphics.drawable.GradientDrawable pill =
                new android.graphics.drawable.GradientDrawable();
        pill.setColor(ExhibitRoom.LAVENDER);
        pill.setCornerRadius(PremiumUi.dp(a, 26));
        go.setBackground(pill);
        go.setPadding(PremiumUi.dp(a, 28),
                PremiumUi.dp(a, 6), PremiumUi.dp(a, 28),
                PremiumUi.dp(a, 6));
        for (int i = 0; i < go.getChildCount(); i++) {
            View child = go.getChildAt(i);
            if (child instanceof android.widget.LinearLayout) {
                android.widget.LinearLayout row =
                        (android.widget.LinearLayout) child;
                for (int j = 0; j < row.getChildCount(); j++) {
                    View w = row.getChildAt(j);
                    if (w instanceof android.widget.TextView) {
                        ((android.widget.TextView) w)
                                .setTextColor(ExhibitRoom.GROUND);
                        ((android.widget.TextView) w)
                                .setTextSize(12);
                        ((android.widget.TextView) w)
                                .setLetterSpacing(0.12f);
                    }
                }
            }
        }
        FrameLayout.LayoutParams gp = MockUi.fl(-2, -2,
                Gravity.BOTTOM | Gravity.START);
        gp.setMargins(PremiumUi.dp(a, 20), 0, PremiumUi.dp(a, 20),
                PremiumUi.dp(a, 22));
        stack.root.addView(go, gp);
        FrameLayout peek = HomeExhibit.neighbourPeek(a,
                germanHero ? "WEITER" : "NEXT", widthDp);
        FrameLayout.LayoutParams peekLp = MockUi.fl(-1,
                PremiumUi.dp(a, 180),
                Gravity.CENTER_VERTICAL | Gravity.END);
        stack.root.addView(peek, peekLp);
        // No orbit rail (owner 2026-12-27: tiny right rail, dead
        // photo): the hero is one focal crop, huge quiet headline,
        // one plaque door. Topic choice lives on the poster rail
        // below, whole above the reserved dock band.
        a.pilot.heroSwapTopic("home", topicKey, photoName, stack, null);

        // Session index = NEXT ROOM below the fold (redesign
        // 2026-12-30): numbered plaque rows, no thumbnails (photo
        // thumbs are catalogue grammar), no rows in the first
        // viewport. Same plan data, same start action.
        LinearLayout rows = MockUi.col(a);
        rows.setTag("home-session-rail");
        // Left edge aligns with the hero plaque/headline (20dp),
        // not a third column edge at 24dp.
        rows.setPadding(PremiumUi.dp(a, 20),
                PremiumUi.dp(a, HomeExhibit.ROOM_GAP_DP),
                PremiumUi.dp(a, 20),
                PremiumUi.dp(a, HomeExhibit.COPY_GAP_DP));
        // Room 01 head (redesign5): the index is the first
        // numbered room below the hero, same head grammar as
        // every room under it -- not an unheaded list that
        // starts mid-air under the plaque row.
        boolean germanIndex = AppLanguage.german(a);
        // Redesign24: room 01 hangs only real titled work.
        // The old index invented orbit-topic rows (with kind
        // metas, all clickable) for every missing or untitled
        // plan slot and claimed minutes + steps over an empty
        // plan -- false work under an honest hero. An empty
        // index hangs the linework absence plate over one
        // plaque door instead: never a void, never invented.
        java.util.List<DailySession.Item> titled =
                new java.util.ArrayList<>();
        if (plan != null) {
            for (DailySession.Item it : plan) {
                if (it != null
                        && HomeExhibit.titled(it.title)) {
                    titled.add(it);
                }
            }
        }
        int indexSteps = HomeExhibit.sessionRowCount(
                titled.size());
        // Redesign25: head minutes are the hung rows'
        // own sum (never the whole budget over three
        // rows) and titled steps past the third are
        // named, not hidden under a capped count.
        float[] hungEst = new float[indexSteps];
        for (int i = 0; i < indexSteps; i++) {
            hungEst[i] = (float) titled.get(i).estMinutes;
        }
        rows.addView(HomeExhibit.roomHead(a, "01",
                germanIndex ? "Die Einheit" : "The session",
                HomeExhibit.sessionIndexMeta(germanIndex,
                        HomeExhibit.hungMinutes(hungEst),
                        indexSteps, titled.size())));
        if (indexSteps == 0) {
            rows.addView(HomeExhibit.absencePlate(a,
                    Math.max(0, widthDp - 40)));
            rows.addView(HomeExhibit.plaqueAction(a,
                    HomeExhibit.sessionAbsenceLine(germanIndex),
                    start));
        } else {
            for (int i = 0; i < indexSteps; i++) {
                DailySession.Item it = titled.get(i);
                // Above-fold words <=25: minutes only visible;
                // kind stays in the row's spoken description.
                // Redesign25: a missing estimate is silent,
                // never floored to an invented "1 min".
                int rowMin = HomeExhibit.rowMinutes(
                        (float) it.estMinutes);
                String meta = rowMin > 0
                        ? rowMin + (germanIndex
                                ? " Min." : " min")
                        : "";
                rows.addView(sessionRow(a, i, meta,
                        localRowTitle(a, it), start));
            }
        }
        LinearLayout.LayoutParams rowsLp = new LinearLayout.LayoutParams(-1, -2);
        // Route heading starts below the fold whole, never a
        // sliced peek above the dock (words + peek hard fails).
        // The flat 40dp margin left the heading glyph tops
        // slivering above the dock hairline at 411x891
        // (proof-judge 2026-12-29: bounds y2439 vs navTop
        // 2469px), so the margin is sized from the viewport:
        // enough reserve that the next section head starts at
        // or below the dock top, 40dp where it already does.
        rowsLp.setMargins(-a.body.getPaddingLeft(), 0,
                -a.body.getPaddingRight(),
                PremiumUi.dp(a, routeDockReserveDp(viewportDp, fontScale)));
        a.body.addView(rows, rowsLp);
        // Re-seat hero height once laid out (first build estimates
        // from display metrics; the scroll viewport is shorter).
        Runnable reseatHero = () -> {
            int actualDp = HeroState.windowHeightDp(a);
            int laidDp = Math.round(stack.root.getHeight()
                    / a.getResources().getDisplayMetrics().density);
            int want = homeHeroDp(actualDp);
            if (actualDp > 0 && Math.abs(want - laidDp) > 1) {
                LinearLayout.LayoutParams cp2 =
                        (LinearLayout.LayoutParams) stack.root.getLayoutParams();
                cp2.height = PremiumUi.dp(a, want);
                stack.root.setLayoutParams(cp2);
            }
        };
        rows.getViewTreeObserver().addOnGlobalLayoutListener(reseatHero::run);
        // Flat dock changed the scroll viewport height after first
        // build; post so the re-seat also runs once attached/laid out.
        stack.root.post(reseatHero);
    }

    /** Row title in the Settings language (EN+DE same slice):
     *  lesson titles via the translation overlay, mission focus
     *  labels via the fixed map; silent English rows at 320-DE
     *  were a section-D hard fail (proof matrix 2026-12-28). */
    private static String localRowTitle(MainActivity a, DailySession.Item it) {
        if (it == null || !HomeExhibit.titled(it.title))
            return "";
        String rawTitle = HomeExhibit.cleanWords(it.title);
        if (!AppLanguage.german(a)) return rawTitle;
        if (it.lessonId != null && !it.lessonId.isEmpty() && a.curriculum != null) {
            org.json.JSONObject full = a.curriculum.lesson(it.lessonId);
            if (full != null) {
                full = LessonTranslations.overlay(full,
                        TranslationAssets.load(a, "translations/djugend.json")
                                .optJSONObject("lessons"),
                        it.lessonId, LessonTranslations.DE);
                String local = HomeExhibit.cleanWords(
                        full.optString("title", ""));
                if (!local.isEmpty()) return local;
            }
        }
        switch (rawTitle) {
            case "Pressing analysis": return "Pressing-Analyse";
            case "Set-piece analysis": return "Standard-Analyse";
            case "Freeze-frame shot analysis": return "Standbild-Analyse";
            case "Field tilt + sequences analysis": return "Feldneigung-Analyse";
            default:
                return rawTitle.replace(" match analysis", "-Spielanalyse")
                        .replace(" analysis", "-Analyse")
                        .replace(" tagging", "-Markierung");
        }
    }

    /** One numbered session entry (room 01) from the one
     *  index-entry factory (redesign13): numeral, whole
     *  title over quiet meta, one TalkBack stop. Full title
     *  in EN+DE, never the orbit shortening. */
    private static View sessionRow(MainActivity a, int index,
                                   String meta, String title,
                                   Runnable start) {
        LinearLayout row = HomeExhibit.indexEntry(a,
                String.format(java.util.Locale.US, "%02d",
                        index + 1),
                title, meta, true,
                !HomeExhibit.titled(title)
                        ? "" : HomeExhibit.doorWords(
                                meta, title),
                start);
        if (index == 0) {
            row.getChildAt(1).setTag("home-rail-poster-label");
        }
        return row;
    }

    /** Poster title lines: two at 1.0x (the settled label block),
     *  three above it, so a multi-word label wraps whole at large
     *  text instead of ellipsising its last word. Pure. */
    static int posterTitleMaxLines(float fontScale) {
        return 3; // Lane A redo: thumb rows wrap whole at 320dp
    }

    /** Poster width at large text: the fit-all-three share, grown
     *  to the widest unbreakable label line (longest title word or
     *  meta line, measured at the user's text size) plus the 8+8dp
     *  label pads and 4dp of italic/tracking slack, capped so one
     *  card never exceeds a rail viewport. At 1.0x the share is
     *  returned unchanged -- it is proven to fit there, and the
     *  settled fit-all-three geometry must not move. Pure. */
    static int posterWidthDp(int shareDp, int widestLineDp,
                             float fontScale) {
        // Narrow 1.0x too (rp-320-home 2026-12-26): the 96dp share
        // broke "Understand" mid-word; grow up to +24dp for the
        // longest word, rail scrolls. At 411dp widest+20 < share,
        // so the settled fit-all-three geometry does not move.
        if (HomeExhibit.safeFontScale(fontScale) <= 1f)
            return Math.max(shareDp,
                Math.min(shareDp + 24, widestLineDp + 20));
        return Math.max(shareDp,
                Math.min(260, widestLineDp + 20));
    }

    /** Widest unbreakable line of {@code tv}'s text in dp: the
     *  longest word for a wrapping title, the whole line for a
     *  single-line meta. Measured with the view's own paint, whose
     *  text size already carries the user's fontScale, plus any
     *  positive letter-spacing the paint measure may not include. */
    private static int widestLineDp(TextView tv, boolean wholeLine,
                                    float density) {
        String text = HomeExhibit.cleanWords(
                tv.getText() == null ? ""
                        : tv.getText().toString());
        float widestPx = 0f;
        for (String word : wholeLine ? new String[]{text}
                : text.split("\\s+")) {
            float w = tv.getPaint().measureText(word)
                    + Math.max(0f, tv.getLetterSpacing())
                            * tv.getTextSize() * word.length();
            widestPx = Math.max(widestPx, w);
        }
        return density <= 0f ? 0
                : (int) Math.ceil(widestPx / density);
    }

    static String initials(MainActivity a) {
        // No stored coach name yet: brand initials, never a stranger's (P1-02).
        return "TQ";
    }

    static View poster(MainActivity a, String photoName, String meta, String title, String target, Runnable start, int widthDp) {
        FrameLayout f = new FrameLayout(a);
        // Renders-978: hold scrim alpha through the whole label
        // block (45% release washed cream type to ~1.3-2:1).
        // Same plate grade as every Home photograph below
        // the hero (redesign11): near-full desaturation +
        // violet wash, never a raw green pitch poster.
        int posterRes = MockUi.photoRes(a, photoName);
        if (HomeExhibit.heroFallbackNeeded(posterRes,
                posterRes != 0
                        && MockUi.bitmap(a, posterRes) != null)) {
            // Redesign22/24: poster plate, never a void,
            // under its own fallback tag.
            f.addView(HomeExhibit.heroFallbackPlate(a,
                    HomeExhibit.fallbackTag("poster")),
                    MockUi.fl(-1, -1));
        } else {
            MockUi.Photo p = MockUi.photo(a, photoName, W)
                    .radius(0)
                    .grade(0.85f, HomeExhibit.plateWash())
                    .scrim(new int[]{
                            MockUi.alpha(W.bg, 0.90f),
                            MockUi.alpha(W.bg, 0.55f),
                            MockUi.alpha(W.bg, 0f)},
                            new float[]{0f, 0.55f, 1f});
            f.addView(p, MockUi.fl(-1, -1));
        }
        // Label at the card TOP, inside the 11%H peek above the
        // dock (was bottom-anchored: the held frame showed an
        // unlabelled sliver and the dock cut the titles). Meta +
        // topic label fit POSTER_LABEL_H_DP; full title is the
        // TalkBack description below.
        LinearLayout t = MockUi.col(a);
        t.setTag("home-rail-poster-label");
        // Top pad 8 (was 12) and no title gap (was 4): at the 12sp
        // kicker floor the block measured 287px tall against a
        // 276px peek above the dock (CI #974), so the dock cut the
        // label's foot by 11px. Trimming 8dp of air (24px) puts
        // the foot 13px clear of the dock without shrinking type
        // or moving the rail (peek stays exactly 11%H). Both
        // values stay on the 4dp grid; kicker/title leading
        // carries the separation the gap used to.
        t.setPadding(PremiumUi.dp(a, 8), PremiumUi.dp(a, 8),
                PremiumUi.dp(a, 8), 0);
        // Lane D (renders-1141): meta stacks kind over duration.
        // One line ("MISSION · 4 MIN", 15 mono chars at 12sp)
        // never fit the fit-all-three poster inner width
        // (~90-97dp) -- it orphan-wrapped "MIN" or clipped at
        // the viewport edge on the sliced third card. Two short
        // lavender mono lines fit at every width, never ellipsised
        // (gold once: hero frame hairline only)
        // (LargerTextScanTest CI983; full meta + title stay on
        // the TalkBack description below).
        float fontScale = a.getResources().getConfiguration().fontScale;
        float density = a.getResources().getDisplayMetrics().density;
        int widestDp = 0;
        // Redesign25: blank meta hangs no empty label
        // line, and an untitled poster names the
        // absence whole EN+DE instead of a void label
        // over a clickable plate speaking "null: null".
        boolean germanPoster = AppLanguage.german(a);
        String posterTitle = HomeExhibit.cleanWords(title);
        String cleanMeta = HomeExhibit.cleanWords(meta);
        String[] metaParts = cleanMeta.isEmpty()
                ? new String[0]
                : cleanMeta.split(" \u00B7 ", 2);
        for (String rawPart : metaParts) {
            // Redesign26: blank meta parts hang no line.
            String part = HomeExhibit.cleanWords(rawPart);
            if (part.isEmpty()) continue;
            // Poster meta in the one label voice (redesign12):
            // the mono kicker was Home's last cockpit label,
            // single-line cut at XL; serif, whole, wraps.
            TextView mk = MockUi.kicker(a, part, W.fg);
            HomeExhibit.voice(mk);
            mk.setTextSize(HomeExhibit.WALL_LABEL_SP);
            HomeExhibit.wholeWords(mk);
            HomeExhibit.leading(mk, HomeExhibit.WALL_LABEL_SP);
            widestDp = Math.max(widestDp,
                    widestLineDp(mk, true, density));
            t.addView(mk);
        }
        TextView ti = MockUi.disp(a,
                posterTitle.isEmpty()
                        ? HomeExhibit.sessionAbsenceLine(
                                germanPoster)
                        : orbitShortLabel(posterTitle),
                HomeExhibit.INDEX_TITLE_SP, W.fg);
        ti.setTypeface(TrequoType.headlineUpright(a));
        // Large text: a third line and a card widened to the
        // longest word (below) wrap the label whole; the type
        // itself is never shrunk back toward 1.0x. Ellipsis stays
        // only as the last resort past the width cap.
        // Whole title, never cut (redesign12: the 3-line
        // cap silently dropped a long DE poster's last
        // line; the card grows instead).
        HomeExhibit.wholeWords(ti);
        widestDp = Math.max(widestDp,
                widestLineDp(ti, false, density));
        LinearLayout.LayoutParams tiLp = MockUi.lp(-1, -2);
        tiLp.topMargin = PremiumUi.dp(a, 4);
        t.addView(ti, tiLp);
        f.addView(t, MockUi.fl(-1, -2, Gravity.TOP));
        // Redesign25: a poster is a door only where it
        // is named and has somewhere to go.
        String posterCd = HomeExhibit.doorWords(
                meta, posterTitle);
        if (HomeExhibit.namedDoor(posterCd, start)
                && !posterTitle.isEmpty()) {
            f.setClickable(true);
            f.setFocusable(true);
            TrequoA11y.buttonRole(f);
            f.setContentDescription(posterCd);
            f.setOnClickListener(v -> start.run());
            TrequoTheme.pressFeedback(f);
        }
        // Minimum height, not fixed: titles grow the card at large font scales instead of clipping.
        f.setMinimumHeight(PremiumUi.dp(a, POSTER_H_DP));
        // Width likewise: the fit-all-three share at 1.0x, grown
        // at large text to the widest label line so no word is
        // ellipsised; the horizontal rail scrolls the overflow.
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, posterWidthDp(widthDp, widestDp,
                        fontScale)), -2);
        lp.rightMargin = PremiumUi.dp(a, 10);
        f.setLayoutParams(lp);
        return f;
    }
}
