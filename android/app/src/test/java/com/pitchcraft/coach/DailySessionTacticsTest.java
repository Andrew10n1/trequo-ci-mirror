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

    /** Full chain with clear stored evidence: notes, every phase covered, covered run. */
    private static void writeClearChain(DailySessionTest.SimStore s) {
        writeModel(s);
        s.put("notebook.entries", "[{\"text\":\"observed\",\"created\":1}]");
        StringBuilder raw = new StringBuilder();
        for (String phase : GameLabEngine.PHASES) {
            if (raw.length() > 0) raw.append('\n');
            raw.append(phase).append(";4-3-3;backPass:press;");
        }
        s.put("gamelab.model", raw.toString());
        s.put(GameLabResults.KEY, "[{\"kind\":\"stress\",\"scenarioId\":\"s1\","
                + "\"status\":\"covered\",\"at\":2000,\"open\":[]}]");
    }

    @Test public void emptyDeviceOffersTheNotebookFirst() {
        // Chain station 1: an observation before any model writing.
        String[] slot = DailySessionPlanner.tacticsSlot(store());
        assertEquals("notebook", slot[0]);
    }

    @Test public void writtenModelUncoveredPhasesOffersTheModelPage() {
        DailySessionTest.SimStore s = store();
        writeModel(s);
        assertEquals("model", DailySessionPlanner.tacticsSlot(s)[0]);
    }

    @Test public void loggedMatchesWithoutBoardOffersTheBoard() {
        DailySessionTest.SimStore s = store();
        writeClearChain(s);
        s.put("match.events", "[{\"type\":\"Goal\"}]");
        assertEquals("boardpro", DailySessionPlanner.tacticsSlot(s)[0]);
    }

    @Test public void nothingToDoGivesNoSlot() {
        DailySessionTest.SimStore s = store();
        writeClearChain(s);
        s.put("model.boardSnapshots", "[{\"name\":\"a\"}]");
        assertNull(DailySessionPlanner.tacticsSlot(s));
    }

    @Test public void unreadableMatchLogGivesNoSlotAndNoCrash() {
        DailySessionTest.SimStore s = store();
        writeClearChain(s);
        s.put("match.events", "not json");
        assertNull(DailySessionPlanner.tacticsSlot(s));
    }

    @Test public void openEvidenceOffersRevisionNotTheBoard() {
        DailySessionTest.SimStore s = store();
        writeClearChain(s);
        s.put(GameLabResults.KEY, "[{\"kind\":\"stress\",\"scenarioId\":\"s1\","
                + "\"status\":\"exposed\",\"at\":2000,\"open\":[\"press\"]}]");
        s.put("match.events", "[{\"type\":\"Goal\"}]");
        assertEquals("gamelab", DailySessionPlanner.tacticsSlot(s)[0]);
    }

    @Test public void tacticsItemBecomesAPartOnlyForAKnownRoute() {
        DailySession.Item item = new DailySession.Item();
        item.kind = DailySession.KIND_TACTICS;
        item.title = "Write your game model";
        item.estMinutes = 8;
        item.route = "model";
        assertEquals("tactics:model", DailyIssue.partId(item));
        item.route = "notebook";
        assertEquals("tactics:notebook", DailyIssue.partId(item));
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
