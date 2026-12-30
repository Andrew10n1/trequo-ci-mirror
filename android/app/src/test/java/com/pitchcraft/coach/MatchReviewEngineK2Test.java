package com.pitchcraft.coach;

/* K2 + K19 (2026-12-04): a stored review whose parts are missing or non-object,
   and a MatchReviewEngine built with null problems, must never NPE.
   Before the fix, paintPast() dereferenced a non-object review element and missing
   observed/action/steps/params; setParams() called action.put(...) on a null action;
   followUp() dereferenced the review/observed/oldIds; toSessionDraft() dereferenced
   the action/steps; coachSummary() dereferenced observed/action; and the constructor
   stored a null problems array that problem() then called .length() on.
   Written, not run here (no Java/Android toolchain on this VM). */

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.HashMap;
import java.util.Map;

// Robolectric: these tests touch org.json, which is only a stub on the plain JVM —
// without the runner every test errors before its first assertion (2026-12-04).
@RunWith(RobolectricTestRunner.class)
public class MatchReviewEngineK2Test {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject problem(String id) throws Exception {
        JSONObject p = new JSONObject();
        p.put("id", id);
        p.put("label", "Label " + id);
        p.put("measure", "measure text");
        JSONObject session = new JSONObject();
        session.put("title", "Session " + id);
        session.put("constraint", "Keep {reps} reps.");
        JSONArray params = new JSONArray();
        params.put(new JSONObject().put("id", "reps").put("label", "Reps").put("value", 3));
        session.put("params", params);
        JSONArray steps = new JSONArray();
        steps.put(new JSONObject().put("stage", "Opposed").put("form", "Play {reps} reps").put("mins", 15)
                .put("points", new JSONArray().put("point one")));
        session.put("steps", steps);
        p.put("session", session);
        return p;
    }

    private static JSONArray problemsWith(String id) throws Exception {
        JSONArray a = new JSONArray();
        a.put(problem(id));
        return a;
    }

    private static JSONObject buildInput(String problemId) throws Exception {
        return new JSONObject()
                .put("problemId", problemId)
                .put("principle", "We want to press high up the pitch")
                .put("interpretation", "Turnovers happen when we press without cover")
                .put("alternative", "Maybe the opponent simply plays through us well")
                .put("disprove", "We would see turnovers fall when cover arrives")
                .put("facts", new JSONObject().put("n", 12));
    }

    /** Builds one review, then strips the named keys from the stored review JSON. */
    private static String buildAndStrip(MapKv store, String... keys) throws Exception {
        MatchReviewEngine e1 = new MatchReviewEngine(problemsWith("turnovers"), store);
        String id = e1.build(buildInput("turnovers"), 1000L).optString("id");
        JSONObject root = new JSONObject(store.get(MatchReviewEngine.KEY, "{}"));
        JSONObject r = root.getJSONArray("reviews").getJSONObject(0);
        for (String k : keys) r.remove(k);
        store.put(MatchReviewEngine.KEY, root.toString());
        return id;
    }

    @Test public void constructorWithNullProblemsIsEmptyNotNpe() {
        MatchReviewEngine e = new MatchReviewEngine(null, new MapKv());
        assertEquals(0, e.problems().length());
        assertNull(e.problem("turnovers"));
        assertTrue(e.suggest(e.facts(new JSONArray())).isEmpty());
    }

    @Test public void setParamsOnReviewWithoutActionThrows() throws Exception {
        // Main's J5 contract (2026-12-05 merge): a stored review without "action"
        // fails with "no longer available" instead of being rebuilt — the K2
        // rebuild is superseded; the remedy for a stale review is deleteReview (J4).
        MapKv store = new MapKv();
        String id = buildAndStrip(store, "action");
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        assertEquals(1, e2.reviews().length());
        try {
            e2.setParams(id, new JSONObject().put("reps", 5));
            fail("setParams on a review without action must throw");
        } catch (IllegalArgumentException expected) {
            assertEquals("This review's training plan is no longer available.", expected.getMessage());
        }
    }

    @Test public void followUpWithMissingObservedAndNullFacts() throws Exception {
        MapKv store = new MapKv();
        String id = buildAndStrip(store, "observed");
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        JSONObject r = e2.followUp(id, new JSONObject().put("n", 12), "Saw fewer turnovers", 2000L);
        assertEquals("followed-up", r.optString("status"));
        assertNotNull(r.optJSONObject("followUp"));
        // And a null current log is an empty log, not a crash.
        JSONObject r2 = e2.followUp(id, null, "Again", 3000L);
        assertEquals("followed-up", r2.optString("status"));
    }

    @Test public void toSessionDraftWithoutActionThrows() throws Exception {
        // Main's J5 contract (2026-12-05 merge): a stored review without "action"
        // fails with "no longer available" — the K2 empty-steps draft is superseded.
        MapKv store = new MapKv();
        buildAndStrip(store, "action");
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        try {
            MatchReviewEngine.toSessionDraft(e2.reviews().getJSONObject(0), "", 0);
            fail("toSessionDraft on a review without action must throw");
        } catch (IllegalArgumentException expected) {
            assertEquals("This review's training plan is no longer available.", expected.getMessage());
        }
    }

    @Test public void toSessionDraftNullReviewThrowsNoReviewToSend() {
        try {
            MatchReviewEngine.toSessionDraft(null, "", 0);
            fail("toSessionDraft(null) must throw");
        } catch (IllegalArgumentException expected) {
            // Main's wording for the same guard (2026-12-05 merge, PR #4 rule).
            assertEquals("No review to send.", expected.getMessage());
        }
    }

    @Test public void coachSummaryWithMissingObservedAndAction() throws Exception {
        MapKv store = new MapKv();
        buildAndStrip(store, "observed", "action");
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        String s = MatchReviewEngine.coachSummary(e2.reviews().getJSONObject(0));
        assertTrue(s.contains("Label turnovers"));
        assertTrue(s.contains("0 events"));
        assertEquals("Match review unavailable.", MatchReviewEngine.coachSummary(null));
    }

    @Test public void nonObjectReviewElementIsSkipped() throws Exception {
        MapKv store = new MapKv();
        String id = buildAndStrip(store);
        JSONObject root = new JSONObject(store.get(MatchReviewEngine.KEY, "{}"));
        JSONArray reviews = root.getJSONArray("reviews");
        JSONArray mixed = new JSONArray();
        mixed.put("not-an-object");
        mixed.put(reviews.getJSONObject(0));
        mixed.put(42);
        root.put("reviews", mixed);
        store.put(MatchReviewEngine.KEY, root.toString());
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        assertEquals(3, e2.reviews().length());
        // setParams / followUp iterate the array and must skip the bad elements.
        assertNotNull(e2.setParams(id, new JSONObject().put("reps", 4)));
        assertNotNull(e2.followUp(id, new JSONObject().put("n", 12), "note", 2000L));
    }
}
