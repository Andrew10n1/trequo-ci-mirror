package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Spaced recall schedule for lessons, built from stored assessment records only (P3 revision, 2026-12-02).
 * Since 10 Dec 2026 (audit item 2) the next check is set by {@link AdaptiveReview}: an FSRS-like
 * schedule from the learner's own recall history — the stored quiz ratio, whether this was a due
 * recall check, the aggregate confidence accuracy and the difficulty ladder — instead of the
 * fixed table below. The table stays only as the no-evidence seed: when an assessment carries no
 * quiz score (for example the "mark proficient" path), there is no grade to adapt from, so the
 * mastery level still seeds the interval. A schedule is not evidence of retention: it only
 * says when a recall check is next due, and the UI must say so.
 */
final class LessonReview {
    /** Legacy seed table, 1/3/7/14 days for mastery levels 0-3. Used only with no quiz evidence. */
    static final int[] INTERVAL_DAYS = {1, 3, 7, 14};
    static final long DAY_MS = 86400000L;
    static final String DUE_PREFIX = "review.due.";
    static final String LAST_PREFIX = "review.last.";

    private LessonReview() {
    }

    /** Legacy seed interval for a mastery level, clamped to the four authored levels. Used only when an
        assessment carries no quiz score and there is no recall history to adapt from. */
    static int intervalDays(int mastery) {
        int level = Math.max(0, Math.min(INTERVAL_DAYS.length - 1, mastery));
        return INTERVAL_DAYS[level];
    }

    static String dueKey(String lessonId) {
        return DUE_PREFIX + lessonId;
    }

    static String lastKey(String lessonId) {
        return LAST_PREFIX + lessonId;
    }

    static long dueAt(int mastery, long assessedAt) {
        return assessedAt + intervalDays(mastery) * DAY_MS;
    }

    static boolean isDue(long dueAt, long now) {
        return dueAt > 0 && now >= dueAt;
    }

    /** Scheduled due time in epoch millis, or 0 when the lesson has never been scheduled. */
    static long due(KeyValueStore store, String lessonId) {
        return readLong(store, dueKey(lessonId));
    }

    /** Time of the last scheduled assessment, or 0 when there is none. */
    static long last(KeyValueStore store, String lessonId) {
        return readLong(store, lastKey(lessonId));
    }

    /**
     * Records an assessment now and schedules the next recall check from it. The interval is
     * adaptive: the stored quiz score grades the recall (a perfect score on a due check counts
     * as real retention, the same score on a fresh lesson as encoding), and the grade updates
     * the lesson's stability in {@link AdaptiveReview}, fed by the aggregate confidence
     * accuracy and the difficulty ladder. With no stored quiz score there is no grade, so the
     * legacy mastery table seeds the interval instead of inventing one. The previous due date
     * is read before it is overwritten, so this call itself knows whether the assessment was a
     * due recall check.
     */
    static void schedule(KeyValueStore store, String lessonId, int mastery, long now) {
        if (store == null || lessonId == null || lessonId.trim().isEmpty()) return;
        long previousDue = due(store, lessonId);
        boolean wasDue = isDue(previousDue, now);
        store.put(lastKey(lessonId), Long.toString(now));
        int[] score = LearnRetrieval.parseScore(store.get("quiz." + lessonId, ""));
        long dueAt;
        if (score == null) {
            dueAt = dueAt(mastery, now);
        } else {
            double ratio = (double) score[0] / score[1];
            double certainAccuracy = ConfidenceCalibration.certainAccuracy(store);
            // Lane G1: log predicted-vs-actual for this recall before
            // scheduleNext overwrites the state the prediction came from.
            double predicted = wasDue
                    ? AdaptiveReview.predictedRetrievability(
                            AdaptiveReview.readState(store, lessonId), now)
                    : -1;
            EngineCalibration.recordReview(store, lessonId, wasDue, predicted, ratio, now);
            int grade = AdaptiveReview.gradeFor(ratio, wasDue, certainAccuracy);
            dueAt = AdaptiveReview.scheduleNext(store, lessonId, grade, certainAccuracy,
                    AdaptiveDifficulty.level(store), ratio, now);
            if (dueAt <= 0) dueAt = dueAt(mastery, now);
        }
        store.put(dueKey(lessonId), Long.toString(dueAt));
    }

