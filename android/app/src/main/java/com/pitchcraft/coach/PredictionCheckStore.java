package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Rolling prediction-check results (P0-8, 5 Dec 2026): every attempt a learner
 * makes at a {@link PredictionCheck}, and the rolling accuracy per check type.
 *
 * <p>One attempt records what was predicted, what the event stream actually did
 * next, and whether they matched — {@code correct} is derived at record time
 * from predicted vs actual, never taken on trust from a caller. The rolling rate
 * is correct/total over the last N attempts of a type (or all of them when N is
 * 0 or negative); it returns -1 when there are no attempts yet, so a UI shows
 * "no attempts yet" instead of a misleading 0%. Compare it against
 * {@link PredictionCheck#baseRate} — the base rate is what guessing scores.
 *
 * <p>Additive key {@code "prediction.checks.v1"}, device only. The same storage
 * rules as {@link StudySessionStore} and {@link MatchHistoryStore}: a corrupt
 * record reads as no attempts, never a crash, and {@link #record} refuses to
 * overwrite a corrupt blob, leaving it untouched (the F6/J11 wipe class).
 *
 * <p>Lane 6 — Data Depth (11 Dec 2026): the two new {@link PredictionCheck.Type}s
 * are recorded under their enum names through the {@code *ByName} methods
 * ({@link #recordByName}, {@link #countByName}, {@link #rollingRateByName}),
 * so one store and one rolling rate cover all five types. The {@code Type}
 * overloads delegate to them and are unchanged in behaviour.
 */
final class PredictionCheckStore {
    static final String KEY = "prediction.checks.v1";
    static final int MAX_ATTEMPTS = 200;

    /** One recorded attempt. */
    static final class Attempt {
        String type = "";
        int freezePosition;
        long matchId;
        String predicted = "";
        String actual = "";
        boolean correct;
        long at;

        Attempt() {
        }

        Attempt(String type, int freezePosition, long matchId, String predicted,
                String actual, boolean correct, long at) {
            this.type = type == null ? "" : type;
            this.freezePosition = freezePosition;
            this.matchId = matchId;
            this.predicted = predicted == null ? "" : predicted;
            this.actual = actual == null ? "" : actual;
            this.correct = correct;
            this.at = at;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("v", 1);
            o.put("type", type);
            o.put("freeze", freezePosition);
            o.put("matchId", matchId);
            o.put("predicted", predicted);
            o.put("actual", actual);
            o.put("correct", correct);
            o.put("at", at);
            return o;
        }

        /** Lenient read: a bad or partial record still yields an attempt, never a crash. */
        static Attempt fromJson(JSONObject o) {
            Attempt a = new Attempt();
            if (o == null) return a;
            a.type = o.optString("type", "");
            a.freezePosition = o.optInt("freeze", -1);
            a.matchId = o.optLong("matchId", 0);
            a.predicted = o.optString("predicted", "");
            a.actual = o.optString("actual", "");
            a.correct = o.optBoolean("correct", false);
            a.at = o.optLong("at", 0);
            return a;
        }
    }

    private final KeyValueStore store;

    PredictionCheckStore(KeyValueStore store) {
        this.store = store;
    }

    List<Attempt> attempts() {
        return parse(store.get(KEY, ""));
    }

    int count() {
        return attempts().size();
    }

    int count(PredictionCheck.Type type) {
        return countByName(type == null ? "" : type.name());
    }

    /** Attempts of one type, named by its {@link PredictionCheck.Type} name. */
    int countByName(String typeName) {
        if (typeName == null || typeName.isEmpty()) return 0;
        int n = 0;
        for (Attempt a : attempts()) {
            if (typeName.equals(a.type)) n++;
        }
        return n;
    }

    /**
     * Records one attempt. {@code correct} is derived here (predicted equals
     * actual, and a blank prediction is never correct), never trusted from the
     * caller. Returns false when refused: null type, or the stored blob is
     * corrupt (left untouched, never overwritten with only this attempt).
     */
    boolean record(PredictionCheck.Type type, int freezePosition, long matchId,
                   String predicted, String actual, long at) {
        return recordByName(type == null ? null : type.name(), freezePosition, matchId,
                predicted, actual, at);
    }

    /**
     * Records one attempt of a type named by string — the Lane 6 types
     * ({@link PredictionCheck.Type#NEXT_EVENT_TYPE},
     * {@link PredictionCheck.Type#NEXT_SHOT_XG_OVER_UNDER}) are recorded under
     * their enum names exactly as the P0-8 types are, so one store, one
     * rolling rate and one signal rule cover all five types. Same refusal
     * rules as {@link #record(PredictionCheck.Type, int, long, String, String, long)}.
     * Named {@code recordByName} (not an overload) so a null type literal
     * still resolves to {@link #record(PredictionCheck.Type, int, long, String, String, long)}.
     */
    boolean recordByName(String typeName, int freezePosition, long matchId,
                   String predicted, String actual, long at) {
        if (typeName == null || typeName.isEmpty()) return false;
        String pred = predicted == null ? "" : predicted;
        String act = actual == null ? "" : actual;
        boolean correct = !pred.isEmpty() && pred.equals(act);
        List<Attempt> list = parseStrict(store.get(KEY, ""));
        if (list == null) {
            android.util.Log.w("TrequoPrediction",
                    "Prediction check not saved: stored checks are corrupt, keeping the blob untouched");
            return false;
        }
        list.add(new Attempt(typeName, freezePosition, matchId, pred, act, correct, at));
        while (list.size() > MAX_ATTEMPTS) list.remove(0);
        boolean written = write(list);
        // Lane G1 outcome log: prediction vs actual joins the calibration
        // log only once the attempt itself is safely stored.
        if (written) EngineCalibration.recordPrediction(store, typeName, correct, at);
        return written;
    }

    /**
     * Rolling accuracy over the last N attempts of one type (N &lt;= 0 means all
     * of them). -1 when there are no attempts of that type yet.
     */
    double rollingRate(PredictionCheck.Type type, int lastN) {
        return rollingRateByName(type == null ? "" : type.name(), lastN);
    }

    /** Rolling accuracy over the last N attempts of one type, named by string. */
    double rollingRateByName(String typeName, int lastN) {
        if (typeName == null || typeName.isEmpty()) return -1.0;
        int total = 0;
        int correct = 0;
        List<Attempt> all = attempts();
        for (int i = all.size() - 1; i >= 0; i--) {
            Attempt a = all.get(i);
            if (!typeName.equals(a.type)) continue;
            if (lastN > 0 && total >= lastN) break;
            total++;
            if (a.correct) correct++;
        }
        if (total == 0) return -1.0;
        return (double) correct / total;
    }

    /** Rolling accuracy over the last N attempts of any type (-1 when none yet). */
    double overallRate(int lastN) {
        int total = 0;
        int correct = 0;
        List<Attempt> all = attempts();
        for (int i = all.size() - 1; i >= 0; i--) {
            Attempt a = all.get(i);
            if (lastN > 0 && total >= lastN) break;
            total++;
            if (a.correct) correct++;
        }
        if (total == 0) return -1.0;
        return (double) correct / total;
    }

    private boolean write(List<Attempt> attempts) {
        try {
            JSONArray arr = new JSONArray();
            for (Attempt a : attempts) arr.put(a.toJson());
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("attempts", arr);
            store.put(KEY, root.toString());
            return true;
        } catch (JSONException e) {
            android.util.Log.w("TrequoPrediction", "Prediction checks not saved");
            return false;
        }
    }

    /** Fail-soft read: a corrupt value reads as no attempts, never a crash. */
    static List<Attempt> parse(String raw) {
        List<Attempt> parsed = parseStrict(raw);
        return parsed == null ? new ArrayList<>() : parsed;
    }

    /**
     * Strict read for writers: the parsed list, or null when {@code raw} is
     * non-blank but cannot be parsed at all, or is a valid JSON object with no
     * {@code attempts} key / an {@code attempts} value that is not an array.
     * Blank input is a genuinely empty store, not corruption. Same rule as
     * {@link StudySessionStore#parseStrict} (F6/J11).
     */
    static List<Attempt> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            if (!root.has("attempts")) return null;
            JSONArray arr = root.optJSONArray("attempts");
            if (arr == null) return null;
            List<Attempt> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Attempt a = Attempt.fromJson(o);
                if (a.type == null || a.type.isEmpty()) continue;
                out.add(a);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }
}
