package com.pitchcraft.coach;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class GuidedFlowTest {

    private static void check(GuidedFlow.Step s) {
        assertNotNull(s);
        assertFalse(s.title.isEmpty());
        assertFalse(s.body.isEmpty());
        assertFalse(s.actionLabel.isEmpty());
        assertFalse(s.route.isEmpty());
    }

    @Test
    public void dJugendAlwaysHasNextStep() {
        check(GuidedFlow.dJugend(false, false, false, false, false));
        check(GuidedFlow.dJugend(true, true, false, false, false));
        check(GuidedFlow.dJugend(true, true, true, false, false));
        check(GuidedFlow.dJugend(true, true, true, true, false));
        check(GuidedFlow.dJugend(true, false, false, false, false));
        check(GuidedFlow.dJugend(true, false, false, false, true));
        // Running + all done must point at feedback, not back at the plan.
        org.junit.Assert.assertEquals("feedback",
                GuidedFlow.dJugend(true, true, true, true, false).route);
    }

    @Test
    public void resourcesAndFallbackNeverDeadEnd() {
        check(GuidedFlow.resources(ResourceHub.Category.values().length, false));
        check(GuidedFlow.resources(5, true));
        check(GuidedFlow.fallback("learn"));
        check(GuidedFlow.fallback("analysehome"));
        check(GuidedFlow.fallback("whatever"));
        org.junit.Assert.assertTrue(ResourceHubView.openable("https://example.org/"));
        org.junit.Assert.assertTrue(ResourceHubView.openable("http://clubelo.com/"));
        org.junit.Assert.assertFalse(ResourceHubView.openable("http://example.org/"));
        org.junit.Assert.assertFalse(ResourceHubView.openable("javascript:alert(1)"));
    }
}
