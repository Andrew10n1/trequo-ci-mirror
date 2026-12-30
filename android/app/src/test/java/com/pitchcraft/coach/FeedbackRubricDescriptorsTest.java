package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/**
 * Lane 6 deepening (rubric descriptors and calibration), feedback loop, 2026-12-03.
 * Plain JVM, no Android classes. Written, not run: no compile / test / device / CI is
 * possible in this environment.
 */
public class FeedbackRubricDescriptorsTest {

    private static FeedbackRubric.RubricResult result(int obs, int inter, int fals, int prin) {
        return new FeedbackRubric.RubricResult(obs, inter, fals, prin,
                "obs note", "inter note", "fals note", "prin note");
    }

    // ---- Bands ----

    @Test
    public void bandSplitsAtTwoFourSixEight() {
        assertEquals(0, FeedbackRubricDescriptors.band(0));
        assertEquals(0, FeedbackRubricDescriptors.band(2));
        assertEquals(1, FeedbackRubricDescriptors.band(3));
        assertEquals(1, FeedbackRubricDescriptors.band(4));
        assertEquals(2, FeedbackRubricDescriptors.band(5));
        assertEquals(2, FeedbackRubricDescriptors.band(6));
        assertEquals(3, FeedbackRubricDescriptors.band(7));
        assertEquals(3, FeedbackRubricDescriptors.band(8));
        assertEquals(4, FeedbackRubricDescriptors.band(9));
        assertEquals(4, FeedbackRubricDescriptors.band(10));
    }

    @Test
    public void describeSaysWhatTheScoreMeansPerAxis() {
        // A 1 on observation is a missing detail; a 1 on falsification is a missing test.
        String obs = FeedbackRubricDescriptors.describe("observation", 1);
        assertTrue(obs.contains("Nothing stated that could be checked"));
        String fals = FeedbackRubricDescriptors.describe("falsification", 1);
        assertTrue(fals.contains("No test named"));
        assertFalse(obs.equals(fals));
        // Top band: precision, not praise.
        assertTrue(FeedbackRubricDescriptors.describe("observation", 10).contains("minute, count, side and zone"));
        assertTrue(FeedbackRubricDescriptors.describe("principle", 10).contains("team's model"));
        // Unknown axis and out-of-range scores stay safe.
        assertEquals("", FeedbackRubricDescriptors.describe("mastery", 8));
        assertEquals(FeedbackRubricDescriptors.describe("observation", 0),
                FeedbackRubricDescriptors.describe("observation", -5));
        assertEquals(FeedbackRubricDescriptors.describe("observation", 10),
                FeedbackRubricDescriptors.describe("observation", 99));
    }

    @Test
    public void describeNeverBlamesTheLearner() {
        for (String axis : new String[]{"observation", "interpretation", "falsification", "principle"}) {
            for (int score = 0; score <= 10; score++) {
                String text = FeedbackRubricDescriptors.describe(axis, score);
                assertFalse("descriptor blames the learner: " + text,
                        text.toLowerCase().contains("you are weak"));
                assertFalse("descriptor blames the learner: " + text,
                        text.toLowerCase().contains("you fail"));
            }
        }
    }

    // ---- Calibration ----

    @Test
    public void calibrationSaysWhatGoodLooksLikePerType() {
        FeedbackRubricDescriptors.Calibration decision = FeedbackRubricDescriptors.calibrationFor(
                FeedbackRubricDescriptors.ExerciseType.DECISION);
        assertTrue(decision.goodLooksLike.contains("test that would overturn it"));
        assertTrue(decision.goodLooksLike.contains("guess"));

        FeedbackRubricDescriptors.Calibration quiz = FeedbackRubricDescriptors.calibrationFor(
                FeedbackRubricDescriptors.ExerciseType.KNOWLEDGE_CHECK);
        assertTrue(quiz.goodLooksLike.contains("right answer plus the reason"));
        assertTrue(quiz.goodLooksLike.contains("one line"));
        assertTrue(quiz.goodLooksLike.contains("wrong if"));

        FeedbackRubricDescriptors.Calibration review = FeedbackRubricDescriptors.calibrationFor(
                FeedbackRubricDescriptors.ExerciseType.MATCH_REVIEW);
        assertTrue(review.goodLooksLike.contains("counts and thirds"));

        FeedbackRubricDescriptors.Calibration debrief = FeedbackRubricDescriptors.calibrationFor(
                FeedbackRubricDescriptors.ExerciseType.SESSION_DEBRIEF);
        assertTrue(debrief.goodLooksLike.contains("what changed since the last session"));

        FeedbackRubricDescriptors.Calibration track = FeedbackRubricDescriptors.calibrationFor(
                FeedbackRubricDescriptors.ExerciseType.TRACK);
        assertTrue(track.goodLooksLike.contains("pattern across attempts"));
    }

