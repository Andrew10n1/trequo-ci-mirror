package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Scoring lane (#8, #3c): stored GameLab results per scenario, phase coverage as
 * the "demonstrated" bar, and honest grounded labelling — every scenario on main
 * is an authored situation, not drawn from a real match, and says so.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScoringGameLabTest {

    @Test public void allFivePhasesReachableByCoveredScenarios() {
        java.util.Set<String> all = new java.util.TreeSet<>();
        for (GameLabEngine.Scenario s : GameLabEngine.SCENARIOS) {
            assertTrue("scenario " + s.id + " names at least one phase", s.phases.length > 0);
            for (String p : s.phases) all.add(p);
        }
        assertEquals(new java.util.TreeSet<>(java.util.Arrays.asList(GameLabEngine.PHASES)), all);
    }

    @Test public void exactlyOneScenarioGroundedFromARealMatch() {
        int grounded = 0;
        for (GameLabEngine.Scenario s : GameLabEngine.SCENARIOS) {
            if (s.grounded) {
                grounded++;
                assertEquals("ht-lead-21", s.id);
                assertTrue(s.groundedNote.contains("France v Croatia"));
            } else {
                assertTrue(s.groundedNote.contains("not drawn from a real match"));
            }
        }
        assertEquals(1, grounded);
    }

    @Test public void groundedBuilderRecordsSourceAndMatch() {
        GameLabEngine.Scenario s = new GameLabEngine.Scenario("t", "opp", "title", "sit",
                new String[]{}, new String[]{});
        s.grounded("StatsBomb", "Arsenal v Man City, 2024-03-31");
        assertTrue(s.grounded);
        assertTrue(s.groundedNote.contains("Arsenal v Man City, 2024-03-31"));
        assertTrue(s.groundedNote.contains("StatsBomb"));
    }

    @Test public void parseResultsIsBestEffort() throws Exception {
        assertEquals(0, GameLabEngine.parseResults(null).length());
        assertEquals(0, GameLabEngine.parseResults("").length());
        assertEquals(0, GameLabEngine.parseResults("not json").length());
        JSONObject parsed = GameLabEngine.parseResults("{\"hp-buildup\": {\"status\": \"covered\"}}");
        assertEquals("covered", parsed.getJSONObject("hp-buildup").getString("status"));
    }

    @Test public void countStatusAndCoveredPhases() throws Exception {
        JSONObject stored = new JSONObject();
        stored.put("hp-buildup", new JSONObject().put("status", "covered"));
        stored.put("ct-loss", new JSONObject().put("status", "covered"));
        stored.put("lb-patience", new JSONObject().put("status", "partial"));
        stored.put("lead-80", new JSONObject().put("status", "exposed"));
        stored.put("unknown-id", new JSONObject().put("status", "covered"));
        assertEquals(3, GameLabEngine.countStatus(stored, "covered"));
        assertEquals(1, GameLabEngine.countStatus(stored, "partial"));
        assertEquals(1, GameLabEngine.countStatus(stored, "exposed"));
        assertEquals(0, GameLabEngine.countStatus(null, "covered"));
        java.util.Set<String> phases = GameLabEngine.coveredPhases(stored);
        // hp-buildup covers buildUp; ct-loss covers transDef, attack, defend.
        assertTrue(phases.contains("buildUp"));
        assertTrue(phases.contains("transDef"));
        assertTrue(phases.contains("attack"));
        assertTrue(phases.contains("defend"));
        assertFalse(phases.contains("transAtt"));
    }

    @Test public void byIdFindsKnownAndMissesUnknown() {
        assertEquals("hp-buildup", GameLabEngine.byId("hp-buildup").id);
        assertNull(GameLabEngine.byId("no-such-scenario"));
        assertNull(GameLabEngine.byId(null));
    }
}
