package com.pitchcraft.coach;

// R9 closure B (12 Dec 2026): presentation rebuilt on PremiumUi/PremiumShell via AnalyseStage; logic/data/honesty unchanged.

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The analysis desk: the chalkboard pitch diagram that lives INSIDE a match story.
 *
 * This is the one place the chalkboard exists. It is a coaching instrument, not the app's skin:
 * the story around it is editorial (full-bleed photo, serif headlines, cream and gold), and
 * inside the story the board is where the analysis happens — chalk arrows for passes, chalk
 * rings for shots sized by xG, smudged chalk for heat, magnetic discs for the moments you log.
 *
 * Layers (chosen by the story, never all at once — one job per view):
 * SHOTS — every shot as a chalk ring, sized by xG, goals double-ringed.
 * PASSES — chalk arrows; a dashed shaft is an incomplete pass.
 * HEAT — a chalk wash per third, darker where the play lived.
 * MOMENTS — your logged moments as magnetic discs, on the same board as the real data.
 *
 * Gold chalk appears exactly once on the board: the decisive moment. Everything else is chalk
 * white. Solid discs are us (France in the study story); hollow discs are the opponent.
 *
 * <p>Purple direction (T3, 4 Dec 2026): the board stays GREEN — it is the tactics board in
 * green inside a purple frame, like Football Manager; the purple frame is the container the
 * study screen wraps this view in (see MatchLabScreen). The board's own colours are tokens,
 * never literals: the green comes from {@code TrequoTheme.PITCH_*} (unchanged), the chalk
 * from {@code TrequoTokens.INSTRUMENT_CHALK}, and the decisive moment — gold exactly once —
 * from {@code TrequoTheme.accent()} (soft gold once lane T1 lands the token rewrite). No
 * geometry, layer, reveal timing or tap behaviour changed.
 *
 * Coordinates are 0..1, x from our goal to theirs, y across the board. The board never invents
 * a position: hand-logged events sit at their third's centre line (see MatchDataReport), and
 * the story says so next to the board.
 */
// MERGE (Job 4, 6 Dec 2026): named StudyPitchView on the redesign branch; main added a different
// class of that name (used by 5 main files and StatsBombReportAdapterTest), so this one is renamed.
final class StudyWorkbenchPitchView extends View {
    static final int LAYER_SHOTS = 0;
    static final int LAYER_PASSES = 1;
    static final int LAYER_HEAT = 2;
    static final int LAYER_MOMENTS = 3;
    /** Arrows drawn at most; the story captions the rest ("showing 120 of 292"). */
    static final int MAX_ARROWS = 120;

    /** One plotted event or shot. */
    static final class Mark {
        String id = "";
        double x;
        double y;
        String team = "us"; // "us"/"FRA" solid, "them"/"CRO" hollow
        int minute;
        boolean goal;
        double xg;
    }

    /** One pass as a chalk arrow. */
    static final class PassArrow {
        double x0;
        double y0;
        double x1;
        double y1;
        boolean complete;
        String team = "us";
    }

    /** One logged moment as a magnetic disc. */
    static final class MomentDot {
        String id = "";
        double x;
        double y;
        int minute;
    }

    interface OnPitchTap {
        void onTap(float x, float y);
    }

    // The instrument chalk set, as tokens: the chalk white is the instrument token, the dim
    // chalk is the same white at 75% alpha, and the decisive gold is the theme accent (soft
    // gold once lane T1 lands the token rewrite) — read at draw time so a palette change
    // reaches the board without a restart.
    private static final int CHALK = TrequoTokens.INSTRUMENT_CHALK;
    private static final int CHALK_DIM = PremiumUi.ALPHA_75 | (TrequoTokens.INSTRUMENT_CHALK & PremiumUi.RGB_MASK);

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final DashPathEffect dashed = new DashPathEffect(new float[]{8, 6}, 0);

    private List<Mark> marks = new ArrayList<>();
    private List<PassArrow> arrows = new ArrayList<>();
    private List<MomentDot> moments = new ArrayList<>();
    private int[][] heat;
    private int heatMax = 1;
    private int layer = LAYER_SHOTS;
    private String decisiveId = "";
    private int highlightMinute = -1;
    private OnPitchTap tapListener;
    private final List<float[]> dust = new ArrayList<>();

