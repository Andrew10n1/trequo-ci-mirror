package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * The StatsBomb → report adapter: mapping, the fixed-pitch flip, heat zones, and the
 * data-check facts shape. The adapter must reuse MatchDataReport's arithmetic, never
 * recompute it — so these tests pin the translation, and the report behaviour itself stays
 * covered by MatchDataReportTest. Events are built through Lane 1's StatsBombStore parser,
 * the same parser the app reads stored matches with.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombReportAdapterTest {

    private static JSONObject rawEvent(String id, String type, String team, int minute,
            double x, double y) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("type", new JSONObject().put("name", type));
        o.put("team", new JSONObject().put("name", team));
        o.put("period", minute > 45 ? 2 : 1);
        o.put("minute", minute);
        o.put("second", 0);
        o.put("location", new JSONArray().put(x).put(y));
        return o;
    }

    private static JSONObject rawPass(String id, String team, int minute, double x, double y,
            double endX, double endY) throws Exception {
        JSONObject o = rawEvent(id, "Pass", team, minute, x, y);
        o.put("pass", new JSONObject().put("end_location", new JSONArray().put(endX).put(endY)));
        return o;
    }

    private static JSONObject rawShot(String id, String team, int minute, double x, double y,
            String outcome) throws Exception {
        JSONObject o = rawEvent(id, "Shot", team, minute, x, y);
        o.put("shot", new JSONObject().put("outcome", new JSONObject().put("name", outcome)));
        return o;
    }

    private static List<StatsBombStore.Event> threeEvents() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(rawPass("p1", "Arsenal", 10, 30, 40, 60, 35));
        arr.put(rawShot("s1", "Arsenal", 23, 102, 40, "Goal"));
        arr.put(rawShot("s2", "Chelsea", 80, 95, 30, "Saved"));
        java.util.List<StatsBombStore.Event> out = new java.util.ArrayList<>();
        for (int i = 0; i < arr.length(); i++) out.add(StatsBombStore.parseEvent(arr.optJSONObject(i)));
        return out;
    }

    @Test
    public void pitchMappingUsesTheHundredBySixtySpace() {
        assertEquals(100f, StudyPitchView.toPitchX(120), 0.001f);
        assertEquals(60f, StudyPitchView.toPitchY(80), 0.001f);
        assertEquals(50f, StudyPitchView.toPitchX(60), 0.001f);
        assertEquals(30f, StudyPitchView.toPitchY(40), 0.001f);
    }

    @Test
    public void awayTeamPointsFlipOntoTheFixedPitch() {
        double[] flipped = StatsBombStore.fixedPoint(120.0, 80.0, true);
        assertEquals(0.0, flipped[0], 0.001);
        assertEquals(0.0, flipped[1], 0.001);
        double[] kept = StatsBombStore.fixedPoint(120.0, 80.0, false);
        assertEquals(120.0, kept[0], 0.001);
        assertEquals(80.0, kept[1], 0.001);
    }

    @Test
    public void focusTeamReadsAsUsAndGoalsCountOnce() throws Exception {
        List<StatsBombStore.Event> events = threeEvents();
        MatchDataReport r = StatsBombReportAdapter.reportFor(events, "Arsenal");
        assertEquals(3, r.n);
        assertEquals(2, r.usTotal);
        assertEquals(1, r.themTotal);
        // The goal counts as "goal", not as both "goal" and "shot".
        assertEquals(1, r.countOf("goal", "us"));
        assertEquals(0, r.countOf("shot", "us"));
        assertEquals(1, r.countOf("shot", "them"));
        assertEquals(1, r.countOf("pass", "us"));
        assertFalse(r.steady());
        assertTrue(r.caution().contains("question"));
    }

    @Test
    public void bandsAndThirdsComeFromMinuteAndRawX() throws Exception {
        List<StatsBombStore.Event> events = threeEvents();
        MatchDataReport r = StatsBombReportAdapter.reportFor(events, "Arsenal");
        assertEquals(1, r.bandCounts[0][0]); // minute 10, us
        assertEquals(1, r.bandCounts[1][0]); // minute 23, us
        assertEquals(1, r.bandCounts[5][1]); // minute 80, them
        // Raw x is read in the possessing team's frame: x=30 defensive, x=102/95 attacking.
        assertEquals(1, r.zonesUs[0]);
        assertEquals(1, r.zonesUs[2]);
        assertEquals(1, r.zonesThem[2]);
    }

    @Test
    public void metaEventsAreSkippedByTheStoreParser() throws Exception {
        JSONObject meta = new JSONObject();
        meta.put("id", "m1");
        meta.put("type", new JSONObject().put("name", "Starting XI"));
        meta.put("team", new JSONObject().put("name", "Arsenal"));
        meta.put("minute", 0);
        assertNull(StatsBombStore.parseEvent(meta));
    }

    @Test
    public void eventWithoutLocationHasNoThird() throws Exception {
        JSONObject noLoc = new JSONObject();
        noLoc.put("id", "nl1");
        noLoc.put("type", new JSONObject().put("name", "Carry"));
        noLoc.put("team", new JSONObject().put("name", "Arsenal"));
        noLoc.put("minute", 5);
        StatsBombStore.Event e = StatsBombStore.parseEvent(noLoc);
        assertNotNull(e);
        assertEquals("", StatsBombReportAdapter.zoneFor(e));
        MatchDataReport r = StatsBombReportAdapter.reportFor(java.util.Collections.singletonList(e), "Arsenal");
        assertEquals(1, r.n);
        assertEquals(0, r.zonesUs[0] + r.zonesUs[1] + r.zonesUs[2]);
    }

    @Test
    public void heatZonesAreSixByFourOverTheFocusTeam() throws Exception {
        List<StatsBombStore.Event> events = threeEvents();
        List<StatsBombStore.HeatCell> grid = StatsBombStore.heatZones(events, "Arsenal");
        assertEquals(24, grid.size());
        int total = 0;
        for (StatsBombStore.HeatCell c : grid) total += c.count;
        assertEquals(2, total);
    }

    @Test
    public void dataCheckFactsMatchTheReviewShape() throws Exception {
        List<StatsBombStore.Event> events = threeEvents();
        JSONObject facts = new StatsBombDataCheck().factsFor(events, "Arsenal");
        assertEquals(3, facts.getInt("n"));
        assertEquals(1, facts.getJSONObject("us").getInt("goal"));
        assertEquals(0, facts.getJSONObject("us").getInt("shot"));
        assertEquals(1, facts.getJSONObject("them").getInt("shot"));
        assertEquals(1, facts.getJSONObject("us").getInt("pass"));
        assertEquals(1, facts.getJSONObject("zones").getJSONObject("us").getInt("defensive"));
        assertEquals(1, facts.getJSONObject("zones").getJSONObject("us").getInt("attacking"));
        assertFalse(facts.getBoolean("enough"));
        assertTrue(facts.getString("caution").contains("steadier picture"));
        assertEquals(3, facts.getJSONArray("ids").length());
        assertEquals("s1", facts.getJSONArray("ids").getString(1));
    }

    @Test
    public void providerXgRidesWithShotsAndOnlyShots() throws Exception {
        JSONArray arr = new JSONArray();
        JSONObject goal = rawShot("g1", "Arsenal", 37, 108, 40, "Goal");
        goal.getJSONObject("shot").put("statsbomb_xg", 0.7835);
        JSONObject saved = rawShot("s1", "Chelsea", 68, 105, 30, "Saved");
        saved.getJSONObject("shot").put("statsbomb_xg", 0.563);
        JSONObject pass = rawPass("p1", "Arsenal", 10, 30, 40, 60, 35);
        pass.getJSONObject("pass").put("statsbomb_xg", 0.5);
        arr.put(goal);
        arr.put(saved);
        arr.put(pass);
        java.util.List<StatsBombStore.Event> events = new java.util.ArrayList<>();
        for (int i = 0; i < arr.length(); i++) events.add(StatsBombStore.parseEvent(arr.optJSONObject(i)));
        MatchDataReport r = StatsBombReportAdapter.reportFor(events, "Arsenal");
        assertEquals(0.7835, r.xg("us"), 0.001);
        assertEquals(0.563, r.xg("them"), 0.001);
        assertTrue(r.hasXg());
        boolean labelled = false;
        for (String read : r.reads()) if (read.contains("StatsBomb provider xG")) labelled = true;
        assertTrue(labelled);
    }

    @Test
    public void statsBombPassesCarryPasserAndRecipientIntoTheNetwork() throws Exception {
        JSONArray arr = new JSONArray();
        JSONObject p1 = rawPass("p1", "Arsenal", 10, 30, 40, 60, 35);
        p1.put("player", new JSONObject().put("name", "Paul Pogba"));
        p1.getJSONObject("pass").put("recipient", new JSONObject().put("name", "N'Golo Kanté"));
        JSONObject p2 = rawPass("p2", "Arsenal", 12, 60, 35, 80, 40);
        p2.put("player", new JSONObject().put("name", "Paul Pogba"));
        p2.getJSONObject("pass").put("recipient", new JSONObject().put("name", "N'Golo Kanté"));
        JSONObject p3 = rawPass("p3", "Arsenal", 15, 30, 40, 60, 35);
        p3.put("player", new JSONObject().put("name", "Paul Pogba"));
        arr.put(p1);
        arr.put(p2);
        arr.put(p3);
        java.util.List<StatsBombStore.Event> events = new java.util.ArrayList<>();
        for (int i = 0; i < arr.length(); i++) events.add(StatsBombStore.parseEvent(arr.optJSONObject(i)));
        MatchDataReport.PassNetwork net = MatchDataReport.passNetwork(
                StatsBombReportAdapter.toReportEvents(events, "Arsenal"), "us");
        assertEquals(1, net.edges.size());
        assertEquals("Paul Pogba", net.edges.get(0).from);
        assertEquals("N'Golo Kanté", net.edges.get(0).to);
        assertEquals(2, net.edges.get(0).count);
        // The third pass has no recipient: its passer is a node, but it adds no edge.
        assertEquals(2, net.nodes.size());
    }
}
