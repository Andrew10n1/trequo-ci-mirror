package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** R2 text-budget contract: visuals lead, captions stay lower-third short. */
public class StudyReaderStageTest {

    @Test public void shortCaptionKeepsCompleteShortText() {
        assertEquals("Press the first pass.", StudyReaderStage.shortCaption(" Press  the first pass. "));
    }

    @Test public void shortCaptionPrefersCompleteClause() {
        String caption = "The weak-side winger stays high and wide. "
                + "That single position stretches the last line and opens the half-space for the eight.";
        assertEquals("The weak-side winger stays high and wide.",
                StudyReaderStage.shortCaption(caption));
    }

    @Test public void shortCaptionNeverExceedsBudget() {
        String caption = "A very long authored explanation that keeps adding tactical detail "
                + "without a clause break so the lower third must cap it cleanly for the stage";
        String shortened = StudyReaderStage.shortCaption(caption);
        assertTrue(shortened.length() <= StudyReaderStage.CAPTION_BUDGET_CHARS);
        assertTrue(shortened.endsWith("…"));
    }

    @Test public void captionRepeatingProblemLineIsDetected() {
        String problem = "The keeper stays on his line while the cross "
                + "travels to the far post and the striker attacks it.";
        assertTrue(StudyReaderStage.repeatsText(problem, problem));
        assertTrue(StudyReaderStage.repeatsText(
                "  " + problem.toUpperCase(java.util.Locale.ROOT) + " ", problem));
        // Contained caption (shortened problem line) still counts as a repeat.
        assertTrue(StudyReaderStage.repeatsText(
                "The keeper stays on his line while the cross travels", problem));
        // German body dedupes the same way.
        String problemDe = "Der Torwart bleibt auf der Linie, waehrend die "
                + "Flanke an den langen Pfosten segelt und der Stuermer angreift.";
        assertTrue(StudyReaderStage.repeatsText(problemDe, problemDe));
        // Distinct next-step caption and short shared phrases do not.
        assertFalse(StudyReaderStage.repeatsText(
                "Your move: claim the cross or hold the line?", problem));
        assertFalse(StudyReaderStage.repeatsText("Claim or stay", problem));
        assertFalse(StudyReaderStage.repeatsText("", problem));
        assertFalse(StudyReaderStage.repeatsText(problem, null));
    }

    @Test public void stageIsExhibitGoldFreeWordsCappedDeWhole() {
        // DE compounds cap the headline instead of breaking mid-word.
        assertEquals(44f, StudyReaderStage.headlineSpFor("Press the first pass", 44f), 0f);
        assertEquals(34f, StudyReaderStage.headlineSpFor("Gegenpressingausloeser erkennen", 44f), 0f);
        assertEquals(30f, StudyReaderStage.headlineSpFor("Verteidigungsverbundverhalten steuern", 44f), 0f);
        // Visible copy stays inside the above-fold word budget.
        assertTrue(StudyReaderStage.wordCount(StudyReaderStage.visibleWords(
                "one two three four five six seven eight nine ten eleven", 8)) <= 8);
        assertEquals("Szene 2 von 5, aktuelle Szene",
                StudyReaderStage.sceneWords(true, 2, 5, true));
        assertEquals("Scene 2 of 5", StudyReaderStage.sceneWords(false, 2, 5, false));
    }

    @Test public void headlineBudgetIsExplicit() {
        assertTrue(StudyReaderStage.withinHeadlineBudget("See the game before the pass"));
        assertFalse(StudyReaderStage.withinHeadlineBudget(
                "This headline keeps explaining every tactical detail instead of behaving like a proper editorial headline at all"));
    }
}
