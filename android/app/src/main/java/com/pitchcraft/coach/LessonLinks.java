package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Link check for session lessons (lane L4, P2). Pure functions, reported never repaired: an ID that
 * does not resolve is listed, and nothing is invented to fill it.
 *
 * Two checks. A session's lesson IDs must exist in the curriculum. Each non-null link field
 * (lesson standard section 3) must name a known target. The standard makes those fields mission and
 * task IDs, not lesson IDs, so the caller passes the known targets for them.
 */
final class LessonLinks {
    /** Lesson standard section 3. */
    static final String[] LINK_FIELDS = {"analysisMissionId", "practiceTaskId", "transferTaskId"};

    private LessonLinks() {
    }

    /** Session lesson IDs that are not in the curriculum, in session order. Null or blank IDs are reported as "". */
    static List<String> unknownLessonIds(List<String> sessionLessonIds, Collection<String> curriculumLessonIds) {
        Set<String> known = new HashSet<>(curriculumLessonIds);
        List<String> out = new ArrayList<>();
        if (sessionLessonIds == null) return out;
        for (String id : sessionLessonIds) {
            if (id == null) out.add("");
            else if (!known.contains(id)) out.add(id);
        }
        return out;
    }

    /**
     * Lesson IDs from a content/lessons.json text: the "lessons" array, each entry's string "id", in file order.
     * Blank, missing or non-string IDs are skipped. Malformed JSON gives an empty list, so every session
     * lesson is then reported as unknown instead of passing.
     */
    static List<String> lessonIdsFromJson(String json) {
        List<String> ids = new ArrayList<>();
        if (json == null) return ids;
        JSONArray lessons;
        try {
            lessons = new JSONObject(json).optJSONArray("lessons");
        } catch (JSONException e) {
            return ids;
        }
        if (lessons == null) return ids;
        for (int i = 0; i < lessons.length(); i++) {
            JSONObject lesson = lessons.optJSONObject(i);
            if (lesson == null || !(lesson.opt("id") instanceof String)) continue;
            String id = lesson.optString("id", "");
            if (!id.trim().isEmpty()) ids.add(id);
        }
        return ids;
    }

    /** Session lesson IDs that do not appear in the lessons JSON text, in session order. */
    static List<String> unknownLessonIdsFromJson(List<String> sessionLessonIds, String lessonsJson) {
        return unknownLessonIds(sessionLessonIds, lessonIdsFromJson(lessonsJson));
    }

    /**
     * Link fields whose target is not in knownTargetIds, as "field=id". A null link means not
     * applicable and is allowed. A blank link is reported, because a blank is never a valid target.
     */
    static List<String> unresolvedLinks(Map<String, String> links, Collection<String> knownTargetIds) {
        Set<String> known = new HashSet<>(knownTargetIds);
        List<String> out = new ArrayList<>();
        if (links == null) return out;
        for (String field : LINK_FIELDS) {
            String id = links.get(field);
            if (id != null && !known.contains(id)) out.add(field + "=" + id);
        }
        return out;
    }

    /** The three link fields of a lesson JSON object, with null for absent or JSON-null fields. */
    static Map<String, String> linksOf(JSONObject lesson) {
        Map<String, String> out = new HashMap<>();
        JSONObject links = lesson == null ? null : lesson.optJSONObject("links");
        for (String field : LINK_FIELDS) {
            out.put(field, links == null || links.isNull(field) ? null : links.optString(field, null));
        }
        return out;
    }
}
