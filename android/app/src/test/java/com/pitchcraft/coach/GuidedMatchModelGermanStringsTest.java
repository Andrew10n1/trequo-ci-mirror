package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German guided-match model lane (26 Dec 2026): GuidedMatchAnalysis copy
 * (focus labels, phase titles/prompts/hints/worked examples, brief and
 * prediction questions, feedback, stageLine, dataLabel, assignment,
 * progression reason, coach context, report markdown) resolves through
 * german-flag overloads from the model's EN/DE tables, mirrored key for
 * key in strings_guided_match_model.xml. English mirrors the former
 * literals exactly; German differs for every key; stored/compared values
 * (phase/prediction ids, focus names, ordering) are unchanged. Embedded
 * readings from StatsBombAnalysis/AnalysisConfidence/FeedbackRubric are
 * separate surfaces.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GuidedMatchModelGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    @Test
    public void germanDiffersForEveryModelKeyAndTablesMatchResources() throws Exception {
        Context en = localized("en");
        Context de = localized("de");
        GermanCopyAssert.assertTablesMatch(en, de, "gmm_", 175,
                GuidedMatchModelCopy.EN, GuidedMatchModelCopy.DE, GuidedMatchModelCopy.RES);
    }

    @Test
    public void englishMirrorsFormerLiterals() {
        assertEquals("Full match", GuidedMatchAnalysis.Focus.FULL_MATCH.label(false));
        assertEquals("Opposition report",
                GuidedMatchAnalysis.Focus.OPPOSITION_REPORT.label(false));
        List<GuidedMatchAnalysis.Phase> phases =
                GuidedMatchAnalysis.phasesFor(GuidedMatchAnalysis.Focus.FULL_MATCH, false);
        assertEquals("Build-up", phases.get(0).title);
        assertEquals("Who builds cleaner, and which pass would you press or protect?",
                phases.get(0).decidePrompt);
        assertEquals("Game state", phases.get(5).title);
        GuidedMatchAnalysis.Choice choice = new GuidedMatchAnalysis.Choice();
        choice.home = "Arsenal";
        choice.away = "Chelsea";
        assertEquals("VIDEO ONLY · No event data for this match yet — video analysis",
                choice.dataLabel(false));
        assertEquals("Who will control territory (final-third presence)?"
                        + " (Arsenal / Chelsea / even)",
                GuidedMatchAnalysis.predictionQuestions(choice, false).get(0).question);
        assertEquals("Shapes: guess Arsenal and Chelsea in and out of possession"
                        + " before you watch. Where is each spare player?",
                GuidedMatchAnalysis.briefQuestions(
                        choice, GuidedMatchAnalysis.Focus.FULL_MATCH, false).get(0));
        GuidedMatchAnalysis.Session session = new GuidedMatchAnalysis.Session();
        assertEquals("Stage 1 · Guided (worked example + hints)",
                GuidedMatchAnalysis.stageLine(session, false));
        assertEquals("First full match analysis: guided, with worked example and hints.",
                GuidedMatchAnalysis.progressionFor(new ArrayList<>(),
                        GuidedMatchAnalysis.Focus.FULL_MATCH, false).reason);
        String markdown = GuidedMatchAnalysis.reportMarkdown(session, false);
        assertTrue(markdown.indexOf("## Phase reads") >= 0);
        assertTrue(markdown.indexOf("Methods: event data is not tracking") >= 0);
    }

    @Test
    public void germanModelCopyAndStoredValuesUnchanged() {
        assertEquals("Gesamtes Spiel", GuidedMatchAnalysis.Focus.FULL_MATCH.label(true));
        assertEquals("Gegnerbericht",
                GuidedMatchAnalysis.Focus.OPPOSITION_REPORT.label(true));
        List<GuidedMatchAnalysis.Phase> en =
                GuidedMatchAnalysis.phasesFor(GuidedMatchAnalysis.Focus.OPPOSITION_REPORT, false);
        List<GuidedMatchAnalysis.Phase> de =
                GuidedMatchAnalysis.phasesFor(GuidedMatchAnalysis.Focus.OPPOSITION_REPORT, true);
        assertEquals(en.size(), de.size());
        for (int i = 0; i < en.size(); i++) {
            assertEquals("phase id/order unchanged", en.get(i).id, de.get(i).id);
            assertFalse(de.get(i).title.equals(en.get(i).title));
            assertFalse(de.get(i).watchPrompt.equals(en.get(i).watchPrompt));
            assertFalse(de.get(i).decidePrompt.equals(en.get(i).decidePrompt));
            assertFalse(de.get(i).hint.equals(en.get(i).hint));
            assertFalse(de.get(i).workedExample.equals(en.get(i).workedExample));
        }
        assertEquals("Grundordnung", de.get(0).title);
        GuidedMatchAnalysis.Choice choice = new GuidedMatchAnalysis.Choice();
        choice.home = "Arsenal";
        choice.away = "Chelsea";
        List<GuidedMatchAnalysis.Prediction> predictions =
                GuidedMatchAnalysis.predictionQuestions(choice, true);
        assertEquals("territory", predictions.get(0).id);
        assertEquals("Wer kontrolliert das Territorium (Präsenz im letzten Drittel)?"
                        + " (Arsenal / Chelsea / ausgeglichen)",
                predictions.get(0).question);
        assertEquals(0, choice.dataLabel(true).indexOf("NUR VIDEO"));
        GuidedMatchAnalysis.Session session = new GuidedMatchAnalysis.Session();
        assertEquals("Stufe 1 · Geführt (Musterbeispiel + Hinweise)",
                GuidedMatchAnalysis.stageLine(session, true));
        assertEquals("Erste Analyse (Gesamtes Spiel): geführt,"
                        + " mit Musterbeispiel und Hinweisen.",
                GuidedMatchAnalysis.progressionFor(new ArrayList<>(),
                        GuidedMatchAnalysis.Focus.FULL_MATCH, true).reason);
        String markdown = GuidedMatchAnalysis.reportMarkdown(session, true);
        assertTrue(markdown.indexOf("## Phasen-Lesarten") >= 0);
        assertTrue(markdown.indexOf("Methoden: Eventdaten sind kein Tracking") >= 0);
        assertEquals("Geführte Analyse · Geführte Spielanalyse",
                GuidedMatchAnalysis.coachContext(session, true).title);
    }
}
