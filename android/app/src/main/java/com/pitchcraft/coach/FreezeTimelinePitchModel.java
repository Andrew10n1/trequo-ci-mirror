package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Pure geometry for the two pitch-true mechanics that used to sit outside
 * the tactical/anchored count (owner order 2026-12-27: all 570 at
 * Tifo/video level; own geometry, no copied assets):
 *
 *  - DECISION_FREEZE_FRAME (33 lessons): the situation anim's authored
 *    start positions are the frozen match frame. The decision point is
 *    the ball (or, with no ball entity, the first mover); dashed
 *    next-action lanes run from it to the nearest players of the team
 *    in possession plus one lane into open space toward that team's
 *    attacking goal (us attacks +x, them -x). Every lane is drawn in
 *    the same neutral style: the lanes are the options the frozen
 *    frame offers, never the authored consequence, so nothing about
 *    the correct answer leaks pre-commit. After commit the surface
 *    leaves hollow ghost discs at the frozen positions while the
 *    consequence replay runs, so before/after stay readable.
 *  - EDITABLE_TIMELINE (12 lessons): the lesson's own scenes are the
 *    phase keyframes (one authored start position per player per
 *    scene, bound by {@link LessonSceneAdapter}); the playback
 *    fraction scrubs evenly across phases, players interpolating
 *    between keyframes, with the scene caption as the phase label.
 *    The editable timeline blocks stay below the pitch unchanged.
 *
 * All coordinates are pitch-normalised 0..1 (100x60 scene units /100,/60).
 */
final class FreezeTimelinePitchModel {

    private FreezeTimelinePitchModel() {}

    /** Frozen-frame decision point + neutral next-action lanes. */
    static final class Freeze {
        final float decisionX, decisionY;
        final boolean ballDecision; // decision point is the ball itself
        final int decisionNumber;   // carrier/focal shirt, -1 when none
        /** Lane targets (x,y pairs), nearest first, space lane last. */
        final List<float[]> lanes;

        Freeze(float decisionX, float decisionY, boolean ballDecision,
               int decisionNumber, List<float[]> lanes) {
            this.decisionX = decisionX;
            this.decisionY = decisionY;
            this.ballDecision = ballDecision;
            this.decisionNumber = decisionNumber;
            this.lanes = Collections.unmodifiableList(lanes);
        }
    }

    /**
     * Derive the freeze treatment from bound scene data, or null when
     * the lesson binds no tracked players (honest empty surface then).
     * Uses start positions only: authored endpoints are the consequence
     * and must not shape anything shown before commit.
     */
    static Freeze freeze(LessonSurfaceModel.SceneData data) {
        if (data == null || data.players.isEmpty()) return null;
        float dx, dy;
        boolean ballDecision = data.ballPresent && data.ballPath != null
                && data.ballPath.length >= 2;
        if (ballDecision) {
            dx = data.ballPath[0];
            dy = data.ballPath[1];
        } else {
            LessonSurfaceModel.PlayerMark focal = focalPlayer(data.players);
            dx = focal.x0;
            dy = focal.y0;
        }
        // Possession team: the team of the player nearest the decision
        // point (the carrier when the ball sits on a shirt).
        LessonSurfaceModel.PlayerMark nearest = null;
        double nearestDist = Double.MAX_VALUE;
        for (LessonSurfaceModel.PlayerMark p : data.players) {
            double d = Math.hypot(p.x0 - dx, p.y0 - dy);
            if (d < nearestDist) { nearestDist = d; nearest = p; }
        }
        boolean ours = nearest == null || nearest.ours;
        List<LessonSurfaceModel.PlayerMark> receivers = new ArrayList<>();
        for (LessonSurfaceModel.PlayerMark p : data.players) {
            if (p.ours != ours || p == nearest) continue;
            // A lane shorter than a marker diameter is not an option.
            if (Math.hypot(p.x0 - dx, p.y0 - dy) < 0.04) continue;
            receivers.add(p);
        }
        receivers.sort(Comparator.comparingDouble(
                p -> Math.hypot(p.x0 - dx, p.y0 - dy)));
        List<float[]> lanes = new ArrayList<>();
        for (int i = 0; i < Math.min(3, receivers.size()); i++) {
            lanes.add(new float[]{receivers.get(i).x0, receivers.get(i).y0});
        }
        // One lane into open space toward the attacking goal, angled
        // away from the nearest receiver so it never overlaps a pass
        // lane. Clamped inside the pitch; dropped when the decision
        // point already sits on the goal line it attacks.
        float dir = ours ? 1f : -1f;
        float spaceX = dx + dir * 0.18f;
        float spaceY = dy + (dy < 0.5f ? 0.14f : -0.14f);
        if (spaceX > 0.02f && spaceX < 0.98f) {
            lanes.add(new float[]{
                    LessonSurfaceModel.clamp01(spaceX),
                    LessonSurfaceModel.clamp01(spaceY)});
        }
        return new Freeze(dx, dy, ballDecision,
                nearest == null ? -1 : nearest.number, lanes);
    }

    /** First mover, else first of ours, else first player. */
    private static LessonSurfaceModel.PlayerMark focalPlayer(
            List<LessonSurfaceModel.PlayerMark> players) {
        for (LessonSurfaceModel.PlayerMark p : players) {
            if (p.moves()) return p;
        }
        for (LessonSurfaceModel.PlayerMark p : players) {
            if (p.ours) return p;
        }
        return players.get(0);
    }

    /** Phase shown at a scrub fraction: phases share the fraction evenly. */
    static int phaseIndex(float fraction, int phases) {
        if (phases <= 1) return 0;
        int idx = (int) Math.floor(
                LessonSurfaceModel.clamp01(fraction) * phases);
        return Math.min(phases - 1, idx);
    }

    /**
     * Position on a phase-keyframed path (one x,y point per phase) at a
     * scrub fraction: linear between neighbouring keyframes, so every
     * phase gets equal scrub time regardless of run distance. Paths
     * that are not phase-shaped fall back to arc-length sampling.
     */
    static float[] phasePoint(float[] path, int phases, float fraction) {
        if (path == null || path.length < 2) return new float[]{0.5f, 0.5f};
        if (phases < 2 || path.length != phases * 2) {
            return T1PitchMotion.pathPointAt(path, fraction);
        }
        float scaled = LessonSurfaceModel.clamp01(fraction) * (phases - 1);
        int i = Math.min(phases - 2, (int) Math.floor(scaled));
        float t = scaled - i;
        // Ease within the phase step (MotionTokens.easeInOutCubic,
        // inlined so this model stays pure-JVM testable); keyframes
        // themselves stay exact.
        t = t < 0.5f ? 4f * t * t * t
                : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
        return new float[]{
                path[i * 2] + (path[i * 2 + 2] - path[i * 2]) * t,
                path[i * 2 + 1] + (path[i * 2 + 3] - path[i * 2 + 1]) * t};
    }
}
