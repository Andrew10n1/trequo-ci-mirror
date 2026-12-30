package com.pitchcraft.coach.tracking;

/**
 * Pure playback timing for Pitch Replay.
 *
 * <p>Usable frames are not guaranteed to be evenly spaced: unusable frames are
 * removed before playback, so assuming {@code 1 / fps} between neighbours
 * plays sparse clips too fast and dense clips too slow. The delay therefore
 * comes from the frames' own timestamps, scaled by the chosen speed. When
 * timestamps cannot be trusted (missing, non-finite, or not increasing, as
 * on a loop wrap) it falls back to the clip frame rate. Long gaps (period
 * breaks, stoppages) are capped so playback never stalls for minutes, and
 * the floor keeps the UI responsive at high speed.
 */
public final class ReplayPlayback {
    static final long MIN_DELAY_MS = 16L;
    static final long MAX_DELAY_MS = 2_000L;

    private ReplayPlayback() {
    }

    /** Delay before advancing from {@code currentSeconds} to {@code nextSeconds}. */
    public static long delayMillis(double currentSeconds, double nextSeconds,
                                   double fps, double speed) {
        double safeSpeed = Double.isFinite(speed) && speed > 0.0 ? speed : 1.0;
        double delta = nextSeconds - currentSeconds;
        if (!Double.isFinite(delta) || delta <= 0.0) {
            double safeFps = Double.isFinite(fps) && fps >= 1.0 ? fps : 25.0;
            delta = 1.0 / safeFps;
        }
        long delay = Math.round(delta * 1000.0 / safeSpeed);
        return Math.max(MIN_DELAY_MS, Math.min(MAX_DELAY_MS, delay));
    }
}
