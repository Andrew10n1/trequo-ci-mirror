package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Chalkboard geometry and legibility, pinned (spec SPEC-2026-12-05.md §1, §4).
 * Plain JUnit: {@link ChalkDiagram} is pure Java, no Android classes — the same
 * pattern as {@link TifoDiagram}. No invented numbers: the contrast expectations
 * are the spec §1.6 table, computed with the standard WCAG formula.
 */
public class ChalkDiagramTest {
    private static final double DELTA = 0.05;

    @Test public void arrowheadLengthIsMaxOf6dpAndTwoAndAHalfStroke() {
        assertEquals(6.0, ChalkDiagram.arrowheadLength(2.0), 0.0);
        assertEquals(6.25, ChalkDiagram.arrowheadLength(2.5), 0.0);
        assertEquals(7.5, ChalkDiagram.arrowheadLength(3.0), 0.0);
        assertEquals(6.0, ChalkDiagram.arrowheadLength(0.0), 0.0);
        assertEquals(6.0, ChalkDiagram.arrowheadLength(-2.0), 0.0);
    }

    @Test public void arrowheadHalfBaseIsFortyFivePercentOfLength() {
        assertEquals(2.8125, ChalkDiagram.arrowheadHalfBase(6.25), 0.0);
        assertEquals(2.7, ChalkDiagram.arrowheadHalfBase(6.0), 0.0);
    }

    @Test public void filledArrowheadOnAHorizontalRoute() {
        // Route (0,0) -> (10,0), 2.5 dp stroke: head 6.25 long, half-base 2.8125.
        double[] h = ChalkDiagram.filledArrowhead(0, 0, 10, 0, 2.5);
        assertEquals(10.0, h[0], 0.0);
        assertEquals(0.0, h[1], 0.0);
        assertEquals(3.75, h[2], 0.0);
        assertEquals(2.8125, h[3], 0.0);
        assertEquals(3.75, h[4], 0.0);
        assertEquals(-2.8125, h[5], 0.0);
    }

    @Test public void filledArrowheadFollowsTheLineDirection() {
        // Route (0,0) -> (0,10), 2 dp stroke: head 6 long, base across the line.
        double[] h = ChalkDiagram.filledArrowhead(0, 0, 0, 10, 2.0);
        assertEquals(0.0, h[0], 0.0);
        assertEquals(10.0, h[1], 0.0);
        assertEquals(-2.7, h[2], 0.0);
        assertEquals(4.0, h[3], 0.0);
        assertEquals(2.7, h[4], 0.0);
        assertEquals(4.0, h[5], 0.0);
    }

    @Test public void filledArrowheadCollapsesOnAZeroLengthLine() {
        double[] h = ChalkDiagram.filledArrowhead(4, 5, 4, 5, 2.5);
        // Every point is the tip (4,5): no direction, no triangle.
        assertEquals(4.0, h[0], 0.0);
        assertEquals(5.0, h[1], 0.0);
        assertEquals(4.0, h[2], 0.0);
        assertEquals(5.0, h[3], 0.0);
    }

    @Test public void filledArrowheadWithExplicitMinimumLength() {
        // Same triangle in px: stroke 7.5 px (2.5 dp at density 3), minimum head 18 px (6 dp).
        double[] h = ChalkDiagram.filledArrowhead(0, 0, 30, 0, 7.5, 18.0);
        assertEquals(30.0, h[0], 0.0);
        assertEquals(0.0, h[1], 0.0);
        assertEquals(11.25, h[2], 0.0);
        assertEquals(8.4375, h[3], 0.0);
        assertEquals(11.25, h[4], 0.0);
        assertEquals(-8.4375, h[5], 0.0);
    }

    @Test public void drawnTwiceIsTheSameArrow() {
        double[] a = ChalkDiagram.filledArrowhead(3, 7, 40, 25, 2.5);
        double[] b = ChalkDiagram.filledArrowhead(3, 7, 40, 25, 2.5);
        for (int i = 0; i < a.length; i++) assertEquals(a[i], b[i], 0.0);
    }

