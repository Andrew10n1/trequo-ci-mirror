package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The match the coach picked in Analyse, kept so the match screen can open it (and reopen after a rotation).
 * Holds only what a search result already shows: the title, how to watch it, and which open data it has. Sources
 * come back through {@link SourceAvailability}, so an id missing from {@link MatchSourceRegister} is dropped
 * instead of trusted. Pure logic.
 */
final class AnalyseSelection {

    static final String KEY = "analyse.selection.v1";

    final String title;
    final String competition;
    final String date;
    final List<SourceAvailability> sources;
    /** Id of an imported own clip when the coach chose one, else "". */
    final String importId;

    AnalyseSelection(String title, String competition, String date, List<SourceAvailability> sources, String importId) {
        this.title = title == null ? "" : title;
        this.competition = competition == null ? "" : competition;
        this.date = date == null ? "" : date;
        this.sources = sources == null ? new ArrayList<>() : sources;
        this.importId = importId == null ? "" : importId;
    }

    static AnalyseSelection of(IndexedMatch m) {
        return new AnalyseSelection(m.title(), m.competition, m.date, m.sources(), "");
    }

    static AnalyseSelection ofImport(String importId, String name) {
        return new AnalyseSelection(name, "Your own clip", "", new ArrayList<>(), importId);
    }

    /** The tracked-path sources are the only ones that can move the board; open events are the second best. */
    boolean hasEvents() {
        for (SourceAvailability s : sources) if (s.available && s.kind == SourceAvailability.Kind.EVENTS) return true;
        return false;
    }

    /** First available event source, or null. */
    SourceAvailability eventSource() {
        for (SourceAvailability s : sources) {
            if (s.available && s.kind == SourceAvailability.Kind.EVENTS) return s;
        }
        return null;
    }

    /** On-device store id from any event source, or 0 when not imported yet. */
    long storeMatchId() {
        for (SourceAvailability s : sources) {
            if (s.onDevice()) return s.storeMatchId;
        }
        return 0;
    }

    /** Wyscout wyId when this pick is a not-yet-imported Wyscout index row. */
    String wyscoutRef() {
        for (SourceAvailability s : sources) {
            if (s.available && s.kind == SourceAvailability.Kind.EVENTS
                    && "wyscout".equals(s.sourceId) && !s.ref.trim().isEmpty()) {
                return s.ref.trim();
            }
        }
        return "";
    }

    List<SourceAvailability> links() {
        List<SourceAvailability> out = new ArrayList<>();
        for (SourceAvailability s : sources) if (s.available && s.kind == SourceAvailability.Kind.LINK) out.add(s);
        return out;
    }

    void save(KeyValueStore store) {
        try {
            JSONObject o = new JSONObject();
            o.put("title", title);
            o.put("competition", competition);
            o.put("date", date);
            o.put("import", importId);
            JSONArray arr = new JSONArray();
            for (SourceAvailability s : sources) {
                JSONObject j = new JSONObject();
                j.put("source", s.sourceId);
                j.put("kind", s.kind.name());
                j.put("available", s.available);
                j.put("ref", s.ref);
                j.put("url", s.url);
                j.put("note", s.note);
                j.put("store", s.storeMatchId);
                arr.put(j);
            }
            o.put("sources", arr);
            store.put(KEY, o.toString());
        } catch (JSONException ignored) {
            // Unreachable for plain strings; nothing is saved.
        }
    }

    /** The saved selection, or null when none is saved or the record is damaged. */
    static AnalyseSelection load(KeyValueStore store) {
        try {
            String raw = store.get(KEY, "");
            if (raw == null || raw.isEmpty()) return null;
            JSONObject o = new JSONObject(raw);
            List<SourceAvailability> list = new ArrayList<>();
            JSONArray arr = o.optJSONArray("sources");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject j = arr.optJSONObject(i);
                    if (j == null) continue;
                    try {
                        list.add(new SourceAvailability(j.optString("source"),
                                SourceAvailability.Kind.valueOf(j.optString("kind")),
                                j.optBoolean("available"), j.optString("ref"), j.optString("url"), j.optString("note"),
                                j.optLong("store", 0)));
                    } catch (IllegalArgumentException skipped) {
                        // A source no longer in the register is dropped, not trusted.
                    }
                }
            }
            String title = o.optString("title", "");
            if (title.isEmpty()) return null;
            return new AnalyseSelection(title, o.optString("competition"), o.optString("date"), list,
                    o.optString("import"));
        } catch (JSONException e) {
            return null;
        }
    }
}
