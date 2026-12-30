package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.widget.Button;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * One repeatable coaching-cycle journey, end to end at the Robolectric tier:
 * match evidence -&gt; tactical board -&gt; session plan -&gt; Game Model principle -&gt;
 * reflection, with a relaunch (interruption) mid-cycle, then a Coach K assessment
 * that fails. The failure must be reported, must re-enable the assess action, and
 * must not undo or block the completed cycle (roadmap guardrail: failed or
 * unavailable AI assessment does not block cycle completion), and a new cycle must
 * be startable afterwards.
 *
 * <p>The Coach K failure is deterministic and offline: the endpoint is cleared, so
 * {@code CoachApi.ask} fails as not-configured before any network use (the same
 * boundary {@code CoachKOfflineFlowTest} pins). No token, endpoint or live service
 * is involved. Stage-level behaviour stays covered by
 * {@code CoachingCycleWorkflowTest}, {@code CoachingCycleResumeTest},
 * {@code CoachingCycleEvidenceTrailTest} and
 * {@code CoachingCycleDiscardConfirmTest}; this class only proves the stages join
 * up in one journey. It is not an emulator, device, TalkBack or capture check.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachingCycleEndToEndTest {

    private static final String PROBLEM = "We lose the ball in midfield and the press never arrives.";
    private static final String REFLECTION = "Next time I will check the midfield line before the press jumps.";
    private static final String SCENARIO = "The opponent switches to a back three and plays around our first press.";
    private static final String ADAPTATION = "I would screen the central pass, force play wide and press on the touchline trap.";

    /** A fresh activity over the same saved data: the interruption/resume boundary. */
    private static MainActivity relaunch() {
        MainActivity loaded = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(loaded);
        return loaded;
    }

    private static JSONArray matchEvents() throws Exception {
        return new JSONArray()
                .put(new JSONObject().put("minute", 12).put("type", "Loss").put("outcome", "Turnover").put("zone", "Middle third"))
                .put(new JSONObject().put("minute", 31).put("type", "Press").put("outcome", "Regain").put("zone", "Middle third"))
                .put(new JSONObject().put("minute", 68).put("type", "Shot").put("outcome", "Off target").put("zone", "Final third"));
    }

    /** Drives one full cycle to completion and returns the relaunched activity holding it. */
    private static MainActivity completeOneCycle() throws Exception {
        MainActivity a = HubSmokeSupport.boot();

        // Match evidence -> tactical board.
        a.analyse.startWorkflow(matchEvents(), PROBLEM);
        assertEquals("board", a.analyse.workflowNextPage(a.analyse.activeWorkflow()));
        a.showPage("board");
        assertTrue("board stage must show the match evidence it starts from",
                HubSmokeSupport.hasText(a.body, "Match evidence · 3 logged events"));
        a.analyse.saveWorkflowStage("board", new JSONObject()
                .put("snapshot", new JSONObject().put("scenario", "mid-block"))
                .put("rationale", "Screen the central pass and force the ball wide before pressing."));

        // Interruption: relaunch mid-cycle and resume at the exact next stage,
        // with the problem and the saved board response still carried forward.
        MainActivity b = relaunch();
        assertNotNull("the active cycle survives a relaunch", b.analyse.activeWorkflow());
        assertEquals(PROBLEM, b.analyse.activeWorkflow().optString("problem"));
        assertEquals("session", b.analyse.workflowNextPage(b.analyse.activeWorkflow()));
        b.showPage("session");
        assertTrue("resumed session stage must show the saved board response",
                HubSmokeSupport.hasText(b.body, "Board response · Screen the central pass"));

        // Session plan -> Game Model principle.
        b.analyse.saveWorkflowStage("session", new JSONObject()
                .put("title", "Press after loss")
                .put("objective", "Regain within five seconds")
                .put("setup", "40x30")
                .put("blocks", new JSONArray().put(new JSONObject().put("name", "5v4 rondo").put("minutes", 12)))
                .put("rationale", "The rondo rehearses the first pass after the regain under pressure."));
        assertEquals("model", b.analyse.workflowNextPage(b.analyse.activeWorkflow()));
        b.showPage("model");
        assertTrue("Game Model stage must show the saved session plan",
                HubSmokeSupport.hasText(b.body, "Session plan · Press after loss · 1 block"));
        b.analyse.saveWorkflowStage("gameModel", new JSONObject()
                .put("phase", "Defending").put("phaseId", "defence")
                .put("principle", "On loss, the nearest three press the ball carrier and the rest screen forward passes."));
        assertEquals("growth", b.analyse.workflowNextPage(b.analyse.activeWorkflow()));

        // Reflection completes and archives the cycle; no active cycle remains.
        b.showPage("growth");
        assertTrue("reflection must show the board response",
                HubSmokeSupport.hasText(b.body, "Board response · Screen the central pass"));
        assertTrue("reflection must show the session plan",
                HubSmokeSupport.hasText(b.body, "Session plan · Press after loss"));
        assertTrue("reflection must show the saved Game Model principle",
                HubSmokeSupport.hasText(b.body, "Game Model · Defending"));
        b.profile.completeWorkflowCycle(b.analyse.activeWorkflow(), REFLECTION);
        assertNull(b.analyse.activeWorkflow());
        return b;
    }

    private static JSONObject onlyCompletedCycle(MainActivity a) throws Exception {
        JSONArray history = a.store.getArray("workflow.cycles");
        assertEquals(1, history.length());
        JSONObject saved = history.getJSONObject(0);
        assertEquals("completed", saved.optString("status"));
        assertEquals(PROBLEM, saved.optString("problem"));
        assertEquals(REFLECTION, saved.optString("reflection"));
        JSONObject stages = saved.getJSONObject("stages");
        assertTrue(stages.has("match"));
        assertTrue(stages.has("board"));
        assertTrue(stages.has("session"));
        assertTrue(stages.has("gameModel"));
        return saved;
    }

    @Test
    public void fullJourneySurvivesInterruptionAndFailedCoachKAssessment() throws Exception {
        MainActivity a = completeOneCycle();
        JSONObject saved = onlyCompletedCycle(a);
        assertNull("no assessment is invented before Coach K runs", saved.optJSONObject("assessment"));

        // The evidence Coach K would be asked to judge is the journey's own artifacts.
        JSONObject evidence = a.profile.workflowAssessmentEvidence(saved, SCENARIO, ADAPTATION);
        assertEquals(PROBLEM, evidence.optString("problem"));
        assertEquals(3, evidence.getJSONObject("match").optInt("eventCount"));
        assertTrue(evidence.getJSONObject("board").optString("rationale").contains("Screen the central pass"));
        assertEquals("Press after loss", evidence.getJSONObject("session").optString("title"));
        assertEquals("Defending", evidence.getJSONObject("gameModel").optString("phase"));
        assertEquals(REFLECTION, evidence.optString("reflection"));
        assertEquals(SCENARIO, evidence.optString("transferSituation"));
        assertEquals(ADAPTATION, evidence.optString("transferResponse"));

        // Coach K assessment fails deterministically: no endpoint configured.
        a.store.put("coach.endpoint", "");
        TextView status = new TextView(a);
        Button assess = new Button(a);
        assess.setEnabled(false);
        a.profile.assessWorkflowCycle(saved, SCENARIO, ADAPTATION, status, assess);
        awaitAssessmentFailure(status);

        assertTrue("failure is reported to the coach: " + status.getText(),
                status.getText().toString().startsWith("Coach K assessment failed:"));
        assertTrue("assess action is usable again after the failure", assess.isEnabled());

        // The failure neither undoes completion nor fabricates an assessment.
        JSONObject after = onlyCompletedCycle(a);
        assertNull(after.optJSONObject("assessment"));
        assertNull(a.analyse.activeWorkflow());

        // The cycle is repeatable: a new one can start from fresh match evidence.
        a.analyse.startWorkflow(matchEvents(), "Our rest defence is split by the first forward pass.");
        assertNotNull(a.analyse.activeWorkflow());
        assertEquals("board", a.analyse.workflowNextPage(a.analyse.activeWorkflow()));
    }

    @Test
    public void tooShortTransferResponseFailsBeforeCoachKAndKeepsTheCompletedCycle() throws Exception {
        MainActivity a = completeOneCycle();
        JSONObject saved = onlyCompletedCycle(a);

        TextView status = new TextView(a);
        Button assess = new Button(a);
        assess.setEnabled(false);
        a.profile.assessWorkflowCycle(saved, "Back three.", "Press harder.", status, assess);

        assertEquals("Add a changed-condition scenario and a specific adaptation (at least 20 characters each).",
                status.getText().toString());
        assertTrue(assess.isEnabled());
        assertNull(onlyCompletedCycle(a).optJSONObject("assessment"));
    }

    /** The assessment runs on the worker thread and reports back on the main looper. */
    private static void awaitAssessmentFailure(TextView status) throws Exception {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper();
            if (status.getText().toString().startsWith("Coach K assessment failed:")) return;
            Thread.sleep(25);
        }
        fail("Coach K assessment failure was not reported within 10s; status was: " + status.getText());
    }
}
