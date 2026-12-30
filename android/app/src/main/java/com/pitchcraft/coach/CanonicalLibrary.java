package com.pitchcraft.coach;

/* Canonical case library of 12 real matches (top-5 item 4, 5 Dec 2026; spec
   ENHANCEMENTS-2026-12-05.md P0-5 / depth.md P0-2). File assets/canonical_library.json,
   same bundled-asset pattern as StudyMatches (schemaVersion 1, explicit State, fail-soft
   load). Every match id was verified live from the StatsBomb matches index at
   github.com/hudl/open-data on 5 Dec 2026, and every anchored moment event id was resolved
   against the downloaded data/events/{match_id}.json file - see the lane record for the
   verification table. Licence: StatsBomb Open Data, StatsBomb Public Data User
   Agreement (no CC licence; the earlier CC BY-NC-SA 4.0 claim was wrong, corrected 5 Dec 2026).
   Train/test split: these 12 are the TRAINING set, reused deep across skills, Decision
   Trainer, Match Study and simulator opponent profiles. Transfer is measured only on matches
   OUTSIDE this list (see TransferProtocol / transfer_bank.json); a match in this list must
   never be used as a transfer item. Full event data is fetched live per match on demand
   (StatsBombRefresh, same live-fetch + fail-soft rule as the rest of the app); only the
   France-Croatia 2018 trimmed sample ships bundled. Clip links: only the two FIFA full
   matches have a verified per-match YouTube id (clipVerified); the rest are competition
   archive link-outs (FIFA+ / UEFA.tv) or null where no verified link exists. */

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class CanonicalLibrary {
    static final String ASSET_NAME = "canonical_library.json";
    /** The library is exactly 12 matches; a file with a different count is not this library. */
    static final int EXPECTED_MATCHES = 12;
    static final String LICENCE = "StatsBomb Open Data, StatsBomb Public Data User Agreement";
    static final String SOURCE_URL = "https://github.com/hudl/open-data";

    static final class Moment {
        int minute;
        String eventId = "";
        String type = "";
        String player = "";
        String team = "";
        String description = "";
        /** Official clip for this moment (match video or archive link-out), or "" when none
         * is verified on file. Never an invented video id. */
        String clipUrl = "";
        boolean clipVerified;
    }

    static final class Match {
        long matchId;
        String home = "", away = "", competition = "", season = "", stage = "", date = "";
        int homeScore = -1, awayScore = -1;
        String archetype = "", archetypeNote = "", brief = "", teaches = "", dataNote = "";
        String clipUrl = "";
        boolean clipVerified;
        String clipNote = "";
        String source = "", eventsUrl = "";
        final List<Moment> moments = new ArrayList<>();

        String title() {
            return home + " v " + away;
        }

        String scoreLine() {
            return homeScore < 0 || awayScore < 0 ? "" : homeScore + "–" + awayScore;
        }
    }

    /** Why the list is what it is. Callers show an explicit line instead of failing invisibly. */
    enum State { NOT_LOADED, MISSING_ASSET, INVALID_ASSET, EMPTY, READY }

    private static final List<Match> ALL = new ArrayList<>();
    private static boolean assetsTried;
    private static State state = State.NOT_LOADED;

    static synchronized State state() {
        return state;
    }

    /** One line for an unexpected state, or "" when READY. */
    static synchronized String stateLine() {
        switch (state) {
            case MISSING_ASSET: return "Canonical library is not bundled in this build.";
            case INVALID_ASSET: return "Canonical library could not be read.";
            case EMPTY: return "Canonical library is empty.";
            default: return "";
        }
    }

    static synchronized void ensureLoaded(android.content.Context context) {
        if (assetsTried) return;
        assetsTried = true;
        try (java.io.InputStream in = context.getAssets().open(ASSET_NAME)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            load(new JSONObject(out.toString("UTF-8")));
        } catch (java.io.FileNotFoundException e) {
            state = State.MISSING_ASSET;
        } catch (Exception e) {
            ALL.clear();
            state = State.INVALID_ASSET;
        }
    }

    /** Parse the bundled file. A match needs a non-zero id and both teams; a moment needs an
     * event id. Anything else is skipped, never invented: a moment without an event id is not
     * a moment. */

    /** Read a string field, treating JSON null as "": Android's JSONObject.optString
     * coerces JSONObject.NULL to the literal string "null", while the reference
     * org.json jar returns the fallback — so a bare optString is runtime-dependent
     * for any field the file leaves null (clipUrl here). isNull agrees on both
     * runtimes, so guard on it and delegate the rest to optString (keeps its
     * coercion of numbers/booleans and its fallback for missing keys). */
    private static String str(JSONObject o, String key, String fallback) {
        return o.isNull(key) ? fallback : o.optString(key, fallback);
    }

    static synchronized void load(JSONObject file) {
        ALL.clear();
        if (file == null || file.optInt("schemaVersion", 0) != 1) { state = State.INVALID_ASSET; return; }
        JSONArray array = file.optJSONArray("matches");
        if (array == null) { state = State.INVALID_ASSET; return; }
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) continue;
            Match m = new Match();
            m.matchId = o.optLong("matchId", 0);
            m.home = str(o, "home", "");
            m.away = str(o, "away", "");
            if (m.matchId == 0 || m.home.isEmpty() || m.away.isEmpty()) continue;
            m.competition = str(o, "competition", "");
            m.season = str(o, "season", "");
            m.stage = str(o, "stage", "");
            m.date = str(o, "date", "");
            m.homeScore = o.optInt("homeScore", -1);
            m.awayScore = o.optInt("awayScore", -1);
            m.archetype = str(o, "archetype", "");
            m.archetypeNote = str(o, "archetypeNote", "");
            m.brief = str(o, "brief", "");
            m.teaches = str(o, "teaches", "");
            m.dataNote = str(o, "dataNote", "");
            m.clipUrl = str(o, "clipUrl", "");
            m.clipVerified = o.optBoolean("clipVerified", false);
            m.clipNote = str(o, "clipNote", "");
            m.source = str(o, "source", "");
            m.eventsUrl = str(o, "eventsUrl", "");
            JSONArray moments = o.optJSONArray("moments");
            if (moments != null) {
                for (int j = 0; j < moments.length(); j++) {
                    JSONObject mo = moments.optJSONObject(j);
                    if (mo == null) continue;
                    Moment moment = new Moment();
                    moment.eventId = str(mo, "eventId", "");
                    if (moment.eventId.isEmpty()) continue;
                    moment.minute = mo.optInt("minute", 0);
                    moment.type = str(mo, "type", "");
                    moment.player = str(mo, "player", "");
                    moment.team = str(mo, "team", "");
                    moment.description = str(mo, "description", "");
                    moment.clipUrl = str(mo, "clipUrl", "");
                    moment.clipVerified = mo.optBoolean("clipVerified", false);
                    m.moments.add(moment);
                }
            }
            ALL.add(m);
        }
        state = ALL.isEmpty() ? State.EMPTY : State.READY;
    }

    /** All matches, in file order. Never null. */
    static synchronized List<Match> all() {
        return Collections.unmodifiableList(new ArrayList<>(ALL));
    }

    static synchronized Match byId(long matchId) {
        for (Match m : ALL) if (m.matchId == matchId) return m;
        return null;
    }

    /** The 12 match ids, in file order. Never null. */
    static synchronized Set<Long> canonicalIds() {
        Set<Long> ids = new HashSet<>();
        for (Match m : ALL) ids.add(m.matchId);
        return ids;
    }

    /** True when the match is one of the 12 (the training set). A transfer item must never
     * use a canonical match; callers check this before admitting an item. */
    static synchronized boolean isCanonical(long matchId) {
        for (Match m : ALL) if (m.matchId == matchId) return true;
        return false;
    }

    /** Anchored moments for a match, in file order. Never null. */
    static synchronized List<Moment> momentsFor(long matchId) {
        Match m = byId(matchId);
        if (m == null) return Collections.emptyList();
        return Collections.unmodifiableList(new ArrayList<>(m.moments));
    }

    /**
     * A stored-match stub carrying the library entry's meta (id, date, competition, season,
     * stage, teams, scores) and no events, so the existing live-fetch path
     * (StatsBombRefresh.refreshSync) can fetch the full event data on demand. The stub is
     * never saved as a match itself: refreshSync builds the normalized object from this meta
     * plus the fresh events. Null when the match is not in the library.
     */
    static synchronized StatsBombStore.Match storedStub(long matchId) {
        Match m = byId(matchId);
        if (m == null) return null;
        StatsBombStore.Match stub = new StatsBombStore.Match();
        stub.id = m.matchId;
        stub.date = m.date;
        stub.competition = m.competition;
        stub.season = m.season;
        stub.stage = m.stage;
        stub.homeTeam = m.home;
        stub.awayTeam = m.away;
        if (m.homeScore >= 0) stub.homeScore = m.homeScore;
        if (m.awayScore >= 0) stub.awayScore = m.awayScore;
        return stub;
    }

    /** Test-only reset: clears the loaded list so a test can load a fixture or the asset afresh. */
    static synchronized void resetForTests() {
        ALL.clear();
        assetsTried = false;
        state = State.NOT_LOADED;
    }
}
