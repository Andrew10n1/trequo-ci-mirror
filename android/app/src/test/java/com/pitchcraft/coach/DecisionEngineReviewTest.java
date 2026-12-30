package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * #9: the real-match scenario carries its match + actual outcome through review(),
 * and every scenario's review status is honest. Reads the regenerated asset itself
 * (system property trequo.decisionAsset), so a stale or hand-edited JSON fails here.
 *
 * Runs under Robolectric: without the runner, plain JUnit loads org.json from the
 * android.jar stubs and the first call throws RuntimeException("Stub!") (CI #377).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DecisionEngineReviewTest {

    private static DecisionEngine engine() throws Exception {
        String path = System.getProperty("trequo.decisionAsset");
        if (path == null) {
            // CI sets no trequo.decisionAsset property (build.gradle declares no
            // testOptions systemProperty for it), so fall back to the asset in the
            // repo itself: module dir first (Gradle runs unit tests there), then
            // repo root. The property still wins when it is set.
            String[] candidates = {
                    "src/main/assets/decision_scenarios.json",
                    "android/app/src/main/assets/decision_scenarios.json"
            };
            for (String candidate : candidates) {
                if (Files.isRegularFile(Paths.get(candidate))) { path = candidate; break; }
            }
        }
        assertNotNull("run with -Dtrequo.decisionAsset=<path to decision_scenarios.json>", path);
        String raw = new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
        JSONArray scenarios = new JSONObject(raw).getJSONArray("scenarios");
        Map<String, String> store = new HashMap<>();
        KeyValueStore kv = new KeyValueStore() {
            @Override public String get(String key, String fallback) { return store.getOrDefault(key, fallback); }
            @Override public void put(String key, String value) { store.put(key, value); }
        };
        return new DecisionEngine(scenarios, kv);
    }

    @Test
    public void realMatchScenarioCarriesMatchAndOutcome() throws Exception {
        DecisionEngine engine = engine();
        // 25 since the scenario families (12 Dec 2026): 7 rung-1 worked examples, 7 guided,
        // 10 cold, 1 ungated supplement (was 8 before the families were authored).
        assertEquals(25, engine.scenarios().length());
        JSONObject s = engine.get("fra-cro-2018-fk18");
        assertNotNull(s);
        JSONObject match = s.optJSONObject("match");
        assertNotNull(match);
        assertEquals(8658, match.optInt("statsbombMatchId"));
        assertEquals("France", match.optString("home"));
        assertEquals("Croatia", match.optString("away"));
        assertEquals("0-0", match.optString("score"));
        assertEquals("fra-cro-2018-final", match.optString("clip"));
        JSONObject outcome = s.optJSONObject("actualOutcome");
        assertNotNull(outcome);
        assertTrue(outcome.optString("text").contains("Mand\u017euki\u0107"));
        assertTrue(outcome.optString("text").contains("France 1-0"));
        assertTrue(outcome.optString("nextEvent").contains("19:15"));
    }

    @Test
    public void reviewPassesMatchOutcomeAndStatusThrough() throws Exception {
        DecisionEngine engine = engine();
        JSONObject fb = engine.review("fra-cro-2018-fk18", "keeper-claims",
                Arrays.asList("first-ball", "keeper", "range"),
                "The keeper owns the six-yard box here, but if he misses it the goal is open.");
        assertEquals("strong", fb.optString("verdict"));
        assertEquals("authored-not-validated", fb.optString("reviewStatus"));
        assertNotNull(fb.optJSONObject("match"));
        assertEquals(8658, fb.optJSONObject("match").optInt("statsbombMatchId"));
        assertTrue(fb.optJSONObject("actualOutcome").optString("text").contains("France 1-0"));
        assertTrue(fb.optString("limits").contains("not expert-validated"));
    }

    @Test
    public void everyScenarioIsHonestlyLabelled() throws Exception {
        DecisionEngine engine = engine();
        for (int i = 0; i < engine.scenarios().length(); i++) {
            JSONObject s = engine.scenarios().optJSONObject(i);
            JSONObject fb = engine.review(s.optString("id"), s.optJSONArray("options").optJSONObject(0).optString("id"),
                    Collections.emptyList(), "My reasoning here, including what could go wrong if it fails.");
            assertEquals("authored-not-validated", fb.optString("reviewStatus"));
        }
        // the six authored scenarios have no real match; only the World Cup final does
        int withMatch = 0;
        for (int i = 0; i < engine.scenarios().length(); i++) {
            if (engine.scenarios().optJSONObject(i).optJSONObject("match") != null) withMatch++;
        }
        assertEquals(1, withMatch);
        assertFalse(engine.get("press-trigger").has("match"));
    }
}
