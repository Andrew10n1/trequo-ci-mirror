package com.pitchcraft.coach.tracking;

/** One point on the canonical pitch, in metres from the centre spot. */
public final class PitchPoint {
    public final double x;
    public final double y;

    public PitchPoint(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public double distanceTo(PitchPoint other) {
        double dx = x - other.x;
        double dy = y - other.y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PitchPoint)) return false;
        PitchPoint other = (PitchPoint) o;
        return Double.compare(x, other.x) == 0 && Double.compare(y, other.y) == 0;
    }

    @Override
    public int hashCode() {
        int result = Double.hashCode(x);
        result = 31 * result + Double.hashCode(y);
        return result;
    }

    @Override
    public String toString() {
        return "PitchPoint(" + x + ", " + y + ")";
    }
}
