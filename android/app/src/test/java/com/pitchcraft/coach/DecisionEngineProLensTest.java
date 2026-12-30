package com.pitchcraft.coach;

/* P0-4 (2026-12-05): discrimination ladder — deterministic Pro-lens second pass.
   proLensCheck() scores a Pro-level answer against the scenario's authored proLensKeywords
   (mechanism / tradeOff / opponentAdjustment / counter / fallback), scoring only the added
   Pro elements, never the C answer. Runs under Robolectric; not device proof. */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class DecisionEngineProLensTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject scenario(String id) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("title", "Title " + id);
        s.put("setup", "Setup " + id);
        JSONObject kw = new JSONObject();
        kw.put("mechanism", new JSONArray().put("pivot").put("drop"));
        kw.put("tradeOff", new JSONArray().put("turnover").put("pressed"));
        kw.put("opponentAdjustment", new JSONArray().put("switch").put("play out"));
        kw.put("counter", new JSONArray().put("hold").put("compact"));
        kw.put("fallback", new JSONArray().put("low block").put("not change"));
        s.put("proLensKeywords", kw);
        return s;
    }

    @Test public void proAnswerScoresAllFiveElements() throws Exception {
        JSONObject s = scenario("s1");
        String reasoning = "The pivot drops between the centre-backs to escape the press; the trade-off is a "
                + "possible turnover if pressed. If they switch and play out, we hold compact and fall back "
                + "to a low block rather than changing shape.";
        JSONObject r = DecisionEngine.proLensCheck(s, reasoning);
        assertEquals(5, r.optInt("score"));
        assertTrue("missed must be empty for a full Pro answer", r.optJSONArray("missed").length() == 0);
    }

    @Test public void proAnswerScoresOnlyAddedElementsNotRepeatedCAnswer() throws Exception {
        JSONObject s = scenario("s1");
        String reasoning = "We press because the trigger is on. The press wins the ball high. Pressing is good.";
        JSONObject r = DecisionEngine.proLensCheck(s, reasoning);
        assertTrue("a C-style answer must score low on Pro elements", r.optInt("score") <= 1);
        assertTrue("must name the missed Pro elements", r.optJSONArray("missed").length() > 0);
    }

    @Test public void missingKeywordSetFailsThatElement() throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", "s1");
        s.put("title", "t");
        s.put("setup", "setup");
        // no proLensKeywords at all: every element fails
        JSONObject r = DecisionEngine.proLensCheck(s, "any reasoning at all");
        assertEquals(0, r.optInt("score"));
        assertEquals(5, r.optJSONArray("missed").length());
    }
}
