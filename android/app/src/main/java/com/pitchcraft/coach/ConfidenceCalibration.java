package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Confidence calibration for the Decision Trainer (state-of-the-art review, P2; 6 Dec 2026).
 *
 * <p>The learner taps one level before the verdict is revealed: guessing, fairly sure, certain.
 * The tap costs a second and turns every answer into two observations — was it right, and did
 * the learner know it. The engine is deliberately plain arithmetic on the learner's own log:
 * <ul>
 *   <li>An overconfident wrong answer (certain, then wrong) counts DOUBLE toward diagnosis and
 *   comes back sooner, because a confident error is the one worth interrupting.</li>
 *   <li>An underconfident right answer (guessing, then right) is kept as evidence of a
 *   recognition-versus-recall gap, not treated as a strength.</li>
 *   <li>The summary states counts and the size of the sample; it never praises, scolds or
 *   turns the count into a score or an identity.</li>
 * </ul>
 *
 * <p>Storage is {@code trequo.confidence.v1} through the same {@link KeyValueStore} the
 * decision engine uses, so this runs on a plain JVM. A malformed or missing payload reads as
 * an empty log; a failed write returns false instead of throwing, so a lost tap never looks
 * saved.
 */
final class ConfidenceCalibration {

    static final String KEY = "trequo.confidence.v1";
    static final int MAX_ENTRIES = 400;
    /**
     * Minimum "certain" taps before {@link #certainAccuracy} may speak (12 Dec 2026, audit
     * Area 3): below this the aggregate is noise — one certain-wrong tap read as 0% and
     * tightened every review schedule in the app.
     */
    static final int MIN_CERTAIN_N = 10;
    /** Rolling window: only the most recent this-many "certain" taps count, so old calibration
        stops steering the schedule once the learner's calibration changes. */
    static final int ROLLING_CERTAIN_WINDOW = 30;

    /** The three taps, in the order the screen shows them. */
    static final int GUESSING = 1;
    static final int FAIRLY_SURE = 2;
    static final int CERTAIN = 3;

    /** The shortest gap before an overconfident wrong answer is offered again. */
    static final long MIN_REQUEUE_MS = 60L * 60L * 1000L;

    private ConfidenceCalibration() {
    }

    /** Tap names in the chrome language; German forms match QuizDebrief's established copy. */
    static String label(int level, boolean german) {
        switch (clampLevel(level)) {
            case GUESSING:
                return german ? "Geraten" : "Guessing";
            case CERTAIN:
                return german ? "Sicher" : "Certain";
            default:
                return german ? "Ziemlich sicher" : "Fairly sure";
        }
    }

    static int clampLevel(int level) {
        if (level < GUESSING) return GUESSING;
        if (level > CERTAIN) return CERTAIN;
        return level;
    }

    /** A confident error is the case the requeue and the diagnosis weight exist for. */
    static boolean overconfidentWrong(int level, boolean correct) {
        return clampLevel(level) == CERTAIN && !correct;
    }

    /** Guessing and being right can mean recognition, not recall; the summary names it. */
    static boolean underconfidentRight(int level, boolean correct) {
        return clampLevel(level) == GUESSING && correct;
    }

    /**
     * How much this attempt counts toward diagnosis: an overconfident wrong answer counts
     * twice, everything else once. This is fed into the existing first-attempt metric rather
     * than replacing it.
     */
    static int diagnosisWeight(int level, boolean correct) {
        return overconfidentWrong(level, correct) ? 2 : 1;
    }

    /**
     * When this item should be offered again. Everything keeps the base due time; an
     * overconfident wrong answer is pulled forward to halfway between now and the base due
     * time, but never sooner than {@link #MIN_REQUEUE_MS}.
     */
    static long requeueDueAt(int level, boolean correct, long baseDueAt, long now) {
        if (!overconfidentWrong(level, correct)) return baseDueAt;
        long base = Math.max(baseDueAt, now);
        long half = now + (base - now) / 2;
        return Math.max(now + MIN_REQUEUE_MS, half);
    }

    static JSONArray entries(KeyValueStore store) {
        if (store == null) return new JSONArray();
        try {
            JSONObject root = new JSONObject(store.get(KEY, "{}"));
            JSONArray items = root.optJSONArray("items");
            return items == null ? new JSONArray() : items;
        } catch (Exception ignored) {
            return new JSONArray();
        }
    }

