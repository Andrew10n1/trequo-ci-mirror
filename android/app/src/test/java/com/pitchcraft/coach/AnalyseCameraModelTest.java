package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Camera landmarks/parallax/stagger + evidence honesty enforcement. */
public class AnalyseCameraModelTest {


    @Test public void landmarksContinuousRestToSettledBoard() {
        float w = 1080f, h = 800f;
        // Ball / #7 / #8 landmarks move monotonically through the
        // flat-board push-in, no identity jump, always in frame.
        float[][] pts = {{0.5f, 0.5f}, {0.72f, 0.18f}, {0.6f, 0.42f}, {0f, 0f}, {1f, 1f},
                {0.72f, 0.82f}, {0.62f, 0.58f}}; // #7 / #8 anchored pair
        for (float[] p : pts) {
            float prev = -1f;
            for (int i = 0; i <= 10; i++) {
                float d = AnalyseCameraModel.landmarkDriftPx(
                        p[0], p[1], w, h, 0f, i / 10f);
                assertTrue(d >= prev - 0.01f);
                prev = d;
            }
            for (float f : new float[]{0f, 0.55f, 1f}) {
                float[] px = AnalyseCameraModel.project(p[0], p[1], w, h, f);
                assertTrue(px[0] >= 0 && px[0] <= w && px[1] >= 0 && px[1] <= h);
            }
        }
        // Centre landmark x is pinned by symmetry at every fraction.
        for (float f = 0f; f <= 1.001f; f += 0.25f) {
            assertEquals(w / 2f,
                    AnalyseCameraModel.project(0.5f, 0.5f, w, h, Math.min(1f, f))[0], 0.01f);
        }
    }


    @Test public void parallaxAndSteppedCameraFollowTokens() {
        assertEquals(160f, AnalyseCameraModel.foregroundOffsetPx(100f), 0.01f);
        assertEquals(50f, AnalyseCameraModel.backgroundOffsetPx(100f), 0.01f);
        assertEquals(0L, AnalyseCameraModel.staggerDelayMs(0));
        assertEquals((long) MotionTokens.TYPE_STAGGER_MS, AnalyseCameraModel.staggerDelayMs(1));
        assertEquals(3, AnalyseCameraModel.staggerScheduleMs(3).size());
        assertEquals(0f, AnalyseCameraModel.steppedCamera(-1), 0.001f);
        assertEquals(1f, AnalyseCameraModel.steppedCamera(99), 0.001f);
    }


    @Test public void flatBoardIsRectangularAtEveryFraction() {
        // Owner 2026-12-22: no earth/dome. Top edge straight
        // (corner, apex and corner share one y), sides vertical,
        // corners are corners -- at rest, mid and settled.
        float w = 390f, h = 460f;
        for (float f : new float[]{0f, 0.3f, 0.55f, 1f}) {
            float[] tl = AnalyseCameraModel.project(0f, 0f, w, h, f);
            float[] topMid = AnalyseCameraModel.project(0.5f, 0f, w, h, f);
            float[] tr = AnalyseCameraModel.project(1f, 0f, w, h, f);
            float[] bl = AnalyseCameraModel.project(0f, 1f, w, h, f);
            float[] br = AnalyseCameraModel.project(1f, 1f, w, h, f);
            assertEquals(tl[1], topMid[1], 0.01f);
            assertEquals(tl[1], tr[1], 0.01f);
            assertEquals(bl[1], br[1], 0.01f);
            assertEquals(tl[0], bl[0], 0.01f);
            assertEquals(tr[0], br[0], 0.01f);
            // Full-width board, never a 74%W disc.
            assertTrue("board width f=" + f, (tr[0] - tl[0]) / w >= 0.93f);
            // Linear mapping: pitch x maps proportionally (no
            // spherical foreshortening of meridians/latitudes).
            float[] q1 = AnalyseCameraModel.project(0.25f, 0.5f, w, h, f);
            float[] q3 = AnalyseCameraModel.project(0.75f, 0.5f, w, h, f);
            assertEquals((tr[0] - tl[0]) / 2f, q3[0] - q1[0], 0.01f);
            assertEquals(q1[1], q3[1], 0.01f);
        }
    }

