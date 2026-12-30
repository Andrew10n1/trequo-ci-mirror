package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RetrievalScheduleTest {

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();

        @Override public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }

        @Override public void put(String key, String value) {
            map.put(key, value);
        }
    }

    private static RetrievalSchedule.Concept concept(String id, String lesson, String axis) {
        return new RetrievalSchedule.Concept(id, lesson, axis, "Question " + id, 0);
    }

    @Test public void rightAnswersMoveOneBoxSinceTheLastGrade() {
        MapStore store = new MapStore();
        RetrievalSchedule.Concept c = concept("l1#0", "l1", "pressing");
        long now = 1_000_000L;
        RetrievalSchedule.grade(store, c, true, now);
        assertEquals(1, RetrievalSchedule.box(store, c.id));
        assertEquals(now + RetrievalSchedule.DAY_MS, RetrievalSchedule.dueAt(store, c.id));
        RetrievalSchedule.grade(store, c, true, now);
        assertEquals(2, RetrievalSchedule.box(store, c.id));
        assertEquals(now + 3 * RetrievalSchedule.DAY_MS, RetrievalSchedule.dueAt(store, c.id));
    }

    @Test public void aWrongAnswerReturnsToBoxZeroAndComesBackAfterTheMinimumGap() {
        MapStore store = new MapStore();
        RetrievalSchedule.Concept c = concept("l1#1", "l1", "pressing");
        long now = 5_000L;
        RetrievalSchedule.grade(store, c, true, now);
        RetrievalSchedule.grade(store, c, true, now);
        RetrievalSchedule.grade(store, c, false, now);
        assertEquals(0, RetrievalSchedule.box(store, c.id));
        assertEquals(now + RetrievalSchedule.MIN_GAP_MS, RetrievalSchedule.dueAt(store, c.id));
    }

    @Test public void dueIsOldestFirstAndUnseenConceptsAreDueNow() {
        MapStore store = new MapStore();
        long now = 10 * RetrievalSchedule.DAY_MS;
        RetrievalSchedule.Concept a = concept("l1#0", "l1", "a");
        RetrievalSchedule.Concept b = concept("l2#0", "l2", "b");
        RetrievalSchedule.grade(store, a, true, now - 9 * RetrievalSchedule.DAY_MS);
        List<RetrievalSchedule.Concept> due = RetrievalSchedule.due(store, Arrays.asList(b, a), now);
        assertEquals(2, due.size());
        assertEquals("l2#0", due.get(0).id);
    }

    @Test public void interleavingReachesThreeLessonsBeforeRepeatingOne() {
        MapStore store = new MapStore();
        List<RetrievalSchedule.Concept> pool = new ArrayList<>();
        for (int lesson = 0; lesson < 5; lesson++) {
            for (int q = 0; q < 3; q++) pool.add(concept("l" + lesson + "#" + q, "l" + lesson, "pressing"));
        }
        List<RetrievalSchedule.Concept> set = RetrievalSchedule.session(store, pool, null, 6, 0);
        assertEquals(6, set.size());
        java.util.Set<String> firstThree = new java.util.HashSet<>();
        for (int i = 0; i < 3; i++) firstThree.add(set.get(i).lessonId);
        assertEquals(3, firstThree.size());
    }

    @Test public void theWeakestAxisComesFirst() {
        MapStore store = new MapStore();
        RetrievalSchedule.Concept strong = concept("s#0", "s", "possession");
        RetrievalSchedule.Concept weak = concept("w#0", "w", "rest defence");
        Map<String, Double> weights = new HashMap<>();
        weights.put("possession", 0.1);
        weights.put("rest defence", 0.9);
        List<RetrievalSchedule.Concept> set =
                RetrievalSchedule.session(store, Arrays.asList(strong, weak), weights, 2, 0);
        assertEquals("w#0", set.get(0).id);
    }

    @Test public void beforeTeachingTakesTheLeastSecureConcepts() {
        MapStore store = new MapStore();
        RetrievalSchedule.Concept secure = concept("l#0", "l", "a");
        RetrievalSchedule.Concept shaky = concept("l#1", "l", "a");
        RetrievalSchedule.grade(store, secure, true, 0);
        RetrievalSchedule.grade(store, secure, true, 0);
        List<RetrievalSchedule.Concept> asked =
                RetrievalSchedule.beforeTeaching(store, Arrays.asList(secure, shaky), 2);
        assertEquals(2, asked.size());
        assertEquals("l#1", asked.get(0).id);
        assertEquals(1, RetrievalSchedule.beforeTeaching(store, Arrays.asList(secure, shaky), 1).size());
    }

    @Test public void thePlannerLineStatesTheCountAndTheWeakAxis() {
        MapStore store = new MapStore();
        List<RetrievalSchedule.Concept> pool = Arrays.asList(
                concept("a#0", "a", "pressing"),
                concept("b#0", "b", "pressing"),
                concept("c#0", "c", "build-up"));
        Map<String, Double> weights = new HashMap<>();
        weights.put("pressing", 0.8);
        String line = RetrievalSchedule.plannerLine(store, pool, weights, 0);
        assertTrue(line.contains("3 concepts due"));
        assertTrue(line.contains("pressing (2 of 3)"));
    }
}
