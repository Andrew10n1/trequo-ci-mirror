package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Replay overlay data (Lane 9): team shape / defensive line / compactness,
 * speed trails and an incremental heatmap accumulator, plus the TalkBack
 * readout that replaces the picture for a screen-reader coach.
 *
 * <p>Everything here is data, not drawing: {@code TrackingReplayView} renders
 * it, tests assert it. Observed positions only — an extrapolated player is
 * drawn by the view (hollow) but never shapes a line, a trail or a heat cell.
 * Trail points are stride-capped so a 25 fps feed costs the same to draw as
 * a 10 fps feed.
 */
public final class ReplayOverlays {

    private ReplayOverlays() {}

    /** Shape of one team in one frame, coaching vocabulary. */
    public static final class Shape {
        public final TeamSide team;
        public final boolean sufficient;
        public final int observedOutfield;
        /** Distance of the back line's centre from its own goal line, metres. */
        public final double defensiveLineHeightM;
        /** Mean distance to centroid — lower is more compact. */
        public final double compactnessM;
        public final double widthM;
        public final double depthM;
        public final double hullAreaM2;
        public final double centroidX;
        public final double centroidY;
        public final List<Integer> lineSizes;
        public final List<Double> lineCentresX;

        Shape(TeamSide team, boolean sufficient, int observedOutfield,
              double defensiveLineHeightM, double compactnessM, double widthM,
              double depthM, double hullAreaM2, double centroidX, double centroidY,
              List<Integer> lineSizes, List<Double> lineCentresX) {
            this.team = team;
            this.sufficient = sufficient;
            this.observedOutfield = observedOutfield;
            this.defensiveLineHeightM = defensiveLineHeightM;
            this.compactnessM = compactnessM;
            this.widthM = widthM;
            this.depthM = depthM;
            this.hullAreaM2 = hullAreaM2;
            this.centroidX = centroidX;
            this.centroidY = centroidY;
            this.lineSizes = lineSizes;
            this.lineCentresX = lineCentresX;
        }

        public String readout(boolean german) {
            String name = team == TeamSide.HOME
                    ? (german ? "Heim" : "Home") : (german ? "Gast" : "Away");
            if (!sufficient) {
                return german
                        ? name + ": Form nicht belastbar (nur " + observedOutfield
                                + " Feldspieler beobachtet)."
                        : name + ": shape not quotable (only " + observedOutfield
                                + " outfield players observed).";
            }
            String lines = lineSizes.toString().replaceAll("[\\[\\],]", "").trim()
                    .replace(" ", "-");
            return german
                    ? String.format(Locale.GERMAN,
                            "%s: Abwehrlinie %.0f m vor dem eigenen Tor, kompakt "
                                    + "%.1f m, Breite %.0f m, Tiefe %.0f m, Linien %s.",
                            name, defensiveLineHeightM, compactnessM, widthM, depthM, lines)
                    : String.format(Locale.ROOT,
                            "%s: defensive line %.0f m from own goal, compactness "
                                    + "%.1f m, width %.0f m, depth %.0f m, lines %s.",
                            name, defensiveLineHeightM, compactnessM, widthM, depthM, lines);
        }
    }

