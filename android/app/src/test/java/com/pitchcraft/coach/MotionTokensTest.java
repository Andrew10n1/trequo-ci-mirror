package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Redesign slice 1: token values stay within +/-10% of REFERENCE-MAP beats. */
public class MotionTokensTest {
    private static void within10(int token, int reference) {
        assertTrue(token + " vs " + reference,
                Math.abs(token - reference) <= Math.round(reference * 0.10f));
    }

    @Test public void tokensMatchReferenceMap() {
        // Inner-viewport re-measure: Qatar swap 0.8-0.9s, Planets
        // morph 1.1s, Netflix expand/focus, Awwwards stagger/push.
        within10(MotionTokens.HERO_SWAP_MS, 850);
        within10(MotionTokens.APPROACH_MS, 1100);
        within10(MotionTokens.COVER_EXPAND_MS, 1000);
        within10(MotionTokens.READER_EXPAND_MS, 1000);
        within10(MotionTokens.COVER_FOCUS_MS, 600);
        within10(MotionTokens.CAMERA_TO_BOARD_MS, 1100);
        within10(MotionTokens.CAMERA_PUSH_1_MS, 1800);
        within10(MotionTokens.CAMERA_PUSH_2_MS, 3300);
        within10(MotionTokens.CAMERA_CONTINUOUS_MS, 3300);
        within10(MotionTokens.DATA_STAGGER_MS, 250);
        within10(MotionTokens.TYPE_STAGGER_MS, 250);
        within10(MotionTokens.REVEAL_MS, 900);
        assertEquals(850, MotionTokens.HERO_SWAP_MS);
        assertEquals(1000, MotionTokens.READER_EXPAND_MS);
        assertEquals(1800, MotionTokens.CAMERA_PUSH_1_MS);
        assertEquals(3300, MotionTokens.CAMERA_PUSH_2_MS);
        assertEquals(250, MotionTokens.DATA_STAGGER_MS);
        assertEquals(250, MotionTokens.TYPE_STAGGER_MS);
        // Hard occlusion type: no feather band. Cover-copy keeps
        // the narrower Qatar feather (18dp = 4.6%W, in band).
        assertEquals(0, MotionTokens.TYPE_FEATHER_DP);
        assertEquals(18, MotionTokens.COPY_FEATHER_DP);
        // Planets dome timeline deleted (P1-05); carousel beat remains.
        assertEquals(1000, MotionTokens.PLANETS_CAROUSEL_MS);
        // Fast-attack expand: ~58% bounds travel at 350ms.
        float at350 = MotionTokens.easeOutQuad(350f / MotionTokens.READER_EXPAND_MS);
        assertTrue("travel at 350ms " + at350, at350 > 0.50f && at350 < 0.65f);
    }

    @Test public void parallaxRatios() {
        assertEquals(1.6f, MotionTokens.PARALLAX_FG, 0.001f);
        assertEquals(1.0f, MotionTokens.PARALLAX_MID, 0.001f);
        assertEquals(0.5f, MotionTokens.PARALLAX_BG, 0.001f);
    }

    @Test public void easingsEndpointsAndMonotonic() {
        for (float[] curve : new float[][]{{0f}, {1f}}) {
            assertEquals(curve[0], MotionTokens.easeInOutCubic(curve[0]), 0.001f);
            assertEquals(curve[0], MotionTokens.easeOutQuint(curve[0]), 0.001f);
        }
        float prev = -1f;
        for (int i = 0; i <= 20; i++) {
            float v = MotionTokens.easeInOutCubic(i / 20f);
            assertTrue(v >= prev);
            prev = v;
        }
        assertEquals(0f, MotionTokens.easeInOutCubic(-1f), 0.001f);
        assertEquals(1f, MotionTokens.easeOutQuint(2f), 0.001f);
    }

