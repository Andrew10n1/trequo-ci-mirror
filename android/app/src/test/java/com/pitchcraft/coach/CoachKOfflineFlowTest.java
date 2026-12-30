package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * Coach K offline path, end to end at the network boundary: a real HTTPS request to a loopback
 * port with nothing listening, so the connection is refused without any mock. The failure must
 * classify as OFFLINE and carry the one clear sentence the user sees.
 */
@RunWith(RobolectricTestRunner.class)
public class CoachKOfflineFlowTest {

    @Test
    public void refusedConnectionClassifiesAsOffline() {
        try {
            CoachApi.ask("https://127.0.0.1:9/api/tutor", "test-token", "coach", "context", "question");
            fail("expected the request to fail");
        } catch (Exception e) {
            CoachKAvailability.State state = CoachKAvailability.classify(e);
            assertEquals(e.getClass() + ": " + e.getMessage(), CoachKAvailability.State.OFFLINE, state);
            assertEquals("Coach K can't be reached", CoachKAvailability.title(state));
        }
    }

    @Test
    public void missingEndpointIsNotConfiguredNotOffline() {
        try {
            CoachApi.ask("", "test-token", "coach", "context", "question");
            fail("expected a configuration failure");
        } catch (Exception e) {
            CoachKAvailability.State state = CoachKAvailability.classify(e);
            assertEquals(CoachKAvailability.State.NOT_CONFIGURED, state);
            assertTrue(e.getClass() + ": " + e.getMessage(), !CoachKAvailability.title(state).equals("Coach K can't be reached"));
        }
    }
}
