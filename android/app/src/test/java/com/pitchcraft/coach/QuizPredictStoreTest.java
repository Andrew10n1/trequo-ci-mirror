package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Phase 4 predict store: fail-soft load, reveal gate, commit preservation. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class QuizPredictStoreTest {

    private static final class MapKv implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static JSONObject asset() throws Exception {
        return new JSONObject("{"
                + "\"schemaVersion\":1,\"count\":2,\"checkNeeded\":1,\"blockers\":1,"
                + "\"items\":["
                + "{\"id\":\"f-01-predict-1\",\"lessonId\":\"f-01\",\"stage\":\"foundation\","
                + "\"licenceStage\":\"C\",\"order\":1,\"prompt\":\"Predict?\","
                + "\"commitField\":\"free-text decision + reason\","
                + "\"answerKeyStatus\":\"authored-rubric-from-final-claim\","
                + "\"checkNeeded\":true,\"accrualExcluded\":false},"
                + "{\"id\":\"a-21-predict-1\",\"lessonId\":\"a-21\",\"stage\":\"A\","
                + "\"licenceStage\":\"A\",\"order\":2,\"prompt\":\"Predict 2?\","
                + "\"commitField\":\"free-text decision + reason\","
                + "\"answerKeyStatus\":\"authored-rubric-blocker-pending-owner-approval\","
                + "\"checkNeeded\":false,\"accrualExcluded\":true}],"
                + "\"rubrics\":{"
                + "\"f-01-predict-1\":{\"modelAnswer\":\"MODEL\",\"exactQuote\":\"q\","
                + "\"synthesisLabelled\":true,\"phase4Status\":\"SUPPORTED-NOT-APPROVED\","
                + "\"sourceLinks\":[\"https://example.org\",\"http://insecure.example.org\"]},"
                + "\"a-21-predict-1\":{\"modelAnswer\":\"MODEL2\",\"exactQuote\":\"\","
                + "\"synthesisLabelled\":false,\"phase4Status\":\"BLOCKER\","
                + "\"sourceLinks\":[]}}}");
    }

    @Test public void loadsIndexesAndKeepsHonestyFlags() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        assertEquals(QuizPredictStore.State.READY, QuizPredictStore.state());
        // Blocker a-21 is out of rotation entirely (audit C-01): not
        // loaded, not reachable by lesson or id, counted as blocked.
        assertEquals(1, QuizPredictStore.size());
        assertEquals(0, QuizPredictStore.skippedCount());
        assertEquals(1, QuizPredictStore.blockedCount());
        assertEquals(1, QuizPredictStore.forLesson("f-01").size());
        assertTrue(QuizPredictStore.forLesson("a-21").isEmpty());
        assertTrue(QuizPredictStore.forLesson("nope").isEmpty());
        assertTrue(QuizPredictStore.byId("f-01-predict-1").checkNeeded);
        assertFalse(QuizPredictStore.byId("f-01-predict-1").accrualExcluded);
        assertNull(QuizPredictStore.byId("a-21-predict-1"));
        assertNull(QuizPredictStore.byId("missing"));
    }

    @Test public void revealIsGatedBehindACommit() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        MapKv kv = new MapKv();
        assertNull("no commit, no rubric", QuizPredictStore.reveal(kv, "f-01-predict-1"));
        assertFalse(QuizPredictStore.commit(kv, "f-01-predict-1", "   "));
        assertNull(QuizPredictStore.reveal(kv, "f-01-predict-1"));
        assertTrue(QuizPredictStore.commit(kv, "f-01-predict-1", "my decision"));
        QuizPredictStore.Rubric r = QuizPredictStore.reveal(kv, "f-01-predict-1");
        assertNotNull(r);
        assertEquals("MODEL", r.modelAnswer);
        assertTrue(r.synthesisLabelled);
        assertEquals("non-HTTPS link dropped", 1, r.sourceLinks.size());
        QuizPredictStore.commit(kv, "a-21-predict-1", "x");
        assertNull("blocker rubric never reveals", QuizPredictStore.reveal(kv, "a-21-predict-1"));
    }

    @Test public void firstCommitPreservedEditsSeparate() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        MapKv kv = new MapKv();
        QuizPredictStore.commit(kv, "f-01-predict-1", "original");
        QuizPredictStore.commit(kv, "f-01-predict-1", "changed my mind");
        assertEquals("original", QuizPredictStore.committedText(kv, "f-01-predict-1"));
        assertEquals("changed my mind", QuizPredictStore.editedText(kv, "f-01-predict-1"));
    }

    @Test public void selfAssessmentIsSelfReportOnly() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(asset());
        MapKv kv = new MapKv();
        assertFalse("no commit yet", QuizPredictStore.selfAssess(kv, "f-01-predict-1", "matched"));
        QuizPredictStore.commit(kv, "f-01-predict-1", "x");
        assertFalse(QuizPredictStore.selfAssess(kv, "f-01-predict-1", "100%"));
        assertTrue(QuizPredictStore.selfAssess(kv, "f-01-predict-1", "partly"));
        assertEquals("partly", QuizPredictStore.selfAssessment(kv, "f-01-predict-1"));
    }

    @Test public void corruptAndEmptyAssetsFailSoft() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(null);
        assertEquals(QuizPredictStore.State.INVALID_ASSET, QuizPredictStore.state());
        QuizPredictStore.load(new JSONObject("{\"schemaVersion\":2,\"items\":[],\"rubrics\":{}}"));
        assertEquals(QuizPredictStore.State.INVALID_ASSET, QuizPredictStore.state());
        QuizPredictStore.load(new JSONObject("{\"schemaVersion\":1,\"items\":[],\"rubrics\":{}}"));
        assertEquals(QuizPredictStore.State.EMPTY, QuizPredictStore.state());
        assertFalse(QuizPredictStore.stateLine().isEmpty());
        assertNull(QuizPredictStore.reveal(new MapKv(), "f-01-predict-1"));
    }

    @Test public void malformedItemsSkippedAndCountedNotInvented() throws Exception {
        QuizPredictStore.resetForTests();
        QuizPredictStore.load(new JSONObject("{\"schemaVersion\":1,\"items\":["
                + "{\"id\":\"f-01-predict-1\",\"lessonId\":\"f-01\",\"prompt\":\"P?\"},"
                + "{\"id\":\"f-02-predict-1\",\"lessonId\":\"f-02\",\"prompt\":\"\"},"
                + "{\"id\":\"f-01-predict-1\",\"lessonId\":\"f-01\",\"prompt\":\"dup\"}],"
                + "\"rubrics\":{\"f-01-predict-1\":{\"modelAnswer\":\"M\"},"
                + "\"f-02-predict-1\":{\"modelAnswer\":\"M2\"}}}"));
        assertEquals(QuizPredictStore.State.READY, QuizPredictStore.state());
        assertEquals(1, QuizPredictStore.size());
        assertEquals(2, QuizPredictStore.skippedCount());
    }
}
