package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** A relaunch (a fresh activity over the same saved data) resumes the coaching cycle at the exact next stage. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachingCycleResumeTest {
    private static MainActivity relaunch() {
        MainActivity loaded = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(loaded);
        return loaded;
    }

    private static JSONObject art() throws Exception { return new JSONObject().put("v", "x"); }

    @Test public void eachSavedStageResumesAtTheNextOneAfterRelaunch() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.analyse.startWorkflow(new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12)),
                "Our press leaves space behind the midfield line.");
        assertEquals("board", relaunch().analyse.workflowNextPage(relaunch().analyse.activeWorkflow()));
        a.analyse.saveWorkflowStage("board", art());
        MainActivity b = relaunch();
        assertNotNull(b.analyse.activeWorkflow());
        assertEquals("session", b.analyse.workflowNextPage(b.analyse.activeWorkflow()));
        a.analyse.saveWorkflowStage("session", art());
        b = relaunch();
        assertEquals("model", b.analyse.workflowNextPage(b.analyse.activeWorkflow()));
        a.analyse.saveWorkflowStage("gameModel", art());
        b = relaunch();
        assertEquals("growth", b.analyse.workflowNextPage(b.analyse.activeWorkflow()));
    }

    @Test public void homeContinueButtonOpensTheResumedStage() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.analyse.startWorkflow(new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12)),
                "Our press leaves space behind the midfield line.");
        a.analyse.saveWorkflowStage("board", art());
        MainActivity b = relaunch();
        b.showPage("home");
        // Test updated to the redesign: ebe51521 made Home's one action a gold arrow TextView whose words
        // live in the content description (HomeHub.java:339-342, tag "home-start", desc "Weiter").
        android.view.View go = HubSmokeSupport.descStarting(b.body, "Continue");
        assertNotNull("Home offers the continued cycle", go);
        HubSmokeSupport.tap(go);
        assertEquals("session", b.page);
    }

    @Test public void aSecondCycleCannotReplaceTheActiveOne() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        JSONArray events = new JSONArray().put(new JSONObject().put("type", "Goal").put("minute", 12));
        a.analyse.startWorkflow(events, "Our press leaves space behind the midfield line.");
        String first = a.store.get("workflow.active", "");
        a.analyse.startWorkflow(events, "A completely different problem about set pieces.");
        assertEquals(first, a.store.get("workflow.active", ""));
    }

    @Test public void onlyTheLatestFortyEventsAreKeptAndTheTrueCountIsRecorded() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        JSONArray events = new JSONArray();
        for (int i = 0; i < 55; i++) events.put(new JSONObject().put("type", "Shot").put("minute", i));
        a.analyse.startWorkflow(events, "Our press leaves space behind the midfield line.");
        JSONObject match = a.analyse.activeWorkflow().getJSONObject("stages").getJSONObject("match").getJSONObject("artifact");
        assertEquals(55, match.getInt("eventCount"));
        JSONArray kept = match.getJSONArray("events");
        assertEquals(40, kept.length());
        assertEquals(15, kept.getJSONObject(0).getInt("minute"));
        assertEquals(54, kept.getJSONObject(39).getInt("minute"));
    }
}
