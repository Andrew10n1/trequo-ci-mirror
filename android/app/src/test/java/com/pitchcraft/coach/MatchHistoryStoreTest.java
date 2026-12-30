package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Cross-match history (#18): summaries, trends, opponent cards, corrupt-blob refusal. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchHistoryStoreTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static MatchDataReport report(String... specs) {
        // specs: "type:team:zone:minute[:xg]" — e.g. "shot:us:attacking third:20:0.25"
        List<MatchDataReport.Event> events = new ArrayList<>();
        for (String spec : specs) {
            String[] p = spec.split(":");
            double xg = p.length > 4 ? Double.parseDouble(p[4]) : 0;
            events.add(new MatchDataReport.Event(p[0], p[1], p[2], Integer.parseInt(p[3]), xg));
        }
        return MatchDataReport.of(events);
    }

    @Test
    public void archiveBuildsTheSummaryFromTheReport() {
        MatchHistoryStore store = new MatchHistoryStore(new MapStore());
        MatchHistoryStore.Summary s = store.archive(
                report("shot:us:attacking third:20:0.25", "goal:us:attacking third:37:0.78",
                        "shot:them:attacking third:68:0.56", "pass:us:middle third:10"),
                "Rovers", "Press their left back", 1000L);
        assertNotNull(s);
        assertEquals(4, s.n);
        assertEquals(1, s.goalsUs);
        assertEquals(0, s.goalsThem);
        assertEquals(2, s.shotsUs);
        assertEquals(1, s.shotsThem);
        assertEquals(1.03, s.xgUs, 0.001);
        assertEquals(0.56, s.xgThem, 0.001);
        assertEquals(2, s.zonesUs[2]);
        assertEquals(1, s.zonesUs[1]);
        assertEquals("Rovers", s.opponent);
        assertEquals("Press their left back", s.note);
        assertEquals(1, store.all().size());
        assertEquals(s.at, store.last().at);
    }

    @Test
    public void emptyReportArchivesNothing() {
        MatchHistoryStore store = new MatchHistoryStore(new MapStore());
        assertNull(store.archive(MatchDataReport.of(new ArrayList<>()), "Rovers", "", 1000L));
        assertNull(store.archive(null, "Rovers", "", 1000L));
        assertEquals(0, store.all().size());
    }

    @Test
    public void trendListsTheSameMetricAcrossMatches() {
        MapStore map = new MapStore();
        MatchHistoryStore store = new MatchHistoryStore(map);
        store.archive(report("shot:us:middle third:10", "shot:us:middle third:20"), "A", "", 1000L);
        store.archive(report("shot:us:middle third:10"), "B", "", 2000L);
        List<MatchHistoryStore.TrendPoint> trend = store.trend("shotsUs");
        assertEquals(2, trend.size());
        assertEquals(2.0, trend.get(0).value, 0.001);
        assertEquals("A", trend.get(0).opponent);
        assertEquals(1.0, trend.get(1).value, 0.001);
        assertTrue(store.trend("nonsense").isEmpty());
        assertTrue(store.trend(null).isEmpty());
    }

    @Test
    public void opponentCardReusesTheLatestScoutNote() {
        MatchHistoryStore store = new MatchHistoryStore(new MapStore());
        store.archive(report("goal:us:middle third:10", "goal:them:middle third:20"), "Rovers", "first note", 1000L);
        store.archive(report("goal:us:middle third:10", "goal:us:middle third:20"), "Rovers", "second note", 2000L);
        store.archive(report("goal:them:middle third:10"), "Others", "", 3000L);
        MatchHistoryStore.OpponentCard card = store.opponentCard("rovers");
        assertNotNull(card);
        assertEquals(2, card.matches);
        assertEquals(1, card.wins);
        assertEquals(1, card.draws);
        assertEquals(0, card.losses);
        assertEquals("W 2-0", card.lastResult);
        assertEquals("second note", card.latestNote);
        assertNull(store.opponentCard("Nobody"));
        assertNull(store.opponentCard(""));
        assertNull(store.opponentCard(null));
    }

    @Test
    public void corruptHistoryIsNeverOverwritten() {
        MapStore map = new MapStore();
        map.put(MatchHistoryStore.KEY, "not json {");
        MatchHistoryStore store = new MatchHistoryStore(map);
        assertTrue(store.all().isEmpty());
        assertNull(store.archive(report("shot:us:middle third:10"), "Rovers", "", 1000L));
        assertEquals("not json {", map.get(MatchHistoryStore.KEY, ""));
    }

    @Test
    public void roundTripKeepsZonesAndNote() {
        MapStore map = new MapStore();
        MatchHistoryStore store = new MatchHistoryStore(map);
        store.archive(report("shot:us:attacking third:20:0.25"), "Rovers", "note", 1000L);
        MatchHistoryStore reloaded = new MatchHistoryStore(map);
        assertEquals(1, reloaded.all().size());
        assertEquals("note", reloaded.last().note);
        assertEquals(1, reloaded.last().zonesUs[2]);
        assertEquals(0.25, reloaded.last().xgUs, 0.001);
    }
}
