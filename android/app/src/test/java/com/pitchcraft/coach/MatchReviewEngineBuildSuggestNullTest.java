package com.pitchcraft.coach;

/* MatchReviewEngine build()/suggest() null paths (4 Dec 2026 follow-up): while
   fixing Job D's K2, two more null-dereference sites were found in this file
   and left unfixed. build() dereferenced the facts object without a null
   check (f.optInt("n") on a review input with no "facts"), and suggest()
   dereferenced f.optJSONObject("zones") without one — so a facts object with
   no zones (or no us/them) NPEd on the suggestion path the New Review screen
   calls on every paint. Both now degrade the K2 way: a missing facts object
   builds on zero counts (baseline "0 logged events", empty observed) and a
   missing sub-object reads as zero counts (no suggestion from that rule),
   never a crash. Written, not run here (no Java/Android toolchain on this VM). */

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class MatchReviewEngineBuildSuggestNullTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject problem(String id) throws Exception {
        JSONObject p = new JSONObject();
        p.put("id", id);
        p.put("label", "Label " + id);
        p.put("measure", "measure text");
        JSONObject session = new JSONObject();
        session.put("title", "Session " + id);
        session.put("constraint", "Keep {reps} reps.");
        JSONArray params = new JSONArray();
        params.put(new JSONObject().put("id", "reps").put("label", "Reps").put("value", 3));
        session.put("params", params);
        JSONArray steps = new JSONArray();
        steps.put(new JSONObject().put("stage", "Opposed").put("form", "Play {reps} reps").put("mins", 15)
                .put("points", new JSONArray().put("point one")));
        session.put("steps", steps);
        p.put("session", session);
        return p;
    }

    private static JSONArray problemsWith(String id) throws Exception {
        JSONArray a = new JSONArray();
        a.put(problem(id));
        return a;
    }

    /** A valid review input with no "facts" key at all (check() passes: the
        interpretation/alternative/disprove fields are all long enough). */
    private static JSONObject buildInputNoFacts(String problemId) throws Exception {
        return new JSONObject()
                .put("problemId", problemId)
                .put("principle", "We want to press high up the pitch")
                .put("interpretation", "Turnovers happen when we press without cover")
                .put("alternative", "Maybe the opponent simply plays through us well")
                .put("disprove", "We would see turnovers fall when cover arrives");
    }

    @Test public void buildWithoutFactsKeyBuildsOnZeroCounts() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), store);
        JSONObject built = e.build(buildInputNoFacts("turnovers"), 1000L);
        assertEquals(1, e.reviews().length());
        assertNotNull("observed is stored as an empty object, not omitted-or-null",
                built.optJSONObject("observed"));
        assertEquals(0, built.optJSONObject("observed").optInt("n"));
        String baseline = built.optJSONObject("action").optJSONObject("linked").optString("baseline");
        assertTrue("baseline reads zero counts: " + baseline,
                baseline.contains("0 turnovers in 0 logged events"));
    }

    @Test public void buildWithExplicitNullFactsBuildsOnZeroCounts() throws Exception {
        MapKv store = new MapKv();
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), store);
        JSONObject in = buildInputNoFacts("turnovers").put("facts", JSONObject.NULL);
        JSONObject built = e.build(in, 1000L);
        assertEquals(1, e.reviews().length());
        assertEquals(0, built.optJSONObject("observed").optInt("n"));
        // The review built without facts still degrades downstream, not crashes.
        assertTrue(MatchReviewEngine.coachSummary(built).contains("0 events"));
    }

    @Test public void suggestWithNullFactsReturnsEmpty() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        assertTrue(e.suggest(null).isEmpty());
    }

    @Test public void suggestWithCompleteFactsSuggestsTurnovers() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        // L2 (round-4 merge resolution, 4 Dec 2026): suggest() needs us/them/zones.us
        // all present and returns empty for a partial facts object — the K2 reading
        // (a missing sub-object degrades to zero counts) was superseded, and it also
        // fired the low-block rule vacuously (0 >= 0) from missing zone data. The
        // turnover rule itself still fires on the us counts once the facts object is
        // complete; middle > attacking here so low-block stays off.
        JSONObject facts = new JSONObject()
                .put("n", 12)
                .put("us", new JSONObject().put("turnover", 3))
                .put("them", new JSONObject())
                .put("zones", new JSONObject().put("us", new JSONObject().put("attacking", 2).put("middle", 5)));
        List<String> out = e.suggest(facts);
        assertTrue("turnovers rule needs only the us counts: " + out, out.contains("turnovers"));
        assertFalse("no opponent chances, so no rest-defence: " + out, out.contains("rest-defence"));
    }

    @Test public void suggestWithZonesMissingUsReturnsEmpty() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        // L2 (round-4 merge resolution, 4 Dec 2026): a facts object whose zones has
        // no "us" suggests nothing — the K2 reading (missing zones.us degrades to
        // zero counts, so the turnover rule still fired) was superseded by main's L2
        // contract, pinned by MatchReviewEngineNullSafetyTest
        // .suggestReturnsEmptyForNullOrPartialFacts on the same input shape.
        JSONObject facts = new JSONObject()
                .put("n", 12)
                .put("us", new JSONObject().put("turnover", 3))
                .put("them", new JSONObject())
                .put("zones", new JSONObject().put("them", new JSONObject().put("defensive", 2)));
        assertTrue("zones.us missing, so suggest() returns empty", e.suggest(facts).isEmpty());
    }

    @Test public void suggestWithoutThemOrZonesReturnsEmptyWhenNoRuleFires() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        JSONObject facts = new JSONObject()
                .put("n", 12)
                .put("us", new JSONObject().put("shot", 5).put("chance", 1));
        assertTrue("5 shots + 1 chance is above the low-block ceiling, so nothing fires",
                e.suggest(facts).isEmpty());
    }

    @Test public void suggestWithEmptyFactsObjectDoesNotThrow() throws Exception {
        MatchReviewEngine e = new MatchReviewEngine(problemsWith("turnovers"), new MapKv());
        // Every sub-object missing at once: the guard must hold for all of them.
        assertNotNull(e.suggest(new JSONObject()));
    }
}
