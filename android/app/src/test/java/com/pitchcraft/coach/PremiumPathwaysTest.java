package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Wire-all W1 (24 Dec 2026): premium pathways data layer against the
 * bundled (Gradle-whitelisted) assets — counts, chain, planner readiness,
 * rubric verdicts, glossary search, EN/DE completeness. Robolectric tier;
 * no rendering, TalkBack or device claim.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PremiumPathwaysTest {

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();

        @Override public String get(String key, String fallback) {
            String value = map.get(key);
            return value == null ? fallback : value;
        }

        @Override public void put(String key, String value) {
            map.put(key, value);
        }
    }

    private static String asset(String name) throws Exception {
        try (InputStream in = RuntimeEnvironment.getApplication().getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void loadBundled() throws Exception {
        PremiumPathways.loadForTest(asset(PremiumPathways.LICENCE_ASSET),
                asset(PremiumPathways.TACTICAL_ASSET),
                asset(PremiumPathways.GLOSSARY_ASSET),
                asset(PremiumPathways.GRADED_ASSET),
                asset(PremiumPathways.LADDER_ASSET));
    }

    @After public void reset() {
        PremiumPathways.resetForTest();
    }

    @Test public void bundledAssetsValidateWithExpectedCounts() throws Exception {
        loadBundled();
        assertEquals(PremiumPathways.State.READY, PremiumPathways.state());
        assertTrue(PremiumPathways.validate().isEmpty());
        assertEquals(9, PremiumPathways.levels().length());
        assertEquals(8, PremiumPathways.rubrics().length());
        assertEquals(11, PremiumPathways.licenceArtefacts().length());
        assertEquals(12, PremiumPathways.modules().length());
        assertEquals(5, PremiumPathways.tacticalArtefacts().length());
        assertEquals(4, PremiumPathways.flows().length());
        assertEquals(8, PremiumPathways.gradedArtefacts().length());
        assertEquals(133, PremiumPathways.terms().length());
        assertEquals(20, PremiumPathways.ladderSkills().length());
        assertNotNull(PremiumPathways.specialistModule("fu-05"));
        assertNull(PremiumPathways.specialistModule("read-xg"));
    }

    @Test public void moduleChainVisitsAllTwelveAndEndsAtArtefact() throws Exception {
        loadBundled();
        List<String> chain = PremiumPathways.moduleChain();
        assertEquals(12, chain.size());
        assertEquals("tb-01", chain.get(0));
        assertEquals("tb-12", chain.get(11));
        JSONObject last = PremiumPathways.module("tb-12");
        assertNotNull(PremiumPathways.tacticalArtefact(
                last.optString("terminalArtefactId")));
        MapStore store = new MapStore();
        assertEquals("tb-01", PremiumPathways.nextModule(store).optString("id"));
        for (String id : chain) PremiumPathways.setModuleDone(store, id, true);
        assertNull(PremiumPathways.nextModule(store));
    }

    @Test public void plannerReadinessAndHoursLogPersist() throws Exception {
        loadBundled();
        MapStore store = new MapStore();
        JSONObject c = PremiumPathways.level("uefa-c");
        assertNotNull(c);
        assertFalse(PremiumPathways.isReady(store, c));
        assertEquals("uefa-c",
                PremiumPathways.nextUnreadyLevel(store).optString("id"));
        JSONArray checks = c.optJSONArray("checks");
        for (int i = 0; i < checks.length(); i++) {
            PremiumPathways.setPlannerCheck(store, "uefa-c",
                    checks.optJSONObject(i).optString("id"), true);
        }
        assertTrue(PremiumPathways.isReady(store, c));
        assertEquals(checks.length(), PremiumPathways.readiness(store, c)[0]);
        PremiumPathways.addLoggedHours(store, "uefa-c", 2.5);
        PremiumPathways.addLoggedHours(store, "uefa-c", -4);
        assertEquals(2.5, PremiumPathways.loggedHours(store, "uefa-c"), 0.001);
        PremiumPathways.setRenewalDate(store, "uefa-c", "2029-06-30");
        assertEquals("2029-06-30", PremiumPathways.renewalDate(store, "uefa-c"));
    }

    @Test public void rubricVerdictNeedsEveryCriterionProficient() throws Exception {
        loadBundled();
        MapStore store = new MapStore();
        JSONObject rubric = PremiumPathways.rubric("rubric-practical-coaching");
        assertNotNull(rubric);
        assertEquals(-1, PremiumPathways.rubricVerdict(store, rubric));
        JSONArray criteria = rubric.optJSONArray("criteria");
        for (int i = 0; i < criteria.length(); i++) {
            PremiumPathways.setRubricGrade(store, rubric.optString("id"),
                    criteria.optJSONObject(i).optString("id"), 1);
        }
        assertEquals(1, PremiumPathways.rubricVerdict(store, rubric));
        PremiumPathways.setRubricGrade(store, rubric.optString("id"),
                criteria.optJSONObject(0).optString("id"), 0);
        assertEquals(0, PremiumPathways.rubricVerdict(store, rubric));
    }

    @Test public void glossarySearchFindsGermanAndEnglish() throws Exception {
        loadBundled();
        assertEquals(133, PremiumPathways.searchTerms("").size());
        assertFalse(PremiumPathways.searchTerms("morphocycle").isEmpty());
        assertFalse(PremiumPathways.searchTerms("Morphozyklus").isEmpty());
        assertFalse(PremiumPathways.searchTerms("half-space").isEmpty());
        assertTrue(PremiumPathways.searchTerms("zzz-no-such-term").isEmpty());
        assertNotNull(PremiumPathways.term("morphozyklus"));
    }

    @Test public void everyBilingualPairIsComplete() throws Exception {
        loadBundled();
        assertBiComplete(new JSONObject(asset(PremiumPathways.LICENCE_ASSET)));
        assertBiComplete(new JSONObject(asset(PremiumPathways.TACTICAL_ASSET)));
        assertBiComplete(new JSONObject(asset(PremiumPathways.GLOSSARY_ASSET)));
        assertBiComplete(new JSONObject(asset(PremiumPathways.GRADED_ASSET)));
    }

    private static void assertBiComplete(Object value) throws Exception {
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) assertBiComplete(array.get(i));
        } else if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            if (object.has("en") || object.has("de")) {
                assertFalse(object.optString("en").isEmpty());
                assertFalse(object.optString("de").isEmpty());
                return;
            }
            JSONArray names = object.names();
            for (int i = 0; names != null && i < names.length(); i++) {
                assertBiComplete(object.get(names.optString(i)));
            }
        }
    }

    @Test public void routesHangUnderLearn() {
        for (String route : new String[]{"licencepath", "tacticalpath",
                "artefacts", "glossary"}) {
            assertEquals(route, "learn", MainNavigation.parentPage(route));
            assertEquals(route, "learn", MainNavigation.navTabForPage(route, ""));
            assertTrue(route, RouteRegistry.isRestorable(route));
            assertFalse(route, RouteRegistry.isOpenable(route));
        }
    }
}
