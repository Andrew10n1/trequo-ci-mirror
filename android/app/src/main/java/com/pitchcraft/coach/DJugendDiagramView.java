package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Drill frame: a pitch panel with the field from the drill's setup text, drawn to scale, and its
 * size written on the sides. Where the source gives no size, the frame says so. It shows no player
 * positions, because the sources do not give any; nothing is invented.
 */
final class DJugendDiagramView extends View {
    private final float[] size;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean compact;

    DJugendDiagramView compact() {
        compact = true;
        return this;
    }

    /** Illustrative layout derived from the drill's title and description (never from sources' coordinates). */
    private float[][] attackers = new float[0][], defenders = new float[0][], cones = new float[0][];
    private float[] goal;
    private boolean linked;

    /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
    DJugendDiagramView(Context c) { this(c, "", ""); }

    DJugendDiagramView(Context c, String setup, String drillText) {
        this(c, setup);
        sketch(drillText == null ? "" : drillText);
    }

    private static final java.util.regex.Pattern VS = java.util.regex.Pattern.compile(
            "(\\d+)\\s*(?:gegen|:)\\s*(\\d+)");

    /** Sensible, deterministic positions: "N gegen M" gives two groups, keywords give a known shape. */
    private void sketch(String text) {
        String t = text.toLowerCase(java.util.Locale.GERMAN);
        java.util.regex.Matcher m = VS.matcher(t);
        boolean goalDrill = t.contains("tor ") || t.contains("tore") || t.contains("abschluss") || t.contains("schuss")
                || t.contains("schüsse") || t.contains("flanke") || t.contains("konter") || t.contains("strafraum");
        if (goalDrill) goal = new float[]{0.5f, 0.06f};
        if (m.find()) {
            int n = Math.min(7, Integer.parseInt(m.group(1))), d = Math.min(7, Integer.parseInt(m.group(2)));
            attackers = ring(n, 0.5f, goalDrill ? 0.62f : 0.5f, 0.36f);
            defenders = ring(d, 0.5f, goalDrill ? 0.46f : 0.5f, 0.14f);
        } else if (t.contains("dreieck")) {
            attackers = new float[][]{{0.5f, 0.14f}, {0.16f, 0.84f}, {0.84f, 0.84f}};
            linked = true;
        } else if (t.contains("parcours") || t.contains("dribbl") || t.contains("stafette") || t.contains("slalom")) {
            cones = new float[][]{{0.22f, 0.3f}, {0.4f, 0.7f}, {0.58f, 0.3f}, {0.76f, 0.7f}};
            attackers = new float[][]{{0.07f, 0.5f}};
        } else if (goalDrill) {
            attackers = new float[][]{{0.22f, 0.7f}, {0.5f, 0.78f}, {0.78f, 0.7f}};
        } else if (t.contains("halten") || t.contains("rondo") || t.contains("viereck")) {
            attackers = ring(5, 0.5f, 0.5f, 0.38f);
            defenders = ring(1, 0.5f, 0.5f, 0.0f);
        } else {
            attackers = ring(6, 0.5f, 0.5f, 0.34f);
        }
    }

