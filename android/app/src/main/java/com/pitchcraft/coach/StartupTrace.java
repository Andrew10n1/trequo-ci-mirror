package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLongArray;

/**
 * Cold-start timestamps, diagnostics only (lane C3, 12 Dec 2026).
 *
 * <p>Why: the only startup number the app had was one log line in
 * {@code MainActivity.onCurriculumLoaded} ("first page shown N ms after
 * onCreate; curriculum load took M ms"). That cannot separate process start,
 * shell draw, the 13,042,080-byte curriculum parse (577 lessons), first page
 * and first interactive frame, so a regression in any one of them is
 * invisible. This class records one monotonic timestamp per point and emits
 * one structured line; the measurement protocol and the budget targets (they
 * are targets, not measurements) live in docs/perf-budget-2026-12-12.md.
 *
 * <p>Zero behaviour change: nothing reads these values to decide anything.
 * The existing {@code TrequoStartup} line stays; this adds a second line and
 * a readout string for a diagnostics surface. Marks are first-wins, so a
 * retry or a second activity in the same process cannot rewrite the cold
 * start that already happened.
 *
 * <p>Overhead argument: per point, one {@code SystemClock.elapsedRealtime()}
 * call (a vDSO clock read, tens of nanoseconds) plus one CAS on a preallocated
 * {@link AtomicLongArray}. No allocation, no IO, no synchronisation on the
 * mark path. String formatting happens once, when the summary is logged or
 * the readout is opened. Six points per cold start is unmeasurable next to
 * the parse it brackets; if that ever stops being true the marks can be
 * deleted without touching any behaviour, because nothing depends on them.
 *
 * <p>Clock: {@code elapsedRealtime} everywhere (monotonic, includes deep
 * sleep), and {@code Process.getStartElapsedRealtime()} (API 24+, minSdk is
 * 26) for the process point, so every delta is on one clock. Wall-clock time
 * is never used: it can jump.
 *
 * <p>Pure-logic split: {@link #record(int, long)}, {@link #summaryLine()},
 * {@link #diagnosticsReadout()} and {@link #budgetViolations()} touch no
 * Android class, so their tests are plain JUnit (no Robolectric runner
 * needed; they touch neither Android nor org.json). Only {@link #mark(int)}
 * and {@link #logOnce()} reach Android, and no test calls them.
 */
final class StartupTrace {
    /** Process fork/start, from Process.getStartElapsedRealtime(). */
    static final int PROCESS_START = 0;
    /** First line of MainActivity.onCreate. */
    static final int ONCREATE_START = 1;
    /** First frame drawn with the shell + loading state up. */
    static final int SHELL_DRAWN = 2;
    /** CurriculumRepository constructor returned on the worker thread. */
    static final int CURRICULUM_PARSED = 3;
    /** onCurriculumLoaded finished showing the first page (not yet drawn). */
    static final int FIRST_PAGE_SHOWN = 4;
    /** First frame drawn after the first page was shown: interactive. */
    static final int FIRST_INTERACTIVE = 5;

    private static final int POINT_COUNT = 6;
    private static final String[] POINT_NAMES = {
            "process_start", "oncreate_start", "shell_drawn",
            "curriculum_parsed", "first_page_shown", "first_interactive"};

    /* Budget TARGETS in ms (12 Dec 2026, cold start on Andrew's S23; rationale
       in docs/perf-budget-2026-12-12.md). Targets, not measurements: no device
       number exists yet. A breach is a prompt to investigate, not proof of a
       bug, and the targets get re-set from the first recorded device medians. */
    static final long BUDGET_PROCESS_TO_SHELL_MS = 700;
    static final long BUDGET_SHELL_TO_PARSED_MS = 1200;
    static final long BUDGET_PARSED_TO_FIRST_PAGE_MS = 300;
    static final long BUDGET_PROCESS_TO_INTERACTIVE_MS = 2500;

    /** 0 = unset. elapsedRealtime is ms since boot, so a real mark is never 0. */
    private static final AtomicLongArray MARKS = new AtomicLongArray(POINT_COUNT);
    private static final AtomicBoolean LOGGED = new AtomicBoolean(false);
    /** CurriculumRepository.loadMs() for the cold load, or -1 when unknown. */
    private static volatile long curriculumLoadMs = -1;

    private StartupTrace() {
    }

    /**
     * Records a point at the current monotonic time. First call wins; later
     * calls for the same point are no-ops. Safe from any thread (the parse
     * point is marked on the worker thread, the rest on the main thread).
     */
    static void mark(int point) {
        if (point == ONCREATE_START) {
            record(PROCESS_START, android.os.Process.getStartElapsedRealtime());
        }
        record(point, android.os.SystemClock.elapsedRealtime());
    }

    /** Pure core of {@link #mark(int)}: first-wins, ignores bad input. */
    static void record(int point, long elapsedMs) {
        if (point < 0 || point >= POINT_COUNT || elapsedMs <= 0) return;
        MARKS.compareAndSet(point, 0, elapsedMs);
    }

    /** The cold load's own duration (read + hash + parse), for the summary. */
    static void setCurriculumLoadMs(long loadMs) {
        if (loadMs >= 0) curriculumLoadMs = loadMs;
    }

