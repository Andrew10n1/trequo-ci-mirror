package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Lane 6: graded assignments, mastery map, Coach K feedback prompt. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Lane6GradedCoursesTest {

    private static KeyValueStore mapStore() {
        Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            public String get(String key, String fallback) {
                return map.getOrDefault(key, fallback);
            }
            public void put(String key, String value) {
                map.put(key, value);
            }
        };
    }

    private static String artefact(int chars) {
        StringBuilder sb = new StringBuilder();
        while (sb.length() < chars) sb.append("Evidence at 12:30, decision, next step. ");
        return sb.substring(0, chars);
    }

    @Test
    public void everyTrackGetsADeterministicAssignment() {
        GradedAssignment.Assignment a =
                GradedAssignment.forTrack("t9", "Foundation", 9, "Portfolio capstone");
        GradedAssignment.Assignment b =
                GradedAssignment.forTrack("t9", "Foundation", 9, "Portfolio capstone");
        assertEquals(a.kind, b.kind);
        assertTrue(a.brief(false).contains("Portfolio capstone")); // verbatim
        assertTrue(a.brief(true).contains("Wortlaut"));
        // Neighbouring tracks demand different artefact shapes.
        assertFalse(GradedAssignment.forTrack("t1", "One", 1, "").kind
                == GradedAssignment.forTrack("t2", "Two", 2, "").kind);
    }

    @Test
    public void gradeIsRefusedUntilArtefactAndRubricExist() {
        GradedAssignment.Submission sub = new GradedAssignment.Submission();
        assertEquals(-1, sub.percent());
        assertFalse(sub.missing(false).isEmpty());
        sub.artefact = artefact(GradedAssignment.MIN_ARTEFACT_CHARS + 40);
        assertEquals(-1, sub.percent()); // rubric still open
        sub.scores[0] = 3;
        sub.scores[1] = 2;
        sub.scores[2] = 2;
        assertEquals(-1, sub.percent());
        sub.scores[3] = 1; // 8/12
        assertEquals(67, sub.percent());
        assertEquals("Secure", sub.band(false));
        assertTrue(sub.gradeLine(false).contains("Self-graded"));
        assertTrue(sub.gradeLine(false).contains("No human mentor"));
        assertTrue(sub.gradeLine(true).contains("Kein menschlicher Mentor"));
    }

    @Test
    public void submissionRoundTripsThroughStore() {
        KeyValueStore kv = mapStore();
        GradedAssignment.Submission sub = new GradedAssignment.Submission();
        sub.artefact = artefact(400);
        sub.scores[0] = 2;
        sub.coachKReply = "Strength: ...";
        sub.submissions = 2;
        assertTrue(GradedAssignment.save(kv, "t3", sub));
        GradedAssignment.Submission loaded = GradedAssignment.load(kv, "t3");
        assertEquals(sub.artefact, loaded.artefact);
        assertEquals(2, loaded.scores[0]);
        assertEquals(-1, loaded.scores[1]);
        assertEquals("Strength: ...", loaded.coachKReply);
        assertEquals(2, loaded.submissions);
    }

    @Test
    public void masteryMapKeepsSourcesSeparateAndHonest() {
        List<String[]> quiz = Arrays.asList(
                new String[]{"l1#0", "l1", "1"}, new String[]{"l1#0", "l1", "1"},
                new String[]{"l1#1", "l1", "0"}, new String[]{"l1#1", "l1", "1"});
        MasteryMap.Map map = MasteryMap.of(
                MasteryMap.quiz(quiz),
                MasteryMap.predict(Arrays.asList("matched", "partly", "missed", "bogus")),
                MasteryMap.artefact(new GradedAssignment.Submission()));
        assertEquals(2, map.scoredSources());
        assertEquals(MasteryMap.Confidence.THIN, map.confidence()); // <10 outcomes
        String joined = String.join("\n", map.lines(false));
        assertTrue(joined.contains("Quiz recall: 75% (n=4)"));
        assertTrue(joined.contains("Predict (self-reported): 50% (n=3)"));
        assertTrue(joined.contains("not enough evidence"));
        assertTrue(joined.contains("not fitted mastery"));
        assertEquals(MasteryMap.Source.PREDICT, map.weakest().source);
        assertEquals(MasteryMap.Source.ARTEFACT, map.firstGap().source);
        assertTrue(String.join("\n", map.lines(true)).contains("Selbstauskunft"));
    }

    @Test
    public void masteryMapRefusesScoresFromTooLittleEvidence() {
        MasteryMap.Map empty = MasteryMap.of(
                MasteryMap.quiz(Collections.<String[]>emptyList()),
                MasteryMap.predict(Arrays.asList("matched")),
                MasteryMap.artefact(null));
        assertEquals(0, empty.scoredSources());
        assertEquals(MasteryMap.Confidence.NONE, empty.confidence());
        assertTrue(empty.confidenceLine(false).contains("No evidence yet"));
    }

    @Test
    public void coachKPromptIsMentorStyleButNeverAHumanOrCredential() {
        GradedAssignment.Assignment assignment =
                GradedAssignment.forTrack("t10", "UEFA B", 10, "");
        GradedAssignment.Submission sub = new GradedAssignment.Submission();
        sub.artefact = artefact(600);
        sub.scores[0] = 3;
        sub.scores[1] = 1;
        sub.scores[2] = 2;
        sub.scores[3] = 2;
        String en = CoachKFeedbackPrompt.build(assignment, sub, false);
        assertTrue(en.contains("not a human mentor or assessor"));
        assertTrue(en.contains("no grade and no credential"));
        assertTrue(en.contains("Evidence: 3/3"));
        assertTrue(en.contains("Challenge every self-score"));
        assertTrue(en.contains("Invent no evidence"));
        String de = CoachKFeedbackPrompt.build(assignment, sub, true);
        assertTrue(de.contains("kein menschlicher Mentor"));
        assertTrue(de.contains("Antworte auf Deutsch"));
        assertTrue(de.contains("Belege: 3/3"));
    }
}
