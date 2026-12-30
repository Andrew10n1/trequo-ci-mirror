package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;

/** Audit C-09: concept-level (per quiz question) mastery, honestly labelled. */
public class ConceptMasteryTest {

    @Test
    public void aggregatesPerConceptAndRollsUpPerLesson() {
        Map<String, ConceptMastery.Concept> concepts = ConceptMastery.aggregate(Arrays.asList(
                new String[]{"l1#0", "l1", "1"},
                new String[]{"l1#0", "l1", "0"},
                new String[]{"l1#1", "l1", "1"},
                new String[]{"l1#1", "l1", "1"},
                new String[]{"l2#0", "l2", "1"}));
        assertEquals(0.5, concepts.get("l1#0").score(), 0.001);
        assertEquals(1.0, concepts.get("l1#1").score(), 0.001);
        assertEquals(-1.0, concepts.get("l2#0").score(), 0.001); // one outcome: no claim
        assertEquals(0.75, ConceptMastery.lessonScore(concepts, "l1"), 0.001);
        assertEquals("l1#0", ConceptMastery.weakestConcept(concepts, "l1"));
        assertEquals(-1.0, ConceptMastery.lessonScore(concepts, "l2"), 0.001);
    }

    @Test
    public void malformedOutcomesAreSkippedNotGuessed() {
        Map<String, ConceptMastery.Concept> concepts = ConceptMastery.aggregate(Arrays.asList(
                null, new String[]{}, new String[]{"", "l1", "1"}));
        assertTrue(concepts.isEmpty());
        assertTrue(ConceptMastery.aggregate(null).isEmpty());
        assertTrue(ConceptMastery.aggregate(Collections.<String[]>emptyList()).isEmpty());
    }

    @Test
    public void labelNeverClaimsFittedMastery() {
        assertTrue(ConceptMastery.LABEL.contains("not fitted mastery"));
        assertEquals("f-01#2", ConceptMastery.conceptId("f-01", 2));
    }
}
