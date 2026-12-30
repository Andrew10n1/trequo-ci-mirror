package com.pitchcraft.coach;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Reminder opt-in sheets and notification copy, extracted from PremiumShell (god-file gate). Copy, geometry and TalkBack labels identical. */
final class PremiumReminderSheets {
    private PremiumReminderSheets() {
    }

    // Refactor slice 3, wave 1 (13 Dec 2026): system surfaces ported from
    // PremiumSystemUi (deleted). Copy and geometry exact (caption margin
    // 10dp, button gap BLOCK_GAP/10dp); opt-in/scheduling logic stays in
    // ReviewReminders. Buttons still TrequoUi until that kit collapses last.
    // =====================================================================

    static final String REMINDER_CHANNEL_NAME = "Revision reminders";
    static final String REMINDER_CHANNEL_DESCRIPTION =
            "One quiet reminder when a lesson recall check is due. Local only, opt-in.";

    static String reminderNotificationTitle() {
        return "Recall check due";
    }

    static String reminderNotificationBody() {
        return "One lesson is due. Open Trequo and answer from memory.";
    }

    static String reminderNotificationBigText() {
        return "One lesson is due for a recall check.\n"
                + "Open Trequo, answer from memory first, then see the verdict.\n"
                + "Reminders are local and opt-in — turn them off any time in Settings.";
    }

    static String reminderNotificationActionLabel() {
        return "Revise now";
    }

    static Dialog reminderPermissionRationale(Activity activity, Runnable onContinue) {
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(reminderKicker(activity, "Reminders · opt-in · local only"));
        content.addView(reminderCaption(activity, "One quiet notification when a lesson recall check is due. "
                        + "Nothing leaves this device, and you can turn it off any time."));
        final Dialog[] holder = new Dialog[1];
        View go = TrequoUi.primaryButton(activity, "Allow reminders", () -> {
            if (holder[0] != null) holder[0].dismiss();
            if (onContinue != null) onContinue.run();
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, -2);
        gp.topMargin = PremiumUi.dp(activity, TrequoTheme.PREMIUM_BLOCK_GAP_DP);
        content.addView(go, gp);
        View later = TrequoUi.secondaryButton(activity, "Not now",
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(activity, 10);
        content.addView(later, lp);
        Dialog dialog = PremiumShell.sheet(activity, "Never miss\na recall check.", content);
        holder[0] = dialog;
        return dialog;
    }

    static Dialog reminderPermissionDenied(Activity activity) {
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(reminderKicker(activity, "Reminders stay off"));
        content.addView(reminderCaption(activity, "No notifications will be sent. If you change your mind, "
                        + "allow them for Trequo in system settings."));
        final Dialog[] holder = new Dialog[1];
        View settings = TrequoUi.primaryButton(activity, "Open system settings", () -> {
            if (holder[0] != null) holder[0].dismiss();
            openNotificationSettings(activity);
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = PremiumUi.dp(activity, TrequoTheme.PREMIUM_BLOCK_GAP_DP);
        content.addView(settings, sp);
        View ok = TrequoUi.secondaryButton(activity, "Keep them off",
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, -2);
        op.topMargin = PremiumUi.dp(activity, 10);
        content.addView(ok, op);
        Dialog dialog = PremiumShell.sheet(activity, "Quiet it is.", content);
        holder[0] = dialog;
        return dialog;
    }

    static void openNotificationSettings(Context context) {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
            TrequoTheme.startExternal(context, intent);
        } catch (RuntimeException e) {
            try {
                TrequoTheme.startExternal(context, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + context.getPackageName())));
            } catch (RuntimeException ignored) {
                // No settings surface on this device; the sheet already said the state.
            }
        }
    }

    private static TextView reminderKicker(Context c, String s) {
        TextView t = TrequoUi.text(c, s.toUpperCase(java.util.Locale.ROOT),
                TrequoTheme.PREMIUM_LABEL_SP, TrequoTheme.PREMIUM_GOLD, true);
        t.setLetterSpacing(TrequoTheme.PREMIUM_LABEL_TRACKING);
        return t;
    }

    private static TextView reminderCaption(Context c, String s) {
        TextView t = TrequoUi.text(c, s, TrequoTheme.PREMIUM_BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(c, 10);
        t.setLayoutParams(p);
        return t;
    }
}
