package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.graphics.RectF;
import android.animation.ValueAnimator;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Netflix-style library strip: the focused vertical cover is larger,
 * neighbours are compressed/dim and peek at the edges. Scroll follows the
 * finger, focus translates over PLANETS_CAROUSEL_MS, and expansion originates at the
 * tapped card's exact bounds (see {@link #boundsOf}) so the same crop becomes
 * the detail surface. Focus index and scroll offset are restorable state.
 * Covers are existing Trequo photos only, decoded by AssetPhoto at display size.
 * A cover whose track has no approved learning photo (bitmap null) is drawn
 * typographically — giant track number, title, progress on the raised surface —
 * mirroring how those tracks open in the library; no substitute photo is used.
 * Photo covers are centre-cropped (never stretched), with the title over a
 * bottom scrim so the same crop can expand into the reader hero.
 */
final class CoverStripView extends View {
    interface Listener {
        void onCoverFocused(int index);
        void onCoverTapped(int index, Rect bounds);
    }

    static final class Cover {
        /** Track id (the cover's identity; restored selection matches on it). */
        final String id;
        /** Lesson a tap opens, or null when locked/finished (expand track). */
        final String lessonId;
        final Bitmap bitmap;
        /** Short visible peek/gallery label, never the TalkBack sentence. */
        final String label;
        /** Full TalkBack description (progress, next lesson). */
        final String description;
        final int num;
        final String title;
        final String subtitle;
        final String progressLabel;
        final float progressFraction;
        Cover(String id, String lessonId, Bitmap bitmap, String label, int num,
              String title, String subtitle, String progressLabel, float progressFraction) {
            this(id, lessonId, bitmap, label, label, num, title, subtitle,
                    progressLabel, progressFraction);
        }
        Cover(String id, String lessonId, Bitmap bitmap, String label,
              String description, int num, String title, String subtitle,
              String progressLabel, float progressFraction) {
            this.id = id; this.lessonId = lessonId; this.bitmap = bitmap;
            this.label = label == null ? "" : label;
            this.description = description == null || description.isEmpty()
                    ? this.label : description;
            this.num = num; this.title = title == null ? "" : title;
            this.subtitle = subtitle == null ? "" : subtitle;
            this.progressLabel = progressLabel == null ? "" : progressLabel;
            this.progressFraction = MotionTokens.clamp01(progressFraction);
        }
        Cover(String id, Bitmap bitmap, String label) {
            this(id, null, bitmap, label, 0, label, "", "", 0f);
        }
    }

    private final List<Cover> covers = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final int[] WRAP_SIDES = {-1, 1};
    private final RectF dst = new RectF();
    private final Rect src = new Rect();
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private float scrollPx = 0f;      // finger-tracked, in cover units * coverWidth
    private int focusedIndex = 0;
    private float downX, lastX;
    private boolean dragging = false;
    private Listener listener;
    private ValueAnimator settleAnim;
    private float expandFraction = 0f; // neighbours move aside during expand
    private boolean focusedCoverHidden = false; // overlay owns the focused cover
    private float focusBlend = 1f;     // animated focus scale, not a snap

    CoverStripView(Context context) {
        super(context);
        setFocusable(true);
        setContentDescription(getContext().getString(R.string.cd_library_covers));
    }

    void setListener(Listener l) { listener = l; }

    void setCovers(List<Cover> next, int focusIndex, int scrollOffsetPx) {
        covers.clear();
        if (next != null) covers.addAll(next);
        focusedIndex = clampIndex(focusIndex);
        scrollPx = scrollOffsetPx;
        updateDescription();
        invalidate();
    }

    Cover coverAt(int index) {
        return index < 0 || index >= covers.size() ? null : covers.get(index);
    }

    /** Exact bounds of a cover in screen coordinates (shared-element origin). */
    Rect boundsOnScreenOf(int index) {
        Rect r = boundsOf(index);
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        r.offset(loc[0], loc[1]);
        return r;
    }

    int focusedIndex() { return focusedIndex; }
    int scrollOffsetPx() { return Math.round(scrollPx); }
    int coverCount() { return covers.size(); }

    /** Netflix expand: neighbours displaced outward and dimmed out as the
     *  focused cover becomes the reader (reference neighbours exit, they do
     *  not stay as a dim peek behind the detail surface). The raw expand
     *  fraction is remapped through ReaderExpand.neighbourExit so the
     *  exit completes in the first 200ms instead of lingering beside
     *  the widening cover for the full 1000ms. */
    void setExpandFraction(float f) { expandFraction = MotionTokens.clamp01(f); invalidate(); }
    private float neighbourExit() { return ReaderExpand.neighbourExit(expandFraction); }
    float expandFraction() { return expandFraction; }

