package com.pitchcraft.coach;

import com.pitchcraft.coach.tracking.AttackDirection;
import com.pitchcraft.coach.tracking.PassingLanes;
import com.pitchcraft.coach.tracking.TeamPressDetector;
import com.pitchcraft.coach.tracking.TeamShapeLines;
import com.pitchcraft.coach.tracking.TeamSide;
import com.pitchcraft.coach.tracking.TrackedMatch;
import com.pitchcraft.coach.tracking.TrackedObject;
import com.pitchcraft.coach.tracking.TrackingAnalytics;
import com.pitchcraft.coach.tracking.TrackingFrame;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Finds Game Model moments in tracking data and reads what the chosen side did, with the existing
 * tracking analytics as evidence. Pure Java.
 *
 * <ul>
 * <li>ballLoss: a turnover lost by our side. Counter-press when {@link TeamPressDetector} finds a
 *     press episode by our side that starts within {@link #WINDOW_S} s, otherwise rest defence. The
 *     evidence is the episode (pressers, closing) or, without one, our team shape
 *     ({@link TeamShapeLines}) and the players behind the ball.</li>
 * <li>ballWon: a turnover won by our side. Direct counter when our next completed pass gains at
 *     least {@link #DIRECT_GAIN_M} m towards goal within {@link #WINDOW_S} s, otherwise keeping the
 *     ball. The evidence includes how many passing lanes were open when we won it
 *     ({@link PassingLanes}).</li>
 * </ul>
 * Positions the data only extrapolated are never used as evidence by the underlying classes, and a
 * moment with no usable following frames is left unread rather than guessed.
 */
final class ModelMomentTracking {
    private ModelMomentTracking() {
    }

    static final double WINDOW_S = 6.0;
    static final double DIRECT_GAIN_M = 10.0;

    static List<ModelMomentCheck.Moment> moments(List<TrackingFrame> frames, TrackedMatch match, TeamSide us,
                                                 TrackingAnalytics.FrameUse use) {
        return momentsFor(frames, match, us, use, AnalysisConfidence.german());
    }

    static List<ModelMomentCheck.Moment> momentsFor(List<TrackingFrame> frames, TrackedMatch match,
                                                    TeamSide us, TrackingAnalytics.FrameUse use,
                                                    boolean german) {
        List<ModelMomentCheck.Moment> out = new ArrayList<>();
        if (frames == null || match == null || us == null) return out;
        Map<Long, TrackingFrame> byIndex = new HashMap<>();
        for (TrackingFrame f : frames) byIndex.put(f.frameIndex, f);
        TrackingAnalytics.PossessionSummary poss = TrackingAnalytics.possession(frames, match, use);
        List<TeamPressDetector.PressEpisode> episodes = TeamPressDetector.detect(frames, match);

        for (TrackingAnalytics.PassEvent turnover : poss.turnovers) {
            TrackingFrame f = byIndex.get(turnover.frameIndex);
            if (f == null) continue;
            if (turnover.team == us) out.add(ballLoss(f, byIndex, episodes, match, us, german));
            else out.add(ballWon(f, byIndex, poss, match, us, turnover, german));
        }
        return out;
    }

    private static String clock(TrackingFrame f) {
        int s = (int) Math.round(f.timeSeconds);
        return String.format(Locale.ROOT, "P%d %d:%02d", f.period, s / 60, s % 60);
    }

    private static ModelMomentCheck.Moment ballLoss(TrackingFrame f, Map<Long, TrackingFrame> byIndex,
                                                    List<TeamPressDetector.PressEpisode> episodes,
                                                    TrackedMatch match, TeamSide us, boolean german) {
        TeamPressDetector.PressEpisode hit = null;
        for (TeamPressDetector.PressEpisode ep : episodes) {
            if (ep.pressingTeam != us) continue;
            TrackingFrame start = byIndex.get(ep.startFrame);
            if (start == null || start.period != f.period) continue;
            double dt = start.timeSeconds - f.timeSeconds;
            if (dt >= -1.0 && dt <= WINDOW_S) { hit = ep; break; }
        }
        List<String[]> facts = new ArrayList<>();
        TeamShapeLines shape = TeamShapeLines.of(f, us, match);
        if (shape.sufficient) {
            facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_TR_SHAPE_LABEL),
                    ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_TR_SHAPE_VALUE, shape.depthM, shape.widthM)});
        }
        if (hit != null) {
            facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_TR_PRESS_EPISODE),
                    ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_TR_PRESS_EPISODE_VALUE, hit.peakPressers,
                            hit.closingPressers, hit.durationS, hit.observedFrames)});
            return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TRACKING), "ballLoss", clock(f),
                    f.timeSeconds, "counterPress",
                    ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_TR_PLAYERS_CLOSED, hit.closingPressers, hit.durationS), facts);
        }
        facts.add(new String[]{ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_TR_PRESS_EPISODE_WITHIN, (int) WINDOW_S),
                ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_NONE)});
        return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TRACKING), "ballLoss", clock(f),
                f.timeSeconds, "restDefence",
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_TR_NO_TEAM_PRESS, (int) WINDOW_S), facts);
    }

    private static ModelMomentCheck.Moment ballWon(TrackingFrame f, Map<Long, TrackingFrame> byIndex,
                                                   TrackingAnalytics.PossessionSummary poss, TrackedMatch match,
                                                   TeamSide us, TrackingAnalytics.PassEvent turnover,
                                                   boolean german) {
        List<String[]> facts = new ArrayList<>();
        List<PassingLanes.Lane> lanes = PassingLanes.forFrame(f, match);
        if (!lanes.isEmpty()) {
            facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_TR_LANES_OPEN),
                    ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_TR_OF_COUNT, PassingLanes.openCount(lanes), lanes.size())});
        }
        TrackedObject start = f.players.get(turnover.toPlayerId);
        TrackingAnalytics.PassEvent next = null;
        for (TrackingAnalytics.PassEvent p : poss.passes) {
            if (p.frameIndex <= f.frameIndex || p.team != us) continue;
            TrackingFrame pf = byIndex.get(p.frameIndex);
            if (pf == null || pf.period != f.period) continue;
            if (pf.timeSeconds - f.timeSeconds > WINDOW_S) break;
            next = p;
            break;
        }
        if (next == null || start == null || !start.isDetected) {
            return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TRACKING), "ballWon", clock(f),
                    f.timeSeconds, null,
                    ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_TR_NO_COMPLETED_PASS, (int) WINDOW_S), facts);
        }
        TrackedObject end = byIndex.get(next.frameIndex).players.get(next.toPlayerId);
        if (end == null || !end.isDetected) {
            return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TRACKING), "ballWon", clock(f),
                    f.timeSeconds, null, ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_TR_RECEIVER_NOT_OBSERVED), facts);
        }
        double dir = match.attackDirection(us, f.period) == AttackDirection.PLUS_X ? 1.0 : -1.0;
        double gain = (end.point.x - start.point.x) * dir;
        facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_TR_FIRST_PASS_GAIN_LABEL),
                String.format(Locale.ROOT, "%.0f m", gain)});
        boolean direct = gain >= DIRECT_GAIN_M;
        return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_TRACKING), "ballWon", clock(f),
                f.timeSeconds, direct ? "directCounter" : "holdPossession",
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_TR_FIRST_PASS_GAINED, gain), facts);
    }
}
