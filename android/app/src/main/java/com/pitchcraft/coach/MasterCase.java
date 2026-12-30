package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Master Case lesson template (review P2 "Benchmark additions"; 6 Dec 2026).
 *
 * <p>A case freezes one real moment from a stored StatsBomb match BEFORE the outcome, asks the
 * learner to call what happens next, then shows the actual event with its locator and data.
 * The rule that makes it shippable is enforced here: no {@code actualOutcome}, no case. A case
 * with a made-up outcome, a missing event id, a locator that does not name the match and event,
 * or a choice index outside the options is dropped at load time rather than rendered.
 *
 * <p>The transfer task is part of the template, because the point is judging the decision, not
 * remembering the result.
 */
final class MasterCase {

    static final class Case {
        String id = "";
        long matchId;
        int minute;
        int second;
        String eventId = "";
        String title = "";
        String prompt = "";
        final List<String> options = new ArrayList<>();
        int correctIndex = -1;
        String actualOutcome = "";
        String locator = "";
        String transferTask = "";
        Double xg;
        String sourceNote = "";

        /** True only when every field a shippable case needs is present and consistent. */
        boolean shippable() {
            if (id.trim().isEmpty() || matchId <= 0 || eventId.trim().isEmpty()) return false;
            if (title.trim().isEmpty() || prompt.trim().isEmpty()) return false;
            if (options.size() < 2 || options.size() > 4) return false;
            if (correctIndex < 0 || correctIndex >= options.size()) return false;
            if (actualOutcome.trim().isEmpty()) return false;
            if (!locator.contains(Long.toString(matchId)) || !locator.contains(eventId)) return false;
            return !transferTask.trim().isEmpty();
        }

        boolean isCorrect(int choice) {
            return choice == correctIndex;
        }

        /** The line shown after the answer: the actual event, its locator and xG when present. */
        String outcomeLine() {
            StringBuilder s = new StringBuilder(actualOutcome.trim());
            if (xg != null) {
                s.append(" (xG ").append(String.format(java.util.Locale.ROOT, "%.3f", xg)).append(')');
            }
            s.append(" \u2014 ").append(locator.trim());
            return s.toString();
        }
    }

    private MasterCase() {
    }

    static Case parse(JSONObject o) {
        if (o == null) return null;
        Case c = new Case();
        c.id = o.optString("id", "");
        c.matchId = o.optLong("matchId", 0L);
        c.minute = o.optInt("minute", 0);
        c.second = o.optInt("second", 0);
        c.eventId = o.optString("eventId", "");
        c.title = o.optString("title", "");
        c.prompt = o.optString("prompt", "");
        c.correctIndex = o.optInt("correctIndex", -1);
        c.actualOutcome = o.optString("actualOutcome", "");
        c.locator = o.optString("locator", "");
        c.transferTask = o.optString("transferTask", "");
        c.sourceNote = o.optString("sourceNote", "");
        if (o.has("xg") && !o.isNull("xg")) {
            try {
                c.xg = o.getDouble("xg");
            } catch (Exception ignored) {
                c.xg = null;
            }
        }
        JSONArray options = o.optJSONArray("options");
        if (options != null) {
            for (int i = 0; i < options.length() && i < 4; i++) {
                String text = options.optString(i, "");
                if (!text.trim().isEmpty()) c.options.add(text.trim());
            }
        }
        return c.shippable() ? c : null;
    }

    /** Parses a bundled case file; unshippable entries are skipped, never patched. */
    static List<Case> load(String json) {
        List<Case> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(json);
            JSONArray cases = root.optJSONArray("cases");
            if (cases == null) return out;
            for (int i = 0; i < cases.length(); i++) {
                Case c = parse(cases.optJSONObject(i));
                if (c != null) out.add(c);
            }
        } catch (Exception ignored) {
            // Fail soft: a broken file means no cases, not an invented one.
        }
        return out;
    }

    static String assetName() {
        return "master-cases.json";
    }

    static final String CHOICE_STORE = "decision.mastercase.v1";

    /** The stored option index for a master case, or -1 when it has not been answered. */
    static int choice(KeyValueStore kv, String id) {
        try {
            return new JSONObject(kv.get(CHOICE_STORE, "{}")).optInt(id, -1);
        } catch (Exception e) {
            return -1;
        }
    }

    /** Stores the learner's call for a master case (stored evidence is not touched). */
    static void setChoice(KeyValueStore kv, String id, int choice) {
        try {
            JSONObject all = new JSONObject(kv.get(CHOICE_STORE, "{}"));
            all.put(id, choice);
            kv.put(CHOICE_STORE, all.toString());
        } catch (Exception ignored) {
            // An unstored call still renders this session; it is simply asked again next time.
        }
    }
}