    /** Raw mark, or 0 when the point was never reached. */
    static long markMs(int point) {
        return point < 0 || point >= POINT_COUNT ? 0 : MARKS.get(point);
    }

    /** Milliseconds between two points, or -1 when either is missing/out of order. */
    static long deltaMs(int from, int to) {
        long a = markMs(from);
        long b = markMs(to);
        return a == 0 || b == 0 || b < a ? -1 : b - a;
    }

    /**
     * One structured line for logcat and for recorded traces:
     * {@code event=startup process_to_oncreate_ms=.. oncreate_to_shell_ms=..
     * shell_to_parsed_ms=.. parsed_to_first_page_ms=..
     * first_page_to_interactive_ms=.. process_to_interactive_ms=..
     * curriculum_load_ms=..} with -1 for any segment not reached (e.g. the
     * parse failed and the retry screen is up). scripts/perf_budget_check.py
     * parses exactly this shape; keep the keys stable.
     */
    static String summaryLine() {
        return "event=startup"
                + " process_to_oncreate_ms=" + deltaMs(PROCESS_START, ONCREATE_START)
                + " oncreate_to_shell_ms=" + deltaMs(ONCREATE_START, SHELL_DRAWN)
                + " shell_to_parsed_ms=" + deltaMs(SHELL_DRAWN, CURRICULUM_PARSED)
                + " parsed_to_first_page_ms=" + deltaMs(CURRICULUM_PARSED, FIRST_PAGE_SHOWN)
                + " first_page_to_interactive_ms=" + deltaMs(FIRST_PAGE_SHOWN, FIRST_INTERACTIVE)
                + " process_to_interactive_ms=" + deltaMs(PROCESS_START, FIRST_INTERACTIVE)
                + " curriculum_load_ms=" + curriculumLoadMs;
    }

    /** Logs {@link #summaryLine()} once per process, under the existing tag. */
    static void logOnce() {
        if (LOGGED.compareAndSet(false, true)) {
            android.util.Log.i("TrequoStartup", summaryLine());
        }
    }

    /**
     * Human readout for a diagnostics surface (Settings/Profile). Returns a
     * string only: where it is shown is the integrator's choice, and it must
     * stay behind the existing opt-in diagnostics surface, never on a learner
     * screen. Segments not reached read "not reached", not a fake number.
     */
    static String diagnosticsReadout() {
        StringBuilder out = new StringBuilder("Startup (this process, cold start)\n");
        appendSegment(out, "Process start → onCreate", PROCESS_START, ONCREATE_START);
        appendSegment(out, "onCreate → shell drawn", ONCREATE_START, SHELL_DRAWN);
        appendSegment(out, "Shell → curriculum parsed", SHELL_DRAWN, CURRICULUM_PARSED);
        appendSegment(out, "Parsed → first page", CURRICULUM_PARSED, FIRST_PAGE_SHOWN);
        appendSegment(out, "First page → interactive", FIRST_PAGE_SHOWN, FIRST_INTERACTIVE);
        appendSegment(out, "Process → interactive (total)", PROCESS_START, FIRST_INTERACTIVE);
        out.append("Curriculum load (worker): ")
                .append(curriculumLoadMs < 0 ? "not reached" : curriculumLoadMs + " ms");
        List<String> violations = budgetViolations();
        if (!violations.isEmpty()) {
            out.append("\nOver budget target:");
            for (String v : violations) out.append("\n• ").append(v);
        }
        return out.toString();
    }

    private static void appendSegment(StringBuilder out, String label, int from, int to) {
        long delta = deltaMs(from, to);
        out.append(label).append(": ")
                .append(delta < 0 ? "not reached" : delta + " ms").append('\n');
    }

    /**
     * Segments over their budget target, as {@code name=value>budget} strings.
     * Missing segments are not violations (a failed parse is a correctness
     * event, already logged, not a budget event).
     */
    static List<String> budgetViolations() {
        List<String> out = new ArrayList<>();
        check(out, "process_to_shell_ms", deltaMs(PROCESS_START, SHELL_DRAWN),
                BUDGET_PROCESS_TO_SHELL_MS);
        check(out, "shell_to_parsed_ms", deltaMs(SHELL_DRAWN, CURRICULUM_PARSED),
                BUDGET_SHELL_TO_PARSED_MS);
        check(out, "parsed_to_first_page_ms", deltaMs(CURRICULUM_PARSED, FIRST_PAGE_SHOWN),
                BUDGET_PARSED_TO_FIRST_PAGE_MS);
        check(out, "process_to_interactive_ms", deltaMs(PROCESS_START, FIRST_INTERACTIVE),
                BUDGET_PROCESS_TO_INTERACTIVE_MS);
        return out;
    }

    private static void check(List<String> out, String name, long value, long budget) {
        if (value > budget) out.add(name + "=" + value + ">" + budget);
    }

    static String pointName(int point) {
        return point < 0 || point >= POINT_COUNT ? "unknown" : POINT_NAMES[point];
    }

    /** Test-only: a fresh process would start empty; tests must be able to. */
    static void resetForTest() {
        for (int i = 0; i < POINT_COUNT; i++) MARKS.set(i, 0);
        LOGGED.set(false);
        curriculumLoadMs = -1;
    }
}
