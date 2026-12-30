package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

/** Palette rules (Nov 26 2026, Instinct). Written, not yet run: testing is paused by the owner. */
public class AccentPaletteTest {
    private static final class MapStore implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    @Test public void everyAccentReadsOnTheDarkBackground() {
        for (AccentPalette p : AccentPalette.ALL) {
            assertTrue(p.name, AccentPalette.contrast(p.accent, TrequoTheme.BG) >= 4.5);
            assertTrue(p.name, AccentPalette.contrast(p.accent, TrequoTheme.SURFACE) >= 4.5);
            assertTrue(p.name, AccentPalette.contrast(p.onAccent, p.accent) >= 4.5);
        }
    }

    @Test public void idsAreUniqueAndUnknownFallsBackToDefault() {
        Map<String, Boolean> seen = new HashMap<>();
        for (AccentPalette p : AccentPalette.ALL) assertNull(seen.put(p.id, true));
        assertEquals(AccentPalette.DEFAULT_ID, AccentPalette.byId("nope").id);
        assertEquals(AccentPalette.DEFAULT_ID, AccentPalette.byId(null).id);
    }

    @Test public void accentPersistsAndResets() {
        MapStore s = new MapStore();
        TrequoTheme.setAccent(s, "violet");
        assertEquals("violet", s.get(TrequoTheme.ACCENT_KEY, ""));
        TrequoTheme.load(s);
        assertEquals(AccentPalette.byId("violet").accent, TrequoTheme.accent());
        TrequoTheme.resetAccent(s);
        assertEquals(AccentPalette.ALL[0].accent, TrequoTheme.accent());
    }

    @Test public void accentsNeverEqualSemanticOrTacticalTokensExceptDefaultGreen() {
        int[] fixed = {TrequoTheme.WARNING, TrequoTheme.ERROR, TrequoTheme.INFO, TrequoTheme.TEAM_OPPONENT,
                TrequoTheme.PASS, TrequoTheme.DEFENCE};
        for (AccentPalette p : AccentPalette.ALL) for (int f : fixed) assertNotEquals(p.name, f, p.accent);
    }
}
