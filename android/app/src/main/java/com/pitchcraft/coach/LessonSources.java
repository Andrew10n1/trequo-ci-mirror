package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Which sources a set of lessons really cites (from each lesson's sourceReferences), so a track or chapter never implies one book. */
final class LessonSources {
    private LessonSources() { }

    /** Author key: the surname of the first named author, or the work title when the citation has no author part. */
    static String keyOf(String citation) {
        String head = citation == null ? "" : citation.trim();
        int cut = head.length();
        for (char ch : new char[]{',', ':', '(', ';', '\u00B7'}) { int i = head.indexOf(ch); if (i > 0 && i < cut) cut = i; }
        head = head.substring(0, cut).trim().replace(" and ", " & ").replace('\u201C', ' ').replace('\u201D', ' ').trim();
        if (head.isEmpty()) return "";
        String first = head.split("&")[0].trim();
        String[] words = first.split("\\s+");
        return head.contains("&") || words.length <= 3 ? words[words.length - 1] : head;
    }

    /** "Name (n)" entries by number of lessons citing them, most first. Display form is the longest author string seen. */
    static List<String> ranked(List<JSONObject> lessons) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, String> display = new LinkedHashMap<>();
        for (JSONObject lesson : lessons) {
            JSONArray refs = lesson == null ? null : lesson.optJSONArray("sourceReferences");
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (int i = 0; refs != null && i < refs.length(); i++) {
                JSONObject ref = refs.optJSONObject(i);
                if (ref == null) continue;
                String citation = ref.optString("citation", "");
                String key = keyOf(citation);
                if (key.isEmpty() || !seen.add(key)) continue;
                counts.merge(key, 1, Integer::sum);
                String shown = citation.replaceAll("[,:(;\\u00B7].*$", "").replace(" and ", " & ").trim();
                String old = display.get(key);
                if (old == null || shown.length() > old.length()) display.put(key, shown);
            }
        }
        List<String> keys = new ArrayList<>(counts.keySet());
        keys.sort((x, y) -> counts.get(y) - counts.get(x));
        List<String> out = new ArrayList<>();
        for (String k : keys) out.add(display.get(k) + " (" + counts.get(k) + ")");
        return out;
    }

    /** One line: the top sources and how many more there are; empty when no lesson carries a citation. */
    static String line(List<JSONObject> lessons, int max) {
        List<String> all = ranked(lessons);
        if (all.isEmpty()) return "";
        List<String> top = all.subList(0, Math.min(max, all.size()));
        String s = "Cited in these lessons: " + String.join("; ", top);
        if (all.size() > max) s += "; and " + (all.size() - max) + " more";
        return s + ".";
    }
}
