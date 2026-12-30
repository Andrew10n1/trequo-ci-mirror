package com.pitchcraft.coach;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * FEAT-19 editorial graphics (transform lane 3, 11 Dec 2026): the data builders behind
 * {@link EditorialGraphicView} — cumulative xG from stored StatsBomb events, and the
 * pass network from the sample's compact passes. Pure Java: no Android runtime calls,
 * no Robolectric runner. The drawing itself is verified by reading the view back, not
 * by this test.
 */
public class EditorialGraphicTest {

    private static StatsBombStore.Event shot(int index, String team, int minute, double xg, boolean goal) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = index;
        e.type = "Shot";
        e.team = team;
        e.player = "Test Player";
        e.minute = minute;
        e.second = 0;
        e.x = 100.0;
        e.y = 40.0;
        e.xg = xg;
        e.outcome = goal ? "Goal" : "Saved";
        return e;
    }

    private static StatsBombStore.Event pass(int index, String team) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = index;
        e.type = "Pass";
        e.team = team;
        e.player = "Passer";
        e.minute = 1;
        e.x = 60.0;
        e.y = 40.0;
        return e;
    }

    @Test
    public void xgFromEvents_accumulatesInMatchOrderAndMarksGoals() {
        List<StatsBombStore.Event> events = Arrays.asList(
                shot(0, "FRA", 10, 0.50, false),
                shot(1, "FRA", 20, 0.30, true),
                shot(2, "CRO", 30, 0.10, false),
                pass(3, "FRA"));
        EditorialGraphicView.XgData data = EditorialGraphicView.xgFromEvents(events, "FRA", "CRO");
        assertEquals(2, data.focus.shots);
        assertEquals(1, data.focus.goals);
        assertEquals(0.80, data.focus.totalXg, 0.0001);
        assertTrue(data.focus.hasXg);
        // Kick-off point plus one point per shot.
        assertEquals(3, data.focus.points.size());
        assertEquals(0.0, data.focus.points.get(0).cumulative, 0.0001);
        assertEquals(0.50, data.focus.points.get(1).cumulative, 0.0001);
        assertEquals(0.80, data.focus.points.get(2).cumulative, 0.0001);
        assertTrue(!data.focus.points.get(1).goal);
        assertTrue(data.focus.points.get(2).goal);
        assertEquals(1, data.other.shots);
        assertEquals(0.10, data.other.totalXg, 0.0001);
    }

    @Test
    public void xgFromEvents_emptyFileIsAnEmptyGraphicNotAZeroLine() {
        EditorialGraphicView.XgData data = EditorialGraphicView.xgFromEvents(
                new ArrayList<StatsBombStore.Event>(), "FRA", "CRO");
        assertTrue(data.focus.isEmpty());
        assertTrue(data.other.isEmpty());
        assertEquals(0, data.focus.shots);
    }

    @Test
    public void xgFromEvents_nullEventsDegradeToEmpty() {
        EditorialGraphicView.XgData data = EditorialGraphicView.xgFromEvents(null, "FRA", "CRO");
        assertTrue(data.focus.isEmpty());
        assertTrue(data.other.isEmpty());
    }

    @Test
    public void xgFromEvents_shotsWithoutXgAreFlagged() {
        StatsBombStore.Event e = shot(0, "FRA", 10, 0.0, true);
        e.xg = null;
        EditorialGraphicView.XgData data = EditorialGraphicView.xgFromEvents(
                Arrays.asList(e), "FRA", "CRO");
        assertEquals(1, data.focus.shots);
        assertTrue(!data.focus.hasXg);
        assertEquals(0.0, data.focus.totalXg, 0.0001);
    }

    private static StudyMatchSample.Pass samplePass(String player, String team,
                                                    double x, double y, double endX, double endY,
                                                    boolean complete) {
        StudyMatchSample.Pass p = new StudyMatchSample.Pass();
        p.player = player;
        p.team = team;
        p.x = x;
        p.y = y;
        p.endX = endX;
        p.endY = endY;
        p.complete = complete;
        return p;
    }

    @Test
    public void networkFromSamplePasses_countsNearestTeammateLinks() {
        // A passes from (30, 40); B's average origin is (60, 40), C's is (90, 40).
        // Three complete A passes end near B, one ends near C, one incomplete ends near B.
        List<StudyMatchSample.Pass> passes = new ArrayList<>();
        passes.add(samplePass("B Player", "FRA", 60, 40, 61, 40, true));
        passes.add(samplePass("C Player", "FRA", 90, 40, 91, 40, true));
        passes.add(samplePass("A Player", "FRA", 30, 40, 58, 41, true));
        passes.add(samplePass("A Player", "FRA", 30, 40, 59, 39, true));
        passes.add(samplePass("A Player", "FRA", 30, 40, 61, 40, true));
        passes.add(samplePass("A Player", "FRA", 30, 40, 88, 40, true));
        passes.add(samplePass("A Player", "FRA", 30, 40, 60, 40, false));
        EditorialGraphicView.NetworkData net =
                EditorialGraphicView.networkFromSamplePasses(passes, "FRA");
        assertEquals(3, net.nodes.size());
        assertEquals(7, net.totalPasses);
        assertEquals(6, net.completePasses);
        assertTrue(net.approximated);
        // The incomplete pass links to nobody; the top link is A -> B, three times.
        assertEquals(2, net.edges.size());
        assertEquals("A Player", net.edges.get(0).from);
        assertEquals("B Player", net.edges.get(0).to);
        assertEquals(3, net.edges.get(0).count);
        assertEquals(1, net.edges.get(1).count);
        assertEquals(2, net.topThree().size());
    }

    @Test
    public void networkFromSamplePasses_passEndingNearNobodyLinksToNobody() {
        List<StudyMatchSample.Pass> passes = new ArrayList<>();
        passes.add(samplePass("A Player", "FRA", 10, 10, 11, 10, true));
        passes.add(samplePass("B Player", "FRA", 110, 70, 111, 70, true));
        // A passes far from B's origin, and vice versa: no link within 20 units.
        passes.add(samplePass("A Player", "FRA", 10, 10, 60, 40, true));
        EditorialGraphicView.NetworkData net =
                EditorialGraphicView.networkFromSamplePasses(passes, "FRA");
        assertEquals(2, net.nodes.size());
        assertTrue(net.edges.isEmpty());
    }

    @Test
    public void networkFromSamplePasses_emptyFileIsEmpty() {
        EditorialGraphicView.NetworkData net =
                EditorialGraphicView.networkFromSamplePasses(new ArrayList<StudyMatchSample.Pass>(), "FRA");
        assertTrue(net.isEmpty());
        assertTrue(net.edges.isEmpty());
        assertEquals(0, net.totalPasses);
    }

    @Test
    public void surname_takesTheLastWord() {
        assertEquals("Pogba", EditorialGraphicView.surname("Paul Pogba"));
        assertEquals("Mbappe", EditorialGraphicView.surname("Kylian Mbappe"));
        assertEquals("Modric", EditorialGraphicView.surname("Modric"));
        assertEquals("", EditorialGraphicView.surname(""));
        assertEquals("", EditorialGraphicView.surname(null));
    }

    @Test
    public void formatXg_twoDecimals() {
        assertEquals("1.10", EditorialGraphicView.formatXg(1.1));
        assertEquals("0.00", EditorialGraphicView.formatXg(0.0));
    }
}
