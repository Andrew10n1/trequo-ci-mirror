package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Smoke test for the Tactical Board: opens it from Create, checks controls, taps phase, tool and edit buttons and asserts the
 * board state and labels change. Does not simulate touch drawing and makes no claim about pixels. Authored, not run.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeTacticalBoardTest {
    private static MainActivity openBoard() {
        MainActivity a = HubSmokeSupport.boot();
        // F-05 solved: "board" is a retired alias redirecting to
        // boardpro, the one board. Opened from Create so the
        // back-origin link still says Create.
        a.showPage("create");
        a.showPage("board");
        assertEquals("boardpro", a.page);
        return a;
    }

    private static PitchBoardView board(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof PitchBoardView) return (PitchBoardView) v;
        throw new AssertionError("No PitchBoardView on the board page");
    }

    private static void press(MainActivity a, String label) {
        View b = HubSmokeSupport.textButton(a.body, label);
        if (b == null) b = HubSmokeSupport.descButton(a.body, label);
        HubSmokeSupport.nonNull("button " + label, b).performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
    }

    @Test public void opensWithBoardTitleAndControls() {
        MainActivity a = openBoard();
        assertTrue(HubSmokeSupport.hasText(a.body, "Board \u00b7 1/1"));
        // PitchBoardView starts with the "player" tool (label "Us"); the status line names it in plain words.
        assertTrue(HubSmokeSupport.hasText(a.body, "Us  \u00b7  tap a marker"));
        for (String l : new String[]{"Undo", "Redo", "Number", "Delete", "Us", "Them", "Ball", "Erase",
                "Export board as PDF"}) {
            HubSmokeSupport.nonNull(l, HubSmokeSupport.textButton(a.body, l));
        }
        HubSmokeSupport.nonNull("Add phase", HubSmokeSupport.descButton(a.body, "Add phase"));
        HubSmokeSupport.nonNull("Share board as image",
                HubSmokeSupport.descButton(a.body, "Share the board as an image"));
        assertEquals("player", board(a).tool());
        press(a, "Select");
        assertEquals("move", board(a).tool());
        assertTrue(HubSmokeSupport.hasText(a.body, "Select  \u00b7  tap a marker"));
    }

    @Test public void toolButtonsChangeBoardToolAndStatusLabel() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        press(a, "Them");
        assertEquals("them", b.tool());
        assertTrue(HubSmokeSupport.hasText(a.body, "Them  \u00b7  tap a marker"));
        press(a, "Movement tools");
        press(a, "Pass");
        assertEquals("pass", b.tool());
        assertTrue(HubSmokeSupport.hasText(a.body, "Pass  \u00b7  tap a marker"));
        press(a, "Erase");
        assertEquals("erase", b.tool());
    }

    @Test public void addPhaseThenDeletePhaseChangesPhaseCount() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        int before = b.phaseCount();
        press(a, "Add phase");
        assertEquals(before + 1, b.phaseCount());
        assertEquals(before, b.activePhase());
        assertTrue(HubSmokeSupport.hasText(a.body, "Phase " + (before + 1) + " of " + (before + 1)));
        press(a, "Delete this phase");
        // Destructive replace asks first (audit F-02).
        assertEquals(before + 1, b.phaseCount());
        HubSmokeSupport.tapSheet("Delete");
        assertEquals(before, b.phaseCount());
    }

    @Test public void phaseArrowsMoveBetweenPhases() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        press(a, "Add phase");
        int start = b.activePhase();
        press(a, "Previous phase");
        assertEquals(Math.max(0, start - 1), b.activePhase());
        press(a, "Next phase");
        assertEquals(start, b.activePhase());
    }

    @Test public void undoRevertsAddPhaseAndRedoReapplies() {
        MainActivity a = openBoard();
        PitchBoardView b = board(a);
        int before = b.phaseCount();
        press(a, "Add phase");
        assertTrue(b.canUndo());
        press(a, "Undo");
        assertEquals(before, b.phaseCount());
        assertTrue(b.canRedo());
        press(a, "Redo");
        assertEquals(before + 1, b.phaseCount());
    }

    @Test public void backButtonReturnsToTheTabTheVisitStartedFromAndBoardSurvivesClearBoard() {
        MainActivity a = openBoard(); // opened from Create, so the back link says Create (see BoardBackOriginTest for the Analyse entry)
        // Template board is non-blank: clear asks first (audit F-02).
        press(a, "Clear board");
        HubSmokeSupport.tapSheet("Clear board");
        assertEquals("boardpro", a.page);
        press(a, "Back to Create");
        assertEquals("create", a.page);
    }
}
