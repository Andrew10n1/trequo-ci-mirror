package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The one open-catalogue load both match screens share (Analyse home and
 * Match Search): same feeds, same cached snapshot in the store, same
 * TTL/ETag auto-refresh, same merged index. Before this, Analyse home had
 * its own StatsBomb-only fetch and never saw the free catalogues, while
 * Match Search loaded them with logic buried in the activity.
 *
 * <p>Feeds: OpenFootball CC0 top-5 fresh + archive, Egypt/Zamalek
 * archive, World Cups, Euros; OpenLigaDB ODbL Bundesliga near-live;
 * Koora Now public pages for fresh Egypt/CAF/Zamalek scores
 * (personal-use only, facts only, robots-allowed paths, on-device
 * cache — see {@link PersonalUsePolicy}). Scores/fixtures only —
 * event data stays with StatsBomb/Wyscout/11footy/import. The current
 * Egypt CC0 season is probed every refresh and reported
 * published/not-yet; Koora rows are labelled personal/delayed and
 * never presented as official. Nothing invents coverage.
 *
 * <p>Cache keys are the ones Match Search already used
 * ({@code catalogue.cache.<feedId>} plus {@code .at}/{@code .etag}), so
 * the two screens share one snapshot and a refresh on either screen is
 * the refresh the other screen reads. No Android classes: the fetcher is
 * injected so the policy is unit-testable on a plain JVM.
 */
final class OpenCatalogueLoader {

    /** Conditional GET: 304 keeps the cached body, a body replaces it. */
    interface Fetcher {
        MatchSearchFetcher.Conditional fetch(String url, String etag);
    }

    static final Fetcher NETWORK = (url, etag) -> MatchSearchFetcher.fetchConditional(url, etag);

    static final class Result {
        /** Merged catalogue matches (same fixture across feeds is one row). */
        final List<IndexedMatch> matches;
        /** Oldest feed fetch time behind the snapshot, 0 when nothing was ever fetched. */
        final long fetchedAtMs;
        final int feedsTotal;
        /** Feeds that contributed a body (cached or fresh). */
        final int feedsWithBody;
        /** Feeds actually refetched this load (TTL expired, forced, or no cache). */
        final int feedsRefetched;
        /**
         * True only when the current-season Egypt CC0 feed actually
         * returned matches this load. False means not published yet (or
         * unreachable with no cache) — the UI must say so, not imply
         * fresh Egypt coverage from the archive.
         */
        final boolean egyptCurrentPublished;

        Result(List<IndexedMatch> matches, long fetchedAtMs, int feedsTotal,
                int feedsWithBody, int feedsRefetched, boolean egyptCurrentPublished) {
            this.matches = matches;
            this.fetchedAtMs = fetchedAtMs;
            this.feedsTotal = feedsTotal;
            this.feedsWithBody = feedsWithBody;
            this.feedsRefetched = feedsRefetched;
            this.egyptCurrentPublished = egyptCurrentPublished;
        }
    }

    private OpenCatalogueLoader() {}

    static String cacheKey(OpenCatalogues.Feed feed) {
        return "catalogue.cache." + feed.id;
    }

    /**
     * The feed set both screens load: fresh top-5 + Bundesliga + latest
     * World Cup/Euro, previous-season top-5/Egypt archive, the verified
     * Egypt 2024/25 (Zamalek) archive, World Cup 2022 and Euro 2020.
     * Deduped by feed id; Egypt focus puts the current-season Egypt
     * probe first, then the verified archive.
     */
    static List<OpenCatalogues.Feed> feeds(int seasonStart, boolean egyptFocus) {
        List<OpenCatalogues.Feed> all = new ArrayList<>();
        if (egyptFocus) {
            all.add(OpenCatalogues.egyptFeed(seasonStart, true));
            all.add(OpenCatalogues.egyptFeed(2024));
        }
        all.addAll(OpenCatalogues.freshFeeds(seasonStart));
        // LANE2-MATCHES: recent UCL = current + previous season.
        all.add(OpenCatalogues.openLigaFeed("ucl", "Champions League",
                seasonStart - 1, false));
        all.addAll(OpenCatalogues.archiveFeeds(seasonStart - 1));
        all.add(OpenCatalogues.egyptFeed(2024));
        all.add(OpenCatalogues.worldCupFeed(2022));
        all.add(OpenCatalogues.euroFeed(2020));
        Map<String, OpenCatalogues.Feed> byId = new LinkedHashMap<>();
        for (OpenCatalogues.Feed f : all) byId.putIfAbsent(f.id, f);
        return new ArrayList<>(byId.values());
    }

