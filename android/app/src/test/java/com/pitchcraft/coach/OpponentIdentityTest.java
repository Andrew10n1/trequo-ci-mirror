package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Lane S3: identity signatures and profile mapping. Pure logic, runs locally. */
public class OpponentIdentityTest {

    @Test
    public void fourArchetypesWithDistinctSignatures() {
        assertEquals(4, OpponentIdentity.all().size());
        OpponentIdentity press = OpponentIdentity.byKey(OpponentIdentity.KEY_HIGH_PRESS);
        OpponentIdentity block = OpponentIdentity.byKey(OpponentIdentity.KEY_DEEP_BLOCK);
        OpponentIdentity poss = OpponentIdentity.byKey(OpponentIdentity.KEY_POSSESSION);
        OpponentIdentity counter = OpponentIdentity.byKey(OpponentIdentity.KEY_COUNTER);
        // Pressing heights order the archetypes the way their names promise.
        assertTrue(press.pressingHeight > poss.pressingHeight);
        assertTrue(poss.pressingHeight > counter.pressingHeight);
        assertTrue(counter.pressingHeight > block.pressingHeight);
        // Each teaches a different problem, with its own weakness action.
        assertFalse(press.problemToSolve.equals(block.problemToSolve));
        assertEquals("longBall", press.weaknessAction);
        assertEquals("switchPlay", block.weaknessAction);
        assertEquals("directCounter", poss.weaknessAction);
        assertEquals("restDefence", counter.weaknessAction);
        for (OpponentIdentity i : OpponentIdentity.all()) {
            assertTrue(i.pressingTriggers.length >= 3);
            assertTrue(i.buildUpRoutes.length >= 3);
            assertTrue(i.assistantPrompts.length >= 3);
            assertTrue(i.workedExample.length() > 100);
            assertFalse(i.whenLeading.isEmpty());
            assertFalse(i.whenTrailing.isEmpty());
            assertTrue(i.setPieceThreat >= 0.0 && i.setPieceThreat <= 1.0);
        }
        // Deep block is the set-piece side; possession the least aerial.
        assertTrue(block.setPieceThreat > poss.setPieceThreat);
    }

    @Test
    public void profileMappingCoversEveryRepoVocabulary() {
        for (OpponentProfile p : MatchOpponentProfiles.ALL) {
            OpponentIdentity i = OpponentIdentity.forProfile(p);
            assertTrue(i != null && !i.key.isEmpty());
        }
        assertEquals(OpponentIdentity.KEY_HIGH_PRESS,
                OpponentIdentity.forProfile(MatchOpponentProfiles.byId("high-press")).key);
        assertEquals(OpponentIdentity.KEY_DEEP_BLOCK,
                OpponentIdentity.forProfile(MatchOpponentProfiles.byId("low-block")).key);
        assertEquals(OpponentIdentity.KEY_COUNTER,
                OpponentIdentity.forProfile(MatchOpponentProfiles.byId("counter")).key);
        assertEquals(OpponentIdentity.KEY_POSSESSION,
                OpponentIdentity.forProfile(MatchOpponentProfiles.byId("possession")).key);
        // StatsBomb samples map to the archetype they were read as, stated not hidden.
        assertEquals(OpponentIdentity.KEY_COUNTER,
                OpponentIdentity.forProfile(MatchOpponentProfiles.byId("france-2018-final")).key);
        assertEquals(OpponentIdentity.KEY_POSSESSION,
                OpponentIdentity.forProfile(MatchOpponentProfiles.byId("croatia-2018-final")).key);
        assertTrue(OpponentIdentity.isSampleReadAsArchetype(
                MatchOpponentProfiles.byId("france-2018-final")));
        // Engine fallback vocabulary (GameLab keys as style).
        OpponentProfile fallback = new OpponentProfile("lowBlock", "Low block", "4-4-2",
                "lowBlock", "GameLabEngine OPP_* (training model)", "note", 0.25,
                "switchPlay", new String[0]);
        assertEquals(OpponentIdentity.KEY_DEEP_BLOCK,
                OpponentIdentity.forProfile(fallback).key);
    }

    @Test
    public void predictedImpactIsIdentityAware() {
        OpponentIdentity press = OpponentIdentity.byKey(OpponentIdentity.KEY_HIGH_PRESS);
        assertTrue(press.predictedImpact("go-long").contains("second ball"));
        assertTrue(press.predictedImpact("play-through").contains("lock"));
        OpponentIdentity block = OpponentIdentity.byKey(OpponentIdentity.KEY_DEEP_BLOCK);
        assertTrue(block.predictedImpact("switch-play").contains("double up"));
        assertEquals("", press.predictedImpact(null));
    }
}
