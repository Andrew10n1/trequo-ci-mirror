package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

/**
 * Guided data-analysis learning path (Lane B): module table shape,
 * commit-before-reveal progress (first answer is the record), and
 * lesson-link resolution against real titles — no invented ids.
 * Pure Java, map-backed store.
 */
public class AnalysisLearnTest {

    private static KeyValueStore store() {
        Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = map.get(key);
                return v == null ? fallback : v;
            }

            @Override public void put(String key, String value) {
                map.put(key, value);
            }
        };
    }

    @Test public void twelveModulesUniqueIdsValidChecks() {
        assertEquals(12, AnalysisLearn.count());
        Set<String> ids = new HashSet<>();
        Set<Integer> diagrams = new HashSet<>();
        for (AnalysisLearn.Module m : AnalysisLearn.modules()) {
            assertTrue("duplicate id " + m.id, ids.add(m.id));
            assertTrue("duplicate diagram " + m.diagram, diagrams.add(m.diagram));
            assertTrue(m.correct >= 0 && m.correct < 3);
            assertTrue(m.lessonKeywords.length > 0);
        }
        assertEquals("read-xg", AnalysisLearn.modules().get(0).id);
        assertEquals("benchmark-percentile", AnalysisLearn.modules().get(5).id);
        assertEquals("reading-tracking", AnalysisLearn.modules().get(6).id);
        assertEquals("action-value-xt-vaep", AnalysisLearn.modules().get(7).id);
        assertEquals("cohort-pitfalls", AnalysisLearn.modules().get(8).id);
        assertEquals("opponent-adjustment", AnalysisLearn.modules().get(9).id);
        assertEquals("set-piece-value", AnalysisLearn.modules().get(10).id);
        assertEquals("gk-post-shot", AnalysisLearn.modules().get(11).id);
    }

    @Test public void firstCommitIsTheRecord() {
        KeyValueStore kv = store();
        assertEquals(0, AnalysisLearn.nextModule(kv));
        assertTrue(AnalysisLearn.record(kv, "read-xg", false));
        assertTrue(AnalysisLearn.isDone(kv, "read-xg"));
        assertFalse(AnalysisLearn.wasCorrect(kv, "read-xg"));
        // Post-reveal re-tap cannot rewrite the record.
        assertFalse(AnalysisLearn.record(kv, "read-xg", true));
        assertFalse(AnalysisLearn.wasCorrect(kv, "read-xg"));
        assertEquals(1, AnalysisLearn.doneCount(kv));
        assertEquals(0, AnalysisLearn.correctCount(kv));
        assertEquals(1, AnalysisLearn.nextModule(kv));
    }

    @Test public void progressNextAndCompletion() {
        KeyValueStore kv = store();
        for (AnalysisLearn.Module m : AnalysisLearn.modules()) {
            assertEquals(AnalysisLearn.modules().indexOf(m), AnalysisLearn.nextModule(kv));
            assertTrue(AnalysisLearn.record(kv, m.id, true));
        }
        assertEquals(-1, AnalysisLearn.nextModule(kv));
        assertEquals(12, AnalysisLearn.doneCount(kv));
        assertEquals(12, AnalysisLearn.correctCount(kv));
    }

    @Test public void recheckClearsOneModuleResetClearsAll() {
        KeyValueStore kv = store();
        AnalysisLearn.record(kv, "read-xg", true);
        AnalysisLearn.record(kv, "pressing-ppda", false);
        AnalysisLearn.clear(kv, "read-xg");
        assertFalse(AnalysisLearn.isDone(kv, "read-xg"));
        assertEquals(0, AnalysisLearn.nextModule(kv));
        assertTrue(AnalysisLearn.record(kv, "read-xg", false));
        AnalysisLearn.resetAll(kv);
        assertEquals(0, AnalysisLearn.doneCount(kv));
        assertEquals(0, AnalysisLearn.nextModule(kv));
    }

    @Test public void lessonResolutionPrefersTitleThenOutcome() {
        AnalysisLearn.Module xg = AnalysisLearn.modules().get(0);
        Map<String, String> titles = new LinkedHashMap<>();
        titles.put("a-1", "Boxing Day recovery");
        titles.put("a-2", "Expected goals, explained");
        Map<String, String> outcomes = new LinkedHashMap<>();
        outcomes.put("a-3", "Read xG without fooling yourself");
        assertEquals("a-2", AnalysisLearn.resolveLesson(xg, titles, outcomes));
        titles.remove("a-2");
        assertEquals("a-3", AnalysisLearn.resolveLesson(xg, titles, outcomes));
        outcomes.clear();
        assertNull(AnalysisLearn.resolveLesson(xg, titles, outcomes));
        assertNull(AnalysisLearn.resolveLesson(xg, null, null));
    }

    @Test public void shortKeywordsMatchWholeTokensOnly() {
        assertTrue(AnalysisLearn.matches("What xG misses", "xg"));
        assertTrue(AnalysisLearn.matches("XG basics", "xg"));
        assertFalse(AnalysisLearn.matches("Boxing Day", "xg"));
        assertTrue(AnalysisLearn.matches("Pressing triggers", "pressing"));
        assertFalse(AnalysisLearn.matches(null, "xg"));
        assertFalse(AnalysisLearn.matches("anything", ""));
    }
}