    @Test
    public void calibrationEmphasisDiffersWhereTheBarDiffers() {
        // Falsification: a decision lives on it; a knowledge check needs one line only.
        String decisionFals = FeedbackRubricDescriptors.axisEmphasis(
                FeedbackRubricDescriptors.ExerciseType.DECISION, "falsification");
        String quizFals = FeedbackRubricDescriptors.axisEmphasis(
                FeedbackRubricDescriptors.ExerciseType.KNOWLEDGE_CHECK, "falsification");
        assertTrue(decisionFals.contains("decides whether the decision is a call or a guess"));
        assertTrue(quizFals.contains("one line only"));
        assertFalse(decisionFals.equals(quizFals));
        // Unknown axis and null type stay safe.
        assertEquals("", FeedbackRubricDescriptors.axisEmphasis(
                FeedbackRubricDescriptors.ExerciseType.DECISION, "mastery"));
        assertNotNull(FeedbackRubricDescriptors.calibrationFor(null));
    }

    // ---- Calibrated notes ----

    @Test
    public void calibratedNotesKeepTheScorersNoteAndAddTheReading() {
        FeedbackRubric.RubricResult r = result(9, 4, 2, 7);
        String[] notes = FeedbackRubricDescriptors.calibratedNotes(
                r, FeedbackRubricDescriptors.ExerciseType.DECISION);
        assertEquals(4, notes.length);
        // Observation 9: scorer note kept, top-band meaning added, decision emphasis added.
        assertTrue(notes[0].startsWith("obs note"));
        assertTrue(notes[0].contains("minute, count, side and zone"));
        assertTrue(notes[0].contains("Next time:"));
        // Interpretation 4: untied claim, decision emphasis asks for the alternative.
        assertTrue(notes[1].contains("untied to the observation"));
        assertTrue(notes[1].contains("alternative named"));
        // Falsification 2: no test named, decision emphasis says this axis decides.
        assertTrue(notes[2].contains("No test named"));
        assertTrue(notes[2].contains("call or a guess"));
        // Principle 7: tied to the situation, decision emphasis asks for the model.
        assertTrue(notes[3].contains("tied to the situation"));
    }

    @Test
    public void calibratedNotesUseTheTypeReadingNotTheGenericOne() {
        FeedbackRubric.RubricResult r = result(5, 5, 5, 5);
        String[] quiz = FeedbackRubricDescriptors.calibratedNotes(
                r, FeedbackRubricDescriptors.ExerciseType.KNOWLEDGE_CHECK);
        String[] decision = FeedbackRubricDescriptors.calibratedNotes(
                r, FeedbackRubricDescriptors.ExerciseType.DECISION);
        // Same scores, same band meanings — but a different "next time" per type.
        assertTrue(quiz[2].contains("one line only"));
        assertTrue(decision[2].contains("call or a guess"));
        assertFalse(quiz[2].equals(decision[2]));
    }

    @Test
    public void calibratedNotesTolerateNullResult() {
        String[] notes = FeedbackRubricDescriptors.calibratedNotes(
                null, FeedbackRubricDescriptors.ExerciseType.DECISION);
        assertEquals(4, notes.length);
        for (String note : notes) assertEquals("", note);
    }

