package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Rect;

/**
 * Reader shared-element expand: pure geometry + state for the Netflix
 * cover -> reader surface transition (Inside Run redesign, Lane A).
 *
 * Measured inner-viewport Netflix beat (20 Dec 2026 re-measure):
 * expand 1.0s fast-attack ease-out, focused cover widens at
 * near-constant height with the subject scale held and the crop
 * widening, neighbours compressed/dim and exiting in the first
 * ~200ms, chrome gone in the gallery. Total tap-to-settle is
 * {@link MotionTokens#READER_EXPAND_MS} (1000ms).
 *
 * The reference reverse is NOT an exact reverse (gallery -> black ->
 * strip rebuilds staggered, different poster focused ~7-10s). The pilot
 * spec requires the stricter behaviour, so Back here reverses the exact
 * path to the tapped cover and restores strip selection/scroll and the
 * Learn page scroll; that deliberate deviation is recorded in
 * READER-EXPAND-REPORT.md, not claimed as reference-identical.
 */
final class ReaderExpand {

    /** Fraction of the expand at which the page swap happens under the
     *  overlay: neighbours have exited, the overlay is near reader width,
     *  and the remaining travel settles onto the real opener bounds. */
    static final float SWAP_FRACTION = 0.55f;

    /** Eased expand fraction by which neighbours have fully exited:
     *  0.36 is easeOutQuad(200/1000), i.e. exit completes at 200ms of
     *  the 1000ms beat, before the poster widens past the swap. */
    static final float NEIGHBOUR_EXIT_FRACTION = 0.36f;

    /** Neighbour travel as a fraction of cover width: halved from 0.38.
     *  The reference neighbours fade near in place while the selected
     *  poster widens; large sideways travel read as the strip sliding. */
    static final float NEIGHBOUR_DISPLACEMENT = 0.19f;

    enum State {
        IDLE,
        /** Overlay growing over the still-visible library strip. */
        EXPANDING_LIBRARY,
        /** Page swapped; overlay settling onto the reader opener. */
        EXPANDING_READER,
        /** Settled in the reader; Back can reverse the exact path. */
        SETTLED_READER,
        /** Overlay shrinking over the reader, swap to Learn pending/done. */
        REVERSING,
        /** Back during the library phase: shrinking back onto the cover. */
        CANCELLING
    }

    /** What the overlay draws: the tapped cover, photo or typographic.
     *  A null bitmap is the flagged-photo track case; the overlay then
     *  expands the typographic surface (giant number/title) and never
     *  substitutes another photo. */
    static final class Snapshot {
        final Bitmap bitmap;
        final int num;
        final String title;
        final String subtitle;
        final String progressLabel;
        final float progressFraction;

        Snapshot(Bitmap bitmap, int num, String title, String subtitle,
                 String progressLabel, float progressFraction) {
            this.bitmap = bitmap;
            this.num = num;
            this.title = title == null ? "" : title;
            this.subtitle = subtitle == null ? "" : subtitle;
            this.progressLabel = progressLabel == null ? "" : progressLabel;
            this.progressFraction = MotionTokens.clamp01(progressFraction);
        }

        boolean photo() { return bitmap != null && !bitmap.isRecycled(); }

        /** Real neighbouring covers for the Netflix gallery scatter:
         *  the strip covers either side of the tapped one (existing
         *  photos or typographic surfaces), never copies of the
         *  tapped cover. Runtime-only, like the bitmap itself. */
        java.util.List<Related> related = java.util.Collections.emptyList();
    }

    /** One gallery-scatter still: a real neighbouring cover. */
    static final class Related {
        final Bitmap bitmap;
        final int num;
        final String label;
        Related(Bitmap bitmap, int num, String label) {
            this.bitmap = bitmap; this.num = num;
            this.label = label == null ? "" : label;
        }
        boolean photo() { return bitmap != null && !bitmap.isRecycled(); }
    }

    // -- Netflix gallery scatter (3.3-5.4s: selected image large,
    // related stills scattered at varied scale) --
    // In the portrait reader the scatter is the tail of the expand:
    // after the page swap the real neighbouring covers scatter around
    // the settling opener at varied scale/rotation, then occlude out
    // as the reader copy arrives, so the settled frame is the real
    // reader page with no duplicate gallery layer left on top.

