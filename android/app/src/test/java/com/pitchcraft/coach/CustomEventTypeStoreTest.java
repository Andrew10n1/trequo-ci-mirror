package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Custom event types: the four seeded defaults, user-added types, edit/remove, and
 * re-seeding after corruption. Not run here: no Android SDK in this environment.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CustomEventTypeStoreTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    @Test
    public void defaultsAreSeededOnFirstRead() {
        MapStore kv = new MapStore();
        List<CustomEventTypeStore.EventType> types = new CustomEventTypeStore(kv).all();
        assertEquals(4, types.size());
        assertEquals("pressing trigger", types.get(0).name);
        assertEquals("rest defence", types.get(1).name);
        assertEquals("second ball", types.get(2).name);
        assertEquals("overload", types.get(3).name);
        assertTrue(types.get(0).builtIn);
        assertEquals("P", types.get(0).symbol);
    }

    @Test
    public void addTakesTheFirstLetterAsSymbolAndCyclesThePalette() {
        MapStore kv = new MapStore();
        CustomEventTypeStore store = new CustomEventTypeStore(kv);
        CustomEventTypeStore.EventType added = store.add("cutback");
        assertNotNull(added);
        assertEquals("C", added.symbol);
        assertFalse(added.builtIn);
        assertEquals(CustomEventTypeStore.PALETTE[4], added.colour);
        assertEquals(5, store.all().size());
        assertEquals("cutback", store.byId(added.id).name);
    }

    @Test
    public void addRefusesAnEmptyName() {
        MapStore kv = new MapStore();
        CustomEventTypeStore store = new CustomEventTypeStore(kv);
        assertNull(store.add("   "));
        assertNull(store.add(null));
        assertEquals(4, store.all().size());
    }

    @Test
    public void updateRenamesAndRecolours() {
        MapStore kv = new MapStore();
        CustomEventTypeStore store = new CustomEventTypeStore(kv);
        CustomEventTypeStore.EventType added = store.add("cutback");
        assertTrue(store.update(added.id, "cut-back", 0xFF123456, "X"));
        CustomEventTypeStore.EventType back = store.byId(added.id);
        assertEquals("cut-back", back.name);
        assertEquals(0xFF123456, back.colour);
        assertEquals("X", back.symbol);
        assertFalse(store.update("no-such-id", "x", 0, "X"));
        assertFalse(store.update(added.id, "   ", 0, "X"));
    }

    @Test
    public void removeDeletesOnlyThatType() {
        MapStore kv = new MapStore();
        CustomEventTypeStore store = new CustomEventTypeStore(kv);
        CustomEventTypeStore.EventType added = store.add("cutback");
        store.remove(added.id);
        assertEquals(4, store.all().size());
        assertNull(store.byId(added.id));
    }

    @Test
    public void deletingEveryTypeOnPurposeStaysDeleted() {
        MapStore kv = new MapStore();
        CustomEventTypeStore store = new CustomEventTypeStore(kv);
        for (CustomEventTypeStore.EventType t : new java.util.ArrayList<>(store.all())) {
            store.remove(t.id);
        }
        assertEquals(0, store.all().size());
    }

    @Test
    public void restoreDefaultsBringsBackAMissingDefault() {
        MapStore kv = new MapStore();
        CustomEventTypeStore store = new CustomEventTypeStore(kv);
        CustomEventTypeStore.EventType pressing = store.all().get(0);
        store.remove(pressing.id);
        assertEquals(3, store.all().size());
        store.restoreDefaults();
        assertEquals(4, store.all().size());
        assertNotNull(store.byId("default-pressing-trigger"));
    }

    @Test
    public void corruptStoreIsLeftUntouchedAndReadsAsNoTypes() {
        // J11: a corrupt written value used to be re-seeded with the four defaults,
        // silently deleting every user-added type. Now the blob is left untouched:
        // reads return no types, and no write (add/update/remove/restore) overwrites it.
        MapStore kv = new MapStore();
        CustomEventTypeStore store = new CustomEventTypeStore(kv);
        CustomEventTypeStore.EventType added = store.add("cutback");
        assertNotNull(added);
        assertEquals(5, store.all().size());
        String corrupt = "{broken";
        kv.put(CustomEventTypeStore.KEY, corrupt);
        assertEquals(0, store.all().size()); // reads fail soft, as before — no re-seed
        assertEquals(corrupt, kv.map.get(CustomEventTypeStore.KEY));
        assertNull(store.add("overlap"));
        assertEquals(corrupt, kv.map.get(CustomEventTypeStore.KEY));
        assertFalse(store.update(added.id, "cut-back", 0, "X"));
        assertEquals(corrupt, kv.map.get(CustomEventTypeStore.KEY));
        store.remove(added.id);
        assertEquals(corrupt, kv.map.get(CustomEventTypeStore.KEY));
        store.restoreDefaults();
        assertEquals(corrupt, kv.map.get(CustomEventTypeStore.KEY));
        assertNull(store.byId(added.id));
    }

    @Test
    public void emptyWrittenListStaysEmptyAndIsNotReseeded() {
        // Deleting every type on purpose stays deleted (valid empty list, not corruption).
        MapStore kv = new MapStore();
        kv.put(CustomEventTypeStore.KEY, "{\"v\":1,\"types\":[]}");
        assertEquals(0, new CustomEventTypeStore(kv).all().size());
        assertEquals("{\"v\":1,\"types\":[]}", kv.map.get(CustomEventTypeStore.KEY));
    }
}
