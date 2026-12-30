package com.pitchcraft.coach;

import org.json.JSONObject;

/**
 * Adaptive (FSRS-like) review scheduling for lessons (audit item 2, 10 Dec 2026).
 *
 * <p>Replaces the fixed 1/3/7/14-day intervals in {@link LessonReview}: the next recall check
 * is now set from the learner's own recall history, one lesson at a time. The model is a
 * deliberately small, documented simplification of FSRS, not a fitted FSRS implementation —
 * there is no per-learner parameter fitting yet, and the constants below are stated as
 * starting values, not measured ones:
 * <ul>
 *   <li>Each assessment is graded Again (1) / Hard (2) / Good (3) / Easy (4) from the stored
 *   quiz ratio, with a perfect score on a <em>due</em> recall check counting as Easy (real
 *   retention after a delay) and the same score on a fresh lesson counting as Good (fresh
 *   encoding, not retention).</li>
 *   <li>Each lesson carries a stability in days (how long recall is expected to last) and a
 *   difficulty 1–10. A first review starts from a grade-based stability; later reviews grow
 *   stability by an amount scaled by (1-R) — how far recall had actually faded when it was
 *   checked — so an early, easy check grows stability far less than a late, effortful one,
 *   and a lapse (Again) sets post-lapse stability from the prior stability, difficulty and R
 *   instead of always cutting to a quarter (12 Dec 2026, engine lane; before that,
 *   {@code lastReviewedAt} was stored but never read, so growth was identical early or late).</li>
 *   <li>Retrievability is the published FSRS forgetting curve R(t,S) = (1 + 19/81 x t/S)^-0.5,
 *   so R = 0.90 exactly when t = S. R is a model estimate, never a measurement of this
 *   learner; every graded review with a prior state is logged with its predicted R to
 *   {@link ReviewLog} so the estimate can be calibrated against real outcomes.</li>
 *   <li>The next interval is the stability at a target retrievability of 0.90 — the FSRS
 *   default — tightened to 0.93 while the learner is systematically overconfident (see
 *   below), so the check comes sooner. Intervals are whole days, 1–180.</li>
 * </ul>
 *
 * <p>Per-learner signals feeding the schedule, all already in the app:
 * <ul>
 *   <li>{@link ConfidenceCalibration}: the aggregate "certain" accuracy. When the learner's
 *   stated certainty was right under 70% of the time, the target retrievability tightens (one
 *   channel only — the grade is not also marked down, audit Area 3): a learner who thinks they
 *   know it but does not gets checked sooner. With no "certain" taps yet there is no
 *   adjustment at all.</li>
 *   <li>{@link AdaptiveDifficulty}: the 1–5 difficulty ladder acts as a small prior on the
 *   first stability (a stronger learner starts slightly more stable), clamped to ±20%.</li>
 * </ul>
 *
 * <p>State is one JSON object per lesson under {@code review.state.<lessonId>} in the same
 * {@link KeyValueStore} as the schedule. A malformed or missing state reads as "no history":
 * the next assessment starts from the initial stability, never from a guessed value. The
 * schedule itself still lives under LessonReview's {@code review.due.*} / {@code review.last.*}
 * keys, so existing due listings keep working.
 */
final class AdaptiveReview {

    /** FSRS grades. */
    static final int AGAIN = 1;
    static final int HARD = 2;
    static final int GOOD = 3;
    static final int EASY = 4;

    static final String STATE_PREFIX = "review.state.";

    /** Target retrievability: the FSRS default, and the tighter target while overconfident. */
    static final double TARGET_RETRIEVABILITY = 0.90;
    static final double OVERCONFIDENT_TARGET_RETRIEVABILITY = 0.93;
    /** Below this "certain" accuracy the learner's confidence is treated as unreliable. */
    static final double OVERCONFIDENT_THRESHOLD = 0.70;

