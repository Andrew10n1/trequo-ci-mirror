package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

/**
 * Unguided Analyse depth: the labelled worked example, the unguided
 * checklist and its next-step rule. Pins the honesty contract — the
 * example numbers are invented and say so first, every checklist move
 * ends on an existing route, and no progress state dead-ends. Also
 * pins that the pre-existing guided guide is unchanged in shape.
 */
public class AnalysisGuideTest {

    @Test public void guidedGuideShapeUnchanged() {
        assertEquals(4, AnalysisGuide.steps().size());
        assertEquals(4, AnalysisGuide.confidenceGuide().size());
        assertEquals(1, AnalysisGuide.openStep(false, false, 0));
        assertEquals(4, AnalysisGuide.openStep(true, true, 1));
    }

    @Test public void germanConfidenceGuideMatchesEnglishShape() {
        List<String> en = AnalysisGuide.confidenceGuide();
        List<String> de = AnalysisGuide.confidenceGuide(true);
        assertEquals(en.size(), de.size());
        assertEquals(en, AnalysisGuide.confidenceGuide(false));
        for (int i = 0; i < de.size(); i++) {
            assertFalse(de.get(i).trim().isEmpty());
            assertFalse(de.get(i).equals(en.get(i)));
        }
    }

    @Test public void workedExampleIsLabelledInventedFirst() {
        List<String> ex = AnalysisGuide.workedExample();
        assertEquals(6, ex.size());
        // Honesty label is the first line's heading token, before any
        // number a coach could copy.
        assertEquals("EXAMPLE_NOT_MEASUREMENT",
                ex.get(0).split(":", 2)[0]);
        // Arithmetic the coach is meant to copy must actually divide:
        // parse both "a / b = c" claims and verify them numerically.
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "([0-9.]+) / ([0-9.]+) = ([0-9.]+)").matcher(ex.get(1));
        int divisions = 0;
        while (m.find()) {
            double a = Double.parseDouble(m.group(1));
            double b = Double.parseDouble(m.group(2));
            double c = Double.parseDouble(m.group(3));
            assertEquals(c, a / b, 1e-9);
            divisions++;
        }
        assertEquals(2, divisions);
        // The four reading moves, in order, as heading tokens.
        assertEquals("Means", ex.get(2).split(":", 2)[0]);
        assertEquals("Does not prove", ex.get(3).split(":", 2)[0]);
        assertEquals("Rival explanation", ex.get(4).split(":", 2)[0]);
        assertEquals("Next check", ex.get(5).split(":", 2)[0]);
        for (String line : ex) assertFalse(line.trim().isEmpty());
    }

    @Test public void unguidedChecklistNeverDeadEnds() {
        List<AnalysisGuide.Step> steps = AnalysisGuide.unguidedChecklist();
        assertEquals(5, steps.size());
        Set<Integer> numbers = new HashSet<>();
        for (AnalysisGuide.Step s : steps) {
            assertTrue("duplicate number " + s.number, numbers.add(s.number));
            assertFalse(s.title.isEmpty());
            assertFalse(s.body.isEmpty());
            assertFalse("step " + s.number + " has no route", s.page.isEmpty());
            assertFalse("step " + s.number + " has no action", s.action.isEmpty());
        }
        assertEquals("analysehome", steps.get(0).page);
        assertEquals("profile", steps.get(4).page);
    }

    @Test public void nextUnguidedStepWalksTheChecklist() {
        assertEquals(1, AnalysisGuide.nextUnguidedStep(
                false, false, false, false).number);
        assertEquals(2, AnalysisGuide.nextUnguidedStep(
                true, false, false, false).number);
        assertEquals(3, AnalysisGuide.nextUnguidedStep(
                true, true, false, false).number);
        assertEquals(4, AnalysisGuide.nextUnguidedStep(
                true, true, true, false).number);
        // All done: decide/save/review, still routed, never a dead end.
        AnalysisGuide.Step last = AnalysisGuide.nextUnguidedStep(
                true, true, true, true);
        assertEquals(5, last.number);
        assertEquals("profile", last.page);
        // Out-of-order booleans still land on the earliest missing move.
        assertEquals(2, AnalysisGuide.nextUnguidedStep(
                true, false, true, true).number);
    }
}
