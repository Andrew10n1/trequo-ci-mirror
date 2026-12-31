package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/**
 * Lane 5 (debugging, performance, responsiveness), Dec 2026. Covers the fixes that can be
 * pinned without a device: the single mastery definition, the track-index cache, the rail
 * width cap, the font-scale cap, the 48dp fold header, the 10sp ring label, drill-notes
 * save reporting and the retrieval-log cap.
 *
 * Deepening pass (Dec 2026): the curriculum now loads off the main thread behind a latch, so
 * every test that builds MainActivity waits for the load (ActivityLoadHelper) before navigating
 * or asserting on content. New pins: the async load + queued navigation, nextLesson returning
 * equal content as a defensive copy (no serialize-and-reparse just to attach trackNum), the single-pass progress
 * snapshot, the evidence collect no longer deleting stored mastery/practice, the shared
 * count pass for two environments, PitchCraftStore.contains, and the reader opening a lesson
 * from one repository instead of two parses per fill.
 *
 * NOT run here: this VM has no Java/Android toolchain, so no test, compile, CI or device
 * run backs this file. Run ./gradlew :app:testDebugUnitTest before relying on it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class Lane5PerfDebugTest {

    /** Builds the activity and waits for its curriculum, so navigation and content assertions
        run after the off-thread parse instead of racing it. */
    private static MainActivity loadedActivity() {
        return ActivityLoadHelper.setupLoadedActivity();
    }

    @Test public void masteryHelpersUseOneDefinition() {
        assertFalse(MainActivity.isProficient(0));
        assertFalse(MainActivity.isProficient(1));
        assertTrue(MainActivity.isProficient(2));
        assertTrue(MainActivity.isProficient(3));
        assertFalse(MainActivity.isMaster(0));
        assertFalse(MainActivity.isMaster(1));
        assertFalse("Proficient is not Master: level 2 must not count as beherrscht",
                MainActivity.isMaster(2));
        assertTrue(MainActivity.isMaster(3));

        MainActivity a = loadedActivity();
        assertEquals("Proficient", a.masteryName(2));
        assertEquals("Master", a.masteryName(3));
    }

    @Test public void proficientAndMasteredCountDifferentLevels() throws Exception {
        MainActivity a = loadedActivity();
        JSONObject track = a.curriculum.tracks().optJSONObject(0);
        assertNotNull(track);
        JSONArray lessons = track.optJSONArray("lessons");
        assertTrue(lessons.length() >= 2);
        String first = lessons.optJSONObject(0).optString("id");
        String second = lessons.optJSONObject(1).optString("id");
        a.store.putInt("mastery." + first, 2);
        a.store.putInt("mastery." + second, 3);
        assertEquals("level 2 and level 3 are both proficient or above", 2, LearnHubArt.proficient(a, track));
        assertEquals("only level 3 is Master (beherrscht)", 1, LearnHubArt.mastered(a, track));
    }

    @Test public void trackIndexFindsLessonsAndReturnsIndependentCopies() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        CurriculumRepository repo = new CurriculumRepository(c);
        JSONObject track = repo.tracks().optJSONObject(0);
        String lessonId = track.optJSONArray("lessons").optJSONObject(0).optString("id");
        assertFalse(lessonId.isEmpty());
        JSONObject found = repo.findTrackForLesson(lessonId);
        assertNotNull(found);
        assertEquals(track.optInt("num"), found.optInt("num"));
        /* Deepening 3: the index is still built once and reused, but the lookup returns
           a defensive copy, not the shared tree — two lookups are equal content, never
           the same object, and mutating one cannot corrupt the next. */
        assertNotSame("lookups must return independent copies, not the shared tree",
                found, repo.findTrackForLesson(lessonId));
        assertEquals(track.optInt("num"), repo.findTrackForLesson(lessonId).optInt("num"));
        found.put("num", 999);
        assertEquals("mutating a returned track must not corrupt the next lookup",
                track.optInt("num"), repo.findTrackForLesson(lessonId).optInt("num"));
        assertNull(repo.findTrackForLesson("no-such-lesson"));
        assertNull(repo.findTrackForLesson(null));
    }

    @Test public void panelWidthCappedOnNarrowPhones() {
        // Panels were widened in the redesign ({320,270,300,280}); the cap, not the
        // panel, is what guarantees the peek. 320dp phone: 320-56 = 264.
        assertEquals("320dp panel on a 320dp phone leaves a peek of the next one",
                264, LearnHubArt.cappedPanelWidthDp(0, 320));
        assertEquals("360dp phone caps the 320dp panel at 360-56",
                304, LearnHubArt.cappedPanelWidthDp(0, 360));
        assertEquals(270, LearnHubArt.cappedPanelWidthDp(1, 360));
        // The peek invariant itself: on any screen you can hold, the rail never fills it.
        for (int screen = 300; screen <= 480; screen += 20) {
            assertTrue("panel must leave a peek at " + screen + "dp",
                    LearnHubArt.cappedPanelWidthDp(0, screen) <= screen - 56);
        }
        assertEquals("never narrower than 200dp, even on a very small screen",
                200, LearnHubArt.cappedPanelWidthDp(0, 240));
    }

    @Test public void fontScaleCappedAt1Point15() {
        // Display-type cap is 1.15x (EditorialUi.cappedFontScale): past
        // it a 76sp hero headline would clip at large-text settings.
        // Body text elsewhere is never capped.
        assertEquals(1f, EditorialUi.cappedFontScale(1f), 0.001f);
        assertEquals(1.15f, EditorialUi.cappedFontScale(1.15f), 0.001f);
        assertEquals("2x text must not blow display layouts apart", 1.15f, EditorialUi.cappedFontScale(2f), 0.001f);
        assertEquals("below 1x text never shrinks", 1f, EditorialUi.cappedFontScale(0.85f), 0.001f);
    }

    @Test public void foldHeaderMeets48dpTouchTarget() {
        MainActivity a = loadedActivity();
        LinearLayout parent = new LinearLayout(a);
        ReviewUi.fold(a, parent, new HashSet<>(), "lane5-test", "Title", "Summary", false, 0);
        LinearLayout card = (LinearLayout) parent.getChildAt(0);
        TextView head = (TextView) card.getChildAt(0);
        assertEquals("the fold header is a tap target: 48dp, as its own doc comment promises",
                PremiumUi.dp(a, 48), head.getMinHeight());
    }

    @Test public void ringBottomLabelIs10sp() {
        Context c = RuntimeEnvironment.getApplication();
        FrameLayout ring = EditorialUi.ring(c, 3, 10, "3", "VON 10", EditorialUi.GOLD);
        LinearLayout labels = (LinearLayout) ring.getChildAt(1);
        TextView bottom = (TextView) labels.getChildAt(1);
        float expectedPx = 10f * c.getResources().getDisplayMetrics().scaledDensity;
        assertEquals("the ring caption was 7sp, below the 10sp floor for small labels",
                expectedPx, bottom.getTextSize(), 0.01f);
    }

    @Test public void drillNotesSaveReportsSuccessAndRoundTrips() {
        Context c = RuntimeEnvironment.getApplication();
        DrillCoachNotes notes = new DrillCoachNotes(c);
        String[] values = {"area", "progression", "", "transfer"};
        assertTrue(notes.save("lane5-drill", values));
        assertEquals("area", notes.get("lane5-drill", "organization"));
        assertEquals("transfer", notes.get("lane5-drill", "transfer"));
        assertTrue(notes.hasAny("lane5-drill"));
        assertTrue(notes.save("lane5-drill", new String[]{"", "", "", ""}));
        assertFalse("clearing every field removes the note", notes.hasAny("lane5-drill"));
    }

    @Test public void retrievalLogKeepsOnlyNewest200() throws Exception {
        final Map<String, String> backing = new HashMap<>();
        KeyValueStore store = new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = backing.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) { backing.put(key, value); }
        };
        JSONArray old = new JSONArray();
        for (int i = 0; i < 205; i++) old.put(new JSONObject().put("lessonId", "old-" + i));
        backing.put(LearnRetrieval.LOG_KEY, old.toString());
        LearnRetrieval.log(store, "l1-2", 0, true, 123L);
        JSONArray kept = new JSONArray(backing.get(LearnRetrieval.LOG_KEY));
        assertEquals(LearnRetrieval.LOG_LIMIT, kept.length());
        assertEquals("the newest entry survives the cap", "l1-2",
                kept.optJSONObject(kept.length() - 1).optString("lessonId"));
    }

    // ---- Deepening pass: async curriculum load ----

    @Test public void curriculumLoadsOffTheMainThreadAndHomeRenders() {
        MainActivity a = loadedActivity();
        assertTrue("the curriculum must be ready after the load latch", a.isCurriculumReady());
        assertTrue("the parse time is recorded for the startup log", a.curriculumLoadMs() >= 0);
        assertTrue(a.curriculum.lessonCount() > 0);
        assertEquals("the first page after the load is Home", "home", a.page);
        // Test updated to the redesign: the magazine Home (19fec325) has no "home-progress-line";
        // its curriculum-backed progress lives on the journey card (19fec325 HomeHub.java:225
        // "home-journey"; ff540fcb moved the mastered-lessons assertion onto that card). The journey
        // card is only built on a loaded curriculum (HomeHub.renderHome's lessonCount()==0 guard).
        assertNotNull("Home rendered its journey card, so the render ran after the load",
                a.body.findViewWithTag("home-next-step"));
    }

    @Test public void navigationRequestedDuringLoadIsQueuedNotLost() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().get();
        a.showPage("learn");
        ActivityLoadHelper.awaitCurriculum(a);
        assertEquals("a tap during the load must land on the requested page once it finishes",
                "learn", a.page);
        assertTrue(a.isCurriculumReady());
    }

    // ---- Deepening pass: copy-free next lesson + single-pass snapshot ----

    @Test public void nextLessonReturnsEqualContentAsADefensiveCopy() throws Exception {
        MainActivity a = loadedActivity();
        JSONObject next = a.nextLesson();
        assertNotNull("a fresh store has an unfinished first lesson", next);
        // Defensive copies by design (shared parse, mutable JSONObject): the old code
        // serialised the whole lesson to a String and re-parsed it just to attach trackNum.
        // Two lookups of the same lesson return equal content, never the same object —
        // assertSame is impossible here, so the content is what is pinned.
        JSONObject first = a.curriculum.lesson(next.optString("id"));
        JSONObject second = a.curriculum.lesson(next.optString("id"));
        assertNotNull("the lesson still resolves by id", first);
        assertEquals("nextLesson points at the same lesson the lookup returns",
                first.optString("id"), next.optString("id"));
        assertNotSame("lookups must return independent copies, not the shared tree",
                first, second);
        first.put("title", "mutated");
        assertEquals("mutating a returned lesson must not corrupt the next lookup",
                second.optString("title"), a.curriculum.lesson(next.optString("id")).optString("title"));
        assertNotNull("the owning track still resolves, which is where trackNum comes from now",
                a.curriculum.findTrackForLesson(next.optString("id")));
    }

    @Test public void progressSnapshotCountsInOnePass() {
        MainActivity a = loadedActivity();
        JSONObject track = a.curriculum.tracks().optJSONObject(0);
        String first = track.optJSONArray("lessons").optJSONObject(0).optString("id");
        String second = track.optJSONArray("lessons").optJSONObject(1).optString("id");
        a.store.putInt("mastery." + first, 2);
        a.store.putInt("mastery." + second, 3);
        a.store.put("quiz." + first, "2/3");
        MainActivity.ProgressSnapshot s = a.snapshotProgress();
        assertEquals(2, s.attempted);
        assertEquals(2, s.proficient);
        assertEquals(1, s.mastered);
        assertEquals(1, s.quizzed);
        assertEquals(1, s.levels[2]);
        assertEquals(1, s.levels[3]);
        assertEquals(0, s.levels[1]);
        assertEquals("levels histogram covers every lesson", a.curriculum.lessonCount(),
                s.levels[0] + s.levels[1] + s.levels[2] + s.levels[3]);
        assertTrue(s.hasActivity);
        assertTrue("hasLessonActivity reads the same snapshot", a.hasLessonActivity());
    }

    @Test public void progressSnapshotIsEmptyOnAFreshStore() {
        MainActivity a = loadedActivity();
        MainActivity.ProgressSnapshot s = a.snapshotProgress();
        assertEquals(0, s.attempted);
        assertEquals(0, s.mastered);
        assertEquals(0, s.quizzed);
        assertFalse(s.hasActivity);
        assertFalse(a.hasLessonActivity());
    }

    // ---- Deepening pass: evidence collect must not delete stored mastery ----

    @Test public void evidenceCollectDoesNotDeleteMasteryOrPractice() {
        MainActivity a = loadedActivity();
        JSONObject track = a.curriculum.tracks().optJSONObject(0);
        String first = track.optJSONArray("lessons").optJSONObject(0).optString("id");
        String second = track.optJSONArray("lessons").optJSONObject(1).optString("id");
        a.store.putInt("mastery." + first, 3);
        a.store.putInt("mastery." + second, 2);
        a.store.putInt("practice." + first, 1);
        CoachIntelligenceEvidence.Snapshot s = CoachIntelligenceEvidence.collect(
                new StoreKeyValue(a.store), a.curriculum.tracks(), CoachIntelligenceEvidence.ENV_HOME);
        assertEquals(a.curriculum.lessonCount(), s.lessons);
        assertEquals("both int-stored mastery levels count as proficient", 2, s.proficient);
        assertEquals(1, s.mastered);
        assertEquals(1, s.practiced);
        assertEquals("collect used to read int-typed keys as strings, which threw and DELETED them",
                3, a.store.getInt("mastery." + first, 0));
        assertEquals(2, a.store.getInt("mastery." + second, 0));
        assertEquals(1, a.store.getInt("practice." + first, 0));
    }

    @Test public void keyValueStoreGetIntParsesStoredStrings() {
        final Map<String, String> backing = new HashMap<>();
        backing.put("mastery.l1-1", "2");
        backing.put("practice.l1-1", "not-a-number");
        KeyValueStore store = new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = backing.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) { backing.put(key, value); }
        };
        assertEquals("the default getInt parses the stored string for map-backed stores",
                2, store.getInt("mastery.l1-1", 0));
        assertEquals("a missing key falls back", 7, store.getInt("mastery.nope", 7));
        assertEquals("an unreadable value falls back instead of throwing",
                0, store.getInt("practice.l1-1", 0));
    }

    @Test public void evidenceCollectForEnvironmentsSharesOneCountPass() {
        MainActivity a = loadedActivity();
        JSONObject track = a.curriculum.tracks().optJSONObject(0);
        String first = track.optJSONArray("lessons").optJSONObject(0).optString("id");
        a.store.putInt("mastery." + first, 3);
        KeyValueStore store = new StoreKeyValue(a.store);
        CoachIntelligenceEvidence.Snapshot[] pair = CoachIntelligenceEvidence.collectForEnvironments(
                store, a.curriculum.tracks(),
                CoachIntelligenceEvidence.ENV_LEARN, CoachIntelligenceEvidence.ENV_HOME);
        assertEquals(2, pair.length);
        assertEquals("the shared count pass gives both environments the same counts",
                pair[0].mastered, pair[1].mastered);
        assertEquals(pair[0].lessons, pair[1].lessons);
        assertEquals(pair[0].proficient, pair[1].proficient);
        assertEquals("learn", pair[0].environment);
        assertEquals("home", pair[1].environment);
        assertFalse("the reading is still derived per environment",
                pair[0].reading.equals(pair[1].reading));
        assertFalse("the recommendation is still derived per environment",
                pair[0].recommendations.get(0).title.equals(pair[1].recommendations.get(0).title));
        CoachIntelligenceEvidence.Snapshot singleLearn = CoachIntelligenceEvidence.collect(
                store, a.curriculum.tracks(), CoachIntelligenceEvidence.ENV_LEARN);
        assertEquals("one-environment collect agrees with the shared pass",
                singleLearn.mastered, pair[0].mastered);
        assertEquals(singleLearn.reading, pair[0].reading);
        assertEquals(singleLearn.recommendations.get(0).title, pair[0].recommendations.get(0).title);
    }

    // ---- Deepening pass: contains() + reader single repository ----

    @Test public void storeContainsSkipsMissingKeys() {
        Context c = RuntimeEnvironment.getApplication();
        PitchCraftStore store = new PitchCraftStore(c);
        assertFalse(store.contains("lane5-missing-key"));
        store.put("lane5-key", "x");
        assertTrue(store.contains("lane5-key"));
    }

    @Test public void readerOpensTheLessonFromOneRepository() {
        MainActivity a = loadedActivity();
        JSONObject track = a.curriculum.tracks().optJSONObject(0);
        String id = track.optJSONArray("lessons").optJSONObject(0).optString("id");
        String title = a.curriculum.lesson(id).optString("title");
        assertFalse("the first lesson has a title to look for", title.isEmpty());
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), EditorialReaderActivity.class)
                .putExtra(EditorialReaderActivity.EXTRA_LESSON, id);
        EditorialReaderActivity reader = Robolectric.buildActivity(EditorialReaderActivity.class, intent)
                .setup().get();
        assertTrue("the reader shows the requested lesson (title rendered)",
                containsText(reader.getWindow().getDecorView(), title));
    }

    private static boolean containsText(View root, String text) {
        if (root instanceof TextView) {
            CharSequence shown = ((TextView) root).getText();
            if (shown != null && shown.toString().contains(text)) return true;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsText(group.getChildAt(i), text)) return true;
            }
        }
        return false;
    }
}
