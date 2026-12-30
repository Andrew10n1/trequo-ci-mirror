package com.pitchcraft.coach;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

/**
 * A transparent expected-threat grid computed by Trequo from a stored StatsBomb match
 * (review P2 "xT model"; 6 Dec 2026).
 *
 * <p>This is the published xT move model in its simplest form: for each pitch zone, the
 * shot probability, the move probability, the conversion rate and the move
 * distribution are estimated from the match's own located events, then the
 * value of a zone solves {@code xT = s*g + m * sum(T * xT)} by fixed-point
 * iteration, where the remaining {@code 1-s-m} is turnover/other (worth 0).
 * (Lane 4, 22 Dec 2026: {@code (1-s)} ignored turnovers and collapsed the
 * grid toward the mean conversion rate; see ExpectedThreat.) Cells with few actions are
 * smoothed towards the match average, so a single shot in an empty cell does not become a
 * certainty.
 *
 * <p>It is labelled Trequo-computed, not socceraction xT/VAEP: no external model, no trained
 * parameters, one match at a time. The grid carries its own sample counts and limitation line
 * because a single match cannot benchmark a team.
 */
final class ThreatModel {

    static final int COLS = 12;
    static final int ROWS = 8;
    static final int ITERATIONS = 24;
    static final double SHOT_PRIOR = 1.0;
    static final double GOAL_PRIOR = 5.0;
    static final double MOVE_PRIOR = 1.0;
    /** A cell is only called well-sampled in words at this many located actions. */
    static final int MIN_READ_ACTIONS = 10;

    static final class Grid {
        final double[][] value = new double[COLS][ROWS];
        final int[][] actions = new int[COLS][ROWS];
        final int[][] shots = new int[COLS][ROWS];
        final int[][] goals = new int[COLS][ROWS];
        int locatedEvents;
        int locatedShots;
        int locatedGoals;
        /** Located events refused: non-finite or outside the 120x80 frame. */
        int excludedInvalid;
        /** Events refused because their non-empty id was already counted once. */
        int excludedDuplicates;

        double zone(double x, double y) {
            if (!validPoint(x, y)) return Double.NaN;
            return value[col(x)][row(y)];
        }

        int sampleAt(double x, double y) {
            if (!validPoint(x, y)) return -1;
            return actions[col(x)][row(y)];
        }

        /** Positive when the second cell is more dangerous than the first. */
        double threatAdded(double x0, double y0, double x1, double y1) {
            return zone(x1, y1) - zone(x0, y0);
        }

        /**
         * The caption every graphic using this grid must show: method, sample size, and the
         * limit of reading one match.
         */
        String limitationLine(long matchId) {
            return limitationLine(matchId, false);
        }

        String limitationLine(long matchId, boolean german) {
            String line = german
                    ? String.format(Locale.ROOT,
                            "Von Trequo berechnetes xT aus %d verorteten Ereignissen und %d "
                                    + "Sch\u00fcssen in Spiel %d. D\u00fcnn besetzte Zellen werden zum "
                                    + "Spieldurchschnitt gegl\u00e4ttet; ein Spiel ist illustrativ, "
                                    + "kein Ma\u00dfstab.",
                            locatedEvents, locatedShots, matchId)
                    : String.format(Locale.ROOT,
                            "Trequo-computed xT from %d located events and %d shots in match %d. "
                                    + "Sparse cells are smoothed towards the match average; one match is "
                                    + "illustrative, not a benchmark.",
                            locatedEvents, locatedShots, matchId);
            if (locatedShots == 0) {
                line += german
                        ? " Keine verorteten Sch\u00fcsse: keine Bedrohung zitiert."
                        : " No located shots: no threat is quoted.";
            }
            if (excludedInvalid > 0 || excludedDuplicates > 0) {
                line += german
                        ? String.format(Locale.ROOT,
                                " Ausgeschlossen: %d ung\u00fcltig verortet, %d Duplikate.",
                                excludedInvalid, excludedDuplicates)
                        : String.format(Locale.ROOT,
                                " Excluded: %d invalidly located, %d duplicates.",
                                excludedInvalid, excludedDuplicates);
            }
            return line;
        }
    }

