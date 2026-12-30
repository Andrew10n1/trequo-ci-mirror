package com.pitchcraft.coach;

/* I-1 (2026-12-05): struggles() wired into a per-theme diagnosis. themeVerdicts() groups last-attempt
   verdicts by scenario theme and names the weakest theme. Runs under Robolectric; not device proof. */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class DecisionEngineThemeVerdictsTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject scenario(String id, String theme) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("title", "Title " + id);
        s.put("setup", "Setup " + id);
        s.put("question", "What do you do?");
        s.put("theme", theme);
        JSONArray cues = new JSONArray();
        cues.put(new JSONObject().put("id", "c1").put("t", "Space behind").put("key", true).put("why", "because"));
        s.put("cues", cues);
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o1").put("t", "Press").put("v", "strong").put("why", "wins it").put("cost", "low"));
        options.put(new JSONObject().put("id", "o2").put("t", "Drop").put("v", "weak").put("why", "safe").put("cost", "high"));
        s.put("options", options);
        s.put("sources", new JSONArray());
        s.put("judgment", "judgment");
        return s;
    }

    private static List<String> cueC1() {
        List<String> ids = new ArrayList<>();
        ids.add("c1");
        return ids;
    }

    private static long DAY = 86_400_000L;

    @Test public void weakestThemeIsTheThemeWithHighestWeakRate() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1", "Pressing"));
        scenarios.put(scenario("s2", "Pressing"));
        scenarios.put(scenario("s3", "Build-up"));
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        // Pressing: s1 weak, s2 strong -> 1 weak of 2 attempted.
        e.record("s1", "o2", cueC1(), "We drop because we are exposed here and the cover shadow is not set up yet", now);
        e.record("s2", "o1", cueC1(), "We press because the trigger is on and the cover behind the press is set properly", now + DAY);
        // Build-up: s3 has no attempt, so it is not counted at all.

        JSONObject tv = new DecisionEngine(scenarios, kv).themeVerdicts(scenarios);
        assertEquals("Pressing", tv.optString("weakestTheme"));
        JSONArray themes = tv.optJSONArray("themes");
        assertEquals(1, themes.length()); // only Pressing has attempts
        JSONObject pressing = themes.optJSONObject(0);
        assertEquals(2, pressing.optInt("attempted"));
        assertEquals(1, pressing.optInt("weak"));
    }

    @Test public void noAttemptsMeansNoWeakestTheme() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1", "Pressing"));
        DecisionEngine e = new DecisionEngine(scenarios, new MapKv());
        JSONObject tv = e.themeVerdicts(scenarios);
        assertTrue("no attempts must yield no weakest theme", tv.optString("weakestTheme").isEmpty());
        assertEquals(0, tv.optJSONArray("themes").length());
    }

    @Test public void thinCueReadingCountsAsWeakEvenWithStrongVerdict() throws Exception {
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario("s1", "Pressing"));
        scenarios.put(scenario("s2", "Pressing"));
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        e.record("s1", "o1", cueC1(), "We press because the trigger is on and the cover behind the press is set properly", now);
        // strong verdict but thin cue reading (no cues picked) still counts as weak.
        e.record("s2", "o1", new ArrayList<String>(), "We press because the trigger is on and the cover behind the press is set properly", now + DAY);
        JSONObject tv = e.themeVerdicts(scenarios);
        JSONObject pressing = tv.optJSONArray("themes").optJSONObject(0);
        assertEquals(1, pressing.optInt("weak")); // only s2 (strong verdict, thin cue) is weak
    }
}