    private static float[][] ring(int n, float cx, float cy, float r) {
        float[][] out = new float[n][];
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + i * 2 * Math.PI / Math.max(1, n);
            out[i] = new float[]{cx + (float) (r * Math.cos(a)), cy + (float) (r * Math.sin(a) * 0.9f)};
        }
        return out;
    }

    DJugendDiagramView(Context c, String setup) {
        super(c);
        size = DJugendRun.fieldSize(setup);
        fill.setColor(TrequoTheme.PITCH_DARK_3);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(PremiumUi.dp(c, 2));
        line.setColor(TrequoTheme.PITCH_TEXT);
        text.setColor(TrequoTheme.PITCH_TEXT);
        text.setTextSize(PremiumUi.dp(c, 13));
        text.setTextAlign(Paint.Align.CENTER);
        setMinimumHeight(PremiumUi.dp(c, 170));
        setContentDescription(size == null ? "Spielfeld: Größe nicht in der Quelle"
                : "Spielfeld " + Math.round(size[0]) + " mal " + Math.round(size[1]) + " Meter");
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), PremiumUi.dp(getContext(), compact ? 104 : 190));
    }

    private final RectF drawScratch_panel = new RectF();
    private final Paint drawScratch_mono = new Paint(Paint.ANTI_ALIAS_FLAG);  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas cv) {
        float pad = PremiumUi.dp(getContext(), compact ? 14 : 26);
        RectF panel = drawScratch_panel; panel.set(0, 0, getWidth(), getHeight());
        fill.setStyle(Paint.Style.FILL);
        cv.drawRoundRect(panel, pad / 2, pad / 2, fill);
        if (size == null && compact) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(getWidth(), getHeight()) * 0.28f;
            drawStripes(cv, pad, pad, getWidth() - pad, getHeight() - pad);
            cv.drawRect(pad, pad, getWidth() - pad, getHeight() - pad, line);
            cv.drawCircle(cx, cy, r * 0.5f, line);
            drawCones(cv, pad, pad, getWidth() - pad, getHeight() - pad);
            drawPlayers(cv, pad, pad, getWidth() - pad, getHeight() - pad);
            drawCaption(cv, pad, null);
            return;
        }
        if (size == null) {
            cv.drawText("Feldgröße steht nicht in der Quelle", getWidth() / 2f, getHeight() / 2f, text);
            return;
        }
        float availW = getWidth() - 2 * pad, availH = getHeight() - 2 * pad;
        float scale = Math.min(availW / size[0], availH / size[1]);
        float w = size[0] * scale, h = size[1] * scale;
        float l = (getWidth() - w) / 2f, t = (getHeight() - h) / 2f;
        drawStripes(cv, l, t, l + w, t + h);
        cv.drawRect(l, t, l + w, t + h, line);
        drawCones(cv, l, t, l + w, t + h);
        drawPlayers(cv, l, t, l + w, t + h);
        float midY = t + h / 2f, midX = l + w / 2f;
        cv.drawCircle(midX, midY, Math.min(w, h) * 0.12f, line);
        if (compact) {
            Paint mono = drawScratch_mono; mono.reset(); mono.setAntiAlias(true);
            mono.setColor(TrequoTheme.PITCH_TEXT);
            mono.setAlpha(200);
            mono.setTypeface(TrequoType.mono(getContext()));
            mono.setTextSize(PremiumUi.dp(getContext(), 9));
            mono.setTextAlign(Paint.Align.RIGHT);
            cv.drawText(Math.round(size[0]) + " \u00D7 " + Math.round(size[1]) + " M", getWidth() - pad * 0.7f, getHeight() - pad * 0.35f, mono);
            drawCaption(cv, pad, mono);
            return;
        }
        cv.drawText(Math.round(size[0]) + " m", midX, t - pad * 0.25f, text);
        cv.save();
        cv.rotate(-90, l - pad * 0.45f, midY);
        cv.drawText(Math.round(size[1]) + " m", l - pad * 0.45f, midY + text.getTextSize() / 3f, text);
        cv.restore();
    }

    /** Mown-grass bands, so the pitch panel reads as grass and not as an empty box. */
    private void drawStripes(Canvas cv, float l, float t, float r, float b) {
        Paint band = new Paint();
        band.setColor(PremiumUi.WHITE_08);
        int n = 6;
        float bw = (r - l) / n;
        for (int i = 0; i < n; i += 2) cv.drawRect(l + i * bw, t, l + (i + 1) * bw, b, band);
    }

    /** Four marker cones on the field corners: the grid every drill is laid out with. */
    private void drawCones(Canvas cv, float l, float t, float r, float b) {
        Paint cone = new Paint(Paint.ANTI_ALIAS_FLAG);
        cone.setColor(TrequoWorld.DJUGEND.accent);
        float rad = PremiumUi.dp(getContext(), compact ? 3 : 5);
        cv.drawCircle(l, t, rad, cone);
        cv.drawCircle(r, t, rad, cone);
        cv.drawCircle(l, b, rad, cone);
        cv.drawCircle(r, b, rad, cone);
    }

    private void drawCaption(Canvas cv, float pad, Paint mono) {
        if (attackers.length == 0 && defenders.length == 0) return;
        Paint cap = new Paint(Paint.ANTI_ALIAS_FLAG);
        cap.setColor(TrequoTheme.PITCH_TEXT);
        cap.setAlpha(170);
        cap.setTypeface(TrequoType.mono(getContext()));
        cap.setTextSize(PremiumUi.dp(getContext(), 8));
        cap.setTextAlign(Paint.Align.LEFT);
        cv.drawText("SKIZZE", pad * 0.7f, getHeight() - pad * 0.35f, cap);
    }

    /** Players and goal, drawn inside the field rectangle. Illustrative: the sources give no positions. */
    private void drawPlayers(Canvas cv, float l, float t, float r, float b) {
        float w = r - l, h = b - t;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float rad = PremiumUi.dp(getContext(), compact ? 3 : 6);
        if (goal != null) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 2));
            p.setColor(TrequoTheme.PITCH_TEXT);
            cv.drawRect(l + w * 0.38f, t - rad * 0.2f, l + w * 0.62f, t + rad * 1.4f, p);
        }
        if (linked && attackers.length == 3) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(PremiumUi.dp(getContext(), 1));
            p.setColor(TrequoTheme.PITCH_TEXT);
            p.setAlpha(120);
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{6, 6}, 0));
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(l + w * attackers[0][0], t + h * attackers[0][1]);
            path.lineTo(l + w * attackers[1][0], t + h * attackers[1][1]);
            path.lineTo(l + w * attackers[2][0], t + h * attackers[2][1]);
            path.close();
            cv.drawPath(path, p);
            p.setPathEffect(null);
        }
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
        p.setColor(TrequoWorld.DJUGEND.accent);
        for (float[] c : cones) cv.drawRect(l + w * c[0] - rad * 0.7f, t + h * c[1] - rad * 0.7f, l + w * c[0] + rad * 0.7f, t + h * c[1] + rad * 0.7f, p);
        for (float[] c : defenders) cv.drawCircle(l + w * c[0], t + h * c[1], rad, p);
        p.setColor(TrequoTheme.PITCH_TEXT);
        for (float[] c : attackers) cv.drawCircle(l + w * c[0], t + h * c[1], rad, p);
    }
}
