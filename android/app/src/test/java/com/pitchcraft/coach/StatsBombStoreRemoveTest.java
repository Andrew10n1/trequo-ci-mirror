package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Remove paths of StatsBombStore that the existing save test does not reach. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombStoreRemoveTest {

    private static String secondMatch() {
        return StatsBombStoreTest.NORMALIZED.replaceFirst("\"id\":8658", "\"id\":9001");
    }

    @Test
    public void removingOneMatchKeepsTheOther() {
        StatsBombStoreTest.MapStore mapStore = new StatsBombStoreTest.MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(StatsBombStoreTest.NORMALIZED));
        assertNotNull(store.save(secondMatch()));
        assertEquals(2, store.count());

        store.remove(8658);

        assertEquals(1, store.count());
        assertNull(store.match(8658));
        assertNotNull(store.match(9001));
    }

    @Test
    public void removingAnUnknownIdChangesNothing() {
        StatsBombStoreTest.MapStore mapStore = new StatsBombStoreTest.MapStore();
        StatsBombStore store = new StatsBombStore(mapStore);
        assertNotNull(store.save(StatsBombStoreTest.NORMALIZED));

        store.remove(1234);

        assertEquals(1, store.count());
        assertNotNull(store.match(8658));
    }

    @Test
    public void removingFromAnEmptyStoreIsSafe() {
        StatsBombStore store = new StatsBombStore(new StatsBombStoreTest.MapStore());
        store.remove(8658);
        assertEquals(0, store.count());
    }

    @Test
    public void removalPersistsAcrossStoreInstances() {
        StatsBombStoreTest.MapStore mapStore = new StatsBombStoreTest.MapStore();
        new StatsBombStore(mapStore).save(StatsBombStoreTest.NORMALIZED);
        new StatsBombStore(mapStore).remove(8658);
        assertEquals(0, new StatsBombStore(mapStore).count());
    }
}
