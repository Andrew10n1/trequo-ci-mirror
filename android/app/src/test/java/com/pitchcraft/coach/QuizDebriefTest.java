package com.pitchcraft.coach;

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
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;

/** Quiz debrief: authored vs generic misconceptions, confident errors, retries, summary. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class QuizDebriefTest {

    private static final class MapStore implements KeyValueStore {
        final HashMap<String, String> map = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { map.put(key, value); }
    }

    private static JSONObject question() throws Exception {
        return new JSONObject()
                .put("q", "When do you trigger the press?")
                .put("opts", new JSONArray()
                        .put("On any forward pass")
                        .put("On a loose touch toward the touchline")
                        .put("Never, stay in shape"))
                .put("correct", 1)
                .put("why", "A loose touch toward the touchline removes the receiver's options.");
    }

    @Test public void wrongWithoutAuthoredNoteDegradesToLabelledGeneric() throws Exception {
        QuizDebrief.Debrief d = QuizDebrief.debrief(question(), 0, 0, null);
        assertNotNull(d);
        assertFalse(d.correct);
        assertEquals(QuizDebrief.SOURCE_GENERIC, d.misconceptionSource);
        assertTrue(d.misconception.contains("none is invented"));
        assertTrue(d.headline.contains("loose touch toward the touchline"));
        assertTrue(d.lines.toString().contains("Correct reasoning:"));
    }

    @Test public void authoredDistractorNoteIsUsedAndLabelled() throws Exception {
        JSONObject q = question().put("distractorNotes", new JSONArray()
                .put("Pressing on any forward pass assumes effort equals timing.")
                .put(JSONObject.NULL)
                .put("Staying in shape assumes passivity is control."));
        QuizDebrief.Debrief d = QuizDebrief.debrief(q, 0, ConfidenceCalibration.FAIRLY_SURE, null);
        assertEquals(QuizDebrief.SOURCE_AUTHORED, d.misconceptionSource);
        assertTrue(d.lines.toString().contains("authored misconception"));
        assertTrue(d.lines.toString().contains("effort equals timing"));
    }

    @Test public void authoredObjectAndBankIdShapesResolve() throws Exception {
        JSONObject bank = new JSONObject().put("misconceptions", new JSONArray()
                .put(new JSONObject()
                        .put("id", "m-press")
                        .put("misconception", "A high press is always brave")));
        JSONObject byId = question().put("misconceptionIds", new JSONArray()
                .put("m-press").put("").put(""));
        assertEquals("A high press is always brave",
                QuizDebrief.authoredMisconception(byId, 0, bank));
        // Without the bank loaded, an id alone resolves to nothing — never a guessed name.
        assertEquals("", QuizDebrief.authoredMisconception(byId, 0, null));
        JSONObject byObject = question().put("optionWhy", new JSONArray()
                .put(new JSONObject().put("misconception", "Effort equals timing"))
                .put("").put(""));
        assertEquals("Effort equals timing", QuizDebrief.authoredMisconception(byObject, 0, null));
    }

    @Test public void confidentErrorIsFlaggedHighestValue() throws Exception {
        QuizDebrief.Debrief d = QuizDebrief.debrief(question(), 2,
                ConfidenceCalibration.CERTAIN, null);
        assertTrue(d.confidentError);
        assertTrue(d.lines.toString().contains("highest-value"));
    }

    @Test public void rightAnswerIsOneLinePlusWhyOthersFail() throws Exception {
        QuizDebrief.Debrief d = QuizDebrief.debrief(question(), 1,
                ConfidenceCalibration.GUESSING, null);
        assertTrue(d.correct);
        assertTrue(d.headline.startsWith("✓ Correct"));
        assertEquals(2, d.othersFail.size());
        assertTrue(d.othersFail.toString().contains("no authored note"));
        assertTrue(d.lines.toString().contains("recognition rather than recall"));
    }

    @Test public void unusableQuestionReturnsNull() throws Exception {
        assertNull(QuizDebrief.debrief(null, 0, 0, null));
        assertNull(QuizDebrief.debrief(new JSONObject().put("opts", new JSONArray().put("a")),
                0, 0, null));
    }

    @Test public void recordSchedulesDayScaleRetryAndSummaryCounts() throws Exception {
        MapStore store = new MapStore();
        long now = 2_000_000L;
        long due = QuizDebrief.record(store, "l1", 0, question(), 0,
                ConfidenceCalibration.CERTAIN, null, now);
        assertEquals(now + RetrievalRetry.RETRY_DELAY_MS, due);
        assertTrue(due - now > RetrievalRetry.DAY_MS);
        assertEquals(1, ConfidenceCalibration.count(store));
        List<String> summary = QuizDebrief.summary(store, "l1", now);
        String joined = summary.toString();
        assertTrue(joined.contains("0 of 1 right"));
        assertTrue(joined.contains("confident error"));
        assertTrue(joined.contains("retry scheduled for tomorrow"));
        assertTrue(joined.contains("labelled generic"));
    }

    @Test public void freshRightAnswerClearsRetrySameDayPracticeDoesNot() throws Exception {
        MapStore store = new MapStore();
        long now = 3_000_000L;
        QuizDebrief.record(store, "l1", 0, question(), 0, 0, null, now);
        // Same-day right answer is practice: the retry stays.
        QuizDebrief.record(store, "l1", 0, question(), 1, 0, null, now + 60_000L);
        assertTrue(RetrievalRetry.dueAt(store, "l1#q0") > 0);
        // A fresh first attempt after the due time clears it. Re-miss first to restore entry
        // timing, then answer right past the due time.
        long missAt = now + RetrievalRetry.RETRY_DELAY_MS;
        QuizDebrief.record(store, "l1", 0, question(), 0, 0, null, missAt);
        long freshAt = missAt + RetrievalRetry.RETRY_DELAY_MS;
        QuizDebrief.record(store, "l1", 0, question(), 1, 0, null, freshAt);
        assertEquals(0L, RetrievalRetry.dueAt(store, "l1#q0"));
    }

    @Test public void germanDebriefAndSummaryRouteChromeAndBankName() throws Exception {
        String deName = "Einsatz ist nicht Timing.";
        JSONObject bank = new JSONObject().put("misconceptions", new JSONArray().put(
                new JSONObject().put("id", "m-x").put("misconception", "Effort equals timing.")
                        .put("de", new JSONObject().put("misconception", deName))));
        JSONObject q = question().put("misconceptionId", "m-x");
        QuizDebrief.Debrief wrongDe = QuizDebrief.debrief(q, 0,
                ConfidenceCalibration.CERTAIN, bank, true);
        QuizDebrief.Debrief wrongEn = QuizDebrief.debrief(q, 0,
                ConfidenceCalibration.CERTAIN, bank, false);
        assertEquals(QuizDebrief.SOURCE_AUTHORED, wrongDe.misconceptionSource);
        assertEquals(deName, wrongDe.misconception);
        assertFalse(wrongDe.misconception.equals(wrongEn.misconception));
        assertFalse(wrongDe.headline.equals(wrongEn.headline));
        assertEquals(wrongEn.lines.size(), wrongDe.lines.size());
        for (int i = 0; i < wrongDe.lines.size(); i++) {
            assertFalse(wrongDe.lines.get(i).equals(wrongEn.lines.get(i)));
        }
        QuizDebrief.Debrief rightDe = QuizDebrief.debrief(question(), 1,
                ConfidenceCalibration.GUESSING, null, true);
        QuizDebrief.Debrief rightEn = QuizDebrief.debrief(question(), 1,
                ConfidenceCalibration.GUESSING, null, false);
        assertFalse(rightDe.headline.equals(rightEn.headline));
        assertEquals(rightEn.othersFail.size(), rightDe.othersFail.size());
        for (int i = 0; i < rightDe.othersFail.size(); i++) {
            assertFalse(rightDe.othersFail.get(i).equals(rightEn.othersFail.get(i)));
        }
        // English delegate is the german=false route.
        assertEquals(rightEn.headline,
                QuizDebrief.debrief(question(), 1, ConfidenceCalibration.GUESSING, null).headline);
        MapStore store = new MapStore();
        long now = 4_000_000L;
        QuizDebrief.record(store, "l1", 0, question(), 0,
                ConfidenceCalibration.CERTAIN, null, now);
        List<String> de = QuizDebrief.summary(store, "l1", now, true);
        List<String> en = QuizDebrief.summary(store, "l1", now, false);
        assertEquals(en.size(), de.size());
        for (int i = 0; i < de.size(); i++) assertFalse(de.get(i).equals(en.get(i)));
    }

    @Test public void summaryEmptyWhenNothingRecorded() {
        assertTrue(QuizDebrief.summary(new MapStore(), "l1", 0L).isEmpty());
    }
}
