package com.pitchcraft.coach;


import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Calibration host wiring (gap lane A2, 12 Dec 2026) — the consumption layer
 * the W5.3 / G1 / viva / engine lanes left as seams:
 *
 * <ul>
 *   <li>Pre-task prediction ({@link PreTaskPredictionView} /
 *   {@link AssessmentCalibration}) is hosted by guided match analysis,
 *   teach-back, Coach K viva, the match simulator (setup → debrief) and the
 *   lesson quiz. Each host commits <em>before</em> the graded work and settles
 *   with the score that host already produces — no host invents a second
 *   score, and an unmeasurable attempt (no teaching points, no tested
 *   principles, abandoned viva) discards the pending prediction instead of
 *   fabricating a 0.</li>
 *   <li>The W5.3 {@code OutcomeSink} seam is wired to G1's
 *   {@link EngineCalibration} log as kind {@code assessment}, deduplicated by
 *   task id and excluded from G1's fits/Brier/confidence bands: the learner
 *   calibration claim is owned once, by {@link AssessmentCalibration}; the G1
 *   row is the audit trail, never a second count of the same moment.</li>
 *   <li>The simulator's legacy {@link Calibration} match prediction is
 *   superseded, not stacked: new matches commit here, a stale legacy pending
 *   is discarded unsettled, and legacy settled history stays read-merged by
 *   {@link AssessmentCalibration} exactly as W5.3 designed. The
 *   easier-next-match rule reads the same overshoot streak from the new
 *   entries once they exist.</li>
 *   <li>The lesson quiz prediction is the learner's number, owned here;
 *   {@link ReviewLog} keeps the model's predicted retrievability. The reveal
 *   shows both, labelled — {@code ReviewLog.recordPrediction} is deliberately
 *   not called, so one prediction is never scored in two summaries.</li>
 *   <li>{@code viva.followup.v1} is consumed by the daily planner (mission
 *   slot, route {@code viva}) and surfaced in the portfolio with
 *   {@code viva.evidence.v1} competency lines. Portfolio lines carry n and
 *   are <em>not</em> added to judged-evidence totals: a viva counted there
 *   and again as calibration would be the same attempt twice.</li>
 * </ul>
 *
 * <p>Guided → solo → feedback is preserved per host: the prediction card
 * carries a scaffold line that fades on settled predictions for that task
 * type, hosts keep their own guided/solo staging untouched, and feedback
 * always states n and whether the curve is claimable yet ("uncalibrated"
 * until {@link AssessmentCalibration#CURVE_MIN_N} settled with readable
 * bands). Pure Java + org.json; no Android types, so every rule is unit
 * tested end to end.
 */
final class CalibrationHosts {

    /** Planner value of an open viva follow-up in the mission slot. Stated
     * estimate, same order as the calibration planner bonuses; combined
     * positive bonus stays under {@link AssessmentCalibration#BONUS_COMBINED_CAP}
     * via {@link #combinedBonus}. */
    static final double VIVA_FOLLOWUP_BONUS = 0.002;
    /** Minutes a viva defence is estimated at in the mission slot. */
    static final double VIVA_MINUTES = 6.0;

    private CalibrationHosts() {
    }

    // ------------------------------------------------------------- task ids
    // One id per task *instance*: re-entering the same attempt reuses the id
    // (prediction stays locked, settle stays once); a genuinely new attempt
    // gets a new id and may predict again.

    static String analysisId(String sessionId) {
        return "analysis:" + clean(sessionId);
    }

    /** Ordinal = teach-backs already recorded, so the next attempt differs. */
    static String teachBackId(String lessonId, int recordedBefore) {
        return "teach-back:" + clean(lessonId) + ":" + Math.max(0, recordedBefore);
    }

    static String vivaId(String typeId, long startedAt) {
        return "viva:" + clean(typeId) + ":" + startedAt;
    }

    static String simulatorId(String matchId) {
        return "simulator:" + clean(matchId);
    }

    /** Day-scoped: a same-day quiz retake cannot re-predict or re-settle. */
    static String lessonQuizId(String lessonId, String day) {
        return "lesson-quiz:" + clean(lessonId) + ":" + clean(day);
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    // --------------------------------------------------------- outcome sink

    private static KeyValueStore sinkStore;

    /**
     * Wires the W5.3 sink to G1's log. Idempotent; safe to call from every
     * host. The mirror is deduplicated in
     * {@link EngineCalibration#recordAssessment}, so reinstalling or
     * replaying a settle can never double-log.
     */
    static synchronized void installOutcomeSink(KeyValueStore store) {
        if (store == null) return;
        sinkStore = store;
        AssessmentCalibration.setOutcomeSink(null);
    }

    // --------------------------------------------------------------- settle

    /** Settles with a measured percent; installs the sink first. Null when
     * no prediction was committed (post-hoc predictions stay refused). */
    static AssessmentCalibration.Entry settlePercent(KeyValueStore store, String taskId,
                                                     int measuredPct, long now) {
        installOutcomeSink(store);
        return AssessmentCalibration.settle(store, taskId, measuredPct, now);
    }

    /** Settles with a 0..1 ratio (lesson quiz). Ratio outside 0..1 settles nothing. */
    static AssessmentCalibration.Entry settleRatio(KeyValueStore store, String taskId,
                                                   double ratio, long now) {
        if (ratio < 0 || ratio > 1) return null;
        return settlePercent(store, taskId, (int) Math.round(ratio * 100.0), now);
    }

    /** Settles with a rubric average on a 0..10 scale (guided analysis). */
    static AssessmentCalibration.Entry settleRubric10(KeyValueStore store, String taskId,
                                                      double average10, long now) {
        if (average10 < 0 || average10 > 10) return null;
        return settlePercent(store, taskId, (int) Math.round(average10 * 10.0), now);
    }

    /**
     * Settles with covered/total coverage (teach-back). Total 0 means the
     * attempt was unmeasurable: the pending prediction is discarded and
     * null returned — never settled as 0%.
     */
    static AssessmentCalibration.Entry settleCoverage(KeyValueStore store, String taskId,
                                                      int covered, int total, long now) {
        if (total <= 0) {
            discard(store, taskId);
            return null;
        }
        int pct = (int) Math.round(100.0 * Math.max(0, Math.min(covered, total)) / total);
        return settlePercent(store, taskId, pct, now);
    }

    /** Drops an unsettled prediction (abandoned / unmeasurable attempt). */
    static boolean discard(KeyValueStore store, String taskId) {
        return AssessmentCalibration.discardPending(store, taskId);
    }

    // ------------------------------------------------- scaffold + honesty

    static int settledCount(KeyValueStore store, String taskType) {
        int n = 0;
        for (AssessmentCalibration.Entry e : AssessmentCalibration.settled(store)) {
            if (taskType == null || taskType.equals(e.taskType)) n++;
        }
        return n;
    }

    /**
     * Guided → prompted → unaided for the prediction itself, fading on
     * settled predictions of this task type. The host's own scaffolding is
     * untouched; this only stages how much method help the card shows.
     */
    static String scaffoldLine(KeyValueStore store, String taskType) {
        int n = settledCount(store, taskType);
        if (n < 2) {
            return "Guided: predict the score you will actually get, not the one "
                    + "you want — the gap afterwards is the training signal ("
                    + n + " settled so far).";
        }
        if (n < 5) {
            return "Prompted: commit a number before you start (" + n
                    + " settled so far); afterwards compare predicted vs measured.";
        }
        return "Unaided: your call, locked before the task (" + n + " settled so far).";
    }

    /** Honesty label: n always, "uncalibrated" until the curve is claimable. */
    static String honestyLine(KeyValueStore store) {
        List<AssessmentCalibration.Entry> settled = AssessmentCalibration.settled(store);
        int n = settled.size();
        if (!AssessmentCalibration.curveClaimable(settled)) {
            return "Calibration: uncalibrated — n=" + n + " settled predictions; "
                    + "no pattern is claimed below n=" + AssessmentCalibration.PATTERN_MIN_N
                    + " and the curve needs n≥" + AssessmentCalibration.CURVE_MIN_N
                    + " across readable bands.";
        }
        return "Calibration: n=" + n + " settled predictions — bands are readable; "
                + "patterns are named only where n and the shrunk gap earn it.";
    }

    /** Predicted-vs-measured feedback with n; "" when nothing settled. */
    static String feedbackLine(KeyValueStore store, String taskId) {
        for (AssessmentCalibration.Entry e : AssessmentCalibration.entries(store)) {
            if (!e.taskId.equals(taskId) || !e.settled()) continue;
            int gap = e.gap();
            return "You predicted " + e.predicted + "%, measured " + e.measured + "% ("
                    + (gap > 0 ? "+" + gap : String.valueOf(gap)) + " pts). "
                    + (Math.abs(gap) <= 10
                            ? "Close — that is what calibrated foresight looks like. "
                            : gap > 0
                                    ? "Prediction ran ahead of the evidence this time. "
                                    : "You measured stronger than you predicted. ")
                    + honestyLine(store);
        }
        return "";
    }

    // ------------------------------------------------------------ simulator

    /**
     * Two settled simulator overshoots in a row (gap ≥ legacy threshold)
     * start the next match one step easier — the P0-7 rule, read from the
     * new entries once any exist, else from the legacy store it supersedes.
     * Never both: that would count one match twice.
     */
    static boolean simulatorOvershootStreak(KeyValueStore store) {
        List<AssessmentCalibration.Entry> sim = new ArrayList<>();
        for (AssessmentCalibration.Entry e : AssessmentCalibration.settled(store)) {
            if (AssessmentCalibration.TASK_SIMULATOR.equals(e.taskType) && !e.legacy) {
                sim.add(e);
            }
        }
        if (!sim.isEmpty()) {
            if (sim.size() < 2) return false;
            AssessmentCalibration.Entry last = sim.get(sim.size() - 1);
            AssessmentCalibration.Entry prev = sim.get(sim.size() - 2);
            return last.gap() >= Calibration.OVERCONFIDENT_GAP
                    && prev.gap() >= Calibration.OVERCONFIDENT_GAP;
        }
        return new Calibration.Store(store).summary(Calibration.KIND_MATCH).overconfident;
    }

    // ------------------------------------------------------ viva consumption
    // Held with the viva lane: CoachKViva is not in this batch, so the
    // follow-up reader, planner why-line and portfolio viva lines ship with
    // it rather than referencing a class that does not exist yet.

    /**
     * Combined positive planner bonus under the W5.3 cap: calibration theme
     * bonus + viva follow-up bonus + any existing bonus never stack past
     * {@link AssessmentCalibration#BONUS_COMBINED_CAP}, so two signals from
     * the same attempt cannot swamp the plan through two doors.
     */
    static double combinedBonus(double existing, double calibration, double viva) {
        double total = existing + Math.max(0, calibration) + Math.max(0, viva);
        return Math.min(AssessmentCalibration.BONUS_COMBINED_CAP, total);
    }

    /**
     * Portfolio surfacing: the calibration honesty line. Labelled as the
     * same attempts the calibration loop reads — display only, never added
     * to judged-evidence totals.
     */
    static List<String> portfolioLines(KeyValueStore store) {
        List<String> out = new ArrayList<>();
        if (store == null) return out;
        if (settledCount(store, null) > 0) {
            out.add(honestyLine(store)
                    + " Same attempts as the evidence above — counted once, here as foresight.");
        }
        return out;
    }

    static String lessonQuizReveal(KeyValueStore store, String lessonId, String day,
                                   double ratio, long now) {
        String id = lessonQuizId(lessonId, day);
        AssessmentCalibration.Entry e = settleRatio(store, id, ratio, now);
        int predicted = e == null ? -1 : e.predicted;
        if (predicted < 0) {
            for (AssessmentCalibration.Entry x : AssessmentCalibration.entries(store)) {
                if (x.taskId.equals(id) && x.settled()) predicted = x.predicted;
            }
        }
        double modelR = ReviewLogModelR.predictedR(store, lessonId, now);
        String reveal = ReviewLog.revealLine(predicted, ratio, modelR);
        if (reveal.isEmpty()) return "";
        return reveal + " " + honestyLine(store)
                + " Your prediction is scored once, in the calibration loop; "
                + "the model estimate is the schedule's, not yours.";
    }

    /** Indirection so the reveal stays testable without the FSRS store shape. */
    static final class ReviewLogModelR {
        private ReviewLogModelR() {
        }

        static double predictedR(KeyValueStore store, String lessonId, long now) {
            try {
                return AdaptiveReview.predictedRetrievability(store, lessonId, now);
            } catch (Exception ignored) {
                return -1;
            }
        }
    }

    static String formatPct(double ratio) {
        return String.format(Locale.ROOT, "%.0f%%", ratio * 100.0);
    }
}