    static final int MIN_INTERVAL_DAYS = 1;
    static final int MAX_INTERVAL_DAYS = 180;
    static final double MIN_STABILITY_DAYS = 0.3;
    static final double MAX_STABILITY_DAYS = 365.0;
    /** Growth in one review is capped at 3x, however late the successful recall was. */
    static final double MAX_GROWTH_PER_REVIEW = 3.0;

    /**
     * Published FSRS default weights (FSRS-5 default parameter set), used as
     * <em>starting values only</em> — they were fitted on flashcard corpora, not on
     * this learner or on lesson quizzes, and nothing here claims otherwise.
     * Recall growth uses w8/w9/w10 with the Hard penalty w15 and Easy bonus w16;
     * post-lapse stability uses w11/w12/w13/w14. {@link ReviewLog} collects the
     * predicted-vs-actual evidence a future personal fit would need.
     */
    static final double W_GROWTH_SCALE = 1.54575;   // w8
    static final double W_GROWTH_STABILITY = 0.1192; // w9
    static final double W_GROWTH_R = 1.01925;        // w10
    static final double W_LAPSE_SCALE = 1.9395;      // w11
    static final double W_LAPSE_DIFFICULTY = 0.11;   // w12
    static final double W_LAPSE_STABILITY = 0.29605; // w13
    static final double W_LAPSE_R = 2.2698;          // w14
    static final double W_HARD_PENALTY = 0.2315;     // w15
    static final double W_EASY_BONUS = 2.9898;       // w16

    /** Initial stability in days by grade (index 0 unused). Starting values in the FSRS range. */
    static final double[] INITIAL_STABILITY_DAYS = {0, 0.4, 1.0, 2.5, 5.0};

    static final long DAY_MS = 86400000L;

    /** Honest label: published FSRS starting values, not fitted to this learner. */
    static final String HONESTY_LABEL =
            "FSRS-like scheduling with published starting values — not fitted to you yet.";

    /** No personal parameter fit is even attempted below this many scored reviews. */
    static final int MIN_FIT_N = 50;

    /** True only when a personal fit may be attempted; fitting itself is not claimed here. */
    static boolean fitEligible(int scoredReviews) {
        return scoredReviews >= MIN_FIT_N;
    }

    private AdaptiveReview() {
    }

    static String stateKey(String lessonId) {
        return STATE_PREFIX + lessonId;
    }

    /** One lesson's memory state. Null fields never occur: a malformed stored state reads as null. */
    static final class State {
        double stabilityDays;
        double difficulty;
        int reps;
        int lapses;
        long lastReviewedAt;

        State(double stabilityDays, double difficulty, int reps, int lapses, long lastReviewedAt) {
            this.stabilityDays = stabilityDays;
            this.difficulty = difficulty;
            this.reps = reps;
            this.lapses = lapses;
            this.lastReviewedAt = lastReviewedAt;
        }
    }

    /**
     * Grades one assessment. {@code ratio} is right/total from the stored quiz score, or below 0
     * when there is no quiz evidence (returns -1: no grade). {@code certainAccuracy} is
     * {@link ConfidenceCalibration#certainAccuracy}, or -1 when never measured; overconfidence
     * adjusts the target retrievability only ({@link #targetRetrievability}) and never the grade
     * (audit Area 3, 12 Dec 2026: one channel, or the same signal is counted twice).
     */
    static int gradeFor(double ratio, boolean wasDue, double certainAccuracy) {
        if (ratio < 0 || ratio > 1) return -1;
        int grade;
        if (ratio >= 1.0) grade = wasDue ? EASY : GOOD;
        else if (ratio >= 0.9) grade = GOOD;
        else if (ratio >= 0.6) grade = HARD;
        else grade = AGAIN;
        return grade;
    }

