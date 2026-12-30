package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

import java.util.List;

/**
 * Broadcast graphics layer for Decide, debrief and Coach K (R3, 12 Dec 2026).
 *
 * <p>The owner verdict on the first renders was "text heavy, basic ui". This class is the
 * replacement visual grammar for those surfaces: a floodlit purple hero, typography as the
 * picture, numbers as graphics, rubric axes as bars, and actions in a safe two-column grid.
 * It deliberately contains no learning logic. Callers keep their existing commit, scoring,
 * storage and honesty rules; this layer only decides how the moment is staged.
 */
final class BroadcastUi {
    // Token-only (design-repos brief 14 Dec 2026, Astryx rule): every
    // colour below is a PremiumUi/TrequoTheme token, no per-screen hex.
    static final int GOLD = PremiumUi.GOLD;
    static final int GROUND = PremiumUi.GROUND;

    private BroadcastUi() {
    }

    /**
     * Hero discipline for task screens (audit finding 3, 14 Dec 2026).
     * The Decide hero filled ~55% of the viewport and pushed the board
     * below the fold; the Coach K photo hero did the same to the ask.
     * One shared budget, no new kit: hero height capped at ~32% of the
     * viewport ({@link ScreenLayout#heroTaskHeightDp} is the math
     * authority), headline size/leading capped at design size (text
     * still scales with the user's fontScale — nothing here shrinks
     * accessibility text back down), metadata chips single-line with
     * ellipsize (never a wrapping oval), Back a compact text button
     * with a 48dp target (never a giant full-width pill), and one gold
     * primary per screen — callers demote every other action.
     * Headline + labels + numbers only; no paragraph moves into a hero.
     */
    static final class HeroDiscipline {
        /** Task hero headline design size (was PremiumUi.DISPLAY_SP 44). */
        static final float HEADLINE_SP = 32f;
        /** Photo-cover headline design size (was 44). */
        static final float COVER_HEADLINE_SP = 30f;
        /** Leading multiplier cap: tight editorial, never exploding. */
        static final float HEADLINE_LEADING = 1.0f;
        static final int HEADLINE_MAX_LINES = 3;
        static final int STANDFIRST_MAX_LINES = 2;
        /** Desired photo-cover height before the 32% cap (was 380). */
        static final int COVER_DESIRED_DP = 240;
        static final int BACK_MIN_HEIGHT_DP = 48;
        static final int BACK_MIN_WIDTH_DP = 48;

        private HeroDiscipline() {
        }

        /** Cap in dp for a viewport height in dp (~32%). Pure. */
        static int capDp(int viewportHeightDp) {
            return ScreenLayout.heroTaskCapDp(viewportHeightDp);
        }

        /** Desired hero height capped at ~32% of viewport. Pure. */
        static int heightDp(int desiredDp, int viewportHeightDp) {
            return ScreenLayout.heroTaskHeightDp(desiredDp, viewportHeightDp);
        }

        /** Viewport height in dp from configuration (0 if unknown). */
        static int viewportDp(Context c) {
            return c == null ? 0
                    : c.getResources().getConfiguration().screenHeightDp;
        }

