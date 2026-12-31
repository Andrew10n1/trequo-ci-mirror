package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Match Lab M5 (12 Dec 2026): the verified match library, the guided
 * predict-reveal-explain mission with its three stages, and the
 * event-now-playing index. Library identities were verified live against
 * the StatsBomb open-data catalogue files named in MatchLibrary; these
 * tests pin the shape (unique ids, a mission on every match, fetch shell)
 * and the mission arithmetic, not the catalogue itself.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchLibraryMissionTest {

    private static StatsBombStore.Event shot(int minute, int second, double y,
                                             String outcome, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Shot";
        e.minute = minute;
        e.second = second;
        e.x = 105.0;
        e.y = y;
        e.team = "Argentina";
        e.player = "Lionel Messi";
        e.outcome = outcome;
        e.xg = xg;
        return e;
    }

    private static StatsBombStore.Event pass(int minute, int second) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Pass";
        e.minute = minute;
        e.second = second;
        e.x = 60.0;
        e.y = 40.0;
        e.team = "France";
        e.player = "Antoine Griezmann";
        return e;
    }

    // ---- Library ----

    @Test
    public void everyLibraryMatchIsVerifiedShapedAndHasAMission() {
        List<MatchLibrary.Entry> all = MatchLibrary.all();
        assertEquals(8, all.size());
        Set<Long> ids = new HashSet<>();
        for (MatchLibrary.Entry e : all) {
            assertTrue(e.matchId > 0);
            assertTrue("duplicate match id " + e.matchId, ids.add(e.matchId));
            assertFalse(e.homeTeam.isEmpty());
            assertFalse(e.awayTeam.isEmpty());
            assertFalse(e.date.isEmpty());
            // No naked tool: every match carries watch / predict / check
            // plus a worked example for the guided stage.
            assertFalse(e.why.isEmpty());
            assertFalse(e.watch.isEmpty());
            assertFalse(e.predict.isEmpty());
            assertFalse(e.check.isEmpty());
            assertFalse(e.workedExample.isEmpty());
            assertTrue(e.missionLine().contains(e.watch));
            assertEquals("data/matches/" + e.competitionId + "/" + e.seasonId + ".json",
                    e.cataloguePath());
            // Fetch-on-first-use shell: metadata only, no bundled events.
            StatsBombStore.Match shell = e.toStoredMatch();
            assertEquals(e.matchId, shell.id);
            assertTrue(shell.events.isEmpty());
            assertFalse(shell.sample);
            StudySession session = e.toSession();
            assertEquals(e.matchId, session.statsBombMatchId);
            assertEquals(String.valueOf(e.matchId), session.id);
        }
        assertNotNull(MatchLibrary.byMatchId(3869685L));
        assertNull(MatchLibrary.byMatchId(1L));
        assertFalse(MatchLibrary.isLibraryMatch(8658L));
    }

    @Test
    public void libraryMissionsAreGermanWholeAndStoredEnglishUnchanged() {
        for (MatchLibrary.Entry e : MatchLibrary.all()) {
            // EN display delegates byte-identical to stored fields.
            assertEquals(e.why, e.displayWhy(false));
            assertEquals(e.watch, e.displayWatch(false));
            assertEquals(e.predict, e.displayPredict(false));
            assertEquals(e.check, e.displayCheck(false));
            assertEquals(e.workedExample, e.displayWorkedExample(false));
            assertEquals(e.label(), e.label(false));
            // DE whole: every plaque word differs from EN, none empty,
            // mission line carries the German plaque labels only.
            assertFalse(e.displayWhy(true).isEmpty());
            assertFalse(e.displayWhy(true).equals(e.why));
            assertFalse(e.displayWatch(true).equals(e.watch));
            assertFalse(e.displayPredict(true).equals(e.predict));
            assertFalse(e.displayCheck(true).equals(e.check));
            assertFalse(e.displayWorkedExample(true).equals(e.workedExample));
            assertTrue(e.missionLine(true).startsWith("Beobachten: "));
            assertTrue(e.missionLine(true).contains(" Vorhersagen: "));
            assertTrue(e.missionLine(true).contains(" Pr\u00fcfen: "));
            assertFalse(e.missionLine(true).contains("Watch:"));
            assertTrue(e.label(true).contains("Finale"));
            assertFalse(e.label(true).contains(", Final "));
        }
    }

    // ---- Now-playing highlight ----

    @Test
    public void currentEventIndexFollowsSeekPauseAndPlayback() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(pass(1, 0));
        events.add(shot(15, 30, 40.0, "Saved", 0.20));
        events.add(pass(30, 0));
        // Calibrated offset 120s: video 17:35 = match 15:35, 5s after the shot.
        assertEquals(1, EventVideoSync.currentEventIndex(events, 1_055_000L, 120_000L, 10));
        // Seek back while paused: video 3:02 = match 1:02, the pass lights up.
        assertEquals(0, EventVideoSync.currentEventIndex(events, 182_000L, 120_000L, 10));
        // Between events the highlight goes dark, never the wrong moment.
        assertEquals(-1, EventVideoSync.currentEventIndex(events, 1_320_000L, 120_000L, 10));
        // Before kick-off and empty data are dark too.
        assertEquals(-1, EventVideoSync.currentEventIndex(events, 60_000L, 120_000L, 10));
        assertEquals(-1, EventVideoSync.currentEventIndex(null, 60_000L, 0L, 10));
    }

    // ---- Guided mission ----

    @Test
    public void freezesPickSpreadOutChancesAndScoreTheCall() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(pass(2, 0));
        events.add(shot(10, 0, 12.0, "Goal", 0.55));      // left channel goal
        events.add(shot(12, 0, 40.0, "Saved", 0.10));     // too close to the first
        events.add(shot(35, 0, 68.0, "Off T", 0.08));     // right channel
        events.add(shot(70, 0, 40.0, "Goal", 0.71));      // centre goal
        List<GuidedMatchMission.Freeze> freezes = GuidedMatchMission.freezes(events);
        assertEquals(3, freezes.size());
        assertEquals(GuidedMatchMission.DangerCall.LEFT, freezes.get(0).truth);
        assertEquals(GuidedMatchMission.DangerCall.RIGHT, freezes.get(1).truth);
        assertEquals(GuidedMatchMission.DangerCall.CENTRE, freezes.get(2).truth);
        // Freeze sits 8s before the chance.
        assertEquals(10 * 60_000L - GuidedMatchMission.FREEZE_BEFORE_MS,
                freezes.get(0).freezeMatchMs);
        assertTrue(freezes.get(0).question().contains("Where's the danger?"));
        assertFalse(freezes.get(0).hint().isEmpty());

        GuidedMatchMission.Reveal right = GuidedMatchMission.reveal(
                freezes.get(0), GuidedMatchMission.DangerCall.LEFT);
        assertTrue(right.correct);
        assertTrue(right.headline.contains("GOAL") || right.headline.contains("Goal"));
        assertTrue(right.headline.contains("provider xG 0.55"));
        assertTrue(right.coachKChallenge.contains("Coach K"));

        GuidedMatchMission.Reveal wrong = GuidedMatchMission.reveal(
                freezes.get(1), GuidedMatchMission.DangerCall.NO_CHANCE);
        assertFalse(wrong.correct);
        assertTrue(wrong.explanation.contains("from the right"));

        assertTrue(GuidedMatchMission.freezes(null).isEmpty());
        assertTrue(GuidedMatchMission.scoreLine(2, 3).contains("2 of 3"));
    }

    @Test
    public void scaffoldingFadesWithEvidenceAndSoloEchoesTheRead() {
        // New task type starts guided; solo is suggested after enough calls.
        assertEquals(GuidedMatchMission.Stage.GUIDED,
                GuidedMatchMission.stageForEvidence(0));
        assertEquals(GuidedMatchMission.Stage.GUIDED,
                GuidedMatchMission.stageForEvidence(
                        GuidedMatchMission.SOLO_AFTER_ANSWERED - 1));
        assertEquals(GuidedMatchMission.Stage.SOLO,
                GuidedMatchMission.stageForEvidence(
                        GuidedMatchMission.SOLO_AFTER_ANSWERED));

        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(shot(20, 0, 40.0, "Saved", 0.30));
        GuidedMatchMission.Freeze freeze = GuidedMatchMission.freezes(events).get(0);
        GuidedMatchMission.Reveal solo = GuidedMatchMission.reveal(freeze,
                GuidedMatchMission.DangerCall.LEFT, GuidedMatchMission.Stage.SOLO,
                "Cutback from the left, full-back is spare");
        assertFalse(solo.correct);
        assertTrue(solo.explanation.contains("Cutback from the left"));
        assertTrue(solo.explanation.contains("Rubric:"));
    }
}
