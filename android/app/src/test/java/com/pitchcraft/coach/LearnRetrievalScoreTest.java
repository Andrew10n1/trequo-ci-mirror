package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnRetrievalScoreTest {
    @Test
    public void readsWellFormedScores() {
        assertArrayEquals(new int[]{3, 5}, LearnRetrieval.parseScore("3/5"));
        assertArrayEquals(new int[]{0, 4}, LearnRetrieval.parseScore(" 0 / 4 "));
    }

    @Test
    public void rejectsMissingEmptyAndMalformedScores() {
        assertNull(LearnRetrieval.parseScore(null));
        assertNull(LearnRetrieval.parseScore(""));
        assertNull(LearnRetrieval.parseScore("x/y"));
        assertNull(LearnRetrieval.parseScore("3"));
        assertNull(LearnRetrieval.parseScore("3/0"));
        assertNull(LearnRetrieval.parseScore("6/5"));
        assertNull(LearnRetrieval.parseScore("-1/5"));
        assertNull(LearnRetrieval.parseScore("1/2/3"));
    }

    @Test
    public void buildsOneSchedulableConceptPerQuizQuestionInStableOrder() throws Exception {
        org.json.JSONObject lessons = new org.json.JSONObject();
        lessons.put("b-track-early", lesson("B", "B question?"));
        org.json.JSONObject a = lesson("A", "A1 question?", "A2 question?");
        lessons.put("a-track-opening", a);
        java.util.List<RetrievalSchedule.Concept> concepts = LearnRetrieval.concepts(lessons);
        assertEquals(3, concepts.size());
        assertEquals("a-track-opening#0", concepts.get(0).id);
        assertEquals("a-track-opening#1", concepts.get(1).id);
        assertEquals("b-track-early#0", concepts.get(2).id);
        assertEquals("A", concepts.get(0).axis);
        assertEquals("A2 question?", concepts.get(1).prompt);
        assertEquals(1, concepts.get(1).answerIndex);
    }

    @Test
    public void skipsUnansweredQuizItemsAndNullInput() throws Exception {
        assertEquals(0, LearnRetrieval.concepts(null).size());
        org.json.JSONObject lessons = new org.json.JSONObject();
        org.json.JSONObject l = new org.json.JSONObject();
        l.put("track", "A");
        org.json.JSONArray quiz = new org.json.JSONArray();
        quiz.put(new org.json.JSONObject());
        l.put("quiz", quiz);
        lessons.put("x", l);
        assertEquals(0, LearnRetrieval.concepts(lessons).size());
    }

    @Test
    public void readsTheQuestionIndexOutOfAConceptId() {
        assertEquals(2, LearnRetrieval.questionIndex("lesson-a#2"));
        assertEquals(-1, LearnRetrieval.questionIndex("lesson-a"));
        assertEquals(-1, LearnRetrieval.questionIndex("lesson-a#"));
        assertEquals(-1, LearnRetrieval.questionIndex("lesson-a#x"));
        assertEquals(-1, LearnRetrieval.questionIndex(null));
    }

    private static org.json.JSONObject lesson(String track, String... questions) throws Exception {
        org.json.JSONObject l = new org.json.JSONObject();
        l.put("track", track);
        org.json.JSONArray quiz = new org.json.JSONArray();
        for (String q : questions) {
            org.json.JSONObject item = new org.json.JSONObject();
            item.put("q", q);
            item.put("opts", new org.json.JSONArray().put("a").put("b"));
            item.put("correct", 1);
            quiz.put(item);
        }
        l.put("quiz", quiz);
        return l;
    }
}