    @Test public void magnetRadiusFloorsAt10dp() {
        assertEquals(10f, ChalkDiagram.magnetRadiusDp(8f), 0f);
        assertEquals(10f, ChalkDiagram.magnetRadiusDp(10f), 0f);
        assertEquals(12f, ChalkDiagram.magnetRadiusDp(12f), 0f);
    }

    @Test public void hitRadiusIsAtLeast24dp() {
        assertEquals(24f, ChalkDiagram.hitRadiusDp(8f), 0f);
        assertEquals(24f, ChalkDiagram.hitRadiusDp(24f), 0f);
        assertEquals(30f, ChalkDiagram.hitRadiusDp(30f), 0f);
    }

    @Test public void chalkAlphaClampsTo180To220() {
        assertEquals(180, ChalkDiagram.clampChalkAlpha(100));
        assertEquals(200, ChalkDiagram.clampChalkAlpha(200));
        assertEquals(220, ChalkDiagram.clampChalkAlpha(255));
    }

    @Test public void zoneFillIs40OutOf255() {
        assertEquals(40, ChalkDiagram.zoneFillAlpha(255));
        assertEquals(27, ChalkDiagram.zoneFillAlpha(170));
        assertEquals(0, ChalkDiagram.zoneFillAlpha(0));
    }

    @Test public void creamOnVioletBoardPassesAaAndAaa() {
        assertEquals(13.82, ChalkDiagram.contrastRatio(ChalkDiagram.CHALK, ChalkDiagram.PITCH_GREEN), DELTA);
        assertTrue(ChalkDiagram.passesAaText(ChalkDiagram.CHALK, ChalkDiagram.PITCH_GREEN));
        assertTrue(ChalkDiagram.contrastRatio(ChalkDiagram.CHALK, ChalkDiagram.PITCH_GREEN) >= 7.0);
    }

    @Test public void goldOnVioletBoardPassesAa() {
        assertEquals(9.13, ChalkDiagram.contrastRatio(ChalkDiagram.DIAGRAM_GOLD, ChalkDiagram.PITCH_GREEN), DELTA);
        assertTrue(ChalkDiagram.passesAaText(ChalkDiagram.DIAGRAM_GOLD, ChalkDiagram.PITCH_GREEN));
    }

    @Test public void mutedChalkOnVioletBoardPassesAaButStaysBelowChalk() {
        assertEquals(9.60, ChalkDiagram.contrastRatio(ChalkDiagram.CHALK_MUTED, ChalkDiagram.PITCH_GREEN), DELTA);
        assertTrue(ChalkDiagram.passesAaText(ChalkDiagram.CHALK_MUTED, ChalkDiagram.PITCH_GREEN));
        assertTrue(ChalkDiagram.contrastRatio(ChalkDiagram.CHALK_MUTED, ChalkDiagram.PITCH_GREEN)
                < ChalkDiagram.contrastRatio(ChalkDiagram.CHALK, ChalkDiagram.PITCH_GREEN));
    }

    @Test public void mutedChalkOnTheBoardPassesAa() {
        assertEquals(9.20, ChalkDiagram.contrastRatio(ChalkDiagram.CHALK_MUTED, ChalkDiagram.DIAGRAM_BOARD), DELTA);
        assertTrue(ChalkDiagram.passesAaText(ChalkDiagram.CHALK_MUTED, ChalkDiagram.DIAGRAM_BOARD));
    }

    @Test public void creamOnTheBoardPasses() {
        assertEquals(13.24, ChalkDiagram.contrastRatio(ChalkDiagram.CHALK, ChalkDiagram.DIAGRAM_BOARD), DELTA);
        assertTrue(ChalkDiagram.passesAaText(ChalkDiagram.CHALK, ChalkDiagram.DIAGRAM_BOARD));
    }

    // -- Piece A (PR #25) geometry checks, merged from main.
    private static final double PIECE_A_DELTA = 1e-9;
    /** Delta for values derived from the float 0.45f half-base factor. */
    private static final double PIECE_A_FLOAT_DELTA = 1e-6;

