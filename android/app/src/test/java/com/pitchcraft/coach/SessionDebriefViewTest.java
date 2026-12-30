package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane E (3 Dec 2026). Robolectric: SessionDebriefView.derive uses JSONObject/DecisionEngine.
 * Written, not run (no toolchain here).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionDebriefViewTest {
    private static JSONObject attempt(String verdict, String reading, int box) throws Exception {
        return new JSONObject()
                .put("verdict", verdict)
                .put("cueReading", reading)
                .put("box", box);
    }

    @Test
    public void strongDecisionDerivesItsVerdictAndRevisit() throws Exception {
        SessionDebriefView.Debrief d = SessionDebriefView.derive(
                attempt("strong", "complete", 2), "Goal kick, back pass to the full-back",
                null, 0, "", 1_700_000_000_000L);
        assertTrue(d.hasDecision);
        assertEquals("Strong fit", d.decisionVerdict);
        assertEquals("complete", d.decisionReading);
        // FLAGGED test bug (not a redesign decision): box 2 is 3 days in DecisionEngine.BOX_DAYS
        // {0, 1, 3, 7, 21} (DecisionEngine.java:35, unchanged since b93677ab); 7 days is box 3.
        assertTrue(d.decisionRevisit, d.decisionRevisit.contains("3 day"));
        assertFalse(d.sessionLabel.isEmpty());
        assertFalse(d.nextSessionLabel.isEmpty());
        assertNotEquals(d.sessionLabel, d.nextSessionLabel);
    }

    @Test
    public void debriefBelongsToItsSessionAndOpensTomorrow() throws Exception {
        long now = 1_700_000_000_000L;
        SessionDebriefView.Debrief d = SessionDebriefView.derive(null, "", null, 0, "", now);
        assertEquals(DecisionTrainerScreen.sessionLabel(now), d.sessionLabel);
        assertEquals(DecisionTrainerScreen.sessionLabel(now + 24L * 60 * 60 * 1000), d.nextSessionLabel);
        assertTrue(DecisionTrainerScreen.sessionKey(now).startsWith("session:2023-11-1"));
    }

    @Test
    public void emptyDeriveNamesARealNextActionInsteadOfInventingOne() {
        SessionDebriefView.Debrief d = SessionDebriefView.derive(null, "", null, 0, "", System.currentTimeMillis());
        assertFalse(d.hasDecision);
        assertFalse(d.hasPractice);
        assertFalse(d.nextStep.isEmpty());
        assertTrue(d.nextStep.contains("pressing trigger"));
    }

    @Test
    public void dueCountBecomesTheNextStepWhenNothingElseIsSet() {
        SessionDebriefView.Debrief d = SessionDebriefView.derive(null, "", null, 3, "", System.currentTimeMillis());
        assertEquals(3, d.dueCount);
        assertTrue(d.nextStep.contains("3 review"));
    }

    @Test
    public void outOfRangeBoxIsClampedNeverCrashes() throws Exception {
        SessionDebriefView.Debrief d = SessionDebriefView.derive(
                attempt("defensible", "partial", 99), "A scenario", null, 0, "", System.currentTimeMillis());
        assertTrue(d.hasDecision);
        assertFalse(d.decisionRevisit.isEmpty());
    }

    @Test
    public void deriveCarriesPracticeAxisScoresForTheRatingsTable() {
        // T4: the debrief's ratings table reads the four axis scores off the stored entry — values
        // only, no computation — and the one-line scores string is still populated.
        AssessmentHistory.Entry practice = new AssessmentHistory.Entry();
        practice.hasScores = true;
        practice.application = 7;
        practice.specificity = 6;
        practice.evidence = 8;
        practice.reflection = 5;
        practice.module = "Pressing triggers";
        practice.passed = true;
        practice.at = 1_700_000_000_000L;
        SessionDebriefView.Debrief d = SessionDebriefView.derive(
                null, "", practice, 0, "", 1_700_000_000_000L);
        assertTrue(d.hasPractice);
        assertEquals(7.0, d.practiceApplication, 0.001);
        assertEquals(6.0, d.practiceSpecificity, 0.001);
        assertEquals(8.0, d.practiceEvidence, 0.001);
        assertEquals(5.0, d.practiceReflection, 0.001);
        assertTrue(d.practiceScores.contains("application 7"));
    }

    @Test
    public void unscoredPracticeCarriesNoAxisScores() {
        AssessmentHistory.Entry practice = new AssessmentHistory.Entry();
        practice.hasScores = false;
        practice.module = "Pressing triggers";
        practice.passed = false;
        practice.at = 1_700_000_000_000L;
        SessionDebriefView.Debrief d = SessionDebriefView.derive(
                null, "", practice, 0, "", 1_700_000_000_000L);
        assertTrue(d.hasPractice);
        assertEquals(-1.0, d.practiceApplication, 0.001);
        assertTrue(d.practiceScores.isEmpty());
    }
}
