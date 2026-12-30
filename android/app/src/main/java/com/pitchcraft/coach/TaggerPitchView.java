package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * Small pitch for the tagger. Touch places the next event: x along the length, y across the width, both 0..1.
 * The mapping lives in {@link TaggerPitchMath}. Drawing uses preallocated paints, paths and rectangles, so
 * nothing is allocated in {@link #onDraw}. The attacking-direction arrow and the placed dot use {@link TifoStyle}.
 */
final class TaggerPitchView extends View {

    /** Called on every placement change (touch down, drag). */
    interface OnPlaceListener {
        void onPlaced(double x, double y);
    }

    private static final double PITCH_RATIO = 68.0 / 105.0; // width:length of a standard pitch
    private static final int STRIPES = 6;

    private final float density;
    private final float inset;
    private final float corner;
    private final RectF pitch = new RectF();
    private final RectF stripe = new RectF();
    private final Paint grass = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mown = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrowPath = new Path();
    private final float dotRadius;
    private final float ringRadius;
    private double x = TaggerPitchMath.CENTRE;
    private double y = TaggerPitchMath.CENTRE;
    private OnPlaceListener listener;

    TaggerPitchView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        inset = 8 * density;
        corner = 4 * density;
        grass.setColor(PremiumUi.PITCH_A);
        mown.setColor(PremiumUi.PITCH_STRIPE);
        line.setColor(PremiumUi.PITCH_LINE);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.5f * density);
        arrow.setColor(PremiumUi.PITCH_TEXT);
        arrow.setStyle(Paint.Style.STROKE);
        arrow.setStrokeWidth(2f * density);
        dot.setColor(PremiumUi.GOLD);
        ring.setColor(PremiumUi.PITCH_TEXT);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(1.5f * density);
        float dotDp = TifoStyle.nodeRadiusDp(1, 1);
        dotRadius = dotDp * density;
        ringRadius = TifoStyle.ringRadiusDp(dotDp) * density;
        TrequoA11y.canvasSurface(this,
                "Pitch. Tap or drag to place the next event. Attacks left to right.");
    }

    void setOnPlaceListener(OnPlaceListener listener) {
        this.listener = listener;
    }

    double x() {
        return x;
    }

    double y() {
        return y;
    }

    /** Back to the centre. TaggerScreen calls this after each saved event, so the default stays centre. */
    void reset() {
        place(TaggerPitchMath.CENTRE, TaggerPitchMath.CENTRE, false);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = (int) Math.round(width * PITCH_RATIO) + Math.round(2 * inset);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        pitch.set(inset, inset, w - inset, h - inset);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawRoundRect(pitch, corner, corner, grass);
        float band = pitch.width() / STRIPES;
        for (int i = 0; i < STRIPES; i += 2) {
            stripe.set(pitch.left + i * band, pitch.top, pitch.left + (i + 1) * band, pitch.bottom);
            canvas.drawRect(stripe, mown);
        }
        canvas.drawRoundRect(pitch, corner, corner, line);
        float midX = pitch.centerX();
        canvas.drawLine(midX, pitch.top, midX, pitch.bottom, line);
        canvas.drawCircle(midX, pitch.centerY(), Math.min(pitch.width(), pitch.height()) * 0.15f, line);

        // Attacking direction: an arrow along the top touchline. TifoStyle works in dp, so convert in and out.
        float ay = pitch.top + pitch.height() * 0.05f;
        float ax1 = pitch.left + pitch.width() * 0.35f;
        float ax2 = pitch.left + pitch.width() * 0.65f;
        double[] barbs = TifoStyle.arrowBarbs(ax1 / density, ay / density, ax2 / density, ay / density);
        arrowPath.rewind();
        arrowPath.moveTo(ax1, ay);
        arrowPath.lineTo(ax2, ay);
        arrowPath.lineTo((float) (barbs[0] * density), (float) (barbs[1] * density));
        arrowPath.moveTo(ax2, ay);
        arrowPath.lineTo((float) (barbs[2] * density), (float) (barbs[3] * density));
        canvas.drawPath(arrowPath, arrow);

        // The placed event: a dot with a ring, so position is never shown by colour alone.
        float px = TaggerPitchMath.toPixel(x, pitch.left, pitch.width());
        float py = TaggerPitchMath.toPixel(y, pitch.top, pitch.height());
        canvas.drawCircle(px, py, ringRadius, ring);
        canvas.drawCircle(px, py, dotRadius, dot);
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // Keep the parent scroll view from taking a drag that starts on the pitch.
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                // falls through
            case MotionEvent.ACTION_MOVE:
                double[] at = TaggerPitchMath.normalise(event.getX(), event.getY(),
                        pitch.left, pitch.top, pitch.width(), pitch.height());
                place(at[0], at[1], true);
                return true;
            case MotionEvent.ACTION_UP:
                performClick();
                return true;
            default:
                return true;
        }
    }

    private void place(double nx, double ny, boolean notify) {
        x = TaggerPitchMath.clamp(nx);
        y = TaggerPitchMath.clamp(ny);
        invalidate();
        if (notify && listener != null) {
            listener.onPlaced(x, y);
        }
    }
}
