package com.pitchcraft.coach.lessonvisual;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

/**
 * Shared pitch component — Android View (lane F). Programmatic only:
 * no Compose, XML, Fragment or WebView. Original drawn visuals; gradient
 * pitch and glow highlight are allowed per UiUxSpec (16 Dec 2026), with
 * state never carried by glow/colour alone (labels + shape + description).
 * NOT wired into the app; merger places it.
 */
public class PitchView extends View {
    public interface OnMarkerTap { void onMarkerTap(PitchModel.Marker marker); }

    private PitchModel.Frame frame = PitchModel.sampleFrame();
    private OnMarkerTap markerTapListener;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PitchView(Context context) {
        super(context);
        stroke.setStyle(Paint.Style.STROKE);
        text.setTextAlign(Paint.Align.CENTER);
        // BlurMaskFilter glow needs a software layer to render.
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription(frame.accessibilitySummary());
    }

    public void setFrame(PitchModel.Frame frame) {
        this.frame = frame;
        setContentDescription(frame.accessibilitySummary());
        invalidate();
    }
    public PitchModel.Frame frame() { return frame; }
    public void setOnMarkerTap(OnMarkerTap listener) { this.markerTapListener = listener; }

    protected float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
    protected float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int wanted = (int) Math.round(w / PitchModel.ASPECT) + (int) dp(16);
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
            ? MeasureSpec.getSize(heightSpec) : wanted;
        setMeasuredDimension(w, Math.max(h, (int) dp(UiUxSpec.MIN_TOUCH_DP)));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        PitchModel.Viewport vp = new PitchModel.Viewport(getWidth(), getHeight(), dp(8));
        float x0 = (float) vp.originX(), y0 = (float) vp.originY();
        float x1 = x0 + (float) vp.pitchW(), y1 = y0 + (float) vp.pitchH();
        float radius = dp(UiUxSpec.RADIUS_CARD_DP);

        // Gradient pitch (allowed; no text sits on it except AA-checked labels).
        fill.setShader(new LinearGradient(x0, y0, x1, y1,
            UiUxSpec.PITCH, UiUxSpec.PITCH_DEEP, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(x0, y0, x1, y1), radius, radius, fill);
        fill.setShader(null);
        // Mowing stripes: original, subtle, decorative only.
        fill.setColor(0x14FFFFFF);
        int stripes = 10;
        for (int i = 0; i < stripes; i += 2) {
            float sx = x0 + (x1 - x0) * i / stripes;
            canvas.drawRect(sx, y0, sx + (x1 - x0) / stripes, y1, fill);
        }

        drawZones(canvas, vp);
        drawLines(canvas, vp, x0, y0, x1, y1);
        for (PitchModel.Arrow a : frame.arrows()) drawArrow(canvas, vp, a);
        for (PitchModel.Marker m : frame.markers()) drawMarker(canvas, vp, m);
    }

