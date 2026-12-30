package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Physical + team-shape analytics depth for tracking clips (Lane D,
 * data-10, 22 Dec 2026): per-player distance, top speed, high-speed
 * and sprint efforts, acceleration/deceleration counts, team
 * centroid/width/length, defensive line height, compactness and
 * space-control share.
 *
 * <p>Every number is <b>descriptive</b>: it describes the positions in
 * this clip window, not fitness, effort quality or a match total.
 * Rules, stated wherever the numbers are shown:
 * <ul>
 *   <li>Observed positions in usable frames only. An extrapolated
 *       position is drawn elsewhere, never counted here.</li>
 *   <li>Sampling-rate aware: speeds are segment means over the actual
 *       frame times; the median frame interval and effective fps are
 *       reported, and speed reads are flagged unreliable when the
 *       median interval exceeds {@link #MAX_RELIABLE_DT_S}.</li>
 *   <li>Smoothing stated: headline top speed is the fastest mean over
 *       a {@link #SMOOTH_WINDOW_S} s window; the raw segment peak is
 *       reported beside it, never hidden.</li>
 *   <li>Thresholds stated: high-speed running from
 *       {@link TrackingAnalytics#HIGH_INTENSITY_SPEED_MPS} m/s, sprint
 *       from {@link TrackingAnalytics#SPRINT_SPEED_MPS} m/s, an effort
 *       is a contiguous run above threshold lasting at least
 *       {@link #MIN_EFFORT_S} s; accel/decel episodes cross
 *       {@link #ACCEL_THRESHOLD_MPS2} m/s² and hold at least
 *       {@link #MIN_ACCEL_EPISODE_S} s (hysteresis release at
 *       {@link #ACCEL_RELEASE_MPS2} m/s²).</li>
 *   <li>Off-camera absence handled: a player absent from a frame
 *       contributes nothing for that frame; gaps longer than
 *       {@link #MAX_GAP_S} s break the track and no distance is
 *       invented across them. Team reads carry their visible-player
 *       denominator (mean visible per frame, frames used).</li>
 *   <li>Identity jumps excluded and counted: a segment faster than
 *       {@link #MAX_PLAUSIBLE_SPEED_MPS} m/s is treated as a probable
 *       ID switch / detection error, excluded from every total, and
 *       the exclusion count is reported.</li>
 * </ul>
 *
 * <p>Whether these numbers may be <em>claimed</em> at all is
 * {@link TrackingProvenance#physicalGate} /
 * {@link TrackingProvenance#shapeGate}'s decision; callers must show
 * the refusal instead of the numbers when a gate fails.
 */
public final class TrackingPhysicalAnalytics {

    /** Top-speed smoothing window, seconds. */
    public static final double SMOOTH_WINDOW_S = 0.4;
    /** Longest gap distance may span, seconds; longer breaks the track. */
    public static final double MAX_GAP_S = 1.0;
    /** Above this segment speed, treat as ID switch / error, m/s. */
    public static final double MAX_PLAUSIBLE_SPEED_MPS = 12.0;
    /** Minimum contiguous time above a speed threshold = one effort. */
    public static final double MIN_EFFORT_S = 0.5;
    /** Accel/decel episode threshold, m/s² (ASSUMED coaching default). */
    public static final double ACCEL_THRESHOLD_MPS2 = 2.5;
    /** Hysteresis release for accel/decel episodes, m/s². */
    public static final double ACCEL_RELEASE_MPS2 = 1.0;
    /** Minimum accel/decel episode duration, seconds. */
    public static final double MIN_ACCEL_EPISODE_S = 0.2;
    /** Median frame interval above which speed reads are unreliable. */
    public static final double MAX_RELIABLE_DT_S = 0.2;
    /** Space-control grid (nearest observed player, Voronoi-style). */
    public static final int SPACE_COLS = 21;
    public static final int SPACE_ROWS = 14;
    /** Cap on frames sampled for the space-control mean. */
    public static final int SPACE_MAX_SAMPLES = 60;
    /** Players in the defensive line read (deepest four visible). */
    public static final int LINE_PLAYERS = 4;

    private TrackingPhysicalAnalytics() {
    }

    /** One player's descriptive physical line for this clip window. */
    public static final class PlayerLine {
        public final String playerId;
        public final TeamSide team;
        public final String label;
        public final int observedFrames;
        public final int usableFrames;
        /** observedFrames / usableFrames; the player's own coverage. */
        public final double coverage;
        /** Seconds spanned by accepted segments (visible, tracked time). */
        public final double trackedSeconds;
        public final double distanceM;
        public final double highSpeedDistanceM;
        public final double sprintDistanceM;
        /** Fastest {@link #SMOOTH_WINDOW_S} s mean speed; NaN if none. */
        public final double topSpeedSmoothedMps;
        /** Fastest single-segment mean speed; NaN if none. */
        public final double topSpeedRawMps;
        public final int highSpeedEfforts;
        public final int sprintEfforts;
        public final int accelCount;
        public final int decelCount;
        public final int segmentsUsed;
        public final int gapsSkipped;
        public final int jumpSegmentsExcluded;
        public final double jumpDistanceExcludedM;

        PlayerLine(String playerId, TeamSide team, String label, int observedFrames,
                   int usableFrames, double trackedSeconds, double distanceM,
                   double highSpeedDistanceM, double sprintDistanceM,
                   double topSpeedSmoothedMps, double topSpeedRawMps,
                   int highSpeedEfforts, int sprintEfforts, int accelCount,
                   int decelCount, int segmentsUsed, int gapsSkipped,
                   int jumpSegmentsExcluded, double jumpDistanceExcludedM) {
            this.playerId = playerId;
            this.team = team;
            this.label = label;
            this.observedFrames = observedFrames;
            this.usableFrames = usableFrames;
            this.coverage = usableFrames == 0 ? Double.NaN
                    : (double) observedFrames / usableFrames;
            this.trackedSeconds = trackedSeconds;
            this.distanceM = distanceM;
            this.highSpeedDistanceM = highSpeedDistanceM;
            this.sprintDistanceM = sprintDistanceM;
            this.topSpeedSmoothedMps = topSpeedSmoothedMps;
            this.topSpeedRawMps = topSpeedRawMps;
            this.highSpeedEfforts = highSpeedEfforts;
            this.sprintEfforts = sprintEfforts;
            this.accelCount = accelCount;
            this.decelCount = decelCount;
            this.segmentsUsed = segmentsUsed;
            this.gapsSkipped = gapsSkipped;
            this.jumpSegmentsExcluded = jumpSegmentsExcluded;
            this.jumpDistanceExcludedM = jumpDistanceExcludedM;
        }

        public String lineEn() {
            return label + " (" + teamNameEn(team) + "): distance "
                    + num(distanceM, 0) + " m in " + num(trackedSeconds, 1)
                    + " tracked s (coverage " + pct(coverage) + ", "
                    + observedFrames + "/" + usableFrames + " frames); top speed "
                    + num(topSpeedSmoothedMps, 1) + " m/s smoothed over "
                    + num(SMOOTH_WINDOW_S, 1) + " s (raw segment peak "
                    + num(topSpeedRawMps, 1) + " m/s); high-speed (≥"
                    + num(TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS, 1) + " m/s) "
                    + num(highSpeedDistanceM, 0) + " m in " + highSpeedEfforts
                    + " efforts; sprint (≥" + num(TrackingAnalytics.SPRINT_SPEED_MPS, 1)
                    + " m/s) " + num(sprintDistanceM, 0) + " m in " + sprintEfforts
                    + " efforts; accel " + accelCount + ", decel " + decelCount
                    + " (≥" + num(ACCEL_THRESHOLD_MPS2, 1) + " m/s²); "
                    + gapsSkipped + " gaps skipped, " + jumpSegmentsExcluded
                    + " jump segments excluded (" + num(jumpDistanceExcludedM, 0)
                    + " m, probable ID switches). Descriptive for this window only.";
        }

        public String lineDe() {
            return label + " (" + teamNameDe(team) + "): Distanz "
                    + num(distanceM, 0) + " m in " + num(trackedSeconds, 1)
                    + " getrackten s (Abdeckung " + pct(coverage) + ", "
                    + observedFrames + "/" + usableFrames + " Frames); Top-Tempo "
                    + num(topSpeedSmoothedMps, 1) + " m/s geglättet über "
                    + num(SMOOTH_WINDOW_S, 1) + " s (roher Segment-Peak "
                    + num(topSpeedRawMps, 1) + " m/s); Hochgeschwindigkeit (≥"
                    + num(TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS, 1) + " m/s) "
                    + num(highSpeedDistanceM, 0) + " m in " + highSpeedEfforts
                    + " Läufen; Sprint (≥" + num(TrackingAnalytics.SPRINT_SPEED_MPS, 1)
                    + " m/s) " + num(sprintDistanceM, 0) + " m in " + sprintEfforts
                    + " Läufen; Beschleunigungen " + accelCount + ", Abbremsungen "
                    + decelCount + " (≥" + num(ACCEL_THRESHOLD_MPS2, 1) + " m/s²); "
                    + gapsSkipped + " Lücken übersprungen, " + jumpSegmentsExcluded
                    + " Sprungsegmente ausgeschlossen (" + num(jumpDistanceExcludedM, 0)
                    + " m, wahrscheinliche ID-Wechsel). Nur beschreibend für dieses Fenster.";
        }
    }

    /** One team's descriptive shape/space line for this clip window. */
    public static final class TeamLine {
        public final TeamSide team;
        public final int framesUsed;
        /** Mean observed players of this team per used frame. */
        public final double meanVisible;
        public final double centroidX;
        public final double centroidY;
        public final double meanWidthM;
        public final double meanLengthM;
        /** Mean distance of visible players to their centroid, m. */
        public final double meanCompactnessM;
        public final double meanHullAreaM2;
        /**
         * Mean height of the deepest {@link #LINE_PLAYERS} visible
         * players above their own goal line, m; NaN when the attacking
         * direction is not stated or too few players are visible.
         */
        public final double defensiveLineHeightM;
        public final int lineFramesUsed;
        /** Deepest-four mean x (signed); reported when direction unknown. */
        public final double deepestFourMeanX;
        public final double compactnessWithBallM;
        public final int withBallFrames;
        public final double compactnessWithoutBallM;
        public final int withoutBallFrames;
        /** Mean Voronoi space-control share of sampled frames, 0..1. */
        public final double spaceControlShare;
        public final int spaceFramesSampled;

        TeamLine(TeamSide team, int framesUsed, double meanVisible, double centroidX,
                 double centroidY, double meanWidthM, double meanLengthM,
                 double meanCompactnessM, double meanHullAreaM2,
                 double defensiveLineHeightM, int lineFramesUsed,
                 double deepestFourMeanX, double compactnessWithBallM,
                 int withBallFrames, double compactnessWithoutBallM,
                 int withoutBallFrames, double spaceControlShare,
                 int spaceFramesSampled) {
            this.team = team;
            this.framesUsed = framesUsed;
            this.meanVisible = meanVisible;
            this.centroidX = centroidX;
            this.centroidY = centroidY;
            this.meanWidthM = meanWidthM;
            this.meanLengthM = meanLengthM;
            this.meanCompactnessM = meanCompactnessM;
            this.meanHullAreaM2 = meanHullAreaM2;
            this.defensiveLineHeightM = defensiveLineHeightM;
            this.lineFramesUsed = lineFramesUsed;
            this.deepestFourMeanX = deepestFourMeanX;
            this.compactnessWithBallM = compactnessWithBallM;
            this.withBallFrames = withBallFrames;
            this.compactnessWithoutBallM = compactnessWithoutBallM;
            this.withoutBallFrames = withoutBallFrames;
            this.spaceControlShare = spaceControlShare;
            this.spaceFramesSampled = spaceFramesSampled;
        }

        public String lineEn(boolean directionKnown) {
            StringBuilder sb = new StringBuilder();
            sb.append(teamNameEn(team)).append(" shape (descriptive, ")
                    .append(framesUsed).append(" frames, mean ")
                    .append(num(meanVisible, 1)).append(" visible players/frame): centroid x ")
                    .append(num(centroidX, 1)).append(" m, y ").append(num(centroidY, 1))
                    .append(" m; width ").append(num(meanWidthM, 1))
                    .append(" m, length ").append(num(meanLengthM, 1))
                    .append(" m; compactness ").append(num(meanCompactnessM, 1))
                    .append(" m mean distance to centroid; hull area ")
                    .append(num(meanHullAreaM2, 0)).append(" m²; ");
            if (directionKnown && Double.isFinite(defensiveLineHeightM)) {
                sb.append("defensive line (deepest ").append(LINE_PLAYERS)
                        .append(" visible) ").append(num(defensiveLineHeightM, 1))
                        .append(" m above own goal over ").append(lineFramesUsed)
                        .append(" frames; ");
            } else {
                sb.append("defensive line height not claimed (")
                        .append(directionKnown ? "too few visible players"
                                : "attacking direction not stated")
                        .append("; deepest-").append(LINE_PLAYERS)
                        .append(" mean x ").append(num(deepestFourMeanX, 1))
                        .append(" m over ").append(lineFramesUsed).append(" frames); ");
            }
            sb.append("compactness with ball ").append(num(compactnessWithBallM, 1))
                    .append(" m (").append(withBallFrames).append(" frames), without ball ")
                    .append(num(compactnessWithoutBallM, 1)).append(" m (")
                    .append(withoutBallFrames).append(" frames); nearest-player "
                            + "Voronoi share (not pitch control) ")
                    .append(pct(spaceControlShare)).append(" of cells (nearest observed "
                            + "player, ").append(SPACE_COLS).append("×").append(SPACE_ROWS)
                    .append(" grid, ").append(spaceFramesSampled)
                    .append(" frames sampled; visible players only).");
            return sb.toString();
        }

        public String lineDe(boolean directionKnown) {
            StringBuilder sb = new StringBuilder();
            sb.append(teamNameDe(team)).append("-Form (beschreibend, ")
                    .append(framesUsed).append(" Frames, im Mittel ")
                    .append(num(meanVisible, 1)).append(" sichtbare Spieler/Frame): "
                            + "Schwerpunkt x ")
                    .append(num(centroidX, 1)).append(" m, y ").append(num(centroidY, 1))
                    .append(" m; Breite ").append(num(meanWidthM, 1))
                    .append(" m, Länge ").append(num(meanLengthM, 1))
                    .append(" m; Kompaktheit ").append(num(meanCompactnessM, 1))
                    .append(" m mittlerer Abstand zum Schwerpunkt; Hüllenfläche ")
                    .append(num(meanHullAreaM2, 0)).append(" m²; ");
            if (directionKnown && Double.isFinite(defensiveLineHeightM)) {
                sb.append("Abwehrlinie (tiefste ").append(LINE_PLAYERS)
                        .append(" sichtbare) ").append(num(defensiveLineHeightM, 1))
                        .append(" m über der eigenen Torlinie, über ").append(lineFramesUsed)
                        .append(" Frames; ");
            } else {
                sb.append("Abwehrlinien-Höhe nicht behauptet (")
                        .append(directionKnown ? "zu wenige sichtbare Spieler"
                                : "Angriffsrichtung nicht angegeben")
                        .append("; Mittel-x der tiefsten ").append(LINE_PLAYERS)
                        .append(" ").append(num(deepestFourMeanX, 1))
                        .append(" m über ").append(lineFramesUsed).append(" Frames); ");
            }
            sb.append("Kompaktheit mit Ball ").append(num(compactnessWithBallM, 1))
                    .append(" m (").append(withBallFrames).append(" Frames), ohne Ball ")
                    .append(num(compactnessWithoutBallM, 1)).append(" m (")
                    .append(withoutBallFrames).append(" Frames); Nächster-Spieler-"
                            + "Voronoi-Anteil (keine Raumkontrolle) ")
                    .append(pct(spaceControlShare)).append(" der Zellen (nächster "
                            + "beobachteter Spieler, ").append(SPACE_COLS).append("×")
                    .append(SPACE_ROWS).append("-Raster, ").append(spaceFramesSampled)
                    .append(" Frames abgetastet; nur sichtbare Spieler).");
            return sb.toString();
        }
    }

    /** Full descriptive report for one clip window. */
    public static final class Report {
        public final List<PlayerLine> players;
        public final TeamLine home;
        public final TeamLine away;
        public final int usableFrames;
        public final double medianDtS;
        public final double effectiveFps;
        public final boolean speedReliable;
        public final boolean directionKnown;

        Report(List<PlayerLine> players, TeamLine home, TeamLine away, int usableFrames,
               double medianDtS, boolean directionKnown) {
            this.players = players;
            this.home = home;
            this.away = away;
            this.usableFrames = usableFrames;
            this.medianDtS = medianDtS;
            this.effectiveFps = medianDtS > 0 ? 1.0 / medianDtS : Double.NaN;
            this.speedReliable = Double.isFinite(medianDtS) && medianDtS <= MAX_RELIABLE_DT_S;
            this.directionKnown = directionKnown;
        }

        public PlayerLine topByHighSpeedDistance() {
            PlayerLine best = null;
            for (PlayerLine p : players) {
                if (best == null || p.highSpeedDistanceM > best.highSpeedDistanceM) best = p;
            }
            return best;
        }

        public String methodNoteEn() {
            return "Descriptive only, this window: observed positions in usable frames; "
                    + "sampling median interval " + num(medianDtS, 3) + " s (effective "
                    + num(effectiveFps, 1) + " fps)"
                    + (speedReliable ? "" : " — above the " + num(MAX_RELIABLE_DT_S, 1)
                            + " s reliability limit, so speed reads are unreliable")
                    + "; top speed smoothed over " + num(SMOOTH_WINDOW_S, 1)
                    + " s with the raw segment peak beside it; gaps over "
                    + num(MAX_GAP_S, 1) + " s break tracks; segments over "
                    + num(MAX_PLAUSIBLE_SPEED_MPS, 0)
                    + " m/s excluded as probable ID switches; off-camera players are "
                    + "absent from every denominator, never counted at zero.";
        }

        public String methodNoteDe() {
            return "Nur beschreibend, dieses Fenster: beobachtete Positionen in nutzbaren "
                    + "Frames; medianes Abtastintervall " + num(medianDtS, 3)
                    + " s (effektiv " + num(effectiveFps, 1) + " fps)"
                    + (speedReliable ? "" : " — über der Zuverlässigkeitsgrenze von "
                            + num(MAX_RELIABLE_DT_S, 1)
                            + " s, Tempoangaben sind also unzuverlässig")
                    + "; Top-Tempo geglättet über " + num(SMOOTH_WINDOW_S, 1)
                    + " s mit rohem Segment-Peak daneben; Lücken über "
                    + num(MAX_GAP_S, 1) + " s trennen Tracks; Segmente über "
                    + num(MAX_PLAUSIBLE_SPEED_MPS, 0)
                    + " m/s als wahrscheinliche ID-Wechsel ausgeschlossen; Spieler "
                    + "außerhalb des Bildes fehlen in jedem Nenner, nie als null gezählt.";
        }
    }

    /**
     * Compute the report. {@code directionKnown} must be the clip's
     * stated-direction flag: without it no line height is claimed.
     */
    public static Report compute(List<TrackingFrame> frames, TrackedMatch match,
                                 TrackingAnalytics.FrameUse use,
                                 boolean directionKnown) {
        List<TrackingFrame> usable = new ArrayList<>();
        if (frames != null) {
            for (TrackingFrame f : frames) {
                if (use == null || use.usable(f.frameIndex)) usable.add(f);
            }
        }
        double medianDt = medianDt(usable);
        List<PlayerLine> players = playerLines(usable, match);
        Map<Long, TeamSide> possessionByFrame = new LinkedHashMap<>();
        if (match != null && !usable.isEmpty()) {
            TrackingAnalytics.PossessionSummary possession =
                    TrackingAnalytics.possession(frames, match, use);
            for (TrackingAnalytics.PossessionFrame pf : possession.frames) {
                if (pf.team != null) possessionByFrame.put(pf.frameIndex, pf.team);
            }
        }
        double[] space = spaceControlShares(usable, match);
        int spaceSampled = (int) space[2];
        TeamLine home = teamLine(usable, match, TeamSide.HOME, possessionByFrame,
                directionKnown, space[0], spaceSampled);
        TeamLine away = teamLine(usable, match, TeamSide.AWAY, possessionByFrame,
                directionKnown, space[1], spaceSampled);
        return new Report(players, home, away, usable.size(), medianDt, directionKnown);
    }

    // ------------------------------------------------------------ players --

    private static final class Sample {
        final double t;
        final double x;
        final double y;
        final int period;

        Sample(double t, double x, double y, int period) {
            this.t = t;
            this.x = x;
            this.y = y;
            this.period = period;
        }
    }

    private static List<PlayerLine> playerLines(List<TrackingFrame> usable,
                                                TrackedMatch match) {
        Map<String, List<Sample>> byPlayer = new LinkedHashMap<>();
        for (TrackingFrame frame : usable) {
            for (Map.Entry<String, TrackedObject> e : frame.players.entrySet()) {
                TrackedObject obj = e.getValue();
                if (obj == null || !obj.isDetected || obj.point == null
                        || !Double.isFinite(frame.timeSeconds)
                        || !Double.isFinite(obj.point.x)
                        || !Double.isFinite(obj.point.y)) continue;
                if (match == null || match.playerById(e.getKey()) == null) continue;
                List<Sample> list = byPlayer.get(e.getKey());
                if (list == null) {
                    list = new ArrayList<>();
                    byPlayer.put(e.getKey(), list);
                }
                list.add(new Sample(frame.timeSeconds, obj.point.x, obj.point.y,
                        frame.period));
            }
        }
        List<PlayerLine> out = new ArrayList<>();
        for (Map.Entry<String, List<Sample>> e : byPlayer.entrySet()) {
            TrackedPlayer meta = match == null ? null : match.playerById(e.getKey());
            TeamSide team = meta == null ? null : meta.team;
            if (team == null) continue;
            String label = meta != null && meta.displayName != null
                    && !meta.displayName.trim().isEmpty()
                    ? meta.displayName.trim() : "track " + e.getKey();
            out.add(playerLine(e.getKey(), team, label, e.getValue(), usable.size()));
        }
        Collections.sort(out, new Comparator<PlayerLine>() {
            @Override
            public int compare(PlayerLine a, PlayerLine b) {
                int byDistance = Double.compare(b.distanceM, a.distanceM);
                return byDistance != 0 ? byDistance
                        : a.playerId.compareTo(b.playerId);
            }
        });
        return out;
    }

    private static PlayerLine playerLine(String id, TeamSide team, String label,
                                         List<Sample> samples, int usableFrames) {
        double distance = 0.0;
        double hsrDistance = 0.0;
        double sprintDistance = 0.0;
        double trackedSeconds = 0.0;
        double topRaw = Double.NaN;
        double topSmoothed = Double.NaN;
        int segmentsUsed = 0;
        int gaps = 0;
        int jumps = 0;
        double jumpDistance = 0.0;
        // Accepted segment speeds/durations, with run breaks marked by NaN.
        List<Double> segSpeed = new ArrayList<>();
        List<Double> segDt = new ArrayList<>();
        int runStart = 0;
        for (int i = 1; i <= samples.size(); i++) {
            boolean last = i == samples.size();
            double dt = last ? 0.0 : samples.get(i).t - samples.get(i - 1).t;
            double dist = last ? 0.0 : Math.hypot(samples.get(i).x - samples.get(i - 1).x,
                    samples.get(i).y - samples.get(i - 1).y);
            double speed = dt > 0 ? dist / dt : Double.NaN;
            boolean accept = !last && dt > 0 && dt <= MAX_GAP_S
                    && samples.get(i).period == samples.get(i - 1).period
                    && speed <= MAX_PLAUSIBLE_SPEED_MPS;
            if (!last && !accept) {
                if (dt > 0 && dt <= MAX_GAP_S && speed > MAX_PLAUSIBLE_SPEED_MPS) {
                    jumps++;
                    jumpDistance += dist;
                } else {
                    gaps++;
                }
            }
            if (accept) {
                segmentsUsed++;
                trackedSeconds += dt;
                distance += dist;
                if (speed >= TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS) {
                    hsrDistance += dist;
                }
                if (speed >= TrackingAnalytics.SPRINT_SPEED_MPS) {
                    sprintDistance += dist;
                }
                if (!Double.isFinite(topRaw) || speed > topRaw) topRaw = speed;
                segSpeed.add(speed);
                segDt.add(dt);
            } else {
                // Close the contiguous run [runStart, i-1] for smoothing.
                for (int a = runStart; a < i; a++) {
                    int b = a;
                    while (b + 1 < i
                            && samples.get(b + 1).t - samples.get(a).t <= SMOOTH_WINDOW_S) {
                        b++;
                    }
                    if (b > a) {
                        double windowDt = samples.get(b).t - samples.get(a).t;
                        if (windowDt > 0) {
                            double windowSpeed = Math.hypot(
                                    samples.get(b).x - samples.get(a).x,
                                    samples.get(b).y - samples.get(a).y) / windowDt;
                            if (!Double.isFinite(topSmoothed)
                                    || windowSpeed > topSmoothed) {
                                topSmoothed = windowSpeed;
                            }
                        }
                    }
                }
                runStart = i;
                if (!last) {
                    segSpeed.add(Double.NaN);
                    segDt.add(0.0);
                }
            }
        }
        int hsrEfforts = countEfforts(segSpeed, segDt,
                TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS);
        int sprintEfforts = countEfforts(segSpeed, segDt,
                TrackingAnalytics.SPRINT_SPEED_MPS);
        int[] accelDecel = countAccelDecel(segSpeed, segDt);
        return new PlayerLine(id, team, label, samples.size(), usableFrames,
                trackedSeconds, distance, hsrDistance, sprintDistance,
                topSmoothed, topRaw, hsrEfforts, sprintEfforts,
                accelDecel[0], accelDecel[1], segmentsUsed, gaps, jumps, jumpDistance);
    }

    private static int countEfforts(List<Double> segSpeed, List<Double> segDt,
                                    double threshold) {
        int efforts = 0;
        double runDuration = 0.0;
        for (int i = 0; i <= segSpeed.size(); i++) {
            boolean above = i < segSpeed.size()
                    && Double.isFinite(segSpeed.get(i)) && segSpeed.get(i) >= threshold;
            if (above) {
                runDuration += segDt.get(i);
            } else {
                if (runDuration >= MIN_EFFORT_S) efforts++;
                runDuration = 0.0;
            }
        }
        return efforts;
    }

    private static int[] countAccelDecel(List<Double> segSpeed, List<Double> segDt) {
        List<Double> accel = new ArrayList<>();
        List<Double> accelDt = new ArrayList<>();
        for (int i = 1; i < segSpeed.size(); i++) {
            double v1 = segSpeed.get(i - 1);
            double v2 = segSpeed.get(i);
            if (!Double.isFinite(v1) || !Double.isFinite(v2)) {
                accel.add(Double.NaN);
                accelDt.add(0.0);
                continue;
            }
            double midDt = (segDt.get(i - 1) + segDt.get(i)) / 2.0;
            accel.add(midDt > 0 ? (v2 - v1) / midDt : Double.NaN);
            accelDt.add(midDt);
        }
        return new int[]{countEpisodes(accel, accelDt, 1.0),
                countEpisodes(accel, accelDt, -1.0)};
    }

    private static int countEpisodes(List<Double> accel, List<Double> accelDt,
                                     double sign) {
        int episodes = 0;
        boolean inEpisode = false;
        double duration = 0.0;
        for (int i = 0; i <= accel.size(); i++) {
            double a = i < accel.size() ? accel.get(i) * sign : Double.NaN;
            if (!inEpisode) {
                if (Double.isFinite(a) && a >= ACCEL_THRESHOLD_MPS2) {
                    inEpisode = true;
                    duration = accelDt.get(i);
                }
            } else if (Double.isFinite(a) && a >= ACCEL_RELEASE_MPS2) {
                duration += accelDt.get(i);
            } else {
                if (duration >= MIN_ACCEL_EPISODE_S) episodes++;
                inEpisode = false;
                duration = 0.0;
                // The sample that closed the episode may open the next.
                if (Double.isFinite(a) && a >= ACCEL_THRESHOLD_MPS2) {
                    inEpisode = true;
                    duration = accelDt.get(i);
                }
            }
        }
        return episodes;
    }

    // -------------------------------------------------------------- teams --

    private static TeamLine teamLine(List<TrackingFrame> usable, TrackedMatch match,
                                     TeamSide team, Map<Long, TeamSide> possessionByFrame,
                                     boolean directionKnown, double spaceShare,
                                     int spaceSampled) {
        int framesUsed = 0;
        long visibleTotal = 0;
        double sumCentroidX = 0.0;
        double sumCentroidY = 0.0;
        double sumWidth = 0.0;
        double sumLength = 0.0;
        double sumCompactness = 0.0;
        double sumHullArea = 0.0;
        double sumLineHeight = 0.0;
        double sumDeepestX = 0.0;
        int lineFrames = 0;
        double sumWithBall = 0.0;
        int withBall = 0;
        double sumWithoutBall = 0.0;
        int withoutBall = 0;
        for (TrackingFrame frame : usable) {
            List<PitchPoint> points = observedPoints(frame, match, team);
            if (points.size() < TrackingAnalytics.MIN_SHAPE_POINTS) continue;
            framesUsed++;
            visibleTotal += points.size();
            double minX = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double maxY = -Double.MAX_VALUE;
            double sx = 0.0;
            double sy = 0.0;
            List<Double> xs = new ArrayList<>();
            for (PitchPoint p : points) {
                sx += p.x;
                sy += p.y;
                xs.add(p.x);
                if (p.x < minX) minX = p.x;
                if (p.x > maxX) maxX = p.x;
                if (p.y < minY) minY = p.y;
                if (p.y > maxY) maxY = p.y;
            }
            PitchPoint centroid = new PitchPoint(sx / points.size(), sy / points.size());
            double distSum = 0.0;
            for (PitchPoint p : points) distSum += p.distanceTo(centroid);
            double compactness = distSum / points.size();
            sumCentroidX += centroid.x;
            sumCentroidY += centroid.y;
            sumWidth += maxY - minY;
            sumLength += maxX - minX;
            sumCompactness += compactness;
            sumHullArea += hullArea(TrackingAnalytics.convexHull(points));
            TeamSide owner = possessionByFrame.get(frame.frameIndex);
            if (owner == team) {
                sumWithBall += compactness;
                withBall++;
            } else if (owner != null) {
                sumWithoutBall += compactness;
                withoutBall++;
            }
            if (points.size() >= LINE_PLAYERS && match != null) {
                Collections.sort(xs);
                boolean attacksPlusX = match.attackDirection(team, frame.period)
                        == AttackDirection.PLUS_X;
                double deepestSum = 0.0;
                for (int k = 0; k < LINE_PLAYERS; k++) {
                    deepestSum += attacksPlusX ? xs.get(k)
                            : xs.get(xs.size() - 1 - k);
                }
                double deepestMeanX = deepestSum / LINE_PLAYERS;
                sumDeepestX += deepestMeanX;
                if (directionKnown) {
                    sumLineHeight += attacksPlusX
                            ? deepestMeanX + Pitch.STANDARD.halfLength()
                            : Pitch.STANDARD.halfLength() - deepestMeanX;
                }
                lineFrames++;
            }
        }
        return new TeamLine(team, framesUsed,
                framesUsed == 0 ? Double.NaN : (double) visibleTotal / framesUsed,
                mean(sumCentroidX, framesUsed), mean(sumCentroidY, framesUsed),
                mean(sumWidth, framesUsed), mean(sumLength, framesUsed),
                mean(sumCompactness, framesUsed), mean(sumHullArea, framesUsed),
                directionKnown ? mean(sumLineHeight, lineFrames) : Double.NaN,
                lineFrames, mean(sumDeepestX, lineFrames),
                mean(sumWithBall, withBall), withBall,
                mean(sumWithoutBall, withoutBall), withoutBall,
                spaceShare, spaceSampled);
    }

    private static List<PitchPoint> observedPoints(TrackingFrame frame,
                                                   TrackedMatch match, TeamSide team) {
        List<PitchPoint> points = new ArrayList<>();
        for (Map.Entry<String, TrackedObject> e : frame.players.entrySet()) {
            TrackedObject obj = e.getValue();
            if (obj == null || !obj.isDetected || obj.point == null) continue;
            TrackedPlayer meta = match == null ? null : match.playerById(e.getKey());
            if (meta != null && meta.team == team) points.add(obj.point);
        }
        return points;
    }

    /**
     * Voronoi space-control shares from observed players only.
     * Returns {homeShare, awayShare, framesSampled}; shares are NaN
     * when no frame has observed players on both sides.
     */
    private static double[] spaceControlShares(List<TrackingFrame> usable,
                                               TrackedMatch match) {
        if (usable.isEmpty() || match == null) {
            return new double[]{Double.NaN, Double.NaN, 0};
        }
        int stride = Math.max(1, usable.size() / SPACE_MAX_SAMPLES);
        double homeSum = 0.0;
        double awaySum = 0.0;
        int sampled = 0;
        Pitch pitch = Pitch.STANDARD;
        for (int i = 0; i < usable.size(); i += stride) {
            TrackingFrame frame = usable.get(i);
            List<PitchPoint> home = observedPoints(frame, match, TeamSide.HOME);
            List<PitchPoint> away = observedPoints(frame, match, TeamSide.AWAY);
            if (home.isEmpty() || away.isEmpty()) continue;
            int homeCells = 0;
            int awayCells = 0;
            for (int row = 0; row < SPACE_ROWS; row++) {
                double cy = -pitch.halfWidth()
                        + (row + 0.5) * pitch.widthMeters / SPACE_ROWS;
                for (int col = 0; col < SPACE_COLS; col++) {
                    double cx = -pitch.halfLength()
                            + (col + 0.5) * pitch.lengthMeters / SPACE_COLS;
                    double homeDist = minDistance(home, cx, cy);
                    double awayDist = minDistance(away, cx, cy);
                    if (homeDist + 0.01 < awayDist) {
                        homeCells++;
                    } else if (awayDist + 0.01 < homeDist) {
                        awayCells++;
                    }
                }
            }
            int total = SPACE_COLS * SPACE_ROWS;
            homeSum += (double) homeCells / total;
            awaySum += (double) awayCells / total;
            sampled++;
        }
        if (sampled == 0) return new double[]{Double.NaN, Double.NaN, 0};
        return new double[]{homeSum / sampled, awaySum / sampled, sampled};
    }

    private static double minDistance(List<PitchPoint> points, double x, double y) {
        double best = Double.MAX_VALUE;
        for (PitchPoint p : points) {
            double d = Math.hypot(p.x - x, p.y - y);
            if (d < best) best = d;
        }
        return best;
    }

    private static double hullArea(List<PitchPoint> hull) {
        if (hull == null || hull.size() < 3) return 0.0;
        double sum = 0.0;
        for (int i = 0; i < hull.size(); i++) {
            PitchPoint a = hull.get(i);
            PitchPoint b = hull.get((i + 1) % hull.size());
            sum += a.x * b.y - b.x * a.y;
        }
        return Math.abs(sum) / 2.0;
    }

    private static double medianDt(List<TrackingFrame> usable) {
        List<Double> dts = new ArrayList<>();
        for (int i = 1; i < usable.size(); i++) {
            double dt = usable.get(i).timeSeconds - usable.get(i - 1).timeSeconds;
            if (dt > 0) dts.add(dt);
        }
        if (dts.isEmpty()) return Double.NaN;
        Collections.sort(dts);
        int mid = dts.size() / 2;
        return dts.size() % 2 == 1 ? dts.get(mid)
                : (dts.get(mid - 1) + dts.get(mid)) / 2.0;
    }

    private static double mean(double sum, int n) {
        return n == 0 ? Double.NaN : sum / n;
    }

    static String teamNameEn(TeamSide team) {
        return team == TeamSide.HOME ? "home" : "away";
    }

    static String teamNameDe(TeamSide team) {
        return team == TeamSide.HOME ? "Heim" : "Auswärts";
    }

    private static String pct(double share) {
        return TrackingProvenance.pct(share);
    }

    private static String num(double value, int decimals) {
        return TrackingProvenance.num(value, decimals);
    }
}
