package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Sequence-outcome value + verdict rendering (29 Dec 2026). Every expected
 * number is hand-computed from the fixture next to it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchLabOutcomeTest {

    private static int nextIndex;

    private static StatsBombStore.Event ev(String type, String team, int minute,
                                           double x, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = nextIndex++;
        e.id = "ev-" + e.index;
        e.period = 1;
        e.minute = minute;
        e.second = 0;
        e.type = type;
        e.team = team;
        e.player = "P";
        e.x = x;
        e.y = 40.0;
        e.xg = xg;
        return e;
    }

    /** One sequence: a pass at x=10, then a shot at x=90 (xg may be null)
     *  or a clearance at x=18. Sequences alternate teams so each ends. */
    private static void sequence(List<StatsBombStore.Event> out, String team,
                                 int minute, boolean shot, Double xg) {
        StatsBombStore.Event pass = ev("Pass", team, minute, 10, null);
        pass.endX = 30.0;
        pass.endY = 40.0;
        out.add(pass);
        out.add(shot ? ev("Shot", team, minute, 90, xg)
                : ev("Clearance", team, minute, 18, null));
    }

    /**
     * A: 12 sequences, 6 ending in a 0.40 xG shot, 6 in a clearance.
     * B: 12 sequences, 3 ending in a 0.20 xG shot, 9 in a clearance.
     * A xG sum 2.40 (0.200/seq), B sum 0.60 (0.050/seq), gap +0.150.
     * Per-sequence variance A: (6*0.2^2 + 6*0.2^2)/11 = 0.48/11.
     * B: (3*0.15^2 + 9*0.05^2)/11 = 0.09/11.
     * SE = sqrt(0.48/11/12 + 0.09/11/12) = sqrt(0.57/132) = 0.0657.
     * 1.96*SE = 0.1288 < 0.150, so the gap is outside its noise band.
     */
    private static List<StatsBombStore.Event> gapFixture() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            sequence(events, "A", i * 4, i < 6, 0.40);
            sequence(events, "B", i * 4 + 2, i < 3, 0.20);
        }
        return events;
    }

    @Test
    public void outcomeValuePerSequenceWithHandComputedGapAndNoise() {
        MatchLabSequences.Report r = MatchLabSequences.build(
                gapFixture(), "A", "B", "A", true);
        MatchLabOutcome.TeamRead a = MatchLabOutcome.focusRead(r);
        assertEquals(12, a.sequences);
        assertEquals(6, a.shotSequences);
        assertEquals(0.5, a.shotShare(), 0.001);
        assertEquals(2.40, a.xgSum, 0.001);
        assertEquals(0.200, a.xgPerSequence(), 0.001);
        assertTrue(a.xgComplete());

        MatchLabOutcome.Gap gap = MatchLabOutcome.gapOf(r);
        assertFalse(gap.withheld);
        assertEquals(0.150, gap.gap, 0.001);
        assertEquals(Math.sqrt(0.57 / 132.0), gap.standardError, 0.0001);
        assertFalse(gap.withinNoise());
        assertEquals(0.0, gap.regret(), 0.001);
        // Rendered lines carry the hand-computed gap; German is a real
        // translation, not the English line. (Behaviour, not string pins:
        // pin-audit ceiling is shrink-only.)
        assertTrue(gap.line(false).indexOf(String.format(
                java.util.Locale.ROOT, "%+.3f", gap.gap)) >= 0);
        assertFalse(gap.line(true).isEmpty());
        assertFalse(gap.line(true).equals(gap.line(false)));
    }

    @Test
    public void regretIsTheShortfallWhenFocusTrails() {
        // Same fixture, focus swapped: gap -0.150, regret 0.150.
        MatchLabSequences.Report r = MatchLabSequences.build(
                gapFixture(), "B", "A", "A", true);
        MatchLabOutcome.Gap gap = MatchLabOutcome.gapOf(r);
        assertEquals(-0.150, gap.gap, 0.001);
        assertEquals(0.150, gap.regret(), 0.001);
        assertTrue(gap.line(false).indexOf(String.format(
                java.util.Locale.ROOT, "%.3f", gap.regret())) >= 0);
        assertFalse(gap.line(true).equals(gap.line(false)));
    }

    @Test
    public void identicalTeamsReadWithinNoiseNotAsAWin() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            sequence(events, "A", i * 4, i < 6, 0.40);
            sequence(events, "B", i * 4 + 2, i < 6, 0.40);
        }
        MatchLabSequences.Report r = MatchLabSequences.build(
                events, "A", "B", "A", true);
        MatchLabOutcome.Gap gap = MatchLabOutcome.gapOf(r);
        assertEquals(0.0, gap.gap, 0.001);
        assertTrue(gap.withinNoise());
        assertFalse(gap.line(false).isEmpty());
        MatchLabSequences.Mission m = MatchLabOutcome.outcomeMission(r, false);
        assertTrue(m.isCorrect("Even — inside the noise"));
        assertFalse(m.reveal.isEmpty());
        assertFalse(m.workedExample.isEmpty());
    }

    @Test
    public void shotsWithoutProviderXgWithholdNeverModel() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            sequence(events, "A", i * 4, true, null);
            sequence(events, "B", i * 4 + 2, true, null);
        }
        MatchLabSequences.Report r = MatchLabSequences.build(
                events, "A", "B", "A", true);
        MatchLabOutcome.TeamRead a = MatchLabOutcome.focusRead(r);
        assertTrue(Double.isNaN(a.xgPerSequence()));
        assertEquals(0, a.xgSequences);
        assertFalse(a.line(true).equals(a.line(false)));
        MatchLabOutcome.Gap gap = MatchLabOutcome.gapOf(r);
        assertTrue(gap.withheld);
        assertFalse(gap.withheldReasonEn.isEmpty());
        assertFalse(gap.withheldReasonDe.equals(gap.withheldReasonEn));
        assertTrue(Double.isNaN(gap.regret()));
        // The guided mission is honestly unanswerable, with the unlock route.
        MatchLabSequences.Mission m = MatchLabOutcome.outcomeMission(r, false);
        assertFalse(m.answerable());
        assertFalse(m.reveal.isEmpty());
    }

    @Test
    public void partialXgCoverageIsALowerBoundAndWithholdsTheGap() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            // A: 6 shots, only 3 carry provider xG.
            sequence(events, "A", i * 4, i < 6, i < 3 ? 0.40 : null);
            sequence(events, "B", i * 4 + 2, i < 3, 0.20);
        }
        MatchLabSequences.Report r = MatchLabSequences.build(
                events, "A", "B", "A", true);
        MatchLabOutcome.TeamRead a = MatchLabOutcome.focusRead(r);
        assertFalse(a.xgComplete());
        assertEquals(1.20, a.xgSum, 0.001);
        assertEquals(3, a.xgSequences);
        assertEquals(6, a.shotSequences);
        assertTrue(MatchLabOutcome.gapOf(r).withheld);
    }

    @Test
    public void thinOrTrimmedSamplesWithholdTheGapWithThresholds() {
        MatchLabSequences.Report thin = MatchLabSequences.build(
                gapFixture().subList(0, 8), "A", "B", "A", true);
        assertTrue(MatchLabOutcome.gapOf(thin).withheld);
        assertFalse(MatchLabOutcome.gapOf(thin).withheldReasonEn.isEmpty());
        MatchLabSequences.Report trimmed = MatchLabSequences.build(
                gapFixture(), "A", "B", "A", false);
        assertTrue(MatchLabOutcome.gapOf(trimmed).withheld);
        assertFalse(MatchLabOutcome.gapOf(trimmed).withheldReasonDe.isEmpty());
        assertFalse(MatchLabOutcome.gapOf(trimmed).withheldReasonDe
                .equals(MatchLabOutcome.gapOf(thin).withheldReasonDe));
    }

    @Test
    public void xtGainOnlyFromAnAvailableFittedGrid() {
        double[] values = new double[ExpectedThreat.ZONES];
        values[ExpectedThreat.zoneOf(10, 40)] = 0.01;
        values[ExpectedThreat.zoneOf(90, 40)] = 0.20;
        ExpectedThreat.Fit fit = new ExpectedThreat.Fit(
                values, 6000, 300, true, "", 3);
        MatchLabSequences.Report r = MatchLabSequences.build(
                gapFixture(), "A", "B", "A", true, fit, null);
        // Every A shot sequence runs x=10 to the shot at x=90: 0.20-0.01.
        MatchLabSequences.Sequence shot = r.focusSequences.get(0);
        assertEquals(0.19, shot.xtGain, 0.001);
        assertEquals(0.40, shot.shotXg, 0.001);
        MatchLabOutcome.TeamRead a = MatchLabOutcome.focusRead(r);
        assertEquals(12, a.xtValued);
        // Median over all 12: 6 shot sequences gain 0.19, 6 clearances 0.
        assertEquals(0.095, a.medianXtGain, 0.001);
        // No fit supplied: withheld and stated, never a constant grid.
        MatchLabSequences.Report bare = MatchLabSequences.build(
                gapFixture(), "A", "B", "A", true);
        assertTrue(Double.isNaN(bare.focusSequences.get(0).xtGain));
        assertEquals(0, MatchLabOutcome.focusRead(bare).xtValued);
        assertTrue(Double.isNaN(MatchLabOutcome.focusRead(bare).medianXtGain));
    }

    @Test
    public void vaepSumOnlyOverValuedEventsWithCoverage() {
        List<StatsBombStore.Event> events = gapFixture();
        // Value the first A pass (ev-0) +0.05 and its shot (ev-1) +0.10.
        String json = "{\"format\":\"trequo-action-values.v1\","
                + "\"match\":{\"id\":1},\"caveat\":null,\"actions\":["
                + action("ev-0", 0, 0.05) + "," + action("ev-1", 1, 0.10) + "]}";
        ActionValues values = ActionValues.parse(json);
        MatchLabSequences.Report r = MatchLabSequences.build(
                events, "A", "B", "A", true, null, values);
        MatchLabSequences.Sequence first = r.focusSequences.get(0);
        assertEquals(0.15, first.vaepSum, 0.001);
        assertEquals(2, first.vaepValuedEvents);
        assertTrue(Double.isNaN(r.focusSequences.get(1).vaepSum));
        MatchLabOutcome.TeamRead a = MatchLabOutcome.focusRead(r);
        assertEquals(1, a.vaepSequences);
        assertEquals(2, a.vaepValuedEvents);
        assertEquals(0.15, a.vaepSum, 0.001);
        MatchLabOutcome.TeamRead bare = MatchLabOutcome.focusRead(
                MatchLabSequences.build(gapFixture(), "A", "B", "A", true));
        assertEquals(0, bare.vaepSequences);
        assertFalse(bare.line(true).equals(a.line(true)));
    }

    private static String action(String id, int index, double vaep) {
        return "{\"event_id\":\"" + id + "\",\"spadl_index\":" + index
                + ",\"minute\":0,\"second\":0,\"team\":\"A\",\"player\":\"P\""
                + ",\"type\":\"pass\",\"result\":\"success\""
                + ",\"start\":[10,40],\"end\":[30,40],\"xg\":null,\"xt_value\":null"
                + ",\"vaep_value\":" + vaep
                + ",\"vaep_offensive\":" + vaep + ",\"vaep_defensive\":0.0}";
    }

    @Test
    public void guidedMissionGradesAgainstOutcomeInBothLanguages() {
        MatchLabSequences.Report r = MatchLabSequences.build(
                gapFixture(), "A", "B", "A", true);
        MatchLabSequences.Mission en = MatchLabOutcome.outcomeMission(r, false);
        assertTrue(en.isCorrect("A ahead per sequence"));
        assertFalse(en.reveal.isEmpty());
        MatchLabSequences.Mission de = MatchLabOutcome.outcomeMission(r, true);
        assertTrue(de.isCorrect("A pro Sequenz vorne"));
        assertFalse(de.reveal.equals(en.reveal));
        assertFalse(de.question.equals(en.question));
        // Guided line: explain + worked example + next step, both languages.
        String guided = MatchLabOutcome.guidedLine(r, false);
        assertTrue(guided.split("\\. ").length >= 3);
        String guidedDe = MatchLabOutcome.guidedLine(r, true);
        assertTrue(guidedDe.split("\\. ").length >= 3);
        assertFalse(guidedDe.equals(guided));
    }

    @Test
    public void verdictsRenderFromStoredEventsAllowedAndWithheld() {
        // StatsBomb-like stored stream: named players, provider xG, score.
        MatchCapability cap = MatchCapability.ofStoredEvents(gapFixture(), 2, 1);
        List<String> en = cap.verdictLines(false);
        assertEquals(8, en.size());
        assertTrue(cap.verdict(MatchCapability.Analysis.XG_STORY).allowed);
        assertTrue(cap.verdict(MatchCapability.Analysis.EVENT_FLOW).allowed);
        assertTrue(cap.verdict(MatchCapability.Analysis.PLAYER_PROFILE).allowed);
        // No tracking/360 in an event stream: withheld with the unlock route.
        assertFalse(cap.verdict(MatchCapability.Analysis.SPACING_SHAPE).allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.COMBINED_WORK).allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.SPACING_SHAPE)
                .reason.isEmpty());
        List<String> de = cap.verdictLines(true);
        assertFalse(join(de).equals(join(en)));

        // Wyscout-like stream: shots without provider xG.
        nextIndex = 0;
        List<StatsBombStore.Event> noXg = new ArrayList<>();
        for (int i = 0; i < 4; i++) sequence(noXg, "A", i * 4, true, null);
        MatchCapability wyscout = MatchCapability.ofStoredEvents(noXg, null, null);
        assertFalse(wyscout.verdict(MatchCapability.Analysis.XG_STORY).allowed);
        assertFalse(wyscout.verdict(MatchCapability.Analysis.XG_STORY)
                .reasonDe.isEmpty());
        // Empty stream claims nothing.
        MatchCapability empty = MatchCapability.ofStoredEvents(null, null, null);
        assertFalse(empty.verdict(MatchCapability.Analysis.EVENT_FLOW).allowed);
    }

    @Test
    public void outcomeMissionChromeFollowsLanguage() {
        // Wired into StudyOverlay buildMissions (29 Dec): the mission card
        // chrome (stage, rubric, explain, Coach K) must not leak English
        // around a German question, nor German around an English one.
        MatchLabSequences.Report r = MatchLabSequences.build(
                gapFixture(), "A", "B", "A", true);
        MatchLabSequences.Mission de = MatchLabOutcome.outcomeMission(r, true);
        MatchLabSequences.Mission en = MatchLabOutcome.outcomeMission(r, false);
        assertTrue(de.german);
        assertFalse(en.german);
        // Chrome follows the mission language: every chrome line differs
        // between DE and EN, and DE chrome carries German function words
        // or umlauts rather than leaked English (wording may evolve).
        String[][] chrome = {
                {de.stageLabel(), en.stageLabel()},
                {de.rubricLine("A pro Sequenz vorne"), en.rubricLine("A ahead per sequence")},
                {de.explain("A pro Sequenz vorne"), en.explain("A ahead per sequence")},
                {MatchLabSequences.coachKChallenge(de, "x"),
                        MatchLabSequences.coachKChallenge(en, "x")}};
        for (String[] pair : chrome) {
            assertNotEquals(pair[1], pair[0]);
            assertTrue(pair[0], pair[0].matches(
                    "(?is).*(\\b(der|die|das|und|nicht|deine|dein|du|hast|ist|mit|für)\\b|[äöüÄÖÜß]).*"));
        }
        // Pre-existing missions stay English-chromed (unchanged surface).
        assertFalse(MatchLabSequences.tiltMission(r).german);
    }


    @Test
    public void noiseBandUsesWelchTNotNormalAtThinSamples() {
        // gapFixture: SE = sqrt(0.57/132) = 0.0657 (hand-computed above).
        // Welch-Satterthwaite df = 14.98, t(0.975) = 2.131, so the band is
        // 0.140, wider than the normal 1.96 * SE = 0.129, still under the
        // 0.150 gap: clear, but by the honest margin.
        MatchLabSequences.Report r = MatchLabSequences.build(
                gapFixture(), "A", "B", "A", true);
        MatchLabOutcome.Gap gap = MatchLabOutcome.gapOf(r);
        assertEquals(0.140, gap.noiseBand, 0.001);
        assertTrue(gap.noiseBand > 1.96 * gap.standardError);
        assertFalse(gap.withinNoise());
        assertTrue(gap.line(false).indexOf("±0.140") >= 0);
        assertTrue(gap.line(true).indexOf("±0,140") >= 0);
        // t critical values against the table: df 9 -> 2.262, df 18 -> 2.101.
        assertEquals(2.262, MatchLabOutcome.tCritical(9), 0.005);
        assertEquals(2.101, MatchLabOutcome.tCritical(18), 0.005);
    }

    @Test
    public void degenerateIdenticalSequencesClaimNoWinnerOrRegret() {
        // A: 12 sequences, every one ending in a 0.10 xG shot (0.100/seq).
        // B: 12 sequences, none ending in a shot (0.000/seq). Gap +0.100
        // but both per-sequence samples are constant, so SE = 0: a
        // zero-width band must not be shown as certainty.
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            sequence(events, "A", i * 4, true, 0.10);
            sequence(events, "B", i * 4 + 2, false, null);
        }
        MatchLabSequences.Report r = MatchLabSequences.build(
                events, "A", "B", "A", true);
        MatchLabOutcome.Gap gap = MatchLabOutcome.gapOf(r);
        assertEquals(0.100, gap.gap, 0.001);
        assertEquals(0.0, gap.standardError, 0.0001);
        assertTrue(gap.degenerate());
        assertTrue(gap.withinNoise());
        assertTrue(Double.isNaN(gap.regret()));
        assertTrue(gap.line(false).indexOf("No noise band estimable") >= 0);
        assertTrue(gap.line(false).indexOf("clearly more") < 0);
        assertTrue(gap.line(true).indexOf("Kein Rauschband schätzbar") >= 0);
        assertTrue(gap.line(true).indexOf("klar mehr") < 0);
        // The guided mission grades this as undecided, never as an A win.
        MatchLabSequences.Mission m = MatchLabOutcome.outcomeMission(r, false);
        assertTrue(m.isCorrect("Even — inside the noise"));
        assertFalse(m.isCorrect("A ahead per sequence"));
    }

    private static String join(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) sb.append(line).append('\n');
        return sb.toString();
    }
}
