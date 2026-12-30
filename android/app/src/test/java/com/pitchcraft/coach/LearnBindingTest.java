package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Written, not run (testing paused 2026-11-26). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnBindingTest {
    @Test
    public void identityIgnoresWhitespaceOnlyChangesAndRejectsEmpty() {
        assertEquals(LearnHubText.assessIdentity("Press  high\n now"), LearnHubText.assessIdentity("  Press high now "));
        assertFalse(LearnHubText.assessIdentity("Press high").equals(LearnHubText.assessIdentity("Press low")));
        assertEquals("", LearnHubText.assessIdentity("   "));
        assertTrue(LearnHubText.assessIdentity("x").startsWith(LearnHubText.ASSESS_VERSION + ":"));
    }

    @Test
    public void bindingStates() {
        String bind = LearnHubText.assessIdentity("my answer");
        assertEquals("none", LearnHubText.bindingState(-1, "", "my answer"));
        assertEquals("legacy", LearnHubText.bindingState(8, "", "my answer"));
        assertEquals("current", LearnHubText.bindingState(8, bind, "my  answer "));
        assertEquals("stale", LearnHubText.bindingState(8, bind, "changed answer"));
        assertEquals("stale", LearnHubText.bindingState(8, bind, ""));
    }

    @Test
    public void provenanceNeverOverstates() throws Exception {
        assertTrue(LearnHubText.visualProvenance(new JSONObject().put("basis", "registry").put("claimId", "c9"))
                .contains("not independently verified"));
        assertTrue(LearnHubText.visualProvenance(new JSONObject().put("basis", "book").put("source", "S").put("locator", "p. 9"))
                .startsWith("Source: S · p. 9"));
        assertTrue(LearnHubText.visualProvenance(new JSONObject().put("basis", "authored")).contains("not source-backed"));
        assertTrue(LearnHubText.visualProvenance(new JSONObject().put("source", "S")).contains("not presented as sourced"));
    }
}
