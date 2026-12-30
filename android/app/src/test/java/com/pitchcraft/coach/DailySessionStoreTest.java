package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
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

/** The daily session store, on top of PR #14's DailySession plan: one entry per
    date, streak from stored entries only, debrief focus feeding tomorrow,
    corrupt payload degrading to empty. Uses org.json, so it runs under the
    Robolectric runner like the other store tests. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DailySessionStoreTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static DailySession.Item item(String kind, String lessonId, String scenarioId, double minutes) {
        DailySession.Item item = new DailySession.Item();
        item.kind = kind;
        item.lessonId = lessonId;
        item.scenarioId = scenarioId;
        item.title = lessonId.isEmpty() ? scenarioId : lessonId;
        item.estMinutes = minutes;
        return item;
    }

    private static List<DailySession.Item> plan() {
        List<DailySession.Item> plan = new ArrayList<>();
        plan.add(item(DailySession.KIND_DUE, "l2-3", "", 2));
        plan.add(item(DailySession.KIND_LESSON, "l2-14", "", 7));
        plan.add(item(DailySession.KIND_DECISION, "", "s1", 6));
        return plan;
    }

    private static DebriefPlan.Debrief debrief(String tomorrowFocus, String tomorrowFocusId) {
        DebriefPlan.Debrief d = new DebriefPlan.Debrief();
        d.strength = "Strong: X";
        d.weakness = "Weak: Y";
        d.changeNext = "Morgen zuerst Y wiederholen.";
        d.tomorrowFocus = tomorrowFocus;
        d.tomorrowFocusId = tomorrowFocusId;
        return d;
    }

    @Test
    public void recordPlanStoresTheDayAndReRecordingKeepsTheStreak() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordPlan("2026-12-04", plan(), 15));
        assertEquals(1, store.streak("2026-12-04"));
        assertEquals(0, store.minutesToday("2026-12-04")); // planned, not done
        assertEquals(15, store.entryFor("2026-12-04").optInt("plannedMinutes"));
        assertEquals(15, store.entryFor("2026-12-04").optInt("budgetMinutes"));
        assertEquals("l2-14", store.entryFor("2026-12-04").optString("focusLessonId"));
        assertEquals(7, store.entryFor("2026-12-04").optInt("studyMinutes"));
        assertEquals(1, store.entryFor("2026-12-04").optJSONArray("reviewIds").length());
        assertEquals(1, store.entryFor("2026-12-04").optJSONArray("decisionIds").length());
        assertTrue(store.recordPlan("2026-12-04", plan(), 15));
        assertEquals(1, store.streak("2026-12-04"));
        assertEquals(1, store.entryDates().size());
    }

    @Test
    public void recordPlanIgnoresNullPlanAndInvalidDates() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertFalse(store.recordPlan("2026-12-04", null, 15));
        assertFalse(store.recordPlan("2026-13-40", plan(), 15));
        assertFalse(store.recordPlan("", plan(), 15));
        assertFalse(store.recordPlan(null, plan(), 15));
        assertEquals(0, store.streak("not-a-date"));
        assertNull(store.entryFor("not-a-date"));
    }

    @Test
    public void streakCountsConsecutiveDaysAndResetsAfterAGap() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordPlan("2026-12-01", plan(), 15));
        assertTrue(store.recordPlan("2026-12-02", plan(), 15));
        assertTrue(store.recordPlan("2026-12-03", plan(), 15));
        assertEquals(3, store.streak("2026-12-03"));
        assertEquals(0, store.streak("2026-12-04")); // no entry today: no streak shown
        assertTrue(store.recordPlan("2026-12-05", plan(), 15));
        assertEquals(1, store.streak("2026-12-05")); // gap on the 4th resets it
        assertEquals(2, store.streak("2026-12-02"));
    }

    @Test
    public void streakAcrossMonthBoundary() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordPlan("2026-11-30", plan(), 15));
        assertTrue(store.recordPlan("2026-12-01", plan(), 15));
        assertEquals(2, store.streak("2026-12-01"));
    }

    @Test
    public void minutesAccumulateAndWorkWithoutAPlanStillCounts() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.addMinutes("2026-12-04", 10));
        assertEquals(10, store.minutesToday("2026-12-04"));
        assertEquals(1, store.streak("2026-12-04"));
        assertTrue(store.addMinutes("2026-12-04", 5));
        assertEquals(15, store.minutesToday("2026-12-04"));
        assertFalse(store.addMinutes("2026-12-04", 0));
        assertFalse(store.addMinutes("2026-12-04", -3));
        assertEquals(15, store.minutesToday("2026-12-04"));
        assertEquals(0, store.minutesToday("2026-12-03"));
    }

    @Test
    public void prioritizeFocusMovesTheFocusLessonFirst() {
        List<DailySession.Item> planned = plan();
        DailySessionStore.Focus focus = new DailySessionStore.Focus("Pressing auslösen", "l2-14");
        List<DailySession.Item> ordered = DailySessionStore.prioritizeFocus(planned, focus);
        assertEquals("l2-14", ordered.get(0).lessonId);
        assertEquals(3, ordered.size());
        assertEquals("l2-3", planned.get(0).lessonId); // the input list is not mutated
    }

    @Test
    public void prioritizeFocusLeavesThePlanWhenTheFocusIsAbsent() {
        List<DailySession.Item> planned = plan();
        DailySessionStore.Focus missing = new DailySessionStore.Focus("Etwas anderes", "l9-9");
        assertSame(planned, DailySessionStore.prioritizeFocus(planned, missing));
        assertSame(planned, DailySessionStore.prioritizeFocus(planned, new DailySessionStore.Focus("", "")));
        assertSame(planned, DailySessionStore.prioritizeFocus(planned, null));
        assertNull(DailySessionStore.prioritizeFocus(null, missing));
    }

    @Test
    public void debriefFocusFeedsTheNextDay() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordPlan("2026-12-03", plan(), 15));
        assertTrue(store.recordDebrief("2026-12-03", debrief("Pressing auslösen", "l2-14"), 1700000000000L));
        DailySessionStore.Focus focus = store.yesterdayFocus("2026-12-04");
        assertTrue(focus.present());
        assertEquals("Pressing auslösen", focus.text);
        assertEquals("l2-14", focus.lessonId);
        assertTrue(store.entryFor("2026-12-03").optBoolean("completed"));
        // No debrief the day before: no focus.
        assertFalse(store.yesterdayFocus("2026-12-03").present());
        // And the focus re-orders the next day's plan.
        List<DailySession.Item> ordered = DailySessionStore.prioritizeFocus(plan(), focus);
        assertEquals("l2-14", ordered.get(0).lessonId);
    }

    @Test
    public void debriefFocusExpiresAfterAWeek() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordDebrief("2026-11-20", debrief("Alt", "l2-14"), 1700000000000L));
        assertFalse(store.yesterdayFocus("2026-12-04").present());
    }

    @Test
    public void shorterAdjustmentBecomesTomorrowsBudgetOnThePlannersKey() {
        MapStore backing = new MapStore();
        DailySessionStore store = new DailySessionStore(backing);
        DebriefPlan.Debrief d = debrief("X", "l2-14");
        d.targetMinutesHint = 15;
        d.adjustedBy = "shorter";
        assertTrue(store.recordDebrief("2026-12-03", d, 1700000000000L));
        assertEquals("15", backing.get(DailySession.KEY_BUDGET, ""));
        assertEquals(15, DailySession.budgetMin(backing));
    }

    @Test
    public void outOfRangeBudgetHintIsIgnored() {
        MapStore backing = new MapStore();
        DailySessionStore store = new DailySessionStore(backing);
        DebriefPlan.Debrief d = debrief("X", "l2-14");
        d.targetMinutesHint = 200;
        assertTrue(store.recordDebrief("2026-12-03", d, 1700000000000L));
        assertFalse(backing.map.containsKey(DailySession.KEY_BUDGET));
        assertEquals(DailySession.DEFAULT_BUDGET_MIN, DailySession.budgetMin(backing));
    }

    @Test
    public void corruptPayloadDegradesToEmpty() {
        MapStore backing = new MapStore();
        backing.put(DailySessionStore.STORE_KEY, "{not json");
        DailySessionStore store = new DailySessionStore(backing);
        assertEquals(0, store.streak("2026-12-04"));
        assertNull(store.entryFor("2026-12-04"));
        assertFalse(store.yesterdayFocus("2026-12-04").present());
        // And the store still works afterwards.
        assertTrue(store.recordPlan("2026-12-04", plan(), 15));
        assertEquals(1, store.streak("2026-12-04"));
    }

    @Test
    public void dateHelpers() {
        assertEquals("2026-12-03", DailySessionStore.prevDate("2026-12-04"));
        assertEquals("2026-11-30", DailySessionStore.prevDate("2026-12-01"));
        assertEquals("", DailySessionStore.prevDate("garbage"));
        assertTrue(DailySessionStore.isValidDate("2026-02-28"));
        assertFalse(DailySessionStore.isValidDate("2026-02-30"));
        assertFalse(DailySessionStore.isValidDate(""));
    }

    @Test
    public void entriesAreTrimmedToNinetyDays() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        // 95 consecutive days ending 2026-12-04.
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(2026, java.util.Calendar.DECEMBER, 4);
        for (int i = 0; i < 95; i++) {
            String date = DailySessionStore.dateString(cal.getTimeInMillis());
            assertTrue(store.recordPlan(date, plan(), 15));
            cal.add(java.util.Calendar.DATE, -1);
        }
        assertEquals(90, store.entryDates().size());
        assertEquals(90, store.streak("2026-12-04"));
    }

    @Test
    public void recurringFocusNeedsTwoDaysInAWeek() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordDebrief("2026-11-28", debrief("A", "l2-14"), 1700000000000L));
        assertTrue(store.recordDebrief("2026-12-01", debrief("A", "l2-14"), 1700000000000L));
        assertTrue(store.recordDebrief("2026-12-02", debrief("B", "l3-1"), 1700000000000L));
        // l2-14 was tomorrow's focus twice in the last 7 days; l3-1 only once.
        assertEquals(Arrays.asList("l2-14"), store.recurringFocusTopics("2026-12-04", 7, 2));
        // A higher threshold, an out-of-window focus and an invalid date find nothing.
        assertTrue(store.recurringFocusTopics("2026-12-04", 7, 3).isEmpty());
        assertTrue(store.recurringFocusTopics("2026-12-20", 7, 2).isEmpty());
        assertTrue(store.recurringFocusTopics("garbage", 7, 2).isEmpty());
    }

    @Test
    public void debriefFocusChangesTomorrowsRealPlan() throws Exception {
        // The full loop, with PR #14's REAL planner (not the hand-built plan()
        // above): day 1's debrief focus must change what day 2's plan contains.
        // This is the merge-step wiring (plan -> yesterdayFocus -> prioritizeFocus
        // -> recordPlan) run end to end, so the loop is verified, not just rendered.
        MapStore kv = new MapStore();
        // A longer day: the planner offers one new lesson per short budget, and this loop needs two to reorder.
        kv.put(DailySession.KEY_BUDGET, "60");
        DailySessionStore store = new DailySessionStore(kv);
        long now = 1700000000000L;
        JSONArray tracks = new JSONArray("[{\"lessons\": ["
                + "{\"id\": \"l1\"}, {\"id\": \"l2\"}, {\"id\": \"l3\"}]}]");
        JSONObject lessons = new JSONObject("{"
                + "\"l1\": {\"title\": \"L1\", \"quiz\": []}, "
                + "\"l2\": {\"title\": \"L2\", \"quiz\": []}, "
                + "\"l3\": {\"title\": \"L3\", \"quiz\": []}}");
        List<DailySession.Item> plan = plan(kv, tracks, lessons, new JSONArray(), now);
        List<DailySession.Item> lessonItems = new ArrayList<>();
        for (DailySession.Item item : plan) {
            if (DailySession.KIND_LESSON.equals(item.kind)) lessonItems.add(item);
        }
        assertTrue(lessonItems.size() >= 2);
        String focusId = lessonItems.get(lessonItems.size() - 1).lessonId;
        assertFalse(plan.get(0).lessonId.equals(focusId)); // not already first
        // Day 1 ends: the debrief names the last lesson as tomorrow's focus.
        assertTrue(store.recordDebrief("2026-12-03", debrief("Titel", focusId), now));
        // Day 2: yesterday's focus re-orders the plan — and the order really changes.
        DailySessionStore.Focus focus = store.yesterdayFocus("2026-12-04");
        assertEquals(focusId, focus.lessonId);
        List<DailySession.Item> tomorrow = DailySessionStore.prioritizeFocus(plan, focus);
        assertEquals(focusId, tomorrow.get(0).lessonId);
        assertFalse(tomorrow.get(0).lessonId.equals(plan.get(0).lessonId));
        // And the recorded day stores the re-ordered plan's focus.
        assertTrue(store.recordPlan("2026-12-04", tomorrow, 15));
        assertEquals(focusId, store.entryFor("2026-12-04").optString("focusLessonId"));
    }

    @Test public void policyIsStoredWithTheDebriefAndFoundLater() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        long now = 1700000000000L;
        DebriefPlan.Debrief d = debrief("Thema", "l2-14");
        d.weakTopics.add("l2-14");
        DebriefPolicy.Policy p = DebriefPolicy.build("2026-12-03", d, plan());
        assertTrue(store.recordDebrief("2026-12-03", d, now, p));

        DebriefPolicy.Policy read = store.policyFor("2026-12-03");
        assertNotNull(read);
        assertEquals("l2-14", read.focus.id);
        assertEquals("2026-12-06", read.deferUntil);
        assertNull(store.policyFor("2026-12-04"));
        assertNotNull("a policy is found from a later day", store.latestPolicy("2026-12-04"));

        assertTrue(store.markPolicyReoffered("2026-12-03"));
        assertTrue(store.policyFor("2026-12-03").reoffered);
        assertNull(store.policyFor("not-a-date"));
    }

    @Test public void debriefWithoutPolicyLeavesTheEntryUnchanged() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordDebrief("2026-12-03", debrief("Thema", "l2-14"), 1700000000000L));
        assertNull(store.policyFor("2026-12-03"));
    }

    @Test public void attributionIsStoredWithTheDebriefAndReadBack() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        long now = 1700000000000L;
        DebriefPlan.Debrief d = debrief("Thema", "l2-14");
        d.weakTopics.add("l2-14");
        DebriefPolicy.Policy p = DebriefPolicy.build("2026-12-03", d, plan());
        DebriefAttribution.Attribution a = DebriefAttribution.propose("2026-12-03", "l2-14",
                "Spielaufbau", Arrays.asList(
                        new DebriefPlan.Observation("quiz", "l2-14", "Spielaufbau", true),
                        new DebriefPlan.Observation("retrieval", "l2-14", "Spielaufbau", false)));
        assertTrue(store.recordDebrief("2026-12-03", d, now, p, a));

        DebriefAttribution.Attribution back = store.attributionFor("2026-12-03");
        assertNotNull(back);
        assertEquals(a.cause.id, back.cause.id);
        assertEquals("l2-14", back.topicId);
        assertEquals(a.rival.id, back.rival.id);
        // The policy and the debrief are still intact beside it.
        assertEquals("l2-14", store.policyFor("2026-12-03").focus.id);
        assertTrue(store.entryFor("2026-12-03").optBoolean("completed"));
        assertNull(store.attributionFor("2026-12-04"));
        assertNull(store.attributionFor("not-a-date"));
    }

    @Test public void aDebriefWithoutAttributionWritesNoAttributionBlock() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordDebrief("2026-12-03", debrief("Thema", "l2-14"), 1700000000000L));
        assertNull(store.attributionFor("2026-12-03"));
    }

    // --- P0-7 guard 3: a focus expires after three days without new evidence ---

    @Test public void anUnreinforcedFocusSurvivesItsWindowAndThenExpires() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        DebriefPlan.Debrief d = debrief("Thema", "l2-14");
        d.weakTopics.add("l2-14");
        DebriefPolicy.Policy p = DebriefPolicy.build("2026-12-03", d, plan());
        assertTrue(store.recordDebrief("2026-12-03", d, 1700000000000L, p));

        DebriefPolicy.Policy inside = store.latestPolicy("2026-12-06");
        assertNotNull(inside);
        assertEquals("inside the three-day window the focus still shapes the plan",
                "l2-14", inside.focus.id);

        DebriefPolicy.Policy expired = store.latestPolicy("2026-12-07");
        assertNotNull("the policy itself is still the newest one", expired);
        assertFalse("a focus without new evidence expires on day four", expired.focus.active());
        assertEquals("the deferred item's own window is untouched", p.defer.id, expired.defer.id);
    }

    @Test public void aFreshDebriefRestartsTheFocusWindow() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        DebriefPlan.Debrief first = debrief("Thema", "l2-14");
        first.weakTopics.add("l2-14");
        store.recordDebrief("2026-12-03", first, 1700000000000L,
                DebriefPolicy.build("2026-12-03", first, plan()));

        DebriefPlan.Debrief again = debrief("Thema", "l2-14");
        again.weakTopics.add("l2-14");
        store.recordDebrief("2026-12-06", again, 1700000000000L,
                DebriefPolicy.build("2026-12-06", again, plan()));

        DebriefPolicy.Policy kept = store.latestPolicy("2026-12-08");
        assertNotNull(kept);
        assertEquals("new evidence on day four keeps the focus alive",
                "l2-14", kept.focus.id);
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
