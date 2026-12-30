package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * Checklist catalogue counts + Koora CAF fallback label. Robolectric runner
 * required: ResourceCatalogue parses with org.json, whose plain-JVM
 * android.jar stub throws "not mocked" (e.g. JSONObject.optJSONObject).
 */
@RunWith(RobolectricTestRunner.class)
public class ResourceCatalogueTest {
    @After public void reset() { ResourceCatalogue.resetForTest(); }

    @Test public void catalogueCounts() throws Exception {
        ResourceCatalogue.loadForTest("{\"sections\":{\"data\":[{\"id\":\"a\"},{\"id\":\"b\"}]},"
                + "\"labels\":[{\"key\":\"x\"}],\"fallbacks\":[{\"state\":\"y\"}]}");
        assertEquals(2, ResourceCatalogue.totalRows());
        assertEquals(1, ResourceCatalogue.labelCount());
        assertEquals(1, ResourceCatalogue.fallbackCount());
        assertTrue(ResourceCatalogue.catalogueSection("video").isEmpty());
    }

    @Test public void labelTextBilingualAndUnknownEmpty() throws Exception {
        ResourceCatalogue.loadForTest("{\"labels\":[{\"key\":\"open_at_source\","
                + "\"en\":\"Open at source\",\"de\":\"Am Original \u00f6ffnen\"}]}");
        assertEquals("Am Original \u00f6ffnen \u00b7 Open at source",
                ResourceCatalogue.labelText("open_at_source"));
        assertEquals("", ResourceCatalogue.labelText("no_such_key"));
        assertEquals("", ResourceCatalogue.labelText(null));
    }

    @Test public void rowLabelPicksGermanThenFallsBack() throws Exception {
        org.json.JSONObject row = new org.json.JSONObject(
                "{\"label\":\"Personal use only\","
                + "\"labelDe\":\"Nur pers\u00f6nliche Nutzung\"}");
        assertEquals("Nur pers\u00f6nliche Nutzung",
                ResourceCatalogue.rowLabel(row, true));
        assertEquals("Personal use only",
                ResourceCatalogue.rowLabel(row, false));
        org.json.JSONObject enOnly = new org.json.JSONObject(
                "{\"label\":\"Personal use only\"}");
        assertEquals("Personal use only",
                ResourceCatalogue.rowLabel(enOnly, true));
        assertEquals("", ResourceCatalogue.rowLabel(null, true));
    }

    @Test public void rowTextPicksGermanBodyThenFallsBack() throws Exception {
        org.json.JSONObject row = new org.json.JSONObject(
                "{\"title\":\"Guided: data\",\"titleDe\":\"Gef\\u00fchrt: Daten\","
                + "\"detail\":\"English detail\","
                + "\"next\":\"English next\",\"nextDe\":\"Deutscher Schritt\"}");
        assertEquals("Gef\u00fchrt: Daten",
                ResourceCatalogue.rowText(row, "title", true));
        assertEquals("Guided: data",
                ResourceCatalogue.rowText(row, "title", false));
        // Untranslated field falls back to English, never blank.
        assertEquals("English detail",
                ResourceCatalogue.rowText(row, "detail", true));
        assertEquals("Deutscher Schritt",
                ResourceCatalogue.rowText(row, "next", true));
        assertEquals("", ResourceCatalogue.rowText(null, "title", true));
        assertEquals("", ResourceCatalogue.rowText(row, null, true));
    }

