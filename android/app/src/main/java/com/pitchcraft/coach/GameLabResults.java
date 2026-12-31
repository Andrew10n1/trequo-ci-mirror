package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GameLab result persistence (audit P1 #8, 5 Dec 2026). Until now the GameLab model was stored
 * (key "gamelab.model") but every stress-test run and sparring verdict evaporated when the screen
 * closed, so the diagnosis loop (I-1/I-5) could never read GameLab evidence. This class stores the
 * outcomes next to the model, in the existing store pattern: one JSON-array log under a new key in
 * the "pitchcraft" SharedPreferences file, via KeyValueStore — the same shape as
 * LearnRetrieval's "retrieval.log.v1" and DecisionEngine's "decision.v1" (capped at 200 entries,
 * newest last, corrupt payload reads as empty, never throws on the UI path).
 *
 * <p>What is stored per stress-test run: scenario id + title, the engine status
 * ("na" / "covered" / "partial" / "exposed"), the failed check questions (they name the exposed
 * principle in the model's own words), and the timestamp. Sparring flags are stored per run as
 * {severity, title} with the opponent index and timestamp — but only when the flag set changed,
 * because the sparring section re-renders on every tap and must not spam the log.
 *
 * <p>What is NOT stored: the model itself (already in "gamelab.model"; a result's timestamp
 * correlates it approximately) and any score — the engine is qualitative by design, and this
 * log stays qualitative. Theme/principle tags do not exist on main yet, so no tag is invented
 * here: scenario ids are the stable keys and the diagnosis lane owns theme grouping (I-1/I-5).
 *
 * <p>One aggregation entry point for the diagnosis lane: {@link #aggregate(KeyValueStore)} returns
 * the latest verdict per scenario (with run count and open questions) plus the exposed/partial
 * scenario lists and the latest sparring flags.
 *
 * <p>Pure Java, no Android imports — plain-JUnit testable like DecisionEngine.
 */
final class GameLabResults {
    // Own key, NOT GameLabEngine.RESULTS_KEY ("gamelab.results.v1"):
    // that key holds the per-scenario JSONObject written by
    // GameLabScreen.saveResult, this log is a JSONArray. Sharing one
    // key meant saveResult (called right after recordStressTest)
    // overwrote the evidence log with an object, read() then parsed
    // it as an empty array -- mirror run 52890718259 chain evidence
    // [] with the run button found and clicked.
    static final String KEY = "gamelab.evidence.v1";
    static final int LOG_LIMIT = 200;

    static final String KIND_STRESS = "stress";
    static final String KIND_SPARRING = "sparring";

    private GameLabResults() {
    }

    /** Appends one record per stress-test run. A null result or a null store writes nothing. Never throws. */
    static void recordStressTest(KeyValueStore store, GameLabEngine.Result result, long now) {
        if (store == null || result == null || result.scenario == null) return;
        try {
            JSONObject o = new JSONObject();
            o.put("kind", KIND_STRESS);
            o.put("scenarioId", result.scenario.id);
            o.put("title", result.scenario.title);
            o.put("status", result.status);
            o.put("at", now);
            JSONArray open = new JSONArray();
            for (String q : result.open) open.put(q);
            o.put("open", open);
            o.put("checks", result.scenario.checks.size());
            o.put("failed", result.open.size());
            // Stamp inside the creating write, then persist, then
            // register the stamped record as citable sim source.
            PrincipleLedger.stampCompletion(store, "sim", o);
            append(store, o);
            PrincipleLedger.registerStamped(store, "sim",
                    result.scenario.id + "@" + now);
        } catch (Exception ignored) {
            // A result that cannot be stored must never break the screen that produced it.
        }
    }

    /**
     * Appends one sparring record, but only when the flag set differs from the last stored sparring
     * record (same severity+title set and same opponent index writes nothing). The sparring section
     * re-renders on every interaction; without this guard every render would append a duplicate.
     * Never throws.
     */
    static void recordSparringIfChanged(KeyValueStore store, List<String[]> flags, int oppIndex, long now) {
        if (store == null || flags == null) return;
        try {
            JSONArray records = read(store);
            JSONObject last = null;
            for (int i = records.length() - 1; i >= 0; i--) {
                JSONObject r = records.optJSONObject(i);
                if (r != null && KIND_SPARRING.equals(r.optString("kind"))) { last = r; break; }
            }
            if (last != null && last.optInt("opp", -999) == oppIndex && sameFlags(last.optJSONArray("flags"), flags)) return;
            JSONObject o = new JSONObject();
            o.put("kind", KIND_SPARRING);
            o.put("at", now);
            o.put("opp", oppIndex);
            JSONArray arr = new JSONArray();
            for (String[] f : flags) {
                if (f == null || f.length < 2) continue;
                JSONObject flag = new JSONObject();
                flag.put("severity", f[0]);
                flag.put("title", f[1]);
                arr.put(flag);
            }
            o.put("flags", arr);
            PrincipleLedger.stampCompletion(store, "sim", o);
            append(store, o);
            PrincipleLedger.registerStamped(store, "sim", "sparring@" + now);
        } catch (Exception ignored) {
            // Same rule as recordStressTest: persistence must never break the screen.
        }
    }

    private static boolean sameFlags(JSONArray stored, List<String[]> flags) {
        List<String> want = new ArrayList<>();
        for (String[] f : flags) {
            if (f == null || f.length < 2) continue;
            want.add(f[0] + "\n" + f[1]);
        }
        if (stored == null || stored.length() != want.size()) return false;
        for (int i = 0; i < stored.length(); i++) {
            JSONObject flag = stored.optJSONObject(i);
            if (flag == null) return false;
            if (!want.get(i).equals(flag.optString("severity") + "\n" + flag.optString("title"))) return false;
        }
        return true;
    }

    /** Best-effort read of the whole log: corrupt or empty payload is an empty log, never an exception. */
    static JSONArray read(KeyValueStore store) {
        if (store == null) return new JSONArray();
        try {
            JSONArray a = new JSONArray(store.get(KEY, "[]"));
            JSONArray out = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject r = a.optJSONObject(i);
                if (r != null) out.put(r);
            }
            return out;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** Latest stress-test record for a scenario, or null when it was never run. */
    static JSONObject latestFor(KeyValueStore store, String scenarioId) {
        if (scenarioId == null) return null;
        JSONArray records = read(store);
        for (int i = records.length() - 1; i >= 0; i--) {
            JSONObject r = records.optJSONObject(i);
            if (r != null && KIND_STRESS.equals(r.optString("kind")) && scenarioId.equals(r.optString("scenarioId"))) return r;
        }
        return null;
    }

    /** Latest sparring record, or null when the sparring section was never opened. */
    static JSONObject latestSparring(KeyValueStore store) {
        JSONArray records = read(store);
        for (int i = records.length() - 1; i >= 0; i--) {
            JSONObject r = records.optJSONObject(i);
            if (r != null && KIND_SPARRING.equals(r.optString("kind"))) return r;
        }
        return null;
    }

    /**
     * Diagnosis entry point (I-1/I-5). One object:
     * {"scenarios": {scenarioId: {"status", "at", "runs", "open": [...]}},
     *  "exposed": [scenarioIds whose latest status is "exposed"],
     *  "partial": [scenarioIds whose latest status is "partial"],
     *  "sparring": {"at", "opp", "flags": [{"severity", "title"}]} or absent when never recorded}.
     * "na" and "covered" scenarios appear under "scenarios" with their status but in neither list.
     * Counts are run counts, never scores; "open" names the exposed principle per failed check.
     */
    static JSONObject aggregate(KeyValueStore store) {
        JSONObject out = new JSONObject();
        JSONObject scenarios = new JSONObject();
        JSONArray exposed = new JSONArray();
        JSONArray partial = new JSONArray();
        try {
            Map<String, JSONObject> latest = new LinkedHashMap<>();
            Map<String, Integer> runs = new LinkedHashMap<>();
            JSONArray records = read(store);
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                if (r == null || !KIND_STRESS.equals(r.optString("kind"))) continue;
                String id = r.optString("scenarioId");
                String status = r.optString("status");
                if (id.isEmpty() || status.isEmpty()) continue;
                latest.put(id, r);
                runs.put(id, runs.containsKey(id) ? runs.get(id) + 1 : 1);
            }
            for (Map.Entry<String, JSONObject> e : latest.entrySet()) {
                JSONObject r = e.getValue();
                JSONObject s = new JSONObject();
                s.put("status", r.optString("status"));
                s.put("at", r.optLong("at", 0));
                s.put("runs", runs.get(e.getKey()));
                JSONArray open = r.optJSONArray("open");
                s.put("open", open == null ? new JSONArray() : open);
                scenarios.put(e.getKey(), s);
                if ("exposed".equals(r.optString("status"))) exposed.put(e.getKey());
                else if ("partial".equals(r.optString("status"))) partial.put(e.getKey());
            }
            out.put("scenarios", scenarios);
            out.put("exposed", exposed);
            out.put("partial", partial);
            JSONObject sparring = latestSparring(store);
            if (sparring != null) {
                JSONObject sp = new JSONObject();
                sp.put("at", sparring.optLong("at", 0));
                sp.put("opp", sparring.optInt("opp", -1));
                JSONArray flags = sparring.optJSONArray("flags");
                sp.put("flags", flags == null ? new JSONArray() : flags);
                out.put("sparring", sp);
            }
        } catch (Exception ignored) {
            // Aggregation over a corrupt log still returns the (possibly empty) object built so far.
        }
        return out;
    }

    // `get` throws the checked JSONException under android.jar's org.json, so it is declared
    // here; both callers already catch Exception, so the log still never throws outwards.
    private static void append(KeyValueStore store, JSONObject record) throws JSONException {
        JSONArray old = read(store);
        old.put(record);
        JSONArray kept = new JSONArray();
        for (int i = Math.max(0, old.length() - LOG_LIMIT); i < old.length(); i++) kept.put(old.get(i));
        store.put(KEY, kept.toString());
    }
}
