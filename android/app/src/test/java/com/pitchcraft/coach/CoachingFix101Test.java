package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Fix101: archive privacy/restore, dedupe, deep import, no-baseline, GIF. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachingFix101Test {

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = values.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { values.put(key, value); }
        @Override public void remove(String key) { values.remove(key); }
    }

    private static PlayerIdp.Plan plan(String id, String alias) {
        PlayerIdp.Plan p = new PlayerIdp.Plan();
        p.playerId = id;
        p.alias = alias;
        return p;
    }

    @Test public void idpArchiveExportedClearedAndDeletedWithPlayer() throws Exception {
        MapStore store = new MapStore();
        PlayerIdp idp = new PlayerIdp(store);
        // Seed archive directly (41st plan path) plus one active plan.
        store.put(PlayerIdp.ARCHIVE_KEY,
                "[{\"playerId\":\"p9\",\"alias\":\"Player 9\",\"goals\":[]}]");
        assertNotNull(idp.save(plan("p1", "Player 7")));
        String export = PlayerDevelopmentView.exportJson(new JSONObject(),
                store.get(PlayerIdp.KEY, ""), store.get(PlayerIdp.ARCHIVE_KEY, ""));
        assertTrue(export.contains("idpArchive"));
        assertTrue(export.contains("Player 9"));
        // Delete-player removes archived plan too.
        idp.delete("p9");
        assertEquals(0, idp.archivedCount());
        // Delete-all removes both keys.
        store.put(PlayerIdp.ARCHIVE_KEY,
                "[{\"playerId\":\"p8\",\"alias\":\"Player 8\",\"goals\":[]}]");
        idp.deleteAll();
        assertEquals("", store.get(PlayerIdp.KEY, ""));
        assertEquals("", store.get(PlayerIdp.ARCHIVE_KEY, ""));
        assertEquals(0, idp.archivedCount());
    }

    @Test public void idpArchiveRestoreAndDelete() {
        MapStore store = new MapStore();
        PlayerIdp idp = new PlayerIdp(store);
        store.put(PlayerIdp.ARCHIVE_KEY,
                "[{\"playerId\":\"p9\",\"alias\":\"Player 9\",\"goals\":[]}]");
        assertTrue(idp.restoreArchived("p9"));
        assertEquals(0, idp.archivedCount());
        assertNotNull(idp.planFor("p9"));
        // Restore refuses when player already active.
        store.put(PlayerIdp.ARCHIVE_KEY,
                "[{\"playerId\":\"p9\",\"alias\":\"Player 9\",\"goals\":[]}]");
        assertFalse(idp.restoreArchived("p9"));
        assertTrue(idp.deleteArchived("p9"));
        assertEquals(0, idp.archivedCount());
    }

    @Test public void handoffAppendDedupesRepeatTap() {
        JSONArray added = new JSONArray().put(CoachingHandoffs.block("Rondo", 12, "Two touch", "d1"));
        JSONArray once = CoachingHandoffs.appendBlocks(new JSONArray(), added);
        JSONArray twice = CoachingHandoffs.appendBlocks(once, added);
        assertEquals(1, once.length());
        assertEquals(1, twice.length());
        assertEquals(0, CoachingHandoffs.newBlockCount(once, added));
    }

    @Test public void scenarioImportRejectsDeepGarbage() {
        assertNull(CoachingHandoffs.parseScenarioImport(
                "{\"name\":\"x\",\"phases\":[{\"objects\":[42]}]}"));
        assertNull(CoachingHandoffs.parseScenarioImport(
                "{\"name\":\"x\",\"phases\":[{\"objects\":[{\"x\":\"NaN\"}]}]}"));
        assertNull(CoachingHandoffs.parseScenarioImport(
                "{\"name\":\"" + "x".repeat(81) + "\",\"phases\":[{\"objects\":[]}]}"));
        assertNotNull(CoachingHandoffs.parseScenarioImport(
                "{\"name\":\"Press\",\"workflow\":{},\"phases\":[{\"name\":\"P1\","
                        + "\"objects\":[{\"x\":50,\"y\":30,\"type\":\"player\",\"label\":\"7\"}],"
                        + "\"arrows\":[]}]}"));
    }

    @Test public void matchWeekNoBaselineIsRelativeShapeNotOne() {
        MatchWeek.Week w = MatchWeek.build("Rivals", "Press", 0, 0, false, false);
        assertEquals(0, w.previousWeekLoad);
        assertTrue("planned total " + w.plannedTotal(), w.plannedTotal() > 20);
        assertTrue(w.plannedTotal() < 400);
    }

    @Test public void matchWeekArchiveRestoreDelete() {
        MapStore store = new MapStore();
        MatchWeek weeks = new MatchWeek(store);
        MatchWeek.Week w = MatchWeek.build("Rivals", "Press", 1000, 0, false, false);
        assertNotNull(weeks.save(w));
        store.put(MatchWeek.ARCHIVE_KEY, store.get(MatchWeek.KEY, ""));
        assertEquals(1, weeks.archivedCount());
        assertTrue(weeks.deleteArchived(w.id));
        assertEquals(0, weeks.archivedCount());
    }

    @Test public void notebookExportIncludesLessonAnswers() throws Exception {
        JSONArray answers = new JSONArray().put(new JSONObject()
                .put("title", "Pressing").put("answer", "Trigger: back pass"));
        String out = CoachingHandoffs.notebookExport(new JSONArray(), answers, false);
        assertTrue(out.contains("Lesson answers"));
        assertTrue(out.contains("Trigger: back pass"));
    }

    @Test public void canonicalGameModelIndexCoversAllAreas() throws Exception {
        java.util.List<String[]> areas = new java.util.ArrayList<>();
        areas.add(new String[]{"Build-up", "Play through the pivot"});
        areas.add(new String[]{"Defending", "Compact block"});
        JSONObject o = new JSONObject(
                CoachingHandoffs.canonicalGameModelIndex(areas, 3));
        assertEquals("Play through the pivot",
                o.getJSONObject("areas").getString("Build-up"));
        assertEquals(3, o.getInt("boardSnapshots"));
    }

    @Test public void gifEncoderProducesAnimatedGif() {
        List<int[]> frames = new ArrayList<>();
        int[] a = new int[16 * 16];
        int[] b = new int[16 * 16];
        java.util.Arrays.fill(a, 0xFF00FF00);
        java.util.Arrays.fill(b, 0xFFFF0000);
        frames.add(a);
        frames.add(b);
        byte[] gif = BoardGifExport.encode(frames, 16, 16, 100);
        assertEquals("GIF89a", new String(gif, 0, 6, java.nio.charset.StandardCharsets.US_ASCII));
        assertEquals(0x3B, gif[gif.length - 1] & 0xFF);
        String body = new String(gif, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(body.contains("NETSCAPE2.0"));
    }
}
