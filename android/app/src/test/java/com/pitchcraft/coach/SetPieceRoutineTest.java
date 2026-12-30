package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Set-piece routine design: delivery, target, logic — judged keep/change/drop by outcome. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SetPieceRoutineTest {

    @Test
    public void fourDeliveriesAndNothingElse() {
        assertEquals("Near post", SetPieceRoutine.deliveryLabel("near-post"));
        assertEquals("Far post", SetPieceRoutine.deliveryLabel("far-post"));
        assertEquals("Edge of the box", SetPieceRoutine.deliveryLabel("edge-of-box"));
        assertEquals("Short", SetPieceRoutine.deliveryLabel("short"));
        assertEquals("", SetPieceRoutine.deliveryLabel("long"));
        assertEquals("", SetPieceRoutine.deliveryLabel(null));
        assertTrue(SetPieceRoutine.validDelivery("short"));
        assertFalse(SetPieceRoutine.validDelivery("long"));
    }

    @Test
    public void designCheckNamesWhatIsMissing() {
        assertEquals("", SetPieceRoutine.designCheck("near-post", "Mandzukic", "The near-post run beats the zonal line."));
        assertTrue(SetPieceRoutine.designCheck("long", "Mandzukic", "Why").contains("Pick a delivery"));
        assertTrue(SetPieceRoutine.designCheck("near-post", "   ", "Why").contains("Name the target"));
        assertTrue(SetPieceRoutine.designCheck("near-post", "Mandzukic", "  ").contains("Write why"));
    }

    @Test
    public void onlyTheVerifiedEventHasAnOutcome() {
        MatchClipStore.Clip featured = new MatchClipStore.Clip();
        featured.eventId = "statsbomb:8658:677";
        assertEquals(SetPieceRoutine.FEATURED_OUTCOME, SetPieceRoutine.outcomeFor(featured));
        MatchClipStore.Clip other = new MatchClipStore.Clip();
        other.eventId = "statsbomb:8658:678";
        assertEquals("", SetPieceRoutine.outcomeFor(other));
        assertEquals("", SetPieceRoutine.outcomeFor(new MatchClipStore.Clip()));
        assertEquals("", SetPieceRoutine.outcomeFor(null));
    }

    @Test
    public void verdictsAreKeepChangeDropOnly() {
        assertEquals("Keep", SetPieceRoutine.verdictLabel("keep"));
        assertEquals("Change", SetPieceRoutine.verdictLabel("change"));
        assertEquals("Drop", SetPieceRoutine.verdictLabel("drop"));
        assertEquals("", SetPieceRoutine.verdictLabel("maybe"));
        assertTrue(SetPieceRoutine.validVerdict("drop"));
        assertFalse(SetPieceRoutine.validVerdict("keep-it"));
    }

    @Test
    public void recordTitleAndDetailQuoteTheOutcome() {
        assertEquals("Set-piece routine: Near post", SetPieceRoutine.recordTitle("near-post"));
        String detail = SetPieceRoutine.recordDetail("keep", "The near-post run beat the zonal line.",
                SetPieceRoutine.FEATURED_OUTCOME);
        assertTrue(detail.startsWith("Keep — The near-post run beat the zonal line."));
        assertTrue(detail.contains("France 1-0, 18'"));
        assertTrue(SetPieceRoutine.recordDetail("drop", "", "").contains("Drop"));
    }
}
