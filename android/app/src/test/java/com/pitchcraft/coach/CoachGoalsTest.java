package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Written for the profile lane. Not run: testing was paused when this was authored. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachGoalsTest {
    @Test
    public void addsTrimsAndCapsOpenGoals() {
        List<CoachGoals.Goal> g = new ArrayList<>();
        g = CoachGoals.add(g, "  Ask   better questions  ", 1L);
        assertEquals("Ask better questions", g.get(0).text);
        g = CoachGoals.add(g, "ask better questions", 2L);
        assertEquals(1, g.size());
        g = CoachGoals.add(g, "B", 3L);
        g = CoachGoals.add(g, "C", 4L);
        g = CoachGoals.add(g, "D", 5L);
        assertEquals(3, g.size());
        assertEquals(3, CoachGoals.openCount(g));
    }

    @Test
    public void doneGoalsFreeASlotAndReopenRespectsCap() {
        List<CoachGoals.Goal> g = new ArrayList<>();
        g = CoachGoals.add(g, "A", 1L);
        g = CoachGoals.add(g, "B", 2L);
        g = CoachGoals.add(g, "C", 3L);
        g = CoachGoals.toggleDone(g, 0);
        assertEquals(2, CoachGoals.openCount(g));
        g = CoachGoals.add(g, "D", 4L);
        assertEquals(3, CoachGoals.openCount(g));
        g = CoachGoals.toggleDone(g, 0);
        assertTrue(g.get(0).done);
    }

    @Test
    public void roundTripAndBadInput() {
        List<CoachGoals.Goal> g = CoachGoals.add(new ArrayList<>(), "Goal one", 9L);
        List<CoachGoals.Goal> back = CoachGoals.read(CoachGoals.write(g));
        assertEquals(1, back.size());
        assertEquals(9L, back.get(0).at);
        assertTrue(CoachGoals.read("not json").isEmpty());
        assertTrue(CoachGoals.read("").isEmpty());
        assertEquals(0, CoachGoals.remove(back, 0).size());
        assertEquals(1, CoachGoals.remove(back, 5).size());
    }

    @Test
    public void textIsClippedTo120() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) sb.append('x');
        assertTrue(CoachGoals.clean(sb.toString()).length() <= CoachGoals.MAX_CHARS);
    }
}
