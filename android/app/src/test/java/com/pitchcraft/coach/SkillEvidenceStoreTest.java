package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SkillEvidenceStoreTest {
    private static final long NOW = 1_700_000_000_000L;
    private static final long DAY = 86_400_000L;

    private static final class MemoryStore implements KeyValueStore {
        final Map<String, String> values = new HashMap<>();
        @Override public String get(String key, String fallback) { return values.containsKey(key) ? values.get(key) : fallback; }
        @Override public void put(String key, String value) { values.put(key, value); }
    }

    private static JSONArray scenarios(boolean grounded) throws Exception {
        JSONObject source = new JSONObject().put("id", "l1-2-pressing-trigger").put("ref", "Seeger, section 1.5")
                .put("backs", "The full-back pass can trigger a coordinated press.");
        JSONObject scenario = new JSONObject().put("id", "press-trigger").put("title", "Press trigger")
                .put("theme", "Pressing").put("principle", "pressing-triggers").put("grounded", grounded)
                .put("sources", new JSONArray().put(source));
        return new JSONArray().put(scenario);
    }

    /** Two distinct scenario sources for the same skill: genuine source diversity for display. */
    private static JSONArray scenariosTwoSources(boolean grounded) throws Exception {
        JSONObject source = new JSONObject().put("id", "l1-2-pressing-trigger").put("ref", "Seeger, section 1.5")
                .put("backs", "The full-back pass can trigger a coordinated press.");
        JSONObject press = new JSONObject().put("id", "press-trigger").put("title", "Press trigger")
                .put("theme", "Pressing").put("principle", "pressing-triggers").put("grounded", grounded)
                .put("sources", new JSONArray().put(source));
        JSONObject hold = new JSONObject().put("id", "hold-shape").put("title", "Hold shape")
                .put("theme", "Pressing").put("principle", "pressing-triggers").put("grounded", grounded)
                .put("sources", new JSONArray().put(source));
        return new JSONArray().put(press).put(hold);
    }

    private static JSONObject decision(String id, long at, boolean first, String verdict,
                                        String cueReading, int reasoningScore, String reasoning) throws Exception {
        JSONObject checks = new JSONObject().put("cue", true).put("cost", true)
                .put("change", reasoningScore >= 3).put("opponent", reasoningScore >= 4);
        return new JSONObject().put("id", id).put("scenarioId", "press-trigger").put("first", first)
                .put("at", at).put("verdict", verdict).put("cueReading", cueReading)
                .put("reasoningScore", reasoningScore).put("reasoningChecks", checks)
                .put("reasoning", reasoning);
    }

    /** Same decision shape on a named scenario, so fixtures can use two distinct sources. */
    private static JSONObject decisionOn(String scenarioId, String id, long at, boolean first, String verdict,
                                          String cueReading, int reasoningScore, String reasoning) throws Exception {
        JSONObject checks = new JSONObject().put("cue", true).put("cost", true)
                .put("change", reasoningScore >= 3).put("opponent", reasoningScore >= 4);
        return new JSONObject().put("id", id).put("scenarioId", scenarioId).put("first", first)
                .put("at", at).put("verdict", verdict).put("cueReading", cueReading)
                .put("reasoningScore", reasoningScore).put("reasoningChecks", checks)
                .put("reasoning", reasoning);
    }

    private static void storeDecisions(MemoryStore store, JSONArray attempts) throws Exception {
        store.put(DecisionEngine.KEY, new JSONObject().put("attempts", attempts).toString());
    }

    private static void storeTransfer(MemoryStore store, boolean passed, long at) throws Exception {
        JSONObject attempt = new JSONObject().put("itemId", "transfer-press-1")
                .put("principle", "pressing-triggers").put("first", true).put("at", at)
                .put("passed", passed).put("verdict", passed ? "strong" : "defensible")
                .put("cue", true).put("cost", true).put("change", passed).put("response", passed);
        store.put(SkillEvidenceStore.TRANSFER_KEY,
                new JSONObject().put("attempts", new JSONArray().put(attempt)).toString());
    }

    private static SkillEvidenceStore.Profile profile(MemoryStore store, boolean grounded, long now) throws Exception {
        List<String> lessons = Arrays.asList("l1-2");
        List<SkillEvidenceStore.Profile> profiles = SkillEvidenceStore.profiles(scenarios(grounded), store, now, lessons);
        assertEquals(1, profiles.size());
        return profiles.get(0);
    }

    @Test public void axesKeepSampleSizesAndTraceableSourcesAndOnlyFirstDecisionCountsForQuality() throws Exception {
        MemoryStore store = new MemoryStore();
        storeDecisions(store, new JSONArray()
                .put(decision("dt-1", NOW - DAY, true, "strong", "complete", 4, "Press together because the pass is forced."))
                .put(decision("dt-2", NOW, false, "risky", "partial", 2, "The back pass matters because pressure can close.")));

        SkillEvidenceStore.Profile p = profile(store, false, NOW);

        assertEquals(5, p.axes.size());
        assertEquals(2, p.axis(SkillEvidenceStore.CUE_READING).n);
        assertEquals(2, p.axis(SkillEvidenceStore.CAUSAL_REASONING).n);
        assertEquals(0, p.axis(SkillEvidenceStore.DATA_CHECK).n);
        assertEquals("first-attempt decision quality has one sample", 1, p.axis(SkillEvidenceStore.DECISION_QUALITY).n);
        assertEquals(2, p.axis(SkillEvidenceStore.JUSTIFICATION).n);
        assertTrue(p.axis(SkillEvidenceStore.CUE_READING).latestSource.contains("Seeger"));
        assertTrue(p.axis(SkillEvidenceStore.CUE_READING).latestReference.contains("full-back"));
        assertTrue(p.axis(SkillEvidenceStore.CUE_READING).sourceIds.contains("dt-2"));
        assertFalse(p.demonstrated);
        assertEquals(Arrays.asList("pressing-triggers"),
                SkillEvidenceStore.skillIdsForLesson(scenarios(false), "l1-2", Arrays.asList("l1-2")));

        JSONObject root = new JSONObject(store.get(SkillEvidenceStore.KEY, "{}"));
        JSONObject skill = root.getJSONObject("skills").getJSONObject("pressing-triggers");
        assertEquals("l1-2", skill.getJSONArray("relatedLessons").getString(0));
        JSONObject cue = skill.getJSONObject("axes").getJSONObject(SkillEvidenceStore.CUE_READING);
        JSONObject source = cue.getJSONArray("evidence").getJSONObject(0).getJSONArray("sourceLinks").getJSONObject(1);
        assertEquals("l1-2-pressing-trigger", source.getString("id"));
        assertTrue(source.getString("label").contains("Seeger"));

        SkillEvidenceStore.Profile grounded = profile(store, true, NOW);
        assertEquals("data-check evidence is recorded only for explicitly grounded scenarios", 2,
                grounded.axis(SkillEvidenceStore.DATA_CHECK).n);
    }

    @Test public void demonstrationNeedsTwoAxesWithTwoJudgmentsAndATransferPass() throws Exception {
        MemoryStore store = new MemoryStore();
        storeDecisions(store, new JSONArray()
                .put(decision("dt-1", NOW - 2 * DAY, true, "strong", "complete", 4, "Press together because the pass is forced."))
                .put(decision("dt-2", NOW - DAY, false, "defensible", "partial", 3, "Hold shape because the near option is covered.")));
        storeTransfer(store, true, NOW);

        SkillEvidenceStore.Profile p = profile(store, false, NOW);

        assertTrue(p.demonstrated);
        assertTrue(p.gateReady);
        assertTrue(SkillEvidenceStore.gateReady(store, "pressing-triggers", NOW));
        // Sync is idempotent and preserves source history.
        String firstSave = store.get(SkillEvidenceStore.KEY, "");
        SkillEvidenceStore.sync(scenarios(false), store, Arrays.asList("l1-2"));
        assertEquals(firstSave, store.get(SkillEvidenceStore.KEY, ""));
    }

    @Test public void oldOrFailedRetrievalEvidenceIsFlaggedWithoutDeletingHistory() throws Exception {
        MemoryStore oldStore = new MemoryStore();
        storeDecisions(oldStore, new JSONArray()
                .put(decision("dt-1", NOW - 32 * DAY, true, "strong", "complete", 4, "Press together because the pass is forced."))
                .put(decision("dt-2", NOW - 31 * DAY, false, "defensible", "partial", 3, "Hold shape because the near option is covered.")));
        storeTransfer(oldStore, true, NOW - 31 * DAY);
        SkillEvidenceStore.Profile old = profile(oldStore, false, NOW);
        assertTrue(old.demonstrated);
        assertTrue(old.stale);
        assertTrue(old.axis(SkillEvidenceStore.CUE_READING).displayLine().contains("stale — re-check"));
        assertFalse(old.gateReady);

        MemoryStore failedStore = new MemoryStore();
        storeDecisions(failedStore, new JSONArray()
                .put(decision("dt-1", NOW - 2 * DAY, true, "strong", "complete", 4, "Press together because the pass is forced."))
                .put(decision("dt-2", NOW - DAY, false, "defensible", "partial", 3, "Hold shape because the near option is covered.")));
        storeTransfer(failedStore, true, NOW - DAY);
        SkillEvidenceStore.sync(scenarios(false), failedStore, Arrays.asList("l1-2"));
        JSONArray retrieval = new JSONArray().put(new JSONObject().put("lessonId", "l1-2").put("correct", false).put("at", NOW));
        failedStore.put(LearnRetrieval.LOG_KEY, retrieval.toString());
        String historyBefore = failedStore.get(SkillEvidenceStore.KEY, "");
        SkillEvidenceStore.Profile failed = profile(failedStore, false, NOW);
        assertTrue(failed.stale);
        assertFalse(failed.gateReady);
        JSONObject root = new JSONObject(failedStore.get(SkillEvidenceStore.KEY, "{}"));
        JSONArray records = root.getJSONObject("skills").getJSONObject("pressing-triggers")
                .getJSONObject("axes").getJSONObject(SkillEvidenceStore.CUE_READING).getJSONArray("evidence");
        assertTrue("source evidence remains stored", records.length() >= 3);
        assertEquals("profile reading does not rewrite the history", historyBefore,
                failedStore.get(SkillEvidenceStore.KEY, ""));

        MemoryStore corruptStore = new MemoryStore();
        storeDecisions(corruptStore, new JSONArray()
                .put(decision("dt-1", NOW - 2 * DAY, true, "strong", "complete", 4, "Press together because the pass is forced."))
                .put(decision("dt-2", NOW - DAY, false, "defensible", "partial", 3, "Hold shape because the near option is covered.")));
        storeTransfer(corruptStore, true, NOW - DAY);
        SkillEvidenceStore.sync(scenarios(false), corruptStore, Arrays.asList("l1-2"));
        corruptStore.put(LearnRetrieval.LOG_KEY, "{malformed");
        SkillEvidenceStore.Profile corrupt = profile(corruptStore, false, NOW);
        assertTrue("unreadable retrieval history must not make evidence look current", corrupt.stale);
        assertFalse(corrupt.gateReady);
    }

    @Test public void noEvidenceShowsAllFiveAxesAsEmpty() throws Exception {
        MemoryStore store = new MemoryStore();
        SkillEvidenceStore.Profile p = profile(store, false, NOW);
        for (SkillEvidenceStore.AxisProfile axis : p.axes) {
            assertEquals(0, axis.n);
            assertEquals("No evidence yet", axis.levelLabel());
            assertFalse(axis.stale);
        }
        assertFalse(p.demonstrated);
        assertFalse(p.gateReady);
    }

    @Test public void malformedAxisDataIsNotOverwritten() throws Exception {
        MemoryStore store = new MemoryStore();
        store.put(SkillEvidenceStore.KEY,
                "{\"schemaVersion\":1,\"skills\":{\"pressing-triggers\":{\"axes\":\"keep-me\"}}}");
        String before = store.get(SkillEvidenceStore.KEY, "");

        SkillEvidenceStore.sync(scenarios(false), store, Arrays.asList("l1-2"));

        assertEquals(before, store.get(SkillEvidenceStore.KEY, ""));
        assertEquals("keep-me", new JSONObject(store.get(SkillEvidenceStore.KEY, "{}"))
                .getJSONObject("skills").getJSONObject("pressing-triggers").getString("axes"));
    }

    @Test public void competencyModelExposesAxisLevelsCountsDatesAndSources() throws Exception {
        MemoryStore store = new MemoryStore();
        storeDecisions(store, new JSONArray()
                .put(decision("dt-1", NOW - DAY, true, "strong", "complete", 4, "Press together because the pass is forced."))
                .put(decisionOn("hold-shape", "dt-2", NOW, true, "", "partial", 3, "Hold shape because the near option is covered.")));
        JSONArray scenarios = scenariosTwoSources(false);
        DashboardCompetencyModel.Model model = DashboardCompetencyModel.build(scenarios,
                new ProfileEvidence.Summary(), store, NOW, Arrays.asList("l1-2"));
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        View view = DashboardCompetencyModel.view(activity, model);

        assertEquals(1, model.skillProfiles.size());
        assertTrue(view.getContentDescription().toString().contains("Pressing"));
        String description = view.getContentDescription().toString();
        assertTrue(description, description.contains("Cue reading · Strong "));
        assertTrue(description, description.contains("Data check · No evidence yet"));
        assertTrue(description, description.contains("Decision quality · first attempt · Strong 20/20 · range "));
        assertTrue("source references remain accessible", view.getContentDescription().toString().contains("Seeger, section 1.5"));
    }

    private static SkillEvidenceStore.AxisProfile axis(int n, int effectiveN,
            int distinctSources, int spread, double weightedLevel) {
        SkillEvidenceStore.AxisProfile a =
                new SkillEvidenceStore.AxisProfile(SkillEvidenceStore.CUE_READING, "Cue reading");
        a.n = n;
        a.effectiveN = effectiveN;
        a.distinctSources = distinctSources;
        a.spread = spread;
        a.weightedLevel = weightedLevel;
        return a;
    }

    @Test public void conflictingPairDoesNotQualifyButConsistentRecoveryDoes() {
        // Before: levels 1+3 same day (weighted 2.0, n=2) qualified.
        assertFalse(axis(2, 2, 2, 2, 2.0).qualifying());
        assertFalse(axis(3, 3, 2, 2, 2.33).qualifying());
        // Later consistent evidence recovers it: n>=4 and weighted>=2.25.
        assertTrue(axis(4, 4, 2, 2, 2.5).qualifying());
        assertFalse(axis(4, 4, 2, 2, 2.0).qualifying());
        // No maximal conflict: unchanged rule.
        assertTrue(axis(2, 2, 2, 1, 2.0).qualifying());
    }

    @Test public void singleSourceRepeatsNeverQualify() {
        // Before: five strong repeats of one scenario qualified at 20/20 ± 3.
        assertFalse(axis(5, 2, 1, 0, 3.0).qualifying());
        assertTrue(axis(5, 4, 2, 0, 3.0).qualifying());
        assertEquals("decision|press-trigger",
                SkillEvidenceStore.sourceKey("decision|press-trigger|dt-1|cueReading"));
        assertEquals("transfer|transfer-press-1",
                SkillEvidenceStore.sourceKey("transfer|transfer-press-1|cueReading"));
    }
}
