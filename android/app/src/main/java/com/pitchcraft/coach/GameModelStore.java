package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * THE game-model store (F-16 solved, 22 Dec 2026). One canonical JSON
 * document under {@code model.canonical.v1} (version 2) holding every
 * principle area, the GameLab simulator model (raw, its own format),
 * board snapshots and principle links. The three legacy stores
 * ({@code model.*} area keys, {@code gamelab.model},
 * {@code model.boardSnapshots} / {@code model.links}) are migrated into
 * it on first open and then removed, so there is exactly one place to
 * read or write and nothing can drift invisibly.
 *
 * <p>Migration is no-loss: legacy values win over the old write-only
 * version-1 index (which only ever mirrored them); a corrupt canonical
 * blob is stashed under {@code model.canonical.corrupt} before anything
 * replaces it; corrupt legacy snapshot/link arrays are kept raw inside
 * the canonical document instead of being dropped. {@link #peek} reads
 * canonical-or-legacy without writing, for evidence/summary paths that
 * must stay read-only.
 */
final class GameModelStore {
    static final String KEY = "model.canonical.v1";
    static final String CORRUPT_KEY = "model.canonical.corrupt";
    static final String LEGACY_GAMELAB = "gamelab.model";
    static final String LEGACY_SNAPSHOTS = "model.boardSnapshots";
    static final String LEGACY_LINKS = "model.links";

    private final KeyValueStore kv;
    private final boolean writable;
    private JSONObject doc;

    private GameModelStore(KeyValueStore kv, boolean writable) {
        this.kv = kv;
        this.writable = writable;
        this.doc = load();
    }

    /** Open and migrate legacy stores into the canonical document. */
    static GameModelStore open(KeyValueStore kv) {
        GameModelStore s = new GameModelStore(kv, true);
        s.migrate();
        return s;
    }

    static GameModelStore open(PitchCraftStore store) {
        return open(new StoreKeyValue(store));
    }

    /** Read canonical-or-legacy; never writes, never removes. */
    static GameModelStore peek(KeyValueStore kv) {
        return new GameModelStore(kv, false);
    }

    static GameModelStore peek(PitchCraftStore store) {
        return peek(new StoreKeyValue(store));
    }

    private JSONObject load() {
        String raw = kv.get(KEY, "");
        JSONObject parsed = parse(raw);
        if (parsed != null && parsed.optInt("version", 0) == 2) return parsed;
        // Version-1 index (areas keyed by label) or nothing/corrupt:
        // synthesise from the legacy stores, which were authoritative.
        JSONObject built = synthesiseFromLegacy(parsed);
        if (writable && raw != null && !raw.trim().isEmpty()
                && parsed == null && kv.get(CORRUPT_KEY, "").isEmpty()) {
            kv.put(CORRUPT_KEY, raw); // never silently overwrite a corrupt blob
        }
        return built;
    }

    private JSONObject synthesiseFromLegacy(JSONObject v1Index) {
        JSONObject out = new JSONObject();
        try {
            out.put("version", 2);
            JSONObject areas = new JSONObject();
            JSONObject indexAreas = v1Index == null ? null : v1Index.optJSONObject("areas");
            for (GameModelRules.Area area : GameModelRules.AREAS) {
                String text = kv.get(area.key, "");
                if ((text == null || text.isEmpty()) && indexAreas != null) {
                    text = indexAreas.optString(area.label, "");
                }
                if (text != null && !text.isEmpty()) areas.put(area.id, text);
            }
            out.put("areas", areas);
            out.put("gamelab", kv.get(LEGACY_GAMELAB, ""));
            putArrayOrRaw(out, "snapshots", kv.get(LEGACY_SNAPSHOTS, ""));
            putArrayOrRaw(out, "links", kv.get(LEGACY_LINKS, ""));
        } catch (Exception ignored) {
            // Plain values; a partial document beats a crash on open.
        }
        return out;
    }

    private static void putArrayOrRaw(JSONObject out, String field, String raw) throws Exception {
        if (raw == null || raw.trim().isEmpty()) {
            out.put(field, new JSONArray());
            return;
        }
        try {
            out.put(field, new JSONArray(raw));
        } catch (Exception corrupt) {
            out.put(field, new JSONArray());
            out.put(field + "Raw", raw); // kept, not dropped
        }
    }

    private void migrate() {
        if (!writable) return;
        String raw = kv.get(KEY, "");
        JSONObject parsed = parse(raw);
        boolean alreadyCanonical = parsed != null && parsed.optInt("version", 0) == 2;
        if (!alreadyCanonical) {
            kv.put(KEY, doc.toString());
            // Verify the canonical copy reads back before removing legacy.
            JSONObject back = parse(kv.get(KEY, ""));
            if (back == null || back.optInt("version", 0) != 2) return;
        }
        for (GameModelRules.Area area : GameModelRules.AREAS) kv.remove(area.key);
        kv.remove(LEGACY_GAMELAB);
        kv.remove(LEGACY_SNAPSHOTS);
        kv.remove(LEGACY_LINKS);
    }

    private void save() {
        if (writable) kv.put(KEY, doc.toString());
    }

    private static JSONObject parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return new JSONObject(raw);
        } catch (Exception e) {
            return null;
        }
    }

    // ---- areas ----
    String areaText(String areaId) {
        JSONObject areas = doc.optJSONObject("areas");
        return areas == null ? "" : areas.optString(areaId, "");
    }

    /** Accepts an area id or a legacy key ({@code model.build}). */
    String areaTextByKey(String legacyKey) {
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            if (area.key.equals(legacyKey) || area.id.equals(legacyKey)) {
                return areaText(area.id);
            }
        }
        return "";
    }

    void putArea(String areaId, String text) {
        try {
            JSONObject areas = doc.optJSONObject("areas");
            if (areas == null) {
                areas = new JSONObject();
                doc.put("areas", areas);
            }
            if (text == null || text.isEmpty()) areas.remove(areaId);
            else areas.put(areaId, text);
        } catch (Exception ignored) {
            // Plain string put; ignore keeps the in-memory doc usable.
        }
        save();
    }

    Map<String, String> areaTexts() {
        Map<String, String> out = new LinkedHashMap<>();
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            out.put(area.id, areaText(area.id));
        }
        return out;
    }

    List<String[]> labelledAreas() {
        List<String[]> out = new ArrayList<>();
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            out.add(new String[]{area.label, areaText(area.id)});
        }
        return out;
    }

    // ---- gamelab simulator model (raw, its own format) ----
    String gameLabRaw() {
        return doc.optString("gamelab", "");
    }

    void putGameLabRaw(String raw) {
        try {
            doc.put("gamelab", raw == null ? "" : raw);
        } catch (Exception ignored) {
            // Plain string put.
        }
        save();
    }

    // ---- snapshots / links ----
    JSONArray snapshots() {
        JSONArray a = doc.optJSONArray("snapshots");
        return a == null ? new JSONArray() : a;
    }

    void putSnapshots(JSONArray snapshots) {
        try {
            doc.put("snapshots", snapshots == null ? new JSONArray() : snapshots);
            doc.remove("snapshotsRaw");
        } catch (Exception ignored) {
            // JSONArray put.
        }
        save();
    }

    JSONArray links() {
        JSONArray a = doc.optJSONArray("links");
        return a == null ? new JSONArray() : a;
    }

    void putLinks(JSONArray links) {
        try {
            doc.put("links", links == null ? new JSONArray() : links);
            doc.remove("linksRaw");
        } catch (Exception ignored) {
            // JSONArray put.
        }
        save();
    }

    String unified(boolean german) {
        return CoachingHandoffs.unifiedGameModel(
                labelledAreas(), gameLabRaw(), snapshots().length(), german);
    }
}
