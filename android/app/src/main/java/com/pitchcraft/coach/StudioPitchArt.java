package com.pitchcraft.coach;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * R6 part B presentation art for the studios (12 Dec 2026): the pitch is the
 * screen. One canvas draws (a) a set-piece delivery — origin, flight arc,
 * target-zone glow, schematic attackers/defenders; (b) an expected opposition
 * shape parsed live from the coach's own "4-4-2" words with threat overlays
 * for the expectations he ticked; (c) an audit pitch whose zones carry the
 * verdict colours. All schematic: captions beside the mount say so, and no
 * dot here is tracking data. Shared chrome (masthead, numerals, dots, mount)
 * stays in {@link PremiumUi} — this class only adds what PremiumUi lacks:
 * pitch canvases, the workflow rail and prose drawers.
 *
 * Motion is intent only: the delivery arc draws itself once (tactical
 * duration) and plates settle via EditorialUi; both honour reduce-motion.
 */
final class StudioPitchArt {
    private StudioPitchArt() {
    }

    // ---- Pure helpers (unit-tested) ----

    /** "4-4-2 low block" -> {4,4,2}; unparseable or >11 outfielders -> empty (draw nothing, invent nothing). */
    static int[] parseShape(String shape) {
        if (shape == null) return new int[0];
        String head = shape.trim().split("\\s+")[0];
        String[] parts = head.split("[-–/]");
        if (parts.length < 2 || parts.length > 5) return new int[0];
        int[] lines = new int[parts.length];
        int total = 0;
        for (int i = 0; i < parts.length; i++) {
            try {
                lines[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException e) {
                return new int[0];
            }
            if (lines[i] < 1 || lines[i] > 6) return new int[0];
            total += lines[i];
        }
        return total >= 5 && total <= 10 ? lines : new int[0];
    }

    /** Delivery origin in attacking-half coords (x 0..1 left..right, y 0..1 goal..halfway). */
    static float[] originFor(String routine) {
        if (SetPieceStudio.ROUTINE_FREE_KICK.equals(routine)) return new float[]{0.30f, 0.62f};
        if (SetPieceStudio.ROUTINE_PENALTY.equals(routine)) return new float[]{0.50f, 0.30f};
        if (SetPieceStudio.ROUTINE_THROW_IN.equals(routine)) return new float[]{0.02f, 0.55f};
        return new float[]{0.03f, 0.04f}; // corner flag
    }

    /** Target zone from the coach's words; unknown words land on the penalty spot, never a fake precision. */
    static float[] zoneFor(String targetZone) {
        String z = targetZone == null ? "" : targetZone.toLowerCase(Locale.ROOT);
        if (z.contains("near") || z.contains("front")) return new float[]{0.38f, 0.16f};
        if (z.contains("far") || z.contains("back")) return new float[]{0.66f, 0.18f};
        // "six-yard box" contains "d " through "yard", so the six-yard test must run first.
        if (z.contains("six")) return new float[]{0.50f, 0.12f};
        if (z.contains("edge") || z.contains("d ") || z.contains("second")) return new float[]{0.50f, 0.52f};
        return new float[]{0.50f, 0.30f};
    }

    /** Audit zone index for an expectation label; -1 = no zone (label unknown). */
    static int zoneForExpectation(String label) {
        if (label == null) return -1;
        if (label.equals(OppositionWorkflow.expectationLabel(OppositionWorkflow.EXP_PRESSURE_HIGH))) return 0;
        if (label.equals(OppositionWorkflow.expectationLabel(OppositionWorkflow.EXP_LOW_BLOCK))) return 1;
        if (label.equals(OppositionWorkflow.expectationLabel(OppositionWorkflow.EXP_COUNTER_THREAT))) return 2;
        if (label.equals(OppositionWorkflow.expectationLabel(OppositionWorkflow.EXP_SET_PIECE_THREAT))) return 3;
        if (label.equals(OppositionWorkflow.expectationLabel(OppositionWorkflow.EXP_POSSESSION_DOMINANT))) return 4;
        return -1;
    }

    static GradientDrawable plate(Context c, int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1) / 2), stroke);
        return g;
    }

    /** Workflow rail: numbered nodes on a gold line — SCOUT → PLAN → AUDIT as a graphic, not a caption. */
    static LinearLayout rail(Context c, String[] labels, int active) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(c, 4), 0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        for (int i = 0; i < labels.length; i++) {
            if (i > 0) {
                View line = new View(c);
                line.setBackgroundColor(i <= active ? PremiumUi.GOLD : PremiumUi.HAIRLINE);
                row.addView(line, new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 2), 1f));
            }
            LinearLayout node = new LinearLayout(c);
            node.setOrientation(LinearLayout.VERTICAL);
            node.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView num = TrequoUi.text(c, "0" + (i + 1), PremiumUi.TITLE_SP,
                    i <= active ? PremiumUi.GOLD : TrequoTheme.TEXT_MUTED, true);
            num.setTypeface(EditorialUi.display(c));
            num.setGravity(Gravity.CENTER);
            TextView lab = PremiumUi.kicker(c, labels[i]);
            lab.setTextColor(i == active ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED);
            lab.setGravity(Gravity.CENTER);
            node.addView(num);
            node.addView(lab);
            row.addView(node, new LinearLayout.LayoutParams(-2, -2));
        }
        row.setContentDescription(labels[Math.max(0, Math.min(active, labels.length - 1))]
                + ", step " + (active + 1) + " of " + labels.length);
        return row;
    }

    /**
     * Prose drawer: one tracked label + chevron, body behind a tap. Explanation
     * never sits above the fold; the label alone must earn the tap.
     */
    static LinearLayout drawer(Context c, String label, View body) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_SMALL_DP, PremiumUi.HAIRLINE));
        box.setPadding(PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 6), PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 6));
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        TextView lab = PremiumUi.kicker(c, label);
        head.addView(lab, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView chev = TrequoUi.text(c, "＋", PremiumUi.TITLE_SP, PremiumUi.GOLD, true);
        head.addView(chev);
        body.setVisibility(View.GONE);
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        head.setContentDescription(label + ". Expand");
        head.setOnClickListener(v -> {
            boolean open = body.getVisibility() != View.VISIBLE;
            body.setVisibility(open ? View.VISIBLE : View.GONE);
            chev.setText(chev.getContext().getString(open ? R.string.lint_b_collapse_minus_fullwidth
                    : R.string.lint_b_expand_plus_fullwidth));
            head.setContentDescription(label + (open ? ". Collapse" : ". Expand"));
            if (open && !TrequoTheme.reduceMotion(c)) {
                body.setAlpha(0f);
                body.animate().alpha(1f).setDuration(TrequoTheme.MOTION_SMALL_MS).start();
            }
        });
        box.addView(head);
        box.addView(body);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(c, 10);
        box.setLayoutParams(lp);
        return box;
    }

    static TextView prose(Context c, String s) {
        TextView t = TrequoUi.text(c, s, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        t.setLineSpacing(0, 1.25f);
        t.setPadding(0, PremiumUi.dp(c, 4), 0, PremiumUi.dp(c, 12));
        return t;
    }

    /** The pitch canvas. Mode decides what is drawn; setters invalidate. */
    static final class PitchView extends View {
        static final int SET_PIECE = 0;
        static final int SHAPE = 1;
        static final int AUDIT = 2;

        private final int mode;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String routine = SetPieceStudio.ROUTINE_CORNER;
        private String targetZone = "";
        private int[] shapeLines = new int[0];
        private final boolean[] threats = new boolean[5];
        private final int[] zoneVerdicts = {-1, -1, -1, -1, -1}; // 0 confirmed 1 contradicted 2 no evidence
        private float drawProgress = 1f;
        private ValueAnimator animator;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        PitchView(Context c) { this(c, 0); }

        PitchView(Context c, int mode) {
            super(c);
            this.mode = mode;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            refreshDescription();
        }

        /** TalkBack alternative for the studio pitch, updated by every
            setter that changes what is drawn. Schematic only \u2014 the
            description says so, matching the captions beside the mount. */
        private void refreshDescription() {
            StringBuilder sb = new StringBuilder("Schematic pitch diagram");
            if (mode == SET_PIECE) {
                sb.append(": set-piece delivery");
                if (routine != null && !routine.isEmpty()) sb.append(", ").append(routine);
                if (!targetZone.isEmpty()) sb.append(", target zone ").append(targetZone);
                sb.append(". Attackers attack the glowing target zone.");
            } else if (mode == SHAPE) {
                sb.append(": expected opposition shape");
                if (shapeLines.length > 0) {
                    sb.append(" ");
                    for (int i = 0; i < shapeLines.length; i++) {
                        if (i > 0) sb.append("-");
                        sb.append(shapeLines[i]);
                    }
                }
                int threatCount = 0;
                for (boolean t : threats) if (t) threatCount++;
                if (threatCount > 0) {
                    sb.append(", ").append(threatCount)
                            .append(threatCount == 1 ? " threat zone marked" : " threat zones marked");
                }
                sb.append(".");
            } else {
                sb.append(": audit zones");
                int confirmed = 0, contradicted = 0, noEvidence = 0;
                for (int v : zoneVerdicts) {
                    if (v == 0) confirmed++;
                    else if (v == 1) contradicted++;
                    else if (v == 2) noEvidence++;
                }
                sb.append(": ").append(confirmed).append(" confirmed, ")
                        .append(contradicted).append(" contradicted, ")
                        .append(noEvidence).append(" with no evidence yet.");
            }
            setContentDescription(sb.toString());
        }

        void setRoutine(String r, String zone) {
            routine = r;
            targetZone = zone == null ? "" : zone;
            refreshDescription();
            invalidate();
        }

        void setShape(String shape) {
            shapeLines = parseShape(shape);
            refreshDescription();
            invalidate();
        }

        void setThreat(int zone, boolean on) {
            if (zone >= 0 && zone < threats.length) threats[zone] = on;
            refreshDescription();
            invalidate();
        }

        void setZoneVerdict(int zone, int verdict) {
            if (zone >= 0 && zone < zoneVerdicts.length) zoneVerdicts[zone] = verdict;
            refreshDescription();
            invalidate();
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            float ratio = mode == SET_PIECE ? 0.86f : 1.18f; // pitch dominates the first viewport
            setMeasuredDimension(w, Math.round(w * ratio));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (mode == SET_PIECE && !TrequoTheme.reduceMotion(getContext())) {
                drawProgress = 0f;
                animator = ValueAnimator.ofFloat(0f, 1f);
                animator.setDuration(TrequoTheme.MOTION_TACTICAL_MS);
                animator.setInterpolator(new DecelerateInterpolator());
                animator.addUpdateListener(a -> {
                    drawProgress = (Float) a.getAnimatedValue();
                    invalidate();
                });
                animator.start();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            // Striped pitch, broadcast green.
            int stripes = 8;
            for (int i = 0; i < stripes; i++) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(i % 2 == 0 ? TrequoTheme.PITCH_A : TrequoTheme.PITCH_B);
                cv.drawRect(0, h * i / stripes, w, h * (i + 1) / stripes, p);
            }
            float m = w * 0.045f; // touchline margin
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.5f, w * 0.004f));
            p.setColor(TrequoTheme.PITCH_LINE);
            cv.drawRect(m, m, w - m, h - m, p);
            if (mode == SET_PIECE) drawSetPiece(cv, w, h, m);
            else drawFullPitch(cv, w, h, m);
        }

        private void boxLines(Canvas cv, float w, float m, float top, float dir) {
            float bw = w * 0.62f, bh = w * 0.30f;
            cv.drawRect((w - bw) / 2, dir > 0 ? top : top - bh, (w + bw) / 2, dir > 0 ? top + bh : top, p);
            float sw = w * 0.30f, sh = w * 0.13f;
            cv.drawRect((w - sw) / 2, dir > 0 ? top : top - sh, (w + sw) / 2, dir > 0 ? top + sh : top, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(TrequoTheme.PITCH_SPOT);
            cv.drawCircle(w / 2, top + dir * w * 0.20f, w * 0.008f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(TrequoTheme.PITCH_LINE);
            RectF arc = new RectF(w / 2 - w * 0.16f, top + dir * w * 0.20f - w * 0.16f,
                    w / 2 + w * 0.16f, top + dir * w * 0.20f + w * 0.16f);
            cv.drawArc(arc, dir > 0 ? 25 : 205, 130, false, p);
            // Goal mouth.
            p.setStrokeWidth(Math.max(2f, w * 0.008f));
            p.setColor(TrequoTheme.PITCH_GOAL);
            cv.drawLine(w / 2 - w * 0.09f, top, w / 2 + w * 0.09f, top, p);
            p.setStrokeWidth(Math.max(1.5f, w * 0.004f));
            p.setColor(TrequoTheme.PITCH_LINE);
        }

        private void drawSetPiece(Canvas cv, float w, float h, float m) {
            boxLines(cv, w, m, m, 1);
            // Halfway hint at the foot of the frame.
            cv.drawLine(m, h - m, w - m, h - m, p);
            float[] o = originFor(routine);
            float[] z = zoneFor(targetZone);
            float ox = m + o[0] * (w - 2 * m), oy = m + o[1] * (h - 2 * m);
            float zx = m + z[0] * (w - 2 * m), zy = m + z[1] * (h - 2 * m);
            // Target-zone glow: concentric gold rings, the threat made visible.
            for (int i = 3; i >= 1; i--) {
                p.setStyle(Paint.Style.FILL);
                p.setColor((0x22 << 24) | (PremiumUi.GOLD & 0xFFFFFF));
                cv.drawCircle(zx, zy, w * 0.045f * i, p);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setColor(PremiumUi.GOLD);
            p.setStrokeWidth(Math.max(1.5f, w * 0.004f));
            cv.drawCircle(zx, zy, w * 0.045f, p);
            // Schematic bodies: gold attackers attacking the zone, cream defenders holding it.
            float[][] atk = {{0.44f, 0.34f}, {0.56f, 0.36f}, {0.50f, 0.44f}, {0.36f, 0.26f}};
            float[][] def = {{0.47f, 0.22f}, {0.55f, 0.24f}, {0.50f, 0.16f}, {0.62f, 0.30f}, {0.50f, 0.06f}};
            for (float[] a : atk) dot(cv, m + a[0] * (w - 2 * m), m + a[1] * (h - 2 * m), w, PremiumUi.GOLD, true);
            for (float[] d : def) dot(cv, m + d[0] * (w - 2 * m), m + d[1] * (h - 2 * m), w, TrequoTheme.TEXT, false);
            // Delivery flight: dashed gold arc, drawn on once.
            Path flight = new Path();
            flight.moveTo(ox, oy);
            float cx = (ox + zx) / 2, cy = Math.min(oy, zy) - h * 0.16f;
            flight.quadTo(cx, cy, zx, zy);
            android.graphics.PathMeasure pm = new android.graphics.PathMeasure(flight, false);
            Path shown = new Path();
            pm.getSegment(0, pm.getLength() * drawProgress, shown, true);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(PremiumUi.GOLD);
            p.setStrokeWidth(Math.max(2.5f, w * 0.007f));
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{w * 0.02f, w * 0.014f}, 0));
            cv.drawPath(shown, p);
            p.setPathEffect(null);
            // Ball at origin + arrowhead at the zone when the flight lands.
            p.setStyle(Paint.Style.FILL);
            p.setColor(TrequoTheme.TEXT);
            cv.drawCircle(ox, oy, w * 0.014f, p);
            p.setColor(PremiumUi.GOLD);
            cv.drawCircle(ox, oy, w * 0.02f, strokePaint(w));
            if (drawProgress > 0.92f) {
                Path head = new Path();
                head.moveTo(zx, zy);
                head.lineTo(zx - w * 0.03f, zy - w * 0.012f);
                head.lineTo(zx - w * 0.012f, zy + w * 0.028f);
                head.close();
                p.setStyle(Paint.Style.FILL);
                cv.drawPath(head, p);
            }
        }

        private Paint strokePaint(float w) {
            Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
            s.setStyle(Paint.Style.STROKE);
            s.setColor(PremiumUi.GOLD);
            s.setStrokeWidth(Math.max(1.5f, w * 0.004f));
            return s;
        }

        private void dot(Canvas cv, float x, float y, float w, int color, boolean filled) {
            p.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
            p.setColor(color);
            p.setStrokeWidth(Math.max(1.5f, w * 0.005f));
            cv.drawCircle(x, y, w * 0.016f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(PremiumUi.SHADOW_40);
            p.setStrokeWidth(1f);
            cv.drawCircle(x, y, w * 0.016f, p);
        }

        private void drawFullPitch(Canvas cv, float w, float h, float m) {
            boxLines(cv, w, m, m, 1);
            boxLines(cv, w, m, h - m, -1);
            cv.drawLine(m, h / 2, w - m, h / 2, p);
            cv.drawCircle(w / 2, h / 2, w * 0.15f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(TrequoTheme.PITCH_SPOT);
            cv.drawCircle(w / 2, h / 2, w * 0.008f, p);

            if (mode == SHAPE) {
                if (threats[0]) band(cv, w, h, m, 0.04f, 0.30f, PremiumUi.GOLD);       // press height
                if (threats[1]) band(cv, w, h, m, 0.72f, 0.96f, TrequoTheme.TEXT);     // low block
                if (threats[3]) glowBox(cv, w, h, m, PremiumUi.GOLD);                  // set-piece threat
                if (threats[4]) centreArc(cv, w, h, PremiumUi.GOLD, 0.65f);            // possession
                if (threats[2]) counterArrow(cv, w, h, m, PremiumUi.GOLD);             // counter
                drawShapeDots(cv, w, h, m);
            } else { // AUDIT: zones coloured by verdict, nothing coloured without a verdict
                int[] cols = new int[5];
                for (int i = 0; i < 5; i++) {
                    cols[i] = zoneVerdicts[i] == 0 ? TrequoTheme.SUCCESS
                            : zoneVerdicts[i] == 1 ? TrequoTheme.ERROR_TEXT
                            : zoneVerdicts[i] == 2 ? TrequoTheme.TEXT_MUTED : 0;
                }
                if (cols[0] != 0) band(cv, w, h, m, 0.04f, 0.30f, cols[0]);
                if (cols[1] != 0) band(cv, w, h, m, 0.72f, 0.96f, cols[1]);
                if (cols[3] != 0) glowBox(cv, w, h, m, cols[3]);
                if (cols[4] != 0) centreArc(cv, w, h, cols[4], 0.65f);
                if (cols[2] != 0) counterArrow(cv, w, h, m, cols[2]);
            }
        }

        private void band(Canvas cv, float w, float h, float m, float y0, float y1, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor((0x2E << 24) | (color & 0xFFFFFF));
            cv.drawRect(m, m + y0 * (h - 2 * m), w - m, m + y1 * (h - 2 * m), p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(color);
            p.setStrokeWidth(Math.max(1.5f, w * 0.004f));
            float edge = (y0 < 0.5f ? y1 : y0);
            cv.drawLine(m, m + edge * (h - 2 * m), w - m, m + edge * (h - 2 * m), p);
        }

        private void glowBox(Canvas cv, float w, float h, float m, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor((0x30 << 24) | (color & 0xFFFFFF));
            cv.drawRect(w * 0.19f, m, w * 0.81f, m + w * 0.30f, p);
        }

        private void centreArc(Canvas cv, float w, float h, int color, float share) {
            p.setStyle(Paint.Style.STROKE);
            p.setColor(color);
            p.setStrokeWidth(Math.max(3f, w * 0.012f));
            RectF r = new RectF(w / 2 - w * 0.15f, h / 2 - w * 0.15f, w / 2 + w * 0.15f, h / 2 + w * 0.15f);
            cv.drawArc(r, -90, 360f * PremiumUi.clampShare(share), false, p);
        }

        private void counterArrow(Canvas cv, float w, float h, float m, int color) {
            p.setStyle(Paint.Style.STROKE);
            p.setColor(color);
            p.setStrokeWidth(Math.max(2.5f, w * 0.007f));
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{w * 0.02f, w * 0.014f}, 0));
            Path a = new Path();
            a.moveTo(w * 0.62f, h * 0.78f);
            a.quadTo(w * 0.78f, h * 0.52f, w * 0.58f, h * 0.20f);
            cv.drawPath(a, p);
            p.setPathEffect(null);
            Path head = new Path();
            head.moveTo(w * 0.58f, h * 0.17f);
            head.lineTo(w * 0.53f, h * 0.23f);
            head.lineTo(w * 0.63f, h * 0.23f);
            head.close();
            p.setStyle(Paint.Style.FILL);
            cv.drawPath(head, p);
        }

        private void drawShapeDots(Canvas cv, float w, float h, float m) {
            if (shapeLines.length == 0) return;
            // Keeper + lines from own goal (foot) toward halfway.
            dot(cv, w / 2, h - m - w * 0.05f, w, PremiumUi.GOLD, true);
            int n = shapeLines.length;
            for (int i = 0; i < n; i++) {
                float y = h - m - (h * 0.42f) * (i + 1) / (n + 0.4f);
                int count = shapeLines[i];
                for (int j = 0; j < count; j++) {
                    float x = m + (w - 2 * m) * (j + 1) / (count + 1f);
                    dot(cv, x, y, w, TrequoTheme.TEXT, true);
                }
                // Line of the unit: hairline through the dots.
                p.setStyle(Paint.Style.STROKE);
                p.setColor(PremiumUi.CREAM_33);
                p.setStrokeWidth(1f);
                cv.drawLine(m + w * 0.06f, y, w - m - w * 0.06f, y, p);
            }
        }
    }

    /** Threat glyphs for the five expectations, in EXPECTATIONS order. */
    static final String[] THREAT_GLYPHS = {"⇡", "▬", "↗", "◎", "◐"};

    static List<String> labels(String... s) {
        List<String> out = new ArrayList<>();
        for (String v : s) out.add(v);
        return out;
    }
}
