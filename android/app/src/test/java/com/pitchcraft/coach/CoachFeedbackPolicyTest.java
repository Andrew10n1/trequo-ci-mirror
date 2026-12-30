package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** CoachFeedbackPolicy (transform lane 1, FEAT-2): the debrief's tomorrow
    focus as a weighted policy input — accept / adjust per item, re-plan
    without touching stored evidence. Uses org.json, so it runs under the
    Robolectric runner. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachFeedbackPolicyTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final long NOW = 1_700_000_000_000L;

    private static DebriefPlan.Debrief debriefWithWeakness() {
        List<DebriefPlan.Observation> obs = new ArrayList<>();
        obs.add(new DebriefPlan.Observation("decision", "s1", "Situation 1", false));
        obs.add(new DebriefPlan.Observation("decision", "s1", "Situation 1", false));
        obs.add(new DebriefPlan.Observation("quiz", "l1", "Pressing lesson", true));
        return DebriefPlan.build(obs, new ArrayList<String>());
    }

    private static List<DailySession.Item> plan() {
        List<DailySession.Item> out = new ArrayList<>();
        DailySession.Item lesson = new DailySession.Item();
        lesson.kind = DailySession.KIND_LESSON;
        lesson.lessonId = "l1";
        lesson.title = "Pressing lesson";
        lesson.estMinutes = 5;
        out.add(lesson);
        DailySession.Item decision = new DailySession.Item();
        decision.kind = DailySession.KIND_DECISION;
        decision.scenarioId = "s1";
        decision.title = "Situation 1";
        decision.estMinutes = 6;
        out.add(decision);
        DailySession.Item next = new DailySession.Item();
        next.kind = DailySession.KIND_LESSON;
        next.lessonId = "l2";
        next.title = "Second lesson";
        next.estMinutes = 4;
        out.add(next);
        return out;
    }

    @Test
    public void fromDebriefBuildsFocusRepeatDefer() {
        DebriefPlan.Debrief debrief = debriefWithWeakness();
        assertTrue(debrief.hasWeakness());
        assertEquals("s1", debrief.tomorrowFocusId);
        CoachFeedbackPolicy policy = CoachFeedbackPolicy.fromDebrief("2023-11-14", debrief, plan());
        assertTrue(policy.present());
        assertEquals("Situation 1", policy.tomorrowFocus());
        assertEquals("s1", policy.tomorrowFocusId());
        assertEquals("Tomorrow's focus: Situation 1", policy.tomorrowFocusLine());
        DebriefPolicy.Policy p = policy.toDebriefPolicy();
        assertEquals("s1", p.focus.id);
        assertEquals("s1", p.repeat.id);
        assertEquals("l2", p.defer.id);
    }

    @Test
    public void respondAdjustsWithoutTouchingOriginal() {
        CoachFeedbackPolicy policy = CoachFeedbackPolicy.fromDebrief("2023-11-14",
                debriefWithWeakness(), plan());
        CoachFeedbackPolicy adjusted = policy.respond(DebriefPolicy.SLOT_FOCUS,
                DebriefPolicy.ACTION_ADJUST, "l2", "Second lesson");
        assertEquals("l2", adjusted.tomorrowFocusId());
        assertEquals("Second lesson", adjusted.tomorrowFocus());
        assertEquals(DebriefPolicy.STATE_ADJUSTED, adjusted.toDebriefPolicy().focus.state);
        // The original policy is untouched: respond() returns a copy.
        assertEquals("s1", policy.tomorrowFocusId());
        assertEquals(DebriefPolicy.STATE_PENDING, policy.toDebriefPolicy().focus.state);
    }

    @Test
    public void respondRemoveClearsFocus() {
        CoachFeedbackPolicy policy = CoachFeedbackPolicy.fromDebrief("2023-11-14",
                debriefWithWeakness(), plan());
        CoachFeedbackPolicy removed = policy.respond(DebriefPolicy.SLOT_FOCUS,
                DebriefPolicy.ACTION_REMOVE, null, null);
        assertEquals("", removed.tomorrowFocus());
        assertEquals("", removed.tomorrowFocusLine());
        assertFalse(removed.toDebriefPolicy().focus.active());
    }

    @Test
    public void respondAcceptKeepsFocus() {
        CoachFeedbackPolicy policy = CoachFeedbackPolicy.fromDebrief("2023-11-14",
                debriefWithWeakness(), plan());
        CoachFeedbackPolicy accepted = policy.respond(DebriefPolicy.SLOT_FOCUS,
                DebriefPolicy.ACTION_ACCEPT, null, null);
        assertEquals("s1", accepted.tomorrowFocusId());
        assertEquals(DebriefPolicy.STATE_ACCEPTED, accepted.toDebriefPolicy().focus.state);
    }

    @Test
    public void replanIsPureRead() throws Exception {
        MapStore store = new MapStore();
        JSONArray tracks = new JSONArray();
        JSONObject track = new JSONObject().put("num", 1).put("name", "Pressing");
        JSONArray lessons = new JSONArray();
        lessons.put(new JSONObject().put("id", "l1").put("name", "Pressing lesson")
                .put("quiz", new JSONArray()));
        track.put("lessons", lessons);
        tracks.put(track);
        JSONObject lessonsObj = new JSONObject();
        lessonsObj.put("l1", new JSONObject().put("id", "l1").put("name", "Pressing lesson"));
        Map<String, String> before = new HashMap<>(store.map);
        CoachFeedbackPolicy policy = CoachFeedbackPolicy.fromDebrief("2023-11-14",
                debriefWithWeakness(), plan());
        DailySessionPlanner.Plan replanned = policy.replan(store, tracks, lessonsObj,
                new JSONArray(), NOW, new DailySessionPlanner.Inputs());
        assertEquals(before, store.map);
        assertFalse(replanned.items.isEmpty());
    }

    @Test
    public void jsonRoundTripKeepsFocus() {
        CoachFeedbackPolicy policy = CoachFeedbackPolicy.fromDebrief("2023-11-14",
                debriefWithWeakness(), plan());
        CoachFeedbackPolicy read = CoachFeedbackPolicy.fromJson(policy.toJson());
        assertTrue(read.present());
        assertEquals("s1", read.toDebriefPolicy().focus.id);
        assertEquals("s1", read.tomorrowFocusId());
    }

    @Test
    public void emptyPolicyHasNoFocusLine() {
        CoachFeedbackPolicy policy = CoachFeedbackPolicy.fromStoredPolicy(null);
        assertFalse(policy.present());
        assertEquals("", policy.tomorrowFocusLine());
    }
}
