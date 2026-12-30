package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** P0-7 item 3: predict a result before a transfer test or match, then read the
    prediction against the result, and hand an overconfident learner an easier
    task. Robolectric runner for the real org.json used by the stored list. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CalibrationTest {

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> values = new HashMap<>();
        public String get(String key, String fallback) {
            return values.containsKey(key) ? values.get(key) : fallback;
        }
        public void put(String key, String value) {
            values.put(key, value);
        }
    }

    @Test
    public void aPredictionIsSettledByTheResultAndTheGapIsReported() {
        Calibration.Store store = new Calibration.Store(new MapStore());
        Calibration.Entry pending = store.predict(Calibration.KIND_MATCH, "", 75, "2026-12-06");
        assertFalse(pending.settled());
        assertSame(pending, store.pending(Calibration.KIND_MATCH));

        Calibration.Entry settled = store.settle(Calibration.KIND_MATCH, "", 50);
        assertNotNull(settled);
        assertTrue(settled.settled());
        assertEquals(25, settled.gap());
        assertEquals("overestimated", settled.verdict());
        assertEquals("Predicted 75%, reached 50%: +25 points, overestimated.",
                Calibration.report(settled));
        assertNull("a settled prediction is no longer pending", store.pending(Calibration.KIND_MATCH));
        assertNull("nothing left to settle", store.settle(Calibration.KIND_MATCH, "", 100));
    }

    @Test
    public void aTransferPredictionOnlySettlesItsOwnScenario() {
        Calibration.Store store = new Calibration.Store(new MapStore());
        store.predict(Calibration.KIND_TRANSFER, "sc-a", 50, "2026-12-06");
        assertNull("another scenario's attempt does not resolve it",
                store.settle(Calibration.KIND_TRANSFER, "sc-b", 100));
        assertNotNull(store.settle(Calibration.KIND_TRANSFER, "sc-a", 100));
        assertEquals(-50, store.summary(Calibration.KIND_TRANSFER).lastGap);
    }

    @Test
    public void matchesAndTransfersDoNotSettleEachOther() {
        Calibration.Store store = new Calibration.Store(new MapStore());
        store.predict(Calibration.KIND_TRANSFER, "sc-a", 50, "2026-12-06");
        assertNull(store.settle(Calibration.KIND_MATCH, "", 100));
        assertNotNull(store.pending(Calibration.KIND_TRANSFER));
    }

    @Test
    public void twoOvershootsLowerTheNextMatchButOneDoesNot() {
        Calibration.Store store = new Calibration.Store(new MapStore());
        store.predict(Calibration.KIND_MATCH, "", 75, "2026-12-04");
        store.settle(Calibration.KIND_MATCH, "", 50);
        assertFalse("one miss is not a pattern", store.overconfidentRecently());
        assertEquals(2, store.easierDifficulty(2));

        store.predict(Calibration.KIND_MATCH, "", 100, "2026-12-05");
        store.settle(Calibration.KIND_MATCH, "", 50);
        assertTrue(store.overconfidentRecently());
        assertEquals("one difficulty step down", 1, store.easierDifficulty(2));
        assertEquals("never below the easiest", 0, store.easierDifficulty(0));
        assertTrue(store.summary(Calibration.KIND_MATCH).line().contains("too high"));
    }

    @Test
    public void anAccurateReadEndsTheOverconfidenceRun() {
        Calibration.Store store = new Calibration.Store(new MapStore());
        store.predict(Calibration.KIND_MATCH, "", 75, "2026-12-03");
        store.settle(Calibration.KIND_MATCH, "", 50);
        store.predict(Calibration.KIND_MATCH, "", 75, "2026-12-04");
        store.settle(Calibration.KIND_MATCH, "", 75);
        assertFalse(store.overconfidentRecently());
        assertEquals(2, store.easierDifficulty(2));
    }

    @Test
    public void underconfidentReadsAreNamedToo() {
        Calibration.Store store = new Calibration.Store(new MapStore());
        Calibration.Entry e = store.predict(Calibration.KIND_TRANSFER, "sc-a", 25, "2026-12-06");
        store.settle(Calibration.KIND_TRANSFER, "sc-a", 75);
        assertEquals("underestimated", e.verdict());
        assertEquals(-50, e.gap());
        assertFalse("underestimating is not overconfidence", store.overconfidentRecently());
    }

    @Test
    public void predictionsSurviveAReloadAndTheListStaysCapped() {
        MapStore map = new MapStore();
        Calibration.Store first = new Calibration.Store(map);
        first.predict(Calibration.KIND_MATCH, "", 50, "2026-12-06");
        first.settle(Calibration.KIND_MATCH, "", 50);
        Calibration.Store second = new Calibration.Store(map);
        assertEquals(1, second.summary(Calibration.KIND_MATCH).count);

        for (int i = 0; i < Calibration.TAIL + 10; i++) {
            second.predict(Calibration.KIND_TRANSFER, "sc-" + i, 50, "2026-12-06");
            second.settle(Calibration.KIND_TRANSFER, "sc-" + i, 50);
        }
        Calibration.Store third = new Calibration.Store(map);
        assertEquals("the stored list is capped; the oldest entries drop first",
                Calibration.TAIL, third.settled().size());
        assertEquals("the match from before the cap is gone, not mis-counted",
                0, third.summary(Calibration.KIND_MATCH).count);
    }

    @Test
    public void aDamagedStoreReadsAsNoHistory() {
        MapStore map = new MapStore();
        map.put(Calibration.KEY, "{not json");
        Calibration.Store store = new Calibration.Store(map);
        assertEquals(0, store.summary("").count);
        assertEquals("an unreadable list never invents a difficulty change",
                2, store.easierDifficulty(2));
    }

    @Test
    public void percentIsRoundedAndClampedAndStoredOnTheScale() {
        assertEquals(50, Calibration.percent(2, 4));
        assertEquals(75, Calibration.percent(3, 4));
        assertEquals(0, Calibration.percent(0, 0));
        assertEquals(100, Calibration.percent(9, 4));
        assertEquals(75, Calibration.nearestStep(74));
        assertEquals(100, Calibration.nearestStep(99));
        assertEquals(0, Calibration.nearestStep(-20));
    }
}
