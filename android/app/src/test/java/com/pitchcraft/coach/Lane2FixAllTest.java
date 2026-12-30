package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Bugscan lane 2 regressions (2026-12-24): async curriculum/SAF loading,
 * corrupt scenario-library quarantine, Coach K 401 retry dedupe.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Lane2FixAllTest {
    private static final Executor DIRECT = Runnable::run;

    // ---- SharedAsyncLoad: dedupe, cache, failure retry, cancel ----

    @Test public void sharedLoadDedupesConcurrentWaitersAndCaches() throws Exception {
        ExecutorService bg = Executors.newSingleThreadExecutor();
        try {
            AtomicInteger loads = new AtomicInteger();
            CountDownLatch release = new CountDownLatch(1);
            SharedAsyncLoad<String> shared = new SharedAsyncLoad<>(bg, () -> {
                loads.incrementAndGet();
                release.await(5, TimeUnit.SECONDS);
                return "curriculum";
            });
            List<String> got = new ArrayList<>();
            CountDownLatch done = new CountDownLatch(2);
            SharedAsyncLoad.Callback<String> cb = new SharedAsyncLoad.Callback<String>() {
                @Override public void onReady(String v) { got.add(v); done.countDown(); }
                @Override public void onError(Throwable e) { fail("unexpected error " + e); }
            };
            shared.load(DIRECT, cb);
            shared.load(DIRECT, cb);
            release.countDown();
            assertTrue(done.await(5, TimeUnit.SECONDS));
            assertEquals(1, loads.get());
            assertEquals(2, got.size());
            assertEquals("curriculum", shared.peek());
            // Cached success: no second load.
            shared.load(DIRECT, cb);
            assertEquals(1, loads.get());
        } finally {
            bg.shutdownNow();
        }
    }

    @Test public void sharedLoadFailureIsNotCachedAndRetrySucceeds() throws Exception {
        ExecutorService bg = Executors.newSingleThreadExecutor();
        try {
            AtomicInteger attempts = new AtomicInteger();
            SharedAsyncLoad<String> shared = new SharedAsyncLoad<>(bg, () -> {
                if (attempts.incrementAndGet() == 1) throw new OutOfMemoryError("parse");
                return "ok";
            });
            CountDownLatch failed = new CountDownLatch(1);
            shared.load(DIRECT, new SharedAsyncLoad.Callback<String>() {
                @Override public void onReady(String v) { fail("must not succeed"); }
                @Override public void onError(Throwable e) {
                    assertTrue(e instanceof OutOfMemoryError);
                    failed.countDown();
                }
            });
            assertTrue(failed.await(5, TimeUnit.SECONDS));
            CountDownLatch retried = new CountDownLatch(1);
            shared.load(DIRECT, new SharedAsyncLoad.Callback<String>() {
                @Override public void onReady(String v) {
                    assertEquals("ok", v);
                    retried.countDown();
                }
                @Override public void onError(Throwable e) { fail("retry must succeed"); }
            });
            assertTrue(retried.await(5, TimeUnit.SECONDS));
            assertEquals(2, attempts.get());
        } finally {
            bg.shutdownNow();
        }
    }

    @Test public void sharedLoadCancelSuppressesOnlyThatWaiter() throws Exception {
        ExecutorService bg = Executors.newSingleThreadExecutor();
        try {
            CountDownLatch release = new CountDownLatch(1);
            SharedAsyncLoad<String> shared = new SharedAsyncLoad<>(bg, () -> {
                release.await(5, TimeUnit.SECONDS);
                return "ok";
            });
            AtomicInteger cancelledCallbacks = new AtomicInteger();
            SharedAsyncLoad.Handle handle = shared.load(DIRECT,
                    new SharedAsyncLoad.Callback<String>() {
                        @Override public void onReady(String v) { cancelledCallbacks.incrementAndGet(); }
                        @Override public void onError(Throwable e) { cancelledCallbacks.incrementAndGet(); }
                    });
            CountDownLatch kept = new CountDownLatch(1);
            shared.load(DIRECT, new SharedAsyncLoad.Callback<String>() {
                @Override public void onReady(String v) { kept.countDown(); }
                @Override public void onError(Throwable e) { fail("unexpected"); }
            });
            handle.cancel();
            release.countDown();
            assertTrue(kept.await(5, TimeUnit.SECONDS));
            assertEquals(0, cancelledCallbacks.get());
            assertEquals("ok", shared.peek());
        } finally {
            bg.shutdownNow();
        }
    }

    // ---- AsyncWork: exactly-once, cancel, error state ----

    @Test public void asyncWorkDeliversOnceAndCancelSuppresses() throws Exception {
        ExecutorService bg = Executors.newSingleThreadExecutor();
        try {
            CountDownLatch release = new CountDownLatch(1);
            AtomicInteger callbacks = new AtomicInteger();
            AsyncWork.Handle<String> handle = AsyncWork.submit(bg, DIRECT, () -> {
                release.await(5, TimeUnit.SECONDS);
                return "imported";
            }, new AsyncWork.Callback<String>() {
                @Override public void onReady(String v) { callbacks.incrementAndGet(); }
                @Override public void onError(Throwable e) { callbacks.incrementAndGet(); }
            });
            assertEquals(AsyncWork.State.LOADING, handle.state());
            assertTrue(handle.cancel());
            release.countDown();
            bg.submit(() -> { }).get(5, TimeUnit.SECONDS);
            assertEquals(0, callbacks.get());
            assertEquals(AsyncWork.State.CANCELLED, handle.state());

            CountDownLatch done = new CountDownLatch(1);
            AsyncWork.Handle<String> ok = AsyncWork.submit(bg, DIRECT, () -> "done",
                    new AsyncWork.Callback<String>() {
                        @Override public void onReady(String v) {
                            assertEquals("done", v);
                            done.countDown();
                        }
                        @Override public void onError(Throwable e) { fail("unexpected"); }
                    });
            assertTrue(done.await(5, TimeUnit.SECONDS));
            assertEquals(AsyncWork.State.READY, ok.state());
            assertFalse("settled work cannot be cancelled", ok.cancel());
        } finally {
            bg.shutdownNow();
        }
    }

    @Test public void asyncWorkErrorReachesErrorState() throws Exception {
        ExecutorService bg = Executors.newSingleThreadExecutor();
        try {
            CountDownLatch done = new CountDownLatch(1);
            AsyncWork.Handle<String> handle = AsyncWork.submit(bg, DIRECT, () -> {
                throw new IllegalStateException("provider died");
            }, new AsyncWork.Callback<String>() {
                @Override public void onReady(String v) { fail("must not succeed"); }
                @Override public void onError(Throwable e) {
                    assertEquals("provider died", e.getMessage());
                    done.countDown();
                }
            });
            assertTrue(done.await(5, TimeUnit.SECONDS));
            assertEquals(AsyncWork.State.ERROR, handle.state());
        } finally {
            bg.shutdownNow();
        }
    }

    // ---- Corrupt scenario library quarantine ----

    @Test public void corruptLibraryIsQuarantinedAndNeverOverwritten() {
        Context ctx = RuntimeEnvironment.getApplication();
        PitchCraftStore store = new PitchCraftStore(ctx);
        store.put("board.scenarios", "{not json at all");
        store.remove(PitchBoardView.SCENARIOS_CORRUPT_KEY);
        PitchBoardView board = new PitchBoardView(ctx, store);
        assertTrue(board.corruptLibraryStashed());
        assertEquals("{not json at all", store.get(PitchBoardView.SCENARIOS_CORRUPT_KEY, ""));
        // Every writer refuses; the original blob is untouched.
        assertEquals(-1, board.saveScenario());
        assertEquals(-1, board.duplicateScenario());
        assertFalse(board.duplicateLibraryEntry(0));
        assertFalse(board.deleteScenario(0));
        assertNotNull(board.renameSavedScenario(0, "New name"));
        assertEquals("{not json at all", store.get("board.scenarios", ""));
        assertEquals(0, board.scenarioNames().length);
        // Explicit recovery only: empty library, stash kept for export.
        board.discardCorruptLibraryAndStartEmpty();
        assertFalse(board.corruptLibraryStashed());
        assertEquals("[]", store.get("board.scenarios", ""));
        assertEquals("{not json at all", board.corruptLibraryRaw());
        assertTrue(board.saveScenario() >= 0);
        board.deleteCorruptLibraryStash();
        assertFalse(board.corruptLibraryStashPresent());
    }

    @Test public void duplicateCopyNameDoesNotReplaceExistingCopy() {
        Context ctx = RuntimeEnvironment.getApplication();
        PitchCraftStore store = new PitchCraftStore(ctx);
        store.put("board.scenarios", "[]");
        PitchBoardView board = new PitchBoardView(ctx, store);
        board.setScenarioName("Press trap");
        assertTrue(board.saveScenario() >= 0);
        assertTrue(board.duplicateScenario() >= 0);
        assertEquals("Press trap copy", board.scenarioName());
        board.setScenarioName("Press trap");
        assertTrue(board.duplicateScenario() >= 0);
        assertEquals("Press trap copy 2", board.scenarioName());
        assertEquals(3, board.scenarioNames().length);
    }

    // ---- Coach K 401 retry dedupe ----

    @Test public void coachRetryGateRefusesDuplicateStreamAndSecondRetry() {
        CoachRetryGate gate = new CoachRetryGate();
        assertNotNull(gate.idempotencyKey());
        assertEquals(gate.idempotencyKey(), gate.idempotencyKey());
        assertTrue(gate.tryBeginRetry());
        assertFalse("only one retry", gate.tryBeginRetry());
        assertTrue(gate.tryDeliverFinal());
        assertFalse("only one final delivery", gate.tryDeliverFinal());

        CoachRetryGate streamed = new CoachRetryGate();
        streamed.noteDeltaDelivered("partial reply");
        assertTrue(streamed.anyDeltaDelivered());
        assertFalse("retry after delivered deltas would duplicate text",
                streamed.tryBeginRetry());
    }

    @Test public void coach401DetectionUsesTypedStatusNotServerText() {
        try {
            CoachApi.replyFromResponse("{\"reply\":\"HTTP 401 lol\"}", 503);
            fail("expected throw");
        } catch (CoachApi.HttpStatusException e) {
            assertEquals(503, e.status);
            assertFalse(CoachBridge.isInstallTokenRejected(e));
        }
        try {
            CoachApi.replyFromResponse("{}", 401);
            fail("expected throw");
        } catch (CoachApi.HttpStatusException e) {
            assertEquals(401, e.status);
            assertTrue(CoachBridge.isInstallTokenRejected(e));
        }
        assertFalse(CoachBridge.isInstallTokenRejected(
                new IllegalStateException("Coach K request failed (HTTP 401).")));
    }
}
