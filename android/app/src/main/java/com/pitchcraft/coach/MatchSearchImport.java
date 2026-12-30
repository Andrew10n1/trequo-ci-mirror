package com.pitchcraft.coach;

/**
 * Orchestration for match search-and-import (5 Dec 2026; see
 * docs/match-search/search-design-2026-12-05.md and RECORD-2026-12-05.md §5).
 *
 * <p>The three steps, in order: (1) FIND THE FIXTURE — {@link FixtureSearch} (API-Football
 * or football-data.org) or the StatsBomb catalogue itself; (2) SUPPLY THE EVENT DATA —
 * StatsBomb via the existing {@link StatsBombRefresh} workbench, or 11footy via
 * {@link ElevenFooty}; (3) FIND THE OFFICIAL VIDEO — {@link YouTubeVideoSearch} plus the
 * existing oEmbed check ({@link StudyMatchVerification}).
 *
 * <p>Rules enforced here, not in the UI:
 * <ul>
 *   <li>A match with no event data cannot be imported as a data match. It may be saved as
 *       a video-only entry IF an official video exists — labelled as such.</li>
 *   <li>An import never invents data: a refused import returns a reason, never an empty
 *       match.</li>
 *   <li>Every import writes one {@link ImportedMatches.Record} (source, snapshot age,
 *       licence, coverage note) alongside the event data in {@link StatsBombStore}.</li>
 *   <li>Re-importing the same (source, match) replaces the old record and the old data —
 *       a re-fetch after a new snapshot release upgrades the match, it never duplicates it.</li>
 * </ul>
 *
 * <p>Pure Java on purpose: no Android classes, no network calls in this class — the caller
 * fetches (through the proxy or with a user key) and hands this class the fetched bodies.
 * Covered by a plain JUnit test with no Robolectric runner.
 */
final class MatchSearchImport {

    enum Outcome { IMPORTED, VIDEO_ONLY, REFUSED, FAILED }

    static final class Result {
        Outcome outcome = Outcome.FAILED;
        /** Plain-words reason for REFUSED / FAILED — shown to the user, never a stack trace. */
        String reason = "";
        ImportedMatches.Record record;
        StatsBombStore.Match match;
    }

    private final StatsBombStore store;
    private final ImportedMatches imported;

    MatchSearchImport(KeyValueStore kv) {
        this.store = new StatsBombStore(kv);
        this.imported = new ImportedMatches(kv);
    }

    MatchSearchImport(StatsBombStore store, ImportedMatches imported) {
        this.store = store;
        this.imported = imported;
    }

    /**
     * Step 2 for StatsBomb: the caller fetched the events JSON from
     * {@link StatsBombCatalogue#eventsUrl} (or the existing {@link StatsBombRefresh} did).
     * The catalogue match must have data (match_status "available"); anything else is
     * refused, not imported empty. The existing refresh workbench does the save, so the
     * analysis suite runs on the imported match exactly as on the bundled sample.
     */
    Result importStatsBomb(StatsBombCatalogue.CatalogueMatch catalogue, String eventsJson, long nowMs) {
        Result r = new Result();
        if (catalogue == null || !catalogue.hasData()) {
            r.outcome = Outcome.REFUSED;
            r.reason = "This match has no StatsBomb event data — only matches in the free "
                    + "StatsBomb catalogue can be imported with data.";
            return r;
        }
        if (eventsJson == null || eventsJson.trim().isEmpty()) {
            r.outcome = Outcome.FAILED;
            r.reason = "Could not download the match data. Check the connection and try again.";
            return r;
        }
        StatsBombStore.Match meta = new StatsBombStore.Match();
        meta.id = catalogue.matchId;
        meta.date = catalogue.date;
        meta.competition = catalogue.competitionName;
        meta.season = catalogue.seasonName;
        meta.stage = catalogue.stage;
        meta.homeTeam = catalogue.homeTeam;
        meta.awayTeam = catalogue.awayTeam;
        meta.homeScore = catalogue.homeScore;
        meta.awayScore = catalogue.awayScore;
        final String body = eventsJson;
        StatsBombRefresh.Result refreshed = StatsBombRefresh.refreshSync(store, meta,
                new StatsBombRefresh.Fetcher() {
                    @Override
                    public String fetch(String url) {
                        return body;
                    }
                });
        if (refreshed != StatsBombRefresh.Result.REFRESHED) {
            r.outcome = Outcome.FAILED;
            r.reason = "Could not import the match data (" + refreshed + ").";
            return r;
        }
        StatsBombStore.Match saved = null;
        for (StatsBombStore.Match m : store.all()) {
            if (m != null && m.id == catalogue.matchId) { saved = m; break; }
        }
        ImportedMatches.Record rec = recordFor(MatchDataSources.STATS_BOMB,
                String.valueOf(catalogue.matchId), catalogue.matchId,
                catalogue.homeTeam, catalogue.awayTeam, catalogue.date,
                catalogue.competitionName, catalogue.seasonName,
                "", StatsBombCatalogue.LICENCE, nowMs);
        rec.coverageNote = "StatsBomb: " + MatchDataSources.Coverage.statsBomb().summary() + ".";
        if (!imported.save(rec)) {
            r.outcome = Outcome.FAILED;
            r.reason = "The match data saved, but its import record did not. Re-import to repair.";
            return r;
        }
        r.outcome = Outcome.IMPORTED;
        r.record = rec;
        r.match = saved;
        return r;
    }