    // Reveal: on open the board draws itself stroke by stroke — marks, arrows and discs
    // appear in sequence instead of arriving all at once. setBoard leaves the board fully
    // revealed; the story calls startReveal() when the board first appears.
    private int revealCount = Integer.MAX_VALUE;
    private final Handler revealHandler = new Handler(Looper.getMainLooper());
    private final Runnable revealStep = new Runnable() {
        @Override public void run() {
            int total = Math.max(marks.size(),
                    Math.max(Math.min(arrows.size(), MAX_ARROWS), moments.size()));
            if (revealCount >= total) { revealCount = Integer.MAX_VALUE; invalidate(); return; }
            revealCount += 12;
            invalidate();
            revealHandler.postDelayed(this, 70);
        }
    };

    /** Play the board drawing itself, stroke by stroke, from empty. */
    void startReveal() {
        revealHandler.removeCallbacks(revealStep);
        revealCount = 0;
        invalidate();
        revealHandler.postDelayed(revealStep, 120);
    }

    /** Show the whole board at once (re-renders, layer switches, tests). */
    void setRevealImmediate() {
        revealHandler.removeCallbacks(revealStep);
        revealCount = Integer.MAX_VALUE;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        revealHandler.removeCallbacks(revealStep);
        super.onDetachedFromWindow();
    }

    private final AccessibilityNodeProvider a11yProvider;

    StudyWorkbenchPitchView(Context context) {
        super(context);
        setContentDescription(getContext().getString(R.string.cd_tactics_board_log));
        setClickable(true);
        // Composite canvas: the tap is positional (log what you see, here),
        // so TalkBack gets virtual descendants — the nine pitch zones as
        // buttons plus the drawn layer read back part by part — instead of
        // a Button class on the whole board.
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        textPaint.setColor(CHALK);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
    }

    void setBoard(List<Mark> marks, List<PassArrow> arrows, List<MomentDot> moments,
                  int[][] heat, int heatMax, int layer, String decisiveId) {
        this.marks = marks == null ? new ArrayList<Mark>() : marks;
        this.arrows = arrows == null ? new ArrayList<PassArrow>() : arrows;
        this.moments = moments == null ? new ArrayList<MomentDot>() : moments;
        this.heat = heat;
        this.heatMax = Math.max(1, heatMax);
        this.layer = layer;
        this.decisiveId = decisiveId == null ? "" : decisiveId;
        CompositeA11y.changed(this);
        invalidate();
    }

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    /**
     * Virtual descendants: the nine pitch zones as "Log what you see"
     * buttons reporting their cell centre (the coordinates a tap there
     * reports), then the drawn layer read back in the terms the story
     * captions it with — shot rings sized by xG (goals double-ringed,
     * solid us / hollow opponent, gold the decisive moment), pass arrows
     * summarised (dashed = incomplete; up to 120 drawn, so one spoken
     * summary instead of 120 nodes), heat tallies per third exactly as
     * drawn, and your logged-moment discs. Plotted parts are read-only
     * nodes: a tap on the board logs, it does not select a mark, so they
     * must not announce as buttons. Everything spoken is already drawn or
     * captioned beside the board.
     */
    private List<CompositeA11y.Item> a11yItems() {
        List<CompositeA11y.Item> out = new ArrayList<>();
        float w = Math.max(1f, getWidth());
        float h = Math.max(1f, getHeight());
        float half = 24f * getResources().getDisplayMetrics().density;
        out.addAll(CompositeA11y.pitchZones(
                new Rect(0, 0, Math.round(w), Math.round(h)),
                "Log what you see in the",
                (x, y) -> { if (tapListener != null) tapListener.onTap(x, y); }));
        if (layer == LAYER_PASSES) {
            int shown = Math.min(arrows.size(), MAX_ARROWS);
            int incomplete = 0;
            for (int i = 0; i < shown; i++) if (!arrows.get(i).complete) incomplete++;
            out.add(CompositeA11y.Item.text(
                    "Pass layer: " + shown + " pass arrows drawn"
                            + (arrows.size() > shown ? " of " + arrows.size() : "")
                            + ", " + incomplete + " incomplete (dashed).",
                    new Rect(0, 0, Math.round(w), Math.round(h))));
        } else if (layer == LAYER_HEAT && heat != null) {
            String[] thirds = {"Defensive third", "Middle third", "Final third"};
            for (int third = 0; third < 3; third++) {
                int total = 0;
                for (int band = 0; band < 6; band++) total += heat[third][band];
                out.add(CompositeA11y.Item.text(
                        thirds[third] + " heat tally " + total,
                        new Rect(Math.round(w * third / 3f), 0,
                                Math.round(w * (third + 1) / 3f), Math.round(h))));
            }
        } else {
            int cap = 60;
            for (int i = 0; i < marks.size() && i < cap; i++) {
                Mark m = marks.get(i);
                boolean ours = "us".equals(m.team) || "FRA".equals(m.team);
                String label = (m.goal ? "Goal" : "Shot") + (ours ? " for us" : " for the opponent")
                        + ", minute " + m.minute
                        + ", xG " + String.format(java.util.Locale.ROOT, "%.2f", m.xg)
                        + ", " + CompositeA11y.zone((float) m.x, (float) m.y)
                        + (m.id.equals(decisiveId) ? ", decisive moment" : "");
                out.add(CompositeA11y.Item.text(label, CompositeA11y.around(
                        (float) m.x * w, (float) m.y * h, half)));
            }
            if (marks.size() > cap) {
                out.add(CompositeA11y.Item.text(
                        "And " + (marks.size() - cap) + " more shots drawn on the board.",
                        new Rect(0, 0, Math.round(w), Math.round(h))));
            }
        }
        int momentCap = 60;
        for (int i = 0; i < moments.size() && i < momentCap; i++) {
            MomentDot m = moments.get(i);
            String label = "Your logged moment, minute " + m.minute
                    + ", " + CompositeA11y.zone((float) m.x, (float) m.y)
                    + (m.id.equals(decisiveId) ? ", decisive moment" : "");
            out.add(CompositeA11y.Item.text(label, CompositeA11y.around(
                    (float) m.x * w, (float) m.y * h, half)));
        }
        if (moments.size() > momentCap) {
            out.add(CompositeA11y.Item.text(
                    "And " + (moments.size() - momentCap) + " more of your moments on the board.",
                    new Rect(0, 0, Math.round(w), Math.round(h))));
        }
        return out;
    }

