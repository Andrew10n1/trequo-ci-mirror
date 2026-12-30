package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/**
 * Data-depth freeze selection (Lane C): the question a re-render shows is
 * deterministic — the first freeze of the type on the match not yet attempted —
 * so the learner is never quietly handed a different question, and repeats only
 * start once every freeze has been attempted. Robolectric because the store is
 * org.json-backed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DataDepthViewTest {

    private static KeyValueStore memoryStore() {
        Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String value = map.get(key);
                return value == null ? fallback : value;
            }
            @Override public void put(String key, String value) {
                map.put(key, value);
            }
        };
    }

    private static StatsBombStore.Match matchWithShots() {
        StatsBombStore.Match match = new StatsBombStore.Match();
        match.id = 8658;
        match.homeTeam = "France";
        match.awayTeam = "Croatia";
        String[] types = {"Pass", "Shot", "Pass", "Shot", "Carry", "Shot"};
        String[] teams = {"France", "Croatia", "Croatia", "France", "France", "Croatia"};
        for (int i = 0; i < types.length; i++) {
            StatsBombStore.Event event = new StatsBombStore.Event();
            event.type = types[i];
            event.team = teams[i];
            event.minute = i * 10;
            event.player = "Player " + i;
            match.events.add(event);
        }
        return match;
    }

    @Test public void firstUnattemptedFreezeIsOfferedDeterministically() {
        PredictionCheckStore store = new PredictionCheckStore(memoryStore());
        StatsBombStore.Match match = matchWithShots();
        int first = DataDepthView.nextFreeze(
                store, match, PredictionCheck.Type.NEXT_SHOT_TEAM, false);
        assertEquals(0, first);
        // Same state, same question: a re-render must not swap the freeze.
        assertEquals(first, DataDepthView.nextFreeze(
                store, match, PredictionCheck.Type.NEXT_SHOT_TEAM, false));
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, first, match.id,
                "Croatia", "Croatia", 1L));
        assertEquals(1, DataDepthView.nextFreeze(
                store, match, PredictionCheck.Type.NEXT_SHOT_TEAM, false));
    }

    @Test public void attemptsOnAnotherMatchOrTypeDoNotSkipFreezes() {
        PredictionCheckStore store = new PredictionCheckStore(memoryStore());
        StatsBombStore.Match match = matchWithShots();
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 0, 9999,
                "France", "France", 1L));
        assertTrue(store.record(PredictionCheck.Type.NEXT_GOAL_TEAM, 0, match.id,
                "France", "France", 2L));
        assertEquals(0, DataDepthView.nextFreeze(
                store, match, PredictionCheck.Type.NEXT_SHOT_TEAM, false));
    }

    @Test public void noFreezesMeansNoQuestion() {
        PredictionCheckStore store = new PredictionCheckStore(memoryStore());
        StatsBombStore.Match empty = new StatsBombStore.Match();
        assertEquals(-1, DataDepthView.nextFreeze(
                store, empty, PredictionCheck.Type.NEXT_SHOT_TEAM, false));
        // Next-event is uncheckable on a trimmed sample: no freeze is offered.
        assertEquals(-1, DataDepthView.nextFreeze(
                store, matchWithShots(), PredictionCheck.Type.NEXT_EVENT_TYPE, false));
    }
}
