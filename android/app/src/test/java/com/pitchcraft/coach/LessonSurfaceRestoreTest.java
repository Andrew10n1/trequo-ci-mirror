package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Bundle;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Save/restore: beat, gate, draft, frame and subject edits survive. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonSurfaceRestoreTest {

    private LessonSurfaceView view(Context ctx, int[] providerCalls) {
        return new LessonSurfaceView(ctx,
                LessonSurfaceGateTest.lesson("r1", LessonVisual.Tier.T3,
                        LessonVisual.Mechanic.DECISION_TREE),
                LessonSurfaceGateTest.scene(false),
                choice -> {
                    providerCalls[0]++;
                    return new LessonSurfaceModel.RevealData(
                            "SECRET-WHY", null, "SECRET-TRANSFER", null);
                },
                LessonVisual.Locale.EN, true);
    }

    @Test public void committedStateRestoresIntoReveal() {
        Context ctx = RuntimeEnvironment.getApplication();
        int[] calls = {0};
        LessonSurfaceView first = view(ctx, calls);
        first.goNext(); first.goNext();
        first.selectDraft("a");
        assertTrue(first.commitDraft());
        first.stepFrame();
        Bundle saved = first.saveToBundle();

        LessonSurfaceView restored = view(ctx, calls);
        assertTrue(restored.restoreFromBundle(saved));
        assertTrue(restored.committed());
        assertEquals("a", restored.committedChoiceId());
        assertEquals(LessonVisual.BeatKind.REVEAL, restored.beat());
        assertTrue(restored.revealPresent());
        assertEquals(0.25f, restored.playbackFraction(), 0.001f);
    }

    @Test public void uncommittedStateRestoresWithoutReveal() {
        Context ctx = RuntimeEnvironment.getApplication();
        int[] calls = {0};
        LessonSurfaceView first = view(ctx, calls);
        first.goNext(); first.goNext();
        first.selectDraft("b");
        Bundle saved = first.saveToBundle();
        assertEquals(0, calls[0]);

        LessonSurfaceView restored = view(ctx, calls);
        assertTrue(restored.restoreFromBundle(saved));
        assertFalse(restored.committed());
        assertEquals(LessonVisual.BeatKind.COMMIT, restored.beat());
        assertFalse(restored.revealPresent());
        assertEquals(0, calls[0]); // provider still never invoked
        assertFalse(LessonSurfaceGateTest.allText(restored).contains("SECRET"));
        assertTrue(restored.commitDraft()); // draft survived
        assertEquals("b", restored.committedChoiceId());
    }

    @Test public void tamperedUncommittedRevealStateIsClamped() {
        LessonSurfaceModel.State s = new LessonSurfaceModel.State();
        s.lessonId = "r1";
        s.beat = LessonVisual.BeatKind.TRANSFER;
        s.committed = false;
        LessonSurfaceModel.State decoded =
                LessonSurfaceModel.State.decode(s.encode());
        assertNotNull(decoded);
        assertEquals(LessonVisual.BeatKind.COMMIT, decoded.beat);
        assertNull(decoded.committedChoiceId);
        assertNull(LessonSurfaceModel.State.decode("garbage"));
        assertNull(LessonSurfaceModel.State.decode(null));
    }

    @Test public void wrongLessonStateIgnored() {
        Context ctx = RuntimeEnvironment.getApplication();
        int[] calls = {0};
        LessonSurfaceModel.State s = new LessonSurfaceModel.State();
        s.lessonId = "someone-else";
        s.beat = LessonVisual.BeatKind.REVEAL;
        s.committed = true;
        s.committedChoiceId = "a";
        LessonSurfaceView v = view(ctx, calls);
        assertFalse(v.restoreState(s));
        assertFalse(v.committed());
        assertEquals(0, calls[0]);
    }

    @Test public void subjectEditsRoundTrip() {
        LessonSurfaceModel.State s = new LessonSurfaceModel.State();
        s.lessonId = "r1";
        s.checkedIds.add("s1");
        s.itemValues.put("s2", 0.65f);
        s.treePath = "s1,s2";
        s.locale = LessonVisual.Locale.DE;
        LessonSurfaceModel.State decoded =
                LessonSurfaceModel.State.decode(s.encode());
        assertNotNull(decoded);
        assertTrue(decoded.checkedIds.contains("s1"));
        assertEquals(0.65f, decoded.itemValues.get("s2"), 0.001f);
        assertEquals("s1,s2", decoded.treePath);
        assertEquals(LessonVisual.Locale.DE, decoded.locale);
    }
}
