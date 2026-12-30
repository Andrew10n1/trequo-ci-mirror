package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Color;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.Set;

/**
 * W5 wire-all (2026-12-24): locked violet identity in every world,
 * buttonRole reachability, FAB visibility rule. Source tier; render /
 * emulator / TalkBack proof is the integrator checklist in REPORT.md.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LaneW5UiLintTest {

    @Test public void everyWorldWearsLockedVioletIdentity() {
        Set<Integer> accents = new HashSet<>();
        accents.add(0xFFB896FF); // violet
        accents.add(0xFFE3C078); // gold
        accents.add(0xFF4A2A8A); // profile paper violet
        for (TrequoWorld w : TrequoWorld.values()) {
            assertTrue(w + " accent is identity violet/gold", accents.contains(w.accent));
            if (!w.light) {
                // Violet family ground: blue channel leads, green trails.
                assertTrue(w + " bg is violet family",
                        Color.blue(w.bg) > Color.red(w.bg)
                                && Color.red(w.bg) > Color.green(w.bg));
                assertEquals(w + " fg lavender white", 0xFFF3EDF8, w.fg);
            }
        }
        // The old per-tab hues are gone by name.
        for (TrequoWorld w : TrequoWorld.values()) {
            assertTrue(w.accent != 0xFF9BE8B8 && w.accent != 0xFFFF6A2B
                    && w.accent != 0xFF7CC4FF && w.accent != 0xFFFF7A2F);
        }
    }

    @Test public void buttonRoleHostIsFocusable() {
        Context c = RuntimeEnvironment.getApplication();
        TextView row = new TextView(c);
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        assertTrue(row.isFocusable());
        TextView chip = new TextView(c);
        chip.setClickable(true);
        TrequoA11y.checkableRole(chip, false, () -> true);
        assertTrue(chip.isFocusable());
    }

    @Test public void searchFabVisibilityRule() {
        assertTrue(MainActivity.searchFabVisible(false, "home"));
        assertTrue(MainActivity.searchFabVisible(false, "profile"));
        assertFalse(MainActivity.searchFabVisible(true, "home"));
        assertFalse(MainActivity.searchFabVisible(false, "lesson"));
        // Dock composition: search disc stays visible+selected on
        // the search page; profile disc selected on its family.
        assertTrue(MainActivity.searchFabVisible(false, "search"));
        assertTrue(MainActivity.profileChromeVisible("profile"));
        assertFalse(MainActivity.profileChromeVisible("lesson"));
        assertTrue(MainActivity.profileFamily("settings"));
        assertFalse(MainActivity.profileFamily("learn"));
    }

    @Test public void kickerWrapsInsteadOfTruncatingAtXl() {
        Context c = RuntimeEnvironment.getApplication();
        TextView k = PremiumUi.kicker(c, "A long section label");
        assertFalse(k.isSingleLine());
        assertEquals(2, k.getMaxLines());
    }
}
