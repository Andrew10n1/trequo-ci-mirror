package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses the canonical bulk-normalized match file ("bulk-normalized.v1") into a
 * {@link StatsBombStore.Match} (bulk-events lane, 5 Dec 2026; format spec in
 * docs/bulk-events-format.md).
 *
 * <p>Shape: the file is written by the per-source converters
 * ({@code tools/openplay-import.py}, {@code tools/impect-import.js}) from the source's raw
 * per-match data. It carries the match meta, the events, and the provenance
 * (source / dataset_release / fetched_at / licence / attribution). Coordinates in the file
 * are in the SOURCE frame, named by the file's {@code "coords"} field — this parser maps
 * them to the canonical 120 x 80 frame with the {@link PitchNormalizer} primitives, once,
 * on import (RECORD §4 rule 1). A file whose frame is unknown is refused, never guessed.
 *
 * <p>This parser never touches the network and never throws: bad input returns null, like
 * {@link StatsBombStore#parseMatch(String)}. Event types and outcomes arrive already in the
 * canonical vocabulary — the converters own the source-to-canonical type mapping (they are
 * the only place that reads the source's raw schema), so this file stays small and the two
 * sides can be tested independently: converter tests pin the mapping, parser tests pin the
 * frame mapping and the Match construction.
 */
final class BulkMatchParser {

    /** The only format this parser accepts. Anything else is refused, not reinterpreted. */
    static final String FORMAT = "bulk-normalized.v1";

    /** openplay: 0–100 both axes, every team attacks toward x=100, y=0 is the attacker's
     * RIGHT touchline (verified by the full-back test, docs/bulk-events-format.md §3). */
    static final String COORDS_OPENPLAY = "openplay-0-100";
    /** IMPECT: metres from the centre spot, adjCoordinates (attacking frame), x in
     * [-52.5, 52.5], y in [-34, 34], y=0 is the centre line, +y is the attacker's RIGHT
     * (verified by the full-back test, docs/bulk-events-format.md §3). */
    static final String COORDS_IMPECT = "impect-metres-centre";

    private BulkMatchParser() {
    }

    /**
     * Maps one source-frame point to the canonical 120 x 80 attacking frame. Returns NaN
     * coordinates when the frame is unknown or a coordinate is missing — the caller drops
     * the location, never invents one (RECORD §4 rule 5).
     *
     * <ul>
     *   <li>openplay 0–100: {@code x120 = x * 1.2}, {@code y120 = (100 - y) * 0.8} — the y
     *       flip is real: in the openplay frame the left-back sits at HIGH y (Jordi Alba's
     *       side is y ~86, Dani Alves' y ~17, Sevilla–Barcelona 2015), while the canonical
     *       frame puts the left-back at LOW y (StatsBomb 8658: Strinic y 8.0, Pavard y 70.1).
     *       See docs/bulk-events-format.md §3 for the full-back evidence table.</li>
     *   <li>IMPECT metres from the centre spot: {@code x120 = (adjX + 52.5) * 120/105},
     *       {@code y120 = (34 - adjY) * 80/68} — the y flip is real: in adjCoordinates the
     *       left-back sits at HIGH y (Davies +24.2, Mazraoui -23.5, Werder–Bayern 2023).</li>
     * </ul>
     */
    static double[] mapPoint(String coordsFrame, Double x, Double y) {
        if (x == null || y == null) return new double[]{Double.NaN, Double.NaN};
        if (COORDS_OPENPLAY.equals(coordsFrame)) {
            return new double[]{
                    PitchNormalizer.clamp(x.doubleValue() * 120.0 / 100.0, 120.0),
                    PitchNormalizer.clamp((100.0 - y.doubleValue()) * 80.0 / 100.0, 80.0)};
        }
        if (COORDS_IMPECT.equals(coordsFrame)) {
            return new double[]{
                    PitchNormalizer.clamp((x.doubleValue() + 52.5) * 120.0 / 105.0, 120.0),
                    PitchNormalizer.clamp((34.0 - y.doubleValue()) * 80.0 / 68.0, 80.0)};
        }
        return new double[]{Double.NaN, Double.NaN};
    }

    /** Parses one normalized match file. Null when it is not one (bad JSON, wrong format). */
    static StatsBombStore.Match parseNormalized(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            return parseNormalizedObject(new JSONObject(json));
        } catch (Exception e) {
            return null;
        }
    }

    static StatsBombStore.Match parseNormalizedObject(JSONObject root) {
        if (root == null) return null;
        if (!FORMAT.equals(root.optString("format", ""))) return null;
        String source = root.optString("source", "");
        String coords = root.optString("coords", "");
        if (source.isEmpty() || coords.isEmpty()) return null;
        // The frame must be one this parser knows; an unknown frame is refused, never guessed.
        if (!COORDS_OPENPLAY.equals(coords) && !COORDS_IMPECT.equals(coords)) return null;

        JSONObject meta = root.optJSONObject("match");
        if (meta == null) return null;
        StatsBombStore.Match m = new StatsBombStore.Match();
        long nativeId = meta.optLong("id", 0);
        if (nativeId == 0) return null;
        try {
            // Namespaced store key (BulkEventSources): a source-native id must never
            // collide with a StatsBomb id in StatsBombStore.save.
            m.id = BulkEventSources.namespacedMatchId(source, nativeId);
        } catch (IllegalArgumentException e) {
            return null;
        }
        m.date = meta.optString("date", "");
        m.competition = meta.optString("competition", "");
        m.season = meta.optString("season", "");
        m.stage = meta.optString("stage", "");
        m.homeTeam = meta.optString("home_team", "");
        m.awayTeam = meta.optString("away_team", "");
        if (meta.has("home_score")) m.homeScore = meta.optInt("home_score");
        if (meta.has("away_score")) m.awayScore = meta.optInt("away_score");
        m.sample = false;
        m.totalEvents = root.optInt("total_events", 0);
        m.refreshedAtMs = parseFetchedAtMs(root.optString("fetched_at", ""));

        JSONArray arr = root.optJSONArray("events");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                if (m.events.size() >= StatsBombStore.MAX_EVENTS_PER_MATCH) {
                    m.truncated = true;
                    break;
                }
                JSONObject raw = arr.optJSONObject(i);
                if (raw == null) continue;
                StatsBombStore.Event e = parseEvent(raw, coords);
                if (e != null) m.events.add(e);
            }
        }
        if (m.totalEvents == 0) m.totalEvents = m.events.size();
        return m;
    }

    /**
     * One normalized event. The converters already emit the canonical type/outcome
     * vocabulary; this method only maps the coordinates and copies the fields. Null for a
     * missing type. A location-less event is kept (timeline only), never placed at (0, 0).
     */
    static StatsBombStore.Event parseEvent(JSONObject raw, String coords) {
        if (raw == null) return null;
        String type = raw.optString("type", "");
        if (type.isEmpty()) return null;
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.id = raw.optString("id", "");
        e.index = raw.has("index") ? raw.optInt("index", -1) : -1;
        e.period = raw.optInt("period", 0);
        e.minute = raw.optInt("minute", 0);
        e.second = raw.optInt("second", 0);
        e.timestamp = raw.optString("timestamp", "");
        e.type = type;
        e.team = raw.optString("team", "");
        e.player = raw.optString("player", "");
        e.recipient = raw.optString("recipient", "");
        e.position = raw.optString("position", "");
        e.playPattern = raw.optString("playPattern", "");
        double[] start = mapPoint(coords, num(raw.opt("x")), num(raw.opt("y")));
        double[] end = mapPoint(coords, num(raw.opt("endX")), num(raw.opt("endY")));
        e.x = Double.isNaN(start[0]) ? null : start[0];
        e.y = Double.isNaN(start[1]) ? null : start[1];
        e.endX = Double.isNaN(end[0]) ? null : end[0];
        e.endY = Double.isNaN(end[1]) ? null : end[1];
        e.outcome = raw.optString("outcome", "");
        e.xg = num(raw.opt("xg"));
        e.bodyPart = raw.optString("bodyPart", "");
        return e;
    }

    /** "packing" (IMPECT bypassed opponents) per event, by event id; empty when absent. */
    static List<BulkEventSources.PackingValue> packingOf(JSONObject root) {
        List<BulkEventSources.PackingValue> out = new ArrayList<>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("events");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject raw = arr.optJSONObject(i);
            if (raw == null || !raw.has("packing")) continue;
            Double packing = num(raw.opt("packing"));
            if (packing == null) continue;
            out.add(new BulkEventSources.PackingValue(raw.optString("id", ""), packing.doubleValue()));
        }
        return out;
    }

    /** "xt" (IMPECT pxT.team) per event, by event id; empty when absent. */
    static java.util.Map<String, Double> xtOf(JSONObject root) {
        java.util.Map<String, Double> out = new java.util.HashMap<>();
        if (root == null) return out;
        JSONArray arr = root.optJSONArray("events");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject raw = arr.optJSONObject(i);
            if (raw == null || !raw.has("xt")) continue;
            Double xt = num(raw.opt("xt"));
            if (xt != null) out.put(raw.optString("id", ""), xt);
        }
        return out;
    }

    static Double num(Object v) {
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            return Double.isFinite(d) ? d : null;
        }
        return null;
    }

    /**
     * Parses the file's fetched_at (ISO-8601, e.g. "2026-12-05T10:30:00Z") to epoch ms for
     * {@code refreshedAtMs}. Unparseable or absent stays 0 ("never refreshed"), never throws.
     */
    static long parseFetchedAtMs(String iso) {
        if (iso == null || iso.trim().isEmpty()) return 0;
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(
                    "yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.ROOT);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            java.util.Date d = f.parse(iso.trim());
            return d == null ? 0 : d.getTime();
        } catch (Exception e) {
            return 0;
        }
    }

}
