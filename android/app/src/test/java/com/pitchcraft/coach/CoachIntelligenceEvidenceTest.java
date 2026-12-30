package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Intelligence layer tests: every recommendation must cite stored evidence, and nothing may be invented.
 * All seeded values are stored-key examples written for this test, not model output.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachIntelligenceEvidenceTest {
    /** Type-faithful store: values keep their Java type, like SharedPreferences. get() on an
        int-stored key removes the key and returns the fallback — the same drop() defence
        PitchCraftStore applies — so a string read of an int key is caught here, not hidden. */
    static final class MapStore implements KeyValueStore {
        final Map<String, Object> map = new HashMap<>();
        public String get(String key, String fallback) {
            Object v = map.get(key);
            if (v instanceof String) return (String) v;
            if (v != null) map.remove(key);
            return fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
        public void putInt(String key, int value) { map.put(key, value); }
        @Override public int getInt(String key, int fallback) {
            Object v = map.get(key);
            if (v instanceof Integer) return (Integer) v;
            if (v instanceof String) {
                // Mirror production PitchCraftStore.getInt (J15): a parseable string
                // migrates to int, an unparseable one is dropped — so a regression
                // removing either behaviour fails this suite instead of staying green (L1).
                try {
                    int parsed = Integer.parseInt(((String) v).trim());
                    map.put(key, parsed);
                    return parsed;
                } catch (NumberFormatException e) {
                    map.remove(key);
                    return fallback;
                }
            }
            return fallback;
        }
    }

    private static JSONArray tracks() throws Exception {
        return new JSONArray("[{\"id\":\"t1\",\"name\":\"Pressing\",\"lessons\":["
                + "{\"id\":\"a\",\"name\":\"Trigger\"},{\"id\":\"b\",\"name\":\"Cover\"},{\"id\":\"c\",\"name\":\"Shape\"}]}]");
    }

    private static void assertRecommendation(CoachIntelligenceEvidence.Recommendation r) {
        assertNotNull(r);
        assertFalse(r.title.isEmpty());
        assertFalse(r.why.isEmpty());
        assertFalse(r.objective.isEmpty());
        assertFalse(r.experience.isEmpty());
        assertFalse(r.connection.isEmpty());
        assertFalse("compact headline required", r.headline.isEmpty());
        assertTrue("headline must fit one short line", r.headline.length() <= 28);
        assertFalse("connected-next chip needs a destination", r.nextEnvironment.isEmpty());
        assertFalse("no vanity metric in a recommendation", r.why.contains("%"));
        assertFalse("no AI claim in a recommendation", r.why.toLowerCase().contains("ai "));
    }

    @Test
    public void emptyStoreDoesNotInventEvidenceOrWeakness() throws Exception {
        MapStore store = new MapStore();
        store.put("active.lesson", "a"); // opening a lesson is never evidence
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_LEARN);
        assertFalse(s.hasEvidence());
        assertEquals(0, s.quizzed);
        assertEquals(0, s.practiced);
        assertEquals(0, s.proficient);
        assertTrue(s.lowQuizTitles.isEmpty());
        assertTrue(s.reading, s.reading.contains("No stored evidence"));
        assertTrue(s.limit, s.limit.contains("does not"));
        assertTrue(s.context, s.context.contains(CoachIntelligenceEvidence.NOT_RECORDED));
        assertFalse(s.context.toLowerCase().contains("weakness"));
        assertEquals(1, s.recommendations.size());
        assertRecommendation(s.recommendations.get(0));
        assertTrue(s.recommendations.get(0).why, s.recommendations.get(0).why.contains(CoachIntelligenceEvidence.NOT_RECORDED));
        assertTrue(s.context, s.context.contains("Why:"));
        assertFalse(s.questions.isEmpty());
    }

    @Test
    public void learnUsesOnlyStoredQuizMasteryAndRecall() throws Exception {
        MapStore store = new MapStore();
        store.put("quiz.a", "1/5");
        store.put("quiz.b", "5/5");
        store.put("quiz.c", "0/0"); // unfinished, so no quiz result
        store.put("mastery.b", "3");
        store.put("practice.b", "1");
        store.put("retrieval.log.v1", "[{\"lessonId\":\"a\",\"q\":0,\"correct\":false},{\"lessonId\":\"b\",\"q\":1,\"correct\":true}]");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_LEARN);
        assertEquals(2, s.quizzed);
        assertEquals(1, s.practiced);
        assertEquals(1, s.proficient);
        assertEquals(1, s.mastered);
        assertEquals(2, s.recallChecks);
        assertEquals(1, s.lowQuizTitles.size());
        assertTrue(s.lowQuizTitles.get(0), s.lowQuizTitles.get(0).contains("Trigger"));
        assertRecommendation(s.recommendations.get(0));
        assertTrue(s.recommendations.get(0).why, s.recommendations.get(0).why.contains("1/5"));
        assertTrue(s.recommendations.get(0).title, s.recommendations.get(0).title.contains("Trigger"));
        assertTrue(s.recommendations.get(0).headline, s.recommendations.get(0).headline.contains("Trigger"));
        assertTrue(s.context, s.context.contains("Why:"));
        assertTrue(s.context, s.context.contains("under 60%"));
        assertTrue(s.context, s.context.contains("completion, not competency"));
        assertTrue(s.context.length() <= CoachIntelligenceEvidence.MAX_CONTEXT_CHARS);
    }

    @Test
    public void analyseBoardAndMatchFactsStayCountsAndNeverCarryPrivateText() throws Exception {
        MapStore store = new MapStore();
        store.put("board.scenario", "{\"name\":\"Press trap\",\"workflow\":{\"problem\":\"We lose the ball deep\",\"objective\":\"\"},"
                + "\"phases\":[{\"name\":\"Phase 1\",\"objects\":[{\"type\":\"player\"},{\"type\":\"ball\"}],"
                + "\"arrows\":[{\"type\":\"pass\"}],\"zones\":[{\"type\":\"zone\"}]}]}");
        store.put("match.events", "[{\"type\":\"Shot\"},{\"type\":\"Turnover\"},{\"type\":\"Press\"}]");
        store.put("matchreview.v1", "{\"reviews\":[{\"id\":\"mr-1\"}]}");
        store.put("match.analysis.v1", "{\"sets\":[{\"areas\":{\"build\":\"PRIVATE OBSERVATION TEXT\"}}]}");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_ANALYSE);
        assertEquals(1, s.boardCurrent);
        assertEquals(0, s.boardScenarios);
        assertEquals(1, s.boardPhases);
        assertEquals(1, s.boardStages);
        assertEquals(2, s.boardObjects);
        assertEquals(1, s.boardArrows);
        assertEquals(1, s.boardZones);
        assertEquals(3, s.matchEvents);
        assertEquals(1, s.matchReviews);
        assertEquals(1, s.analysisNotes);
        assertFalse("private note text must never enter context", s.context.contains("PRIVATE OBSERVATION TEXT"));
        assertRecommendation(s.recommendations.get(0));
        assertTrue(s.recommendations.get(0).why, s.recommendations.get(0).why.contains("3"));
        assertTrue(s.reading, s.reading.contains("logged"));
        assertTrue(s.limit, s.limit.contains("log"));
    }

    @Test
    public void createAndProfileCountStoredWorkWithoutVanityMetricsOrInferredMastery() throws Exception {
        MapStore store = new MapStore();
        store.put("model.boardSnapshots", "[{\"id\":\"b1\"},{\"id\":\"b2\"}]");
        store.put("model.build", "Play out from the back.");
        store.put("model.defence", "Press after losing the ball.");
        store.put("pitchcraft.sessiondesign.v1", "{\"plans\":[{\"sid\":\"s1\"},{\"sid\":\"s1\"},{\"sid\":\"s2\",\"imported\":true}]}");
        CoachIntelligenceEvidence.Snapshot create = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_CREATE);
        assertEquals(2, create.boardScenarios);
        assertEquals(2, create.savedPlans);
        assertEquals(2, create.modelLines);
        assertEquals(0, create.proficient);
        assertRecommendation(create.recommendations.get(0));
        assertTrue(create.recommendations.get(0).why, create.recommendations.get(0).why.contains("2"));
        CoachIntelligenceEvidence.Snapshot profile = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_PROFILE);
        assertTrue(profile.reading, profile.reading.contains("opening a lesson"));
        assertFalse(profile.context.contains("%"));
        assertFalse(profile.reading.contains("%"));
    }

    @Test
    public void boardEnvironmentReachesTheScenarioFromInsideThePitchWorkspace() throws Exception {
        MapStore store = new MapStore();
        store.put("board.scenario", "{\"name\":\"Rest defence\",\"workflow\":{\"problem\":\"countered\",\"solution\":\"hold shape\"},"
                + "\"phases\":[{\"name\":\"P1\",\"objects\":[],\"arrows\":[],\"zones\":[]}]}");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_BOARD);
        assertEquals(1, s.boardCurrent);
        assertEquals(2, s.boardStages);
        assertEquals(1, s.boardPhases);
        assertRecommendation(s.recommendations.get(0));
        assertTrue(s.recommendations.get(0).why, s.recommendations.get(0).why.contains("scenario"));
        assertTrue(s.recommendations.get(0).connection, s.recommendations.get(0).connection.contains("Create"));
        assertTrue(s.context, s.context.contains("Why:"));
    }

    @Test
    public void everyEnvironmentRecommendationCitesStoredEvidence() throws Exception {
        MapStore store = new MapStore();
        store.put("quiz.a", "2/5");
        store.put("match.events", "[{\"type\":\"Shot\"},{\"type\":\"Turnover\"}]");
        store.put("board.scenario", "{\"name\":\"Trap\",\"workflow\":{\"problem\":\"deep\"},\"phases\":[{\"name\":\"P1\"}]}");
        store.put("model.build", "Play out.");
        String[] envs = {CoachIntelligenceEvidence.ENV_HOME, CoachIntelligenceEvidence.ENV_LEARN,
                CoachIntelligenceEvidence.ENV_ANALYSE, CoachIntelligenceEvidence.ENV_BOARD,
                CoachIntelligenceEvidence.ENV_CREATE, CoachIntelligenceEvidence.ENV_PROFILE};
        for (String env : envs) {
            CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks(), env);
            assertEquals(env, 1, s.recommendations.size());
            RecommendationCheck.check(s.recommendations.get(0), env);
        }
    }

    private static final class RecommendationCheck {
        static void check(CoachIntelligenceEvidence.Recommendation r, String env) {
            assertNotNull(env + " recommendation", r);
            assertTrue(env + " why must cite a stored value or say it is not recorded",
                    r.why.matches(".*[0-9].*") || r.why.contains(CoachIntelligenceEvidence.NOT_RECORDED));
            assertFalse(env, r.objective.contains("%"));
            assertFalse(env, r.experience.contains("%"));
            assertFalse(env, r.connection.isEmpty());
        }
    }

    @Test
    public void intStoredMasteryAndPracticeSurviveCollect() throws Exception {
        MapStore store = new MapStore();
        store.putInt("mastery.b", 3);
        store.putInt("practice.b", 1);
        store.put("quiz.b", "5/5");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_LEARN);
        assertEquals(1, s.practiced);
        assertEquals(1, s.proficient);
        assertEquals(1, s.mastered);
        assertEquals(3, store.getInt("mastery.b", -1));
        assertEquals(1, store.getInt("practice.b", -1));
    }

    @Test
    public void stringStoredMasteryAndPracticeSurviveCollect() throws Exception {
        // J15 (4 Dec 2026): a quoted number in a backup is stored as a String; production
        // getInt must parse and migrate it, not drop it — so it counts exactly like the int.
        MapStore store = new MapStore();
        store.put("mastery.b", "3");
        store.put("practice.b", "1");
        store.put("quiz.b", "5/5");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_LEARN);
        assertEquals(1, s.practiced);
        assertEquals(1, s.proficient);
        assertEquals(1, s.mastered);
        assertEquals(3, store.getInt("mastery.b", -1));
        assertEquals(1, store.getInt("practice.b", -1));
        // L1: the migration must have happened — the stored values are ints now,
        // not strings that merely parse on every read.
        assertTrue(store.map.get("mastery.b") instanceof Integer);
        assertTrue(store.map.get("practice.b") instanceof Integer);
    }

    @Test
    public void unparseableStringMasteryIsDropped() throws Exception {
        // L1: production getInt drops a value it cannot parse; the double must
        // do the same, so a regression that stops dropping fails this test.
        MapStore store = new MapStore();
        store.put("mastery.b", "oops");
        store.put("quiz.b", "5/5");
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks(), CoachIntelligenceEvidence.ENV_LEARN);
        assertEquals(0, s.mastered);
        assertFalse(store.map.containsKey("mastery.b"));
        assertEquals(-1, store.getInt("mastery.b", -1));
    }

    @Test
    public void contextIsBoundedWhenManyWeakQuizzesAreStored() throws Exception {
        MapStore store = new MapStore();
        JSONArray many = new JSONArray();
        for (int i = 0; i < 20; i++) {
            store.put("quiz.l" + i, "0/5");
            many.put(new JSONObject().put("id", "l" + i).put("name", "Lesson " + i));
        }
        // More stored evidence so the fact list exceeds the context budget and the omission notice is real.
        store.put("retrieval.log.v1", "[{\"lessonId\":\"l0\",\"q\":0,\"correct\":true}]");
        store.put("workflow.cycles", "[{\"problem\":\"p\"}]");
        store.put("board.scenario", "{\"name\":\"Trap\",\"workflow\":{\"problem\":\"deep\"},\"phases\":[{\"name\":\"P1\"}]}");
        store.put("match.events", "[{\"type\":\"Shot\"}]");
        store.put("model.build", "Play out.");
        store.put("pitchcraft.sessiondesign.v1", "{\"plans\":[{\"sid\":\"s1\"}]}");
        JSONArray tracks = new JSONArray().put(new JSONObject().put("id", "t").put("name", "Track").put("lessons", many));
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(store, tracks, CoachIntelligenceEvidence.ENV_LEARN);
        assertTrue(s.context.length() <= CoachIntelligenceEvidence.MAX_CONTEXT_CHARS);
        assertTrue(s.context, s.context.contains("omitted"));
        assertEquals(3, s.lowQuizTitles.size());
        assertTrue(s.context, s.context.contains("Why:"));
    }
}
