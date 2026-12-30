package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Lane C3 (12 Dec 2026): FrameBudget pure logic — ring buffer, percentiles,
 * jank/severe definitions, budget checks, trace parsing. Plain JUnit: the
 * Android samplers are not called here. All frame times are injected; no
 * wall-clock timing is asserted.
 */
public class FrameBudgetTest {

    private static FrameBudget frames(double... values) {
        FrameBudget budget = new FrameBudget();
        for (double v : values) budget.recordFrameMs(v);
        return budget;
    }

    @Test
    public void percentilesAreNearestRank() {
        double[] sorted = new double[100];
        for (int i = 0; i < 100; i++) sorted[i] = i + 1; // 1..100
        assertEquals(50, FrameBudget.percentile(sorted, 50), 0.001);
        assertEquals(90, FrameBudget.percentile(sorted, 90), 0.001);
        assertEquals(95, FrameBudget.percentile(sorted, 95), 0.001);
        assertEquals(99, FrameBudget.percentile(sorted, 99), 0.001);
        assertEquals(0, FrameBudget.percentile(new double[0], 95), 0.001);
    }

    @Test
    public void jankAndSevereUseSpecifiedThresholds() {
        // 16.7 exactly is not jank (over 16.7 is); 32 exactly is jank, not severe.
        FrameBudget.Stats s = frames(8, 16.7, 16.8, 32, 32.1, 100).snapshot();
        assertEquals(6, s.frames);
        assertEquals(4, s.jankFrames);
        assertEquals(2, s.severeFrames);
        assertEquals(100, s.maxMs, 0.001);
    }

    @Test
    public void ringBufferKeepsOnlyTheLatestCapacity() {
        FrameBudget budget = new FrameBudget();
        for (int i = 0; i < FrameBudget.CAPACITY + 100; i++) budget.recordFrameMs(10);
        budget.recordFrameMs(40);
        FrameBudget.Stats s = budget.snapshot();
        assertEquals(FrameBudget.CAPACITY, s.frames);
        assertEquals(FrameBudget.CAPACITY + 101, s.totalRecorded);
        assertEquals(40, s.maxMs, 0.001);
        assertEquals(1, s.severeFrames);
    }

    @Test
    public void intervalsOverGapArePausesNotFrames() {
        FrameBudget budget = new FrameBudget();
        budget.recordIntervalNs(16_000_000);   // 16 ms frame
        budget.recordIntervalNs(900_000_000);  // backgrounded: gap
        budget.recordIntervalNs(33_000_000);   // severe frame
        FrameBudget.Stats s = budget.snapshot();
        assertEquals(2, s.frames);
        assertEquals(1, s.gaps);
        assertEquals(1, s.severeFrames);
    }

    @Test
    public void badFrameValuesAreIgnored() {
        FrameBudget budget = frames(0, -3, Double.NaN, 12);
        assertEquals(1, budget.snapshot().frames);
    }

    @Test
    public void smoothTracePassesBudget() {
        FrameBudget budget = new FrameBudget();
        for (int i = 0; i < 600; i++) budget.recordFrameMs(i % 50 == 0 ? 18 : 11);
        assertTrue(FrameBudget.budgetViolations(budget.snapshot()).isEmpty());
    }

    @Test
    public void jankyTraceFailsBudgetWithNamedViolations() {
        FrameBudget budget = new FrameBudget();
        for (int i = 0; i < 200; i++) budget.recordFrameMs(i % 4 == 0 ? 45 : 12);
        String violations = FrameBudget.budgetViolations(budget.snapshot()).toString();
        assertTrue(violations, violations.contains("jank_pct=25.00>5.00"));
        assertTrue(violations, violations.contains("severe_pct=25.00>1.00"));
        assertTrue(violations, violations.contains("p95_ms=45.00>20.00"));
    }

    @Test
    public void undersizedSampleCannotPass() {
        FrameBudget.Stats s = frames(8, 8, 8).snapshot();
        assertEquals("[frames=3<120]", FrameBudget.budgetViolations(s).toString());
    }

    @Test
    public void summaryLineShapeIsStable() {
        FrameBudget budget = new FrameBudget();
        for (int i = 0; i < 120; i++) budget.recordFrameMs(10);
        assertEquals("event=frames frames=120 gaps=0 mean_ms=10.00 p50_ms=10.00"
                        + " p90_ms=10.00 p95_ms=10.00 p99_ms=10.00 max_ms=10.00"
                        + " jank_pct=0.00 severe_pct=0.00",
                budget.summaryLine());
    }

    @Test
    public void traceParsingAcceptsRecordedShapesAndSkipsForeignLines() {
        String trace = "# S23 session scroll, 12 Dec 2026\n"
                + "event=startup process_to_interactive_ms=1447\n"
                + "12.5\n"
                + "frame_ms=20.0\n"
                + "33.3,scroll\n"
                + "\n"
                + "not a frame\n";
        FrameBudget.Stats s = FrameBudget.fromTrace(trace).snapshot();
        assertEquals(3, s.frames);
        assertEquals(2, s.jankFrames);   // 20.0 and 33.3; long frames kept raw
        assertEquals(1, s.severeFrames);
        assertEquals(0, FrameBudget.fromTrace(null).snapshot().frames);
    }

    @Test
    public void readoutNamesJankAndSevere() {
        String readout = frames(10, 20, 40).diagnosticsReadout();
        assertTrue(readout.contains("Jank (>16.7 ms): 2"));
        assertTrue(readout.contains("Severe (>32 ms): 1"));
        assertEquals("Frames: none sampled yet.", new FrameBudget().diagnosticsReadout());
    }
}
