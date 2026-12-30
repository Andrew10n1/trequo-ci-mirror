package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/**
 * Side-by-side teaching comparison: the same pitch problem before and after a decision, with one short verdict.
 * It deliberately uses no card boxes: the divider and type establish the relationship. Every marker, label and verdict
 * comes from the caller; this component invents no coaching claim or player data.
 *
 * New file in the visual workstream; not wired into a product screen yet.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
public final class DecisionComparison extends View {
    public static final class Side {
        public final String caption;
        public final java.util.List<SceneTeachingCanvas.Marker> markers;
        public final java.util.List<SceneTeachingCanvas.Path> paths;
        public final float ballX, ballY;

        public Side(String caption, java.util.List<SceneTeachingCanvas.Marker> markers,
                    java.util.List<SceneTeachingCanvas.Path> paths, float ballX, float ballY) {
            this.caption = caption;
            this.markers = markers;
            this.paths = paths;
            this.ballX = ballX;
            this.ballY = ballY;
        }
    }

    private final Side before, after;
    private final String verdict;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DecisionComparison(Context c, Side before, Side after, String verdict) {
        super(c);
        this.before = before;
        this.after = after;
        this.verdict = verdict == null ? "" : verdict;
        setContentDescription("Before: " + (before == null ? "" : before.caption) + ". After: "
                + (after == null ? "" : after.caption) + ". " + this.verdict);
    }


    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, Math.round(width * 0.52f) + Math.round(PremiumUi.dpFloat(getContext(), 72)));
    }

    private final RectF drawScratch_left = new RectF();
    private final RectF drawScratch_right = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float foot = PremiumUi.dpFloat(getContext(), 72);
        float gap = PremiumUi.dpFloat(getContext(), 1);
        float half = (w - gap) / 2f;
        float top = PremiumUi.dpFloat(getContext(), 22);
        RectF left = drawScratch_left; left.set(0, top, half, h - foot);
        RectF right = drawScratch_right; right.set(half + gap, top, w, h - foot);

        p.setStyle(Paint.Style.FILL);
        p.setColor(TrequoTheme.SURFACE_DEEP);
        cv.drawRect(left, p);
        cv.drawRect(right, p);
        p.setColor(TrequoTheme.BORDER);
        cv.drawRect(half, 0, half + gap, h - foot, p);

        drawSide(cv, left, before, "BEFORE");
        drawSide(cv, right, after, "AFTER");

        p.setStyle(Paint.Style.FILL);
        p.setColor(TrequoTheme.BG);
        cv.drawRect(0, h - foot, w, h, p);
        p.setColor(TrequoTheme.BORDER);
        cv.drawRect(0, h - foot, w, h - foot + Math.max(1f, PremiumUi.dpFloat(getContext(), 1)), p);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(sp(TrequoTheme.TEXT_BODY));
        p.setColor(TrequoTheme.accent());
        cv.drawText(oneLine(verdict, w - PremiumUi.dpFloat(getContext(), 32)), PremiumUi.dpFloat(getContext(), 16), h - foot + PremiumUi.dpFloat(getContext(), 30), p);
    }

    private void drawSide(Canvas cv, RectF box, Side side, String label) {
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(sp(TrequoTheme.TEXT_LABEL));
        p.setColor(TrequoTheme.TEXT_MUTED);
        p.setStyle(Paint.Style.FILL);
        cv.drawText(label, box.left + PremiumUi.dpFloat(getContext(), 12), box.top - PremiumUi.dpFloat(getContext(), 7), p);

        RectF grass = new RectF(box.left + PremiumUi.dpFloat(getContext(), 8), box.top + PremiumUi.dpFloat(getContext(), 8), box.right - PremiumUi.dpFloat(getContext(), 8), box.bottom - PremiumUi.dpFloat(getContext(), 34));
        p.setStyle(Paint.Style.FILL);
        p.setColor(TrequoTheme.PITCH_C);
        cv.drawRect(grass, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, PremiumUi.dpFloat(getContext(), 1)));
        p.setColor(TrequoTheme.PITCH_LINE);
        cv.drawRect(grass, p);
        cv.drawLine(grass.centerX(), grass.top, grass.centerX(), grass.bottom, p);
        cv.drawCircle(grass.centerX(), grass.centerY(), Math.min(grass.height() * 0.22f, PremiumUi.dpFloat(getContext(), 24)), p);

        if (side == null) return;
        if (side.paths != null) for (SceneTeachingCanvas.Path path : side.paths) {
            if (path == null) continue;
            p.setStyle(Paint.Style.STROKE);
            p.setColor(path.color);
            p.setStrokeWidth(Math.max(2f, PremiumUi.dpFloat(getContext(), 2)));
            cv.drawLine(grass.left + path.x1 * grass.width(), grass.top + path.y1 * grass.height(),
                    grass.left + path.x2 * grass.width(), grass.top + path.y2 * grass.height(), p);
        }
        if (side.markers != null) for (SceneTeachingCanvas.Marker m : side.markers) {
            if (m == null) continue;
            float x = grass.left + m.x * grass.width(), y = grass.top + m.y * grass.height();
            p.setStyle(Paint.Style.FILL);
            p.setColor(TrequoTheme.SURFACE_DEEP);
            cv.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 10), p);
            p.setColor(m.teamColor);
            cv.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 8), p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(TrequoTheme.BALL);
        cv.drawCircle(grass.left + side.ballX * grass.width(), grass.top + side.ballY * grass.height(), PremiumUi.dpFloat(getContext(), 5), p);

        p.setTypeface(Typeface.DEFAULT);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(sp(TrequoTheme.TEXT_CAPTION) - PremiumUi.dpFloat(getContext(), 1));
        p.setColor(TrequoTheme.TEXT_SECONDARY);
        cv.drawText(oneLine(side.caption, box.width() - PremiumUi.dpFloat(getContext(), 20)), box.left + PremiumUi.dpFloat(getContext(), 10), box.bottom - PremiumUi.dpFloat(getContext(), 10), p);
    }

    private String oneLine(String text, float maxWidth) {
        if (text == null) return "";
        if (p.measureText(text) <= maxWidth) return text;
        String ellipsis = "\u2026";
        int end = text.length();
        while (end > 0 && p.measureText(text.substring(0, end) + ellipsis) > maxWidth) end--;
        return text.substring(0, end).trim() + ellipsis;
    }
}
