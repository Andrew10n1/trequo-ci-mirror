package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Audit item 3 (10 Dec 2026): the Expected Threat pitch overlay and its
 * legend lines. Written, not run: no compile / test / device / CI is
 * possible in this environment.
 */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ExpectedThreatOverlayTest {

    private static List<StatsBombStore.Event> thinEvents() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertNotNull(m);
        return m.events;
    }

    @Test
    public void thinDataOverlayIsUnavailableWithAReason() {
        StatsBombPitchOverlays.ExpectedThreatOverlay overlay =
                StatsBombPitchOverlays.expectedThreat(thinEvents(), "France");
        assertFalse(overlay.isAvailable());
        assertTrue(overlay.isEmpty());
        assertTrue(overlay.reading().contains("xT not fitted"));
        List<String> lines = AnalysingLegend.xtLines(overlay);
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains("xT not fitted"));
    }

    @Test
    public void fittedOverlayCarriesCellsTopPassesAndTotal() {
        List<StatsBombStore.Event> events = ExpectedThreatTest.fitEvents();
        StatsBombPitchOverlays.ExpectedThreatOverlay overlay =
                StatsBombPitchOverlays.expectedThreat(events, "France");
        assertTrue(overlay.isAvailable());
        assertFalse(overlay.isEmpty());
        assertTrue(overlay.maxValue > 0.0);
        // The overlay total is the model's team total, not a second number:
        // a team can genuinely create negative xT, so this checks equality.
        ExpectedThreat.Fit fit = ExpectedThreat.fit(events);
        assertEquals(ExpectedThreat.teamXt(fit, events, "France"), overlay.teamXt, 0.0001);
        assertFalse(overlay.topPasses.isEmpty());
        assertTrue(overlay.topPasses.get(0).value > 0.0);
        // Cells sit on the 10 x 10-yard grid.
        for (StatsBombPitchOverlays.XtZoneCell cell : overlay.cells) {
            assertEquals(10.0, cell.x1 - cell.x0, 0.001);
            assertEquals(10.0, cell.y1 - cell.y0, 0.001);
            assertTrue(cell.value > 0.0);
        }
        assertTrue(overlay.reading().contains("xT"));
        List<String> lines = AnalysingLegend.xtLines(overlay);
        assertTrue(lines.size() >= 2);
        assertTrue(lines.get(0).contains("xT value"));
        assertTrue(lines.get(1).contains("Team xT"));
    }

    @Test
    public void otherTeamWithNoEventsHasNoOverlay() {
        StatsBombPitchOverlays.ExpectedThreatOverlay overlay =
                StatsBombPitchOverlays.expectedThreat(ExpectedThreatTest.fitEvents(), "Croatia");
        assertTrue(overlay.isAvailable());
        assertEquals(0.0, overlay.teamXt, 0.0);
        assertTrue(overlay.topPasses.isEmpty());
    }
}
