package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Mission-mode diff/rubric logic (lane 5, 12 Dec 2026). Pure logic; runner per repo pattern. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionMissionTest {

    private static SessionMission.Attempt attempt() {
        SessionMission.Attempt a = new SessionMission.Attempt();
        a.ladderId = "game-correct-replay";
        a.constraint = "Goal counts only if regain reaches final third in 8 seconds";
        a.predictedBehaviour = "Nearest players offer forward option after every regain";
        a.successCriteria = "Count regains becoming final-third entries: at least 6";
        return a;
    }

    @Test public void validateRequiresSuccessCriteria() {
        SessionMission.Attempt a = attempt();
        assertEquals("", SessionMission.validate(a));
        a.successCriteria = "";
        assertTrue(SessionMission.validate(a).contains("required in mission mode"));
        a = attempt(); a.ladderId = "";
        assertFalse(SessionMission.validate(a).isEmpty());
    }

    @Test public void scaffoldFadesWithCount() {
        assertTrue(SessionMission.showWorkedExample(0));
        assertFalse(SessionMission.showWorkedExample(1));
        assertTrue(SessionMission.prompts(0).size() > SessionMission.prompts(1).size());
        assertTrue(SessionMission.prompts(1).size() > SessionMission.prompts(2).size());
        assertTrue(SessionMission.prompts(3).isEmpty());
        assertFalse(SessionMission.workedExample().isEmpty());
    }

    @Test public void diffMatchedShape() {
        List<SessionMission.DiffLine> d = SessionMission.diff(attempt(),
                Arrays.asList("activation", "game", "correct", "replay"),
                Arrays.asList("Ends in a representative game form."));
        assertTrue(d.get(0).matched);
        assertTrue(d.get(0).text.contains("matched"));
        assertTrue(d.get(d.size() - 1).text.contains("Coach's check (explanation)"));
    }

    @Test public void diffDifferingShapeExplainsWhy() {
        List<SessionMission.DiffLine> d = SessionMission.diff(attempt(),
                Arrays.asList("activation", "technique", "skill", "game"), null);
        assertFalse(d.get(0).matched);
        assertTrue(d.get(0).text.contains("differs"));
        assertTrue(d.get(0).text.contains("Why it matters"));
    }

    @Test public void vagueConstraintDiffers() {
        SessionMission.Attempt a = attempt();
        a.constraint = "Play better and faster please";
        List<SessionMission.DiffLine> d = SessionMission.diff(a,
                Arrays.asList("game", "correct", "replay"), null);
        boolean found = false;
        for (SessionMission.DiffLine l : d) if (!l.matched && l.text.contains("Constraint")) found = true;
        assertTrue(found);
    }

    @Test public void rubricCoherentAttemptPasses() {
        List<SessionMission.RubricLine> r = SessionMission.rubric(
                "We lose the ball after winning it, nobody offers a forward option after a regain",
                attempt(), Arrays.asList("game", "correct", "replay"));
        assertEquals(5, r.size());
        assertEquals(5, SessionMission.rubricPassed(r));
    }

    @Test public void rubricFlagsUnobservableAndNoGameEnd() {
        SessionMission.Attempt a = attempt();
        a.successCriteria = "It feels better and more confident overall";
        List<SessionMission.RubricLine> r = SessionMission.rubric(
                "forward option after regain", a, Arrays.asList("technique", "skill"));
        assertTrue(SessionMission.rubricPassed(r) < r.size());
    }

    @Test public void coachKPromptIsLabelledEstimateEntry() {
        String p = SessionMission.coachKPrompt("problem text here", attempt(),
                Arrays.asList("game", "correct", "replay"));
        assertTrue(p.contains("Coach K estimate"));
        assertTrue(p.contains("does not estimate"));
    }

    @Test public void evidenceFieldsCarryHonestyLabel() {
        assertTrue(SessionMission.evidenceInstruction(attempt(), 4, 5)
                .contains("not a coaching grade"));
        assertTrue(SessionMission.evidenceCheck(attempt()).contains("at least 6"));
    }
}
