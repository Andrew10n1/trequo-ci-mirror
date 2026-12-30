package com.pitchcraft.coach;

// R9 closure B (12 Dec 2026): presentation rebuilt on PremiumUi/PremiumShell via AnalyseStage; logic/data/honesty unchanged.

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * The pitch as the logging canvas: the 105:68 pitch from {@link TacticalPitch} with one
 * coloured marker per logged entry (colour + symbol letter, so the moment reads at a glance)
 * and a gold ring where the user just tapped. A tap — finger down and up without dragging —
 * reports the pitch position (0..1, see StudyLogTap); dragging does nothing, so the view
 * never fights the scroll around it.
 *
 * <p>Drawing and tap handling follow the existing board views: the pitch is drawn with the
 * shared TacticalPitch primitives and the touch normalises into pitch coordinates the same
 * way PitchBoardView does. The view owns no store and no clock; the screen wires it up.</p>
 */
final class StudyLogPitchView extends View {
    /** A tap on the pitch, in 0..1 pitch coordinates. */
    interface OnPitchTap {
        void onPitchTap(float x, float y);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<StudyLogStore.Entry> entries = new ArrayList<>();
    private OnPitchTap listener;
    private boolean hasPending;
    private float pendingX;
    private float pendingY;
    private float downX;
    private float downY;
    private final AccessibilityNodeProvider a11yProvider;

    StudyLogPitchView(Context context) {
        super(context);
        setFocusable(true);
        setClickable(true);
        // Composite canvas: the tap is positional, so TalkBack gets virtual
        // descendants (nine pitch zones + one node per marked moment)
        // instead of a Button class on the whole pitch.
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        setContentDescription(describe());
    }

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    /**
     * Virtual descendants: the nine pitch zones as buttons reporting their
     * cell centre (the coordinates a tap there reports), then each marked
     * moment as a read-only node in the same words describe() uses.
     */
    private List<CompositeA11y.Item> a11yItems() {
        List<CompositeA11y.Item> out = new ArrayList<>();
        float w = getWidth() - getPaddingLeft() - getPaddingRight();
        float h = getHeight() - getPaddingTop() - getPaddingBottom();
        float[] r = TacticalPitch.fit(getPaddingLeft(), getPaddingTop(),
                Math.max(1f, w), Math.max(1f, h));
        Rect pitch = new Rect(Math.round(r[0]), Math.round(r[1]),
                Math.round(r[0] + r[2]), Math.round(r[1] + r[3]));
        out.addAll(CompositeA11y.pitchZones(pitch, "Mark a moment in the",
                (x, y) -> { if (listener != null) listener.onPitchTap(x, y); }));
        float half = 24f * getResources().getDisplayMetrics().density;
        for (StudyLogStore.Entry e : entries) {
            StringBuilder label = new StringBuilder(
                    e.typeName == null || e.typeName.trim().isEmpty()
                            ? "Moment" : e.typeName.trim());
            if (e.matchMinute > 0) label.append(", minute ").append(e.matchMinute);
            label.append(", ").append(zone(e.x, e.y));
            if (e.label != null && !e.label.trim().isEmpty()) {
                label.append(", ").append(e.label.trim());
            }
            out.add(CompositeA11y.Item.text(label.toString(),
                    CompositeA11y.around(r[0] + e.x * r[2], r[1] + e.y * r[3], half)));
        }
        return out;
    }

    void setEntries(List<StudyLogStore.Entry> entries) {
        this.entries.clear();
        if (entries != null) this.entries.addAll(entries);
        setContentDescription(describe());
        CompositeA11y.changed(this);
        invalidate();
    }

