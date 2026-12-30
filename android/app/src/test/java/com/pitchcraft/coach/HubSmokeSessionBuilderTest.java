package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * Smoke test for the Session Builder page (MainActivity "session") and the standalone Session Designer activity launch.
 * Adds a block through the real form and checks the store, the flow header and the total. Authored, not run.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeSessionBuilderTest {
    private static MainActivity openSession() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Create");
        // Visual-first Create hub: Session Builder is the hero call to action, not a grid card.
        // Empty plans show "Start a session"; a saved plan shows "Continue the plan".
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("Session Builder hero action",
                HubSmokeSupport.buttonStarting(a.body, "Start a session")));
        assertEquals("session", a.page);
        return a;
    }

    /**
     * How many "SESSION FLOW · N BLOCKS" headers are on the page. renderSession() only
     * appends to a.body (only showPage() clears it), so an add that re-renders with
     * renderSession() instead of renderSessionRefresh() leaves the stale "0 BLOCKS" copy
     * on screen with the fresh copy below it: the store holds the block, the visible
     * header still says 0, and the user sees nothing happen. That was the device-pass
     * failure on main e6a9a5b38; exactly one header pins the page being rendered once.
     */
    /* Test updated to the redesign (19fec325 CreateHub.renderSession, "a session in chapters"):
     * blocks are chapters; the header is "THE SESSION · N CHAPTER(S) · M MINUTES" (19fec325
     * CreateHub.java:272) and replaces both "SESSION FLOW · N BLOCKS" and the footer total; the add
     * form ("Chapter name" / "Minutes" / "Coaching focus / constraint", button "Add chapter") only
     * appears after the "Add a chapter to this session" icon is tapped (:451-455); a chapter row reads
     * "Chapter N: name, M minutes, ..." (:326); a new chapter opens itself (:482) and only the open
     * chapter carries Move up / Move down / "Remove this chapter" (:391). The store contract
     * (session.blocks name/minutes/focus) is unchanged and every store assertion is kept. */
    /** One masthead per rendered page: R6 draws the session shape as a CHAPTERS/MINUTES stat row. */
    private static int sessionFlowHeaders(MainActivity a) {
        int n = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof TextView && !(v instanceof EditText)
                    && (((TextView) v).getText().toString().startsWith("THE SESSION")
                    || "Chapters".contentEquals(((TextView) v).getText()))) n++;
        }
        return n;
    }

    private static void openAddForm(MainActivity a) {
        if (HubSmokeSupport.justCreateField(a.body, "Chapter name") != null) return;
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("add-chapter icon",
                HubSmokeSupport.descStarting(a.body, "Just create a chapter (skip the ladder)")));
        ShadowLooper.idleMainLooper();
    }

    private static void addBlock(MainActivity a, String name, String minutes, String focus) {
        openAddForm(a);
        HubSmokeSupport.justCreateField(a.body, "Chapter name").setText(name);
        HubSmokeSupport.justCreateField(a.body, "Minutes").setText(minutes);
        HubSmokeSupport.justCreateField(a.body, "Coaching focus / constraint").setText(focus);
        Button add = HubSmokeSupport.nonNull("Add chapter", HubSmokeSupport.button(a.body, "Add chapter"));
        add.performClick();
        ShadowLooper.idleMainLooper();
    }

    @Test public void opensWithFormFieldsAndZeroBlocks() {
        MainActivity a = openSession();
        // Premium sentence-case kicker: "Trequo · Training feature" renders
        // sentence-cased by PremiumUi.kicker, not tracked caps.
        assertTrue(HubSmokeSupport.hasText(a.body, "Trequo · training feature"));
        openAddForm(a);
        for (String h : new String[]{"Session title", "Learning objective", "Players / area / equipment", "Chapter name", "Minutes", "Coaching focus / constraint"}) {
            HubSmokeSupport.nonNull(h, HubSmokeSupport.editWithHint(a.body, h));
        }
        assertEquals("0", HubSmokeSupport.statValue(a.body, "Chapters"));
        assertEquals(0, a.store.getArray("session.blocks").length());
    }

    @Test public void typingSessionDetailsPersistsToStore() {
        MainActivity a = openSession();
        HubSmokeSupport.editWithHint(a.body, "Session title").setText("Pressing U14");
        HubSmokeSupport.editWithHint(a.body, "Learning objective").setText("Press on the back pass");
        assertEquals("Pressing U14", a.store.get("session.title", ""));
        assertEquals("Press on the back pass", a.store.get("session.objective", ""));
    }

    @Test public void addingValidBlockUpdatesStoreFlowAndTotal() {
        MainActivity a = openSession();
        assertEquals(1, sessionFlowHeaders(a));
        addBlock(a, "Rondo warm-up", "15", "Two touch limit");
        assertEquals(1, a.store.getArray("session.blocks").length());
        assertEquals("Rondo warm-up", a.store.getArray("session.blocks").optJSONObject(0).optString("name"));
        assertEquals(15, a.store.getArray("session.blocks").optJSONObject(0).optInt("minutes"));
        assertEquals("1", HubSmokeSupport.statValue(a.body, "Chapters"));
        assertEquals("15", HubSmokeSupport.statValue(a.body, "Minutes"));
        assertEquals("page rendered once, not appended below the stale copy",
                1, sessionFlowHeaders(a));
        assertNotNull(HubSmokeSupport.descStarting(a.body, "Chapter 1: Rondo warm-up, 15 minutes"));
        addBlock(a, "Small-sided game", "20", "Counter-press");
        assertEquals(2, a.store.getArray("session.blocks").length());
        assertEquals("page still rendered once after a second add",
                1, sessionFlowHeaders(a));
        assertEquals("2", HubSmokeSupport.statValue(a.body, "Chapters"));
        assertEquals("35", HubSmokeSupport.statValue(a.body, "Minutes"));
    }

    @Test public void invalidBlocksAreRejectedWithoutSaving() {
        MainActivity a = openSession();
        addBlock(a, "", "10", "x");
        assertEquals(0, a.store.getArray("session.blocks").length());
        addBlock(a, "No minutes", "", "x");
        assertEquals(0, a.store.getArray("session.blocks").length());
        addBlock(a, "Too long", "121", "x");
        assertEquals(0, a.store.getArray("session.blocks").length());
        // 155 is the value the device pass typed: it must show the 1–120 toast and save nothing.
        addBlock(a, "Too long", "155", "x");
        assertEquals(0, a.store.getArray("session.blocks").length());
        assertEquals(1, sessionFlowHeaders(a));
    }

    @Test public void backButtonReturnsToCreate() {
        MainActivity a = openSession();
        HubSmokeSupport.button(a.body, "← Create").performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("create", a.page);
    }

    @Test public void sessionDesignerActivityOpensWithDesignButton() {
        SessionDesignActivity d = Robolectric.buildActivity(SessionDesignActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        // Updated to the redesign: 46273b42 (SessionDesignActivity.java:339) draws the mission-first
        // primary pill (TrequoUi.primaryButton, a clickable TextView), not an android Button.
        assertTrue(HubSmokeSupport.all(HubSmokeSupport.content(d)).stream().anyMatch(
                v -> v instanceof TextView && v.isClickable() && "Design it first — then reveal the plan".contentEquals(((TextView) v).getText())));
    }

    @Test public void blocksCanBeReorderedAndRemoved() throws Exception {
        MainActivity a = openSession();
        addBlock(a, "Warm-up", "10", "rhythm");
        addBlock(a, "Rondo", "20", "pressing");
        // The new chapter (Rondo, index 1) is the open one, so it moves up past Warm-up.
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("move up", HubSmokeSupport.descStarting(a.body, "Move up"))));
        ShadowLooper.idleMainLooper();
        org.json.JSONArray moved = a.store.getArray("session.blocks");
        assertEquals("Rondo", moved.getJSONObject(0).getString("name"));
        assertEquals("Warm-up", moved.getJSONObject(1).getString("name"));
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("remove", HubSmokeSupport.descStarting(a.body, "Remove"))));
        ShadowLooper.idleMainLooper();
        // Destructive, no undo: the tap only opens the confirm sheet
        // (route audit (b) slice 7); nothing is removed until the
        // sheet's Remove is tapped.
        assertEquals("remove must wait for confirmation",
                2, a.store.getArray("session.blocks").length());
        HubSmokeSupport.tapSheet("Remove");
        ShadowLooper.idleMainLooper();
        org.json.JSONArray left = a.store.getArray("session.blocks");
        assertEquals(1, left.length());
        assertEquals("Warm-up", left.getJSONObject(0).getString("name"));
    }
}
