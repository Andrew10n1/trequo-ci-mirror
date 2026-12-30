package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Tactical-storytelling vocabulary (12 Dec 2026): curved runs, phase windows,
 * trigger pulses, arrows and cover shadows. Pure geometry in
 * {@link SceneVocabulary}; the runner + sdk follow the scene-test pattern
 * because the parsing touches org.json (JSONException is checked in android.jar).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SceneVocabularyTest {
    private static final float DELTA = 0.001f;

    // ---- Curved runs ----

    @Test public void curveZeroIsExactlyTheOldLinearPath() throws Exception {
        JSONArray path = new JSONArray("[[0,0],[10,10],[20,0],[30,10]]");
        for (float phase : new float[]{0f, 0.2f, 0.5f, 0.83f, 1f}) {
            assertArrayEquals(AnimatedSceneView.interpolatePath(path, phase),
                    SceneVocabulary.interpolate(path, phase, 0f), DELTA);
        }
    }

    @Test public void curveStillVisitsEveryWaypointAtItsKeyframe() throws Exception {
        JSONArray path = new JSONArray("[[0,0],[10,10],[20,0],[30,10]]");
        assertArrayEquals(new float[]{0f, 0f}, SceneVocabulary.interpolate(path, 0f, 1f), DELTA);
        assertArrayEquals(new float[]{10f, 10f}, SceneVocabulary.interpolate(path, 1f / 3f, 1f), 0.01f);
        assertArrayEquals(new float[]{20f, 0f}, SceneVocabulary.interpolate(path, 2f / 3f, 1f), 0.01f);
        assertArrayEquals(new float[]{30f, 10f}, SceneVocabulary.interpolate(path, 1f, 1f), DELTA);
    }

    @Test public void curveBendsBetweenWaypointsAndAmountBlends() throws Exception {
        JSONArray path = new JSONArray("[[0,30],[20,30],[40,10],[60,10]]");
        float[] linear = SceneVocabulary.interpolate(path, 0.4f, 0f);
        float[] half = SceneVocabulary.interpolate(path, 0.4f, 0.5f);
        float[] full = SceneVocabulary.interpolate(path, 0.4f, 1f);
        // Mid-segment of the turn: the curve leaves the straight line, half as far at 0.5.
        assertTrue("curve must leave the straight line", Math.abs(full[1] - linear[1]) > 0.5f);
        assertEquals((linear[1] + full[1]) / 2f, half[1], 0.01f);
    }

    @Test public void twoPointAndDegeneratePathsIgnoreCurve() throws Exception {
        JSONArray two = new JSONArray("[[0,0],[10,0]]");
        assertArrayEquals(new float[]{5f, 0f}, SceneVocabulary.interpolate(two, 0.5f, 1f), DELTA);
        assertArrayEquals(new float[]{50f, 30f}, SceneVocabulary.interpolate(new JSONArray(), 0.5f, 1f), DELTA);
        assertArrayEquals(new float[]{7f, 9f},
                SceneVocabulary.interpolate(new JSONArray("[[7,9]]"), 0.5f, 1f), DELTA);
    }

    @Test public void curveFieldParsingIsJsonNullSafe() throws Exception {
        assertEquals(1f, SceneVocabulary.curveAmount(new JSONObject("{\"curve\":true}")), DELTA);
        assertEquals(0f, SceneVocabulary.curveAmount(new JSONObject("{\"curve\":false}")), DELTA);
        assertEquals(0.6f, SceneVocabulary.curveAmount(new JSONObject("{\"curve\":0.6}")), DELTA);
        assertEquals(1f, SceneVocabulary.curveAmount(new JSONObject("{\"curve\":7}")), DELTA);
        assertEquals(0f, SceneVocabulary.curveAmount(new JSONObject("{\"curve\":null}")), DELTA);
        assertEquals(0f, SceneVocabulary.curveAmount(new JSONObject("{}")), DELTA);
        assertEquals(0f, SceneVocabulary.curveAmount(null), DELTA);
    }

    // ---- Phase windows ----

    @Test public void phaseAlphaFadesInAndOutAndHolds() {
        float[] window = {0.4f, 0.8f};
        assertEquals(0f, SceneVocabulary.phaseAlpha(window, 0.2f, false), DELTA);
        assertEquals(0f, SceneVocabulary.phaseAlpha(window, 0.95f, false), DELTA);
        assertEquals(1f, SceneVocabulary.phaseAlpha(window, 0.6f, false), DELTA);
        float fadingIn = SceneVocabulary.phaseAlpha(window, 0.43f, false);
        assertTrue(fadingIn > 0f && fadingIn < 1f);
        float fadingOut = SceneVocabulary.phaseAlpha(window, 0.77f, false);
        assertTrue(fadingOut > 0f && fadingOut < 1f);
    }

    @Test public void phaseWindowTouchingAnEdgeDoesNotFadeThere() {
        assertEquals(1f, SceneVocabulary.phaseAlpha(new float[]{0f, 0.5f}, 0f, false), DELTA);
        assertEquals(1f, SceneVocabulary.phaseAlpha(new float[]{0.5f, 1f}, 1f, false), DELTA);
    }

    @Test public void noWindowOrReducedMotionIsAlwaysFullyVisible() {
        assertEquals(1f, SceneVocabulary.phaseAlpha(null, 0.3f, false), DELTA);
        // Reduced motion: the static frame shows every beat, even outside its window.
        assertEquals(1f, SceneVocabulary.phaseAlpha(new float[]{0.4f, 0.6f}, 1f, true), DELTA);
        assertEquals(1f, SceneVocabulary.phaseAlpha(new float[]{0.4f, 0.6f}, 0f, true), DELTA);
    }

    @Test public void windowParsingClampsSwapsAndRejectsMalformed() throws Exception {
        assertArrayEquals(new float[]{0.2f, 0.9f},
                SceneVocabulary.windowOf(new JSONObject("{\"phase\":[0.2,0.9]}"), "phase"), DELTA);
        assertArrayEquals(new float[]{0.2f, 0.9f},
                SceneVocabulary.windowOf(new JSONObject("{\"phase\":[0.9,0.2]}"), "phase"), DELTA);
        assertArrayEquals(new float[]{0f, 1f},
                SceneVocabulary.windowOf(new JSONObject("{\"pulse\":[-1,2]}"), "pulse"), DELTA);
        assertNull(SceneVocabulary.windowOf(new JSONObject("{\"phase\":null}"), "phase"));
        assertNull(SceneVocabulary.windowOf(new JSONObject("{\"phase\":[0.5]}"), "phase"));
        assertNull(SceneVocabulary.windowOf(new JSONObject("{\"phase\":[null,0.5]}"), "phase"));
        assertNull(SceneVocabulary.windowOf(new JSONObject("{}"), "phase"));
    }

    // ---- Arrows ----

    @Test public void arrowDrawsInAcrossItsWindow() {
        float[] window = {0.2f, 0.6f};
        assertEquals(0f, SceneVocabulary.drawFraction(window, 0.1f, false), DELTA);
        assertEquals(1f, SceneVocabulary.drawFraction(window, 0.9f, false), DELTA);
        float mid = SceneVocabulary.drawFraction(window, 0.4f, false);
        assertTrue(mid > 0.3f && mid < 0.7f);
        assertEquals(1f, SceneVocabulary.drawFraction(null, 0f, false), DELTA);
        assertEquals(1f, SceneVocabulary.drawFraction(window, 0f, true), DELTA);
    }

    @Test public void arrowHeadGeometry() {
        float[] head = SceneVocabulary.arrowHead(new float[]{0, 30}, new float[]{20, 30}, 1f, 3f);
        assertNotNull(head);
        assertEquals(20f, head[0], DELTA);
        assertEquals(30f, head[1], DELTA);
        // Head corners sit behind the tip, symmetric around the shaft.
        assertTrue(head[2] < 20f && head[4] < 20f);
        assertEquals(30f, (head[3] + head[5]) / 2f, 0.01f);
        // Half drawn: tip halfway, head never past the target.
        float[] half = SceneVocabulary.arrowHead(new float[]{0, 30}, new float[]{20, 30}, 0.5f, 3f);
        assertEquals(10f, half[0], DELTA);
        // Barely started: shaft only, no head yet.
        float[] stub = SceneVocabulary.arrowHead(new float[]{0, 30}, new float[]{20, 30}, 0.05f, 3f);
        assertEquals(stub[0], stub[2], DELTA);
        assertNull(SceneVocabulary.arrowHead(new float[]{5, 5}, new float[]{5, 5}, 1f, 3f));
        assertNull(SceneVocabulary.arrowHead(null, new float[]{5, 5}, 1f, 3f));
    }

    // ---- Cover shadow ----

    @Test public void shadowSectorAimsAtTargetAndCoversIt() {
        float[] sector = SceneVocabulary.shadowSector(new float[]{60, 30}, new float[]{75, 30}, Double.NaN, 0f, 36f);
        assertNotNull(sector);
        assertEquals(60f, sector[0], DELTA);
        // Default length reaches past the target (15 away) so the receiver is inside.
        assertTrue(sector[6] > 75f);
        assertEquals(30f, sector[7], 0.01f);
        // Edges symmetric around the aim line.
        assertEquals(30f, (sector[3] + sector[5]) / 2f, 0.01f);
        assertTrue(sector[3] < 30f && sector[5] > 30f);
    }

    @Test public void shadowSectorByAngleAndExplicitLength() {
        // Angle 90 = straight down on screen.
        float[] sector = SceneVocabulary.shadowSector(new float[]{50, 10}, null, 90.0, 20f, 40f);
        assertNotNull(sector);
        assertEquals(50f, sector[6], 0.01f);
        assertEquals(30f, sector[7], 0.01f);
        assertNull(SceneVocabulary.shadowSector(new float[]{50, 10}, null, Double.NaN, 20f, 40f));
        assertNull(SceneVocabulary.shadowSector(new float[]{50, 10}, new float[]{50, 10}, Double.NaN, 0f, 40f));
        assertNull(SceneVocabulary.shadowSector(null, new float[]{50, 10}, Double.NaN, 0f, 40f));
    }

    // ---- Pulse ----

    @Test public void pulseExpandsAndFadesInsideItsWindowOnly() {
        float[] window = {0.3f, 0.5f};
        assertNull(SceneVocabulary.pulse(window, 0.2f, false));
        assertNull(SceneVocabulary.pulse(window, 0.6f, false));
        float[] start = SceneVocabulary.pulse(window, 0.3f, false);
        float[] end = SceneVocabulary.pulse(window, 0.5f, false);
        assertNotNull(start);
        assertNotNull(end);
        assertTrue(end[0] > start[0]);
        assertTrue(end[1] < start[1]);
        assertNull(SceneVocabulary.pulse(window, 0.4f, true));
        assertNull(SceneVocabulary.pulse(null, 0.4f, false));
    }

    // ---- Derived movement cues (27 Dec 2026) ----

    @Test public void netMoveMeasuresStartToEndOnly() throws Exception {
        assertEquals(10f, SceneVocabulary.netMove(new JSONArray("[[10,30],[40,30],[20,30]]")), DELTA);
        assertEquals(0f, SceneVocabulary.netMove(new JSONArray("[[10,30]]")), DELTA);
        assertEquals(0f, SceneVocabulary.netMove(null), DELTA);
        assertTrue(SceneVocabulary.netMove(new JSONArray("[[10,30],[13,30]]"))
                < SceneVocabulary.CUE_MIN_MOVE);
    }

    @Test public void ghostAndDestinationAlphasBehave() {
        assertEquals(0f, SceneVocabulary.ghostAlpha(0f, false), DELTA);
        assertTrue(SceneVocabulary.ghostAlpha(0.5f, false) > 0.8f);
        assertTrue(SceneVocabulary.ghostAlpha(1f, true) > 0.8f);
        assertEquals(0f, SceneVocabulary.destinationAlpha(0.5f, false), DELTA);
        assertEquals(1f, SceneVocabulary.destinationAlpha(1f, false), DELTA);
        assertEquals(1f, SceneVocabulary.destinationAlpha(0f, true), DELTA);
    }

    @Test public void withAlphaScalesOnlyTheAlphaChannel() {
        assertEquals(0x80FFB03D, SceneVocabulary.withAlpha(0xFFFFB03D, 0.5f));
        assertEquals(0x00FFB03D, SceneVocabulary.withAlpha(0xFFFFB03D, 0f));
        assertEquals(0xFFFFB03D, SceneVocabulary.withAlpha(0xFFFFB03D, 2f));
    }
}
