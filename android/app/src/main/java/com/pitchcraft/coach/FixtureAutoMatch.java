package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Auto-match on fixture pick (resources wiring, 2026-12-24): when the
 * coach picks a fixture from a scores/link catalogue, check the
 * on-device event indexes (StatsBomb missions + cached StatsBomb /
 * Wyscout index rows) for the same fixture before showing Analyse
 * actions, so event data is offered instead of a manual hunt.
 *
 * <p>Pure Java, no network: matching never blocks the match note and
 * never imports by itself. A single exact candidate gets an Import
 * button the coach taps; a fuzzy candidate (swapped home/away, score
 * conflict, or token-similar team name) must be confirmed as the same
 * fixture first; several candidates get a picker; none gets the honest
 * guided video-only / official-clip / 11footy next steps. The matched
 * identity (provider, teams, date, competition) is always shown, and
 * events are never claimed for uncovered fixtures (e.g. Zamalek CAF).
 * Personal education use only; provider labels stay on every row.
 */
final class FixtureAutoMatch {

    enum State { SINGLE_EXACT, SINGLE_FUZZY, MULTIPLE, NONE }

    /** One event-data candidate for the picked fixture. */
    static final class Candidate {
        final IndexedMatch match;
        final String provider;
        final String ref;
        final boolean exact;
        final String why;

        Candidate(IndexedMatch match, String provider, String ref,
                  boolean exact, String why) {
            this.match = match;
            this.provider = provider;
            this.ref = ref;
            this.exact = exact;
            this.why = why;
        }

        /** Identity line always shown before any import is offered. */
        String identityLabel() {
            return provider + ": " + match.title()
                    + (match.scoreText().isEmpty() ? "" : " " + match.scoreText())
                    + (match.date.isEmpty() ? "" : " · " + match.date)
                    + (match.competition.isEmpty() ? "" : " · " + match.competition)
                    + (why.isEmpty() ? "" : " (" + why + ")");
        }

        String key() {
            return provider + "|" + ref;
        }
    }

    static final class Result {
        final State state;
        final List<Candidate> candidates;

        Result(List<Candidate> candidates) {
            this.candidates = candidates;
            this.state = candidates.isEmpty() ? State.NONE
                    : candidates.size() > 1 ? State.MULTIPLE
                    : candidates.get(0).exact ? State.SINGLE_EXACT
                    : State.SINGLE_FUZZY;
        }

        /** Catalogue label key for this state (labels EN/DE in the pack). */
        String labelKey() {
            switch (state) {
                case SINGLE_EXACT: return "events_found";
                case SINGLE_FUZZY: return "confirm_match";
                case MULTIPLE: return "ambiguous_match";
                default: return "no_events";
            }
        }

        /** Plain-words next step; every state has one (zero dead ends). */
        String nextStep() {
            return nextStep(false);
        }

        /** Next step EN+DE (matchlab22): uncertainty in words
            for fuzzy/multiple/none, no data invented. */
        String nextStep(boolean german) {
            switch (state) {
                case SINGLE_EXACT:
                    return german
                            ? "Ereignisdaten gefunden: " + candidates.get(0).identityLabel()
                                    + ". Tippe auf Importieren, um sie auf dieses Ger\u00e4t zu bringen "
                                    + "(pers\u00f6nliche Forschung, Quellenangabe gezeigt)."
                            : "Event data found: " + candidates.get(0).identityLabel()
                                    + ". Tap Import to bring it onto this device "
                                    + "(personal research, attribution shown).";
                case SINGLE_FUZZY:
                    return german
                            ? "M\u00f6gliche Ereignisdaten, nicht sicher: "
                                    + candidates.get(0).identityLabel()
                                    + ". Best\u00e4tige vor dem Import, dass es dasselbe Spiel ist, "
                                    + "oder fahre gef\u00fchrt nur mit Video fort."
                            : "Possible event data, not certain: "
                                    + candidates.get(0).identityLabel()
                                    + ". Confirm this is the same fixture before "
                                    + "importing, or continue guided video-only.";
                case MULTIPLE:
                    return german
                            ? candidates.size() + " m\u00f6gliche Ereignisdaten-Treffer. "
                                    + "W\u00e4hle den, der dieses Spiel ist, oder lehne alle ab "
                                    + "und fahre gef\u00fchrt nur mit Video fort."
                            : candidates.size() + " possible event-data matches. "
                                    + "Pick the one that is this fixture, or decline "
                                    + "all and continue guided video-only.";
                default:
                    return german
                            ? "Keine Ereignisdaten f\u00fcr dieses Spiel in den StatsBomb-/Wyscout-"
                                    + "Verzeichnissen auf dem Ger\u00e4t. Weiter: gef\u00fchrte Nur-Video-"
                                    + "Analyse, offizielle Clip-Suche oder 11footy unten \u2014 "
                                    + "keine Daten werden erfunden."
                            : "No event data for this fixture in the on-device "
                                    + "StatsBomb/Wyscout indexes. Next: guided "
                                    + "video-only analysis, official clip search, or "
                                    + "11footy below — no data will be invented.";
            }
        }
    }

