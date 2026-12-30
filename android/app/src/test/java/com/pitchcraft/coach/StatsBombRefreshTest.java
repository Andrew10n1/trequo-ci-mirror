package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The StatsBomb refresh (Lane B, 3 Dec 2026): a fake fetcher stands in for the network, so
 * these tests run offline. JUnit4 + Robolectric, like StatsBombStoreTest — the store reads
 * Android's org.json, which needs the Robolectric runtime. No compile or test run was
 * possible here (no Java/Android toolchain), so these are written, not run.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombRefreshTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    static final class FakeFetcher implements StatsBombRefresh.Fetcher {
        String payload;
        Exception failure;
        int calls;
        String lastUrl;
        public String fetch(String url) throws Exception {
            calls++;
            lastUrl = url;
            if (failure != null) throw failure;
            return payload;
        }
    }

    // Two raw StatsBomb events for match 8658 (France v Croatia, 2018 World Cup Final), in the
    // raw shape: type/team/player as {"id","name"} objects, location as [x, y]. No per-event
    // match_id — that is the real open-data shape, so the id check passes on the URL alone.
    static final String RAW_EVENTS = "["
            + "{\"id\":\"p1\",\"index\":1,\"period\":1,\"minute\":1,\"timestamp\":\"00:01:00.000\","
            + "\"type\":{\"id\":30,\"name\":\"Pass\"},\"team\":{\"id\":1,\"name\":\"France\"},"
            + "\"player\":{\"id\":10,\"name\":\"Paul Pogba\"},\"location\":[60,40],"
            + "\"pass\":{\"end_location\":[80,42]}},"
            + "{\"id\":\"s1\",\"index\":3,\"period\":1,\"minute\":20,\"timestamp\":\"00:20:00.000\","
            + "\"type\":{\"id\":16,\"name\":\"Shot\"},\"team\":{\"id\":1,\"name\":\"France\"},"
            + "\"player\":{\"id\":12,\"name\":\"Antoine Griezmann\"},\"location\":[105,40],"
            + "\"shot\":{\"statsbomb_xg\":0.25,\"end_location\":[120,40,1.5],"
            + "\"outcome\":{\"id\":97,\"name\":\"Goal\"},\"body_part\":{\"id\":37,\"name\":\"Head\"}}}"
            + "]";

    // The same two events, but carrying a match_id for a different match — the wrong-id case.
    static final String WRONG_ID_EVENTS = "["
            + "{\"id\":\"p1\",\"index\":1,\"period\":1,\"minute\":1,\"match_id\":9999,"
            + "\"type\":{\"id\":30,\"name\":\"Pass\"},\"team\":{\"id\":1,\"name\":\"France\"},"
            + "\"player\":{\"id\":10,\"name\":\"Paul Pogba\"},\"location\":[60,40],"
            + "\"pass\":{\"end_location\":[80,42]}}"
            + "]";

    // The stored record these tests refresh from: the NORMALIZED fixture from
    // StatsBombStoreTest (same meta, four parsed events, not a sample, never refreshed).
    // Duplicated here so this test file stands alone.
    static final String NORMALIZED = "{"
            + "\"format\":\"statsbomb-normalized.v1\",\"sample\":false,"
            + "\"source\":\"StatsBomb Open Data\","
            + "\"match\":{\"id\":8658,\"date\":\"2018-07-15\",\"competition\":\"FIFA World Cup\","
            + "\"season\":\"2018\",\"stage\":\"Final\",\"home_team\":\"France\",\"away_team\":\"Croatia\","
            + "\"home_score\":4,\"away_score\":2},"
            + "\"total_events\":5,"
            + "\"events\":["
            + "{\"id\":\"p1\",\"index\":1,\"period\":1,\"minute\":1,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":60,\"y\":40,\"endX\":80,\"endY\":42,\"outcome\":\"\"},"
            + "{\"id\":\"p2\",\"index\":2,\"period\":1,\"minute\":5,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":30,\"y\":20,\"endX\":32,\"endY\":22,\"outcome\":\"Incomplete\"},"
            + "{\"id\":\"s1\",\"index\":3,\"period\":1,\"minute\":20,\"second\":0,\"type\":\"Shot\","
            + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"x\":105,\"y\":40,\"endX\":120,\"endY\":40,"
            + "\"outcome\":\"Goal\",\"xg\":0.25,\"bodyPart\":\"Head\"},"
            + "{\"id\":\"p3\",\"index\":4,\"period\":1,\"minute\":25,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"Croatia\",\"player\":\"Luka Modric\",\"outcome\":\"\"}"
            + "]}";

    // The same fixture as a trimmed sample, as the bundled sample ships (sample: true).
    static final String SAMPLE = NORMALIZED.replace("\"sample\":false", "\"sample\":true");

    /* No @Before throttle reset (FP-9): each test builds a fresh MapStore, so the
       durable throttle starts empty. The old clearThrottleForTests() reset a static
       in-memory map that no longer exists. */

    private StatsBombStore storedStore() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        return store;
    }

    @Test
    public void refreshSavesFreshEventsPreservingMeta() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        StatsBombStore.Match before = store.match(8658);
        assertEquals(0, before.refreshedAtMs);
        long started = System.currentTimeMillis();
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.payload = RAW_EVENTS;
        StatsBombRefresh.Result result = StatsBombRefresh.refreshSync(store, before, fetcher);
        assertEquals(StatsBombRefresh.Result.REFRESHED, result);
        assertEquals(1, fetcher.calls);
        assertEquals("https://raw.githubusercontent.com/statsbomb/open-data/master/data/events/8658.json",
                fetcher.lastUrl);
        StatsBombStore.Match after = store.match(8658);
        assertNotNull(after);
        assertEquals(8658, after.id);
        assertEquals("2018-07-15", after.date);
        assertEquals("FIFA World Cup", after.competition);
        assertEquals("2018", after.season);
        assertEquals("Final", after.stage);
        assertEquals("France", after.homeTeam);
        assertEquals("Croatia", after.awayTeam);
        assertEquals(Integer.valueOf(4), after.homeScore);
        assertEquals(Integer.valueOf(2), after.awayScore);
        assertFalse(after.sample);
        assertEquals(2, after.events.size()); // the two fresh raw events, parsed
        assertEquals(2, after.totalEvents); // raw array length
        assertEquals("Pass", after.events.get(0).type);
        assertEquals("Goal", after.events.get(1).outcome);
        assertTrue(after.refreshedAtMs >= started);
        // The refresh survives a re-read of the store: refreshed_at_ms is persisted.
        assertTrue(new StatsBombStore(mapStore).match(8658).refreshedAtMs > 0);
    }

    @Test
    public void fetchFailureLeavesStoreUntouched() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        String beforeJson = mapStore.map.get(StatsBombStore.KEY);
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.failure = new IOException("no network");
        StatsBombRefresh.Result result = StatsBombRefresh.refreshSync(store, store.match(8658), fetcher);
        assertEquals(StatsBombRefresh.Result.NO_NETWORK, result);
        assertEquals(beforeJson, mapStore.map.get(StatsBombStore.KEY));
        StatsBombStore.Match after = store.match(8658);
        assertEquals(4, after.events.size());
        assertEquals(0, after.refreshedAtMs);
        // A null body is a fetch failure too, not a parse failure.
        FakeFetcher nullFetcher = new FakeFetcher();
        nullFetcher.payload = null;
        assertEquals(StatsBombRefresh.Result.NO_NETWORK,
                StatsBombRefresh.refreshSync(store, store.match(8658), nullFetcher));
        assertEquals(beforeJson, mapStore.map.get(StatsBombStore.KEY));
    }

    @Test
    public void garbagePayloadLeavesStoreUntouched() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        String beforeJson = mapStore.map.get(StatsBombStore.KEY);
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.payload = "this is not json";
        assertEquals(StatsBombRefresh.Result.FAILED,
                StatsBombRefresh.refreshSync(store, store.match(8658), fetcher));
        assertEquals(beforeJson, mapStore.map.get(StatsBombStore.KEY));
        // A JSON object instead of an events array is not a fetch failure — it is a bad payload.
        fetcher.payload = "{\"id\":8658}";
        assertEquals(StatsBombRefresh.Result.FAILED,
                StatsBombRefresh.refreshSync(store, store.match(8658), fetcher));
        assertEquals(beforeJson, mapStore.map.get(StatsBombStore.KEY));
    }

    @Test
    public void emptyArrayLeavesStoreUntouched() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        String beforeJson = mapStore.map.get(StatsBombStore.KEY);
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.payload = "[]";
        assertEquals(StatsBombRefresh.Result.FAILED,
                StatsBombRefresh.refreshSync(store, store.match(8658), fetcher));
        assertEquals(beforeJson, mapStore.map.get(StatsBombStore.KEY));
        assertEquals(4, store.match(8658).events.size());
    }

    @Test
    public void wrongIdLeavesStoreUntouched() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        String beforeJson = mapStore.map.get(StatsBombStore.KEY);
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.payload = WRONG_ID_EVENTS;
        assertEquals(StatsBombRefresh.Result.FAILED,
                StatsBombRefresh.refreshSync(store, store.match(8658), fetcher));
        assertEquals(beforeJson, mapStore.map.get(StatsBombStore.KEY));
        assertEquals(4, store.match(8658).events.size());
    }

    @Test
    public void sampleRefreshBecomesFullRecordWithSameId() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(SAMPLE));
        StatsBombStore.Match sample = store.match(8658);
        assertTrue(sample.sample);
        assertEquals(0, sample.refreshedAtMs);
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.payload = RAW_EVENTS;
        assertEquals(StatsBombRefresh.Result.REFRESHED,
                StatsBombRefresh.refreshSync(store, sample, fetcher));
        StatsBombStore.Match after = store.match(8658);
        assertEquals(8658, after.id);
        assertFalse(after.sample); // the trimmed sample is upgraded to the full match
        assertEquals("France", after.homeTeam);
        assertEquals(2, after.events.size());
        assertTrue(after.refreshedAtMs > 0);
        assertEquals(1, store.count()); // replaced, not duplicated
    }

    @Test
    public void oldStoredJsonWithoutRefreshedAtMsStillParsesAsZero() {
        // NORMALIZED has no refreshed_at_ms key at all, as every record stored before Lane B does.
        StatsBombStore.Match m = StatsBombStore.parseMatch(NORMALIZED);
        assertNotNull(m);
        assertEquals(0, m.refreshedAtMs);
        // And a round-trip through the store keeps it at zero until a refresh sets it.
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        assertEquals(0, store.match(8658).refreshedAtMs);
        // A record that does carry the key reads it back.
        String withKey = NORMALIZED.replace("\"total_events\":5",
                "\"total_events\":5,\"refreshed_at_ms\":1795000000000");
        assertEquals(1795000000000L, StatsBombStore.parseMatch(withKey).refreshedAtMs);
    }

    @Test
    public void matchWithNoIdIsNotSupportedAndNeverFetches() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        StatsBombStore.Match noId = new StatsBombStore.Match();
        noId.id = 0;
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.payload = RAW_EVENTS;
        assertEquals(StatsBombRefresh.Result.NOT_SUPPORTED,
                StatsBombRefresh.refreshSync(store, noId, fetcher));
        assertEquals(0, fetcher.calls);
        assertEquals(0, store.count());
    }

    @Test
    public void refreshThrottlesToOneAttemptPerMatchPerHour() throws Exception {
        StatsBombStore store = storedStore();
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.payload = RAW_EVENTS;
        CountDownLatch done = new CountDownLatch(1);
        StatsBombRefresh.Callback cb = (matchId, result, eventCount) -> done.countDown();
        StatsBombRefresh.refresh(store, store.match(8658), fetcher, cb);
        StatsBombRefresh.refresh(store, store.match(8658), fetcher, cb);
        assertTrue(done.await(10, TimeUnit.SECONDS));
        Thread.sleep(500); // the throttled second call must not have fetched meanwhile
        assertEquals(1, fetcher.calls);
        assertEquals(StatsBombRefresh.Result.REFRESHED,
                StatsBombRefresh.refreshSync(store, store.match(8658), fetcher));
    }

    @Test
    public void throttleSurvivesStoreRecreation() throws Exception {
        // FP-9: the throttle is durable — a new StatsBombStore over the same
        // underlying map (as after a process restart) still sees the attempt.
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        FakeFetcher fetcher = new FakeFetcher();
        fetcher.payload = RAW_EVENTS;
        CountDownLatch done = new CountDownLatch(1);
        StatsBombRefresh.Callback cb = (matchId, result, eventCount) -> done.countDown();
        StatsBombRefresh.refresh(store, store.match(8658), fetcher, cb);
        assertTrue(done.await(10, TimeUnit.SECONDS));
        Thread.sleep(500);
        assertEquals(1, fetcher.calls);
        // "Restart": a new store instance over the same persisted map.
        StatsBombStore restarted = new StatsBombStore(mapStore);
        StatsBombRefresh.refresh(restarted, restarted.match(8658), fetcher, cb);
        Thread.sleep(500);
        assertEquals(1, fetcher.calls);
    }

    @Test
    public void concurrentRefreshesForTwoMatchesKeepBoth() throws Exception {
        // F6 end to end: triggerRefreshes() fires one background refresh per match, and
        // the two refreshSync calls used to race on the single store key, losing one.
        // Both refreshes must land. Like the store test, this shows the two saves both
        // land; it does not prove the absence of races in general. Written, not run:
        // no Java/Android toolchain here.
        for (int round = 0; round < 5; round++) {
            MapStore mapStore = new MapStore();
            StatsBombStore store = new StatsBombStore(mapStore);
            assertNotNull(store.save(NORMALIZED));
            assertNotNull(store.save(NORMALIZED.replace("\"id\":8658", "\"id\":1111")));
            StatsBombStore.Match first = store.match(8658);
            StatsBombStore.Match second = store.match(1111);
            CountDownLatch go = new CountDownLatch(1);
            AtomicReference<StatsBombRefresh.Result> r1 = new AtomicReference<>();
            AtomicReference<StatsBombRefresh.Result> r2 = new AtomicReference<>();
            Thread t1 = new Thread(() -> {
                try { go.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                FakeFetcher f = new FakeFetcher();
                f.payload = RAW_EVENTS;
                r1.set(StatsBombRefresh.refreshSync(store, first, f));
            });
            Thread t2 = new Thread(() -> {
                try { go.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                FakeFetcher f = new FakeFetcher();
                f.payload = RAW_EVENTS;
                r2.set(StatsBombRefresh.refreshSync(store, second, f));
            });
            t1.start();
            t2.start();
            go.countDown(); // release both refreshes at the same instant
            t1.join(10_000);
            t2.join(10_000);
            assertEquals(StatsBombRefresh.Result.REFRESHED, r1.get());
            assertEquals(StatsBombRefresh.Result.REFRESHED, r2.get());
            assertEquals(2, store.count());
            assertEquals(2, store.match(8658).events.size());
            assertEquals(2, store.match(1111).events.size());
            assertTrue(store.match(8658).refreshedAtMs > 0);
            assertTrue(store.match(1111).refreshedAtMs > 0);
        }
    }
}
