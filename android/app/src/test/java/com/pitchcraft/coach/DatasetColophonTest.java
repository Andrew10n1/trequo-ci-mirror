package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Dataset colophon (P3-3): metadata from the bundled canonical library header,
 * JSON-null-safe reads, and the "last verified" stamp line. Robolectric because
 * the input is org.json (plain JUnit runs org.json against android.jar stubs,
 * which throw "Stub!").
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DatasetColophonTest {

    @Test public void canonicalReadsTheFileHeader() throws Exception {
        JSONObject file = new JSONObject("{\"schemaVersion\":1,"
                + "\"licence\":\"StatsBomb Open Data, StatsBomb Public Data User Agreement\","
                + "\"verifiedOn\":\"2026-12-05\",\"verifiedHow\":\"Read live from the index.\","
                + "\"fetchRule\":\"Fetched live per match.\","
                + "\"trainTestSplit\":\"12 training matches.\"}");
        DatasetColophon.Meta meta = DatasetColophon.canonical(file);
        assertEquals("StatsBomb Open Data", meta.source);
        assertEquals("2026-12-05", meta.verifiedOn);
        assertTrue(meta.verified());
        assertEquals("Read live from the index.", meta.verifiedHow);
        assertEquals("Fetched live per match.", meta.fetchRule);
        assertEquals("12 training matches.", meta.trainTestNote);
        assertEquals(12, meta.matchCount);
        assertEquals("Last verified 5 Dec 2026", DatasetColophon.stampLine(meta));
    }

    @Test public void jsonNullFieldsFallBackInsteadOfReadingNull() throws Exception {
        JSONObject file = new JSONObject("{\"schemaVersion\":1,\"licence\":null,"
                + "\"verifiedOn\":null,\"verifiedHow\":null,\"fetchRule\":null,\"trainTestSplit\":null}");
        DatasetColophon.Meta meta = DatasetColophon.canonical(file);
        // The licence falls back to the constant the file's own header records;
        // the verified date falls back to the dated fallback, never to "null".
        assertEquals(CanonicalLibrary.LICENCE, meta.licence);
        assertEquals("2026-12-05", meta.verifiedOn);
        assertTrue(meta.verified());
        assertTrue(meta.verifiedHow.contains("5 Dec 2026"));
    }

    @Test public void unreadableAssetKeepsTheDatedFallback() {
        DatasetColophon.Meta meta = DatasetColophon.canonical(null);
        assertEquals("2026-12-05", meta.verifiedOn);
        assertTrue(meta.verified());
        assertTrue(meta.verifiedHow.contains("could not be re-read"));
    }

    @Test public void unverifiedMetaFailsSoftAsAQuietNote() {
        DatasetColophon.Meta meta = new DatasetColophon.Meta();
        assertFalse(meta.verified());
        assertEquals("Not verified yet — showing the stored copy", DatasetColophon.stampLine(meta));
        assertEquals("Not verified yet — showing the stored copy", DatasetColophon.stampLine(null));
    }

    @Test public void storedMatchVerifiedOnlyWhenRefreshed() {
        StatsBombStore.Match never = new StatsBombStore.Match();
        never.refreshedAtMs = 0;
        assertFalse(DatasetColophon.storedMatch(never).verified());
        StatsBombStore.Match fresh = new StatsBombStore.Match();
        fresh.refreshedAtMs = 1796385600000L;
        DatasetColophon.Meta meta = DatasetColophon.storedMatch(fresh);
        assertTrue(meta.verified());
        assertEquals("2026-12-04", meta.verifiedOn);
    }

    @Test public void storedMatchesStampTheMostRecentRefresh() {
        // Lane C: the opposition workflow stamps the newest refresh among stored
        // matches; a set with no refreshed match stays unverified.
        StatsBombStore.Match older = new StatsBombStore.Match();
        older.refreshedAtMs = 1796385600000L; // 2026-12-04
        StatsBombStore.Match newer = new StatsBombStore.Match();
        newer.refreshedAtMs = 1796472000000L; // 2026-12-05
        StatsBombStore.Match never = new StatsBombStore.Match();
        DatasetColophon.Meta meta = DatasetColophon.storedMatches(
                java.util.Arrays.asList(older, never, newer));
        assertTrue(meta.verified());
        assertEquals("2026-12-05", meta.verifiedOn);
        assertFalse(DatasetColophon.storedMatches(
                java.util.Collections.singletonList(never)).verified());
        assertFalse(DatasetColophon.storedMatches(null).verified());
        assertFalse(DatasetColophon.storedMatches(
                java.util.Collections.<StatsBombStore.Match>emptyList()).verified());
    }

    @Test public void ownRecordStampNeverClaimsVerification() {
        // Lane C: archive/trends show the learner's own logged record. The stamp
        // names the last entry; it must never read "verified".
        DatasetColophon.Meta meta = DatasetColophon.ownRecord(1796472000000L, "Your logged matches");
        assertEquals(DatasetColophon.Kind.OWN_RECORD, meta.kind);
        assertEquals("Your own record — last entry 5 Dec 2026", DatasetColophon.stampLine(meta));
        assertFalse(DatasetColophon.stampLine(meta).contains("verified"));
        DatasetColophon.Meta empty = DatasetColophon.ownRecord(0, null);
        assertEquals("Your own record — no entries yet", DatasetColophon.stampLine(empty));
        assertEquals("", empty.source);
    }

    @Test public void isoDatesFormatAndBadInputPassesThrough() {
        assertEquals("5 Dec 2026", DatasetColophon.formatIsoDate("2026-12-05"));
        assertEquals("", DatasetColophon.formatIsoDate(""));
        assertEquals("", DatasetColophon.formatIsoDate(null));
        assertEquals("not-a-date", DatasetColophon.formatIsoDate("not-a-date"));
    }
}
