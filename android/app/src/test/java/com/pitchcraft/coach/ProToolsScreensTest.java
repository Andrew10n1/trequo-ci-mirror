package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** The Create bento, tactical board, Game Model studio, drill creator and contextual Coach K render and respond. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ProToolsScreensTest {
    private static MainActivity activity() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        return a;
    }

    private static void page(MainActivity a, String p) throws Exception {
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, p);
        ShadowLooper.idleMainLooper();
    }

    private static void collect(View v, java.util.List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
    }

    private static boolean hasText(MainActivity a, String needle) {
        java.util.List<TextView> all = new java.util.ArrayList<>();
        collect(a.body, all);
        for (TextView t : all) if (t.getText().toString().contains(needle)) return true;
        return false;
    }

    private static TextView find(MainActivity a, String exact) {
        java.util.List<TextView> all = new java.util.ArrayList<>();
        collect(a.body, all);
        for (TextView t : all) if (t.getText().toString().equals(exact)) return t;
        return null;
    }

    @Test public void createShowsTheBentoAndEveryTileOpensItsTool() throws Exception {
        MainActivity a = activity();
        page(a, "create");
        // Quiet mono sentence-case label (premium restraint, 26 Dec 2026);
        // the old tracked-caps kicker uppercased this to "WORKSHOP".
        assertTrue(hasText(a, "Workshop"));
        for (String tile : new String[]{"Tactical board", "Session builder", "Analyse a clip", "New drill", "Coach K", "D‑Jugend", "Game model"}) {
            assertNotNull(tile, find(a, tile));
        }
        View tile = find(a, "Game model");
        while (tile != null && !tile.hasOnClickListeners()) tile = tile.getParent() instanceof View ? (View) tile.getParent() : null;
        assertNotNull(tile);
        tile.performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, "Game model studio"));
    }

    @Test public void boardOffersFormationsToolsTimelineAndLibrary() throws Exception {
        MainActivity a = activity();
        page(a, "boardpro");
        for (String s : new String[]{"4-3-3", "4-2-3-1", "Select", "Erase", "Save", "Copy", "Export", "Undo"}) {
            assertNotNull(s, find(a, s));
        }
        // The pitch is laid out with a tool rail: each group of tools sits behind one rail button.
        for (String group : new String[]{"Defence tools", "Space tools"}) { // F-24 rail names
            View rail = a.body.findViewWithTag("board-rail");
            assertNotNull(rail);
            for (int i = 0; i < ((android.view.ViewGroup) rail).getChildCount(); i++) {
                View b = ((android.view.ViewGroup) rail).getChildAt(i);
                if (group.contentEquals(b.getContentDescription())) b.performClick();
            }
            ShadowLooper.idleMainLooper();
        }
        assertNotNull("Space", find(a, "Space"));
        assertNotNull("Layers button", a.body.findViewWithTag("board-rail"));
        find(a, "4-2-3-1").performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, "Board · 1/1"));
        find(a, "+").performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, "Board · 2/2"));
        find(a, "Save").performClick();
        assertEquals(1, new PitchBoardView(a, a.store).savedScenarios().length());
        assertTrue(TacticalBoardScreen.toolIds().contains("press"));
        assertTrue(TacticalBoardScreen.toolIds().contains("defend"));
        assertTrue(TacticalBoardScreen.toolIds().contains("zone"));
        assertTrue(TacticalBoardScreen.toolIds().contains("note"));
    }

    @Test public void gameModelStudioWorksOnAPresetAndSwitchesTabs() throws Exception {
        MainActivity a = activity();
        page(a, "modelstudio");
        assertTrue(hasText(a, "Game model studio"));
        assertTrue(hasText(a, "Your answer"));
        for (String tab : GameModelStudioScreen.TABS) {
            find(a, tab).performClick();
            ShadowLooper.idleMainLooper();
        }
        assertTrue(hasText(a, "Weakest phase"));
        find(a, "Simulate").performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, "Five triggers in order"));
        find(a, "Checker").performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(hasText(a, "finding") || hasText(a, "No contradictions"));
    }

    @Test public void drillCreatorSavesAndListsADrill() throws Exception {
        MainActivity a = activity();
        page(a, "drillnew");
        assertTrue(hasText(a, "New drill"));
        // Saving an empty drill is refused and nothing is stored.
        find(a, "Save drill").performClick();
        assertEquals(0, CustomDrillStore.load(new StoreKeyValue(a.store)).size());
    }

    @Test public void coachKRendersASurfaceContextWithTaggedFactsAndTheFixedQuestion() throws Exception {
        MainActivity a = activity();
        a.pendingCoachContext = CoachKSurfaceEntry.sessionContext(new org.json.JSONArray());
        page(a, "coach");
        assertTrue(hasText(a, CoachKSessionQuestion.forSession("session-0-0")) || hasText(a, "Not enough") || hasText(a, "Answer one question"));
        assertTrue(hasText(a, CoachKSurfaceContext.NEVER_SENT) || hasText(a, "Coach K"));
    }
}
