package com.pitchcraft.coach.tracking;

import java.util.List;

/** Metadata for one tracked match, normalised across sources. */
public final class TrackedMatch {
    public final TrackingSource source;
    /** Provider match id (SkillCorner numeric id, IDSSE DFL-MAT id, Metrica game label). */
    public final String matchId;
    public final String homeTeamName;
    public final String awayTeamName;
    public final String homeTeamId;
    public final String awayTeamId;
    public final String dateIso;
    public final Integer scoreHome;
    public final Integer scoreAway;
    public final Pitch pitch;
    public final List<TrackedPlayer> players;
    /** Frames per second of the tracking feed (10 SkillCorner, 25 Metrica/IDSSE). */
    public final double fps;
    /** Which way the home team attacks in period 1 (from the source metadata). */
    public final AttackDirection homeAttacksPeriod1;
    /** Snapshot provenance — see {@link SnapshotInfo}. */
    public final SnapshotInfo snapshot;

    public TrackedMatch(TrackingSource source, String matchId, String homeTeamName,
                        String awayTeamName, String homeTeamId, String awayTeamId,
                        String dateIso, Integer scoreHome, Integer scoreAway, Pitch pitch,
                        List<TrackedPlayer> players, double fps,
                        AttackDirection homeAttacksPeriod1, SnapshotInfo snapshot) {
        this.source = source;
        this.matchId = matchId;
        this.homeTeamName = homeTeamName;
        this.awayTeamName = awayTeamName;
        this.homeTeamId = homeTeamId;
        this.awayTeamId = awayTeamId;
        this.dateIso = dateIso;
        this.scoreHome = scoreHome;
        this.scoreAway = scoreAway;
        this.pitch = pitch;
        this.players = players;
        this.fps = fps;
        this.homeAttacksPeriod1 = homeAttacksPeriod1;
        this.snapshot = snapshot;
    }

    public TrackedPlayer playerById(String id) {
        for (TrackedPlayer p : players) {
            if (p.id.equals(id)) return p;
        }
        return null;
    }

    public AttackDirection attackDirection(TeamSide team, int period) {
        AttackDirection homeDir = period == 1 ? homeAttacksPeriod1 : homeAttacksPeriod1.flipped();
        return team == TeamSide.HOME ? homeDir : homeDir.flipped();
    }
}
