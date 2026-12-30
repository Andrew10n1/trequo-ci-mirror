package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Orbit-pill strip for sibling routes (lane B, video-ui 2026-12-22).
 *
 * <p>Replaces the appended full-width menu buttons MainActivity used to stack
 * under a rendered screen ("Title — long subtitle" rows on decide, session,
 * players and analysehome). The reference grammar is one quiet row of
 * labelled pills with a neighbour peek, not a menu list: each pill shows a
 * short title on one line, the full former label survives as its content
 * description, and the destination is unchanged (re-homed, never removed).
 *
 * <p>Every pill is at least 48dp tall, focusable, button-role for TalkBack,
 * and carries press feedback. The strip scrolls horizontally so long DE
 * titles peek instead of wrapping into a second text line.
 */
final class RoutePills {

    private RoutePills() {
    }

    /**
     * One horizontal pill row. {@code labels} are the short visible titles,
     * {@code descriptions} the full spoken labels (null entry = use the
     * label), {@code actions} the unchanged destinations. Arrays must be
     * the same length; a mismatch is a programming error, not user input.
     */
    static View strip(Context c, String[] labels, String[] descriptions,
                      Runnable[] actions) {
        if (labels.length != actions.length
                || (descriptions != null && descriptions.length != labels.length)) {
            throw new IllegalArgumentException("RoutePills arrays must align");
        }
        float density = c.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final Runnable action = actions[i];
            TextView pill = new TextView(c);
            pill.setText(labels[i]);
            // Never setSingleLine(true) here: it blanked every chip in
            // CI #1103 (TrequoButtons.styleChip) and these route pills
            // rendered as empty plates with only a chevron in
            // renders1122b (Analyse "Study tools", Session top row).
            // Multiline layout + one-line cap + label re-set below is
            // the combination that renders glyphs; the full label
            // stays in the content description when it ellipsizes.
            pill.setSingleLine(false);
            // Ghost hairline pill (TrequoButtons secondary, 48dp) with a
            // quiet drawn chevron: routes read as destinations, not menu
            // rows. Was a flat lavender surface pill, same fill as cards.
            TrequoButtons.styleAction(pill, TrequoButtons.Kind.SECONDARY,
                    PremiumUi.TIFO_GOLD, PremiumUi.TIFO_INK,
                    TrequoTheme.TEXT, PremiumUi.CONTROL_RIM);
            // Square hairline cell (one-piece grammar; was a pill).
            pill.setBackground(TrequoUi.withStates(TrequoButtons.surface(c,
                    android.graphics.Color.TRANSPARENT,
                    PremiumUi.CONTROL_RIM, 0)));
            pill.setTextSize(TrequoButtons.CHIP_LABEL_SP + 1f);
            pill.setSingleLine(false);
            pill.setEllipsize(android.text.TextUtils.TruncateAt.END);
            pill.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            pill.setPadding(PremiumUi.dp(c, 18), TrequoTheme.space(c, 2),
                    PremiumUi.dp(c, 12), TrequoTheme.space(c, 2));
            pill.setCompoundDrawablesWithIntrinsicBounds(null, null,
                    new TrequoButtons.Chevron(density,
                            TrequoButtons.withAlpha(TrequoTheme.TEXT, 0.55f)), null);
            pill.setCompoundDrawablePadding(PremiumUi.dp(c, 6));
            TrequoA11y.buttonRole(pill);
            String spoken = descriptions != null && descriptions[i] != null
                    && !descriptions[i].isEmpty() ? descriptions[i] : labels[i];
            pill.setContentDescription(spoken);
            pill.setClickable(true);
            pill.setFocusable(true);
            pill.setMaxLines(1);
            pill.setIncludeFontPadding(true);
            // Re-set after typeface/size/ellipsize changes: stale text
            // layout is the blank-pill failure (see styleChip).
            pill.setText(labels[i]);
            pill.setOnClickListener(v -> action.run());
            TrequoTheme.pressFeedback(pill);
            // 52dp touch target (secondary-button height), set last so
            // no later styling call can lower it (CI #1035/#1037 pin).
            int minH = Math.round(52 * density);
            pill.setMinHeight(minH);
            pill.setMinimumHeight(minH);
            pill.setMinWidth(Math.round(48 * density));
            pill.setMinimumWidth(Math.round(48 * density));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) p.leftMargin = TrequoTheme.space(c, 2);
            row.addView(pill, p);
        }
        HorizontalScrollView scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false);
        // W5: fading end edge is the neighbour-peek cue that more
        // pills exist off-screen (11-pill Study-tools rail); no stock
        // scrollbar. The scroll container itself is not a focus stop.
        scroll.setHorizontalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(PremiumUi.dp(c, 24));
        scroll.setFocusable(false);
        scroll.setClipToPadding(false);
        int vPad = TrequoTheme.space(c, 2);
        scroll.setPadding(0, vPad, 0, vPad);
        scroll.addView(row, new HorizontalScrollView.LayoutParams(-2, -2));
        LinearLayout.LayoutParams outer = new LinearLayout.LayoutParams(-1, -2);
        outer.setMargins(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
        scroll.setLayoutParams(outer);
        return scroll;
    }
}
