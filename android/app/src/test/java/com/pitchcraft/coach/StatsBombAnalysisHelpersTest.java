package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Pure helpers in StatsBombAnalysis, checked against values worked out by hand from the geometry. */
public class StatsBombAnalysisHelpersTest {

    private static StatsBombStore.Event event(String type, String team, double x, double y, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.x = x;
        e.y = y;
        e.xg = xg;
        return e;
    }

    @Test
    public void timeInSecondsFromMinuteAndSecond() {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.minute = 12;
        e.second = 5;
        assertEquals(725, StatsBombAnalysis.timeSeconds(e));
        assertEquals(0, StatsBombAnalysis.timeSeconds(null));
    }

    @Test
    public void pitchSplitsIntoThreeLanes() {
        assertEquals("left", StatsBombAnalysis.lane(10));
        assertEquals("centre", StatsBombAnalysis.lane(40));
        assertEquals("right", StatsBombAnalysis.lane(70));
    }

    @Test
    public void goalAngleIsZeroFarAwayAndWideAtTheGoalLine() {
        // Centre of the pitch, straight at the goal: the angle subtended by the goal mouth is small.
        double centre = StatsBombAnalysis.goalAngle(60, 40);
        assertEquals(2 * Math.toDegrees(Math.atan(4.0 / 60.0)), centre, 1e-6);
        // Level with the goal, between the posts: the whole goal mouth is seen, 180 degrees.
        assertEquals(180.0, StatsBombAnalysis.goalAngle(120, 40), 1e-6);
        assertTrue(StatsBombAnalysis.goalAngle(100, 40) > centre);
    }

    @Test
    public void pluralChoosesTheRightWord() {
        assertEquals("1 pass", StatsBombAnalysis.plural(1, "pass", "passes"));
        assertEquals("0 passes", StatsBombAnalysis.plural(0, "pass", "passes"));
        assertEquals("3 passes", StatsBombAnalysis.plural(3, "pass", "passes"));
    }

    @Test
    public void teamXgAddsOnlyThatTeamsShots() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(event("Shot", "Team A", 100, 40, 0.2));
        events.add(event("Shot", "Team A", 90, 30, 0.3));
        events.add(event("Shot", "Team B", 95, 45, 0.9));
        events.add(event("Pass", "Team A", 50, 40, null));

        assertEquals(0.5, StatsBombAnalysis.teamXg(events, "Team A"), 1e-9);
        assertEquals(0.9, StatsBombAnalysis.teamXg(events, "Team B"), 1e-9);
    }

    @Test
    public void shotWithoutXgIsUnknownNotAGuessedZero() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(event("Shot", "Team A", 100, 40, null));
        StatsBombAnalysis.TeamCounts counts =
                StatsBombAnalysis.providerCounts(events, "Team A");
        assertEquals(0.0, counts.xg, 1e-9);
        assertEquals(1, counts.xgUnknownShots);
        assertTrue(counts.reading().contains(String.valueOf(counts.xgUnknownShots)));
    }

    @Test
    public void invalidXgNeverPoisonsTheTeamTotal() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(event("Shot", "Team A", 100, 40, 0.10));
        events.add(event("Shot", "Team A", 95, 40, Double.NaN));
        events.add(event("Shot", "Team A", 90, 40, Double.POSITIVE_INFINITY));
        events.add(event("Shot", "Team A", 85, 40, -0.20));
        events.add(event("Shot", "Team A", 80, 40, 1.40));
        events.add(event("Shot", "Team A", 75, 40, 0.20));
        StatsBombAnalysis.TeamCounts counts =
                StatsBombAnalysis.providerCounts(events, "Team A");
        assertEquals(0.30, counts.xg, 1e-9);
        assertEquals(6, counts.shots);
        assertEquals(4, counts.xgUnknownShots);
        assertTrue(counts.reading().contains(String.valueOf(counts.shots - counts.xgUnknownShots)));
        assertEquals(StatsBombAnalysis.formatXg(-1), StatsBombAnalysis.formatXg(Double.NaN));
        assertEquals(StatsBombAnalysis.formatXg(-1), StatsBombAnalysis.formatXg(Double.POSITIVE_INFINITY));
        assertEquals(counts.xg, Double.parseDouble(StatsBombAnalysis.formatXg(counts.xg)), 0.005);
    }

    @Test
    public void emptyInputGivesZeroNotACrash() {
        assertEquals(0.0, StatsBombAnalysis.teamXg(new ArrayList<>(), "Team A"), 1e-9);
    }
}
