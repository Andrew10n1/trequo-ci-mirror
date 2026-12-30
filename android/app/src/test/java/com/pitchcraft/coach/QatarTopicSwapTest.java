package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Qatar lane (21.42s clip, measured): hero swaps 0.8-0.9s through a
 * feathered foreground mask when the TOPIC changes, pill anchored
 * outside, holds position-static between swaps. Topic-keyed swap on
 * Home session hero, Home cover and Learn continue hero; same topic
 * re-entry is the settled hold, never a replayed reveal.
 * Pure decision/geometry tier; render/device unverified.
 */
public class QatarTopicSwapTest {

    @Test public void swapOnlyOnTopicChange() {
        assertTrue(HeroTopicSwap.shouldSwap(null, "lesson/abc")); // first entry
        assertTrue(HeroTopicSwap.shouldSwap("", "lesson/abc"));
        assertTrue(HeroTopicSwap.shouldSwap("lesson/abc", "lesson/def"));
        assertFalse(HeroTopicSwap.shouldSwap("lesson/abc", "lesson/abc")); // hold
        assertFalse(HeroTopicSwap.shouldSwap("lesson/abc", ""));
        assertFalse(HeroTopicSwap.shouldSwap("lesson/abc", null));
    }

    @Test public void topicKeyFromRealIds() {
        assertEquals("lesson/abc", HeroTopicSwap.topicKey("lesson", "abc"));
        assertEquals("lesson/abc", HeroTopicSwap.topicKey("lesson", "", "abc"));
        assertEquals("", HeroTopicSwap.topicKey(null, ""));
        // Same lesson, different surface parts: identity is the id.
        assertFalse(HeroTopicSwap.shouldSwap(
                HeroTopicSwap.topicKey("lesson", "abc"),
                HeroTopicSwap.topicKey("lesson", "abc")));
    }

    @Test public void swapTimingAndFeatherInMeasuredBand() {
        // Qatar swaps measured 0.8-0.9s ease-in-out; cloud feather
        // 6-11% of inner-VP height = 4.3-8.0% of VP width, token
        // 24dp = 6.15%W at 390dp (horizontal travel transfers %W).
        assertEquals(850, MotionTokens.HERO_SWAP_MS);
        assertTrue(MotionTokens.HERO_SWAP_MS >= 800
                && MotionTokens.HERO_SWAP_MS <= 900);
        assertEquals(24, MotionTokens.MASK_FEATHER_DP);
        float featherPctW = 100f * MotionTokens.MASK_FEATHER_DP / 390f;
        assertTrue(featherPctW >= 4.3f && featherPctW <= 8.0f);
        // Ease-in-out swap front: slow-fast-slow, mean area centred.
        assertEquals(0.5f, MotionTokens.easeInOutCubic(0.5f), 0.0001f);
        assertTrue(MotionTokens.easeInOutCubic(0.25f) < 0.25f);
        assertTrue(MotionTokens.easeInOutCubic(0.75f) > 0.75f);
    }

