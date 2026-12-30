package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Flow tests for the feedback-loop orchestrator (Lane D, 2026-12-03). Runs under Robolectric: the loop stores state as org.json, and org.json is
 * the Android-framework copy here.
 *
 * <p>Assumed collaborator construction (reconcile at assembly if Lane A/B/C differ — see
 * CONTRACT.md): {@code FeedbackDataCheck.Result(Verdict, lines, steady, types, zone, team)},
 * {@code RubricResult(observation, interpretation, falsification, principle,
 * observationNote, interpretationNote, falsificationNote, principleNote)} with public final fields of
 * those names, and {@code Challenger.Challenge(text, anchor)} (delivered by Lane B).
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedbackLoopTest {

    private static final List<String> CHECK_LINES = Arrays.asList(
            "You said turnovers are in the middle third — the log shows 18 of 26 us events there.",
            "That does not match what the log shows.");

    /** 40 logged events: us 4 defensive / 18 middle / 4 attacking, them 14 spread out. */
    private static List<MatchDataReport.Event> fixtureEvents() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        add(events, "turnover", "us", "Middle third", 18, 10);
        add(events, "shot", "us", "Defensive third", 4, 20);
        add(events, "pass", "us", "Attacking third", 4, 60);
        add(events, "shot", "them", "Defensive third", 4, 15);
        add(events, "pass", "them", "Middle third", 6, 40);
        add(events, "chance", "them", "Attacking third", 4, 75);
        return events;
    }

    private static void add(List<MatchDataReport.Event> events, String type, String team,
                            String zone, int count, int minute) {
        for (int i = 0; i < count; i++) {
            events.add(new MatchDataReport.Event(type, team, zone, minute + i));
        }
    }

    private static final class FakeChecker implements DataChecker {
        private final FeedbackDataCheck.Result result;

        FakeChecker(FeedbackDataCheck.Verdict verdict, List<String> types, int zone, String team) {
            this.result = new FeedbackDataCheck.Result(verdict, CHECK_LINES, true, types, zone, team);
        }

        FakeChecker(FeedbackDataCheck.Result result) {
            this.result = result;
        }

        @Override
        public FeedbackDataCheck.Result check(String interpretation, MatchDataSource source) {
            return result;
        }
    }

    private static final class FakeScorer implements RubricScorer {
        private final int[] scores;
        FeedbackRubric.RubricResult recorded;
        String recordedId;
        String recordedDomain;
        String recordedVerdict = "";
        String recordedChallengeId;
        long recordedChallengeAt;
        String recordedChallengeText = "";
        String recordedChallengeAnchor = "";
        String recordedChallengeUnavailable = "";

        FakeScorer(int... scores) {
            this.scores = scores;
        }

        @Override
        public FeedbackRubric.RubricResult score(String observation, String interpretation, String falsification, String principle) {
            return new FeedbackRubric.RubricResult(scores[0], scores[1], scores[2], scores[3],
                    "observation note", "interpretation note", "falsification note", "principle note");
        }

        @Override
        public void record(FeedbackRubric.RubricResult result, String exerciseId, String domain) {
            recorded = result;
            recordedId = exerciseId;
            recordedDomain = domain;
        }

        @Override
        public void record(FeedbackRubric.RubricResult result, String exerciseId, String domain,
                           FeedbackDataCheck.Result dataCheck) {
            record(result, exerciseId, domain);
            recordedVerdict = dataCheck == null || dataCheck.verdict == null
                    ? "" : String.valueOf(dataCheck.verdict);
        }

        @Override
        public void recordChallenge(String exerciseId, long at, Challenger.Challenge challenge,
                                    String unavailableReason) {
            recordedChallengeId = exerciseId;
            recordedChallengeAt = at;
            recordedChallengeText = challenge == null ? "" : challenge.text;
            recordedChallengeAnchor = challenge == null ? "" : challenge.anchor;
            recordedChallengeUnavailable = unavailableReason == null ? "" : unavailableReason;
        }
    }

    private static final class FakeChallenger implements Challenger {
        enum Mode { SILENT, UNAVAILABLE, CHALLENGE }

        private final Mode mode;
        String requestedAnchor;

        FakeChallenger(Mode mode) {
            this.mode = mode;
        }

        @Override
        public void request(String answer, String exerciseContext, List<String> dataLines, Callback cb) {
            request(answer, "", exerciseContext, dataLines, cb);
        }

        @Override
        public void request(String answer, String anchor, String exerciseContext, List<String> dataLines, Callback cb) {
            requestedAnchor = anchor;
            if (mode == Mode.UNAVAILABLE) cb.onUnavailable(CoachKChallenge.UNAVAILABLE);
            else if (mode == Mode.CHALLENGE) {
                cb.onChallenge(new Challenger.Challenge(
                        "What if the press, not the shape, explains it? Check the next log.", anchor));
            }
            // SILENT: never calls back — stage 1 must still have been delivered and recorded.
        }
    }

    private static final class Capture implements FeedbackLoop.Listener {
        final List<FeedbackLoop.Result> stage1 = new ArrayList<>();
        final List<FeedbackLoop.Result> stage2 = new ArrayList<>();

        @Override
        public void onDataAndRubric(FeedbackLoop.Result result) {
            stage1.add(result);
        }

        @Override
        public void onChallenge(FeedbackLoop.Result result) {
            stage2.add(result);
        }
    }

    private static FeedbackLoop loop(DataChecker checker, Challenger challenger, FakeScorer scorer) {
        return new FeedbackLoop(checker, challenger, scorer,
                new LoggedEventDataSource(MatchDataReport.of(fixtureEvents())), fixtureEvents());
    }

    private static void run(FeedbackLoop l, Capture capture) {
        l.run("decision:dt-1", "decision", "Press high", "Our turnovers are in the middle third.",
                "If we saw turnovers in our own third I would be wrong.", "Press or drop.",
                "Scenario dt-1 — Press or drop.", capture);
    }

    @Test
    public void unavailableFlow_recordsDataAndRubricAndStatesUnavailable() {
        FakeScorer scorer = new FakeScorer(7, 6, 8, 5);
        FeedbackLoop l = loop(new FakeChecker(FeedbackDataCheck.Verdict.CONTRADICTS,
                Arrays.asList("turnover"), 1, "us"), new FakeChallenger(FakeChallenger.Mode.UNAVAILABLE), scorer);
        Capture capture = new Capture();
        run(l, capture);

        // Stage 1 arrived synchronously, with the Lane A verdict and the Lane A pitch model.
        assertEquals(1, capture.stage1.size());
        FeedbackLoop.Result stage1 = capture.stage1.get(0);
        assertEquals("CONTRADICTS", stage1.verdictName());
        assertTrue(stage1.challengePending);
        assertNotNull(stage1.pitchModel);
        assertEquals(1, stage1.pitchModel.claimedZone);
        assertEquals("turnover", stage1.pitchModel.claimedType);
        assertEquals(4, stage1.pitchModel.zoneCounts[0]);
        assertEquals(18, stage1.pitchModel.zoneCounts[1]);
        assertEquals(4, stage1.pitchModel.zoneCounts[2]);
        assertEquals(18, stage1.pitchModel.dotsInZone(1));
        assertEquals("That does not match what the log shows.", stage1.pitchModel.oneLine);
        assertEquals(26, stage1.rubricTotal());

        // The rubric was recorded even though Coach K never answered.
        assertNotNull(scorer.recorded);
        assertEquals("decision:dt-1", scorer.recordedId);
        assertEquals("decision", scorer.recordedDomain);

        // Stage 2 states plainly that Coach K is unavailable; nothing is faked as a challenge.
        assertEquals(1, capture.stage2.size());
        FeedbackLoop.Result stage2 = capture.stage2.get(0);
        assertNull(stage2.challenge);
        assertTrue(stage2.challengeUnavailableReason.contains("unavailable"));
        assertTrue(stage2.isComplete());
        assertEquals("CONTRADICTS", stage2.verdictName());
        assertEquals(26, stage2.rubricTotal());

        // Structured record for Lanes E/F: everything aggregatable is in the JSON.
        JSONObject json = stage2.toJson();
        assertEquals("decision:dt-1", json.optString("exerciseId"));
        assertEquals("decision", json.optString("domain"));
        assertEquals("CONTRADICTS", json.optString("verdict"));
        assertEquals(26, json.optJSONObject("rubric").optInt("total"));
        assertEquals(1, json.optJSONObject("pitch").optInt("claimedZone"));
        assertTrue(json.has("challengeUnavailable"));
        assertFalse(json.has("challenge"));
    }

    @Test
    public void challengeFlow_docksByAnchor() {
        FakeScorer scorer = new FakeScorer(7, 6, 8, 5);
        FakeChallenger challenger = new FakeChallenger(FakeChallenger.Mode.CHALLENGE);
        FeedbackLoop l = loop(new FakeChecker(FeedbackDataCheck.Verdict.CONTRADICTS,
                Arrays.asList("turnover"), 1, "us"), challenger, scorer);
        Capture capture = new Capture();
        run(l, capture);

        // A contradicted zone claim is disputed on the pitch, at that zone.
        assertEquals("pitch-zone:middle-third", challenger.requestedAnchor);
        assertEquals(1, capture.stage2.size());
        FeedbackLoop.Result stage2 = capture.stage2.get(0);
        assertTrue(stage2.hasChallenge());
        assertEquals("What if the press, not the shape, explains it? Check the next log.",
                stage2.challenge.text);
        assertEquals("pitch-zone:middle-third", stage2.challenge.anchor);
        assertTrue(stage2.challenge.isAnchored());
        FeedbackLoop.ResolvedAnchor resolved = FeedbackLoop.resolveAnchor(stage2.challenge.anchor);
        assertEquals(FeedbackLoop.DockTarget.PITCH_ZONE, resolved.target);
        assertEquals("middle-third", resolved.zone);
        assertEquals("pitch-zone:middle-third",
                stage2.toJson().optJSONObject("challenge").optString("anchor"));
    }

    @Test
    public void stage2OutcomeIsPersistedWithTheStoredRecord() {
        // CHALLENGE mode: stage 1 persists the verdict with the scores, stage 2 persists
        // the challenge — both at production time, so a debrief read back from storage sees them.
        FakeScorer scorer = new FakeScorer(7, 6, 8, 5);
        FeedbackLoop l = loop(new FakeChecker(FeedbackDataCheck.Verdict.CONTRADICTS,
                Arrays.asList("turnover"), 1, "us"), new FakeChallenger(FakeChallenger.Mode.CHALLENGE), scorer);
        Capture capture = new Capture();
        run(l, capture);
        assertEquals(1, capture.stage2.size());
        assertEquals("CONTRADICTS", scorer.recordedVerdict);
        assertEquals("decision:dt-1", scorer.recordedChallengeId);
        assertTrue(scorer.recordedChallengeAt > 0);
        assertEquals("What if the press, not the shape, explains it? Check the next log.",
                scorer.recordedChallengeText);
        assertEquals("pitch-zone:middle-third", scorer.recordedChallengeAnchor);
        assertEquals("", scorer.recordedChallengeUnavailable);

        // UNAVAILABLE mode: the unavailable reason is persisted instead, never a faked challenge.
        FakeScorer scorer2 = new FakeScorer(7, 6, 8, 5);
        FeedbackLoop l2 = loop(new FakeChecker(FeedbackDataCheck.Verdict.CONTRADICTS,
                Arrays.asList("turnover"), 1, "us"), new FakeChallenger(FakeChallenger.Mode.UNAVAILABLE), scorer2);
        Capture capture2 = new Capture();
        run(l2, capture2);
        assertEquals(1, capture2.stage2.size());
        assertEquals("CONTRADICTS", scorer2.recordedVerdict);
        assertEquals("decision:dt-1", scorer2.recordedChallengeId);
        assertEquals("", scorer2.recordedChallengeText);
        assertEquals(CoachKChallenge.UNAVAILABLE, scorer2.recordedChallengeUnavailable);
    }

    @Test
    public void silentChallenger_neverBlocksStage1() {
        FakeScorer scorer = new FakeScorer(7, 6, 8, 5);
        FeedbackLoop l = loop(new FakeChecker(FeedbackDataCheck.Verdict.SUPPORTS,
                Arrays.asList("turnover"), 1, "us"), new FakeChallenger(FakeChallenger.Mode.SILENT), scorer);
        Capture capture = new Capture();
        run(l, capture);

        assertEquals(1, capture.stage1.size());
        assertEquals(0, capture.stage2.size());
        assertTrue(capture.stage1.get(0).challengePending);
        assertNotNull(scorer.recorded);
    }

    @Test
    public void anchorFallsBackToWeakestRubricAxis() {
        FakeScorer scorer = new FakeScorer(8, 8, 8, 5);
        FakeChallenger challenger = new FakeChallenger(FakeChallenger.Mode.CHALLENGE);
        FeedbackLoop l = loop(new FakeChecker(FeedbackDataCheck.Verdict.SUPPORTS,
                Arrays.<String>asList(), -1, null), challenger, scorer);
        Capture capture = new Capture();
        run(l, capture);

        assertEquals("rubric:principle", challenger.requestedAnchor);
        FeedbackLoop.ResolvedAnchor resolved =
                FeedbackLoop.resolveAnchor(capture.stage2.get(0).challenge.anchor);
        assertEquals(FeedbackLoop.DockTarget.RUBRIC_AXIS, resolved.target);
        assertEquals("principle", resolved.axis);
    }

    @Test
    public void anchorFallsBackToReviewCard() {
        FakeScorer scorer = new FakeScorer(8, 8, 8, 8);
        FakeChallenger challenger = new FakeChallenger(FakeChallenger.Mode.SILENT);
        FeedbackLoop l = new FeedbackLoop(
                new FakeChecker(FeedbackDataCheck.Verdict.SUPPORTS, Arrays.<String>asList(), -1, null),
                challenger, scorer,
                new LoggedEventDataSource(MatchDataReport.of(fixtureEvents())), fixtureEvents());
        Capture capture = new Capture();
        l.run("mr-123", "match-review", "Logged: 40 events", "We pressed well.", "If not, I am wrong.",
                "Press.", "Match review.", capture);
        assertEquals("match-review:mr-123", challenger.requestedAnchor);
    }

    @Test
    public void tooThinLog_stillShowsPitchAndRubric() {
        FeedbackDataCheck.Result thin = new FeedbackDataCheck.Result(
                FeedbackDataCheck.Verdict.TOO_THIN,
                Arrays.asList("Only 5 events are logged.", "No verdict is given on a log this thin."),
                false, Arrays.asList("turnover"), 2, "us");
        FakeScorer scorer = new FakeScorer(7, 6, 8, 5);
        FeedbackLoop l = new FeedbackLoop(new FakeChecker(thin),
                new FakeChallenger(FakeChallenger.Mode.UNAVAILABLE), scorer,
                new LoggedEventDataSource(MatchDataReport.of(new ArrayList<MatchDataReport.Event>())),
                new ArrayList<MatchDataReport.Event>());
        Capture capture = new Capture();
        l.run("decision:dt-2", "decision", "Drop off", "Their attacks come down our left in the final third.",
                "", "Press or drop.", "Scenario dt-2.", capture);

        FeedbackLoop.Result stage1 = capture.stage1.get(0);
        assertEquals("TOO_THIN", stage1.verdictName());
        assertNotNull(stage1.pitchModel);
        assertEquals(2, stage1.pitchModel.claimedZone);
        assertEquals(0, stage1.pitchModel.dots.size());
        assertEquals("No verdict is given on a log this thin.", stage1.pitchModel.oneLine);
        assertEquals(26, stage1.rubricTotal());
        assertNotNull(scorer.recorded);
        assertEquals(1, capture.stage2.size());
        assertNull(capture.stage2.get(0).challenge);
    }

    @Test
    public void unresolvableAnchor_docksBesideExercise() {
        assertEquals(FeedbackLoop.DockTarget.EXERCISE,
                FeedbackLoop.resolveAnchor("pitch-zone:nowhere").target);
        assertEquals(FeedbackLoop.DockTarget.EXERCISE,
                FeedbackLoop.resolveAnchor("rubric:evidence").target);
        assertEquals(FeedbackLoop.DockTarget.EXERCISE,
                FeedbackLoop.resolveAnchor("").target);
        assertEquals(FeedbackLoop.DockTarget.EXERCISE,
                FeedbackLoop.resolveAnchor("scenario:dt-1:option:press").target);
        assertEquals(FeedbackLoop.DockTarget.EXERCISE,
                FeedbackLoop.resolveAnchor("match-review:mr-123").target);
    }
}
