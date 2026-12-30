package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 2: the StatsBomb scenarios merge into the authored Decision Trainer
 * queue without duplicates, and a missing StatsBomb file never breaks the trainer.
 * Written, not run (no Java toolchain on this VM). Runs under Robolectric
 * (org.json is the Android-framework copy here) — see below.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DecisionTrainerScenariosTest {

    private static JSONArray ids(String... ids) throws Exception {
        JSONArray a = new JSONArray();
        for (String id : ids) a.put(new JSONObject().put("id", id));
        return a;
    }

    @Test
    public void mergeAppendsExtraScenariosAfterAuthored() throws Exception {
        JSONArray merged = DecisionTrainerScreen.mergeScenarios(
                ids("a", "b"), ids("c", "d"));
        assertEquals(4, merged.length());
        assertEquals("a", merged.getJSONObject(0).getString("id"));
        assertEquals("d", merged.getJSONObject(3).getString("id"));
    }

    @Test
    public void mergeSkipsDuplicatesAndEmptyIds() throws Exception {
        JSONArray merged = DecisionTrainerScreen.mergeScenarios(
                ids("a", "b"), ids("b", "c", ""));
        assertEquals(3, merged.length());
        assertEquals("a", merged.getJSONObject(0).getString("id"));
        assertEquals("b", merged.getJSONObject(1).getString("id"));
        assertEquals("c", merged.getJSONObject(2).getString("id"));
    }

    @Test
    public void mergeSkipsNonObjectAuthoredElements() throws Exception {
        // J16 (4 Dec 2026): a non-object element in the authored scenarios used to be stored
        // in the merged array, and the dedup loop then NPEd on it as soon as the StatsBomb
        // side supplied a scenario with a non-empty id. The bad element is skipped and the
        // trainer keeps the good scenarios on both sides.
        JSONArray authored = new JSONArray();
        authored.put(new JSONObject().put("id", "a"));
        authored.put("not-an-object");
        authored.put(JSONObject.NULL);
        authored.put(new JSONObject().put("id", "b"));
        JSONArray merged = DecisionTrainerScreen.mergeScenarios(authored, ids("c"));
        assertEquals(3, merged.length());
        assertEquals("a", merged.getJSONObject(0).getString("id"));
        assertEquals("b", merged.getJSONObject(1).getString("id"));
        assertEquals("c", merged.getJSONObject(2).getString("id"));
    }

    @Test
    public void mergeToleratesNullSides() throws Exception {
        assertEquals(2, DecisionTrainerScreen.mergeScenarios(ids("a", "b"), null).length());
        assertEquals(1, DecisionTrainerScreen.mergeScenarios(null, ids("c")).length());
        assertEquals(0, DecisionTrainerScreen.mergeScenarios(null, null).length());
    }

    @Test
    public void mergePreservesScenarioFields() throws Exception {
        JSONArray authored = new JSONArray();
        authored.put(new JSONObject().put("id", "a").put("theme", "Reading the data"));
        JSONArray extra = new JSONArray();
        extra.put(new JSONObject().put("id", "sb:x").put("theme", "Reading the data")
                .put("title", "Griezmann's 0.78 xG chance"));
        JSONArray merged = DecisionTrainerScreen.mergeScenarios(authored, extra);
        assertEquals("Griezmann's 0.78 xG chance", merged.getJSONObject(1).getString("title"));
        assertEquals("Reading the data", merged.getJSONObject(1).getString("theme"));
    }
}