    private void drawZones(Canvas canvas, PitchModel.Viewport vp) {
        for (PitchModel.Zone z : frame.zones()) {
            double[] a = vp.toPx(new PitchModel.Pt(z.x0(), z.y0()));
            double[] b = vp.toPx(new PitchModel.Pt(z.x1(), z.y1()));
            fill.setColor((UiUxSpec.ACCENT & 0x00FFFFFF) | 0x33000000);
            canvas.drawRect((float) a[0], (float) a[1], (float) b[0], (float) b[1], fill);
            stroke.setColor(UiUxSpec.ACCENT);
            stroke.setStrokeWidth(dp(1));
            stroke.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(4)}, 0));
            canvas.drawRect((float) a[0], (float) a[1], (float) b[0], (float) b[1], stroke);
            stroke.setPathEffect(null);
        }
    }

    private void drawLines(Canvas canvas, PitchModel.Viewport vp, float x0, float y0, float x1, float y1) {
        stroke.setColor((UiUxSpec.TYPE & 0x00FFFFFF) | 0xB3000000);
        stroke.setStrokeWidth(dp(1.5f));
        stroke.setPathEffect(null);
        canvas.drawRoundRect(new RectF(x0, y0, x1, y1),
            dp(UiUxSpec.RADIUS_CARD_DP), dp(UiUxSpec.RADIUS_CARD_DP), stroke);
        float midX = (x0 + x1) / 2f, midY = (y0 + y1) / 2f;
        canvas.drawLine(midX, y0, midX, y1, stroke);
        float rx = (float) (PitchModel.centreCircleRx() * vp.pitchW());
        float ry = (float) (PitchModel.centreCircleRy() * vp.pitchH());
        canvas.drawOval(new RectF(midX - rx, midY - ry, midX + rx, midY + ry), stroke);
        drawBox(canvas, vp, PitchModel.penaltyBox(true));
        drawBox(canvas, vp, PitchModel.penaltyBox(false));
        drawBox(canvas, vp, PitchModel.sixYardBox(true));
        drawBox(canvas, vp, PitchModel.sixYardBox(false));
        fill.setColor(UiUxSpec.TYPE);
        for (boolean left : new boolean[]{true, false}) {
            double[] s = vp.toPx(PitchModel.penaltySpot(left));
            canvas.drawCircle((float) s[0], (float) s[1], dp(2), fill);
        }
        canvas.drawCircle(midX, midY, dp(2), fill);
    }

    private void drawBox(Canvas canvas, PitchModel.Viewport vp, PitchModel.Zone z) {
        double[] a = vp.toPx(new PitchModel.Pt(z.x0(), z.y0()));
        double[] b = vp.toPx(new PitchModel.Pt(z.x1(), z.y1()));
        canvas.drawRect((float) a[0], (float) a[1], (float) b[0], (float) b[1], stroke);
    }

    private void drawArrow(Canvas canvas, PitchModel.Viewport vp, PitchModel.Arrow arrow) {
        double[] a = vp.toPx(arrow.from()), b = vp.toPx(arrow.to());
        stroke.setColor(UiUxSpec.ACCENT);
        stroke.setStrokeWidth(dp(2.5f));
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setPathEffect(arrow.dashed()
            ? new DashPathEffect(new float[]{dp(6), dp(5)}, 0) : null);
        canvas.drawLine((float) a[0], (float) a[1], (float) b[0], (float) b[1], stroke);
        stroke.setPathEffect(null);
        double ang = Math.atan2(b[1] - a[1], b[0] - a[0]);
        float head = dp(9);
        Path p = new Path();
        p.moveTo((float) b[0], (float) b[1]);
        p.lineTo((float) (b[0] - head * Math.cos(ang - 0.45)), (float) (b[1] - head * Math.sin(ang - 0.45)));
        p.lineTo((float) (b[0] - head * Math.cos(ang + 0.45)), (float) (b[1] - head * Math.sin(ang + 0.45)));
        p.close();
        fill.setColor(UiUxSpec.ACCENT);
        canvas.drawPath(p, fill);
    }

    private void drawMarker(Canvas canvas, PitchModel.Viewport vp, PitchModel.Marker m) {
        double[] c = vp.toPx(m.at());
        float cx = (float) c[0], cy = (float) c[1], r = dp(13);
        if (m.highlighted()) {
            // Glow halo + ring + label: highlight is never glow-only.
            glow.setColor(UiUxSpec.ACCENT);
            glow.setMaskFilter(new BlurMaskFilter(dp(10), BlurMaskFilter.Blur.NORMAL));
            canvas.drawCircle(cx, cy, r + dp(2), glow);
            glow.setMaskFilter(null);
            stroke.setColor(UiUxSpec.TYPE);
            stroke.setStrokeWidth(dp(2));
            canvas.drawCircle(cx, cy, r + dp(4), stroke);
        }
        boolean home = m.team() == PitchModel.Team.HOME;
        fill.setColor(home ? UiUxSpec.ACCENT : UiUxSpec.GROUND);
        canvas.drawCircle(cx, cy, r, fill);
        stroke.setColor(home ? UiUxSpec.GROUND : UiUxSpec.TYPE);
        stroke.setStrokeWidth(dp(1.5f));
        canvas.drawCircle(cx, cy, r, stroke);
        text.setColor(home ? UiUxSpec.ON_ACCENT : UiUxSpec.TYPE);
        text.setTextSize(sp(11));
        text.setFakeBoldText(true);
        Paint.FontMetrics fm = text.getFontMetrics();
        canvas.drawText(m.label(), cx, cy - (fm.ascent + fm.descent) / 2f, text);
    }

    /** Tap targets: nearest marker within a 48dp diameter wins. */
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && markerTapListener != null) {
            PitchModel.Viewport vp = new PitchModel.Viewport(getWidth(), getHeight(), dp(8));
            PitchModel.Marker best = null;
            double bestDist = dp(UiUxSpec.MIN_TOUCH_DP) / 2.0;
            for (PitchModel.Marker m : frame.markers()) {
                double[] c = vp.toPx(m.at());
                double d = Math.hypot(event.getX() - c[0], event.getY() - c[1]);
                if (d <= bestDist) { bestDist = d; best = m; }
            }
            if (best != null) {
                markerTapListener.onMarkerTap(best);
                performClick();
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    @Override public boolean performClick() { return super.performClick(); }
}