    @Test public void unavailableRowCannotCarryNumber() {
        AnalyseCameraModel.EvidenceRow u = AnalyseCameraModel.EvidenceRow.unavailable(
                "Pressing intensity", "no tracking data for this match", "lane-inside");
        assertNull(u.value);
        assertTrue(u.line().contains("unavailable"));
        try {
            new AnalyseCameraModel.EvidenceRow("x", "42",
                    AnalyseCameraModel.Provenance.UNAVAILABLE, "why", "");
            fail("unavailable with a value must be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            new AnalyseCameraModel.EvidenceRow("x", null,
                    AnalyseCameraModel.Provenance.MEASURED, "source", "");
            fail("measured without a value must be rejected");
        } catch (IllegalArgumentException expected) { }
        AnalyseCameraModel.EvidenceRow m = new AnalyseCameraModel.EvidenceRow(
                "Nearest opponent", "3.2 m", AnalyseCameraModel.Provenance.MEASURED,
                "observed positions", "ball");
        assertTrue(m.line().contains("Measured"));
    }


    @Test public void flatBoardFullWidthPushInAndCarrierBall() {
        // Scene capture frame 390x460dp. Rest board 93%W,
        // 7%..93%H; settled 97%W, 4%..96%H; push-in monotonic,
        // centre pinned, whole board always in frame.
        float w = 390f, h = 460f;
        float[] rest = AnalyseCameraModel.boardRect(w, h, 0f);
        assertEquals(0.93f, (rest[2] - rest[0]) / w, 0.001f);
        assertEquals(0.07f, rest[1] / h, 0.001f);
        assertEquals(0.93f, rest[3] / h, 0.001f);
        float[] settled = AnalyseCameraModel.boardRect(w, h, 1f);
        assertEquals(0.97f, (settled[2] - settled[0]) / w, 0.001f);
        assertEquals(0.04f, settled[1] / h, 0.001f);
        assertEquals(0.96f, settled[3] / h, 0.001f);
        float prevW = -1f;
        for (float f = 0f; f <= 1.001f; f += 0.1f) {
            float[] r = AnalyseCameraModel.boardRect(w, h, Math.min(1f, f));
            assertTrue(r[2] - r[0] >= prevW - 0.01f);
            assertEquals(w / 2f, (r[0] + r[2]) / 2f, 0.01f);
            assertTrue(r[0] >= 0 && r[2] <= w && r[1] >= 0 && r[3] <= h);
            prevW = r[2] - r[0];
        }
        // Tall frame too: board stays full-width rectangular.
        float[] tall = AnalyseCameraModel.boardRect(390f, 844f, 0f);
        assertEquals(0.93f, (tall[2] - tall[0]) / 390f, 0.001f);
        // Ball at the carrier's foot clears the numeral: offset
        // distance minus ball radius (0.45r) leaves the glyph zone,
        // toward pitch centre and the near side. #7 ballX 0.72.
        float[] off = AnalyseCameraModel.carrierBallOffsetPx(0.72f, 12f);
        assertTrue(off[0] < 0f && off[1] > 0f);
        assertTrue(Math.hypot(off[0], off[1]) - 0.45f * 12f > 0.6f * 12f);
        float[] offL = AnalyseCameraModel.carrierBallOffsetPx(0.28f, 12f);
        assertTrue(offL[0] > 0f && offL[1] > 0f);
    }


