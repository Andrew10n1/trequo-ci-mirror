package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pitch control from time-to-intercept: for each grid cell, how likely each team is to
 * reach the cell first. It follows the time-to-intercept idea behind published
 * physical pitch-control models (Spearman, 2018). The approach is the one named for
 * LaurieOnTracking in R20; the code is written here from the description. No code from
 * that project is copied, and its constants (reaction time, speed, steepness) are assumed
 * values to check against the paper before any number is quoted as that model's output.
 *
 * <p>For a player at distance d from a cell, time to intercept is
 * {@code reactionS + d / maxSpeedMps}. Each team's time for the cell is its fastest
 * player's. The probability that the home team controls the cell is a logistic function of
 * {@code awayTime - homeTime}, with steepness {@link #LAMBDA}.
 *
 * <p>Only observed (detected) players count. Positions are not extrapolated; the ball is
 * not used. Each result is a snapshot of one frame, and it carries that frame's number.
 *
 * <p>This is the stationary baseline. The replay surface uses
 * {@link PitchControlModel} (velocity-aware, coverage-gated readout); this
 * class remains for the viewer overlay and now carries the same observed
 * counts / sufficiency gate so a sparse freeze frame cannot be quoted as
 * pitch control from here either. Grid is capped like the elite model.
 */
public final class TimeToInterceptControl {

    /** Player reaction time before running starts, in seconds. */
    public static final double REACTION_S = 0.7;
    /** Assumed top speed used for every player, in m/s. A single constant, not per player. */
    public static final double MAX_SPEED_MPS = 5.0;
    /** Steepness of the logistic probability over the time difference (per second). */
    public static final double LAMBDA = 4.3;
    public static final int MAX_COLS = PitchControlModel.MAX_COLS;
    public static final int MAX_ROWS = PitchControlModel.MAX_ROWS;

    private TimeToInterceptControl() {
    }

    public static final class Grid {
        public final long frameIndex;
        public final int cols;
        public final int rows;
        /** Probability the home team controls each cell, row-major (row 0 at the bottom, y=-halfWidth). */
        public final double[][] homeProbability;
        /** Mean home control over the pitch: 0.5 is even, 1 means home controls everywhere. */
        public final double homeShare;
        /** Cells where the home team is more than 50% likely to be first. */
        public final int homeCells;
        public final int awayCells;
        public final int observedHome;
        public final int observedAway;
        /** Same gate as the elite model: enough, and not impossibly many. */
        public final boolean sufficient;

        Grid(long frameIndex, int cols, int rows, double[][] homeProbability, double homeShare,
             int homeCells, int awayCells, int observedHome, int observedAway) {
            this.frameIndex = frameIndex;
            this.cols = cols;
            this.rows = rows;
            this.homeProbability = homeProbability;
            this.homeShare = homeShare;
            this.homeCells = homeCells;
            this.awayCells = awayCells;
            this.observedHome = observedHome;
            this.observedAway = observedAway;
            this.sufficient = observedHome >= PitchControlModel.MIN_OBSERVED_PER_TEAM
                    && observedAway >= PitchControlModel.MIN_OBSERVED_PER_TEAM
                    && observedHome <= PitchControlModel.MAX_OBSERVED_PER_TEAM
                    && observedAway <= PitchControlModel.MAX_OBSERVED_PER_TEAM;
        }
    }

    /** Pitch control for {@code frame} on a {@code cols} x {@code rows} grid. */
    public static Grid compute(TrackingFrame frame, TrackedMatch match, int cols, int rows) {
        Pitch pitch = match == null ? Pitch.STANDARD : match.pitch;
        int c = Math.max(1, Math.min(MAX_COLS, cols));
        int r = Math.max(1, Math.min(MAX_ROWS, rows));
        List<PitchPoint> home = new ArrayList<>();
        List<PitchPoint> away = new ArrayList<>();
        if (frame != null && match != null) {
            for (Map.Entry<String, TrackedObject> e : frame.players.entrySet()) {
                TrackedPlayer meta = match.playerById(e.getKey());
                if (meta == null || e.getValue() == null || e.getValue().point == null
                        || !e.getValue().isDetected
                        || !Double.isFinite(e.getValue().point.x)
                        || !Double.isFinite(e.getValue().point.y)
                        || Math.abs(e.getValue().point.x)
                                > pitch.halfLength() + PitchControlModel.POSITION_MARGIN_M
                        || Math.abs(e.getValue().point.y)
                                > pitch.halfWidth() + PitchControlModel.POSITION_MARGIN_M) {
                    continue;
                }
                if (meta.team == TeamSide.HOME) home.add(e.getValue().point);
                else away.add(e.getValue().point);
            }
        }
        double[][] p = new double[r][c];
        double sum = 0;
        int homeCells = 0, awayCells = 0;
        for (int row = 0; row < r; row++) {
            double y = -pitch.halfWidth() + (row + 0.5) * pitch.widthMeters / r;
            for (int col = 0; col < c; col++) {
                double x = -pitch.halfLength() + (col + 0.5) * pitch.lengthMeters / c;
                PitchPoint cell = new PitchPoint(x, y);
                double value = cellProbability(home, away, cell);
                p[row][col] = value;
                sum += value;
                if (value > 0.5) homeCells++;
                else if (value < 0.5) awayCells++;
            }
        }
        long index = frame == null ? 0 : frame.frameIndex;
        return new Grid(index, c, r, p, sum / (c * r), homeCells, awayCells,
                home.size(), away.size());
    }

    /** Home team's control probability at one cell; 0.5 when either team has no observed player. */
    static double cellProbability(List<PitchPoint> home, List<PitchPoint> away, PitchPoint cell) {
        if (home.isEmpty() || away.isEmpty()) return 0.5;
        double homeT = Double.MAX_VALUE;
        for (PitchPoint h : home) homeT = Math.min(homeT, timeTo(h, cell));
        double awayT = Double.MAX_VALUE;
        for (PitchPoint a : away) awayT = Math.min(awayT, timeTo(a, cell));
        return 1.0 / (1.0 + Math.exp(-LAMBDA * (awayT - homeT)));
    }

    static double timeTo(PitchPoint player, PitchPoint cell) {
        return REACTION_S + player.distanceTo(cell) / MAX_SPEED_MPS;
    }
}
