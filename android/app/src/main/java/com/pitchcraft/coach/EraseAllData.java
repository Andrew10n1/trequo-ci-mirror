// Erase-all (release slice, landed 2026-12-20; audit C-29 comment fix). Compile-checked vs android-35
// android.jar + /tmp WorkManager stub; real dep already in
// app/build.gradle (androidx.work:work-runtime:2.9.1). Names verified
// read-only against ~/workspace/trequo-tree (older export — RE-VERIFY
// on the shipping branch before landing):
//   prefs "pitchcraft"            PitchCraftStore.FILE / SessionDesignStore.PREFS
//   prefs "pitchcraft_playerdev"  DJugendData.PLAYER_FILE / PlayerDevelopmentView.FILE
//   prefs "trequo_diagnostics"    DiagnosticsLog.PREFS_FILE
//   prefs "pitchcraft-secrets"    SecureSecretStore.SECRETS_FILE
//   key alias "pitchcraft.credentials.v1"  SecureSecretStore.KEY_ALIAS
//   WorkManager review reminders  ReviewReminders (tag "review-reminder")
package com.pitchcraft.coach;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import androidx.work.Operation;
import androidx.work.WorkManager;
import com.google.common.util.concurrent.ListenableFuture;
import java.io.File;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Erase-all: wipes every on-device store the app owns, in an order that
 * stops anything re-creating data mid-wipe (work/notifications first,
 * prefs/keystore/files last).
 *
 * <p>Contract:
 * <ul>
 *   <li>Call on the main thread (WebView creation requires a Looper).</li>
 *   <li>Asynchronous steps (WorkManager cancel/prune, cookie removal)
 *       are awaited before the destructive steps run and before the
 *       completion callback fires: the caller must not restart/exit
 *       until then, or the process exit can kill them mid-flight.
 *       Blocking the main thread instead would deadlock — the cookie
 *       callback is delivered on the caller's Looper. An async step
 *       that does not settle within {@link #ASYNC_TIMEOUT_MS} is
 *       reported as failed (partial failure), never silently rounded
 *       to "done", so the flow always reaches a next step.</li>
 *   <li>The completion callback receives the names of steps that
 *       FAILED; empty = fully erased. It fires exactly once, on the
 *       main thread. Steps are independent: one failure does not stop
 *       the rest.</li>
 *   <li>Idempotent: erasing a fresh install succeeds (absent prefs files
 *       and absent key aliases are success, not failure).</li>
 *   <li>Caller MUST restart to a clean entry point afterwards
 *       ({@link #restartToLauncher}) so in-memory {@code *Store} caches
 *       cannot re-save stale state over the wipe. If the returned list
 *       is non-empty, show the failures first and restart only on the
 *       user's acknowledgement.</li>
 * </ul>
 *
 * <p>Not erasable here (state this in UI + privacy policy): backup/export
 * files the user saved elsewhere, Auto Backup already uploaded to the
 * user's Google account (a restore can resurrect the backed-up
 * {@code pitchcraft} prefs), Coach K server-side rate-limit counters
 * keyed by the old install ID, and publisher-side cookies already sent.
 * WorkManager's own database is cancelled + pruned, not deleted live
 * (deleting it under an initialised WorkManager is unsafe); pruned rows
 * carry no user content beyond work specs for the cancelled reminders.
 */
final class EraseAllData {

    static final String[] PREFS_FILES = {
        "pitchcraft", "pitchcraft_playerdev",
        "trequo_diagnostics", "pitchcraft-secrets"
    };

    /** Only the app's own alias — never "delete every alias", so a future
     *  feature key that must survive is not wiped by accident. Add new
     *  app-owned aliases here when they are created. */
    static final String[] KEY_ALIASES = {"pitchcraft.credentials.v1"};

    private EraseAllData() {}

    /** Bounded wait for the async steps; past this they count as failed. */
    static final long ASYNC_TIMEOUT_MS = 10_000L;

    /** Completion callback: failed step names, empty = fully erased. */
    interface Completion {
        void onComplete(List<String> failed);
    }

    /**
     * Erases everything, awaiting the async steps (work, cookies)
     * before wiping prefs/files and before reporting completion.
     * Main thread only; {@code completion} fires exactly once on the
     * main thread.
     */
    static void eraseAllAsync(Context context, Completion completion) {
        Context ctx = context.getApplicationContext();
        List<String> failed = new ArrayList<>();
        Handler main = new Handler(Looper.getMainLooper());
        AsyncGate gate = new AsyncGate(failed, () -> {
            // Async steps settled (or timed out): nothing is left that
            // could re-create data, so the destructive steps run now.
            eraseStores(ctx, failed);
            completion.onComplete(failed);
        });
        Runnable timeout = gate::timeout;
        // Arm the timeout before starting anything, and disarm it when
        // the gate settles normally (the wrapper below runs first).
        main.postDelayed(timeout, ASYNC_TIMEOUT_MS);
        gate.setOnSettled(() -> main.removeCallbacks(timeout));

        step(failed, "notifications", () -> {
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            if (nm != null) nm.cancelAll();
        });

        gate.expect("work");
        gate.expect("webview");
        startWorkErase(ctx, main, gate);
        startWebViewErase(ctx, gate);
    }

    /** WorkManager cancel + prune, awaited via their futures. */
    private static void startWorkErase(Context ctx, Handler main, AsyncGate gate) {
        WorkManager work;
        try {
            work = WorkManager.getInstance(ctx);
        } catch (Exception e) {
            gate.settle("work", false);
            return;
        }
        awaitOperation(work.cancelAllWork(), main, cancelled ->
                awaitOperation(work.pruneWork(), main, pruned ->
                        gate.settle("work", cancelled && pruned)));
    }

    private interface OperationDone {
        void onDone(boolean success);
    }

    /** Reports an Operation's real outcome on the main thread. */
    private static void awaitOperation(Operation operation, Handler main,
                                       OperationDone done) {
        // getResult() is ListenableFuture<State.SUCCESS> in
        // work-runtime 2.9.1; wildcard keeps the SUCCESS instanceof
        // check below valid without narrowing the await semantics.
        ListenableFuture<? extends Operation.State> future;
        try {
            future = operation.getResult();
        } catch (Exception e) {
            main.post(() -> done.onDone(false));
            return;
        }
        future.addListener(() -> {
            boolean success;
            try {
                success = future.get() instanceof Operation.State.SUCCESS;
            } catch (Exception e) {
                success = false;
            }
            boolean result = success;
            main.post(() -> done.onDone(result));
        }, runnable -> runnable.run());
    }

    /** WebView stores synchronously; cookies via their async callback. */
    private static void startWebViewErase(Context ctx, AsyncGate gate) {
        boolean[] syncOk = {true};
        try {
            WebView webView = new WebView(ctx);
            try {
                webView.clearCache(true);
                webView.clearHistory();
                webView.clearFormData();
            } finally {
                webView.destroy();
            }
            WebStorage.getInstance().deleteAllData();
        } catch (Exception e) {
            syncOk[0] = false;
        }
        try {
            CookieManager cookies = CookieManager.getInstance();
            // The callback value only says whether any cookie existed;
            // receiving it at all is the completion signal. Flush after
            // it, so the removal is durable before we report done.
            cookies.removeAllCookies(removed -> {
                boolean flushed = true;
                try {
                    cookies.flush();
                } catch (Exception e) {
                    flushed = false;
                }
                gate.settle("webview", syncOk[0] && flushed);
            });
        } catch (Exception e) {
            gate.settle("webview", false);
        }
    }

    /** Synchronous stores, run only after the async steps settle. */
    private static void eraseStores(Context ctx, List<String> failed) {
        for (String prefs : PREFS_FILES) {
            step(failed, "prefs:" + prefs, () -> erasePrefs(ctx, prefs));
        }
        step(failed, "keystore", () -> {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            for (String alias : KEY_ALIASES) {
                if (ks.containsAlias(alias)) ks.deleteEntry(alias);
            }
        });
        step(failed, "databases", () -> {
            // No app databases exist in the audited tree; this keeps the
            // wipe complete if one is added. WorkManager's DB is skipped
            // (cancelled + pruned above; unsafe to delete live).
            for (String name : ctx.databaseList()) {
                if (name.startsWith("androidx.work")) continue;
                if (!ctx.deleteDatabase(name)) {
                    throw new IllegalStateException("database " + name);
                }
            }
        });
        step(failed, "files", () -> deleteChildren(ctx.getFilesDir()));
        step(failed, "noBackupFiles", () -> deleteChildren(ctx.getNoBackupFilesDir()));
        step(failed, "cache", () -> deleteChildren(ctx.getCacheDir()));
        step(failed, "codeCache", () -> deleteChildren(ctx.getCodeCacheDir()));
        step(failed, "externalCache", () -> deleteChildren(ctx.getExternalCacheDir()));
        step(failed, "externalFiles", () -> deleteChildren(ctx.getExternalFilesDir(null)));
    }

    /**
     * Exactly-once gate over the named async steps. A step settles
     * once (later settles are ignored); {@link #timeout()} fails every
     * step still pending. Pure logic, unit-tested without Android.
     */
    static final class AsyncGate {
        private final List<String> failed;
        private final Runnable onSettled;
        private final Set<String> pending = new LinkedHashSet<>();
        private Runnable beforeSettled;
        private boolean finished;

        AsyncGate(List<String> failed, Runnable onSettled) {
            this.failed = failed;
            this.onSettled = onSettled;
        }

        /** Runs once, just before onSettled (e.g. disarm the timeout). */
        void setOnSettled(Runnable beforeSettled) {
            this.beforeSettled = beforeSettled;
        }

        synchronized void expect(String name) {
            if (!finished) pending.add(name);
        }

        synchronized void settle(String name, boolean success) {
            if (finished || !pending.remove(name)) return;
            if (!success && !failed.contains(name)) failed.add(name);
            if (pending.isEmpty()) finish();
        }

        synchronized void timeout() {
            if (finished) return;
            for (String name : pending) {
                if (!failed.contains(name)) failed.add(name);
            }
            pending.clear();
            finish();
        }

        private void finish() {
            finished = true;
            if (beforeSettled != null) beforeSettled.run();
            onSettled.run();
        }
    }

    /**
     * Restarts into the launcher entry point in a fresh process so no
     * in-memory store survives the wipe. This exits the process: call it
     * last, after any partial-failure message has been acknowledged.
     */
    static void restartToLauncher(Activity activity) {
        Intent launch = activity.getPackageManager()
                .getLaunchIntentForPackage(activity.getPackageName());
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(launch);
        }
        activity.finishAffinity();
        Runtime.getRuntime().exit(0);
    }

    private static void erasePrefs(Context ctx, String name) {
        // Clear first (commit, not apply: the wipe must be durable before
        // we report success), then delete the backing file so nothing is
        // left for a backup/restore of the empty file to resurrect.
        boolean cleared = ctx.getSharedPreferences(name, Context.MODE_PRIVATE)
                .edit().clear().commit();
        if (!cleared) throw new IllegalStateException("clear " + name);
        boolean deleted = ctx.deleteSharedPreferences(name);
        if (!deleted) {
            // deleteSharedPreferences also returns false when the file
            // never existed (fresh install) — that is success. Only a
            // file still on disk after the clear is a real failure; its
            // contents are already empty either way.
            File backing = new File(ctx.getApplicationInfo().dataDir,
                    "shared_prefs/" + name + ".xml");
            if (backing.exists()) {
                throw new IllegalStateException("delete " + name);
            }
        }
    }

    /** Deletes everything inside {@code dir} (the dir itself stays, as
     *  Android expects). Collects failures instead of stopping at the
     *  first undeletable entry, then reports once. Null dir = absent
     *  storage (e.g. no external storage) = success. */
    private static void deleteChildren(File dir) {
        if (dir == null) return;
        List<String> undeleted = new ArrayList<>();
        File[] kids = dir.listFiles();
        if (kids != null) {
            for (File kid : kids) deleteTree(kid, undeleted);
        }
        if (!undeleted.isEmpty()) {
            throw new IllegalStateException("undeleted: " + undeleted);
        }
    }

    private static void deleteTree(File file, List<String> undeleted) {
        File[] kids = file.listFiles();
        if (kids != null) {
            for (File kid : kids) deleteTree(kid, undeleted);
        }
        if (!file.delete()) undeleted.add(file.getPath());
    }

    private interface Body { void run() throws Exception; }

    private static void step(List<String> failed, String name, Body body) {
        try {
            body.run();
        } catch (Exception e) {
            failed.add(name);
        }
    }
}
