package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Canvas for the individually authored lesson scene (570/570).
 *
 * Flat rectangular stage (no dome/disc), composition-aware backdrop
 * (pitch markings, channels, timeline axis, tree/comparison split, orbit,
 * grid, ladder, map, lab/board), authored zones, curved directed edges
 * with arrowheads, shaped nodes with short labels, and a focal ring that
 * follows the five-beat script. Before commit the nodes sit at their
 * situation positions and the outcome role stays unemphasised; after
 * commit (reveal/transfer) nodes interpolate to their authored end
 * positions with the playback fraction. Reduced motion / animator scale 0
 * lands on the same end state through the stepped fraction.
 *
 * Colours are TrequoTheme tokens only; tactical meanings stay fixed
 * (home lime, opponent pink, ball white, pass cyan, run lime).
 */
final class LessonAuthoredSceneView extends View {

    private final Paint paint = PaintQuality.fillPaint();
    private final RectF stage = new RectF();
    private final RectF zoneRect = new RectF();
    private final Path edgePath = new Path();

    private LessonAuthoredScene scene;
    private LessonVisual.Locale locale = LessonVisual.Locale.EN;
    private LessonVisual.BeatKind beat = LessonVisual.BeatKind.SITUATION;
    private float fraction;
    private boolean revealed;

