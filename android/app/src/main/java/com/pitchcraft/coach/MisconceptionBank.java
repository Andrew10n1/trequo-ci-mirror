package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Misconception bank lookup (D P1-6). Each entry names a documented coaching
 * misconception, a diagnostic item a holder will answer confidently and wrongly, the
 * correct causal account, a counterexample, the principle violated, and the retrieval
 * set + transfer item the app routes to when the misconception is triggered.
 *
 * <p>Wired 12 Dec 2026 (Lane E): until then this class had no production caller and
 * {@code content/misconceptions.json} was never copied into assets, so the bank was
 * dead code. The asset {@code misconceptions.json} (identical copy of the content
 * file) now loads through {@link #ensureLoaded}, the Prove-it screen runs the
 * diagnostic (commit an answer, then reveal, then self-mark - the app does not fake
 * a deterministic grade for free text), and a triggered entry routes to its retrieval
 * set and, where its principle has transfer-bank items, to the transfer check.
 *
 * <p>Counterexample honesty (W3 verification + D2 expansion, 12 Dec 2026): every
 * entry of the 32-entry bank carries {@code counterexampleStatus} — "verified"
 * (20: numbers/chain recomputed from StatsBomb event data, or a published-study
 * paraphrase claiming no more than its source), "illustrative" (11: metrics or
 * citation verified, causal/normative claim an inference, labelled Illustration
 * in the text), or "unverified" (1: m7, not verifiable from event data and no
 * citable primary source strong enough to upgrade it). Only "verified" entries
 * are labelled verified in-product via {@link #counterexampleVerified}.
 */
final class MisconceptionBank {
    static final String ASSET_NAME = "misconceptions.json";
    static final String KEY = "misconception.v1";
    /** A committed diagnostic answer shorter than this is not an answer. */
    static final int MIN_ANSWER_CHARS = 20;

    private static JSONObject bank;
    private static boolean assetsTried;

    private MisconceptionBank() {
    }

    /** Load the bundled bank once per process, mirroring TransferProtocol.ensureLoaded. */
    static synchronized void ensureLoaded(android.content.Context context) {
        if (assetsTried) return;
        assetsTried = true;
        try (java.io.InputStream in = context.getAssets().open(ASSET_NAME)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            load(new JSONObject(out.toString("UTF-8")));
        } catch (Exception e) {
            bank = null;
        }
    }

    static synchronized void load(JSONObject file) {
        bank = file != null && list(file).length() > 0 ? file : null;
    }

    /** The loaded bank, or null when the asset is missing/invalid. */
    static synchronized JSONObject bank() {
        return bank;
    }

    static synchronized void resetForTests() {
        bank = null;
        assetsTried = false;
    }

    /**
     * True only when the entry's counterexample is verified against event data.
     * Entries with an explicit {@code counterexampleStatus} are verified only
     * when it says "verified" — illustrative entries may cite a match for
     * their metrics without the causal claim being verified. Legacy entries
     * without a status fall back to the cited-match check.
     */
    static boolean counterexampleVerified(JSONObject entry) {
        if (entry == null) return false;
        String status = entry.optString("counterexampleStatus", "");
        if (!status.isEmpty()) return "verified".equals(status);
        String match = entry.optString("counterexampleMatch", "");
        return !match.isEmpty() && !match.toLowerCase(java.util.Locale.ROOT).contains("verify");
    }

    /** The misconceptions array from the bank object. */
    static JSONArray list(JSONObject bank) {
        if (bank == null) return new JSONArray();
        JSONArray a = bank.optJSONArray("misconceptions");
        return a == null ? new JSONArray() : a;
    }

    /** Find one entry by id; null when absent. */
    static JSONObject get(JSONObject bank, String id) {
        if (bank == null || id == null || id.isEmpty()) return null;
        JSONArray a = list(bank);
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m != null && id.equals(m.optString("id"))) return m;
        }
        return null;
    }

    /**
     * Learner copy for one entry field in the chrome language. German copy
     * lives in the entry's {@code de} object (32/32 entries, every field);
     * a missing/blank German field falls back to the English source, never
     * blank. Storage keys and the EN principle slug are not learner copy
     * and stay untouched (see {@link #record}).
     */
    static String localized(JSONObject entry, String field, boolean german) {
        if (entry == null) return "";
        if (german && !entry.isNull("de")) {
            JSONObject de = entry.optJSONObject("de");
            if (de != null && !de.isNull(field)) {
                String v = de.optString(field, "");
                if (v != null && !v.trim().isEmpty() && !"null".equals(v.trim())) {
                    return v.trim();
                }
            }
        }
        String v = entry.isNull(field) ? "" : entry.optString(field, "");
        return v == null || "null".equals(v.trim()) ? "" : v.trim();
    }

    /** Array twin of {@link #localized} (retrievalSet); EN fallback, never null. */
    static JSONArray localizedArray(JSONObject entry, String field, boolean german) {
        if (entry == null) return new JSONArray();
        if (german && !entry.isNull("de")) {
            JSONObject de = entry.optJSONObject("de");
            if (de != null && !de.isNull(field)) {
                JSONArray arr = de.optJSONArray(field);
                if (arr != null && arr.length() > 0) return arr;
            }
        }
        JSONArray arr = entry.isNull(field) ? null : entry.optJSONArray(field);
        return arr == null ? new JSONArray() : arr;
    }

    /** The named misconception for an id — what the app shows the learner when triggered. */
    static String name(JSONObject bank, String id) {
        return name(bank, id, false);
    }

    /** As above, in German when {@code german} is set (EN fallback). */
    static String name(JSONObject bank, String id, boolean german) {
        return localized(get(bank, id), "misconception", german);
    }

    /** The routing payload for a triggered misconception: principle + retrieval set + transfer item. */
    static JSONObject routing(JSONObject bank, String id) {
        return routing(bank, id, false);
    }

    /** As above; {@code german} reads the {@code de} principle/retrieval/transfer copy. */
    static JSONObject routing(JSONObject bank, String id, boolean german) {
        JSONObject m = get(bank, id);
        JSONObject out = new JSONObject();
        try {
            out.put("id", id);
            out.put("principle", localized(m, "principle", german));
            out.put("retrievalSet", localizedArray(m, "retrievalSet", german));
            out.put("transferItem", localized(m, "transferItem", german));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    /** Ids of entries whose principle matches, for grouping triggered misconceptions by theme. */
    static List<String> byPrinciple(JSONObject bank, String principle) {
        List<String> out = new ArrayList<>();
        if (bank == null || principle == null || principle.isEmpty()) return out;
        JSONArray a = list(bank);
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m != null && principle.equals(m.optString("principle"))) out.add(m.optString("id"));
        }
        return out;
    }

    // ---- Diagnostic attempts (storage key misconception.v1) ----

    private static JSONObject attempts(KeyValueStore store) {
        try {
            return new JSONObject(store.get(KEY, "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /** The stored diagnostic record for an entry, or null when never attempted. */
    static JSONObject attempt(KeyValueStore store, String id) {
        if (store == null || id == null) return null;
        JSONObject record = attempts(store).optJSONObject(id);
        return record == null || record.optLong("at", 0) <= 0 ? null : record;
    }

    /** First entry the learner has not yet diagnosed, in file order; null when all done. */
    static JSONObject nextUnattempted(JSONObject bank, KeyValueStore store) {
        JSONArray a = list(bank);
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m != null && attempt(store, m.optString("id")) == null) return m;
        }
        return null;
    }

    /** How many entries carry a stored diagnostic. */
    static int attemptedCount(JSONObject bank, KeyValueStore store) {
        int count = 0;
        JSONArray a = list(bank);
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m != null && attempt(store, m.optString("id")) != null) count++;
        }
        return count;
    }

    /**
     * Records a diagnostic: the answer the learner committed before the reveal, and
     * their honest self-mark afterwards ({@code held} = "that was my answer too").
     * The app deliberately does not grade the free text - a keyword match would fake
     * a judgement it cannot make. Refuses (null, nothing stored) for an unknown entry
     * or an answer below {@link #MIN_ANSWER_CHARS}; a re-diagnosis replaces the
     * record and keeps a count, like capstone resubmission.
     */
    static JSONObject record(JSONObject bank, KeyValueStore store, String id,
                             String committedAnswer, boolean held, long now) {
        JSONObject entry = get(bank, id);
        String answer = committedAnswer == null ? "" : committedAnswer.trim();
        if (entry == null || store == null || answer.length() < MIN_ANSWER_CHARS) return null;
        JSONObject all = attempts(store);
        JSONObject previous = all.optJSONObject(id);
        JSONObject record = new JSONObject();
        try {
            record.put("id", id);
            record.put("principle", entry.optString("principle"));
            record.put("answer", answer);
            record.put("held", held);
            record.put("at", now);
            record.put("diagnoses", previous == null ? 1 : previous.optInt("diagnoses", 0) + 1);
            all.put(id, record);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        store.put(KEY, all.toString());
        return record;
    }
}
