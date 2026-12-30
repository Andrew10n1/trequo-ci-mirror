package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The neutral match record the match search-and-import feature works with.
 *
 * Every source adapter (OpenLigaDB, Highlightly, TheSportsDB) converts its own
 * payload into this shape, so the search UI, the study import and the cache only
 * ever deal with one model. It is deliberately a snapshot: {@link #fetchedAtEpochMs}
 * records when the data was fetched, and {@link #snapshotAgeLabel(long)} says so in
 * the UI — a snapshot must never be presented as live data (see the live-data rule).
 *
 * Scores are {@link Integer} and may be null: a missing score means "unknown", never
 * 0-0. A match whose data came from a community-entered source carries
 * {@link #provisional} until it is finished.
 */
public final class ImportedMatch {

    /** Where this record came from. */
    public enum Source {
        OPENLIGA_DB,
        HIGHLIGHTLY,
        THESPORTSDB
    }

    /** One goal, as reported by the source. Minutes and scorer names come verbatim. */
    public static final class Goal {
        public final int minute;
        public final String scorerName;
        /** "home", "away", or "" when the source does not say which side scored. */
        public final String scoringTeam;
        public final boolean penalty;
        public final boolean ownGoal;
        /** Score after this goal, or -1 when the source does not carry it. */
        public final int homeScoreAfter;
        public final int awayScoreAfter;

        public Goal(int minute, String scorerName, String scoringTeam,
                    boolean penalty, boolean ownGoal, int homeScoreAfter, int awayScoreAfter) {
            this.minute = Math.max(0, minute);
            this.scorerName = scorerName == null ? "" : scorerName;
            this.scoringTeam = scoringTeam == null ? "" : scoringTeam;
            this.penalty = penalty;
            this.ownGoal = ownGoal;
            this.homeScoreAfter = homeScoreAfter;
            this.awayScoreAfter = awayScoreAfter;
        }
    }

    public final Source source;
    /** The source's own match id, as a string (OpenLigaDB matchID, Highlightly match id, …). */
    public final String sourceId;
    /** League shortcut as the source spells it ("bl1", "dfb", "ucl", …); "" when unknown. */
    public final String leagueShortcut;
    public final String leagueName;
    /** Season start year (2025 = 2025/26); 0 when the source does not carry one. */
    public final int season;
    /** Matchday / group order id; 0 when unknown. */
    public final int matchday;
    public final String homeTeam;
    public final String awayTeam;
    public final Integer homeScore;
    public final Integer awayScore;
    public final Integer halfTimeHomeScore;
    public final Integer halfTimeAwayScore;
    /** Kickoff in UTC, ISO-8601 ("2025-08-22T18:30:00Z"); "" when unknown. */
    public final String kickoffUtc;
    public final boolean finished;
    /** True while the result is not final, or while the source itself marks it provisional. */
    public final boolean provisional;
    /** Wall-clock time this snapshot was fetched, epoch millis. */
    public final long fetchedAtEpochMs;
    public final List<Goal> goals;
    /** Team badge/icon URL as supplied by the source; "" when none. May be stale. */
    public final String homeBadgeUrl;
    public final String awayBadgeUrl;
    /** Exact attribution text to show with this record (see MatchSearchImportSources). */
    public final String attribution;

    public ImportedMatch(Source source, String sourceId, String leagueShortcut, String leagueName,
                         int season, int matchday, String homeTeam, String awayTeam,
                         Integer homeScore, Integer awayScore,
                         Integer halfTimeHomeScore, Integer halfTimeAwayScore,
                         String kickoffUtc, boolean finished, boolean provisional,
                         long fetchedAtEpochMs, List<Goal> goals,
                         String homeBadgeUrl, String awayBadgeUrl, String attribution) {
        this.source = source;
        this.sourceId = sourceId == null ? "" : sourceId;
        this.leagueShortcut = leagueShortcut == null ? "" : leagueShortcut;
        this.leagueName = leagueName == null ? "" : leagueName;
        this.season = season;
        this.matchday = matchday;
        this.homeTeam = homeTeam == null ? "" : homeTeam;
        this.awayTeam = awayTeam == null ? "" : awayTeam;
        this.homeScore = homeScore;
        this.awayScore = awayScore;
        this.halfTimeHomeScore = halfTimeHomeScore;
        this.halfTimeAwayScore = halfTimeAwayScore;
        this.kickoffUtc = kickoffUtc == null ? "" : kickoffUtc;
        this.finished = finished;
        this.provisional = provisional || !finished;
        this.fetchedAtEpochMs = fetchedAtEpochMs;
        this.goals = goals == null
                ? Collections.<Goal>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(goals));
        this.homeBadgeUrl = homeBadgeUrl == null ? "" : homeBadgeUrl;
        this.awayBadgeUrl = awayBadgeUrl == null ? "" : awayBadgeUrl;
        this.attribution = attribution == null ? "" : attribution;
    }

    /** "Bayern 6 - 0 Leipzig", or "Bayern vs Leipzig" while the score is unknown. */
    public String scoreline() {
        if (homeScore != null && awayScore != null) {
            return homeTeam + " " + homeScore + " - " + awayScore + " " + awayTeam;
        }
        return homeTeam + " vs " + awayTeam;
    }

    /** Human snapshot-age label for the UI. Never claims the data is live. */
    public static String snapshotAgeLabel(long fetchedAtEpochMs, long nowEpochMs) {
        long ageMs = nowEpochMs - fetchedAtEpochMs;
        if (ageMs < 0) ageMs = 0;
        if (ageMs < 60L * 60 * 1000) return "Fetched under an hour ago";
        if (ageMs < 24L * 60 * 60 * 1000) return "Fetched today";
        long days = ageMs / (24L * 60 * 60 * 1000);
        if (days == 1) return "Fetched yesterday";
        return "Fetched " + days + " days ago";
    }

    /** The label for this record at the given moment. */
    public String snapshotAgeLabel(long nowEpochMs) {
        return snapshotAgeLabel(fetchedAtEpochMs, nowEpochMs);
    }

    /**
     * True when this snapshot should be re-fetched before it is trusted: unfinished
     * matches go stale after one hour, finished matches keep their result but their
     * snapshot age is still labelled (see {@link #snapshotAgeLabel(long)}).
     */
    public boolean isStale(long nowEpochMs) {
        if (finished) return false;
        return nowEpochMs - fetchedAtEpochMs > 60L * 60 * 1000;
    }

    // ---- Cache round-trip (versioned, so the cache format can evolve) ----

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("v", 1);
        o.put("source", source.name());
        o.put("sourceId", sourceId);
        o.put("leagueShortcut", leagueShortcut);
        o.put("leagueName", leagueName);
        o.put("season", season);
        o.put("matchday", matchday);
        o.put("homeTeam", homeTeam);
        o.put("awayTeam", awayTeam);
        if (homeScore != null) o.put("homeScore", homeScore.intValue());
        if (awayScore != null) o.put("awayScore", awayScore.intValue());
        if (halfTimeHomeScore != null) o.put("halfTimeHomeScore", halfTimeHomeScore.intValue());
        if (halfTimeAwayScore != null) o.put("halfTimeAwayScore", halfTimeAwayScore.intValue());
        o.put("kickoffUtc", kickoffUtc);
        o.put("finished", finished);
        o.put("provisional", provisional);
        o.put("fetchedAtEpochMs", fetchedAtEpochMs);
        JSONArray g = new JSONArray();
        for (Goal goal : goals) {
            JSONObject go = new JSONObject();
            go.put("minute", goal.minute);
            go.put("scorerName", goal.scorerName);
            go.put("scoringTeam", goal.scoringTeam);
            go.put("penalty", goal.penalty);
            go.put("ownGoal", goal.ownGoal);
            go.put("homeScoreAfter", goal.homeScoreAfter);
            go.put("awayScoreAfter", goal.awayScoreAfter);
            g.put(go);
        }
        o.put("goals", g);
        o.put("homeBadgeUrl", homeBadgeUrl);
        o.put("awayBadgeUrl", awayBadgeUrl);
        o.put("attribution", attribution);
        return o;
    }

    /** Strict parse: null when the stored blob is present but unreadable, so a caller
     * about to overwrite a cache entry can refuse instead of wiping it (same rule as
     * MatchClipStore.parseStrict). A blank blob parses as null — there is nothing to lose. */
    public static ImportedMatch fromJson(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(raw);
            if (o.optInt("v", 0) != 1) return null;
            Source src;
            try {
                src = Source.valueOf(o.optString("source", ""));
            } catch (IllegalArgumentException e) {
                return null;
            }
            List<Goal> goals = new ArrayList<>();
            JSONArray g = o.optJSONArray("goals");
            for (int i = 0; g != null && i < g.length(); i++) {
                JSONObject go = g.optJSONObject(i);
                if (go == null) continue;
                goals.add(new Goal(
                        go.optInt("minute", 0),
                        go.optString("scorerName", ""),
                        go.optString("scoringTeam", ""),
                        go.optBoolean("penalty", false),
                        go.optBoolean("ownGoal", false),
                        go.optInt("homeScoreAfter", -1),
                        go.optInt("awayScoreAfter", -1)));
            }
            return new ImportedMatch(
                    src,
                    o.optString("sourceId", ""),
                    o.optString("leagueShortcut", ""),
                    o.optString("leagueName", ""),
                    o.optInt("season", 0),
                    o.optInt("matchday", 0),
                    o.optString("homeTeam", ""),
                    o.optString("awayTeam", ""),
                    o.has("homeScore") && !o.isNull("homeScore") ? o.optInt("homeScore") : null,
                    o.has("awayScore") && !o.isNull("awayScore") ? o.optInt("awayScore") : null,
                    o.has("halfTimeHomeScore") && !o.isNull("halfTimeHomeScore") ? o.optInt("halfTimeHomeScore") : null,
                    o.has("halfTimeAwayScore") && !o.isNull("halfTimeAwayScore") ? o.optInt("halfTimeAwayScore") : null,
                    o.optString("kickoffUtc", ""),
                    o.optBoolean("finished", false),
                    o.optBoolean("provisional", false),
                    o.optLong("fetchedAtEpochMs", 0),
                    goals,
                    o.optString("homeBadgeUrl", ""),
                    o.optString("awayBadgeUrl", ""),
                    o.optString("attribution", ""));
        } catch (Exception e) {
            return null;
        }
    }
}