    /** The retrievability target for the next interval: tighter while overconfident. */
    static double targetRetrievability(double certainAccuracy) {
        return certainAccuracy >= 0 && certainAccuracy < OVERCONFIDENT_THRESHOLD
                ? OVERCONFIDENT_TARGET_RETRIEVABILITY : TARGET_RETRIEVABILITY;
    }

    /**
     * Predicted retrievability after {@code elapsedDays} at {@code stabilityDays}:
     * R(t,S) = (1 + 19/81 x t/S)^-0.5, the published FSRS forgetting curve.
     * R = 1 at t = 0 and exactly 0.90 at t = S. A model estimate from starting
     * values, not a measurement. Returns -1 for a non-positive stability
     * (no state, no estimate — never a guessed number).
     */
    static double retrievability(double elapsedDays, double stabilityDays) {
        if (stabilityDays <= 0) return -1;
        double t = Math.max(0.0, elapsedDays);
        return Math.pow(1.0 + (19.0 / 81.0) * t / stabilityDays, -0.5);
    }

    /** Predicted R for a stored lesson now, or -1 when there is no usable state. */
    static double predictedRetrievability(KeyValueStore store, String lessonId, long now) {
        State state = readState(store, lessonId);
        if (state == null || state.lastReviewedAt <= 0) return -1;
        double elapsedDays = Math.max(0.0, (now - state.lastReviewedAt) / (double) DAY_MS);
        return retrievability(elapsedDays, state.stabilityDays);
    }

    /**
     * Stability after a successful recall (Hard/Good/Easy), FSRS-shaped:
     * S' = S x (1 + e^w8 x (11-D) x S^-w9 x (e^{w10(1-R)} - 1) x gradeFactor),
     * capped at {@link #MAX_GROWTH_PER_REVIEW}x. The (1-R) term is the point:
     * recalling while R is still ~1 (checked far too early) grows stability
     * almost not at all; recalling after real fading grows it most. Weights
     * are published starting values, not fitted (see the w* constants).
     */
    static double stabilityAfterRecall(double stabilityDays, double difficulty,
                                       double retrievability, int grade) {
        double r = Math.max(0.0, Math.min(1.0, retrievability));
        double gradeFactor = grade == HARD ? W_HARD_PENALTY : grade == EASY ? W_EASY_BONUS : 1.0;
        double growth = Math.exp(W_GROWTH_SCALE) * (11.0 - clampDifficulty(difficulty))
                * Math.pow(Math.max(MIN_STABILITY_DAYS, stabilityDays), -W_GROWTH_STABILITY)
                * (Math.exp(W_GROWTH_R * (1.0 - r)) - 1.0) * gradeFactor;
        double next = stabilityDays * (1.0 + growth);
        return Math.min(next, Math.min(stabilityDays * MAX_GROWTH_PER_REVIEW, MAX_STABILITY_DAYS));
    }

    /**
     * Post-lapse stability (Again), FSRS-shaped:
     * S' = w11 x D^-w12 x ((S+1)^w13 - 1) x e^{w14(1-R)}, floored at
     * {@link #MIN_STABILITY_DAYS} and capped at half the prior stability. A lapse
     * after a long gap (low R — the material had genuinely faded) retains more
     * stability than a lapse while R was still high (it never really stuck);
     * a harder lesson retains less. Replaces the old flat quarter-cut.
     */
    static double stabilityAfterLapse(double stabilityDays, double difficulty,
                                      double retrievability) {
        double r = Math.max(0.0, Math.min(1.0, retrievability));
        double next = W_LAPSE_SCALE
                * Math.pow(clampDifficulty(difficulty), -W_LAPSE_DIFFICULTY)
                * (Math.pow(Math.max(0.0, stabilityDays) + 1.0, W_LAPSE_STABILITY) - 1.0)
                * Math.exp(W_LAPSE_R * (1.0 - r));
        // Capped at half the prior stability: a failed check always comes
        // back materially sooner, however long the gap was.
        double cap = Math.max(MIN_STABILITY_DAYS, stabilityDays * 0.5);
        return Math.max(MIN_STABILITY_DAYS, Math.min(next, cap));
    }

