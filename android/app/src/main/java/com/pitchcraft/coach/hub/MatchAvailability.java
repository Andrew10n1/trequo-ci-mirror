package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

/**
 * R1/R14: what a picked match actually offers, said before the owner commits,
 * plus last-watched/recent ordering and fixture-search result classification.
 * Pure logic over caller-supplied facts; it invents no match, source or data.
 */
public final class MatchAvailability {

    public enum DataKind { EVENTS, TRACKING, OFFICIAL_VIDEO, REPORT, PUBLISHED_STATS, YOUR_TAGS }

    /** Availability of one match. {@code lastWatchedEpochMs} 0 means never watched. */
    public record Match(String id, String title, List<DataKind> available, long lastWatchedEpochMs) {
        public Match {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(title, "title");
            available = available == null ? List.of() : List.copyOf(available);
        }
        public boolean has(DataKind kind) { return available.contains(kind); }
        public boolean hasAnyData() { return !available.isEmpty(); }
    }

    private MatchAvailability() {}

    /** Plain label, e.g. "Events · Official video". No data says so plainly (R1 acceptance). */
    public static String label(Match match) {
        Objects.requireNonNull(match, "match");
        if (!match.hasAnyData()) return "No data for this match yet";
        List<String> parts = new ArrayList<>();
        for (DataKind kind : DataKind.values()) {
            if (match.has(kind)) parts.add(display(kind));
        }
        return String.join(" · ", parts);
    }

    /** Next step offered instead of an empty screen. Tagging is optional, never a prerequisite (R14). */
    public static String nextStep(Match match) {
        Objects.requireNonNull(match, "match");
        if (match.has(DataKind.EVENTS) || match.has(DataKind.TRACKING)) {
            return "Open the pitch analysis";
        }
        if (match.has(DataKind.OFFICIAL_VIDEO)) {
            return "Watch the official video and take notes beside it";
        }
        if (match.has(DataKind.REPORT) || match.has(DataKind.PUBLISHED_STATS)) {
            return "Study the report and published stats";
        }
        if (match.has(DataKind.YOUR_TAGS)) return "Review your tags for this match";
        return "No event, tracking or video source is verified for this match. "
                + "Search another fixture, or add your own tags while you watch it elsewhere.";
    }

    public static String display(DataKind kind) {
        return switch (kind) {
            case EVENTS -> "Events";
            case TRACKING -> "Tracking";
            case OFFICIAL_VIDEO -> "Official video";
            case REPORT -> "Report";
            case PUBLISHED_STATS -> "Published stats";
            case YOUR_TAGS -> "Your tags";
        };
    }

    /** Most recently watched first; never-watched excluded; duplicate ids keep the newest entry. */
    public static List<Match> recent(List<Match> matches, int limit) {
        if (matches == null || limit <= 0) return List.of();
        LinkedHashMap<String, Match> byId = new LinkedHashMap<>();
        for (Match m : matches) {
            if (m == null || m.lastWatchedEpochMs() <= 0) continue;
            Match old = byId.get(m.id());
            if (old == null || m.lastWatchedEpochMs() > old.lastWatchedEpochMs()) byId.put(m.id(), m);
        }
        List<Match> out = new ArrayList<>(byId.values());
        out.sort(Comparator.comparingLong(Match::lastWatchedEpochMs).reversed()
                .thenComparing(Match::id));
        return List.copyOf(out.subList(0, Math.min(limit, out.size())));
    }

    public static Match lastWatched(List<Match> matches) {
        List<Match> r = recent(matches, 1);
        return r.isEmpty() ? null : r.get(0);
    }

    public enum SearchOutcome { EXACT, MULTIPLE_CANDIDATES, NO_MATCH, OFFLINE_OR_STALE, REGION_OR_ACCOUNT_RESTRICTED }

    /**
     * R14 classification. A restricted or stale result is never silently
     * substituted with another fixture: the outcome itself is what UI shows.
     */
    public static SearchOutcome classify(int candidateCount, boolean exactFixtureVerified,
                                         boolean offlineOrStale, boolean regionOrAccountRestricted) {
        if (regionOrAccountRestricted) return SearchOutcome.REGION_OR_ACCOUNT_RESTRICTED;
        if (candidateCount <= 0) return offlineOrStale ? SearchOutcome.OFFLINE_OR_STALE : SearchOutcome.NO_MATCH;
        if (candidateCount == 1 && exactFixtureVerified) return SearchOutcome.EXACT;
        return SearchOutcome.MULTIPLE_CANDIDATES;
    }

    public static String outcomeMessage(SearchOutcome outcome) {
        return switch (outcome) {
            case EXACT -> "Exact fixture found";
            case MULTIPLE_CANDIDATES -> "Several fixtures match — pick the exact one; none is substituted for you";
            case NO_MATCH -> "No fixture found for that search";
            case OFFLINE_OR_STALE -> "Offline or stale results — this may not be the full catalogue";
            case REGION_OR_ACCOUNT_RESTRICTED -> "This fixture is region or account restricted on its official source";
        };
    }
}
