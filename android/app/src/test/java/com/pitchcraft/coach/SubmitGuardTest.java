package com.pitchcraft.coach;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Route audit lane (b) slice 3: double-submit gate and late-callback route
 * guard. Pure logic — the screens wire these into cloud sync push/restore,
 * the trusted-source check and the Coach K ask; device/TalkBack behaviour
 * is not claimed here.
 */
public class SubmitGuardTest {

    @Test public void gateAdmitsOneRunAtATime() {
        SubmitGuard.Gate gate = new SubmitGuard.Gate();
        assertFalse(gate.busy());
        assertTrue(gate.tryAcquire());
        assertTrue(gate.busy());
        // The double-tap: refused while the first run is in flight.
        assertFalse(gate.tryAcquire());
        assertFalse(gate.tryAcquire());
        assertTrue(gate.busy());
    }

    @Test public void gateReadmitsAfterRelease() {
        SubmitGuard.Gate gate = new SubmitGuard.Gate();
        assertTrue(gate.tryAcquire());
        gate.release();
        assertFalse(gate.busy());
        assertTrue(gate.tryAcquire());
        gate.release();
        assertTrue(gate.tryAcquire());
    }

    @Test public void releasingAFreeGateIsHarmless() {
        SubmitGuard.Gate gate = new SubmitGuard.Gate();
        gate.release();
        assertFalse(gate.busy());
        assertTrue(gate.tryAcquire());
        gate.release();
        gate.release();
        assertFalse(gate.busy());
        assertTrue(gate.tryAcquire());
    }

    @Test public void gatesAreIndependentPerAction() {
        SubmitGuard.Gate sync = new SubmitGuard.Gate();
        SubmitGuard.Gate source = new SubmitGuard.Gate();
        assertTrue(sync.tryAcquire());
        // A running sync does not block an unrelated action's gate.
        assertTrue(source.tryAcquire());
        assertFalse(sync.tryAcquire());
        sync.release();
        assertTrue(sync.tryAcquire());
        assertFalse(source.tryAcquire());
    }

    @Test public void stillOnRouteOnlyWhenSameRouteAndAlive() {
        assertTrue(SubmitGuard.stillOnRoute("sync", "sync", false, false));
        // Coach moved on: the late callback must not hijack the new route.
        assertFalse(SubmitGuard.stillOnRoute("sync", "profile", false, false));
        assertFalse(SubmitGuard.stillOnRoute("sync", "home", false, false));
        // Activity going away: no repaint, navigation or dialog.
        assertFalse(SubmitGuard.stillOnRoute("sync", "sync", true, false));
        assertFalse(SubmitGuard.stillOnRoute("sync", "sync", false, true));
        assertFalse(SubmitGuard.stillOnRoute("sync", "sync", true, true));
    }

    @Test public void stillOnRouteNeverRepaintsForNullRoutes() {
        assertFalse(SubmitGuard.stillOnRoute(null, "sync", false, false));
        assertFalse(SubmitGuard.stillOnRoute("sync", null, false, false));
        assertFalse(SubmitGuard.stillOnRoute(null, null, false, false));
        assertFalse(SubmitGuard.stillOnRoute("", "sync", false, false));
    }
}