    /** First-review stability for a grade, with the difficulty ladder as a ±20% prior. */
    static double initialStabilityDays(int grade, int adaptiveLevel) {
        int level = Math.max(AdaptiveDifficulty.MIN_LEVEL,
                Math.min(AdaptiveDifficulty.MAX_LEVEL, adaptiveLevel));
        double prior = 1.0 + 0.1 * (level - AdaptiveDifficulty.START_LEVEL);
        prior = Math.max(0.8, Math.min(1.2, prior));
        return INITIAL_STABILITY_DAYS[clampGrade(grade)] * prior;
    }

    /** Stored state, or null when there is none or it is malformed (never guessed). */
    static State readState(KeyValueStore store, String lessonId) {
        if (store == null || lessonId == null || lessonId.trim().isEmpty()) return null;
        try {
            String raw = store.get(stateKey(lessonId), "");
            if (raw == null || raw.trim().isEmpty()) return null;
            JSONObject json = new JSONObject(raw);
            double stability = json.optDouble("s", -1);
            double difficulty = json.optDouble("d", -1);
            if (stability <= 0 || difficulty < 1 || difficulty > 10) return null;
            return new State(stability, difficulty, json.optInt("reps", 0),
                    json.optInt("lapses", 0), json.optLong("at", 0));
        } catch (Exception ignored) {
            return null;
        }
    }

    static void writeState(KeyValueStore store, String lessonId, State state) {
        if (store == null || lessonId == null || state == null) return;
        try {
            JSONObject json = new JSONObject()
                    .put("s", state.stabilityDays)
                    .put("d", state.difficulty)
                    .put("reps", state.reps)
                    .put("lapses", state.lapses)
                    .put("at", state.lastReviewedAt);
            store.put(stateKey(lessonId), json.toString());
        } catch (Exception ignored) {
            // A failed write leaves the previous state in place; the schedule still writes its due date.
        }
    }

    /**
     * Records one graded assessment and returns the next due time in epoch millis. The caller
     * passes the learner signals so this stays a pure function of the store: the "certain"
     * accuracy and the difficulty-ladder level. A grade of -1 (no quiz evidence) returns 0 and
     * writes nothing — the caller falls back to the legacy interval.
     */
    static long scheduleNext(KeyValueStore store, String lessonId, int grade,
                             double certainAccuracy, int adaptiveLevel, long now) {
        return scheduleNext(store, lessonId, grade, certainAccuracy, adaptiveLevel, -1, now);
    }

