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

/** Learner pin/skip authority over the planner's order (DailySessionControls). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DailySessionControlsTest {

    private static DailySession.Item lesson(String id) {
        DailySession.Item item = new DailySession.Item();
        item.kind = DailySession.KIND_LESSON;
        item.lessonId = id;
        item.estMinutes = 10;
        return item;
    }

    private static DailySessionPlanner.Plan plan(String... ids) {
        DailySessionPlanner.Plan p = new DailySessionPlanner.Plan();
        for (String id : ids) {
            p.items.add(lesson(id));
            p.whyLines.add("why " + id);
        }
        return p;
    }

    private static List<String> ids(DailySessionPlanner.Plan p) {
        List<String> out = new ArrayList<>();
        for (DailySession.Item item : p.items) out.add(item.lessonId);
        return out;
    }

    @Test public void noControlsLeavePlanUnchanged() {
        DailySessionPlanner.Plan p = plan("a", "b", "c");
        DailySessionControls.apply(p, new HashMap<String, String>());
        assertEquals(Arrays.asList("a", "b", "c"), ids(p));
    }

    @Test public void pinMovesToFrontKeepingPlannerOrderAmongPins() {
        DailySessionPlanner.Plan p = plan("a", "b", "c", "d");
        Map<String, String> c = new HashMap<>();
        c.put("lesson:c", DailySessionControls.PIN);
        c.put("lesson:b", DailySessionControls.PIN);
        DailySessionControls.apply(p, c);
        assertEquals(Arrays.asList("b", "c", "a", "d"), ids(p));
    }

    @Test public void skipDropsTheItemForToday() {
        DailySessionPlanner.Plan p = plan("a", "b", "c");
        Map<String, String> c = new HashMap<>();
        c.put("lesson:b", DailySessionControls.SKIP);
        DailySessionControls.apply(p, c);
        assertEquals(Arrays.asList("a", "c"), ids(p));
    }

    @Test public void whyLinesStayWithTheirItems() {
        DailySessionPlanner.Plan p = plan("a", "b", "c");
        Map<String, String> c = new HashMap<>();
        c.put("lesson:c", DailySessionControls.PIN);
        c.put("lesson:a", DailySessionControls.SKIP);
        DailySessionControls.apply(p, c);
        assertEquals(Arrays.asList("c", "b"), ids(p));
        assertEquals(Arrays.asList("why c", "why b"), p.whyLines);
    }

    @Test public void unknownControlsAreIgnored() {
        DailySessionPlanner.Plan p = plan("a", "b");
        Map<String, String> c = new HashMap<>();
        c.put("lesson:zzz", DailySessionControls.SKIP);
        c.put("lesson:b", "bogus");
        DailySessionControls.apply(p, c);
        assertEquals(Arrays.asList("a", "b"), ids(p));
    }

    @Test public void storeRoundTripsAndClears() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        DailySessionStore store = new DailySessionStore(s);
        String day = "2026-12-16";
        assertTrue(store.setPartControl(day, "lesson:b", DailySessionControls.SKIP));
        assertTrue(store.setPartControl(day, "lesson:c", DailySessionControls.PIN));
        Map<String, String> got = store.partControls(day);
        assertEquals(DailySessionControls.SKIP, got.get("lesson:b"));
        assertEquals(DailySessionControls.PIN, got.get("lesson:c"));
        assertTrue(store.setPartControl(day, "lesson:b", ""));
        assertEquals(false, store.partControls(day).containsKey("lesson:b"));
        assertEquals(false, store.setPartControl(day, "lesson:b", "maybe"));
    }
}
