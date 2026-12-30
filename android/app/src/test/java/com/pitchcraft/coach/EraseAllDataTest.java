// Erase-all test (Lane C landing patch 2026-12-20 — staged locally,
// not yet landed/pushed, NOT RUN). Compile-checked vs /tmp
// JUnit/Robolectric stubs; running needs the real harness
// (testImplementation junit 4.13.2 + robolectric 4.18.1, already in
// app/build.gradle). Style follows BackupActionsTest (@Config sdk 28).
package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Erase-all (NEXT-SLICE §2.4). Under Robolectric, WorkManager is not
 * initialised and AndroidKeyStore does not exist, so "work"/"keystore"
 * (and possibly "webview") legitimately appear in the failed list here;
 * on a device all three must succeed. The assertions therefore pin the
 * stores Robolectric can model — prefs files, files/cache trees — and
 * require that NOTHING ELSE fails. Device tier (seed real data, erase,
 * force-stop, relaunch, no resurrection, reminders cancelled, TalkBack)
 * is separate and not claimed by this test.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class EraseAllDataTest {

    private static final Set<String> ROBOLECTRIC_ONLY_FAILURES =
            new HashSet<>(Arrays.asList("work", "keystore", "webview"));

    private Context context() {
        return RuntimeEnvironment.getApplication();
    }

    private void seedFile(File dir, String name) throws Exception {
        File sub = new File(dir, "sub");
        assertTrue(sub.mkdirs() || sub.isDirectory());
        try (FileOutputStream out = new FileOutputStream(new File(sub, name))) {
            out.write(1);
        }
    }

    /** Runs the async erase to completion: idle the main looper, and
     *  if an async step never settles under Robolectric, advance past
     *  the production timeout so it is reported failed, not hung. */
    private List<String> erase(Context ctx) {
        List<List<String>> done = new java.util.ArrayList<>();
        EraseAllData.eraseAllAsync(ctx, done::add);
        ShadowLooper.idleMainLooper();
        if (done.isEmpty()) {
            ShadowLooper.idleMainLooper(
                    EraseAllData.ASYNC_TIMEOUT_MS + 1000, TimeUnit.MILLISECONDS);
        }
        assertEquals("erase completion must fire exactly once", 1, done.size());
        return done.get(0);
    }

    private void assertOnlyRobolectricFailures(List<String> failed) {
        for (String step : failed) {
            assertTrue("unexpected erase failure: " + step + " (all: " + failed + ")",
                    ROBOLECTRIC_ONLY_FAILURES.contains(step));
        }
    }

    @Test
    public void eraseClearsEveryPrefsFileAndFileTree() throws Exception {
        Context ctx = context();
        for (String prefs : EraseAllData.PREFS_FILES) {
            ctx.getSharedPreferences(prefs, Context.MODE_PRIVATE)
                    .edit().putString("seed", "x").commit();
            assertFalse(ctx.getSharedPreferences(prefs, Context.MODE_PRIVATE)
                    .getAll().isEmpty());
        }
        seedFile(ctx.getFilesDir(), "detector.bin");
        seedFile(ctx.getCacheDir(), "photo.jpg");

        List<String> failed = erase(ctx);

        assertOnlyRobolectricFailures(failed);
        for (String prefs : EraseAllData.PREFS_FILES) {
            assertTrue(prefs + " not empty",
                    ctx.getSharedPreferences(prefs, Context.MODE_PRIVATE)
                            .getAll().isEmpty());
            File backing = new File(ctx.getApplicationInfo().dataDir,
                    "shared_prefs/" + prefs + ".xml");
            assertFalse(prefs + " backing file survived", backing.exists());
        }
        assertEquals(0, ctx.getFilesDir().listFiles().length);
        assertEquals(0, ctx.getCacheDir().listFiles().length);
    }

    @Test
    public void eraseOnFreshInstallIsIdempotent() {
        Context ctx = context();
        assertOnlyRobolectricFailures(erase(ctx));
        // Second run: absent prefs files / aliases are success, not failure.
        assertOnlyRobolectricFailures(erase(ctx));
    }

    @Test
    public void inventoryCoversVerifiedStoreNames() {
        // Pins the audited inventory so a renamed prefs file or key alias
        // fails loudly here instead of silently surviving an erase.
        // Re-verify against SecureSecretStore / PitchCraftStore /
        // DiagnosticsLog / DJugendData on the shipping branch.
        assertEquals(
                new HashSet<>(Arrays.asList("pitchcraft", "pitchcraft_playerdev",
                        "trequo_diagnostics", "pitchcraft-secrets")),
                new HashSet<>(Arrays.asList(EraseAllData.PREFS_FILES)));
        assertEquals(
                new HashSet<>(Arrays.asList("pitchcraft.credentials.v1")),
                new HashSet<>(Arrays.asList(EraseAllData.KEY_ALIASES)));
    }

    @Test
    public void asyncGateSettlesExactlyOnceAndTimeoutFailsPending() {
        // The await contract: completion waits for every async step,
        // a late/duplicate settle cannot re-fire it, and a step that
        // never settles is failed by the timeout, not waited on forever.
        List<String> failed = new java.util.ArrayList<>();
        int[] settled = {0};
        EraseAllData.AsyncGate gate =
                new EraseAllData.AsyncGate(failed, () -> settled[0]++);
        gate.expect("work");
        gate.expect("webview");
        gate.settle("work", true);
        assertEquals(0, settled[0]);
        gate.settle("work", false);
        assertEquals(0, settled[0]);
        assertTrue(failed.isEmpty());
        gate.timeout();
        assertEquals(1, settled[0]);
        assertEquals(java.util.Collections.singletonList("webview"), failed);
        gate.settle("webview", true);
        gate.timeout();
        assertEquals(1, settled[0]);
        assertEquals(java.util.Collections.singletonList("webview"), failed);
    }

    // Partial-failure case (NEXT-SLICE §2.4): force one step to throw and
    // assert it is reported while the others still run. Not written as a
    // live test yet — there is no clean seam to force a failure under
    // Robolectric (read-only dirs are ignored when tests run as root, and
    // adding a test-only injection seam to production code was judged
    // worse than the gap). Options at landing time, in preference order:
    // 1) device/emulator test with a genuinely undeletable file;
    // 2) accept the step() isolation by inspection + the allowed-failure
    //    assertions above, which already prove failed steps do not stop
    //    the prefs/files steps that run after them.
}
