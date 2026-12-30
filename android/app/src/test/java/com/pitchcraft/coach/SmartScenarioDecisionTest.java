package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Decision questions on authored templates (audit fix #28): cues, options, measurements. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SmartScenarioDecisionTest {

    private SmartScenarioEngine.Template templateWithArrows() {
        SmartScenarioEngine.Phase setup = new SmartScenarioEngine.Phase("Setup",
                Arrays.asList(new SmartScenarioEngine.Marker(20, 30, 6)),
                Arrays.asList(new SmartScenarioEngine.Marker(60, 30, 9)),
                Collections.<SmartScenarioEngine.Arrow>emptyList(), 0);
        SmartScenarioEngine.Phase solution = new SmartScenarioEngine.Phase("Play through",
                Arrays.asList(new SmartScenarioEngine.Marker(20, 30, 6),
                        new SmartScenarioEngine.Marker(70, 20, 10),
                        new SmartScenarioEngine.Marker(80, 40, 7)),
                Arrays.asList(new SmartScenarioEngine.Marker(65, 25, 9),
                        new SmartScenarioEngine.Marker(85, 35, 4)),
                Arrays.asList(
                        new SmartScenarioEngine.Arrow("pass", 20, 30, 70, 20),
                        new SmartScenarioEngine.Arrow("pass", 70, 20, 85, 40)),
                0);
        return new SmartScenarioEngine.Template("Play through the press",
                Arrays.asList(setup, solution));
    }

    @Test
    public void questionNamesThePhaseAndOptionsAreTheAuthoredArrows() {
        SmartScenarioEngine.DecisionQuestion dq =
                SmartScenarioEngine.decisionQuestion(templateWithArrows(), 1);
        assertNotNull(dq);
        assertTrue(dq.question.contains("Play through"));
        assertEquals(3, dq.cues.size());
        assertEquals(2, dq.options.size());
        assertEquals("Pass to (70,20)", dq.options.get(0));
        assertEquals("Pass to (85,40)", dq.options.get(1));
        assertEquals(2, dq.feedback.size());
    }

    @Test
    public void feedbackMeasuresWhereTheChoiceEndsAndWhoIsNear() {
        SmartScenarioEngine.DecisionQuestion dq =
                SmartScenarioEngine.decisionQuestion(templateWithArrows(), 1);
        // (70,20) is in the attacking third (x >= 66.6); nearest opponent #9 at (65,25).
        assertTrue(dq.feedback.get(0).contains("attacking third"));
        assertTrue(dq.feedback.get(0).contains("Nearest opponent is #9"));
        // No verdict language anywhere in the feedback.
        for (String f : dq.feedback) {
            assertFalse(f.toLowerCase().contains("right"));
            assertFalse(f.toLowerCase().contains("wrong"));
            assertFalse(f.toLowerCase().contains("correct"));
        }
    }

    @Test
    public void aPhaseWithNoArrowsOffersHoldingTheShape() {
        SmartScenarioEngine.Phase only = new SmartScenarioEngine.Phase("Hold",
                Arrays.asList(new SmartScenarioEngine.Marker(30, 30, 6)),
                Arrays.asList(new SmartScenarioEngine.Marker(60, 30, 9)),
                Collections.<SmartScenarioEngine.Arrow>emptyList(), 0);
        SmartScenarioEngine.DecisionQuestion dq = SmartScenarioEngine.decisionQuestion(
                new SmartScenarioEngine.Template("Hold it", Arrays.asList(only)), 0);
        assertEquals(1, dq.options.size());
        assertEquals("Hold the shape", dq.options.get(0));
        assertTrue(dq.feedback.get(0).contains("No authored arrow"));
    }

    @Test
    public void phaseIndexClampsAndEmptyTemplatesReturnNull() {
        SmartScenarioEngine.Template t = templateWithArrows();
        assertNotNull(SmartScenarioEngine.decisionQuestion(t, 99));
        assertEquals("Play through",
                SmartScenarioEngine.decisionQuestion(t, 99).question.split(" — ")[1].split(" — ")[0]);
        assertNull(SmartScenarioEngine.decisionQuestion(null, 0));
        assertNull(SmartScenarioEngine.decisionQuestion(
                new SmartScenarioEngine.Template("Empty", Collections.<SmartScenarioEngine.Phase>emptyList()), 0));
    }
}
