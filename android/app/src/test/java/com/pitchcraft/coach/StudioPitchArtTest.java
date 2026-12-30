package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R6 part B: pitch-art pure helpers parse honestly and never invent a shape or zone. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudioPitchArtTest {

    @Test
    public void parseShapeReadsCoachWords() {
        assertArrayEquals(new int[]{4, 4, 2}, StudioPitchArt.parseShape("4-4-2 low block"));
        assertArrayEquals(new int[]{4, 2, 3, 1}, StudioPitchArt.parseShape("4-2-3-1"));
        assertArrayEquals(new int[]{3, 5, 2}, StudioPitchArt.parseShape("3-5-2"));
    }

    @Test
    public void parseShapeRefusesNonsense() {
        assertEquals(0, StudioPitchArt.parseShape(null).length);
        assertEquals(0, StudioPitchArt.parseShape("").length);
        assertEquals(0, StudioPitchArt.parseShape("banana").length);
        assertEquals(0, StudioPitchArt.parseShape("9-9-9").length);
        assertEquals(0, StudioPitchArt.parseShape("4").length);
    }

    @Test
    public void originsAndZonesStayOnPitch() {
        for (String r : SetPieceStudio.ROUTINES) {
            float[] o = StudioPitchArt.originFor(r);
            assertTrue(o[0] >= 0f && o[0] <= 1f && o[1] >= 0f && o[1] <= 1f);
        }
        assertTrue(StudioPitchArt.zoneFor("near post")[0] < StudioPitchArt.zoneFor("far post")[0]);
        assertTrue(StudioPitchArt.zoneFor("edge of the box")[1] > StudioPitchArt.zoneFor("six-yard box")[1]);
        float[] unknown = StudioPitchArt.zoneFor("wherever");
        assertEquals(0.50f, unknown[0], 0.001f);
    }

    @Test
    public void expectationZonesAreDistinctAndUnknownIsNone() {
        boolean[] seen = new boolean[5];
        for (String exp : OppositionWorkflow.EXPECTATIONS) {
            int zone = StudioPitchArt.zoneForExpectation(OppositionWorkflow.expectationLabel(exp));
            assertTrue(zone >= 0 && zone < 5);
            assertTrue(!seen[zone]);
            seen[zone] = true;
        }
        assertEquals(-1, StudioPitchArt.zoneForExpectation("They are nice"));
        assertEquals(-1, StudioPitchArt.zoneForExpectation(null));
    }

    @Test
    public void aboveFoldLabelsFitTextBudget() {
        assertTrue(PremiumUi.withinTextBudget("SCHEMATIC — YOUR DESIGN, NOT TRACKING DATA", 7));
        assertTrue(PremiumUi.withinTextBudget("EXPECTED SHAPE — YOUR READ, NOT TRACKING DATA", 7));
        assertTrue(PremiumUi.withinTextBudget("ONE MATCH · 214 EVENTS — NOT A TREND", 8));
    }
}
