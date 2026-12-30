package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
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

/**
 * The story's timeline: one elegant line under the cover, not a dashboard.
 *
 * A thin rule carries the match from 0' to 120'. Fifteen-minute bands rise behind it as quiet
 * bars. Every event is a tick on the line (solid for us, hollow for the opponent, double-ringed
 * for a goal); every clip is a diamond; every moment you logged is a small disc. Gold appears
 * exactly once: the decisive moment.
 *
 * Tap a diamond and the clip opens where it was tagged. Tap a tick and the board highlights
 * that minute. Tap the empty line and the minute is selected — the log form below fills it in.
 *
 * <p>Purple direction (T3, 4 Dec 2026): the timeline is chrome on the purple page, so its
 * marks are theme text ({@code TrequoTheme.TEXT}), its rule and minute labels are theme muted
 * ({@code TrequoTheme.TEXT_MUTED}), and gold — {@code TrequoTheme.accent()}, soft gold once
 * lane T1 lands the token rewrite — still appears exactly once: the decisive moment. The
 * moment-disc rim was the board green ({@code TrequoTheme.PITCH_C}); on the purple page it
 * is the purple hairline ({@code TrequoTheme.BORDER}). The playhead sweep and its timing are
 * unchanged, and the 875 ms tactical token ({@code TrequoTheme.MOTION_TACTICAL_MS}) still
 * governs phase changes. No geometry, tap behaviour or data changed.
 */
final class StudyTimelineView extends View {
    /** One event tick. */
    static final class Tick {
        String id = "";
        int minute;
        String team = "us";
        boolean goal;
    }

    /** One clip marker. */
    static final class ClipTick {
        String id = "";
        int minute;
        String label = "";
    }

    /** One logged-moment marker. */
    static final class MomentTick {
        String id = "";
        int minute;
    }

    interface OnTimelineTap {
        void onClip(ClipTick clip);
        void onTick(Tick tick);
        void onMoment(MomentTick moment);
        void onMinute(int minute);
    }

    // Timeline chrome as theme tokens (T3, 4 Dec 2026): marks in theme text, the rule and
    // minute labels in theme muted. Gold is the theme accent, read at draw time so a palette
    // change reaches the timeline without a restart — it marks the decisive moment only.
    private static final int CREAM = TrequoTheme.TEXT;
    private static final int CREAM_DIM = TrequoTheme.TEXT_MUTED;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private float[] bandHeights = new float[0];
    private List<Tick> ticks = new ArrayList<>();
    private List<ClipTick> clips = new ArrayList<>();
    private List<MomentTick> moments = new ArrayList<>();
    private int selectedMinute = -1;
    private String decisiveId = "";
    private OnTimelineTap listener;

    // Playhead: on open the match plays once, 0' to 90' in about four seconds — markers ahead
    // of the playhead sit at 30% until it reaches them. A tap stops it; the timeline is then
    // fully lit and stays that way.
    private int playheadMinute = -1;
    private final Handler playHandler = new Handler(Looper.getMainLooper());
    private final Runnable playStep = new Runnable() {
        @Override public void run() {
            if (playheadMinute < 0 || playheadMinute >= 90) { playheadMinute = -1; invalidate(); return; }
            playheadMinute += 1;
            invalidate();
            playHandler.postDelayed(this, 45);
        }
    };

    /** Sweep the playhead 0' to 90' once, on open. */
    void startPlayhead() {
        playHandler.removeCallbacks(playStep);
        playheadMinute = 0;
        invalidate();
        playHandler.postDelayed(playStep, 200);
    }

    void stopPlayhead() {
        playHandler.removeCallbacks(playStep);
        if (playheadMinute >= 0) { playheadMinute = -1; invalidate(); }
    }

    @Override
    protected void onDetachedFromWindow() {
        playHandler.removeCallbacks(playStep);
        super.onDetachedFromWindow();
    }

    private final AccessibilityNodeProvider a11yProvider;

