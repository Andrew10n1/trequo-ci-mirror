package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Written for the profile lane. Not run: testing was paused when this was authored. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AssessmentHistoryTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    @Test
    public void newestFirstUndatedLastAndNoPrivateText() {
        MapStore store = new MapStore();
        store.put("practice.submissions.l1", "[{\"module\":\"board\",\"passed\":true,\"assessedAt\":100,"
                + "\"answer\":\"private answer\",\"artifact\":{\"x\":1},\"rubric\":{\"application\":8,\"specificity\":7,\"evidence\":7.5,\"reflection\":6}},"
                + "{\"module\":\"board\",\"passed\":false}]");
        store.put("practice.submissions.l2", "[{\"module\":\"session\",\"passed\":false,\"assessedAt\":200}]");
        List<AssessmentHistory.Entry> list = AssessmentHistory.collect(Arrays.asList("l1", "l2"), store, 10);
        assertEquals(3, list.size());
        assertEquals("l2", list.get(0).lessonId);
        assertEquals(100L, list.get(1).at);
        assertEquals(0L, list.get(2).at);
        String line = AssessmentHistory.line(list.get(1), "Pressing", "Nov 1");
        assertTrue(line.contains("(AI estimate)"));
        assertTrue(line.contains("evidence 7.5/10"));
        assertFalse(line.contains("private"));
        assertTrue(AssessmentHistory.line(list.get(2), "", "").contains("date not recorded"));
    }

    @Test
    public void limitAndBrokenRecords() {
        MapStore store = new MapStore();
        store.put("practice.submissions.l1", "not json");
        store.put("practice.submissions.l2", "[{\"assessedAt\":1},{\"assessedAt\":2},{\"assessedAt\":3}]");
        assertEquals(2, AssessmentHistory.collect(Arrays.asList("l1", "l2"), store, 2).size());
        assertTrue(AssessmentHistory.collect(Arrays.asList("l1"), store, 5).isEmpty());
        assertTrue(AssessmentHistory.collect(Arrays.asList("l2"), store, 0).isEmpty());
    }
}
