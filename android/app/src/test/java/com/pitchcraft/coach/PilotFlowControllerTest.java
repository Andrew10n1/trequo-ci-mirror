package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Redesign slice 1: Inside Run advance/back, commit gate, rapid taps, restore. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PilotFlowControllerTest {
    @Test public void fullCycleAndBackToLibrary() {
        PilotFlowController c = new PilotFlowController();
        BoardState board = BoardState.insideRun("d1");
        c.selectCover(1, 120, board);
        assertTrue(c.advance(board)); // SCENE_HOLD
        assertTrue(c.advance(board)); // PULL_WIDE
        assertTrue(c.advance(board)); // CAMERA_TO_BOARD
        assertTrue(c.advance(board)); // COMMIT
        assertFalse("reveal blocked before commit", c.advance(board));
        assertEquals(PilotFlowController.Step.COMMIT, c.step());
        BoardState committed = board.withChoice(ScenePitchView.LANE_INSIDE);
        assertTrue(c.advance(committed)); // REVEAL
        assertTrue(c.advance(committed)); // DRILL
        assertTrue(c.advance(committed)); // SAVE_REOPEN
        assertTrue(c.advance(committed)); // GAME_MODEL_LINK
        assertFalse(c.advance(committed));
        for (int i = 0; i < 8; i++) assertTrue(c.back());
        assertEquals(PilotFlowController.Step.LIBRARY, c.step());
        assertFalse("back at library falls through to navigation", c.back());
        assertEquals(1, c.coverIndex());
        assertEquals(120, c.coverScrollPx());
    }

    @Test public void rapidTapDuringTransitionIsRejectedNotQueued() {
        PilotFlowController c = new PilotFlowController();
        c.beginTransition();
        c.updateTransition(0.4f);
        assertFalse(c.advance(BoardState.insideRun(null)));
        assertEquals(0.4f, c.cancelTransition(), 0.001f);
        assertTrue(c.advance(BoardState.insideRun(null)));
    }

    @Test public void saveRestorePreservesStepBoardAndCover() {
        PilotFlowController c = new PilotFlowController();
        BoardState board = BoardState.insideRun("draft-9").withChoice(ScenePitchView.LANE_WIDE);
        c.selectCover(2, 64, board);
        c.advance(board); c.advance(board); c.advance(board); c.advance(board); c.advance(board);
        PilotFlowController restored = new PilotFlowController();
        restored.restore(c.save());
        assertEquals(PilotFlowController.Step.REVEAL, restored.step());
        assertEquals(board, restored.board());
        assertEquals(2, restored.coverIndex());
        assertEquals(64, restored.coverScrollPx());
    }
}
