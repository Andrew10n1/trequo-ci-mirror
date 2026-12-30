package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Catalogues wired for search under the owner's personal-use decision
 * (21 Dec 2026, see {@link PersonalUsePolicy}): OpenFootball CC0
 * (top-5, Egypt/Zamalek archive, World Cups 1930-2026, Euros),
 * OpenLigaDB ODbL (fresh German leagues), and Koora Now public pages
 * for fresh Egypt/CAF/Zamalek fixtures+scores (personal-use only:
 * facts only, robots-allowed pages only, modest TTL rate, on-device
 * cache, attribution + link back, never redistributed).
 * API-Football with the owner's own key is archive-only on its free
 * plan (verified 21 Dec 2026: seasons 2022-2024, 100/day; current
 * season blocked) — Koora personal fetch is the fresh route, labelled
 * delayed/provisional, never faked as official or live-verified.
 * Pure parsers + manifest; fetching/caching lives in the loader.
 */
final class OpenCatalogues {

    static final class Feed {
        final String id; final String label; final String url;
        final String sourceId; final boolean recent;
        Feed(String id, String label, String url, String sourceId, boolean recent) {
            this.id = id; this.label = label; this.url = url;
            this.sourceId = sourceId; this.recent = recent;
        }
    }

    private OpenCatalogues() {}

    static String seasonFolder(int startYear) {
        return startYear + "-" + String.format(Locale.ROOT, "%02d", (startYear + 1) % 100);
    }

    /** Current European season start year for a date (July boundary). */
    static int currentSeasonStart(int year, int month1to12) {
        return month1to12 >= 7 ? year : year - 1;
    }

    private static final String[][] TOP5 = {
            {"en.1", "Premier League"}, {"de.1", "Bundesliga"},
            {"es.1", "La Liga"}, {"it.1", "Serie A"}, {"fr.1", "Ligue 1"}};

    /** Feeds loaded on open/search: fresh top-5 + Bundesliga live-ish + WC/Euro latest. */
    static List<Feed> freshFeeds(int seasonStart) {
        List<Feed> out = new ArrayList<>();
        for (String[] l : TOP5) {
            out.add(new Feed("of-" + seasonStart + "-" + l[0],
                    l[1] + " " + seasonFolder(seasonStart),
                    "https://raw.githubusercontent.com/openfootball/football.json/master/"
                            + seasonFolder(seasonStart) + "/" + l[0] + ".json",
                    "openfootball", true));
        }
        out.add(egyptFeed(seasonStart, true));
        out.add(new Feed("oldb-bl1-" + seasonStart, "Bundesliga live-ish (OpenLigaDB)",
                "https://api.openligadb.de/getmatchdata/bl1/" + seasonStart,
                "openligadb", true));
        // D-04: UCL/UEL/DFB were allowlisted but never fetched. Verified live
        // 2026-12-22: ucl/2026 = 144 matches, dfb/2026 populated, uel empty
        // for 2026 but populated 2025 (empty feed contributes no rows).
        out.add(openLigaFeed("ucl", "Champions League", seasonStart, true));
        out.add(openLigaFeed("uel", "Europa League", seasonStart, true));
        out.add(openLigaFeed("dfb", "DFB-Pokal", seasonStart, true));
        // 2./3. Liga: allowlisted but never fetched before 24 Dec 2026.
        out.add(openLigaFeed("bl2", "2. Bundesliga", seasonStart, true));
        out.add(openLigaFeed("bl3", "3. Liga", seasonStart, true));
        out.add(worldCupFeed(2026));
        out.add(euroFeed(2024));
        out.addAll(kooraFeeds());
        return out;
    }

    /**
     * Koora Now personal-use feeds: only robots-allowed public pages
     * (Egypt league page + today page). Never /api/, /live/, /tab/ or
     * ?q= (robots-disallowed), never news/text/logos/line-ups — the
     * parser keeps fixture facts only. Recent TTL (15 min) is the
     * rate limit; ETag conditional fetch in the loader.
     */
    static List<Feed> kooraFeeds() {
        List<Feed> out = new ArrayList<>();
        out.add(new Feed("koora-egypt", "Egypt Premier League (Koora Now, personal)",
                "https://koora.now/en/matches/egypt-premier-league-552/",
                "koora", true));
        out.add(new Feed("koora-today", "Today matches (Koora Now, personal)",
                "https://koora.now/en/matches/today/", "koora", true));
        return out;
    }

