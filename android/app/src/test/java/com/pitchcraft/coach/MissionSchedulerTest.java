package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** MissionScheduler (W6): rotation, spacing, tier budgeting, honest stage
    labels, absent/corrupt-surface degradation, completion write-back, and
    the planner contract (exact-prior fallback + due-recall protection).
    Uses org.json, so it runs under the Robolectric runner. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MissionSchedulerTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final long NOW = 1_700_000_000_000L;
    private static final long DAY = 86400000L;

    private static MissionScheduler.Probe only(final MissionScheduler.Type... types) {
        final Set<MissionScheduler.Type> set = new HashSet<>(Arrays.asList(types));
        return new MissionScheduler.Probe() {
            @Override public boolean available(MissionScheduler.Type type) {
                return set.contains(type);
            }
        };
    }

    private static MissionScheduler.Probe none() {
        return new MissionScheduler.Probe() {
            @Override public boolean available(MissionScheduler.Type type) { return false; }
        };
    }

    private static MissionScheduler.Probe all() {
        return new MissionScheduler.Probe() {
            @Override public boolean available(MissionScheduler.Type type) { return true; }
        };
    }

    @Test
    public void absentSurfacesOfferNothing() {
        MapStore store = new MapStore();
        assertNull(MissionScheduler.select(store, Arrays.asList("Pressing"), 25, NOW, none()));
        assertEquals(0, MissionScheduler.reconcile(store, NOW, none()));
        assertTrue(store.map.isEmpty()); // exact-prior: nothing written
    }

    @Test
    public void firstMissionIsGuidedAndNamesWeakestTheme() {
        MapStore store = new MapStore();
        MissionScheduler.Mission m = MissionScheduler.select(store,
                Arrays.asList("Pressing"), 25, NOW, only(MissionScheduler.Type.GUIDED_MATCH));
        assertNotNull(m);
        assertEquals("guidedmatch", m.route);
        assertTrue(m.stageLine, m.stageLine.startsWith("Guided — first pressing match analysis"));
        assertTrue(m.whyLine, m.whyLine.contains("Weakest theme: Pressing"));
        assertEquals(0, m.evidenceN);
    }

    @Test
    public void weakestThemeBeatsRotation() {
        MapStore store = new MapStore();
        // Masterclass has a set-pieces module; coding desk follows weakest.
        MissionScheduler.Mission m = MissionScheduler.select(store,
                Arrays.asList("Set pieces", "Pressing"), 35, NOW,
                only(MissionScheduler.Type.MASTERCLASS, MissionScheduler.Type.PRO_TAGGING));
        assertNotNull(m);
        assertEquals("Set pieces", m.theme);
    }

    @Test
    public void tierAwareMinutesAreDecidePhaseSlices() {
        MapStore store = new MapStore();
        MissionScheduler.Probe probe = only(MissionScheduler.Type.GUIDED_MATCH);
        MissionScheduler.Mission short15 = MissionScheduler.select(store,
                Collections.<String>emptyList(), 15, NOW, probe);
        MissionScheduler.Mission standard25 = MissionScheduler.select(store,
                Collections.<String>emptyList(), 25, NOW, probe);
        MissionScheduler.Mission deep35 = MissionScheduler.select(store,
                Collections.<String>emptyList(), 35, NOW, probe);
        assertEquals(4, short15.minutes, 0.001);
        assertEquals(7, standard25.minutes, 0.001);
        assertEquals(10, deep35.minutes, 0.001);
        assertTrue(short15.partial && standard25.partial && deep35.partial);
    }

    @Test
    public void spacingSkipsSameTypeUnlessFollowUpDue() throws Exception {
        MapStore store = new MapStore();
        MissionScheduler.Probe probe = only(MissionScheduler.Type.GUIDED_MATCH);
        MissionScheduler.Mission first = MissionScheduler.select(store,
                Arrays.asList("Pressing"), 25, NOW, probe);
        assertNotNull(first);
        assertTrue(MissionScheduler.recordAssigned(store, first, NOW));
        // Same day re-plan (Home re-render) still offers today's mission.
        assertNotNull(MissionScheduler.select(store, Arrays.asList("Pressing"),
                25, NOW + 3600000L, probe));
        // Next day: spaced out, nothing offered (no guilt, just absent).
        assertNull(MissionScheduler.select(store, Arrays.asList("Pressing"),
                25, NOW + DAY, probe));
        // After the spacing window it returns.
        assertNotNull(MissionScheduler.select(store, Arrays.asList("Pressing"),
                25, NOW + 3 * DAY, probe));
        // A due tested-next-time follow-up overrides spacing.
        assertTrue(MissionScheduler.recordCompletion(store,
                MissionScheduler.Type.GUIDED_MATCH, 1, "re-check pressing", NOW - 3 * DAY));
        MissionScheduler.Mission due = MissionScheduler.select(store,
                Arrays.asList("Pressing"), 25, NOW, probe);
        assertNotNull(due);
        assertTrue(due.followUpDue);
        assertTrue(due.whyLine, due.whyLine.contains("Tested next time"));
    }

    @Test
    public void stageLabelReadsOwnEvidenceWithN() throws Exception {
        MapStore store = new MapStore();
        JSONArray attempts = new JSONArray();
        for (int i = 0; i < 5; i++) {
            attempts.put(new JSONObject().put("correct", i < 3).put("at", NOW - 10 * DAY));
        }
        store.put("freezeframe.mission.v1",
                new JSONObject().put("attempts", attempts).toString());
        MissionScheduler.Mission m = MissionScheduler.select(store,
                Arrays.asList("Final third"), 25, NOW, only(MissionScheduler.Type.MATCH_LAB));
        assertNotNull(m);
        assertEquals(5, m.evidenceN);
        assertTrue(m.stageLine, m.stageLine.startsWith("Solo — evidence n=5"));
    }

    @Test
    public void corruptSurfaceStoreIsNotOfferedAndNeverOverwritten() {
        MapStore store = new MapStore();
        store.put("pro.tagging.v1", "{not json");
        assertNull(MissionScheduler.select(store, Arrays.asList("Pressing"), 25, NOW,
                only(MissionScheduler.Type.PRO_TAGGING)));
        assertEquals("{not json", store.get("pro.tagging.v1", ""));
        // Other types still work beside the corrupt one.
        assertNotNull(MissionScheduler.select(store, Arrays.asList("Pressing"), 25, NOW, all()));
    }

    @Test
    public void jsonNullFieldsDoNotBecomeLiteralNull() throws Exception {
        MapStore store = new MapStore();
        JSONObject session = new JSONObject()
                .put("focus", JSONObject.NULL).put("state", "COMPLETE")
                .put("completedAtMs", NOW - 10 * DAY).put("followUp", JSONObject.NULL);
        store.put("guided.match.analysis.v1", new JSONObject()
                .put("sessions", new JSONArray().put(session)).toString());
        MissionScheduler.Evidence ev = MissionScheduler.evidence(store,
                MissionScheduler.Type.GUIDED_MATCH, Arrays.asList("Pressing"));
        assertTrue(ev.readable);
        assertEquals("", ev.followUpText);
        assertFalse(ev.focusLabel.contains("null"));
    }


    // ------------------------------------------------ planner contract

    private static JSONArray tracks() throws Exception {
        JSONArray tracks = new JSONArray();
        JSONObject pressing = new JSONObject().put("num", 1).put("name", "Pressing");
        JSONArray lessons = new JSONArray();
        for (String id : new String[]{"l1", "l2", "l3", "l4"}) {
            lessons.put(new JSONObject().put("id", id).put("name", "Lesson " + id)
                    .put("quiz", new JSONArray().put(new JSONObject())));
        }
        pressing.put("lessons", lessons);
        tracks.put(pressing);
        return tracks;
    }

    private static JSONObject lessons() throws Exception {
        JSONObject out = new JSONObject();
        for (String id : new String[]{"l1", "l2", "l3", "l4"}) {
            out.put(id, new JSONObject().put("id", id).put("name", "Lesson " + id));
        }
        return out;
    }

    private static String planShape(DailySessionPlanner.Plan plan) {
        StringBuilder sb = new StringBuilder();
        for (DailySession.Item item : plan.items) {
            sb.append(item.kind).append(':').append(item.lessonId)
                    .append(':').append(item.scenarioId).append(':')
                    .append(item.estMinutes).append(';');
        }
        return sb.toString();
    }

    @Test
    public void exactPriorFallbackWhenNoMission() throws Exception {
        MapStore store = new MapStore();
        store.putInt(DailySession.KEY_BUDGET, 25);
        store.put("review.due.l2", String.valueOf(NOW - 5 * DAY));
        DailySessionPlanner.Plan prior = DailySessionPlanner.plan(store, tracks(), lessons(),
                new JSONArray(), NOW, null,
                new DailySessionPlanner.Inputs().weakThemes(Arrays.asList("Pressing")));
        // Absent surfaces select null; the plan must be identical.
        MissionScheduler.Mission none = MissionScheduler.select(store,
                Arrays.asList("Pressing"), 25, NOW, none());
        assertNull(none);
        DailySessionPlanner.Plan withNull = DailySessionPlanner.plan(store, tracks(), lessons(),
                new JSONArray(), NOW, null,
                new DailySessionPlanner.Inputs().weakThemes(Arrays.asList("Pressing"))
                        .mission(none));
        assertEquals(planShape(prior), planShape(withNull));
        assertEquals(prior.whyLines, withNull.whyLines);
    }

    @Test
    public void missionEntersPlanInDecidePhase() throws Exception {
        MapStore store = new MapStore();
        store.putInt(DailySession.KEY_BUDGET, 25);
        MissionScheduler.Mission mission = MissionScheduler.select(store,
                Arrays.asList("Pressing"), 25, NOW, only(MissionScheduler.Type.GUIDED_MATCH));
        DailySessionPlanner.Plan plan = DailySessionPlanner.plan(store, tracks(), lessons(),
                new JSONArray(), NOW, null,
                new DailySessionPlanner.Inputs().weakThemes(Arrays.asList("Pressing"))
                        .mission(mission));
        int missions = 0;
        for (DailySession.Item item : plan.items) {
            if (DailySession.KIND_MISSION.equals(item.kind)) {
                missions++;
                assertEquals("guidedmatch", item.missionRoute);
                assertTrue(item.missionStageLine.contains("Guided"));
            }
        }
        assertEquals(1, missions);
        assertTrue(plan.totalMinutes() <= 25 + 6); // budget + progression stretch at most
        assertTrue(plan.summaryLine().contains("1 mission"));
    }

    @Test
    public void missionNeverDisplacesDueRecall() throws Exception {
        MapStore store = new MapStore();
        store.putInt(DailySession.KEY_BUDGET, 15);
        // Every lesson due and overdue: review phase is full of due recall.
        for (String id : new String[]{"l1", "l2", "l3", "l4"}) {
            store.put("review.due." + id, String.valueOf(NOW - 9 * DAY));
        }
        MissionScheduler.Mission mission = MissionScheduler.select(store,
                Arrays.asList("Pressing"), 15, NOW, only(MissionScheduler.Type.GUIDED_MATCH));
        DailySessionPlanner.Plan withMission = DailySessionPlanner.plan(store, tracks(),
                lessons(), new JSONArray(), NOW, null,
                new DailySessionPlanner.Inputs().weakThemes(Arrays.asList("Pressing"))
                        .mission(mission));
        DailySessionPlanner.Plan prior = DailySessionPlanner.plan(store, tracks(), lessons(),
                new JSONArray(), NOW, null,
                new DailySessionPlanner.Inputs().weakThemes(Arrays.asList("Pressing")));
        int dueWith = 0;
        int duePrior = 0;
        for (DailySession.Item item : withMission.items) {
            if (DailySession.KIND_DUE.equals(item.kind)) dueWith++;
        }
        for (DailySession.Item item : prior.items) {
            if (DailySession.KIND_DUE.equals(item.kind)) duePrior++;
        }
        assertTrue("due recall displaced: " + dueWith + " < " + duePrior, dueWith >= duePrior);
        assertTrue(duePrior > 0);
    }
}
