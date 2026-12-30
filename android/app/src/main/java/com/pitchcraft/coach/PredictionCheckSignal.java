package com.pitchcraft.coach;

/**
 * Whether a prediction check's rolling rate counts as a signal (Lane 6 — Data
 * Depth, FEAT-15, 11 Dec 2026).
 *
 * <p>A rolling rate is only a signal once at least {@link #MIN_ATTEMPTS_FOR_SIGNAL}
 * predictions of that type are in. Fewer than that and the rate is shown as
 * "N of 10" — a count, not a verdict — because a 2-for-3 start says nothing
 * about whether the learner reads a match better than guessing. The comparison
 * is always against the type's base rate ({@link PredictionCheck#baseRate}):
 * guessing the most common answer scores the base rate, so a rolling rate above
 * it is the skill signal and a rolling rate at or below it is not. Pure Java,
 * no store dependency: callers pass the count from
 * {@link PredictionCheckStore#count} and the rolling rate from
 * {@link PredictionCheckStore#rollingRate}.
 */
final class PredictionCheckSignal {

    /** A rolling rate counts as a signal only from this many predictions. */
    static final int MIN_ATTEMPTS_FOR_SIGNAL = 10;

    enum Verdict {
        /** Fewer than MIN_ATTEMPTS_FOR_SIGNAL predictions: a count, not a verdict. */
        NOT_ENOUGH_DATA,
        /** Rolling rate above the base rate: reading better than guessing. */
        ABOVE_BASE,
        /** Rolling rate equal to the base rate (within 1e-9): guessing level. */
        AT_BASE,
        /** Rolling rate below the base rate: worse than guessing that answer. */
        BELOW_BASE
    }

    private PredictionCheckSignal() {
    }

    /**
     * The verdict for a type with {@code attempts} predictions, a rolling rate
     * over them and the type's base rate. A negative rolling rate (the store's
     * "no attempts yet") is NOT_ENOUGH_DATA whatever the count says.
     */
    static Verdict verdict(int attempts, double rollingRate, double baseRate) {
        if (attempts < MIN_ATTEMPTS_FOR_SIGNAL || rollingRate < 0) return Verdict.NOT_ENOUGH_DATA;
        double diff = rollingRate - baseRate;
        if (diff > 1e-9) return Verdict.ABOVE_BASE;
        if (diff < -1e-9) return Verdict.BELOW_BASE;
        return Verdict.AT_BASE;
    }

    /** True only when the verdict is a signal (not NOT_ENOUGH_DATA). */
    static boolean isSignal(Verdict verdict) {
        return verdict != null && verdict != Verdict.NOT_ENOUGH_DATA;
    }

    /**
     * One readable line for a type's standing. Percentages are whole numbers;
     * the base rate is named as what guessing scores, so the comparison is
     * explicit. Never a verdict before 10 predictions.
     */
    static String line(Verdict verdict, int attempts, double rollingRate, double baseRate) {
        if (verdict == null) return "";
        switch (verdict) {
            case NOT_ENOUGH_DATA:
                return attempts + " of " + MIN_ATTEMPTS_FOR_SIGNAL
                        + " predictions made — the rate counts once "
                        + MIN_ATTEMPTS_FOR_SIGNAL + " are in.";
            case ABOVE_BASE:
                return attempts + " predictions · " + pct(rollingRate) + " right · guessing scores "
                        + pct(baseRate) + " — above the base rate.";
            case AT_BASE:
                return attempts + " predictions · " + pct(rollingRate) + " right · guessing scores "
                        + pct(baseRate) + " — at guessing level.";
            case BELOW_BASE:
                return attempts + " predictions · " + pct(rollingRate) + " right · guessing scores "
                        + pct(baseRate) + " — below the base rate.";
            default:
                return "";
        }
    }

    /** Whole-number percent, or "—" when there is no rate yet. */
    static String pct(double rate) {
        if (rate < 0) return "—";
        return Math.round(rate * 100) + "%";
    }
}
