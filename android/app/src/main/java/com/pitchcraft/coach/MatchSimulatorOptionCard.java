package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Plaque-row simulator option, split from MatchSimulatorScreen
 * (C-13 god-file paydown, solve-partials 2026-12-22). GOLD/CREAM were the
 * screen's aliases for EditorialUi.GOLD/CREAM. */
final class MatchSimulatorOptionCard {
    private MatchSimulatorOptionCard() {}

    /** A substitution option: its id is the engine's OPTION_SUB_FRESH_LEGS. Never the label. */
    static boolean isSubOption(SimOption o) {
        return o != null && MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS.equals(o.id);
    }

    /** Icon-first option card: a big glyph, a short label, and the detail only when it adds something. */
    static LinearLayout optionCard(Context context, SimOption o, boolean isSub, boolean disabled) {
        return optionCard(context, o, isSub, disabled, "");
    }

    /** Numbered decision index row: muted numeral column like
     *  the desk index, serif label, kind in words, gold only as
     *  the selected hairline (rowChrome, set by the caller). */
    static LinearLayout optionCard(Context context, SimOption o, boolean isSub,
            boolean disabled, String numeral) {
        return optionCard(context, o, isSub, disabled, numeral, false);
    }

    /** Selected option: gold hairline plus the visible selected
     *  word beside its kind -- never colour or alpha alone. */
    static LinearLayout optionCard(Context context, SimOption o, boolean isSub,
            boolean disabled, String numeral, boolean selected) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int p = TrequoTheme.space(context, 3);
        card.setPadding(0, p, 0, p);
        card.setMinimumHeight(PremiumUi.dp(context, MatchLabExhibit.PLAQUE_MIN_DP));
        MatchLabExhibit.rowChrome(card, selected);
        card.setClickable(true);
        TrequoA11y.buttonRole(card);
        card.setFocusable(true);
        if (numeral != null && !numeral.isEmpty()) {
            TextView n = TrequoUi.text(context, numeral,
                    TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
            n.setEllipsize(null);
            card.addView(n, new LinearLayout.LayoutParams(
                    PremiumUi.dp(context, MatchLabExhibit.INDEX_NUMERAL_COL_DP), -2));
        }
        LinearLayout text = new LinearLayout(context);
        text.setOrientation(LinearLayout.VERTICAL);
        boolean germanKind = AppLanguage.german(context);
        TextView kind = TrequoUi.text(context,
                kindWord(o, germanKind) + (selected
                        ? "  \u00b7  " + MatchLabExhibit.playWord(
                                "selected", germanKind) : ""),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        kind.setEllipsize(null);
        kind.setTag("sim.option.kind");
        text.addView(kind);
        TextView label = TrequoUi.text(context, o.label == null ? "" : o.label, 19f, disabled ? TrequoTheme.TEXT_MUTED : EditorialUi.CREAM, true);
        label.setTypeface(TrequoType.display(context));
        label.setEllipsize(null);
        text.addView(label);
        String detail = o.detail == null ? "" : o.detail;
        boolean german = AppLanguage.german(context);
        if (isSub && disabled) detail = (detail.isEmpty() ? "" : detail + "  ·  ")
                + (german ? "Keine Wechsel mehr (5/5 genutzt)"
                        : "No subs left (5/5 used)");
        if (!detail.isEmpty()) text.addView(TrequoUi.text(context, detail, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        card.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        card.setContentDescription((numeral == null || numeral.isEmpty()
                        ? "" : numeral + ". ")
                + kindWord(o, german) + ". "
                + (o.label == null ? "" : o.label)
                + (detail.isEmpty() ? "" : ". " + detail)
                + (selected ? (german ? ". Ausgewählt." : ". Selected.") : "")
                + (disabled ? (german ? ". Nicht verfügbar." : ". Unavailable.") : ""));
        if (disabled) {
            card.setEnabled(false);
            card.setAlpha(0.45f);
        }
        return card;
    }

    /** Decision kind in words EN+DE, from the engine OPTION_*
     *  id -- never a glyph, never an emoji, never colour-only. */
    static String kindWord(SimOption o, boolean german) {
        String id = o == null ? "" : o.id;
        switch (id) {
            case MatchSimulatorEngine.OPTION_PRESS_HIGH:
            case MatchSimulatorEngine.OPTION_COUNTER_PRESS:
            case MatchSimulatorEngine.OPTION_KEEP_INTENSITY:
            case MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL:
                return german ? "Vorwärts" : "Forward";
            case MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS:
                return german ? "Wechsel" : "Substitution";
            case MatchSimulatorEngine.OPTION_DROP_DEEP:
            case MatchSimulatorEngine.OPTION_KEEP_SHAPE:
            case MatchSimulatorEngine.OPTION_PULL_BACK:
            case MatchSimulatorEngine.OPTION_PROTECT_LEAD:
                return german ? "Sichern" : "Secure";
            case MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE:
                return german ? "Restverteidigung" : "Rest defence";
            case MatchSimulatorEngine.OPTION_HOLD_POSSESSION:
            case MatchSimulatorEngine.OPTION_PLAY_THROUGH:
            case MatchSimulatorEngine.OPTION_GO_LONG:
                return german ? "Ballbesitz" : "Possession";
            case MatchSimulatorEngine.OPTION_SWITCH_PLAY:
                return german ? "Verlagern" : "Switch play";
            default:
                return german ? "Entscheidung" : "Decision";
        }
    }

    /** Compat name kept for the screen delegate; returns the
     *  kind word, no glyph is drawn anywhere in the family. */
    static String iconFor(SimOption o) {
        return kindWord(o, false);
    }
}
