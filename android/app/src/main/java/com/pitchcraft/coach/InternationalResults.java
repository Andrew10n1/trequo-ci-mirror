package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * martj42 international results (CC0 1.0), wired 24 Dec 2026: every
 * men's full international since 1872 (50,000+ rows: date, home_team,
 * away_team, home_score, away_score, tournament, city, country,
 * neutral) from the public results.csv. This closes the Egypt /
 * AFCON / World Cup / Euro archive gap the OpenFootball catalogues
 * cannot cover (they hold club leagues + WC/Euro finals tournaments
 * only, no qualifiers, no AFCON, no friendlies).
 *
 * <p>The full CSV is several MB, so it is never cached whole in
 * SharedPreferences and never loaded on a plain catalogue open: it
 * loads on demand for a year-bearing or international query, and
 * only that year's slice (or the two most recent years) is kept in
 * the on-device cache. Scores include extra time, exclude penalty
 * shoot-outs (source definition); a blank score is a listed fixture,
 * never 0-0. Pure logic, no Android.
 */
final class InternationalResults {

    static final String CSV_URL =
            "https://raw.githubusercontent.com/martj42/international_results/master/results.csv";
    static final String ATTRIBUTION =
            "International results: martj42, CC0 1.0";

    private InternationalResults() {}

    /** Feed for one calendar year of internationals (archive TTL). */
    static OpenCatalogues.Feed feed(int year) {
        return new OpenCatalogues.Feed("martj42-" + year,
                "Internationals " + year + " (martj42, CC0)",
                CSV_URL, "martj42", false);
    }

    /** Feed for the two most recent years in the file (recent TTL). */
    static OpenCatalogues.Feed recentFeed() {
        return new OpenCatalogues.Feed("martj42-recent",
                "Recent internationals (martj42, CC0)",
                CSV_URL, "martj42", true);
    }

    /** Year encoded in a martj42 feed id, or 0 for the recent feed. */
    static int feedYear(OpenCatalogues.Feed feed) {
        if (feed == null || !"martj42".equals(feed.sourceId)) return -1;
        String tail = feed.id.substring("martj42-".length());
        try {
            return Integer.parseInt(tail);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * True when a query asks for internationals without naming a year
     * (Egypt/Zamalek are club-vs-country ambiguous, so only explicit
     * international words route here; a year always routes via
     * {@link #feed(int)} from the archive-on-demand path).
     */
    static boolean wantsRecent(String query) {
        if (query == null) return false;
        String q = " " + query.toLowerCase(Locale.ROOT) + " ";
        return q.contains(" international") || q.contains(" afcon")
                || q.contains(" africa cup") || q.contains(" world cup")
                || q.contains(" qualifi") || q.contains(" friendly")
                || q.contains(" friendlies") || q.contains(" nations league")
                || q.contains(" euro ") || q.contains(" euros");
    }

    /**
     * The cacheable slice of the full CSV for a feed: header plus the
     * rows of {@code year} (year &gt; 0), or header plus the two most
     * recent years present (year == 0). Keeping only the slice bounds
     * the SharedPreferences cache to roughly a thousand rows instead
     * of the whole 50,000-row file.
     */
    static String sliceForCache(String csv, int year) {
        if (csv == null || csv.isEmpty()) return "";
        String[] lines = csv.split("\\R");
        if (lines.length == 0) return "";
        int minYear = year;
        if (year <= 0) {
            int max = 0;
            for (String line : lines) {
                int y = rowYear(line);
                if (y > max) max = y;
            }
            if (max == 0) return "";
            minYear = max - 1;
        }
        StringBuilder out = new StringBuilder(lines[0]);
        for (int i = 1; i < lines.length; i++) {
            int y = rowYear(lines[i]);
            boolean keep = year > 0 ? y == year : y >= minYear;
            if (keep) out.append('\n').append(lines[i]);
        }
        return out.toString();
    }

    private static int rowYear(String line) {
        if (line == null || line.length() < 4) return 0;
        try {
            return Integer.parseInt(line.substring(0, 4));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Parses a (sliced or full) results.csv body into indexed matches. */
    static List<IndexedMatch> parse(String csv) {
        List<IndexedMatch> out = new ArrayList<>();
        if (csv == null || csv.trim().isEmpty()) return out;
        String[] lines = csv.split("\\R");
        for (int i = 1; i < lines.length; i++) {
            List<String> f = splitCsv(lines[i]);
            if (f.size() < 6) continue;
            String date = f.get(0).trim();
            String home = f.get(1).trim(), away = f.get(2).trim();
            if (date.length() < 10 || home.isEmpty() || away.isEmpty()) continue;
            Integer hs = score(f.get(3)), as = score(f.get(4));
            String tournament = f.get(5).trim();
            String city = f.size() > 6 ? f.get(6).trim() : "";
            boolean neutral = f.size() > 8
                    && "TRUE".equalsIgnoreCase(f.get(8).trim());
            String stage = city.isEmpty() ? "" : city;
            if (neutral) stage = stage.isEmpty() ? "neutral venue"
                    : stage + ", neutral venue";
            IndexedMatch im = new IndexedMatch(date,
                    tournament.isEmpty() ? "International" : tournament,
                    date.substring(0, 4), stage, home, away, hs, as);
            im.addSource(new SourceAvailability("martj42",
                    SourceAvailability.Kind.SCORES, true,
                    date + "|" + home + "|" + away,
                    "https://github.com/martj42/international_results",
                    (hs == null
                            ? "Fixture listed; score not recorded yet. "
                            : "Result recorded (extra time included, "
                                    + "shoot-out excluded). ")
                            + ATTRIBUTION + "."));
            out.add(im);
        }
        return out;
    }

    private static Integer score(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty() || "NA".equalsIgnoreCase(s)) return null;
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** CSV split honouring double-quoted fields with embedded commas. */
    static List<String> splitCsv(String line) {
        List<String> out = new ArrayList<>();
        if (line == null) return out;
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }
}
