package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * D-Jugend drill library: the drill model, the video rule and the planning gate.
 *
 * <p>A drill is built from the drill file (djugend-drills-de.json) and its metadata
 * (djugend-drill-library.json). Fields the sources do not give are left empty and reported as
 * gaps; nothing is invented. A drill enters a session only when its source is released and its
 * planning fields (aim, age, setup, minutes) are present. D-Jugend covers U12 and U13; the
 * metadata carries safety and rest notes (Trequo planning values, not sourced prescriptions)
 * and player numbers where the setup states them (0 = not stated).
 *
 * <p>Video rule: a video is referenced only when it comes from an official source (DFB hosts over
 * https) or is a clip the owner owns (an owned clip id from the metadata). Any other video, such as
 * a third-party YouTube upload, is dropped and never shown as a link. Pure logic, no Android imports.
 */
final class DJugendDrillLibrary {

    static final String AGE_BAND = "u12";
    static final String AGE_BAND_U13 = "u13";
    /** Age bands that make a drill plannable in the D-Jugend tab (U12-U13). */
    static final List<String> AGE_BANDS = Collections.unmodifiableList(Arrays.asList(AGE_BAND, AGE_BAND_U13));
    static final String VIDEO_OFFICIAL = "official";
    static final String VIDEO_OWNED = "owned";
    static final String VIDEO_NONE = "none";
    static final String VIDEO_REJECTED = "rejected";

    /** Hosts counted as official sources. Subdomains of these also count. */
    static final List<String> OFFICIAL_HOSTS = Collections.unmodifiableList(Arrays.asList("dfb.de"));

    private DJugendDrillLibrary() {
    }

    /** One drill with its metadata. Empty strings and lists mean "not in the sources". */
    static final class Drill {
        final String id;
        final String nameDe;
        final String explanation;
        final String setup;
        final String aim;
        final List<String> coachingPoints;
        final List<String> commonMistakes;
        final List<String> progressions;
        /** Category from the metadata, for example "Technik: Annahme" or "Spielform". */
        final String category;
        final List<String> ages;
        final List<String> areas;
        final int estMinutes;
        final boolean sourceReleased;
        final String sourceNote;
        /** Official link (https on a DFB host) or "" when none is referenced. */
        final String videoUrl;
        /** Owned clip id, or "" when none. */
        final String ownedClipId;
        final String videoKind;
        /** Safety/contact note from the metadata, "" when not in the sources. */
        final String safety;
        /** Bout/rest note from the metadata, "" when not in the sources. */
        final String rest;
        /** Minimum/ideal player numbers from the metadata, 0 when not stated. */
        final int playersMin;
        final int playersIdeal;
        /**
         * Authored Trequo planning cap for one field/station line (Lane F,
         * 24 Dec 2026), 0 when not stated. Not an official rule: a group
         * above the cap splits onto parallel fields, nobody waits.
         */
        final int playersMax;

        /** Compatibility constructor: no authored cap stated (playersMax 0). */
        Drill(String id, String nameDe, String explanation, String setup, String aim,
              List<String> coachingPoints, List<String> commonMistakes, List<String> progressions,
              String category, List<String> ages,
              List<String> areas, int estMinutes, boolean sourceReleased, String sourceNote,
              String videoUrl, String ownedClipId, String videoKind,
              String safety, String rest, int playersMin, int playersIdeal) {
            this(id, nameDe, explanation, setup, aim, coachingPoints, commonMistakes,
                    progressions, category, ages, areas, estMinutes, sourceReleased,
                    sourceNote, videoUrl, ownedClipId, videoKind, safety, rest,
                    playersMin, playersIdeal, 0);
        }

        Drill(String id, String nameDe, String explanation, String setup, String aim,
              List<String> coachingPoints, List<String> commonMistakes, List<String> progressions,
              String category, List<String> ages,
              List<String> areas, int estMinutes, boolean sourceReleased, String sourceNote,
              String videoUrl, String ownedClipId, String videoKind,
              String safety, String rest, int playersMin, int playersIdeal, int playersMax) {
            this.id = id;
            this.nameDe = nameDe;
            this.explanation = explanation;
            this.setup = setup;
            this.aim = aim;
            this.coachingPoints = coachingPoints;
            this.commonMistakes = commonMistakes;
            this.progressions = progressions;
            this.category = category;
            this.ages = ages;
            this.areas = areas;
            this.estMinutes = estMinutes;
            this.sourceReleased = sourceReleased;
            this.sourceNote = sourceNote;
            this.videoUrl = videoUrl;
            this.ownedClipId = ownedClipId;
            this.videoKind = videoKind;
            this.safety = safety;
            this.rest = rest;
            this.playersMin = playersMin;
            this.playersIdeal = playersIdeal;
            this.playersMax = playersMax;
        }

