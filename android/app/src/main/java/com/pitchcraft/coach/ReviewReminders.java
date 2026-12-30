package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Calendar;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Opt-in local reminders as retrieval practice, plus the opt-in daily
 * briefing (audit item 2, 10 Dec 2026; digest/briefing upgrade 12 Dec 2026).
 *
 * <p>Both are off by default and nothing is scheduled while they are off.
 * Instead of one worker per due lesson (eight due lessons meant eight
 * workers in the same hour, overwriting one shared notification id), there
 * is now one daily digest worker and one daily briefing worker, each a
 * periodic WorkManager request anchored at the hour the learner picked in
 * Settings and pushed out of quiet hours. At fire time the worker re-checks
 * stored state and {@link ReminderDigest} decides; nothing due sends nothing.
 *
 * <p>WorkManager delivery is inexact, so all copy says "today", never a
 * promised minute. No server, no account, nothing leaves the device.
 * Android 13+ needs POST_NOTIFICATIONS: turning either toggle on asks first,
 * and the toggle stays off if the learner declines.
 */
final class ReviewReminders {

    static final String ENABLED_KEY = "review.reminders.enabled";
    static final String HOUR_KEY = "review.reminders.hour";
    static final String PENDING_KEY = "review.reminders.pending";
    static final String BRIEFING_ENABLED_KEY = "review.briefing.enabled";
    static final String BRIEFING_HOUR_KEY = "review.briefing.hour";
    static final String QUIET_START_KEY = "review.reminders.quiet.start";
    static final String QUIET_END_KEY = "review.reminders.quiet.end";
    static final String DIGEST_SENT_DAY_KEY = "review.reminders.digest.sentDay";
    static final String BRIEFING_SENT_DAY_KEY = "review.briefing.sentDay";
    static final String BRIEFING_DUE_COUNT_KEY = "review.briefing.dueCount";
    static final String DONE_FOR_DAY_KEY = "review.reminders.doneForDay";

    static final int DEFAULT_HOUR = 18;
    static final int DEFAULT_BRIEFING_HOUR = 8;
    static final int PERMISSION_REQUEST_CODE = 4101;

    static final String WORK_TAG = "review-reminder";
    /** Legacy per-lesson work name prefix (pre-digest); kept for reference/cancellation. */
    static final String WORK_NAME_PREFIX = "review-reminder.";
    static final String DIGEST_WORK_NAME = "review-reminder-digest";
    static final String BRIEFING_WORK_NAME = "daily-briefing";
    static final String SNOOZE_WORK_NAME = "review-reminder-snooze";

    private ReviewReminders() {
    }

    static boolean isEnabled(KeyValueStore store) {
        return store != null && "1".equals(store.get(ENABLED_KEY, "0"));
    }

    static void setEnabled(KeyValueStore store, boolean enabled) {
        if (store == null) return;
        store.put(ENABLED_KEY, enabled ? "1" : "0");
    }

    /** The daily briefing has its own opt-in, separate from recall reminders. */
    static boolean isBriefingEnabled(KeyValueStore store) {
        return store != null && "1".equals(store.get(BRIEFING_ENABLED_KEY, "0"));
    }

    static void setBriefingEnabled(KeyValueStore store, boolean enabled) {
        if (store == null) return;
        store.put(BRIEFING_ENABLED_KEY, enabled ? "1" : "0");
    }

    static int reminderHour(KeyValueStore store) {
        return readHour(store, HOUR_KEY, DEFAULT_HOUR);
    }

    static int briefingHour(KeyValueStore store) {
        return readHour(store, BRIEFING_HOUR_KEY, DEFAULT_BRIEFING_HOUR);
    }

    static int quietStartHour(KeyValueStore store) {
        return readHour(store, QUIET_START_KEY, ReminderDigest.DEFAULT_QUIET_START_HOUR);
    }

    static int quietEndHour(KeyValueStore store) {
        return readHour(store, QUIET_END_KEY, ReminderDigest.DEFAULT_QUIET_END_HOUR);
    }

    private static int readHour(KeyValueStore store, String key, int fallback) {
        if (store == null) return fallback;
        try {
            int hour = Integer.parseInt(store.get(key, String.valueOf(fallback)).trim());
            return Math.max(0, Math.min(23, hour));
        } catch (Exception e) {
            return fallback;
        }
    }

    static void setReminderHour(Context context, KeyValueStore store, int hour) {
        if (store == null) return;
        store.put(HOUR_KEY, String.valueOf(Math.max(0, Math.min(23, hour))));
        if (context != null && isEnabled(store)) scheduleDigest(context, store, true);
    }

