package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Qatar mask / Planets camera model: tokens, exact bounds, rapid/cancel, stepped. */
public class CreateBoardMotionTest {

    private static void assertBounds(float[] expected, float[] actual) {
        assertEquals(expected.length, actual.length);
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], actual[i], 0f);
    }

    @Test public void tokensComeFromMotionTokensOnly() {
        assertEquals(MotionTokens.HERO_SWAP_MS,
                CreateBoardMotion.tokenMs(CreateBoardMotion.Kind.HERO_SWAP));
        assertEquals(MotionTokens.CAMERA_TO_BOARD_MS,
                CreateBoardMotion.tokenMs(CreateBoardMotion.Kind.CAMERA_TO_BOARD));
        assertEquals(MotionTokens.COVER_EXPAND_MS,
                CreateBoardMotion.tokenMs(CreateBoardMotion.Kind.COVER_EXPAND));
        assertEquals(MotionTokens.COVER_FOCUS_MS, CreateBoardMotion.utilityFeedbackMs());
        assertTrue("utility never gets a camera ride",
                CreateBoardMotion.utilityFeedbackMs() < MotionTokens.CAMERA_TO_BOARD_MS);
        assertEquals(0f, CreateBoardMotion.heroMaskFraction(0), 0.0001f);
        assertEquals(0.5f, CreateBoardMotion.heroMaskFraction(425), 0.0001f);
        assertEquals(1f, CreateBoardMotion.heroMaskFraction(5000), 0.0001f);
        float[] parallax = CreateBoardMotion.heroParallaxPx(100f);
        assertEquals(160f, parallax[0], 0.001f);
        assertEquals(100f, parallax[1], 0.001f);
        assertEquals(50f, parallax[2], 0.001f);
    }

    @Test public void expandSettlesOnExactBoundsBothWays() {
        float[] card = {40f, 600f, 340f, 760f};
        float[] tool = {0f, 0f, 1080f, 1920f};
        assertBounds(card, CreateBoardMotion.expandBounds(card, tool, 0f));
        assertBounds(tool, CreateBoardMotion.expandBounds(card, tool, 1f));
        float[] mid = CreateBoardMotion.expandBounds(card, tool, 0.5f);
        for (int i = 0; i < 4; i++) {
            assertTrue(mid[i] >= Math.min(card[i], tool[i]));
            assertTrue(mid[i] <= Math.max(card[i], tool[i]));
        }
        // Reverse is the same interpolation: Back restores start framing.
        assertBounds(card, CreateBoardMotion.expandBounds(tool, card, 1f));
        assertEquals(24f, CreateBoardMotion.neighbourPartPx(1, 1f, 24f), 0.001f);
        assertEquals(-24f, CreateBoardMotion.neighbourPartPx(-1, 1f, 24f), 0.001f);
        assertEquals(0f, CreateBoardMotion.neighbourPartPx(1, 0f, 24f), 0.001f);
    }

    @Test public void cameraLandmarksAndChromeSwap() {
        BoardIdentity id = BoardIdentity.of(BoardState.insideRun("draft-1"), "create");
        // Scene -> board genuinely moves landmarks; board -> boardpro must not.
        assertTrue(CreateBoardMotion.maxLandmarkDriftPx(id, 1080f, 800f, 0f, 1f) > 2f);
        assertEquals(0f, CreateBoardMotion.maxLandmarkDriftPx(id, 1080f, 800f, 1f, 1f), 0f);
        assertTrue(CreateBoardMotion.chromeSwapKeepsBoard(id, 1080f, 800f, 3f));
        // Projection is the shared AnalyseCameraModel/ScenePitchView one.
        float[] a = CreateBoardMotion.boardPoint(0.72f, 0.82f, 1080f, 800f, 0.5f);
        float[] b = AnalyseCameraModel.project(0.72f, 0.82f, 1080f, 800f, 0.5f);
        assertBounds(b, a);
        // Stepped equivalent visits scene/mid/board, clamped.
        assertEquals(0f, CreateBoardMotion.steppedCamera(0), 0f);
        assertEquals(0.5f, CreateBoardMotion.steppedCamera(1), 0f);
        assertEquals(1f, CreateBoardMotion.steppedCamera(99), 0f);
    }

    @Test public void rapidTapsIgnoredReverseAndCancelSettle() {
        CreateBoardMotion.Transition t = new CreateBoardMotion.Transition(
                CreateBoardMotion.Kind.CAMERA_TO_BOARD, true, 0f);
        assertTrue(t.start(1f));
        assertFalse("rapid advance ignored while transitioning", t.start(1f));
        assertTrue(t.tick(550)); // half of 1100ms
        assertEquals(0.5f, t.fraction(), 0.0001f);
        assertEquals(550, t.remainingMs());
        assertTrue("reverse acts from current fraction", t.reverse());
        assertEquals(0f, t.target(), 0f);
        assertEquals(550, t.remainingMs()); // proportional duration
        assertFalse(t.tick(550));
        assertTrue(t.isSettled());
        assertEquals(0f, t.fraction(), 0f);

        CreateBoardMotion.Transition c = new CreateBoardMotion.Transition(
                CreateBoardMotion.Kind.HERO_SWAP, true, 0f);
        c.start(1f);
        c.tick(800);
        assertEquals("cancel settles to nearest honest end", 1f, c.cancel(), 0f);
        assertTrue(c.isSettled());
    }

    @Test public void animationOffSettlesImmediatelySameEndState() {
        CreateBoardMotion.Transition t = new CreateBoardMotion.Transition(
                CreateBoardMotion.Kind.HERO_SWAP, false, 0f);
        assertTrue(t.start(1f));
        assertFalse(t.isRunning());
        assertEquals(1f, t.fraction(), 0f);
        assertEquals(0, t.remainingMs());
        // Rotation/background settle: end state, no replay.
        CreateBoardMotion.Transition r = new CreateBoardMotion.Transition(
                CreateBoardMotion.Kind.COVER_EXPAND, true, 0f);
        r.start(1f);
        r.tick(100);
        assertEquals(1f, r.settle(), 0f);
        assertTrue(r.isSettled());
    }
}
