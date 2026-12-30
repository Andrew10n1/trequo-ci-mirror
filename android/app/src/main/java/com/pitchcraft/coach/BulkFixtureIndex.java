package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The shared fixtures-index file (bulk-events lane, 5 Dec 2026).
 *
 * <p>One index lists the matches one bulk source can supply, so the search step can offer
 * them without reading a whole dataset: the openplay converter writes it from
 * {@code matches.parquet} ({@code tools/openplay-import.py --list}), the IMPECT converter
 * from {@code matches_<iteration>.json} ({@code tools/impect-import.js --list}), and the
 * Wyscout shortlist ({@code assets/wyscout-shortlist.json}) is the same shape with a
 * {@code "note"} per entry. Every row becomes a {@link FixtureSearch.Fixture} with
 * {@code source} set to the bulk source, so {@code sameFixture()} cross-source matching
 * works unchanged.
 *
 * <p>Shape:
 * <pre>
 * {"source": "openplay", "dataset_release": "openplay data-v0.1.0",
 *  "fetched_at": "2026-12-05T10:30:00Z",
 *  "fixtures": [{"source_fixture_id": "956886", "home_team": "Barcelona",
 *  "away_team": "Sevilla", "competition": "UEFA Super Cup", "season": "2015/16",
 *  "stage": "", "date": "2015-08-11", "home_score": 5, "away_score": 4,
 *  "finished": true, "note": ""}]}
 * </pre>
 * Unknown fields are ignored; missing fields read as empty (a shape drift degrades to
 * fewer results, never a crash). This parser never throws.
 */
final class BulkFixtureIndex {

    private BulkFixtureIndex() {
    }

    /** Parses one fixtures-index file. Never null, never throws. */
    static List<FixtureSearch.Fixture> parse(String json) {
        List<FixtureSearch.Fixture> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(json);
            String source = root.optString("source", "");
            JSONArray arr = root.optJSONArray("fixtures");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                FixtureSearch.Fixture f = parseRow(o, source);
                if (f != null) out.add(f);
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    /** One index row. Null when the row has no usable identity (no id, no teams, no date). */
    static FixtureSearch.Fixture parseRow(JSONObject o, String defaultSource) {
        if (o == null) return null;
        String id = o.optString("source_fixture_id", "");
        String home = o.optString("home_team", "");
        String away = o.optString("away_team", "");
        String date = o.optString("date", "");
        if (id.isEmpty() || home.isEmpty() || away.isEmpty() || date.isEmpty()) return null;
        FixtureSearch.Fixture f = new FixtureSearch.Fixture();
        f.source = o.optString("source", defaultSource);
        f.sourceFixtureId = id;
        f.homeTeam = home;
        f.awayTeam = away;
        f.competition = o.optString("competition", "");
        f.season = o.optString("season", "");
        f.stage = o.optString("stage", "");
        f.date = date;
        if (o.has("home_score") && !o.isNull("home_score")) f.homeScore = o.optInt("home_score");
        if (o.has("away_score") && !o.isNull("away_score")) f.awayScore = o.optInt("away_score");
        f.finished = o.optBoolean("finished", f.homeScore != null && f.awayScore != null);
        f.venue = o.optString("venue", "");
        return f;
    }

    /** The optional per-row note (Wyscout shortlist "why this match"); "" when absent. */
    static String noteOf(JSONObject o) {
        return o == null ? "" : o.optString("note", "");
    }
}
