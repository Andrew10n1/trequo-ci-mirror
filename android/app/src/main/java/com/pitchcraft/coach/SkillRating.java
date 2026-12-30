package com.pitchcraft.coach;

/**
 * The 1–20 skill rating and its confidence band. Pure logic, no Android imports.
 *
 * <p>Rubric, stated so every number can be traced:
 * <ul>
 *   <li><b>Input:</b> the recency-weighted judged level of one axis (1–3, SkillEvidenceStore), and
 *       how many judged records (n) and how far they spread (spread = max − min judged level).</li>
 *   <li><b>Rating:</b> {@code round(1 + (level − 1) × 9.5)} for level 1–3, so 1 → 1, 2 → 11, 3 → 20.
 *       The judged scale has only three levels, so ratings between them are a rescaling, not a
 *       finer measurement. The label says so by naming the evidence, not by hiding it.</li>
 *   <li><b>Band:</b> ± {@code 1 + 2 × spread + ceil(6 / n)}, capped at {@link #MAX_BAND}. More
 *       records and less disagreement narrow it.</li>
 *   <li><b>Words:</b> 1–6 Developing, 7–13 Competent, 14–20 Strong. Fewer than two records is
 *       "provisional". No records is "Unrated": never a 0.</li>
 * </ul>
 */
final class SkillRating {
    static final int MIN = 1;
    static final int MAX = 20;
    static final int MAX_BAND = 9;
    /** Below this many records the rating is provisional. */
    static final int PROVISIONAL_BELOW_N = 2;

    private SkillRating() {
    }

    /** Rating 1–20 from a judged level, or -1 when there is no level (unrated). */
    static int rating(double weightedLevel) {
        if (weightedLevel < 0) return -1;
        double clamped = Math.max(1.0, Math.min(3.0, weightedLevel));
        return (int) Math.round(1 + (clamped - 1) * 9.5);
    }

    /** Half-width of the confidence band, from the record count and the spread. */
    static int band(int n, int spread) {
        if (n <= 0) return MAX_BAND;
        int half = 1 + 2 * Math.max(0, spread) + (int) Math.ceil(6.0 / n);
        return Math.min(MAX_BAND, half);
    }

    /** Developing, Competent or Strong, or "Unrated" for no rating. */
    static String word(int rating) {
        if (rating < MIN) return "Unrated";
        if (rating <= 6) return "Developing";
        if (rating <= 13) return "Competent";
        return "Strong";
    }

    /** Display cap when all evidence comes from one scenario/source (diversity guard). */
    static final int SINGLE_SOURCE_CAP = 13;

    static String describe(double weightedLevel, int n, int spread) {
        return describe(weightedLevel, n, spread, n, Math.max(1, n));
    }

    /**
     * One display string: "Competent 11/20 ± 4 · n=2", or at a scale end
     * "Strong 20/20 · range 13–20 · provisional · n=1" — the band is clamped
     * to the 1–20 scale as a range, never shown as an impossible "20/20 ± 7"
     * (owner-approved fix, 2026-12-20; band formula itself unchanged).
     * {@code effectiveN} caps each source at two records for band width, and
     * with {@code distinctSources == 1} and n>=2 the displayed rating is
     * capped at {@link #SINGLE_SOURCE_CAP} with a "single source" label, so
     * repeats of one scenario alone cannot display 20/20. Always shows n.
     */
    static String describe(double weightedLevel, int n, int spread,
                           int effectiveN, int distinctSources) {
        if (n <= 0 || weightedLevel < 0) return "Unrated";
        int rating = rating(weightedLevel);
        boolean singleSource = n >= PROVISIONAL_BELOW_N && distinctSources <= 1;
        if (singleSource) rating = Math.min(rating, SINGLE_SOURCE_CAP);
        int half = band(Math.max(1, effectiveN), spread);
        int low = Math.max(MIN, rating - half);
        int high = Math.min(MAX, rating + half);
        String bandText = (low == rating - half && high == rating + half)
                ? " ± " + half
                : " · range " + low + "\u2013" + high;
        String provisional = n < PROVISIONAL_BELOW_N ? " · provisional" : "";
        String source = singleSource ? " · single source" : "";
        return word(rating) + " " + rating + "/" + MAX + bandText + provisional + source
                + " · n=" + n;
    }
}
