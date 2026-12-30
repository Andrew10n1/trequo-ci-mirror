package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.os.Bundle;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Commit-before-reveal: no peek, reversible selection, rapid/cancel, restore. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "port")
public class CommitRevealControllerTest {

    @Test public void noRevealBeforeCommit() {
        CommitRevealController c = new CommitRevealController("m1");
        final boolean[] supplied = {false};
        assertNull(c.beginReveal(id -> { supplied[0] = true; return "answer"; }));
        assertFalse("supplier must not run pre-commit", supplied[0]);
        assertNull(c.payloadIfRevealed());
        assertFalse(c.confirm()); // nothing selected
    }

    @Test public void reversibleSelectionThenLockedCommit() {
        CommitRevealController c = new CommitRevealController("m1");
        assertTrue(c.select("wide"));
        assertTrue(c.select("inside")); // reversible before confirm
        assertTrue(c.confirm());
        assertFalse(c.confirm()); // rapid double-confirm commits once
        assertFalse(c.select("wide")); // locked after commit
        assertEquals("inside", c.committedChoiceId());
        assertEquals("verdict:inside", c.beginReveal(id -> "verdict:" + id));
        assertEquals(CommitRevealController.Phase.REVEALING, c.phase());
    }

    @Test public void cancelSettlesHonestlyNeverUncommits() {
        CommitRevealController pre = new CommitRevealController("m1");
        pre.select("wide");
        assertEquals(CommitRevealController.Phase.CHOOSING, pre.cancelTransition());
        assertEquals("wide", pre.selectedChoiceId());

        CommitRevealController post = new CommitRevealController("m1");
        post.select("wide"); post.confirm();
        post.beginReveal(id -> "v");
        post.setRevealFraction(0.4f);
        assertTrue(post.onBack()); // Back mid-reveal settles, consumed
        assertEquals(CommitRevealController.Phase.REVEALED, post.phase());
        assertEquals(1f, post.revealFraction(), 0.001f);
        assertTrue(post.progressRecorded());
        assertFalse(post.onBack()); // settled: navigation Back applies
    }

    @Test public void restoreCarriesPhaseAndChoiceNeverPayload() {
        CommitRevealController c = new CommitRevealController("m1");
        c.select("inside"); c.confirm(); c.beginReveal(id -> "secret");
        Bundle b = new Bundle();
        c.saveTo(b); // mid-reveal snapshot
        CommitRevealController r = CommitRevealController.restore(b, "m1");
        assertEquals(CommitRevealController.Phase.REVEALED, r.phase());
        assertEquals("inside", r.committedChoiceId());
        assertNull("payload re-supplied on render, never serialised", r.payloadIfRevealed());
        assertEquals("secret", r.beginReveal(id -> "secret"));

        CommitRevealController wrong = CommitRevealController.restore(b, "other");
        assertEquals(CommitRevealController.Phase.CHOOSING, wrong.phase());
    }
}