    /**
     * Shape for {@code team}; defensive-line height is measured from the goal
     * the team defends in {@code frame.period} (attack direction from match
     * metadata, so period 2 flips correctly).
     */
    public static Shape shape(TrackingFrame frame, TeamSide team, TrackedMatch match) {
        TeamShapeLines lines = TeamShapeLines.of(frame, team, match);
        double sumX = 0, sumY = 0;
        int n = 0;
        if (frame != null && match != null) {
            for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
                TrackedPlayer meta = match.playerById(entry.getKey());
                if (meta == null || meta.team != team || PassingLanes.isKeeper(meta)) {
                    continue;
                }
                if (!entry.getValue().isDetected) continue;
                sumX += entry.getValue().point.x;
                sumY += entry.getValue().point.y;
                n++;
            }
        }
        double lineHeight = Double.NaN;
        if (lines.sufficient && match != null && !lines.lineCentresX.isEmpty()) {
            boolean attacksPlusX =
                    match.attackDirection(team, frame.period) == AttackDirection.PLUS_X;
            // Line centres are ordered along +x; the back line is the one
            // nearest the defended goal.
            double backCentre = attacksPlusX
                    ? lines.lineCentresX.get(0)
                    : lines.lineCentresX.get(lines.lineCentresX.size() - 1);
            lineHeight = attacksPlusX
                    ? backCentre + match.pitch.halfLength()
                    : match.pitch.halfLength() - backCentre;
        }
        return new Shape(team, lines.sufficient, lines.outfieldDetected, lineHeight,
                lines.meanDistanceToCentroidM, lines.widthM, lines.depthM,
                lines.hullAreaM2, n == 0 ? 0 : sumX / n, n == 0 ? 0 : sumY / n,
                lines.lineSizes, lines.lineCentresX);
    }

    /** One player's recent path with per-point speed for colour/width. */
    public static final class SpeedTrail {
        public final String playerId;
        public final TeamSide team;
        public final double[] xs;
        public final double[] ys;
        /** Speed arriving at each point, m/s (first point 0). */
        public final double[] speedsMps;
        public final double topSpeedMps;

        SpeedTrail(String playerId, TeamSide team, double[] xs, double[] ys,
                   double[] speedsMps, double topSpeedMps) {
            this.playerId = playerId;
            this.team = team;
            this.xs = xs;
            this.ys = ys;
            this.speedsMps = speedsMps;
            this.topSpeedMps = topSpeedMps;
        }
    }

    /** Hard cap on drawn trail points per player, whatever the feed rate. */
    public static final int MAX_TRAIL_POINTS = 40;

    /**
     * Speed trails ending at {@code endPosition} (inclusive), looking back
     * {@code seconds}. Stride is chosen from the window size so 25 fps
     * Metrica and 10 fps SkillCorner both yield at most
     * {@link #MAX_TRAIL_POINTS} points; speeds use real time steps.
     */
    public static List<SpeedTrail> speedTrails(List<TrackingFrame> frames,
                                               int endPosition, double seconds,
                                               TrackedMatch match) {
        List<SpeedTrail> out = new ArrayList<>();
        if (frames == null || frames.isEmpty() || match == null) return out;
        int end = Math.max(0, Math.min(endPosition, frames.size() - 1));
        double endTime = frames.get(end).timeSeconds;
        int start = end;
        while (start > 0 && endTime - frames.get(start - 1).timeSeconds <= seconds
                && frames.get(start - 1).period == frames.get(end).period) {
            start--;
        }
        int window = end - start + 1;
        int stride = Math.max(1, (int) Math.ceil(window / (double) MAX_TRAIL_POINTS));
        for (TrackedPlayer player : match.players) {
            List<Double> xs = new ArrayList<>();
            List<Double> ys = new ArrayList<>();
            List<Double> speeds = new ArrayList<>();
            double top = 0;
            PitchPoint prev = null;
            double prevTime = 0;
            for (int i = start; i <= end; i += stride) {
                TrackingFrame frame = frames.get(i);
                TrackedObject object = frame.players.get(player.id);
                if (object == null || object.point == null || !object.isDetected) {
                    prev = null;
                    continue;
                }
                double speed = 0;
                if (prev != null && frame.timeSeconds > prevTime) {
                    speed = Math.min(PitchControlModel.VELOCITY_CAP_MPS,
                            object.point.distanceTo(prev)
                                    / (frame.timeSeconds - prevTime));
                }
                xs.add(object.point.x);
                ys.add(object.point.y);
                speeds.add(speed);
                top = Math.max(top, speed);
                prev = object.point;
                prevTime = frame.timeSeconds;
            }
            if (xs.size() < 2) continue;
            int m = xs.size();
            double[] xa = new double[m];
            double[] ya = new double[m];
            double[] sa = new double[m];
            for (int i = 0; i < m; i++) {
                xa[i] = xs.get(i);
                ya[i] = ys.get(i);
                sa[i] = speeds.get(i);
            }
            out.add(new SpeedTrail(player.id, player.team, xa, ya, sa, top));
        }
        return out;
    }

    /**
     * Incremental heatmap: add frames as the playhead advances; rebuild from
     * scratch when scrubbing backwards ({@link #rebuildTo}). Counts are
     * observed samples per cell per team plus ball.
     */
    public static final class HeatAccumulator {
        public final int cols;
        public final int rows;
        public final int[] home;
        public final int[] away;
        public final int[] ball;
        private int framesAdded;
        private int max;

        public HeatAccumulator(int cols, int rows) {
            this.cols = Math.max(1, Math.min(35, cols));
            this.rows = Math.max(1, Math.min(23, rows));
            this.home = new int[this.cols * this.rows];
            this.away = new int[this.cols * this.rows];
            this.ball = new int[this.cols * this.rows];
        }

        public int framesAdded() { return framesAdded; }
        public int max() { return max; }

        public void reset() {
            java.util.Arrays.fill(home, 0);
            java.util.Arrays.fill(away, 0);
            java.util.Arrays.fill(ball, 0);
            framesAdded = 0;
            max = 0;
        }

        public void addFrame(TrackingFrame frame, TrackedMatch match) {
            if (frame == null || match == null) return;
            framesAdded++;
            for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
                TrackedPlayer meta = match.playerById(entry.getKey());
                TrackedObject object = entry.getValue();
                if (meta == null || object == null || object.point == null
                        || !object.isDetected) {
                    continue;
                }
                bump(meta.team == TeamSide.HOME ? home : away, object.point, match.pitch);
            }
            if (frame.ball != null && frame.ball.point != null && frame.ball.isDetected) {
                bump(ball, frame.ball.point, match.pitch);
            }
        }

        /** Rebuild accumulation for frames[0..position] (scrub-back path). */
        public void rebuildTo(List<TrackingFrame> frames, int position,
                              TrackedMatch match) {
            reset();
            if (frames == null) return;
            int end = Math.max(0, Math.min(position, frames.size() - 1));
            for (int i = 0; i <= end; i++) addFrame(frames.get(i), match);
        }

        private void bump(int[] cells, PitchPoint point, Pitch pitch) {
            if (!pitch.contains(point)) return;
            int col = Math.min(cols - 1,
                    (int) ((point.x + pitch.halfLength()) / pitch.lengthMeters * cols));
            int row = Math.min(rows - 1,
                    (int) ((point.y + pitch.halfWidth()) / pitch.widthMeters * rows));
            int value = ++cells[row * cols + col];
            if (value > max) max = value;
        }

        /** 0..1 intensity for drawing; 0 when nothing accumulated. */
        public double intensity(TeamSide team, int col, int row) {
            if (max <= 0 || col < 0 || row < 0 || col >= cols || row >= rows) return 0;
            int[] cells = team == TeamSide.HOME ? home : away;
            return cells[row * cols + col] / (double) max;
        }
    }

    /**
     * TalkBack timeline alternative: one spoken line per playhead position —
     * clock, nearest event, control, both shapes. This is the non-visual
     * replay; the event list in the screen is its navigable form.
     */
    public static String talkBackLine(TrackingFrame frame, ReplaySync.Marker marker,
                                      PitchControlModel.Result control,
                                      Shape homeShape, Shape awayShape,
                                      boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Minute " : "Clock ")
                .append(TrackingViewerState.formatClock(
                        frame == null ? 0 : frame.timeSeconds))
                .append(". ");
        if (marker != null) {
            sb.append(german ? "Letztes Ereignis: " : "Latest event: ")
                    .append(ReplaySync.label(marker, german)).append(". ");
        } else {
            sb.append(german ? "Noch kein Ereignis. " : "No event yet. ");
        }
        if (control != null) sb.append(control.readout(german)).append(' ');
        if (homeShape != null) sb.append(homeShape.readout(german)).append(' ');
        if (awayShape != null) sb.append(awayShape.readout(german));
        return sb.toString().trim();
    }
}
