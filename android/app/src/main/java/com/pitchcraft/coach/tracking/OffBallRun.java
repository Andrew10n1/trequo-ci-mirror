package com.pitchcraft.coach.tracking;

/**
 * One off-ball run (SkillCorner dynamic_events `off_ball_run`, or derived —
 * see {@link TrackingAnalytics}).
 */
public final class OffBallRun {
    public final String id;
    public final int period;
    public final long frameStart;
    public final long frameEnd;
    public final double timeStartSeconds;
    public final double timeEndSeconds;
    public final String playerId;
    public final String playerName;
    public final TeamSide team;
    /** Provider subtype, e.g. "run_ahead_of_the_ball"; "derived" when computed. */
    public final String subtype;
    public final PitchPoint start;
    public final PitchPoint end;
    /** Peak speed in m/s when known. */
    public final Double peakSpeedMps;

    public OffBallRun(String id, int period, long frameStart, long frameEnd,
                      double timeStartSeconds, double timeEndSeconds,
                      String playerId, String playerName, TeamSide team, String subtype,
                      PitchPoint start, PitchPoint end, Double peakSpeedMps) {
        this.id = id;
        this.period = period;
        this.frameStart = frameStart;
        this.frameEnd = frameEnd;
        this.timeStartSeconds = timeStartSeconds;
        this.timeEndSeconds = timeEndSeconds;
        this.playerId = playerId;
        this.playerName = playerName;
        this.team = team;
        this.subtype = subtype;
        this.start = start;
        this.end = end;
        this.peakSpeedMps = peakSpeedMps;
    }
}