    /** Gallery amount for an eased expand fraction: 0 until the swap,
     *  rising through the settle tail. */
    static float galleryFraction(float expandFraction) {
        return MotionTokens.easeOutQuad(MotionTokens.clamp01(
                (expandFraction - SWAP_FRACTION) / (1f - SWAP_FRACTION)));
    }

    /** Scatter opacity: plateau, not sine. Full alpha through the
     *  hold (gallery amount 0.5..0.85, which includes the 0.80 hold
     *  fraction), easing in before and out to the settled reader
     *  frame. The old sin(pi g) held the scatter at 58% alpha. */
    static float galleryAlpha(float expandFraction) {
        float g = galleryFraction(expandFraction);
        if (g < 0.5f) return MotionTokens.easeOutQuad(g / 0.5f);
        if (g > 0.85f) return 1f - MotionTokens.easeOutQuad((g - 0.85f) / 0.15f);
        return 1f;
    }
    /** Netflix gallery timeline, expand-start to gallery-end 3.7s:
     *  expand 1.0s fast-attack ease-out to 0.80 (fraction 0.462 at
     *  350ms), gallery-enter gap 0.6s at 0.80 with the selected
     *  image alone (scatter amount 0), gallery hold 2.1s scattered
     *  stills, settle 0.80->1 ease-out over the final settleMs of
     *  the hold (total 3700ms, not 3300 + a missing gap). The
     *  settle is 450ms of that hold, not 200: the selected still
     *  regrows from its gallery size to the opener while the
     *  scatter and backdrop leave, and 200ms made that a punch-in.
     *  Durations are caller-scaled (animator scale). Reverse: none. */
    static final float GALLERY_HOLD_FRACTION = 0.80f;

    /** Cover-copy occlusion amount (0 visible, 1 fully occluded)
     *  for a forward expand fraction. Plain expand occludes past
     *  the swap point to settle. A gallery journey freezes the
     *  fraction at the 0.80 plateau for the enter gap + 2.1s hold,
     *  so occluding to 1.0 would freeze the feather edge at 44% of
     *  the surface width, title/subtitle cut mid-glyph for the
     *  whole hold (run-867 gallery t1500/t2500). Gallery copy
     *  therefore occludes completely by the plateau: the selected
     *  image holds clean among the scatter stills, and the settled
     *  title lands at fraction 1. */
    static float coverCopyExit(float e, boolean galleryJourney) {
        float end = galleryJourney ? GALLERY_HOLD_FRACTION : 1f;
        return MotionTokens.clamp01((e - SWAP_FRACTION)
                / (end - SWAP_FRACTION));
    }
    static final int GALLERY_SETTLE_MS = 450;

    /** Gallery backdrop at full amount: fully opaque near-black.
     *  The reference gallery sits on clean near-black (measured
     *  inner viewport ~#111, no underlay copy at all). The old
     *  0.62 scrim left the reader headline and scenario copy
     *  half-readable under the scatter (run-888 t2500), and the
     *  0.94 that replaced it still bled: 6% of white display
     *  type is ~14/255 grey on black, so at t2500 (run-931) the
     *  reader's serif headline, the tactics board and the
     *  scenario sentence ("through with one pass") stayed
     *  readable as ghost layers behind the stills. Any alpha
     *  below 1 keeps large bright underlay type legible, so the
     *  backdrop is opaque #111111 instead: the near-black comes
     *  from the colour, not from a translucent scrim, and the
     *  underlay residual is exactly zero. It still ramps in and
     *  out with galleryBackdropAmount, so expand, enter gap and
     *  settle keep their crossfade; only the plateau is clean. */
    static final float GALLERY_BACKDROP_ALPHA = 1f;

