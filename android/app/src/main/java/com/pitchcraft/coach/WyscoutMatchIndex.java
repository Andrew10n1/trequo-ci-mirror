package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Importer for the Wyscout open-data match files (CC BY 4.0, Pappalardo et al.; match
 * search, 16 Dec 2026). Each file, such as {@code matches_England.json}, is an array of
 * matches. The file name gives the competition, so it is passed in with the JSON.
 *
 * <p>Fields used, as checked live against the figshare matches file on 16 Dec 2026: {@code
 * wyId}, {@code label} ("Home - Away, 1 - 2"), {@code dateutc} ("2018-05-13 14:00:00"),
 * {@code gameweek}, {@code status} and {@code competitionId}. Only the index is built here; the
 * event files are imported separately by {@link WyscoutAdapter}.
 *
 * <p>Pure Java apart from org.json, which the unit tests also use.
 */
final class WyscoutMatchIndex {

    static final String SOURCE_ID = "wyscout";

    /**
     * D-06 index source, verified live 2026-12-22 via figshare API
     * (article 7770422 "Matches", collection 4415000): matches.zip
     * 645,097 bytes holding the seven matches_*.json files (1,941 matches,
     * CC BY 4.0, cite Pappalardo et al. + DOI 10.6084/m9.figshare.c.4415000).
     */
    static final String INDEX_ZIP_URL =
            "https://ndownloader.figshare.com/files/14464622";
    static final String[] INDEX_FILES = {
            "matches_England.json", "matches_Spain.json", "matches_Germany.json",
            "matches_Italy.json", "matches_France.json", "matches_World_Cup.json",
            "matches_European_Championship.json"};

    private static final Pattern SCORE = Pattern.compile(",\\s*(\\d+)\\s*-\\s*(\\d+)\\s*$");

    private WyscoutMatchIndex() {
    }

    /**
     * Competition name for a Wyscout file name such as "matches_England.json". Unknown names
     * fall back to the file's own words.
     */
    static String competitionFor(String fileName) {
        String stem = fileName == null ? "" : fileName.replaceAll("^.*[/\\\\]", "")
                .replaceAll("^matches_", "").replaceAll("\\.json$", "");
        switch (stem) {
            case "England": return "Premier League";
            case "Spain": return "La Liga";
            case "Germany": return "Bundesliga";
            case "Italy": return "Serie A";
            case "France": return "Ligue 1";
            case "World_Cup": return "FIFA World Cup";
            case "European_Championship": return "UEFA European Championship";
            default: return stem.replace('_', ' ');
        }
    }

    /** Parses one matches file. Entries without an id or a readable label are skipped. */
    static List<IndexedMatch> parse(String json, String fileName) {
        List<IndexedMatch> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        String competition = competitionFor(fileName);
        boolean singleYear = competition.contains("World Cup") || competition.contains("European");
        try {
            JSONArray arr = new JSONArray(json.trim());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                IndexedMatch m = parseOne(o, competition, singleYear);
                if (m != null) out.add(m);
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    private static IndexedMatch parseOne(JSONObject o, String competition, boolean singleYear) {
        long wyId = o.optLong("wyId", 0);
        String label = o.optString("label", "");
        String dateUtc = o.optString("dateutc", "");
        if (wyId == 0 || label.isEmpty() || !dateUtc.matches("\\d{4}-\\d{2}-\\d{2}.*")) return null;
        String date = dateUtc.substring(0, 10);
        Matcher sc = SCORE.matcher(label);
        String teams = label;
        Integer hs = null;
        Integer as = null;
        if (sc.find()) {
            teams = label.substring(0, sc.start());
            if ("Played".equalsIgnoreCase(o.optString("status", "Played"))) {
                hs = Integer.valueOf(sc.group(1));
                as = Integer.valueOf(sc.group(2));
            }
        }
        int sep = teams.indexOf(" - ");
        if (sep <= 0 || sep + 3 >= teams.length()) return null;
        String home = teams.substring(0, sep).trim();
        String away = teams.substring(sep + 3).trim();
        if (home.isEmpty() || away.isEmpty()) return null;
        String season = singleYear ? date.substring(0, 4) : leagueSeason(date);
        int gameweek = o.optInt("gameweek", 0);
        String stage = !singleYear && gameweek > 0 ? "Matchweek " + gameweek : "";
        IndexedMatch m = new IndexedMatch(date, competition, season, stage, home, away, hs, as);
        m.addSource(new SourceAvailability(SOURCE_ID, SourceAvailability.Kind.EVENTS, true,
                String.valueOf(wyId), "",
                "Open event data, CC BY 4.0 (Pappalardo et al.). Not on this "
                        + "device yet — open the match to import its events on pick"));
        return m;
    }

    /** "2017/18" for a date from July to June, the way a league season runs. */
    static String leagueSeason(String isoDate) {
        int year = Integer.parseInt(isoDate.substring(0, 4));
        int month = Integer.parseInt(isoDate.substring(5, 7));
        int first = month >= 7 ? year : year - 1;
        return first + "/" + String.format(Locale.ROOT, "%02d", (first + 1) % 100);
    }
}