    /**
     * Step 2 for 11footy: the caller extracted the five CSVs from one competition part
     * (cap {@link ElevenFooty#MAX_ZIP_BYTES}) and hands them here. Refusals carry the
     * reason (not a result, no shots); a score mismatch is recorded on the record, never
     * hidden and never fixed by inventing a goal.
     */
    Result importElevenFooty(ElevenFooty.FootyMatch footyMatch, String shotsCsv,
                             String cardsCsv, String teamsCsv, String playersCsv,
                             ElevenFooty.Snapshot snapshot, long nowMs) {
        Result r = new Result();
        if (footyMatch == null) {
            r.outcome = Outcome.REFUSED;
            r.reason = "No match selected.";
            return r;
        }
        ElevenFooty.ImportResult ir = ElevenFooty.importMatch(footyMatch,
                ElevenFooty.shotsFor(ElevenFooty.parseShots(shotsCsv), footyMatch.matchId),
                ElevenFooty.parseCards(cardsCsv, footyMatch.matchId),
                ElevenFooty.parseTeams(teamsCsv),
                ElevenFooty.parsePlayers(playersCsv),
                snapshot);
        if (ir.refusal != null) {
            r.outcome = Outcome.REFUSED;
            r.reason = ir.refusal;
            return r;
        }
        String json = ElevenFooty.toNormalizedJson(ir.match);
        if (json.isEmpty() || store.save(json) == null) {
            r.outcome = Outcome.FAILED;
            r.reason = "Could not save the imported match data.";
            return r;
        }
        ImportedMatches.Record rec = recordFor(MatchDataSources.ELEVEN_FOOTY, footyMatch.matchId,
                ir.match.id,
                ir.match.homeTeam, ir.match.awayTeam, ir.match.date,
                ir.match.competition, ir.match.season,
                ElevenFooty.snapshotLabel(snapshot), ElevenFooty.LICENCE, nowMs);
        rec.coverageNote = ElevenFooty.ImportResult.COVERAGE_NOTE;
        rec.scoreMismatch = ir.scoreMismatch;
        if (!imported.save(rec)) {
            r.outcome = Outcome.FAILED;
            r.reason = "The match data saved, but its import record did not. Re-import to repair.";
            return r;
        }
        r.outcome = Outcome.IMPORTED;
        r.record = rec;
        r.match = ir.match;
        return r;
    }

