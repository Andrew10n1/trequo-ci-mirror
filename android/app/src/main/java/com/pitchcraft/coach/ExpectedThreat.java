package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Expected Threat (xT) — a possession-value model over imported StatsBomb open data
 * (audit item 3, 10 Dec 2026).
 *
 * <p>What was already there, and what was not: the app already had pass maps, shot maps
 * (xG-sized), heat grids, a pass network and pressing metrics, all counted from real
 * StatsBomb events ({@link StatsBombStore}, {@link StatsBombAnalysis},
 * {@link StatsBombPitchOverlays}). What it had no possession-value model: nothing said
 * whether a pass moved the team toward a goal. This class adds that, computed only
 * from the events actually imported on the device — never from a shipped constant
 * grid, and never from invented data.
 *
 * <p>Method (the standard xT recursion, Karun Singh's formulation): the pitch is a
 * 12 x 8 grid of 10 x 10-yard zones. For each zone the fit counts, from the imported
 * events, how often the team in possession shot from there, moved the ball, or
 * turned it over (incomplete pass), the mean StatsBomb xG of those shots, and
 * where moves starting there ended. The zone value is then
 * {@code V(z) = P(shot|z) * xG(z) + P(move|z) * sum_z' T(z->z') * V(z')},
 * with {@code P(shot)+P(move)+P(turnover)=1} and turnover worth 0, solved by
 * value iteration. (Lane 4, 22 Dec 2026: the previous {@code P(move)=1-P(shot)}
 * ignored turnovers, so the fixed point collapsed to ~mean xG in every zone —
 * holdout AUC 0.60 vs 0.77 for the corrected form on WC 2018 open data;
 * docs/vaep-xt-calibration-2026-12-22.md.) A completed pass or carry is worth
 * {@code V(end zone) - V(start zone)}; an incomplete pass forfeits
 * {@code V(start zone)} (possession lost); a shot is worth
 * {@code xG - V(zone)} (shooting instead of keeping the ball there). A team's xT
 * is the sum over its events; a player's xT is the sum over theirs.
 *
 * <p>Honest limits, stated in code and on screen:
 * <ul>
 *   <li>The grid is fitted on the imported matches on <i>this device</i>. With one
 *       match it is noisy; with the bundled sample alone (78 events) it is too thin
 *       to fit at all, and {@link Fit#available} is false with a reason. Import a
 *       full match (or several) and it fits. The fit always reports how many
 *       actions it was fitted on, so a number is never shown as if it came from a
 *       big corpus.</li>
 *   <li>Coordinates are the StatsBomb attacking frame (the possessing team always
 *       attacks toward x = 120), so one grid serves both teams. Callers plotting
 *       on the fixed pitch must pass fixed-pitch events, as the overlays do.</li>
 *   <li>Zones with no imported action have value 0 — no evidence, no value — not
 *       an interpolated guess.</li>
 *   <li>This is event-data xT, not tracking-data pitch control. Pitch control
 *       needs every player's off-ball position, which StatsBomb open event data
 *       does not contain; it is deliberately NOT built here. The closest honest
 *       substitute is {@link #zoneShare(List, String)}: each team's share of
 *       located events per zone — labelled event share, never control.</li>
 * </ul>
 *
 * <p>Source: StatsBomb Open Data (github.com/hudl/open-data), under the StatsBomb
 * Public Data User Agreement — not a CC licence. Pure Java, no Android classes.
 */
final class ExpectedThreat {

    /** Zones: 12 columns x 8 rows of 10 x 10 yards over the 120 x 80 pitch. */
    static final int COLS = 12;
    static final int ROWS = 8;
    static final int ZONES = COLS * ROWS;
    /**
     * D-07 floors: 96 zones cannot be fitted on one match. A grid needs at
     * least 5,000 located actions and 200 shots carrying provider xG,
     * pooled across imported matches; below that the fit refuses with
     * counts instead of presenting in-sample noise as a model.
     */
    static final int MIN_FIT_ACTIONS = 5000;
    static final int MIN_FIT_XG_SHOTS = 200;
    /** Dirichlet prior strength (pseudo-actions) toward global rates. */
    static final double SMOOTHING_ALPHA = 20.0;
    /** Value-iteration passes; convergence is checked each pass. */
    static final int MAX_ITERATIONS = 100;
    static final double CONVERGENCE = 1e-6;

    // External transfer check (2026-12-29, docs/xt-transfer-validation-
    // 2026-12-29.md): this shipped fit, trained on all 64 WC 2018 matches
    // (115,108 actions), scored goal-within-next-10-actions on matches it
    // never saw. Ranking transfers (AUC below); the absolute zone level
    // overstates that label rate, so V is a possession value, not a
    // calibrated goal probability. Youth/D-Jugend and other providers
    // (e.g. Wyscout, no xG) remain unvalidated.
    static final int XT_TRANSFER_MATCHES = 150;
    static final int XT_TRANSFER_ACTIONS = 281691;
    static final double XT_TRANSFER_AUC_MIN = 0.730;
    static final double XT_TRANSFER_AUC_MAX = 0.748;

    /** External transfer evidence line, same numbers EN+DE. */
    static String transferReading(boolean german) {
        if (german) {
            return "Externer Transfer-Check (Raster nur auf WM 2018 "
                    + "angepasst, nie auf den Testspielen): Tor innerhalb "
                    + "der nächsten 10 Aktionen, AUC 0,730-0,748 auf "
                    + XT_TRANSFER_MATCHES + " ungesehenen Spielen (EM 2024, "
                    + "La Liga 2020/21, Frauen-WM 2023; "
                    + XT_TRANSFER_ACTIONS + " Aktionen). Die Rangfolge "
                    + "trägt, das absolute Niveau überschätzt die "
                    + "Torrate — Zonenwert ist Besitzwert, keine "
                    + "kalibrierte Torwahrscheinlichkeit. Jugend/"
                    + "D-Jugend und andere Anbieter bleiben ungeprüft.";
        }
        return "External transfer check (grid fitted on WC 2018 only, "
                + "never on the test matches): goal within the next 10 "
                + "actions, AUC 0.730-0.748 on " + XT_TRANSFER_MATCHES
                + " unseen matches (Euro 2024, La Liga 2020/21, Women's "
                + "WC 2023; " + XT_TRANSFER_ACTIONS + " actions). Ranking "
                + "transfers, the absolute level overstates the goal "
                + "rate — a zone value is possession value, not a "
                + "calibrated goal probability. Youth/D-Jugend and other "
                + "providers remain unvalidated.";
    }

    /** One valued action: a pass or carry, or a shot, with its xT. */
    static final class ValuedPass {
        final String player;
        final int minute;
        final int second;
        final double startX;
        final double startY;
        final double endX;
        final double endY;
        final double value;
        final boolean complete;

        ValuedPass(String player, int minute, int second, double startX, double startY,
                   double endX, double endY, double value, boolean complete) {
            this.player = player == null ? "" : player;
            this.minute = minute;
            this.second = second;
            this.startX = startX;
            this.startY = startY;
            this.endX = endX;
            this.endY = endY;
            this.value = value;
            this.complete = complete;
        }
    }

    /** One player's xT total, most valuable first when sorted. */
    static final class PlayerXt {
        final String player;
        final double xt;
        final int actions;

        PlayerXt(String player, double xt, int actions) {
            this.player = player == null ? "" : player;
            this.xt = xt;
            this.actions = actions;
        }
    }

    /** One zone's share of a team's located events — event share, not pitch control. */
    static final class ZoneShare {
        final int col;
        final int row;
        final int count;
        final double share;

        ZoneShare(int col, int row, int count, double share) {
            this.col = col;
            this.row = row;
            this.count = count;
            this.share = share;
        }
    }

    /** A fitted xT grid, or the reason it could not be fitted. */
    static final class Fit {
        /** Zone values, row-major (row * COLS + col). All 0 when unavailable. */
        final double[] values;
        /** Located pass/carry/shot actions the grid was fitted on. */
        final int fitActions;
        /** Shots in the fit (their xG is the only shot value the grid uses). */
        final int fitShots;
        final boolean available;
        /** "" when available; the plain-language reason when not. */
        final String unavailableReason;
        /** Matches pooled into the fit; 1 = in-sample, labelled as such. */
        final int fitMatches;

        Fit(double[] values, int fitActions, int fitShots, boolean available, String reason) {
            this(values, fitActions, fitShots, available, reason, 1);
        }

        Fit(double[] values, int fitActions, int fitShots, boolean available,
                String reason, int fitMatches) {
            this.values = values == null ? new double[ZONES] : values.clone();
            this.fitActions = fitActions;
            this.fitShots = fitShots;
            this.available = available;
            this.unavailableReason = reason == null ? "" : reason;
            this.fitMatches = Math.max(0, fitMatches);
        }

        /**
         * The unavailable reason in the chosen language. The refusal is
         * rebuilt from the fit counts in German; any other reason text
         * (none exist today) falls back to the stored English rather
         * than being silently dropped.
         */
        String unavailableReason(boolean german) {
            if (!german || available
                    || !unavailableReason.startsWith("xT not fitted")) {
                return unavailableReason;
            }
            return "xT nicht angepasst: " + fitActions
                    + " verortete Aktionen (nötig " + MIN_FIT_ACTIONS
                    + ") und " + fitShots
                    + " Schüsse mit Anbieter-xG (nötig " + MIN_FIT_XG_SHOTS
                    + "), über importierte Spiele gepoolt. Ein Spiel ist "
                    + "In-Sample-Rauschen für 96 Zonen; mehr "
                    + "StatsBomb-Spiele importieren. Bis dahin wird keine "
                    + "xT-Zahl gezeigt.";
        }

        /** Honest fit label: pooled vs in-sample, with counts. */
        String fitLabel() {
            return fitLabel(false);
        }

        String fitLabel(boolean german) {
            if (!available) return unavailableReason(german);
            if (german) {
                return fitMatches > 1
                        ? "Raster über " + fitMatches
                                + " importierte Spiele gepoolt (" + fitActions
                                + " Aktionen, " + fitShots
                                + " xG-Schüsse, geglättet)."
                        : "Raster in-sample auf diesem einen Spiel angepasst ("
                                + fitActions + " Aktionen, " + fitShots
                                + " xG-Schüsse, geglättet)"
                                + " — beschreibend lesen, nicht über Spiele "
                                + "vergleichbar.";
            }
            return fitMatches > 1
                    ? "Grid pooled across " + fitMatches + " imported matches ("
                            + fitActions + " actions, " + fitShots + " xG shots, smoothed)."
                    : "Grid fitted in-sample on this one match (" + fitActions
                            + " actions, " + fitShots + " xG shots, smoothed)"
                            + " — read as descriptive, not comparable across matches.";
        }

        /**
         * Value of the zone containing (x, y); 0 outside the pitch, for a
         * non-finite point, or when unfit. The goal line (x=120) and
         * touchline (y=80) are on the pitch — VaepModel.onPitch admits
         * them, the importer clamps onto them, and zoneOf maps them to
         * the edge zone — so they take that edge zone's value, never a
         * fabricated 0 that would price a pass to the goal line as
         * losing all threat. A NaN point is unknown, not zone 0.
         */
        double valueAt(double x, double y) {
            if (!available) return 0.0;
            if (!Double.isFinite(x) || !Double.isFinite(y)
                    || x < 0.0 || x > StatsBombStore.PITCH_LENGTH
                    || y < 0.0 || y > StatsBombStore.PITCH_WIDTH) return 0.0;
            return values[zoneOf(x, y)];
        }

        /** Boundary rule stated wherever an xT total is read, EN+DE. */
        static String boundaryNote(boolean german) {
            return german
                    ? " Tor-/Seitenlinie (x=120 oder y=80) zählt als "
                            + "Randzone, nie als 0; Punkte außerhalb des "
                            + "Feldes oder nicht endlich bleiben unbewertet."
                    : " Goal-line/touchline points (x=120 or y=80) take "
                            + "their edge-zone value, never 0; off-pitch or "
                            + "non-finite points stay unvalued.";
        }

        /** Highest zone value in the grid; 0 when unfit. */
        double maxValue() {
            double max = 0.0;
            for (double v : values) max = Math.max(max, v);
            return max;
        }
    }

    /** Zone index for a pitch point; clamps onto the pitch. */
    static int zoneOf(double x, double y) {
        int col = (int) (Math.min(StatsBombStore.PITCH_LENGTH - 0.001,
                Math.max(0.0, x)) / (StatsBombStore.PITCH_LENGTH / COLS));
        int row = (int) (Math.min(StatsBombStore.PITCH_WIDTH - 0.001,
                Math.max(0.0, y)) / (StatsBombStore.PITCH_WIDTH / ROWS));
        return Math.min(ZONES - 1, Math.max(0, row * COLS + col));
    }

    /**
     * Fits the xT grid on the given events (both teams together — the attacking
     * frame is team-independent). Returns an unavailable fit, with a reason, when
     * there are fewer than {@link #MIN_FIT_ACTIONS} located pass/carry/shot
     * actions: a grid fitted on less is noise presented as a model.
     */
    static Fit fit(List<StatsBombStore.Event> events) {
        return fit(events, 1);
    }

    static Fit fit(List<StatsBombStore.Event> events, int matchCount) {
        int[] shots = new int[ZONES];
        int[] xgShots = new int[ZONES];
        double[] shotXg = new double[ZONES];
        int[] moves = new int[ZONES];
        int[] turnovers = new int[ZONES];
        double[][] transitions = new double[ZONES][ZONES];
        int actions = 0;
        int shotCount = 0;
        int xgShotCount = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !e.hasLocation()
                        || !VaepModel.onPitch(e.x, e.y)) continue;
                if ("Shot".equals(e.type)) {
                    int z = zoneOf(e.x, e.y);
                    shots[z]++;
                    // Unusable provider xG (non-finite, <=0, >1) is unknown:
                    // it must not enter the grid as 0, 1, or a NaN poison,
                    // and does not count toward the xG-shot floor.
                    if (usableShotXg(e)) {
                        shotXg[z] += e.xg.doubleValue();
                        xgShots[z]++;
                        xgShotCount++;
                    }
                    actions++;
                    shotCount++;
                } else if (("Pass".equals(e.type) || "Carry".equals(e.type))
                        && e.endX != null && e.endY != null
                        && VaepModel.onPitch(e.endX, e.endY)) {
                    // Only completed passes move the ball to the end zone; an
                    // incomplete pass ends possession where it started, so it is
                    // not a move to anywhere. Carries always end where they end.
                    boolean moved = "Carry".equals(e.type) || StatsBombStore.isCompletePass(e);
                    if (!moved) {
                        // Turnover: possession ends here, worth 0 in the
                        // recursion — counted so P(move) is not inflated.
                        turnovers[zoneOf(e.x, e.y)]++;
                        actions++;
                        continue;
                    }
                    int from = zoneOf(e.x, e.y);
                    int to = zoneOf(e.endX.doubleValue(), e.endY.doubleValue());
                    moves[from]++;
                    transitions[from][to] += 1.0;
                    actions++;
                }
            }
        }
        if (actions < MIN_FIT_ACTIONS || xgShotCount < MIN_FIT_XG_SHOTS) {
            // D-07 refusal with counts. Wyscout imports carry no xG, so a
            // Wyscout-only pool refuses here instead of degenerating to 0.
            return new Fit(new double[ZONES], actions, xgShotCount, false,
                    "xT not fitted: " + actions + " located actions (need "
                            + MIN_FIT_ACTIONS + ") and " + xgShotCount
                            + " shots with provider xG (need " + MIN_FIT_XG_SHOTS
                            + "), pooled across imported matches. One match is "
                            + "in-sample noise for 96 zones; import more StatsBomb "
                            + "matches. No xT number is shown until then.");
        }
        // D-07 smoothing: Dirichlet prior toward global rates, so sparse or
        // empty zones shrink to the pitch-wide rate instead of 0.
        int totalShots = 0, totalMoves = 0, totalTurnovers = 0;
        double totalXg = 0.0;
        double[] destMarginal = new double[ZONES];
        for (int z = 0; z < ZONES; z++) {
            totalShots += shots[z]; totalMoves += moves[z];
            totalTurnovers += turnovers[z]; totalXg += shotXg[z];
            for (int to = 0; to < ZONES; to++) destMarginal[to] += transitions[z][to];
        }
        int totalOutcomes = totalShots + totalMoves + totalTurnovers;
        double globalShotRate = totalOutcomes == 0 ? 0.0
                : (double) totalShots / totalOutcomes;
        double globalMoveRate = totalOutcomes == 0 ? 0.0
                : (double) totalMoves / totalOutcomes;
        // Mean over usable-xG shots only: unknown xG is not a recorded 0,
        // so it must not dilute the mean it never contributed to.
        double globalMeanXg = xgShotCount == 0 ? 0.0 : totalXg / xgShotCount;
        double[] shotProb = new double[ZONES];
        double[] moveProb = new double[ZONES];
        double[] meanXg = new double[ZONES];
        for (int z = 0; z < ZONES; z++) {
            int total = shots[z] + moves[z] + turnovers[z];
            shotProb[z] = (shots[z] + SMOOTHING_ALPHA * globalShotRate)
                    / (total + SMOOTHING_ALPHA);
            // P(shot)+P(move)+P(turnover)=1; turnover is worth 0, so
            // moveProb must NOT be 1-shotProb (that collapses the grid
            // to ~mean xG everywhere — lane 4 fix, see class Javadoc).
            moveProb[z] = (moves[z] + SMOOTHING_ALPHA * globalMoveRate)
                    / (total + SMOOTHING_ALPHA);
            meanXg[z] = (shotXg[z] + 5.0 * globalMeanXg) / (xgShots[z] + 5.0);
        }
        double[] values = new double[ZONES];
        for (int iter = 0; iter < MAX_ITERATIONS; iter++) {
            double[] next = new double[ZONES];
            double maxDelta = 0.0;
            for (int z = 0; z < ZONES; z++) {
                double moveValue = 0.0;
                {
                    // Transition smoothing toward the destination marginal.
                    double gamma = 10.0;
                    for (int to = 0; to < ZONES; to++) {
                        double prior = totalMoves == 0 ? 0.0
                                : destMarginal[to] / totalMoves;
                        double p = (transitions[z][to] + gamma * prior)
                                / (moves[z] + gamma);
                        if (p > 0) moveValue += p * values[to];
                    }
                }
                next[z] = shotProb[z] * meanXg[z] + moveProb[z] * moveValue;
                maxDelta = Math.max(maxDelta, Math.abs(next[z] - values[z]));
            }
            values = next;
            if (maxDelta < CONVERGENCE) break;
        }
        return new Fit(values, actions, xgShotCount, true, "", matchCount);
    }

    /**
     * D-07 pooled fit across every imported match on the device (truncated
     * samples excluded: their counts are the sample's). This is the fit
     * surfaces should use; fit(singleMatch) stays for tests and labels
     * itself in-sample.
     */
    static Fit fitPooled(List<StatsBombStore.Match> matches) {
        List<StatsBombStore.Event> all = new ArrayList<>();
        int used = 0;
        if (matches != null) {
            for (StatsBombStore.Match m : matches) {
                if (m == null || m.truncated || m.events == null || m.events.isEmpty()) continue;
                all.addAll(m.events);
                used++;
            }
        }
        return fit(all, used);
    }

    /**
     * D-07 validation of the pooled grid: split-half agreement (even/odd
     * matches fitted separately, action-weighted mean absolute zone
     * difference) plus leave-one-match-out jackknife zone intervals.
     * Refuses with counts when the pool or either half cannot fit — a
     * grid without a stability number is descriptive only. Event-data
     * xT, never pitch control.
     */
    static String validationReading(List<StatsBombStore.Match> matches) {
        return validationReading(matches, false);
    }

    static String validationReading(List<StatsBombStore.Match> matches,
                                    boolean german) {
        List<StatsBombStore.Match> usable = new ArrayList<>();
        if (matches != null) {
            for (StatsBombStore.Match m : matches) {
                if (m != null && !m.truncated && m.events != null
                        && !m.events.isEmpty()) usable.add(m);
            }
        }
        Fit pooled = fitPooled(usable);
        if (!pooled.available) {
            return german
                    ? "xT-Validierung nicht gezeigt: "
                            + pooled.unavailableReason(true)
                    : "xT validation not shown: " + pooled.unavailableReason;
        }
        if (usable.size() < 4) {
            return german
                    ? "xT-Validierung nicht gezeigt: " + usable.size()
                            + " gepoolte Spiele (nötig 4 für Split-Half + "
                            + "Jackknife). " + pooled.fitLabel(true)
                            + " Zonenwerte beschreibend lesen."
                    : "xT validation not shown: " + usable.size()
                            + " pooled matches (need 4 for split-half + jackknife). "
                            + pooled.fitLabel() + " Treat zone values as descriptive.";
        }
        List<StatsBombStore.Match> even = new ArrayList<>();
        List<StatsBombStore.Match> odd = new ArrayList<>();
        for (int i = 0; i < usable.size(); i++) {
            (i % 2 == 0 ? even : odd).add(usable.get(i));
        }
        Fit fitEven = fitPooled(even);
        Fit fitOdd = fitPooled(odd);
        if (!fitEven.available || !fitOdd.available) {
            Fit failedHalf = !fitEven.available ? fitEven : fitOdd;
            return german
                    ? "xT-Validierung nicht gezeigt: eine Split-Hälfte "
                            + "lässt sich nicht anpassen ("
                            + failedHalf.unavailableReason(true)
                            + "). " + pooled.fitLabel(true)
                    : "xT validation not shown: a split half cannot fit ("
                            + failedHalf.unavailableReason
                            + "). " + pooled.fitLabel();
        }
        // Action-weighted split-half disagreement over zones.
        double[] zoneActions = new double[ZONES];
        double totalActions = 0;
        for (StatsBombStore.Match m : usable) {
            for (StatsBombStore.Event e : m.events) {
                if (e == null || !e.hasLocation()
                        || !VaepModel.onPitch(e.x, e.y)) continue;
                if (!"Shot".equals(e.type) && !"Pass".equals(e.type)
                        && !"Carry".equals(e.type)) continue;
                zoneActions[zoneOf(e.x, e.y)]++;
                totalActions++;
            }
        }
        double weightedDiff = 0;
        double maxDiff = 0;
        for (int z = 0; z < ZONES; z++) {
            double diff = Math.abs(fitEven.values[z] - fitOdd.values[z]);
            maxDiff = Math.max(maxDiff, diff);
            if (totalActions > 0) {
                weightedDiff += diff * zoneActions[z] / totalActions;
            }
        }
        // Leave-one-match-out jackknife: per-zone standard error.
        int n = usable.size();
        double[][] loo = new double[n][];
        int looFits = 0;
        for (int i = 0; i < n; i++) {
            List<StatsBombStore.Match> rest = new ArrayList<>(usable);
            rest.remove(i);
            Fit f = fitPooled(rest);
            if (f.available) {
                loo[i] = f.values;
                looFits++;
            }
        }
        double meanSe = 0;
        double maxHalfWidth = 0;
        if (looFits >= 3) {
            for (int z = 0; z < ZONES; z++) {
                double mean = 0;
                for (int i = 0; i < n; i++) {
                    if (loo[i] != null) mean += loo[i][z];
                }
                mean /= looFits;
                double var = 0;
                for (int i = 0; i < n; i++) {
                    if (loo[i] != null) {
                        var += (loo[i][z] - mean) * (loo[i][z] - mean);
                    }
                }
                double se = Math.sqrt((looFits - 1) * var / looFits);
                meanSe += se / ZONES;
                maxHalfWidth = Math.max(maxHalfWidth, 1.96 * se);
            }
        }
        if (german) {
            return "xT-Raster-Validierung auf " + n
                    + " gepoolten Spielen: Split-Half aktionsgewichtete "
                    + "mittlere |Zonendifferenz| " + de4(weightedDiff)
                    + " (max. Zone " + de4(maxDiff)
                    + "); Leave-one-match-out-Jackknife mittlerer "
                    + "Zonen-Standardfehler " + de4(meanSe)
                    + ", breiteste ca. 95%-Halbbreite " + de4(maxHalfWidth)
                    + " über " + looFits + " Neuanpassungen. "
                    + pooled.fitLabel(true)
                    + " Ereignisdaten-xT, keine Pitch Control. "
                    + transferReading(true);
        }
        return "xT grid validation on " + n + " pooled matches: split-half "
                + "action-weighted mean |zone difference| "
                + String.format(Locale.ROOT, "%.4f", weightedDiff)
                + " (max zone " + String.format(Locale.ROOT, "%.4f", maxDiff)
                + "); leave-one-match-out jackknife mean zone SE "
                + String.format(Locale.ROOT, "%.4f", meanSe)
                + ", widest approx 95% half-width "
                + String.format(Locale.ROOT, "%.4f", maxHalfWidth)
                + " over " + looFits + " refits. " + pooled.fitLabel()
                + " Event-data xT, not pitch control. "
                + transferReading(false);
    }

    /**
     * The xT value of one event under a fit: a completed pass/carry gains the
     * value it moved the ball through; an incomplete pass loses the value of
     * where it started; a shot gains its xG over the value of shooting from
     * there. Anything else is not a possession-value action: 0.
     */
    /**
     * True when this event can actually be valued: a fitted grid, a
     * located pass/carry/shot, an end point for a completed move, and
     * provider xG for a shot. Everything else is missing data, not a
     * zero — in particular a shot without provider xG is unknown, not
     * an xG of exactly 0. {@link VaepXtCoverage} counts the reasons.
     */
    static boolean isValued(Fit fit, StatsBombStore.Event e) {
        if (fit == null || !fit.available || e == null || !e.hasLocation()
                || !VaepModel.onPitch(e.x, e.y)) {
            return false;
        }
        if ("Shot".equals(e.type)) {
            return usableShotXg(e);
        }
        if ("Carry".equals(e.type)
                || ("Pass".equals(e.type)
                        && StatsBombStore.isCompletePass(e))) {
            return e.endX != null && e.endY != null
                    && VaepModel.onPitch(e.endX, e.endY);
        }
        // An incomplete pass is valued from its start zone alone.
        return "Pass".equals(e.type);
    }

    /** Provider xG a shot can be valued/fitted on: finite, in (0,1]. */
    static boolean usableShotXg(StatsBombStore.Event e) {
        return e != null && e.xg != null && Double.isFinite(e.xg)
                && e.xg.doubleValue() > 0.0 && e.xg.doubleValue() <= 1.0;
    }

    static double valueOf(Fit fit, StatsBombStore.Event e) {
        if (!isValued(fit, e)) return 0.0;
        if ("Shot".equals(e.type)) {
            return Math.max(0.0, e.xg.doubleValue()) - fit.valueAt(e.x, e.y);
        }
        if ("Pass".equals(e.type) || "Carry".equals(e.type)) {
            if (!StatsBombStore.isCompletePass(e) && "Pass".equals(e.type)) {
                return -fit.valueAt(e.x, e.y);
            }
            if (e.endX == null || e.endY == null) return 0.0;
            return fit.valueAt(e.endX.doubleValue(), e.endY.doubleValue())
                    - fit.valueAt(e.x, e.y);
        }
        return 0.0;
    }

    /** A team's total xT under a fit; 0 when the fit is unavailable. */
    static double teamXt(Fit fit, List<StatsBombStore.Event> events, String team) {
        if (fit == null || !fit.available || events == null || team == null) return 0.0;
        double total = 0.0;
        for (StatsBombStore.Event e : events) {
            if (e == null || !team.equals(e.team)) continue;
            total += valueOf(fit, e);
        }
        return total;
    }

    /** Per-player xT for one team, most valuable first. Empty when unfit. */
    static List<PlayerXt> playerXt(Fit fit, List<StatsBombStore.Event> events, String team) {
        List<PlayerXt> out = new ArrayList<>();
        if (fit == null || !fit.available || events == null || team == null) return out;
        Map<String, double[]> byPlayer = new LinkedHashMap<>();
        for (StatsBombStore.Event e : events) {
            if (e == null || !team.equals(e.team) || !isValued(fit, e)) continue;
            // Actions counts valued actions only, and unnamed players
            // stay as "(unnamed)" so player totals still sum to teamXt.
            String player = e.player == null || e.player.isEmpty()
                    ? "(unnamed)" : e.player;
            double v = valueOf(fit, e);
            double[] acc = byPlayer.get(player);
            if (acc == null) {
                acc = new double[]{0.0, 0.0};
                byPlayer.put(player, acc);
            }
            acc[0] += v;
            acc[1] += 1.0;
        }
        for (Map.Entry<String, double[]> entry : byPlayer.entrySet()) {
            out.add(new PlayerXt(entry.getKey(), entry.getValue()[0], (int) entry.getValue()[1]));
        }
        Collections.sort(out, new Comparator<PlayerXt>() {
            @Override
            public int compare(PlayerXt a, PlayerXt b) {
                return Double.compare(b.xt, a.xt);
            }
        });
        return out;
    }

    /**
     * A team's most valuable completed passes/carries, most valuable first.
     * Only completed moves: an incomplete pass has no end zone to value.
     */
    static List<ValuedPass> topPasses(Fit fit, List<StatsBombStore.Event> events,
                                      String team, int limit) {
        List<ValuedPass> out = new ArrayList<>();
        if (fit == null || !fit.available || events == null || team == null) return out;
        for (StatsBombStore.Event e : events) {
            if (e == null || !team.equals(e.team) || !isValued(fit, e)
                    || e.endX == null || e.endY == null) continue;
            if (!"Pass".equals(e.type) && !"Carry".equals(e.type)) continue;
            if ("Pass".equals(e.type) && !StatsBombStore.isCompletePass(e)) continue;
            out.add(new ValuedPass(e.player, e.minute, e.second, e.x, e.y,
                    e.endX.doubleValue(), e.endY.doubleValue(), valueOf(fit, e), true));
        }
        Collections.sort(out, new Comparator<ValuedPass>() {
            @Override
            public int compare(ValuedPass a, ValuedPass b) {
                return Double.compare(b.value, a.value);
            }
        });
        if (limit > 0 && out.size() > limit) return new ArrayList<>(out.subList(0, limit));
        return out;
    }

    /**
     * Event share per 6 x 4 zone for one team: where its located events happened.
     * This is territory as <i>event share</i> — the honest substitute while there
     * is no tracking data. It is NOT pitch control: control needs every player's
     * off-ball position, which StatsBomb open event data does not contain.
     */
    static List<ZoneShare> zoneShare(List<StatsBombStore.Event> events, String team) {
        List<ZoneShare> out = new ArrayList<>();
        int cols = StatsBombStore.HEAT_COLS;
        int rows = StatsBombStore.HEAT_ROWS;
        int[] counts = new int[cols * rows];
        int located = 0;
        if (events != null && team != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !team.equals(e.team) || !e.hasLocation()
                        || !VaepModel.onPitch(e.x, e.y)) continue;
                located++;
                int col = Math.min(cols - 1, (int) (e.x / (StatsBombStore.PITCH_LENGTH / cols)));
                int row = Math.min(rows - 1, (int) (e.y / (StatsBombStore.PITCH_WIDTH / rows)));
                counts[row * cols + col]++;
            }
        }
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int n = counts[row * cols + col];
                out.add(new ZoneShare(col, row, n, located == 0 ? 0.0 : (double) n / located));
            }
        }
        return out;
    }

    /** German decimal comma for a 4-decimal validation figure. */
    private static String de4(double v) {
        return String.format(Locale.ROOT, "%.4f", v).replace('.', ',');
    }

    /** One line on a team's xT: the total and the most valuable player. */
    static String reading(Fit fit, List<StatsBombStore.Event> events, String team) {
        return reading(fit, events, team, false);
    }

    static String reading(Fit fit, List<StatsBombStore.Event> events, String team,
                          boolean german) {
        if (fit == null || !fit.available) {
            if (fit == null) {
                return german ? "Kein xT-Raster angepasst."
                        : "No xT grid fitted.";
            }
            return fit.unavailableReason(german);
        }
        List<PlayerXt> players = playerXt(fit, events, team);
        String total = String.format(Locale.ROOT, "%.2f", teamXt(fit, events, team));
        if (german) {
            String deTotal = total.replace('.', ',');
            String deTeam = team == null ? "Dieses Team" : team;
            if (players.isEmpty()) {
                return deTeam + " erzeugte " + deTotal + " xT. "
                        + fit.fitLabel(true) + Fit.boundaryNote(true);
            }
            PlayerXt deTop = players.get(0);
            return deTeam + " erzeugte " + deTotal + " xT — am meisten von "
                    + deTop.player + " ("
                    + String.format(Locale.ROOT, "%.2f", deTop.xt)
                            .replace('.', ',')
                    + "). " + fit.fitLabel(true)
                            + Fit.boundaryNote(true);
        }
        if (players.isEmpty()) return (team == null ? "This team" : team) + " created " + total
                + " xT. " + fit.fitLabel() + Fit.boundaryNote(false);
        PlayerXt top = players.get(0);
        return (team == null ? "This team" : team) + " created " + total + " xT — most from "
                + top.player + " (" + String.format(Locale.ROOT, "%.2f", top.xt) + "). "
                + fit.fitLabel() + Fit.boundaryNote(false);
    }

    /** Map of zone index -> value, for the overlay; empty when unfit. */
    static Map<Integer, Double> zoneValues(Fit fit) {
        Map<Integer, Double> out = new HashMap<>();
        if (fit == null || !fit.available) return out;
        for (int z = 0; z < ZONES; z++) if (fit.values[z] > 0) out.put(z, fit.values[z]);
        return out;
    }
}
