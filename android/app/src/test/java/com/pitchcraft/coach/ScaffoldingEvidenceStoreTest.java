package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Tests for {@link ScaffoldingEvidenceStore} (Lane S4, 12 Dec 2026): evidence
 * append, practice never fades scaffolding, portfolio, fail-closed corrupt
 * handling, JSON-null safety. org.json on Android semantics — Robolectric,
 * repo style ({@code @Config(sdk = 34)}).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScaffoldingEvidenceStoreTest {

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();

        @Override
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }

        @Override
        public void put(String key, String value) {
            map.put(key, value);
        }
    }

    @Test
    public void evidenceRoundTripsAndDrivesTheStage() {
        MapStore store = new MapStore();
        String type = ScaffoldingPolicy.TYPE_SUBSTITUTION;
        assertEquals(ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingEvidenceStore.stage(store, type, ""));
        for (int i = 0; i < 3; i++) {
            assertTrue(ScaffoldingEvidenceStore.record(store,
                    new ScaffoldingPolicy.Record(type, "", 8.0, 1000L + i, true)));
        }
        assertEquals(3, ScaffoldingEvidenceStore.records(store).size());
        assertEquals(ScaffoldingPolicy.Stage.FADING,
                ScaffoldingEvidenceStore.stage(store, type, ""));
        assertTrue(ScaffoldingEvidenceStore.competencyLine(store)
                .contains("3 scored first-attempt decisions"));
    }

    @Test
    public void practiceRetriesNeverBecomeEvidence() {
        MapStore store = new MapStore();
        assertFalse(ScaffoldingEvidenceStore.record(store, new ScaffoldingPolicy.Record(
                ScaffoldingPolicy.TYPE_SUBSTITUTION, "", 10.0, 1000L, false)));
        assertEquals(0, ScaffoldingEvidenceStore.records(store).size());
        assertTrue(ScaffoldingEvidenceStore.competencyLine(store)
                .contains("No evidence yet"));
    }

    @Test
    public void portfolioKeepsPracticeAndReadsNewestFirst() {
        MapStore store = new MapStore();
        assertTrue(ScaffoldingEvidenceStore.addPortfolio(store,
                new ScaffoldingEvidenceStore.PortfolioEntry(
                        ScaffoldingPolicy.TYPE_GAME_STATE, "", 75, "Chasing",
                        "Push for the goal", "because", 8.0,
                        DecisionDebrief.LUCK_GOOD_CRUEL, "conceded 1.", true, 1000L)));
        assertTrue(ScaffoldingEvidenceStore.addPortfolio(store,
                new ScaffoldingEvidenceStore.PortfolioEntry(
                        ScaffoldingPolicy.TYPE_GAME_STATE, "", 75, "Chasing",
                        "Switch play", "", 6.0,
                        DecisionDebrief.LUCK_FAIR, "no goals.", false, 2000L)));
        List<ScaffoldingEvidenceStore.PortfolioEntry> entries =
                ScaffoldingEvidenceStore.portfolio(store);
        assertEquals(2, entries.size());
        assertEquals("Switch play", entries.get(0).optionLabel);
        assertTrue(entries.get(0).line().contains("practice retry"));
        // Portfolio practice never inflates competency evidence.
        assertEquals(0, ScaffoldingEvidenceStore.records(store).size());
    }

    @Test
    public void corruptOrNewerDocumentIsNeverOverwritten() {
        MapStore store = new MapStore();
        store.put(ScaffoldingEvidenceStore.KEY, "{not json");
        assertFalse(ScaffoldingEvidenceStore.record(store, new ScaffoldingPolicy.Record(
                ScaffoldingPolicy.TYPE_SUBSTITUTION, "", 8.0, 1000L, true)));
        assertEquals("{not json", store.get(ScaffoldingEvidenceStore.KEY, ""));
        store.put(ScaffoldingEvidenceStore.KEY,
                "{\"schemaVersion\":99,\"evidence\":[],\"portfolio\":[]}");
        assertFalse(ScaffoldingEvidenceStore.addPortfolio(store,
                new ScaffoldingEvidenceStore.PortfolioEntry(
                        ScaffoldingPolicy.TYPE_CRISIS, "", 60, "Crisis", "Pull back",
                        "", 7.0, DecisionDebrief.LUCK_FAIR, "", true, 1000L)));
        assertTrue(store.get(ScaffoldingEvidenceStore.KEY, "").contains("99"));
    }

    @Test
    public void jsonNullFieldsReadAsEmptyNotTheLiteralNull() {
        MapStore store = new MapStore();
        store.put(ScaffoldingEvidenceStore.KEY,
                "{\"schemaVersion\":1,\"evidence\":[{\"type\":\"substitution\","
                        + "\"context\":null,\"rubric\":7.0,\"at\":5,\"first\":true}],"
                        + "\"portfolio\":[{\"type\":\"crisis\",\"context\":null,"
                        + "\"minute\":60,\"moment\":null,\"option\":\"Pull back\","
                        + "\"note\":null,\"rubric\":7.0,\"luck\":null,\"outcome\":null,"
                        + "\"first\":true,\"at\":5}]}");
        List<ScaffoldingPolicy.Record> records = ScaffoldingEvidenceStore.records(store);
        assertEquals(1, records.size());
        assertEquals("", records.get(0).context);
        List<ScaffoldingEvidenceStore.PortfolioEntry> entries =
                ScaffoldingEvidenceStore.portfolio(store);
        assertEquals("", entries.get(0).defendedNote);
        assertFalse(entries.get(0).line().contains("null"));
    }
}
