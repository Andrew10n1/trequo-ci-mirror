package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.junit.Test;

/**
 * Lane S3: adaptation triggers — given his change X, the opponent responds Y within the
 * stated (declared) conditions, and not before them. Pure logic, runs locally.
 */
public class OpponentAdaptationEngineTest {

    private static List<OpponentAdaptationEngine.Adaptation> eval(
            String identityKey, int tier, List<String> history, int minute, int gf, int ga) {
        return OpponentAdaptationEngine.evaluate(OpponentIdentity.byKey(identityKey), tier,
                history, minute, gf, ga, new HashSet<>());
    }

    private static boolean has(List<OpponentAdaptationEngine.Adaptation> list, String rule) {
        for (OpponentAdaptationEngine.Adaptation a : list) if (a.ruleId.equals(rule)) return true;
        return false;
    }

    @Test
    public void overloadFlankDoublesUpAfterDeclaredRepeats() {
        // Tier 1-3: two switches; one is not a pattern yet.
        assertFalse(has(eval(OpponentIdentity.KEY_DEEP_BLOCK, 2,
                Arrays.asList("switch-play"), 15, 0, 0),
                OpponentAdaptationEngine.DOUBLE_UP_FLANK));
        List<OpponentAdaptationEngine.Adaptation> two = eval(OpponentIdentity.KEY_DEEP_BLOCK, 2,
                Arrays.asList("switch-play", "hold-possession", "switch-play"), 45, 0, 0);
        assertTrue(has(two, OpponentAdaptationEngine.DOUBLE_UP_FLANK));
        // Cause is named in the timeline line.
        for (OpponentAdaptationEngine.Adaptation a : two) {
            if (a.ruleId.equals(OpponentAdaptationEngine.DOUBLE_UP_FLANK)) {
                assertTrue(a.timelineLine().contains("45'"));
                assertTrue(a.why.contains("2 times"));
                assertFalse(a.whatItOpens.isEmpty());
            }
        }
        // Tier 4+ reads it after one look (declared).
        assertTrue(has(eval(OpponentIdentity.KEY_DEEP_BLOCK, 4,
                Arrays.asList("switch-play"), 15, 0, 0),
                OpponentAdaptationEngine.DOUBLE_UP_FLANK));
    }

    @Test
    public void sitDeepPushesFullbacksOnPressHighGoesDirect() {
        // Engine-mirror thresholds: tier1 needs 3, tier3 needs 1.
        assertFalse(has(eval(OpponentIdentity.KEY_POSSESSION, 1,
                Arrays.asList("drop-deep", "drop-deep"), 45, 0, 0),
                OpponentAdaptationEngine.FULLBACKS_PUSH_ON));
        assertTrue(has(eval(OpponentIdentity.KEY_POSSESSION, 1,
                Arrays.asList("drop-deep", "protect-lead", "drop-deep"), 60, 0, 0),
                OpponentAdaptationEngine.FULLBACKS_PUSH_ON));
        assertTrue(has(eval(OpponentIdentity.KEY_COUNTER, 3,
                Arrays.asList("press-high"), 15, 0, 0),
                OpponentAdaptationEngine.GO_DIRECT_OVER_PRESS));
        assertFalse(has(eval(OpponentIdentity.KEY_COUNTER, 2,
                Arrays.asList("press-high"), 15, 0, 0),
                OpponentAdaptationEngine.GO_DIRECT_OVER_PRESS));
    }

