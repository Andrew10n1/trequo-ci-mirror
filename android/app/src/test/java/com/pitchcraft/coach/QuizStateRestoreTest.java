package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.Bundle;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** A recreate (for example after process death) must not send a learner back to question 1 of an assessment. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class QuizStateRestoreTest {
    private static MainActivity recreateFrom(Bundle saved) {
        MainActivity loaded = Robolectric.buildActivity(MainActivity.class).create(saved).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(loaded);
        return loaded;
    }

    private static Bundle saveMidQuiz() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).create().start().resume();
        ActivityLoadHelper.awaitCurriculum(c.get());
        c.get().learn.openLesson("l1-2");
        c.get().lessonStep = 3;
        c.get().quizIndex = 1;
        c.get().quizRight = 1;
        c.get().quizAnswered = true;
        Bundle out = new Bundle();
        c.saveInstanceState(out);
        return out;
    }

    @Test public void assessmentProgressSurvivesRecreate() {
        MainActivity b = recreateFrom(saveMidQuiz());
        assertEquals("lesson", b.page);
        assertEquals(3, b.lessonStep);
        assertEquals(1, b.quizIndex);
        assertEquals(1, b.quizRight);
        assertTrue(b.quizAnswered);
        assertFalse(b.quizComplete);
    }

    @Test public void absurdSavedQuizValuesAreClamped() {
        Bundle out = saveMidQuiz();
        out.putInt("trequo.quizIndex", -7);
        out.putInt("trequo.quizRight", -3);
        MainActivity b = recreateFrom(out);
        assertEquals(0, b.quizIndex);
        assertEquals(0, b.quizRight);
    }

    @Test public void aRelaunchIntentDoesNotOverwriteARestoredLesson() {
        Bundle out = saveMidQuiz();
        android.content.Intent launch = new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .putExtra("openLesson", "l1-2");
        MainActivity b = Robolectric.buildActivity(MainActivity.class, launch).create(out).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(b);
        assertEquals(3, b.lessonStep);
        assertEquals(1, b.quizIndex);
    }

    @Test public void aRecreateOnHomeIsNotTurnedIntoALessonByTheOriginalLaunchIntent() {
        Bundle out = new Bundle();
        out.putString("trequo.page", "home");
        android.content.Intent launch = new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .putExtra("openLesson", "l1-2");
        MainActivity b = Robolectric.buildActivity(MainActivity.class, launch).create(out).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(b);
        assertEquals("home", b.page);
    }

    @Test public void lessonContextSurvivesRecreateWhileOnAPracticeScreen() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).create().start().resume();
        ActivityLoadHelper.awaitCurriculum(c.get());
        c.get().openLesson("l1-2");
        c.get().showPage("session");
        Bundle out = new Bundle();
        c.saveInstanceState(out);
        MainActivity b = recreateFrom(out);
        assertEquals("session", b.page);
        assertEquals("l1-2", b.lessonId);
    }
}
