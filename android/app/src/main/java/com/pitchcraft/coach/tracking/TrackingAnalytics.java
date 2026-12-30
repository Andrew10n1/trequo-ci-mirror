package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tracking analytics: team shape, pressing triggers, off-ball runs and
 * pitch control, computed from canonical {@link TrackingFrame}s.
 *
 * These are the coaching lenses the tracking viewer exists for: pressing,
 * shape and off-ball runs need positions, not just events. All functions
 * are pure (frames in, numbers out) and work identically for SkillCorner,
 * Metrica and IDSSE frames because the parsers already normalised them.
 *
 * Thresholds are named constants with their rationale in the KDoc — a
 * coach (or the integration lane) can tune them without hunting literals.
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
public final class TrackingAnalytics {

    // -- Speed bands (m/s). Sprint ~7 m/s is elite; high-intensity running
    //    is usually banded from 5.5 m/s (SkillCorner physical glossary).
    public static final double HIGH_INTENSITY_SPEED_MPS = 5.5;
    public static final double SPRINT_SPEED_MPS = 7.0;

    // -- Pressing. A press is "on" when the ball carrier is closed down:
    //    at least one opponent within PRESS_RADIUS_M and closing (distance
    //    shrinking faster than CLOSING_SPEED_MPS), or two opponents within
    //    the wider radius. These are coaching defaults, not physics.
    public static final double PRESS_RADIUS_M = 3.0;
    public static final double PRESS_WIDE_RADIUS_M = 5.0;
    public static final double CLOSING_SPEED_MPS = 2.0;
    public static final int PRESS_MIN_DEFENDERS = 2;

    // -- Derived off-ball runs: a player without the ball sustaining at
    //    least HIGH_INTENSITY_SPEED_MPS for at least this long, moving
    //    broadly towards the opponent goal.
    public static final double RUN_MIN_DURATION_S = 0.8;
    public static final double RUN_MIN_DISTANCE_M = 5.0;

    private TrackingAnalytics() {
    }

    /** Team shape in one frame. */
    public static final class TeamShape {
        public final TeamSide team;
        public final int playerCount;
        /** Mean position of the team's outfield players. */
        public final PitchPoint centroid;
        /** Length in metres (max x - min x of the team's players). */
        public final double length;
        /** Width in metres (max y - min y). */
        public final double width;
        /** Mean x of the team — how high up the pitch the block sits. */
        public final double teamHeight;
        /** Mean distance of each player to the centroid (compactness). */
        public final double meanDistanceToCentroid;
        /** Convex hull of the team's positions (for the shape overlay). */
        public final List<PitchPoint> hull;

        public TeamShape(TeamSide team, int playerCount, PitchPoint centroid, double length,
                         double width, double teamHeight, double meanDistanceToCentroid,
                         List<PitchPoint> hull) {
            this.team = team;
            this.playerCount = playerCount;
            this.centroid = centroid;
            this.length = length;
            this.width = width;
            this.teamHeight = teamHeight;
            this.meanDistanceToCentroid = meanDistanceToCentroid;
            this.hull = hull;
        }
    }

    /**
     * Team shape for {@code team} in {@code frame}.
     * {@code playerIds} limits the shape to the team's players (from the match
     * metadata); when null, every player in the frame is used.
     * Goalkeepers are included — the viewer can filter them out by passing
     * outfield ids only.
     */
    public static TeamShape teamShape(TrackingFrame frame, TeamSide team, TrackedMatch match) {
        return teamShape(frame, team, match, null);
    }

    public static TeamShape teamShape(TrackingFrame frame, TeamSide team, TrackedMatch match,
                                      Set<String> playerIds) {
        Set<String> ids = playerIds;
        if (ids == null) {
            if (match != null) {
                ids = new HashSet<>();
                for (TrackedPlayer p : match.players) {
                    if (p.team == team) ids.add(p.id);
                }
            } else {
                ids = frame.players.keySet();
            }
        }
        List<PitchPoint> points = new ArrayList<>();
        for (String id : ids) {
            TrackedObject obj = frame.players.get(id);
            if (obj == null) continue;
            points.add(obj.point);
        }
        if (points.isEmpty()) return null;
        double sumX = 0.0;
        double sumY = 0.0;
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (PitchPoint p : points) {
            sumX += p.x;
            sumY += p.y;
            if (p.x < minX) minX = p.x;
            if (p.x > maxX) maxX = p.x;
            if (p.y < minY) minY = p.y;
            if (p.y > maxY) maxY = p.y;
        }
        PitchPoint centroid = new PitchPoint(sumX / points.size(), sumY / points.size());
        double totalDist = 0.0;
        for (PitchPoint p : points) totalDist += p.distanceTo(centroid);
        return new TeamShape(team, points.size(), centroid, maxX - minX, maxY - minY,
                centroid.x, totalDist / points.size(), convexHull(points));
    }

    /** Monotone-chain convex hull (Andrew's algorithm). Returns hull points in order. */
    public static List<PitchPoint> convexHull(List<PitchPoint> points) {
        List<PitchPoint> sorted = new ArrayList<>(new java.util.LinkedHashSet<>(points));
        Collections.sort(sorted, new Comparator<PitchPoint>() {
            @Override
            public int compare(PitchPoint a, PitchPoint b) {
                int byX = Double.compare(a.x, b.x);
                return byX != 0 ? byX : Double.compare(a.y, b.y);
            }
        });
        if (sorted.size() <= 2) return sorted;
        List<PitchPoint> lower = new ArrayList<>();
        for (PitchPoint p : sorted) {
            while (lower.size() >= 2
                    && cross(lower.get(lower.size() - 2), lower.get(lower.size() - 1), p) <= 0.0) {
                lower.remove(lower.size() - 1);
            }
            lower.add(p);
        }
        List<PitchPoint> upper = new ArrayList<>();
        for (int i = sorted.size() - 1; i >= 0; i--) {
            PitchPoint p = sorted.get(i);
            while (upper.size() >= 2
                    && cross(upper.get(upper.size() - 2), upper.get(upper.size() - 1), p) <= 0.0) {
                upper.remove(upper.size() - 1);
            }
            upper.add(p);
        }
        // Last point of each chain is the first of the other — drop both.
        lower.remove(lower.size() - 1);
        upper.remove(upper.size() - 1);
        List<PitchPoint> hull = new ArrayList<>(lower);
        hull.addAll(upper);
        return hull;
    }

