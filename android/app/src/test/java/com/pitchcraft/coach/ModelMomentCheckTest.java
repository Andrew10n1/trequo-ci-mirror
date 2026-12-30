package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.pitchcraft.coach.tracking.AttackDirection;
import com.pitchcraft.coach.tracking.Pitch;
import com.pitchcraft.coach.tracking.PitchPoint;
import com.pitchcraft.coach.tracking.SnapshotInfo;
import com.pitchcraft.coach.tracking.TeamSide;
import com.pitchcraft.coach.tracking.TrackedMatch;
import com.pitchcraft.coach.tracking.TrackedObject;
import com.pitchcraft.coach.tracking.TrackedPlayer;
import com.pitchcraft.coach.tracking.TrackingFrame;
import com.pitchcraft.coach.tracking.TrackingSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class ModelMomentCheckTest {

    private static GameLabEngine.Model model() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("transDef", "ballLoss", "counterPress");
        m.add("transAtt", "ballWon", "directCounter");
        m.add("buildUp", "goalKick", "playThrough");
        m.add("defend", "backPass", "press");
        return m;
    }

    // ------------------------------------------------------------ StatsBomb

    private static int idx = 0;

    private static StatsBombStore.Event ev(String type, String team, int min, int sec, double x, double y) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = idx++;
        e.period = 1;
        e.type = type;
        e.team = team;
        e.minute = min;
        e.second = sec;
        e.x = x;
        e.y = y;
        return e;
    }

    private static StatsBombStore.Event pass(String team, int min, int sec, double x, double y, double ex, double ey) {
        StatsBombStore.Event e = ev("Pass", team, min, sec, x, y);
        e.endX = ex;
        e.endY = ey;
        return e;
    }

    private static List<ModelMomentCheck.Finding> run(List<StatsBombStore.Event> events) {
        return ModelMomentCheck.evaluate(model(), ModelMomentStatsBomb.moments(events, "Us"));
    }

    @Test
    public void lossFollowedByPressuresMatchesCounterPress() {
        idx = 0;
        List<StatsBombStore.Event> events = new ArrayList<>(Arrays.asList(
                ev("Dispossessed", "Us", 10, 0, 60, 40),
                ev("Pressure", "Us", 10, 2, 60, 40),
                ev("Pressure", "Us", 10, 3, 61, 41)));
        List<ModelMomentCheck.Finding> f = run(events);
        assertEquals(1, f.size());
        assertEquals(ModelMomentCheck.Verdict.MATCHED, f.get(0).verdict);
        assertEquals("ballLoss", f.get(0).moment.trigger);
    }

    @Test
    public void lossWithNoPressureBreaksTheModelAndSaysWhy() {
        idx = 0;
        List<StatsBombStore.Event> events = new ArrayList<>(Arrays.asList(
                ev("Miscontrol", "Us", 20, 0, 60, 40),
                ev("Pass", "Them", 20, 3, 60, 40)));
        List<ModelMomentCheck.Finding> f = run(events);
        assertEquals(1, f.size());
        assertEquals(ModelMomentCheck.Verdict.BROKE, f.get(0).verdict);
        assertEquals("counterPress", f.get(0).expectedAction);
        assertEquals("restDefence", f.get(0).moment.observedAction);
        assertTrue(f.get(0).detail.contains("Risk: low"));
    }

    @Test
    public void recoveryThenForwardPassMatchesDirectCounter() {
        idx = 0;
        List<StatsBombStore.Event> events = new ArrayList<>(Arrays.asList(
                ev("Ball Recovery", "Us", 30, 0, 50, 40),
                pass("Us", 30, 2, 50, 40, 75, 40)));
        List<ModelMomentCheck.Finding> f = run(events);
        assertEquals(ModelMomentCheck.Verdict.MATCHED, f.get(0).verdict);
    }

    @Test
    public void recoveryThenShortSidewaysPassBreaksDirectCounter() {
        idx = 0;
        List<StatsBombStore.Event> events = new ArrayList<>(Arrays.asList(
                ev("Ball Recovery", "Us", 30, 0, 50, 40),
                pass("Us", 30, 2, 50, 40, 52, 30)));
        ModelMomentCheck.Finding f = run(events).get(0);
        assertEquals(ModelMomentCheck.Verdict.BROKE, f.verdict);
        assertEquals("holdPossession", f.moment.observedAction);
    }

    @Test
    public void recoveryWithNothingAfterIsUnreadNotABreak() {
        idx = 0;
        ModelMomentCheck.Finding f = run(new ArrayList<>(Arrays.asList(ev("Ball Recovery", "Us", 30, 0, 50, 40)))).get(0);
        assertEquals(ModelMomentCheck.Verdict.UNREAD, f.verdict);
        assertNull(f.moment.observedAction);
    }

    @Test
    public void longGoalKickBreaksPlayThrough() {
        idx = 0;
        StatsBombStore.Event gk = pass("Us", 5, 0, 5, 40, 60, 40);
        gk.passType = "Goal Kick";
        ModelMomentCheck.Finding f = run(new ArrayList<>(Arrays.asList(gk))).get(0);
        assertEquals(ModelMomentCheck.Verdict.BROKE, f.verdict);
        assertEquals("longBall", f.moment.observedAction);
    }

    @Test
    public void opponentBackPassPressedMatchesAndUnpressedBreaks() {
        idx = 0;
        // Their pass travels back from x=80 to x=60 in their own frame; ball ends at our-frame (60, 40).
        StatsBombStore.Event back = pass("Them", 40, 0, 80, 40, 60, 40);
        List<StatsBombStore.Event> pressed = new ArrayList<>(Arrays.asList(back, ev("Pressure", "Us", 40, 2, 58, 40)));
        assertEquals(ModelMomentCheck.Verdict.MATCHED, run(pressed).get(0).verdict);
        idx = 0;
        StatsBombStore.Event back2 = pass("Them", 40, 0, 80, 40, 60, 40);
        assertEquals(ModelMomentCheck.Verdict.BROKE, run(new ArrayList<>(Arrays.asList(back2))).get(0).verdict);
    }

    @Test
    public void triggerTheModelDoesNotAnswerIsNotCountedAsABreak() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "longBall");
        idx = 0;
        List<StatsBombStore.Event> events = new ArrayList<>(Arrays.asList(
                ev("Dispossessed", "Us", 10, 0, 60, 40)));
        List<ModelMomentCheck.Finding> f = ModelMomentCheck.evaluate(m, ModelMomentStatsBomb.moments(events, "Us"));
        assertEquals(ModelMomentCheck.Verdict.NO_RULE, f.get(0).verdict);
        assertEquals(0, ModelMomentCheck.count(f, ModelMomentCheck.Verdict.BROKE));
    }

    @Test
    public void emptyModelOrNoEventsGivesNoInventedFindings() {
        assertTrue(ModelMomentStatsBomb.moments(new ArrayList<StatsBombStore.Event>(), "Us").isEmpty());
        assertTrue(ModelMomentStatsBomb.moments(null, "Us").isEmpty());
        assertEquals("No moments found for your model's triggers in this data.",
                ModelMomentCheck.summaryLine(new ArrayList<ModelMomentCheck.Finding>()));
    }

    @Test
    public void nearbyLossesMergeIntoOneMoment() {
        idx = 0;
        List<StatsBombStore.Event> events = new ArrayList<>(Arrays.asList(
                ev("Dispossessed", "Us", 10, 0, 60, 40), ev("Miscontrol", "Us", 10, 3, 60, 40)));
        assertEquals(1, ModelMomentStatsBomb.moments(events, "Us").size());
    }

    @Test
    public void coachEvidenceCarriesCountsAndBrokenMomentsWithoutNames() {
        idx = 0;
        StatsBombStore.Event loss = ev("Dispossessed", "Us", 10, 0, 60, 40);
        loss.player = "Some Player";
        List<ModelMomentCheck.Finding> f = run(new ArrayList<>(Arrays.asList(loss)));
        List<CoachKGuidedMoment.Evidence> ev = ModelMomentCheck.coachEvidence(f, 3);
        assertEquals("0 / 1", ev.get(0).fact);
        assertTrue(ev.size() == 2);
        for (CoachKGuidedMoment.Evidence e : ev) assertTrue(!e.fact.contains("Some Player"));
        CoachKSurfaceContext.Builder b = new CoachKSurfaceContext.Builder(CoachKSurfaceContext.Surface.MATCH_ANALYSIS);
        for (CoachKGuidedMoment.Evidence e : ev) b.fact(e.label + " (" + e.source + ")", e.fact);
        b.reading(ModelMomentCheck.coachReading(f));
        String block = b.build();
        assertTrue(block.contains("Moments matched / broke"));
        assertTrue(block.contains("Interpretation"));
    }

    // ------------------------------------------------------------ Tracking

    private static TrackedPlayer tp(String id, TeamSide t) {
        return new TrackedPlayer(id, t, t == TeamSide.HOME ? "H" : "A", null, id, "CM", true);
    }

    private static TrackedMatch match() {
        return new TrackedMatch(TrackingSource.IDSSE, "t", "Home", "Away", "H", "A", null, null, null,
                Pitch.STANDARD, Arrays.asList(tp("H1", TeamSide.HOME), tp("H2", TeamSide.HOME),
                tp("H3", TeamSide.HOME), tp("H4", TeamSide.HOME), tp("H5", TeamSide.HOME),
                tp("A1", TeamSide.AWAY), tp("A2", TeamSide.AWAY)),
                10.0, AttackDirection.PLUS_X,
                new SnapshotInfo(TrackingSource.IDSSE, "test", "2026-12-17", "2026-12-17", "test", "test", "none"));
    }

    private static TrackedObject at(double x, double y) {
        return new TrackedObject(new PitchPoint(x, y), true, null);
    }

    private static TrackingFrame frame(long i, TrackedObject ball, Object... idAndObj) {
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        for (int k = 0; k < idAndObj.length; k += 2) players.put((String) idAndObj[k], (TrackedObject) idAndObj[k + 1]);
        return new TrackingFrame(i, i / 10.0, 1, players, ball, null, null);
    }

    /** HOME owns the ball for 5 frames, AWAY wins it, and HOME closes A1 down (or stays away). */
    private static List<TrackingFrame> lossClip(boolean press) {
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            frames.add(frame(i, at(0, 0), "H1", at(0, 0), "H2", at(30, 20), "H3", at(30, -20), "H4", at(40, 0),
                    "H5", at(-30, 0), "A1", at(20, 0), "A2", at(25, 10)));
        }
        for (int i = 5; i < 25; i++) {
            double r = press ? 5.5 - Math.min(2.5, (i - 5) * 0.25) : 20;
            frames.add(frame(i, at(0, 0), "A1", at(0, 0), "H1", at(r, 0), "H2", at(0, r), "H3", at(-r, 0),
                    "H4", at(0, -r), "H5", at(-30, 0), "A2", at(25, 10)));
        }
        return frames;
    }

    @Test
    public void trackingLossWithTeamPressMatchesCounterPress() {
        List<ModelMomentCheck.Moment> moments = ModelMomentTracking.moments(lossClip(true), match(), TeamSide.HOME, null);
        List<ModelMomentCheck.Finding> f = ModelMomentCheck.evaluate(model(), moments);
        assertEquals(1, f.size());
        assertEquals(ModelMomentCheck.Verdict.MATCHED, f.get(0).verdict);
        assertEquals(ModelMomentCheck.SOURCE_TRACKING, f.get(0).moment.source);
    }

    @Test
    public void trackingLossWithoutPressBreaksTheModel() {
        List<ModelMomentCheck.Moment> moments = ModelMomentTracking.moments(lossClip(false), match(), TeamSide.HOME, null);
        List<ModelMomentCheck.Finding> f = ModelMomentCheck.evaluate(model(), moments);
        assertEquals(1, f.size());
        assertEquals(ModelMomentCheck.Verdict.BROKE, f.get(0).verdict);
    }

    @Test
    public void trackingWinThenLongForwardPassMatchesDirectCounter() {
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            frames.add(frame(i, at(0, 0), "A1", at(0, 0), "H1", at(30, 20), "H2", at(40, 0)));
        }
        for (int i = 5; i < 10; i++) {
            frames.add(frame(i, at(0, 0), "H1", at(0, 0), "H2", at(25, 0), "A1", at(-20, 0)));
        }
        for (int i = 10; i < 15; i++) {
            frames.add(frame(i, at(25, 0), "H1", at(0, 0), "H2", at(25, 0), "A1", at(-20, 0)));
        }
        List<ModelMomentCheck.Moment> moments = ModelMomentTracking.moments(frames, match(), TeamSide.HOME, null);
        List<ModelMomentCheck.Finding> f = ModelMomentCheck.evaluate(model(), moments);
        assertEquals(1, f.size());
        assertEquals("ballWon", f.get(0).moment.trigger);
        assertEquals(ModelMomentCheck.Verdict.MATCHED, f.get(0).verdict);
        boolean hasLanes = false;
        for (String[] kv : f.get(0).moment.evidence) if (kv[0].startsWith("Passing lanes")) hasLanes = true;
        assertTrue(hasLanes);
    }
}
