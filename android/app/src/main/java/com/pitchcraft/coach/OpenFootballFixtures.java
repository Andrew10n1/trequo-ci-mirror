package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses OpenFootball fixture files (CC0 1.0) into index entries (match search, 16 Dec 2026).
 *
 * <p>Format, as in openfootball/champions-league (checked live 16 Dec 2026): a {@code = Title}
 * line, {@code ▪ Stage} or {@code » Stage} lines, date lines such as {@code  Tue Sep 18 2018}
 * (the year may be left out after the first date), and match lines such as
 * {@code 21:00  AS Monaco (FRA)  v Atlético Madrid (ESP)  1-2 (1-2)}. A line may hold two
 * matches in columns; a match line without a time is still a match. Unplayed matches have no
 * score. Country codes in brackets are removed from team names.
 *
 * <p>Pure Java; no network.
 */
final class OpenFootballFixtures {

    static final String SOURCE_ID = "openfootball";

    private static final Pattern TITLE = Pattern.compile("^=\\s*(.+?)\\s*$");
    private static final Pattern SEASON_RANGE = Pattern.compile("(\\d{4})\\s*/\\s*(\\d{2,4})");
    private static final Pattern SEASON_YEAR = Pattern.compile("\\b((?:19|20)\\d{2})\\b");
    private static final Pattern STAGE = Pattern.compile("^[▪»]\\s*(.+?)\\s*$");
    private static final Pattern DATE = Pattern.compile(
            "^\\s*(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun)\\s+([A-Z][a-z]{2})\\s+(\\d{1,2})(?:\\s+(\\d{4}))?\\s*$");
    private static final Pattern MATCH = Pattern.compile(
            "^\\s+(?:\\d{1,2}:\\d{2}\\s+)?(.+?)\\s+v\\s+(.+?)(?:\\s+(\\d+)-(\\d+))?(?:\\s+\\(\\d+-\\d+\\))?(?:\\s+(?:aet|pen\\.?))?\\s*$");
    private static final Pattern COUNTRY = Pattern.compile("\\s*\\([A-Z]{2,3}\\)\\s*$");
    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    private OpenFootballFixtures() {
    }

    /** Parses one fixture file. Never throws: unreadable lines are skipped. */
    static List<IndexedMatch> parse(String text) {
        List<IndexedMatch> out = new ArrayList<>();
        if (text == null) return out;
        String competition = "";
        String season = "";
        String stage = "";
        String date = "";
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.replace("", "");
            if (line.trim().isEmpty() || line.startsWith("#")) continue;
            Matcher title = TITLE.matcher(line);
            if (title.matches()) {
                String t = title.group(1);
                season = seasonOf(t);
                competition = t.replaceAll("\\s*\\d{4}\\s*/\\s*\\d{2,4}\\s*$", "")
                        .replaceAll("\\s*\\b(?:19|20)\\d{2}\\s*$", "").trim();
                continue;
            }
            Matcher stageLine = STAGE.matcher(line.trim());
            if (stageLine.matches() && !line.startsWith(" ")) {
                stage = stageLine.group(1);
                continue;
            }
            Matcher dateLine = DATE.matcher(line);
            if (dateLine.matches()) {
                date = isoDate(dateLine.group(1), dateLine.group(2), dateLine.group(3), season);
                continue;
            }
            Matcher m = MATCH.matcher(line);
            if (m.matches() && !date.isEmpty()) {
                Integer hs = m.group(3) == null ? null : Integer.valueOf(m.group(3));
                Integer as = m.group(4) == null ? null : Integer.valueOf(m.group(4));
                IndexedMatch fixture = new IndexedMatch(date, competition, season, stage,
                        COUNTRY.matcher(m.group(1)).replaceAll(""),
                        COUNTRY.matcher(m.group(2)).replaceAll(""), hs, as);
                fixture.addSource(new SourceAvailability(SOURCE_ID, SourceAvailability.Kind.SCORES,
                        hs != null, "", "https://github.com/openfootball/champions-league",
                        hs != null ? "Fixture and score, CC0" : "Fixture only, no score yet"));
                out.add(fixture);
            }
        }
        return out;
    }

    /** Season label from a title: "2018/19", or "2018" for a single-year competition. */
    static String seasonOf(String title) {
        Matcher range = SEASON_RANGE.matcher(title);
        if (range.find()) return IndexedMatch.normaliseSeason(range.group());
        Matcher year = SEASON_YEAR.matcher(title);
        return year.find() ? year.group(1) : "";
    }

    /**
     * ISO date from "Sep 18" (+ optional year). With no year, the season decides it: months
     * July to December fall in the first year of "2018/19", January to June in the second. A
     * single-year season uses that year. With neither, the date is left blank.
     */
    static String isoDate(String mon, String day, String explicitYear, String season) {
        int month = -1;
        for (int i = 0; i < MONTHS.length; i++) {
            if (MONTHS[i].equalsIgnoreCase(mon)) month = i + 1;
        }
        if (month < 0) return "";
        int dayNum = Integer.parseInt(day);
        if (dayNum < 1 || dayNum > 31) return "";
        int year;
        if (explicitYear != null) {
            year = Integer.parseInt(explicitYear);
        } else if (season.matches("\\d{4}/\\d{2}")) {
            int first = Integer.parseInt(season.substring(0, 4));
            year = month >= 7 ? first : first + 1;
        } else if (season.matches("\\d{4}")) {
            year = Integer.parseInt(season);
        } else {
            return "";
        }
        // Lane C: a source line like "Feb 31" must not become a date.
        int maxDay = month == 2
                ? (((year % 4 == 0 && year % 100 != 0) || year % 400 == 0)
                        ? 29 : 28)
                : (month == 4 || month == 6 || month == 9 || month == 11)
                        ? 30 : 31;
        if (dayNum > maxDay) return "";
        return String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, dayNum);
    }
}
