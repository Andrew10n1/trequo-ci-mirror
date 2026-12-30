package com.pitchcraft.coach;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/**
 * The weakest rubric axis, tracked across scored runs (Lane 6 deepening 4, 2026-12-04).
 *
 * <p>One run's weakest axis is noise: a bare quiz pick scores low everywhere, and a single
 * thin falsification says little. The pattern is what the learner needs pressed on — the
 * axis that keeps coming up weakest, run after run. This tracker records the weakest axis
 * of every run {@link FeedbackRubric#record} writes (the single funnel every surface
 * records through: Decision Trainer, Match Review, lesson knowledge checks), keeps the
 * last {@link #KEEP_RUNS} of them under {@code feedback.weakest-axis.v1}, and answers two
 * questions for the next feedback moment:
 * <ul>
 *   <li>Which axis is weakest overall ({@link Summary#weakestAxis} — most frequent in the
 *       window, ties broken towards the fixed axis order)?</li>
 *   <li>Is the same axis weakest again right now ({@link Summary#steersAt()} — the last
 *       axis, when it has been weakest on the last two or more runs in a row)? A streak of
 *       two is the trigger: the next challenge and the next practice task escalate onto
 *       that axis instead of repeating the single-run job (see
 *       {@link CoachKReasoningChallenge#kindForWeakestAxisDeep} and the summary overloads
 *       of {@link PracticeTask#fromLoopResult(FeedbackLoop.Result, Summary)}).</li>
 * </ul>
 *
 * <p>The streak counts the run just recorded: a second consecutive weak run escalates the
 * challenge for that run, not only the run after it. A run with no rubric (scoring threw)
 * is never recorded, and an unrecorded run never counts — the tracker only ever sees runs
 * the rubric actually scored and stored.
 *
 * <p>Per track (Lane 6 deepening 5): the same history is kept per track id under
 * {@code feedback.weakest-axis-by-track.v1} ({@link #recordForTrack},
 * {@link #readForTrack}), recorded alongside the global history by
 * {@link FeedbackRubric#record(FeedbackRubric.RubricResult, String, String,
 * FeedbackDataCheck.Result, String)}. Steering reads the track first
 * ({@link #readSteering}): a track that steers on its own history wins; anything else
 * falls back to the global summary above.
 *
 * <p>Pure Java except the {@link JSONArray} storage shape; no Android classes. All methods
 * are best-effort and never throw: a store failure loses the history, never the feedback.
 * Implemented, not compiled or run.
 */
final class WeakestAxisTracker {

    static final String KEY = "feedback.weakest-axis.v1";
    /**
     * Per-track history (Lane 6 deepening 5): one entry per track id, each the last
     * {@link #KEEP_RUNS} weakest axes recorded for that track, stored as one JSON object
     * ({@code {trackId: [axis, ...]}}) so a track's streak never leaks into another
     * track's. The global key above stays the single funnel across all tracks and is
     * untouched; per-track history is recorded alongside it, never instead of it.
     */
    static final String TRACK_KEY = "feedback.weakest-axis-by-track.v1";
    /** Track ids are caller-supplied; longer ids are clipped, never stored whole. */
    static final int MAX_TRACK_ID_CHARS = 80;
    /** Runs kept; older ones fall off the front, so a fixed weakness cannot steer forever. */
    static final int KEEP_RUNS = 10;
    /** Fixed axis order — also the tie-break order, matching the rubric and the debrief. */
    static final String[] AXES = {"observation", "interpretation", "falsification", "principle"};
    /** Consecutive weak runs on one axis before the feedback escalates onto it. */
    static final int STEER_STREAK = 2;

    /** A snapshot of the tracked history. Immutable. */
    static final class Summary {
        /** Weakest axis of the most recent recorded run, or "" when nothing is recorded. */
        final String lastAxis;
        /** Consecutive runs ending with the most recent one that share {@link #lastAxis}. */
        final int streak;
        /** Most frequent axis in the window (ties towards {@link #AXES} order), or "". */
        final String weakestAxis;
        /** How many of the window's runs had {@link #weakestAxis} weakest. */
        final int weakestCount;
        /** Runs in the window (at most {@link #KEEP_RUNS}). */
        final int runs;

