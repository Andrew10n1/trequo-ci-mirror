package com.pitchcraft.coach.upgrade;

import java.util.List;

import com.pitchcraft.coach.upgrade.PitchCanvas.Point;
import com.pitchcraft.coach.upgrade.PitchCanvas.Zone;

/**
 * Overload creation principles, visual-first.
 * An overload is only real if it produces a free man or a dilemma;
 * bodies in a zone without an exit is just congestion.
 * Honesty: counts measured from coords; "dilemma" rules are ASSUMED
 * teaching principles, labelled.
 */
public final class OverloadCreation {
    private OverloadCreation() {}

    public enum Principle { WIDE_OVERLOAD, HALF_SPACE_PIN, THIRD_MAN_EXIT,
                            SWITCH_TO_ISOLATION, OVERLOAD_TO_ISOLATE }
    public enum Basis { MEASURED_COUNTS_ASSUMED_PRINCIPLES }

    public record PrincipleCard(Principle principle, String name, String oneLine,
                                Zone zone, String freeManWhere, String ifTheyShift,
                                Basis basis) {}

    private static Point p(double x, double y) { return new Point(x, y); }

    public static List<PrincipleCard> principles() {
        return List.of(
            new PrincipleCard(Principle.WIDE_OVERLOAD, "Wide overload",
                    "3v2 by the touchline: winger, full-back, 8 against their two.",
                    new Zone("left wide", p(78, 10), 14),
                    "The underlapping 8, or the winger 1v1 if the second defender stays",
                    "Their 6 shuffles over - the half-space opens behind him",
                    Basis.MEASURED_COUNTS_ASSUMED_PRINCIPLES),
            new PrincipleCard(Principle.HALF_SPACE_PIN, "Half-space pin",
                    "Pin their full-back and centre-back apart; receive between them.",
                    new Zone("right half-space", p(82, 46), 10),
                    "The 10 receiving on the half-turn between the lines",
                    "Centre-back steps out - the 9 spins into the space he left",
                    Basis.MEASURED_COUNTS_ASSUMED_PRINCIPLES),
            new PrincipleCard(Principle.THIRD_MAN_EXIT, "Third-man exit",
                    "The overload is the bait; the free man is the runner beyond it.",
                    new Zone("central bounce", p(66, 34), 12),
                    "Third man running beyond the two who jumped to the ball",
                    "They hold instead of jumping - turn and carry into the space",
                    Basis.MEASURED_COUNTS_ASSUMED_PRINCIPLES),
            new PrincipleCard(Principle.SWITCH_TO_ISOLATION, "Switch to isolation",
                    "Overload one side to isolate your best 1v1 on the other.",
                    new Zone("far-side isolation", p(80, 60), 12),
                    "Far winger 1v1 with the block still shifting",
                    "Block shifts early - play back inside, they have vacated the middle",
                    Basis.MEASURED_COUNTS_ASSUMED_PRINCIPLES),
            new PrincipleCard(Principle.OVERLOAD_TO_ISOLATE, "Overload to isolate",
                    "Drag the block over, then find the spare man it abandoned.",
                    new Zone("overloaded side", p(76, 16), 15),
                    "Spare man on the weak side, found in two passes",
                    "They refuse to shift - keep the overload and play through it",
                    Basis.MEASURED_COUNTS_ASSUMED_PRINCIPLES));
    }

    public record Reading(int attackers, int defenders, int advantage,
                          boolean realOverload, boolean congestion, String plainLine) {}

    /**
     * Read a zone: advantage >= +1 with an exit lane (a teammate outside the
     * zone within exitRange) is a real overload; advantage without an exit
     * is congestion. Exit rule is an ASSUMED teaching principle.
     */
    public static Reading readZone(List<Point> attackers, List<Point> defenders,
                                   Zone zone, double exitRangeMetres) {
        int a = PitchCanvas.countIn(attackers, zone);
        int d = PitchCanvas.countIn(defenders, zone);
        int adv = a - d;
        boolean hasExit = attackers.stream().anyMatch(pt -> !zone.contains(pt)
                && pt.distanceTo(zone.centre()) <= zone.radiusMetres() + exitRangeMetres);
        boolean real = adv >= 1 && hasExit;
        boolean congestion = adv >= 1 && !hasExit;
        String line = real ? "Real overload: +" + adv + " with an exit - find the free man."
                : congestion ? "Congestion, not an overload: +" + adv + " but no exit lane."
                : adv == 0 ? "Even numbers: win the duel or move the ball."
                : "Outnumbered here: recycle and attack the other side.";
        return new Reading(a, d, adv, real, congestion,
                line + " [measured counts, assumed exit rule]");
    }
}
