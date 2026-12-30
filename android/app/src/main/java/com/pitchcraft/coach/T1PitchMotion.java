package com.pitchcraft.coach;

import java.util.List;

/**
 * T1 tactical-lesson motion grammar, mapped to the four reference videos
 * (measured beats in MotionTokens / A-AUDIT-VIDEOS):
 *
 *  - Flat board: the camera fraction is a pure function of beat +
 *    playback fraction and only push-ins the rectangular board
 *    (AnalyseCameraModel.boardRect), so animated, stepped
 *    (reduced-motion) and restored frames land on identical
 *    geometry. No dome, neighbour peeks or feathered limb.
 *  - Qatar: attention is a feathered mask (MASK_FEATHER_DP cloud edge)
 *    over the lane the tracked movers actually use, dimming the rest of
 *    the pitch (occlusion, not a translucent sticker). Holds are static:
 *    at a settled fraction nothing drifts.
 *  - Awwwards: anchored figures / commit markers uncover with hard
 *    occlusion (TYPE_FEATHER_DP = 0) on the 250ms/block stagger,
 *    350ms uncover per block.
 *  - Netflix: the reveal replay is fast-attack ease-out (ball), while
 *    tracked players run ease-in-out; the host animator is linear time
 *    for T1 so easing is applied once, per element, never double-eased.
 *
 * Parallax layers travel at the token ratios (fg 1.6 / mid 1.0 / bg 0.5)
 * relative to camera travel. Pure Java: every number here is unit-tested
 * on the JVM (T1PitchMotionTest).
 */
final class T1PitchMotion {

    private T1PitchMotion() {}

    /** Board push-in per beat: rest board (0) -> settled board (1), monotonic. */
    static float cameraAt(LessonVisual.BeatKind beat, float fraction) {
        float f = LessonSurfaceModel.clamp01(fraction);
        switch (beat) {
            case SITUATION: return 0.30f * f;          // gentle push-in
            case ATTENTION: return 0.30f + 0.25f * f;  // push to the lane
            case COMMIT: return 0.55f;                 // frozen decision frame
            case REVEAL: return 0.55f + 0.45f * f;     // settle to full board
            case TRANSFER:
            default: return 1f;                        // settled board, static
        }
    }

    /** Tracked-player run easing: ease-in-out, one application. */
    static float runFraction(float fraction) {
        return MotionTokens.easeInOutCubic(fraction);
    }

    /** Ball easing: Netflix fast-attack ease-out (~58% travel at 35% time). */
    static float ballFraction(float fraction) {
        return MotionTokens.easeOutQuad(fraction);
    }

    /**
     * Playback duration per beat from measured tokens: approach/morph
     * 1100ms (Planets), reveal 900ms (REVEAL_MS), transfer swap 850ms
     * (Qatar). Commit has no playback (frozen).
     */
    static int durationMs(LessonVisual.BeatKind beat) {
        switch (beat) {
            case REVEAL: return MotionTokens.REVEAL_MS;
            case TRANSFER: return MotionTokens.HERO_SWAP_MS;
            case COMMIT: return 0;
            default: return MotionTokens.APPROACH_MS;
        }
    }

    /**
     * Awwwards cadence: block {@code index} starts at index*250ms and
     * hard-uncovers over 350ms. {@code elapsedMs} is beat-entry time;
     * reduced motion passes a huge elapsed so every block is settled.
     */
    static float cadenceProgress(long elapsedMs, int index) {
        long start = (long) MotionTokens.DATA_STAGGER_MS * Math.max(0, index);
        return LessonSurfaceModel.clamp01(
                (elapsedMs - start) / (float) MotionTokens.TYPE_REVEAL_MS);
    }

    /** Total cadence span for {@code blocks} blocks, ms. */
    static long cadenceSpanMs(int blocks) {
        if (blocks <= 0) return 0L;
        return (long) MotionTokens.DATA_STAGGER_MS * (blocks - 1)
                + MotionTokens.TYPE_REVEAL_MS;
    }