    private static double cross(PitchPoint o, PitchPoint a, PitchPoint b) {
        return (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x);
    }

    /** Speed of every player between two consecutive frames (m/s). */
    public static Map<String, Double> speeds(TrackingFrame previous, TrackingFrame current, double fps) {
        double dt = current.timeSeconds - previous.timeSeconds;
        if (dt <= 0) {
            if (fps > 0) dt = 1.0 / fps;
            else return new LinkedHashMap<>();
        }
        Map<String, Double> result = new LinkedHashMap<>();
        for (Map.Entry<String, TrackedObject> entry : current.players.entrySet()) {
            TrackedObject prev = previous.players.get(entry.getKey());
            if (prev == null) continue;
            result.put(entry.getKey(), entry.getValue().point.distanceTo(prev.point) / dt);
        }
        return result;
    }

    /** Distance covered by one player across a frame sequence (metres). */
    public static double distanceCovered(List<TrackingFrame> frames, String playerId) {
        double total = 0.0;
        for (int i = 1; i < frames.size(); i++) {
            TrackedObject prev = frames.get(i - 1).players.get(playerId);
            TrackedObject cur = frames.get(i).players.get(playerId);
            if (prev == null || cur == null) continue;
            total += cur.point.distanceTo(prev.point);
        }
        return total;
    }

    // ------------------------------------------------------------ pressing --

    /** One pressing snapshot: who is pressing the ball carrier, and how hard. */
    public static final class PressingSnapshot {
        public final long frameIndex;
        public final double timeSeconds;
        public final String ballCarrierId;
        public final PitchPoint ballPoint;
        /** Opponents within {@link #PRESS_RADIUS_M} of the ball carrier. */
        public final List<String> pressersClose;
        /** Opponents within {@link #PRESS_WIDE_RADIUS_M} of the ball carrier. */
        public final List<String> pressersWide;
        /** Nearest opponent distance to the ball carrier (metres). */
        public final Double nearestOpponentDistance;
        /** How fast the nearest opponent is closing (m/s, >0 = closing). */
        public final Double nearestOpponentClosingSpeed;
        /** True when the coaching press trigger fires (see constants). */
        public final boolean pressTriggered;
        /** 0..1 press intensity: share of the defending team's outfielders inside the wide radius. */
        public final double pressIntensity;

        public PressingSnapshot(long frameIndex, double timeSeconds, String ballCarrierId,
                                PitchPoint ballPoint, List<String> pressersClose,
                                List<String> pressersWide, Double nearestOpponentDistance,
                                Double nearestOpponentClosingSpeed, boolean pressTriggered,
                                double pressIntensity) {
            this.frameIndex = frameIndex;
            this.timeSeconds = timeSeconds;
            this.ballCarrierId = ballCarrierId;
            this.ballPoint = ballPoint;
            this.pressersClose = pressersClose;
            this.pressersWide = pressersWide;
            this.nearestOpponentDistance = nearestOpponentDistance;
            this.nearestOpponentClosingSpeed = nearestOpponentClosingSpeed;
            this.pressTriggered = pressTriggered;
            this.pressIntensity = pressIntensity;
        }
    }

    /**
     * Pressing snapshot for one frame pair.
     *
     * The ball carrier is the frame's {@link TrackingFrame#possessionPlayerId}
     * when the source gives it, else the player nearest the ball. The
     * defending team is the other side. Closing speed is the rate the
     * nearest opponent's distance to the carrier is shrinking.
     */
    public static PressingSnapshot pressingSnapshot(TrackingFrame previous, TrackingFrame current,
                                                    TrackedMatch match) {
        if (current.ball == null) return null;
        PitchPoint ballPoint = current.ball.point;
        String carrierId = current.possessionPlayerId;
        if (carrierId == null) carrierId = nearestPlayerId(current, ballPoint);
        if (carrierId == null) return null;
        TrackedObject carrierObj = current.players.get(carrierId);
        PitchPoint carrierPoint = carrierObj == null ? ballPoint : carrierObj.point;
        TrackedPlayer carrierMeta = match == null ? null : match.playerById(carrierId);
        TeamSide carrierTeam = carrierMeta != null ? carrierMeta.team : current.possessionTeam;
        if (carrierTeam == null) return null;
        TeamSide defendingTeam = carrierTeam == TeamSide.HOME ? TeamSide.AWAY : TeamSide.HOME;
        Set<String> defendingIds;
        if (match != null) {
            defendingIds = new HashSet<>();
            for (TrackedPlayer p : match.players) {
                if (p.team == defendingTeam) defendingIds.add(p.id);
            }
        } else {
            defendingIds = new HashSet<>();
            for (String id : current.players.keySet()) {
                if (!id.equals(carrierId)) defendingIds.add(id);
            }
        }

        List<String> close = new ArrayList<>();
        List<String> wide = new ArrayList<>();
        String nearestId = null;
        double nearestDist = Double.MAX_VALUE;
        int defendingCount = 0;
        for (String id : defendingIds) {
            TrackedObject obj = current.players.get(id);
            if (obj == null) continue;
            defendingCount++;
            double dist = obj.point.distanceTo(carrierPoint);
            if (dist < nearestDist) {
                nearestDist = dist;
                nearestId = id;
            }
            if (dist <= PRESS_RADIUS_M) close.add(id);
            if (dist <= PRESS_WIDE_RADIUS_M) wide.add(id);
        }
        Double closingSpeed = null;
        if (previous != null && nearestId != null) {
            TrackedObject prevCarrierObj = previous.players.get(carrierId);
            PitchPoint prevCarrier = prevCarrierObj == null
                    ? (previous.ball == null ? null : previous.ball.point)
                    : prevCarrierObj.point;
            TrackedObject prevDefenderObj = previous.players.get(nearestId);
            PitchPoint prevDefender = prevDefenderObj == null ? null : prevDefenderObj.point;
            if (prevCarrier != null && prevDefender != null) {
                double prevDist = prevDefender.distanceTo(prevCarrier);
                double dt = current.timeSeconds - previous.timeSeconds;
                if (dt > 0) closingSpeed = (prevDist - nearestDist) / dt;
            }
        }
        boolean triggered = (!close.isEmpty() && (closingSpeed == null ? 0.0 : closingSpeed) >= CLOSING_SPEED_MPS)
                || wide.size() >= PRESS_MIN_DEFENDERS;
        double intensity = defendingCount > 0 ? (double) wide.size() / defendingCount : 0.0;
        return new PressingSnapshot(
                current.frameIndex,
                current.timeSeconds,
                carrierId,
                ballPoint,
                close,
                wide,
                nearestDist == Double.MAX_VALUE ? null : nearestDist,
                closingSpeed,
                triggered,
                intensity);
    }

