package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Cinematic motion tier (25 Dec 2026 elevate lane, critique fixes 16-18). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MotionCinematicTest {

    @Test public void swapGrammarDurations() {
        // Critique fix 16: swap/expand 800-1100ms, chrome pixel-fixed.
        assertTrue(MotionTokens.PAGE_SETTLE_MS >= 800
                && MotionTokens.PAGE_SETTLE_MS <= 1100);
        assertTrue(MotionTokens.ACTIVITY_ENTER_MS >= 800
                && MotionTokens.ACTIVITY_ENTER_MS <= 1100);
        assertTrue(MotionTokens.ACTIVITY_EXIT_MS < MotionTokens.ACTIVITY_ENTER_MS);
        // Glass geometry: never scale/fade a page from nothing.
        assertTrue(MotionTokens.PAGE_FROM_ALPHA > 0.9f);
        assertTrue(MotionTokens.PAGE_FROM_SCALE > 0.98f
                && MotionTokens.PAGE_FROM_SCALE < 1f);
        assertTrue(MotionTokens.CARD_FROM_SCALE > 0.95f
                && MotionTokens.CARD_FROM_SCALE < 1f);
        // Card reveal never starts invisible (blank during stagger).
        assertTrue(MotionTokens.CARD_FROM_ALPHA > 0f
                && MotionTokens.CARD_FROM_ALPHA < MotionTokens.PAGE_FROM_ALPHA);
    }

    @Test public void curvesEndpointsAndCharacter() {
        assertEquals(0f, MotionTokens.easeEmphasized(0f), 0.0001f);
        assertEquals(1f, MotionTokens.easeEmphasized(1f), 0.0001f);
        // Fast attack, long tail: most travel early, last 5% slow.
        assertEquals(0.832f, MotionTokens.easeEmphasized(0.25f), 0.01f);
        assertTrue(MotionTokens.easeEmphasized(0.5f) > 0.94f);
        assertEquals(0f, MotionTokens.easeStandard(0f), 0.0001f);
        assertEquals(1f, MotionTokens.easeStandard(1f), 0.0001f);
        // Spring settle overshoots slightly, then lands exactly.
        assertTrue(MotionTokens.easeSpringSettle(0.75f) > 1f);
        assertTrue(MotionTokens.easeSpringSettle(0.75f) < 1.04f);
        assertEquals(1f, MotionTokens.easeSpringSettle(1f), 0.0001f);
        float prev = 0f;
        for (float t = 0f; t <= 1f; t += 0.05f) {
            float v = MotionTokens.easeEmphasized(t);
            assertTrue(v >= prev);
            prev = v;
        }
    }

    @Test public void staggerTargets() {
        // Critique fix 18: peek cards 60ms, data blocks 0.2-0.3s.
        assertEquals(0L, SessionMotion.editorialStaggerDelayMs(0));
        assertEquals(60L, SessionMotion.editorialStaggerDelayMs(1));
        assertEquals(SessionMotion.editorialStaggerDelayMs(6),
                SessionMotion.editorialStaggerDelayMs(20));
        assertTrue(SessionMotion.editorialStaggerDelayMs(6) <= 320L);
        assertTrue(MotionTokens.DATA_STAGGER_MS >= 200
                && MotionTokens.DATA_STAGGER_MS <= 300);
        // Ambient drift target (fix 17).
        assertEquals(6000, MotionTokens.AMBIENT_DRIFT_MS);
        assertEquals(1.04f, MotionTokens.AMBIENT_DRIFT_TO, 0.0001f);
    }

    private Activity activity(float animatorScale) {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        Settings.Global.putFloat(a.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, animatorScale);
        return a;
    }

    @Test public void zeroAnimatorScaleSettlesAtOnce() {
        Activity a = activity(0f);
        View body = new View(a);
        body.setAlpha(0.5f);
        SessionMotion.settlePage(body, 12);
        assertEquals(1f, body.getAlpha(), 0.0001f);
        assertEquals(1f, body.getScaleX(), 0.0001f);
        assertEquals(0f, body.getTranslationY(), 0.0001f);
        View card = new View(a);
        SessionMotion.settleCards(card, new View(a));
        assertEquals(1f, card.getAlpha(), 0.0001f);
        TextView figure = new TextView(a);
        SessionMotion.countFigure(figure, 42d, v -> String.valueOf(Math.round(v)));
        assertEquals("42", figure.getText().toString());
    }

    @Test public void settlePageStartsLegibleAndLandsAtRest() {
        Activity a = activity(1f);
        View body = new View(a);
        a.setContentView(body); // ViewPropertyAnimator defers until attach
        SessionMotion.settlePage(body, 12);
        // Starts legible (no whole-body fade from 0), under size.
        assertEquals(MotionTokens.PAGE_FROM_ALPHA, body.getAlpha(), 0.0001f);
        assertEquals(MotionTokens.PAGE_FROM_SCALE, body.getScaleX(), 0.0001f);
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(1f, body.getAlpha(), 0.001f);
        assertEquals(1f, body.getScaleX(), 0.001f);
        assertEquals(0f, body.getTranslationY(), 0.001f);
    }

    @Test public void settleCardsStartVisibleNotBlank() {
        Activity a = activity(1f);
        View card = new View(a);
        a.setContentView(card);
        SessionMotion.settleCards(new View(a), card);
        assertEquals(MotionTokens.CARD_FROM_ALPHA, card.getAlpha(), 0.0001f);
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(1f, card.getAlpha(), 0.001f);
    }

    @Test public void countFigureEndsOnExactTarget() {
        Activity a = activity(1f);
        TextView figure = new TextView(a);
        figure.setContentDescription("42");
        SessionMotion.countFigure(figure, 42d, v -> String.valueOf(Math.round(v)));
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals("42", figure.getText().toString());
        assertEquals("42", String.valueOf(figure.getContentDescription()));
    }
}
