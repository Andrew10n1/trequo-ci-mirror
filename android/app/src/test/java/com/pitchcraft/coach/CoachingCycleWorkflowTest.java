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

/** Coaching-cycle state persistence checks. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachingCycleWorkflowTest {
    private static MainActivity boot() {
        return HubSmokeSupport.boot();
    }

    private static JSONArray events() throws Exception {
        return new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12));
    }

    private static JSONObject artifact(String value) throws Exception {
        return new JSONObject().put("value", value);
    }

    private static JSONObject start(MainActivity a) throws Exception {
        a.analyse.startWorkflow(events(), "Our press leaves space behind the midfield line.");
        return a.analyse.activeWorkflow();
    }

    private static void finishStages(MainActivity a) throws Exception {
        a.analyse.saveWorkflowStage("board", artifact("board"));
        a.analyse.saveWorkflowStage("session", artifact("session"));
        a.analyse.saveWorkflowStage("gameModel", artifact("gameModel"));
    }

    @Test public void startStoresActiveMatchStageAndCanReadIt() throws Exception {
        MainActivity a = boot();
        JSONObject cycle = start(a);

        assertNotNull(cycle);
        assertEquals("active", cycle.optString("status"));
        assertEquals("Our press leaves space behind the midfield line.", cycle.optString("problem"));
        assertEquals(1, cycle.getJSONObject("stages").getJSONObject("match")
                .getJSONObject("artifact").getJSONArray("events").length());
        assertEquals(cycle.toString(), a.store.get("workflow.active", ""));
    }

    /** The low-level save only runs after the learner confirms (see CoachingCycleDiscardConfirmTest). */
    @Test public void stageSavesPersistAndLowLevelResaveClearsDownstreamStagesAfterConfirmation() throws Exception {
        MainActivity a = boot();
        start(a);

        a.analyse.saveWorkflowStage("board", artifact("board one"));
        a.analyse.saveWorkflowStage("session", artifact("session one"));
        a.analyse.saveWorkflowStage("gameModel", artifact("model one"));
        JSONObject stages = a.analyse.activeWorkflow().getJSONObject("stages");
        assertTrue(stages.has("board"));
        assertTrue(stages.has("session"));
        assertTrue(stages.has("gameModel"));
        assertEquals("session one", stages.getJSONObject("session").getJSONObject("artifact").optString("value"));

        a.analyse.saveWorkflowStage("board", artifact("board two"));
        stages = a.analyse.activeWorkflow().getJSONObject("stages");
        assertEquals("board two", stages.getJSONObject("board").getJSONObject("artifact").optString("value"));
        assertFalse(stages.has("session"));
        assertFalse(stages.has("gameModel"));
        assertTrue(a.store.get("workflow.active", "").contains("board two"));
    }

    @Test public void completionArchivesCycleClearsActiveAndCapsHistoryAtTwenty() throws Exception {
        MainActivity a = boot();
        JSONObject first = start(a);
        finishStages(a);
        a.profile.completeWorkflowCycle(a.analyse.activeWorkflow(), "Next time I will check the midfield line earlier.");

        assertNull(a.analyse.activeWorkflow());
        JSONArray history = a.store.getArray("workflow.cycles");
        assertEquals(1, history.length());
        assertEquals("completed", history.getJSONObject(0).optString("status"));
        assertEquals("Next time I will check the midfield line earlier.", history.getJSONObject(0).optString("reflection"));

        for (int i = 0; i < 21; i++) {
            JSONObject cycle = start(a);
            finishStages(a);
            a.profile.completeWorkflowCycle(a.analyse.activeWorkflow(), "I will observe the next match before changing the practice.");
        }
        history = a.store.getArray("workflow.cycles");
        assertEquals(20, history.length());
        assertEquals("completed", history.optJSONObject(0).optString("status"));
        assertNull(a.analyse.activeWorkflow());
    }

    @Test public void corruptActiveWorkflowIsClearedOnRead() {
        MainActivity a = boot();
        a.store.put("workflow.active", "{broken");

        assertNull(a.analyse.activeWorkflow());
        assertEquals("", a.store.get("workflow.active", ""));
    }
}