    private static String nearestPlayerId(TrackingFrame frame, PitchPoint point) {
        String bestId = null;
        double bestDist = Double.MAX_VALUE;
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            double dist = entry.getValue().point.distanceTo(point);
            if (dist < bestDist) {
                bestDist = dist;
                bestId = entry.getKey();
            }
        }
        return bestId;
    }

    // --------------------------------------------------------- off-ball runs --

    private static final class RunState {
        final int startIndex;
        final PitchPoint startPoint;
        PitchPoint lastPoint;
        double distance;
        double peakSpeed;

        RunState(int startIndex, PitchPoint startPoint, PitchPoint lastPoint,
                 double distance, double peakSpeed) {
            this.startIndex = startIndex;
            this.startPoint = startPoint;
            this.lastPoint = lastPoint;
            this.distance = distance;
            this.peakSpeed = peakSpeed;
        }
    }

    private static void finishRun(Map<String, RunState> active, List<OffBallRun> runs,
                                  List<TrackingFrame> frames, TrackedMatch match,
                                  String playerId, int endIndex) {
        RunState state = active.remove(playerId);
        if (state == null) return;
        TrackingFrame endFrame = frames.get(endIndex);
        double duration = endFrame.timeSeconds - frames.get(state.startIndex).timeSeconds;
        if (duration >= RUN_MIN_DURATION_S && state.distance >= RUN_MIN_DISTANCE_M) {
            TrackedPlayer player = match.playerById(playerId);
            AttackDirection attack = PitchMapping.attackDirection(
                    player == null ? TeamSide.HOME : player.team,
                    endFrame.period,
                    match.homeAttacksPeriod1);
            double dx = state.lastPoint.x - state.startPoint.x;
            double dy = state.lastPoint.y - state.startPoint.y;
            double runLength = Math.sqrt(dx * dx + dy * dy);
            double towardsGoal = attack == AttackDirection.PLUS_X ? dx : -dx;
            if (runLength > 0 && towardsGoal > 0) {
                runs.add(new OffBallRun(
                        "derived-" + playerId + "-" + frames.get(state.startIndex).frameIndex,
                        endFrame.period,
                        frames.get(state.startIndex).frameIndex,
                        endFrame.frameIndex,
                        frames.get(state.startIndex).timeSeconds,
                        endFrame.timeSeconds,
                        playerId,
                        player == null ? null : player.displayName,
                        player == null ? null : player.team,
                        "derived",
                        state.startPoint,
                        state.lastPoint,
                        state.peakSpeed));
            }
        }
    }

    /**
     * Derive off-ball runs from raw frames (for sources without a dynamic
     * events feed — Metrica and IDSSE).
     *
     * A run is a stretch where a player WITHOUT the ball sustains at least
     * {@link #HIGH_INTENSITY_SPEED_MPS} for at least {@link #RUN_MIN_DURATION_S} and
     * covers at least {@link #RUN_MIN_DISTANCE_M}, moving broadly towards the
     * goal the player's team is attacking (dot product of the run
     * direction with the attack direction > 0). The ball carrier is
     * excluded via the nearest-player-to-ball check per frame.
     */
    public static List<OffBallRun> deriveOffBallRuns(List<TrackingFrame> frames, TrackedMatch match) {
        if (frames.size() < 2) return new ArrayList<>();
        double fps = match.fps;
        List<OffBallRun> runs = new ArrayList<>();
        Map<String, RunState> active = new LinkedHashMap<>();
        for (int i = 1; i < frames.size(); i++) {
            TrackingFrame prev = frames.get(i - 1);
            TrackingFrame cur = frames.get(i);
            double dt = cur.timeSeconds - prev.timeSeconds;
            if (dt <= 0) continue;
            PitchPoint ballPoint = cur.ball == null ? null : cur.ball.point;
            String carrierId = ballPoint == null ? null : nearestPlayerId(cur, ballPoint);
            Map<String, Double> frameSpeeds = speeds(prev, cur, fps);
            Set<String> seen = new HashSet<>();
            for (Map.Entry<String, Double> entry : frameSpeeds.entrySet()) {
                String playerId = entry.getKey();
                double speed = entry.getValue();
                if (playerId.equals(carrierId)) {
                    finishRun(active, runs, frames, match, playerId, i - 1);
                    continue;
                }
                seen.add(playerId);
                TrackedObject curObj = cur.players.get(playerId);
                if (curObj == null) continue;
                PitchPoint point = curObj.point;
                RunState state = active.get(playerId);
                if (speed >= HIGH_INTENSITY_SPEED_MPS) {
                    if (state == null) {
                        TrackedObject prevObj = prev.players.get(playerId);
                        PitchPoint startPoint = prevObj == null ? point : prevObj.point;
                        active.put(playerId, new RunState(i - 1, startPoint, point, 0.0, speed));
                    } else {
                        state.distance += state.lastPoint.distanceTo(point);
                        state.lastPoint = point;
                        if (speed > state.peakSpeed) state.peakSpeed = speed;
                    }
                } else {
                    finishRun(active, runs, frames, match, playerId, i - 1);
                }
            }
            // Players who vanished from the frame end their run.
            List<String> gone = new ArrayList<>();
            for (String id : active.keySet()) {
                if (!seen.contains(id)) gone.add(id);
            }
            for (String id : gone) finishRun(active, runs, frames, match, id, i - 1);
        }
        for (String id : new ArrayList<>(active.keySet())) {
            finishRun(active, runs, frames, match, id, frames.size() - 1);
        }
        runs.sort(new Comparator<OffBallRun>() {
            @Override
            public int compare(OffBallRun a, OffBallRun b) {
                return Long.compare(a.frameStart, b.frameStart);
            }
        });
        return runs;
    }

    // -------------------------------------------------------- pitch control --

    /** Pitch-control grid: which team owns each cell, by nearest player. */
    public static final class PitchControlGrid {
        public final int cols;
        public final int rows;
        /** Owner per cell, row-major: HOME, AWAY or null (tie / no players). */
        public final List<List<TeamSide>> owners;
        public final double homeShare;
        public final double awayShare;

        public PitchControlGrid(int cols, int rows, List<List<TeamSide>> owners,
                                double homeShare, double awayShare) {
            this.cols = cols;
            this.rows = rows;
            this.owners = owners;
            this.homeShare = homeShare;
            this.awayShare = awayShare;
        }

        /** Owner of the cell containing {@code point} (null when out of bounds). */
        public TeamSide ownerAt(PitchPoint point) {
            Pitch pitch = Pitch.STANDARD;
            int col = (int) ((point.x + pitch.halfLength()) / pitch.lengthMeters * cols);
            int row = (int) ((point.y + pitch.halfWidth()) / pitch.widthMeters * rows);
            if (col < 0 || col >= cols || row < 0 || row >= rows) return null;
            return owners.get(row).get(col);
        }
    }

    /**
     * Pitch control by nearest player (a simple Voronoi-style field).
     *
     * Each cell centre is owned by the team of the nearest player to it.
     * This is the honest, cheap version: it ignores velocity and reaction
     * time, so it slightly favours the defending team in transition — the
     * tracking lane NOTES.md records that limit. Ties (within 1 cm) are unowned.
     * Grid resolution is capped so the overlay stays drawable.
     */
    public static PitchControlGrid pitchControl(TrackingFrame frame, TrackedMatch match) {
        return pitchControl(frame, match, 21, 14);
    }

    public static PitchControlGrid pitchControl(TrackingFrame frame, TrackedMatch match,
                                                int cols, int rows) {
        int safeCols = Math.max(1, Math.min(52, cols));
        int safeRows = Math.max(1, Math.min(34, rows));
        Pitch pitch = Pitch.STANDARD;
        List<PitchPoint> homePoints = new ArrayList<>();
        List<PitchPoint> awayPoints = new ArrayList<>();
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            TeamSide team = match == null ? null : (match.playerById(entry.getKey()) == null
                    ? null : match.playerById(entry.getKey()).team);
            if (team == TeamSide.HOME) homePoints.add(entry.getValue().point);
            else if (team == TeamSide.AWAY) awayPoints.add(entry.getValue().point);
            // No metadata: split the frame's players by x is
            // meaningless, so leave them unassigned.
        }
        List<List<TeamSide>> owners = new ArrayList<>();
        int homeCells = 0;
        int awayCells = 0;
        for (int row = 0; row < safeRows; row++) {
            List<TeamSide> rowOwners = new ArrayList<>();
            double cy = -pitch.halfWidth() + (row + 0.5) * pitch.widthMeters / safeRows;
            for (int col = 0; col < safeCols; col++) {
                double cx = -pitch.halfLength() + (col + 0.5) * pitch.lengthMeters / safeCols;
                PitchPoint cell = new PitchPoint(cx, cy);
                double homeDist = minDistance(homePoints, cell);
                double awayDist = minDistance(awayPoints, cell);
                TeamSide owner;
                if (homeDist == Double.MAX_VALUE && awayDist == Double.MAX_VALUE) {
                    owner = null;
                } else if (homeDist + 0.01 < awayDist) {
                    owner = TeamSide.HOME;
                    homeCells++;
                } else if (awayDist + 0.01 < homeDist) {
                    owner = TeamSide.AWAY;
                    awayCells++;
                } else {
                    owner = null;
                }
                rowOwners.add(owner);
            }
            owners.add(rowOwners);
        }
        int total = safeCols * safeRows;
        return new PitchControlGrid(
                safeCols,
                safeRows,
                owners,
                (double) homeCells / total,
                (double) awayCells / total);
    }

    private static double minDistance(List<PitchPoint> points, PitchPoint cell) {
        double best = Double.MAX_VALUE;
        for (PitchPoint p : points) {
            double d = p.distanceTo(cell);
            if (d < best) best = d;
        }
        return best;
    }

    // ------------------------------ possession, passes, heatmaps and trails --
    //
    // Ported from pitch-replay's stats.py (MIT). Same definitions, same three
    // honesty rules as the rest of the lane:
    //   * an extrapolated position (isDetected=false) is drawn, never counted;
    //   * an unusable stretch (shot, mapping) contributes nothing, so a reading
    //     never spans it;
    //   * a shape needs three non-collinear points before it is drawn.

    /**
     * Nearest-player possession radius in metres (pitch-replay's default).
     * Inside it the nearest observed player owns the ball; outside it nothing
     * does, so a loose ball is never handed to a team.
     */
    public static final double POSSESSION_RADIUS_M = 2.5;
    /** Heatmap cell edge in metres; 3 m is pitch-replay's default grid. */
    public static final double HEATMAP_CELL_M = 3.0;
    /** Trail length in seconds, as the pitch-replay viewer draws them. */
    public static final double TRAIL_SECONDS = 3.0;
    /** A shape polygon needs this many non-collinear points to be drawn. */
    public static final int MIN_SHAPE_POINTS = 3;

    private static final double DEFAULT_FPS = 25.0;
    private static final double OWNER_TIE_EPSILON_M = 1e-9;

    /** Keeps these lenses off frames the producer marked unusable. */
    public interface FrameUse {
        boolean usable(long frameIndex);
    }

    private static final FrameUse ALL_FRAMES = frameIndex -> true;

    /** For parser-produced frames, which carry no usability segments. */
    public static FrameUse allFrames() {
        return ALL_FRAMES;
    }

    /** The promise behind every number below, for the screen that shows it. */
    public static String statisticsNote() {
        return "Computed from observed positions in usable frames only: an "
                + "extrapolated position is drawn but never owns the ball, and an "
                + "unusable stretch (shot, mapping) adds nothing.";
    }

    /**
     * Convex hull for drawing, or an empty list when the points cannot make a
     * shape — fewer than three, or all collinear, which {@link #convexHull}
     * reduces to a line. Never returns a degenerate polygon.
     */
    public static List<PitchPoint> drawableHull(List<PitchPoint> points) {
        List<PitchPoint> hull = convexHull(points);
        return hull.size() >= MIN_SHAPE_POINTS
                ? hull : Collections.<PitchPoint>emptyList();
    }

    /** Possession in one usable frame. */
    public static final class PossessionFrame {
        public final long frameIndex; public final int period;
        /** Owner's track id, or null when no observed player is within range. */
        public final String playerId;
        /** Owner's side, or null when nobody owns the ball. */
        public final TeamSide team;
        /** False when the ball itself was not observed (an extrapolated ball). */
        public final boolean ballObserved;

        PossessionFrame(long frameIndex, int period, String playerId, TeamSide team, boolean ballObserved) {
            this.frameIndex = frameIndex; this.period = period;
            this.playerId = playerId; this.team = team; this.ballObserved = ballObserved;
        }

        public boolean owned() { return playerId != null; }
    }

    /** A change of owner between two consecutive usable frames. */
    public static final class PassEvent {
        public final long frameIndex; public final int period;
        /** The team that played it (the team of {@link #fromPlayerId}). */
        public final TeamSide team;
        public final String fromPlayerId;
        public final String toPlayerId;
        /** True when the ball changed team: a turnover, not a completed pass. */
        public final boolean turnover;

        PassEvent(long frameIndex, int period, TeamSide team, String fromPlayerId, String toPlayerId,
                  boolean turnover) {
            this.frameIndex = frameIndex; this.period = period; this.team = team;
            this.fromPlayerId = fromPlayerId; this.toPlayerId = toPlayerId; this.turnover = turnover;
        }
    }

    /** Possession share, passes and turnovers over a clip or a frame list. */
    public static final class PossessionSummary {
        /** One entry per usable frame, in order. */
        public final List<PossessionFrame> frames;
        /** Same-team owner changes (completed passes). */
        public final List<PassEvent> passes;
        /** Owner changes to the other team. */
        public final List<PassEvent> turnovers;
        public final int homeFrames;
        public final int awayFrames;
        public final int unownedFrames;
        /** Frames excluded by the {@link FrameUse} filter. */
        public final int skippedFrames;
        /** Share of owned frames; 0.0 when nothing was owned. */
        public final double homeShare;
        public final double awayShare;

        PossessionSummary(List<PossessionFrame> frames, List<PassEvent> passes,
                          List<PassEvent> turnovers, int homeFrames, int awayFrames,
                          int unownedFrames, int skippedFrames) {
            this.frames = frames;
            this.passes = passes;
            this.turnovers = turnovers;
            this.homeFrames = homeFrames;
            this.awayFrames = awayFrames;
            this.unownedFrames = unownedFrames;
            this.skippedFrames = skippedFrames;
            int owned = homeFrames + awayFrames;
            this.homeShare = owned == 0 ? 0.0 : (double) homeFrames / owned;
            this.awayShare = owned == 0 ? 0.0 : (double) awayFrames / owned;
        }

        public int passCount(TeamSide team) {
            int count = 0;
            for (PassEvent pass : passes) {
                if (pass.team == team) count++;
            }
            return count;
        }

        public int turnoverCount(TeamSide lostBy) {
            int count = 0;
            for (PassEvent event : turnovers) {
                if (event.team == lostBy) count++;
            }
            return count;
        }
    }

    public static PossessionSummary possession(List<TrackingFrame> frames, TrackedMatch match) {
        return possession(frames, match, ALL_FRAMES);
    }

    /**
     * Nearest-observed-player possession per usable frame, then owner changes.
     *
     * <p>A pass needs three things and counts without them none: both owners
     * observed within {@link #POSSESSION_RADIUS_M}, the two frames consecutive
     * (frameIndex + 1), and both frames inside usable segments. A reading never
     * bridges a gap, an unusable stretch or an extrapolated ball.
     */
    public static PossessionSummary possession(List<TrackingFrame> frames, TrackedMatch match,
                                               FrameUse use) {
        FrameUse filter = use == null ? ALL_FRAMES : use;
        List<PossessionFrame> readings = new ArrayList<>();
        List<PassEvent> passes = new ArrayList<>();
        List<PassEvent> turnovers = new ArrayList<>();
        int homeFrames = 0;
        int awayFrames = 0;
        int unownedFrames = 0;
        int skippedFrames = 0;
        PossessionFrame previous = null;
        for (TrackingFrame frame : frames == null ? Collections.<TrackingFrame>emptyList() : frames) {
            if (!filter.usable(frame.frameIndex)) {
                skippedFrames++;
                continue;
            }
            PossessionFrame reading = ownerIn(frame, match);
            readings.add(reading);
            if (reading.team == TeamSide.HOME) {
                homeFrames++;
            } else if (reading.team == TeamSide.AWAY) {
                awayFrames++;
            } else {
                unownedFrames++;
            }
            if (previous != null && reading.owned() && previous.owned()
                    && reading.period == previous.period && reading.frameIndex == previous.frameIndex + 1
                    && !reading.playerId.equals(previous.playerId)) {
                boolean turnover = reading.team != previous.team;
                PassEvent event = new PassEvent(reading.frameIndex, reading.period, previous.team,
                        previous.playerId, reading.playerId, turnover);
                if (turnover) {
                    turnovers.add(event);
                } else {
                    passes.add(event);
                }
            }
            previous = reading;
        }
        return new PossessionSummary(readings, passes, turnovers, homeFrames, awayFrames,
                unownedFrames, skippedFrames);
    }

    /**
     * Owner of the ball in one frame: the nearest observed, team-known player
     * inside {@link #POSSESSION_RADIUS_M}. Two players equally close own
     * nothing — a tie is decided by no one, not by map order.
     */
    public static PossessionFrame ownerIn(TrackingFrame frame, TrackedMatch match) {
        if (frame == null || frame.ball == null || frame.ball.point == null
                || !Double.isFinite(frame.ball.point.x) || !Double.isFinite(frame.ball.point.y)) {
            return new PossessionFrame(frame == null ? 0 : frame.frameIndex,
                    frame == null ? 1 : frame.period, null, null, false);
        }
        boolean ballObserved = frame.ball.isDetected;
        String bestId = null;
        TeamSide bestTeam = null;
        double bestDistance = Double.MAX_VALUE;
        boolean tie = false;
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            TrackedObject object = entry.getValue();
            if (object == null || object.point == null || !object.isDetected
                    || !Double.isFinite(object.point.x) || !Double.isFinite(object.point.y)) continue;
            TeamSide side = sideOf(match, entry.getKey());
            if (side == null) continue;
            double distance = object.point.distanceTo(frame.ball.point);
            if (distance > POSSESSION_RADIUS_M) continue;
            if (bestId == null || distance < bestDistance - OWNER_TIE_EPSILON_M) {
                bestId = entry.getKey();
                bestTeam = side;
                bestDistance = distance;
                tie = false;
            } else if (Math.abs(distance - bestDistance) <= OWNER_TIE_EPSILON_M
                    && !entry.getKey().equals(bestId)) {
                tie = true;
            }
        }
        if (!ballObserved || tie) {
            return new PossessionFrame(frame.frameIndex, frame.period, null, null, ballObserved);
        }
        return new PossessionFrame(frame.frameIndex, frame.period, bestId, bestTeam, true);
    }

    // ------------------------------------------------------ keeper positioning --

    /**
     * How far off the ball–goal-centre line the keeper may sit and still count as
     * "on the line". A covering position is a geometry claim, so the tolerance is
     * generous; the exact offset is in the snapshot for coaching use.
     */
    public static final double KEEPER_LINE_TOLERANCE_M = 2.0;

    /** Keeper position relative to the own goal in one frame. */
    public static final class KeeperSnapshot {
        public final long frameIndex;
        public final int period;
        /** Track id of the team's keeper, or null when the team has no known keeper. */
        public final String keeperId;
        public final TeamSide team;
        /** True when the keeper's position was observed, not extrapolated. */
        public final boolean keeperObserved;
        /** True when the ball was observed, not extrapolated. */
        public final boolean ballObserved;
        /** Depth from the own goal line along the attack axis, in metres. */
        public final double depthM;
        /** Distance from the keeper to the own goal centre, in metres. */
        public final double goalDistanceM;
        /** Distance from the keeper to the ball, in metres. */
        public final double ballDistanceM;
        /** Perpendicular distance from the keeper to the ball→goal-centre line, in metres. */
        public final double offLineM;
        /** True when the keeper sits within {@link #KEEPER_LINE_TOLERANCE_M} of the line. */
        public final boolean covering;

        KeeperSnapshot(long frameIndex, int period, String keeperId, TeamSide team,
                       boolean keeperObserved, boolean ballObserved, double depthM,
                       double goalDistanceM, double ballDistanceM, double offLineM,
                       boolean covering) {
            this.frameIndex = frameIndex;
            this.period = period;
            this.keeperId = keeperId;
            this.team = team;
            this.keeperObserved = keeperObserved;
            this.ballObserved = ballObserved;
            this.depthM = depthM;
            this.goalDistanceM = goalDistanceM;
            this.ballDistanceM = ballDistanceM;
            this.offLineM = offLineM;
            this.covering = covering;
        }
    }

    /**
     * Keeper positioning per frame for both teams.
     *
     * <p>The keeper is identified from the provider's position vocabulary ("GK",
     * "TW" and provider variants — a case-insensitive match). Geometry is computed
     * in the team's attacking frame, where the own goal centre sits at
     * {@code (-length/2, 0)}: depth is how far up the pitch the keeper stands from
     * the own goal line. The covering line is the line from the ball to the own
     * goal centre; {@link #offLineM} is the keeper's perpendicular distance from
     * it. Extrapolated positions are included but flagged, so a viewer can drop
     * them the same way it drops extrapolated players elsewhere.
     */
    public static List<KeeperSnapshot> keeperPositions(List<TrackingFrame> frames,
                                                       TrackedMatch match) {
        List<KeeperSnapshot> snapshots = new ArrayList<>();
        if (frames == null) return snapshots;
        String homeKeeperId = keeperIdOf(match, TeamSide.HOME);
        String awayKeeperId = keeperIdOf(match, TeamSide.AWAY);
        double halfLength = match.pitch.halfLength();
        for (TrackingFrame frame : frames) {
            snapshotKeeper(snapshots, frame, match, TeamSide.HOME, homeKeeperId, halfLength);
            snapshotKeeper(snapshots, frame, match, TeamSide.AWAY, awayKeeperId, halfLength);
        }
        return snapshots;
    }

    private static void snapshotKeeper(List<KeeperSnapshot> snapshots, TrackingFrame frame,
                                       TrackedMatch match, TeamSide team, String keeperId,
                                       double halfLength) {
        if (keeperId == null) return;
        TrackedObject keeper = frame.players.get(keeperId);
        if (keeper == null) return;
        PitchPoint keeperPoint = PitchMapping.toAttackingFrame(keeper.point, team,
                frame.period, match.homeAttacksPeriod1);
        PitchPoint goalCentre = new PitchPoint(-halfLength, 0.0);
        double depth = keeperPoint.x - goalCentre.x;
        double goalDistance = keeperPoint.distanceTo(goalCentre);
        Double ballDistance = null;
        Double offLine = null;
        boolean covering = false;
        boolean ballObserved = false;
        if (frame.ball != null) {
            ballObserved = frame.ball.isDetected;
            PitchPoint ballPoint = PitchMapping.toAttackingFrame(frame.ball.point, team,
                    frame.period, match.homeAttacksPeriod1);
            ballDistance = ballPoint.distanceTo(keeperPoint);
            offLine = pointToLineDistance(keeperPoint, ballPoint, goalCentre);
            covering = offLine <= KEEPER_LINE_TOLERANCE_M;
        }
        snapshots.add(new KeeperSnapshot(frame.frameIndex, frame.period, keeperId, team,
                keeper.isDetected, ballObserved, depth, goalDistance,
                ballDistance == null ? Double.NaN : ballDistance,
                offLine == null ? Double.NaN : offLine, covering));
    }

    /** Perpendicular distance from {@code p} to the infinite line through a and b. */
    private static double pointToLineDistance(PitchPoint p, PitchPoint a, PitchPoint b) {
        double abx = b.x - a.x;
        double aby = b.y - a.y;
        double length = Math.sqrt(abx * abx + aby * aby);
        if (length == 0.0) return p.distanceTo(a);
        return Math.abs(abx * (a.y - p.y) - aby * (a.x - p.x)) / length;
    }

    private static String keeperIdOf(TrackedMatch match, TeamSide team) {
        for (TrackedPlayer player : match.players) {
            if (player.team != team) continue;
            String position = player.position;
            if (position != null && (position.equalsIgnoreCase("GK")
                    || position.equalsIgnoreCase("TW")
                    || position.equalsIgnoreCase("GKP"))) {
                return player.id;
            }
        }
        return null;
    }

    // ------------------------------------------------------- line-breaking passes --

    /**
     * Half-width of the corridor around the pass line in which an opponent counts as
     * standing on the line being broken. Widens with the corridor, not with the pass.
     */
    public static final double LINE_BREAK_CORRIDOR_M = 3.0;

    /** A completed pass and how many opposing lines it broke. */
    public static final class LineBreak {
        public final PassEvent pass;
        /** Opponents whose x (in the passer's attacking frame) sits between passer and receiver. */
        public final int linesBroken;
        /** Forward progress of the pass along the attack axis, in metres. */
        public final double forwardM;
        /** True when {@link #linesBroken} > 0. */
        public final boolean lineBreaking;

        LineBreak(PassEvent pass, int linesBroken, double forwardM) {
            this.pass = pass;
            this.linesBroken = linesBroken;
            this.forwardM = forwardM;
            this.lineBreaking = linesBroken > 0;
        }
    }

    /**
     * Classifies every completed pass in a possession summary as line-breaking or not.
     *
     * <p>A pass breaks a line when at least one opponent stands in the corridor of
     * half-width {@link #LINE_BREAK_CORRIDOR_M} around the pass line, with the
     * opponent's x (in the passer's attacking frame) strictly between the passer's
     * and the receiver's. The passer is read from the frame before the owner change
     * and the receiver from the change frame, so a pass needs both players observed
     * to classify; passes missing either stay unclassified and are not returned.
     * Extrapolated opponent positions still count as lines — flagged nowhere because
     * the honest framing is in the pass, not the defender.
     */
    public static List<LineBreak> lineBreaks(List<TrackingFrame> frames, TrackedMatch match,
                                             PossessionSummary summary) {
        List<LineBreak> breaks = new ArrayList<>();
        if (frames == null || summary == null) return breaks;
        Map<Long, TrackingFrame> byIndex = new HashMap<>();
        for (TrackingFrame frame : frames) byIndex.put(frame.frameIndex, frame);
        double halfWidth = match.pitch.halfWidth();
        for (PassEvent pass : summary.passes) {
            TrackingFrame fromFrame = byIndex.get(pass.frameIndex - 1);
            TrackingFrame toFrame = byIndex.get(pass.frameIndex);
            if (fromFrame == null || toFrame == null) continue;
            TrackedObject from = fromFrame.players.get(pass.fromPlayerId);
            TrackedObject to = toFrame.players.get(pass.toPlayerId);
            if (from == null || to == null) continue;
            PitchPoint a = PitchMapping.toAttackingFrame(from.point, pass.team,
                    fromFrame.period, match.homeAttacksPeriod1);
            PitchPoint b = PitchMapping.toAttackingFrame(to.point, pass.team,
                    toFrame.period, match.homeAttacksPeriod1);
            double minX = Math.min(a.x, b.x);
            double maxX = Math.max(a.x, b.x);
            int lines = 0;
            for (Map.Entry<String, TrackedObject> entry : toFrame.players.entrySet()) {
                TrackedObject opponent = entry.getValue();
                if (!opponent.isDetected) continue;
                if (sideOf(match, entry.getKey()) == pass.team) continue;
                PitchPoint p = PitchMapping.toAttackingFrame(opponent.point, pass.team,
                        toFrame.period, match.homeAttacksPeriod1);
                if (p.x <= minX || p.x >= maxX) continue;
                if (pointToLineDistance(p, a, b) <= LINE_BREAK_CORRIDOR_M) lines++;
            }
            breaks.add(new LineBreak(pass, lines, b.x - a.x));
        }
        return breaks;
    }

    /** Line-breaking passes for one team. */
    public static int lineBreakCount(List<LineBreak> breaks, TeamSide team) {
        int count = 0;
        for (LineBreak br : breaks) {
            if (br.lineBreaking && br.pass.team == team) count++;
        }
        return count;
    }

    /** Per-team position density on a fixed grid. */
    public static final class Heatmap {
        public final double cellM;
        public final int cols;
        public final int rows;
        /** Row-major counts, one array per team (index = row * cols + col). */
        public final int[] home;
        public final int[] away;
        public final int[] ball;
        public final int homeSamples;
        public final int awaySamples;
        public final int ballSamples;
        /** Samples whose position was outside the 105x68 pitch (dropped, counted). */
        public final int offPitchSamples;

        Heatmap(double cellM, int cols, int rows, int[] home, int[] away, int[] ball,
                int homeSamples, int awaySamples, int ballSamples, int offPitchSamples) {
            this.cellM = cellM;
            this.cols = cols;
            this.rows = rows;
            this.home = home;
            this.away = away;
            this.ball = ball;
            this.homeSamples = homeSamples;
            this.awaySamples = awaySamples;
            this.ballSamples = ballSamples;
            this.offPitchSamples = offPitchSamples;
        }

        int[] cellsFor(TeamSide team) {
            return team == TeamSide.HOME ? home : away;
        }

        public int count(TeamSide team, int col, int row) {
            int[] cells = cellsFor(team);
            if (col < 0 || col >= cols || row < 0 || row >= rows) return 0;
            return cells[row * cols + col];
        }

        public int samples(TeamSide team) {
            return team == TeamSide.HOME ? homeSamples : awaySamples;
        }

        /** Cell index (row * cols + col) with the most samples, or -1 when empty. */
        public int peakIndex(TeamSide team) {
            int[] cells = cellsFor(team);
            int best = -1;
            for (int i = 0; i < cells.length; i++) {
                if (cells[i] > 0 && (best < 0 || cells[i] > cells[best])) best = i;
            }
            return best;
        }

        /** Share of the team's samples in its busiest cell (0.0 when empty). */
        public double peakShare(TeamSide team) {
            int peak = peakIndex(team);
            int total = samples(team);
            return peak < 0 || total == 0 ? 0.0 : (double) cellsFor(team)[peak] / total;
        }
    }

    public static Heatmap heatmap(List<TrackingFrame> frames, TrackedMatch match) {
        return heatmap(frames, match, HEATMAP_CELL_M, ALL_FRAMES);
    }

    public static Heatmap heatmap(List<TrackingFrame> frames, TrackedMatch match, FrameUse use) {
        return heatmap(frames, match, HEATMAP_CELL_M, use);
    }

    /**
     * Position density per team and for the ball, over observed positions in
     * usable frames. Off-pitch positions are counted, not clipped into an edge
     * cell, so a bad calibration cannot inflate the corners.
     */
    public static Heatmap heatmap(List<TrackingFrame> frames, TrackedMatch match,
                                  double cellM, FrameUse use) {
        if (!(cellM > 0) || !Double.isFinite(cellM)) {
            throw new IllegalArgumentException("cell size must be a positive number of metres");
        }
        FrameUse filter = use == null ? ALL_FRAMES : use;
        Pitch pitch = Pitch.STANDARD;
        int cols = (int) Math.ceil(pitch.lengthMeters / cellM);
        int rows = (int) Math.ceil(pitch.widthMeters / cellM);
        if ((long) cols * rows > 1000000L) {
            throw new IllegalArgumentException(
                    "cell size too small: grid would exceed 1000000 cells");
        }
        int[] home = new int[cols * rows];
        int[] away = new int[cols * rows];
        int[] ball = new int[cols * rows];
        int homeSamples = 0;
        int awaySamples = 0;
        int ballSamples = 0;
        int offPitch = 0;
        for (TrackingFrame frame : frames == null ? Collections.<TrackingFrame>emptyList() : frames) {
            if (!filter.usable(frame.frameIndex)) continue;
            for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
                TrackedObject object = entry.getValue();
                if (object == null || !object.isDetected) continue;
                TeamSide side = sideOf(match, entry.getKey());
                if (side == null) continue;
                int index = cellIndex(object.point, cellM, cols, rows);
                if (index < 0) {
                    offPitch++;
                    continue;
                }
                if (side == TeamSide.HOME) {
                    home[index]++;
                    homeSamples++;
                } else {
                    away[index]++;
                    awaySamples++;
                }
            }
            if (frame.ball != null && frame.ball.isDetected) {
                int index = cellIndex(frame.ball.point, cellM, cols, rows);
                if (index < 0) {
                    offPitch++;
                } else {
                    ball[index]++;
                    ballSamples++;
                }
            }
        }
        return new Heatmap(cellM, cols, rows, home, away, ball,
                homeSamples, awaySamples, ballSamples, offPitch);
    }

    private static int cellIndex(PitchPoint point, double cellM, int cols, int rows) {
        if (point == null || !Double.isFinite(point.x) || !Double.isFinite(point.y)) {
            return -1;
        }
        Pitch pitch = Pitch.STANDARD;
        int col = (int) Math.floor((point.x + pitch.halfLength()) / cellM);
        int row = (int) Math.floor((point.y + pitch.halfWidth()) / cellM);
        if (col < 0 || col >= cols || row < 0 || row >= rows) return -1;
        return row * cols + col;
    }

    /** Recent observed positions for one player, oldest first. */
    public static final class Trail {
        public final String playerId;
        public final TeamSide team;
        public final List<PitchPoint> points;

        Trail(String playerId, TeamSide team, List<PitchPoint> points) {
            this.playerId = playerId;
            this.team = team;
            this.points = Collections.unmodifiableList(points);
        }
    }

    public static List<Trail> trails(List<TrackingFrame> frames, TrackedMatch match,
                                     long frameIndex) {
        return trails(frames, match, frameIndex, TRAIL_SECONDS, ALL_FRAMES);
    }

    /**
     * Trails for the last {@code seconds} up to {@code frameIndex}: observed
     * positions only, in usable frames only, so a trail never jumps across a
     * shot or mapping gap — it simply stops.
     */
    public static List<Trail> trails(List<TrackingFrame> frames, TrackedMatch match,
                                     long frameIndex, double seconds, FrameUse use) {
        if (!(seconds > 0) || !Double.isFinite(seconds)) {
            throw new IllegalArgumentException("trail length must be a positive number of seconds");
        }
        FrameUse filter = use == null ? ALL_FRAMES : use;
        List<TrackingFrame> list = frames == null ? Collections.<TrackingFrame>emptyList() : frames;
        long window = Math.max(1L, Math.round(seconds * estimateFps(list)));
        Map<String, List<PitchPoint>> points = new LinkedHashMap<>();
        Map<String, TeamSide> teams = new LinkedHashMap<>();
        for (TrackingFrame frame : list) {
            if (frame.frameIndex > frameIndex) break;
            if (frame.frameIndex < frameIndex - window) continue;
            if (!filter.usable(frame.frameIndex)) continue;
            for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
                TrackedObject object = entry.getValue();
                if (object == null || !object.isDetected) continue;
                TeamSide side = sideOf(match, entry.getKey());
                if (side == null) continue;
                points.computeIfAbsent(entry.getKey(), key -> new ArrayList<>())
                        .add(object.point);
                teams.put(entry.getKey(), side);
            }
        }
        List<Trail> trails = new ArrayList<>();
        for (Map.Entry<String, List<PitchPoint>> entry : points.entrySet()) {
            trails.add(new Trail(entry.getKey(), teams.get(entry.getKey()), entry.getValue()));
        }
        trails.sort(new Comparator<Trail>() {
            @Override
            public int compare(Trail a, Trail b) {
                return a.playerId.compareTo(b.playerId);
            }
        });
        return trails;
    }

    /**
     * Frames per second from the frames themselves (first pair with a positive
     * time step), falling back to 25 when a clip has a single frame.
     */
    public static double estimateFps(List<TrackingFrame> frames) {
        long previousIndex = Long.MIN_VALUE;
        double previousTime = 0;
        for (TrackingFrame frame : frames == null ? Collections.<TrackingFrame>emptyList() : frames) {
            if (frame.frameIndex == previousIndex) continue;
            if (previousIndex != Long.MIN_VALUE) {
                long deltaFrames = frame.frameIndex - previousIndex;
                double deltaSeconds = frame.timeSeconds - previousTime;
                if (deltaFrames > 0 && Double.isFinite(deltaSeconds)
                        && deltaSeconds > 0) {
                    double fps = deltaFrames / deltaSeconds;
                    if (Double.isFinite(fps) && fps > 0) return fps;
                }
            }
            previousIndex = frame.frameIndex;
            previousTime = frame.timeSeconds;
        }
        return DEFAULT_FPS;
    }

    /** Team of a track id from the match metadata; null when unknown. */
    private static TeamSide sideOf(TrackedMatch match, String playerId) {
        if (match == null || playerId == null) return null;
        TrackedPlayer player = match.playerById(playerId);
        return player == null ? null : player.team;
    }
}
