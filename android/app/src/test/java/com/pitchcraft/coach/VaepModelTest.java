package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * VAEP-style action valuation (state-of-art lane D): synthetic cases
 * mirroring tests/vaep-model.test.js, same pinned numbers so the Java and
 * JS engines cannot drift. Pinned totals pin the arithmetic of the stated
 * coefficients — they do NOT validate the fitted coefficients against
 * real football. Pure Java — no Robolectric needed.
 */
public class VaepModelTest {

    private static StatsBombStore.Event ev(String type, String team,
                                          String player, double x, double y,
                                          Double endX, Double endY,
                                          String outcome) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.player = player;
        e.period = 1;
        e.x = x;
        e.y = y;
        e.endX = endX;
        e.endY = endY;
        e.outcome = outcome;
        e.playPattern = "Regular Play";
        return e;
    }

    private static List<StatsBombStore.Event> synth() {
        List<StatsBombStore.Event> ev = new ArrayList<>();
        String[] types = {"Pass", "Carry", "Pass", "Dribble", "Pass"};
        for (int i = 0; i < 60; i++) {
            String team = (i / 10) % 2 == 0 ? "Alpha" : "Beta";
            double x = 30 + (i % 7) * 10;
            double y = 20 + (i % 5) * 10;
            StatsBombStore.Event e = ev(types[i % 5], team,
                    team + " " + (i % 3 + 1), x, y, x + 8, y, "");
            e.id = "e" + i;
            e.minute = i / 2;
            e.second = (i % 2) * 30;
            ev.add(e);
        }
        StatsBombStore.Event goal = ev("Shot", "Alpha", "Alpha 9",
                108, 40, 120.0, 40.0, "Goal");
        goal.id = "goal";
        goal.minute = 31;
        ev.add(goal);
        return ev;
    }

    private static VaepModel.Report valued() {
        return VaepModel.value(synth(), "Alpha v Beta", "synthetic", true);
    }

    @Test
    public void knownAnswerSyntheticMatch() {
        VaepModel.Report r = valued();
        assertTrue(r.valid);
        assertEquals(61, r.converted);
        assertEquals(1.0, r.coverage, 1e-12);
        assertEquals("Alpha", r.teamTotals.get(0).label);
        assertEquals(0.917262, r.teamTotals.get(0).total, 1e-6);
        assertEquals(0.037186, r.teamTotals.get(1).total, 1e-6);
        VaepModel.Action goal = r.topActions.get(0);
        assertEquals("Alpha 9", goal.player);
        assertEquals(0.896054, goal.total, 1e-6);
        assertEquals(0.998160, goal.pScore, 1e-6);
        assertEquals("Alpha 9", r.players.get(0).label);
        assertTrue(r.players.get(0).thin());
    }

    @Test
    public void sumChecks() {
        VaepModel.Report r = valued();
        double actionSum = 0;
        for (VaepModel.Action a : r.actions) {
            assertEquals(a.total, a.offensive + a.defensive, 1e-12);
            assertTrue(a.pScore > 0 && a.pScore < 1);
            assertTrue(a.pConcede > 0 && a.pConcede < 1);
            actionSum += a.total;
        }
        double playerSum = 0;
        int playerActions = 0;
        for (VaepModel.Aggregate g : r.players) {
            playerSum += g.total;
            playerActions += g.actions;
        }
        double teamSum = 0;
        for (VaepModel.Aggregate g : r.teamTotals) teamSum += g.total;
        assertEquals(actionSum, playerSum, 1e-9);
        assertEquals(actionSum, teamSum, 1e-9);
        assertEquals(61, playerActions);
    }

    @Test
    public void telescopingSameTeamRun() {
        List<StatsBombStore.Event> ev = new ArrayList<>();
        for (int i = 0; i < 55; i++) {
            ev.add(ev("Pass", "Alpha", "Alpha 1", 40 + i * 0.5, 40,
                    45 + i * 0.5, 40.0, ""));
        }
        for (int i = 0; i < 5; i++) {
            ev.add(ev("Pass", "Beta", "Beta 1", 50, 40, 55.0, 40.0, ""));
        }
        VaepModel.Report r = VaepModel.value(ev, "telescope", "synthetic", true);
        assertTrue(r.valid);
        double sum = 0;
        for (int i = 0; i < 55; i++) sum += r.actions.get(i).total;
        VaepModel.Action kickoff = new VaepModel.Action(-1, "", 0, 0, 0,
                "", "", "Pass", VaepModel.Type.PASS, VaepModel.Result.SUCCESS,
                60, 40, 60, 40, false, false);
        double baseScore = VaepModel.pScore(kickoff, null);
        double baseConcede = VaepModel.pConcede(kickoff, null);
        assertEquals(0.010760, baseScore, 1e-6);
        assertEquals(0.000747, baseConcede, 1e-6);
        VaepModel.Action last = r.actions.get(54);
        assertEquals((last.pScore - last.pConcede) - (baseScore - baseConcede),
                sum, 1e-9);
    }

    private static VaepModel.Action act(VaepModel.Type type,
                                        VaepModel.Result result,
                                        double x, double y,
                                        double endX, double endY) {
        return new VaepModel.Action(0, "", 1, 0, 0, "A", "p", "Pass", type,
                result, x, y, endX, endY, false, false);
    }

    @Test
    public void monotonicityAndSign() {
        VaepModel.Action deep = act(VaepModel.Type.PASS,
                VaepModel.Result.SUCCESS, 30, 40, 35, 40);
        VaepModel.Action mid = act(VaepModel.Type.PASS,
                VaepModel.Result.SUCCESS, 55, 40, 65, 40);
        VaepModel.Action fin = act(VaepModel.Type.PASS,
                VaepModel.Result.SUCCESS, 90, 40, 105, 40);
        assertTrue(VaepModel.pScore(deep, null) < VaepModel.pScore(mid, null));
        assertTrue(VaepModel.pScore(mid, null) < VaepModel.pScore(fin, null));
        assertTrue(VaepModel.pConcede(deep, null)
                > VaepModel.pConcede(fin, null));
        VaepModel.Action wide = act(VaepModel.Type.PASS,
                VaepModel.Result.SUCCESS, 90, 5, 105, 5);
        assertTrue(VaepModel.pScore(fin, null) > VaepModel.pScore(wide, null));
        VaepModel.Action failed = act(VaepModel.Type.PASS,
                VaepModel.Result.FAIL, 55, 40, 65, 40);
        assertTrue(VaepModel.pScore(failed, null) < VaepModel.pScore(mid, null));
        assertTrue(VaepModel.pConcede(failed, null)
                > VaepModel.pConcede(mid, null));
        VaepModel.Action goal = act(VaepModel.Type.SHOT,
                VaepModel.Result.GOAL, 108, 40, 108, 40);
        VaepModel.Action saved = act(VaepModel.Type.SHOT,
                VaepModel.Result.SHOT_NO_GOAL, 108, 40, 108, 40);
        assertTrue(VaepModel.pScore(goal, null) > 0.9);
        assertTrue(VaepModel.pScore(saved, null) < VaepModel.pScore(goal, null));
        VaepModel.Action turnover = act(VaepModel.Type.PASS,
                VaepModel.Result.FAIL, 30, 40, 35, 40);
        VaepModel.Action kickoff = act(VaepModel.Type.PASS,
                VaepModel.Result.SUCCESS, 60, 40, 60, 40);
        assertTrue(VaepModel.pConcede(turnover, null)
                > 5 * VaepModel.pConcede(kickoff, null));
    }

    @Test
    public void conversionMappingAndCounts() {
        List<StatsBombStore.Event> ev = new ArrayList<>();
        ev.add(ev("Pressure", "A", "p", 50, 40, null, null, ""));
        ev.add(ev("Ball Receipt*", "A", "p", 50, 40, null, null, ""));
        ev.add(ev("Pass", "A", "p", 60, 40, 70.0, 40.0, "Incomplete"));
        ev.add(ev("Pass", "A", "p", 60, 40, null, null, "Pass Offside"));
        ev.add(ev("Shot", "B", "q", 108, 40, 120.0, 44.0, "Saved"));
        ev.add(ev("Interception", "B", "q", 90, 40, null, null, "Won"));
        ev.add(ev("Foul Committed", "A", "p", 30, 40, null, null, ""));
        ev.add(ev("Something Else", "A", "p", 50, 40, null, null, ""));
        ev.add(ev("Pass", "", "p", 50, 40, null, null, ""));
        StatsBombStore.Event noLoc = ev("Pass", "A", "p", 50, 40, null, null, "");
        noLoc.x = null;
        noLoc.y = null;
        ev.add(noLoc);

        // Conversion counts surface through a refused report (too few).
        VaepModel.Report r = VaepModel.value(ev, "x", "synthetic", true);
        assertFalse(r.valid);
        assertEquals(10, r.supplied);
        assertEquals(2, r.excluded);
        assertEquals(5, r.converted);
        assertEquals(1, r.skippedUnknown);
        assertEquals(1, r.skippedNoTeam);
        assertEquals(1, r.skippedNoLocation);
        assertEquals(5.0 / 8.0, r.coverage, 1e-12);
    }

    @Test
    public void shotStateIsWhereTakenAndMetres() {
        List<StatsBombStore.Event> ev = synth();
        VaepModel.Report r = VaepModel.value(ev, "Alpha v Beta",
                "synthetic", true);
        VaepModel.Action goal = r.actions.get(60);
        assertEquals(108.0, goal.endX, 1e-12);
        assertEquals(94.5, goal.startXm(), 1e-9);
        assertEquals(34.0, goal.startYm(), 1e-9);
    }

    @Test
    public void refusals() {
        VaepModel.Report few = VaepModel.value(synth().subList(0, 20),
                "x", "synthetic", true);
        assertFalse(few.valid);
        assertTrue(few.reasonEn.contains("only 20"));
        assertTrue(few.reasonDe.contains("nur 20"));

        List<StatsBombStore.Event> junk = synth();
        for (int i = 0; i < 60; i++) {
            junk.add(ev("Mystery", "Alpha", "x", 50, 40, null, null, ""));
        }
        VaepModel.Report lowCov = VaepModel.value(junk, "x", "synthetic", true);
        assertFalse(lowCov.valid);
        assertTrue(lowCov.reasonEn.contains("converted"));

        List<StatsBombStore.Event> oneTeam = synth();
        for (StatsBombStore.Event e : oneTeam) e.team = "Alpha";
        VaepModel.Report one = VaepModel.value(oneTeam, "x", "synthetic", true);
        assertFalse(one.valid);
        assertTrue(one.reasonEn.contains("exactly two"));
        assertTrue(one.guidedEn()[1].contains("does not prove"));
    }

    @Test
    public void honestyLabelsEverywhere() {
        VaepModel.Report r = valued();
        assertTrue(r.headlineEn().contains("FITTED (StatsBomb open data, 422 matches / 7 groups, grouped holdout-checked)"));
        assertTrue(r.headlineEn().contains("n=61"));
        assertTrue(r.headlineDe().contains("ANGEPASST (StatsBomb-Open-Data, 422 Spiele / 7 Gruppen"));
        assertTrue(r.guidedEn()[1].contains("FITTED (StatsBomb open data, 422 matches / 7 groups, grouped holdout-checked)"));
        assertTrue(r.guidedDe()[1].contains("ANGEPASST (StatsBomb-Open-Data, 422 Spiele / 7 Gruppen"));
        assertTrue(r.csvRows().get(1).contains("FITTED_STATSBOMB422_GROUPED_HOLDOUT_CHECKED"));
        VaepModel.Report sample = VaepModel.value(synth(), "Alpha v Beta",
                "synthetic", false);
        assertTrue(sample.headlineEn()
                .contains("approximate: non-contiguous sample"));
    }

    @Test
    public void guidedLeaderCarriesSelectionUncertaintyEnDe() {
        VaepModel.Report r = valued();
        String en = r.guidedEn()[0];
        assertTrue(en, en.contains("Uncertainty: leader and biggest action are picked after seeing all"));
        assertTrue(en, en.contains("no standard error"));
        String de = r.guidedDe()[0];
        assertTrue(de, de.contains("Unsicherheit: Führender und größte Aktion"));
        assertTrue(de, de.contains("keinen Standardfehler"));
    }

    private static StatsBombStore.Match calibrationMatch(long id, int passes,
                                                           int goalsEvery) {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.id = id;
        m.homeTeam = "Alpha";
        m.awayTeam = "Beta";
        for (int i = 0; i < passes; i++) {
            String team = (i / 10) % 2 == 0 ? "Alpha" : "Beta";
            StatsBombStore.Event e = ev("Pass", team, team + " 1",
                    50, 40, 60.0, 40.0, "");
            e.id = "p" + i;
            e.minute = i / 60;
            m.events.add(e);
            if (goalsEvery > 0 && i % goalsEvery == goalsEvery - 1) {
                StatsBombStore.Event g = ev("Shot", team, team + " 9",
                        108, 40, 120.0, 40.0, "Goal");
                g.id = "g" + i;
                g.minute = i / 60;
                m.events.add(g);
            }
        }
        return m;
    }

    @Test
    public void calibrationReadingGermanRefusalAndPoolHygiene() {
        StatsBombStore.Match one = calibrationMatch(7, 60, 0);
        StatsBombStore.Match sameContentOtherId = calibrationMatch(8, 60, 0);
        StatsBombStore.Match truncated = calibrationMatch(9, 60, 0);
        truncated.truncated = true;
        List<StatsBombStore.Match> pool = new ArrayList<>();
        pool.add(one);
        pool.add(sameContentOtherId);
        pool.add(truncated);
        String de = VaepModel.calibrationReading(pool, true);
        // Duplicate content counts once: 60 actions, not 120.
        assertTrue(de, de.contains("VAEP-Kalibrierung nicht gezeigt: 60 "));
        assertTrue(de, de.contains("ANGEPASST (StatsBomb-Open-Data"));
        assertTrue(de, de.contains("gezählte Spiele 1, abgeschnittene "
                + "ausgeschlossen 1, doppelte verworfen 1"));
        assertTrue(de, de.contains("keine unabhängige Validierung"));
        assertTrue(de, de.contains("pConcede"));
        assertFalse(de, de.contains("not shown"));
        String en = VaepModel.calibrationReading(pool, false);
        assertTrue(en, en.contains("VAEP calibration not shown: 60 "));
        assertTrue(en, en.contains("1 duplicates dropped"));
        assertTrue(en, en.contains("not an independent validation"));
    }

    @Test
    public void calibrationReadingShownGermanWithUncertainty() {
        // 2100 passes + a goal every 80: clears 2000 actions / 20 goals
        // in window on synthetic data (arithmetic only, not validation).
        List<StatsBombStore.Match> pool = new ArrayList<>();
        pool.add(calibrationMatch(11, 2100, 80));
        String de = VaepModel.calibrationReading(pool, true);
        assertTrue(de, de.contains("VAEP-artige pScore-Kalibrierung"));
        assertTrue(de, de.contains("Brier"));
        assertTrue(de, de.contains("kein Intervall"));
        assertTrue(de, de.contains("wirksame Stichprobe ist kleiner"));
        assertFalse(de, de.contains("calibration on pooled"));
        String en = VaepModel.calibrationReading(pool, false);
        assertTrue(en, en.contains("VAEP-style pScore calibration"));
        assertTrue(en, en.contains("carry no interval"));
        assertTrue(en, en.contains("effective sample is smaller"));
    }

    @Test
    public void restartAfterGoalDoesNotLeak() {
        List<StatsBombStore.Event> ev = synth();
        // First action after the synthetic goal: an ordinary Beta pass
        // must be valued against the kick-off baseline, not credited
        // ~+0.92 for "removing" Alpha's goal probability.
        ev.add(ev("Pass", "Beta", "Beta 1", 60, 40, 55.0, 40.0, ""));
        VaepModel.Report r = VaepModel.value(ev, "x", "synthetic", true);
        VaepModel.Action restart = r.actions.get(r.actions.size() - 1);
        assertTrue(Math.abs(restart.total) < 0.05);
    }

    @Test
    public void offPitchLocationsSkippedNeverClamped() {
        List<StatsBombStore.Event> ev = synth();
        // (200,-10) clamped to (120,0) would invent a corner-of-goal
        // state; an off-pitch end and a half-recorded end pair are
        // likewise unknown, never the start point.
        ev.add(ev("Pass", "Alpha", "Alpha 1", 200, -10, 110.0, 40.0, ""));
        ev.add(ev("Pass", "Beta", "Beta 1", 60, 40, 130.0, 40.0, ""));
        ev.add(ev("Carry", "Alpha", "Alpha 2", 60, 40, 70.0, null, ""));
        VaepModel.Report r = VaepModel.value(ev, "Alpha v Beta",
                "synthetic", true);
        assertTrue(r.valid);
        assertEquals(61, r.converted);
        assertEquals(3, r.skippedInvalidLocation);
        assertEquals(61.0 / 64.0, r.coverage, 1e-12);
        for (VaepModel.Action a : r.actions) {
            assertTrue(VaepModel.onPitch(a.startX, a.startY));
            assertTrue(VaepModel.onPitch(a.endX, a.endY));
        }
        assertTrue(r.headlineEn().contains(
                "3 event(s) carried an off-pitch/invalid location"));
        assertTrue(r.headlineEn().contains("never clamped"));
        assertTrue(r.headlineDe().contains("3 Ereignis(se)"));
        assertTrue(r.headlineDe().contains("nie aufs Spielfeld geklemmt"));
        assertTrue(r.guidedEn()[0].contains("never clamped"));
        assertTrue(r.guidedDe()[0].contains("nie aufs Spielfeld geklemmt"));
        // Boundary points are real locations and still convert.
        List<StatsBombStore.Event> edge = synth();
        edge.add(ev("Pass", "Alpha", "Alpha 1", 120, 80, 120.0, 80.0, ""));
        VaepModel.Report er = VaepModel.value(edge, "x", "synthetic", true);
        assertEquals(62, er.converted);
        assertEquals(0, er.skippedInvalidLocation);
    }

}
