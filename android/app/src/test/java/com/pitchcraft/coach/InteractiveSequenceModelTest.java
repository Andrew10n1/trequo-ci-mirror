package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class InteractiveSequenceModelTest {
    // Structural fixtures only; not lesson content.
    private static List<InteractiveSequenceModel.Step> steps() {
        return Arrays.asList(
                new InteractiveSequenceModel.Step("a", "Alpha", "alpha comes first"),
                new InteractiveSequenceModel.Step("b", "Bravo", "bravo follows alpha"),
                new InteractiveSequenceModel.Step("c", "Charlie", "charlie follows bravo"),
                new InteractiveSequenceModel.Step("d", "Delta", "delta ends it"));
    }

    private static InteractiveSequenceModel m(String id) {
        return new InteractiveSequenceModel(id, "Order these", "Move steps", "Source X", steps());
    }

    private static void solve(InteractiveSequenceModel x) {
        String[] want = {"a", "b", "c", "d"};
        for (int i = 0; i < 4; i++) {
            for (int j = i; j < 4; j++) {
                if (x.order().get(j).id.equals(want[i])) { while (j > i) j = x.move(j, -1); break; }
            }
        }
    }

    @Test public void neverStartsSolvedForManyIds() {
        for (int i = 0; i < 200; i++) assertFalse(m("id" + i).check().complete);
    }

    @Test public void shuffleIsDeterministicPerId() {
        assertEquals(m("same").save(), m("same").save());
    }

    @Test public void solvingCompletesAndLocks() {
        InteractiveSequenceModel x = m("t1");
        solve(x);
        InteractiveSequenceModel.Result r = x.check();
        assertTrue(r.complete);
        assertTrue(x.isComplete());
        String before = x.save();
        x.move(0, 1);
        x.tap(0);
        assertEquals(before, x.save());
    }

    @Test public void wrongCheckGivesHintForEarliestWrongPosition() {
        InteractiveSequenceModel x = m("t2");
        InteractiveSequenceModel.Result r = x.check();
        assertFalse(r.complete);
        int first = -1;
        for (int i = 0; i < r.correctAtPosition.length; i++) if (!r.correctAtPosition[i]) { first = i; break; }
        assertTrue(r.hint.contains("Position " + (first + 1)));
        assertEquals(1, x.attempts());
    }

    @Test public void firstMissDoesNotRevealTheAnswerText() {
        InteractiveSequenceModel x = m("t8");
        String h1 = x.check().hint;
        for (InteractiveSequenceModel.Step s : steps()) assertFalse(h1.contains(s.why));
        String h2 = x.check().hint;
        boolean shows = false;
        for (InteractiveSequenceModel.Step s : steps()) shows |= h2.contains(s.why);
        assertTrue(shows);
    }

    @Test public void solvedStateWithChangedOrderOfSameIdsIsNotComplete() {
        InteractiveSequenceModel y = m("t9");
        y.restore("a,b,c,d|1|1|" + y.fingerprint());
        assertTrue(y.isComplete());
        List<InteractiveSequenceModel.Step> changed = Arrays.asList(
                new InteractiveSequenceModel.Step("b", "Bravo", "x"), new InteractiveSequenceModel.Step("a", "Alpha", "x"),
                new InteractiveSequenceModel.Step("c", "Charlie", "x"), new InteractiveSequenceModel.Step("d", "Delta", "x"));
        InteractiveSequenceModel z = new InteractiveSequenceModel("t9", "p", "i", "s", changed);
        String fresh = z.save();
        assertFalse(z.restore(y.save()));
        assertEquals(fresh, z.save());
        assertEquals(0, z.attempts());
        assertFalse(z.isComplete());
    }

    @Test public void textOnlyEditsKeepProgressAndSameContentRestores() {
        InteractiveSequenceModel y = m("t11");
        y.move(0, 1);
        y.check();
        y.check();
        List<InteractiveSequenceModel.Step> edited = Arrays.asList(
                new InteractiveSequenceModel.Step("a", "Alpha v2", "new why"), new InteractiveSequenceModel.Step("b", "Bravo", "x"),
                new InteractiveSequenceModel.Step("c", "Charlie", "x"), new InteractiveSequenceModel.Step("d", "Delta", "x"));
        InteractiveSequenceModel z = new InteractiveSequenceModel("t11", "p", "i", "s", edited);
        assertEquals(y.fingerprint(), z.fingerprint());
        assertTrue(z.restore(y.save()));
        assertEquals(2, z.attempts());
    }

    @Test public void changedStepIdsUnderSameExerciseIdRejectOldState() {
        InteractiveSequenceModel y = m("t10");
        List<InteractiveSequenceModel.Step> other = Arrays.asList(
                new InteractiveSequenceModel.Step("a", "A", "x"), new InteractiveSequenceModel.Step("b", "B", "x"),
                new InteractiveSequenceModel.Step("c", "C", "x"), new InteractiveSequenceModel.Step("z", "Z", "x"));
        InteractiveSequenceModel z = new InteractiveSequenceModel("t10", "p", "i", "s", other);
        assertFalse(z.restore(y.save()));
    }

    @Test public void moveOutOfRangeIsIgnored() {
        InteractiveSequenceModel x = m("t3");
        assertEquals(0, x.move(0, -1));
        assertEquals(3, x.move(3, 1));
        assertEquals(-1, x.move(-1, 1));
    }

    @Test public void tapSelectThenPlaceMovesStep() {
        InteractiveSequenceModel x = m("t4");
        String first = x.order().get(0).id;
        x.tap(0);
        assertEquals(0, x.selected());
        x.tap(2);
        assertEquals(first, x.order().get(2).id);
        assertEquals(-1, x.selected());
        x.tap(1);
        x.tap(1);
        assertEquals(-1, x.selected());
    }

    @Test public void saveRestoreRoundTrip() {
        InteractiveSequenceModel x = m("t5");
        x.move(0, 1);
        x.check();
        InteractiveSequenceModel y = m("t5");
        assertTrue(y.restore(x.save()));
        assertEquals(x.save(), y.save());
        solve(x);
        x.check();
        InteractiveSequenceModel z = m("t5");
        assertTrue(z.restore(x.save()));
        assertTrue(z.isComplete());
    }

    @Test public void badSavedStateIsRejectedAndKeepsFreshStart() {
        String[] bad = {null, "", "a,b,c|0|0|f", "a,a,c,d|0|0|f", "a,b,c,x|0|0|f", "a,b,c,d|x|0|f", "a,b,c,d|-1|0|f", "a,b,c,d|0", "a,b,c,d|0|0"};
        for (String s : bad) {
            InteractiveSequenceModel y = m("t6");
            String fresh = y.save();
            assertFalse("state " + s, y.restore(s));
            assertEquals(fresh, y.save());
        }
    }

    @Test public void forgedCompleteFlagWithWrongOrderIsNotComplete() {
        InteractiveSequenceModel y = m("t7");
        assertTrue(y.restore("d,c,b,a|3|1|" + y.fingerprint()));
        assertFalse(y.isComplete());
    }

    @Test public void sourceAndStepsAreRequired() {
        try { new InteractiveSequenceModel("x", "p", "i", " ", steps()); fail(); } catch (IllegalArgumentException e) { }
        try { new InteractiveSequenceModel("x", "p", "i", "s", steps().subList(0, 2)); fail(); } catch (IllegalArgumentException e) { }
        List<InteractiveSequenceModel.Step> dup = new ArrayList<>(steps());
        dup.set(1, new InteractiveSequenceModel.Step("a", "Dup", "dup"));
        try { new InteractiveSequenceModel("x", "p", "i", "s", dup); fail(); } catch (IllegalArgumentException e) { }
        try { new InteractiveSequenceModel.Step("a", "L", ""); fail(); } catch (IllegalArgumentException e) { }
    }
}
