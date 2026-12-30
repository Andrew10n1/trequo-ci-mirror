package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DrillPredictTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.getOrDefault(key, fallback); }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static DrillPredict.Prediction prediction() {
        DrillPredict.Prediction p = new DrillPredict.Prediction();
        p.coachingPoints = "Body open, receive on the back foot, scan before the ball arrives";
        p.players = 5;
        p.space = "small square 10x10 m";
        p.constraint = "two touches maximum";
        p.progression = "shrink the square, then add a second presser";
        return p;
    }

    @Test public void firstOfCategoryGuidedThenFades() {
        assertTrue(DrillPredict.guidedFor(0));
        assertFalse(DrillPredict.guidedFor(1));
        assertTrue(String.join("\n", DrillPredict.workedExample()).contains("hypothetical"));
    }

    @Test public void commitRequiresAllFive() {
        assertTrue(prediction().committed());
        DrillPredict.Prediction p = prediction();
        p.progression = "";
        assertFalse(p.committed());
        p = prediction();
        p.players = 0;
        assertFalse(p.committed());
    }

    @Test public void diffAgainstRealDrillData() {
        DrillLibraryData.Drill rondo = DrillLibraryData.get("rondo");
        DrillPredict.Diff d = DrillPredict.diff(rondo, prediction());
        assertTrue(d.matched + d.partial >= 1);
        assertEquals(rondo.points.size(), d.matched + d.partial + d.missed);
        String joined = String.join("\n", d.lines);
        assertTrue(joined.contains("organisation numbers"));
        assertTrue(joined.contains("not stated in the drill data"));
        assertTrue(DrillPredict.summary(d).contains("Deterministic"));
    }

    @Test public void wrongNumbersNamed() {
        DrillPredict.Prediction p = prediction();
        p.players = 22;
        String joined = String.join("\n", DrillPredict.diff(DrillLibraryData.get("rondo"), p).lines);
        assertTrue(joined.contains("you predicted 22"));
    }

    @Test public void authoredMisconceptionNamed() {
        DrillPredict.Prediction p = prediction();
        p.constraint = "no constraint, just play free play";
        String m = DrillPredict.misconceptionFor("Possession", p);
        assertTrue(m.contains("Authored misconception"));
        DrillPredict.Prediction q = prediction();
        q.coachingPoints = "hit it with power, hard as possible";
        assertTrue(DrillPredict.misconceptionFor("Finishing", q).contains("arrival timing"));
        assertEquals("", DrillPredict.misconceptionFor("Possession", prediction()));
    }

    @Test public void evidenceAndSkipSemantics() {
        MapStore store = new MapStore();
        DrillLibraryData.Drill rondo = DrillLibraryData.get("rondo");
        assertFalse(DrillPredict.gateCleared(store, "rondo"));
        DrillPredict.Prediction p = prediction();
        assertTrue(DrillPredict.record(store, rondo, p, DrillPredict.diff(rondo, p), 1000L));
        assertTrue(DrillPredict.alreadyPredicted(store, "rondo"));
        assertTrue(DrillPredict.gateCleared(store, "rondo"));
        assertEquals(1, DrillPredict.predictedOfCategory(store, rondo.cat));

        DrillLibraryData.Drill other = DrillLibraryData.all().get(1);
        assertTrue(DrillPredict.recordSkip(store, other, 2000L));
        assertTrue(DrillPredict.gateCleared(store, other.id));
        assertFalse(DrillPredict.alreadyPredicted(store, other.id));
        assertEquals(rondo.cat.equals(other.cat) ? 1 : 0, DrillPredict.predictedOfCategory(store, other.cat));
    }

    @Test public void jsonNullGuarded() {
        MapStore store = new MapStore();
        store.put(DrillPredict.KEY, "[{\"drill\":null,\"cat\":null,\"kind\":\"predict\"}]");
        assertFalse(DrillPredict.gateCleared(store, "null"));
        assertEquals(0, DrillPredict.predictedOfCategory(store, "null"));
    }

    @Test public void germanCopyDiffersAndEnglishDelegatesUnchanged() {
        assertNotEquals(DrillPredict.honesty(false), DrillPredict.honesty(true));
        assertEquals(DrillPredict.HONESTY, DrillPredict.honesty(false));
        assertEquals(DrillPredict.workedExample(false), DrillPredict.workedExample());
        assertEquals(DrillPredict.prompts(true, false), DrillPredict.prompts(true));
        assertEquals(DrillPredict.prompts(false, false), DrillPredict.prompts(false));
        for (int i = 0; i < DrillPredict.workedExample().size(); i++) {
            assertNotEquals(DrillPredict.workedExample(false).get(i),
                    DrillPredict.workedExample(true).get(i));
        }
        for (boolean guided : new boolean[]{true, false}) {
            assertEquals(DrillPredict.prompts(guided, false).size(),
                    DrillPredict.prompts(guided, true).size());
            for (int i = 0; i < DrillPredict.prompts(guided).size(); i++) {
                assertNotEquals(DrillPredict.prompts(guided, false).get(i),
                        DrillPredict.prompts(guided, true).get(i));
            }
        }
        for (String cat : DrillLibraryData.CATS) {
            assertEquals(cat, DrillPredict.categoryLabel(cat, false));
            assertNotEquals(cat, DrillPredict.categoryLabel(cat, true));
        }
        assertEquals("unknown", DrillPredict.categoryLabel("unknown", true));
        for (String verdict : new String[]{"matched", "partial", "missed"}) {
            assertEquals(verdict, DrillPredict.verdictLabel(verdict, false));
            assertNotEquals(verdict, DrillPredict.verdictLabel(verdict, true));
        }
    }

    @Test public void germanDiffSameCountsGermanTemplates() {
        DrillLibraryData.Drill rondo = DrillLibraryData.get("rondo");
        DrillPredict.Diff en = DrillPredict.diff(rondo, prediction(), false);
        DrillPredict.Diff de = DrillPredict.diff(rondo, prediction(), true);
        assertEquals(en.matched, de.matched);
        assertEquals(en.partial, de.partial);
        assertEquals(en.missed, de.missed);
        assertEquals(en.lines.size(), de.lines.size());
        for (int i = 0; i < en.lines.size(); i++) {
            assertNotEquals(en.lines.get(i), de.lines.get(i));
        }
        assertNotEquals(DrillPredict.summary(en, false), DrillPredict.summary(de, true));
        assertEquals(DrillPredict.summary(en, false), DrillPredict.summary(en));
        // Authored coaching point passes through as authored in both languages.
        boolean pointKept = de.lines.get(0).endsWith(rondo.points.get(0));
        assertTrue(pointKept);
    }

    @Test public void germanPredictionCanMatchEnglishPoints() {
        DrillPredict.Prediction p = prediction();
        p.coachingPoints = "Körper offen, hinterer Fuß, vor der Annahme scannen";
        DrillLibraryData.Drill rondo = DrillLibraryData.get("rondo");
        DrillPredict.Diff de = DrillPredict.diff(rondo, p, true);
        assertTrue(de.matched + de.partial >= 1);
        assertEquals(rondo.points.size(), de.matched + de.partial + de.missed);
    }

    @Test public void germanMarkersTriggerGermanMisconceptions() {
        String[][] cases = {
                {"Possession", "mehr Spieler macht es schwerer"},
                {"Possession", "größer ist immer leichter"},
                {"Possession", "keine Regel, einfach spielen"},
                {"Finishing", "mit viel Kraft und Wucht"},
                {"Defending", "sofort drauf und Ball gewinnen"},
                {"Possession", "nur den Ball halten"},
        };
        for (String[] c : cases) {
            DrillPredict.Prediction p = prediction();
            p.coachingPoints = c[1];
            p.constraint = c[1];
            String de = DrillPredict.misconceptionFor(c[0], p, true);
            String en = DrillPredict.misconceptionFor(c[0], p, false);
            assertFalse(de.isEmpty());
            assertNotEquals(en, de);
        }
        assertEquals("", DrillPredict.misconceptionFor("Possession", prediction(), true));
    }

    @Test public void nextStepFollowsDiffBranchInBothLanguages() {
        DrillPredict.Diff clean = new DrillPredict.Diff();
        clean.matched = 3;
        DrillPredict.Diff partial = new DrillPredict.Diff();
        partial.partial = 1;
        DrillPredict.Diff missed = new DrillPredict.Diff();
        missed.missed = 1;
        DrillPredict.Diff named = new DrillPredict.Diff();
        named.missed = 1;
        named.misconception = "x";
        DrillPredict.Diff[] all = {clean, partial, missed, named};
        java.util.Set<String> enSteps = new java.util.HashSet<>();
        java.util.Set<String> deSteps = new java.util.HashSet<>();
        for (DrillPredict.Diff d : all) {
            String en = DrillPredict.nextStep(d, "Possession", false);
            String de = DrillPredict.nextStep(d, "Possession", true);
            assertFalse(en.isEmpty());
            assertNotEquals(en, de);
            enSteps.add(en);
            deSteps.add(de);
        }
        assertEquals(4, enSteps.size());
        assertEquals(4, deSteps.size());
    }
}
