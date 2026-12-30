package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Learn assessment round trip on a real lesson: answer every question, finish, check the stored score and mastery, reload the result. JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class LearnQuizRoundTripTest {
    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private static Button button(MainActivity a, String text) {
        List<View> all = new ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        // Lane A redo: options are lettered hairline rows ("A   <text>").
        for (View v : all) if (v instanceof Button && ((Button) v).getText().toString().endsWith(text)) return (Button) v;
        throw new AssertionError("no button: " + text);
    }

    /* Test updated to the redesign's icon-first quiz (19fec325 LearnHub.java:1157 progress "N / M",
     * :1211 "Verdict as a glyph (icon-first): check for correct, cross for review", :1221 the next
     * button is an arrow / check whose words are its content description "Next question" /
     * "Finish assessment"). The checks below read those forms; the stored score, mastery and
     * scored-once assertions are unchanged. */
    private static final String CORRECT = "✓  ", REVIEW = "×  ";

    private static Button next(MainActivity a, String description) {
        List<View> all = new ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v instanceof Button && description.contentEquals(v.getContentDescription())) return (Button) v;
        throw new AssertionError("no button described: " + description);
    }

    private static boolean hasText(MainActivity a, String part) {
        List<View> all = new ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v instanceof TextView && !(v instanceof Button) && ((TextView) v).getText().toString().contains(part)) return true;
        return false;
    }

    private static MainActivity startQuiz(String id) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        Method open = MainActivity.class.getDeclaredMethod("openLesson", String.class); open.setAccessible(true);
        open.invoke(a, id); ShadowLooper.idleMainLooper();
        a.lessonStep = 3; a.quizComplete = false; a.quizIndex = 0; a.quizRight = 0; a.quizAnswered = false;
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, "lesson"); ShadowLooper.idleMainLooper();
        return a;
    }

    private static JSONArray quiz(MainActivity a, String id) {
        return a.curriculum.lesson(id).optJSONArray("quiz");
    }

    @Test public void answerAllCorrectStoresScoreAndMastery() throws Exception {
        String id = "l4-27";
        MainActivity a = startQuiz(id);
        JSONArray quiz = quiz(a, id);
        assertTrue(quiz.length() > 0);
        for (int i = 0; i < quiz.length(); i++) {
            assertTrue("question " + (i + 1), hasText(a, (i + 1) + " / " + quiz.length()));
            JSONObject q = quiz.getJSONObject(i);
            button(a, q.getJSONArray("opts").getString(q.getInt("correct"))).performClick(); ShadowLooper.idleMainLooper();
            assertTrue("correct feedback " + (i + 1), hasText(a, CORRECT));
            next(a, i + 1 < quiz.length() ? "Next question" : "Finish assessment").performClick(); ShadowLooper.idleMainLooper();
        }
        assertEquals(quiz.length() + "/" + quiz.length(), a.store.get("quiz." + id, ""));
        assertTrue(a.store.getInt("mastery." + id, 0) >= 1);
        assertTrue(hasText(a, "Assessment complete"));
        assertTrue(hasText(a, quiz.length() + " / " + quiz.length()));
        // reload the result page from the store
        a.lessonStep = 4;
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, "lesson"); ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, quiz.length() + " / " + quiz.length()));
    }

    @Test public void wrongAnswerIsMarkedAndNotCounted() throws Exception {
        String id = "l4-27";
        MainActivity a = startQuiz(id);
        JSONArray quiz = quiz(a, id);
        JSONObject q = quiz.getJSONObject(0);
        int wrong = (q.getInt("correct") + 1) % q.getJSONArray("opts").length();
        button(a, q.getJSONArray("opts").getString(wrong)).performClick(); ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, REVIEW));
        assertEquals(0, a.quizRight);
        // a second tap on another option must not change the result
        button(a, q.getJSONArray("opts").getString(q.getInt("correct"))).performClick(); ShadowLooper.idleMainLooper();
        assertEquals(0, a.quizRight);
    }

    @Test public void restoredAnsweredQuestionShowsFeedbackAndTheWayOn() throws Exception {
        String id = "l4-27";
        MainActivity a = startQuiz(id);
        JSONArray quiz = quiz(a, id);
        JSONObject q = quiz.getJSONObject(0);
        int correct = q.getInt("correct");
        button(a, q.getJSONArray("opts").getString(correct)).performClick(); ShadowLooper.idleMainLooper();
        assertEquals(1, a.quizRight);

        // what onSaveInstanceState restores: answered, with the chosen option
        MainActivity b = startQuiz(id);
        b.quizAnswered = true;
        b.quizChoice = correct;
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(b, "lesson"); ShadowLooper.idleMainLooper();
        assertTrue("restored answer keeps its feedback", hasText(b, CORRECT));
        assertEquals("restoring must not score the answer again", 0, b.quizRight);
        next(b, "Next question").performClick(); ShadowLooper.idleMainLooper();
        assertEquals(1, b.quizIndex);
        assertTrue(hasText(b, "2 / " + quiz.length()));
    }
}
