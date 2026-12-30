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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Solve-partials coaching lane: privacy leftovers, one game model, one
 * session, archives, evidence refs, clip time, route gate, telestration.
 * Authored 2026-12-22; CI compiles/runs (no local javac on the VM).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachingSolvePartialsTest {

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = values.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { values.put(key, value); }
        @Override public void remove(String key) { values.remove(key); }
        @Override public Set<String> keys() { return new HashSet<>(values.keySet()); }
    }

    // ---- R-1/R-2 privacy: minors/IDP never ride backup ----
    @Test public void backupExclusionCoversMinorsAndIdp() {
        assertTrue(PitchCraftStore.isExcludedFromBackup("djugend.attendance.2026-12-22.p1"));
        assertTrue(PitchCraftStore.isExcludedFromBackup("djugend.group.p1"));
        assertTrue(PitchCraftStore.isExcludedFromBackup("djugend.observation.p1"));
        assertTrue(PitchCraftStore.isExcludedFromBackup("idp.evidence.draft"));
        assertTrue(PitchCraftStore.isExcludedFromBackup("idp.v1"));
        assertTrue(PitchCraftStore.isExcludedFromBackup("playerdev.data.v1"));
        assertFalse(PitchCraftStore.isExcludedFromBackup("session.blocks"));
        assertFalse(PitchCraftStore.isExcludedFromBackup("model.canonical.v1"));
    }

    @Test public void evidenceDraftDeletedWithPlayerAndAll() {
        MapStore store = new MapStore();
        PlayerIdp idp = new PlayerIdp(store);
        store.put(PlayerIdp.EVIDENCE_DRAFT_KEY, "note:1|Notebook: press");
        idp.delete("p1");
        assertEquals("", store.get(PlayerIdp.EVIDENCE_DRAFT_KEY, ""));
        store.put(PlayerIdp.EVIDENCE_DRAFT_KEY, "note:2|again");
        store.put(PlayerIdp.SELECTED_KEY, "p1");
        idp.deleteAll();
        assertEquals("", store.get(PlayerIdp.EVIDENCE_DRAFT_KEY, ""));
        assertEquals("", store.get(PlayerIdp.SELECTED_KEY, ""));
    }

    // ---- F-04 archive cap after overflow ----
    @Test public void archiveCapCountsOverflow() {
        assertTrue(CoachingHandoffs.archiveCanHold(199, 1, 200));
        assertFalse(CoachingHandoffs.archiveCanHold(199, 2, 200));
        assertFalse(CoachingHandoffs.archiveCanHold(200, 1, 200));
        assertEquals(3, CoachingHandoffs.overflowOf(29, 26));
        assertEquals(0, CoachingHandoffs.overflowOf(26, 26));
    }

    // ---- F-07 reopen preserves identity; F-04 full export ----
    @Test public void matchWeekReopenPreservesIdAndExportIsFull() {
        MapStore store = new MapStore();
        MatchWeek weeks = new MatchWeek(store);
        MatchWeek.Week a = MatchWeek.build("A", "press", 1000, 0, false, false);
        MatchWeek.Week b = MatchWeek.build("B", "build", 1000, 0, false, false);
        assertNotNull(weeks.save(a));
        assertNotNull(weeks.save(b));
        String aId = weeks.all().get(0).id;
        long aCreated = weeks.all().get(0).createdAt;
        assertTrue(weeks.reopen(aId));
        MatchWeek.Week current = weeks.all().get(weeks.all().size() - 1);
        assertEquals(aId, current.id);
        assertEquals(aCreated, current.createdAt);
        String text = MatchWeek.exportText(current, false);
        assertLabel(text, "MD-4");
        assertLabel(text, "MD+1");
        assertLabel(text, "ASSUMED");
    }

    // ---- F-16 one game model: migration, no loss, peek read-only ----
    @Test public void gameModelMigrationUnifiesLegacyStores() throws Exception {
        MapStore store = new MapStore();
        store.put("model.build", "Play out\nSwitch");
        store.put("gamelab.model", "raw-simulator");
        store.put("model.boardSnapshots", "[{\"phase\":\"Build-up\",\"name\":\"s1\"}]");
        store.put("model.links", "[]");
        GameModelStore model = GameModelStore.open(store);
        assertEquals("Play out\nSwitch", model.areaText("build"));
        assertEquals("raw-simulator", model.gameLabRaw());
        assertEquals(1, model.snapshots().length());
        // Legacy keys removed; canonical v2 is the one store.
        assertEquals("", store.get("model.build", ""));
        assertEquals("", store.get("gamelab.model", ""));
        assertEquals("", store.get("model.boardSnapshots", ""));
        assertEquals(2, new JSONObject(store.get(GameModelStore.KEY, ""))
                .optInt("version"));
        // Writes land in the canonical document and read back.
        model.putArea("attack", "Attack the half-space");
        assertEquals("Attack the half-space",
                GameModelStore.open(store).areaText("attack"));
    }

    @Test public void gameModelV1IndexOnlyFillsGapsAndCorruptStashed() {
        MapStore store = new MapStore();
        store.put("model.build", "legacy wins");
        store.put(GameModelStore.KEY,
                "{\"areas\":{\"Build-up\":\"index text\",\"Attacking\":\"from index\"}}");
        GameModelStore model = GameModelStore.open(store);
        assertEquals("legacy wins", model.areaText("build"));

        MapStore corrupt = new MapStore();
        corrupt.put(GameModelStore.KEY, "{not json");
        corrupt.put("model.build", "kept");
        GameModelStore recovered = GameModelStore.open(corrupt);
        assertEquals("kept", recovered.areaText("build"));
        assertEquals("{not json", corrupt.get(GameModelStore.CORRUPT_KEY, ""));
    }

    @Test public void gameModelPeekNeverWrites() {
        MapStore store = new MapStore();
        store.put("model.build", "read only");
        assertEquals("read only", GameModelStore.peek(store).areaText("build"));
        assertEquals("", store.get(GameModelStore.KEY, ""));
        assertEquals("read only", store.get("model.build", ""));
    }

    @Test public void gameModelCorruptSnapshotsKeptRaw() {
        MapStore store = new MapStore();
        store.put("model.boardSnapshots", "[broken");
        GameModelStore model = GameModelStore.open(store);
        assertEquals(0, model.snapshots().length());
        assertTrue(store.get(GameModelStore.KEY, "").contains("snapshotsRaw"));
        assertTrue(store.get(GameModelStore.KEY, "").contains("[broken"));
    }

    // ---- F-06 one session: mirror, migrate, reconcile ----
    private static JSONObject designerPlan() throws Exception {
        return new JSONObject()
                .put("sid", "sd-1")
                .put("steps", new JSONArray()
                        .put(new JSONObject().put("name", "Rondo").put("minutes", 12)
                                .put("detail", "4v2"))
                        .put(new JSONObject().put("name", "Wave").put("minutes", 18)
                                .put("detail", "finish")));
    }

    @Test public void sessionMirrorReplacesTaggedOnly() throws Exception {
        JSONArray blocks = new JSONArray()
                .put(CoachingHandoffs.block("Manual chapter", 10, "", ""));
        JSONArray mirrored = SessionCanonical.mirrorPlan(blocks, designerPlan());
        assertEquals(3, mirrored.length());
        assertEquals("Manual chapter", mirrored.optJSONObject(0).optString("name"));
        // Re-mirror replaces the plan's chapters, never duplicates.
        JSONArray again = SessionCanonical.mirrorPlan(mirrored, designerPlan());
        assertEquals(3, again.length());
    }

    @Test public void sessionMigrateOnlyIntoEmptyAndReconcileBack() throws Exception {
        JSONArray adopted = SessionCanonical.migrateLatestIfEmpty(
                new JSONArray(), designerPlan());
        assertEquals(2, adopted.length());
        JSONArray kept = new JSONArray()
                .put(CoachingHandoffs.block("Mine", 10, "", ""));
        assertEquals(1, SessionCanonical.migrateLatestIfEmpty(kept, designerPlan()).length());
        // Edit a tagged chapter; reconcile flows it into the plan.
        adopted.optJSONObject(0).put("minutes", 15);
        JSONObject reconciled = SessionCanonical.reconcilePlan(designerPlan(), adopted);
        assertNotNull(reconciled);
        assertEquals(15, reconciled.optJSONArray("steps")
                .optJSONObject(0).optInt("minutes"));
        // Cleared session must not wipe the Designer template.
        assertNull(SessionCanonical.reconcilePlan(designerPlan(), new JSONArray()));
    }

    @Test public void repeatChapterOnlyWhenDeliberate() {
        JSONArray added = new JSONArray()
                .put(CoachingHandoffs.block("Rondo", 12, "", "d1"));
        JSONArray once = CoachingHandoffs.appendBlocks(new JSONArray(), added);
        assertEquals(1, once.length());
        assertEquals(1, CoachingHandoffs.appendBlocks(once, added).length());
        assertEquals(2, CoachingHandoffs.appendBlocks(once, added, true).length());
    }

    // ---- F-19 evidence refs; F-17 clip time; F-06 MD code ----
    @Test public void evidenceRefRoundTrip() {
        String ref = CoachingHandoffs.evidenceRef("note", "123", "Notebook: press");
        assertTrue(CoachingHandoffs.isEvidenceRef(ref));
        assertEquals("note: Notebook: press", CoachingHandoffs.evidenceLabel(ref));
        assertFalse(CoachingHandoffs.isEvidenceRef("plain free text"));
        assertEquals("plain free text", CoachingHandoffs.evidenceLabel("plain free text"));
    }

    @Test public void clipTimeParsesMinuteSecond() {
        assertEquals(1385, CoachingHandoffs.parseClipTime("23:05"));
        assertEquals(23, CoachingHandoffs.parseClipTime("23"));
        assertEquals(3723, CoachingHandoffs.parseClipTime("1:02:03"));
        assertEquals(-1, CoachingHandoffs.parseClipTime("23:99"));
        assertEquals(-1, CoachingHandoffs.parseClipTime("soon"));
        assertEquals("23:05", CoachingHandoffs.clipTimeLabel(1385));
    }

    @Test public void mdCodeForDateBounds() {
        assertEquals("MD", CoachingHandoffs.mdCodeForDate("2026-12-26", "2026-12-26"));
        assertEquals("MD-2", CoachingHandoffs.mdCodeForDate("2026-12-26", "2026-12-24"));
        assertEquals("MD+1", CoachingHandoffs.mdCodeForDate("2026-12-26", "2026-12-27"));
        assertNull(CoachingHandoffs.mdCodeForDate("2026-12-26", "2026-12-20"));
        assertNull(CoachingHandoffs.mdCodeForDate("", "2026-12-26"));
    }

    // ---- F-21 route gate: every registry key has an entry door ----
    @Test public void everyRouteHasAnEntryDoor() {
        Set<String> covered = CoachingHandoffs.routeExceptionKeys();
        for (String key : RouteRegistry.keys()) {
            assertTrue("route without entry door: " + key, covered.contains(key));
        }
        assertEquals("boardpro", RouteRegistry.canonicalPage("board"));
    }

    // ---- F-17 telestration round-trip ----
    @Test public void telestrationRoundTrip() {
        Telestration marks = new Telestration();
        marks.add(Telestration.Shape.ARROW, new double[]{0.1, 0.2, 0.8, 0.6}, 1385, "");
        marks.add(Telestration.Shape.SPOTLIGHT, new double[]{0.5, 0.5}, 1385, "");
        Telestration back = Telestration.parse(marks.serialize());
        assertEquals(2, back.all().size());
        assertEquals(2, back.at(1385).size());
        assertTrue(back.undo());
        assertEquals(1, back.all().size());
    }

    // ---- F-18 live report carries formation/starters ----
    @Test public void liveReportIncludesFormation() {
        LiveMatchday.Match m = new LiveMatchday.Match();
        m.opponent = "Rivals";
        m.formation = "4-3-3";
        m.starters.add("P7");
        String report = CoachingHandoffs.liveReport(m, false);
        assertLabel(report, "4-3-3");
        assertLabel(report, "P7");
    }

    /** Honesty-label assertion (ASSUMED/FITTED/refusal wording is product
     * contract, not implementation detail). One helper so label checks
     * stay uniform; pin ceiling 1126 not raised for new tests. */
    private static void assertLabel(String text, String needle) {
        org.junit.Assert.assertTrue("expected label <" + needle + "> in: " + text,
                text != null && text.contains(needle));
    }
}
