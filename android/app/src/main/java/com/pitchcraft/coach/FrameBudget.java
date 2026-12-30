package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Frame/jank sampling and budget, diagnostics only (lane C3, 12 Dec 2026).
 *
 * <p>Why: the app is eager LinearLayouts in ScrollViews with motion
 * throughout, and no frame number has ever been recorded. "Feels smooth" is
 * currently unfalsifiable. This class samples frame times during a session
 * (scroll + animation), reduces them to rolling percentiles, and states a
 * budget a recorded trace can fail. Protocol and rationale:
 * docs/perf-budget-2026-12-12.md.
 *
 * <p>Definitions (60 Hz framing, as specified for this lane): a frame over
 * {@link #JANK_MS} (16.7 ms) missed its vsync budget and is jank; over
 * {@link #SEVERE_MS} (32 ms) it dropped at least one whole extra frame and
 * is severe. On a 120 Hz panel (Andrew's S23) the real per-frame budget is
 * 8.3 ms, so these thresholds are conservative there: passing them at 120 Hz
 * does not prove 120 Hz smoothness, and the doc says so wherever the numbers
 * are used. The thresholds stay at the specified values so traces are
 * comparable across devices.
 *
 * <p>Two samplers, one ring buffer, never both at once:
 * <ul>
 *   <li>{@link #startChoreographer()} — frame <em>intervals</em> from
 *       Choreographer callbacks. Cheap, available everywhere, but an interval
 *       includes vsync wait, so it overstates work on an idle-but-animating
 *       surface. Good for scroll jank, which is the question here.</li>
 *   <li>{@link #attachFrameMetrics(android.view.Window)} —
 *       {@code Window.OnFrameMetricsAvailableListener} (API 24+; minSdk 26)
 *       {@code TOTAL_DURATION}, the platform's own per-frame work time.
 *       Closer to "what did the frame cost", noisier to wire (needs the
 *       window, a handler, detach on destroy).</li>
 * </ul>
 * Default off. Nothing samples unless a diagnostics surface or the session
 * anchor in NOTES.md turns it on, and nothing in the app reads the result to
 * decide behaviour. Sampling cost while on: one callback per frame doing one
 * ring-buffer write; no allocation until a snapshot is requested. The
 * callback itself is posted only while running, so an idle app pays nothing.
 *
 * <p>Pure-logic split: recording, percentiles, budget checks and trace
 * parsing touch no Android class and are plain-JUnit tested. Only the two
 * sampler methods reach Android; no test calls them.
 */
final class FrameBudget {
    /** Missed one 60 Hz vsync budget. */
    static final double JANK_MS = 16.7;
    /** Dropped at least one whole extra frame at 60 Hz. */
    static final double SEVERE_MS = 32.0;
    /**
     * Choreographer intervals longer than this are pauses (backgrounding, a
     * dialog, the learner stopped scrolling and the animation ended), not
     * frames. Counting them would make every trace look catastrophic.
     * They are tallied as gaps instead. FrameMetrics durations and recorded
     * traces bypass this rule: a 300 ms frame there is real jank.
     */
    static final double GAP_MS = 250.0;

    /* Budget TARGETS (12 Dec 2026; targets, not measurements — no device
       trace exists yet). Rationale in docs/perf-budget-2026-12-12.md. */
    static final double BUDGET_MAX_JANK_PCT = 5.0;
    static final double BUDGET_MAX_SEVERE_PCT = 1.0;
    static final double BUDGET_MAX_P95_MS = 20.0;
    static final double BUDGET_MAX_P99_MS = 50.0;
    /** Below this many frames a percentile is noise; budget checks say so. */
    static final int MIN_FRAMES_FOR_BUDGET = 120;

    /** ~15 s at 60 Hz, ~7.5 s at 120 Hz: one scroll/animation burst. */
    static final int CAPACITY = 900;

    private final double[] ring = new double[CAPACITY];
    private int head;        // next write position
    private int size;        // frames currently held (<= CAPACITY)
    private long totalRecorded;
    private long gaps;

    /* ---- recording (pure) ---- */

    /** Records one frame duration in ms. Non-positive values are ignored. */
    synchronized void recordFrameMs(double frameMs) {
        if (!(frameMs > 0) || Double.isNaN(frameMs)) return;
        ring[head] = frameMs;
        head = (head + 1) % CAPACITY;
        if (size < CAPACITY) size++;
        totalRecorded++;
    }

    /**
     * Records a Choreographer frame interval. The first callback after start
     * has no predecessor and is the caller's to skip; intervals over
     * {@link #GAP_MS} count as gaps, not frames.
     */
    synchronized void recordIntervalNs(long intervalNs) {
        double ms = intervalNs / 1_000_000.0;
        if (ms > GAP_MS) {
            gaps++;
            return;
        }
        recordFrameMs(ms);
    }

    synchronized void clear() {
        head = 0;
        size = 0;
        totalRecorded = 0;
        gaps = 0;
    }

    /* ---- statistics (pure) ---- */

    /** Immutable reduction of the ring buffer at snapshot time. */
    static final class Stats {
        final int frames;
        final long totalRecorded;
        final long gaps;
        final double meanMs;
        final double p50Ms;
        final double p90Ms;
        final double p95Ms;
        final double p99Ms;
        final double maxMs;
        final int jankFrames;
        final int severeFrames;

        Stats(int frames, long totalRecorded, long gaps, double meanMs,
              double p50Ms, double p90Ms, double p95Ms, double p99Ms, double maxMs,
              int jankFrames, int severeFrames) {
            this.frames = frames;
            this.totalRecorded = totalRecorded;
            this.gaps = gaps;
            this.meanMs = meanMs;
            this.p50Ms = p50Ms;
            this.p90Ms = p90Ms;
            this.p95Ms = p95Ms;
            this.p99Ms = p99Ms;
            this.maxMs = maxMs;
            this.jankFrames = jankFrames;
            this.severeFrames = severeFrames;
        }

        double jankPct() {
            return frames == 0 ? 0 : 100.0 * jankFrames / frames;
        }

        double severePct() {
            return frames == 0 ? 0 : 100.0 * severeFrames / frames;
        }
    }

    synchronized Stats snapshot() {
        double[] sorted = new double[size];
        System.arraycopy(ring, 0, sorted, 0, size);
        Arrays.sort(sorted);
        double sum = 0;
        int jank = 0;
        int severe = 0;
        for (double v : sorted) {
            sum += v;
            if (v > JANK_MS) jank++;
            if (v > SEVERE_MS) severe++;
        }
        return new Stats(size, totalRecorded, gaps,
                size == 0 ? 0 : sum / size,
                percentile(sorted, 50), percentile(sorted, 90),
                percentile(sorted, 95), percentile(sorted, 99),
                size == 0 ? 0 : sorted[size - 1], jank, severe);
    }

    /** Nearest-rank percentile of an ascending array; 0 when empty. */
    static double percentile(double[] sortedAscending, int pct) {
        if (sortedAscending.length == 0) return 0;
        int rank = (int) Math.ceil(pct / 100.0 * sortedAscending.length);
        int index = Math.max(0, Math.min(sortedAscending.length - 1, rank - 1));
        return sortedAscending[index];
    }

    /**
     * Budget violations for a snapshot, as {@code name=value>budget} strings.
     * An undersized sample is itself reported ({@code frames=N<120}) rather
     * than silently passing: a 10-frame trace must not green a regression.
     */
    static List<String> budgetViolations(Stats s) {
        List<String> out = new ArrayList<>();
        if (s.frames < MIN_FRAMES_FOR_BUDGET) {
            out.add("frames=" + s.frames + "<" + MIN_FRAMES_FOR_BUDGET);
            return out;
        }
        if (s.jankPct() > BUDGET_MAX_JANK_PCT) {
            out.add(String.format(java.util.Locale.US,
                    "jank_pct=%.2f>%.2f", s.jankPct(), BUDGET_MAX_JANK_PCT));
        }
        if (s.severePct() > BUDGET_MAX_SEVERE_PCT) {
            out.add(String.format(java.util.Locale.US,
                    "severe_pct=%.2f>%.2f", s.severePct(), BUDGET_MAX_SEVERE_PCT));
        }
        if (s.p95Ms > BUDGET_MAX_P95_MS) {
            out.add(String.format(java.util.Locale.US,
                    "p95_ms=%.2f>%.2f", s.p95Ms, BUDGET_MAX_P95_MS));
        }
        if (s.p99Ms > BUDGET_MAX_P99_MS) {
            out.add(String.format(java.util.Locale.US,
                    "p99_ms=%.2f>%.2f", s.p99Ms, BUDGET_MAX_P99_MS));
        }
        return out;
    }

    /**
     * One structured line, same shape discipline as StartupTrace:
     * {@code event=frames frames=.. gaps=.. mean_ms=.. p50_ms=.. p90_ms=..
     * p95_ms=.. p99_ms=.. max_ms=.. jank_pct=.. severe_pct=..}.
     * scripts/perf_budget_check.py parses exactly this shape.
     */
    String summaryLine() {
        Stats s = snapshot();
        return String.format(java.util.Locale.US,
                "event=frames frames=%d gaps=%d mean_ms=%.2f p50_ms=%.2f p90_ms=%.2f"
                        + " p95_ms=%.2f p99_ms=%.2f max_ms=%.2f jank_pct=%.2f severe_pct=%.2f",
                s.frames, s.gaps, s.meanMs, s.p50Ms, s.p90Ms, s.p95Ms, s.p99Ms,
                s.maxMs, s.jankPct(), s.severePct());
    }

    /** Human readout for the diagnostics surface; string only, like StartupTrace. */
    String diagnosticsReadout() {
        Stats s = snapshot();
        if (s.frames == 0) return "Frames: none sampled yet.";
        StringBuilder out = new StringBuilder(String.format(java.util.Locale.US,
                "Frames sampled: %d (gaps ignored: %d)\n"
                        + "p50 %.1f ms · p90 %.1f ms · p95 %.1f ms · p99 %.1f ms · max %.1f ms\n"
                        + "Jank (>%.1f ms): %d (%.1f%%) · Severe (>%.0f ms): %d (%.1f%%)",
                s.frames, s.gaps, s.p50Ms, s.p90Ms, s.p95Ms, s.p99Ms, s.maxMs,
                JANK_MS, s.jankFrames, s.jankPct(), SEVERE_MS, s.severeFrames, s.severePct()));
        List<String> violations = budgetViolations(s);
        if (!violations.isEmpty()) {
            out.append("\nOver budget target:");
            for (String v : violations) out.append("\n• ").append(v);
        }
        return out.toString();
    }

    /**
     * Parses a recorded trace into a FrameBudget. Accepted lines: a bare
     * number ({@code 12.34}), {@code frame_ms=12.34}, or CSV whose first field
     * is the number. Blank lines and {@code #} comments are skipped; anything
     * else unparseable is skipped too, so a trace file can carry the startup
     * line and headers without breaking the check. Durations are recorded
     * raw (no gap rule): in a recorded trace a long frame is evidence.
     */
    static FrameBudget fromTrace(String traceText) {
        FrameBudget budget = new FrameBudget();
        if (traceText == null) return budget;
        for (String rawLine : traceText.split("\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("frame_ms=")) line = line.substring("frame_ms=".length());
            int comma = line.indexOf(',');
            if (comma >= 0) line = line.substring(0, comma).trim();
            try {
                budget.recordFrameMs(Double.parseDouble(line));
            } catch (NumberFormatException ignored) {
                // Header or foreign line in the trace file; not a frame.
            }
        }
        return budget;
    }

    /* ---- Android samplers (not unit-tested; exercised on device) ---- */

    private boolean choreographerRunning;
    private long lastFrameTimeNs;
    private final android.view.Choreographer.FrameCallback frameCallback =
            new android.view.Choreographer.FrameCallback() {
                @Override
                public void doFrame(long frameTimeNanos) {
                    if (!choreographerRunning) return;
                    if (lastFrameTimeNs != 0) {
                        recordIntervalNs(frameTimeNanos - lastFrameTimeNs);
                    }
                    lastFrameTimeNs = frameTimeNanos;
                    android.view.Choreographer.getInstance().postFrameCallback(this);
                }
            };

    /** Starts Choreographer interval sampling. Main thread; idempotent. */
    void startChoreographer() {
        if (choreographerRunning) return;
        choreographerRunning = true;
        lastFrameTimeNs = 0;
        android.view.Choreographer.getInstance().postFrameCallback(frameCallback);
    }

    /** Stops Choreographer sampling. Main thread; idempotent. */
    void stopChoreographer() {
        choreographerRunning = false;
        android.view.Choreographer.getInstance().removeFrameCallback(frameCallback);
    }

    boolean isChoreographerRunning() {
        return choreographerRunning;
    }

    private android.view.Window.OnFrameMetricsAvailableListener metricsListener;

    /**
     * Starts FrameMetrics sampling on a window (API 24+). Mutually exclusive
     * with the Choreographer sampler by convention: running both double-counts
     * frames in one ring. Detach with {@link #detachFrameMetrics} before the
     * window is destroyed.
     */
    void attachFrameMetrics(android.view.Window window) {
        if (window == null || metricsListener != null) return;
        metricsListener = (w, frameMetrics, dropCountSinceLastInvocation) ->
                recordFrameMs(frameMetrics.getMetric(
                        android.view.FrameMetrics.TOTAL_DURATION) / 1_000_000.0);
        window.addOnFrameMetricsAvailableListener(metricsListener,
                new android.os.Handler(android.os.Looper.getMainLooper()));
    }

    void detachFrameMetrics(android.view.Window window) {
        if (window != null && metricsListener != null) {
            window.removeOnFrameMetricsAvailableListener(metricsListener);
        }
        metricsListener = null;
    }
}
