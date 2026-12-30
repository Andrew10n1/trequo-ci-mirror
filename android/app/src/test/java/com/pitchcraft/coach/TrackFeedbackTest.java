package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * TrackFeedback: weakest loop competency per track and the next step derived from it.
 * Competencies are Lane C's loop axes (observation / interpretation / falsification /
 * principle); stored submissions carry them under the mapped practice-assessor keys
 * (evidence / application / reflection / specificity). Not run: no compile/test/device/CI
 * is possible in this lane's environment (see CONTRACT.md).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackFeedbackTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    /* Type-faithful test double, mirroring FeedbackRubricTest's MapStore (J3): values keep
       their Java type, get() on an int-stored key drops it and returns the fallback (the
       production PitchCraftStore drop() behaviour), and getInt()/putInt() are typed. A
       string-only map cannot catch the K1 class — a string read of an int-stored mastery
       key silently deletes it — so a regression test against it would prove nothing. */
    static final class TypedMapStore implements KeyValueStore {
        final Map<String, Object> map = new HashMap<>();
        public String get(String key, String fallback) {
            Object v = map.get(key);
            if (v instanceof String) return (String) v;
            if (v != null) map.remove(key);
            return fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
        @Override public void putInt(String key, int value) { map.put(key, value); }
        @Override public int getInt(String key, int fallback) {
            Object v = map.get(key);
            if (v instanceof Integer) return (Integer) v;
            if (v instanceof String) {
                try { return Integer.parseInt(((String) v).trim()); } catch (NumberFormatException e) { return fallback; }
            }
            return fallback;
        }
    }

    private static JSONObject track() throws Exception {
        return new JSONObject("{\"id\":\"t1\",\"num\":1,\"name\":\"Test Track\",\"stage\":\"Foundation\","
                + "\"lessons\":[{\"id\":\"l1\",\"name\":\"First\"},{\"id\":\"l2\",\"name\":\"Second\"},"
                + "{\"id\":\"l3\",\"name\":\"Third\"},{\"id\":\"l4\",\"name\":\"Fourth\"}]}");
    }

    /** l1 proficient with all axes passing; l2 has the weak Observation score; l3 is locked behind l2. */
    private static MapStore scoredStore() {
        MapStore store = new MapStore();
        store.put("mastery.l1", "2");
        store.put("mastery.l2", "1");
        store.put("mastery.l3", "0");
        store.put("mastery.l4", "0");
        store.put("quiz.l1", "4/5");
        store.put("quiz.l2", "3/5");
        // Stored keys: application = interpretation, specificity = principle,
        // evidence = observation, reflection = falsification.
        store.put("practice.submissions.l1",
                "[{\"module\":\"board\",\"passed\":true,\"assessedAt\":100,"
                        + "\"rubric\":{\"application\":8,\"specificity\":7,\"evidence\":8,\"reflection\":7}}]");
        store.put("practice.submissions.l2",
                "[{\"module\":\"board\",\"passed\":false,\"assessedAt\":200,"
                        + "\"rubric\":{\"application\":6,\"specificity\":5,\"evidence\":4,\"reflection\":6}}]");
        return store;
    }

    @Test
    public void weakestCompetencyDrivesNextStep() throws Exception {
        TrackFeedback.Model model = TrackFeedback.build(track(), scoredStore());
        assertEquals("t1", model.trackId);
        assertEquals(4, model.lessons);
        assertEquals(2, model.quizzed);
        assertEquals(2, model.withRubric);
        assertEquals(1, model.proficient);
        assertEquals(0, model.mastered);
        assertEquals(0, model.trackLevelExercises);
        assertTrue(model.hasEvidence);

        // Means over the latest score per lesson: Observation (8+4)/2 = 6.0, below its 7 line
        // by 1.0 — the largest shortfall. Interpretation is 7.0 (on its line, not weak);
        // Principle is 6.0 (on its lower 6 line, not weak); Falsification is 6.5.
        assertNotNull(model.weakest);
        assertEquals("observation", model.weakest.key);
        assertEquals(6.0, model.weakest.mean, 0.001);
        assertTrue(model.weakest.weak);
        assertTrue(model.hasWeakDimension);
        assertEquals("observation", model.dimensions.get(0).key);
        assertEquals(2, model.weakest.lessonsWithEvidence);

        // l3 is locked (l2 is mastery 1), so the next step is l2 — the first unlocked lesson whose
        // latest Observation score is below the line — and the action is refining its scored practice.
        assertEquals("l2", model.next.lessonId);
        assertEquals("Second", model.next.lessonName);
        assertEquals("observation", model.next.competencyKey);
        assertEquals("refine", model.next.action);
        assertFalse(model.next.trackComplete);
        assertTrue(model.next.reason.contains("Observation is 6/10"));
        assertTrue(model.summaryLine.contains("Weakest: Observation 6/10"));
    }

    @Test
    public void intMasterySurvivesBuild() throws Exception {
        // K1 (P0, 4 Dec 2026): LearnHub stores mastery.<id> with putInt, and
        // TrackFeedback.build() is called from the Learn track-list render — so a string
        // read here deleted every rendered track's mastery keys (same class as F1/J3).
        // The store is seeded with INT mastery keys exactly as LearnHub stores them.
        TypedMapStore store = new TypedMapStore();
        store.putInt("mastery.l1", 2);
        store.putInt("mastery.l2", 1);
        store.putInt("mastery.l3", 0);
        store.putInt("mastery.l4", 0);
        store.put("quiz.l1", "4/5");
        store.put("quiz.l2", "3/5");
        store.put("practice.submissions.l1",
                "[{\"module\":\"board\",\"passed\":true,\"assessedAt\":100,"
                        + "\"rubric\":{\"application\":8,\"specificity\":7,\"evidence\":8,\"reflection\":7}}]");
        store.put("practice.submissions.l2",
                "[{\"module\":\"board\",\"passed\":false,\"assessedAt\":200,"
                        + "\"rubric\":{\"application\":6,\"specificity\":5,\"evidence\":4,\"reflection\":6}}]");
        TrackFeedback.Model model = TrackFeedback.build(track(), store);
        // The int keys are still ints afterwards: build() must read them typed, never
        // through get() (which drops an int-stored key in this double, as in production).
        assertEquals(Integer.valueOf(2), store.map.get("mastery.l1"));
        assertEquals(Integer.valueOf(1), store.map.get("mastery.l2"));
        assertEquals(Integer.valueOf(0), store.map.get("mastery.l3"));
        // And the counts read from them are right: l1 proficient, none mastered, and the
        // next step is l2 (l3 stays locked behind l2's mastery 1).
        assertEquals(1, model.proficient);
        assertEquals(0, model.mastered);
        assertEquals("l2", model.next.lessonId);
        assertEquals("refine", model.next.action);
    }

    @Test
    public void laneCRecordsWithTrackAndCompetencyGiveSameAnswer() throws Exception {
        List<TrackFeedback.RubricRecord> records = new ArrayList<>();
        records.add(record("l1", "observation", 8, 100));
        records.add(record("l1", "interpretation", 8, 100));
        records.add(record("l1", "falsification", 7, 100));
        records.add(record("l1", "principle", 7, 100));
        records.add(record("l2", "observation", 4, 200));
        records.add(record("l2", "interpretation", 6, 200));
        records.add(record("l2", "falsification", 6, 200));
        records.add(record("l2", "principle", 5, 200));
        // A record for another track's lesson must not move this track's numbers.
        records.add(record("t2-lesson", "observation", 10, 300));

        TrackFeedback.Model model = TrackFeedback.build(track(), records, scoredStore());
        assertEquals("observation", model.weakest.key);
        assertEquals(6.0, model.weakest.mean, 0.001);
        assertEquals("l2", model.next.lessonId);
        assertEquals("refine", model.next.action);
    }

    @Test
    public void trackKeyedSubmissionCountsTowardTrackMeanButNotLessonCoverage() throws Exception {
        MapStore store = scoredStore();
        // The radar-path key: a track-level exercise recorded under practice.submissions.<trackId>.
        store.put("practice.submissions.t1",
                "[{\"module\":\"board\",\"passed\":false,\"assessedAt\":300,"
                        + "\"rubric\":{\"application\":7,\"specificity\":6,\"evidence\":3,\"reflection\":6}}]");
        TrackFeedback.Model model = TrackFeedback.build(track(), store);
        assertEquals(1, model.trackLevelExercises);
        // Observation mean now covers three units: (8 + 4 + 3) / 3 = 5.0, still the weakest.
        assertEquals("observation", model.weakest.key);
        assertEquals(5.0, model.weakest.mean, 0.001);
        assertTrue(model.weakest.trackLevelEvidence);
        // Lesson coverage is unchanged: the track unit is not a lesson.
        assertEquals(2, model.weakest.lessonsWithEvidence);
        assertEquals(2, model.withRubric);
        // The pick still names a lesson: l2, whose latest Observation is below the line.
        assertEquals("l2", model.next.lessonId);
        assertEquals("observation", model.next.competencyKey);
        assertTrue(model.summaryLine.contains("1 track-level scored exercise"));
    }

    @Test
    public void portfolioCopyAndSubmissionCopyCountOnce() throws Exception {
        MapStore store = scoredStore();
        // Lane C writes both copies with the same timestamp (one `now`): the portfolio entry
        // for l2 at 200 and the practice.submissions.l2 entry at 200 are the SAME exercise.
        store.put("portfolio.v1", "{\"rubric\":[{\"id\":\"l2\",\"domain\":\"board\",\"at\":200,"
                + "\"observation\":4,\"interpretation\":6,\"falsification\":6,\"principle\":5,\"passed\":false},"
                + "{\"id\":\"t2\",\"domain\":\"board\",\"at\":200,"
                + "\"observation\":10,\"interpretation\":10,\"falsification\":10,\"principle\":10,\"passed\":true}]}");
        TrackFeedback.Model model = TrackFeedback.build(track(), store);
        // Observation mean stays (8 + 4) / 2 = 6.0: the l2 exercise counted once, not twice.
        // The t2 portfolio entry is ignored.
        assertEquals(6.0, model.weakest.mean, 0.001);
        assertEquals(2, model.weakest.attempts);
        assertEquals("l2", model.next.lessonId);

        // Portfolio-only: an entry with no submission copy still aggregates.
        MapStore portfolioOnly = new MapStore();
        portfolioOnly.put("mastery.l1", "2");
        portfolioOnly.put("quiz.l1", "4/5");
        portfolioOnly.put("portfolio.v1", "{\"rubric\":[{\"id\":\"l1\",\"domain\":\"board\",\"at\":100,"
                + "\"observation\":9,\"interpretation\":9,\"falsification\":9,\"principle\":9,\"passed\":true}]}");
        TrackFeedback.Model only = TrackFeedback.build(track(), portfolioOnly);
        assertTrue(only.hasEvidence);
        assertEquals(9.0, only.dimensions.get(0).mean, 0.001);
        assertEquals(1, only.withRubric);
    }

    @Test
    public void submissionExpandsToOneRecordPerLoopAxis() throws Exception {
        List<TrackFeedback.RubricRecord> records = TrackFeedback.fromPracticeSubmissions("l2", false,
                "[{\"module\":\"board\",\"passed\":false,\"assessedAt\":200,"
                        + "\"rubric\":{\"application\":6,\"specificity\":5,\"evidence\":4,\"reflection\":6}},"
                        + "{\"module\":\"board\",\"passed\":false,\"assessedAt\":201}]", null);
        assertEquals(4, records.size());
        for (TrackFeedback.RubricRecord r : records) {
            assertEquals("l2", r.lessonId);
            assertFalse(r.trackLevel);
            assertEquals("practice", r.source);
        }
        // Stored keys map back to loop axes, in DIMENSIONS order.
        assertEquals("observation", records.get(0).competency);
        assertEquals(4.0, records.get(0).score, 0.001);
        assertFalse(records.get(0).passed);
        assertEquals("interpretation", records.get(1).competency);
        assertEquals(6.0, records.get(1).score, 0.001);
        // The entry without a rubric object contributes nothing — never a zero-filled record.
        assertTrue(TrackFeedback.fromPracticeSubmissions("l9", false, "not json", null).isEmpty());
    }

    @Test
    public void noEvidenceStartsWithFirstLessonKnowledgeCheck() throws Exception {
        MapStore store = new MapStore();
        TrackFeedback.Model model = TrackFeedback.build(track(), store);
        assertFalse(model.hasEvidence);
        assertNull(model.weakest);
        assertEquals("l1", model.next.lessonId);
        assertEquals("quiz", model.next.action);
        assertEquals("", model.next.competencyKey);
        assertTrue(model.summaryLine.contains("No rubric scores yet"));
        for (TrackFeedback.Dimension dim : model.dimensions) assertFalse(dim.hasEvidence);
    }

    @Test
    public void jsonNullLessonNameFallsBackToLessonId() throws Exception {
        JSONObject track = new JSONObject("{\"id\":\"t1\",\"num\":1,\"name\":\"Test Track\",\"stage\":\"Foundation\","
                + "\"lessons\":[{\"id\":\"l1\",\"name\":null},{\"id\":\"l2\",\"name\":\"Second\"}]}");
        TrackFeedback.Model model = TrackFeedback.build(track, new MapStore());
        assertEquals("l1", model.next.lessonId);
        // Android's optString coerces a JSON null to the literal string "null"; the
        // null-safe read must fall back to the lesson id instead, so the next step
        // never displays "null" as the lesson name.
        assertEquals("l1", model.next.lessonName);
    }

    @Test
    public void completeTrackRevisitsWeakestLesson() throws Exception {
        MapStore store = scoredStore();
        store.put("mastery.l1", "2");
        store.put("mastery.l2", "2");
        store.put("mastery.l3", "3");
        store.put("mastery.l4", "2");
        TrackFeedback.Model model = TrackFeedback.build(track(), store);
        assertTrue(model.trackComplete);
        assertTrue(model.next.trackComplete);
        assertEquals("revisit", model.next.action);
        // l2 has the lowest mean latest rubric score ((6+5+4+6)/4 = 5.25 vs l1's 7.5).
        assertEquals("l2", model.next.lessonId);
        assertTrue(model.next.reason.contains("Every lesson is Proficient or higher"));
    }

    @Test
    public void latestScorePerLessonWinsAndOutOfRangeIsSkipped() throws Exception {
        MapStore store = new MapStore();
        store.put("mastery.l1", "2");
        store.put("quiz.l1", "5/5");
        store.put("practice.submissions.l1",
                "[{\"module\":\"board\",\"passed\":false,\"assessedAt\":100,"
                        + "\"rubric\":{\"application\":2,\"specificity\":2,\"evidence\":2,\"reflection\":2}},"
                        + "{\"module\":\"board\",\"passed\":true,\"assessedAt\":200,"
                        + "\"rubric\":{\"application\":9,\"specificity\":9,\"evidence\":9,\"reflection\":9}},"
                        + "{\"module\":\"board\",\"passed\":true,\"assessedAt\":300,"
                        + "\"rubric\":{\"application\":99,\"specificity\":-1,\"evidence\":9,\"reflection\":9}}]");
        TrackFeedback.Model model = TrackFeedback.build(track(), store);
        // Only the newest in-range score per axis counts: the 99 / -1 attempts are skipped,
        // so Observation/Interpretation stay at 9 from the assessedAt=200 attempt.
        assertEquals(9.0, model.dimensions.get(0).mean, 0.001);
        assertEquals(1, model.withRubric);
    }

    private static TrackFeedback.RubricRecord record(String lessonId, String competency,
            double score, long at) {
        TrackFeedback.RubricRecord r = new TrackFeedback.RubricRecord();
        r.lessonId = lessonId;
        r.trackLevel = false;
        r.competency = competency;
        r.score = score;
        r.passed = score >= TrackFeedback.passThreshold(competency);
        r.assessedAt = at;
        r.module = "board";
        r.source = "portfolio";
        return r;
    }
}
