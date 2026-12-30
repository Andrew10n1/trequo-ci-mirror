package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane E (3 Dec 2026). Robolectric: the feedback environment is additive — existing environments
 * keep their order, and Feedback leads with what was practised. Written, not run (no toolchain here).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachIntelligenceEvidenceFeedbackTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static JSONArray tracks() throws Exception {
        return new JSONArray("[{\"id\":\"t1\",\"name\":\"Pressing\",\"lessons\":["
                + "{\"id\":\"a\",\"name\":\"Trigger\"}]}]");
    }

    @Test
    public void feedbackEnvironmentLeadsWithPractice() throws Exception {
        MapStore store = new MapStore();
        store.put("practice.a", "1");
        store.put("match.events", "[{}]");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(
                store, tracks(), CoachIntelligenceEvidence.ENV_FEEDBACK);
        assertTrue(s.hasEvidence());
        assertFalse(s.facts.isEmpty());
        assertEquals("practice", s.facts.get(0).key);
    }

    @Test
    public void sameEvidenceOrdersDifferentlyInAnalyse() throws Exception {
        MapStore store = new MapStore();
        store.put("practice.a", "1");
        store.put("match.events", "[{}]");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(
                store, tracks(), CoachIntelligenceEvidence.ENV_ANALYSE);
        assertEquals("match", s.facts.get(0).key);
    }

    @Test
    public void feedbackQuestionsAskAboutTheRubricAxis() throws Exception {
        MapStore store = new MapStore();
        store.put("practice.a", "1");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(
                store, tracks(), CoachIntelligenceEvidence.ENV_FEEDBACK);
        boolean asksAboutAxis = false;
        for (String q : s.questions) if (q.contains("rubric axis")) asksAboutAxis = true;
        assertTrue(asksAboutAxis);
    }

    @Test
    public void emptyStoreHasNoEvidenceInFeedback() throws Exception {
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(
                new MapStore(), tracks(), CoachIntelligenceEvidence.ENV_FEEDBACK);
        assertFalse(s.hasEvidence());
        assertTrue(s.reading.contains("No stored evidence"));
    }
}
