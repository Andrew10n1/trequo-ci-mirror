package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Coach K setup diagnostics: missing/invalid endpoint and missing token are
 *  distinct states, decided before anything is sent. Pure Java. */
public class CoachApiSetupTest {

    @Test
    public void missingEndpointIsItsOwnState() {
        assertEquals(CoachApi.Setup.MISSING_ENDPOINT, CoachApi.setupState("", "", ""));
        assertEquals(CoachApi.Setup.MISSING_ENDPOINT, CoachApi.setupState(null, "x", ""));
        assertEquals(CoachApi.Setup.MISSING_ENDPOINT, CoachApi.setupState("  ", "", ""));
        assertFalse(CoachApi.isReady(CoachApi.Setup.MISSING_ENDPOINT));
    }

    @Test
    public void invalidEndpointIsRefused() {
        assertEquals(CoachApi.Setup.INVALID_ENDPOINT,
                CoachApi.setupState("http://example.com/api/tutor", "", ""));
        assertEquals(CoachApi.Setup.INVALID_ENDPOINT,
                CoachApi.setupState("not a url", "", ""));
        assertEquals(CoachApi.Setup.INVALID_ENDPOINT,
                CoachApi.setupState("https://", "", ""));
    }

    @Test
    public void tutorEndpointNeedsNoManualToken() {
        assertEquals(CoachApi.Setup.READY_INSTALL_TOKEN,
                CoachApi.setupState("https://trequo-coach.trequo.workers.dev/api/tutor", "", ""));
        assertTrue(CoachApi.isReady(CoachApi.Setup.READY_INSTALL_TOKEN));
    }

    @Test
    public void nonTutorEndpointWithoutTokenIsMissingToken() {
        assertEquals(CoachApi.Setup.MISSING_TOKEN,
                CoachApi.setupState("https://example.com/ask", "", ""));
        assertFalse(CoachApi.isReady(CoachApi.Setup.MISSING_TOKEN));
    }

    @Test
    public void savedTokenMakesAnyHttpsEndpointReady() {
        assertEquals(CoachApi.Setup.READY_WITH_TOKEN,
                CoachApi.setupState("https://example.com/ask", "saved", ""));
        assertEquals(CoachApi.Setup.READY_WITH_TOKEN,
                CoachApi.setupState("https://example.com/api/tutor", "", "install"));
    }
}
