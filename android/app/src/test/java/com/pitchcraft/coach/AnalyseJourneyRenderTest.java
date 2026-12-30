package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;

import org.junit.Test;

import java.util.Locale;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * The Analyse front door renders the guided journey: strip, question
 * chips, an always-present next step and learn action, guided
 * empty-state actions, and the folded secondary ways in.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalyseJourneyRenderTest {

    @Test
    public void frontDoorShowsJourneyQuestionsAndNextStep() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysehome");
        ShadowLooper.idleMainLooper();

        View strip = a.body.findViewWithTag("analyse-journey-strip");
        assertNotNull("journey strip", strip);
        for (int i = 0; i < AnalyseJourney.STEP_RES.length; i++) {
            assertNotNull("step " + i,
                    a.body.findViewWithTag("analyse-journey-step-" + i));
        }
        for (AnalyseJourney.Question q : AnalyseJourney.QUESTIONS) {
            View chip = a.body.findViewWithTag("analyse-question-" + q.id);
            assertNotNull("question " + q.id, chip);
            assertTrue("chip clickable " + q.id, chip.isClickable());
            assertNotNull(chip.getContentDescription());
        }
        assertNotNull("next step card", a.body.findViewWithTag("analyse-next-step"));
        TextView nextAction = (TextView) a.body.findViewWithTag("analyse-next-action");
        assertNotNull(nextAction);
        assertTrue(nextAction.getText().length() > 0);
        assertNotNull("learn action", a.body.findViewWithTag("analyse-learn-action"));
        assertNotNull("guided actions", a.body.findViewWithTag("analyse-guided-actions"));

        // Secondary ways in fold away instead of stacking as a menu.
        View moreWays = a.body.findViewWithTag("analyse-more-ways");
        View moreToggle = a.body.findViewWithTag("analyse-more-ways-toggle");
        assertNotNull(moreWays);
        assertNotNull(moreToggle);
        assertEquals(View.GONE, moreWays.getVisibility());
        moreToggle.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(View.VISIBLE, moreWays.getVisibility());
    }

    // qualifiers="de": journey chrome now resolves through resources
    // (ah_*), which follow the app config locale like on device, not
    // Locale.setDefault alone.
    @Test
    @Config(sdk = 34, qualifiers = "de")
    public void germanFrontDoorRoutesJourneyCopyInGerman() {
        Locale previous = Locale.getDefault();
        Locale.setDefault(Locale.GERMAN);
        // German is a Settings choice now (English default): choose
        // it before boot. See AppLanguage.
        AppLanguage.set(org.robolectric.RuntimeEnvironment.getApplication(), AppLanguage.DE);
        try {
            MainActivity a = HubSmokeSupport.boot();
            a.showPage("analysehome");
            ShadowLooper.idleMainLooper();
            View strip = a.body.findViewWithTag("analyse-journey-strip");
            assertNotNull("journey strip", strip);
            String stripCd = String.valueOf(strip.getContentDescription());
            assertTrue(stripCd, stripCd.contains(AnalyseJourney.stepLabels(a).get(0)));
            for (AnalyseJourney.Question q : AnalyseJourney.QUESTIONS) {
                View chip = a.body.findViewWithTag("analyse-question-" + q.id);
                assertNotNull("question " + q.id, chip);
                String cd = String.valueOf(chip.getContentDescription());
                assertTrue(cd, cd.startsWith(q.label(a)));
                assertTrue(cd, cd.contains(q.lookFor(a)));
            }
            TextView nextTitle = (TextView) a.body.findViewWithTag("analyse-next-title");
            TextView nextAction = (TextView) a.body.findViewWithTag("analyse-next-action");
            assertNotNull(nextTitle);
            assertNotNull(nextAction);
            assertTrue(nextTitle.getText().length() > 0);
            assertTrue(nextAction.getText().length() > 0);
            String learnCd = String.valueOf(a.body
                    .findViewWithTag("analyse-learn-action").getContentDescription());
            String chosenId = new StoreKeyValue(a.store)
                    .get(AnalyseJourney.QUESTION_KEY, "");
            assertTrue(learnCd, learnCd.startsWith(
                    AnalyseJourney.learn(a, chosenId).actionLabel));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void pickingAQuestionPersistsAndAdvancesTheJourney() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysehome");
        ShadowLooper.idleMainLooper();
        View chip = a.body.findViewWithTag("analyse-question-space");
        assertNotNull(chip);
        chip.performClick();
        ShadowLooper.idleMainLooper();
        KeyValueStore kv = new StoreKeyValue(a.store);
        assertEquals("space", kv.get(AnalyseJourney.QUESTION_KEY, ""));
        // Re-rendered front door still carries the next step, now
        // pointing at picking/searching a match with the cue attached.
        assertNotNull(a.body.findViewWithTag("analyse-next-step"));
        TextView nextAction = (TextView) a.body.findViewWithTag("analyse-next-action");
        assertNotNull(nextAction);
        assertTrue(nextAction.getText().length() > 0);
    }
}
