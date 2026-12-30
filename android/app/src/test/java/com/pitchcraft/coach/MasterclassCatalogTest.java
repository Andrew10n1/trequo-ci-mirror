package com.pitchcraft.coach;

/* Lane G3 (12 Dec 2026): specialist masterclasses. Content structure is
   validated against the bundled asset (ids unique, five-stage progression,
   one strong option per decide/commit, hypothetical labels, sourced worked
   examples with facts separated from inference); fading and evidence
   recording are exercised against a map store; rubric wiring goes through
   FeedbackRubric.record exactly as the screen does. Runs under Robolectric;
   not device proof, and no rendering is claimed. */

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
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MasterclassCatalogTest {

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

    private static MasterclassCatalog bundled() throws Exception {
        try (InputStream in = RuntimeEnvironment.getApplication().getAssets()
                .open(MasterclassCatalog.ASSET)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            return MasterclassCatalog.parse(new String(out.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    @Test public void bundledContentIsStructurallyValid() throws Exception {
        MasterclassCatalog catalog = bundled();
        assertNotNull("assets/masterclasses.json must parse", catalog);
        List<String> problems = catalog.validate();
        assertTrue("content problems: " + problems, problems.isEmpty());
        assertEquals(4, catalog.modules().length());
        assertNotNull(catalog.module("mc-pressing-systems"));
        assertNotNull(catalog.module("mc-buildup-vs-press"));
        assertNotNull(catalog.module("mc-set-pieces"));
        assertNull(catalog.module("mc-does-not-exist"));
    }

    @Test public void everyModuleRunsTheFiveStageProgression() throws Exception {
        JSONArray modules = bundled().modules();
        for (int i = 0; i < modules.length(); i++) {
            JSONObject module = modules.optJSONObject(i);
            JSONArray stages = module.optJSONArray("stages");
            assertEquals(module.optString("id"), 5, stages.length());
            for (int s = 0; s < stages.length(); s++) {
                assertEquals(MasterclassCatalog.STAGE_KINDS[s],
                        stages.optJSONObject(s).optString("kind"));
            }
            assertTrue(module.optJSONArray("workedExamples").length() >= 2);
            assertTrue(module.optJSONArray("soloTasks").length() >= 2);
        }
    }

    @Test public void workedExamplesAreSourcedAndSeparateFactFromInference() throws Exception {
        JSONArray modules = bundled().modules();
        for (int i = 0; i < modules.length(); i++) {
            JSONArray examples = modules.optJSONObject(i).optJSONArray("workedExamples");
            for (int w = 0; w < examples.length(); w++) {
                JSONObject example = examples.optJSONObject(w);
                assertTrue(example.optString("id"),
                        example.optJSONObject("match").optInt("statsBombMatchId") > 0);
                assertTrue(example.optString("source")
                        .contains("StatsBomb Public Data User Agreement"));
                assertTrue(example.optJSONArray("eventFacts").length() > 0);
                assertTrue(example.optJSONArray("inference").length() > 0);
            }
        }
    }

    @Test public void germanCopyMergesOverEnglishShapeWithFallback() throws Exception {
        MasterclassCatalog catalog = bundled();
        JSONObject module = catalog.module("mc-pressing-systems");
        JSONObject german = MasterclassCatalog.localized(module, true);
        // Same shape and ids, German learner copy, label texts on entities.
        assertEquals(module.optString("id"), german.optString("id"));
        assertFalse(german.optString("title").equals(module.optString("title")));
        assertFalse(german.has("de"));
        JSONObject stage = german.optJSONArray("stages").optJSONObject(0);
        JSONObject enStage = module.optJSONArray("stages").optJSONObject(0);
        assertEquals(enStage.optString("id"), stage.optString("id"));
        assertFalse(stage.optString("headline").equals(enStage.optString("headline")));
        assertTrue(stage.optJSONObject("visual").optString("honesty")
                .toLowerCase(java.util.Locale.ROOT).contains("hypothetisch"));
        JSONArray entities = stage.optJSONObject("visual").optJSONObject("anim")
                .optJSONArray("entities");
        JSONArray enEntities = enStage.optJSONObject("visual").optJSONObject("anim")
                .optJSONArray("entities");
        boolean labelTranslated = false;
        for (int i = 0; i < entities.length(); i++) {
            JSONObject entity = entities.optJSONObject(i);
            if ("label".equals(entity.optString("type"))
                    && !entity.optString("text")
                            .equals(enEntities.optJSONObject(i).optString("text"))) {
                labelTranslated = true;
            }
        }
        assertTrue("anim label texts must be German", labelTranslated);
        // Worked-example honesty/source survive in German; ids untouched.
        JSONObject example = german.optJSONArray("workedExamples").optJSONObject(0);
        assertTrue(example.optString("source")
                .contains("StatsBomb Public Data User Agreement"));
        assertEquals(module.optJSONArray("workedExamples").optJSONObject(0)
                        .optJSONObject("match").optInt("statsBombMatchId"),
                example.optJSONObject("match").optInt("statsBombMatchId"));
        // English route unchanged; missing de falls back, never blank.
        assertTrue(MasterclassCatalog.localized(module, false) == module);
        JSONObject bare = new JSONObject(module.toString());
        bare.remove("de");
        assertTrue(MasterclassCatalog.localized(bare, true) == bare);
        assertFalse(catalog.honesty(true).equals(catalog.honesty(false)));
        assertFalse(MasterclassCatalog.scaffoldLabel(
                        MasterclassCatalog.Scaffold.GUIDED, true)
                .equals(MasterclassCatalog.scaffoldLabel(
                        MasterclassCatalog.Scaffold.GUIDED, false)));
    }

    @Test public void malformedContentIsUnavailableNotHalfParsed() {
        assertNull(MasterclassCatalog.parse(null));
        assertNull(MasterclassCatalog.parse(""));
        assertNull(MasterclassCatalog.parse("not json"));
        assertNull(MasterclassCatalog.parse("{\"modules\":null}"));
    }

    private static FeedbackRubric.RubricResult passingResult() {
        // Scores through the real rubric: grounded observation, tied claim,
        // concrete falsification, named principle with an action.
        MapStore store = new MapStore();
        return new FeedbackRubric(store).score(
                "At minute 5 their fullback received a back pass near the touchline and our winger pressed the pass.",
                "This suggests the touchline trap worked because the receiver had no inside pass.",
                "This would be wrong if we count the next 6 build-ups and the fullback escapes inside in 4 of them.",
                "Our principle is to press the trap side; we intend to curve the run and screen the return pass.");
    }

    @Test public void fadingIsPerModuleAndNeedsDistinctPassedTasks() {
        MapStore store = new MapStore();
        FeedbackRubric.RubricResult result = passingResult();
        assertTrue("fixture answer must pass the rubric bar", result.passed());
        assertEquals(MasterclassCatalog.Scaffold.GUIDED,
                MasterclassCatalog.scaffoldFor(store, "mc-pressing-systems"));

        assertTrue(MasterclassCatalog.recordEvidence(store, "a1", "mc-pressing-systems",
                "mc-press-solo1", MasterclassCatalog.Scaffold.GUIDED, result, 1000L));
        // Same attempt again: idempotent, no duplicate evidence.
        assertFalse(MasterclassCatalog.recordEvidence(store, "a1", "mc-pressing-systems",
                "mc-press-solo1", MasterclassCatalog.Scaffold.GUIDED, result, 1000L));
        // Same task passed again does not advance fading (distinct tasks count).
        assertTrue(MasterclassCatalog.recordEvidence(store, "a2", "mc-pressing-systems",
                "mc-press-solo1", MasterclassCatalog.Scaffold.GUIDED, result, 2000L));
        assertEquals(1, MasterclassCatalog.passedSoloTasks(store, "mc-pressing-systems"));
        assertEquals(MasterclassCatalog.Scaffold.GUIDED,
                MasterclassCatalog.scaffoldFor(store, "mc-pressing-systems"));

        assertTrue(MasterclassCatalog.recordEvidence(store, "a3", "mc-pressing-systems",
                "mc-press-solo2", MasterclassCatalog.Scaffold.GUIDED, result, 3000L));
        assertEquals(MasterclassCatalog.Scaffold.SUPPORTED,
                MasterclassCatalog.scaffoldFor(store, "mc-pressing-systems"));
        // A new module starts guided again.
        assertEquals(MasterclassCatalog.Scaffold.GUIDED,
                MasterclassCatalog.scaffoldFor(store, "mc-set-pieces"));
    }

    @Test public void soloRecordingReusesFeedbackRubricEvidencePath() {
        MapStore store = new MapStore();
        FeedbackRubric rubric = new FeedbackRubric(store);
        FeedbackRubric.RubricResult result = passingResult();
        rubric.record(result, "mc-press-solo1", "Pressing systems");
        // The existing evidence shapes, not a parallel system.
        assertFalse(store.get("practice.submissions.mc-press-solo1", "").isEmpty());
        assertEquals(1, store.getInt("practice.mc-press-solo1", 0));
        assertFalse(store.get("portfolio.v1", "").isEmpty());
    }

    @Test public void masterclassesPageHangsUnderLearn() {
        assertEquals("learn", MainNavigation.parentPage("masterclasses"));
        assertEquals("learn", MainNavigation.navTabForPage("masterclasses", ""));
    }
}
