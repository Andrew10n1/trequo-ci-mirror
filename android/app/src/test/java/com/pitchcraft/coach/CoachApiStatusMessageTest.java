package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class CoachApiStatusMessageTest {
    @Test public void knownStatusesGiveUsableMessagesWithoutProviderDetails() {
        for (int status : new int[]{413, 422, 429, 502, 503}) {
            String m = CoachApi.messageForStatus(status);
            assertFalse(m.isEmpty());
            assertFalse(m.contains("SAFETY") || m.contains("Gemini") || m.contains("PROHIBITED"));
        }
        assertTrue(CoachApi.messageForStatus(422).contains("can't answer"));
        assertTrue(CoachApi.messageForStatus(429).contains("Wait a minute"));
    }

    @Test public void unknownStatusKeepsTheHttpCode() {
        assertEquals("Coach K request failed (HTTP 418).", CoachApi.messageForStatus(418));
    }
}
