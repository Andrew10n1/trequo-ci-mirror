package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Half-time facts are tied to the bundled StatsBomb sample and the cited FFF score record. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HalftimeTalkEngineTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> values = new HashMap<>();
        @Override public String get(String key, String fallback) {
            return values.containsKey(key) ? values.get(key) : fallback;
        }
        @Override public void put(String key, String value) { values.put(key, value); }
    }

    @Test
    public void bundledSampleUsesTheOfficialHalftimeScoreAndCompleteShotSplits() throws Exception {
        StatsBombStore store = new StatsBombStore(new MapStore());
        try (InputStream input = RuntimeEnvironment.getApplication().getAssets()
                .open(StatsBombStore.SAMPLE_ASSET)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            assertNotNull(store.save(new String(bytes.toByteArray(), StandardCharsets.UTF_8)));
        }

        StatsBombStore.Match match = store.match(StatsBombStore.SAMPLE_MATCH_ID);
        HalftimeTalkEngine.Result result = HalftimeTalkEngine.analyse(match);
        assertNotNull(result);
        assertEquals(2, result.halfTimeHomeGoals);
        assertEquals(1, result.halfTimeAwayGoals);
        assertEquals(1, result.firstHalfHomeShots);
        assertEquals(7, result.firstHalfAwayShots);
        assertEquals(7, result.secondHalfHomeShots);
        assertEquals(8, result.secondHalfAwayShots);
        assertEquals(0.7835, result.firstHalfHomeXg, 0.0001);
        assertEquals(0.683080683, result.firstHalfAwayXg, 0.0001);
        assertEquals(0.314463608, result.secondHalfHomeXg, 0.0001);
        assertEquals(0.7972070067, result.secondHalfAwayXg, 0.0001);
        assertEquals(2, result.secondHalfHomeGoals);
        assertEquals(1, result.secondHalfAwayGoals);
        assertEquals(78, result.eventsInStore);
        assertEquals(2978, result.totalEvents);
        assertTrue(result.sample);
        assertTrue(result.coverageLine().contains("Every shot is included"));
    }

    @Test
    public void trainerDoesNotAcceptAnUnrelatedFixture() {
        StatsBombStore.Match other = new StatsBombStore.Match();
        other.id = 1234;
        other.homeTeam = "France";
        other.awayTeam = "Croatia";
        assertFalse(HalftimeTalkEngine.supports(other));
        assertNull(HalftimeTalkEngine.analyse(other));
    }
}
