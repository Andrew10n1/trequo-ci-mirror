package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The StatsBomb store: dual-shape parsing, the visual aggregates, and fail-soft storage. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombStoreTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    /** Thread-safe backing store, so the concurrency test measures the store lock, not the fake. */
    static final class ConcurrentMapStore implements KeyValueStore {
        final Map<String, String> map = new ConcurrentHashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    // One normalized match file, as written by tools/statsbomb-import.js: two passes (one
    // complete, one incomplete), one goal, one event with no location, one meta event.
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
            + "\"team\":\"Croatia\",\"player\":\"Luka Modric\",\"outcome\":\"\"},"
            + "{\"id\":\"m1\",\"index\":5,\"period\":1,\"minute\":0,\"second\":0,\"type\":\"Starting XI\","
            + "\"team\":\"France\",\"player\":\"\"}"
            + "]}";

    // The same events in raw StatsBomb shape: objects for type/team/player, location arrays.
    static final String RAW = "{"
            + "\"format\":\"statsbomb-sample.v1\",\"sample\":true,"
            + "\"match\":{\"id\":8658,\"date\":\"2018-07-15\",\"competition\":\"FIFA World Cup\","
            + "\"season\":\"2018\",\"stage\":\"Final\",\"home_team\":\"France\",\"away_team\":\"Croatia\","
            + "\"home_score\":4,\"away_score\":2},"
            + "\"full_event_count\":2978,"
            + "\"events\":["
            + "{\"id\":\"p1\",\"index\":1,\"period\":1,\"minute\":1,\"timestamp\":\"00:01:00.000\","
            + "\"type\":{\"id\":30,\"name\":\"Pass\"},\"team\":{\"id\":1,\"name\":\"France\"},"
            + "\"player\":{\"id\":10,\"name\":\"Paul Pogba\"},\"location\":[60,40],"
            + "\"pass\":{\"end_location\":[80,42]}},"
            + "{\"id\":\"s1\",\"index\":3,\"period\":1,\"minute\":20,\"timestamp\":\"00:20:00.000\","
            + "\"type\":{\"id\":16,\"name\":\"Shot\"},\"team\":{\"id\":1,\"name\":\"France\"},"
            + "\"player\":{\"id\":12,\"name\":\"Antoine Griezmann\"},\"location\":[105,40],"
            + "\"shot\":{\"statsbomb_xg\":0.25,\"end_location\":[120,40,1.5],"
            + "\"outcome\":{\"id\":97,\"name\":\"Goal\"},\"body_part\":{\"id\":37,\"name\":\"Head\"}}}"
            + "]}";

    @Test
    public void normalizedFileParsesWithCoordinatesOutcomeAndXg() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(NORMALIZED);
        assertNotNull(m);
        assertEquals(8658, m.id);
        assertEquals("France", m.homeTeam);
        assertEquals("Croatia", m.awayTeam);
        assertEquals(Integer.valueOf(4), m.homeScore);
        assertEquals(4, m.events.size()); // meta event skipped, location-less pass kept
        StatsBombStore.Event pass = m.events.get(0);
        assertEquals("Pass", pass.type);
        assertEquals(60.0, pass.x, 0.001);
        assertEquals(42.0, pass.endY, 0.001);
        assertEquals("", pass.outcome);
        assertTrue(pass.hasLocation());
        StatsBombStore.Event shot = m.events.get(2);
        assertEquals(0.25, shot.xg, 0.001);
        assertEquals("Goal", shot.outcome);
        assertTrue(StatsBombStore.isGoal(shot));
        assertFalse(m.events.get(3).hasLocation()); // kept, but no point on any map
    }

    @Test
    public void rawAndNormalizedShapesParseToTheSameEvents() {
        StatsBombStore.Match raw = StatsBombStore.parseMatch(RAW);
        assertNotNull(raw);
        assertTrue(raw.sample);
        assertEquals(2978, raw.totalEvents);
        assertEquals(2, raw.events.size());
        assertEquals("Pass", raw.events.get(0).type);
        assertEquals(60.0, raw.events.get(0).x, 0.001);
        assertEquals(80.0, raw.events.get(0).endX, 0.001);
        assertEquals("Goal", raw.events.get(1).outcome);
        assertEquals(0.25, raw.events.get(1).xg, 0.001);
    }

    @Test
    public void passMapMarksCompletionAndProgression() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(NORMALIZED);
        List<StatsBombStore.MapPoint> map = StatsBombStore.passMap(m.events, "France");
        assertEquals(2, map.size());
        assertTrue(map.get(0).complete);
        assertTrue(map.get(0).forward);
        assertTrue(map.get(0).progressive); // 80 - 60 = 20 yards toward goal
        assertFalse(map.get(1).complete);
        assertFalse(map.get(1).progressive); // 32 - 30 = 2 yards
        assertEquals(0, StatsBombStore.passMap(m.events, "Croatia").size()); // no location
    }

    // K16: a null team degrades to empty instead of NPE-ing on team.equals(e.team).
    @Test
    public void nullTeamReturnsEmptyMaps() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(NORMALIZED);
        assertNotNull(m);
        assertTrue(StatsBombStore.passMap(m.events, null).isEmpty());
        assertTrue(StatsBombStore.shotMap(m.events, null).isEmpty());
    }

    @Test
    public void shotMapMarksGoalsByOutcomeNeverByXg() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(NORMALIZED);
        List<StatsBombStore.MapPoint> map = StatsBombStore.shotMap(m.events, "France");
        assertEquals(1, map.size());
        assertTrue(map.get(0).goal);
        assertEquals(0.25, map.get(0).xg, 0.001);
        assertEquals("Head", map.get(0).bodyPart);
    }

    @Test
    public void heatZonesCoverTheWholePitch() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(NORMALIZED);
        List<StatsBombStore.HeatCell> zones = StatsBombStore.heatZones(m.events, "France");
        assertEquals(24, zones.size()); // 6 columns x 4 rows
        int total = 0;
        double share = 0.0;
        for (StatsBombStore.HeatCell c : zones) {
            total += c.count;
            share += c.share;
        }
        assertEquals(3, total); // the three located France events
        assertEquals(1.0, share, 0.001);
    }

    @Test
    public void fixedPitchFlipMirrorsOneTeam() throws Exception {
        double[] flipped = StatsBombStore.fixedPoint(110.0, 70.0, true);
        assertEquals(10.0, flipped[0], 0.001);
        assertEquals(10.0, flipped[1], 0.001);
        double[] kept = StatsBombStore.fixedPoint(110.0, 70.0, false);
        assertEquals(110.0, kept[0], 0.001);
        StatsBombStore.Event e = StatsBombStore.parseEvent(new JSONObject(
                "{\"type\":\"Pass\",\"team\":\"France\",\"x\":60,\"y\":40,\"endX\":80,\"endY\":42}"));
        StatsBombStore.Event f = StatsBombStore.fixedEvent(e, true);
        assertEquals(60.0, f.x, 0.001);
        assertEquals(40.0, f.endX, 0.001);
        assertEquals("defensive", StatsBombStore.third(10.0));
        assertEquals("middle", StatsBombStore.third(50.0));
        assertEquals("attacking", StatsBombStore.third(100.0));
    }

    @Test
    public void saveRoundTripsAndCorruptStorageReadsAsEmpty() {
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNull(store.save("not json"));
        assertNull(store.save("{\"match\":{\"id\":0}}"));
        assertNotNull(store.save(NORMALIZED));
        assertEquals(1, store.count());
        StatsBombStore.Match m = store.match(8658);
        assertNotNull(m);
        assertEquals(4, m.events.size());
        assertTrue(StatsBombStore.label(m).contains("France 4–2 Croatia"));
        assertTrue(StatsBombStore.attribution(m).contains("StatsBomb Open Data"));
        // Saving the same match again replaces it instead of duplicating it.
        assertNotNull(store.save(NORMALIZED));
        assertEquals(1, store.count());
        store.remove(8658);
        assertEquals(0, store.count());
        mapStore.map.put(StatsBombStore.KEY, "{corrupt");
        assertEquals(0, new StatsBombStore(mapStore).count());
        assertEquals(0, StatsBombStore.parse(null).size());
        assertNull(StatsBombStore.parseMatch(null));
        assertNull(StatsBombStore.parseMatch(""));
    }

    @Test
    public void concurrentSavesFromTwoThreadsKeepBothMatches() throws Exception {
        // F6: two per-match refreshes used to read the same list and each write back only
        // its own update, so one refresh silently vanished. This is the same shape — two
        // threads saving different matches at the same instant — repeated so the
        // interleaving actually happens. It shows both saves land; it does not prove the
        // absence of races in general. Written, not run: no Java/Android toolchain here.
        for (int round = 0; round < 20; round++) {
            ConcurrentMapStore backing = new ConcurrentMapStore();
            StatsBombStore store = new StatsBombStore(backing);
            assertNotNull(store.save(NORMALIZED)); // match 8658 already stored
            String second = NORMALIZED.replace("\"id\":8658", "\"id\":1111");
            String third = NORMALIZED.replace("\"id\":8658", "\"id\":2222");
            CountDownLatch go = new CountDownLatch(1);
            AtomicReference<StatsBombStore.Match> first = new AtomicReference<>();
            AtomicReference<StatsBombStore.Match> secondSaved = new AtomicReference<>();
            Thread t1 = new Thread(() -> {
                try { go.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                first.set(store.save(second));
            });
            Thread t2 = new Thread(() -> {
                try { go.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                secondSaved.set(store.save(third));
            });
            t1.start();
            t2.start();
            go.countDown(); // release both threads at the same instant
            t1.join(10_000);
            t2.join(10_000);
            assertNotNull(first.get());
            assertNotNull(secondSaved.get());
            assertEquals(3, store.count());
            assertNotNull(store.match(8658));
            assertNotNull(store.match(1111));
            assertNotNull(store.match(2222));
        }
    }

    @Test
    public void saveAndRemoveRefuseToOverwriteACorruptBlob() {
        // F6 follow-up: parse() used to read a corrupt blob as an empty list, so a save
        // wrote back only the new match and dropped the rest. Now the save is refused
        // and the blob is left untouched — the other matches are never silently dropped.
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        assertNotNull(store.save(NORMALIZED.replace("\"id\":8658", "\"id\":1111")));
        assertEquals(2, store.count());
        String corrupt = "{corrupt";
        mapStore.map.put(StatsBombStore.KEY, corrupt);
        assertEquals(0, store.count()); // reads still fail soft, as before
        assertNull(store.save(NORMALIZED.replace("\"id\":8658", "\"id\":2222")));
        assertEquals(corrupt, mapStore.map.get(StatsBombStore.KEY)); // nothing dropped
        store.remove(8658);
        assertEquals(corrupt, mapStore.map.get(StatsBombStore.KEY)); // remove refuses too
        // A "matches" value that is not an array is corrupt the same way.
        String notAnArray = "{\"v\":1,\"matches\":\"nope\"}";
        mapStore.map.put(StatsBombStore.KEY, notAnArray);
        assertNull(store.save(NORMALIZED.replace("\"id\":8658", "\"id\":2222")));
        assertEquals(notAnArray, mapStore.map.get(StatsBombStore.KEY));
        // A well-formed empty list is not corruption: saves still work on it.
        mapStore.map.put(StatsBombStore.KEY, "{\"v\":1,\"matches\":[]}");
        assertNotNull(store.save(NORMALIZED.replace("\"id\":8658", "\"id\":2222")));
        assertEquals(1, store.count());
    }

    @Test
    public void saveRefusesAValidJsonBlobWithNoMatchesKey() {
        // J17: a valid JSON object with no "matches" key at all used to parse as an
        // empty list, so a save wrote back only the new match. It is the wrong shape
        // (e.g. a single match object) and is corrupt in the same sense as "{corrupt".
        MapStore mapStore = new MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(NORMALIZED));
        assertNotNull(store.save(NORMALIZED.replace("\"id\":8658", "\"id\":1111")));
        assertEquals(2, store.count());
        // A single match object: exactly the shape parseMatch accepts as input.
        String singleMatch = "{\"id\":9999,\"events\":[]}";
        mapStore.map.put(StatsBombStore.KEY, singleMatch);
        assertEquals(0, store.count()); // reads still fail soft
        assertNull(store.save(NORMALIZED.replace("\"id\":8658", "\"id\":2222")));
        assertEquals(singleMatch, mapStore.map.get(StatsBombStore.KEY)); // blob untouched
        store.remove(8658);
        assertEquals(singleMatch, mapStore.map.get(StatsBombStore.KEY));
        // Any other valid object without the key is refused the same way.
        String wrongShape = "{\"v\":1,\"sessions\":[]}";
        mapStore.map.put(StatsBombStore.KEY, wrongShape);
        assertNull(store.save(NORMALIZED.replace("\"id\":8658", "\"id\":2222")));
        assertEquals(wrongShape, mapStore.map.get(StatsBombStore.KEY));
    }

    // Audit-fixes-data (4 Dec 2026, #11): the event carries the pass recipient, so a pass
    // network can be built from explicit passer -> receiver edges. A missing recipient is
    // "" — never an invented receiver.
    @Test
    public void passRecipientCarriedFromRawAndNormalizedShapes() throws Exception {
        StatsBombStore.Match raw = StatsBombStore.parseMatch(RAW);
        assertEquals("", raw.events.get(0).recipient); // RAW fixture pass has no recipient
        StatsBombStore.Event withRecipient = StatsBombStore.parseEvent(new JSONObject(
                "{\"id\":\"p9\",\"type\":{\"id\":30,\"name\":\"Pass\"},\"team\":{\"id\":1,\"name\":\"France\"},"
                + "\"player\":{\"id\":10,\"name\":\"Paul Pogba\"},\"location\":[60,40],"
                + "\"pass\":{\"recipient\":{\"id\":11,\"name\":\"N'Golo Kante\"},\"end_location\":[80,42]}}"));
        assertNotNull(withRecipient);
        assertEquals("N'Golo Kante", withRecipient.recipient);
        // Round-trip through the stored shape keeps it.
        StatsBombStore.Match saved = StatsBombStore.parseMatch(
                "{\"match\":{\"id\":8658},\"events\":["
                + "{\"id\":\"p9\",\"type\":\"Pass\",\"team\":\"France\",\"player\":\"Paul Pogba\","
                + "\"recipient\":\"N'Golo Kante\",\"x\":60,\"y\":40,\"endX\":80,\"endY\":42}]}");
        assertEquals("N'Golo Kante", saved.events.get(0).recipient);
        // A shot has no recipient, and fixedEvent copies the field.
        StatsBombStore.Event shot = StatsBombStore.parseEvent(new JSONObject(
                "{\"type\":\"Shot\",\"team\":\"France\",\"x\":105,\"y\":40}"));
        assertEquals("", shot.recipient);
        assertEquals("N'Golo Kante", StatsBombStore.fixedEvent(withRecipient, false).recipient);
    }
}