    @Test public void midFractionIsStillFlatBoardNotSphere() {
        // The old detail hold (f=0.55) drew a 94%W sphere. Now the
        // mid fraction is the same flat rectangle, part-pushed-in:
        // straight edges, corners unpulled, markings unbowed.
        float w = 390f, h = 460f, f = 0.55f;
        float[] r = AnalyseCameraModel.boardRect(w, h, f);
        assertTrue((r[2] - r[0]) / w > 0.93f && (r[2] - r[0]) / w < 0.97f);
        float[] corner = AnalyseCameraModel.project(0f, 0f, w, h, f);
        assertEquals(r[0], corner[0], 0.01f);
        assertEquals(r[1], corner[1], 0.01f);
        // Meridian x=0.25 is vertical: same x at top, middle, bottom.
        float mx = AnalyseCameraModel.project(0.25f, 0f, w, h, f)[0];
        assertEquals(mx, AnalyseCameraModel.project(0.25f, 0.5f, w, h, f)[0], 0.01f);
        assertEquals(mx, AnalyseCameraModel.project(0.25f, 1f, w, h, f)[0], 0.01f);
        // Latitude y=0.25 is horizontal: same y left, centre, right.
        float ly = AnalyseCameraModel.project(0f, 0.25f, w, h, f)[1];
        assertEquals(ly, AnalyseCameraModel.project(0.5f, 0.25f, w, h, f)[1], 0.01f);
        assertEquals(ly, AnalyseCameraModel.project(1f, 0.25f, w, h, f)[1], 0.01f);
    }

    @Test public void pitchMarkingsRegulationAndProjectedInFrame() {
        // Cycle 2 (renders-931): wireframe globe grid, no pitch
        // identity. Markings are regulation proportions (105x68)
        // in pitch space, projected onto the flat board.
        float[] boxA = AnalyseCameraModel.penaltyBox(true);
        float[] boxO = AnalyseCameraModel.penaltyBox(false);
        assertEquals(16.5f / 105f, boxA[2] - boxA[0], 0.001f);
        assertEquals(40.32f / 68f, boxA[3] - boxA[1], 0.001f);
        assertEquals(1f, boxA[2], 0.001f);
        assertEquals(0f, boxO[0], 0.001f);
        // Mirror symmetry between ends.
        assertEquals(boxO[2], 1f - boxA[0], 0.001f);
        assertEquals(boxO[1], boxA[1], 0.001f);
        float[] six = AnalyseCameraModel.sixYardBox(true);
        assertTrue(six[0] > boxA[0] && six[1] > boxA[1]
                && six[3] < boxA[3]);
        // Penalty spot inside its box, 11m from goal.
        float[] spot = AnalyseCameraModel.penaltySpot(true);
        assertEquals(1f - 11f / 105f, spot[0], 0.001f);
        assertTrue(spot[0] > boxA[0] && spot[0] < boxA[2]);
        // Centre circle: radius per axis, inside the pitch, and
        // clear of both boxes (no overlap with box edge).
        for (int i = 0; i < 16; i++) {
            float[] pt = AnalyseCameraModel.centreCirclePoint(
                    (float) (i / 16f * 2f * Math.PI));
            assertTrue(pt[0] > boxO[2] && pt[0] < boxA[0]);
            assertTrue(pt[1] > 0f && pt[1] < 1f);
        }
        // Penalty arc: drawn part only outside the box, apex
        // toward centre at 9.15m from the spot.
        float[] apex = AnalyseCameraModel.penaltyArcPoint(true, 0f);
        assertNotNull(apex);
        assertTrue(apex[0] < boxA[0]);
        assertEquals(spot[0] - 9.15f / 105f, apex[0], 0.001f);
        assertNull(AnalyseCameraModel.penaltyArcPoint(
                true, (float) (Math.PI / 2f)));
        assertNotNull(AnalyseCameraModel.penaltyArcPoint(false, 0f));
        // Every marking point projects inside the frame at rest,
        // mid and settled (390x460 capture frame).
        float w = 390f, h = 460f;
        java.util.List<float[]> pts = new java.util.ArrayList<>();
        pts.add(new float[]{boxA[0], boxA[1]});
        pts.add(new float[]{boxA[0], boxA[3]});
        pts.add(new float[]{boxO[2], boxO[1]});
        pts.add(spot);
        pts.add(apex);
        for (int i = 0; i < 8; i++) pts.add(
                AnalyseCameraModel.centreCirclePoint(
                        (float) (i / 8f * 2f * Math.PI)));
        for (float f : new float[]{0f, 0.55f, 1f}) {
            for (float[] pt : pts) {
                float[] px = AnalyseCameraModel.project(
                        pt[0], pt[1], w, h, f);
                assertTrue("marking in frame f=" + f,
                        px[0] >= 0 && px[0] <= w && px[1] >= 0 && px[1] <= h);
            }
        }
        // Attacking box front edge is left of its goal edge at
        // every fraction (markings never fold).
        for (float f = 0f; f <= 1.001f; f += 0.1f) {
            float ff = Math.min(1f, f);
            assertTrue(AnalyseCameraModel.project(boxA[0], 0.5f, w, h, ff)[0]
                    < AnalyseCameraModel.project(1f, 0.5f, w, h, ff)[0]);
        }
    }


