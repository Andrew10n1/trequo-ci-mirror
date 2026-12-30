package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/** Live matchday: clock state machine, tagging, undo, minutes, persistence. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LiveMatchdayTest {

    private static final long T0 = 1_700_000_000_000L;
    private static final long MIN = 60_000L;

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = values.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { values.put(key, value); }
    }

    private static LiveMatchday.Match kickedOff() {
        LiveMatchday.Match m = new LiveMatchday.Match();
        m.opponent = "Rival FC";
        assertTrue(m.kickOff(T0));
        return m;
    }

    @Test
    public void clockRunsPausesAndResumesWithoutDrift() {
        LiveMatchday.Match m = kickedOff();
        assertEquals("1'", m.minuteLabel(T0));
        assertEquals("23'", m.minuteLabel(T0 + 22 * MIN + 30_000L));
        assertTrue(m.pause(T0 + 30 * MIN));
        assertEquals("31'", m.minuteLabel(T0 + 55 * MIN));   // frozen while paused
        assertFalse(m.pause(T0 + 56 * MIN));                 // already paused
        assertTrue(m.resume(T0 + 60 * MIN));
        assertEquals("32'", m.minuteLabel(T0 + 61 * MIN));
        assertEquals("31:00", m.clockLabel(T0 + 61 * MIN));
    }

    @Test
    public void halfTimeFreezesAndSecondHalfOffsetsByHalfLength() {
        LiveMatchday.Match m = kickedOff();
        assertEquals("45+2'", m.minuteLabel(T0 + 46 * MIN));  // stoppage
        assertTrue(m.halfTime(T0 + 47 * MIN));
        assertEquals("45+3'", m.minuteLabel(T0 + 90 * MIN));  // frozen at HT
        assertNull(m.tag("goal", "us", "", "", T0 + 90 * MIN)); // not live at HT
        assertTrue(m.secondHalf(T0 + 100 * MIN));
        assertEquals("46'", m.minuteLabel(T0 + 100 * MIN));
        assertEquals("90+1'", m.minuteLabel(T0 + 145 * MIN));
        assertTrue(m.fullTime(T0 + 146 * MIN));
        assertFalse(m.resume(T0 + 147 * MIN));
        assertNull(m.tag("shot", "us", "", "", T0 + 147 * MIN));
    }

    @Test
    public void youthHalfLengthDrivesMinuteLabels() {
        LiveMatchday.Match m = new LiveMatchday.Match();
        m.halfLengthMin = 30;                                  // D-Jugend half
        assertTrue(m.kickOff(T0));
        assertEquals("30+1'", m.minuteLabel(T0 + 30 * MIN));
        assertTrue(m.halfTime(T0 + 31 * MIN));
        assertTrue(m.secondHalf(T0 + 40 * MIN));
        assertEquals("31'", m.minuteLabel(T0 + 40 * MIN));
        assertEquals("60+2'", m.minuteLabel(T0 + 71 * MIN));
    }

    @Test
    public void illegalPhaseMovesAreRefused() {
        LiveMatchday.Match m = new LiveMatchday.Match();
        assertFalse(m.pause(T0));
        assertFalse(m.halfTime(T0));
        assertFalse(m.secondHalf(T0));
        assertFalse(m.fullTime(T0));
        assertTrue(m.kickOff(T0));
        assertFalse(m.kickOff(T0 + MIN));
        assertFalse(m.secondHalf(T0 + MIN));
        assertFalse(m.fullTime(T0 + MIN));                     // no FT from H1
    }

    @Test
    public void taggingStampsMinuteTeamAndCounts() {
        LiveMatchday.Match m = kickedOff();
        LiveMatchday.Event goal = m.tag("goal", "us", "", "", T0 + 22 * MIN);
        assertNotNull(goal);
        assertEquals("23'", goal.minuteLabel);
        assertEquals(1, goal.half);
        assertEquals(22 * 60, goal.elapsedSec);
        m.tag("chance", "us", "", "", T0 + 30 * MIN);
        m.tag("shot", "them", "", "", T0 + 31 * MIN);
        m.tag("turnover", "us", "", "", T0 + 32 * MIN);
        m.tag("setpiece", "them", "", "", T0 + 33 * MIN);
        assertEquals(1, m.goals("us"));
        assertEquals(0, m.goals("them"));
        assertEquals(1, m.shots("us"));                        // goal counts as a shot
        assertEquals(1, m.shots("them"));
        assertEquals(2, m.chances().size());                   // chance + goal
        assertNull(m.tag("foul", "us", "", "", T0 + 34 * MIN));
        assertNull(m.tag("shot", "referee", "", "", T0 + 34 * MIN));
    }

    @Test
    public void undoRemovesOnlyTheLastEvent() {
        LiveMatchday.Match m = kickedOff();
        assertNull(m.undo());
        m.tag("goal", "them", "", "", T0 + 10 * MIN);
        m.tag("goal", "us", "", "", T0 + 12 * MIN);
        LiveMatchday.Event undone = m.undo();
        assertNotNull(undone);
        assertEquals("us", undone.team);
        assertEquals(0, m.goals("us"));
        assertEquals(1, m.goals("them"));
    }

    @Test
    public void minutesFromStartersAndSubsIncludingRollingSub() {
        LiveMatchday.Match m = kickedOff();
        m.starters.addAll(LiveMatchday.parseStarters("Player 7, Player 9, Player 7"));
        assertEquals(2, m.starters.size());                    // deduped
        m.tag("sub", "us", "Player 7", "Player 11", T0 + 60 * MIN);
        m.tag("sub", "us", "Player 11", "Player 7", T0 + 75 * MIN);  // rolling back on
        m.tag("sub", "them", "Ignored", "Ignored 2", T0 + 76 * MIN);
        Map<String, Integer> minutes = m.minutesPerPlayer(T0 + 90 * MIN);
        assertEquals(Integer.valueOf(75), minutes.get("Player 7"));   // 60 + 15
        assertEquals(Integer.valueOf(90), minutes.get("Player 9"));
        assertEquals(Integer.valueOf(15), minutes.get("Player 11"));
        assertFalse(minutes.containsKey("Ignored"));           // opponent aliases not stored
    }

    @Test
    public void runningClockSurvivesStoreRoundTrip() {
        MapStore kv = new MapStore();
        LiveMatchday store = new LiveMatchday(kv);
        LiveMatchday.Match m = kickedOff();
        m.selectedTeam = "them";
        m.tag("chance", "us", "", "", T0 + 5 * MIN);
        assertTrue(store.saveCurrent(m));
        // Process death: a fresh store over the same blob, clock still running.
        LiveMatchday.Match back = new LiveMatchday(kv).current();
        assertNotNull(back);
        assertTrue(back.running);
        assertEquals("them", back.selectedTeam);
        assertEquals(1, back.events.size());
        assertEquals("21'", back.minuteLabel(T0 + 20 * MIN));
    }

    @Test
    public void corruptBlobsAreNeverOverwritten() {
        MapStore kv = new MapStore();
        kv.put(LiveMatchday.KEY_CURRENT, "{not json");
        LiveMatchday store = new LiveMatchday(kv);
        assertNull(store.current());
        assertTrue(store.currentUnreadable());
        assertFalse(store.saveCurrent(kickedOff()));
        assertEquals("{not json", kv.get(LiveMatchday.KEY_CURRENT, ""));

        MapStore kv2 = new MapStore();
        kv2.put(LiveMatchday.KEY_HISTORY, "[{\"phase\":\"bogus\"}]");
        LiveMatchday store2 = new LiveMatchday(kv2);
        LiveMatchday.Match m = kickedOff();
        m.halfTime(T0 + 45 * MIN);
        m.secondHalf(T0 + 60 * MIN);
        m.fullTime(T0 + 105 * MIN);
        assertTrue(store2.saveCurrent(m));
        assertNull(store2.archive(m));                          // history unreadable
        assertNotNull(store2.current());                        // current not cleared
    }

    @Test
    public void archiveOnlyAtFullTimeThenClearsCurrent() {
        MapStore kv = new MapStore();
        LiveMatchday store = new LiveMatchday(kv);
        LiveMatchday.Match m = kickedOff();
        m.tag("goal", "us", "", "", T0 + 40 * MIN);
        assertTrue(store.saveCurrent(m));
        assertNull(store.archive(m));                           // still live
        m.halfTime(T0 + 47 * MIN);
        m.secondHalf(T0 + 60 * MIN);
        m.fullTime(T0 + 107 * MIN);
        assertTrue(store.saveCurrent(m));
        assertNotNull(store.archive(m));
        assertNull(store.current());
        assertEquals(1, store.history().size());
        assertEquals(1, store.history().get(0).goals("us"));
        assertEquals("Rival FC", store.history().get(0).opponent);
    }

    @Test
    public void nextStepGuidesEveryPhaseInBothLanguages() {
        LiveMatchday.Match m = new LiveMatchday.Match();
        assertTrue(m.nextStep(false).contains("kick-off"));
        assertTrue(m.nextStep(true).contains("Anpfiff"));
        m.kickOff(T0);
        m.tag("chance", "us", "", "", T0 + 22 * MIN);
        assertTrue(m.nextStep(false).contains("Undo"));
        m.halfTime(T0 + 45 * MIN);
        assertTrue(m.nextStep(false).contains("Half-time"));
        m.secondHalf(T0 + 60 * MIN);
        m.fullTime(T0 + 105 * MIN);
        assertTrue(m.nextStep(false).contains("review the chances (23')"));
        assertTrue(m.nextStep(true).contains("Chancen prüfen (23')"));
    }

    @Test
    public void clockCapAndParseStarters() {
        LiveMatchday.Match m = kickedOff();
        assertEquals(LiveMatchday.MAX_ELAPSED_MS, m.elapsedMs(T0 + 10_000 * MIN));
        assertEquals(3, LiveMatchday.parseStarters("A, B\nC; A").size());
        assertTrue(LiveMatchday.parseStarters(null).isEmpty());
    }
}