        /**
         * Apply the cap to a fixed-height hero (photo cover): exact
         * height = min(desired, 32% of viewport), full width. The photo
         * crops; copy sits at the bottom and is sized to fit the cap.
         */
        static void applyFixedHero(View hero, int desiredDp) {
            if (hero == null) return;
            Context c = hero.getContext();
            int h = heightDp(desiredDp, viewportDp(c));
            hero.setLayoutParams(new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, h)));
        }

        /** Cap a hero headline's design size, leading and lines. */
        static void headline(TextView t, float sp) {
            if (t == null) return;
            t.setTextSize(Math.min(sp, HEADLINE_SP));
            t.setIncludeFontPadding(false);
            t.setLineSpacing(0, HEADLINE_LEADING);
            t.setMaxLines(HEADLINE_MAX_LINES);
            t.setEllipsize(TextUtils.TruncateAt.END);
        }

        /**
         * Metadata chip rule: exactly one line, ellipsized at the end.
         * A chip may shorten ("Session · Dec 13, 2026" -> "Session · Dec
         * 13…"); it may never wrap into a tall oval or push the hero.
         */
        static void singleLineChip(TextView t) {
            if (t == null) return;
            t.setSingleLine(true);
            t.setMaxLines(1);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setIncludeFontPadding(false);
        }

        /**
         * Compact Back: wrap-content text button, no pill background,
         * muted label (gold is the screen's one primary, not Back),
         * 48dp minimum target both ways, start-aligned.
         */
        static TextView backButton(Context c, String label, Runnable onBack) {
            TextView back = TrequoUi.text(c, "\u2190 " + (label == null ? "Back" : label),
                    14, TrequoTheme.TEXT_MUTED, false);
            back.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            back.setBackground(null);
            back.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            // W5 XL/320: long DE back labels wrap to two lines inside
            // the 48dp target instead of ellipsizing the destination.
            back.setSingleLine(false);
            back.setMaxLines(2);
            back.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            back.setEllipsize(TextUtils.TruncateAt.END);
            back.setMinHeight(PremiumUi.dp(c, BACK_MIN_HEIGHT_DP));
            back.setMinWidth(PremiumUi.dp(c, BACK_MIN_WIDTH_DP));
            back.setPadding(0, 0, PremiumUi.dp(c, 12), 0);
            back.setClickable(true);
            back.setFocusable(true);
            back.setContentDescription(label == null ? "Back" : label);
            TrequoA11y.buttonRole(back);
            if (onBack != null) back.setOnClickListener(v -> onBack.run());
            back.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
            return back;
        }

        /**
         * Task-screen header row: compact Back left, one tracked kicker
         * right (single line, ellipsized). No duplicated screen title —
         * the hero headline below carries it, so the task starts higher.
         */
        static LinearLayout compactHeader(Context c, String kicker, String backLabel,
                                          Runnable onBack) {
            LinearLayout row = row(c);
            row.addView(backButton(c, backLabel, onBack));
            if (kicker != null && !kicker.trim().isEmpty()) {
                TextView kick = label(c, kicker, TrequoTheme.TEXT_MUTED);
                kick.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                singleLineChip(kick);
                LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(0, -2, 1f);
                kp.leftMargin = PremiumUi.dp(c, 12);
                row.addView(kick, kp);
            }
            return row;
        }
    }

    /**
     * Template: task-hero (named template, never scratch). Flat deep
     * ground + hairline stroke + one gold rule — no purple gradient,
     * no glow/elevation (Hallmark/Unslop tells). One kicker maximum,
     * sentence case; headline + labels + numbers only.
     */
    static LinearLayout hero(Context c, String kicker, String headline, String standfirst,
                             String... chips) {
        LinearLayout hero = new LinearLayout(c);
        hero.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(PremiumUi.DEEP);
        bg.setCornerRadius(PremiumUi.dp(c, PremiumUi.RADIUS_DP));
        bg.setStroke(Math.max(1, PremiumUi.dp(c, 1)), PremiumUi.HAIRLINE);
        hero.setBackground(bg);
        hero.setElevation(0);
        // Finding 3: compact task budget (~32% viewport), not a cover.
        int p = PremiumUi.dp(c, 18);
        hero.setPadding(p, PremiumUi.dp(c, 14), p, PremiumUi.dp(c, 16));

        // One eyebrow only, and only when it says something the headline
        // does not (the old live-dot wordmark eyebrow is gone).
        if (kicker != null && !kicker.trim().isEmpty()) {
            hero.addView(label(c, kicker, GOLD));
        }

        View rule = TrequoA11y.decorative(new View(c));
        rule.setBackgroundColor(GOLD);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(PremiumUi.dp(c, 64), Math.max(2, PremiumUi.dp(c, 3)));
        rp.topMargin = PremiumUi.dp(c, 8);
        rp.bottomMargin = PremiumUi.dp(c, 8);
        hero.addView(rule, rp);

        TextView title = TrequoA11y.heading(new TextView(c));
        title.setText(headline == null ? "" : headline);
        title.setTextColor(EditorialUi.CREAM);
        title.setTypeface(TrequoType.display(c));
        // 32sp design cap + 1.0 leading (was DISPLAY_SP 44): headline
        // stays the picture, the board starts in the first viewport.
        HeroDiscipline.headline(title, HeroDiscipline.HEADLINE_SP);
        hero.addView(title);

        if (standfirst != null && !standfirst.trim().isEmpty()) {
            TextView sub = EditorialUi.italic(c, standfirst, 14, TrequoTheme.TEXT_SECONDARY);
            sub.setMaxLines(HeroDiscipline.STANDFIRST_MAX_LINES);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
            sp.topMargin = PremiumUi.dp(c, 6);
            hero.addView(sub, sp);
        }
        if (chips != null && chips.length > 0) {
            // Greedy rows by character budget: a chip keeps its whole label and the next one drops to a
            // new row instead of being squeezed into an ellipsis.
            LinearLayout chipRow = null;
            int used = 0;
            for (String chip : chips) {
                if (chip == null || chip.trim().isEmpty()) continue;
                int len = chip.trim().length() + 4;
                if (chipRow == null || used + len > 30) {
                    chipRow = row(c);
                    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
                    cp.topMargin = PremiumUi.dp(c, 8);
                    hero.addView(chipRow, cp);
                    used = 0;
                }
                TextView v = chip(c, chip);
                LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-2, -2);
                if (used > 0) vp.leftMargin = PremiumUi.dp(c, 8);
                chipRow.addView(v, vp);
                used += len;
            }
        }
        hero.setContentDescription(kicker + ". " + headline
                + (standfirst == null || standfirst.isEmpty() ? "" : ". " + standfirst));
        EditorialUi.settleCards(hero);
        return hero;
    }

    static TextView label(Context c, String value, int color) {
        // Main's contract: labels are capitals, tracked — hierarchy by
        // size and colour, with the lane's one-line floor kept.
        TextView t = TrequoUi.text(c, value == null ? "" : value.toUpperCase(Locale.ROOT),
                TrequoTheme.TEXT_LABEL, color, true);
        t.setLetterSpacing(0.18f);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.START);
        return t;
    }

    static TextView chip(Context c, String value) {
        TextView t = TrequoUi.text(c, value, 11, EditorialUi.CREAM, true);
        t.setLetterSpacing(0.08f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(PremiumUi.dp(c, 10), PremiumUi.dp(c, 6), PremiumUi.dp(c, 10), PremiumUi.dp(c, 6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(PremiumUi.RAISED);
        bg.setCornerRadius(PremiumUi.dp(c, PremiumUi.RADIUS_SMALL_DP));
        bg.setStroke(Math.max(1, PremiumUi.dp(c, 1)), PremiumUi.HAIRLINE);
        t.setBackground(bg);
        // Finding 3: chips are one line, ellipsized — safeLabel's
        // 3-line wrap is what made the tall oval. Full text stays in
        // the content description for TalkBack.
        HeroDiscipline.singleLineChip(t);
        t.setContentDescription(value);
        return t;
    }

    static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    /** A data tile: tiny label, huge value, one short line. No paragraph can hide here. */
    static LinearLayout tile(Context c, String kicker, String value, String detail, int accent) {
        LinearLayout tile = new LinearLayout(c);
        tile.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(TrequoTheme.SURFACE);
        bg.setCornerRadius(PremiumUi.dp(c, PremiumUi.RADIUS_DP));
        bg.setStroke(Math.max(1, PremiumUi.dp(c, 1)), TrequoTheme.BORDER);
        tile.setBackground(bg);
        tile.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 14), PremiumUi.dp(c, 16), PremiumUi.dp(c, 16));
        tile.addView(label(c, kicker, accent));
        TextView v = new TextView(c);
        v.setText(value == null ? "" : value);
        v.setTextSize(PremiumUi.TITLE_SP);
        v.setTextColor(EditorialUi.CREAM);
        v.setTypeface(TrequoType.display(c));
        v.setIncludeFontPadding(false);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = PremiumUi.dp(c, 8);
        tile.addView(v, vp);
        if (detail != null && !detail.trim().isEmpty()) {
            TextView d = TrequoUi.text(c, detail, 12, TrequoTheme.TEXT_SECONDARY, false);
            d.setLineSpacing(PremiumUi.dp(c, 3), 1f);
            LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(-1, -2);
            dp2.topMargin = PremiumUi.dp(c, 6);
            tile.addView(d, dp2);
        }
        tile.setContentDescription(kicker + ": " + value
                + (detail == null || detail.isEmpty() ? "" : ". " + detail));
        return tile;
    }

    /** Two tiles side by side; either may be null. */
    static LinearLayout tilePair(Context c, View left, View right) {
        LinearLayout pair = row(c);
        pair.setGravity(Gravity.TOP);
        if (left != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.rightMargin = PremiumUi.dp(c, 6);
            pair.addView(left, lp);
        }
        if (right != null) {
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -2, 1f);
            rp.leftMargin = PremiumUi.dp(c, 6);
            pair.addView(right, rp);
        }
        return pair;
    }

    /**
     * Rubric/feedback as a broadcast bar. The number stays exact; the bar is only its picture.
     * Values are clamped for drawing, never for the spoken label.
     */
    static LinearLayout metricBar(Context c, String label, double value, double max,
                                  String display, int accent) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = row(c);
        head.addView(label(c, label, TrequoTheme.TEXT_MUTED),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView num = new TextView(c);
        num.setText(display);
        num.setTextSize(PremiumUi.TITLE_SP);
        num.setTextColor(accent);
        num.setTypeface(TrequoType.display(c));
        num.setIncludeFontPadding(false);
        head.addView(num);
        box.addView(head);
        BarView bar = new BarView(c, fraction(value, max), accent);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, 10));
        bp.topMargin = PremiumUi.dp(c, 7);
        box.addView(bar, bp);
        box.setContentDescription(label + ": " + display);
        return box;
    }

    static double fraction(double value, double max) {
        if (max <= 0 || Double.isNaN(value) || Double.isInfinite(value)) return 0;
        return Math.max(0, Math.min(1, value / max));
    }

    private static final class BarView extends View {
        private final float fraction;
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        BarView(Context c, double fraction, int accent) {
            super(c);
            this.fraction = (float) fraction;
            track.setColor(PremiumUi.RAISED);
            fill.setColor(accent);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float r = getHeight() / 2f;
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), r, r, track);
            if (fraction > 0) {
                canvas.drawRoundRect(0, 0, Math.max(getHeight(), getWidth() * fraction),
                        getHeight(), r, r, fill);
            }
        }
    }

    /**
     * The anti-mid-word-break rule, in one place. Buttons may wrap between words, never
     * inside one: no hyphenation, simple breaking, generous height, centred label.
     */
    /** Delegates to the single copy in PremiumUi (was an exact duplicate body). */
    static void safeLabel(TextView t) {
        PremiumUi.safeLabel(t);
    }

    /**
     * Actions as a two-column broadcast grid. Three-up and four-up rows are banned on these
     * surfaces: they are what split "Nicht einverstanden" and "Auslassen" mid-word.
     */
    static LinearLayout actionGrid(Context c, List<? extends View> actions) {
        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        if (actions == null) return grid;
        for (int i = 0; i < actions.size(); i += 2) {
            LinearLayout r = row(c);
            r.setGravity(Gravity.TOP);
            for (int j = i; j < Math.min(i + 2, actions.size()); j++) {
                View action = actions.get(j);
                if (action instanceof TextView) safeLabel((TextView) action);
                action.setMinimumHeight(PremiumUi.dp(c, 56));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.setMargins(j == i ? 0 : PremiumUi.dp(c, 5), PremiumUi.dp(c, 5), j == i ? PremiumUi.dp(c, 5) : 0, PremiumUi.dp(c, 5));
                r.addView(action, lp);
            }
            if (i + 1 >= actions.size()) {
                View spacer = new View(c);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, 1, 1f);
                sp.leftMargin = PremiumUi.dp(c, 5);
                r.addView(spacer, sp);
            }
            grid.addView(r);
        }
        return grid;
    }

    /** Long truth stays available, one tap down. The first screen carries the picture. */
    static LinearLayout expandable(Context c, String title, String summary, View detail) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(PremiumUi.DEEP);
        bg.setCornerRadius(PremiumUi.dp(c, PremiumUi.RADIUS_DP));
        bg.setStroke(Math.max(1, PremiumUi.dp(c, 1)), TrequoTheme.BORDER);
        box.setBackground(bg);
        box.setPadding(PremiumUi.dp(c, 18), PremiumUi.dp(c, 14), PremiumUi.dp(c, 18), PremiumUi.dp(c, 14));

        TextView head = TrequoUi.text(c, "▸  " + title, 15, EditorialUi.CREAM, true);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        head.setMinHeight(PremiumUi.dp(c, 48));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClickable(true);
        head.setFocusable(true);
        safeLabel(head);
        head.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        box.addView(head);
        if (summary != null && !summary.trim().isEmpty()) {
            box.addView(TrequoUi.text(c, summary, 12, TrequoTheme.TEXT_MUTED, false));
        }
        detail.setVisibility(View.GONE);
        LinearLayout.LayoutParams dp3 = new LinearLayout.LayoutParams(-1, -2);
        dp3.topMargin = PremiumUi.dp(c, 10);
        box.addView(detail, dp3);
        head.setContentDescription(head.getContext().getString(R.string.ui_collapsed_cd, title));
        TrequoA11y.heading(head);
        TrequoA11y.buttonRole(head);
        head.setOnClickListener(v -> {
            boolean show = detail.getVisibility() != View.VISIBLE;
            detail.setVisibility(show ? View.VISIBLE : View.GONE);
            head.setText(head.getContext().getString(R.string.ui_disclosure_label,
                    show ? "▾" : "▸", title));
            head.setContentDescription(head.getContext().getString(show ? R.string.ui_expanded_cd
                    : R.string.ui_collapsed_cd, title));
        });
        return box;
    }

    static View spacer(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, PremiumUi.dp(c, heightDp)));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }
}
