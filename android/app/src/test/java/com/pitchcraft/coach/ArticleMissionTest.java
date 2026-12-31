package com.pitchcraft.coach;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/* Lane 7 (12 Dec 2026): mission store, rubric, stage fading, skip-without-penalty,
   evidence filing, and spaced resurface. Robolectric: org.json storage shapes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ArticleMissionTest {

    private static final long NOW = 1797076800000L;

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { map.put(key, value); }
    }

    private static FeedCuration.Item pressingItem() {
        return new FeedCuration.Item("Counter-pressing masterclass",
                "https://www.coachesvoice.com/cp/", "Coaches' Voice", "cv",
                "Feed summary only.", "", "", NOW,
                java.util.Collections.singletonList("pressing"), 50);
    }

    @Test public void stagesFadeWithEvidence() {
        assertEquals(ArticleMission.STAGE_GUIDED, ArticleMission.stageFor(0));
        assertEquals(ArticleMission.STAGE_TRY_OWN, ArticleMission.stageFor(1));
        assertEquals(ArticleMission.STAGE_TRY_OWN, ArticleMission.stageFor(2));
        assertEquals(ArticleMission.STAGE_FEEDBACK, ArticleMission.stageFor(3));
        assertEquals(ArticleMission.STAGE_FEEDBACK, ArticleMission.stageFor(20));
    }

    @Test public void fullMissionFilesEvidenceUnderCompetency() {
        MapStore store = new MapStore();
        assertTrue(ArticleMission.start(store, pressingItem(),
                "It will argue the curved run matters.", NOW));
        assertNotNull(ArticleMission.pending(store));
        assertFalse(ArticleMission.pending(store).optBoolean("awaitingExtraction", true));
        ArticleMission.markReturned(store, "https://www.coachesvoice.com/cp/?utm_source=x");
        assertTrue(ArticleMission.pending(store).optBoolean("awaitingExtraction", false));
        JSONObject filed = ArticleMission.complete(store,
                "The principle is to curve the first run because it forces play one way "
                        + "and creates the trap against the touchline when the winger is ready, "
                        + "but it breaks against a switch of play.",
                "In the match moment I studied the striker ran straight; next time "
                        + "I would watch the run shape before judging the press.",
                NOW + 3600000L);
        assertNotNull(filed);
        assertEquals("pressing", ArticleMission.str(filed, "competency"));
        assertTrue(ArticleMission.str(filed, "credit").contains("not article mastery"));
        assertEquals(6, filed.optInt("rubricTotal", 0));
        assertNull(ArticleMission.pending(store));
        assertEquals(1, ArticleMission.completedCount(store));
        assertEquals(1, ArticleMission.evidenceForCompetency(store, "pressing").size());
        assertTrue(ArticleMission.hasState(store, pressingItem().link, "read"));
        // Only link + feed summary + learner words are stored.
        assertEquals("Feed summary only.", ArticleMission.str(filed, "summary"));
    }

    @Test public void emptyExtractionFilesNothing() {
        MapStore store = new MapStore();
        ArticleMission.start(store, pressingItem(), "prediction", NOW);
        assertNull(ArticleMission.complete(store, "  ", "application", NOW));
        assertEquals(0, ArticleMission.completedCount(store));
        assertNotNull(ArticleMission.pending(store));
    }

    @Test public void skipIsPenaltyFree() {
        MapStore store = new MapStore();
        ArticleMission.start(store, pressingItem(), "prediction", NOW);
        ArticleMission.skip(store, pressingItem().link);
        assertNull(ArticleMission.pending(store));
        assertEquals(0, ArticleMission.completedCount(store));
        assertTrue(ArticleMission.hasState(store, pressingItem().link, "skipped"));
        assertFalse(ArticleMission.hasState(store, pressingItem().link, "read"));
    }

    @Test public void rubricScoresShapeNotUnderstanding() {
        ArticleMission.Rubric weak = ArticleMission.rubric("Pressing good.", "Use it.");
        assertTrue(weak.total() < 3);
        assertFalse(weak.noteKeys.isEmpty());
        ArticleMission.Rubric strong = ArticleMission.rubric(
                "The principle creates a trap because the first run forces play wide, "
                        + "and it works when the winger is set but breaks on a switch.",
                "In the match I studied, at minute 60 the press failed; next time "
                        + "I would check the winger before blaming the striker.");
        assertEquals(6, strong.total());
    }

    @Test public void coachKPromptCarriesOnlyLearnerWords() {
        MapStore store = new MapStore();
        ArticleMission.start(store, pressingItem(), "my prediction", NOW);
        String prompt = ArticleMission.coachKPrompt(
                "Challenge my article extraction. Article: \"%1$s\" (competency: %2$s). "
                        + "I have not given you the article text — judge only my reasoning.\n"
                        + "My prediction was: %3$s\nThe principle in my words: %4$s\n"
                        + "How I would apply it: %5$s", "pressing",
                ArticleMission.pending(store), "my extraction", "my application");
        assertTrue(prompt.contains("my extraction"));
        assertTrue(prompt.contains("(competency: pressing)"));
        assertTrue(prompt.contains("judge only my reasoning"));
        assertFalse(prompt.contains("Feed summary only."));
    }

    @Test public void resurfaceAtThreeThenSevenDays() {
        MapStore store = new MapStore();
        ArticleMission.start(store, pressingItem(), "p", NOW);
        ArticleMission.complete(store,
                "The principle forces play one way because the run is curved, when set.",
                "In a match moment I would watch the winger.", NOW);
        assertTrue(ArticleMission.dueResurfaces(store, NOW + 2 * ArticleMission.DAY_MS).isEmpty());
        List<JSONObject> due = ArticleMission.dueResurfaces(
                store, NOW + 3 * ArticleMission.DAY_MS);
        assertEquals(1, due.size());
        assertTrue(ArticleMission.answerResurface(store, pressingItem().link,
                "Curve the run, trap wide.", NOW + 3 * ArticleMission.DAY_MS));
        assertTrue(ArticleMission.dueResurfaces(store, NOW + 9 * ArticleMission.DAY_MS).isEmpty());
        assertEquals(1, ArticleMission.dueResurfaces(
                store, NOW + 10 * ArticleMission.DAY_MS).size());
        assertTrue(ArticleMission.answerResurface(store, pressingItem().link,
                "Still: curve and trap.", NOW + 10 * ArticleMission.DAY_MS));
        assertTrue(ArticleMission.dueResurfaces(store, NOW + 60 * ArticleMission.DAY_MS).isEmpty());
    }

    @Test public void savedReadingRoomToggles() {
        MapStore store = new MapStore();
        ArticleMission.setState(store, pressingItem().link, "saved", true);
        assertEquals(1, ArticleMission.savedLinks(store).size());
        ArticleMission.setState(store, pressingItem().link, "read", true);
        ArticleMission.setState(store, pressingItem().link, "saved", false);
        assertTrue(ArticleMission.savedLinks(store).isEmpty());
        assertTrue(ArticleMission.hasState(store, pressingItem().link, "read"));
    }

    @Test public void corruptStorageDegradesToEmpty() {
        MapStore store = new MapStore();
        store.put(ArticleMission.KEY_PENDING, "{broken");
        store.put(ArticleMission.KEY_EVIDENCE, "not json");
        store.put(ArticleMission.KEY_STATE, "[1,2");
        assertNull(ArticleMission.pending(store));
        assertEquals(0, ArticleMission.completedCount(store));
        assertTrue(ArticleMission.savedLinks(store).isEmpty());
    }
}
