package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Scoring lane (#3a): the deterministic rubric checks a written lesson response
 * against the lesson's own material — situation, teaching points, decision
 * protocol, practical task — with no endpoint and no LLM. A missing lesson
 * part fails its check rather than passing vacuously.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScoringDeterministicRubricTest {

    private static JSONObject lesson() throws Exception {
        JSONObject lesson = new JSONObject();
        lesson.put("title", "Gegenpressing");
        JSONObject scene = new JSONObject();
        scene.put("read", "Der Gegner baut über den Torwart auf und sucht den Sechser zwischen den Linien.");
        lesson.put("situationScene", scene);
        lesson.put("teachingPoints", new JSONArray()
                .put("Gegenpressing nach Ballverlust in den ersten Sekunden")
                .put("Restverteidigung hinter dem Ball"));
        JSONObject professional = new JSONObject();
        professional.put("decisionProtocol", new JSONArray()
                .put("Ersten Passweg zustellen")
                .put("Nächsten Spieler decken"));
        lesson.put("professional", professional);
        lesson.put("practicalTask", "Schreibe drei Auslöser für das Gegenpressing auf");
        lesson.put("apply", new JSONArray().put("Wende die Auslöser im nächsten Training an"));
        return lesson;
    }

    @Test public void fullAnswerScoresFour() throws Exception {
        String answer = "Der Gegner baut über den Torwart auf. Nach dem Ballverlust greifen wir in den "
                + "ersten Sekunden an, stellen den ersten Passweg zu und halten die Restverteidigung "
                + "hinter dem Ball. Die Auslöser dafür schreibe ich auf.";
        assertEquals(4, DeterministicRubric.score(lesson(), answer));
    }

    @Test public void offTopicAnswerScoresZero() throws Exception {
        assertEquals(0, DeterministicRubric.score(lesson(),
                "I liked the session and the weather was nice for running laps."));
    }

    @Test public void emptyAnswerAndNullLessonScoreZero() throws Exception {
        assertEquals(0, DeterministicRubric.score(lesson(), ""));
        assertEquals(0, DeterministicRubric.score(lesson(), "   "));
        assertEquals(0, DeterministicRubric.score(lesson(), null));
        assertEquals(0, DeterministicRubric.score(null, "Gegenpressing nach Ballverlust"));
    }

    @Test public void missingLessonPartsFailTheirCheck() throws Exception {
        JSONObject bare = new JSONObject();
        JSONObject scene = new JSONObject();
        scene.put("read", "Der Gegner baut über den Torwart auf.");
        bare.put("situationScene", scene);
        // No teachingPoints, no professional block, no practicalTask/apply:
        // only the situation check and the action-verb fallback can pass.
        assertEquals(2, DeterministicRubric.score(bare,
                "Der Gegner baut über den Torwart auf, also pressen wir sofort."));
        assertEquals(1, DeterministicRubric.score(bare,
                "Der Gegner baut über den Torwart auf und spielt lange Bälle."));
    }

    @Test public void actionFallbackNeedsARealVerb() throws Exception {
        JSONObject bare = new JSONObject();
        bare.put("situationScene", new JSONObject().put("read", "Something unrelated here."));
        assertEquals(0, DeterministicRubric.score(bare, "The session was interesting and fun."));
        assertEquals(1, DeterministicRubric.score(bare, "We will press after losing the ball."));
    }

    @Test public void contentWordsDropStopwordsAndShortWords() {
        java.util.Set<String> words = DeterministicRubric.contentWords("Der Ball und die Spieler laufen schnell");
        assertTrue(words.contains("ball"));
        assertTrue(words.contains("spieler"));
        assertTrue(words.contains("schnell"));
        assertTrue(!words.contains("der"));
        assertTrue(!words.contains("und"));
        assertTrue(!words.contains("die"));
    }
}
