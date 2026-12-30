package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.List;

/**
 * One coherent teaching frame: the pitch problem, the movement, the decision point and the annotated outcome are
 * drawn together so the learner can see the relationship before being asked to choose. No player data, match event
 * or coaching claim is invented here: every position and label is supplied by the caller.
 *
 * Colours are TrequoTheme tokens only. Tactical colours keep their fixed meanings (home lime, opponent pink,
 * ball white, pass cyan, run lime), unaffected by accent selection.
 *
 * New file in the visual workstream; not wired into a product screen yet.
 */
public final class SceneTeachingCanvas extends View {
    /** Normalised 0..1 pitch coordinates. The caller derives them from its own authored scene data. */
    public static final class Marker {
        public final float x;
        public final float y;
        public final int teamColor;
        public final String label;

        public Marker(float x, float y, int teamColor, String label) {
            this.x = x;
            this.y = y;
            this.teamColor = teamColor;
            this.label = label;
        }
    }

    /** A movement or pass: two endpoints, a tactical meaning token and whether it is a pass or a run. */
    public static final class Path {
        public final float x1, y1, x2, y2;
        public final int color;
        public final boolean pass;

        public Path(float x1, float y1, float x2, float y2, int color, boolean pass) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.color = color;
            this.pass = pass;
        }
    }

    private final List<Marker> markers;
    private final List<Path> paths;
    private final float ballX, ballY;
    private final float decisionX, decisionY;
    private final String problem;
    private final String decision;
    private final String outcome;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.DashPathEffect decisionDash;

    /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
    public SceneTeachingCanvas(Context c) { this(c, java.util.Collections.emptyList(), java.util.Collections.emptyList(), 0f, 0f, 0f, 0f, "", "", ""); }

    public SceneTeachingCanvas(Context c, List<Marker> markers, List<Path> paths,
                               float ballX, float ballY, float decisionX, float decisionY,
                               String problem, String decision, String outcome) {
        super(c);
        decisionDash = new android.graphics.DashPathEffect(
                new float[]{PremiumUi.dpFloat(c, 5), PremiumUi.dpFloat(c, 4)}, 0);
        this.markers = markers;
        this.paths = paths;
        this.ballX = ballX;
        this.ballY = ballY;
        this.decisionX = decisionX;
        this.decisionY = decisionY;
        this.problem = problem == null ? "" : problem;
        this.decision = decision == null ? "" : decision;
        this.outcome = outcome == null ? "" : outcome;
        setContentDescription(problem + " " + decision + " " + outcome);
    }


    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        // Editorial frame with a fixed caption band, so three lines of annotation never crop the pitch.
        setMeasuredDimension(width, Math.round(width * 0.68f) + Math.round(PremiumUi.dpFloat(getContext(), 104)));
    }

    private final RectF drawScratch_pitch = new RectF();
    private final RectF drawScratch_grass = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float band = PremiumUi.dpFloat(getContext(), 104);
        float top = PremiumUi.dpFloat(getContext(), 8);
        RectF pitch = drawScratch_pitch; pitch.set(PremiumUi.dpFloat(getContext(), 8), top, w - PremiumUi.dpFloat(getContext(), 8), h - band);
        if (pitch.width() <= 0 || pitch.height() <= 0) return;

        // Deep pitch surface, no gradient: stripes only where they help read distance.
        p.setStyle(Paint.Style.FILL);
        p.setColor(TrequoTheme.PITCH_SURROUND);
        cv.drawRect(pitch, p);
        RectF grass = drawScratch_grass; grass.set(pitch.left + PremiumUi.dpFloat(getContext(), 6), pitch.top + PremiumUi.dpFloat(getContext(), 6), pitch.right - PremiumUi.dpFloat(getContext(), 6), pitch.bottom - PremiumUi.dpFloat(getContext(), 6));
        p.setColor(TrequoTheme.PITCH_C);
        cv.drawRect(grass, p);
        p.setColor(TrequoTheme.PITCH_STRIPE);
        for (int i = 0; i < 6; i += 2) {
            float x0 = grass.left + grass.width() * i / 6f;
            cv.drawRect(x0, grass.top, x0 + grass.width() / 6f, grass.bottom, p);
        }

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, PremiumUi.dpFloat(getContext(), 1)));
        p.setColor(TrequoTheme.PITCH_LINE);
        cv.drawRect(grass, p);
        cv.drawLine(grass.centerX(), grass.top, grass.centerX(), grass.bottom, p);
        cv.drawCircle(grass.centerX(), grass.centerY(), Math.min(grass.height() * 0.16f, PremiumUi.dpFloat(getContext(), 34)), p);
        float boxW = grass.width() * 0.16f, boxH = grass.height() * 0.56f;
        cv.drawRect(grass.left, grass.centerY() - boxH / 2, grass.left + boxW, grass.centerY() + boxH / 2, p);
        cv.drawRect(grass.right - boxW, grass.centerY() - boxH / 2, grass.right, grass.centerY() + boxH / 2, p);

        // Movement first, so markers sit on top of their own paths.
        if (paths != null) for (Path path : paths) {
            if (path == null) continue;
            p.setStyle(Paint.Style.STROKE);
            p.setColor(path.color);
            p.setStrokeWidth(Math.max(2f, PremiumUi.dpFloat(getContext(), 2.5f)));
            float x1 = grass.left + path.x1 * grass.width(), y1 = grass.top + path.y1 * grass.height();
            float x2 = grass.left + path.x2 * grass.width(), y2 = grass.top + path.y2 * grass.height();
            cv.drawLine(x1, y1, x2, y2, p);
            float a = (float) Math.atan2(y2 - y1, x2 - x1);
            float len = PremiumUi.dpFloat(getContext(), 12);
            float wing = 0.42f;
            cv.drawLine(x2, y2, x2 - len * (float) Math.cos(a - wing), y2 - len * (float) Math.sin(a - wing), p);
            cv.drawLine(x2, y2, x2 - len * (float) Math.cos(a + wing), y2 - len * (float) Math.sin(a + wing), p);
            if (!path.pass) {
                p.setPathEffect(decisionDash);
                cv.drawLine(x1, y1, x2, y2, p);
                p.setPathEffect(null);
            }
        }

        if (markers != null) for (Marker m : markers) {
            if (m == null) continue;
            float x = grass.left + m.x * grass.width(), y = grass.top + m.y * grass.height();
            float r = PremiumUi.dpFloat(getContext(), 11);
            p.setStyle(Paint.Style.FILL);
            p.setColor(TrequoTheme.SURFACE_DEEP);
            cv.drawCircle(x, y, r + PremiumUi.dpFloat(getContext(), 2), p);
            p.setColor(m.teamColor);
            cv.drawCircle(x, y, r, p);
            if (m.label != null && !m.label.isEmpty()) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(TrequoTheme.onAccent());
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(sp(TrequoTheme.TEXT_CAPTION) - PremiumUi.dpFloat(getContext(), 1));
                p.setTypeface(Typeface.DEFAULT_BOLD);
                cv.drawText(m.label, x, y + p.getTextSize() * 0.36f, p);
            }
        }

        float bx = grass.left + ballX * grass.width(), by = grass.top + ballY * grass.height();
        p.setStyle(Paint.Style.FILL);
        p.setColor(TrequoTheme.BALL);
        cv.drawCircle(bx, by, PremiumUi.dpFloat(getContext(), 6), p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(TrequoTheme.BG);
        cv.drawCircle(bx, by, PremiumUi.dpFloat(getContext(), 6), p);

        // Decision marker: a ring, not an accent colour, so its meaning does not depend on the palette.
        float dx = grass.left + decisionX * grass.width(), dy = grass.top + decisionY * grass.height();
        p.setStyle(Paint.Style.STROKE);
        p.setColor(TrequoTheme.TEXT);
        p.setStrokeWidth(Math.max(2f, PremiumUi.dpFloat(getContext(), 2)));
        cv.drawCircle(dx, dy, PremiumUi.dpFloat(getContext(), 18), p);
        p.setColor(TrequoTheme.accent());
        p.setStrokeWidth(Math.max(1f, PremiumUi.dpFloat(getContext(), 1)));
        cv.drawCircle(dx, dy, PremiumUi.dpFloat(getContext(), 24), p);

        // Caption band: problem, decision question, outcome. One line each, ellipsised, never overlapping.
        p.setStyle(Paint.Style.FILL);
        p.setColor(TrequoTheme.SURFACE_DEEP);
        cv.drawRect(0, h - band, w, h, p);
        p.setColor(TrequoTheme.BORDER);
        // Bottom coordinate must be the rule's bottom, not its thickness: an inverted rect would cover the pitch.
        cv.drawRect(0, h - band, w, h - band + Math.max(1f, PremiumUi.dpFloat(getContext(), 1)), p);

        float ty = h - band + PremiumUi.dpFloat(getContext(), 18);
        p.setTypeface(TrequoType.body(getContext()));
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(sp(TrequoTheme.TEXT_CAPTION));
        p.setColor(TrequoTheme.TEXT_MUTED);
        cv.drawText(oneLine(problem, w - PremiumUi.dpFloat(getContext(), 32)), PremiumUi.dpFloat(getContext(), 16), ty, p);
        ty += sp(TrequoTheme.TEXT_BODY) + PremiumUi.dpFloat(getContext(), 6);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(sp(TrequoTheme.TEXT_BODY));
        p.setColor(TrequoTheme.TEXT);
        cv.drawText(oneLine(decision, w - PremiumUi.dpFloat(getContext(), 32)), PremiumUi.dpFloat(getContext(), 16), ty, p);
        ty += sp(TrequoTheme.TEXT_BODY) + PremiumUi.dpFloat(getContext(), 6);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(sp(TrequoTheme.TEXT_CAPTION));
        p.setColor(TrequoTheme.accent());
        cv.drawText(oneLine(outcome, w - PremiumUi.dpFloat(getContext(), 32)), PremiumUi.dpFloat(getContext(), 16), ty, p);
    }

    /** Keep long captions on one line with an ellipsis; the full text stays in the content description. */
    private String oneLine(String text, float maxWidth) {
        if (text == null) return "";
        if (p.measureText(text) <= maxWidth) return text;
        String ellipsis = "\u2026";
        int end = text.length();
        while (end > 0 && p.measureText(text.substring(0, end) + ellipsis) > maxWidth) end--;
        return text.substring(0, end).trim() + ellipsis;
    }
}
