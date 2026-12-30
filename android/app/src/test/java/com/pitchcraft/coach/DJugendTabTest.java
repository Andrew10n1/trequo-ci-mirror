package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendTabTest {

    private static MainActivity bootWithKid() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        JSONArray players = new JSONArray().put(new JSONObject().put("id", "k1").put("alias", "Kai").put("ageBand", "u12"));
        a.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit()
                .putString("data.v1", new JSONObject().put("players", players).toString()).commit();
        return a;
    }

    private static android.view.View descEnding(android.view.View root, String end) {
        for (android.view.View v : HubSmokeSupport.all(root)) if (HubSmokeSupport.desc(v).endsWith(end)) return v;
        return null;
    }

    private static void open(MainActivity a, String tab) {
        DJugendScreen.tab = tab;
        a.showPage("djugend");
    }

    @Test public void plannerShowsWeekCoverAndStart() throws Exception {
        MainActivity a = bootWithKid();
        open(a, "planer");
        assertTrue(HubSmokeSupport.hasText(a.body, "Heutige Einheit"));
        assertNotNull(HubSmokeSupport.descStarting(a.body, a.getString(R.string.cd_start_session)));
        assertTrue(HubSmokeSupport.hasText(a.body, "M\n"));
    }

    @Test public void startingASessionShowsItRunning() throws Exception {
        MainActivity a = bootWithKid();
        open(a, "planer");
        android.view.View start = null;
        for (android.view.View v : HubSmokeSupport.all(a.body)) if (a.getString(R.string.cd_start_session).contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription())) start = v;
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("start", start));
        assertTrue(HubSmokeSupport.hasText(a.body, "Einheit läuft"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Einheit beenden und auswerten"));
    }

    @Test public void drillsTabListsAllEightyEightAndOpensDetail() throws Exception {
        MainActivity a = bootWithKid();
        DJugendDrillsView.areaFilter = "";
        DJugendDrillsView.query = "";
        DJugendDrillsView.openDrill = "";
        open(a, "drills");
        assertTrue(HubSmokeSupport.hasText(a.body, "88 von 88 Drills"));
        DJugendDrillsView.openDrill = "wein-2v2-four-goals";
        open(a, "drills");
        assertTrue(HubSmokeSupport.hasText(a.body, "Coaching-Punkte"));
        assertTrue(HubSmokeSupport.hasText(a.body, "15 m"));
        DJugendDrillsView.openDrill = "";
    }

    @Test public void drillFilterNarrowsByAreaAndQuery() throws Exception {
        MainActivity a = bootWithKid();
        List<DJugendDrillLibrary.Drill> all = new DJugendData(a).library();
        assertEquals(88, all.size());
        List<DJugendDrillLibrary.Drill> kog = DJugendDrillsView.filter(all, "kognitiv", "");
        assertTrue(kog.size() > 0 && kog.size() < all.size());
        for (DJugendDrillLibrary.Drill d : kog) assertTrue(d.areas.contains("kognitiv"));
        assertEquals(1, DJugendDrillsView.filter(all, "", "vier tore").size());
    }

    @Test public void guideHasEightyOneItemsAndSplitsTactics() throws Exception {
        MainActivity a = bootWithKid();
        List<DJugendGuide.Item> g = new DJugendData(a).guide();
        assertEquals(84, g.size());
        int seven = DJugendGuideView.items(g, DJugendGuide.SECTION_TACTICS, "7 gegen 7").size();
        int nine = DJugendGuideView.items(g, DJugendGuide.SECTION_TACTICS, "9 gegen 9").size();
        int all = DJugendGuide.section(g, DJugendGuide.SECTION_TACTICS).size();
        assertTrue(seven < all && nine < all && seven > 0 && nine > 0);
        for (DJugendGuide.Item i : DJugendGuideView.items(g, DJugendGuide.SECTION_TACTICS, "7 gegen 7")) {
            assertFalse(i.id.startsWith("t-9-"));
        }
        open(a, "leitfaden");
        assertTrue(HubSmokeSupport.hasText(a.body, "Leitfaden"));
    }

    @Test public void developmentTabRecordsAnObservationOnTheDevice() throws Exception {
        MainActivity a = bootWithKid();
        DJugendDevelopmentView.playerIndex = 0;
        DJugendDevelopmentView.obsArea = "kognitiv";
        open(a, "entwicklung");
        assertTrue(HubSmokeSupport.hasText(a.body, "Gemessen"));
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("state", descEnding(a.body, ": beobachtet")));
        JSONObject kid = new DJugendData(a).players().get(0);
        assertEquals(1, DJugendDevelopment.observations(kid).size());
        DJugendDevelopmentView.obsArea = "";
    }

    @Test public void feedbackTabShowsKidAndEvidenceInGerman() throws Exception {
        MainActivity a = bootWithKid();
        open(a, "feedback");
        assertTrue(HubSmokeSupport.hasText(a.body, "Rückmeldung pro Kind"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Kai"));
        assertEquals("[gemessen] x", DJugendFeedbackView.germanLabel("[measured] x"));
    }

    @Test public void runRoundTripKeepsDrillsAndDoneState() throws Exception {
        MainActivity a = bootWithKid();
        DJugendData d = new DJugendData(a);
        DJugendSessionEngine.Session s = DJugendSessionEngine.plan(d.library(), d.track(), d.scenario(), "", 60, 1L);
        Set<String> done = new java.util.HashSet<>();
        if (!s.drills.isEmpty()) done.add(s.drills.get(0).id);
        DJugendRun.Active back = DJugendRun.decode(DJugendRun.encode(new DJugendRun.Active(s, 5L, done)), d.library());
        assertNotNull(back);
        assertEquals(s.drills.size(), back.session.drills.size());
        assertEquals(done, back.done);
        assertEquals(s.planItems.size(), back.session.planItems.size());
        assertNull(DJugendRun.decode("", d.library()));
        assertNull(DJugendRun.decode("{broken", d.library()));
    }

    @Test public void weekAndDayHelpers() {
        long wed = java.util.Calendar.getInstance().getTimeInMillis();
        List<String> w = DJugendRun.weekDates(wed);
        assertEquals(7, w.size());
        assertEquals(DailySessionStore.dateString(wed), w.get(DJugendRun.dayIndex(wed)));
        assertEquals(new java.util.HashSet<>(Arrays.asList(1, 3)), DJugendRun.parseDays("1, 3,x,9"));
        assertEquals("1,3", DJugendRun.formatDays(DJugendRun.parseDays("3,1")));
    }

    @Test public void fieldSizeIsReadFromSetupOrAbsent() {
        float[] s = DJugendRun.fieldSize("Feld etwa 15 × 15 m (Beispielmaß der Quelle)");
        assertEquals(15f, s[0], 0f);
        assertNull(DJugendRun.fieldSize("Ein Feld, vier Hütchen."));
    }

    @Test public void radarPlotsNothingForUnobservedAreas() {
        JSONObject kid = new JSONObject();
        DJugendDevelopment.Development dev = DJugendDevelopment.forPlayer(kid, "2026-12-16");
        for (DJugendDevelopment.AreaSummary s : dev.areas) {
            assertEquals(0.0, DJugendRadarView.plotted(s, true), 0.0);
        }
    }
}