    /** While SharedElementHost draws the focused cover, the strip must not
     *  draw it too (single bitmap owner, no duplicate image). Bounds and
     *  hit-testing are unchanged; only the paint is suppressed. */
    void setFocusedCoverHidden(boolean hidden) {
        focusedCoverHidden = hidden;
        invalidate();
    }
    boolean focusedCoverHidden() { return focusedCoverHidden; }

    void restoreScroll(int index, int offsetPx) {
        focusedIndex = clampIndex(index);
        scrollPx = offsetPx;
        invalidate();
    }

    private int clampIndex(int i) {
        if (covers.isEmpty()) return 0;
        return Math.max(0, Math.min(covers.size() - 1, i));
    }

    // Vertical Netflix poster with a real neighbour gap. Focused
    // cover is aspect-locked vertical (w/h 0.64) at 0.92 of the
    // strip height, width capped at 76%W: on a 390dp-wide phone
    // the strip is 503dp and the cover 296x463dp (76.0%W, 54.9%
    // of 844dp screen height vs Netflix focused height 55%H --
    // the old 0.70 aspect drew 423dp = 50.2%H, -4.8pp; height is
    // recovered through aspect, not width, so both 9.5%W peeks
    // survive). Neighbours scale to 0.82 and sit a full
    // 2.5%W gap clear, so 9.5%W of dim, labelled neighbour is
    // visible each side (Netflix neighbours 9-10%W dim; the old
    // 0.72/430 geometry peeked 12.0%W, +2-3pp over).
    static final float COVER_WIDTH_FRACTION = 0.76f;
    static final float COVER_HEIGHT_FRACTION = 0.92f;
    static final float COVER_ASPECT = 0.64f; // width / height, vertical
    static final float NEIGHBOUR_SCALE = 0.82f;
    static final float GAP_FRACTION = 0.025f;
    // Dim neighbour image (Netflix); the vertical label is drawn at
    // full alpha over it, so dimming never costs label legibility.
    static final int NEIGHBOUR_ALPHA = 150;
    static final int NEIGHBOUR_LABEL_ALPHA = 255;
    // Spine (vertical peek label) fade-in start, in centre-distance
    // step units. Run-867 carousel t500 measured the spine as ghost
    // text over the incoming selected photo: at dist ~0.2 the old
    // linear alpha still drew it at ~51/255, centred on the visible
    // photo and duplicating the horizontal title below. The spine
    // is neighbour-peek grammar, so it only fades in over the last
    // part of the travel into the peek slot; settled neighbours
    // (dist 1) keep the full-alpha label.
    static final float SPINE_FADE_START = 0.65f;
    /** Spine label alpha by centre distance (0 focused/in transit,
     *  NEIGHBOUR_LABEL_ALPHA settled peek), scaled by neighbour
     *  exit on expand. Pure. */
    static int spineLabelAlpha(float dist, float neighbourExit) {
        float t = Math.max(0f, Math.min(1f,
                (dist - SPINE_FADE_START) / (1f - SPINE_FADE_START)));
        return Math.round(NEIGHBOUR_LABEL_ALPHA * t
                * (1f - Math.max(0f, Math.min(1f, neighbourExit))));
    }

