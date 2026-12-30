package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
import org.robolectric.annotation.GraphicsMode;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Fail-first checks: competency domains must be evidence-based, never lesson-completion or invented grades. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DashboardCompetencyModelTest {
    private static final long T0 = 1_700_000_000_000L;
    private static final long DAY = 86_400_000L;
    private static final long NOW = T0 + 5 * DAY;

    private static JSONArray scenarios() throws Exception {
        JSONArray a = new JSONArray();
        a.put(new JSONObject().put("id", "s1").put("title", "Press trigger"));
        a.put(new JSONObject().put("id", "s2").put("title", "Rest defence shape"));
        return a;
    }

    private static JSONObject attempt(String id, String verdict, String cueReading, long at, int box, long due) throws Exception {
        return attempt(id, verdict, cueReading, at, box, due, false);
    }

    private static JSONObject attempt(String id, String verdict, String cueReading, long at, int box, long due, boolean first) throws Exception {
        return new JSONObject().put("id", "dt-" + at).put("scenarioId", id).put("optionId", "o1")
                .put("cueIds", new JSONArray()).put("reasoning", "The trigger matters because the pass is forced")
                .put("verdict", verdict).put("cueReading", cueReading).put("at", at).put("box", box).put("due", due)
                .put("first", first);
    }

    private static JSONArray tracks() throws Exception {
        JSONArray lessons = new JSONArray();
        lessons.put(new JSONObject().put("id", "l1-1").put("name", "Pressing triggers"));
        JSONArray tracks = new JSONArray();
        tracks.put(new JSONObject().put("id", "t1").put("name", "Pressing")
                .put("competencies", new JSONArray().put("Read pressing triggers")).put("lessons", lessons));
        return tracks;
    }

    private static KeyValueStore store(String attempts, boolean evidence) {
        Map<String, String> m = new HashMap<>();
        try {
            m.put(DecisionEngine.KEY, new JSONObject().put("attempts", new JSONArray(attempts)).toString());
        } catch (Exception e) { throw new RuntimeException(e); }
        if (evidence) {
            m.put("quiz.l1-1", "2/5");
            m.put("mastery.l1-1", "2");
            m.put("practice.submissions.l1-1", "[{\"module\":\"Pressing trigger\",\"passed\":false,\"assessedAt\":" + T0 + "}]");
            m.put("match.events", "[{\"team\":\"us\",\"type\":\"Goal\",\"zone\":\"Attacking third\",\"minute\":78,\"time\":" + T0 + "}]");
        }
        return new KeyValueStore() {
            public String get(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
            public void put(String k, String v) { m.put(k, v); }
        };
    }

    private static DashboardCompetencyModel.Model build(boolean evidence) throws Exception {
        String attempts = evidence
                ? "[" + attempt("s1", "risky", "thin", T0, 0, T0) + ","
                        + attempt("s1", "strong", "complete", T0 + 3 * DAY, 2, NOW + 21 * DAY) + ","
                        + attempt("s2", "defensible", "partial", T0 + DAY, 0, T0 + DAY) + "]"
                : "[]";
        JSONArray ts = tracks();
        return DashboardCompetencyModel.build(scenarios(), ProfileEvidence.compute(ts, store(attempts, evidence)),
                store(attempts, evidence), NOW);
    }

    @Test public void themeVerdictsGroupsByThemeWorstFirst() throws Exception {
        JSONArray sc = new JSONArray();
        sc.put(new JSONObject().put("id", "s1").put("title", "Press trigger").put("theme", "Pressing"));
        sc.put(new JSONObject().put("id", "s2").put("title", "Rest defence shape").put("theme", "Transition"));
        sc.put(new JSONObject().put("id", "s3").put("title", "Two v one").put("theme", "Final third"));
        String attempts = "[" + attempt("s1", "strong", "complete", T0, 2, NOW + 21 * DAY) + ","
                + attempt("s2", "defensible", "partial", T0 + DAY, 0, T0 + DAY) + ","
                + attempt("s3", "strong", "thin", T0 + 2 * DAY, 0, T0) + "]";
        List<String> themes = DashboardCompetencyModel.themeVerdicts(sc, store(attempts, false));
        assertEquals(3, themes.size());
        // Final third first: a strong verdict with thin reading counts as weak; then Transition
        // (defensible); Pressing (strong, complete reading) last.
        assertTrue(themes.get(0), themes.get(0).startsWith("Final third"));
        assertTrue(themes.get(0), themes.get(0).contains("thin reading"));
        assertTrue(themes.get(1), themes.get(1).startsWith("Transition"));
        assertTrue(themes.get(2), themes.get(2).startsWith("Pressing"));
    }

    @Test public void gameModelDemonstratedOnlyWhenEveryPhaseIsCovered() throws Exception {
        String coveredAll = "{\"hp-buildup\": {\"status\": \"covered\"}, \"ct-loss\": {\"status\": \"covered\"},"
                + " \"pos-press\": {\"status\": \"covered\"}, \"lead-80\": {\"status\": \"covered\"},"
                + " \"late-game\": {\"status\": \"covered\"}, \"sp-for\": {\"status\": \"covered\"}}";
        DashboardCompetencyModel.Model full = buildWithGameLab(coveredAll);
        assertEquals("Demonstrated against Game Model scenarios", gameModelRow(full).level);
        assertTrue(gameModelRow(full).evidence, gameModelRow(full).evidence.contains("6 of 6 phases covered"));
        String coveredOne = "{\"hp-buildup\": {\"status\": \"covered\"}}";
        DashboardCompetencyModel.Model partial = buildWithGameLab(coveredOne);
        assertEquals("Structure recorded in your Game Model", gameModelRow(partial).level);
        assertTrue(gameModelRow(partial).next, gameModelRow(partial).next.contains("Cover the remaining Game Model phases"));
    }

    private static DashboardCompetencyModel.Row gameModelRow(DashboardCompetencyModel.Model model) {
        for (DashboardCompetencyModel.Row row : model.rows) {
            if ("Game model construction".equals(row.domain)) return row;
        }
        throw new AssertionError("Game model construction row is missing");
    }

    private static DashboardCompetencyModel.Model buildWithGameLab(String labResults) throws Exception {
        Map<String, String> m = new HashMap<>();
        m.put(DecisionEngine.KEY, new JSONObject().put("attempts", new JSONArray("[]")).toString());
        m.put("model.build", "We play out from the back through the pivot.");
        m.put(GameLabEngine.RESULTS_KEY, labResults);
        KeyValueStore kv = new KeyValueStore() {
            public String get(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
            public void put(String k, String v) { m.put(k, v); }
        };
        return DashboardCompetencyModel.build(scenarios(), ProfileEvidence.compute(tracks(), kv), kv, NOW);
    }

    @Test public void skillGainRowReportsFractionsWithSampleSizes() throws Exception {
        Map<String, String> m = new HashMap<>();
        JSONArray attempts = new JSONArray()
                .put(attempt("s1", "strong", "complete", T0, 2, NOW + 21 * DAY))
                .put(attempt("s2", "defensible", "partial", T0 + DAY, 0, T0 + DAY));
        m.put(DecisionEngine.KEY, new JSONObject().put("attempts", attempts).toString());
        JSONArray log = new JSONArray()
                .put(new JSONObject().put("lessonId", "l1-1").put("q", 0).put("correct", true).put("at", NOW - DAY))
                .put(new JSONObject().put("lessonId", "l1-1").put("q", 1).put("correct", true).put("at", NOW - DAY))
                .put(new JSONObject().put("lessonId", "l1-1").put("q", 2).put("correct", false).put("at", NOW - DAY))
                .put(new JSONObject().put("lessonId", "l1-2").put("q", 0).put("correct", true).put("at", NOW - DAY));
        m.put(LearnRetrieval.LOG_KEY, log.toString());
        m.put("transfer.rubric.l1-1", "8");
        m.put("transfer.l1-1", "1");
        m.put("transfer.rubric.l1-2", "6");
        m.put("transfer.l1-2", "0");
        KeyValueStore kv = new KeyValueStore() {
            public String get(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
            public void put(String k, String v) { m.put(k, v); }
        };
        DashboardCompetencyModel.Model model = DashboardCompetencyModel.build(scenarios(),
                ProfileEvidence.compute(tracks(), kv), kv, NOW, java.util.Arrays.asList("l1-1", "l1-2"));
        DashboardCompetencyModel.Row row = null;
        for (DashboardCompetencyModel.Row r : model.rows) if ("Skill gain".equals(r.domain)) row = r;
        assertTrue("Skill gain row is present", row != null);
        assertTrue(row.evidence, row.evidence.contains("3 of 4 correct"));
        assertTrue(row.evidence, row.evidence.contains("First-attempt strong: 1 of 2"));
        assertTrue(row.evidence, row.evidence.contains("Transfer passes: 1 of 2"));
        assertFalse("no percentages anywhere", row.evidence.contains("%"));
        assertTrue(row.confidence, row.confidence.contains("4 recall questions"));
        assertTrue("the row names its limits", row.confidence.contains("not applied skill"));
    }

    @Test public void domainsAreGroundedInRealEvidence() throws Exception {
        DashboardCompetencyModel.Model model = build(true);
        assertEquals(2, model.tried);
        assertTrue("a due attempt must be counted", model.due >= 1);
        assertEquals(7, model.rows.size());
        StringBuilder all = new StringBuilder();
        for (DashboardCompetencyModel.Row row : model.rows) {
            assertTrue(row.domain, row.domain.length() > 4);
            assertTrue("demonstrated level must be stated", row.level.length() > 4);
            assertTrue("confidence must be stated", row.confidence.length() > 4);
            assertTrue("next priority must be stated", row.next.length() > 4);
            all.append(row.toString());
        }
        String text = all.toString();
        assertTrue(text, text.contains("Decision-making"));
        assertTrue(text, text.contains("Game analysis"));
        assertTrue(text, text.contains("Tactical understanding"));
        assertTrue(text, text.contains("Training methodology"));
        assertTrue(text, text.contains("Player development"));
        assertTrue(text, text.contains("Game model construction"));
        assertTrue("weakness must name a stored verdict", text.contains("Defensible"));
        assertTrue("improvement must use the stored change", text.contains("Risky here") && text.contains("Strong fit"));
        assertTrue("weakness must name a real lesson", text.contains("Pressing triggers"));
        assertTrue("practice evidence must be an AI estimate", text.contains("AI estimate"));
        assertFalse("no completion percentage as success", text.contains("%"));
        assertFalse(model.overview, model.overview.contains("%"));
        assertTrue("next priority must be concrete", model.nextAction.contains("Rest defence shape"));
    }

    @Test public void noEvidenceDoesNotInventCompetency() throws Exception {
        DashboardCompetencyModel.Model model = build(false);
        assertEquals(0, model.tried);
        assertEquals(0, model.due);
        assertTrue(model.overview, model.overview.contains("Nothing recorded yet"));
        assertTrue(model.nextAction, model.nextAction.contains("quiz") || model.nextAction.contains("decision"));
        for (DashboardCompetencyModel.Row row : model.rows) assertFalse(row.toString(), row.toString().contains("Demonstrated"));
    }

    @Test public void firstAttemptReadIsLabelledAsSkillNotGrade() throws Exception {
        // s1: strong first attempt + a same-sitting repeat (repeat must not count as first).
        String attempts = "["
                + attempt("s1", "strong", "complete", T0, 2, NOW + 21 * DAY, true)
                + "," + attempt("s1", "strong", "complete", T0 + 10 * 60 * 1000, 2, NOW + 21 * DAY, false)
                + "," + attempt("s2", "risky", "thin", T0 + DAY, 0, T0 + DAY, true)
                + "]";
        DashboardCompetencyModel.Model model = DashboardCompetencyModel.build(scenarios(),
                ProfileEvidence.compute(tracks(), store(attempts, true)),
                store(attempts, true), NOW);
        String text = "";
        for (DashboardCompetencyModel.Row row : model.rows) text += row.toString();
        // Two first attempts (one per scenario); the same-sitting repeat is not counted as first.
        assertTrue(text, text.contains("1 of 2 first tries strong (first try, before feedback)"));
        assertFalse("a repeat attempt must not inflate the first-attempt count", text.contains("2 of 2 first tries strong"));
    }

    private void renderAt(float scale, DashboardCompetencyModel.Model model, String name) throws Exception {
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        act.getResources().getConfiguration().fontScale = scale;
        act.getResources().getDisplayMetrics().scaledDensity = act.getResources().getDisplayMetrics().density * scale;
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(AnalyseHubArt.header(act, "PROFILE", "Competency model", "Evidence and limits, not a score."));
        View view = DashboardCompetencyModel.view(act, model);
        col.addView(view, new LinearLayout.LayoutParams(-1, -2));
        int w = Math.round(360 * act.getResources().getDisplayMetrics().density);
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        col.layout(0, 0, col.getMeasuredWidth(), col.getMeasuredHeight());
        assertTrue("model must have height", view.getMeasuredHeight() > 0);
        Bitmap bmp = Bitmap.createBitmap(col.getMeasuredWidth(), col.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        col.draw(new Canvas(bmp));
        int lit = 0;
        for (int y = 0; y < bmp.getHeight(); y += 2) for (int x = 0; x < bmp.getWidth(); x += 2) if (bmp.getPixel(x, y) != TrequoTheme.BG) lit++;
        assertTrue("model must draw pixels", lit > 400);
        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void rendersAt10() throws Exception { renderAt(1.0f, build(true), "dashboard-competency-1.0"); }
    @Test public void rendersAt13() throws Exception { renderAt(1.3f, build(true), "dashboard-competency-1.3"); }
    @Test public void rendersEmptyAt13() throws Exception { renderAt(1.3f, build(false), "dashboard-competency-empty-1.3"); }
}
