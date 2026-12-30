package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Checklist resources catalogue (2026-12-24): data/video/tools/matches/
 * Zamalek/guided rows merged into content/resource-catalogue.json and
 * shipped single-source via copySingleSourceAssets. Personal education
 * use, unpublished, no distribution; video/articles are link/embed
 * only. Every row carries a next step so no resource is a dead end.
 * New article hosts are not owner-confirmed trusted domains.
 */
final class ResourceCatalogue {

    static final String ASSET = "resource_catalogue.json";
    static final String[] SECTIONS = {
            "additions", "famous", "methods", "data", "video", "tools",
            "matches", "zamalek", "zamalekFamous", "guidedTypes"};

    private static JSONObject doc;
    private static boolean tried;

    private ResourceCatalogue() {}

    static synchronized void ensureLoaded(android.content.Context context) {
        if (tried) return;
        tried = true;
        try (java.io.InputStream in = context.getAssets().open(ASSET)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            doc = new JSONObject(out.toString("UTF-8"));
        } catch (Exception ignored) {
            doc = null; // hub still renders the wired rows; catalogue is additive
        }
    }

    /** Test seam. */
    static synchronized void loadForTest(String json) throws Exception {
        doc = new JSONObject(json);
        tried = true;
    }

    static synchronized void resetForTest() {
        doc = null;
        tried = false;
    }

