package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Portfolio arithmetic and persistence: expiry wording, the self-audit, and what "evidence" counts. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PracticalPortfolioTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final long NOW = 1_800_000_000_000L;

    @Test
    public void expiryWordingCoversEveryBoundary() {
        assertEquals("No expiry recorded", PracticalPortfolio.expiryText(0, NOW));
        assertEquals("Expired", PracticalPortfolio.expiryText(NOW - PracticalPortfolio.DAY_MS, NOW));
        assertEquals("Expires today", PracticalPortfolio.expiryText(NOW, NOW));
        assertEquals("Expires tomorrow", PracticalPortfolio.expiryText(NOW + PracticalPortfolio.DAY_MS, NOW));
        assertEquals("Expires in 12 days", PracticalPortfolio.expiryText(NOW + 12 * PracticalPortfolio.DAY_MS, NOW));
    }

    @Test
    public void onlyExpiredOrSoonNeedsAttention() {
        assertFalse(PracticalPortfolio.needsAttention(0, NOW));
        assertTrue(PracticalPortfolio.needsAttention(NOW - 1, NOW));
        assertTrue(PracticalPortfolio.needsAttention(NOW + 60 * PracticalPortfolio.DAY_MS, NOW));
        assertFalse(PracticalPortfolio.needsAttention(NOW + 61 * PracticalPortfolio.DAY_MS, NOW));
    }

    @Test
    public void needingAttentionCountsAcrossQualifications() {
        PracticalPortfolio p = new PracticalPortfolio();
        PracticalPortfolio.Qualification soon = new PracticalPortfolio.Qualification();
        soon.name = "Safeguarding";
        soon.expiresAt = NOW + 10 * PracticalPortfolio.DAY_MS;
        PracticalPortfolio.Qualification later = new PracticalPortfolio.Qualification();
        later.name = "First aid";
        later.expiresAt = NOW + 400 * PracticalPortfolio.DAY_MS;
        p.qualifications.add(soon);
        p.qualifications.add(later);
        assertEquals(1, p.needingAttention(NOW));
    }

    @Test
    public void selfAuditIgnoresUnratedAreas() {
        PracticalPortfolio.SelfAudit audit = new PracticalPortfolio.SelfAudit();
        audit.ratings[0] = 4;
        audit.ratings[2] = 2;
        assertEquals(2, audit.ratedCount());
        assertEquals(3, audit.average());
        assertEquals(0, new PracticalPortfolio.SelfAudit().average());
    }

    @Test
    public void lineNamesTheQualificationAndItsExpiry() {
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "FA Level 2";
        q.awardingBody = "The FA";
        PracticalPortfolio.line(q, NOW);
        String line = PracticalPortfolio.line(q, NOW);
        assertTrue(line.contains("FA Level 2"));
        assertTrue(line.contains("The FA"));
        assertTrue(line.contains("No expiry recorded"));
    }

    @Test
    public void storeRoundTripsAndClampsRatings() {
        MapStore map = new MapStore();
        PracticalPortfolioStore store = new PracticalPortfolioStore(map);
        PracticalPortfolio p = new PracticalPortfolio();
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "Level 1";
        q.awardingBody = "County FA";
        q.reference = "REF-9";
        q.earnedAt = NOW;
        q.expiresAt = NOW + 90 * PracticalPortfolio.DAY_MS;
        p.qualifications.add(q);
        p.selfAudit.ratings[1] = 5;
        p.selfAudit.note = "Rehearse the transition drill";
        assertTrue(store.save(p));

        PracticalPortfolio back = store.load();
        assertEquals(1, back.qualifications.size());
        assertEquals("Level 1", back.qualifications.get(0).name);
        assertEquals("REF-9", back.qualifications.get(0).reference);
        assertEquals(5, back.selfAudit.ratings[1]);
        assertEquals("Rehearse the transition drill", back.selfAudit.note);
    }

    @Test
    public void unreadableOrOutOfRangeDataIsEmptyNotACrash() {
        assertEquals(0, PracticalPortfolioStore.parse("not json").qualifications.size());
        assertEquals(0, PracticalPortfolioStore.parse(null).qualifications.size());
        PracticalPortfolio clamped = PracticalPortfolioStore.parse(
                "{\"audit\":{\"application\":9,\"specificity\":-4},\"qualifications\":[{\"name\":\"x\"}]}");
        assertEquals(5, clamped.selfAudit.ratings[0]);
        assertEquals(0, clamped.selfAudit.ratings[1]);
        assertEquals(1, clamped.qualifications.size());
    }

    @Test
    public void corruptStoredPortfolioIsNotWipedBySave() {
        // J11 item 3: a corrupt portfolio.v1 used to make the next save write back only the
        // new entry, wiping every qualification, the self-audit and every lab entry. The save
        // is now refused and the corrupt blob is left untouched.
        MapStore map = new MapStore();
        map.put(PracticalPortfolioStore.KEY, "not json {");
        PracticalPortfolioStore store = new PracticalPortfolioStore(map);
        assertEquals(0, store.load().qualifications.size());

        PracticalPortfolio fresh = new PracticalPortfolio();
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "Level 1";
        fresh.qualifications.add(q);
        assertFalse(store.save(fresh));
        assertEquals("not json {", map.get(PracticalPortfolioStore.KEY, ""));
        assertEquals(0, store.load().qualifications.size());
    }

    @Test
    public void wrongShapeStoredPortfolioIsNotWipedBySave() {
        // J11 item 3, wrong-shape variant (same class as J17 for StatsBomb): valid JSON whose
        // qualifications value is not an array holds no parseable portfolio, but it is still
        // a stored value a save must not overwrite with only the new entry.
        MapStore map = new MapStore();
        map.put(PracticalPortfolioStore.KEY, "{\"qualifications\":\"not an array\"}");
        PracticalPortfolioStore store = new PracticalPortfolioStore(map);
        assertNull(PracticalPortfolioStore.parseStrict("{\"qualifications\":\"not an array\"}"));
        assertFalse(store.save(new PracticalPortfolio()));
        assertEquals("{\"qualifications\":\"not an array\"}",
                map.get(PracticalPortfolioStore.KEY, ""));
    }

    @Test
    public void parseStrictAcceptsBlankAndValidBlobs() {
        assertNotNull(PracticalPortfolioStore.parseStrict(""));
        assertNotNull(PracticalPortfolioStore.parseStrict(null));
        assertNotNull(PracticalPortfolioStore.parseStrict(
                "{\"qualifications\":[{\"name\":\"Level 1\"}]}"));
        assertNull(PracticalPortfolioStore.parseStrict("not json"));
    }

    @Test
    public void saveStillWorksOnEmptyAndValidStore() {
        MapStore map = new MapStore();
        PracticalPortfolioStore store = new PracticalPortfolioStore(map);
        PracticalPortfolio p = new PracticalPortfolio();
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "Level 1";
        p.qualifications.add(q);
        assertTrue(store.save(p));
        assertTrue(store.save(store.load()));
        assertEquals(1, store.load().qualifications.size());
    }

    @Test
    public void dateTextReturnsNotRecordedForOutOfRangeTimestamp() {
        // J14: Instant.ofEpochMilli throws DateTimeException outside its supported range;
        // a corrupt stored timestamp must read as "date not recorded", never crash the render.
        assertEquals("date not recorded", PracticalPortfolio.dateText(Long.MAX_VALUE));
        assertEquals("date not recorded", PracticalPortfolio.dateText(0));
        assertEquals("date not recorded", PracticalPortfolio.dateText(-5));
        assertTrue(PracticalPortfolio.dateText(NOW).contains("2027"));
    }

    @Test
    public void labLineAndLineSurviveOutOfRangeTimestamps() {
        // J14: the callers (labLine, line) do not catch, so dateText itself must not throw.
        PracticalPortfolio.LabEntry e = new PracticalPortfolio.LabEntry();
        e.kind = PracticalPortfolio.LabEntry.KIND_ASSESSED;
        e.title = "Assessed run";
        e.at = Long.MAX_VALUE;
        assertTrue(PracticalPortfolio.labLine(e).contains("date not recorded"));

        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "Level 1";
        q.earnedAt = Long.MAX_VALUE;
        assertTrue(PracticalPortfolio.line(q, NOW).contains("date not recorded"));
    }

    @Test
    public void farFutureExpiryDoesNotWrapNegative() {
        // K3 (4 Dec 2026): daysUntilExpiry used to (int)-cast the day difference, so a
        // far-future expiry wrapped negative and read as "Expired".
        assertEquals(Integer.MAX_VALUE, PracticalPortfolio.daysUntilExpiry(Long.MAX_VALUE, NOW));
        assertTrue(PracticalPortfolio.expiryText(Long.MAX_VALUE, NOW).startsWith("Expires in"));
        assertFalse(PracticalPortfolio.needsAttention(Long.MAX_VALUE, NOW));
    }

    @Test
    public void outOfRangeDateReadsAsNotRecorded() {
        // J14: Instant.ofEpochMilli does NOT throw for Long.MAX_VALUE — it formats
        // as year +292278994. dateText treats a year past 2100 as corrupt stored
        // data and reads it as "date not recorded".
        assertEquals("date not recorded", PracticalPortfolio.dateText(Long.MAX_VALUE));
        PracticalPortfolio.Qualification q = new PracticalPortfolio.Qualification();
        q.name = "Level 1";
        q.earnedAt = Long.MAX_VALUE;
        q.expiresAt = Long.MAX_VALUE;
        assertTrue(PracticalPortfolio.line(q, NOW).contains("date not recorded"));
        assertTrue(PracticalPortfolio.line(q, NOW).contains("Expires in"));
    }

    @Test
    public void saveRefusesOverACorruptBlob() {
        // J11: load() reads an unreadable blob as an empty portfolio, so saving that
        // empty portfolio back would wipe the stored data. The save must refuse and
        // leave the blob untouched instead.
        assertNull(PracticalPortfolioStore.parseStrict("not json"));
        assertNotNull(PracticalPortfolioStore.parseStrict(""));
        assertNotNull(PracticalPortfolioStore.parseStrict("{\"title\":\"ok\"}"));
        MapStore map = new MapStore();
        map.put(PracticalPortfolioStore.KEY, "not json");
        PracticalPortfolioStore store = new PracticalPortfolioStore(map);
        assertEquals(0, store.load().qualifications.size());
        assertFalse(store.save(new PracticalPortfolio()));
        assertEquals("not json", map.get(PracticalPortfolioStore.KEY, ""));
    }

    @Test
    public void evidenceCountsOnlyStoredRecords() {
        MapStore map = new MapStore();
        List<String> lessonIds = Arrays.asList("l1", "l2");
        PracticalPortfolio.Evidence ev = PracticalPortfolioStore.evidence(map, lessonIds, 3, 4, 5);
        assertEquals(0, ev.assessedAttempts);
        assertEquals(3, ev.sessionPlans);
        assertEquals(4, ev.matchClips);
        assertEquals(5, ev.matchReviews);
        assertEquals(12, ev.total());
        assertFalse(ev.isEmpty());
        assertTrue(PracticalPortfolioStore.evidence(map, lessonIds, 0, 0, 0).isEmpty());
    }
}
