package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The guided Analyse journey: one path, always a next step, short copy,
 * and every route an existing page (no duplicated hub). Copy resolves
 * from strings_analyse_journey.xml; EN mirrors the former inline
 * literals and DE the former inline German.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalyseJourneyTest {

    private static final Set<String> PSEUDO = new HashSet<>(
            java.util.Arrays.asList("question", "search", "demo"));

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static void assertRouteExists(String route) {
        assertTrue("route " + route,
                PSEUDO.contains(route) || RouteRegistry.route(route) != null);
    }

    private static int words(String s) {
        return s.trim().isEmpty() ? 0 : s.trim().split("\\s+").length;
    }

    @Test
    public void journeyIsTheFiveStepsInOrder() {
        assertEquals(java.util.Arrays.asList(
                "Question", "Pick", "Evidence", "Interpret", "Next"),
                AnalyseJourney.stepLabels(localized("en")));
        assertEquals(0, AnalyseJourney.currentStep(""));
        assertEquals(0, AnalyseJourney.currentStep(null));
        assertEquals(1, AnalyseJourney.currentStep("concede"));
        assertNull(AnalyseJourney.question("nope"));
        assertNull(AnalyseJourney.question(null));
    }

    @Test
    public void questionsAreShortUniqueAndRouteToExistingPages() {
        Context en = localized("en");
        Set<String> ids = new HashSet<>();
        for (AnalyseJourney.Question q : AnalyseJourney.QUESTIONS) {
            assertTrue(ids.add(q.id));
            assertTrue(q.label(en), words(q.label(en)) <= 5);
            assertTrue(q.lookFor(en), words(q.lookFor(en)) <= 7);
            assertTrue(q.interpret(en), words(q.interpret(en)) <= 7);
            assertRouteExists(q.learnRoute);
            assertFalse(PSEUDO.contains(q.learnRoute));
        }
        assertEquals(8, AnalyseJourney.QUESTIONS.size()); // guided questions 4 -> 8
    }

    @Test
    public void nextStepAlwaysExistsAndStaysShort() {
        Context en = localized("en");
        String[] ids = {"", null, "concede", "space", "press", "train", "nope"};
        for (String id : ids) {
            for (AnalyseJourney.State state : AnalyseJourney.State.values()) {
                for (boolean hasMatches : new boolean[]{true, false}) {
                    for (int saved : new int[]{0, 3}) {
                        AnalyseJourney.Next next =
                                AnalyseJourney.next(en, id, state, hasMatches, saved);
                        assertNotNull(next);
                        assertFalse(next.title.isEmpty());
                        assertFalse(next.actionLabel.isEmpty());
                        assertTrue(next.body, words(next.body) <= 14);
                        assertRouteExists(next.route);
                    }
                }
            }
            AnalyseJourney.Next learn = AnalyseJourney.learn(en, id);
            assertNotNull(learn);
            assertRouteExists(learn.route);
            assertFalse(PSEUDO.contains(learn.route));
        }
    }

    @Test
    public void germanStepsQuestionsAndNextStepMatchEnglishRoutes() {
        Context en = localized("en");
        Context de = localized("de");
        assertEquals(java.util.Arrays.asList(
                "Frage", "Wählen", "Belege", "Deuten", "Weiter"),
                AnalyseJourney.stepLabels(de));
        assertEquals(AnalyseJourney.stepLabels(en).size(),
                AnalyseJourney.stepLabels(de).size());
        for (int i = 0; i < AnalyseJourney.stepLabels(en).size(); i++) {
            assertFalse(AnalyseJourney.stepLabels(de).get(i).isEmpty());
            assertFalse(AnalyseJourney.stepLabels(de).get(i)
                    .equals(AnalyseJourney.stepLabels(en).get(i)));
        }
        String[] ids = {"", null, "concede", "space", "press", "train", "nope"};
        for (AnalyseJourney.Question q : AnalyseJourney.QUESTIONS) {
            assertFalse(q.label(de).equals(q.label(en)));
            assertFalse(q.lookFor(de).equals(q.lookFor(en)));
            assertFalse(q.interpret(de).equals(q.interpret(en)));
            assertFalse(q.learnLabel(de).equals(q.learnLabel(en)));
            assertFalse(AnalyseJourney.cardCue(de, q.id)
                    .equals(AnalyseJourney.cardCue(en, q.id)));
            assertFalse(AnalyseJourney.carryLine(de, q.id)
                    .equals(AnalyseJourney.carryLine(en, q.id)));
        }
        for (String id : ids) {
            for (AnalyseJourney.State state : AnalyseJourney.State.values()) {
                for (boolean hasMatches : new boolean[]{true, false}) {
                    for (int saved : new int[]{0, 3}) {
                        AnalyseJourney.Next enNext = AnalyseJourney.next(
                                en, id, state, hasMatches, saved);
                        AnalyseJourney.Next deNext = AnalyseJourney.next(
                                de, id, state, hasMatches, saved);
                        assertEquals(enNext.route, deNext.route);
                        assertFalse(deNext.title.isEmpty());
                        assertFalse(deNext.actionLabel.isEmpty());
                        assertRouteExists(deNext.route);
                    }
                }
            }
            assertEquals(AnalyseJourney.learn(en, id).route,
                    AnalyseJourney.learn(de, id).route);
            assertEquals(AnalyseJourney.learn(en, id).actionLabel,
                    AnalyseJourney.learn(en, id).actionLabel);
        }
    }

    @Test
    public void emptyAndOfflineGuideToWhatStillWorks() {
        Context en = localized("en");
        AnalyseJourney.Next offline = AnalyseJourney.next(
                en, "concede", AnalyseJourney.State.OFFLINE, false, 0);
        assertEquals("demo", offline.route);
        assertTrue(offline.body.contains("still work"));

        AnalyseJourney.Next none = AnalyseJourney.next(
                en, "concede", AnalyseJourney.State.NO_RESULTS, false, 0);
        assertEquals("clipimport", none.route);

        // No question yet: the journey starts by asking, not by searching.
        assertEquals("question", AnalyseJourney.next(
                en, "", AnalyseJourney.State.READY, true, 0).route);
        // Question + matches: pick one, with the evidence cue attached.
        AnalyseJourney.Next pick = AnalyseJourney.next(
                en, "space", AnalyseJourney.State.READY, true, 0);
        assertEquals("search", pick.route);
        assertTrue(pick.body.contains("Between lines"));
        // Question + saved evidence, no matches: reopen and interpret.
        assertEquals("profile", AnalyseJourney.next(
                en, "press", AnalyseJourney.State.READY, false, 2).route);
    }
}
