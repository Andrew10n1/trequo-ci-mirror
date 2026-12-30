package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the StatsBomb open-data catalogue (already parsed by {@link StatsBombCatalogue}) into
 * index entries (match search, 16 Dec 2026). A match with {@code match_status} "available" has
 * event data; any other catalogue match is listed but marked as not available.
 */
final class StatsBombMatchIndex {

    static final String SOURCE_ID = "statsbomb";

    private StatsBombMatchIndex() {
    }

    static List<IndexedMatch> fromCatalogue(List<StatsBombCatalogue.CatalogueMatch> catalogue) {
        List<IndexedMatch> out = new ArrayList<>();
        if (catalogue == null) return out;
        for (StatsBombCatalogue.CatalogueMatch c : catalogue) {
            if (c == null) continue;
            String date = c.date == null ? "" : c.date.length() >= 10 ? c.date.substring(0, 10) : "";
            IndexedMatch m = new IndexedMatch(date, c.competitionName, c.seasonName, c.stage,
                    c.homeTeam, c.awayTeam, c.homeScore, c.awayScore);
            boolean hasEvents = c.hasData();
            m.addSource(new SourceAvailability(SOURCE_ID, SourceAvailability.Kind.EVENTS, hasEvents,
                    String.valueOf(c.matchId), "https://github.com/hudl/open-data",
                    hasEvents ? "Open event data"
                            : "In the StatsBomb catalogue, but no event data yet"));
            out.add(m);
        }
        return out;
    }
}
