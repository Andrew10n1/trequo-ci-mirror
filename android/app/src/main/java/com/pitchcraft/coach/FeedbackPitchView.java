package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/**
 * The data check as a picture. The pitch is the app's shared one — TacticalPitch.drawPitch,
 * the same renderer DrillDiagramView uses, on its 105 x 68 proportions — inside an editorial
 * card (EditorialUi cream, gold, ink), the same language EditorialSceneDiagram draws in.
 * Nothing new is invented: gold is EditorialUi.GOLD, the filled-dot / ring-dot key for
 * "us" / "them" is EditorialSceneDiagram's.
 *
 * What it draws, and nothing else:
 * - the claimed third washed gold with a gold border, so the claim is visible before any dot;
 * - one gold dot per plotted event in its third (filled for us, a ring for them);
 * - below the pitch, a distribution strip: three bars, one per third, sized by the count of
 *   scoped events in that third, the claimed bar gold, the others muted ink, each labelled
 *   with its third and its count.
 *
 * No sentences on the canvas. The only text is the one-line verdict, which the screen shows
 * beside the view and which this view also carries as its content description. A thin log
 * still draws — the dots that exist, with the caution as its one line — because showing
 * five dots in one third says more honestly than a paragraph that the log is thin.
 */
final class FeedbackPitchView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private FeedbackPitchModel.Model model;

    FeedbackPitchView(Context context) {
        super(context);
        setBackgroundColor(EditorialUi.CREAM);
    }

    void setModel(FeedbackPitchModel.Model model) {
        this.model = model;
        setContentDescription(model == null ? "" : model.oneLine);
        invalidate();
    }

    FeedbackPitchModel.Model model() {
        return model;
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            w = Math.round(320 * density());
        }
        float d = density();
        int pad = Math.round(12 * d);
        int strip = Math.round(54 * d);
        int pitchH = Math.round((w - 2 * pad) * TacticalPitch.WIDTH_M / TacticalPitch.LENGTH_M);
        int h = pad + pitchH + strip + pad;
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST) {
            h = Math.min(h, MeasureSpec.getSize(heightMeasureSpec));
        }
        setMeasuredDimension(w, Math.max(0, h));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (model == null) return;
        float d = density();
        float pad = 12 * d;
        float w = getWidth() - 2 * pad;
        float h = w * TacticalPitch.WIDTH_M / TacticalPitch.LENGTH_M;
        float[] pitch = TacticalPitch.fit(pad, pad, w, h);
        float l = pitch[0], t = pitch[1], pw = pitch[2], ph = pitch[3];
        TacticalPitch.drawPitch(canvas, paint, l, t, pw, ph);
        float ux = pw / TacticalPitch.LENGTH_M;
        float uy = ph / TacticalPitch.WIDTH_M;

        if (model.claimedZone >= 0) {
            float zx = l + model.claimedZone * FeedbackPitchModel.THIRD_W * ux;
            float zw = FeedbackPitchModel.THIRD_W * ux;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((EditorialUi.GOLD & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_25);
            canvas.drawRect(zx, t, zx + zw, t + ph, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, 2 * d));
            paint.setColor(EditorialUi.GOLD);
            canvas.drawRect(zx, t, zx + zw, t + ph, paint);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, d));
        paint.setColor((EditorialUi.CREAM & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_50);
        for (int z = 1; z < 3; z++) {
            float x = l + z * FeedbackPitchModel.THIRD_W * ux;
            canvas.drawLine(x, t, x, t + ph, paint);
        }

        float r = Math.max(6f * d, 2.2f * ux);
        for (FeedbackPitchModel.Dot dot : model.dots) {
            float x = l + dot.x * ux;
            float y = t + dot.y * uy;
            if ("them".equals(dot.team)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, r / 3f));
                paint.setColor(EditorialUi.GOLD);
                canvas.drawCircle(x, y, r, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(EditorialUi.GOLD);
                canvas.drawCircle(x, y, r, paint);
            }
        }

        drawStrip(canvas, l, t + ph, pw, d);
    }

    private void drawStrip(Canvas canvas, float l, float top, float pw, float d) {
        int total = model.zonedTotal();
        float barH = 16 * d;
        float barTop = top + 10 * d;
        float labelY = barTop + barH + 16 * d;
        String[] names = {"DEFENSIVE", "MIDDLE", "ATTACKING"};
        paint.setTextSize(PremiumUi.LABEL_SP * d);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int z = 0; z < 3; z++) {
            float zx = l + z * FeedbackPitchModel.THIRD_W * (pw / TacticalPitch.LENGTH_M);
            float zw = FeedbackPitchModel.THIRD_W * (pw / TacticalPitch.LENGTH_M);
            float share = total <= 0 ? 0 : (float) model.zoneCounts[z] / total;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((EditorialUi.INK & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_08);
            canvas.drawRect(zx + 2 * d, barTop, zx + zw - 2 * d, barTop + barH, paint);
            paint.setColor(z == model.claimedZone
                    ? EditorialUi.GOLD
                    : (EditorialUi.INK & PremiumUi.RGB_MASK) | PremiumUi.SHADOW_33);
            canvas.drawRect(zx + 2 * d, barTop, zx + 2 * d + (zw - 4 * d) * share, barTop + barH, paint);
            paint.setColor(z == model.claimedZone ? PremiumUi.GOLD : EditorialUi.INK);
            canvas.drawText(names[z] + "  " + model.zoneCounts[z], zx + zw / 2f, labelY, paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTypeface(Typeface.DEFAULT);
    }
}
