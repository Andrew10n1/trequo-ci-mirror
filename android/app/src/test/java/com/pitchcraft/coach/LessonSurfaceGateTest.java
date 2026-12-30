package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Commit gate across T1-T4: reveal/transfer absent (GONE, text unset,
 * provider uninvoked) before commit; commit locks; back re-closes.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonSurfaceGateTest {

    static LessonVisual lesson(String id, LessonVisual.Tier tier,
                               LessonVisual.Mechanic mechanic) {
        List<LessonVisual.Beat> beats = new ArrayList<>();
        for (LessonVisual.BeatKind kind : LessonVisual.BeatKind.values()) {
            beats.add(new LessonVisual.Beat(kind,
                    LessonVisual.LocalizedText.populated(
                            LessonVisual.Locale.EN, kind + " en", "test"),
                    LessonVisual.LocalizedText.pending(
                            LessonVisual.Locale.DE, "test")));
        }
        return new LessonVisual(id, "t", tier, mechanic,
                LessonVisual.LocalizedText.populated(
                        LessonVisual.Locale.EN, "Title", "test"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "test"),
                LessonVisual.LocalizedText.pending(LessonVisual.Locale.DE, "test"),
                beats, new LessonVisual.CommitGate(LessonVisual.CommitKind.TAP_CHOICE),
                new LessonVisual.Accessibility(true), "unresolved", "not verified");
    }

    static LessonSurfaceModel.SceneData scene(boolean locked) {
        return new LessonSurfaceModel.SceneData(
                Arrays.asList(
                        new LessonSurfaceModel.Option("a", "Option A", "Option A", 0.3f, 0.5f),
                        new LessonSurfaceModel.Option("b", "Option B", "Option B", 0.7f, 0.5f)),
                Arrays.asList(
                        new LessonSurfaceModel.PlayerMark(7, true, 0.7f, 0.8f, 0.85f, 0.8f),
                        new LessonSurfaceModel.PlayerMark(8, true, 0.6f, 0.55f, 0.85f, 0.55f)),
                Arrays.asList(
                        new LessonSurfaceModel.SubjectItem("s1", "Step one", "Schritt eins", 0.4f),
                        new LessonSurfaceModel.SubjectItem("s2", "Step two", "Schritt zwei", 0.8f)),
                0.7f, 0.8f, 0.85f, 0.55f, locked);
    }

    static String allText(View v) {
        StringBuilder sb = new StringBuilder();
        if (v instanceof TextView) sb.append(((TextView) v).getText()).append('\n');
        if (v.getContentDescription() != null) sb.append(v.getContentDescription()).append('\n');
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) sb.append(allText(g.getChildAt(i)));
        }
        return sb.toString();
    }

    /** Exhibit redesign pin: framed scene first, plaque below it,
     *  decision rows above the touch floor at every type scale. */
    @Test public void exhibitRoomOrderAndPlaqueFloor() {
        Context ctx = RuntimeEnvironment.getApplication();
        LessonSurfaceView view = new LessonSurfaceView(ctx,
                lesson("exhibit", LessonVisual.Tier.T3,
                        LessonVisual.Mechanic.STEP_DIAGRAM),
                scene(false),
                choice -> new LessonSurfaceModel.RevealData("why", null, "tr", null),
                LessonVisual.Locale.EN, true);
        View frame = view.findViewWithTag("lesson-scene-frame");
        View plaque = view.findViewWithTag("lesson-plaque");
        assertTrue(frame != null && plaque != null);
        assertTrue("scene artwork precedes its plaque",
                view.indexOfChild(frame) < view.indexOfChild(plaque));
        assertTrue(view.findViewWithTag("lesson-transport") != null);
        assertTrue(LessonSurfaceView.plaqueRowDp(0.85f) >= 64);
        assertTrue(LessonSurfaceView.plaqueRowDp(1.3f)
                > LessonSurfaceView.plaqueRowDp(1f));
    }

    @Test public void gateHoldsForEveryTier() {
        Context ctx = RuntimeEnvironment.getApplication();
        Object[][] tiers = {
                {LessonVisual.Tier.T1, LessonVisual.Mechanic.TACTICAL_PITCH},
                {LessonVisual.Tier.T1, LessonVisual.Mechanic.ANCHORED_FIGURES_DATA},
                {LessonVisual.Tier.T2, LessonVisual.Mechanic.DECISION_FREEZE_FRAME},
                {LessonVisual.Tier.T3, LessonVisual.Mechanic.STEP_DIAGRAM},
                {LessonVisual.Tier.T3, LessonVisual.Mechanic.COMPARISON_MASK},
                {LessonVisual.Tier.T4, LessonVisual.Mechanic.COMPACT_SCENE},
        };
        for (Object[] t : tiers) {
            LessonVisual.Tier tier = (LessonVisual.Tier) t[0];
            final int[] providerCalls = {0};
            LessonSurfaceView view = new LessonSurfaceView(ctx,
                    lesson("x-" + tier, tier, (LessonVisual.Mechanic) t[1]),
                    scene(false),
                    choice -> {
                        providerCalls[0]++;
                        return new LessonSurfaceModel.RevealData(
                                "SECRET-WHY", null, "SECRET-TRANSFER", null);
                    },
                    LessonVisual.Locale.EN, true);
            assertFalse(tier + " reveal", view.revealPresent());
            assertFalse(tier + " transfer", view.transferPresent());
            assertTrue(view.goNext()); // attention
            assertTrue(view.goNext()); // commit
            assertEquals(LessonVisual.BeatKind.COMMIT, view.beat());
            assertFalse(view.goNext()); // cannot skip commit
            assertFalse(view.commitDraft()); // no selection yet
            assertEquals(0, providerCalls[0]);
            assertFalse(allText(view).contains("SECRET"));
            assertFalse(allText(view).contains("REVEAL en"));

            view.selectDraft("a");
            assertTrue(view.commitDraft());
            assertEquals(1, providerCalls[0]);
            assertTrue(view.revealPresent());
            assertTrue(allText(view).contains("SECRET-WHY"));
            assertFalse(view.commitDraft()); // locked

            assertTrue(view.goNext()); // transfer
            assertTrue(view.transferPresent());
            assertTrue(allText(view).contains("SECRET-TRANSFER"));

            assertTrue(view.goBack()); // reveal
            assertTrue(view.goBack()); // commit, choice stays locked
            assertTrue(view.committed());
            assertFalse(view.revealPresent());
            assertFalse(allText(view).contains("SECRET"));
        }
    }

    @Test public void t2FreezeFramePinnedUntilCommit() {
        Context ctx = RuntimeEnvironment.getApplication();
        LessonSurfaceView view = new LessonSurfaceView(ctx,
                lesson("t2", LessonVisual.Tier.T2,
                        LessonVisual.Mechanic.DECISION_FREEZE_FRAME),
                scene(false),
                choice -> new LessonSurfaceModel.RevealData("why", null, "tr", null),
                LessonVisual.Locale.EN, true);
        view.tierView().setFraction(0.9f);
        assertEquals(0f, ((DecisionFreezeSurfaceView) view.tierView()).fraction, 0.001f);
        view.goNext(); view.goNext();
        view.selectDraft("b");
        assertTrue(view.commitDraft());
        view.stepFrame();
        assertTrue(view.playbackFraction() > 0f);
        view.replayAlternate(); // alternate never changes the locked choice
        assertEquals("b", view.committedChoiceId());
    }

    @Test public void t4LockedIsHonestUnavailable() {
        Context ctx = RuntimeEnvironment.getApplication();
        final int[] providerCalls = {0};
        LessonSurfaceView view = new LessonSurfaceView(ctx,
                lesson("t4", LessonVisual.Tier.T4, LessonVisual.Mechanic.COMPACT_SCENE),
                scene(true),
                choice -> { providerCalls[0]++; return null; },
                LessonVisual.Locale.DE, true);
        assertTrue(allText(view).contains("nicht freigeschaltet"));
        // The fixture's beats are EN-only, so the pre-lock beat raises
        // the DE fallback chip; locked chrome is German, so the chip
        // must not survive above it (false "shown in English" label).
        assertFalse(allText(view).contains(
                LessonSurfaceModel.fallbackLabel(LessonVisual.Locale.DE)));
        assertFalse(view.goNext());
        assertFalse(view.commitDraft());
        assertFalse(view.revealPresent());
        assertEquals(0, providerCalls[0]);
    }

    private static <T extends View> void collect(View v, Class<T> type, List<T> out) {
        if (type.isInstance(v)) out.add(type.cast(v));
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
    }

    private LessonSurfaceView surface(Context ctx, LessonVisual.Mechanic mechanic) {
        return new LessonSurfaceView(ctx,
                lesson("stock-" + mechanic, LessonVisual.Tier.T3, mechanic),
                scene(false),
                choice -> new LessonSurfaceModel.RevealData("why", null, "tr", null),
                LessonVisual.Locale.EN, true);
    }

    /**
     * Stock-widget retirement on the lesson surfaces (21 Dec 2026): no
     * stock CheckBox anywhere; checklists are premium TickRows with the
     * same labels/checked capture, sliders come from the scrub factory
     * (gold tint, native slider semantics), and every button carries a
     * premium plate: "Commit my decision" is the beat's one gold primary,
     * options/controls/alternate stay secondary ghost. Code-level pins
     * only — no device/TalkBack tier is claimed by this test.
     */
    @Test public void lessonSurfacesCarryNoStockControls() {
        Context ctx = RuntimeEnvironment.getApplication();

        // Steps + transfer checklist: TickRows, ticking captures the id.
        LessonSurfaceView steps = surface(ctx, LessonVisual.Mechanic.STEP_DIAGRAM);
        List<CheckBox> stock = new ArrayList<>();
        collect(steps, CheckBox.class, stock);
        assertTrue("no stock CheckBox on lesson surface", stock.isEmpty());
        List<ActivityStage.TickRow> ticks = new ArrayList<>();
        collect(steps, ActivityStage.TickRow.class, ticks);
        assertEquals(2, ticks.size());
        assertEquals("1. Step one", ticks.get(0).getText().toString());
        assertEquals("1. Step one, not ticked",
                ticks.get(0).getContentDescription().toString());
        ticks.get(0).performClick();
        assertTrue(ticks.get(0).isChecked());
        Set<String> checked = new HashSet<>();
        steps.tierView().captureEdits(checked, new HashMap<>(), new String[1]);
        assertTrue(checked.contains("s1"));
        // Buttons (options/commit/controls/alternate) are premium plates:
        // commit is the one gold primary (TAG_PRIMARY_ACTION, so its
        // secondary tag is null by design), every other button secondary.
        List<Button> buttons = new ArrayList<>();
        collect(steps, Button.class, buttons);
        assertFalse(buttons.isEmpty());
        int primaries = 0;
        for (Button b : buttons) {
            boolean primary = Boolean.TRUE.equals(b.getTag(TrequoUi.TAG_PRIMARY_ACTION));
            boolean secondary = Boolean.TRUE.equals(b.getTag(TrequoUi.TAG_SECONDARY_ACTION));
            assertTrue("premium plate: " + b.getText(), primary ^ secondary);
            assertEquals("only commit is primary: " + b.getText(),
                    "Commit my decision".equals(String.valueOf(b.getText())), primary);
            if (primary) primaries++;
            assertTrue(b.getBackground() != null);
        }
        assertEquals("one gold action per beat", 1, primaries);
        // Transfer checklist joins as TickRows after commit, same labels.
        steps.goNext(); steps.goNext();
        steps.selectDraft("a");
        assertTrue(steps.commitDraft());
        assertTrue(steps.goNext()); // transfer
        ticks.clear();
        collect(steps, ActivityStage.TickRow.class, ticks);
        assertEquals(4, ticks.size());
        assertEquals("Step one", ticks.get(2).getText().toString());
        stock.clear();
        collect(steps, CheckBox.class, stock);
        assertTrue(stock.isEmpty());

        // Source-media checklist: TickRows too.
        LessonSurfaceView media = surface(ctx, LessonVisual.Mechanic.SOURCE_MEDIA);
        ticks.clear();
        collect(media, ActivityStage.TickRow.class, ticks);
        assertEquals(2, ticks.size());
        assertEquals("Step two", ticks.get(1).getText().toString());

        // Timeline sliders: scrub factory tint, values still capture.
        LessonSurfaceView timeline = surface(ctx,
                LessonVisual.Mechanic.EDITABLE_TIMELINE);
        List<SeekBar> bars = new ArrayList<>();
        collect(timeline, SeekBar.class, bars);
        assertEquals(2, bars.size());
        for (SeekBar bar : bars) {
            assertEquals(PremiumUi.GOLD, bar.getProgressTintList().getDefaultColor());
            assertEquals(PremiumUi.GOLD, bar.getThumbTintList().getDefaultColor());
        }
        assertEquals(40, bars.get(0).getProgress());
        bars.get(0).setProgress(55);
        Map<String, Float> values = new HashMap<>();
        timeline.tierView().captureEdits(new HashSet<>(), values, new String[1]);
        assertEquals(0.55f, values.get("s1"), 0.001f);

        // Comparison mask slider: scrub tint, disabled until commit.
        LessonSurfaceView comparison = surface(ctx,
                LessonVisual.Mechanic.COMPARISON_MASK);
        bars.clear();
        collect(comparison, SeekBar.class, bars);
        assertEquals(1, bars.size());
        assertEquals(PremiumUi.GOLD,
                bars.get(0).getProgressTintList().getDefaultColor());
        assertEquals("Before / After",
                bars.get(0).getContentDescription().toString());
        assertFalse(bars.get(0).isEnabled());

        // Decision-tree nodes: premium plates, tap still reports the path.
        LessonSurfaceView tree = surface(ctx, LessonVisual.Mechanic.DECISION_TREE);
        buttons.clear();
        collect(tree.tierView(), Button.class, buttons);
        assertEquals(2, buttons.size());
        for (Button node : buttons) {
            assertEquals(Boolean.TRUE, node.getTag(TrequoUi.TAG_SECONDARY_ACTION));
        }
        buttons.get(1).performClick();
        String[] path = new String[1];
        tree.tierView().captureEdits(new HashSet<>(), new HashMap<>(), path);
        assertEquals("s2", path[0]);
        assertTrue(buttons.get(1).isSelected());
    }
}
