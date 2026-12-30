package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Lane 6: B/A runtime migration overlay + vocabulary inserts + quiz difficulty. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LicenceMigrationOverlayTest {

    private static JSONObject root() throws Exception {
        JSONObject lessons = new JSONObject();
        lessons.put("l3-1", new JSONObject().put("title", "Legacy B candidate").put("track", "t3"));
        lessons.put("l6-1", new JSONObject().put("title", "Legacy A candidate").put("track", "t6"));
        lessons.put("b-01", new JSONObject().put("title", "B new").put("track", "t10"));
        JSONArray tracks = new JSONArray()
                .put(new JSONObject().put("id", "t3").put("lessons", new JSONArray()
                        .put(new JSONObject().put("id", "l3-1").put("name", "Legacy B candidate"))))
                .put(new JSONObject().put("id", "t6").put("lessons", new JSONArray()
                        .put(new JSONObject().put("id", "l6-1").put("name", "Legacy A candidate"))))
                .put(new JSONObject().put("id", "t10").put("lessons", new JSONArray()
                        .put(new JSONObject().put("id", "b-01").put("name", "B new"))))
                .put(new JSONObject().put("id", "t11").put("lessons", new JSONArray()));
        return new JSONObject().put("tracks", tracks).put("lessons", lessons);
    }

    private static int stubCount(JSONObject root, String trackId) {
        JSONArray tracks = root.optJSONArray("tracks");
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            if (trackId.equals(t.optString("id"))) return t.optJSONArray("lessons").length();
        }
        return -1;
    }

    @Test
    public void movesMappedLessonsExactlyOnceAndIsIdempotent() throws Exception {
        JSONObject root = root();
        JSONObject migration = new JSONObject().put("moves", new JSONObject()
                .put("t10", new JSONArray().put("l3-1").put("b-01").put("missing-id"))
                .put("t11", new JSONArray().put("l6-1")));
        LicenceMigrationOverlay.Counts c = LicenceMigrationOverlay.apply(root, migration, null);
        assertEquals(1, c.movedToB);
        assertEquals(1, c.movedToA);
        assertEquals(1, c.alreadyPlaced);
        assertEquals(1, c.unknownIds);
        assertEquals(0, stubCount(root, "t3"));
        assertEquals(2, stubCount(root, "t10"));
        assertEquals(1, stubCount(root, "t11"));
        assertEquals("t10", root.optJSONObject("lessons").optJSONObject("l3-1").optString("track"));
        LicenceMigrationOverlay.Counts again = LicenceMigrationOverlay.apply(root, migration, null);
        assertEquals(0, again.movedToB + again.movedToA);
        assertEquals(2, stubCount(root, "t10"));
    }

    /**
     * Sequential gates follow post-migration order: l2-5 stayed in t2 and
     * must not wait on l2-4 (moved to later track t10); the moved stub
     * keeps its explicit gate, recomputed after b-01 in t10. Authored
     * licence prerequisites are untouched.
     */
    @Test
    public void sequentialPrerequisitesRecomputedAfterMove() throws Exception {
        String basis = "sequential-in-track (explicit 2026-12-22; was LessonGate fallback)";
        JSONObject lessons = new JSONObject()
                .put("l2-4", new JSONObject().put("title", "Moved").put("track", "t2"))
                .put("l2-5", new JSONObject().put("title", "Stayed").put("track", "t2"))
                .put("b-01", new JSONObject().put("title", "B new").put("track", "t10"));
        JSONArray tracks = new JSONArray()
                .put(new JSONObject().put("id", "t2").put("lessons", new JSONArray()
                        .put(new JSONObject().put("id", "l2-4").put("name", "Moved")
                                .put("prerequisites", new JSONArray().put("l2-3"))
                                .put("prerequisiteBasis", basis))
                        .put(new JSONObject().put("id", "l2-5").put("name", "Stayed")
                                .put("prerequisites", new JSONArray().put("l2-4"))
                                .put("prerequisiteBasis", basis))))
                .put(new JSONObject().put("id", "t10").put("lessons", new JSONArray()
                        .put(new JSONObject().put("id", "b-01").put("name", "B new")
                                .put("prerequisites", new JSONArray().put("f-01")))))
                .put(new JSONObject().put("id", "t11").put("lessons", new JSONArray()));
        JSONObject root = new JSONObject().put("tracks", tracks).put("lessons", lessons);
        JSONObject migration = new JSONObject().put("moves", new JSONObject()
                .put("t10", new JSONArray().put("l2-4"))
                .put("t11", new JSONArray()));
        LicenceMigrationOverlay.apply(root, migration, null);
        JSONObject t2First = tracks.getJSONObject(0).getJSONArray("lessons").getJSONObject(0);
        assertEquals("l2-5", t2First.getString("id"));
        assertEquals("first remaining lesson is open", 0,
                t2First.getJSONArray("prerequisites").length());
        JSONArray t10 = tracks.getJSONObject(1).getJSONArray("lessons");
        assertEquals("authored licence gate untouched", "f-01",
                t10.getJSONObject(0).getJSONArray("prerequisites").getString(0));
        JSONObject moved = t10.getJSONObject(1);
        assertEquals("l2-4", moved.getString("id"));
        assertEquals("moved stub keeps explicit gate, after b-01", "b-01",
                moved.getJSONArray("prerequisites").getString(0));
        assertEquals(basis, moved.getString("prerequisiteBasis"));
        // Idempotent: second apply recomputes the same gates.
        LicenceMigrationOverlay.apply(root, migration, null);
        assertEquals("b-01", t10.getJSONObject(1)
                .getJSONArray("prerequisites").getString(0));
        assertEquals(0, t2First.getJSONArray("prerequisites").length());
    }

    @Test
    public void emptyMappingIsNoOp() throws Exception {
        JSONObject root = root();
        JSONObject migration = new JSONObject().put("moves", new JSONObject()
                .put("t10", new JSONArray()).put("t11", new JSONArray()));
        LicenceMigrationOverlay.Counts c = LicenceMigrationOverlay.apply(root, migration, null);
        assertEquals(0, c.movedToB + c.movedToA + c.unknownIds);
        assertEquals(1, stubCount(root, "t10"));
    }

    @Test
    public void vocabularyInsertsAttachOnce() throws Exception {
        JSONObject root = root();
        JSONObject vocab = new JSONObject().put("inserts", new JSONArray().put(new JSONObject()
                .put("term", "Gegenpressing").put("en", "counterpressing")
                .put("de", "DE text").put("enText", "EN text")
                .put("lessons", new JSONArray().put("b-01").put("nope"))));
        assertEquals(1, LicenceMigrationOverlay.apply(root, null, vocab).vocabularyLessons);
        LicenceMigrationOverlay.apply(root, null, vocab);
        JSONObject lesson = root.optJSONObject("lessons").optJSONObject("b-01");
        assertEquals(1, lesson.optJSONArray("keyTerms").length());
        assertEquals(1, lesson.optJSONArray("vocabularyNotes").length());
    }

    @Test
    public void quizDifficultyDefaultsAuthoredWinsAndFilter() throws Exception {
        JSONObject recall = new JSONObject().put("opts", new JSONArray().put("Yes").put("No"));
        assertEquals(1, QuizDifficulty.of(recall, "C"));
        assertEquals(4, QuizDifficulty.of(recall, "Pro"));
        JSONObject scenario = new JSONObject().put("q", "It is the seventy eighth minute, the score is level, your full-back is isolated against two attackers and the nearest midfielder is ten metres away: what is the first decision you make now?").put("opts", new JSONArray()
                .put("Press the full-back immediately while the winger screens the inside pass")
                .put("Drop the whole block to the edge of the box and wait"));
        assertEquals(4, QuizDifficulty.of(scenario, "A"));
        assertEquals(5, QuizDifficulty.of(scenario, "Pro"));
        JSONObject authored = new JSONObject().put("difficulty", 2);
        assertEquals(2, QuizDifficulty.of(authored, "Pro"));
        assertTrue(QuizDifficulty.matches(scenario, "A", 4, 5));
        assertFalse(QuizDifficulty.matches(recall, "C", 3, 0));
    }
}
