package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * German ModelMoment lane (26 Dec 2026): the panel chrome, findings,
 * trigger/action/immediate texts and the three builders' observed and
 * evidence copy resolve through german-flag overloads from the EN/DE
 * tables, mirrored key for key in strings_model_moment.xml. English
 * mirrors the former literals exactly; German differs for every key;
 * stored trigger/action keys and logged event types are unchanged.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ModelMomentGermanStringsTest {

    private static Context momentLocalizedContext(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static GameLabEngine.Model momentModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("transDef", "ballLoss", "counterPress");
        m.add("transAtt", "ballWon", "directCounter");
        return m;
    }

    private static List<ModelMomentCheck.Moment> momentFixture(boolean german) {
        List<ModelMomentLog.LogEvent> events = Arrays.asList(
                new ModelMomentLog.LogEvent("Turnover", true, 10, 10_000, 60.0),
                new ModelMomentLog.LogEvent("Press won", true, 10, 13_000, Double.NaN),
                new ModelMomentLog.LogEvent("Shot", true, 20, 60_000, Double.NaN));
        return ModelMomentLog.momentsFor(events, german);
    }

    @Test
    public void germanDiffersForEveryMomentKeyAndTablesMatchResources() throws Exception {
        Context en = momentLocalizedContext("en");
        Context de = momentLocalizedContext("de");
        GermanCopyAssert.assertTablesMatch(en, de, "mm_", 136,
                ModelMomentCopy.EN, ModelMomentCopy.DE, ModelMomentCopy.RES);
    }

    @Test
    public void englishMirrorsFormerMomentLiterals() {
        for (int i = 0; i < GameLabEngine.TRIGGERS.length; i++) {
            assertEquals(GameLabEngine.TRIGGER_TEXT[i],
                    ModelMomentCopy.momentTriggerText(GameLabEngine.TRIGGERS[i], false));
        }
        for (int i = 0; i < GameLabEngine.ACTIONS.length; i++) {
            assertEquals(GameLabEngine.ACTION_TEXT[i],
                    ModelMomentCopy.momentActionText(GameLabEngine.ACTIONS[i], false));
            assertEquals(GameScenarioEngine.outcome(momentModel(), "defend", "backPass",
                            GameLabEngine.ACTIONS[i], -1).immediate,
                    ModelMomentCopy.momentImmediateText(GameLabEngine.ACTIONS[i], false));
        }
        List<ModelMomentCheck.Finding> findings = ModelMomentCheck.evaluateFor(
                momentModel(), momentFixture(false), false);
        assertEquals(2, findings.size());
        assertEquals(ModelMomentCheck.Verdict.MATCHED, findings.get(0).verdict);
        assertEquals("Matched your model", findings.get(0).headline);
        assertEquals("Your model says counter-press when we lose the ball, and the team "
                        + "counter-press (press won logged 3 s after the loss).",
                findings.get(0).detail);
        assertEquals(ModelMomentCheck.Verdict.UNREAD, findings.get(1).verdict);
        assertEquals("Cannot tell from the data", findings.get(1).headline);
        assertEquals("Your model says counter directly when we win the ball. "
                        + "no attacking event logged within 10 s; a quiet log does not "
                        + "show what happened",
                findings.get(1).detail);
        assertEquals("1 moments read \u00b7 1 matched \u00b7 0 broke \u00b7 "
                        + "0 not in your model \u00b7 1 unread",
                ModelMomentCheck.summaryLineFor(findings, false));
        assertEquals("No moments found for your model's triggers in this data.",
                ModelMomentCheck.summaryLineFor(
                        new ArrayList<ModelMomentCheck.Finding>(), false));
        assertEquals("Your tagged clip", findings.get(0).moment.source);
        assertEquals("clip 0:10", findings.get(0).moment.clock);
        assertEquals("press won logged 3 s after the loss",
                findings.get(0).moment.observedText);
        assertEquals(Arrays.asList("Lost at", "60% along the pitch"),
                Arrays.asList(findings.get(0).moment.evidence.get(0)));
        assertEquals(Arrays.asList("Won back in the log", "3 s later (Press won)"),
                Arrays.asList(findings.get(0).moment.evidence.get(1)));
    }

    @Test
    public void germanMomentFindingsAndStoredValuesUnchanged() {
        List<ModelMomentCheck.Finding> en = ModelMomentCheck.evaluateFor(
                momentModel(), momentFixture(false), false);
        List<ModelMomentCheck.Finding> de = ModelMomentCheck.evaluateFor(
                momentModel(), momentFixture(true), true);
        assertEquals(en.size(), de.size());
        for (int i = 0; i < en.size(); i++) {
            assertEquals(en.get(i).verdict, de.get(i).verdict);
            assertEquals(en.get(i).phase, de.get(i).phase);
            assertEquals(en.get(i).expectedAction, de.get(i).expectedAction);
            assertEquals(en.get(i).moment.trigger, de.get(i).moment.trigger);
            assertEquals(en.get(i).moment.observedAction, de.get(i).moment.observedAction);
            assertFalse("headline " + i + " still English",
                    de.get(i).headline.equals(en.get(i).headline));
            assertFalse("detail " + i + " still English",
                    de.get(i).detail.equals(en.get(i).detail));
            assertFalse("observed " + i + " still English",
                    de.get(i).moment.observedText.equals(en.get(i).moment.observedText));
        }
        assertEquals("Passte zu deinem Modell", de.get(0).headline);
        assertEquals("Dein Modell sagt: gegenpressen, wenn wir den Ball verlieren, "
                        + "und das Team: gegenpressen (Pressing gewonnen 3 s nach dem "
                        + "Verlust protokolliert).",
                de.get(0).detail);
        assertEquals("1 Momente gelesen \u00b7 1 passend \u00b7 0 gebrochen \u00b7 "
                        + "0 nicht in deinem Modell \u00b7 1 nicht gelesen",
                ModelMomentCheck.summaryLineFor(de, true));
        assertEquals("Dein markierter Clip", de.get(0).moment.source);
        assertEquals("Clip 0:10", de.get(0).moment.clock);
        assertEquals(Arrays.asList("Verloren bei", "60 % entlang des Spielfelds"),
                Arrays.asList(de.get(0).moment.evidence.get(0)));
        // Canonical stored values never localise.
        assertEquals("StatsBomb open data", ModelMomentCheck.SOURCE_STATSBOMB);
        assertEquals("Tracking data", ModelMomentCheck.SOURCE_TRACKING);
        assertEquals("Your tagged clip", ModelMomentLog.SOURCE);
        assertEquals("ballLoss", de.get(0).moment.trigger);
        assertEquals("counterPress", de.get(0).moment.observedAction);
        assertEquals("Press won", ModelMomentCopy.momentTypeText("Press won", false));
        assertEquals("Pressing gewonnen",
                ModelMomentCopy.momentTypeText("Press won", true));
        assertEquals("Unknown type",
                ModelMomentCopy.momentTypeText("Unknown type", true));
        // Coach K evidence/reading localise with the findings.
        List<ModelMomentCheck.Finding> broke = ModelMomentCheck.evaluateFor(
                momentModel(),
                Arrays.asList(new ModelMomentCheck.Moment("Dein markierter Clip",
                        "ballLoss", "Clip 0:10", 10.0, "restDefence",
                        "Kein Ballgewinn innerhalb von 6 s protokolliert.",
                        new ArrayList<String[]>())),
                true);
        assertEquals(ModelMomentCheck.Verdict.BROKE, broke.get(0).verdict);
        assertEquals("Brach dein Modell", broke.get(0).headline);
        List<CoachKGuidedMoment.Evidence> evidence =
                ModelMomentCheck.coachEvidenceFor(broke, 4, true);
        assertEquals("Spielmodell-Prüfung", evidence.get(0).source);
        assertEquals("Gebrochener Moment Clip 0:10", evidence.get(1).label);
        assertEquals("wir verlieren den Ball; Modell sagt: gegenpressen; "
                        + "Team: die Restverteidigung halten "
                        + "(Kein Ballgewinn innerhalb von 6 s protokolliert.)",
                evidence.get(1).fact);
        assertFalse(ModelMomentCheck.coachReadingFor(broke, true)
                .equals(ModelMomentCheck.coachReadingFor(broke, false)));
    }
}