    @Test public void settledOcclusionDepth() {
        // Foreground occludes lower 30% of the 32dp cap (~14dp peak
        // overlap incl. feather) in the held frame, cloud feather.
        assertEquals(9.6f, SettledOccluderView.depthDp(32f), 0.01f);
        assertEquals(0.30f, SettledOccluderView.DEPTH_FRACTION, 0.001f);
        // Peak depth is a plateau, not a point (VIDEO-REMEASURE:
        // the old point peak held headline-bottom depth for only
        // ~7.9%W and read as scrim foot in settled pixels). Home
        // peak moved 0.72 -> 0.52 (run-867: plateau 0.58..0.86 sat
        // past the headline's end, occluding no type); 0.52 holds
        // depth across 0.38..0.66 = 28%W under the headline mass,
        // and the plateau clamps inside the frame near either edge.
        assertEquals(0.52f, MockHome.HOME_OCCLUDER_PEAK_X, 0.001f);
        assertEquals(0.38f, SettledOccluderView.plateauLeft(
                MockHome.HOME_OCCLUDER_PEAK_X), 0.001f);
        assertEquals(0.66f, SettledOccluderView.plateauRight(
                MockHome.HOME_OCCLUDER_PEAK_X), 0.001f);
        assertTrue(SettledOccluderView.plateauWidth(
                MockHome.HOME_OCCLUDER_PEAK_X) >= 0.25f);
        // Height: title bottom 216dp + cap depth + cloud-feather
        // erosion (~12dp at 24dp feather). At the old 230dp the
        // feathered edge never reached the glyphs (run-867).
        // Cycle-2: 262 = old 248 plateau depth + 5.5% headroom, so
        // the bowed plateau keeps its absolute depth while the
        // feathered edge is no longer clipped flat by the view top
        // (renders-931: flat plateau sliced the "game" descenders).
        // Cycle 4 (renders-950): gentler bow + shorter occluder
        // -- 256dp, 9.5% headroom, 0.09 bow (~11.5dp rise) so
        // occlusion depth varies across the headline without
        // slicing "game" at ~60% dim.
        // Cycle 5 (renders-978, measured): the 24dp feather
        // still greyed the "ga" x-height (max luminance
        // 104-180 vs 238 elsewhere). Home now settles at 250dp
        // with a 10dp feather: plateau centre on the baseline,
        // clean foreground cut, swap mask feather unchanged.
        assertEquals(250, MockHome.HOME_OCCLUDER_H_DP);
        assertEquals(10, MockHome.HOME_OCCLUDER_FEATHER_DP);
        assertTrue(MockHome.HOME_OCCLUDER_FEATHER_DP
                < MotionTokens.MASK_FEATHER_DP);
        assertEquals(0.09f, SettledOccluderView.BOW_FRACTION, 0.001f);
        assertEquals(0.095f, SettledOccluderView.plateauYFraction(),
                0.001f);
        assertTrue(SettledOccluderView.bowRiseDp(
                MockHome.HOME_OCCLUDER_H_DP) >= 11f);
        assertTrue(SettledOccluderView.bowRiseDp(
                MockHome.HOME_OCCLUDER_H_DP) < 12.5f);
        // Video check 22 Dec: rail whole above the dock, so the
        // anchored group rises back (drop 72 -> 12) and the
        // pill->rail band is 16dp on 891dp with the card foot
        // 12dp clear of the dock top.
        assertEquals(12, MockHome.CONTENT_DROP_DP);
        // Lane A redo: hero 552 + three 80dp rows + 56dp summary
        // fit the 891 viewport above the dock band.
        int firstViewport = MockHome.heroHeightDp(891) + 3 * 80; // summary row scrolls
        assertTrue(firstViewport <= 891 - 64);
        // Plateau sits 18..30dp past the title bottom (216dp):
        // lower-third occlusion, not a glyph slice.
        float pastTitle = SettledOccluderView.plateauDepthDp(
                MockHome.HOME_OCCLUDER_H_DP) - 216f;
        assertTrue("plateau past title " + pastTitle,
                pastTitle >= 18f && pastTitle <= 30f);
        // Rim colour is pure bit arithmetic (no Color on the
        // plain JVM): alpha pinned, channels lightened 62%.
        int rimBlack = SettledOccluderView.rimColor(0xFF000000);
        assertEquals(SettledOccluderView.RIM_ALPHA, rimBlack >>> 24);
        assertEquals(158, (rimBlack >> 16) & 0xFF);
        assertEquals(158, (rimBlack >> 8) & 0xFF);
        assertEquals(158, rimBlack & 0xFF);
        assertEquals(255, SettledOccluderView.rimColor(0xFFFFFFFF)
                & 0xFF);
        assertTrue(SettledOccluderView.bowRiseDp(
                MockHome.HOME_OCCLUDER_H_DP) >= 4f);
        // Feather erosion term is Home's settled feather now,
        // not the swap mask's (cycle 5 above).
        assertTrue(SettledOccluderView.plateauDepthDp(
                MockHome.HOME_OCCLUDER_H_DP) - 216
                >= SettledOccluderView.depthDp(36f)
                        + MockHome.HOME_OCCLUDER_FEATHER_DP / 2f);
        // Rim blur capped below stroke width so the rim survives
        // cloud feather (Analyse feather-0 rim read at same alpha).
        assertEquals(0f, SettledOccluderView.rimBlurDp(0), 0.001f);
        assertEquals(2f, SettledOccluderView.rimBlurDp(
                MotionTokens.MASK_FEATHER_DP), 0.001f);
        assertTrue(SettledOccluderView.rimBlurDp(
                MotionTokens.MASK_FEATHER_DP)
                < SettledOccluderView.RIM_STROKE_DP);
        assertEquals(0.02f, SettledOccluderView.plateauLeft(0.05f), 0.001f);
        assertEquals(0.98f, SettledOccluderView.plateauRight(0.95f), 0.001f);
        assertTrue(SettledOccluderView.plateauWidth(0.05f) > 0f);
        assertTrue(SettledOccluderView.plateauWidth(0.95f) > 0f);
        // Rim dies into the valley (run-888 Learn settle: unfaded
        // rim luminance ~86-89 across the full width incl. valley
        // edges, over ground ~15 -- a frame-wide contour line).
        // Home peak 0.52: full across plateau 0.38..0.66, fading
        // linearly down each shoulder to zero at both frame edges
        // (the edge curve reaches valley height there for every
        // peak, so no rim may contour the valley).
        float peak = MockHome.HOME_OCCLUDER_PEAK_X;
        assertEquals(0f, SettledOccluderView.rimAlphaAt(0f, peak), 0.001f);
        assertEquals(0.579f, SettledOccluderView.rimAlphaAt(0.22f, peak), 0.001f);
        assertEquals(1f, SettledOccluderView.rimAlphaAt(0.38f, peak), 0.001f);
        assertEquals(1f, SettledOccluderView.rimAlphaAt(peak, peak), 0.001f);
        assertEquals(1f, SettledOccluderView.rimAlphaAt(0.66f, peak), 0.001f);
        assertEquals(0.529f, SettledOccluderView.rimAlphaAt(0.82f, peak), 0.001f);
        assertEquals(0f, SettledOccluderView.rimAlphaAt(1f, peak), 0.001f);
        // Off-centre EditorialUi peak 0.72 (plateau 0.58..0.86):
        // long left fade, short right fade, zero at both edges.
        assertEquals(0f, SettledOccluderView.rimAlphaAt(0f, 0.72f), 0.001f);
        assertEquals(0.5f, SettledOccluderView.rimAlphaAt(0.29f, 0.72f), 0.001f);
        assertEquals(1f, SettledOccluderView.rimAlphaAt(0.72f, 0.72f), 0.001f);
        assertEquals(0.5f, SettledOccluderView.rimAlphaAt(0.93f, 0.72f), 0.001f);
        assertEquals(0f, SettledOccluderView.rimAlphaAt(1f, 0.72f), 0.001f);
    }

