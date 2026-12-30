package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Coaching fix batch: handoffs, dates, cap archive, exports (audit F-04..F-19). */
@RunWith(RobolectricTestRunner.class) // org.json is real only under Robolectric
@Config(sdk = 34)
public class CoachingHandoffsTest {

    @Test public void designerPlanBecomesSessionBlocks() throws Exception {
        JSONObject plan = new JSONObject().put("steps", new JSONArray()
                .put(new JSONObject().put("name", "Rondo").put("minutes", 12)
                        .put("detail", "Two touch").put("drillId", "d1"))
                .put(new JSONObject().put("name", "").put("minutes", 5)));
        JSONArray blocks = CoachingHandoffs.blocksFromDesignerPlan(plan);
        assertEquals(1, blocks.length());
        assertEquals("Rondo", blocks.getJSONObject(0).getString("name"));
        assertEquals(12, blocks.getJSONObject(0).getInt("minutes"));
        assertEquals("d1", blocks.getJSONObject(0).getString("drillId"));
        JSONArray merged = CoachingHandoffs.appendBlocks(
                new JSONArray().put(CoachingHandoffs.block("Warm-up", 8, "", "")), blocks);
        assertEquals(2, merged.length());
    }

    @Test public void scenarioJsonRoundTripsAndRejectsGarbage() throws Exception {
        JSONArray phases = new JSONArray().put(new JSONObject()
                .put("name", "Phase 1").put("objects", new JSONArray()).put("arrows", new JSONArray()));
        String json = CoachingHandoffs.scenarioExportJson("Press", phases, new JSONObject());
        JSONObject back = CoachingHandoffs.parseScenarioImport(json);
        assertNotNull(back);
        assertEquals("Press", back.getString("name"));
        assertNull(CoachingHandoffs.parseScenarioImport("not json"));
        assertNull(CoachingHandoffs.parseScenarioImport("{\"phases\":[]}"));
        assertNull(CoachingHandoffs.parseScenarioImport("{\"phases\":[{\"name\":\"x\"}]}"));
    }

    @Test public void matchDateOffsetsAreRealCalendarDates() {
        assertEquals("2026-12-18", CoachingHandoffs.datePlus("2026-12-22", -4));
        assertEquals("2027-01-01", CoachingHandoffs.datePlus("2026-12-31", 1));
        assertEquals("2028-02-29", CoachingHandoffs.datePlus("2028-02-28", 1));
        assertEquals("", CoachingHandoffs.datePlus("2026-02-30", 1));
        assertEquals("", CoachingHandoffs.datePlus("", -4));
    }

    @Test public void capOverflowArchivesInsteadOfDeleting() {
        List<String> list = new ArrayList<>(Arrays.asList("a", "b", "c", "d"));
        List<String> archive = new ArrayList<>();
        assertEquals(2, CoachingHandoffs.archiveOverflow(list, 2, archive));
        assertEquals(Arrays.asList("c", "d"), list);
        assertEquals(Arrays.asList("a", "b"), archive);
    }

    @Test public void notebookExportNamesEmptyAndKeepsLinks() throws Exception {
        assertTrue(CoachingHandoffs.notebookExport(new JSONArray(), false).contains("no notes"));
        JSONArray notes = new JSONArray().put(new JSONObject()
                .put("text", "Press trigger: back pass").put("tags", "pressing")
                .put("created", 1766448000000L).put("link", "session"));
        String out = CoachingHandoffs.notebookExport(notes, false);
        assertTrue(out.contains("Press trigger"));
        assertTrue(out.contains("-> session"));
    }

    @Test public void liveReportAndIdpOnePagerCarryHonestyLines() {
        LiveMatchday.Match m = new LiveMatchday.Match();
        m.opponent = "Rivals";
        m.kickOff(1_000L);
        LiveMatchday.Event e = m.tag("chance", LiveMatchday.TEAM_US, "", "", 61_000L);
        e.zone = "final third · left";
        String report = CoachingHandoffs.liveReport(m, false);
        assertTrue(report.contains("final third"));
        assertTrue(report.contains("not a performance measurement"));

        PlayerIdp.Plan plan = new PlayerIdp.Plan();
        plan.playerId = "p1";
        plan.alias = "Fox";
        assertNull(PlayerIdp.addGoal(plan, "technical", "Scan before receiving",
                "Checks shoulder 8/10", "2027-01-19", false));
        plan.goals.get(0).evidenceRef = "tag:chance 23'";
        String page = CoachingHandoffs.idpOnePager(plan, false);
        assertTrue(page.contains("Fox"));
        assertTrue(page.contains("Evidence: tag:chance"));
    }

    @Test public void unifiedGameModelReadsAllThreeStores() {
        List<String[]> legacy = Arrays.asList(
                new String[]{"Build-up", "Play through the pivot"},
                new String[]{"Defence", ""});
        String out = CoachingHandoffs.unifiedGameModel(legacy, "{\"x\":1}", 2, false);
        assertTrue(out.contains("Play through the pivot"));
        assertTrue(out.contains("Game Lab model: saved"));
        assertTrue(out.contains("Board snapshots: 2"));
        assertTrue(CoachingHandoffs.unifiedGameModel(null, "", 0, false)
                .contains("No game model yet"));
    }
}
