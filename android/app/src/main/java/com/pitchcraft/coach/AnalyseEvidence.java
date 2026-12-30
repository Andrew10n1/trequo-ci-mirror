package com.pitchcraft.coach;

import com.pitchcraft.coach.tracking.PassingLanes;
import com.pitchcraft.coach.tracking.TeamPressDetector;
import com.pitchcraft.coach.tracking.TeamShapeLines;
import com.pitchcraft.coach.tracking.TeamSide;
import com.pitchcraft.coach.tracking.TrackedMatch;
import com.pitchcraft.coach.tracking.TrackedObject;
import com.pitchcraft.coach.tracking.TrackedPlayer;
import com.pitchcraft.coach.tracking.TrackingAnalytics;
import com.pitchcraft.coach.tracking.TrackingFrame;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Evidence rows for one moment of a replay (R7, R15, mockup "Match analysis"). Pure logic.
 *
 * <p>Every row carries one label, so the coach always knows how far to trust it:
 * <ul>
 *   <li>{@link Label#MEASURED}: read straight from observed positions (a distance, a width, a head count).</li>
 *   <li>{@link Label#DETECTED}: a rule or model decided it from those positions (a lane is open, a press began).
 *       Check it on the clip before coaching from it.</li>
 * </ul>
 * A row whose inputs are not observed says so plainly instead of showing a number.
 */
final class AnalyseEvidence {

    enum Label {
        MEASURED("Measured"), DETECTED("Detected");

        final String text;

        Label(String text) {
            this.text = text;
        }
    }

    /** One evidence row: a title, a value, its label and a short note on where it comes from. */
    static final class Row {
        final String title;
        final String value;
        final Label label;
        final String note;

        Row(String title, String value, Label label, String note) {
            this.title = title;
            this.value = value;
            this.label = label;
            this.note = note;
        }

        /** One plain line, used for screen readers and for the saved copy. */
        String line() {
            return title + ": " + value + " (" + label.text + ", " + note + ")";
        }
    }

    private AnalyseEvidence() {
    }

    /**
     * Rows for one frame. {@code frames} is the ordered usable frame list the press detector reads. The result
     * never has more than four rows and is never null.
     */
    static List<Row> rowsFor(TrackingFrame frame, TrackedMatch match, List<TrackingFrame> frames) {
        List<Row> rows = new ArrayList<>();
        if (frame == null || match == null) return rows;
        rows.add(distanceToBall(frame, match));
        rows.add(passingLanes(frame, match));
        rows.add(teamShape(frame, match));
        rows.add(pressRow(frame, match, frames));
        return rows;
    }

    /** Distance from the ball carrier to the nearest observed opponent. */
    static Row distanceToBall(TrackingFrame frame, TrackedMatch match) {
        String title = "Nearest opponent to the ball carrier";
        TrackedObject carrier = observed(frame, frame.possessionPlayerId);
        TrackedPlayer carrierInfo = frame.possessionPlayerId == null ? null : match.playerById(frame.possessionPlayerId);
        if (carrier == null || carrierInfo == null) {
            return new Row(title, "No carrier tracked", Label.MEASURED, "needs an observed ball carrier");
        }
        double best = Double.MAX_VALUE;
        for (java.util.Map.Entry<String, TrackedObject> e : frame.players.entrySet()) {
            TrackedPlayer p = match.playerById(e.getKey());
            if (p == null || p.team == carrierInfo.team || !e.getValue().isDetected) continue;
            double d = dist(carrier, e.getValue());
            if (Double.isFinite(d) && d < best) best = d;
        }
        if (best == Double.MAX_VALUE) {
            return new Row(title, "No opponent tracked", Label.MEASURED, "needs an observed opponent");
        }
        return new Row(title, String.format(Locale.ROOT, "%.1f m", best), Label.MEASURED, "tracked positions");
    }

    /** Passing lanes from the carrier: how many are open. A rule decides open or blocked, so it is Detected. */
    static Row passingLanes(TrackingFrame frame, TrackedMatch match) {
        String title = "Open passing lanes";
        List<PassingLanes.Lane> lanes = PassingLanes.forFrame(frame, match);
        if (lanes.isEmpty()) {
            return new Row(title, "None found", Label.DETECTED, "needs an observed carrier and teammates");
        }
        int open = PassingLanes.openCount(lanes);
        int uncertain = 0;
        for (PassingLanes.Lane lane : lanes) if (lane.status == PassingLanes.Status.UNCERTAIN) uncertain++;
        String value = open + " of " + lanes.size();
        String note = uncertain > 0 ? uncertain + " uncertain, check the clip" : "check the clip";
        return new Row(title, value, Label.DETECTED, note);
    }

    /** Width and depth of the team on the ball, from observed outfield positions. */
    static Row teamShape(TrackingFrame frame, TrackedMatch match) {
        String title = "Shape of the team on the ball";
        TeamSide side = frame.possessionTeam;
        if (side == null && frame.possessionPlayerId != null) {
            TrackedPlayer p = match.playerById(frame.possessionPlayerId);
            if (p != null) side = p.team;
        }
        if (side == null) {
            return new Row(title, "No team on the ball", Label.MEASURED, "needs possession");
        }
        TeamShapeLines shape = TeamShapeLines.of(frame, side, match);
        if (!shape.sufficient) {
            return new Row(title, "Too few players tracked", Label.MEASURED,
                    shape.outfieldDetected + " of " + TeamShapeLines.MIN_OUTFIELD_DETECTED + " needed");
        }
        return new Row(title, String.format(Locale.ROOT, "%.0f m wide, %.0f m deep", shape.widthM, shape.depthM),
                Label.MEASURED, shape.outfieldDetected + " players tracked");
    }

    /** Whether a team press is on at this frame: a rule over defender distances, so it is Detected. */
    static Row pressRow(TrackingFrame frame, TrackedMatch match, List<TrackingFrame> frames) {
        String title = "Team press";
        if (frames == null || frames.isEmpty()) {
            return new Row(title, "No frames", Label.DETECTED, "needs the clip frames");
        }
        for (TeamPressDetector.PressEpisode e : TeamPressDetector.detect(frames, match)) {
            if (frame.frameIndex >= e.startFrame && frame.frameIndex <= e.endFrame) {
                return new Row(title, String.format(Locale.ROOT, "%d pressing, %.1f s so far",
                        e.peakPressers, Math.max(0.0, (frame.frameIndex - e.startFrame) / (Double.isFinite(match.fps) && match.fps > 0 ? match.fps : 1.0))),
                        Label.DETECTED, "check the clip");
            }
        }
        return new Row(title, "Not pressing", Label.DETECTED, "no press episode at this frame");
    }

    /** Moment frames for a clip: press starts and turnovers, in frame order, without near duplicates. */
    static List<Long> momentFrames(List<TrackingFrame> frames, TrackedMatch match) {
        List<Long> out = new ArrayList<>();
        if (frames == null || frames.isEmpty() || match == null) return out;
        List<Long> raw = new ArrayList<>();
        for (TeamPressDetector.PressEpisode e : TeamPressDetector.detect(frames, match)) raw.add(e.startFrame);
        TrackingAnalytics.PossessionSummary possession = TrackingAnalytics.possession(frames, match);
        for (TrackingAnalytics.PassEvent t : possession.turnovers) raw.add(t.frameIndex);
        java.util.Collections.sort(raw);
        long minGap = Math.max(1, Math.round((Double.isFinite(match.fps) && match.fps > 0 ? match.fps : 1.0) * 2));
        for (Long f : raw) {
            if (out.isEmpty() || f - out.get(out.size() - 1) >= minGap) out.add(f);
        }
        return out;
    }

    private static TrackedObject observed(TrackingFrame frame, String id) {
        if (id == null) return null;
        TrackedObject o = frame.players.get(id);
        return o != null && o.isDetected ? o : null;
    }

    private static double dist(TrackedObject a, TrackedObject b) {
        double dx = a.point.x - b.point.x;
        double dy = a.point.y - b.point.y;
        return Math.sqrt(dx * dx + dy * dy);
    }
}
