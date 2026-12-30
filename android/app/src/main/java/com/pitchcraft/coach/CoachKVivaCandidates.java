package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Decision-source reading for the Coach K viva, split verbatim from
 * CoachKViva (C-13 god-file paydown, solve-partials 2026-12-22). Reads only;
 * a corrupt or absent store contributes nothing and is never repaired. */
final class CoachKVivaCandidates {
    private CoachKVivaCandidates() {}

    /**
     * Every readable decision source, newest first within each store, then the
     * canonical scenarios. Reads only; a corrupt or absent store contributes
     * nothing and is never repaired or overwritten here.
     */
    static List<CoachKViva.Candidate> candidates(KeyValueStore kv) {
        List<CoachKViva.Candidate> out = new ArrayList<>();
        if (kv != null) {
            out.addAll(decisionCandidates(kv));
            out.addAll(simulatorCandidates(kv));
            out.addAll(matchAnalysisCandidates(kv));
            CoachKViva.Candidate plan = sessionPlanCandidate(kv);
            if (plan != null) out.add(plan);
        }
        out.addAll(canonicalCandidates());
        return out;
    }

    /** True when at least one candidate is his own decision, not a canonical scenario. */
    static boolean hasOwnDecision(List<CoachKViva.Candidate> candidates) {
        for (CoachKViva.Candidate c : candidates) if (!c.hypothetical) return true;
        return false;
    }

