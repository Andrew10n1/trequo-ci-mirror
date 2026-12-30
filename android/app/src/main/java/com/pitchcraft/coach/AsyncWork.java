package com.pitchcraft.coach;

import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * One background task with a main-thread-only result (bugscan lane 2, ANR fix).
 *
 * <p>Contract: {@code work} runs on {@code background}; exactly one of
 * {@code onReady}/{@code onError} runs, on {@code poster} (the main-thread
 * executor in production), unless the handle is cancelled first — a cancelled
 * task delivers nothing, even if the work already finished and its callback
 * is queued. Cancellation prevents a not-yet-started task from starting; it
 * deliberately does not interrupt running IO (interrupting a half-written
 * backup restore or SAF copy is worse than letting it finish and discarding
 * the result — callers that supersede work serialise it on one executor, so
 * the newest task still wins the final state).
 *
 * <p>Failure is fail-closed: any {@link Throwable} from the work (including
 * {@link OutOfMemoryError} from a large parse) reaches {@code onError}; it
 * never escapes onto the background thread silently and never reaches the UI
 * as a half-applied result. Pure Java so the contract is JVM-testable.
 */
final class AsyncWork {
    enum State { LOADING, READY, ERROR, CANCELLED }

    interface Callback<T> {
        void onReady(T value);
        void onError(Throwable error);
    }

    static final class Handle<T> {
        private final AtomicReference<State> state = new AtomicReference<>(State.LOADING);
        private final AtomicBoolean delivered = new AtomicBoolean();
        private volatile Future<?> future;

        /** Suppress delivery; prevent start if still queued. Returns false if already settled. */
        boolean cancel() {
            if (!state.compareAndSet(State.LOADING, State.CANCELLED)) return false;
            Future<?> f = future;
            if (f != null) f.cancel(false);
            return true;
        }

        State state() { return state.get(); }
        boolean isCancelled() { return state.get() == State.CANCELLED; }
        boolean isSettled() { return state.get() != State.LOADING; }
    }

    private AsyncWork() {}

    static <T> Handle<T> submit(ExecutorService background, Executor poster,
                                Callable<T> work, Callback<T> callback) {
        Handle<T> handle = new Handle<>();
        if (background == null || poster == null || work == null || callback == null) {
            handle.state.set(State.ERROR);
            if (poster != null && callback != null) {
                poster.execute(() -> {
                    if (handle.delivered.compareAndSet(false, true)) {
                        callback.onError(new IllegalArgumentException("Background work was not configured."));
                    }
                });
            }
            return handle;
        }
        try {
            handle.future = background.submit(() -> {
                T value = null;
                Throwable failure = null;
                try {
                    value = work.call();
                } catch (Throwable t) {
                    failure = t;
                }
                final T result = value;
                final Throwable error = failure;
                // Settle before posting so cancel() racing the poster queue
                // either wins outright (CANCELLED, nothing delivered) or
                // loses to a settled state whose delivery is already owed.
                State settled = error == null ? State.READY : State.ERROR;
                if (!handle.state.compareAndSet(State.LOADING, settled)) return;
                poster.execute(() -> {
                    if (handle.isCancelled()) return;
                    if (!handle.delivered.compareAndSet(false, true)) return;
                    if (error == null) callback.onReady(result);
                    else callback.onError(error);
                });
            });
        } catch (RejectedExecutionException e) {
            // Pool shut down with its activity: settle as error, deliver once.
            if (handle.state.compareAndSet(State.LOADING, State.ERROR)) {
                poster.execute(() -> {
                    if (!handle.isCancelled() && handle.delivered.compareAndSet(false, true)) {
                        callback.onError(e);
                    }
                });
            }
        }
        return handle;
    }
}
