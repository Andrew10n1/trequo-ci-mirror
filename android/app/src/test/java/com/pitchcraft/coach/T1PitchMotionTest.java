package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * T1 (376 lessons) video-grammar motion + adapter honesty: flat-board
 * camera, Qatar attention zone, Awwwards cadence, Netflix ball easing,
 * authored polyline paths, no fabricated ball, diagram-anchored figures.
 * Robolectric for the org.json adapter cases (same convention as
 * LessonSceneAdapterTest); the motion cases are pure.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class T1PitchMotionTest {

    @Test public void cameraIsMonotonicAcrossBeatsAndSettles() {
        float prev = -1f;
        for (LessonVisual.BeatKind beat : LessonVisual.BeatKind.values()) {
            for (float f : new float[]{0f, 0.5f, 1f}) {
                float cam = T1PitchMotion.cameraAt(beat, f);
                assertTrue(beat + "@" + f, cam >= prev - 0.001f);
                prev = cam;
            }
        }
        assertEquals(0f, T1PitchMotion.cameraAt(
                LessonVisual.BeatKind.SITUATION, 0f), 0.001f);
        // Flat board at every beat: rectangular, full-width.
        float[] rect = AnalyseCameraModel.boardRect(390f, 320f,
                T1PitchMotion.cameraAt(LessonVisual.BeatKind.SITUATION, 1f));
        assertTrue((rect[2] - rect[0]) / 390f >= 0.93f);
        assertEquals(0.55f, T1PitchMotion.cameraAt(
                LessonVisual.BeatKind.COMMIT, 0.3f), 0.001f);
        assertEquals(1f, T1PitchMotion.cameraAt(
                LessonVisual.BeatKind.TRANSFER, 0f), 0.001f);
    }

    @Test public void cadenceMatchesAwwwardsStaggerAndUncover() {
        assertEquals(0f, T1PitchMotion.cadenceProgress(0, 0), 0.001f);
        assertEquals(1f, T1PitchMotion.cadenceProgress(350, 0), 0.001f);
        assertEquals(0f, T1PitchMotion.cadenceProgress(249, 1), 0.001f);
        assertEquals(0.5f, T1PitchMotion.cadenceProgress(250 + 175, 1), 0.001f);
        assertEquals(250L * 3 + 350L, T1PitchMotion.cadenceSpanMs(4));
        // Reduced-motion settled state: every block uncovered.
        assertEquals(1f, T1PitchMotion.cadenceProgress(Long.MAX_VALUE / 2, 5),
                0.001f);
    }

    @Test public void ballIsFastAttackPlayersEaseInOut() {
        // Netflix: ~58% travel at 35% time for the ball.
        float ball = T1PitchMotion.ballFraction(0.35f);
        assertTrue(ball > 0.50f && ball < 0.65f);
        assertEquals(0.5f, T1PitchMotion.runFraction(0.5f), 0.001f);
        assertTrue(T1PitchMotion.runFraction(0.25f) < 0.25f);
        assertEquals(MotionTokens.APPROACH_MS,
                T1PitchMotion.durationMs(LessonVisual.BeatKind.SITUATION));
        assertEquals(MotionTokens.REVEAL_MS,
                T1PitchMotion.durationMs(LessonVisual.BeatKind.REVEAL));
        assertEquals(MotionTokens.HERO_SWAP_MS,
                T1PitchMotion.durationMs(LessonVisual.BeatKind.TRANSFER));
    }

    @Test public void parallaxLayersLeadAndLagMid() {
        float travel = 14f;
        assertEquals(0f, T1PitchMotion.parallaxOffsetPx(1f,
                MotionTokens.PARALLAX_MID, travel), 0.001f);
        assertTrue(T1PitchMotion.parallaxOffsetPx(1f,
                MotionTokens.PARALLAX_FG, travel) > 0f);
        assertTrue(T1PitchMotion.parallaxOffsetPx(1f,
                MotionTokens.PARALLAX_BG, travel) < 0f);
        assertEquals(0f, T1PitchMotion.parallaxOffsetPx(0f,
                MotionTokens.PARALLAX_FG, travel), 0.001f);
    }

    @Test public void authoredPolylineIsFollowedNotChord() {
        // L-shaped run: halfway by arc length is the corner, not the
        // chord midpoint (0.25, 0.25).
        float[] path = {0f, 0f, 0.5f, 0f, 0.5f, 0.5f};
        float[] mid = T1PitchMotion.pathPointAt(path, 0.5f);
        assertEquals(0.5f, mid[0], 0.001f);
        assertEquals(0f, mid[1], 0.001f);
        LessonSurfaceModel.PlayerMark p =
                new LessonSurfaceModel.PlayerMark(8, true, path);
        assertTrue(p.moves());
        assertEquals(0.5f, p.xAt(0.5f), 0.001f);
        assertFalse(new LessonSurfaceModel.PlayerMark(4, true,
                0.3f, 0.3f, 0.3f, 0.3f).moves());
    }

    @Test public void attentionZoneFromMoversOnly() {
        LessonSurfaceModel.PlayerMark mover = new LessonSurfaceModel.PlayerMark(
                7, true, 0.7f, 0.8f, 0.9f, 0.8f);
        LessonSurfaceModel.PlayerMark still = new LessonSurfaceModel.PlayerMark(
                4, true, 0.1f, 0.1f, 0.1f, 0.1f);
        float[] zone = T1PitchMotion.attentionZone(
                Arrays.asList(mover, still), false, null);
        assertTrue(zone[0] <= 0.7f && zone[2] >= 0.9f);
        assertTrue(zone[0] > 0.1f); // static player does not widen the lane
        // All-static / empty scenes invent no mask.
        assertNull(T1PitchMotion.attentionZone(
                Collections.singletonList(still), false, null));
        assertNull(T1PitchMotion.attentionZone(
                Collections.emptyList(), false, null));
    }

    private static LessonVisual t1(LessonVisual.Mechanic mechanic) {
        java.util.List<LessonVisual.Beat> beats = new java.util.ArrayList<>();
        for (LessonVisual.BeatKind kind : LessonVisual.BeatKind.values()) {
            beats.add(new LessonVisual.Beat(kind,
                    LessonVisual.LocalizedText.pending(LessonVisual.Locale.EN, "s"),
                    LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "s")));
        }
        return new LessonVisual("x-1", "t1", LessonVisual.Tier.T1, mechanic,
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.EN, "s"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "s"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "s"),
                beats, new LessonVisual.CommitGate(LessonVisual.CommitKind.TAP_TARGET),
                new LessonVisual.Accessibility(true), "unresolved", "not verified");
    }

    @Test public void adapterKeepsFullPathAndHonestBallAbsence() throws Exception {
        JSONObject lesson = new JSONObject("{"
                + "\"title\":\"T\",\"teachingPoints\":[\"Point one.\"],"
                + "\"situationScene\":{\"cap\":\"Cap.\"},"
                + "\"scenes\":[{\"cap\":\"S.\",\"anim\":{\"entities\":["
                + "  {\"type\":\"player\",\"num\":8,\"team\":\"us\","
                + "   \"path\":[[60,33],[72,33],[85,30]]}]}}],"
                + "\"quiz\":[{\"q\":\"Q?\",\"opts\":[\"A\",\"B\"],\"correct\":0,"
                + "  \"why\":\"W\"}]}");
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                t1(LessonVisual.Mechanic.TACTICAL_PITCH), lesson, null, "EN",
                false, LessonSceneAdapter.CommitPolicy.QUIZ_FIRST);
        assertEquals(1, bound.scene.players.size());
        assertEquals(6, bound.scene.players.get(0).path.length);
        // No ball entity: flagged and not fabricated.
        assertFalse(bound.scene.ballPresent);
        assertNull(bound.scene.ballPath);
        assertTrue(bound.gaps.contains(LessonSceneAdapter.Gap.BALL_MISSING));
    }

    @Test public void anchoredItemsUseDiagramGeometryNotNodeCopy() throws Exception {
        JSONObject lesson = new JSONObject("{"
                + "\"title\":\"T\",\"teachingPoints\":[\"Point one.\",\"Point two.\"],"
                + "\"situationScene\":{\"cap\":\"Cap.\",\"diagram\":{\"nodes\":["
                + "  {\"id\":\"n1\",\"x\":2,\"y\":1,\"w\":44,\"h\":17,"
                + "   \"title\":\"WEAK SECRET\",\"role\":\"weak\"},"
                + "  {\"id\":\"n2\",\"x\":54,\"y\":21.5,\"w\":44,\"h\":17,"
                + "   \"title\":\"WHY SECRET\",\"role\":\"why\"}]}},"
                + "\"scenes\":[],"
                + "\"quiz\":[{\"q\":\"Q?\",\"opts\":[\"A\",\"B\"],\"correct\":0,"
                + "  \"why\":\"W\"}]}");
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                t1(LessonVisual.Mechanic.ANCHORED_FIGURES_DATA), lesson, null,
                "EN", false, LessonSceneAdapter.CommitPolicy.QUIZ_FIRST);
        assertEquals(2, bound.scene.items.size());
        assertTrue(bound.scene.items.get(0).anchored());
        assertEquals(0.24f, bound.scene.items.get(0).anchorX, 0.01f);
        // Node misconception/why copy never enters the scene.
        for (LessonSurfaceModel.SubjectItem item : bound.scene.items) {
            assertFalse(String.valueOf(item.labelEn).contains("SECRET"));
            assertEquals(0f, item.value, 0.001f); // no invented figure
        }
        assertTrue(bound.gaps.contains(
                LessonSceneAdapter.Gap.ANCHORED_FIGURES_ABSENT));
        assertTrue(bound.gaps.contains(
                LessonSceneAdapter.Gap.PLAYERS_MISSING));
    }
}
