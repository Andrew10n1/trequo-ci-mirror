package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** DecisionEngine theme verdicts + reasoning rubric v2 (transform lane 1,
    FEAT-3 + FEAT-13): per-theme nextPractice pointers, the theme-level
    weakest-axis line from first attempts, and the one shared rubric judge.
    Uses org.json, so it runs under the Robolectric runner. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DecisionEngineAxisLineTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final long T1 = 1_700_000_000_000L;
    private static final long T2 = T1 + 3_600_000L;
    private static final long T3 = T1 + 7_200_000L;

    /** Reasoning that hits all four checks plus both depth moves. */
    static final String RICH = "We press now because the full-back is side-on and the trigger "
            + "is clear; if it fails we are stretched and the keeper plays out, so we switch unless "
            + "the midfielder drops — we would hold instead, and the second ball is ours.";

    private static JSONObject scenario(String id, String theme, String principle,
                                       String nextPracticeLabel) throws Exception {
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
        if (nextPracticeLabel != null) {
            s.put("nextPractice", new JSONObject().put("kind", "lesson").put("id", "l-" + id)
                    .put("label", nextPracticeLabel));
        }
        return s;
    }

    private static JSONArray scenarios() throws Exception {
        JSONArray out = new JSONArray();
        out.put(scenario("s1", "Pressing", "pressing-trigger", "Pressing lesson"));
        out.put(scenario("s2", "Pressing", "pressing-trigger", "Pressing drill"));
        out.put(scenario("s3", "Build-up", "build-up-vs-press", "Build-up lesson"));
        out.put(scenario("s4", "Set pieces", "set-piece-defence", null));
        return out;
    }

    private static DecisionEngine engineWithAttempts(MapStore store) throws Exception {
        JSONArray sc = scenarios();
        DecisionEngine engine = new DecisionEngine(sc, store);
        engine.record("s1", "o-risky", Arrays.asList("c1"), RICH, T1);
        engine.record("s2", "o-risky", Arrays.asList("c1"), RICH, T2);
        engine.record("s3", "o-strong", Arrays.asList("c1"), RICH, T3);
        return engine;
    }

    @Test
    public void themeVerdictsCarryFirstAttemptsAndNextPractice() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = engineWithAttempts(store);
        JSONObject verdicts = engine.themeVerdicts(scenarios());
        assertEquals("Pressing", verdicts.optString("weakestTheme"));
        JSONArray themes = verdicts.optJSONArray("themes");
        assertEquals(2, themes.length());
        JSONObject pressing = themes.optJSONObject(0);
        assertEquals("Pressing", pressing.optString("theme"));
        assertEquals(2, pressing.optInt("attempted"));
        assertEquals(2, pressing.optInt("weak"));
        assertEquals(1.0, pressing.optDouble("weakRate"), 0.001);
        assertEquals(2, pressing.optInt("firstN"));
        assertEquals(0, pressing.optInt("firstStrong"));
        JSONObject np = pressing.optJSONObject("nextPractice");
        assertNotNull(np);
        assertEquals("Pressing lesson", np.optString("label"));
        JSONObject buildup = themes.optJSONObject(1);
        assertEquals("Build-up", buildup.optString("theme"));
        assertEquals(0, buildup.optInt("weak"));
        assertEquals(1, buildup.optInt("firstN"));
        assertEquals(1, buildup.optInt("firstStrong"));
    }

    @Test
    public void weakestAxisLineNamesFirstAttemptsAndNextPractice() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = engineWithAttempts(store);
        assertEquals("Pressing — 0 of your last 2 first attempts were strong. "
                + "Practise next: Pressing lesson.", engine.weakestAxisLine(scenarios()));
    }

    @Test
    public void weakestAxisLineEmptyWithoutTwoFirstAttempts() throws Exception {
        MapStore store = new MapStore();
        JSONArray sc = scenarios();
        DecisionEngine engine = new DecisionEngine(sc, store);
        engine.record("s1", "o-risky", Arrays.asList("c1"), RICH, T1);
        assertEquals("", engine.weakestAxisLine(sc));
    }

    @Test
    public void nextPracticeForScenarioFallsBackToTheme() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = engineWithAttempts(store);
        assertEquals("Build-up lesson",
                engine.nextPracticeForScenario("s3").label);
        assertNull(engine.nextPracticeForScenario("s4"));
        assertNull(engine.nextPracticeForScenario("unknown"));
    }

    @Test
    public void rubricJudgeScoresFourChecksAndTwoDepthMoves() throws Exception {
        JSONObject sc = scenario("s1", "Pressing", "pressing-trigger", "Pressing lesson");
        JSONObject judged = DecisionEngine.ReasoningRubric.judge(sc, RICH);
        assertEquals(4, judged.optInt("score"));
        assertEquals("strong", judged.optString("strength"));
        JSONObject checks = judged.optJSONObject("checks");
        assertTrue(checks.optBoolean("cue"));
        assertTrue(checks.optBoolean("cost"));
        assertTrue(checks.optBoolean("change"));
        assertTrue(checks.optBoolean("opponent"));
        JSONObject depth = judged.optJSONObject("depthChecks");
        assertTrue(depth.optBoolean("counterfactual"));
        assertTrue(depth.optBoolean("secondOrder"));
    }

    @Test
    public void rubricDepthMovesNeverEnterTheScore() throws Exception {
        JSONObject sc = scenario("s1", "Pressing", "pressing-trigger", "Pressing lesson");
        // Hits the counterfactual only — no four-check keyword at all.
        JSONObject judged = DecisionEngine.ReasoningRubric.judge(sc,
                "We would hold instead and wait for a better moment to press again today.");
        assertEquals(0, judged.optInt("score"));
        assertEquals("thin", judged.optString("strength"));
        assertTrue(judged.optJSONObject("depthChecks").optBoolean("counterfactual"));
        assertFalse(judged.optJSONObject("depthChecks").optBoolean("secondOrder"));
    }

    @Test
    public void rubricMissingKeywordSetFailsTheCheck() throws Exception {
        JSONObject sc = new JSONObject().put("id", "bare");
        // No authored set at all: every check fails — except cost, whose
        // generic risk words still fire when the reasoning names a risk.
        JSONObject judged = DecisionEngine.ReasoningRubric.judge(sc,
                "The risk is real and we must weigh it carefully before we press on today.");
        assertEquals(1, judged.optInt("score"));
        assertTrue(judged.optJSONObject("checks").optBoolean("cost"));
        assertFalse(judged.optJSONObject("checks").optBoolean("cue"));
        assertFalse(judged.optJSONObject("checks").optBoolean("change"));
        assertFalse(judged.optJSONObject("checks").optBoolean("opponent"));
    }

    @Test
    public void reasoningChecksDelegateToTheSharedRubric() throws Exception {
        JSONObject sc = scenario("s1", "Pressing", "pressing-trigger", "Pressing lesson");
        assertEquals(DecisionEngine.ReasoningRubric.check(sc, RICH).toString(),
                DecisionEngine.reasoningChecks(sc, RICH).toString());
        assertEquals(DecisionEngine.ReasoningRubric.depth(sc, RICH).toString(),
                DecisionEngine.depthChecks(sc, RICH).toString());
    }
}
