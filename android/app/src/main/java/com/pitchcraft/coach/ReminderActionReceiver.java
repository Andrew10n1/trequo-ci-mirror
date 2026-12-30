package com.pitchcraft.coach;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Notification actions for the recall digest and daily briefing (12 Dec
 * 2026): "Snooze to evening" re-fires the digest once this evening (the
 * only exception to the one-per-day cap, because the learner asked for it);
 * "Done for today" quiets both notifications for the rest of the day. Both
 * dismiss the notification they came from. Exported=false in the manifest:
 * only this app's own PendingIntents can reach it.
 */
final class ReminderActionReceiver extends BroadcastReceiver {

    static final String ACTION_SNOOZE = "com.pitchcraft.coach.reminder.SNOOZE";
    static final String ACTION_DONE = "com.pitchcraft.coach.reminder.DONE";
    static final String EXTRA_NOTIFICATION_ID = "notificationId";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String action = intent.getAction();
        int notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1);
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null && notificationId >= 0) manager.cancel(notificationId);

        KeyValueStore store = new StoreKeyValue(new PitchCraftStore(context));
        long now = System.currentTimeMillis();
        if (ACTION_SNOOZE.equals(action)) {
            ReviewReminders.scheduleSnooze(context, store, now);
        } else if (ACTION_DONE.equals(action)) {
            ReviewReminders.recordDoneForToday(store, DailySessionStore.dateString(now));
            if (manager != null) {
                manager.cancel(ReviewReminderWorker.DIGEST_NOTIFICATION_ID);
                manager.cancel(ReviewReminderWorker.BRIEFING_NOTIFICATION_ID);
            }
        }
    }
}