    /* Motion-pacing matrix (proof lane 2026-12-31 train69):
     * reference beats above were asserted, but the utility tier,
     * the cinematic tier ordering, and the whole TrequoTheme
     * 150-250ms vocabulary were restated in comments only -- a
     * token could drift out of its band silently. 32 duration
     * cells (8 utility + 8 cinematic + 16 theme) + 6 easing
     * curves full-range. A failure names the token: fix the
     * token or its documented band, never widen the band here.
     * Named divergences pinned, not hidden: sheet entrance is
     * 320ms in MotionTokens vs 380ms in TrequoTheme, press is
     * 90ms vs 100/160ms down/up, MOTION_SMALL_MS 140 sits below
     * the 150-250 vocabulary its comment claims. Pacing on a
     * real frame clock stays emulator/device, not claimed. */
    private static void cell(String name, long value, long lo, long hi) {
        assertTrue(name + "=" + value + " outside " + lo + "-" + hi,
                value >= lo && value <= hi);
    }

    @Test public void utilityTierDurationsStayInBand() {
        cell("PRESS_MS", MotionTokens.PRESS_MS, 60, 120);
        cell("UI_MS", MotionTokens.UI_MS, 150, 250);
        cell("SHEET_MS", MotionTokens.SHEET_MS, 200, 500);
        cell("SWEEP_MS", MotionTokens.SWEEP_MS, 500, 800);
        cell("PULSE_MS", MotionTokens.PULSE_MS, 450, 750);
        cell("AMBIENT_MS", MotionTokens.AMBIENT_MS, 3000, 6000);
        cell("GALLERY_HOLD_MS", MotionTokens.GALLERY_HOLD_MS, 1800, 2400);
        cell("GALLERY_ENTER_MS", MotionTokens.GALLERY_ENTER_MS, 450, 750);
        // Press settles faster than general UI; ambient is never
        // feedback, so it must dwarf the UI vocabulary.
        assertTrue(MotionTokens.PRESS_MS < MotionTokens.UI_MS);
        assertTrue(MotionTokens.UI_MS < MotionTokens.SHEET_MS);
        assertTrue(MotionTokens.AMBIENT_MS > 10 * MotionTokens.UI_MS);
        assertTrue(MotionTokens.GALLERY_ENTER_MS
                < MotionTokens.GALLERY_HOLD_MS);
        System.out.println("MOTION-AUDIT utility-cells=8/8");
    }

    @Test public void cinematicTierOrderingAndGeometry() {
        cell("DOCK_GLIDE_MS", MotionTokens.DOCK_GLIDE_MS, 350, 550);
        cell("CARD_SETTLE_MS", MotionTokens.CARD_SETTLE_MS, 450, 700);
        cell("COUNT_SETTLE_MS", MotionTokens.COUNT_SETTLE_MS, 600, 900);
        cell("ACTIVITY_ENTER_MS", MotionTokens.ACTIVITY_ENTER_MS, 800, 1100);
        cell("ACTIVITY_EXIT_MS", MotionTokens.ACTIVITY_EXIT_MS, 300, 600);
        cell("PAGE_SETTLE_MS", MotionTokens.PAGE_SETTLE_MS, 800, 1100);
        cell("TYPE_REVEAL_MS", MotionTokens.TYPE_REVEAL_MS, 250, 450);
        cell("AMBIENT_DRIFT_MS", MotionTokens.AMBIENT_DRIFT_MS, 4000, 8000);
        // One settle ladder: dock < card < count < enter < page,
        // exit mirrors the dock glide, type uncover is quicker
        // than one stagger step plus itself fits the data phase.
        assertTrue(MotionTokens.DOCK_GLIDE_MS < MotionTokens.CARD_SETTLE_MS);
        assertTrue(MotionTokens.CARD_SETTLE_MS < MotionTokens.COUNT_SETTLE_MS);
        assertTrue(MotionTokens.COUNT_SETTLE_MS
                < MotionTokens.ACTIVITY_ENTER_MS);
        assertTrue(MotionTokens.ACTIVITY_ENTER_MS
                < MotionTokens.PAGE_SETTLE_MS);
        assertEquals(MotionTokens.DOCK_GLIDE_MS,
                MotionTokens.ACTIVITY_EXIT_MS);
        assertTrue(MotionTokens.TYPE_REVEAL_MS < MotionTokens.REVEAL_MS);
        // Glass geometry cells: feather, dome, rise, pivot.
        assertEquals(24, MotionTokens.MASK_FEATHER_DP);
        assertEquals(0.74f, MotionTokens.DOME_WIDTH_FRACTION, 0.001f);
        assertEquals(0.33f, MotionTokens.DOME_HEIGHT_FRACTION, 0.001f);
        assertEquals(0.059f, MotionTokens.NEIGHBOUR_PEEK_FRACTION, 0.001f);
        assertEquals(18, MotionTokens.CARD_RISE_DP);
        assertEquals(0.38f, MotionTokens.PAGE_PIVOT_Y_FRACTION, 0.001f);
        System.out.println("MOTION-AUDIT cinematic-cells=8/8");
    }

