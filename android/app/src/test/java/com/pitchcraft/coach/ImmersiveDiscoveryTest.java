package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Editorial Learn discovery: featured concepts, stored-evidence focus and authored challenges. JVM checks only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class ImmersiveDiscoveryTest {
    private static final String WEAK = "f-13";

    private static MainActivity learn() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static View tagged(View root, String tag) {
        for (View v : HubSmokeSupport.all(root)) if (tag.equals(v.getTag())) return v;
        return null;
    }

    @Test public void landingShowsFeaturedConceptsFocusAndAuthoredChallenge() throws Exception {
        new PitchCraftStore(ApplicationProvider.getApplicationContext()).put("quiz." + WEAK, "1/4");
        MainActivity a = learn();
        View discovery = tagged(a.body, "learn.discovery");
        assertNotNull("editorial discovery landing", discovery);

        // Sentence-case section label (premium chrome); the label itself is unchanged.
        assertTrue(HubSmokeSupport.hasText(discovery, "Featured concepts"));
        int featured = 0;
        for (View v : HubSmokeSupport.all(discovery)) if ("learn.featured".equals(v.getTag())) featured++;
        assertEquals("two asymmetric featured panels, not a 344-lesson list", 2, featured);
        assertTrue(HubSmokeSupport.hasText(discovery, a.curriculum.tracks().getJSONObject(0).optString("name")));

        View focus = tagged(discovery, "learn.focus");
        assertNotNull("focus comes from stored evidence", focus);
        assertTrue(HubSmokeSupport.hasText(focus, a.curriculum.lesson(WEAK).optString("title")));
        assertTrue(HubSmokeSupport.hasText(focus, "1 of 4"));
        assertNotEquals("a stored quiz result is not a weakness label", true,
                HubSmokeSupport.hasText(focus, "weakness"));

        View challenge = tagged(discovery, "learn.challenge");
        assertNotNull("challenge is an authored scenario", challenge);
        assertTrue(HubSmokeSupport.hasText(challenge,
                a.curriculum.lesson(WEAK).optJSONObject("situationScene").optString("cap")));
    }

    @Test public void longTrackLibraryIsCollapsedButStillReachableAndSearchable() {
        MainActivity a = learn();
        View library = tagged(a.body, "learn.library");
        assertNotNull("browse-all library stays in the hierarchy", library);
        assertEquals("the long list is not the landing view", View.GONE, library.getVisibility());
        assertNotNull("search remains available when the library is opened",
                HubSmokeSupport.editWithHint(a.body, "Search tracks and lessons"));
        View header = tagged(a.body, "learn.library-toggle");
        assertNotNull(header);
        header.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(View.VISIBLE, library.getVisibility());
    }

    @Test public void featuredConceptOpensTheImmersiveStage() {
        MainActivity a = learn();
        View discovery = tagged(a.body, "learn.discovery");
        boolean tapped = false;
        for (View v : HubSmokeSupport.all(discovery)) {
            if (v.isClickable() && HubSmokeSupport.desc(v).startsWith("Enter the concept")) {
                v.performClick();
                ShadowLooper.idleMainLooper();
                tapped = true;
                break;
            }
        }
        assertTrue("featured concept has one primary action", tapped);
        assertNotNull("full-screen five-phase stage opens", tagged(a.getWindow().getDecorView(), "immersive.phase-session"));
    }
}
