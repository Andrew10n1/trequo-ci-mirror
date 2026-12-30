package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Qatar topic swap (21.42s clip, measured): the hero is a topic world.
 * When the topic changes, the incoming hero is uncovered through the
 * feathered foreground mask (36dp cloud edge, 850ms ease-in-out,
 * left-to-right) OVER the outgoing topic's hero, while the pill/dock
 * outside the mask stays pixel-fixed. Between swaps the hold is
 * position-static: re-entering the same topic renders the settled
 * hero, never a replayed reveal, and never a whole-view opacity fade.
 * The topic key is the real identity of what the hero is about
 * (lesson id / session item), so the swap fires exactly when the
 * subject changes and at no other time.
 */
final class HeroTopicSwap {
    private HeroTopicSwap() {}

    /** Swap only on a real topic change (first entry counts). Pure. */
    static boolean shouldSwap(String previousTopicKey, String topicKey) {
        if (topicKey == null || topicKey.isEmpty()) return false;
        return !topicKey.equals(previousTopicKey);
    }

    /** Stable topic identity from real ids; empty parts dropped. Pure. */
    static String topicKey(String... parts) {
        StringBuilder b = new StringBuilder();
        if (parts != null) {
            for (String p : parts) {
                if (p == null || p.isEmpty()) continue;
                if (b.length() > 0) b.append('/');
                b.append(p);
            }
        }
        return b.toString();
    }

    /** Stacked swap: outgoing hero beneath, incoming inside the mask. */
    static final class Stack {
        final FrameLayout root;
        final MaskRevealView mask;
        Stack(FrameLayout root, MaskRevealView mask) {
            this.root = root; this.mask = mask;
        }
    }

    /**
     * Build the two-layer hero. {@code outgoing} is the previous
     * topic's hero photo view (or null on first entry, when the mask
     * uncovers over the page ground); it is decorative, never
     * focusable, and is removed when the swap settles so the settled
     * hierarchy is exactly the incoming hero in its mask. When
     * {@code swap} is false the mask is settled at fraction 1 and no
     * outgoing layer is kept (same-topic hold).
     */
    static Stack stack(Context context, View incoming, View outgoing, boolean swap) {
        return stack(context, incoming, outgoing, swap, true);
    }

    /**
     * {@code fillHeight}: true when the caller gives the root an exact
     * height (Home session hero); false when the incoming hero sizes
     * itself (editorial hero-state min-height), so mask/incoming wrap
     * and only the outgoing layer matches the resulting root height.
     */
    static Stack stack(Context context, View incoming, View outgoing,
                       boolean swap, boolean fillHeight) {
        FrameLayout root = new FrameLayout(context);
        MaskRevealView mask = new MaskRevealView(context);
        mask.setDirection(MaskRevealView.Direction.LEFT_TO_RIGHT);
        if (swap && outgoing != null) {
            outgoing.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            outgoing.setClickable(false);
            outgoing.setFocusable(false);
            outgoing.setTag("hero-outgoing");
            root.addView(outgoing, new FrameLayout.LayoutParams(-1, -1));
        }
        int h = fillHeight ? -1 : -2;
        mask.addView(incoming, new FrameLayout.LayoutParams(-1, h));
        root.addView(mask, new FrameLayout.LayoutParams(-1, h));
        mask.setFraction(swap ? 0f : 1f);
        return new Stack(root, mask);
    }

    /** Outgoing hero photo layer from an existing drawable res. */
    static View outgoingPhoto(Context context, int photoRes, int groundRgb) {
        if (photoRes == 0) return null;
        FrameLayout layer = new FrameLayout(context);
        ImageView image = new ImageView(context);
        // Graded at the source: neither Home nor Learn post-hoc
        // grades the outgoing layer, so a raw decode would flash
        // one ungraded green frame under the mask.
        PhotoPanel.gradedPhoto(image, photoRes,
                PhotoDecode.HERO_W, PhotoDecode.HERO_H);
        image.setContentDescription(null);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        layer.addView(image, new FrameLayout.LayoutParams(-1, -1));
        layer.addView(HeroState.scrimView(context, groundRgb, true),
                new FrameLayout.LayoutParams(-1, -1));
        return layer;
    }

    /** Drop the outgoing layer once the mask has fully uncovered.
     *  Anchored overlays added above the mask (settled occluder,
     *  CTA pill) are not outgoing layers and survive settle. */
    static void settle(Stack stack) {
        if (stack == null) return;
        stack.mask.setFraction(1f);
        for (int i = stack.root.getChildCount() - 1; i >= 0; i--) {
            View child = stack.root.getChildAt(i);
            if ("hero-outgoing".equals(child.getTag())) {
                stack.root.removeView(child);
            }
        }
    }
}
