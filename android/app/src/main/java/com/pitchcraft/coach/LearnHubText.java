package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Pure text, identity and art-selection helpers for the Learn hub, extracted unchanged in
 * behaviour from {@link LearnHub} (audit item 6, 10 Dec 2026, base main b2d535b). LearnHub
 * keeps the screens, the journey and the assessor flows and calls these qualified; this class
 * owns only the functions that need no Activity, View or store, so they can be unit-tested
 * directly. The JSON-null guard in {@link #str} and the assessor binding stay exactly as
 * LearnHub had them.
 *
 * <p>Programmatic Views are a deliberate choice and are unchanged by this extraction.
 */
final class LearnHubText {

    /** Read a string field, treating JSON null as the fallback: Android's JSONObject.optString
     * coerces JSONObject.NULL to the literal string "null", while the reference org.json jar
     * returns the fallback — so a bare optString is runtime-dependent for any field that can
     * hold JSON null (a lesson stub's name here). isNull agrees on both runtimes, so guard on
     * it and delegate the rest to optString (keeps its coercion of numbers/booleans and its
     * fallback for missing keys). */
    /** German track names (EN+DE same commit, DESIGN-GATE \u00a7D):
     *  curriculum track names are English for tracks 1-8, so the DE
     *  reader/Learn line must never print them raw. Pure. */
    static String trackName(int num, String english, boolean german) {
        if (!german) return english == null ? "" : english;
        switch (num) {
            case 1: return "Fußballintelligenz & taktische Theorie";
            case 2: return "Spielanalyse & taktische Intelligenz";
            case 3: return "Trainingsmethodik & Einheitengestaltung";
            case 4: return "Spielerentwicklung, Talent & Wege";
            case 5: return "Führung, Kommunikation & Management";
            case 6: return "Spielmodell & Philosophie";
            case 7: return "Hochleistung & Wissenschaft";
            case 8: return "Elite-Meisterschaft & Innovation";
            default: return english == null ? "" : english;
        }
    }

    /** Reader track line in the chosen language. Lesson "track"
     *  values are a track name, "tN", or "Track N \u00b7 based on X";
     *  German renders the name/lead-in in German, source titles stay
     *  as authored. Pure. */
    static String readerTrackLine(String raw, boolean german) {
        if (raw == null) return "";
        String t = raw.trim();
        if (!german || t.isEmpty()) return t;
        for (int n = 1; n <= 8; n++) {
            String en = trackName(n, "", false);
            // match by known EN names via reverse lookup below
            if (t.equals(enName(n))) return trackName(n, t, true);
        }
        if (t.matches("t\\d+")) {
            int n = Integer.parseInt(t.substring(1));
            return "Lernpfad " + n + " \u00b7 " + trackName(n, t, true);
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^Track (\\d+) \\u00b7 based on (.+)$").matcher(t);
        if (m.matches()) {
            return "Lernpfad " + m.group(1) + " \u00b7 nach " + m.group(2);
        }
        if (t.matches("Track \\d+")) return "Lernpfad " + t.substring(6);
        return t;
    }

    private static String enName(int num) {
        switch (num) {
            case 1: return "Football Intelligence & Tactical Theory";
            case 2: return "Match Analysis & Tactical Intelligence";
            case 3: return "Training Methodology & Session Design";
            case 4: return "Player Development, Talent & Pathways";
            case 5: return "Leadership, Communication & Management";
            case 6: return "Game Model & Philosophy";
            case 7: return "High Performance & Science";
            case 8: return "Elite Mastery & Innovation";
            default: return "";
        }
    }

    static String str(JSONObject o, String key, String fallback) {
        return o.isNull(key) ? fallback : o.optString(key, fallback);
    }

    /** The track with this id in the array, or null. The search listener uses it to
        inflate a matched track it only knows by id (the details view's content description). */
    static JSONObject trackById(JSONArray tracks, String trackId) {
        if (tracks == null || trackId == null) return null;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track != null && trackId.equals(track.optString("id"))) return track;
        }
        return null;
    }

    /** The honest line under the feed title, from feed.updated. "" only when there is
        no cached list and no timestamp at all (the empty state speaks instead). */
    static String feedStatusText(JSONArray items, long updated, boolean stale, boolean refreshing) {
        String from = updated > 0 ? " from " + CoachingFeed.formatUpdated(updated) : "";
        if (items.length() == 0) return updated > 0 ? "Last updated " + CoachingFeed.formatUpdated(updated) + "." : "";
        if (refreshing && stale) return "Showing saved articles" + from + " — checking for new stories…";
        if (stale) return "Showing saved articles" + from + ".";
        return "Updated " + CoachingFeed.formatUpdated(updated) + ".";
    }

    /**
     * What a learner may see: a plain source citation when the content was read from a book page ("Source: title · page"),
     * and nothing else. Review or process status (authored, registry, not stated) is internal and never shown. Learner text carries no process labels.
     */
    static String visualCitation(JSONObject spec) {
        if (spec == null) return "";
        String source = spec.optString("source", "").trim();
        if ("book".equals(spec.optString("basis", "").trim()) && !source.isEmpty()) return visualProvenance(spec);
        return "";
    }

    /**
     * INTERNAL review status text (kept for tests and audits, not shown to learners). Provenance text from the visual's own fields. basis "book": source and locator. "registry": from the claim
     * registry, explicitly not independently verified. "authored" (or authored=true): Trequo coach material.
     * Anything else states no basis; a source string without a known basis is never presented as a source claim.
     */
    static String visualProvenance(JSONObject spec) {
        String basis = spec.optString("basis", "").trim();
        String source = spec.optString("source", "").trim();
        String locator = spec.optString("locator", "").trim();
        if ("book".equals(basis) && !source.isEmpty()) {
            return "Source: " + source + (locator.isEmpty() ? "" : " · " + locator);
        }
        if ("registry".equals(basis)) {
            String claim = spec.optString("claimId", "").trim();
            return "From the Trequo claim registry" + (claim.isEmpty() ? "" : " (" + claim + ")")
                    + ", not independently verified."
                    + (source.isEmpty() ? "" : " " + source + (locator.isEmpty() ? "" : " · " + locator));
        }
        if ("authored".equals(basis) || (basis.isEmpty() && spec.optBoolean("authored", false))) {
            // The locator is the real pointer into the lesson's own claims (e.g. "lesson
            // l2-3 teachingPoints 1-3"), so it stays on the line: a sourced pull-quote
            // must carry its locator, and an authored visual's locator is that pointer.
            return "Trequo coach material, not source-backed."
                    + (locator.isEmpty() ? "" : " · " + locator);
        }
        return "Source basis not stated for this visual; not presented as sourced.";
    }

    // ---- Assessed-answer binding (implemented, not verified) ----
    /** Bump when the assessor prompt or rubric changes, so older estimates stop matching. */
    static final String ASSESS_VERSION = "v1";

    /** Identity of assessed text: version plus SHA-256 of the whitespace-normalised text. Empty when text is empty or hashing fails. */
    static String assessIdentity(String text) {
        String normalized = text == null ? "" : text.trim().replaceAll("\\s+", " ");
        if (normalized.isEmpty()) return "";
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(normalized.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(ASSESS_VERSION).append(':');
            for (byte b : bytes) hex.append(String.format(Locale.ROOT, "%02x", b));
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            return "";
        }
    }

    /** "current": estimate was made on exactly the saved text. "stale": text or version changed. "legacy": saved before binding existed. "none": no estimate. */
    static String bindingState(int score, String savedBind, String currentText) {
        if (score < 0) return "none";
        if (savedBind == null || savedBind.isEmpty()) return "legacy";
        String now = assessIdentity(currentText);
        return !now.isEmpty() && now.equals(savedBind) ? "current" : "stale";
    }

    static String stateNote(String state) {
        switch (state) {
            case "current": return " · matches your current answer";
            case "stale": return " · your answer changed since this estimate; reassess";
            case "legacy": return " · older estimate not tied to an answer; reassess";
            default: return "";
        }
    }

    static final int EXPLANATION_VISIBLE_CHARS = 280;

    /** First sentence(s) of a long explanation up to the limit, ending on a word; the full text stays in the disclosure. */
    static String visibleExplanation(String text) {
        if (text.length() <= EXPLANATION_VISIBLE_CHARS) return text;
        int end = -1;
        for (int i = 0; i < EXPLANATION_VISIBLE_CHARS; i++) {
            char c = text.charAt(i);
            if ((c == '.' || c == '!' || c == '?') && (i + 1 >= text.length() || Character.isWhitespace(text.charAt(i + 1)))) end = i + 1;
        }
        if (end > 60) return text.substring(0, end);
        int cut = text.lastIndexOf(' ', EXPLANATION_VISIBLE_CHARS);
        return text.substring(0, cut > 0 ? cut : EXPLANATION_VISIBLE_CHARS) + "…";
    }

    static String errorText(Exception e) {
        String m = e == null ? null : e.getMessage();
        return m == null || m.trim().isEmpty() ? "Coach K could not be reached." : m;
    }

    /**
     * Hero standfirst that never ends mid-clause in an ellipsis: the
     * caption budget cut ("...space, time and\u2026", run-838 Learn
     * render) reads as truncated type on the hero. When the budgeted
     * caption ends in an ellipsis, fall back to its last complete
     * clause (comma/semicolon/colon boundary) if that still carries
     * a meaningful line; otherwise keep the budgeted caption as-is.
     * Real outcome words only; nothing is invented or reworded.
     */
    static String completeClauseCaption(String caption) {
        if (caption == null) return "";
        String text = caption.trim();
        if (!text.endsWith("\u2026")) return text;
        String body = text.substring(0, text.length() - 1).trim();
        // First boundary that already carries a meaningful line,
        // not the last: the last comma of a list ("...relationships,
        // space, time\u2026", run-859 Learn settle) still ends
        // mid-list. Cutting at the first complete clause drops the
        // list whole instead of trailing off inside it.
        int cut = -1;
        for (String mark : new String[]{", ", "; ", ": "}) {
            int at = body.indexOf(mark);
            while (at >= 0 && at < 32) at = body.indexOf(mark, at + 1);
            if (at >= 32 && (cut < 0 || at < cut)) cut = at;
        }
        if (cut >= 32) return body.substring(0, cut).trim();
        return text;
    }

    /**
     * Hero headline line budget by title length. The hero display
     * floor is 40sp and overflow lines are clipped, not ellipsised,
     * so a fixed 3-line budget silently dropped the last words of
     * long lesson titles in the run-859 Learn render ("How to
     * Understand Football as a" with no "Tactical System"). Long
     * titles get a fourth line instead of losing words; short titles
     * keep the 3-line poster measure.
     */
    static int heroTitleLines(String title) {
        // Display headline only (heroDisplayTitle, <=4 words):
        // two lines at display size, never the 4-line lesson
        // title block the critique measured at 38%H. The full
        // title sits directly beneath in the standfirst.
        String text = title == null ? "" : title.trim();
        return text.length() > 14 ? 2 : 1;
    }

    /**
     * Display headline for the Learn cover: the lesson title's
     * own topic words, at most four, never invented and never an
     * ellipsis (critique fix 6, 2026-12-25 -- a 7-word/4-line
     * title at 62dp cap is a lesson title, not display type;
     * median real lesson title is 60 chars). A leading
     * "How to" / "Understanding" frame and a trailing clause
     * after a comma, colon or dash drop, as on the Home orbit;
     * a trailing conjunction/preposition drops too, so the
     * headline never ends mid-phrase. Short titles pass through
     * whole. The full title is shown beneath it (addContinueCard
     * standfirst) and spoken in full, so no word is lost.
     * Pure.
     */
    static String heroDisplayTitle(String title) {
        if (title == null) return "";
        String t = title.trim();
        String lower = t.toLowerCase(java.util.Locale.ROOT);
        for (String frame : new String[]{"how to ", "understanding "}) {
            if (lower.startsWith(frame) && t.length() > frame.length()) {
                t = t.substring(frame.length()).trim();
                if (!t.isEmpty()) {
                    t = Character.toUpperCase(t.charAt(0))
                            + t.substring(1);
                }
                break;
            }
        }
        // Earliest clause separator wins (a colon before a later
        // comma must cut first, or the display keeps both).
        int cut = -1;
        for (String sep : new String[]{", ", ": ", " \u2014 ", " - "}) {
            int at = t.indexOf(sep);
            if (at >= 4 && (cut < 0 || at < cut)) cut = at;
        }
        if (cut >= 4) t = t.substring(0, cut).trim();
        String[] words = t.isEmpty() ? new String[0] : t.split(" ");
        if (words.length <= 4) return t;
        int keep = 4;
        java.util.Set<String> tail = new java.util.HashSet<>(
                java.util.Arrays.asList("and", "or", "the", "a", "an",
                        "as", "of", "to", "in", "on", "for", "with",
                        "from", "under", "over"));
        while (keep > 2 && tail.contains(
                words[keep - 1].toLowerCase(java.util.Locale.ROOT))) {
            keep--;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < keep; i++) {
            if (out.length() > 0) out.append(' ');
            out.append(words[i]);
        }
        return out.toString();
    }

    /**
     * One distinct real photo per track — and only when it reads as learning (owner hard rule,
     * Dec 2026: every photo must represent the menu it belongs to; a track photo must say
     * "learning", never a generic stadium shot). Audited from the APK's own drawables on 3 Dec 2026
     * (full verdicts in the Lane B MANIFEST):
     * <ul>
     *   <li>PASS — track 3: training equipment on grass (photo_track_t3, already in the APK).
     *       The action photograph planned here (photo_action_coach, Pexels, 500x333 WebP)
     *       was rejected by the owner on 3 Dec 2026 — better photos are sourced separately.</li>
     *   <li>PASS — track 4: cones and players mid-drill on the training pitch.</li>
     *   <li>PASS — track 5: a coach teaching with a magnetic tactics board, the strongest
     *       learning image in the set — it also leads largest (see trackFeatureHeightDp).</li>
     *   <li>FLAGGED, returns 0 — track 1: Camp Nou bowl at night; track 2: night stadium and
     *       crowd; track 6: aerial night cage pitch; track 7: muddy boots close-up (football
     *       texture, no learning action, and no people — fails the life test too); track 8:
     *       matchday tunnel to the stands. Those tracks open typographically instead of
     *       carrying a wrong photo. Do not re-add them without a new owner decision;
     *       replacements must come from the verified real-photo pool in the MANIFEST.
     *       photo_track_t6.webp does not exist in the APK — never reference it.</li>
     * </ul>
     * The lesson photo is separate: lessons use hero_lesson (see addContinueCard).
     * hero_lernen.webp (Learn hero) and hero_lesson.webp are the lane's photos again — the
     * action photographs planned to replace them were rejected by the owner (3 Dec 2026).
     */
    static int trackHeroRes(int num) {
        switch (num) {
            case 3: return R.drawable.photo_track_t3;
            case 4: return R.drawable.photo_track_t4;
            case 5: return R.drawable.photo_track_t5;
            // Dec 2026 (UEFA pathway tracks): no faces, no crowds, no club branding. 9 Foundation = a coach's whistle; 10 UEFA B = a goalkeeper seen from behind;
            // 11 UEFA A = a laptop with an analytics dashboard (data and sport science); 12 UEFA Pro = an empty stadium from the stand.
            case 9: return R.drawable.photo_track_t9;
            case 10: return R.drawable.photo_track_t10;
            case 11: return R.drawable.photo_track_t11;
            case 12: return R.drawable.photo_track_t12;
            default: return 0;
        }
    }

    /**
     * Feature height per track: the coach-teaching photograph (track 5) leads largest; the drill
     * photographs share the standard height. Each section keeps its own rhythm — no two sections
     * are the same template at the same size.
     */
    static int trackFeatureHeightDp(int num) {
        return num == 5 ? 200 : 140;
    }
}