    @Test
    public void germanCopyCoversEveryBandTypeAndNoteAndEnglishDelegatesUnchanged() {
        String[] axes = {"observation", "interpretation", "falsification", "principle"};
        for (String axis : axes) {
            for (int score = 0; score <= 10; score++) {
                String en = FeedbackRubricDescriptors.describe(axis, score);
                String de = FeedbackRubricDescriptors.describe(axis, score, true);
                assertTrue(de.length() > 20 && !de.equals(en));
                assertEquals(en, FeedbackRubricDescriptors.describe(axis, score, false));
            }
        }
        for (FeedbackRubricDescriptors.ExerciseType type
                : FeedbackRubricDescriptors.ExerciseType.values()) {
            FeedbackRubricDescriptors.Calibration en =
                    FeedbackRubricDescriptors.calibrationFor(type);
            FeedbackRubricDescriptors.Calibration de =
                    FeedbackRubricDescriptors.calibrationFor(type, true);
            assertTrue(de.goodLooksLike.length() > 20
                    && !de.goodLooksLike.equals(en.goodLooksLike));
            assertEquals(4, de.axisEmphasis.length);
            for (int i = 0; i < 4; i++) {
                assertTrue(de.axisEmphasis[i].length() > 10
                        && !de.axisEmphasis[i].equals(en.axisEmphasis[i]));
                assertEquals(en.axisEmphasis[i],
                        FeedbackRubricDescriptors.axisEmphasis(type, axes[i]));
                assertEquals(de.axisEmphasis[i],
                        FeedbackRubricDescriptors.axisEmphasis(type, axes[i], true));
            }
            String[] deNotes = FeedbackRubricDescriptors.calibratedNotes(result(9, 4, 2, 7), type, true);
            String[] enNotes = FeedbackRubricDescriptors.calibratedNotes(result(9, 4, 2, 7), type);
            for (int i = 0; i < 4; i++) assertTrue(!deNotes[i].equals(enNotes[i]));
        }
        // German answers score through German markers and get German notes;
        // the same shape in English keeps the original notes and scores.
        FeedbackRubric deRubric = new FeedbackRubric(null, true);
        FeedbackRubric.RubricResult de = deRubric.score(
                "In Minute 62 spielte unser Flügelspieler eine Flanke in den Strafraum, 3 Schüsse.",
                "Das deutet darauf hin, dass unsere Flanke den Strafraum erreichte, könnte aber Zufall sein.",
                "Falsch, wenn die nächsten 5 Flanken keinen Schuss erzeugen; zähle sie.",
                "Unser Prinzip: breit angreifen und den Strafraum besetzen, wir wollen kompakt absichern.");
        FeedbackRubric.RubricResult en = new FeedbackRubric(null, false).score(
                "In minute 62 our winger crossed into the box, 3 shots.",
                "This suggests our winger crossed into the box, but could be chance.",
                "Wrong if the next 5 crosses produce no shot; count them.",
                "Our principle: attack wide and occupy the box, we aim to stay compact.");
        assertTrue(de.observation >= 7 && de.interpretation >= 7
                && de.falsification >= 8 && de.principle >= 7);
        assertTrue(de.passed() == en.passed());
        assertTrue(!de.observationNote.equals(en.observationNote)
                && !de.interpretationNote.equals(en.interpretationNote)
                && !de.falsificationNote.equals(en.falsificationNote)
                && !de.principleNote.equals(en.principleNote));
        FeedbackRubric.RubricResult emptyDe = deRubric.score("", "", "", "");
        FeedbackRubric.RubricResult emptyEn = new FeedbackRubric(null, false).score("", "", "", "");
        assertTrue(emptyDe.observation == 0 && !emptyDe.observationNote.equals(emptyEn.observationNote));
        assertTrue(!FeedbackRubric.feedbackLine(de, true).equals(FeedbackRubric.feedbackLine(de)));
        assertEquals(FeedbackRubric.feedbackLine(de), FeedbackRubric.feedbackLine(de, false));
        // Axis labels and captions differ in German, English tables untouched.
        for (int i = 0; i < 4; i++) {
            assertTrue(!FeedbackRubricView.AXIS_LABELS_DE[i].equals(FeedbackRubricView.AXIS_LABELS[i]));
            assertTrue(!SessionDebrief.labelFor(i, true).equals(SessionDebrief.label(i)));
            assertTrue(!TrackFeedback.labelFor(axes[i], true).equals(TrackFeedback.label(axes[i])));
            assertTrue(!TrackFeedback.shortLabelFor(axes[i], true).equals(TrackFeedback.shortLabel(axes[i])));
            assertTrue(!FeedbackLoop.RubricVisual.labelFor(i, true)
                    .equals(FeedbackLoop.RubricVisual.labelFor(i, false)));
        }
        assertTrue(!FeedbackRubricView.captionFor(true).equals(FeedbackRubricView.captionFor(false)));
        assertEquals(FeedbackRubricView.CAPTION, FeedbackRubricView.captionFor(false));
        assertTrue(!SessionDebrief.improvementBarFor(0, 4, true)
                .equals(SessionDebrief.improvementBarFor(0, 4)));
    }
}