    static void setBriefingHour(Context context, KeyValueStore store, int hour) {
        if (store == null) return;
        store.put(BRIEFING_HOUR_KEY, String.valueOf(Math.max(0, Math.min(23, hour))));
        if (context != null && isBriefingEnabled(store)) scheduleBriefing(context, store, true);
    }

    static void setQuietHours(Context context, KeyValueStore store, int startHour, int endHour) {
        if (store == null) return;
        store.put(QUIET_START_KEY, String.valueOf(Math.max(0, Math.min(23, startHour))));
        store.put(QUIET_END_KEY, String.valueOf(Math.max(0, Math.min(23, endHour))));
        if (context == null) return;
        if (isEnabled(store)) scheduleDigest(context, store, true);
        if (isBriefingEnabled(store)) scheduleBriefing(context, store, true);
    }

    /** Milliseconds from {@code now} until the next occurrence of the reminder hour, local time. */
    static long delayUntilNextReminderMs(long now, int hour) {
        int h = Math.max(0, Math.min(23, hour));
        Calendar next = Calendar.getInstance();
        next.setTimeInMillis(now);
        next.set(Calendar.HOUR_OF_DAY, h);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= now) next.add(Calendar.DAY_OF_YEAR, 1);
        return next.getTimeInMillis() - now;
    }

    /** The shared one-per-day state both workers and the actions read/write. */
    static ReminderDigest.DayState dayState(KeyValueStore store) {
        if (store == null) return ReminderDigest.DayState.empty();
        int briefingDue = -1;
        try {
            briefingDue = Integer.parseInt(store.get(BRIEFING_DUE_COUNT_KEY, "-1").trim());
        } catch (Exception ignored) {
            briefingDue = -1;
        }
        return new ReminderDigest.DayState(
                store.get(DIGEST_SENT_DAY_KEY, ""),
                store.get(BRIEFING_SENT_DAY_KEY, ""),
                briefingDue,
                store.get(DONE_FOR_DAY_KEY, ""));
    }

    static void recordDigestSent(KeyValueStore store, String today) {
        if (store != null && today != null) store.put(DIGEST_SENT_DAY_KEY, today);
    }

    static void recordBriefingSent(KeyValueStore store, String today, int dueCount) {
        if (store == null || today == null) return;
        store.put(BRIEFING_SENT_DAY_KEY, today);
        store.put(BRIEFING_DUE_COUNT_KEY, String.valueOf(Math.max(0, dueCount)));
    }

    /** "Done for today": quiets both notifications for the rest of the day. */
    static void recordDoneForToday(KeyValueStore store, String today) {
        if (store != null && today != null) store.put(DONE_FOR_DAY_KEY, today);
    }

    static boolean isPermissionGranted(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true;
        return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    static boolean requestEnable(Activity activity, KeyValueStore store, List<String> lessonIds) {
        if (activity == null || store == null) return false;
        if (isPermissionGranted(activity)) {
            enable(activity, store, lessonIds, System.currentTimeMillis());
            return true;
        }
        store.put(PENDING_KEY, "1");
        // Only reachable on API 33+: below that isPermissionGranted() already returned true.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.requestPermissions(
                    new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                    PERMISSION_REQUEST_CODE);
        }
        return false;
    }

    /** Same opt-in path for the briefing's separate toggle. */
    static boolean requestEnableBriefing(Activity activity, KeyValueStore store) {
        if (activity == null || store == null) return false;
        if (isPermissionGranted(activity)) {
            enableBriefing(activity, store);
            return true;
        }
        store.put(PENDING_KEY, "briefing");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.requestPermissions(
                    new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                    PERMISSION_REQUEST_CODE);
        }
        return false;
    }

    /**
     * Completes a pending opt-in after the permission dialog. Called from
     * MainActivity.onRequestPermissionsResult. Pending "1" is the
     * legacy/reminders value; "briefing" completes the briefing toggle.
     */
    static boolean onPermissionResult(Activity activity, KeyValueStore store, int requestCode,
                                      int[] grantResults, List<String> lessonIds) {
        if (requestCode != PERMISSION_REQUEST_CODE) return false;
        if (store == null) return true;
        String pending = store.get(PENDING_KEY, "0");
        store.put(PENDING_KEY, "0");
        if (!"1".equals(pending) && !"briefing".equals(pending)) return true;
        boolean granted = grantResults != null && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (granted && activity != null) {
            if ("briefing".equals(pending)) {
                enableBriefing(activity, store);
            } else {
                enable(activity, store, lessonIds, System.currentTimeMillis());
            }
        }
        return true;
    }

    /**
     * Turns reminders on and anchors the one daily digest. Legacy per-lesson
     * workers still queued from before the digest are cancelled first.
     * {@code lessonIds} is kept for call-site compatibility; the worker
     * re-reads due state at fire time.
     */
    static void enable(Context context, KeyValueStore store, List<String> lessonIds, long now) {
        setEnabled(store, true);
        if (context == null || store == null) return;
        WorkManager.getInstance(context).cancelAllWorkByTag(WORK_TAG);
        scheduleDigest(context, store, true);
        if (isBriefingEnabled(store)) scheduleBriefing(context, store, true);
    }

    /** Turns reminders off; cancels digest + snooze. The briefing is untouched. */
    static void disable(Context context, KeyValueStore store) {
        setEnabled(store, false);
        if (store != null && "1".equals(store.get(PENDING_KEY, "0"))) {
            store.put(PENDING_KEY, "0");
        }
        if (context != null) {
            WorkManager work = WorkManager.getInstance(context);
            work.cancelUniqueWork(DIGEST_WORK_NAME);
            work.cancelUniqueWork(SNOOZE_WORK_NAME);
        }
    }

    static void enableBriefing(Context context, KeyValueStore store) {
        setBriefingEnabled(store, true);
        if (context != null && store != null) scheduleBriefing(context, store, true);
    }

    static void disableBriefing(Context context, KeyValueStore store) {
        setBriefingEnabled(store, false);
        if (store != null && "briefing".equals(store.get(PENDING_KEY, "0"))) {
            store.put(PENDING_KEY, "0");
        }
        if (context != null) WorkManager.getInstance(context).cancelUniqueWork(BRIEFING_WORK_NAME);
    }

    /**
     * A lesson was just (re)scheduled. The daily digest already covers it —
     * this only makes sure the digest worker exists. No-ops when reminders
     * are off, so call sites (quiz completion) can call it unconditionally.
     */
    static void enqueueForLesson(Context context, KeyValueStore store, String lessonId, long dueAtMs) {
        if (context == null || store == null || lessonId == null || lessonId.trim().isEmpty()) return;
        if (!isEnabled(store)) return;
        scheduleDigest(context, store, false);
    }

    /** One-time snooze re-fire at the evening target; the daily chain is untouched. */
    static void scheduleSnooze(Context context, KeyValueStore store, long now) {
        if (context == null || store == null || !isEnabled(store)) return;
        long at = ReminderDigest.snoozeTargetMs(now, reminderHour(store),
                quietStartHour(store), quietEndHour(store));
        Data input = new Data.Builder()
                .putString(ReviewReminderWorker.KEY_MODE, ReviewReminderWorker.MODE_SNOOZE)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReviewReminderWorker.class)
                .setInitialDelay(Math.max(0, at - now), TimeUnit.MILLISECONDS)
                .setInputData(input)
                .addTag(WORK_TAG)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(
                SNOOZE_WORK_NAME, ExistingWorkPolicy.REPLACE, request);
    }

    private static void scheduleDigest(Context context, KeyValueStore store, boolean replace) {
        scheduleDaily(context, DIGEST_WORK_NAME, ReviewReminderWorker.MODE_DIGEST,
                reminderHour(store), store, replace);
    }

    private static void scheduleBriefing(Context context, KeyValueStore store, boolean replace) {
        scheduleDaily(context, BRIEFING_WORK_NAME, ReviewReminderWorker.MODE_BRIEFING,
                briefingHour(store), store, replace);
    }

    /**
     * One periodic worker per notification kind, first fire at the next
     * picked hour outside quiet hours, then daily. Periodic WorkManager is
     * inexact and can drift around DST — another reason copy says "today".
     */
    private static void scheduleDaily(Context context, String workName, String mode,
                                      int hour, KeyValueStore store, boolean replace) {
        long now = System.currentTimeMillis();
        long firstAt = ReminderDigest.nextFireMs(now, hour,
                quietStartHour(store), quietEndHour(store));
        Data input = new Data.Builder()
                .putString(ReviewReminderWorker.KEY_MODE, mode)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                ReviewReminderWorker.class, 1, TimeUnit.DAYS)
                .setInitialDelay(Math.max(0, firstAt - now), TimeUnit.MILLISECONDS)
                .setInputData(input)
                .addTag(WORK_TAG)
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(workName,
                replace ? ExistingPeriodicWorkPolicy.UPDATE
                        : ExistingPeriodicWorkPolicy.KEEP,
                request);
    }
}
