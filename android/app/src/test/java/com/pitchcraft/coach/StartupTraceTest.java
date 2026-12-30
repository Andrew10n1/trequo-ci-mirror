package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

/**
 * Lane C3 (12 Dec 2026): StartupTrace pure logic. Plain JUnit on purpose —
 * record/summary/readout/violations touch no Android class and no org.json,
 * so no Robolectric runner is needed (and adding one would hide that).
 * mark()/logOnce() reach Android and are exercised on device, not here.
 * No timing is asserted; all timestamps are injected.
 */
public class StartupTraceTest {

    @Before
    public void reset() {
        StartupTrace.resetForTest();
    }

    private static void recordFullColdStart() {
        StartupTrace.record(StartupTrace.PROCESS_START, 10_000);
        StartupTrace.record(StartupTrace.ONCREATE_START, 10_180);
        StartupTrace.record(StartupTrace.SHELL_DRAWN, 10_420);
        StartupTrace.record(StartupTrace.CURRICULUM_PARSED, 11_300);
        StartupTrace.record(StartupTrace.FIRST_PAGE_SHOWN, 11_430);
        StartupTrace.record(StartupTrace.FIRST_INTERACTIVE, 11_447);
        StartupTrace.setCurriculumLoadMs(860);
    }

    @Test
    public void deltasAndSummaryLineAreExact() {
        recordFullColdStart();
        assertEquals(180, StartupTrace.deltaMs(
                StartupTrace.PROCESS_START, StartupTrace.ONCREATE_START));
        assertEquals(240, StartupTrace.deltaMs(
                StartupTrace.ONCREATE_START, StartupTrace.SHELL_DRAWN));
        assertEquals(880, StartupTrace.deltaMs(
                StartupTrace.SHELL_DRAWN, StartupTrace.CURRICULUM_PARSED));
        assertEquals(1447, StartupTrace.deltaMs(
                StartupTrace.PROCESS_START, StartupTrace.FIRST_INTERACTIVE));
        assertEquals("event=startup process_to_oncreate_ms=180 oncreate_to_shell_ms=240"
                        + " shell_to_parsed_ms=880 parsed_to_first_page_ms=130"
                        + " first_page_to_interactive_ms=17 process_to_interactive_ms=1447"
                        + " curriculum_load_ms=860",
                StartupTrace.summaryLine());
    }

    @Test
    public void firstMarkWinsSoRetriesCannotRewriteColdStart() {
        StartupTrace.record(StartupTrace.CURRICULUM_PARSED, 5_000);
        StartupTrace.record(StartupTrace.CURRICULUM_PARSED, 9_000);
        assertEquals(5_000, StartupTrace.markMs(StartupTrace.CURRICULUM_PARSED));
    }

    @Test
    public void missingAndOutOfOrderPointsReadAsMinusOne() {
        StartupTrace.record(StartupTrace.ONCREATE_START, 2_000);
        StartupTrace.record(StartupTrace.SHELL_DRAWN, 1_500); // out of order
        assertEquals(-1, StartupTrace.deltaMs(
                StartupTrace.ONCREATE_START, StartupTrace.SHELL_DRAWN));
        assertEquals(-1, StartupTrace.deltaMs(
                StartupTrace.SHELL_DRAWN, StartupTrace.CURRICULUM_PARSED));
        assertTrue(StartupTrace.summaryLine().contains("shell_to_parsed_ms=-1"));
        assertTrue(StartupTrace.diagnosticsReadout().contains("not reached"));
    }

    @Test
    public void badInputIsIgnored() {
        StartupTrace.record(-1, 1_000);
        StartupTrace.record(99, 1_000);
        StartupTrace.record(StartupTrace.SHELL_DRAWN, 0);
        StartupTrace.record(StartupTrace.SHELL_DRAWN, -5);
        assertEquals(0, StartupTrace.markMs(StartupTrace.SHELL_DRAWN));
        assertEquals(0, StartupTrace.markMs(99));
    }

    @Test
    public void withinBudgetHasNoViolations() {
        recordFullColdStart();
        assertTrue(StartupTrace.budgetViolations().isEmpty());
    }

    @Test
    public void overBudgetSegmentsAreNamedWithValues() {
        StartupTrace.record(StartupTrace.PROCESS_START, 10_000);
        StartupTrace.record(StartupTrace.SHELL_DRAWN, 11_000);       // 1000 > 700
        StartupTrace.record(StartupTrace.CURRICULUM_PARSED, 13_000); // 2000 > 1200
        StartupTrace.record(StartupTrace.FIRST_PAGE_SHOWN, 13_100);
        StartupTrace.record(StartupTrace.FIRST_INTERACTIVE, 13_120); // total 3120 > 2500
        assertEquals("[process_to_shell_ms=1000>700, shell_to_parsed_ms=2000>1200,"
                        + " process_to_interactive_ms=3120>2500]",
                StartupTrace.budgetViolations().toString());
        assertTrue(StartupTrace.diagnosticsReadout().contains("Over budget target"));
    }

    @Test
    public void readoutShowsEverySegment() {
        recordFullColdStart();
        String readout = StartupTrace.diagnosticsReadout();
        assertTrue(readout.contains("Process → interactive (total): 1447 ms"));
        assertTrue(readout.contains("Curriculum load (worker): 860 ms"));
    }
}
