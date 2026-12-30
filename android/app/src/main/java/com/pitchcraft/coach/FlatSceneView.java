package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Original flat illustration for the teaching screens: heavy outlines, flat fills, an offset
 * shadow under every shape, no photographs. One scene per theme; {@link #setStep} reveals the
 * scene a stage at a time (0 = pitch only, up to {@link #MAX_STEP}). Drawn on a 346 x 296 grid and
 * scaled to the view. Tactical colours come from TrequoTheme and keep their meaning.
 */
final class FlatSceneView extends View {
    static final int MAX_STEP = 3;
    private static final float W = 346f, H = 296f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private String theme = "build";
    // Gold-once: on Learn the continue CTA is the screen's one
    // gold, so the scene markers/arrow go lavender there. Other
    // screens keep the Tifo gold scene as their one gold.
    private boolean quietGold;

    void setQuietGold(boolean value) {
        quietGold = value;
        invalidate();
    }

    private int sceneGold() {
        return quietGold ? 0xFFB896FF : PremiumUi.TIFO_GOLD;
    }

    private int homeTeam() {
        return quietGold ? 0xFFB896FF : TrequoTheme.TEAM_HOME;
    }
    private int step = MAX_STEP;

    FlatSceneView(Context context) {
        super(context);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        setContentDescription(describe());
    }

    void setTheme(String value) {
        theme = value == null ? "build" : value;
        setContentDescription(describe());
        invalidate();
    }

    void setStep(int value) {
        step = Math.max(0, Math.min(MAX_STEP, value));
        setContentDescription(describe());
        invalidate();
    }

    /**
     * Text alternative for the flat scene, mirroring what the current
     * theme/step actually draws (step 0 = pitch only, then our team, their
     * team and the ball, then the teaching arrow).
     */
    String describe() {
        switch (theme) {
            case "cover":
                return "Illustration: stadium at dusk under floodlights"
                        + (step <= 0 ? ", empty pitch." : ", players gathering on the pitch.");
            case "return":
                return "Illustration: stadium at dusk, players back on the pitch under floodlights.";
            case "recall":
                return "Illustration: a large question mark over the pitch.";
            case "reflect":
                return "Illustration: a large tick over the pitch.";
            case "drill":
                return "Illustration: four cones in a square on the pitch"
                        + (step >= 1 ? ", a passing line between the top cones" : "")
                        + (step >= 2 ? ", a player in the middle" : "")
                        + (step >= 3 ? ", ball at their feet" : "") + ".";
            default:
                String scene;
                switch (theme) {
                    case "press": scene = "pressing the ball carrier"; break;
                    case "overload": scene = "overloading one side of the pitch"; break;
                    case "transition": scene = "breaking forward in transition"; break;
                    case "setpiece": scene = "attacking a set piece in the box"; break;
                    case "decide": scene = "choosing between two passing options"; break;
                    default: scene = "building up from the back"; break;
                }
                if (step <= 0) return "Illustration: empty pitch, " + scene + " not shown yet.";
                StringBuilder sb = new StringBuilder("Illustration: pitch showing ")
                        .append(scene).append(", our team in position");
                if (step >= 2) sb.append(", opponents and the ball shown");
                if (step >= 3) sb.append(", arrow marking the key movement");
                return sb.append('.').toString();
        }
    }

    int step() {
        return step;
    }

    String theme() {
        return theme;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        if (MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED) w = Math.round(W * getResources().getDisplayMetrics().density);
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec) : Math.round(w * H / W);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas c) {
        float sx = getWidth() / W, sy = getHeight() / H;
        float s = Math.max(sx, sy);
        c.save();
        c.translate((getWidth() - W * s) / 2f, (getHeight() - H * s) / 2f);
        c.scale(s, s);
        if ("cover".equals(theme) || "return".equals(theme)) drawDusk(c);
        else drawPitchScene(c);
        c.restore();
    }

    // ---- scenes ----

    private void drawDusk(Canvas c) {
        boolean ret = "return".equals(theme);
        int top = ret ? 0xFF2A1B4D : 0xFF1B1033;
        int mid = ret ? 0xFF4A2A8A : 0xFF2A1848; // Lane B redo: Tifo gold-on-violet, no pink/orange dusk
        int low = 0xFF201438;
        fill.setShader(new LinearGradient(0, 0, 0, H, new int[]{top, mid, low}, new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(-W, -H, W * 2, H * 2, fill);
        fill.setShader(null);
        // sun / moon disc
        fill.setColor(sceneGold()); // one gold disc
        c.drawCircle(246, 150, 34, fill);
        // floodlight towers
        tower(c, 56, 70);
        tower(c, 292, 90);
        // pitch band
        fill.setColor(SceneTokens.SCENE_PITCH_FLAT);
        c.drawRect(-W, 196, W * 2, H * 2, fill);
        fill.setColor(SceneTokens.SCENE_BOARD);
        c.drawRect(-W, 226, W * 2, 248, fill);
        stroke(c, SceneTokens.SCENE_LINE_SOLID, 3f);
        c.drawLine(-W, 206, W * 2, 206, line);
        // ball on a spot, always visible
        shadowed(c, 173, 238, 12, 0xFFFFFFFF);
        // players appear in steps on the cover; the return card shows all
        int n = ret ? 3 : Math.min(3, step);
        for (int i = 0; i < n; i++) person(c, 92 + i * 84, 222, i == 1 ? TrequoTheme.TEAM_OPPONENT : homeTeam());
    }

    private void tower(Canvas c, float x, float h) {
        stroke(c, 0xFF120A22, 4f);
        c.drawLine(x, 196, x, 196 - h, line);
        fill.setColor(0xFF120A22);
        rect.set(x - 24, 196 - h - 18, x + 24, 196 - h + 4);
        c.drawRoundRect(rect, 4, 4, fill);
        fill.setColor(0xFFFFF3C8);
        for (int i = 0; i < 3; i++) c.drawCircle(x - 14 + i * 14, 196 - h - 7, 4, fill);
    }

    private void drawPitchScene(Canvas c) {
        boolean recall = "recall".equals(theme), decide = "decide".equals(theme), drill = "drill".equals(theme),
                reflect = "reflect".equals(theme);
        fill.setColor(SceneTokens.SCENE_PITCH_FLAT);
        c.drawRect(-W, -H, W * 2, H * 2, fill);
        // No stripe bands (board grammar section K, proof matrix
        // 2026-12-28): one flat violet pitch plate, markings only.
        stroke(c, SceneTokens.SCENE_LINE_SOLID, 3.5f);
        rect.set(14, 14, W - 14, H - 14);
        c.drawRoundRect(rect, 10, 10, line);
        c.drawLine(W / 2, 14, W / 2, H - 14, line);
        c.drawCircle(W / 2, H / 2, 40, line);

        if (recall || reflect) {
            // a big flat question or tick mark made of a bold shape
            fill.setColor(sceneGold());
            c.drawCircle(W / 2 + 6, H / 2 + 6, 70, shade());
            fill.setColor(sceneGold());
            c.drawCircle(W / 2, H / 2, 70, fill);
            stroke(c, 0xFF1B1033, 14f);
            path.reset();
            if (reflect) {
                path.moveTo(W / 2 - 34, H / 2 + 2);
                path.lineTo(W / 2 - 8, H / 2 + 30);
                path.lineTo(W / 2 + 38, H / 2 - 30);
            } else {
                path.moveTo(W / 2 - 22, H / 2 - 20);
                path.cubicTo(W / 2 - 22, H / 2 - 56, W / 2 + 26, H / 2 - 56, W / 2 + 26, H / 2 - 20);
                path.cubicTo(W / 2 + 26, H / 2 - 2, W / 2, H / 2 - 4, W / 2, H / 2 + 14);
                c.drawPath(path, line);
                path.reset();
                path.moveTo(W / 2, H / 2 + 34);
                path.lineTo(W / 2, H / 2 + 36);
            }
            c.drawPath(path, line);
            return;
        }

        if (drill) {
            // cones in a square and one runner
            float[][] cones = {{90, 90}, {256, 90}, {90, 206}, {256, 206}};
            for (float[] k : cones) cone(c, k[0], k[1]);
            if (step >= 1) {
                stroke(c, sceneGold(), 5f);
                dashed(c, 90, 90, 256, 90);
            }
            if (step >= 2) person(c, 173, 150, homeTeam());
            if (step >= 3) shadowed(c, 205, 160, 10, 0xFFFFFFFF);
            return;
        }

        // team shapes per theme; step reveals: 1 = our team, 2 = their team and ball, 3 = the arrow that teaches
        float[][] us, them;
        float[] ball;
        float[][] arrow;
        switch (theme) {
            case "press":
                us = new float[][]{{150, 110}, {116, 190}, {206, 168}, {76, 120}};
                them = new float[][]{{236, 138}, {262, 214}, {286, 92}};
                ball = new float[]{248, 142};
                arrow = new float[][]{{150, 110}, {214, 128}};
                break;
            case "overload":
                us = new float[][]{{100, 150}, {160, 112}, {170, 190}, {230, 150}};
                them = new float[][]{{200, 120}, {214, 176}};
                ball = new float[]{108, 156};
                arrow = new float[][]{{108, 156}, {160, 120}, {226, 150}};
                break;
            case "transition":
                us = new float[][]{{120, 150}, {190, 110}, {230, 196}};
                them = new float[][]{{86, 100}, {104, 210}, {150, 168}};
                ball = new float[]{126, 156};
                arrow = new float[][]{{126, 156}, {214, 120}, {290, 126}};
                break;
            case "setpiece":
                us = new float[][]{{228, 120}, {248, 156}, {214, 190}};
                them = new float[][]{{258, 128}, {236, 172}, {282, 190}};
                ball = new float[]{34, 34};
                arrow = new float[][]{{34, 34}, {160, 70}, {230, 128}};
                break;
            case "decide":
                us = new float[][]{{110, 150}, {170, 100}, {170, 200}};
                them = new float[][]{{220, 150}, {250, 110}};
                ball = new float[]{116, 156};
                arrow = new float[][]{{116, 156}, {168, 106}};
                break;
            default:
                us = new float[][]{{70, 150}, {130, 90}, {130, 210}, {196, 150}};
                them = new float[][]{{240, 110}, {240, 190}};
                ball = new float[]{78, 156};
                arrow = new float[][]{{78, 156}, {130, 96}, {196, 150}};
                break;
        }
        if (step >= 1) for (float[] p : us) person(c, p[0], p[1], homeTeam());
        if (step >= 2) {
            for (float[] p : them) person(c, p[0], p[1], TrequoTheme.TEAM_OPPONENT);
            shadowed(c, ball[0], ball[1], 9, 0xFFFFFFFF);
        }
        if (step >= 3) {
            // Tifo grammar: space disc, ringed key player, one huge
            // gold arrow = the lesson. Dashed = the pass option.
            TacticalPitch.drawSpaceDisc(c, fill,
                    arrow[arrow.length - 1][0], arrow[arrow.length - 1][1], 44f);
            TacticalPitch.drawKeyRing(c, fill, us[0][0], us[0][1], 24f, 1f);
            stroke(c, 0xFFB896FF, 4f);
            dashed(c, ball[0], ball[1], us[us.length - 1][0], us[us.length - 1][1]);
            stroke(c, sceneGold(), 11f);
            path.reset();
            path.moveTo(arrow[0][0], arrow[0][1]);
            for (int i = 1; i < arrow.length; i++) path.lineTo(arrow[i][0], arrow[i][1]);
            c.drawPath(path, line);
            float[] a = arrow[arrow.length - 2], b = arrow[arrow.length - 1];
            double ang = Math.atan2(b[1] - a[1], b[0] - a[0]);
            path.reset();
            path.moveTo(b[0], b[1]);
            path.lineTo((float) (b[0] - 30 * Math.cos(ang - 0.5)), (float) (b[1] - 30 * Math.sin(ang - 0.5)));
            path.lineTo((float) (b[0] - 30 * Math.cos(ang + 0.5)), (float) (b[1] - 30 * Math.sin(ang + 0.5)));
            path.close();
            fill.setColor(sceneGold());
            c.drawPath(path, fill);
        }
    }

    // ---- shapes ----

    private Paint shade() {
        fill.setColor(0x66000000);
        return fill;
    }

    private void stroke(Canvas c, int color, float width) {
        line.setColor(color);
        line.setStrokeWidth(width);
    }

    private void dashed(Canvas c, float x1, float y1, float x2, float y2) {
        int segs = 12;
        for (int i = 0; i < segs; i += 2) {
            float a = i / (float) segs, b = (i + 1) / (float) segs;
            c.drawLine(x1 + (x2 - x1) * a, y1 + (y2 - y1) * a, x1 + (x2 - x1) * b, y1 + (y2 - y1) * b, line);
        }
    }

    private void shadowed(Canvas c, float x, float y, float r, int color) {
        fill.setColor(0x66000000);
        c.drawCircle(x + 3, y + 4, r, fill);
        fill.setColor(color);
        c.drawCircle(x, y, r, fill);
        stroke(c, 0xFF120A22, 3f);
        c.drawCircle(x, y, r, line);
    }

    /** A player as a head over a rounded body, in one flat team colour. */
    private void person(Canvas c, float x, float y, int color) {
        fill.setColor(0x66000000);
        rect.set(x - 13 + 3, y - 4 + 4, x + 13 + 3, y + 24 + 4);
        c.drawRoundRect(rect, 10, 10, fill);
        fill.setColor(color);
        rect.set(x - 13, y - 4, x + 13, y + 24);
        c.drawRoundRect(rect, 10, 10, fill);
        stroke(c, 0xFF120A22, 3f);
        c.drawRoundRect(rect, 10, 10, line);
        fill.setColor(0xFFF3EDF8);
        c.drawCircle(x, y - 14, 9, fill);
        c.drawCircle(x, y - 14, 9, line);
    }

    private void cone(Canvas c, float x, float y) {
        path.reset();
        path.moveTo(x, y - 18);
        path.lineTo(x + 13, y + 10);
        path.lineTo(x - 13, y + 10);
        path.close();
        fill.setColor(sceneGold());
        c.drawPath(path, fill);
        stroke(c, 0xFF120A22, 3f);
        c.drawPath(path, line);
    }
}
