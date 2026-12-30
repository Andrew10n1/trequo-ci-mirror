package com.pitchcraft.coach;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Canonical match identity across providers (Phase 2, 23 Dec 2026).
 *
 * <p>One fixture arrives under many spellings: "Bayern München" /
 * "Bayern Munich" / "FC Bayern", "Man City" / "Manchester City",
 * "Zamalek SC" / "Zamalek", "Al-Ahly" / "Al Ahly SC", "PSG" /
 * "Paris Saint-Germain". {@link #teamKey} folds accents, legal-form
 * tokens (FC/SC/AC/...), shirt-number tokens ("Schalke 04") and a
 * reviewed alias table to one key. The alias table is deliberately
 * small and fixture-proven: every entry is a spelling variant of the
 * same club/national team in the catalogues this app actually merges
 * (top-5, UCL, World Cup, Zamalek/CAF, famous). It never maps two
 * different clubs together (Inter stays "inter", AC Milan "milan").
 *
 * <p>{@link #sameFixture} is the dedupe decision. SAME merges.
 * CONFLICT means the teams and date line up but the records disagree
 * (different known scores, different known competitions, or home/away
 * swapped) — those are kept as separate rows and flagged, never
 * silently merged into a fabricated single truth. DIFFERENT is
 * everything else. Dates may differ by one day (time zones between
 * sources); undated records merge only when season and competition
 * are compatible, so two undated derbies from different seasons stay
 * apart — including a swapped return fixture, which is DIFFERENT,
 * not a venue CONFLICT, when its season/competition disagrees. A
 * team name that folds to an empty key (blank, filler-only, or a
 * script {@link #teamKey} cannot fold, e.g. Arabic) never establishes
 * identity: two empty keys are missing data, not the same club. A
 * known score component that disagrees is a CONFLICT even when the
 * other component is unknown on one side.
 *
 * <p>Pure Java, no Android, no network.
 */
final class CanonicalMatchIdentity {

    enum Decision { SAME, CONFLICT, DIFFERENT }

    private CanonicalMatchIdentity() {}

    /** Legal-form / filler tokens that never distinguish a club. */
    private static final Set<String> STOP_TOKENS = new HashSet<>();
    static {
        String[] stop = {"fc", "afc", "cf", "ac", "as", "sc", "kv", "club",
                "cd", "sd", "ud", "rc", "ca", "ssc", "ss", "us", "ogc",
                "the", "de", "del", "la", "el"};
        for (String s : stop) STOP_TOKENS.add(s);
    }

    /** Reviewed spelling variants -> canonical team key. */
    private static final Map<String, String> ALIASES = new HashMap<>();
    static {
        alias("bayern", "bayernmunchen", "bayernmunich", "fcbayernmunchen",
                "fcbayern", "bayernmunchen1900");
        alias("mancity", "manchestercity", "mancityfc");
        alias("manunited", "manchesterunited", "manutd", "manchesterutd");
        alias("psg", "parissaintgermain", "parissg", "parisaintgermain");
        alias("atletico", "atleticomadrid", "atleticodemadrid", "atleti");
        alias("inter", "intermilan", "internazionale", "fcinternazionale",
                "internazionalemilano");
        alias("milan", "acmilan", "milanac");
        alias("dortmund", "borussiadortmund", "bvb", "bvb09");
        alias("leverkusen", "bayerleverkusen", "bayer04leverkusen",
                "bayer04");
        alias("schalke", "schalke04", "fcs04");
        alias("leipzig", "rbleipzig", "rasenballsportleipzig");
        alias("wolfsburg", "vflwolfsburg");
        alias("frankfurt", "eintrachtfrankfurt", "sge");
        alias("koln", "fckoln", "cologne", "1fckoln");
        alias("gladbach", "borussiamonchengladbach", "monchengladbach");
        alias("barcelona", "fcbarcelona", "barca");
        alias("realmadrid", "realmadridcf");
        alias("juventus", "juve");
        alias("napoli", "sscnapoli", "naples");
        alias("roma", "asroma");
        alias("tottenham", "tottenhamhotspur", "spurs");
        alias("wolves", "wolverhamptonwanderers", "wolverhampton");
        alias("newcastle", "newcastleunited");
        alias("westham", "westhamunited");
        alias("brighton", "brightonhovealbion", "brightonandhovealbion");
        alias("sheffieldunited", "sheffieldutd");
        alias("lyon", "olympiquelyon", "olympiquelyonnais", "ol");
        alias("marseille", "olympiquemarseille", "om");
        alias("zamalek", "zamaleksc", "elzamalek", "zamalekcairo");
        alias("alahly", "alahlysc", "alahlycairo", "elalahly");
        alias("rajacasablanca", "raja", "rajaclubathletic");
        alias("rsberkane", "berkane", "renaissancesportiveberkane");
        alias("asantekotoko", "kotoko");
        alias("southkorea", "korearepublic", "korea", "republicofkorea");
        alias("usa", "unitedstates", "unitedstatesofamerica");
        alias("ivorycoast", "cotedivoire");
        // Date-gated by sameFixture: only merges with a same-date
        // record, so the historical name cannot swallow another era.
        alias("germany", "westgermany", "deutschland");
        alias("netherlands", "holland");
        alias("czechia", "czechrepublic");
        alias("iran", "iriran");
        alias("russia", "russianfederation");
    }

    private static void alias(String canonical, String... variants) {
        ALIASES.put(canonical, canonical);
        for (String v : variants) ALIASES.put(v, canonical);
    }

    /**
     * Canonical key for a team name: accent-folded, filler and
     * number-only tokens dropped, alias-resolved. "" for blank input.
     */
    static String teamKey(String team) {
        String folded = Normalizer.normalize(team == null ? "" : team,
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replace("ß", "ss").replace("æ", "ae").replace("ø", "o")
                .replace("đ", "d").replace("ł", "l")
                .replaceAll("\\([^)]*\\)", " ");
        StringBuilder b = new StringBuilder();
        for (String tok : folded.split("[^a-z0-9]+")) {
            if (tok.isEmpty() || STOP_TOKENS.contains(tok)) continue;
            if (tok.matches("\\d+")) continue; // "Schalke 04", "1899 Hoffenheim"
            b.append(tok);
        }
        String key = b.toString();
        String resolved = ALIASES.get(key);
        return resolved == null ? key : resolved;
    }

    /** Canonical competition key with known synonym folding. */
    static String competitionKey(String competition) {
        String folded = Normalizer.normalize(
                        competition == null ? "" : competition,
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ").trim();
        if (folded.isEmpty()) return "";
        if (folded.contains("caf champions")) return "caf-cl";
        if (folded.contains("caf confederation")) return "caf-cc";
        if (folded.contains("champions league")) return "ucl";
        if (folded.contains("europa league")) return "uel";
        if (folded.contains("conference league")) return "uecl";
        if (folded.equals("premier league") || folded.equals("epl")
                || folded.contains("english premier")) return "eng-premier";
        if (folded.contains("world cup")) return "world-cup";
        if (folded.contains("egypt") && folded.contains("premier")) {
            return "egypt-premier";
        }
        if (folded.contains("egyptian premier")) return "egypt-premier";
        return folded.replace(" ", "-");
    }

    /**
     * Stable canonical id for one fixture record. Dated records key on
     * date + teams; undated records also carry season + competition so
     * they cannot collide across seasons.
     */
    static String canonicalId(IndexedMatch m) {
        String teams = teamKey(m.home) + "-v-" + teamKey(m.away);
        if (!m.date.isEmpty()) return m.date + "|" + teams;
        return "undated|" + m.season + "|" + competitionKey(m.competition)
                + "|" + teams;
    }

    /** Pair key used to bucket dedupe candidates (same teams, same order). */
    static String pairKey(IndexedMatch m) {
        return teamKey(m.home) + "|" + teamKey(m.away);
    }

    /**
     * The dedupe decision for two records. See class Javadoc.
     * A swapped home/away pair on the same date is CONFLICT (a source
     * may have the venue backwards; merging would flip the score).
     */
    static Decision sameFixture(IndexedMatch a, IndexedMatch b) {
        if (a == null || b == null) return Decision.DIFFERENT;
        String aHome = teamKey(a.home);
        String aAway = teamKey(a.away);
        String bHome = teamKey(b.home);
        String bAway = teamKey(b.away);
        // An empty key is a name teamKey could not fold (blank,
        // filler-only, non-Latin script), not a club: it must never
        // match another empty key and merge two different fixtures.
        if (aHome.isEmpty() || aAway.isEmpty()
                || bHome.isEmpty() || bAway.isEmpty()) {
            return Decision.DIFFERENT;
        }
        boolean sameOrder = aHome.equals(bHome) && aAway.equals(bAway);
        boolean swapped = !sameOrder
                && aHome.equals(bAway) && aAway.equals(bHome);
        if (!sameOrder && !swapped) return Decision.DIFFERENT;
        if (!datesCompatible(a.date, b.date)) return Decision.DIFFERENT;
        if (a.date.isEmpty() || b.date.isEmpty()) {
            // Undated records need season + competition agreement;
            // teams alone would merge different seasons' derbies.
            // This runs before the swapped check so an undated return
            // fixture from another season is DIFFERENT, not flagged
            // as a same-date venue CONFLICT.
            if (!seasonsCompatible(a.season, b.season)) {
                return Decision.DIFFERENT;
            }
            if (!competitionsCompatible(a.competition, b.competition)) {
                return Decision.DIFFERENT;
            }
        }
        if (swapped) return Decision.CONFLICT;
        if (scoresConflict(a, b)) return Decision.CONFLICT;
        if (!a.date.isEmpty() && !b.date.isEmpty()
                && !competitionsCompatible(a.competition, b.competition)) {
            return Decision.CONFLICT;
        }
        return Decision.SAME;
    }

    /** Human-readable reason for a CONFLICT, for the row/provenance note. */
    static String conflictNote(IndexedMatch a, IndexedMatch b) {
        boolean swapped = !teamKey(a.home).equals(teamKey(b.home))
                && teamKey(a.home).equals(teamKey(b.away));
        if (swapped) {
            return "Same teams and date but home/away swapped in another "
                    + "source — kept separate, check the venue.";
        }
        if (scoresConflict(a, b)) {
            return "Same fixture, sources disagree on the score ("
                    + scoreLabel(a) + " vs " + scoreLabel(b)
                    + ") — kept separate, neither score overwritten.";
        }
        return "Same teams and date but different competitions ("
                + a.competition + " vs " + b.competition
                + ") — kept separate.";
    }

    /**
     * True when a score component known on both sides disagrees.
     * A partial score (one component unknown) still conflicts on the
     * known component; requiring all four scores silently merged
     * e.g. 2–? with 3–3.
     */
    static boolean scoresConflict(IndexedMatch a, IndexedMatch b) {
        return knownScoresDiffer(a.homeScore, b.homeScore)
                || knownScoresDiffer(a.awayScore, b.awayScore);
    }

    private static boolean knownScoresDiffer(Integer x, Integer y) {
        return x != null && y != null && !x.equals(y);
    }

    /** Score for a conflict note, "?" for an unknown component. */
    private static String scoreLabel(IndexedMatch m) {
        return (m.homeScore == null ? "?" : m.homeScore) + "–"
                + (m.awayScore == null ? "?" : m.awayScore);
    }

    static boolean competitionsCompatible(String x, String y) {
        String kx = competitionKey(x);
        String ky = competitionKey(y);
        if (kx.isEmpty() || ky.isEmpty()) return true;
        if (kx.equals(ky)) return true;
        // "Champions League" vs "UEFA Champions League" already fold
        // to ucl; containment covers "Premier League" style prefixes
        // that survived folding.
        return kx.contains(ky) || ky.contains(kx);
    }

    static boolean seasonsCompatible(String x, String y) {
        String sx = IndexedMatch.normaliseSeason(x);
        String sy = IndexedMatch.normaliseSeason(y);
        return sx.isEmpty() || sy.isEmpty() || sx.equals(sy);
    }

    /** Same day, one day apart (time zones), or either undated. */
    static boolean datesCompatible(String x, String y) {
        if (x == null || y == null || x.isEmpty() || y.isEmpty()) return true;
        if (x.equals(y)) return true;
        return MatchIndex.shiftDate(x, 1).equals(y)
                || MatchIndex.shiftDate(x, -1).equals(y);
    }
}
