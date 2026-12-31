package com.pitchcraft.coach;

import android.content.Context;
import android.provider.Settings;
import android.view.animation.Interpolator;

/**
 * Shared motion tokens for the redesign (Inside Run pilot, slice 1).
 * Durations/easings/parallax come from REFERENCE-MAP.md frame-stepping of the
 * Qatar / Planets / Netflix / Awwwards references; tolerance is +/-10% duration,
 * crop match <=2dp, frame pacing <=2 consecutive dropped frames at 60Hz.
 * No per-screen invented timings: new motion adds a token here first.
 * System animator duration scale 0 means stepped states with identical end
 * state and learning; there is deliberately no in-app motion switch.
 */
final class MotionTokens {
    // Measured inner-viewport beats (20 Dec 2026 re-measure): Qatar hero
    // swap 0.8-0.9s ease-in-out, Planets morph 1.1s ease-out, Netflix
    // expand 1.0s fast-attack ease-out, Awwwards pushes 1.8s + 3.3s with
    // data stagger 0.2-0.3s/block. No HERO_HOLD token: holds are
    // position-static (0px drift) with the HeroState shimmer only, so a
    // hold duration claim would be unmeasured.
    /** Utility UI motion (sheets, banners, press): the 150-250ms vocabulary. */
    static final int UI_MS = 220;
    static final int PRESS_MS = 90;      // press settle
    static final int SHEET_MS = 320;     // sheet/banner entrance
    static final int SWEEP_MS = 650;     // loading sweep
    static final int PULSE_MS = 600;     // outcome pulse
    static final int AMBIENT_MS = 4200;  // ambient loop, never UI feedback
    static final int HERO_SWAP_MS = 850;
    static final int APPROACH_MS = 1100;
    static final int COVER_EXPAND_MS = 1000;
    // Netflix cover->detail total ~1.0s; neighbours exit in the first
    // 200ms (ReaderExpand.NEIGHBOUR_EXIT_FRACTION, in eased terms).
    static final int READER_EXPAND_MS = 1000;
    static final int COVER_FOCUS_MS = 600;
    static final int CAMERA_TO_BOARD_MS = APPROACH_MS;
    // Carousel whole-layer settle (the one surviving Planets beat;
    // the 6.7s dome timeline is deleted, P1-05).
    static final int PLANETS_CAROUSEL_MS = 1000;
    // Dome composition (renders-922 t0): the old 69%W subject ran
    // apex 0.12H to near edge 1.08H -- a tall tombstone cropped by
    // the frame foot, vertical sides, no bottom limb. The rest
    // subject is now a squat domed disc, 74%W across the equator
    // and 33%H half-height (height-capped by width so it stays
    // round in a tall frame), centre 0.52H: crown ~0.19H and near
    // limb ~0.85H in the 390x460 scene, whole subject in frame
    // with labelled neighbour peek 5.8-6.0%W either side. Approach
    // is then a pure growth to the 94%W detail sphere, as the
    // Planets subject grows, not a cylinder relaxing into a ball.
    // Limb feather ~14px at 720 = 7.6dp at 390dp wide.
    static final float DOME_WIDTH_FRACTION = 0.74f;
    static final float DOME_HEIGHT_FRACTION = 0.33f;
    static final float NEIGHBOUR_PEEK_FRACTION = 0.059f;
    static final int DOME_LIMB_FEATHER_DP = 8;
    // Netflix gallery hold 3.3-5.4s = 2.1s scattered stills held
    // around the selected image before settle.
    static final int GALLERY_HOLD_MS = 2100;
    // Gallery-enter gap: expand ends 2.7s, gallery scatter enters
    // 3.3s -- the selected image holds alone for 600ms first.
    static final int GALLERY_ENTER_MS = 600;
    // Awwwards camera: TWO pushes, not one continuous drift. Push 1
    // (1.1-2.9s in the clip) lands the subject, data blocks stagger in
    // during the hold, push 2 (5.5-8.8s) closes on it, then settle is
    // static. HeroState.pushScaleAt is the timeline; MockAnalyse wires it.
    static final int CAMERA_PUSH_1_MS = 1800;
    static final int CAMERA_PUSH_2_MS = 3300;
    static final int CAMERA_CONTINUOUS_MS = CAMERA_PUSH_2_MS;
    // Data figures stagger 250ms/block (measured 0.2-0.3s/block).
    static final int DATA_STAGGER_MS = 250;
    static final int TYPE_STAGGER_MS = DATA_STAGGER_MS;
    static final int REVEAL_MS = 900;
    // One data block's hard-occlusion uncover: 4 blocks x 250ms stagger
    // + 350ms uncover fills the measured 1.1s data phase (2.9-4.0s).
    static final int TYPE_REVEAL_MS = 350;

