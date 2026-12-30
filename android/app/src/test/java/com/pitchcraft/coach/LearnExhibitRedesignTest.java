package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Learn whole-family exhibit redesign (2026-12-30, base
 * a846d68a): one grammar across hero plaque, scene frame,
 * journey index, shortcut lines and collections — square,
 * hairline plaque rows, mono numerals, serif titles, gold
 * once. Pure pins only; the look is judged on exact-head
 * frames same train, never here.
 */
public class LearnExhibitRedesignTest {
    @Test public void squareEverywhereNoPillsOrCards() {
        assertEquals(0, MockLearn.PLAQUE_RADIUS_DP);
        assertEquals(0, LearnSceneCard.STAGE_RADIUS_DP);
        assertEquals(0, LearnJourneyView.INDEX_RADIUS_DP);
        assertEquals(0, LearnTrackArt.SHORTCUT_RADIUS_DP);
    }

    @Test public void plaqueTargetsStayAboveTouchFloor() {
        assertTrue(MockLearn.PLAQUE_CTA_DP >= 48);
        assertTrue(LearnSceneCard.PLAQUE_MIN_DP >= 48);
        assertTrue(LearnTrackArt.SHORTCUT_MIN_DP >= 48);
    }

    @Test public void numeralColumnsMatchAcrossIndex() {
        assertEquals(LearnJourneyView.NUMERAL_COL_DP, 44);
    }

    @Test public void firstViewportReserveKeepsSceneWordWhole() {
        // Plaque zone 69 + scene word bottom 68 = 137 at normal
        // text; the word line grows with type, margins do not.
        assertEquals(137, LearnHubSizing.FIRST_VIEWPORT_RESERVE_DP);
        assertEquals(137, LearnHub.firstViewportReserveDp(1f));
        assertEquals(137 + 36, LearnHub.firstViewportReserveDp(2f));
        assertEquals(LearnHub.firstViewportReserveDp(1f),
                LearnHub.firstViewportReserveDp(0.85f));
        // 320x640 (rp-320-learn): scroll viewport 560dp after
        // the dock band. Hero shrinks so the whole word bottom
        // clears the dock with HeroState's 16dp air, and the
        // pitch plate top (stage + 84) starts below the dock.
        int hero320 = HeroState.firstViewportHeightDp(560,
                LearnHub.firstViewportReserveDp(1f));
        int wordBottom = hero320 + LearnHubSizing.PLAQUE_ZONE_DP
                + LearnHubSizing.SCENE_WORD_BOTTOM_DP;
        assertTrue(wordBottom <= 560 - HeroState.dockClearDp());
        int plateTop = hero320 + LearnHubSizing.PLAQUE_ZONE_DP + 14 + 84;
        assertTrue(plateTop >= 560);
        // Tall 411 viewport: the 0.80 hero cap still wins, so
        // the framed work does not move where it already fit.
        assertEquals(HeroState.firstViewportHeightDp(811, 84),
                HeroState.firstViewportHeightDp(811,
                        LearnHub.firstViewportReserveDp(1f)));
    }

    @Test public void belowFoldActionsArePlaqueRowsNotBoxes() {
        assertEquals(0, LearnHubSizing.PLAQUE_ACTION_RADIUS_DP);
        assertTrue(LearnHubSizing.PLAQUE_ACTION_MIN_DP >= 48);
    }

    @Test public void pitchPlateIsTheOnlySceneFrame() {
        // Plate-frame residual (exact head a715ac80): the outer
        // stage frame was dock-sliced at rp-320-learn (top and
        // sides above the dock, bottom never visible). The stage
        // is now an unframed room section; the pitch plate keeps
        // the one square hairline frame, on the column edge with
        // the word, and its top starts below the dock at 320 so
        // it scrolls in whole, never sliced.
        assertEquals(0, LearnSceneCard.STAGE_OUTER_FRAME_DP);
        assertEquals(0, LearnSceneCard.PLATE_RADIUS_DP);
        assertEquals(0, LearnSceneCard.PLATE_INSET_DP);
        assertEquals(0, LearnSceneCard.WORD_INSET_DP);
        int hero320 = HeroState.firstViewportHeightDp(560,
                LearnHub.firstViewportReserveDp(1f));
        int stageTop = hero320 + LearnHubSizing.PLAQUE_ZONE_DP + 14;
        int plateTop = stageTop + 84;
        assertTrue(stageTop < 560);
        assertTrue(plateTop >= 560);
    }

    @Test public void catalogueRoomIsExhibitIndexNotFmTable() {
        // Learn2 (base dbd4a51a): catalogue under the hero joins
        // the hero plaque grammar — square, plaque toggles at
        // the 56dp floor, one cream progress rule per track.
        assertEquals(0, LearnHubSizing.CATALOGUE_RADIUS_DP);
        assertTrue(LearnHubSizing.CATALOGUE_TOGGLE_MIN_DP >= 48);
        assertEquals(2, LearnHubSizing.CATALOGUE_RULE_DP);
        assertEquals(0, LearnHubSizing.catalogueProgressPermille(0, 40));
        assertEquals(250, LearnHubSizing.catalogueProgressPermille(10, 40));
        assertEquals(1000, LearnHubSizing.catalogueProgressPermille(40, 40));
        assertEquals(1000, LearnHubSizing.catalogueProgressPermille(41, 40));
        assertEquals(0, LearnHubSizing.catalogueProgressPermille(3, 0));
        assertEquals(0, LearnHubSizing.catalogueProgressPermille(-1, 40));
    }

