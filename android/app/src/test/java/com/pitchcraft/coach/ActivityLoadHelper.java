package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import android.os.Looper;

import org.robolectric.Robolectric;
import org.robolectric.Shadows;

/**
 * Lane 5 deepening (Dec 2026): the curriculum loads off the main thread, so a test that builds
 * MainActivity and navigates immediately after setup() races the parse — navigation is queued and
 * content assertions would read the loading state. Every such test must wait for the load latch
 * and idle the main looper before navigating or asserting on content. That is one call here,
 * not a copy of the wait in every test class.
 *
 * NOT run here: this VM has no Java/Android toolchain, so no test, compile, CI or device run
 * backs this file. Run ./gradlew :app:testDebugUnitTest before relying on it.
 */
final class ActivityLoadHelper {
    /** The 7.9 MB parse is slow under Robolectric; 30s bounds a hung load without flaking. */
    static final long LOAD_TIMEOUT_MS = 30_000;

    private ActivityLoadHelper() {
    }

    /** Waits for the activity's curriculum load, then runs the posted first-page render. The idle
        is bounded: a spinner still attached anywhere on the main looper animates on frame
        callbacks forever, so an idle-until-empty would never return. */
    static void awaitCurriculum(MainActivity a) {
        assertTrue("the bundled curriculum must finish loading",
                a.awaitCurriculumLoaded(LOAD_TIMEOUT_MS));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(250));
    }

    /** The common case: build the activity, wait for its curriculum, return it ready to navigate. */
    static MainActivity setupLoadedActivity() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        awaitCurriculum(a);
        return a;
    }
}
