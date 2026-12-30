package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Redesign slice 1: reveal/transfer absent from hierarchy before commit, all tiers. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonCommitGateTest {
    @Test public void revealGoneUntilCommit() {
        Context ctx = RuntimeEnvironment.getApplication();
        for (String tier : new String[]{"T1", "T2", "T3", "T4"}) {
            LessonVisualHost host = new LessonVisualHost(ctx);
            View reveal = new View(ctx);
            reveal.setContentDescription("answer");
            host.bind("l4-1", tier, new View(ctx), new View(ctx), reveal, new View(ctx));
            assertFalse(tier, host.revealVisible());
            host.showAttention();
            assertFalse(tier, host.revealVisible());
            host.showCommit();
            assertFalse(tier, host.revealVisible());
            assertFalse("transfer blocked before commit", host.showTransfer());
            assertTrue(host.commit());
            assertTrue(tier, host.revealVisible());
            assertTrue(host.showTransfer());
            assertEquals(LessonVisualHost.Beat.TRANSFER, host.beat());
            assertTrue(host.backBeat()); // -> REVEAL
            assertTrue(host.backBeat()); // -> COMMIT, choice stays locked
            assertFalse(host.revealVisible());
            assertTrue(host.committed());
        }
    }
}
