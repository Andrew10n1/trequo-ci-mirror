package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Pure tactical-storytelling vocabulary for {@link AnimatedSceneView} (12 Dec 2026):
 * curved runs, phase windows, trigger pulses, arrow heads and cover shadows.
 *
 * <p>Every field is optional and backward-compatible — data without these fields
 * renders exactly as before:
 * <ul>
 *   <li>{@code "curve": true} or {@code "curve": 0..1} on any pathed entity
 *       (player, ball, cone, shadow): the path is smoothed through its waypoints
 *       (Catmull-Rom, blended with the straight line by the amount; 1 = full curve).
 *       Waypoints are still visited exactly at their keyframe times.</li>
 *   <li>{@code "phase": [start, end]} (fractions of the scene, 0..1) on a label,
 *       zone, arrow or shadow: it fades in at {@code start} and out at {@code end}.
 *       No phase = always visible.</li>
 *   <li>{@code "pulse": [start, end]} on a ring, label or player: an expanding,
 *       fading ring marks the trigger moment inside that window.</li>
 *   <li>Arrow entity {@code {type:"arrow", from:[x,y], to:[x,y],
 *       style:"pass"|"run"|"press", phase:[start,end]}}: drawn in across its
 *       phase window (full arrow when no phase is given).</li>
 *   <li>Shadow entity {@code {type:"shadow", path:[...] | at:[x,y],
 *       toward:[x,y] | angle:degrees, length:units, spread:degrees, phase, curve}}:
 *       the translucent sector of passing lane a presser blocks. With a path it
 *       follows the presser; {@code toward} aims it, {@code angle} (0 = right,
 *       positive = clockwise on screen) is the alternative aim.</li>
 * </ul>
 *
 * <p>Reduced motion: no fades, no draw-in, no pulse — every beat is shown static
 * and complete, so the final frame still tells the whole story. This class has
 * no Android imports; all geometry is unit-testable on the JVM. Scene units are
 * the authored 100 x 60 schematic frame, as everywhere else in the view.
 */
final class SceneVocabulary {
    private SceneVocabulary() {}

    /** Fade length at each end of a phase window, as a fraction of the scene. */
    static final float FADE = 0.07f;

    // ---- Optional-field parsing (JSON-null safe: optString/optDouble on a JSON
    // null are not reliable on Android, so every read is guarded by isNull). ----

    /** Curve amount of an entity: {@code true} = 1, a number is clamped to 0..1, anything else (incl. JSON null) = 0. */
    static float curveAmount(JSONObject entity) {
        if (entity == null || entity.isNull("curve")) return 0f;
        Object v = entity.opt("curve");
        if (v instanceof Boolean) return (Boolean) v ? 1f : 0f;
        if (v instanceof Number) {
            float a = ((Number) v).floatValue();
            return Float.isNaN(a) ? 0f : Math.max(0f, Math.min(1f, a));
        }
        return 0f;
    }

    /**
     * A {@code [start, end]} window field ("phase" or "pulse") as {start, end}
     * clamped to 0..1 with start &lt;= end, or null when absent/malformed
     * (including JSON null). A reversed window is swapped, never rejected, so a
     * typo degrades to a visible beat instead of a missing one.
     */
    static float[] windowOf(JSONObject entity, String key) {
        if (entity == null || entity.isNull(key)) return null;
        JSONArray w = entity.optJSONArray(key);
        if (w == null || w.length() < 2 || w.isNull(0) || w.isNull(1)) return null;
        double a = w.optDouble(0, Double.NaN), b = w.optDouble(1, Double.NaN);
        if (Double.isNaN(a) || Double.isNaN(b)) return null;
        float s = clamp01((float) a), e = clamp01((float) b);
        return s <= e ? new float[]{s, e} : new float[]{e, s};
    }

    static float clamp01(float v) {
        return Float.isNaN(v) ? 0f : Math.max(0f, Math.min(1f, v));
    }