    @Test public void orbitThumbGeometry() {
        // Qatar orbit discs ~6% of card width: the measured 24dp
        // disc is 5.8%W at the 411dp capture width, 6.2%W at 390dp
        // (cycle-2: the 28dp floor read as a generic app stack),
        // inside a 48dp touch target, 12dp inside the hero edge.
        assertEquals(24, MockHome.ORBIT_THUMB_DP);
        assertEquals(48, MockHome.ORBIT_TOUCH_DP);
        assertTrue(MockHome.orbitThumbShare(411f) >= 0.055f
                && MockHome.orbitThumbShare(411f) <= 0.065f);
        assertTrue(MockHome.orbitThumbShare(390f) >= 0.055f
                && MockHome.orbitThumbShare(390f) <= 0.065f);
        assertEquals(0f, MockHome.orbitThumbShare(0f), 0.001f);
    }

    @Test public void orbitTapSwapLabelsKeysAndHeadline() {
        // Non-current thumb swaps the hero topic in place; the
        // current thumb starts the session. Labels say which.
        assertEquals("Session topic: Rondo 5v2. Show in hero",
                MockHome.orbitLabel("Rondo 5v2", false));
        assertEquals("Session topic: Rondo 5v2, current hero topic. "
                        + "Start session",
                MockHome.orbitLabel("Rondo 5v2", true));
        // Orbit topic identity is stable per photo+title and
        // distinct across topics, so the mask swap fires exactly
        // on a topic change and holds on the same topic.
        assertEquals(MockHome.orbitTopicKey("cones", "Rondo 5v2"),
                MockHome.orbitTopicKey("cones", "Rondo 5v2"));
        assertTrue(HeroTopicSwap.shouldSwap(
                MockHome.orbitTopicKey("goal", "Pressing triggers"),
                MockHome.orbitTopicKey("cones", "Rondo 5v2")));
        assertFalse(HeroTopicSwap.shouldSwap(
                MockHome.orbitTopicKey("cones", "Rondo 5v2"),
                MockHome.orbitTopicKey("cones", "Rondo 5v2")));
        // Whole-screen redesign (owner 2026-12-28): orbit photos
        // are the cinematic set, not the bright goal/aerial/cones.
        assertEquals(0, MockHome.orbitIndexForPhoto("club_cruyff"));
        assertEquals(1, MockHome.orbitIndexForPhoto("nightstadium"));
        assertEquals(2, MockHome.orbitIndexForPhoto("tunnel"));
        assertEquals(-1, MockHome.orbitIndexForPhoto("goal"));
        // Swapped headline: full display size for short topics,
        // stepped down (never above display) for long real titles.
        assertEquals(HeroState.DISPLAY_SP,
                MockHome.orbitHeadlineSp("Rondo 5v2"), 0.001f);
        assertEquals(42f, MockHome.orbitHeadlineSp(
                "Counter-pressing after losing the ball"), 0.001f);
        assertEquals(34f, MockHome.orbitHeadlineSp(
                "Scanning before receiving under pressure from the "
                        + "blind side"), 0.001f);
        assertTrue(MockHome.orbitHeadlineSp(null) <= HeroState.DISPLAY_SP);
        // Swap-back to the initial topic restores the opening
        // session headline, not the topic title (run-867 gap);
        // other topics keep their own existing title.
        assertEquals(MockHome.INITIAL_HEADLINE,
                MockHome.orbitHeadline("Pressing triggers", true));
        assertEquals("Rondo 5v2",
                MockHome.orbitHeadline("Rondo 5v2", false));
        assertEquals("", MockHome.orbitHeadline(null, false));
    }

