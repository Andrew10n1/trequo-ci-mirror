package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Relationship map of the twelve Game Model areas (Trequo spec 15, 2026-11-26). Draws only; it holds no state of its own.
 * Node ring: neutral greys and thickness by line count (empty, 1 line, 2 or more lines); it does not rate quality. A small number badge counts links (lessons,
 * drills, scenarios); a red dot marks links that lost their principle (orphans). Grey arrows are the fixed four-phase flow
 * (a simplified teaching structure). Orange lines are rule-based tension flags and red dashed lines are rule-based gaps
 * (keyword heuristics, not proof). Colours are semantic tokens, never the user's accent, except the selection ring.
 * Implemented, not compiled or run. Layout and legibility on small phones are unchecked.
 */
final class GameModelDiagramView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final String[] PHASE_IDS = {"build", "attack", "transitions", "defence"};
    private final Map<String, float[]> nodes = new HashMap<>(); // id -> {cx, cy, r} in px
    private GameModelSummary summary;
    private List<GameModelRules.Edge> edges = new ArrayList<>();
    private String selected = "";
    private Consumer<String> onAreaClick;

    // Normalised layout around the centre: x, y in -0.5..0.5 of the width. Core four form a square, philosophy sits inside.
    private static final String[] IDS = {"philosophy", "build", "attack", "transitions", "defence", "setpieces", "structure",
            "roles", "training", "adaptations", "preparation", "evaluation"};
    private static final float[][] POS = {
            {0f, 0f}, {-0.23f, -0.20f}, {0.23f, -0.20f}, {0.23f, 0.20f}, {-0.23f, 0.20f},
            {0f, -0.42f}, {-0.40f, -0.04f}, {0.40f, -0.04f},
            {-0.36f, 0.44f}, {-0.12f, 0.44f}, {0.12f, 0.44f}, {0.36f, 0.44f}};
    private static final String[] SHORT = {"Philosophy", "Build-up", "Attack", "Transitions", "Defending", "Set pieces", "Structure",
            "Roles", "Training", "Adaptations", "Preparation", "Evaluation"};

    private final android.view.accessibility.AccessibilityNodeProvider a11yProvider;

    GameModelDiagramView(Context context) {
        super(context);
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        setMinimumHeight(PremiumUi.dp(getContext(), 320));
    }

    void setModel(GameModelSummary summary, List<GameModelRules.Edge> edges) {
        this.summary = summary;
        this.edges = edges == null ? new ArrayList<>() : edges;
        setContentDescription(describe());
        invalidate();
    }

    void setSelected(String areaId) {
        selected = areaId == null ? "" : areaId;
        CompositeA11y.changed(this);
        invalidate();
    }

    @Override
    public android.view.accessibility.AccessibilityNodeProvider
            getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    private java.util.List<CompositeA11y.Item> a11yItems() {
        java.util.List<CompositeA11y.Item> out = new java.util.ArrayList<>();
        float w = Math.max(1f, getWidth());
        float cx = w / 2f, cy = getHeight() / 2f;
        float half = 24f * getResources().getDisplayMetrics().density;
        for (int i = 0; i < IDS.length; i++) {
            final String id = IDS[i];
            float x = cx + POS[i][0] * w;
            float y = cy + POS[i][1] * w;
            String label = SHORT[i] + (id.equals(selected) ? ", selected" : "");
            android.graphics.Rect bounds = CompositeA11y.around(x, y, half);
            out.add(id.equals(selected)
                    ? CompositeA11y.Item.selectedButton(label, bounds,
                            () -> { if (onAreaClick != null) onAreaClick.accept(id); })
                    : CompositeA11y.Item.button(label, bounds,
                            () -> { if (onAreaClick != null) onAreaClick.accept(id); }));
        }
        return out;
    }

    void setOnAreaClick(Consumer<String> l) {
        onAreaClick = l;
    }

    /** Preferred height for a given width (the layout is about as tall as it is wide). */
    static int heightFor(int widthPx) {
        return Math.round(widthPx * 1.2f);
    }


    private String describe() {
        if (summary == null) return "Game Model map";
        StringBuilder sb = new StringBuilder("Game Model map. ");
        for (GameModelSummary.AreaSummary a : summary.areas) {
            if (isSub(a.id)) continue;
            sb.append(a.label).append(": ").append(GameModelRules.stateLabel(a.treeState));
            if (a.treeLines > 0) sb.append(", ").append(a.treeLines).append(a.treeLines == 1 ? " principle" : " principles");
            int links = a.treeLinks;
            if (links > 0) sb.append(", ").append(links).append(links == 1 ? " link" : " links");
            if (a.treeOrphans > 0) sb.append(", ").append(a.treeOrphans).append(" broken");
            sb.append(". ");
        }
        for (GameModelRules.Edge e : edges) if (!"flow".equals(e.kind)) sb.append(e.kind).append(": ").append(e.text).append(". ");
        return sb.toString().trim();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, resolveSize(heightFor(w), heightSpec));
    }

    private void place(float w, float h) {
        nodes.clear();
        float cx = w / 2f, cy = h * 0.5f;
        float r = Math.min(w * 0.062f, PremiumUi.dp(getContext(), 26));
        for (int i = 0; i < IDS.length; i++) nodes.put(IDS[i], new float[]{cx + POS[i][0] * w, cy + POS[i][1] * w * 1.0f, r});
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        place(w, h);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.SURFACE);
        c.drawRoundRect(0, 0, w, h, PremiumUi.dp(getContext(), 16), PremiumUi.dp(getContext(), 16), paint);
        if (summary == null) return;
        float u = PremiumUi.dp(getContext(), 1);

        // philosophy spokes: faint, no arrowheads
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(u);
        paint.setColor(TrequoTheme.BORDER);
        float[] ph = nodes.get("philosophy");
        for (String id : PHASE_IDS) {
            float[] n = nodes.get(id);
            c.drawLine(ph[0], ph[1], n[0], n[1], paint);
        }
        // fixed flow arrows
        for (GameModelRules.Edge e : GameModelRules.flowEdges()) drawEdge(c, e, TrequoTheme.TEXT_MUTED, u * 1.6f, false, true);
        // rule flags
        for (GameModelRules.Edge e : edges) {
            if ("tension".equals(e.kind)) drawEdge(c, e, TrequoTheme.WARNING, u * 3.2f, false, false);
            else if ("gap".equals(e.kind)) drawEdge(c, e, TrequoTheme.ERROR, u * 3.2f, true, false);
        }
        for (GameModelSummary.AreaSummary a : summary.areas) if (!isSub(a.id)) drawNode(c, a, u);
        drawLegend(c, w, h, u);
    }

    private void drawEdge(Canvas c, GameModelRules.Edge e, int color, float sw, boolean dashed, boolean arrow) {
        float[] a = nodes.get(e.from), b = nodes.get(e.to);
        if (a == null || b == null) return;
        if (e.from.equals(e.to)) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(sw);
            paint.setColor(color);
            paint.setPathEffect(new DashPathEffect(new float[]{PremiumUi.dp(getContext(), 5), PremiumUi.dp(getContext(), 4)}, 0));
            c.drawCircle(a[0], a[1], a[2] * 1.45f, paint);
            paint.setPathEffect(null);
            return;
        }
        float dx = b[0] - a[0], dy = b[1] - a[1];
        float len = (float) Math.hypot(dx, dy);
        if (len < 1f) return;
        float nx = dx / len, ny = dy / len;
        // offset parallel flags so a flow arrow and a flag between the same pair do not overlap
        float off = arrow ? 0f : PremiumUi.dp(getContext(), 5);
        float ox = -ny * off, oy = nx * off;
        float x1 = a[0] + nx * a[2] * 1.15f + ox, y1 = a[1] + ny * a[2] * 1.15f + oy;
        float x2 = b[0] - nx * b[2] * 1.15f + ox, y2 = b[1] - ny * b[2] * 1.15f + oy;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(sw);
        paint.setColor(color);
        paint.setPathEffect(dashed ? new DashPathEffect(new float[]{PremiumUi.dp(getContext(), 6), PremiumUi.dp(getContext(), 5)}, 0) : null);
        c.drawLine(x1, y1, x2, y2, paint);
        paint.setPathEffect(null);
        if (arrow) {
            float hl = PremiumUi.dp(getContext(), 9);
            Path head = new Path();
            head.moveTo(x2, y2);
            head.lineTo(x2 - hl * nx + hl * 0.5f * ny, y2 - hl * ny - hl * 0.5f * nx);
            head.lineTo(x2 - hl * nx - hl * 0.5f * ny, y2 - hl * ny + hl * 0.5f * nx);
            head.close();
            paint.setStyle(Paint.Style.FILL);
            c.drawPath(head, paint);
        }
    }

    private void drawNode(Canvas c, GameModelSummary.AreaSummary a, float u) {
        float[] n = nodes.get(a.id);
        if (n == null) return;
        float r = n[2];
        // neutral greys only: the ring counts lines, it does not rate the principles. Semantic colours are kept for flags.
        int ring = "developed".equals(a.treeState) ? TrequoTheme.TEXT_SECONDARY : "started".equals(a.treeState) ? TrequoTheme.TEXT_MUTED : TrequoTheme.BORDER;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.SURFACE_RAISED);
        c.drawCircle(n[0], n[1], r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(u * (("developed".equals(a.treeState) ? 4f : "started".equals(a.treeState) ? 3f : 1.5f)));
        paint.setColor(ring);
        c.drawCircle(n[0], n[1], r, paint);
        if (a.id.equals(selected)) {
            paint.setStrokeWidth(u * 2f);
            paint.setColor(TrequoTheme.accent());
            c.drawCircle(n[0], n[1], r + u * 5f, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setColor(a.treeLines > 0 ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED);
        paint.setTextSize(r * 0.95f);
        String count = Integer.toString(a.treeLines);
        c.drawText(count, n[0] - paint.measureText(count) / 2f, n[1] + paint.getTextSize() * 0.35f, paint);
        // label below
        paint.setTypeface(Typeface.DEFAULT);
        paint.setColor(TrequoTheme.TEXT_SECONDARY);
        paint.setTextSize(Math.max(PremiumUi.dp(getContext(), 10), r * 0.5f));
        String label = SHORT[indexOf(a.id)];
        // label below the node; Build-up and Attack have flow arrows leaving or arriving below, so their labels sit above
        float ly = ("Build-up".equals(label) || "Attack".equals(label)) ? n[1] - r - paint.getTextSize() * 0.5f : n[1] + r + paint.getTextSize() * 1.25f;
        c.drawText(label, n[0] - paint.measureText(label) / 2f, ly, paint);
        // link badge (top right) and broken-link dot (top left)
        int links = a.treeLinks;
        if (links > 0) {
            float bx = n[0] + r * 0.8f, by = n[1] - r * 0.8f, br = r * 0.38f;
            paint.setColor(TrequoTheme.INFO);
            c.drawCircle(bx, by, br, paint);
            paint.setColor(TrequoTheme.BG);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(br * 1.3f);
            String t = links > 9 ? "9+" : Integer.toString(links);
            c.drawText(t, bx - paint.measureText(t) / 2f, by + paint.getTextSize() * 0.35f, paint);
            paint.setTypeface(Typeface.DEFAULT);
        }
        if (a.treeOrphans > 0) {
            paint.setColor(TrequoTheme.ERROR);
            c.drawCircle(n[0] - r * 0.8f, n[1] - r * 0.8f, r * 0.3f, paint);
        }
    }

    private static int indexOf(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return 0;
    }

    private void drawLegend(Canvas c, float w, float h, float u) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(Math.max(PremiumUi.dp(getContext(), 10), u * 10));
        float x = PremiumUi.dp(getContext(), 10), y = h - PremiumUi.dp(getContext(), 8) - paint.getTextSize() * 0f;
        String[] labels = {"Flow", "Tension flag", "Gap flag"};
        int[] colors = {TrequoTheme.TEXT_MUTED, TrequoTheme.WARNING, TrequoTheme.ERROR};
        // legend sits top-left, small, so it does not cover the bottom row
        y = PremiumUi.dp(getContext(), 16);
        for (int i = 0; i < labels.length; i++) {
            paint.setColor(colors[i]);
            c.drawRect(x, y - PremiumUi.dp(getContext(), 8), x + PremiumUi.dp(getContext(), 12), y - PremiumUi.dp(getContext(), 5), paint);
            paint.setColor(TrequoTheme.TEXT_MUTED);
            c.drawText(labels[i], x + PremiumUi.dp(getContext(), 16), y, paint);
            y += PremiumUi.dp(getContext(), 14);
        }
        paint.setColor(TrequoTheme.TEXT_MUTED);
        String ringNote = "Ring: thin empty, medium 1 line, thick 2+ lines. Counts lines, not quality.";
        c.drawText(ringNote, w - PremiumUi.dp(getContext(), 10) - paint.measureText(ringNote), h - PremiumUi.dp(getContext(), 8), paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            String hit = null;
            float best = Float.MAX_VALUE;
            float tol = PremiumUi.dp(getContext(), 8);
            for (Map.Entry<String, float[]> en : nodes.entrySet()) {
                float[] n = en.getValue();
                float d = (float) Math.hypot(e.getX() - n[0], e.getY() - n[1]);
                if (d <= n[2] + tol + PremiumUi.dp(getContext(), 10) && d < best) {
                    best = d;
                    hit = en.getKey();
                }
            }
            if (hit != null) {
                selected = hit;
                invalidate();
                if (onAreaClick != null) onAreaClick.accept(hit);
                performClick();
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    /** Sub-areas are edited under their parent and are not drawn as nodes. */
    private static boolean isSub(String id) {
        GameModelRules.Area def = GameModelRules.find(id);
        return def != null && def.parent != null;
    }
}
