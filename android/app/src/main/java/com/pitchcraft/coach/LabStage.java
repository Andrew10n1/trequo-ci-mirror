package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * R8 lab/tool stage system (12 Dec 2026) — complete-redesign presentation
 * for the surfaces R1–R4 did not touch: guided analysis, coding desk,
 * pro-tagging, masterclasses, mentor, viva, calibration, data-depth,
 * collections. Built on R4 {@link PremiumUi} tokens; presentation only.
 *
 * <p>Owner bar: premium, expensive, immersive, visually stunning.
 * Text-heavy/basic fails. Every lab opens as a broadcast/editorial stage:
 * masthead hero, 1→2→3 stage rail, pitch/timeline/ladder/curve graphic
 * first, explanation behind a drawer, honesty label one line beside the
 * graphic it qualifies. Logic, data and labels are never removed.
 */
final class LabStage {

    private LabStage() {
    }

    static final String[] STAGE_LABELS = {"1 · GUIDED", "2 · SOLO", "3 · FEEDBACK"};

    // ---- Pure helpers (unit-tested) ----

    static int clampStage(int stage) {
        return Math.max(0, Math.min(2, stage));
    }

    /** Bar height share for a 0..100 value; NaN/out-of-range never lies. */
    static float barShare(float value) {
        if (Float.isNaN(value)) return 0f;
        return Math.max(0f, Math.min(1f, value / 100f));
    }

    static int reachedCount(int reached, int total) {
        if (total <= 0) return 0;
        return Math.max(0, Math.min(total, reached));
    }

    // ---- Components ----


