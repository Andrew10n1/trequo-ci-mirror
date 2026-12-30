package com.pitchcraft.coach.tracking;

/** The pitch a match was played on, in canonical metres. */
public final class Pitch {
    public final double lengthMeters;
    public final double widthMeters;

    public Pitch() {
        this(105.0, 68.0);
    }

    public Pitch(double lengthMeters, double widthMeters) {
        this.lengthMeters = lengthMeters;
        this.widthMeters = widthMeters;
    }

    public double halfLength() {
        return lengthMeters / 2.0;
    }

    public double halfWidth() {
        return widthMeters / 2.0;
    }

    public boolean contains(PitchPoint point) {
        return point.x >= -halfLength() && point.x <= halfLength()
                && point.y >= -halfWidth() && point.y <= halfWidth();
    }

    public static final Pitch STANDARD = new Pitch(105.0, 68.0);

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Pitch)) return false;
        Pitch other = (Pitch) o;
        return Double.compare(lengthMeters, other.lengthMeters) == 0
                && Double.compare(widthMeters, other.widthMeters) == 0;
    }

    @Override
    public int hashCode() {
        int result = Double.hashCode(lengthMeters);
        result = 31 * result + Double.hashCode(widthMeters);
        return result;
    }
}
