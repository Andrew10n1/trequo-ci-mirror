package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/**
 * Profile competency map from the owner's reference image. Six axes, native drawing, tokens only.
 * The radius is evidence coverage from stored fields, not a score, grade or inferred mastery;
 * the view says so in its content description and in the caption placed above it by ProfileHub.
 *
 * Lane E restyle (3 Dec 2026): the radar is drawn in chalk on the pitch — the chalkboard instrument.
 * A faint pitch (outline, halfway line, centre circle) sits behind the radar, the grid and polygon
 * are chalk, and the selected axis takes the gold chalk dot. The editorial screens around it stay
 * editorial; the radar itself is the instrument, because it is a picture of the game, not a chart.
 *
 * 10/10 polish (4 Dec 2026): the axis labels are set in the display serif at 12sp in secondary
 * text (gold only for the selected axis) — the figure's own lettering, legible at a glance, not a
 * 11sp muted afterthought. No geometry change.
 */
final class CompetencyRadarView extends View {
    private final List<String> labels;
    private final List<Float> coverage;
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pitch = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint goldDot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratchPath = new Path(); // audit C-16
    private final Path areaPath = new Path();
    private final Paint ghostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.DashPathEffect ghostDash;
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int selectedAxis = -1;
    private java.util.function.IntConsumer onAxisSelected;
    // Lane 9 honest encoding (Profile only; legacy constructor unchanged for
    // Feedback/TrackFeedback): radius = judged level, coverage = outer ring
    // arc, freshness = dot opacity, ghost = previous real snapshot only.
    private java.util.List<ProfileMissionModel.Axis> missionAxes;
    private java.util.List<Float> ghost;
    private long nowMs;

    private final android.view.accessibility.AccessibilityNodeProvider a11yProvider;

    /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
    CompetencyRadarView(Context c) { this(c, java.util.Collections.emptyList(), java.util.Collections.emptyList()); }

