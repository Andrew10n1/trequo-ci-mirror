package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistence for {@link ScaffoldingPolicy} evidence and the decision portfolio
 * (Lane S4, 12 Dec 2026), following the {@link SkillEvidenceStore} /
 * {@link ProfileEvidence} patterns: append-only records in one JSON document under
 * one {@link KeyValueStore} key, source-linked, never rewritten in place.
 *
 * <p>Two record kinds share the document:
 * <ul>
 *   <li><b>evidence</b> — one {@link ScaffoldingPolicy.Record} per scored first-attempt
 *       decision. This is what fades the scaffolding and what the competency profile
 *       reads as decision-making evidence (axis: decision quality; the justification
 *       axis is carried on the portfolio entry). Same-day retries are practice, not
 *       evidence: {@link #record} refuses non-first-attempt records so no surface can
 *       farm the fade by replaying a moment (day-scale first-attempt rule, as in
 *       {@link DecisionEngine}).</li>
 *   <li><b>portfolio</b> — one {@link PortfolioEntry} per debriefed decision, first
 *       attempt or practice, so the learner can re-read their calls: what they chose,
 *       why, how the decision scored, and what luck did with it. Portfolio entries
 *       never move the scaffolding stage.</li>
 * </ul>
 *
 * <p>Fail-closed, like the other evidence stores: a corrupt or newer-schema document
 * is never overwritten — reads return empty, writes return false, and the stored
 * bytes stay untouched for recovery. JSON-null fields are guarded with
 * {@code isNull} before {@code optString} (on Android, optString of a JSON null
 * returns the literal string "null").
 */
final class ScaffoldingEvidenceStore {

    static final String KEY = "scaffolding.evidence.v1";
    static final int SCHEMA_VERSION = 1;
    /** Portfolio is a reading record, not an archive: oldest entries roll off. */
    static final int MAX_PORTFOLIO_ENTRIES = 200;
    /** Evidence is small and load-bearing for the fade; cap far above any real use. */
    static final int MAX_EVIDENCE_RECORDS = 1000;

    private ScaffoldingEvidenceStore() {
    }

    /** One debriefed decision in the learner's portfolio. Immutable. */
    static final class PortfolioEntry {
        final String type;
        final String context;
        final int minute;
        final String momentTitle;
        final String optionLabel;
        /** The coach's own defence, verbatim ("" when none was written). */
        final String defendedNote;
        /** Rubric score for decision quality 0..10 — never the outcome. */
        final double rubricScore;
        /** What luck did: see {@link DecisionDebrief} luck words. */
        final String luckWord;
        final String outcomeLine;
        final boolean firstAttempt;
        final long at;

        PortfolioEntry(String type, String context, int minute, String momentTitle,
                       String optionLabel, String defendedNote, double rubricScore,
                       String luckWord, String outcomeLine, boolean firstAttempt, long at) {
            this.type = type == null ? "" : type;
            this.context = context == null ? "" : context;
            this.minute = Math.max(0, Math.min(90, minute));
            this.momentTitle = momentTitle == null ? "" : momentTitle;
            this.optionLabel = optionLabel == null ? "" : optionLabel;
            this.defendedNote = defendedNote == null ? "" : defendedNote;
            this.rubricScore = Math.max(0.0, Math.min(10.0, rubricScore));
            this.luckWord = luckWord == null ? "" : luckWord;
            this.outcomeLine = outcomeLine == null ? "" : outcomeLine;
            this.firstAttempt = firstAttempt;
            this.at = Math.max(0L, at);
        }

        /** One-line portfolio read: minute, call, quality, luck. Judges the call, not the coach. */
        String line() {
            return minute + "' · " + ScaffoldingPolicy.typeLabel(type) + " · " + optionLabel
                    + " · decision " + String.format(java.util.Locale.US, "%.1f", rubricScore)
                    + "/10 · " + luckWord + (firstAttempt ? "" : " · practice retry");
        }
    }

    // ---- Evidence ----

    /** All evidence records, oldest first. Empty when none / unreadable. Never null. */
    static List<ScaffoldingPolicy.Record> records(KeyValueStore store) {
        List<ScaffoldingPolicy.Record> out = new ArrayList<>();
        JSONObject root = read(store);
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("evidence");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            out.add(new ScaffoldingPolicy.Record(
                    string(o, "type"), string(o, "context"),
                    o.optDouble("rubric", 0.0), o.optLong("at", 0L),
                    o.optBoolean("first", false)));
        }
        return out;
    }

    /**
     * Appends one evidence record. Returns false — and writes nothing — when the
     * record is not a first attempt (practice never fades scaffolding), the type is
     * blank, or the stored document is corrupt/newer (fail-closed).
     */
    static boolean record(KeyValueStore store, ScaffoldingPolicy.Record record) {
        if (store == null || record == null || !record.firstAttempt
                || record.type.isEmpty()) {
            return false;
        }
        JSONObject root = readOrCreate(store);
        if (root == null) return false;
        try {
            JSONArray arr = root.optJSONArray("evidence");
            if (arr == null) {
                arr = new JSONArray();
                root.put("evidence", arr);
            }
            if (arr.length() >= MAX_EVIDENCE_RECORDS) return false;
            JSONObject o = new JSONObject();
            o.put("type", record.type);
            o.put("context", record.context);
            o.put("rubric", record.rubricScore);
            o.put("at", record.at);
            o.put("first", true);
            arr.put(o);
            store.put(KEY, root.toString());
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    /** Stage for a type/context straight from stored evidence. */
    static ScaffoldingPolicy.Stage stage(KeyValueStore store, String type, String context) {
        return ScaffoldingPolicy.stageFor(type, context, records(store));
    }

    // ---- Portfolio ----

    /** Portfolio entries, newest first. Empty when none / unreadable. Never null. */
    static List<PortfolioEntry> portfolio(KeyValueStore store) {
        List<PortfolioEntry> out = new ArrayList<>();
        JSONObject root = read(store);
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("portfolio");
        if (arr == null) return out;
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            out.add(new PortfolioEntry(
                    string(o, "type"), string(o, "context"), o.optInt("minute", 0),
                    string(o, "moment"), string(o, "option"), string(o, "note"),
                    o.optDouble("rubric", 0.0), string(o, "luck"), string(o, "outcome"),
                    o.optBoolean("first", false), o.optLong("at", 0L)));
        }
        return out;
    }

    /**
     * Appends one portfolio entry (practice retries included — the portfolio is the
     * learner's own record of their calls). Oldest entries roll off past
     * {@link #MAX_PORTFOLIO_ENTRIES}. Fail-closed like {@link #record}.
     */
    static boolean addPortfolio(KeyValueStore store, PortfolioEntry entry) {
        if (store == null || entry == null) return false;
        JSONObject root = readOrCreate(store);
        if (root == null) return false;
        try {
            JSONArray arr = root.optJSONArray("portfolio");
            if (arr == null) {
                arr = new JSONArray();
                root.put("portfolio", arr);
            }
            JSONObject o = new JSONObject();
            o.put("type", entry.type);
            o.put("context", entry.context);
            o.put("minute", entry.minute);
            o.put("moment", entry.momentTitle);
            o.put("option", entry.optionLabel);
            o.put("note", entry.defendedNote);
            o.put("rubric", entry.rubricScore);
            o.put("luck", entry.luckWord);
            o.put("outcome", entry.outcomeLine);
            o.put("first", entry.firstAttempt);
            o.put("at", entry.at);
            arr.put(o);
            while (arr.length() > MAX_PORTFOLIO_ENTRIES) arr.remove(0);
            store.put(KEY, root.toString());
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    /**
     * Competency-profile line for decision-making evidence, in the ProfileEvidence
     * voice: counts and averages with n shown, "no evidence yet" instead of an
     * invented zero. Reads evidence only — portfolio practice never inflates it.
     */
    static String competencyLine(KeyValueStore store) {
        List<ScaffoldingPolicy.Record> all = records(store);
        if (all.isEmpty()) return "In-match decisions · No evidence yet";
        double total = 0.0;
        java.util.Set<String> types = new java.util.LinkedHashSet<>();
        for (ScaffoldingPolicy.Record r : all) {
            total += r.rubricScore;
            types.add(r.type);
        }
        return "In-match decisions · " + all.size() + " scored first-attempt decision"
                + (all.size() == 1 ? "" : "s") + " across " + types.size() + " type"
                + (types.size() == 1 ? "" : "s") + " · decision quality average "
                + String.format(java.util.Locale.US, "%.1f", total / all.size()) + "/10";
    }

    // ---- Document handling (fail-closed) ----

    /** Parsed document, or null when absent/corrupt/newer. Absent is not corrupt. */
    private static JSONObject read(KeyValueStore store) {
        if (store == null) return null;
        String raw;
        try {
            raw = store.get(KEY, "");
        } catch (Exception e) {
            return null;
        }
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(raw);
            return root.optInt("schemaVersion", 0) == SCHEMA_VERSION ? root : null;
        } catch (JSONException e) {
            return null;
        }
    }

    /**
     * Document to append to: a fresh one when nothing is stored, the stored one when
     * it parses at this schema, null (write nothing) when stored bytes are corrupt
     * or from a newer schema.
     */
    private static JSONObject readOrCreate(KeyValueStore store) {
        String raw;
        try {
            raw = store.get(KEY, "");
        } catch (Exception e) {
            return null;
        }
        if (raw == null || raw.trim().isEmpty()) {
            try {
                JSONObject root = new JSONObject();
                root.put("schemaVersion", SCHEMA_VERSION);
                root.put("evidence", new JSONArray());
                root.put("portfolio", new JSONArray());
                return root;
            } catch (JSONException e) {
                return null;
            }
        }
        return read(store);
    }

    /** optString with the Android JSON-null guard: a stored null reads as "", never "null". */
    private static String string(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        String v = o.optString(key, "");
        return v == null ? "" : v;
    }
}
