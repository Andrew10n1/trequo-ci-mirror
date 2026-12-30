package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Thumbnail of one saved board scenario: flat pitch, markers, arrows and zones of its first phase,
 * drawn straight from the stored JSON so the library never has to load a scenario to show it.
 * Pure drawing, no touch. Board space is 100 x 60.
 */
final class BoardThumbView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path arrowHead = new android.graphics.Path();
    private final JSONObject phase;
    private final String description;

    /** Tools/preview constructor: empty board thumbnail. */
    BoardThumbView(Context context) {
        this(context, null);
    }

    BoardThumbView(Context context, JSONObject scenario) {
        super(context);
        JSONArray phases = scenario == null ? null : scenario.optJSONArray("phases");
        this.phase = phases == null ? null : phases.optJSONObject(0);
        int markers = phase == null || phase.optJSONArray("objects") == null ? 0 : phase.optJSONArray("objects").length();
        int count = phases == null ? 0 : phases.length();
        description = (scenario == null ? "Empty" : scenario.optString("name", "Scenario")) + ", " + count
                + (count == 1 ? " phase, " : " phases, ") + markers + (markers == 1 ? " marker" : " markers");
        setContentDescription(description);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private final RectF drawScratch_p = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        // Flat board, Trequo geometry: rounded plate, violet surround
        // showing at the corners, no perspective/dome squash.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_A);
        float corner = Math.min(w, h) * 0.06f;
        c.drawRoundRect(0, 0, w, h, corner, corner, paint);
        float pad = Math.min(w, h) * 0.05f;
        RectF p = drawScratch_p; p.set(pad, pad, w - pad, h - pad);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, h / 90f));
        paint.setColor(TrequoTheme.PITCH_LINE);
        c.drawRect(p, paint);
        c.drawLine(p.centerX(), p.top, p.centerX(), p.bottom, paint);
        c.drawCircle(p.centerX(), p.centerY(), p.height() * 0.15f, paint);
        // Thirds + boxes + spots, same flat grammar as the full board.
        paint.setAlpha(90);
        c.drawLine(p.left + p.width() / 3f, p.top, p.left + p.width() / 3f, p.bottom, paint);
        c.drawLine(p.left + p.width() * 2f / 3f, p.top, p.left + p.width() * 2f / 3f, p.bottom, paint);
        paint.setAlpha(255);
        float boxW = p.width() * 0.14f, boxH = p.height() * 0.52f;
        float boxT = p.centerY() - boxH / 2f;
        c.drawRect(p.left, boxT, p.left + boxW, boxT + boxH, paint);
        c.drawRect(p.right - boxW, boxT, p.right, boxT + boxH, paint);
        paint.setStyle(Paint.Style.FILL);
        c.drawCircle(p.centerX(), p.centerY(), Math.max(1.2f, h / 90f), paint);
        c.drawCircle(p.left + boxW * 0.68f, p.centerY(), Math.max(1.2f, h / 90f), paint);
        c.drawCircle(p.right - boxW * 0.68f, p.centerY(), Math.max(1.2f, h / 90f), paint);
        if (phase == null) return;
        JSONArray zones = phase.optJSONArray("zones");
        if (zones != null) for (int i = 0; i < zones.length(); i++) {
            JSONObject z = zones.optJSONObject(i);
            if (z == null) continue;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((TrequoTheme.ZONE & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_27);
            c.drawRect(x(p, z.optDouble("x1")), y(p, z.optDouble("y1")), x(p, z.optDouble("x2")), y(p, z.optDouble("y2")), paint);
        }
        JSONArray arrows = phase.optJSONArray("arrows");
        if (arrows != null) for (int i = 0; i < arrows.length(); i++) {
            JSONObject a = arrows.optJSONObject(i);
            JSONArray f = a == null ? null : a.optJSONArray("from"), t = a == null ? null : a.optJSONArray("to");
            if (f == null || t == null || f.length() < 2 || t.length() < 2) continue;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, h / 70f));
            paint.setColor(arrowColor(a.optString("type", "pass")));
            float ax = x(p, f.optDouble(0)), ay = y(p, f.optDouble(1));
            float bx = x(p, t.optDouble(0)), by = y(p, t.optDouble(1));
            c.drawLine(ax, ay, bx, by, paint);
            // Arrowhead: a bare line does not say which way play moves.
            double ang = Math.atan2(by - ay, bx - ax);
            float head = Math.max(4f, h * 0.045f);
            paint.setStyle(Paint.Style.FILL);
            android.graphics.Path tri = arrowHead; tri.reset();
            tri.moveTo(bx, by);
            tri.lineTo(bx - head * (float) Math.cos(ang - 0.45), by - head * (float) Math.sin(ang - 0.45));
            tri.lineTo(bx - head * (float) Math.cos(ang + 0.45), by - head * (float) Math.sin(ang + 0.45));
            tri.close();
            c.drawPath(tri, paint);
        }
        JSONArray objects = phase.optJSONArray("objects");
        if (objects != null) for (int i = 0; i < objects.length(); i++) {
            JSONObject o = objects.optJSONObject(i);
            if (o == null) continue;
            String type = o.optString("type", "player");
            float cx = x(p, o.optDouble("x", 50)), cy = y(p, o.optDouble("y", 30));
            paint.setStyle(Paint.Style.FILL);
            float r = Math.max(2.5f, h * 0.035f);
            if ("ball".equals(type)) {
                paint.setColor(TrequoTheme.BALL);
                r *= 0.7f;
            } else if ("cone".equals(type)) {
                paint.setColor(TrequoTheme.TACTICAL_CONE);
                r *= 0.8f;
            } else if ("note".equals(type)) {
                paint.setColor(TrequoTheme.PITCH_TEXT);
                r *= 0.6f;
            } else {
                paint.setColor("them".equals(o.optString("team")) ? TrequoWorld.COURT : TrequoWorld.WHITE);
            }
            c.drawCircle(cx, cy, r, paint);
            if (!"ball".equals(type) && !"note".equals(type)) {
                // Ringed magnet, matching the full board's marker.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, r * 0.28f));
                paint.setColor(TrequoTheme.PITCH_LINE);
                c.drawCircle(cx, cy, r, paint);
            }
        }
    }

    static int arrowColor(String type) {
        switch (type) {
            case "press": case "defend": return TrequoTheme.DEFENCE;
            case "run": case "dribble": return TrequoTheme.RUN;
            case "shot": return TrequoTheme.TACTICAL_DANGER;
            case "rotate": return TrequoTheme.TACTICAL_ROTATE;
            default: return TrequoTheme.PASS;
        }
    }

    private static float x(RectF p, double ux) {
        return p.left + (float) ux * p.width() / 100f;
    }

    private static float y(RectF p, double uy) {
        return p.top + (float) uy * p.height() / 60f;
    }

    String describe() {
        return description;
    }
}
