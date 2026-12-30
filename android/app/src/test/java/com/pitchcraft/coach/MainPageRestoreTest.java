package com.pitchcraft.coach;

/* Recreate returns MainActivity to the page the user was on; invalid saved state falls back to Home without a crash. */

import static org.junit.Assert.*;

import android.os.Bundle;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MainPageRestoreTest {
    private static MainActivity recreateFrom(Bundle saved) {
        MainActivity loaded = Robolectric.buildActivity(MainActivity.class).create(saved).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(loaded);
        return loaded;
    }

    @Test public void recreateReturnsToTheSamePage() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).create().start().resume();
        ActivityLoadHelper.awaitCurriculum(c.get());
        c.get().showPage("profile");
        Bundle out = new Bundle();
        c.saveInstanceState(out);
        assertEquals("profile", out.getString("trequo.page"));
        assertEquals("profile", recreateFrom(out).page);
    }

    @Test public void freshLaunchStartsOnHome() {
        assertEquals("home", recreateFrom(null).page);
    }

    @Test public void unknownPageOrBadLessonFallsBackToHome() {
        Bundle unknown = new Bundle();
        unknown.putString("trequo.page", "no-such-page");
        assertEquals("home", recreateFrom(unknown).page);

        Bundle badLesson = new Bundle();
        badLesson.putString("trequo.page", "lesson");
        badLesson.putString("trequo.lesson", "does-not-exist");
        assertEquals("home", recreateFrom(badLesson).page);

        Bundle noLesson = new Bundle();
        noLesson.putString("trequo.page", "lesson");
        assertEquals("home", recreateFrom(noLesson).page);
    }

    @Test public void validLessonIsRestoredAtItsStep() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).create().start().resume();
        ActivityLoadHelper.awaitCurriculum(c.get());
        String id = c.get().curriculum.lesson("l1-2") != null ? "l1-2" : null;
        assertNotNull(id);
        c.get().learn.openLesson(id);
        c.get().lessonStep = 1;
        Bundle out = new Bundle();
        c.saveInstanceState(out);
        MainActivity b = recreateFrom(out);
        assertEquals("lesson", b.page);
        assertEquals(id, b.lessonId);
        assertEquals(1, b.lessonStep);
    }

    @Test public void everyRestorablePageRendersAfterRecreateWithoutCrash() {
        String[] pages = {"learn", "study", "create", "profile", "boardpro", "session", "settings", "gamelab", "model",
                "notebook", "players", "coach", "feed", "sync", "decision", "review"};
        for (String p : pages) {
            Bundle b = new Bundle();
            b.putString("trequo.page", p);
            MainActivity a = recreateFrom(b);
            assertEquals(p, a.page);
            assertTrue(p, a.body.getChildCount() > 0);
        }
    }
}
