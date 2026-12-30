package com.pitchcraft.coach;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Link-out registry: competition → the official archive where the full match
 * can be watched. LINK-OUTS ONLY — none of these platforms has an API or
 * permits embedding, so the app opens the owner's platform in the browser and
 * never downloads, hosts or re-plays their footage.
 *
 * Verified 5 Dec 2026 (see NOTES.md for the per-platform evidence):
 * <ul>
 *   <li>FIFA+ ({@code https://www.fifa.com/fifaplus/}) — free; the archive of
 *       every FIFA World Cup and Women's World Cup game ever recorded, 2,500+
 *       videos back to the 1950s, 2,000+ hours. Personal, non-commercial use only.</li>
 *   <li>UEFA.tv ({@code https://www.uefa.tv/}) — free with a MyUEFA
 *       registration; live Youth, Women's and Futsal competitions, match
 *       re-runs, magazine shows, post-match highlights from the flagship
 *       competitions. Flagship matches are NOT streamed live free. Some
 *       content is Premium and some is geo-restricted.</li>
 *   <li>DFB Play ({@code https://www.dfbplay.tv/}) — DFB-Pokal live and on
 *       demand, highlight clips from each match, extended highlights from the
 *       final, archive. Free, no login. Rights vary by country; personal
 *       viewing only.</li>
 *   <li>The FA Player ({@code https://www.thefa.com/}) — free with sign-up;
 *       all 132 Barclays WSL matches live plus full replays, Women's
 *       Championship, Women's FA Cup, League Cup, England Lionesses.
 *       Content varies by region.</li>
 * </ul>
 *
 * URLs are the platforms' homepages only. No per-match deep link is invented:
 * no verified per-match URL pattern exists for any of these platforms, and a
 * guessed deep link that 404s is worse than the homepage. The integration lane
 * may add deep links later, but only from a pattern observed live on the
 * platform itself.
 */
public final class ArchiveLinkOuts {

    public enum Archive {
        FIFA_PLUS,
        UEFA_TV,
        DFB_PLAY,
        FA_PLAYER
    }

    /** One "Watch the full match" link for a studied match. */
    public static final class LinkOut {
        public final Archive archive;
        public final String label;
        public final String url;
        public final boolean requiresRegistration;
        public final String note;

        LinkOut(Archive archive, String label, String url,
                boolean requiresRegistration, String note) {
            this.archive = archive;
            this.label = label;
            this.url = url;
            this.requiresRegistration = requiresRegistration;
            this.note = note == null ? "" : note;
        }
    }

    public static final String FIFA_PLUS_URL = "https://www.fifa.com/fifaplus/";
    public static final String UEFA_TV_URL = "https://www.uefa.tv/";
    public static final String DFB_PLAY_URL = "https://www.dfbplay.tv/";
    public static final String FA_PLAYER_URL = "https://www.thefa.com/";

    /**
     * Competition keys. Keep them stable — the study-import code and the
     * content gate both key off these strings.
     */
    public static final String WORLD_CUP = "world-cup";
    public static final String WORLD_CUP_WOMEN = "world-cup-women";
    public static final String UCL = "ucl";
    public static final String UEL = "uel";
    public static final String UECL = "uecl";
    public static final String EURO = "euro";
    public static final String NATIONS_LEAGUE = "nations-league";
    public static final String UEFA_YOUTH = "uefa-youth";
    public static final String UEFA_WOMEN = "uefa-women";
    public static final String UEFA_FUTSAL = "uefa-futsal";
    public static final String DFB_POKAL = "dfb-pokal";
    public static final String WSL = "wsl";
    public static final String WOMENS_CHAMPIONSHIP = "womens-championship";
    public static final String WOMENS_FA_CUP = "womens-fa-cup";
    public static final String WOMENS_LEAGUE_CUP = "womens-league-cup";
    public static final String LIONESSES = "lionesses";

    private static final Map<String, LinkOut> REGISTRY;

    static {
        Map<String, LinkOut> m = new HashMap<>();
        m.put(WORLD_CUP, new LinkOut(Archive.FIFA_PLUS,
                "Watch the full match on FIFA+",
                FIFA_PLUS_URL, false,
                "Free. Archive of every World Cup game ever recorded — 2,500+ videos "
                        + "back to the 1950s. Personal use only; no embedding."));
        m.put(WORLD_CUP_WOMEN, new LinkOut(Archive.FIFA_PLUS,
                "Watch the full match on FIFA+",
                FIFA_PLUS_URL, false,
                "Free. Archive of every Women's World Cup game ever recorded. "
                        + "Personal use only; no embedding."));
        m.put(UCL, new LinkOut(Archive.UEFA_TV,
                "Watch re-runs & highlights on UEFA.tv",
                UEFA_TV_URL, true,
                "Free with MyUEFA registration. Post-match highlights and re-runs; "
                        + "flagship matches are not streamed live free. Some content "
                        + "is geo-restricted."));
        m.put(UEL, new LinkOut(Archive.UEFA_TV,
                "Watch re-runs & highlights on UEFA.tv",
                UEFA_TV_URL, true,
                "Free with MyUEFA registration. Post-match highlights and re-runs; "
                        + "flagship matches are not streamed live free. Some content "
                        + "is geo-restricted."));
        m.put(UECL, new LinkOut(Archive.UEFA_TV,
                "Watch re-runs & highlights on UEFA.tv",
                UEFA_TV_URL, true,
                "Free with MyUEFA registration. Post-match highlights and re-runs; "
                        + "flagship matches are not streamed live free. Some content "
                        + "is geo-restricted."));
        m.put(EURO, new LinkOut(Archive.UEFA_TV,
                "Watch highlights on UEFA.tv",
                UEFA_TV_URL, true,
                "Free with MyUEFA registration. Highlights and archive where rights "
                        + "permit; live matches sit with national broadcasters."));
        m.put(NATIONS_LEAGUE, new LinkOut(Archive.UEFA_TV,
                "Watch highlights on UEFA.tv",
                UEFA_TV_URL, true,
                "Free with MyUEFA registration. Post-match highlights where rights "
                        + "permit."));
        m.put(UEFA_YOUTH, new LinkOut(Archive.UEFA_TV,
                "Watch live on UEFA.tv",
                UEFA_TV_URL, true,
                "Free with MyUEFA registration. Live Youth competitions, re-runs and "
                        + "highlights. Some matches geo-restricted."));
        m.put(UEFA_WOMEN, new LinkOut(Archive.UEFA_TV,
                "Watch live on UEFA.tv",
                UEFA_TV_URL, true,
                "Free with MyUEFA registration. Live Women's competitions, re-runs and "
                        + "highlights. Some matches geo-restricted."));
        m.put(UEFA_FUTSAL, new LinkOut(Archive.UEFA_TV,
                "Watch live on UEFA.tv",
                UEFA_TV_URL, true,
                "Free with MyUEFA registration. Live Futsal competitions, re-runs and "
                        + "highlights. Some matches geo-restricted."));
        m.put(DFB_POKAL, new LinkOut(Archive.DFB_PLAY,
                "Watch on DFB Play",
                DFB_PLAY_URL, false,
                "Free, no login. DFB-Pokal live and on demand, highlights from each "
                        + "match, archive. Rights vary by country; personal viewing only."));
        m.put(WSL, new LinkOut(Archive.FA_PLAYER,
                "Watch on The FA Player",
                FA_PLAYER_URL, true,
                "Free with sign-up. All 132 Barclays WSL matches live plus full "
                        + "match replays. Content varies by region."));
        m.put(WOMENS_CHAMPIONSHIP, new LinkOut(Archive.FA_PLAYER,
                "Watch on The FA Player",
                FA_PLAYER_URL, true,
                "Free with sign-up. A live match each round plus full replays and "
                        + "highlights for all other matches. Content varies by region."));
        m.put(WOMENS_FA_CUP, new LinkOut(Archive.FA_PLAYER,
                "Watch on The FA Player",
                FA_PLAYER_URL, true,
                "Free with sign-up. Selected live matches, full replays and highlights. "
                        + "Content varies by region."));
        m.put(WOMENS_LEAGUE_CUP, new LinkOut(Archive.FA_PLAYER,
                "Watch on The FA Player",
                FA_PLAYER_URL, true,
                "Free with sign-up. Selected live matches, full replays and highlights. "
                        + "Content varies by region."));
        m.put(LIONESSES, new LinkOut(Archive.FA_PLAYER,
                "Watch on The FA Player",
                FA_PLAYER_URL, true,
                "Free with sign-up. Selected England Lionesses matches, replays and "
                        + "highlights. Content varies by region."));
        REGISTRY = Collections.unmodifiableMap(m);
    }

    private ArchiveLinkOuts() {
    }

    /** The link-out for a competition key, or null when no archive covers it. */
    public static LinkOut forCompetition(String competitionKey) {
        if (competitionKey == null) return null;
        return REGISTRY.get(competitionKey.trim().toLowerCase(java.util.Locale.ROOT));
    }

    /** All registered competition keys (for the UI picker / content checks). */
    public static java.util.Set<String> competitionKeys() {
        return REGISTRY.keySet();
    }

    /**
     * Derives the competition key from an OpenLigaDB league shortcut, or null
     * when the league has no archive link-out (Bundesliga 1–3 have none — their
     * full matches sit with pay-TV broadcasters and are deliberately NOT linked).
     */
    public static String competitionKeyForLeagueShortcut(String leagueShortcut) {
        if (leagueShortcut == null) return null;
        String s = leagueShortcut.trim().toLowerCase(java.util.Locale.ROOT);
        if ("dfb".equals(s)) return DFB_POKAL;
        if ("ucl".equals(s)) return UCL;
        if ("uel".equals(s)) return UEL;
        return null;
    }

    /** The link-out for a studied match, or null when no archive covers its competition. */
    public static LinkOut forImportedMatch(ImportedMatch match) {
        if (match == null) return null;
        return forCompetition(competitionKeyForLeagueShortcut(match.leagueShortcut));
    }

    /**
     * The link-out for a framework fixture, matched on the competition NAME the source
     * reported (e.g. OpenLigaDB's leagueName "DFB-Pokal"). Only the names the archive
     * platforms are known to cover are matched; anything else is null, never guessed.
     * Integration seam, 5 Dec 2026.
     */
    public static LinkOut forFixture(FixtureSearch.Fixture fixture) {
        if (fixture == null || fixture.competition == null) return null;
        String c = fixture.competition.trim().toLowerCase(java.util.Locale.ROOT);
        if (c.isEmpty()) return null;
        if (c.contains("dfb-pokal") || c.contains("dfb pokal")) return forCompetition(DFB_POKAL);
        if (c.contains("champions league")) return forCompetition(UCL);
        if (c.contains("europa league")) return forCompetition(UEL);
        if (c.contains("conference league")) return forCompetition(UECL);
        if (c.contains("women's world cup") || c.contains("womens world cup")) {
            return forCompetition(WORLD_CUP_WOMEN);
        }
        if (c.contains("world cup")) return forCompetition(WORLD_CUP);
        if (c.contains("european championship") || c.equals("euro")
                || c.contains("uefa euro")) return forCompetition(EURO);
        if (c.contains("nations league")) return forCompetition(NATIONS_LEAGUE);
        if (c.contains("women's super league") || c.contains("womens super league")
                || c.contains("barclays wsl")) return forCompetition(WSL);
        return null;
    }
}
