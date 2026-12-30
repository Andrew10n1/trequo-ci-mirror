package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Lane M4 fixtures, hand-computed. One match, Alpha v Beta:
 * Alpha shots regular .50 (goal) + corner .20 + counter .10 + free kick .05 = .85 xG;
 * progressive passes left 1, centre 1 (tie reads left, first lane);
 * 1 pressure, 10 Beta passes = 10.0 per 100 = medium band;
 * Beta shots left .40, centre .10, right .20 xG, so the weak lane is left.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OppositionReportTest {

    private static StatsBombStore.Event ev(int index, String type, String team, String player,
            double x, double y, Double endX, Double endY, String pattern, Double xg,
            String outcome, int minute, int second) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = index; e.period = 1; e.type = type; e.team = team; e.player = player;
        e.x = x; e.y = y; e.endX = endX; e.endY = endY;
        e.playPattern = pattern; e.xg = xg; e.outcome = outcome;
        e.minute = minute; e.second = second;
        return e;
    }

    private static StatsBombStore.Match fixture() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.id = 1; m.homeTeam = "Alpha"; m.awayTeam = "Beta";
        int i = 0;
        m.events.add(ev(i++, "Pass", "Alpha", "A One", 60, 10, 75.0, 10.0, "Regular Play", null, "", 5, 0));
        m.events.add(ev(i++, "Pass", "Alpha", "A One", 60, 40, 72.0, 40.0, "Regular Play", null, "", 6, 0));
        m.events.add(ev(i++, "Pass", "Alpha", "A Two", 60, 70, 65.0, 70.0, "Regular Play", null, "", 7, 0));
        m.events.add(ev(i++, "Shot", "Alpha", "A One", 108, 40, null, null, "Regular Play", 0.50, "Goal", 20, 0));
        m.events.add(ev(i++, "Shot", "Alpha", "A Two", 110, 38, null, null, "From Corner", 0.20, "Saved", 30, 0));
        m.events.add(ev(i++, "Shot", "Alpha", "A One", 100, 45, null, null, "From Counter", 0.10, "Off T", 40, 0));
        m.events.add(ev(i++, "Shot", "Alpha", "A Two", 95, 40, null, null, "From Free Kick", 0.05, "Off T", 50, 0));
        // Beta: 9 plain passes, then the pass the press meets (10 opponent passes total).
        for (int k = 0; k < 9; k++) {
            m.events.add(ev(i++, "Pass", "Beta", "B One", 50, 40, 55.0, 40.0,
                    "Regular Play", null, "", 8, k));
        }
        m.events.add(ev(i++, "Pressure", "Alpha", "A One", 90, 40, null, null, "Regular Play", null, "", 10, 0));
        m.events.add(ev(i++, "Pass", "Beta", "B One", 92, 40, 95.0, 40.0,
                "Regular Play", null, "Incomplete", 10, 2));
        m.events.add(ev(i++, "Shot", "Beta", "B One", 108, 10, null, null, "Regular Play", 0.40, "Saved", 60, 0));
        m.events.add(ev(i++, "Shot", "Beta", "B One", 108, 40, null, null, "Regular Play", 0.10, "Saved", 70, 0));
        m.events.add(ev(i++, "Shot", "Beta", "B One", 108, 70, null, null, "Regular Play", 0.20, "Goal", 90, 0));
        // Pad to the full-match event floor with neutral events (no team,
        // no location, minute 0): full coverage without moving any
        // hand-computed aggregate above.
        while (m.events.size() < MatchEngine.MIN_EVENTS_FULL) {
            StatsBombStore.Event filler = new StatsBombStore.Event();
            filler.index = i++; filler.period = 1; filler.type = "Half Start";
            m.events.add(filler);
        }
        return m;
    }

    @Test
    public void reportArithmeticMatchesHandComputedFixture() {
        OppositionReport r = OppositionReport.build(
                Collections.singletonList(fixture()), "Alpha");
        assertEquals(1, r.matches);
        assertEquals(90, r.minutesApprox);
        assertEquals(4, r.shots);
        assertEquals(0.85, r.xg, 0.0001);
        assertEquals(1, r.goals);
        assertEquals("regular", r.threats.get(0).id);
        assertEquals("corner", r.threats.get(1).id);
        assertEquals("counter", r.threats.get(2).id);
        assertEquals(1, r.pressures);
        assertEquals(10, r.opponentPasses);
        assertEquals(10.0, r.pressuresPer100OppPasses(), 0.0001);
        assertEquals("medium", r.pressingBand());
        assertEquals(1, r.triggersMet);
        assertEquals(Integer.valueOf(1), r.triggerOutcomes.get("forced error"));
        assertEquals(1, r.progressiveByLane[0]);
        assertEquals(1, r.progressiveByLane[1]);
        assertEquals(0, r.progressiveByLane[2]);
        assertEquals("left", r.topBuildUpLane());
        assertEquals("left", r.weakZones.get(0).lane);
        assertEquals(0.40, r.weakZones.get(0).xg, 0.0001);
        assertTrue(r.thinWarning().contains("Thin sample: 1 match"));
        assertTrue(r.sampleLine().contains("1 match"));
        // Shape: A One in-possession events = 2 passes + 2 shots.
        assertEquals("A One", r.shapeIn.get(0).player);
        assertEquals(4, r.shapeIn.get(0).events);
    }

    @Test
    public void draftGradingScoresAndExplainsGaps() {
        OppositionReport r = OppositionReport.build(
                Collections.singletonList(fixture()), "Alpha");
        OppositionReport.Grade perfect = r.grade(new OppositionReport.Draft(
                Arrays.asList("regular", "corner", "counter"), "medium", "left"));
        assertEquals(5, perfect.max);
        assertEquals(5, perfect.score);
        assertTrue(perfect.passed());

        OppositionReport.Grade wrong = r.grade(new OppositionReport.Draft(
                Arrays.asList("freekick", "other", "corner"), "high", "right"));
        // Only corner is in the top three.
        assertEquals(1, wrong.score);
        String joined = String.join("\n", wrong.lines);
        assertTrue(joined.contains("Threat missed"));
        assertTrue(joined.contains("Pressing missed"));
        assertTrue(joined.contains("Build-up missed"));
        assertTrue(joined.contains("Sample warning"));

        assertEquals(1, r.gradeWeakZone("left").score);
        assertEquals(0, r.gradeWeakZone("right").score);
    }

    @Test
    public void exportIsTraceableAndHonest() {
        OppositionReport r = OppositionReport.build(
                Collections.singletonList(fixture()), "Alpha");
        String text = r.toText();
        assertTrue(text.contains("event-derived"));
        assertTrue(text.contains("StatsBomb Public Data User Agreement"));
        assertTrue(text.contains("WARNING: Thin sample"));
        String html = r.toHtml();
        assertTrue(html.contains("<svg"));
        assertTrue(html.contains("Weak zones"));
        assertEquals("A&lt;B&gt;&amp;", OppositionReport.esc("A<B>&"));
    }

    @Test
    public void scaffoldingFadesWithPassedEvidence() {
        assertEquals(OppositionReport.STAGE_GUIDED, OppositionReport.stageFor(0));
        assertEquals(OppositionReport.STAGE_OWN, OppositionReport.stageFor(1));
        assertEquals(OppositionReport.STAGE_OWN, OppositionReport.stageFor(5));
        assertTrue(OppositionReport.stageLabel(1).contains("Guided"));
        assertTrue(OppositionReport.stageLabel(2).contains("Try on my own"));
    }

    @Test
    public void emptyAndUnknownTeamDegrade() {
        OppositionReport r = OppositionReport.build(
                Collections.<StatsBombStore.Match>emptyList(), "Nobody");
        assertEquals(0, r.matches);
        assertTrue(r.thinWarning().contains("No imported matches"));
        assertEquals("unknown", r.pressingBand());
        List<String> teams = OppositionReport.teamsIn(
                Collections.singletonList(fixture()));
        assertEquals(Arrays.asList("Alpha", "Beta"), teams);
    }

    @Test
    public void trimmedSamplesExcludedFromAggregatesAndMatches() {
        OppositionReport full = OppositionReport.build(
                Collections.singletonList(fixture()), "Alpha");
        assertEquals(MatchEngine.MIN_EVENTS_FULL, fixture().events.size());
        assertEquals(0, full.trimmedExcluded);
        assertEquals("", full.trimmedExcludedLine(false));
        assertEquals("", full.trimmedExcludedLine(true));

        StatsBombStore.Match sample = fixture();
        sample.sample = true;
        StatsBombStore.Match truncated = fixture();
        truncated.truncated = true;
        StatsBombStore.Match underFloor = fixture();
        while (underFloor.events.size() >= MatchEngine.MIN_EVENTS_FULL) {
            underFloor.events.remove(underFloor.events.size() - 1);
        }
        assertEquals(MatchEngine.MIN_EVENTS_FULL - 1, underFloor.events.size());

        OppositionReport r = OppositionReport.build(
                Arrays.asList(fixture(), sample, truncated, underFloor), "Alpha");
        // Only the full match is evidence: every aggregate and the match
        // count equal the full-only report, the three trimmed files are
        // counted and named instead of averaged in.
        assertEquals(3, r.trimmedExcluded);
        assertEquals(full.matches, r.matches);
        assertEquals(full.teamEvents, r.teamEvents);
        assertEquals(full.opponentEvents, r.opponentEvents);
        assertEquals(full.minutesApprox, r.minutesApprox);
        assertEquals(full.shots, r.shots);
        assertEquals(full.xg, r.xg, 0.0001);
        assertEquals(full.goals, r.goals);
        assertEquals(full.pressures, r.pressures);
        assertEquals(full.opponentPasses, r.opponentPasses);
        String count = Integer.toString(r.trimmedExcluded);
        String route = "Match Study";
        assertTrue(r.trimmedExcludedLine(false).contains(count));
        assertTrue(r.trimmedExcludedLine(true).contains(count));
        assertTrue(r.trimmedExcludedLine(false).contains(route));
        assertTrue(r.trimmedExcludedLine(true).contains(route));
        assertNotEquals(r.trimmedExcludedLine(false), r.trimmedExcludedLine(true));
        assertTrue(r.thinWarning().length() > full.thinWarning().length());
        assertTrue(r.toText().contains(r.trimmedExcludedLine(false)));

        // Trimmed-only: no matches, no aggregates, exclusion still named
        // with its next step rather than a bare no-matches read.
        OppositionReport only = OppositionReport.build(
                Arrays.asList(sample, underFloor), "Alpha");
        assertEquals(0, only.matches);
        assertEquals(2, only.trimmedExcluded);
        assertEquals(0, only.shots);
        assertEquals(0, only.teamEvents);
        OppositionReport none = OppositionReport.build(
                Collections.<StatsBombStore.Match>emptyList(), "Alpha");
        assertNotEquals(none.thinWarning(), only.thinWarning());
        assertTrue(only.thinWarning().contains(only.trimmedExcludedLine(false)));
    }

    @Test
    public void germanReadingsKeepCaveatsAndUnknownXgIsNeverZero() {
        OppositionReport r = OppositionReport.build(
                Collections.singletonList(fixture()), "Alpha");
        // EN pins: full xG coverage keeps the original wording.
        assertTrue(r.chanceLine().contains("0.85 xG from 4 shots (0.21 xG per shot)"));
        assertEquals(0, r.xgUnknownShots);
        // DE readings carry the same numbers, decimal commas, caveats kept.
        assertTrue(r.sampleLine(true).contains("1 Spiel"));
        assertTrue(r.thinWarning(true).contains("Kleine Stichprobe: 1 Spiel"));
        assertTrue(r.pressingLine(true).contains("10,0 Pressings je 100 Gegnerpässe"));
        assertTrue(r.pressingLine(true).contains("abgeleitete Trigger-Regel"));
        assertTrue(r.chanceLine(true).contains("0,85 xG aus 4 Schüssen"));
        assertTrue(r.weakLine(true).contains("Spur links"));
        assertTrue(r.directionReading(true).contains("linke Spur"));
        assertTrue(r.defensiveLineReading(true).contains("zu wenige"));
        assertTrue(r.threats.get(0).line("Alpha", true).contains("Offenes Spiel: 0,50 xG"));
        assertTrue(r.setPieceLines(true).toString().contains("Schuss"));
        OppositionReport.Grade de = r.grade(new OppositionReport.Draft(
                Arrays.asList("regular", "corner", "counter"), "medium", "left"), true);
        assertEquals(5, de.score);
        assertTrue(String.join("\n", de.lines).contains("Bedrohung gelesen"));
        assertTrue(r.gradeWeakZone("left", true).lines.get(0).contains("Schwachzone gelesen"));
        assertTrue(r.toText(true).contains("Gegnerbericht — Alpha"));
        assertTrue(r.toText(true).contains("WARNUNG: Kleine Stichprobe"));
        assertTrue(r.toText(true).contains("Nur Ereignisse"));
        assertTrue(r.toHtml(true).contains("Schwachzonen"));
        assertTrue(r.toHtml(true).contains("Gegnerbericht"));

        // Unknown/invalid provider xG: excluded and counted, never 0.
        StatsBombStore.Match m = fixture();
        for (StatsBombStore.Event e : m.events) {
            if ("Shot".equals(e.type) && "Alpha".equals(e.team)
                    && "Regular Play".equals(e.playPattern)) e.xg = null;
            if ("Shot".equals(e.type) && "Alpha".equals(e.team)
                    && "From Corner".equals(e.playPattern)) e.xg = 1.5;
            if ("Shot".equals(e.type) && "Beta".equals(e.team) && e.y == 10) e.xg = null;
        }
        OppositionReport u = OppositionReport.build(
                Collections.singletonList(m), "Alpha");
        assertEquals(2, u.xgUnknownShots);
        assertEquals(0.15, u.xg, 0.0001);
        assertTrue(u.chanceLine().contains("0.15 xG from 4 shots"));
        assertTrue(u.chanceLine().contains("xG covers 2 of 4 shots"));
        assertTrue(u.chanceLine().contains("never counted as 0"));
        assertTrue(u.chanceLine(true).contains("0,15 xG aus 4 Schüssen"));
        assertTrue(u.chanceLine(true).contains("nie als 0 gezählt"));
        // All-unknown channels read "unknown", not a fake 0.00 total.
        boolean sawRegularUnknown = false;
        for (OppositionReport.Threat th : u.threats) {
            if ("regular".equals(th.id)) {
                sawRegularUnknown = th.line("Alpha").contains("xG unknown")
                        && th.line("Alpha", true).contains("xG unbekannt");
            }
        }
        assertTrue(sawRegularUnknown);
        assertTrue(u.weakLine().contains("xG covers 2 of 3 shots"));
        assertTrue(u.setPieceLines(false).toString().contains("never counted as 0"));
        assertTrue(u.setPieceLines(true).toString().contains("nie als 0 gezählt"));
        assertTrue(u.toText().contains("never counted as 0"));
        assertTrue(u.toText(true).contains("nie als 0 gezählt"));
    }

    @Test
    public void locationCoverageExcludedAndCountedNeverAssigned() {
        // Full coverage: original wording, no caveat anywhere.
        OppositionReport full = OppositionReport.build(
                Collections.singletonList(fixture()), "Alpha");
        assertEquals(0, full.lineRecorded);
        assertEquals(0, full.lineExcluded);
        assertEquals(4, full.centralKnownShots);
        assertEquals(3, full.weakZoneRecordedShots);
        assertEquals(0, full.weakZoneExcludedShots);
        assertEquals("Only 0 defensive actions in this sample "
                + "\u2014 too few to read a line from.", full.defensiveLineReading(false));
        assertTrue(full.chanceLine().contains("4 of 4 shots were central"));
        assertTrue(!full.weakLine().contains("Lane figures cover"));

        StatsBombStore.Match m = fixture();
        int i = 10000;
        // Line: 5 located clearances (mean x 40) + no-x + NaN-x + x=999.
        for (double x : new double[] {20, 30, 40, 50, 60}) {
            m.events.add(ev(i++, "Clearance", "Alpha", "A Two", x, 40, null, null,
                    "Regular Play", null, "", 80, 0));
        }
        StatsBombStore.Event noX = ev(i++, "Clearance", "Alpha", "A Two", 0, 40,
                null, null, "Regular Play", null, "", 81, 0);
        noX.x = null;
        m.events.add(noX);
        m.events.add(ev(i++, "Clearance", "Alpha", "A Two", Double.NaN, 40, null,
                null, "Regular Play", null, "", 82, 0));
        m.events.add(ev(i++, "Clearance", "Alpha", "A Two", 999, 40, null, null,
                "Regular Play", null, "", 83, 0));
        // Central: one y-only non-central shot (counts, y is enough) and
        // one NaN-y shot (excluded, never read as non-central).
        StatsBombStore.Event yOnly = ev(i++, "Shot", "Alpha", "A One", 0, 70,
                null, null, "Regular Play", 0.10, "Off T", 84, 0);
        yOnly.x = null;
        m.events.add(yOnly);
        m.events.add(ev(i++, "Shot", "Alpha", "A One", 108, Double.NaN, null, null,
                "Regular Play", 0.10, "Off T", 85, 0));
        // Weak zones: one y-only Beta shot in the left lane (counts), one
        // y=999 goal and one no-y shot (excluded, never assigned a lane).
        StatsBombStore.Event betaYOnly = ev(i++, "Shot", "Beta", "B One", 0, 10,
                null, null, "Regular Play", 0.30, "Saved", 86, 0);
        betaYOnly.x = null;
        m.events.add(betaYOnly);
        m.events.add(ev(i++, "Shot", "Beta", "B One", 108, 999, null, null,
                "Regular Play", 0.90, "Goal", 87, 0));
        StatsBombStore.Event betaNoY = ev(i++, "Shot", "Beta", "B One", 108, 40,
                null, null, "Regular Play", 0.20, "Saved", 88, 0);
        betaNoY.y = null;
        m.events.add(betaNoY);

        OppositionReport r = OppositionReport.build(
                Collections.singletonList(m), "Alpha");
        assertEquals(5, r.lineCount);
        assertEquals(8, r.lineRecorded);
        assertEquals(3, r.lineExcluded);
        assertTrue(r.defensiveLineReading(false).contains("averaged 40 yards"));
        assertTrue(r.defensiveLineReading(false).contains(
                "Figures cover 5 of 8 recorded defensive actions; 3 without "
                        + "a usable x were excluded, never assigned a place."));
        assertTrue(r.defensiveLineReading(true).contains(
                "Die Zahlen decken 5 von 8 aufgezeichneten Defensivaktionen ab; "
                        + "3 ohne nutzbares x ausgeschlossen"));
        assertEquals(6, r.shots);
        assertEquals(5, r.centralKnownShots);
        assertEquals(4, r.centralShots);
        assertTrue(r.chanceLine().contains(
                "4 of 5 shots with a usable y were central"));
        assertTrue(r.chanceLine().contains(
                "1 shot(s) without a usable y were excluded, "
                        + "never counted as non-central."));
        assertTrue(r.chanceLine(true).contains(
                "4 von 5 Schüssen mit nutzbarem y waren zentral"));
        assertTrue(r.chanceLine(true).contains("nie als nicht zentral gezählt"));
        assertEquals(6, r.weakZoneRecordedShots);
        assertEquals(2, r.weakZoneExcludedShots);
        assertEquals("left", r.weakZones.get(0).lane);
        assertEquals(2, r.weakZones.get(0).shots);
        assertEquals(0.70, r.weakZones.get(0).xg, 0.0001);
        assertTrue(r.weakLine().contains(
                "Lane figures cover 4 of 6 recorded opponent shots; 2 without "
                        + "a usable y were excluded, never assigned a lane."));
        assertTrue(r.weakLine(true).contains(
                "Die Spurwerte decken 4 von 6 aufgezeichneten Gegnerschüssen ab; "
                        + "2 ohne nutzbares y ausgeschlossen"));

        // Thin + excluded: usable count named, never the recorded total.
        StatsBombStore.Match thin = fixture();
        thin.events.add(ev(20000, "Clearance", "Alpha", "A Two", 30, 40, null,
                null, "Regular Play", null, "", 80, 0));
        thin.events.add(ev(20001, "Clearance", "Alpha", "A Two", 50, 40, null,
                null, "Regular Play", null, "", 81, 0));
        for (int k = 0; k < 3; k++) {
            StatsBombStore.Event e = ev(20002 + k, "Clearance", "Alpha", "A Two",
                    0, 40, null, null, "Regular Play", null, "", 82, k);
            e.x = null;
            thin.events.add(e);
        }
        OppositionReport t = OppositionReport.build(
                Collections.singletonList(thin), "Alpha");
        assertEquals(2, t.lineCount);
        assertEquals(5, t.lineRecorded);
        assertTrue(t.defensiveLineReading(false).contains(
                "Only 2 defensive actions with a usable x"));
        assertTrue(t.defensiveLineReading(true).contains(
                "Nur 2 Defensivaktionen mit nutzbarem x"));
        assertTrue(t.defensiveLineReading(true).contains("zu wenige"));

        // No opponent shot with a usable y: no weak lane, no fake 0.00 lane.
        StatsBombStore.Match blind = fixture();
        for (StatsBombStore.Event e : blind.events) {
            if ("Shot".equals(e.type) && "Beta".equals(e.team)) e.y = null;
        }
        OppositionReport b = OppositionReport.build(
                Collections.singletonList(blind), "Alpha");
        assertEquals(3, b.weakZoneRecordedShots);
        assertEquals(3, b.weakZoneExcludedShots);
        assertTrue(b.weakLine().contains("no weak lane can be read"));
        assertTrue(b.weakLine().contains(
                "Lane figures cover 0 of 3 recorded opponent shots"));
        assertTrue(b.weakLine(true).contains("keine Schwachspur kann gelesen werden"));
    }
}
