package com.pitchcraft.coach.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class TagStoreTest {

    private static final MatchRef MATCH = new MatchRef(
            "caf-manual", "CAF Confederation Cup", "2025/26", "2026-12-09", "Zamalek", "Al Masry");

    private static final class MapStorage implements HubStorage {
        final Map<String, String> values = new HashMap<>();

        @Override
        public String get(String key, String fallback) {
            return values.getOrDefault(key, fallback);
        }

        @Override
        public void put(String key, String value) {
            values.put(key, value);
        }
    }

    @Test
    public void tagsRoundTripIncludingTrickyNotes() {
        MapStorage storage = new MapStorage();
        TagStore store = new TagStore(storage);
        List<Tag> tags = new ArrayList<>();
        tags.add(new Tag(MATCH.key(), 12.5, "press", 0.3, 0.7, "pipe | back\\slash\nnew line", Tag.Origin.USER));
        tags.add(new Tag(MATCH.key(), 120, "turnover", 0.5, 0.5, "", Tag.Origin.USER));

        store.save(MATCH, tags);
        List<Tag> loaded = store.load(MATCH);

        assertEquals(2, loaded.size());
        assertEquals("pipe | back\\slash\nnew line", loaded.get(0).note());
        assertEquals(12.5, loaded.get(0).seconds(), 0.0);
        assertEquals("turnover", loaded.get(1).kind());
    }

    @Test
    public void survivesANewStoreInstance() {
        MapStorage storage = new MapStorage();
        new TagStore(storage).save(MATCH, List.of(
                new Tag(MATCH.key(), 5, "shot", 0.9, 0.4, "", Tag.Origin.USER)));

        List<Tag> loaded = new TagStore(storage).load(MATCH);
        assertEquals(1, loaded.size());
        assertEquals("shot", loaded.get(0).kind());
    }

    @Test
    public void emptyMatchLoadsNothing() {
        assertTrue(new TagStore(new MapStorage()).load(MATCH).isEmpty());
    }

    @Test
    public void damagedLinesAreSkippedNotGuessed() {
        MapStorage storage = new MapStorage();
        storage.put(TagStore.PREFIX + MATCH.key(),
                "5.0|shot|0.9|0.4|USER|ok\n"
                + "garbage line\n"
                + "5.0|shot|2.0|0.4|USER|off pitch\n"
                + "7.0|pass|0.1|0.1|NOBODY|bad origin\n");

        List<Tag> loaded = new TagStore(storage).load(MATCH);
        assertEquals(1, loaded.size());
        assertEquals("ok", loaded.get(0).note());
    }

    @Test
    public void saveRefusesTagsFromAnotherMatch() {
        MatchRef other = new MatchRef("caf-manual", "CAF Confederation Cup", "2025/26", "2026-12-02",
                "Zamalek", "Other");
        List<Tag> wrong = List.of(new Tag(other.key(), 1, "press", 0.5, 0.5, "", Tag.Origin.USER));
        try {
            new TagStore(new MapStorage()).save(MATCH, wrong);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // correct: refused
        }
    }
}