    // Soft mask edge (Qatar cloud/architecture foreground): the reveal
    // edge is feathered over this width, centred on the hard-edge
    // position, so mean revealed area is unchanged. Hero swaps get the
    // broad cloud edge; cover-copy handover a narrower one so title
    // legibility is not washed out. Capture-tune within these tokens.
    // Qatar cloud feather 6-11% of inner-VP height = 4.3-8.0% of VP
    // width (H/W 0.723); horizontal travel transfers in %W, so the
    // mid-band 8.5%H = 6.15%W = 24dp at 390dp (36dp was 9.2%W,
    // outside the band: a %H/%W axis mix).
    static final int MASK_FEATHER_DP = 24;
    // Awwwards type is HARD occlusion: the silhouette edge uncovers type
    // with no feather band (the old 18dp copy feather was Qatar grammar
    // leaking into the data phase). 0 = hard clip in MaskRevealView.
    static final int TYPE_FEATHER_DP = 0;
    // Cover-copy handover keeps the narrower Qatar feather; only
    // Awwwards data type is hard-occluded (TYPE_FEATHER_DP above).
    static final int COPY_FEATHER_DP = 18;

    // ---- Cinematic editorial tier (25 Dec 2026 elevate lane) ----
    // The utility tier above (UI_MS/PRESS_MS, TrequoTheme 100-380ms)
    // stays for press/sheet/banner feedback: fast, interruptible.
    // Screen/card/dock/count entrances are a different grammar --
    // the references swap/expand in 0.8-1.1s with zero hard cuts
    // (video-ui lane A) and the Pinterest editorial plates settle
    // like glass, they do not pop. This tier sits just under the
    // reference swap so a tab change still feels responsive: motion
    // is non-blocking (touch is live throughout, animators retarget
    // from current state) and every move is transform+alpha only.
    /** Page settle: fade-from-0.92 + 0.985 scale + direction rise. */
    static final int PAGE_SETTLE_MS = 880;
    /** One editorial card's reveal inside a staggered group. */
    static final int CARD_SETTLE_MS = 560;
    /** Dock accent gliding between destinations (on-screen morph). */
    static final int DOCK_GLIDE_MS = 440;
    /** Honest figure count-up: long enough to read as settling. */
    static final int COUNT_SETTLE_MS = 720;
    /** Activity enter (res/anim mirror of PAGE_SETTLE, slightly
     *  shorter: the window itself is also moving). */
    static final int ACTIVITY_ENTER_MS = 800;
    static final int ACTIVITY_EXIT_MS = 440;
    /** Ambient hero drift (critique fix 17): one-way slow push,
     *  1.00 -> 1.04 over 6s, then held. Never ping-pong, never loop. */
    static final int AMBIENT_DRIFT_MS = 6000;
    static final float AMBIENT_DRIFT_TO = 1.04f;
    // Glass-settle geometry: never scale from 0, never whole-body
    // fade from 0 (ui-rules 13). Alpha starts legible; scale starts
    // a breath under rest so the plate lands, not zooms.
    static final float PAGE_FROM_ALPHA = 0.92f;
    static final float PAGE_FROM_SCALE = 0.985f;
    static final float CARD_FROM_SCALE = 0.97f;
    /** Card/data/Learn reveal start alpha: visible plate, never a
     *  blank hole during the stagger delay (glass geometry above:
     *  never whole-body fade from 0). Lower than PAGE_FROM_ALPHA
     *  because cards arrive in sequence, not as the whole page. */
    static final float CARD_FROM_ALPHA = 0.35f;
    static final int CARD_RISE_DP = 18;
    /** Page pivot: upper-third, where the headline mass sits, so the
     *  settle reads as the plate dropping into place under the type
     *  rather than a centre-zoom. */
    static final float PAGE_PIVOT_Y_FRACTION = 0.38f;

