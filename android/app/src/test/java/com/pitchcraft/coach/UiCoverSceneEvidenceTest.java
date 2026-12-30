package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Narrow-window / XL helpers for the Learn scene card,
 *  Profile evidence rail and Analyse evidence rows: design width and
 *  scale stay unchanged, 320dp/XL grows or stacks instead of
 *  overlapping, clipping or ellipsising. */
public class UiCoverSceneEvidenceTest {

    @Test
    public void learnStageAndChaptersGrowWithType() {
        assertEquals(384, LearnSceneCard.stageHeightDp(1.0f));
        assertTrue(LearnSceneCard.stageHeightDp(2.0f) >= 460);
        // Learn7 chapter index: plate fixed so the title
        // column keeps its width at XL, row floor grows.
        assertEquals(88, LearnSceneCard.chapterWidthDp(1.0f));
        assertEquals(88, LearnSceneCard.chapterWidthDp(2.0f));
        assertEquals(112, LearnSceneCard.chapterMinHeightDp(1.0f));
        assertTrue(LearnSceneCard.chapterMinHeightDp(2.0f)
                > LearnSceneCard.chapterMinHeightDp(1.3f));
    }

    @Test
    public void profileEvidenceRailStacksWhenNarrowOrXl() {
        // Lane A redo: hairline rows at every width, no stat boxes.
        assertEquals(1, DashboardEvidenceRail.columns(371, 1.0f));
        assertEquals(1, DashboardEvidenceRail.columns(340, 1.0f));
        assertEquals(1, DashboardEvidenceRail.columns(280, 1.0f));
        assertEquals(1, DashboardEvidenceRail.columns(371, 1.6f));
        assertEquals(1, DashboardEvidenceRail.columns(280, 2.0f));
    }

    @Test
    public void analyseEvidenceStacksFromLargeText() {
        assertFalse(AnalyseUi.evidenceStacked(411, 1.0f));
        assertFalse(AnalyseUi.evidenceStacked(411, 1.15f));
        assertTrue(AnalyseUi.evidenceStacked(411, 1.3f));
        assertTrue(AnalyseUi.evidenceStacked(320, 1.0f));
    }
}
