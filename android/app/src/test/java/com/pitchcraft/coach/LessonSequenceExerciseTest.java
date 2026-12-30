package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.os.Bundle;
import android.view.View;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** The l4-31 "put it in order" exercise is reachable from the lesson, checks, completes and survives a recreate. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonSequenceExerciseTest {
    private static InteractiveSequenceView find(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof InteractiveSequenceView) return (InteractiveSequenceView) v;
        return null;
    }

    private static MainActivity openStep2(MainActivity a, String id) {
        a.learn.openLesson(id);
        a.lessonStep = 2;
        a.learn.renderLesson();
        ShadowLooper.idleMainLooper();
        return a;
    }

    @Ignore("Needs the l4-31 sequence exercise, which was removed with the Wein lessons (final per owner). No shipped lesson has a sequence exercise now.")
    @Test public void exerciseIsShownInTheCoachViewOfL431() {
        MainActivity a = openStep2(HubSmokeSupport.boot(), "l4-31");
        InteractiveSequenceView v = find(a);
        assertNotNull("sequence card is reachable from the lesson", v);
        assertFalse(v.model().isComplete());
        assertTrue(HubSmokeSupport.hasText(a.body, "Source: Wein"));
    }

    @Test public void lessonsWithoutAnExerciseShowNoCard() {
        MainActivity a = openStep2(HubSmokeSupport.boot(), "l4-33");
        assertNull(find(a));
    }

    @Ignore("Needs the l4-31 sequence exercise, which was removed with the Wein lessons (final per owner). No shipped lesson has a sequence exercise now.")
    @Test public void completionIsStoredAndSurvivesRecreate() {
        MainActivity a = openStep2(HubSmokeSupport.boot(), "l4-31");
        InteractiveSequenceView v = find(a);
        InteractiveSequenceModel m = v.model();
        String[] want = {"stance", "lunge", "retreat", "wait", "again"};
        for (int i = 0; i < want.length; i++)
            for (int j = i; j < want.length; j++)
                if (m.order().get(j).id.equals(want[i])) { while (j > i) j = m.move(j, -1); break; }
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("check", HubSmokeSupport.button(v, "Check order")));
        assertTrue(m.isComplete());
        assertFalse(a.store.get("seq.l4-31-game3-turn", "").isEmpty());
        Bundle out = new Bundle();
        a.onSaveInstanceState(out);
        MainActivity fresh = Robolectric.buildActivity(MainActivity.class).create(out).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(fresh);
        MainActivity b = openStep2(fresh, "l4-31");
        assertTrue("completion derived from stored state, not from a callback", find(b).model().isComplete());
    }

    @Ignore("Needs the l4-31 sequence exercise, which was removed with the Wein lessons (final per owner). No shipped lesson has a sequence exercise now.")
    @Test public void unfinishedOrderIsKeptWhenTheScreenIsSaved() {
        MainActivity a = openStep2(HubSmokeSupport.boot(), "l4-31");
        InteractiveSequenceView v = find(a);
        String before = v.model().save();
        v.model().move(0, 1);
        String moved = v.model().save();
        assertNotEquals(before, moved);
        a.onSaveInstanceState(new Bundle());
        assertEquals(moved, a.store.get("seq.l4-31-game3-turn", ""));
        MainActivity fresh = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(fresh);
        MainActivity b = openStep2(fresh, "l4-31");
        assertEquals(moved, find(b).model().save());
    }
}
