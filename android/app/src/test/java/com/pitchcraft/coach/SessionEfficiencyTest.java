package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lane C2 pure-logic tests. No Robolectric runner on purpose:
 * SessionEfficiency touches no Android class and no org.json, so plain
 * JUnit is correct here (the android.jar stub trap does not apply).
 */
public class SessionEfficiencyTest {

    private static final long MIN = 60_000L;

    private static SessionEfficiency.Record record(SessionEfficiency.Type type,
            long startedAt, double activeMin, int firstCorrect) {
        return new SessionEfficiency.Record(type, startedAt,
                (long) (activeMin * MIN), 0L, 10, firstCorrect, 10,
                null, null, true, null);
    }

    @Test
    public void idleGapBeyondThresholdIsExcludedAndReported() {
        SessionEfficiency.Tracker t =
                new SessionEfficiency.Tracker(SessionEfficiency.Type.DAILY_SESSION, 0L);
        t.event(60_000L);                    // 1 min active
        t.event(60_000L + 10 * MIN);         // 10 min gap: 2 counted, 8 excluded
        SessionEfficiency.Record r = t.finish(true, 60_000L + 10 * MIN + 60_000L);
        assertEquals(4 * MIN, r.activeMs);
        assertEquals(8 * MIN, r.idleExcludedMs);
    }

    @Test
    public void pauseExcludesWholeBackgroundSpan() {
        SessionEfficiency.Tracker t =
                new SessionEfficiency.Tracker(SessionEfficiency.Type.DAILY_SESSION, 0L);
        t.event(MIN);
        t.pause(MIN);
        t.resume(MIN + 30 * MIN);            // backgrounded half an hour
        SessionEfficiency.Record r = t.finish(true, MIN + 30 * MIN + MIN);
        assertEquals(2 * MIN, r.activeMs);
        assertEquals(30 * MIN, r.idleExcludedMs);
    }

    @Test
    public void gainPerMinuteIsFirstAttemptCorrectPerActiveMinute() {
        SessionEfficiency.Tracker t =
                new SessionEfficiency.Tracker(SessionEfficiency.Type.DECIDE, 0L);
        for (int i = 0; i < 10; i++) {
            t.itemAttempt("item-" + i, true, i < 6, (i + 1) * 30_000L);
        }
        SessionEfficiency.Record r = t.finish(true, 10 * MIN);
        // 10 items over 5 min of events + capped final gap (5 min -> 2 min)
        assertEquals(7 * MIN, r.activeMs);
        assertEquals(6.0 / 7.0, r.gainPerMinute(), 1e-9);
    }

    @Test
    public void duplicateItemAndRetryDoNotInflateNumerator() {
        SessionEfficiency.Tracker t =
                new SessionEfficiency.Tracker(SessionEfficiency.Type.DECIDE, 0L);
        t.itemAttempt("a", true, false, MIN);
        t.itemAttempt("a", true, true, 2 * MIN);   // same item again: ignored
        t.itemAttempt("b", false, true, 3 * MIN);  // not first attempt
        SessionEfficiency.Record r = t.finish(true, 4 * MIN);
        assertEquals(2, r.itemsAttempted);
        assertEquals(1, r.firstAttemptTotal);
        assertEquals(0, r.firstAttemptCorrect);
    }

    @Test
    public void shortOrItemlessSessionHasNoMetric() {
        SessionEfficiency.Record shortOne = record(
                SessionEfficiency.Type.STUDY, 0L, 0.4, 5);
        assertTrue(Double.isNaN(shortOne.gainPerMinute()));
        SessionEfficiency.Record abandoned = new SessionEfficiency.Record(
                SessionEfficiency.Type.STUDY, 0L, 10 * MIN, 0L, 10, 5, 10,
                null, null, false, null);
        assertTrue(Double.isNaN(abandoned.gainPerMinute()));
    }

    @Test
    public void deltasAreSeparateAndAbsentWhenNotSupplied() {
        SessionEfficiency.Record noDeltas = record(
                SessionEfficiency.Type.DAILY_SESSION, 0L, 10.0, 5);
        assertTrue(Double.isNaN(noDeltas.retrievalDeltaPerMinute()));
        assertTrue(Double.isNaN(noDeltas.evidenceDeltaPerMinute()));
        SessionEfficiency.Record withDeltas = new SessionEfficiency.Record(
                SessionEfficiency.Type.DAILY_SESSION, 0L, 10 * MIN, 0L, 10, 5, 10,
                2.0, -1.0, true, null);
        assertEquals(0.2, withDeltas.retrievalDeltaPerMinute(), 1e-9);
        assertEquals(-0.1, withDeltas.evidenceDeltaPerMinute(), 1e-9);
        // Headline proxy is unchanged by deltas: no invented blending.
        assertEquals(noDeltas.gainPerMinute(), withDeltas.gainPerMinute(), 1e-9);
    }

