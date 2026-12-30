package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * InterestStore (engine lane): follow-a-theme store expanding to the
 * lesson/scenario ids the planner's interest weight consumes.
 * Robolectric because the store is org.json.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class InterestStoreTest {

    private static JSONArray tracks() throws Exception {
        JSONArray tracks = new JSONArray();
        JSONObject pressing = new JSONObject().put("name", "Pressing");
        pressing.put("lessons", new JSONArray()
                .put(new JSONObject().put("id", "l1"))
                .put(new JSONObject().put("id", "l2")));
        tracks.put(pressing);
        JSONObject buildup = new JSONObject().put("name", "Build-up");
        buildup.put("lessons", new JSONArray().put(new JSONObject().put("id", "l3")));
        tracks.put(buildup);
        return tracks;
    }

    private static JSONArray scenarios() throws Exception {
        return new JSONArray()
                .put(new JSONObject().put("id", "s-press").put("theme", "Pressing"))
                .put(new JSONObject().put("id", "s-build").put("theme", "Build-up"));
    }

    @Test public void followingNothingInventsNoInterestIds() throws Exception {
        MapStore store = new MapStore();
        assertTrue(InterestStore.followedThemes(store).isEmpty());
        assertTrue(InterestStore.interestIds(store, tracks(), scenarios()).isEmpty());
    }

    @Test public void followedThemeExpandsToLessonAndScenarioIds() throws Exception {
        MapStore store = new MapStore();
        assertTrue(InterestStore.toggleTheme(store, "Pressing"));
        assertTrue(InterestStore.follows(store, "pressing"));
        Set<String> ids = InterestStore.interestIds(store, tracks(), scenarios());
        assertEquals(3, ids.size());
        assertTrue(ids.contains("l1"));
        assertTrue(ids.contains("l2"));
        assertTrue(ids.contains("s-press"));
        assertFalse(ids.contains("l3"));
        // Toggling again unfollows.
        assertFalse(InterestStore.toggleTheme(store, "Pressing"));
        assertTrue(InterestStore.interestIds(store, tracks(), scenarios()).isEmpty());
    }

    @Test public void malformedStoreReadsAsFollowingNothing() {
        MapStore store = new MapStore();
        store.put(InterestStore.KEY, "not json");
        assertTrue(InterestStore.followedThemes(store).isEmpty());
    }

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();

        @Override public String get(String key, String fallback) {
            String value = values.get(key);
            return value == null ? fallback : value;
        }

        @Override public void put(String key, String value) {
            values.put(key, value);
        }
    }
}
