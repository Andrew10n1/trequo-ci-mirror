package com.pitchcraft.coach;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * One study match: the LINK between a video and its StatsBomb event data. Picking a study
 * match loads BOTH together — a session is never video-only or data-only, so the timeline and
 * the pitch always have the same match behind them.
 *
 * <p>The session holds no events itself. The data lives in Lane 1's {@link StatsBombStore}
 * (key {@code statsbomb.matches.v1}); the video lives in Lane 2's curated list
 * ({@link StudyMatches}) or a local clip URI. This object only joins them:
 * <ul>
 *   <li>{@code statsBombMatchId} is the StatsBomb match id (0 = no data imported yet).</li>
 *   <li>{@code curatedId} is the {@link StudyMatches.Match} id ("" = not a curated match).</li>
 *   <li>{@code videoId} is the YouTube video id the video lane plays; {@code videoUri} is a
 *   local clip URI (content URI, the same shape {@code MatchClipStore} keeps). Either may be
 *   empty; {@link #isReady()} needs data plus at least one of them.</li>
 *   <li>{@code kickoffOffsetMs} aligns the video clock to the match clock: the video rarely
 *   starts exactly at kick-off, so seeking adds this offset. 0 means the video starts at
 *   kick-off. It is the same value {@link StudyLogStore.StudyMatch} calls
 *   {@code kickoffOffsetMs} — the two agree, so a logged moment and a data event at the same
 *   minute seek to the same video time.</li>
 *   <li>{@code focusTeam} is the side the user is studying; it reads as "us" in every report
 *   and overlay, the other side as "them".</li>
 *   <li>{@code id} is the study-match id every lane shares: the StatsBomb match id as a
 *   string when data exists, otherwise the YouTube video id — the rule
 *   {@link StudyLogStore} documents for its entries. The overlay reads the user's logged
 *   moments with {@code StudyLogStore.forMatch(id)}, and this lane writes the same id as the
 *   log's current match (see {@link #toStudyMatch()}).</li>
 * </ul>
 *
 * <p>MERGE (Job 4, 6 Dec 2026): main's study-match link (Lane 3, 736b190f) and the redesign's daily
 * session key (Lane D, ui-ux-transformation) both added a class named StudySession. Their members do
 * not overlap, so this one class carries both: the instance fields above link a video to its data;
 * the static key/today/display/isToday helpers below are the redesign's daily-session key. Its doc:
 *
 * The daily session is the core unit the magazine hangs off: each day's issue is built around
 * that day's session, and every match studied belongs to a session.
 *
 * The session key is the calendar date, "yyyy-MM-dd" in device local time — the only session
 * identity that exists on main without inventing a session store (sessions are designed in the
 * Session Builder under Create; there is no session-id registry on main). The France–Croatia
 * story belongs to today's session; your match belongs to the session of the day it was logged
 * (its latest event time, or today when the log carries no time). Clips and moments carry the
 * key they were saved under, so a studied match's data, clips and log all carry their session.
 *
 * Pure logic, no Android views. The integrator (or Lane A) should replace this with the real
 * session registry when one lands — the key shape is the contract, see CONTRACT.md.
 *
 * <p>Purple direction (T3, 4 Dec 2026): reviewed, no change. The daily session is still the
 * core unit the magazine hangs off — today's issue is built around today's session, and every
 * match studied belongs to a session. The key ("yyyy-MM-dd"), the display and the today check
 * are unchanged; only the chrome around them went purple (session lines and journey strips
 * read {@code TrequoTheme} tokens in their views).
 *
 */
final class StudySession {
    String id = "";
    String curatedId = "";
    long statsBombMatchId;
    String homeTeam = "";
    String awayTeam = "";
    String focusTeam = "";
    String videoId = "";
    String videoUri = "";
    int kickoffOffsetMs;

    StudySession() {
    }

    /** "Arsenal v Chelsea", or "Study match" when the teams are unknown. */
    String title() {
        if (homeTeam.isEmpty() && awayTeam.isEmpty()) return "Study match";
        return homeTeam + " v " + awayTeam;
    }

    boolean hasVideo() {
        return videoUri != null && !videoUri.trim().isEmpty();
    }

    boolean hasYouTube() {
        return videoId != null && !videoId.trim().isEmpty();
    }

    boolean hasData(StatsBombStore store) {
        if (store == null || statsBombMatchId == 0) return false;
        StatsBombStore.Match m = store.match(statsBombMatchId);
        return m != null && !m.events.isEmpty();
    }

    /** The data events for this session, from the StatsBomb store; empty when none is imported. */
    List<StatsBombStore.Event> events(StatsBombStore store) {
        if (store == null || statsBombMatchId == 0) return new java.util.ArrayList<>();
        StatsBombStore.Match m = store.match(statsBombMatchId);
        return m == null ? new java.util.ArrayList<>() : m.events;
    }

    /** The data match for this session, or null when none is imported. */
    StatsBombStore.Match dataMatch(StatsBombStore store) {
        if (store == null || statsBombMatchId == 0) return null;
        return store.match(statsBombMatchId);
    }

    /** Data plus at least one way to watch. Until both are there, the session cannot open. */
    boolean isReady(StatsBombStore store) {
        return hasData(store) && (hasVideo() || hasYouTube());
    }

    /** Where the video should seek for this event: match clock plus the kick-off offset. */
    int seekMsFor(StatsBombStore.Event e) {
        if (e == null) return Math.max(0, kickoffOffsetMs);
        return Math.max(0, kickoffOffsetMs + Math.max(0, e.minute) * 60_000 + Math.max(0, e.second) * 1_000);
    }

    /** The log lane's current-match record for this session (see {@link StudyLogStore#setCurrent}). */
    StudyLogStore.StudyMatch toStudyMatch() {
        return new StudyLogStore.StudyMatch(id, title(), videoId, kickoffOffsetMs);
    }

    /**
     * Links one curated match to its StatsBomb data by fixture: same home team, away team and
     * date (the bundled sample — France v Croatia, 2018-07-15, match 8658 — links to the
     * curated {@code fra-cro-2018-final} this way). Returns a session with no data when no
     * stored match fits; the session still opens the video, and says the data is not imported
     * yet. Matching is exact on the three fields, never guessed from a team name alone.
     */
    static StudySession link(StudyMatches.Match curated, List<StatsBombStore.Match> stored) {
        StatsBombStore.Match found = null;
        if (curated != null && stored != null) {
            for (StatsBombStore.Match m : stored) {
                if (m == null) continue;
                if (same(curated.home, m.homeTeam) && same(curated.away, m.awayTeam)
                        && same(curated.date, m.date)) {
                    found = m;
                    break;
                }
            }
        }
        return forCurated(curated, found, null);
    }

    /** Builds a session from a curated match and its StatsBomb data (null when not imported). */
    static StudySession forCurated(StudyMatches.Match curated, StatsBombStore.Match data, String focusTeam) {
        StudySession s = new StudySession();
        if (curated != null) {
            s.curatedId = curated.id == null ? "" : curated.id;
            s.homeTeam = curated.home == null ? "" : curated.home;
            s.awayTeam = curated.away == null ? "" : curated.away;
            s.videoId = curated.youtubeId == null ? "" : curated.youtubeId;
        }
        if (data != null) {
            s.statsBombMatchId = data.id;
            if (s.homeTeam.isEmpty()) s.homeTeam = data.homeTeam;
            if (s.awayTeam.isEmpty()) s.awayTeam = data.awayTeam;
        }
        s.id = s.statsBombMatchId > 0 ? String.valueOf(s.statsBombMatchId) : s.videoId;
        s.focusTeam = focusTeam == null || focusTeam.isEmpty() ? s.homeTeam : focusTeam;
        return s;
    }

    /**
     * Builds a session from an imported match (match search-and-import, 5 Dec 2026): the
     * record carries the teams and the paired video, the data match (null for a video-only
     * entry) carries the events. The session id is the store match id when there is data,
     * else the video id — the same rule as {@link #forCurated}.
     */
    static StudySession forImported(ImportedMatches.Record record, StatsBombStore.Match data) {
        StudySession s = new StudySession();
        if (record != null) {
            s.homeTeam = record.homeTeam == null ? "" : record.homeTeam;
            s.awayTeam = record.awayTeam == null ? "" : record.awayTeam;
            s.videoId = record.youtubeId == null ? "" : record.youtubeId;
        }
        if (data != null) {
            s.statsBombMatchId = data.id;
            if (s.homeTeam.isEmpty()) s.homeTeam = data.homeTeam;
            if (s.awayTeam.isEmpty()) s.awayTeam = data.awayTeam;
        }
        s.id = s.statsBombMatchId > 0 ? String.valueOf(s.statsBombMatchId) : s.videoId;
        s.focusTeam = s.homeTeam;
        return s;
    }

    private static boolean same(String a, String b) {
        String x = a == null ? "" : a.trim();
        String y = b == null ? "" : b.trim();
        return !x.isEmpty() && x.equalsIgnoreCase(y);
    }

    JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("v", 1);
            o.put("id", id);
            o.put("curatedId", curatedId);
            o.put("sbMatchId", statsBombMatchId);
            o.put("home", homeTeam);
            o.put("away", awayTeam);
            o.put("focus", focusTeam);
            o.put("videoId", videoId);
            o.put("videoUri", videoUri);
            o.put("kickoffOffsetMs", kickoffOffsetMs);
        } catch (Exception e) {
            throw new IllegalStateException("Could not write study session.", e);
        }
        return o;
    }

    /** Lenient read: a bad or partial record still yields a session, never a crash. */
    static StudySession fromJson(JSONObject o) {
        StudySession s = new StudySession();
        if (o == null) return s;
        s.id = o.optString("id", "");
        s.curatedId = o.optString("curatedId", "");
        s.statsBombMatchId = o.optLong("sbMatchId", 0);
        s.homeTeam = o.optString("home", "");
        s.awayTeam = o.optString("away", "");
        s.focusTeam = o.optString("focus", "");
        s.videoId = o.optString("videoId", "");
        s.videoUri = o.optString("videoUri", "");
        s.kickoffOffsetMs = Math.max(0, o.optInt("kickoffOffsetMs", o.optInt("videoOffsetMs", 0)));
        return s;
    }

    // ---- Daily session key (redesign, Lane D) ----

    /** Session key for a moment in time: the calendar date, "yyyy-MM-dd". */
    static String key(long timeMs) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date(timeMs));
    }

    /** Today's session. */
    static String today() {
        return key(System.currentTimeMillis());
    }

    /** "2026-12-03" → "3 December 2026". Falls back to the key itself when unparsable. */
    static String display(String key) {
        if (key == null || key.isEmpty()) return "";
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(key);
            return new SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(date);
        } catch (Exception e) {
            return key;
        }
    }

    /** True when the key is today's session. */
    static boolean isToday(String key) {
        return today().equals(key);
    }
}