    @Test public void themeVocabularyIsOneLanguage() {
        // The five named moves: exactly the 150-250ms vocabulary.
        cell("MOTION_MOVE_ENTER_MS", TrequoTheme.MOTION_MOVE_ENTER_MS, 150, 250);
        cell("MOTION_MOVE_PAGE_MS", TrequoTheme.MOTION_MOVE_PAGE_MS, 150, 250);
        cell("MOTION_MOVE_DRAW_MS", TrequoTheme.MOTION_MOVE_DRAW_MS, 150, 250);
        cell("MOTION_MOVE_VERDICT_MS", TrequoTheme.MOTION_MOVE_VERDICT_MS, 150, 250);
        cell("MOTION_MOVE_COUNT_MS", TrequoTheme.MOTION_MOVE_COUNT_MS, 150, 250);
        // Legacy names are aliases, not separate durations.
        assertEquals(TrequoTheme.MOTION_MOVE_PAGE_MS,
                TrequoTheme.MOTION_PAGE_MS);
        assertEquals(TrequoTheme.MOTION_MOVE_ENTER_MS,
                TrequoTheme.MOTION_CARD_MS);
        // Press asymmetry: down fast, release settles (100-160).
        cell("MOTION_PRESS_DOWN_MS", TrequoTheme.MOTION_PRESS_DOWN_MS, 100, 160);
        cell("MOTION_PRESS_UP_MS", TrequoTheme.MOTION_PRESS_UP_MS, 100, 200);
        assertTrue(TrequoTheme.MOTION_PRESS_DOWN_MS
                < TrequoTheme.MOTION_PRESS_UP_MS);
        // Banner exit faster than entrance; nav settle in band.
        cell("MOTION_BANNER_ENTER_MS", TrequoTheme.MOTION_BANNER_ENTER_MS, 150, 250);
        cell("MOTION_BANNER_EXIT_MS", TrequoTheme.MOTION_BANNER_EXIT_MS, 120, 220);
        assertTrue(TrequoTheme.MOTION_BANNER_EXIT_MS
                < TrequoTheme.MOTION_BANNER_ENTER_MS);
        cell("MOTION_NAV_MS", TrequoTheme.MOTION_NAV_MS, 120, 250);
        // Documented exceptions keep their own bands: sheet is a
        // modal-class 200-500, tactical is content time 400-900,
        // stagger is a delay shorter than the move it offsets.
        cell("MOTION_SHEET_MS", TrequoTheme.MOTION_SHEET_MS, 200, 500);
        cell("MOTION_TACTICAL_MS", TrequoTheme.MOTION_TACTICAL_MS, 400, 900);
        cell("MOTION_STAGGER_MS", TrequoTheme.MOTION_STAGGER_MS, 20, 80);
        assertTrue(TrequoTheme.MOTION_STAGGER_MS
                < TrequoTheme.MOTION_MOVE_ENTER_MS);
        // MOTION_SMALL_MS 140: below the vocabulary floor its
        // comment claims -- pinned exact so the gap is visible.
        assertEquals(140L, TrequoTheme.MOTION_SMALL_MS);
        // Cross-layer identity: one 220ms UI beat everywhere.
        assertEquals(MotionTokens.UI_MS, TrequoTheme.MOTION_MOVE_ENTER_MS);
        assertEquals(MotionTokens.UI_MS, TrequoTheme.MOTION_BANNER_ENTER_MS);
        // Named divergences: two sheet numbers, two press
        // numbers. Pinning both sides; unifying is a UI-lane
        // call with frames, not a silent token edit here.
        assertEquals(320, MotionTokens.SHEET_MS);
        assertEquals(380L, TrequoTheme.MOTION_SHEET_MS);
        assertEquals(90, MotionTokens.PRESS_MS);
        System.out.println("MOTION-AUDIT theme-cells=16/16");
    }

