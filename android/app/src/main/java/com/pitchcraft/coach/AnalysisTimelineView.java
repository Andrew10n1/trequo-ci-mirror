package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Timeline of the logged Match Study events by minute (2026-11-26, Instinct). Implemented, not compiled or run, no pixels seen.
 * Top lane is us, bottom lane is the opponent, in the fixed tactical colours (never the user accent). Goals are drawn larger.
 * It plots only what was logged, so a gap means not logged. Events on the same minute stack vertically within their lane.
 */
final class AnalysisTimelineView extends View {
    private final JSONArray events;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[][] drawScratch_stack;

    private final android.view.accessibility.AccessibilityNodeProvider a11yProvider;

    /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
    AnalysisTimelineView(Context c) { this(c, new org.json.JSONArray()); }

    AnalysisTimelineView(Context context, JSONArray events) {
        super(context);
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        this.events = events == null ? new JSONArray() : events;
        int us = 0, them = 0, goals = 0;
        int maxMinute = 90;
        for (int i = 0; i < this.events.length(); i++) {
            JSONObject e = this.events.optJSONObject(i);
            if (e == null) continue;
            maxMinute = Math.max(maxMinute, e.optInt("minute"));
            if ("us".equals(e.optString("team"))) us++; else them++;
            if ("Goal".equals(e.optString("type"))) goals++;
        }
        drawScratch_stack = new int[2][maxMinute + 16];
        setContentDescription("Timeline of " + (us + them) + " logged events by minute: " + us + " by us, " + them
                + " by the opponent, " + goals + " goals. Only logged events are shown.");
    }

    @Override
    public android.view.accessibility.AccessibilityNodeProvider
            getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    private java.util.List<CompositeA11y.Item> a11yItems() {
        java.util.List<CompositeA11y.Item> out = new java.util.ArrayList<>();
        float w = Math.max(1f, getWidth()), h = Math.max(1f, getHeight());
        float left = PremiumUi.dpFloat(getContext(), 8), right = w - PremiumUi.dpFloat(getContext(), 8);
        float half = PremiumUi.dpFloat(getContext(), 24);
        int maxMinute = 90;
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e != null) maxMinute = Math.max(maxMinute, e.optInt("minute"));
        }
        maxMinute = Math.max(15, ((maxMinute + 14) / 15) * 15);
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            int minute = e.optInt("minute");
            float x = left + (minute / (float) maxMinute) * (right - left);
            boolean ours = "us".equals(e.optString("team"));
            float y = ours ? PremiumUi.dpFloat(getContext(), 26) : h - PremiumUi.dpFloat(getContext(), 44);
            String type = e.optString("type", "Event");
            out.add(CompositeA11y.Item.text(
                    type + (ours ? " for us" : " for the opponent")
                            + ", minute " + minute,
                    CompositeA11y.around(x, y, half)));
        }
        return out;
    }

    static float scaleOf(Context c) {
        return Math.max(1f, Math.min(1.3f, c.getResources().getConfiguration().fontScale));
    }

    /** Height in px: 120 dp at 1x, the axis band grows with the font scale. */
    static int heightPx(Context c) {
        float d = c.getResources().getDisplayMetrics().density;
        return Math.round((102 + 18 * scaleOf(c)) * d);
    }


    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float left = PremiumUi.dpFloat(getContext(), 8), right = w - PremiumUi.dpFloat(getContext(), 8), axisY = h - PremiumUi.dpFloat(getContext(), 18) * scaleOf(getContext());
        float laneUs = PremiumUi.dpFloat(getContext(), 26), laneThem = axisY - PremiumUi.dpFloat(getContext(), 26);
        int maxMinute = 90;
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e != null) maxMinute = Math.max(maxMinute, e.optInt("minute"));
        }
        maxMinute = ((maxMinute + 14) / 15) * 15;
        paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
        // Tabular minute labels: the FM data-table numeral language, on the timeline axis.
        paint.setTypeface(Typeface.MONOSPACE);
        paint.setTextSize(PremiumUi.dpFloat(getContext(), 10) * scaleOf(getContext()));
        int steps = maxMinute / 15;
        float labelBase = h - PremiumUi.dpFloat(getContext(), 4) * scaleOf(getContext());
        float gap = PremiumUi.dpFloat(getContext(), 6);
        float lastLeft = Float.MAX_VALUE;
        // Draw gridlines first, then labels from the right edge back so the last label wins and no two labels touch.
        for (int k = 0; k <= steps; k++) {
            float x = left + (right - left) * (k * 15) / maxMinute;
            paint.setColor(TrequoTheme.BORDER);
            canvas.drawLine(x, PremiumUi.dpFloat(getContext(), 6), x, axisY, paint);
        }
        paint.setColor(TrequoTheme.TEXT_MUTED);
        for (int k = steps; k >= 0; k--) {
            int m = k * 15;
            float x = left + (right - left) * m / maxMinute;
            String t = m + "'";
            float tw = paint.measureText(t);
            float l = k == 0 ? x : k == steps ? x - tw : x - tw / 2f;
            if (k != steps && l + tw + gap > lastLeft) continue;
            paint.setTextAlign(k == 0 ? Paint.Align.LEFT : k == steps ? Paint.Align.RIGHT : Paint.Align.CENTER);
            canvas.drawText(t, x, labelBase, paint);
            lastLeft = l;
        }
        paint.setColor(TrequoTheme.BORDER);
        canvas.drawLine(left, axisY, right, axisY, paint);
        int[][] stack = drawScratch_stack;
        java.util.Arrays.fill(stack[0], 0, maxMinute + 1, 0);
        java.util.Arrays.fill(stack[1], 0, maxMinute + 1, 0);
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            boolean ours = "us".equals(e.optString("team"));
            int minute = Math.max(0, Math.min(maxMinute, e.optInt("minute")));
            int lane = ours ? 0 : 1;
            int level = stack[lane][minute]++;
            float x = left + (right - left) * minute / maxMinute;
            float y = (ours ? laneUs : laneThem) + (ours ? 1 : -1) * Math.min(level, 5) * PremiumUi.dpFloat(getContext(), 6);
            boolean goal = "Goal".equals(e.optString("type"));
            int colour = ours ? TrequoTheme.TEAM_HOME : TrequoTheme.TEAM_OPPONENT;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(colour);
            canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), goal ? 7 : 4), paint);
            if (goal) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(TrequoTheme.BALL);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 7), paint);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }
}
