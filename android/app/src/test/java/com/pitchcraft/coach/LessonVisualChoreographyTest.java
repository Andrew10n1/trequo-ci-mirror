package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * T2/T3/T4 lesson-visual choreography contract (194 lessons): mask,
 * parallax, peek and cadence come from MotionTokens reference beats,
 * subject-appropriate per mechanic, with no invented timings.
 */
public class LessonVisualChoreographyTest {

    @Test public void t2FreezeFrameUsesHeroSwapAndParallax() {
        LessonVisualChoreography.Spec spec = LessonVisualChoreography
                .forMechanic(LessonVisual.Mechanic.DECISION_FREEZE_FRAME);
        assertEquals(MotionTokens.HERO_SWAP_MS, spec.basePlaybackMs);
        assertEquals(MotionTokens.MASK_FEATHER_DP, spec.maskFeatherDp);
        assertEquals(MotionTokens.TYPE_FEATHER_DP, spec.typeFeatherDp);
        assertTrue(spec.sceneParallax);
        assertFalse(spec.rowCadence);
    }

    @Test public void t3RowsCadenceAtDataStaggerHardEdge() {
        for (LessonVisual.Mechanic m : new LessonVisual.Mechanic[]{
                LessonVisual.Mechanic.STEP_DIAGRAM,
                LessonVisual.Mechanic.DECISION_TREE,
                LessonVisual.Mechanic.EDITABLE_TIMELINE,
                LessonVisual.Mechanic.SOURCE_MEDIA}) {
            LessonVisualChoreography.Spec spec =
                    LessonVisualChoreography.forMechanic(m);
            assertEquals(m.name(), MotionTokens.DATA_STAGGER_MS, spec.staggerMs);
            assertEquals(m.name(), 0, spec.maskFeatherDp);
            assertTrue(m.name(), spec.rowCadence);
            assertFalse(m.name(), spec.sceneParallax);
        }
        // 4 blocks fill the measured 1.1s Awwwards data phase.
        assertEquals(1100, LessonVisualChoreography
                .playbackMs(LessonVisual.Mechanic.STEP_DIAGRAM, 4));
        assertEquals(MotionTokens.TYPE_REVEAL_MS, LessonVisualChoreography
                .playbackMs(LessonVisual.Mechanic.STEP_DIAGRAM, 1));
    }

    @Test public void t3ComparisonIsSoftMaskNotAlpha() {
        LessonVisualChoreography.Spec spec = LessonVisualChoreography
                .forMechanic(LessonVisual.Mechanic.COMPARISON_MASK);
        assertEquals(MotionTokens.MASK_FEATHER_DP, spec.maskFeatherDp);
        assertEquals(MotionTokens.REVEAL_MS, spec.basePlaybackMs);
        assertFalse(spec.rowCadence);
    }

    @Test public void t4CompactUsesCoverExpandAndParallax() {
        LessonVisualChoreography.Spec spec = LessonVisualChoreography
                .forMechanic(LessonVisual.Mechanic.COMPACT_SCENE);
        assertEquals(MotionTokens.COVER_EXPAND_MS, spec.basePlaybackMs);
        assertTrue(spec.sceneParallax);
    }

    @Test public void t1UnchangedApproachNoParallax() {
        for (LessonVisual.Mechanic m : new LessonVisual.Mechanic[]{
                LessonVisual.Mechanic.TACTICAL_PITCH,
                LessonVisual.Mechanic.ANCHORED_FIGURES_DATA}) {
            LessonVisualChoreography.Spec spec =
                    LessonVisualChoreography.forMechanic(m);
            assertEquals(MotionTokens.APPROACH_MS, spec.basePlaybackMs);
            assertFalse(spec.sceneParallax);
        }
    }

    @Test public void parallaxLayersKeepMeasuredRelationship() {
        assertEquals(MotionTokens.PARALLAX_FG, LessonVisualChoreography
                .parallaxFactor(LessonVisualChoreography.Layer.FOREGROUND), 0f);
        assertEquals(MotionTokens.PARALLAX_MID, LessonVisualChoreography
                .parallaxFactor(LessonVisualChoreography.Layer.MIDGROUND), 0f);
        assertEquals(MotionTokens.PARALLAX_BG, LessonVisualChoreography
                .parallaxFactor(LessonVisualChoreography.Layer.BACKGROUND), 0f);
        // Midground anchored at every fraction; composed frame at 0.5.
        for (float f : new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}) {
            assertEquals(0f, LessonVisualChoreography.parallaxOffsetDp(
                    LessonVisualChoreography.Layer.MIDGROUND, f), 0f);
        }
        assertEquals(0f, LessonVisualChoreography.parallaxOffsetDp(
                LessonVisualChoreography.Layer.FOREGROUND, 0.5f), 0f);
        float fg = LessonVisualChoreography.parallaxOffsetDp(
                LessonVisualChoreography.Layer.FOREGROUND, 1f);
        float bg = LessonVisualChoreography.parallaxOffsetDp(
                LessonVisualChoreography.Layer.BACKGROUND, 1f);
        assertTrue(fg > 0f && bg < 0f);
        assertTrue(Math.abs(fg) <= 8f && Math.abs(bg) <= 8f);
        // Out-of-range fractions clamp, never overshoot the frame.
        assertEquals(fg, LessonVisualChoreography.parallaxOffsetDp(
                LessonVisualChoreography.Layer.FOREGROUND, 2f), 0f);
    }

    @Test public void peekIsNextBeatLabelOnlyAndEndsAtTransfer() {
        assertEquals(LessonVisual.BeatKind.ATTENTION,
                LessonVisualChoreography.peekBeat(LessonVisual.BeatKind.SITUATION));
        assertEquals(LessonVisual.BeatKind.COMMIT,
                LessonVisualChoreography.peekBeat(LessonVisual.BeatKind.ATTENTION));
        assertEquals(LessonVisual.BeatKind.REVEAL,
                LessonVisualChoreography.peekBeat(LessonVisual.BeatKind.COMMIT));
        assertEquals(LessonVisual.BeatKind.TRANSFER,
                LessonVisualChoreography.peekBeat(LessonVisual.BeatKind.REVEAL));
        assertNull(LessonVisualChoreography.peekBeat(LessonVisual.BeatKind.TRANSFER));
        for (LessonVisual.Mechanic m : LessonVisual.Mechanic.values()) {
            assertEquals(m.name(), MotionTokens.NEIGHBOUR_PEEK_FRACTION,
                    LessonVisualChoreography.forMechanic(m).peekFraction, 0f);
        }
    }
}