    @Test public void coverAndPanelRoomIsExhibitPlateNotDashboard() {
        // Learn3 (base b0b7d0b2): covers + expanded-track
        // structure join the plaque grammar — square, hairline
        // frame inset, one cream rule, plaque toggles at the
        // 56dp floor. Ghost numeral, ring/percent, accent bar,
        // mono fraction and boxed disclosures are deleted in
        // CoverStripView/LearnTrackPanel (judged on frames).
        assertEquals(12, LearnHubSizing.COVER_FRAME_INSET_DP);
        assertEquals(2, LearnHubSizing.COVER_RULE_DP);
        assertEquals(0, LearnHubSizing.PANEL_RADIUS_DP);
        assertTrue(LearnHubSizing.PANEL_TOGGLE_MIN_DP >= 48);
        assertEquals(LearnHubSizing.CATALOGUE_RULE_DP,
                LearnHubSizing.COVER_RULE_DP);
    }

    @Test public void artefactRoomIsPlaqueNotGenericChrome() {
        // Learn4 (base 5aa46c44): graded artefact + mastery
        // inside the expanded track join the plaque grammar —
        // square, rubric/action rows at the 56dp floor, shared
        // plaque disclosure with the structure panel. Generic
        // button/edit/disclosure chrome deleted in
        // GradedAssignmentPanel (judged on frames).
        assertEquals(0, LearnHubSizing.ARTEFACT_RADIUS_DP);
        assertTrue(LearnHubSizing.ARTEFACT_ROW_MIN_DP >= 48);
        assertEquals(LearnHubSizing.PANEL_TOGGLE_MIN_DP,
                LearnHubSizing.ARTEFACT_ROW_MIN_DP);
    }

    @Test public void recallRoomIsPlaqueNotGenericCard() {
        // Learn5 (base 787e614f): quick recall joins the
        // plaque grammar — square, A-D rows at the 56dp
        // floor, same floor as panel/artefact rows. Glass
        // card, pill options and English chrome deleted in
        // LearnRetrieval (judged on frames).
        assertEquals(0, LearnHubSizing.RETRIEVAL_RADIUS_DP);
        assertTrue(LearnHubSizing.RETRIEVAL_ROW_MIN_DP >= 48);
        assertEquals(LearnHubSizing.PANEL_TOGGLE_MIN_DP,
                LearnHubSizing.RETRIEVAL_ROW_MIN_DP);
    }

    @Test public void indexAndFolioRoomIsCreamNotAccent() {
        // Learn6 (base 0d05f0a6): journey current rule + scene
        // folio segments cream (gold once, hero frame only),
        // collections rows/toggle at the one 56dp plaque floor.
        assertEquals(2, LearnHubSizing.INDEX_RULE_DP);
        assertEquals(3, LearnHubSizing.FOLIO_SEGMENT_DP);
        assertEquals(0, LearnHubSizing.COLLECTION_RADIUS_DP);
        assertTrue(LearnHubSizing.COLLECTION_ROW_MIN_DP >= 48);
        assertEquals(LearnHubSizing.PANEL_TOGGLE_MIN_DP,
                LearnHubSizing.COLLECTION_ROW_MIN_DP);
    }

    @Test public void chapterIndexIsFramedPlateNotPosterRail() {
        // Learn7 (base cb52742d): chapter posters join the
        // exhibit index -- square framed plate, row floor
        // above the 56dp plaque floor, plate fixed so the
        // title column keeps its width at XL. Gradient shade,
        // mono kicker, horizontal scroll and the entry-row
        // arrow are deleted in LearnSceneCard/LearnTrackArt
        // (judged on frames).
        assertEquals(0, LearnHubSizing.CHAPTER_RADIUS_DP);
        assertEquals(88, LearnHubSizing.CHAPTER_PLATE_DP);
        assertTrue(LearnHubSizing.CHAPTER_ROW_MIN_DP >= 56);
        assertEquals(LearnSceneCard.CHAPTER_PLATE_DP,
                LearnHubSizing.CHAPTER_PLATE_DP);
        assertEquals(LearnSceneCard.chapterWidthDp(1f),
                LearnSceneCard.chapterWidthDp(2f));
        assertEquals(LearnHubSizing.CHAPTER_ROW_MIN_DP,
                LearnSceneCard.chapterMinHeightDp(1f));
        assertTrue(LearnSceneCard.chapterMinHeightDp(2f)
                > LearnSceneCard.chapterMinHeightDp(1f));
    }

    @Test public void sceneStageGeometryUnchangedForPeekReserve() {
        // First-viewport peek reserve assumes the 384dp stage;
        // the redesign moves grammar, not geometry.
        assertEquals(384, LearnSceneCard.stageHeightDp(1f));
        assertTrue(LearnSceneCard.stageHeightDp(1.3f) > 384);
    }
}
