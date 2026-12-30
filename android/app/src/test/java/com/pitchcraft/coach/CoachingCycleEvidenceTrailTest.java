package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Match Lab → Board → Session Builder → Game Model → Growth must carry the saved evidence
 * forward, so no stage asks the coach to work from memory.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachingCycleEvidenceTrailTest {

    private static JSONArray events() throws Exception {
        return new JSONArray()
                .put(new JSONObject().put("minute", 12).put("type", "Loss").put("outcome", "Turnover").put("zone", "Middle third"))
                .put(new JSONObject().put("minute", 31).put("type", "Press").put("outcome", "Regain").put("zone", "Middle third"))
                .put(new JSONObject().put("minute", 68).put("type", "Shot").put("outcome", "Off target").put("zone", "Final third"));
    }

    @Test
    public void everyStageShowsTheEvidenceItBuildsOn() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.analyse.startWorkflow(events(), "We lose the ball in midfield and the press never arrives.");

        a.showPage("board");
        assertTrue("board stage must show the match evidence it starts from",
                HubSmokeSupport.hasText(a.body, "Match evidence · 3 logged events"));

        a.analyse.saveWorkflowStage("board", new JSONObject()
                .put("snapshot", new JSONObject().put("scenario", "mid-block"))
                .put("rationale", "Screen the central pass and force the ball wide before pressing."));

        a.showPage("session");
        assertTrue("session stage must show the saved board response",
                HubSmokeSupport.hasText(a.body, "Board response · Screen the central pass"));

        a.analyse.saveWorkflowStage("session", new JSONObject()
                .put("title", "Press after loss")
                .put("objective", "Regain within five seconds")
                .put("setup", "40x30")
                .put("blocks", new JSONArray().put(new JSONObject().put("name", "5v4 rondo").put("minutes", 12)))
                .put("rationale", "The rondo rehearses the first pass after the regain under pressure."));

        a.showPage("model");
        assertTrue("Game Model stage must show the saved session plan",
                HubSmokeSupport.hasText(a.body, "Session plan · Press after loss · 1 block"));

        a.analyse.saveWorkflowStage("gameModel", new JSONObject()
                .put("phase", "Defending").put("phaseId", "defence")
                .put("principle", "On loss, the nearest three press the ball carrier and the rest screen forward passes."));

        a.showPage("growth");
        assertTrue("reflection must show the board response",
                HubSmokeSupport.hasText(a.body, "Board response · Screen the central pass"));
        assertTrue("reflection must show the session plan",
                HubSmokeSupport.hasText(a.body, "Session plan · Press after loss"));
        assertTrue("reflection must show the saved Game Model principle",
                HubSmokeSupport.hasText(a.body, "Game Model · Defending"));
    }
}
