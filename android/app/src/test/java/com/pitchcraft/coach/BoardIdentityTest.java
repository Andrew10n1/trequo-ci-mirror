package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/**
 * Single BoardState identity across board -> drill -> session -> Game
 * Model edit/save/reopen, plus route snapshot restore. Pure logic: the
 * string codec stands in for the store write/read at landing.
 */
public class BoardIdentityTest {

    private static BoardIdentity start() {
        return BoardIdentity.of(BoardState.insideRun("draft-1"), "create")
                .withArrowAdded(new BoardIdentity.Arrow("run", 0.62f, 0.58f, 0.80f, 0.55f))
                .withSelection(7);
    }

    @Test public void editSaveReopenIsBitIdentical() {
        BoardIdentity edited = start()
                .withPlayerMoved(8, 0.66f, 0.52f)
                .withBallMoved(0.66f, 0.52f)
                .withLinks("block-3", "my-drill-1", "moment-pressing");
        assertTrue(edited.isDirty());
        BoardIdentity saved = edited.markSaved();
        assertFalse(saved.isDirty());
        assertTrue("save is idempotent", saved == saved.markSaved());

        BoardIdentity reopened = BoardIdentity.decode(saved.encode());
        assertNotNull(reopened);
        assertEquals(saved, reopened);
        assertTrue(saved.identityDiff(reopened).isEmpty());
        assertTrue(saved.sameBoardAs(reopened));
        assertEquals("draft-1", reopened.draftId());
        assertEquals(7, reopened.selectedNumber);
        assertEquals("block-3", reopened.sessionBlockId);
        assertEquals("my-drill-1", reopened.drillId);
        assertEquals("moment-pressing", reopened.modelMomentId);
        assertEquals(1, reopened.arrows.size());
    }

    @Test public void sameIdentityAcrossSurfaces() {
        // board -> drillnew sketch -> session block -> model link -> Back:
        // only links/selection change, board content never forks.
        BoardIdentity board = start().markSaved();
        BoardIdentity drill = board.withLinks("", "my-drill-1", "");
        BoardIdentity session = drill.withLinks("block-3", "my-drill-1", "");
        BoardIdentity model = session.withLinks("block-3", "my-drill-1", "moment-1")
                .withSelection(8);
        for (BoardIdentity step : new BoardIdentity[]{drill, session, model}) {
            assertTrue(board.sameBoardAs(step));
            assertEquals("draft-1", step.draftId());
        }
        assertEquals(2, session.identityDiff(model).size());
        assertTrue(session.identityDiff(model).contains("selection"));
        assertTrue(session.identityDiff(model).contains("links"));
        // Editing on any surface dirties the one identity, visibly.
        assertTrue(model.withPlayerMoved(7, 0.70f, 0.80f).isDirty());
        assertFalse("selection alone never dirties", board.withSelection(10).isDirty());
    }

    @Test public void clearKeepsDraftAndUndoRestores() {
        BoardIdentity before = start().markSaved();
        BoardIdentity cleared = before.cleared();
        assertTrue(cleared.isEmpty());
        assertTrue(cleared.isDirty());
        assertEquals("draft-1", cleared.draftId());
        assertEquals(-1, cleared.selectedNumber);
        // Caller-retained previous identity is the undo; it round-trips too.
        assertEquals(before, BoardIdentity.decode(before.encode()));
        assertFalse(before.identityDiff(cleared).isEmpty());
    }

    @Test public void corruptInputFailsClosed() {
        assertNull(BoardIdentity.decode(null));
        assertNull(BoardIdentity.decode(""));
        assertNull(BoardIdentity.decode("v2|draft-1"));
        assertNull(BoardIdentity.decode("v1|draft-1||||0|0,0|||||"));
        String good = start().encode();
        assertNull(BoardIdentity.decode(good.replace("0.72", "NaN")));
        assertNotNull(BoardIdentity.decode(good));
    }

    @Test public void talkBackWordsAndTapPickPlace() {
        BoardIdentity id = start();
        assertEquals("#7 wide right, high",
                BoardIdentity.describePlayer(id.board.player(7)));
        assertEquals(5, id.describeBoard().size());
        // Overlapping tokens resolve by nearest centre, deterministically.
        assertEquals(7, id.pickNearest(0.72f, 0.82f, 0.10f));
        assertEquals(2, id.pickNearest(0.78f, 0.80f, 0.10f));
        assertEquals(-1, id.pickNearest(0.05f, 0.05f, 0.05f));
        BoardIdentity placed = id.placeSelectedAt(0.90f, 0.50f);
        assertEquals(0.90f, placed.board.player(7).x, 0.0001f);
        assertTrue(placed.isDirty());
        BoardIdentity noSelection = id.withSelection(-1);
        assertTrue("no selection, no place", noSelection == noSelection.placeSelectedAt(0.5f, 0.5f));
    }

    @Test public void routeSnapshotRestoresScrollSelectionDraft() {
        BoardIdentity id = start().markSaved();
        BoardRouteState state = BoardRouteState.of("session", 640, "block-3",
                "Pressing | trap\nsecond line", 8, "editor", 1f, id);
        BoardRouteState restored = BoardRouteState.decode(state.encode());
        assertEquals(state, restored);
        assertEquals(640, restored.scrollY);
        assertEquals("block-3", restored.selectionId);
        assertEquals(8, restored.cursor);
        assertEquals(id, restored.boardIdentity());
        // Clamps: impossible snapshot values can never restore.
        BoardRouteState clamped = new BoardRouteState("board", -5, "", "abc", 99, "", 2f, "");
        assertEquals(0, clamped.scrollY);
        assertEquals(3, clamped.cursor);
        assertEquals(1f, clamped.cameraFraction, 0.0001f);
        assertNull(clamped.boardIdentity());
        assertNull(BoardRouteState.decode("garbage"));
        assertNull(BoardRouteState.decode(null));
    }
}
