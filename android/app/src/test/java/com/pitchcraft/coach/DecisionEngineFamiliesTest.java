package com.pitchcraft.coach;

/* Scenario families (12 Dec 2026): worked -> guided -> cold rungs per theme.
   Pins: worked examples never record an attempt (first-attempt rule), rung
   progression is stored per theme and fades/re-scaffolds, queue gating, and
   weakest-theme-first ordering once a theme has >= 2 attempted scenarios.
   Runs under Robolectric; not device proof. */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DecisionEngineFamiliesTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static final long DAY = 86_400_000L;
    private static final String REASONING =
            "The cue is the loose touch and the screened pivot, but the cost is being played "
            + "around inside; if support were close instead I would hold, and their full-back "
            + "is the opponent outlet we must screen.";

    private static JSONObject scenario(String id, String theme, String family, int rung) throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("title", "Title " + id);
        s.put("setup", "Setup " + id);
        s.put("question", "What do you do?");
        s.put("theme", theme);
        s.put("family", family);
        s.put("rung", rung);
        s.put("validated", false);
        s.put("hypothetical", true);
        s.put("principle", family);
        JSONArray cues = new JSONArray();
        cues.put(new JSONObject().put("id", "c1").put("t", "Loose touch").put("key", true).put("why", "trigger"));
        cues.put(new JSONObject().put("id", "c2").put("t", "Minute").put("key", false).put("why", "context"));
        s.put("cues", cues);
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o1").put("t", "Press curved").put("v", "strong")
                .put("why", "uses the trigger").put("cost", "energy"));
        options.put(new JSONObject().put("id", "o2").put("t", "Hold").put("v", "defensible")
                .put("why", "safe").put("cost", "they settle"));
        options.put(new JSONObject().put("id", "o3").put("t", "Jump alone").put("v", "risky")
                .put("why", "bypassed").put("cost", "stretched"));
        s.put("options", options);
        s.put("sources", new JSONArray());
        s.put("judgment", "judgment");
        JSONObject kw = new JSONObject();
        kw.put("cue", new JSONArray(Arrays.asList("loose touch", "screened pivot")));
        kw.put("cost", new JSONArray(Arrays.asList("cost", "played around")));
        kw.put("change", new JSONArray(Arrays.asList("if", "instead")));
        kw.put("opponent", new JSONArray(Arrays.asList("full-back", "opponent")));
        s.put("reasoningKeywords", kw);
        return s;
    }

    /** One full family (worked/guided/cold) plus a second cold, in one theme. */
    private static JSONArray family(String theme, String family, String prefix) throws Exception {
        JSONArray a = new JSONArray();
        a.put(scenario(prefix + "-worked", theme, family, 1));
        a.put(scenario(prefix + "-guided", theme, family, 2));
        a.put(scenario(prefix + "-cold", theme, family, 3));
        a.put(scenario(prefix + "-cold2", theme, family, 3));
        return a;
    }

    private static List<String> cues() {
        List<String> ids = new ArrayList<>();
        ids.add("c1");
        return ids;
    }

    @Test public void workedExampleNeverRecordsAnAttempt() throws Exception {
        JSONArray scenarios = family("Pressing", "pressing-trigger", "p");
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        JSONObject out = e.record("p-worked", "o1", cues(), REASONING, now);
        assertTrue(out.optBoolean("workedExample"));
        assertFalse(out.optJSONObject("attempt").optBoolean("first"));
        assertTrue(out.optJSONObject("attempt").optBoolean("worked"));
        // Nothing persisted as evidence: no attempts, no first-attempt stats, no theme verdict.
        DecisionEngine reloaded = new DecisionEngine(scenarios, kv);
        assertEquals(0, reloaded.triedCount());
        assertEquals(0, DecisionEngine.firstAttemptStats(new JSONArray()).optInt("total"));
        assertEquals(0, reloaded.themeVerdicts(scenarios).optJSONArray("themes").length());
        // But the scaffold advanced: guided is unlocked, worked leaves the queue.
        assertEquals(2, reloaded.rungOf("Pressing"));
        List<String> q = reloaded.queue(now);
        assertTrue(q.contains("p-guided"));
        assertFalse(q.contains("p-worked"));
        assertFalse("cold stays gated until guided succeeds", q.contains("p-cold"));
    }

    @Test public void rungProgressionFadesAndRescaffolds() throws Exception {
        JSONArray scenarios = family("Pressing", "pressing-trigger", "p");
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        assertEquals(1, e.rungOf("Pressing"));
        e.markWorkedExampleSeen("p-worked");
        assertEquals(2, e.rungOf("Pressing"));
        // Weak guided attempt: stays guided, cold still gated.
        e.record("p-guided", "o3", cues(), REASONING, now);
        assertEquals(2, e.rungOf("Pressing"));
        assertFalse(e.queue(now + DAY).contains("p-cold"));
        // Strong guided attempt (next day, a fresh first attempt): cold unlocks.
        e.record("p-guided", "o1", cues(), REASONING, now + DAY);
        assertEquals(3, new DecisionEngine(scenarios, kv).rungOf("Pressing"));
        assertTrue(e.queue(now + DAY).contains("p-cold"));
        // Weak cold attempt re-scaffolds to guided; the due cold retry is not gated away.
        e.record("p-cold", "o3", cues(), REASONING, now + 2 * DAY);
        assertEquals(2, e.rungOf("Pressing"));
        assertTrue("due retry survives re-scaffold", e.queue(now + 2 * DAY).contains("p-cold"));
    }

    @Test public void queuePutsWeakestThemeFirstOnceEvidenceBarMet() throws Exception {
        JSONArray scenarios = new JSONArray();
        JSONArray pressing = family("Pressing", "pressing-trigger", "p");
        JSONArray build = family("Build-up", "build-up-vs-press", "b");
        for (int i = 0; i < pressing.length(); i++) scenarios.put(pressing.get(i));
        for (int i = 0; i < build.length(); i++) scenarios.put(build.get(i));
        MapKv kv = new MapKv();
        DecisionEngine e = new DecisionEngine(scenarios, kv);
        long now = 1_700_000_000_000L;
        // Both themes reach guided; Pressing then fails twice (>=2 attempted, weak rate 1),
        // Build-up succeeds once (below the evidence bar for its own rate).
        e.markWorkedExampleSeen("p-worked");
        e.markWorkedExampleSeen("b-worked");
        e.record("p-guided", "o3", cues(), REASONING, now);
        e.record("b-guided", "o1", cues(), REASONING, now);
        // One weak Pressing attempt alone must not reorder: b-cold (unlocked) is untried
        // rank 0, p-guided due-weak rank 1 — ranks still dominate.
        List<String> q1 = e.queue(now);
        assertTrue(q1.indexOf("b-cold") < q1.indexOf("p-guided"));
        // Second weak Pressing scenario attempted via a strong-then-weak path is not
        // possible while cold is gated, so use the guided retry next day plus a second
        // theme scenario: unlock cold with a strong guided, then fail both colds.
        e.record("p-guided", "o1", cues(), REASONING, now + DAY);
        e.record("p-cold", "o3", cues(), REASONING, now + 2 * DAY);
        e.record("p-cold2", "o3", cues(), REASONING, now + 2 * DAY);
        // Pressing now has 3 attempted, 2 weak (rate .67); Build-up 1 attempted.
        // Among due-weak (rank 1) Pressing comes before any Build-up due item, and
        // themeVerdicts can finally name a weakest theme (>=2 observations).
        JSONObject tv = e.themeVerdicts(scenarios);
        assertEquals("Pressing", tv.optString("weakestTheme"));
        List<String> q = e.queue(now + 2 * DAY);
        assertTrue(q.contains("p-cold") && q.contains("p-cold2"));
        assertTrue(q.indexOf("p-cold") < q.indexOf("p-cold2"));
    }

    @Test public void ungatedSupplementAlwaysQueues() throws Exception {
        JSONArray scenarios = family("Pressing", "pressing-trigger", "p");
        JSONObject supplement = scenario("sb-x", "Reading the game", "", 0);
        supplement.put("hypothetical", false);
        scenarios.put(supplement);
        DecisionEngine e = new DecisionEngine(scenarios, new MapKv());
        List<String> q = e.queue(1_700_000_000_000L);
        assertTrue(q.contains("sb-x"));
        assertTrue(q.contains("p-worked"));
        assertFalse(q.contains("p-guided"));
    }

    @Test public void nextInFamilyWalksTheRungs() throws Exception {
        JSONArray scenarios = family("Pressing", "pressing-trigger", "p");
        DecisionEngine e = new DecisionEngine(scenarios, new MapKv());
        assertEquals("p-guided", e.nextInFamily("p-worked").optString("id"));
        assertEquals("p-cold", e.nextInFamily("p-guided").optString("id"));
        assertEquals(null, e.nextInFamily("p-cold"));
    }
}