    CompetencyRadarView(Context c, List<String> axes, List<Float> values) {
        super(c);
        float dashD = c.getResources().getDisplayMetrics().density;
        ghostDash = new android.graphics.DashPathEffect(new float[]{4f * dashD, 4f * dashD}, 0f);
        // Virtual descendants per axis (P1-12): swipe reaches each
        // domain with its value; activation selects like a tap.
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        this.labels = axes;
        this.coverage = values;
        grid.setStyle(Paint.Style.STROKE);
        grid.setColor(TrequoTheme.BORDER);
        grid.setStrokeWidth(Math.max(1f, density() * 0.75f));
        axis.setStyle(Paint.Style.STROKE);
        axis.setColor(TrequoTheme.BORDER);
        axis.setStrokeWidth(Math.max(1f, density() * 0.5f));
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(TrequoTheme.accent(), 0.20f));
        edge.setStyle(Paint.Style.STROKE);
        edge.setColor(TrequoTheme.accent());
        edge.setStrokeWidth(Math.max(2f, density() * 1.5f));
        dot.setStyle(Paint.Style.FILL);
        dot.setColor(TrequoTheme.accent());
        goldDot.setStyle(Paint.Style.FILL);
        goldDot.setColor(TrequoTokens.GOLD);
        pitch.setStyle(Paint.Style.STROKE);
        pitch.setColor(withAlpha(TrequoTheme.TEXT, 70f / 255f));
        pitch.setStrokeWidth(Math.max(1f, density() * 0.8f));
        label.setColor(TrequoTheme.TEXT_SECONDARY);
        label.setTypeface(TrequoType.display(c));
        label.setTextSize(PremiumUi.LABEL_SP * c.getResources().getDisplayMetrics().scaledDensity);
        label.setTextAlign(Paint.Align.CENTER);
        // Audit item 5 (10 Dec 2026): the description used to be one static
        // sentence — it never said the values or the selected axis. TalkBack
        // can land here now; updateDescription() keeps it live.
        setFocusable(true);
        updateDescription();
    }

    /** Honest-encoding radar: judged radius, coverage ring, freshness, ghost. */
    CompetencyRadarView(Context c, java.util.List<ProfileMissionModel.Axis> axes,
                        java.util.List<Float> ghostRadii, long now) {
        this(c, labelsOf(axes), radiiOf(axes));
        this.missionAxes = axes;
        this.ghost = ghostRadii;
        this.nowMs = now;
        updateDescription();
    }

    private static java.util.List<String> labelsOf(java.util.List<ProfileMissionModel.Axis> axes) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (axes != null) for (ProfileMissionModel.Axis a : axes) out.add(a.domain);
        return out;
    }

    private static java.util.List<Float> radiiOf(java.util.List<ProfileMissionModel.Axis> axes) {
        java.util.List<Float> out = new java.util.ArrayList<>();
        if (axes != null) for (ProfileMissionModel.Axis a : axes) out.add(a.radius());
        return out;
    }

    /** Plain-language description for screen readers: domains, coverage per
     *  domain, selected axis. Coverage is a 0..1 fraction per axis. */
    private void updateDescription() {
        if (missionAxes != null) {
            StringBuilder sb = new StringBuilder(
                    "Competency radar. Radius is recency-weighted judged level only; "
                            + "no judged evidence stays at the centre. Outer ring is stored-field coverage. "
                            + "Tap an axis to predict, then reveal evidence and a 10-minute mission.");
            for (ProfileMissionModel.Axis a : missionAxes) {
                sb.append(" ").append(a.domain).append(": ")
                        .append(ProfileMissionModel.uncertaintyLine(a, nowMs)).append(".");
            }
            if (ghost != null && !ghost.isEmpty()) {
                sb.append(" Faint polygon: your previous stored snapshot, not a target.");
            }
            if (selectedAxis >= 0 && selectedAxis < missionAxes.size()) {
                sb.append(" Selected: ").append(missionAxes.get(selectedAxis).domain).append(".");
            }
            setContentDescription(sb.toString());
            return;
        }
        int n = labels == null ? 0 : labels.size();
        StringBuilder sb = new StringBuilder(getContext().getResources().getQuantityString(
                R.plurals.radar_desc, n, getContext().getString(R.string.radar_title), n));
        if (coverage != null) {
            for (int i = 0; i < n && i < coverage.size(); i++) {
                sb.append(" ").append(getContext().getString(R.string.radar_axis, labels.get(i),
                        Math.round(Math.max(0f, Math.min(1f, coverage.get(i))) * 100)));
            }
        }
        if (selectedAxis >= 0 && selectedAxis < n) {
            sb.append(". ").append(getContext().getString(R.string.radar_selected, labels.get(selectedAxis)));
        }
        setContentDescription(sb.toString());
    }

    /** The tapped axis (or -1). Tapping an axis opens that domain's row in the Feedback map. */
    void setOnAxisSelected(java.util.function.IntConsumer action) {
        onAxisSelected = action;
    }

    @Override
    public android.view.accessibility.AccessibilityNodeProvider
            getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    private java.util.List<CompositeA11y.Item> a11yItems() {
        java.util.List<CompositeA11y.Item> out = new java.util.ArrayList<>();
        int n = labels == null ? 0 : labels.size();
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) / 2f;
        float half = 24f * density();
        for (int i = 0; i < n; i++) {
            final int index = i;
            float a = angle(i, n);
            float x = cx + (float) Math.cos(a) * radius * 0.72f;
            float y = cy + (float) Math.sin(a) * radius * 0.72f;
            int pct = coverage != null && i < coverage.size()
                    ? Math.round(Math.max(0f, Math.min(1f, coverage.get(i))) * 100) : 0;
            String label = labels.get(i) + ", " + pct + " percent"
                    + (i == selectedAxis ? ", selected" : "");
            android.graphics.Rect bounds = CompositeA11y.around(x, y, half);
            out.add(i == selectedAxis
                    ? CompositeA11y.Item.selectedButton(label, bounds,
                            () -> { setSelectedAxis(index);
                                    if (onAxisSelected != null) onAxisSelected.accept(index); })
                    : CompositeA11y.Item.button(label, bounds,
                            () -> { setSelectedAxis(index);
                                    if (onAxisSelected != null) onAxisSelected.accept(index); }));
        }
        return out;
    }

    void setSelectedAxis(int index) {
        selectedAxis = index < 0 || index >= labels.size() ? -1 : index;
        updateDescription();
        invalidate();
    }

    int selectedAxis() {
        return selectedAxis;
    }

    /**
     * Axis nearest a tap, or -1 when the tap is too close to the centre or outside the radar.
     * Pure geometry, unit-tested without a View.
     */
    static int axisIndexAt(float width, float height, float x, float y, int count) {
        if (count < 3 || width <= 0 || height <= 0) return -1;
        float cx = width / 2f;
        float cy = height / 2f;
        float dx = x - cx;
        float dy = y - cy;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        float radius = Math.min(width, height) / 2f;
        if (dist < radius * 0.18f || dist > radius) return -1;
        double tapAngle = Math.atan2(dy, dx);
        int best = -1;
        double bestDiff = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            double a = angle(i, count);
            double diff = Math.abs(normalise(tapAngle - a));
            if (diff < bestDiff) {
                bestDiff = diff;
                best = i;
            }
        }
        return bestDiff <= Math.PI / count ? best : -1;
    }

    private static double normalise(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            int hit = axisIndexAt(getWidth(), getHeight(), event.getX(), event.getY(), labels.size());
            if (hit >= 0) {
                setSelectedAxis(hit);
                if (onAxisSelected != null) onAxisSelected.accept(hit);
                performClick();
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    private float density() { return getResources().getDisplayMetrics().density; }

    @Override protected void onMeasure(int w, int h) {
        int wanted = Math.round(280 * density());
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.max(wanted,
                MeasureSpec.getSize(h)), MeasureSpec.EXACTLY));
    }

    @Override protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        int n = labels.size();
        if (n < 3) return;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) / 2f - 26f * density();
        if (radius <= 0) return;

        // The pitch behind the radar: faint chalk outline, halfway line, centre circle.
        cv.drawRect(cx - radius, cy - radius * 0.62f, cx + radius, cy + radius * 0.62f, pitch);
        cv.drawLine(cx, cy - radius * 0.62f, cx, cy + radius * 0.62f, pitch);
        cv.drawCircle(cx, cy, radius * 0.28f, pitch);

        for (int ring = 1; ring <= 3; ring++) {
            Path p = scratchPath; p.reset();
            for (int i = 0; i < n; i++) {
                float a = angle(i, n);
                float r = radius * ring / 3f;
                float x = cx + (float) Math.cos(a) * r;
                float y = cy + (float) Math.sin(a) * r;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.close();
            cv.drawPath(p, grid);
        }
        if (missionAxes != null && ghost != null && ghost.size() == n) {
            ghostPaint.reset(); ghostPaint.setAntiAlias(true);
            ghostPaint.setStyle(Paint.Style.STROKE);
            ghostPaint.setColor(withAlpha(TrequoTheme.TEXT, 0.35f));
            ghostPaint.setStrokeWidth(Math.max(1f, density()));
            ghostPaint.setPathEffect(ghostDash);
            Path ghostPath = scratchPath; ghostPath.reset();
            for (int i = 0; i < n; i++) {
                float a = angle(i, n);
                float r = radius * Math.max(0f, Math.min(1f, ghost.get(i)));
                float x = cx + (float) Math.cos(a) * r;
                float y = cy + (float) Math.sin(a) * r;
                if (i == 0) ghostPath.moveTo(x, y); else ghostPath.lineTo(x, y);
            }
            ghostPath.close();
            cv.drawPath(ghostPath, ghostPaint);
        }
        Path area = areaPath; area.reset();
        for (int i = 0; i < n; i++) {
            float a = angle(i, n);
            float value = Math.max(0f, Math.min(1f, coverage.get(i)));
            float r = radius * value;
            float x = cx + (float) Math.cos(a) * r;
            float y = cy + (float) Math.sin(a) * r;
            float ax = cx + (float) Math.cos(a) * radius;
            float ay = cy + (float) Math.sin(a) * radius;
            cv.drawLine(cx, cy, ax, ay, axis);
            if (i == 0) area.moveTo(x, y); else area.lineTo(x, y);
            boolean selected = i == selectedAxis;
            if (missionAxes != null && i < missionAxes.size()) {
                ProfileMissionModel.Axis ma = missionAxes.get(i);
                // Coverage ring: arc length = present/4 at the outer ring.
                Paint ring = ringPaint; ring.reset(); ring.setAntiAlias(true);
                ring.setStyle(Paint.Style.STROKE);
                ring.setStrokeWidth(Math.max(2f, density() * 2f));
                ring.setColor(withAlpha(TrequoTokens.GOLD, 0.25f + 0.75f * ma.coverage));
                float ringR = radius + 7f * density();
                cv.drawArc(cx - ringR, cy - ringR, cx + ringR, cy + ringR,
                        (float) Math.toDegrees(a) - 90f / n * ma.coverage,
                        180f / n * ma.coverage, false, ring);
                // Freshness fading; hollow dot = no judged evidence (radius 0).
                Paint axisDot = axisDotPaint; axisDot.reset(); axisDot.setAntiAlias(true);
                axisDot.setStyle(ma.hasJudged() ? Paint.Style.FILL : Paint.Style.STROKE);
                axisDot.setStrokeWidth(Math.max(1.5f, density() * 1.5f));
                int base = selected ? TrequoTokens.GOLD : TrequoTheme.accent();
                axisDot.setColor(ma.hasJudged()
                        ? withAlpha(base, Math.max(0.35f, ma.freshness(nowMs)))
                        : withAlpha(base, 0.6f));
                cv.drawCircle(x, y, (selected ? 5.5f : 3.5f) * density(), axisDot);
            } else {
                cv.drawCircle(x, y, (selected ? 5.5f : 3.5f) * density(), selected ? goldDot : dot);
            }
            float tx = cx + (float) Math.cos(a) * (radius + 18f * density());
            float ty = cy + (float) Math.sin(a) * (radius + 18f * density());
            label.setColor(selected ? TrequoTokens.GOLD : TrequoTheme.TEXT_SECONDARY);
            cv.drawText(shortLabel(labels.get(i)), tx, ty + 4f * density(), label);
        }
        area.close();
        cv.drawPath(area, fill);
        cv.drawPath(area, edge);
    }

    private static float angle(int i, int n) {
        return (float) (-Math.PI / 2 + 2 * Math.PI * i / n);
    }

    private static String shortLabel(String domain) {
        if (domain == null) return "";
        String d = domain.toLowerCase(java.util.Locale.ROOT);
        if (d.contains("decision")) return "Decide";
        if (d.contains("analysis")) return "Analyse";
        if (d.contains("tactical")) return "Tactics";
        if (d.contains("training")) return "Train";
        if (d.contains("player")) return "Players";
        if (d.contains("model")) return "Model";
        return domain.length() > 10 ? domain.substring(0, 9) : domain;
    }

    private static int withAlpha(int color, float a) {
        return Color.argb(Math.round(255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }
}
