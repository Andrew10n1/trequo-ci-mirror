package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Coaching attributes (FmAttributes): evidence rules, unrated start, technical not invented. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FmAttributesTest {

    private static final String TODAY = "2026-12-16";

    private static FmAttributes.Attribute find(List<FmAttributes.Attribute> list, String name) {
        for (FmAttributes.Attribute a : list) if (a.name.equals(name)) return a;
        throw new AssertionError("missing " + name);
    }

    private static JSONArray scenarios() throws Exception {
        return new JSONArray()
                .put(new JSONObject().put("id", "s-attack").put("principle", "overload-2v1"))
                .put(new JSONObject().put("id", "s-defend").put("principle", "pressing-trigger"));
    }

    private static JSONObject attempt(String scenario, String verdict) throws Exception {
        return new JSONObject().put("scenarioId", scenario).put("verdict", verdict);
    }

    @Test public void noEvidenceIsUnratedEverywhere() throws Exception {
        List<FmAttributes.Attribute> all = FmAttributes.build(new JSONArray(), scenarios(), null, TODAY);
        assertEquals(6, all.size());
        for (FmAttributes.Attribute a : all) {
            assertFalse(a.name, a.rated());
        }
    }

    @Test public void technicalIsUnratedWithoutObservations() throws Exception {
        List<FmAttributes.Attribute> all = FmAttributes.build(new JSONArray()
                .put(attempt("s-attack", "strong")), scenarios(), null, TODAY);
        FmAttributes.Attribute technical = find(all, FmAttributes.TECHNICAL);
        assertFalse(technical.rated());
        assertTrue(technical.line.contains("D-Jugend technical observations"));
    }

    @Test public void strongAttackingDecisionsRateAttackingTwentyAndLeaveDefendingUnrated() throws Exception {
        JSONArray attempts = new JSONArray()
                .put(attempt("s-attack", "strong")).put(attempt("s-attack", "strong"));
        List<FmAttributes.Attribute> all = FmAttributes.build(attempts, scenarios(), null, TODAY);
        assertEquals(20, find(all, FmAttributes.ATTACKING).rating);
        assertEquals(2, find(all, FmAttributes.ATTACKING).n);
        assertEquals(20, find(all, FmAttributes.TACTICAL).rating);
        assertFalse(find(all, FmAttributes.DEFENDING).rated());
    }

    @Test public void weakDecisionsOnDefendingPullDefendingDown() throws Exception {
        JSONArray attempts = new JSONArray().put(attempt("s-defend", "weak")).put(attempt("s-defend", "weak"));
        List<FmAttributes.Attribute> all = FmAttributes.build(attempts, scenarios(), null, TODAY);
        assertEquals(1, find(all, FmAttributes.DEFENDING).rating);
        assertTrue(find(all, FmAttributes.DEFENDING).line.contains("Developing"));
    }

    @Test public void youthGoalsAndCheckInCoverageUseTheirRules() throws Exception {
        JSONObject p = new JSONObject().put("alias", "A").put("ageBand", "u12")
                .put("goals", new JSONArray()
                        .put(new JSONObject().put("status", "done"))
                        .put(new JSONObject().put("status", "open")))
                .put("checkins", new JSONArray().put(new JSONObject().put("at", "2026-12-15").put("enjoyment", 4)));
        JSONObject data = new JSONObject().put("players", new JSONArray().put(p));
        List<FmAttributes.Attribute> all = FmAttributes.build(new JSONArray(), scenarios(), data, TODAY);
        // half the goals are done: level 3, rating 20
        assertEquals(20, find(all, FmAttributes.YOUTH).rating);
        // the one player checked in one day ago: 100% coverage, level 3
        assertEquals(20, find(all, FmAttributes.PEOPLE).rating);
    }

    @Test public void verdictMappingIsStrongThreeDefensibleTwoElseOne() {
        assertEquals(3.0, FmAttributes.verdictLevel("strong"), 0.0);
        assertEquals(2.0, FmAttributes.verdictLevel("defensible"), 0.0);
        assertEquals(1.0, FmAttributes.verdictLevel("weak"), 0.0);
    }

    @Test public void coverageAndGoalThresholds() {
        assertEquals(3.0, FmAttributes.coverageLevel(4, 5), 0.0);
        assertEquals(2.0, FmAttributes.coverageLevel(1, 2), 0.0);
        assertEquals(1.0, FmAttributes.coverageLevel(1, 5), 0.0);
        assertEquals(-1.0, FmAttributes.coverageLevel(0, 0), 0.0);
        assertEquals(2.0, FmAttributes.goalLevel(1, 4), 0.0);
    }
}
