package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Board whole-family exhibit grammar (2026-12-30, base
 * 349eeb4e, Board 9/20): the flat violet pitch is the framed
 * artwork (hybrid board, exactly 2 board styles) and every
 * room under the rope -- timeline, moment link, edit row,
 * action sheet, workflow, library -- speaks the plaque
 * language of the title block: square, hairline rule on top,
 * cream serif words on the room ground, muted numerals, no
 * boxed cards/tiles/chips, no pill primary, no glyph discs,
 * no second gold. Gold stays exactly once, on the selected
 * tool-rail tab above the fold. Board-owned on purpose so
 * the Home/Create/Profile redesign lanes stay file-disjoint.
 */
final class BoardExhibit {
    static final int PLAQUE_RADIUS_DP = 0;
    static final int PLAQUE_MIN_DP = 56;
    static final int INDEX_NUMERAL_COL_DP = 44;
    static final int FIELD_MIN_DP = 56;
    static final int TOUCH_MIN_DP = 48;
    static final int NUMERAL_MAX_DP = 12;
    static final int GLYPH_DP = 20;

    private BoardExhibit() {
    }

    /** Board chrome word EN/DE (in-code locale pattern, no
     *  strings files: german lane stays disjoint). Every
     *  Board-owned head/action below the rope speaks the
     *  app language; EN words are byte-identical to before. */
    static String word(Context c, String en, String de) {
        return AppLanguage.german(c) ? de : en;
    }

    /** Transparent ground with a single hairline rule on top. */
    static LayerDrawable hairlineTop(Context c) {
        return hairlineEdge(c, Gravity.TOP);
    }

    /** Transparent ground with a single hairline rule below:
     *  the workflow field is a writing line, not a boxed well. */
    static LayerDrawable hairlineBottom(Context c) {
        return hairlineEdge(c, Gravity.BOTTOM);
    }

    private static LayerDrawable hairlineEdge(Context c, int gravity) {
        GradientDrawable rule = new GradientDrawable();
        rule.setColor(ProToolUi.hairline());
        rule.setCornerRadius(PremiumUi.dp(c, PLAQUE_RADIUS_DP));
        LayerDrawable layers = new LayerDrawable(
                new android.graphics.drawable.Drawable[]{rule});
        layers.setLayerGravity(0, gravity);
        layers.setLayerHeight(0, Math.max(1, PremiumUi.dp(c, 1)));
        return layers;
    }

    /** Plaque action: hairline on top, cream serif words,
     *  56dp target, no box/pill/gold/disc. Label, spoken
     *  words and handler are the caller's, unchanged. */
    static View plaqueAction(Context c, String label,
            String description, Runnable handler) {
        return plaqueAction(c, label, description, handler,
                PremiumUi.CREAM, null);
    }

    static View plaqueAction(Context c, String label,
            String description, Runnable handler, int ink) {
        return plaqueAction(c, label, description, handler, ink, null);
    }

