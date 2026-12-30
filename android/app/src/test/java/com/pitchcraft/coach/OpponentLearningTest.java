package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** Lane S3: fade rule, evidence ladder, rubric/debrief. Pure logic, runs locally. */
public class OpponentLearningTest {

    private static OpponentLearning.Evidence ev(String key, int meetings, int scored,
                                                double rubricAvg) {
        OpponentLearning.Evidence e = new OpponentLearning.Evidence(key);
        e.meetings = meetings;
        e.scoredDecisions = scored;
        e.rubricMilliSum = (int) Math.round(rubricAvg * 1000.0) * meetings;
        return e;
    }

    @Test
    public void fadeRuleMatchesSharedSpec() {
        // New identity: GUIDED for its first 2 meetings, however experienced overall.
        assertEquals(OpponentLearning.Stage.GUIDED,
                OpponentLearning.stageFor(ev("highPress", 0, 0, 0)));
        assertEquals(OpponentLearning.Stage.GUIDED,
                OpponentLearning.stageFor(ev("highPress", 1, 20, 0.9)));
        // <3 scored decisions: GUIDED. 3-9: fading.
        assertEquals(OpponentLearning.Stage.GUIDED,
                OpponentLearning.stageFor(ev("highPress", 2, 2, 0.9)));
        assertEquals(OpponentLearning.Stage.FADING,
                OpponentLearning.stageFor(ev("highPress", 2, 3, 0.9)));
        assertEquals(OpponentLearning.Stage.FADING,
                OpponentLearning.stageFor(ev("highPress", 3, 9, 0.9)));
        // >=10 needs the rubric threshold for OWN; below it stays fading.
        assertEquals(OpponentLearning.Stage.OWN,
                OpponentLearning.stageFor(ev("highPress", 3, 10, 0.60)));
        assertEquals(OpponentLearning.Stage.FADING,
                OpponentLearning.stageFor(ev("highPress", 3, 15, 0.59)));
    }

    @Test
    public void ladderUnlocksByEvidenceNotGrinding() {
        assertEquals(1, OpponentLearning.unlockedTier(new HashMap<>()));
        Map<String, OpponentLearning.Evidence> one = new HashMap<>();
        one.put("highPress", ev("highPress", 2, 10, 0.9));
        // One identity, however often replayed, never unlocks the top tiers.
        assertEquals(2, OpponentLearning.unlockedTier(one));
        Map<String, OpponentLearning.Evidence> all = new HashMap<>();
        all.put("highPress", ev("highPress", 3, 10, 0.7));
        all.put("deepBlock", ev("deepBlock", 3, 10, 0.7));
        all.put("possession", ev("possession", 2, 5, 0.7));
        all.put("directCounter", ev("directCounter", 2, 5, 0.7));
        assertEquals(5, OpponentLearning.unlockedTier(all));
        // First meeting with a new identity runs gentle even at top unlock.
        Map<String, OpponentLearning.Evidence> fresh = new HashMap<>(all);
        fresh.remove("deepBlock");
        assertEquals(1, OpponentLearning.recommendedTier(fresh, "deepBlock"));
    }

    @Test
    public void evidenceRoundTripsAndToleratesJunk() {
        Map<String, OpponentLearning.Evidence> map = new HashMap<>();
        map.put("highPress", ev("highPress", 2, 9, 0.5));
        String stored = OpponentLearning.serializeEvidence(map) + "\njunk;line\n";
        Map<String, OpponentLearning.Evidence> back = OpponentLearning.parseEvidence(stored);
        assertEquals(1, back.size());
        assertEquals(2, back.get("highPress").meetings);
        assertEquals(9, back.get("highPress").scoredDecisions);
        assertTrue(Math.abs(back.get("highPress").rubricAverage() - 0.5) < 0.001);
        assertTrue(OpponentLearning.parseEvidence(null).isEmpty());
        assertTrue(OpponentLearning.parseEvidence("").isEmpty());
    }

    @Test
    public void rubricScoresReadingNotScoreline() {
        OpponentIdentity counter = OpponentIdentity.byKey(OpponentIdentity.KEY_COUNTER);
        List<SimDecision> good = Arrays.asList(
                new SimDecision("kick-off", "hold-possession", ""),
                new SimDecision("adjustment-15", "add-rest-defence", ""),
                new SimDecision("half-time", "counter-press", "cover first"),
                new SimDecision("final-75", "protect-lead", ""));
        OpponentLearning.Rubric r = OpponentLearning.score(counter, good,
                Collections.emptyList(), 1, 0, true);
        assertTrue(r.identification >= 0.75);
        assertEquals(1.0, r.gameState, 0.001);
        // No adaptations: neutral 0.5, stated — never invented credit.
        assertEquals(0.5, r.adaptationResponse, 0.001);
        assertTrue(r.coachKChallenge.startsWith("Coach K:"));
        assertTrue(r.portfolioEntry.contains("cue_reading"));

        List<SimDecision> blind = Arrays.asList(
                new SimDecision("kick-off", "press-high", ""),
                new SimDecision("adjustment-15", "keep-shape", ""),
                new SimDecision("final-75", "push-for-goal", ""));
        OpponentLearning.Rubric b = OpponentLearning.score(counter, blind,
                Collections.emptyList(), 1, 0, false);
        assertTrue(b.overall < r.overall);
        assertEquals(0.25, b.gameState, 0.001);
    }

    @Test
    public void recordFoldsMatchIntoEvidence() {
        OpponentIdentity press = OpponentIdentity.byKey(OpponentIdentity.KEY_HIGH_PRESS);
        OpponentLearning.Rubric r = OpponentLearning.score(press,
                Arrays.asList(new SimDecision("kick-off", "go-long", "")),
                Collections.emptyList(), 0, 0, false);
        Map<String, OpponentLearning.Evidence> map =
                OpponentLearning.record(new HashMap<>(), press.key, r);
        assertEquals(1, map.get(press.key).meetings);
        assertEquals(1, map.get(press.key).scoredDecisions);
    }
}