    private static GradientDrawable plate(Context c, int fill, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(PremiumUi.dp(c, radius));
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1) / 2), stroke);
        return g;
    }

    private static TextView text(Context c, String s, float sp, int color, boolean bold) {
        return TrequoUi.text(c, s, sp, color, bold);
    }

    /** Broadcast hero: masthead + one rationed subline. No paragraph. */
    static LinearLayout hero(Context c, String kicker, String headline, String subline) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(PremiumUi.masthead(c, kicker, headline));
        if (subline != null && !subline.isEmpty()) {
            TextView sub = text(c, subline, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = -PremiumUi.dp(c, 12);
            lp.bottomMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
            box.addView(sub, lp);
        }
        box.setContentDescription(headline + (subline == null ? "" : ". " + subline));
        return box;
    }

    /** The learning model as a graphic: three nodes, gold where you stand. */
    static LinearLayout stageRail(Context c, int stage) {
        int active = clampStage(stage);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(c, 4), 0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        for (int i = 0; i < 3; i++) {
            if (i > 0) {
                View line = new View(c);
                line.setBackgroundColor(i <= active ? PremiumUi.GOLD : PremiumUi.HAIRLINE);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 2), 1f);
                lp.leftMargin = PremiumUi.dp(c, 8);
                lp.rightMargin = PremiumUi.dp(c, 8);
                row.addView(line, lp);
            }
            TextView node = text(c, STAGE_LABELS[i], PremiumUi.LABEL_SP,
                    i == active ? PremiumUi.GOLD : TrequoTheme.TEXT_MUTED, true);
            node.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            node.setGravity(Gravity.CENTER);
            node.setPadding(PremiumUi.dp(c, 10), PremiumUi.dp(c, 8), PremiumUi.dp(c, 10), PremiumUi.dp(c, 8));
            node.setBackground(plate(c, i == active ? PremiumUi.RAISED : PremiumUi.DEEP,
                    PremiumUi.RADIUS_SMALL_DP, i == active ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
            row.addView(node);
        }
        row.setContentDescription("Stage " + STAGE_LABELS[active]);
        return row;
    }

    /** Match timeline as a rail of moment labels; active moment gold. */
    static LinearLayout timelineRail(Context c, String[] labels, int active) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        View track = new View(c);
        track.setBackgroundColor(PremiumUi.HAIRLINE);
        box.addView(track, new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, 2)));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            TextView t = text(c, labels[i], PremiumUi.LABEL_SP,
                    i == active ? PremiumUi.GOLD : TrequoTheme.TEXT_MUTED, true);
            t.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            t.setGravity(Gravity.CENTER);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = PremiumUi.dp(c, 8);
        box.addView(row, rp);
        box.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        return box;
    }

    /** Depth ladder: ascending steps, reached steps gold-filled. */
    static LinearLayout ladderSteps(Context c, String[] labels, int reached) {
        int done = reachedCount(reached, labels.length);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        for (int i = labels.length - 1; i >= 0; i--) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            View step = new View(c);
            step.setBackground(plate(c, i < done ? PremiumUi.GOLD : PremiumUi.RAISED,
                    PremiumUi.RADIUS_SMALL_DP, PremiumUi.HAIRLINE));
            float w = 0.35f + 0.65f * (i + 1) / Math.max(1, labels.length);
            TextView t = text(c, labels[i], PremiumUi.LABEL_SP,
                    i < done ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED, true);
            t.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            if (labels[i].length() > 16) {
                // Long label: full-width line above its bar. Beside the widest bar it only got ~29% of the row and wrapped
                // into a cramped column (Data depth ladder on Study).
                row.setOrientation(LinearLayout.VERTICAL);
                row.setGravity(Gravity.START);
                row.addView(t, new LinearLayout.LayoutParams(-1, -2));
                LinearLayout bar = new LinearLayout(c);
                bar.addView(step, new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 14), w));
                bar.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f - w));
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
                bp.topMargin = PremiumUi.dp(c, 4);
                row.addView(bar, bp);
            } else {
                row.addView(step, new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 14), w));
                LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f - w + 0.4f);
                tp.leftMargin = PremiumUi.dp(c, 12);
                row.addView(t, tp);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = PremiumUi.dp(c, 6);
            box.addView(row, rp);
        }
        box.setContentDescription(done + " of " + labels.length + " levels reached");
        return box;
    }

    /**
     * Calibration curve as paired bars: gold predicted, cream actual.
     * The gap is the lesson; one caption line carries n/honesty.
     */
    static LinearLayout curveBars(Context c, float[] predicted, float[] actual, String caption) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        box.setPadding(PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP),
                PremiumUi.dp(c, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        int n = Math.min(predicted.length, actual.length);
        for (int i = 0; i < n; i++) {
            box.addView(bar(c, predicted[i], PremiumUi.GOLD));
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
            ap.topMargin = PremiumUi.dp(c, 3);
            ap.bottomMargin = PremiumUi.dp(c, 12);
            box.addView(bar(c, actual[i], TrequoTheme.TEXT), ap);
        }
        if (caption != null && !caption.isEmpty()) {
            TextView cap = text(c, caption, PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            cap.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            box.addView(cap);
        }
        box.setContentDescription(caption == null ? "Calibration curve" : caption);
        return box;
    }

    private static LinearLayout bar(Context c, float value, int color) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        View fill = new View(c);
        fill.setBackground(plate(c, color, PremiumUi.RADIUS_SMALL_DP, 0));
        float share = Math.max(0.02f, barShare(value));
        row.addView(fill, new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 10), share));
        row.addView(new View(c), new LinearLayout.LayoutParams(0, PremiumUi.dp(c, 10), 1f - share));
        return row;
    }

    /** Editorial shelf row for collections/masterclasses: display title, one subline. */
    static LinearLayout shelf(Context c, String title, String sub) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        TextView t = text(c, title, PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        t.setTypeface(EditorialUi.display(c));
        box.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(c, sub, PremiumUi.LABEL_SP, PremiumUi.GOLD, true);
            s.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dp(c, 4);
            box.addView(s, lp);
        }
        View rule = new View(c);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(c, 1) / 2));
        rp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        box.addView(rule, rp);
        box.setContentDescription(title + (sub == null ? "" : ". " + sub));
        return box;
    }

    /** Explanation behind a tap: tracked title, body revealed on demand. */
    static LinearLayout drawer(Context c, String title, String bodyText) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView head = text(c, title + "  +", PremiumUi.LABEL_SP, PremiumUi.GOLD, true);
        head.setLetterSpacing(PremiumUi.LABEL_TRACKING);
        head.setPadding(0, PremiumUi.dp(c, 12), 0, PremiumUi.dp(c, 12));
        head.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView body = text(c, bodyText == null ? "" : bodyText,
                PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        body.setVisibility(View.GONE);
        head.setContentDescription(head.getContext().getString(R.string.ui_tap_expand_cd, title));
        TrequoA11y.heading(head);
        TrequoA11y.buttonRole(head);
        head.setOnClickListener(v -> {
            boolean open = body.getVisibility() == View.VISIBLE;
            head.setContentDescription(head.getContext().getString(open
                    ? R.string.ui_tap_expand_cd : R.string.ui_expanded_tap_collapse_cd, title));
            body.setVisibility(open ? View.GONE : View.VISIBLE);
            head.setText(head.getContext().getString(R.string.ui_disclosure_label,
                    title, open ? "+" : "−"));
        });
        box.addView(head);
        box.addView(body);
        box.setContentDescription(title);
        return box;
    }

    /** Focus/lens chips: icon-first labels, no sentences. */
    static LinearLayout chipRow(Context c, String[] labels) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            TextView chip = text(c, labels[i], PremiumUi.LABEL_SP, TrequoTheme.TEXT_SECONDARY, true);
            chip.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(PremiumUi.dp(c, 12), PremiumUi.dp(c, 8), PremiumUi.dp(c, 12), PremiumUi.dp(c, 8));
            chip.setBackground(plate(c, PremiumUi.RAISED, PremiumUi.RADIUS_SMALL_DP, PremiumUi.HAIRLINE));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.leftMargin = PremiumUi.dp(c, 8);
            row.addView(chip, lp);
        }
        return row;
    }
}
