package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cross-track collections (Lane C, 12 Dec 2026): the pure parse of the curriculum
 * asset's top-level {@code collections} array (content/collections.json via the
 * exporter on PR #58 — today exactly one collection, "Data & Video", 22 lessons).
 *
 * <p>A collection is a VIEW, never a renumbering: every member keeps its home
 * track and its place in that track's unlock order. This class only reads the
 * sidecar shape — id, title, member lesson ids in authored order, and the
 * optional worked-match title. Membership evidence ({@code note}) and tool file
 * paths ({@code tools[]}) are editor provenance, not learner copy, and are not
 * read here. Malformed entries are skipped, JSON nulls never become the literal
 * string "null", and an absent array parses to an empty list so the Learn page
 * renders exactly as before (the asset on main carries no collections yet; the
 * card lights up when PR #58's regenerated asset merges).
 */
final class CollectionsModel {

    /** One collection: a named view over lessons that keep their home tracks. */
    static final class Collection {
        final String id;
        final String title;
        /** Member lesson ids in authored order (unmodifiable). */
        final List<String> lessonIds;
        /** Worked-match title from the sidecar, or "" when none is recorded. */
        final String workedMatchTitle;

        Collection(String id, String title, List<String> lessonIds, String workedMatchTitle) {
            this.id = id == null ? "" : id;
            this.title = title == null ? "" : title;
            this.lessonIds = lessonIds == null
                    ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(lessonIds));
            this.workedMatchTitle = workedMatchTitle == null ? "" : workedMatchTitle;
        }
    }

    private CollectionsModel() {
    }

    /** Every well-formed collection in the array; empty for null/absent/malformed input. */
    static List<Collection> parse(JSONArray raw) {
        List<Collection> out = new ArrayList<>();
        if (raw == null) return out;
        for (int i = 0; i < raw.length(); i++) {
            JSONObject entry = raw.optJSONObject(i);
            if (entry == null) continue;
            String id = str(entry, "id");
            String title = str(entry, "title");
            JSONArray lessons = entry.isNull("lessons") ? null : entry.optJSONArray("lessons");
            if (id.isEmpty() || title.isEmpty() || lessons == null) continue;
            List<String> ids = new ArrayList<>();
            for (int j = 0; j < lessons.length(); j++) {
                if (lessons.isNull(j)) continue;
                String lessonId = lessons.optString(j, "").trim();
                if (!lessonId.isEmpty() && !ids.contains(lessonId)) ids.add(lessonId);
            }
            if (ids.isEmpty()) continue;
            JSONObject worked = entry.isNull("workedMatch") ? null : entry.optJSONObject("workedMatch");
            out.add(new Collection(id, title, ids, worked == null ? "" : str(worked, "title")));
        }
        return Collections.unmodifiableList(out);
    }

    /** JSON-null-safe string read: a JSON null is "", never the literal "null". */
    private static String str(JSONObject object, String key) {
        if (object == null || object.isNull(key)) return "";
        return object.optString(key, "").trim();
    }
}
