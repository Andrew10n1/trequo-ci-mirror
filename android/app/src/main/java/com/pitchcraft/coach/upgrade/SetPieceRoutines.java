package com.pitchcraft.coach.upgrade;

import java.util.List;

import com.pitchcraft.coach.upgrade.PitchCanvas.Arrow;
import com.pitchcraft.coach.upgrade.PitchCanvas.MoveKind;
import com.pitchcraft.coach.upgrade.PitchCanvas.Point;
import com.pitchcraft.coach.upgrade.PitchCanvas.Scene;
import com.pitchcraft.coach.upgrade.PitchCanvas.Zone;

/**
 * Set-piece routines library, own words, visual-first.
 * Each routine is a timed Scene of arrows + target zone + the counter it
 * invites, so the learner sees the shape before reading a word.
 * Honesty: routine value is an ASSUMED teaching prior (no fitted set-piece
 * model is claimed); the label travels with every routine.
 */
public final class SetPieceRoutines {
    private SetPieceRoutines() {}

    public enum RoutineId { NEAR_POST_FLICK, EDGE_SECOND_BALL, HYBRID_MARKING_DEFENCE }
    public enum Basis { ASSUMED_TEACHING_PRIOR }

    public record Routine(RoutineId id, String name, String oneLine, Scene scene,
                          Zone targetZone, String trigger, String counterItInvites,
                          String coachingCue, Basis basis) {}

    private static Point p(double x, double y) { return new Point(x, y); }

    public static List<Routine> library() {
        return List.of(nearPostFlick(), edgeSecondBall(), hybridMarking());
    }

    public static Routine byId(RoutineId id) {
        return library().stream().filter(r -> r.id() == id).findFirst().orElseThrow();
    }

    /** Corner: flick at near post, two attack the flick-on, one guards the edge. */
    public static Routine nearPostFlick() {
        Zone flickZone = new Zone("near-post flick", p(99, 27), 4);
        Scene scene = new Scene("Near-post flick-on", List.of(
            new Arrow("taker", MoveKind.PASS, p(105, 0), p(99, 27), 0, "Flat, fast, front of the six-yard box"),
            new Arrow("flicker", MoveKind.RUN, p(93, 22), p(99, 27), 0.4, "Attack the ball, glance it on - do not head at goal"),
            new Arrow("far-post runner", MoveKind.RUN, p(90, 44), p(101, 38), 0.6, "Arrive where the flick drops"),
            new Arrow("penalty-spot runner", MoveKind.RUN, p(88, 34), p(95, 34), 0.8, "Second contact if it drops short"),
            new Arrow("edge guard", MoveKind.HOLD, p(84, 34), p(84, 34), 0.8, "Own the clearance, stop the counter")),
            List.of(flickZone, new Zone("flick-on drop", p(100, 37), 5)));
        return new Routine(RoutineId.NEAR_POST_FLICK, "Near-post flick",
                "Win the first contact, score off the second.",
                scene, flickZone,
                "Opponent guards the six-yard box zonally and leaves the near post thin",
                "A defender stepping out to attack the flick leaves the penalty spot free",
                "The flicker glances, never powers: pace comes from the delivery.",
                Basis.ASSUMED_TEACHING_PRIOR);
    }

    /** Short-ish delivery or clearance designed to drop at the edge for the second ball. */
    public static Routine edgeSecondBall() {
        Zone edge = new Zone("edge of box", p(86, 34), 6);
        Scene scene = new Scene("Edge-of-box second ball", List.of(
            new Arrow("taker", MoveKind.PASS, p(105, 68), p(97, 40), 0, "Hang it beyond the far post, force a headed clearance"),
            new Arrow("far-post pair", MoveKind.RUN, p(92, 46), p(98, 41), 0.4, "Contest it so the clearance is weak and central"),
            new Arrow("screen", MoveKind.BLOCK_SCREEN, p(90, 36), p(91, 35), 0.6, "Legal screen: stand your ground, free the shooter"),
            new Arrow("edge shooter", MoveKind.RUN, p(80, 30), p(86, 33), 0.9, "Arrive late, body over the ball, first time"),
            new Arrow("edge cover", MoveKind.HOLD, p(82, 42), p(84, 40), 0.9, "Second edge body: rebound or foul-stop the counter")),
            List.of(edge));
        return new Routine(RoutineId.EDGE_SECOND_BALL, "Edge-of-box second ball",
                "The clearance is the assist: own where it drops.",
                scene, edge,
                "Opponent wins first headers but clears centrally under pressure",
                "A clearance played wide, not central, strands the edge pair",
                "Shoot through bodies low: deflections are part of the design.",
                Basis.ASSUMED_TEACHING_PRIOR);
    }

    /** Defensive corner: zonal spine + man-markers on the two main threats. */
    public static Routine hybridMarking() {
        Zone sixYard = new Zone("six-yard spine", p(101, 34), 6);
        Scene scene = new Scene("Zonal / man hybrid marking", List.of(
            new Arrow("near-post zonal", MoveKind.HOLD, p(100, 28), p(100, 28), 0, "Own the flick zone, attack anything short"),
            new Arrow("central zonal", MoveKind.HOLD, p(101, 34), p(101, 34), 0, "Best header of the ball, attacks the delivery"),
            new Arrow("far-post zonal", MoveKind.HOLD, p(100, 41), p(100, 41), 0, "Protect the back stick, head it wide not central"),
            new Arrow("marker 1", MoveKind.RUN, p(95, 30), p(97, 31), 0.3, "Goal-side of their main threat, touch-tight"),
            new Arrow("marker 2", MoveKind.RUN, p(94, 39), p(96, 38), 0.3, "Goal-side of the second threat, block the run legally"),
            new Arrow("edge guard", MoveKind.HOLD, p(86, 34), p(86, 34), 0.3, "Second ball is yours; start the counter")),
            List.of(sixYard, new Zone("edge", p(86, 34), 5)));
        return new Routine(RoutineId.HYBRID_MARKING_DEFENCE, "Zonal / man hybrid marking",
                "Zones protect the goal, markers protect against their best two.",
                scene, sixYard,
                "Opponent has two dominant aerial threats plus a near-post flick routine",
                "Screens and blocks free a marked runner - markers must call switches early",
                "Zonal players attack the ball; markers attack the run. Never swap jobs mid-flight.",
                Basis.ASSUMED_TEACHING_PRIOR);
    }

    /** Pick a routine against a scouted tendency. Returns null = no honest match. */
    public enum OpponentTendency { THIN_NEAR_POST, WEAK_CENTRAL_CLEARANCES,
                                   TWO_AERIAL_THREATS, UNKNOWN }
    public static Routine recommend(OpponentTendency t) {
        return switch (t) {
            case THIN_NEAR_POST -> nearPostFlick();
            case WEAK_CENTRAL_CLEARANCES -> edgeSecondBall();
            case TWO_AERIAL_THREATS -> hybridMarking();
            case UNKNOWN -> null; // refuse to invent a scouting read
        };
    }
}
