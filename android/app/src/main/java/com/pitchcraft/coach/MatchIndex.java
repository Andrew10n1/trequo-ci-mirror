package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * The match search index (match search, 16 Dec 2026). It takes matches from any number of
 * source parsers, merges the ones that are the same fixture, and searches the result. No UI,
 * no network, no Android classes: plain Java, covered by plain JUnit tests.
 *
 * <p>Fixture identity is the date plus the two normalised team names in the same order, allowing
 * one day either way for time-zone differences between sources. A record with the home and away
 * teams swapped is not merged; it stays a separate entry for the source to be checked.
 *
 * <p>Phase 2 (23 Dec 2026): identity decisions come from
 * {@link CanonicalMatchIdentity#sameFixture} — alias-folded team keys
 * (Bayern München = Bayern Munich, Man City = Manchester City,
 * Zamalek SC = Zamalek), score/competition conflicts kept separate
 * with a visible identity note instead of a silent merge, and undated
 * records merged only when season + competition agree. Candidates are
 * bucketed by team pair, so building a multi-thousand-match index
 * stays linear in practice.
 */
final class MatchIndex {

    /** Search filters. Blank text or filter means "no filter". */
    static final class Query {
        String text = "";
        String competition = "";
        /** Inclusive ISO dates. Undated matches drop out when either bound is set. */
        String from = "";
        String to = "";
        /** When true, only matches with event data are returned. */
        boolean eventsOnly;
    }

    private final List<IndexedMatch> matches;

    private MatchIndex(List<IndexedMatch> matches) {
        this.matches = Collections.unmodifiableList(matches);
    }

    /** Builds an index from any number of batches, merging the same fixture across batches. */
    static MatchIndex build(List<List<IndexedMatch>> batches) {
        List<IndexedMatch> merged = new ArrayList<>();
        Map<String, List<IndexedMatch>> byPair = new HashMap<>();
        if (batches == null) return new MatchIndex(merged);
        for (List<IndexedMatch> batch : batches) {
            if (batch == null) continue;
            for (IndexedMatch m : batch) {
                if (m == null) continue;
                IndexedMatch existing = null;
                IndexedMatch conflict = null;
                for (IndexedMatch candidate : candidates(byPair, m)) {
                    CanonicalMatchIdentity.Decision d =
                            CanonicalMatchIdentity.sameFixture(candidate, m);
                    if (d == CanonicalMatchIdentity.Decision.SAME) {
                        existing = candidate;
                        break;
                    }
                    if (d == CanonicalMatchIdentity.Decision.CONFLICT
                            && conflict == null) {
                        conflict = candidate;
                    }
                }
                if (existing != null) {
                    existing.absorb(m);
                } else {
                    if (conflict != null) {
                        String note = CanonicalMatchIdentity.conflictNote(
                                conflict, m);
                        conflict.addIdentityNote(note);
                        m.addIdentityNote(note);
                    }
                    merged.add(m);
                    String pair = CanonicalMatchIdentity.pairKey(m);
                    List<IndexedMatch> bucket = byPair.get(pair);
                    if (bucket == null) {
                        bucket = new ArrayList<>();
                        byPair.put(pair, bucket);
                    }
                    bucket.add(m);
                }
            }
        }
        return new MatchIndex(merged);
    }

    /** Same-order and swapped-order candidates for dedupe checks. */
    private static List<IndexedMatch> candidates(
            Map<String, List<IndexedMatch>> byPair, IndexedMatch m) {
        List<IndexedMatch> out = new ArrayList<>();
        List<IndexedMatch> same = byPair.get(CanonicalMatchIdentity.pairKey(m));
        if (same != null) out.addAll(same);
        String swapped = IndexedMatch.teamKey(m.away) + "|"
                + IndexedMatch.teamKey(m.home);
        if (!swapped.equals(CanonicalMatchIdentity.pairKey(m))) {
            List<IndexedMatch> other = byPair.get(swapped);
            if (other != null) out.addAll(other);
        }
        return out;
    }

    /** Every indexed match, in the order they were added. */
    List<IndexedMatch> all() {
        return matches;
    }

    /** Matches that pass every filter, most recent first; undated matches last. */
    List<IndexedMatch> search(Query q) {
        Query query = q == null ? new Query() : q;
        List<String> tokens = tokens(query.text);
        String comp = query.competition == null ? "" : query.competition.trim().toLowerCase(Locale.ROOT);
        List<IndexedMatch> out = new ArrayList<>();
        for (IndexedMatch m : matches) {
            if (!tokens.isEmpty() && !containsAll(haystack(m), tokens)) continue;
            if (!comp.isEmpty() && !m.competition.toLowerCase(Locale.ROOT).contains(comp)) continue;
            if (!query.from.isEmpty() || !query.to.isEmpty()) {
                if (m.date.isEmpty()) continue;
                if (!query.from.isEmpty() && m.date.compareTo(query.from.trim()) < 0) continue;
                if (!query.to.isEmpty() && m.date.compareTo(query.to.trim()) > 0) continue;
            }
            if (query.eventsOnly && m.level() != IndexedMatch.Level.EVENTS) continue;
            out.add(m);
        }
        out.sort(RECENT_FIRST);
        return out;
    }

    /** The n most recent dated matches that have any available source. */
    List<IndexedMatch> latest(int n) {
        List<IndexedMatch> out = new ArrayList<>();
        for (IndexedMatch m : matches) {
            if (!m.date.isEmpty() && m.level() != IndexedMatch.Level.NONE) out.add(m);
        }
        out.sort(RECENT_FIRST);
        return out.size() > n ? new ArrayList<>(out.subList(0, Math.max(0, n))) : out;
    }

    private static final Comparator<IndexedMatch> RECENT_FIRST = (a, b) -> {
        boolean ad = !a.date.isEmpty();
        boolean bd = !b.date.isEmpty();
        if (ad != bd) return ad ? -1 : 1;
        int byDate = b.date.compareTo(a.date);
        return byDate != 0 ? byDate : a.title().compareToIgnoreCase(b.title());
    };

    private static String haystack(IndexedMatch m) {
        // LANE2-MATCHES: nicknames ("Istanbul", "famous") are searchable.
        return (m.home + " " + m.away + " " + m.competition + " " + m.season + " " + m.stage
                + " " + m.date + " " + m.date.replace("-", " ")
                + " " + m.searchAliases).toLowerCase(Locale.ROOT);
    }

    static List<String> tokens(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String t : text.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    private static boolean containsAll(String hay, List<String> tokens) {
        for (String t : tokens) if (!hay.contains(t)) return false;
        return true;
    }

    /** The ISO date n days from an ISO date, or the input unchanged when it does not parse. */
    static String shiftDate(String iso, int days) {
        if (iso == null || !iso.matches("\\d{4}-\\d{2}-\\d{2}")) return iso == null ? "" : iso;
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        c.clear();
        c.set(Integer.parseInt(iso.substring(0, 4)), Integer.parseInt(iso.substring(5, 7)) - 1,
                Integer.parseInt(iso.substring(8, 10)));
        c.add(Calendar.DAY_OF_MONTH, days);
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR),
                c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }
}
