package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Skill-gated mastery: Level 1 stays a 60% quiz; Level 2 needs a correct
 * recall check, a written answer and passed practice; Level 3 needs that plus
 * Coach K >= 7 on the current text or a proven retention. A failed recall
 * check on a due lesson demotes mastery by 1.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SkillGateTest {

    private static final long NOW = 1_700_000_000_000L;
    private static final long DAY = LessonReview.DAY_MS;

    /** In-memory KeyValueStore for the tests. */
    static final class SimStore implements KeyValueStore {
        private final java.util.Map<String, Object> map = new java.util.HashMap<>();

        @Override
        public String get(String key, String fallback) {
            Object v = map.get(key);
            return v == null ? fallback : String.valueOf(v);
        }

        @Override
        public void put(String key, String value) {
            map.put(key, value);
        }

        @Override
        public int getInt(String key, int fallback) {
            Object v = map.get(key);
            if (v instanceof Number) return ((Number) v).intValue();
            if (v instanceof String) {
                try { return Integer.parseInt(((String) v).trim()); } catch (Exception ignored) { return fallback; }
            }
            return fallback;
        }

        public void putInt(String key, int value) {
            map.put(key, value);
        }
    }

    private static void logRetrieval(SimStore store, String lessonId, boolean correct, long at) throws Exception {
        JSONArray log = new JSONArray(store.get(LearnRetrieval.LOG_KEY, "[]"));
        JSONObject entry = new JSONObject();
        entry.put("lessonId", lessonId);
        entry.put("q", 0);
        entry.put("correct", correct);
        entry.put("at", at);
        log.put(entry);
        store.put(LearnRetrieval.LOG_KEY, log.toString());
    }

    private static void storePracticeSubmission(SimStore store, String lessonId, String answer, String artifact) throws Exception {
        JSONObject submission = new JSONObject();
        submission.put("answer", answer);
        submission.put("artifact", new JSONObject(artifact));
        submission.put("passed", true);
        JSONArray submissions = new JSONArray();
        submissions.put(submission);
        store.put("practice.submissions." + lessonId, submissions.toString());
    }

    private static String longText(int chars) {
        StringBuilder sb = new StringBuilder();
        while (sb.length() < chars) sb.append("principle evidence action ");
        return sb.substring(0, chars);
    }

    @Test public void level1NeedsOnlySixtyPercent() {
        SimStore store = new SimStore();
        assertEquals(1, SkillGate.levelFor(store, "l1", 0.6, false, false, false, NOW));
        assertEquals(0, SkillGate.levelFor(store, "l1", 0.5, false, false, false, NOW));
    }

    @Test public void level2NeedsRecallAnswerAndPractice() throws Exception {
        SimStore store = new SimStore();
        store.put("answer.l1", longText(50));
        store.putInt("practice.l1", 1);
        // No recall check yet: stays at 1 even with 80% + answer + practice.
        assertEquals(1, SkillGate.levelFor(store, "l1", 0.8, true, false, false, NOW));
        logRetrieval(store, "l1", true, NOW);
        assertEquals(2, SkillGate.levelFor(store, "l1", 0.8, true, false, false, NOW));
    }

    @Test public void level2WithoutPracticeStaysAt1() throws Exception {
        SimStore store = new SimStore();
        store.put("answer.l1", longText(50));
        logRetrieval(store, "l1", true, NOW);
        assertEquals(1, SkillGate.levelFor(store, "l1", 0.8, false, false, false, NOW));
    }

    @Test public void level2ViaDeterministicPracticeCheck() throws Exception {
        SimStore store = new SimStore();
        store.put("answer.l1", longText(50));
        logRetrieval(store, "l1", true, NOW);
        // No AI pass — but a non-trivial stored submission passes the
        // deterministic completeness check, so Level 2 is reachable offline.
        storePracticeSubmission(store, "l1", longText(50),
                "{\"note\": \"" + longText(70) + "\"}");
        assertEquals(2, SkillGate.levelFor(store, "l1", 0.8, false, false, false, NOW));
    }

    @Test public void linkedSkillAxesGateL2AndL3AndFailedRetrievalRequiresRecheck() throws Exception {
        SimStore store = new SimStore();
        String lessonId = "l1-2";
        store.put("answer." + lessonId, longText(50));
        storePracticeSubmission(store, lessonId, longText(50), "{\"note\": \"" + longText(70) + "\"}");
        logRetrieval(store, lessonId, true, NOW - DAY);

        JSONObject source = new JSONObject().put("id", lessonId + "-pressing-triggers")
                .put("ref", "Seeger, section 1.5").put("backs", "A pass to the full-back can cue pressure.");
        JSONArray scenarios = new JSONArray().put(new JSONObject().put("id", "press-trigger")
                .put("theme", "Pressing").put("principle", "pressing-triggers")
                .put("sources", new JSONArray().put(source)));
        JSONArray checks = new JSONArray()
                .put(new JSONObject().put("cue", true).put("cost", true).put("change", true).put("opponent", true))
                .put(new JSONObject().put("cue", true).put("cost", true).put("change", true).put("opponent", false));
        JSONArray decisions = new JSONArray()
                .put(new JSONObject().put("id", "dt-1").put("scenarioId", "press-trigger").put("first", true)
                        .put("at", NOW - 2 * DAY).put("verdict", "strong").put("cueReading", "complete")
                        .put("reasoningScore", 4).put("reasoningChecks", checks.optJSONObject(0)).put("reasoning", longText(80)))
                .put(new JSONObject().put("id", "dt-2").put("scenarioId", "press-trigger").put("first", false)
                        .put("at", NOW - DAY).put("verdict", "defensible").put("cueReading", "partial")
                        .put("reasoningScore", 3).put("reasoningChecks", checks.optJSONObject(1)).put("reasoning", longText(80)));
        store.put(DecisionEngine.KEY, new JSONObject().put("attempts", decisions).toString());
        JSONObject transfer = new JSONObject().put("itemId", "tr-press-1").put("principle", "pressing-triggers")
                .put("first", true).put("at", NOW).put("passed", true).put("verdict", "strong")
                .put("cue", true).put("cost", true).put("change", true).put("response", true);
        store.put(SkillEvidenceStore.TRANSFER_KEY, new JSONObject().put("attempts", new JSONArray().put(transfer)).toString());

        java.util.List<String> lessonIds = java.util.Arrays.asList(lessonId);
        SkillEvidenceStore.sync(scenarios, store, lessonIds);
        java.util.List<String> linkedSkills = SkillEvidenceStore.skillIdsForLesson(scenarios, lessonId, lessonIds);
        assertEquals(2, SkillGate.levelFor(store, lessonId, 0.8, true, false, false, linkedSkills, NOW));
        assertEquals(3, SkillGate.levelFor(store, lessonId, 0.8, true, true, true, linkedSkills, NOW));

        logRetrieval(store, lessonId, false, NOW + 1);
        assertEquals("a failed retrieval keeps stored history but blocks fresh L2 evidence", 1,
                SkillGate.levelFor(store, lessonId, 0.8, true, false, false, linkedSkills, NOW + 1));
        assertEquals("L3 also consults the stale profile", 1,
                SkillGate.levelFor(store, lessonId, 0.8, true, true, true, linkedSkills, NOW + 1));
    }

    @Test public void level3ViaRetention() throws Exception {
        SimStore store = new SimStore();
        store.put("answer.l1", longText(50));
        store.putInt("practice.l1", 1);
        // A recall check recorded after the due date proves retention.
        LessonReview.schedule(store, "l1", 2, NOW - 10 * DAY);
        logRetrieval(store, "l1", true, NOW);
        assertEquals(3, SkillGate.levelFor(store, "l1", 0.8, true, false, false, NOW));
    }

    @Test public void level3ViaAiRubricAndTransfer() throws Exception {
        SimStore store = new SimStore();
        store.put("answer.l1", longText(50));
        store.putInt("practice.l1", 1);
        logRetrieval(store, "l1", true, NOW);
        assertEquals(3, SkillGate.levelFor(store, "l1", 0.8, true, true, true, NOW));
        assertEquals(2, SkillGate.levelFor(store, "l1", 0.8, true, true, false, NOW));
    }

    @Test public void structureCheckNeedsNonTrivialAnswerAndArtifact() throws Exception {
        assertFalse(SkillGate.practiceStructurePassed(null));
        SimStore store = new SimStore();
        storePracticeSubmission(store, "l1", "short", "{\"note\": \"" + longText(70) + "\"}");
        assertFalse(SkillGate.practiceStructurePassed(SkillGate.latestPracticeSubmission(store, "l1")));
        storePracticeSubmission(store, "l1", longText(50), "{\"note\": \"tiny\"}");
        assertFalse(SkillGate.practiceStructurePassed(SkillGate.latestPracticeSubmission(store, "l1")));
        storePracticeSubmission(store, "l1", longText(50), "{\"note\": \"" + longText(70) + "\"}");
        assertTrue(SkillGate.practiceStructurePassed(SkillGate.latestPracticeSubmission(store, "l1")));
    }

    @Test public void retrievalPassedReadsMostRecentEntry() throws Exception {
        SimStore store = new SimStore();
        logRetrieval(store, "l1", true, NOW - 1000);
        logRetrieval(store, "l1", false, NOW);
        assertFalse(SkillGate.retrievalPassed(store, "l1"));
        logRetrieval(store, "l1", true, NOW + 1000);
        assertTrue(SkillGate.retrievalPassed(store, "l1"));
        assertFalse(SkillGate.retrievalPassed(store, "l2"));
    }

    @Test public void demotedMasteryLowersOnFailedDueRecall() {
        SimStore store = new SimStore();
        store.putInt("mastery.l1", 2);
        assertEquals(1, SkillGate.demotedMastery(store, "l1", 0.5, true));
        assertEquals(2, SkillGate.demotedMastery(store, "l1", 0.6, true));
        assertEquals(2, SkillGate.demotedMastery(store, "l1", 0.5, false));
        store.putInt("mastery.l1", 0);
        assertEquals(0, SkillGate.demotedMastery(store, "l1", 0.5, true));
    }
}
