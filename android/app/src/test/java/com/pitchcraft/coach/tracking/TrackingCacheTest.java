package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Cache policy + source catalogue tests.
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingCacheTest {

    private TrackingCache.CachedMatch cached(TrackingSource source, String matchId, long cachedAt) {
        return new TrackingCache.CachedMatch(
                source,
                matchId,
                "test match",
                cachedAt,
                90000000L,
                new SnapshotInfo(
                        source,
                        "test",
                        "2026-12-05",
                        "2026-12-05",
                        "MIT",
                        "test",
                        "test"));
    }

    @Test
    public void cacheHoldsOneMatch() {
        assertEquals(1, TrackingCache.MAX_CACHED_MATCHES);
    }

    @Test
    public void importingSecondMatchEvictsFirst() {
        TrackingCache.CachedMatch current = cached(TrackingSource.SKILLCORNER, "2017461", 1000L);
        TrackingCache.ImportDecision decision =
                TrackingCache.decideImport(current, TrackingSource.IDSSE, "J03WMX");
        assertTrue(decision instanceof TrackingCache.ImportDecision.EvictAndImport);
        assertEquals(current, ((TrackingCache.ImportDecision.EvictAndImport) decision).evicted);
    }

    @Test
    public void reimportingSameMatchIsNoOp() {
        TrackingCache.CachedMatch current = cached(TrackingSource.SKILLCORNER, "2017461", 1000L);
        assertEquals(
                TrackingCache.ImportDecision.ALREADY_CACHED,
                TrackingCache.decideImport(current, TrackingSource.SKILLCORNER, "2017461"));
    }

    @Test
    public void emptyCacheImportsFresh() {
        assertEquals(
                TrackingCache.ImportDecision.IMPORT_FRESH,
                TrackingCache.decideImport(null, TrackingSource.SKILLCORNER, "2017461"));
    }

    @Test
    public void stalenessAfter30Days() {
        long dayMs = 24L * 60L * 60L * 1000L;
        TrackingCache.CachedMatch cached = cached(TrackingSource.SKILLCORNER, "2017461", 0L);
        assertFalse(TrackingCache.needsReverify(cached, 29L * dayMs));
        assertTrue(TrackingCache.needsReverify(cached, 31L * dayMs));
        assertEquals(0L, TrackingCache.ageDays(cached, 12L * 60L * 60L * 1000L));
        assertEquals(10L, TrackingCache.ageDays(cached, 10L * dayMs));
    }

    @Test
    public void skillcornerFetchPlanPointsAtLfsMediaHost() {
        TrackingCache.WindowedFetchPlan plan = TrackingCache.skillCornerTrackingPlan("2017461", 2510L, 5000L);
        assertTrue(plan.url.startsWith("https://media.githubusercontent.com/media/SkillCorner/opendata/master/"));
        assertTrue(plan.url.endsWith("2017461_tracking_extrapolated.jsonl"));
        assertEquals(2510L, plan.fromFrame);
        assertEquals(5000L, plan.toFrame);
        assertTrue(plan.chunkBytes > 0);
    }

    @Test
    public void idsseFileUrlUsesHuggingfaceMirror() {
        String url = TrackingCache.idsseFileUrl("J03WMX", "positions_raw_observed");
        assertEquals(
                "https://huggingface.co/datasets/pysport/idsse-data/resolve/main/"
                        + "DFL_04_03_positions_raw_observed_DFL-COM-000001_DFL-MAT-J03WMX.xml",
                url);
    }

    @Test
    public void catalogueListsVerifiedMatches() {
        assertEquals(20, TrackingSources.SKILLCORNER_MATCH_IDS.size());
        assertTrue(TrackingSources.SKILLCORNER_MATCH_IDS.contains("2017461"));
        assertEquals(7, TrackingSources.IDSSE_MATCHES.size());
        assertTrue(TrackingSources.IDSSE_MATCHES.containsKey("J03WMX"));
        assertEquals("DFL-COM-000001", TrackingSources.IDSSE_MATCHES.get("J03WMX").competition);
        assertEquals("DFL-COM-000002", TrackingSources.IDSSE_MATCHES.get("J03WPY").competition);
        assertEquals(3, TrackingSources.METRICA_GAMES.size());
        // 20 SkillCorner + 3 Metrica + 7 IDSSE = 30 importable matches.
        assertEquals(30, TrackingSources.allMatches().size());
    }

    @Test
    public void licenceNotesExistForEverySource() {
        for (TrackingSource source : TrackingSource.values()) {
            TrackingLicences.LicenceInfo info = TrackingLicences.forSource(source);
            assertTrue(!info.attribution.trim().isEmpty());
            assertTrue(!info.licenceShort.trim().isEmpty());
            assertTrue(!info.usageNote.trim().isEmpty());
        }
        assertEquals("MIT", TrackingLicences.forSource(TrackingSource.SKILLCORNER).licenceShort);
        assertEquals("CC BY 4.0", TrackingLicences.forSource(TrackingSource.IDSSE).licenceShort);
        String label = TrackingLicences.snapshotLabel(
                TrackingSource.SKILLCORNER, "A-League Men 2024/25", "2025-05-17", "2026-12-05");
        assertTrue(label.contains("Snapshot"));
        assertTrue(label.contains("cached 2026-12-05"));
        assertTrue(label.contains("MIT"));
    }
}
