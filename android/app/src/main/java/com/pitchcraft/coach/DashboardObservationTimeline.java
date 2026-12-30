package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Visual guided observation for Analyse: a short sequence of the coach's timed logged events. Nodes sit by real
 * minute, not by pitch position; team colour is the fixed tactical token and a ring marks a logged goal. No cause,
 * player, opponent shape or event is invented, and untimed events are counted in the caption rather than placed.
 */
final class DashboardObservationTimeline extends View {
    static final class Moment {
        final int minute;
        final String team;
        final String type;
        final String zone;

        Moment(int minute, String team, String type, String zone) {
            this.minute = minute;
            this.team = team;
            this.type = type;
            this.zone = zone;
        }
    }

    /** Up to five last timed events, ordered by minute. Untimed events are never placed on the sequence. */
    static List<Moment> moments(JSONArray events) {
        List<Moment> out = new ArrayList<>();
        if (events == null) return out;
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            int minute = e.optInt("minute", 0);
            if (minute < 1) continue;
            out.add(new Moment(minute, e.optString("team"), e.optString("type"), e.optString("zone")));
        }
        Collections.sort(out, (a, b) -> Integer.compare(a.minute, b.minute));
        if (out.size() > 5) out = new ArrayList<>(out.subList(out.size() - 5, out.size()));
        return out;
    }

    private static String third(String zone) {
        int t = AnalyseHubArt.thirdOf(zone);
        return t == 0 ? "D" : t == 1 ? "M" : t == 2 ? "A" : "-";
    }

    private static String shortType(String type) {
        String t = type == null ? "" : type.trim();
        if (t.length() > 3) t = t.substring(0, 3);
        return t.toUpperCase(java.util.Locale.ROOT);
    }

    private final List<Moment> moments;
    private final int untimed;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
    DashboardObservationTimeline(Context c) { this(c, new org.json.JSONArray()); }

    DashboardObservationTimeline(Context c, JSONArray events) {
        super(c);
        this.moments = moments(events);
        int untimedCount = 0;
        if (events != null) for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e != null && e.optInt("minute", 0) < 1) untimedCount++;
        }
        this.untimed = untimedCount;
        StringBuilder spoken = new StringBuilder("Logged sequence. ");
        if (moments.isEmpty()) spoken.append("No timed events logged. ");
        for (Moment m : moments) {
            spoken.append(m.minute).append("' ").append(AnalysisReadout.teamLabel(m.team)).append(" ")
                    .append(m.type).append(" ").append(m.zone).append(". ");
        }
        if (untimed > 0) spoken.append(untimed).append(" event").append(untimed == 1 ? "" : "s").append(" without a minute. ");
        spoken.append("Placed by minute, not pitch position. No cause recorded.");
        setContentDescription(spoken.toString());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setTag("dashboard-observation-timeline");
    }

    private float sp(float v) { return v * getResources().getDisplayMetrics().scaledDensity; }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(PremiumUi.dpFloat(getContext(), 116)));
    }

    private final RectF drawScratchRect0 = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(TrequoTheme.SURFACE_DEEP);
        cv.drawRect(0, 0, w, h, fill);

        float y = PremiumUi.dpFloat(getContext(), 48), left = PremiumUi.dpFloat(getContext(), 20), right = w - PremiumUi.dpFloat(getContext(), 20);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1f, PremiumUi.dpFloat(getContext(), 1)));
        line.setColor(TrequoTheme.BORDER);
        cv.drawLine(left, y, right, y, line);

        text.setTypeface(TrequoType.display(getContext()));
        text.setTextSize(sp(14f));
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(TrequoTheme.TEXT);

        if (moments.isEmpty()) {
            line.setColor(TrequoTheme.TEXT_MUTED);
            cv.drawCircle(w / 2f, y, PremiumUi.dpFloat(getContext(), 6), line);
            text.setTypeface(android.graphics.Typeface.DEFAULT);
            text.setTextSize(sp(TrequoTheme.TEXT_BODY));
            text.setColor(TrequoTheme.TEXT_SECONDARY);
            cv.drawText("No timed events logged", w / 2f, y - PremiumUi.dpFloat(getContext(), 14), text);
        } else {
            float usable = right - left;
            for (int i = 0; i < moments.size(); i++) {
                Moment m = moments.get(i);
                float x = moments.size() == 1 ? w / 2f : left + usable * i / (moments.size() - 1);
                line.setColor(TrequoTheme.BORDER);
                cv.drawLine(x, y - PremiumUi.dpFloat(getContext(), 12), x, y + PremiumUi.dpFloat(getContext(), 12), line);
                fill.setColor("us".equals(m.team) ? TrequoTheme.TEAM_HOME : TrequoTheme.TEAM_OPPONENT);
                fill.setStyle(Paint.Style.FILL);
                drawScratchRect0.set(x - PremiumUi.dpFloat(getContext(), 5), y - PremiumUi.dpFloat(getContext(), 5), x + PremiumUi.dpFloat(getContext(), 5), y + PremiumUi.dpFloat(getContext(), 5));
                cv.drawRect(drawScratchRect0, fill);
                if ("Goal".equals(m.type)) {
                    line.setColor(TrequoTheme.TEXT);
                    line.setStrokeWidth(Math.max(1f, PremiumUi.dpFloat(getContext(), 1.5f)));
                    cv.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 9), line);
                }
                text.setTypeface(TrequoType.display(getContext()));
                text.setTextSize(sp(14f));
                text.setColor(TrequoTheme.TEXT);
                cv.drawText(m.minute + "'", x, y - PremiumUi.dpFloat(getContext(), 18), text);
                text.setTypeface(android.graphics.Typeface.DEFAULT);
                text.setTextSize(sp(TrequoTheme.TEXT_CAPTION));
                text.setColor(TrequoTheme.TEXT_SECONDARY);
                cv.drawText(shortType(m.type), x, y + PremiumUi.dpFloat(getContext(), 26), text);
                text.setColor(TrequoTheme.TEXT_MUTED);
                cv.drawText(third(m.zone), x, y + PremiumUi.dpFloat(getContext(), 40), text);
            }
        }

        text.setTypeface(android.graphics.Typeface.DEFAULT);
        text.setTextSize(sp(TrequoTheme.TEXT_CAPTION));
        text.setColor(TrequoTheme.TEXT_MUTED);
        text.setTextAlign(Paint.Align.LEFT);
        String caption = moments.size() + " timed \u00b7 by minute, not pitch position"
                + (untimed > 0 ? " \u00b7 " + untimed + " untimed" : "");
        cv.drawText(caption, PremiumUi.dpFloat(getContext(), 20), h - PremiumUi.dpFloat(getContext(), 10), text);
    }

    static View view(Context c, JSONArray events) {
        return new DashboardObservationTimeline(c, events);
    }
}
