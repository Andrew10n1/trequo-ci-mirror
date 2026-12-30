package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** UI lane B (2026-12-27) pure pins: debrief minute rows. */
public class UiRedesignBTest {
    @Test public void minutePrefixStripsForTheColumn() {
        assertEquals("rest of the line",
                MatchSimulatorDebriefView.stripMinutePrefix(
                        "12': rest of the line"));
        assertEquals("rest",
                MatchSimulatorDebriefView.stripMinutePrefix("105': rest"));
    }

    @Test public void linesWithoutPrefixPassWhole() {
        assertEquals("Not graded — no state.",
                MatchSimulatorDebriefView.stripMinutePrefix(
                        "Not graded — no state."));
        assertEquals("", MatchSimulatorDebriefView.stripMinutePrefix(null));
        assertEquals("a long sentence with ': inside it stays",
                MatchSimulatorDebriefView.stripMinutePrefix(
                        "a long sentence with ': inside it stays"));
    }
}
