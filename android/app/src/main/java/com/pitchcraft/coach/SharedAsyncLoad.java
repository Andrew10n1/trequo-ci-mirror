package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;

/**
 * One shared, deduplicated background load (bugscan lane 2, ANR fix): the
 * 13.8 MB curriculum parse must happen at most once per process no matter how
 * many activities ask for it, and no asker may parse it on the main thread.
 *
 * <p>Semantics: the first {@link #load} starts the work on the background
 * executor; concurrent loads join the same in-flight attempt instead of
 * starting their own. Success is cached and handed to later loads (still via
 * the caller's poster, so callbacks are always main-thread in production and
 * never fire synchronously inside {@code load}). Failure is <em>not</em>
 * cached: every waiter gets {@code onError} and the next {@code load} retries
 * — a transient read failure must not brick the process. Cancelling a handle
 * suppresses only that waiter's callback; the shared attempt continues for
 * the other waiters (and its success is still cached).
 *
 * <p>Pure Java so the dedupe/retry/cancel contract is JVM-testable.
 */
final class SharedAsyncLoad<T> {
    interface Callback<T> {
        void onReady(T value);
        void onError(Throwable error);
    }

    static final class Handle {
        private volatile boolean cancelled;
        void cancel() { cancelled = true; }
        boolean isCancelled() { return cancelled; }
    }

    private static final class Waiter<T> {
        final Executor poster;
        final Callback<T> callback;
        final Handle handle = new Handle();
        Waiter(Executor poster, Callback<T> callback) {
            this.poster = poster;
            this.callback = callback;
        }
    }

    private final ExecutorService background;
    private final Callable<T> loader;
    private final Object lock = new Object();
    private final List<Waiter<T>> waiters = new ArrayList<>();
    private boolean inFlight;
    private T cached;
    private boolean hasCached;

    SharedAsyncLoad(ExecutorService background, Callable<T> loader) {
        this.background = background;
        this.loader = loader;
    }

    /** The cached success, or null while unloaded/failed. Never starts work. */
    T peek() {
        synchronized (lock) {
            return hasCached ? cached : null;
        }
    }

    boolean isLoading() {
        synchronized (lock) {
            return inFlight;
        }
    }

    /** Seed a success produced elsewhere (e.g. MainActivity's worker parse). */
    void seed(T value) {
        if (value == null) return;
        List<Waiter<T>> toNotify;
        synchronized (lock) {
            if (hasCached) return;
            cached = value;
            hasCached = true;
            inFlight = false;
            toNotify = new ArrayList<>(waiters);
            waiters.clear();
        }
        deliver(toNotify, value, null);
    }

    Handle load(Executor poster, Callback<T> callback) {
        Waiter<T> waiter = new Waiter<>(poster, callback);
        T ready;
        boolean start;
        synchronized (lock) {
            if (hasCached) {
                ready = cached;
                start = false;
            } else {
                ready = null;
                waiters.add(waiter);
                start = !inFlight;
                inFlight = true;
            }
        }
        if (ready != null) {
            List<Waiter<T>> one = new ArrayList<>(1);
            one.add(waiter);
            deliver(one, ready, null);
        } else if (start) {
            try {
                background.execute(this::runLoad);
            } catch (RuntimeException rejected) {
                settle(null, rejected);
            }
        }
        return waiter.handle;
    }

    private void runLoad() {
        T value = null;
        Throwable failure = null;
        try {
            value = loader.call();
            if (value == null) failure = new IllegalStateException("Load produced no result.");
        } catch (Throwable t) {
            // Throwable, not Exception: an OOM from the curriculum parse must
            // reach every waiter's error state, not kill the worker silently.
            failure = t;
        }
        settle(value, failure);
    }

    private void settle(T value, Throwable failure) {
        List<Waiter<T>> toNotify;
        synchronized (lock) {
            if (hasCached) return; // seeded while loading; waiters already served
            inFlight = false;
            if (failure == null) {
                cached = value;
                hasCached = true;
            }
            toNotify = new ArrayList<>(waiters);
            waiters.clear();
        }
        deliver(toNotify, value, failure);
    }

    private void deliver(List<Waiter<T>> targets, T value, Throwable failure) {
        for (Waiter<T> waiter : targets) {
            waiter.poster.execute(() -> {
                if (waiter.handle.isCancelled()) return;
                if (failure == null) waiter.callback.onReady(value);
                else waiter.callback.onError(failure);
            });
        }
    }

    /** Test-only: forget the cached success so a fresh load can be exercised. */
    void resetForTest() {
        synchronized (lock) {
            cached = null;
            hasCached = false;
            inFlight = false;
            waiters.clear();
        }
    }
}