    @Test public void boardPushInIsGentleAndBounded() {
        // Whole camera move is a few percent: rest->settled grows
        // width by 4%W and height by 6%H, never a morph.
        float w = 390f, h = 460f;
        float[] rest = AnalyseCameraModel.boardRect(w, h, 0f);
        float[] settled = AnalyseCameraModel.boardRect(w, h, 1f);
        assertEquals(0.04f, ((settled[2] - settled[0])
                - (rest[2] - rest[0])) / w, 0.001f);
        assertEquals(0.06f, ((settled[3] - settled[1])
                - (rest[3] - rest[1])) / h, 0.001f);
        // Out-of-range fractions clamp to the same boards.
        assertEquals(rest[0], AnalyseCameraModel.boardRect(w, h, -1f)[0], 0.01f);
        assertEquals(settled[0], AnalyseCameraModel.boardRect(w, h, 2f)[0], 0.01f);
    }

    @Test public void drawnDiscsSeparateWithoutMovingAuthoredPositions() {
        // Owner 2026-12-22: #7/#2 sit closer than one disc
        // diameter and drew as overlapping stickers. Drawn
        // centres must clear each other; authored input untouched;
        // already-clear discs do not move.
        float[][] pos = {{100f, 100f}, {112f, 104f}, {300f, 300f}};
        float[] radii = {16f, 15f, 16f};
        float[][] out = AnalyseCameraModel.separateDiscs(pos, radii);
        double d = Math.hypot(out[1][0] - out[0][0],
                out[1][1] - out[0][1]);
        assertTrue("discs still overlap: " + d,
                d >= (16f + 15f) * 1.08f - 0.01f);
        assertEquals(100f, pos[0][0], 0.001f);
        assertEquals(112f, pos[1][0], 0.001f);
        assertEquals(300f, out[2][0], 0.001f);
        assertEquals(300f, out[2][1], 0.001f);
    }

