package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Match Simulator timeline (Lane 3, Match UI, 2026-12-03).
 *
 * <p>0–90 on one line: every simulated event plotted at its minute, the playhead at the
 * current minute, tap a marker to read that event's text. Markers:
 * <ul>
 *   <li>goal — filled dot, gold for our goal, red for a conceded goal;</li>
 *   <li>chance — open dot, gold ours, red theirs;</li>
 *   <li>card — red tick;</li>
 *   <li>trigger — small cream dot; exposure — open red dot; set piece — open cream dot;
 *       sub — small muted dot.</li>
 * </ul>
 * No key-pass diamonds: Lane 1's events carry no pass-assist flag, so no marker here may
 * guess one (same rule as the video-data-study timeline).
 *
 * <p>Numbers appear only as labels on the visual (15-minute ticks, the playhead minute),
 * never as a table. The timeline is a training model — the screen above it says so, and the
 * xG figures it annotates are labelled illustrative there.
 */
final class MatchSimulatorTimelineView extends View {
    static final int MARKER_GOAL = 0;
    static final int MARKER_CHANCE = 1;
    static final int MARKER_CARD = 2;
    static final int MARKER_OTHER = 3;

    /** Editorial tokens for this lane: dark editorial, cream text, Antique Gold accent. */
    static final int BG = TrequoTheme.BG;
    static final int CREAM = EditorialUi.CREAM;
    static final int GOLD = EditorialUi.GOLD;
    static final int RED = TrequoTheme.ERROR;

    interface OnEventTap {
        /** index is the tapped event, or -1 when empty timeline was tapped (selection cleared). */
        void onEventTap(int index, SimEvent event);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<SimEvent> events = new ArrayList<>();
    private OnEventTap listener;
    private int positionMs = 0;
    private int selected = -1;
    private int durationMs = 90 * 60_000;

    MatchSimulatorTimelineView(Context context) {
        super(context);
        setFocusable(true);
        setContentDescription(describe());
    }

    /**
     * Text alternative for the timeline: event counts by kind and side, the
     * goals in minute order, and the selected marker. The playhead minute is
     * deliberately left out — it changes every frame and the screen's clock
     * already speaks it; a description that churns helps nobody.
     */
    String describe() {
        boolean german = AppLanguage.german(getContext());
        if (events.isEmpty()) return german
                ? "Spiel-Zeitleiste. Noch keine Ereignisse."
                : "Match timeline. No events yet.";
        int goalsUs = 0, goalsThem = 0, chances = 0, cards = 0, other = 0;
        StringBuilder goalLine = new StringBuilder();
        for (SimEvent e : events) {
            switch (markerKind(e.type)) {
                case MARKER_GOAL:
                    if (MatchSimulatorPitchView.isOurs(e.team)) goalsUs++; else goalsThem++;
                    if (goalLine.length() > 0) goalLine.append(", ");
                    goalLine.append(german ? "Minute " : "minute ").append(Math.max(0, e.minute))
                            .append(MatchSimulatorPitchView.isOurs(e.team)
                                    ? (german ? " für uns" : " for us")
                                    : (german ? " gegen uns" : " against us"));
                    break;
                case MARKER_CHANCE: chances++; break;
                case MARKER_CARD: cards++; break;
                default: other++; break;
            }
        }
        StringBuilder sb = new StringBuilder(german ? "Spiel-Zeitleiste, " : "Match timeline, ")
                .append(events.size()).append(events.size() == 1
                        ? (german ? " Ereignis" : " event")
                        : (german ? " Ereignisse" : " events"))
                .append(": ").append(goalsUs)
                .append(german ? " Tore für uns, " : " goals for us, ")
                .append(goalsThem).append(german ? " gegen uns" : " against");
        if (goalLine.length() > 0) sb.append(" (").append(goalLine).append(')');
        if (chances > 0) sb.append(", ").append(chances).append(chances == 1
                ? (german ? " Chance" : " chance") : (german ? " Chancen" : " chances"));
        if (cards > 0) sb.append(", ").append(cards).append(cards == 1
                ? (german ? " Karte" : " card") : (german ? " Karten" : " cards"));
        if (other > 0) sb.append(", ").append(other)
                .append(german ? " weitere Markierungen" : " other markers");
        sb.append('.');
        if (selected >= 0 && selected < events.size()) {
            SimEvent e = events.get(selected);
            sb.append(german ? " Ausgewählt: Minute " : " Selected: minute ")
                    .append(Math.max(0, e.minute)).append(' ')
                    .append(MatchLabExhibit.markerWord(e.type,
                            MatchSimulatorPitchView.isOurs(e.team), german)).append('.');
        }
        sb.append(german ? " Tippe auf eine Markierung, um sie zu lesen."
                : " Tap a marker to read that event.");
        return sb.toString();
    }

    /** Marker kind for an event type: goal, chance, card, or other. Never a key pass. */
    static int markerKind(String type) {
        if ("goal".equals(type)) return MARKER_GOAL;
        if ("chance".equals(type)) return MARKER_CHANCE;
        if ("card".equals(type)) return MARKER_CARD;
        return MARKER_OTHER;
    }

