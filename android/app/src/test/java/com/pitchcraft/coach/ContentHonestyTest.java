package com.pitchcraft.coach;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** Audit C-05/C-06/C-09/C-11/C-12/C-14 content-honesty fixes (2026-12-22). */
public class ContentHonestyTest {

    @Test
    public void attentionLeakGuardCatchesParaphraseNotOnlySubstring() {
        // Exact substring (the old guard) still trips.
        assertTrue(LessonSceneAdapter.leaksAnswer(
                "Press the full-back early", "Press the full-back early"));
        // Paraphrase sharing >=60% content tokens trips the new guard.
        assertTrue(LessonSceneAdapter.leaksAnswer(
                "Early pressure on their full-back wins the ball",
                "Press full-back early"));
        // Unrelated attention text does not trip.
        assertFalse(LessonSceneAdapter.leaksAnswer(
                "Watch the spacing between the lines", "Press full-back early"));
        assertFalse(LessonSceneAdapter.leaksAnswer("", "Press full-back early"));
        assertFalse(LessonSceneAdapter.leaksAnswer("Anything", ""));
    }

    @Test
    public void audioRecallCueFollowsLessonLanguageAndNoEntwurf() {
        List<String> en = AudioLearning.scriptForLesson("Pressing triggers",
                Arrays.asList("The team presses when the ball travels to the full-back "
                        + "and the touchline cuts the escape pass for your players."));
        String enAll = String.join(" ", en);
        assertTrue(enAll.contains("Summarise the lesson"));
        assertFalse(enAll.contains("Fasse die Lektion"));

        List<String> de = AudioLearning.scriptForLesson("Pressing-Auslöser",
                Arrays.asList("Die Mannschaft presst, wenn der Ball zum Außenverteidiger "
                        + "geht und die Linie den Ausweg für deine Spieler schließt."));
        assertTrue(String.join(" ", de).contains("Fasse die Lektion"));
    }

    @Test
    public void fsrsFitGateAndHonestyLabel() {
        assertFalse(AdaptiveReview.fitEligible(0));
        assertFalse(AdaptiveReview.fitEligible(49));
        assertTrue(AdaptiveReview.fitEligible(50));
        assertTrue(AdaptiveReview.HONESTY_LABEL.contains("not fitted"));
    }

    @Test
    public void coachKChallengeCarriesModeAndCitationRequirement() {
        String q = CoachKChallenge.buildQuestion("We should press higher", "the press",
                "Session context", Collections.<String>emptyList());
        assertTrue(q.contains("[mode=challenger]"));
        assertTrue(q.contains("Cite the lesson claim"));
        assertTrue(q.contains("We should press higher"));
    }
}
