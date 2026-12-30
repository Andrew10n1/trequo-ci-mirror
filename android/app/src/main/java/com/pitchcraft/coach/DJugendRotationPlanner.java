package com.pitchcraft.coach;

import java.util.Locale;

/**
 * Matchday rotation model for D-Jugend (dj-14), ready to wire, pure logic.
 *
 * <p>Honesty labels: the only binding frame is the DFB-Jugendordnung
 * (reduced pitch, up to nine players, 2 x 30 minutes; the regional
 * association sets format/pitch). The 75% playing-time share is a Trequo
 * goal transferred from children's football, never an official D-Jugend
 * rule, and the UI must say so next to every number this class returns.
 * Twin 7v7 games are a DFB vision/pilot, not a binding standard.
 * No medical or load advice lives here.
 */
final class DJugendRotationPlanner {

    /** Trequo goal (transferred), not a rule. */
    static final double TREQUO_GOAL_SHARE = 0.75;
    static final int DEFAULT_MATCH_MINUTES = 60; // 2 x 30, Jugendordnung frame

    private DJugendRotationPlanner() {
    }

    static final class Rotation {
        final int squadSize;
        final int playersOnPitch;
        final int matchMinutes;
        /** Equal-rotation minutes per child. */
        final double minutesPerChild;
        /** minutesPerChild / matchMinutes, 0..1. */
        final double share;
        /** True when equal rotation reaches the Trequo goal. */
        final boolean reachesTrequoGoal;

        Rotation(int squadSize, int playersOnPitch, int matchMinutes) {
            this.squadSize = squadSize;
            this.playersOnPitch = playersOnPitch;
            this.matchMinutes = matchMinutes;
            this.minutesPerChild = squadSize <= 0 ? 0
                    : Math.min(matchMinutes,
                            (double) playersOnPitch * matchMinutes / squadSize);
            this.share = matchMinutes <= 0 ? 0 : minutesPerChild / matchMinutes;
            this.reachesTrequoGoal = share >= TREQUO_GOAL_SHARE - 1e-9;
        }

        /** Honest one-liner for the planner card; goal labelled, never a rule. */
        String rotationLabel() {
            if (squadSize <= 0 || playersOnPitch <= 0) {
                return "Kader und Format wählen, dann rechnet der Rotations-Planer.";
            }
            String base = String.format(Locale.GERMAN,
                    "%d Kinder, %d auf dem Feld, %d min: bei gleicher Rotation "
                            + "%.0f min pro Kind (%.0f %%).",
                    squadSize, playersOnPitch, matchMinutes,
                    minutesPerChild, share * 100);
            if (reachesTrequoGoal) {
                return base + " Erreicht das Trequo-Ziel 75 % (aus dem Kinderfußball "
                        + "übertragen, keine D-Jugend-Regel).";
            }
            return base + " Unter dem Trequo-Ziel 75 % (übertragen, keine Regel): "
                    + "Spieltag-Kader verkleinern oder Format mit dem Landesverband "
                    + "klären — die echte Zahl steht oben, sie wird nicht schöngerechnet.";
        }
    }

    /**
     * @param squadSize      children available on matchday (clamped 1..30)
     * @param playersOnPitch format, e.g. 9 (Jugendordnung frame) or 14 for
     *                       twin 7v7 vision/pilot (clamped 1..18)
     * @param matchMinutes   total playing time (clamped 10..120)
     */
    static Rotation plan(int squadSize, int playersOnPitch, int matchMinutes) {
        return new Rotation(
                Math.max(1, Math.min(30, squadSize)),
                Math.max(1, Math.min(18, playersOnPitch)),
                Math.max(10, Math.min(120, matchMinutes)));
    }

    /**
     * Suggested rotation block length so nobody sits out two blocks in a
     * row (Trequo practice): the largest divisor-friendly block of
     * 10/12/15/20 minutes that keeps the bench rotating; 0 = everyone
     * plays, no rotation needed.
     */
    static int blockMinutes(Rotation r) {
        if (r == null || r.squadSize <= r.playersOnPitch) return 0;
        int[] blocks = {15, 12, 10, 20};
        for (int b : blocks) {
            if (r.matchMinutes % b == 0) return b;
        }
        return 10;
    }
}