    StudyTimelineView(Context context) {
        super(context);
        setContentDescription(getContext().getString(R.string.cd_match_timeline));
        setClickable(true);
        // Composite canvas: the tap is positional (a marker or a minute on
        // the line), so TalkBack gets virtual descendants — every drawn
        // marker plus the labelled minute stops, chronological — instead
        // of a Button class on the whole timeline.
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        textPaint.setColor(CREAM_DIM);
        // Minute labels follow the system font size (capped, so the 96dp strip never crowds).
        float fontScale = Math.min(1.3f, getResources().getConfiguration().fontScale);
        textPaint.setTextSize(PremiumUi.LABEL_SP * getResources().getDisplayMetrics().density * fontScale);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
    }

    void setTimeline(float[] bandHeights, List<Tick> ticks, List<ClipTick> clips,
                     List<MomentTick> moments, int selectedMinute, String decisiveId) {
        this.bandHeights = bandHeights == null ? new float[0] : bandHeights;
        this.ticks = ticks == null ? new ArrayList<Tick>() : ticks;
        this.clips = clips == null ? new ArrayList<ClipTick>() : clips;
        this.moments = moments == null ? new ArrayList<MomentTick>() : moments;
        this.selectedMinute = selectedMinute;
        this.decisiveId = decisiveId == null ? "" : decisiveId;
        CompositeA11y.changed(this);
        invalidate();
    }

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    /**
     * Virtual descendants in chronological order: clip diamonds, event
     * ticks and logged-moment discs exactly as drawn (solid = us, hollow =
     * opponent, double ring = goal, gold = the decisive moment — all of
     * it already on screen, so spoken here in the same terms), merged with
     * the drawn 0/15/…/120 minute stops. Activation runs the same
     * callback a tap on that marker/minute runs, and stops the opening
     * playhead sweep the way a tap does.
     */
    private List<CompositeA11y.Item> a11yItems() {
        float w = Math.max(1f, getWidth());
        float h = Math.max(1f, getHeight());
        float d = getResources().getDisplayMetrics().density;
        float pad = 10 * d;
        float lineY = h * 0.52f;
        float half = 24f * d;
        // [minute, kind order] sorting keys beside each item.
        List<Object[]> keyed = new ArrayList<>();
        for (ClipTick cl : clips) {
            String label = "Clip, minute " + cl.minute
                    + (cl.label == null || cl.label.isEmpty() ? "" : ", " + cl.label)
                    + (cl.id.equals(decisiveId) ? ", decisive moment" : "");
            Rect bounds = CompositeA11y.around(xFor(cl.minute, w, pad), lineY - 14 * d, half);
            keyed.add(new Object[]{cl.minute, 0, CompositeA11y.Item.button(label, bounds,
                    () -> { stopPlayhead(); if (listener != null) listener.onClip(cl); })});
        }
        for (Tick t : ticks) {
            boolean ours = "us".equals(t.team) || "FRA".equals(t.team);
            String label = (t.goal ? "Goal" : "Event") + (ours ? " for us" : " for the opponent")
                    + ", minute " + t.minute
                    + (t.id.equals(decisiveId) ? ", decisive moment" : "");
            Rect bounds = CompositeA11y.around(xFor(t.minute, w, pad), lineY, half);
            keyed.add(new Object[]{t.minute, 1, CompositeA11y.Item.button(label, bounds,
                    () -> { stopPlayhead(); if (listener != null) listener.onTick(t); })});
        }
        for (MomentTick m : moments) {
            String label = "Your logged moment, minute " + m.minute
                    + (m.id.equals(decisiveId) ? ", decisive moment" : "");
            Rect bounds = CompositeA11y.around(xFor(m.minute, w, pad), lineY + 13 * d, half);
            keyed.add(new Object[]{m.minute, 2, CompositeA11y.Item.button(label, bounds,
                    () -> { stopPlayhead(); if (listener != null) listener.onMoment(m); })});
        }
        for (int minute = 0; minute <= 120; minute += 15) {
            final int picked = minute;
            Rect bounds = CompositeA11y.around(xFor(minute, w, pad), lineY, half);
            CompositeA11y.Item item = minute == selectedMinute
                    ? CompositeA11y.Item.selectedButton(
                            "Pick minute " + minute + ", selected", bounds,
                            () -> { stopPlayhead(); if (listener != null) listener.onMinute(picked); })
                    : CompositeA11y.Item.button("Pick minute " + minute, bounds,
                            () -> { stopPlayhead(); if (listener != null) listener.onMinute(picked); });
            keyed.add(new Object[]{minute, 3, item});
        }
        keyed.sort((x, y) -> {
            int byMinute = Integer.compare((Integer) x[0], (Integer) y[0]);
            return byMinute != 0 ? byMinute
                    : Integer.compare((Integer) x[1], (Integer) y[1]);
        });
        List<CompositeA11y.Item> out = new ArrayList<>();
        for (Object[] entry : keyed) out.add((CompositeA11y.Item) entry[2]);
        return out;
    }

