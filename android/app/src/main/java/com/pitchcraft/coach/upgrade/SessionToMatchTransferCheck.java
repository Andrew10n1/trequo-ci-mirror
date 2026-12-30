package com.pitchcraft.coach.upgrade;

/**
 * Plan training -> Analyse match: did the trained behaviour show up in the
 * match? Guided (define countable behaviour) -> commit (predict rate before
 * counting) -> feedback (rate with sample size n and honesty label).
 * Small n is labelled, never dressed up as proof. Status UNREVIEWED.
 */
public final class SessionToMatchTransferCheck {
    public enum Verdict { NOT_ENOUGH_EVIDENCE, TRANSFER_SEEN, PARTIAL, NOT_SEEN_YET }

    public record Result(String behaviour, int attempts, int successes, double successRate,
                         double predictedRate, double calibrationError, Verdict verdict,
                         String honestyLabel, String nextStep, String evidenceStatus) {}

    public static final String EVIDENCE_STATUS = "UNREVIEWED";
    public static final int MIN_ATTEMPTS_FOR_VERDICT = 8;

    private SessionToMatchTransferCheck() {}

    public static Result check(String behaviour, double predictedRate0to1,
                               int attempts, int successes) {
        if (behaviour == null || behaviour.isBlank())
            throw new IllegalArgumentException("define one countable behaviour first");
        if (predictedRate0to1 < 0 || predictedRate0to1 > 1)
            throw new IllegalArgumentException("predictedRate must be 0..1 (commit before counting)");
        if (attempts < 0 || successes < 0 || successes > attempts)
            throw new IllegalArgumentException("need 0 <= successes <= attempts");
        double rate = attempts == 0 ? 0 : (double) successes / attempts;
        Verdict verdict;
        String next;
        if (attempts < MIN_ATTEMPTS_FOR_VERDICT) {
            verdict = Verdict.NOT_ENOUGH_EVIDENCE;
            next = "Count more moments (n=" + attempts + "): one match rarely proves transfer.";
        } else if (rate >= 0.6) {
            verdict = Verdict.TRANSFER_SEEN;
            next = "Raise the constraint: less space or even numbers, keep the behaviour.";
        } else if (rate >= 0.35) {
            verdict = Verdict.PARTIAL;
            next = "Keep the drill, add one match-speed rep block; recount next match.";
        } else {
            verdict = Verdict.NOT_SEEN_YET;
            next = "Drill may be too easy or too unlike the match: change ONE lever, retest.";
        }
        String honesty = "n=" + attempts + " counted moments, learner-counted, "
                + (attempts < MIN_ATTEMPTS_FOR_VERDICT ? "low evidence" : "modest evidence")
                + " - not tracking data";
        return new Result(behaviour, attempts, successes, rate, predictedRate0to1,
                Math.abs(predictedRate0to1 - rate), verdict, honesty, next, EVIDENCE_STATUS);
    }
}