    @Test public void searchFoldsAccentsAndRequiresEveryToken()
            throws Exception {
        ResourceCatalogue.loadForTest("{\"sections\":{"
                + "\"guidedTypes\":[{\"id\":\"data\","
                + "\"title\":\"Guided: data\","
                + "\"titleDe\":\"Gef\\u00fchrt: Daten\","
                + "\"detail\":\"event dataset\","
                + "\"next\":\"board recreation\"}],"
                + "\"zamalekFamous\":[{\"id\":\"zam-2002\","
                + "\"title\":\"Zamalek 2002 final\","
                + "\"detail\":\"CAF final\","
                + "\"next\":\"clip search\"},"
                + "{\"id\":\"zam-1986\","
                + "\"title\":\"Zamalek 1986 final\","
                + "\"detail\":\"CAF final\","
                + "\"next\":\"clip search\"}]}}");
        // Accent-folded German query finds the German body.
        assertEquals(1, ResourceCatalogue.search("gefuhrt daten").size());
        assertEquals("guidedTypes",
                ResourceCatalogue.search("gefuhrt").get(0).section);
        // Every token must match: year narrows, wrong year empties.
        assertEquals(2, ResourceCatalogue.search("zamalek final").size());
        assertEquals(1, ResourceCatalogue.search("zamalek 2002").size());
        assertEquals(0, ResourceCatalogue.search("zamalek 1999").size());
        // Empty query is the browse view (all rows); nonsense is an
        // honest empty list for the hub's empty-search fallback.
        assertEquals(3, ResourceCatalogue.search("").size());
        assertEquals(3, ResourceCatalogue.search(null).size());
        assertEquals(0, ResourceCatalogue.search("qqzzxx").size());
        assertEquals("strasse", ResourceCatalogue.fold("Stra\u00dfe"));
        assertEquals("zamalek sc", ResourceCatalogue.fold("Zamalek-SC!"));
    }

    @Test public void opensInsideOnlyConfirmedAndOfficialVideo() {
        // Owner-confirmed 2026-12-24 (4) + already registered (5).
        assertTrue(ResourceHubView.opensInside(
                "https://www.fifatrainingcentre.com/en/"));
        assertTrue(ResourceHubView.opensInside(
                "https://training-service.fussball.de/"));
        assertTrue(ResourceHubView.opensInside("https://www.uefa.com/x"));
        assertTrue(ResourceHubView.opensInside(
                "https://www.youtube.com/results?search_query=x"));
        // Unconfirmed new article hosts open at the source, not inside.
        assertTrue(!ResourceHubView.opensInside("https://theanalyst.com/x"));
        assertTrue(!ResourceHubView.opensInside(
                "https://spielverlagerung.de/x"));
        assertTrue(!ResourceHubView.opensInside("http://clubelo.com/"));
        assertTrue(!ResourceHubView.opensInside(""));
        assertTrue(!ResourceHubView.opensInside(null));
    }

    @Test public void fallbackNextStepsPickGermanThenFallBack()
            throws Exception {
        ResourceCatalogue.loadForTest("{\"fallbacks\":[{"
                + "\"state\":\"offline_no_cache\","
                + "\"primaryNext\":\"famous rail + saved notes\","
                + "\"primaryNextDe\":\"Klassiker-Rail + Notizen\","
                + "\"secondaryNext\":\"retry when online\","
                + "\"secondaryNextDe\":\"bei Verbindung erneut\"},"
                + "{\"state\":\"legacy\","
                + "\"primaryNext\":\"English only next\"}]}");
        org.json.JSONObject f = ResourceCatalogue.fallbacks().get(0);
        // German reader gets the German bodies stored in the data,
        // English reader the English ones; they must actually differ.
        assertEquals(f.optString("primaryNextDe"),
                ResourceCatalogue.rowText(f, "primaryNext", true));
        assertEquals(f.optString("secondaryNextDe"),
                ResourceCatalogue.rowText(f, "secondaryNext", true));
        assertEquals(f.optString("primaryNext"),
                ResourceCatalogue.rowText(f, "primaryNext", false));
        assertTrue(!f.optString("primaryNextDe")
                .equals(f.optString("primaryNext")));
        // A row without German bodies falls back, never blank.
        org.json.JSONObject legacy = ResourceCatalogue.fallbacks().get(1);
        assertEquals(legacy.optString("primaryNext"),
                ResourceCatalogue.rowText(legacy, "primaryNext", true));
    }

    @Test public void catalogueAgeCountsRealCalendarDays() throws Exception {
        String date = "2026-12-24";
        ResourceCatalogue.loadForTest("{\"date\":\"" + date + "\"}");
        assertEquals(date, ResourceCatalogue.catalogueDate());
        assertEquals(0L, (long) ResourceCatalogue.ageDays(date, date));
        assertEquals(1L, (long) ResourceCatalogue.ageDays(
                date, "2026-12-25"));
        // Across the year boundary.
        assertEquals(10L, (long) ResourceCatalogue.ageDays(
                date, "2027-01-03"));
        // Leap year: 2028 has a 29 Feb, 2026 does not.
        assertEquals(2L, (long) ResourceCatalogue.ageDays(
                "2028-02-28", "2028-03-01"));
        assertEquals(1L, (long) ResourceCatalogue.ageDays(
                "2026-02-28", "2026-03-01"));
        // Future catalogue date is negative, never silently zero.
        assertTrue(ResourceCatalogue.ageDays("2027-01-01", date) < 0);
        // Missing/impossible dates are unknown, not guessed.
        assertTrue(ResourceCatalogue.ageDays("", date) == null);
        assertTrue(ResourceCatalogue.ageDays(null, date) == null);
        assertTrue(ResourceCatalogue.ageDays("soon", date) == null);
        assertTrue(ResourceCatalogue.ageDays("2026-02-30", date) == null);
        assertTrue(ResourceCatalogue.ageDays("2026-13-01", date) == null);
    }

