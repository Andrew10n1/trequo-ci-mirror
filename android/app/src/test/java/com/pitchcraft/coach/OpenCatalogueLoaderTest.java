package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The shared Analyse-home / Match-Search catalogue load: one feed set, one
 * cached snapshot, TTL/ETag auto-refresh, force on "Refresh now", and a
 * failed fetch never faking freshness.
 */
@RunWith(RobolectricTestRunner.class)
public class OpenCatalogueLoaderTest {

    private static final long NOW = 1_767_225_600_000L; // 2026-01-01 UTC; season start 2025 in any timezone

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static MatchSearchFetcher.Conditional body(String json, String etag) {
        MatchSearchFetcher.Conditional c = new MatchSearchFetcher.Conditional();
        c.body = json;
        c.etag = etag;
        return c;
    }

    private static String openFootball(String home, String away) {
        return "{\"name\":\"League\",\"matches\":[{\"round\":\"Matchday 1\","
                + "\"date\":\"2025-08-15\",\"team1\":\"" + home + "\",\"team2\":\"" + away
                + "\",\"score\":{\"ft\":[2,1]}}]}";
    }

    @Test public void feedSetCoversTop5ZamalekWorldCupEuroBundesligaDeduped() {
        List<OpenCatalogues.Feed> feeds = OpenCatalogueLoader.feeds(2026, true);
        Set<String> ids = new HashSet<>();
        StringBuilder urls = new StringBuilder();
        for (OpenCatalogues.Feed f : feeds) {
            assertTrue("duplicate feed " + f.id, ids.add(f.id));
            urls.append(f.url).append('\n');
        }
        for (String code : new String[] {"en.1", "de.1", "es.1", "it.1", "fr.1", "eg.1"}) {
            assertTrue(code, urls.toString().contains(code + ".json"));
        }
        assertTrue(urls.toString().contains("worldcup.json"));
        assertTrue(urls.toString().contains("euro.json"));
        assertTrue(urls.toString().contains("api.openligadb.de"));
        // Egypt focus: current-season probe first, verified archive next, each once.
        assertEquals("of-2026-eg.1", feeds.get(0).id);
        assertTrue(feeds.get(0).recent);
        assertEquals("of-2024-eg.1", feeds.get(1).id);
    }

    @Test public void freshCacheIsNotRefetchedAndStaleFeedUsesEtag() {
        MapStore store = new MapStore();
        List<OpenCatalogues.Feed> feeds = OpenCatalogueLoader.feeds(2025, false);
        for (OpenCatalogues.Feed f : feeds) {
            String key = OpenCatalogueLoader.cacheKey(f);
            store.put(key, "openligadb".equals(f.sourceId) ? "[]" : openFootball("A", "B"));
            store.put(key + ".at", String.valueOf(NOW - 60_000));
            store.put(key + ".etag", "\"v1\"");
        }
        List<String> fetched = new ArrayList<>();
        OpenCatalogueLoader.Result fresh = OpenCatalogueLoader.load(store, false, false, NOW,
                (url, etag) -> { fetched.add(url); return body(openFootball("C", "D"), "\"v2\""); });
        assertEquals(0, fresh.feedsRefetched);
        assertTrue(fetched.isEmpty());
        assertEquals(NOW - 60_000, fresh.fetchedAtMs);

        // 16 minutes later the recent feeds are stale, archive feeds are not;
        // the refetch carries the stored ETag and a 304 keeps body + bumps time.
        List<String> etags = new ArrayList<>();
        long later = NOW + 16 * 60_000L;
        OpenCatalogueLoader.Result stale = OpenCatalogueLoader.load(store, false, false, later,
                (url, etag) -> {
                    etags.add(etag);
                    MatchSearchFetcher.Conditional c = new MatchSearchFetcher.Conditional();
                    c.notModified = true;
                    return c;
                });
        assertTrue(stale.feedsRefetched > 0);
        assertTrue(stale.feedsRefetched < stale.feedsTotal);
        for (String e : etags) assertEquals("\"v1\"", e);
        assertTrue(!stale.matches.isEmpty());
    }

