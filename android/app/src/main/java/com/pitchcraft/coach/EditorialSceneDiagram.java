package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

final class EditorialSceneDiagram extends View {
    static final int IVORY = PremiumUi.PAGE_GROUND; // cream killed: Tifo gold-on-violet ground
    static final int INK = PremiumUi.CREAM; // lavender ink on violet
    private static final float PITCH_W = 105f;
    private static final float PITCH_H = 68f;
    private static final float SCENE_W = 100f;
    private static final float SCENE_H = 60f;
    private static final float DEFAULT_ASPECT = PITCH_W / PITCH_H;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private JSONArray entities = new JSONArray();
    private float[] zoom;
    private float aspect = DEFAULT_ASPECT;

    EditorialSceneDiagram(Context context) {
        super(context);
        setBackgroundColor(IVORY);
    }


    void setScene(JSONObject scene) {
        JSONObject animation = scene == null ? null : scene.optJSONObject("anim");
        JSONArray e = animation == null ? null : animation.optJSONArray("entities");
        entities = e == null ? new JSONArray() : e;
        // Authored frame: "zoom" (as AnimatedSceneView reads it) or "view" (same x, y, w, h in scene units, used by the
        // l4-28 scenes). Neither is invented. When the authored frame does not contain every entity it is widened to
        // include them, so nothing is cut off. With no authored frame, frame the entities' own bounding box.
        float[] frame = readFrame(animation == null ? null : animation.optJSONObject("zoom"));
        if (frame == null) frame = readFrame(animation == null ? null : animation.optJSONObject("view"));
        float[] box = SceneFrame.entityBox(entities);
        if (frame != null) {
            if (box != null) frame = SceneFrame.union(frame, box);
        } else if (box != null) {
            frame = SceneFrame.autoFrame(box);
        }
        zoom = frame;
        aspect = zoom == null ? DEFAULT_ASPECT : zoom[2] / zoom[3];
        setContentDescription(scene == null ? "" : scene.optString("cap"));
        requestLayout();
        invalidate();
    }

    private static float[] readFrame(JSONObject spec) {
        if (spec == null) return null;
        double zw = spec.optDouble("w", 0);
        double zh = spec.optDouble("h", 0);
        if (!(zw > 0) || !(zh > 0) || Double.isNaN(zw) || Double.isInfinite(zw) || Double.isNaN(zh) || Double.isInfinite(zh)) return null;
        double zx = spec.optDouble("x", 0);
        double zy = spec.optDouble("y", 0);
        if (Double.isNaN(zx) || Double.isInfinite(zx)) zx = 0;
        if (Double.isNaN(zy) || Double.isInfinite(zy)) zy = 0;
        return new float[]{(float) zx, (float) zy, (float) zw, (float) zh};
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wMode = MeasureSpec.getMode(widthMeasureSpec);
        int hMode = MeasureSpec.getMode(heightMeasureSpec);
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        if (wMode == MeasureSpec.UNSPECIFIED) {
            w = hMode == MeasureSpec.UNSPECIFIED ? Math.max(getSuggestedMinimumWidth(), 0) : Math.round(h * aspect);
        }
        int desired = w <= 0 ? 0 : Math.round(w / aspect);
        if (hMode == MeasureSpec.EXACTLY) desired = h;
        else if (hMode == MeasureSpec.AT_MOST) desired = Math.min(desired, h);
        setMeasuredDimension(w, Math.max(0, desired));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;
        canvas.drawColor(IVORY);
        float pl, pt, pw, ph, s, sceneOx, sceneOy;
        if (zoom != null && zoom[2] > 0 && zoom[3] > 0) {
            s = Math.min(width / zoom[2], height / zoom[3]);
            sceneOx = width / 2f - (zoom[0] + zoom[2] / 2f) * s;
            sceneOy = height / 2f - (zoom[1] + zoom[3] / 2f) * s;
            pw = SCENE_W * s;
            ph = pw * (PITCH_H / PITCH_W);
            pl = sceneOx;
            pt = sceneOy - (ph - SCENE_H * s) / 2f;
        } else {
            float scale = Math.min(width / PITCH_W, height / PITCH_H);
            pw = PITCH_W * scale;
            ph = PITCH_H * scale;
            pl = (width - pw) / 2f;
            pt = (height - ph) / 2f;
            s = pw / SCENE_W;
            sceneOx = pl;
            sceneOy = pt + (ph - SCENE_H * s) / 2f;
        }
        symbols = collectSymbols(sceneOx, sceneOy, s, Math.min(ph, width * 1.2f));
        float[] eb = SceneFrame.entityBox(entities);
        if (eb == null) {
            lastScreenBox = null;
        } else {
            drawScratch_screenBox[0] = sceneOx + eb[0] * s - 12f;
            drawScratch_screenBox[1] = sceneOy + eb[1] * s - 12f;
            drawScratch_screenBox[2] = sceneOx + eb[2] * s + 12f;
            drawScratch_screenBox[3] = sceneOy + eb[3] * s + 12f;
            lastScreenBox = drawScratch_screenBox;
        }
        canvas.save();
        canvas.clipRect(0, 0, width, height);
        drawPitch(canvas, pl, pt, pw, ph);
        drawZones(canvas, sceneOx, sceneOy, s);
        drawRingsAndArcs(canvas, sceneOx, sceneOy, s);
        drawShadowsAndArrows(canvas, sceneOx, sceneOy, s);
        drawRunCues(canvas, sceneOx, sceneOy, s, Math.min(ph, width * 1.2f));
        drawPassPaths(canvas, sceneOx, sceneOy, s);
        drawEntities(canvas, sceneOx, sceneOy, s, Math.min(ph, width * 1.2f));
        drawKey(canvas, width, height);
        if (SceneFrame.isCrop(zoom)) drawInset(canvas, width, height);
        drawLabels(canvas, sceneOx, sceneOy, s, pl, pt, pw, ph);
        canvas.restore();
    }

