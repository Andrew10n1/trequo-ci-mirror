package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Guided Match Analysis: three-stage progression, state machine, data/video
 * feedback, pending-data re-check and Tested-next-time activation.
 * Robolectric runner required: org.json is the Android framework copy.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GuidedMatchAnalysisTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static GuidedMatchAnalysis.Choice videoChoice() {
        return GuidedMatchAnalysis.manual("Arsenal", "Chelsea", "2026-12-10",
                "Premier League", "abc123", "Arsenal", "VERIFIED");
    }

    private static GuidedMatchAnalysis.Choice dataChoice() {
        GuidedMatchAnalysis.Choice c = new GuidedMatchAnalysis.Choice();
        c.key = "statsbomb:42";
        c.home = "Arsenal";
        c.away = "Chelsea";
        c.date = "2026-12-10";
        c.statsBombMatchId = 42;
        c.hasEventData = true;
        return c;
    }

    private static StatsBombStore.Event event(String type, String team, int minute,
                                             double x, double y) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.minute = minute;
        e.second = 0;
        e.period = minute < 45 ? 1 : 2;
        e.x = x;
        e.y = y;
        e.position = "Center Midfield";
        e.playPattern = "Regular Play";
        return e;
    }

    /** Arsenal dominate territory/chances/set pieces; Chelsea barely feature. */
    private static StatsBombStore.Match arsenalMatch(long id) {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.id = id;
        m.homeTeam = "Arsenal";
        m.awayTeam = "Chelsea";
        m.date = "2026-12-10";
        for (int i = 0; i < 30; i++) {
            StatsBombStore.Event pass = event("Pass", "Arsenal", 5 + i, 85, 40);
            pass.endX = 95.0;
            pass.endY = 40.0;
            pass.recipient = "Winger";
            m.events.add(pass);
        }
        for (int i = 0; i < 10; i++) {
            StatsBombStore.Event pass = event("Pass", "Chelsea", 6 + i, 30, 40);
            pass.endX = 35.0;
            pass.endY = 40.0;
            m.events.add(pass);
        }
        StatsBombStore.Event shot = event("Shot", "Arsenal", 40, 108, 40);
        shot.xg = 0.60;
        shot.outcome = "Goal";
        m.events.add(shot);
        StatsBombStore.Event cornerShot = event("Shot", "Arsenal", 55, 104, 38);
        cornerShot.xg = 0.40;
        cornerShot.playPattern = "From Corner";
        m.events.add(cornerShot);
        StatsBombStore.Event recovery = event("Ball Recovery", "Arsenal", 60, 70, 40);
        m.events.add(recovery);
        StatsBombStore.Event counter = event("Shot", "Arsenal", 60, 100, 40);
        counter.second = 8;
        counter.xg = 0.30;
        m.events.add(counter);
        StatsBombStore.Event awayShot = event("Shot", "Chelsea", 70, 95, 40);
        awayShot.xg = 0.05;
        m.events.add(awayShot);
        return m;
    }

    private static void commitAllPredictions(MapStore store, String id, String choice) {
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.byId(store, id);
        for (GuidedMatchAnalysis.Prediction p : s.predictions) {
            p.choice = choice;
            p.reasoning = "Because the spare player sits between their lines and the "
                    + "first pass can be pressed without opening the switch.";
        }
        assertNotNull(GuidedMatchAnalysis.commitPredictions(
                store, id, s.predictions, "4-3-3", "4-2-3-1", 2_000));
    }

    private static void addReads(MapStore store, String id, int count) {
        String[] phases = {"buildup", "pressing", "transitions", "finalthird",
                "setpieces", "gamestate"};
        for (int i = 0; i < count; i++) {
            GuidedMatchAnalysis.Read r = new GuidedMatchAnalysis.Read();
            r.phaseId = phases[i];
            r.minute = 10 + i * 10;
            r.observation = "The spare player receives between the lines while the far "
                    + "winger stays wide and the rest defence keeps three behind the ball.";
            r.decision = "home";
            r.adjustment = "Press the first pass and protect the switch.";
            r.confidence = 4;
            assertNotNull(GuidedMatchAnalysis.addRead(store, id, r, 3_000 + i));
        }
    }

    private static GuidedMatchAnalysis.Report strongReport() {
        GuidedMatchAnalysis.Report report = new GuidedMatchAnalysis.Report();
        report.observation = "Arsenal repeatedly found the spare player between the lines, "
                + "kept width on the far side, and created their best chances from cutbacks "
                + "and one near-post corner routine while Chelsea's build-up went wide early.";
        report.interpretation = "The territory came from rest defence plus the pivot screen: "
                + "because Chelsea could not play through the middle, their clearances kept "
                + "returning and Arsenal could sustain pressure without exposing transitions.";
        report.falsification = "This reading would be wrong if Chelsea's wide build-up had "
                + "produced switches into 1v1s or if Arsenal's final-third entries had mostly "
                + "come from long shots rather than cutbacks and set pieces.";
        report.principle = "Control the middle first, then press the wide pass: the principle "
                + "transfers to any opponent whose pivot is screened and whose full-backs "
                + "receive closed against the touchline.";
        report.adjustment = "Press the full-back's first touch earlier and keep the edge "
                + "player for second balls at corners.";
        report.outcomeTitle = "Arsenal sustain final-third pressure next match";
        report.outcomeTeam = "Arsenal";
        report.outcomeMetric = OutcomeCheck.Metric.FINAL_THIRD_WINS.name();
        report.outcomeThreshold = 2;
        report.outcomeAtLeast = true;
        return report;
    }

    private static GuidedMatchAnalysis.Session completeOne(MapStore store,
                                                           GuidedMatchAnalysis.Focus focus,
                                                           StatsBombStore.Match data,
                                                           long now) {
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                store, dataChoice(), focus, now);
        assertNotNull(s);
        commitAllPredictions(store, s.id, "home");
        addReads(store, s.id, 6);
        assertNotNull(GuidedMatchAnalysis.beginReport(store, s.id, now + 10));
        GuidedMatchAnalysis.Session fed = GuidedMatchAnalysis.commitReport(
                store, s.id, strongReport(), data, now + 20);
        assertNotNull(fed);
        return GuidedMatchAnalysis.complete(store, s.id, now + 30);
    }

    @Test
    public void firstOfTypeStartsGuidedAndCannotBeForcedSolo() {
        MapStore store = new MapStore();
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                store, videoChoice(), GuidedMatchAnalysis.Focus.SET_PIECES, 1_000,
                GuidedMatchAnalysis.Stage.SOLO);
        assertNotNull(s);
        assertEquals(GuidedMatchAnalysis.Stage.GUIDED, s.attemptStage);
        assertEquals(GuidedMatchAnalysis.Scaffold.FULL, s.scaffold);
        assertEquals(GuidedMatchAnalysis.State.BRIEF, s.state);
        assertTrue(s.pendingData);
    }

    @Test
    public void manualNewMatchRequiresVerifiedOfficialVideo() {
        assertNull(GuidedMatchAnalysis.manual("Arsenal", "Chelsea", "2026-12-10",
                "Premier League", "abc", "Arsenal", "UNKNOWN"));
        assertNull(GuidedMatchAnalysis.manual("Arsenal", "Chelsea", "2026-12-10",
                "Premier League", "abc", "Someone Else", "MISMATCH"));
        GuidedMatchAnalysis.Choice ok = videoChoice();
        assertNotNull(ok);
        assertFalse(ok.hasEventData);
        assertTrue(ok.dataLabel().contains("No event data for this match yet"));
    }

    @Test
    public void predictionsCommitBeforeWalkthroughAndReadsBeforeReport() {
        MapStore store = new MapStore();
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                store, dataChoice(), GuidedMatchAnalysis.Focus.FULL_MATCH, 1_000);
        assertNotNull(s);
        GuidedMatchAnalysis.Read early = new GuidedMatchAnalysis.Read();
        early.phaseId = "buildup";
        early.observation = "Too early.";
        early.decision = "home";
        assertNull(GuidedMatchAnalysis.addRead(store, s.id, early, 1_100));

        // Missing one prediction choice blocks the brief commit.
        GuidedMatchAnalysis.Session loaded = GuidedMatchAnalysis.byId(store, s.id);
        loaded.predictions.get(0).choice = "home";
        assertNull(GuidedMatchAnalysis.commitPredictions(
                store, s.id, loaded.predictions, "", "", 1_200));

        commitAllPredictions(store, s.id, "home");
        addReads(store, s.id, 2);
        assertNull(GuidedMatchAnalysis.beginReport(store, s.id, 4_000));
        addReads(store, s.id, 3);
        assertNotNull(GuidedMatchAnalysis.beginReport(store, s.id, 4_100));
    }

    @Test
    public void dataFeedbackChecksPredictionsAndRecordsEvidenceOnce() {
        MapStore store = new MapStore();
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                store, dataChoice(), GuidedMatchAnalysis.Focus.FULL_MATCH, 1_000);
        commitAllPredictions(store, s.id, "home");
        addReads(store, s.id, 6);
        assertNotNull(GuidedMatchAnalysis.beginReport(store, s.id, 4_000));
        GuidedMatchAnalysis.Session fed = GuidedMatchAnalysis.commitReport(
                store, s.id, strongReport(), arsenalMatch(42), 5_000);
        assertNotNull(fed);
        assertEquals(GuidedMatchAnalysis.State.FEEDBACK, fed.state);
        assertEquals(GuidedMatchAnalysis.Stage.FEEDBACK, fed.currentStage());
        assertFalse(fed.pendingData);
        for (GuidedMatchAnalysis.Prediction p : fed.predictions) {
            if ("territory".equals(p.id) || "chances".equals(p.id)
                    || "setpieces".equals(p.id)) {
                assertEquals(p.id, GuidedMatchAnalysis.Verdict.CONFIRMED, p.verdict);
                assertFalse(p.evidenceLine.isEmpty());
            }
        }
        assertTrue(fed.rubricAverage() >= 5.0);
        assertTrue(fed.evidenceRecorded);
        assertEquals("SCHEDULED", fed.outcomeStatus);
        String practice = store.get("practice.submissions." + s.id, "");
        assertFalse(practice.isEmpty());
        // A second commit is refused, so evidence cannot double-record.
        assertNull(GuidedMatchAnalysis.commitReport(
                store, s.id, strongReport(), arsenalMatch(42), 6_000));
        assertEquals(practice, store.get("practice.submissions." + s.id, ""));
    }

    @Test
    public void videoOnlyFeedbackIsHonestAndRechecksWhenDataArrives() {
        MapStore store = new MapStore();
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                store, videoChoice(), GuidedMatchAnalysis.Focus.FULL_MATCH, 1_000);
        commitAllPredictions(store, s.id, "home");
        addReads(store, s.id, 6);
        assertNotNull(GuidedMatchAnalysis.beginReport(store, s.id, 4_000));
        GuidedMatchAnalysis.Session fed = GuidedMatchAnalysis.commitReport(
                store, s.id, strongReport(), null, 5_000);
        assertNotNull(fed);
        assertTrue(fed.pendingData);
        assertTrue(fed.feedbackLines.get(0).contains("No event data for this match yet"));
        for (GuidedMatchAnalysis.Read r : fed.reads) {
            assertEquals(GuidedMatchAnalysis.Verdict.PENDING_DATA, r.verdict);
        }
        assertNotNull(GuidedMatchAnalysis.complete(store, s.id, 6_000));
        String practiceBefore = store.get("practice.submissions." + s.id, "");

        List<GuidedMatchAnalysis.Session> changed = GuidedMatchAnalysis.recheckPending(
                store, Collections.singletonList(arsenalMatch(99)), 7_000);
        assertEquals(1, changed.size());
        GuidedMatchAnalysis.Session rechecked = GuidedMatchAnalysis.byId(store, s.id);
        assertFalse(rechecked.pendingData);
        assertEquals(99, rechecked.choice.statsBombMatchId);
        assertEquals(7_000, rechecked.dataRecheckedAtMs);
        assertEquals(GuidedMatchAnalysis.Verdict.CONFIRMED,
                rechecked.predictions.get(0).verdict);
        // Re-check never re-records rubric evidence.
        assertEquals(practiceBefore, store.get("practice.submissions." + s.id, ""));
        // And it does not re-run once data is attached.
        assertTrue(GuidedMatchAnalysis.recheckPending(
                store, Collections.singletonList(arsenalMatch(99)), 8_000).isEmpty());
    }

    @Test
    public void recheckRefusesAmbiguousTeamPairWithoutDate() {
        MapStore store = new MapStore();
        GuidedMatchAnalysis.Choice noDate = GuidedMatchAnalysis.manual(
                "Arsenal", "Chelsea", "", "Premier League", "abc", "Arsenal", "VERIFIED");
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                store, noDate, GuidedMatchAnalysis.Focus.FULL_MATCH, 1_000);
        commitAllPredictions(store, s.id, "home");
        addReads(store, s.id, 3);
        assertNotNull(GuidedMatchAnalysis.beginReport(store, s.id, 4_000));
        assertNotNull(GuidedMatchAnalysis.commitReport(store, s.id, strongReport(), null, 5_000));
        List<StatsBombStore.Match> two = new ArrayList<>();
        two.add(arsenalMatch(99));
        StatsBombStore.Match other = arsenalMatch(100);
        other.date = "2025-01-01";
        two.add(other);
        assertTrue(GuidedMatchAnalysis.recheckPending(store, two, 7_000).isEmpty());
        assertTrue(GuidedMatchAnalysis.byId(store, s.id).pendingData);
    }

    @Test
    public void scaffoldingFadesWithEvidencePerFocusType() {
        MapStore store = new MapStore();
        StatsBombStore.Match data = arsenalMatch(42);
        GuidedMatchAnalysis.Session first = completeOne(
                store, GuidedMatchAnalysis.Focus.FULL_MATCH, data, 10_000);
        assertNotNull(first);
        assertTrue("strong report should score well, was " + first.rubricAverage(),
                first.rubricAverage() >= 6.0);

        GuidedMatchAnalysis.Progression afterOne = GuidedMatchAnalysis.progression(
                store, GuidedMatchAnalysis.Focus.FULL_MATCH);
        assertEquals(GuidedMatchAnalysis.Stage.GUIDED, afterOne.stage);
        assertEquals(GuidedMatchAnalysis.Scaffold.LIGHT, afterOne.scaffold);

        // A new type still starts guided/full despite full-match evidence.
        GuidedMatchAnalysis.Progression setPieces = GuidedMatchAnalysis.progression(
                store, GuidedMatchAnalysis.Focus.SET_PIECES);
        assertEquals(GuidedMatchAnalysis.Stage.GUIDED, setPieces.stage);
        assertEquals(GuidedMatchAnalysis.Scaffold.FULL, setPieces.scaffold);

        completeOne(store, GuidedMatchAnalysis.Focus.FULL_MATCH, data, 20_000);
        GuidedMatchAnalysis.Progression afterTwo = GuidedMatchAnalysis.progression(
                store, GuidedMatchAnalysis.Focus.FULL_MATCH);
        if (afterTwo.averageRubric >= 7.0) {
            assertEquals(GuidedMatchAnalysis.Stage.SOLO, afterTwo.stage);
            assertEquals(GuidedMatchAnalysis.Scaffold.NONE, afterTwo.scaffold);
        } else {
            completeOne(store, GuidedMatchAnalysis.Focus.FULL_MATCH, data, 30_000);
            GuidedMatchAnalysis.Progression afterThree = GuidedMatchAnalysis.progression(
                    store, GuidedMatchAnalysis.Focus.FULL_MATCH);
            assertEquals(GuidedMatchAnalysis.Stage.SOLO, afterThree.stage);
            assertEquals(GuidedMatchAnalysis.Scaffold.NONE, afterThree.scaffold);
        }
    }

    @Test
    public void soloAttemptGetsNoPhaseRevealBeforeReport() {
        MapStore store = new MapStore();
        StatsBombStore.Match data = arsenalMatch(42);
        completeOne(store, GuidedMatchAnalysis.Focus.FULL_MATCH, data, 10_000);
        GuidedMatchAnalysis.Session solo = GuidedMatchAnalysis.create(
                store, dataChoice(), GuidedMatchAnalysis.Focus.FULL_MATCH, 20_000,
                GuidedMatchAnalysis.Stage.SOLO);
        assertNotNull(solo);
        assertEquals(GuidedMatchAnalysis.Stage.SOLO, solo.attemptStage);
        assertEquals("", GuidedMatchAnalysis.phaseReveal(solo, data, "buildup"));

        GuidedMatchAnalysis.Session guided = GuidedMatchAnalysis.create(
                store, dataChoice(), GuidedMatchAnalysis.Focus.PRESSING, 21_000);
        assertNotNull(guided);
        assertFalse(GuidedMatchAnalysis.phaseReveal(guided, data, "pressing").isEmpty());
    }

    @Test
    public void outcomeActivatesOnlyOnLaterImport() {
        MapStore store = new MapStore();
        GuidedMatchAnalysis.Session s = completeOne(
                store, GuidedMatchAnalysis.Focus.FULL_MATCH, arsenalMatch(42), 10_000);
        assertEquals("SCHEDULED", s.outcomeStatus);

        StatsBombStore.Match later = arsenalMatch(77);
        later.awayTeam = "Liverpool";
        Map<Long, Long> importedAt = new HashMap<>();
        importedAt.put(77L, 5_000L); // imported before the report: must not judge it
        assertTrue(GuidedMatchAnalysis.activateOutcomeChecks(
                store, Collections.singletonList(later), importedAt, 11_000).isEmpty());

        importedAt.put(77L, 12_000L);
        List<GuidedMatchAnalysis.Session> changed = GuidedMatchAnalysis.activateOutcomeChecks(
                store, Collections.singletonList(later), importedAt, 12_500);
        assertEquals(1, changed.size());
        GuidedMatchAnalysis.Session activated = GuidedMatchAnalysis.byId(store, s.id);
        assertEquals("ACTIVATED", activated.outcomeStatus);
        assertFalse(activated.outcomeCheckId.isEmpty());
        assertFalse(OutcomeCheck.all(store).isEmpty());
    }

    @Test
    public void assignmentContinuesActiveThenAssignsNextFocus() {
        MapStore store = new MapStore();
        GuidedMatchAnalysis.Assignment first = GuidedMatchAnalysis.assignment(store, 1_000);
        assertTrue(first.due);
        assertEquals(GuidedMatchAnalysis.Focus.FULL_MATCH, first.focus);

        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                store, videoChoice(), GuidedMatchAnalysis.Focus.FULL_MATCH, 2_000);
        GuidedMatchAnalysis.Assignment active = GuidedMatchAnalysis.assignment(store, 3_000);
        assertTrue(active.due);
        assertEquals(s.id, active.sessionId);
    }

    @Test
    public void corruptStoreIsNotSilentlyOverwritten() {
        MapStore store = new MapStore();
        store.put(GuidedMatchAnalysis.KEY, "{not json");
        assertNull(GuidedMatchAnalysis.create(
                store, videoChoice(), GuidedMatchAnalysis.Focus.FULL_MATCH, 1_000));
        assertEquals("{not json", store.get(GuidedMatchAnalysis.KEY, ""));
        assertTrue(GuidedMatchAnalysis.all(store).isEmpty());
    }

    @Test
    public void storageRoundTripKeepsCommittedReads() {
        MapStore store = new MapStore();
        GuidedMatchAnalysis.Session s = GuidedMatchAnalysis.create(
                store, videoChoice(), GuidedMatchAnalysis.Focus.OPPOSITION_REPORT, 1_000);
        commitAllPredictions(store, s.id, "away");
        GuidedMatchAnalysis.Read r = new GuidedMatchAnalysis.Read();
        r.phaseId = "shape";
        r.minute = 12;
        r.observation = "Their far winger tucks in and the spare player is the left centre-back.";
        r.decision = "change-away";
        r.confidence = 3;
        assertNotNull(GuidedMatchAnalysis.addRead(store, s.id, r, 2_500));
        GuidedMatchAnalysis.Session loaded = GuidedMatchAnalysis.byId(store, s.id);
        assertEquals(1, loaded.reads.size());
        assertEquals("change-away", loaded.reads.get(0).decision);
        assertEquals("away", loaded.predictions.get(0).choice);
        assertEquals(GuidedMatchAnalysis.Focus.OPPOSITION_REPORT, loaded.focus);
        assertEquals(6, GuidedMatchAnalysis.phasesFor(loaded.focus).size());
    }
}
