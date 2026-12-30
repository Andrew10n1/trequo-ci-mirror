package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * The match on a timeline: every StatsBomb event plotted at its minute, so the user sees where
 * the match happened before pressing play. Events come from Lane 1's {@link StatsBombStore}.
 * Passes read as low density bars per minute; shots are gold dots, goals larger and filled.
 * The playhead follows the video. Tapping a marker seeks the video to that moment
 * ({@link OnSeek}); tapping empty timeline seeks to that minute instead.
 *
 * <p>Note: the normalized events Lane 1 stores carry no pass assist flag, so there is no
 * key-pass marker here — only shots and goals are marked. If the import lane keeps
 * {@code pass.shot_assist} in a later format, add the diamond back; do not guess key passes
 * from pass position.
 */
// MERGE (Job 4, 6 Dec 2026): named StudyTimelineView on main; the redesign added a different
// class of that name (pinned by StudyUiPolishTest), so this one is renamed. Behaviour unchanged.
final class StudyDataTimelineView extends View {
    interface OnSeek {
        /** ms is the match-clock position to seek to; eventIndex is the tapped event, or -1. */
        void onSeekTo(int ms, int eventIndex);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] drawScratch_perMinute = new int[256];
    private final List<StatsBombStore.Event> events = new ArrayList<>();
    private OnSeek listener;
    private int positionMs;
    private int selected = -1;
    private int durationMs = 90 * 60_000;

    StudyDataTimelineView(Context context) {
        super(context);
        setFocusable(true);
        setContentDescription(describe());
    }

    /**
     * Text alternative for the timeline: how many events are plotted, the
     * shots and goals the markers actually show (passes are only density
     * bars), goal minutes, and the selected marker. Playhead minute omitted
     * for the same reason as the simulator timeline: it churns per frame.
     */
    String describe() {
        if (events.isEmpty()) return "Match timeline. No events loaded yet.";
        int shots = 0, goals = 0, passes = 0;
        StringBuilder goalLine = new StringBuilder();
        for (StatsBombStore.Event e : events) {
            if ("Shot".equals(e.type)) {
                shots++;
                if (StatsBombStore.isGoal(e)) {
                    goals++;
                    if (goalLine.length() > 0) goalLine.append(", ");
                    goalLine.append("minute ").append(Math.max(0, e.minute));
                }
            } else if ("Pass".equals(e.type)) {
                passes++;
            }
        }
        StringBuilder sb = new StringBuilder("Match timeline, ")
                .append(events.size()).append(events.size() == 1 ? " event" : " events")
                .append(" plotted: ").append(shots).append(shots == 1 ? " shot" : " shots")
                .append(", ").append(goals).append(goals == 1 ? " goal" : " goals");
        if (goalLine.length() > 0) sb.append(" (").append(goalLine).append(')');
        if (passes > 0) sb.append(", pass density bars from ").append(passes).append(" passes");
        sb.append('.');
        if (selected >= 0 && selected < events.size()) {
            StatsBombStore.Event e = events.get(selected);
            sb.append(" Selected: minute ").append(Math.max(0, e.minute)).append(' ')
                    .append(e.type == null ? "event" : e.type).append('.');
        }
        sb.append(" Tap the timeline to seek to that minute.");
        return sb.toString();
    }

    /** Match-clock milliseconds for one event (minute + second, kick-off = 0). */
    static int timestampMs(StatsBombStore.Event e) {
        if (e == null) return 0;
        return Math.max(0, e.minute) * 60_000 + Math.max(0, e.second) * 1_000;
    }

    void setEvents(List<StatsBombStore.Event> events) {
        this.events.clear();
        if (events != null) {
            for (StatsBombStore.Event e : events) if (e != null) this.events.add(e);
        }
        int last = 90;
        for (StatsBombStore.Event e : this.events) last = Math.max(last, e.minute);
        durationMs = (last + 1) * 60_000;
        if (drawScratch_perMinute.length < last + 2) {
            drawScratch_perMinute = new int[last + 2];
        }
        if (selected >= this.events.size()) selected = -1;
        setContentDescription(describe());
        invalidate();
    }

    void setPositionMs(int ms) {
        positionMs = Math.max(0, ms);
        invalidate();
    }

    void setSelected(int index) {
        selected = index >= 0 && index < events.size() ? index : -1;
        setContentDescription(describe());
        invalidate();
    }

    void setOnSeek(OnSeek listener) {
        this.listener = listener;
    }


    private float xForMs(int ms) {
        float pad = PremiumUi.dpFloat(getContext(), 10);
        float w = Math.max(1, getWidth() - pad * 2);
        return pad + Math.max(0, Math.min(durationMs, ms)) / (float) durationMs * w;
    }

