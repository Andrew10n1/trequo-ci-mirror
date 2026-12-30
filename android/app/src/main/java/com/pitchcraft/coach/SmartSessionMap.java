package com.pitchcraft.coach;

/* Compact visual timeline for the Create workshop (2026-11-29). Replaces a wall
   of text cards with one accurate, scannable strip drawn from the generated plan.
   Every block is an existing step; no invented minutes, drill or outcome. */

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

final class SmartSessionMap {

    private final TimelineView view;
    private final int blocks;
    private final int minutes;

    private SmartSessionMap(Context c, SessionDesignEngine.Plan plan) {
        this.view = new TimelineView(c, plan);
        this.blocks = plan == null ? 0 : plan.steps.size();
        int sum = 0;
        if (plan != null) for (SessionDesignEngine.Step s : plan.steps) sum += s.minutes;
        this.minutes = sum;
    }

    static SmartSessionMap from(Context c, SessionDesignEngine.Plan plan) { return new SmartSessionMap(c, plan); }

    View view() { return view; }
    int blockCount() { return blocks; }
    int minutes() { return minutes; }

    private static final class TimelineView extends View {
        private final SessionDesignEngine.Plan plan;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();

        TimelineView(Context c, SessionDesignEngine.Plan plan) {
            super(c);
            this.plan = plan;
            paint.setTypeface(TrequoType.display(c));
            setMinimumHeight(PremiumUi.dp(c, 92));
            setContentDescription(description());
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            setMeasuredDimension(View.MeasureSpec.getSize(wSpec), PremiumUi.dp(getContext(), 104));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int count = plan == null ? 0 : plan.steps.size();
            int total = 0;
            if (plan != null) for (SessionDesignEngine.Step s : plan.steps) total += Math.max(1, s.minutes);
            if (count == 0 || total == 0) {
                paint.setColor(TrequoTheme.TEXT_MUTED);
                paint.setTextSize(sp(getContext(), 12));
                canvas.drawText("No plan yet", PremiumUi.dp(getContext(), 8), PremiumUi.dp(getContext(), 28), paint);
                return;
            }
            float left = PremiumUi.dp(getContext(), 8), right = getWidth() - PremiumUi.dp(getContext(), 8);
            float top = PremiumUi.dp(getContext(), 24), bottom = PremiumUi.dp(getContext(), 70);
            float gap = PremiumUi.dp(getContext(), 3);
            // Widths are proportional to minutes, as on the session rail —
            // equal widths made a 5-minute warm-up look as long as the game.
            float span = right - left - gap * (count - 1);
            float x = left;
            for (int i = 0; i < count; i++) {
                SessionDesignEngine.Step s = plan.steps.get(i);
                float width = span * Math.max(1, s.minutes) / (float) total;
                bounds.set(x, top, x + width, bottom);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(kindColor(s.kind));
                canvas.drawRoundRect(bounds, PremiumUi.dp(getContext(), 6), PremiumUi.dp(getContext(), 6), paint);
                paint.setColor(TrequoTheme.BG);
                paint.setTextSize(sp(getContext(), 11));
                paint.setTextAlign(Paint.Align.CENTER);
                String label = String.valueOf(i + 1);
                canvas.drawText(label, bounds.centerX(), bounds.centerY() + PremiumUi.dp(getContext(), 4), paint);
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setColor(TrequoTheme.TEXT_MUTED);
                paint.setTextSize(sp(getContext(), 11));
                // A narrow block shows no minutes label rather than one that
                // spills into its neighbour.
                String minsLabel = s.minutes + "m";
                if (paint.measureText(minsLabel) + PremiumUi.dp(getContext(), 4) <= width) {
                    canvas.drawText(minsLabel, x, bottom + PremiumUi.dp(getContext(), 14), paint);
                }
                x += width + gap;
            }
            paint.setColor(TrequoTheme.TEXT_SECONDARY);
            paint.setTextSize(sp(getContext(), 12));
            // Signature: the one key value — the total minutes — is gold.
            float hx = PremiumUi.dp(getContext(), 8);
            float hy = PremiumUi.dp(getContext(), 12);
            String headA = "SESSION FLOW · ";
            canvas.drawText(headA, hx, hy, paint);
            hx += paint.measureText(headA);
            paint.setColor(TrequoTokens.GOLD);
            String headB = total + " min";
            canvas.drawText(headB, hx, hy, paint);
            hx += paint.measureText(headB);
            paint.setColor(TrequoTheme.TEXT_SECONDARY);
            canvas.drawText(" · " + count + " steps", hx, hy, paint);
        }

        /**
         * A quiet light strip on the dark page; gold marks exactly one step: the game form, the
         * decision the session is for. Block kind is not a status, so
         * success/warning/info colours there looked like alerts; lightness
         * still separates warm-up from main work, and the number inside stays
         * legible on every step. (T5, purple redesign, 4 Dec 2026: the old
         * cream fills now read the TrequoTheme text tokens, gold reads
         * TrequoTokens.GOLD; the pitch numeral stays BG, dark on light.)
         */
        private static int kindColor(String kind) {
            if (kind == null) return TrequoTheme.TEXT_SECONDARY;
            if ("game".equals(kind) || "replay".equals(kind) || "freeplay".equals(kind)) return TrequoTokens.GOLD;
            if ("warmup".equals(kind)) return TrequoTheme.TEXT_SECONDARY;
            if ("empty".equals(kind)) return TrequoTheme.TEXT_MUTED;
            return TrequoTheme.TEXT;
        }

        private String description() {
            if (plan == null) return "No session plan yet.";
            StringBuilder b = new StringBuilder("Session timeline: ");
            for (int i = 0; i < plan.steps.size(); i++) {
                SessionDesignEngine.Step s = plan.steps.get(i);
                if (i > 0) b.append(", ");
                b.append(i + 1).append(". ").append(s.name).append(" ").append(s.minutes).append(" minutes");
            }
            return b.toString();
        }
    }


    private static float sp(Context c, float value) {
        return value * c.getResources().getDisplayMetrics().scaledDensity;
    }
}
