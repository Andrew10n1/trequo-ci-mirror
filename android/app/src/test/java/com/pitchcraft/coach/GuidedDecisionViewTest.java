package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Tests for {@link GuidedDecisionView} (Lane S4, 12 Dec 2026): the three
 * stages render differently — GUIDED prompts + forecast, FADING hint on
 * demand, OWN neither — plus talk/routine pickers, debrief, momentum graph
 * and pitch strip. Robolectric, repo style ({@code @Config(sdk = 34)}).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GuidedDecisionViewTest {

    private static MatchState state() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("defend", "backPass", "press");
        OpponentProfile opp = new OpponentProfile("counter", "Counter-attacking",
                "4-4-2", "counter", "authored", "training opponent", 0.4, "",
                new String[0]);
        return new MatchState(45, 1, 1, 0, 55, 40, 1, "4-3-3", m, opp, 3, 42L);
    }

    private static SimMoment halfTime() {
        List<SimOption> opts = new ArrayList<>();
        opts.add(new SimOption(MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE,
                "Add rest defence", ""));
        return new SimMoment("half-time", 45, SimMoment.KIND_HALF_TIME,
                "Half-time — defend your adjustment", "Situation", opts);
    }

    private static String allText(View root) {
        StringBuilder sb = new StringBuilder();
        collect(root, sb);
        return sb.toString();
    }

    private static void collect(View view, StringBuilder sb) {
        if (view instanceof TextView) sb.append(((TextView) view).getText()).append('\n');
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), sb);
        }
    }

    private static View findByTag(View root, String tag) {
        if (tag.equals(root.getTag())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findByTag(group.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test
    public void guidedShowsPromptAndForecastBeforeCommitting() {
        SimMoment moment = halfTime();
        LinearLayout card = GuidedDecisionView.guidanceCard(
                RuntimeEnvironment.getApplication(), ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, state(), moment,
                moment.options.get(0), false, null);
        String text = allText(card);
        assertTrue(text.contains("Assistant coach"));
        assertTrue(text.contains("Predicted impact"));
        assertTrue(text.contains("Modelled estimate"));
        assertTrue(text.contains("No undo"));
        assertNotNull(findByTag(card, "sim.guided.pitchstrip"));
    }

    @Test
    public void fadingHidesForecastUntilAsked() {
        SimMoment moment = halfTime();
        LinearLayout unasked = GuidedDecisionView.guidanceCard(
                RuntimeEnvironment.getApplication(), ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, state(), moment,
                moment.options.get(0), false, () -> { });
        assertTrue(!allText(unasked).contains("Predicted impact"));
        assertNotNull(findByTag(unasked, "sim.guided.askhint"));
        LinearLayout asked = GuidedDecisionView.guidanceCard(
                RuntimeEnvironment.getApplication(), ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, state(), moment,
                moment.options.get(0), true, () -> { });
        assertTrue(allText(asked).contains("Predicted impact"));
    }

    @Test
    public void ownShowsNeitherPromptNorHint() {
        SimMoment moment = halfTime();
        LinearLayout card = GuidedDecisionView.guidanceCard(
                RuntimeEnvironment.getApplication(), ScaffoldingPolicy.Stage.OWN,
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, state(), moment,
                moment.options.get(0), true, () -> { });
        String text = allText(card);
        assertTrue(!text.contains("Assistant coach:"));
        assertTrue(!text.contains("Predicted impact"));
        assertTrue(text.contains("Your call alone"));
    }

    @Test
    public void talkAndRoutinePickersRenderForecastForSelection() {
        LinearLayout talks = GuidedDecisionView.talkPicker(
                RuntimeEnvironment.getApplication(), ScaffoldingPolicy.Stage.GUIDED,
                state(), DecisionForecast.TALK_CALM_FIX, false, id -> { });
        assertTrue(allText(talks).contains("Calm — one clear fix"));
        assertTrue(allText(talks).contains("Modelled estimate"));
        assertNotNull(findByTag(talks, "sim.guided.talk." + DecisionForecast.TALK_CALM_FIX));

        LinearLayout routines = GuidedDecisionView.routinePicker(
                RuntimeEnvironment.getApplication(), ScaffoldingPolicy.Stage.GUIDED,
                state(), "far-post", false, id -> { });
        assertTrue(allText(routines).contains("Far post"));
        assertTrue(allText(routines).contains("Likely costs:"));
    }

    @Test
    public void workedExampleAndDebriefAndTimelineRender() {
        LinearLayout example = GuidedDecisionView.workedExampleCard(
                RuntimeEnvironment.getApplication());
        assertTrue(allText(example).contains("hypothetical"));

        MatchState before = state();
        SimMoment moment = halfTime();
        DecisionDebrief.Review review = DecisionDebrief.review(before, moment,
                moment.options.get(0),
                new SimDecision("half-time", "add-rest-defence",
                        "Cover stops their counter; the cost is a cross target."),
                null,
                new SimStretch(new ArrayList<>(), 0.3, 0.2, 0, 0, 0, 0, "s",
                        state(), true));
        LinearLayout debrief = GuidedDecisionView.debriefCard(
                RuntimeEnvironment.getApplication(), review, "", () -> { });
        assertTrue(allText(debrief).contains("DECISION vs LUCK"));
        assertNotNull(findByTag(debrief, "sim.guided.coachk"));

        List<ScaffoldingEvidenceStore.PortfolioEntry> entries = new ArrayList<>();
        entries.add(new ScaffoldingEvidenceStore.PortfolioEntry(
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, "", 45, "Half-time",
                "Add rest defence", "", review.overall, review.luckWord, "", true, 1L));
        LinearLayout timeline = GuidedDecisionView.decisionTimeline(
                RuntimeEnvironment.getApplication(), entries);
        assertTrue(allText(timeline).contains("DECISION TIMELINE"));
        assertTrue(allText(timeline).contains("Add rest defence"));
    }

    @Test
    public void pitchStripLineHeightFollowsTheSwitch() {
        assertTrue(GuidedDecisionView.PitchStripView.lineHeightFor("press-high")
                > GuidedDecisionView.PitchStripView.lineHeightFor("drop-deep"));
        assertEquals(0.5f, GuidedDecisionView.PitchStripView.lineHeightFor("unknown"), 0.001f);
        GuidedDecisionView.MomentumGraphView graph =
                new GuidedDecisionView.MomentumGraphView(RuntimeEnvironment.getApplication());
        List<SimStretch> log = new ArrayList<>();
        log.add(new SimStretch(new ArrayList<>(), 0.3, 0.1, 0, 0, 0, 2, "s", state(), true));
        graph.bind(log, new ArrayList<>());
        assertTrue(graph.summary().contains("momentum +2"));
    }
}
