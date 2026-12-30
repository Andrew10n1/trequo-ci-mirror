package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Guard tests for the pitch-true freeze/timeline mechanics (owner
 * 2026-12-27): freeze lanes derive from frozen start positions only
 * (never the authored consequence), and timeline phases bind the
 * lesson's own scenes as keyframes with caption labels.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FreezeTimelinePitchTest {

    private static LessonSurfaceModel.PlayerMark player(
            int num, boolean ours, float... path) {
        return new LessonSurfaceModel.PlayerMark(num, ours, path);
    }

    private static LessonSurfaceModel.SceneData scene(
            List<LessonSurfaceModel.PlayerMark> players, float[] ball) {
        return new LessonSurfaceModel.SceneData(null, players, null,
                0.5f, 0.5f, 0.5f, 0.5f, false, ball != null, ball);
    }

    @Test
    public void freezeDecisionIsBallAndLanesAreNeutralOptions() {
        List<LessonSurfaceModel.PlayerMark> players = new ArrayList<>();
        players.add(player(10, true, 0.44f, 0.47f, 0.60f, 0.50f)); // carrier
        players.add(player(7, true, 0.62f, 0.20f, 0.62f, 0.20f));
        players.add(player(9, true, 0.66f, 0.55f, 0.80f, 0.50f));
        players.add(player(6, false, 0.55f, 0.45f, 0.52f, 0.45f));
        FreezeTimelinePitchModel.Freeze freeze = FreezeTimelinePitchModel.freeze(
                scene(players, new float[]{0.44f, 0.47f, 0.66f, 0.55f}));
        assertNotNull(freeze);
        assertTrue(freeze.ballDecision);
        assertEquals(10, freeze.decisionNumber);
        // Two receiver lanes + one space lane; opponent never a target,
        // and no lane is the authored ball endpoint as a marked answer:
        // receiver lanes end on frozen shirts, space lane into open pitch.
        assertEquals(3, freeze.lanes.size());
        for (float[] lane : freeze.lanes) {
            assertTrue(lane[0] >= 0f && lane[0] <= 1f);
            assertTrue(lane[1] >= 0f && lane[1] <= 1f);
        }
    }

    @Test
    public void freezeWithoutBallUsesFocalMoverAndEmptyIsNull() {
        List<LessonSurfaceModel.PlayerMark> players = new ArrayList<>();
        players.add(player(1, true, 0.10f, 0.50f, 0.10f, 0.50f));
        players.add(player(9, true, 0.70f, 0.50f, 0.85f, 0.50f));
        players.add(player(5, false, 0.78f, 0.42f, 0.78f, 0.42f));
        FreezeTimelinePitchModel.Freeze freeze = FreezeTimelinePitchModel.freeze(
                scene(players, null));
        assertNotNull(freeze);
        assertEquals(9, freeze.decisionNumber);
        assertTrue(!freeze.lanes.isEmpty());
        assertNull(FreezeTimelinePitchModel.freeze(
                scene(new ArrayList<>(), null)));
    }

    @Test
    public void phasePointHitsKeyframesAndPhaseIndexSteps() {
        float[] path = {0.2f, 0.5f, 0.5f, 0.3f, 0.8f, 0.5f};
        float[] start = FreezeTimelinePitchModel.phasePoint(path, 3, 0f);
        float[] mid = FreezeTimelinePitchModel.phasePoint(path, 3, 0.5f);
        float[] end = FreezeTimelinePitchModel.phasePoint(path, 3, 1f);
        assertEquals(0.2f, start[0], 0.001f);
        assertEquals(0.5f, mid[0], 0.001f);
        assertEquals(0.3f, mid[1], 0.001f);
        assertEquals(0.8f, end[0], 0.001f);
        assertEquals(0, FreezeTimelinePitchModel.phaseIndex(0f, 4));
        assertEquals(1, FreezeTimelinePitchModel.phaseIndex(0.3f, 4));
        assertEquals(3, FreezeTimelinePitchModel.phaseIndex(1f, 4));
    }

    private static LessonVisual visual(LessonVisual.Tier tier,
                                       LessonVisual.Mechanic mechanic) {
        List<LessonVisual.Beat> beats = new ArrayList<>();
        for (LessonVisual.BeatKind kind : LessonVisual.BeatKind.values()) {
            beats.add(new LessonVisual.Beat(kind,
                    LessonVisual.LocalizedText.populated(LessonVisual.Locale.EN,
                            "SPEC " + kind, "spec"),
                    LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "spec")));
        }
        return new LessonVisual("x-1", "t1", tier, mechanic,
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.EN, "spec"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "spec"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "spec"),
                beats, new LessonVisual.CommitGate(LessonVisual.CommitKind.TAP_CHOICE),
                new LessonVisual.Accessibility(true), "unresolved", "not verified");
    }

    @Test
    public void timelineBindsSceneKeyframesAsPhases() throws Exception {
        JSONObject lesson = new JSONObject("{"
                + "\"title\":\"Week\",\"teachingPoints\":[\"Load.\"],"
                + "\"apply\":[\"Plan.\"],\"transferChallenge\":\"Adapt.\","
                + "\"situationScene\":{\"cap\":\"S.\",\"read\":\"R.\"},"
                + "\"visualTimeline\":{\"mode\":\"authored\",\"items\":["
                + "  {\"label\":\"Tue\",\"value\":0.25},{\"label\":\"Thu\",\"value\":0.75}]},"
                + "\"scenes\":["
                + " {\"cap\":\"Recovery day.\",\"anim\":{\"entities\":["
                + "   {\"type\":\"player\",\"num\":6,\"team\":\"us\",\"path\":[[30,30],[34,30]]},"
                + "   {\"type\":\"ball\",\"path\":[[30,30],[40,30]]}]}},"
                + " {\"cap\":\"Main load.\",\"anim\":{\"entities\":["
                + "   {\"type\":\"player\",\"num\":6,\"team\":\"us\",\"path\":[[60,24],[66,24]]},"
                + "   {\"type\":\"player\",\"num\":9,\"team\":\"us\",\"path\":[[72,36],[76,36]]}]}},"
                + " {\"cap\":\"Activation.\",\"anim\":{\"entities\":["
                + "   {\"type\":\"player\",\"num\":6,\"team\":\"us\",\"path\":[[44,30],[48,30]]},"
                + "   {\"type\":\"ball\",\"path\":[[44,30],[52,30]]}]}}]"
                + "}");
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.EDITABLE_TIMELINE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertNotNull(bound);
        assertEquals(3, bound.scene.phaseLabels.size());
        assertEquals("Main load.", bound.scene.phaseLabels.get(1));
        // Shirt 6 keyframed across all phases; shirt 9 held from phase 2.
        assertEquals(2, bound.scene.players.size());
        for (LessonSurfaceModel.PlayerMark p : bound.scene.players) {
            assertEquals(6, p.path.length);
        }
        assertTrue(bound.scene.ballPresent);
        assertEquals(6, bound.scene.ballPath.length);
        // Editable blocks still bound alongside the pitch.
        assertEquals(2, bound.scene.items.size());
    }

    @Test
    public void flaggedTimelineBindsNoPhasePitch() throws Exception {
        JSONObject lesson = new JSONObject("{"
                + "\"title\":\"Week\",\"teachingPoints\":[\"Load.\"],"
                + "\"apply\":[\"Plan.\"],\"transferChallenge\":\"Adapt.\","
                + "\"situationScene\":{\"cap\":\"S.\",\"read\":\"R.\"},"
                + "\"visualTimeline\":{\"mode\":\"flagged\",\"items\":["
                + "  {\"label\":\"Tue\",\"value\":null}]},"
                + "\"scenes\":["
                + " {\"cap\":\"One.\",\"anim\":{\"entities\":["
                + "   {\"type\":\"player\",\"num\":6,\"team\":\"us\",\"path\":[[30,30],[34,30]]}]}},"
                + " {\"cap\":\"Two.\",\"anim\":{\"entities\":["
                + "   {\"type\":\"player\",\"num\":6,\"team\":\"us\",\"path\":[[60,24],[66,24]]}]}}]"
                + "}");
        LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                visual(LessonVisual.Tier.T3, LessonVisual.Mechanic.EDITABLE_TIMELINE),
                lesson, null, "EN", false,
                LessonSceneAdapter.CommitPolicy.NEUTRAL);
        assertNotNull(bound);
        assertTrue(bound.scene.phaseLabels.isEmpty());
        assertTrue(bound.scene.players.isEmpty());
    }
}
