package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Reasoning/depth/Pro-lens checks, split verbatim from DecisionEngine
 * (C-13 god-file paydown, solve-partials 2026-12-22). */
final class DecisionReasoningChecks {
    private DecisionReasoningChecks() {}

    /** The four reasoning checks for one scenario: true when the reasoning names at least one of the
     * scenario's authored keywords for that check (whole-word match, case-insensitive). A scenario
     * without a keyword set for a check fails that check — the set is the contract, and a missing
     * set must not silently pass. */
    static JSONObject reasoningChecks(JSONObject scenario, String reasoning) {
        return DecisionEngine.ReasoningRubric.check(scenario, reasoning);
    }

    /** The two depth moves for one scenario: true when the reasoning names at least one of the
     * scenario's authored consequence phrases for that move (whole-word match, case-insensitive).
     * Counterfactual phrases name what the learner would do instead ("would hold", "would shoot");
     * second-order phrases name what the decision hands the opponent ("second ball", "switch play").
     * Same contract as {@link #reasoningChecks}: a scenario without a keyword set for a move fails
     * that move — a missing set must not silently pass. The depth moves are reported, never
     * folded into the 0–4 reasoning score. */
    static JSONObject depthChecks(JSONObject scenario, String reasoning) {
        return DecisionEngine.ReasoningRubric.depth(scenario, reasoning);
    }

    /**
     * The Pro-lens second pass for the C→Pro discrimination ladder (P0-4). Given a scenario and the
     * learner's Pro-level reasoning, checks which Pro lens elements the reasoning names, each against
     * the scenario's authored {@code proLensKeywords} sets (mechanism / tradeOff / opponentAdjustment
     * / counter / fallback). Scored only on the added Pro elements — never on repeating the C answer.
     * Returns {@code {element: boolean, ...}} plus {@code score} (0-5) and {@code missed}.
     */
    static JSONObject proLensCheck(JSONObject scenario, String reasoning) {
        String[] elements = {"mechanism", "tradeOff", "opponentAdjustment", "counter", "fallback"};
        JSONObject out = new JSONObject();
        String text = reasoning == null ? "" : reasoning;
        JSONObject sets = scenario == null ? null : scenario.optJSONObject("proLensKeywords");
        java.util.List<String> missed = new java.util.ArrayList<>();
        int score = 0;
        for (String element : elements) {
            boolean hit = false;
            JSONArray words = sets == null ? null : sets.optJSONArray(element);
            if (words != null) {
                for (int i = 0; i < words.length(); i++) {
                    String w = words.optString(i, "").trim();
                    if (w.isEmpty()) continue;
                    if (java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(w.toLowerCase(java.util.Locale.ROOT)) + "\\b",
                            java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text).find()) { hit = true; break; }
                }
            }
            try { out.put(element, hit); } catch (JSONException e) { throw new IllegalStateException(e); }
            if (hit) score++; else missed.add(element);
        }
        try { out.put("score", score); out.put("missed", new org.json.JSONArray(missed)); } catch (JSONException e) { throw new IllegalStateException(e); }
        return out;
    }

    static String join(JSONArray a, String field, String sep) {
        StringBuilder b = new StringBuilder();
        boolean first = true;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue; // a non-object element contributes nothing
            if (!first) b.append(sep);
            first = false;
            b.append(o.optString(field));
        }
        return b.toString();
    }
}
