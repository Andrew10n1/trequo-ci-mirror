package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** D-Jugend upgrade: hierarchy, target clarity, EN/DE chrome, 48dp/TalkBack semantics. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendUpgradeTest {

    private static MainActivity boot() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        JSONArray players = new JSONArray().put(new JSONObject().put("id", "k1").put("alias", "Kai").put("ageBand", "u12"));
        a.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit()
                .putString("data.v1", new JSONObject().put("players", players).toString()).commit();
        return a;
    }

    private static void open(MainActivity a, String tab) {
        DJugendScreen.tab = tab;
        a.showPage("djugend");
    }

    @Test public void bilingualAreaLabelsAndSearch() throws Exception {
        assertEquals("Kognitiv \u00B7 Cognitive", DJugendUi.areaLabelBilingual("kognitiv"));
        assertEquals("Mental", DJugendUi.areaLabelBilingual("mental"));
        MainActivity a = boot();
        java.util.List<DJugendDrillLibrary.Drill> all = new DJugendData(a).library();
        assertFalse(DJugendDrillsView.filter(all, "", "cognitive").isEmpty());
        assertFalse(DJugendDrillsView.filter(all, "", "kognitiv").isEmpty());
    }

    @Test public void drillCardsShowAimAndHonestHeroLabel() throws Exception {
        MainActivity a = boot();
        DJugendDrillsView.areaFilter = "";
        DJugendDrillsView.query = "";
        DJugendDrillsView.openDrill = "";
        open(a, "drills");
        assertTrue(HubSmokeSupport.hasText(a.body, "Erster Treffer"));
        assertFalse("no invented weekly pick", HubSmokeSupport.hasText(a.body, "Drill der Woche"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Ziel:"));
        assertTrue(HubSmokeSupport.hasDescWith(a.body, "Ziel:"));
        // Every tappable drill card is focusable and at least 48dp tall (min height).
        int cards = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            String d = HubSmokeSupport.desc(v);
            if (d.startsWith("Drill ") && d.contains("\u00F6ffnen")) {
                cards++;
                assertTrue("card focusable: " + d, v.isFocusable());
                assertTrue("card minHeight>=48dp: " + d,
                        v.getMinimumHeight() >= PremiumUi.dp(a, 48) || v.getLayoutParams().height >= PremiumUi.dp(a, 48));
            }
        }
        assertTrue("hero + grid cards", cards > 10);
    }

    @Test public void emptyDrillSearchOffersReset() throws Exception {
        MainActivity a = boot();
        DJugendDrillsView.areaFilter = "";
        DJugendDrillsView.query = "zzz-kein-treffer";
        DJugendDrillsView.openDrill = "";
        open(a, "drills");
        assertTrue(HubSmokeSupport.hasText(a.body, "0 von 88 Drills"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Nichts gefunden."));
        assertTrue(HubSmokeSupport.hasText(a.body, "Filter zur\u00FCcksetzen"));
        DJugendDrillsView.query = "";
    }

    @Test public void plannerWeekCellsAreSelectable48dp() throws Exception {
        MainActivity a = boot();
        open(a, "planer");
        assertTrue(HubSmokeSupport.hasText(a.body, "Woche, Einheit und Ablauf"));
        assertTrue(HubSmokeSupport.hasDescWith(a.body, "Week, session and running order"));
        int cells = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            String d = HubSmokeSupport.desc(v);
            if (d.contains("Tippen, um Training")) {
                cells++;
                assertTrue(v.isFocusable());
                assertTrue(v.getMinimumHeight() >= PremiumUi.dp(a, 48));
                assertTrue(v.getMinimumWidth() >= PremiumUi.dp(a, 48));
            }
        }
        assertEquals(7, cells);
        assertTrue(HubSmokeSupport.hasDescWith(a.body, "Belastung:"));
    }

    @Test public void tabRailMarksSelectedBilingual() throws Exception {
        MainActivity a = boot();
        open(a, "entwicklung");
        View selected = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v.isSelected() && HubSmokeSupport.desc(v).contains("Entwicklung")) selected = v;
        }
        assertNotNull(selected);
        assertTrue(selected.isSelected());
        assertTrue(selected.isFocusable());
        assertTrue(selected.getMinimumHeight() >= PremiumUi.dp(a, 48));
        assertTrue(HubSmokeSupport.desc(selected).contains("ausgew\u00E4hlt"));
    }
}
