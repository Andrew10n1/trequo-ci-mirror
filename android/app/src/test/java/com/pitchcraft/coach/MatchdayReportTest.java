package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests for {@link MatchdayReport} (transform lane 7a, P3-2, 11 Dec 2026).
 *
 * <p>Plain JUnit, no Robolectric: the report summarises a stretch log and a final
 * scoreboard, so these tests run in the local harness as well as in CI.
 */
public class MatchdayReportTest {

    private static SimStretch stretch(List<SimEvent> events, double xgFor, double xgAgainst,
                                      int triggersFor, int triggersAgainst, int exposed) {
        // nextState only needs to be non-null; the report reads the caller's scoreboard.
        MatchState next = dummyState();
        return new SimStretch(events, xgFor, xgAgainst, triggersFor, triggersAgainst,
                exposed, 0, "summary", next, false);
    }

    private static MatchState dummyState() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        model.add("buildUp", "goalKick", "playThrough");
        OpponentProfile opp = MatchSimulatorEngine.defaultProfile("highPress");
        return new MatchState(90, 0, 0, 0, 0, 0, 0, "4-3-3", model, opp, 3, 1L);
    }

    private static List<SimEvent> events(SimEvent... es) {
        List<SimEvent> out = new ArrayList<>();
        for (SimEvent e : es) out.add(e);
        return out;
    }

    @Test
    public void summariseAddsTheLogAndCountsSecondHalfGoals() {
        List<SimStretch> log = new ArrayList<>();
        log.add(stretch(events(
                        new SimEvent(10, SimEvent.TYPE_CHANCE, "us", "First chance", 70, 30),
                        new SimEvent(44, SimEvent.TYPE_GOAL, "us", "Opener", 88, 30)),
                0.9, 0.4, 3, 1, 0));
        log.add(stretch(events(
                        new SimEvent(58, SimEvent.TYPE_GOAL, "us", "Second", 88, 30),
                        new SimEvent(68, SimEvent.TYPE_GOAL, "them", "One back", 12, 30)),
                0.7, 0.8, 2, 3, 1));

        MatchdayReport.Stats s = MatchdayReport.summarise(log, 2, 1, 1, 2);
        assertEquals(2, s.goalsFor);
        assertEquals(1, s.goalsAgainst);
        assertEquals(1.6, s.xgIllustrativeFor, 0.000001);
        assertEquals(1.2, s.xgIllustrativeAgainst, 0.000001);
        assertEquals(5, s.triggersFor);
        assertEquals(4, s.triggersAgainst);
        assertEquals(1, s.restDefenceExposed);
        assertEquals(1, s.subsUsed);
        assertEquals(2, s.momentum);
        assertEquals(2, s.stretches);
        assertEquals(1, s.goalsForSecondHalf);
        assertEquals(1, s.goalsAgainstSecondHalf);
        assertEquals(4, s.events.size());
        assertEquals(10, s.events.get(0).minute);
        assertEquals(68, s.events.get(3).minute);
    }

    @Test
    public void summariseHandlesAnEmptyLog() {
        MatchdayReport.Stats s = MatchdayReport.summarise(null, 1, 1, 0, 0);
        assertEquals(1, s.goalsFor);
        assertEquals(1, s.goalsAgainst);
        assertEquals(0.0, s.xgIllustrativeFor, 0.0);
        assertEquals(0, s.stretches);
        assertTrue(s.events.isEmpty());
    }

    @Test
    public void headlineKeyReadsTheResultAndTheExposure() {
        // Win, rest defence never exposed: clean.
        MatchdayReport.Stats clean = new MatchdayReport.Stats();
        clean.goalsFor = 2;
        clean.goalsAgainst = 0;
        assertEquals(MatchdayReport.HEADLINE_WIN_CLEAN, MatchdayReport.headlineKey(clean));
        assertEquals("W", MatchdayReport.resultLetter(clean));

        // Win, but the log shows exposure: open.
        MatchdayReport.Stats open = new MatchdayReport.Stats();
        open.goalsFor = 3;
        open.goalsAgainst = 2;
        open.restDefenceExposed = 2;
        assertEquals(MatchdayReport.HEADLINE_WIN_OPEN, MatchdayReport.headlineKey(open));

        // Level, held: draw-held. Level, leaked: draw-leaked.
        MatchdayReport.Stats held = new MatchdayReport.Stats();
        held.goalsFor = 1;
        held.goalsAgainst = 1;
        assertEquals(MatchdayReport.HEADLINE_DRAW_HELD, MatchdayReport.headlineKey(held));
        assertEquals("D", MatchdayReport.resultLetter(held));
        MatchdayReport.Stats leaked = new MatchdayReport.Stats();
        leaked.goalsFor = 2;
        leaked.goalsAgainst = 2;
        leaked.restDefenceExposed = 3;
        assertEquals(MatchdayReport.HEADLINE_DRAW_LEAKED, MatchdayReport.headlineKey(leaked));

        // Loss by two or more with exposure: exposed. Narrow loss: narrow.
        MatchdayReport.Stats exposed = new MatchdayReport.Stats();
        exposed.goalsFor = 0;
        exposed.goalsAgainst = 3;
        exposed.restDefenceExposed = 2;
        assertEquals(MatchdayReport.HEADLINE_LOSS_EXPOSED, MatchdayReport.headlineKey(exposed));
        assertEquals("L", MatchdayReport.resultLetter(exposed));
        MatchdayReport.Stats narrow = new MatchdayReport.Stats();
        narrow.goalsFor = 1;
        narrow.goalsAgainst = 2;
        assertEquals(MatchdayReport.HEADLINE_LOSS_NARROW, MatchdayReport.headlineKey(narrow));
    }

    @Test
    public void headlineKeyHandlesNull() {
        assertEquals(MatchdayReport.HEADLINE_DRAW_HELD, MatchdayReport.headlineKey(null));
        assertEquals("D", MatchdayReport.resultLetter(null));
    }

    @Test
    public void pressWonComparesTriggers() {
        MatchdayReport.Stats s = new MatchdayReport.Stats();
        s.triggersFor = 5;
        s.triggersAgainst = 3;
        assertTrue(MatchdayReport.pressWon(s));
        s.triggersAgainst = 6;
        assertFalse(MatchdayReport.pressWon(s));
        assertFalse(MatchdayReport.pressWon(null));
    }
}
