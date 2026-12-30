package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Board shape rendering (zones, freehand doodles, movement arrows),
 * extracted from PitchBoardView in the CI-1135 god-file debt paydown.
 * Draws with the board's own Paint and coordinate mapping; behaviour
 * and chalk vocabulary unchanged.
 */
final class PitchBoardShapeDraw {
    private final PitchBoardView board;

    PitchBoardShapeDraw(PitchBoardView board) {
        this.board = board;
    }

    private static int zoneColor(String type) {
        if ("danger".equals(type)) return TrequoTheme.TACTICAL_DANGER;
        if ("opportunity".equals(type)) return TrequoTheme.TACTICAL_OPPORTUNITY;
        if ("line".equals(type)) return TrequoTheme.DEFENCE;
        if ("focus".equals(type)) return TrequoTheme.BALL;
        return TrequoTheme.TACTICAL_SPACE;
    }

    /**
     * Freehand ink: the same chalk vocabulary as the arrows (theme ink, round caps),
     * drawn as one polyline through the stored sample points.
     */
    void drawDoodle(Canvas c, JSONObject doodle, int a, boolean selected) {
        JSONArray xs = doodle.optJSONArray("x");
        JSONArray ys = doodle.optJSONArray("y");
        if (xs == null || ys == null || xs.length() < 2 || ys.length() < 2) return;
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(board.px(xs.optDouble(0)), board.py(ys.optDouble(0)));
        for (int i = 1; i < Math.min(xs.length(), ys.length()); i++) {
            path.lineTo(board.px(xs.optDouble(i)), board.py(ys.optDouble(i)));
        }
        board.paint.setStyle(Paint.Style.STROKE);
        board.paint.setStrokeCap(Paint.Cap.ROUND);
        board.paint.setStrokeJoin(Paint.Join.ROUND);
        board.paint.setStrokeWidth(PremiumUi.dpFloat(board.getContext(), selected ? 4 : ChalkDiagram.ROUTE_WIDTH_DP));
        board.paint.setColor(selected ? TrequoTheme.accent()
                : (EditorialUi.CREAM & PremiumUi.RGB_MASK) | (a << 24));
        board.paint.setPathEffect(null);
        board.paint.setShader(null);
        c.drawPath(path, board.paint);
        board.paint.setStyle(Paint.Style.FILL);
    }

