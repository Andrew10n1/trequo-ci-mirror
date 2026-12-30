package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Lane B redo 2026-12-28: hybrid board math + flat radius grammar. */
public class LaneBRedoTest {
    @Test public void distanceIsTrueMetres() {
        assertEquals(105f, TacticalPitch.distanceMetres(0, 30, 100, 30), 0.01f);
        assertEquals(68f, TacticalPitch.distanceMetres(50, 0, 50, 60), 0.01f);
        assertEquals(10.5f, TacticalPitch.distanceMetres(0, 30, 10, 30), 0.01f);
    }
    @Test public void noPillRadiusSurvives() {
        assertEquals(4, TrequoTheme.snapRadiusDp(999));
        assertEquals(4, TrequoTheme.snapRadiusDp(28));
        assertEquals(0, TrequoTheme.snapRadiusDp(0));
        assertTrue(TrequoTheme.snapRadiusDp(14) <= 4);
    }
    @Test public void momentClockRoundTrips() {
        assertEquals(38 * 60_000L + 12_000L, PitchBoardView.parseMomentClock("38:12"));
        assertEquals("38:12", PitchBoardView.momentClock(38 * 60_000L + 12_000L));
        assertEquals(-1, PitchBoardView.parseMomentClock("38:99"));
        assertEquals(-1, PitchBoardView.parseMomentClock("soon"));
    }
    @Test public void analyseHeroIsNotGreenPhoto() {
        assertTrue(AnalyseStudyWorld.HERO_DESAT >= 0.8f);
    }
}
