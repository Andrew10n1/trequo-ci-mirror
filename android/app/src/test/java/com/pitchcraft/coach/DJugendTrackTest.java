package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** D-Jugend menu: sections are drawers that open on tap; lessons, the scenario and observation ticks work inside. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendTrackTest {

    /** The drawer header whose description ends with its title (drawers are collapsed until tapped). */
    private static View drawer(MainActivity a, String title) {
        for (View v : HubSmokeSupport.all(a.body)) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().endsWith(". " + title)) return v;
        }
        throw new AssertionError("no drawer titled " + title);
    }

    private static void openDrawer(MainActivity a, String title) {
        drawer(a, title).performClick();
    }

    @Test public void sectionsAreDrawersThatExist() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        DJugendScreen.tab = "mehr";
        a.showPage("djugend");
        for (String t : new String[]{a.getString(R.string.djugend_section_track), a.getString(R.string.djugend_section_scenario), a.getString(R.string.djugend_section_drills_de), a.getString(R.string.djugend_section_observation)}) {
            assertTrue(t, drawer(a, t) != null);
        }
    }

    @Test public void lessonOpensToObjectiveAndBasis() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        DJugendScreen.tab = "mehr";
        a.showPage("djugend");
        openDrawer(a, a.getString(R.string.djugend_section_track));
        openDrawer(a, "Alle Kinder spielen");
        assertTrue(HubSmokeSupport.hasText(a.body, a.getString(R.string.djugend_lbl_objective) + ": Du planst eine Einheit"));
        assertTrue(HubSmokeSupport.hasText(a.body, a.getString(R.string.djugend_lbl_basis) + ": " + a.getString(R.string.djugend_ev_quelle) + " · DFB-Vision"));
    }

    @Test public void scenarioFeedbackNamesItsBasis() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        DJugendScreen.tab = "mehr";
        a.showPage("djugend");
        openDrawer(a, a.getString(R.string.djugend_section_scenario));
        HubSmokeSupport.buttonStarting(a.body, "„Schnell umschalten").performClick();
        assertTrue(HubSmokeSupport.hasText(a.body, "Schnelles Umschalten nennt Wolf nach Ballgewinn"));
        assertTrue(HubSmokeSupport.hasText(a.body, a.getString(R.string.djugend_ev_uebertragung)));
    }

    @Test public void observationTickCyclesAndPersists() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        DJugendScreen.tab = "mehr";
        a.showPage("djugend");
        openDrawer(a, a.getString(R.string.djugend_section_observation));
        openDrawer(a, "Technisch-koordinativ");
        HubSmokeSupport.buttonStarting(a.body, "Annahme unter Druck").performClick();
        assertTrue(HubSmokeSupport.hasText(a.body, "Annahme unter Druck — beobachtet"));
        String stored = a.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE)
                .getString("djugend.observation.v1", "{}"); // C-05 local-only welfare file
        assertEquals(0, new org.json.JSONObject(stored).getInt("technisch-koordinativ/0"));
    }
}
