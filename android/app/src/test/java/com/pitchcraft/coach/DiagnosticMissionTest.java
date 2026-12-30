package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** First-run diagnostic mission (12 Dec 2026): item-bank integrity, guided →
    commit → feedback state, skip/resume, corrupt-state recovery, honest
    small-n profile, planner seeding under real evidence, scaffolding that
    fades on evidence, and the baseline written exactly once. Uses org.json,
    so it runs under the Robolectric runner. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DiagnosticMissionTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final long NOW = 1_700_000_000_000L;

    /** Index of the option with the given score (first match), or -1. */
    private static int optionWithScore(DiagnosticMission.Item item, int score) {
        for (int i = 0; i < item.options.length; i++) {
            if (item.options[i].score == score) return i;
        }
        return -1;
    }

    private static void answerAll(MapStore store, int score) {
        DiagnosticMission.startRun(store, NOW);
        for (DiagnosticMission.Item item : DiagnosticMission.items()) {
            assertNotNull(DiagnosticMission.commitAnswer(
                    store, item.id, optionWithScore(item, score), NOW));
        }
    }

    // ------------------------------------------------------------ item bank

    @Test
    public void bankIsTwelveItemsThreePerKind() {
        List<DiagnosticMission.Item> items = DiagnosticMission.items();
        assertEquals(DiagnosticMission.ITEM_COUNT, items.size());
        for (DiagnosticMission.Kind kind : DiagnosticMission.Kind.values()) {
            int n = 0;
            for (DiagnosticMission.Item item : items) if (item.kind == kind) n++;
            assertEquals(kind.label, 3, n);
        }
    }

    @Test
    public void everyItemRunsGuidedCommitFeedbackWithNamedMisconceptions() {
        for (DiagnosticMission.Item item : DiagnosticMission.items()) {
            assertFalse(item.id, item.framing.isEmpty());
            assertFalse(item.id, item.scene.isEmpty());
            assertFalse(item.id, item.prompt.isEmpty());
            assertFalse(item.id, item.modelRead.isEmpty());
            assertEquals(item.id, 4, item.options.length);
            int best = 0;
            for (DiagnosticMission.Option o : item.options) {
                assertFalse(item.id, o.text.isEmpty());
                assertFalse(item.id, o.feedback.isEmpty());
                if (o.score == 2) best++;
                if (o.score == 0) {
                    assertFalse(item.id + ": score-0 read must name its misconception",
                            o.misconception.isEmpty());
                }
            }
            assertEquals(item.id + ": exactly one model read", 1, best);
        }
    }

    @Test
    public void themesAreCanonicalSoPlannerSeedCanMatch() {
        List<String> canonical = Arrays.asList(ThemeTags.CANONICAL);
        for (DiagnosticMission.Item item : DiagnosticMission.items()) {
            assertTrue(item.id + " theme " + item.theme, canonical.contains(item.theme));
        }
    }

    @Test
    public void scenesAreLabelledHypothetical() {
        for (DiagnosticMission.Item item : DiagnosticMission.items()) {
            assertTrue(item.id, item.scene.startsWith("Hypothetical"));
        }
    }

    // ------------------------------------------------------- entry and state

    @Test
    public void brandNewLearnerIsInvitedExistingUserOfferedBenchmark() {
        MapStore fresh = new MapStore();
        assertEquals(DiagnosticMission.Entry.INVITE_FIRST_RUN,
                DiagnosticMission.entryFor(fresh, false));
        MapStore returning = new MapStore();
        returning.put("decision.v1", "{\"attempts\":[{\"scenarioId\":\"s1\"}]}");
        assertEquals(DiagnosticMission.Entry.OFFER_BENCHMARK,
                DiagnosticMission.entryFor(returning, false));
        assertEquals(DiagnosticMission.Entry.OFFER_BENCHMARK,
                DiagnosticMission.entryFor(fresh, true)); // lesson activity alone counts
    }

    @Test
    public void skipIsRespectedAndNeverBlocks() {
        MapStore store = new MapStore();
        DiagnosticMission.skip(store);
        assertEquals(DiagnosticMission.Entry.QUIET, DiagnosticMission.entryFor(store, false));
        assertEquals(DiagnosticMission.Status.SKIPPED,
                DiagnosticMission.loadState(store).status);
    }

    @Test
    public void answersPersistPerCommitAndResumeWhereTheyStopped() {
        MapStore store = new MapStore();
        DiagnosticMission.startRun(store, NOW);
        List<DiagnosticMission.Item> items = DiagnosticMission.items();
        DiagnosticMission.commitAnswer(store, items.get(0).id, 0, NOW);
        DiagnosticMission.commitAnswer(store, items.get(1).id, 1, NOW);
        DiagnosticMission.State resumed = DiagnosticMission.loadState(store);
        assertEquals(2, resumed.answeredCount());
        assertEquals(items.get(2).id, resumed.nextItem().id);
        assertEquals(DiagnosticMission.Entry.RESUME, DiagnosticMission.entryFor(store, false));
    }

    @Test
    public void unknownItemOrOptionRecordsNothing() {
        MapStore store = new MapStore();
        assertNull(DiagnosticMission.commitAnswer(store, "no-such-item", 0, NOW));
        assertNull(DiagnosticMission.commitAnswer(
                store, DiagnosticMission.items().get(0).id, 99, NOW));
        assertEquals(0, DiagnosticMission.loadState(store).answeredCount());
    }

    @Test
    public void corruptStateRecoversFreshInsteadOfCrashing() {
        MapStore store = new MapStore();
        store.put(DiagnosticMission.STATE_KEY, "{not json at all");
        DiagnosticMission.State state = DiagnosticMission.loadState(store);
        assertTrue(state.recovered);
        assertEquals(DiagnosticMission.Status.NOT_STARTED, state.status);
        assertEquals(DiagnosticMission.Entry.INVITE_FIRST_RUN,
                DiagnosticMission.entryFor(store, false));
    }

    @Test
    public void partialStateDropsBadAnswersAndUncompletesFalseCompletion() throws Exception {
        MapStore store = new MapStore();
        JSONObject answers = new JSONObject()
                .put(DiagnosticMission.items().get(0).id, 0)
                .put(DiagnosticMission.items().get(1).id, 42)   // out of range
                .put(DiagnosticMission.items().get(2).id, JSONObject.NULL);
        store.put(DiagnosticMission.STATE_KEY, new JSONObject()
                .put("status", "COMPLETED")
                .put("answers", answers)
                .toString());
        DiagnosticMission.State state = DiagnosticMission.loadState(store);
        assertTrue(state.recovered);
        assertEquals(1, state.answeredCount());
        assertEquals(DiagnosticMission.Status.IN_PROGRESS, state.status);
        assertNull(DiagnosticMission.recordCompletion(store, NOW));
    }

    @Test
    public void jsonNullStatusDoesNotBecomeTheStringNull() throws Exception {
        MapStore store = new MapStore();
        store.put(DiagnosticMission.STATE_KEY, new JSONObject()
                .put("status", JSONObject.NULL)
                .put("answers", JSONObject.NULL)
                .toString());
        assertEquals(DiagnosticMission.Status.NOT_STARTED,
                DiagnosticMission.loadState(store).status);
    }

    // ---------------------------------------------------------------- profile

    @Test
    public void profileCarriesNAndHonestBandsNoFakePrecision() {
        MapStore store = new MapStore();
        answerAll(store, 2);
        DiagnosticMission.Profile profile = DiagnosticMission.recordCompletion(store, NOW);
        assertNotNull(profile);
        assertTrue(profile.complete());
        assertEquals(12, profile.answered);
        int themeN = 0;
        for (DiagnosticMission.Line line : profile.themes) {
            themeN += line.n;
            assertEquals("Strong start", line.band());
            assertTrue(line.displayLine().contains("small sample")
                    || line.displayLine().contains("barely a hint"));
            assertFalse(line.displayLine().contains("%"));
        }
        assertEquals(12, themeN);
        assertTrue(DiagnosticMission.HONESTY_LINE.contains("12 answers"));
    }

    @Test
    public void weakestThemesComeFirst() {
        Map<String, Integer> answers = new HashMap<>();
        for (DiagnosticMission.Item item : DiagnosticMission.items()) {
            int score = ThemeTags.PRESSING.equals(item.theme) ? 0 : 2;
            answers.put(item.id, optionWithScore(item, score));
        }
        DiagnosticMission.Profile profile = DiagnosticMission.profileOf(answers, NOW);
        assertEquals(ThemeTags.PRESSING, profile.themes.get(0).name);
        assertEquals("Starting point", profile.themes.get(0).band());
    }

    @Test
    public void baselineWrittenOnceBenchmarkNeverRewritesIt() {
        MapStore store = new MapStore();
        answerAll(store, 0);
        DiagnosticMission.recordCompletion(store, NOW);
        String baseline = store.get(DiagnosticMission.BASELINE_KEY, "");
        assertFalse(baseline.isEmpty());
        // Benchmark re-run with perfect reads.
        answerAll(store, 2);
        DiagnosticMission.recordCompletion(store, NOW + 86_400_000L);
        assertEquals("baseline is evidence recorded once", baseline,
                store.get(DiagnosticMission.BASELINE_KEY, ""));
        DiagnosticMission.Profile base =
                DiagnosticMission.loadProfile(store, DiagnosticMission.BASELINE_KEY);
        DiagnosticMission.Profile latest =
                DiagnosticMission.loadProfile(store, DiagnosticMission.LATEST_KEY);
        List<DiagnosticMission.Movement> moves =
                DiagnosticMission.compareToBaseline(base, latest);
        assertFalse(moves.isEmpty());
        for (DiagnosticMission.Movement move : moves) {
            assertTrue(move.displayLine().contains("Starting point"));
            assertTrue(move.displayLine().contains("Strong start"));
            assertTrue(move.displayLine().contains("n="));
        }
        assertTrue(DiagnosticMission.SAME_ITEMS_CAVEAT.contains("Same 12 items"));
        assertEquals(2, DiagnosticMission.loadState(store).runCount);
    }

    @Test
    public void corruptProfileLoadsAsNoProfile() {
        MapStore store = new MapStore();
        store.put(DiagnosticMission.LATEST_KEY, "][");
        assertNull(DiagnosticMission.loadProfile(store, DiagnosticMission.LATEST_KEY));
    }

    // ------------------------------------------------- planner and scaffolding

    @Test
    public void plannerSeedIsWeakestFirstCappedAtTwo() {
        Map<String, Integer> answers = new HashMap<>();
        for (DiagnosticMission.Item item : DiagnosticMission.items()) {
            answers.put(item.id, optionWithScore(item, 0));
        }
        DiagnosticMission.Profile profile = DiagnosticMission.profileOf(answers, NOW);
        List<String> seed = DiagnosticMission.plannerWeakThemes(profile);
        assertEquals(2, seed.size());
        assertEquals(profile.themes.get(0).name, seed.get(0));
        // All-strong profile seeds nothing: no invented weakness.
        MapStore store = new MapStore();
        answerAll(store, 2);
        assertTrue(DiagnosticMission.plannerWeakThemes(
                DiagnosticMission.recordCompletion(store, NOW)).isEmpty());
    }

    @Test
    public void realDiagnosisEvidenceOutranksDiagnosticSeed() {
        Map<String, Integer> answers = new HashMap<>();
        for (DiagnosticMission.Item item : DiagnosticMission.items()) {
            answers.put(item.id, optionWithScore(item, 0));
        }
        DiagnosticMission.Profile profile = DiagnosticMission.profileOf(answers, NOW);
        List<String> diagnosis = new ArrayList<>(Arrays.asList(ThemeTags.SET_PIECES));
        assertEquals(diagnosis, DiagnosticMission.mergeWeakThemes(diagnosis, profile));
        assertEquals(DiagnosticMission.plannerWeakThemes(profile),
                DiagnosticMission.mergeWeakThemes(new ArrayList<String>(), profile));
        assertEquals(DiagnosticMission.plannerWeakThemes(profile),
                DiagnosticMission.mergeWeakThemes(null, profile));
    }

    @Test
    public void scaffoldingStartsFromKindEvidence() {
        MapStore strong = new MapStore();
        answerAll(strong, 2);
        DiagnosticMission.Profile strongProfile =
                DiagnosticMission.recordCompletion(strong, NOW);
        for (DiagnosticMission.Kind kind : DiagnosticMission.Kind.values()) {
            assertEquals(DiagnosticMission.Stage.TRY_ON_MY_OWN,
                    DiagnosticMission.startingStage(strongProfile, kind));
        }
        MapStore weak = new MapStore();
        answerAll(weak, 0);
        DiagnosticMission.Profile weakProfile =
                DiagnosticMission.recordCompletion(weak, NOW);
        for (DiagnosticMission.Kind kind : DiagnosticMission.Kind.values()) {
            assertEquals(DiagnosticMission.Stage.GUIDED,
                    DiagnosticMission.startingStage(weakProfile, kind));
        }
        assertEquals(DiagnosticMission.Stage.GUIDED,
                DiagnosticMission.startingStage(null, DiagnosticMission.Kind.DATA));
    }

    @Test
    public void scaffoldingFadesOnlyOnSufficientEvidence() {
        // Thin evidence changes nothing, however good or bad.
        assertEquals(DiagnosticMission.Stage.GUIDED, DiagnosticMission.stageOnEvidence(
                DiagnosticMission.Stage.GUIDED, 4, 1.0));
        assertEquals(DiagnosticMission.Stage.TRY_ON_MY_OWN,
                DiagnosticMission.stageOnEvidence(
                        DiagnosticMission.Stage.TRY_ON_MY_OWN, 4, 0.0));
        // Earned promotion / honest demotion at n >= 5.
        assertEquals(DiagnosticMission.Stage.TRY_WITH_HINTS,
                DiagnosticMission.stageOnEvidence(DiagnosticMission.Stage.GUIDED, 5, 0.8));
        assertEquals(DiagnosticMission.Stage.TRY_WITH_HINTS,
                DiagnosticMission.stageOnEvidence(
                        DiagnosticMission.Stage.TRY_ON_MY_OWN, 6, 0.2));
        // Middle evidence holds the stage; bounds are respected.
        assertEquals(DiagnosticMission.Stage.TRY_WITH_HINTS,
                DiagnosticMission.stageOnEvidence(
                        DiagnosticMission.Stage.TRY_WITH_HINTS, 9, 0.55));
        assertEquals(DiagnosticMission.Stage.TRY_ON_MY_OWN,
                DiagnosticMission.stageOnEvidence(
                        DiagnosticMission.Stage.TRY_ON_MY_OWN, 9, 0.95));
        assertEquals(DiagnosticMission.Stage.GUIDED, DiagnosticMission.stageOnEvidence(
                DiagnosticMission.Stage.GUIDED, 9, 0.1));
    }

    @Test public void displayOrderShufflesModelOptionOffFirst() {
        // Authored order puts the score-2 model read first in all 12 items;
        // display order must be a stable permutation per run seed and must
        // not keep the model read first everywhere.
        int modelFirst = 0;
        for (DiagnosticMission.Item item : DiagnosticMission.items()) {
            int[] order = DiagnosticMission.displayOrder(item, 1_700_000_000_000L);
            assertEquals(item.options.length, order.length);
            boolean[] seen = new boolean[item.options.length];
            for (int authored : order) {
                assertTrue(authored >= 0 && authored < item.options.length);
                assertFalse(seen[authored]);
                seen[authored] = true;
            }
            // Stable within a run: resume shows the same order.
            assertArrayEquals(order,
                    DiagnosticMission.displayOrder(item, 1_700_000_000_000L));
            if (item.options[order[0]].score >= 2) modelFirst++;
        }
        assertTrue("model read first in " + modelFirst + "/12", modelFirst < 12);
    }

    @Test public void germanCopyCoversEveryItemAndEnglishDelegatesUnchanged() {
        // Fail-closed: a new/changed authored item without German copy, or a
        // score/id/theme drift in translation, must fail here — never ship
        // silently English or differently scored in German locale.
        for (DiagnosticMission.Item en : DiagnosticMission.items()) {
            assertSame(en, DiagnosticMission.localized(en, false));
            DiagnosticMission.Item de = DiagnosticMission.localized(en, true);
            assertNotSame(en.id, en, de);
            assertEquals(en.id, de.id);
            assertEquals(en.kind, de.kind);
            assertEquals(en.theme, de.theme);
            assertFalse(de.framing.trim().isEmpty());
            assertNotEquals(en.framing, de.framing);
            assertFalse(de.scene.trim().isEmpty());
            assertNotEquals(en.scene, de.scene);
            assertFalse(de.prompt.trim().isEmpty());
            assertNotEquals(en.prompt, de.prompt);
            assertFalse(de.modelRead.trim().isEmpty());
            assertNotEquals(en.modelRead, de.modelRead);
            assertEquals(en.options.length, de.options.length);
            for (int i = 0; i < en.options.length; i++) {
                assertEquals(en.options[i].score, de.options[i].score);
                assertFalse(de.options[i].text.trim().isEmpty());
                assertNotEquals(en.options[i].text, de.options[i].text);
                assertFalse(de.options[i].feedback.trim().isEmpty());
                assertNotEquals(en.options[i].feedback, de.options[i].feedback);
                assertEquals(en.options[i].misconception.isEmpty(),
                        de.options[i].misconception.isEmpty());
                if (!en.options[i].misconception.isEmpty()) {
                    assertNotEquals(en.options[i].misconception,
                            de.options[i].misconception);
                }
            }
        }
        assertEquals(DiagnosticMission.HONESTY_LINE, DiagnosticMission.honestyLine(false));
        assertNotEquals(DiagnosticMission.HONESTY_LINE, DiagnosticMission.honestyLine(true));
        assertNotEquals(DiagnosticMission.SHARPENS_LINE, DiagnosticMission.sharpensLine(true));
        assertNotEquals(DiagnosticMission.SAME_ITEMS_CAVEAT,
                DiagnosticMission.sameItemsCaveat(true));
        for (DiagnosticMission.Kind kind : DiagnosticMission.Kind.values()) {
            assertEquals(kind.label, kind.labelFor(false));
            assertNotEquals(kind.label, kind.labelFor(true));
        }
        for (DiagnosticMission.Stage stage : DiagnosticMission.Stage.values()) {
            assertEquals(stage.label, stage.labelFor(false));
            assertNotEquals(stage.label, stage.labelFor(true));
        }
        for (String theme : ThemeTags.CANONICAL) {
            assertEquals(theme, DiagnosticMission.themeLabel(theme, false));
            assertFalse(DiagnosticMission.themeLabel(theme, true).trim().isEmpty());
        }
        DiagnosticMission.Line strong =
                new DiagnosticMission.Line(ThemeTags.BUILD_UP, 6, 6, 3);
        assertEquals(strong.displayLine(), strong.displayLine(false));
        assertNotEquals(strong.displayLine(false), strong.displayLine(true));
        assertTrue(strong.displayLine(true).contains(
                DiagnosticMission.themeLabel(ThemeTags.BUILD_UP, true)));
        assertTrue(strong.displayLine(true).contains(strong.band(true)));
        assertTrue(strong.displayLine(true).contains(strong.confidence(true)));
        DiagnosticMission.Movement move = new DiagnosticMission.Movement(
                ThemeTags.TRANSITION, "Starting point", "Strong start", 3);
        assertEquals(move.displayLine(), move.displayLine(false));
        assertNotEquals(move.displayLine(false), move.displayLine(true));
        assertTrue(move.displayLine(true).contains(
                DiagnosticMission.themeLabel(ThemeTags.TRANSITION, true)));
        DiagnosticMission.Movement same = new DiagnosticMission.Movement(
                ThemeTags.PRESSING, "Developing", "Developing", 2);
        assertNotEquals(same.displayLine(false), same.displayLine(true));
    }
}
