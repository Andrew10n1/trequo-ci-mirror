package com.pitchcraft.coach;

/**
 * The one pitch model (match search-and-import, 5 Dec 2026; see
 * docs/match-search/search-design-2026-12-05.md and RECORD-2026-12-05.md §4).
 *
 * <p>Every event source records positions in its own frame. All of them are normalised to this
 * one model ON IMPORT, here and nowhere else: a 120 x 80 pitch, the StatsBomb frame the app
 * already uses. Fixed pitch: the home team attacks toward x = 120 for the whole match. y is
 * measured from the touchline on the attacking team's left (y = 0) to the opposite touchline
 * (y = 80) — the same y-down convention StatsBomb uses. A goal is at (120, 40).
 *
 * <p>Event data is per-team attacking frame: every source so far (StatsBomb, 11footy, openplay)
 * records positions relative to the team in possession / the shooter, attacking toward +x.
 * On the fixed pitch the AWAY team's points are flipped with {@link #flip} — the same rule
 * as {@code StatsBombStore.fixedPoint} (x -&gt; 120 - x, y -&gt; 80 - y). Tracking data is
 * ABSOLUTE (both teams in one frame) and is never flipped; the tracking lane scales it only.
 *
 * <p>Pure Java on purpose: no Android classes, covered by a plain JUnit test with no
 * Robolectric runner. The JS mirror is js/match-search.js; the two must agree.
 */
final class PitchNormalizer {
    static final double PITCH_LENGTH = 120.0;
    static final double PITCH_WIDTH = 80.0;

    /** 11footy pitch in metres (README + VESTA_DATA_FORMAT.md, verified live 5 Dec 2026). */
    static final double FOOTY_LENGTH_M = 105.0;
    static final double FOOTY_WIDTH_M = 68.0;

    private PitchNormalizer() {
    }

    /** Clamp to the pitch, mirroring {@code StatsBombStore.clamp}. Null stays null. */
    static Double clamp(Double v, double max) {
        if (v == null) return null;
        return Math.min(max, Math.max(0.0, v.doubleValue()));
    }

    static double clamp(double v, double max) {
        return Math.min(max, Math.max(0.0, v));
    }

    /**
     * StatsBomb coordinates are already in the model frame: identity, clamped. The per-team
     * flip (away team) is the caller's job — see {@link #flip}.
     */
    static double[] fromStatsBomb(Double x, Double y) {
        if (x == null || y == null) return new double[]{Double.NaN, Double.NaN};
        return new double[]{clamp(x.doubleValue(), PITCH_LENGTH), clamp(y.doubleValue(), PITCH_WIDTH)};
    }

    /**
     * 11footy metres on a 105 x 68 pitch (verified live 5 Dec 2026): x_m runs 0 (shooter's own
     * goal line) to 105 (the goal attacked); y_m runs 0 (attacker's left touchline) to 68; the
     * attacked goal's centre is (105, 34). This is the per-team attacking frame, the same
     * convention as StatsBomb's, so the mapping is a scale — and the away-team flip, applied
     * by the caller with {@link #flip} when the shooting team is the away team.
     */
    static double[] from11Footy(Double xM, Double yM) {
        if (xM == null || yM == null) return new double[]{Double.NaN, Double.NaN};
        return new double[]{
                clamp(xM.doubleValue() * PITCH_LENGTH / FOOTY_LENGTH_M, PITCH_LENGTH),
                clamp(yM.doubleValue() * PITCH_WIDTH / FOOTY_WIDTH_M, PITCH_WIDTH)};
    }

    /**
     * 0–100 scale only (openplay, Wyscout). Scale is verified; ORIENTATION IS NOT: whether
     * y = 0 is the attacker's left touchline, and (for Wyscout) whether the frame is fixed or
     * per-team, are open questions for the adapter lanes (RECORD §4) — this method scales and
     * does not orient. The adapter applies {@link #flip} once its lane has verified the frame.
     */
    static double[] scale100(Double x, Double y) {
        if (x == null || y == null) return new double[]{Double.NaN, Double.NaN};
        return new double[]{
                clamp(x.doubleValue() * PITCH_LENGTH / 100.0, PITCH_LENGTH),
                clamp(y.doubleValue() * PITCH_WIDTH / 100.0, PITCH_WIDTH)};
    }

    /**
     * The away-team flip: a point in the per-team attacking frame becomes a point on the fixed
     * pitch (home attacks right). Same formula as {@code StatsBombStore.fixedPoint}.
     */
    static double[] flip(double x, double y) {
        return new double[]{PITCH_LENGTH - x, PITCH_WIDTH - y};
    }

    /** A point in the attacking frame, flipped when it belongs to the away team. */
    static double[] toFixed(double x, double y, boolean awayTeam) {
        return awayTeam ? flip(x, y) : new double[]{x, y};
    }
}