    LessonAuthoredSceneView(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void bind(LessonAuthoredScene authored, LessonVisual.Locale activeLocale) {
        scene = authored;
        locale = activeLocale == null ? LessonVisual.Locale.EN : activeLocale;
        setVisibility(scene == null ? GONE : VISIBLE);
        if (scene != null) setContentDescription(scene.describe(locale));
        invalidate();
    }

    void setBeat(LessonVisual.BeatKind next, boolean gateOpen) {
        beat = next == null ? LessonVisual.BeatKind.SITUATION : next;
        revealed = gateOpen
                && beat.ordinal() >= LessonVisual.BeatKind.REVEAL.ordinal();
        invalidate();
    }

    void setFraction(float value) {
        fraction = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        if (width <= 0) width = PremiumUi.dp(getContext(), 64) * 5;
        setMeasuredDimension(width, Math.round(width * 0.72f));
    }

    private float px(float v) { return PremiumUi.dpFloat(getContext(), v); }
    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
    private float x(float unit) { return stage.left + unit * stage.width(); }
    private float y(float unit) { return stage.top + unit * stage.height(); }

    /** Situation -> reveal interpolation; pre-commit always situation. */
    private float nodeX(LessonAuthoredScene.Node node) {
        return revealed ? node.x + (node.x2 - node.x) * fraction : node.x;
    }
    private float nodeY(LessonAuthoredScene.Node node) {
        return revealed ? node.y + (node.y2 - node.y) * fraction : node.y;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (scene == null || getWidth() <= 0 || getHeight() <= 0) return;
        float inset = px(6);
        stage.set(inset, inset, getWidth() - inset, getHeight() - inset);
        PaintQuality.drawSoftShadow(canvas, stage, px(18), paint,
                getResources().getDisplayMetrics().density);
        drawBackdrop(canvas);
        drawZones(canvas);
        drawEdges(canvas);
        drawFocal(canvas);
        drawNodes(canvas);
        drawMotionCaption(canvas);
        // Vignette + grain last: photographic finish, labels stay legible
        // because the grain alpha is a whisper and vignette is corner-only.
        PaintQuality.drawDuotoneWash(canvas, stage, px(18), paint);
        PaintQuality.drawCinematicFinish(canvas, stage, px(18), paint, 13);
    }

    private boolean pitchLike() {
        return "pitch".equals(scene.composition)
                || "half-pitch".equals(scene.composition)
                || "channel".equals(scene.composition);
    }

    private void drawBackdrop(Canvas canvas) {
        // Mesh field instead of a flat fill: multi-stop ramp + soft light
        // pool, so the stage reads lit like the reference editorial art.
        PaintQuality.drawMeshField(canvas, stage, px(18), paint,
                pitchLike() ? TrequoTheme.PITCH_C : TrequoTheme.DIAGRAM_GROUND,
                pitchLike() ? TrequoTheme.PITCH_STRIPE : PremiumUi.GOLD);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        if (pitchLike()) {
            paint.setColor(TrequoTheme.PITCH_STRIPE);
            canvas.save();
            edgePath.reset();
            edgePath.addRoundRect(stage, px(18), px(18), Path.Direction.CW);
            canvas.clipPath(edgePath);
            int stripes = "channel".equals(scene.composition) ? 5 : 6;
            for (int i = 0; i < stripes; i += 2) {
                float left = stage.left + stage.width() * i / stripes;
                canvas.drawRect(left, stage.top,
                        left + stage.width() / stripes, stage.bottom, paint);
            }
            canvas.restore();
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(PaintQuality.hairlinePx(getResources().getDisplayMetrics().density) * 1.6f);
        paint.setColor(pitchLike() ? TrequoTheme.PITCH_LINE : TrequoTheme.DIAGRAM_BORDER);
        canvas.drawRoundRect(stage, px(18), px(18), paint);
        switch (scene.composition) {
            case "pitch":
                canvas.drawLine(stage.centerX(), stage.top, stage.centerX(), stage.bottom, paint);
                canvas.drawCircle(stage.centerX(), stage.centerY(),
                        stage.height() * 0.16f, paint);
                drawBox(canvas, true);
                drawBox(canvas, false);
                break;
            case "half-pitch":
                canvas.drawLine(stage.left, stage.centerY(), stage.right, stage.centerY(), paint);
                canvas.drawArc(stage.centerX() - stage.height() * 0.18f,
                        stage.centerY() - stage.height() * 0.18f,
                        stage.centerX() + stage.height() * 0.18f,
                        stage.centerY() + stage.height() * 0.18f, 0, 180, false, paint);
                drawBox(canvas, false);
                break;
            case "channel":
                for (int i = 1; i < 5; i++) {
                    float cx = stage.left + stage.width() * i / 5f;
                    canvas.drawLine(cx, stage.top, cx, stage.bottom, paint);
                }
                break;
            case "timeline":
            case "ladder":
                canvas.drawLine(x(0.06f), y(0.82f), x(0.94f), y(0.82f), paint);
                for (int i = 0; i <= 4; i++) {
                    float tx = x(0.06f + i * 0.22f);
                    canvas.drawLine(tx, y(0.78f), tx, y(0.86f), paint);
                }
                break;
            case "comparison":
                canvas.drawLine(stage.centerX(), stage.top, stage.centerX(), stage.bottom, paint);
                break;
            case "orbit":
                canvas.drawCircle(x(scene.focalX), y(scene.focalY),
                        scene.focalR * stage.width(), paint);
                canvas.drawCircle(x(scene.focalX), y(scene.focalY),
                        scene.focalR * stage.width() * 1.8f, paint);
                break;
            case "grid":
            case "map":
            case "lab":
            case "board":
            case "tree":
            default:
                for (int i = 1; i < 4; i++) {
                    float gx = stage.left + stage.width() * i / 4f;
                    float gy = stage.top + stage.height() * i / 4f;
                    canvas.drawLine(gx, stage.top, gx, stage.bottom, paint);
                    canvas.drawLine(stage.left, gy, stage.right, gy, paint);
                }
                break;
        }
    }

    private void drawBox(Canvas canvas, boolean leftSide) {
        float boxW = stage.width() * 0.16f;
        float boxH = stage.height() * 0.52f;
        float left = leftSide ? stage.left : stage.right - boxW;
        canvas.drawRect(left, stage.centerY() - boxH / 2f,
                left + boxW, stage.centerY() + boxH / 2f, paint);
    }

    private void drawZones(Canvas canvas) {
        for (LessonAuthoredScene.Zone zone : scene.zones) {
            zoneRect.set(x(zone.x), y(zone.y),
                    x(Math.min(1f, zone.x + zone.w)),
                    y(Math.min(1f, zone.y + zone.h)));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(zoneColor(zone.role));
            paint.setAlpha(52);
            canvas.drawRoundRect(zoneRect, px(10), px(10), paint);
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, px(1)));
            canvas.drawRoundRect(zoneRect, px(10), px(10), paint);
            String label = zone.label(locale);
            if (!label.isEmpty()) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(pitchLike()
                        ? TrequoTheme.PITCH_TEXT : TrequoTheme.DIAGRAM_TEXT_SECONDARY);
                paint.setTextSize(sp(11));
                paint.setTextAlign(Paint.Align.LEFT);
                canvas.drawText(label, zoneRect.left + px(6),
                        zoneRect.top + sp(13), paint);
            }
        }
    }

    private int zoneColor(String role) {
        if ("danger".equals(role)) return TrequoTheme.TACTICAL_DANGER;
        if ("target".equals(role)) return TrequoTheme.TACTICAL_OPPORTUNITY;
        if ("space".equals(role)) return TrequoTheme.TACTICAL_SPACE;
        return TrequoTheme.DIAGRAM_BORDER;
    }

    private int edgeColor(String kind) {
        if ("pass".equals(kind)) return TrequoTheme.PASS;
        if ("run".equals(kind)) return TrequoTheme.RUN;
        if ("press".equals(kind)) return TrequoTheme.DEFENCE;
        if ("choice".equals(kind)) return TrequoTheme.DIAGRAM_GOLD;
        if ("measure".equals(kind)) return TrequoTheme.INFO;
        if ("feedback".equals(kind)) return TrequoTheme.FEATURE_TEAL;
        if ("cause".equals(kind)) return TrequoTheme.WARNING;
        return pitchLike() ? TrequoTheme.PITCH_MARK : TrequoTheme.DIAGRAM_TEXT_SECONDARY;
    }

    private void drawEdges(Canvas canvas) {
        String focusId = scene.beat(beat).focusId;
        for (LessonAuthoredScene.Edge edge : scene.edges) {
            LessonAuthoredScene.Node from = scene.node(edge.from);
            LessonAuthoredScene.Node to = scene.node(edge.to);
            if (from == null || to == null) continue;
            float x1 = x(nodeX(from)), y1 = y(nodeY(from));
            float x2 = x(nodeX(to)), y2 = y(nodeY(to));
            float mx = (x1 + x2) / 2f, my = (y1 + y2) / 2f;
            float dx = x2 - x1, dy = y2 - y1;
            float cx = mx - dy * edge.curve, cy = my + dx * edge.curve;
            boolean focused = edge.from.equals(focusId) || edge.to.equals(focusId);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(px(focused ? 3.2f : 2f));
            paint.setColor(edgeColor(edge.kind));
            paint.setAlpha(focused || beat == LessonVisual.BeatKind.SITUATION
                    ? 255 : 150);
            edgePath.reset();
            edgePath.moveTo(x1, y1);
            edgePath.quadTo(cx, cy, x2, y2);
            canvas.drawPath(edgePath, paint);
            drawArrowHead(canvas, cx, cy, x2, y2);
            paint.setAlpha(255);
        }
    }

    private void drawArrowHead(Canvas canvas, float cx, float cy, float x2, float y2) {
        double angle = Math.atan2(y2 - cy, x2 - cx);
        float size = px(9);
        paint.setStyle(Paint.Style.FILL);
        edgePath.reset();
        edgePath.moveTo(x2, y2);
        edgePath.lineTo(x2 - (float) Math.cos(angle - 0.45) * size,
                y2 - (float) Math.sin(angle - 0.45) * size);
        edgePath.lineTo(x2 - (float) Math.cos(angle + 0.45) * size,
                y2 - (float) Math.sin(angle + 0.45) * size);
        edgePath.close();
        canvas.drawPath(edgePath, paint);
    }

    private void drawFocal(Canvas canvas) {
        LessonAuthoredScene.Node focus = scene.node(scene.beat(beat).focusId);
        float fx = focus == null ? x(scene.focalX) : x(nodeX(focus));
        float fy = focus == null ? y(scene.focalY) : y(nodeY(focus));
        float radius = scene.focalR * stage.width()
                * (beat == LessonVisual.BeatKind.ATTENTION ? 0.72f : 1f);
        PaintQuality.drawGlowCircle(canvas, fx, fy, Math.max(px(26), radius),
                paint, TrequoTheme.DIAGRAM_GOLD,
                getResources().getDisplayMetrics().density);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(px(2.4f));
        paint.setColor(TrequoTheme.DIAGRAM_GOLD);
        canvas.drawCircle(fx, fy, Math.max(px(26), radius), paint);
        String label = scene.focalLabel(locale);
        if (!label.isEmpty()) {
            float[] at = focalLabelAt(fx, fy, radius, label);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(sp(12));
            paint.setTextAlign(Paint.Align.CENTER);
            float half = paint.measureText(label) / 2f;
            zoneRect.set(at[0] - half - px(5), at[1] - sp(12) - px(3),
                    at[0] + half + px(5), at[1] + px(3));
            paint.setColor(pitchLike()
                    ? TrequoTheme.PITCH_SURROUND : TrequoTheme.DIAGRAM_GROUND);
            paint.setAlpha(185);
            canvas.drawRoundRect(zoneRect, px(7), px(7), paint);
            paint.setAlpha(255);
            paint.setColor(TrequoTheme.DIAGRAM_GOLD);
            canvas.drawText(label, at[0], at[1], paint);
        }
    }

    /**
     * Focal label centre/baseline, shifted a line up or down when the
     * default spot would print over a zone label (b-05 focal label over
     * "Penalty box"). Shared by drawing and the reserved-rect seed so node
     * labels avoid the spot actually drawn.
     */
    private float[] focalLabelAt(float fx, float fy, float radius, String label) {
        paint.setTextSize(sp(12));
        float half = paint.measureText(label) / 2f;
        float lx = Math.max(stage.left + half + px(2),
                Math.min(stage.right - half - px(2), fx));
        float base = Math.max(stage.top + sp(14), fy - Math.max(px(30), radius));
        float line = sp(12) * 1.7f;
        List<float[]> zones = zoneLabelRects();
        float[] best = {lx, base};
        float bestScore = Float.MAX_VALUE;
        for (float ly : new float[]{base, base - line, base + line,
                base - line * 2f, base + line * 2f}) {
            float clamped = Math.max(stage.top + sp(14),
                    Math.min(stage.bottom - px(3), ly));
            float[] rect = {lx - half - px(5), clamped - sp(12) - px(3),
                    lx + half + px(5), clamped + px(3)};
            float score = 0f;
            for (float[] zone : zones) score += overlapArea(rect, zone);
            if (score < bestScore) {
                bestScore = score;
                best = new float[]{lx, clamped};
                if (score == 0f) break;
            }
        }
        return best;
    }

    private List<float[]> zoneLabelRects() {
        List<float[]> rects = new ArrayList<>();
        paint.setTextSize(sp(11));
        for (LessonAuthoredScene.Zone zone : scene.zones) {
            String label = zone.label(locale);
            if (label.isEmpty()) continue;
            float left = x(zone.x) + px(6);
            float baseline = y(zone.y) + sp(13);
            rects.add(new float[]{left - px(2), baseline - sp(11) - px(2),
                    left + paint.measureText(label) + px(2), baseline + px(3)});
        }
        return rects;
    }

    private int nodeColor(LessonAuthoredScene.Node node) {
        if ("opponent".equals(node.kind) || "opponent".equals(node.role)) {
            return TrequoTheme.TEAM_OPPONENT;
        }
        if ("ball".equals(node.kind)) return TrequoTheme.BALL;
        if ("decision".equals(node.kind)) return TrequoTheme.DIAGRAM_GOLD;
        if ("data".equals(node.kind)) return TrequoTheme.INFO;
        if ("space".equals(node.kind)) return TrequoTheme.TACTICAL_SPACE;
        if ("outcome".equals(node.role)) return TrequoTheme.TACTICAL_OPPORTUNITY;
        if ("focal".equals(node.role)) return TrequoTheme.TEAM_HOME;
        return pitchLike() ? TrequoTheme.PITCH_MARK : TrequoTheme.FEATURE_LAVENDER;
    }

    private void drawNodes(Canvas canvas) {
        String focusId = scene.beat(beat).focusId;
        for (LessonAuthoredScene.Node node : scene.nodes) {
            float cx = x(nodeX(node)), cy = y(nodeY(node));
            boolean focused = node.id.equals(focusId);
            float r = px(focused ? 17 : 14);
            if (focused) PaintQuality.drawGlowCircle(canvas, cx, cy, r, paint,
                    nodeColor(node), getResources().getDisplayMetrics().density);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PaintQuality.lerpColor(PaintQuality.GROUND, 0, 0.45f));
            paint.setAlpha(110);
            canvas.drawCircle(cx, cy + px(2.5f), r + px(1), paint);
            paint.setColor(TrequoTheme.DIAGRAM_GROUND);
            paint.setAlpha(190);
            canvas.drawCircle(cx, cy, r + px(2), paint);
            paint.setAlpha(255);
            paint.setColor(nodeColor(node));
            if ("document".equals(node.kind) || "object".equals(node.kind)
                    || "data".equals(node.kind)) {
                zoneRect.set(cx - r, cy - r * 0.78f, cx + r, cy + r * 0.78f);
                canvas.drawRoundRect(zoneRect, px(6), px(6), paint);
            } else if ("decision".equals(node.kind) || "goal".equals(node.kind)) {
                edgePath.reset();
                edgePath.moveTo(cx, cy - r);
                edgePath.lineTo(cx + r, cy);
                edgePath.lineTo(cx, cy + r);
                edgePath.lineTo(cx - r, cy);
                edgePath.close();
                canvas.drawPath(edgePath, paint);
            } else {
                canvas.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(px(1.4f));
                paint.setColor(TrequoTheme.DIAGRAM_TEXT);
                canvas.drawCircle(cx, cy, r * 0.62f, paint);
            }
        }
        drawNodeLabels(canvas, focusId);
    }

    /**
     * Node labels with collision avoidance. Labels used to sit centred under
     * every node, so close same-height nodes printed over each other (b-02
     * "Goal behind keeper"/"Goalkeeper on line", b-05 "Penalty-box
     * boundary"/"Sweeper keeper high", a-03 role-direction label over the
     * zone label and edges). Each label now tries below, above, staggered
     * rows and side offsets, clamped inside the stage, avoiding labels
     * already placed, the zone/focal/motion labels and the node markers;
     * a ground pill behind the text keeps edges from striking through it.
     */
    private void drawNodeLabels(Canvas canvas, String focusId) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(sp(11));
        paint.setTextAlign(Paint.Align.CENTER);
        List<float[]> placed = reservedLabelRects();
        List<float[]> markers = new ArrayList<>();
        for (LessonAuthoredScene.Node node : scene.nodes) {
            float r = px(node.id.equals(focusId) ? 17 : 14) + px(2);
            float cx = x(nodeX(node)), cy = y(nodeY(node));
            markers.add(new float[]{cx - r, cy - r, cx + r, cy + r});
        }
        // Focal node first so its label keeps the natural spot, then the
        // longest labels (hardest to fit) before the short ones stagger in.
        List<LessonAuthoredScene.Node> ordered = new ArrayList<>(scene.nodes);
        ordered.sort((a, b) -> {
            int focal = Boolean.compare(b.id.equals(focusId), a.id.equals(focusId));
            if (focal != 0) return focal;
            return Float.compare(paint.measureText(b.label(locale)),
                    paint.measureText(a.label(locale)));
        });
        for (LessonAuthoredScene.Node node : ordered) {
            String label = node.label(locale);
            if (label.isEmpty()) continue;
            float cx = x(nodeX(node)), cy = y(nodeY(node));
            float r = px(node.id.equals(focusId) ? 17 : 14);
            float labelW = paint.measureText(label);
            List<float[]> otherMarkers = new ArrayList<>(markers);
            otherMarkers.remove(scene.nodes.indexOf(node));
            float[] at = placeLabel(cx, cy, r, labelW, sp(11),
                    stage.left, stage.top, stage.right, stage.bottom,
                    placed, otherMarkers);
            float padX = px(5), padTop = sp(3), padBottom = px(3);
            zoneRect.set(at[0] - labelW / 2f - padX, at[1] - sp(11) - padTop,
                    at[0] + labelW / 2f + padX, at[1] + padBottom);
            paint.setColor(pitchLike()
                    ? TrequoTheme.PITCH_SURROUND : TrequoTheme.DIAGRAM_GROUND);
            paint.setAlpha(185);
            canvas.drawRoundRect(zoneRect, px(7), px(7), paint);
            paint.setAlpha(255);
            paint.setColor(pitchLike()
                    ? TrequoTheme.PITCH_TEXT : TrequoTheme.DIAGRAM_TEXT);
            canvas.drawText(label, at[0], at[1], paint);
        }
    }

    /** Rects node labels must not cover: zone, focal and motion labels. */
    private List<float[]> reservedLabelRects() {
        List<float[]> reserved = zoneLabelRects();
        String focal = scene.focalLabel(locale);
        if (!focal.isEmpty()) {
            LessonAuthoredScene.Node focus = scene.node(scene.beat(beat).focusId);
            float fx = focus == null ? x(scene.focalX) : x(nodeX(focus));
            float fy = focus == null ? y(scene.focalY) : y(nodeY(focus));
            float radius = scene.focalR * stage.width()
                    * (beat == LessonVisual.BeatKind.ATTENTION ? 0.72f : 1f);
            float[] at = focalLabelAt(fx, fy, radius, focal);
            paint.setTextSize(sp(12));
            float half = paint.measureText(focal) / 2f;
            reserved.add(new float[]{at[0] - half - px(5), at[1] - sp(12) - px(3),
                    at[0] + half + px(5), at[1] + px(3)});
        }
        String motion = scene.beat(beat).motion;
        if (motion != null && !motion.trim().isEmpty()) {
            paint.setTextSize(sp(12));
            float baseline = stage.bottom - px(10);
            reserved.add(new float[]{stage.left + px(8), baseline - sp(12) - px(2),
                    stage.left + px(10) + paint.measureText(motion) + px(2),
                    baseline + px(3)});
        }
        paint.setTextSize(sp(11));
        return reserved;
    }

    /**
     * Pick a label centre/baseline for a node: first candidate (below,
     * above, staggered, side-offset) whose rect overlaps nothing placed and
     * no marker; otherwise the least-overlapping candidate. The chosen rect
     * is appended to {@code placed}. Pure geometry, unit-tested.
     */
    static float[] placeLabel(float cx, float cy, float r, float labelW,
                              float textSize, float left, float top,
                              float right, float bottom,
                              List<float[]> placed, List<float[]> markers) {
        float line = textSize * 1.7f;
        float below = cy + r + line * 0.85f;
        float above = cy - r - line * 0.3f;
        float halfW = labelW / 2f;
        float[][] candidates = {
                {cx, below}, {cx, above},
                {cx, below + line}, {cx, above - line},
                {cx - halfW - r - 8f, cy + textSize * 0.35f},
                {cx + halfW + r + 8f, cy + textSize * 0.35f},
                {cx - labelW * 0.55f, below}, {cx + labelW * 0.55f, below},
                {cx - labelW * 0.55f, above}, {cx + labelW * 0.55f, above},
                {cx, below + line * 2f}, {cx, above - line * 2f},
                {cx - labelW * 0.55f, below + line},
                {cx + labelW * 0.55f, below + line},
        };
        float half = labelW / 2f;
        float[] best = null;
        float bestScore = Float.MAX_VALUE;
        for (float[] candidate : candidates) {
            float lx = Math.max(left + half + 2f,
                    Math.min(right - half - 2f, candidate[0]));
            float ly = Math.max(top + textSize + 2f,
                    Math.min(bottom - 3f, candidate[1]));
            float[] rect = {lx - half - 5f, ly - textSize - 3f,
                    lx + half + 5f, ly + 3f};
            float score = 0f;
            for (float[] other : placed) score += overlapArea(rect, other);
            for (float[] marker : markers) score += 2f * overlapArea(rect, marker);
            if (score < bestScore) {
                bestScore = score;
                best = new float[]{lx, ly};
                if (score == 0f) {
                    placed.add(rect);
                    return best;
                }
            }
        }
        placed.add(new float[]{best[0] - half - 5f, best[1] - textSize - 3f,
                best[0] + half + 5f, best[1] + 3f});
        return best;
    }

    private static float overlapArea(float[] a, float[] b) {
        float w = Math.min(a[2], b[2]) - Math.max(a[0], b[0]);
        float h = Math.min(a[3], b[3]) - Math.max(a[1], b[1]);
        return w > 0f && h > 0f ? w * h : 0f;
    }

    private void drawMotionCaption(Canvas canvas) {
        String motion = scene.beat(beat).motion;
        if (motion == null || motion.trim().isEmpty()) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.DIAGRAM_GOLD);
        paint.setTextSize(sp(12));
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(motion, stage.left + px(10),
                stage.bottom - px(10), paint);
    }
}
