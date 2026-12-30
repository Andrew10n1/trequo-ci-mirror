package com.pitchcraft.coach.tracking;

/** One phase of play (SkillCorner phases_of_play.csv). */
public final class PhaseOfPlay {
    public final long index;
    public final int period;
    public final long frameStart;
    public final long frameEnd;
    public final double timeStartSeconds;
    public final double timeEndSeconds;
    public final TeamSide teamInPossession;
    /** Provider vocabulary, e.g. "create", "medium_block". */
    public final String inPossessionType;
    public final String outOfPossessionType;
    public final Double inPossessionWidthStart;
    public final Double inPossessionLengthStart;
    public final Double outOfPossessionWidthStart;
    public final Double outOfPossessionLengthStart;

    public PhaseOfPlay(long index, int period, long frameStart, long frameEnd,
                       double timeStartSeconds, double timeEndSeconds,
                       TeamSide teamInPossession, String inPossessionType,
                       String outOfPossessionType, Double inPossessionWidthStart,
                       Double inPossessionLengthStart, Double outOfPossessionWidthStart,
                       Double outOfPossessionLengthStart) {
        this.index = index;
        this.period = period;
        this.frameStart = frameStart;
        this.frameEnd = frameEnd;
        this.timeStartSeconds = timeStartSeconds;
        this.timeEndSeconds = timeEndSeconds;
        this.teamInPossession = teamInPossession;
        this.inPossessionType = inPossessionType;
        this.outOfPossessionType = outOfPossessionType;
        this.inPossessionWidthStart = inPossessionWidthStart;
        this.inPossessionLengthStart = inPossessionLengthStart;
        this.outOfPossessionWidthStart = outOfPossessionWidthStart;
        this.outOfPossessionLengthStart = outOfPossessionLengthStart;
    }
}
