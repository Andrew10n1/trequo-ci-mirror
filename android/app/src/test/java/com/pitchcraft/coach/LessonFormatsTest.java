package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Formats come from usable data, not from a field being present. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonFormatsTest {
    private static JSONObject scene(String entity) throws Exception {
        return new JSONObject("{\"cap\":\"c\",\"anim\":{\"entities\":[" + entity + "]}}");
    }

    @Test public void emptyOrUndrawableScenesAreNotADiagram() throws Exception {
        assertFalse(LessonFormats.hasDrawnScene(new JSONArray()));
        assertFalse("label only", LessonFormats.hasDrawnScene(new JSONArray().put(scene("{\"type\":\"label\",\"at\":[1,2],\"text\":\"x\"}"))));
        assertFalse("arc and ring are not drawn", LessonFormats.hasDrawnScene(new JSONArray().put(scene("{\"type\":\"arc\",\"arc\":[1,2,3,\"left\"]},{\"type\":\"ring\",\"ring\":[1,2,3]}"))));
        assertFalse("player without a point", LessonFormats.hasDrawnScene(new JSONArray().put(scene("{\"type\":\"player\",\"path\":[]}"))));
        assertTrue(LessonFormats.hasDrawnScene(new JSONArray().put(scene("{\"type\":\"player\",\"path\":[[3,4],[5,6]]}"))));
        assertTrue(LessonFormats.hasDrawnScene(new JSONArray().put(scene("{\"type\":\"zone\",\"rect\":[2,8,44,48]}"))));
    }

    @Test public void flowAndTextOnlyScenes() throws Exception {
        JSONObject flow = new JSONObject("{\"cap\":\"c\",\"diagram\":{\"nodes\":[{\"x\":2,\"y\":22,\"w\":20,\"h\":16,\"title\":\"A\"}]}}");
        assertTrue(LessonFormats.hasDrawnScene(new JSONArray().put(flow)));
        JSONObject empty = new JSONObject("{\"cap\":\"c\",\"diagram\":{\"nodes\":[{\"x\":2,\"y\":2,\"w\":0,\"h\":0}]}}");
        assertFalse(LessonFormats.hasDrawnScene(new JSONArray().put(empty)));
        JSONObject text = new JSONObject("{\"cap\":\"c\",\"read\":\"Some text.\"}");
        assertFalse(LessonFormats.hasDrawnScene(new JSONArray().put(text)));
        assertTrue("text-only scenes are still a story", LessonFormats.hasStory(new JSONArray().put(text)));
        assertFalse(LessonFormats.hasStory(new JSONArray().put(new JSONObject("{\"cap\":\"c\"}"))));
    }

    @Test public void quizNeedsTextOptionsAndACorrectIndexThatPointsAtOne() throws Exception {
        assertFalse(LessonFormats.hasUsableQuiz(new JSONArray("[{\"q\":\"Q\",\"opts\":[\"a\",\"b\"]}]")));
        assertFalse(LessonFormats.hasUsableQuiz(new JSONArray("[{\"q\":\"Q\",\"opts\":[\"a\",\"b\"],\"correct\":2}]")));
        assertFalse(LessonFormats.hasUsableQuiz(new JSONArray("[{\"q\":\"Q\",\"opts\":[\"a\",\" \"],\"correct\":0}]")));
        assertFalse(LessonFormats.hasUsableQuiz(new JSONArray("[{\"q\":\"\",\"opts\":[\"a\",\"b\"],\"correct\":0}]")));
        assertTrue(LessonFormats.hasUsableQuiz(new JSONArray("[{\"q\":\"Q\",\"opts\":[\"a\",\"b\"],\"correct\":1}]")));
    }

    @Test public void formatsFollowTheDataForEveryLesson() throws Exception {
        CurriculumRepository repo = new CurriculumRepository(androidx.test.core.app.ApplicationProvider.getApplicationContext());
        JSONArray tracks = repo.tracks();
        int withDiagram = 0, lessons = 0, withStory = 0, withQuiz = 0, legacy = 0, legacyDiagram = 0;
        for (int t = 0; t < tracks.length(); t++) {
            JSONArray ls = tracks.getJSONObject(t).getJSONArray("lessons");
            for (int i = 0; i < ls.length(); i++) {
                JSONObject lesson = repo.lesson(ls.getJSONObject(i).getString("id"));
                java.util.List<String> f = LessonFormats.of(lesson);
                lessons++;
                assertEquals(f.toString(), f.contains(LessonFormats.QUIZ), LessonFormats.hasUsableQuiz(lesson.optJSONArray("quiz")));
                if (f.contains(LessonFormats.DIAGRAM)) assertTrue(f.contains(LessonFormats.STORY));
                assertEquals(f.contains(LessonFormats.TASK), !lesson.optString("practicalTask", "").trim().isEmpty());
                if (f.contains(LessonFormats.STORY)) withStory++;
                // Legacy lessons are the original "l*" curriculum; the UEFA pathway lessons (f-, b-, a-, p-) draw
                // generated box-and-arrow diagrams from content/scene-diagrams.json.
                boolean isLegacy = ls.getJSONObject(i).getString("id").startsWith("l");
                if (isLegacy) { legacy++; if (f.contains(LessonFormats.DIAGRAM)) legacyDiagram++; }
                if (f.contains(LessonFormats.DIAGRAM)) withDiagram++;
                if (f.contains(LessonFormats.QUIZ)) withQuiz++;
            }
        }
        System.out.println("FORMATS lessons=" + lessons + " story=" + withStory + " quiz=" + withQuiz);
        assertEquals("every lesson of every track is checked", repo.lessonCount(), lessons);
        assertEquals("338 legacy l-lessons listed alongside the 232 licence lessons (570 set)", 338, legacy);
        assertEquals("every original lesson has a drawn scene (entities, nodes or week)", legacy, legacyDiagram);
        assertEquals("every lesson, old and new, opens in story mode", lessons, withStory);
        assertEquals("visual-only learning: every lesson, old and new, has a drawn scene", lessons, withDiagram);
        assertTrue("most lessons have a usable quiz", withQuiz >= lessons * 0.87);
        assertEquals(Arrays.asList("Diagram", "Story"), LessonFormats.of(new JSONObject().put("scenes", new JSONArray().put(scene("{\"type\":\"ball\",\"path\":[[1,2]]}")))));
    }
}