    @Test
    public void trendHiddenBelowMinimumN() {
        List<SessionEfficiency.Record> history = new ArrayList<>();
        for (int i = 0; i < SessionEfficiency.MIN_TREND_SESSIONS - 1; i++) {
            history.add(record(SessionEfficiency.Type.DAILY_SESSION, i * MIN, 10.0, 5));
        }
        SessionEfficiency.Trend trend =
                SessionEfficiency.trend(history, SessionEfficiency.Type.DAILY_SESSION);
        assertFalse(trend.shown);
        assertEquals(SessionEfficiency.MIN_TREND_SESSIONS - 1, trend.n);
        assertTrue(trend.label().contains("n=" + trend.n));
    }

    @Test
    public void trendUsesSameTypeOnlyAndLabelsIt() {
        List<SessionEfficiency.Record> history = new ArrayList<>();
        // 3 earlier daily sessions at 0.5/min, 3 recent at 1.0/min.
        for (int i = 0; i < 3; i++) {
            history.add(record(SessionEfficiency.Type.DAILY_SESSION, i * 100 * MIN, 10.0, 5));
        }
        for (int i = 3; i < 6; i++) {
            history.add(record(SessionEfficiency.Type.DAILY_SESSION, i * 100 * MIN, 10.0, 10));
        }
        // Unlike types with extreme values must not move the daily trend.
        for (int i = 0; i < 6; i++) {
            history.add(record(SessionEfficiency.Type.SIMULATOR, i * 100 * MIN, 1.0, 10));
        }
        SessionEfficiency.Trend trend =
                SessionEfficiency.trend(history, SessionEfficiency.Type.DAILY_SESSION);
        assertTrue(trend.shown);
        assertEquals(6, trend.n);
        assertEquals(100.0, trend.percentChange, 1e-9);
        assertTrue(trend.label().contains("Daily session"));
        assertTrue(SessionEfficiency.comparisonLabel(
                SessionEfficiency.Type.DAILY_SESSION, SessionEfficiency.Type.SIMULATOR)
                .contains("not directly comparable"));
        assertEquals("Decide only", SessionEfficiency.comparisonLabel(
                SessionEfficiency.Type.DECIDE, SessionEfficiency.Type.DECIDE));
    }

    @Test
    public void phaseTimeIsCreditedToPhaseLeft() {
        SessionEfficiency.Tracker t =
                new SessionEfficiency.Tracker(SessionEfficiency.Type.DAILY_SESSION, 0L);
        t.phase("ENTER", 0L);
        t.phase("DECIDE", MIN);
        t.phase("RETAIN", 3 * MIN);
        SessionEfficiency.Record r = t.finish(true, 4 * MIN);
        assertEquals(Long.valueOf(MIN), r.phaseActiveMs.get("ENTER"));
        assertEquals(Long.valueOf(2 * MIN), r.phaseActiveMs.get("DECIDE"));
        assertEquals(Long.valueOf(MIN), r.phaseActiveMs.get("RETAIN"));
    }

    @Test
    public void codecRoundTripsAndSkipsMalformed() {
        Map<String, Long> phases = new HashMap<>();
        phases.put("DECIDE", 90_000L);
        SessionEfficiency.Record original = new SessionEfficiency.Record(
                SessionEfficiency.Type.DECIDE, 123L, 600_000L, 60_000L, 8, 5, 8,
                1.5, null, true, phases);
        SessionEfficiency.Record decoded =
                SessionEfficiency.decode(SessionEfficiency.encode(original));
        assertEquals(original.type, decoded.type);
        assertEquals(original.activeMs, decoded.activeMs);
        assertEquals(original.firstAttemptCorrect, decoded.firstAttemptCorrect);
        assertEquals(original.retrievalGradeDelta, decoded.retrievalGradeDelta);
        assertNull(decoded.competencyEvidenceDelta);
        assertEquals(phases, decoded.phaseActiveMs);
        assertNull(SessionEfficiency.decode("garbage"));
        assertNull(SessionEfficiency.decode("v99|DECIDE|0|0|0|0|0|0|||1|"));
        assertNull(SessionEfficiency.decode(null));
    }

    // Note: load/append against KeyValueStore are exercised in the lane's
    // local harness with a stub interface (get/put only, as observed in
    // staged call sites). They are not re-tested here because the full
    // KeyValueStore interface is not in the staged trees and an anonymous
    // implementation could fail to compile on main if it has more
    // abstract methods. Verify at merge; then this can move in-tree.
    @Test
    public void historyLinesDecodeIndependently() {
        String joined = SessionEfficiency.encode(
                record(SessionEfficiency.Type.STUDY, 0L, 10.0, 5))
                + "\nnot-a-record\n"
                + SessionEfficiency.encode(
                        record(SessionEfficiency.Type.STUDY, MIN, 10.0, 6));
        int decoded = 0;
        for (String line : joined.split("\n")) {
            if (SessionEfficiency.decode(line) != null) decoded++;
        }
        assertEquals(2, decoded);
    }
}
