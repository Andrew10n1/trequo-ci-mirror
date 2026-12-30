package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * StatsBomb facts for the feedback loop: extra-time and shootout events land in the
 * right half bucket (J12). Not run here: no Android SDK in this environment, so these
 * are written, not executed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyDataCheckTest {

    private static StatsBombStore.Event event(String id, int period, String team) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.id = id;
        e.period = period;
        e.minute = 1;
        e.type = "Pass";
        e.team = team;
        e.x = 60.0;
        e.y = 40.0;
        return e;
    }

    private static int half(JSONObject facts, String half, String side) {
        return facts.optJSONObject("half").optJSONObject(half).optInt(side);
    }

    @Test
    public void firstAndSecondHalfEventsSplitAsBefore() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(event("e1", 1, "France"));
        events.add(event("e2", 1, "Croatia"));
        events.add(event("e3", 2, "France"));
        JSONObject facts = new StatsBombDataCheck().factsFor(events, "France");
        assertEquals(3, facts.optInt("n"));
        assertEquals(1, half(facts, "1", "us"));
        assertEquals(1, half(facts, "1", "them"));
        assertEquals(1, half(facts, "2", "us"));
        assertEquals(0, half(facts, "2", "them"));
    }

    @Test
    public void extraTimeCountsWithTheSecondHalfAndPenaltiesInNeitherHalf() {
        // J12: periods 3/4 (extra time) used to be tallied into the FIRST half, and
        // period 5 (penalties) too. Extra time now counts with the second half;
        // penalties count in the totals but in neither half.
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(event("e1", 1, "France"));   // first half, us
        events.add(event("e2", 2, "France"));   // second half, us
        events.add(event("e3", 3, "France"));   // first extra-time period, us
        events.add(event("e4", 4, "Croatia"));  // second extra-time period, them
        events.add(event("e5", 5, "France"));   // penalties, us — neither half
        events.add(event("e6", 5, "Croatia"));  // penalties, them — neither half
        JSONObject facts = new StatsBombDataCheck().factsFor(events, "France");
        assertEquals(6, facts.optInt("n")); // every event still counts in the totals
        // Four France passes (e1, e2, e3, e5 — penalties count in the tallies, only
        // the half split excludes them) and two Croatia passes (e4, e6).
        assertEquals(4, facts.optJSONObject("us").optInt("pass"));
        assertEquals(2, facts.optJSONObject("them").optInt("pass"));
        assertEquals(6, facts.optJSONArray("ids").length());
        assertEquals(1, half(facts, "1", "us"));
        assertEquals(0, half(facts, "1", "them"));
        assertEquals(2, half(facts, "2", "us"));   // period 2 + period 3
        assertEquals(1, half(facts, "2", "them")); // period 4
    }

    @Test
    public void nullAndEmptyEventListsGiveEmptyFacts() {
        JSONObject facts = new StatsBombDataCheck().factsFor(null, "France");
        assertEquals(0, facts.optInt("n"));
        assertEquals(0, half(facts, "1", "us"));
        assertEquals(0, half(facts, "2", "them"));
        assertFalse(facts.optBoolean("enough"));
        assertEquals(0, new StatsBombDataCheck().factsFor(new ArrayList<StatsBombStore.Event>(), "France").optInt("n"));
    }
}
