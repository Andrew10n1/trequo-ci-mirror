package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * K16 siblings (video-data-study, 2026-12-04): the same unguarded
 * {@code team.equals(e.team)} the K16 fix closed in {@code carries()}/{@code xgContext()}/
 * {@code passMap()}/{@code shotMap()} remained in {@code pressures()},
 * {@code passNetwork()} and {@code heatZones()}. A null team must degrade to
 * empty / no-match, never NPE.
 *
 * <p>Plain JVM, no Android classes: the events are built directly (same package, so the
 * package-private {@link StatsBombStore.Event} fields are settable) and none of the
 * methods under test touches {@code android.util.Log}. Written, not run: no Java/Android
 * toolchain here, no compile / test / CI / device verification.
 */
public class StatsBombNullTeamTest {

    /** One France pass + its receipt (so the network has an edge), one France pressure,
     *  one Croatia pressure — all located, so a real team sees non-empty results. */
    static List<StatsBombStore.Event> events() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(event(1, "Pass", "France", "Paul Pogba", 60.0, 40.0, 80.0, 42.0));
        events.add(event(2, "Ball Receipt*", "France", "Antoine Griezmann", 80.0, 42.0, null, null));
        events.add(event(3, "Pressure", "France", "N'Golo Kanté", 60.0, 40.0, null, null));
        events.add(event(4, "Pressure", "Croatia", "Luka Modric", 30.0, 20.0, null, null));
        return events;
    }

    static StatsBombStore.Event event(int index, String type, String team, String player,
            Double x, Double y, Double endX, Double endY) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = index;
        e.period = 1;
        e.minute = 1;
        e.second = 0;
        e.type = type;
        e.team = team;
        e.player = player;
        e.x = x;
        e.y = y;
        e.endX = endX;
        e.endY = endY;
        return e;
    }

    @Test
    public void fixtureIsLiveForARealTeam() {
        // Guards against a vacuous fixture: the null-team asserts below must be
        // degradation, not an empty fixture returning empty for every team.
        assertEquals(1, StatsBombAnalysis.pressures(events(), "France").size());
        assertEquals(1, StatsBombAnalysis.pressures(events(), "Croatia").size());
        StatsBombAnalysis.PassNetwork network = StatsBombAnalysis.passNetwork(events(), "France");
        assertEquals(1, network.nodes.size());
        assertEquals(1, network.edges.size());
        assertEquals(3, totalHeat(StatsBombStore.heatZones(events(), "France")));
    }

    @Test
    public void pressuresWithNullTeamReturnsEmpty() {
        assertTrue(StatsBombAnalysis.pressures(events(), null).isEmpty());
        assertTrue(StatsBombAnalysis.topPressers(events(), null, 5).isEmpty());
    }

    @Test
    public void passNetworkWithNullTeamReturnsEmptyNetwork() {
        StatsBombAnalysis.PassNetwork network = StatsBombAnalysis.passNetwork(events(), null);
        assertTrue(network.nodes.isEmpty());
        assertTrue(network.edges.isEmpty());
        assertTrue(network.reading().contains("No completed pass link"));
    }

    @Test
    public void heatZonesWithNullTeamReturnsZeroGrid() {
        List<StatsBombStore.HeatCell> zones = StatsBombStore.heatZones(events(), null);
        assertEquals(24, zones.size()); // 6 columns x 4 rows, still a whole pitch
        assertEquals(0, totalHeat(zones));
        double share = 0.0;
        for (StatsBombStore.HeatCell c : zones) share += c.share;
        assertEquals(0.0, share, 0.001);
    }

    @Test
    public void pressingHeatWithNullTeamReturnsZeroGrid() {
        // pressingHeat() feeds heatZones() with pressures() — both now null-team safe.
        List<StatsBombStore.HeatCell> heat = StatsBombAnalysis.pressingHeat(events(), null);
        assertEquals(24, heat.size());
        assertEquals(0, totalHeat(heat));
    }

    static int totalHeat(List<StatsBombStore.HeatCell> zones) {
        int total = 0;
        for (StatsBombStore.HeatCell c : zones) total += c.count;
        return total;
    }
}
