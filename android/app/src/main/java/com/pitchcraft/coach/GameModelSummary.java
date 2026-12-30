package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Read-only summary of the saved Game Model for other screens (Profile, Coach context). Pure Java plus org.json.
 * It reads the existing keys only and writes nothing. There are NO save timestamps for the principle text: the text keys
 * hold plain strings. The only dates are on saved board scenarios (model.boardSnapshots[].date, millis, may be missing on
 * old entries, reported here as 0 = unknown). Counts are line counts and link counts, not quality. Implemented, not compiled or run.
 */
final class GameModelSummary {
    static final class AreaSummary {
        final String id;
        final String label;
        final boolean core;
        int lines;
        String state = "empty";
        /** Lines of this area plus its sub-areas (same as lines for sub-areas). Counts only. */
        int treeLines;
        String treeState = "empty";
        int treeLinks;
        int treeOrphans;
        int principlesLinked;
        int orphans;
        int lessonLinks;
        int drillLinks;
        int scenarioLinks;

        AreaSummary(String id, String label, boolean core) {
            this.id = id;
            this.label = label;
            this.core = core;
        }
    }

    final List<AreaSummary> areas = new ArrayList<>();
    int totalLines;
    int areasWithText;
    int coreAreasWithText;
    int principlesLinked;
    int orphans;
    int scenarios;
    /** Newest scenario date in millis, or 0 when no scenario carries one. Not a save time for the principles. */
    long newestScenarioMillis;

    private GameModelSummary() {
    }

    /** get returns the stored string for a key, or "" / null when missing (for example key -> store.get(key, "")). */
    static GameModelSummary read(Function<String, String> get) {
        // F-16: canonical document first; legacy keys only as fallback
        // for pre-migration backups / pure-map tests.
        GameModelStore model = GameModelStore.peek(new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = get.apply(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) { }
        });
        GameModelSummary s = new GameModelSummary();
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            AreaSummary a = new AreaSummary(area.id, area.label, area.core);
            String text = model.areaText(area.id);
            a.lines = GameModelRules.lineCount(text);
            a.state = GameModelRules.state(text);
            s.totalLines += a.lines;
            s.areas.add(a);
        }
        // top-level areas count once, with their sub-areas rolled in
        for (GameModelSummary.AreaSummary a : s.areas) {
            GameModelRules.Area def = GameModelRules.find(a.id);
            a.treeLines = a.lines;
            for (GameModelRules.Area child : GameModelRules.children(a.id)) {
                AreaSummary cs = find(s, child.id);
                if (cs != null) a.treeLines += cs.lines;
            }
            a.treeState = a.treeLines == 0 ? "empty" : a.treeLines == 1 ? "started" : "developed";
            if (def != null && def.parent == null && a.treeLines > 0) {
                s.areasWithText++;
                if (def.core) s.coreAreasWithText++;
            }
        }
        List<GameModelLinks.Record> links = GameModelLinks.fromJson(model.links());
        for (GameModelLinks.Record r : links) {
            AreaSummary a = find(s, r.area);
            if (a == null) continue;
            if (r.orphan) {
                a.orphans++;
                s.orphans++;
                continue;
            }
            if (!r.refs.isEmpty()) {
                a.principlesLinked++;
                s.principlesLinked++;
            }
            for (String ref : r.refs) {
                if (ref.startsWith("lesson:")) a.lessonLinks++;
                else if (ref.startsWith("drill:")) a.drillLinks++;
                else if (ref.startsWith("scenario:")) a.scenarioLinks++;
            }
        }
        for (AreaSummary a : s.areas) {
            a.treeLinks = a.lessonLinks + a.drillLinks + a.scenarioLinks;
            a.treeOrphans = a.orphans;
            for (GameModelRules.Area child : GameModelRules.children(a.id)) {
                AreaSummary cs = find(s, child.id);
                if (cs == null) continue;
                a.treeLinks += cs.lessonLinks + cs.drillLinks + cs.scenarioLinks;
                a.treeOrphans += cs.orphans;
            }
        }
        JSONArray snaps = model.snapshots();
        s.scenarios = snaps.length();
        for (int i = 0; i < snaps.length(); i++) {
            JSONObject o = snaps.optJSONObject(i);
            if (o != null) s.newestScenarioMillis = Math.max(s.newestScenarioMillis, o.optLong("date", 0L));
        }
        return s;
    }

    static AreaSummary find(GameModelSummary s, String id) {
        for (AreaSummary a : s.areas) if (a.id.equals(id)) return a;
        return null;
    }

    private static JSONArray parseArray(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new JSONArray();
        try {
            return new JSONArray(raw);
        } catch (JSONException e) {
            return new JSONArray();
        }
    }
}
