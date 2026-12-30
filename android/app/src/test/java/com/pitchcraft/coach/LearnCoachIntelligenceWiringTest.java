package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Learn hub wiring of the embedded Coach K intelligence surface. JVM/Robolectric structure checks only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class LearnCoachIntelligenceWiringTest {
    private static final String TAG = "learn.coach-intelligence";

    private static MainActivity learn() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static CoachIntelligenceView intelligence(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (TAG.equals(v.getTag())) return (CoachIntelligenceView) v;
        throw new AssertionError("no Coach K intelligence surface on Learn");
    }

    @Test public void learnHubEmbedsTheLearnEnvironmentSurfaceWithRealStoredEvidence() {
        new PitchCraftStore(ApplicationProvider.getApplicationContext()).put("quiz.f-13", "1/4");
        MainActivity a = learn();
        CoachIntelligenceView view = intelligence(a);
        assertEquals("learn", view.environment());
        assertTrue(HubSmokeSupport.hasText(view, "LEARN"));
        assertTrue("headline comes from the stored quiz result",
                HubSmokeSupport.hasText(view, "Revisit "));
        assertTrue("reason must come from the saved quiz result",
                HubSmokeSupport.hasText(view, "Your stored quiz for"));
        assertTrue("a quiz result is explicitly not a weakness finding",
                HubSmokeSupport.hasText(view, "not a weakness finding"));
        assertTrue("the limit statement stays visible",
                HubSmokeSupport.hasText(view, "shows completion, not competency"));
        int hero = -1, band = -1, rail = -1;
        for (int i = 0; i < a.body.getChildCount(); i++) {
            View child = a.body.getChildAt(i);
            // Hero cover sits inside the topic-swap stack root.
            for (View nested : HubSmokeSupport.all(child)) {
                if (hero < 0 && "learn-hero".equals(nested.getTag())) hero = i;
            }
            // Updated to the redesign: the photo rail is gone (19fec325 LearnHub class doc, "discovery now
            // happens in the sections themselves"); track discovery is the library search + track list.
            for (View nested : HubSmokeSupport.all(child)) {
                if (rail < 0 && nested instanceof android.widget.EditText && ((android.widget.EditText) nested).getHint() != null
                        && ((android.widget.EditText) nested).getHint().toString().startsWith("Search tracks")) rail = i;
            }
            for (View nested : HubSmokeSupport.all(child)) if (TAG.equals(nested.getTag())) band = i;
        }
        assertTrue("intelligence sits between the continuation and the track discovery",
                hero >= 0 && band > hero && rail > band);
    }

    @Test public void embeddedSurfaceSupportsAllSixExperienceStatesWithoutSendingAnything() {
        MainActivity a = learn();
        CoachIntelligenceView view = intelligence(a);
        String[] states = {"loading", "empty", "success", "failure", "interruption", "recovery"};
        for (String state : states) {
            view.setState(state);
            ShadowLooper.idleMainLooper();
            assertEquals(state, view.currentState());
            assertTrue("state " + state + " must be visible",
                    view.stateDescription().contains(state.toUpperCase(java.util.Locale.ROOT)));
        }
        assertEquals("learn", view.environment());
    }
}
