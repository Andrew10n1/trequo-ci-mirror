package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.provider.Settings;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Reduce motion (animator scale 0): the lesson scene shows its final frame and does not run. JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReducedMotionSceneTest {
    private static JSONObject scene() throws Exception {
        return new JSONObject("{\"cap\":\"c\",\"anim\":{\"duration\":5,\"entities\":[]}}");
    }

    @Test public void normalMotionStartsAtZeroAndRuns() throws Exception {
        android.app.Activity a = Robolectric.buildActivity(android.app.Activity.class).create().get();
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        AnimatedSceneView v = new AnimatedSceneView(a);
        v.setScene(scene());
        assertTrue(v.isRunningForTest());
        assertEquals(0f, v.progressForTest(), 0.001f);
    }

    @Test public void systemZeroScaleIsIgnoredAndTheSceneStillPlaysFromTheStart() throws Exception {
        // Owner decision, 16 Dec 2026: reduced motion is ignored.
        android.app.Activity a = Robolectric.buildActivity(android.app.Activity.class).create().get();
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 0f);
        AnimatedSceneView v = new AnimatedSceneView(a);
        v.setScene(scene());
        assertEquals(0f, v.progressForTest(), 0.001f);
    }
}
