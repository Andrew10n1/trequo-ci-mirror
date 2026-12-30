package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Five-axis radar of one child's development. "Gemessen" plots only areas with measured evidence;
 * "Trainer-Sicht" also plots thin evidence. Areas with no observation stay on the centre and are
 * labelled "angenommen"; they are never drawn as a weakness.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class DJugendRadarView extends View {
    private final List<DJugendDevelopment.AreaSummary> areas;
    private final boolean coachView;
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shape = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final android.view.accessibility.AccessibilityNodeProvider a11yProvider;

    DJugendRadarView(Context c, DJugendDevelopment.Development dev, boolean coachView) {
        super(c);
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        this.areas = new ArrayList<>(dev.areas);
        this.coachView = coachView;
        grid.setStyle(Paint.Style.STROKE);
        grid.setColor(TrequoWorld.DJUGEND.hairline());
        grid.setStrokeWidth(PremiumUi.dp(c, 1));
        shape.setStyle(Paint.Style.FILL);
        shape.setColor(PremiumUi.withAlpha(TrequoWorld.DJUGEND.accent, 0.30f));
        edge.setStyle(Paint.Style.STROKE);
        edge.setColor(TrequoWorld.DJUGEND.accent);
        edge.setStrokeWidth(PremiumUi.dp(c, 2));
        label.setColor(TrequoWorld.DJUGEND.fg);
        label.setTextSize(PremiumUi.dp(c, 12));
        label.setTextAlign(Paint.Align.CENTER);
        setContentDescription(describe(dev, coachView));
    }

    /** Value 0..1 plotted for an area in this view; 0 when the evidence is not shown. */
    static double plotted(DJugendDevelopment.AreaSummary s, boolean coachView) {
        boolean shown = DJugendDevelopment.EVIDENCE_MEASURED.equals(s.evidence)
                || (coachView && DJugendDevelopment.EVIDENCE_THIN.equals(s.evidence));
        return shown && s.score >= 0 ? s.score : 0;
    }

    static String describe(DJugendDevelopment.Development dev, boolean coachView) {
        StringBuilder sb = new StringBuilder(coachView ? "Trainer-Sicht: " : "Gemessen: ");
        for (DJugendDevelopment.AreaSummary s : dev.areas) {
            sb.append(DJugendUi.areaLabel(s.area)).append(' ')
                    .append(Math.round(plotted(s, coachView) * 100)).append(" Prozent, ")
                    .append(DJugendDevelopment.evidenceLabel(s.evidence)).append("; ");
        }
        return sb.toString();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), PremiumUi.dp(getContext(), 260));
    }

    private final Path drawScratch_p = new Path();
    private final Path drawScratch_poly = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas cv) {
        int n = areas.size();
        if (n < 3) return;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f - PremiumUi.dp(getContext(), 34);
        for (int ring = 1; ring <= 4; ring++) {
            Path p = drawScratch_p; p.reset();
            for (int i = 0; i < n; i++) {
                float x = cx + (float) Math.cos(angle(i, n)) * r * ring / 4f;
                float y = cy + (float) Math.sin(angle(i, n)) * r * ring / 4f;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.close();
            cv.drawPath(p, grid);
        }
        Path poly = drawScratch_poly; poly.reset();
        for (int i = 0; i < n; i++) {
            double ang = angle(i, n);
            cv.drawLine(cx, cy, cx + (float) Math.cos(ang) * r, cy + (float) Math.sin(ang) * r, grid);
            float v = (float) plotted(areas.get(i), coachView);
            float x = cx + (float) Math.cos(ang) * r * v, y = cy + (float) Math.sin(ang) * r * v;
            if (i == 0) poly.moveTo(x, y); else poly.lineTo(x, y);
            String name = DJugendUi.areaLabel(areas.get(i).area);
            float lx = cx + (float) Math.cos(ang) * (r + PremiumUi.dp(getContext(), 18));
            float ly = cy + (float) Math.sin(ang) * (r + PremiumUi.dp(getContext(), 18)) + label.getTextSize() / 3f;
            cv.drawText(name.length() > 12 ? name.substring(0, 11) + "." : name, lx, ly, label);
        }
        poly.close();
        cv.drawPath(poly, shape);
        cv.drawPath(poly, edge);
    }

    @Override
    public android.view.accessibility.AccessibilityNodeProvider
            getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    private java.util.List<CompositeA11y.Item> a11yItems() {
        java.util.List<CompositeA11y.Item> out = new java.util.ArrayList<>();
        int n = areas.size();
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f
                - PremiumUi.dp(getContext(), 34);
        float half = 24f * getResources().getDisplayMetrics().density;
        for (int i = 0; i < n; i++) {
            DJugendDevelopment.AreaSummary s = areas.get(i);
            double ang = angle(i, n);
            float x = cx + (float) Math.cos(ang) * r * 0.72f;
            float y = cy + (float) Math.sin(ang) * r * 0.72f;
            out.add(CompositeA11y.Item.text(
                    DJugendUi.areaLabel(s.area) + " "
                            + Math.round(plotted(s, coachView) * 100) + " Prozent, "
                            + DJugendDevelopment.evidenceLabel(s.evidence),
                    CompositeA11y.around(x, y, half)));
        }
        return out;
    }

    private static double angle(int i, int n) {
        return -Math.PI / 2 + 2 * Math.PI * i / n;
    }
}
