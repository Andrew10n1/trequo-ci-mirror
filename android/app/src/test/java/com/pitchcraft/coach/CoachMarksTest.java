package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Lane E (3 Dec 2026). Plain JVM: CoachMarks pure helpers. Written, not run (no toolchain here). */
public class CoachMarksTest {
    @Test
    public void pressWordsReadAsPress() {
        assertEquals(CoachMarks.MoveKind.PRESS, CoachMarks.optionKindFor("Step out and press the full-back"));
        assertEquals(CoachMarks.MoveKind.PRESS, CoachMarks.optionKindFor("Trigger the press on the back pass"));
        assertEquals(CoachMarks.MoveKind.PRESS, CoachMarks.optionKindFor("Close down the receiver"));
    }

    @Test
    public void holdDropSwitchDelayReadFromTheirWords() {
        assertEquals(CoachMarks.MoveKind.HOLD, CoachMarks.optionKindFor("Hold the shape and stay compact"));
        assertEquals(CoachMarks.MoveKind.DROP, CoachMarks.optionKindFor("Drop off and protect the space behind"));
        assertEquals(CoachMarks.MoveKind.SWITCH, CoachMarks.optionKindFor("Switch play with a diagonal ball"));
        assertEquals(CoachMarks.MoveKind.DELAY, CoachMarks.optionKindFor("Delay and jockey the carrier"));
    }

    @Test
    public void unknownOptionFallsBackToOtherNeverGuesses() {
        assertEquals(CoachMarks.MoveKind.OTHER, CoachMarks.optionKindFor("Do something clever"));
        assertEquals(CoachMarks.MoveKind.OTHER, CoachMarks.optionKindFor(null));
        assertEquals(CoachMarks.MoveKind.OTHER, CoachMarks.optionKindFor(""));
    }

    @Test
    public void verdictStringsMapToTheirMarks() {
        assertEquals(CoachMarks.VerdictMark.GOLD_DISC, CoachMarks.verdictMarkFor("strong"));
        assertEquals(CoachMarks.VerdictMark.HALF_DISC, CoachMarks.verdictMarkFor("defensible"));
        assertEquals(CoachMarks.VerdictMark.CROSS, CoachMarks.verdictMarkFor("risky"));
        assertEquals(CoachMarks.VerdictMark.CROSS, CoachMarks.verdictMarkFor(null));
    }
}
