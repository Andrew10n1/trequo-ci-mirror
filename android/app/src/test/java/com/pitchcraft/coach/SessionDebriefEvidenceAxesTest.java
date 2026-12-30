package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** SessionDebrief five-axis evidence profile (transform lane 1, FEAT-14):
    cue reading, causal reasoning, data check, decision quality (first
    attempts only) and justification — each with its n and last-evidence
    date, or "No evidence yet". Uses org.json, so it runs under the
    Robolectric runner. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionDebriefEvidenceAxesTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final long T1 = 1_700_000_000_000L;
    private static final long T2 = T1 + 60_000L;

    /** Reasoning that hits all four checks plus both depth moves. */
    static final String RICH = "We press now because the full-back is side-on and the trigger "
            + "is clear; if it fails we are stretched and the keeper plays out, so we switch unless "
            + "the midfielder drops — we would hold instead, and the second ball is ours.";

    private static JSONObject scenario(String id) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("theme", "Pressing");
        s.put("principle", "pressing-trigger");
        s.put("grounded", true);
        s.put("t", "Situation " + id);
        s.put("title", "Situation " + id);
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o-strong").put("t", "Press").put("v", "strong")
                .put("why", "The trigger is there.").put("cost", "Space behind."));
        s.put("options", options);
        JSONArray cues = new JSONArray();
        cues.put(new JSONObject().put("id", "c1").put("t", "Trigger").put("key", true));
        s.put("cues", cues);
        s.put("sources", new JSONArray());
        JSONObject keywords = new JSONObject();
        keywords.put("cue", new JSONArray(Arrays.asList("side-on", "trigger")));
        keywords.put("cost", new JSONArray(Arrays.asList("stretched", "fail")));
        keywords.put("change", new JSONArray(Arrays.asList("switch", "unless")));
        keywords.put("opponent", new JSONArray(Arrays.asList("keeper", "play out")));
        s.put("reasoningKeywords", keywords);
        JSONObject depth = new JSONObject();
        depth.put("counterfactual", new JSONArray(Arrays.asList("would hold")));
        depth.put("secondOrder", new JSONArray(Arrays.asList("second ball")));
        s.put("depthKeywords", depth);
        return s;
    }

    private static JSONArray scenarios() throws Exception {
        JSONArray out = new JSONArray();
        out.put(scenario("s1"));
        out.put(scenario("s2"));
        return out;
    }

    private static SessionDebrief.EvidenceAxis axis(List<SessionDebrief.EvidenceAxis> axes, String id) {
        for (SessionDebrief.EvidenceAxis axis : axes) {
            if (axis.id.equals(id)) return axis;
        }
        return null;
    }

    @Test
    public void emptyStoreHasFiveAxesWithNoEvidence() throws Exception {
        MapStore store = new MapStore();
        List<SessionDebrief.EvidenceAxis> axes = SessionDebrief.evidenceAxes(
                store, scenarios(), Arrays.asList("l1"), T2);
        assertEquals(5, axes.size());
        assertFalse(SessionDebrief.hasEvidenceAxes(axes));
        for (SessionDebrief.EvidenceAxis a : axes) {
            assertEquals(0, a.n);
            assertTrue(a.displayLine().contains("No evidence yet"));
        }
    }

    @Test
    public void attemptsAggregateIntoAxesWithLastDate() throws Exception {
        MapStore store = new MapStore();
        JSONArray sc = scenarios();
        DecisionEngine engine = new DecisionEngine(sc, store);
        engine.record("s1", "o-strong", Arrays.asList("c1"), RICH, T1);
        engine.record("s2", "o-strong", Arrays.asList("c1"), RICH, T2);
        List<SessionDebrief.EvidenceAxis> axes = SessionDebrief.evidenceAxes(
                store, sc, Arrays.asList("l1"), T2);
        assertTrue(SessionDebrief.hasEvidenceAxes(axes));
        // Two first attempts on grounded scenarios: every axis gets two
        // judged records, the newest dated at the second attempt.
        for (String id : new String[]{SkillEvidenceStore.CUE_READING,
                SkillEvidenceStore.CAUSAL_REASONING, SkillEvidenceStore.DATA_CHECK,
                SkillEvidenceStore.DECISION_QUALITY, SkillEvidenceStore.JUSTIFICATION}) {
            SessionDebrief.EvidenceAxis a = axis(axes, id);
            assertNotNull(id, a);
            assertEquals(2, a.n);
            assertEquals(T2, a.lastAt);
            assertTrue(a.displayLine().contains("n=2"));
        }
    }

    @Test
    public void axesRoundTripThroughDebriefJson() throws Exception {
        MapStore store = new MapStore();
        JSONArray sc = scenarios();
        DecisionEngine engine = new DecisionEngine(sc, store);
        engine.record("s1", "o-strong", Arrays.asList("c1"), RICH, T1);
        List<SessionDebrief.EvidenceAxis> axes = SessionDebrief.evidenceAxes(
                store, sc, Arrays.asList("l1"), T1);
        SessionDebrief debrief = SessionDebrief.build("session-1",
                Arrays.asList(SessionDebrief.LoopResult.unscored("ex1", "observation",
                        "unavailable", "", true)),
                null, T1);
        debrief.attachEvidenceAxes(axes);
        SessionDebrief read = SessionDebrief.fromJson(debrief.toJson());
        assertNotNull(read);
        assertEquals(5, read.evidenceAxes.size());
        assertEquals(1, axis(read.evidenceAxes, SkillEvidenceStore.CUE_READING).n);
        assertEquals(T1, axis(read.evidenceAxes, SkillEvidenceStore.CUE_READING).lastAt);
        assertEquals(1, axis(read.evidenceAxes, SkillEvidenceStore.DATA_CHECK).n);
    }

    @Test
    public void nullStoreStillReturnsFiveEmptyAxes() {
        List<SessionDebrief.EvidenceAxis> axes = SessionDebrief.evidenceAxes(
                null, new JSONArray(), Arrays.asList("l1"), T2);
        assertEquals(5, axes.size());
        assertFalse(SessionDebrief.hasEvidenceAxes(axes));
    }
}
