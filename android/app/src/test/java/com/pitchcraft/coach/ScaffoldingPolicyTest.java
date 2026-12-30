package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * Tests for {@link ScaffoldingPolicy} (Lane S4, 12 Dec 2026): fade progression,
 * new-context reintroduction, threshold behaviour. Pure logic — plain JUnit,
 * no Robolectric, no Android.
 */
public class ScaffoldingPolicyTest {

    private static List<ScaffoldingPolicy.Record> evidence(String type, int n, double score) {
        List<ScaffoldingPolicy.Record> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(new ScaffoldingPolicy.Record(type, "", score, 1000L + i, true));
        }
        return out;
    }

    private static List<ScaffoldingPolicy.Record> inContext(
            List<ScaffoldingPolicy.Record> base, String type, String context,
            int n, double score) {
        List<ScaffoldingPolicy.Record> out = new ArrayList<>(base);
        for (int i = 0; i < n; i++) {
            out.add(new ScaffoldingPolicy.Record(type, context, score, 5000L + i, true));
        }
        return out;
    }

    @Test
    public void fadeProgressionGuidedThenFadingThenOwn() {
        String type = ScaffoldingPolicy.TYPE_SUBSTITUTION;
        assertEquals(ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.stageFor(type, "", evidence(type, 0, 8.0)));
        assertEquals(ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.stageFor(type, "", evidence(type, 2, 8.0)));
        assertEquals(ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.stageFor(type, "", evidence(type, 3, 8.0)));
        assertEquals(ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.stageFor(type, "", evidence(type, 9, 8.0)));
        assertEquals(ScaffoldingPolicy.Stage.OWN,
                ScaffoldingPolicy.stageFor(type, "", evidence(type, 10, 8.0)));
    }

    @Test
    public void volumeAloneNeverGraduatesBelowTheRubricBar() {
        String type = ScaffoldingPolicy.TYPE_TACTICAL_SWITCH;
        // 10 scored, average 5.9 — under the stated 6.0 bar: stays FADING, never demoted.
        assertEquals(ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.stageFor(type, "", evidence(type, 10, 5.9)));
        assertEquals(ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.stageFor(type, "", evidence(type, 25, 4.0)));
        // Exactly at the bar graduates.
        assertEquals(ScaffoldingPolicy.Stage.OWN,
                ScaffoldingPolicy.stageFor(type, "", evidence(type, 10, 6.0)));
    }

    @Test
    public void evidenceIsPerDecisionType() {
        List<ScaffoldingPolicy.Record> ev = evidence(ScaffoldingPolicy.TYPE_SUBSTITUTION, 12, 9.0);
        assertEquals(ScaffoldingPolicy.Stage.OWN, ScaffoldingPolicy.stageFor(
                ScaffoldingPolicy.TYPE_SUBSTITUTION, "", ev));
        // A new decision type starts guided however strong another type is.
        assertEquals(ScaffoldingPolicy.Stage.GUIDED, ScaffoldingPolicy.stageFor(
                ScaffoldingPolicy.TYPE_SET_PIECE, "", ev));
        assertEquals(ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.stageFor("", "", ev));
        assertEquals(ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.stageFor(null, null, null));
    }

    @Test
    public void newContextReturnsToGuidedThenRefadesFaster() {
        String type = ScaffoldingPolicy.TYPE_GAME_STATE;
        String ctx = ScaffoldingPolicy.CONTEXT_CUP_FINAL;
        List<ScaffoldingPolicy.Record> own = evidence(type, 10, 8.0);
        assertEquals(ScaffoldingPolicy.Stage.OWN,
                ScaffoldingPolicy.stageFor(type, "", own));
        // First cup final: guidance returns for the first 2 scored decisions there.
        assertEquals(ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.stageFor(type, ctx, own));
        assertEquals(ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.stageFor(type, ctx, inContext(own, type, ctx, 1, 8.0)));
        // Then 2 fading — re-fade completes at 4 context decisions, not 10.
        assertEquals(ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.stageFor(type, ctx, inContext(own, type, ctx, 2, 8.0)));
        assertEquals(ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.stageFor(type, ctx, inContext(own, type, ctx, 3, 8.0)));
        assertEquals(ScaffoldingPolicy.Stage.OWN,
                ScaffoldingPolicy.stageFor(type, ctx, inContext(own, type, ctx, 4, 8.0)));
        // The standard context is unaffected by the novel-context detour.
        assertEquals(ScaffoldingPolicy.Stage.OWN, ScaffoldingPolicy.stageFor(
                type, "", inContext(own, type, ctx, 1, 8.0)));
    }

    @Test
    public void newContextWithBaseNotYetOwnFallsBackToTypeRule() {
        String type = ScaffoldingPolicy.TYPE_CRISIS;
        String ctx = ScaffoldingPolicy.CONTEXT_RED_CARD_CRISIS;
        List<ScaffoldingPolicy.Record> fading = evidence(type, 5, 8.0);
        assertEquals(ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.stageFor(type, ctx, fading));
        // After the 2 guided context decisions the base rule applies: still FADING
        // (7 scored total), not OWN — the fast re-fade needs an OWN base.
        assertEquals(ScaffoldingPolicy.Stage.FADING,
                ScaffoldingPolicy.stageFor(type, ctx, inContext(fading, type, ctx, 2, 8.0)));
    }

    @Test
    public void hintsAndPromptsFollowTheStage() {
        assertTrue(ScaffoldingPolicy.promptsByDefault(ScaffoldingPolicy.Stage.GUIDED));
        assertFalse(ScaffoldingPolicy.promptsByDefault(ScaffoldingPolicy.Stage.FADING));
        assertFalse(ScaffoldingPolicy.promptsByDefault(ScaffoldingPolicy.Stage.OWN));
        assertTrue(ScaffoldingPolicy.hintsVisible(ScaffoldingPolicy.Stage.GUIDED, false));
        assertFalse(ScaffoldingPolicy.hintsVisible(ScaffoldingPolicy.Stage.FADING, false));
        assertTrue(ScaffoldingPolicy.hintsVisible(ScaffoldingPolicy.Stage.FADING, true));
        // On your own means the hint button goes too, even if asked.
        assertFalse(ScaffoldingPolicy.hintsVisible(ScaffoldingPolicy.Stage.OWN, true));
        assertTrue(ScaffoldingPolicy.workedExampleVisible(ScaffoldingPolicy.Stage.GUIDED));
        assertFalse(ScaffoldingPolicy.workedExampleVisible(ScaffoldingPolicy.Stage.OWN));
    }

    @Test
    public void summaryShowsCountAndAverageWithN() {
        ScaffoldingPolicy.Summary none = ScaffoldingPolicy.summarise(
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, "", new ArrayList<>());
        assertEquals(0, none.scored);
        assertTrue(none.line().contains("no scored decisions yet"));
        ScaffoldingPolicy.Summary some = ScaffoldingPolicy.summarise(
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, "",
                evidence(ScaffoldingPolicy.TYPE_HALF_TIME_TALK, 4, 7.5));
        assertEquals(4, some.scored);
        assertEquals(7.5, some.rubricAverage, 0.001);
        assertTrue(some.line().contains("4 scored decisions"));
    }

    @Test
    public void momentMapsToDecisionType() {
        SimMoment halfTime = new SimMoment("half-time", 45, SimMoment.KIND_HALF_TIME,
                "Half-time", "", options());
        assertEquals(ScaffoldingPolicy.TYPE_HALF_TIME_TALK,
                ScaffoldingPolicy.typeForMoment(halfTime, "switch-play"));
        // A fresh-legs option is a substitution wherever it appears.
        assertEquals(ScaffoldingPolicy.TYPE_SUBSTITUTION,
                ScaffoldingPolicy.typeForMoment(halfTime, "sub-fresh-legs"));
        SimMoment red = new SimMoment("red-card-60", 60, SimMoment.KIND_RED_CARD,
                "Intensity", "", options());
        assertEquals(ScaffoldingPolicy.TYPE_CRISIS,
                ScaffoldingPolicy.typeForMoment(red, "pull-back"));
    }

    @Test
    public void matchContextMapsToNoveltyContext() {
        assertEquals(ScaffoldingPolicy.CONTEXT_CUP_FINAL,
                ScaffoldingPolicy.contextForMatchContext("Cup final"));
        assertEquals(ScaffoldingPolicy.CONTEXT_RELEGATION_FIGHT,
                ScaffoldingPolicy.contextForMatchContext("relegation six-pointer"));
        assertEquals(ScaffoldingPolicy.CONTEXT_STANDARD,
                ScaffoldingPolicy.contextForMatchContext("training match"));
        assertEquals(ScaffoldingPolicy.CONTEXT_STANDARD,
                ScaffoldingPolicy.contextForMatchContext(null));
    }

    private static List<SimOption> options() {
        List<SimOption> out = new ArrayList<>();
        out.add(new SimOption("keep-shape", "Keep shape", ""));
        return out;
    }
}
