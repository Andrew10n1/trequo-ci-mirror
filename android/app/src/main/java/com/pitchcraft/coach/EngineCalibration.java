package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Engine calibration machinery (Lane G1, 12 Dec 2026) — fits the engine to its
 * one learner instead of trusting hand-picked constants forever.
 *
 * <p>The audit verdict this answers: every engine constant was hand-picked,
 * zero empirical fitting. This class is the n-of-1 instrumentation the audit
 * asked for: it logs outcomes (what was predicted/expected, the confidence /
 * difficulty / context, what actually happened, when), then fits four
 * parameter families to that log with Bayesian-style shrinkage toward the
 * existing hand-picked values, which become explicit priors:
 * <ul>
 *   <li><b>Review interval multiplier</b> (prior 1.0) — from due-recall
 *   outcomes: predicted retrievability vs actual recall score. Recalling less
 *   than predicted shortens future intervals; recalling more lengthens them.</li>
 *   <li><b>Difficulty-ladder streaks</b> (priors: promote after 3 strong,
 *   demote after 2 weak — {@link AdaptiveDifficulty}) — from decision success
 *   rate. Thriving promotes faster; struggling demotes faster. Discrete and
 *   bounded; never moves on fewer than {@value #LADDER_MIN_N} decisions.</li>
 *   <li><b>Confidence weighting</b> (prior 2.0 — a certain-but-wrong answer
 *   counts double toward diagnosis) — from how often "certain" was actually
 *   right. Certainty that is usually right makes the rare confident error
 *   less diagnostic (weight toward 1); certainty that is often wrong makes
 *   it more so (toward 3).</li>
 *   <li><b>Planner value multipliers</b> (prior 1.0 per kind, applied to
 *   {@link DailySession}'s value densities) — from observed success per
 *   activity kind vs its prior expectation. A kind the learner keeps failing
 *   is worth more session time (more practice), bounded so it can never
 *   swamp the plan. This direction is a stated assumption, not a finding.</li>
 * </ul>
 *
 * <p>Honesty rules, enforced in code and labels: with no data every fitted
 * value equals its prior exactly, so existing behaviour is unchanged until
 * the learner generates evidence. Every parameter carries its n and its
 * prior weight (shrinkage strength), and {@link Params#label} says so in
 * plain language ("fitted on n=12, still mostly prior"). Parameters are
 * bounded; no fit can produce an extreme schedule. Nothing here claims
 * external validity: this calibrates on one learner, with error bars implied
 * by n, exactly the audit's stated ceiling.
 *
 * <p>Storage/privacy: one local key ({@value #KEY}) in the same
 * {@link KeyValueStore} as everything else. Entries hold ids (lesson /
 * scenario / check type), numbers and a timestamp — never free text, never
 * reasoning, never anything typed by the learner. The key does not start
 * with {@code secret.}/{@code sync.}/{@code draft.}, so it rides the existing
 * local backup snapshot/restore in {@link PitchCraftStore} like the other
 * learning logs; it leaves the device only inside a backup the learner
 * exports themselves. A corrupt blob is never overwritten (the F6/J11 wipe
 * class): {@link #record} refuses and leaves it untouched.
 *
 * <p>Learning loop: the dashboard ({@link EngineCalibrationView}) is not a
 * naked tool. Guided worked example first, then the learner commits their
 * own reading of their calibration unaided, then feedback grades that
 * reading against the computed verdict, with a Coach K challenge prompt and
 * the attempt kept as evidence ({@value #LESSON_KEY}). Scaffolding fades
 * after {@value #SOLO_AFTER_PASSES} correct readings.
 */
final class EngineCalibration {

    static final String KEY = "engine.calibration.v1";
    static final String LESSON_KEY = "engine.calibration.lesson.v1";
    static final int MAX_ENTRIES = 600;

    static final String KIND_PREDICTION = "prediction";
    static final String KIND_DECISION = "decision";
    static final String KIND_REVIEW = "review";
    static final String KIND_RETRIEVAL = "retrieval";

    // Priors: the hand-picked constants as they stood on main 48aad1f9.
    static final double PRIOR_INTERVAL_MULTIPLIER = 1.0;
    static final int PRIOR_PROMOTE_STREAK = 3;   // AdaptiveDifficulty.PROMOTE_STREAK
    static final int PRIOR_DEMOTE_STREAK = 2;    // AdaptiveDifficulty.DEMOTE_STREAK
    static final double PRIOR_CONFIDENCE_WEIGHT = 2.0;
    static final double PRIOR_PLANNER_MULTIPLIER = 1.0;

    // Shrinkage strengths: pseudo-observations of prior each fit must outvote.
    static final double K_INTERVAL = 20.0;
    static final double K_LADDER = 20.0;
    static final double K_CONFIDENCE = 15.0;
    static final double K_PLANNER = 25.0;

    // Bounds: no fit, however extreme the history, leaves these.
    static final double MIN_INTERVAL_MULTIPLIER = 0.6;
    static final double MAX_INTERVAL_MULTIPLIER = 1.5;
    static final int MIN_PROMOTE_STREAK = 2;
    static final int MAX_PROMOTE_STREAK = 4;
    static final int MIN_DEMOTE_STREAK = 1;
    static final int MAX_DEMOTE_STREAK = 3;
    static final double MIN_CONFIDENCE_WEIGHT = 1.0;
    static final double MAX_CONFIDENCE_WEIGHT = 3.0;
    static final double MIN_PLANNER_MULTIPLIER = 0.7;
    static final double MAX_PLANNER_MULTIPLIER = 1.4;

    /** The ladder streaks never move on thinner evidence than this. */
    static final int LADDER_MIN_N = 10;
    /** "Certain" needs this many taps before a calibration verdict is claimed. */
    static final int VERDICT_MIN_CERTAIN = 10;
    /** Correct unaided readings before the worked example stops leading. */
    static final int SOLO_AFTER_PASSES = 2;

    // Verdicts for the interpretation exercise.
    static final String VERDICT_NOT_ENOUGH = "not-enough-data";
    static final String VERDICT_OVERCONFIDENT = "overconfident";
    static final String VERDICT_WELL_CALIBRATED = "well-calibrated";
    static final String VERDICT_UNDERCONFIDENT = "underconfident";

    private EngineCalibration() {
    }

    /**
     * What a confidence tap is taken to mean before any data: guessing 40%,
     * fairly sure 65%, certain 85%. These are stated priors (the app never
     * asked for a number), used only as the "predicted" side of the
     * reliability bands; the actual side is the learner's own record.
     * Levels match {@link ConfidenceCalibration} (1 guessing, 2 fairly sure,
     * 3 certain).
     */
    static double expectedForConfidence(int level) {
        if (level <= 1) return 0.40;
        if (level >= 3) return 0.85;
        return 0.65;
    }

    /** One logged outcome. {@code predicted}/{@code score} are -1 when absent. */
    static final class Outcome {
        String kind = "";
        String id = "";
        String context = "";
        int confidence;       // 0 = no tap, else 1..3
        int difficulty;       // 0 = not applicable, else ladder level 1..5
        double predicted = -1; // probability the engine/learner implied, 0..1
        boolean success;
        double score = -1;     // graded outcome 0..1 when there is one (quiz ratio)
        long at;
    }

    // ------------------------------------------------------------------ log

    /**
     * Appends one outcome. Returns false when refused: no store, blank kind,
     * or a corrupt stored blob (left untouched, never overwritten with only
     * this entry). Callers treat false as "not logged", never as an error
     * worth interrupting learning for.
     */
    static boolean record(KeyValueStore store, String kind, String id, String context,
                          int confidence, int difficulty, double predicted,
                          boolean success, double score, long at) {
        if (store == null || kind == null || kind.trim().isEmpty()) return false;
        List<Outcome> list = parseStrict(store.get(KEY, ""));
        if (list == null) return false; // corrupt: keep the blob, lose this entry
        Outcome o = new Outcome();
        o.kind = kind.trim();
        o.id = id == null ? "" : id.trim();
        o.context = context == null ? "" : context.trim();
        o.confidence = Math.max(0, Math.min(3, confidence));
        o.difficulty = Math.max(0, Math.min(5, difficulty));
        o.predicted = predicted >= 0 && predicted <= 1 ? predicted : -1;
        o.success = success;
        o.score = score >= 0 && score <= 1 ? score : -1;
        o.at = at;
        list.add(o);
        while (list.size() > MAX_ENTRIES) list.remove(0);
        return write(store, list);
    }

    /** Decision-trainer outcome: confidence tap (0 = none), ladder level, verdict. */
    static boolean recordDecision(KeyValueStore store, String scenarioId, String principle,
                                  int confidence, int difficulty, boolean correct, long at) {
        double predicted = confidence > 0 ? expectedForConfidence(confidence) : -1;
        return record(store, KIND_DECISION, scenarioId, principle,
                confidence, difficulty, predicted, correct, correct ? 1.0 : 0.0, at);
    }

    /** Prediction-check outcome: predicted vs actual is resolved by the caller. */
    static boolean recordPrediction(KeyValueStore store, String checkType, boolean correct, long at) {
        return record(store, KIND_PREDICTION, checkType, "", 0, 0, -1, correct,
                correct ? 1.0 : 0.0, at);
    }

    /**
     * Lesson review outcome. {@code predictedRetrievability} is what the
     * schedule implied recall would be at this moment (target retrievability
     * decayed by elapsed/stability); {@code ratio} is the actual quiz score.
     * Context is "due" for a due recall check, "fresh" for first encoding —
     * only due checks carry a meaningful prediction.
     */
    static boolean recordReview(KeyValueStore store, String lessonId, boolean wasDue,
                                double predictedRetrievability, double ratio, long at) {
        return record(store, KIND_REVIEW, lessonId, wasDue ? "due" : "fresh",
                0, 0, wasDue ? predictedRetrievability : -1, ratio >= 0.6, ratio, at);
    }

    /** Retrieval-question outcome (one question, right or wrong). */
    static boolean recordRetrieval(KeyValueStore store, String lessonId, boolean correct, long at) {
        return record(store, KIND_RETRIEVAL, lessonId, "", 0, 0, -1, correct,
                correct ? 1.0 : 0.0, at);
    }

    /** All logged outcomes, oldest first. Corrupt/missing reads as empty. */
    static List<Outcome> outcomes(KeyValueStore store) {
        if (store == null) return new ArrayList<>();
        List<Outcome> list = parseStrict(store.get(KEY, ""));
        return list == null ? new ArrayList<>() : list;
    }

    /** Strict read for writers: null when non-blank but unparseable. */
    private static List<Outcome> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray items = root.optJSONArray("items");
            if (items == null) return null;
            List<Outcome> out = new ArrayList<>();
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o == null) continue;
                Outcome outcome = new Outcome();
                outcome.kind = stringField(o, "k");
                outcome.id = stringField(o, "id");
                outcome.context = stringField(o, "ctx");
                outcome.confidence = o.optInt("conf", 0);
                outcome.difficulty = o.optInt("diff", 0);
                outcome.predicted = o.optDouble("pred", -1);
                outcome.success = o.optBoolean("ok", false);
                outcome.score = o.optDouble("y", -1);
                outcome.at = o.optLong("at", 0);
                if (!outcome.kind.isEmpty()) out.add(outcome);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** JSON-null-safe string read (Android optString returns "null" for JSON null). */
    private static String stringField(JSONObject o, String key) {
        if (!o.has(key) || o.isNull(key)) return "";
        String value = o.optString(key, "");
        return value == null ? "" : value;
    }

    private static boolean write(KeyValueStore store, List<Outcome> list) {
        try {
            JSONArray items = new JSONArray();
            for (Outcome o : list) {
                JSONObject item = new JSONObject()
                        .put("k", o.kind)
                        .put("id", o.id)
                        .put("ctx", o.context)
                        .put("conf", o.confidence)
                        .put("diff", o.difficulty)
                        .put("pred", o.predicted)
                        .put("ok", o.success)
                        .put("y", o.score)
                        .put("at", o.at);
                items.put(item);
            }
            store.put(KEY, new JSONObject().put("v", 1).put("items", items).toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // --------------------------------------------------------------- fitting

    /** Fitted parameters, each with the n it was fitted on. */
    static final class Params {
        double intervalMultiplier = PRIOR_INTERVAL_MULTIPLIER;
        int intervalN;
        int promoteStreak = PRIOR_PROMOTE_STREAK;
        int demoteStreak = PRIOR_DEMOTE_STREAK;
        int ladderN;
        double confidenceWeight = PRIOR_CONFIDENCE_WEIGHT;
        int confidenceN;
        double plannerDue = PRIOR_PLANNER_MULTIPLIER;
        int plannerDueN;
        double plannerRetrieval = PRIOR_PLANNER_MULTIPLIER;
        int plannerRetrievalN;
        double plannerDecision = PRIOR_PLANNER_MULTIPLIER;
        int plannerDecisionN;
        double plannerLesson = PRIOR_PLANNER_MULTIPLIER;
        int plannerLessonN;
        int totalN;

        /** Planner multiplier for a DailySession kind; unknown kinds stay at prior. */
        double plannerMultiplier(String dailyKind) {
            if ("due".equals(dailyKind)) return plannerDue;
            if ("retrieval".equals(dailyKind)) return plannerRetrieval;
            if ("decision".equals(dailyKind)) return plannerDecision;
            if ("lesson".equals(dailyKind)) return plannerLesson;
            return PRIOR_PLANNER_MULTIPLIER;
        }

        /** Plain-language honesty label for one fitted value. */
        String label(int n, double k) {
            if (n <= 0) return "prior only — no outcomes logged yet";
            int priorPct = (int) Math.round(100.0 * k / (n + k));
            if (priorPct >= 50) {
                return "fitted on n=" + n + ", still mostly prior (" + priorPct + "% prior weight)";
            }
            if (priorPct >= 20) {
                return "fitted on n=" + n + ", prior still pulling (" + priorPct + "% prior weight)";
            }
            return "fitted on n=" + n + ", mostly your data (" + priorPct + "% prior weight)";
        }
    }

    static Params fitted(KeyValueStore store) {
        return fitted(outcomes(store));
    }

    /**
     * Fits all parameters from an outcome list. Pure: same list, same params.
     * With an empty list every value is exactly its prior.
     */
    static Params fitted(List<Outcome> outcomes) {
        Params p = new Params();
        if (outcomes == null) return p;
        p.totalN = outcomes.size();

        // Interval multiplier: due reviews with a prediction.
        int reviewN = 0;
        double sumPredicted = 0;
        double sumActual = 0;
        // Ladder + confidence + planner-decision: decision outcomes.
        int decisionN = 0;
        int decisionRight = 0;
        int certainN = 0;
        int certainRight = 0;
        // Planner kinds.
        int dueN = 0, dueRight = 0;
        int freshN = 0, freshRight = 0;
        int retrievalN = 0, retrievalRight = 0;

        for (Outcome o : outcomes) {
            if (KIND_REVIEW.equals(o.kind)) {
                if ("due".equals(o.context)) {
                    dueN++;
                    if (o.success) dueRight++;
                    if (o.predicted > 0) {
                        reviewN++;
                        sumPredicted += o.predicted;
                        sumActual += o.score >= 0 ? o.score : (o.success ? 1.0 : 0.0);
                    }
                } else {
                    freshN++;
                    if (o.success) freshRight++;
                }
            } else if (KIND_DECISION.equals(o.kind)) {
                decisionN++;
                if (o.success) decisionRight++;
                if (o.confidence >= 3) {
                    certainN++;
                    if (o.success) certainRight++;
                }
            } else if (KIND_RETRIEVAL.equals(o.kind)) {
                retrievalN++;
                if (o.success) retrievalRight++;
            }
        }

        // Posterior recall rate with a Beta-style prior centred on what was
        // predicted: recalling at the predicted rate keeps the multiplier at
        // 1.0 at any n; recalling below it shortens intervals.
        p.intervalN = reviewN;
        if (reviewN > 0) {
            double meanPredicted = sumPredicted / reviewN;
            if (meanPredicted > 0.05) {
                double posterior = (sumActual + K_INTERVAL * meanPredicted) / (reviewN + K_INTERVAL);
                p.intervalMultiplier = clamp(posterior / meanPredicted,
                        MIN_INTERVAL_MULTIPLIER, MAX_INTERVAL_MULTIPLIER);
            }
        }

        // Ladder streaks from decision success, posterior against a 65%
        // prior expectation. Discrete steps, minimum n, hard bounds.
        p.ladderN = decisionN;
        if (decisionN >= LADDER_MIN_N) {
            double posterior = (decisionRight + K_LADDER * 0.65) / (decisionN + K_LADDER);
            if (posterior >= 0.85) {
                p.promoteStreak = MIN_PROMOTE_STREAK;
                p.demoteStreak = MAX_DEMOTE_STREAK;
            } else if (posterior <= 0.45) {
                p.promoteStreak = MAX_PROMOTE_STREAK;
                p.demoteStreak = MIN_DEMOTE_STREAK;
            }
        }
        p.promoteStreak = Math.max(MIN_PROMOTE_STREAK, Math.min(MAX_PROMOTE_STREAK, p.promoteStreak));
        p.demoteStreak = Math.max(MIN_DEMOTE_STREAK, Math.min(MAX_DEMOTE_STREAK, p.demoteStreak));

        // Confidence weight: data value falls as "certain" proves reliable.
        p.confidenceN = certainN;
        if (certainN > 0) {
            double rate = (double) certainRight / certainN;
            double dataWeight = clamp(1.0 + 2.0 * (1.0 - rate),
                    MIN_CONFIDENCE_WEIGHT, MAX_CONFIDENCE_WEIGHT);
            p.confidenceWeight = clamp(
                    (K_CONFIDENCE * PRIOR_CONFIDENCE_WEIGHT + certainN * dataWeight)
                            / (K_CONFIDENCE + certainN),
                    MIN_CONFIDENCE_WEIGHT, MAX_CONFIDENCE_WEIGHT);
        }

        // Planner multipliers: failing a kind more than expected raises its
        // session value (more practice), succeeding lowers it. Expectations
        // are stated priors per kind, not measurements.
        p.plannerDueN = dueN;
        p.plannerDue = plannerFit(dueRight, dueN, 0.85);
        p.plannerLessonN = freshN;
        p.plannerLesson = plannerFit(freshRight, freshN, 0.70);
        p.plannerRetrievalN = retrievalN;
        p.plannerRetrieval = plannerFit(retrievalRight, retrievalN, 0.80);
        p.plannerDecisionN = decisionN;
        p.plannerDecision = plannerFit(decisionRight, decisionN, 0.60);
        return p;
    }

    private static double plannerFit(int right, int n, double expectedRate) {
        if (n <= 0) return PRIOR_PLANNER_MULTIPLIER;
        double rate = (double) right / n;
        double dataValue = clamp(1.0 + (expectedRate - rate),
                MIN_PLANNER_MULTIPLIER, MAX_PLANNER_MULTIPLIER);
        return clamp((K_PLANNER * PRIOR_PLANNER_MULTIPLIER + n * dataValue) / (K_PLANNER + n),
                MIN_PLANNER_MULTIPLIER, MAX_PLANNER_MULTIPLIER);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    // ----------------------------------------------------------- aggregation

    /** One predicted-vs-actual band. Rates are -1 when the band is empty. */
    static final class Band {
        String label = "";
        int n;
        double predicted = -1;
        double actual = -1;

        String line() {
            if (n == 0) return label + ": no outcomes yet";
            return label + ": predicted " + pct(predicted) + ", actual " + pct(actual)
                    + " (n=" + n + (n < 10 ? ", thin — read as a hint, not a verdict" : "") + ")";
        }
    }

    private static String pct(double rate) {
        if (rate < 0) return "—";
        return Math.round(rate * 100.0) + "%";
    }

    /** Reliability by confidence tap: prior expectation vs actual right rate. */
    static List<Band> confidenceBands(List<Outcome> outcomes) {
        List<Band> bands = new ArrayList<>();
        String[] labels = {"Guessing", "Fairly sure", "Certain"};
        for (int level = 1; level <= 3; level++) {
            Band band = new Band();
            band.label = labels[level - 1];
            band.predicted = expectedForConfidence(level);
            int right = 0;
            if (outcomes != null) {
                for (Outcome o : outcomes) {
                    if (o.confidence == level) {
                        band.n++;
                        if (o.success) right++;
                    }
                }
            }
            if (band.n > 0) band.actual = (double) right / band.n;
            bands.add(band);
        }
        return bands;
    }

    /** Success by difficulty-ladder band (decision outcomes carry the level). */
    static List<Band> difficultyBands(List<Outcome> outcomes) {
        List<Band> bands = new ArrayList<>();
        String[] labels = {"Levels 1–2", "Level 3", "Levels 4–5"};
        int[][] ranges = {{1, 2}, {3, 3}, {4, 5}};
        for (int b = 0; b < labels.length; b++) {
            Band band = new Band();
            band.label = labels[b];
            int right = 0;
            if (outcomes != null) {
                for (Outcome o : outcomes) {
                    if (o.difficulty >= ranges[b][0] && o.difficulty <= ranges[b][1]) {
                        band.n++;
                        if (o.success) right++;
                    }
                }
            }
            if (band.n > 0) band.actual = (double) right / band.n;
            bands.add(band);
        }
        return bands;
    }

    /** Due-recall reliability: predicted retrievability bins vs actual score. */
    static List<Band> retrievabilityBands(List<Outcome> outcomes) {
        List<Band> bands = new ArrayList<>();
        String[] labels = {"Predicted recall under 70%", "Predicted 70–85%",
                "Predicted 85–95%", "Predicted over 95%"};
        double[][] ranges = {{0, 0.70}, {0.70, 0.85}, {0.85, 0.95}, {0.95, 1.01}};
        for (int b = 0; b < labels.length; b++) {
            Band band = new Band();
            band.label = labels[b];
            double sumPredicted = 0;
            double sumActual = 0;
            if (outcomes != null) {
                for (Outcome o : outcomes) {
                    if (!KIND_REVIEW.equals(o.kind) || o.predicted < 0) continue;
                    if (o.predicted >= ranges[b][0] && o.predicted < ranges[b][1]) {
                        band.n++;
                        sumPredicted += o.predicted;
                        sumActual += o.score >= 0 ? o.score : (o.success ? 1.0 : 0.0);
                    }
                }
            }
            if (band.n > 0) {
                band.predicted = sumPredicted / band.n;
                band.actual = sumActual / band.n;
            }
            bands.add(band);
        }
        return bands;
    }

    /**
     * Brier score over outcomes carrying a probability prediction: mean
     * squared error, 0 perfect, 0.25 is coin-flip level. -1 when none.
     * Derived from the log; labelled as such wherever shown.
     */
    static double brier(List<Outcome> outcomes) {
        if (outcomes == null) return -1;
        double sum = 0;
        int n = 0;
        for (Outcome o : outcomes) {
            if (o.predicted < 0) continue;
            double actual = o.score >= 0 ? o.score : (o.success ? 1.0 : 0.0);
            double error = o.predicted - actual;
            sum += error * error;
            n++;
        }
        return n == 0 ? -1 : sum / n;
    }

    static int brierN(List<Outcome> outcomes) {
        int n = 0;
        if (outcomes != null) {
            for (Outcome o : outcomes) if (o.predicted >= 0) n++;
        }
        return n;
    }

    // ------------------------------------------------- interpretation lesson

    /**
     * The calibration verdict the learner is asked to read for themselves.
     * Thin data is a verdict too — claiming overconfidence on three taps is
     * exactly the error this surface teaches against.
     */
    static String verdict(List<Outcome> outcomes) {
        int certainN = 0;
        int certainRight = 0;
        if (outcomes != null) {
            for (Outcome o : outcomes) {
                if (o.confidence >= 3) {
                    certainN++;
                    if (o.success) certainRight++;
                }
            }
        }
        if (certainN < VERDICT_MIN_CERTAIN) return VERDICT_NOT_ENOUGH;
        double rate = (double) certainRight / certainN;
        if (rate < 0.70) return VERDICT_OVERCONFIDENT;
        if (rate > 0.95) return VERDICT_UNDERCONFIDENT;
        return VERDICT_WELL_CALIBRATED;
    }

    static String verdictLine(String verdict, List<Outcome> outcomes) {
        int certainN = 0;
        int certainRight = 0;
        if (outcomes != null) {
            for (Outcome o : outcomes) {
                if (o.confidence >= 3) {
                    certainN++;
                    if (o.success) certainRight++;
                }
            }
        }
        if (VERDICT_NOT_ENOUGH.equals(verdict)) {
            return "Not enough data yet: " + certainN + " \"certain\" taps logged, "
                    + VERDICT_MIN_CERTAIN + " needed before certainty can be judged. "
                    + "Any reading now would be a guess dressed as a finding.";
        }
        String base = "When you said certain (" + certainN + " times), you were right "
                + certainRight + " (" + pct((double) certainRight / certainN)
                + ") against the 85% the tap is taken to mean. ";
        if (VERDICT_OVERCONFIDENT.equals(verdict)) {
            return base + "That is overconfidence: certainty is arriving before the evidence. "
                    + "The engine already responds — confident errors count more toward "
                    + "diagnosis and come back sooner.";
        }
        if (VERDICT_UNDERCONFIDENT.equals(verdict)) {
            return base + "That is underconfidence: you know more than you claim. "
                    + "Trust the first read more; hesitation is costing session time.";
        }
        return base + "That is well calibrated: your certainty tracks your accuracy. "
                + "Keep tapping honestly — the fit depends on it.";
    }

    /** Interpretation attempts/passes kept as evidence. */
    static int[] lessonCounts(KeyValueStore store) {
        if (store == null) return new int[]{0, 0};
        try {
            JSONObject root = new JSONObject(store.get(LESSON_KEY, "{}"));
            return new int[]{root.optInt("attempts", 0), root.optInt("passes", 0)};
        } catch (Exception e) {
            return new int[]{0, 0};
        }
    }

    /** True while the worked example should lead (guided stage). */
    static boolean guidedStage(KeyValueStore store) {
        return lessonCounts(store)[1] < SOLO_AFTER_PASSES;
    }

    /** Result of committing an unaided reading. */
    static final class Reading {
        boolean correct;
        String verdict = "";
        String feedback = "";
    }

    /**
     * Grades the learner's committed reading against the computed verdict
     * and records the attempt as evidence. Feedback always shows the counts
     * behind the verdict — the rubric is the data, not an opinion.
     */
    static Reading recordReading(KeyValueStore store, String choice, long at) {
        Reading reading = new Reading();
        List<Outcome> outcomes = outcomes(store);
        reading.verdict = verdict(outcomes);
        reading.correct = reading.verdict.equals(choice);
        reading.feedback = (reading.correct ? "Right reading. " : "Not the reading the data supports. ")
                + verdictLine(reading.verdict, outcomes);
        if (store != null) {
            int[] counts = lessonCounts(store);
            try {
                JSONObject root = new JSONObject()
                        .put("attempts", counts[0] + 1)
                        .put("passes", counts[1] + (reading.correct ? 1 : 0))
                        .put("lastAt", at)
                        .put("lastVerdict", reading.verdict);
                store.put(LESSON_KEY, root.toString());
            } catch (Exception ignored) {
                // A lost evidence write never blocks the feedback itself.
            }
        }
        return reading;
    }

    /** Coach K challenge prompt for the feedback stage (text; caller routes it). */
    static String coachPrompt(KeyValueStore store) {
        List<Outcome> outcomes = outcomes(store);
        Params p = fitted(outcomes);
        return "Challenge my calibration reading. My log: " + p.totalN + " outcomes, "
                + "verdict " + verdict(outcomes) + ", interval multiplier "
                + format(p.intervalMultiplier) + " (" + p.label(p.intervalN, K_INTERVAL)
                + "), confidence weight " + format(p.confidenceWeight) + " ("
                + p.label(p.confidenceN, K_CONFIDENCE) + "). Ask me what I will change "
                + "in how I tap certainty and schedule recall — do not just summarise.";
    }

    static String format(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    /** Dashboard lines: fitted vs prior, n, shrinkage, plain interpretation. */
    static List<String> parameterLines(Params p) {
        List<String> lines = new ArrayList<>();
        lines.add("Review intervals ×" + format(p.intervalMultiplier)
                + " (prior ×" + format(PRIOR_INTERVAL_MULTIPLIER) + ") — "
                + p.label(p.intervalN, K_INTERVAL) + ". "
                + (p.intervalN == 0
                        ? "Intervals run on the hand-picked schedule until due recalls are logged."
                        : p.intervalMultiplier < 0.97
                                ? "You recall less at the due date than the schedule predicts, so checks come sooner."
                                : p.intervalMultiplier > 1.03
                                        ? "You recall more at the due date than predicted, so checks can wait longer."
                                        : "Recall at the due date matches the schedule's prediction."));
        lines.add("Difficulty ladder: step up after " + p.promoteStreak
                + " strong, down after " + p.demoteStreak + " weak (priors "
                + PRIOR_PROMOTE_STREAK + "/" + PRIOR_DEMOTE_STREAK + ") — "
                + p.label(p.ladderN, K_LADDER) + ".");
        lines.add("Confident-error weight ×" + format(p.confidenceWeight)
                + " (prior ×" + format(PRIOR_CONFIDENCE_WEIGHT) + ") — "
                + p.label(p.confidenceN, K_CONFIDENCE) + ".");
        lines.add("Session value: due recall ×" + format(p.plannerDue)
                + ", retrieval ×" + format(p.plannerRetrieval)
                + ", decision ×" + format(p.plannerDecision)
                + ", lesson ×" + format(p.plannerLesson)
                + " (priors ×1.00) — fitted on n=" + p.plannerDueN + "/" + p.plannerRetrievalN
                + "/" + p.plannerDecisionN + "/" + p.plannerLessonN
                + ". A kind you keep failing earns more session time; that direction is a stated assumption.");
        return lines;
    }
}