    /** Focused cover width for a strip of the given size, px. */
    static float coverWidthPx(float stripWidth, float stripHeight) {
        return Math.min(stripWidth * COVER_WIDTH_FRACTION,
                stripHeight * COVER_HEIGHT_FRACTION * COVER_ASPECT);
    }
    /** Focused cover height: aspect-locked, never landscape. */
    static float coverHeightPx(float stripWidth, float stripHeight) {
        return coverWidthPx(stripWidth, stripHeight) / COVER_ASPECT;
    }
    /** Strip height for a measured width: cover is COVER_WIDTH_FRACTION
     *  of the width and COVER_HEIGHT_FRACTION of this height, so the
     *  0.76W cover / 9.5%W peek grammar holds at the width the strip
     *  is actually laid out at (503dp at 390dp wide). */
    static float stripHeightPx(float stripWidth) {
        return stripWidth * COVER_WIDTH_FRACTION
                / (COVER_ASPECT * COVER_HEIGHT_FRACTION);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        // Height derives from the measured width, not the display
        // width the caller guessed before layout: sizing from the
        // display broke the fractions whenever the laid-out width
        // differed (split-screen, resized window, capture layout),
        // cap-binding the cover and inflating the peek. A parent
        // height cap still wins via resolveSize.
        int desiredHeight = width > 0
                ? (int) Math.ceil(stripHeightPx(width))
                : getSuggestedMinimumHeight();
        setMeasuredDimension(resolveSize(width, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec));
    }
    /** Centre-to-centre step: half focused + half neighbour + gap. */
    static float stepPx(float stripWidth, float stripHeight) {
        float w = coverWidthPx(stripWidth, stripHeight);
        return w / 2f + w * NEIGHBOUR_SCALE / 2f
                + stripWidth * GAP_FRACTION;
    }
    /** Visible gap between focused and neighbour edges, px. */
    static float gapPx(float stripWidth, float stripHeight) {
        return stripWidth * GAP_FRACTION;
    }
    /** Visible neighbour width inside the strip edge, px. */
    static float peekPx(float stripWidth, float stripHeight) {
        float w = coverWidthPx(stripWidth, stripHeight);
        float innerEdge = stepPx(stripWidth, stripHeight)
                - w * NEIGHBOUR_SCALE / 2f;
        return stripWidth / 2f - innerEdge;
    }
    /** Label x: centre of the cover's on-screen (visible) part, px.
     *  Settled neighbour: peek centre (18.5dp at 390dp wide). Pure. */
    static float labelCentreXPx(Rect r, int stripWidth) {
        float visL = Math.max(0f, r.left);
        float visR = Math.min(stripWidth, r.right);
        return (visL + visR) / 2f;
    }
    /** Cover scale by distance from centre: 1 focused, 0.82 neighbour,
     *  continuous through drag/carousel so covers resize as they move. */
    static float scaleAtOffset(float centreOffsetPx, float stepPx) {
        if (stepPx <= 0f) return 1f;
        float d = Math.min(1f, Math.abs(centreOffsetPx) / stepPx);
        return 1f - (1f - NEIGHBOUR_SCALE) * d;
    }
    /** Image alpha by distance from centre: 255 focused, dim neighbour. */
    static int alphaAtOffset(float centreOffsetPx, float stepPx) {
        if (stepPx <= 0f) return 255;
        float d = Math.min(1f, Math.abs(centreOffsetPx) / stepPx);
        return Math.round(255f - (255f - NEIGHBOUR_ALPHA) * d);
    }

    private float coverWidth() { return coverWidthPx(getWidth(), getHeight()); }
    private float coverHeight() { return coverHeightPx(getWidth(), getHeight()); }
    private float step() { return stepPx(getWidth(), getHeight()); }
    private float gap() { return gapPx(getWidth(), getHeight()); }

    /** Exact on-screen bounds of a cover (this view's coordinates), focus scale applied. */
    Rect boundsOf(int index) {
        float w = coverWidth(), h = coverHeight();
        float dir = Math.signum(index - focusedIndex);
        // Whole-layer carousel translate: scrollPx moves every cover
        // together (Planets carousel), scale follows distance from
        // centre so the incoming cover grows as it centres and the
        // outgoing one shrinks/dims into the neighbour slot.
        float offset = (index - focusedIndex) * step() - scrollPx
                + dir * neighbourExit() * w * ReaderExpand.NEIGHBOUR_DISPLACEMENT;
        float centre = getWidth() / 2f + offset;
        float scale = scaleAtOffset(offset, step());
        float cw = w * scale, ch = h * scale;
        float top = (getHeight() - ch) / 2f;
        return new Rect(Math.round(centre - cw / 2f), Math.round(top),
                Math.round(centre + cw / 2f), Math.round(top + ch));
    }

    /** Wrap neighbour at a catalogue end: the real cover from the
     *  other end in the empty peek slot (virtual index -1 or size),
     *  so both peeks are always labelled real covers, never an
     *  empty slot or a faked neighbour. Pure geometry. */
    static int wrapVirtualIndex(int focused, int count, int side) {
        if (count <= 1) return -1;
        if (side < 0 && focused == 0) return -1;
        if (side > 0 && focused == count - 1) return count;
        return Integer.MIN_VALUE;
    }
    static int wrapCoverIndex(int virtual, int count) {
        if (count <= 0) return -1;
        return ((virtual % count) + count) % count;
    }

    /** Bounds of a virtual (wrap) slot, same step/scale grammar. */
    Rect boundsOfVirtual(int virtual) {
        float w = coverWidth(), h = coverHeight();
        float offset = (virtual - focusedIndex) * step() - scrollPx
                + Math.signum(virtual - focusedIndex) * neighbourExit()
                        * w * ReaderExpand.NEIGHBOUR_DISPLACEMENT;
        float centre = getWidth() / 2f + offset;
        float scale = scaleAtOffset(offset, step());
        float cw = w * scale, ch = h * scale;
        float top = (getHeight() - ch) / 2f;
        return new Rect(Math.round(centre - cw / 2f), Math.round(top),
                Math.round(centre + cw / 2f), Math.round(top + ch));
    }

