package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Pure Learn-hub logic (Trequo Learn lane, 2026-11-26, Instinct). No Android views, so it can be unit tested.
 * Implemented, not verified: not compiled or run.
 */
final class LearnModel {
    static final String[] STAGES = {"Foundation", "Application", "Analysis", "Mastery"};
    static final String OTHER_STAGE = "More tracks";

    private LearnModel() {
    }

    /** The track's stage when it is one of the four known stages; otherwise {@link #OTHER_STAGE}. Never guessed. */
    static String stageOf(JSONObject track) {
        String stage = track == null ? "" : track.optString("stage", "");
        for (String known : STAGES) if (known.equals(stage)) return known;
        return OTHER_STAGE;
    }

    /** Stage name to show: the translated stageLabel when the track
        metadata overlay supplied one, else the structural stage. Grouping
        always uses stageOf, so display language never reorders tracks. */
    static String stageLabelOf(JSONObject track) {
        String label = track == null ? "" : track.optString("stageLabel", "").trim();
        return label.isEmpty() ? stageOf(track) : label;
    }

    /** Tracks ordered by stage (Foundation, Application, Analysis, Mastery, then others), keeping source order inside a stage. */
    static List<JSONObject> orderByStage(JSONArray tracks) {
        List<JSONObject> out = new ArrayList<>();
        List<String> order = new ArrayList<>();
        for (String s : STAGES) order.add(s);
        order.add(OTHER_STAGE);
        for (String stage : order) {
            for (int i = 0; tracks != null && i < tracks.length(); i++) {
                JSONObject track = tracks.optJSONObject(i);
                if (track != null && stage.equals(stageOf(track))) out.add(track);
            }
        }
        return out;
    }

    static int countInStage(List<JSONObject> tracks, String stage) {
        int n = 0;
        for (JSONObject t : tracks) if (stage.equals(stageOf(t))) n++;
        return n;
    }

    /** "Track 01 · Name" for each prerequisite id found in tracks; ids that do not resolve are skipped. */
    static List<String> prerequisiteLabels(JSONObject track, JSONArray tracks) {
        List<String> out = new ArrayList<>();
        JSONArray ids = track == null ? null : track.optJSONArray("prerequisites");
        for (int i = 0; ids != null && i < ids.length(); i++) {
            String id = ids.optString(i);
            for (int j = 0; tracks != null && j < tracks.length(); j++) {
                JSONObject other = tracks.optJSONObject(j);
                if (other != null && id.equals(other.optString("id"))) {
                    out.add(String.format(java.util.Locale.ROOT, "Track %02d · %s", other.optInt("num"), other.optString("name")));
                    break;
                }
            }
        }
        return out;
    }

    /** Index of the first lesson in the track not yet proficient (mastery below 2), or -1 when all are. */
    static int resumeIndex(JSONObject track, ToIntFunction<String> mastery) {
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && mastery.applyAsInt(item.optString("id")) < 2) return i;
        }
        return -1;
    }

    /** Bullet list text for a JSON string array; empty string when the array is missing or empty. */
    static String bullets(JSONArray values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; values != null && i < values.length(); i++) {
            String v = values.optString(i, "").trim();
            if (v.isEmpty()) continue;
            if (sb.length() > 0) sb.append("\n\n");
            sb.append("•  ").append(v);
        }
        return sb.toString();
    }
}
