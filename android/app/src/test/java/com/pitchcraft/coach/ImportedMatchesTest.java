package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The imported-matches record: round-trip, replace, corrupt-blob refusal, remove. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ImportedMatchesTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    static ImportedMatches.Record record(String source, String matchId) {
        ImportedMatches.Record r = new ImportedMatches.Record();
        r.sourceId = source;
        r.sourceMatchId = matchId;
        r.storeMatchId = 8658;
        r.homeTeam = "France";
        r.awayTeam = "Croatia";
        r.date = "2018-07-15";
        r.competition = "FIFA World Cup";
        r.season = "2018";
        r.importedAtMs = 1_700_000_000_000L;
        r.snapshotLabel = "Dataset from 2026-11-10";
        r.licence = "StatsBomb Open Data — test licence";
        r.coverageNote = "StatsBomb: shots + xG, pass network, pressing + goals + cards.";
        return r;
    }

    @Test
    public void saveAndReadRoundTrip() {
        MapStore kv = new MapStore();
        ImportedMatches im = new ImportedMatches(kv);
        assertTrue(im.save(record("statsbomb", "8658")));
        List<ImportedMatches.Record> all = im.all();
        assertEquals(1, all.size());
        ImportedMatches.Record r = all.get(0);
        assertEquals("statsbomb", r.sourceId);
        assertEquals("8658", r.sourceMatchId);
        assertEquals(8658, r.storeMatchId);
        assertEquals("France v Croatia", r.title());
        assertTrue(r.label().contains("imported"));
        assertFalse(r.videoOnly);
        assertNotNull(im.bySource("statsbomb", "8658"));
        assertNotNull(im.byStoreId(8658));
        assertNull(im.bySource("statsbomb", "9999"));
    }

    @Test
    public void reimportReplacesInsteadOfDuplicating() {
        MapStore kv = new MapStore();
        ImportedMatches im = new ImportedMatches(kv);
        im.save(record("statsbomb", "8658"));
        ImportedMatches.Record again = record("statsbomb", "8658");
        again.youtubeId = "dQw4w9WgXcQ";
        assertTrue(im.save(again));
        assertEquals(1, im.all().size());
        assertEquals("dQw4w9WgXcQ", im.all().get(0).youtubeId);
    }

    @Test
    public void corruptBlobReadsEmptyAndRefusesSave() {
        MapStore kv = new MapStore();
        kv.put(ImportedMatches.KEY, "{corrupt");
        ImportedMatches im = new ImportedMatches(kv);
        assertTrue(im.all().isEmpty());
        assertFalse(im.save(record("statsbomb", "8658")));
        assertEquals("{corrupt", kv.get(ImportedMatches.KEY, ""));
        MapStore kv2 = new MapStore();
        kv2.put(ImportedMatches.KEY, "{\"v\":1}");
        ImportedMatches im2 = new ImportedMatches(kv2);
        assertTrue(im2.all().isEmpty());
        assertFalse(im2.save(record("statsbomb", "8658")));
    }

    @Test
    public void videoOnlyRecord() {
        MapStore kv = new MapStore();
        ImportedMatches im = new ImportedMatches(kv);
        ImportedMatches.Record r = record("fixture", "f1");
        r.videoOnly = true;
        r.storeMatchId = 0;
        r.youtubeId = "dQw4w9WgXcQ";
        r.coverageNote = "Video only — no event data.";
        assertTrue(im.save(r));
        assertTrue(im.all().get(0).label().contains("video only"));
        assertTrue(im.remove("fixture", "f1"));
        assertTrue(im.all().isEmpty());
        assertFalse(im.remove("fixture", "f1"));
    }

    @Test
    public void emptyStoreReadsEmpty() {
        ImportedMatches im = new ImportedMatches(new MapStore());
        assertTrue(im.all().isEmpty());
        assertFalse(im.save(null));
        ImportedMatches.Record bad = new ImportedMatches.Record();
        assertFalse(im.save(bad));
    }
}
