package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Lane 7 UI/UX fix-all (2026-12-24), source tier: blank route pills,
 * XL-font geometry for the Analyse hero and board rail, and the
 * first-use/search contracts that are pure or view-local. Render and
 * emulator proof is tomorrow's checklist in the lane REPORT, not here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Lane7UiUxTest {

    private static List<TextView> textViews(View root) {
        List<TextView> out = new ArrayList<>();
        if (root instanceof TextView) out.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                out.addAll(textViews(group.getChildAt(i)));
            }
        }
        return out;
    }

    @Test public void routePillsAreNotSingleLineBlankPlates() {
        Context c = RuntimeEnvironment.getApplication();
        View strip = RoutePills.strip(c,
                new String[]{"Licence path", "D-Jugend"},
                new String[]{"Licence path — next step", "D-Jugend — next step"},
                new Runnable[]{() -> { }, () -> { }});
        List<TextView> pills = textViews(strip);
        assertEquals(2, pills.size());
        float density = c.getResources().getDisplayMetrics().density;
        for (TextView pill : pills) {
            // setSingleLine(true) is the documented blank-glyph failure.
            assertFalse(pill.isSingleLine());
            assertEquals(1, pill.getMaxLines());
            assertTrue(pill.getText().length() > 0);
            assertTrue(pill.getMinHeight() >= Math.round(48 * density));
            assertTrue(pill.getMinWidth() >= Math.round(48 * density));
            assertTrue(pill.isFocusable());
        }
    }

    @Test public void analyseHeroGeometryGrowsWithFontScale() {
        assertEquals(120, AnalyseStudyWorld.titleBottomDp(1.0f));
        assertTrue(AnalyseStudyWorld.titleBottomDp(1.3f) > 120);
        assertTrue(AnalyseStudyWorld.titleBottomDp(2.0f)
                > AnalyseStudyWorld.titleBottomDp(1.3f));
        // Figure box grows so "554-292" cannot wrap mid-number, capped
        // so both boxes plus the gutter fit whole at 320dp/XL
        // (premium restraint 2026-12-26: half-window cap let the
        // two figures meet in the middle).
        assertEquals(118, AnalyseStudyWorld.figureWidthDp(118, 1.0f, 411));
        assertTrue(AnalyseStudyWorld.figureWidthDp(118, 1.3f, 411) > 118);
        assertEquals(142, AnalyseStudyWorld.figureWidthDp(148, 2.0f, 320));
    }

    @Test public void boardRailWidensWithFontScale() {
        assertEquals(60, TacticalBoardScreen.railWidthDp(1.0f));
        assertTrue(TacticalBoardScreen.railWidthDp(1.3f) > 60);
        assertEquals(80, TacticalBoardScreen.railWidthDp(2.0f));
        assertEquals(80, TacticalBoardScreen.railWidthDp(3.0f));
    }
}
