package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Draw-time ball offset planner: pure geometry, never touches scene data or path interpolation. */
public class BallOffsetTest {
    private static final float NEED = 16f;
    private static final float[] BOUNDS = {-1000f, -1000f, 1000f, 1000f};

    private static float[][] plan(float[][] ball, float[][][] markers) {
        return AnimatedSceneView.planBallOffsets(ball, markers, NEED, BOUNDS[0], BOUNDS[1], BOUNDS[2], BOUNDS[3]);
    }

    private static float[][][] still(int frames, float... xy) {
        float[][][] m = new float[frames][xy.length / 2][2];
        for (int f = 0; f < frames; f++) for (int j = 0; j < xy.length / 2; j++) { m[f][j][0] = xy[2 * j]; m[f][j][1] = xy[2 * j + 1]; }
        return m;
    }

    @Test public void farBallIsNotMoved() {
        float[][] ball = new float[10][]; for (int f = 0; f < 10; f++) ball[f] = new float[]{100f, 0f};
        for (float[] o : plan(ball, still(10, 0f, 0f))) { assertEquals(0f, o[0], 0f); assertEquals(0f, o[1], 0f); }
    }

    @Test public void ballOnCentreIsClearedAndStable() {
        float[][] ball = new float[20][]; for (int f = 0; f < 20; f++) ball[f] = new float[]{0f, 0f};
        float[][] o = plan(ball, still(20, 0f, 0f));
        for (int f = 0; f < 20; f++) {
            assertTrue(Math.hypot(o[f][0], o[f][1]) >= NEED - 1e-3);
            assertEquals(o[0][0], o[f][0], 0f); assertEquals(o[0][1], o[f][1], 0f);
        }
    }

    @Test public void passThroughMarkerCentreDoesNotJump() {
        int n = 49; float[][] ball = new float[n][];
        for (int f = 0; f < n; f++) ball[f] = new float[]{-120f + 240f * f / (n - 1), 0f};
        float[][] o = plan(ball, still(n, 0f, 0f));
        for (int f = 1; f < n; f++) assertTrue("jump at " + f, Math.hypot(o[f][0] - o[f - 1][0], o[f][1] - o[f - 1][1]) <= NEED * 1.01);
        for (int f = 0; f < n; f++) assertTrue(Math.hypot(ball[f][0] + o[f][0], ball[f][1] + o[f][1]) >= NEED * .99);
    }

    @Test public void crowdKeepsBallClearOfAllMarkers() {
        float[][] ball = new float[12][]; for (int f = 0; f < 12; f++) ball[f] = new float[]{0f, 0f};
        float[][] o = plan(ball, still(12, 0f, 0f, 14f, 0f, -14f, 0f, 0f, 14f));
        float[][] m = {{0f, 0f}, {14f, 0f}, {-14f, 0f}, {0f, 14f}};
        for (float[] q : m) assertTrue(Math.hypot(o[5][0] - q[0], o[5][1] - q[1]) >= NEED * .75);
    }

    @Test public void edgeBoundsAreRespected() {
        float[][] ball = new float[8][]; for (int f = 0; f < 8; f++) ball[f] = new float[]{2f, 2f};
        float[][] o = AnimatedSceneView.planBallOffsets(ball, still(8, 2f, 2f), NEED, 0f, 0f, 200f, 200f);
        for (float[] q : o) { assertTrue(2f + q[0] >= 0f); assertTrue(2f + q[1] >= 0f); }
    }

    @Test public void drawnBallKeepsAuthoredPositionWhenOffsetIsZeroOrOutside() {
        float[] a = AnimatedSceneView.drawnBall(-5f, 30f, 0f, 0f, 0f, 0f, 100f, 60f);
        assertEquals(-5f, a[0], 0f); assertEquals(30f, a[1], 0f);
        float[] b = AnimatedSceneView.drawnBall(-5f, 30f, 3f, 2f, 0f, 0f, 100f, 60f);
        assertEquals(-5f, b[0], 0f); assertEquals(32f, b[1], 0f);
        float[] c = AnimatedSceneView.drawnBall(99f, 30f, 5f, 0f, 0f, 0f, 100f, 60f);
        assertEquals(100f, c[0], 0f);
    }
}