    private static List<CoachKViva.Candidate> decisionCandidates(KeyValueStore kv) {
        List<CoachKViva.Candidate> out = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(kv.get("decision.v1", "{}"));
            JSONArray attempts = root.optJSONArray("attempts");
            if (attempts == null) return out;
            List<String> seen = new ArrayList<>();
            for (int i = attempts.length() - 1; i >= 0 && out.size() < 3; i--) {
                JSONObject a = attempts.optJSONObject(i);
                if (a == null) continue;
                String scenarioId = CoachKViva.str(a, "scenarioId");
                String reasoning = CoachKViva.str(a, "reasoning").trim();
                if (scenarioId.isEmpty() || reasoning.isEmpty() || seen.contains(scenarioId)) continue;
                seen.add(scenarioId);
                CoachKViva.Candidate c = new CoachKViva.Candidate();
                c.type = CoachKViva.DecisionType.DECISION;
                c.title = "Your Decision Trainer call · " + scenarioId;
                c.sourceText = CoachKViva.clip("Your reasoning, as you wrote it: “" + reasoning + "”");
                String verdict = CoachKViva.str(a, "verdict");
                c.provenance = "From your Decision Trainer attempts"
                        + (verdict.isEmpty() ? "" : " · verdict then: " + verdict)
                        + CoachKViva.dateSuffix(a.optLong("at", 0)) + ".";
                out.add(c);
            }
        } catch (Exception ignored) {
            // Unreadable store: no candidates from it, never a crash.
        }
        return out;
    }

    private static List<CoachKViva.Candidate> simulatorCandidates(KeyValueStore kv) {
        List<CoachKViva.Candidate> out = new ArrayList<>();
        try {
            JSONArray records = new JSONArray(kv.get("gamelab.results.v1", "[]"));
            List<String> seen = new ArrayList<>();
            for (int i = records.length() - 1; i >= 0 && out.size() < 3; i--) {
                JSONObject r = records.optJSONObject(i);
                if (r == null || !"stress".equals(CoachKViva.str(r, "kind"))) continue;
                String title = CoachKViva.str(r, "title").trim();
                if (title.isEmpty() || seen.contains(title)) continue;
                seen.add(title);
                CoachKViva.Candidate c = new CoachKViva.Candidate();
                c.type = CoachKViva.DecisionType.SIMULATOR;
                c.title = "Your GameLab model under stress · " + title;
                StringBuilder text = new StringBuilder("Stress-test verdict then: ")
                        .append(CoachKViva.str(r, "status").isEmpty() ? "recorded" : CoachKViva.str(r, "status")).append(".");
                JSONArray open = r.optJSONArray("open");
                if (open != null && open.length() > 0) {
                    text.append(" Open questions it left you:");
                    for (int k = 0; k < open.length() && k < 3; k++) {
                        Object q = open.opt(k);
                        if (q instanceof String) text.append(" ").append((String) q);
                    }
                }
                c.sourceText = CoachKViva.clip(text.toString());
                c.provenance = "From your GameLab stress-test results" + CoachKViva.dateSuffix(r.optLong("at", 0)) + ".";
                out.add(c);
            }
        } catch (Exception ignored) { /* Unreadable simulator store contributes no candidate; canonical scenarios still offered. */ }
        return out;
    }

    private static List<CoachKViva.Candidate> matchAnalysisCandidates(KeyValueStore kv) {
        List<CoachKViva.Candidate> out = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(kv.get("match.analysis.v1", "{}"));
            JSONArray sets = root.optJSONArray("sets");
            if (sets == null) return out;
            for (int i = sets.length() - 1; i >= 0 && out.size() < 2; i--) {
                JSONObject set = sets.optJSONObject(i);
                JSONObject areas = set == null ? null : set.optJSONObject("areas");
                if (areas == null) continue;
                StringBuilder text = new StringBuilder();
                java.util.Iterator<String> names = areas.keys();
                while (names != null && names.hasNext()) {
                    String area = names.next();
                    String note = area == null ? "" : CoachKViva.str(areas, area).trim();
                    if (!note.isEmpty()) {
                        if (text.length() > 0) text.append(" ");
                        text.append(area).append(": “").append(note).append("”");
                    }
                }
                if (text.length() == 0) continue;
                CoachKViva.Candidate c = new CoachKViva.Candidate();
                c.type = CoachKViva.DecisionType.MATCH_ANALYSIS;
                c.title = "Your match-analysis notes";
                c.sourceText = CoachKViva.clip(text.toString());
                c.provenance = "From your saved match-analysis observations"
                        + CoachKViva.dateSuffix(set.optLong("at", 0)) + ". Your words, not analytics.";
                out.add(c);
            }
        } catch (Exception ignored) { /* Unreadable match-analysis store contributes no candidate; canonical scenarios still offered. */ }
        return out;
    }

    private static CoachKViva.Candidate sessionPlanCandidate(KeyValueStore kv) {
        String title = kv.get("session.title", "").trim();
        String objective = kv.get("session.objective", "").trim();
        if (title.isEmpty() && objective.isEmpty()) return null;
        int blocks = 0;
        try {
            blocks = new JSONArray(kv.get("session.blocks", "[]")).length();
        } catch (Exception ignored) { /* Corrupt session.blocks: block count stays 0, title/objective candidate still offered. */ }
        CoachKViva.Candidate c = new CoachKViva.Candidate();
        c.type = CoachKViva.DecisionType.SESSION_PLAN;
        c.title = "Your session plan" + (title.isEmpty() ? "" : " · " + title);
        c.sourceText = CoachKViva.clip((objective.isEmpty() ? "" : "Objective as you wrote it: “" + objective + "” ")
                + (blocks > 0 ? "The plan has " + blocks + " timed block" + (blocks == 1 ? "" : "s") + "." : ""));
        c.provenance = "From the session builder's current plan. Defend the choices in it, not the typing.";
        return c;
    }

    /**
     * Canonical scenarios, always available and always labelled hypothetical.
     * Authored for this lane; they describe no real match and no real player.
     */
    static List<CoachKViva.Candidate> canonicalCandidates() {
        List<CoachKViva.Candidate> out = new ArrayList<>();
        out.add(canonical("Canonical scenario — press or protect the lead (hypothetical)",
                "Hypothetical: your team leads 1–0 with 20 minutes left. The opponent has just "
                + "brought on a second striker and is playing direct into the channels. Your "
                + "midfield three is tiring and your bench has a fresh holding midfielder and a "
                + "fresh winger. Decide: press higher to kill the game, or drop into a compact "
                + "block and protect the box?"));
        out.add(canonical("Canonical scenario — build up against the press (hypothetical)",
                "Hypothetical: the opponent presses your build-up man-to-man and your goalkeeper "
                + "is being forced long. Your centre-backs are comfortable on the ball, your "
                + "full-backs are not, and your striker wins most first contacts but the second "
                + "balls are being lost. Decide how you build up for the next 15 minutes."));
        out.add(canonical("Canonical scenario — session design under constraint (hypothetical)",
                "Hypothetical: you have 14 players, half a pitch and 60 minutes, two days before "
                + "a match. The team conceded twice last week from cutbacks after losing the ball "
                + "in midfield. Decide what the session trains, how it is organised, and what you "
                + "deliberately leave out."));
        return out;
    }

    private static CoachKViva.Candidate canonical(String title, String text) {
        CoachKViva.Candidate c = new CoachKViva.Candidate();
        c.type = CoachKViva.DecisionType.CANONICAL;
        c.title = title;
        c.sourceText = text;
        c.provenance = "Canonical scenario written by Trequo for practice. Hypothetical — "
                + "no real match, team or player is described.";
        c.hypothetical = true;
        return c;
    }
}
