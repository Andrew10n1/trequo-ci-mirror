package com.pitchcraft.coach.tracking;

/** A player known to a tracked match (from the match metadata file). */
public final class TrackedPlayer {
    /** Provider-native id (SkillCorner trackable_object, DFL PersonId, Metrica label). */
    public final String id;
    public final TeamSide team;
    /** Provider-native team id (e.g. SkillCorner team id, DFL club id). */
    public final String teamId;
    public final Integer shirtNumber;
    public final String displayName;
    /** Playing position, e.g. "RW", "RCB", "TW" — provider vocabulary, kept as-is. */
    public final String position;
    public final boolean isStarter;

    public TrackedPlayer(String id, TeamSide team, String teamId, Integer shirtNumber,
                         String displayName, String position, boolean isStarter) {
        this.id = id;
        this.team = team;
        this.teamId = teamId;
        this.shirtNumber = shirtNumber;
        this.displayName = displayName;
        this.position = position;
        this.isStarter = isStarter;
    }
}
