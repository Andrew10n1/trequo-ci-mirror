package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Forced turnovers (three-language diagram system, 5 Dec 2026, spec §3.8).
 *
 * <p>Rule: a {@code Pressure} event by team T at time <i>t</i> counts one turnover when it is
 * followed, within 5 seconds after <i>t</i> in the same period, by (a) a Ball Recovery by
 * T, (b) an opponent Pass with an unsuccessful outcome, or (c) a Duel lost by the
 * opponent. One press counts at most one turnover (first qualifying event wins).
 *
 * <p>Positive case uses the repo's own test fixture ({@link StatsBombAnalysisTest#FIXTURE}):
 * France presses twice — once the opponent's pass fails 2 s later (a turnover), once the
 * opponent plays through (not one). The recovery and lost-duel branches have no fixture
 * event, so they are checked with small synthetic event lists — rule checks, not match
 * data; no number from them is ever shown on a diagram. The bundled France–Croatia
 * sample has zero Pressure events, so its forced-turnover count is 0 by construction
 * (verified by counting the sample file: 78 events, no Pressure); that empty state is
 * what the pressing overlay shows for it.
 */
// Runs under Robolectric, like the other StatsBomb tests: the checks use org.json, which is
// the Android-framework copy in this project, so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ForcedTurnoversTest {

    private static List<StatsBombStore.Event> fixtureEvents() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertTrue(m != null);
        return m.events;
    }

    private static StatsBombStore.Event ev(int index, int period, int minute, int second,
                                           String type, String team, String player, String outcome) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = index;
        e.period = period;
        e.minute = minute;
        e.second = second;
        e.type = type;
        e.team = team;
        e.player = player;
        e.outcome = outcome == null ? "" : outcome;
        return e;
    }

    @Test public void fixtureFranceForcesOneTurnoverFromAFailedPass() {
        List<StatsBombAnalysis.ForcedTurnover> turnovers =
                StatsBombAnalysis.forcedTurnovers(fixtureEvents(), "France");
        assertEquals(1, turnovers.size());
        StatsBombAnalysis.ForcedTurnover t = turnovers.get(0);
        assertEquals("failed pass", t.kind);
        assertEquals("N'Golo Kanté", t.pressPlayer);
        assertEquals("Luka Modric", t.player);
        assertEquals(30, t.minute);
        assertEquals(2, t.second);
        // The second press (50:00) met a completed pass 2 s later — played through, not forced.
    }

    @Test public void fixtureCroatiaForcesNone() {
        assertTrue(StatsBombAnalysis.forcedTurnovers(fixtureEvents(), "Croatia").isEmpty());
    }

    @Test public void recoveryWithinFiveSecondsCounts() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 1, 10, 4, "Ball Recovery", "France", "Pogba", ""));
        List<StatsBombAnalysis.ForcedTurnover> out = StatsBombAnalysis.forcedTurnovers(events, "France");
        assertEquals(1, out.size());
        assertEquals("recovery", out.get(0).kind);
    }

    @Test public void lostDuelWithinFiveSecondsCounts() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 1, 10, 3, "Duel", "Croatia", "Modric", "Lost Out"));
        List<StatsBombAnalysis.ForcedTurnover> out = StatsBombAnalysis.forcedTurnovers(events, "France");
        assertEquals(1, out.size());
        assertEquals("lost duel", out.get(0).kind);
    }

    @Test public void wonDuelDoesNotCount() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 1, 10, 3, "Duel", "Croatia", "Modric", "Won"));
        assertTrue(StatsBombAnalysis.forcedTurnovers(events, "France").isEmpty());
    }

    @Test public void completedOpponentPassDoesNotCount() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 1, 10, 2, "Pass", "Croatia", "Modric", ""));
        assertTrue(StatsBombAnalysis.forcedTurnovers(events, "France").isEmpty());
    }

    @Test public void outsideTheFiveSecondWindowDoesNotCount() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 1, 10, 6, "Ball Recovery", "France", "Pogba", ""));
        assertTrue(StatsBombAnalysis.forcedTurnovers(events, "France").isEmpty());
        // Exactly 5 s after still counts: the window is "within 5 seconds".
        List<StatsBombStore.Event> edge = new ArrayList<>();
        edge.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        edge.add(ev(2, 1, 10, 5, "Ball Recovery", "France", "Pogba", ""));
        assertEquals(1, StatsBombAnalysis.forcedTurnovers(edge, "France").size());
    }

    @Test public void sameSecondFollowUpDoesNotCount() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 1, 10, 0, "Ball Recovery", "France", "Pogba", ""));
        assertTrue(StatsBombAnalysis.forcedTurnovers(events, "France").isEmpty());
    }

    @Test public void crossPeriodFollowUpDoesNotCount() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 44, 59, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 2, 0, 2, "Ball Recovery", "France", "Pogba", ""));
        assertTrue(StatsBombAnalysis.forcedTurnovers(events, "France").isEmpty());
    }

    @Test public void onePressCountsAtMostOneTurnover() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 1, 10, 2, "Pass", "Croatia", "Modric", "Incomplete"));
        events.add(ev(3, 1, 10, 3, "Ball Recovery", "France", "Pogba", ""));
        List<StatsBombAnalysis.ForcedTurnover> out = StatsBombAnalysis.forcedTurnovers(events, "France");
        assertEquals(1, out.size());
        assertEquals("failed pass", out.get(0).kind); // the first qualifying event wins
    }

    @Test public void opponentRecoveryDoesNotCount() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(ev(1, 1, 10, 0, "Pressure", "France", "Kanté", ""));
        events.add(ev(2, 1, 10, 2, "Ball Recovery", "Croatia", "Modric", ""));
        assertTrue(StatsBombAnalysis.forcedTurnovers(events, "France").isEmpty());
    }

    @Test public void nullInputsStaySafe() {
        assertTrue(StatsBombAnalysis.forcedTurnovers(null, "France").isEmpty());
        assertTrue(StatsBombAnalysis.forcedTurnovers(fixtureEvents(), null).isEmpty());
        assertTrue(StatsBombAnalysis.forcedTurnovers(new ArrayList<StatsBombStore.Event>(), "France").isEmpty());
    }
}
