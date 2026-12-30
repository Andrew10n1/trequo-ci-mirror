package com.pitchcraft.coach;

/**
 * Clip window arithmetic for the local video player (review P2 "frame-accurate clip controls",
 * 6 Dec 2026).
 *
 * <p>Android's {@code VideoView}/{@code MediaPlayer} seeks to the nearest decodable frame, so
 * a 40 ms step is an accurate request over a 25 fps clip but the decoder may land on the
 * adjacent frame. The UI says so; this class never claims a frame index it cannot prove.
 *
 * <p>The window keeps an in and an out point, a playback speed from the three offered
 * (0.25x, 0.5x, 1x) and stepping/clamping within the window. Pure arithmetic, no Android.
 */
final class ClipWindow {

    static final int FRAME_MS = 40;
    static final float[] SPEEDS = {0.25f, 0.5f, 1f};
    static final int DEFAULT_SPEED_INDEX = 2;

    final long durationMs;
    long inMs;
    long outMs;
    private int speedIndex = DEFAULT_SPEED_INDEX;

    ClipWindow(long durationMs) {
        this.durationMs = Math.max(FRAME_MS, durationMs);
        this.inMs = 0;
        this.outMs = this.durationMs;
    }

    /** True when the request moved the in point; an out point cannot be crossed. */
    boolean setIn(long ms) {
        long next = Math.max(0, Math.min(ms, durationMs - FRAME_MS));
        if (next >= outMs) next = outMs - FRAME_MS;
        if (next < 0) next = 0;
        if (next == inMs) return false;
        inMs = next;
        return true;
    }

    boolean setOut(long ms) {
        long next = Math.min(durationMs, Math.max(ms, FRAME_MS));
        if (next <= inMs) next = inMs + FRAME_MS;
        if (next > durationMs) next = durationMs;
        if (next == outMs) return false;
        outMs = next;
        return true;
    }

    long clamp(long positionMs) {
        return Math.max(inMs, Math.min(positionMs, outMs));
    }

    /** One frame step at 25 fps; the decoder settles on the nearest frame. */
    long step(long positionMs, int frames) {
        return clamp(positionMs + (long) frames * FRAME_MS);
    }

    /** Second-granular seek, clamped to the in/out window. */
    long seekSeconds(long positionMs, int deltaSeconds) {
        return clamp(positionMs + deltaSeconds * 1_000L);
    }

    float speed() {
        return SPEEDS[speedIndex];
    }

    int speedIndex() {
        return speedIndex;
    }

    boolean setSpeedIndex(int index) {
        if (index < 0 || index >= SPEEDS.length || index == speedIndex) return false;
        speedIndex = index;
        return true;
    }

    /** Cycles the three speeds in menu order, so one button can expose all of them. */
    int cycleSpeed() {
        speedIndex = (speedIndex + 1) % SPEEDS.length;
        return speedIndex;
    }

    boolean contains(long positionMs) {
        return positionMs >= inMs && positionMs <= outMs;
    }

    /** The speed as a multiplier label ("0.25\u00d7", "0.5\u00d7", "1\u00d7"), for any speed value. */
    static String speedLabel(float speed) {
        String number = String.format(java.util.Locale.ROOT, "%.2f", speed);
        number = number.contains(".") ? number.replaceAll("0+$", "") : number;
        if (number.endsWith(".")) number = number.substring(0, number.length() - 1);
        return number + "\u00d7";
    }

    static String clock(long ms) {
        long total = Math.max(0, ms) / 1000L;
        long m = total / 60L;
        long s = total % 60L;
        return m + ":" + (s < 10 ? "0" : "") + s;
    }
}
