package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Pure-JVM checks of the Reader diagram framing maths. No Android view needed. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SceneFrameTest {
    private static JSONArray ents(String json) throws Exception { return new JSONArray(json); }

    @Test public void tightClusterGetsMinimumWindow() throws Exception {
        float[] box = SceneFrame.entityBox(ents("[{\"type\":\"player\",\"path\":[[40,30],[41,30]]},{\"type\":\"cone\",\"path\":[[43,31]]}]"));
        float[] f = SceneFrame.autoFrame(box);
        assertNotNull(f);
        assertTrue(f[2] >= SceneFrame.MIN_WINDOW_W);
        assertTrue("box centred", Math.abs(f[0] + f[2] / 2f - 41.5f) < 0.01f);
        assertTrue("frame contains the box", f[0] <= box[0] && f[0] + f[2] >= box[2] && f[1] <= box[1] && f[1] + f[3] >= box[3]);
    }

    @Test public void wideSpreadStaysOnFullPitch() throws Exception {
        float[] box = SceneFrame.entityBox(ents("[{\"type\":\"player\",\"path\":[[5,10]]},{\"type\":\"player\",\"path\":[[95,50]]}]"));
        assertNull(SceneFrame.autoFrame(box));
    }

    @Test public void emptyOrBadEntitiesGiveNoFrame() throws Exception {
        assertNull(SceneFrame.entityBox(new JSONArray()));
        assertNull(SceneFrame.entityBox(ents("[{\"type\":\"player\"},{\"type\":\"player\",\"path\":[[\"x\",\"y\"]]}]")));
        assertNull(SceneFrame.entityBox(null));
    }

    @Test public void singleEntityIsFramedWithMinimumWindow() throws Exception {
        float[] f = SceneFrame.autoFrame(SceneFrame.entityBox(ents("[{\"type\":\"player\",\"path\":[[50,30]]}]")));
        assertNotNull(f);
        assertEquals(SceneFrame.MIN_WINDOW_W, f[2], 0.001f);
    }

    @Test public void authoredFrameIsWidenedOnlyToIncludeEntities() throws Exception {
        float[] frame = {24, 26, 28, 22};
        float[] inside = SceneFrame.entityBox(ents("[{\"type\":\"player\",\"path\":[[30,30]]}]"));
        assertSame(frame, SceneFrame.union(frame, inside));
        float[] outside = SceneFrame.entityBox(ents("[{\"type\":\"player\",\"path\":[[60,30]]}]"));
        float[] w = SceneFrame.union(frame, outside);
        assertTrue(w[0] + w[2] >= 62f);
        assertEquals(frame[2] / frame[3], w[2] / w[3], 0.001f);
    }

    @Test public void zonesAndRingsCountTowardTheBox() throws Exception {
        float[] box = SceneFrame.entityBox(ents("[{\"type\":\"zone\",\"rect\":[34,22,12,12]},{\"type\":\"ring\",\"ring\":[60,30,5]}]"));
        assertEquals(34f, box[0], 0.001f);
        assertEquals(65f, box[2], 0.001f);
        assertEquals(22f, box[1], 0.001f);
    }
}
