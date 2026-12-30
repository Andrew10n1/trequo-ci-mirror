package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Coach K 90-day install-token expiry: a 401 from the proxy must trigger a
 * drop-and-re-mint, for both the streamed and the non-streamed call. The
 * classification of the failure message is pinned here without a network.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachBridgeRemintTest {
    @Test
    public void a401FromTheProxyTriggersARemint() {
        assertTrue(CoachBridge.isInstallTokenRejected("Coach K rejected the access token (HTTP 401). Check the token in Profile > Coach K."));
        assertTrue(CoachBridge.isInstallTokenRejected("Coach K request failed (HTTP 401)."));
    }

    @Test
    public void otherFailuresDoNotTriggerARemint() {
        assertFalse(CoachBridge.isInstallTokenRejected("Coach K request failed (HTTP 503)."));
        assertFalse(CoachBridge.isInstallTokenRejected("Could not mint a Coach K install token (HTTP 503)."));
        assertFalse(CoachBridge.isInstallTokenRejected("Coach K returned a malformed response."));
        assertFalse(CoachBridge.isInstallTokenRejected((String) null));
    }
}
