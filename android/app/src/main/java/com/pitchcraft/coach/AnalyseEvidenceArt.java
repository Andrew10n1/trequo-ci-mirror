package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Ruled-line pieces for the Analyse evidence log (mandate rows 1, 8, 20): thirds split, reading notes and event rows,
 * with no card boxes. Counts are only what the match log holds. Tokens from TrequoTheme only.
 */
final class AnalyseEvidenceArt {
    private AnalyseEvidenceArt() {
    }

    /** Thin split bar: share of logged events for us (accent) and the opponent in one third. Draws nothing when both are 0. */
    static final class Split extends View {
        private final int us;
        private final int opp;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        Split(Context c) { this(c, 0, 0); }

        Split(Context c, int us, int opp) {
            super(c);
            this.us = us;
            this.opp = opp;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(5 * getResources().getDisplayMetrics().density));
        }

        @Override
        protected void onDraw(Canvas cv) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(TrequoTheme.SURFACE_RAISED);
            cv.drawRect(0, 0, getWidth(), getHeight(), p);
            int total = us + opp;
            if (total == 0) return;
            float usW = getWidth() * us / (float) total;
            p.setColor(TrequoTheme.TEAM_HOME);
            cv.drawRect(0, 0, usW, getHeight(), p);
            p.setColor(TrequoTheme.TEAM_OPPONENT);
            cv.drawRect(usW, 0, getWidth(), getHeight(), p);
        }
    }

    /** One third: name, "Us n . Opp m" with serif counts, and the split bar. Same wording as the old readout. */
    static View thirdRow(Context c, String name, int us, int opp) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pv = TrequoTheme.space(c, 3);
        box.setPadding(0, pv, 0, pv);
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(TrequoUi.text(c, name, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView n = TrequoUi.text(c, "Us " + us + "  \u00b7  Opp " + opp, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
        n.setTypeface(TrequoType.display(c));
        top.addView(n, new LinearLayout.LayoutParams(-2, -2));
        box.addView(top);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = TrequoTheme.space(c, 2);
        box.addView(new Split(c, us, opp), lp);
        box.setContentDescription(name + ": us " + us + ", opponent " + opp);
        return box;
    }

    /** Plain paragraph line for notes and captions inside the ruled log. */
    static TextView line(Context c, String text, float sp, int color) {
        TextView t = TrequoUi.text(c, text, sp, color, false);
        t.setLineSpacing(0f, 1.15f);
        t.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
        return t;
    }

    /** One ruled event line: the label fills the row and the action sits at the right. Keeps the label view as given. */
    static View eventRow(Context c, TextView label, View action) {
        LinearLayout line = new LinearLayout(c);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(Math.round(56 * c.getResources().getDisplayMetrics().density));
        label.setTextColor(TrequoTheme.TEXT);
        line.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        line.addView(action, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(line);
        wrap.addView(AnalyseHubArt.rule(c));
        return wrap;
    }
}
