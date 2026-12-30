package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The docked Board tool strip: the selected tool is marked on its chip, and the "more" edge shows only when chips are off screen. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w320dp-h640dp")
public class BoardToolStripTest {
    private static MainActivity openBoard() {
        MainActivity a = HubSmokeSupport.boot();
        // F-05: "board" redirects to boardpro, the one board.
        a.showPage("board");
        assertEquals("boardpro", a.page);
        return a;
    }

    private static TextView chip(MainActivity a, String label) {
        return HubSmokeSupport.nonNull("chip " + label, HubSmokeSupport.textButton(a.body, label));
    }

    private static void openGroup(MainActivity a, String groupDesc) {
        HubSmokeSupport.nonNull(groupDesc, HubSmokeSupport.descButton(a.body, groupDesc)).performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
    }

    @Test public void tappingAChipMarksOnlyThatToolSelectedAndSetsTheBoardTool() {
        MainActivity a = openBoard();
        assertTrue("default tool Us is marked", chip(a, "Us").isSelected());
        assertFalse(chip(a, "Them").isSelected());
        chip(a, "Them").performClick();
        assertTrue(chip(a, "Them").isSelected());
        assertFalse("previous chip is cleared", chip(a, "Us").isSelected());
        openGroup(a, "Movement tools");
        chip(a, "Pass").performClick();
        assertTrue(chip(a, "Pass").isSelected());
        chip(a, "Erase").performClick();
        assertTrue(chip(a, "Erase").isSelected());
        assertFalse(chip(a, "Pass").isSelected());
    }

    @Test public void everyToolIsReachableByItsFullName() {
        MainActivity a = openBoard();
        String[][] groups = {{"Place tools", "Select", "Us", "Them", "Ball", "Cone", "Note", "Erase"},
                {"Movement tools", "Pass", "Run", "Dribble", "Shot", "Rotate"},
                {"Defence tools", "Defend", "Press", "Def. line"},
                {"Space tools", "Space", "Opportunity", "Danger", "Focus"}};
        for (String[] group : groups) {
            openGroup(a, group[0]);
            for (int i = 1; i < group.length; i++) {
                assertTrue(group[i], chip(a, group[i]).getText().toString().equals(group[i]));
            }
        }
    }

