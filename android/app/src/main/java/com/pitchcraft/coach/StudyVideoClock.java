package com.pitchcraft.coach;

/**
 * The video clock the pro-match study player exposes to other lanes — notably the
 * custom-logging lane, which ties a learner's notes and marks to a moment in the
 * video (Lane 2, 3 Dec 2026).
 *
 * This extends the logging lane's own read clock, {@link VideoClock} (Lane 4): the
 * three read methods are exactly its contract, so a {@code StudyVideoClock} can be
 * handed to anything that takes a {@code VideoClock} — e.g.
 * {@code MainActivity.studyVideoClock}, which the study-log screen reads. This
 * interface adds the two things the read clock deliberately leaves out: seeking,
 * and a listener for position ticks.
 *
 * Contract, implemented by {@link StudyVideoActivity} through the official YouTube
 * IFrame API:
 * <ul>
 *   <li>Positions are milliseconds from the start of the video. {@link #durationMs()}
 *       is 0 until the player reports a duration; {@link #currentPositionMs()} is -1
 *       until the player is ready (the {@link VideoClock} "cannot say" value).</li>
 *   <li>{@link #seekToMs(long)} clamps into [0, duration] once a duration is known
 *       and is a no-op before the player is ready; it never throws.</li>
 *   <li>Listeners are called on the main thread, about every 500 ms while attached
 *       ({@link Listener#onPositionMs(long, long)} on every poll tick, and
 *       {@link Listener#onPlayingChanged(boolean)} when the playing state flips).
 *       A listener that only needs the time of a tap should read
 *       {@link #currentPositionMs()} directly instead of staying attached.</li>
 *   <li>All methods are safe to call from the main thread; the implementation never
 *       blocks on the network or the player.</li>
 * </ul>
 * The clock reports what YouTube reports (the IFrame API's {@code getCurrentTime},
 * polled). It is not frame-accurate and it is not the local-clip clock of
 * {@code VideoPlayerActivity}: the two players are different sources and their
 * clocks must not be mixed.
 *
 * DONE (Lane C, 3 Dec 2026): the live player's clock now reaches the log screen —
 * {@code StudyVideoActivity} publishes itself to {@link StudyClockBridge} on resume
 * and freezes its position on pause, and {@code MainActivity} copies the bridge into
 * {@code studyVideoClock} when the log screen opens (see {@code StudyClockBridge}).
 */
interface StudyVideoClock extends VideoClock {
    /** Jump to a moment; clamps, no-ops before the player is ready, never throws. */
    void seekToMs(long positionMs);

    void addListener(Listener listener);

    void removeListener(Listener listener);

    interface Listener {
        /** Polled position tick, about every 500 ms while attached. */
        void onPositionMs(long positionMs, long durationMs);

        /** Called when the playing state flips. */
        void onPlayingChanged(boolean playing);
    }
}
