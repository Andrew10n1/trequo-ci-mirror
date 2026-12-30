package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import org.junit.Test;

/** Fact versus interpretation labels, and the invented-figure check. Plain JVM. */
public class CoachKEvidenceLabelsTest {
    @Test
    public void factsAreRenderedBeforeReadingsWithTheirTags() {
        String out = CoachKEvidenceLabels.render(Arrays.asList(
                CoachKEvidenceLabels.interpretation("They pressed the wide zone."),
                CoachKEvidenceLabels.fact("Left-back tags: 3")));
        assertTrue(out.startsWith(CoachKEvidenceLabels.FACT_TAG + ": Left-back tags: 3"));
        assertTrue(out.contains(CoachKEvidenceLabels.INTERPRETATION_TAG + ": They pressed the wide zone."));
        assertTrue(out.indexOf("Fact") < out.indexOf("Interpretation"));
    }

    @Test
    public void blankFactIsNotRecordedAndBlankReadingIsDropped() {
        String out = CoachKEvidenceLabels.render(Arrays.asList(
                CoachKEvidenceLabels.fact("  "),
                CoachKEvidenceLabels.interpretation("")));
        assertEquals(CoachKEvidenceLabels.FACT_TAG + ": not recorded", out);
    }

    @Test
    public void inventedPercentageIsFlagged() {
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("They won 73 of 100 duels.", "How did we defend?", "Recorded: 4 tags"));
    }

    @Test
    public void figuresTheUserOrContextSuppliedAreNotFlagged() {
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("Your 12 shots came late.", "We had 12 shots", "ctx"));
    }

    @Test
    public void formationsAndSingleDigitsAreNotFlagged() {
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("Try 4-3-3 with a 4v4 rondo.", "q", "c"));
    }

    @Test
    public void decimalsAreChecked() {
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("Expected 1.8 goals.", "q", "c"));
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("Expected 1.8 goals.", "q", "xG 1.8"));
    }

    @Test
    public void safeguardsFlagTheSameInventedFigure() {
        assertTrue(CoachSafeguards.hasUnverifiedClaims("Your team had 14 shots.", "q", "c"));
        assertFalse(CoachSafeguards.hasUnverifiedClaims("Try a 4v4 with two goals.", "q", "c"));
    }

    @Test
    public void substringOfARecordedFigureDoesNotSourceAnInventedOne() {
        // A year or a bigger count in the context must not legitimise its substrings.
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("You created 20 chances.", "q", "Season 2026, 120 tags"));
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("Expected 1.8 goals.", "q", "xG 11.8"));
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("Your U12s pressed well, 12 recoveries.", "q", "U12 squad"));
    }

    @Test
    public void germanAndSingleDigitPercentagesAreChecked() {
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("Nur 8 Prozent der Pässe kamen an.", "q", "c"));
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("Only 8% of passes arrived.", "q", "c"));
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("Nur 8 Prozent kamen an.", "Wir hatten 8 Prozent", "c"));
        // The same rate in the other language's unit is the same figure.
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("Only 8% arrived.", "Wir hatten 8 Prozent", "c"));
    }

    @Test
    public void aCountDoesNotSourceARateOrTheReverse() {
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("You won 60% of duels.", "We won 60 duels", "c"));
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("That is 60 duels won.", "We won 60% of duels", "c"));
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("You won 60% of duels.", "We won 60% of duels", "c"));
    }

    @Test
    public void figuresCannotBeAssembledAcrossQuestionAndContext() {
        assertTrue(CoachKEvidenceLabels.hasUnsourcedFigure("That makes 120 actions.", "We logged 12", "0 actions"));
    }

    @Test
    public void equivalentWritingsOfTheSameFigureAreNotFlagged() {
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("Expected 1,80 Tore.", "q", "xG 1.8"));
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("That is 1,234 passes.", "q", "1234 passes recorded"));
        assertFalse(CoachKEvidenceLabels.hasUnsourcedFigure("Das sind 1.234 Pässe.", "q", "1234 Pässe aufgezeichnet"));
    }
}
