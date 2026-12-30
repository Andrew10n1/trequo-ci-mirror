package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the match index the Analyse search screen reads (R1, R2, R14, R19). Pure logic: it joins the matches that
 * need no network, so search always has something to show and works offline.
 * <ul>
 *   <li>Club matches with link-only sources (Zamalek, Koora first).</li>
 *   <li>The bundled World Cup 2018 final, which has StatsBomb open events on the device.</li>
 *   <li>Matches the coach already imported.</li>
 *   <li>Any extra batch the caller fetched (for example the StatsBomb catalogue for one competition).</li>
 * </ul>
 */
final class AnalyseIndex {

    private AnalyseIndex() {
    }

    /** The bundled sample: France 4-2 Croatia, 2018 World Cup final (StatsBomb match 8658). */
    static IndexedMatch bundledFinal() {
        IndexedMatch m = new IndexedMatch("2018-07-15", "FIFA World Cup", "2018", "Final",
                "France", "Croatia", 4, 2);
        m.addSource(new SourceAvailability("statsbomb", SourceAvailability.Kind.EVENTS, true,
                String.valueOf(StatsBombStore.SAMPLE_MATCH_ID), "https://github.com/hudl/open-data",
                "Event data on this device — StatsBomb personal research only; "
                        + "remove or get permission before distributing a build containing it",
                StatsBombStore.SAMPLE_MATCH_ID));
        return m;
    }

    /**
     * D-08: every imported match with event data comes back, source-labelled
     * (StatsBomb, Wyscout, 11footy, ...). Video-only entries are skipped here
     * (they have no events to analyse); an unregistered source id is skipped
     * rather than trusted. Provenance stamp: import date + snapshot label.
     */
    static List<IndexedMatch> fromImported(List<ImportedMatches.Record> records) {
        List<IndexedMatch> out = new ArrayList<>();
        if (records == null) return out;
        for (ImportedMatches.Record r : records) {
            if (r == null || r.videoOnly || r.storeMatchId <= 0) continue;
            String stamp = r.importedAtMs > 0
                    ? "Imported " + new java.text.SimpleDateFormat("yyyy-MM-dd",
                            java.util.Locale.ROOT).format(new java.util.Date(r.importedAtMs))
                    : "Imported on this device";
            if (r.snapshotLabel != null && !r.snapshotLabel.isEmpty()) {
                stamp += " · " + r.snapshotLabel;
            }
            try {
                IndexedMatch m = new IndexedMatch(r.date, r.competition, r.season, "",
                        r.homeTeam, r.awayTeam, null, null);
                // D-08: carry the store id so the pick opens the imported
                // events whatever the source (Wyscout, 11footy, StatsBomb).
                m.addSource(new SourceAvailability(r.sourceId,
                        SourceAvailability.Kind.EVENTS, true, r.sourceMatchId, "",
                        stamp + " · event data on this device"
                                + (r.coverageNote == null || r.coverageNote.isEmpty()
                                ? "" : " · " + r.coverageNote),
                        r.storeMatchId));
                out.add(m);
            } catch (IllegalArgumentException unregistered) {
                // Source no longer in the register: skip, never invent a label.
            }
        }
        return out;
    }

    static MatchIndex build(List<ImportedMatches.Record> imported, List<IndexedMatch> fetched) {
        List<List<IndexedMatch>> batches = new ArrayList<>();
        batches.add(ClubLinkMatches.all());
        List<IndexedMatch> sample = new ArrayList<>();
        sample.add(bundledFinal());
        batches.add(sample);
        // LANE2-MATCHES: famous catalogue is always in the index
        // (offline), so "Istanbul"/"famous"/"Zamalek 2020" find it.
        batches.add(FamousMatches.all());
        batches.add(fromImported(imported));
        if (fetched != null) batches.add(fetched);
        return MatchIndex.build(batches);
    }
}