    void setOnTimelineTap(OnTimelineTap listener) {
        this.listener = listener;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec)
                : Math.round(96 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(w, h);
    }

    private float xFor(int minute, float w, float pad) {
        return pad + (Math.max(0, Math.min(120, minute)) / 120f) * (w - 2 * pad);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        float pad = 10 * d;
        float lineY = h * 0.52f;
        // Fifteen-minute bands, quiet bars behind the line.
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(CREAM);
        for (int i = 0; i < bandHeights.length && i < 6; i++) {
            float bh = bandHeights[i] * h * 0.30f;
            if (bh <= 0) continue;
            fill.setAlpha(26);
            float l = pad + (i * 15f / 120f) * (w - 2 * pad);
            float r = pad + ((i + 1) * 15f / 120f) * (w - 2 * pad);
            c.drawRect(l + d, lineY - bh, r - d, lineY, fill);
        }
        fill.setAlpha(255);
        // The rule.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.4f * d);
        paint.setColor(CREAM_DIM);
        c.drawLine(pad, lineY, w - pad, lineY, paint);
        // Minute labels — the selected minute reads in full text, the rest stay muted.
        for (int m = 0; m <= 120; m += 15) {
            String label = String.valueOf(m);
            textPaint.setColor(m == selectedMinute ? CREAM : CREAM_DIM);
            float x = xFor(m, w, pad);
            c.drawText(label, x - textPaint.measureText(label) / 2, h - 8 * d, textPaint);
            paint.setStrokeWidth(1f * d);
            c.drawLine(x, lineY - 3 * d, x, lineY + 3 * d, paint);
        }
        textPaint.setColor(CREAM_DIM);
        // Selected minute.
        if (selectedMinute >= 0) {
            float x = xFor(selectedMinute, w, pad);
            paint.setColor(CREAM);
            paint.setAlpha(255);
            paint.setStrokeWidth(1.6f * d);
            c.drawLine(x, lineY - 12 * d, x, lineY + 12 * d, paint);
        }
        // Playhead needle (cream — gold stays reserved for the decisive moment).
        if (playheadMinute >= 0) {
            float x = xFor(playheadMinute, w, pad);
            paint.setColor(CREAM);
            paint.setAlpha(255);
            paint.setStrokeWidth(1.6f * d);
            c.drawLine(x, lineY - 14 * d, x, lineY + 14 * d, paint);
            path.reset();
            path.moveTo(x, lineY - 18 * d);
            path.lineTo(x - 4 * d, lineY - 25 * d);
            path.lineTo(x + 4 * d, lineY - 25 * d);
            path.close();
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(CREAM);
            fill.setAlpha(255);
            c.drawPath(path, fill);
        }
        // Event ticks — ahead of the playhead they sit at 30% until it reaches them.
        for (Tick t : ticks) {
            float x = xFor(t.minute, w, pad);
            boolean solid = "us".equals(t.team) || "FRA".equals(t.team);
            boolean decisive = t.id.equals(decisiveId);
            int dim = (playheadMinute >= 0 && t.minute > playheadMinute) ? 77 : 255;
            paint.setColor(decisive ? TrequoTheme.accent() : CREAM);
            paint.setAlpha(dim);
            paint.setStrokeWidth(1.8f * d);
            if (solid) {
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(decisive ? TrequoTheme.accent() : CREAM);
                fill.setAlpha(dim);
                c.drawCircle(x, lineY, 3.4f * d, fill);
                fill.setAlpha(255);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                c.drawCircle(x, lineY, 3.4f * d, paint);
            }
            if (t.goal) {
                paint.setStyle(Paint.Style.STROKE);
                c.drawCircle(x, lineY, 6.4f * d, paint);
            }
            paint.setAlpha(255);
        }
        // Clip diamonds.
        for (ClipTick cl : clips) {
            float x = xFor(cl.minute, w, pad);
            boolean decisive = cl.id.equals(decisiveId);
            int dim = (playheadMinute >= 0 && cl.minute > playheadMinute) ? 77 : 255;
            float s = 5.5f * d;
            path.reset();
            path.moveTo(x, lineY - 14 * d - s);
            path.lineTo(x + s, lineY - 14 * d);
            path.lineTo(x, lineY - 14 * d + s);
            path.lineTo(x - s, lineY - 14 * d);
            path.close();
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(decisive ? TrequoTheme.accent() : CREAM);
            fill.setAlpha(dim);
            c.drawPath(path, fill);
            fill.setAlpha(255);
        }
        // Moment discs.
        for (MomentTick m : moments) {
            float x = xFor(m.minute, w, pad);
            boolean decisive = m.id.equals(decisiveId);
            int dim = (playheadMinute >= 0 && m.minute > playheadMinute) ? 77 : 255;
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(decisive ? TrequoTheme.accent() : CREAM);
            fill.setAlpha(dim);
            c.drawCircle(x, lineY + 13 * d, 4 * d, fill);
            fill.setAlpha(255);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.2f * d);
            paint.setColor(TrequoTheme.BORDER);
            paint.setAlpha(dim);
            c.drawCircle(x, lineY + 13 * d, 4 * d, paint);
            if (decisive) {
                paint.setColor(TrequoTheme.accent());
                paint.setStrokeWidth(1.8f * d);
                c.drawCircle(x, lineY + 13 * d, 6.4f * d, paint);
            }
            paint.setAlpha(255);
        }
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (listener == null || getWidth() == 0) return super.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                stopPlayhead(); // a tap takes over from the opening sweep
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                // Drag-scrub: report the minute continuously so every linked view follows the
                // finger (Tableau-style cross-filtering). Ticks still win on release (ACTION_UP).
                {
                    float dMove = getResources().getDisplayMetrics().density;
                    float padMove = 10 * dMove;
                    float wMove = getWidth();
                    int minuteMove = Math.round(Math.max(0f,
                            Math.min(1f, (e.getX() - padMove) / (wMove - 2 * padMove))) * 120);
                    listener.onMinute(minuteMove);
                }
                return true;
            case MotionEvent.ACTION_UP:
                float d = getResources().getDisplayMetrics().density;
                float pad = 10 * d;
                float w = getWidth();
                float hit = 24 * d;
                float x = e.getX();
                float best = Float.MAX_VALUE;
                Runnable fire = null;
                for (ClipTick cl : clips) {
                    float dx = Math.abs(xFor(cl.minute, w, pad) - x);
                    if (dx < hit && dx < best) { best = dx; fire = () -> listener.onClip(cl); }
                }
                for (MomentTick m : moments) {
                    float dx = Math.abs(xFor(m.minute, w, pad) - x);
                    if (dx < hit && dx < best) { best = dx; fire = () -> listener.onMoment(m); }
                }
                for (Tick t : ticks) {
                    float dx = Math.abs(xFor(t.minute, w, pad) - x);
                    if (dx < hit && dx < best) { best = dx; fire = () -> listener.onTick(t); }
                }
                if (fire != null) { fire.run(); performClick(); return true; }
                int minute = Math.round(Math.max(0f, Math.min(1f, (x - pad) / (w - 2 * pad))) * 120);
                listener.onMinute(minute);
                performClick();
                return true;
            default:
                return true;
        }
    }
}
