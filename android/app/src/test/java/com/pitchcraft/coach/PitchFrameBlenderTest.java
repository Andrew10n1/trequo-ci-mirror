package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Frame blending extracted from PitchBoardView (audit item 6, 10 Dec 2026): players match by
 * type, team and label across phases, arrows and zones only blend when their types agree.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PitchFrameBlenderTest {

    @Test public void lerpEndpointsAndMidpoint() {
        assertEquals(10.0, PitchFrameBlender.lerp(10, 20, 0f), 0.001);
        assertEquals(20.0, PitchFrameBlender.lerp(10, 20, 1f), 0.001);
        assertEquals(15.0, PitchFrameBlender.lerp(10, 20, 0.5f), 0.001);
    }

    @Test public void emptyPhaseHasEmptyArrays() throws Exception {
        JSONObject phase = PitchFrameBlender.emptyPhase();
        assertEquals("Phase 1", phase.optString("name"));
        assertEquals(0, phase.optJSONArray("objects").length());
        assertEquals(0, phase.optJSONArray("arrows").length());
        assertEquals(0, phase.optJSONArray("zones").length());
    }

    @Test public void pointCreatesPair() throws Exception {
        JSONArray p = PitchFrameBlender.point(12.5, 30.0);
        assertEquals(2, p.length());
        assertEquals(12.5, p.optDouble(0), 0.001);
        assertEquals(30.0, p.optDouble(1), 0.001);
    }

    @Test public void crossfadeObjectsLerpsMatchedPlayer() throws Exception {
        JSONArray base = new JSONArray("[{\"type\":\"player\",\"team\":\"us\",\"label\":\"7\",\"x\":10,\"y\":20}]");
        JSONArray other = new JSONArray("[{\"type\":\"player\",\"team\":\"us\",\"label\":\"7\",\"x\":20,\"y\":40}]");
        JSONArray out = PitchFrameBlender.crossfadeObjects(base, other, 0.5f);
        assertEquals(1, out.length());
        assertEquals(15.0, out.getJSONObject(0).optDouble("x"), 0.001);
        assertEquals(30.0, out.getJSONObject(0).optDouble("y"), 0.001);
    }

    @Test public void crossfadeObjectsMatchesByLabelNotOrder() throws Exception {
        JSONArray base = new JSONArray("["
                + "{\"type\":\"player\",\"team\":\"us\",\"label\":\"7\",\"x\":10,\"y\":10},"
                + "{\"type\":\"player\",\"team\":\"us\",\"label\":\"9\",\"x\":50,\"y\":50}]");
        JSONArray other = new JSONArray("["
                + "{\"type\":\"player\",\"team\":\"us\",\"label\":\"9\",\"x\":60,\"y\":60},"
                + "{\"type\":\"player\",\"team\":\"us\",\"label\":\"7\",\"x\":20,\"y\":20}]");
        JSONArray out = PitchFrameBlender.crossfadeObjects(base, other, 0.5f);
        assertEquals(15.0, out.getJSONObject(0).optDouble("x"), 0.001);
        assertEquals(55.0, out.getJSONObject(1).optDouble("x"), 0.001);
    }

    @Test public void crossfadeObjectsFadesUnmatchedPlayerAndHandlesNulls() throws Exception {
        JSONArray base = new JSONArray("[{\"type\":\"player\",\"team\":\"us\",\"label\":\"7\",\"x\":10,\"y\":20}]");
        JSONArray out = PitchFrameBlender.crossfadeObjects(base, null, 0.5f);
        assertEquals(1, out.length());
        assertEquals(10.0, out.getJSONObject(0).optDouble("x"), 0.001);
        assertEquals(0.5, out.getJSONObject(0).optDouble("alpha"), 0.001);
        JSONArray entering = PitchFrameBlender.crossfadeObjects(null, base, 0.5f);
        assertEquals(1, entering.length());
        assertEquals(0.5, entering.getJSONObject(0).optDouble("alpha"), 0.001);
        assertEquals(0, PitchFrameBlender.crossfadeObjects(null, null, 0.5f).length());
    }

    @Test public void crossfadeArrowsTravelsOnlyWhenTypesMatch() throws Exception {
        JSONArray base = new JSONArray("[{\"type\":\"pass\",\"from\":[0,0],\"to\":[10,10]}]");
        JSONArray same = new JSONArray("[{\"type\":\"pass\",\"from\":[10,0],\"to\":[20,10]}]");
        JSONArray out = PitchFrameBlender.crossfadeArrows(base, same, 0.5f);
        assertEquals(5.0, out.getJSONObject(0).getJSONArray("from").optDouble(0), 0.001);
        assertEquals(15.0, out.getJSONObject(0).getJSONArray("to").optDouble(0), 0.001);
        JSONArray otherType = new JSONArray("[{\"type\":\"run\",\"from\":[10,0],\"to\":[20,10]}]");
        JSONArray kept = PitchFrameBlender.crossfadeArrows(base, otherType, 0.5f);
        assertEquals("unmatched arrows crossfade, not swap", 2, kept.length());
        assertEquals(0.0, kept.getJSONObject(0).getJSONArray("from").optDouble(0), 0.001);
        assertEquals(10.0, kept.getJSONObject(0).getJSONArray("to").optDouble(0), 0.001);
        assertEquals(0.5, kept.getJSONObject(0).optDouble("alpha"), 0.001);
        assertEquals(0.5, kept.getJSONObject(1).optDouble("alpha"), 0.001);
        assertEquals(1, PitchFrameBlender.crossfadeArrows(null, same, 0.5f).length());
    }

    @Test public void crossfadeZonesTravelsOnlyWhenTypesMatch() throws Exception {
        JSONArray base = new JSONArray("[{\"type\":\"zone\",\"x1\":0,\"y1\":0,\"x2\":10,\"y2\":10}]");
        JSONArray same = new JSONArray("[{\"type\":\"zone\",\"x1\":10,\"y1\":10,\"x2\":20,\"y2\":20}]");
        JSONArray out = PitchFrameBlender.crossfadeZones(base, same, 0.5f);
        assertEquals(5.0, out.getJSONObject(0).optDouble("x1"), 0.001);
        assertEquals(15.0, out.getJSONObject(0).optDouble("x2"), 0.001);
        JSONArray otherType = new JSONArray("[{\"type\":\"danger\",\"x1\":10,\"y1\":10,\"x2\":20,\"y2\":20}]");
        JSONArray kept = PitchFrameBlender.crossfadeZones(base, otherType, 0.5f);
        assertEquals("unmatched zones crossfade, not swap", 2, kept.length());
        assertEquals(0.0, kept.getJSONObject(0).optDouble("x1"), 0.001);
        assertEquals(0.5, kept.getJSONObject(0).optDouble("alpha"), 0.001);
        assertEquals(0.5, kept.getJSONObject(1).optDouble("alpha"), 0.001);
        assertEquals(1, PitchFrameBlender.crossfadeZones(null, same, 0.5f).length());
    }

    @Test public void crossfadeKeepsFromOrderAndDoesNotMutateFrom() throws Exception {
        JSONArray base = new JSONArray("[{\"type\":\"player\",\"team\":\"us\",\"label\":\"7\",\"x\":10,\"y\":20}]");
        JSONArray other = new JSONArray("[{\"type\":\"player\",\"team\":\"us\",\"label\":\"7\",\"x\":20,\"y\":40}]");
        PitchFrameBlender.crossfadeObjects(base, other, 0.5f);
        assertEquals(10.0, base.getJSONObject(0).optDouble("x"), 0.001);
        assertTrue("stored phase never carries alpha",
                !base.getJSONObject(0).has("alpha"));
        assertTrue(PitchFrameBlender.crossfadeObjects(base, other, 0f).getJSONObject(0).optDouble("x") == 10.0);
    }
}
