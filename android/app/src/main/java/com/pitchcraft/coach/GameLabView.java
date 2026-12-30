package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;
import java.util.Map;

/** Draws one Game Model phase: our shape, principle overlays, role labels and the opponent. Tap a player to select. */
final class GameLabView extends View {
    interface OnPlayerTap { void onTap(int index); }
    interface OnPlayerMove { void onMove(int index, int x, int y); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private GameLabEngine.Model model;
    private String phase = "buildUp";
    private int opponent = -1;
    private int selected = -1;
    private OnPlayerTap listener;
    private OnPlayerMove moveListener;
    private String opponentForm = "4-4-2";
    private int dragIndex = -1;
    private float dragX, dragY;
    private boolean dragMoved;

    /**
     * Geometry (2026-11-26, Instinct; implemented, not compiled or run). Game Model data lives in a normalised 100 x 64 field
     * (GameLabEngine, saved shapes). It is placed inside the shared 105:68 pitch with ONE uniform scale,
     * scale = min(pitchW / 100, pitchH / 64), and a centred offset. The pitch is 105:68 (1.544) and the field is 100:64
     * (1.5625), so the field is width-limited: it spans the full pitch width and leaves a thin band of about 1.2 percent
     * of the pitch height above and below. Nothing is stretched, and symbols stay round. Overlays, players and touch
     * (hit-test, drag, drop) use the same transform and its inverse. Saved data is unchanged. The pitch sits inside INSET
     * of the view width on every side so the goals, which stand outside the touchlines, are visible.
     */
    private static final float INSET = 0.02f;
    private float pitchL, pitchT, pitchW, pitchH;
    private float scale, originX, originY;


    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }

    /** Filled chalk triangle for a drawn arrow (spec §1.3): same colour/alpha as the line. */
    private void chalkHead(Canvas canvas, double[] head) {
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo((float) head[0], (float) head[1]);
        path.lineTo((float) head[2], (float) head[3]);
        path.lineTo((float) head[4], (float) head[5]);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(path, paint);
    }

    private void layoutPitch() {
        float pad = getWidth() * INSET;
        float[] f = TacticalPitch.fit(pad, pad, getWidth() - 2f * pad, getHeight() - 2f * pad);
        pitchL = f[0]; pitchT = f[1]; pitchW = f[2]; pitchH = f[3];
        scale = Math.min(pitchW / 100f, pitchH / 64f);
        originX = pitchL + (pitchW - 100f * scale) / 2f;
        originY = pitchT + (pitchH - 64f * scale) / 2f;
    }

    GameLabView(Context context) {
        super(context);
        setFocusable(true);
        setContentDescription(describe());
    }

    void bind(GameLabEngine.Model model, String phase, int opponent, int selected, OnPlayerTap listener) {
        this.model = model; this.phase = phase; this.opponent = opponent; this.selected = selected; this.listener = listener;
        setContentDescription(describe());
        invalidate();
    }

    void setDrag(OnPlayerMove l, String opponentForm) {
        this.moveListener = l; this.opponentForm = opponentForm;
        setContentDescription(describe());
        invalidate();
    }