    /** Robots/terms guard: only these public Koora paths may be fetched. */
    static boolean kooraUrlAllowed(String url) {
        if (url == null) return false;
        String u = url.toLowerCase(Locale.ROOT);
        if (!u.startsWith("https://koora.now/en/")) return false;
        return !u.contains("/api/") && !u.contains("/live/")
                && !u.contains("/tab/") && !u.contains("?q=")
                && !u.contains("/admin/") && !u.contains("/auth/")
                && !u.contains("/account/");
    }

    /** Archive feeds: top-5 + Egypt (Zamalek) for one season, WC/Euro by year. */
    static List<Feed> archiveFeeds(int seasonStart) {
        List<Feed> out = new ArrayList<>();
        for (String[] l : TOP5) {
            out.add(new Feed("of-" + seasonStart + "-" + l[0],
                    l[1] + " " + seasonFolder(seasonStart),
                    "https://raw.githubusercontent.com/openfootball/football.json/master/"
                            + seasonFolder(seasonStart) + "/" + l[0] + ".json",
                    "openfootball", false));
        }
        out.add(egyptFeed(seasonStart));
        return out;
    }

    static Feed egyptFeed(int seasonStart) {
        return egyptFeed(seasonStart, false);
    }

    /**
     * Egypt Premiership feed for one season. {@code recent=true} is the
     * current-season probe: refetched on the 15-minute TTL so a season
     * OpenFootball publishes later appears without an app update. An
     * unpublished season contributes no matches and is labelled as not
     * published yet; fresh Egypt meanwhile comes from the Koora
     * personal-use feed, labelled as such, never merged silently.
     */
    static Feed egyptFeed(int seasonStart, boolean recent) {
        return new Feed("of-" + seasonStart + "-eg.1",
                "Egypt Premiership " + seasonFolder(seasonStart) + " (Zamalek)",
                "https://raw.githubusercontent.com/openfootball/football.json/master/"
                        + seasonFolder(seasonStart) + "/eg.1.json",
                "openfootball", recent);
    }

    /** True for the current-season Egypt probe feed of {@code seasonStart}. */
    static boolean isEgyptCurrentFeed(Feed feed, int seasonStart) {
        return feed != null && feed.id.equals("of-" + seasonStart + "-eg.1");
    }

    /**
     * The honest CAF/fresh-Egypt route, shown wherever the archive is:
     * what is free, what is not, and the exact next step. Checked
     * 21 Dec 2026; rejected keyless options and reasons are recorded in
     * docs/data-sources-register.md.
     */
    /** Owner-supplied source (21 Dec 2026). Terms re-read that day:
     * no API/data licence and no scraping ban; IP in design/texts/logo.
     * Personal-use fetch of fixture facts from robots-allowed public
     * pages only, on-device, attributed, never redistributed. */
    static final String KOORA_NOW_URL = "https://koora.now/en/";
    static final String KOORA_NOW_LABEL =
            "Koora Now (koora.now) - fresh Zamalek / CAF / Egypt fixtures+scores "
            + "fetched for personal education/research only (public pages, "
            + "facts only, cached on this device, do not redistribute). "
            + "Data may be delayed; official sources remain final. "
            + "Open their page for line-ups, TV channels and full context.";

    /**
     * API-Football catalogue wired by exact ID (verified with the owner's
     * own key 21 Dec 2026; the key itself never ships in the app or repo).
     * Free plan: 100 requests/day and seasons 2022-2024 only — season 2024
     * returned Zamalek 45, CAF Champions League 148 and Egypt Premier
     * League 225 fixtures; the current 2026 season is blocked with a plan
     * error, so a free key is an archive route, not a fresh route.
     */
    static final String API_FOOTBALL_CATALOGUE =
            "API-Football (your own key in Settings, none ships with the app): "
            + "Zamalek SC team 1040, Egypt Premier League 233, CAF Champions "
            + "League 12, Africa Cup of Nations 6. Verified 21 Dec 2026: free "
            + "plan 100 requests/day, seasons 2022-2024 only (season 2024: "
            + "Zamalek 45 fixtures, CAF Champions League 148, Egypt Premier "
            + "League 225); current-season requests are blocked on the free "
            + "plan. Rows from this source are labelled API-Football with "
            + "their season — archive, never presented as fresh.";