    /**
     * Step 2 for a bulk adapter (openplay / Wyscout / IMPECT — integration lane,
     * 5 Dec 2026): the adapter imports the fixture's events through the given
     * fetcher, the match is saved under its namespaced store key
     * ({@link BulkEventSources#namespacedMatchId}), and one
     * {@link ImportedMatches.Record} is written with (source, sourceMatchId) as the
     * global key. A refused import returns its reason, never an empty match.
     * IMPECT packing/xT ride along in {@link BulkEventSources.DetailedImport} but are
     * not persisted yet — there is no per-event value store in this pass (see RECORD).
     */
    Result importBulk(MatchDataSources.EventDataSource adapter, FixtureSearch.Fixture fixture,
                      StatsBombRefresh.Fetcher fetcher, long nowMs) {
        Result r = new Result();
        if (adapter == null || fixture == null || fetcher == null) {
            r.outcome = Outcome.REFUSED;
            r.reason = "No match selected.";
            return r;
        }
        StatsBombStore.Match match;
        try {
            match = adapter.importMatch(fixture, fetcher);
        } catch (Exception e) {
            r.outcome = Outcome.FAILED;
            r.reason = "Could not import the match data.";
            return r;
        }
        if (match == null) {
            r.outcome = Outcome.REFUSED;
            String reason = adapter.lastReason();
            r.reason = reason == null || reason.isEmpty()
                    ? "This source has no data for the match." : reason;
            return r;
        }
        String json = ElevenFooty.toNormalizedJson(match);
        if (json.isEmpty() || store.save(json) == null) {
            r.outcome = Outcome.FAILED;
            r.reason = "Could not save the imported match data.";
            return r;
        }
        ImportedMatches.Record rec = recordFor(adapter.sourceId(), fixture.sourceFixtureId,
                match.id,
                match.homeTeam, match.awayTeam, match.date,
                match.competition, match.season,
                BulkSnapshot.ageLabel(adapter.datasetRelease(), match.refreshedAtMs),
                adapter.licenceNote(), nowMs);
        rec.coverageNote = adapter.coverage().note;
        if (!imported.save(rec)) {
            r.outcome = Outcome.FAILED;
            r.reason = "The match data saved, but its import record did not. Re-import to repair.";
            return r;
        }
        r.outcome = Outcome.IMPORTED;
        r.record = rec;
        r.match = match;
        return r;
    }

    /**
     * Step 3 / video-only: a match with no event data may be saved as a video-only entry
     * IF an official video exists. {@code verified} must be the result of the existing
     * oEmbed check ({@link StudyMatchVerification}) — an unverified id is never saved.
     * A data match can also be paired with a video afterwards through
     * {@link #pairVideo}.
     */
    Result saveVideoOnly(FixtureSearch.Fixture fixture, String youtubeId, boolean verified, long nowMs) {
        Result r = new Result();
        if (fixture == null || fixture.homeTeam.isEmpty() || fixture.awayTeam.isEmpty()) {
            r.outcome = Outcome.REFUSED;
            r.reason = "No match selected.";
            return r;
        }
        if (!verified || !YouTubeUrl.isValidId(youtubeId)) {
            r.outcome = Outcome.REFUSED;
            r.reason = "No official, embeddable video was found for this match.";
            return r;
        }
        ImportedMatches.Record rec = recordFor(fixture.source.isEmpty() ? "fixture" : fixture.source,
                fixture.sourceFixtureId.isEmpty() ? fixture.title() : fixture.sourceFixtureId,
                0, fixture.homeTeam, fixture.awayTeam, fixture.date,
                fixture.competition, fixture.season, "", "", nowMs);
        rec.videoOnly = true;
        rec.youtubeId = youtubeId;
        rec.coverageNote = "Video only — no event data.";
        if (!imported.save(rec)) {
            r.outcome = Outcome.FAILED;
            r.reason = "Could not save the video entry.";
            return r;
        }
        r.outcome = Outcome.VIDEO_ONLY;
        r.record = rec;
        return r;
    }

    /** Pairs an already-imported data match with a verified official video. */
    boolean pairVideo(ImportedMatches.Record record, String youtubeId, boolean verified) {
        if (record == null || !verified || !YouTubeUrl.isValidId(youtubeId)) return false;
        record.youtubeId = youtubeId;
        return imported.save(record);
    }

    private static ImportedMatches.Record recordFor(String sourceId, String sourceMatchId,
                                                    long storeMatchId, String home, String away,
                                                    String date, String competition, String season,
                                                    String snapshotLabel, String licence,
                                                    long nowMs) {
        ImportedMatches.Record rec = new ImportedMatches.Record();
        rec.sourceId = sourceId;
        rec.sourceMatchId = sourceMatchId;
        rec.storeMatchId = storeMatchId;
        rec.homeTeam = home;
        rec.awayTeam = away;
        rec.date = date;
        rec.competition = competition;
        rec.season = season;
        rec.importedAtMs = nowMs;
        rec.snapshotLabel = snapshotLabel;
        rec.licence = licence;
        return rec;
    }
}
