package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** P6 honesty (counts/figures/sync/destructive) + P5-P7 motion model. */
public class ProfileUtilityMotionTest {

    @Test public void zeroShownAsZeroMissingFigureHasNoNumber() {
        assertEquals("Notes: 0. Write your first note.",
                ProfileUtilityModel.countLine("Notes", 0,
                        "Write your first note."));
        assertEquals("Notes: 3.", ProfileUtilityModel.countLine("Notes", 3, ""));
        assertEquals("Rating: Unavailable.",
                ProfileUtilityModel.figureLine("Rating", null, ""));
        assertEquals("Rating: Unavailable.",
                ProfileUtilityModel.figureLine("Rating", Double.NaN, ""));
        assertEquals("Distance: 8 km.",
                ProfileUtilityModel.figureLine("Distance", 8.0, "km"));
    }

    @Test public void syncNeverFakesSuccessOrTimestamp() {
        ProfileUtilityModel.SyncStatus never = ProfileUtilityModel.deriveSync(
                true, false, false, false, 0, "");
        assertEquals(ProfileUtilityModel.SyncPhase.NEVER_SYNCED, never.phase);
        assertTrue(never.line().contains("Never synced"));

        ProfileUtilityModel.SyncStatus queued = ProfileUtilityModel.deriveSync(
                false, false, true, false, 123L, "");
        assertEquals(ProfileUtilityModel.SyncPhase.QUEUED_OFFLINE, queued.phase);
        assertTrue(queued.line().contains("Local data is safe"));

        ProfileUtilityModel.SyncStatus conflict = ProfileUtilityModel.deriveSync(
                true, false, true, true, 123L, "");
        assertEquals(ProfileUtilityModel.SyncPhase.CONFLICT, conflict.phase);
        assertTrue(conflict.line().contains("nothing"));

        ProfileUtilityModel.SyncStatus failed = ProfileUtilityModel.deriveSync(
                true, false, true, false, 123L, "server unreachable");
        assertEquals(ProfileUtilityModel.SyncPhase.FAILED, failed.phase);
        assertTrue(failed.line().contains("Local data is safe"));
    }

    @Test public void destructiveConfirmIdempotentWithUndo() {
        ProfileUtilityModel.DestructiveGate g =
                new ProfileUtilityModel.DestructiveGate(
                        "Delete this note? This cannot be undone.");
        assertTrue(g.confirmPrompt().contains("Delete this note"));
        assertFalse(g.undo()); // nothing to undo yet
        assertTrue(g.confirm());
        assertFalse(g.confirm()); // recorded once
        assertTrue(g.isConfirmed());
        assertTrue(g.undo());
        assertFalse(g.isConfirmed());
        assertTrue(g.isUndone());
    }

    @Test public void motionTokensUtilityCapAndAnchoredChrome() {
        assertEquals(250, RouteP5P7Motion.tokenMs(
                RouteP5P7Motion.Kind.ANSWER_STAGGER));
        assertEquals(900, RouteP5P7Motion.tokenMs(
                RouteP5P7Motion.Kind.MICRO_REVEAL));
        assertEquals(1000, RouteP5P7Motion.tokenMs(
                RouteP5P7Motion.Kind.COVER_EXPAND));
        assertEquals(600, RouteP5P7Motion.utilityFeedbackMs());
        assertFalse(RouteP5P7Motion.allowedOnUtility(
                RouteP5P7Motion.Kind.COVER_EXPAND));
        assertEquals(0f, RouteP5P7Motion.anchoredChromeOffsetPx(0.5f), 0.001f);
        assertEquals(250, RouteP5P7Motion.typeCadenceEffectiveMs()); // token itself
    }

    @Test public void expandExactBoundsSteppedAndTransition() {
        float[] from = {10f, 20f, 110f, 120f};
        float[] to = {0f, 0f, 400f, 800f};
        float[] at0 = RouteP5P7Motion.expandBounds(from, to, 0f);
        float[] at1 = RouteP5P7Motion.expandBounds(from, to, 1f);
        for (int i = 0; i < 4; i++) {
            assertEquals(from[i], at0[i], 0.001f);
            assertEquals(to[i], at1[i], 0.001f);
        }
        assertEquals(0L, RouteP5P7Motion.steppedSeekMs(5_000L, -10_000L, 60_000L));
        assertEquals(60_000L,
                RouteP5P7Motion.steppedSeekMs(55_000L, 10_000L, 60_000L));
        assertEquals(2, RouteP5P7Motion.steppedIndex(2, 1, 3));
        assertEquals(0, RouteP5P7Motion.steppedIndex(0, -1, 3));

        RouteP5P7Motion.Transition t = new RouteP5P7Motion.Transition(
                RouteP5P7Motion.Kind.MICRO_REVEAL, true, 0f);
        assertTrue(t.start(1f));
        assertFalse(t.start(0f)); // rapid advance ignored
        t.tick(450L);
        assertEquals(0.5f, t.fraction(), 0.001f);
        assertEquals(450L, t.remainingMs());
        assertTrue(t.reverse());
        t.tick(450L);
        assertTrue(t.isSettled());
        assertEquals(0f, t.fraction(), 0.001f);

        RouteP5P7Motion.Transition off = new RouteP5P7Motion.Transition(
                RouteP5P7Motion.Kind.ANSWER_STAGGER, false, 0f);
        assertTrue(off.start(1f));
        assertTrue(off.isSettled()); // animation-off: immediate end state
        assertEquals(1f, RouteP5P7Motion.microRevealFraction(0L, false), 0.001f);
        assertEquals(1f, RouteP5P7Motion.blockClipFraction(3, 0L, false), 0.001f);
    }
}