    /**
     * Parallax offset (px) for a layer under camera travel: the mid
     * layer (pitch markings, ratio 1.0) is the reference and does not
     * move; fg (players/ball/figures) leads, bg (surround/peek) lags.
     * Travel is capped so tracked players never detach from their lane.
     */
    static float parallaxOffsetPx(float camera, float layerRatio, float travelPx) {
        return (layerRatio - MotionTokens.PARALLAX_MID)
                * LessonSurfaceModel.clamp01(camera) * travelPx;
    }

    /**
     * Attention zone in pitch-normalised coords {x0,y0,x1,y1}: bounding
     * box of every tracked player who actually moves plus the ball path,
     * padded. Null when nothing moves (66/376 lessons are all-static and
     * 126 bind no players): no zone is invented and no mask is drawn.
     * The scene is the already-seen first teaching scene (adapter
     * contract), so the zone guides attention without encoding the
     * commit answer.
     */
    static float[] attentionZone(List<LessonSurfaceModel.PlayerMark> players,
                                 boolean ballPresent, float[] ballPath) {
        float x0 = 1f, y0 = 1f, x1 = 0f, y1 = 0f;
        boolean any = false;
        if (players != null) {
            for (LessonSurfaceModel.PlayerMark p : players) {
                if (!p.moves()) continue;
                any = true;
                x0 = Math.min(x0, Math.min(p.x0, p.x1));
                y0 = Math.min(y0, Math.min(p.y0, p.y1));
                x1 = Math.max(x1, Math.max(p.x0, p.x1));
                y1 = Math.max(y1, Math.max(p.y0, p.y1));
            }
        }
        if (ballPresent && ballPath != null && ballPath.length >= 4) {
            any = true;
            for (int i = 0; i + 1 < ballPath.length; i += 2) {
                x0 = Math.min(x0, ballPath[i]);
                y0 = Math.min(y0, ballPath[i + 1]);
                x1 = Math.max(x1, ballPath[i]);
                y1 = Math.max(y1, ballPath[i + 1]);
            }
        }
        if (!any) return null;
        float padX = 0.10f, padY = 0.14f;
        return new float[]{
                LessonSurfaceModel.clamp01(x0 - padX),
                LessonSurfaceModel.clamp01(y0 - padY),
                LessonSurfaceModel.clamp01(x1 + padX),
                LessonSurfaceModel.clamp01(y1 + padY)};
    }

    /**
     * Point at fraction {@code f} along an authored polyline path
     * (x,y pairs, pitch-normalised), by arc length. Tracked players and
     * the ball follow the path the lesson authored (872 of 1761 T1
     * entities have >2 points) instead of the start->end chord.
     * Returns {x,y}; a degenerate path returns its first point.
     */
    static float[] pathPointAt(float[] path, float f) {
        if (path == null || path.length < 2) return new float[]{0.5f, 0.5f};
        if (path.length == 2) return new float[]{path[0], path[1]};
        float total = 0f;
        for (int i = 2; i + 1 < path.length; i += 2) {
            total += (float) Math.hypot(path[i] - path[i - 2],
                    path[i + 1] - path[i - 1]);
        }
        if (total <= 0f) return new float[]{path[0], path[1]};
        float target = LessonSurfaceModel.clamp01(f) * total;
        float walked = 0f;
        for (int i = 2; i + 1 < path.length; i += 2) {
            float seg = (float) Math.hypot(path[i] - path[i - 2],
                    path[i + 1] - path[i - 1]);
            if (walked + seg >= target) {
                float t = seg <= 0f ? 0f : (target - walked) / seg;
                return new float[]{
                        path[i - 2] + (path[i] - path[i - 2]) * t,
                        path[i - 1] + (path[i + 1] - path[i - 1]) * t};
            }
            walked += seg;
        }
        return new float[]{path[path.length - 2], path[path.length - 1]};
    }

}
