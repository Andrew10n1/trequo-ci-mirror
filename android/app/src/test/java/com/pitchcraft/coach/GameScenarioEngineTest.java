package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** Unit tests for GameScenarioEngine: consequences (G1), contradictions (G2), simulate and compare (G3). */
public class GameScenarioEngineTest {

    private static final int HIGH_PRESS = 0;
    private static final int COUNTER = 2;

    // ---- G1 consequences

    @Test
    public void modelAnswerIsReportedAsAnswered() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        GameScenarioEngine.Outcome o = GameScenarioEngine.outcome(m, "buildUp", "goalKick", "playThrough", HIGH_PRESS);
        assertEquals("answered", o.modelStance);
        assertEquals("high", o.risk);
        assertTrue(o.reaction.length() > 0);
    }

    @Test
    public void differentActionFromModelIsReportedAsOther() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        GameScenarioEngine.Outcome o = GameScenarioEngine.outcome(m, "buildUp", "goalKick", "longBall", HIGH_PRESS);
        assertEquals("other", o.modelStance);
        assertTrue(o.note.contains("instead"));
    }

    @Test
    public void noAnswerMeansPlayersImprovise() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        GameScenarioEngine.Outcome o = GameScenarioEngine.outcome(m, "buildUp", "goalKick", "longBall", HIGH_PRESS);
        assertEquals("none", o.modelStance);
        assertTrue(o.note.contains("improvise"));
    }

    @Test
    public void opponentWeaknessIsExploitedAndReactionsDiffer() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        String weak = GameLabEngine.OPP_WEAKNESS[HIGH_PRESS];
        GameScenarioEngine.Outcome exploited = GameScenarioEngine.outcome(m, "attack", "ballWon", weak, HIGH_PRESS);
        assertTrue(exploited.exploits);
        GameScenarioEngine.Outcome other = GameScenarioEngine.outcome(m, "attack", "ballWon", "holdPossession", HIGH_PRESS);
        assertFalse(other.exploits);
        assertTrue(!exploited.reaction.equals(other.reaction));
    }

    @Test
    public void noOpponentGivesNoReaction() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        assertEquals("", GameScenarioEngine.outcome(m, "buildUp", "goalKick", "playThrough", -1).reaction);
    }

    @Test
    public void everyActionHasAnImmediateConsequenceAndReactionForEveryOpponent() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        for (int opp = 0; opp < GameLabEngine.OPP_KEYS.length; opp++) {
            for (String a : GameLabEngine.ACTIONS) {
                GameScenarioEngine.Outcome o = GameScenarioEngine.outcome(m, "defend", "backPass", a, opp);
                assertNotNull(o.immediate);
                assertNotNull(o.risk);
                assertTrue(o.reaction.length() > 0);
            }
        }
    }

    @Test
    public void trainerOptionsPutModelAnswerFirstThenLowestRisk() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "holdPossession");
        List<GameScenarioEngine.Outcome> opts = GameScenarioEngine.outcomesFor(m, "buildUp", "goalKick", COUNTER);
        assertEquals(GameLabEngine.ACTIONS.length, opts.size());
        assertEquals("holdPossession", opts.get(0).action);
        assertEquals("answered", opts.get(0).modelStance);
        // After the model's own answer, risk never rises.
        String last = "low";
        for (int i = 1; i < opts.size(); i++) {
            int prev = rank(last), cur = rank(opts.get(i).risk);
            assertTrue("risk order broke at " + i, cur >= prev);
            last = opts.get(i).risk;
        }
    }

    private static int rank(String r) { return "low".equals(r) ? 0 : "medium".equals(r) ? 1 : 2; }

    @Test(expected = IllegalArgumentException.class)
    public void unknownActionIsRejected() {
        GameScenarioEngine.outcome(new GameLabEngine.Model(), "buildUp", "goalKick", "bogus", HIGH_PRESS);
    }

    // ---- G2 contradictions

    @Test
    public void emptyModelIsOneHighFinding() {
        List<GameScenarioEngine.Finding> f = GameScenarioEngine.contradictions(new GameLabEngine.Model());
        assertEquals(1, f.size());
        assertEquals("high", f.get(0).severity);
        assertEquals("phase", f.get(0).level);
    }

    @Test
    public void sameTriggerTwoAnswersIsAPrincipleFinding() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("defend", "backPass", "press");
        m.add("defend", "backPass", "dropBlock");
        boolean found = false;
        for (GameScenarioEngine.Finding f : GameScenarioEngine.contradictions(m)) {
            if (f.title.contains("two different answers")) {
                found = true;
                assertEquals("principle", f.level);
                assertEquals("high", f.severity);
            }
        }
        assertTrue(found);
    }

    @Test
    public void findingsAreGroupedInHierarchyOrder() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("attack", "ballWon", "holdPossession");
        m.add("transAtt", "ballWon", "directCounter");
        m.add("defend", "backPass", "press");
        m.add("defend", "backPass", "dropBlock");
        List<GameScenarioEngine.Finding> f = GameScenarioEngine.contradictions(m);
        int last = -1;
        for (GameScenarioEngine.Finding x : f) {
            int rank = java.util.Arrays.asList(GameScenarioEngine.LEVELS).indexOf(x.level);
            assertTrue("hierarchy order broke", rank >= last);
            last = rank;
        }
    }

    @Test
    public void crossPhaseTensionIsFlaggedLow() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("attack", "ballWon", "holdPossession");
        m.add("transAtt", "ballWon", "directCounter");
        boolean tension = false;
        for (GameScenarioEngine.Finding f : GameScenarioEngine.contradictions(m)) {
            if ("tension".equals(f.level)) { tension = true; assertEquals("low", f.severity); }
        }
        assertTrue(tension);
    }

    @Test
    public void presetsHaveNoHighBlockingFindings() {
        for (String key : GameScenarioEngine.PRESET_KEYS) {
            for (GameScenarioEngine.Finding f : GameScenarioEngine.contradictions(GameScenarioEngine.preset(key))) {
                assertFalse(key + " has high finding " + f.title, "high".equals(f.severity));
            }
        }
    }

    // ---- G3 simulate and compare

    @Test
    public void simulateRefusesModelWithBlockingIssue() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("defend", "backPass", "press");
        m.add("defend", "backPass", "dropBlock");
        GameScenarioEngine.Run run = GameScenarioEngine.simulate(m, COUNTER, GameScenarioEngine.SAMPLE_SEQUENCE);
        assertFalse(run.ready);
        assertTrue(run.steps.isEmpty());
    }

    @Test
    public void simulateCountsAnswersAndGapsDeterministically() {
        GameLabEngine.Model m = GameScenarioEngine.preset("possession");
        GameScenarioEngine.Run a = GameScenarioEngine.simulate(m, COUNTER, GameScenarioEngine.SAMPLE_SEQUENCE);
        GameScenarioEngine.Run b = GameScenarioEngine.simulate(m, COUNTER, GameScenarioEngine.SAMPLE_SEQUENCE);
        assertTrue(a.ready);
        assertEquals(GameScenarioEngine.SAMPLE_SEQUENCE.length, a.answered + a.gaps);
        assertEquals(a.answered, b.answered);
        assertEquals(a.gaps, b.gaps);
        // setPiece has no preset answer, so it is a gap.
        assertTrue(a.gaps >= 1);
    }

    @Test
    public void compareLinesUpThreePhilosophiesSideBySide() {
        Map<String, GameLabEngine.Model> models = new LinkedHashMap<>();
        for (int i = 0; i < GameScenarioEngine.PRESET_KEYS.length; i++) {
            models.put(GameScenarioEngine.PRESET_NAMES[i], GameScenarioEngine.preset(GameScenarioEngine.PRESET_KEYS[i]));
        }
        List<GameScenarioEngine.Row> rows = GameScenarioEngine.compare(models, COUNTER);
        assertEquals(3, rows.size());
        assertEquals("Possession", rows.get(0).name);
        assertEquals("High press", rows.get(2).name);
        for (GameScenarioEngine.Row r : rows) {
            assertTrue(r.ready);
            assertEquals(GameLabEngine.SCENARIOS.size(), r.covered + r.partial + r.exposed + r.na);
            assertEquals(GameScenarioEngine.SAMPLE_SEQUENCE.length, r.answered + r.gaps);
        }
    }

    @Test
    public void presetsAreDistinct() {
        String p = GameLabEngine.Model.parse("").serialize();
        assertFalse(GameScenarioEngine.preset("possession").serialize().equals(GameScenarioEngine.preset("counter").serialize()));
        assertFalse(GameScenarioEngine.preset("counter").serialize().equals(GameScenarioEngine.preset("press").serialize()));
        assertFalse(GameScenarioEngine.preset("press").serialize().equals(p));
    }
}
