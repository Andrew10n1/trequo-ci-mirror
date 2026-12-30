package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Regression coverage for waypoint timing in all animated football scenes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnimatedSceneViewPathTest {
    private static final float DELTA = 0.001f;

    @Test public void twoPointPathUsesTheFullAnimationInterval() throws Exception {
        JSONArray path = new JSONArray("[[51,30],[8,29]]");

        assertArrayEquals(new float[]{51f, 30f}, AnimatedSceneView.interpolatePath(path, 0f), DELTA);
        assertArrayEquals(new float[]{38.1f, 29.7f}, AnimatedSceneView.interpolatePath(path, 0.30f), DELTA);
        assertArrayEquals(new float[]{29.5f, 29.5f}, AnimatedSceneView.interpolatePath(path, 0.50f), DELTA);
        assertArrayEquals(new float[]{8f, 29f}, AnimatedSceneView.interpolatePath(path, 1f), DELTA);
    }

    @Test public void testEightBallNoLongerCoversTheOpposingKeepersNumberAtThirtyPercent() throws Exception {
        JSONArray ballPath = new JSONArray("[[51,30],[8,29]]");
        float[] ball = AnimatedSceneView.interpolatePath(ballPath, 0.30f);
        float dx = ball[0] - 27f;
        float dy = ball[1] - 30f;
        float centreDistance = (float) Math.sqrt(dx * dx + dy * dy);

        // The keeper marker is centred at (27,30). The old interpolation put the ball at (25.2,29.4), about 1.9 units away.
        assertTrue("Ball must remain clear of the keeper number at 30%", centreDistance > 10f);
    }

    @Test public void multiPointPathVisitsWaypointsInOrderAndFinishesAtTheLastPoint() throws Exception {
        JSONArray path = new JSONArray("[[0,0],[10,10],[20,0]]");

        assertArrayEquals(new float[]{0f, 0f}, AnimatedSceneView.interpolatePath(path, 0f), DELTA);
        assertArrayEquals(new float[]{10f, 10f}, AnimatedSceneView.interpolatePath(path, 0.5f), DELTA);
        assertArrayEquals(new float[]{15f, 5f}, AnimatedSceneView.interpolatePath(path, 0.75f), DELTA);
        assertArrayEquals(new float[]{20f, 0f}, AnimatedSceneView.interpolatePath(path, 1f), DELTA);
    }

    @Test public void progressIsClampedAndEmptyPathsAreSafe() throws Exception {
        JSONArray path = new JSONArray("[[2,3],[4,5]]");

        assertArrayEquals(new float[]{2f, 3f}, AnimatedSceneView.interpolatePath(path, -1f), DELTA);
        assertArrayEquals(new float[]{4f, 5f}, AnimatedSceneView.interpolatePath(path, 2f), DELTA);
        assertArrayEquals(new float[]{50f, 30f}, AnimatedSceneView.interpolatePath(new JSONArray(), 0.5f), DELTA);
    }
}
