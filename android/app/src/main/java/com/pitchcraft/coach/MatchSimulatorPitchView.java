package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Match Simulator pitch (Lane 3, Match UI, 2026-12-03).
 *
 * <p>The pitch is the canvas: the coach's players from {@code model.effective(phase)} for the
 * current phase, the opponent shape, and the current stretch's events as dots on the path the
 * ball travelled. Colours are the simulator legend, and every dot also carries its minute in
 * the event feed, so colour is never the only cue:
 * <ul>
 *   <li>gold — our chance or goal;</li>
 *   <li>red — rest-defence exposure, a conceded chance, or a conceded goal;</li>
 *   <li>cream — a pressing trigger or a set piece.</li>
 * </ul>
 *
 * <p>Coordinates are the app's fixed pitch: {@link SimEvent} x is 0..100, y is 0..60, and we
 * attack right for the whole match. Lane 1 hands the UI events already in that fixed space
 * (the same rule as {@code StatsBombStore.fixedPoint}: an opponent point is flipped before it
 * reaches a view, never inside one). The model positions live in Game Model's 100 x 64 field
 * space, so an event y is mapped with {@link #eventFieldY(double)} (y * 64 / 60) onto the same
 * transform GameLabView uses (one uniform scale inside {@link TacticalPitch#fit}, goals
 * visible outside the touchlines). Players follow the app's tactical tokens via
 * {@link TacticalPitch#drawPlayer}; only the event dots use the simulator legend above.
 *
 * <p>Animation: {@link #showStretch(SimStretch, boolean)} reveals the stretch's events in
 * minute order, one per step, and the ball marker travels along the path between them. With
 * reduce motion on (or {@code animate == false}) the whole stretch appears at once. Pure
 * drawing — the engine owns what happened; this view only shows it.
 */
final class MatchSimulatorPitchView extends View {
    /**
     * How long one revealed event step lasts — FEAT-18 Draw the play: the sequenced
     * reveal of a stretch, one event per step, the ball travelling between them.
     * The ball travels inside the step; the frame rate below is just the redraw rate.
     */
    static final long ANIM_STEP_MS = TrequoTheme.MOTION_MOVE_DRAW_MS;
    /** Frame rate of the ball travel while animating. */
    private static final long FRAME_MS = 90;

    /** Editorial tokens for this lane: dark editorial, cream text, Antique Gold accent. */
    static final int BG = TrequoTheme.BG;
    static final int CREAM = EditorialUi.CREAM;
    static final int GOLD = EditorialUi.GOLD;
    static final int RED = TrequoTheme.ERROR;

    interface OnEventTap {
        void onEventTap(int index, SimEvent event);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF drawScratch_surround = new android.graphics.RectF();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private GameLabEngine.Model model;
    private String phase = "attack";
    private String opponentFormation = "4-4-2";
    private double opponentLineHeight = 0.5;
    private final List<SimEvent> events = new ArrayList<>();
    private int revealed = 0;
    private boolean animating = false;
    private long animStartMs = 0;
    private int selected = -1;
    private OnEventTap listener;

    private static final float INSET = 0.02f;
    private float pitchL, pitchT, pitchW, pitchH;
    private float scale, originX, originY;

    MatchSimulatorPitchView(Context context) {
        super(context);
        // Audit item 5 (10 Dec 2026): the static description below is only the
        // starting point — updateDescription() keeps it live. TalkBack can land here.
        setFocusable(true);
        updateDescription();
    }

    /** Players to draw, and the opponent shape. The model may be null (events still draw). */
    void bind(GameLabEngine.Model model, String phase, String opponentFormation, double opponentLineHeight) {
        this.model = model;
        if (phase != null && !phase.isEmpty()) this.phase = phase;
        if (opponentFormation != null && !opponentFormation.isEmpty()) this.opponentFormation = opponentFormation;
        this.opponentLineHeight = Math.max(0.0, Math.min(1.0, opponentLineHeight));
        updateDescription();
        invalidate();
    }

    void setPhase(String phase) {
        if (phase != null && !phase.isEmpty()) { this.phase = phase; updateDescription(); invalidate(); }
    }

    void setOnEventTap(OnEventTap listener) {
        this.listener = listener;
    }

    /**
     * Shows a stretch: events sorted by minute, revealed in sequence when animating.
     * A null or empty stretch clears the event layer but keeps the players.
     */
    void showStretch(SimStretch stretch, boolean animate) {
        stopAnimation();
        events.clear();
        selected = -1;
        if (stretch != null && stretch.events != null) {
            for (SimEvent e : stretch.events) if (e != null) events.add(e);
            events.sort((a, b) -> Integer.compare(a.minute, b.minute));
        }
        boolean reduceMotion = TrequoTheme.reduceMotion(getContext());
        if (!animate || reduceMotion || events.isEmpty()) {
            revealed = events.size();
            animating = false;
        } else {
            revealed = 0;
            animating = true;
            animStartMs = System.currentTimeMillis();
            handler.postDelayed(frameRunnable, FRAME_MS);
        }
        updateDescription();
        invalidate();
    }

    /** Removes the event layer (players stay). */
    void clearStretch() {
        stopAnimation();
        events.clear();
        revealed = 0;
        selected = -1;
        updateDescription();
        invalidate();
    }

    void stopAnimation() {
        animating = false;
        handler.removeCallbacks(frameRunnable);
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    /** Plain-language description for screen readers, kept live as the phase,
     *  the shape, the revealed events and the selection change (audit item 5,
     *  10 Dec 2026). During the reveal animation the count is a snapshot —
     *  it refreshes when the reveal finishes; TalkBack users re-focus to hear
     *  the latest count. Phase names are the simulator's own keys, not UI copy,
     *  so they stay untranslated. */
    private void updateDescription() {
        StringBuilder sb = new StringBuilder(getContext().getString(R.string.sim_pitch_title))
                .append(". ").append(getContext().getString(R.string.sim_pitch_phase, phase))
                .append(". ").append(getContext().getString(R.string.sim_pitch_formation, opponentFormation))
                .append(". ").append(getContext().getResources().getQuantityString(
                        R.plurals.sim_pitch_revealed, events.size(), revealed, events.size()));
        String sel = selectedDescription();
        if (!sel.isEmpty()) sb.append(". ").append(sel);
        setContentDescription(sb.toString());
    }

    /** The selected event as one TalkBack fragment, or "" when nothing is selected. */
    private String selectedDescription() {
        if (selected < 0 || selected >= events.size()) return "";
        SimEvent e = events.get(selected);
        String what = e.text != null && !e.text.isEmpty() ? e.text : e.type;
        return getContext().getString(R.string.sim_pitch_selected, what, e.minute);
    }

    private void announce(String text) {
        android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am != null && am.isEnabled()) announceForAccessibility(text);
    }

    private final Runnable frameRunnable = new Runnable() {
        @Override
        public void run() {
            if (!animating) return;
            long elapsed = System.currentTimeMillis() - animStartMs;
            int want = (int) (elapsed / ANIM_STEP_MS) + 1;
            if (want != revealed) {
                revealed = Math.min(want, events.size());
                invalidate();
            } else {
                invalidate(); // ball keeps travelling between reveals
            }
            if (revealed >= events.size() && ballArrived()) {
                animating = false;
                updateDescription();
                return;
            }
            handler.postDelayed(this, FRAME_MS);
        }
    };

    /** True once the ball has finished travelling to the last revealed event. */
    private boolean ballArrived() {
        if (revealed <= 0) return true;
        long elapsed = System.currentTimeMillis() - animStartMs;
        return elapsed >= revealed * ANIM_STEP_MS;
    }

    /** SimEvent y (0..60) onto Game Model's 100 x 64 field space. */
    static float eventFieldY(double y60) {
        return (float) (y60 * 64.0 / 60.0);
    }

    static boolean isOurs(String team) {
        if (team == null) return false;
        String t = team.trim().toLowerCase(java.util.Locale.ROOT);
        return "us".equals(t) || "for".equals(t) || "home".equals(t) || "ours".equals(t);
    }


    private void layoutPitch() {
        float pad = getWidth() * INSET;
        float[] f = TacticalPitch.fit(pad, pad, getWidth() - 2f * pad, getHeight() - 2f * pad);
        pitchL = f[0]; pitchT = f[1]; pitchW = f[2]; pitchH = f[3];
        scale = Math.min(pitchW / 100f, pitchH / 64f);
        originX = pitchL + (pitchW - 100f * scale) / 2f;
        originY = pitchT + (pitchH - 64f * scale) / 2f;
    }

    private float px(double fieldX) {
        return originX + (float) fieldX * scale;
    }

    private float py(double fieldY) {
        return originY + (float) fieldY * scale;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        float pad = w * INSET;
        setMeasuredDimension(w, Math.round((w - 2f * pad) * TacticalPitch.WIDTH_M / TacticalPitch.LENGTH_M + 2f * pad));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() <= 0 || getHeight() <= 0) return;
        layoutPitch();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(TrequoTheme.PITCH_SURROUND);
        drawScratch_surround.set(0, 0, getWidth(), getHeight());
        canvas.drawRect(drawScratch_surround, paint); // square mat, framed artwork
        TacticalPitch.drawPitch(canvas, paint, pitchL, pitchT, pitchW, pitchH);

        // Opponent shape: formation slots mirrored towards their own goal, deeper for a lower line
        // (same formula as GameLabEngine.opponentPositions: k = 0.55 + 0.45 * line height).
        double k = 0.55 + 0.45 * opponentLineHeight;
        int[][] oppBase = GameLabEngine.positions(opponentFormation);
        float oppR = 2.1f * scale;
        for (int[] p : oppBase) {
            float x = (float) (100 - p[0] * k);
            TacticalPitch.drawPlayer(canvas, paint, px(x), py(p[1]), oppR, true, null);
        }

        // Our players from the model, in the current phase.
        if (model != null) {
            int[][] pts = model.effective(phase);
            float r = 2.3f * scale;
            for (int i = 0; i < pts.length; i++) {
                TacticalPitch.drawPlayer(canvas, paint, px(pts[i][0]), py(pts[i][1]), r, false, String.valueOf(i + 1));
            }
        }

        drawEventPath(canvas);
        drawEvents(canvas);
        drawBall(canvas);
        // Legend is the frame caption in words (EN+DE), never
        // EN text painted on the canvas.
    }

    /** Thin line through the revealed events, in minute order — the path the ball travelled. */
    private void drawEventPath(Canvas canvas) {
        if (revealed < 2) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
        paint.setColor(CREAM);
        paint.setAlpha(110);
        for (int i = 1; i < revealed; i++) {
            SimEvent a = events.get(i - 1), b = events.get(i);
            canvas.drawLine(px(a.x), py(eventFieldY(a.y)), px(b.x), py(eventFieldY(b.y)), paint);
        }
        paint.setAlpha(255);
    }

    private void drawEvents(Canvas canvas) {
        for (int i = 0; i < revealed; i++) {
            SimEvent e = events.get(i);
            float x = px(e.x), y = py(eventFieldY(e.y));
            boolean ours = isOurs(e.team);
            String type = e.type == null ? "" : e.type;
            if ("goal".equals(type)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(ours ? CREAM : TrequoTheme.TEXT_MUTED);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 6), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
                paint.setColor(CREAM);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 6), paint);
            } else if ("chance".equals(type)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(ours ? CREAM : TrequoTheme.TEXT_MUTED);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 4), paint);
            } else if ("exposure".equals(type)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(TrequoTheme.TEXT_MUTED);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 5), paint);
            } else if ("trigger".equals(type)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(CREAM);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 4), paint);
            } else if ("setpiece".equals(type)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(CREAM);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 4.5f), paint);
            } else if ("card".equals(type)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2.5f));
                paint.setColor(RED);
                canvas.drawLine(x, y - PremiumUi.dpFloat(getContext(), 5), x, y + PremiumUi.dpFloat(getContext(), 5), paint);
            } else { // "sub" and anything Lane 1 adds later: a small muted dot, never invisible
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TrequoTheme.TEXT_MUTED);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 3), paint);
            }
            if (i == selected) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(CREAM);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 9), paint);
            }
        }
        paint.setAlpha(255);
    }

    /** Ball / possession marker: travels from the previous revealed event to the latest one. */
    private void drawBall(Canvas canvas) {
        if (revealed <= 0 || events.isEmpty()) return;
        float x, y;
        int last = Math.min(revealed, events.size()) - 1;
        SimEvent to = events.get(last);
        if (last == 0 || !animating) {
            x = px(to.x);
            y = py(eventFieldY(to.y));
        } else {
            SimEvent from = events.get(last - 1);
            long elapsed = System.currentTimeMillis() - animStartMs;
            float t = (elapsed - (last - 1) * ANIM_STEP_MS) / (float) ANIM_STEP_MS;
            // FEAT-18: the ball travels on the one easing curve, not linearly.
            t = SessionMotion.ease(t);
            x = px(from.x + (to.x - from.x) * t);
            y = py(eventFieldY(from.y + (to.y - from.y) * t));
        }
        TacticalPitch.drawBall(canvas, paint, x, y, 1.5f * scale);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (ev.getAction() != MotionEvent.ACTION_DOWN) return false;
        if (revealed <= 0 || scale <= 0) return false;
        float fx = (ev.getX() - originX) / scale;
        float fy = (ev.getY() - originY) / scale;
        int best = -1;
        float bestD = 7f * 7f;
        for (int i = 0; i < revealed; i++) {
            SimEvent e = events.get(i);
            float dx = fx - (float) e.x, dy = fy - eventFieldY(e.y);
            float d = dx * dx + dy * dy;
            if (d < bestD) { bestD = d; best = i; }
        }
        if (best < 0) return false;
        selected = best;
        updateDescription();
        String sel = selectedDescription();
        if (!sel.isEmpty()) announce(sel);
        invalidate();
        if (listener != null) listener.onEventTap(best, events.get(best));
        performClick();
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    /** Events currently plotted, in minute order; tap indices refer to this list. */
    List<SimEvent> plottedEvents() {
        return new ArrayList<>(events);
    }

    int eventCount() {
        return events.size();
    }

    int revealedCount() {
        return revealed;
    }

    int selected() {
        return selected;
    }
}
