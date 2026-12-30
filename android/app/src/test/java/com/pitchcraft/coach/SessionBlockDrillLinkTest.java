package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** A Session Builder block can carry an optional library drill id, chosen by the coach. JVM/Robolectric only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionBlockDrillLinkTest {
    private static JSONArray blocks() throws Exception {
        return new JSONArray().put(new JSONObject().put("name", "Warm-up").put("minutes", 15).put("focus", "Two touches"))
                .put(new JSONObject().put("name", "Main").put("minutes", 20).put("focus", "Press"));
    }

    @Test public void setDrillAddsOnlyTheIdAndKeepsOtherKeys() throws Exception {
        JSONArray in = blocks();
        JSONArray out = CreateHubArt.setDrill(in, 0, "rondo");
        assertEquals("rondo", out.getJSONObject(0).getString("drillId"));
        assertEquals("Warm-up", out.getJSONObject(0).getString("name"));
        assertEquals(15, out.getJSONObject(0).getInt("minutes"));
        assertEquals("Two touches", out.getJSONObject(0).getString("focus"));
        assertFalse("other block untouched", out.getJSONObject(1).has("drillId"));
        assertFalse("input not mutated", in.getJSONObject(0).has("drillId"));
    }

    @Test public void clearingRemovesTheKeyAndBadIndexChangesNothing() throws Exception {
        JSONArray linked = CreateHubArt.setDrill(blocks(), 1, "press");
        assertFalse(CreateHubArt.setDrill(linked, 1, null).getJSONObject(1).has("drillId"));
        assertEquals(linked.toString(), CreateHubArt.setDrill(linked, 7, "rondo").toString());
    }

    @Test public void moveAndRemoveKeepTheLink() throws Exception {
        JSONArray linked = CreateHubArt.setDrill(blocks(), 0, "rondo");
        assertEquals("rondo", CreateHubArt.move(linked, 0, 1).getJSONObject(1).getString("drillId"));
        assertEquals("rondo", CreateHubArt.remove(linked, 1).getJSONObject(0).getString("drillId"));
    }

    private static MainActivity openSessionWith(JSONArray b) {
        MainActivity a = HubSmokeSupport.boot();
        a.store.put("session.blocks", b.toString());
        HubSmokeSupport.tapNav(a, "Create");
        // The redesigned Create hub opens an existing plan from its single hero action.
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("hero plan action", HubSmokeSupport.buttonStarting(a.body, "Continue the plan")));
        ShadowLooper.idleMainLooper();
        // Test updated to the redesign (19fec325 CreateHub, chapters): a chapter's drill line and its
        // drill actions only render once the chapter is open ("Nothing else is on the page until a
        // chapter is opened", 19fec325 CreateHub.java:291; "Drill: " :346), and "Link a drill" /
        // "Unlink drill" are icon actions named by their content description (:375-377), not text.
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("chapter 1", HubSmokeSupport.descStarting(a.body, "Chapter 1: ")));
        ShadowLooper.idleMainLooper();
        return a;
    }

    @Test public void linkedBlockShowsDrillNameAndUnlinkClearsIt() throws Exception {
        String name = DrillLibraryData.get("rondo").name;
        MainActivity a = openSessionWith(CreateHubArt.setDrill(blocks(), 0, "rondo"));
        assertTrue("shows linked drill", HubSmokeSupport.hasText(a.body, "Drill: " + name));
        HubSmokeSupport.nonNull("Unlink", HubSmokeSupport.descStarting(a.body, "Unlink drill")).performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(a.store.getArray("session.blocks").getJSONObject(0).has("drillId"));
        assertFalse(HubSmokeSupport.hasText(a.body, "Drill: " + name));
    }

    @Test public void unlinkedBlockOffersLinkAndUnknownIdIsNotShown() throws Exception {
        MainActivity a = openSessionWith(CreateHubArt.setDrill(blocks(), 0, "no-such-drill"));
        assertTrue(HubSmokeSupport.descStarting(a.body, "Link a drill") != null);
        assertFalse("unknown id is not displayed as a drill", HubSmokeSupport.hasText(a.body, "Drill: "));
    }

    @Test public void pickingFromTheDialogStoresTheChosenDrillId() throws Exception {
        MainActivity a = openSessionWith(blocks());
        HubSmokeSupport.nonNull("Link a drill", HubSmokeSupport.descStarting(a.body, "Link a drill")).performClick();
        android.app.Dialog d = HubSmokeSupport.latestSheet();
        assertTrue("sheet shown", d != null && d.isShowing());
        HubSmokeSupport.tapSheet(DrillLibraryData.all().get(1).name);
        ShadowLooper.idleMainLooper();
        assertEquals(DrillLibraryData.all().get(1).id, a.store.getArray("session.blocks").getJSONObject(0).getString("drillId"));
        assertFalse("second block untouched", a.store.getArray("session.blocks").getJSONObject(1).has("drillId"));
    }

    @Test public void exportedPlanNamesTheLinkedDrillOnlyWhenItExists() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        String name = DrillLibraryData.get("rondo").name;
        JSONArray b = CreateHubArt.setDrill(CreateHubArt.setDrill(blocks(), 0, "rondo"), 1, "no-such-drill");
        String report = a.create.sessionReport(b);
        assertTrue(report, report.contains("Drill: " + name));
        assertEquals("only the real drill is named", 1, report.split("Drill: ", -1).length - 1);
        assertTrue("existing lines unchanged", report.contains("15 min · Warm-up\nFocus: Two touches"));
    }
}
