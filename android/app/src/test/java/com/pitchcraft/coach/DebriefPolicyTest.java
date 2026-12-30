package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** P0-7: the debrief policy is advice to the planner (weighted, not an override),
    the deferral rests for three days and is offered once, and a learner's
    accept/adjust/remove changes the policy only — never stored evidence. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DebriefPolicyTest {

    private static final String DAY = "2026-12-06";

    private static DebriefPlan.Debrief weaknessDebrief() {
        return DebriefPlan.build(Arrays.asList(
                new DebriefPlan.Observation("quiz", "l1-1", "Lesson l1-1", false),
                new DebriefPlan.Observation("retrieval", "l1-1", "Lesson l1-1", false),
                new DebriefPlan.Observation("quiz", "l2-1", "Lesson l2-1", true)
        ), new ArrayList<String>());
    }

    private static List<DailySession.Item> planItems() {
        List<DailySession.Item> out = new ArrayList<>();
        out.add(item(DailySession.KIND_LESSON, "l1-1"));
        out.add(item(DailySession.KIND_DUE, "l1-2"));
        out.add(item(DailySession.KIND_DECISION, "s1-1"));
        return out;
    }

    private static DailySession.Item item(String kind, String id) {
        DailySession.Item i = new DailySession.Item();
        i.kind = kind;
        if (DailySession.KIND_DECISION.equals(kind)) i.scenarioId = id;
        else i.lessonId = id;
        i.title = "Title " + id;
        return i;
    }

    @Test public void buildsFocusRepeatAndDeferFromEvidenceAndPlan() {
        DebriefPolicy.Policy p = DebriefPolicy.build(DAY, weaknessDebrief(), planItems());
        assertTrue(p.present());
        assertEquals(DAY, p.date);
        assertEquals("2026-12-09", p.deferUntil);
        assertEquals("l1-1", p.focus.id);
        assertEquals("Lesson l1-1", p.focus.label);
        assertEquals("the repeated item is the weak topic that is on the plan", "l1-1", p.repeat.id);
        assertEquals("Title l1-1", p.repeat.label);
        assertEquals("s1-1", p.defer.id);
    }

    @Test public void noFocusWithoutAWeaknessGuard() {
        DebriefPlan.Debrief strongOnly = DebriefPlan.build(Arrays.asList(
                new DebriefPlan.Observation("quiz", "l1-1", "Lesson l1-1", true)
        ), new ArrayList<String>());
        DebriefPolicy.Policy p = DebriefPolicy.build(DAY, strongOnly, planItems());
        assertFalse(p.focus.present());
        assertTrue(p.repeat.present());
    }

    @Test public void deferralRestsThreeDaysThenIsOfferedOnce() {
        DebriefPolicy.Policy p = DebriefPolicy.build(DAY, weaknessDebrief(), planItems());
        assertTrue(p.suppresses("", "s1-1", "2026-12-07"));
        assertTrue(p.suppresses("", "s1-1", "2026-12-08"));
        assertFalse("day three re-offers the item", p.suppresses("", "s1-1", "2026-12-09"));
        assertTrue(p.reoffers("", "s1-1", "2026-12-09"));
        assertTrue(p.reoffers("", "s1-1", "2026-12-10"));
        DebriefPolicy.Policy once = p.copy();
        once.reoffered = true;
        assertFalse(once.suppresses("", "s1-1", "2026-12-07"));
        assertFalse("a re-offered item is not nudged again", once.reoffers("", "s1-1", "2026-12-10"));
    }

    @Test public void responseChangesPolicyOnly() {
        DebriefPolicy.Policy p = DebriefPolicy.build(DAY, weaknessDebrief(), planItems());
        DebriefPolicy.Policy accepted = p.respond(DebriefPolicy.SLOT_FOCUS,
                DebriefPolicy.ACTION_ACCEPT, "", "");
        assertEquals(DebriefPolicy.STATE_ACCEPTED, accepted.focus.state);
        assertEquals("respond returns a copy", DebriefPolicy.STATE_PENDING, p.focus.state);

        DebriefPolicy.Policy adjusted = p.respond(DebriefPolicy.SLOT_FOCUS,
                DebriefPolicy.ACTION_ADJUST, "l2-1", "Lesson l2-1");
        assertEquals("l2-1", adjusted.focus.id);
        assertEquals(DebriefPolicy.STATE_ADJUSTED, adjusted.focus.state);
        assertEquals("l1-1", p.focus.id);

        DebriefPolicy.Policy removed = p.respond(DebriefPolicy.SLOT_DEFER,
                DebriefPolicy.ACTION_REMOVE, "", "");
        assertFalse(removed.suppresses("", "s1-1", "2026-12-07"));
        assertFalse(removed.reoffers("", "s1-1", "2026-12-09"));
    }

    @Test public void swapMovesTheRepeatItem() {
        DebriefPolicy.Policy p = DebriefPolicy.build(DAY, weaknessDebrief(), planItems());
        DebriefPolicy.Policy swapped = p.swapRepeatAndDefer();
        assertEquals("s1-1", swapped.repeat.id);
        assertEquals("l1-1", swapped.defer.id);
    }

    @Test public void jsonRoundTripKeepsStatesAndDates() {
        DebriefPolicy.Policy p = DebriefPolicy.build(DAY, weaknessDebrief(), planItems())
                .respond(DebriefPolicy.SLOT_FOCUS, DebriefPolicy.ACTION_ADJUST, "l2-1", "Lesson l2-1");
        DebriefPolicy.Policy read = DebriefPolicy.fromJson(p.toJson());
        assertNotNull(read);
        assertEquals(DAY, read.date);
        assertEquals("l2-1", read.focus.id);
        assertEquals(DebriefPolicy.STATE_ADJUSTED, read.focus.state);
        assertEquals("2026-12-09", read.deferUntil);
        assertNull("dated policy is required", DebriefPolicy.fromJson(new JSONObject()));
    }

    @Test public void focusExpiresAfterThreeDaysWithoutNewEvidence() {
        DebriefPolicy.Policy p = DebriefPolicy.build(DAY, weaknessDebrief(), planItems());
        assertFalse(p.focusExpired("2026-12-08", new ArrayList<String>()));
        assertFalse(p.focusExpired("2026-12-09", new ArrayList<String>()));
        assertTrue(p.focusExpired("2026-12-10", new ArrayList<String>()));
        assertFalse("new evidence keeps the focus alive",
                p.focusExpired("2026-12-10", Arrays.asList("2026-12-09")));
    }

    @Test public void policyIsAWeightedInputNotAnOverride() {
        // A focus bonus stays below the retrieval value, so an accepted focus can
        // never displace a scheduled retrieval; the planner's ordering wins.
        assertTrue(DebriefPolicy.BONUS_FOCUS + DailySession.VALUE_NEXT_LESSON
                < DailySession.VALUE_RETRIEVAL);
        assertTrue(DebriefPolicy.BONUS_REPEAT + DebriefPolicy.BONUS_FOCUS
                < DailySession.VALUE_RETRIEVAL);
    }

    @Test public void focusCannotAddAnItemThePlannerDoesNotConsider() throws Exception {
        JSONArray tracks = tracks();
        JSONObject lessons = lessonsObject(tracks);
        long now = 1_700_000_000_000L;
        List<DailySession.Item> baseline = plan(new SimStore(), tracks, lessons,
                new JSONArray(), now);
        assertEquals("l1-1", baseline.get(0).lessonId);

        DebriefPolicy.Policy p = new DebriefPolicy.Policy();
        p.date = DailySessionStore.dateString(now);
        p.focus = new DebriefPolicy.Item(DebriefPolicy.SLOT_FOCUS, "lesson", "l9-9", "Not a lesson");
        List<DailySession.Item> planned = plan(new SimStore(), tracks, lessons,
                new JSONArray(), now, p);
        assertEquals("a focus is a weight on candidates, never a forced item",
                baseline.size(), planned.size());
        assertEquals(baseline.get(0).lessonId, planned.get(0).lessonId);
    }

    @Test public void dueRecallStillOutranksAnAcceptedFocus() throws Exception {
        JSONArray tracks = tracks();
        JSONObject lessons = lessonsObject(tracks);
        long now = 1_700_000_000_000L;
        SimStore store = new SimStore();
        store.putInt("mastery.l1-1", 2);
        store.put("quiz.l1-1", "4/4");
        LessonReview.schedule(store, "l1-1", 2, now - 30L * 86_400_000L);

        DebriefPolicy.Policy p = new DebriefPolicy.Policy();
        p.date = DailySessionStore.dateString(now);
        p.focus = new DebriefPolicy.Item(DebriefPolicy.SLOT_FOCUS, "lesson", "l2-1", "Lesson l2-1");
        List<DailySession.Item> planned = plan(store, tracks, lessons,
                new JSONArray(), now, p);
        assertFalse(planned.isEmpty());
        assertEquals(DailySession.KIND_DUE, planned.get(0).kind);
        assertEquals("l1-1", planned.get(0).lessonId);
    }

    @Test public void deferredItemLeavesThePlan() throws Exception {
        JSONArray tracks = tracks();
        JSONObject lessons = lessonsObject(tracks);
        long now = 1_700_000_000_000L;
        DebriefPolicy.Policy p = new DebriefPolicy.Policy();
        p.date = "2026-12-06";
        p.defer = new DebriefPolicy.Item(DebriefPolicy.SLOT_DEFER, "lesson", "l1-1", "Lesson l1-1");
        p.deferUntil = "2026-12-09";
        List<DailySession.Item> planned = plan(new SimStore(), tracks, lessons,
                new JSONArray(), now, p);
        for (DailySession.Item item : planned) {
            assertFalse("a deferred lesson must not be planned", "l1-1".equals(item.lessonId) && !item.stretch);
        }
    }

    @Test public void adjustingReplansWithoutWritingEvidence() throws Exception {
        JSONArray tracks = tracks();
        JSONObject lessons = lessonsObject(tracks);
        long now = 1_700_000_000_000L;
        DebriefPolicy.Policy p = DebriefPolicy.build(DailySessionStore.dateString(now),
                weaknessDebrief(), planItems())
                .respond(DebriefPolicy.SLOT_FOCUS, DebriefPolicy.ACTION_ADJUST, "l2-1", "Lesson l2-1");
        CountingStore store = new CountingStore();
        plan(store, tracks, lessons, new JSONArray(), now, p);
        assertEquals("planning is a read; an adjustment rewrites no evidence", 0, store.writes);
    }

    /** Minimal KeyValueStore: reads nothing, counts writes. */
    static final class CountingStore implements KeyValueStore {
        int writes;

        @Override public String get(String key, String fallback) { return fallback; }

        @Override public void put(String key, String value) { writes++; }

        @Override public int getInt(String key, int fallback) { return fallback; }

        @Override public void putInt(String key, int value) { writes++; }
    }

    static final class SimStore implements KeyValueStore {
        private final java.util.Map<String, Object> map = new java.util.HashMap<>();

        @Override public String get(String key, String fallback) {
            Object v = map.get(key);
            return v == null ? fallback : String.valueOf(v);
        }

        @Override public void put(String key, String value) { map.put(key, value); }

        @Override public int getInt(String key, int fallback) {
            Object v = map.get(key);
            return v instanceof Number ? ((Number) v).intValue() : fallback;
        }

        @Override public void putInt(String key, int value) { map.put(key, value); }
    }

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
