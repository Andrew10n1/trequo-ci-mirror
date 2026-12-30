package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Catalog coverage (570, tier counts) and wiring guards: activation
 * enabled by owner decision (2026-12-21), locked state from the
 * existing LessonGate rule only.
 *
 * Robolectric runner required: the gate rule reads org.json, and the
 * plain-JUnit android.jar stub throws RuntimeException ("Stub!") on any
 * JSONObject use (same convention as LessonGateTest).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonReaderWiringTest {

    @Test
    public void catalogCoversAll570WithLedgerTierCounts() {
        assertEquals(570, LessonVisualCatalog.size());
        Map<LessonVisual.Tier, Integer> counts = LessonVisualCatalog.tierCounts();
        assertEquals(Integer.valueOf(525), counts.get(LessonVisual.Tier.T1)); // +12 remaining-12 conversions retiered to T1 (2026-12-27)
        assertEquals(Integer.valueOf(33), counts.get(LessonVisual.Tier.T2));
        assertEquals(Integer.valueOf(12), counts.get(LessonVisual.Tier.T3));
        assertNull(counts.get(LessonVisual.Tier.T4)); // T4 exhausted by 0259 retiering
        for (LessonVisual visual : LessonVisualCatalog.all()) {
            assertNotNull(LessonVisualCatalog.byId(visual.lessonId));
            // Tier/mechanic dispatch must not throw for any of the 570.
            assertNotNull(LessonVisualRenderer.surfaceFor(visual));
        }
        assertNull(LessonVisualCatalog.byId("no-such-lesson"));
        assertNull(LessonVisualCatalog.byId(null));
    }

    @Test
    public void wiringIsEnabledByOwnerDecision() {
        // Owner, 2026-12-21: reader visuals on; no separate
        // reduced-motion mode needed / not a blocker.
        assertTrue(LessonReaderWiring.ENABLED);
        LessonReaderWiring.Host host = new LessonReaderWiring.Host();
        assertFalse(host.onBack());
        assertNull(host.view());
    }

    @Test
    public void commitPolicyDefaultsNeutralNoQuizDuplication() {
        // Safe enablement default: flipping ENABLED must not show or
        // pre-answer quiz Q1. QUIZ_FIRST is an explicit owner opt-in.
        assertEquals(LessonSceneAdapter.CommitPolicy.NEUTRAL,
                LessonReaderWiring.COMMIT_POLICY);
    }

    @Test
    public void reducedMotionIsUnionOfBothPolicies() {
        // No separate reduced-motion mode (owner, 2026-12-21); the
        // already-built stepped equivalent still honours Android's own
        // animator-scale-0 setting.
        assertFalse(LessonReaderWiring.reducedMotion(true, false));
        assertTrue(LessonReaderWiring.reducedMotion(false, false));
        assertTrue(LessonReaderWiring.reducedMotion(true, true));
        assertTrue(LessonReaderWiring.reducedMotion(false, true));
        assertFalse(LessonReaderWiring.reducedMotion(null));
    }

    @Test
    public void catalogIdsAreUniqueAcross570() {
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (LessonVisual visual : LessonVisualCatalog.all()) {
            assertTrue("duplicate catalog id " + visual.lessonId,
                    ids.add(visual.lessonId));
        }
        assertEquals(570, ids.size());
    }

    @Test
    public void lockedFollowsExistingGateRuleOnly() throws Exception {
        JSONObject track = new JSONObject("{\"lessons\":["
                + "{\"id\":\"a\"},"
                + "{\"id\":\"b\",\"prerequisites\":[\"a\"]},"
                + "{\"id\":\"c\"}]}");
        // a not proficient -> b locked by prerequisite, c locked sequentially
        // only when it has no prerequisites key and prev (b) is not proficient.
        assertFalse(LessonReaderWiring.isLocked(track, "a", id -> 0));
        assertTrue(LessonReaderWiring.isLocked(track, "b", id -> 0));
        assertFalse(LessonReaderWiring.isLocked(track, "b", id -> 2));
        assertTrue(LessonReaderWiring.isLocked(track, "c", id -> 0));
        // Unknown / unlisted lesson: no invented gate.
        assertFalse(LessonReaderWiring.isLocked(track, "zzz", id -> 0));
        assertFalse(LessonReaderWiring.isLocked(null, "a", id -> 0));
    }
}
