package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Premium slice 2026-12-26: Learn one-hero (focal ball crop,
 * shadow-only duotone, gold = CTA + one number) and Coach K
 * rows (subject right third, calm-left question, one glass).
 * Pure geometry/grade pins only; the look itself is judged on
 * renders, not here.
 */
public class LearnCoachPremiumTest {
    @Test public void learnFocalShiftPutsCentreSubjectOnRightThird() {
        // Subject authored at 0.50W; shift 1/6W lands it at 2/3W.
        assertEquals(411f / 6f, MockLearn.focalShiftPx(411f), 0.01f);
        // Crop slack per side must cover the shift, no edge gap.
        assertTrue((MockLearn.FOCAL_SCALE - 1f) / 2f >= 1f / 6f);
    }

    @Test public void learnArtworkGradedToExhibitRoom() {
        float[] m = MockLearn.shadowDuotoneMatrix();
        assertEquals(20, m.length);
        // Grass (60,140,40): green must no longer dominate; the
        // graded work reads violet-grey inside the room.
        float r = m[0] * 60 + m[1] * 140 + m[2] * 40 + m[4];
        float g = m[5] * 60 + m[6] * 140 + m[7] * 40 + m[9];
        float b = m[10] * 60 + m[11] * 140 + m[12] * 40 + m[14];
        assertTrue("green dominant: " + r + "," + g + "," + b, b >= g && g - r <= 15f);
        // Chroma compressed: channel spread far below source 100.
        assertTrue(Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 30f);
        // Highlights stay light (lavender-white, blue leads).
        float wr = m[0] * 255 + m[1] * 255 + m[2] * 255 + m[4];
        float wg = m[5] * 255 + m[6] * 255 + m[7] * 255 + m[9];
        float wb = m[10] * 255 + m[11] * 255 + m[12] * 255 + m[14];
        assertTrue(wr >= 240f && wg >= 220f && wb >= wr);
        assertEquals(0xFFE3C078, MockLearn.GOLD);
    }

    @Test public void coachSubjectWindowClearTypeBandsProtected() {
        // Subject head zone ~34%H stays clear of wash.
        assertTrue(MockCoach.scrimAlphaAt(0.34f) <= 0.22f);
        // Head row at the top and the glass foot keep contrast.
        assertTrue(MockCoach.scrimAlphaAt(0f) >= 0.60f);
        assertTrue(MockCoach.scrimAlphaAt(0.82f) >= 0.80f);
        assertEquals(0.97f, MockCoach.scrimAlphaAt(1f), 0.001f);
        assertTrue(MockCoach.PHOTO_DESAT >= 0.8f); // duotone coachk2, was <=0.15 pre-train39
    }

    @Test public void coachScrimStopsOrderedVioletOnly() {
        assertEquals(MockCoach.SCRIM_POS.length, MockCoach.SCRIM_ALPHA.length);
        assertEquals(MockCoach.SCRIM_POS.length, MockCoach.scrimColors().length);
        for (int i = 1; i < MockCoach.SCRIM_POS.length; i++) {
            assertTrue(MockCoach.SCRIM_POS[i] > MockCoach.SCRIM_POS[i - 1]);
        }
        for (int color : MockCoach.scrimColors()) {
            assertEquals(0x201438, color & 0x00FFFFFF);
        }
    }
}