    @Test public void studyFigureSlotsAnchorToLandmarksAndStayOutOfTitleZone() {
        // 411dp-wide phone, 0.80 x 891dp world, 148x54 figure.
        int hero = 713, maxBottom = hero - 336;
        // CI978 offsets: ring (0.125H) still struck share label
        // and passes figure at the cycle-4 offsets.
        assertEquals(-176, AnalyseStudyWorld.SHARE_OFFSET_Y_DP);
        // -168 (was -180): passes figure staggered below the quiet
        // share line so the pair no longer crowds the hero top.
        assertEquals(-168, AnalyseStudyWorld.PASSES_OFFSET_Y_DP);
        int[] share = AnalyseCameraModel.figureSlotDp(
                AnalyseCameraModel.SUBJECT_X, AnalyseCameraModel.SUBJECT_Y,
                411, hero, 148, 54,
                AnalyseStudyWorld.SHARE_OFFSET_X_DP,
                AnalyseStudyWorld.SHARE_OFFSET_Y_DP, maxBottom);
        // Above-left of the ringed subject landmark (238, 293);
        // settled 117..171dp sits above the ring top (204dp) and
        // the leader start, so ring/leader cannot cross it.
        assertEquals(72, share[0]);
        assertEquals(117, share[1]);
        float[] leader = AnalyseCameraModel.subjectLeaderStartPx(
                238f, 293f, AnalyseCameraModel.ringRadiusPx(hero));
        assertTrue("share bottom " + (share[1] + 54)
                + " above leader " + leader[1],
                share[1] + 54 < leader[1]);
        int[] passes = AnalyseCameraModel.figureSlotDp(
                AnalyseCameraModel.PLAYER2_X, AnalyseCameraModel.PLAYER2_Y,
                411, hero, AnalyseStudyWorld.PASSES_FIGURE_W_DP, 54,
                AnalyseStudyWorld.PASSES_OFFSET_X_DP,
                AnalyseStudyWorld.PASSES_OFFSET_Y_DP, maxBottom);
        // Above-right of the second player (284, 342) in the
        // narrower 118dp box, clamped to the 12dp right margin:
        // x=281..399dp, y=174..228dp, clear of the player2 trail
        // start (310dp) and title zone even after anchor travel.
        assertEquals(281, passes[0]); // CI981: slot rounding
        assertEquals(174, passes[1]);
        float[] trail = AnalyseCameraModel.player2TrailStartPx(
                284f, 342f, 1f);
        assertTrue(passes[1] + 54 < trail[1]);
        assertTrue(passes[1] + 54 + 24 <= hero - 336 + 54);
        // A landmark at the frame foot cannot drag its figure into
        // the title/controls zone or under the dock.
        int[] low = AnalyseCameraModel.figureSlotDp(0.5f, 0.98f,
                411, hero, 148, 54, 0, 24, maxBottom);
        assertTrue(low[1] + 54 <= maxBottom);
        int[] edge = AnalyseCameraModel.figureSlotDp(1f, 0f,
                411, hero, 148, 54, 18, -76, maxBottom);
        assertTrue(edge[0] >= 12 && edge[0] + 148 <= 411 - 12);
        assertTrue(edge[1] >= 12);
    }

    @Test public void figureClampsKeepTextInsideNarrowerFrame() {
        // CI #843: slot clamped for a 411dp display (left 251dp) laid
        // out in a 360dp-wide window (1080px at density 3) put the
        // 148dp passes figure's text past the right edge. The layout
        // clamp pulls it to the 12dp margin: 1080-36-444 = 600px.
        assertEquals(600, AnalyseCameraModel.clampFigureLeftPx(
                753, 444, 1080, 36));
        // Already inside: untouched. Past the left margin: pulled in.
        assertEquals(216, AnalyseCameraModel.clampFigureLeftPx(
                216, 444, 1080, 36));
        assertEquals(36, AnalyseCameraModel.clampFigureLeftPx(
                0, 444, 1080, 36));
        // No frame yet: no opinion.
        assertEquals(753, AnalyseCameraModel.clampFigureLeftPx(
                753, 444, 0, 36));
        // Camera travel stops at the margin: a figure already at the
        // right margin cannot translate further right, and one at the
        // left margin cannot translate further left.
        assertEquals(0f, AnalyseCameraModel.clampFigureTranslationXPx(
                72f, 600, 444, 1080, 36), 0.001f);
        assertEquals(0f, AnalyseCameraModel.clampFigureTranslationXPx(
                -72f, 36, 444, 1080, 36), 0.001f);
        assertEquals(72f, AnalyseCameraModel.clampFigureTranslationXPx(
                72f, 216, 444, 1080, 36), 0.001f);
    }

    @Test public void discShadeDerivesFromToken() {
        // Flat stripe tone: shadeColor lightens toward
        // white / darkens toward black from the token colour,
        // alpha preserved, channels clamped.
        int base = PremiumUi.SCENE_OURS;
        int light = ScenePitchView.shadeColor(base, 1.45f);
        int dark = ScenePitchView.shadeColor(base, 0.55f);
        assertTrue(((light >> 16) & 0xFF)
                > ((base >> 16) & 0xFF));
        assertTrue(((dark >> 16) & 0xFF)
                < ((base >> 16) & 0xFF));
        assertEquals(255, (light >>> 24));
        assertEquals(255,
                ScenePitchView.shadeColor(base, 4f) >>> 24);
    }
}
