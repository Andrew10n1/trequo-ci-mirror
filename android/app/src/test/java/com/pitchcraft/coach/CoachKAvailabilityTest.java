package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Coach K availability states: every failure kind the app can see maps to
 *  a distinct state with a plain-words title and message. Pure Java, plain JUnit. */
public class CoachKAvailabilityTest {

    @Test
    public void connectivityFailuresAreOffline() {
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classify(new java.net.UnknownHostException("trequo-coach.vercel.app")));
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classify(new java.net.ConnectException("Connection refused")));
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classify(new java.net.SocketTimeoutException("Read timed out")));
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classify(new java.io.IOException("Network is unreachable")));
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classifyMessage("Unable to resolve host \"trequo-coach.vercel.app\""));
        assertEquals(CoachKAvailability.State.OFFLINE,
                CoachKAvailability.classifyMessage("failed to connect to /1.2.3.4 (port 443)"));
    }

    @Test
    public void proxyFailuresMapToTheirOwnStates() {
        assertEquals(CoachKAvailability.State.NOT_CONFIGURED,
                CoachKAvailability.classifyMessage("Set your HTTPS Coach K endpoint in Profile first."));
        assertEquals(CoachKAvailability.State.AUTH,
                CoachKAvailability.classifyMessage("Coach K rejected the access token (HTTP 401). Check the token in Profile > Coach K."));
        assertEquals(CoachKAvailability.State.RATE_LIMITED,
                CoachKAvailability.classifyMessage("Too many Coach K requests. Wait a minute and try again."));
        assertEquals(CoachKAvailability.State.TOO_LONG,
                CoachKAvailability.classifyMessage("That message is too long for Coach K. Shorten it and try again."));
        assertEquals(CoachKAvailability.State.BLOCKED,
                CoachKAvailability.classifyMessage("Coach K can't answer that request. Rephrase it and try again."));
        assertEquals(CoachKAvailability.State.UNAVAILABLE,
                CoachKAvailability.classifyMessage("Coach K is temporarily unavailable. Try again in a moment."));
        assertEquals(CoachKAvailability.State.UNAVAILABLE,
                CoachKAvailability.classifyMessage("Coach K returned a malformed response."));
        assertEquals(CoachKAvailability.State.UNAVAILABLE,
                CoachKAvailability.classifyMessage("Coach K request failed (HTTP 200)."));
    }

    @Test
    public void offlineCopyDoesNotClaimNothingWasSent() {
        // OFFLINE also covers read timeouts and mid-response IO failures,
        // where the request may already have reached the service.
        String message = CoachKAvailability.message(CoachKAvailability.State.OFFLINE);
        assertFalse(message, message.contains("Nothing was sent"));
        assertTrue(message, message.contains("may not have reached"));
        assertTrue(message, message.contains("try sending again"));
    }

    @Test
    public void unknownFailuresDegradeToUnavailableNeverToSilence() {
        assertEquals(CoachKAvailability.State.UNAVAILABLE, CoachKAvailability.classify(null));
        assertEquals(CoachKAvailability.State.UNAVAILABLE, CoachKAvailability.classifyMessage(null));
        assertEquals(CoachKAvailability.State.UNAVAILABLE, CoachKAvailability.classifyMessage("something unexpected happened"));
        assertEquals(CoachKAvailability.State.UNAVAILABLE,
                CoachKAvailability.classify(new IllegalStateException("something unexpected happened")));
    }

    @Test
    public void germanCopyCoversEveryStateAndKeepsOfflineHonesty() {
        for (CoachKAvailability.State state : CoachKAvailability.State.values()) {
            assertFalse(state.name(), CoachKAvailability.title(state, true).isEmpty());
            assertFalse(state.name(), CoachKAvailability.message(state, true).isEmpty());
            // No raw status code leaks into plain-words copy.
            assertFalse(state.name(), CoachKAvailability.message(state, true).matches(".*\\b\\d{3}\\b.*"));
            // German copy must not silently fall back to the English text.
            assertNotEquals(state.name(), CoachKAvailability.title(state),
                    CoachKAvailability.title(state, true));
            assertNotEquals(state.name(), CoachKAvailability.message(state),
                    CoachKAvailability.message(state, true));
        }
        String offline = CoachKAvailability.message(CoachKAvailability.State.OFFLINE, true);
        // Honesty behaviour: hedged reachability, a retry instruction, and
        // never an absolute nothing-was-sent claim (wording may evolve).
        assertTrue(offline, offline.matches("(?s).*(möglicherweise|vielleicht).*"));
        assertTrue(offline, offline.matches("(?s).*(erneut|noch einmal).*"));
        assertFalse(offline, offline.matches("(?s).*(Nichts wurde|gar nichts).*"));
    }

    @Test
    public void everyStateHasAPlainWordsTitleAndMessage() {
        for (CoachKAvailability.State state : CoachKAvailability.State.values()) {
            assertFalse(state.name(), CoachKAvailability.title(state).isEmpty());
            assertFalse(state.name(), CoachKAvailability.message(state).isEmpty());
            assertFalse(state.name(), CoachKAvailability.message(state).contains("HTTP"));
        }
    }
}
