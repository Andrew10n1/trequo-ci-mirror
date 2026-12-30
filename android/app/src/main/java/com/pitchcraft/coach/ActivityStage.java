package com.pitchcraft.coach;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Checkable;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
/**
 * R9 closure cluster C (12 Dec 2026): the shared presentation kit for the
 * standalone activities and the Create/GameModel/GameLab surfaces, built on
 * the R4 {@link PremiumUi} tokens and the R5 {@link PremiumShell} sheet /
 * banner / state builders — depended on, never duplicated.
 *
 * <p>Design law (owner: complete redesign, premium, immersive, visual;
 * text-heavy/basic fails): every surface leads with a masthead headline,
 * labels and numbers; the visual (pitch, diagram, still, strip) is the
 * hero; prose lives in a {@link #drawer} the reader opens; one gold action
 * per plate; 56dp touch targets; no generic cards, no stock dialogs, no
 * system Toasts. Honesty copy is never deleted — it is shortened, kept
 * beside the graphic it qualifies, or moved into a drawer.
 *
 * <p>Presentation only: no logic, intent, extra, lifecycle or data change
 * lives here. Callers keep owning all of that.
 */
final class ActivityStage {
    private ActivityStage() {
    }
    // ---- Pure helpers (unit-tested) ----
    /** Progress share for a rail, clamped; an empty set reads as 0, never NaN. */
    static float progressShare(int done, int total) {
        if (total <= 0) return 0f;
        return PremiumUi.clampShare(done / (float) total);
    }
    /** Two-digit index for ruled lists ("01"); past 99 the number stands as-is. */
    static String index(int oneBased) {
        if (oneBased < 1) return "00";
        return oneBased < 10 ? "0" + oneBased : String.valueOf(oneBased);
    }