    private static float smooth(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    // ---- Phase windows ----

    /**
     * Visibility alpha 0..1 of a phase-windowed entity at {@code progress}.
     * No window, or reduced motion, is always fully visible (the static frame
     * shows every beat). A window starting at 0 has no fade-in and one ending
     * at 1 has no fade-out, so "appears when the trap closes and stays" is
     * {@code [0.5, 1]}.
     */
    static float phaseAlpha(float[] window, float progress, boolean reduced) {
        if (window == null || reduced) return 1f;
        float p = clamp01(progress), s = window[0], e = window[1];
        if (p < s || p > e) return 0f;
        float fade = Math.min(FADE, (e - s) / 2f);
        if (fade <= 0f) return 1f;
        float in = s <= 0f ? 1f : smooth((p - s) / fade);
        float out = e >= 1f ? 1f : smooth((e - p) / fade);
        return Math.min(in, out);
    }

    /**
     * How far an arrow has drawn itself in at {@code progress}: 0 before its
     * phase window, easing to 1 at the window's end, 1 after it. No window or
     * reduced motion draws the complete arrow.
     */
    static float drawFraction(float[] window, float progress, boolean reduced) {
        if (window == null || reduced) return 1f;
        float p = clamp01(progress);
        if (p <= window[0]) return 0f;
        if (p >= window[1]) return 1f;
        return smooth((p - window[0]) / (window[1] - window[0]));
    }

    /**
     * Trigger pulse at {@code progress}: {radiusScale, alpha} of the expanding
     * ring, or null when there is no pulse to draw (no window, outside it, or
     * reduced motion — the static ring/marker alone marks the trigger).
     */
    static float[] pulse(float[] window, float progress, boolean reduced) {
        if (window == null || reduced) return null;
        float p = clamp01(progress);
        if (p < window[0] || p > window[1] || window[1] <= window[0]) return null;
        float t = (p - window[0]) / (window[1] - window[0]);
        return new float[]{1f + 0.9f * t, (1f - t) * 0.85f};
    }

    // ---- Curved paths ----

    /**
     * Position on a waypoint path at {@code phase} (equal time per segment, as
     * before), smoothed by {@code curve} 0..1. Curve 0, a path of fewer than
     * three points, and every keyframe instant return exactly the old linear
     * result, so old data and authored timings are unchanged.
     */
    static float[] interpolate(JSONArray path, float phase, float curve) {
        if (path == null || path.length() == 0) return new float[]{50f, 30f};
        if (path.length() == 1) return point(path.optJSONArray(0));
        float bounded = clamp01(phase);
        float scaled = bounded * (path.length() - 1);
        int from = Math.min(path.length() - 2, (int) Math.floor(scaled));
        float amount = scaled - from;
        float[] a = point(path.optJSONArray(from));
        float[] b = point(path.optJSONArray(from + 1));
        float[] linear = {a[0] + (b[0] - a[0]) * amount, a[1] + (b[1] - a[1]) * amount};
        if (curve <= 0f || path.length() < 3 || amount == 0f) return linear;
        // Catmull-Rom through a..b, neighbours clamped at the ends (duplicated
        // endpoints keep the first/last segment from overshooting the frame).
        float[] p0 = point(path.optJSONArray(Math.max(0, from - 1)));
        float[] p3 = point(path.optJSONArray(Math.min(path.length() - 1, from + 2)));
        float t = amount, t2 = t * t, t3 = t2 * t;
        float[] curved = new float[2];
        for (int axis = 0; axis < 2; axis++) {
            curved[axis] = 0.5f * ((2f * a[axis])
                    + (-p0[axis] + b[axis]) * t
                    + (2f * p0[axis] - 5f * a[axis] + 4f * b[axis] - p3[axis]) * t2
                    + (-p0[axis] + 3f * a[axis] - 3f * b[axis] + p3[axis]) * t3);
        }
        float k = Math.min(1f, curve);
        return new float[]{linear[0] + (curved[0] - linear[0]) * k,
                linear[1] + (curved[1] - linear[1]) * k};
    }

    static float[] point(JSONArray point) {
        if (point == null || point.length() < 2) return new float[]{50f, 30f};
        return new float[]{(float) point.optDouble(0, 50), (float) point.optDouble(1, 30)};
    }

    /** A point field ("from", "to", "at", "toward") or null when absent/malformed/JSON-null. */
    static float[] pointField(JSONObject entity, String key) {
        if (entity == null || entity.isNull(key)) return null;
        JSONArray p = entity.optJSONArray(key);
        if (p == null || p.length() < 2 || p.isNull(0) || p.isNull(1)) return null;
        double x = p.optDouble(0, Double.NaN), y = p.optDouble(1, Double.NaN);
        return Double.isNaN(x) || Double.isNaN(y) ? null : new float[]{(float) x, (float) y};
    }

    // ---- Arrows ----

    /**
     * Arrow geometry in scene units: {tipX, tipY, leftX, leftY, rightX, rightY}
     * for an arrow from {@code from} toward {@code to}, drawn {@code fraction}
     * of the way, with a head of {@code headLength} units. The head only
     * appears once the shaft is long enough to carry it (fraction &gt; 0.12)
     * and never overshoots the target. Null for a zero-length arrow.
     */
    static float[] arrowHead(float[] from, float[] to, float fraction, float headLength) {
        if (from == null || to == null) return null;
        float dx = to[0] - from[0], dy = to[1] - from[1];
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.01f) return null;
        float f = clamp01(fraction);
        float tipX = from[0] + dx * f, tipY = from[1] + dy * f;
        float head = Math.min(headLength, len * f);
        if (f <= 0.12f || head <= 0f) return new float[]{tipX, tipY, tipX, tipY, tipX, tipY};
        double angle = Math.atan2(dy, dx);
        double spread = 0.42; // same head angle as the diagram arrows
        return new float[]{tipX, tipY,
                (float) (tipX - head * Math.cos(angle - spread)),
                (float) (tipY - head * Math.sin(angle - spread)),
                (float) (tipX - head * Math.cos(angle + spread)),
                (float) (tipY - head * Math.sin(angle + spread))};
    }

