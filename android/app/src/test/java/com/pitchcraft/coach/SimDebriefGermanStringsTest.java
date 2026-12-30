package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * German parity for the simulator debrief + calibration honesty surface
 * (27 Dec 2026): the German twin must carry identical scores and identical
 * numbers to the English one, with genuinely different text — no English
 * surface leaking into German mode, no claim drifting in translation.
 * Behaviour assertions only, no exact-string pins.
 */
public class SimDebriefGermanStringsTest {

    private static List<String> numbers(String text) {
        List<String> out = new ArrayList<>();
        // German text writes decimals with a comma (25,3); normalise
        // so the twin comparison checks values, not punctuation.
        Matcher m = Pattern.compile("\\d+(?:[.,]\\d+)?").matcher(text);
        while (m.find()) out.add(m.group().replace(',', '.'));
        return out;
    }

    @Test public void debriefGermanTwinKeepsScoresAndNumbers() {
        SimModelDebrief.Debrief en = SimModelDebrief.build(null, null, false);
        SimModelDebrief.Debrief de = SimModelDebrief.build(null, null, true);
        assertEquals(en.reads.size(), de.reads.size());
        assertEquals(en.shotsFor, de.shotsFor);
        assertEquals(en.shotsAgainst, de.shotsAgainst);
        assertEquals(en.averageScore(), de.averageScore(), 0.0);
        for (int i = 0; i < en.reads.size(); i++) {
            SimModelDebrief.Read a = en.reads.get(i);
            SimModelDebrief.Read b = de.reads.get(i);
            assertEquals(a.score, b.score, 0.0);
            assertNotEquals(a.title, b.title);
            assertNotEquals(a.evidence, b.evidence);
            assertEquals(numbers(a.evidence), numbers(b.evidence));
            assertTrue(b.evidence.length() > 40);
        }
        assertNotEquals(en.coachKChallenge, de.coachKChallenge);
        assertNotEquals(en.caption, de.caption);
        assertEquals(numbers(en.caption), numbers(de.caption));
        // Default build stays English (owner decision: English default).
        assertEquals(en.caption, SimModelDebrief.build(null, null).caption);
    }

    @Test public void modelNotesGermanTwinKeepsClaimsAndNumbers() {
        List<String> en = SimCalibration.modelNotes(false);
        List<String> de = SimCalibration.modelNotes(true);
        assertEquals(en.size(), de.size());
        for (int i = 0; i < en.size(); i++) {
            assertNotEquals(en.get(i), de.get(i));
            assertEquals(numbers(en.get(i)), numbers(de.get(i)));
            assertTrue(de.get(i).length() > 30);
        }
        assertEquals(SimCalibration.modelNotes(), en);
        assertNotEquals(SimCalibration.calibrationCaption(false),
                SimCalibration.calibrationCaption(true));
        assertEquals(numbers(SimCalibration.calibrationCaption(false)),
                numbers(SimCalibration.calibrationCaption(true)));
    }

    // ---- MatchSimulatorDebrief loop texts (german-debrief) ----

    private static MatchSimulatorDebrief.Audit auditWith(String trigger, String action,
                                                         String text) {
        MatchSimulatorDebrief.Audit audit = new MatchSimulatorDebrief.Audit();
        MatchSimulatorDebrief.PrincipleFinding finding =
                new MatchSimulatorDebrief.PrincipleFinding("defend", trigger, action, text,
                        MatchSimulatorDebrief.FindingStatus.EXPOSED, "", 1, 0, false);
        audit.findings.add(finding);
        audit.exploited = finding;
        return audit;
    }