    /** Small key from the data's own team field: filled marker = "us", ring = "them". Drawn bottom-left, only when it does not sit on an entity. */
    private void drawKey(Canvas canvas, float width, float height) {
        boolean us = false, them = false;
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !AnimatedSceneView.isMarkerType(e.optString("type", "player"))) continue;
            String team = e.optString("team");
            if ("them".equals(team)) them = true; else if (!"neutral".equals(team) && !"third".equals(team)) us = true;
        }
        if (!us && !them) return;
        float ts = Math.max(getResources().getDisplayMetrics().scaledDensity * 11f, 10f);
        paint.setTextSize(ts);
        paint.setFakeBoldText(false);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setPathEffect(null);
        float r = ts * 0.32f;
        float x = ts * 0.6f;
        float y = height - ts * 0.9f;
        float keyW = (us ? r * 2 + paint.measureText("us") + ts * 1.2f : 0) + (them ? r * 2 + paint.measureText("them") + ts : 0);
        if (keyW > width * 0.6f) return;
        if (keyHitsEntity(x - r, y - ts, x + keyW, y + ts * 0.5f)) return;
        if (us) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(INK);
            canvas.drawCircle(x + r, y - ts * 0.3f, r, paint);
            canvas.drawText("us", x + r * 2 + ts * 0.3f, y, paint);
            x += r * 2 + paint.measureText("us") + ts * 1.2f;
        }
        if (them) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.2f, ts * 0.09f));
            paint.setColor(INK);
            canvas.drawCircle(x + r, y - ts * 0.3f, r, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawText("them", x + r * 2 + ts * 0.3f, y, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private float[] lastScreenBox;
    private final float[] drawScratch_screenBox = new float[4];

    private boolean keyHitsEntity(float l, float t, float r, float b) {
        if (lastScreenBox == null) return false;
        return lastScreenBox[0] < r && lastScreenBox[2] > l && lastScreenBox[1] < b && lastScreenBox[3] > t;
    }

    /** [x, y, radius] of every drawn symbol (markers, cones, balls) in view pixels, plus the entity index per row in symbolOwner. */
    private float[][] symbols = new float[0][];
    private int[] symbolOwner = new int[0];

    private float[][] collectSymbols(float sceneOx, float sceneOy, float s, float sb) {
        java.util.ArrayList<float[]> rows = new java.util.ArrayList<>();
        java.util.ArrayList<Integer> owners = new java.util.ArrayList<>();
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null) continue;
            String type = e.optString("type", "player");
            if ("zone".equals(type) || "label".equals(type) || "ring".equals(type) || "arc".equals(type)) continue;
            JSONArray path = e.optJSONArray("path");
            if (path == null || path.length() == 0) continue;
            float[] pos = AnimatedSceneView.interpolatePath(path, 1f);
            float x = sceneOx + pos[0] * s, y = sceneOy + pos[1] * s;
            if (!finite(x) || !finite(y)) continue;
            float r = "cone".equals(type) ? sb * 0.030f : "ball".equals(type) ? sb * 0.030f : sb * 0.035f;
            rows.add(new float[]{x, y, r});
            owners.add(i);
        }
        symbolOwner = new int[owners.size()];
        for (int i = 0; i < symbolOwner.length; i++) symbolOwner[i] = owners.get(i);
        return rows.toArray(new float[0][]);
    }

    private int symbolIndexOf(int entityIndex) {
        for (int i = 0; i < symbolOwner.length; i++) if (symbolOwner[i] == entityIndex) return i;
        return -1;
    }

    /** Orientation inset: the full pitch in miniature with the detail window outlined, captioned "Detail". Skipped when it would cover a symbol. */
    private void drawInset(Canvas canvas, float width, float height) {
        float d = getResources().getDisplayMetrics().density;
        float iw = Math.min(width * 0.26f, 96f * d);
        float ih = iw * (PITCH_H / PITCH_W);
        float ts = Math.max(getResources().getDisplayMetrics().scaledDensity * 10f, 9f);
        float capH = ts * 1.3f;
        float m = 6f * d;
        float[][] corners = {{width - iw - m, m}, {m, m}, {width - iw - m, height - ih - capH - m}};
        float[] at = null;
        for (float[] c : corners) {
            boolean clear = true;
            for (float[] sym : symbols) {
                if (SceneFrame.circleHitsRect(sym[0], sym[1], sym[2] + 4f * d, c[0] - 2 * d, c[1] - 2 * d, c[0] + iw + 2 * d, c[1] + ih + capH + 2 * d)) { clear = false; break; }
            }
            if (clear) { at = c; break; }
        }
        if (at == null) return;
        float x = at[0], y = at[1];
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(IVORY);
        canvas.drawRect(x - 2 * d, y - 2 * d, x + iw + 2 * d, y + ih + capH + 2 * d, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, d));
        paint.setColor(INK);
        canvas.drawRect(x, y, x + iw, y + ih, paint);
        canvas.drawLine(x + iw / 2f, y, x + iw / 2f, y + ih, paint);
        float bw = iw * (16.5f / 105f), bh = ih * (40.32f / 68f);
        canvas.drawRect(x, y + (ih - bh) / 2f, x + bw, y + (ih + bh) / 2f, paint);
        canvas.drawRect(x + iw - bw, y + (ih - bh) / 2f, x + iw, y + (ih + bh) / 2f, paint);
        float[] det = SceneFrame.detailInScene(zoom);
        float k = iw / SCENE_W;
        float oy = y + (ih - SCENE_H * k) / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INK);
        paint.setAlpha(60);
        canvas.drawRect(x + det[0] * k, oy + det[1] * k, x + det[2] * k, oy + det[3] * k, paint);
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, 1.6f * d));
        canvas.drawRect(x + det[0] * k, oy + det[1] * k, x + det[2] * k, oy + det[3] * k, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(ts);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("Detail", x, y + ih + ts * 1.05f, paint);
        paint.setFakeBoldText(false);
    }

    private void drawPitch(Canvas canvas, float pl, float pt, float pw, float ph) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, ph * 0.0032f));
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeJoin(Paint.Join.MITER);
        paint.setPathEffect(null);
        paint.setColor(INK);
        paint.setAlpha(255);
        canvas.drawRect(pl, pt, pl + pw, pt + ph, paint);
        canvas.drawLine(pl + pw / 2f, pt, pl + pw / 2f, pt + ph, paint);
        float cy = pt + ph / 2f;
        canvas.drawCircle(pl + pw / 2f, cy, ph * (9.15f / 68f), paint);
        float paW = pw * (16.5f / 105f);
        float paH = ph * (40.32f / 68f);
        float paTop = pt + (ph - paH) / 2f;
        canvas.drawRect(pl, paTop, pl + paW, paTop + paH, paint);
        canvas.drawRect(pl + pw - paW, paTop, pl + pw, paTop + paH, paint);
        float gaW = pw * (5.5f / 105f);
        float gaH = ph * (18.32f / 68f);
        float gaTop = pt + (ph - gaH) / 2f;
        canvas.drawRect(pl, gaTop, pl + gaW, gaTop + gaH, paint);
        canvas.drawRect(pl + pw - gaW, gaTop, pl + pw, gaTop + gaH, paint);
        float spotR = Math.max(1.2f, ph * 0.0055f);
        float leftSpotX = pl + pw * (11f / 105f);
        float rightSpotX = pl + pw * (94f / 105f);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(leftSpotX, cy, spotR, paint);
        canvas.drawCircle(rightSpotX, cy, spotR, paint);
        paint.setStyle(Paint.Style.STROKE);
        float arcR = ph * (9.15f / 68f);
        canvas.drawArc(new RectF(leftSpotX - arcR, cy - arcR, leftSpotX + arcR, cy + arcR), -53f, 106f, false, paint);
        canvas.drawArc(new RectF(rightSpotX - arcR, cy - arcR, rightSpotX + arcR, cy + arcR), 127f, 106f, false, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** Ring [cx, cy, r] and half-circle arc [cx, cy, r, "left"|"right"] (see AnimatedSceneView.drawRingOrArc); other directions are not drawn. */
    private void drawRingsAndArcs(Canvas canvas, float sceneOx, float sceneOy, float s) {
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            String type = e == null ? "" : e.optString("type");
            if (!"ring".equals(type) && !"arc".equals(type)) continue;
            JSONArray spec = e.optJSONArray(type);
            if (spec == null || spec.length() < 3) continue;
            boolean ring = "ring".equals(type);
            String dir = ring ? "" : spec.optString(3, "");
            if (!ring && !"left".equals(dir) && !"right".equals(dir)) continue;
            double cx = spec.optDouble(0, Double.NaN), cy = spec.optDouble(1, Double.NaN), r = spec.optDouble(2, Double.NaN);
            if (Double.isNaN(cx) || Double.isNaN(cy) || Double.isNaN(r) || r <= 0) continue;
            float px = sceneOx + (float) cx * s, py = sceneOy + (float) cy * s, pr = (float) r * s;
            if (!finite(px) || !finite(py) || !finite(pr)) continue;
            RectF oval = new RectF(px - pr, py - pr, px + pr, py + pr);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(INK);
            paint.setAlpha(ring ? 16 : 10);
            paint.setPathEffect(null);
            canvas.drawArc(oval, ring ? 0f : 270f, ring ? 360f : ("right".equals(dir) ? 180f : -180f), false, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, s * 0.22f));
            paint.setColor(INK);
            paint.setAlpha(ring ? 150 : 110);
            paint.setPathEffect(new DashPathEffect(new float[]{Math.max(4f, s * 1.1f), Math.max(3f, s * 0.8f)}, 0));
            canvas.drawArc(oval, ring ? 0f : 270f, ring ? 360f : ("right".equals(dir) ? 180f : -180f), false, paint);
            paint.setPathEffect(null);
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawZones(Canvas canvas, float sceneOx, float sceneOy, float s) {
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !"zone".equals(e.optString("type"))) continue;
            JSONArray rect = e.optJSONArray("rect");
            if (rect == null || rect.length() < 4) continue;
            float x = sceneOx + (float) rect.optDouble(0) * s;
            float y = sceneOy + (float) rect.optDouble(1) * s;
            float x2 = sceneOx + (float) (rect.optDouble(0) + rect.optDouble(2)) * s;
            float y2 = sceneOy + (float) (rect.optDouble(1) + rect.optDouble(3)) * s;
            if (!finite(x) || !finite(y) || !finite(x2) || !finite(y2)) continue;
            // Shaded space: ink wash under the dashed edge (27 Dec 2026).
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(INK);
            paint.setAlpha(20);
            paint.setPathEffect(null);
            canvas.drawRect(x, y, x2, y2, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, s * 0.22f));
            paint.setColor(INK);
            paint.setAlpha(110);
            paint.setPathEffect(new DashPathEffect(new float[]{Math.max(4f, s * 1.1f), Math.max(3f, s * 0.8f)}, 0));
            canvas.drawRect(x, y, x2, y2, paint);
            paint.setPathEffect(null);
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    /**
     * Derived run cues in the reader's ink language (27 Dec 2026): a dashed
     * ink arrow along each authored player path that really moves, a dashed
     * ghost ring where the run started. The final frame tells the whole
     * movement story; pressing is never inferred from a run.
     */
    private void drawRunCues(Canvas canvas, float sceneOx, float sceneOy, float s, float symbolBase) {
        float radius = symbolBase * 0.035f;
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !AnimatedSceneView.isMarkerType(e.optString("type", "player"))) continue;
            JSONArray path = e.optJSONArray("path");
            if (path == null || path.length() < 2) continue;
            if (SceneVocabulary.netMove(path) < SceneVocabulary.CUE_MIN_MOVE) continue;
            float curve = SceneVocabulary.curveAmount(e);
            Path line = new Path();
            int steps = 28;
            for (int step = 0; step <= steps; step++) {
                float[] pos = AnimatedSceneView.interpolatePath(path, step / (float) steps, curve);
                float x = sceneOx + pos[0] * s, y = sceneOy + pos[1] * s;
                if (!finite(x) || !finite(y)) continue;
                if (line.isEmpty()) line.moveTo(x, y); else line.lineTo(x, y);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, s * 0.22f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(INK);
            paint.setAlpha(150);
            paint.setPathEffect(new DashPathEffect(new float[]{Math.max(4f, s * 1.1f), Math.max(3f, s * 0.8f)}, 0));
            canvas.drawPath(line, paint);
            paint.setPathEffect(null);
            float[] start = AnimatedSceneView.interpolatePath(path, 0f, curve);
            float[] end = AnimatedSceneView.interpolatePath(path, 1f, curve);
            float[] before = AnimatedSceneView.interpolatePath(path, 0.92f, curve);
            float[] head = SceneVocabulary.arrowHead(before, end, 1f, 2.8f);
            if (head != null && head[2] != head[0]) {
                Path tip = new Path();
                tip.moveTo(sceneOx + head[0] * s, sceneOy + head[1] * s);
                tip.lineTo(sceneOx + head[2] * s, sceneOy + head[3] * s);
                tip.lineTo(sceneOx + head[4] * s, sceneOy + head[5] * s);
                tip.close();
                paint.setStyle(Paint.Style.FILL);
                paint.setAlpha(190);
                canvas.drawPath(tip, paint);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setAlpha(130);
            paint.setPathEffect(new DashPathEffect(new float[]{Math.max(3f, s * 0.9f), Math.max(3f, s * 0.7f)}, 0));
            canvas.drawCircle(sceneOx + start[0] * s, sceneOy + start[1] * s, radius, paint);
            paint.setPathEffect(null);
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeCap(Paint.Cap.BUTT);
            paint.setStrokeJoin(Paint.Join.MITER);
        }
    }

    /** Authored arrow/shadow entities in ink (previously ignored by the reader diagram). */
    private void drawShadowsAndArrows(Canvas canvas, float sceneOx, float sceneOy, float s) {
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null) continue;
            String type = e.optString("type");
            if ("shadow".equals(type)) {
                JSONArray path = e.optJSONArray("path");
                float[] apex = path != null && path.length() > 0
                        ? AnimatedSceneView.interpolatePath(path, 1f, SceneVocabulary.curveAmount(e))
                        : SceneVocabulary.pointField(e, "at");
                float length = e.isNull("length") ? 0f : (float) e.optDouble("length", 0);
                float spread = e.isNull("spread") ? 0f : (float) e.optDouble("spread", 0);
                double angle = e.isNull("angle") ? Double.NaN : e.optDouble("angle", Double.NaN);
                float[] sector = SceneVocabulary.shadowSector(apex, SceneVocabulary.pointField(e, "toward"), angle, length, spread);
                if (sector == null) continue;
                Path wedge = new Path();
                wedge.moveTo(sceneOx + sector[0] * s, sceneOy + sector[1] * s);
                float radius = (float) Math.hypot(sector[6] - sector[0], sector[7] - sector[1]);
                double a0 = Math.atan2(sector[3] - sector[1], sector[2] - sector[0]);
                double a1 = Math.atan2(sector[5] - sector[1], sector[4] - sector[0]);
                double sweep = a1 - a0;
                while (sweep > Math.PI) sweep -= 2 * Math.PI;
                while (sweep < -Math.PI) sweep += 2 * Math.PI;
                for (int step = 0; step <= 16; step++) {
                    double a = a0 + sweep * step / 16.0;
                    wedge.lineTo(sceneOx + (float) (sector[0] + radius * Math.cos(a)) * s,
                            sceneOy + (float) (sector[1] + radius * Math.sin(a)) * s);
                }
                wedge.close();
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(INK);
                paint.setAlpha(26);
                paint.setPathEffect(null);
                canvas.drawPath(wedge, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, s * 0.22f));
                paint.setAlpha(120);
                canvas.drawPath(wedge, paint);
                paint.setAlpha(255);
                paint.setStyle(Paint.Style.FILL);
            } else if ("arrow".equals(type)) {
                float[] from = SceneVocabulary.pointField(e, "from");
                float[] to = SceneVocabulary.pointField(e, "to");
                float[] head = SceneVocabulary.arrowHead(from, to, 1f, 3.2f);
                if (head == null) continue;
                String style = e.isNull("style") ? "pass" : e.optString("style", "pass");
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(Math.max(1.2f, s * ("press".equals(style) ? 0.34f : 0.26f)));
                paint.setColor(INK);
                paint.setAlpha("press".equals(style) ? 255 : 200);
                paint.setPathEffect("run".equals(style)
                        ? new DashPathEffect(new float[]{Math.max(4f, s * 1.1f), Math.max(3f, s * 0.8f)}, 0) : null);
                canvas.drawLine(sceneOx + from[0] * s, sceneOy + from[1] * s,
                        sceneOx + head[0] * s, sceneOy + head[1] * s, paint);
                paint.setPathEffect(null);
                if (head[2] != head[0] || head[3] != head[1]) {
                    Path tip = new Path();
                    tip.moveTo(sceneOx + head[0] * s, sceneOy + head[1] * s);
                    tip.lineTo(sceneOx + head[2] * s, sceneOy + head[3] * s);
                    tip.lineTo(sceneOx + head[4] * s, sceneOy + head[5] * s);
                    tip.close();
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawPath(tip, paint);
                }
                paint.setAlpha(255);
                paint.setStyle(Paint.Style.FILL);
                paint.setStrokeCap(Paint.Cap.BUTT);
            }
        }
    }

    private void drawPassPaths(Canvas canvas, float sceneOx, float sceneOy, float s) {
        float[] dash = {Math.max(4f, s * 1.2f), Math.max(3f, s * 0.9f)};
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, s * 0.22f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(INK);
        paint.setAlpha(190);
        paint.setPathEffect(new DashPathEffect(dash, 0));
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !"ball".equals(e.optString("type"))) continue;
            JSONArray path = e.optJSONArray("path");
            if (path == null || path.length() < 2) continue;
            Path line = new Path();
            float lastX = 0, lastY = 0, prevX = 0, prevY = 0;
            boolean started = false, distinct = false;
            for (int k = 0; k < path.length(); k++) {
                JSONArray point = path.optJSONArray(k);
                if (point == null || point.length() < 2) continue;
                float x = sceneOx + (float) point.optDouble(0, 50) * s;
                float y = sceneOy + (float) point.optDouble(1, 30) * s;
                if (!finite(x) || !finite(y)) continue;
                if (!started) {
                    line.moveTo(x, y);
                    started = true;
                } else {
                    if (Math.hypot(x - lastX, y - lastY) > 0.01f) {
                        prevX = lastX;
                        prevY = lastY;
                        distinct = true;
                    }
                    line.lineTo(x, y);
                }
                lastX = x;
                lastY = y;
            }
            if (!started) continue;
            canvas.drawPath(line, paint);
            if (distinct) {
                double angle = Math.atan2(lastY - prevY, lastX - prevX);
                float ah = Math.max(5f, s * 2.4f);
                Path arrow = new Path();
                arrow.moveTo(lastX, lastY);
                arrow.lineTo((float) (lastX - ah * Math.cos(angle - 0.45)), (float) (lastY - ah * Math.sin(angle - 0.45)));
                arrow.lineTo((float) (lastX - ah * Math.cos(angle + 0.45)), (float) (lastY - ah * Math.sin(angle + 0.45)));
                arrow.close();
                paint.setPathEffect(null);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(arrow, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setPathEffect(new DashPathEffect(dash, 0));
            }
        }
        paint.setPathEffect(null);
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeJoin(Paint.Join.MITER);
    }

    private void drawEntities(Canvas canvas, float sceneOx, float sceneOy, float s, float symbolBase) {
        float radius = symbolBase * 0.035f;
        float stroke = Math.max(1.2f, symbolBase * 0.006f);
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null) continue;
            String type = e.optString("type", "player");
            if ("zone".equals(type) || "label".equals(type) || "ball".equals(type)) continue; // balls are drawn last, on top
            JSONArray path = e.optJSONArray("path");
            if (path == null || path.length() == 0) continue;
            float[] pos = AnimatedSceneView.interpolatePath(path, 1f);
            float x = sceneOx + pos[0] * s;
            float y = sceneOy + pos[1] * s;
            if (!finite(x) || !finite(y)) continue;
            paint.setPathEffect(null);
            paint.setAlpha(255);
            if ("cone".equals(type)) {
                Path cone = new Path();
                cone.moveTo(x, y - symbolBase * 0.030f);
                cone.lineTo(x + symbolBase * 0.025f, y + symbolBase * 0.024f);
                cone.lineTo(x - symbolBase * 0.025f, y + symbolBase * 0.024f);
                cone.close();
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(INK);
                canvas.drawPath(cone, paint);
                paint.setStyle(Paint.Style.FILL);
            } else if (AnimatedSceneView.isMarkerType(type)) {
                String team = e.optString("team");
                boolean home = !"them".equals(team) && !"neutral".equals(team) && !"third".equals(team);
                paint.setStyle(Paint.Style.FILL);
                if (home) {
                    paint.setColor(INK);
                    canvas.drawCircle(x, y, radius, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1f, symbolBase * 0.003f));
                    paint.setColor(IVORY);
                    paint.setAlpha(110);
                    canvas.drawCircle(x, y, radius * 0.76f, paint);
                    paint.setAlpha(255);
                    paint.setStyle(Paint.Style.FILL);
                } else {
                    paint.setColor(IVORY);
                    canvas.drawCircle(x, y, radius, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(stroke);
                    paint.setColor(INK);
                    canvas.drawCircle(x, y, radius, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
                String num = e.optString("num", "");
                if (!num.isEmpty()) {
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(symbolBase * 0.042f);
                    paint.setFakeBoldText(true);
                    Paint.FontMetrics fm = paint.getFontMetrics();
                    float tw = paint.measureText(num), th = fm.descent - fm.ascent;
                    int si = symbolIndexOf(i);
                    float[] spot = si < 0 ? null : SceneFrame.labelSpot(symbols, si, tw, th, 2f, getWidth(), getHeight());
                    if (spot != null && !Float.isNaN(spot[0])) {
                        // Another symbol sits on this marker: the number moves beside it, with an ivory halo. The marker stays where authored.
                        float by = spot[1] - (fm.ascent + fm.descent) / 2f;
                        paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(Math.max(2f, th * 0.22f));
                        paint.setColor(IVORY);
                        canvas.drawText(num, spot[0], by, paint);
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(INK);
                        canvas.drawText(num, spot[0], by, paint);
                    } else {
                        paint.setColor(home ? IVORY : INK);
                        if (tw <= radius * 1.65f) canvas.drawText(num, x, y - (fm.ascent + fm.descent) / 2f, paint);
                    }
                    paint.setFakeBoldText(false);
                    paint.setTextAlign(Paint.Align.LEFT);
                }
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        // Balls last, with an ivory halo, so a ball on a filled marker stays visible. Position is the authored final point.
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !"ball".equals(e.optString("type"))) continue;
            JSONArray path = e.optJSONArray("path");
            if (path == null || path.length() == 0) continue;
            float[] pos = AnimatedSceneView.interpolatePath(path, 1f);
            float x = sceneOx + pos[0] * s, y = sceneOy + pos[1] * s;
            if (!finite(x) || !finite(y)) continue;
            paint.setPathEffect(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(IVORY);
            canvas.drawCircle(x, y, symbolBase * 0.030f, paint);
            paint.setColor(INK);
            canvas.drawCircle(x, y, symbolBase * 0.022f, paint);
        }
    }

    private void drawLabels(Canvas canvas, float sceneOx, float sceneOy, float s, float pl, float pt, float pw, float ph) {
        paint.setTextSize(Math.max(ph * 0.036f, 10f));
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INK);
        paint.setAlpha(255);
        paint.setPathEffect(null);
        float maxLine = pw * 0.34f;
        Paint.FontMetrics fm = paint.getFontMetrics();
        float lineHeight = fm.descent - fm.ascent;
        float minX = Math.max(0f, pl) + 2f;
        float maxX = Math.min(getWidth(), pl + pw) - 2f;
        float minY = Math.max(0f, pt) + 2f;
        float maxY = Math.min(getHeight(), pt + ph) - 2f;
        for (int i = 0; i < entities.length(); i++) {
            JSONObject e = entities.optJSONObject(i);
            if (e == null || !"label".equals(e.optString("type"))) continue;
            JSONArray at = e.optJSONArray("at");
            String text = e.optString("text", "").trim();
            if (at == null || at.length() < 2 || text.isEmpty()) continue;
            float cx = sceneOx + (float) at.optDouble(0, 50) * s;
            float cy = sceneOy + (float) at.optDouble(1, 30) * s;
            if (!finite(cx) || !finite(cy)) continue;
            java.util.List<String> lines = AnimatedSceneView.wrapWordsNoCut(text, t -> paint.measureText(t), maxLine, 2);
            if (lines == null || lines.isEmpty()) continue;
            float widest = 0f;
            for (String line : lines) widest = Math.max(widest, paint.measureText(line));
            float blockH = lines.size() * lineHeight;
            float left = cx - widest / 2f;
            float top = cy - blockH / 2f;
            if (left < minX || left + widest > maxX || top < minY || top + blockH > maxY) continue;
            float padX = paint.getTextSize() * .38f, padY = paint.getTextSize() * .22f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(IVORY);
            paint.setAlpha(225);
            canvas.drawRoundRect(left - padX, top - padY, left + widest + padX, top + blockH + padY,
                    paint.getTextSize() * .34f, paint.getTextSize() * .34f, paint);
            paint.setAlpha(255);
            paint.setColor(INK);
            float baseline = top - fm.ascent;
            for (String line : lines) {
                float lx = left + (widest - paint.measureText(line)) / 2f;
                canvas.drawText(line, lx, baseline, paint);
                baseline += lineHeight;
            }
        }
        paint.setFakeBoldText(false);
    }

    private static boolean finite(float v) {
        return !Float.isNaN(v) && !Float.isInfinite(v);
    }
}
