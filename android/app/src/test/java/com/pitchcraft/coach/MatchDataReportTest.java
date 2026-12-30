package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.json.JSONArray;
import org.json.JSONObject;

/** The match-data read: band arithmetic, the small-log caution, and clips staying with their match. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchDataReportTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    @Test
    public void bandsCountFromMinutesLogged() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("press", "us", "middle", 1));
        events.add(new MatchDataReport.Event("press", "us", "middle", 15));
        events.add(new MatchDataReport.Event("press", "them", "middle", 16));
        events.add(new MatchDataReport.Event("press", "us", "middle", 90));
        events.add(new MatchDataReport.Event("press", "us", "middle", 120));
        MatchDataReport r = MatchDataReport.of(events);
        assertEquals(2, r.bandCounts[0][0]);
        assertEquals(1, r.bandCounts[1][1]);
        // 90 and stoppage-time minutes both sit in the last band rather than falling off the spread.
        assertEquals(2, r.bandCounts[5][0]);
        assertEquals(0, r.unknownMinute);
        assertEquals("0–15 min · 2 · 0", r.bandLine(0));
        assertNull(r.bandLine(2));
    }

    @Test
    public void minuteZeroIsUnknownNotFirstBand() {
        MatchDataReport r = MatchDataReport.of(java.util.Collections.singletonList(
                new MatchDataReport.Event("press", "us", "middle", 0)));
        assertEquals(1, r.unknownMinute);
        assertEquals(0, r.bandCounts[0][0]);
        assertNull(r.bandLine(0));
    }

    @Test
    public void smallLogSaysSoInsteadOfReadingAPattern() {
        MatchDataReport r = MatchDataReport.of(java.util.Collections.singletonList(
                new MatchDataReport.Event("press", "us", "middle", 10)));
        assertFalse(r.steady());
        assertTrue(r.caution().contains("question"));
        assertTrue(r.reads().get(r.reads().size() - 1).contains("logged"));
    }

    @Test
    public void emptyLogReadsAsNothingToRead() {
        MatchDataReport r = MatchDataReport.of(new ArrayList<>());
        assertEquals(0, r.n);
        assertEquals(1, r.reads().size());
        assertTrue(r.reads().get(0).toLowerCase().contains("nothing to read"));
        assertEquals(-1, r.busiestBand());
    }

    @Test
    public void strongSpreadIsRaisedAsAQuestion() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        for (int i = 0; i < 8; i++) events.add(new MatchDataReport.Event("press", "us", "middle", 70));
        for (int i = 0; i < 2; i++) events.add(new MatchDataReport.Event("press", "them", "middle", 5));
        MatchDataReport r = MatchDataReport.of(events);
        List<String> reads = r.reads();
        assertEquals(4, r.busiestBand());
        boolean asked = false;
        for (String read : reads) if (read.contains("busiest in the 60–75 band") && read.endsWith("?")) asked = true;
        assertTrue(asked);
    }

    @Test
    public void topTypeIsPerSideAndCountsAreExact() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("Press", "us", "middle", 5));
        events.add(new MatchDataReport.Event("Duel", "us", "middle", 6));
        events.add(new MatchDataReport.Event("Press", "them", "middle", 7));
        events.add(new MatchDataReport.Event("Press", "them", "middle", 8));
        MatchDataReport r = MatchDataReport.of(events);
        assertEquals("press", r.topType("us"));
        assertEquals("press", r.topType("them"));
        assertEquals(1, r.countOf("press", "us"));
        assertEquals(2, r.countOf("PRESS", "them"));
        assertEquals(2, r.usTotal);
        assertEquals(2, r.themTotal);
    }

    @Test
    public void fromEventsReadsTheStoredShape() throws Exception {
        JSONArray arr = new JSONArray();
        JSONObject e = new JSONObject();
        e.put("type", "press");
        e.put("team", "us");
        e.put("zone", "attacking third");
        e.put("minute", 44);
        arr.put(e);
        MatchDataReport r = MatchDataReport.fromEvents(arr);
        assertEquals(1, r.n);
        assertEquals(1, r.zonesUs[2]);
        assertEquals(1, MatchDataReport.of(java.util.Collections.singletonList(new MatchDataReport.Event("x", "us", "middle", 44))).bandCounts[2][0]);
    }

    @Test
    public void clipsStayWithTheMatchTheyWereSavedAgainst() {
        MapStore map = new MapStore();
        MatchClipStore store = new MatchClipStore(map);
        MatchClipStore.Clip saved = store.add("Their second goal", "content://video/2", 63,
                new java.util.HashSet<>(java.util.Arrays.asList("e1", "e2")));
        assertNotNull(saved);
        assertEquals(1, store.count());

        assertEquals(1, store.forMatch(new java.util.HashSet<>(java.util.Arrays.asList("e2", "e9"))).size());
        assertEquals(0, store.forMatch(new java.util.HashSet<>(java.util.Arrays.asList("other"))).size());
        assertEquals(0, store.forMatch(new java.util.HashSet<>()).size());

        store.remove(saved.id);
        assertEquals(0, store.count());
    }

    @Test
    public void clipStoreRejectsEmptyUrisAndUnreadableJson() {
        MatchClipStore store = new MatchClipStore(new MapStore());
        assertNull(store.add("label", "  ", 10, new java.util.HashSet<>()));
        assertEquals(0, MatchClipStore.parse("{\"clips\":[{\"id\":\"a\"}]}").size());
        assertEquals(0, MatchClipStore.parse("nope").size());
        assertEquals("Their second goal · 63:00", MatchClipStore.line(
                MatchClipStore.parse("{\"clips\":[{\"id\":\"a\",\"uri\":\"content://v\",\"label\":\"Their second goal\",\"minute\":63}]}").get(0)));
    }

    // Chunk E (#19: the event a clip illustrates).

    @Test
    public void clipEventIdRoundTripsAndOldClipsReadAsEmpty() throws Exception {
        MapStore map = new MapStore();
        MatchClipStore store = new MatchClipStore(map);
        String eventId = MatchReviewEngine.eventId(1_700_000_000_000L,
                new JSONObject().put("type", "Goal").put("team", "us").put("minute", 63));
        MatchClipStore.Clip c = store.add("Flick", "content://x/clip.mp4", 63,
                new java.util.HashSet<>(java.util.Arrays.asList("e1")), eventId);
        assertNotNull(c);
        assertEquals(eventId, c.eventId);
        MatchClipStore reloaded = new MatchClipStore(map);
        assertEquals(eventId, reloaded.all().get(0).eventId);
        // A clip written before eventId existed (no "event" key) reads as "".
        map.put(MatchClipStore.KEY, "{\"v\":1,\"clips\":[{\"id\":\"old\",\"label\":\"Old\",\"uri\":\"content://x/old.mp4\",\"minute\":10,\"ids\":[]}]}");
        MatchClipStore legacy = new MatchClipStore(map);
        assertEquals(1, legacy.all().size());
        assertEquals("", legacy.all().get(0).eventId);
        // The 4-arg add still works and stores "".
        assertEquals("", store.add("Plain", "content://x/p.mp4", 0,
                new java.util.HashSet<>(java.util.Arrays.asList("e1"))).eventId);
    }

    @Test
    public void matchIdsSkipEventsWithNoTimestamp() throws Exception {
        JSONArray arr = new JSONArray();
        JSONObject timed = new JSONObject();
        timed.put("time", 1000L);
        timed.put("type", "press");
        arr.put(timed);
        JSONObject untimed = new JSONObject();
        untimed.put("type", "press");
        arr.put(untimed);
        Set<String> ids = MatchLabData.matchIds(arr);
        assertEquals(1, ids.size());
        assertTrue(ids.contains(MatchReviewEngine.eventId(1000L, timed)));
    }

    // Chunk C (#10 xG as a computed quantity, #22 zone derived from x).

    @Test
    public void xgSumsPerTeamAndHalfCountShotsAndGoalsOnly() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 20, 0.25));
        events.add(new MatchDataReport.Event("goal", "us", "attacking third", 37, 0.78));
        events.add(new MatchDataReport.Event("shot", "them", "attacking third", 68, 0.56));
        events.add(new MatchDataReport.Event("shot", "them", "attacking third", 50, 0.10));
        events.add(new MatchDataReport.Event("pass", "us", "middle third", 10, 0.50));
        MatchDataReport r = MatchDataReport.of(events);
        assertTrue(r.hasXg());
        assertEquals(1.03, r.xg("us"), 0.001);
        assertEquals(0.66, r.xg("them"), 0.001);
        assertEquals(1.03, r.xg("us", 1), 0.001);
        assertEquals(0.0, r.xg("them", 1), 0.001);
        assertEquals(0.0, r.xg("us", 2), 0.001);
        assertEquals(0.66, r.xg("them", 2), 0.001);
    }

    @Test
    public void cumulativeXgByMinuteIsSortedAndCumulative() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("shot", "them", "attacking third", 68, 0.56));
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 20, 0.25));
        events.add(new MatchDataReport.Event("goal", "us", "attacking third", 37, 0.78));
        MatchDataReport r = MatchDataReport.of(events);
        List<MatchDataReport.XgPoint> curve = r.cumulativeXgByMinute();
        assertEquals(3, curve.size());
        assertEquals(20, curve.get(0).minute);
        assertEquals(0.25, curve.get(0).us, 0.001);
        assertEquals(0.0, curve.get(0).them, 0.001);
        assertEquals(37, curve.get(1).minute);
        assertEquals(1.03, curve.get(1).us, 0.001);
        assertEquals(68, curve.get(2).minute);
        assertEquals(1.03, curve.get(2).us, 0.001);
        assertEquals(0.56, curve.get(2).them, 0.001);
    }

    @Test
    public void xgReadIsLabelledProviderXgAndAbsentWithoutShots() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 20, 0.25));
        MatchDataReport r = MatchDataReport.of(events);
        boolean labelled = false;
        for (String read : r.reads()) if (read.contains("StatsBomb provider xG")) labelled = true;
        assertTrue(labelled);

        MatchDataReport plain = MatchDataReport.of(java.util.Collections.singletonList(
                new MatchDataReport.Event("press", "us", "middle", 10)));
        assertFalse(plain.hasXg());
        for (String read : plain.reads()) assertFalse(read.contains("xG"));
    }

    @Test
    public void negativeXgIsNeverCounted() {
        MatchDataReport r = MatchDataReport.of(java.util.Collections.singletonList(
                new MatchDataReport.Event("shot", "us", "attacking third", 20, -0.5)));
        assertFalse(r.hasXg());
        assertEquals(0.0, r.xg("us"), 0.001);
        assertEquals(0, r.cumulativeXgByMinute().size());
    }

    @Test
    public void unusableXgIsNeverCountedOrClamped() {
        // 1.5 must not enter the total (nor clamp to 1.00 in the range),
        // Infinity must not poison it; both join the no-xG bucket that
        // the reading counts outside the totals. Only 0.25 is usable.
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 20, 1.5));
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 30,
                Double.POSITIVE_INFINITY));
        events.add(new MatchDataReport.Event("goal", "us", "attacking third", 40, 0.25));
        MatchDataReport r = MatchDataReport.of(events);
        assertEquals(0.25, r.xg("us"), 0.001);
        assertEquals(1, r.cumulativeXgByMinute().size());
        assertEquals(2, r.shotsWithoutXgUs);
        AnalysisConfidence.XgSum sum = r.xgUncertainty("us");
        assertEquals(1, sum.shots);
        assertEquals(0.25, sum.sum, 1e-9);
        assertEquals(1, r.xgCalibration().n);
    }

    @Test
    public void zoneDerivedFromXWhenMissing() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("type", "pass").put("team", "us").put("x", 90).put("minute", 10));
        arr.put(new JSONObject().put("type", "pass").put("team", "us").put("x", 10).put("minute", 20));
        arr.put(new JSONObject().put("type", "pass").put("team", "us").put("x", 50).put("minute", 30));
        MatchDataReport r = MatchDataReport.fromEvents(arr);
        assertEquals(1, r.zonesUs[2]);
        assertEquals(1, r.zonesUs[0]);
        assertEquals(1, r.zonesUs[1]);
    }

    @Test
    public void loggedZoneIsNeverOverwrittenByX() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("type", "pass").put("team", "us").put("zone", "Defensive third").put("x", 90).put("minute", 10));
        MatchDataReport r = MatchDataReport.fromEvents(arr);
        assertEquals(1, r.zonesUs[0]);
        assertEquals(0, r.zonesUs[2]);
    }

    @Test
    public void x90EventsShowAnAttackingThirdCluster() throws Exception {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < 3; i++) {
            arr.put(new JSONObject().put("type", "pass").put("team", "us").put("x", 90).put("minute", 10 + i));
        }
        MatchDataReport r = MatchDataReport.fromEvents(arr);
        assertEquals(3, r.zonesUs[2]);
        boolean clustered = false;
        for (String read : r.reads()) if (read.contains("attacking third") && read.contains("3 of 3")) clustered = true;
        assertTrue(clustered);
    }

    @Test
    public void zoneFromXMatchesJsThirds() {
        assertEquals("Defensive third", MatchDataReport.zoneFromX(0));
        assertEquals("Defensive third", MatchDataReport.zoneFromX(33));
        assertEquals("Middle third", MatchDataReport.zoneFromX(34));
        assertEquals("Middle third", MatchDataReport.zoneFromX(66));
        assertEquals("Attacking third", MatchDataReport.zoneFromX(67));
        assertEquals("Attacking third", MatchDataReport.zoneFromX(100));
        assertEquals("", MatchDataReport.zoneFromX(-1));
        assertEquals("", MatchDataReport.zoneFromX(101));
        assertEquals("", MatchDataReport.zoneFromX(Double.NaN));
    }

    @Test
    public void fromEventsReadsXg() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("type", "shot").put("team", "us").put("zone", "attacking third").put("minute", 20).put("xg", 0.25));
        MatchDataReport r = MatchDataReport.fromEvents(arr);
        assertEquals(0.25, r.xg("us"), 0.001);
        assertTrue(r.hasXg());
    }

    // Chunk D (#11 pass networks).

    @Test
    public void passNetworkCountsExplicitPairsOnly() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 5, 0, "7", "10"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 12, 0, "7", "10"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 20, 0, "7", "10"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 25, 0, "7", "9"));
        events.add(new MatchDataReport.Event("Line break", "us", "middle third", 30, 0, "10", "7"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 33, 0, "9", "10"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 40, 0, "7", ""));
        events.add(new MatchDataReport.Event("Shot", "us", "attacking third", 44, 0.25, "7", "10"));
        events.add(new MatchDataReport.Event("Key pass", "them", "middle third", 50, 0, "7", "10"));
        MatchDataReport.PassNetwork net = MatchDataReport.passNetwork(events, "us");
        assertEquals(4, net.edges.size());
        assertEquals("7", net.edges.get(0).from);
        assertEquals("10", net.edges.get(0).to);
        assertEquals(3, net.edges.get(0).count);
        assertEquals(2, net.top.get("7").size());
        assertEquals("10", net.top.get("7").get(0).to);
        assertEquals(3, net.top.get("7").get(0).count);
        assertEquals("9", net.top.get("7").get(1).to);
        // The receiver-less pass and the shot add no edge; the opponent's pass is not ours.
        // Node 7 counts every link-type event it is in, including the receiver-less one.
        int seven = -1;
        for (MatchDataReport.PassNode n : net.nodes) if ("7".equals(n.player)) seven = n.count;
        assertEquals(6, seven);
    }

    @Test
    public void passNetworkOldEventsAreNodesWithoutEdges() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 5, 0, "7", ""));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 6, 0, "10", ""));
        MatchDataReport.PassNetwork net = MatchDataReport.passNetwork(events, "us");
        assertEquals(2, net.nodes.size());
        assertTrue(net.edges.isEmpty());
        assertTrue(net.top.isEmpty());
    }

    @Test
    public void passNetworkTopIsCappedAtThree() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 1, 0, "7", "10"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 2, 0, "7", "10"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 3, 0, "7", "9"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 4, 0, "7", "8"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 5, 0, "7", "6"));
        events.add(new MatchDataReport.Event("Key pass", "us", "middle third", 6, 0, "7", "5"));
        MatchDataReport.PassNetwork net = MatchDataReport.passNetwork(events, "us");
        assertEquals(3, net.top.get("7").size());
        assertEquals("10", net.top.get("7").get(0).to);
        assertEquals(2, net.top.get("7").get(0).count);
    }

    @Test
    public void fromEventsReadsPasserAndReceiver() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("type", "Key pass").put("team", "us").put("zone", "middle third")
                .put("minute", 10).put("player", "7").put("receiver", "10"));
        arr.put(new JSONObject().put("type", "Shot").put("team", "us").put("zone", "attacking third")
                .put("minute", 20).put("player", "7").put("receiver", "10"));
        MatchDataReport.PassNetwork net = MatchDataReport.passNetwork(arr, "us");
        assertEquals(1, net.edges.size());
        assertEquals("7", net.edges.get(0).from);
        assertEquals("10", net.edges.get(0).to);
    }

    // Chunk E (#18 vs-last-match delta).

    @Test
    public void readsWithPreviousSummaryAddsVsLastMatchDelta() {
        MatchHistoryStore.Summary prev = new MatchHistoryStore.Summary();
        prev.opponent = "Rovers";
        prev.at = 1796299200000L; // noon UTC, 3 Dec 2026
        prev.shotsUs = 2;
        prev.xgUs = 0.0;
        prev.goalsUs = 0;
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 20, 0.25));
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 30, 0.25));
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 40, 0.25));
        events.add(new MatchDataReport.Event("goal", "us", "attacking third", 50, 0.5));
        MatchDataReport r = MatchDataReport.of(events);
        List<String> reads = r.reads(prev);
        String delta = reads.get(reads.size() - 1);
        assertTrue(delta.contains("vs last match (vs Rovers"));
        assertTrue(delta.contains("Dec 2026"));
        assertTrue(delta.contains("shots you 2 → 4 (+2)"));
        assertTrue(delta.contains("xG you 0.00 → 1.25 (+1.25)"));
        assertTrue(delta.contains("goals you 0 → 1 (+1)"));
    }

    @Test
    public void readsWithNullPreviousIsThePlainRead() {
        MatchDataReport r = MatchDataReport.of(java.util.Collections.singletonList(
                new MatchDataReport.Event("press", "us", "middle", 10)));
        assertEquals(r.reads(), r.reads(null));
    }
}
