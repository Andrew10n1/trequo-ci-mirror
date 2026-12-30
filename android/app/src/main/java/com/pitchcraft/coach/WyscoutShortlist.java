package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The Wyscout classics shortlist (bulk-events lane, 5 Dec 2026; RECORD §3.6).
 *
 * <p>The full Wyscout index (1,941 matches) is searchable in Analyse
 * (WyscoutMatchIndex, events import per match on pick); this class is
 * only the CURATED classics shortlist on top of it. Each entry is
 * hand-curated from the mirror's index
 * ({@code processed-v2/README.md}, 1,941 rows, read live 5 Dec 2026) and records the
 * source file it came from. The asset is {@code assets/wyscout-shortlist.json}; this class
 * parses it. Never invent an entry: a match joins the shortlist only when its id, label
 * and date are all read from the index table.
 */
final class WyscoutShortlist {

    static final class Entry {
        FixtureSearch.Fixture fixture;
        /** One plain line on why this match is worth studying. */
        String note = "";
        /** The index's source file, e.g. "matches_England.json". */
        String sourceFile = "";
    }

    private WyscoutShortlist() {
    }

    /** Parses one shortlist file. Never null, never throws. */
    static List<Entry> parse(String json) {
        List<Entry> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("entries");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                FixtureSearch.Fixture f = BulkFixtureIndex.parseRow(o, "wyscout");
                if (f == null) continue;
                Entry e = new Entry();
                e.fixture = f;
                e.note = BulkFixtureIndex.noteOf(o);
                e.sourceFile = o.optString("source_file", "");
                out.add(e);
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    /** The shortlist entry for one fixture (by date + both teams), or null. */
    static Entry find(List<Entry> entries, FixtureSearch.Fixture fixture) {
        if (entries == null || fixture == null) return null;
        for (Entry e : entries) {
            if (e != null && e.fixture != null && e.fixture.sameFixture(fixture)) return e;
        }
        return null;
    }
}
