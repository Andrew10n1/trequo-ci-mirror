package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * Daily session plan: time-budgeted, ordered by expected skill gain per minute.
 * Fixtures are small and hand-built (2 tracks x 2 lessons) so the plan logic is
 * deterministic; the real curriculum is not needed here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DailySessionTest {

    private static JSONArray tracks() throws Exception {
        JSONArray tracks = new JSONArray();
        tracks.put(track(1, "Football intelligence", "l1-1", 4, "l1-2", 4));
        tracks.put(track(2, "Match analysis", "l2-1", 2, "l2-2", 2));
        return tracks;
    }

    private static JSONObject track(int num, String name, String id1, int quiz1, String id2, int quiz2) throws Exception {
        JSONObject track = new JSONObject();
        track.put("num", num);
        track.put("name", name);
        JSONArray lessons = new JSONArray();
        lessons.put(lesson(id1, quiz1));
        lessons.put(lesson(id2, quiz2));
        track.put("lessons", lessons);
        return track;
    }

    private static JSONObject lesson(String id, int quizCount) throws Exception {
        JSONObject lesson = new JSONObject();
        lesson.put("id", id);
        lesson.put("name", "Lesson " + id);
        JSONArray quiz = new JSONArray();
        for (int i = 0; i < quizCount; i++) {
            quiz.put(new JSONObject().put("q", "q" + i)
                    .put("opts", new JSONArray().put("a").put("b")).put("correct", 0));
        }
        lesson.put("quiz", quiz);
        return lesson;
    }

    private static JSONObject lessonsObject(JSONArray tracks) throws Exception {
        JSONObject lessons = new JSONObject();
        for (int i = 0; i < tracks.length(); i++) {
            JSONArray items = tracks.optJSONObject(i).optJSONArray("lessons");
            for (int j = 0; j < items.length(); j++) {
                JSONObject lesson = items.optJSONObject(j);
                lessons.put(lesson.optString("id"), lesson);
            }
        }
        return lessons;
    }

    private static JSONArray scenarios() throws Exception {
        JSONArray scenarios = new JSONArray();
        for (String id : new String[]{"s1-1", "s2-1"}) {
            JSONObject scenario = new JSONObject();
            scenario.put("id", id);
            scenario.put("t", "Scenario " + id);
            JSONArray options = new JSONArray();
            options.put(new JSONObject().put("id", "o1").put("v", "strong").put("t", "Good").put("why", "w").put("cost", "c"));
            options.put(new JSONObject().put("id", "o2").put("v", "risky").put("t", "Bad").put("why", "w").put("cost", "c"));
            scenario.put("options", options);
            JSONArray cues = new JSONArray();
            cues.put(new JSONObject().put("id", "c1").put("key", true));
            scenario.put("cues", cues);
            scenarios.put(scenario);
        }
        return scenarios;
    }

    private static SimStore store() {
        return new SimStore();
    }

    /** In-memory KeyValueStore for the tests (same semantics as the harness SimStore). */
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

    @Test public void planIsEmptyWithoutLessons() throws Exception {
        List<DailySession.Item> plan = plan(store(), new JSONArray(), new JSONObject(), null, 0L);
        assertTrue(plan.isEmpty());
    }

    @Test public void planStartsWithALessonWhenNothingFinished() throws Exception {
        SimStore store = store();
        List<DailySession.Item> plan = plan(store, tracks(), lessonsObject(tracks()), scenarios(), 1_700_000_000_000L);
        assertFalse(plan.isEmpty());
        assertEquals(DailySession.KIND_LESSON, plan.get(0).kind);
        assertEquals("l1-1", plan.get(0).lessonId);
    }

    @Test public void planIncludesDueLesson() throws Exception {
        SimStore store = store();
        // l1-1 is due (mastery 2, scheduled 30 days ago) and l1-2 is the
        // weaker retrieval candidate — one item per lesson per session, so the
        // due recall must still appear alongside the retrieval and lessons.
        store.putInt("mastery.l1-1", 2);
        store.put("quiz.l1-1", "4/4");
        LessonReview.schedule(store, "l1-1", 2, 1_700_000_000_000L - 30L * 86_400_000L);
        store.put("quiz.l1-2", "2/4");
        List<DailySession.Item> plan = plan(store, tracks(), lessonsObject(tracks()), scenarios(), 1_700_000_000_000L);
        boolean hasDue = false;
        for (DailySession.Item item : plan) if (DailySession.KIND_DUE.equals(item.kind) && "l1-1".equals(item.lessonId)) hasDue = true;
        assertTrue("a due lesson must be in the plan", hasDue);
    }

    @Test public void planIncludesRetrievalForWeakestQuizRatio() throws Exception {
        SimStore store = store();
        store.put("quiz.l1-1", "1/4");
        store.put("quiz.l1-2", "4/4");
        List<DailySession.Item> plan = plan(store, tracks(), lessonsObject(tracks()), scenarios(), 1_700_000_000_000L);
        // The planner files a spaced recall as a due item, or a retrieval item when it is not yet due; either is a recall question.
        boolean hasRecall = false;
        for (DailySession.Item item : plan) {
            if ((DailySession.KIND_RETRIEVAL.equals(item.kind) || DailySession.KIND_DUE.equals(item.kind))
                    && "l1-1".equals(item.lessonId)) hasRecall = true;
        }
        assertTrue("the weakest-ratio lesson must get a recall question", hasRecall);
    }

    @Test public void planReachesWeakestTrack() throws Exception {
        SimStore store = store();
        store.putInt("mastery.l1-1", 2);
        store.putInt("mastery.l1-2", 2);
        List<DailySession.Item> plan = plan(store, tracks(), lessonsObject(tracks()), scenarios(), 1_700_000_000_000L);
        boolean hasTrack2Lesson = false;
        for (DailySession.Item item : plan) {
            if (DailySession.KIND_LESSON.equals(item.kind) && item.lessonId.startsWith("l2-")) hasTrack2Lesson = true;
        }
        assertTrue("the plan must reach the weakest track, not grind the finished one", hasTrack2Lesson);
    }

    @Test public void planNeverExceedsBudgetExceptStretch() throws Exception {
        SimStore store = store();
        store.putInt(DailySession.KEY_BUDGET, 10);
        List<DailySession.Item> plan = plan(store, tracks(), lessonsObject(tracks()), scenarios(), 1_700_000_000_000L);
        double nonStretch = 0;
        for (DailySession.Item item : plan) if (!item.stretch) nonStretch += item.estMinutes;
        assertTrue("non-stretch items must fit the 10-minute budget, was " + nonStretch, nonStretch <= 10.0);
    }

    @Test public void summaryLineCountsItems() throws Exception {
        SimStore store = store();
        List<DailySession.Item> plan = plan(store, tracks(), lessonsObject(tracks()), scenarios(), 1_700_000_000_000L);
        String line = DailySession.summaryLine(plan);
        assertTrue(line.contains("min"));
        assertTrue(line.contains("lesson"));
    }

    @Test public void firstLessonJsonResolvesWithTrackNum() throws Exception {
        SimStore store = store();
        JSONArray trackJson = tracks();
        List<DailySession.Item> plan = plan(store, trackJson, lessonsObject(trackJson), scenarios(), 1_700_000_000_000L);
        JSONObject next = DailySession.firstLessonJson(plan, trackJson, lessonsObject(trackJson));
        assertNotNull(next);
        assertEquals("l1-1", next.optString("id"));
        assertEquals(1, next.optInt("trackNum"));
    }

    @Test public void planAlwaysContainsALessonWhenOneIsAvailable() throws Exception {
        SimStore store = store();
        // A 5-minute budget fits no lesson base cost (8 min for l1-1) — the
        // stretch item still guarantees the lesson is visible.
        store.putInt(DailySession.KEY_BUDGET, 5);
        List<DailySession.Item> plan = plan(store, tracks(), lessonsObject(tracks()), scenarios(), 1_700_000_000_000L);
        boolean hasLesson = false;
        for (DailySession.Item item : plan) if (DailySession.KIND_LESSON.equals(item.kind)) hasLesson = true;
        assertTrue("every plan carries a lesson while one is available", hasLesson);
    }

    /** Today's planner (DailySessionPlanner is the single source); the old DailySession.plan is retired. */
    private static List<DailySession.Item> plan(KeyValueStore store, JSONArray tracks, JSONObject lessons,
                                                JSONArray scenarios, long nowMs) {
        return plan(store, tracks, lessons, scenarios, nowMs, null);
    }

    private static List<DailySession.Item> plan(KeyValueStore store, JSONArray tracks, JSONObject lessons,
                                                JSONArray scenarios, long nowMs, DebriefPolicy.Policy policy) {
        return DailySessionPlanner.plan(store, tracks, lessons, scenarios, nowMs,
                policy == null ? null : CoachFeedbackPolicy.fromPolicy(policy, "", ""),
                new DailySessionPlanner.Inputs()).items;
    }
}
