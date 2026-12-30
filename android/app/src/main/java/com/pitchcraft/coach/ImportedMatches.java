package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The record of every imported match (match search-and-import, 5 Dec 2026; see
 * docs/match-search/search-design-2026-12-05.md and RECORD-2026-12-05.md §5).
 *
 * <p>Stored under {@code study.imported.matches.v1} in the same {@link KeyValueStore} as the
 * StatsBomb store. One record per import: which source, which match, when, how old the
 * snapshot was, what the data covers, and whether it is video-only. The picker reads this
 * to show the IMPORTED section; the event data itself lives in {@link StatsBombStore}
 * (or, for video-only entries, nowhere — the video id is the record).
 *
 * <p>Fail-soft by design: a corrupt blob reads as no records (never a crash), and
 * {@link #save} refuses to write on a corrupt blob so it cannot silently drop records —
 * the same rule as {@code StatsBombStore.save}.
 *
 * <p>Pure Java on purpose: no Android classes, covered by a plain JUnit test with no
 * Robolectric runner.
 */
final class ImportedMatches {
    static final String KEY = "study.imported.matches.v1";
    static final int MAX_RECORDS = 50;

    static final class Record {
        /** "statsbomb" / "11footy" / "openplay" / ... — see {@link MatchDataSources}. */
        String sourceId = "";
        /** The source's own match key (StatsBomb match id, 11footy match id, ...). */
        String sourceMatchId = "";
        /** The StatsBombStore id, or 0 for a video-only entry. */
        long storeMatchId;
        String homeTeam = "";
        String awayTeam = "";
        String date = "";
        String competition = "";
        String season = "";
        /** Epoch ms the import happened. */
        long importedAtMs;
        /** Snapshot age label, e.g. "Dataset from 2026-11-10"; "" when the source is live. */
        String snapshotLabel = "";
        /** Licence line shown with the import (see the per-source licence constants). */
        String licence = "";
        /** Plain-words coverage note, e.g. ElevenFooty.ImportResult.COVERAGE_NOTE. */
        String coverageNote = "";
        /** True when the shot-goal count did not match the match score (11footy rule). */
        boolean scoreMismatch;
        /** True when there is no event data — a video-only entry. */
        boolean videoOnly;
        /** The paired YouTube video id, "" when none. */
        String youtubeId = "";

        String title() {
            return homeTeam + " v " + awayTeam;
        }

        String label() {
            String comp = competition.isEmpty() ? "" : " · " + competition
                    + (season.isEmpty() ? "" : " " + season);
            String kind = videoOnly ? " · video only" : " · imported";
            return title() + (date.isEmpty() ? "" : " · " + date) + comp + kind;
        }
    }

    private final KeyValueStore store;

    ImportedMatches(KeyValueStore store) {
        this.store = store;
    }

    List<Record> all() {
        List<Record> parsed = parseStrict(store.get(KEY, ""));
        return parsed == null ? new ArrayList<>() : parsed;
    }

    Record byStoreId(long storeMatchId) {
        for (Record r : all()) if (r.storeMatchId == storeMatchId) return r;
        return null;
    }

    Record bySource(String sourceId, String sourceMatchId) {
        for (Record r : all()) {
            if (r.sourceId.equals(sourceId) && r.sourceMatchId.equals(sourceMatchId)) return r;
        }
        return null;
    }

    /**
     * Adds or replaces the record for the same (source, match). Returns false (and writes
     * nothing) when the stored blob is corrupt — see the class Javadoc.
     */
    boolean save(Record record) {
        if (record == null || record.sourceId.isEmpty() || record.sourceMatchId.isEmpty()) return false;
        List<Record> records = parseStrict(store.get(KEY, ""));
        if (records == null) return false;
        boolean exists = false;
        for (int i = 0; i < records.size(); i++) {
            Record r = records.get(i);
            if (r.sourceId.equals(record.sourceId) && r.sourceMatchId.equals(record.sourceMatchId)) {
                records.set(i, record);
                exists = true;
            }
        }
        if (!exists) records.add(0, record);
        while (records.size() > MAX_RECORDS) records.remove(records.size() - 1);
        try {
            JSONArray arr = new JSONArray();
            for (Record r : records) arr.put(toJson(r));
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("records", arr);
            store.put(KEY, root.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Removes the record for one (source, match). False when nothing was stored or corrupt. */
    boolean remove(String sourceId, String sourceMatchId) {
        List<Record> records = parseStrict(store.get(KEY, ""));
        if (records == null) return false;
        boolean removed = false;
        for (int i = records.size() - 1; i >= 0; i--) {
            Record r = records.get(i);
            if (r.sourceId.equals(sourceId) && r.sourceMatchId.equals(sourceMatchId)) {
                records.remove(i);
                removed = true;
            }
        }
        if (!removed) return false;
        try {
            JSONArray arr = new JSONArray();
            for (Record r : records) arr.put(toJson(r));
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("records", arr);
            store.put(KEY, root.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static JSONObject toJson(Record r) throws org.json.JSONException {
        JSONObject o = new JSONObject();
        o.put("source_id", r.sourceId);
        o.put("source_match_id", r.sourceMatchId);
        o.put("store_match_id", r.storeMatchId);
        o.put("home_team", r.homeTeam);
        o.put("away_team", r.awayTeam);
        o.put("date", r.date);
        o.put("competition", r.competition);
        o.put("season", r.season);
        o.put("imported_at_ms", r.importedAtMs);
        o.put("snapshot_label", r.snapshotLabel);
        o.put("licence", r.licence);
        o.put("coverage_note", r.coverageNote);
        o.put("score_mismatch", r.scoreMismatch);
        o.put("video_only", r.videoOnly);
        o.put("youtube_id", r.youtubeId);
        return o;
    }

    /** Strict read: null when the blob is non-blank but unparseable or the wrong shape. */
    static List<Record> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            if (!root.has("records")) return null;
            JSONArray arr = root.optJSONArray("records");
            if (arr == null) return null;
            List<Record> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Record r = new Record();
                r.sourceId = o.optString("source_id", "");
                r.sourceMatchId = o.optString("source_match_id", "");
                r.storeMatchId = o.optLong("store_match_id", 0);
                r.homeTeam = o.optString("home_team", "");
                r.awayTeam = o.optString("away_team", "");
                r.date = o.optString("date", "");
                r.competition = o.optString("competition", "");
                r.season = o.optString("season", "");
                r.importedAtMs = o.optLong("imported_at_ms", 0);
                r.snapshotLabel = o.optString("snapshot_label", "");
                r.licence = o.optString("licence", "");
                r.coverageNote = o.optString("coverage_note", "");
                r.scoreMismatch = o.optBoolean("score_mismatch", false);
                r.videoOnly = o.optBoolean("video_only", false);
                r.youtubeId = o.optString("youtube_id", "");
                if (r.sourceId.isEmpty() || r.sourceMatchId.isEmpty()) continue;
                out.add(r);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }
}
