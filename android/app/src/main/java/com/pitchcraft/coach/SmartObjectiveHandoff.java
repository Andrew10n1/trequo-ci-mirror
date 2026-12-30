package com.pitchcraft.coach;

/* Analyse → Create handoff (2026-11-29). Reads ONLY the coach's own stored
   match-analysis note for the "Weaknesses" area and offers it as the Session
   Designer's problem, so a session does not have to be retyped. It never labels
   the note as a diagnosis, weakness score or coaching outcome: the app did not
   generate it. No new key is written. */

import org.json.JSONArray;
import org.json.JSONObject;

final class SmartObjectiveHandoff {

    static final String AREA_ID = "weaknesses";
    static final String AREA_LABEL = "Weaknesses";
    static final String SOURCE = "FROM YOUR MATCH ANALYSIS";
    private static final int MAX_CHARS = 400;

    static final class Objective {
        final String text;
        final String source;
        final String areaLabel;
        Objective(String text, String source, String areaLabel) {
            this.text = text; this.source = source; this.areaLabel = areaLabel;
        }
    }

    static Objective fromAnalysis(KeyValueStore store) {
        if (store == null) return null;
        try {
            JSONObject root = new JSONObject(store.get(MatchAnalysisNotes.KEY, "{}"));
            JSONArray sets = root.optJSONArray("sets");
            if (sets == null) return null;
            // newest saved set first, matching MatchAnalysisNotes' own ordering
            for (int i = sets.length() - 1; i >= 0; i--) {
                JSONObject set = sets.optJSONObject(i);
                if (set == null) continue;
                JSONObject areas = set.optJSONObject("areas");
                if (areas == null) continue;
                String note = areas.optString(AREA_ID, "").trim();
                if (note.isEmpty()) continue;
                if (note.length() > MAX_CHARS) note = note.substring(0, MAX_CHARS);
                return new Objective(note, SOURCE, AREA_LABEL);
            }
        } catch (Exception ignored) {
            // unreadable or foreign data is not a source; the handoff is simply absent
        }
        return null;
    }

    private SmartObjectiveHandoff() {}
}
