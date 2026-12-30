package com.pitchcraft.coach;

/**
 * Sync model that links video time to tracking frames and event times (R17, R18). Pure logic.
 *
 * <p>A calibration records the video position at which tracking frame 0 starts and the tracking frame rate.
 * Given a video position, it returns the tracking frame on screen, and given a frame, the video position. Event
 * times (in video milliseconds, from {@link EventVideoSync}) map to the nearest frame the same way.
 */
final class VideoTrackingSync {

    static final int MIN_FPS = 1;
    static final int MAX_FPS = 60;

    /** Video position (ms) at which tracking frame 0 begins, and the tracking frame rate. */
    static final class Calibration {
        final long frameZeroVideoMs;
        final int fps;
        final int frameCount;

        private Calibration(long frameZeroVideoMs, int fps, int frameCount) {
            this.frameZeroVideoMs = frameZeroVideoMs;
            this.fps = fps;
            this.frameCount = frameCount;
        }

        /** Returns null for a rate or frame count outside the supported range. */
        static Calibration of(long frameZeroVideoMs, int fps, int frameCount) {
            if (fps < MIN_FPS || fps > MAX_FPS || frameCount <= 0) return null;
            return new Calibration(frameZeroVideoMs, fps, frameCount);
        }
    }

    private VideoTrackingSync() {
    }

    /**
     * Tracking frame on screen at a video position, or -1 when the position falls before the tracking starts
     * or after it ends. Rounds to the nearest frame.
     */
    static int frameAt(Calibration c, long videoMs) {
        if (c == null) return -1;
        long offset = videoMs - c.frameZeroVideoMs;
        if (offset < 0) return -1;
        long frame = Math.round(offset * c.fps / 1000.0);
        if (frame >= c.frameCount) return -1;
        return (int) frame;
    }

    /** Video position (ms) of a tracking frame. Returns -1 for a frame outside the tracking. */
    static long videoMsOfFrame(Calibration c, int frame) {
        if (c == null || frame < 0 || frame >= c.frameCount) return -1;
        return c.frameZeroVideoMs + Math.round(frame * 1000.0 / c.fps);
    }

    /**
     * Tracking frame for each event video time, or -1 where the event falls outside the tracking. The output
     * has the same length and order as the input.
     */
    static int[] linkEvents(Calibration c, long[] eventVideoMs) {
        if (eventVideoMs == null) return new int[0];
        int[] out = new int[eventVideoMs.length];
        for (int i = 0; i < eventVideoMs.length; i++) out[i] = frameAt(c, eventVideoMs[i]);
        return out;
    }

    /**
     * Index of the event nearest to a video position, provided it lies within the tolerance; otherwise -1.
     * Event times must be sorted ascending.
     */
    static int nearestEvent(long[] eventVideoMs, long videoMs, long toleranceMs) {
        if (eventVideoMs == null || eventVideoMs.length == 0) return -1;
        int lo = 0, hi = eventVideoMs.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (eventVideoMs[mid] < videoMs) lo = mid + 1;
            else hi = mid;
        }
        int best = lo;
        if (lo > 0 && Math.abs(eventVideoMs[lo - 1] - videoMs) <= Math.abs(eventVideoMs[lo] - videoMs)) {
            best = lo - 1;
        }
        return Math.abs(eventVideoMs[best] - videoMs) <= toleranceMs ? best : -1;
    }
}
