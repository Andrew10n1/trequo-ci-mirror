package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.util.List;

/**
 * The event-data board: a pitch with the current logged event, a fading trail of the few events before it, and the
 * provider's freeze-frame players when the event has them. Drawing only; the steps come from
 * {@link EventBoardModel}. It never shows a player who was not recorded.
 */
final class EventBoardView extends View {
    static final int TRAIL = 5;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<EventBoardModel.Step> steps = java.util.Collections.emptyList();
    private int position;

    EventBoardView(Context context) {
        super(context);
        setContentDescription(getContext().getString(R.string.cd_event_board));
    }

    void setSteps(List<EventBoardModel.Step> steps) {
        this.steps = steps;
        position = 0;
        invalidate();
    }

    void setPosition(int p) {
        position = steps.isEmpty() ? 0 : Math.max(0, Math.min(steps.size() - 1, p));
        EventBoardModel.Step s = current();
        setContentDescription(s == null ? "Event board" : "Event board. " + s.clock() + " " + s.headline());
        invalidate();
    }

    EventBoardModel.Step current() {
        return steps.isEmpty() ? null : steps.get(position);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float[] r = TacticalPitch.fit(0, 0, getWidth(), getHeight());
        TacticalPitch.drawPitch(canvas, paint, r[0], r[1], r[2], r[3]);
        float mx = r[2] / TacticalPitch.LENGTH_M;
        float my = r[3] / TacticalPitch.WIDTH_M;
        float unit = Math.max(2f, r[2] / 105f);
        if (steps.isEmpty()) return;
        for (int i = Math.max(0, position - TRAIL); i < position; i++) {
            int fade = 40 + 120 * (i - (position - TRAIL) + 1) / (TRAIL + 1);
            drawStep(canvas, steps.get(i), r, mx, my, unit, fade, false);
        }
        EventBoardModel.Step cur = steps.get(position);
        for (EventBoardModel.Dot d : cur.freeze) {
            float x = r[0] + (float) d.x * mx;
            float y = r[1] + (float) d.y * my;
            boolean opponentOfActor = !d.actorTeam;
            boolean opponentColour = cur.home ? opponentOfActor : !opponentOfActor;
            TacticalPitch.drawPlayer(canvas, paint, x, y, unit * (d.keeper ? 1.9f : 1.6f), opponentColour, d.keeper ? "GK" : "");
        }
        drawStep(canvas, cur, r, mx, my, unit, 255, true);
    }

    private void drawStep(Canvas c, EventBoardModel.Step s, float[] r, float mx, float my, float unit, int alpha, boolean current) {
        int colour = s.home ? TrequoTheme.TEAM_HOME : TrequoTheme.TEAM_OPPONENT;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(current ? unit * 0.9f : unit * 0.5f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor((colour & PremiumUi.RGB_MASK) | (alpha << 24));
        float x1 = r[0] + (float) s.x * mx;
        float y1 = r[1] + (float) s.y * my;
        if (s.hasEnd()) {
            float x2 = r[0] + (float) s.endX * mx;
            float y2 = r[1] + (float) s.endY * my;
            c.drawLine(x1, y1, x2, y2, paint);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(x2, y2, unit * (current ? 1.2f : 0.8f), paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((colour & PremiumUi.RGB_MASK) | (alpha << 24));
        c.drawCircle(x1, y1, unit * (current ? 1.8f : 1.0f), paint);
        if (current) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(unit * 0.5f);
            paint.setColor(TrequoTheme.BALL);
            c.drawCircle(x1, y1, unit * 3f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
