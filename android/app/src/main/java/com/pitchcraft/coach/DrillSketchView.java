package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Tap-to-place drill diagram editor. Produces the library's entity strings
 * ("player|us|3|42.0,24.0|", "ball|||x,y|", "cone|||x,y|") on the 100 x 64 drill grid, using the same
 * pitch fit as {@link DrillDiagramView}. Tap places the active marker, tap on an existing marker of the
 * same kind removes it, so a slip is one tap to fix. Static markers only; animation is authored data.
 */
final class DrillSketchView extends View {
    static final String TOOL_US = "us", TOOL_THEM = "them", TOOL_BALL = "ball", TOOL_CONE = "cone";
    private static final float GRID_W = 100f, GRID_H = 64f;
    private static final float PITCH_H_GRID = 100f * 68f / 105f;
    private static final float TOP_GRID = (GRID_H - PITCH_H_GRID) / 2f;

    interface Listener { void onChanged(); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<String> entities = new ArrayList<>();
    private String tool = TOOL_US;
    private Listener listener;

    DrillSketchView(Context context) {
        super(context);
        setContentDescription(getContext().getString(R.string.cd_drill_diagram));
        setMinimumHeight(PremiumUi.dp(context, 220));
    }

    void setListener(Listener l) { listener = l; }

    void setTool(String t) { tool = t; }

    String tool() { return tool; }

    List<String> entities() { return new ArrayList<>(entities); }

    void setEntities(List<String> list) {
        entities.clear();
        if (list != null) entities.addAll(list);
        invalidate();
    }

    void clear() {
        entities.clear();
        changed();
    }

    boolean undo() {
        if (entities.isEmpty()) return false;
        entities.remove(entities.size() - 1);
        changed();
        return true;
    }

    private void changed() {
        invalidate();
        if (listener != null) listener.onChanged();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, Math.round(width * 68f / 105f));
    }

    private float gx(float px) { return px / getWidth() * GRID_W; }

    private float gy(float py) { return TOP_GRID + py / getHeight() * PITCH_H_GRID; }

    private float sx(float g) { return g / GRID_W * getWidth(); }

    private float sy(float g) { return (g - TOP_GRID) / PITCH_H_GRID * getHeight(); }

    /** Pure placement rule: the entity string for a tool at a grid point, with the next shirt number. */
    static String entityFor(String tool, float x, float y, List<String> existing) {
        x = Math.max(1f, Math.min(99f, x));
        y = Math.max(1f, Math.min(63f, y));
        String pos = String.format(Locale.ROOT, "%.1f,%.1f", x, y);
        switch (tool) {
            case TOOL_BALL: return "ball|||" + pos + "|";
            case TOOL_CONE: return "cone|||" + pos + "|";
            default: {
                String team = TOOL_THEM.equals(tool) ? "them" : "us";
                int n = 1;
                for (String e : existing) if (e.startsWith("player|" + team + "|")) n++;
                return "player|" + team + "|" + n + "|" + pos + "|";
            }
        }
    }

    private static String kindOf(String raw) {
        String[] f = raw.split("\\|", -1);
        return "player".equals(f[0]) ? "player|" + f[1] : f[0];
    }

    private static float[] pointOf(String raw) {
        String[] f = raw.split("\\|", -1);
        String[] xy = f[3].split(",");
        return new float[]{Float.parseFloat(xy[0]), Float.parseFloat(xy[1])};
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float x = gx(e.getX()), y = gy(e.getY());
            String toolKind = TOOL_BALL.equals(tool) ? "ball" : TOOL_CONE.equals(tool) ? "cone" : "player|" + (TOOL_THEM.equals(tool) ? "them" : "us");
            for (int i = entities.size() - 1; i >= 0; i--) {
                String raw = entities.get(i);
                if (!kindOf(raw).equals(toolKind)) continue;
                float[] p = pointOf(raw);
                if (Math.hypot(p[0] - x, p[1] - y) < 4f) {
                    entities.remove(i);
                    changed();
                    performClick();
                    return true;
                }
            }
            entities.add(entityFor(tool, x, y, entities));
            changed();
            performClick();
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        TacticalPitch.drawChalkPitch(c, paint, 0, 0, getWidth(), getHeight(), d);
        float r = Math.max(getWidth() * 0.03f, 10f * d);
        for (String raw : entities) {
            String[] f = raw.split("\\|", -1);
            float[] p = pointOf(raw);
            float x = sx(p[0]), y = sy(p[1]);
            if ("ball".equals(f[0])) TacticalPitch.drawBall(c, paint, x, y, r * 0.6f);
            else if ("cone".equals(f[0])) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2f * d);
                paint.setColor(TrequoTheme.TACTICAL_CONE);
                c.drawCircle(x, y, r * 0.6f, paint);
            } else TacticalPitch.drawPlayer(c, paint, x, y, r, "them".equals(f[1]), f[2]);
        }
        paint.setStyle(Paint.Style.FILL);
    }
}
