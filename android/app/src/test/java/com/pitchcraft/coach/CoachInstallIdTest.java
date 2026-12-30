package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

/** Per-install identity: one stable UUID per store, generated once, never a blank or a new id per call. Pure Java, plain JUnit. */
public class CoachInstallIdTest {

    private static KeyValueStore memoryStore() {
        final Map<String, String> map = new HashMap<>();
        return new KeyValueStore() {
            @Override
            public String get(String key, String fallback) {
                String value = map.get(key);
                return value == null ? fallback : value;
            }

            @Override
            public void put(String key, String value) {
                map.put(key, value);
            }
        };
    }

    @Test
    public void generatesOnceThenReturnsTheSameId() {
        KeyValueStore store = memoryStore();
        String first = CoachInstallId.getOrCreate(store);
        assertTrue(CoachInstallId.isValid(first));
        assertEquals(first, CoachInstallId.getOrCreate(store));
        assertEquals(first, store.get(CoachInstallId.KEY, ""));
    }

    @Test
    public void aStoredIdIsKeptAndABlankOrMalformedOneIsReplaced() {
        KeyValueStore store = memoryStore();
        store.put(CoachInstallId.KEY, "123e4567-e89b-12d3-a456-426614174000");
        assertEquals("123e4567-e89b-12d3-a456-426614174000", CoachInstallId.getOrCreate(store));

        KeyValueStore broken = memoryStore();
        broken.put(CoachInstallId.KEY, "not-a-uuid");
        String fresh = CoachInstallId.getOrCreate(broken);
        assertTrue(CoachInstallId.isValid(fresh));
        assertNotEquals("not-a-uuid", fresh);

        KeyValueStore blank = memoryStore();
        blank.put(CoachInstallId.KEY, "   ");
        assertTrue(CoachInstallId.isValid(CoachInstallId.getOrCreate(blank)));
    }

    @Test
    public void validationAcceptsUuidShapeOnly() {
        assertTrue(CoachInstallId.isValid("123E4567-E89B-12D3-A456-426614174000"));
        assertFalse(CoachInstallId.isValid(null));
        assertFalse(CoachInstallId.isValid(""));
        assertFalse(CoachInstallId.isValid("123e4567e89b12d3a456426614174000"));
        assertFalse(CoachInstallId.isValid("123e4567-e89b-12d3-a456-42661417400"));
    }
}
