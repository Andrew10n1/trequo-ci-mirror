package com.pitchcraft.coach.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TaggerSessionTest {

    private static final MatchRef MATCH = new MatchRef(
            "caf-manual", "CAF Confederation Cup", "2025/26", "2026-12-09", "Zamalek", "Al Masry");

    @Test
    public void tapRecordsAtCurrentTimecodeAndStaysInTimeOrder() {
        TaggerSession s = new TaggerSession(MATCH);
        s.setSeconds(300);
        s.tap("press", 0.5, 0.5, "");
        s.setSeconds(12);
        s.tap("shot", 0.9, 0.4, "");

        assertEquals(2, s.size());
        assertEquals(12, s.snapshot().get(0).seconds(), 0.0);
        assertEquals("press", s.snapshot().get(1).kind());
    }

    @Test
    public void nudgeMovesTimecodeAndNeverGoesNegative() {
        TaggerSession s = new TaggerSession(MATCH);
        s.nudge(5);
        assertEquals(5, s.seconds(), 0.0);
        s.nudge(-10);
        assertEquals(0, s.seconds(), 0.0);
    }

    @Test
    public void unknownKindIsRefused() {
        TaggerSession s = new TaggerSession(MATCH);
        assertThrows(IllegalArgumentException.class, () -> s.tap("xg", 0.5, 0.5, ""));
    }

    @Test
    public void undoRemovesLastTap() {
        TaggerSession s = new TaggerSession(MATCH);
        s.tap("press", 0.5, 0.5, "");
        s.tap("turnover", 0.5, 0.5, "");
        assertTrue(s.undo());
        assertEquals(1, s.size());
        assertEquals("press", s.snapshot().get(0).kind());
    }

    @Test
    public void undoWithNothingToUndoReturnsFalse() {
        assertFalse(new TaggerSession(MATCH).undo());
    }

    @Test
    public void editNoteChangesOnlyTheNote() {
        TaggerSession s = new TaggerSession(MATCH);
        s.setSeconds(40);
        s.tap("press", 0.3, 0.6, "first");
        s.editNote(0, "second");

        assertEquals("second", s.snapshot().get(0).note());
        assertEquals(40, s.snapshot().get(0).seconds(), 0.0);
        assertEquals(0.3, s.snapshot().get(0).x(), 0.0);
    }

    @Test
    public void everyTagIsUserOrigin() {
        TaggerSession s = new TaggerSession(MATCH);
        s.tap("press", 0.5, 0.5, "");
        assertEquals(Tag.Origin.USER, s.snapshot().get(0).origin());
    }

    @Test
    public void restoreLoadsSavedTagsAndClearsUndo() {
        TaggerSession s = new TaggerSession(MATCH);
        s.tap("press", 0.5, 0.5, "");
        s.restore(java.util.List.of(new Tag(MATCH.key(), 9, "shot", 0.8, 0.4, "", Tag.Origin.USER)));

        assertEquals(1, s.size());
        assertEquals(9, s.snapshot().get(0).seconds(), 0.0);
        assertFalse(s.undo());
    }

    @Test
    public void restoreRefusesTagsFromAnotherMatch() {
        TaggerSession s = new TaggerSession(MATCH);
        MatchRef other = new MatchRef("caf-manual", "CAF Confederation Cup", "2025/26", "2026-12-02",
                "Zamalek", "Other");
        assertThrows(IllegalArgumentException.class,
                () -> s.restore(java.util.List.of(new Tag(other.key(), 1, "press", 0.5, 0.5, "", Tag.Origin.USER))));
    }

    @Test
    public void editOutOfRangeIsRefused() {
        TaggerSession s = new TaggerSession(MATCH);
        assertThrows(IndexOutOfBoundsException.class, () -> s.editNote(0, "x"));
    }
}
