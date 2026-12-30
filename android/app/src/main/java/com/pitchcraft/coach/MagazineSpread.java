package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Magazine-spread model (FEAT-20, transform lane 5, 11 Dec 2026): a lesson as a magazine
 * feature, in three modes that stop blurring into one scroll — UNDERSTAND (the idea), DO
 * ("Try this": the practical task), CHECK ("Check yourself": the quiz result and the
 * transfer check). Pure data, no Android calls, so it unit-tests on a plain JVM.
 *
 * <p>Nothing here is invented. Every string comes from the lesson's own JSON:
 * headline = lesson title, standfirst = outcome (or the first scene's caption),
 * hero visual = the lesson's first scene carrying a valid concept-visual spec
 * (comparison / tree / before-after — the existing scene visuals in
 * content/scene-visuals.json, rendered at runtime by {@link ConceptVisualView}),
 * pull-quote = the hero visual's caption, the lesson's why-it-matters text, or its
 * first teaching point, always with a real locator (the visual's own source + locator,
 * or "Lesson &lt;id&gt; · teaching point n"), analyst notes = the lesson's claim notes
 * and teaching points, "Try this" = the practical task and the apply list.
 * A lesson with no scene visual still spreads: the hero is skipped, the quote falls
 * back to the teaching point, and no visual is fabricated.
 *
 * <p>Applied to tracks 1, 2, 3, 4, 6 and 7 (see {@link #SPREAD_TRACK_NUMS}) — every base
 * track that has scene visuals recorded in content/scene-visuals.json. Lane C
 * (12 Dec 2026) widened the gate from track 2 only and recorded a spread entry for every
 * one of the 28 lessons that carry a scene visual (15 before, 28 after; hero visual +
 * pull-quote copied verbatim from the visual's own caption, source and locator). Tracks
 * 5 and 8 and the Foundation / A / B / P tracks have no scene visuals in this branch's
 * sidecar, so they keep the existing five-step lesson flow rather than a hero-less spread
 * presented as the same thing; a lesson on a spread track without a visual still spreads
 * text-only, with no visual fabricated (see above).
 */
final class MagazineSpread {
    /** The first track the spread applied to (track 2, transform lane 5). Kept for the record. */
    static final int SPREAD_TRACK_NUM = 2;

    /** Tracks the spread applies to: every base track with recorded scene visuals. */
    static final int[] SPREAD_TRACK_NUMS = {1, 2, 3, 4, 6, 7};

    static final int MODE_UNDERSTAND = 0;
    static final int MODE_DO = 1;
    static final int MODE_CHECK = 2;
    static final int MODE_COUNT = 3;

    /** One analyst note for the margin: a gold NOTE marker plus the note's own text. */
    static final class Note {
        final String label;
        final String text;

        Note(String label, String text) {
            this.label = label == null ? "" : label;
            this.text = text == null ? "" : text;
        }
    }

    /** A lesson as a spread. All fields are the lesson's own words, or "" when absent. */
    static final class Spread {
        String lessonId = "";
        String kicker = "";
        String headline = "";
        String standfirst = "";
        String pullQuote = "";
        /** Real locator for the pull-quote: the visual's source + locator, or the lesson locator. */
        String pullQuoteAttribution = "";
        /** The hero scene visual's spec (a lesson scene's "visual"), or null when the lesson has none. */
        JSONObject heroVisualSpec;
        /** Index of the scene the hero visual comes from, or -1. */
        int heroVisualScene = -1;
        final List<Note> analystNotes = new ArrayList<>();
        final List<String> tryThis = new ArrayList<>();
        int quizTotal;
    }

    private MagazineSpread() {
    }

    /** True when the spread template applies to a lesson on this track number. */
    static boolean isSpreadTrack(int trackNum) {
        for (int n : SPREAD_TRACK_NUMS) if (n == trackNum) return true;
        return false;
    }

    /** The spread tracks, in track order (a copy; callers must not mutate the gate). */
    static int[] spreadTrackNums() {
        return SPREAD_TRACK_NUMS.clone();
    }

    /** A lesson as a spread. Never null; a lesson with no usable fields still spreads with empty strings. */
    static Spread fromLesson(JSONObject lesson, int trackNum, int lessonIndex, int lessonCount) {
        return fromLesson(lesson, trackNum, lessonIndex, lessonCount, false);
    }

    /** German chrome when german: kicker, note labels and locators follow the Settings
     * language, never silent English around a German lesson body. */
    static Spread fromLesson(JSONObject lesson, int trackNum, int lessonIndex, int lessonCount,
                             boolean german) {
        Spread s = new Spread();
        if (lesson == null) return s;
        s.lessonId = LearnHubText.str(lesson, "id", "");
        s.kicker = String.format(Locale.ROOT, german ? "Track %02d · Lektion %d / %d"
                        : "Track %02d · Lesson %d / %d",
                trackNum, Math.max(1, lessonIndex), Math.max(1, lessonCount));
        s.headline = LearnHubText.str(lesson, "title", "");
        String outcome = LearnHubText.str(lesson, "outcome", "").trim();
        s.standfirst = outcome;
        JSONArray scenes = lesson.optJSONArray("scenes");
        JSONObject hero = null;
        int heroScene = -1;
        if (scenes != null) {
            for (int i = 0; i < scenes.length(); i++) {
                JSONObject scene = scenes.optJSONObject(i);
                JSONObject visual = scene == null ? null : scene.optJSONObject("visual");
                if (visual != null && isVisualType(visual)) { hero = visual; heroScene = i; break; }
            }
        }
        s.heroVisualSpec = hero;
        s.heroVisualScene = heroScene;
        if (s.standfirst.isEmpty() && scenes != null) {
            JSONObject first = scenes.optJSONObject(0);
            if (first != null) s.standfirst = LearnHubText.str(first, "cap", "").trim();
        }
        // Pull-quote: the hero visual's caption first (it is the lesson's own claim, and its
        // attribution is the visual's real source + locator); then why-it-matters; then the
        // first teaching point with its lesson locator. No quote is ever written by us.
        if (hero != null && !LearnHubText.str(hero, "caption", "").trim().isEmpty()) {
            s.pullQuote = LearnHubText.str(hero, "caption", "").trim();
            s.pullQuoteAttribution = LearnHubText.visualProvenance(hero);
            if (s.pullQuoteAttribution.isEmpty()) s.pullQuoteAttribution = lessonLocator(s.lessonId, german ? "Szenen-Visual" : "scene visual", german);
        } else {
            JSONObject why = lesson.optJSONObject("whyItMatters");
            String whyText = why == null ? "" : LearnHubText.str(why, "text", "").trim();
            if (!whyText.isEmpty()) {
                s.pullQuote = whyText;
                String citation = LearnHubText.visualCitation(why);
                s.pullQuoteAttribution = citation.isEmpty()
                        ? lessonLocator(s.lessonId, german ? "Warum es zählt" : "why it matters", german) : citation;
            } else {
                JSONArray points = lesson.optJSONArray("teachingPoints");
                String first = "";
                if (points != null && points.length() > 0 && !points.isNull(0)) first = points.optString(0, "");
                if (!first.trim().isEmpty()) {
                    s.pullQuote = first.trim();
                    s.pullQuoteAttribution = lessonLocator(s.lessonId, german ? "Lehrpunkt 1" : "teaching point 1", german);
                }
            }
        }
        // Analyst-notes margin: the lesson's claim notes first (their own labels), then the
        // teaching points. Each carries a gold NOTE marker in the view, not a heading.
        JSONArray claimNotes = lesson.optJSONArray("claimNotes");
        if (claimNotes != null) {
            for (int i = 0; i < claimNotes.length(); i++) {
                JSONObject note = claimNotes.optJSONObject(i);
                if (note == null) continue;
                String text = LearnHubText.str(note, "note", "").trim();
                if (text.isEmpty()) continue;
                String label = LearnHubText.str(note, "label", LearnHubText.str(note, "type", "")).trim();
                s.analystNotes.add(new Note(label.isEmpty() ? (german ? "Notiz" : "Note") : label, text));
            }
        }
        JSONArray points = lesson.optJSONArray("teachingPoints");
        if (points != null) {
            for (int i = 0; i < points.length(); i++) {
                if (points.isNull(i)) continue;
                String text = points.optString(i, "").trim();
                if (!text.isEmpty()) s.analystNotes.add(new Note((german ? "Lehrpunkt " : "Teaching point ") + (i + 1), text));
            }
        }
        // "Try this": the practical task first, then the apply list. The lesson's own words.
        String task = LearnHubText.str(lesson, "practicalTask", "").trim();
        if (!task.isEmpty()) s.tryThis.add(task);
        JSONArray apply = lesson.optJSONArray("apply");
        if (apply != null) {
            for (int i = 0; i < apply.length(); i++) {
                if (apply.isNull(i)) continue;
                String text = apply.optString(i, "").trim();
                if (!text.isEmpty()) s.tryThis.add(text);
            }
        }
        JSONArray quiz = lesson.optJSONArray("quiz");
        s.quizTotal = quiz == null ? 0 : quiz.length();
        return s;
    }

    /** The visual types the hero can be: the three ConceptVisualView types. The view
     * re-validates the spec with {@link ConceptVisualView#validate} before drawing, so
     * this is only the cheap gate that picks the hero scene. */
    private static boolean isVisualType(JSONObject visual) {
        String type = LearnHubText.str(visual, "type", "");
        return "comparison".equals(type) || "beforeafter".equals(type) || "tree".equals(type);
    }

    private static String lessonLocator(String lessonId, String what, boolean german) {
        return lessonId.isEmpty() ? what
                : (german ? "Lektion " : "Lesson ") + lessonId + " · " + what;
    }

    /** The spread's mode names, in mode order. The view resolves the localised strings. */
    static List<String> modeKeys() {
        List<String> keys = new ArrayList<>();
        keys.add("understand");
        keys.add("try");
        keys.add("check");
        return Collections.unmodifiableList(keys);
    }
}
