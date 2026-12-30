package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Tracking-data viewer: playback state machine.
 *
 * The viewer shows one cached match window: the pitch with every player
 * and the ball over time (play / pause / scrub), team shape, pressing
 * triggers, off-ball runs and pitch-control overlays.
 *
 * This module holds NO Android/Compose dependency on purpose: the state
 * machine is pure Java (testable under plain JUnit) and
 * {@link TrackingViewer#buildViewerFrame} emits drawable primitives
 * that the Compose screen in the integration lane draws. The integration
 * lane owns the actual Composables; this lane owns the behaviour.
 *
 * Playback model:
 * - frames are a loaded window (e.g. 10 s at 10/25 fps), sorted by
 *   period/time
 * - `tick(elapsedMs)` advances by wall time x speed along the frames' own
 *   timestamps (a cumulative timeline; period boundaries add one sampling
 *   interval), so sparse/irregular sampling and downsampled windows play
 *   at true speed instead of assuming every frame is 1/fps apart. The
 *   playhead stays a fractional frame index for smooth scrubbing.
 * - scrubbing clamps to [0, frames.size - 1]; stepping past the end pauses
 *   at the last frame unless loop is on, in which case playback wraps to
 *   the start and keeps playing (coach's choice, off by default)
 * - speed is one of 0.25 / 0.5 / 1.0 / 2.0 / 4.0
 * - period navigation jumps to a period's first frame; scrub-to-time is
 *   period-aware so 12:00 in period 2 never lands in period 1
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
public final class TrackingViewerState {

    public enum Overlay { SHAPE, PRESSING, OFF_BALL_RUNS, PITCH_CONTROL }

    public static final List<Double> ALLOWED_SPEEDS =
            Arrays.asList(0.25, 0.5, 1.0, 2.0, 4.0);

    private final TrackedMatch match;
    private final List<TrackingFrame> frames;
    /** Off-ball runs for the overlay (from dynamic events or derived). */
    private final List<OffBallRun> offBallRuns;
    /** Phases of play for the phase label (SkillCorner only). */
    private final List<PhaseOfPlay> phases;

    /** Cumulative timeline seconds per frame (period clocks stitched). */
    private final double[] timeline;
    /** Fractional frame index — the playhead. */
    private double playhead;
    private boolean playing;
    private boolean loop;
    private double speed = 1.0;
    private boolean showShape = true;
    private boolean showPressing = true;
    private boolean showOffBallRuns = true;
    private boolean showPitchControl;

    public TrackingViewerState(TrackedMatch match, List<TrackingFrame> frames) {
        this(match, frames, new ArrayList<OffBallRun>(), new ArrayList<PhaseOfPlay>());
    }

    public TrackingViewerState(TrackedMatch match, List<TrackingFrame> frames,
                               List<OffBallRun> offBallRuns) {
        this(match, frames, offBallRuns, new ArrayList<PhaseOfPlay>());
    }

    public TrackingViewerState(TrackedMatch match, List<TrackingFrame> frames,
                               List<OffBallRun> offBallRuns, List<PhaseOfPlay> phases) {
        if (frames == null || frames.isEmpty()) {
            throw new IllegalArgumentException("TrackingViewerState needs at least one frame");
        }
        for (TrackingFrame frame : frames) {
            if (frame == null || !Double.isFinite(frame.timeSeconds)) {
                throw new IllegalArgumentException(
                        "TrackingViewerState frames need finite timestamps");
            }
        }
        this.match = match;
        this.frames = frames;
        this.offBallRuns = offBallRuns;
        this.phases = phases;
        this.timeline = buildTimeline(frames, match);
    }

    private static double[] buildTimeline(List<TrackingFrame> frames,
                                          TrackedMatch match) {
        double fallbackDt = match != null && match.fps > 0 ? 1.0 / match.fps : 0.04;
        double[] out = new double[frames.size()];
        for (int i = 1; i < frames.size(); i++) {
            TrackingFrame prev = frames.get(i - 1);
            TrackingFrame cur = frames.get(i);
            double dt = cur.period == prev.period
                    ? cur.timeSeconds - prev.timeSeconds : fallbackDt;
            if (!(dt > 0) || !Double.isFinite(dt)) dt = fallbackDt;
            out[i] = out[i - 1] + dt;
        }
        return out;
    }

    /** Window duration on the stitched timeline, seconds. */
    public double durationSeconds() {
        return timeline[timeline.length - 1];
    }

    private double timelineAt(double index) {
        int i = Math.max(0, Math.min((int) index, frames.size() - 1));
        if (i >= frames.size() - 1) return timeline[frames.size() - 1];
        double frac = Math.max(0.0, Math.min(1.0, index - i));
        return timeline[i] + frac * (timeline[i + 1] - timeline[i]);
    }

    private double indexAtTimeline(double t) {
        if (t <= 0) return 0.0;
        if (t >= durationSeconds()) return frames.size() - 1;
        int lo = 0;
        int hi = frames.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (timeline[mid] < t) lo = mid + 1;
            else hi = mid;
        }
        int i = Math.max(1, lo);
        // Snap a target within float noise of a frame boundary onto that
        // frame: accumulated 0.1 s steps land at 0.30000000000000004, so a
        // playhead that should reach frame 3 exactly would otherwise sit
        // at 2.999... and show frame 2.
        if (timeline[i] - t <= 1e-9) return i;
        if (t - timeline[i - 1] <= 1e-9) return i - 1;
        double span = timeline[i] - timeline[i - 1];
        double frac = span > 0 ? (t - timeline[i - 1]) / span : 0.0;
        return (i - 1) + Math.max(0.0, Math.min(1.0, frac));
    }

    public TrackedMatch match() {
        return match;
    }

    public List<TrackingFrame> frames() {
        return frames;
    }

    public List<OffBallRun> offBallRuns() {
        return offBallRuns;
    }

    public List<PhaseOfPlay> phases() {
        return phases;
    }

    public double playhead() {
        return playhead;
    }

    public boolean playing() {
        return playing;
    }

    public boolean looping() {
        return loop;
    }

    public void setLoop(boolean enabled) {
        loop = enabled;
    }

    public boolean toggleLoop() {
        loop = !loop;
        return loop;
    }

    /** Periods present in the window, in order. */
    public List<Integer> periods() {
        List<Integer> out = new ArrayList<>();
        for (TrackingFrame frame : frames) {
            if (!out.contains(frame.period)) out.add(frame.period);
        }
        return out;
    }

    /** Jump to a period's first frame; false when the period is absent. */
    public boolean scrubToPeriod(int period) {
        for (int i = 0; i < frames.size(); i++) {
            if (frames.get(i).period == period) {
                scrubTo(i);
                return true;
            }
        }
        return false;
    }

    /** Jump to the next period's first frame, wrapping; false if one period. */
    public boolean nextPeriod() {
        List<Integer> present = periods();
        if (present.size() < 2) return false;
        int current = currentFrame().period;
        for (int period : present) {
            if (period > current) return scrubToPeriod(period);
        }
        return scrubToPeriod(present.get(0));
    }

    public double speed() {
        return speed;
    }

    public boolean showShape() {
        return showShape;
    }

    public boolean showPressing() {
        return showPressing;
    }

    public boolean showOffBallRuns() {
        return showOffBallRuns;
    }

    public boolean showPitchControl() {
        return showPitchControl;
    }

    /** Index of the frame under the playhead (clamped). */
    public int frameIndex() {
        return Math.max(0, Math.min((int) playhead, frames.size() - 1));
    }

    public TrackingFrame currentFrame() {
        return frames.get(frameIndex());
    }

    /** Match clock of the current frame, "MM:SS" (period clock). */
    public String clockLabel() {
        return formatClock(currentFrame().timeSeconds);
    }

    /** Phase of play covering the current frame, when known. */
    public PhaseOfPlay currentPhase() {
        TrackingFrame frame = currentFrame();
        for (PhaseOfPlay phase : phases) {
            if (phase.period == frame.period
                    && frame.frameIndex >= phase.frameStart
                    && frame.frameIndex <= phase.frameEnd) {
                return phase;
            }
        }
        return null;
    }

    /** Off-ball runs overlapping the current frame (for the arrow overlay). */
    public List<OffBallRun> activeRuns() {
        TrackingFrame frame = currentFrame();
        List<OffBallRun> out = new ArrayList<>();
        for (OffBallRun run : offBallRuns) {
            if (run.period == frame.period
                    && frame.frameIndex >= run.frameStart
                    && frame.frameIndex <= run.frameEnd) {
                out.add(run);
            }
        }
        return out;
    }

    public void play() {
        if (playhead >= frames.size() - 1) playhead = 0.0;
        playing = true;
    }

    public void pause() {
        playing = false;
    }

    public void togglePlayPause() {
        if (playing) pause();
        else play();
    }

    public void setSpeed(double newSpeed) {
        if (!ALLOWED_SPEEDS.contains(newSpeed)) {
            throw new IllegalArgumentException("Speed must be one of " + ALLOWED_SPEEDS);
        }
        speed = newSpeed;
    }

    /** Jump to a frame index (clamped). Pauses when scrubbing to the end. */
    public void scrubTo(int index) {
        playhead = Math.max(0.0, Math.min((double) index, (double) (frames.size() - 1)));
        if (playhead >= frames.size() - 1) playing = false;
    }

    /**
     * Jump to a time in seconds on the current frame's period clock —
     * nearest frame in that period wins, so a period-2 clock never lands
     * on a period-1 frame with the same reading.
     */
    public void scrubToTime(double seconds) {
        scrubToTime(currentFrame().period, seconds);
    }

    /** Jump to a period-clock time; false when that period is absent. */
    public boolean scrubToTime(int period, double seconds) {
        if (!Double.isFinite(seconds)) return false;
        int best = -1;
        double bestDiff = Double.MAX_VALUE;
        for (int i = 0; i < frames.size(); i++) {
            if (frames.get(i).period != period) continue;
            double diff = Math.abs(frames.get(i).timeSeconds - seconds);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = i;
            }
        }
        if (best < 0) return false;
        scrubTo(best);
        return true;
    }

    /** Step by timeline seconds (pauses); negative steps back. */
    public void stepSeconds(double deltaSeconds) {
        if (!Double.isFinite(deltaSeconds)) return;
        pause();
        double target = timelineAt(playhead) + deltaSeconds;
        target = Math.max(0.0, Math.min(durationSeconds(), target));
        playhead = indexAtTimeline(target);
        if (playhead >= frames.size() - 1) playing = false;
    }

    public void stepForward() {
        pause();
        scrubTo(frameIndex() + 1);
    }

    public void stepBack() {
        pause();
        scrubTo(frameIndex() - 1);
    }

    /**
     * Advance the playhead by {@code elapsedMs} of wall time at the current
     * speed, along frame timestamps. Returns true while still playing;
     * false when the end was reached and loop is off (playback stops at
     * the last frame). With loop on, wraps to the start and keeps playing.
     */
    public boolean tick(long elapsedMs) {
        if (!playing) return false;
        if (elapsedMs <= 0) return true;
        double target = timelineAt(playhead) + elapsedMs * speed / 1000.0;
        double duration = durationSeconds();
        if (target >= duration) {
            if (loop && duration > 0) {
                target = target % duration;
                playhead = indexAtTimeline(target);
                return true;
            }
            playhead = (double) (frames.size() - 1);
            playing = false;
            return false;
        }
        playhead = indexAtTimeline(target);
        return true;
    }

    public void setOverlay(Overlay overlay, boolean enabled) {
        switch (overlay) {
            case SHAPE:
                showShape = enabled;
                break;
            case PRESSING:
                showPressing = enabled;
                break;
            case OFF_BALL_RUNS:
                showOffBallRuns = enabled;
                break;
            case PITCH_CONTROL:
                showPitchControl = enabled;
                break;
            default:
                break;
        }
    }

    public static String formatClock(double seconds) {
        int total = Math.max(0, (int) seconds);
        int minutes = total / 60;
        int secs = total % 60;
        return String.format(java.util.Locale.ROOT, "%d:%02d", minutes, secs);
    }
}