    @Test public void noMoreEdgeAtNarrowWidthBecauseChipsWrap() {
        MainActivity a = openBoard();
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels, h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h * 4, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h * 4);
        int shown = 0, total = 0;
        for (View v : HubSmokeSupport.all(a.body)) if ("tool-strip-more".equals(v.getTag())) {
            total++;
            // only the open group (Place, 6 chips) is visible; it must overflow 320dp
            View p = v; boolean vis = true;
            while (p != null && p != a.body) { if (p.getVisibility() != View.VISIBLE) vis = false; p = p.getParent() instanceof View ? (View) p.getParent() : null; }
            if (vis) shown++;
        }
        assertEquals("boardpro strip has no more-edge marker; groups switch via the rail", 0, total);
        assertEquals(0, shown);
    }

    @Test public void chipsAndEditButtonsKeepA48dpTouchTarget() {
        MainActivity a = openBoard();
        int min = Math.round(48 * a.getResources().getDisplayMetrics().density); // literal 48dp, independent of the app constant
        for (String l : new String[]{"Select", "Us", "Erase", "Undo", "Redo", "Number", "Delete"})
            assertTrue(l + " minHeight", chip(a, l).getMinimumHeight() >= min);
    }

    @Test public void actionSheetIsPresentWithSavePrimary() {
        MainActivity a = openBoard();
        boolean sheet = false;
        for (View v : HubSmokeSupport.all(a.body))
            if ("board-action-sheet".equals(v.getTag())) sheet = true;
        assertTrue("board action sheet present", sheet);
        assertTrue("Save primary present", chip(a, "Save") != null);
    }

    @Test public void narrowXlGeometryHelpers() {
        assertEquals(3, BoardLayout.toolColumns(411, 1f));
        assertEquals(2, BoardLayout.toolColumns(320, 1f));
        assertEquals(2, BoardLayout.toolColumns(411, 2f));
        assertEquals(4, BoardLayout.editColumns(411, 1f));
        assertEquals(2, BoardLayout.editColumns(320, 1f));
        assertEquals(2, BoardLayout.editColumns(411, 2f));
        assertFalse(BoardLayout.timelineStacked(411, 1f));
        assertTrue(BoardLayout.timelineStacked(320, 1f));
        assertTrue(BoardLayout.timelineStacked(411, 2f));
        assertEquals(2, BoardLayout.libraryColumns(411, 1f));
        assertEquals(1, BoardLayout.libraryColumns(320, 1f));
        assertEquals(1, BoardLayout.libraryColumns(411, 2f));
        // 320-XL header stacks full-width (title broke mid-word in
        // the 108dp side column); design point stays side by side.
        assertFalse(BoardLayout.headerStacked(411, 1f));
        assertTrue(BoardLayout.headerStacked(320, 1f));
        assertTrue(BoardLayout.headerStacked(411, 2f));
        assertEquals(0, BoardLayout.headerExtraDp(411, 1f));
        assertEquals(54, BoardLayout.headerExtraDp(320, 2f));
        // Formations: one hairline row at every width/font (board
        // hard-fail fix 2026-12-28; the grid pushed pitch to ~35%).
        assertFalse(BoardLayout.formationGrid(411, 1f));
        assertFalse(BoardLayout.formationGrid(320, 2f));
        assertEquals(0, BoardLayout.formationExtraDp(411, 1f, 7));
        assertEquals(0, BoardLayout.formationExtraDp(320, 2f, 7));
        // Pitch frame >=65% of display height at 320 and 411.
        assertTrue(BoardLayout.pitchFrameDp(320, 616, 640) >= 400); // 65% of window, rail clear of dock
        // Board3 deck: honest reserve, pitch keeps >=65% of
        // the 867dp window and pitch+reserve fits the window
        // whole, so the tool index row is not dock-sliced.
        assertEquals(288, BoardLayout.deckReserveDp(1f));
        assertEquals(324, BoardLayout.deckReserveDp(2f));
        assertTrue(BoardLayout.pitchFrameDp(411, 867, 891) >= 575);
        assertTrue(BoardLayout.pitchFrameDp(411, 867, 891)
                + BoardLayout.deckReserveDp(1f) <= 867);
    }

    @Test public void spaceGroupChipsSitWhollyInsideAtNarrowWidth() {
        MainActivity a = openBoard();
        openGroup(a, "Space tools");
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels, h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h * 4, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h * 4);
        for (String l : new String[]{"Space", "Opportunity", "Danger", "Focus", "Erase"}) {
            TextView b = chip(a, l);
            int[] loc = new int[2];
            b.getLocationInWindow(loc);
            assertTrue(l + " left " + loc[0], loc[0] >= 0);
            assertTrue(l + " width " + b.getWidth(), b.getWidth() >= Math.round(48 * a.getResources().getDisplayMetrics().density));
            assertTrue(l + " right edge " + (loc[0] + b.getWidth()) + " of " + w, loc[0] + b.getWidth() <= w);
            assertEquals(l + " wraps whole, never ellipsized", null, b.getEllipsize());
        }
        for (String l : new String[]{"Undo", "Redo", "Number", "Delete"}) {
            TextView b = chip(a, l);
            int[] loc = new int[2];
            b.getLocationInWindow(loc);
            assertTrue(l + " right edge", loc[0] + b.getWidth() <= w);
            assertEquals(l + " wraps whole", null, b.getEllipsize());
        }
    }

    private static boolean shown(View v, View top) {
        for (View p = v; p != null && p != top; p = p.getParent() instanceof View ? (View) p.getParent() : null)
            if (p.getVisibility() != View.VISIBLE) return false;
        return true;
    }

    @Test public void aToolChosenOutsideTheStripOpensItsGroup() {
        MainActivity a = openBoard();
        PitchBoardView b = null;
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof PitchBoardView) b = (PitchBoardView) v;
        assertTrue("Pass chip is not rendered while Place group is open",
                HubSmokeSupport.textButton(a.body, "Pass") == null);
        b.setTool("pass"); // what a template load, undo or redo can leave behind
        b.addPhase();      // any board change notifies the strip
        assertTrue(chip(a, "Pass").isSelected());
        assertTrue("its group is open, so the marked chip is on screen", shown(chip(a, "Pass"), a.body));
        assertTrue("the earlier group is closed",
                HubSmokeSupport.textButton(a.body, "Us") == null);
    }

    @Test public void everyChipOfTheOpenGroupSitsWhollyInsideTheDockAtNarrowWidth() {
        MainActivity a = openBoard();
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels, h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h * 4, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h * 4);
        for (String l : new String[]{"Select", "Us", "Them", "Ball", "Cone", "Note"}) {
            TextView b = chip(a, l);
            int[] loc = new int[2];
            b.getLocationInWindow(loc);
            assertTrue(l + " left " + loc[0], loc[0] >= 0);
            assertTrue(l + " width " + b.getWidth(), b.getWidth() >= Math.round(48 * a.getResources().getDisplayMetrics().density));
            assertTrue(l + " right edge " + (loc[0] + b.getWidth()) + " of " + w, loc[0] + b.getWidth() <= w);
        }
    }
}
