package com.pitchcraft.coach;

// R9 closure B (12 Dec 2026): presentation rebuilt on PremiumUi/PremiumShell via AnalyseStage; logic/data/honesty unchanged.

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;import org.json.JSONObject;

/**
 * Art direction for the Analyse hub (mandate rows 1, 4, 20): one large tactical focal visual, an area coverage strip and
 * a ruled workspace index instead of stacked cards. Draws only what the match log holds: events carry a pitch third, not
 * coordinates, so the pitch shows one unit mark per logged event inside its third. Tokens come from TrequoTheme only.
 */
final class AnalyseHubArt {
    private AnalyseHubArt() {
    }

    /** One tappable line in the workspace index. */
    static final class Item {
        final String number;
        final String title;
        final String caption;
        final Runnable action;

        Item(String number, String title, String caption, Runnable action) {
            this.number = number;
            this.title = title;
            this.caption = caption;
            this.action = action;
        }
    }

    static int thirdOf(String zone) {
        if (zone == null) return -1;
        String z = zone.toLowerCase(java.util.Locale.ROOT);
        if (z.startsWith("defensive")) return 0;
        if (z.startsWith("middle")) return 1;
        if (z.startsWith("attacking")) return 2;
        return -1;
    }

    /** Counts [third][0 = us, 1 = opponent] and [third][2] = goals, plus unplaced events in [3][0]. */
    static int[][] tally(JSONArray events) {
        int[][] t = new int[4][3];
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            int third = thirdOf(e.optString("zone"));
            if (third < 0) {
                t[3][0]++;
                continue;
            }
            t[third]["us".equals(e.optString("team")) ? 0 : 1]++;
            if ("Goal".equals(e.optString("type"))) t[third][2]++;
        }
        return t;
    }

    static String summary(JSONArray events) {
        int[][] t = tally(events);
        String[] names = {"defensive third", "middle third", "attacking third"};
        StringBuilder sb = new StringBuilder("Match pitch map. ");
        for (int i = 0; i < 3; i++) sb.append(names[i]).append(": ").append(t[i][0]).append(" for us, ").append(t[i][1]).append(" for the opponent. ");
        if (t[3][0] > 0) sb.append(t[3][0]).append(" events have no pitch third.");
        return sb.toString();
    }

    /** Kicker, serif title and one line of context. */
    static LinearLayout header(Context c, String kicker, String title, String dek) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, TrequoTheme.space(c, 3), 0, TrequoTheme.space(c, 4));
        TextView k = PremiumUi.kicker(c, kicker);
        box.addView(k);
        TextView t = TrequoUi.text(c, title, PremiumUi.DISPLAY_SP, TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.display(c));
        t.setIncludeFontPadding(false);
        t.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
        box.addView(t);
        if (dek != null && !dek.isEmpty()) box.addView(AnalyseStage.drawerText(c, "About this", dek));
        return box;
    }

    /** Small uppercase label above a group, with a hairline rule underneath. */
    static LinearLayout groupHeader(Context c, String label) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, TrequoTheme.space(c, 5), 0, 0);
        TextView t = PremiumUi.kicker(c, label);
        // Section headers carry a data-driven suffix ("SKILLGATE LADDER · <lesson>").
        // They wrap rather than ellipsize: a truncated header reads as a broken label.
        t.setSingleLine(false);
        t.setMaxLines(4);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(0, 0, 0, TrequoTheme.space(c, 2));
        box.addView(t);
        box.addView(rule(c));
        return box;
    }

    static View rule(Context c) {
        View v = new View(c);
        v.setBackgroundColor(PremiumUi.HAIRLINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(c.getResources().getDisplayMetrics().density))));
        return v;
    }

    /** One ruled row: serif number, title, caption, arrow. At least 56dp high, grows with font scale. */
    static View row(Context c, Item item) {
        LinearLayout line = new LinearLayout(c);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        int pv = TrequoTheme.space(c, 3);
        line.setPadding(0, pv, 0, pv);
        line.setMinimumHeight(Math.round(PremiumUi.TOUCH_DP * c.getResources().getDisplayMetrics().density));
        TextView n = TrequoUi.text(c, item.number, PremiumUi.NUMERAL_SP, PremiumUi.GOLD, true);
        n.setTypeface(TrequoType.display(c));
        n.setIncludeFontPadding(false);
        line.addView(n, new LinearLayout.LayoutParams(TrequoTheme.space(c, 6) + TrequoTheme.space(c, 3), -2));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = TrequoUi.text(c, item.title, PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        titleView.setTypeface(TrequoType.display(c));
        words.addView(AnalyseStage.noBreak(titleView, 2));
        TextView cap = TrequoUi.text(c, AnalyseStage.caption(item.caption), PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        cap.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        cap.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        words.addView(cap);
        line.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView go = TrequoUi.text(c, "\u2192", PremiumUi.TITLE_SP, PremiumUi.GOLD, true);
        go.setPadding(TrequoTheme.space(c, 3), 0, 0, 0);
        line.addView(go, new LinearLayout.LayoutParams(-2, -2));
        line.setBackground(TrequoUi.withStates(TrequoUi.fill(c, Color.TRANSPARENT, 0, 0, 0)));
        line.setClickable(true);
        TrequoA11y.buttonRole(line);
        line.setFocusable(true);
        line.setContentDescription(item.title + ". " + item.caption);
        line.setOnClickListener(v -> item.action.run());
        return line;
    }

    /** A group: label, rule, rows separated by hairlines. No card behind it. */
    static LinearLayout group(Context c, String label, Item... items) {
        LinearLayout card = TrequoUi.card(c, TrequoUi.CardSize.STANDARD);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(groupHeader(c, label));
        for (int i = 0; i < items.length; i++) {
            if (i > 0) box.addView(rule(c));
            box.addView(row(c, items[i]));
        }
        box.addView(rule(c));
        card.addView(box, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = TrequoTheme.space(c, 3);
        lp.bottomMargin = TrequoTheme.space(c, 3);
        card.setLayoutParams(lp);
        return card;
    }


    /** Seventeen small cells, one per analysis area: filled = logged evidence, outline = your judgement only, empty = not recorded. */
    static final class CoverageStrip extends View {
        private final String[] labels;
        private final String[] states;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        CoverageStrip(Context c) { this(c, new String[0], new String[0], () -> { }); }

        CoverageStrip(Context c, String[] labels, String[] states, Runnable open) {
            super(c);
            this.labels = labels;
            this.states = states;
            StringBuilder sb = new StringBuilder("Coverage of the analysis areas. ");
            for (int i = 0; i < labels.length; i++) sb.append(i + 1).append(' ').append(labels[i]).append(": ").append(states[i]).append(". ");
            setContentDescription(sb.toString());
            setClickable(true);
            TrequoA11y.buttonRole(this);
            setFocusable(true);
            setOnClickListener(v -> open.run());
        }

        static int kind(String state) {
            String s = state == null ? "" : state.toLowerCase(java.util.Locale.ROOT);
            if (s.startsWith("logged")) return 2;
            if (s.startsWith("your")) return 1;
            return 0;
        }

        @Override
        protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            float d = getResources().getDisplayMetrics().density;
            float scale = getResources().getConfiguration().fontScale;
            setMeasuredDimension(width, Math.round(Math.max(48 * d, 40 * d * scale)));
        }

        private final RectF drawScratch_r = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas cv) {
            int n = labels.length;
            if (n == 0) return;
            float d = getResources().getDisplayMetrics().density;
            float gap = 3 * d;
            float cell = (getWidth() - gap * (n - 1)) / n;
            float cellH = getHeight() * 0.62f;
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(Math.min(cell * 0.62f, TrequoTheme.TEXT_CAPTION * getResources().getDisplayMetrics().scaledDensity));
            for (int i = 0; i < n; i++) {
                float x = i * (cell + gap);
                RectF r = drawScratch_r; r.set(x, 0, x + cell, cellH);
                int k = kind(states[i]);
                p.setStyle(Paint.Style.FILL);
                p.setColor(k == 2 ? TrequoTheme.accent() : TrequoTheme.SURFACE);
                cv.drawRect(r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, d));
                p.setColor(k == 0 ? TrequoTheme.BORDER : TrequoTheme.accent());
                cv.drawRect(r, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(k == 2 ? TrequoTheme.onAccent() : (k == 1 ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED));
                p.setTypeface(Typeface.DEFAULT_BOLD);
                cv.drawText(String.valueOf(i + 1), r.centerX(), r.centerY() + p.getTextSize() * 0.35f, p);
            }
        
        AnalyseStage.canvasFrame(cv, getWidth(), getHeight(), getResources().getDisplayMetrics().density);
    }
    }
}
