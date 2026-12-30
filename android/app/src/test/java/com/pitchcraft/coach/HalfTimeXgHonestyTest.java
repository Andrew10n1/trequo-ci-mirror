package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * Half-time unknown-xG honesty, asserted as behaviour (fields, counts,
 * invariants, EN/DE parity) rather than exact wording: absent/invalid
 * provider xG is unknown, never a measured 0.00-0.00 half, a 0.000
 * set-piece rate, or a NaN/Infinity printed as a number.
 */
public class HalfTimeXgHonestyTest {

    private static StatsBombStore.Event event(String type, String team,
                                              int minute, int second, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.period = 1;
        e.minute = minute;
        e.second = second;
        e.xg = xg;
        e.x = 90.0;
        return e;
    }

    /** Pad past the trimmed-sample line so the full half-time read runs. */
    private static List<StatsBombStore.Event> fullHalf(
            StatsBombStore.Event... head) {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (StatsBombStore.Event e : head) events.add(e);
        for (int i = 0; i < 1300; i++) {
            events.add(event("Pass", i % 2 == 0 ? "Home" : "Away",
                    1 + (i % 44), i % 60, null));
        }
        return events;
    }

    private static String joined(List<String> lines) {
        return String.join("\n", lines);
    }

    /** No rendered line may present an unknown as a number. */
    private static void assertNoUnknownAsNumber(String text) {
        for (String forbidden : new String[]{"NaN", "Infinity"}) {
            assertFalse(text, text.contains(forbidden));
        }
    }

    private static void assertParity(List<String> en, List<String> de) {
        assertEquals(en.size(), de.size());
        assertFalse(joined(en).equals(joined(de)));
        for (String line : en) assertFalse(line.trim().isEmpty());
        for (String line : de) assertFalse(line.trim().isEmpty());
    }

    @Test
    public void noProviderXgHalfTimeRefusesZeroAndNaN() {
        StatsBombStore.Event corner = event("Pass", "Home", 10, 0, null);
        corner.passType = "Corner";
        List<StatsBombStore.Event> events = fullHalf(corner,
                event("Shot", "Home", 10, 5, null),
                event("Shot", "Away", 20, 0, null),
                null);
        List<String> en = MatchEngine.halfTimeReport(events, "Home", "Away", false);
        List<String> de = MatchEngine.halfTimeReport(events, "Home", "Away", true);
        assertParity(en, de);
        for (String text : new String[]{joined(en), joined(de)}) {
            assertNoUnknownAsNumber(text);
            // No measured-looking xG total or set-piece rate from unknown xG.
            for (String measured : new String[]{"0.00", "0.000"}) {
                assertFalse(text, text.contains(measured));
            }
        }
        MatchEngine.Report r = MatchEngine.analyse(events, "Home", "Away");
        assertEquals(1, r.homeSetPieces.windowShotsWithoutXg);
        assertEquals(0, r.homeSetPieces.windowShotsWithXg);
        assertTrue(Double.isNaN(r.homeSetPieces.xgPerDelivery()));
        assertNoUnknownAsNumber(joined(r.lines(false)));
        assertNoUnknownAsNumber(joined(r.lines(true)));
    }

    @Test
    public void zeroDeliveriesNeverPrintNaNRate() {
        List<StatsBombStore.Event> events = fullHalf(
                event("Shot", "Home", 10, 0, 0.40),
                event("Shot", "Away", 20, 0, 0.10));
        List<String> en = MatchEngine.halfTimeReport(events, "Home", "Away", false);
        List<String> de = MatchEngine.halfTimeReport(events, "Home", "Away", true);
        assertParity(en, de);
        assertNoUnknownAsNumber(joined(en));
        assertNoUnknownAsNumber(joined(de));
        MatchEngine.Report r = MatchEngine.analyse(events, "Home", "Away");
        assertEquals(0, r.homeSetPieces.deliveries);
        assertTrue(Double.isNaN(r.homeSetPieces.xgPerDelivery()));
        // Refusal text is longer than a bare rate: it names the reason.
        assertTrue(r.homeSetPieces.xgPerDeliveryText(false).length() > 5);
        assertTrue(r.homeSetPieces.xgPerDeliveryText(true).length() > 5);
    }

    @Test
    public void partialXgCoverageIsLabelled() {
        List<StatsBombStore.Event> partial = fullHalf(
                event("Shot", "Home", 10, 0, 0.40),
                event("Shot", "Home", 12, 0, null),
                event("Shot", "Away", 20, 0, null));
        List<StatsBombStore.Event> full = fullHalf(
                event("Shot", "Home", 10, 0, 0.40),
                event("Shot", "Away", 20, 0, 0.10));
        List<String> enPartial =
                MatchEngine.halfTimeReport(partial, "Home", "Away", false);
        List<String> dePartial =
                MatchEngine.halfTimeReport(partial, "Home", "Away", true);
        List<String> enFull =
                MatchEngine.halfTimeReport(full, "Home", "Away", false);
        assertParity(enPartial, dePartial);
        assertNoUnknownAsNumber(joined(enPartial));
        // Coverage caveat makes the partial headline longer than the
        // full-coverage one; totals are not presented as complete.
        assertTrue(enPartial.get(0).length() > enFull.get(0).length());
        assertTrue(dePartial.get(0).length() > enFull.get(0).length());
    }