    private static List<SimEvent> secondHalfEvents() {
        List<SimEvent> events = new ArrayList<>();
        events.add(new SimEvent(50, SimEvent.TYPE_TRIGGER, "us", "", 60, 30));
        events.add(new SimEvent(55, SimEvent.TYPE_TRIGGER, "them", "", 40, 30));
        events.add(new SimEvent(60, SimEvent.TYPE_EXPOSURE, "them", "", 50, 30));
        events.add(new SimEvent(65, SimEvent.TYPE_CHANCE, "us", "", 80, 30));
        events.add(new SimEvent(70, SimEvent.TYPE_CHANCE, "them", "", 20, 30));
        events.add(new SimEvent(78, SimEvent.TYPE_GOAL, "us", "", 90, 30));
        return events;
    }

    @Test public void debriefPrincipleGermanTwinKeepsScoreForEveryAction() {
        String obsEn = MatchSimulatorDebrief.buildObservation(
                null, secondHalfEvents(), 1.4, 0.8, false);
        String obsDe = MatchSimulatorDebrief.buildObservation(
                null, secondHalfEvents(), 1.4, 0.8, true);
        FeedbackRubric rubric = new FeedbackRubric(null, false);
        for (int i = 0; i < GameLabEngine.ACTIONS.length; i++) {
            String action = GameLabEngine.ACTIONS[i];
            MatchSimulatorDebrief.Audit audit = auditWith("backPass", action,
                    GameLabCopy.principleText(
                            new GameLabEngine.Principle("backPass", action), false));
            String en = MatchSimulatorDebrief.buildPrinciple(audit, false);
            String de = MatchSimulatorDebrief.buildPrinciple(audit, true);
            // Default stays English, byte-identical to the explicit English twin.
            assertEquals(en, MatchSimulatorDebrief.buildPrinciple(audit));
            assertNotEquals(en, de);
            assertTrue(de.contains(GameLabEngine.actionText(i, true)));
            assertEquals(numbers(en), numbers(de));
            // Stored evidence scores the same in German mode as in English.
            assertEquals(rubric.score(obsEn, "", "", en).principle,
                    rubric.score(obsDe, "", "", de).principle);
        }
    }

    @Test public void debriefObservationAndFalsificationGermanTwinsKeepScores() {
        String obsEn = MatchSimulatorDebrief.buildObservation(
                null, secondHalfEvents(), 1.4, 0.8, false);
        String obsDe = MatchSimulatorDebrief.buildObservation(
                null, secondHalfEvents(), 1.4, 0.8, true);
        assertNotEquals(obsEn, obsDe);
        assertEquals(numbers(obsEn), numbers(obsDe));
        FeedbackRubric rubric = new FeedbackRubric(null, false);
        assertEquals(rubric.score(obsEn, "", "", "").observation,
                rubric.score(obsDe, "", "", "").observation);

        // No test stated: the absence line differs but scores the same.
        String absentEn = MatchSimulatorDebrief.buildFalsification("", false);
        String absentDe = MatchSimulatorDebrief.buildFalsification("", true);
        assertNotEquals(absentEn, absentDe);
        assertEquals(rubric.score(obsEn, "", absentEn, "").falsification,
                rubric.score(obsDe, "", absentDe, "").falsification);

        // A stated test is quoted verbatim in either language and scores the same.
        String statedEn = MatchSimulatorDebrief.buildFalsification(
                "Wrong if they play through us 3 times, count the line breaks.", false);
        String statedDe = MatchSimulatorDebrief.buildFalsification(
                "Falsch, wenn sie 3-mal durch uns spielen, zähle die Linienbrüche.", true);
        // The quoted test keeps its stated count in either language.
        assertEquals(numbers(statedEn), numbers(statedDe));
        assertFalse(numbers(statedEn).isEmpty());
        assertTrue(statedDe.length() > absentDe.length());
        assertEquals(rubric.score(obsEn, "", statedEn, "").falsification,
                rubric.score(obsDe, "", statedDe, "").falsification);
    }