    static synchronized List<JSONObject> catalogueSection(String key) {
        List<JSONObject> rows = new ArrayList<>();
        JSONObject sections = doc == null ? null : doc.optJSONObject("sections");
        JSONArray arr = sections == null ? null : sections.optJSONArray(key);
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject row = arr.optJSONObject(i);
            if (row != null) rows.add(row);
        }
        return rows;
    }

    static synchronized int totalRows() {
        int n = 0;
        for (String key : SECTIONS) n += catalogueSection(key).size();
        return n;
    }

    /** One search hit: the section a row lives in plus the row. */
    static final class Hit {
        final String section;
        final JSONObject row;
        Hit(String section, JSONObject row) {
            this.section = section;
            this.row = row;
        }
    }

    /**
     * Accent-folded catalogue search, using the normalisation the
     * catalogue itself specifies for auto-match (Unicode NFD + strip
     * diacritics, lowercase, collapse punctuation/whitespace; German
     * ß folds to ss). Every query token must appear in the row's
     * id/section/title/detail/next in either language, so "zamalek
     * 2002" and "gefuhrt daten" both narrow instead of dead-ending.
     * An empty query returns every row in section order (the browse
     * view); a query with no hits returns an empty list and the hub
     * shows the empty-search fallback next steps, never a blank.
     */
    static synchronized List<Hit> search(String query) {
        String folded = fold(query);
        String[] tokens = folded.isEmpty()
                ? new String[0] : folded.split(" ");
        List<Hit> hits = new ArrayList<>();
        for (String section : SECTIONS) {
            for (JSONObject row : catalogueSection(section)) {
                if (tokens.length == 0 || matches(row, section, tokens)) {
                    hits.add(new Hit(section, row));
                }
            }
        }
        return hits;
    }

    private static boolean matches(JSONObject row, String section,
                                   String[] tokens) {
        StringBuilder hay = new StringBuilder(section);
        for (String field : new String[] {"id", "title", "titleDe",
                "detail", "detailDe", "next", "nextDe"}) {
            hay.append(' ').append(row.optString(field));
        }
        String folded = fold(hay.toString());
        for (String token : tokens) {
            if (!folded.contains(token)) return false;
        }
        return true;
    }

    /** NFD accent fold; package-visible for the behaviour test. */
    static String fold(String s) {
        if (s == null) return "";
        String nfd = java.text.Normalizer.normalize(
                s.replace("\u00df", "ss").replace("\u1e9e", "ss"),
                java.text.Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{M}+", "")
                .toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    /**
     * Bilingual "DE \u00b7 EN" text for a catalogue label key, or "" when
     * the key is unknown. House style is inline bilingual, so hub and
     * fallback cards show both languages without locale plumbing.
     */
    static synchronized String labelText(String key) {
        JSONArray labels = doc == null ? null : doc.optJSONArray("labels");
        for (int i = 0; labels != null && key != null && i < labels.length(); i++) {
            JSONObject row = labels.optJSONObject(i);
            if (row != null && key.equals(row.optString("key"))) {
                String de = row.optString("de");
                String en = row.optString("en");
                if (!de.isEmpty() && !en.isEmpty()) return de + " \u00b7 " + en;
                return de.isEmpty() ? en : de;
            }
        }
        return "";
    }

    /**
     * Catalogue row text in the reader's language: the German
     * {@code <field>De} body when German is requested and present,
     * otherwise the English field. Never blank when either exists,
     * so untranslated rows fall back instead of going empty.
     */
    static String rowText(JSONObject row, String field, boolean german) {
        if (row == null || field == null) return "";
        String de = row.optString(field + "De");
        String en = row.optString(field);
        if (german && !de.isEmpty()) return de;
        return en.isEmpty() ? de : en;
    }

    /** Licence/personal-use label; see {@link #rowText}. */
    static String rowLabel(JSONObject row, boolean german) {
        return rowText(row, "label", german);
    }

    static synchronized int labelCount() {
        JSONArray labels = doc == null ? null : doc.optJSONArray("labels");
        return labels == null ? 0 : labels.length();
    }

    /** Fallback-state rows (state/primaryNext/secondaryNext), never null. */
    static synchronized List<JSONObject> fallbacks() {
        List<JSONObject> rows = new ArrayList<>();
        JSONArray fallbacks = doc == null ? null : doc.optJSONArray("fallbacks");
        for (int i = 0; fallbacks != null && i < fallbacks.length(); i++) {
            JSONObject row = fallbacks.optJSONObject(i);
            if (row != null) rows.add(row);
        }
        return rows;
    }

    static synchronized int fallbackCount() {
        JSONArray fallbacks = doc == null ? null : doc.optJSONArray("fallbacks");
        return fallbacks == null ? 0 : fallbacks.length();
    }

    /** Catalogue snapshot date (ISO yyyy-MM-dd) from the data, or "". */
    static synchronized String catalogueDate() {
        return doc == null ? "" : doc.optString("date").trim();
    }

    /**
     * Honest bilingual link-check line from the catalogue's own
     * {@code linkCheck} block (two-pass HEAD/GET sweep, counts as
     * found before verified URL fixes), or "" when the block or its
     * date is missing/invalid — never a guessed freshness claim.
     * Blocked/unchecked rows are labelled on their cards and are
     * explicitly not proven dead.
     */
    static synchronized String linkCheckLine() {
        JSONObject check = doc == null ? null : doc.optJSONObject("linkCheck");
        if (check == null) return "";
        String date = check.optString("date").trim();
        if (epochDay(date) == null) return "";
        int live = check.optInt("live", -1);
        int rows = check.optInt("rows", -1);
        int blocked = check.optInt("blocked", -1);
        int unchecked = check.optInt("unchecked", -1);
        int dead = check.optInt("dead", -1);
        if (live < 0 || rows <= 0 || blocked < 0 || unchecked < 0
                || dead < 0) return "";
        return "Linkpr\u00fcfung " + date + ": " + live + "/" + rows
                + " Eintr\u00e4ge erreichbar, " + dead + " tot, "
                + blocked + " blockiert, " + unchecked
                + " ungepr\u00fcft (blockiert/ungepr\u00fcft ist nicht "
                + "als tot bewiesen; betroffene Karten sind markiert). "
                + "\u00b7 Link check " + date + ": " + live + "/" + rows
                + " entries reachable, " + dead + " dead, " + blocked
                + " blocked, " + unchecked + " unchecked (blocked/"
                + "unchecked is not proven dead; affected cards are "
                + "labelled).";
    }

    /**
     * Whole days from {@code dateIso} to {@code todayIso} (negative
     * when the catalogue date lies in the future), or null when either
     * date is missing or not a real calendar date. Pure arithmetic
     * (days-from-civil), so no API-level or timezone surprises.
     */
    static Long ageDays(String dateIso, String todayIso) {
        Long from = epochDay(dateIso);
        Long to = epochDay(todayIso);
        return from == null || to == null ? null : to - from;
    }

    private static Long epochDay(String iso) {
        if (iso == null) return null;
        String[] p = iso.trim().split("-");
        if (p.length != 3) return null;
        final int y, m, d;
        try {
            y = Integer.parseInt(p[0]);
            m = Integer.parseInt(p[1]);
            d = Integer.parseInt(p[2]);
        } catch (NumberFormatException e) {
            return null;
        }
        if (y < 1 || m < 1 || m > 12 || d < 1) return null;
        int[] monthDays = {31, isLeap(y) ? 29 : 28, 31, 30, 31, 30,
                31, 31, 30, 31, 30, 31};
        if (d > monthDays[m - 1]) return null;
        long yy = m <= 2 ? y - 1L : y;
        long era = Math.floorDiv(yy, 400);
        long yoe = yy - era * 400;
        long doy = (153 * ((m + 9) % 12) + 2) / 5 + d - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    private static boolean isLeap(int y) {
        return y % 4 == 0 && (y % 100 != 0 || y % 400 == 0);
    }

    /**
     * Honest bilingual catalogue-age line for the hub header. The
     * catalogue is a bundled snapshot, never live data: the line names
     * the date stored in the catalogue itself and its age today, and
     * says entries may be out of date. A missing/invalid date is
     * labelled unknown (never replaced by a guessed one) and a future
     * date is flagged as a clock problem instead of a negative age.
     */
    static String stalenessLine(String dateIso, String todayIso) {
        Long age = ageDays(dateIso, todayIso);
        if (age == null) {
            return "Katalogdatum unbekannt \u00b7 Catalogue date unknown: "
                    + "mitgelieferte Momentaufnahme ohne Datumsangabe, "
                    + "keine Live-Daten \u2014 Eintr\u00e4ge am Original "
                    + "pr\u00fcfen. Bundled snapshot with no stated date, "
                    + "not live data \u2014 check entries at the source.";
        }
        String date = dateIso.trim();
        if (age < 0) {
            return "Katalogstand " + date + " liegt in der Zukunft "
                    + "\u2014 Ger\u00e4teuhr pr\u00fcfen; keine "
                    + "Live-Daten, Eintr\u00e4ge am Original pr\u00fcfen. "
                    + "\u00b7 Catalogue dated " + date + " is in the "
                    + "future \u2014 check the device clock; not live "
                    + "data, check entries at the source.";
        }
        String ageDe = age == 0 ? "heute"
                : age == 1 ? "vor 1 Tag" : "vor " + age + " Tagen";
        String ageEn = age == 0 ? "today"
                : age == 1 ? "1 day old" : age + " days old";
        return "Katalogstand " + date + " (" + ageDe + "). "
                + "Mitgelieferte Momentaufnahme, keine Live-Daten \u2014 "
                + "Eintr\u00e4ge k\u00f6nnen veraltet sein, am Original "
                + "pr\u00fcfen. \u00b7 Catalogue dated " + date + " ("
                + ageEn + "). Bundled snapshot, not live data \u2014 "
                + "entries may be out of date, check at the source.";
    }
}
