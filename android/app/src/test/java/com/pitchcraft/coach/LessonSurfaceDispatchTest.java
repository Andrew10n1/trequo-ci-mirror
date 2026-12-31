package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.view.View;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Tier dispatch for every mechanic + all 570 lesson visuals. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonSurfaceDispatchTest {

    @Test public void everyMechanicDispatchesToItsSurface() {
        Context ctx = RuntimeEnvironment.getApplication();
        Object[][] cases = {
                {LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH,
                        TacticalPitchSurfaceView.class},
                {LessonVisual.Tier.T1, LessonVisual.Mechanic.ANCHORED_FIGURES_DATA,
                        TacticalPitchSurfaceView.class},
                {LessonVisual.Tier.T2, LessonVisual.Mechanic.DECISION_FREEZE_FRAME,
                        DecisionFreezeSurfaceView.class},
                {LessonVisual.Tier.T3, LessonVisual.Mechanic.STEP_DIAGRAM,
                        SubjectSurfaceView.class},
                {LessonVisual.Tier.T3, LessonVisual.Mechanic.DECISION_TREE,
                        SubjectSurfaceView.class},
                {LessonVisual.Tier.T3, LessonVisual.Mechanic.EDITABLE_TIMELINE,
                        SubjectSurfaceView.class},
                {LessonVisual.Tier.T3, LessonVisual.Mechanic.COMPARISON_MASK,
                        SubjectSurfaceView.class},
                {LessonVisual.Tier.T3, LessonVisual.Mechanic.SOURCE_MEDIA,
                        SubjectSurfaceView.class},
                {LessonVisual.Tier.T4, LessonVisual.Mechanic.COMPACT_SCENE,
                        CompactLessonSurfaceView.class},
        };
        for (Object[] c : cases) {
            LessonVisual lesson = LessonSurfaceGateTest.lesson("d",
                    (LessonVisual.Tier) c[0], (LessonVisual.Mechanic) c[1]);
            assertEquals(c[1].toString(), c[2],
                    LessonSurfaceView.createTierView(ctx, lesson).getClass());
        }
    }

    @Test public void tierMechanicMismatchFailsFast() {
        Context ctx = RuntimeEnvironment.getApplication();
        try {
            LessonSurfaceView.createTierView(ctx, LessonSurfaceGateTest.lesson(
                    "bad", LessonVisual.Tier.T2, LessonVisual.Mechanic.TACTICAL_PITCH));
            fail("mismatch must throw");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("bad"));
        }
    }

    @Test public void all570LessonsDispatch() {
        List<LessonVisual> all = new ArrayList<>();
        all.addAll(Batch1LessonVisuals.all());
        all.addAll(Batch2LessonVisuals.all());
        all.addAll(Batch3LessonVisuals.all());
        all.addAll(Lessons201To370Visuals.all());
        all.addAll(Lessons371To570Visuals.all());
        assertEquals(570, all.size());
        Map<LessonVisual.Tier, Integer> counts =
                new EnumMap<>(LessonVisual.Tier.class);
        for (LessonVisual lesson : all) {
            LessonVisualRenderer.surfaceFor(lesson); // throws on mismatch
            Integer n = counts.get(lesson.tier);
            counts.put(lesson.tier, n == null ? 1 : n + 1);
            assertEquals(5, lesson.beats.size());
            assertFalse(lesson.gate.revealBeforeCommit);
            assertFalse(lesson.gate.transferBeforeCommit);
        }
        assertEquals(Integer.valueOf(525), counts.get(LessonVisual.Tier.T1)); // +12 remaining-12 conversions retiered to T1 (2026-12-27)
        assertEquals(Integer.valueOf(33), counts.get(LessonVisual.Tier.T2));
        assertEquals(Integer.valueOf(12), counts.get(LessonVisual.Tier.T3));
        assertNull(counts.get(LessonVisual.Tier.T4)); // T4 exhausted by 0259 retiering
    }

    @Test public void localeFallbackIsHonestAndLabelled() {
        LessonVisual.LocalizedText en = LessonVisual.LocalizedText.populated(
                LessonVisual.Locale.EN, "English text", "test");
        LessonVisual.LocalizedText dePending = LessonVisual.LocalizedText.pending(
                LessonVisual.Locale.DE, "test");
        LessonSurfaceModel.Resolved fallback =
                LessonSurfaceModel.resolve(en, dePending, LessonVisual.Locale.DE);
        assertEquals("English text", fallback.text);
        assertTrue(fallback.fallback);
        assertTrue(LessonSurfaceModel.fallbackLabel(LessonVisual.Locale.DE)
                .contains("Englisch"));
        LessonSurfaceModel.Resolved pending = LessonSurfaceModel.resolve(
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.EN, "t"),
                dePending, LessonVisual.Locale.EN);
        assertTrue(pending.pending);
        assertFalse(pending.fallback);
    }

    @Test public void steppedPlaybackMatchesAnimatedFrames() {
        LessonSurfaceModel.Playback p = new LessonSurfaceModel.Playback();
        p.stepForward(); assertEquals(0.25f, p.fraction(), 0.001f);
        p.stepForward(); p.stepForward(); p.stepForward();
        assertEquals(1f, p.fraction(), 0.001f);
        p.stepBack(); assertEquals(0.75f, p.fraction(), 0.001f);
        p.replay(); assertEquals(0f, p.fraction(), 0.001f);
        assertTrue(p.playing());
        p.pause(); assertFalse(p.playing());
        p.play();
        assertFalse(p.advance(500, 1000));
        assertTrue(p.advance(600, 1000));
        assertFalse(p.playing());
    }

    /** Lesson22 pin: tier floor 64dp, locked/freeze plaques
     *  tagged at the floor, freeze visible word 1 EN+DE with the
     *  full sentence in the description. */
    @Test public void tierPlaquesAtExhibitFloor() {
        Context ctx = RuntimeEnvironment.getApplication();
        assertEquals(64, LessonTierSurfaceView.MIN_TARGET_DP);
        assertEquals(1, LessonTierSurfaceView.FREEZE_VISIBLE_WORDS);
        for (boolean de : new boolean[]{false, true}) {
            for (boolean rev : new boolean[]{false, true}) {
                String w = DecisionFreezeSurfaceView.badgeWord(rev, de);
                assertEquals(1, w.trim().split("\\s+").length);
                assertTrue(DecisionFreezeSurfaceView
                        .badgeDescription(rev, de).length() > w.length());
            }
        }
        CompactLessonSurfaceView compact =
                new CompactLessonSurfaceView(ctx);
        compact.bind(LessonSurfaceGateTest.scene(true),
                LessonVisual.Locale.DE);
        View locked = compact.findViewWithTag("lesson-compact-locked");
        assertTrue(locked instanceof TextView);
        assertTrue(((TextView) locked).getText().toString()
                .contains("nicht freigeschaltet"));
        assertTrue(locked.getMinimumHeight()
                >= PremiumUi.dp(ctx, 64));
        DecisionFreezeSurfaceView freeze =
                new DecisionFreezeSurfaceView(ctx);
        freeze.bind(LessonSurfaceGateTest.scene(false),
                LessonVisual.Locale.DE);
        View badge = freeze.findViewWithTag("lesson-freeze-plaque");
        assertTrue(badge instanceof TextView);
        assertEquals("Standbild", ((TextView) badge).getText().toString());
        assertTrue(badge.getContentDescription().toString()
                .contains("entscheide"));
        assertTrue(badge.getMinimumHeight()
                >= PremiumUi.dp(ctx, 64));
    }
}
