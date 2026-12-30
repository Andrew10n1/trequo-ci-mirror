package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The three-step orchestration: StatsBomb import, 11footy import, video-only, pairing. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchSearchImportTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    /** One raw StatsBomb event, in the open-data shape. */
    static final String EVENTS = "["
            + "{\"id\":\"e1\",\"index\":0,\"period\":1,\"minute\":10,\"second\":0,"
            + "\"timestamp\":\"00:10:00.000\",\"type\":\"Pass\","
            + "\"team\":{\"name\":\"France\"},\"player\":{\"name\":\"Pogba\"},"
            + "\"location\":[60,40],"
            + "\"pass\":{\"recipient\":{\"name\":\"Griezmann\"},\"outcome\":{\"name\":\"Complete\"}}}]";

    @Test
    public void statsBombImportSavesDataAndRecord() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        StatsBombCatalogue.CatalogueMatch cat =
                StatsBombCatalogue.parseMatches(StatsBombCatalogueTest.MATCHES).get(0);
        MatchSearchImport.Result r = imp.importStatsBomb(cat, EVENTS, 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.IMPORTED, r.outcome);
        assertNotNull(r.record);
        assertEquals("statsbomb", r.record.sourceId);
        assertEquals("8658", r.record.sourceMatchId);
        assertEquals(8658, r.record.storeMatchId);
        assertTrue(r.record.licence.contains("StatsBomb"));
        assertNotNull(r.match);
        assertEquals(1, r.match.events.size());
        assertEquals("Pass", r.match.events.get(0).type);
        // The data is in the store, so the analysis suite can run on it.
        assertEquals(1, new StatsBombStore(kv).all().size());
        assertEquals(1, new ImportedMatches(kv).all().size());
    }

    @Test
    public void statsBombImportRefusesUnavailableMatch() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        StatsBombCatalogue.CatalogueMatch cat =
                StatsBombCatalogue.parseMatches(StatsBombCatalogueTest.MATCHES).get(2);
        assertFalse(cat.hasData());
        MatchSearchImport.Result r = imp.importStatsBomb(cat, EVENTS, 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.REFUSED, r.outcome);
        assertTrue(r.reason.contains("no StatsBomb event data"));
        assertTrue(new StatsBombStore(kv).all().isEmpty());
    }

    @Test
    public void statsBombImportFailsOnEmptyPayload() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        StatsBombCatalogue.CatalogueMatch cat =
                StatsBombCatalogue.parseMatches(StatsBombCatalogueTest.MATCHES).get(0);
        MatchSearchImport.Result r = imp.importStatsBomb(cat, "[]", 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.FAILED, r.outcome);
        assertTrue(new StatsBombStore(kv).all().isEmpty());
    }

    @Test
    public void elevenFootyImportSavesDataAndRecord() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        List<ElevenFooty.FootyMatch> ms = ElevenFooty.parseMatches(ElevenFootyTest.MATCHES);
        MatchSearchImport.Result r = imp.importElevenFooty(ms.get(0),
                ElevenFootyTest.SHOTS, ElevenFootyTest.EVENTS,
                ElevenFootyTest.TEAMS, ElevenFootyTest.PLAYERS,
                ElevenFooty.parseFormatVersion(ElevenFootyTest.FORMAT_VERSION),
                1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.IMPORTED, r.outcome);
        assertNotNull(r.record);
        assertEquals("11footy", r.record.sourceId);
        assertEquals("m1", r.record.sourceMatchId);
        assertEquals("Dataset from 2026-11-10", r.record.snapshotLabel);
        assertTrue(r.record.coverageNote.contains("no pass network"));
        assertFalse(r.record.scoreMismatch);
        assertEquals(4, r.match.events.size());
        assertEquals(1, new StatsBombStore(kv).all().size());
    }

    @Test
    public void elevenFootyImportRefusesScheduledMatch() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        List<ElevenFooty.FootyMatch> ms = ElevenFooty.parseMatches(ElevenFootyTest.MATCHES);
        MatchSearchImport.Result r = imp.importElevenFooty(ms.get(1),
                ElevenFootyTest.SHOTS, ElevenFootyTest.EVENTS,
                ElevenFootyTest.TEAMS, ElevenFootyTest.PLAYERS, null,
                1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.REFUSED, r.outcome);
        assertTrue(new StatsBombStore(kv).all().isEmpty());
        assertTrue(new ImportedMatches(kv).all().isEmpty());
    }

    @Test
    public void videoOnlyNeedsAVerifiedVideo() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        FixtureSearch.Fixture f = FixtureSearch.FootballDataOrg.parse(FixtureSearchTest.FOOTBALL_DATA).get(0);
        MatchSearchImport.Result unverified = imp.saveVideoOnly(f, "dQw4w9WgXcQ", false, 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.REFUSED, unverified.outcome);
        MatchSearchImport.Result badId = imp.saveVideoOnly(f, "short", true, 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.REFUSED, badId.outcome);
        MatchSearchImport.Result ok = imp.saveVideoOnly(f, "dQw4w9WgXcQ", true, 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.VIDEO_ONLY, ok.outcome);
        assertTrue(ok.record.videoOnly);
        assertEquals(0, ok.record.storeMatchId);
        assertEquals("dQw4w9WgXcQ", ok.record.youtubeId);
        assertEquals(1, new ImportedMatches(kv).all().size());
        assertTrue(new StatsBombStore(kv).all().isEmpty());
    }

    @Test
    public void pairVideoAttachesToImportedMatch() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        StatsBombCatalogue.CatalogueMatch cat =
                StatsBombCatalogue.parseMatches(StatsBombCatalogueTest.MATCHES).get(0);
        MatchSearchImport.Result r = imp.importStatsBomb(cat, EVENTS, 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.IMPORTED, r.outcome);
        assertFalse(imp.pairVideo(r.record, "dQw4w9WgXcQ", false));
        assertTrue(imp.pairVideo(r.record, "dQw4w9WgXcQ", true));
        assertEquals("dQw4w9WgXcQ", new ImportedMatches(kv).bySource("statsbomb", "8658").youtubeId);
    }

    // ---- bulk adapters (integration lane, 5 Dec 2026) ----

    /** One converted openplay file (bulk-normalized.v1) for match 956886, 2 events. */
    static final String BULK_OPENPLAY =
            "{\"format\":\"bulk-normalized.v1\",\"source\":\"openplay\","
            + "\"coords\":\"openplay-0-100\","
            + "\"dataset_release\":\"openplay data-v0.1.0\","
            + "\"fetched_at\":\"2026-12-05T10:30:00Z\","
            + "\"match\":{\"id\":956886,\"date\":\"2015-08-11\","
            + "\"competition\":\"UEFA Super Cup\",\"season\":\"2014/15\",\"stage\":\"\","
            + "\"home_team\":\"Barcelona\",\"away_team\":\"Sevilla\","
            + "\"home_score\":5,\"away_score\":4},\"total_events\":2,\"events\":["
            + "{\"id\":\"1\",\"index\":0,\"period\":1,\"minute\":0,\"second\":28,"
            + "\"type\":\"Pass\",\"team\":\"Barcelona\",\"player\":\"Mathieu\","
            + "\"x\":48.2,\"y\":98.0,\"endX\":41.0,\"endY\":83.2},"
            + "{\"id\":\"2\",\"index\":1,\"period\":1,\"minute\":3,\"second\":0,"
            + "\"type\":\"Shot\",\"team\":\"Sevilla\",\"player\":\"Banega\","
            + "\"x\":88.0,\"y\":54.6,\"endX\":100.0,\"endY\":54.6,"
            + "\"outcome\":\"Goal\",\"xg\":0.04887}]}";

    static StatsBombRefresh.Fetcher fixedFetcher(final String body) {
        return new StatsBombRefresh.Fetcher() {
            @Override
            public String fetch(String url) {
                return body;
            }
        };
    }

    static FixtureSearch.Fixture bulkFixture(String source, String id) {
        FixtureSearch.Fixture f = new FixtureSearch.Fixture();
        f.source = source;
        f.sourceFixtureId = id;
        f.homeTeam = "Barcelona";
        f.awayTeam = "Sevilla";
        f.competition = "UEFA Super Cup";
        f.season = "2014/15";
        f.date = "2015-08-11";
        f.finished = true;
        return f;
    }

    @Test
    public void bulkImportSavesNamespacedMatchAndRecord() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        OpenplayAdapter adapter = new OpenplayAdapter("https://example.invalid/openplay");
        MatchSearchImport.Result r = imp.importBulk(adapter,
                bulkFixture("openplay", "956886"), fixedFetcher(BULK_OPENPLAY), 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.IMPORTED, r.outcome);
        assertNotNull(r.record);
        assertEquals("openplay", r.record.sourceId);
        assertEquals("956886", r.record.sourceMatchId);
        // Namespaced store key: 1 x 10^12 + 956886 — never a StatsBomb id.
        assertEquals(1000000956886L, r.record.storeMatchId);
        assertEquals(1000000956886L, r.match.id);
        assertTrue(r.record.coverageNote.contains("Passes, shots and xG"));
        assertTrue(r.record.snapshotLabel.contains("openplay data-v0.1.0"));
        assertTrue(r.record.licence.contains("CC BY 4.0"));
        assertEquals(2, r.match.events.size());
        assertEquals(1, new StatsBombStore(kv).all().size());
        assertEquals(1, new ImportedMatches(kv).all().size());
        // Re-import replaces, never duplicates.
        MatchSearchImport.Result again = imp.importBulk(adapter,
                bulkFixture("openplay", "956886"), fixedFetcher(BULK_OPENPLAY), 1_700_000_000_001L);
        assertEquals(MatchSearchImport.Outcome.IMPORTED, again.outcome);
        assertEquals(1, new StatsBombStore(kv).all().size());
        assertEquals(1, new ImportedMatches(kv).all().size());
    }

    @Test
    public void bulkImportRefusesWrongSourceFixture() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        OpenplayAdapter adapter = new OpenplayAdapter("https://example.invalid/openplay");
        MatchSearchImport.Result r = imp.importBulk(adapter,
                bulkFixture("api-football", "123"), fixedFetcher(BULK_OPENPLAY), 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.REFUSED, r.outcome);
        assertTrue(r.reason.contains("not openplay"));
        assertTrue(new StatsBombStore(kv).all().isEmpty());
    }

    @Test
    public void bulkImportRefusesWithoutConvertedBaseUrl() {
        MapStore kv = new MapStore();
        MatchSearchImport imp = new MatchSearchImport(kv);
        // No base URL configured: the clean refusal (openplay's source is unreachable,
        // so no converted file can exist yet — see OpenplayAdapter).
        OpenplayAdapter adapter = new OpenplayAdapter();
        MatchSearchImport.Result r = imp.importBulk(adapter,
                bulkFixture("openplay", "956886"), fixedFetcher(BULK_OPENPLAY), 1_700_000_000_000L);
        assertEquals(MatchSearchImport.Outcome.REFUSED, r.outcome);
        assertTrue(r.reason.contains("No converted-file base URL"));
        assertTrue(new StatsBombStore(kv).all().isEmpty());
    }
}
