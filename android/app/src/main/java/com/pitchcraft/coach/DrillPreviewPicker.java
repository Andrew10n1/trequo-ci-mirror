package com.pitchcraft.coach;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Audit finding 2 (14 Dec 2026): drill choice as pitch-diagram preview
 * cards, never a stock AlertDialog name list. Diagram + players + minutes
 * + one cue; fit failures explain themselves inline with "Add anyway";
 * adding flies the card toward the minute rail, ticks haptically, and
 * confirms in an Added · Undo bar (critical state never rides a Toast).
 * Text budget: name, numbers, one cue — everything else stays behind the
 * drill's own detail surface.
 */
final class DrillPreviewPicker {

    interface OnPick {
        /** @return undo action, or null if nothing to undo. */
        Runnable onPick(DrillLibraryData.Drill drill);
    }

    private DrillPreviewPicker() {
    }

    // ---- Pure fit logic (unit-tested) ----

    /** Why a drill does not fit, in coach words; "" when it fits. */
    static String fitReason(int drillPlayers, int drillMinutes, int squad, int minutesLeft) {
        if (squad > 0 && drillPlayers > squad) {
            return "Needs " + drillPlayers + " players — you have " + squad;
        }
        if (minutesLeft >= 0 && drillMinutes > minutesLeft) {
            return "Needs " + drillMinutes + " min — " + Math.max(0, minutesLeft) + " left";
        }
        return "";
    }

    static boolean fits(int drillPlayers, int drillMinutes, int squad, int minutesLeft) {
        return fitReason(drillPlayers, drillMinutes, squad, minutesLeft).isEmpty();
    }

    /** One cue only: first coaching point, else the why, trimmed to a line. */
    static String oneCue(DrillLibraryData.Drill d) {
        String cue = d.points != null && !d.points.isEmpty() ? d.points.get(0) : d.why;
        if (cue == null) return "";
        cue = cue.trim();
        int dot = cue.indexOf(". ");
        if (dot > 0) cue = cue.substring(0, dot + 1);
        return cue;
    }

    static String addedCopy(String drillName, int minutes) {
        return "Added · " + minutes + " min — " + drillName;
    }

    static String exportFailureCopy() {
        return "Couldn't make the PDF. Your session is safe — try again.";
    }

    // ---- Picker sheet ----

