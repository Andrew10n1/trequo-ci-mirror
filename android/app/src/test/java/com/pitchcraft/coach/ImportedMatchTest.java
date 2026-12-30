package com.pitchcraft.coach;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Neutral-model tests: cache round-trip, snapshot-age labels, staleness. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ImportedMatchTest {

    private static ImportedMatch match(long fetchedAt) {
        return new ImportedMatch(
                ImportedMatch.Source.OPENLIGA_DB, "77256", "bl1",
                "1. Fußball-Bundesliga 2025/2026", 2025, 1,
                "FC Bayern München", "RB Leipzig",
                6, 0, 3, 0, "2025-08-22T18:30:00Z",
                true, false, fetchedAt,
                Arrays.asList(new ImportedMatch.Goal(27, "M. Olise", "home", false, false, 1, 0)),
                "https://example.com/bayern.png", "https://example.com/leipzig.png",
                MatchSearchImportSources.OPENLIGADB_ATTRIBUTION);
    }

    @Test
    public void scorelineWithAndWithoutScore() {
        assertEquals("FC Bayern München 6 - 0 RB Leipzig", match(0).scoreline());
        ImportedMatch unfinished = new ImportedMatch(
                ImportedMatch.Source.OPENLIGA_DB, "83256", "bl1", "x", 2026, 12,
                "RB Leipzig", "1. FSV Mainz 05", null, null, null, null, "", false, true, 0,
                Collections.<ImportedMatch.Goal>emptyList(), "", "", "");
        assertEquals("RB Leipzig vs 1. FSV Mainz 05", unfinished.scoreline());
        assertTrue(unfinished.provisional);
    }

    @Test
    public void snapshotAgeLabels() {
        long now = 1_765_000_000_000L;
        assertEquals("Fetched under an hour ago",
                ImportedMatch.snapshotAgeLabel(now - 30L * 60 * 1000, now));
        assertEquals("Fetched today",
                ImportedMatch.snapshotAgeLabel(now - 5L * 60 * 60 * 1000, now));
        assertEquals("Fetched yesterday",
                ImportedMatch.snapshotAgeLabel(now - 30L * 60 * 60 * 1000, now));
        assertEquals("Fetched 5 days ago",
                ImportedMatch.snapshotAgeLabel(now - 5L * 24 * 60 * 60 * 1000, now));
        assertEquals("Fetched under an hour ago", match(now - 1000).snapshotAgeLabel(now));
    }

    @Test
    public void stalenessRule() {
        long now = 1_765_000_000_000L;
        // Finished matches never go stale as results.
        assertFalse(match(now - 30L * 24 * 60 * 60 * 1000).isStale(now));
        // Unfinished matches go stale after one hour.
        ImportedMatch fresh = new ImportedMatch(
                ImportedMatch.Source.OPENLIGA_DB, "83256", "bl1", "x", 2026, 12,
                "RB Leipzig", "1. FSV Mainz 05", null, null, null, null, "", false, true,
                now - 30L * 60 * 1000, Collections.<ImportedMatch.Goal>emptyList(), "", "", "");
        ImportedMatch old = new ImportedMatch(
                ImportedMatch.Source.OPENLIGA_DB, "83256", "bl1", "x", 2026, 12,
                "RB Leipzig", "1. FSV Mainz 05", null, null, null, null, "", false, true,
                now - 2L * 60 * 60 * 1000, Collections.<ImportedMatch.Goal>emptyList(), "", "", "");
        assertFalse(fresh.isStale(now));
        assertTrue(old.isStale(now));
    }

    @Test
    public void jsonRoundTripKeepsEverything() throws Exception {
        ImportedMatch original = match(1_700_000_000_000L);
        JSONObject json = original.toJson();
        ImportedMatch back = ImportedMatch.fromJson(json.toString());
        assertNotNull(back);
        assertEquals(original.source, back.source);
        assertEquals(original.sourceId, back.sourceId);
        assertEquals(original.leagueShortcut, back.leagueShortcut);
        assertEquals(original.homeTeam, back.homeTeam);
        assertEquals(original.awayTeam, back.awayTeam);
        assertEquals(original.homeScore, back.homeScore);
        assertEquals(original.awayScore, back.awayScore);
        assertEquals(original.halfTimeHomeScore, back.halfTimeHomeScore);
        assertEquals(original.kickoffUtc, back.kickoffUtc);
        assertEquals(original.finished, back.finished);
        assertEquals(original.fetchedAtEpochMs, back.fetchedAtEpochMs);
        assertEquals(1, back.goals.size());
        assertEquals("M. Olise", back.goals.get(0).scorerName);
        assertEquals(27, back.goals.get(0).minute);
        assertEquals(original.attribution, back.attribution);
        assertEquals(original.homeBadgeUrl, back.homeBadgeUrl);
    }

    @Test
    public void corruptCacheBlobIsNullNotCrash() {
        assertNull(ImportedMatch.fromJson("not json"));
        assertNull(ImportedMatch.fromJson(""));
        assertNull(ImportedMatch.fromJson(null));
        assertNull(ImportedMatch.fromJson("{\"v\":99}"));
        assertNull(ImportedMatch.fromJson("{\"v\":1,\"source\":\"NOPE\"}"));
    }

    @Test
    public void attributionStrings() {
        assertEquals("Daten von OpenLigaDB (www.openligadb.de), lizenziert unter ODbL 1.0",
                MatchSearchImportSources.attributionFor(ImportedMatch.Source.OPENLIGA_DB));
        assertEquals("Video links: Highlightly",
                MatchSearchImportSources.attributionFor(ImportedMatch.Source.HIGHLIGHTLY));
        assertEquals("Artwork: TheSportsDB",
                MatchSearchImportSources.attributionFor(ImportedMatch.Source.THESPORTSDB));
        assertTrue(MatchSearchImportSources.OPENLIGADB_LICENCE.contains("ODbL 1.0"));
        assertTrue(MatchSearchImportSources.HIGHLIGHTLY_LICENCE.contains("100 requests/day"));
        assertTrue(MatchSearchImportSources.THESPORTSDB_LICENCE.contains("30 requests/minute"));
    }
}