    /**
     * As above, with the quiz {@code ratio} (-1 when unknown) so the review can
     * be logged to {@link ReviewLog} with the R predicted <em>before</em> this
     * outcome — the calibration evidence. Only reviews with a prior state are
     * logged: a first review has no prediction to score.
     */
    static long scheduleNext(KeyValueStore store, String lessonId, int grade,
                             double certainAccuracy, int adaptiveLevel, double ratio, long now) {
        if (grade < AGAIN || grade > EASY) return 0L;
        State state = readState(store, lessonId);
        double stability;
        double difficulty;
        int reps;
        int lapses;
        if (state == null) {
            stability = initialStabilityDays(grade, adaptiveLevel);
            difficulty = 5.0;
            reps = 0;
            lapses = 0;
        } else {
            stability = state.stabilityDays;
            difficulty = state.difficulty;
            reps = state.reps;
            lapses = state.lapses;
            // Elapsed time is read at last: how far recall had faded (R) when
            // this check happened scales both growth and the lapse outcome.
            // A state without a timestamp cannot support an R estimate: it is
            // logged as no prediction (-1) and growth uses the target R, the
            // neutral assumption, stated here rather than hidden.
            double elapsedDays = state.lastReviewedAt > 0
                    ? Math.max(0.0, (now - state.lastReviewedAt) / (double) DAY_MS) : -1;
            double predictedR = elapsedDays >= 0
                    ? retrievability(elapsedDays, stability) : -1;
            double rForGrowth = predictedR >= 0 ? predictedR : TARGET_RETRIEVABILITY;
            ReviewLog.append(store, lessonId, elapsedDays, predictedR, grade, ratio,
                    certainAccuracy, now);
            if (grade == AGAIN) {
                stability = stabilityAfterLapse(stability, difficulty, rForGrowth);
                lapses++;
            } else {
                // Good recall lowers difficulty; hard recall raises it. The pivot sits
                // half a grade below Good (FSRS itself pivots on Good, leaving a Good
                // review unchanged) so Good moves difficulty down, not nowhere.
                difficulty = clampDifficulty(difficulty - 0.5 * (grade - GOOD + 0.5));
                stability = stabilityAfterRecall(stability, difficulty, rForGrowth, grade);
            }
        }
        reps++;
        State next = new State(stability, difficulty, reps, lapses, now);
        writeState(store, lessonId, next);
        // Lane G1: the interval is scaled by the multiplier fitted to this
        // learner's due-recall outcomes. With no logged outcomes the fit is
        // exactly the 1.0 prior, so the schedule is unchanged until evidence
        // exists. Bounded 0.6-1.5 in EngineCalibration.
        double fittedMultiplier = EngineCalibration.fitted(store).intervalMultiplier;
        int intervalDays = intervalDays(stability, certainAccuracy, fittedMultiplier);
        return now + intervalDays * DAY_MS;
    }

    /**
     * Whole-day interval for a stability at the target retrievability, clamped
     * to 1–180 days. Exact inverse of R(t,S): t = S x 81/19 x (target^-2 - 1),
     * so a 0.90 target returns the stability itself. The deferred personal
     * multiplier ({@link ReviewLog#personalMultiplier}) is 1.0 today — no
     * auto-fit — and is applied here so the one place it would act is explicit.
     */
    static int intervalDays(double stabilityDays, double certainAccuracy) {
        return intervalDays(stabilityDays, certainAccuracy, 1.0);
    }

    /** As above, scaled by the fitted interval multiplier (Lane G1; 1.0 = prior). */
    static int intervalDays(double stabilityDays, double certainAccuracy, double fittedMultiplier) {
        double target = targetRetrievability(certainAccuracy);
        double multiplier = Math.max(EngineCalibration.MIN_INTERVAL_MULTIPLIER,
                Math.min(EngineCalibration.MAX_INTERVAL_MULTIPLIER, fittedMultiplier));
        double interval = stabilityDays * Math.log(target) / Math.log(TARGET_RETRIEVABILITY)
                * multiplier;
        int days = (int) Math.round(interval);
        return Math.max(MIN_INTERVAL_DAYS, Math.min(MAX_INTERVAL_DAYS, days));
    }

    /**
     * Predicted retrievability right now for a stored state: the 0.90 target
     * decayed by elapsed time over stability (the same curve intervalDays
     * inverts). -1 when there is no state to predict from. Lane G1 logs this
     * as the "predicted" side of a due-recall outcome.
     */
    static double predictedRetrievability(State state, long now) {
        if (state == null || state.stabilityDays <= 0 || state.lastReviewedAt <= 0) return -1;
        double elapsedDays = Math.max(0.0, (now - state.lastReviewedAt) / (double) DAY_MS);
        double r = Math.pow(TARGET_RETRIEVABILITY, elapsedDays / state.stabilityDays);
        return Math.max(0.01, Math.min(0.99, r));
    }

    private static int clampGrade(int grade) {
        return Math.max(AGAIN, Math.min(EASY, grade));
    }

    private static double clampDifficulty(double difficulty) {
        return Math.max(1.0, Math.min(10.0, difficulty));
    }

}