    /**
     * Records one pre-verdict tap. Returns false when the entry cannot be stored; the caller
     * shows nothing rather than pretending it was saved.
     */
    static boolean record(KeyValueStore store, String scenarioId, String principle,
                          int level, boolean correct, boolean firstAttempt, long now) {
        if (store == null || scenarioId == null || scenarioId.trim().isEmpty()) return false;
        JSONArray old = entries(store);
        JSONArray kept = new JSONArray();
        int drop = Math.max(0, old.length() + 1 - MAX_ENTRIES);
        for (int i = drop; i < old.length(); i++) {
            JSONObject item = old.optJSONObject(i);
            if (item != null) kept.put(item);
        }
        try {
            JSONObject item = new JSONObject()
                    .put("id", scenarioId.trim())
                    .put("p", principle == null ? "" : principle.trim())
                    .put("c", clampLevel(level))
                    .put("ok", correct)
                    .put("first", firstAttempt)
                    .put("t", now);
            kept.put(item);
            store.put(KEY, new JSONObject().put("items", kept).toString());
            // Lane G1 outcome log: the same tap, in the calibration log the engine fits to
            // (confidence, difficulty level, actual verdict). Ids and numbers only.
            EngineCalibration.recordDecision(store, scenarioId, principle,
                    AdaptiveDifficulty.level(store), clampLevel(level), correct, now);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * The profile line: how often a stated certainty was actually right, with its n. Empty
     * when the learner has not made a certainty tap yet, so the caller renders nothing rather
     * than an invented 0%.
     */
    static String summaryLine(KeyValueStore store) {
        return summaryLine(store, false);
    }

    /**
     * As above, in the chrome language. Honesty rules (29 Dec 2026 audit): the
     * recognition-versus-recall reading is only spoken when a guess was actually right
     * (0 right of n used to claim it), sentences are space-separated, confident errors
     * "come back sooner" (the requeue pulls halfway, it does not promise first place),
     * and the count scope is named — this line covers the whole logged history while
     * {@link #certainAccuracy} steers scheduling from the rolling window only.
     */
    static String summaryLine(KeyValueStore store, boolean german) {
        JSONArray items = entries(store);
        int certain = 0;
        int certainRight = 0;
        int overconfident = 0;
        int guessing = 0;
        int guessingRight = 0;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            int level = clampLevel(item.optInt("c", FAIRLY_SURE));
            boolean correct = item.optBoolean("ok");
            if (level == CERTAIN) {
                certain++;
                if (correct) certainRight++;
                if (!correct) overconfident++;
            } else if (level == GUESSING) {
                guessing++;
                if (correct) guessingRight++;
            }
        }
        if (certain == 0 && guessing == 0) return "";
        StringBuilder line = new StringBuilder();
        if (certain > 0) {
            if (german) {
                line.append("Als du sicher gesagt hast (").append(certain)
                        .append(" Mal), lagst du ").append(certainRight).append(" Mal")
                        .append(" richtig.");
            } else {
                line.append("When you said certain (").append(certain).append(" time")
                        .append(certain == 1 ? "" : "s").append("), you were right ")
                        .append(certainRight).append(" time").append(certainRight == 1 ? "" : "s")
                        .append('.');
            }
        }
        if (overconfident > 0) {
            if (line.length() > 0) line.append(' ');
            line.append(german
                    ? overconfident + " dieser sicheren Antworten waren falsch, deshalb kommen sie früher zurück."
                    : overconfident + " of those confident answers were wrong, so they come back sooner.");
        }
        if (guessing > 0) {
            if (line.length() > 0) line.append(' ');
            if (german) {
                line.append("Geraten war ").append(guessingRight).append(" von ")
                        .append(guessing).append(" Mal richtig");
            } else {
                line.append("Guessing was right ").append(guessingRight).append(" of ")
                        .append(guessing).append(" times");
            }
            // Recognition reading needs at least one right guess to read from.
            line.append(guessingRight > 0 && guessing > guessingRight
                    ? (german ? " — eher Wiedererkennen als Abrufen." : " — right by recognition rather than recall.")
                    : ".");
        }
        if (line.length() > 0) line.append(' ');
        line.append(german
                ? "Gesamte protokollierte Historie; die Planung liest nur die letzten "
                        + ROLLING_CERTAIN_WINDOW + " sicheren Antworten."
                : "Whole logged history; scheduling reads only the last "
                        + ROLLING_CERTAIN_WINDOW + " certain taps.");
        return line.toString();
    }

    /**
     * Fraction of recent "certain" taps that were right, or -1 when there is not yet enough
     * evidence to say: fewer than {@link #MIN_CERTAIN_N} "certain" taps in the rolling window
     * of the last {@link #ROLLING_CERTAIN_WINDOW}. The adaptive review schedule reads this
     * aggregate: a low value means the learner's confidence is unreliable, so recall checks
     * come sooner — but only once the sample can carry that conclusion. It is a rate over the
     * learner's own log, never a score.
     */
    static double certainAccuracy(KeyValueStore store) {
        JSONArray items = entries(store);
        int certain = 0;
        int certainRight = 0;
        for (int i = items.length() - 1; i >= 0 && certain < ROLLING_CERTAIN_WINDOW; i--) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            if (clampLevel(item.optInt("c", FAIRLY_SURE)) != CERTAIN) continue;
            certain++;
            if (item.optBoolean("ok")) certainRight++;
        }
        return certain < MIN_CERTAIN_N ? -1 : (double) certainRight / certain;
    }

    /** Total attempts in the log; the caller quotes it as the sample size. */
    static int count(KeyValueStore store) {
        return entries(store).length();
    }
}