    @Test
    public void mixedWindowShotsGiveLowerBoundOnly() {
        StatsBombStore.Event corner1 = event("Pass", "Home", 10, 0, null);
        corner1.passType = "Corner";
        StatsBombStore.Event corner2 = event("Pass", "Home", 20, 0, null);
        corner2.passType = "Corner";
        List<StatsBombStore.Event> events = fullHalf(corner1, corner2,
                event("Shot", "Home", 10, 5, 0.40),
                event("Shot", "Home", 20, 5, null),
                event("Shot", "Away", 30, 0, 0.10));
        MatchEngine.Report r = MatchEngine.analyse(events, "Home", "Away");
        assertEquals(1, r.homeSetPieces.windowShotsWithXg);
        assertEquals(1, r.homeSetPieces.windowShotsWithoutXg);
        assertEquals(0.40, r.homeSetPieces.xgFromDeliveries, 1e-9);
        // Exact rate is unknown; the numeric accessor refuses and the
        // rendered text carries more than the bare lower-bound number.
        assertTrue(Double.isNaN(r.homeSetPieces.xgPerDelivery()));
        assertTrue(r.homeSetPieces.xgPerDeliveryText(false).length() > 10);
        assertTrue(r.homeSetPieces.xgPerDeliveryText(true).length() > 10);
        assertNoUnknownAsNumber(joined(r.lines(false)));
    }

    @Test
    public void coachingRefusesOptionsWithoutReadableXg() {
        StatsBombStore.Event corner = event("Pass", "Away", 10, 0, null);
        corner.passType = "Corner";
        List<StatsBombStore.Event> events = fullHalf(corner,
                event("Shot", "Home", 10, 0, null),
                event("Shot", "Away", 10, 5, null));
        MatchEngine.Report fh = MatchEngine.analyse(events, "Home", "Away");
        List<String> en = CoachingEngine.halfTimeAdjustments(fh, false);
        List<String> de = CoachingEngine.halfTimeAdjustments(fh, true);
        assertParity(en, de);
        // Refusal + next step only: no adjustment options are offered
        // on an unknown xG state.
        assertEquals(2, en.size());
        assertNoUnknownAsNumber(joined(en));
        assertNoUnknownAsNumber(joined(de));
    }

    @Test
    public void coachingCorruptReportNeverPrintsNaNOrInfinity() {
        MatchEngine.Report r = new MatchEngine.Report();
        r.valid = true;
        r.homeXg = Double.NaN;
        r.awayXg = Double.POSITIVE_INFINITY;
        r.homeChances.shots = 2;
        r.homeChances.shotsWithXg = 2;
        r.awaySetPieces.deliveries = 3;
        r.awaySetPieces.xgFromDeliveries = Double.NaN;
        List<String> en = CoachingEngine.halfTimeAdjustments(r, false);
        List<String> de = CoachingEngine.halfTimeAdjustments(r, true);
        assertParity(en, de);
        assertEquals(2, en.size());
        assertNoUnknownAsNumber(joined(en));
        assertNoUnknownAsNumber(joined(de));
    }

    @Test
    public void coachingPartialCoverageAddsProvisionalLine() {
        List<StatsBombStore.Event> partial = fullHalf(
                event("Shot", "Home", 10, 0, 0.40),
                event("Shot", "Away", 20, 0, null));
        List<StatsBombStore.Event> full = fullHalf(
                event("Shot", "Home", 10, 0, 0.40),
                event("Shot", "Away", 20, 0, 0.40));
        List<String> enPartial = CoachingEngine.halfTimeAdjustments(
                MatchEngine.analyse(partial, "Home", "Away"), false);
        List<String> dePartial = CoachingEngine.halfTimeAdjustments(
                MatchEngine.analyse(partial, "Home", "Away"), true);
        List<String> enFull = CoachingEngine.halfTimeAdjustments(
                MatchEngine.analyse(full, "Home", "Away"), false);
        assertParity(enPartial, dePartial);
        assertEquals(enFull.size() + 1, enPartial.size());
        assertNoUnknownAsNumber(joined(enPartial));
        assertNoUnknownAsNumber(joined(dePartial));
    }

    @Test
    public void fullCoverageHalfTimeUnchanged() {
        StatsBombStore.Event corner = event("Pass", "Home", 10, 0, null);
        corner.passType = "Corner";
        List<StatsBombStore.Event> events = fullHalf(corner,
                event("Shot", "Home", 10, 5, 0.40),
                event("Shot", "Away", 20, 0, 0.10));
        List<String> en = MatchEngine.halfTimeReport(events, "Home", "Away", false);
        List<String> de = MatchEngine.halfTimeReport(events, "Home", "Away", true);
        assertParity(en, de);
        assertNoUnknownAsNumber(joined(en));
        MatchEngine.Report r = MatchEngine.analyse(events, "Home", "Away");
        assertEquals(0.40, r.homeXg, 1e-9);
        assertEquals(0.10, r.awayXg, 1e-9);
        assertEquals(0.40, r.homeSetPieces.xgPerDelivery(), 1e-9);
        assertEquals(1, r.homeSetPieces.windowShotsWithXg);
        assertEquals(0, r.homeSetPieces.windowShotsWithoutXg);
    }
}
