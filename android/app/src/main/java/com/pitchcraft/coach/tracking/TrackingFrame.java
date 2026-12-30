package com.pitchcraft.coach.tracking;

import java.util.Map;

/** One frame of tracking data. */
public final class TrackingFrame {
    /** Provider frame number (SkillCorner `frame`, Metrica `Frame`, DFL `N`). */
    public final long frameIndex;
    /** Seconds since the start of the period's tracking (period clock). */
    public final double timeSeconds;
    /** 1 or 2 (extra periods are not present in these sources). */
    public final int period;
    /** Player id -> position. Only players present in this frame are listed. */
    public final Map<String, TrackedObject> players;
    /** Ball position; null when the ball is not tracked in this frame. */
    public final TrackedObject ball;
    /** Team in possession when the source states it; null when unknown. */
    public final TeamSide possessionTeam;
    /** Player id of the ball carrier when the source states it. */
    public final String possessionPlayerId;

    public TrackingFrame(long frameIndex, double timeSeconds, int period,
                         Map<String, TrackedObject> players, TrackedObject ball,
                         TeamSide possessionTeam, String possessionPlayerId) {
        this.frameIndex = frameIndex;
        this.timeSeconds = timeSeconds;
        this.period = period;
        this.players = players;
        this.ball = ball;
        this.possessionTeam = possessionTeam;
        this.possessionPlayerId = possessionPlayerId;
    }
}