    /**
     * Lessons whose scheduled review has come due, ordered by predicted
     * retrievability — lowest R first (the most faded recall is checked
     * first), ties by oldest due date — followed by lessons with a finished
     * quiz that were never scheduled. A due lesson with no memory state has
     * no R estimate; it sorts after estimated ones by due date rather than
     * being assigned an invented R (12 Dec 2026, engine lane; previously
     * oldest-due-first regardless of how much recall had faded).
     */
    static List<String> dueLessons(List<String> lessonIds, KeyValueStore store, long now) {
        List<String> out = new ArrayList<>();
        if (lessonIds == null || store == null) return out;
        final Map<String, Long> scheduled = new HashMap<>();
        List<String> unscheduled = new ArrayList<>();
        for (String id : lessonIds) {
            if (id == null || id.trim().isEmpty()) continue;
            long due = due(store, id);
            if (due > 0) {
                if (isDue(due, now)) scheduled.put(id, due);
            } else if (hasFinishedQuiz(store, id)) {
                unscheduled.add(id);
            }
        }
        List<String> ordered = new ArrayList<>(scheduled.keySet());
        final Map<String, Double> predictedR = new HashMap<>();
        for (String id : ordered) {
            predictedR.put(id, AdaptiveReview.predictedRetrievability(store, id, now));
        }
        ordered.sort((left, right) -> {
            double rl = predictedR.get(left);
            double rr = predictedR.get(right);
            if (rl >= 0 && rr >= 0 && Math.abs(rl - rr) > 1e-9) return Double.compare(rl, rr);
            if ((rl >= 0) != (rr >= 0)) return rl >= 0 ? -1 : 1;
            int byDue = Long.compare(scheduled.get(left), scheduled.get(right));
            return byDue != 0 ? byDue : left.compareTo(right);
        });
        out.addAll(ordered);
        out.addAll(unscheduled);
        return out;
    }

    /** A finished assessment is stored as "right/total"; LearnRetrieval is the single reader of that format. */
    static boolean hasFinishedQuiz(KeyValueStore store, String lessonId) {
        if (store == null || lessonId == null) return false;
        int[] score = LearnRetrieval.parseScore(store.get("quiz." + lessonId, ""));
        return score != null;
    }

    /** Plain-language schedule for the result screen, from the stored mastery level only (legacy fallback). */
    static String nextReviewText(int mastery) {
        int days = intervalDays(mastery);
        return "Next recall check in " + days + (days == 1 ? " day" : " days") + ". The lesson returns to revision when it is due.";
    }

    /** Plain-language schedule for the result screen, from the stored due date when there is one. */
    static String nextReviewText(KeyValueStore store, String lessonId, int mastery, long now) {
        if (store == null || lessonId == null) return nextReviewText(mastery);
        long dueAt = due(store, lessonId);
        if (dueAt <= 0) return nextReviewText(mastery);
        if (dueAt <= now) {
            return "This recall check is due now. The lesson returns to revision when it is due.";
        }
        long days = (dueAt - now + DAY_MS - 1) / DAY_MS;
        return "Next recall check in " + days + (days == 1 ? " day" : " days") + ". The lesson returns to revision when it is due.";
    }

    /**
     * Due-recall line with the model's recall estimate, phrased as an
     * estimate: "Due recall — model expects ~85% recall (estimate from
     * starting values, not fitted to you yet)." Empty when the lesson is not
     * due or has no memory state to estimate from — no number is invented.
     */
    static String dueRecallLine(KeyValueStore store, String lessonId, long now) {
        if (store == null || lessonId == null) return "";
        if (!isDue(due(store, lessonId), now)) return "";
        double r = AdaptiveReview.predictedRetrievability(store, lessonId, now);
        if (r < 0) return "Due recall — scheduled today.";
        return "Due recall — model expects ~" + Math.round(100.0 * r)
                + "% recall (estimate from starting values, not fitted to you yet).";
    }

    private static long readLong(KeyValueStore store, String key) {
        if (store == null) return 0L;
        String raw = store.get(key, "");
        if (raw == null || raw.trim().isEmpty()) return 0L;
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