    private int msForX(float x) {
        float pad = PremiumUi.dpFloat(getContext(), 10);
        float w = Math.max(1, getWidth() - pad * 2);
        float f = Math.max(0, Math.min(1, (x - pad) / w));
        return (int) (f * durationMs);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (getWidth() <= 0 || getHeight() <= 0) return;
        float midY = getHeight() * 0.45f;
        float pad = PremiumUi.dpFloat(getContext(), 10);
        // Pass density per minute, as low bars above the line.
        int minutes = Math.max(1, durationMs / 60_000);
        int[] perMinute = drawScratch_perMinute;
        java.util.Arrays.fill(perMinute, 0, minutes + 1, 0);
        int max = 0;
        for (StatsBombStore.Event e : events) {
            if (!"Pass".equals(e.type)) continue;
            int m = Math.min(minutes, Math.max(0, e.minute));
            perMinute[m]++;
            if (perMinute[m] > max) max = perMinute[m];
        }
        if (max > 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(EditorialUi.CREAM);
            float slot = (getWidth() - pad * 2) / (float) (minutes + 1);
            for (int m = 0; m <= minutes; m++) {
                if (perMinute[m] == 0) continue;
                paint.setAlpha(90);
                float h = PremiumUi.dpFloat(getContext(), 4) + PremiumUi.dpFloat(getContext(), 16) * perMinute[m] / (float) max;
                float x = pad + m * slot;
                c.drawRect(x, midY - h, x + Math.max(PremiumUi.dpFloat(getContext(), 1.5f), slot * 0.6f), midY - PremiumUi.dpFloat(getContext(), 5), paint);
            }
        }
        // Baseline and 15-minute ticks with labels.
        paint.setAlpha(255);
        paint.setColor(TrequoTheme.BORDER);
        paint.setStyle(Paint.Style.FILL);
        c.drawRect(pad, midY - PremiumUi.dpFloat(getContext(), 3), getWidth() - pad, midY + PremiumUi.dpFloat(getContext(), 3), paint);
        paint.setColor(TrequoTheme.TEXT_MUTED);
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        int totalMinutes = durationMs / 60_000;
        for (int m = 15; m <= totalMinutes; m += 15) {
            float x = xForMs(m * 60_000);
            c.drawRect(x - PremiumUi.dpFloat(getContext(), 1), midY - PremiumUi.dpFloat(getContext(), 6), x + PremiumUi.dpFloat(getContext(), 1), midY + PremiumUi.dpFloat(getContext(), 6), paint);
            c.drawText(String.valueOf(m), x, getHeight() - PremiumUi.dpFloat(getContext(), 2), paint);
        }
        // Markers: goals filled and large, other shots rings.
        for (int i = 0; i < events.size(); i++) {
            StatsBombStore.Event e = events.get(i);
            if (!"Shot".equals(e.type)) continue;
            float x = xForMs(timestampMs(e));
            if (StatsBombStore.isGoal(e)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(EditorialUi.GOLD);
                paint.setAlpha(255);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 6), paint);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(EditorialUi.GOLD);
                paint.setAlpha(255);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 4), paint);
            }
            if (i == selected) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(TrequoTheme.accent());
                paint.setAlpha(255);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 9), paint);
            }
        }
        // M5 now-playing highlight: the selected event rings even when it is
        // not a shot (a pass or pressure can be the moment on screen).
        if (selected >= 0 && selected < events.size()
                && !"Shot".equals(events.get(selected).type)) {
            float x = xForMs(timestampMs(events.get(selected)));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.accent());
            paint.setAlpha(255);
            c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 4), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
            c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 9), paint);
        }
        paint.setAlpha(255);
        // Playhead.
        float px = xForMs(positionMs);
        paint.setColor(TrequoTheme.accent());
        paint.setStyle(Paint.Style.FILL);
        c.drawRect(px - PremiumUi.dpFloat(getContext(), 1), PremiumUi.dpFloat(getContext(), 4), px + PremiumUi.dpFloat(getContext(), 1), getHeight() - PremiumUi.dpFloat(getContext(), 14), paint);
        c.drawCircle(px, PremiumUi.dpFloat(getContext(), 4), PremiumUi.dpFloat(getContext(), 3), paint);
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (ev.getAction() != MotionEvent.ACTION_DOWN) return false;
        int tappedMs = msForX(ev.getX());
        int best = -1;
        int bestGap = 4 * 60_000;
        for (int i = 0; i < events.size(); i++) {
            StatsBombStore.Event e = events.get(i);
            if (!"Shot".equals(e.type)) continue;
            int gap = Math.abs(timestampMs(e) - tappedMs);
            if (gap < bestGap) {
                bestGap = gap;
                best = i;
            }
        }
        int ms = best >= 0 ? timestampMs(events.get(best)) : tappedMs;
        selected = best;
        positionMs = ms;
        invalidate();
        if (listener != null) listener.onSeekTo(ms, best);
        performClick();
        return true;
    }

    /** The events this view plots, in draw order; tap indices refer to this list. */
    List<StatsBombStore.Event> plottedEvents() {
        return new ArrayList<>(events);
    }
}
