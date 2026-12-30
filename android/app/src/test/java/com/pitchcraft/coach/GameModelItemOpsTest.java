package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** Written 2026-11-26 by Instinct. Not run: testing is paused. Pure Java, no org.json. */
public class GameModelItemOpsTest {
    private int n;
    private final GameModelLinks.IdSource ids = () -> "p" + (++n);

    private List<GameModelLinks.Record> seed(String text) {
        return GameModelLinks.reconcile("build", new ArrayList<>(), text, ids);
    }

    @Test public void replaceItemKeepsOthersAndRejectsDuplicates() {
        assertEquals("A one\nB two changed\nC three", GameModelLinks.replaceItem("A one\nB two\nC three", 1, "  B two changed "));
        assertNull(GameModelLinks.replaceItem("A one\nB two", 1, "A one"));
        assertNull(GameModelLinks.replaceItem("A one", 0, "   "));
        assertNull(GameModelLinks.replaceItem("A one", 3, "x"));
    }

    @Test public void addRemoveMove() {
        assertEquals("A\nB", GameModelLinks.addItem("A", "B"));
        assertNull(GameModelLinks.addItem("A", "A"));
        assertEquals("B", GameModelLinks.removeItem("A\nB", 0));
        assertEquals("B\nA\nC", GameModelLinks.moveItem("A\nB\nC", 1, -1));
        assertNull(GameModelLinks.moveItem("A\nB", 0, -1));
        assertNull(GameModelLinks.moveItem("A\nB", 1, 1));
    }

    @Test public void renameRecordKeepsLinksThroughReconcile() {
        List<GameModelLinks.Record> all = seed("Play out short\nUse the keeper");
        String id = all.get(0).id;
        all.get(0).refs.add("lesson:l1");
        assertTrue(GameModelLinks.renameRecord(all, "build", "Play out short", "Play out short on both sides"));
        all = GameModelLinks.reconcile("build", all, "Play out short on both sides\nUse the keeper", ids);
        GameModelLinks.Record r = GameModelLinks.recordForWording(all, "build", "Play out short on both sides");
        assertEquals(id, r.id);
        assertEquals(1, r.refs.size());
        assertTrue(GameModelLinks.orphans(all, "build").isEmpty());
    }

    @Test public void renameRefusedWhenNewWordingTakenOrOldAmbiguous() {
        List<GameModelLinks.Record> all = seed("A one\nB two");
        assertFalse(GameModelLinks.renameRecord(all, "build", "A one", "B two"));
        assertFalse(GameModelLinks.renameRecord(all, "build", "missing", "X"));
        assertFalse(GameModelLinks.renameRecord(all, "build", "A one", ""));
    }

    @Test public void editWithoutRenameLeavesVisibleOrphan() {
        List<GameModelLinks.Record> all = seed("Play out short");
        all.get(0).refs.add("drill:d1");
        all = GameModelLinks.reconcile("build", all, "Play out long", ids);
        assertEquals(1, GameModelLinks.orphans(all, "build").size());
    }

    @Test public void refKindsAreIndependent() {
        GameModelLinks.Record r = new GameModelLinks.Record("p", "build", "x");
        r.refs.add("drill:d1");
        r.refs.add("lesson:l1");
        r.refs.add("scenario:s1");
        GameModelLinks.setRefsOfKind(r, "lesson", Arrays.asList("l2", "l3"));
        assertEquals(Arrays.asList("l2", "l3"), GameModelLinks.refsOfKind(r, "lesson"));
        assertEquals(Arrays.asList("d1"), GameModelLinks.refsOfKind(r, "drill"));
        assertEquals(Arrays.asList("s1"), GameModelLinks.refsOfKind(r, "scenario"));
        GameModelLinks.setRefsOfKind(r, "lesson", new ArrayList<>());
        assertEquals(2, r.refs.size());
        assertEquals("lesson", GameModelLinks.refKind("lesson:abc"));
        assertEquals("", GameModelLinks.refKind("weird"));
        assertEquals("abc", GameModelLinks.refId("lesson:abc"));
    }

    @Test public void relationshipsMatchRules() {
        Map<String, String> t = GameModelRules.emptyMap();
        assertTrue(GameModelRules.relationships(t).isEmpty());
        t.put("defence", "We press high after losing the ball");
        t.put("build", "Play out from the back with short passes");
        t.put("attack", "Go direct to the striker");
        t.put("transitions", "Everyone reacts at once");
        List<GameModelRules.Edge> edges = GameModelRules.relationships(t);
        boolean pressGap = false, pressTension = false, shortDirect = false, everyoneGap = false, setPiece = false;
        for (GameModelRules.Edge e : edges) {
            if (e.kind.equals("gap") && e.from.equals("defence") && e.to.equals("transitions")) pressGap = true;
            if (e.kind.equals("tension") && e.from.equals("defence") && e.to.equals("build")) pressTension = true;
            if (e.kind.equals("tension") && e.from.equals("build") && e.to.equals("attack")) shortDirect = true;
            if (e.kind.equals("gap") && e.from.equals("transitions") && e.to.equals("defence")) everyoneGap = true;
            if (e.from.equals("setpieces") && e.to.equals("setpieces")) setPiece = true;
        }
        assertTrue(pressGap && pressTension && shortDirect && everyoneGap && setPiece);
        assertEquals(4, GameModelRules.flowEdges().size());
    }
}