    @Test
    public void identitySpecificRulesGateCorrectly() {
        // Lock pivot: pressing identities only.
        assertTrue(has(eval(OpponentIdentity.KEY_HIGH_PRESS, 2,
                Arrays.asList("play-through", "play-through"), 45, 0, 0),
                OpponentAdaptationEngine.LOCK_PIVOT));
        assertFalse(has(eval(OpponentIdentity.KEY_DEEP_BLOCK, 2,
                Arrays.asList("play-through", "play-through"), 45, 0, 0),
                OpponentAdaptationEngine.LOCK_PIVOT));
        // Drop line/second ball: high-press only.
        assertTrue(has(eval(OpponentIdentity.KEY_HIGH_PRESS, 2,
                Arrays.asList("go-long", "go-long"), 45, 0, 0),
                OpponentAdaptationEngine.DROP_LINE_SECOND_BALL));
        assertFalse(has(eval(OpponentIdentity.KEY_COUNTER, 2,
                Arrays.asList("go-long", "go-long"), 45, 0, 0),
                OpponentAdaptationEngine.DROP_LINE_SECOND_BALL));
        // Rest defence answered wide: counter/deep only, after one use.
        assertTrue(has(eval(OpponentIdentity.KEY_COUNTER, 1,
                Arrays.asList("add-rest-defence"), 15, 0, 0),
                OpponentAdaptationEngine.ATTACK_WIDE_CHANNELS));
        assertFalse(has(eval(OpponentIdentity.KEY_POSSESSION, 1,
                Arrays.asList("add-rest-defence"), 15, 0, 0),
                OpponentAdaptationEngine.ATTACK_WIDE_CHANNELS));
    }

    @Test
    public void lateLeadThrowsForwardsOnLateDeficitSitsAndCounters() {
        // Tier 1-2: from 75'. Leading at 60' is not late enough.
        assertFalse(has(eval(OpponentIdentity.KEY_COUNTER, 2,
                Arrays.asList("keep-shape"), 60, 1, 0),
                OpponentAdaptationEngine.THROW_FORWARDS_ON));
        assertTrue(has(eval(OpponentIdentity.KEY_COUNTER, 2,
                Arrays.asList("keep-shape"), 75, 1, 0),
                OpponentAdaptationEngine.THROW_FORWARDS_ON));
        // Tier 3+ reacts from 60'.
        assertTrue(has(eval(OpponentIdentity.KEY_COUNTER, 3,
                Arrays.asList("keep-shape"), 60, 2, 1),
                OpponentAdaptationEngine.THROW_FORWARDS_ON));
        assertTrue(has(eval(OpponentIdentity.KEY_DEEP_BLOCK, 3,
                Arrays.asList("keep-shape"), 75, 0, 1),
                OpponentAdaptationEngine.SIT_AND_COUNTER));
        // Level score: neither game-state rule fires.
        List<OpponentAdaptationEngine.Adaptation> level = eval(
                OpponentIdentity.KEY_COUNTER, 5, Arrays.asList("keep-shape"), 90, 1, 1);
        assertFalse(has(level, OpponentAdaptationEngine.THROW_FORWARDS_ON));
        assertFalse(has(level, OpponentAdaptationEngine.SIT_AND_COUNTER));
    }

    @Test
    public void eachRuleFiresOnceAndTierIsDeclared() {
        HashSet<String> fired = new HashSet<>(Arrays.asList(
                OpponentAdaptationEngine.DOUBLE_UP_FLANK));
        List<OpponentAdaptationEngine.Adaptation> out = OpponentAdaptationEngine.evaluate(
                OpponentIdentity.byKey(OpponentIdentity.KEY_DEEP_BLOCK), 5,
                Arrays.asList("switch-play", "switch-play"), 45, 0, 0, fired);
        assertFalse(has(out, OpponentAdaptationEngine.DOUBLE_UP_FLANK));
        String decl = OpponentAdaptationEngine.tierDeclaration(3);
        assertTrue(decl.contains("tier 3 of 5"));
        assertTrue(decl.contains("No hidden changes"));
        assertEquals(3, OpponentAdaptationEngine.repeatsNeeded(
                OpponentAdaptationEngine.GO_DIRECT_OVER_PRESS, 1));
        assertEquals(1, OpponentAdaptationEngine.repeatsNeeded(
                OpponentAdaptationEngine.GO_DIRECT_OVER_PRESS, 5));
    }
}
