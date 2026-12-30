package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Tests for {@link MatchSimulatorPitchView} (Lane 3, Match UI, 2026-12-03).
 *
 * <p>Robolectric, repo style ({@code @Config(sdk = 34)}). The stretch under test is built
 * directly from Lane 1's types, with its {@code nextState} from the real engine — the
 * pitch only plots what the engine returns. Written, not run here — no Java/Android
 * toolchain, device or CI is available in this environment (see MANIFEST.md).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchSimulatorPitchViewTest {
    private static final int W = 1000, H = 700;

    private static GameLabEngine.Model model() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("defend", "backPass", "press");
        return m;
    }

    private static SimStretch stretch() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(model(), "highPress", "training match",
                MatchSetup.GAME_STATE_LEVEL, 20261203L, 3);
        MatchState next = engine.initial(setup);
        return new SimStretch(
                List.of(
                        new SimEvent(5, SimEvent.TYPE_CHANCE, "us", "Chance — cutback from the left.", 80, 30),
                        new SimEvent(9, SimEvent.TYPE_GOAL, "us", "Goal — near-post finish.", 90, 30),
                        new SimEvent(12, SimEvent.TYPE_EXPOSURE, "them", "In behind our cover.", 20, 30),
                        new SimEvent(14, SimEvent.TYPE_TRIGGER, "us", "Press trigger — back pass.", 60, 15)),
                0.4, 0.1, 2, 1, 1, 1,
                "Summary. Illustrative xG (training numbers, not a prediction)",
                next, false);
    }

    private static MatchSimulatorPitchView view() {
        MatchSimulatorPitchView v = new MatchSimulatorPitchView(RuntimeEnvironment.getApplication());
        v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, W, H);
        return v;
    }

    @Test public void stretchRevealsAllEventsWhenNotAnimated() {
        MatchSimulatorPitchView v = view();
        v.bind(model(), "attack", "4-4-2", 0.5);
        v.showStretch(stretch(), false);
        assertEquals(4, v.eventCount());
        assertEquals("no animation requested — the whole stretch is visible at once", 4, v.revealedCount());
        assertEquals(5, v.plottedEvents().get(0).minute);
        assertEquals(14, v.plottedEvents().get(3).minute);
    }

    @Test public void animatedStretchStartsUnrevealedAndStopsCleanly() {
        MatchSimulatorPitchView v = view();
        v.bind(model(), "attack", "4-4-2", 0.5);
        v.showStretch(stretch(), true);
        assertEquals(0, v.revealedCount());
        v.stopAnimation();
        v.clearStretch();
        assertEquals(0, v.eventCount());
        assertEquals(0, v.revealedCount());
    }

    @Test public void eventYMapsSixtySpaceOntoSixtyFourField() {
        assertEquals(0f, MatchSimulatorPitchView.eventFieldY(0), 0.001f);
        assertEquals(32f, MatchSimulatorPitchView.eventFieldY(30), 0.001f);
        assertEquals(64f, MatchSimulatorPitchView.eventFieldY(60), 0.001f);
    }

    @Test public void teamMappingIsUsVersusThem() {
        assertTrue(MatchSimulatorPitchView.isOurs("us"));
        assertFalse(MatchSimulatorPitchView.isOurs("them"));
        assertFalse(MatchSimulatorPitchView.isOurs(null));
    }

    @Test public void nullStretchAndNullModelDoNotCrash() {
        MatchSimulatorPitchView v = view();
        v.bind(null, "attack", "4-4-2", 0.5);
        v.showStretch(null, false);
        assertEquals(0, v.eventCount());
        v.showStretch(stretch(), false);
        assertEquals(4, v.eventCount());
    }
}
