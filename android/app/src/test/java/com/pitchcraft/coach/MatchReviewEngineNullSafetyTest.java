package com.pitchcraft.coach;

/* J4/J5/J7 (2026-12-04): a stored review whose problem template is gone, and a
   non-object element in the problems / params / steps arrays, must never NPE.
   setParams() used to dereference problem() without a null-check (the update
   tap catches only JSONException | NumberFormatException), resolveParams() and
   render() dereferenced problem/session/steps/elements, and problem() itself
   dereferenced a non-object problems element. There was also no way to delete
   a stale review at all. L2 follow-up (2026-12-04): the same treatment for the
   paths J4/J5 missed — followUp() dereferenced a non-object review element and
   a missing observed object, setParams()/toSessionDraft() dereferenced a missing
   action, suggest() dereferenced a missing zones object, coachSummary()
   dereferenced a missing observed/action. Written, not run here (no Java/Android toolchain on
   this VM).
   Merge with feedback-loop (2026-12-04): three tests carried over from the branch's K2
   version of this file — the non-object-element followUp/setParams test, the
   non-object-steps draft test, and the bare-review coachSummary test. The branch's two
   repair tests (setParams/toSessionDraft rebuilding a missing action) are NOT carried
   over: the L2 contract throws IllegalArgumentException for a missing action instead,
   pinned by setParamsOnReviewWithoutActionThrows / toSessionDraftWithoutActionThrows. */

import static org.junit.Assert.*;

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
public class MatchReviewEngineNullSafetyTest {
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
        a.put("not-an-object");
        a.put(problem(id));
        a.put(42);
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

