package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** German residual7: SmartScenario panel/engine chrome EN+DE.
    EN wording is pinned byte-identical; DE is the view language,
    canonical tag ids and stored phase names never change. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SmartScenarioGermanTest {

    private SmartScenarioEngine.Phase phase(String name) {
        return new SmartScenarioEngine.Phase(name,
                Arrays.asList(new SmartScenarioEngine.Marker(20, 30, 6),
                        new SmartScenarioEngine.Marker(70, 20, 10)),
                Arrays.asList(new SmartScenarioEngine.Marker(65, 25, 9)),
                Arrays.asList(new SmartScenarioEngine.Arrow("pass", 20, 30, 70, 20),
                        new SmartScenarioEngine.Arrow("run", 70, 20, 85, 40)),
                2);
    }

    @Test public void themeLabelsLocaliseOnlyTheFiveSharedTags() {
        assertEquals("build-up", SmartScenarioEngine.themeLabel("build-up", false));
        assertEquals("Spielaufbau", SmartScenarioEngine.themeLabel("build-up", true));
        assertEquals("Kompaktheit", SmartScenarioEngine.themeLabel("compactness", true));
        assertEquals("Mittelfeldblock", SmartScenarioEngine.themeLabel("mid-block", true));
        assertEquals("Pressing", SmartScenarioEngine.themeLabel("pressing", true));
        assertEquals("Konter", SmartScenarioEngine.themeLabel("counter-attack", true));
        assertEquals("coach-tag", SmartScenarioEngine.themeLabel("coach-tag", true));
        assertNull(SmartScenarioEngine.themeLabel(null, true));
        assertEquals("Spielaufbau, Pressing", SmartScenarioEngine.themeLabels(
                Arrays.asList("build-up", "pressing"), true));
        assertEquals("build-up, pressing", SmartScenarioEngine.themeLabels(
                Arrays.asList("build-up", "pressing"), false));
    }

    @Test public void constraintsOpponentAndEvaluateSpeakGerman() {
        SmartScenarioEngine.Phase solution = phase("Win high, strike quickly");
        List<String> de = SmartScenarioEngine.constraints(solution, null, 1, true);
        assertTrue(de.toString(), de.get(0).startsWith("Autorisierte Lösung: 2 deiner Marker"));
        assertTrue(de.get(0).contains("2 Hütchen"));
        assertTrue(de.toString(), de.get(2).contains("keine Altersklasse"));
        List<String> en = SmartScenarioEngine.constraints(solution, null, 1);
        assertTrue(en.get(0).startsWith("Authored solution: 2 of your markers"));
        assertEquals(en, SmartScenarioEngine.constraints(solution, null, 1, false));

        List<String> oppDe = SmartScenarioEngine.opponentResponse(solution, solution, true);
        assertTrue(oppDe.toString(), oppDe.get(0).startsWith("Gegnerform"));
        assertTrue(oppDe.toString(), oppDe.get(1).contains("bewegen den Gegner nicht"));
        assertTrue(oppDe.toString(), oppDe.get(2).contains("nächster Gegner ist #9"));
        List<String> oppEn = SmartScenarioEngine.opponentResponse(solution, solution);
        assertTrue(oppEn.get(0).startsWith("Opponent shape in the authored solution:"));

        SmartScenarioEngine.Evaluation evalDe =
                SmartScenarioEngine.evaluate(solution, solution, true);
        assertTrue(evalDe.lines.get(0).contains("2 von 2 deiner Marker"));
        assertTrue(evalDe.lines.get(2).contains("keine Behauptung"));
        assertTrue(SmartScenarioEngine.evaluate(solution, null, true).lines.get(0)
                .startsWith("Noch nichts zu vergleichen"));
        assertTrue(SmartScenarioEngine.evaluate(solution, null).lines.get(0)
                .startsWith("Nothing to compare yet"));
    }

    @Test public void decisionQuestionLocalisesPhaseNameAndOptions() {
        SmartScenarioEngine.Template template = new SmartScenarioEngine.Template(
                "High press & win (2 phases)",
                Arrays.asList(phase("Press trigger — striker curves onto CB")));
        SmartScenarioEngine.DecisionQuestion de =
                SmartScenarioEngine.decisionQuestion(template, 0, true);
        assertTrue(de.question, de.question.contains("Pressingauslöser"));
        assertTrue(de.question, de.question.endsWith("was machst du?"));
        assertEquals("Pass zu (70,20)", de.options.get(0));
        assertEquals("Lauf zu (85,40)", de.options.get(1));
        assertTrue(de.cues.get(0).startsWith("Deine Marker nach Drittel:"));
        assertTrue(de.cues.get(2).contains("2 Pfeile und 2 Hütchen"));
        assertTrue(de.feedback.get(0).contains("Drittel bei (70,20)"));
        assertTrue(de.feedback.get(0).contains("Nächster Gegner ist #9"));

        SmartScenarioEngine.DecisionQuestion en =
                SmartScenarioEngine.decisionQuestion(template, 0);
        assertTrue(en.question.contains("Press trigger — striker curves onto CB"));
        assertEquals("Pass to (70,20)", en.options.get(0));
        assertEquals("Run to (85,40)", en.options.get(1));

        SmartScenarioEngine.Template hold = new SmartScenarioEngine.Template("Hold it",
                Arrays.asList(new SmartScenarioEngine.Phase("Hold",
                        Collections.<SmartScenarioEngine.Marker>emptyList(),
                        Collections.<SmartScenarioEngine.Marker>emptyList(),
                        Collections.<SmartScenarioEngine.Arrow>emptyList(), 0)));
        SmartScenarioEngine.DecisionQuestion holdDe =
                SmartScenarioEngine.decisionQuestion(hold, 0, true);
        assertEquals("Form halten", holdDe.options.get(0));
        assertTrue(holdDe.feedback.get(0).startsWith("Kein autorisierter Pfeil"));
        assertTrue(holdDe.cues.get(2).contains("0 Pfeile"));
        assertEquals("Hold the shape",
                SmartScenarioEngine.decisionQuestion(hold, 0).options.get(0));
    }

    @Test public void planCoverageSpeaksGermanAndLabelsThemes() {
        SmartScenarioEngine.Match match = new SmartScenarioEngine.Match(
                new SmartScenarioEngine.Template("Low block & counter (2 phases)",
                        Collections.<SmartScenarioEngine.Phase>emptyList()),
                Arrays.asList("counter-attack", "compactness"));
        List<String> de = SmartScenarioEngine.planCoverage(match,
                Arrays.asList("counter"), true);
        assertTrue(de.toString(), de.get(0).startsWith("Dein Plan deckt ab:"));
        assertTrue(de.toString(), de.get(0).contains("· Konter"));
        assertTrue(de.toString(), de.get(1).contains("'Kompaktheit'"));
        List<String> en = SmartScenarioEngine.planCoverage(match,
                Arrays.asList("counter"));
        assertTrue(en.get(0).startsWith("Your plan covers:"));
        assertTrue(en.get(0).contains("· counter-attack"));
    }
}