    /** Indexed plaque action (board6): the sheet rows carry
     *  the room sub-index (4.1 Save ... 7.2 Clear) in the
     *  same muted 44dp numeral column as the room heads and
     *  the workflow stages 9.1-9.7, so every label under
     *  the rope starts on one column. A null numeral keeps
     *  the blank column (recovery/lesson rows align too).
     *  The label view keeps tag board-plaque-action, its
     *  exact words, spoken name, handler and 56dp target;
     *  the numeral is silent for TalkBack. */
    static View plaqueAction(Context c, String label,
            String description, Runnable handler, int ink,
            String numeral) {
        LinearLayout row = ProToolUi.row(c);
        row.setTag("board-plaque-row");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(hairlineTop(c));
        row.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        TextView num = numeral(c, numeral == null ? "" : numeral);
        if (numeral != null) num.setTag("board-plaque-index-" + numeral);
        row.addView(num, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, INDEX_NUMERAL_COL_DP), -2));
        TextView t = new TextView(c);
        t.setTag("board-plaque-action");
        // DIP cap, not SP (board8): sheet words keep their
        // 19dp voice at every font scale and shrink whole
        // at 320/XL/DE instead of doubling and wrapping
        // mid-word, as the deck index cells already do.
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setAutoSizeTextTypeUniformWithConfiguration(15, 19, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setText(label);
        t.setTypeface(TrequoType.display(c));
        t.setTextColor(ink);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setEllipsize(null);
        t.setMinHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setPadding(0, PremiumUi.dp(c, 12), 0, PremiumUi.dp(c, 12));
        t.setClickable(true);
        t.setFocusable(true);
        TrequoA11y.buttonRole(t);
        t.setContentDescription(description == null ? label : description);
        t.setOnClickListener(v -> handler.run());
        TrequoTheme.pressFeedback(t);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        doorway(row, handler);
        return row;
    }

    /** Indexed row around an existing action (board13):
     *  rooms 01 playback and 03 edit were the last action
     *  rooms outside the sub-index -- Restart/Speed sat in
     *  a two-cell row and Undo/Redo/Number/Delete in a
     *  grid, so the index read 2.1 then jumped to 4.1.
     *  Same silent 44dp numeral column and hairline as
     *  plaqueAction; the action view keeps its exact
     *  words, spoken name, handler, enabled state and
     *  56dp target, only its own hairline moves to the
     *  row so the rule runs under the numeral too. */
    static View indexedRow(Context c, String numeral,
            TextView action) {
        LinearLayout row = ProToolUi.row(c);
        row.setTag("board-plaque-row");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(hairlineTop(c));
        row.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        TextView num = numeral(c, numeral);
        num.setTag("board-plaque-index-" + numeral);
        row.addView(num, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, INDEX_NUMERAL_COL_DP), -2));
        action.setBackground(null);
        row.addView(action, new LinearLayout.LayoutParams(0, -2, 1));
        doorway(row, () -> {
            if (action.isEnabled()) action.performClick();
        });
        row.setClickable(action.isEnabled());
        row.setEnabled(action.isEnabled());
        return row;
    }

    /** Whole-plaque touch surface (board16): the numeral
     *  column and the row's empty width were dead ground --
     *  only the word itself answered a tap, while the
     *  moment row and library cell already opened from
     *  anywhere on their plaque. Now every plaque row is
     *  one doorway to the same handler: touch anywhere on
     *  the row, press feedback on the row, and the word
     *  stays the single TalkBack stop (row leaves the
     *  accessibility tree, never focusable, no second
     *  spoken name in EN or DE). Words, handlers, order
     *  and the one gold are unchanged; no new motion. */
    static void doorway(View row, Runnable handler) {
        row.setClickable(true);
        row.setFocusable(false);
        row.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        TrequoTheme.pressFeedback(row);
        row.setOnClickListener(v -> handler.run());
    }

    /** Room numeral (board9): the index column was the
     *  deck's last SP system -- mono 12sp numerals doubled
     *  at XL and pushed every label off its column. Same
     *  muted mono voice, DIP-capped autosize 10-12, silent
     *  for TalkBack, one line, never hyphenated. Used by
     *  room heads, sheet sub-index, workflow stages and
     *  the timeline phase readout: one numeral grammar
     *  from room 01 to the workflow foot. */
    static TextView numeral(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTypeface(TrequoType.mono(c));
        t.setTextColor(ProToolUi.muted());
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setSingleLine(true);
        t.setMaxLines(1);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setAutoSizeTextTypeUniformWithConfiguration(
                NUMERAL_MAX_DP - 2, NUMERAL_MAX_DP, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }

    /** Disabled state (board9): a dead plaque/glyph word
     *  reads muted at full alpha, an enabled one cream --
     *  was cream at 0.85 alpha, indistinguishable from an
     *  enabled word in frame (Undo/Redo/Number/Delete and
     *  the transport row all read live when dead). Ink and
     *  enabled flag only; handler, words and target stay. */
    static void stateEnabled(TextView t, boolean enabled) {
        t.setEnabled(enabled);
        t.setAlpha(1f);
        t.setTextColor(enabled ? PremiumUi.CREAM : ProToolUi.muted());
        // The plaque doorway follows the word (board16): a
        // disabled transport/edit row must not ripple as if
        // live while its word reads muted and dead.
        if (t.getParent() instanceof View
                && "board-plaque-row".equals(
                        ((View) t.getParent()).getTag())) {
            ((View) t.getParent()).setClickable(enabled);
            ((View) t.getParent()).setEnabled(enabled);
        }
    }

    /** Restyle an existing board button into the plaque
     *  grammar in place: same text, description, handler and
     *  enabled state, boxed chrome removed. */
    static void restylePlaque(TextView t) {
        Context c = t.getContext();
        t.setTypeface(TrequoType.display(c));
        // Long DE words (Rueckgaengig) shrink whole in the
        // cell at 320/XL instead of breaking mid-word.
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setAutoSizeTextTypeUniformWithConfiguration(13, 17, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setTextColor(PremiumUi.CREAM);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setEllipsize(null);
        t.setMinHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setPadding(0, PremiumUi.dp(c, 12),
                PremiumUi.dp(c, 8), PremiumUi.dp(c, 12));
        t.setBackground(hairlineTop(c));
    }

    /** Bare glyph transport (timeline step/play): no box,
     *  cream serif glyph, 48dp target kept by the caller. */
    static void restyleBareGlyph(TextView t) {
        Context c = t.getContext();
        t.setTypeface(TrequoType.display(c));
        // DIP glyph cap (board9): transport/back glyphs
        // inherited the action factory's SP size, so at XL
        // they doubled inside their fixed 48dp cells and
        // crowded the timeline head. One 20dp glyph voice;
        // the back chevron alone overrides to 28dp.
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,
                GLYPH_DP);
        t.setTextColor(PremiumUi.CREAM);
        t.setGravity(Gravity.CENTER);
        t.setBackground(null);
        t.setMinWidth(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setMinHeight(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, 48));
    }

    /** Bare word action (board10): library Close/Open were
     *  restyleBareGlyph + setTextSize(17f) -- the SP re-size
     *  undid the DIP glyph cap, so the words doubled at XL
     *  beside the capped title. One cream serif word voice,
     *  DIP autosize 13-17, 48dp target, no box/hairline/gold;
     *  label, spoken words and handler stay the caller's. */
    static void wordAction(TextView t) {
        Context c = t.getContext();
        t.setTypeface(TrequoType.display(c));
        t.setTextColor(PremiumUi.CREAM);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setAutoSizeTextTypeUniformWithConfiguration(13, 17, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setMinWidth(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setMinHeight(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setBackground(null);
        t.setText(t.getText()); // stale-layout guard
    }

    /** Tool/formation index cell: the chip grid above the
     *  fold speaks the same plaque grammar as the rooms
     *  below it -- cream/muted serif word, hairline rule on
     *  top, violet underline when selected (never gold:
     *  gold is the rail tab alone), 48dp target both ways.
     *  DIP autosize so XL/DE words shrink whole inside the
     *  cell instead of doubling and clipping (rail lesson). */
    static void indexCell(TextView t, boolean selected) {
        indexCell(t, selected, 17);
    }

    /** Index cell at a larger cap (timeline phase numerals
     *  keep their 19dp voice); same hairline/underline
     *  grammar, DIP autosize floor 4dp under the cap. */
    static void indexCell(TextView t, boolean selected, int maxDp) {
        Context c = t.getContext();
        t.setTypeface(TrequoType.display(c));
        t.setTextColor(selected ? PremiumUi.CREAM : ProToolUi.secondary());
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setAutoSizeTextTypeUniformWithConfiguration(
                Math.max(11, maxDp - 4), maxDp, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setMinWidth(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setMinHeight(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setPadding(PremiumUi.dp(c, 8), PremiumUi.dp(c, 6),
                PremiumUi.dp(c, 8), PremiumUi.dp(c, 6));
        GradientDrawable rule = new GradientDrawable();
        rule.setColor(ProToolUi.hairline());
        rule.setCornerRadius(0);
        if (selected) {
            GradientDrawable under = new GradientDrawable();
            under.setColor(PremiumUi.ACCENT_VIOLET);
            under.setCornerRadius(0);
            LayerDrawable layers = new LayerDrawable(
                    new android.graphics.drawable.Drawable[]{rule, under});
            layers.setLayerGravity(0, Gravity.TOP);
            layers.setLayerHeight(0, Math.max(1, PremiumUi.dp(c, 1)));
            layers.setLayerGravity(1, Gravity.BOTTOM);
            layers.setLayerHeight(1, Math.max(2, PremiumUi.dp(c, 2)));
            layers.setLayerInset(1, PremiumUi.dp(c, 6), 0,
                    PremiumUi.dp(c, 6), 0);
            t.setBackground(layers);
        } else {
            t.setBackground(hairlineTop(c));
        }
        t.setText(t.getText()); // stale-layout guard, as squareChip
    }

    /** Wall-label caption (board8): every quiet word that
     *  is not a title, plaque row or index cell -- kicker,
     *  tool status, pose caption, moment words, workflow
     *  subtitle/progress/counters -- speaks one caption
     *  grammar: cream/muted serif, DIP-capped autosize so
     *  XL/DE captions shrink whole instead of doubling in
     *  SP and pushing the deck under the dock. Was a
     *  foreign system per surface (sans-semibold kicker,
     *  plain sans status, bold sans workflow progress).
     *  Ink, words, padding, live region and handler stay
     *  the caller's. */
    static void caption(TextView t, int ink, int maxDp) {
        Context c = t.getContext();
        t.setTypeface(TrequoType.display(c));
        t.setTextColor(ink);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setAutoSizeTextTypeUniformWithConfiguration(
                Math.max(10, maxDp - 3), maxDp, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setText(t.getText()); // stale-layout guard
    }

    /** Writing line (board11): the workflow fields were
     *  the room's last SP system -- hint and typed words
     *  doubled at XL beside the DIP-capped stage label,
     *  so seven fields ate the scroll end and the hint
     *  broke mid-word at 320-DE. One serif writing voice:
     *  DIP 17 (the plaque word size), cream ink, muted
     *  hint, single hairline below, no boxed well. Text,
     *  hint, label, cap and handler stay the caller's;
     *  sheet inputs keep the shared form grammar. */
    static void writingField(EditText field) {
        Context c = field.getContext();
        field.setBackground(hairlineBottom(c));
        field.setTypeface(TrequoType.display(c));
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,
                17);
        field.setTextColor(PremiumUi.CREAM);
        field.setHintTextColor(ProToolUi.muted());
    }

    /** Rail tab as an index cell (board8): the tool-group
     *  tabs were the deck's last foreign selection system
     *  -- centred words, no hairline, bright inactive ink,
     *  bare ground. Now the same cell as tools/formations/
     *  phases: hairline rule on top, start-aligned serif
     *  word on the 8dp deck inset, muted inactive, DIP
     *  autosize 10-15. Selected keeps the board's exactly
     *  one gold: gold word over a gold underline, where
     *  the other cells underline violet. */
    static void railCell(TextView t, boolean selected) {
        Context c = t.getContext();
        t.setTypeface(TrequoType.display(c));
        t.setTextColor(selected ? PremiumUi.MARK_GOLD
                : ProToolUi.secondary());
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setAutoSizeTextTypeUniformWithConfiguration(10, 15, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        t.setMinWidth(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setMinHeight(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, TOUCH_MIN_DP));
        t.setPadding(PremiumUi.dp(c, 8), PremiumUi.dp(c, 6),
                PremiumUi.dp(c, 8), PremiumUi.dp(c, 6));
        if (selected) {
            GradientDrawable rule = new GradientDrawable();
            rule.setColor(ProToolUi.hairline());
            rule.setCornerRadius(0);
            GradientDrawable under = new GradientDrawable();
            under.setColor(PremiumUi.MARK_GOLD);
            under.setCornerRadius(0);
            LayerDrawable layers = new LayerDrawable(
                    new android.graphics.drawable.Drawable[]{rule, under});
            layers.setLayerGravity(0, Gravity.TOP);
            layers.setLayerHeight(0, Math.max(1, PremiumUi.dp(c, 1)));
            layers.setLayerGravity(1, Gravity.BOTTOM);
            layers.setLayerHeight(1, Math.max(3, PremiumUi.dp(c, 3)));
            layers.setLayerInset(1, PremiumUi.dp(c, 6), 0,
                    PremiumUi.dp(c, 6), 0);
            t.setBackground(layers);
        } else {
            t.setBackground(hairlineTop(c));
        }
        t.setText(t.getText()); // stale-layout guard
    }

    /** Numbered plaque section head: muted numeral column,
     *  cream serif heading words (exact label text kept as
     *  its own view), heading role for TalkBack. */
    static View sectionHead(Context c, String numeral, String label) {
        LinearLayout row = ProToolUi.row(c);
        row.setTag("board-room-" + numeral);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView num = numeral(c, numeral);
        row.addView(num, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, INDEX_NUMERAL_COL_DP), -2));
        TextView head = new TextView(c);
        // DIP cap, not SP (board8): room heads keep the
        // 22dp wall-label voice at XL/DE (Gefahrenzone,
        // Phase & Vorlage) instead of doubling past the
        // numeral column; long heads shrink whole.
        head.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        head.setAutoSizeTextTypeUniformWithConfiguration(16, 22, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        head.setText(PremiumUi.sentenceCase(label));
        head.setTypeface(TrequoType.display(c));
        head.setTextColor(PremiumUi.CREAM);
        head.setAllCaps(false);
        head.setLetterSpacing(0f);
        head.setEllipsize(null);
        TrequoA11y.heading(head);
        row.addView(head, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }
}
