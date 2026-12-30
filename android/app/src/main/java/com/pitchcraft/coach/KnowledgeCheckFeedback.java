package com.pitchcraft.coach;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lesson knowledge checks, given the full feedback loop (Lane 6 deepening, 2026-12-03).
 *
 * <p>The thinnest surface of the five. Decision Trainer, Match Review, the session debrief
 * and track-level feedback all run the loop ({@link FeedbackLoop#run}); a lesson knowledge
 * check did not. A quiz answer only counted right/total (LearnHub.finishQuiz writes
 * {@code quiz.<lessonId>} and {@code mastery.<lessonId>}) — a wrong answer got no data
 * check, no rubric on the reason behind it, and no Coach K challenge, so the one moment a
 * learner most needs the loop is the moment it was absent.
 *
 * <p>This class runs one knowledge-check answer through the loop's three steps, in quiz
 * order, mirroring {@link FeedbackLoop#run} so a check records exactly what a loop
 * exercise records:
 * <ol>
 *   <li>Data check (Lane A): the answer plus its written reason, checked against the match
 *       log where one exists. A quiz with no log behind it records INCONCLUSIVE, never a
 *       verdict invented from the question text.</li>
 *   <li>Rubric (Lane C): the four texts are scored — the answer as the observation, the
 *       reason in the learner's own words as the interpretation, the "wrong if…" line as
 *       the falsification, the named principle as the principle — and recorded under the
 *       lesson id, so {@link TrackFeedback} reads it like any other lesson submission
 *       (one last-10 window per lesson, shared with the lesson's written loop exercises;
 *       per-question granularity is not stored).</li>
 *   <li>Reasoning challenge (Lane 6): {@link CoachKReasoningChallenge} with the kind the
 *       outcome calls for ({@link CoachKReasoningChallenge#kindForQuizOutcome} — a wrong
 *       answer gets the mind-changer, a right answer with a thin falsification gets the
 *       falsification), sent with the full context: the question, prior attempts at it,
 *       the data verdict, the principle.</li>
 * </ol>
 *
 * <p>The result is delivered once, when the challenge resolves, through
 * {@link Listener#onFeedback(Result)} — a quiz already shows right/wrong immediately, so
 * there is no stage-1 callback to race it. The result carries the next step in one plain
 * line ({@link #nextStepFor}): what to do next, not a score to admire. The calibration
 * for {@link FeedbackRubricDescriptors.ExerciseType#KNOWLEDGE_CHECK} applies throughout:
 * falsification counts less here — one "wrong if…" line is enough.
 *
 * <p>Fail-closed like the loop: a missing, failing or silent challenger still delivers the
 * result with the plain unavailable reason, the data check and rubric already recorded,
 * and no challenge invented. A null challenger is allowed and means the same.
 *
 * <p>Pure Java except the {@link JSONArray} factory argument; no Android views, no storage
 * of its own. Implemented, not compiled or run.
 */
final class KnowledgeCheckFeedback {

    /** One checked answer: the verdict, the rubric, the challenge (or its absence), the next step. */
    static final class Result {
        final String lessonId;
        final String questionId;
        final boolean correct;
        /** Lane A verdict; null when the data check itself failed. */
        final FeedbackDataCheck.Verdict verdict;
        /** Lane C rubric; null when scoring threw. */
        final FeedbackRubric.RubricResult rubric;
        /** The reasoning challenge once it arrives; null while pending or when unavailable. */
        final Challenger.Challenge challenge;
        /** Plain reason once Coach K is known unavailable; null otherwise. */
        final String challengeUnavailableReason;
        /**
         * The self-contained fallback challenge (Lane 6 deepening 5): written by the app
         * from the kind alone, carried together with the unavailable reason — never a
         * Coach K reply, and "" when a real challenge arrived.
         */
        final String fallbackChallenge;
        /** One plain line: what to do next. */
        final String nextStep;
        /** The weakest rubric axis ("observation", "interpretation", "falsification", "principle"), or "". */
        final String weakestAxis;

        Result(String lessonId, String questionId, boolean correct,
               FeedbackDataCheck.Verdict verdict, FeedbackRubric.RubricResult rubric,
               Challenger.Challenge challenge, String challengeUnavailableReason,
               String nextStep, String weakestAxis) {
            this(lessonId, questionId, correct, verdict, rubric, challenge,
                    challengeUnavailableReason, "", nextStep, weakestAxis);
        }

        Result(String lessonId, String questionId, boolean correct,
               FeedbackDataCheck.Verdict verdict, FeedbackRubric.RubricResult rubric,
               Challenger.Challenge challenge, String challengeUnavailableReason,
               String fallbackChallenge, String nextStep, String weakestAxis) {
            this.lessonId = lessonId == null ? "" : lessonId;
            this.questionId = questionId == null ? "" : questionId;
            this.correct = correct;
            this.verdict = verdict;
            this.rubric = rubric;
            this.challenge = challenge;
            this.challengeUnavailableReason = challengeUnavailableReason;
            this.fallbackChallenge = fallbackChallenge == null ? "" : fallbackChallenge;
            this.nextStep = nextStep == null ? "" : nextStep;
            this.weakestAxis = weakestAxis == null ? "" : weakestAxis;
        }

        /** True once the challenge or the unavailable note has arrived. */
        boolean hasChallenge() {
            return challenge != null;
        }

        /** The plain unavailable sentence for display (see {@link CoachKReasoningChallenge#unavailableNote}). */
        String unavailableNote() {
            if (challengeUnavailableReason == null) return "";
            return CoachKReasoningChallenge.unavailableNote(challengeUnavailableReason);
        }

        /** One line joining the verdict, the rubric total and the next step. */
        String summaryLine() {
            String verdictText = verdict == null ? "no verdict" : String.valueOf(verdict);
            int total = 0;
            if (rubric != null) {
                total = rubric.observation + rubric.interpretation + rubric.falsification + rubric.principle;
            }
            return (correct ? "Right" : "Wrong") + " — data check: " + verdictText
                    + ", rubric " + total + "/40. " + nextStep;
        }
    }

    /** Receives the assembled result exactly once, when the challenge resolves. */
    interface Listener {
        void onFeedback(Result result);
    }

    private final DataChecker dataChecker;
    private final CoachKReasoningChallenge challenger;
    private final RubricScorer rubricScorer;
    private final MatchDataSource source;
    /**
     * The curriculum track this check records under (Lane 6 deepening 5): "" means no
     * track is known, and the check records globally only. Set via {@link #forTrack}.
     */
    private final String trackId;

    KnowledgeCheckFeedback(DataChecker dataChecker, CoachKReasoningChallenge challenger,
                           RubricScorer rubricScorer, MatchDataSource source) {
        this(dataChecker, challenger, rubricScorer, source, "");
    }

    KnowledgeCheckFeedback(DataChecker dataChecker, CoachKReasoningChallenge challenger,
                           RubricScorer rubricScorer, MatchDataSource source, String trackId) {
        if (dataChecker == null) throw new IllegalArgumentException("DataChecker must not be null.");
        if (rubricScorer == null) throw new IllegalArgumentException("RubricScorer must not be null.");
        if (source == null) throw new IllegalArgumentException("MatchDataSource must not be null.");
        this.dataChecker = dataChecker;
        // A null challenger is allowed: the result then reports Coach K unavailable.
        this.challenger = challenger;
        this.rubricScorer = rubricScorer;
        this.source = source;
        this.trackId = trackId == null ? "" : trackId;
    }

    /** A check for one track, sharing this instance's collaborators. Blank means no track. */
    KnowledgeCheckFeedback forTrack(String trackId) {
        return new KnowledgeCheckFeedback(dataChecker, challenger, rubricScorer, source, trackId);
    }

    /**
     * The curriculum track id for one lesson, from the curriculum's track list (Lane 6
     * deepening 5): the track whose lessons array holds a lesson with this id. "" when
     * the lesson is in no track, the list is missing, or anything is malformed — the
     * caller then records globally only, never guesses a track.
     */
    static String trackIdForLesson(JSONArray tracks, String lessonId) {
        if (tracks == null || lessonId == null || lessonId.trim().isEmpty()) return "";
        String wanted = lessonId.trim();
        for (int i = 0; i < tracks.length(); i++) {
            org.json.JSONObject track = tracks.optJSONObject(i);
            if (track == null) continue;
            JSONArray lessons = track.optJSONArray("lessons");
            if (lessons == null) continue;
            for (int j = 0; j < lessons.length(); j++) {
                org.json.JSONObject lesson = lessons.optJSONObject(j);
                if (lesson != null && wanted.equals(lesson.optString("id"))) {
                    return track.optString("id", "");
                }
            }
        }
        return "";
    }

    /**
     * Assembly point, mirroring {@link FeedbackLoop#withCoachAsk}: builds the check from the
     * existing Coach K hook. Null-tolerant like the loop's factory — a null coach yields an
     * unavailable challenge, never a crash; a null store skips recording but still answers.
     */
    static KnowledgeCheckFeedback withCoachAsk(CoachAsk coach, JSONArray events, KeyValueStore store) {
        CoachKReasoningChallenge c = null;
        if (coach != null) {
            try {
                c = new CoachKReasoningChallenge(coach);
            } catch (Exception ignored) {
                c = null;
            }
        }
        MatchDataReport report;
        try {
            report = MatchDataReport.fromEvents(events);
        } catch (Exception ignored) {
            report = MatchDataReport.of(null);
        }
        RubricScorer scorer;
        try {
            scorer = new FeedbackRubric(store);
        } catch (Exception ignored) {
            return null; // no scorer, no check — callers tolerate null.
        }
        return new KnowledgeCheckFeedback(new DataChecker.Adapter(), c, scorer,
                new LoggedEventDataSource(report));
    }

    /**
     * Runs one knowledge-check answer through the loop. The result is delivered exactly once
     * to {@code listener} when the challenge resolves (or is known unavailable); a null
     * listener is tolerated and the check is still recorded.
     *
     * @param lessonId the lesson the check belongs to; also the exercise id the rubric records under.
     * @param questionId the question within the lesson (carried on the result, not stored per question).
     * @param question the question as asked (the scenario in the challenge context).
     * @param answer the learner's answer as stated.
     * @param correct whether the answer was right.
     * @param explanation the reason in the learner's own words; may be empty.
     * @param falsification the "wrong if…" line; may be empty.
     * @param principle the principle the answer rests on, named by the learner; may be empty.
     * @param priorAttempts the learner's earlier attempts at this question, most recent last.
     */
    void run(String lessonId, String questionId, String question, String answer, boolean correct,
             String explanation, String falsification, String principle,
             List<String> priorAttempts, Listener listener) {
        String lesson = lessonId == null ? "" : lessonId;
        String qid = questionId == null ? "" : questionId;
        String ans = answer == null ? "" : answer;
        String expl = explanation == null ? "" : explanation;
        String fals = falsification == null ? "" : falsification;
        String prin = principle == null ? "" : principle;

        // 1. Data check — the answer plus its reason, against the log where one exists.
        FeedbackDataCheck.Result check = null;
        try {
            check = dataChecker.check(ans + " " + expl, source);
        } catch (Exception ignored) {
            check = null;
        }

        // 2. Rubric — scored and recorded under the lesson id, like any loop exercise.
        FeedbackRubric.RubricResult rubric = null;
        try {
            rubric = rubricScorer.score(ans, expl, fals, prin);
        } catch (Exception ignored) {
            rubric = null;
        }
        if (rubric != null) {
            try {
                // Lane 6 deepening 5: the check is also recorded under its track, so
                // steering can read the track first. A blank track records globally only.
                rubricScorer.record(rubric, lesson, "knowledge-check", check, trackId);
            } catch (Exception ignored) {
                // A record failure is noted nowhere here: the result still carries the score.
            }
        }

        String weakest = weakestAxis(rubric);
        String nextStep = nextStepFor(correct, weakest,
                check == null ? null : check.verdict);
        String verdictWord = check == null || check.verdict == null
                ? CoachKChallenge.NOT_RECORDED : String.valueOf(check.verdict);
        String richContext = CoachKReasoningChallenge.buildRichContext(
                question, priorAttempts, verdictWord, prin);
        List<String> dataLines = check != null && check.lines != null
                ? new ArrayList<>(check.lines) : Collections.<String>emptyList();
        CoachKReasoningChallenge.Kind kind = CoachKReasoningChallenge.kindForQuizOutcome(
                correct, rubric == null ? 0 : rubric.falsification);
        // Lane 6 deepening 4: the same axis weak twice running steers the challenge
        // deeper on that axis (the tracker already holds this run — it was recorded
        // in step 2 above), instead of repeating the outcome kind.
        CoachKReasoningChallenge.Kind steered = steeredKind(weakest);
        if (steered != null) kind = steered;
        // Lane 6 deepening 5: the fallback challenge is built from the kind this check
        // asked for, so an unavailable Coach K still leaves the learner with the same
        // thinking move to do themselves — labelled as the app's, never as his.
        final String fallback = CoachKReasoningChallenge.fallbackChallenge(kind);
        String anchor = "knowledge-check:" + lesson + (qid.isEmpty() ? "" : ":" + qid);

        // 3. Reasoning challenge — async, exactly-once delivery, never blocking steps 1-2.
        final Listener out = listener;
        final FeedbackRubric.RubricResult scored = rubric;
        final FeedbackDataCheck.Result checked = check;
        final AtomicBoolean delivered = new AtomicBoolean(false);
        Challenger.Callback cb = new Challenger.Callback() {
            @Override
            public void onChallenge(Challenger.Challenge c) {
                if (!delivered.compareAndSet(false, true)) return;
                Result result = new Result(lesson, qid, correct,
                        checked == null ? null : checked.verdict, scored, c, null,
                        "", nextStep, weakest);
                if (out != null) out.onFeedback(result);
                persistChallenge(lesson, c, null);
            }

            @Override
            public void onUnavailable(String reason) {
                if (!delivered.compareAndSet(false, true)) return;
                String safeReason = reason == null || reason.isEmpty()
                        ? CoachKChallenge.UNAVAILABLE : reason;
                Result result = new Result(lesson, qid, correct,
                        checked == null ? null : checked.verdict, scored, null, safeReason,
                        fallback, nextStep, weakest);
                if (out != null) out.onFeedback(result);
                persistChallenge(lesson, null, safeReason);
            }
        };
        if (challenger == null || ans.trim().isEmpty()) {
            cb.onUnavailable(CoachKChallenge.UNAVAILABLE);
            return;
        }
        try {
            challenger.requestKind(kind, ans, anchor, richContext, dataLines, cb);
        } catch (Exception e) {
            cb.onUnavailable(CoachKChallenge.UNAVAILABLE);
        }
    }

    /**
     * The next step in one plain line. A contradicted wrong answer goes back to the log
     * first; any other wrong answer goes back to the principle; a right answer with a thin
     * falsification still owes its "wrong if…" line; a right answer that held up moves on
     * to the practice task.
     */
    static String nextStepFor(boolean correct, String weakestAxis, FeedbackDataCheck.Verdict verdict) {
        if (!correct && verdict == FeedbackDataCheck.Verdict.CONTRADICTS) {
            return "Next: the log disagrees with this answer — re-check the count it cites, then take the check again.";
        }
        if (!correct) {
            return "Next: re-read the principle behind this question, then take the check again.";
        }
        if ("falsification".equals(weakestAxis)) {
            return "Next: right answer — now write the one observable that would show it wrong.";
        }
        if ("principle".equals(weakestAxis)) {
            return "Next: right answer — now name the principle it comes from, in your own words.";
        }
        return "Next: held up — move on to the practice task.";
    }

    /** Weakest rubric axis (first on a tie), or "" when there is no rubric. */
    static String weakestAxis(FeedbackRubric.RubricResult rubric) {
        if (rubric == null) return "";
        String[] axes = {"observation", "interpretation", "falsification", "principle"};
        int[] scores = {rubric.observation, rubric.interpretation, rubric.falsification, rubric.principle};
        int worst = 0;
        for (int i = 1; i < scores.length; i++) {
            if (scores[i] < scores[worst]) worst = i;
        }
        return axes[worst];
    }

    /**
     * The steered challenge kind for this check (Lane 6 deepening 4), or null when nothing
     * steers: no weakest axis on this check, no tracked history, or a single weak run.
     * Same rule as the loop — the tracker already holds this run, so a streak of two
     * means this axis was weakest on the last two recorded runs in a row.
     * Lane 6 deepening 5: the track's summary is read first — a track that steers on its
     * own history wins over the global picture; anything else falls back to it.
     */
    private CoachKReasoningChallenge.Kind steeredKind(String weakestAxis) {
        if (weakestAxis == null || weakestAxis.isEmpty()) return null;
        if (!trackId.isEmpty()) {
            WeakestAxisTracker.Summary perTrack = null;
            try {
                perTrack = rubricScorer == null ? null
                        : rubricScorer.weakestAxisSummaryForTrack(trackId);
            } catch (Exception ignored) {
                perTrack = null;
            }
            if (perTrack != null) {
                String steersAt = perTrack.steersAt();
                if (!steersAt.isEmpty() && steersAt.equals(weakestAxis)) {
                    return CoachKReasoningChallenge.kindForWeakestAxisDeep(weakestAxis, perTrack.streak);
                }
            }
        }
        WeakestAxisTracker.Summary summary = null;
        try {
            summary = rubricScorer == null ? null : rubricScorer.weakestAxisSummary();
        } catch (Exception ignored) {
            summary = null;
        }
        if (summary == null) return null;
        String steersAt = summary.steersAt();
        if (steersAt.isEmpty() || !steersAt.equals(weakestAxis)) return null;
        return CoachKReasoningChallenge.kindForWeakestAxisDeep(weakestAxis, summary.streak);
    }

    /**
     * Persists the stage-2 outcome onto the stored record for this lesson (the challenge, or
     * the plain unavailable reason). Best effort and never throws. The record is found by
     * lesson id at the latest time: a knowledge check has no single run timestamp of its own,
     * so -1 (no exact time) takes the newest record for the lesson, as recordChallenge falls
     * back to the latest when no record matches the time exactly.
     */
    private void persistChallenge(String lessonId, Challenger.Challenge challenge,
                                  String unavailableReason) {
        try {
            rubricScorer.recordChallenge(lessonId, -1, challenge, unavailableReason);
        } catch (Exception ignored) {
            // Persistence is best-effort; the result was already delivered to the listener.
        }
    }
}
