package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Audit finding 2: fit reasons, one-cue budget, undo/export copy. */
public class DrillPreviewPickerTest {

    @Test public void fitsWhenSquadAndTimeAllow() {
        assertTrue(DrillPreviewPicker.fits(16, 12, 16, 20));
        assertEquals("", DrillPreviewPicker.fitReason(16, 12, 16, 20));
    }

    @Test public void squadFailureExplainsItself() {
        assertFalse(DrillPreviewPicker.fits(18, 12, 16, 90));
        assertEquals("Needs 18 players — you have 16",
                DrillPreviewPicker.fitReason(18, 12, 16, 90));
    }

    @Test public void timeFailureExplainsItself() {
        assertEquals("Needs 20 min — 8 left",
                DrillPreviewPicker.fitReason(12, 20, 16, 8));
        assertEquals("Needs 20 min — 0 left",
                DrillPreviewPicker.fitReason(12, 20, 16, 0));
    }

    @Test public void unknownSquadOrTimeNeverBlocks() {
        assertTrue(DrillPreviewPicker.fits(22, 30, 0, -1));
    }

    @Test public void oneCueIsFirstPointOnly() {
        DrillLibraryData.Drill d = new DrillLibraryData.Drill("x", "Rondo", "Possession",
                "int", 12, 16, "Why text", "src",
                new String[]{"Scan before it arrives. Then play forward.", "Second point"},
                null, 12f, new String[0]);
        assertEquals("Scan before it arrives.", DrillPreviewPicker.oneCue(d));
    }

    @Test public void addedAndExportCopyStayPlain() {
        assertEquals("Added · 12 min — Rondo", DrillPreviewPicker.addedCopy("Rondo", 12));
        String fail = DrillPreviewPicker.exportFailureCopy();
        assertTrue(fail.contains("session is safe"));
        assertFalse(fail.contains("Exception"));
    }
}
