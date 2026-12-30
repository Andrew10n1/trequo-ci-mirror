package com.pitchcraft.coach;

/**
 * The live video clock, handed from the player to the study screens.
 *
 * <p>The problem: the video players are separate activities and the study-log screen reads
 * {@code MainActivity.studyVideoClock} (an instance field on the MainActivity that hosts the
 * log screen, see Lane 4's {@code StudyLogScreen}). A separate activity cannot write that
 * field. So the handoff runs through this holder instead:
 * <ul>
 *   <li>Whoever owns a live player publishes it here on resume:
 *   {@link #publish(VideoClock)}. The overlay (Lane 3) does this for its local-clip
 *   {@code VideoView} via {@link VideoClock#fromVideoView}.</li>
 *   <li>{@code MainActivity} copies the holder into its instance field when the user opens
 *   the log screen ({@code studyVideoClock = StudyClockBridge.live()} in the
 *   {@code "studylog"} dispatch), so the log screen reads the clock that was live when the
 *   user left the video.</li>
 *   <li>The holder is frozen, not cleared, on pause: a paused player still shows the moment
 *   the user stopped at, and that paused moment is exactly what the user logs. Picking a new
 *   match clears it (see {@code StudyMatchScreen.open}); a live {@link #publish} replaces it.</li>
 * </ul>
 * DONE (Lane C, 3 Dec 2026): {@code StudyVideoActivity} now publishes its clock —
 * {@code StudyClockBridge.publish(this)} in {@code onResume} and
 * {@code StudyClockBridge.publishFixed(positionMs, durationMs)} in {@code onPause}, so a
 * YouTube session logs with a real video timestamp instead of videoMs -1. The bridge is
 * deliberately NOT cleared on destroy: the frozen moment is what the log screen reads
 * after the user leaves the player. The bridge contract itself is unchanged.
 */
final class StudyClockBridge {
    private static volatile VideoClock live = VideoClock.NONE;

    private StudyClockBridge() {
    }

    /** Publishes a live player clock (never null; null publishes NONE). */
    static void publish(VideoClock clock) {
        live = clock == null ? VideoClock.NONE : clock;
    }

    /**
     * Publishes a frozen moment: the position a player stopped at, kept after the player is
     * paused or the user navigates away, so the log screen still reads the moment watched.
     * A new match clears it (see below); a live {@link #publish} replaces it.
     */
    static void publishFixed(final long positionMs, final long durationMs) {
        live = new VideoClock() {
            @Override public long currentPositionMs() { return Math.max(0, positionMs); }
            @Override public long durationMs() { return Math.max(0, durationMs); }
            @Override public boolean isPlaying() { return false; }
        };
    }

    /** The last published clock, or {@link VideoClock#NONE} when no player has published. */
    static VideoClock live() {
        VideoClock c = live;
        return c == null ? VideoClock.NONE : c;
    }

    /** Forgets the published clock (call when the publishing player is destroyed). */
    static void clear() {
        live = VideoClock.NONE;
    }
}
