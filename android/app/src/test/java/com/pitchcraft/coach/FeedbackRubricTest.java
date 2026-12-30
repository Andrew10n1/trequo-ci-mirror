package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lane C, 3 Dec 2026. Feedback-loop rubric: scoring cases, the record() evidence writes
 * (practice submission, portfolio.v1, radar input) and the four-axis rubric visual.
 * Not run: no compile, test, device or CI run is possible from this lane (see CONTRACT.md).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FeedbackRubricTest {
    /* Type-faithful test double, mirroring bugfix-p0-p1's MapStore: values keep their Java
       type, get() on an int-stored key drops it and returns the fallback (the production
       PitchCraftStore drop() behaviour), and getInt()/putInt() are typed. A string-only map
       cannot catch the J3 class — a string read of an int-stored key silently deletes it —
       so a regression test against it would prove nothing. */
    static final class MapStore implements KeyValueStore {
        final Map<String, Object> map = new HashMap<>();
        public String get(String key, String fallback) {
            Object v = map.get(key);
            if (v instanceof String) return (String) v;
            if (v != null) map.remove(key);
            return fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
        @Override public void putInt(String key, int value) { map.put(key, value); }
        @Override public int getInt(String key, int fallback) {
            Object v = map.get(key);
            if (v instanceof Integer) return (Integer) v;
            if (v instanceof String) {
                try { return Integer.parseInt(((String) v).trim()); } catch (NumberFormatException e) { return fallback; }
            }
            return fallback;
        }
    }

    private static final long NOW = 1_800_000_000_000L;

    private static final String STRONG_OBSERVATION =
            "In minute 78 our winger received the ball in the attacking third and passed inside "
                    + "while the opposition full-back stayed wide, and the cross came from the right.";
    private static final String STRONG_INTERPRETATION =
            "This suggests the wide overload was available, because the full-back stayed wide "
                    + "and the cross was the open option.";
    private static final String STRONG_FALSIFICATION =
            "If the next wide overload produces no cross in the first 15 minutes, this reading "
                    + "is wrong; count the crosses from the right.";
    private static final String STRONG_PRINCIPLE =
            "Our principle is to attack the wide overload: when the full-back stays wide, "
                    + "use the cross early.";

    private static FeedbackRubric.RubricResult strongResult(KeyValueStore store) {
        return new FeedbackRubric(store).score(STRONG_OBSERVATION, STRONG_INTERPRETATION,
                STRONG_FALSIFICATION, STRONG_PRINCIPLE);
    }

    @Test
    public void strongAnswerScoresHighOnAllFourAxes() {
        FeedbackRubric.RubricResult r = strongResult(new MapStore());
        assertTrue("observation " + r.observation, r.observation >= 7);
        assertTrue("interpretation " + r.interpretation, r.interpretation >= 7);
        assertTrue("falsification " + r.falsification, r.falsification >= 7);
        assertTrue("principle " + r.principle, r.principle >= 7);
        assertFalse(r.observationNote.isEmpty());
        assertFalse(r.interpretationNote.isEmpty());
        assertFalse(r.falsificationNote.isEmpty());
        assertFalse(r.principleNote.isEmpty());
        assertTrue(r.passed());
    }

    @Test
    public void noFalsificationScoresZeroOnThatAxisOnly() {
        FeedbackRubric.RubricResult r = new FeedbackRubric(new MapStore()).score(
                STRONG_OBSERVATION, STRONG_INTERPRETATION, "", STRONG_PRINCIPLE);
        assertEquals(0, r.falsification);
        assertTrue(r.falsificationNote.contains("No falsification"));
        assertTrue(r.observation >= 7);
        assertTrue(r.interpretation >= 7);
        assertTrue(r.principle >= 7);
        assertFalse("a missing falsification must fail the LearnHub bar", r.passed());
    }

    @Test
    public void causalClaimIsFlaggedOnObservation() {
        FeedbackRubric.RubricResult r = new FeedbackRubric(new MapStore()).score(
                "We lost the ball because the midfielder was lazy and caused the turnover.",
                STRONG_INTERPRETATION, STRONG_FALSIFICATION, STRONG_PRINCIPLE);
        assertTrue("causal observation must be capped, was " + r.observation, r.observation <= 4);
        assertTrue(r.observationNote.toLowerCase(java.util.Locale.ROOT).contains("cause"));
    }

    @Test
    public void blankOrNullAnswersScoreZeroWithoutCrashing() {
        FeedbackRubric.RubricResult r = new FeedbackRubric(new MapStore()).score(null, "", null, "");
        assertEquals(0, r.observation);
        assertEquals(0, r.interpretation);
        assertEquals(0, r.falsification);
        assertEquals(0, r.principle);
        assertFalse(r.passed());
    }

    @Test
    public void recordWritesSubmissionPortfolioAndRadarEvidence() throws Exception {
        MapStore store = new MapStore();
        FeedbackRubric rubric = new FeedbackRubric(store);
        FeedbackRubric.RubricResult result = strongResult(store);
        assertTrue(result.passed());
        rubric.record(result, "l1-1", "Training methodology");

        // 1. Assessed-practice submission in the exact shape LearnHub writes, with the loop axes
        //    mapped onto the practice-assessor keys AssessmentHistory reads.
        List<AssessmentHistory.Entry> entries =
                AssessmentHistory.collect(Arrays.asList("l1-1"), store, 10);
        assertEquals(1, entries.size());
        AssessmentHistory.Entry entry = entries.get(0);
        assertTrue(entry.passed);
        assertTrue(entry.hasScores);
        assertEquals(result.interpretation, entry.application, 0.001);
        assertEquals(result.principle, entry.specificity, 0.001);
        assertEquals(result.observation, entry.evidence, 0.001);
        assertEquals(result.falsification, entry.reflection, 0.001);
        assertTrue(entry.at > 0);

        // 2. Portfolio evidence counts move: one assessed attempt, one passed.
        PracticalPortfolio.Evidence ev =
                PracticalPortfolioStore.evidence(store, Arrays.asList("l1-1"), 0, 0, 0);
        assertEquals(1, ev.assessedAttempts);
        assertEquals(1, ev.passedAttempts);

        // 3. The scored exercise is stored inside portfolio.v1 with its domain and scores.
        PracticalPortfolio portfolio = new PracticalPortfolioStore(store).load();
        assertEquals(1, portfolio.scoredExerciseCount());
        PracticalPortfolio.RubricExercise exercise = portfolio.rubricExercises.get(0);
        assertEquals("l1-1", exercise.exerciseId);
        assertEquals("Training methodology", exercise.domain);
        assertEquals(result.observation, exercise.observation);
        assertEquals(result.interpretation, exercise.interpretation);
        assertEquals(result.falsification, exercise.falsification);
        assertEquals(result.principle, exercise.principle);
        assertTrue(exercise.passed);
        assertTrue(exercise.at > 0);

        // 4. A pass increments practice.<id>, exactly as LearnHub does — read back typed,
        //    since the key is stored as an int (a string read would drop it: J3, 4 Dec 2026).
        assertEquals(1, store.getInt("practice.l1-1", 0));

        // 5. Radar input: the competency model's Training methodology row now has evidence.
        //    The base code collects practice submissions by track id
        //    (DashboardCompetencyModel.build), so the track here is keyed by the exercise id.
        JSONArray lessons = new JSONArray();
        lessons.put(new JSONObject().put("id", "l1-1").put("name", "Pressing triggers"));
        JSONArray tracks = new JSONArray();
        tracks.put(new JSONObject().put("id", "l1-1").put("name", "Pressing").put("lessons", lessons));
        ProfileEvidence.Summary summary = ProfileEvidence.compute(tracks, store);
        DashboardCompetencyModel.Model model =
                DashboardCompetencyModel.build(new JSONArray(), summary, store, NOW);
        DashboardCompetencyModel.Row practiceRow = null;
        for (DashboardCompetencyModel.Row row : model.rows) {
            if ("Training methodology".equals(row.domain)) practiceRow = row;
        }
        assertNotNull("Training methodology row must exist", practiceRow);
        assertTrue("scored exercise must count as radar evidence", practiceRow.hasEvidence());
        assertTrue(practiceRow.evidence.contains("1 assessed practice attempts"));
        assertTrue("radar row must not present a score", !practiceRow.evidence.contains("/10"));
    }

    @Test
    public void intStoredPracticeSurvivesPassedRecord() {
        // J3 (4 Dec 2026): record() used to string-read the int-stored practice.<id>, which
        // deleted the key via the store's drop() defence and reset the earned count to 1.
        // Seed an int count of 4 as LearnHub stores it, record a pass, and assert the key
        // survives as an int with its value incremented — not dropped, not reset to 1.
        MapStore store = new MapStore();
        store.putInt("practice.l1-1", 4);
        FeedbackRubric rubric = new FeedbackRubric(store);
        FeedbackRubric.RubricResult result = strongResult(store);
        assertTrue(result.passed());
        rubric.record(result, "l1-1", "Training methodology");
        assertEquals(5, store.getInt("practice.l1-1", 0));
        assertTrue("practice.<id> must stay int-typed after record()",
                store.map.get("practice.l1-1") instanceof Integer);
        // The submission itself is still recorded.
        assertEquals(1, AssessmentHistory.collect(Arrays.asList("l1-1"), store, 10).size());
    }

    @Test
    public void recordOfFailingAnswerCountsAsAttemptButNotAsPass() {
        MapStore store = new MapStore();
        FeedbackRubric rubric = new FeedbackRubric(store);
        FeedbackRubric.RubricResult result = rubric.score(
                STRONG_OBSERVATION, STRONG_INTERPRETATION, "", STRONG_PRINCIPLE);
        assertFalse(result.passed());
        rubric.record(result, "l2-1", "Game analysis");

        List<AssessmentHistory.Entry> entries =
                AssessmentHistory.collect(Arrays.asList("l2-1"), store, 10);
        assertEquals(1, entries.size());
        assertFalse(entries.get(0).passed);
        PracticalPortfolio.Evidence ev =
                PracticalPortfolioStore.evidence(store, Arrays.asList("l2-1"), 0, 0, 0);
        assertEquals(1, ev.assessedAttempts);
        assertEquals(0, ev.passedAttempts);
        assertEquals("0", store.get("practice.l2-1", "0"));
        assertEquals(1, new PracticalPortfolioStore(store).load().scoredExerciseCount());
        assertFalse(new PracticalPortfolioStore(store).load().rubricExercises.get(0).passed);
    }

    @Test
    public void recordWithNullResultOrBlankIdWritesNothing() {
        MapStore store = new MapStore();
        FeedbackRubric rubric = new FeedbackRubric(store);
        rubric.record(null, "l1-1", "Training methodology");
        rubric.record(strongResult(store), "   ", "Training methodology");
        rubric.record(strongResult(store), null, "Training methodology");
        assertTrue(AssessmentHistory.collect(Arrays.asList("l1-1"), store, 10).isEmpty());
        assertEquals(0, new PracticalPortfolioStore(store).load().scoredExerciseCount());
    }

    @Test
    public void rubricViewFractionsMatchScoresAndNotesStayShort() {
        FeedbackRubric.RubricResult result = strongResult(new MapStore());
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        FeedbackRubricView view = new FeedbackRubricView(act, result);
        float[] fractions = view.fractions();
        assertEquals(4, fractions.length);
        assertEquals(result.observation / 10f, fractions[0], 0.001f);
        assertEquals(result.interpretation / 10f, fractions[1], 0.001f);
        assertEquals(result.falsification / 10f, fractions[2], 0.001f);
        assertEquals(result.principle / 10f, fractions[3], 0.001f);
        assertArrayEquals(new float[]{0.9f, 0.9f, 0.9f, 0.9f}, fractions, 0.001f);
        String description = view.getContentDescription().toString();
        assertTrue(description.contains("observation 9"));
        assertTrue(description.contains("not mastery"));
        assertTrue(FeedbackRubricView.CAPTION.contains("SHAPE IS THE SCORE"));
        assertEquals("States a principle.", FeedbackRubricView.shortNote("States a principle."));
        String shortened = FeedbackRubricView.shortNote(
                "No falsification stated: nothing observable would show this wrong.");
        assertTrue(shortened.endsWith("…"));
        assertTrue(shortened.length() <= 31);
        float[] none = FeedbackRubricView.fractions(null);
        assertEquals(0f, none[0], 0.001f);
    }

    @Test
    public void rubricViewDrawsShape() {
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        FeedbackRubricView view = new FeedbackRubricView(act, strongResult(new MapStore()));
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(view, new LinearLayout.LayoutParams(-1, -2));
        int w = Math.round(360 * act.getResources().getDisplayMetrics().density);
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, col.getMeasuredWidth(), col.getMeasuredHeight());
        assertTrue("rubric view must have height", view.getMeasuredHeight() > 0);
        Bitmap bmp = Bitmap.createBitmap(col.getMeasuredWidth(), col.getMeasuredHeight(),
                Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        col.draw(new Canvas(bmp));
        int lit = 0;
        for (int y = 0; y < bmp.getHeight(); y += 2) {
            for (int x = 0; x < bmp.getWidth(); x += 2) {
                if (bmp.getPixel(x, y) != TrequoTheme.BG) lit++;
            }
        }
        assertTrue("rubric view must draw pixels", lit > 100);
    }
}