    /** Gallery related order, pure: photographic neighbours first
     *  (nearest first within each class), then typographic ones, over
     *  +/-4 catalogue slots. The old +/-2 order put flat numbered
     *  cards in the first scatter slots whenever the tapped track's
     *  immediate neighbours were flagged-photo tracks, so the
     *  Netflix gallery rendered as placeholders even though real
     *  approved track photos sat one slot further out. Still only
     *  real neighbouring covers; never a copy, never a substitute. */
    static java.util.List<Integer> relatedOrder(int index, int count,
                                                boolean[] photographic) {
        java.util.List<Integer> photo = new ArrayList<>();
        java.util.List<Integer> typo = new ArrayList<>();
        for (int d = 1; d <= 4; d++) {
            for (int i : new int[]{index + d, index - d}) {
                if (i < 0 || i >= count) continue;
                boolean isPhoto = photographic != null && i < photographic.length
                        && photographic[i];
                (isPhoto ? photo : typo).add(i);
            }
        }
        photo.addAll(typo);
        return photo;
    }

    /** Real neighbouring covers for the gallery scatter, photographic first. */
    java.util.List<ReaderExpand.Related> relatedCovers(int index) {
        boolean[] photographic = new boolean[covers.size()];
        for (int i = 0; i < covers.size(); i++) {
            Bitmap b = covers.get(i).bitmap;
            photographic[i] = b != null && !b.isRecycled();
        }
        java.util.List<ReaderExpand.Related> out = new ArrayList<>();
        for (int i : relatedOrder(index, covers.size(), photographic)) {
            Cover c = coverAt(i);
            if (c != null) out.add(new ReaderExpand.Related(c.bitmap, c.num, c.label));
            if (out.size() >= ReaderExpand.scatterSlotCount()) break;
        }
        return out;
    }

    /** Peek-label text size that fits the cover height, pure: shrink
     *  from 11dp toward a 9dp floor instead of overflowing both ends
     *  of the peek. measuredPx is the label width at basePx. */
    static float fittedLabelSizePx(float basePx, float measuredPx,
                                   float maxLengthPx) {
        if (basePx <= 0f || measuredPx <= maxLengthPx || measuredPx <= 0f) {
            return basePx;
        }
        return Math.max(basePx * 9f / 11f, basePx * maxLengthPx / measuredPx);
    }

