package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Passing lanes from the ball carrier to each teammate, in one frame.
 *
 * <p>A lane is the straight line from the carrier to a teammate. It is BLOCKED when an
 * observed opponent stands within {@link #LANE_CORRIDOR_M} of that line, between the two
 * ends. It is UNCERTAIN when no observed opponent blocks it but an extrapolated (not
 * detected) opponent sits in the corridor: the position may be wrong, so the lane is not
 * called open. It is OPEN only when every opponent in the corridor is observed and the
 * corridor is clear.
 *
 * <p>Every lane carries its frame number, its length and the ids that decided it, so the
 * finding can be checked against the frame. Measured positions only: a carrier who is not
 * detected yields no lanes.
 */
public final class PassingLanes {

    /** Half-width of the lane corridor in metres (an opponent this close to the line can intercept). */
    public static final double LANE_CORRIDOR_M = 2.5;

    /** Goalkeepers do not count as passing options. */
    static final String GK_POSITION = "TW";

    private PassingLanes() {
    }

    public enum Status { OPEN, BLOCKED, UNCERTAIN }

    public static final class Lane {
        public final long frameIndex;
        public final double timeSeconds;
        public final String carrierId;
        public final String receiverId;
        public final double lengthM;
        public final Status status;
        /** Observed opponents inside the corridor (empty unless BLOCKED). */
        public final List<String> blockers;
        /** Extrapolated opponents inside the corridor (non-empty only when UNCERTAIN). */
        public final List<String> unobservedInCorridor;

        Lane(long frameIndex, double timeSeconds, String carrierId, String receiverId,
             double lengthM, Status status, List<String> blockers, List<String> unobservedInCorridor) {
            this.frameIndex = frameIndex;
            this.timeSeconds = timeSeconds;
            this.carrierId = carrierId;
            this.receiverId = receiverId;
            this.lengthM = lengthM;
            this.status = status;
            this.blockers = Collections.unmodifiableList(blockers);
            this.unobservedInCorridor = Collections.unmodifiableList(unobservedInCorridor);
        }
    }

    /**
     * Lanes from the carrier to each observed, outfield teammate in {@code frame}.
     * The carrier is the frame's stated possession player, or else the observed player
     * within {@link TrackingAnalytics#POSSESSION_RADIUS_M} of an observed ball. Returns an
     * empty list when there is no observed carrier.
     */
    public static List<Lane> forFrame(TrackingFrame frame, TrackedMatch match) {
        List<Lane> lanes = new ArrayList<>();
        if (frame == null || match == null) return lanes;
        String carrierId = frame.possessionPlayerId;
        if (carrierId == null) {
            TrackingAnalytics.PossessionFrame owner = TrackingAnalytics.ownerIn(frame, match);
            if (!owner.owned() || !owner.ballObserved) return lanes;
            carrierId = owner.playerId;
        }
        TrackedObject carrier = frame.players.get(carrierId);
        TrackedPlayer carrierMeta = match.playerById(carrierId);
        if (carrier == null || !carrier.isDetected || carrierMeta == null) return lanes;

        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            String receiverId = entry.getKey();
            if (receiverId.equals(carrierId)) continue;
            TrackedPlayer receiverMeta = match.playerById(receiverId);
            if (receiverMeta == null || receiverMeta.team != carrierMeta.team) continue;
            if (isKeeper(receiverMeta)) continue;
            TrackedObject receiver = entry.getValue();
            if (!receiver.isDetected) continue;

            List<String> blockers = new ArrayList<>();
            List<String> unobserved = new ArrayList<>();
            for (Map.Entry<String, TrackedObject> other : frame.players.entrySet()) {
                TrackedPlayer otherMeta = match.playerById(other.getKey());
                if (otherMeta == null || otherMeta.team == carrierMeta.team) continue;
                if (!isBetween(other.getValue().point, carrier.point, receiver.point)) continue;
                double d = distanceToSegment(other.getValue().point, carrier.point, receiver.point);
                if (d > LANE_CORRIDOR_M) continue;
                if (other.getValue().isDetected) blockers.add(other.getKey());
                else unobserved.add(other.getKey());
            }
            Status status = !blockers.isEmpty() ? Status.BLOCKED
                    : (!unobserved.isEmpty() ? Status.UNCERTAIN : Status.OPEN);
            lanes.add(new Lane(frame.frameIndex, frame.timeSeconds, carrierId, receiverId,
                    carrier.point.distanceTo(receiver.point), status, blockers, unobserved));
        }
        return lanes;
    }

    /** Number of OPEN lanes in {@code lanes}. */
    public static int openCount(List<Lane> lanes) {
        int n = 0;
        for (Lane lane : lanes) if (lane.status == Status.OPEN) n++;
        return n;
    }

    static boolean isKeeper(TrackedPlayer player) {
        return player.position != null && player.position.equals(GK_POSITION);
    }

    /** True when the projection of {@code p} onto a-b falls strictly between a and b. */
    static boolean isBetween(PitchPoint p, PitchPoint a, PitchPoint b) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double len2 = dx * dx + dy * dy;
        if (len2 == 0.0) return false;
        double t = ((p.x - a.x) * dx + (p.y - a.y) * dy) / len2;
        return t > 0.0 && t < 1.0;
    }

    /** Shortest distance from {@code p} to the segment {@code a}-{@code b}, in metres. */
    static double distanceToSegment(PitchPoint p, PitchPoint a, PitchPoint b) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double len2 = dx * dx + dy * dy;
        if (len2 == 0.0) return p.distanceTo(a);
        double t = ((p.x - a.x) * dx + (p.y - a.y) * dy) / len2;
        t = Math.max(0.0, Math.min(1.0, t));
        return p.distanceTo(new PitchPoint(a.x + t * dx, a.y + t * dy));
    }
}