    @Test public void debriefNoPrincipleAndSyntheticFindingsGermanTwinsKeepScores() {
        String obsEn = MatchSimulatorDebrief.buildObservation(
                null, secondHalfEvents(), 1.4, 0.8, false);
        String obsDe = MatchSimulatorDebrief.buildObservation(
                null, secondHalfEvents(), 1.4, 0.8, true);
        FeedbackRubric rubric = new FeedbackRubric(null, false);

        MatchSimulatorDebrief.Audit empty = new MatchSimulatorDebrief.Audit();
        String noneEn = MatchSimulatorDebrief.buildPrinciple(empty, false);
        String noneDe = MatchSimulatorDebrief.buildPrinciple(empty, true);
        assertNotEquals(noneEn, noneDe);
        assertEquals(rubric.score(obsEn, "", "", noneEn).principle,
                rubric.score(obsDe, "", "", noneDe).principle);

        MatchSimulatorDebrief.Audit missingCover = auditWith("", "restDefence",
                "Rest defence is not in the model.");
        String coverEn = MatchSimulatorDebrief.buildPrinciple(missingCover, false);
        String coverDe = MatchSimulatorDebrief.buildPrinciple(missingCover, true);
        assertNotEquals(coverEn, coverDe);
        assertEquals(rubric.score(obsEn, "", "", coverEn).principle,
                rubric.score(obsDe, "", "", coverDe).principle);

        String contextEn = MatchSimulatorDebrief.buildExerciseContext(null, "cup", false);
        String contextDe = MatchSimulatorDebrief.buildExerciseContext(null, "cup", true);
        assertNotEquals(contextEn, contextDe);
        assertEquals(numbers(contextEn), numbers(contextDe));
        assertEquals(contextEn, MatchSimulatorDebrief.buildExerciseContext(null, "cup"));
    }

    // ---- Principle audit evidence / adaptations (german-principle) ----

