package com.pitchcraft.coach;

/**
 * Contract for scoring one feedback-loop answer (observation, interpretation, falsification,
 * principle) and recording it as evidence. The scorer is a deterministic on-device check of the
 * written text against the criteria documented on {@link FeedbackRubric}; it is not the Coach K
 * assessor and its numbers are rubric feedback, never a pass/fail verdict on the coach, a lesson
 * mastery level, or proof that match performance improved.
 */
interface RubricScorer {
    /** Scores the four loop axes, each 0-10, with a one-line note per axis. Never returns null. */
    FeedbackRubric.RubricResult score(String observation, String interpretation,
                                      String falsification, String principle);

    /**
     * Writes the scored exercise as an evidence record: an assessed-practice submission under
     * {@code practice.submissions.<exerciseId>} (the input the portfolio evidence counts and the
     * competency model read) and a scored-exercise record inside the practical portfolio store
     * ({@code portfolio.v1}). Never throws for a null result or a blank exercise id.
     */
    void record(FeedbackRubric.RubricResult result, String exerciseId, String domain);

    /**
     * Same as {@link #record(FeedbackRubric.RubricResult, String, String)}, plus the data
     * verdict behind this run: the Lane A check result (verdict + summary lines) is stored
     * on the portfolio record alongside the rubric scores, so a debrief read back from
     * storage sees the verdict exactly as the in-memory path does. A null check records
     * exactly like the three-argument form (no verdict stored). The submission under
     * {@code practice.submissions.<exerciseId>} is unchanged — it keeps LearnHub's exact
     * shape, so the verdict lives only on the portfolio record.
     */
    void record(FeedbackRubric.RubricResult result, String exerciseId, String domain,
                FeedbackDataCheck.Result dataCheck);

    /**
     * Same as {@link #record(FeedbackRubric.RubricResult, String, String,
     * FeedbackDataCheck.Result)}, plus the track this run belongs to (Lane 6 deepening 5):
     * the run is also recorded on that track's weakest-axis history (see
     * {@link WeakestAxisTracker#recordForTrack}), so steering can read the track first.
     * A blank track id records exactly like the four-argument form. The default keeps
     * older scorers compiling: they record globally and ignore the track.
     */
    default void record(FeedbackRubric.RubricResult result, String exerciseId, String domain,
                        FeedbackDataCheck.Result dataCheck, String trackId) {
        record(result, exerciseId, domain, dataCheck);
    }

    /**
     * The tracked weakest axis across recorded runs (Lane 6 deepening 4): the axis that
     * keeps coming up weakest, so the next challenge and the next practice task can press
     * on it instead of repeating the single-run job. The default is null — scorers that
     * predate tracking report nothing to steer at, and callers treat null as "no
     * steering". Never throws.
     */
    default WeakestAxisTracker.Summary weakestAxisSummary() {
        return null;
    }

    /**
     * The tracked weakest axis for one track only (Lane 6 deepening 5): the per-track
     * history under {@code feedback.weakest-axis-by-track.v1}. The default is null —
     * scorers that predate per-track tracking report nothing, and callers fall back to
     * {@link #weakestAxisSummary()}. Never throws, never null from the real scorer.
     */
    default WeakestAxisTracker.Summary weakestAxisSummaryForTrack(String trackId) {
        return null;
    }

    /**
     * Attaches the stage-2 outcome to the stored record for one exercise: the Coach K
     * challenge (text + anchor) when one arrived, or the plain unavailable reason when it
     * did not. Finds the portfolio record for {@code exerciseId} at {@code at} (the stage-1
     * run time); when no record matches that time exactly, the latest record for the
     * exercise is used; when there is no record at all this is a no-op. Never throws, never
     * invents a challenge. Old records written before verdict/challenge storage simply have
     * no fields to attach to and read back as unavailable.
     */
    void recordChallenge(String exerciseId, long at, Challenger.Challenge challenge,
                         String unavailableReason);
}
