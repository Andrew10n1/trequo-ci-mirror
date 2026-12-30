package com.pitchcraft.coach;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.IntConsumer;

/**
 * R9 closure B — Analyse/study presentation kit (12 Dec 2026).
 * Built only on R4 {@link PremiumUi} + R5 {@link PremiumShell}; no tokens
 * duplicated. Law: pitch canvas leads, headline + labels + numbers above
 * the fold, prose behind a tap (drawer), 56dp targets, no generic cards,
 * no mid-word breaks (labels wrap whole or ellipsise at a word edge via
 * max-lines + END). Logic/data/honesty copy are callers'; this class only
 * changes how they are presented. Content descriptions are preserved by
 * callers and mirrored here where a control replaces a stock widget.
 */
final class AnalyseStage {
    private AnalyseStage() { }

    // ---- pure helpers (unit-tested) ----

    /** First {@code maxWords} words, whole words only; "" for null/blank. */
    static String shortLabel(String s, int maxWords) {
        if (s == null || maxWords <= 0) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        if (t.isEmpty()) return "";
        String[] w = t.split(" ");
        if (w.length <= maxWords) return t;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < maxWords; i++) { if (i > 0) b.append(' '); b.append(w[i]); }
        return b.toString();
    }

    /** One caption line: at most 12 words (PremiumUi caption budget). */
    static String caption(String s) { return shortLabel(s, 12); }

    /** Drawer header label: at most 6 words (PremiumUi label budget). */
    static String drawerLabel(String s) { return shortLabel(s, 6); }

    static boolean isShareLabel(String s) {
        return s != null && s.toLowerCase(java.util.Locale.ROOT).contains("share");
    }

    // ---- scaffolding ----


    private static GradientDrawable plate(Context c, int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1) / 2), stroke);
        return g;
    }

    /** No mid-word breaks: wrap whole words, ellipsise only past 2 lines. */
    static TextView noBreak(TextView t, int maxLines) {
        t.setMaxLines(maxLines);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        return t;
    }

    static LinearLayout masthead(Context c, String kick, String headline) {
        return PremiumUi.masthead(c, kick, headline);
    }

    static LinearLayout section(Context c, String number, String title) {
        return PremiumUi.sectionHead(c, number, title);
    }

    /** Pitch/timeline canvas in the premium mount; caption rationed to one line. */
    static LinearLayout pitch(Context c, View canvas, String captionText) {
        return PremiumUi.pitchMount(c, canvas, caption(captionText));
    }

    static LinearLayout stats(Context c, String[][] pairs) {
        return PremiumUi.statRow(c, pairs);
    }

    static LinearLayout state(Context c, String kind, String headline, String captionText,
                              String actionLabel, Runnable action) {
        return PremiumShell.stateScreen(c, kind, headline, captionText, actionLabel, action);
    }

    // ---- controls: 56dp, icon-first labels, whole-word wrap ----

    static TextView action(Context c, String label, boolean primary, Runnable run) {
        TextView t = TrequoUi.text(c, label, PremiumUi.BODY_SP,
                primary ? PremiumUi.DEEP : TrequoTheme.TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        t.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 12), PremiumUi.dp(c, 16), PremiumUi.dp(c, 12));
        t.setBackground(plate(c, primary ? PremiumUi.GOLD : PremiumUi.RAISED,
                PremiumUi.RADIUS_SMALL_DP, primary ? 0 : PremiumUi.HAIRLINE));
        t.setClickable(true);
        TrequoA11y.buttonRole(t);
        t.setFocusable(true);
        t.setContentDescription(label);
        noBreak(t, 2);
        if (run != null) t.setOnClickListener(v -> run.run());
        return t;
    }

    /** Share/clip entry point: same intent/callback, broadcast-plate styling. */
    static TextView shareEntry(Context c, String label, Runnable run) {
        TextView t = action(c, "\u2197  " + label, false, run);
        t.setContentDescription(label);
        return t;
    }

    static TextView chip(Context c, String label, boolean selected, int accent, Runnable run) {
        TextView t = TrequoUi.text(c, label, PremiumUi.BODY_SP,
                selected ? PremiumUi.DEEP : TrequoTheme.TEXT_SECONDARY, selected);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        t.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 12), PremiumUi.dp(c, 16), PremiumUi.dp(c, 12));
        t.setBackground(plate(c, selected ? accent : PremiumUi.RAISED,
                PremiumUi.RADIUS_SMALL_DP, selected ? 0 : accent));
        t.setClickable(true);
        TrequoA11y.buttonRole(t);
        t.setFocusable(true);
        t.setContentDescription(label);
        noBreak(t, 1);
        if (run != null) t.setOnClickListener(v -> run.run());
        return t;
    }

    // ---- prose drawer: explanation behind one tap ----

    static LinearLayout drawer(Context c, String label, View prose) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView head = TrequoUi.text(c, drawerLabel(label) + "  \u25b8",
                PremiumUi.LABEL_SP, PremiumUi.GOLD, true);
        head.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        head.setContentDescription(label);
        noBreak(head, 2);
        if (prose != null) prose.setVisibility(View.GONE);
        head.setOnClickListener(v -> {
            if (prose == null) return;
            boolean open = prose.getVisibility() == View.VISIBLE;
            prose.setVisibility(open ? View.GONE : View.VISIBLE);
            head.setText(head.getContext().getString(R.string.ui_disclosure_label,
                    drawerLabel(label), open ? "\u25b8" : "\u25be"));
        });
        box.addView(head, new LinearLayout.LayoutParams(-1, -2));
        if (prose != null) box.addView(prose, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    static LinearLayout drawerText(Context c, String label, String prose) {
        TextView body = TrequoUi.text(c, prose == null ? "" : prose,
                PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        body.setLineSpacing(0f, 1.2f);
        body.setPadding(0, PremiumUi.dp(c, 4), 0, PremiumUi.dp(c, 12));
        return drawer(c, label, body);
    }

    // ---- sheets / banner (PremiumShell builders; stock dialogs & Toasts gone) ----

    static void confirm(Activity a, String headline, String captionText,
                        String confirmLabel, String cancelLabel, Runnable onConfirm) {
        PremiumShell.confirm(a, headline, captionText, confirmLabel, cancelLabel, onConfirm).show();
    }

    /** Input sheet: caller reads {@code input} inside {@code onConfirm}. */
    static void inputSheet(Activity a, String headline, View input,
                           String confirmLabel, String cancelLabel, Runnable onConfirm) {
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(input, new LinearLayout.LayoutParams(-1, -2));
        final Dialog[] holder = new Dialog[1];
        View ok = action(a, confirmLabel, true, () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onConfirm != null) onConfirm.run();
        });
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(-1, -2);
        okLp.topMargin = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
        content.addView(ok, okLp);
        View cancel = action(a, cancelLabel == null ? "Cancel" : cancelLabel, false,
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(-1, -2);
        cLp.topMargin = PremiumUi.dp(a, 10);
        content.addView(cancel, cLp);
        Dialog d = PremiumShell.sheet(a, headline, content);
        holder[0] = d;
        d.show();
    }

    /** Choice sheet: 56dp ruled rows, same index contract as setItems. */
    static void listSheet(Activity a, String headline, String[] items, IntConsumer pick) {
        LinearLayout rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < items.length; i++) {
            final int index = i;
            TextView row = TrequoUi.text(a, items[i], PremiumUi.BODY_SP, TrequoTheme.TEXT, false);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
            row.setPadding(PremiumUi.dp(a, 4), PremiumUi.dp(a, 12), PremiumUi.dp(a, 4), PremiumUi.dp(a, 12));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setContentDescription(items[i]);
            noBreak(row, 2);
            row.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                if (pick != null) pick.accept(index);
            });
            rows.addView(row, new LinearLayout.LayoutParams(-1, -2));
            View rule = new View(a);
            rule.setBackgroundColor(PremiumUi.HAIRLINE);
            rows.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(rows);
        Dialog d = PremiumShell.sheet(a, headline, scroll);
        holder[0] = d;
        d.show();
    }

    /** In-app banner instead of a system Toast; same message, same beat.
     *  Delegates to the one banner surface (ActivityStage.banner), which
     *  prefers the shell banner host and announces for TalkBack. */
    static void notify(Activity a, String message) {
        ActivityStage.banner(a, message);
    }

    // ---- canvas dressing for pitch/timeline Views (drawn, not carded) ----

    /**
     * Largest text size at or below {@code start}, and no smaller than {@code min}, that keeps
     * {@code s} inside {@code maxW}. A pitch-diagram caption must never draw over its neighbour:
     * at a 2.0x font scale "DEFENSIVE"/"MIDDLE"/"ATTACKING" ran into each other.
     */
    static float fitText(Paint p, String s, float maxW, float start, float min) {
        float size = start;
        p.setTextSize(size);
        while (size > min && p.measureText(s) > maxW) {
            size = Math.max(min, size - Math.max(0.5f, size * 0.06f));
            p.setTextSize(size);
        }
        return size;
    }

    /** Gold hairline frame + corner ticks over a pitch canvas. Decorative. */
    static void canvasFrame(Canvas cv, float w, float h, float density) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, density));
        p.setColor(PremiumUi.GOLD);
        p.setAlpha(140);
        float inset = density * 2f;
        cv.drawRoundRect(new RectF(inset, inset, w - inset, h - inset),
                density * PremiumUi.RADIUS_SMALL_DP, density * PremiumUi.RADIUS_SMALL_DP, p);
        p.setAlpha(255);
        float tick = density * 18f;
        cv.drawLine(inset, inset + tick, inset, inset, p);
        cv.drawLine(inset, inset, inset + tick, inset, p);
        cv.drawLine(w - inset - tick, h - inset, w - inset, h - inset, p);
        cv.drawLine(w - inset, h - inset, w - inset, h - inset - tick, p);
    }

    /** Broadcast label paint: tracked-look gold, never below 11sp equivalent. */
    static Paint labelPaint(float density, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setTextSize(Math.max(11f, PremiumUi.LABEL_SP) * density);
        p.setFakeBoldText(true);
        return p;
    }
}
