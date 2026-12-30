package com.pitchcraft.coach.tracking;

/** One tracked object in one frame. */
public final class TrackedObject {
    public final PitchPoint point;
    /**
     * True when the provider actually detected the object in the video at
     * this frame; false means the position is extrapolated / interpolated.
     * SkillCorner and IDSSE both carry this flag (SkillCorner `is_detected`,
     * DFL frame `M`); Metrica CSV has no such flag (always treated as detected).
     */
    public final boolean isDetected;
    /** Speed in m/s when the source supplies it (DFL frame `S`); null otherwise. */
    public final Double speedMps;
    /**
     * Producer confidence 0..1 for this position when the source supplies one
     * (a clip converted from a CV pipeline does); null when it does not.
     * A confident number is still not a measurement: {@link #isDetected} stays
     * the only flag statistics may trust.
     */
    public final Double confidence;

    public TrackedObject(PitchPoint point) {
        this(point, true, null, null);
    }

    public TrackedObject(PitchPoint point, boolean isDetected, Double speedMps) {
        this(point, isDetected, speedMps, null);
    }

    public TrackedObject(PitchPoint point, boolean isDetected, Double speedMps,
                         Double confidence) {
        this.point = point;
        this.isDetected = isDetected;
        this.speedMps = speedMps;
        this.confidence = confidence;
    }
}