    /** Backdrop amount (0..1) for a gallery journey: ramps in
     *  from the page swap to the hold plateau, so the reader
     *  underlay is already gone during the enter gap (selected
     *  image alone on black, as in the reference), holds through
     *  the scatter, then leaves with the scatter amount during
     *  the settle so the reader returns under the regrowing
     *  opener. Plain expands and the Back reverse get none. */
    static float galleryBackdropAmount(float expandFraction,
                                       float scatterAmount,
                                       boolean galleryJourney) {
        if (!galleryJourney) return 0f;
        float rampIn = MotionTokens.clamp01(
                (expandFraction - SWAP_FRACTION)
                        / (GALLERY_HOLD_FRACTION - SWAP_FRACTION));
        if (expandFraction <= GALLERY_HOLD_FRACTION) return rampIn;
        return Math.min(rampIn, MotionTokens.clamp01(scatterAmount));
    }
    static long galleryTotalMs(long expandMs, long enterMs, long holdMs) {
        return expandMs + enterMs + holdMs;
    }
    static float galleryHoldFraction(long elapsedMs, long expandMs,
                                     long enterMs, long holdMs,
                                     long settleMs) {
        if (expandMs <= 0) return 1f;
        if (elapsedMs < expandMs)
            return GALLERY_HOLD_FRACTION * MotionTokens.easeOutQuad(
                    MotionTokens.clamp01(elapsedMs / (float) expandMs));
        long t = elapsedMs - expandMs - enterMs;
        if (t < 0) return GALLERY_HOLD_FRACTION; // enter gap
        long settleStart = Math.max(0, holdMs - settleMs);
        if (t < settleStart) return GALLERY_HOLD_FRACTION;
        if (settleMs <= 0) return 1f;
        return GALLERY_HOLD_FRACTION + (1f - GALLERY_HOLD_FRACTION)
                * MotionTokens.easeOutQuad(MotionTokens.clamp01(
                        (t - settleStart) / (float) settleMs));
    }
    static float galleryHoldFraction(long elapsedMs, long expandMs,
                                     long holdMs, long settleMs) {
        return galleryHoldFraction(elapsedMs, expandMs, 0, holdMs, settleMs);
    }
    static float galleryHoldFraction(long elapsedMs, long expandMs) {
        return galleryHoldFraction(elapsedMs, expandMs,
                MotionTokens.GALLERY_ENTER_MS,
                MotionTokens.GALLERY_HOLD_MS, GALLERY_SETTLE_MS);
    }
    /** Scatter amount over the gallery timeline: 0 through expand +
     *  enter gap (selected image alone), ease-in over the first
     *  600ms of the hold, plateau, ease-out with the settle tail.
     *  600ms, not 350: the selected still morphs from the wide
     *  plateau rect to its large-left poster rect while the
     *  related stills fan out staggered (scatterLocalAmount);
     *  at 350ms that read as a punch-shrink, where the reference
     *  gallery expansion occupies ~1s. Plateau is still 1.5s of
     *  the 2.1s hold. */
    static float galleryScatterAmount(long elapsedMs, long expandMs,
                                      long enterMs, long holdMs,
                                      long settleMs) {
        long t = elapsedMs - expandMs - enterMs;
        if (t < 0) return 0f;
        long settleStart = Math.max(0, holdMs - settleMs);
        if (t >= settleStart) {
            if (settleMs <= 0) return 0f;
            return 1f - MotionTokens.easeOutQuad(MotionTokens.clamp01(
                    (t - settleStart) / (float) settleMs));
        }
        return MotionTokens.easeOutQuad(
                MotionTokens.clamp01(t / 600f));
    }

