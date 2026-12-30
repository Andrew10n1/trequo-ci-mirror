package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/*
 * D-3 (6 Dec 2026): the weekly plan is a budget in minutes, one deep block plus short retrievals,
 * sized from the learner's own completed sessions. These tests pin the arithmetic and the honesty
 * of the evidence line; nothing here is a device claim.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class WeeklyPlanTest {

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

    /** A fixed instant, so "the last 14 days" is deterministic. */
    private static long noon(String isoDate) throws Exception {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(isoDate + " 12:00").getTime();
    }

    private static void days(KeyValueStore kv, long now, int... minutes) {
        JSONArray entries = new JSONArray();
        String day = DailySessionStore.dateString(now);
        for (int i = 0; i < minutes.length; i++) {
            try {
                entries.put(new JSONObject().put("date", day).put("minutesDone", minutes[i]));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            day = DailySessionStore.prevDate(day);
        }
        try {
            kv.put(DailySessionStore.STORE_KEY, new JSONObject().put("entries", entries).toString());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test public void withNoMeasuredSessionsTheBlockIsTheStatedDefault() throws Exception {
        JSONObject plan = WeeklyPlan.build(new MapKv(), 90, 3, noon("2026-12-06"));
        assertEquals(WeeklyPlan.DEFAULT_DEEP_MIN, plan.optInt("deepMinutes"));
        assertTrue("the evidence line must not claim a measurement",
                plan.optString("evidence").startsWith("No completed sessions measured yet"));
        assertTrue(plan.optBoolean("fits"));
    }

    @Test public void theBlockIsTwiceTheMeasuredMedianAndClampedToTheWorkingRange() throws Exception {
        long now = noon("2026-12-06");
        MapKv kv = new MapKv();
        days(kv, now, 10, 14, 18);
        assertEquals(14, WeeklyPlan.median(WeeklyPlan.measuredSessions(kv, now)));

        JSONObject small = WeeklyPlan.build(kv, 120, 2, now);
        assertEquals("2x a 14 min median is 28", 28, small.optInt("deepMinutes"));
        assertTrue(small.optString("evidence").contains("median 14 min"));

        days(kv, now, 4, 2, 3);
        JSONObject tiny = WeeklyPlan.build(kv, 120, 2, now);
        assertEquals("never below the minimum", WeeklyPlan.MIN_DEEP_MIN, tiny.optInt("deepMinutes"));

        days(kv, now, 40, 45, 50);
        JSONObject big = WeeklyPlan.build(kv, 200, 2, now);
        assertEquals("never above the maximum", WeeklyPlan.MAX_DEEP_MIN, big.optInt("deepMinutes"));
    }

    @Test public void aBudgetBelowTheDeepBlockIsRefusedNotTrimmed() throws Exception {
        JSONObject plan = WeeklyPlan.build(new MapKv(), 20, 4, noon("2026-12-06"));
        assertFalse(plan.optBoolean("fits"));
        assertEquals(0, plan.optInt("totalMinutes"));
        assertEquals(0, plan.optInt("shortBlocks"));
        assertTrue(plan.optString("line").contains("needs 30 minutes and you have 20"));
    }

    @Test public void theWeekNeverSpendsMoreThanTheBudgetAndShortBlocksAreCapped() throws Exception {
        int budget = 70; // 30 deep leaves 40: five 8-min slots, capped at four
        JSONObject plan = WeeklyPlan.build(new MapKv(), budget, 9, noon("2026-12-06"));
        assertEquals(4, plan.optInt("shortBlocks"));
        assertEquals(30 + 32, plan.optInt("totalMinutes"));
        assertTrue("total stays inside the stated budget", plan.optInt("totalMinutes") <= budget);
        assertTrue(plan.optString("line").contains("(9 due)"));
    }

    @Test public void noDueConceptsMeansNoFiller() throws Exception {
        JSONObject plan = WeeklyPlan.build(new MapKv(), 120, 0, noon("2026-12-06"));
        assertEquals(0, plan.optInt("shortBlocks"));
        assertEquals(30, plan.optInt("totalMinutes"));
        assertTrue(plan.optString("line").contains("nothing else"));
    }

    @Test public void medianOfAnEvenCountRoundsDownAndEmptyReadsZero() {
        List<Integer> even = Arrays.asList(10, 20, 30, 41);
        assertEquals((20 + 30) / 2, WeeklyPlan.median(even));
        assertEquals(0, WeeklyPlan.median(Arrays.asList()));
    }
}