        Summary(String lastAxis, int streak, String weakestAxis, int weakestCount, int runs) {
            this.lastAxis = lastAxis == null ? "" : lastAxis;
            this.streak = Math.max(0, streak);
            this.weakestAxis = weakestAxis == null ? "" : weakestAxis;
            this.weakestCount = Math.max(0, weakestCount);
            this.runs = Math.max(0, runs);
        }

        static Summary empty() {
            return new Summary("", 0, "", 0, 0);
        }

        /**
         * The axis the next feedback moment should press on: the last axis, when it has
         * been weakest on the last {@link #STEER_STREAK} or more runs in a row. "" when
         * nothing steers — no history, or a single weak run that may be noise.
         */
        String steersAt() {
            return streak >= STEER_STREAK && !lastAxis.isEmpty() ? lastAxis : "";
        }

        /** One plain line for a debrief or a track view. Never empty. */
        String summaryLine() {
            if (runs <= 0 || weakestAxis.isEmpty()) {
                return "No scored runs yet — nothing to steer at.";
            }
            String line = weakestAxis + " has been the weakest axis in "
                    + weakestCount + " of the last " + runs + " scored run"
                    + (runs == 1 ? "" : "s");
            if (streak >= STEER_STREAK) {
                line += ", " + streak + " in a row";
            }
            return line + ".";
        }
    }

    /** The weakest of four axis scores (first on a tie), or "" when there is nothing to rank. */
    static String weakestAxisOf(int observation, int interpretation, int falsification, int principle) {
        int[] scores = {observation, interpretation, falsification, principle};
        int worst = 0;
        for (int i = 1; i < scores.length; i++) {
            if (scores[i] < scores[worst]) worst = i;
        }
        return AXES[worst];
    }

    /** Records one run's weakest axis. Unknown or blank axes are ignored, never stored. */
    static void record(KeyValueStore store, String axis) {
        if (store == null || !isAxis(axis)) return;
        try {
            List<String> history = readHistory(store);
            history.add(axis);
            while (history.size() > KEEP_RUNS) history.remove(0);
            JSONArray arr = new JSONArray();
            for (String a : history) arr.put(a);
            store.put(KEY, arr.toString());
        } catch (Exception ignored) {
            // A store failure loses the history, never the feedback.
        }
    }

    /** The current snapshot; empty when the store is missing or unreadable. Never null. */
    static Summary read(KeyValueStore store) {
        if (store == null) return Summary.empty();
        try {
            return summaryOf(readHistory(store));
        } catch (Exception ignored) {
            return Summary.empty();
        }
    }

    /** One snapshot from one history list (shared by the global and per-track reads). */
    private static Summary summaryOf(List<String> history) {
        if (history == null || history.isEmpty()) return Summary.empty();
        String last = history.get(history.size() - 1);
        int streak = 0;
        for (int i = history.size() - 1; i >= 0 && history.get(i).equals(last); i--) streak++;
        int[] counts = new int[AXES.length];
        for (String a : history) {
            for (int i = 0; i < AXES.length; i++) {
                if (AXES[i].equals(a)) counts[i]++;
            }
        }
        int weakest = 0;
        for (int i = 1; i < counts.length; i++) {
            if (counts[i] > counts[weakest]) weakest = i;
        }
        return new Summary(last, streak, AXES[weakest], counts[weakest], history.size());
    }