    @Test public void filledTriangleTipIsTheLineEnd() {
        // A horizontal line to the right: tip at the end, base behind it, symmetric.
        double[] t = ChalkDiagram.filledArrowhead(0, 0, 10, 0, 2);
        assertEquals(10, t[0], PIECE_A_DELTA);
        assertEquals(0, t[1], PIECE_A_DELTA);
        // length = max(6, 2.5 * 2) = 6; base centre at x = 4; half-base = 0.45 * 6 = 2.7.
        assertEquals(4, t[2], PIECE_A_DELTA);
        assertEquals(2.7, t[3], PIECE_A_FLOAT_DELTA);
        assertEquals(4, t[4], PIECE_A_DELTA);
        assertEquals(-2.7, t[5], PIECE_A_FLOAT_DELTA);
    }

    @Test public void filledTriangleGrowsWithStrokeWidth() {
        // Stroke 4 dp: length = max(6, 10) = 10; half-base = 4.5.
        double[] t = ChalkDiagram.filledArrowhead(0, 0, 0, 20, 4);
        assertEquals(0, t[0], PIECE_A_DELTA);
        assertEquals(20, t[1], PIECE_A_DELTA);
        assertEquals(-4.5, t[2], PIECE_A_FLOAT_DELTA);
        assertEquals(10, t[3], PIECE_A_DELTA);
        assertEquals(4.5, t[4], PIECE_A_FLOAT_DELTA);
        assertEquals(10, t[5], PIECE_A_DELTA);
        assertEquals(10, ChalkDiagram.arrowLengthDp(4), PIECE_A_DELTA);
    }

    @Test public void filledTriangleHasAMinimumLength() {
        // Stroke 1 dp: length would be 2.5, floored to 6.
        assertEquals(6, ChalkDiagram.arrowLengthDp(1), PIECE_A_DELTA);
        assertEquals(6, ChalkDiagram.arrowLengthDp(0), PIECE_A_DELTA);
        double[] t = ChalkDiagram.filledArrowhead(0, 0, 10, 0, 0);
        assertEquals(10 - 6, t[2], PIECE_A_DELTA);
    }

    @Test public void filledTriangleIsSymmetricAboutTheLine() {
        double[] t = ChalkDiagram.filledArrowhead(2, 3, 8, 9, 3);
        // Midpoint of the two base points lies on the line, behind the tip.
        double mx = (t[2] + t[4]) / 2, my = (t[3] + t[5]) / 2;
        // On the line from (2,3) to (8,9): y - 3 == x - 2.
        assertEquals(mx - 2, my - 3, PIECE_A_DELTA);
        assertTrue(mx < 8 && my < 9);
        // Base half-width is 0.45 * length; length = max(6, 7.5) = 7.5.
        assertEquals(0.45 * 7.5, Math.hypot(t[2] - mx, t[3] - my), PIECE_A_FLOAT_DELTA);
    }

    @Test public void zeroLengthLineCollapsesOntoTheTip() {
        double[] t = ChalkDiagram.filledArrowhead(5, 5, 5, 5, 2);
        for (double v : t) assertEquals(5, v, PIECE_A_DELTA);
    }

    @Test public void chalkConstantsAreTheSpecValues() {
        assertEquals(1.5f, ChalkDiagram.PITCH_LINE_DP_MIN, 0f);
        assertEquals(2f, ChalkDiagram.PITCH_LINE_DP_MAX, 0f);
        assertEquals(2f, ChalkDiagram.ROUTE_DP_MIN, 0f);
        assertEquals(3f, ChalkDiagram.ROUTE_DP_MAX, 0f);
        assertEquals(200, ChalkDiagram.ROUTE_ALPHA);
        assertEquals(180, ChalkDiagram.CHALK_ALPHA_MIN);
        assertEquals(220, ChalkDiagram.CHALK_ALPHA_MAX);
        assertEquals(60, ChalkDiagram.CHALK_DUST_ALPHA_MIN);
        assertEquals(90, ChalkDiagram.CHALK_DUST_ALPHA_MAX);
        assertEquals(40, ChalkDiagram.ZONE_FILL_ALPHA);
        // Magnets: minimum 10 dp radius, selected ring r x 1.25 at 2.5 dp.
        assertEquals(10f, ChalkDiagram.MAGNET_MIN_RADIUS_DP, 0f);
        assertEquals(12.5f, ChalkDiagram.selectedRingRadiusDp(10f), 0f);
        assertEquals(2.5f, ChalkDiagram.MAGNET_SELECTED_RING_DP, 0f);
    }
}
