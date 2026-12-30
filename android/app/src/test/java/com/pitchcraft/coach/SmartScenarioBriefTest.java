package com.pitchcraft.coach;

/* Fail-first regression for the intelligent scenario brief in the Session Designer.
   The brief must be derived from authored board templates and the coach's own input;
   it must not invent a weakness, a player, a match event or a coaching outcome, and
   it must never show an engagement metric. */

import static org.junit.Assert.*;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
// Updated to the redesign: Session Designer actions are clickable TextViews since 46273b42 (SessionDesignActivity.java:325), not android Buttons.
public class SmartScenarioBriefTest {
    static final String PRESSING_PROBLEM = "We lose the ball and do not press after losing it";

    static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    static String allText(Activity a) {
        List<View> views = new ArrayList<>();
        collect(a.findViewById(android.R.id.content), views);
        StringBuilder b = new StringBuilder();
        for (View v : views) if (v instanceof TextView) b.append(((TextView) v).getText()).append('\n');
        return b.toString();
    }

    static ActivityController<SessionDesignActivity> generate(String problem) {
        ActivityController<SessionDesignActivity> c = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume();
        SessionDesignActivity a = c.get();
        List<View> views = new ArrayList<>();
        collect(a.findViewById(android.R.id.content), views);
        EditText firstText = null;
        EditText problemBox = null;
        for (View v : views) {
            if (!(v instanceof EditText)) continue;
            if ((((EditText) v).getInputType() & android.text.InputType.TYPE_CLASS_NUMBER) != 0) continue;
            CharSequence hint = ((EditText) v).getHint();
            if (hint != null && hint.toString().startsWith("e.g. We lose the ball")) problemBox = (EditText) v;
            else if (firstText == null) firstText = (EditText) v;
        }
        // R6 draws a mission-prediction field above the form: target the problem field by its
        // own hint so the plan is generated from the stated problem.
        EditText target = problemBox != null ? problemBox : firstText;
        if (target != null) target.setText(problem);
        for (View v : views) {
            if (v instanceof TextView && !(v instanceof EditText) && v.isClickable()
                    && ((TextView) v).getText().toString().equals("Just generate (fast tool — skip the mission)")) {
                v.performClick();
                break;
            }
        }
        ShadowLooper.idleMainLooper();
        return c;
    }

    @Test public void planShowsScenarioBriefFromAuthoredTemplate() {
        SessionDesignActivity a = generate(PRESSING_PROBLEM).get();
        String text = allText(a);
        assertTrue("the plan must link the problem to an authored board template", text.contains("Scenario fit"));
        assertTrue("the matched template name must come from the assets", text.contains("High press & win"));
        assertTrue("provenance must be explicit", text.contains("authored board templates"));
        assertTrue("constraints must come from the template's own markers", text.toLowerCase().contains("opponent"));
        assertTrue(text.contains("position comparison"));
    }

    @Test public void noMatchSaysSoInsteadOfInventingAScenario() {
        SessionDesignActivity a = generate("Unrelated zebra stripes on the training bibs").get();
        String text = allText(a);
        assertTrue(text.contains("Scenario fit"));
        assertTrue("no authored template matched", text.contains("No authored board template matched"));
        assertFalse("must not show a template that was not matched", text.contains("High press & win"));
    }

    @Test public void selectionUsesOnlyAuthoredTemplateNames() throws Exception {
        org.json.JSONObject templates = new CurriculumRepository(RuntimeEnvironment.getApplication()).boardTemplates();
        List<SmartScenarioEngine.Template> all = SmartScenarioData.templates(templates);
        assertEquals("the authored asset has three templates", 3, all.size());
        SmartScenarioEngine.Match m = SmartScenarioEngine.match(all, PRESSING_PROBLEM,
                DrillLinkData.problemTags(PRESSING_PROBLEM));
        assertNotNull(m);
        assertTrue(m.template.name, m.template.name.contains("High press"));
        assertTrue("shared theme must be an authored keyword", m.sharedTags.contains("pressing"));
        assertNull("no invented scenario for unrelated text",
                SmartScenarioEngine.match(all, "Unrelated zebra stripes on the bibs",
                        DrillLinkData.problemTags("Unrelated zebra stripes on the bibs")));
    }