    static final String CAF_EGYPT_GUIDANCE =
            "CAF + fresh Egypt (personal use): Koora Now public pages are fetched "
            + "for fresh Egypt/Zamalek/CAF fixtures+scores — facts only, cached "
            + "on this device, attributed, do not redistribute; data may be "
            + "delayed. Egypt/Zamalek archive is OpenFootball CC0, re-checked "
            + "every refresh. Your own API-Football key adds the 2022-2024 "
            + "archive (free plan 100/day, current season blocked, verified "
            + "21 Dec 2026). Official CAF/Egyptian FA pages stay reference "
            + "links. Scores/fixtures only from these routes — event data "
            + "still needs a labelled catalogue or import, or video-only. "
            + API_FOOTBALL_CATALOGUE;

    static Feed worldCupFeed(int year) {
        return new Feed("of-wc-" + year, "World Cup " + year,
                "https://raw.githubusercontent.com/openfootball/worldcup.json/master/"
                        + year + "/worldcup.json", "openfootball", year >= 2026);
    }

    static Feed euroFeed(int year) {
        return new Feed("of-euro-" + year, "Euro " + year,
                "https://raw.githubusercontent.com/openfootball/euro.json/master/"
                        + year + "/euro.json", "openfootball", false);
    }

    static final int[] WORLD_CUP_YEARS = {1930,1934,1938,1950,1954,1958,1962,1966,1970,
            1974,1978,1982,1986,1990,1994,1998,2002,2006,2010,2014,2018,2022,2026};
    static final int[] EURO_YEARS = {2020, 2024};

    static Feed openLigaFeed(String shortcut, String label, int seasonStart, boolean recent) {
        return new Feed("oldb-" + shortcut + "-" + seasonStart,
                label + " " + seasonFolder(seasonStart) + " (OpenLigaDB, provisional)",
                "https://api.openligadb.de/getmatchdata/" + shortcut + "/" + seasonStart,
                "openligadb", recent);
    }