    @Test public void orbitVisibleLabelsAndArc() {
        // Visible label is the existing title's own topic words on
        // one line, never invented, never an ellipsis (cycle-2:
        // the 2-line pill truncated the lead topic to "How to
        // Understand...", naming no topic).
        assertEquals("Rondo 5v2", MockHome.orbitShortLabel("Rondo 5v2"));
        assertEquals("Pressing triggers",
                MockHome.orbitShortLabel("Pressing triggers"));
        assertEquals("Pressing analysis",
                MockHome.orbitShortLabel("Pressing analysis"));
        // Framing words and trailing clauses drop; the topic stays.
        assertEquals("Understand Football", MockHome.orbitShortLabel(
                "How to Understand Football as a Tactical System"));
        assertEquals("Counter",
                MockHome.orbitShortLabel("Counter, from the left"));
        assertEquals("", MockHome.orbitShortLabel(null));
        assertEquals("", MockHome.orbitShortLabel("  "));
        String longTitle = "Scanning before receiving under pressure";
        String shortLabel = MockHome.orbitShortLabel(longTitle);
        assertTrue(shortLabel.length()
                <= MockHome.ORBIT_LABEL_MAX_CHARS);
        assertTrue(longTitle.startsWith(shortLabel));
        assertFalse(shortLabel.contains("\u2026"));
        // Single-line pill (max 120dp, hugs its text) + 48dp target
        // stays inside the hero width at phone widths.
        assertEquals(176, MockHome.ORBIT_LABEL_W_DP);
        assertTrue(MockHome.ORBIT_LABEL_W_DP + MockHome.ORBIT_TOUCH_DP
                + MockHome.ORBIT_RIGHT_INSET_DP < 390);
        assertTrue(MockHome.ORBIT_ARC_BULGE_DP > 0);
        // Critique fix 3: size hierarchy, only current labelled.
        // Current disc leads, neighbours recede, both inside the
        // unchanged 48dp touch target; label column + gap +
        // target is exactly the wrap width.
        assertEquals(36, MockHome.orbitThumbDp(true));
        assertEquals(20, MockHome.orbitThumbDp(false));
        assertTrue(MockHome.orbitThumbDp(true) < MockHome.ORBIT_TOUCH_DP);
        assertEquals(MockHome.ORBIT_LABEL_W_DP,
                MockHome.ORBIT_LABEL_TEXT_W_DP + 8
                        + MockHome.ORBIT_TOUCH_DP);
    }

