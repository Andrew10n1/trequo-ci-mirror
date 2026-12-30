package com.pitchcraft.coach;

/**
 * P5-P7 motion model (ROUTE-P4-P7-SPEC.md sections 3-5): Awwwards
 * type cadence, Reel micro-reveal, Netflix exact-bounds expand and
 * Qatar anchored pill as pure numbers, so capture iteration tunes
 * here instead of in each screen. Durations come from MotionTokens
 * only (TYPE_STAGGER 250, REVEAL 900, COVER_EXPAND 1000,
 * COVER_FOCUS 600, HERO_SWAP 850).
 *
 * <p>Rules encoded (spec 1.1): utility actions (save, toggle,
 * search, filter, sync, settings) get prompt feedback only, capped
 * at COVER_FOCUS -- never a camera ride, hero swap or stagger;
 * full reference motion only where the same object transforms
 * (notebook/drill/match/video cover expand, Coach K answer-block
 * arrival, profile section micro-reveal on expand only); composer
 * pill and context chip never move during answer stagger or
 * keyboard; rapid advance ignored while transitioning except
 * cancel/reverse from the current fraction over proportional
 * duration; animation-off settles immediately, identical content
 * and order, stepped equivalents for scrub/scene steps.
 *
 * <p>Known gaps, flagged not faked: Reel clip MISSING, so the P6
 * micro-reveal edge/timing is a hard-edge REVEAL 900 placeholder,
 * unverifiable against the reference. TypeCadence effective cadence
 * is the token itself (250ms, Awwwards 0.2-0.3s/block measured).
 */
final class RouteP5P7Motion {

    private RouteP5P7Motion() {}

    enum Kind { ANSWER_STAGGER, MICRO_REVEAL, COVER_EXPAND, MASK_SWAP }

    static int tokenMs(Kind kind) {
        switch (kind) {
            case ANSWER_STAGGER: return MotionTokens.TYPE_STAGGER_MS;
            case MICRO_REVEAL: return MotionTokens.REVEAL_MS;
            case COVER_EXPAND: return MotionTokens.COVER_EXPAND_MS;
            default: return MotionTokens.HERO_SWAP_MS;
        }
    }

    /** Save/toggle/search/sync/settings: pressed within a frame, travel capped here. */
    static int utilityFeedbackMs() { return MotionTokens.COVER_FOCUS_MS; }

    /** True when a kind may run on a utility surface. None may: prompt only. */
    static boolean allowedOnUtility(Kind kind) { return false; }

    // -- Awwwards answer cadence: clip-edge uncover, never alpha/typewriter. --

    /** Clip fraction for answer block index at elapsed ms since arrival. */
    static float blockClipFraction(int index, long elapsedMs,
                                   boolean animationsEnabled) {
        if (!animationsEnabled) return 1f;
        long start = CoachKTurnModel.blockDelayMs(index, true);
        if (elapsedMs <= start) return 0f;
        return MotionTokens.clamp01(
                (float) (elapsedMs - start) / MotionTokens.REVEAL_MS);
    }

    /** TypeCadence effective cadence: the token, no halving. */
    static int typeCadenceEffectiveMs() { return MotionTokens.TYPE_STAGGER_MS; }

    // -- Reel micro-reveal (clip missing): foreground shape uncovers section. --

    /** Mask fraction at elapsed time; hard edge until the Reel clip lands. */
    static float microRevealFraction(long elapsedMs, boolean animationsEnabled) {
        if (!animationsEnabled) return 1f;
        return MotionTokens.clamp01((float) elapsedMs / MotionTokens.REVEAL_MS);
    }

    // -- Netflix same-object expand: exact bounds in, exact bounds out. --

    /**
     * Interpolated bounds [l,t,r,b] at fraction f (eased). f=0 is the
     * originating cover/note/match bounds and f=1 the detail bounds
     * exactly, so expand and Back-reverse settle pixel-identical
     * (spec tolerance &lt;=2dp is then a capture check, not model
     * error). Only when it IS that object; otherwise settled entry.
     */
    static float[] expandBounds(float[] from, float[] to, float fraction) {
        // Same-object cover expand is Netflix fast-attack ease-out
        // (~58% travel at 350/1000ms), not ease-in-out; utility
        // transitions keep their own curves.
        float f = MotionTokens.easeOutQuad(fraction);
        float[] out = new float[4];
        for (int i = 0; i < 4; i++) out[i] = from[i] + (to[i] - from[i]) * f;
        if (fraction <= 0f) System.arraycopy(from, 0, out, 0, 4);
        if (fraction >= 1f) System.arraycopy(to, 0, out, 0, 4);
        return out;
    }

    /** Neighbour covers part by peekPx (sign = side) as focus expands. */
    static float neighbourPartPx(int side, float fraction, float peekPx) {
        return Math.signum(side) * peekPx * MotionTokens.easeInOutCubic(fraction);
    }

    // -- Qatar anchored pill/chip: chrome y is invariant through swaps. --

    /** Pill/chip offset during any swap/stagger: anchored means 0, always. */
    static float anchoredChromeOffsetPx(float fraction) { return 0f; }

    /** Results mask fraction under the anchored search pill (MatchSearch). */
    static float pillMaskFraction(long elapsedMs, boolean animationsEnabled) {
        if (!animationsEnabled) return 1f;
        return MotionTokens.clamp01((float) elapsedMs / MotionTokens.HERO_SWAP_MS);
    }

    // -- Stepped equivalents (animation-off / TalkBack scrub and steps). --

    /** Stepped playback seek target, clamped to [0, durationMs]. */
    static long steppedSeekMs(long positionMs, long deltaMs, long durationMs) {
        long target = positionMs + deltaMs;
        if (target < 0) return 0L;
        if (durationMs > 0 && target > durationMs) return durationMs;
        return target;
    }

    /** Stepped scene/beat index, clamped to [0, count-1]; count&lt;=0 -> 0. */
    static int steppedIndex(int index, int delta, int count) {
        if (count <= 0) return 0;
        return Math.max(0, Math.min(count - 1, index + delta));
    }

    /**
     * One transition's fraction state machine, mirroring
     * CreateBoardMotion.Transition (route-p4, not in consolidated):
     * advance ignored while running; reverse/cancel from current
     * fraction; cancel settles nearest honest end; animation-off
     * settles immediately to the identical end state.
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

        boolean reverse() {
            if (!running) return start(fraction >= 0.5f ? 0f : 1f);
            target = target >= 0.5f ? 0f : 1f;
            if (!animationsEnabled) { fraction = target; running = false; }
            return true;
        }

        boolean tick(long elapsedMs) {
            if (!running) return false;
            float step = (float) Math.max(0L, elapsedMs) / tokenMs(kind);
            fraction = target > fraction
                    ? Math.min(target, fraction + step)
                    : Math.max(target, fraction - step);
            if (fraction == target) running = false;
            return running;
        }

        long remainingMs() {
            return Math.round(Math.abs(target - fraction) * tokenMs(kind));
        }

        float cancel() {
            running = false;
            fraction = fraction >= 0.5f ? 1f : 0f;
            target = fraction;
            return fraction;
        }

        /** Rotation/background/process-death return: settled, no replay. */
        float settle() {
            running = false;
            fraction = target;
            return fraction;
        }
    }
}