    // Scatter slots as fractions of the host: {centreX, centreY,
    // width, rotationDeg}. Reference gallery grammar: selected
    // image LARGE at left, related stills scattered at varied
    // scale to its right and below, title centred between them
    // (galleryTitleRect, centre 0.56H). The previous ring put
    // five tilted, captioned stills on all sides of a selected
    // still shrunk to 27%W -- a scrapbook ring, not the
    // reference hierarchy: nothing was the one bright element.
    // Four stills now, near-upright (tilt <=2deg; the old
    // 3-6deg read as decoration), no captions (host draws clean
    // stills; labels live in the strip and reader). On
    // 411x891dp: selected x16-206/y106-401, slots x234-382/
    // y61-292, x282-376/y296-444, x39-159/y633-819, x222-354/
    // y636-842; title zone y459-548. No slot enters the title
    // rect or the selected rect, and every still is on-canvas
    // with black breathing room on all sides.
    // Cycle 3 (renders-943): slots enlarged ~2%W and pushed to
    // the frame's vertical extremes -- the hold left ~6%H dead
    // black above the top stills and ~9%H below the bottom pair.
    // Bottom pair now ends ~5%H from the foot, top slot starts
    // ~7%H down; title zone and selected rect stay clear.
    // Cycle 4 (renders-950): slot 0 centre 0.205H -> 0.198H
    // lifts the top still into the dead title band; it still
    // clears slot 1 below and the selected still left.
    // Cycle 5 (renders-978, measured): the hold was 60.7%
    // near-black -- 6.7%H empty above the top stills, title
    // stranded at 55-61%H with a 10%H void below it, 5.3%H
    // empty at the foot; posters covered only ~37% of frame.
    // Every still grows ~3-4%W and the bottom pair rises, so
    // posters cover ~51% of frame and the title zone (below)
    // sits in the one remaining band between the pairs. On
    // 411x891dp: selected x10-212/y83-398, slots x222-386/
    // y36-293, x269-380/y301-474, x29-164/y607-819,
    // x218-366/y610-841; title zone y486-570. No overlaps.
    // Cycle 6 (post-CI987 render: near-black 50.4%, Netflix 7;
    // hierarchy rested on the 0.18 dim alone -- selected rim
    // alpha 38 vs scatter 30 was near-identical -- and the top
    // band was 36dp, the foot band 49dp): selected grows to
    // 52%W and lifts, slot 0 lifts into the top band, slot 1
    // and the bottom pair grow and sink to the foot, so
    // posters cover ~58% of frame (was ~51%) with no slot
    // approaching the selected width (52 vs 40%W). On
    // 411x891dp: selected x9-223/y60-394, slots x231-396/
    // y21-278, x259-382/y291-484, x23-171/y619-851,
    // x212-372/y614-865; title zone y495-584. On 320x694dp
    // (same aspect): selected x7-173/y47-307, slots
    // x180-308/y17-217, x202-298/y227-377, x18-133/y483-663,
    // x165-290/y479-674; title y385-455. No rect overlaps at
    // either size; the tightest gap (selected/slot 0) is
    // 8dp/7dp, clearing slot 0's 2deg rotation bbox (~4dp).
    // Cycle 7 (video check 22 Dec: gallery 47.0% near-black,
    // 50-70%H bands 87-92% near-black -- a title void under the
    // selected still -- and slot 1's label ellipsised to
    // "04 - Player Develop..."): every still grows again and
    // slot 1 widens to 34%W so its label wraps whole (host).
    // Selected 54%W centred (0.29W, 0.265H); title zone centred
    // on 0.50W (below). On 411x891dp: selected x8-230/y63-410,
    // slots x245-405/y15-266, x240-380/y274-493,
    // x14-179/y593-850, x208-380/y591-861; title y497-581.
    // Poster coverage ~58% -> ~65% of frame; no overlaps
    // (tightest gaps: slot0/slot1 8dp, slot1/title 4dp,
    // selected/slot1 10dp, clearing the 2deg rotation bbox).
    // 320x694dp scales identically (same aspect).
    static final float SELECTED_CX = 0.29f;
    static final float SELECTED_CY = 0.265f;
    static final float SELECTED_W = 0.54f;
    private static final float[][] SCATTER_SLOTS = {
            {0.79f, 0.157f, 0.39f, 2f},
            {0.755f, 0.43f, 0.34f, -2f},
            {0.235f, 0.81f, 0.40f, -2f},
            {0.715f, 0.815f, 0.42f, 2f},
    };

    /** Scatter dim over neighbour stills (cycle 6: 0.18 read
     *  flat against the enlarged slot 0; labels stay full
     *  alpha so neighbours remain named, not muddy). */
    static final float SCATTER_DIM = 0.28f;
    /** Selected rim alpha: the one bright edge in the gallery
     *  (cycle 6; was 38, indistinguishable from scatter 30). */
    static final int SELECTED_RIM_ALPHA = 150;
    /** Scatter rim alpha: a hairline only, a step behind. */
    static final int SCATTER_RIM_ALPHA = 22;

