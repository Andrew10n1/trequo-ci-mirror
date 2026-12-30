package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Global search ("Find &amp; prove", upgrade lane 6, 12 Dec 2026): the index covers every
 * silo, ranking puts the lesson first, locked lessons stay locked, prove-it reuses only
 * real quiz data, and guidance fades with search mastery. Robolectric because the index
 * reads org.json (plain JUnit runs org.json against android.jar stubs, which throw).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GlobalSearchIndexTest {

    private static JSONObject lesson(String title, String outcome, String[] points,
                                     JSONArray quiz) throws Exception {
        JSONObject lesson = new JSONObject();
        lesson.put("title", title);
        lesson.put("outcome", outcome);
        JSONArray teaching = new JSONArray();
        for (String point : points) teaching.put(point);
        lesson.put("teachingPoints", teaching);
        if (quiz != null) lesson.put("quiz", quiz);
        return lesson;
    }

    private static JSONArray quiz(String question, int correct) throws Exception {
        JSONObject q = new JSONObject();
        q.put("q", question);
        q.put("opts", new JSONArray(Arrays.asList("Curve the run", "Stand still")));
        q.put("correct", correct);
        q.put("why", "The curved run cuts the easier pass.");
        return new JSONArray().put(q);
    }

    /** Two lessons in one track; mastery map decides the lock. */
    private static GlobalSearchIndex index(Map<String, Integer> mastery) throws Exception {
        JSONObject lessons = new JSONObject();
        lessons.put("l1-1", lesson("Pressing triggers", "Press together on the trigger",
                new String[]{"Bad touch is the trigger", "Curve the run"},
                quiz("What starts the press?", 0)));
        lessons.put("l1-2", lesson("Compact shape", "Stay compact between the lines",
                new String[]{"Distances between lines stay short"}, null));
        JSONObject track = new JSONObject();
        track.put("id", "t1");
        track.put("name", "Defending");
        track.put("purpose", "Win it back");
        track.put("phase", "Out of possession");
        JSONArray stubs = new JSONArray();
        stubs.put(new JSONObject().put("id", "l1-1").put("name", "Pressing triggers"));
        stubs.put(new JSONObject().put("id", "l1-2").put("name", "Compact shape"));
        track.put("lessons", stubs);
        GlobalSearchIndex index = new GlobalSearchIndex();
        index.addTracks(new JSONArray().put(track), lessons,
                id -> mastery.getOrDefault(id, 0));
        return index;
    }

    @Test public void lessonFoundByTeachingPointNotJustTitle() throws Exception {
        GlobalSearchIndex index = index(new HashMap<>());
        List<GlobalSearchIndex.Hit> hits = index.search("curve run", 0);
        assertEquals(1, hits.size());
        assertEquals("l1-1", hits.get(0).entry.id);
        assertEquals(GlobalSearchIndex.Kind.LESSON, hits.get(0).entry.kind);
    }

    @Test public void everyTokenMustMatch() throws Exception {
        GlobalSearchIndex index = index(new HashMap<>());
        assertTrue(index.search("pressing banana", 0).isEmpty());
    }

    @Test public void titleHitOutranksBodyHit() throws Exception {
        GlobalSearchIndex index = index(new HashMap<>());
        index.addNotebook(new JSONArray().put(new JSONObject()
                .put("text", "pressing triggers noted at training").put("tags", "pressing")));
        List<GlobalSearchIndex.Hit> hits = index.search("pressing triggers", 0);
        assertTrue(hits.size() >= 2);
        assertEquals(GlobalSearchIndex.Kind.LESSON, hits.get(0).entry.kind);
    }

    @Test public void lockedLessonStaysLockedAndNamesItsUnlocker() throws Exception {
        GlobalSearchIndex index = index(new HashMap<>()); // l1-1 mastery 0
        GlobalSearchIndex.Entry second = index.lesson("l1-2");
        assertTrue(second.locked);
        assertEquals("l1-1", second.unlockLessonId);
        assertEquals("Pressing triggers", second.unlockTitle);
        assertFalse(index.lesson("l1-1").locked);
    }

    @Test public void proficientPreviousLessonUnlocksAndRefreshFollowsStore() throws Exception {
        Map<String, Integer> mastery = new HashMap<>();
        GlobalSearchIndex index = index(mastery);
        assertTrue(index.lesson("l1-2").locked);
        mastery.put("l1-1", 2);
        index.refreshMastery(id -> mastery.getOrDefault(id, 0));
        assertFalse(index.lesson("l1-2").locked);
        assertEquals(2, index.lesson("l1-1").mastery);
    }

    @Test public void proveItReusesTheLessonsOwnQuiz() throws Exception {
        GlobalSearchIndex index = index(new HashMap<>());
        GlobalSearchIndex.Check check = index.proveIt(index.lesson("l1-1"));
        assertNotNull(check);
        assertEquals("What starts the press?", check.question);
        assertEquals(0, check.correct);
        assertEquals(2, check.options.size());
    }

    @Test public void noQuizDataMeansNoCheckNeverInvented() throws Exception {
        GlobalSearchIndex index = index(new HashMap<>());
        assertNull(index.proveIt(index.lesson("l1-2")));
        // A malformed question (correct index outside the options) is not check data.
        JSONObject bad = lesson("Bad", "", new String[0], quiz("Q?", 9));
        assertNull(GlobalSearchIndex.firstCheck("x", bad));
    }

    @Test public void readerNoteAndAnswerSearchableAndProveViaOwnerLesson() throws Exception {
        GlobalSearchIndex index = index(new HashMap<>());
        index.addReaderNotes("l1-1", "Pressing triggers",
                new JSONObject().put("3", "Watch the far-post runner when we press"));
        index.addAnswer("l1-1", "Pressing triggers", "My pressing answer mentions the trigger");
        List<GlobalSearchIndex.Hit> notes = index.search("far-post runner", 0);
        assertEquals(1, notes.size());
        assertEquals(GlobalSearchIndex.Kind.READER_NOTE, notes.get(0).entry.kind);
        assertNotNull(index.proveIt(notes.get(0).entry));
        assertEquals("l1-1", index.proveIt(notes.get(0).entry).lessonId);
        assertEquals(1, index.search("my pressing answer", 0).size());
    }

    @Test public void drillsSearchableByPointAndConcept() {
        GlobalSearchIndex index = new GlobalSearchIndex();
        index.addDrills(DrillLibraryData.all(), GlobalSearchIndex.conceptsByDrillId());
        assertFalse(index.search("rondo", 0).isEmpty());
        assertFalse(index.search("pressing together", 0).isEmpty());
        // Drills carry no quiz data: prove-it must be honestly absent.
        assertNull(index.proveIt(index.search("rondo", 0).get(0).entry));
    }

    @Test public void studyMatchesSearchableByTeamAndCompetition() throws Exception {
        StudyMatches.resetForTests();
        JSONObject file = new JSONObject();
        file.put("schemaVersion", 1);
        file.put("matches", new JSONArray().put(new JSONObject()
                .put("id", "m1").put("home", "Arsenal").put("away", "Leverkusen")
                .put("competition", "Champions League").put("youtubeId", "dQw4w9WgXcQ")
                .put("verified", true)));
        StudyMatches.load(file);
        GlobalSearchIndex index = new GlobalSearchIndex();
        index.addMatches(StudyMatches.all());
        List<GlobalSearchIndex.Hit> hits = index.search("arsenal champions", 0);
        assertEquals(1, hits.size());
        assertEquals(GlobalSearchIndex.Kind.MATCH, hits.get(0).entry.kind);
        StudyMatches.resetForTests();
    }

    @Test public void nearestTeachesFromATypo() throws Exception {
        GlobalSearchIndex index = index(new HashMap<>());
        GlobalSearchIndex.Entry nearest = index.nearest("presing trigers");
        assertNotNull(nearest);
        assertEquals("l1-1", nearest.id);
        assertNull(index.nearest("zzzzqqqq"));
    }

    @Test public void historyDedupesCapsAndRoundTrips() {
        List<String> history = GlobalSearchIndex.recordHistory(
                Arrays.asList("pressing", "compact"), "Pressing", 12);
        assertEquals(Arrays.asList("Pressing", "compact"), history);
        assertEquals(history, GlobalSearchIndex.decodeHistory(
                GlobalSearchIndex.encodeHistory(history)));
        assertTrue(GlobalSearchIndex.decodeHistory("not json").isEmpty());
        assertEquals(2, GlobalSearchIndex.recordHistory(
                Arrays.asList("a", "b", "c"), "d", 2).size());
    }

    @Test public void suggestionsFadeAsSearchMasteryGrows() {
        assertEquals(8, GlobalSearchIndex.suggestionLimit(0, 0));
        assertEquals(5, GlobalSearchIndex.suggestionLimit(6, 0));
        assertEquals(3, GlobalSearchIndex.suggestionLimit(5, 5));
        assertEquals(0, GlobalSearchIndex.suggestionLimit(10, 10));
    }

    @Test public void normalizationIgnoresCaseAndDiacritics() {
        assertEquals("uber pressing", GlobalSearchIndex.normalize("Über  Pressing!"));
        assertEquals(Arrays.asList("gegen", "pressing"),
                GlobalSearchIndex.tokens("Gegen-Pressing"));
    }
}
