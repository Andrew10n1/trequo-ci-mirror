package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * LANE2-MATCHES: the famous-matches catalogue (owner scope 2026-12-22:
 * top-5 recent + most famous, UCL, World Cups, Zamalek). One offline,
 * searchable list merging what used to be three buried lists — the
 * Match Library guided missions (StatsBomb events, import on pick),
 * the Wyscout classics shortlist (CC BY 4.0 events, import on pick,
 * entries copied from assets/wyscout-shortlist.json, read from the
 * mirror index 5 Dec 2026) and the curated study videos (official
 * YouTube links from assets/study-matches.json) — plus curated
 * score-only classics for the top-5 leagues, UCL, World Cups,
 * Zamalek/CAF and AFCON that no feed reaches (pre-2010 league games,
 * famous CAF finals). Score-only entries carry fixture facts only under the
 * Wikipedia CC BY-SA register entry and say so; picking one lands on
 * the same guided video-only / official-clip / import next steps as
 * any catalogue pick — never a dead end, never invented event data.
 * Every entry answers to "famous" / "classic" plus its own aliases
 * ("Istanbul", "Remontada", "93:20", "Maracanazo", "Cairo derby").
 * Pure Java; fresh instances per call because MatchIndex merges by
 * mutating the first record of a fixture.
 */
final class FamousMatches {

    static final String COVERAGE =
            "Famous matches (offline catalogue): guided missions and "
            + "Wyscout classics with importable event data, curated "
            + "official videos, and score-only classics for top-5, "
            + "Champions League, World Cups, Zamalek/CAF and AFCON. "
            + "Score-only means fixture facts only — next step is "
            + "guided video-only analysis, official clip search, or "
            + "importing data/your clip. Search \"famous\" or a name "
            + "like Istanbul, Remontada, Maracanazo.";

    private FamousMatches() {}

    static List<IndexedMatch> all() {
        List<IndexedMatch> out = new ArrayList<>();
        // Match Library missions: StatsBomb events, fetched on pick.
        for (MatchLibrary.Entry e : MatchLibrary.all()) {
            IndexedMatch m = new IndexedMatch(e.date, e.competition, e.season,
                    e.stage, e.homeTeam, e.awayTeam, e.homeScore, e.awayScore);
            m.addSource(new SourceAvailability("statsbomb",
                    SourceAvailability.Kind.EVENTS, true,
                    String.valueOf(e.matchId), "https://github.com/hudl/open-data",
                    "Famous match, guided mission. " + e.why + " Watch: " + e.watch
                            + " Event data imports on pick (StatsBomb personal "
                            + "research, attribution, no redistribution)."));
            m.addSearchAliases("famous classic mission " + aliasFor(e.homeTeam, e.awayTeam, e.date));
            out.add(m);
        }
        wyscoutClassics(out);
        studyVideos(out);
        curatedClassics(out);
        return out;
    }

    private static String aliasFor(String home, String away, String date) {
        if ("2005-05-25".equals(date)) return "istanbul comeback final";
        if ("2022-12-18".equals(date)) return "world cup final qatar messi mbappe";
        if ("2011-05-28".equals(date)) return "wembley guardiola final";
        return "";
    }

