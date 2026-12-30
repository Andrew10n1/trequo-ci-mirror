package com.pitchcraft.coach;

/**
 * The weekly check on the planner: the learner agrees with the engine, disagrees, or modifies it.
 * Pure logic, no Android imports. The learner's verdict is what the engine is judged by; it is
 * recorded as given and never inferred from behaviour.
 */
final class WeeklyReview {
    static final String AGREE = "agree";
    static final String DISAGREE = "disagree";
    static final String MODIFY = "modify";
    /** A verdict is current for this long; after that the review is due again. */
    static final long PERIOD_MS = 7L * 24 * 60 * 60 * 1000;

    private WeeklyReview() {
    }

    static boolean isVerdict(String verdict) {
        return AGREE.equals(verdict) || DISAGREE.equals(verdict) || MODIFY.equals(verdict);
    }

    /** A stored verdict and the time it was given. */
    static final class Verdict {
        final String verdict;
        final long at;

        private Verdict(String verdict, long at) {
            this.verdict = verdict;
            this.at = at;
        }

        /** Null when the stored verdict is not one this app knows (stored data is never trusted). */
        static Verdict of(String verdict, long at) {
            return isVerdict(verdict) ? new Verdict(verdict, at) : null;
        }
    }

    /** True when there is no current verdict: none given, or the last one is a week old. */
    static boolean isDue(Verdict verdict, long now) {
        return verdict == null || now - verdict.at >= PERIOD_MS;
    }

    /** The learner-facing week summary. Honest about the count: "0 of 7 days" is shown as 0. */
    static String summaryLine(int completedDays, int windowDays, int minutesDone) {
        if (windowDays <= 0) return "";
        if (completedDays <= 0) return "No completed sessions in the last " + windowDays + " days.";
        return "Completed " + completedDays + " of the last " + windowDays + " days, about "
                + minutesDone + " minutes of work.";
    }
}