    /**
     * A track id as stored: trimmed, "" when blank, clipped to
     * {@link #MAX_TRACK_ID_CHARS}. Callers pass curriculum track ids ("decision" and
     * "match-review" are the loop surfaces' own track ids); anything blank means "no
     * track", and no per-track history is recorded or read for it.
     */
    static String normaliseTrackId(String trackId) {
        if (trackId == null) return "";
        String trimmed = trackId.trim();
        if (trimmed.isEmpty()) return "";
        return trimmed.length() > MAX_TRACK_ID_CHARS
                ? trimmed.substring(0, MAX_TRACK_ID_CHARS) : trimmed;
    }

    /**
     * Records one run's weakest axis for one track, alongside the global history
     * (see {@link #record}): the track's own last {@link #KEEP_RUNS} under
     * {@link #TRACK_KEY}, keyed by track id. Unknown or blank axes and blank track ids
     * are ignored, never stored. Best-effort and never throws.
     */
    static void recordForTrack(KeyValueStore store, String trackId, String axis) {
        String track = normaliseTrackId(trackId);
        if (store == null || track.isEmpty() || !isAxis(axis)) return;
        try {
            org.json.JSONObject byTrack = readByTrack(store);
            List<String> history = readTrackHistory(byTrack, track);
            history.add(axis);
            while (history.size() > KEEP_RUNS) history.remove(0);
            JSONArray arr = new JSONArray();
            for (String a : history) arr.put(a);
            byTrack.put(track, arr);
            store.put(TRACK_KEY, byTrack.toString());
        } catch (Exception ignored) {
            // A store failure loses the history, never the feedback.
        }
    }

    /** The current snapshot for one track; empty when nothing is recorded for it. Never null. */
    static Summary readForTrack(KeyValueStore store, String trackId) {
        String track = normaliseTrackId(trackId);
        if (store == null || track.isEmpty()) return Summary.empty();
        try {
            return summaryOf(readTrackHistory(readByTrack(store), track));
        } catch (Exception ignored) {
            return Summary.empty();
        }
    }

    /**
     * The summary the next feedback moment should steer at for one track (Lane 6
     * deepening 5): the track's own summary when it steers (same axis weakest
     * {@link #STEER_STREAK} or more runs in a row), else the global summary. A track
     * with no history — or a single weak run that may be noise — falls back to the
     * global picture instead of steering at nothing. Never null.
     */
    static Summary readSteering(KeyValueStore store, String trackId) {
        Summary perTrack = readForTrack(store, trackId);
        if (!perTrack.steersAt().isEmpty()) return perTrack;
        return read(store);
    }

    private static boolean isAxis(String axis) {
        if (axis == null) return false;
        for (String a : AXES) {
            if (a.equals(axis)) return true;
        }
        return false;
    }

    private static List<String> readHistory(KeyValueStore store) {
        List<String> out = new ArrayList<>();
        String raw = store.get(KEY, "");
        if (raw == null || raw.trim().isEmpty()) return out;
        JSONArray arr;
        try {
            arr = new JSONArray(raw);
        } catch (Exception ignored) {
            // A corrupt blob loses the history, never the feedback.
            return out;
        }
        for (int i = 0; i < arr.length(); i++) {
            String a = arr.optString(i, "");
            if (isAxis(a)) out.add(a);
        }
        return out;
    }

    /** The per-track object under {@link #TRACK_KEY}; empty when missing or unreadable. Never null. */
    private static org.json.JSONObject readByTrack(KeyValueStore store) {
        try {
            String raw = store.get(TRACK_KEY, "");
            if (raw == null || raw.trim().isEmpty()) return new org.json.JSONObject();
            return new org.json.JSONObject(raw);
        } catch (Exception ignored) {
            return new org.json.JSONObject();
        }
    }

    /** One track's history from the per-track object; unknown entries are skipped. */
    private static List<String> readTrackHistory(org.json.JSONObject byTrack, String track) {
        List<String> out = new ArrayList<>();
        if (byTrack == null) return out;
        JSONArray arr = byTrack.optJSONArray(track);
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            String a = arr.optString(i, "");
            if (isAxis(a)) out.add(a);
        }
        return out;
    }
}
