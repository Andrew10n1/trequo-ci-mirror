package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.os.Bundle;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Redesign slice 1: board/draft/choice survive Bundle round-trip (rotation, process death). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BoardStateRestoreTest {
    @Test public void bundleRoundTripEquality() {
        BoardState original = BoardState.insideRun("draft-1").withChoice(ScenePitchView.LANE_INSIDE);
        BoardState restored = BoardState.fromBundle(original.toBundle());
        assertEquals(original, restored);
        assertEquals(7, restored.player(7).number);
        assertNotNull(restored.player(8));
        assertEquals("draft-1", restored.draftId);
    }

    @Test public void insideRunLandmarksAndNoPreCommit() {
        BoardState b = BoardState.insideRun(null);
        assertNotNull(b.player(7));
        assertNotNull(b.player(8));
        assertNull("no answer committed before learner choice", b.choiceLaneId);
    }

    @Test public void withPlayerDoesNotMutateOriginal() {
        BoardState b = BoardState.insideRun(null);
        BoardState moved = b.withPlayer(7, 0.80f, 0.85f);
        assertEquals(0.72f, b.player(7).x, 0.001f);
        assertEquals(0.80f, moved.player(7).x, 0.001f);
    }

    @Test public void nullAndEmptyBundlesRestoreToNull() {
        assertNull(BoardState.fromBundle(null));
        assertNull(BoardState.fromBundle(new Bundle()));
    }
}
