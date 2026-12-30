package com.pitchcraft.coach;

/**
 * Pure tap-to-log mapping: no Android view code, no store, so it is unit-testable on a plain JVM
 * (under the Robolectric runner the repo uses, because TacticalPitch carries android.graphics imports).
 *
 * <p>Coordinates: pitch x runs 0..1 along the length (0 = left goal, 1 = right goal), pitch y
 * runs 0..1 across the width (0 = top touchline, 1 = bottom touchline), measured inside the
 * 105:68 rectangle {@link TacticalPitch#fit} draws. That is the same rectangle
 * StudyLogPitchView draws, so a tap maps to the marker the user sees. Times are milliseconds;
 * a match minute is 1-based (minute 1 = the first 60 seconds after kick-off) and 0 means
 * "before kick-off / unknown" — never a guessed minute.</p>
 */
final class StudyLogTap {
    private StudyLogTap() {}

    /** Largest 105:68 pitch rectangle that fits the area, centred — mirrors TacticalPitch.fit. */
    static float[] pitchRect(float left, float top, float width, float height) {
        return TacticalPitch.fit(left, top, width, height);
    }

    /** True when the touch falls inside the drawn pitch rectangle. */
    static boolean onPitch(float touchX, float touchY, float left, float top, float width, float height) {
        float[] r = pitchRect(left, top, width, height);
        return touchX >= r[0] && touchX <= r[0] + r[2] && touchY >= r[1] && touchY <= r[1] + r[3];
    }

    /**
     * Touch point as pitch coordinates in 0..1. A touch outside the pitch clamps to the nearest
     * edge, so a near-miss still logs a spot on the pitch instead of being dropped silently;
     * callers that need strict inside-only behaviour should check {@link #onPitch} first.
     */
    static float[] pitchPoint(float touchX, float touchY, float left, float top, float width, float height) {
        float[] r = pitchRect(left, top, width, height);
        float x = r[2] <= 0 ? 0 : (touchX - r[0]) / r[2];
        float y = r[3] <= 0 ? 0 : (touchY - r[1]) / r[3];
        return new float[]{clamp01(x), clamp01(y)};
    }

    /** Video time for a tap at this fraction (0..1) along the timeline; -1 when duration is unknown. */
    static long videoMsForTap(float fraction, long durationMs) {
        if (durationMs <= 0) return -1;
        float f = Math.max(0f, Math.min(1f, fraction));
        return Math.round(f * durationMs);
    }

    /**
     * Match minute for a video time. kickoffOffsetMs is where kick-off sits in the video
     * (0 when the video starts at kick-off); a YouTube upload usually starts before kick-off,
     * so the offset is stored on the study match. Returns 0 for an unknown time (-1) or any
     * time before kick-off.
     */
    static int matchMinuteFor(long videoMs, long kickoffOffsetMs) {
        if (videoMs < 0) return 0;
        long afterKickoff = videoMs - Math.max(0, kickoffOffsetMs);
        if (afterKickoff < 0) return 0;
        return (int) (afterKickoff / 60_000L) + 1;
    }

    /** "12:34"-style clock for a video time; "--:--" when the time is unknown. */
    static String clockLabel(long ms) {
        if (ms < 0) return "--:--";
        long totalSeconds = ms / 1000;
        return (totalSeconds / 60) + ":" + String.format(java.util.Locale.ROOT, "%02d", totalSeconds % 60);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