    /** Centred title zone during the gallery hold: the reference
     *  gallery rings stills around a centred title on black, it
     *  does not leave the centre empty under a hero still. Title
     *  type sits in this rect (centre 0.50W, 0.605H -- cycle 6
     *  shifted it to 0.46W toward the selected still, which read
     *  off-centre in the video check with empty black right of
     *  the subtitle; cycle 7 centres it and widens the zone to
     *  0.86W so long titles wrap less, while the host's gold
     *  tick on the selected centre line still names the still).
     *  Scatter slots and the selected still keep out of it. */
    static Rect galleryTitleRect(int hostWidth, int hostHeight) {
        if (hostWidth <= 0 || hostHeight <= 0) return new Rect();
        return new Rect(Math.round(0.07f * hostWidth),
                Math.round(0.558f * hostHeight),
                Math.round(0.93f * hostWidth),
                Math.round(0.652f * hostHeight));
    }

    /** Selected still's rect during the gallery hold. Reference:
     *  the selected image stays LARGE at left while related
     *  stills scatter right and the title sits centre. Portrait
     *  adaptation: as the scatter enters, the selected surface
     *  morphs from its wide plateau rect (84%W, aspect ~1.07 on
     *  411dp) to a 54%W vertical poster (cover aspect 0.64,
     *  222x347dp, cycle 7) centred at (SELECTED_CX, SELECTED_CY) --
     *  largest, brightest still (rim/dim in the host), clear
     *  of the title zone below and the
     *  right-hand scatter. Width and height interpolate
     *  independently (aspect morph); the host crops the bitmap
     *  to the drawn rect (cropRect) so the subject is never
     *  stretched. It regrows to the exact opener rect as the
     *  scatter leaves in the settle, so the landing is
     *  unchanged. Scatter 0 returns the rect untouched. */
    static Rect gallerySelectedRect(Rect r, int hostWidth,
                                    int hostHeight, float scatter) {
        if (r == null || r.width() <= 0 || r.height() <= 0
                || hostWidth <= 0 || hostHeight <= 0) {
            return r == null ? new Rect() : new Rect(r);
        }
        float f = MotionTokens.clamp01(scatter);
        if (f <= 0f) return new Rect(r);
        float endW = SELECTED_W * hostWidth;
        float w = r.width() + (endW - r.width()) * f;
        float endH = endW / CoverStripView.COVER_ASPECT;
        float h = r.height() + (endH - r.height()) * f;
        float cx = r.centerX() + (SELECTED_CX * hostWidth - r.centerX()) * f;
        float cy = r.centerY() + (SELECTED_CY * hostHeight - r.centerY()) * f;
        return new Rect(Math.round(cx - w / 2f), Math.round(cy - h / 2f),
                Math.round(cx + w / 2f), Math.round(cy + h / 2f));
    }

    static int scatterSlotCount() { return SCATTER_SLOTS.length; }

    /** Per-slot scatter amount: stills arrive staggered, slot 0
     *  first, each offset by 8% of the enter, all settled at
     *  g=1; on the settle exit the last in leaves first. The
     *  old single amount moved every still in lockstep, which
     *  read as one rigid layer sliding, not a scatter. */
    static float scatterLocalAmount(int i, float g) {
        int idx = Math.max(0, Math.min(SCATTER_SLOTS.length - 1, i));
        float span = 1f - 0.08f * (SCATTER_SLOTS.length - 1);
        return MotionTokens.clamp01(
                (MotionTokens.clamp01(g) - 0.08f * idx) / span);
    }

    /** Centred gallery title alpha: arrives after the stills
     *  have mostly landed and leaves before them, so the title
     *  is the last thing the eye is given, on settled black. */
    static float galleryTitleAlpha(float g) {
        return MotionTokens.easeOutQuad(MotionTokens.clamp01(
                (MotionTokens.clamp01(g) - 0.35f) / 0.65f));
    }

