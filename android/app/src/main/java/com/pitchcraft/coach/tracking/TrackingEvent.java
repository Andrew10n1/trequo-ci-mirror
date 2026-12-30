package com.pitchcraft.coach.tracking;

/** One synchronised event (from the source's event feed, mapped to canonical coords). */
public final class TrackingEvent {
    public final String id;
    public final int period;
    /** Seconds since the start of the period. */
    public final double timeSeconds;
    /** Provider event type, kept verbatim (e.g. "player_possession", "PASS", "Pass"). */
    public final String type;
    public final String subtype;
    public final TeamSide team;
    public final String playerId;
    public final String playerName;
    public final PitchPoint start;
    public final PitchPoint end;
    /** Frame the event starts on, when the source gives one. */
    public final Long frameStart;
    public final Long frameEnd;

    public TrackingEvent(String id, int period, double timeSeconds, String type, String subtype,
                         TeamSide team, String playerId, String playerName,
                         PitchPoint start, PitchPoint end, Long frameStart, Long frameEnd) {
        this.id = id;
        this.period = period;
        this.timeSeconds = timeSeconds;
        this.type = type;
        this.subtype = subtype;
        this.team = team;
        this.playerId = playerId;
        this.playerName = playerName;
        this.start = start;
        this.end = end;
        this.frameStart = frameStart;
        this.frameEnd = frameEnd;
    }
}