    @Test public void easingCurvesFullRangeCharacter() {
        // All six curves: exact endpoints, clamped outside.
        java.util.function.DoubleUnaryOperator[] curves = {
                t -> MotionTokens.easeInOutCubic((float) t),
                t -> MotionTokens.easeOutQuad((float) t),
                t -> MotionTokens.easeOutQuint((float) t),
                t -> MotionTokens.easeEmphasized((float) t),
                t -> MotionTokens.easeStandard((float) t),
                t -> MotionTokens.easeSpringSettle((float) t)};
        String[] names = {"easeInOutCubic", "easeOutQuad",
                "easeOutQuint", "easeEmphasized", "easeStandard",
                "easeSpringSettle"};
        for (int c = 0; c < curves.length; c++) {
            assertEquals(names[c] + "(0)", 0.0,
                    curves[c].applyAsDouble(0), 0.001);
            assertEquals(names[c] + "(1)", 1.0,
                    curves[c].applyAsDouble(1), 0.001);
            assertEquals(names[c] + "(-0.5)", 0.0,
                    curves[c].applyAsDouble(-0.5), 0.001);
            assertEquals(names[c] + "(1.5)", 1.0,
                    curves[c].applyAsDouble(1.5), 0.001);
        }
        // Non-spring curves never go backwards or overshoot.
        for (int c = 0; c < 5; c++) {
            double prev = 0;
            for (int i = 0; i <= 100; i++) {
                double v = curves[c].applyAsDouble(i / 100.0);
                assertTrue(names[c] + " monotonic at " + i, v >= prev);
                assertTrue(names[c] + " overshoot at " + i, v <= 1.0);
                prev = v;
            }
        }
        // Spring settle: overshoot is a breath (max ~1.026),
        // never a bounce; standard curve is fast-attack.
        double max = 0;
        for (int i = 0; i <= 100; i++) {
            max = Math.max(max,
                    MotionTokens.easeSpringSettle(i / 100f));
        }
        assertTrue("spring max " + max, max > 1.02 && max <= 1.03);
        float stdMid = MotionTokens.easeStandard(0.5f);
        assertTrue("standard mid " + stdMid,
                stdMid > 0.85f && stdMid < 0.90f);
        System.out.println("MOTION-AUDIT easing-curves=6/6");
    }

    @Test public void motionMovementGate() {
        // Visible movement both halves, settled end: pass.
        assertTrue(MotionTokens.motionMoves(0.05f, 0.03f, 0.001f));
        // Frozen first half (stills-only motion): fail.
        assertTrue(!MotionTokens.motionMoves(0.001f, 0.03f, 0.001f));
        // Never settles: fail.
        assertTrue(!MotionTokens.motionMoves(0.05f, 0.03f, 0.02f));
        assertEquals(3, MotionTokens.MOTION_POSES);
    }
}
