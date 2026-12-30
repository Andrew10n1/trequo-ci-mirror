package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/*
 * I-2 (6 Dec 2026): two session shapes chosen from rolling first-attempt accuracy. A struggling
 * learner gets a short repeated cue; a strong one gets a longer interleaved session; too little
 * evidence is never read as a diagnosis.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionShapeTest {

    private static JSONArray attempts(String... verdicts) {
        JSONArray out = new JSONArray();
        for (String v : verdicts) {
            try {
                out.put(new JSONObject().put("verdict", v).put("first", true));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }
        return out;
    }

    @Test public void tooLittleEvidenceStaysSteadyAndSaysSo() {
        JSONObject plan = SessionShape.plan(attempts("strong", "strong"));
        assertEquals(SessionShape.STEADY, plan.optString("shape"));
        assertEquals(-1.0, SessionShape.accuracy(attempts("strong", "strong")), 0.0001);
        assertTrue(plan.optString("line").startsWith("Too little first-attempt evidence yet"));
    }

    @Test public void aStrugglingLearnerGetsAShortSingleCueSession() {
        JSONObject plan = SessionShape.plan(attempts("weak", "risky", "weak", "defensible"));
        assertEquals(SessionShape.STRUGGLING, plan.optString("shape"));
        assertEquals(10, plan.optInt("minutes"));
        assertEquals(1, plan.optInt("concepts"));
        assertFalse(plan.optBoolean("interleave"));
        assertTrue(plan.optString("line").contains("0% strong"));
    }

    @Test public void aStrongLearnerGetsALongerInterleavedSession() {
        JSONObject plan = SessionShape.plan(attempts("strong", "strong", "strong", "defensible"));
        assertEquals(SessionShape.STRONG, plan.optString("shape"));
        assertEquals(25, plan.optInt("minutes"));
        assertEquals(4, plan.optInt("concepts"));
        assertTrue(plan.optBoolean("interleave"));
    }

    @Test public void theMiddleBandIsSteadyAndNotInterleaved() {
        JSONObject plan = SessionShape.plan(attempts("strong", "strong", "risky", "weak"));
        assertEquals(SessionShape.STEADY, plan.optString("shape"));
        assertEquals(15, plan.optInt("minutes"));
        assertFalse("a mid learner is not yet asked to interleave", plan.optBoolean("interleave"));
    }

    @Test public void retriesAndUnknownVerdictsAreIgnored() throws Exception {
        JSONArray list = new JSONArray();
        list.put(new JSONObject().put("verdict", "strong").put("first", true));
        for (int i = 0; i < 8; i++) list.put(new JSONObject().put("verdict", "weak").put("first", false));
        list.put(new JSONObject().put("verdict", "unknown").put("first", true));
        assertEquals(-1.0, SessionShape.accuracy(list), 0.0001);
    }

    @Test public void onlyTheLastTenFirstAttemptsCount() {
        // All twelve would read 33% (struggling); the newest ten are 4 strong of 10 = 40%, steady.
        String[] mixed = new String[]{
                "weak", "weak", "weak", "weak", "weak", "weak", "weak", "weak",
                "strong", "strong", "strong", "strong"};
        JSONObject plan = SessionShape.plan(attempts(mixed));
        assertEquals(SessionShape.STEADY, plan.optString("shape"));
        assertEquals(0.4, SessionShape.accuracy(attempts(mixed)), 0.0001);
    }
}
