package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

/**
 * Fade-rule tests for the three learning stages (Lane S1, 12 Dec 2026):
 * &lt;3 scored decisions of a type = GUIDED, 3–9 = FADING (hints on demand),
 * ≥10 with rubric average ≥ threshold = OWN; a new decision type returns to GUIDED.
 * Pure JUnit with a map-backed store.
 */
public class SimLearningStagesTest {

    private static KeyValueStore mapStore() {
        Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = map.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) {
                map.put(key, value);
            }
        };
    }

    @Test public void fadeRuleBoundaries() {
        assertEquals(SimLearningStages.Stage.GUIDED, SimLearningStages.stageFor(0, 10.0));
        assertEquals(SimLearningStages.Stage.GUIDED, SimLearningStages.stageFor(2, 10.0));
        assertEquals(SimLearningStages.Stage.FADING, SimLearningStages.stageFor(3, 10.0));
        assertEquals(SimLearningStages.Stage.FADING, SimLearningStages.stageFor(9, 10.0));
        assertEquals(SimLearningStages.Stage.OWN,
                SimLearningStages.stageFor(10, SimLearningStages.OWN_RUBRIC_THRESHOLD));
        assertEquals(SimLearningStages.Stage.FADING,
                SimLearningStages.stageFor(10, SimLearningStages.OWN_RUBRIC_THRESHOLD - 0.1));
        assertEquals(SimLearningStages.Stage.FADING, SimLearningStages.stageFor(25, 3.0));
    }

    @Test public void evidenceAccumulatesPerDecisionType() {
        KeyValueStore store = mapStore();
        for (int i = 0; i < 10; i++) {
            SimLearningStages.record(store, SimMoment.KIND_KICK_OFF, 8.0);
        }
        assertEquals(SimLearningStages.Stage.OWN,
                SimLearningStages.stageFor(store, SimMoment.KIND_KICK_OFF));
        // A new decision type returns to GUIDED even though kick-off is OWN.
        assertEquals(SimLearningStages.Stage.GUIDED,
                SimLearningStages.stageFor(store, SimMoment.KIND_RED_CARD));
        SimLearningStages.record(store, SimMoment.KIND_RED_CARD, 9.0);
        SimLearningStages.record(store, SimMoment.KIND_RED_CARD, 9.0);
        assertEquals(SimLearningStages.Stage.GUIDED,
                SimLearningStages.stageFor(store, SimMoment.KIND_RED_CARD));
        SimLearningStages.record(store, SimMoment.KIND_RED_CARD, 9.0);
        assertEquals(SimLearningStages.Stage.FADING,
                SimLearningStages.stageFor(store, SimMoment.KIND_RED_CARD));
        SimLearningStages.Evidence e =
                SimLearningStages.evidence(store, SimMoment.KIND_KICK_OFF);
        assertEquals(10, e.count);
        assertEquals(8.0, e.rubricAverage(), 0.001);
    }

    @Test public void malformedStoreReadsAsNoEvidence() {
        KeyValueStore store = mapStore();
        store.put(SimLearningStages.KEY, "garbage;;;=x:y;kind=notanumber:2");
        assertEquals(SimLearningStages.Stage.GUIDED,
                SimLearningStages.stageFor(store, SimMoment.KIND_CHASE));
        assertEquals(0, SimLearningStages.evidence(store, SimMoment.KIND_CHASE).count);
    }

    @Test public void rubricScoresProcessNotGoals() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("attack", "ballLoss", "restDefence");
        m.add("defend", "backPass", "press");
        MatchSetup setup = new MatchSetup(m, "lowBlock", "test",
                MatchSetup.GAME_STATE_LEVEL, 99L, 3);
        MatchState state = engine.initial(setup);
        SimStretch stretch = engine.resolve(state,
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""));
        double score = SimLearningStages.rubricScore(
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""), stretch);
        assertTrue(score >= 0.0 && score <= 10.0);
    }

    @Test public void guidanceTextIsHonestAndSpecific() {
        assertTrue(SimLearningStages.guidedBrief().contains("median shot xG"));
        String push = SimLearningStages.predictedImpact(
                MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL, null);
        assertTrue(push.contains("13.9"));
        String press = SimLearningStages.predictedImpact(
                MatchSimulatorEngine.OPTION_PRESS_HIGH, null);
        assertTrue(press.contains("rest"));
        assertFalse(SimLearningStages.guidedBrief().contains("guarantee"));
    }
}
