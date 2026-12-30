package com.pitchcraft.coach;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/**
 * Home-screen widget: today's practice outside the app (audit item 7, 10 Dec 2026;
 * R8 sub-lane C premium RemoteViews treatment, 12 Dec 2026).
 *
 * <p>Presentation only: deep ground, gold rule, one giant numeral (streak,
 * else minutes), one line. Reads/writes, tap target, refresh and the pure
 * {@link #summary} contract are unchanged; layout ids widget_root/title/
 * line/action are preserved, widget_numeral/widget_numeral_label are new.
 *
 * <p>Shows today's practice state from the stored daily session — the current day streak and
 * the minutes logged today — and opens today's session ("session" page) on tap, through the same
 * "openPage" extra the launcher shortcut uses. The widget never writes anything; it reads the
 * local store only. Content refreshes on the provider's update interval (see
 * trequo_widget_info.xml); the numbers are always read fresh in {@link #buildViews}.
 */
public final class TrequoWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] widgetIds) {
        if (context == null || manager == null || widgetIds == null) return;
        for (int id : widgetIds) {
            manager.updateAppWidget(id, buildViews(context));
        }
    }

    /** Builds the widget's views from the current daily session. Package-private for tests. */
    static RemoteViews buildViews(Context context) {
        int streak = 0;
        int minutesToday = 0;
        try {
            PitchCraftStore store = new PitchCraftStore(context);
            DailySessionStore daily = new DailySessionStore(new StoreKeyValue(store));
            String today = DailySessionStore.dateString(System.currentTimeMillis());
            streak = daily.streak(today);
            minutesToday = daily.minutesToday(today);
        } catch (Exception e) {
            android.util.Log.w("TrequoWidget", "Daily session unreadable; showing the empty state.");
        }
        String[] lines = summary(streak, minutesToday);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_today);
        views.setTextViewText(R.id.widget_title, lines[0]);
        views.setTextViewText(R.id.widget_numeral, numeral(streak, minutesToday));
        views.setTextViewText(R.id.widget_numeral_label, numeralLabel(streak, minutesToday));
        views.setTextViewText(R.id.widget_line, lines[1]);
        views.setContentDescription(R.id.widget_root,
                lines[0] + ". " + numeral(streak, minutesToday) + " "
                        + numeralLabel(streak, minutesToday).toLowerCase(java.util.Locale.ROOT)
                        + ". " + lines[1]);
        Intent open = new Intent(context, MainActivity.class).putExtra("openPage", "session");
        PendingIntent pending = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pending);
        views.setOnClickPendingIntent(R.id.widget_action, pending);
        return views;
    }

    /** Giant numeral: the streak when there is one, else today's minutes, else 0. Pure. */
    static String numeral(int streak, int minutesToday) {
        return String.valueOf(streak > 0 ? streak : Math.max(0, minutesToday));
    }

    /** Tracked label under the numeral, naming exactly what it counts. Pure. */
    static String numeralLabel(int streak, int minutesToday) {
        if (streak > 0) return "DAY STREAK";
        if (minutesToday > 0) return "MIN TODAY";
        return "TODAY";
    }

    /** Pure summary of today's practice: {title, line}. No Android calls, so plain tests cover it. */
    static String[] summary(int streak, int minutesToday) {
        String title = "Today's practice";
        String line;
        if (streak > 0 && minutesToday > 0) {
            line = "Day " + streak + " in a row · " + minutesToday + " min today";
        } else if (streak > 0) {
            line = "Day " + streak + " in a row · nothing logged today yet";
        } else if (minutesToday > 0) {
            line = minutesToday + " min today · open today's session";
        } else {
            line = "Nothing logged today yet";
        }
        return new String[]{title, line};
    }
}
