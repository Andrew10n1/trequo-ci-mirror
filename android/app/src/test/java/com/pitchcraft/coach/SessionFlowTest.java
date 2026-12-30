package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionFlowTest {
    static final String LESSON = "{\"title\":\"Pressing triggers\",\"outcome\":\"Press on the trigger.\","
            + "\"teachingPoints\":[\"p1\",\"p2\"],\"transferChallenge\":\"Try it in a 4v4.\","
            + "\"scenes\":[{\"cap\":\"See the pass\",\"read\":\"Slow pass.\"}],"
            + "\"quiz\":[{\"q\":\"When do you press?\",\"opts\":[\"Never\",\"On a slow pass\"],\"correct\":1,\"why\":\"Slow pass.\"},"
            + "{\"q\":\"Recall q\",\"opts\":[\"A\",\"B\"],\"correct\":0,\"why\":\"Because A.\"}]}";
    static final String SCENARIO = "{\"id\":\"s1\",\"title\":\"Goal kick\",\"setup\":\"Setup.\",\"question\":\"Press?\","
            + "\"options\":[{\"t\":\"Press\",\"v\":\"strong\",\"why\":\"Trigger.\",\"cost\":\"Energy.\"},"
            + "{\"t\":\"Hold\",\"v\":\"defensible\",\"why\":\"Safe.\",\"cost\":\"\"}]}";

    static DailySession.Item item(String kind, String lesson, String scenario) {
        DailySession.Item i = new DailySession.Item();
        i.kind = kind;
        i.lessonId = lesson;
        i.scenarioId = scenario;
        i.title = kind;
        i.estMinutes = 4;
        return i;
    }

    static SessionFlow.Content content() {
        return new SessionFlow.Content() {
            public JSONObject lesson(String id) {
                try { return "L1".equals(id) ? new JSONObject(LESSON) : null; } catch (Exception e) { return null; }
            }

            public JSONObject scenario(String id) {
                try { return "s1".equals(id) ? new JSONObject(SCENARIO) : null; } catch (Exception e) { return null; }
            }
        };
    }

    static SessionFlow full() {
        List<DailySession.Item> items = new ArrayList<>();
        items.add(item(DailySession.KIND_LESSON, "L1", ""));
        items.add(item(DailySession.KIND_DUE, "L1", ""));
        items.add(item(DailySession.KIND_DECISION, "", "s1"));
        DailySession.Item drill = item(DailySession.KIND_TACTICS, "", "");
        drill.route = "board";
        items.add(drill);
        return SessionFlow.build(items, content(), 15, "Next lesson");
    }

    @Test
    public void cardOrderIsCoverLessonPartsRecallDecisionDrillReflectionReturn() {
        SessionFlow f = full();
        assertEquals(SessionFlow.Kind.COVER, f.get(0).kind);
        assertEquals(SessionSteps.Part.VISUAL, f.get(1).part);
        assertEquals(SessionSteps.Part.TRANSFER, f.get(5).part);
        assertEquals(SessionFlow.Kind.RECALL, f.get(6).kind);
        assertEquals(SessionFlow.Kind.DECISION, f.get(7).kind);
        assertEquals(SessionFlow.Kind.DRILL, f.get(8).kind);
        assertEquals(SessionFlow.Kind.REFLECTION, f.get(9).kind);
        assertEquals(SessionFlow.Kind.RETURN, f.get(10).kind);
        assertEquals("press", f.get(1).scene);
    }

    @Test
    public void feedbackStaysLockedUntilCommitIsAnswered() {
        SessionFlow f = full();
        assertTrue(f.isLocked(4));
        f.next(); f.next(); f.next(); // cover -> visual -> guided -> commit
        assertEquals(SessionSteps.Part.COMMIT, f.current().part);
        assertFalse("commit must be answered first", f.canNext());
        assertTrue(f.answer(3, 0));
        assertFalse(f.isLocked(4));
        assertTrue(f.canNext());
        assertFalse("answer is final", f.answer(3, 1));
        assertFalse(f.isCorrect(3));
    }

    @Test
    public void timedDecisionTimesOutAndEvidenceCounts() {
        SessionFlow f = full();
        assertTrue(f.timeOut(7));
        assertEquals(SessionFlow.TIMED_OUT, f.choiceAt(7));
        assertFalse(f.timeOut(7));
        assertEquals(1, f.evidenceEarned());
        assertTrue(f.answer(6, 0));
        assertEquals(1, f.correctCount());
        assertEquals(2, f.evidenceEarned());
        assertTrue(f.evidenceLine().contains("1 recall"));
        assertEquals(8, f.evidencePossible());
    }

    @Test
    public void missingContentGivesPlainCardsNotCrashes() {
        List<DailySession.Item> items = new ArrayList<>();
        items.add(item(DailySession.KIND_LESSON, "nope", ""));
        items.add(item(DailySession.KIND_DECISION, "", "gone"));
        SessionFlow f = SessionFlow.build(items, content(), 10, "");
        assertEquals(9, f.size());
        assertFalse(f.get(1).lessonKnown);
        assertTrue(f.get(1).body.contains("not available"));
        assertFalse(f.get(6).isQuestion());
        assertTrue(f.markDone(6));
        assertNotNull(SessionFlow.build(null, null, 10, null));
    }

    @Test
    public void reflectionNeedsAFeelBeforeMovingOn() {
        SessionFlow f = SessionFlow.build(null, null, 10, "");
        f.next();
        assertEquals(SessionFlow.Kind.REFLECTION, f.current().kind);
        assertFalse(f.canNext());
        f.setFeel(1);
        assertTrue(f.next());
        assertEquals(SessionFlow.Kind.RETURN, f.current().kind);
        assertFalse(f.back());
    }

    @Test
    public void sceneThemesPickByWords() {
        assertEquals("press", SceneThemes.forText("Pressing triggers"));
        assertEquals("overload", SceneThemes.forText("Overloads & combination"));
        assertEquals("build", SceneThemes.forText(null));
    }
}
