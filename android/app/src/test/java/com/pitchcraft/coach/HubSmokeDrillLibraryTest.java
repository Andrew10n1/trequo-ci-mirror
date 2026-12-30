package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.EditText;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Smoke test for DrillLibraryActivity: list, category filter, search empty state with reset, and drill detail and back. Authored, not run. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeDrillLibraryTest {
    private static DrillLibraryActivity open() {
        // W6 gate: a drill's detail (and its diagram) opens after a committed prediction, so
        // the detail checks below start from a cleared gate.
        org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences("pitchcraft", 0).edit()
                .putString("drill.predict.evidence.v1", "[{\"drill\":\""
                        + DrillLibraryData.all().get(0).id + "\"}]").commit();
        DrillLibraryActivity a = Robolectric.buildActivity(DrillLibraryActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static View root(DrillLibraryActivity a) {
        return HubSmokeSupport.content(a);
    }

    @Test public void listShowsTitleCountAndEveryDrill() {
        DrillLibraryActivity a = open();
        assertTrue(HubSmokeSupport.hasText(root(a), "Drill Library"));
        assertTrue(HubSmokeSupport.hasText(root(a), DrillLibraryData.all().size() + " drills"));
        for (DrillLibraryData.Drill d : DrillLibraryData.all()) {
            HubSmokeSupport.nonNull("drill " + d.name, HubSmokeSupport.textExact(root(a), d.name));
        }
    }

    @Test public void categoryChipFiltersTheList() {
        DrillLibraryActivity a = open();
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Passing chip", HubSmokeSupport.textExact(root(a), "Passing"))));
        for (DrillLibraryData.Drill d : DrillLibraryData.all()) {
            boolean shown = HubSmokeSupport.textExact(root(a), d.name) != null;
            assertEquals("drill " + d.name + " (" + d.cat + ")", "Passing".equals(d.cat), shown);
        }
    }

    @Test public void searchWithNoMatchShowsEmptyStateAndClearFiltersRestoresList() {
        DrillLibraryActivity a = open();
        EditText search = HubSmokeSupport.nonNull("search", HubSmokeSupport.editWithHint(root(a), "Search drills"));
        search.setText("zzzqqqxxx");
        ShadowLooper.idleMainLooper();
        assertTrue(HubSmokeSupport.hasText(root(a), "No drill matches"));
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Clear filters", HubSmokeSupport.textExact(root(a), "Clear filters"))));
        assertNull(HubSmokeSupport.textContaining(root(a), "No drill matches"));
        HubSmokeSupport.nonNull("first drill back", HubSmokeSupport.textExact(root(a), DrillLibraryData.all().get(0).name));
    }

    @Test public void openingADrillShowsDetailAndBackReturnsToList() {
        DrillLibraryActivity a = open();
        DrillLibraryData.Drill d = DrillLibraryData.all().get(0);
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("first drill", HubSmokeSupport.textExact(root(a), d.name))));
        assertTrue(HubSmokeSupport.hasText(root(a), "Coaching points"));
        assertTrue(HubSmokeSupport.hasText(root(a), "Why it works"));
        assertTrue(HubSmokeSupport.hasText(root(a), "Play movement"));
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Play movement", HubSmokeSupport.textExact(root(a), "Play movement"))));
        assertTrue(HubSmokeSupport.hasText(root(a), "Pause"));
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("back", HubSmokeSupport.textExact(root(a), "← All drills"))));
        assertTrue(HubSmokeSupport.hasText(root(a), DrillLibraryData.all().size() + " drills"));
    }

    @Test public void levelChipFiltersToBeginnerDrillsOnly() {
        DrillLibraryActivity a = open();
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Beginner chip", HubSmokeSupport.textExact(root(a), "Beginner"))));
        for (DrillLibraryData.Drill d : DrillLibraryData.all()) {
            boolean shown = HubSmokeSupport.textExact(root(a), d.name) != null;
            assertEquals("drill " + d.name, "beg".equals(d.level), shown);
        }
    }
}