    /** Wyscout shortlist (assets/wyscout-shortlist.json): CC BY 4.0 events. */
    private static void wyscoutClassics(List<IndexedMatch> out) {
        wyscout(out, "2018-01-14", "Premier League", "2017/18", "Liverpool",
                "Manchester City", 4, 3, "2499943",
                "the game that ended City's unbeaten run; gegenpressing at full volume",
                "klopp guardiola");
        wyscout(out, "2018-07-15", "FIFA World Cup", "2018", "France", "Croatia",
                4, 2, "2058017", "World Cup final 2018 in Moscow", "final mbappe");
        wyscout(out, "2018-06-30", "FIFA World Cup", "2018", "France", "Argentina",
                4, 3, "2058003", "best game of Russia 2018", "mbappe round of 16");
        wyscout(out, "2018-07-10", "FIFA World Cup", "2018", "France", "Belgium",
                1, 0, "2058014", "semi-final decided by Umtiti's header", "semi final");
        wyscout(out, "2018-07-11", "FIFA World Cup", "2018", "Croatia", "England",
                2, 1, "2058015", "Mandzukic sends Croatia to Moscow (a.e.t.)", "semi final");
        wyscout(out, "2018-07-06", "FIFA World Cup", "2018", "Brazil", "Belgium",
                1, 2, "2058011", "De Bruyne counter-attacking masterclass in Kazan",
                "quarter final");
        wyscout(out, "2016-07-10", "UEFA Euro", "2016", "Portugal", "France",
                1, 0, "1694440", "Euro 2016 final, Eder extra-time winner", "final ronaldo");
        wyscout(out, "2016-07-07", "UEFA Euro", "2016", "Germany", "France",
                0, 2, "1694439", "Griezmann brace ends Germany's Euro in Marseille",
                "semi final");
        wyscout(out, "2017-12-23", "La Liga", "2017/18", "Real Madrid", "Barcelona",
                0, 3, "2565711", "El Clasico at the Bernabeu, Messi masterclass", "clasico");
        wyscout(out, "2018-05-06", "La Liga", "2017/18", "Barcelona", "Real Madrid",
                2, 2, "2565907", "ten-man Barca hold on; Messi vs Ronaldo in La Liga",
                "clasico");
        wyscout(out, "2018-03-31", "Bundesliga", "2017/18", "Bayern München",
                "Borussia Dortmund", 6, 0, "2516982",
                "Der Klassiker, Lewandowski hat-trick against his old club", "klassiker");
        wyscout(out, "2018-04-22", "Serie A", "2017/18", "Juventus", "Napoli",
                0, 1, "2576295", "Scudetto decider, Koulibaly 90th-minute header", "title");
    }

    private static void wyscout(List<IndexedMatch> out, String date, String comp,
            String season, String home, String away, int hs, int as, String wyId,
            String why, String aliases) {
        IndexedMatch m = new IndexedMatch(date, comp, season, "", home, away, hs, as);
        m.addSource(new SourceAvailability("wyscout", SourceAvailability.Kind.EVENTS,
                true, wyId, "",
                "Famous match (Wyscout classics): " + why
                        + ". Event data imports on pick (CC BY 4.0)."));
        m.addSearchAliases("famous classic wyscout " + aliases);
        out.add(m);
    }

    /** Curated official videos (assets/study-matches.json, verified ids). */
    private static void studyVideos(List<IndexedMatch> out) {
        video(out, "2022-12-18", "FIFA World Cup", "2022", "Final", "Argentina",
                "France", 3, 3, "RgqKdplLIk4", "FIFA", "final qatar");
        video(out, "2014-07-13", "FIFA World Cup", "2014", "Final", "Germany",
                "Argentina", 1, 0, "-YbZsM26GDI", "FIFA", "final gotze maracana");
        video(out, "2010-07-11", "FIFA World Cup", "2010", "Final", "Netherlands",
                "Spain", 0, 1, "7fOG8j_ncWY", "FIFA", "final iniesta");
        video(out, "2018-07-15", "FIFA World Cup", "2018", "Final", "France",
                "Croatia", 4, 2, "7Fau-IwbuJc", "FIFA", "final moscow");
        video(out, "2022-12-09", "FIFA World Cup", "2022", "Quarter-final", "Brazil",
                "Croatia", 1, 1, "HxBqMbI5kqQ", "FIFA", "neymar penalties");
        video(out, "2026-03-11", "Champions League", "2025/26", "Round of 16",
                "Bayer Leverkusen", "Arsenal", null, null, "KjOhEfxg8bk", "Arsenal",
                "highlights");
    }

    private static void video(List<IndexedMatch> out, String date, String comp,
            String season, String stage, String home, String away, Integer hs,
            Integer as, String youtubeId, String channel, String aliases) {
        IndexedMatch m = new IndexedMatch(date, comp, season, stage, home, away, hs, as);
        m.addSource(new SourceAvailability("youtube", SourceAvailability.Kind.LINK,
                true, youtubeId, "https://www.youtube.com/watch?v=" + youtubeId,
                "Famous match, curated official video (" + channel
                        + " on YouTube). Opens/embeds via the official player only."));
        m.addSearchAliases("famous classic video " + aliases);
        out.add(m);
    }

