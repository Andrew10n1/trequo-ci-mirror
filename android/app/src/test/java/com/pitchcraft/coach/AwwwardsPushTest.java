package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Awwwards lane (12.05s clip, measured beats): two camera pushes
 * 1.8s + 3.3s around a data phase, data figures staggered 250ms and
 * anchored to landmarks, hard-occlusion type, world-not-card hero.
 * Pure timeline/geometry tier; render/device unverified.
 */
public class AwwwardsPushTest {

    @Test public void twoPushTimelineBeats() {
        assertEquals(1800, MotionTokens.CAMERA_PUSH_1_MS);
        assertEquals(3300, MotionTokens.CAMERA_PUSH_2_MS);
        assertEquals(2900, HeroState.PUSH_DATA_START_MS); // 1.1 hold + 1.8 push
        assertEquals(8800, HeroState.PUSH_TOTAL_MS);
        // Continuous camera: holds creep forward, never frozen,
        // never backwards. Opening hold 1.00 -> PUSH_CREEP_1.
        assertEquals(1.00f, HeroState.pushScaleAt(0), 0.0001f);
        assertTrue(HeroState.pushScaleAt(550) > 1.00f);
        assertEquals(HeroState.PUSH_CREEP_1,
                HeroState.pushScaleAt(1100), 0.0001f);
        // Push 1 lands at the data-phase framing.
        float midPush1 = HeroState.pushScaleAt(1100 + 900);
        assertTrue(midPush1 > 1.00f && midPush1 < HeroState.PUSH_MID);
        assertEquals(HeroState.PUSH_MID, HeroState.pushScaleAt(2900), 0.0001f);
        // Data + hold: camera keeps travelling slowly while the
        // figures stagger in (no 2.6s frozen plateau).
        assertTrue(HeroState.pushScaleAt(4000) > HeroState.PUSH_MID);
        assertTrue(HeroState.pushScaleAt(4000)
                < HeroState.pushScaleAt(5500));
        assertEquals(HeroState.PUSH_CREEP_2,
                HeroState.pushScaleAt(5500), 0.0001f);
        // Push 2 closes to the measured subject growth 42%W -> 52%W.
        float midPush2 = HeroState.pushScaleAt(5500 + 1650);
        assertTrue(midPush2 > HeroState.PUSH_CREEP_2
                && midPush2 < HeroState.PUSH_TO);
        assertEquals(52f / 42f, HeroState.pushScaleAt(8800), 0.0001f);
        // Settle is static close framing, never a ping-pong return.
        assertEquals(HeroState.PUSH_TO, HeroState.pushScaleAt(12050), 0.0001f);
        assertEquals(HeroState.PUSH_TO, HeroState.pushScaleAt(60000), 0.0001f);
        // Monotonic: the camera never pulls back.
        float prev = 0f;
        for (long t = 0; t <= 12050; t += 100) {
            float s = HeroState.pushScaleAt(t);
            assertTrue("scale fell at " + t, s >= prev);
            prev = s;
        }
    }

    @Test public void dataStagger250FillsDataPhase() {
        assertEquals(250, MotionTokens.DATA_STAGGER_MS);
        assertEquals(0L, AnalyseCameraModel.staggerDelayMs(0));
        assertEquals(250L, AnalyseCameraModel.staggerDelayMs(1));
        assertEquals(500L, AnalyseCameraModel.staggerDelayMs(2));
        assertEquals(750L, AnalyseCameraModel.staggerDelayMs(3));
        // Four blocks: last starts 750ms, hard uncover 350ms, done by
        // the end of the measured 1.1s data phase.
        assertTrue(AnalyseCameraModel.staggerDelayMs(3)
                + MotionTokens.TYPE_REVEAL_MS <= HeroState.PUSH_DATA_MS);
        assertEquals(4, AnalyseCameraModel.staggerScheduleMs(4).size());
    }

    @Test public void hardOcclusionType() {
        assertEquals(0, MotionTokens.TYPE_FEATHER_DP);
        // Cover-copy handover keeps the narrower Qatar feather
        // (18dp = 4.6%W, inside the 4.3-8.0%W band); type is hard.
        assertEquals(18, MotionTokens.COPY_FEATHER_DP);
        // Qatar hero mask cloud edge: 24dp = 6.15%W mid-band.
        assertEquals(24, MotionTokens.MASK_FEATHER_DP);
    }

