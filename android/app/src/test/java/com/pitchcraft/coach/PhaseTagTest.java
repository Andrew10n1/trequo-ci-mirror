package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Phase tags use only stored patterns/events; "Unknown" is an honest bucket. */
public class PhaseTagTest {

    private static StatsBombStore.Event event(String type, double x, String pattern) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.x = x;
        e.playPattern = pattern;
        return e;
    }

    @Test public void providerPatternWins() {
        assertEquals(PhaseTag.Phase.SET_PIECE, PhaseTag.tag(event("Pass", 20, "Corner Kick")));
        assertEquals(PhaseTag.Phase.BUILD_UP, PhaseTag.tag(event("Pass", 20, "From Back / Build Up")));
    }

    @Test public void eventOrderHeuristicIsLabelled() {
        assertEquals(PhaseTag.Phase.BUILD_UP, PhaseTag.tag(event("Ball Recovery", 30, "")));
        assertEquals(PhaseTag.Phase.ATTACK, PhaseTag.tag(event("Pass", 95, "")));
        assertEquals(PhaseTag.Phase.DEFEND, PhaseTag.tag(event("Pressure", 60, "")));
        assertEquals("Unknown", PhaseTag.label(PhaseTag.tag(event("Carry", 40, ""))));
    }

    @Test public void nullEventIsUnknown() {
        assertEquals(PhaseTag.Phase.UNKNOWN, PhaseTag.tag(null));
    }
}
