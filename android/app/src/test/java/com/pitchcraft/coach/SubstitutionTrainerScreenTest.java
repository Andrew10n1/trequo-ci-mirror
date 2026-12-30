package com.pitchcraft.coach;

import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SubstitutionTrainerScreenTest {
    @Test
    public void learnerChoosesFromTheSampleBenchThenSeesTheRecordedChangeAndWindowXg() {
        MainActivity activity = HubSmokeSupport.boot();
        activity.showPage("substitution");

        assertTrue(HubSmokeSupport.hasText(activity.body, "bundled sample"));
        assertTrue(HubSmokeSupport.hasText(activity.body, "no live match feed"));
        boolean hasStatsBombLogo = false;
        for (android.view.View view : HubSmokeSupport.all(activity.body)) {
            if (view instanceof ImageView && "StatsBomb logo".contentEquals(view.getContentDescription())) hasStatsBombLogo = true;
        }
        assertTrue("show the StatsBomb attribution mark", hasStatsBombLogo);
        TextView nzonzi = null;
        for (android.view.View view : HubSmokeSupport.all(activity.body)) {
            if (view instanceof TextView && ((TextView) view).getText().toString().contains("Steven Nzonzi")) {
                nzonzi = (TextView) view;
                break;
            }
        }
        assertNotNull("Steven Nzonzi must be available from the recorded bench", nzonzi);
        nzonzi.performClick();

        EditText reason = HubSmokeSupport.editWithHint(activity.body, "What would this change solve?");
        assertNotNull(reason);
        reason.setText("Protect the booked midfielder and keep the middle fresh.");
        android.widget.Button reveal = HubSmokeSupport.button(activity.body, "Reveal the real change");
        assertNotNull(reveal);
        assertTrue(HubSmokeSupport.tap(reveal));

        assertTrue(HubSmokeSupport.hasText(activity.body, "FIFA’s match report lists Steven Nzonzi on for N'Golo Kanté at 55′"));
        assertTrue(HubSmokeSupport.hasText(activity.body, "France: 4 shots · 0.25 xG"));
        assertTrue(HubSmokeSupport.hasText(activity.body, "Croatia: 2 shots · 0.60 xG"));
        assertTrue(HubSmokeSupport.hasText(activity.body, "Window difference (France − Croatia): −0.34 xG"));
        assertTrue(HubSmokeSupport.hasText(activity.body, "does not show that the substitution caused the chances"));
    }
}
