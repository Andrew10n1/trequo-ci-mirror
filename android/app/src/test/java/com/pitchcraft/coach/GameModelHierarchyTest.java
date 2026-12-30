package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

/** Written 2026-11-26 (Instinct). Not compiled or run. */
public class GameModelHierarchyTest {
    @Test
    public void everySubAreaHasAKnownTopLevelParent() {
        for (GameModelRules.Area a : GameModelRules.AREAS) {
            if (a.parent == null) continue;
            GameModelRules.Area p = GameModelRules.find(a.parent);
            assertNotNull(a.id, p);
            assertEquals(null, p.parent);
        }
    }

    @Test
    public void childrenAndTopLevelPartitionTheAreas() {
        int kids = 0;
        for (GameModelRules.Area a : GameModelRules.topLevel()) kids += GameModelRules.children(a.id).size();
        assertEquals(GameModelRules.AREAS.length, GameModelRules.topLevel().size() + kids);
        assertEquals(2, GameModelRules.children("attack").size());
    }

    @Test
    public void keysAreUnique() {
        Map<String, Boolean> seen = new HashMap<>();
        for (GameModelRules.Area a : GameModelRules.AREAS) assertFalse(a.key, seen.put(a.key, true) != null);
    }

    @Test
    public void treeTextJoinsSubAreaText() {
        Map<String, String> t = new HashMap<>();
        t.put("defence", "Compact block");
        t.put("pressing", "Press after loss");
        String joined = GameModelRules.treeText(t, "defence");
        assertTrue(joined.contains("Compact block"));
        assertTrue(joined.contains("Press after loss"));
    }

    @Test
    public void everyAreaHasAGroup() {
        for (GameModelRules.Area a : GameModelRules.topLevel()) assertFalse(a.id, GameModelRules.groupOf(a.id).isEmpty());
    }
}