        /** Planning fields that are missing. Empty list means the drill can be planned. */
        List<String> planningGaps() {
            List<String> gaps = new ArrayList<>();
            if (aim.isEmpty()) gaps.add("aim");
            if (ages.isEmpty()) gaps.add("ages");
            if (setup.isEmpty()) gaps.add("setup");
            if (estMinutes <= 0) gaps.add("minutes");
            return gaps;
        }

        /** Fields that matter for coaching but are not yet in the sources. Shown, not blocking. */
        List<String> coachingGaps() {
            List<String> gaps = new ArrayList<>();
            if (commonMistakes.isEmpty()) gaps.add("commonMistakes");
            if (safety.isEmpty()) gaps.add("safety");
            if (rest.isEmpty()) gaps.add("rest");
            return gaps;
        }

        /** True when the drill may be put into a D-Jugend session. */
        boolean plannable() {
            boolean ageOk = false;
            for (String band : AGE_BANDS) if (ages.contains(band)) ageOk = true;
            return sourceReleased && ageOk && planningGaps().isEmpty();
        }
    }

    /** Whether a URL is an https link on an official host. */
    static boolean isOfficialUrl(String url) {
        if (url == null || url.trim().isEmpty()) return false;
        try {
            URI uri = new URI(url.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            String host = uri.getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.ROOT);
            for (String official : OFFICIAL_HOSTS) {
                if (host.equals(official) || host.endsWith("." + official)) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Builds the library from the drill file and its metadata. {@code drills} is the parsed
     * djugend-drills-de.json, {@code meta} the parsed djugend-drill-library.json. Either may be null.
     */
    static List<Drill> load(JSONObject drills, JSONObject meta) {
        List<Drill> out = new ArrayList<>();
        JSONArray arr = drills == null ? null : drills.optJSONArray("drills");
        if (arr == null) return out;
        JSONObject metaDrills = meta == null ? null : meta.optJSONObject("drills");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject d = arr.optJSONObject(i);
            if (d == null) continue;
            String id = d.optString("id", "").trim();
            if (id.isEmpty()) continue;
            boolean duplicate = false;
            for (Drill existing : out) if (existing.id.equals(id)) duplicate = true;
            if (duplicate) continue; // first wins: a duplicated id would plan the drill twice
            JSONObject m = metaDrills == null ? new JSONObject() : metaDrills.optJSONObject(id);
            if (m == null) m = new JSONObject();

            String ownedClip = m.optString("ownedClipId", "").trim();
            String url = d.optJSONObject("video") == null ? "" : d.optJSONObject("video").optString("url", "").trim();
            String kind;
            String videoUrl = "";
            if (!ownedClip.isEmpty()) {
                kind = VIDEO_OWNED;
            } else if (url.isEmpty()) {
                kind = VIDEO_NONE;
            } else if (isOfficialUrl(url)) {
                kind = VIDEO_OFFICIAL;
                videoUrl = url;
            } else {
                kind = VIDEO_REJECTED;
            }

            out.add(new Drill(id,
                    d.optString("nameDe", ""),
                    d.optString("explanation", ""),
                    d.optString("setup", ""),
                    m.optString("aim", "").trim(),
                    strings(d.optJSONArray("coachingPoints")),
                    strings(m.optJSONArray("commonMistakes")),
                    strings(m.optJSONArray("progressions")),
                    m.optString("category", "").trim(),
                    strings(meta == null ? null : meta.optJSONArray("ages")),
                    strings(m.optJSONArray("areas")),
                    m.optInt("estMinutes", 0),
                    m.optBoolean("sourceReleased", false),
                    m.optString("sourceNote", ""),
                    videoUrl,
                    ownedClip,
                    kind,
                    m.optString("safety", "").trim(),
                    m.optString("rest", "").trim(),
                    m.optJSONObject("players") == null ? 0 : m.optJSONObject("players").optInt("min", 0),
                    m.optJSONObject("players") == null ? 0 : m.optJSONObject("players").optInt("ideal", 0),
                    m.optJSONObject("players") == null ? 0 : m.optJSONObject("players").optInt("max", 0)));
        }
        return out;
    }

    /** Drills that may go into a session for {@code age}, in file order. */
    static List<Drill> plannable(List<Drill> library, String age) {
        List<Drill> out = new ArrayList<>();
        if (library == null) return out;
        for (Drill d : library) {
            if (d.plannable() && d.ages.contains(age)) out.add(d);
        }
        return out;
    }

    /** Drills that are in the library but blocked, with the reason, keyed by drill id. */
    static Map<String, String> blocked(List<Drill> library) {
        Map<String, String> out = new LinkedHashMap<>();
        if (library == null) return out;
        for (Drill d : library) {
            if (d.plannable()) continue;
            if (!d.sourceReleased) {
                out.put(d.id, "source not released");
            } else {
                out.put(d.id, "missing " + String.join(", ", d.planningGaps()));
            }
        }
        return out;
    }

    private static List<String> strings(JSONArray arr) {
        List<String> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "").trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}