    /** Half-width of the legibility band behind the spine label, px.
     *  The band grows with the (font-scaled) label but never wider
     *  than the visible peek, so at 320dp wide or XL text it cannot
     *  overlap the focused cover or the gap. Pure. */
    static float peekLabelBandHalfPx(float fittedPx, float density,
                                     float visiblePeekPx) {
        float wanted = Math.max(11f * density, fittedPx * 0.85f);
        return Math.min(wanted, Math.max(0f, visiblePeekPx) / 2f);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (covers.isEmpty() || getWidth() == 0) return;
        // Wrap peeks at the catalogue ends (real other-end cover).
        for (int side : WRAP_SIDES) {
            int virtual = wrapVirtualIndex(focusedIndex, covers.size(), side);
            if (virtual == Integer.MIN_VALUE) continue;
            Rect r = boundsOfVirtual(virtual);
            if (r.right < 0 || r.left > getWidth()) continue;
            dst.set(r);
            int alpha = Math.round(alphaAtOffset(
                    r.centerX() - getWidth() / 2f, step())
                    * (1f - neighbourExit()));
            if (alpha <= 0) continue;
            drawCover(canvas, covers.get(wrapCoverIndex(virtual,
                    covers.size())), r, alpha, side, true);
        }
        // Neighbours first, focused last so it overlaps the peek edges.
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < covers.size(); i++) {
                if ((pass == 1) != (i == focusedIndex)) continue;
                if (i == focusedIndex && focusedCoverHidden) continue;
                Rect r = boundsOf(i);
                if (r.right < 0 || r.left > getWidth()) continue;
                dst.set(r);
                // Dim by distance from centre (focused 255, neighbour
                // NEIGHBOUR_ALPHA), then neighbour exit on expand.
                int alpha = Math.round(alphaAtOffset(
                        r.centerX() - getWidth() / 2f, step())
                        * (i == focusedIndex ? 1f : 1f - neighbourExit()));
                if (alpha <= 0) continue;
                drawCover(canvas, covers.get(i), r, alpha, Integer.signum(i - focusedIndex),
                        Math.abs(i - focusedIndex) == 1);
            }
        }
        paint.setAlpha(255);
    }


    private void drawCover(Canvas canvas, Cover cover, Rect r, int alpha, int side,
                           boolean nearestNeighbour) {
        float density = getResources().getDisplayMetrics().density;
        Bitmap b = cover.bitmap;
        boolean photo = b != null && !b.isRecycled();
        paint.setShader(null);
        if (photo) {
            // Centre-crop source rect: the cover crop is the crop that expands,
            // so aspect is preserved exactly (no stretch) at every fraction.
            float scale = Math.max((float) r.width() / b.getWidth(),
                    (float) r.height() / b.getHeight());
            int cropW = Math.min(b.getWidth(), Math.round(r.width() / scale));
            int cropH = Math.min(b.getHeight(), Math.round(r.height() / scale));
            int left = (b.getWidth() - cropW) / 2;
            int top = (b.getHeight() - cropH) / 2;
            src.set(left, top, left + cropW, top + cropH);
            paint.setAlpha(alpha);
            // Duotone grade on the photograph only (violet shadow to
            // gold-cream highlight, PaintQuality): focused cover and
            // labelled neighbour peeks share the Learn hero grade, so
            // no raw green/lime cover sits in the violet world. The
            // scrim and type below stay ungraded. Shared cached
            // filter: no allocation per draw (C-16).
            paint.setColorFilter(PaintQuality.duotoneFilter());
            canvas.drawBitmap(b, src, dst, paint);
            paint.setColorFilter(null);
            // Bottom scrim for title legibility (Qatar/Netflix poster grammar).
            paint.setShader(new LinearGradient(0, r.top + r.height() * 0.45f, 0, r.bottom,
                    PremiumUi.TRANSPARENT, PremiumUi.BLACK_85, Shader.TileMode.CLAMP));
            paint.setAlpha(alpha);
            canvas.drawRect(dst, paint);
            paint.setShader(null);
        } else {
            // Typographic cover as framed exhibit plate (Learn3
            // whole-family, 2026-12-30): square plate on the room
            // ground, hairline frame inset like the hero frame,
            // display numeral, localised sentence-case track word,
            // and a middle plaque (hairline, fraction, proficient
            // line) carrying the same real progress the TalkBack
            // label reports. Deleted dashboard grammar: accent top
            // bar, ghost numeral watermark, proficiency ring with
            // percent, uppercase English TRACK/PROFICIENT. No gold
            // here: gold stays once in the hero frame above.
            paint.setColor(TrequoTheme.SURFACE_RAISED);
            paint.setAlpha(alpha);
            canvas.drawRect(dst, paint);
            paint.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                    PremiumUi.TRANSPARENT, TrequoTheme.SURFACE_DEEP, Shader.TileMode.CLAMP));
            paint.setAlpha(Math.round(alpha * 0.85f));
            canvas.drawRect(dst, paint);
            paint.setShader(null);
            float inset = LearnHubSizing.COVER_FRAME_INSET_DP * density;
            float hair = Math.max(1f, density);
            paint.setColor(TrequoTheme.BORDER);
            paint.setAlpha(alpha);
            canvas.drawRect(r.left + inset, r.top + inset,
                    r.right - inset, r.top + inset + hair, paint);
            canvas.drawRect(r.left + inset, r.bottom - inset - hair,
                    r.right - inset, r.bottom - inset, paint);
            canvas.drawRect(r.left + inset, r.top + inset,
                    r.left + inset + hair, r.bottom - inset, paint);
            canvas.drawRect(r.right - inset - hair, r.top + inset,
                    r.right - inset, r.bottom - inset, paint);
            textPaint.setTypeface(TrequoType.display(getContext()));
            textPaint.setTextSize(84f * density);
            textPaint.setColor(TrequoTheme.TEXT);
            textPaint.setAlpha(alpha);
            canvas.drawText(LearnCoverBinding.twoDigit(cover.num),
                    r.left + 26f * density, r.top + 110f * density, textPaint);
            textPaint.setTypeface(TrequoType.sansMedium(getContext()));
            textPaint.setTextSize(PremiumUi.LABEL_SP * density);
            textPaint.setLetterSpacing(0f);
            textPaint.setColor(TrequoTheme.TEXT_MUTED);
            textPaint.setAlpha(alpha);
            canvas.drawText(getContext().getString(R.string.learn_cover_track),
                    r.left + 28f * density, r.top + 134f * density, textPaint);
            // Middle plaque: real progress as exhibit index, fading
            // by centre distance so settled peeks stay label-only.
            float midDist = step() > 0f ? Math.min(1f,
                    Math.abs(r.centerX() - getWidth() / 2f) / step()) : 0f;
            int midAlpha = Math.round(alpha * (1f - midDist));
            if (midAlpha > 0 && !cover.progressLabel.isEmpty()) {
                float plaqueY = r.centerY() - 18f * density;
                paint.setShader(null);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TrequoTheme.BORDER);
                paint.setAlpha(midAlpha);
                canvas.drawRect(r.left + 28f * density, plaqueY,
                        r.right - 28f * density, plaqueY + hair, paint);
                textPaint.setTypeface(TrequoType.display(getContext()));
                textPaint.setTextSize(34f * density);
                textPaint.setColor(PremiumUi.CREAM);
                textPaint.setAlpha(midAlpha);
                canvas.drawText(cover.progressLabel, r.left + 28f * density,
                        plaqueY + 44f * density, textPaint);
                textPaint.setTypeface(TrequoType.sans(getContext()));
                textPaint.setTextSize(PremiumUi.LABEL_SP * density);
                textPaint.setColor(TrequoTheme.TEXT_MUTED);
                textPaint.setAlpha(midAlpha);
                canvas.drawText(getContext().getString(
                        R.string.learn_cover_proficient),
                        r.left + 28f * density, plaqueY + 66f * density,
                        textPaint);
            }
            paint.setAlpha(255);
            textPaint.setAlpha(255);
        }
        float pad = 14f * density;
        // Distance from centre in step units: 0 focused, 1 neighbour.
        float dist = step() > 0f ? Math.min(1f,
                Math.abs(r.centerX() - getWidth() / 2f) / step()) : 0f;
        int spineAlpha = spineLabelAlpha(dist, neighbourExit());
        if (!cover.label.isEmpty() && spineAlpha > 0
                && (nearestNeighbour || side == 0)) {
            // Planets neighbour peek is labelled (VENUS/MARS), not a
            // sliver. The label rides the visible peek (centre of the
            // on-screen part of the cover), not pinned to the screen
            // edge: during carousel/drag it translates with the cover
            // and fades out well before the cover centres (spine
            // alpha curve above), so it never ghosts over the photo.
            // Only the nearest neighbour each side (plus the cover in
            // transit through centre) is labelled.
            textPaint.setTypeface(TrequoType.display(getContext()));
            textPaint.setLetterSpacing(0.02f);
            String peekText = cover.label;
            // Canvas type must follow the user's font scale like every
            // TextView label: at XL the peek label grows with the rest
            // of the screen instead of staying at normal-text size.
            float baseSize = 11f * density
                    * getResources().getConfiguration().fontScale;
            textPaint.setTextSize(baseSize);
            float maxLabelLength = Math.max(0f, r.height() - 32f * density);
            float fitted = fittedLabelSizePx(baseSize,
                    textPaint.measureText(peekText), maxLabelLength);
            textPaint.setTextSize(fitted);
            if (textPaint.measureText(peekText) > maxLabelLength
                    && maxLabelLength > 0f) {
                peekText = android.text.TextUtils.ellipsize(peekText, textPaint,
                        maxLabelLength, android.text.TextUtils.TruncateAt.END)
                        .toString();
            }
            float lx = labelCentreXPx(r, getWidth());
            // Legibility band behind the label, clipped to the visible
            // peek: white type on a dimmed photo (or the raised
            // typographic surface) read as no label in the renders.
            float visL = Math.max(0f, r.left);
            float visR = Math.min(getWidth(), r.right);
            float bandHalf = peekLabelBandHalfPx(fitted, density, visR - visL);
            paint.setShader(null);
            paint.setColor(PremiumUi.BLACK);
            paint.setAlpha(Math.round(140f * spineAlpha
                    / NEIGHBOUR_LABEL_ALPHA));
            canvas.drawRect(Math.max(visL, lx - bandHalf), r.top,
                    Math.min(visR, lx + bandHalf), r.bottom, paint);
            paint.setAlpha(255);
            textPaint.setColor(PremiumUi.WHITE);
            textPaint.setAlpha(spineAlpha);
            textPaint.setShadowLayer(6f * density, 0f, 1f * density, PremiumUi.BLACK_80);
            canvas.save();
            canvas.translate(lx, r.centerY());
            canvas.rotate(r.centerX() < getWidth() / 2f ? -90f : 90f);
            textPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(peekText, 0f, fitted * 0.35f, textPaint);
            canvas.restore();
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setLetterSpacing(0f);
            textPaint.clearShadowLayer();
        }
        // Neighbour copy (title/subtitle/progress) fades out by centre
        // distance: settled peeks show the vertical label only, never
        // a cut title fragment beside it; in transit the copy rides
        // the cover and lands with it. Focused copy is untouched.
        int copyAlpha = side == 0 ? alpha
                : Math.round(alpha * (1f - dist));
        if (copyAlpha <= 0) {
            paint.setAlpha(255);
            textPaint.setAlpha(255);
            return;
        }
        float textWidth = r.width() - pad * 2;
        if (textWidth <= 0) return;
        // Progress hairline + numerals, anchored to the cover's bottom edge.
        float barY = r.bottom - pad;
        paint.setColor(TrequoTheme.BORDER);
        paint.setAlpha(copyAlpha);
        canvas.drawRect(r.left + pad, barY, r.right - pad,
                barY + LearnHubSizing.COVER_RULE_DP * density, paint);
        paint.setColor(PremiumUi.CREAM);
        canvas.drawRect(r.left + pad, barY,
                r.left + pad + textWidth * cover.progressFraction,
                barY + LearnHubSizing.COVER_RULE_DP * density, paint);
        float cursorY = barY - 8f * density;
        if (!cover.subtitle.isEmpty()) {
            textPaint.setTypeface(TrequoType.sans(getContext()));
            textPaint.setTextSize(PremiumUi.LABEL_SP * density);
            textPaint.setColor(photo ? PremiumUi.COVER_PHOTO_SECONDARY : TrequoTheme.TEXT_SECONDARY);
            textPaint.setAlpha(copyAlpha);
            StaticLayout sub = layout(cover.subtitle, textWidth, 2);
            cursorY -= sub.getHeight();
            drawLayout(canvas, sub, r.left + pad, cursorY);
            cursorY -= 4f * density;
        }
        textPaint.setTypeface(TrequoType.display(getContext()));
        textPaint.setTextSize(PremiumUi.TITLE_SP * density);
        textPaint.setColor(photo ? PremiumUi.WHITE : TrequoTheme.TEXT);
        textPaint.setAlpha(copyAlpha);
        StaticLayout title = layout(cover.title, textWidth, 3);
        cursorY -= title.getHeight();
        drawLayout(canvas, title, r.left + pad, cursorY);
        if (!cover.progressLabel.isEmpty()) {
            textPaint.setTypeface(TrequoType.display(getContext()));
            textPaint.setTextSize(PremiumUi.LABEL_SP * density);
            textPaint.setColor(photo ? PremiumUi.WHITE : TrequoTheme.TEXT);
            textPaint.setAlpha(copyAlpha);
            float w = textPaint.measureText(cover.progressLabel);
            canvas.drawText(cover.progressLabel, r.right - pad - w,
                    r.top + 22f * density, textPaint);
        }
        paint.setAlpha(255);
        textPaint.setAlpha(255);
    }

    private StaticLayout layout(String text, float width, int maxLines) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), textPaint,
                        Math.max(1, Math.round(width)))
                .setMaxLines(maxLines)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build();
    }

    private void drawLayout(Canvas canvas, StaticLayout layout, float x, float y) {
        canvas.save();
        canvas.translate(x, y);
        layout.draw(canvas);
        canvas.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (settleAnim != null) settleAnim.cancel();
                focusBlend = 1f;
                downX = lastX = e.getX(); dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - lastX;
                lastX = e.getX();
                if (Math.abs(e.getX() - downX) > 12f) dragging = true;
                if (dragging) { scrollPx -= dx; invalidate(); }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (!dragging) {
                    int hit = hitIndex(e.getX(), e.getY());
                    if (hit >= 0) {
                        if (hit == focusedIndex && listener != null) {
                            listener.onCoverTapped(hit, boundsOnScreenOf(hit));
                        } else {
                            focus(hit);
                        }
                    }
                } else {
                    settle();
                }
                performClick();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                settle();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    @Override public boolean performClick() { return super.performClick(); }

    private int hitIndex(float x, float y) {
        for (int i = covers.size() - 1; i >= 0; i--) {
            if (boundsOf(i).contains(Math.round(x), Math.round(y))) return i;
        }
        // Wrap peek tap focuses the real other-end cover.
        for (int side : WRAP_SIDES) {
            int virtual = wrapVirtualIndex(focusedIndex, covers.size(), side);
            if (virtual == Integer.MIN_VALUE) continue;
            if (boundsOfVirtual(virtual).contains(
                    Math.round(x), Math.round(y))) {
                return wrapCoverIndex(virtual, covers.size());
            }
        }
        return -1;
    }

    /**
     * Focus change translates the whole layer one step over
     * PLANETS_CAROUSEL_MS (1000ms carousel; inside Netflix focus
     * 0.4-1.0s). scrollPx starts offset by the full travel so the
     * incoming cover begins exactly where it sat as a neighbour and
     * the outgoing cover leaves centre; scale and dim follow
     * distance from centre throughout, no cover jumps.
     */
    private void focus(int index) {
        int next = clampIndex(index);
        int delta = next - focusedIndex;
        // Wrap focus (end peek tap / TalkBack past the end): travel
        // one step in the wrap direction, not the whole catalogue.
        if (covers.size() > 1 && Math.abs(delta) == covers.size() - 1) {
            delta = delta > 0 ? -1 : 1;
        }
        focusedIndex = next;
        if (delta != 0 && step() > 0) {
            scrollPx = -delta * step();
            animateSettle(0f, MotionTokens.PLANETS_CAROUSEL_MS);
        } else {
            animateSettle(0f, MotionTokens.PLANETS_CAROUSEL_MS);
        }
        if (listener != null) listener.onCoverFocused(focusedIndex);
        updateDescription();
    }

    /** Drag-release settle: proportional to the residual (full
     *  COVER_FOCUS_MS only for a full step, 120ms floor), ease-out,
     *  interruptible by touch. The finger already did the travel. */
    private void settle() {
        float step = step();
        float from = scrollPx;
        if (step > 0) {
            int shift = Math.round(scrollPx / step);
            int next = clampIndex(focusedIndex + shift);
            // Clamp at the ends: residual is measured from the cover
            // that actually centres, never past the last cover.
            from = scrollPx - (next - focusedIndex) * step;
            focusedIndex = next;
        }
        scrollPx = from;
        int settleMs = step > 0 ? Math.max(120, Math.round(
                MotionTokens.COVER_FOCUS_MS * Math.abs(from) / step))
                : MotionTokens.COVER_FOCUS_MS;
        animateSettle(0f, settleMs);
        if (listener != null) listener.onCoverFocused(focusedIndex);
        updateDescription();
    }

    private void animateSettle(float target, int tokenMs) {
        if (settleAnim != null) settleAnim.cancel();
        long ms = MotionTokens.scaledMs(getContext(), tokenMs);
        if (ms == 0) { scrollPx = target; focusBlend = 1f; invalidate(); return; }
        final float from = scrollPx;
        focusBlend = 0f;
        settleAnim = ValueAnimator.ofFloat(0f, 1f);
        settleAnim.setDuration(ms);
        // Single ease-out on the layer.
        settleAnim.setInterpolator(MotionTokens.EASE_OUT_QUAD);
        settleAnim.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            scrollPx = from + (target - from) * f;
            focusBlend = f;
            invalidate();
        });
        settleAnim.start();
    }

    private void updateDescription() {
        if (covers.isEmpty()) return;
        // TalkBack hears the labelled neighbours the peek shows.
        StringBuilder d = new StringBuilder("Library covers, ")
                .append(covers.get(focusedIndex).description).append(" focused, ")
                .append(focusedIndex + 1).append(" of ").append(covers.size());
        // At the catalogue ends the visual peek wraps to the real
        // other-end cover; TalkBack names that same labelled peek
        // instead of dropping the neighbour at exactly the ends.
        if (covers.size() > 1) {
            d.append(". Previous cover ").append(covers.get(
                    (focusedIndex - 1 + covers.size()) % covers.size()).description);
            d.append(". Next cover ").append(covers.get(
                    (focusedIndex + 1) % covers.size()).description);
        }
        setContentDescription(d.toString());
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.HorizontalScrollView");
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, "Next cover"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, "Previous cover"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                AccessibilityNodeInfo.ACTION_CLICK, "Open focused cover"));
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) { focus(focusedIndex + 1); return true; }
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) { focus(focusedIndex - 1); return true; }
        if (action == AccessibilityNodeInfo.ACTION_CLICK && listener != null && !covers.isEmpty()) {
            listener.onCoverTapped(focusedIndex, boundsOnScreenOf(focusedIndex)); return true;
        }
        return super.performAccessibilityAction(action, args);
    }

    @Override protected void onDetachedFromWindow() {
        if (settleAnim != null) settleAnim.cancel();
        super.onDetachedFromWindow();
    }
}
