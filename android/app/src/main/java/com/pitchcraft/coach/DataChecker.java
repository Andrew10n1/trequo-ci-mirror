package com.pitchcraft.coach;

/**
 * The data-check collaborator of the feedback loop (Lane D, 2026-12-03).
 *
 * <p>Lane A ships no interface for its check — {@link FeedbackDataCheck#check} is static and
 * returns a {@link FeedbackDataCheck.Result} — so this lane defines the one-method interface
 * the orchestrator codes against, keeping the constructor shape from the original brief and
 * keeping the check injectable in tests. {@link Adapter} is the production implementation:
 * a straight delegation to the static check, no logic of its own.
 */
interface DataChecker {

    /** Checks one reading against the log; see {@link FeedbackDataCheck#check}. */
    FeedbackDataCheck.Result check(String interpretation, MatchDataSource source);

    /** Production adapter: delegates to Lane A's static check. */
    final class Adapter implements DataChecker {
        @Override
        public FeedbackDataCheck.Result check(String interpretation, MatchDataSource source) {
            return FeedbackDataCheck.check(interpretation, source);
        }
    }
}
