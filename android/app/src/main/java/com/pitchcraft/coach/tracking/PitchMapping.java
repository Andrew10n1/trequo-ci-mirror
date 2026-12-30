package com.pitchcraft.coach.tracking;

/**
 * Coordinate mapping: every source to the ONE canonical pitch model.
 *
 * Canonical model (see {@link PitchPoint}): metres, origin at the centre spot,
 * x in [-L/2, +L/2], y in [-W/2, +W/2], +y up on screen, home attacks +x in
 * period 1. Default pitch 105 x 68 m.
 *
 * Source systems — each verified live on 5 Dec 2026 (see the tracking lane
 * NOTES.md for the evidence; the cross-checks are kloppy's provider coordinate
 * systems and floodlight's DFL pitch template):
 *
 * - SkillCorner tracking / dynamic events / phases: centre-origin metres,
 *   y bottom-to-top. Already canonical up to the per-match pitch size:
 *   events/phases are "not scaled to standard pitch size" (README), so they
 *   are scaled from the match's own pitch_length/pitch_width to 105x68.
 * - Metrica CSV + EPTS + JSON events: normalised 0..1, origin TOP-LEFT,
 *   y increasing DOWNWARD, pitch 105x68 m.
 * - IDSSE (DFL/Sportec) tracking: centre-origin metres, y bottom-to-top.
 *   Already canonical up to pitch size.
 * - IDSSE (DFL/Sportec) events: origin BOTTOM-LEFT corner, x in [0, L],
 *   y in [0, W], y bottom-to-top. Kick-off sits at (52.5, 34.0) — the
 *   centre in that system — which is the check that pins the mapping.
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
public final class PitchMapping {

    /** Canonical pitch the app draws (105 x 68 m). */
    public static final Pitch CANONICAL = Pitch.STANDARD;

    private PitchMapping() {
    }

    /** One Metrica 0..1 point (u right, v down from the top-left corner). */
    public static final class MetricaPoint {
        public final double u;
        public final double v;

        public MetricaPoint(double u, double v) {
            this.u = u;
            this.v = v;
        }
    }

    /**
     * SkillCorner raw point -> canonical.
     * Raw is centre-origin metres on the match's own pitch; scale to the
     * canonical 105x68 so matches on differently-sized pitches still line up.
     * When the match pitch already is 105x68 this is the identity.
     */
    public static PitchPoint skillCornerToCanonical(double x, double y) {
        return skillCornerToCanonical(x, y, 105.0, 68.0);
    }

    public static PitchPoint skillCornerToCanonical(double x, double y,
                                                    double pitchLength, double pitchWidth) {
        return new PitchPoint(
                x * CANONICAL.lengthMeters / pitchLength,
                y * CANONICAL.widthMeters / pitchWidth);
    }

    /**
     * Metrica raw point (0..1, origin top-left, y down) -> canonical.
     * (0, 0) is the top-left corner, (1, 1) the bottom-right, (0.5, 0.5)
     * the kick-off spot — so (0.5, 0.5) must map to (0, 0).
     */
    public static PitchPoint metricaToCanonical(double u, double v) {
        return metricaToCanonical(u, v, 105.0, 68.0);
    }

    public static PitchPoint metricaToCanonical(double u, double v,
                                                double pitchLength, double pitchWidth) {
        return new PitchPoint((u - 0.5) * pitchLength, (0.5 - v) * pitchWidth);
    }

    /** Canonical point -> Metrica 0..1 (top-left origin, y down). Inverse of {@link #metricaToCanonical}. */
    public static MetricaPoint canonicalToMetrica(PitchPoint point) {
        return canonicalToMetrica(point, 105.0, 68.0);
    }

    public static MetricaPoint canonicalToMetrica(PitchPoint point,
                                                  double pitchLength, double pitchWidth) {
        return new MetricaPoint(
                point.x / pitchLength + 0.5,
                0.5 - point.y / pitchWidth);
    }

    /**
     * IDSSE / DFL event point -> canonical.
     * Raw is bottom-left origin, x in [0, L], y in [0, W], y bottom-to-top.
     * Kick-off (52.5, 34.0) maps to (0, 0) — the centre spot.
     */
    public static PitchPoint idsseEventToCanonical(double x, double y) {
        return idsseEventToCanonical(x, y, 105.0, 68.0);
    }

    public static PitchPoint idsseEventToCanonical(double x, double y,
                                                   double pitchLength, double pitchWidth) {
        return new PitchPoint(
                (x - pitchLength / 2.0) * CANONICAL.lengthMeters / pitchLength,
                (y - pitchWidth / 2.0) * CANONICAL.widthMeters / pitchWidth);
    }

    /**
     * IDSSE / DFL tracking point -> canonical.
     * Raw is centre-origin metres, y bottom-to-top — same axes as canonical,
     * scaled from the match's own pitch size.
     */
    public static PitchPoint idsseTrackingToCanonical(double x, double y) {
        return idsseTrackingToCanonical(x, y, 105.0, 68.0);
    }

    public static PitchPoint idsseTrackingToCanonical(double x, double y,
                                                      double pitchLength, double pitchWidth) {
        return new PitchPoint(
                x * CANONICAL.lengthMeters / pitchLength,
                y * CANONICAL.widthMeters / pitchWidth);
    }

    /**
     * Attack direction for a team in a period, given the home team's
     * period-1 direction. Teams swap ends at half-time.
     */
    public static AttackDirection attackDirection(TeamSide team, int period,
                                                  AttackDirection homeAttacksPeriod1) {
        AttackDirection homeDir = period == 1 ? homeAttacksPeriod1 : homeAttacksPeriod1.flipped();
        return team == TeamSide.HOME ? homeDir : homeDir.flipped();
    }

    /**
     * Flip a canonical point into the "attacking" frame for a team in a
     * period: after the flip, +x is always the direction the given team is
     * attacking. Used by overlays that are drawn relative to the attack
     * (e.g. pressing triggers in the attacking third).
     */
    public static PitchPoint toAttackingFrame(PitchPoint point, TeamSide team, int period,
                                              AttackDirection homeAttacksPeriod1) {
        AttackDirection dir = attackDirection(team, period, homeAttacksPeriod1);
        return dir == AttackDirection.PLUS_X ? point : new PitchPoint(-point.x, -point.y);
    }

    /** Distance in metres between two canonical points. */
    public static double distance(PitchPoint a, PitchPoint b) {
        return a.distanceTo(b);
    }

    /**
     * Parse a number that must be a finite coordinate.
     *
     * Java's `Double.parseDouble` accepts the literal "NaN" (non-null!) —
     * and Metrica writes exactly "NaN" for missing coordinates. A NaN
     * coordinate must be treated as missing, never mapped to a point.
     */
    public static Double parseFiniteDouble(String text) {
        if (text == null) return null;
        double value;
        try {
            value = Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
        return (Double.isNaN(value) || Double.isInfinite(value)) ? null : value;
    }
}
