package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/** Diagnostics log: opt-in default off, local-only storage, cap, clear, handler restore. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class DiagnosticsLogTest {

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> map = new HashMap<>();

        @Override
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }

        @Override
        public void put(String key, String value) {
            map.put(key, value);
        }
    }

    private Context app;
    private MapStore store;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        store = new MapStore();
        DiagnosticsLog.uninstallForTest();
        DiagnosticsLog.clear(app);
    }

    @After
    public void tearDown() {
        DiagnosticsLog.uninstallForTest();
        DiagnosticsLog.clear(app);
    }

    @Test
    public void offByDefaultAndRecordsNothingWhileOff() {
        assertFalse(DiagnosticsLog.isOptedIn(store));
        assertFalse(DiagnosticsLog.installIfOptedIn(app, store));
        DiagnosticsLog.record("info", "hello");
        DiagnosticsLog.recordCrash(new RuntimeException("boom"));
        DiagnosticsLog.recordStall(7000);
        assertEquals(0, DiagnosticsLog.count(app));
    }

    @Test
    public void installTurnsOnAndRecordsCrashWithClassAndMessage() {
        DiagnosticsLog.setOptIn(app, store, true);
        assertTrue(DiagnosticsLog.isOptedIn(store));
        DiagnosticsLog.recordCrash(new IllegalStateException("sync broke"));
        boolean foundCrash = false;
        for (DiagnosticsLog.Entry e : DiagnosticsLog.entries(app)) {
            if ("crash".equals(e.kind)) {
                foundCrash = true;
                assertTrue(e.message, e.message.contains("IllegalStateException"));
                assertFalse(e.message, e.message.contains("sync broke")); // C-26: message not stored
            }
        }
        assertTrue("a recorded crash must be in the log", foundCrash);
    }

    @Test
    public void stallEntryStatesTheDurationAndTheHonestyLimit() {
        DiagnosticsLog.setOptIn(app, store, true);
        DiagnosticsLog.recordStall(7000);
        DiagnosticsLog.Entry stall = null;
        for (DiagnosticsLog.Entry e : DiagnosticsLog.entries(app)) {
            if ("stall".equals(e.kind)) stall = e;
        }
        assertNotNull(stall);
        assertTrue(stall.message, stall.message.contains("7s"));
        assertTrue("a stall entry must not claim to be a system ANR",
                stall.message.contains("only the system decides an ANR"));
    }

    @Test
    public void entriesAreNewestFirstAndCappedAtOneHundred() {
        DiagnosticsLog.setOptIn(app, store, true);
        for (int i = 0; i < 105; i++) DiagnosticsLog.record("info", "entry " + i);
        assertEquals(DiagnosticsLog.MAX_ENTRIES, DiagnosticsLog.count(app));
        assertEquals("entry 104", DiagnosticsLog.entries(app).get(0).message);
    }

    @Test
    public void clearEmptiesTheLog() {
        DiagnosticsLog.setOptIn(app, store, true);
        DiagnosticsLog.record("info", "something");
        assertTrue(DiagnosticsLog.count(app) > 0);
        DiagnosticsLog.clear(app);
        assertEquals(0, DiagnosticsLog.count(app));
    }

    @Test
    public void uninstallRestoresThePreviousHandler() {
        Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
        DiagnosticsLog.setOptIn(app, store, true);
        assertNotNull(Thread.getDefaultUncaughtExceptionHandler());
        DiagnosticsLog.uninstallForTest();
        assertSame(before, Thread.getDefaultUncaughtExceptionHandler());
    }
}
