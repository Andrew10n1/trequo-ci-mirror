package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening (pitch overlays), video + data study, 2026-12-03.
 * Plain JVM, no Android classes. Written, not run: no compile / test / device / CI is
 * possible in this environment. Reuses the StatsBombAnalysisTest fixture.
 */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombPitchOverlaysTest {

    private static List<StatsBombStore.Event> events() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertNotNull(m);
        return m.events;
    }

    // ---- xG radius ----

    @Test
    public void radiusGrowsWithXgAndCaps() {
        assertEquals(3.0, StatsBombPitchOverlays.radiusForXg(0.0, false), 0.001);
        assertEquals(5.25, StatsBombPitchOverlays.radiusForXg(0.25, false), 0.001);
        assertEquals(12.0, StatsBombPitchOverlays.radiusForXg(1.5, false), 0.001);
        // A goal is never the smallest dot.
        assertEquals(6.0, StatsBombPitchOverlays.radiusForXg(0.0, true), 0.001);
        assertEquals(12.0, StatsBombPitchOverlays.radiusForXg(2.0, true), 0.001);
    }

    // ---- Pass network overlay ----

    @Test
    public void networkOverlayCarriesNodesAndEdgesOnThePitch() {
        StatsBombPitchOverlays.PassNetworkOverlay overlay =
                StatsBombPitchOverlays.passNetwork(events(), "France");
        assertFalse(overlay.isEmpty());
        assertEquals(3, overlay.nodes.size());
        assertEquals(3, overlay.edges.size());
        StatsBombPitchOverlays.NetworkEdgeLine top = overlay.edges.get(0);
        assertEquals("Paul Pogba", top.from);
        assertEquals("Antoine Griezmann", top.to);
        assertEquals(2, top.count);
        // Edge endpoints are the nodes' average origins (Pogba ~58.8, ~39.5 over his
        // four passes, the set-piece pass included).
        assertEquals(58.75, top.x1, 0.01);
        assertEquals(39.5, top.y1, 0.01);
        assertTrue(overlay.reading().contains("Paul Pogba → Antoine Griezmann 2 times"));
    }

    @Test
    public void networkOverlayWithNoEdgesSaysSo() {
        StatsBombPitchOverlays.PassNetworkOverlay overlay =
                StatsBombPitchOverlays.passNetwork(events(), "Croatia");
        assertTrue(overlay.edges.isEmpty());
        assertEquals("No pass link to draw \u2014 no pass was followed by a receipt.",
                overlay.reading());
    }

    // ---- Pressing heat overlay ----

    @Test
    public void pressingHeatOverlayCountsOnlyPressures() {
        StatsBombPitchOverlays.PressingHeatOverlay overlay =
                StatsBombPitchOverlays.pressingHeat(events(), "France");
        assertFalse(overlay.isEmpty());
        assertEquals(2, overlay.total);
        assertEquals(24, overlay.cells.size());
        // Both pressures sit in the middle third (x 45 and 60).
        assertTrue(overlay.reading().contains("middle"));
        assertTrue(overlay.reading().contains("2 pressures"));
        StatsBombPitchOverlays.PressingHeatOverlay none =
                StatsBombPitchOverlays.pressingHeat(events(), "Croatia");
        assertTrue(none.isEmpty());
        assertEquals("No pressure recorded for this team \u2014 nothing to heat.",
                none.reading());
    }

    // ---- xG shot overlay ----

    @Test
    public void shotXgOverlaySizesShotsByXg() {
        StatsBombPitchOverlays.ShotXgOverlay overlay =
                StatsBombPitchOverlays.shotXg(events(), "France");
        assertFalse(overlay.isEmpty());
        assertEquals(5, overlay.shots.size());
        assertEquals(0.55, overlay.totalXg, 0.001);
        StatsBombPitchOverlays.XgShotPoint biggest = null;
        StatsBombPitchOverlays.XgShotPoint smallest = null;
        for (StatsBombPitchOverlays.XgShotPoint shot : overlay.shots) {
            if (biggest == null || shot.xg > biggest.xg) biggest = shot;
            if (smallest == null || shot.xg < smallest.xg) smallest = shot;
        }
        assertEquals("Antoine Griezmann", biggest.player);
        assertTrue(biggest.goal);
        assertTrue(biggest.radiusDp > smallest.radiusDp);
        assertEquals(6.0, biggest.radiusDp, 0.001); // 3 + 9 * 0.25 = 5.25, floored to 6: a goal is never the smallest dot
        assertTrue(overlay.reading().contains("Biggest chance: Antoine Griezmann, 20'"));
        assertTrue(overlay.reading().contains("0.25 xG"));
        assertTrue(overlay.reading().contains("Total 0.55 xG"));
    }

    @Test
    public void shotXgOverlayWithNoShotsSaysSo() {
        StatsBombPitchOverlays.ShotXgOverlay overlay =
                StatsBombPitchOverlays.shotXg(events(), "Croatia");
        assertTrue(overlay.isEmpty());
        assertEquals("No shots to size \u2014 nothing on this map.", overlay.reading());
    }

    @Test
    public void germanReadingsCarryDecimalCommasAndNoEnglish() {
        assertEquals("Paul Pogba \u2192 Antoine Griezmann 2 Mal"
                        + " \u2014 die dickste Linie auf diesem Platz.",
                StatsBombPitchOverlays.passNetwork(events(), "France").reading(true));
        assertEquals("Keine Passverbindung zu zeichnen \u2014 kein Pass wurde"
                        + " von einer Ballannahme gefolgt.",
                StatsBombPitchOverlays.passNetwork(events(), "Croatia").reading(true));
        assertTrue(StatsBombPitchOverlays.pressingHeat(events(), "France")
                .reading(true).contains("mittleren Drittel"));
        assertEquals("Kein Druck f\u00fcr dieses Team aufgezeichnet"
                        + " \u2014 nichts zu erw\u00e4rmen.",
                StatsBombPitchOverlays.pressingHeat(events(), "Croatia").reading(true));
        assertEquals("Gr\u00f6\u00dfte Chance: Antoine Griezmann, 20'"
                        + " \u2014 0,25 xG. Gesamt 0,55 xG.",
                StatsBombPitchOverlays.shotXg(events(), "France").reading(true));
        assertEquals("Keine Sch\u00fcsse zu bemessen \u2014 nichts auf dieser Karte.",
                StatsBombPitchOverlays.shotXg(events(), "Croatia").reading(true));
    }

    @Test
    public void nullInputsStaySafe() {
        assertTrue(StatsBombPitchOverlays.passNetwork(null, "France").isEmpty());
        assertTrue(StatsBombPitchOverlays.pressingHeat(null, "France").isEmpty());
        assertTrue(StatsBombPitchOverlays.shotXg(null, "France").isEmpty());
    }
}
