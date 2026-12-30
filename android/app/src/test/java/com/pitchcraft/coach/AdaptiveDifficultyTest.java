package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/*
 * I-1 (6 Dec 2026): hysteresis on adaptive difficulty. A step needs a streak, one change per
 * session, and the learner's pin wins outright. First attempts only — retries prove little.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AdaptiveDifficultyTest {

    private static final class MapKv implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        @Override public String get(String key, String def) { return map.containsKey(key) ? map.get(key) : def; }
        @Override public void put(String key, String value) { map.put(key, value); }
        @Override public int getInt(String key, int def) {
            try { return map.containsKey(key) ? Integer.parseInt(map.get(key)) : def; }
            catch (NumberFormatException e) { return def; }
        }
        @Override public void putInt(String key, int value) { map.put(key, String.valueOf(value)); }
    }

    private static JSONArray attempts(String... verdicts) {
        JSONArray out = new JSONArray();
        for (String v : verdicts) {
            try {
                out.put(new JSONObject().put("verdict", v).put("first", true));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }
        return out;
    }

    @Test public void oneStrongAnswerIsNotEnoughToStepUp() {
        JSONObject r = AdaptiveDifficulty.evaluate(attempts("strong"), AdaptiveDifficulty.START_LEVEL, true);
        assertEquals(AdaptiveDifficulty.START_LEVEL, r.optInt("level"));
        assertEquals("hold", r.optString("direction"));
        assertTrue(r.optString("line").contains("1 of 3"));
    }

    @Test public void threeInARowStepUpAndTwoWeakStepDown() {
        JSONObject up = AdaptiveDifficulty.evaluate(
                attempts("strong", "strong", "strong"), AdaptiveDifficulty.START_LEVEL, true);
        assertEquals(AdaptiveDifficulty.START_LEVEL + 1, up.optInt("level"));
        assertEquals("up", up.optString("direction"));

        JSONObject down = AdaptiveDifficulty.evaluate(
                attempts("strong", "weak", "weak"), AdaptiveDifficulty.START_LEVEL, true);
        assertEquals(AdaptiveDifficulty.START_LEVEL - 1, down.optInt("level"));
        assertEquals("down", down.optString("direction"));
    }

    @Test public void theStreakBreaksOnAMixedOrDefensibleAnswer() {
        JSONObject r = AdaptiveDifficulty.evaluate(
                attempts("strong", "strong", "defensible", "strong"), AdaptiveDifficulty.START_LEVEL, true);
        assertEquals("a defensible answer resets both streaks", AdaptiveDifficulty.START_LEVEL, r.optInt("level"));
        assertEquals(1, r.optInt("strongStreak"));
    }

    @Test public void retriesDoNotCountTowardTheLadder() throws Exception {
        JSONArray list = new JSONArray();
        for (int i = 0; i < 5; i++) {
            list.put(new JSONObject().put("verdict", "strong").put("first", false));
        }
        JSONObject r = AdaptiveDifficulty.evaluate(list, AdaptiveDifficulty.START_LEVEL, true);
        assertEquals(AdaptiveDifficulty.START_LEVEL, r.optInt("level"));
        assertEquals(0, r.optInt("strongStreak"));
    }

    @Test public void theLadderStopsAtTheEnds() {
        JSONObject top = AdaptiveDifficulty.evaluate(
                attempts("strong", "strong", "strong", "strong"), AdaptiveDifficulty.MAX_LEVEL, true);
        assertEquals(AdaptiveDifficulty.MAX_LEVEL, top.optInt("level"));
        JSONObject bottom = AdaptiveDifficulty.evaluate(
                attempts("weak", "weak", "weak"), AdaptiveDifficulty.MIN_LEVEL, true);
        assertEquals(AdaptiveDifficulty.MIN_LEVEL, bottom.optInt("level"));
    }

    @Test public void onlyOneChangePerSession() {
        MapKv kv = new MapKv();
        long now = 1_700_000_000_000L;
        AdaptiveDifficulty.advance(kv, attempts("strong", "strong", "strong"), now);
        assertEquals(AdaptiveDifficulty.START_LEVEL + 1, AdaptiveDifficulty.level(kv));

        JSONObject again = AdaptiveDifficulty.advance(kv, attempts("strong", "strong", "strong"), now + 60_000);
        assertTrue("a second change inside twenty minutes waits", again.optBoolean("heldBySession"));
        assertEquals(AdaptiveDifficulty.START_LEVEL + 1, AdaptiveDifficulty.level(kv));

        AdaptiveDifficulty.advance(kv, attempts("weak", "weak", "weak"), now + AdaptiveDifficulty.SESSION_GAP_MS + 1);
        assertEquals(AdaptiveDifficulty.START_LEVEL, AdaptiveDifficulty.level(kv));
    }

    @Test public void theLearnerPinWinsAndSaysSo() {
        MapKv kv = new MapKv();
        kv.putInt(AdaptiveDifficulty.LEVEL_KEY, 2);
        AdaptiveDifficulty.setPin(kv, 4);
        assertEquals(4, AdaptiveDifficulty.level(kv));
        assertFalse(AdaptiveDifficulty.adapting(kv));

        AdaptiveDifficulty.advance(kv, attempts("strong", "strong", "strong"), 1_700_000_000_000L);
        assertEquals("a pin is not overridden by evidence", 4, AdaptiveDifficulty.level(kv));

        AdaptiveDifficulty.setPin(kv, 0);
        assertTrue(AdaptiveDifficulty.adapting(kv));
        assertEquals("clearing the pin returns to the earned level", 2, AdaptiveDifficulty.level(kv));
    }
}
