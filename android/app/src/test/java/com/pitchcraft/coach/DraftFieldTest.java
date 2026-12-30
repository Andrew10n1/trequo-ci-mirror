package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Per-field draft persistence and recreate checks (unverified: not compiled or run). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DraftFieldTest {
    private static ActivityController<MainActivity> startController() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).create().start().resume();
        ActivityLoadHelper.awaitCurriculum(controller.get());
        ShadowLooper.idleMainLooper();
        return controller;
    }

    private static MainActivity recreateFrom(Bundle saved) {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create(saved).start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static void seedMatchEvent(MainActivity a) throws Exception {
        a.store.put("match.events", new JSONArray().put(new JSONObject()
                .put("type", "Shot")
                .put("team", "us")
                .put("period", 1)
                .put("zone", "Attacking third")
                .put("minute", 14)).toString());
    }

    private static void completePreReflectionStages(MainActivity a) throws Exception {
        seedMatchEvent(a);
        a.analyse.startWorkflow(a.store.getArray("match.events"), "Our press leaves space behind the midfield line.");
        JSONObject artifact = new JSONObject().put("value", "ok");
        a.analyse.saveWorkflowStage("board", artifact);
        a.analyse.saveWorkflowStage("session", artifact);
        a.analyse.saveWorkflowStage("gameModel", artifact);
    }

    @Test public void problemDraftSurvivesRecreateAndClearsOnlyWhenCycleStarts() throws Exception {
        ActivityController<MainActivity> c = startController();
        MainActivity a = c.get();
        seedMatchEvent(a);
        a.showPage("study");
        a.analyse.renderMatchLog(); // the problem entry lives in the match log section
        ShadowLooper.idleMainLooper();

        EditText problem = HubSmokeSupport.nonNull("problem field",
                HubSmokeSupport.editWithHint(HubSmokeSupport.screen(a), "Describe the coaching problem"));
        problem.setText("Too open");
        assertEquals("Too open", a.store.get("draft.cycle.problem", ""));

        Button startButton = HubSmokeSupport.nonNull("start cycle button",
                HubSmokeSupport.buttonStarting(HubSmokeSupport.screen(a), "Start coaching cycle"));
        HubSmokeSupport.tap(startButton);
        assertNull(a.analyse.activeWorkflow());
        assertEquals("Too open", a.store.get("draft.cycle.problem", ""));

        String draft = "Our midfield line drops too late after turnovers.";
        problem.setText(draft);
        Bundle out = new Bundle();
        c.saveInstanceState(out);

        MainActivity recreated = recreateFrom(out);
        assertEquals("study", recreated.page);
        recreated.analyse.renderMatchLog(); // the problem field lives in the match log section
        EditText restored = HubSmokeSupport.nonNull("restored problem field",
                HubSmokeSupport.editWithHint(HubSmokeSupport.screen(recreated), "Describe the coaching problem"));
        assertEquals(draft, restored.getText().toString());

        Button startAfterRecreate = HubSmokeSupport.nonNull("start cycle button after recreate",
                HubSmokeSupport.buttonStarting(HubSmokeSupport.screen(recreated), "Start coaching cycle"));
        HubSmokeSupport.tap(startAfterRecreate);
        assertNotNull(recreated.analyse.activeWorkflow());
        assertEquals("", recreated.store.get("draft.cycle.problem", ""));
    }

    @Test public void reflectionDraftSurvivesRecreateAndClearsOnlyWhenCycleCompletes() throws Exception {
        ActivityController<MainActivity> c = startController();
        MainActivity a = c.get();
        completePreReflectionStages(a);
        a.showPage("growth");
        ShadowLooper.idleMainLooper();

        EditText reflection = HubSmokeSupport.nonNull("reflection field",
                HubSmokeSupport.editWithHint(HubSmokeSupport.screen(a), "What would you keep"));
        reflection.setText("Keep pressing");
        assertEquals("Keep pressing", a.store.get("draft.cycle.reflection", ""));

        Button completeButton = HubSmokeSupport.nonNull("complete cycle button",
                HubSmokeSupport.button(HubSmokeSupport.screen(a), "Complete cycle with reflection"));
        HubSmokeSupport.tap(completeButton);
        assertNotNull(a.analyse.activeWorkflow());
        assertEquals("Keep pressing", a.store.get("draft.cycle.reflection", ""));

        String draft = "Keep the compact 4-4-2 mid-block and trigger on backward passes.";
        reflection.setText(draft);
        Bundle out = new Bundle();
        c.saveInstanceState(out);

        MainActivity recreated = recreateFrom(out);
        assertEquals("profile", recreated.page); // growth folded into Profile
        EditText restored = HubSmokeSupport.nonNull("restored reflection field",
                HubSmokeSupport.editWithHint(HubSmokeSupport.screen(recreated), "What would you keep"));
        assertEquals(draft, restored.getText().toString());

        Button completeAfterRecreate = HubSmokeSupport.nonNull("complete cycle button after recreate",
                HubSmokeSupport.button(HubSmokeSupport.screen(recreated), "Complete cycle with reflection"));
        HubSmokeSupport.tap(completeAfterRecreate);
        assertNull(recreated.analyse.activeWorkflow());
        assertEquals(1, recreated.store.getArray("workflow.cycles").length());
        assertEquals("", recreated.store.get("draft.cycle.reflection", ""));
    }

    @Test public void notebookNoteDraftSurvivesRecreateAndClearsOnSave() {
        ActivityController<MainActivity> c = startController();
        MainActivity a = c.get();
        a.showPage("notebook");
        ShadowLooper.idleMainLooper();

        EditText note = HubSmokeSupport.nonNull("new note field",
                HubSmokeSupport.editWithHint(HubSmokeSupport.screen(a), "Observation, idea or question"));
        note.setText("   ");
        Button saveButton = HubSmokeSupport.nonNull("save note button",
                HubSmokeSupport.button(HubSmokeSupport.screen(a), "Save note"));
        HubSmokeSupport.tap(saveButton);
        assertEquals(0, a.store.getArray("notebook.entries").length());

        String draft = "Full-backs stayed too narrow in build-up.";
        note.setText(draft);
        assertEquals(draft, a.store.get("draft.notebook.note", ""));

        Bundle out = new Bundle();
        c.saveInstanceState(out);

        MainActivity recreated = recreateFrom(out);
        assertEquals("notebook", recreated.page);
        EditText restored = HubSmokeSupport.nonNull("restored new note field",
                HubSmokeSupport.editWithHint(HubSmokeSupport.screen(recreated), "Observation, idea or question"));
        assertEquals(draft, restored.getText().toString());

        Button saveAfterRecreate = HubSmokeSupport.nonNull("save note button after recreate",
                HubSmokeSupport.button(HubSmokeSupport.screen(recreated), "Save note"));
        HubSmokeSupport.tap(saveAfterRecreate);
        assertEquals(1, recreated.store.getArray("notebook.entries").length());
        assertEquals("", recreated.store.get("draft.notebook.note", ""));

        EditText cleared = HubSmokeSupport.nonNull("new note field after save",
                HubSmokeSupport.editWithHint(HubSmokeSupport.screen(recreated), "Observation, idea or question"));
        assertEquals("", cleared.getText().toString());
    }

    @Test public void draftFieldAttachesRestoresAndClearsDirectly() {
        MainActivity a = HubSmokeSupport.boot();
        a.store.put("draft.custom.note", "Saved draft");

        EditText field = new EditText(a);
        DraftField.attach(a.store, field, "custom.note");
        assertEquals("Saved draft", field.getText().toString());
        assertEquals("Saved draft".length(), field.getSelectionStart());

        field.setText("Updated draft");
        assertEquals("Updated draft", a.store.get("draft.custom.note", ""));

        field.setText("");
        assertEquals("", a.store.get("draft.custom.note", ""));

        field.setText("Another draft");
        DraftField.clear(a.store, "custom.note");
        assertEquals("", a.store.get("draft.custom.note", ""));
    }

    @Test public void unsavedDraftsAreNotPartOfExportOrCloudSnapshot() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.store.put("draft.notebook.note", "private unsaved text");
        a.store.put("notebook.entries", "[]");
        JSONObject data = a.store.snapshot().getJSONObject("data");
        assertFalse(data.has("draft.notebook.note"));
        assertTrue(data.has("notebook.entries"));
        JSONObject backup = a.store.snapshot();
        a.store.restore(backup);
        assertEquals("private unsaved text", a.store.get("draft.notebook.note", ""));
    }
}
