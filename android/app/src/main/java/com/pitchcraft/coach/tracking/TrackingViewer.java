package com.pitchcraft.coach.tracking;

import com.pitchcraft.coach.MatchDataSources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Tracking-data viewer: UI-agnostic render model.
 *
 * {@link #buildViewerFrame} emits drawable primitives that the Compose
 * screen draws (the integration lane owns the actual Composables).
 * All coordinates are canonical metres; the screen maps them to pixels.
 *
 * This class also carries the bridge to the framework hook:
 * {@link Hook} implements {@link MatchDataSources.TrackingViewer} so the
 * picker can ask whether this viewer draws a given
 * {@link MatchDataSources.TrackingData} summary. The framework's
 * {@code TrackingData} is the registry-facing summary (source, fps,
 * snapshot label); {@link TrackedMatch} is the parsed data the viewer
 * actually draws.
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
public final class TrackingViewer {

    private TrackingViewer() {
    }

    /** One player dot on the pitch. Coordinates are canonical metres. */
    public static final class RenderPlayer {
        public final String playerId;
        public final double x;
        public final double y;
        public final TeamSide team;
        public final Integer shirtNumber;
        public final String displayName;
        public final boolean isBallCarrier;
        public final boolean isPressing;
        /** Speed in m/s (from the previous frame), for the speed ring/label. */
        public final Double speedMps;
        /** False when the provider extrapolated this position. */
        public final boolean isDetected;

        public RenderPlayer(String playerId, double x, double y, TeamSide team,
                            Integer shirtNumber, String displayName, boolean isBallCarrier,
                            boolean isPressing, Double speedMps, boolean isDetected) {
            this.playerId = playerId;
            this.x = x;
            this.y = y;
            this.team = team;
            this.shirtNumber = shirtNumber;
            this.displayName = displayName;
            this.isBallCarrier = isBallCarrier;
            this.isPressing = isPressing;
            this.speedMps = speedMps;
            this.isDetected = isDetected;
        }
    }

    /** The ball dot (with height when the source gives z — SkillCorner only). */
    public static final class RenderBall {
        public final double x;
        public final double y;
        public final Double z;

        public RenderBall(double x, double y, Double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    /** A directed arrow on the pitch (off-ball run, pass). */
    public static final class RenderArrow {
        public final double fromX;
        public final double fromY;
        public final double toX;
        public final double toY;
        public final TeamSide team;
        public final String label;

        public RenderArrow(double fromX, double fromY, double toX, double toY,
                           TeamSide team, String label) {
            this.fromX = fromX;
            this.fromY = fromY;
            this.toX = toX;
            this.toY = toY;
            this.team = team;
            this.label = label;
        }
    }

    /** One pitch-control cell (downsampled grid for drawing). */
    public static final class RenderCell {
        public final int col;
        public final int row;
        public final TeamSide owner;

        public RenderCell(int col, int row, TeamSide owner) {
            this.col = col;
            this.row = row;
            this.owner = owner;
        }
    }

    /** A team-shape hull polygon. */
    public static final class RenderHull {
        public final TeamSide team;
        public final List<PitchPoint> points;

        public RenderHull(TeamSide team, List<PitchPoint> points) {
            this.team = team;
            this.points = points;
        }
    }

    /**
     * Everything the Compose screen needs to draw one viewer frame.
     * All coordinates are canonical metres; the screen maps them to pixels.
     */
    public static final class ViewerFrame {
        public final long frameIndex;
        public final double timeSeconds;
        public final int period;
        public final String clockLabel;
        public final List<RenderPlayer> players;
        public final RenderBall ball;
        public final List<RenderHull> hulls;
        public final List<String> pressingPlayerIds;
        public final boolean pressTriggered;
        public final List<RenderArrow> runArrows;
        public final List<RenderCell> pitchControlCells;
        public final double pitchControlHomeShare;
        public final double pitchControlAwayShare;
        public final String phaseLabel;
        public final TeamSide possessionTeam;
        /** Provenance label for this frame's data (Lane D). */
        public final String provenanceLabel;

        public ViewerFrame(long frameIndex, double timeSeconds, int period, String clockLabel,
                           List<RenderPlayer> players, RenderBall ball, List<RenderHull> hulls,
                           List<String> pressingPlayerIds, boolean pressTriggered,
                           List<RenderArrow> runArrows, List<RenderCell> pitchControlCells,
                           double pitchControlHomeShare, double pitchControlAwayShare,
                           String phaseLabel, TeamSide possessionTeam,
                           String provenanceLabel) {
            this.frameIndex = frameIndex;
            this.timeSeconds = timeSeconds;
            this.period = period;
            this.clockLabel = clockLabel;
            this.players = players;
            this.ball = ball;
            this.hulls = hulls;
            this.pressingPlayerIds = pressingPlayerIds;
            this.pressTriggered = pressTriggered;
            this.runArrows = runArrows;
            this.pitchControlCells = pitchControlCells;
            this.pitchControlHomeShare = pitchControlHomeShare;
            this.pitchControlAwayShare = pitchControlAwayShare;
            this.phaseLabel = phaseLabel;
            this.possessionTeam = possessionTeam;
            this.provenanceLabel = provenanceLabel;
        }
    }

    /**
     * Build the render model for the viewer's current frame.
     *
     * {@code previousFrame} is used for per-player speeds and the pressing
     * closing-speed; pass null for the first frame of a window.
     */
    public static ViewerFrame buildViewerFrame(TrackingViewerState state,
                                               TrackingFrame previousFrame) {
        TrackingFrame frame = state.currentFrame();
        TrackedMatch match = state.match();
        double fps = match.fps;
        Map<String, Double> speeds = previousFrame != null
                ? TrackingAnalytics.speeds(previousFrame, frame, fps)
                : Collections.<String, Double>emptyMap();
        TrackingAnalytics.PressingSnapshot pressing = state.showPressing()
                ? TrackingAnalytics.pressingSnapshot(previousFrame, frame, match)
                : null;
        List<String> pressers = pressing == null
                ? Collections.<String>emptyList() : pressing.pressersClose;

        String carrierId = frame.possessionPlayerId;
        if (carrierId == null && frame.ball != null) {
            double bestDist = Double.MAX_VALUE;
            for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
                double dist = entry.getValue().point.distanceTo(frame.ball.point);
                if (dist < bestDist) {
                    bestDist = dist;
                    carrierId = entry.getKey();
                }
            }
        }

        List<RenderPlayer> players = new ArrayList<>();
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            String id = entry.getKey();
            TrackedObject obj = entry.getValue();
            TrackedPlayer meta = match.playerById(id);
            players.add(new RenderPlayer(
                    id,
                    obj.point.x,
                    obj.point.y,
                    meta == null ? TeamSide.HOME : meta.team,
                    meta == null ? null : meta.shirtNumber,
                    meta == null ? null : meta.displayName,
                    id.equals(carrierId),
                    pressers.contains(id),
                    speeds.get(id),
                    obj.isDetected));
        }

        List<RenderHull> hulls = new ArrayList<>();
        if (state.showShape()) {
            for (TeamSide team : TeamSide.values()) {
                TrackingAnalytics.TeamShape shape = TrackingAnalytics.teamShape(frame, team, match);
                if (shape != null && shape.hull.size() >= 3) {
                    hulls.add(new RenderHull(team, shape.hull));
                }
            }
        }

        List<RenderArrow> runArrows = new ArrayList<>();
        if (state.showOffBallRuns()) {
            for (OffBallRun run : state.activeRuns()) {
                runArrows.add(new RenderArrow(
                        run.start.x,
                        run.start.y,
                        run.end.x,
                        run.end.y,
                        run.team == null ? TeamSide.HOME : run.team,
                        run.playerName == null ? run.subtype : run.playerName));
            }
        }

        List<RenderCell> cells = new ArrayList<>();
        double homeShare = 0.0;
        double awayShare = 0.0;
        if (state.showPitchControl()) {
            TrackingAnalytics.PitchControlGrid grid = TrackingAnalytics.pitchControl(frame, match);
            homeShare = grid.homeShare;
            awayShare = grid.awayShare;
            for (int row = 0; row < grid.rows; row++) {
                for (int col = 0; col < grid.cols; col++) {
                    TeamSide owner = grid.owners.get(row).get(col);
                    if (owner == null) continue;
                    cells.add(new RenderCell(col, row, owner));
                }
            }
        }

        PhaseOfPlay phase = state.currentPhase();
        String phaseLabel = null;
        if (phase != null) {
            List<String> parts = new ArrayList<>();
            if (phase.inPossessionType != null) parts.add(phase.inPossessionType);
            if (phase.outOfPossessionType != null) parts.add(phase.outOfPossessionType);
            String joined = join(parts, " / ");
            phaseLabel = joined.isEmpty() ? null : joined;
        }

        return new ViewerFrame(
                frame.frameIndex,
                frame.timeSeconds,
                frame.period,
                state.clockLabel(),
                players,
                frame.ball == null ? null : new RenderBall(frame.ball.point.x, frame.ball.point.y, null),
                hulls,
                pressers,
                pressing != null && pressing.pressTriggered,
                runArrows,
                cells,
                homeShare,
                awayShare,
                phaseLabel,
                frame.possessionTeam,
                TrackingProvenance.classify(match.source,
                        match.snapshot == null ? null
                                : match.snapshot.snapshotDescription,
                        null, null, false).labelEn());
    }

    private static String join(List<String> parts, String separator) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(separator);
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    /**
     * Bridge to the framework hook ({@link MatchDataSources.TrackingViewer}):
     * this viewer draws any cached tracking match from SkillCorner, Metrica
     * or IDSSE. The framework's {@code TrackingData} carries only the
     * registry-facing summary (source id, fps, snapshot label); the parsed
     * {@link TrackedMatch} is what the viewer actually draws.
     */
    public static final class Hook implements MatchDataSources.TrackingViewer {
        @Override
        public boolean supports(MatchDataSources.TrackingData data) {
            if (data == null) return false;
            if (data.fps <= 0) return false;
            String id = data.sourceId;
            return MatchDataSources.SKILLCORNER.equals(id)
                    || MatchDataSources.METRICA.equals(id)
                    || MatchDataSources.IDSSE.equals(id);
        }
    }
}
