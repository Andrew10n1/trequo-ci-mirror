package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;

/**
 * Tap two points on a calibrated clip to read the distance between them in metres (R17, R18). The overlay sits over
 * the video; it never reads the video itself. Points are mapped through {@link FrameFit} and the coach's
 * {@link PitchCornerCalibration}. The reading is a Measured value only to the accuracy of the corners the coach set.
 */
final class MeasureOverlayView extends View {

    interface Listener {
        void onReading(String text);
    }

    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final double[] pts = new double[4];
    private int count;
    private PitchCornerCalibration calibration;
    private int frameW = 16;
    private int frameH = 9;
    private Listener listener;

    MeasureOverlayView(Context context) {
        super(context);
        dot.setColor(TrequoTheme.PASS);
        line.setColor(TrequoTheme.PASS);
        line.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
        label.setColor(TrequoTheme.TEXT);
        label.setTextSize(PremiumUi.dpFloat(getContext(), 14));
        label.setFakeBoldText(true);
        setContentDescription(getContext().getString(R.string.cd_measure_overlay));
    }

    void setup(PitchCornerCalibration cal, int width, int height, Listener l) {
        calibration = cal;
        frameW = width > 0 ? width : 16;
        frameH = height > 0 ? height : 9;
        listener = l;
        count = 0;
        invalidate();
    }

    void reset() {
        count = 0;
        invalidate();
    }

    /** Metres between the two tapped points, or -1 when fewer than two points are set. */
    double distanceM() {
        if (calibration == null || count < 2) return -1;
        double[] a = calibration.frameToPitch(pts[0], pts[1]);
        double[] b = calibration.frameToPitch(pts[2], pts[3]);
        if (a == null || b == null) return -1;
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return e.getActionMasked() == MotionEvent.ACTION_UP;
        if (calibration == null) return false;
        FrameFit fit = FrameFit.of(getWidth(), getHeight(), frameW, frameH);
        double x = fit.toFrameX(e.getX());
        double y = fit.toFrameY(e.getY());
        if (!calibration.containsFramePoint(x, y)) {
            if (listener != null) listener.onReading("That point is outside the marked pitch.");
            return true;
        }
        if (count >= 2) count = 0;
        pts[count * 2] = x;
        pts[count * 2 + 1] = y;
        count++;
        performClick();
        invalidate();
        if (listener != null) {
            double d = distanceM();
            listener.onReading(d < 0 ? "Tap a second point." : String.format(Locale.ROOT, "%.1f m between the two points", d));
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        FrameFit fit = FrameFit.of(getWidth(), getHeight(), frameW, frameH);
        if (fit.isEmpty()) return;
        for (int i = 0; i < count; i++) {
            canvas.drawCircle(fit.toViewX(pts[i * 2]), fit.toViewY(pts[i * 2 + 1]), PremiumUi.dpFloat(getContext(), 7), dot);
        }
        if (count == 2) {
            float x1 = fit.toViewX(pts[0]), y1 = fit.toViewY(pts[1]);
            float x2 = fit.toViewX(pts[2]), y2 = fit.toViewY(pts[3]);
            canvas.drawLine(x1, y1, x2, y2, line);
            canvas.drawText(String.format(Locale.ROOT, "%.1f m", distanceM()), (x1 + x2) / 2f + PremiumUi.dpFloat(getContext(), 6), (y1 + y2) / 2f - PremiumUi.dpFloat(getContext(), 6), label);
        }
    }

}
