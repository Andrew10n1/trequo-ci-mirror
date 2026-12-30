package com.pitchcraft.coach;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The canonical case library, reused deep (Lane 6 — Data Depth, FEAT-16,
 * 11 Dec 2026): the same 12 real matches across S4/S7/S8/S16, the Decision
 * Trainer, Match Study and the simulator's opponent profiles.
 *
 * <p>The 12 matches live in {@link CanonicalLibrary} (their ids were
 * re-verified against the live StatsBomb open data on 11 Dec 2026). The
 * one-page "what this match teaches" brief and its 3–5 anchored moments live
 * in {@link #BRIEFS_ASSET}, generated from the library file itself and keyed
 * by match id — the brief text is the library's own {@code brief} /
 * {@code teaches}, the moments are the library's anchored moments, nothing
 * reworded or added. The lesson data in {@code canonical_library.json} is
 * the single source of truth for what a match teaches; this class only
 * answers "where is this match used, and in what role". No scores, ids or
 * moments are invented here — everything is read from the two assets.
 *
 * <p>A match never changes its story between sites: France v Croatia is
 * always the comeback-under-pressure case, whether S7 studies it or the
 * Decision Trainer freezes it. A site that wants a different angle adds a
 * different moment, never a different match.
 */
final class CanonicalReuse {

    /** Asset name of the one-page briefs (same layout as the library file). */
    static final String BRIEFS_ASSET = "statsbomb/canonical_briefs.json";

    /** The 12 canonical matches, in the library's order. */
    static final int CANONICAL_COUNT = 12;

    /** Where a canonical match is reused. */
    enum Site {
        /** S4 — reading the game: what happened, and why. */
        S4,
        /** S7 — opposition analysis: how the opponent broke down. */
        S7,
        /** S8 — talent identification: who changed the game. */
        S8,
        /** S16 — data use: what the numbers say, and what they cannot. */
        S16,
        /** The Decision Trainer: freeze a real moment, decide, check. */
        DECISION_TRAINER,
        /** Match Study: the full analysis of the match. */
        MATCH_LAB,
        /** The Match Simulator: the opponent profile of this match. */
        SIMULATOR
    }

    /** One role a match plays at a site: the question the site asks of it. */
    static final class Role {
        final Site site;
        final String question;

        Role(Site site, String question) {
            this.site = site;
            this.question = question == null ? "" : question;
        }
    }

    /** An anchored moment: a minute, a label, and the StatsBomb event id. */
    static final class Moment {
        final int minute;
        final String label;
        /** The StatsBomb event id (a UUID string), as in the library file. */
        final String eventId;

        Moment(int minute, String label, String eventId) {
            this.minute = minute;
            this.label = label == null ? "" : label;
            this.eventId = eventId == null ? "" : eventId;
        }
    }

    /** A match's brief: what it teaches, and its anchored moments. */
    static final class Brief {
        final long matchId;
        final String title;
        final String brief;
        final String teaches;
        final List<Moment> moments;

        Brief(long matchId, String title, String brief, String teaches, List<Moment> moments) {
            this.matchId = matchId;
            this.title = title == null ? "" : title;
            this.brief = brief == null ? "" : brief;
            this.teaches = teaches == null ? "" : teaches;
            this.moments = moments == null
                    ? Collections.<Moment>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(moments));
        }
    }

    /** The opponent profile a canonical match gives the Match Simulator. */
    static final class OpponentProfile {
        final long matchId;
        /** The team to play as — the side that lost or was beaten in the match. */
        final String playAs;
        /** The opponent, taken from the match. */
        final String opponent;
        final String lesson;
        /** The moments the simulator replays, in match order. */
        final List<Moment> moments;

        OpponentProfile(long matchId, String playAs, String opponent, String lesson,
                        List<Moment> moments) {
            this.matchId = matchId;
            this.playAs = playAs == null ? "" : playAs;
            this.opponent = opponent == null ? "" : opponent;
            this.lesson = lesson == null ? "" : lesson;
            this.moments = moments == null
                    ? Collections.<Moment>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(moments));
        }
    }

    private CanonicalReuse() {
    }

    // ---- the reuse map: which sites use which match ----

    /**
     * The sites that use this match, in the order the learner meets them. A
     * match in the library is used somewhere — an unused canonical match is a
     * gap in the reuse, not a spare. Every canonical match is used by all
     * four Learn skills plus Match Study; the Decision Trainer and the
     * Simulator take only the matches that earn them (see the two sets
     * below).
     */
    static List<Site> sitesFor(long matchId) {
        List<Site> sites = new ArrayList<>();
        sites.add(Site.S4);
        sites.add(Site.S7);
        sites.add(Site.S8);
        sites.add(Site.S16);
        sites.add(Site.MATCH_LAB);
        if (DECISION_TRAINER_MATCHES.contains(matchId)) sites.add(Site.DECISION_TRAINER);
        if (SIMULATOR_MATCHES.contains(matchId)) sites.add(Site.SIMULATOR);
        return Collections.unmodifiableList(sites);
    }

    /**
     * The role a match plays at a site: the question the site asks of it. The
     * lesson is the library's {@code teaches} for that match; the question is
     * the site's angle on it.
     */
    static Role role(long matchId, Site site, String teaches) {
        if (site == null) return null;
        String lesson = teaches == null ? "" : teaches;
        switch (site) {
            case S4:
                return new Role(site, "What happened in this match — and why? " + lesson);
            case S7:
                return new Role(site, "How did the opponent break down here? " + lesson);
            case S8:
                return new Role(site, "Who changed this game — and how? " + lesson);
            case S16:
                return new Role(site, "What do the numbers of this match say — and what "
                        + "can they not say? " + lesson);
            case DECISION_TRAINER:
                return new Role(site, "Frozen at a real moment of this match: what happens "
                        + "next? " + lesson);
            case MATCH_LAB:
                return new Role(site, "The full analysis of this match. " + lesson);
            case SIMULATOR:
                return new Role(site, "Play the losing side of this match against its "
                        + "opponent profile. " + lesson);
            default:
                return null;
        }
    }

    /**
     * All matches used at a site, in library order. The library must be
     * loaded first ({@link CanonicalLibrary#ensureLoaded}); an unloaded
     * library gives an empty list. A site uses a match when
     * {@link #sitesFor} lists it.
     */
    static List<CanonicalLibrary.Match> matchesFor(Site site) {
        List<CanonicalLibrary.Match> out = new ArrayList<>();
        if (site == null) return out;
        for (CanonicalLibrary.Match m : CanonicalLibrary.all()) {
            if (m != null && sitesFor(m.matchId).contains(site)) out.add(m);
        }
        return Collections.unmodifiableList(out);
    }

    /** True when this match is one of the 12 (the training set). */
    static boolean isCanonical(long matchId) {
        return CanonicalLibrary.isCanonical(matchId);
    }

    // ---- the briefs asset ----

    /** All 12 briefs, in the asset's order. Empty when the asset cannot be read. */
    static List<Brief> briefs(Context context) {
        List<Brief> out = new ArrayList<>();
        if (context == null) return out;
        try {
            String raw = readAsset(context, BRIEFS_ASSET);
            JSONObject root = new JSONObject(raw);
            JSONArray briefs = root.optJSONArray("briefs");
            if (briefs == null) return out;
            for (int i = 0; i < briefs.length(); i++) {
                JSONObject b = briefs.optJSONObject(i);
                if (b == null) continue;
                List<Moment> moments = new ArrayList<>();
                JSONArray ms = b.optJSONArray("moments");
                if (ms != null) {
                    for (int j = 0; j < ms.length(); j++) {
                        JSONObject m = ms.optJSONObject(j);
                        if (m == null) continue;
                        moments.add(new Moment(m.optInt("minute", 0),
                                m.optString("label", ""), m.optString("eventId", "")));
                    }
                }
                out.add(new Brief(b.optLong("matchId", 0), b.optString("title", ""),
                        b.optString("brief", ""), b.optString("teaches", ""), moments));
            }
        } catch (JSONException | IOException e) {
            android.util.Log.w("TrequoCanonical", "Canonical briefs unreadable: " + e);
        }
        return Collections.unmodifiableList(out);
    }

    /** The brief for one match id, or null when the asset holds none. */
    static Brief briefFor(Context context, long matchId) {
        for (Brief b : briefs(context)) {
            if (b.matchId == matchId) return b;
        }
        return null;
    }

    /** Briefs keyed by match id, in asset order. */
    static Map<Long, Brief> briefsByMatchId(Context context) {
        Map<Long, Brief> map = new LinkedHashMap<>();
        for (Brief b : briefs(context)) {
            map.put(b.matchId, b);
        }
        return Collections.unmodifiableMap(map);
    }

    // ---- the simulator opponent profiles ----

    /**
     * The opponent profile for one canonical match: play as the losing side
     * (the side the match teaches from — the team that had to come back or
     * was beaten), against the opponent as the match played it. The moments
     * are the brief's anchored moments, so the simulator replays the same
     * turning points the brief names. Null when the match has no brief or is
     * not a simulator match.
     */
    static OpponentProfile opponentProfile(Context context, long matchId,
                                           CanonicalLibrary.Match match) {
        if (!SIMULATOR_MATCHES.contains(matchId)) return null;
        Brief brief = briefFor(context, matchId);
        if (brief == null || match == null) return null;
        String playAs = losingSide(match);
        String opponent = playAs.equals(match.home) ? match.away : match.home;
        return new OpponentProfile(matchId, playAs, opponent, brief.teaches, brief.moments);
    }

    /**
     * The losing side of a canonical match, from the library's scoreline.
     * Decided by the score, never by a guess: the side with fewer goals. A
     * draw has no losing side, so the away team plays as — the side that had
     * to chase the game in the second half. The library's score is the real
     * scoreline, verified live on 11 Dec 2026.
     */
    static String losingSide(CanonicalLibrary.Match match) {
        if (match == null) return "";
        if (match.homeScore < match.awayScore) return match.home;
        if (match.awayScore < match.homeScore) return match.away;
        return match.away;
    }

    // ---- the reuse map data ----

    /**
     * Matches the Decision Trainer freezes: the ones with a turning point a
     * learner can decide at — a comeback, a shock, or a shootout survived.
     * (8658 France–Croatia final, 7545 Argentina–Croatia 0–3, 7584
     * Belgium–Japan 3–2, 3857300 Argentina–Saudi Arabia 1–2, 3869685
     * Argentina–France final, 3794686 Croatia–Spain 3–5.)
     */
    static final Set<Long> DECISION_TRAINER_MATCHES = new HashSet<>(Arrays.asList(
            8658L, 7545L, 7584L, 3857300L, 3869685L, 3794686L));

    /**
     * Matches the simulator profiles: the ones whose opponent is worth playing
     * against — a press, a block, or a comeback to survive. (8658, 7545, 8650
     * Brazil–Belgium 1–2, 7584, 3857300, 3869685, 3794686, 16196 Real
     * Madrid–Barcelona 0–1.)
     */
    static final Set<Long> SIMULATOR_MATCHES = new HashSet<>(Arrays.asList(
            8658L, 7545L, 8650L, 7584L, 3857300L, 3869685L, 3794686L, 16196L));

    /** Reads a text asset. Throws when the asset is missing or unreadable. */
    private static String readAsset(Context context, String name) throws IOException {
        InputStream in = context.getAssets().open(name);
        try {
            byte[] bytes = new byte[in.available()];
            int read = 0;
            while (read < bytes.length) {
                int n = in.read(bytes, read, bytes.length - read);
                if (n < 0) break;
                read += n;
            }
            return new String(bytes, 0, read, StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }
}
