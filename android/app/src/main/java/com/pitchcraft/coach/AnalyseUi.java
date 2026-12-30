package com.pitchcraft.coach;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * View builders shared by the Analyse screens (home, match video, clip import, guide). Programmatic Views that take
 * their colour from the page's {@link TrequoWorld} and their type from {@link TrequoType} (Bodoni Moda italic for
 * titles, Hanken Grotesk for body, IBM Plex Mono for kickers, timecodes and values), with the round-5 radii from
 * {@link TrequoTokens}. A screen picks nothing itself: the page key decides the world.
 */
/** Kit freeze (audit P1-08): no new chip/button/row factories here.
 *  New controls come from TrequoButtons + TrequoUi + PremiumShell;
 *  this kit only drains. Budget pinned by UiGrammarGateTest. */
final class AnalyseUi {
    /** Mint for Measured values, whatever the world: the Analyse accent from the mockups. */
    static final int MEASURED = TrequoWorld.ANALYSE.accent;
    /** Yellow for Detected values: the match-analysis evidence accent from the mockups. */
    static final int DETECTED = TrequoWorld.MATCH.accent;
    /** Evidence figure size: one step for every stat value, tabular. */
    static final float STAT_VALUE_SP = 20f;
    /** Figure column floor (dp): values and chips share one right edge
     *  and the label column never shifts row to row. */
    static final int STAT_VALUE_MIN_DP = 96;
    /** Label-to-figure gap (dp), on the spacing scale. */
    static final int STAT_GAP_DP = TrequoTokens.SPACE_ROW_DP;
    /** Figure column ceiling (dp): a long value ("Too few players
     *  tracked") wraps inside this instead of squeezing the weighted
     *  label column toward 0dp. Short figures never reach it. */
    static final int STAT_VALUE_MAX_DP = 160;

    /** Narrow window or XL type: label and figure stack, so neither
     *  column can squeeze the other at 320dp. Pure. */
    static boolean evidenceStacked(int widthDp, float fontScale) {
        // 1.3x, not 1.6x: between them the 96-160dp figure column
        // plus gap squeezed the label column to a few characters.
        return (widthDp > 0 && widthDp < 360) || fontScale >= 1.3f;
    }

    private AnalyseUi() {
    }

    static TrequoWorld world(MainActivity a) {
        return TrequoWorld.forPage(a.page);
    }

    static int fg(MainActivity a) {
        return world(a).fg;
    }

    static int fg2(MainActivity a) {
        TrequoWorld w = world(a);
        return blend(w.fg, w.bg, 0.82f);
    }

    static int muted(MainActivity a) {
        return world(a).muted();
    }

    private static int blend(int top, int bottom, float alpha) {
        int r = Math.round(android.graphics.Color.red(top) * alpha + android.graphics.Color.red(bottom) * (1f - alpha));
        int g = Math.round(android.graphics.Color.green(top) * alpha + android.graphics.Color.green(bottom) * (1f - alpha));
        int b = Math.round(android.graphics.Color.blue(top) * alpha + android.graphics.Color.blue(bottom) * (1f - alpha));
        return PremiumUi.ALPHA_100 | (r << 16) | (g << 8) | b;
    }