    @Test public void figuresAnchoredToLandmarks() {
        AnalyseCameraModel.EvidenceRow row = new AnalyseCameraModel.EvidenceRow(
                "Top speed", "31.2 km/h", AnalyseCameraModel.Provenance.MEASURED,
                "tracking", "player7");
        float[] oblique = AnalyseCameraModel.figureAnchorPx(row, 390f, 675f, 0f);
        float[] board = AnalyseCameraModel.figureAnchorPx(row, 390f, 675f, 1f);
        assertNotNull(oblique);
        assertNotNull(board);
        // Anchor is the landmark projection, so it travels with camera.
        float[] expected = AnalyseCameraModel.project(0.86f, 0.30f, 390f, 675f, 1f);
        assertEquals(expected[0], board[0], 0.01f);
        assertEquals(expected[1], board[1], 0.01f);
        // Unknown landmark: no invented position.
        AnalyseCameraModel.EvidenceRow floating = new AnalyseCameraModel.EvidenceRow(
                "Note", "x", AnalyseCameraModel.Provenance.DETECTED, "src", "");
        assertNull(AnalyseCameraModel.figureAnchorPx(floating, 390f, 675f, 0f));
        // Under the two-push camera the ringed-player anchor scales
        // about the pivot with the world (stays on its subject).
        float pivotX = 210f / 362f, pivotY = 120f / 292f;
        float[] atRest = AnalyseCameraModel.pushedAnchorPx(
                pivotX, pivotY, 390f, 675f, 1f, pivotX, pivotY);
        float[] pushed = AnalyseCameraModel.pushedAnchorPx(
                pivotX, pivotY, 390f, 675f, HeroState.PUSH_TO, pivotX, pivotY);
        assertEquals(atRest[0], pushed[0], 0.01f); // pivot landmark pinned
        float[] off = AnalyseCameraModel.pushedAnchorPx(
                250f / 362f, 140f / 292f, 390f, 675f, HeroState.PUSH_TO, pivotX, pivotY);
        float[] offRest = AnalyseCameraModel.pushedAnchorPx(
                250f / 362f, 140f / 292f, 390f, 675f, 1f, pivotX, pivotY);
        assertTrue(off[0] > offRest[0] && off[1] > offRest[1]);
    }

    @Test public void settledOcclusionHardEdge() {
        assertEquals(0, MotionTokens.TYPE_FEATHER_DP);
        assertEquals(9.6f, SettledOccluderView.depthDp(32f), 0.01f);
        // Run-888 Analyse pixels: full rim slopes struck through the
        // story line, outlining a trapezoid. Hard edge rims only the
        // plateau cut; feathered Qatar cloud keeps the full trace.
        assertFalse(SettledOccluderView.rimTracesSlopes(
                MotionTokens.TYPE_FEATHER_DP));
        assertTrue(SettledOccluderView.rimTracesSlopes(
                MotionTokens.MASK_FEATHER_DP));
        // tc slot on the subject landmark, mom on player 2 (390x675).
        assertEquals(226f, AnalyseCameraModel.SUBJECT_X * 390f, 1f);
        assertEquals(277f, AnalyseCameraModel.SUBJECT_Y * 675f, 1f);
        assertEquals(269f, AnalyseCameraModel.PLAYER2_X * 390f, 1f);
    }

    @Test public void worldNotCardGeometry() {
        // Analyse/Home hero world: 0.80 viewport, tiles/rail peek below
        // the floating dock; display cap-height in the measured band.
        assertEquals(675, HeroState.heightDp(844));
        // Render check 21 Dec raised the hero display 46 -> 52sp (cap
        // ~36dp) and the FitDisplay floor 40 -> 44sp; HeroStateTest
        // already pins 52. This pin was the stale pre-raise value.
        assertEquals(52f, HeroState.DISPLAY_SP, 0.001f);
        assertEquals(44f, HeroState.DISPLAY_FLOOR_SP, 0.001f);
    }