    void drawZone(Canvas c, String type, double ux1, double uy1, double ux2, double uy2, int a, boolean selected) {
        int color = zoneColor(type);
        float x1 = board.px(ux1), y1 = board.py(uy1), x2 = board.px(ux2), y2 = board.py(uy2);
        float u = board.pH / 60f;
        board.paint.setPathEffect(null);
        if ("line".equals(type)) {
            if (selected) {
                board.paint.setStyle(Paint.Style.STROKE);
                board.paint.setStrokeWidth(u * 2.2f);
                board.paint.setColor(PitchBoardView.alpha(TrequoTheme.BALL, 90));
                c.drawLine(x1, y1, x2, y2, board.paint);
            }
            // Chalk outline (§4.2): solid 1.5 dp in the zone colour — the dashed line was the broadcast look.
            board.paint.setStyle(Paint.Style.STROKE);
            board.paint.setStrokeCap(Paint.Cap.ROUND);
            board.paint.setStrokeWidth(PremiumUi.dpFloat(board.getContext(), ChalkDiagram.ZONE_OUTLINE_WIDTH_DP));
            board.paint.setColor(PitchBoardView.alpha(color, a));
            c.drawLine(x1, y1, x2, y2, board.paint);
            board.paint.setStyle(Paint.Style.FILL);
            c.drawCircle(x1, y1, u * 0.9f, board.paint);
            c.drawCircle(x2, y2, u * 0.9f, board.paint);
            return;
        }
        RectF r = new RectF(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2));
        board.paint.setStyle(Paint.Style.FILL);
        board.paint.setColor(PitchBoardView.alpha(color, ChalkDiagram.zoneFillAlpha(a)));
        c.drawRoundRect(r, u * 1.2f, u * 1.2f, board.paint);
        board.paint.setStyle(Paint.Style.STROKE);
        board.paint.setStrokeWidth(selected ? PremiumUi.dpFloat(board.getContext(), ChalkDiagram.MAGNET_SELECTED_RING_WIDTH_DP) : PremiumUi.dpFloat(board.getContext(), ChalkDiagram.ZONE_OUTLINE_WIDTH_DP));
        board.paint.setColor(selected ? PitchBoardView.alpha(TrequoTheme.BALL, a) : PitchBoardView.alpha(color, a));
        c.drawRoundRect(r, u * 1.2f, u * 1.2f, board.paint);
        board.paint.setPathEffect(null);
    }

    void drawArrow(Canvas c, String type, float x1, float y1, float x2, float y2, JSONArray objects, int a, boolean selected) {
        // pull the tip back when it ends on a player so the head stays visible
        float pr = board.pH * 0.035f;
        for (int i = 0; i < objects.length(); i++) {
            JSONObject o = objects.optJSONObject(i);
            if (o == null || !"player".equals(o.optString("type", "player"))) continue;
            float ox = board.px(o.optDouble("x", 50)), oy = board.py(o.optDouble("y", 30));
            if (Math.hypot(x2 - ox, y2 - oy) < pr * 1.2f) {
                float d = (float) Math.hypot(x2 - x1, y2 - y1);
                if (d > pr * 2.4f) {
                    x2 = ox - (ox - x1) / d * pr * 1.25f;
                    y2 = oy - (oy - y1) / d * pr * 1.25f;
                }
                break;
            }
        }
        float u = board.pH / 60f;
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 2f) return;
        float ang = (float) Math.atan2(dy, dx);
        boolean curve = "rotate".equals(type);
        float cx = 0, cy = 0, endAng = ang;
        if (curve) {
            cx = (x1 + x2) / 2f - dy * 0.28f;
            cy = (y1 + y2) / 2f + dx * 0.28f;
            endAng = (float) Math.atan2(y2 - cy, x2 - cx);
        }
        // Chalk route (§4.2): cream, 2-3 dp, alpha 200, filled triangular head. The arrow type is
        // still carried by its treatment — dash for run/defend, wave for dribble, curve for rotate,
        // double line for shot, cross-bars for press — not by colour: chalk does not recolour meaning.
        float sw = PremiumUi.dpFloat(board.getContext(), ChalkDiagram.ROUTE_WIDTH_DP);
        if ("press".equals(type) || "shot".equals(type)) sw = PremiumUi.dpFloat(board.getContext(), ChalkDiagram.ROUTE_WIDTH_MAX_DP);
        int chalkA = a >= 255 ? ChalkDiagram.CHALK_ALPHA : a;
        int color = (EditorialUi.CREAM & PremiumUi.RGB_MASK) | (chalkA << 24);
        double headLen = ChalkDiagram.arrowheadLength(sw, PremiumUi.dpFloat(board.getContext(), 6f));
        double[] head;
        if (curve) {
            float sx = x2 - (float) Math.cos(endAng) * (float) headLen;
            float sy = y2 - (float) Math.sin(endAng) * (float) headLen;
            head = ChalkDiagram.filledArrowhead(sx, sy, x2, y2, sw, PremiumUi.dpFloat(board.getContext(), 6f));
        } else {
            head = ChalkDiagram.filledArrowhead(x1, y1, x2, y2, sw, PremiumUi.dpFloat(board.getContext(), 6f));
        }
        Path body = new Path();
        if ("dribble".equals(type)) {
            float blen = Math.max(1f, len - (float) headLen);
            float amp = u * 0.75f, wl = u * 4.5f;
            body.moveTo(x1, y1);
            for (float t = 3f; t < blen; t += 3f) {
                float off = amp * (float) Math.sin(2 * Math.PI * t / wl) * Math.min(1f, t / wl);
                body.lineTo(x1 + (float) Math.cos(ang) * t - (float) Math.sin(ang) * off,
                        y1 + (float) Math.sin(ang) * t + (float) Math.cos(ang) * off);
            }
        } else {
            body.moveTo(x1, y1);
            if (curve) body.quadTo(cx, cy, x2, y2);
            else body.lineTo(x2, y2);
        }
        board.paint.setStrokeCap(Paint.Cap.ROUND);
        board.paint.setStrokeJoin(Paint.Join.ROUND);
        board.paint.setStyle(Paint.Style.STROKE);
        if (selected) {
            board.paint.setPathEffect(null);
            board.paint.setStrokeWidth(sw + PremiumUi.dpFloat(board.getContext(), 5));
            board.paint.setColor(PitchBoardView.alpha(TrequoTheme.BALL, 95));
            c.drawPath(body, board.paint);
        }
        board.paint.setStrokeWidth(sw);
        board.paint.setColor(color);
        if ("run".equals(type)) board.paint.setPathEffect(new DashPathEffect(new float[]{u * 1.8f, u * 1.4f}, 0));
        else if ("defend".equals(type)) board.paint.setPathEffect(new DashPathEffect(new float[]{u * 0.9f, u * 1.1f}, 0));
        else board.paint.setPathEffect(null);
        if ("shot".equals(type)) {
            float ox = -(float) Math.sin(ang) * sw * 0.9f, oy = (float) Math.cos(ang) * sw * 0.9f;
            board.paint.setStrokeWidth(sw * 0.55f);
            c.save();
            c.translate(ox, oy);
            c.drawPath(body, board.paint);
            c.restore();
            c.save();
            c.translate(-ox, -oy);
            c.drawPath(body, board.paint);
            c.restore();
        } else {
            c.drawPath(body, board.paint);
        }
        board.paint.setPathEffect(null);
        if ("press".equals(type)) {
            board.paint.setStrokeWidth(Math.max(2f, sw * 0.6f));
            float nx = -(float) Math.sin(ang), ny = (float) Math.cos(ang);
            for (float f : new float[]{0.3f, 0.5f}) {
                float tx = x1 + (x2 - x1) * f, ty = y1 + (y2 - y1) * f;
                c.drawLine(tx - nx * sw * 1.6f, ty - ny * sw * 1.6f, tx + nx * sw * 1.6f, ty + ny * sw * 1.6f, board.paint);
            }
        }
        Path headPath = new Path();
        headPath.moveTo((float) head[0], (float) head[1]);
        headPath.lineTo((float) head[2], (float) head[3]);
        headPath.lineTo((float) head[4], (float) head[5]);
        headPath.close();
        board.paint.setStyle(Paint.Style.FILL);
        board.paint.setColor(color);
        c.drawPath(headPath, board.paint);
    }
}
