package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Tactics slot (16 Dec 2026): the one plan link to the game model, game lab or Tactical Board. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DailySessionTacticsTest {

    private static DailySessionTest.SimStore store() { return new DailySessionTest.SimStore(); }

    /** Writes three principle lines into the first area, enough to count as a written model. */
    private static void writeModel(DailySessionTest.SimStore s) {
        s.put(GameModelRules.AREAS[0].key, "one\ntwo\nthree");
    }

    @Test public void thinModelOffersTheModelPage() {
        String[] slot = DailySessionPlanner.tacticsSlot(store());
        assertEquals("model", slot[0]);
    }

    @Test public void writtenModelNeverTestedOffersTheGameLab() {
        DailySessionTest.SimStore s = store();
        writeModel(s);
        assertEquals("gamelab", DailySessionPlanner.tacticsSlot(s)[0]);
    }

    @Test public void loggedMatchesWithoutBoardOffersTheBoard() {
        DailySessionTest.SimStore s = store();
        writeModel(s);
        s.put("gamelab.model", "{\"x\":1}");
        s.put("match.events", "[{\"type\":\"Goal\"}]");
        assertEquals("boardpro", DailySessionPlanner.tacticsSlot(s)[0]);
    }

    @Test public void nothingToDoGivesNoSlot() {
        DailySessionTest.SimStore s = store();
        writeModel(s);
        s.put("gamelab.model", "{\"x\":1}");
        s.put("model.boardSnapshots", "[{\"name\":\"a\"}]");
        assertNull(DailySessionPlanner.tacticsSlot(s));
    }

    @Test public void unreadableMatchLogGivesNoSlotAndNoCrash() {
        DailySessionTest.SimStore s = store();
        writeModel(s);
        s.put("gamelab.model", "{\"x\":1}");
        s.put("match.events", "not json");
        assertNull(DailySessionPlanner.tacticsSlot(s));
    }

    @Test public void tacticsItemBecomesAPartOnlyForAKnownRoute() {
        DailySession.Item item = new DailySession.Item();
        item.kind = DailySession.KIND_TACTICS;
        item.title = "Write your game model";
        item.estMinutes = 8;
        item.route = "model";
        assertEquals("tactics:model", DailyIssue.partId(item));
        item.route = "settings";
        assertEquals("", DailyIssue.partId(item));
    }

    @Test public void composeMarksTheTacticsPartDoneOnlyWhenRecorded() {
        DailySession.Item item = new DailySession.Item();
        item.kind = DailySession.KIND_TACTICS;
        item.title = "Map one moment on the Tactical Board";
        item.estMinutes = 8;
        item.route = "board";
        List<DailySession.Item> plan = new ArrayList<>(Collections.singletonList(item));
        DailyIssue open = DailyIssue.compose("2026-12-16", 1, plan, Collections.<String>emptySet(), "");
        assertEquals(1, open.parts.size());
        assertEquals(DailyIssue.KIND_TACTICS, open.parts.get(0).kind);
        assertTrue(!open.parts.get(0).done);
        DailyIssue done = DailyIssue.compose("2026-12-16", 1, plan,
                Collections.singleton("tactics:boardpro"), "");
        assertTrue(done.parts.get(0).done);
    }
}
