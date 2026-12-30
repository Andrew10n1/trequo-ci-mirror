package com.pitchcraft.coach;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The bundled StatsBomb sample must parse into real events with locations, so the pitch overlays have
 * something true to draw. Reads the shipped file, not a copy.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombSampleParseTest {

    private static final String SAMPLE = "src/main/assets/statsbomb/sample-france-croatia-2018-final.json";

    @Test
    public void bundledSampleParsesToEventsWithLocations() throws Exception {
        String raw = new String(Files.readAllBytes(Paths.get(SAMPLE)), StandardCharsets.UTF_8);
        StatsBombStore.Match match = StatsBombStore.parseMatch(raw);

        assertTrue("sample must parse as one match", match != null);
        assertFalse("sample match must have events", match.events.isEmpty());

        boolean anyLocated = false;
        for (StatsBombStore.Event e : match.events) {
            if (e.x != null && e.y != null) {
                anyLocated = true;
                break;
            }
        }
        assertTrue("at least one event must have a pitch location", anyLocated);
    }
}