    @Test public void opponentShapeAndEvaluationAreMeasuredNotClaimed() throws Exception {
        org.json.JSONObject templates = new CurriculumRepository(RuntimeEnvironment.getApplication()).boardTemplates();
        SmartScenarioEngine.Template template = SmartScenarioData.templates(templates).get(1);
        SmartScenarioEngine.Phase setup = template.phases.get(0);
        SmartScenarioEngine.Phase solution = template.phases.get(1);
        List<String> opponent = SmartScenarioEngine.opponentResponse(setup, solution);
        boolean saidStill = false, measuredSpace = false;
        for (String line : opponent) {
            saidStill |= line.contains("do not move the opponent");
            measuredSpace |= line.contains("nearest opponent");
            assertFalse("no outcome claim", line.contains("success") || line.contains("worked"));
        }
        assertTrue("authored phases really hold the opponent still", saidStill);
        assertTrue("nearest opponent must come from stored coordinates", measuredSpace);

        SmartScenarioEngine.Evaluation identical = SmartScenarioEngine.evaluate(solution,
                new SmartScenarioEngine.Phase("coach", solution.us, solution.them, solution.arrows, 0));
        assertTrue(identical.lines.toString(), identical.lines.get(0).contains("11 of 11"));
        assertTrue("evaluation disclaims tactical truth", identical.lines.toString().contains("not a claim"));

        SmartScenarioEngine.Evaluation empty = SmartScenarioEngine.evaluate(solution,
                new SmartScenarioEngine.Phase("empty", new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), 0));
        assertTrue(empty.lines.toString(), empty.lines.get(0).contains("0 of 0"));
    }

    @Test public void boardComparesItsOwnPhaseWithTheAuthoredTemplate() throws Exception {
        org.json.JSONObject templates = new CurriculumRepository(RuntimeEnvironment.getApplication()).boardTemplates();
        PitchBoardView board = new PitchBoardView(RuntimeEnvironment.getApplication());
        board.applyTemplate(templates.optJSONArray("High press & win (2 phases)"));
        String brief = board.smartScenarioBrief(templates, PRESSING_PROBLEM);
        assertTrue(brief, brief.contains("Matched authored template: High press & win"));
        assertTrue(brief, brief.contains("within 6 template units"));
        assertTrue(brief, brief.contains("not a claim that the solution"));
        assertTrue(brief, SmartScenarioData.boardPhase(board.snapshot().optJSONArray("phases").optJSONObject(0), 0).us.size() == 11);
        assertTrue("second phase still comparable", board.smartScenarioBrief(templates, PRESSING_PROBLEM).contains("Matched authored template"));
        assertTrue(board.smartScenarioBrief(templates, "Unrelated zebra stripes on the bibs").contains("Nothing was generated"));
    }

    @Test public void boardPanelTracksTheBoardWithoutInventingAnything() throws Exception {
        android.content.Context ctx = RuntimeEnvironment.getApplication();
        org.json.JSONObject templates = new CurriculumRepository(ctx).boardTemplates();
        PitchBoardView board = new PitchBoardView(ctx);
        board.applyTemplate(templates.optJSONArray("High press & win (2 phases)"));
        SmartScenarioPanel panel = new SmartScenarioPanel(ctx, templates);
        panel.bind(PRESSING_PROBLEM, board);
        String collapsed = viewText(panel);
        assertTrue(collapsed, collapsed.contains("TREQUO INTELLIGENCE"));
        assertTrue(collapsed, collapsed.contains("Why this scenario"));
        assertTrue(collapsed, collapsed.contains("Show the reading"));
        assertFalse("board stays primary until the coach opens the reading",
                collapsed.contains("not a claim that a solution worked"));
        for (View v : collectPanel(panel)) {
            if (v instanceof TextView && ((TextView) v).getText().toString().startsWith("Show the reading")) {
                v.performClick(); break;
            }
        }
        assertTrue("tap opens the reading", panel.isExpanded());
        String expanded = viewText(panel);
        assertTrue(expanded, expanded.contains("High press & win"));
        assertTrue(expanded, expanded.contains("not a claim that a solution worked"));
        board.clearBoard();
        panel.refresh(board);
        assertTrue(viewText(panel).contains("0 of 0"));
        panel.bind("Unrelated zebra stripes on the bibs", board);
        assertTrue(viewText(panel).contains("Nothing was generated"));
    }

    static List<View> collectPanel(View v) {
        List<View> out = new ArrayList<>();
        collect(v, out);
        return out;
    }

    static String viewText(View v) {
        List<View> views = new ArrayList<>();
        collect(v, views);
        StringBuilder b = new StringBuilder();
        for (View child : views) if (child instanceof TextView) b.append(((TextView) child).getText()).append('\n');
        return b.toString();
    }

    /* Create workshop connection: a weakness the coach wrote in Analyse becomes the
       Session Designer's problem with one tap. Nothing is inferred or invented. */
    @Test public void analysisWeaknessBecomesTrainingObjectiveWithoutRetyping() throws Exception {
        String weakness = "We lose the ball in midfield and do not press after losing it";
        android.content.SharedPreferences prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences("pitchcraft", android.content.Context.MODE_PRIVATE);
        prefs.edit().putString(MatchAnalysisNotes.KEY, new org.json.JSONObject()
                .put("sets", new org.json.JSONArray().put(new org.json.JSONObject()
                        .put("ids", new org.json.JSONArray().put("evt-1"))
                        .put("areas", new org.json.JSONObject().put("weaknesses", weakness))))
                .toString()).commit();

        SessionDesignActivity a = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume().get();
        String text = allText(a);
        assertTrue("handoff is shown from the stored analysis note", text.contains("FROM YOUR MATCH ANALYSIS"));
        assertTrue(text.contains(weakness));
        TextView use = button(a, "Turn into training objective");
        assertNotNull(use);
        use.performClick();
        ShadowLooper.idleMainLooper();

        EditText problem = null;
        for (View v : viewsFor(a)) {
            if (v instanceof EditText && (((EditText) v).getInputType() & android.text.InputType.TYPE_CLASS_NUMBER) == 0) {
                problem = (EditText) v; break;
            }
        }
        assertNotNull(problem);
        assertEquals(weakness, problem.getText().toString());
        button(a, "Just generate (fast tool — skip the mission)").performClick();
        ShadowLooper.idleMainLooper();
        assertTrue("handed-off objective drives the plan", allText(a).contains("High press & win"));
    }

    static TextView button(Activity a, String exact) {
        for (View v : viewsFor(a)) {
            if (v instanceof TextView && !(v instanceof EditText) && v.isClickable() && exact.equals(((TextView) v).getText().toString())) return (TextView) v;
        }
        return null;
    }

    static List<View> viewsFor(Activity a) {
        List<View> out = new ArrayList<>();
        collect(a.findViewById(android.R.id.content), out);
        return out;
    }

    @Test public void briefNeverShowsEngagementMetrics() {
        SessionDesignActivity a = generate(PRESSING_PROBLEM).get();
        String text = allText(a).toLowerCase();
        for (String vanity : new String[]{"lessons opened", "time spent in app", "screens visited",
                "completion percentage", "number of ai conversations"}) {
            assertFalse("no engagement vanity metric: " + vanity, text.contains(vanity));
        }
    }
}
