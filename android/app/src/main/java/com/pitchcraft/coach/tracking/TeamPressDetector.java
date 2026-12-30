package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Team press episodes: a stretch of frames where several defenders close in on the same
 * ball carrier together. One player running at the ball is not a team press.
 *
 * <p>A frame counts as pressing when the carrier is observed and owned (see
 * {@link TrackingAnalytics#ownerIn}), and at least {@link #MIN_PRESSERS} observed defenders
 * stand within {@link #PRESS_RADIUS_M} of the carrier. An episode is a run of such frames,
 * in the given order, with the same carrier. It is reported only when it lasts at least
 * {@link #MIN_DURATION_S} and at least {@link #MIN_CLOSING} of its pressers end the episode
 * at least {@link #CLOSING_M} metres nearer the carrier than they started it.
 *
 * <p>Evidence on each episode: first and last frame, duration, peak number of pressers, the
 * presser ids, and their mean distance to the carrier at start and end. Extrapolated
 * positions are never counted.
 *
 * <p>An episode is observed time only: a stretch of more than {@link #MAX_FRAME_GAP_S} s
 * without a pressing frame, a period change, a non-finite or out-of-order timestamp, or a
 * frame index that does not increase ends the run instead of bridging it, so two frames
 * 30 s apart can never read as a 30 s press. {@code pressers} is cumulative (anyone who
 * pressed for at least one frame); {@code peakPressers} is the most who pressed at once.
 * The mean distances cover only the {@code meanBase} pressers observed at both the first
 * and the last frame, and that base is reported with them.
 */
public final class TeamPressDetector {

    public static final double PRESS_RADIUS_M = 6.0;
    public static final int MIN_PRESSERS = 3;
    public static final double MIN_DURATION_S = 0.8;
    public static final int MIN_CLOSING = 2;
    public static final double CLOSING_M = 1.0;
    /** Longest unobserved stretch an episode may bridge; longer ends the run. */
    public static final double MAX_FRAME_GAP_S = 0.5;

    private TeamPressDetector() {
    }

    public static final class PressEpisode {
        public final TeamSide pressingTeam;
        public final String carrierId;
        public final long startFrame;
        public final long endFrame;
        public final double durationS;
        public final int peakPressers;
        /** Ids of defenders who pressed for at least one frame of the episode. */
        public final List<String> pressers;
        public final int closingPressers;
        public final double meanDistanceStartM;
        public final double meanDistanceEndM;
        /** Pressing frames actually observed in this episode. */
        public final int observedFrames;
        /** Pressers observed at both first and last frame: the mean-distance base. */
        public final int meanBase;

        PressEpisode(TeamSide pressingTeam, String carrierId, long startFrame, long endFrame,
                     double durationS, int peakPressers, List<String> pressers, int closingPressers,
                     double meanDistanceStartM, double meanDistanceEndM,
                     int observedFrames, int meanBase) {
            this.pressingTeam = pressingTeam;
            this.carrierId = carrierId;
            this.startFrame = startFrame;
            this.endFrame = endFrame;
            this.durationS = durationS;
            this.peakPressers = peakPressers;
            this.pressers = Collections.unmodifiableList(pressers);
            this.closingPressers = closingPressers;
            this.meanDistanceStartM = meanDistanceStartM;
            this.meanDistanceEndM = meanDistanceEndM;
            this.observedFrames = observedFrames;
            this.meanBase = meanBase;
        }
    }

    /** Detect team press episodes across ordered frames of one match. */
    public static List<PressEpisode> detect(List<TrackingFrame> frames, TrackedMatch match) {
        List<PressEpisode> episodes = new ArrayList<>();
        if (frames == null || match == null) return episodes;

        Episode open = null;
        for (TrackingFrame frame : frames) {
            Frame reading = read(frame, match);
            boolean pressing = reading != null && reading.pressDistances.size() >= MIN_PRESSERS;
            if (open != null && (!pressing || !reading.carrierId.equals(open.carrier)
                    || !open.continuesAt(frame))) {
                open.close(episodes);
                open = null;
            }
            if (!pressing) continue;
            if (open == null) {
                open = new Episode(reading.carrierId, reading.pressingTeam);
            }
            open.add(frame, reading.pressDistances);
        }
        if (open != null) open.close(episodes);
        return episodes;
    }

    /** An open run of pressing frames, with the evidence collected so far. */
    private static final class Episode {
        final String carrier;
        final TeamSide pressingTeam;
        final List<TrackingFrame> run = new ArrayList<>();
        final List<Map<String, Double>> distances = new ArrayList<>();
        final java.util.Set<String> pressers = new java.util.LinkedHashSet<>();
        int peak = 0;

        Episode(String carrier, TeamSide pressingTeam) {
            this.carrier = carrier;
            this.pressingTeam = pressingTeam;
        }

        /** Same period, finite time, strictly later frame, no long unobserved gap. */
        boolean continuesAt(TrackingFrame frame) {
            TrackingFrame last = run.get(run.size() - 1);
            if (frame.period != last.period || frame.frameIndex <= last.frameIndex) return false;
            if (!Double.isFinite(frame.timeSeconds) || !Double.isFinite(last.timeSeconds)) return false;
            double dt = frame.timeSeconds - last.timeSeconds;
            return dt >= 0 && dt <= MAX_FRAME_GAP_S;
        }

        void add(TrackingFrame frame, Map<String, Double> pressDistances) {
            run.add(frame);
            distances.add(pressDistances);
            pressers.addAll(pressDistances.keySet());
            peak = Math.max(peak, pressDistances.size());
        }

        void close(List<PressEpisode> out) {
            TeamPressDetector.close(out, run, distances, carrier, pressingTeam, peak, pressers);
        }
    }

    private static void close(List<PressEpisode> out, List<TrackingFrame> run,
                              List<Map<String, Double>> distances, String carrier,
                              TeamSide pressing, int peak, java.util.Set<String> pressers) {
        if (run.size() < 2 || carrier == null) return;
        TrackingFrame first = run.get(0);
        TrackingFrame last = run.get(run.size() - 1);
        double duration = last.timeSeconds - first.timeSeconds;
        if (!Double.isFinite(duration) || duration < MIN_DURATION_S) return;

        Map<String, Double> start = distances.get(0);
        Map<String, Double> end = distances.get(distances.size() - 1);
        int closing = 0;
        double sumStart = 0, sumEnd = 0;
        int both = 0;
        for (Map.Entry<String, Double> e : start.entrySet()) {
            Double endDistance = end.get(e.getKey());
            if (endDistance == null) continue;
            both++;
            sumStart += e.getValue();
            sumEnd += endDistance;
            if (e.getValue() - endDistance >= CLOSING_M) closing++;
        }
        if (both == 0 || closing < MIN_CLOSING) return;
        out.add(new PressEpisode(pressing, carrier, first.frameIndex, last.frameIndex, duration,
                peak, new ArrayList<>(pressers), closing, sumStart / both, sumEnd / both,
                run.size(), both));
    }

    /** One frame's press reading: who has the ball and which defenders press it. */
    private static final class Frame {
        final String carrierId;
        final TeamSide pressingTeam;
        final Map<String, Double> pressDistances;

        Frame(String carrierId, TeamSide pressingTeam, Map<String, Double> pressDistances) {
            this.carrierId = carrierId;
            this.pressingTeam = pressingTeam;
            this.pressDistances = pressDistances;
        }
    }

    private static Frame read(TrackingFrame frame, TrackedMatch match) {
        TrackingAnalytics.PossessionFrame owner = TrackingAnalytics.ownerIn(frame, match);
        if (!owner.owned() || !owner.ballObserved || owner.team == null) return null;
        TrackedObject carrier = frame.players.get(owner.playerId);
        if (carrier == null || !carrier.isDetected) return null;
        TeamSide defending = owner.team == TeamSide.HOME ? TeamSide.AWAY : TeamSide.HOME;
        Map<String, Double> distances = new HashMap<>();
        for (Map.Entry<String, TrackedObject> e : frame.players.entrySet()) {
            TrackedPlayer meta = match.playerById(e.getKey());
            if (meta == null || meta.team != defending || !e.getValue().isDetected) continue;
            double d = e.getValue().point.distanceTo(carrier.point);
            if (d <= PRESS_RADIUS_M) distances.put(e.getKey(), d);
        }
        return new Frame(owner.playerId, defending, distances);
    }
}