    /**
     * Score-only classics no feed reaches. Fixture facts only; the
     * pick screen's guided/clip/import next steps do the rest.
     */
    private static void curatedClassics(List<IndexedMatch> out) {
        // Top-5 leagues.
        score(out, "2012-05-13", "Premier League", "2011/12", "Final day",
                "Manchester City", "Queens Park Rangers", 3, 2,
                "93:20 aguero title decider");
        score(out, "2004-05-15", "Premier League", "2003/04", "Final day",
                "Arsenal", "Leicester City", 2, 1, "invincibles unbeaten season");
        score(out, "1996-04-03", "Premier League", "1995/96", "",
                "Liverpool", "Newcastle United", 4, 3, "best premier league game collymore");
        score(out, "2011-08-28", "Premier League", "2011/12", "",
                "Manchester United", "Arsenal", 8, 2, "eight two");
        score(out, "2010-11-29", "La Liga", "2010/11", "",
                "Barcelona", "Real Madrid", 5, 0, "clasico manita guardiola mourinho");
        score(out, "2009-05-02", "La Liga", "2008/09", "",
                "Real Madrid", "Barcelona", 2, 6, "clasico bernabeu messi false nine");
        score(out, "2017-11-25", "Bundesliga", "2017/18", "",
                "Borussia Dortmund", "Schalke 04", 4, 4, "revierderby comeback derby");
        score(out, "2024-04-14", "Bundesliga", "2023/24", "",
                "Bayer Leverkusen", "Werder Bremen", 5, 0, "title unbeaten xabi alonso");
        score(out, "2020-02-09", "Serie A", "2019/20", "",
                "Inter", "AC Milan", 4, 2, "derby della madonnina comeback");
        score(out, "2009-11-08", "Ligue 1", "2009/10", "",
                "Olympique Lyon", "Olympique Marseille", 5, 5, "olympico ten goals");
        // Champions League.
        score(out, "1999-05-26", "Champions League", "1998/99", "Final",
                "Manchester United", "Bayern München", 2, 1,
                "treble camp nou stoppage time solskjaer");
        score(out, "2017-03-08", "Champions League", "2016/17", "Round of 16",
                "Barcelona", "Paris Saint-Germain", 6, 1, "remontada la remontada comeback");
        score(out, "2019-05-07", "Champions League", "2018/19", "Semi-final",
                "Liverpool", "Barcelona", 4, 0, "corner taken quickly anfield comeback");
        score(out, "2019-05-08", "Champions League", "2018/19", "Semi-final",
                "Ajax", "Tottenham Hotspur", 2, 3, "lucas moura hat-trick comeback");
        score(out, "2018-04-10", "Champions League", "2017/18", "Quarter-final",
                "Roma", "Barcelona", 3, 0, "manolas roma comeback");
        score(out, "2004-04-07", "Champions League", "2003/04", "Quarter-final",
                "Deportivo La Coruña", "AC Milan", 4, 0, "depor comeback riazor");
        score(out, "2014-05-24", "Champions League", "2013/14", "Final",
                "Real Madrid", "Atlético Madrid", 4, 1, "la decima ramos header lisbon");
        score(out, "2012-05-19", "Champions League", "2011/12", "Final",
                "Bayern München", "Chelsea", 1, 1, "drogba penalties munich final");
        score(out, "2022-05-04", "Champions League", "2021/22", "Semi-final",
                "Real Madrid", "Manchester City", 3, 1, "rodrygo comeback bernabeu");
        // World Cups.
        score(out, "1950-07-16", "FIFA World Cup", "1950", "Final round",
                "Brazil", "Uruguay", 1, 2, "maracanazo maracana ghiggia");
        score(out, "1966-07-30", "FIFA World Cup", "1966", "Final",
                "England", "West Germany", 4, 2, "wembley hurst hat-trick");
        score(out, "1970-06-17", "FIFA World Cup", "1970", "Semi-final",
                "Italy", "West Germany", 4, 3, "game of the century azteca");
        score(out, "1970-06-21", "FIFA World Cup", "1970", "Final",
                "Brazil", "Italy", 4, 1, "pele 1970 final");
        score(out, "1986-06-22", "FIFA World Cup", "1986", "Quarter-final",
                "Argentina", "England", 2, 1, "hand of god maradona goal of the century");
        score(out, "1990-06-08", "FIFA World Cup", "1990", "Group stage",
                "Cameroon", "Argentina", 1, 0, "omam-biyik opening upset");
        score(out, "2002-06-18", "FIFA World Cup", "2002", "Round of 16",
                "South Korea", "Italy", 2, 1, "ahn golden goal");
        score(out, "2014-07-08", "FIFA World Cup", "2014", "Semi-final",
                "Brazil", "Germany", 1, 7, "mineirazo 7-1 belo horizonte");
        score(out, "2014-06-13", "FIFA World Cup", "2014", "Group stage",
                "Spain", "Netherlands", 1, 5, "van persie header tiki-taka end");
        // Zamalek / CAF / Cairo derby.
        score(out, "2020-11-27", "CAF Champions League", "2019/20", "Final",
                "Al Ahly", "Zamalek", 2, 1,
                "cairo derby final of the century caf final");
        score(out, "2002-12-13", "CAF Champions League", "2002", "Final",
                "Zamalek", "Raja Casablanca", 1, 0, "caf champions league title cairo");
        score(out, "1993-12-10", "CAF Champions League", "1993", "Final",
                "Zamalek", "Asante Kotoko", 0, 0, "african cup champions penalties title");
        score(out, "2019-05-26", "CAF Confederation Cup", "2018/19", "Final",
                "Zamalek", "RS Berkane", 1, 0, "confederation cup penalties title");
        score(out, "2024-05-19", "CAF Confederation Cup", "2023/24", "Final",
                "Zamalek", "RS Berkane", 1, 0, "confederation cup title cairo");
        score(out, "2024-09-27", "CAF Super Cup", "2024", "Final",
                "Al Ahly", "Zamalek", 1, 1, "cairo derby super cup penalties riyadh");
        score(out, "2022-07-21", "Egypt Cup", "2021/22", "Final",
                "Zamalek", "Al Ahly", 2, 1, "cairo derby cup final");
        score(out, "2020-08-22", "Egyptian Premier League", "2019/20", "",
                "Zamalek", "Al Ahly", 3, 1, "cairo derby league");
        // AFCON finals: CAF's flagship tournament had no famous pick at
        // all (club CAF only) — Egypt's threepeat plus the 2023 final.
        score(out, "2006-02-10", "Africa Cup of Nations", "2006", "Final",
                "Egypt", "Ivory Coast", 0, 0,
                "afcon caf final cairo penalties el hadary drogba threepeat");
        score(out, "2008-02-10", "Africa Cup of Nations", "2008", "Final",
                "Cameroon", "Egypt", 0, 1,
                "afcon caf final accra aboutrika threepeat");
        score(out, "2010-01-31", "Africa Cup of Nations", "2010", "Final",
                "Egypt", "Ghana", 1, 0,
                "afcon caf final luanda gedo threepeat");
        score(out, "2024-02-11", "Africa Cup of Nations", "2023", "Final",
                "Nigeria", "Ivory Coast", 1, 2,
                "afcon caf final abidjan haller kessie comeback hosts");
    }

    private static void score(List<IndexedMatch> out, String date, String comp,
            String season, String stage, String home, String away, int hs, int as,
            String aliases) {
        IndexedMatch m = new IndexedMatch(date, comp, season, stage, home, away, hs, as);
        m.addSource(new SourceAvailability("wikipedia",
                SourceAvailability.Kind.SCORES, true,
                "famous:" + date + "|" + home + "|" + away, "",
                "Famous-match catalogue: fixture facts only, no event data. "
                        + "Next: guided video-only analysis, official clip search, "
                        + "or import event data/your clip."));
        m.addSearchAliases("famous classic " + aliases);
        out.add(m);
    }
}
