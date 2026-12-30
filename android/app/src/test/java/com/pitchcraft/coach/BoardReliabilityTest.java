package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Paint;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Regression tests for four board defects found by reading PitchBoardView (Tactical Board reliability, backlog P0.2).
 * Each test is written to FAIL on the code before the patch. Authored statically: NOT compiled and NOT run by the author,
 * so the fail-first and pass results still have to be recorded by whoever runs the suite.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BoardReliabilityTest {
    private static PitchBoardView board() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Create");
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("Tactical board hero", HubSmokeSupport.descStarting(a.body, "Tactical board.")));
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof PitchBoardView) return (PitchBoardView) v;
        throw new AssertionError("No PitchBoardView on the board page");
    }

    /** Defect 1: detaching mid-playback left the playback pose set, so the board came back locked. */
    @Test public void leavingTheScreenMidPlaybackDropsThePlaybackPose() {
        PitchBoardView b = board();
        while (b.phaseCount() < 2) b.addPhase();
        b.selectPhase(0);
        assertTrue(b.play());
        assertTrue(b.isPlaying());
        b.onDetachedFromWindow();
        assertFalse("still playing after detach", b.isPlaying());
        assertFalse("playback pose still shown after detach, board stays locked", b.isPlaybackPoseShown());
    }

    /** Defect 2: undo after loading or starting a scenario restored the drawing but kept the new scenario's name and text. */
    @Test public void undoAfterNewScenarioRestoresTheScenarioIdentity() {
        PitchBoardView b = board();
        b.setScenarioName("Press trap");
        b.setWorkflowText("problem", "We are late to the press");
        b.newScenario();
        assertEquals("Untitled", b.scenarioName());
        assertEquals("", b.workflowText("problem"));
        assertTrue(b.undo());
        assertEquals("Press trap", b.scenarioName());
        assertEquals("We are late to the press", b.workflowText("problem"));
        assertTrue(b.redo());
        assertEquals("Untitled", b.scenarioName());
        assertEquals("", b.workflowText("problem"));
    }

    @Test public void undoAfterLoadScenarioRestoresThePreviousScenarioIdentity() {
        PitchBoardView b = board();
        b.setScenarioName("Saved one");
        b.setWorkflowText("objective", "Win the ball high");
        int saved = b.saveScenario();
        b.newScenario();
        b.setScenarioName("Other");
        assertTrue(b.loadScenario(saved));
        assertEquals("Saved one", b.scenarioName());
        assertTrue(b.undo());
        assertEquals("Other", b.scenarioName());
        assertEquals("", b.workflowText("objective"));
    }

    /** Typing in the workflow must still not be reverted by an ordinary drawing undo. */
    @Test public void drawingUndoKeepsWorkflowText() {
        PitchBoardView b = board();
        b.addPhase();
        b.setWorkflowText("setup", "4-3-3");
        assertTrue(b.undo());
        assertEquals("4-3-3", b.workflowText("setup"));
    }

    /** Defect 3: a long scenario plus phase name was clipped in the exported caption. */
    @Test public void captionIsShortenedToFit() {
        Paint p = new Paint();
        p.setTextSize(20f);
        String longText = "A scenario name that is forty chars long  \u00b7  A phase name of thirty-two chars (3/4)";
        float max = p.measureText(longText) / 2f;
        String fitted = PitchBoardView.fitCaption(longText, p, max);
        assertTrue(fitted.endsWith("\u2026"));
        assertTrue("caption still wider than the image", p.measureText(fitted) <= max);
        assertEquals("short text unchanged", "Short", PitchBoardView.fitCaption("Short", p, max * 10f));
    }
}