    // ---- Cover shadow ----

    /**
     * Cover-shadow sector in scene units: {apexX, apexY, startX, startY, endX,
     * endY, midX, midY} — the presser at {@code apex}, the blocked lane opening
     * toward {@code toward} (or along {@code angleDeg} when {@code toward} is
     * null), {@code length} units long and {@code spreadDeg} wide. When no
     * length is authored (<= 0) and a target is given, the sector reaches a
     * little past the target so the blocked receiver sits inside it. Null when
     * there is no usable aim.
     */
    static float[] shadowSector(float[] apex, float[] toward, double angleDeg,
                                float length, float spreadDeg) {
        if (apex == null) return null;
        double angle;
        float len = length;
        if (toward != null) {
            float dx = toward[0] - apex[0], dy = toward[1] - apex[1];
            float dist = (float) Math.hypot(dx, dy);
            if (dist < 0.01f) return null;
            angle = Math.atan2(dy, dx);
            if (len <= 0f) len = Math.min(34f, dist + 8f);
        } else {
            if (Double.isNaN(angleDeg)) return null;
            angle = Math.toRadians(angleDeg);
            if (len <= 0f) len = 18f;
        }
        len = Math.max(2f, Math.min(45f, len));
        double half = Math.toRadians(Math.max(4f, Math.min(90f, spreadDeg <= 0f ? 36f : spreadDeg))) / 2.0;
        return new float[]{apex[0], apex[1],
                (float) (apex[0] + len * Math.cos(angle - half)),
                (float) (apex[1] + len * Math.sin(angle - half)),
                (float) (apex[0] + len * Math.cos(angle + half)),
                (float) (apex[1] + len * Math.sin(angle + half)),
                (float) (apex[0] + len * Math.cos(angle)),
                (float) (apex[1] + len * Math.sin(angle))};
    }

    // ---- Derived movement cues (27 Dec 2026, all570 renderer lane) ----
    // Arrow/shadow entities are authored in only a handful of scenes, so the
    // board derives its direction from the authored paths themselves: a
    // player path is a run, the ball path is a pass. Nothing is inferred
    // beyond that — pressing, for example, is never guessed from a run.

    /** Net start-to-end movement of a path in scene units; 0 for a missing/short path. */
    static float netMove(JSONArray path) {
        if (path == null || path.length() < 2) return 0f;
        float[] a = point(path.optJSONArray(0));
        float[] b = point(path.optJSONArray(path.length() - 1));
        return (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
    }

    /** A derived run/pass cue is drawn only when the authored move is at least this many scene units. */
    static final float CUE_MIN_MOVE = 4f;

    /**
     * Ghost start-token alpha 0..1: absent on the first frame (the token is
     * there), fading in as the player leaves and holding quiet afterwards.
     * Reduced motion shows the complete final frame, ghost included, so the
     * start position still reads without animation.
     */
    static float ghostAlpha(float progress, boolean reduced) {
        if (reduced) return 0.85f;
        return smooth(clamp01(progress) / 0.18f) * 0.85f;
    }

    /**
     * Destination-ring alpha 0..1: the target ring settles in over the last
     * quarter of the scene so arrival reads as a beat, not a pop. Reduced
     * motion shows it complete.
     */
    static float destinationAlpha(float progress, boolean reduced) {
        if (reduced) return 1f;
        return smooth((clamp01(progress) - 0.72f) / 0.28f);
    }

    /** Scales the alpha channel of an ARGB colour by {@code k} 0..1 (phase fades). */
    static int withAlpha(int argb, float k) {
        int a = Math.round(((argb >>> 24) & 0xFF) * clamp01(k));
        return (a << 24) | (argb & PremiumUi.RGB_MASK);
    }
}