    private FixtureAutoMatch() {}

    /**
     * Match {@code picked} against candidate index rows. Only rows with
     * an available EVENTS source count; duplicates by provider+ref are
     * collapsed, exact candidates sort before fuzzy ones.
     */
    static Result match(IndexedMatch picked, List<IndexedMatch> indexRows) {
        Map<String, Candidate> byKey = new LinkedHashMap<>();
        if (picked != null && indexRows != null) {
            for (IndexedMatch row : indexRows) {
                if (row == null) continue;
                Candidate c = classify(picked, row);
                if (c != null && !byKey.containsKey(c.key())) {
                    byKey.put(c.key(), c);
                }
            }
        }
        List<Candidate> out = new ArrayList<>(byKey.values());
        out.sort((a, b) -> a.exact == b.exact ? 0 : a.exact ? -1 : 1);
        return new Result(out);
    }

    private static Candidate classify(IndexedMatch picked, IndexedMatch row) {
        SourceAvailability events = null;
        for (SourceAvailability s : row.sources()) {
            if (s.available && s.kind == SourceAvailability.Kind.EVENTS
                    && !s.ref.isEmpty()) {
                events = s;
                break;
            }
        }
        if (events == null) return null;
        if (!CanonicalMatchIdentity.datesCompatible(picked.date, row.date)) {
            return null;
        }
        String ph = CanonicalMatchIdentity.teamKey(picked.home);
        String pa = CanonicalMatchIdentity.teamKey(picked.away);
        String rh = CanonicalMatchIdentity.teamKey(row.home);
        String ra = CanonicalMatchIdentity.teamKey(row.away);
        boolean sameOrder = ph.equals(rh) && pa.equals(ra);
        boolean swapped = !sameOrder && ph.equals(ra) && pa.equals(rh);
        String provider = "statsbomb".equals(events.sourceId) ? "StatsBomb"
                : "wyscout".equals(events.sourceId) ? "Wyscout"
                : events.sourceId;
        if (sameOrder) {
            if (CanonicalMatchIdentity.scoresConflict(picked, row)) {
                return new Candidate(row, provider, events.ref, false,
                        "sources disagree on the score — confirm first");
            }
            if (picked.date.isEmpty() || row.date.isEmpty()) {
                return new Candidate(row, provider, events.ref, false,
                        "one side is undated — confirm first");
            }
            return new Candidate(row, provider, events.ref, true, "");
        }
        if (swapped) {
            return new Candidate(row, provider, events.ref, false,
                    "home/away swapped in this source — confirm first");
        }
        // Fuzzy: one team alias-equal, the other token-similar, same date
        // window. Never auto-imported; the coach confirms identity.
        boolean oneEqual = ph.equals(rh) || pa.equals(ra)
                || ph.equals(ra) || pa.equals(rh);
        boolean otherSimilar = similar(ph, rh) || similar(pa, ra)
                || similar(ph, ra) || similar(pa, rh);
        if (oneEqual && otherSimilar
                && !picked.date.isEmpty() && !row.date.isEmpty()) {
            return new Candidate(row, provider, events.ref, false,
                    "team name differs slightly — confirm first");
        }
        return null;
    }

    /** Token-similar team keys: one contains the other (min length 5). */
    private static boolean similar(String a, String b) {
        if (a.isEmpty() || b.isEmpty() || a.equals(b)) return false;
        String shorter = a.length() <= b.length() ? a : b;
        String longer = a.length() <= b.length() ? b : a;
        return shorter.length() >= 5 && longer.contains(shorter);
    }
}
