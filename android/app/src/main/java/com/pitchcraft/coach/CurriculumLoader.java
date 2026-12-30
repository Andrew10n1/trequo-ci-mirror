package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The one way a secondary Activity gets the curriculum (bugscan lane 2, P1):
 * process-death restore straight into Drill Library / Reader / Session
 * Design / Story Mode used to read + hash + parse the 13.8 MB asset on the
 * main thread, because {@link CurriculumRepository}'s fast path only helps
 * once another Activity has already parsed it.
 *
 * <p>Now: {@link #peek()} serves the already-parsed tree synchronously with
 * no IO; otherwise {@link #loadAsync} runs the single shared parse on a
 * background executor (deduplicated across activities by
 * {@link SharedAsyncLoad}) and delivers on the main thread. Callers show
 * {@link #loadingView(Activity)} while waiting and {@link #errorView} on
 * failure, and cancel their handle in {@code onDestroy} so a dead Activity
 * is never repainted. The shared attempt itself is not cancelled by one
 * Activity leaving — the next screen still needs the parse.
 */
final class CurriculumLoader {
    interface Callback {
        void onReady(CurriculumRepository curriculum);
        void onError(Throwable error);
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "trequo-curriculum");
        t.setDaemon(true);
        return t;
    });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Executor MAIN_POSTER = MAIN::post;

    /** Application context of the first asker; never an Activity (no leak). */
    private static volatile Context appContext;

    private static final SharedAsyncLoad<CurriculumRepository> SHARED =
            new SharedAsyncLoad<>(WORKER, () -> {
                Context context = appContext;
                if (context == null) {
                    throw new IllegalStateException("Curriculum load started without a context.");
                }
                return new CurriculumRepository(context);
            });

    private CurriculumLoader() {}

    /** Already-parsed curriculum, or null. No IO; safe on the main thread. */
    static CurriculumRepository peek() {
        CurriculumRepository loaded = CurriculumRepository.loadedOrNull();
        if (loaded != null) SHARED.seed(loaded);
        return loaded != null ? loaded : SHARED.peek();
    }

    static boolean isLoading() {
        return SHARED.isLoading();
    }

    /**
     * Load (or join the in-flight load). Callbacks run on the main thread,
     * never synchronously. Cancel the returned handle when the asking
     * Activity is destroyed.
     */
    static SharedAsyncLoad.Handle loadAsync(Context context, Callback callback) {
        if (context != null && appContext == null) {
            appContext = context.getApplicationContext();
        }
        CurriculumRepository loaded = CurriculumRepository.loadedOrNull();
        if (loaded != null) SHARED.seed(loaded);
        return SHARED.load(MAIN_POSTER, new SharedAsyncLoad.Callback<CurriculumRepository>() {
            @Override public void onReady(CurriculumRepository value) {
                callback.onReady(value);
            }
            @Override public void onError(Throwable error) {
                android.util.Log.e("Trequo", "Bundled curriculum did not load", error);
                callback.onError(error);
            }
        });
    }

    /** Loading state for a secondary Activity waiting on the parse. */
    static View loadingView(Activity activity) {
        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(TrequoTheme.BG);
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = PremiumUi.dp(activity, PremiumUi.PAGE_PAD_DP);
        column.setPadding(pad, pad, pad, pad);
        column.addView(PremiumShell.loadingState(activity));
        scroll.addView(column);
        return scroll;
    }

    /**
     * Error state: retry the load, or continue without the curriculum where
     * the screen can degrade (lesson names fall back to ids). Fail-closed —
     * nothing is rendered from a half-parsed tree.
     */
    static View errorView(Activity activity, Runnable retry, Runnable continueWithout) {
        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(TrequoTheme.BG);
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = PremiumUi.dp(activity, PremiumUi.PAGE_PAD_DP);
        column.setPadding(pad, pad, pad, pad);
        column.addView(PremiumShell.stateScreen(activity, "error",
                "Trequo could not\nread its curriculum",
                "Your notes and plans are untouched. Try again, or continue "
                        + "without lesson names for now.",
                "Try again", retry));
        if (continueWithout != null) {
            column.addView(TrequoUi.secondaryButton(activity,
                    "Continue without lesson names", continueWithout));
        }
        scroll.addView(column);
        return scroll;
    }
}