    /**
     * Text alternative for the logging pitch: how many moments are marked and
     * each one in words (type, minute when known, pitch zone), plus the
     * pending tap ring. Zone words follow the stored coordinates: x along the
     * length (0 = left goal), y across the width (0 = top touchline).
     */
    String describe() {
        StringBuilder sb = new StringBuilder("Study log pitch. Tap the pitch to mark where a moment happened. ");
        if (entries.isEmpty()) {
            sb.append("No moments marked yet.");
        } else {
            sb.append(entries.size()).append(entries.size() == 1 ? " moment marked: " : " moments marked: ");
            for (int i = 0; i < entries.size(); i++) {
                StudyLogStore.Entry e = entries.get(i);
                if (i > 0) sb.append("; ");
                sb.append(e.typeName == null || e.typeName.trim().isEmpty() ? "Moment" : e.typeName.trim());
                if (e.matchMinute > 0) sb.append(", minute ").append(e.matchMinute);
                sb.append(", ").append(zone(e.x, e.y));
                if (e.label != null && !e.label.trim().isEmpty()) sb.append(", ").append(e.label.trim());
            }
            sb.append('.');
        }
        if (hasPending) sb.append(" A new mark is waiting at ").append(zone(pendingX, pendingY)).append(", not saved yet.");
        return sb.toString();
    }

    private static String zone(float x, float y) {
        String length = x < 1f / 3f ? "defensive third" : x > 2f / 3f ? "final third" : "middle third";
        String width = y < 1f / 3f ? "far side" : y > 2f / 3f ? "near side" : "centre";
        return length + ", " + width;
    }

    void setListener(OnPitchTap listener) {
        this.listener = listener;
    }

    /** Gold ring at the spot the user just tapped (the moment waiting to be saved), or none. */
    void setPending(float x, float y) {
        hasPending = true;
        pendingX = x;
        pendingY = y;
        setContentDescription(describe());
        CompositeA11y.changed(this);
        invalidate();
    }

    void clearPending() {
        hasPending = false;
        setContentDescription(describe());
        CompositeA11y.changed(this);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth() - getPaddingLeft() - getPaddingRight();
        float h = getHeight() - getPaddingTop() - getPaddingBottom();
        if (w <= 0 || h <= 0) return;
        float[] r = TacticalPitch.fit(getPaddingLeft(), getPaddingTop(), w, h);
        TacticalPitch.drawPitch(canvas, paint, r[0], r[1], r[2], r[3]);
        for (StudyLogStore.Entry e : entries) {
            drawMarker(canvas, r, e.x, e.y, e.colour, e.symbol);
        }
        if (hasPending) {
            float cx = r[0] + pendingX * r[2];
            float cy = r[1] + pendingY * r[3];
            float radius = Math.max(10f, r[3] * 0.045f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(3f, radius / 6f));
            paint.setColor(TrequoTheme.accent());
            canvas.drawCircle(cx, cy, radius, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.accent());
            canvas.drawCircle(cx, cy, radius * 0.3f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    
        AnalyseStage.canvasFrame(canvas, getWidth(), getHeight(), getResources().getDisplayMetrics().density);
    }

    private void drawMarker(Canvas canvas, float[] r, float x, float y, int colour, String symbol) {
        float cx = r[0] + x * r[2];
        float cy = r[1] + y * r[3];
        float radius = Math.max(11f, r[3] * 0.04f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, radius / 6f));
        paint.setColor(PremiumUi.WHITE);
        canvas.drawCircle(cx, cy, radius, paint);
        if (symbol != null && !symbol.isEmpty()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.BG);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(radius * 1.1f);
            float tw = paint.measureText(symbol);
            canvas.drawText(symbol, cx - tw / 2f, cy + paint.getTextSize() * 0.35f, paint);
            paint.setTypeface(Typeface.DEFAULT);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float tapSlop = 12f * getResources().getDisplayMetrics().density;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_UP: {
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (dx * dx + dy * dy <= tapSlop * tapSlop) {
                    performClick();
                    if (listener != null) {
                        float w = getWidth() - getPaddingLeft() - getPaddingRight();
                        float h = getHeight() - getPaddingTop() - getPaddingBottom();
                        float[] p = StudyLogTap.pitchPoint(event.getX(), event.getY(),
                                getPaddingLeft(), getPaddingTop(), w, h);
                        listener.onPitchTap(p[0], p[1]);
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
