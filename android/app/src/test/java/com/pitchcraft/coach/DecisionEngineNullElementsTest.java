package com.pitchcraft.coach;

/* F8 (2026-12-04): a non-object element in the scenarios / options / cues
   arrays must be skipped, not crash. DecisionEngine used to dereference
   optJSONObject(i) without a null-check in review(), queue(), struggles(),
   triedCount() and coachSummary(), so one bad element NPEd — in the screen
   on every paint() after the first, outside render()'s try.
   Written, not run here (no Java/Android toolchain on this VM). */

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DecisionEngineNullElementsTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject scenario(String id) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("title", "Title " + id);
        s.put("setup", "Setup " + id);
        s.put("question", "What do you do?");
        JSONArray cues = new JSONArray();
        cues.put(new JSONObject().put("id", "c1").put("t", "Space behind").put("key", true).put("why", "because"));
        cues.put(new JSONObject().put("id", "c2").put("t", "Crowd noise").put("key", false).put("why", "noise"));
        s.put("cues", cues);
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o1").put("t", "Press").put("v", "strong").put("why", "wins it").put("cost", "low"));
        options.put(new JSONObject().put("id", "o2").put("t", "Drop").put("v", "weak").put("why", "safe").put("cost", "high"));
        s.put("options", options);
        s.put("sources", new JSONArray());
        s.put("judgment", "judgment");
        return s;
    }

    @Test public void nonObjectScenarioElementIsSkippedEverywhere() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put("not-an-object");
        scenarios.put(scenario("s1"));
        scenarios.put(42);
        DecisionEngine e = new DecisionEngine(scenarios, new MapKv());
        assertEquals(Arrays.asList("s1"), e.queue(System.currentTimeMillis()));
        assertEquals(0, e.triedCount());
        assertTrue(e.struggles().isEmpty());
        assertEquals(0, e.dueReviewCount(System.currentTimeMillis()));
        assertNotNull(e.get("s1"));
        assertNull(e.get("missing"));
        List<String> cueIds = new ArrayList<>();
        cueIds.add("c1");
        JSONObject fb = e.review("s1", "o1", cueIds, "We press because the trigger is on, the receiver is side-on and cover is set behind the ball");
        assertEquals("strong", fb.optString("verdict"));
        assertEquals("complete", fb.optString("cueReading"));
    }

    @Test public void nonObjectCueAndOptionElementsAreSkippedInReview() throws Exception {
        JSONObject s = scenario("s1");
        s.getJSONArray("cues").put("not-an-object");
        s.getJSONArray("options").put(7);
        JSONArray scenarios = new JSONArray();
        scenarios.put(s);
        DecisionEngine e = new DecisionEngine(scenarios, new MapKv());
        // Weak option: the strong-option search must still find "Press" past the bad element.
        JSONObject fb = e.review("s1", "o2", new ArrayList<String>(), "We drop because the press is not on, the trigger is gone and we are exposed here");
        assertEquals("weak", fb.optString("verdict"));
        assertEquals(1, fb.optJSONArray("alternatives").length());
        assertEquals("o1", fb.optJSONArray("alternatives").getJSONObject(0).optString("id"));
        String prompts = fb.optJSONArray("prompts").toString();
        assertTrue(prompts, prompts.contains("A stronger fit was: Press"));
        assertFalse("a skipped element must not leak into the prompt text", prompts.contains("not-an-object"));
        // The missed key cue is still reported by name, with no separator garbage from the skipped element.
        assertTrue(prompts, prompts.contains("You did not pick: Space behind"));
    }

    @Test public void coachSummarySurvivesAnOptionThatNoLongerExists() throws Exception {
        MapKv kv = new MapKv();
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1"));
        DecisionEngine first = new DecisionEngine(scenarios, kv);
        first.record("s1", "o1", new ArrayList<String>(), "We press because the trigger is on, the receiver is side-on and cover is set behind the ball", 1000L);
        // Same stored attempt, but the scenario was re-authored without option o1.
        JSONObject edited = scenario("s1");
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o2").put("t", "Drop").put("v", "weak").put("why", "safe").put("cost", "high"));
        edited.put("options", options);
        JSONArray editedScenarios = new JSONArray();
        editedScenarios.put(edited);
        DecisionEngine second = new DecisionEngine(editedScenarios, kv);
        String summary = second.coachSummary("s1");
        assertTrue(summary, summary.contains("(option no longer in this scenario)"));
    }
}
