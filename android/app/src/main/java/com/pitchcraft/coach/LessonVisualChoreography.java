package com.pitchcraft.coach;

/**
 * Video-standard choreography for the T2/T3/T4 lesson surfaces (194
 * lessons: T2 35, T3 107, T4 52), derived from the four reference clips
 * via MotionTokens -- no per-lesson or per-screen invented timings.
 *
 * Grammar, subject-appropriate per mechanic:
 *  - Mask, never opacity: scene/consequence/comparison reveals travel
 *    through the soft Qatar feather (MASK_FEATHER_DP); type/data rows
 *    arrive through the hard Awwwards occlusion edge (TYPE_FEATHER_DP).
 *  - Cadence: rows/blocks stagger DATA_STAGGER_MS (250ms, measured
 *    0.2-0.3s/block) and each uncovers in TYPE_REVEAL_MS, so playback
 *    duration for row mechanics is the cadence total, not a fixed
 *    approach token shared by every tier.
 *  - Parallax: scene layers only (pitch markings BG, trails MID,
 *    players/ball FG at MotionTokens factors). Controls, options and
 *    the commit button are anchored chrome (Qatar pill) and never move.
 *  - Peek: the next beat / next step is present as a labelled sliver
 *    (Planets neighbour peek NEIGHBOUR_PEEK_FRACTION) with no content
 *    behind it -- a spatial cue, never an answer leak.
 *  - Holds are static: the T2 freeze-frame has 0px drift until commit.
 *
 * Pure mapping + arithmetic so the contract is JVM-testable; Android
 * views (LessonSurfaceView, SubjectSurfaceView, DecisionFreezeSurfaceView,
 * CompactLessonSurfaceView, TacticalPitchSurfaceView) only apply it.
 * Reduced motion (animator scale 0) renders the same end states stepped:
 * every duration here passes through MotionTokens.scaledMs at the call
 * site, and mask fractions are set directly when animations are off.
 */
final class LessonVisualChoreography {

    private LessonVisualChoreography() {}

    /** Scene layer for parallax; MID is the anchored reference plane. */
    enum Layer { BACKGROUND, MIDGROUND, FOREGROUND }

    /** Parallax travel at factor 1.0 across a full playback fraction. */
    static final float PARALLAX_TRAVEL_DP = 24f;

    static final class Spec {
        final MaskRevealView.Direction maskDirection;
        final int maskFeatherDp;      // scene mask feather (soft or hard)
        final int typeFeatherDp;      // row/type occlusion feather (hard)
        final int staggerMs;          // cadence between rows/blocks
        final int basePlaybackMs;     // non-row mechanics: fixed token
        final boolean rowCadence;     // duration = cadence total of rows
        final boolean sceneParallax;  // pitch layers move, chrome anchored
        final float peekFraction;     // next beat/step sliver

        Spec(MaskRevealView.Direction dir, int maskFeatherDp, int basePlaybackMs,
             boolean rowCadence, boolean sceneParallax) {
            this.maskDirection = dir;
            this.maskFeatherDp = maskFeatherDp;
            this.typeFeatherDp = MotionTokens.TYPE_FEATHER_DP;
            this.staggerMs = MotionTokens.DATA_STAGGER_MS;
            this.basePlaybackMs = basePlaybackMs;
            this.rowCadence = rowCadence;
            this.sceneParallax = sceneParallax;
            this.peekFraction = MotionTokens.NEIGHBOUR_PEEK_FRACTION;
        }
    }

