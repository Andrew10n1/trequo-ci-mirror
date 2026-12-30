package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/**
 * Telestration canvas for the coach's own clip (F-17 solved): draw
 * arrows, zones, spotlights and freehand over a flat pitch frame (or
 * the clip's preview frame when one could be read), stamped at the
 * selected tag second. Marks live in {@link Telestration} normalised
 * 0..1 coordinates, so they survive any screen size; no footage is
 * stored, only shapes + timestamp. Flat original geometry, no dome.
 */
final class TelestrationView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF drawScratch_frameRect = new android.graphics.RectF();
    private final double[] drawScratch_line = new double[4];
    private Telestration marks;
    private int atSecond;
    private Telestration.Shape shape = Telestration.Shape.ARROW;
    private Bitmap frame;
    private Runnable onChange;
    private float downX, downY, curX, curY;
    private boolean drawing;
    private final java.util.List<Float> freehand = new java.util.ArrayList<>();

    TelestrationView(Context c) {
        super(c);
        setFocusable(true);
        setContentDescription(getContext().getString(R.string.cd_telestration_canvas));
    }

    void setMarks(Telestration marks, int atSecond, Runnable onChange) {
        this.marks = marks;
        this.atSecond = Math.max(0, atSecond);
        this.onChange = onChange;
        invalidate();
    }

    void setShape(Telestration.Shape shape) {
        this.shape = shape;
    }

    void setFrame(Bitmap frame) {
        this.frame = frame;
        invalidate();
    }

    private float nx(float x) {
        return Math.max(0f, Math.min(1f, getWidth() == 0 ? 0f : x / getWidth()));
    }

    private float ny(float y) {
        return Math.max(0f, Math.min(1f, getHeight() == 0 ? 0f : y / getHeight()));
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (marks == null) return super.onTouchEvent(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = curX = ev.getX();
                downY = curY = ev.getY();
                drawing = true;
                freehand.clear();
                freehand.add(nx(downX));
                freehand.add(ny(downY));
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                curX = ev.getX();
                curY = ev.getY();
                if (shape == Telestration.Shape.FREEHAND) {
                    freehand.add(nx(curX));
                    freehand.add(ny(curY));
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (drawing && ev.getActionMasked() == MotionEvent.ACTION_UP) { commit(); performClick(); }
                drawing = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                invalidate();
                return true;
            default:
                return super.onTouchEvent(ev);
        }
    }

    private void commit() {
        try {
            switch (shape) {
                case ARROW:
                    marks.add(shape, new double[]{nx(downX), ny(downY), nx(curX), ny(curY)},
                            atSecond, "");
                    break;
                case ZONE:
                    marks.add(shape, new double[]{nx(downX), ny(downY), nx(curX), ny(curY)},
                            atSecond, "");
                    break;
                case SPOTLIGHT:
                    marks.add(shape, new double[]{nx(curX), ny(curY)}, atSecond, "");
                    break;
                case FREEHAND:
                    if (freehand.size() >= 4) {
                        double[] pts = new double[freehand.size()];
                        for (int i = 0; i < pts.length; i++) pts[i] = freehand.get(i);
                        marks.add(shape, pts, atSecond, "");
                    }
                    break;
            }
            if (onChange != null) onChange.run();
        } catch (IllegalArgumentException ignored) {
            // Degenerate stroke (tap with no drag): nothing stored.
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_A);
        c.drawRect(0, 0, w, h, paint);
        if (frame != null && !frame.isRecycled()) {
            drawScratch_frameRect.set(0, 0, w, h);
            c.drawBitmap(frame, null, drawScratch_frameRect, paint);
        }
        // Flat pitch markings under the telestration.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, w / 240f));
        paint.setColor(PremiumUi.withAlpha(PremiumUi.WHITE, 0.6f));
        c.drawRect(w * 0.04f, h * 0.06f, w * 0.96f, h * 0.94f, paint);
        c.drawLine(w / 2f, h * 0.06f, w / 2f, h * 0.94f, paint);
        c.drawCircle(w / 2f, h / 2f, h * 0.16f, paint);
        if (marks != null) {
            for (Telestration.Mark m : marks.all()) {
                boolean current = m.atSecond == atSecond;
                drawMark(c, m.shape, m.pts, current ? PremiumUi.DIAGRAM_GOLD : PremiumUi.withAlpha(PremiumUi.DIAGRAM_GOLD, 0.4f), w, h);
            }
        }
        if (drawing) {
            double[] pts;
            if (shape == Telestration.Shape.FREEHAND) {
                pts = freehandPts();
            } else {
                drawScratch_line[0] = nx(downX); drawScratch_line[1] = ny(downY);
                drawScratch_line[2] = nx(curX); drawScratch_line[3] = ny(curY);
                pts = drawScratch_line;
            }
            if (pts.length >= 2) drawMark(c, shape, pts, PremiumUi.WHITE, w, h);
        }
    }

    private double[] freehandPts() {
        double[] pts = new double[freehand.size()];
        for (int i = 0; i < pts.length; i++) pts[i] = freehand.get(i);
        return pts;
    }

    private void drawMark(Canvas c, Telestration.Shape s, double[] pts, int colour,
                          float w, float h) {
        paint.setColor(colour);
        paint.setStrokeWidth(Math.max(3f, w / 160f));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        switch (s) {
            case ARROW: {
                float x1 = (float) pts[0] * w, y1 = (float) pts[1] * h;
                float x2 = (float) pts[2] * w, y2 = (float) pts[3] * h;
                c.drawLine(x1, y1, x2, y2, paint);
                double ang = Math.atan2(y2 - y1, x2 - x1);
                float head = Math.max(14f, w / 28f);
                c.drawLine(x2, y2, x2 - head * (float) Math.cos(ang - 0.45),
                        y2 - head * (float) Math.sin(ang - 0.45), paint);
                c.drawLine(x2, y2, x2 - head * (float) Math.cos(ang + 0.45),
                        y2 - head * (float) Math.sin(ang + 0.45), paint);
                break;
            }
            case ZONE: {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(PremiumUi.withAlpha(colour, 0.2f));
                c.drawRect((float) Math.min(pts[0], pts[2]) * w,
                        (float) Math.min(pts[1], pts[3]) * h,
                        (float) Math.max(pts[0], pts[2]) * w,
                        (float) Math.max(pts[1], pts[3]) * h, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(colour);
                c.drawRect((float) Math.min(pts[0], pts[2]) * w,
                        (float) Math.min(pts[1], pts[3]) * h,
                        (float) Math.max(pts[0], pts[2]) * w,
                        (float) Math.max(pts[1], pts[3]) * h, paint);
                break;
            }
            case SPOTLIGHT:
                c.drawCircle((float) pts[0] * w, (float) pts[1] * h, h * 0.14f, paint);
                break;
            case FREEHAND: {
                Path path = new Path();
                path.moveTo((float) pts[0] * w, (float) pts[1] * h);
                for (int i = 2; i + 1 < pts.length; i += 2) {
                    path.lineTo((float) pts[i] * w, (float) pts[i + 1] * h);
                }
                c.drawPath(path, paint);
                break;
            }
        }
    }

    /**
     * Lane 6: this tag frame as a bitmap for PNG export — the clip's own
     * preview frame (when read) plus only the marks stamped at {@code second},
     * cues drawn under their marks. No other frame's marks leak in.
     */
    Bitmap renderBitmap(int second, int width, int height) {
        Bitmap out = Bitmap.createBitmap(Math.max(16, width), Math.max(16, height),
                Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float w = out.getWidth(), h = out.getHeight();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_A);
        c.drawRect(0, 0, w, h, paint);
        if (frame != null && !frame.isRecycled()) {
            drawScratch_frameRect.set(0, 0, w, h);
            c.drawBitmap(frame, null, drawScratch_frameRect, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, w / 240f));
        paint.setColor(PremiumUi.withAlpha(PremiumUi.WHITE, 0.6f));
        c.drawRect(w * 0.04f, h * 0.06f, w * 0.96f, h * 0.94f, paint);
        c.drawLine(w / 2f, h * 0.06f, w / 2f, h * 0.94f, paint);
        c.drawCircle(w / 2f, h / 2f, h * 0.16f, paint);
        if (marks != null) {
            for (Telestration.Mark m : marks.at(second)) {
                drawMark(c, m.shape, m.pts, PremiumUi.DIAGRAM_GOLD, w, h);
                if (m.cue != null && !m.cue.trim().isEmpty()) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(PremiumUi.WHITE);
                    paint.setTextSize(Math.max(18f, w / 36f));
                    float cx = (float) m.pts[0] * w;
                    float cy = (float) m.pts[1] * h - Math.max(10f, h / 36f);
                    c.drawText(m.cue.trim(), Math.max(4f, Math.min(cx, w - 4f)),
                            Math.max(paint.getTextSize(), cy), paint);
                }
            }
        }
        return out;
    }
}
