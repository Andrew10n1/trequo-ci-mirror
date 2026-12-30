package com.pitchcraft.coach;

/**
 * P4 motion model (ROUTE-P4-P7-SPEC.md section 2): Qatar hero mask +
 * Planets camera-to-board as pure numbers, so capture iteration tunes
 * here instead of in each screen. Durations/parallax come from
 * MotionTokens only (HERO_SWAP 850, CAMERA_TO_BOARD/APPROACH 1100,
 * COVER_EXPAND 1000, COVER_FOCUS 600, REVEAL 900; parallax 1.6:1:0.5);
 * projection delegates to AnalyseCameraModel, which already matches
 * ScenePitchView.project, so scene, board and model cannot drift.
 *
 * <p>Rules encoded: utility actions get prompt feedback only
 * ({@link #utilityFeedbackMs()} is COVER_FOCUS, never a camera ride);
 * tool-card expand starts from the card's exact bounds and settles on
 * the tool bounds (Netflix same-object); board -&gt; boardpro is a
 * chrome swap over an unchanged board (camera fraction stays 1, board
 * drift 0); Back settles to the identical start framing; rapid taps
 * are ignored while transitioning except cancel/reverse, which runs
 * from the current fraction over proportional duration; animation-off
 * settles immediately to the identical end state.
 */
final class CreateBoardMotion {

    private CreateBoardMotion() {}

    enum Kind { HERO_SWAP, CAMERA_TO_BOARD, COVER_EXPAND, REVEAL }

    static int tokenMs(Kind kind) {
        switch (kind) {
            case HERO_SWAP: return MotionTokens.HERO_SWAP_MS;
            case CAMERA_TO_BOARD: return MotionTokens.CAMERA_TO_BOARD_MS;
            case COVER_EXPAND: return MotionTokens.COVER_EXPAND_MS;
            default: return MotionTokens.REVEAL_MS;
        }
    }

    /** Save/toggle/search/filter/reorder: pressed/selected within a frame, travel capped here. */
    static int utilityFeedbackMs() { return MotionTokens.COVER_FOCUS_MS; }

    // -- Qatar hero mask: foreground uncovers L->R, chrome anchored outside. --

    /** Mask fraction at elapsed time (raw; MaskRevealView applies the easing). */
    static float heroMaskFraction(long elapsedMs) {
        return MotionTokens.clamp01((float) elapsedMs / MotionTokens.HERO_SWAP_MS);
    }

    /** Parallax travel for hero layers at a given foreground travel, px. */
    static float[] heroParallaxPx(float travelPx) {
        return new float[]{
                travelPx * MotionTokens.PARALLAX_FG,
                travelPx * MotionTokens.PARALLAX_MID,
                travelPx * MotionTokens.PARALLAX_BG};
    }

    // -- Tool card -> tool detail: exact bounds in, exact bounds out. --

    /**
     * Interpolated bounds [l,t,r,b] between card and tool at fraction f
     * (eased). f=0 returns the card bounds and f=1 the tool bounds
     * exactly, so expand and reverse settle pixel-identical (spec
     * tolerance &lt;=2dp is then a capture check, not model error).
     */
    static float[] expandBounds(float[] from, float[] to, float fraction) {
        float f = MotionTokens.easeInOutCubic(fraction);
        float[] out = new float[4];
        for (int i = 0; i < 4; i++) out[i] = from[i] + (to[i] - from[i]) * f;
        if (fraction <= 0f) System.arraycopy(from, 0, out, 0, 4);
        if (fraction >= 1f) System.arraycopy(to, 0, out, 0, 4);
        return out;
    }

    /** Neighbour cards part by peekPx (sign = side) as the focus card expands. */
    static float neighbourPartPx(int side, float fraction, float peekPx) {
        return Math.signum(side) * peekPx * MotionTokens.easeInOutCubic(fraction);
    }