    @Test public void auditEvidenceGermanTwinKeepsStatusesCountsAndNumbers() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        model.add("defend", "backPass", "press");
        model.add("defend", "backPass", "restDefence");
        model.add("attack", "backPass", "counterPress");
        model.add("defend", "backPass", "dropBlock");
        model.add("attack", "backPass", "switchPlay");
        MatchState fin = new MatchState(90, 1, 1, 0, 0, 0, 0, "4-3-3", model,
                MatchSimulatorEngine.defaultProfile("highPress"), 3, 7L);
        List<SimEvent> events = new ArrayList<>();
        events.add(new SimEvent(50, SimEvent.TYPE_SETPIECE, "us", "", 60, 30));
        events.add(new SimEvent(55, SimEvent.TYPE_SETPIECE, "them", "", 40, 30));
        MatchSimulatorDebrief.Audit en = MatchSimulatorDebrief.audit(
                fin, new ArrayList<SimStretch>(), new ArrayList<SimDecision>(),
                events, false);
        MatchSimulatorDebrief.Audit de = MatchSimulatorDebrief.audit(
                fin, new ArrayList<SimStretch>(), new ArrayList<SimDecision>(),
                events, true);
        // Default audit stays English, identical to the explicit English twin.
        MatchSimulatorDebrief.Audit def = MatchSimulatorDebrief.audit(
                fin, new ArrayList<SimStretch>(), new ArrayList<SimDecision>(), events);
        assertEquals(en.findings.size(), de.findings.size());
        assertTrue(en.findings.size() >= 5);
        for (int i = 0; i < en.findings.size(); i++) {
            MatchSimulatorDebrief.PrincipleFinding a = en.findings.get(i);
            MatchSimulatorDebrief.PrincipleFinding b = de.findings.get(i);
            assertEquals(a.status, b.status);
            assertEquals(a.exposureCount, b.exposureCount);
            assertEquals(a.executedCount, b.executedCount);
            assertEquals(a.paperFlagged, b.paperFlagged);
            assertEquals(a.text, def.findings.get(i).text);
            assertEquals(a.evidence, def.findings.get(i).evidence);
            assertNotEquals(a.text, b.text);
            assertNotEquals(a.evidence, b.evidence);
            assertEquals(numbers(a.evidence), numbers(b.evidence));
            assertTrue(b.evidence.length() > 20);
        }
        assertEquals(en.adaptations.size(), de.adaptations.size());
    }

    @Test public void auditTextBuildersGermanTwinsKeepNumbers() {
        String[][] pairs = {
            {MatchSimulatorDebriefAuditText.adaptationGoneLong(1, false),
             MatchSimulatorDebriefAuditText.adaptationGoneLong(1, true)},
            {MatchSimulatorDebriefAuditText.adaptationGoneLong(3, false),
             MatchSimulatorDebriefAuditText.adaptationGoneLong(3, true)},
            {MatchSimulatorDebriefAuditText.adaptationPinning(2, false),
             MatchSimulatorDebriefAuditText.adaptationPinning(2, true)},
            {MatchSimulatorDebriefAuditText.adaptationDownToTen(false),
             MatchSimulatorDebriefAuditText.adaptationDownToTen(true)},
            {MatchSimulatorDebriefAuditText.adaptationRestDefenceInstructions(2, false),
             MatchSimulatorDebriefAuditText.adaptationRestDefenceInstructions(2, true)},
            {MatchSimulatorDebriefAuditText.pressHeld("backPass", 1, false),
             MatchSimulatorDebriefAuditText.pressHeld("backPass", 1, true)},
            {MatchSimulatorDebriefAuditText.pressHeld("backPass", 4, false),
             MatchSimulatorDebriefAuditText.pressHeld("backPass", 4, true)},
            {MatchSimulatorDebriefAuditText.pressExposed("backPass", true, false),
             MatchSimulatorDebriefAuditText.pressExposed("backPass", true, true)},
            {MatchSimulatorDebriefAuditText.pressExposed("backPass", false, false),
             MatchSimulatorDebriefAuditText.pressExposed("backPass", false, true)},
            {MatchSimulatorDebriefAuditText.pressNotTested(false),
             MatchSimulatorDebriefAuditText.pressNotTested(true)},
            {MatchSimulatorDebriefAuditText.restDefenceExposed(1, 0, false),
             MatchSimulatorDebriefAuditText.restDefenceExposed(1, 0, true)},
            {MatchSimulatorDebriefAuditText.restDefenceExposed(3, 2, false),
             MatchSimulatorDebriefAuditText.restDefenceExposed(3, 2, true)},
            {MatchSimulatorDebriefAuditText.restDefenceHeld(1, false),
             MatchSimulatorDebriefAuditText.restDefenceHeld(1, true)},
            {MatchSimulatorDebriefAuditText.restDefenceHeld(5, false),
             MatchSimulatorDebriefAuditText.restDefenceHeld(5, true)},
            {MatchSimulatorDebriefAuditText.restDefenceNotTested(false),
             MatchSimulatorDebriefAuditText.restDefenceNotTested(true)},
            {MatchSimulatorDebriefAuditText.counterPressNoCoverExposed(2, false),
             MatchSimulatorDebriefAuditText.counterPressNoCoverExposed(2, true)},
            {MatchSimulatorDebriefAuditText.counterPressNoCoverNotTested(false),
             MatchSimulatorDebriefAuditText.counterPressNoCoverNotTested(true)},
            {MatchSimulatorDebriefAuditText.counterPressCover(1, false),
             MatchSimulatorDebriefAuditText.counterPressCover(1, true)},
            {MatchSimulatorDebriefAuditText.dropBlockExposed(1, false),
             MatchSimulatorDebriefAuditText.dropBlockExposed(1, true)},
            {MatchSimulatorDebriefAuditText.dropBlockHeld(3, false),
             MatchSimulatorDebriefAuditText.dropBlockHeld(3, true)},
            {MatchSimulatorDebriefAuditText.dropBlockNotTested(false),
             MatchSimulatorDebriefAuditText.dropBlockNotTested(true)},
            {MatchSimulatorDebriefAuditText.otherNotTested(false),
             MatchSimulatorDebriefAuditText.otherNotTested(true)},
            {MatchSimulatorDebriefAuditText.missingCoverText(false),
             MatchSimulatorDebriefAuditText.missingCoverText(true)},
            {MatchSimulatorDebriefAuditText.missingCoverExposed(2, false),
             MatchSimulatorDebriefAuditText.missingCoverExposed(2, true)},
            {MatchSimulatorDebriefAuditText.missingCoverNotTested(false),
             MatchSimulatorDebriefAuditText.missingCoverNotTested(true)},
            {MatchSimulatorDebriefAuditText.coverRoleExposed(2, false),
             MatchSimulatorDebriefAuditText.coverRoleExposed(2, true)},
            {MatchSimulatorDebriefAuditText.coverRoleHeld(1, false),
             MatchSimulatorDebriefAuditText.coverRoleHeld(1, true)},
            {MatchSimulatorDebriefAuditText.coverRoleNotTested(false),
             MatchSimulatorDebriefAuditText.coverRoleNotTested(true)},
            {MatchSimulatorDebriefAuditText.setPiecesText(false),
             MatchSimulatorDebriefAuditText.setPiecesText(true)},
            {MatchSimulatorDebriefAuditText.setPiecesEvidence(1, 2, false),
             MatchSimulatorDebriefAuditText.setPiecesEvidence(1, 2, true)},
            {MatchSimulatorDebriefAuditText.calibrationSub(2, 3, false),
             MatchSimulatorDebriefAuditText.calibrationSub(2, 3, true)},
        };
        for (String[] pair : pairs) {
            assertNotEquals(pair[0], pair[1]);
            assertEquals(numbers(pair[0]), numbers(pair[1]));
            assertTrue(pair[1].length() > 10);
        }
    }

    @Test public void scoreCalibrationAndChromeGermanTwinsKeepNumbers() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        MatchState fin = new MatchState(90, 2, 1, 0, 0, 0, 0, "4-3-3", model,
                MatchSimulatorEngine.defaultProfile("highPress"), 3, 7L);
        MatchSimulatorDebrief.Outcome outcome = new MatchSimulatorDebrief.Outcome(
                "m", "e", fin, null, null, null, null, null, false, "",
                "", "", "", "", null, null, "", 0, 0, 3, 3, null, null, null, null);
        assertEquals(outcome.scoreLine(), outcome.scoreLine(false));
        assertNotEquals(outcome.scoreLine(false), outcome.scoreLine(true));
        assertEquals(numbers(outcome.scoreLine(false)),
                numbers(outcome.scoreLine(true)));

        Calibration.Entry entry = new Calibration.Entry();
        entry.predicted = 75;
        entry.actual = 50;
        assertEquals(Calibration.report(entry), Calibration.report(entry, false));
        assertNotEquals(Calibration.report(entry, false), Calibration.report(entry, true));
        assertEquals(numbers(Calibration.report(entry, false)),
                numbers(Calibration.report(entry, true)));

        assertNotEquals(MatchSimulatorDebriefView.honestyLine(false),
                MatchSimulatorDebriefView.honestyLine(true));
        assertNotEquals(MatchSimulatorDebriefView.xgLabel(false),
                MatchSimulatorDebriefView.xgLabel(true));
        assertEquals(MatchSimulatorDebriefView.challengeLine(outcome),
                MatchSimulatorDebriefView.challengeLine(outcome, false));
        assertNotEquals(MatchSimulatorDebriefView.challengeLine(outcome, false),
                MatchSimulatorDebriefView.challengeLine(outcome, true));
        // Null debrief: improved / work-on stay empty in both languages.
        assertEquals(MatchSimulatorDebrief.improvedLines(null, null, false),
                MatchSimulatorDebrief.improvedLines(null, null, true));
        assertEquals(MatchSimulatorDebrief.workOnLines(null, false),
                MatchSimulatorDebrief.workOnLines(null, true));
    }
}