    private ThreatModel() {
    }

    /** A real point in the StatsBomb 120x80 frame; NaN/infinite/off-pitch is not a location. */
    static boolean validPoint(double x, double y) {
        return Double.isFinite(x) && Double.isFinite(y)
                && x >= 0 && x <= 120 && y >= 0 && y <= 80;
    }

    static int col(double x) {
        int c = (int) Math.floor(Math.max(0, Math.min(119.999, x)) / (120.0 / COLS));
        return Math.max(0, Math.min(COLS - 1, c));
    }

    static int row(double y) {
        int r = (int) Math.floor(Math.max(0, Math.min(79.999, y)) / (80.0 / ROWS));
        return Math.max(0, Math.min(ROWS - 1, r));
    }

    static Grid build(List<StatsBombStore.Event> events) {
        Grid grid = new Grid();
        if (events == null || events.isEmpty()) return grid;
        int[][] moves = new int[COLS * ROWS][COLS * ROWS];
        Set<String> seenIds = new HashSet<>();
        for (StatsBombStore.Event e : events) {
            if (e == null || !e.hasLocation()) continue;
            if (!validPoint(e.x, e.y)) {
                grid.excludedInvalid++;
                continue;
            }
            if (e.id != null && !e.id.isEmpty() && !seenIds.add(e.id)) {
                grid.excludedDuplicates++;
                continue;
            }
            int from = col(e.x) * ROWS + row(e.y);
            grid.actions[col(e.x)][row(e.y)]++;
            grid.locatedEvents++;
            if ("Shot".equals(e.type)) {
                grid.shots[col(e.x)][row(e.y)]++;
                grid.locatedShots++;
                if ("Goal".equals(e.outcome)) {
                    grid.goals[col(e.x)][row(e.y)]++;
                    grid.locatedGoals++;
                }
            } else if (e.endX != null && e.endY != null
                    && validPoint(e.endX, e.endY)
                    && (e.endX != 0 || e.endY != 0)) {
                // Null end = no recorded end (pressure, duel, ...), never a crash and
                // never a move; (0,0) stays the legacy absent-end sentinel.
                int to = col(e.endX) * ROWS + row(e.endY);
                if (to != from) moves[from][to]++;
            }
        }
        if (grid.locatedShots == 0) return grid; // no shots: values stay 0, nothing quoted
        int zones = COLS * ROWS;
        double priorShot = (grid.locatedShots + SHOT_PRIOR) / (grid.locatedEvents + 2 * SHOT_PRIOR);
        double priorGoal = (grid.locatedGoals + GOAL_PRIOR * 0.05)
                / (grid.locatedShots + GOAL_PRIOR);

        double[] shotProb = new double[zones];
        double[] moveProb = new double[zones];
        double[] conversion = new double[zones];
        int totalMoves = 0;
        for (int from = 0; from < zones; from++) {
            for (int to = 0; to < zones; to++) totalMoves += moves[from][to];
        }
        double priorMove = grid.locatedEvents == 0 ? 0.0
                : (double) totalMoves / grid.locatedEvents;
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                int z = c * ROWS + r;
                int a = grid.actions[c][r];
                int s = grid.shots[c][r];
                int g = grid.goals[c][r];
                shotProb[z] = (s + SHOT_PRIOR * priorShot) / (a + SHOT_PRIOR * 2);
                int zoneMoves = 0;
                for (int to = 0; to < zones; to++) zoneMoves += moves[z][to];
                moveProb[z] = (zoneMoves + SHOT_PRIOR * priorMove)
                        / (a + SHOT_PRIOR * 2);
                conversion[z] = (g + GOAL_PRIOR * priorGoal) / (s + GOAL_PRIOR);
            }
        }

        double[][] transition = new double[zones][zones];
        for (int from = 0; from < zones; from++) {
            int total = 0;
            for (int to = 0; to < zones; to++) total += moves[from][to];
            for (int to = 0; to < zones; to++) {
                transition[from][to] = (moves[from][to] + MOVE_PRIOR) / (total + MOVE_PRIOR * zones);
            }
        }

        double[] xt = new double[zones];
        for (int i = 0; i < zones; i++) xt[i] = shotProb[i] * conversion[i];
        for (int step = 0; step < ITERATIONS; step++) {
            double[] next = new double[zones];
            for (int from = 0; from < zones; from++) {
                double moveValue = 0;
                for (int to = 0; to < zones; to++) moveValue += transition[from][to] * xt[to];
                next[from] = shotProb[from] * conversion[from] + moveProb[from] * moveValue;
            }
            xt = next;
        }
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                grid.value[c][r] = Math.max(0, Math.min(1, xt[c * ROWS + r]));
            }
        }
        return grid;
    }

    /**
     * The busiest well-sampled cell of a threat grid, in football words, with its threat value
     * and action/shot counts. Empty when no cell has at least {@link #MIN_READ_ACTIONS}
     * located actions, or the match has no located shots, so a thin or shotless sample
     * never produces a claim.
     */
    static String threatRead(ThreatModel.Grid grid) {
        return threatRead(grid, false);
    }

    static String threatRead(ThreatModel.Grid grid, boolean german) {
        if (grid == null || grid.locatedShots == 0) return "";
        int bestC = -1;
        int bestR = -1;
        for (int c = 0; c < ThreatModel.COLS; c++) {
            for (int r = 0; r < ThreatModel.ROWS; r++) {
                if (grid.actions[c][r] < MIN_READ_ACTIONS) continue;
                if (bestC < 0 || grid.value[c][r] > grid.value[bestC][bestR]) {
                    bestC = c;
                    bestR = r;
                }
            }
        }
        if (bestC < 0 || grid.value[bestC][bestR] <= 0) return "";
        String threat = String.format(java.util.Locale.ROOT, "%.2f", grid.value[bestC][bestR]);
        if (german) {
            return "Trequo-Bedrohungsraster: die wertvollste gut besetzte Zone war "
                    + zoneName(bestC, bestR, true)
                    + " \u2014 Bedrohung " + threat
                    + " aus " + grid.actions[bestC][bestR] + " verorteten Aktionen, "
                    + grid.shots[bestC][bestR] + " davon Sch\u00fcsse.";
        }
        return "Trequo threat grid: the highest-value well-sampled zone was " + zoneName(bestC, bestR)
                + " — threat " + threat
                + " from " + grid.actions[bestC][bestR] + " located actions, "
                + grid.shots[bestC][bestR] + " of them shots.";
    }

    /**
     * A grid cell named in football words. Axes: col is x (pitch length,
     * so col names the third), row is y (pitch width, so row names the
     * channel). Channel side follows the StatsBomb y axis as plotted
     * attacking left-to-right; no tracking orientation is claimed.
     */
    static String zoneName(int col, int row) {
        return zoneName(col, row, false);
    }

    static String zoneName(int col, int row, boolean german) {
        if (german) {
            String channel = row < ThreatModel.ROWS / 3 ? "der linke Kanal"
                    : row >= ThreatModel.ROWS * 2 / 3 ? "der rechte Kanal" : "der zentrale Kanal";
            String third = col < ThreatModel.COLS / 3 ? "tief im eigenen Drittel"
                    : col >= ThreatModel.COLS * 2 / 3 ? "im Angriffsdrittel" : "im Mitteldrittel";
            return channel + ", " + third;
        }
        String channel = row < ThreatModel.ROWS / 3 ? "the left channel"
                : row >= ThreatModel.ROWS * 2 / 3 ? "the right channel" : "the central channel";
        String third = col < ThreatModel.COLS / 3 ? "deep in their own third"
                : col >= ThreatModel.COLS * 2 / 3 ? "in the attacking final third" : "in the middle third";
        return channel + ", " + third;
    }
}