    static int seasonStartAt(long nowMs) {
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowMs);
        return OpenCatalogues.currentSeasonStart(
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1);
    }

    /**
     * Loads the merged catalogue, refetching only stale feeds (15 min
     * recent / 24 h archive, see {@link CatalogueRefresh}) unless
     * {@code force} — "Refresh now" — which refetches every feed, still
     * ETag-conditional so an unchanged feed costs a 304. A failed fetch
     * keeps the cached body and its old timestamp, so the last-updated
     * label stays honest instead of claiming a refresh that did not land.
     * Runs on the caller's thread; callers keep it off the UI thread.
     */
    static Result load(KeyValueStore store, boolean egyptFocus, boolean force,
            long nowMs, Fetcher fetcher) {
        return loadForQuery(store, "", egyptFocus, force, nowMs, fetcher);
    }

    /**
     * D-02: base feeds plus the archive feeds the query's year needs
     * (archive TTL, cached like every feed). Same serialisation as load().
     */
    static Result loadForQuery(KeyValueStore store, String query, boolean egyptFocus,
            boolean force, long nowMs, Fetcher fetcher) {
        synchronized (OpenCatalogueLoader.class) {
            return loadLocked(store, query, egyptFocus, force, nowMs, fetcher);
        }
    }

    /**
     * D-24: delete every cached catalogue body/etag this loader (or the
     * API-Football catalogue picker) may have written: fresh + archive
     * league feeds, UCL/UEL/DFB OpenLigaDB seasons, World Cup feeds, Euro
     * feeds incl. pre-2020 archive years the query route can construct,
     * and the enumerated apifootball.cache.* catalogue keys (kind/id/season
     * from the picker; the API key itself is never a cache key or value).
     */
    static int clearCache(KeyValueStore store, int seasonStart) {
        List<OpenCatalogues.Feed> known = new ArrayList<>(feeds(seasonStart, true));
        for (int y = 2010; y <= seasonStart; y++) {
            known.addAll(OpenCatalogues.archiveFeeds(y));
            known.add(OpenCatalogues.openLigaFeed("ucl", "Champions League", y, false));
            known.add(OpenCatalogues.openLigaFeed("uel", "Europa League", y, false));
            known.add(OpenCatalogues.openLigaFeed("dfb", "DFB-Pokal", y, false));
            known.add(OpenCatalogues.openLigaFeed("bl2", "2. Bundesliga", y, false));
            known.add(OpenCatalogues.openLigaFeed("bl3", "3. Liga", y, false));
        }
        known.add(InternationalResults.recentFeed());
        for (int y = 1872; y <= seasonStart + 1; y++) {
            known.add(InternationalResults.feed(y));
        }
        for (int y : OpenCatalogues.WORLD_CUP_YEARS) known.add(OpenCatalogues.worldCupFeed(y));
        for (int y = 1960; y <= 2028; y += 4) known.add(OpenCatalogues.euroFeed(y));
        int cleared = 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (OpenCatalogues.Feed f : known) {
            String k = cacheKey(f);
            if (!seen.add(k)) continue;
            if (!store.get(k, "").isEmpty()) cleared++;
            store.remove(k); store.remove(k + ".at"); store.remove(k + ".etag");
        }
        for (String[] entry : FixtureSearch.ApiFootball.CATALOGUE) {
            for (int season = FixtureSearch.ApiFootball.FREE_PLAN_FIRST_SEASON;
                    season <= FixtureSearch.ApiFootball.FREE_PLAN_LAST_SEASON; season++) {
                String k = "apifootball.cache." + entry[0] + "." + entry[1] + "." + season;
                if (!store.get(k, "").isEmpty()) cleared++;
                store.remove(k); store.remove(k + ".at");
            }
        }
        return cleared;
    }

    private static Result loadLocked(KeyValueStore store, String query, boolean egyptFocus,
            boolean force, long nowMs, Fetcher fetcher) {
        int seasonStart = seasonStartAt(nowMs);
        List<OpenCatalogues.Feed> feeds = new ArrayList<>(feeds(seasonStart, egyptFocus));
        Map<String, OpenCatalogues.Feed> byId = new LinkedHashMap<>();
        for (OpenCatalogues.Feed f : feeds) byId.putIfAbsent(f.id, f);
        for (OpenCatalogues.Feed f : OpenCatalogues.archiveFeedsForQuery(query)) {
            byId.putIfAbsent(f.id, f);
        }
        feeds = new ArrayList<>(byId.values());
        List<List<IndexedMatch>> batches = new ArrayList<>();
        long oldestFetch = Long.MAX_VALUE;
        int withBody = 0;
        int refetched = 0;
        boolean egyptCurrentPublished = false;
        for (OpenCatalogues.Feed feed : feeds) {
            String cacheKey = cacheKey(feed);
            String cached = store.get(cacheKey, "");
            if (cached == null) cached = "";
            long fetchedAt = 0;
            try { fetchedAt = Long.parseLong(store.get(cacheKey + ".at", "0")); }
            catch (Exception ignored) { fetchedAt = 0; }
            String body = cached;
            if (force || cached.isEmpty()
                    || CatalogueRefresh.shouldRefresh(fetchedAt, nowMs, feed.recent)) {
                refetched++;
                String etag = store.get(cacheKey + ".etag", "");
                MatchSearchFetcher.Conditional c =
                        fetcher.fetch(feed.url, etag == null ? "" : etag);
                if (c != null && c.notModified && cached.isEmpty()) {
                    // 304 against an empty cache (body lost/evicted, ETag
                    // kept) can never recover: every load re-sends the ETag,
                    // gets 304, and stays empty. Clear it and refetch once
                    // unconditionally.
                    store.put(cacheKey + ".etag", "");
                    store.put(cacheKey + ".at", "0");
                    fetchedAt = 0;
                    c = fetcher.fetch(feed.url, "");
                }
                if (c != null && c.notModified && !cached.isEmpty()) {
                    fetchedAt = nowMs;
                    store.put(cacheKey + ".at", String.valueOf(fetchedAt));
                } else if (c != null && c.body != null && !c.body.isEmpty()) {
                    body = c.body;
                    // martj42: the full CSV is 50,000+ rows; cache only
                    // this feed's year slice, never the whole file in
                    // SharedPreferences. Parse below reads the slice.
                    if ("martj42".equals(feed.sourceId)) {
                        body = InternationalResults.sliceForCache(
                                body, InternationalResults.feedYear(feed));
                    }
                    fetchedAt = nowMs;
                    store.put(cacheKey, body);
                    store.put(cacheKey + ".at", String.valueOf(fetchedAt));
                    store.put(cacheKey + ".etag", c.etag == null ? "" : c.etag);
                }
            }
            if (fetchedAt > 0) oldestFetch = Math.min(oldestFetch, fetchedAt);
            if (body == null || body.isEmpty()) continue;
            withBody++;
            List<IndexedMatch> parsed;
            if ("martj42".equals(feed.sourceId)) {
                parsed = InternationalResults.parse(body);
            } else if ("openligadb".equals(feed.sourceId)) {
                parsed = OpenCatalogues.parseOpenLigaDb(body);
            } else if ("koora".equals(feed.sourceId)) {
                // Personal-use fetch guard: robots-allowed public pages only.
                parsed = OpenCatalogues.kooraUrlAllowed(feed.url)
                        ? OpenCatalogues.parseKoora(body,
                                kooraFallbackLabel(feed.id),
                                seasonStart)
                        : new ArrayList<>();
            } else {
                parsed = OpenCatalogues.parseOpenFootball(body, feed.label);
            }
            if (OpenCatalogues.isEgyptCurrentFeed(feed, seasonStart)
                    && !parsed.isEmpty()) {
                egyptCurrentPublished = true;
            }
            batches.add(parsed);
        }
        long fetched = oldestFetch == Long.MAX_VALUE ? 0 : oldestFetch;
        return new Result(MatchIndex.build(batches).all(), fetched,
                feeds.size(), withBody, refetched, egyptCurrentPublished);
    }

    /** Most-specific-first Koora fallback competition label. */
    static String kooraFallbackLabel(String feedId) {
        if (feedId != null && feedId.contains("caf")) return "CAF Champions League";
        if (feedId != null && feedId.contains("egypt")) return "Egypt Premier League";
        return "Today (Koora Now)";
    }
}
