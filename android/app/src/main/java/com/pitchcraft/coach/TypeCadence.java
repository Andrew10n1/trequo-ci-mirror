package com.pitchcraft.coach;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import java.util.List;
import java.util.WeakHashMap;

/**
 * Awwwards type cadence: text/data blocks arrive staggered, uncovered by
 * a moving HARD occlusion edge (TYPE_FEATHER_DP = 0, never opacity, never
 * a feather band), anchored in place -- no translation, the block's own
 * slot is its anchor to the scene it describes. Order is image -> label
 * -> figures -> controls, matching the reference data phase. Cadence is
 * DATA_STAGGER_MS (250ms, measured 0.2-0.3s/block), each block uncovered
 * in TYPE_REVEAL_MS so four blocks fill the 1.1s data phase. Masking
 * arbitrary child views needs a
 * wrapper layer per block: each block is wrapped in a MaskRevealView
 * (hard edge) for the reveal and unwrapped back into its
 * exact original slot on settle, so hierarchy, layout params, tags and
 * TalkBack order are unchanged in the settled state. Blocks with no
 * parent, or holding focus, keep the settled state immediately rather
 * than being reparented. Animation-off: every block renders settled
 * immediately, same order/content.
 */
final class TypeCadence {
    private TypeCadence() {}

    private static final WeakHashMap<View, MaskRevealView> WRAPPED = new WeakHashMap<>();

    /** Reveal blocks L->R through a hard front, DATA_STAGGER_MS apart. */
    static void reveal(List<? extends View> blocks) {
        reveal(blocks, 0L);
    }

    /**
     * Reveal after {@code baseDelayMs} (unscaled token ms; the Awwwards
     * data phase starts when camera push 1 lands, so callers either pass
     * the push-1 landing offset or invoke this from that callback with 0).
     */
    static void reveal(List<? extends View> blocks, long baseDelayMs) {
        if (blocks == null) return;
        for (int i = 0; i < blocks.size(); i++) {
            View v = blocks.get(i);
            unwrap(v); // re-reveal of a still-wrapped block starts clean
            long delay = MotionTokens.scaledMs(v.getContext(),
                    (int) Math.max(0L, baseDelayMs))
                    + MotionTokens.scaledMs(v.getContext(),
                    MotionTokens.DATA_STAGGER_MS) * i; // 250ms cadence
            long ms = MotionTokens.scaledMs(v.getContext(), MotionTokens.TYPE_REVEAL_MS);
            v.setVisibility(View.VISIBLE);
            v.setClipBounds(null);
            if (ms == 0 || !(v.getParent() instanceof ViewGroup) || v.hasFocus()) {
                continue; // settled in its anchored slot, translation kept
            }
            ViewGroup parent = (ViewGroup) v.getParent();
            int index = parent.indexOfChild(v);
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            MaskRevealView wrap = new MaskRevealView(v.getContext());
            wrap.setDirection(MaskRevealView.Direction.LEFT_TO_RIGHT);
            wrap.setFraction(0f);
            parent.removeView(v);
            wrap.addView(v, new FrameLayout.LayoutParams(-1, -1));
            parent.addView(wrap, index, lp);
            WRAPPED.put(v, wrap);
            // Anchored: cadence adds no translation of its own. The
            // hard edge travels; any world-anchor translation the
            // caller owns (camera push) is preserved untouched.
            wrap.revealDelayed(MotionTokens.TYPE_REVEAL_MS, delay,
                    MotionTokens.TYPE_FEATHER_DP, () -> unwrap(v));
        }
    }

    /** Restore a wrapped block to its original slot, settled. */
    private static void unwrap(View v) {
        MaskRevealView wrap = WRAPPED.remove(v);
        if (wrap == null) return;
        wrap.cancel();
        v.animate().cancel();
        v.setClipBounds(null);
        v.setVisibility(View.VISIBLE);
        if (wrap.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) wrap.getParent();
            int index = parent.indexOfChild(wrap);
            ViewGroup.LayoutParams lp = wrap.getLayoutParams();
            wrap.removeView(v);
            parent.removeView(wrap);
            parent.addView(v, index, lp);
        }
    }

    /** Cancel-safe settle for interruption/rotation/background return. */
    static void settle(List<? extends View> blocks) {
        if (blocks == null) return;
        for (View v : blocks) {
            unwrap(v);
            v.animate().cancel();
            v.setClipBounds(null);
            v.setVisibility(View.VISIBLE);
        }
    }
}
