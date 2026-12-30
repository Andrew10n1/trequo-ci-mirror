package com.pitchcraft.coach;

import android.widget.VideoView;

/**
 * Read-only clock of the pro-match video being studied.
 *
 * <p>DEPENDENCY — the YouTube player lane owns this: when its player lands, it must hand
 * StudyLogScreen a VideoClock (its player answers currentPositionMs() the way VideoView
 * does below). Until then {@link #NONE} is used and time capture is honest about being
 * absent: a log entry saved with no clock carries videoMs -1 and match minute 0, and the
 * screen says so instead of inventing a time. The lane-4 contract the player must meet is
 * exactly these three methods — the equivalent of a getCurrentTimeSeconds() on the player,
 * in milliseconds here so it lines up with VideoView and VideoPlayerActivity.</p>
 */
interface VideoClock {
    /** Milliseconds into the video right now, or -1 when the player cannot say. */
    long currentPositionMs();

    /** Full video length in milliseconds, or 0 when unknown. */
    long durationMs();

    /** True while the video is playing. */
    boolean isPlaying();

    /** No player connected yet: every read says "unknown". */
    VideoClock NONE = new VideoClock() {
        @Override public long currentPositionMs() { return -1; }
        @Override public long durationMs() { return 0; }
        @Override public boolean isPlaying() { return false; }
    };

    /** Adapts the local VideoView player (VideoPlayerActivity) to the same clock. */
    static VideoClock fromVideoView(final VideoView video) {
        return new VideoClock() {
            @Override public long currentPositionMs() {
                try {
                    return video == null ? -1 : Math.max(0, video.getCurrentPosition());
                } catch (Exception e) {
                    return -1;
                }
            }

            @Override public long durationMs() {
                try {
                    return video == null ? 0 : Math.max(0, video.getDuration());
                } catch (Exception e) {
                    return 0;
                }
            }

            @Override public boolean isPlaying() {
                try {
                    return video != null && video.isPlaying();
                } catch (Exception e) {
                    return false;
                }
            }
        };
    }
}
