package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Checks one reading of a match — the coach's own interpretation — against the logged events,
 * and says whether the log supports it, contradicts it, or cannot settle it.
 *
 * The same contract as MatchDataReport applies: a check compares numbers with words, never a
 * finding, a cause or a prescription. Every line states a count or a share and leaves the
 * conclusion to the coach. A log short of {@link MatchDataReport#STEADY_LOG} events says so
 * instead of giving a verdict.
 *
 * One honest limit, stated here so callers do not over-read the lines: a claim that names
 * a type in a zone ("turnovers are in midfield") is checked against the type's own spread
 * across the thirds — but only when the source can answer the cross-tabulation
 * ({@link MatchDataSource#countOfTypeInZone}). The logged source answers it (Lane 6
 * deepening 2: the report keeps its events for exactly this); a source that cannot
 * answers -1, and the check falls back to the old reading — the type count plus the
 * scoped side's overall zone spread — with the line saying exactly that, never pretending
 * the log cross-tabulates.
 */
final class FeedbackDataCheck {

    /** What the log says about one reading. */
    enum Verdict {
        SUPPORTS,
        CONTRADICTS,
        INCONCLUSIVE,
        TOO_THIN
    }

    /**
     * The outcome of one check: the verdict, the plain lines behind it, and whether the log was
     * steady. It also carries what the reading named — the event types, the third, the side —
     * so the pitch view can plot the same reading the verdict is about.
     */
    static final class Result {
        final Verdict verdict;
        final List<String> lines;
        final boolean steady;
        /** The event types the reading named (canonical ids, in reading order), or empty. */
        final List<String> types;
        /** The third the reading named (0 defensive, 1 middle, 2 attacking), or -1. */
        final int zone;
        /** The side the reading speaks of ("us", "them", or null for both). */
        final String team;

        Result(Verdict verdict, List<String> lines, boolean steady,
                List<String> types, int zone, String team) {
            this.verdict = verdict;
            // K4: lines is null-proofed exactly like types — a future caller passing
            // null must not crash FeedbackPitchModel.from() on check.lines.isEmpty().
            this.lines = lines == null
                    ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(lines));
            this.steady = steady;
            this.types = types == null
                    ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(types));
            this.zone = zone;
            this.team = team;
        }
    }

    /** The verdict alone, for callers that only need to branch on it. */
    static Verdict checkVerdict(String interpretation, MatchDataSource source) {
        return check(interpretation, source).verdict;
    }

    static Result check(String interpretation, MatchDataSource source) {
        // The reading is parsed first, so even a too-thin log returns what it named: the pitch
        // can still plot the events that exist, with the caution as its one line.
        String text = interpretation == null ? "" : interpretation.toLowerCase(java.util.Locale.ROOT);
        text = text.replace("line break", "linebreak").replace("line-break", "linebreak");
        List<String> types = claimedTypes(text);
        int zone = claimedZone(text);
        String scope = scopeOf(text);
        if (source == null) {
            return new Result(Verdict.INCONCLUSIVE,
                    list("No match log was supplied, so there is nothing to check against."), false,
                    types, zone, scope);
        }
        boolean steady = source.steady();
        if (!steady) {
            List<String> lines = new ArrayList<>();
            lines.add(caution(source.totalEvents()));
            lines.add("No verdict is given on a log this thin.");
            return new Result(Verdict.TOO_THIN, lines, false, types, zone, scope);
        }
        if (types.isEmpty() && zone < 0) {
            List<String> lines = new ArrayList<>();
            lines.add("No event type or third is named in this reading, so there is nothing in the log to check it against.");
            lines.add("The log does not settle this either way.");
            return new Result(Verdict.INCONCLUSIVE, lines, true, types, zone, scope);
        }
        List<String> lines = new ArrayList<>();
        boolean anySupports = false;
        boolean anyContradicts = false;
        if (types.isEmpty()) {
            Verdict zoneVerdict = zoneOutcome(source, scope, zone, lines);
            if (zoneVerdict == Verdict.SUPPORTS) anySupports = true;
            if (zoneVerdict == Verdict.CONTRADICTS) anyContradicts = true;
        } else {
            for (String type : types) {
                int count = scopedTypeCount(source, type, scope);
                if (count == 0) {
                    if (rarityWords(text)) {
                        lines.add("You said " + plural(type) + " are rare — the log shows 0 " + plural(type) + ".");
                        anySupports = true;
                    } else {
                        lines.add("You mention " + plural(type) + " — the log has no " + plural(type)
                                + " recorded, so it can neither support nor contradict this reading.");
                    }
                    continue;
                }
                if (zone >= 0) {
                    Verdict crossVerdict = typeInZoneOutcome(source, scope, zone, lines, type, count);
                    if (crossVerdict == Verdict.SUPPORTS) anySupports = true;
                    if (crossVerdict == Verdict.CONTRADICTS) anyContradicts = true;
                } else {
                    Verdict quantityVerdict = quantityOutcome(source, type, scope, count, text, lines);
                    if (quantityVerdict == Verdict.SUPPORTS) anySupports = true;
                    if (quantityVerdict == Verdict.CONTRADICTS) anyContradicts = true;
                }
            }
        }
        Verdict overall;
        if (anySupports && anyContradicts) {
            lines.add("The log agrees with part of this reading and disagrees with another part, so it does not settle it either way.");
            overall = Verdict.INCONCLUSIVE;
        } else if (anyContradicts) {
            overall = Verdict.CONTRADICTS;
        } else if (anySupports) {
            overall = Verdict.SUPPORTS;
        } else {
            overall = Verdict.INCONCLUSIVE;
        }
        lines.add(closing(overall));
        return new Result(overall, lines, true, types, zone, scope);
    }

    /**
     * Cross-tabulation (Lane 6 deepening 2): a type inside a zone is judged on that type's
     * own spread across the thirds, with the same thresholds as {@link #zoneOutcome}
     * (largest share at 34% or more supports; under 25% while another third leads by 15
     * points contradicts; anything between is inconclusive). When the source cannot
     * answer the cross-tabulation it falls back to the zone spread, with the line
     * saying so.
     */
    private static Verdict typeInZoneOutcome(MatchDataSource source, String scope, int zone,
            List<String> lines, String type, int typeCount) {
        int claimed = scopedTypeInZoneCount(source, scope, type, zone);
        if (claimed < 0) {
            return zoneOutcome(source, scope, zone, lines, type, typeCount);
        }
        int defensive = scopedTypeInZoneCount(source, scope, type, 0);
        int middle = scopedTypeInZoneCount(source, scope, type, 1);
        int attacking = scopedTypeInZoneCount(source, scope, type, 2);
        int total = defensive + middle + attacking;
        if (total == 0) {
            lines.add("You said " + plural(type) + " are in " + zoneName(zone) + " — the log shows "
                    + typeCount + " " + plural(type) + ", but none of them has a third recorded, "
                    + "so the zone part of this reading cannot be checked.");
            return Verdict.INCONCLUSIVE;
        }
        int claimedShare = percent(claimed, total);
        int defensiveShare = percent(defensive, total);
        int middleShare = percent(middle, total);
        int attackingShare = percent(attacking, total);
        int largestShare = Math.max(defensiveShare, Math.max(middleShare, attackingShare));
        Verdict verdict;
        if (claimedShare == largestShare && claimedShare >= 34) {
            verdict = Verdict.SUPPORTS;
        } else if (claimedShare < 25 && largestShare - claimedShare >= 15) {
            verdict = Verdict.CONTRADICTS;
        } else {
            verdict = Verdict.INCONCLUSIVE;
        }
        lines.add("You said " + plural(type) + " are in " + zoneName(zone) + " — the log shows "
                + claimed + " of " + total + " " + plural(type) + " with a third recorded there ("
                + claimedShare + "%). Spread: " + defensiveShare + "% defensive, " + middleShare
                + "% middle, " + attackingShare + "% attacking.");
        return verdict;
    }

    // ---- zone claims ----

    /** Zone-only line, e.g. "most of the game was in midfield". */
    private static Verdict zoneOutcome(MatchDataSource source, String scope, int zone, List<String> lines) {
        return zoneOutcome(source, scope, zone, lines, null, 0);
    }

    /**
     * Compares the claimed third with the scoped side's zone spread. Supports when the claimed
     * third holds the largest share (at least a third of zoned events); contradicts when it
     * holds under a quarter while another third leads it by at least 15 points; anything
     * between is inconclusive. When a type is given, its count opens the line.
     */
    private static Verdict zoneOutcome(MatchDataSource source, String scope, int zone,
            List<String> lines, String type, int typeCount) {
        int zoneTotal = scopedZoneTotal(source, scope);
        if (zoneTotal == 0) {
            lines.add("No events in this log have a third recorded, so the zone part of this reading cannot be checked.");
            return Verdict.INCONCLUSIVE;
        }
        int defensive = percent(scopedZoneCount(source, scope, 0), zoneTotal);
        int middle = percent(scopedZoneCount(source, scope, 1), zoneTotal);
        int attacking = percent(scopedZoneCount(source, scope, 2), zoneTotal);
        int claimedShare = zone == 0 ? defensive : (zone == 1 ? middle : attacking);
        int largestShare = Math.max(defensive, Math.max(middle, attacking));
        Verdict verdict;
        if (claimedShare == largestShare && claimedShare >= 34) {
            verdict = Verdict.SUPPORTS;
        } else if (claimedShare < 25 && largestShare - claimedShare >= 15) {
            verdict = Verdict.CONTRADICTS;
        } else {
            verdict = Verdict.INCONCLUSIVE;
        }
        String spread = defensive + "% in the defensive third, " + middle + "% in the middle third, "
                + attacking + "% in the attacking third";
        if (type == null) {
            lines.add("You said the play was in " + zoneName(zone) + " — the log shows " + spread + ".");
        } else {
            lines.add("You said " + plural(type) + " are in " + zoneName(zone) + " — the log shows "
                    + typeCount + " " + plural(type) + ", " + spread + ".");
        }
        return verdict;
    }

    // ---- type-only claims ----

    /**
     * A type with no zone is judged on how often the reading says it happens: "a lot" supports
     * at a 20% share or more and contradicts below 10%; "rarely" is the mirror. A reading that
     * states no frequency cannot be supported or contradicted by a count alone.
     */
    private static Verdict quantityOutcome(MatchDataSource source, String type, String scope,
            int count, String text, List<String> lines) {
        int total = scopedTotal(source, scope);
        int share = percent(count, total);
        String of = scope == null ? "all" : ("us".equals(scope) ? "our" : "their");
        if (rarityWords(text)) {
            lines.add("You said " + plural(type) + " are rare — the log shows " + count + " " + plural(type)
                    + " (" + share + "% of " + of + " logged events).");
            if (share < 10) return Verdict.SUPPORTS;
            if (share >= 20) return Verdict.CONTRADICTS;
            return Verdict.INCONCLUSIVE;
        }
        if (muchWords(text)) {
            lines.add("You said " + plural(type) + " happen a lot — the log shows " + count + " " + plural(type)
                    + " (" + share + "% of " + of + " logged events).");
            if (share >= 20) return Verdict.SUPPORTS;
            if (share < 10) return Verdict.CONTRADICTS;
            return Verdict.INCONCLUSIVE;
        }
        lines.add("You mention " + plural(type) + " without saying how often — the log shows " + count + " "
                + plural(type) + " (" + share + "% of " + of + " logged events), which on its own neither supports nor contradicts the reading.");
        return Verdict.INCONCLUSIVE;
    }

    // ---- wording helpers ----

    private static String caution(int n) {
        return "Only " + n + (n == 1 ? " event is" : " events are") + " logged. About " + MatchDataReport.STEADY_LOG
                + " would give a steadier picture, so treat every line below as a question to check.";
    }

    private static String closing(Verdict verdict) {
        if (verdict == Verdict.SUPPORTS) return "That matches what the log shows.";
        if (verdict == Verdict.CONTRADICTS) return "That does not match what the log shows.";
        return "The log does not settle this either way.";
    }

    private static String zoneName(int zone) {
        if (zone == 0) return "the defensive third";
        if (zone == 2) return "the attacking third";
        return "the middle third";
    }

    private static String plural(String type) {
        if ("press".equals(type)) return "presses";
        if ("pass".equals(type)) return "passes";
        if ("recovery".equals(type)) return "recoveries";
        if ("cross".equals(type)) return "crosses";
        if ("linebreak".equals(type)) return "line breaks";
        if ("chance".equals(type)) return "chances";
        if ("tackle".equals(type)) return "tackles";
        if ("shot".equals(type)) return "shots";
        if ("goal".equals(type)) return "goals";
        return "turnovers";
    }

    private static int percent(int part, int whole) {
        return whole <= 0 ? 0 : (100 * part) / whole;
    }

    private static List<String> list(String line) {
        List<String> out = new ArrayList<>();
        out.add(line);
        return out;
    }

    // ---- matching the reading ----

    private static final String[][] TYPE_WORDS = {
            {"turnover", "turn the ball over", "turned the ball over", "lost the ball"},
            {"press"},
            {"shot"},
            {"chance"},
            {"pass"},
            {"tackle"},
            {"recovery", "recover"},
            {"cross"},
            {"linebreak"},
            {"goal"},
    };

    private static List<String> claimedTypes(String text) {
        List<String> found = new ArrayList<>();
        for (String[] entry : TYPE_WORDS) {
            for (String word : entry) {
                if (text.contains(word)) {
                    found.add(entry[0]);
                    break;
                }
            }
        }
        return found;
    }

    private static final String[][] ZONE_WORDS = {
            {"defensive third", "defensive", "own third"},
            {"midfield", "middle third", "middle"},
            {"final third", "attacking third", "attacking", "final"},
    };

    /** The first third named in the reading, or -1 when none is named. */
    private static int claimedZone(String text) {
        int bestZone = -1;
        int bestAt = Integer.MAX_VALUE;
        for (int zone = 0; zone < ZONE_WORDS.length; zone++) {
            for (String word : ZONE_WORDS[zone]) {
                int at = text.indexOf(word);
                if (at >= 0 && at < bestAt) {
                    bestAt = at;
                    bestZone = zone;
                }
            }
        }
        return bestZone;
    }

    /** "us" when the reading speaks of our side, "them" for theirs, null when it speaks of both. */
    private static String scopeOf(String text) {
        Set<String> words = new HashSet<>(Arrays.asList(text.split("[^a-z]+")));
        boolean us = words.contains("our") || words.contains("we") || words.contains("us");
        boolean them = words.contains("their") || words.contains("they") || words.contains("them")
                || words.contains("opponent") || words.contains("opposition");
        if (us && !them) return "us";
        if (them && !us) return "them";
        return null;
    }

    private static boolean rarityWords(String text) {
        return text.contains("rarely") || text.contains("rare") || text.contains("few")
                || text.contains("never") || text.contains("hardly") || text.contains("little");
    }

    private static boolean muchWords(String text) {
        return text.contains("a lot") || text.contains("often") || text.contains("frequent")
                || text.contains("many") || text.contains("most") || text.contains("dominat")
                || text.contains("constantly") || text.contains("again and again");
    }

    // ---- scoped counts ----

    private static int scopedTypeCount(MatchDataSource source, String type, String scope) {
        if (scope == null) return source.countOf(type, "us") + source.countOf(type, "them");
        return source.countOf(type, scope);
    }

    private static int scopedTotal(MatchDataSource source, String scope) {
        if (scope == null) return source.totalEvents();
        int total = 0;
        for (String type : source.eventTypes()) total += source.countOf(type, scope);
        return total;
    }

    private static int scopedTypeInZoneCount(MatchDataSource source, String scope, String type, int zone) {
        if (scope == null) {
            int us = source.countOfTypeInZone(type, "us", zone);
            int them = source.countOfTypeInZone(type, "them", zone);
            if (us < 0 || them < 0) return -1;
            return us + them;
        }
        return source.countOfTypeInZone(type, scope, zone);
    }

    private static int scopedZoneCount(MatchDataSource source, String scope, int zone) {
        if (scope == null) return source.zoneCount("us", zone) + source.zoneCount("them", zone);
        return source.zoneCount(scope, zone);
    }

    private static int scopedZoneTotal(MatchDataSource source, String scope) {
        return scopedZoneCount(source, scope, 0) + scopedZoneCount(source, scope, 1)
                + scopedZoneCount(source, scope, 2);
    }
}
