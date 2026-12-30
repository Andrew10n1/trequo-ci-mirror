package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Lab entries: the clip-practice record (audit fix #5) and its persistence. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PracticalPortfolioLabTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    @Test
    public void labFactoryRefusesBlankKindOrTitle() {
        assertNull(PracticalPortfolio.lab("", "Some drill", "", true, "clip-1"));
        assertNull(PracticalPortfolio.lab("drill", "   ", "", true, "clip-1"));
        assertNull(PracticalPortfolio.lab(null, "Some drill", "", true, "clip-1"));
        assertNotNull(PracticalPortfolio.lab("drill", "Some drill", "detail", true, "clip-1"));
    }

    @Test
    public void labCountsSplitByKindAndPass() {
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(PracticalPortfolio.lab("drill", "D1", "", true, "c1"));
        p.labEntries.add(PracticalPortfolio.lab("drill", "D2", "", false, "c1"));
        p.labEntries.add(PracticalPortfolio.lab("quiz", "Q1", "", true, "c2"));
        assertEquals(2, p.labCount("drill"));
        assertEquals(1, p.labPassed("drill"));
        assertEquals(1, p.labCount("quiz"));
        assertEquals(1, p.labPassed("quiz"));
        assertEquals(0, p.labCount("decision"));
    }

    @Test
    public void labLineNamesKindTitleAndDetail() {
        PracticalPortfolio.LabEntry e = PracticalPortfolio.lab("decision", "Press or drop?", "Chose press", true, "c1");
        String line = PracticalPortfolio.labLine(e);
        assertTrue(line.contains("Decision: "));
        assertTrue(line.contains("Press or drop?"));
        assertTrue(line.contains("Chose press"));
    }

    @Test
    public void labEntriesSurviveASaveAndLoadRoundTrip() {
        MapStore store = new MapStore();
        PracticalPortfolioStore ps = new PracticalPortfolioStore(store);
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(PracticalPortfolio.lab("drill", "Third-man run", "Ran it twice", true, "clip-9"));
        p.labEntries.add(PracticalPortfolio.lab("quiz", "Press quiz", "2 of 3 right", false, "clip-9"));
        assertTrue(ps.save(p));
        PracticalPortfolio back = ps.load();
        assertEquals(2, back.labEntries.size());
        assertEquals("drill", back.labEntries.get(0).kind);
        assertEquals("Third-man run", back.labEntries.get(0).title);
        assertTrue(back.labEntries.get(0).passed);
        assertEquals("clip-9", back.labEntries.get(0).sourceId);
        assertEquals("quiz", back.labEntries.get(1).kind);
        assertFalse(back.labEntries.get(1).passed);
    }

    @Test
    public void portfoliosWrittenBeforeLabStillParse() {
        MapStore store = new MapStore();
        store.put(PracticalPortfolioStore.KEY,
                "{\"v\":1,\"title\":\"Mine\",\"qualifications\":[],\"audit\":{},\"auditNote\":\"\"}");
        PracticalPortfolio back = new PracticalPortfolioStore(store).load();
        assertTrue(back.labEntries.isEmpty());
        assertEquals("Mine", back.title);
    }

    @Test
    public void saveRefusesToOverwriteACorruptBlob() {
        MapStore store = new MapStore();
        store.put(PracticalPortfolioStore.KEY, "{not json at all");
        PracticalPortfolio p = new PracticalPortfolio();
        p.labEntries.add(PracticalPortfolio.lab("drill", "New drill", "", true, "c1"));
        assertFalse(new PracticalPortfolioStore(store).save(p));
        assertEquals("{not json at all", store.get(PracticalPortfolioStore.KEY, ""));
        // And loading a corrupt blob still reads as an empty portfolio, never a crash.
        assertTrue(new PracticalPortfolioStore(store).load().labEntries.isEmpty());
    }

    @Test
    public void labEntriesAreCappedAtOneHundredOnSave() {
        MapStore store = new MapStore();
        PracticalPortfolioStore ps = new PracticalPortfolioStore(store);
        PracticalPortfolio p = new PracticalPortfolio();
        for (int i = 0; i < 105; i++) p.labEntries.add(PracticalPortfolio.lab("drill", "D" + i, "", true, "c"));
        assertTrue(ps.save(p));
        assertEquals(100, ps.load().labEntries.size());
        // The newest 100 survive — the oldest five are dropped.
        assertEquals("D5", ps.load().labEntries.get(0).title);
    }
}
