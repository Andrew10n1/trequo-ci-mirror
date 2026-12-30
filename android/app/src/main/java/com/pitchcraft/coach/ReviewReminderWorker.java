package com.pitchcraft.coach;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Fires the daily recall digest or the daily briefing (audit item 2, 10 Dec
 * 2026; digest/briefing upgrade 12 Dec 2026).
 *
 * <p>Everything is re-checked against stored state at fire time: toggles
 * turned off since scheduling, lessons revised early, a session already
 * completed, "Done for today", the one-per-day cap — any of those sends
 * nothing. {@link ReminderDigest} holds the decision rules; this worker
 * only gathers state and posts. Legacy per-lesson work queued before the
 * digest (input carries a lesson id, no mode) is treated as a digest
 * trigger, so an upgrade never produces the old one-per-lesson burst.
 *
 * <p>Deep links use MainActivity's existing intent contract: the digest tap
 * opens the top due lesson's recall directly ("openLesson"), the briefing
 * tap opens today's session ("openPage"="session") with a recall action
 * for the top due lesson when there is one.
 */
public final class ReviewReminderWorker extends Worker { // WorkManager instantiates by reflection: must be public (lint fatal, CI #1050)

    static final String KEY_MODE = "mode";
    /** Legacy input key from the per-lesson worker; presence means digest. */
    static final String KEY_LESSON_ID = "lessonId";
    static final String MODE_DIGEST = "digest";
    static final String MODE_BRIEFING = "briefing";
    static final String MODE_SNOOZE = "snooze";

    static final String CHANNEL_ID = "review-reminders";
    static final String CHANNEL_NAME = "Revision reminders";
    static final String BRIEFING_CHANNEL_ID = "daily-briefing";
    static final String BRIEFING_CHANNEL_NAME = "Daily briefing";
    /** Stable, distinct ids: each kind replaces itself, never the other. */
    static final int DIGEST_NOTIFICATION_ID = 1002;
    static final int BRIEFING_NOTIFICATION_ID = 1003;
    /** Legacy shared id, kept only so stale notifications can be recognised. */
    static final int NOTIFICATION_ID = 1001;