    /**
     * @param squad       players available, 0 = unknown (no squad check)
     * @param minutesLeft minutes remaining, -1 = unknown (no time check)
     * @param railAnchor  minute-rail view the card flies toward; may be null
     */
    static void show(final Activity a, String title, final int squad, final int minutesLeft,
                     final View railAnchor, final OnPick onPick) {
        final Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(PremiumUi.GROUND);
        root.setPadding(PremiumUi.dp(a, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(a, 16),
                PremiumUi.dp(a, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(a, 16));
        // Full-bleed floor, same narrow-column guard as PremiumShell.sheet.
        root.setMinimumWidth(TrequoUi.fullBleedMinWidthPx(a));

        TextView head = text(a, title, PremiumUi.TITLE_SP, Color.WHITE, true);
        if (Build.VERSION.SDK_INT >= 28) head.setAccessibilityHeading(true);
        root.addView(head);
        root.addView(text(a, squad > 0
                        ? squad + " players" + (minutesLeft >= 0 ? " · " + minutesLeft + " min left" : "")
                        : "Tap a card to preview the shape. Add puts it in the plan.",
                PremiumUi.BODY_SP, PremiumUi.LAVENDER_SOFT, false));

        ScrollView scroll = new ScrollView(a);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        List<DrillLibraryData.Drill> all = DrillLibraryData.all();
        for (final DrillLibraryData.Drill d : all) {
            list.addView(card(a, d, squad, minutesLeft, railAnchor, dialog, onPick));
        }
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView cancel = action(a, "Cancel", false);
        cancel.setOnClickListener(v -> dialog.dismiss());
        root.addView(cancel);

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }
        dialog.show();
    }

    private static View card(final Activity a, final DrillLibraryData.Drill d, int squad,
                             int minutesLeft, final View railAnchor, final Dialog dialog,
                             final OnPick onPick) {
        final int minutes = Math.max(3, Math.min(30, d.dur));
        final String reason = fitReason(d.players, minutes, squad, minutesLeft);

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(plate(a, reason.isEmpty() ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
        card.setPadding(PremiumUi.dp(a, 14), PremiumUi.dp(a, 14), PremiumUi.dp(a, 14), PremiumUi.dp(a, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
        card.setLayoutParams(lp);

        DrillDiagramView diagram = new DrillDiagramView(a);
        diagram.setChalk(true);
        diagram.setDrill(d);
        diagram.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        card.addView(diagram, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 150)));

        TextView name = text(a, d.name, PremiumUi.TITLE_SP, Color.WHITE, true);
        name.setMaxLines(2); // long drill names wrap, never ellipsize the tail away
        card.addView(name);
        card.addView(text(a, d.players + " players · " + minutes + " min · "
                + DrillLibraryData.levelLabel(d.level), PremiumUi.BODY_SP, PremiumUi.GOLD, true));
        String cue = oneCue(d);
        if (!cue.isEmpty()) card.addView(text(a, cue, PremiumUi.BODY_SP, PremiumUi.LAVENDER_BRIGHT, false));

        if (!reason.isEmpty()) {
            TextView warn = text(a, reason, PremiumUi.BODY_SP, PremiumUi.AMBER_WARN, true);
            warn.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            card.addView(warn);
        }
        final TextView add = action(a, reason.isEmpty() ? "Add · " + minutes + " min" : "Add anyway", true);
        add.setContentDescription((reason.isEmpty() ? "Add " : "Add anyway, " + reason + ". ")
                + d.name + ", " + d.players + " players, " + minutes + " minutes. " + cue);
        add.setOnClickListener(v -> {
            v.performHapticFeedback(Build.VERSION.SDK_INT >= 30
                    ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.CLOCK_TICK);
            Runnable undo = onPick.onPick(d);
            flyToRail(a, card, railAnchor, () -> {
                dialog.dismiss();
                showUndoBar(a, addedCopy(d.name, minutes), undo);
            });
        });
        card.addView(add);
        return card;
    }

    /** Card shrinks toward the minute rail; reduced motion = instant. */
    private static void flyToRail(Activity a, View card, View railAnchor, Runnable done) {
        if (TrequoTheme.reduceMotion(a) || railAnchor == null || !railAnchor.isShown()) {
            done.run();
            return;
        }
        int[] from = new int[2];
        int[] to = new int[2];
        card.getLocationOnScreen(from);
        railAnchor.getLocationOnScreen(to);
        card.animate()
                .scaleX(0.97f).scaleY(0.97f).setDuration(MotionTokens.PRESS_MS)
                .withEndAction(() -> card.animate()
                        .translationX(to[0] - from[0])
                        .translationY(to[1] - from[1])
                        .scaleX(0.18f).scaleY(0.18f).alpha(0.25f)
                        .setDuration(MotionTokens.SHEET_MS)
                        .withEndAction(done)
                        .start())
                .start();
    }

    // ---- Added · Undo bar (also export-failure retry) ----

    // The Added/Undo and export-retry bars ride the one banner plate
    // (ActivityStage.banner with an action): same host clear of the dock,
    // same replacement rule and live region as every other transient
    // message, instead of a second hand-rolled decor plate.
    static void showUndoBar(Activity a, String message, Runnable undo) {
        ActivityStage.banner(a, message, undo == null ? null : "Undo", undo, 5000);
    }

    static void showExportFailure(Activity a, Runnable retry) {
        ActivityStage.banner(a, exportFailureCopy(), "Retry", retry, 8000);
    }

    // ---- Small builders on PremiumUi tokens ----

    private static TextView action(Activity a, String label, boolean gold) {
        TextView t = text(a, label, PremiumUi.BODY_SP, gold ? PremiumUi.GROUND : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
        t.setMinWidth(PremiumUi.dp(a, 96));
        t.setPadding(PremiumUi.dp(a, 18), PremiumUi.dp(a, 12), PremiumUi.dp(a, 18), PremiumUi.dp(a, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(PremiumUi.dp(a, PremiumUi.RADIUS_SMALL_DP));
        bg.setColor(gold ? PremiumUi.GOLD : PremiumUi.RAISED);
        if (!gold) bg.setStroke(PremiumUi.dp(a, 1), PremiumUi.HAIRLINE);
        t.setBackground(bg);
        t.setClickable(true);
        t.setFocusable(true);
        TrequoA11y.buttonRole(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 10);
        t.setLayoutParams(lp);
        return t;
    }

    private static GradientDrawable plate(Activity a, int stroke) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(PremiumUi.dp(a, PremiumUi.RADIUS_DP));
        bg.setColor(PremiumUi.RAISED);
        bg.setStroke(PremiumUi.dp(a, 1), stroke);
        return bg;
    }

    private static TextView text(Activity a, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.18f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

}