    /**
     * Scatter rect for slot {@code i} at gallery amount {@code g}:
     * stills fan out from behind the selected still (its gallery
     * centre, small) into their slots at the vertical-cover
     * aspect, staggered by {@link #scatterLocalAmount}. The old
     * start flew every still in from the frame edges at strip
     * height -- strip grammar, not gallery grammar. Rect is
     * unrotated; rotation is {@link #scatterRotation}.
     */
    static Rect scatterRect(int i, int hostWidth, int hostHeight, float g) {
        float[] slot = SCATTER_SLOTS[Math.max(0,
                Math.min(SCATTER_SLOTS.length - 1, i))];
        float f = scatterLocalAmount(i, g);
        // Start: tucked behind the selected still, near-invisible
        // (host alpha follows the same local amount).
        float startCx = SELECTED_CX * hostWidth;
        float startCy = SELECTED_CY * hostHeight;
        float startW = 0.14f * hostWidth;
        float endCx = slot[0] * hostWidth;
        float endCy = slot[1] * hostHeight;
        float endW = slot[2] * hostWidth;
        float cx = startCx + (endCx - startCx) * f;
        float cy = startCy + (endCy - startCy) * f;
        float w = startW + (endW - startW) * f;
        float h = w / CoverStripView.COVER_ASPECT;
        return new Rect(Math.round(cx - w / 2f), Math.round(cy - h / 2f),
                Math.round(cx + w / 2f), Math.round(cy + h / 2f));
    }

    /** Scatter tilt for slot {@code i}, settling in with the gallery. */
    static float scatterRotation(int i, float g) {
        float[] slot = SCATTER_SLOTS[Math.max(0,
                Math.min(SCATTER_SLOTS.length - 1, i))];
        return slot[3] * scatterLocalAmount(i, g);
    }

    private ReaderExpand() {}

    /** Bounds at eased fraction {@code e} (0 = exact cover, 1 = reader). */
    static Rect interpolate(Rect from, Rect to, float e) {
        float f = MotionTokens.clamp01(e);
        return new Rect(
                Math.round(from.left + (to.left - from.left) * f),
                Math.round(from.top + (to.top - from.top) * f),
                Math.round(from.right + (to.right - from.right) * f),
                Math.round(from.bottom + (to.bottom - from.bottom) * f));
    }

    /** Centre-crop scale that fills {@code rect} from a bitmap of the
     *  given size; the same rule CoverStripView and the reader opener's
     *  CENTER_CROP ImageView use, so both ends match their surfaces. */
    static float cropScale(Rect rect, int bitmapWidth, int bitmapHeight) {
        if (rect == null || bitmapWidth <= 0 || bitmapHeight <= 0) return 1f;
        return Math.max((float) rect.width() / bitmapWidth,
                (float) rect.height() / bitmapHeight);
    }

    /**
     * Bitmap scale at eased fraction {@code e}: geometric interpolation
     * between the cover crop scale and the reader crop scale. Geometric
     * (not linear) keeps the subject's apparent growth rate even, and
     * because the cover is portrait and the opener is landscape-ish the
     * scale changes little while the crop widens sideways — the Netflix
     * widen-not-zoom grammar — instead of a centre-zoom.
     */
    static float scaleAt(Rect from, Rect to, int bitmapWidth, int bitmapHeight, float e) {
        float a = cropScale(from, bitmapWidth, bitmapHeight);
        float b = cropScale(to, bitmapWidth, bitmapHeight);
        if (a <= 0f || b <= 0f) return Math.max(a, b);
        return (float) Math.exp(Math.log(a) + (Math.log(b) - Math.log(a))
                * MotionTokens.clamp01(e));
    }

