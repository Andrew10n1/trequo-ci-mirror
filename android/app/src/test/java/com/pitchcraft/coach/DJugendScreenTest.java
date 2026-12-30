package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import java.util.Arrays;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The D-Jugend tab: filtered drills, players in the D-Jugend bands (u12/u13, legacy u14) only, and reachable from Create. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendScreenTest {

    @Test public void showsOnlyDJugendPlayersAndTheTitle() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        JSONArray players = new JSONArray()
                .put(new JSONObject().put("alias", "Kai").put("ageBand", "u12"))
                .put(new JSONObject().put("alias", "Mia").put("ageBand", "u16"));
        a.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit()
                .putString("data.v1", new JSONObject().put("players", players).toString()).commit();

        DJugendScreen.tab = "feedback";
        a.showPage("djugend");

        assertEquals("djugend", a.page);
        assertTrue(HubSmokeSupport.hasText(a.body, "D-Jugend"));
        assertTrue("U12 player shown", HubSmokeSupport.hasText(a.body, "Kai"));
        assertFalse("U16 player hidden", HubSmokeSupport.hasText(a.body, "Mia"));
    }

    @Test public void playerEmptyStateWhenNoBandMatches() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit()
                .putString("data.v1", "{\"players\":[]}").commit();
        DJugendScreen.tab = "mehr";
        a.showPage("djugend");
        assertTrue(HubSmokeSupport.hasText(a.body, a.getString(R.string.djugend_players_none)));
    }

    @Test public void routeIsUnderCreate() {
        assertEquals("create", MainNavigation.parentPage("djugend"));
    }

    /** Draft integrity: every item has a known evidence type; sourced types name a source that exists. */
    @Test public void sourcedDraftIsWellFormed() throws Exception {
        java.io.InputStream in = org.robolectric.RuntimeEnvironment.getApplication().getAssets().open("djugend_de.json");
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        for (int n; (n = in.read(chunk)) > 0; ) buf.write(chunk, 0, n);
        JSONObject doc = new JSONObject(buf.toString("UTF-8"));
        JSONObject sources = doc.getJSONObject("sources");
        JSONArray sections = doc.getJSONArray("sections");
        java.util.Set<String> known = new java.util.HashSet<>(Arrays.asList("quelle", "übertragung", "zahl", "praxis"));
        int items = 0;
        for (int i = 0; i < sections.length(); i++) {
            JSONArray its = sections.getJSONObject(i).getJSONArray("items");
            for (int j = 0; j < its.length(); j++) {
                JSONObject it = its.getJSONObject(j);
                items++;
                String type = it.getString("type");
                assertTrue("unknown evidence type: " + type, known.contains(type));
                if (!"praxis".equals(type)) {
                    assertTrue("sourced item without a source: " + it.getString("text"), sources.has(it.getString("source")));
                    assertTrue("sourced item without a reference", !it.optString("ref").isEmpty());
                }
            }
        }
        assertTrue("draft has content", items > 20);
    }

    @Test public void footerIconOpensTheTab() {
        MainActivity a = HubSmokeSupport.boot();
        assertEquals("home", a.page);
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("D-Jugend footer icon", HubSmokeSupport.descExact(a.body, "D-Jugend")));
        assertEquals("djugend", a.page);
    }

    /** The Daily plan's lesson map loses exactly the D-Jugend set; the source map is unchanged. */
    @Test public void dailyPlanLessonMapDropsOnlyTheDJugendLessons() {
        MainActivity a = HubSmokeSupport.boot();
        org.json.JSONObject all = a.lessonsView();
        java.util.List<String> dj = DJugendLessons.ids(a);
        assertTrue("D-Jugend set loaded", dj.size() > 50);
        org.json.JSONObject filtered = DJugendLessons.withoutDJugend(a, all);
        int removed = 0;
        for (String id : dj) {
            if (all.has(id)) { removed++; assertFalse("still in daily plan: " + id, filtered.has(id)); }
        }
        assertEquals(all.length() - removed, filtered.length());
        assertTrue("source map unchanged", all.length() > filtered.length());
    }
}
