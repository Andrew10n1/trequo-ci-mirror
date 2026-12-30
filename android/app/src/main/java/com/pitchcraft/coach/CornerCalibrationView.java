package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/**
 * Four draggable pitch corners over one video frame (R17, mockup "Import own clip"). The corners are normalised
 * frame points in the order top-left, top-right, bottom-right, bottom-left. Once the four corners make a usable
 * pitch, a mint grid shows the pitch the app will measure, drawn through {@link PitchCornerCalibration}. Drawing
 * and touch only; the maths lives in the calibration and {@link FrameFit}.
 */
final class CornerCalibrationView extends View {

    interface Listener {
        void onCornersChanged(PitchCornerCalibration calibration);
    }

    static final double[] DEFAULT_CORNERS = {0.28, 0.30, 0.72, 0.30, 0.95, 0.85, 0.05, 0.85};
    private static final int GRID_LINES = 10;

    private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint quad = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint empty = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Bitmap frame;
    private int frameW = 16;
    private int frameH = 9;
    private final double[] corners = DEFAULT_CORNERS.clone();
    private int dragging = -1;
    private Listener listener;

    CornerCalibrationView(Context context) {
        super(context);
        quad.setStyle(Paint.Style.STROKE);
        quad.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
        quad.setColor(TrequoTheme.PASS);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
        grid.setColor((TrequoTheme.PASS & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_53);
        handle.setStyle(Paint.Style.FILL);
        handle.setColor(TrequoTheme.PASS);
        empty.setColor(TrequoTheme.SURFACE_DEEP);
        setContentDescription(getContext().getString(R.string.cd_pitch_corners));
    }

    void setListener(Listener l) {
        listener = l;
    }

    void setFrame(Bitmap bitmap, int width, int height) {
        frame = bitmap;
        if (width > 0 && height > 0) {
            frameW = width;
            frameH = height;
        }
        invalidate();
    }

    void setCorners(double[] c) {
        if (c == null || c.length != 8) return;
        System.arraycopy(c, 0, corners, 0, 8);
        invalidate();
    }

    double[] corners() {
        return corners.clone();
    }

    /** The calibration the four corners give now, or null when they do not make a usable pitch. */
    PitchCornerCalibration calibration() {
        return PitchCornerCalibration.fromCorners(corners);
    }

    private final Path drawScratch_p = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    private final android.graphics.RectF drawScratch_frameRect = new android.graphics.RectF();
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRect(0, 0, getWidth(), getHeight(), empty);
        FrameFit fit = FrameFit.of(getWidth(), getHeight(), frameW, frameH);
        if (fit.isEmpty()) return;
        if (frame != null) {
            drawScratch_frameRect.set(fit.left, fit.top, fit.left + fit.width, fit.top + fit.height);
            canvas.drawBitmap(frame, null, drawScratch_frameRect, framePaint);
        }
        PitchCornerCalibration cal = calibration();
        if (cal != null) drawGrid(canvas, fit, cal);
        Path p = drawScratch_p; p.reset();
        for (int i = 0; i < 4; i++) {
            float x = fit.toViewX(corners[i * 2]);
            float y = fit.toViewY(corners[i * 2 + 1]);
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        quad.setColor(cal != null ? TrequoTheme.PASS : TrequoTheme.WARNING);
        canvas.drawPath(p, quad);
        handle.setColor(cal != null ? TrequoTheme.PASS : TrequoTheme.WARNING);
        for (int i = 0; i < 4; i++) {
            canvas.drawCircle(fit.toViewX(corners[i * 2]), fit.toViewY(corners[i * 2 + 1]), PremiumUi.dpFloat(getContext(), 11), handle);
        }
    }

    private void drawGrid(Canvas canvas, FrameFit fit, PitchCornerCalibration cal) {
        for (int i = 1; i < GRID_LINES; i++) {
            double along = PitchCornerCalibration.PITCH_LENGTH_M * i / GRID_LINES;
            line(canvas, fit, cal, along, 0, along, PitchCornerCalibration.PITCH_WIDTH_M);
            double across = PitchCornerCalibration.PITCH_WIDTH_M * i / GRID_LINES;
            line(canvas, fit, cal, 0, across, PitchCornerCalibration.PITCH_LENGTH_M, across);
        }
    }

    private void line(Canvas canvas, FrameFit fit, PitchCornerCalibration cal, double x1, double y1, double x2, double y2) {
        double[] a = cal.pitchToFrame(x1, y1);
        double[] b = cal.pitchToFrame(x2, y2);
        if (a == null || b == null) return;
        canvas.drawLine(fit.toViewX(a[0]), fit.toViewY(a[1]), fit.toViewX(b[0]), fit.toViewY(b[1]), grid);
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        FrameFit fit = FrameFit.of(getWidth(), getHeight(), frameW, frameH);
        if (fit.isEmpty()) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                dragging = nearest(fit, e.getX(), e.getY());
                if (dragging >= 0) getParent().requestDisallowInterceptTouchEvent(true);
                return dragging >= 0;
            }
            case MotionEvent.ACTION_MOVE:
                if (dragging < 0) return false;
                corners[dragging * 2] = fit.toFrameX(e.getX());
                corners[dragging * 2 + 1] = fit.toFrameY(e.getY());
                invalidate();
                if (listener != null) listener.onCornersChanged(calibration());
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging >= 0) performClick();
                dragging = -1;
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = -1;
                return true;
            default:
                return false;
        }
    }

    private int nearest(FrameFit fit, float x, float y) {
        int best = -1;
        float bestD = PremiumUi.dpFloat(getContext(), 36);
        for (int i = 0; i < 4; i++) {
            float dx = fit.toViewX(corners[i * 2]) - x;
            float dy = fit.toViewY(corners[i * 2 + 1]) - y;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

}
