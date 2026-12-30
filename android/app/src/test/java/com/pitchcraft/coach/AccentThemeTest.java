package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.lang.reflect.Method;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Verifies that the chosen Trequo accent also reaches Android's system widget theme. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AccentThemeTest {
    private static int systemAccent(Context context) {
        TypedValue value = new TypedValue();
        assertTrue(context.getTheme().resolveAttribute(android.R.attr.colorAccent, value, true));
        return value.data;
    }

    private static void page(MainActivity activity, String value) throws Exception {
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(activity, value);
    }

    private static View findDescription(View root, String value) {
        if (value.equals(String.valueOf(root.getContentDescription()))) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findDescription(group.getChildAt(i), value);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static View findText(View root, String value) {
        if (root instanceof TextView && value.equals(((TextView) root).getText().toString())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findText(group.getChildAt(i), value);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void everyPaletteHasItsOwnAndroidColorAccent() {
        Context app = ApplicationProvider.getApplicationContext();
        for (AccentPalette palette : AccentPalette.ALL) {
            Context themed = new android.view.ContextThemeWrapper(
                    app, TrequoTheme.accentThemeResource(palette.id));
            assertEquals(palette.name, palette.accent, systemAccent(themed));
        }
    }

    @Test public void settingsSelectionUpdatesSystemAccentAndSurvivesActivityRestart() throws Exception {
        ActivityController<MainActivity> first = Robolectric.buildActivity(MainActivity.class).setup();
        ActivityLoadHelper.awaitCurriculum(first.get());
        MainActivity activity = first.get();
        page(activity, "settings");
        activity.settingsSection = "appearance";
        page(activity, "settings");

        int[] fixedColours = {
                TrequoTheme.SUCCESS, TrequoTheme.WARNING, TrequoTheme.ERROR, TrequoTheme.INFO,
                TrequoTheme.TEAM_HOME, TrequoTheme.TEAM_OPPONENT, TrequoTheme.TEAM_NEUTRAL,
                TrequoTheme.TEAM_THIRD, TrequoTheme.BALL, TrequoTheme.PASS, TrequoTheme.RUN,
                TrequoTheme.DEFENCE, TrequoTheme.ZONE, TrequoTheme.TACTICAL_DANGER,
                TrequoTheme.TACTICAL_SPACE, TrequoTheme.TACTICAL_ROTATE, TrequoTheme.TACTICAL_CONE,
                TrequoTheme.TACTICAL_OPPORTUNITY
        };

        for (AccentPalette palette : AccentPalette.ALL) {
            View swatch = findDescription(activity.body, palette.name + " accent");
            if (swatch == null) swatch = findDescription(activity.body, palette.name + " accent, selected");
            assertNotNull("Missing palette swatch: " + palette.name, swatch);
            assertTrue("Palette tap failed: " + palette.name, swatch.performClick());
            assertEquals(palette.id, activity.store.get(TrequoTheme.ACCENT_KEY, ""));
            assertEquals(palette.name, palette.accent, systemAccent(activity));
            assertArrayEquals("Semantic and tactical tokens changed: " + palette.name,
                    fixedColours, new int[]{
                            TrequoTheme.SUCCESS, TrequoTheme.WARNING, TrequoTheme.ERROR, TrequoTheme.INFO,
                            TrequoTheme.TEAM_HOME, TrequoTheme.TEAM_OPPONENT, TrequoTheme.TEAM_NEUTRAL,
                            TrequoTheme.TEAM_THIRD, TrequoTheme.BALL, TrequoTheme.PASS, TrequoTheme.RUN,
                            TrequoTheme.DEFENCE, TrequoTheme.ZONE, TrequoTheme.TACTICAL_DANGER,
                            TrequoTheme.TACTICAL_SPACE, TrequoTheme.TACTICAL_ROTATE, TrequoTheme.TACTICAL_CONE,
                            TrequoTheme.TACTICAL_OPPORTUNITY
                    });
        }
        first.pause().stop().destroy();

        ActivityController<MainActivity> restarted = Robolectric.buildActivity(MainActivity.class).setup();
        ActivityLoadHelper.awaitCurriculum(restarted.get());
        MainActivity second = restarted.get();
        assertEquals(AccentPalette.byId("rose").accent, systemAccent(second));

        page(second, "settings");
        second.settingsSection = "appearance";
        page(second, "settings");
        // Dark-violet 15 Dec 2026: the default palette id stays "royal_gold" for preference
        // compatibility but its display name is "Royal Violet"; SettingsScreen names ALL[0] in the reset label.
        View reset = findText(second.body, "Reset to default (Royal Violet)");
        assertNotNull("Missing reset control", reset);
        assertTrue(reset.performClick());
        assertEquals(AccentPalette.DEFAULT_ID, second.store.get(TrequoTheme.ACCENT_KEY, ""));
        assertEquals(AccentPalette.ALL[0].accent, systemAccent(second));
        restarted.pause().stop().destroy();
    }
}
