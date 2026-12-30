package com.pitchcraft.coach;

/* Scoring lane (4 Dec 2026): match analysis is graded for correctness, not just shape.
   - suggest() returns nothing below MIN_EVENTS (the low-block rule is vacuously true on an
     empty log; bugfix-k guarded n == 0, this lane widens it to the documented minimum).
   - check() blocks a named problem the facts object does not support (same thresholds
     suggest() uses), on a full facts object of at least MIN_EVENTS.
   - selfMark() stores the learner's self-mark against the ExpertGuides guide for the
     review's problem. */

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScoringMatchReviewTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject problem(String id) throws Exception {
        JSONObject p = new JSONObject();
        p.put("id", id);
        p.put("label", "Label " + id);
        p.put("principleHint", "transition");
        p.put("measure", "measure text");
        JSONObject session = new JSONObject();
        session.put("title", "Session " + id);
        session.put("constraint", "Keep it simple.");
        session.put("params", new JSONArray());
        JSONArray steps = new JSONArray();
        steps.put(new JSONObject().put("stage", "Opposed").put("form", "Play the block.").put("mins", 15)
                .put("points", new JSONArray().put("point one")));
        session.put("steps", steps);
        p.put("session", session);
        return p;
    }

    private static MatchReviewEngine engine(MapKv kv) throws Exception {
        JSONArray problems = new JSONArray();
        for (String id : new String[]{"turnovers", "rest-defence", "press-no-win", "low-block", "unclear"}) {
            problems.put(problem(id));
        }
        return new MatchReviewEngine(problems, kv);
    }

    private static JSONArray events(String type, String team, String zone, int n, int minute) throws Exception {
        JSONArray out = new JSONArray();
        for (int i = 0; i < n; i++) {
            out.put(new JSONObject().put("type", type).put("team", team).put("zone", zone)
                    .put("minute", minute).put("period", 1).put("time", 1_700_000_000_000L + i));
        }
        return out;
    }

    private static JSONArray concat(JSONArray... parts) throws Exception {
        JSONArray out = new JSONArray();
        for (JSONArray p : parts) for (int i = 0; i < p.length(); i++) out.put(p.optJSONObject(i));
        return out;
    }

    private static JSONObject input(String problemId, JSONObject facts) throws Exception {
        return new JSONObject()
                .put("problemId", problemId)
                .put("principle", "Rest defence 3+1 at all times")
                .put("interpretation", "We lose the ball in the middle because the pivot is not offering an angle.")
                .put("alternative", "The opponent pressed unusually high this match.")
                .put("disprove", "If turnovers happen equally with the pivot open.")
                .put("facts", facts);
    }

    @Test public void suggestNeedsAtLeastMinEvents() throws Exception {
        MatchReviewEngine e = engine(new MapKv());
        assertTrue(e.suggest(e.facts(new JSONArray())).isEmpty());
        JSONArray five = events("Turnover", "us", "Middle third", 5, 10);
        assertTrue("5 events cannot support any problem", e.suggest(e.facts(five)).isEmpty());
        JSONArray twelve = events("Turnover", "us", "Middle third", 12, 10);
        List<String> suggested = e.suggest(e.facts(twelve));
        assertTrue(suggested.toString(), suggested.contains("turnovers"));
    }

    @Test public void claimMismatchBlocksAProblemTheLogDoesNotShow() throws Exception {
        MatchReviewEngine e = engine(new MapKv());
        JSONArray twelvePasses = events("Key pass", "us", "Attacking third", 12, 10);
        JSONObject facts = e.facts(twelvePasses);
        JSONObject blocked = e.check(input("turnovers", facts));
        assertFalse(blocked.optBoolean("ok"));
        assertTrue(blocked.optJSONArray("flags").toString(),
                blocked.optJSONArray("flags").toString().contains("claim-mismatch"));
        try {
            e.build(input("turnovers", facts), 1000L);
            fail("building a review for a problem the log does not show must throw");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("does not show"));
        }
        JSONObject supported = e.check(input("low-block", facts));
        assertTrue("12 passes in the attacking third with no shots is a low-block log",
                supported.optBoolean("ok"));
    }

    @Test public void claimTestDoesNotBlockSmallOrForeignLogs() throws Exception {
        MatchReviewEngine e = engine(new MapKv());
        JSONArray five = events("Turnover", "us", "Middle third", 5, 10);
        JSONObject small = e.check(input("low-block", e.facts(five)));
        assertTrue("a 5-event log cannot adjudicate the claim", small.optBoolean("ok"));
        assertTrue(small.optJSONArray("warnings").toString().contains("small"));
        JSONObject foreign = e.check(input("turnovers", new JSONObject().put("n", 12)));
        assertTrue("facts without us/them/zones cannot be adjudicated", foreign.optBoolean("ok"));
        JSONObject unclear = e.check(input("unclear", e.facts(events("Key pass", "us", "Attacking third", 12, 10))));
        assertTrue("unclear is the problem for a log that shows nothing", unclear.optBoolean("ok"));
    }

    @Test public void selfMarkIsStoredWithTheReview() throws Exception {
        MapKv kv = new MapKv();
        MatchReviewEngine e = engine(kv);
        JSONArray twelve = events("Turnover", "us", "Middle third", 12, 10);
        JSONObject built = e.build(input("turnovers", e.facts(twelve)), 1000L);
        String id = built.optString("id");
        ExpertGuides.Guide guide = MatchReviewEngine.selfMarkGuide("turnovers");
        assertNotNull(guide);
        assertEquals("ch3", guide.id);
        JSONArray checked = new JSONArray();
        checked.put(true).put(false).put(true).put(false);
        JSONObject marked = e.selfMark(id, checked, 2000L);
        JSONObject selfMark = marked.optJSONObject("selfMark");
        assertEquals("ch3", selfMark.optString("guideId"));
        assertEquals(2, selfMark.optInt("checked"));
        assertEquals(4, selfMark.optInt("total"));
        assertEquals(2000L, selfMark.optLong("at"));
        MatchReviewEngine reopened = engine(kv);
        assertEquals("the self-mark survives a reload", 2,
                reopened.reviews().getJSONObject(0).optJSONObject("selfMark").optInt("checked"));
        try {
            e.selfMark(id, new JSONArray().put(true), 3000L);
            fail("a partial mark must throw");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("every guide point"));
        }
        assertNull("unclear has no guide", MatchReviewEngine.selfMarkGuide("unclear"));
    }
}
