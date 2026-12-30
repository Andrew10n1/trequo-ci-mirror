package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Predictive engine (lane 8, 22 Dec 2026): calibrated match-outcome
 * probabilities, player-development forecast, and load-risk flags —
 * the three forecasts Trequo explicitly did not have ("no Elo/prior on
 * device", {@link StatsBombAnalysis}).
 *
 * <p>Match model: Elo ratings (goal-margin multiplier, yearly decay
 * toward the mean) mapped to Dixon–Coles-corrected Poisson goal rates.
 * Constants were selected on StatsBomb Open Data World Cup 2018 +
 * Euro 2020 (115 matches) and checked out-of-sample on World Cup 2022 +
 * Euro 2024 (115 matches, walk-forward): log-loss 1.072 vs 1.108 for
 * base rates, Brier 0.648, RPS 0.223, ECE 0.012, 80% total-goals
 * interval coverage 0.83. That is tournament national-team football;
 * club/youth transfer is ASSUMED until the in-engine walk-forward
 * calibration ({@link #calibrate}) is run on the owner's own pool —
 * the surface must show that calibration line beside any probability.
 * Probabilities carry an interval from rating uncertainty; teams with
 * under {@link #MIN_MATCHES} rated matches are refused, not guessed.
 *
 * <p>Load flags are heuristics (ASSUMED), never medical claims: they
 * say "look at this", never "this player will be injured". Retention
 * forecasting already exists ({@link RetentionForecast}) and is not
 * duplicated here. Pure Java.
 */
final class PredictiveEngine {

    private PredictiveEngine() {}

    // Selected on WC2018+Euro2020, OOS-checked WC2022+Euro2024 (see class doc).
    static final double K = 25.0;
    static final double BETA = 0.70;      // log goal-rate per 400 Elo
    static final double MU = 1.32;        // mean goals per team
    static final double RHO = -0.05;      // Dixon-Coles low-score correction
    static final double DECAY_PER_YEAR = 0.10;
    static final double HOME_ELO = 0.0;   // tournament data: nominal home; club use must set +65 ASSUMED
    static final int MIN_MATCHES = 5;
    static final int MIN_CALIBRATION_MATCHES = 30;

    static final class Result {
        final String home, away;
        final int homeGoals, awayGoals;
        final double epochDay;
        Result(String home, String away, int homeGoals, int awayGoals, double epochDay) {
            this.home = home; this.away = away;
            this.homeGoals = homeGoals; this.awayGoals = awayGoals;
            this.epochDay = epochDay;
        }
    }

    static final class Ratings {
        final Map<String, Double> elo = new LinkedHashMap<>();
        final Map<String, Integer> played = new LinkedHashMap<>();
        double lastDay = Double.NaN;
        double rating(String team) {
            Double v = elo.get(team);
            return v == null ? 1500.0 : v;
        }
        int matches(String team) {
            Integer v = played.get(team);
            return v == null ? 0 : v;
        }
    }

    /** A result the ratings may learn from; anything else is refused, never guessed. */
    static boolean usable(Result m) {
        return m != null && m.home != null && m.away != null
                && !m.home.trim().isEmpty() && !m.away.trim().isEmpty()
                && !m.home.equals(m.away)
                && m.homeGoals >= 0 && m.awayGoals >= 0
                && Double.isFinite(m.epochDay);
    }

    /** Apply one result: decay first (time since last result), then Elo update. */
    static void apply(Ratings r, Result m) {
        if (r == null || !usable(m)) return;
        if (!Double.isNaN(r.lastDay) && m.epochDay > r.lastDay) {
            double years = (m.epochDay - r.lastDay) / 365.25;
            if (years > 0.05) {
                double f = Math.exp(-DECAY_PER_YEAR * years);
                for (Map.Entry<String, Double> e : r.elo.entrySet()) {
                    e.setValue(1500.0 + (e.getValue() - 1500.0) * f);
                }
            }
        }
        r.lastDay = Math.max(Double.isNaN(r.lastDay) ? m.epochDay : r.lastDay, m.epochDay);
        double eh = r.rating(m.home), ea = r.rating(m.away);
        double expected = 1.0 / (1.0 + Math.pow(10.0, -(eh - ea + HOME_ELO) / 400.0));
        double score = m.homeGoals > m.awayGoals ? 1.0 : m.homeGoals == m.awayGoals ? 0.5 : 0.0;
        int gd = Math.abs(m.homeGoals - m.awayGoals);
        double mult = gd <= 1 ? 1.0 : gd == 2 ? 1.5 : (11.0 + gd) / 8.0;
        double delta = K * mult * (score - expected);
        r.elo.put(m.home, eh + delta);
        r.elo.put(m.away, ea - delta);
        r.played.put(m.home, r.matches(m.home) + 1);
        r.played.put(m.away, r.matches(m.away) + 1);
    }

    /** Usable results only, oldest first; invalid entries never reach the sort. */
    private static List<Result> usableSorted(List<Result> history) {
        List<Result> sorted = new ArrayList<>();
        if (history != null) {
            for (Result m : history) if (usable(m)) sorted.add(m);
        }
        sorted.sort((a, b) -> Double.compare(a.epochDay, b.epochDay));
        return sorted;
    }

    static Ratings rate(List<Result> history) {
        Ratings r = new Ratings();
        for (Result m : usableSorted(history)) apply(r, m);
        return r;
    }

    private static double clampRate(double lambda) {
        return Math.max(0.0, Math.min(10.0, lambda));
    }

    private static double poisson(int k, double lambda) {
        double p = Math.exp(-lambda);
        for (int i = 1; i <= k; i++) p *= lambda / i;
        return p;
    }

    /** W/D/L probabilities from goal rates, Dixon–Coles corrected, normalised. */
    static double[] outcomeProbabilities(double lambdaHome, double lambdaAway) {
        if (!Double.isFinite(lambdaHome) || !Double.isFinite(lambdaAway)
                || lambdaHome < 0 || lambdaAway < 0
                || lambdaHome > 10.0 || lambdaAway > 10.0) {
            return new double[]{Double.NaN, Double.NaN, Double.NaN};
        }
        double[] p = new double[3];
        for (int i = 0; i <= 10; i++) {
            for (int j = 0; j <= 10; j++) {
                double v = poisson(i, lambdaHome) * poisson(j, lambdaAway);
                if (i == 0 && j == 0) v *= 1.0 - lambdaHome * lambdaAway * RHO;
                else if (i == 0 && j == 1) v *= 1.0 + lambdaHome * RHO;
                else if (i == 1 && j == 0) v *= 1.0 + lambdaAway * RHO;
                else if (i == 1 && j == 1) v *= 1.0 - RHO;
                p[i > j ? 0 : i == j ? 1 : 2] += v;
            }
        }
        double s = p[0] + p[1] + p[2];
        return new double[]{p[0] / s, p[1] / s, p[2] / s};
    }

    static final class Forecast {
        boolean valid;
        String reasonEn = "", reasonDe = "";
        String home = "", away = "";
        double eloHome, eloAway;
        int homeMatches, awayMatches;
        double lambdaHome, lambdaAway;
        double pHome, pDraw, pAway;
        /** Interval on pHome from ±1 SE of the Elo difference (stated approx). */
        double pHomeLow, pHomeHigh;
        int goalsLow80, goalsHigh80;
        String line(boolean german) {
            if (!valid) return german ? reasonDe : reasonEn;
            return String.format(Locale.ROOT, german
                    ? "%s (Elo %.0f, n=%d) – %s (Elo %.0f, n=%d): Sieg %.0f%% [%.0f–%.0f], Remis %.0f%%, Niederlage %.0f%% · erwartete Tore %.2f–%.2f, 80%%-Intervall gesamt %d–%d Tore. Turnier-kalibriert; Vereins-/Jugendübertrag ASSUMED."
                    : "%s (Elo %.0f, n=%d) – %s (Elo %.0f, n=%d): win %.0f%% [%.0f–%.0f], draw %.0f%%, loss %.0f%% · expected goals %.2f–%.2f, 80%% interval %d–%d total goals. Tournament-calibrated; club/youth transfer ASSUMED.",
                    home, eloHome, homeMatches, away, eloAway, awayMatches,
                    pHome * 100, pHomeLow * 100, pHomeHigh * 100, pDraw * 100, pAway * 100,
                    lambdaHome, lambdaAway, goalsLow80, goalsHigh80);
        }
    }

    /**
     * Forecast from ratings. Rating SE approx 200/sqrt(matches) Elo per
     * team (stated approximation); the pHome interval shifts the Elo
     * difference by ±1 combined SE. Refuses under MIN_MATCHES per team.
     */
    static Forecast forecast(Ratings r, String home, String away) {
        Forecast f = new Forecast();
        f.home = home == null ? "" : home;
        f.away = away == null ? "" : away;
        f.homeMatches = r == null ? 0 : r.matches(f.home);
        f.awayMatches = r == null ? 0 : r.matches(f.away);
        if (r == null || f.home.isEmpty() || f.away.isEmpty()
                || f.home.equals(f.away)
                || f.homeMatches < MIN_MATCHES || f.awayMatches < MIN_MATCHES) {
            f.valid = false;
            f.reasonEn = "Forecast refused: " + f.home + " n=" + f.homeMatches + ", " + f.away
                    + " n=" + f.awayMatches + " rated matches (need " + MIN_MATCHES + " each).";
            f.reasonDe = "Prognose verweigert: " + f.home + " n=" + f.homeMatches + ", " + f.away
                    + " n=" + f.awayMatches + " gewertete Spiele (" + MIN_MATCHES + " je Team nötig).";
            return f;
        }
        f.eloHome = r.rating(f.home);
        f.eloAway = r.rating(f.away);
        if (!Double.isFinite(f.eloHome) || !Double.isFinite(f.eloAway)) {
            f.valid = false;
            f.reasonEn = "Forecast refused: a rating is not a finite number.";
            f.reasonDe = "Prognose verweigert: Eine Wertung ist keine endliche Zahl.";
            return f;
        }
        double d = (f.eloHome - f.eloAway + HOME_ELO) / 400.0;
        f.lambdaHome = MU * Math.exp(BETA * d);
        f.lambdaAway = MU * Math.exp(-BETA * d);
        double[] p = outcomeProbabilities(f.lambdaHome, f.lambdaAway);
        if (!Double.isFinite(p[0]) || !Double.isFinite(p[1]) || !Double.isFinite(p[2])) {
            // Extreme Elo gap (or corrupted imported ratings) pushes a goal
            // rate past the model's stated range: refuse with the reason
            // instead of rendering a valid-looking "win NaN%".
            f.valid = false;
            f.reasonEn = "Forecast refused: rating gap is outside the model's range (expected goals "
                    + String.format(Locale.ROOT, "%.2f-%.2f", f.lambdaHome, f.lambdaAway)
                    + "); no probability is shown rather than an extrapolated one.";
            f.reasonDe = "Prognose verweigert: Wertungsabstand außerhalb des Modellbereichs (erwartete Tore "
                    + String.format(Locale.ROOT, "%.2f-%.2f", f.lambdaHome, f.lambdaAway)
                    + "); es wird keine Wahrscheinlichkeit gezeigt statt einer extrapolierten.";
            return f;
        }
        f.pHome = p[0]; f.pDraw = p[1]; f.pAway = p[2];
        double seDiff = Math.sqrt(Math.pow(200.0 / Math.sqrt(f.homeMatches), 2)
                + Math.pow(200.0 / Math.sqrt(f.awayMatches), 2));
        double dLow = (f.eloHome - f.eloAway + HOME_ELO - seDiff) / 400.0;
        double dHigh = (f.eloHome - f.eloAway + HOME_ELO + seDiff) / 400.0;
        // Interval endpoints clamp goal rates to the model's stated range
        // instead of going NaN on a large-but-valid gap; the point estimate
        // above already refused anything outside that range.
        f.pHomeLow = outcomeProbabilities(clampRate(MU * Math.exp(BETA * dLow)),
                clampRate(MU * Math.exp(-BETA * dLow)))[0];
        f.pHomeHigh = outcomeProbabilities(clampRate(MU * Math.exp(BETA * dHigh)),
                clampRate(MU * Math.exp(-BETA * dHigh)))[0];
        double lambdaTotal = f.lambdaHome + f.lambdaAway;
        double cdf = 0;
        f.goalsLow80 = 0; f.goalsHigh80 = 10;
        boolean lowSet = false;
        for (int k = 0; k <= 15; k++) {
            cdf += poisson(k, lambdaTotal);
            if (!lowSet && cdf >= 0.10) { f.goalsLow80 = k; lowSet = true; }
            if (cdf >= 0.90) { f.goalsHigh80 = k; break; }
        }
        f.valid = true;
        return f;
    }

    /**
     * Transfer verdict for a new pool (club/youth included). A point
     * estimate beating base rates at n=30 is noise until the paired
     * per-match log-loss difference excludes zero, so the verdict
     * separates "showable, provisional" from "confirmed on this pool".
     */
    enum CalibrationVerdict {
        NOT_READABLE, WORSE_THAN_BASE_RATES, INCONCLUSIVE, CONFIRMED
    }

    /** One reliability-diagram bucket over the 3n outcome probabilities. */
    static final class ReliabilityBucket {
        final double low, high;
        final int count;
        final double meanPred, observedRate;
        /** Wilson 95% interval for the observed rate. */
        final double rateLow, rateHigh;
        ReliabilityBucket(double low, double high, int count,
                double meanPred, double observedRate,
                double rateLow, double rateHigh) {
            this.low = low; this.high = high; this.count = count;
            this.meanPred = meanPred; this.observedRate = observedRate;
            this.rateLow = rateLow; this.rateHigh = rateHigh;
        }
        double calibrationGap() { return Math.abs(meanPred - observedRate); }
    }

    static final class Calibration {
        boolean valid;
        int n;
        double logLoss = Double.NaN, brier = Double.NaN, rps = Double.NaN, ece = Double.NaN;
        double baseLogLoss = Double.NaN;
        /** 1 - logLoss/baseLogLoss; >0 beats base rates. */
        double skill = Double.NaN;
        /** Paired per-match (base - model) log-loss: mean and approx
         *  95% interval (normal approx on the paired differences;
         *  walk-forward matches are not independent, so read the
         *  interval as approximate, stated wherever it renders). */
        double diffMean = Double.NaN, diffLow = Double.NaN, diffHigh = Double.NaN;
        CalibrationVerdict verdict = CalibrationVerdict.NOT_READABLE;
        /** Non-empty reliability buckets, low to high; diagram data. */
        final List<ReliabilityBucket> buckets = new ArrayList<>();
        /** Largest bucket gap among buckets with count >= 20, else NaN. */
        double worstBucketGap = Double.NaN;

        /** Existing show gate, now owned here so surfaces cannot drift:
         *  readable and point estimate beats base rates. */
        boolean forecastShowable() {
            return valid && logLoss < baseLogLoss;
        }

        /** Stronger claim: the paired interval excludes zero. Only
         *  this earns "transfer checked on this pool" wording. */
        boolean transferConfirmed() {
            return verdict == CalibrationVerdict.CONFIRMED;
        }

        String verdictText(boolean german) {
            switch (verdict) {
                case CONFIRMED:
                    return german ? "Übertrag auf diesem Pool bestätigt"
                            : "transfer confirmed on this pool";
                case INCONCLUSIVE:
                    return german
                            ? "noch nicht entschieden (Intervall schließt null ein; "
                                    + "Prognose nur vorläufig, Pool wachsen lassen)"
                            : "not yet decided (interval includes zero; "
                                    + "forecast provisional only, grow the pool)";
                case WORSE_THAN_BASE_RATES:
                    return german ? "schlechter als Basisraten — keine Prognose"
                            : "worse than base rates — show no forecast";
                default:
                    return german ? "nicht lesbar" : "not readable";
            }
        }

        String line(boolean german) {
            if (!valid) return german
                    ? "Kalibrierung nicht lesbar: " + n + " Spiele (mind. " + MIN_CALIBRATION_MATCHES + " nötig)."
                    : "Calibration not readable: " + n + " matches (need " + MIN_CALIBRATION_MATCHES + "+).";
            String worst = Double.isNaN(worstBucketGap) ? ""
                    : String.format(Locale.ROOT, german
                            ? " Größte Bucket-Abweichung %.3f (Buckets mit n≥20)."
                            : " Worst bucket gap %.3f (buckets with n≥20).",
                            worstBucketGap);
            return String.format(Locale.ROOT, german
                    ? "Walk-forward-Kalibrierung auf diesem Pool: n=%d, Log-Loss %.3f (Basisraten %.3f, Skill %.3f), "
                            + "gepaarte Differenz %+.3f [95%%-Intervall %+.3f bis %+.3f, Näherung], "
                            + "Brier %.3f, RPS %.3f, ECE %.3f — %s.%s"
                    : "Walk-forward calibration on this pool: n=%d, log-loss %.3f (base rates %.3f, skill %.3f), "
                            + "paired difference %+.3f [95%% interval %+.3f to %+.3f, approximate], "
                            + "Brier %.3f, RPS %.3f, ECE %.3f — %s.%s",
                    n, logLoss, baseLogLoss, skill, diffMean, diffLow, diffHigh,
                    brier, rps, ece, verdictText(german), worst);
        }
    }

    /**
     * Honest self-check: walk-forward over the given history (each match
     * forecast from ratings before it, once both teams have MIN_MATCHES),
     * scored against expanding base rates. This is the number that
     * decides whether probabilities may be shown for a new pool, and
     * the paired interval decides whether transfer may be claimed.
     */
    static Calibration calibrate(List<Result> history) {
        Calibration c = new Calibration();
        if (history == null) return c;
        List<Result> sorted = usableSorted(history);
        Ratings r = new Ratings();
        int[] baseCounts = new int[3];
        int baseN = 0;
        double ll = 0, br = 0, rps = 0, baseLl = 0;
        double[][] bins = new double[10][3]; // count, pred sum, obs sum
        List<Double> diffs = new ArrayList<>();
        for (Result m : sorted) {
            int outcome = m.homeGoals > m.awayGoals ? 0 : m.homeGoals == m.awayGoals ? 1 : 2;
            Forecast f = forecast(r, m.home, m.away);
            if (f.valid && baseN >= 10) {
                double[] p = {f.pHome, f.pDraw, f.pAway};
                double matchLl = -Math.log(Math.max(p[outcome], 1e-12));
                ll += matchLl;
                for (int k = 0; k < 3; k++) {
                    br += Math.pow(p[k] - (k == outcome ? 1 : 0), 2);
                    int b = Math.min(9, (int) (p[k] * 10));
                    bins[b][0]++; bins[b][1] += p[k]; bins[b][2] += (k == outcome ? 1 : 0);
                }
                double cp = 0, co = 0;
                for (int k = 0; k < 2; k++) {
                    cp += p[k]; co += (outcome == k ? 1 : 0);
                    rps += Math.pow(cp - co, 2);
                }
                double baseP = (baseCounts[outcome] + 1.0) / (baseN + 3.0);
                double matchBaseLl = -Math.log(baseP);
                baseLl += matchBaseLl;
                diffs.add(matchBaseLl - matchLl);
                c.n++;
            }
            baseCounts[outcome]++;
            baseN++;
            apply(r, m);
        }
        if (c.n < MIN_CALIBRATION_MATCHES) { c.valid = false; return c; }
        c.valid = true;
        c.logLoss = ll / c.n;
        c.baseLogLoss = baseLl / c.n;
        c.skill = c.baseLogLoss > 0 ? 1.0 - c.logLoss / c.baseLogLoss
                : Double.NaN;
        c.brier = br / c.n;
        c.rps = rps / (2.0 * c.n);
        double ece = 0;
        for (int i = 0; i < bins.length; i++) {
            double[] b = bins[i];
            if (b[0] <= 0) continue;
            int count = (int) b[0];
            double meanPred = b[1] / b[0];
            double rate = b[2] / b[0];
            ece += (b[0] / (3.0 * c.n)) * Math.abs(meanPred - rate);
            double[] wilson = wilson(rate, count);
            ReliabilityBucket bucket = new ReliabilityBucket(
                    i / 10.0, (i + 1) / 10.0, count, meanPred, rate,
                    wilson[0], wilson[1]);
            c.buckets.add(bucket);
            if (count >= 20 && (Double.isNaN(c.worstBucketGap)
                    || bucket.calibrationGap() > c.worstBucketGap)) {
                c.worstBucketGap = bucket.calibrationGap();
            }
        }
        c.ece = ece;
        double mean = 0;
        for (double d : diffs) mean += d;
        mean /= diffs.size();
        double var = 0;
        for (double d : diffs) var += (d - mean) * (d - mean);
        double se = diffs.size() > 1
                ? Math.sqrt(var / (diffs.size() - 1)) / Math.sqrt(diffs.size())
                : 0.0;
        c.diffMean = mean;
        c.diffLow = mean - 1.96 * se;
        c.diffHigh = mean + 1.96 * se;
        c.verdict = c.diffLow > 0 ? CalibrationVerdict.CONFIRMED
                : c.diffHigh < 0 ? CalibrationVerdict.WORSE_THAN_BASE_RATES
                : CalibrationVerdict.INCONCLUSIVE;
        return c;
    }

    /** Wilson score interval (95%) for a binomial rate. */
    static double[] wilson(double rate, int count) {
        if (count <= 0 || !Double.isFinite(rate)) {
            return new double[]{Double.NaN, Double.NaN};
        }
        double z = 1.96, z2 = z * z;
        double denom = 1.0 + z2 / count;
        double centre = (rate + z2 / (2.0 * count)) / denom;
        double half = z * Math.sqrt(rate * (1.0 - rate) / count
                + z2 / (4.0 * count * count)) / denom;
        return new double[]{Math.max(0.0, centre - half),
                Math.min(1.0, centre + half)};
    }

    // ---- Player development forecast ----

    static final class DevelopmentForecast {
        boolean valid;
        double current = Double.NaN, in90Days = Double.NaN;
        double low = Double.NaN, high = Double.NaN;
        String reasonEn = "", reasonDe = "";
        String line(boolean german) {
            if (!valid) return german ? reasonDe : reasonEn;
            return String.format(Locale.ROOT, german
                    ? "Entwicklungsprognose: jetzt %.2f → in 90 Tagen %.2f [%.2f–%.2f] (gedämpfter Theil–Sen-Trend; Intervall wächst mit dem Horizont, keine Zusage)"
                    : "Development forecast: now %.2f → in 90 days %.2f [%.2f–%.2f] (damped Theil–Sen trend; interval widens with horizon, not a promise)",
                    current, in90Days, low, high);
        }
    }

    /**
     * Damped-trend forecast from a trajectory: slope decays with a
     * 60-day halflife (ASSUMED), interval from the trajectory's slope
     * interval over the same damped horizon.
     */
    static DevelopmentForecast developmentForecast(List<double[]> dayValue) {
        DevelopmentForecast f = new DevelopmentForecast();
        PlayerEngine.Trajectory t = PlayerEngine.trajectory(dayValue);
        if (!t.valid) {
            f.valid = false;
            f.reasonEn = "Development forecast refused. " + t.reasonEn;
            f.reasonDe = "Entwicklungsprognose verweigert. " + t.reasonDe;
            return f;
        }
        double lastDay = Double.NEGATIVE_INFINITY, lastValue = Double.NaN;
        for (double[] p : dayValue) {
            if (p == null || p.length < 2
                    || !Double.isFinite(p[0]) || !Double.isFinite(p[1])) continue;
            if (p[0] > lastDay) { lastDay = p[0]; lastValue = p[1]; }
        }
        // Damped horizon: integral of exp decay, halflife 60d, over 90d, in 30d units.
        double horizon30 = (60.0 / Math.log(2)) * (1 - Math.exp(-Math.log(2) * 90.0 / 60.0)) / 30.0;
        f.current = lastValue;
        f.in90Days = lastValue + t.slopePer30Days * horizon30;
        f.low = lastValue + t.slopeLow * horizon30;
        f.high = lastValue + t.slopeHigh * horizon30;
        f.valid = true;
        return f;
    }

    // ---- Load-risk flags (heuristic, ASSUMED, never medical) ----

    enum LoadFlag { INSUFFICIENT_DATA, STEADY, WATCH, EASE_OFF }

    static final class LoadRead {
        LoadFlag flag = LoadFlag.INSUFFICIENT_DATA;
        double acuteEwma = Double.NaN, chronicEwma = Double.NaN, ratio = Double.NaN;
        int days;
        String line(boolean german) {
            switch (flag) {
                case INSUFFICIENT_DATA:
                    if (days >= 14) return german
                            ? "Belastungs-Lesart verweigert: " + days
                                    + " Tage protokolliert, aber keine Last eingetragen."
                            : "Load read refused: " + days
                                    + " days logged but no load recorded.";
                    return german
                            ? "Belastungs-Lesart verweigert: " + days + " Tage protokolliert (14 nötig)."
                            : "Load read refused: " + days + " days logged (14 needed).";
                case STEADY:
                    return String.format(Locale.ROOT, german
                            ? "Belastung stabil: EWMA-Verhältnis %.2f über %d Tage (ASSUMED-Heuristik, keine medizinische Aussage)."
                            : "Load steady: EWMA ratio %.2f over %d days (ASSUMED heuristic, not a medical judgement).",
                            ratio, days);
                case WATCH:
                    return String.format(Locale.ROOT, german
                            ? "Belastung beobachten: EWMA-Verhältnis %.2f über %d Tage — Anstieg prüfen, Bereitschaft erfragen (ASSUMED-Heuristik, keine medizinische Aussage)."
                            : "Load watch: EWMA ratio %.2f over %d days — check the ramp, ask about readiness (ASSUMED heuristic, not a medical judgement).",
                            ratio, days);
                default:
                    return String.format(Locale.ROOT, german
                            ? "Belastung senken erwägen: EWMA-Verhältnis %.2f über %d Tage — Einheit kürzen oder streichen, Gespräch suchen (ASSUMED-Heuristik, keine medizinische Aussage; Schmerz/Krankheit gehört zu Eltern und Fachleuten)."
                            : "Consider easing load: EWMA ratio %.2f over %d days — shorten or cut the session, have the conversation (ASSUMED heuristic, not a medical judgement; pain/illness belongs with parents and professionals).",
                            ratio, days);
            }
        }
    }

    /**
     * EWMA acute:chronic workload ratio (7d vs 28d halflife-style spans,
     * the Williams et al. form). Daily loads in sRPE units, oldest first,
     * rest days as 0. Thresholds 1.3 / 1.5 are ASSUMED coaching heuristics
     * with contested evidence — the flag prompts a conversation, it does
     * not predict injury. Refuses under 14 logged days.
     */
    static LoadRead loadRead(List<Double> dailyLoads) {
        LoadRead r = new LoadRead();
        if (dailyLoads == null) return r;
        List<Double> loads = new ArrayList<>();
        for (Double v : dailyLoads) if (v != null && Double.isFinite(v) && v >= 0) loads.add(v);
        r.days = loads.size();
        if (loads.size() < 14) return r;
        double lambdaAcute = 2.0 / (7 + 1);
        double lambdaChronic = 2.0 / (28 + 1);
        double acute = loads.get(0), chronic = loads.get(0);
        for (int i = 1; i < loads.size(); i++) {
            acute = loads.get(i) * lambdaAcute + acute * (1 - lambdaAcute);
            chronic = loads.get(i) * lambdaChronic + chronic * (1 - lambdaChronic);
        }
        r.acuteEwma = acute;
        r.chronicEwma = chronic;
        r.ratio = chronic <= 0 ? Double.NaN : acute / chronic;
        if (Double.isNaN(r.ratio)) return r;
        r.flag = r.ratio > 1.5 ? LoadFlag.EASE_OFF
                : r.ratio > 1.3 ? LoadFlag.WATCH : LoadFlag.STEADY;
        return r;
    }
}
