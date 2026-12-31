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

    /**
     * Stub-tier Home tests: where the bundled curriculum asset is
     * stripped (mirror), Home renders its degraded state and
     * populated-Home assertions can never run. Inject a minimal
     * synthetic curriculum (one track, three lessons) so the
     * populated Home is what is tested. No-op when the real
     * curriculum is present. Fixture only; no assertion changes.
     */
    static void ensurePopulatedCurriculum(MainActivity a) {
        if (a.curriculum != null && a.curriculum.lessonCount() > 0) return;
        try {
            org.json.JSONArray lessons = new org.json.JSONArray();
            org.json.JSONObject byId = new org.json.JSONObject();
            String[][] rows = {
                    {"f-01", "What a coach really does"},
                    {"f-02", "Seeing the game"},
                    {"f-03", "First principles"}};
            for (String[] row : rows) {
                lessons.put(new org.json.JSONObject()
                        .put("id", row[0]).put("name", row[1]));
                byId.put(row[0], new org.json.JSONObject()
                        .put("title", row[1])
                        .put("scenes", new org.json.JSONArray())
                        .put("quiz", new org.json.JSONArray()));
            }
            org.json.JSONObject track = new org.json.JSONObject()
                    .put("id", "t1").put("name", "Foundation")
                    .put("lessons", lessons);
            a.curriculum = CurriculumRepository.forTest(
                    new org.json.JSONObject()
                            .put("tracks", new org.json.JSONArray().put(track))
                            .put("lessons", byId));
        } catch (Exception e) {
            throw new AssertionError("synthetic curriculum fixture", e);
        }
    }

    /** The common case: build the activity, wait for its curriculum, return it ready to navigate. */
    static MainActivity setupLoadedActivity() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        awaitCurriculum(a);
        return a;
    }
}