    public ReviewReminderWorker(Context context, WorkerParameters params) {
        super(context, params);
    }

    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        KeyValueStore store = new StoreKeyValue(new PitchCraftStore(context));
        String mode = getInputData().getString(KEY_MODE);
        if (mode == null) mode = MODE_DIGEST; // legacy per-lesson work
        long now = System.currentTimeMillis();
        String today = DailySessionStore.dateString(now);
        try {
            if (MODE_BRIEFING.equals(mode)) {
                if (!ReviewReminders.isBriefingEnabled(store)) return Result.success();
                ReminderDigest.Decision decision = ReminderDigest.briefing(
                        briefingInput(context, store, today, now), today,
                        ReviewReminders.dayState(store));
                if (decision.send) {
                    postBriefing(context, decision);
                    ReviewReminders.recordBriefingSent(store, today, decision.dueCount);
                }
            } else {
                if (!ReviewReminders.isEnabled(store)) return Result.success();
                ReminderDigest.Decision decision = ReminderDigest.digest(
                        dueLessons(context, store, now), today,
                        ReviewReminders.dayState(store), MODE_SNOOZE.equals(mode));
                if (decision.send) {
                    postDigest(context, decision);
                    ReviewReminders.recordDigestSent(store, today);
                }
            }
        } catch (Exception e) {
            // A reminder must never crash-loop: stored state that cannot be
            // read today is re-read at tomorrow's fire.
            android.util.Log.w("TrequoReminders", "Reminder check skipped: "
                    + e.getClass().getSimpleName());
        }
        return Result.success();
    }

    /**
     * Every due lesson with its stored title and recall evidence. Titles come
     * from the bundled curriculum (shared parse when the process is warm);
     * a lesson whose title cannot be read is named by id, never invented.
     * Unscheduled finished-quiz lessons (dueLessons includes them) sort after
     * dated ones.
     */
    private List<ReminderDigest.DueLesson> dueLessons(Context context, KeyValueStore store,
                                                      long now) {
        List<ReminderDigest.DueLesson> out = new ArrayList<>();
        CurriculumRepository curriculum = null;
        try {
            curriculum = new CurriculumRepository(context);
        } catch (Exception ignored) {
            curriculum = null;
        }
        List<String> ids = curriculum == null
                ? new ArrayList<String>() : curriculum.lessonIds();
        for (String id : LessonReview.dueLessons(ids, store, now)) {
            String title = "";
            if (curriculum != null) {
                JSONObject lesson = curriculum.lesson(id);
                if (lesson != null) {
                    title = lesson.optString("name", "").trim();
                    if (title.isEmpty()) title = lesson.optString("title", "").trim();
                }
            }
            long due = LessonReview.due(store, id);
            AdaptiveReview.State state = AdaptiveReview.readState(store, id);
            int reps = state == null ? 0 : state.reps;
            out.add(new ReminderDigest.DueLesson(id, title,
                    due > 0 ? due : Long.MAX_VALUE, reps));
        }
        return out;
    }

    /**
     * Briefing inputs from stored state only: today's recorded session
     * summary/completion, the due list, and yesterday's debrief focus as the
     * mission line. No stored unfinished-Coach-K marker exists on main
     * (CoachKScreen stores only "coach.last", the last reply), so that line
     * is omitted rather than invented; ReminderDigest.BriefingInput already
     * carries it for when such a marker lands.
     */
    private ReminderDigest.BriefingInput briefingInput(Context context, KeyValueStore store,
                                                       String today, long now) {
        DailySessionStore daily = new DailySessionStore(store);
        String headline = "";
        boolean completed = false;
        JSONObject entry = daily.entryFor(today);
        if (entry != null) {
            headline = entry.optString("focusText", "").trim();
            completed = entry.optBoolean("completed", false);
        }
        String mission = daily.yesterdayFocus(today).text;
        return new ReminderDigest.BriefingInput(headline, completed,
                dueLessons(context, store, now), mission, "");
    }

    private void postDigest(Context context, ReminderDigest.Decision decision) {
        NotificationManager manager = manager(context);
        if (manager == null) return;
        ensureChannel(manager, CHANNEL_ID, CHANNEL_NAME,
                "One daily recall cue for lessons due today.");
        Notification.Builder builder = new Notification.Builder(context, CHANNEL_ID)
                .setContentTitle(decision.title)
                .setContentText(decision.body)
                .setStyle(new Notification.BigTextStyle().bigText(decision.body))
                .setSmallIcon(R.drawable.ic_stat_trequo)
                .setContentIntent(openIntent(context, decision.intentExtras(),
                        DIGEST_NOTIFICATION_ID))
                .setAutoCancel(true)
                .addAction(action(context, ReminderActionReceiver.ACTION_SNOOZE,
                        "Snooze to evening", DIGEST_NOTIFICATION_ID))
                .addAction(action(context, ReminderActionReceiver.ACTION_DONE,
                        "Done for today", DIGEST_NOTIFICATION_ID));
        manager.notify(DIGEST_NOTIFICATION_ID, builder.build());
    }

    private void postBriefing(Context context, ReminderDigest.Decision decision) {
        NotificationManager manager = manager(context);
        if (manager == null) return;
        ensureChannel(manager, BRIEFING_CHANNEL_ID, BRIEFING_CHANNEL_NAME,
                "Today's session, due recall checks and one mission.");
        Notification.Builder builder = new Notification.Builder(context, BRIEFING_CHANNEL_ID)
                .setContentTitle(decision.title)
                .setContentText(decision.body)
                .setStyle(new Notification.BigTextStyle().bigText(decision.body))
                .setSmallIcon(R.drawable.ic_stat_trequo)
                .setContentIntent(openIntent(context,
                        ReminderDigest.briefingIntentExtras(), BRIEFING_NOTIFICATION_ID))
                .setAutoCancel(true);
        if (!decision.openLessonId.isEmpty()) {
            builder.addAction(new Notification.Action.Builder(null, "Recall first",
                    openIntent(context, decision.intentExtras(),
                            BRIEFING_NOTIFICATION_ID + 10)).build());
        }
        builder.addAction(action(context, ReminderActionReceiver.ACTION_DONE,
                "Done for today", BRIEFING_NOTIFICATION_ID));
        manager.notify(BRIEFING_NOTIFICATION_ID, builder.build());
    }

    private NotificationManager manager(Context context) {
        return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private void ensureChannel(NotificationManager manager, String id, String name,
                               String description) {
        NotificationChannel channel = new NotificationChannel(
                id, name, NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(description);
        manager.createNotificationChannel(channel);
    }

    /** MainActivity deep link from pure extras; distinct request codes per target. */
    private PendingIntent openIntent(Context context, Map<String, String> extras,
                                     int requestCode) {
        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        for (Map.Entry<String, String> extra : extras.entrySet()) {
            open.putExtra(extra.getKey(), extra.getValue());
        }
        // PendingIntent equality ignores extras, so the data URI carries the
        // target: without it the digest and briefing taps would collide.
        open.setData(android.net.Uri.parse("trequo://reminder/" + requestCode + "/"
                + extras.toString().hashCode()));
        return PendingIntent.getActivity(context, requestCode, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification.Action action(Context context, String action, String label,
                                       int notificationId) {
        Intent intent = new Intent(context, ReminderActionReceiver.class);
        intent.setAction(action);
        intent.putExtra(ReminderActionReceiver.EXTRA_NOTIFICATION_ID, notificationId);
        PendingIntent pending = PendingIntent.getBroadcast(context,
                notificationId * 10 + action.hashCode() % 10, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(null, label, pending).build();
    }
}
