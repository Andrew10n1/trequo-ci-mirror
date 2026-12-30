package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Append-only review history and calibration (engine lane, 12 Dec 2026).
 *
 * <p>Every graded review that had a prior memory state appends one entry to
 * {@code review.log.v1}: lessonId, elapsedDays since the previous review, the
 * model's predicted retrievability R <em>before</em> the outcome was known,
 * the grade, the quiz ratio and the aggregate certain-accuracy at the time.
 * Entries are never edited or re-scored; the log is bounded to the newest
 * {@link #MAX_ENTRIES} entries so the store cannot grow without limit
 * (trimming drops whole old entries, it never rewrites one).
 *
 * <p>Honesty rules: predicted R is a model estimate from published FSRS
 * starting values, not a measurement of this learner. A calibration summary
 * is only shown at n &ge; {@link #MIN_CALIBRATION_N}, always with its n, and
 * nothing is auto-fitted from the log: the bounded personal multiplier is
 * deliberately deferred (see {@link #personalMultiplier}) until there is
 * enough evidence to validate it — collecting the evidence comes first.
 *
 * <p>Three-stage learning model this log serves: (1) GUIDED — a why-line
 * with a worked predicted-R example ({@link #guidedLine}); (2) TRY OWN —
 * unaided recall after stating a predicted recall % ({@link #predictionPrompt},
 * {@link #recordPrediction}); (3) FEEDBACK — score vs prediction vs model
 * estimate ({@link #revealLine}) and, once n is large enough, the calibration
 * summary ({@link #calibrationLine}). Scaffolding fades as calibration
 * evidence grows ({@link #scaffoldLevel}): the worked example is shown while
 * the log is small, then only the prompt, then the summary carries it.
 */
final class ReviewLog {

    static final String KEY = "review.log.v1";
    static final String PREDICTION_PREFIX = "review.prediction.";
    static final int MAX_ENTRIES = 1000;
    /** No calibration claim below this many scored predictions. */
    static final int MIN_CALIBRATION_N = 20;
    /** A personal multiplier would need at least this many; it is deferred regardless. */
    static final int MIN_MULTIPLIER_N = 30;

    private ReviewLog() {
    }

    /** Appends one entry. A malformed existing log reads as empty rather than guessed. */
    static void append(KeyValueStore store, String lessonId, double elapsedDays,
                       double predictedR, int grade, double ratio, double certainAccuracy,
                       long now) {
        if (store == null || lessonId == null || lessonId.trim().isEmpty()) return;
        try {
            JSONArray log = entries(store);
            JSONObject entry = new JSONObject()
                    .put("lessonId", lessonId)
                    .put("elapsedDays", elapsedDays)
                    .put("predictedR", predictedR)
                    .put("grade", grade)
                    .put("ratio", ratio)
                    .put("certainAccuracy", certainAccuracy)
                    .put("at", now);
            log.put(entry);
            if (log.length() > MAX_ENTRIES) {
                JSONArray trimmed = new JSONArray();
                for (int i = log.length() - MAX_ENTRIES; i < log.length(); i++) {
                    trimmed.put(log.optJSONObject(i));
                }
                log = trimmed;
            }
            store.put(KEY, log.toString());
        } catch (Exception ignored) {
            // A failed log write must never break scheduling; the entry is lost, not invented.
        }
    }

    static JSONArray entries(KeyValueStore store) {
        if (store == null) return new JSONArray();
        try {
            String raw = store.get(KEY, "");
            if (raw == null || raw.trim().isEmpty()) return new JSONArray();
            return new JSONArray(raw);
        } catch (Exception ignored) {
            return new JSONArray();
        }
    }

    /** Entries that can be scored: a real prediction and a real outcome. */
    static int scoredCount(KeyValueStore store) {
        JSONArray log = entries(store);
        int n = 0;
        for (int i = 0; i < log.length(); i++) {
            JSONObject e = log.optJSONObject(i);
            if (e != null && e.optDouble("predictedR", -1) >= 0 && e.optDouble("ratio", -1) >= 0) n++;
        }
        return n;
    }

    /**
     * Calibration summary, or "" below {@link #MIN_CALIBRATION_N} scored
     * entries — no claim is made from a handful of reviews. Always shows n,
     * mean predicted R vs mean actual ratio, and per-bucket means so a
     * systematic over- or under-prediction is visible, not averaged away.
     */
    static String calibrationLine(KeyValueStore store) {
        JSONArray log = entries(store);
        int n = 0;
        double sumPredicted = 0;
        double sumActual = 0;
        // Buckets: [0,.5) [.5,.7) [.7,.85) [.85,1] — count, predicted sum, actual sum.
        double[][] buckets = new double[4][3];
        for (int i = 0; i < log.length(); i++) {
            JSONObject e = log.optJSONObject(i);
            if (e == null) continue;
            double predicted = e.optDouble("predictedR", -1);
            double actual = e.optDouble("ratio", -1);
            if (predicted < 0 || actual < 0) continue;
            n++;
            sumPredicted += predicted;
            sumActual += actual;
            int b = predicted < 0.5 ? 0 : predicted < 0.7 ? 1 : predicted < 0.85 ? 2 : 3;
            buckets[b][0]++;
            buckets[b][1] += predicted;
            buckets[b][2] += actual;
        }
        if (n < MIN_CALIBRATION_N) return "";
        StringBuilder out = new StringBuilder(String.format(Locale.UK,
                "Recall calibration (n=%d): model expected ~%.0f%% recall on average, "
                        + "you scored %.0f%%. Estimate from starting values, not fitted to you yet.",
                n, 100.0 * sumPredicted / n, 100.0 * sumActual / n));
        String[] labels = {"<50%", "50-70%", "70-85%", "85%+"};
        for (int b = 0; b < buckets.length; b++) {
            if (buckets[b][0] <= 0) continue;
            out.append(String.format(Locale.UK, " Expected %s (n=%d): scored %.0f%%.",
                    labels[b], (int) buckets[b][0], 100.0 * buckets[b][2] / buckets[b][0]));
        }
        return out.toString();
    }

    /**
     * Personal interval multiplier: deliberately deferred. Returns 1.0 (no
     * adjustment) at every n today; a bounded, labelled personal adjustment
     * is only to be considered once n &ge; {@link #MIN_MULTIPLIER_N} scored
     * entries exist <em>and</em> the calibration summary shows a stable bias
     * worth correcting. Collecting evidence first, fitting later — never
     * auto-fit below the threshold.
     */
    static double personalMultiplier(KeyValueStore store) {
        return 1.0;
    }

    /** Scaffolding stage from calibration evidence: 1 guided, 2 prompt-only, 3 summary-led. */
    static int scaffoldLevel(KeyValueStore store) {
        int n = scoredCount(store);
        if (n < 5) return 1;
        if (n < MIN_CALIBRATION_N) return 2;
        return 3;
    }

    /**
     * Stage 1 (GUIDED): the why-line plus a worked predicted-R example with
     * this lesson's own numbers, so the estimate is checkable, not magic.
     * Returns "" when there is no memory state to explain.
     */
    static String guidedLine(KeyValueStore store, String lessonId, long now) {
        AdaptiveReview.State state = AdaptiveReview.readState(store, lessonId);
        if (state == null || state.lastReviewedAt <= 0) return "";
        double elapsed = Math.max(0.0, (now - state.lastReviewedAt) / (double) AdaptiveReview.DAY_MS);
        double r = AdaptiveReview.retrievability(elapsed, state.stabilityDays);
        return String.format(Locale.UK,
                "Why now: %.1f days since the last check, stability ~%.1f days, so the model "
                        + "expects ~%.0f%% recall (estimate: R=(1+19/81 x t/S)^-0.5). "
                        + "Checking near the forgetting point is what makes the memory last.",
                elapsed, state.stabilityDays, 100.0 * r);
    }

    /** Stage 2 (TRY OWN): ask for a prediction before the due check reveals anything. */
    static String predictionPrompt(KeyValueStore store, String lessonId, long now) {
        double r = AdaptiveReview.predictedRetrievability(store, lessonId, now);
        if (r < 0) return "Before you check: what % of this do you expect to recall?";
        return String.format(Locale.UK,
                "Before you check: what %% do you expect to recall? "
                        + "(The model estimates ~%.0f%% — your call first.)", 100.0 * r);
    }

    /** Stores the learner's predicted recall % for the reveal; clamped to 0-100. */
    static void recordPrediction(KeyValueStore store, String lessonId, int predictedPct, long now) {
        if (store == null || lessonId == null || lessonId.trim().isEmpty()) return;
        int pct = Math.max(0, Math.min(100, predictedPct));
        store.put(PREDICTION_PREFIX + lessonId, pct + "@" + now);
    }

    /** The stored predicted recall %, or -1 when none was recorded. */
    static int recordedPrediction(KeyValueStore store, String lessonId) {
        if (store == null || lessonId == null) return -1;
        String raw = store.get(PREDICTION_PREFIX + lessonId, "");
        if (raw == null) return -1;
        int at = raw.indexOf('@');
        try {
            return Integer.parseInt((at < 0 ? raw : raw.substring(0, at)).trim());
        } catch (Exception ignored) {
            return -1;
        }
    }

    /**
     * Stage 3 (FEEDBACK): score vs the learner's prediction vs the model
     * estimate. The Coach K challenge hook is the closing question — it is a
     * prompt for the debrief, not a claim about the learner.
     */
    static String revealLine(int predictedPct, double ratio, double predictedR) {
        if (ratio < 0) return "";
        StringBuilder out = new StringBuilder();
        if (predictedPct >= 0) {
            out.append(String.format(Locale.UK, "You predicted %d%%, scored %.0f%%. ",
                    predictedPct, 100.0 * ratio));
        } else {
            out.append(String.format(Locale.UK, "You scored %.0f%%. ", 100.0 * ratio));
        }
        if (predictedR >= 0) {
            out.append(String.format(Locale.UK, "Model estimate was ~%.0f%% recall. ",
                    100.0 * predictedR));
        }
        if (predictedPct >= 0 && predictedPct - 100.0 * ratio >= 25) {
            out.append("Coach K: what made it feel more solid than it was?");
        } else if (predictedPct >= 0 && 100.0 * ratio - predictedPct >= 25) {
            out.append("Coach K: you knew more than you trusted — what gave it away?");
        } else {
            out.append("Coach K: what is the one cue you will anchor next time?");
        }
        return out.toString();
    }
}
