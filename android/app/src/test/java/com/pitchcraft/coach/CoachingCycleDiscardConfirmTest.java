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

/** Re-saving an earlier coaching-cycle step must ask before it discards later saved steps. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachingCycleDiscardConfirmTest {
    private static JSONObject artifact(String value) throws Exception {
        return new JSONObject().put("value", value);
    }

    private static MainActivity cycleWithAllStages() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.analyse.startWorkflow(new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12)),
                "Our press leaves space behind the midfield line.");
        a.analyse.saveWorkflowStage("board", artifact("board one"));
        a.analyse.saveWorkflowStage("session", artifact("session one"));
        a.analyse.saveWorkflowStage("gameModel", artifact("model one"));
        return a;
    }

    private static JSONObject stages(MainActivity a) throws Exception {
        return a.analyse.activeWorkflow().getJSONObject("stages");
    }

    @Test public void cancelKeepsEveryDownstreamArtifactAndTheOldBoard() throws Exception {
        MainActivity a = cycleWithAllStages();
        boolean[] saved = {false};
        a.analyse.confirmAndSaveWorkflowStage("board", artifact("board two"), () -> saved[0] = true);

        assertNotNull("a confirmation is shown", HubSmokeSupport.latestSheet());
        HubSmokeSupport.tapSheet("Keep saved work");

        assertFalse(saved[0]);
        JSONObject s = stages(a);
        assertEquals("board one", s.getJSONObject("board").getJSONObject("artifact").optString("value"));
        assertEquals("session one", s.getJSONObject("session").getJSONObject("artifact").optString("value"));
        assertEquals("model one", s.getJSONObject("gameModel").getJSONObject("artifact").optString("value"));
    }

    @Test public void theConfirmationNamesWhatWillBeDiscarded() throws Exception {
        MainActivity a = cycleWithAllStages();
        a.analyse.confirmAndSaveWorkflowStage("board", artifact("board two"), () -> { });
        String text = HubSmokeSupport.sheetText();
        assertTrue(text, text.contains("saved session plan"));
        assertTrue(text, text.contains("saved Game Model principle"));
    }

    @Test public void confirmingDiscardsLaterStepsAndSavesTheNewOne() throws Exception {
        MainActivity a = cycleWithAllStages();
        boolean[] saved = {false};
        a.analyse.confirmAndSaveWorkflowStage("board", artifact("board two"), () -> saved[0] = true);
        HubSmokeSupport.tapSheet("Replace and discard");
        org.robolectric.shadows.ShadowLooper.idleMainLooper();

        assertTrue(saved[0]);
        JSONObject s = stages(a);
        assertEquals("board two", s.getJSONObject("board").getJSONObject("artifact").optString("value"));
        assertFalse(s.has("session"));
        assertFalse(s.has("gameModel"));
    }

    @Test public void sessionResaveNamesOnlyTheGameModelStep() throws Exception {
        MainActivity a = cycleWithAllStages();
        a.analyse.confirmAndSaveWorkflowStage("session", artifact("session two"), () -> { });
        String text = HubSmokeSupport.sheetText();
        assertTrue(text.contains("Game Model principle"));
        assertFalse(text, text.contains("session plan"));
        HubSmokeSupport.tapSheet("Keep saved work");
        assertTrue(stages(a).has("gameModel"));
    }

    @Test public void noDownstreamStepsSavesImmediatelyWithoutADialog() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.analyse.startWorkflow(new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12)), "Our press leaves space behind the midfield line.");
        boolean[] saved = {false};
        android.app.Dialog before = HubSmokeSupport.latestSheet();
        a.analyse.confirmAndSaveWorkflowStage("board", artifact("board one"), () -> saved[0] = true);
        assertTrue(saved[0]);
        assertTrue("no new dialog", HubSmokeSupport.latestSheet() == before);
        assertTrue(stages(a).has("board"));
    }
}
