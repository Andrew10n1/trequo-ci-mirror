package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Audit signature loop (14 Dec 2026): selectable chip rows replacing the
 * band/minutes/squad spinners. Named template: "problem door" brief chips
 * (Astryx rule applied manually — template first, PremiumUi tokens only).
 * Sentence-case labels, solid fills, no gradient, no tracked-capital
 * kickers (Hallmark/Unslop tells audited in RECORD.md).
 *
 * <p>Each chip is a real selectable control: 48dp minimum height,
 * {@code setSelected} state announced by TalkBack, content description
 * naming the group, value and selected state. Selection persists to
 * SharedPreferences immediately so the door reopens prefilled.
 */
final class SignatureChips {

    private SignatureChips() {
    }

    interface OnPick {
        void picked(int index);
    }

    /**
     * One labelled chip row. {@code labels} are shown verbatim;
     * {@code descriptions} are the TalkBack names per chip.
     * Returns the row; call {@link #setSelected(LinearLayout, int)} to move
     * the selection from outside (restore/apply-input paths).
     */
    static LinearLayout row(Context c, String groupLabel, List<String> labels,
                            List<String> descriptions, int selected, OnPick onPick) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("signature-chips:" + groupLabel);

        TextView label = new TextView(c);
        label.setText(groupLabel);
        label.setTextSize(PremiumUi.BODY_SP);
        label.setTextColor(TrequoTheme.TEXT_SECONDARY);
        label.setTypeface(TrequoType.sansMedium(c));
        label.setPadding(0, PremiumUi.dp(c, 12), 0, PremiumUi.dp(c, 6));
        box.addView(label);

        HorizontalScrollView scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false);
        // Not a focus stop (redfix86): unlabelled rail, chips are
        // the stops (see ProToolUi.hscroll).
        scroll.setFocusable(false);
        scroll.setFocusableInTouchMode(false);
        LinearLayout chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setTag("signature-chips-row");
        for (int i = 0; i < labels.size(); i++) {
            final int at = i;
            TextView chip = new TextView(c);
            chip.setText(labels.get(i));
            chip.setTextSize(PremiumUi.BODY_SP);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(PremiumUi.dp(c, 48));
            chip.setMinimumWidth(PremiumUi.dp(c, 56));
            chip.setPadding(PremiumUi.dp(c, 16), PremiumUi.dp(c, 10), PremiumUi.dp(c, 16), PremiumUi.dp(c, 10));
            chip.setClickable(true);
            TrequoA11y.buttonRole(chip);
            chip.setFocusable(true);
            chip.setTag(at);
            chip.setContentDescription(descriptions.get(i));
            chip.setOnClickListener(v -> {
                setSelected(box, at);
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (onPick != null) onPick.picked(at);
            });
            TrequoTheme.pressFeedback(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.leftMargin = PremiumUi.dp(c, 8);
            chips.addView(chip, lp);
        }
        scroll.addView(chips);
        box.addView(scroll);
        setSelected(box, selected);
        return box;
    }

    /** Moves selection + TalkBack state; safe on a null/not-yet-built row. */
    static void setSelected(LinearLayout box, int selected) {
        if (box == null) return;
        LinearLayout chips = findChips(box);
        if (chips == null) return;
        for (int i = 0; i < chips.getChildCount(); i++) {
            View child = chips.getChildAt(i);
            boolean on = i == selected;
            child.setSelected(on);
            if (child instanceof TextView) paint((TextView) child, on);
            String desc = String.valueOf(child.getContentDescription());
            String base = desc.replace(", selected", "").replace(", not selected", "");
            child.setContentDescription(base + (on ? ", selected" : ", not selected"));
        }
    }

    static int selectedIndex(LinearLayout box) {
        LinearLayout chips = box == null ? null : findChips(box);
        if (chips == null) return -1;
        for (int i = 0; i < chips.getChildCount(); i++) {
            if (chips.getChildAt(i).isSelected()) return i;
        }
        return -1;
    }

    private static LinearLayout findChips(LinearLayout box) {
        for (int i = 0; i < box.getChildCount(); i++) {
            View child = box.getChildAt(i);
            if (child instanceof HorizontalScrollView) {
                View inner = ((HorizontalScrollView) child).getChildAt(0);
                if (inner instanceof LinearLayout) return (LinearLayout) inner;
            }
        }
        return null;
    }

    private static void paint(TextView chip, boolean on) {
        // One chip treatment app-wide (TrequoButtons): cream selected pill
        // with check, ghost hairline unselected, Hanken type. Was a
        // small-radius deep-purple/gold rectangle in sans-serif-medium with
        // a bold toggle that shifted chip widths on selection.
        TrequoButtons.styleChip(chip, on, PremiumUi.CREAM, PremiumUi.TIFO_INK,
                TrequoTheme.TEXT, PremiumUi.CONTROL_RIM);
        chip.setTextSize(PremiumUi.BODY_SP);
        chip.setMinimumWidth(PremiumUi.dp(chip.getContext(), 56));
        chip.setPadding(PremiumUi.dp(chip.getContext(), on ? 14 : 16), PremiumUi.dp(chip.getContext(), 10),
                PremiumUi.dp(chip.getContext(), 16), PremiumUi.dp(chip.getContext(), 10));
    }

    /* ---------- last-use persistence ---------- */

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext()
                .getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
    }

    static void remember(Context c, String band, int minutes, int squad) {
        prefs(c).edit()
                .putString(SignatureLoop.KEY_BAND, band)
                .putInt(SignatureLoop.KEY_MINUTES, minutes)
                .putInt(SignatureLoop.KEY_SQUAD, squad)
                .apply();
    }

    static String rememberedBand(Context c) {
        try {
            return SignatureLoop.saneBand(prefs(c).getString(SignatureLoop.KEY_BAND, null));
        } catch (ClassCastException e) {
            return SignatureLoop.DEFAULT_BAND;
        }
    }

    static int rememberedMinutes(Context c) {
        try {
            return SignatureLoop.saneChoice(prefs(c).getInt(SignatureLoop.KEY_MINUTES, 0),
                    SignatureLoop.MINUTE_OPTIONS, SignatureLoop.DEFAULT_MINUTES);
        } catch (ClassCastException e) {
            return SignatureLoop.DEFAULT_MINUTES;
        }
    }

    static int rememberedSquad(Context c) {
        try {
            return SignatureLoop.saneChoice(prefs(c).getInt(SignatureLoop.KEY_SQUAD, 0),
                    SignatureLoop.SQUAD_OPTIONS, SignatureLoop.DEFAULT_SQUAD);
        } catch (ClassCastException e) {
            return SignatureLoop.DEFAULT_SQUAD;
        }
    }

}