    static void addSpaced(MainActivity a, View view, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, topDp);
        a.body.addView(view, p);
    }

    /** Quiet label: mono sentence case, untracked, muted (masthead
     *  grammar; was tracked-uppercase accent, the old eyebrow). */
    static TextView kicker(MainActivity a, String text) {
        TextView v = new TextView(a);
        String label = PremiumUi.sentenceCase(text);
        // "1 \u00b7 ASK..." sentence-cases to "1 \u00b7 ask...": capitalise
        // the first letter so the label reads as a sentence. Only when
        // the authored label was caps: a mixed-case count heading
        // ("60 von 65 Spielen...") must keep its authored casing.
        boolean capsAuthored = text != null
                && text.trim().equals(text.trim().toUpperCase(java.util.Locale.ROOT));
        for (int i = 0; capsAuthored && i < label.length(); i++) {
            if (Character.isLetter(label.charAt(i))) {
                label = label.substring(0, i)
                        + Character.toUpperCase(label.charAt(i))
                        + label.substring(i + 1);
                break;
            }
        }
        v.setText(label);
        v.setTextSize(TrequoTokens.MONO_KICKER_SP);
        v.setLetterSpacing(0f);
        v.setTypeface(TrequoType.monoMedium(a));
        // Editorial index figures (1 \u00b7, 2 \u00b7, counts) line up:
        // lining tabular numerals, no font padding drift.
        v.setFontFeatureSettings("lnum, tnum");
        v.setIncludeFontPadding(false);
        v.setTextColor(world(a).muted());
        // Wraps whole to two lines at 320/XL instead of ellipsising
        // the only label; full authored text stays in the CD.
        v.setSingleLine(false);
        v.setMaxLines(2);
        v.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setContentDescription(text);
        v.setTag("trequo-kicker");
        return v;
    }

    /** Screen title in Bodoni Moda italic. */
    static TextView title(MainActivity a, String text) {
        TextView v = new TextView(a);
        v.setText(text);
        v.setTextSize(TrequoTokens.EDITORIAL_TITLE_SP);
        v.setTypeface(TrequoType.headline(a));
        v.setTextColor(fg(a));
        v.setLineSpacing(0, 0.95f);
        v.setContentDescription(text);
        TrequoA11y.heading(v);
        v.setTag("page-title");
        return v;
    }

    /** Card heading in Hanken semibold. */
    static TextView heading(MainActivity a, String text) {
        TextView v = new TextView(a);
        v.setText(text);
        v.setTextSize(TrequoTokens.EDITORIAL_HEADING_SP);
        v.setTypeface(TrequoType.sansSemibold(a));
        v.setTextColor(fg(a));
        v.setLineSpacing(0, 1.02f);
        return v;
    }

    static TextView body(MainActivity a, String text, boolean muted) {
        TextView v = new TextView(a);
        v.setText(text);
        v.setTextSize(PremiumUi.BODY_SP);
        v.setTypeface(TrequoType.sans(a));
        v.setTextColor(muted ? muted(a) : fg2(a));
        v.setLineSpacing(0, TrequoTokens.BODY_LEADING);
        return v;
    }

    /** Plain text in the interface face: semibold when bold, regular otherwise. */
    static TextView text(MainActivity a, String value, float sp, int color, boolean bold) {
        TextView v = new TextView(a);
        v.setText(value);
        v.setTextSize(sp);
        v.setTypeface(bold ? TrequoType.sansSemibold(a) : TrequoType.sans(a));
        v.setTextColor(color);
        return v;
    }

    /** A line of mono data: timecodes, values, coordinates. */
    static TextView mono(MainActivity a, String text, float sp, int color) {
        TextView v = new TextView(a);
        v.setText(text);
        v.setTextSize(Math.max(sp, PremiumUi.LABEL_SP)); // 12sp floor, as MockUi.mono
        v.setFontFeatureSettings("tnum"); // figures align column to column
        v.setTypeface(TrequoType.mono(a));
        v.setTextColor(color);
        return v;
    }

    /** Square hairline cell on the page ground (Board/Settings
     *  one-piece grammar; was a rounded filled glass plate). */
    static LinearLayout card(MainActivity a) {
        TrequoWorld w = world(a);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(android.graphics.Color.TRANSPARENT);
        bg.setCornerRadius(0);
        bg.setStroke(Math.max(1, PremiumUi.dp(a, 1)), w.controlRim());
        card.setBackground(bg);
        int p = PremiumUi.dp(a, TrequoTokens.CARD_PAD_DP);
        card.setPadding(p, p, p, p);
        return card;
    }

    private static TextView pill(MainActivity a, String label, boolean primary, Runnable action) {
        TrequoWorld w = world(a);
        TextView b = new TextView(a);
        b.setText(label);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(PremiumUi.BODY_SP);
        b.setTypeface(TrequoType.sansSemibold(a));
        b.setTextColor(primary ? w.onAccent : w.fg);
        b.setMinHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
        b.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 12), PremiumUi.dp(a, 16), PremiumUi.dp(a, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(0);
        if (primary) {
            // The one bright element: accent fill, square cell.
            bg.setColor(w.accent);
        } else {
            // Quiet square hairline cell on the ground, no fill.
            bg.setColor(android.graphics.Color.TRANSPARENT);
            bg.setStroke(Math.max(1, PremiumUi.dp(a, 1)), w.controlRim());
        }
        b.setBackground(TrequoUi.withStates(bg));
        b.setClickable(true);
        b.setFocusable(true);
        b.setContentDescription(label);
        TrequoA11y.buttonRole(b);
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP);
        b.setLayoutParams(lp);
        return b;
    }

    static TextView primary(MainActivity a, String label, Runnable action) {
        return pill(a, label, true, action);
    }

    static TextView secondary(MainActivity a, String label, Runnable action) {
        if (label.startsWith("\u2190")) {
            TextView b = new TextView(a);
            b.setText(label);
            b.setTextSize(PremiumUi.CAPTION_SP);
            b.setTypeface(TrequoType.monoMedium(a));
            b.setTextColor(world(a).accent);
            b.setMinHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setClickable(true);
            b.setFocusable(true);
            b.setContentDescription(label);
            TrequoA11y.buttonRole(b);
            b.setOnClickListener(v -> action.run());
            return b;
        }
        return pill(a, label, false, action);
    }

    static EditText field(MainActivity a, String hint) {
        TrequoWorld w = world(a);
        EditText f = new EditText(a);
        f.setHint(hint);
        f.setSingleLine(true);
        f.setTextColor(w.fg);
        f.setHintTextColor(w.muted());
        f.setTypeface(TrequoType.sans(a));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(android.graphics.Color.TRANSPARENT);
        // Square hairline cell, same grammar as every Analyse cell.
        bg.setCornerRadius(0);
        bg.setStroke(Math.max(1, PremiumUi.dp(a, 1)), w.controlRim());
        f.setBackground(bg);
        f.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 12),
                PremiumUi.dp(a, 16), PremiumUi.dp(a, 12));
        f.setMinHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
        f.setContentDescription(hint);
        return f;
    }

    /** The small label chip: Measured in mint, Detected in yellow. */
    static TextView labelChip(MainActivity a, AnalyseEvidence.Label label) {
        int c = label == AnalyseEvidence.Label.MEASURED ? MEASURED : DETECTED;
        TextView chip = new TextView(a);
        chip.setText(label.text);
        chip.setTextSize(PremiumUi.LABEL_SP); // 12sp floor (P2-01)
        chip.setLetterSpacing(0f);
        chip.setTypeface(TrequoType.monoMedium(a));
        chip.setTextColor(c);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor((c & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_14);
        bg.setCornerRadius(0);
        bg.setStroke(Math.max(1, PremiumUi.dp(a, 1)), c);
        chip.setBackground(bg);
        chip.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 4), PremiumUi.dp(a, 12), PremiumUi.dp(a, 4));
        chip.setContentDescription(label.text + " value");
        return chip;
    }

    /** One evidence row: title and note on the left, mono value and label chip on the right. */
    static View evidenceRow(MainActivity a, AnalyseEvidence.Row row) {
        TrequoWorld w = world(a);
        boolean stacked = evidenceStacked(HeroState.windowWidthDp(a),
                a.getResources().getConfiguration().fontScale);
        LinearLayout line = new LinearLayout(a);
        line.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        // Baseline, not centre: title and figure share one baseline
        // whatever the note/chip heights, row after row.
        line.setGravity(Gravity.TOP);
        line.setBaselineAligned(true);
        line.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP), 0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP));
        // One TalkBack node: row.line() carries title, value, label, note.
        line.setContentDescription(row.line());
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        line.setTag("evidence-row");

        LinearLayout left = new LinearLayout(a);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView t = new TextView(a);
        t.setText(row.title);
        t.setTextSize(PremiumUi.BODY_SP);
        t.setTypeface(TrequoType.sansMedium(a));
        t.setTextColor(w.fg);
        t.setIncludeFontPadding(false);
        // Wraps whole: the title names the evidence, ellipsising it
        // at 320dp/XL hid exactly which measure the figure was.
        left.addView(t);
        TextView note = mono(a, row.note, PremiumUi.LABEL_SP, w.muted());
        // Wraps whole (was single-line ellipsised): the note carries
        // the caveat, e.g. why a value is only detected, not measured.
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(-1, -2);
        noteLp.topMargin = PremiumUi.dp(a, PremiumUi.SPACE_4_DP);
        left.addView(note, noteLp);
        line.addView(left, stacked
                ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout right = new LinearLayout(a);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(stacked ? Gravity.START : Gravity.END);
        right.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView value = mono(a, row.value, STAT_VALUE_SP, w.fg);
        value.setTypeface(TrequoType.monoMedium(a));
        value.setGravity(stacked ? Gravity.START : Gravity.END);
        value.setIncludeFontPadding(false);
        // Bounded figure column: a long value wraps inside the ceiling
        // (full value also in the row content description) instead of
        // squeezing the label column to ~0dp at 320dp. Short figures
        // at 411dp/1.0x are unchanged.
        // No line cap: a long value wraps whole inside the ceiling.
        value.setMinWidth(PremiumUi.dp(a, STAT_VALUE_MIN_DP));
        value.setMaxWidth(PremiumUi.dp(a, STAT_VALUE_MAX_DP));
        value.setTag("evidence-value");
        right.addView(value);
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(-2, -2);
        chipLp.gravity = stacked ? Gravity.START : Gravity.END;
        chipLp.topMargin = PremiumUi.dp(a, TrequoTokens.SPACE_TIGHT_DP);
        TextView chip = labelChip(a, row.label);
        chip.setGravity(Gravity.CENTER);
        chip.setMaxWidth(PremiumUi.dp(a, STAT_VALUE_MAX_DP));
        chip.setTag("evidence-chip");
        right.addView(chip, chipLp);
        LinearLayout.LayoutParams rightLp = stacked
                ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(-2, -2);
        if (stacked) rightLp.topMargin = PremiumUi.dp(a, TrequoTokens.SPACE_TIGHT_DP);
        else rightLp.leftMargin = PremiumUi.dp(a, STAT_GAP_DP);
        line.addView(right, rightLp);
        return line;
    }
}