    static Spec forMechanic(LessonVisual.Mechanic mechanic) {
        switch (mechanic) {
            case DECISION_FREEZE_FRAME:
                // T2: Qatar hero-swap timing for the consequence replay;
                // freeze hold itself is static, badge/why arrive as hard
                // type cadence, pitch layers parallax under anchored chrome.
                return new Spec(MaskRevealView.Direction.BOTTOM_TO_TOP,
                        MotionTokens.MASK_FEATHER_DP,
                        MotionTokens.HERO_SWAP_MS, false, true);
            case STEP_DIAGRAM:
            case DECISION_TREE:
                // T3 rows/nodes are Awwwards data blocks: hard occlusion,
                // 250ms cadence, duration follows the row count.
                return new Spec(MaskRevealView.Direction.LEFT_TO_RIGHT,
                        MotionTokens.TYPE_FEATHER_DP,
                        MotionTokens.REVEAL_MS, true, false);
            case EDITABLE_TIMELINE:
                // T3 load blocks: cadence in, then anchored editing --
                // sliders are controls and never parallax.
                return new Spec(MaskRevealView.Direction.LEFT_TO_RIGHT,
                        MotionTokens.TYPE_FEATHER_DP,
                        MotionTokens.APPROACH_MS, true, false);
            case COMPARISON_MASK:
                // T3 before/after is the Qatar soft mask itself: the
                // slider drives the feathered front, never an alpha ramp.
                return new Spec(MaskRevealView.Direction.LEFT_TO_RIGHT,
                        MotionTokens.MASK_FEATHER_DP,
                        MotionTokens.REVEAL_MS, false, false);
            case SOURCE_MEDIA:
                return new Spec(MaskRevealView.Direction.LEFT_TO_RIGHT,
                        MotionTokens.TYPE_FEATHER_DP,
                        MotionTokens.REVEAL_MS, true, false);
            case COMPACT_SCENE:
                // T4: Netflix cover-expand timing for the one compact
                // scene; mini-pitch layers parallax like T2.
                return new Spec(MaskRevealView.Direction.BOTTOM_TO_TOP,
                        MotionTokens.MASK_FEATHER_DP,
                        MotionTokens.COVER_EXPAND_MS, false, true);
            case TACTICAL_PITCH:
            case ANCHORED_FIGURES_DATA:
            default:
                // T1 unchanged by this slice: approach token, no new
                // parallax unless a T2/T4 surface explicitly enables it.
                return new Spec(MaskRevealView.Direction.LEFT_TO_RIGHT,
                        MotionTokens.MASK_FEATHER_DP,
                        MotionTokens.APPROACH_MS, false, false);
        }
    }

    /** Cadence total for {@code rows} blocks: stagger + one uncover. */
    static int cadenceTotalMs(Spec spec, int rows) {
        if (rows <= 0) return spec.basePlaybackMs;
        return spec.staggerMs * (rows - 1) + MotionTokens.TYPE_REVEAL_MS;
    }

    /** Playback duration for a surface with {@code rows} subject rows. */
    static int playbackMs(LessonVisual.Mechanic mechanic, int rows) {
        Spec spec = forMechanic(mechanic);
        return spec.rowCadence ? cadenceTotalMs(spec, rows) : spec.basePlaybackMs;
    }

    static float parallaxFactor(Layer layer) {
        switch (layer) {
            case FOREGROUND: return MotionTokens.PARALLAX_FG;
            case BACKGROUND: return MotionTokens.PARALLAX_BG;
            case MIDGROUND:
            default: return MotionTokens.PARALLAX_MID;
        }
    }

    /**
     * Layer offset in dp at playback {@code fraction}: MID stays anchored,
     * FG travels further than the world, BG less -- the measured
     * 1.6/1.0/0.5 relationship, centred so fraction 0.5 is the composed
     * frame and both ends stay within +/-8dp (no layout shift).
     */
    static float parallaxOffsetDp(Layer layer, float fraction) {
        float f = MotionTokens.clamp01(fraction);
        return (f - 0.5f) * PARALLAX_TRAVEL_DP * (parallaxFactor(layer) - 1f);
    }

    /** Next beat for the peek rail, or null at the last beat (no filler). */
    static LessonVisual.BeatKind peekBeat(LessonVisual.BeatKind beat) {
        switch (beat) {
            case SITUATION: return LessonVisual.BeatKind.ATTENTION;
            case ATTENTION: return LessonVisual.BeatKind.COMMIT;
            case COMMIT: return LessonVisual.BeatKind.REVEAL;
            case REVEAL: return LessonVisual.BeatKind.TRANSFER;
            case TRANSFER:
            default: return null;
        }
    }
}
