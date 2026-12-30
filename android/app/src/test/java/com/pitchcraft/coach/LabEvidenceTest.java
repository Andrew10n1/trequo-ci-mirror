package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lab-work evidence in the practical portfolio (3 Dec 2026): drills, quizzes, defended
 * decisions and assessed Game Lab runs round-trip through portfolio.v1, old portfolios without
 * the "lab" array still parse, and the list caps at 100 entries.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LabEvidenceTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private PracticalPortfolio.LabEntry entry(String kind, String title, boolean passed) {
        return PracticalPortfolio.lab(kind, title, "detail", passed, "src-1");
    }

    @Test
    public void labFactoryRefusesBlankKindOrTitle() {
        assertNull(PracticalPortfolio.lab("", "Title", "d", true, "s"));
        assertNull(PracticalPortfolio.lab("drill", "  ", "d", true, "s"));
        assertNull(PracticalPortfolio.lab(null, "Title", "d", true, "s"));
        assertNotNull(PracticalPortfolio.lab("drill", "Defend the shot", "d", true, "clip-1"));
    }

    @Test
    public void countsSplitByKindAndPassed() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_QUIZ, "Quiz 1", true));
        p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_QUIZ, "Quiz 2", false));
        p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_DRILL, "Drill 1", true));
        assertEquals(2, p.labCount(PracticalPortfolio.LabEntry.KIND_QUIZ));
        assertEquals(1, p.labPassed(PracticalPortfolio.LabEntry.KIND_QUIZ));
        assertEquals(1, p.labCount(PracticalPortfolio.LabEntry.KIND_DRILL));
        assertEquals(0, p.labCount(PracticalPortfolio.LabEntry.KIND_ASSESSED));
    }

    @Test
    public void labLineNamesTheKindAndTheWork() {
        PracticalPortfolio.LabEntry e = entry(PracticalPortfolio.LabEntry.KIND_ASSESSED, "Goal kick against a high press", true);
        String line = PracticalPortfolio.labLine(e);
        assertTrue(line.contains("Assessed:"));
        assertTrue(line.contains("Goal kick against a high press"));
        assertTrue(line.contains("detail"));
    }

    @Test
    public void entriesRoundTripThroughTheStore() {
        MapStore map = new MapStore();
        PracticalPortfolioStore store = new PracticalPortfolioStore(map);
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_DRILL, "Defend the shot", true));
        p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_DECISION, "Press the ball at 63'", true));
        assertTrue(store.save(p));
        PracticalPortfolio reloaded = new PracticalPortfolioStore(map).load();
        assertEquals(2, reloaded.labEntries.size());
        assertEquals("drill", reloaded.labEntries.get(0).kind);
        assertEquals("Defend the shot", reloaded.labEntries.get(0).title);
        assertTrue(reloaded.labEntries.get(0).passed);
        assertEquals("src-1", reloaded.labEntries.get(1).sourceId);
        assertTrue(reloaded.labEntries.get(1).at > 0);
    }

    @Test
    public void portfoliosWrittenBeforeLabEntriesStillParse() {
        PracticalPortfolio parsed = PracticalPortfolioStore.parse(
                "{\"v\":1,\"title\":\"\",\"qualifications\":[],\"audit\":{},\"auditNote\":\"\"}");
        assertEquals(0, parsed.labEntries.size());
        assertEquals(0, parsed.labCount(PracticalPortfolio.LabEntry.KIND_QUIZ));
    }

    @Test
    public void unreadableLabArrayReadsAsNoEntries() {
        PracticalPortfolio parsed = PracticalPortfolioStore.parse(
                "{\"v\":1,\"lab\":[{\"kind\":\"\",\"title\":\"\"},{\"kind\":\"quiz\"}]}");
        assertEquals(0, parsed.labEntries.size());
    }

    @Test
    public void entriesCapAtOneHundredOldestDropped() {
        MapStore map = new MapStore();
        PracticalPortfolioStore store = new PracticalPortfolioStore(map);
        PracticalPortfolio p = new PracticalPortfolio();
        for (int i = 0; i < 105; i++) p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_QUIZ, "Quiz " + i, true));
        assertTrue(store.save(p));
        PracticalPortfolio reloaded = new PracticalPortfolioStore(map).load();
        assertEquals(100, reloaded.labEntries.size());
        assertEquals("Quiz 5", reloaded.labEntries.get(0).title);
        assertEquals("Quiz 104", reloaded.labEntries.get(99).title);
    }

    @Test
    public void qualificationsAndLabEntriesSurviveTogether() throws Exception {
        MapStore map = new MapStore();
        PracticalPortfolioStore store = new PracticalPortfolioStore(map);
        PracticalPortfolio p = new PracticalPortfolio();
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "UEFA C";
        q.awardingBody = "DFB";
        p.qualifications.add(q);
        p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_ASSESSED, "Full assessed run", false));
        assertTrue(store.save(p));
        PracticalPortfolio reloaded = new PracticalPortfolioStore(map).load();
        assertEquals(1, reloaded.qualifications.size());
        assertEquals("UEFA C", reloaded.qualifications.get(0).name);
        assertEquals(1, reloaded.labEntries.size());
        assertEquals("Full assessed run", reloaded.labEntries.get(0).title);
    }

    // Deepening 4 (4 Dec 2026): portfolio progression — streaks of assessed passes and the
    // weakest assessed phase over time, not just a list of entries.

    private PracticalPortfolio.LabEntry assessed(String sourceId, boolean passed) {
        return PracticalPortfolio.lab(PracticalPortfolio.LabEntry.KIND_ASSESSED, "Assessed", "detail", passed, sourceId);
    }

    @Test
    public void currentStreakCountsBackFromTheNewestAssessedRun() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(assessed("hp-buildup", true));
        p.labEntries.add(assessed("pos-press", true));
        assertEquals(2, PracticalPortfolio.assessedStreak(p.labEntries));
        assertEquals(2, PracticalPortfolio.bestAssessedStreak(p.labEntries));
        p.labEntries.add(assessed("hp-buildup", false));
        assertEquals(0, PracticalPortfolio.assessedStreak(p.labEntries));
        assertEquals(2, PracticalPortfolio.bestAssessedStreak(p.labEntries));
    }

    @Test
    public void bestStreakSurvivesABreak() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(assessed("hp-buildup", true));
        p.labEntries.add(assessed("hp-buildup", true));
        p.labEntries.add(assessed("hp-buildup", false));
        p.labEntries.add(assessed("pos-press", true));
        assertEquals(1, PracticalPortfolio.assessedStreak(p.labEntries));
        assertEquals(2, PracticalPortfolio.bestAssessedStreak(p.labEntries));
    }

    @Test
    public void streaksIgnoreOtherKindsOfLabWork() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(assessed("hp-buildup", true));
        p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_DRILL, "Drill 1", true));
        p.labEntries.add(assessed("pos-press", true));
        assertEquals(2, PracticalPortfolio.assessedStreak(p.labEntries));
        assertEquals(0, PracticalPortfolio.assessedStreak(new java.util.ArrayList<PracticalPortfolio.LabEntry>()));
    }

    @Test
    public void assessedRunsSplitByThePhaseTheyTested() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(assessed("hp-buildup", true));
        p.labEntries.add(assessed("hp-buildup", false));
        p.labEntries.add(assessed("pos-press", true));
        p.labEntries.add(assessed("all", true));
        p.labEntries.add(assessed("no-such-scenario", true));
        java.util.Map<String, int[]> byPhase = PracticalPortfolio.assessedByPhase(p.labEntries);
        assertEquals(2, byPhase.size());
        assertArrayEquals(new int[]{1, 2}, byPhase.get("buildUp"));
        assertArrayEquals(new int[]{1, 1}, byPhase.get("defend"));
    }

    @Test
    public void weakestAssessedPhaseIsTheLowestPassRate() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(assessed("hp-buildup", true));
        p.labEntries.add(assessed("hp-buildup", false));
        p.labEntries.add(assessed("pos-press", false));
        p.labEntries.add(assessed("pos-press", false));
        assertEquals("defend", PracticalPortfolio.weakestAssessedPhase(p.labEntries));
        assertNull(PracticalPortfolio.weakestAssessedPhase(new java.util.ArrayList<PracticalPortfolio.LabEntry>()));
    }

    @Test
    public void progressionLineNamesStreakAndWeakestPhase() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(assessed("hp-buildup", true));
        p.labEntries.add(assessed("hp-buildup", false));
        p.labEntries.add(assessed("pos-press", false));
        p.labEntries.add(assessed("pos-press", false));
        p.labEntries.add(assessed("pos-press", true));
        String line = PracticalPortfolio.progressionLine(p.labEntries);
        assertTrue(line.contains("1 pass in a row"));
        assertTrue(line.contains("best 1"));
        assertTrue(line.contains("Defend"));
        assertTrue(line.contains("1 of 3 passed"));
    }

    @Test
    public void progressionLineIsEmptyWithNoAssessedRuns() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(entry(PracticalPortfolio.LabEntry.KIND_DRILL, "Drill 1", true));
        assertEquals("", PracticalPortfolio.progressionLine(p.labEntries));
        assertEquals("", PracticalPortfolio.progressionLine(new java.util.ArrayList<PracticalPortfolio.LabEntry>()));
    }

    @Test
    public void oneRunPerPhaseIsNotATrend() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(assessed("hp-buildup", false));
        p.labEntries.add(assessed("pos-press", true));
        String line = PracticalPortfolio.progressionLine(p.labEntries);
        assertTrue(line.contains("streak"));
        assertFalse(line.contains("Weakest assessed phase"));
    }
}
