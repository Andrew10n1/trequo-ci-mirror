package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R6 part C: archive/trends/trainer graphics never overflow, slope or lie. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ArchiveTrainerStageTest {

    @Test
    public void shareOfBoundsAndEmpty() {
        assertEquals(0f, ArchiveTrainerStage.shareOf(0, 2), 0.001f);
        assertEquals(0.5f, ArchiveTrainerStage.shareOf(1, 2), 0.001f);
        assertEquals(1f, ArchiveTrainerStage.shareOf(3, 2), 0.001f);
        assertEquals(0f, ArchiveTrainerStage.shareOf(1, 0), 0.001f);
        assertEquals(0f, ArchiveTrainerStage.shareOf(Double.NaN, 2), 0.001f);
        assertEquals(0f, ArchiveTrainerStage.shareOf(-1, 2), 0.001f);
    }

    @Test
    public void duelShareLevelAndLopsided() {
        assertEquals(0.5f, ArchiveTrainerStage.duelShare(0, 0), 0.001f);
        assertEquals(0.5f, ArchiveTrainerStage.duelShare(1.2, 1.2), 0.001f);
        assertTrue(ArchiveTrainerStage.duelShare(2.0, 0.5) > 0.5f);
        assertEquals(0f, ArchiveTrainerStage.duelShare(0, 1), 0.001f);
        assertEquals(0.5f, ArchiveTrainerStage.duelShare(Double.NaN, Double.NaN), 0.001f);
    }

    @Test
    public void dotHeightFlatSeriesSitsMidChart() {
        // Dots only: a flat series must not invent a slope.
        assertEquals(0.5f, ArchiveTrainerStage.dotHeight(2, 2, 2), 0.001f);
        assertEquals(0f, ArchiveTrainerStage.dotHeight(1, 1, 3), 0.001f);
        assertEquals(1f, ArchiveTrainerStage.dotHeight(3, 1, 3), 0.001f);
        assertEquals(0.5f, ArchiveTrainerStage.dotHeight(2, 1, 3), 0.001f);
        assertEquals(0.5f, ArchiveTrainerStage.dotHeight(Double.NaN, 1, 3), 0.001f);
    }

    @Test
    public void resultKindAndPipCap() {
        assertEquals('W', ArchiveTrainerStage.resultKind(2, 1));
        assertEquals('D', ArchiveTrainerStage.resultKind(1, 1));
        assertEquals('L', ArchiveTrainerStage.resultKind(0, 3));
        assertEquals(0, ArchiveTrainerStage.pipCount(-2));
        assertEquals(3, ArchiveTrainerStage.pipCount(3));
        assertEquals(10, ArchiveTrainerStage.pipCount(40));
    }

    @Test
    public void minuteShareClampsToNinety() {
        assertEquals(0f, ArchiveTrainerStage.minuteShare(0), 0.001f);
        assertEquals(0.5f, ArchiveTrainerStage.minuteShare(45), 0.001f);
        assertEquals(1f, ArchiveTrainerStage.minuteShare(90), 0.001f);
        assertEquals(1f, ArchiveTrainerStage.minuteShare(120), 0.001f);
    }

    @Test
    public void monthTitlePreserved() {
        assertEquals("December 2026", SeasonArchiveView.monthTitle("2026-12"));
        assertEquals("not-a-month", SeasonArchiveView.monthTitle("not-a-month"));
    }
}
