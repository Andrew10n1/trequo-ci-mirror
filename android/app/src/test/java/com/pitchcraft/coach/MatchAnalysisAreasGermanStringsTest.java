package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German MatchAnalysisAreas lane (27 Dec 2026): the three honest
 * states, seventeen area labels/hints, mapping lines, counted-line
 * labels/templates and the five spec-10 questions resolve through
 * german-flag overloads from the EN/DE tables, mirrored key for key
 * in strings_match_areas.xml. English mirrors the former literals
 * exactly; German differs for every key; ids, canonical EN state
 * constants, counts and stored event values are unchanged.
 * CHECKED_PERSONAL_USE German.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchAnalysisAreasGermanStringsTest {

    private static Context localizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static JSONObject ev(String type, String team, int minute, String zone, String player) throws Exception {
        return new JSONObject().put("type", type).put("team", team).put("period", 1).put("zone", zone)
                .put("minute", minute).put("player", player).put("time", minute * 1000L);
    }

    private static JSONArray fixture() throws Exception {
        return new JSONArray()
                .put(ev("Shot", "us", 10, "Attacking third", "9"))
                .put(ev("Turnover", "us", 20, "Middle third", ""))
                .put(ev("Chance", "them", 21, "Defensive third", ""));
    }

    private static MatchAnalysisAreas.Area find(List<MatchAnalysisAreas.Area> areas, String id) {
        for (MatchAnalysisAreas.Area a : areas) if (a.id.equals(id)) return a;
        throw new AssertionError("area " + id);
    }

    @Test
    public void germanDiffersForEveryKeyAndTablesMatchResources() throws Exception {
        GermanCopyAssert.assertTablesMatch(localizedContext("en"), localizedContext("de"),
                "maa_", 102, MatchAnalysisAreasCopy.EN, MatchAnalysisAreasCopy.DE,
                MatchAnalysisAreasCopy.RES);
    }

    @Test
    public void englishMirrorsFormerAreaLiterals() throws Exception {
        List<MatchAnalysisAreas.Area> areas = MatchAnalysisAreas.build(fixture(), false);
        assertEquals(17, areas.size());
        assertEquals("Match context", find(areas, "context").label);
        assertEquals("Team structures", find(areas, "structures").label);
        assertEquals("Final-third behaviour", find(areas, "finalthird").label);
        assertEquals("Set pieces", find(areas, "setpieces").label);
        assertEquals(MatchAnalysisAreas.LOGGED, find(areas, "context").state);
        assertEquals("Logged evidence", find(areas, "context").stateLabel);
        assertEquals("Not recorded", find(areas, "structures").stateLabel);
        assertEquals("Your judgement only", find(areas, "weaknesses").stateLabel);
        assertEquals("3 events logged, minute 10 to 21.", find(areas, "context").lines.get(0));
        assertEquals("Us 2, opponent 1. 1st half 3, 2nd half 0.", find(areas, "context").lines.get(1));
        assertEquals("In the attacking third: Shot 1", find(areas, "finalthird").lines.get(0));
        assertEquals("#9: 1 logged event by us", find(areas, "individual").lines.get(0));
        List<MatchAnalysisAreas.Area> q = MatchAnalysisAreas.questions(fixture(), areas, false);
        assertEquals("What happened", q.get(0).label);
        assertEquals("3 events logged. Us 2, opponent 1.", q.get(0).lines.get(0));
        assertTrue(q.get(4).lines.get(0).startsWith(
                "Not recorded in the app, so only your notes can cover: Team structures"));
    }

    @Test
    public void germanAreasQuestionsAndCanonicalStates() throws Exception {
        List<MatchAnalysisAreas.Area> areas = MatchAnalysisAreas.build(fixture(), true);
        assertEquals(17, areas.size());
        assertEquals("Spielkontext", find(areas, "context").label);
        assertEquals("Teamstrukturen", find(areas, "structures").label);
        assertEquals("Verhalten im Angriffsdrittel", find(areas, "finalthird").label);
        assertEquals("Standardsituationen", find(areas, "setpieces").label);
        // Canonical state constants stay EN for comparison; display label is DE.
        assertEquals(MatchAnalysisAreas.LOGGED, find(areas, "context").state);
        assertEquals("Protokollierte Belege", find(areas, "context").stateLabel);
        assertEquals(MatchAnalysisAreas.NOT_RECORDED, find(areas, "structures").state);
        assertEquals("Nicht erfasst", find(areas, "structures").stateLabel);
        assertEquals(MatchAnalysisAreas.JUDGEMENT, find(areas, "weaknesses").state);
        assertEquals("Nur dein Urteil", find(areas, "weaknesses").stateLabel);
        assertEquals("3 Ereignisse protokolliert, Minute 10 bis 21.", find(areas, "context").lines.get(0));
        assertEquals("Wir 2, Gegner 1. 1. Halbzeit 3, 2. Halbzeit 0.", find(areas, "context").lines.get(1));
        assertEquals("Im Angriffsdrittel: Shot 1", find(areas, "finalthird").lines.get(0));
        assertEquals("#9: 1 protokolliertes Ereignis von uns", find(areas, "individual").lines.get(0));
        assertEquals("Auf 1 von 1 Ballverlusten von uns folgte in derselben oder der nächsten Minute "
                + "ein Abschluss, eine Chance oder ein Tor des Gegners.",
                find(areas, "transitions").lines.get(1));
        for (MatchAnalysisAreas.Area a : areas) {
            assertFalse(a.label, a.label.trim().isEmpty());
            assertFalse(a.hint, a.hint.trim().isEmpty());
            assertFalse(a.stateLabel, a.stateLabel.trim().isEmpty());
        }
        List<MatchAnalysisAreas.Area> q = MatchAnalysisAreas.questions(fixture(), areas, true);
        assertEquals(5, q.size());
        assertEquals("Was passiert ist", q.get(0).label);
        assertEquals("Warum es passiert ist", q.get(1).label);
        assertEquals("3 Ereignisse protokolliert. Wir 2, Gegner 1.", q.get(0).lines.get(0));
        assertTrue(q.get(4).lines.get(0).startsWith(
                "In der App nicht erfasst, nur deine Notizen können das abdecken: Teamstrukturen"));
        List<MatchAnalysisAreas.Area> empty = MatchAnalysisAreas.build(new JSONArray(), true);
        assertEquals("Noch keine Ereignisse protokolliert.", find(empty, "context").lines.get(0));
    }
}
