package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Opt-in, local-only diagnostics log (audit item 7, 10 Dec 2026).
 *
 * <p>Off by default. When the learner turns it on in Settings, the app keeps a short log on this
 * device only: uncaught exceptions (crash) and stretches where the main thread stops responding
 * (stall). Nothing is uploaded, nothing leaves the device, and the log file is excluded from
 * Android Auto Backup, cloud backup and device transfer (see backup_rules.xml and
 * data_extraction_rules.xml). The log records error names and code locations only — never lesson
 * answers, notes, match logs or player data, which the handlers never see.
 *
 * <p>Honesty limits, stated plainly: an Android app cannot observe a real ANR (the system decides
 * that), so a stall entry means "the main thread did not answer for this long", not "an ANR
 * happened". A crash entry is written with a synchronous commit so it survives the process dying;
 * anything else uses apply. The log holds at most {@link #MAX_ENTRIES} entries, oldest dropped.
 */
final class DiagnosticsLog {
    static final String PREFS_FILE = "trequo_diagnostics";
    static final String KEY_ENTRIES = "entries.v1";
    static final String OPTIN_KEY = "diagnostics.optin";
    static final int MAX_ENTRIES = 100;
    static final int MAX_STACK_FRAMES = 12;
    /** Cap on one stored entry: large enough to keep a crash's first lines and frames, small
        enough that a full 100-entry log stays well under a megabyte. */
    static final int MAX_MESSAGE_CHARS = 4000;
    /** Main-thread silence longer than this is logged as a stall. */
    static final long STALL_THRESHOLD_MS = 5000;
    private static final long WATCHDOG_INTERVAL_MS = 2000;

    private static volatile boolean optedIn;
    private static volatile Context appContext;
    private static volatile Thread.UncaughtExceptionHandler previousHandler;
    private static volatile Watchdog watchdog;

    private DiagnosticsLog() {}

    /** True when the learner has turned diagnostics on (stored in the main store, so it travels
        with a backup like any other setting). */
    static boolean isOptedIn(KeyValueStore store) {
        return store != null && "1".equals(store.get(OPTIN_KEY, "0"));
    }

    /** Turns diagnostics on or off. Turning on installs the handlers and writes a start entry;
        turning off removes them and leaves the existing log in place until the learner clears it. */
    static void setOptIn(Context context, KeyValueStore store, boolean on) {
        if (store == null) return;
        store.put(OPTIN_KEY, on ? "1" : "0");
        if (on) install(context, store);
        else uninstall();
    }

    /** Installs the crash handler and the main-thread watchdog when opted in. Idempotent:
        calling it twice installs once. Returns true when diagnostics is now active. */
    static synchronized boolean installIfOptedIn(Context context, KeyValueStore store) {
        if (!isOptedIn(store)) return false;
        return install(context, store);
    }

    private static synchronized boolean install(Context context, KeyValueStore store) {
        if (context == null) return false;
        if (optedIn && appContext != null) return true;
        appContext = context.getApplicationContext();
        optedIn = true;
        Thread.UncaughtExceptionHandler current = Thread.getDefaultUncaughtExceptionHandler();
        if (current != null && current != crashHandler) previousHandler = current;
        Thread.setDefaultUncaughtExceptionHandler(crashHandler);
        if (watchdog == null || !watchdog.alive()) {
            watchdog = new Watchdog();
            Thread t = new Thread(watchdog, "TrequoDiagnosticsWatchdog");
            t.setDaemon(true);
            t.start();
        }
        record("start", "Trequo started with diagnostics on.");
        return true;
    }

    /** Removes the handlers and stops the watchdog. The stored log is untouched. */
    static synchronized void uninstall() {
        optedIn = false;
        // Audit C-26: never clobber a handler installed after ours.
        if (Thread.getDefaultUncaughtExceptionHandler() != crashHandler) {
            previousHandler = null;
        } else if (previousHandler != null) {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler);
            previousHandler = null;
        } else if (Thread.getDefaultUncaughtExceptionHandler() == crashHandler) {
            // No handler was installed before ours: null restores the runtime default, so a
            // later crash is still handled by the system instead of by a dead handler.
            Thread.setDefaultUncaughtExceptionHandler(null);
        }
        Watchdog w = watchdog;
        watchdog = null;
        if (w != null) w.stop();
        appContext = null;
    }

    /** Test-only reset: uninstalls and clears static state without touching the stored log. */
    static void uninstallForTest() {
        uninstall();
    }

    private static final Thread.UncaughtExceptionHandler crashHandler =
            new Thread.UncaughtExceptionHandler() {
                @Override
                public void uncaughtException(Thread t, Throwable e) {
                    try {
                        recordCrash(e);
                    } catch (Exception ignored) {
                        // A diagnostics failure must never change how the crash itself is handled.
                    }
                    Thread.UncaughtExceptionHandler prev = previousHandler;
                    if (prev != null) prev.uncaughtException(t, e);
                }
            };

    /** Records an uncaught exception. Synchronous commit: the process is dying, so apply()
        might never reach disk. Never throws. */
    static void recordCrash(Throwable e) {
        if (!optedIn || e == null) return;
        StringBuilder message = new StringBuilder(e.getClass().getName());
        // Audit C-26: exception messages can embed user/endpoint data; the
        // log keeps error name + location only, never the message.
        StackTraceElement[] frames = e.getStackTrace();
        int shown = Math.min(frames == null ? 0 : frames.length, MAX_STACK_FRAMES);
        for (int i = 0; i < shown; i++) {
            message.append("\n  at ").append(frames[i].toString());
        }
        append(appContext, "crash", truncate(message.toString()), true);
    }

    /** Records a main-thread stall. apply() is fine here: the app is still alive. */
    static void recordStall(long blockedMs) {
        if (!optedIn) return;
        long seconds = Math.max(1, blockedMs / 1000);
        append(appContext, "stall",
                "Main thread did not respond for about " + seconds + "s "
                        + "(possible ANR — only the system decides an ANR; this log records unresponsiveness).",
                false);
    }

    static void record(String kind, String message) {
        if (!optedIn) return;
        append(appContext, kind, truncate(message == null ? "" : message), false);
    }

    /** All stored entries, newest first. A corrupt log reads as empty, never throws. */
    static List<Entry> entries(Context context) {
        List<Entry> out = new ArrayList<>();
        if (context == null) return out;
        try {
            String raw = prefs(context).getString(KEY_ENTRIES, "");
            if (raw == null || raw.isEmpty()) return out;
            JSONArray arr = new JSONArray(raw);
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(new Entry(o.optLong("t", 0), o.optString("kind", "?"), o.optString("msg", "")));
            }
        } catch (Exception e) {
            android.util.Log.w("TrequoDiagnostics", "Diagnostics log unreadable; treating as empty.");
        }
        return out;
    }

    static int count(Context context) {
        return entries(context).size();
    }

    /** One readable line per recent entry, newest first, for the Settings screen. */
    static List<String> recentLines(Context context, int max) {
        List<String> lines = new ArrayList<>();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
        for (Entry e : entries(context)) {
            if (lines.size() >= max) break;
            String when = e.timeMillis > 0 ? fmt.format(new Date(e.timeMillis)) : "unknown time";
            String firstLine = e.message.contains("\n") ? e.message.substring(0, e.message.indexOf('\n')) : e.message;
            lines.add(when + " · " + e.kind + " · " + firstLine);
        }
        return lines;
    }

    static void clear(Context context) {
        if (context == null) return;
        prefs(context).edit().remove(KEY_ENTRIES).apply();
    }

    static final class Entry {
        final long timeMillis;
        final String kind;
        final String message;

        Entry(long timeMillis, String kind, String message) {
            this.timeMillis = timeMillis;
            this.kind = kind == null ? "" : kind;
            this.message = message == null ? "" : message;
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE);
    }

    private static String truncate(String message) {
        if (message.length() <= MAX_MESSAGE_CHARS + 64) return message;
        return message.substring(0, MAX_MESSAGE_CHARS) + "…";
    }

    /** Appends one entry, dropping the oldest when the log is full. */
    // Synchronous path is explicit: crash/watchdog entries must reach disk before the
    // process may die; the normal path already uses apply().
    @android.annotation.SuppressLint("ApplySharedPref")
    private static synchronized void append(Context context, String kind, String message, boolean synchronous) {
        if (context == null) return;
        try {
            SharedPreferences p = prefs(context);
            JSONArray arr = new JSONArray();
            String raw = p.getString(KEY_ENTRIES, "");
            if (raw != null && !raw.isEmpty()) arr = new JSONArray(raw);
            JSONObject entry = new JSONObject();
            entry.put("t", System.currentTimeMillis());
            entry.put("kind", kind);
            entry.put("msg", message);
            arr.put(entry);
            while (arr.length() > MAX_ENTRIES) arr.remove(0);
            SharedPreferences.Editor editor = p.edit().putString(KEY_ENTRIES, arr.toString());
            if (synchronous) editor.commit();
            else editor.apply();
        } catch (Exception e) {
            android.util.Log.w("TrequoDiagnostics", "Could not write diagnostics entry.");
        }
    }

    /** Watches the main thread: posts a ping every interval and notices when it is not answered.
        A stall is logged once per episode, not once per interval, and only while opted in. */
    private static final class Watchdog implements Runnable {
        private final AtomicLong lastAnswer = new AtomicLong(System.currentTimeMillis());
        private volatile boolean running = true;
        private volatile boolean inStall;

        public void run() {
            Handler main = new Handler(Looper.getMainLooper());
            while (running) {
                main.post(() -> lastAnswer.set(System.currentTimeMillis()));
                try {
                    Thread.sleep(WATCHDOG_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                if (!running || !optedIn) continue;
                long silentMs = System.currentTimeMillis() - lastAnswer.get();
                if (silentMs >= STALL_THRESHOLD_MS && !inStall) {
                    inStall = true;
                    recordStall(silentMs);
                } else if (silentMs < STALL_THRESHOLD_MS) {
                    inStall = false;
                }
            }
        }

        void stop() {
            running = false;
        }

        boolean alive() {
            return running;
        }
    }
}