    /** First 4-digit year (1872-2029, martj42 range) in a query, or -1. */
    static int queryYear(String query) {
        if (query == null) return -1;
        Matcher m = Pattern.compile("\\b(18[7-9]\\d|19\\d\\d|20[0-2]\\d)\\b").matcher(query);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /**
     * D-02 archive-on-demand: the extra feeds a year-bearing query needs,
     * fetched (and cached at archive TTL) only when asked. A league year Y
     * can sit in season Y-1/Y or Y/Y+1, so both season starts load; World
     * Cup / Euro years load that tournament; Champions League years load
     * the OpenLigaDB ucl season. Empty when the query names no year — the
     * base load already covers fresh + previous season, and the coverage
     * line says exactly that instead of claiming the whole archive.
     */
    static List<Feed> archiveFeedsForQuery(String query) {
        List<Feed> out = new ArrayList<>();
        int year = queryYear(query);
        if (year < 0) {
            // International ask, no year: recent martj42 CC0 slice.
            if (InternationalResults.wantsRecent(query)) {
                out.add(InternationalResults.recentFeed());
            }
            return out;
        }
        // That year's internationals (CC0): AFCON/qualifiers/friendlies.
        if (year >= 1872) out.add(InternationalResults.feed(year));
        // LANE2-MATCHES: no magic words. A year alone loads that
        // year's World Cup (if a WC year), Euro (if a Euro year),
        // Champions League seasons and (from 2010/11) league archive
        // seasons, so "Germany Argentina 2014" and "Liverpool Milan
        // 2005" route somewhere real. Empty feeds contribute no
        // rows; pre-2010 famous games come from FamousMatches.
        for (int y : WORLD_CUP_YEARS) if (y == year) out.add(worldCupFeed(year));
        if (year >= 1960 && year % 4 == 0) out.add(euroFeed(year));
        if (year >= 1956) {
            out.add(openLigaFeed("ucl", "Champions League", year - 1, false));
            out.add(openLigaFeed("ucl", "Champions League", year, false));
            out.add(openLigaFeed("uel", "Europa League", year - 1, false));
            out.add(openLigaFeed("dfb", "DFB-Pokal", year - 1, false));
            out.add(openLigaFeed("bl2", "2. Bundesliga", year - 1, false));
            out.add(openLigaFeed("bl3", "3. Liga", year - 1, false));
        }
        if (year >= 2010) {
            out.addAll(archiveFeeds(year - 1));
            out.addAll(archiveFeeds(year));
        }
        Map<String, Feed> byId = new LinkedHashMap<>();
        for (Feed f : out) byId.putIfAbsent(f.id, f);
        return new ArrayList<>(byId.values());
    }

    static final String COVERAGE_LINE =
            "Catalogues (auto-refresh on open/search): top-5 + Egypt/Zamalek fresh "
            + "and previous season, Champions League/Europa League/DFB-Pokal/"
            + "Bundesliga/2. Bundesliga/3. Liga near-live provisional "
            + "(OpenLigaDB ODbL), World Cup 2026 + 2022, Euro 2024 "
            + "+ 2020, fresh Egypt/CAF/Zamalek scores (Koora Now, personal-use only). "
            + "Older matches load on demand: put a year in the search (for example "
            + "\"Arsenal 2015\", \"World Cup 2014\", \"Egypt 2019\") and that "
            + "season/tournament plus that year's internationals (martj42 CC0: "
            + "AFCON, qualifiers, friendlies since 1872) are fetched and cached; "
            + "an international search without a year loads recent internationals. "
            + "Famous matches (top-5/UCL/World Cup/Zamalek classics) are in the "
            + "offline catalogue: search \"famous\" or \"Istanbul\". "
            + "API-Football 2022-2024 archive with your own key. Scores/fixtures only "
            + "here — event data from Wyscout/StatsBomb/11footy/import where "
            + "labelled. " + PersonalUsePolicy.LABEL;

    /** Parses an OpenFootball football.json / worldcup.json / euro.json body. */
    static List<IndexedMatch> parseOpenFootball(String body, String fallbackCompetition) {
        List<IndexedMatch> out = new ArrayList<>();
        if (body == null || body.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(body);
            String name = root.optString("name", fallbackCompetition);
            JSONArray matches = root.optJSONArray("matches");
            if (matches == null) return out;
            for (int i = 0; i < matches.length(); i++) {
                JSONObject m = matches.optJSONObject(i);
                if (m == null) continue;
                String home = m.optString("team1", ""), away = m.optString("team2", "");
                if (home.isEmpty() || away.isEmpty()) continue;
                Integer hs = null, as = null;
                Object score = m.opt("score");
                JSONArray ft = null;
                if (score instanceof JSONObject) ft = ((JSONObject) score).optJSONArray("ft");
                else if (score instanceof JSONArray) ft = (JSONArray) score;
                if (ft != null && ft.length() >= 2 && !ft.isNull(0) && !ft.isNull(1)) {
                    hs = ft.optInt(0); as = ft.optInt(1);
                }
                String stage = m.optString("round", "");
                String group = m.optString("group", "");
                if (!group.isEmpty()) stage = stage.isEmpty() ? group : stage + ", " + group;
                IndexedMatch im = new IndexedMatch(m.optString("date", ""), name, "",
                        stage, home, away, hs, as);
                im.addSource(new SourceAvailability("openfootball",
                        SourceAvailability.Kind.SCORES, true,
                        im.date + "|" + home + "|" + away, "",
                        hs == null ? "Fixture listed; score not recorded yet (CC0)"
                                : "Score recorded (CC0)"));
                out.add(im);
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    /** Parses OpenLigaDB getmatchdata JSON. Finished scores only; provisional labelled. */
    static List<IndexedMatch> parseOpenLigaDb(String body) {
        List<IndexedMatch> out = new ArrayList<>();
        if (body == null || body.trim().isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject m = arr.optJSONObject(i);
                if (m == null) continue;
                JSONObject t1 = m.optJSONObject("team1"), t2 = m.optJSONObject("team2");
                if (t1 == null || t2 == null) continue;
                String home = t1.optString("teamName", ""), away = t2.optString("teamName", "");
                if (home.isEmpty() || away.isEmpty()) continue;
                String dt = m.optString("matchDateTimeUTC", m.optString("matchDateTime", ""));
                String date = dt.length() >= 10 ? dt.substring(0, 10) : "";
                boolean finished = m.optBoolean("matchIsFinished", false);
                Integer hs = null, as = null;
                JSONArray results = m.optJSONArray("matchResults");
                if (results != null) {
                    for (int j = 0; j < results.length(); j++) {
                        JSONObject r = results.optJSONObject(j);
                        if (r != null && r.optInt("resultTypeID", 0) == 2) {
                            hs = r.optInt("pointsTeam1"); as = r.optInt("pointsTeam2");
                        }
                    }
                }
                JSONObject group = m.optJSONObject("group");
                IndexedMatch im = new IndexedMatch(date,
                        m.optString("leagueName", "Bundesliga"),
                        String.valueOf(m.optInt("leagueSeason", 0)),
                        group == null ? "" : group.optString("groupName", ""),
                        home, away, finished ? hs : null, finished ? as : null);
                im.addSource(new SourceAvailability("openligadb",
                        SourceAvailability.Kind.SCORES, true,
                        String.valueOf(m.optInt("matchID", 0)), "",
                        finished ? "Finished score (ODbL, attribution required)"
                                : "Not finished / provisional (ODbL)"));
                out.add(im);
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    /**
     * Parses a Koora Now public page into fixture facts only
     * (date, competition, round, teams, score) for personal use.
     * Two strategies, both facts-only: JSON-LD SportsEvent blocks when
     * present, otherwise the rendered text lines (team / status /
     * score-or-time / team) under date and round headings. News text,
     * logos, line-ups and statistics are never kept. A page that
     * yields nothing returns empty — never invented matches.
     *
     * @param referenceYear year for headings without a year (season
     *        pages span Aug-May; Jan-Jun headings belong to
     *        referenceYear+1 when referenceYear is the season start,
     *        handled by {@link #kooraYear}).
     */
    static List<IndexedMatch> parseKoora(String html, String fallbackCompetition,
                                        int referenceYear) {
        List<IndexedMatch> out = new ArrayList<>();
        if (html == null || html.trim().isEmpty()) return out;
        parseKooraJsonLd(html, fallbackCompetition, out);
        if (out.isEmpty()) parseKooraText(html, fallbackCompetition, referenceYear, out);
        // Dedupe by date+teams, keep first (JSON-LD before text); an
        // undated repeat (e.g. a "match to watch" block) of a dated
        // fixture is dropped.
        Map<String, IndexedMatch> byKey = new LinkedHashMap<>();
        java.util.Set<String> datedTeams = new java.util.HashSet<>();
        for (IndexedMatch m : out) {
            if (!m.date.isEmpty()) {
                datedTeams.add(IndexedMatch.teamKey(m.home) + "|"
                        + IndexedMatch.teamKey(m.away));
            }
        }
        for (IndexedMatch m : out) {
            String teams = IndexedMatch.teamKey(m.home) + "|"
                    + IndexedMatch.teamKey(m.away);
            if (m.date.isEmpty() && datedTeams.contains(teams)) continue;
            byKey.putIfAbsent(m.date + "|" + teams, m);
        }
        return new ArrayList<>(byKey.values());
    }

    private static void addKoora(List<IndexedMatch> out, String date, String competition,
                                 String stage, String home, String away,
                                 Integer hs, Integer as, String ref, String url) {
        if (home == null || away == null) return;
        home = home.replaceAll("\\s+", " ").trim();
        away = away.replaceAll("\\s+", " ").trim();
        if (home.isEmpty() || away.isEmpty() || home.equalsIgnoreCase(away)) return;
        IndexedMatch im = new IndexedMatch(date == null ? "" : date,
                competition == null || competition.isEmpty() ? "Egypt / CAF (Koora Now)" : competition,
                "", stage == null ? "" : stage, home, away, hs, as);
        im.addSource(new SourceAvailability("koora", SourceAvailability.Kind.SCORES, true,
                ref == null || ref.isEmpty() ? im.date + "|" + home + "|" + away : ref,
                url == null ? KOORA_NOW_URL : url,
                (hs == null ? "Fixture listed; score not recorded yet. "
                        : "Score recorded (may be delayed). ")
                        + "Koora Now personal-use only, do not redistribute."));
        out.add(im);
    }

    private static final Pattern JSON_LD = Pattern.compile(
            "(?is)<script[^>]*type\\s*=\\s*\"application/ld\\+json\"[^>]*>(.*?)</script>");

    private static void parseKooraJsonLd(String html, String fallbackCompetition,
                                         List<IndexedMatch> out) {
        Matcher m = JSON_LD.matcher(html);
        while (m.find()) {
            try {
                collectSportsEvents(new org.json.JSONTokener(m.group(1).trim()).nextValue(),
                        fallbackCompetition, out);
            } catch (Exception ignored) {
                // A malformed block never blocks the text fallback.
            }
        }
    }

    private static void collectSportsEvents(Object node, String fallbackCompetition,
                                            List<IndexedMatch> out) {
        if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) {
                collectSportsEvents(a.opt(i), fallbackCompetition, out);
            }
            return;
        }
        if (!(node instanceof JSONObject)) return;
        JSONObject o = (JSONObject) node;
        String home = teamName(o.opt("homeTeam"));
        String away = teamName(o.opt("awayTeam"));
        if (!home.isEmpty() && !away.isEmpty()) {
            String start = o.optString("startDate", "");
            String date = start.length() >= 10 ? start.substring(0, 10) : "";
            String comp = fallbackCompetition;
            Object superEvent = o.opt("superEvent");
            if (superEvent instanceof JSONObject) {
                String n = ((JSONObject) superEvent).optString("name", "");
                if (!n.isEmpty()) comp = n;
            }
            Integer hs = scoreOf(o, "homeScore"), as = scoreOf(o, "awayScore");
            addKoora(out, date, comp, o.optString("description", "").length() > 40
                            ? "" : o.optString("description", ""),
                    home, away, hs, as, o.optString("@id", ""), o.optString("url", ""));
        }
        JSONArray graph = o.optJSONArray("@graph");
        if (graph != null) collectSportsEvents(graph, fallbackCompetition, out);
        JSONArray items = o.optJSONArray("itemListElement");
        if (items != null) collectSportsEvents(items, fallbackCompetition, out);
    }

    private static String teamName(Object v) {
        if (v instanceof JSONObject) return ((JSONObject) v).optString("name", "");
        return v instanceof String ? (String) v : "";
    }

    private static Integer scoreOf(JSONObject o, String key) {
        if (!o.has(key) || o.isNull(key)) return null;
        try { return Integer.valueOf(o.optString(key, "").trim()); }
        catch (Exception e) { return null; }
    }

    private static final Pattern TAG = Pattern.compile("(?s)<[^>]+>");
    private static final Pattern SCRIPT_STYLE = Pattern.compile(
            "(?is)<(script|style|noscript)[^>]*>.*?</\\1>");
    private static final Pattern DATE_HEADING = Pattern.compile(
            "(?i)^(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\s+"
                    + "(\\d{1,2})\\s+(january|february|march|april|may|june|july|"
                    + "august|september|october|november|december)(?:\\s+(\\d{4}))?$");
    private static final Pattern TIME_LINE = Pattern.compile(
            "(?i)^(\\d{1,2}:\\d{2}\\s*(am|pm)?)(?:\\s+(\\d{1,2}))?$");
    private static final String[] MONTHS = {"january","february","march","april","may",
            "june","july","august","september","october","november","december"};

    /** Season pages: Aug-Dec belong to referenceYear, Jan-Jul to +1. */
    static int kooraYear(int month1to12, int referenceYear) {
        return month1to12 >= 8 ? referenceYear : referenceYear + 1;
    }

    private static void parseKooraText(String html, String fallbackCompetition,
                                       int referenceYear, List<IndexedMatch> out) {
        String text = SCRIPT_STYLE.matcher(html).replaceAll("\n");
        text = text.replaceAll("(?i)</(p|div|li|tr|h[1-6]|section|article)>", "\n");
        text = text.replaceAll("(?i)<br[^>]*>", "\n");
        text = TAG.matcher(text).replaceAll("\n");
        text = decodeEntities(text);
        List<String> lines = new ArrayList<>();
        for (String raw : text.split("\\R")) {
            String line = raw.replaceAll("\\s+", " ").trim();
            // Strip logo alt-text artefacts like "Zamalek SC logo".
            if (line.toLowerCase(Locale.ROOT).endsWith(" logo")) {
                line = line.substring(0, line.length() - 5).trim();
            }
            if (!line.isEmpty()) lines.add(line);
        }
        String date = "";
        String stage = "";
        for (int i = 0; i + 3 < lines.size(); i++) {
            String line = lines.get(i);
            Matcher dm = DATE_HEADING.matcher(line);
            if (dm.matches()) {
                int day = Integer.parseInt(dm.group(2));
                int month = 1;
                for (int k = 0; k < MONTHS.length; k++) {
                    if (MONTHS[k].equals(dm.group(3).toLowerCase(Locale.ROOT))) month = k + 1;
                }
                int year = dm.group(4) != null ? Integer.parseInt(dm.group(4))
                        : kooraYear(month, referenceYear);
                date = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, day);
                continue;
            }
            if (line.matches("(?i)round\\s+\\d+.*")) { stage = line; continue; }
            String status = lines.get(i + 1);
            boolean finished = status.equalsIgnoreCase("Full-time")
                    || status.equalsIgnoreCase("Finished");
            boolean upcoming = status.equalsIgnoreCase("Not started")
                    || status.equalsIgnoreCase("Scheduled");
            boolean live = status.toLowerCase(Locale.ROOT).startsWith("live")
                    || status.matches("\\d{1,3}'");
            if (!finished && !upcoming && !live) continue;
            // Layout: home / status / [homeScore] / time [awayScore] / away
            // Rendered text collapses to: home, status, "1", "8:00 PM 0", away
            // or home, status, "8:00 PM", away for upcoming.
            String third = lines.get(i + 2);
            String fourth = lines.get(i + 3);
            Integer hs = null, as = null;
            String away;
            int consumed;
            Matcher tm = TIME_LINE.matcher(fourth);
            if (third.matches("\\d{1,2}") && tm.matches()) {
                hs = Integer.valueOf(third);
                as = tm.group(3) == null ? null : Integer.valueOf(tm.group(3));
                if (i + 4 >= lines.size()) break;
                away = lines.get(i + 4);
                consumed = 4;
            } else if (TIME_LINE.matcher(third).matches()) {
                away = fourth;
                consumed = 3;
            } else {
                continue;
            }
            if (isKooraChrome(line) || isKooraChrome(away)) continue;
            addKoora(out, date, fallbackCompetition, stage, line, away,
                    finished || live ? hs : null, finished || live ? as : null, "", "");
            i += consumed;
        }
    }

    private static boolean isKooraChrome(String s) {
        String l = s.toLowerCase(Locale.ROOT);
        return l.length() > 60 || l.contains("match page") || l.contains("upcoming")
                || l.contains("recent results") || l.contains("earlier results")
                || l.contains("faq") || l.contains("full-time")
                || l.contains("not started");
    }

    private static String decodeEntities(String s) {
        return s.replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&apos;", "'")
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&nbsp;", " ");
    }

    static FixtureSearch.Fixture toFixture(IndexedMatch m) {
        FixtureSearch.Fixture f = new FixtureSearch.Fixture();
        f.source = m.sources().isEmpty() ? "openfootball" : m.sources().get(0).sourceId;
        f.homeTeam = m.home; f.awayTeam = m.away;
        f.competition = m.competition; f.season = m.season; f.stage = m.stage;
        f.date = m.date; f.homeScore = m.homeScore; f.awayScore = m.awayScore;
        f.finished = m.homeScore != null && m.awayScore != null;
        return f;
    }
}
