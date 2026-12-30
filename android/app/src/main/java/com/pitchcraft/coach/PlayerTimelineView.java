package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The player's quiet timeline (Lane C, ui-ux-transformation, Dec 2026).
 *
 * Audio-first framing: the clip is the centrepiece, so the timeline is a
 * thin rule, not a control panel. One chalk-white line; the played part is
 * a touch brighter; the playhead is a single chalk tick. Logged moments sit
 * ON the line as magnetic discs — the chalkboard instrument, where the
 * coaching happens. The disc nearest the playhead carries the one gold
 * ring: that is the decision being made right now.
 *
 * Touch: drag anywhere on the line to seek; tap a disc to jump to that
 * logged moment. The host (VideoPlayerActivity) owns playback, the store
 * keys and the mark data — this view only draws and reports gestures.
 * Pure helpers ({@link #fraction}, {@link #nearestMark}, {@link #markAt})
 * are unit-tested without a view.
 */
final class PlayerTimelineView extends View {

    interface Listener {
        void onSeek(long timeMs);
        void onMarkTap(int index);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long durationMs = 0;
    private long positionMs = 0;
    private JSONArray marks = new JSONArray();
    private Listener listener;
    private boolean scrubbing;
    private float downX;
    private float downY;

    private final android.view.accessibility.AccessibilityNodeProvider a11yProvider;

    PlayerTimelineView(Context context) {
        super(context);
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        setMinimumHeight(Math.round(56 * getResources().getDisplayMetrics().density));
        setContentDescription(getContext().getString(R.string.cd_clip_timeline));
    }

    void setListener(Listener l) { listener = l; }

    void setDuration(long ms) {
        durationMs = Math.max(0, ms);
        invalidate();
    }

    void setPosition(long ms) {
        positionMs = Math.max(0, ms);
        invalidate();
    }

    void setMarks(JSONArray m) {
        marks = m == null ? new JSONArray() : m;
        CompositeA11y.changed(this);
        invalidate();
    }

    @Override
    public android.view.accessibility.AccessibilityNodeProvider
            getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    private java.util.List<CompositeA11y.Item> a11yItems() {
        java.util.List<CompositeA11y.Item> out = new java.util.ArrayList<>();
        float d = getResources().getDisplayMetrics().density;
        float pad = 12 * d;
        float lineW = Math.max(1f, getWidth() - 2 * pad);
        float y = getHeight() / 2f;
        float half = 24f * d;
        for (int i = 0; i < marks.length(); i++) {
            JSONObject m = marks.optJSONObject(i);
            if (m == null) continue;
            final int index = i;
            long t = m.optLong("t");
            float x = pad + fraction(t, durationMs) * lineW;
            String note = m.optString("note", "");
            out.add(CompositeA11y.Item.button(
                    "Logged moment at " + CompositeA11y.clock(t)
                            + (note.isEmpty() ? "" : ", " + note),
                    CompositeA11y.around(x, y, half),
                    () -> { if (listener != null) listener.onMarkTap(index); }));
        }
        return out;
    }

    int markCount() { return marks.length(); }

    /** Position as a fraction of the clip. Pure: unit-tested. */
    static float fraction(long ms, long durationMs) {
        if (durationMs <= 0) return 0f;
        return Math.max(0f, Math.min(1f, ms / (float) durationMs));
    }

    /** Index of the mark nearest to {@code now}, or -1 when there is none. Pure. */
    static int nearestMark(JSONArray marks, long now) {
        int best = -1;
        long bestGap = Long.MAX_VALUE;
        for (int i = 0; marks != null && i < marks.length(); i++) {
            JSONObject m = marks.optJSONObject(i);
            if (m == null) continue;
            long gap = Math.abs(m.optLong("t") - now);
            if (gap < bestGap) { bestGap = gap; best = i; }
        }
        return best;
    }

    /** Index of the mark whose disc centre lies within {@code tolerancePx} of x, or -1. Pure. */
    static int markAt(JSONArray marks, float x, float width, long durationMs, float tolerancePx) {
        if (marks == null || width <= 0 || durationMs <= 0) return -1;
        int best = -1;
        float bestGap = Float.MAX_VALUE;
        for (int i = 0; i < marks.length(); i++) {
            JSONObject m = marks.optJSONObject(i);
            if (m == null) continue;
            float mx = fraction(m.optLong("t"), durationMs) * width;
            float gap = Math.abs(mx - x);
            if (gap <= tolerancePx && gap < bestGap) { bestGap = gap; best = i; }
        }
        return best;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int h = Math.round(56 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(View.MeasureSpec.getSize(widthSpec), h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight();
        float pad = 12 * d;
        float lineW = w - 2 * pad;
        float y = h / 2f;
        // the line itself: quiet chalk-white rule
        ChalkInstrumentKit.chalkLine(canvas, paint, pad, y, pad + lineW, y, 1.6f * d, ChalkInstrumentKit.CHALK_DIM);
        // played part: the same line, a touch brighter
        float playedX = pad + fraction(positionMs, durationMs) * lineW;
        if (playedX > pad + 1) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(2.2f * d);
            paint.setColor(ChalkInstrumentKit.CHALK);
            paint.setAlpha(200);
            canvas.drawLine(pad, y, playedX, y, paint);
            paint.setAlpha(255);
        }
        // playhead: one chalk tick
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f * d);
        paint.setColor(ChalkInstrumentKit.CHALK);
        canvas.drawLine(playedX, y - 7 * d, playedX, y + 7 * d, paint);
        // logged moments as magnetic discs on the line
        int nearest = nearestMark(marks, positionMs);
        for (int i = 0; i < marks.length(); i++) {
            JSONObject m = marks.optJSONObject(i);
            if (m == null) continue;
            float mx = pad + fraction(m.optLong("t"), durationMs) * lineW;
            ChalkInstrumentKit.magneticDisc(canvas, paint, mx, y, 7 * d,
                    ChalkInstrumentKit.DISC_CREAM, "", i == nearest);
        }
        if (marks.length() == 0) {
            // one quiet hint, in the line's own voice — no empty-state card
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setTextSize(PremiumUi.LABEL_SP * d);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("PAUSE AND LOG WHAT YOU SEE — A MAGNET DROPS HERE", w / 2f, y + 20 * d, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }

    private long timeAt(float x) {
        float d = getResources().getDisplayMetrics().density;
        float pad = 12 * d;
        float lineW = Math.max(1f, getWidth() - 2 * pad);
        return (long) (Math.max(0f, Math.min(1f, (x - pad) / lineW)) * durationMs);
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        float d = getResources().getDisplayMetrics().density;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                scrubbing = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!scrubbing && (Math.abs(x - downX) > 8 * d || Math.abs(y - downY) > 8 * d)) scrubbing = true;
                if (scrubbing) {
                    positionMs = timeAt(x);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP: {
                if (scrubbing) {
                    scrubbing = false;
                    if (listener != null) listener.onSeek(positionMs);
                } else {
                    float pad = 12 * d;
                    int hit = markAt(marks, x - pad, getWidth() - 2 * pad, durationMs, 24 * d);
                    if (hit >= 0 && listener != null) listener.onMarkTap(hit);
                    else if (listener != null) listener.onSeek(timeAt(x));
                }
                performClick();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                scrubbing = false;
                return true;
            default:
                return true;
        }
    }
}