    /** Centre-crop source rect for drawing into {@code draw} at
     *  subject {@code scale}: crop aspect always equals the drawn
     *  rect's aspect, clamped inside the bitmap, so an aspect
     *  morph (gallery selected still) narrows/widens the crop
     *  instead of stretching the subject. At scatter 0 the drawn
     *  rect is the plateau rect and this is the old crop. */
    static Rect cropRect(Rect draw, int bitmapWidth,
                         int bitmapHeight, float scale) {
        if (draw == null || bitmapWidth <= 0 || bitmapHeight <= 0
                || draw.width() <= 0 || draw.height() <= 0) {
            return new Rect(0, 0, Math.max(0, bitmapWidth),
                    Math.max(0, bitmapHeight));
        }
        float s = scale > 0f ? scale : cropScale(draw,
                bitmapWidth, bitmapHeight);
        float cropW = Math.min(bitmapWidth, draw.width() / s);
        float cropH = cropW * draw.height() / (float) draw.width();
        if (cropH > bitmapHeight) {
            cropH = bitmapHeight;
            cropW = cropH * draw.width() / (float) draw.height();
        }
        int w = Math.max(1, Math.round(cropW));
        int h = Math.max(1, Math.round(cropH));
        int left = (bitmapWidth - w) / 2;
        int top = (bitmapHeight - h) / 2;
        return new Rect(left, top, left + w, top + h);
    }

    /**
     * Predicted reader-opener rect (screen coordinates) before the page
     * swap: full body content width at the top of the scroll viewport,
     * height held at the cover height (Netflix height-constant widen).
     * The real opener bounds replace this at the swap via retarget, so a
     * prediction error only changes the last part of the travel, never
     * the settled frame.
     */
    static Rect predictedReaderRect(int viewportLeft, int viewportTop,
                                    int contentWidth, int coverHeight) {
        int w = Math.max(1, contentWidth);
        int h = Math.max(1, coverHeight);
        return new Rect(viewportLeft, viewportTop, viewportLeft + w, viewportTop + h);
    }

    /** True when the expand has travelled far enough to swap pages. */
    static boolean shouldSwap(float fraction) {
        return fraction >= SWAP_FRACTION;
    }

    /**
     * Neighbour exit amount for a raw expand fraction (0 = settled
     * strip, 1 = cover fully reader): ease-out over the first
     * {@link #NEIGHBOUR_EXIT_FRACTION} of travel, then held at 1.
     * The curve is easeOutQuad, not quint: run-859 renders showed the
     * quint exit was over 90% spent by half its window, so neighbours
     * had vanished by t=50ms and the strip sequence read frozen from
     * t050 on. The reference exit occupies the first ~200ms; quad
     * spreads the travel/fade across that whole window (about 25% at
     * t25, 47% at t50, 78% at t100, done at t200) and still completes
     * well before the swap fraction. The same curve on the way back
     * means neighbours return only in the last part of the reverse
     * and land with the cover, never popping in beside a still-large
     * reader surface. Fraction here is the eased bounds fraction
     * (single ease, animator-owned).
     */
    static float neighbourExit(float expandFraction) {
        return MotionTokens.easeOutQuad(MotionTokens.clamp01(
                expandFraction / NEIGHBOUR_EXIT_FRACTION));
    }

    /** Neighbour displacement/fade fraction for the strip in a given
     *  state; {@code fraction} is the raw expand amount (reverse passes
     *  1 - animatorFraction, so the exit curve runs backwards). */
    static float neighbourFraction(State state, float fraction) {
        switch (state) {
            case EXPANDING_LIBRARY:
            case EXPANDING_READER:
            case SETTLED_READER:
            case REVERSING:
            case CANCELLING:
                return neighbourExit(fraction);
            default:
                return 0f;
        }
    }

    /** Duration for reversing from a partial fraction: proportional, so
     *  a rapid Back mid-expand does not take the full token to undo a
     *  half-finished move (no snap, no slow-motion rewind). */
    static long reverseDurationMs(long tokenMs, float fraction) {
        if (tokenMs <= 0) return 0L;
        return Math.max(1L, Math.round(tokenMs * MotionTokens.clamp01(fraction)));
    }

    /** A rect is usable as an expand endpoint only if it has area and
     *  intersects the viewport; a stale/off-screen origin falls back to
     *  the instant (settled) navigation instead of animating from
     *  nowhere. */
    static boolean usable(Rect rect, int viewportWidth, int viewportHeight) {
        if (rect == null || rect.width() <= 0 || rect.height() <= 0) return false;
        return rect.right > 0 && rect.bottom > 0
                && rect.left < viewportWidth && rect.top < viewportHeight;
    }
}
