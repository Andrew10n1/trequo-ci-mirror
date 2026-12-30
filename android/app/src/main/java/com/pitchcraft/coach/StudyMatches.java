package com.pitchcraft.coach;

/* Curated pro matches to study (Lane 2, 3 Dec 2026). File assets/study-matches.json, same
   bundled-asset pattern as StudyResources (schemaVersion 1, explicit State, fail-soft load).
   Every entry is a full match, a highlights clip or a tactical breakdown from an official
   channel (FIFA for the full matches, Arsenal for the Leverkusen v Arsenal highlights,
   Tifo Football for the Tactics Explained group, added 4 Dec 2026).
   "Verified" in the file means the YouTube watch page returned the expected title on
   2026-12-03 (matches) or 2026-12-04 (Tifo group) — videos can be taken down, made private
   or region-blocked later, so the list is re-verified live on open (see
   StudyMatchVerification): each entry is checked against YouTube's oEmbed endpoint,
   confirmed-dead entries are hidden from the picker (and can revive on a later refresh),
   and mismatched or blocked entries stay visible with a warning. Nothing here is
   downloaded or hosted: the player streams from YouTube and the stills come from
   YouTube's own thumbnail CDN. */

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class StudyMatches {
    static final String ASSET_NAME = "study-matches.json";
    static final String KIND_FULL_MATCH = "full-match";
    static final String KIND_BREAKDOWN = "breakdown";
    static final String KIND_HIGHLIGHTS = "highlights";
    /** Picker groups, in file order. "matches" is the default for entries without a group. */
    static final String GROUP_MATCHES = "matches";
    static final String GROUP_TIFO = "tifo";
    /** Picker group for user-imported matches (match search-and-import, 5 Dec 2026). */
    static final String GROUP_IMPORTED = "imported";

    static final class Match {
        String id = "", home = "", away = "", competition = "", date = "";
        String kind = KIND_FULL_MATCH, youtubeId = "", channel = "", note = "";
        /** Explicit card title for non-match entries (Tifo explainers); "" means "home v away". */
        String title = "";
        /** Picker group id; "" reads as {@link #GROUP_MATCHES}. */
        String group = "";
        boolean verified;

        /** The explicit title when one is stored, else "home v away" — the visual title of the card. */
        String title() {
            return title.isEmpty() ? home + " v " + away : title;
        }

        /** The picker group this entry belongs to; unknown or missing groups read as matches. */
        String group() {
            return GROUP_TIFO.equals(group) ? GROUP_TIFO : GROUP_MATCHES;
        }

        /** Section header for a group in the picker. */
        static String groupLabel(String group) {
            if (GROUP_IMPORTED.equals(group)) return "IMPORTED";
            return GROUP_TIFO.equals(group)
                    ? "TIFO FOOTBALL \u00b7 TACTICS EXPLAINED"
                    : "PRO MATCHES";
        }

        /** "FULL MATCH", "HIGHLIGHTS" or "BREAKDOWN" for the card pill. */
        String kindLabel() {
            if (KIND_BREAKDOWN.equals(kind)) return "BREAKDOWN";
            if (KIND_HIGHLIGHTS.equals(kind)) return "HIGHLIGHTS";
            return "FULL MATCH";
        }

        /** YouTube's own still (hqdefault), or null when the id is not valid. */
        String thumbnailUrl() {
            return YouTubeUrl.thumbnailUrl(youtubeId);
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
            case MISSING_ASSET: return "Study matches are not bundled in this build.";
            case INVALID_ASSET: return "Study matches could not be read.";
            case EMPTY: return "No study matches are listed yet.";
            default: return "";
        }
    }

    static synchronized void ensureLoaded(android.content.Context context) {
        if (assetsTried) return;
        // Audit C-27: only a definitive outcome (loaded / missing asset)
        // latches; a transient read failure retries on next open.
        // L5: try-with-resources closes the stream on a read error too — the old
        // in.close() inside the try leaked it (K10 class).
        try (java.io.InputStream in = context.getAssets().open(ASSET_NAME)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            load(new JSONObject(out.toString("UTF-8")));
            assetsTried = true;
        } catch (java.io.FileNotFoundException e) {
            assetsTried = true;
            state = State.MISSING_ASSET;
        } catch (Exception e) {
            ALL.clear();
            state = State.INVALID_ASSET;
        }
    }

    /** Parse the bundled file. Entries with no id, no title/teams or an invalid video id are skipped:
        a match entry needs home + away, an explainer entry needs an explicit title. */
    static synchronized void load(JSONObject file) {
        ALL.clear();
        if (file == null || file.optInt("schemaVersion", 0) != 1) { state = State.INVALID_ASSET; return; }
        JSONArray array = file.optJSONArray("matches");
        if (array == null) { state = State.INVALID_ASSET; return; }
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) continue;
            Match m = new Match();
            m.id = o.optString("id", "");
            m.home = o.optString("home", "");
            m.away = o.optString("away", "");
            m.youtubeId = o.optString("youtubeId", "");
            m.title = o.optString("title", "");
            m.group = o.optString("group", "");
            if (m.id.isEmpty() || (m.title.isEmpty() && (m.home.isEmpty() || m.away.isEmpty()))
                    || !YouTubeUrl.isValidId(m.youtubeId)) continue;
            m.competition = o.optString("competition", "");
            m.date = o.optString("date", "");
            String kind = o.optString("kind", KIND_FULL_MATCH);
            if (KIND_BREAKDOWN.equals(kind)) m.kind = KIND_BREAKDOWN;
            else if (KIND_HIGHLIGHTS.equals(kind)) m.kind = KIND_HIGHLIGHTS;
            else m.kind = KIND_FULL_MATCH;
            m.channel = o.optString("channel", "");
            m.note = o.optString("note", "");
            m.verified = o.optBoolean("verified", false);
            ALL.add(m);
        }
        state = ALL.isEmpty() ? State.EMPTY : State.READY;
    }

    /** All matches, in file order. Never null. */
    static synchronized List<Match> all() {
        return Collections.unmodifiableList(new ArrayList<>(ALL));
    }

    static synchronized Match byId(String id) {
        if (id == null) return null;
        for (Match m : ALL) if (m.id.equals(id)) return m;
        return null;
    }

    /** Matches whose existence was verified (see the file header). Never null. */
    static synchronized List<Match> verifiedOnly() {
        List<Match> out = new ArrayList<>();
        for (Match m : ALL) if (m.verified) out.add(m);
        return out;
    }

    /** Test-only reset: clears the loaded list so a test can load a fixture or the asset afresh. */
    static synchronized void resetForTests() {
        ALL.clear();
        assetsTried = false;
        state = State.NOT_LOADED;
    }
}