    /**
     * Text alternative for the chalkboard: phase, our formation, the opponent
     * shape when shown, every principle overlay in words (the same labels the
     * canvas hand-writes), and the selected player. Positions are the one
     * thing words cannot carry here; the phase/formation/principles are what
     * the drawing teaches.
     */
    String describe() {
        boolean german = AnalysisConfidence.german();
        if (model == null) return GameLabScreenCopy.copy(german, GameLabScreenCopy.C_BOARD_NO_PHASE);
        int pi = GameLabEngine.indexOf(GameLabEngine.PHASES, phase);
        StringBuilder sb = new StringBuilder(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_BOARD_PHASE, pi >= 0 ? GameLabCopy.phaseName(phase, german) : phase));
        String formation = model.formation.get(phase);
        if (formation != null) sb.append(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_BOARD_SHAPE, formation));
        if (opponent >= 0) sb.append(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_BOARD_AGAINST, opponentForm));
        sb.append('.');
        List<GameLabEngine.Principle> list = model.principles.get(phase);
        if (list == null || list.isEmpty()) {
            sb.append(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_BOARD_NO_PRINCIPLES));
        } else {
            StringBuilder drawn = new StringBuilder();
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) drawn.append(' ');
                drawn.append(GameLabCopy.principleText(list.get(i), german));
            }
            sb.append(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_BOARD_PRINCIPLES, drawn.toString()));
        }
        if (selected >= 0) {
            sb.append(GameLabScreenCopy.fmt(german, GameLabScreenCopy.C_BOARD_PLAYER_SELECTED, selected + 1));
            Map<Integer, String> roles = model.roles.get(phase);
            String role = roles == null ? null : roles.get(selected);
            if (role != null && GameLabEngine.indexOf(GameLabEngine.ROLES, role) >= 0) {
                sb.append(", ").append(GameLabCopy.roleText(role, german));
            }
            sb.append('.');
        }
        sb.append(GameLabScreenCopy.copy(german, GameLabScreenCopy.C_BOARD_TAP));
        return sb.toString();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        // height follows the 105:68 pitch plus the same inset on every side, so the pitch is not letterboxed or stretched
        float pad = w * INSET;
        setMeasuredDimension(w, Math.round((w - 2f * pad) * TacticalPitch.WIDTH_M / TacticalPitch.LENGTH_M + 2f * pad));
    }

    /** Shared tactical tokens, independent of the accent. Every overlay also carries a text label, so colour is never the only cue. */
    private static int colorFor(String action) {
        switch (action) {
            case "press": return TrequoTheme.DEFENCE;
            case "dropBlock": return TrequoTheme.TACTICAL_SPACE;
            case "counterPress": return TrequoTheme.TACTICAL_DANGER;
            case "restDefence": return TrequoTheme.TACTICAL_CONE;
            case "longBall": case "directCounter": case "crowdBox": return TrequoTheme.PASS;
            case "zonalMark": return TrequoTheme.TACTICAL_SPACE;
            case "manMark": return TrequoTheme.DEFENCE;
            default: return TrequoTheme.TACTICAL_OPPORTUNITY;
        }
    }

    /** zone rect {x,y,w,h} or null for arrow actions; arrows {x1,y1,x2,y2}. Mirrors js/gm-studio.js GMS_VIZ. */
    private static float[] zone(String a) {
        switch (a) {
            case "press": return new float[]{42, 4, 30, 56};
            case "dropBlock": return new float[]{4, 8, 30, 48};
            case "overload": return new float[]{40, 4, 36, 20};
            case "counterPress": return new float[]{26, 14, 24, 36};
            case "restDefence": return new float[]{22, 18, 18, 28};
            case "holdPossession": return new float[]{28, 14, 30, 36};
            case "zonalMark": case "manMark": return new float[]{4, 14, 16, 36};
            default: return null;
        }
    }

    private static float[] arrow(String a) {
        switch (a) {
            case "switchPlay": return new float[]{52, 12, 52, 52};
            case "playThrough": return new float[]{14, 32, 48, 32};
            case "longBall": return new float[]{10, 32, 66, 20};
            case "directCounter": return new float[]{30, 32, 82, 32};
            case "crowdBox": return new float[]{62, 32, 88, 32};
            default: return null;
        }
    }

    private final RectF drawScratchRect2 = new RectF();
    private final RectF drawScratchRect1 = new RectF();
    private final RectF drawScratchRect0 = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (model == null) return;
        layoutPitch();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_SURROUND);
        drawScratchRect2.set(0, 0, getWidth(), getHeight());
        canvas.drawRoundRect(drawScratchRect2, 16, 16, paint);
        // Chalkboard (§4.1): flat green, no gradient, no stripes.
        TacticalPitch.drawChalkPitch(canvas, paint, pitchL, pitchT, pitchW, pitchH,
                getResources().getDisplayMetrics().density);
        float sx = scale, sy = scale;
        float ox = originX, oy = originY;
        paint.setStrokeWidth(2f);

        if (opponent >= 0) {
            // Opponent discs are players on the same board, so the 10 dp magnet floor applies to them too.
            float oppR = Math.max(2f * sx, PremiumUi.dpFloat(getContext(), ChalkDiagram.MAGNET_MIN_RADIUS_DP));
            for (float[] p : GameLabEngine.opponentPositions(opponent, model.oppShape(phase))) {
                TacticalPitch.drawPlayer(canvas, paint, ox + p[0] * sx, oy + p[1] * sy, oppR, true, null);
            }
        }

        paint.setStrokeWidth(2f); // drawPlayer changes the stroke width
        List<GameLabEngine.Principle> list = model.principles.get(phase);
        for (GameLabEngine.Principle p : list) {
            int color = colorFor(p.action);
            float[] z = zone(p.action);
            float[] ar = arrow(p.action);
            if (z != null) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor((color & PremiumUi.RGB_MASK) | (ChalkDiagram.ZONE_FILL_ALPHA << 24));
                drawScratchRect1.set(ox + z[0] * sx, oy + z[1] * sy, ox + (z[0] + z[2]) * sx, oy + (z[1] + z[3]) * sy);
                canvas.drawRoundRect(drawScratchRect1, 12, 12, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), ChalkDiagram.ZONE_OUTLINE_WIDTH_DP));
                paint.setColor(color);
                drawScratchRect0.set(ox + z[0] * sx, oy + z[1] * sy, ox + (z[0] + z[2]) * sx, oy + (z[1] + z[3]) * sy);
                canvas.drawRoundRect(drawScratchRect0, 12, 12, paint);
                // Principle label: handwriting, 14 sp, cream — never on a chalk line (it sits inside the zone).
                paint.setStyle(Paint.Style.FILL);
                paint.setTypeface(ChalkTypeface.handwriting(getContext()));
                paint.setTextSize(sp(ChalkDiagram.HANDWRITING_LABEL_SP));
                paint.setColor(EditorialUi.CREAM);
                canvas.drawText(label(p.action), ox + (z[0] + 1.5f) * sx, oy + (z[1] + 4.5f) * sy, paint);
                paint.setTypeface(android.graphics.Typeface.DEFAULT);
            } else if (ar != null) {
                // Principle arrow: a drawn route — chalk cream, 2-3 dp, alpha 200, filled triangle head (§4.2).
                float x1 = ox + ar[0] * sx, y1 = oy + ar[1] * sy, x2 = ox + ar[2] * sx, y2 = oy + ar[3] * sy;
                float sw = PremiumUi.dpFloat(getContext(), ChalkDiagram.ROUTE_WIDTH_DP);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(sw);
                paint.setColor((EditorialUi.CREAM & PremiumUi.RGB_MASK) | (ChalkDiagram.CHALK_ALPHA << 24));
                canvas.drawLine(x1, y1, x2, y2, paint);
                chalkHead(canvas, ChalkDiagram.filledArrowhead(x1, y1, x2, y2, sw, PremiumUi.dpFloat(getContext(), 6f)));
                paint.setStyle(Paint.Style.FILL);
                paint.setTypeface(ChalkTypeface.handwriting(getContext()));
                paint.setTextSize(sp(ChalkDiagram.HANDWRITING_LABEL_SP));
                paint.setColor(EditorialUi.CREAM);
                canvas.drawText(label(p.action), ox + (ar[0] + ar[2]) / 2f * sx, oy + ((ar[1] + ar[3]) / 2f - 1.5f) * sy, paint);
                paint.setTypeface(android.graphics.Typeface.DEFAULT);
                paint.setStrokeWidth(2f);
            }
        }

        int[][] pts = GameLabEngine.positions(model.formation.get(phase));
        int[][] home = pts;
        pts = model.effective(phase);
        Map<Integer, String> roles = model.roles.get(phase);
        float r = Math.max(2.3f * sx, PremiumUi.dpFloat(getContext(), ChalkDiagram.MAGNET_MIN_RADIUS_DP));
        for (int i = 0; i < pts.length; i++) {
            float cx = ox + pts[i][0] * sx, cy = oy + pts[i][1] * sy;
            if (i == dragIndex) { cx = dragX; cy = dragY; }
            if (pts[i] != home[i]) {
                // Movement trace: thin chalk 1.5 dp cream, alpha 200, filled triangle head (§4.2).
                float hx = ox + home[i][0] * sx, hy = oy + home[i][1] * sy;
                float tsw = PremiumUi.dpFloat(getContext(), ChalkDiagram.TRACE_WIDTH_DP);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(tsw);
                paint.setColor((EditorialUi.CREAM & PremiumUi.RGB_MASK) | (ChalkDiagram.CHALK_ALPHA << 24));
                canvas.drawLine(hx, hy, cx, cy, paint);
                chalkHead(canvas, ChalkDiagram.filledArrowhead(hx, hy, cx, cy, tsw, PremiumUi.dpFloat(getContext(), 6f)));
            }
            TacticalPitch.drawPlayer(canvas, paint, cx, cy, r, false, String.valueOf(i + 1));
            if (i == selected) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), ChalkDiagram.MAGNET_SELECTED_RING_WIDTH_DP));
                paint.setColor(EditorialUi.CREAM);
                canvas.drawCircle(cx, cy, r * ChalkDiagram.MAGNET_SELECTED_RING_SCALE, paint);
                paint.setStrokeWidth(2f);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(ChalkTypeface.handwriting(getContext()));
            paint.setTextSize(sp(ChalkDiagram.HANDWRITING_NOTE_SP));
            paint.setTextAlign(Paint.Align.CENTER);
            String role = roles.get(i);
            if (role != null) {
                paint.setColor(EditorialUi.CREAM);
                canvas.drawText(GameLabEngine.ROLE_TEXT[GameLabEngine.indexOf(GameLabEngine.ROLES, role)], cx, cy + r + paint.getTextSize(), paint);
            }
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }

    private static String label(String action) {
        return GameLabEngine.actionText(GameLabEngine.indexOf(GameLabEngine.ACTIONS, action),
                AnalysisConfidence.german());
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (model == null) return true;
        layoutPitch();
        float sx = scale, sy = scale;
        float ox = originX, oy = originY;
        int action = e.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            int[][] pts = model.effective(phase);
            int best = -1; float bestD = Float.MAX_VALUE;
            for (int i = 0; i < pts.length; i++) {
                float dx = e.getX() - (ox + pts[i][0] * sx), dy = e.getY() - (oy + pts[i][1] * sy);
                float d = dx * dx + dy * dy;
                if (d < bestD) { bestD = d; best = i; }
            }
            // Hit area is at least 48 dp across (§1.6); the drawn radius stays what it is.
            float limit = Math.max(5f * sx, PremiumUi.dpFloat(getContext(), ChalkDiagram.HIT_RADIUS_DP));
            dragIndex = (best >= 0 && bestD <= limit * limit) ? best : -1;
            dragMoved = false;
            if (dragIndex >= 0) { dragX = ox + pts[dragIndex][0] * sx; dragY = oy + pts[dragIndex][1] * sy; if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true); }
            return true;
        }
        if (dragIndex < 0) return true;
        if (action == MotionEvent.ACTION_MOVE) {
            if (Math.abs(e.getX() - dragX) + Math.abs(e.getY() - dragY) > 1.2f * sx) dragMoved = true;
            if (dragMoved && moveListener != null) { dragX = e.getX(); dragY = e.getY(); invalidate(); }
        } else if (action == MotionEvent.ACTION_UP) {
            int idx = dragIndex; dragIndex = -1;
            if (dragMoved && moveListener != null) {
                moveListener.onMove(idx, Math.round(Math.max(3, Math.min(97, (e.getX() - ox) / sx))), Math.round(Math.max(3, Math.min(61, (e.getY() - oy) / sy))));
            } else if (listener != null) { listener.onTap(idx); performClick(); }
            invalidate();
        } else if (action == MotionEvent.ACTION_CANCEL) { dragIndex = -1; invalidate(); }
        return true;
    }

    @Override
    public boolean performClick() { return super.performClick(); }
}
