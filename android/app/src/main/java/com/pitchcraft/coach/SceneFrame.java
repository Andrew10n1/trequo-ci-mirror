package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/** Pure framing maths for the Reader scene diagram: no Android view classes, so it runs on a plain JVM. Scene units are 100 x 60. */
final class SceneFrame {
    static final float SCENE_W = 100f;
    static final float SCENE_H = 60f;
    static final float ASPECT = 105f / 68f;
    /** Smallest framed window width in scene units, so a tight cluster is never magnified past readable marker size. */
    static final float MIN_WINDOW_W = 30f;
    /** Entity box wider than this share of the scene frame is shown on the full pitch. */
    static final float FULL_PITCH_SHARE = 0.7f;
    static final float FRAME_PAD = 6f;

    private SceneFrame() {
    }

    /** Bounding box [minX, minY, maxX, maxY] of every authored point (paths, zones, labels, rings), or null when there are none. */
    static float[] entityBox(JSONArray list) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        boolean any = false;
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject e = list.optJSONObject(i);
            if (e == null) continue;
            JSONArray path = e.optJSONArray("path");
            for (int k = 0; path != null && k < path.length(); k++) {
                JSONArray pt = path.optJSONArray(k);
                if (pt != null && pt.length() >= 2) any |= grow(b, pt.optDouble(0, Double.NaN), pt.optDouble(1, Double.NaN), 0, 0);
            }
            JSONArray rect = e.optJSONArray("rect");
            if (rect != null && rect.length() >= 4) any |= grow(b, rect.optDouble(0, Double.NaN), rect.optDouble(1, Double.NaN), rect.optDouble(2, 0), rect.optDouble(3, 0));
            JSONArray at = e.optJSONArray("at");
            if (at != null && at.length() >= 2) any |= grow(b, at.optDouble(0, Double.NaN), at.optDouble(1, Double.NaN), 0, 0);
            String type = e.optString("type");
            JSONArray ring = "ring".equals(type) || "arc".equals(type) ? e.optJSONArray(type) : null;
            if (ring != null && ring.length() >= 3) {
                double r = ring.optDouble(2, 0);
                any |= grow(b, ring.optDouble(0, Double.NaN) - r, ring.optDouble(1, Double.NaN) - r, 2 * r, 2 * r);
            }
        }
        return any ? b : null;
    }

    private static boolean grow(float[] b, double x, double y, double w, double h) {
        if (Double.isNaN(x) || Double.isNaN(y) || Double.isInfinite(x) || Double.isInfinite(y)) return false;
        if (Double.isNaN(w) || Double.isInfinite(w)) w = 0;
        if (Double.isNaN(h) || Double.isInfinite(h)) h = 0;
        b[0] = Math.min(b[0], (float) x);
        b[1] = Math.min(b[1], (float) y);
        b[2] = Math.max(b[2], (float) (x + Math.max(0, w)));
        b[3] = Math.max(b[3], (float) (y + Math.max(0, h)));
        return true;
    }

    /** Widens an authored frame to include the entity box (plus a small margin), keeping the frame's aspect. */
    static float[] union(float[] frame, float[] box) {
        float m = 2f;
        float x0 = Math.min(frame[0], box[0] - m), y0 = Math.min(frame[1], box[1] - m);
        float x1 = Math.max(frame[0] + frame[2], box[2] + m), y1 = Math.max(frame[1] + frame[3], box[3] + m);
        if (x0 == frame[0] && y0 == frame[1] && x1 == frame[0] + frame[2] && y1 == frame[1] + frame[3]) return frame;
        float w = x1 - x0, h = y1 - y0;
        float aspectWanted = frame[2] / frame[3];
        if (w / h < aspectWanted) { float nw = h * aspectWanted; x0 -= (nw - w) / 2f; w = nw; }
        else { float nh = w / aspectWanted; y0 -= (nh - h) / 2f; h = nh; }
        return new float[]{x0, y0, w, h};
    }

    /** Window around the entity box: padded, never narrower than MIN_WINDOW_W, null (full pitch) when the box is already wide. */
    static float[] autoFrame(float[] box) {
        float bw = box[2] - box[0], bh = box[3] - box[1];
        if (bw > SCENE_W * FULL_PITCH_SHARE || bh > SCENE_H * FULL_PITCH_SHARE) return null;
        float w = Math.max(MIN_WINDOW_W, Math.max(bw + 2 * FRAME_PAD, (bh + 2 * FRAME_PAD) * ASPECT));
        float h = w / ASPECT;
        float cx = (box[0] + box[2]) / 2f, cy = (box[1] + box[3]) / 2f;
        return new float[]{cx - w / 2f, cy - h / 2f, w, h};
    }


    /** True when the circle (cx, cy, r) overlaps the rectangle. */
    static boolean circleHitsRect(float cx, float cy, float r, float l, float t, float rr, float b) {
        float nx = Math.max(l, Math.min(cx, rr));
        float ny = Math.max(t, Math.min(cy, b));
        float dx = cx - nx, dy = cy - ny;
        return dx * dx + dy * dy < r * r;
    }

    /**
     * Where to put a marker's number so it does not sit on another symbol. obstacles are [x, y, radius] per drawn symbol
     * (the marker itself is index self). Returns null when the number can stay inside the marker (nothing overlaps it).
     * Otherwise returns the centre [x, y] of a free text box just outside the marker (above, below, right, left), or
     * {NaN, NaN} when every side is taken (the caller then leaves the number inside). Only the label moves, never a symbol.
     */
    static float[] labelSpot(float[][] obstacles, int self, float textW, float textH, float gap,
                             float viewW, float viewH) {
        float x = obstacles[self][0], y = obstacles[self][1], r = obstacles[self][2];
        boolean overlapped = false;
        for (int i = 0; i < obstacles.length; i++) {
            if (i == self) continue;
            float dx = obstacles[i][0] - x, dy = obstacles[i][1] - y;
            float rr = r + obstacles[i][2];
            if (dx * dx + dy * dy < rr * rr) { overlapped = true; break; }
        }
        if (!overlapped) return null;
        float[][] cand = {
                {x, y - r - gap - textH / 2f}, {x, y + r + gap + textH / 2f},
                {x + r + gap + textW / 2f, y}, {x - r - gap - textW / 2f, y}};
        for (float[] c : cand) {
            float l = c[0] - textW / 2f, t = c[1] - textH / 2f, rr = c[0] + textW / 2f, b = c[1] + textH / 2f;
            if (l < 0 || t < 0 || rr > viewW || b > viewH) continue;
            boolean free = true;
            for (int i = 0; i < obstacles.length && free; i++) {
                if (i == self) continue;
                if (circleHitsRect(obstacles[i][0], obstacles[i][1], obstacles[i][2], l, t, rr, b)) free = false;
            }
            if (free) return c;
        }
        return new float[]{Float.NaN, Float.NaN};
    }

    /** Detail rectangle of a crop as fractions of the 100 x 60 scene frame, clamped to it: {x0, y0, x1, y1}. */
    static float[] detailInScene(float[] frame) {
        float x0 = Math.max(0f, frame[0]), y0 = Math.max(0f, frame[1]);
        float x1 = Math.min(SCENE_W, frame[0] + frame[2]), y1 = Math.min(SCENE_H, frame[1] + frame[3]);
        return new float[]{x0, y0, Math.max(x0, x1), Math.max(y0, y1)};
    }

    /** A frame counts as a crop when it shows clearly less than the whole scene. */
    static boolean isCrop(float[] frame) {
        return frame != null && (frame[2] < SCENE_W * 0.95f || frame[3] < SCENE_H * 0.95f);
    }
}