    static final float PARALLAX_FG = 1.6f;
    static final float PARALLAX_MID = 1.0f;
    static final float PARALLAX_BG = 0.5f;

    // ---- Movement gate (2026-12-31 root-cause fix) ----
    // Motion existed as tokens/poses but no gate proved visible
    // movement, so stills judged "motion does not move" for ten
    // trains. Every family entrance/transition must now pass:
    // capture poses at t=0 / mid / end on exact head, mean abs
    // frame diff start->mid and mid->end both above floor, end
    // state settled (diff end->end+200ms below settle ceiling),
    // no frame blank/void at any pose.
    static final float MOTION_DIFF_FLOOR = 0.012f;
    static final float MOTION_SETTLE_CEILING = 0.004f;
    static final int MOTION_POSES = 3;
    static final int MOTION_SETTLE_PROBE_MS = 200;

    /** Pure gate verdict for captured pose diffs. */
    static boolean motionMoves(float diffStartMid, float diffMidEnd,
                               float diffSettle) {
        return diffStartMid >= MOTION_DIFF_FLOOR
                && diffMidEnd >= MOTION_DIFF_FLOOR
                && diffSettle <= MOTION_SETTLE_CEILING;
    }

    private MotionTokens() {}

    static float clamp01(float t) { return Math.max(0f, Math.min(1f, t)); }

    static float easeInOutCubic(float t) {
        t = clamp01(t);
        return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    }

    /** Fast-attack ease-out (Netflix expand): ~58% travel at 350/1000ms. */
    static float easeOutQuad(float t) {
        t = clamp01(t);
        return 1f - (1f - t) * (1f - t);
    }

    static float easeOutQuint(float t) {
        t = clamp01(t);
        return 1f - (float) Math.pow(1f - t, 5);
    }

    /** Emphasized decelerate cubic-bezier(0.05, 0.7, 0.1,  1):
     *  fast attack, very long gentle tail -- the cinematic settle.
     *  ~83% of travel by 25% of duration, last 5% spread over the
     *  final half, which is what reads as "glass landing". */
    static float easeEmphasized(float t) {
        return SessionMotion.cubicBezier(t, 0.05f, 0.7f, 0.1f, 1f);
    }

    /** Standard cubic-bezier(0.2, 0, 0, 1): on-screen morphs that
     *  start and end visible (dock glide, accent transfer). */
    static float easeStandard(float t) {
        return SessionMotion.cubicBezier(t, 0.2f, 0f, 0f, 1f);
    }

    /** Spring-like settle cubic-bezier(0.34, 1.28, 0.64, 1):
     *  overshoots ~2.3% of the travelled distance then lands. Only
     *  for small releases (press-up, dock glyph) where the travelled
     *  distance is tiny, so overshoot stays sub-percent of size. */
    static float easeSpringSettle(float t) {
        return SessionMotion.cubicBezier(t, 0.34f, 1.28f, 0.64f, 1f);
    }

    static final Interpolator EMPHASIZED = MotionTokens::easeEmphasized;
    static final Interpolator STANDARD = MotionTokens::easeStandard;
    static final Interpolator SPRING_SETTLE = MotionTokens::easeSpringSettle;
    static final Interpolator EASE_IN_OUT = MotionTokens::easeInOutCubic;
    static final Interpolator EASE_OUT = MotionTokens::easeOutQuint;
    static final Interpolator EASE_OUT_QUAD = MotionTokens::easeOutQuad;

    /** Android system animation policy; 0 = animations disabled system-wide. */
    static float animatorScale(Context context) {
        if (context == null) return 1f;
        try {
            return Settings.Global.getFloat(context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Exception e) {
            return 1f;
        }
    }

    /** Token duration under the system scale; 0 means render the stepped end state. */
    static long scaledMs(Context context, int tokenMs) {
        float scale = animatorScale(context);
        if (scale <= 0f) return 0L;
        return Math.round(tokenMs * scale);
    }

    static boolean animationsEnabled(Context context) {
        return animatorScale(context) > 0f;
    }
}
