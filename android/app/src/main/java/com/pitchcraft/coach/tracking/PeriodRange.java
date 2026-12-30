package com.pitchcraft.coach.tracking;

/**
 * A frame-number range for one period (first frame, last frame, inclusive).
 * Used for the period maps in the SkillCorner and Metrica EPTS metadata.
 */
public final class PeriodRange {
    public final long startFrame;
    public final long endFrame;

    public PeriodRange(long startFrame, long endFrame) {
        this.startFrame = startFrame;
        this.endFrame = endFrame;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PeriodRange)) return false;
        PeriodRange other = (PeriodRange) o;
        return startFrame == other.startFrame && endFrame == other.endFrame;
    }

    @Override
    public int hashCode() {
        int result = Long.hashCode(startFrame);
        result = 31 * result + Long.hashCode(endFrame);
        return result;
    }

    @Override
    public String toString() {
        return "PeriodRange(" + startFrame + ", " + endFrame + ")";
    }
}