    @Test public void problemSkipsNonObjectElements() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        assertNotNull(e.problem("turnovers"));
        assertEquals("Label turnovers", e.problem("turnovers").optString("label"));
        assertNull(e.problem("missing"));
    }

    @Test public void resolveParamsSurvivesNullProblemSessionAndElements() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        assertEquals(0, e.resolveParams(null, new JSONObject()).length());
        JSONObject noSession = new JSONObject().put("id", "turnovers");
        assertEquals(0, e.resolveParams(noSession, new JSONObject()).length());
        JSONObject p = problem("turnovers");
        p.getJSONObject("session").getJSONArray("params").put("not-an-object");
        JSONObject out = e.resolveParams(p, new JSONObject().put("reps", 5));
        assertEquals(5, out.optInt("reps"));
        JSONObject defaults = e.resolveParams(p, new JSONObject());
        assertEquals(3, defaults.optInt("reps"));
    }

    @Test public void renderSurvivesNullProblemSessionStepsAndElements() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        JSONObject empty = e.render(null, new JSONObject());
        assertEquals(0, empty.optJSONArray("steps").length());
        assertEquals("", empty.optString("title"));
        JSONObject noSession = new JSONObject().put("id", "turnovers");
        assertEquals(0, e.render(noSession, new JSONObject()).optJSONArray("steps").length());
        JSONObject p = problem("turnovers");
        p.getJSONObject("session").getJSONArray("steps").put("not-an-object");
        JSONObject rendered = e.render(p, e.resolveParams(p, new JSONObject()));
        assertEquals(1, rendered.optJSONArray("steps").length());
        assertTrue(rendered.optJSONArray("steps").getJSONObject(0).optString("form").contains("Play 3 reps"));
    }

    @Test public void setParamsOnStaleReviewThrowsProblemNoLongerAvailable() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e1 = new MatchReviewEngine(problemsWith("turnovers"), store);
        JSONObject built = e1.build(buildInput("turnovers"), 1000L);
        String id = built.optString("id");
        // The template is gone in the new engine, but the stored review remains.
        MatchReviewEngine e2 = new MatchReviewEngine(new JSONArray(), store);
        assertEquals(1, e2.reviews().length());
        try {
            e2.setParams(id, new JSONObject().put("reps", 5));
            fail("setParams on a stale review must throw");
        } catch (IllegalArgumentException expected) {
            assertEquals("problem no longer available", expected.getMessage());
        }
        assertEquals("stale review is left untouched", 1, e2.reviews().length());
    }

    @Test public void deleteReviewRemovesStaleReviewAndPersists() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e1 = new MatchReviewEngine(problemsWith("turnovers"), store);
        JSONObject built = e1.build(buildInput("turnovers"), 1000L);
        String id = built.optString("id");
        MatchReviewEngine e2 = new MatchReviewEngine(new JSONArray(), store);
        e2.deleteReview(id);
        assertEquals(0, e2.reviews().length());
        assertEquals("a fresh engine on the same store sees no reviews",
                0, new MatchReviewEngine(new JSONArray(), store).reviews().length());
        try {
            e2.deleteReview("no-such-review");
            fail("deleteReview on an unknown id must throw");
        } catch (IllegalArgumentException expected) {
            assertEquals("Review not found", expected.getMessage());
        }
    }

    @Test public void buildOnUnknownProblemIdStillThrowsChooseProblem() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        try {
            e.build(buildInput("gone"), 1000L);
            fail("build on an unknown problem id must throw");
        } catch (IllegalArgumentException expected) {
            assertEquals("Choose the coaching problem first.", expected.getMessage());
        }
    }

    private static void stripFromStoredReview(MapKv store, String id, String... keys) throws Exception {
        JSONObject s = new JSONObject(store.get(MatchReviewEngine.KEY, "{}"));
        JSONArray rs = s.optJSONArray("reviews");
        for (int i = 0; i < rs.length(); i++) {
            JSONObject r = rs.optJSONObject(i);
            if (r != null && id.equals(r.optString("id"))) for (String k : keys) r.remove(k);
        }
        store.put(MatchReviewEngine.KEY, s.toString());
    }

    /** Rewrite the stored blob so the saved review loses one key (or gains a junk element). Carried over from the branch's K2 version; used by followUpAndSetParamsSkipNonObjectReviewElements below. */
    private static void mutateStoredReview(MapKv store, String removeKey, boolean junkFirst) throws Exception {
        JSONObject root = new JSONObject(store.get(MatchReviewEngine.KEY, "{}"));
        JSONArray reviews = root.optJSONArray("reviews");
        JSONArray next = new JSONArray();
        if (junkFirst) next.put("not-an-object");
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (removeKey != null && r != null) r.remove(removeKey);
            next.put(r);
        }
        root.put("reviews", next);
        store.put(MatchReviewEngine.KEY, root.toString());
    }

    @Test public void followUpSkipsNonObjectElementsAndMissingObserved() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e1 = new MatchReviewEngine(problemsWith("turnovers"), store);
        JSONObject built = e1.build(buildInput("turnovers"), 1000L);
        String id = built.optString("id");
        // a non-object element and a review without observed in the stored array
        JSONObject s = new JSONObject(store.get(MatchReviewEngine.KEY, "{}"));
        JSONArray rs = s.optJSONArray("reviews");
        JSONArray mixed = new JSONArray();
        mixed.put("not-an-object");
        mixed.put(new JSONObject().put("id", "mr-bare").put("problemId", "turnovers").put("problem", "Bare review"));
        for (int i = 0; i < rs.length(); i++) mixed.put(rs.get(i));
        s.put("reviews", mixed);
        store.put(MatchReviewEngine.KEY, s.toString());
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        JSONObject facts = new JSONObject().put("n", 12).put("us", new JSONObject().put("turnover", 1));
        JSONObject done = e2.followUp(id, facts, "saw fewer turnovers", 2000L);
        assertEquals("followed-up", done.optString("status"));
        JSONObject bareDone = e2.followUp("mr-bare", facts, "no baseline", 3000L);
        assertEquals("followed-up", bareDone.optString("status"));
        JSONObject nullFacts = e2.followUp(id, null, "no log", 4000L);
        assertEquals("followed-up", nullFacts.optString("status"));
    }

    @Test public void setParamsOnReviewWithoutActionThrows() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e1 = new MatchReviewEngine(problemsWith("turnovers"), store);
        String id = e1.build(buildInput("turnovers"), 1000L).optString("id");
        stripFromStoredReview(store, id, "action");
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        try {
            e2.setParams(id, new JSONObject().put("reps", 5));
            fail("setParams on a review without action must throw");
        } catch (IllegalArgumentException expected) {
            assertEquals("This review's training plan is no longer available.", expected.getMessage());
        }
    }

    @Test public void toSessionDraftWithoutActionThrows() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e1 = new MatchReviewEngine(problemsWith("turnovers"), store);
        String id = e1.build(buildInput("turnovers"), 1000L).optString("id");
        stripFromStoredReview(store, id, "action");
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        try {
            MatchReviewEngine.toSessionDraft(e2.reviews().optJSONObject(0), "U13", 12);
            fail("toSessionDraft on a review without action must throw");
        } catch (IllegalArgumentException expected) {
            assertEquals("This review's training plan is no longer available.", expected.getMessage());
        }
    }

    @Test public void suggestReturnsEmptyForNullOrPartialFacts() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        assertTrue(e.suggest(null).isEmpty());
        assertTrue(e.suggest(new JSONObject()).isEmpty());
        JSONObject noZones = new JSONObject().put("us", new JSONObject().put("turnover", 5)).put("them", new JSONObject());
        assertTrue(e.suggest(noZones).isEmpty());
    }

    @Test public void coachSummarySurvivesMissingObservedAndAction() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e1 = new MatchReviewEngine(problemsWith("turnovers"), store);
        String id = e1.build(buildInput("turnovers"), 1000L).optString("id");
        stripFromStoredReview(store, id, "observed", "action");
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        String summary = MatchReviewEngine.coachSummary(e2.reviews().optJSONObject(0));
        assertTrue(summary.contains("Label turnovers"));
    }

    /* Carried over from the branch's K2 version of this file (merge with main, 2026-12-04).
       All three assert behaviour the L2 engine keeps: non-object elements are skipped,
       a missing action throws (never silently rebuilt) while non-object steps are skipped. */

    @Test public void followUpAndSetParamsSkipNonObjectReviewElements() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e1 = new MatchReviewEngine(problemsWith("turnovers"), store);
        String id = e1.build(buildInput("turnovers"), 1000L).optString("id");
        mutateStoredReview(store, null, true);
        MatchReviewEngine e2 = new MatchReviewEngine(problemsWith("turnovers"), store);
        assertEquals(2, e2.reviews().length());
        JSONObject facts = new JSONObject().put("n", 12).put("ids", new JSONArray());
        assertNotNull(e2.followUp(id, facts, "note", 2000L).optJSONObject("followUp"));
        assertNotNull(e2.setParams(id, new JSONObject().put("reps", 5)));
    }

    @Test public void toSessionDraftSkipsNonObjectSteps() throws Exception {
        // The missing-action half of the branch's K2 test is dropped: the L2 engine
        // throws for a review without an action (see toSessionDraftWithoutActionThrows).
        // The non-object-steps half stands: a foreign step element is skipped, never dereferenced.
        JSONObject withJunk = new JSONObject()
                .put("id", "mr-1")
                .put("problem", "Turnovers when we press high")
                .put("principle", "Press with cover behind")
                .put("action", new JSONObject().put("steps", new JSONArray().put("not-an-object")));
        JSONObject draft = MatchReviewEngine.toSessionDraft(withJunk, "", 0);
        assertEquals(0, draft.optJSONArray("steps").length());
        assertEquals(0, draft.optInt("minutes"));
    }

    @Test public void coachSummaryOnBareReviewShowsZeroEvents() throws Exception {
        // Renamed from the branch's coachSummarySurvivesMissingObservedAndAction (same
        // assertions, new name: main's file already has a test of that name).
        JSONObject bare = new JSONObject()
                .put("problem", "Turnovers when we press high")
                .put("principle", "Press with cover behind")
                .put("interpretation", "Turnovers happen when we press without cover");
        String summary = MatchReviewEngine.coachSummary(bare);
        assertTrue(summary.contains("0 events"));
    }
}
