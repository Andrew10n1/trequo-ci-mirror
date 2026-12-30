package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LabStageTest {

    @Test
    public void stageClampsToRail() {
        assertEquals(0, LabStage.clampStage(-3));
        assertEquals(1, LabStage.clampStage(1));
        assertEquals(2, LabStage.clampStage(9));
    }

    @Test
    public void barShareNeverLies() {
        assertEquals(0f, LabStage.barShare(Float.NaN), 0f);
        assertEquals(0f, LabStage.barShare(-20f), 0f);
        assertEquals(0.55f, LabStage.barShare(55f), 0.001f);
        assertEquals(1f, LabStage.barShare(140f), 0f);
    }

    @Test
    public void reachedClamps() {
        assertEquals(0, LabStage.reachedCount(3, 0));
        assertEquals(2, LabStage.reachedCount(2, 5));
        assertEquals(5, LabStage.reachedCount(9, 5));
        assertTrue(LabStage.STAGE_LABELS.length == 3);
    }
}
