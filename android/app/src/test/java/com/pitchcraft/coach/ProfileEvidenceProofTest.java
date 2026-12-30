package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane F: the Profile notebook's proof list and next step. Pure logic over the store;
 * mirrors ProfileEvidenceTest. Written, not run (no toolchain in this lane).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ProfileEvidenceProofTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    static JSONArray tracks() throws Exception {
        return new JSONArray("[{\"id\":\"t1\",\"name\":\"One\",\"stage\":\"Foundation\",\"lessons\":["
                + "{\"id\":\"a\",\"name\":\"A\"},{\"id\":\"b\",\"name\":\"B\"},{\"id\":\"c\",\"name\":\"C\"}]}]");
    }

    @Test
    public void emptyStoreGivesNoProofAndFirstQuizStep() throws Exception {
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks(), new MapStore());
        assertTrue(ProfileEvidence.recentProof(new MapStore(), Collections.<String>emptyList(), 0, 0, 0).isEmpty());
        assertEquals("Start your first lesson quiz", ProfileEvidence.nextStep(s));
    }

    @Test
    public void countsBecomeUndatedProofSortedLast() {
        List<ProfileEvidence.Proof> proof = ProfileEvidence.recentProof(
                new MapStore(), Collections.<String>emptyList(), 2, 1, 3);
        assertEquals(3, proof.size());
        for (ProfileEvidence.Proof item : proof) assertEquals(0, item.at);
        assertEquals("plan", proof.get(0).kind);
        assertEquals("review", proof.get(1).kind);
        assertEquals("clip", proof.get(2).kind);
        assertTrue(proof.get(0).label.startsWith("2 saved session plans"));
    }

    @Test
    public void cyclesNewestFirst() {
        MapStore store = new MapStore();
        store.put("workflow.cycles", "[{\"problem\":\"Restverteidigung nach Ballverlust\",\"completedAt\":2000},"
                + "{\"problem\":\"Gegenpressing ausloesen\",\"completedAt\":5000}]");
        List<ProfileEvidence.Proof> proof = ProfileEvidence.recentProof(
                store, Collections.<String>emptyList(), 0, 0, 0);
        assertEquals(2, proof.size());
        assertEquals("cycle", proof.get(0).kind);
        assertEquals(5000, proof.get(0).at);
        assertEquals("Gegenpressing ausloesen", proof.get(0).detail);
        assertEquals(2000, proof.get(1).at);
    }

    @Test
    public void nextStepRevisitsWeakestQuiz() throws Exception {
        MapStore store = new MapStore();
        store.put("quiz.a", "5/5");
        store.put("mastery.a", "2");
        store.put("quiz.b", "1/5");
        assertEquals("Revisit B", ProfileEvidence.nextStep(ProfileEvidence.compute(tracks(), store)));
    }

    @Test
    public void nextStepAsksForPracticeBeforeContinuing() throws Exception {
        MapStore store = new MapStore();
        store.put("quiz.a", "5/5");
        assertEquals("Try an assessed practice task", ProfileEvidence.nextStep(ProfileEvidence.compute(tracks(), store)));
        store.put("practice.a", "1");
        store.put("mastery.a", "2");
        assertEquals("Continue learning", ProfileEvidence.nextStep(ProfileEvidence.compute(tracks(), store)));
    }

    @Test
    public void proofIsCappedAtSix() {
        MapStore store = new MapStore();
        StringBuilder cycles = new StringBuilder("[");
        for (int i = 0; i < 8; i++) {
            if (i > 0) cycles.append(",");
            cycles.append("{\"problem\":\"Cycle ").append(i).append("\",\"completedAt\":").append(1000 + i).append("}");
        }
        cycles.append("]");
        store.put("workflow.cycles", cycles.toString());
        List<ProfileEvidence.Proof> proof = ProfileEvidence.recentProof(
                store, Arrays.asList("a"), 1, 1, 1);
        assertEquals(6, proof.size());
        assertEquals(1007, proof.get(0).at);
    }
}
