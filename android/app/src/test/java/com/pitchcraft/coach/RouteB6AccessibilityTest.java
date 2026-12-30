package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Route audit (b) slice 6 — sub-screen back links, headings/live regions
 * outside central builders, inner-surface TalkBack remainder.
 * Robolectric only: pins semantics set in code. Does NOT prove TalkBack
 * traversal, speech, or device behaviour — those tiers stay owed.
 * Back-link wiring itself is source-level (showPageBack, pinned in
 * RouteB5AccessibilityTest); no activity navigation is exercised here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RouteB6AccessibilityTest {

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<View> all(View root) {
        List<View> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static MatchSimulatorHalfTimeView halfTime() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        model.add("buildUp", "goalKick", "playThrough");
        model.add("defend", "backPass", "press");
        model.add("transDef", "ballLoss", "counterPress");
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(model, "highPress", "training match",
                MatchSetup.GAME_STATE_LEVEL, 20261203L, 3);
        MatchState state = engine.initial(setup);
        SimMoment ht = null;
        for (SimMoment m : engine.moments(setup)) {
            if (SimMoment.KIND_HALF_TIME.equals(m.kind)) ht = m;
        }
        assertNotNull(ht);
        SimStretch first = engine.resolve(state,
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""));
        return new MatchSimulatorHalfTimeView(RuntimeEnvironment.getApplication(),
                first.nextState, ht, List.of(first),
                List.of("Pressing with no declared cover"), d -> { });
    }

    @Test public void halfTimeTitleAndSectionHeadsAreHeadings() {
        List<String> headings = new ArrayList<>();
        for (View v : all(halfTime())) {
            if (v instanceof TextView && v.isAccessibilityHeading()) {
                headings.add(String.valueOf(((TextView) v).getText()));
            }
        }
        assertTrue(headings.toString(), headings.contains("Half-time"));
        assertTrue(headings.contains("What the data says so far"));
        assertTrue(headings.contains("What is failing"));
        assertTrue(headings.contains("One adjustment"));
    }

    @Test public void halfTimeDataRowsAreOneGroupedStopEach() {
        boolean found = false;
        for (View v : all(halfTime())) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().startsWith("Pressing triggers executed: ")) {
                found = true;
                // CI #974 pin update: TrequoA11y.group() intentionally makes a
                // non-interactive block one TalkBack stop via
                // screenReaderFocusable, NOT a keyboard/D-pad stop
                // (setFocusable(isClickable())). The old isFocusable() pin
                // demanded the useless extra tab stop the UI/UX pass removed.
                assertTrue("one TalkBack stop", v.isScreenReaderFocusable());
                assertFalse("non-interactive row is not a keyboard stop", v.isFocusable());
                assertTrue(v instanceof ViewGroup);
                ViewGroup row = (ViewGroup) v;
                for (int i = 0; i < row.getChildCount(); i++) {
                    assertEquals("label/value not separate stops",
                            View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                            row.getChildAt(i).getImportantForAccessibility());
                }
            }
        }
        assertTrue("grouped data row description", found);
    }

    @Test public void halfTimeSelectedOptionCarriesSelectedInDescription() {
        MatchSimulatorHalfTimeView view = halfTime();
        assertFalse(String.valueOf(view.optionCards().get(0).getContentDescription())
                .contains(", selected"));
        view.optionCards().get(0).performClick();
        assertTrue(String.valueOf(view.optionCards().get(0).getContentDescription())
                .endsWith(", selected"));
        // Picking another option moves the marker, never duplicates it.
        view.optionCards().get(1).performClick();
        assertFalse(String.valueOf(view.optionCards().get(0).getContentDescription())
                .contains(", selected"));
        String second = String.valueOf(view.optionCards().get(1).getContentDescription());
        assertEquals(second, second.indexOf(", selected"),
                second.lastIndexOf(", selected"));
    }

    @Test public void halfTimeNoteFieldIsLabelled() {
        CharSequence d = halfTime().noteEdit().getContentDescription();
        assertNotNull(d);
        assertTrue(d.toString().contains("Defend it"));
        assertTrue(d.toString().contains("Required"));
    }

    @Test public void activityEntryStatusIsPoliteLiveRegion() {
        ActivityEntryHost host = new ActivityEntryHost(RuntimeEnvironment.getApplication());
        host.showStatus("Step 2 of 5");
        boolean found = false;
        for (View v : all(host)) {
            if (v instanceof TextView
                    && "Step 2 of 5".equals(String.valueOf(((TextView) v).getText()))) {
                found = true;
                assertEquals(View.ACCESSIBILITY_LIVE_REGION_POLITE,
                        v.getAccessibilityLiveRegion());
            }
        }
        assertTrue(found);
    }

    @Test public void cueDeckAdvancesAndKeepsIndex() {
        ReaderCueCards.CueDeckView deck = new ReaderCueCards.CueDeckView(
                RuntimeEnvironment.getApplication(), "Setup",
                List.of("pull quote", "First cue", "Second cue"), 5, () -> { });
        assertEquals(2, deck.cueCount());
        assertEquals(0, deck.currentIndex());
        View next = null;
        for (View v : all(deck)) {
            if ("Next cue".equals(String.valueOf(v.getContentDescription()))) next = v;
        }
        assertNotNull("next cue control", next);
        next.performClick();
        assertEquals(1, deck.currentIndex());
    }
}
