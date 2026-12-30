package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * Smoke test for the Game Model builder (MainActivity "model" via Create): map, area list, selecting an area, adding a principle
 * and rejecting a duplicate. Checks the store key of the real area. Authored, not run.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeGameModelBuilderTest {
    private static MainActivity openModel() {
        MainActivity a = HubSmokeSupport.boot();
        // The model map is the "My team · Tactics" door on the My team page (players), not Profile.
        a.showPage("players");
        ShadowLooper.idleMainLooper();
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("Tactics door", HubSmokeSupport.textContaining(a.body, "Shape and principles in play")));
        assertEquals("model", a.page);
        return a;
    }

    private static void selectArea(MainActivity a, GameModelRules.Area area) {
        // area buttons read "<label> (with n sub-areas) · empty|n lines"; the selected one is prefixed with a marker
        Button b = HubSmokeSupport.nonNull("area button " + area.label, HubSmokeSupport.buttonStarting(a.body, area.label));
        b.performClick();
        ShadowLooper.idleMainLooper();
    }

    private static void addPrinciple(MainActivity a, GameModelRules.Area area, String text) {
        Button add = HubSmokeSupport.nonNull("Add to " + area.label, HubSmokeSupport.button(a.body, "Add to " + area.label));
        EditText input = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v == add) break;
            if (v instanceof EditText) input = (EditText) v;
        }
        assertTrue("add field present", input != null);
        input.setText(text);
        add.performClick();
        ShadowLooper.idleMainLooper();
    }

    private static int countExact(View root, String text) {
        int n = 0;
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof android.widget.TextView && !(v instanceof EditText) && text.contentEquals(((android.widget.TextView) v).getText())) n++;
        }
        return n;
    }

    @Test public void opensWithMapEmptyStateAndAreaList() {
        MainActivity a = openModel();
        assertTrue(HubSmokeSupport.hasText(a.body, "Model map"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Nothing written yet"));
        for (GameModelRules.Area area : GameModelRules.topLevel()) {
            HubSmokeSupport.nonNull("area " + area.label, HubSmokeSupport.buttonStarting(a.body, area.label));
        }
        HubSmokeSupport.nonNull("critique button", HubSmokeSupport.button(a.body, "Check consistency (rule-based)"));
        HubSmokeSupport.nonNull("export button", HubSmokeSupport.button(a.body, "Export Game Model as PDF"));
    }

    @Test public void selectingAnAreaShowsItsEmptyStateAndAddField() {
        MainActivity a = openModel();
        GameModelRules.Area area = GameModelRules.topLevel().get(0);
        selectArea(a, area);
        assertTrue(HubSmokeSupport.hasText(a.body, area.question));
        assertTrue(HubSmokeSupport.hasText(a.body, "No principles yet"));
        HubSmokeSupport.nonNull("add button", HubSmokeSupport.button(a.body, "Add to " + area.label));
    }

    @Test public void addingAPrincipleSavesItAndShowsItNumbered() {
        MainActivity a = openModel();
        GameModelRules.Area area = GameModelRules.topLevel().get(0);
        selectArea(a, area);
        int emptyBefore = countExact(a.body, "No principles yet");
        assertEquals(1 + GameModelRules.children(area.id).size(), emptyBefore);
        addPrinciple(a, area, "Play out through the keeper when the press is high");
        assertTrue("canonical store " + area.id + "=" + GameModelStore.peek(a.store).areaText(area.id), GameModelStore.peek(a.store).areaText(area.id).contains("Play out through the keeper when the press is high"));
        selectArea(a, area);
        StringBuilder dump = new StringBuilder();
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof android.widget.TextView) dump.append(((android.widget.TextView) v).getText()).append(" | ");
        assertTrue("numbered principle visible: " + dump, HubSmokeSupport.hasText(a.body, "Play out through the keeper"));
        // Philosophy has a sub-area (Core principles) rendered under it, which keeps its own empty card.
        // Only the selected area's empty card must go: the count drops by exactly one, not to zero.
        assertEquals(emptyBefore - 1, countExact(a.body, "No principles yet"));
    }

    @Test public void duplicatePrincipleIsRejected() {
        MainActivity a = openModel();
        GameModelRules.Area area = GameModelRules.topLevel().get(0);
        selectArea(a, area);
        addPrinciple(a, area, "Counter-press for five seconds");
        String saved = GameModelStore.peek(a.store).areaText(area.id);
        addPrinciple(a, area, "Counter-press for five seconds");
        assertEquals(saved, GameModelStore.peek(a.store).areaText(area.id));
    }

    @Test public void backButtonReturnsToCreate() {
        MainActivity a = openModel();
        HubSmokeSupport.nonNull("back", HubSmokeSupport.button(a.body, "← Model map")).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
    }
}