    void setHighlightMinute(int minute) {
        this.highlightMinute = minute;
        invalidate();
    }

    void setOnPitchTap(OnPitchTap listener) {
        this.tapListener = listener;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec) : Math.round(w * 0.62f);
        setMeasuredDimension(w, Math.max(h, 120));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        dust.clear();
        Random r = new Random(20180715L);
        for (int i = 0; i < 90; i++) {
            dust.add(new float[]{r.nextFloat() * w, r.nextFloat() * h, 0.6f + r.nextFloat() * 1.4f, 0.05f + r.nextFloat() * 0.10f});
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        drawBoard(c, w, h, d);
        if (layer == LAYER_HEAT) drawHeat(c, w, h, d);
        if (layer == LAYER_PASSES) drawPasses(c, w, h, d);
        if (layer == LAYER_SHOTS || layer == LAYER_MOMENTS) drawMarks(c, w, h, d);
        // Your moments sit on the board in every layer: the comparison is always visible.
        drawMoments(c, w, h, d);
    
        AnalyseStage.canvasFrame(c, getWidth(), getHeight(), getResources().getDisplayMetrics().density);
    }

    private void drawBoard(Canvas c, float w, float h, float d) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(TrequoTheme.PITCH_C);
        c.drawRect(0, 0, w, h, fill);
        // Mowing stripes: one per third, barely there.
        fill.setColor(TrequoTheme.PITCH_B);
        fill.setAlpha(70);
        c.drawRect(w / 3f, 0, 2 * w / 3f, h, fill);
        fill.setAlpha(255);
        // Chalk dust, fixed seed so the same board always looks the same.
        fill.setColor(CHALK);
        for (float[] s : dust) {
            fill.setAlpha(Math.round(s[3] * 255));
            c.drawCircle(s[0], s[1], s[2] * d, fill);
        }
        fill.setAlpha(255);
        // Chalk lines, each drawn twice with a hair's offset: hand-drawn, never ruled.
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(CHALK);
        paint.setStrokeWidth(1.6f * d);
        paint.setStrokeCap(Paint.Cap.ROUND);
        chalkRect(c, d * 3, d * 3, w - d * 3, h - d * 3, d);
        chalkLine(c, w / 2, d * 3, w / 2, h - d * 3, d);
        float r = Math.min(w, h) * 0.16f;
        chalkCircle(c, w / 2, h / 2, r, d);
        // Penalty boxes, left and right.
        chalkRect(c, d * 3, h * 0.22f, w * 0.14f, h * 0.78f, d);
        chalkRect(c, w - w * 0.14f, h * 0.22f, w - d * 3, h * 0.78f, d);
        chalkRect(c, d * 3, h * 0.36f, w * 0.055f, h * 0.64f, d);
        chalkRect(c, w - w * 0.055f, h * 0.36f, w - d * 3, h * 0.64f, d);
        // Penalty spots.
        fill.setColor(CHALK);
        c.drawCircle(w * 0.10f, h / 2, 1.6f * d, fill);
        c.drawCircle(w * 0.90f, h / 2, 1.6f * d, fill);
    }

    /** A chalk line: the stroke, then the same stroke a hair off, fainter — a hand, not a ruler. */
    private void chalkLine(Canvas c, float x0, float y0, float x1, float y1, float d) {
        paint.setAlpha(235);
        c.drawLine(x0, y0, x1, y1, paint);
        paint.setAlpha(70);
        c.drawLine(x0 + 0.7f * d, y0 - 0.5f * d, x1 + 0.7f * d, y1 - 0.5f * d, paint);
        paint.setAlpha(255);
    }

    private void chalkRect(Canvas c, float l, float t, float r, float b, float d) {
        chalkLine(c, l, t, r, t, d);
        chalkLine(c, r, t, r, b, d);
        chalkLine(c, r, b, l, b, d);
        chalkLine(c, l, b, l, t, d);
    }

    private void chalkCircle(Canvas c, float x, float y, float r, float d) {
        paint.setAlpha(235);
        c.drawCircle(x, y, r, paint);
        paint.setAlpha(70);
        c.drawCircle(x + 0.7f * d, y - 0.5f * d, r, paint);
        paint.setAlpha(255);
    }

    private void drawHeat(Canvas c, float w, float h, float d) {
        if (heat == null) return;
        for (int third = 0; third < 3; third++) {
            int total = 0;
            for (int band = 0; band < 6; band++) total += heat[third][band];
            float strength = Math.min(1f, (float) total / Math.max(1, heatMax));
            if (strength <= 0) continue;
            // Smudged chalk: three soft washes, not a flat fill.
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(CHALK);
            fill.setAlpha(Math.round(10 + 46 * strength));
            float l = w * third / 3f, r = w * (third + 1) / 3f;
            c.drawRect(l + d * 4, d * 6, r - d * 4, h - d * 6, fill);
            fill.setAlpha(Math.round(8 + 30 * strength));
            c.drawRect(l + d * 10, d * 12, r - d * 10, h - d * 12, fill);
            fill.setAlpha(255);
            textPaint.setTextSize(PremiumUi.CAPTION_SP * d);
            textPaint.setAlpha(Math.round(140 + 90 * strength));
            String tally = String.valueOf(total);
            c.drawText(tally, (l + r) / 2 - textPaint.measureText(tally) / 2, h - d * 10, textPaint);
            textPaint.setAlpha(255);
        }
    }

    private void drawPasses(Canvas c, float w, float h, float d) {
        int n = Math.min(Math.min(arrows.size(), MAX_ARROWS), revealCount);
        for (int i = 0; i < n; i++) {
            PassArrow a = arrows.get(i);
            float x0 = (float) a.x0 * w, y0 = (float) a.y0 * h;
            float x1 = (float) a.x1 * w, y1 = (float) a.y1 * h;
            boolean solid = "us".equals(a.team) || "FRA".equals(a.team);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth((solid ? 2.2f : 1.6f) * d);
            paint.setColor(solid ? CHALK : CHALK_DIM);
            paint.setPathEffect(a.complete ? null : dashed);
            path.reset();
            path.moveTo(x0, y0);
            path.lineTo(x1, y1);
            c.drawPath(path, paint);
            paint.setPathEffect(null);
            // Arrowhead.
            double ang = Math.atan2(y1 - y0, x1 - x0), head = 7 * d;
            path.reset();
            path.moveTo(x1, y1);
            path.lineTo((float) (x1 - head * Math.cos(ang - 0.45)), (float) (y1 - head * Math.sin(ang - 0.45)));
            path.moveTo(x1, y1);
            path.lineTo((float) (x1 - head * Math.cos(ang + 0.45)), (float) (y1 - head * Math.sin(ang + 0.45)));
            c.drawPath(path, paint);
        }
    }

    private void drawMarks(Canvas c, float w, float h, float d) {
        int n = Math.min(marks.size(), revealCount);
        for (int i = 0; i < n; i++) {
            Mark m = marks.get(i);
            float x = (float) m.x * w, y = (float) m.y * h;
            boolean solid = "us".equals(m.team) || "FRA".equals(m.team);
            // Chalk ring sized by xG: a 0.56 chance draws a far bigger ring than a 0.01 one.
            float radius = (5f + (float) Math.min(0.8, Math.max(0, m.xg)) * 26f) * d;
            boolean decisive = m.id.equals(decisiveId);
            boolean highlighted = m.minute == highlightMinute && highlightMinute > 0;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth((decisive ? 3f : 2f) * d);
            paint.setColor(decisive ? TrequoTheme.accent() : CHALK);
            c.drawCircle(x, y, radius, paint);
            if (m.goal) {
                paint.setStrokeWidth(1.4f * d);
                c.drawCircle(x, y, radius + 3.5f * d, paint);
            }
            if (highlighted && !decisive) {
                // Dashed, not solid: the selected minute must never read as a goal ring.
                paint.setStrokeWidth(1.4f * d);
                paint.setColor(CHALK_DIM);
                paint.setPathEffect(dashed);
                c.drawCircle(x, y, radius + 3.5f * d, paint);
                paint.setPathEffect(null);
            }
            if (solid) {
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(decisive ? TrequoTheme.accent() : CHALK);
                c.drawCircle(x, y, 2.6f * d, fill);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.6f * d);
                paint.setColor(decisive ? TrequoTheme.accent() : CHALK);
                c.drawCircle(x, y, 2.6f * d, paint);
            }
            if (decisive) {
                textPaint.setColor(TrequoTheme.accent());
                textPaint.setTextSize(PremiumUi.LABEL_SP * d);
                textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
                String min = m.minute + "'";
                float tw = textPaint.measureText(min);
                // Clamped to the board: a decisive mark near an edge keeps its label on the board.
                float lx = x + radius + 4 * d;
                if (lx + tw > w - 4 * d) lx = x - radius - 4 * d - tw;
                if (lx < 4 * d) lx = 4 * d;
                float ly = y - radius - 2 * d;
                if (ly < 12 * d) ly = y + radius + 14 * d;
                c.drawText(min, lx, ly, textPaint);
                // Gold chalk underline: the one gold flourish on the board, under the decisive minute only.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.6f * d);
                paint.setColor(TrequoTheme.accent());
                paint.setPathEffect(null);
                c.drawLine(lx, ly + 3 * d, lx + tw, ly + 3 * d, paint);
                textPaint.setColor(CHALK);
            }
        }
    }

    private void drawMoments(Canvas c, float w, float h, float d) {
        int n = Math.min(moments.size(), revealCount);
        for (int i = 0; i < n; i++) {
            MomentDot m = moments.get(i);
            float x = (float) m.x * w, y = (float) m.y * h;
            boolean decisive = m.id.equals(decisiveId);
            // Magnetic disc: a filled disc pressed onto the board, with a rim and a pin-point centre.
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(CHALK);
            c.drawCircle(x, y, 11 * d, fill);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f * d);
            paint.setColor(decisive ? TrequoTheme.accent() : TrequoTheme.PITCH_C);
            c.drawCircle(x, y, 11 * d, paint);
            if (decisive) {
                paint.setStrokeWidth(2.6f * d);
                c.drawCircle(x, y, 14 * d, paint);
            }
            fill.setColor(TrequoTheme.PITCH_C);
            c.drawCircle(x, y, 2.4f * d, fill);
        }
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (tapListener == null || getWidth() == 0 || getHeight() == 0) return super.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_UP:
                float x = Math.max(0f, Math.min(1f, e.getX() / getWidth()));
                float y = Math.max(0f, Math.min(1f, e.getY() / getHeight()));
                tapListener.onTap(x, y);
                performClick();
                return true;
            default:
                return true;
        }
    }
}