    @Test public void stalenessLineTracksDateAndAge() {
        String date = "2026-12-24";
        String today = ResourceCatalogue.stalenessLine(date, date);
        String one = ResourceCatalogue.stalenessLine(date, "2026-12-25");
        String many = ResourceCatalogue.stalenessLine(date, "2027-01-03");
        // The line echoes the catalogue's own date and carries more
        // than the date alone (age + honesty wording, both languages
        // joined by the house separator).
        for (String line : new String[] {today, one, many}) {
            assertTrue(line.indexOf(date) >= 0);
            assertTrue(line.length() > date.length() * 4);
            assertTrue(line.indexOf('\u00b7') > 0);
        }
        // Age wording actually changes with age: today, singular and
        // plural are three different lines, and only the plural line
        // carries the two-digit age count.
        assertTrue(!today.equals(one) && !one.equals(many)
                && !today.equals(many));
        assertTrue(many.indexOf("10") >= 0);
        assertTrue(one.indexOf("10") < 0 && today.indexOf("10") < 0);
        // Unknown date: no date is invented or echoed back.
        String unknown = ResourceCatalogue.stalenessLine("", date);
        assertTrue(unknown.indexOf(date) < 0);
        assertTrue(unknown.length() > date.length() * 4);
        assertTrue(!unknown.equals(today));
        // Future date: flagged distinctly, not shown as an age.
        String future = ResourceCatalogue.stalenessLine(
                "2027-06-01", date);
        assertTrue(future.indexOf("2027-06-01") >= 0);
        assertTrue(!future.equals(many) && !future.equals(unknown));
    }

    @Test public void linkCheckLineStatesCountsOrStaysEmpty()
            throws Exception {
        // No linkCheck block: no freshness claim is invented.
        ResourceCatalogue.loadForTest("{\"date\":\"2026-12-24\"}");
        assertEquals("", ResourceCatalogue.linkCheckLine());
        // Sweep block present: date + counts echoed in both
        // languages, blocked/unchecked never called dead.
        ResourceCatalogue.loadForTest("{\"linkCheck\":{\"date\":"
                + "\"2026-12-27\",\"rows\":276,\"live\":237,"
                + "\"redirect\":5,\"dead\":0,\"blocked\":13,"
                + "\"unchecked\":3,\"noUrlGuided\":18}}");
        String line = ResourceCatalogue.linkCheckLine();
        assertTrue(line.indexOf("2026-12-27") >= 0);
        assertTrue(line.indexOf("237/276") >= 0);
        assertTrue(line.indexOf("13") >= 0);
        assertTrue(line.indexOf('\u00b7') > 0);
        // Impossible date or missing counts: empty, not guessed.
        ResourceCatalogue.loadForTest("{\"linkCheck\":{\"date\":"
                + "\"2026-02-30\",\"rows\":276,\"live\":237,"
                + "\"dead\":0,\"blocked\":13,\"unchecked\":3}}");
        assertEquals("", ResourceCatalogue.linkCheckLine());
        ResourceCatalogue.loadForTest(
                "{\"linkCheck\":{\"date\":\"2026-12-27\"}}");
        assertEquals("", ResourceCatalogue.linkCheckLine());
    }

    @Test public void kooraCafLabelMostSpecificFirst() {
        assertEquals("CAF Champions League",
                OpenCatalogueLoader.kooraFallbackLabel("koora-caf-cl"));
        assertEquals("Egypt Premier League",
                OpenCatalogueLoader.kooraFallbackLabel("koora-egypt"));
        assertEquals("Today (Koora Now)",
                OpenCatalogueLoader.kooraFallbackLabel("koora-today"));
    }
}