    @Test public void dataFiguresWorldAnchoredNotFrameAnchored() {
        float w = 390f, h = 675f, clamp = 24f * 2.75f;
        // Rest: no translation. Subject-anchored figure stays pinned
        // at the pivot through both pushes (camera closes on it).
        float[] tcRest = AnalyseCameraModel.anchorTranslationPx(
                AnalyseCameraModel.SUBJECT_X, AnalyseCameraModel.SUBJECT_Y,
                w, h, 1f, clamp, clamp);
        assertEquals(0f, tcRest[0], 0.01f);
        assertEquals(0f, tcRest[1], 0.01f);
        float[] tcPushed = AnalyseCameraModel.anchorTranslationPx(
                AnalyseCameraModel.SUBJECT_X, AnalyseCameraModel.SUBJECT_Y,
                w, h, HeroState.PUSH_TO, clamp, clamp);
        assertEquals(0f, tcPushed[0], 0.01f);
        assertEquals(0f, tcPushed[1], 0.01f);
        // Moment figure anchored to player 2 travels with the world:
        // right/down as push 2 closes, more than at push-1 landing.
        float[] momMid = AnalyseCameraModel.anchorTranslationPx(
                AnalyseCameraModel.PLAYER2_X, AnalyseCameraModel.PLAYER2_Y,
                w, h, HeroState.PUSH_MID, clamp, clamp);
        float[] momEnd = AnalyseCameraModel.anchorTranslationPx(
                AnalyseCameraModel.PLAYER2_X, AnalyseCameraModel.PLAYER2_Y,
                w, h, HeroState.PUSH_TO, clamp, clamp);
        assertTrue(momMid[0] > 0f && momMid[1] > 0f);
        assertTrue(momEnd[0] > momMid[0] && momEnd[1] > momMid[1]);
        // Edge landmark clamps: figure travels but never leaves frame.
        float[] title = AnalyseCameraModel.anchorTranslationPx(
                0.08f, 0.85f, w, h, HeroState.PUSH_TO, 16f * 2.75f, 16f * 2.75f);
        assertEquals(-16f * 2.75f, title[0], 0.01f);
        assertTrue(Math.abs(title[1]) <= 16f * 2.75f);
        // Subject pivot single source: ringed player in track space.
        assertEquals(210f / 362f, AnalyseCameraModel.SUBJECT_X, 0.0001f);
        assertEquals(120f / 292f, AnalyseCameraModel.SUBJECT_Y, 0.0001f);
    }

    @Test public void ringBehindSubjectAndDisplayCap() {
        // Large ring centred on the landmark, radius from world
        // height; lower arc missing (subject mass occludes it).
        // 0.125H since CI978: 0.17H struck figures/date/title.
        assertEquals(0.125f * 675f,
                AnalyseCameraModel.ringRadiusPx(675f), 0.01f);
        float gapCentre = AnalyseCameraModel.RING_ARC_START_DEG
                + AnalyseCameraModel.RING_ARC_SWEEP_DEG
                + (360f - AnalyseCameraModel.RING_ARC_SWEEP_DEG) / 2f;
        assertEquals(450f, gapCentre, 0.01f); // 90 = due south
        // Leader terminates on the circumference, not the centre.
        float cx = AnalyseCameraModel.SUBJECT_X * 390f;
        float cy = AnalyseCameraModel.SUBJECT_Y * 675f;
        float r = AnalyseCameraModel.ringRadiusPx(675f);
        float[] end = AnalyseCameraModel.ringLeaderEndPx(
                cx, cy, r, cx - r * 1.35f, cy - r * 0.72f);
        assertEquals(r, (float) Math.hypot(end[0] - cx, end[1] - cy),
                0.01f);
        assertTrue(end[0] < cx && end[1] < cy);
        // Analyse display cap: 76sp, occluder cut is its lower
        // third (SettledOccluderView.DEPTH_FRACTION), deeper than
        // the shared 52sp hero cap share.
        assertEquals(76f, AnalyseCameraModel.DISPLAY_SP, 0.001f);
        assertEquals(AnalyseCameraModel.displayCapDp()
                        * SettledOccluderView.DEPTH_FRACTION,
                AnalyseCameraModel.OCCLUDER_DEPTH_DP, 0.6f);
        assertTrue(AnalyseCameraModel.displayCapDp()
                > HeroState.DISPLAY_SP * 0.70f);
    }

