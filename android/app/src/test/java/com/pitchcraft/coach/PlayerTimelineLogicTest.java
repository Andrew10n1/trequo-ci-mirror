package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Pure timeline logic of the player (Lane C, Dec 2026). JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerTimelineLogicTest {

    private static JSONArray marks(long... times) throws Exception {
        JSONArray out = new JSONArray();
        for (long t : times) out.put(new JSONObject().put("t", t));
        return out;
    }

    @Test public void fractionMapsTimeToPosition() {
        assertEquals(0f, PlayerTimelineView.fraction(0, 1000), 0.001f);
        assertEquals(0.5f, PlayerTimelineView.fraction(500, 1000), 0.001f);
        assertEquals(1f, PlayerTimelineView.fraction(1000, 1000), 0.001f);
    }

    @Test public void nearestMarkPicksClosest() throws Exception {
        JSONArray m = marks(1000, 5000);
        assertEquals(0, PlayerTimelineView.nearestMark(m, 1200));
        assertEquals(1, PlayerTimelineView.nearestMark(m, 4800));
        assertEquals(-1, PlayerTimelineView.nearestMark(new JSONArray(), 1200));
    }

    @Test public void markAtFindsDiscNearTapAndNothingFarAway() throws Exception {
        JSONArray m = marks(5000);
        // 10s clip on a 400px line: t=5000 sits at x=200
        assertEquals(0, PlayerTimelineView.markAt(m, 200, 400, 10000, 24));
        assertEquals(0, PlayerTimelineView.markAt(m, 210, 400, 10000, 24));
        assertEquals(-1, PlayerTimelineView.markAt(m, 10, 400, 10000, 24));
    }
}
