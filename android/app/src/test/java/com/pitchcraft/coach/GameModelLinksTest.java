package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Written 2026-11-26 by Instinct. Not run: testing is paused. */
public class GameModelLinksTest {
    private int n;
    private final GameModelLinks.IdSource ids = () -> "p" + (++n);

    private List<GameModelLinks.Record> seed(String text, String ref) {
        List<GameModelLinks.Record> all = GameModelLinks.reconcile("build", new ArrayList<>(), text, ids);
        all.get(0).refs.add(ref);
        return all;
    }

    @Test public void reorderKeepsLinks() {
        List<GameModelLinks.Record> all = seed("Play out short\nUse the keeper", "drill:a");
        String id = all.get(0).id;
        all = GameModelLinks.reconcile("build", all, "Use the keeper\nPlay out short", ids);
        for (GameModelLinks.Record r : all) if (r.text.equals("Play out short")) assertEquals(id, r.id);
        assertEquals(2, GameModelLinks.live(all, "build").size());
    }

    @Test public void smallEditOrphansInsteadOfGuessing() {
        List<GameModelLinks.Record> all = seed("Play out short from the keeper", "drill:a");
        all = GameModelLinks.reconcile("build", all, "Play out short from the goalkeeper", ids);
        assertEquals(1, GameModelLinks.orphans(all, "build").size());
        assertTrue(GameModelLinks.live(all, "build").get(0).refs.isEmpty());
    }

    @Test public void relinkMovesLinksOnExplicitAction() {
        List<GameModelLinks.Record> all = seed("Play out short from the keeper", "drill:a");
        all = GameModelLinks.reconcile("build", all, "Play out short from the goalkeeper", ids);
        String orphan = GameModelLinks.orphans(all, "build").get(0).id;
        String target = GameModelLinks.live(all, "build").get(0).id;
        assertTrue(GameModelLinks.relink(all, orphan, target));
        assertEquals(0, GameModelLinks.orphans(all, "build").size());
        assertEquals("drill:a", GameModelLinks.live(all, "build").get(0).refs.get(0));
    }

    @Test public void linkedRecordWithDuplicatedWordingIsOrphanedNotGuessed() {
        List<GameModelLinks.Record> all = seed("Same line", "drill:a");
        all = GameModelLinks.reconcile("build", all, "Same line\nSame line", ids);
        assertEquals(1, GameModelLinks.orphans(all, "build").size());
        assertEquals(2, GameModelLinks.live(all, "build").size());
        for (GameModelLinks.Record r : GameModelLinks.live(all, "build")) assertTrue(r.refs.isEmpty());
        assertTrue(GameModelLinks.isDuplicateWording(all, GameModelLinks.live(all, "build").get(0)));
    }

    @Test public void rewriteOrphansLinkedRecord() {
        List<GameModelLinks.Record> all = seed("Play out short from the keeper", "drill:a");
        all = GameModelLinks.reconcile("build", all, "Counter quickly into the channels", ids);
        assertEquals(1, GameModelLinks.orphans(all, "build").size());
        assertEquals(1, GameModelLinks.live(all, "build").size());
        assertTrue(GameModelLinks.live(all, "build").get(0).refs.isEmpty());
    }

    @Test public void retypingExactTextRevivesOrphan() {
        List<GameModelLinks.Record> all = seed("Play out short from the keeper", "drill:a");
        String id = all.get(0).id;
        all = GameModelLinks.reconcile("build", all, "Counter quickly into the channels", ids);
        all = GameModelLinks.reconcile("build", all, "Play out short from the keeper", ids);
        assertEquals(0, GameModelLinks.orphans(all, "build").size());
        boolean found = false;
        for (GameModelLinks.Record r : GameModelLinks.live(all, "build")) if (r.id.equals(id)) found = true;
        assertTrue(found);
    }

    @Test public void duplicatesGetSeparateRecords() {
        List<GameModelLinks.Record> all = GameModelLinks.reconcile("build", new ArrayList<>(), "Same line\nSame line", ids);
        assertEquals(2, GameModelLinks.live(all, "build").size());
        assertFalse(all.get(0).id.equals(all.get(1).id));
    }

    @Test public void unlinkedDeletedLineIsDropped() {
        List<GameModelLinks.Record> all = GameModelLinks.reconcile("build", new ArrayList<>(), "One two three", ids);
        all = GameModelLinks.reconcile("build", all, "", ids);
        assertTrue(all.isEmpty());
    }

    @Test public void otherAreasUntouched() {
        List<GameModelLinks.Record> all = GameModelLinks.reconcile("attack", new ArrayList<>(), "Wide overloads", ids);
        all = GameModelLinks.reconcile("build", all, "Play out", ids);
        assertEquals(1, GameModelLinks.live(all, "attack").size());
    }

    @Test public void twoUnmatchedEditsAreNotGuessed() {
        List<GameModelLinks.Record> all = GameModelLinks.reconcile("build", new ArrayList<>(), "Play out short here\nKeeper joins build up", ids);
        all.get(0).refs.add("drill:a");
        all.get(1).refs.add("drill:b");
        all = GameModelLinks.reconcile("build", all, "Play out short there\nKeeper joins build ups", ids);
        assertEquals(2, GameModelLinks.orphans(all, "build").size());
    }
}