    /** One-line label: whitespace collapsed, hard cap, no mid-word cut when avoidable. */
    static String oneLine(String s, int maxChars) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        if (maxChars <= 0 || t.length() <= maxChars) return t;
        int cut = t.lastIndexOf(' ', maxChars);
        if (cut < maxChars / 2) cut = maxChars;
        return t.substring(0, cut).trim() + "…";
    }

    /** Above-fold budget check, delegated to the R4 rule (labels 6, captions 12). */
    static boolean withinBudget(String s, int maxWords) {
        return PremiumUi.withinTextBudget(s, maxWords);
    }

    /** Step dots filled for a 1-based step of n, clamped to the strip. */
    static int stepFilled(int stepOneBased, int steps) {
        return PremiumUi.dotsFilled(stepOneBased, steps);
    }

    // ---- Primitives ----

    static GradientDrawable plate(Context c, int fill, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(PremiumUi.dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, PremiumUi.dp(c, 1) / 2), stroke);
        return g;
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        return TrequoUi.text(c, s, sp, color, bold);
    }

    /** Gold hairline rule, full width or a short accent tick. */
    static View rule(Context c, boolean accent) {
        View v = new View(c);
        v.setBackgroundColor(accent ? PremiumUi.GOLD : PremiumUi.HAIRLINE);
        if (accent) v.setAlpha(0.9f);
        return v;
    }

    static LinearLayout.LayoutParams lp(int w, int h, int topDp, Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = PremiumUi.dp(c, topDp);
        return p;
    }

    /**
     * Masthead for a standalone surface: tracked gold kicker, display
     * headline (serif), optional numeral/stat line, gold tick. No dek
     * paragraph — explanation goes in a drawer below the visual.
     */
    static LinearLayout masthead(Context c, String kicker, String headline, String statLine) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, PremiumUi.dp(c, 6), 0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        box.addView(PremiumUi.kicker(c, kicker == null ? "" : kicker.toUpperCase(java.util.Locale.ROOT)));
        TextView h = text(c, headline, PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true);
        h.setTypeface(EditorialUi.display(c));
        h.setLineSpacing(0, 0.98f);
        h.setMaxLines(3);
        box.addView(h, lp(-1, -2, 6, c));
        if (statLine != null && !statLine.isEmpty()) {
            TextView s = text(c, statLine, PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            s.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            box.addView(s, lp(-1, -2, 8, c));
        }
        box.addView(rule(c, true), lp(PremiumUi.dp(c, 56), PremiumUi.dp(c, 3), PremiumUi.BLOCK_GAP_DP, c));
        box.setContentDescription(headline + (statLine == null || statLine.isEmpty() ? "" : ". " + statLine));
        return box;
    }

    /** Numbered section head (R4) with air above — the only heading rhythm. */
    static LinearLayout section(Context c, String number, String title) {
        return PremiumUi.sectionHead(c, number, title);
    }

    /**
     * Prose drawer: a 56dp ruled row (label + chevron) that expands to the
     * full text on tap. This is where explanation lives now — present,
     * honest, one tap away, never a wall above the fold. TalkBack hears
     * the label and the expanded state; the body keeps its own text.
     */
    static LinearLayout drawer(Context c, String label, String body) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        head.setPadding(0, PremiumUi.dp(c, 8), 0, PremiumUi.dp(c, 8));
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        TextView kick = PremiumUi.kicker(c, label == null ? "" : label.toUpperCase(java.util.Locale.ROOT));
        head.addView(kick, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView chev = text(c, "›", 22, PremiumUi.GOLD, true);
        chev.setGravity(Gravity.CENTER);
        head.addView(chev, new LinearLayout.LayoutParams(PremiumUi.dp(c, 32), -2));
        TextView prose = text(c, body == null ? "" : body, PremiumUi.BODY_SP,
                TrequoTheme.TEXT_SECONDARY, false);
        prose.setLineSpacing(0, 1.3f);
        prose.setPadding(0, 0, 0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        prose.setVisibility(View.GONE);
        head.setContentDescription(head.getContext().getString(R.string.ui_tap_expand_cd, label));
        TrequoA11y.heading(head);
        head.setOnClickListener(v -> {
            boolean show = prose.getVisibility() != View.VISIBLE;
            prose.setVisibility(show ? View.VISIBLE : View.GONE);
            chev.setText(show ? "⌄" : "›");
            head.setContentDescription(head.getContext().getString(show
                    ? R.string.ui_expanded_tap_collapse_cd : R.string.ui_tap_expand_cd, label));
            if (show) SessionMotion.turnPage(prose);
        });
        box.addView(rule(c, false), new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(c, 1) / 2)));
        box.addView(head);
        box.addView(prose);
        return box;
    }

    /** Drawer whose body is a built view (lists, fields) instead of prose. */
    static LinearLayout drawerView(Context c, String label, View body) {
        LinearLayout box = drawer(c, label, "");
        // Replace the (empty) prose slot with the caller's view, same toggle.
        TextView prose = (TextView) box.getChildAt(2);
        box.removeView(prose);
        body.setVisibility(View.GONE);
        box.addView(body);
        LinearLayout head = (LinearLayout) box.getChildAt(1);
        TextView chev = (TextView) head.getChildAt(1);
        head.setOnClickListener(v -> {
            boolean show = body.getVisibility() != View.VISIBLE;
            body.setVisibility(show ? View.VISIBLE : View.GONE);
            chev.setText(show ? "⌄" : "›");
            head.setContentDescription(head.getContext().getString(show
                    ? R.string.ui_expanded_tap_collapse_cd : R.string.ui_tap_expand_cd, label));
            if (show) SessionMotion.turnPage(body);
        });
        return box;
    }

    /**
     * Ruled index row: giant serif index, title, one meta line, optional
     * numeral at the right edge. 56dp+, no card, no paragraph.
     */
    static LinearLayout indexRow(Context c, int oneBased, String title, String meta,
                                 String numeral, Runnable open, String description) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        row.setPadding(0, PremiumUi.dp(c, 10), 0, PremiumUi.dp(c, 10));
        TextView n = text(c, index(oneBased), PremiumUi.TITLE_SP, PremiumUi.GOLD, true);
        n.setTypeface(EditorialUi.display(c));
        n.setIncludeFontPadding(false);
        row.addView(n, new LinearLayout.LayoutParams(PremiumUi.dp(c, 44), -2));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(c, title, 17, TrequoTheme.TEXT, true);
        t.setTypeface(EditorialUi.display(c));
        t.setMaxLines(2);
        words.addView(t);
        if (meta != null && !meta.isEmpty()) {
            TextView m = text(c, meta, PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            m.setLetterSpacing(0.08f);
            m.setMaxLines(1);
            m.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(m, lp(-1, -2, 4, c));
        }
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        if (numeral != null && !numeral.isEmpty()) {
            TextView num = text(c, numeral, PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
            num.setTypeface(EditorialUi.display(c));
            num.setGravity(Gravity.END);
            row.addView(num, new LinearLayout.LayoutParams(-2, -2));
        }
        if (open != null) {
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setOnClickListener(v -> open.run());
            TrequoTheme.pressFeedback(row);
        }
        row.setContentDescription(description == null ? title : description);
        return row;
    }

    /** Deep plate that mounts a visual (pitch/diagram/still) with one caption. */
    static LinearLayout mount(Context c, View visual, String caption) {
        return PremiumUi.pitchMount(c, visual, caption);
    }

    /** Broadcast lower-third plate: gold edge, headline, one line, optional action. */
    static LinearLayout lowerThird(Context c, String kicker, String headline, String line) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        box.setPadding(PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 14),
                PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 14));
        View edge = new View(c);
        edge.setBackgroundColor(PremiumUi.GOLD);
        box.addView(edge, new LinearLayout.LayoutParams(PremiumUi.dp(c, 3), -1));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
        wp.leftMargin = PremiumUi.dp(c, 14);
        if (kicker != null && !kicker.isEmpty()) {
            words.addView(PremiumUi.kicker(c, kicker.toUpperCase(java.util.Locale.ROOT)));
        }
        TextView h = text(c, headline, PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        h.setTypeface(EditorialUi.display(c));
        words.addView(h, lp(-1, -2, 4, c));
        if (line != null && !line.isEmpty()) {
            words.addView(text(c, line, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false),
                    lp(-1, -2, 6, c));
        }
        box.addView(words, wp);
        box.setContentDescription(headline + (line == null || line.isEmpty() ? "" : ". " + line));
        return box;
    }

    /** Step rail: evidence dots + "STEP n OF m" — progress as a graphic. */
    static LinearLayout stepRail(Context c, int stepOneBased, int steps, String label) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(PremiumUi.evidenceDots(c, stepFilled(stepOneBased, steps), steps, null));
        TextView t = PremiumUi.kicker(c, (label == null ? "STEP" : label.toUpperCase(java.util.Locale.ROOT))
                + " " + stepOneBased + " / " + steps);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.leftMargin = PremiumUi.dp(c, 12);
        row.addView(t, tp);
        row.setContentDescription("Step " + stepOneBased + " of " + steps);
        return row;
    }

    /** Gold progress rail (track + fill) for scene/step position. */
    static FrameLayout progressRail(Context c, int done, int total, String description) {
        FrameLayout track = new FrameLayout(c);
        track.setBackground(plate(c, PremiumUi.HAIRLINE, PremiumUi.RADIUS_SMALL_DP, 0));
        View fill = new View(c);
        fill.setBackground(plate(c, PremiumUi.GOLD, PremiumUi.RADIUS_SMALL_DP, 0));
        track.addView(fill, new FrameLayout.LayoutParams(0, PremiumUi.dp(c, 4)));
        track.setContentDescription(description);
        float share = progressShare(done, total);
        track.post(() -> {
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) fill.getLayoutParams();
            p.width = Math.round(track.getWidth() * share);
            fill.setLayoutParams(p);
        });
        return track;
    }

    /** 56dp icon-first transport cell: deep plate, gold hairline when on. */
    static void transportCell(Context c, View cell, boolean on) {
        cell.setMinimumWidth(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        cell.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        cell.setBackground(plate(c, on ? PremiumUi.RAISED : PremiumUi.DEEP,
                PremiumUi.RADIUS_SMALL_DP, on ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
        cell.setSelected(on);
    }

    /** Chip: 56dp, gold fill when selected, quiet deep plate otherwise. */
    static TextView chip(Context c, String label, boolean on, Runnable pick, String description) {
        TextView chip = text(c, label, 13, on ? PremiumUi.DEEP : TrequoTheme.TEXT_SECONDARY, on);
        chip.setGravity(Gravity.CENTER);
        chip.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        chip.setPadding(PremiumUi.dp(c, 16), 0, PremiumUi.dp(c, 16), 0);
        chip.setMaxLines(1);
        chip.setBackground(plate(c, on ? PremiumUi.GOLD : PremiumUi.DEEP,
                PremiumUi.RADIUS_SMALL_DP, on ? 0 : PremiumUi.HAIRLINE));
        chip.setClickable(true);
        TrequoA11y.buttonRole(chip);
        chip.setFocusable(true);
        chip.setSelected(on);
        chip.setContentDescription(description == null
                ? label + (on ? ", selected" : "") : description);
        if (pick != null) chip.setOnClickListener(v -> pick.run());
        return chip;
    }

    /** Input field on the deep plate: 56dp, gold hairline, no stock underline. */
    static void styleInput(EditText field) {
        Context c = field.getContext();
        field.setTextColor(TrequoTheme.TEXT);
        field.setHintTextColor(TrequoTheme.TEXT_MUTED);
        field.setTextSize(PremiumUi.BODY_SP);
        field.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        field.setPadding(PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 10),
                PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, 10));
        field.setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_SMALL_DP, PremiumUi.HAIRLINE));
    }

    static EditText input(Context c, String hint, String description) {
        EditText field = new EditText(c);
        field.setHint(hint);
        field.setSingleLine(true);
        if (description != null) field.setContentDescription(description);
        styleInput(field);
        return field;
    }

    /** Empty/error plate — R5 state screen, never the generic state card. */
    static LinearLayout state(Context c, String kind, String headline, String caption,
                              String actionLabel, Runnable action) {
        return PremiumShell.stateScreen(c, kind, headline, caption, actionLabel, action);
    }

    // ---- Sheets + banner (AlertDialog / Toast replacements) ----

    private static Activity activityOf(Context c) {
        Context cur = c;
        while (cur instanceof android.content.ContextWrapper) {
            if (cur instanceof Activity) return (Activity) cur;
            cur = ((android.content.ContextWrapper) cur).getBaseContext();
        }
        return cur instanceof Activity ? (Activity) cur : null;
    }

    /**
     * Form sheet: headline, caller content, gold confirm over quiet cancel.
     * Same decisions/callbacks as the AlertDialog it replaces. Needs an
     * Activity context (every host here has one); without one it is a no-op
     * rather than a crash — callers keep their fallback message.
     */
    static void formSheet(Context c, String headline, View content, String confirmLabel,
                          Runnable onConfirm, String cancelLabel) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        if (content != null) {
            if (content instanceof EditText) styleInput((EditText) content);
            body.addView(content, new LinearLayout.LayoutParams(-1, -2));
        }
        final Dialog[] holder = new Dialog[1];
        Runnable confirmRun = () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onConfirm != null) onConfirm.run();
        };
        // Destructive form confirms are never gold (P1-10/N-04).
        View confirm = PremiumShell.isDestructiveWording(confirmLabel)
                || PremiumShell.isDestructiveWording(headline)
                ? TrequoUi.destructiveButton(a, confirmLabel, confirmRun)
                : TrequoUi.primaryButton(a, confirmLabel, confirmRun);
        body.addView(confirm, lp(-1, -2, PremiumUi.BLOCK_GAP_DP, a));
        View cancel = TrequoUi.secondaryButton(a, cancelLabel == null ? a.getString(android.R.string.cancel) : cancelLabel,
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        body.addView(cancel, lp(-1, -2, 10, a));
        Dialog dialog = PremiumShell.sheet(a, headline, scrollable(a, body));
        holder[0] = dialog;
        dialog.show();
    }

    /** Confirm sheet (destructive or committing choice) via R5. */
    static void confirmSheet(Context c, String headline, String caption, String confirmLabel,
                             String cancelLabel, Runnable onConfirm) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        PremiumShell.confirm(a, headline, caption, confirmLabel, cancelLabel, onConfirm).show();
    }

    /**
     * Choice sheet: ruled 56dp rows, optional tick state. Replaces
     * setItems / setMultiChoiceItems. Multi-choice keeps the sheet open
     * until Save; single-choice dismisses on pick, as the dialog did.
     */
    static void choiceSheet(Context c, String headline, java.util.List<String> labels,
                            boolean[] checked, java.util.function.IntConsumer onPick,
                            String saveLabel, Runnable onSave) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < labels.size(); i++) {
            final int idx = i;
            String label = labels.get(i);
            LinearLayout row = indexRow(a, i + 1, label,
                    checked == null ? null : (checked[i] ? "LINKED" : "NOT LINKED"),
                    checked == null ? "" : (checked[i] ? "On" : "Off"),
                    () -> {
                        if (checked != null) checked[idx] = !checked[idx];
                        if (onPick != null) onPick.accept(idx);
                        if (checked == null && holder[0] != null) holder[0].dismiss();
                        // Multi-choice toggles update in place (P1-10): the
                        // sheet, its scroll position and TalkBack focus stay;
                        // the row's spoken state is refreshed by the caller
                        // repaint below via the row tag lookup.
                        else if (checked != null) {
                            View rowView = body.getChildAt(idx * 2);
                            if (rowView instanceof LinearLayout) {
                                LinearLayout rowL = (LinearLayout) rowView;
                                boolean de = "de".equals(
                                        java.util.Locale.getDefault().getLanguage());
                                rowL.setContentDescription(label + (checked[idx]
                                        ? (de ? ", verkn\u00fcpft. Tippen zum Trennen."
                                              : ", linked. Tap to unlink.")
                                        : (de ? ", nicht verkn\u00fcpft. Tippen zum Verkn\u00fcpfen."
                                              : ", not linked. Tap to link.")));
                                rowL.setSelected(checked[idx]);
                                // Tick + meta repaint now, not on reopen.
                                if (rowL.getChildCount() > 2
                                        && rowL.getChildAt(2) instanceof TextView) {
                                    ((TextView) rowL.getChildAt(2))
                                            .setText(checked[idx] ? R.string.lint_a_on : R.string.lint_a_off);
                                }
                                if (rowL.getChildCount() > 1
                                        && rowL.getChildAt(1) instanceof LinearLayout) {
                                    LinearLayout words = (LinearLayout) rowL.getChildAt(1);
                                    if (words.getChildCount() > 1
                                            && words.getChildAt(1) instanceof TextView) {
                                        ((TextView) words.getChildAt(1)).setText(
                                                checked[idx] ? R.string.lint_a_linked : R.string.lint_a_not_linked);
                                    }
                                }
                                rowL.invalidate();
                            }
                        }
                    },
                    label + (checked == null ? "" : checked[i] ? ", linked. Tap to unlink."
                            : ", not linked. Tap to link."));
            body.addView(row);
            body.addView(rule(a, false),
                    new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
        }
        if (checked != null && saveLabel != null) {
            View save = TrequoUi.primaryButton(a, saveLabel, () -> {
                if (holder[0] != null) holder[0].dismiss();
                if (onSave != null) onSave.run();
            });
            body.addView(save, lp(-1, -2, PremiumUi.BLOCK_GAP_DP, a));
        }
        View close = TrequoUi.secondaryButton(a, checked == null ? a.getString(R.string.shell_close)
                    : a.getString(android.R.string.cancel),
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        body.addView(close, lp(-1, -2, 10, a));
        Dialog dialog = PremiumShell.sheet(a, headline, scrollable(a, body));
        holder[0] = dialog;
        dialog.show();
    }

    private static ScrollView scrollable(Activity a, View body) {
        ScrollView scroll = PremiumShell.cappedScroll(a, body);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return scroll;
    }

    /** Explicit destructive confirm (P1-10/N-04): never gold, whatever
     *  the verb. Destructive callers use this, not the wording guess. */
    static void confirmSheetDestructive(Context c, String headline, String caption,
                                        String confirmLabel, String cancelLabel,
                                        Runnable onConfirm) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        PremiumShell.confirmDestructive(a, headline, caption, confirmLabel,
                cancelLabel, onConfirm).show();
    }

    /** Explicit destructive confirm with cancel side effect. */
    static void confirmSheetDestructive(Context c, String headline, String caption,
                                        String confirmLabel, String cancelLabel,
                                        Runnable onConfirm, Runnable onCancel) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        PremiumShell.confirmDestructive(a, headline, caption, confirmLabel,
                cancelLabel, onConfirm, onCancel).show();
    }

    /** Confirm sheet whose cancel path carries a side effect (see PremiumShell). */
    static void confirmSheet(Context c, String headline, String caption, String confirmLabel,
                             String cancelLabel, Runnable onConfirm, Runnable onCancel) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        PremiumShell.confirm(a, headline, caption, confirmLabel, cancelLabel, onConfirm, onCancel).show();
    }

    /**
     * Three-way confirm sheet: gold confirm, a quiet extra action (the stock
     * dialog's neutral button, e.g. "Export first"), then cancel. The extra
     * action dismisses first, exactly as the neutral button did.
     */
    static void confirmSheet(Context c, String headline, String caption, String confirmLabel,
                             String extraLabel, Runnable onExtra,
                             String cancelLabel, Runnable onConfirm) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        if (caption != null && !caption.isEmpty()) {
            body.addView(text(a, caption, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false), new LinearLayout.LayoutParams(-1, -2));
        }
        final Dialog[] holder = new Dialog[1];
        Runnable confirmRun = () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onConfirm != null) onConfirm.run();
        };
        // Destructive form confirms are never gold (P1-10/N-04).
        View confirm = PremiumShell.isDestructiveWording(confirmLabel)
                || PremiumShell.isDestructiveWording(headline)
                ? TrequoUi.destructiveButton(a, confirmLabel, confirmRun)
                : TrequoUi.primaryButton(a, confirmLabel, confirmRun);
        body.addView(confirm, lp(-1, -2, PremiumUi.BLOCK_GAP_DP, a));
        View extra = TrequoUi.secondaryButton(a, extraLabel, () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onExtra != null) onExtra.run();
        });
        body.addView(extra, lp(-1, -2, 10, a));
        View cancel = TrequoUi.secondaryButton(a, cancelLabel == null ? a.getString(android.R.string.cancel) : cancelLabel,
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        body.addView(cancel, lp(-1, -2, 10, a));
        Dialog dialog = PremiumShell.sheet(a, headline, scrollable(a, body));
        holder[0] = dialog;
        dialog.show();
    }

    /** Form sheet with a caption line above the field (stock title+message+view). */
    static void formSheet(Context c, String headline, String caption, View content,
                          String confirmLabel, Runnable onConfirm, String cancelLabel) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        if (caption != null && !caption.isEmpty()) {
            body.addView(text(a, caption, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false), new LinearLayout.LayoutParams(-1, -2));
        }
        if (content != null) {
            if (content instanceof EditText) styleInput((EditText) content);
            body.addView(content, lp(-1, -2, PremiumUi.BLOCK_GAP_DP, a));
        }
        final Dialog[] holder = new Dialog[1];
        Runnable confirmRun = () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onConfirm != null) onConfirm.run();
        };
        // Destructive form confirms are never gold (P1-10/N-04).
        View confirm = PremiumShell.isDestructiveWording(confirmLabel)
                || PremiumShell.isDestructiveWording(headline)
                ? TrequoUi.destructiveButton(a, confirmLabel, confirmRun)
                : TrequoUi.primaryButton(a, confirmLabel, confirmRun);
        body.addView(confirm, lp(-1, -2, PremiumUi.BLOCK_GAP_DP, a));
        View cancel = TrequoUi.secondaryButton(a, cancelLabel == null ? a.getString(android.R.string.cancel) : cancelLabel,
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        body.addView(cancel, lp(-1, -2, 10, a));
        Dialog dialog = PremiumShell.sheet(a, headline, scrollable(a, body));
        holder[0] = dialog;
        dialog.show();
    }

    /** Form sheet with a quiet extra action (stock neutral button, e.g. Delete a note). */
    static void formSheet(Context c, String headline, View content, String confirmLabel,
                          Runnable onConfirm, String extraLabel, Runnable onExtra,
                          String cancelLabel) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        if (content != null) {
            if (content instanceof EditText) styleInput((EditText) content);
            body.addView(content, new LinearLayout.LayoutParams(-1, -2));
        }
        final Dialog[] holder = new Dialog[1];
        Runnable confirmRun = () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onConfirm != null) onConfirm.run();
        };
        // Destructive form confirms are never gold (P1-10/N-04).
        View confirm = PremiumShell.isDestructiveWording(confirmLabel)
                || PremiumShell.isDestructiveWording(headline)
                ? TrequoUi.destructiveButton(a, confirmLabel, confirmRun)
                : TrequoUi.primaryButton(a, confirmLabel, confirmRun);
        body.addView(confirm, lp(-1, -2, PremiumUi.BLOCK_GAP_DP, a));
        View extra = TrequoUi.secondaryButton(a, extraLabel, () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onExtra != null) onExtra.run();
        });
        body.addView(extra, lp(-1, -2, 10, a));
        View cancel = TrequoUi.secondaryButton(a, cancelLabel == null ? a.getString(android.R.string.cancel) : cancelLabel,
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        body.addView(cancel, lp(-1, -2, 10, a));
        Dialog dialog = PremiumShell.sheet(a, headline, scrollable(a, body));
        holder[0] = dialog;
        dialog.show();
    }

    /**
     * Single-choice sheet with the current pick ticked (stock
     * setSingleChoiceItems): ruled rows, dismiss on pick, Close to leave
     * the current value untouched.
     */
    static void singleChoiceSheet(Context c, String headline, java.util.List<String> labels,
                                  int currentIndex, java.util.function.IntConsumer onPick) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < labels.size(); i++) {
            final int idx = i;
            String label = labels.get(i);
            boolean current = idx == currentIndex;
            LinearLayout row = indexRow(a, i + 1, label, current ? "CURRENT" : null,
                    current ? "\u2713" : "\u203a",
                    () -> {
                        if (holder[0] != null) holder[0].dismiss();
                        if (onPick != null) onPick.accept(idx);
                    },
                    label + (current ? ", current choice" : ""));
            body.addView(row);
            body.addView(rule(a, false),
                    new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
        }
        View close = TrequoUi.secondaryButton(a, a.getString(R.string.shell_close),
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        body.addView(close, lp(-1, -2, 10, a));
        Dialog dialog = PremiumShell.sheet(a, headline, scrollable(a, body));
        holder[0] = dialog;
        dialog.show();
    }

    /**
     * Info sheet: headline, caption, one gold action, no cancel — for the
     * stock one-button non-cancelable dialog. Back / outside tap do not
     * dismiss it; the action is the only way out, as before.
     */
    static void infoSheet(Context c, String headline, String caption,
                          String actionLabel, Runnable onAction) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed())) return;
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        if (caption != null && !caption.isEmpty()) {
            body.addView(text(a, caption, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false), new LinearLayout.LayoutParams(-1, -2));
        }
        final Dialog[] holder = new Dialog[1];
        View action = TrequoUi.primaryButton(a, actionLabel, () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onAction != null) onAction.run();
        });
        body.addView(action, lp(-1, -2, PremiumUi.BLOCK_GAP_DP, a));
        Dialog dialog = PremiumShell.sheet(a, headline, scrollable(a, body));
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);
        holder[0] = dialog;
        dialog.show();
    }

    /**
     * Premium choice field: the stock Spinner dropdown, replaced. A raised
     * secondary plate showing the current label; tapping opens the
     * single-choice sheet. Selection reads/writes keep the Spinner-shaped
     * accessors callers already use, so no caller's logic changes.
     */
    static final class ChoiceField extends TextView {
        private final String headline;
        private final String[] labels;
        private int index;
        private java.util.function.IntConsumer onPick;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        ChoiceField(Context c) { this(c, "", new String[0], 0, i -> { }); }

        ChoiceField(Context c, String headline, String[] labels, int selectedIndex,
                    java.util.function.IntConsumer onPick) {
            super(c);
            this.headline = headline;
            this.labels = labels == null ? new String[0] : labels;
            this.index = clamp(selectedIndex);
            this.onPick = onPick;
            setTextSize(TrequoTheme.TEXT_CONTROL);
            setTextColor(TrequoTheme.TEXT);
            setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                    android.graphics.Typeface.NORMAL));
            setGravity(Gravity.CENTER_VERTICAL);
            setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            int h = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
            setPadding(h, PremiumUi.dp(c, 10), h, PremiumUi.dp(c, 10));
            setBackground(plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_SMALL_DP, PremiumUi.HAIRLINE));
            setClickable(true);
            setFocusable(true);
            TrequoA11y.buttonRole(this);
            paint();
            setOnClickListener(v -> singleChoiceSheet(getContext(), this.headline,
                    java.util.Arrays.asList(this.labels), this.index, picked -> {
                        this.index = clamp(picked);
                        paint();
                        if (this.onPick != null) this.onPick.accept(this.index);
                    }));
            TrequoTheme.pressFeedback(this);
        }

        private int clamp(int i) {
            return labels.length == 0 ? 0 : Math.max(0, Math.min(labels.length - 1, i));
        }

        private void paint() {
            String label = labels.length == 0 ? "" : labels[index];
            setText(getContext().getString(R.string.ui_disclosure_label, label, "\u25be"));
            setContentDescription(getContext().getString(R.string.ui_choose_cd,
                    headline == null || headline.isEmpty()
                            ? getContext().getString(R.string.ui_choose) : headline, label));
        }

        int getSelectedItemPosition() { return index; }

        Object getSelectedItem() { return labels.length == 0 ? null : labels[index]; }

        void setSelection(int i) { index = clamp(i); paint(); }

        void setOnPick(java.util.function.IntConsumer pick) { this.onPick = pick; }

        int getCount() { return labels.length; }

        Object getItemAtPosition(int i) {
            return i >= 0 && i < labels.length ? labels[i] : null;
        }
    }

    /** Choice field over {@code labels}; {@code onPick} may be null (read on demand). */
    static ChoiceField choiceField(Context c, String headline, String[] labels,
                                   int selectedIndex, java.util.function.IntConsumer onPick) {
        return new ChoiceField(c, headline, labels, selectedIndex, onPick);
    }

    /**
     * The one transient-message surface: R5 banner plate, polite live
     * region + TalkBack announcement, removed after a beat, replacing any
     * banner already showing. Every caller lands here — PremiumUi.toast,
     * MainActivity.toast, AnalyseStage.notify, FeedbackStage.banner and
     * PremiumUi.notify all delegate — so no second plate, host
     * or timing can drift apart. When the shell's banner host is present
     * (MainActivity: inset-aware, clear of the dock/rail) the plate goes
     * there; other activities get the same plate pinned to the decor.
     * The message and its meaning are the caller's, unchanged.
     */
    static void banner(Context c, String message) {
        // Audit P1-11: failures persist until dismissed; confirmations keep
        // the 3.2s dwell. Callers that know it is an error should prefer
        // bannerError with a retry.
        banner(c, message, null, null, isFailureWording(message) ? 0 : 3200);
    }

    /** Failure wording EN+DE (P1-11). Pure. */
    static boolean isFailureWording(String message) {
        if (message == null) return false;
        String m = message.toLowerCase(java.util.Locale.ROOT);
        return m.contains("not saved") || m.contains("could not")
                || m.contains("failed") || m.contains("error")
                || m.contains("no connection") || m.contains("unavailable")
                || m.contains("invalid") || m.contains("try again")
                || m.contains("nicht gespeichert") || m.contains("fehlgeschlagen")
                || m.contains("konnte nicht") || m.contains("fehler")
                || m.contains("keine verbindung") || m.contains("nicht verf\u00fcgbar")
                || m.contains("ung\u00fcltig") || m.contains("erneut versuchen");
    }

    /** Explicit error flag (N-04): callers that know, say so. */
    static void banner(Context c, String message, boolean isError) {
        banner(c, message, null, null, isError ? 0 : 3200);
    }

    /** Connectivity pre-flight (P2-04): unknown counts as online,
     *  the attempt itself reports the real failure. One copy. */
    static boolean online(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            android.net.Network network = cm.getActiveNetwork();
            if (network == null) return false;
            android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(network);
            return caps == null || caps.hasCapability(
                    android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            return true;
        }
    }

    /** Persistent error plate with optional Retry (P1-11). Never auto-dismisses. */
    static void bannerError(Context c, String message, Runnable retry) {
        banner(c, message, retry == null ? null : c.getString(R.string.shell_retry), retry, 0);
    }

    /**
     * The same one plate with a single action (Undo / Retry): the action
     * form DrillPreviewPicker used to hand-roll on the decor with its own
     * plate, host, timing and role-less TextView. Same host, replacement,
     * live region and announcement as {@link #banner(Context, String)};
     * only the dwell is the caller's, because an undo needs longer to
     * reach than a confirmation needs to read. Tapping the action
     * dismisses the plate first, then runs it.
     */
    static void banner(Context c, String message, String actionLabel,
                       Runnable action, long millis) {
        Activity a = activityOf(c);
        if (a == null || (a.isFinishing() || a.isDestroyed()) || message == null || message.isEmpty()) return;
        if (a.getWindow() == null) return;
        ViewGroup decor = (ViewGroup) ShellInsets.decorView(a);
        LinearLayout plateView = PremiumShell.banner(a, message);
        if (actionLabel != null && action != null) {
            TextView act = text(a, actionLabel, PremiumUi.BODY_SP, PremiumUi.GOLD, true);
            act.setGravity(Gravity.CENTER);
            act.setMinHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
            act.setMinimumHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
            act.setMinWidth(PremiumUi.dp(a, 96));
            act.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 4), PremiumUi.dp(a, 8));
            act.setClickable(true);
            act.setFocusable(true);
            act.setContentDescription(actionLabel + ". " + message);
            TrequoA11y.buttonRole(act);
            act.setOnClickListener(v -> {
                if (plateView.getParent() instanceof ViewGroup) {
                    ((ViewGroup) plateView.getParent()).removeView(plateView);
                }
                action.run();
            });
            plateView.addView(act);
        }
        plateView.setTag("activity-stage-banner");
        if (millis <= 0) plateView.setTag(R.id.banner_persistent, "persistent");
        // Queue, never evict (P1-11/N-06): a persistent error stays
        // until dismissed, a second persistent queues under the first,
        // a confirmation queues under both -- on every host, decor
        // fallback included. Same message twice is one plate.
        View host0 = decor.findViewWithTag(PremiumShell.TAG_BANNER_HOST);
        ViewGroup queueHost = host0 instanceof ViewGroup ? (ViewGroup) host0 : decor;
        for (int i = 0; i < queueHost.getChildCount(); i++) {
            View child = queueHost.getChildAt(i);
            if ("activity-stage-banner".equals(child.getTag())
                    && message.equals(child.getContentDescription())) {
                return;
            }
        }
        // Cap the stack at three by dropping the oldest TRANSIENT only.
        int plates = 0;
        View oldestTransient = null;
        for (int i = 0; i < queueHost.getChildCount(); i++) {
            View child = queueHost.getChildAt(i);
            if (!"activity-stage-banner".equals(child.getTag())) continue;
            plates++;
            if (oldestTransient == null
                    && !"persistent".equals(child.getTag(R.id.banner_persistent))) {
                oldestTransient = child;
            }
        }
        if (plates >= 3 && oldestTransient != null) {
            queueHost.removeView(oldestTransient);
        }
        // Polite live region set BEFORE the plate lands, so queued
        // plates announce too (N-06).
        plateView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (millis <= 0) {
            TextView dismiss = text(a, a.getString(R.string.shell_dismiss),
                    PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, true);
            dismiss.setGravity(Gravity.CENTER);
            dismiss.setMinWidth(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
            dismiss.setMinHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
            dismiss.setPadding(PremiumUi.dp(a, 8), PremiumUi.dp(a, 8), PremiumUi.dp(a, 4), PremiumUi.dp(a, 8));
            dismiss.setClickable(true);
            dismiss.setFocusable(true);
            dismiss.setContentDescription(a.getString(R.string.shell_dismiss));
            TrequoA11y.buttonRole(dismiss);
            dismiss.setOnClickListener(v -> {
                if (plateView.getParent() instanceof ViewGroup) {
                    ((ViewGroup) plateView.getParent()).removeView(plateView);
                }
            });
            plateView.addView(dismiss);
        }
        if (host0 instanceof ViewGroup) {
            ((ViewGroup) host0).addView(plateView);
        } else {
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
            int m = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
            p.setMargins(m, 0, m, PremiumUi.dp(a, 88));
            decor.addView(plateView, p);
        }
        SessionMotion.bannerIn(plateView);
        if (millis <= 0) return; // persistent until dismissed / replaced
        plateView.postDelayed(() -> {
            if (plateView.getParent() instanceof ViewGroup) {
                ((ViewGroup) plateView.getParent()).removeView(plateView);
            }
        }, millis);
    }

    // ---- Tick / radio rows (stock CheckBox / RadioButton replacements) ----

    /**
     * Premium tick row: chalk mark (box for multi-choice, circle for
     * single-choice) + label on the raised plate, gold edge when marked —
     * the DecisionTrainer chalk-row grammar as the one shared control, so
     * no stock CheckBox/RadioButton remains anywhere, lesson surfaces
     * included.
     * TalkBack keeps the native semantics: checkable node, CheckBox /
     * RadioButton class, and a spoken label carrying the ticked state.
     * The label text is the caller's, unchanged.
     */
    static final class TickRow extends LinearLayout implements Checkable {
        interface OnCheckedChangeListener {
            void onCheckedChanged(TickRow row, boolean checked);
        }

        private final boolean radio;
        private final boolean plated;
        private final ChalkUi.ChalkMark mark;
        private final TextView label;
        private boolean checked;
        private String spokenBase;
        private OnCheckedChangeListener listener;
        private OnClickListener callerClick;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        TickRow(Context c) { this(c, false, false); }

        TickRow(Context c, boolean radio, boolean plated) {
            super(c);
            this.radio = radio;
            this.plated = plated;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(PremiumUi.dp(c, 48));
            setClickable(true);
            // Checkable role, not Button: CheckBox/RadioButton class +
            // live checked state via the one central delegate.
            TrequoA11y.checkableRole(this, radio, () -> checked);
            setFocusable(true);
            if (plated) {
                setPadding(PremiumUi.dp(c, 14), PremiumUi.dp(c, 10), PremiumUi.dp(c, 14), PremiumUi.dp(c, 10));
            }
            mark = new ChalkUi.ChalkMark(c,
                    radio ? ChalkUi.ChalkMark.CIRCLE : ChalkUi.ChalkMark.BOX);
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(mark);
            label = text(c, "", PremiumUi.BODY_SP, TrequoTheme.TEXT, false);
            // The row speaks label + ticked state as one stop; the drawn
            // label must not be a second, stateless TalkBack stop.
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.leftMargin = PremiumUi.dp(c, 10);
            addView(label, lp);
            super.setOnClickListener(v -> {
                if (radio) {
                    if (getParent() instanceof RadioRowGroup) {
                        ((RadioRowGroup) getParent()).select(this);
                    } else {
                        setChecked(true);
                    }
                } else {
                    toggle();
                }
                if (callerClick != null) callerClick.onClick(v);
            });
            refresh();
        }

        /**
         * The stock CheckBox/RadioButton (TextView) min-height call sites
         * already make, in px: a floor under the row height (48dp at the
         * smallest call sites, 72dp where the caller asks for more),
         * clamped so the 48dp touch target can never shrink. LinearLayout
         * honours the minimum height in onMeasure.
         */
        void setMinHeight(int px) {
            setMinimumHeight(Math.max(px, PremiumUi.dp(getContext(), 48)));
            requestLayout();
        }

        void setText(CharSequence value) {
            label.setText(value);
            if (spokenBase == null) refreshSpoken();
        }

        CharSequence getText() {
            return label.getText();
        }

        void setTextColor(int color) {
            label.setTextColor(color);
        }

        void setTextSize(float sp) {
            label.setTextSize(sp);
        }

        void setOnCheckedChangeListener(OnCheckedChangeListener l) {
            listener = l;
        }

        @Override public void setOnClickListener(OnClickListener l) {
            callerClick = l;
        }

        @Override public void setContentDescription(CharSequence description) {
            spokenBase = description == null ? null : description.toString();
            refreshSpoken();
        }

        @Override public boolean isChecked() {
            return checked;
        }

        @Override public void setChecked(boolean value) {
            if (checked == value) return;
            checked = value;
            refresh();
            if (listener != null) listener.onCheckedChanged(this, value);
        }

        @Override public void toggle() {
            setChecked(!checked);
        }

        private void refresh() {
            mark.setMarked(checked);
            if (plated) {
                setBackground(plate(getContext(),
                        checked ? PremiumUi.RAISED : PremiumUi.DEEP,
                        PremiumUi.RADIUS_SMALL_DP,
                        checked ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
            }
            refreshSpoken();
        }

        private void refreshSpoken() {
            String base = spokenBase != null ? spokenBase
                    : String.valueOf(label.getText());
            String state = radio
                    ? (checked ? ", selected" : ", not selected")
                    : (checked ? ", ticked" : ", not ticked");
            super.setContentDescription(base.isEmpty() ? null : base + state);
        }
    }

    /** Multi-choice tick row on the premium plate. */
    static TickRow tickRow(Context c) {
        return new TickRow(c, false, true);
    }

    /** Multi-choice tick row without its own plate (caller owns the plate). */
    static TickRow tickRowBare(Context c) {
        return new TickRow(c, false, false);
    }

    /** Single-choice row; group it in a {@link RadioRowGroup} for exclusivity. */
    static TickRow radioRow(Context c) {
        return new TickRow(c, true, true);
    }

    /**
     * Single-choice group over {@link TickRow} children: the RadioGroup
     * contract callers already use (check by id, read the checked id),
     * without the stock widget.
     */
    static final class RadioRowGroup extends LinearLayout {
        RadioRowGroup(Context c) {
            super(c);
            setOrientation(VERTICAL);
        }

        void select(TickRow row) {
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child instanceof TickRow) {
                    ((TickRow) child).setChecked(child == row);
                }
            }
        }

        void check(int id) {
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child instanceof TickRow) {
                    ((TickRow) child).setChecked(child.getId() == id);
                }
            }
        }

        int getCheckedRadioButtonId() {
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child instanceof TickRow && ((TickRow) child).isChecked()) {
                    return child.getId();
                }
            }
            return -1;
        }
    }

    /**
     * Scrub/slider in the premium system: the native SeekBar keeps its
     * TalkBack slider semantics and drag behaviour, but track and thumb
     * carry the accent over a hairline rail instead of the stock theme
     * colours. One factory so no screen re-rolls its own slider chrome.
     */
    static SeekBar scrub(Context c, int accent) {
        SeekBar bar = new SeekBar(c);
        android.content.res.ColorStateList tint =
                android.content.res.ColorStateList.valueOf(accent);
        bar.setProgressTintList(tint);
        bar.setThumbTintList(tint);
        bar.setProgressBackgroundTintList(
                android.content.res.ColorStateList.valueOf(PremiumUi.HAIRLINE));
        bar.setMinimumHeight(PremiumUi.dp(c, 48));
        return bar;
    }

    /** Scrub/slider in the shell gold. */
    static SeekBar scrub(Context c) {
        return scrub(c, PremiumUi.GOLD);
    }
}
