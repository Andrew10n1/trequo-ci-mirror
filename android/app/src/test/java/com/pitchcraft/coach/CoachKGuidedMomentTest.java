package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/** Guided walk-through of one match moment (R16). Plain JVM. */
public class CoachKGuidedMomentTest {
    @Test
    public void failsClosedWithoutEvidence() {
        List<CoachKGuidedMoment.Step> steps = CoachKGuidedMoment.plan("Goal 1-0", "m1", null, "They pressed high.");
        assertEquals(1, steps.size());
        assertTrue(steps.get(0).body.contains("Nothing has been guessed"));
    }

    @Test
    public void failsClosedWhenEvidenceIsOnlyBlank() {
        List<CoachKGuidedMoment.Step> steps = CoachKGuidedMoment.plan("Goal 1-0", "m1",
                Arrays.asList(new CoachKGuidedMoment.Evidence("Tagged by you", "tagged", " ")), "reading");
        assertEquals(1, steps.size());
    }

    @Test
    public void walksThroughFactsThenLabelledReadingThenOneQuestion() {
        List<CoachKGuidedMoment.Step> steps = CoachKGuidedMoment.plan("Goal 1-0", "m1",
                Arrays.asList(new CoachKGuidedMoment.Evidence("Tagged by you", "tagged", "Press started at 62 metres")),
                "The side lost the ball after the press was bypassed.");
        assertEquals(5, steps.size());
        assertEquals("Look at the moment", steps.get(0).title);
        assertTrue(steps.get(1).body.contains(CoachKEvidenceLabels.FACT_TAG + " (Tagged by you, tagged): Press started at 62 metres"));
        assertTrue(steps.get(2).body.startsWith(CoachKEvidenceLabels.INTERPRETATION_TAG));
        assertTrue(isFixedSessionQuestion(steps.get(3).body));
    }

    @Test
    public void blankReadingIsOmitted() {
        List<CoachKGuidedMoment.Step> steps = CoachKGuidedMoment.plan("Goal 1-0", "m1",
                Arrays.asList(new CoachKGuidedMoment.Evidence("Open data", "measured", "Pass at 12:04")), "");
        assertEquals(4, steps.size());
        for (CoachKGuidedMoment.Step s : steps) assertFalse(s.title.contains("shape"));
    }

    private static boolean isFixedSessionQuestion(String text) {
        for (String q : CoachKSessionQuestion.QUESTIONS) if (q.equals(text)) return true;
        return false;
    }
}
