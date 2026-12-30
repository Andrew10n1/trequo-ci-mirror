package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Board canvas chrome (green 1f9a3fdd lane): the drawn TOOLS pill and its
 * eight tool cells were hardcoded English with no per-cell TalkBack nodes,
 * and the rail group content descriptions were hardcoded English. The pill
 * and cells now resolve from strings_board_chrome.xml (EN/DE parity,
 * plurals for the tool count) and each cell is a virtual, activatable,
 * selectable node at its drawn bounds. Behaviour assertions only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BoardChromeA11yTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static PitchBoardView board(Context context) {
        PitchBoardView b = new PitchBoardView(context);
        b.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY));
        b.layout(0, 0, 1000, 700);
        return b;
    }

    private static AccessibilityNodeInfo host(PitchBoardView b) {
        AccessibilityNodeProvider provider = b.getAccessibilityNodeProvider();
        assertTrue("board exposes a node provider", provider != null);
        return provider.createAccessibilityNodeInfo(
                AccessibilityNodeProvider.HOST_VIEW_ID);
    }

    private static AccessibilityNodeInfo child(PitchBoardView b, int id) {
        return b.getAccessibilityNodeProvider().createAccessibilityNodeInfo(id);
    }

    private static boolean click(PitchBoardView b, int id) {
        return b.getAccessibilityNodeProvider().performAction(
                id, AccessibilityNodeInfo.ACTION_CLICK, null);
    }

    @Test
    public void englishPillExpandsToEightActivatableCells() {
        PitchBoardView b = board(localized("en"));
        assertEquals(1, host(b).getChildCount());
        AccessibilityNodeInfo pill = child(b, 0);
        assertEquals("Open board tools, 8 tools",
                String.valueOf(pill.getContentDescription()));
        assertTrue(pill.isClickable());
        Rect bounds = new Rect();
        pill.getBoundsInParent(bounds);
        int min = Math.round(48 * b.getResources().getDisplayMetrics().density);
        assertTrue("pill height " + bounds.height(), bounds.height() >= min);
        assertTrue("pill width " + bounds.width(), bounds.width() >= min);

        assertTrue(click(b, 0));
        assertTrue(b.isChromeExpanded());
        assertEquals(9, host(b).getChildCount());
        assertEquals("Close board tools",
                String.valueOf(child(b, 0).getContentDescription()));
        String[] cds = {"Select tool", "Our player tool", "Opponent player tool",
                "Ball tool", "Pass tool", "Run tool", "Defend tool", "Erase tool"};
        for (int i = 0; i < cds.length; i++) {
            AccessibilityNodeInfo cell = child(b, i + 1);
            assertEquals(cds[i], String.valueOf(cell.getContentDescription()));
            assertTrue(cds[i] + " clickable", cell.isClickable());
            Rect cellBounds = new Rect();
            cell.getBoundsInParent(cellBounds);
            assertTrue(cds[i] + " height " + cellBounds.height(),
                    cellBounds.height() >= min);
            assertTrue(cds[i] + " width " + cellBounds.width(),
                    cellBounds.width() >= min);
        }

        // Activating a cell picks that tool and marks only it selected.
        assertTrue(click(b, 5));
        assertEquals("pass", b.tool());
        assertTrue(child(b, 5).isSelected());
        assertFalse(child(b, 2).isSelected());

        assertTrue(click(b, 0));
        assertFalse(b.isChromeExpanded());
        assertEquals(1, host(b).getChildCount());
    }

    @Test
    public void hiddenChromeExposesNoCells() {
        PitchBoardView b = board(localized("en"));
        assertTrue(click(b, 0));
        assertEquals(9, host(b).getChildCount());
        b.setChromeHidden(true);
        assertFalse(b.isChromeExpanded());
        assertEquals(0, host(b).getChildCount());
    }

    @Test
    public void germanChromeAndRailDescriptions() {
        Context de = localized("de");
        PitchBoardView b = board(de);
        assertEquals("Tafel-Werkzeuge öffnen, 8 Werkzeuge",
                String.valueOf(child(b, 0).getContentDescription()));
        assertTrue(click(b, 0));
        assertEquals("Tafel-Werkzeuge schließen",
                String.valueOf(child(b, 0).getContentDescription()));
        String[] cds = {"Auswählen-Werkzeug", "Werkzeug: eigener Spieler",
                "Werkzeug: Gegenspieler", "Ball-Werkzeug", "Pass-Werkzeug",
                "Lauf-Werkzeug", "Verteidigen-Werkzeug", "Löschen-Werkzeug"};
        for (int i = 0; i < cds.length; i++) {
            assertEquals(cds[i],
                    String.valueOf(child(b, i + 1).getContentDescription()));
        }
        assertTrue(click(b, 8));
        assertEquals("erase", b.tool());

        assertEquals("WERKZEUG", de.getString(R.string.board_chrome_tools));
        assertEquals("FERTIG", de.getString(R.string.board_chrome_close));
        assertEquals("AUSW.", de.getString(R.string.board_chrome_short_move));
        assertEquals("LÖSCH.", de.getString(R.string.board_chrome_short_erase));
        assertEquals("Werkzeuge zum Platzieren",
                de.getString(R.string.board_rail_cd_place));
        assertEquals("Bewegungs-Werkzeuge",
                de.getString(R.string.board_rail_cd_movement));
        assertEquals("Verteidigungs-Werkzeuge",
                de.getString(R.string.board_rail_cd_defence));
        assertEquals("Raum-Werkzeuge", de.getString(R.string.board_rail_cd_space));
    }

    @Test
    public void englishLabelsUnchangedAndPluralsBothQuantities() {
        Context en = localized("en");
        Context de = localized("de");
        assertEquals("TOOLS", en.getString(R.string.board_chrome_tools));
        assertEquals("CLOSE", en.getString(R.string.board_chrome_close));
        assertEquals("SEL", en.getString(R.string.board_chrome_short_move));
        assertEquals("ERASE", en.getString(R.string.board_chrome_short_erase));
        assertEquals("Place tools", en.getString(R.string.board_rail_cd_place));
        assertEquals("Movement tools", en.getString(R.string.board_rail_cd_movement));
        assertEquals("Defence tools", en.getString(R.string.board_rail_cd_defence));
        assertEquals("Space tools", en.getString(R.string.board_rail_cd_space));
        assertEquals("1 tool", en.getResources().getQuantityString(
                R.plurals.board_chrome_tools_count, 1, 1));
        assertEquals("8 tools", en.getResources().getQuantityString(
                R.plurals.board_chrome_tools_count, 8, 8));
        assertEquals("1 Werkzeug", de.getResources().getQuantityString(
                R.plurals.board_chrome_tools_count, 1, 1));
        assertEquals("8 Werkzeuge", de.getResources().getQuantityString(
                R.plurals.board_chrome_tools_count, 8, 8));
    }
}