    // -- Planets camera-to-board over the shared identity. --

    /** Projected board point; delegates so renderer and model stay one projection. */
    static float[] boardPoint(float x, float y, float w, float h, float cameraFraction) {
        return AnalyseCameraModel.project(x, y, w, h, cameraFraction);
    }

    /** Largest landmark move (players + ball) between two camera fractions, px. */
    static float maxLandmarkDriftPx(BoardIdentity identity, float w, float h,
                                    float fromFraction, float toFraction) {
        if (identity == null) return 0f;
        float max = AnalyseCameraModel.landmarkDriftPx(
                identity.board.ballX, identity.board.ballY, w, h, fromFraction, toFraction);
        for (BoardState.Player p : identity.board.players) {
            max = Math.max(max, AnalyseCameraModel.landmarkDriftPx(
                    p.x, p.y, w, h, fromFraction, toFraction));
        }
        return max;
    }

    /**
     * board -&gt; boardpro chrome swap: camera fraction stays 1, so board
     * pixels do not move. True when drift is within the &lt;=2dp settle
     * tolerance (in model terms it is exactly 0).
     */
    static boolean chromeSwapKeepsBoard(BoardIdentity identity, float w, float h, float density) {
        float tolerancePx = 2f * Math.max(0.1f, density);
        return maxLandmarkDriftPx(identity, w, h, 1f, 1f) <= tolerancePx;
    }

    /** Stepped camera for animation-off/TalkBack: same landmarks, no motion. */
    static float steppedCamera(int step) { return AnalyseCameraModel.steppedCamera(step); }


    /**
     * One transition's fraction state machine. Advance taps while
     * running are ignored; reverse/cancel act from the current fraction
     * over proportional remaining duration; cancel settles to the
     * nearest honest end state. With animations disabled every start
     * settles immediately -- identical content/order, stepped states.
     */
    static final class Transition {
        private final Kind kind;
        private final boolean animationsEnabled;
        private float fraction;
        private float target;
        private boolean running;

        Transition(Kind kind, boolean animationsEnabled, float startFraction) {
            this.kind = kind;
            this.animationsEnabled = animationsEnabled;
            this.fraction = MotionTokens.clamp01(startFraction);
            this.target = this.fraction;
        }

        float fraction() { return fraction; }
        float target() { return target; }
        boolean isRunning() { return running; }
        boolean isSettled() { return !running && fraction == target; }

        /** Returns false when a rapid advance tap is ignored mid-transition. */
        boolean start(float to) {
            if (running) return false;
            target = MotionTokens.clamp01(to);
            if (!animationsEnabled || fraction == target) {
                fraction = target;
                running = false;
            } else {
                running = true;
            }
            return true;
        }

        /** Reverse from the current fraction to the opposite end. */
        boolean reverse() {
            if (!running) return start(fraction >= 0.5f ? 0f : 1f);
            target = target >= 0.5f ? 0f : 1f;
            if (!animationsEnabled) { fraction = target; running = false; }
            return true;
        }

        /** Advance by elapsed ms; returns true while still running. */
        boolean tick(long elapsedMs) {
            if (!running) return false;
            float step = (float) Math.max(0L, elapsedMs) / tokenMs(kind);
            fraction = target > fraction
                    ? Math.min(target, fraction + step)
                    : Math.max(target, fraction - step);
            if (fraction == target) running = false;
            return running;
        }

        /** Proportional duration left from the current fraction, ms. */
        long remainingMs() {
            return Math.round(Math.abs(target - fraction) * tokenMs(kind));
        }

        /** Cancel: settle to the nearest honest end state and report it. */
        float cancel() {
            running = false;
            fraction = fraction >= 0.5f ? 1f : 0f;
            target = fraction;
            return fraction;
        }

        /** Rotation/background/process-death return: settled end state, no replay. */
        float settle() {
            running = false;
            fraction = target;
            return fraction;
        }
    }
}
