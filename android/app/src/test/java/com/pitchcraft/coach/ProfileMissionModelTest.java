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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Lane 9: honest radar encoding, weighted evidence level, qualifying, ladder. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ProfileMissionModelTest {
    private static final long NOW = 1_700_000_000_000L;
    private static final long DAY = ProfileMissionModel.DAY_MS;

    static final class SimStore implements KeyValueStore {
        final java.util.Map<String, Object> map = new java.util.HashMap<>();
        public String get(String k, String f) { Object v = map.get(k); return v == null ? f : String.valueOf(v); }
        public void put(String k, String v) { map.put(k, v); }
        public int getInt(String k, int f) { Object v = map.get(k); return v instanceof Number ? ((Number) v).intValue() : f; }
        public void putInt(String k, int v) { map.put(k, v); }
    }

    @Test public void radiusIsJudgedLevelOnlyNoBaseWeaknessNeverEnlarges() {
        assertEquals(0f, ProfileMissionModel.radiusFor(-1, 0), 0.001f);
        assertEquals(0f, ProfileMissionModel.radiusFor(3, 0), 0.001f);
        assertEquals(1f / 3f, ProfileMissionModel.radiusFor(1, 2), 0.001f);
        assertEquals(1f, ProfileMissionModel.radiusFor(3, 1), 0.001f);
        // Weakness present raises coverage (present/4) but the axis radius is unchanged.
        float withWeakness = ProfileMissionModel.coverageFor(true, "", "weak", "");
        float without = ProfileMissionModel.coverageFor(true, "", "", "");
        assertEquals(0.5f, withWeakness, 0.001f);
        assertEquals(0.25f, without, 0.001f);
        ProfileMissionModel.Axis a = new ProfileMissionModel.Axis("X", 1, 2, 0, NOW, false, withWeakness, "");
        assertEquals(1f / 3f, a.radius(), 0.001f);
    }

    @Test public void weightedLevelFavoursRecentAndUncertaintyIsFacts() {
        double w = ProfileMissionModel.weightedLevel(
                Arrays.asList(3, 1), Arrays.asList(NOW - 60 * DAY, NOW), NOW);
        assertTrue("recent level-1 outweighs old level-3: " + w, w > 1.0 && w < 1.6);
        assertEquals(-1, ProfileMissionModel.weightedLevel(
                Collections.<Integer>emptyList(), Collections.<Long>emptyList(), NOW), 0.001);
        ProfileMissionModel.Axis axis = new ProfileMissionModel.Axis(
                "Decision-making", 2.0, 4, 2, NOW - 40 * DAY, true, 0.75f, "");
        String line = ProfileMissionModel.uncertaintyLine(axis, NOW);
        assertTrue(line.contains("n=4") && line.contains("spread 2") && line.contains("stale"));
        assertFalse(line.contains("%"));
        assertTrue(ProfileMissionModel.freshnessFor(NOW - 90 * DAY, NOW, true) < 0.4f);
        assertEquals(1f, ProfileMissionModel.freshnessFor(NOW, NOW, true), 0.001f);
    }

    @Test public void guidanceFadesAndMissionDeepLinks() {
        assertEquals(0, ProfileMissionModel.guidanceStage(0));
        assertEquals(1, ProfileMissionModel.guidanceStage(3));
        assertEquals(2, ProfileMissionModel.guidanceStage(9));
        ProfileMissionModel.Mission m = ProfileMissionModel.missionFor(
                new ProfileMissionModel.Axis("Training methodology", -1, 0, 0, 0, false, 0f, "Set objective"));
        assertEquals("create", m.page);
        assertEquals(10, m.minutes);
        assertTrue(m.task.contains("Set objective"));
    }

    @Test public void snapshotGhostOnlyFromRealStoredSnapshot() {
        SimStore store = new SimStore();
        List<ProfileMissionModel.Axis> first = Arrays.asList(
                new ProfileMissionModel.Axis("A", 1, 1, 0, NOW, false, 0.25f, ""),
                new ProfileMissionModel.Axis("B", -1, 0, 0, 0, false, 0f, ""),
                new ProfileMissionModel.Axis("C", 2, 2, 0, NOW, false, 0.5f, ""));
        assertTrue(ProfileMissionModel.recordSnapshotAndGhost(store, first, NOW).isEmpty());
        List<ProfileMissionModel.Axis> moved = Arrays.asList(
                new ProfileMissionModel.Axis("A", 2, 2, 0, NOW, false, 0.25f, ""),
                first.get(1), first.get(2));
        List<Float> ghost = ProfileMissionModel.recordSnapshotAndGhost(store, moved, NOW + DAY);
        assertEquals(3, ghost.size());
        assertEquals(1f / 3f, ghost.get(0), 0.001f);
    }

    @Test public void missionCompletionIsCompletenessAndWeeklyFocusWritten() {
        SimStore store = new SimStore();
        ProfileMissionModel.Mission m = ProfileMissionModel.missionFor(
                new ProfileMissionModel.Axis("Decision-making", -1, 0, 0, 0, false, 0f, ""));
        ProfileMissionModel.setWeeklyFocus(store, m, NOW);
        assertTrue(store.get(ProfileMissionModel.WEEKLY_FOCUS_KEY, "").contains("analyse"));
        assertEquals(1, ProfileMissionModel.recordMissionCompletion(store, m, NOW));
        assertEquals(1, ProfileMissionModel.missionCompletions(store, "Decision-making"));
        assertTrue(store.get(ProfileMissionModel.MISSION_EVIDENCE_KEY, "").contains("\"judged\":false"));
    }

    private static SimStore skillStore(int level) throws Exception {
        SimStore store = new SimStore();
        JSONObject skills = new JSONObject();
        JSONObject skill = new JSONObject().put("name", "Pressing").put("relatedLessons", new JSONArray());
        JSONObject axes = new JSONObject();
        for (String axisId : new String[]{SkillEvidenceStore.CUE_READING, SkillEvidenceStore.CAUSAL_REASONING}) {
            JSONArray evidence = new JSONArray();
            for (int i = 0; i < 2; i++) {
                evidence.put(new JSONObject().put("id", axisId + i).put("judged", true)
                        .put("level", level).put("at", NOW - i * DAY)
                        .put("transferPass", i == 0).put("sourceLinks", new JSONArray()));
            }
            axes.put(axisId, new JSONObject().put("evidence", evidence));
        }
        skill.put("axes", axes);
        skills.put("pressing", skill);
        store.put(SkillEvidenceStore.KEY,
                new JSONObject().put("schemaVersion", 1).put("skills", skills).toString());
        return store;
    }

    @Test public void qualifyingRequiresWeightedLevelAtLeastTwo() throws Exception {
        assertFalse("two level-1 records per axis must not qualify",
                SkillEvidenceStore.gateReady(skillStore(1), "pressing", NOW));
        assertTrue(SkillEvidenceStore.gateReady(skillStore(2), "pressing", NOW));
    }

    @Test public void ladderShowsDoneMissingAndNextTask() {
        SimStore store = new SimStore();
        List<SkillGate.LadderRow> rows = SkillGate.ladder(store, "l1", 0.9,
                false, false, false, Collections.<String>emptyList(), NOW);
        assertEquals(3, rows.size());
        assertTrue(rows.get(0).done);
        assertFalse(rows.get(1).done);
        assertTrue(rows.get(1).line().contains("completeness, not quality"));
        assertFalse(rows.get(1).nextTask.isEmpty());
        assertFalse(rows.get(2).done);
    }
}
