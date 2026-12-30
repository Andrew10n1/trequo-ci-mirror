package com.pitchcraft.coach;

// R9 closure B (12 Dec 2026): presentation rebuilt on PremiumUi/PremiumShell via AnalyseStage; logic/data/honesty unchanged.

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Freeze-frame pitch view (Match Study M2, 12 Dec 2026): one shot's located frame
 * on the attacking half — shooter, teammates, opponents and the goalkeeper
 * plotted at their StatsBomb coordinates, with the geometric shooting lane
 * (shooter to the two posts) shaded and defenders inside the lane-to-centre
 * ringed. Visual first: the picture carries the read, the caption names it.
 *
 * <p>Honest by construction: with no freeze frame the view draws only the
 * shooter and the lane and says so on the board — it never invents bodies.
 * Coordinates are StatsBomb's attacking-right 120 x 80 frame; the crop is
 * x 60..120 so the frame reads at coaching size. One located frame per shot:
 * not tracking, not pitch control.
 */
final class FreezeFramePitchView extends View {

    private FreezeFrameShot.Analysis analysis;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    FreezeFramePitchView(Context context) {
        super(context);
        setMinimumHeight((int) (180 * context.getResources().getDisplayMetrics().density));
    }

    void setAnalysis(FreezeFrameShot.Analysis analysis) {
        this.analysis = analysis;
        if (analysis != null) {
            setContentDescription("Freeze frame pitch. " + analysis.contextLine()
                    + ". " + analysis.freezeLine());
        }
        invalidate();
    }

    private float px(double x, float left, float width) {
        // Crop x 60..120 (attacking half); clamp so a deep shot still plots.
        double clamped = Math.max(60.0, Math.min(120.0, x));
        return left + (float) ((clamped - 60.0) / 60.0) * width;
    }

    private float py(double y, float top, float height) {
        double clamped = Math.max(0.0, Math.min(80.0, y));
        return top + (float) (clamped / 80.0) * height;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        if (width <= 0) width = getMinimumWidth();
        // Attacking half is 60 x 80 yards: taller than wide at true scale; cap it.
        int height = (int) Math.min(width * 1.05f,
                320 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(width, Math.max(height, getMinimumHeight()));
    }

    private final Path drawScratch_lane = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float pad = 10 * density;
        float left = pad;
        float top = pad;
        float width = getWidth() - pad * 2;
        float height = getHeight() - pad * 2;
        if (width <= 0 || height <= 0) return;

        // Pitch.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_A);
        canvas.drawRect(left, top, left + width, top + height, paint);
        paint.setColor(TrequoTheme.PITCH_STRIPE);
        for (int i = 0; i < 6; i += 2) {
            float x0 = left + width * i / 6f;
            canvas.drawRect(x0, top, x0 + width / 6f, top + height, paint);
        }
        // Lines: box, six-yard box, penalty spot, goal.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.4f * density);
        paint.setColor(TrequoTheme.PITCH_LINE);
        canvas.drawRect(left, top, left + width, top + height, paint);
        canvas.drawRect(px(102, left, width), py(18, top, height),
                left + width, py(62, top, height), paint);
        canvas.drawRect(px(114, left, width), py(30, top, height),
                left + width, py(50, top, height), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_SPOT);
        canvas.drawCircle(px(108, left, width), py(40, top, height), 2.2f * density, paint);
        paint.setColor(TrequoTheme.PITCH_GOAL);
        canvas.drawRect(left + width - 2 * density, py(36, top, height),
                left + width, py(44, top, height), paint);

        if (analysis == null || analysis.shot == null || !analysis.shot.hasLocation()) {
            drawBoardText(canvas, "No shot selected", left, top, density);
            return;
        }
        StatsBombStore.Event shot = analysis.shot;
        float sx = px(shot.x, left, width);
        float sy = py(shot.y, top, height);

        // Shooting lane triangle: shooter to both posts.
        Path lane = drawScratch_lane; lane.reset();
        lane.moveTo(sx, sy);
        lane.lineTo(left + width, py(36, top, height));
        lane.lineTo(left + width, py(44, top, height));
        lane.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((TrequoTheme.accent() & PremiumUi.RGB_MASK) | PremiumUi.SHADOW_20);
        canvas.drawPath(lane, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f * density);
        paint.setColor((TrequoTheme.accent() & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_53);
        canvas.drawLine(sx, sy, left + width, py(40, top, height), paint);

        if (!analysis.freezeAvailable) {
            drawShooter(canvas, sx, sy, density);
            drawBoardText(canvas, "No freeze frame in this file — shooter only, "
                    + "no bodies invented", left, top, density);
            return;
        }

        // Frame players: teammates solid chalk, opponents hollow, keeper squared.
        for (StatsBombStore.FreezePlayer f : shot.freezeFrame) {
            float fx = px(f.x, left, width);
            float fy = py(f.y, top, height);
            float r = 7 * density;
            if (f.isGoalkeeper() && !f.teammate) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TrequoTheme.accent());
                canvas.drawRect(fx - r, fy - r, fx + r, fy + r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.4f * density);
                paint.setColor(TrequoTheme.PITCH_LINE);
                canvas.drawRect(fx - r, fy - r, fx + r, fy + r, paint);
            } else if (f.teammate) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TrequoTheme.PITCH_SPOT);
                canvas.drawCircle(fx, fy, r, paint);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2f * density);
                paint.setColor(TrequoTheme.PITCH_LINE);
                canvas.drawCircle(fx, fy, r, paint);
                if (analysis.laneDefenders.contains(f)) {
                    paint.setColor(TrequoTheme.accent());
                    paint.setStrokeWidth(2.4f * density);
                    canvas.drawCircle(fx, fy, r + 3.5f * density, paint);
                }
            }
        }
        drawShooter(canvas, sx, sy, density);
        drawBoardText(canvas, "● teammate  ○ opponent  ■ goalkeeper  ◎ shooter  "
                + "gold ring = in the lane", left, top, density);
    
        AnalyseStage.canvasFrame(canvas, getWidth(), getHeight(), getResources().getDisplayMetrics().density);
    }

    private void drawShooter(Canvas canvas, float sx, float sy, float density) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.accent());
        canvas.drawCircle(sx, sy, 8 * density, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f * density);
        paint.setColor(TrequoTheme.PITCH_LINE);
        canvas.drawCircle(sx, sy, 8 * density, paint);
        canvas.drawCircle(sx, sy, 13 * density, paint);
    }

    private void drawBoardText(Canvas canvas, String text, float left, float top,
                               float density) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_LINE);
        paint.setTextSize(PremiumUi.LABEL_SP * density);
        canvas.drawText(text, left + 4 * density, top + 16 * density, paint);
    }
}