    @Test public void refreshNowForcesEveryFeedAndStoresSnapshot() {
        MapStore store = new MapStore();
        OpenCatalogueLoader.Result r = OpenCatalogueLoader.load(store, false, true, NOW,
                (url, etag) -> body(url.contains("openligadb") ? "[]"
                        : openFootball("Arsenal FC", "Chelsea FC"), "\"v9\""));
        assertEquals(r.feedsTotal, r.feedsRefetched);
        assertEquals(r.feedsTotal, r.feedsWithBody);
        assertEquals(NOW, r.fetchedAtMs);
        // Same fixture from every OpenFootball feed merges into one row.
        assertEquals(1, r.matches.size());
        String key = OpenCatalogueLoader.cacheKey(OpenCatalogues.egyptFeed(2024));
        assertEquals("\"v9\"", store.get(key + ".etag", ""));
        assertEquals(String.valueOf(NOW), store.get(key + ".at", ""));
    }

    @Test public void failedFetchKeepsCachedBodyAndHonestTimestamp() {
        MapStore store = new MapStore();
        long old = NOW - 7L * 24 * 3600 * 1000;
        for (OpenCatalogues.Feed f : OpenCatalogueLoader.feeds(2025, false)) {
            String key = OpenCatalogueLoader.cacheKey(f);
            store.put(key, "openligadb".equals(f.sourceId) ? "[]" : openFootball("A", "B"));
            store.put(key + ".at", String.valueOf(old));
        }
        OpenCatalogueLoader.Result r = OpenCatalogueLoader.load(store, false, true, NOW,
                (url, etag) -> new MatchSearchFetcher.Conditional());
        assertTrue(!r.matches.isEmpty());
        assertEquals(old, r.fetchedAtMs);
    }

    @Test public void egyptCurrentPublishedOnlyWhenProbeReturnsMatches() {
        MapStore store = new MapStore();
        // Every feed returns a body except the current Egypt probe (unpublished).
        OpenCatalogueLoader.Result unpublished = OpenCatalogueLoader.load(
                store, true, true, NOW,
                (url, etag) -> url.contains("2025-26/eg.1.json")
                        ? new MatchSearchFetcher.Conditional()
                        : body(url.contains("openligadb") ? "[]"
                                : openFootball("Zamalek", "Al Ahly"), "\"v1\""));
        assertFalse(unpublished.egyptCurrentPublished);
        assertTrue(!unpublished.matches.isEmpty());
        // Once upstream publishes it, the same load reports it published.
        OpenCatalogueLoader.Result published = OpenCatalogueLoader.load(
                new MapStore(), true, true, NOW,
                (url, etag) -> body(url.contains("openligadb") ? "[]"
                        : openFootball("Zamalek", "Al Ahly"), "\"v2\""));
        assertTrue(published.egyptCurrentPublished);
    }

    @Test public void homeFirstPutsPlayedThenUndatedThenFuture() {
        List<IndexedMatch> all = new ArrayList<>();
        all.add(new IndexedMatch("2027-05-01", "League", "", "", "Future", "Fixture", null, null));
        all.add(new IndexedMatch("2026-12-20", "League", "", "", "Played", "Recent", 1, 0));
        all.add(new IndexedMatch("", "Egypt", "", "", "Zamalek", "Al Ahly", null, null));
        all.add(new IndexedMatch("2026-12-19", "League", "", "", "Played", "Older", 0, 0));
        List<IndexedMatch> out = AnalyseHomeScreen.homeFirst(all, "2026-12-21");
        assertEquals("Played", out.get(0).home);
        assertEquals("Played", out.get(1).home);
        assertEquals("Zamalek", out.get(2).home);
        assertEquals("Future", out.get(3).home);
    }
}