    @Test public void heroWorldGeometry() {
        // 0.80H is now only the content-anchor line (headline /
        // occluder / pill); the hero world itself is 100%H, the
        // pill 79%W, the rail peek 11%H above the dock (below).
        assertEquals(675, HeroState.heightDp(844));
        assertEquals(0.11f, HeroState.RAIL_PEEK_FRACTION, 0.001f);
        assertEquals(52f, HeroState.DISPLAY_SP, 0.001f); // raised 21 Dec render check; see HeroState
        // Parallax fg:mid:bg 1.6:1.0:0.5, headline leads.
        assertEquals(1.6f, MotionTokens.PARALLAX_FG, 0.001f);
        assertEquals(1.0f, MotionTokens.PARALLAX_MID, 0.001f);
        assertEquals(0.5f, MotionTokens.PARALLAX_BG, 0.001f);
    }

    @Test public void fullBleedPillAndRailPeekGeometry() {
        // Lane A redo (owner 2/20): hero 62%H, rows in the first
        // viewport. Was: 100%H poster hero, rows below the fold.
        assertEquals(523, MockHome.heroHeightDp(844));
        assertEquals(552, MockHome.heroHeightDp(891));
        assertEquals(0, MockHome.heroHeightDp(0));
        assertEquals(0, MockHome.anchorExtensionDp(844));
        assertEquals(0, MockHome.anchorExtensionDp(891));
        assertEquals(0.79f, MockHome.PILL_WIDTH_FRACTION, 0.001f);
        assertEquals(308, MockHome.pillWidthDp(390));
        assertEquals(325, MockHome.pillWidthDp(411));
        assertTrue(MockHome.pillWidthDp(390) / 390f >= 0.785f
                && MockHome.pillWidthDp(390) / 390f <= 0.795f);
        // Whole poster above the dock top (video check 22 Dec:
        // the 11%H peek sliced every card at the dock pill).
        // Peek = poster 160dp + 12dp air, capped by the
        // pill-clearance line on short viewports; the dock
        // footprint counts the nav-bar inset (cycle-1 lesson),
        // so the whole card clears the dock at every inset.
        assertEquals(167, MockHome.railPeekDp(844));
        assertEquals(172, MockHome.railPeekDp(891));
        assertEquals(MockHome.POSTER_H_DP + MockHome.RAIL_DOCK_GAP_DP,
                MockHome.railPeekDp(891));
        // Reserved dock band (ui-redesign-a): the hero fills the
        // scroll viewport above the band, so the footprint inside
        // the hero is only the 12dp rail gap, nav inset or not.
        assertEquals(12, MockHome.dockFootprintDp(0));
        assertEquals(12, MockHome.dockFootprintDp(24));
        assertEquals(12, MockHome.dockFootprintDp(-5));
        assertEquals(344, MockHome.railTopDp(844, 0));
        assertEquals(368, MockHome.railTopDp(891, 0));
        assertEquals(344, MockHome.railTopDp(844, 24));
        assertEquals(368, MockHome.railTopDp(891, 24));
        assertEquals(179, MockHome.railOverlapDp(844, 0));
        assertEquals(179, MockHome.railOverlapDp(844, 24));
        assertEquals(184, MockHome.railOverlapDp(891, 24));
        // Peek invariant to nav inset (Lane A: measured from hero foot).
        assertEquals(MockHome.railPeekDp(844),
                MockHome.heroHeightDp(844) - MockHome.dockFootprintDp(24)
                        - MockHome.railTopDp(844, 24));
        // Card foot whole above the dock at phone heights, and
        // the poster label fits inside the peek even where a
        // short viewport caps the peek below the full card.
        assertTrue(MockHome.railTopDp(844, 0) + MockHome.POSTER_H_DP
                <= 844 - MockHome.dockFootprintDp(0));
        assertTrue(MockHome.posterLabelFitsPeek(700));
        assertTrue(MockHome.posterLabelFitsPeek(844));
        assertTrue(MockHome.posterLabelFitsPeek(891));
        assertTrue(MockHome.POSTER_LABEL_H_DP
                < MockHome.railPeekDp(844));
    }
}
