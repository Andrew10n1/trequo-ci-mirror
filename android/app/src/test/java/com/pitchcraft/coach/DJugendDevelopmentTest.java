package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendDevelopmentTest {

    private static final String TODAY = "2026-12-16";

    private static JSONObject withObs(JSONObject p, JSONObject... obs) throws Exception {
        JSONArray arr = new JSONArray();
        for (JSONObject o : obs) arr.put(o);
        p.put(DJugendDevelopment.KEY_OBSERVATIONS, arr);
        return p;
    }

    @Test
    public void noObservationsIsAssumedAndNeverAFocus() throws Exception {
        DJugendDevelopment.Development dev = DJugendDevelopment.forPlayer(DJugendTestData.player("Mia"), TODAY);
        for (DJugendDevelopment.AreaSummary s : dev.areas) {
            assertEquals(DJugendDevelopment.EVIDENCE_ASSUMED, s.evidence);
            assertTrue(s.line.contains("kein Urteil") || s.line.contains("nichts über das Kind"));
        }
        assertEquals("", dev.focusArea);
    }

    @Test
    public void singleObservationIsThinNotMeasured() throws Exception {
        JSONObject p = withObs(DJugendTestData.player("Ben"),
                DJugendTestData.obs("2026-12-10", "kognitiv", DJugendDevelopment.STATE_NOT_YET));
        DJugendDevelopment.Development dev = DJugendDevelopment.forPlayer(p, TODAY);
        assertEquals(DJugendDevelopment.EVIDENCE_THIN, dev.summary("kognitiv").evidence);
        assertEquals("", dev.focusArea);
    }

    @Test
    public void threeObservationsOnOneDayStayThin() throws Exception {
        JSONObject p = withObs(DJugendTestData.player("Ben"),
                DJugendTestData.obs("2026-12-10", "kognitiv", DJugendDevelopment.STATE_NOT_YET),
                DJugendTestData.obs("2026-12-10", "kognitiv", DJugendDevelopment.STATE_NOT_YET),
                DJugendTestData.obs("2026-12-10", "kognitiv", DJugendDevelopment.STATE_NOT_YET));
        DJugendDevelopment.Development dev = DJugendDevelopment.forPlayer(p, TODAY);
        assertEquals(DJugendDevelopment.EVIDENCE_THIN, dev.summary("kognitiv").evidence);
        assertEquals("", dev.focusArea);
    }

    @Test
    public void threeObservationsOnThreeDaysAreMeasuredAndGiveFocus() throws Exception {
        JSONObject p = withObs(DJugendTestData.player("Lena"),
                DJugendTestData.obs("2026-12-02", "kognitiv", DJugendDevelopment.STATE_NOT_YET),
                DJugendTestData.obs("2026-12-09", "kognitiv", DJugendDevelopment.STATE_PARTIAL),
                DJugendTestData.obs("2026-12-12", "kognitiv", DJugendDevelopment.STATE_OBSERVED),
                DJugendTestData.obs("2026-12-12", "sozial", DJugendDevelopment.STATE_OBSERVED));
        DJugendDevelopment.Development dev = DJugendDevelopment.forPlayer(p, TODAY);
        assertEquals(DJugendDevelopment.EVIDENCE_MEASURED, dev.summary("kognitiv").evidence);
        assertEquals("kognitiv", dev.focusArea);
        assertTrue(dev.lines.contains("Entwicklungsschwerpunkt zum Üben: kognitiv (gemessen)."));
    }

    @Test
    public void observationsOlderThanWindowAreIgnored() throws Exception {
        JSONObject p = withObs(DJugendTestData.player("Old"),
                DJugendTestData.obs("2026-01-01", "mental", DJugendDevelopment.STATE_NOT_YET),
                DJugendTestData.obs("2026-01-02", "mental", DJugendDevelopment.STATE_NOT_YET),
                DJugendTestData.obs("2026-01-03", "mental", DJugendDevelopment.STATE_NOT_YET));
        DJugendDevelopment.Development dev = DJugendDevelopment.forPlayer(p, TODAY);
        assertEquals(DJugendDevelopment.EVIDENCE_ASSUMED, dev.summary("mental").evidence);
    }

    @Test
    public void invalidEntriesAreDropped() throws Exception {
        JSONObject p = withObs(DJugendTestData.player("X"),
                DJugendTestData.obs("2026-12-10", "unbekannt", DJugendDevelopment.STATE_OBSERVED),
                DJugendTestData.obs("2026-12-10", "mental", "super"),
                DJugendTestData.obs("not-a-date", "mental", DJugendDevelopment.STATE_OBSERVED),
                DJugendTestData.obs("2026-12-10", "mental", DJugendDevelopment.STATE_OBSERVED));
        assertEquals(1, DJugendDevelopment.observations(p).size());
    }

    @Test
    public void withObservationsAppendsWithoutChangingTheOriginal() throws Exception {
        JSONObject p = DJugendTestData.player("Kim");
        List<DJugendDevelopment.Observation> added = java.util.Arrays.asList(
                new DJugendDevelopment.Observation("2026-12-16", "sozial",
                        "Hilft Mitspielern", DJugendDevelopment.STATE_OBSERVED, "s1"));
        JSONObject updated = DJugendDevelopment.withObservations(p, added);
        assertEquals(0, DJugendDevelopment.observations(p).size());
        assertEquals(1, DJugendDevelopment.observations(updated).size());
        assertFalse(p.has(DJugendDevelopment.KEY_OBSERVATIONS));
    }
}