    void setEvents(List<SimEvent> events) {
        this.events.clear();
        if (events != null) {
            for (SimEvent e : events) if (e != null) this.events.add(e);
        }
        this.events.sort((a, b) -> Integer.compare(a.minute, b.minute));
        int last = 90;
        for (SimEvent e : this.events) last = Math.max(last, e.minute);
        durationMs = (last + 1) * 60_000;
        if (selected >= this.events.size()) selected = -1;
        setContentDescription(describe());
        invalidate();
    }

    /** Playhead position in match-clock milliseconds (minute * 60_000). */
    void setPositionMs(int ms) {
        positionMs = Math.max(0, ms);
        invalidate();
    }

    int positionMs() {
        return positionMs;
    }

    void setSelected(int index) {
        selected = index >= 0 && index < events.size() ? index : -1;
        setContentDescription(describe());
        invalidate();
    }

    int selected() {
        return selected;
    }

    void setOnEventTap(OnEventTap listener) {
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
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(64 * getResources().getDisplayMetrics().density));
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (getWidth() <= 0 || getHeight() <= 0) return;
        float midY = getHeight() * 0.45f;
        float pad = PremiumUi.dpFloat(getContext(), 10);
        // Baseline and 15-minute ticks with labels.
        paint.setColor(TrequoTheme.BORDER);
        paint.setStyle(Paint.Style.FILL);
        // Hairline rule, not a broadcast progress bar.
        c.drawRect(pad, midY - PremiumUi.dpFloat(getContext(), 0.5f), getWidth() - pad, midY + PremiumUi.dpFloat(getContext(), 0.5f), paint);
        paint.setColor(TrequoTheme.TEXT_MUTED);
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        int totalMinutes = durationMs / 60_000;
        for (int m = 0; m <= totalMinutes; m += 15) {
            float x = xForMs(m * 60_000);
            float tick = PremiumUi.dpFloat(getContext(), m == 45 ? 10 : 6);
            c.drawRect(x - PremiumUi.dpFloat(getContext(), 1), midY - tick, x + PremiumUi.dpFloat(getContext(), 1), midY + tick, paint);
            c.drawText(String.valueOf(m), x, getHeight() - PremiumUi.dpFloat(getContext(), 2), paint);
        }
        // Markers.
        for (int i = 0; i < events.size(); i++) {
            SimEvent e = events.get(i);
            float x = xForMs(Math.max(0, e.minute) * 60_000);
            boolean ours = MatchSimulatorPitchView.isOurs(e.team);
            String type = e.type == null ? "" : e.type;
            int kind = markerKind(type);
            // Duotone markers: cream us, muted opponent; gold is
            // the selected decision row only, red the card tick.
            if (kind == MARKER_GOAL) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(ours ? CREAM : TrequoTheme.TEXT_MUTED);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 6), paint);
            } else if (kind == MARKER_CHANCE) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(ours ? CREAM : TrequoTheme.TEXT_MUTED);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 4), paint);
            } else if (kind == MARKER_CARD) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2.5f));
                paint.setColor(RED);
                c.drawLine(x, midY - PremiumUi.dpFloat(getContext(), 6), x, midY + PremiumUi.dpFloat(getContext(), 6), paint);
            } else if ("trigger".equals(type)) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(CREAM);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 3.5f), paint);
            } else if ("exposure".equals(type)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(TrequoTheme.TEXT_MUTED);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 4), paint);
            } else if ("setpiece".equals(type)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(CREAM);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 4), paint);
            } else { // "sub" and anything Lane 1 adds later
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(TrequoTheme.TEXT_MUTED);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 3), paint);
            }
            if (i == selected) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(CREAM);
                c.drawCircle(x, midY, PremiumUi.dpFloat(getContext(), 9), paint);
            }
        }
        // Playhead at the current minute.
        float px = xForMs(positionMs);
        paint.setColor(CREAM);
        paint.setStyle(Paint.Style.FILL);
        c.drawRect(px - PremiumUi.dpFloat(getContext(), 1), PremiumUi.dpFloat(getContext(), 4), px + PremiumUi.dpFloat(getContext(), 1), getHeight() - PremiumUi.dpFloat(getContext(), 14), paint);
        c.drawCircle(px, PremiumUi.dpFloat(getContext(), 4), PremiumUi.dpFloat(getContext(), 3), paint);
        // Playhead minute, as a label on the visual.
        paint.setColor(CREAM);
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(String.valueOf(Math.max(0, positionMs / 60_000)) + "'",
                Math.max(pad + PremiumUi.dpFloat(getContext(), 8), Math.min(getWidth() - pad - PremiumUi.dpFloat(getContext(), 8), px)), PremiumUi.dpFloat(getContext(), 4) + PremiumUi.dpFloat(getContext(), 12), paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (ev.getAction() != MotionEvent.ACTION_DOWN) return false;
        int tappedMs = msForX(ev.getX());
        int best = -1;
        int bestGap = 4 * 60_000;
        for (int i = 0; i < events.size(); i++) {
            int gap = Math.abs(Math.max(0, events.get(i).minute) * 60_000 - tappedMs);
            if (gap < bestGap) { bestGap = gap; best = i; }
        }
        selected = best;
        invalidate();
        if (listener != null) listener.onEventTap(best, best >= 0 ? events.get(best) : null);
        performClick();
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    /** The events this view plots, in minute order; tap indices refer to this list. */
    List<SimEvent> plottedEvents() {
        return new ArrayList<>(events);
    }

    SimEvent eventAt(int index) {
        return index >= 0 && index < events.size() ? events.get(index) : null;
    }
}