    @Test public void leadersMarkersOccluderAndRailGeometry() {
        // Renders-931 analysehome, hero 411x703dp (891 viewport,
        // 96dp tile peek): subject (238,289), ring r=119dp,
        // player 2 (284,337).
        float cx = AnalyseCameraModel.SUBJECT_X * 411f;
        float cy = AnalyseCameraModel.SUBJECT_Y * 703f;
        float r = AnalyseCameraModel.ringRadiusPx(703f);
        // Subject leader: short radial trail wholly outside ring.
        float[] lead = AnalyseCameraModel.subjectLeaderStartPx(cx, cy, r);
        float[] end = AnalyseCameraModel.ringLeaderEndPx(
                cx, cy, r, lead[0], lead[1]);
        assertEquals(1.22f * r,
                (float) Math.hypot(lead[0] - cx, lead[1] - cy), 0.5f);
        assertEquals(r, (float) Math.hypot(end[0] - cx, end[1] - cy),
                0.5f);
        for (float f = 0f; f <= 1f; f += 0.1f) {
            float x = lead[0] + (end[0] - lead[0]) * f;
            float y = lead[1] + (end[1] - lead[1]) * f;
            assertTrue("leader inside ring at " + f,
                    Math.hypot(x - cx, y - cy) >= r - 0.5f);
        }
        assertTrue("leader trail too long",
                Math.hypot(lead[0] - end[0], lead[1] - end[1]) < 0.3f * r);
        // Player-2 trail stays above its marker, ending on the
        // marker edge; moment slot centred below the marker, so
        // the trail can never strike the label.
        float p2x = AnalyseCameraModel.PLAYER2_X * 411f;
        float p2y = AnalyseCameraModel.PLAYER2_Y * 703f;
        float[] trail = AnalyseCameraModel.player2TrailStartPx(p2x, p2y, 1f);
        float[] trailEnd = AnalyseCameraModel.player2TrailEndPx(p2x, p2y, 1f);
        assertTrue(trail[1] < p2y && trailEnd[1] < p2y);
        assertEquals(AnalyseCameraModel.PLAYER2_MARKER_RADIUS_DP + 2f,
                (float) Math.hypot(trailEnd[0] - p2x, trailEnd[1] - p2y),
                0.5f);
        int[] mom = AnalyseCameraModel.figureSlotDp(
                AnalyseCameraModel.PLAYER2_X, AnalyseCameraModel.PLAYER2_Y,
                411, 703, 92, 18, -44, 16, 703 - 180);
        assertTrue("moment slot not below marker", mom[1] > p2y + 10f);
        assertTrue("moment slot not centred on marker",
                Math.abs(mom[0] + 44f - p2x) <= 2f);
        assertTrue("trail reaches moment label", trail[1] < mom[1] - 40f);
        // Timecode centred over the subject marker on the actual
        // hero height, not the 0.80-viewport height.
        int[] tc = AnalyseCameraModel.figureSlotDp(
                AnalyseCameraModel.SUBJECT_X, AnalyseCameraModel.SUBJECT_Y,
                411, 703, 44, 18, -22, -38, 703 - 180);
        assertTrue(Math.abs(tc[0] + 22f - cx) <= 2f);
        assertTrue(tc[1] + 18f < cy
                - AnalyseCameraModel.SUBJECT_MARKER_RADIUS_DP);
        // Markers read as figures, not specks.
        assertTrue(AnalyseCameraModel.SUBJECT_MARKER_RADIUS_DP >= 6);
        assertTrue(AnalyseCameraModel.PLAYER2_MARKER_RADIUS_DP >= 5);
        // Occluder plateau above the baseline by the depth, with
        // the descent allowance swallowing descenders whole:
        // Analyse title margin 76 -> 110, Study margin 120 -> 154.
        assertEquals(110, AnalyseCameraModel.occluderHeightDp(76));
        assertEquals(154, AnalyseCameraModel.occluderHeightDp(120));
        assertEquals(AnalyseCameraModel.OCCLUDER_DEPTH_DP
                        + AnalyseCameraModel.TITLE_DESCENT_DP,
                AnalyseCameraModel.occluderHeightDp(76) - 76);
        // Rail reserve against the real window: full display keeps
        // the 703dp hero; a 760dp window (renders-931 canvas)
        // shrinks it so hero + 96 peek + dock clear fits exactly.
        assertEquals(713, HeroState.heroHeightForWindowDp(891, 891, 96));
        assertEquals(713, HeroState.heroHeightForWindowDp(891, 0, 96));
        int shrunk = HeroState.heroHeightForWindowDp(891, 760, 96);
        assertEquals(608, shrunk);
        assertTrue(shrunk + 96 + HeroState.dockClearDp() <= 760);
        assertTrue("taller window must not grow hero",
                HeroState.heroHeightForWindowDp(891, 1200, 96) == 713);
    }
}
