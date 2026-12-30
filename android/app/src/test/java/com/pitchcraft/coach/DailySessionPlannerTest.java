package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** DailySessionPlanner (transform lane 1, FEAT-1): tiered phase budgets,
    five weighted inputs, the progression guard, and the pure-read
    contract. Uses org.json, so it runs under the Robolectric runner. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DailySessionPlannerTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final long NOW = 1_700_000_000_000L;

    private static JSONArray tracks() throws Exception {
        JSONArray tracks = new JSONArray();
        JSONObject pressing = new JSONObject().put("num", 1).put("name", "Pressing");
        JSONArray lessons = new JSONArray();
        lessons.put(new JSONObject().put("id", "l1").put("name", "Pressing lesson")
                .put("quiz", new JSONArray().put(new JSONObject())));
        lessons.put(new JSONObject().put("id", "l2").put("name", "Second pressing lesson")
                .put("quiz", new JSONArray()));
        pressing.put("lessons", lessons);
        tracks.put(pressing);
        JSONObject buildup = new JSONObject().put("num", 2).put("name", "Build-up");
        JSONArray lessons2 = new JSONArray();
        lessons2.put(new JSONObject().put("id", "l3").put("name", "Build-up lesson")
                .put("quiz", new JSONArray()));
        buildup.put("lessons", lessons2);
        tracks.put(buildup);
        return tracks;
    }

    private static JSONObject lessons() throws Exception {
        JSONObject out = new JSONObject();
        out.put("l1", new JSONObject().put("id", "l1").put("name", "Pressing lesson"));
        out.put("l2", new JSONObject().put("id", "l2").put("name", "Second pressing lesson"));
        out.put("l3", new JSONObject().put("id", "l3").put("name", "Build-up lesson"));
        return out;
    }

    private static JSONObject scenario(String id, String theme, String principle) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("theme", theme);
        s.put("principle", principle);
        s.put("t", "Situation " + id);
        s.put("title", "Situation " + id);
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o-strong").put("t", "Press").put("v", "strong")
                .put("why", "The trigger is there.").put("cost", "Space behind."));
        options.put(new JSONObject().put("id", "o-risky").put("t", "Wait").put("v", "risky")
                .put("why", "Safe.").put("cost", "No ball win."));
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
        s.put("nextPractice", new JSONObject().put("kind", "lesson").put("id", "l1")
                .put("label", "Pressing lesson"));
        return s;
    }

    private static JSONArray scenarios() throws Exception {
        JSONArray out = new JSONArray();
        out.put(scenario("s-press-a", "Pressing", "pressing-trigger"));
        out.put(scenario("s-press-b", "Pressing", "pressing-trigger"));
        out.put(scenario("s-build", "Build-up", "build-up-vs-press"));
        return out;
    }

    /** Reasoning that hits all four checks plus both depth moves. */
    static final String RICH_REASONING = "We press now because the full-back is side-on and the trigger "
            + "is clear; if it fails we are stretched and the keeper plays out, so we switch unless "
            + "the midfielder drops — we would hold instead, and the second ball is ours.";

    @Test
    public void tiersMapBudgets() {
        assertEquals(DailySessionPlanner.TIER_SHORT, DailySessionPlanner.tierFor(15));
        assertEquals(DailySessionPlanner.TIER_SHORT, DailySessionPlanner.tierFor(10));
        assertEquals(DailySessionPlanner.TIER_STANDARD, DailySessionPlanner.tierFor(25));
        assertEquals(DailySessionPlanner.TIER_STANDARD, DailySessionPlanner.tierFor(20));
        assertEquals(DailySessionPlanner.TIER_DEEP, DailySessionPlanner.tierFor(35));
        assertEquals(DailySessionPlanner.TIER_DEEP, DailySessionPlanner.tierFor(40));
    }

    @Test
    public void phaseBudgetsSumToBudget() {
        for (int budget : new int[]{15, 25, 35}) {
            DailySessionPlanner.PhaseBudget phases = DailySessionPlanner.PhaseBudget.forBudget(budget);
            assertEquals(budget, phases.reviewMin + phases.studyMin + phases.decideMin);
            assertEquals(budget, phases.totalMin);
        }
        DailySessionPlanner.PhaseBudget fifteen = DailySessionPlanner.PhaseBudget.forBudget(15);
        assertEquals(5, fifteen.reviewMin);
        assertEquals(6, fifteen.studyMin);
        assertEquals(4, fifteen.decideMin);
    }

    @Test
    public void planHasLessonAndStaysInBudget() throws Exception {
        MapStore store = new MapStore();
        DailySessionPlanner.Plan plan = DailySessionPlanner.plan(store, tracks(), lessons(), scenarios(), NOW);
        assertEquals(15, plan.budgetMin);
        assertEquals(DailySessionPlanner.TIER_SHORT, plan.tier);
        assertFalse(plan.items.isEmpty());
        assertEquals(plan.items.size(), plan.whyLines.size());
        boolean hasLesson = false;
        for (DailySession.Item item : plan.items) {
            if (DailySession.KIND_LESSON.equals(item.kind)) hasLesson = true;
        }
        assertTrue("progression guard: every plan contains a lesson", hasLesson);
        assertTrue(plan.totalMinutes() <= 15.001);
        assertFalse(plan.summaryLine().isEmpty());
    }

    @Test
    public void weaknessWeightLiftsWeakThemeFirst() throws Exception {
        MapStore store = new MapStore();
        JSONArray sc = scenarios();
        DecisionEngine engine = new DecisionEngine(sc, store);
        // The two Pressing situations are tried and not due, so the queue
        // head is the untried Build-up situation.
        engine.record("s-press-a", "o-strong", Arrays.asList("c1"), RICH_REASONING, NOW);
        engine.record("s-press-b", "o-strong", Arrays.asList("c1"), RICH_REASONING, NOW);
        DailySessionPlanner.Inputs inputs = new DailySessionPlanner.Inputs()
                .weakThemes(Arrays.asList("Build-up"))
                .weakThemeEvidence(java.util.Collections.singletonMap(
                        "Build-up", DailySessionPlanner.EVIDENCE_DIAGNOSIS));
        DailySessionPlanner.Plan plan = DailySessionPlanner.plan(store, tracks(), lessons(),
                sc, NOW, null, inputs);
        // Build-up's decision: density 0.004 + diagnosis total 0.036 spread
        // over its 6-minute cost = 0.010, outranking the plain weakest
        // lesson (0.009), so the weak theme's situation leads.
        assertEquals("s-build", plan.items.get(0).scenarioId);
        assertTrue(plan.whyLines.get(0).contains("Weakest theme: Build-up"));
        assertTrue(plan.whyLines.get(0).contains("diagnosed"));
    }

    @Test
    public void dueRecallOutranksFocus() throws Exception {
        MapStore store = new MapStore();
        // l2 is five days overdue; the focus names l1.
        store.put("review.due.l2", String.valueOf(NOW - 5L * 86400000L));
        DebriefPolicy.Policy p = new DebriefPolicy.Policy();
        p.date = "2023-11-14";
        p.focus = new DebriefPolicy.Item(DebriefPolicy.SLOT_FOCUS, "lesson", "l1", "Pressing lesson");
        CoachFeedbackPolicy policy = CoachFeedbackPolicy.fromPolicy(p, "Pressing lesson", "l1");
        DailySessionPlanner.Plan plan = DailySessionPlanner.plan(store, tracks(), lessons(),
                scenarios(), NOW, policy, new DailySessionPlanner.Inputs());
        assertEquals(DailySession.KIND_DUE, plan.items.get(0).kind);
        assertEquals("l2", plan.items.get(0).lessonId);
        assertTrue(plan.whyLines.get(0).contains("overdue"));
    }

    @Test
    public void recentAttemptIsDownWeighted() throws Exception {
        // One Pressing situation, attempted weakly an hour ago: it is due
        // again straight away (box 0), so it heads the queue — but the
        // recent penalty drops it below the weakest lesson, and the lesson
        // leads instead. The same attempt two days ago carries no penalty,
        // and the decision leads.
        JSONArray sc = new JSONArray();
        sc.put(scenario("s-press-a", "Pressing", "pressing-trigger"));

        MapStore recent = new MapStore();
        recent.put("mastery.l1", "2");
        recent.put("mastery.l2", "2");
        new DecisionEngine(sc, recent).record("s-press-a", "o-risky",
                Arrays.asList("c1"), RICH_REASONING, NOW - 60_000L);
        DailySessionPlanner.Inputs inputs = new DailySessionPlanner.Inputs()
                .weakThemes(Arrays.asList("Pressing"))
                .weakThemeEvidence(java.util.Collections.singletonMap(
                        "Pressing", DailySessionPlanner.EVIDENCE_DIAGNOSIS));
        DailySessionPlanner.Plan recentPlan = DailySessionPlanner.plan(recent, tracks(), lessons(),
                sc, NOW, null, inputs);
        assertEquals("l3", recentPlan.items.get(0).lessonId);

        MapStore old = new MapStore();
        old.put("mastery.l1", "2");
        old.put("mastery.l2", "2");
        new DecisionEngine(sc, old).record("s-press-a", "o-risky",
                Arrays.asList("c1"), RICH_REASONING, NOW - 2L * 86400000L);
        DailySessionPlanner.Plan oldPlan = DailySessionPlanner.plan(old, tracks(), lessons(),
                sc, NOW, null, inputs);
        assertEquals("s-press-a", oldPlan.items.get(0).scenarioId);
    }

    @Test
    public void bonusesAreCostScaledAndStackCapped() {
        // The same total bonus is worth less density on a long item: total
        // gain no longer multiplies with item length.
        double shortItem = DailySessionPlanner.effectiveDensity(0.006, 1.0, 0.036);
        double longItem = DailySessionPlanner.effectiveDensity(0.006, 6.0, 0.036);
        assertEquals(0.042, shortItem, 0.0001);
        assertEquals(0.012, longItem, 0.0001);
        assertTrue(DailySessionPlanner.MAX_STACKED_BONUS_TOTAL
                < DailySessionPlanner.W_WEAKNESS_DIAGNOSIS_TOTAL
                + DailySessionPlanner.W_WEEKLY_TOTAL
                + DailySessionPlanner.W_INTEREST_TOTAL);
        assertEquals(DailySessionPlanner.W_WEAKNESS_DIAGNOSIS_TOTAL / 2,
                DailySessionPlanner.W_WEAKNESS_HINT_TOTAL, 0.0001);
    }

    @Test
    public void protectedDueRecallBeatsStackedBonuses() throws Exception {
        MapStore store = new MapStore();
        store.put("review.due.l2", String.valueOf(NOW - 86400000L));
        // Every bonus stacked on the Build-up lesson/scenario theme.
        DailySessionPlanner.Inputs inputs = new DailySessionPlanner.Inputs()
                .weakThemes(Arrays.asList("Build-up"))
                .weakThemeEvidence(java.util.Collections.singletonMap(
                        "Build-up", DailySessionPlanner.EVIDENCE_DIAGNOSIS))
                .weeklyFocusIds(new HashSet<>(Arrays.asList("l3", "s-build")))
                .interestIds(new HashSet<>(Arrays.asList("l3", "s-build")));
        DailySessionPlanner.Plan plan = DailySessionPlanner.plan(store, tracks(), lessons(),
                scenarios(), NOW, null, inputs);
        assertEquals(DailySession.KIND_DUE, plan.items.get(0).kind);
        assertEquals("l2", plan.items.get(0).lessonId);
    }

    @Test
    public void weeklyFocusIdsDeriveFromWeakThemesAndDebriefFocus() throws Exception {
        Set<String> ids = DailySessionPlanner.weeklyFocusIds(tracks(), scenarios(),
                Arrays.asList("Pressing"), "l3");
        assertTrue(ids.contains("l1"));
        assertTrue(ids.contains("l2"));
        assertTrue(ids.contains("s-press-a"));
        assertTrue(ids.contains("l3"));
        assertFalse(ids.contains("s-build"));
        assertTrue(DailySessionPlanner.weeklyFocusIds(tracks(), scenarios(),
                new ArrayList<String>(), "").isEmpty());
    }

    @Test
    public void planIsPureRead() throws Exception {
        MapStore store = new MapStore();
        store.put("mastery.l1", "1");
        Map<String, String> before = new HashMap<>(store.map);
        DailySessionPlanner.plan(store, tracks(), lessons(), scenarios(), NOW);
        assertEquals(before, store.map);
    }

    @Test
    public void interestWeightNamesItsReason() throws Exception {
        MapStore store = new MapStore();
        // The Pressing lessons are mastered, so the Build-up lesson is both
        // the weakest-track and the next lesson.
        store.put("mastery.l1", "2");
        store.put("mastery.l2", "2");
        Set<String> interest = new HashSet<>(Arrays.asList("l3"));
        DailySessionPlanner.Inputs inputs = new DailySessionPlanner.Inputs().interestIds(interest);
        DailySessionPlanner.Plan plan = DailySessionPlanner.plan(store, tracks(), lessons(),
                scenarios(), NOW, null, inputs);
        // l3: density 0.009 + interest total 0.012 over its 4-minute cost
        // = 0.012, outranking the plain decision (0.004).
        assertEquals("l3", plan.items.get(0).lessonId);
        assertTrue(plan.whyLines.get(0).contains("Your pick"));
    }
}
