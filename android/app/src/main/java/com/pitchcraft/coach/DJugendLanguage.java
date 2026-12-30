package com.pitchcraft.coach;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Single entry point for the opt-in language control on D-Jugend items. D-Jugend text is German
 * primary, so the icon offers English. Data: content/djugend/djugend-translations.json (same shape
 * as lesson translations, German primary) and content/glossary.json. Returns null when the item id
 * is missing, so callers can skip the control without an error.
 */
final class DJugendLanguage {
    private DJugendLanguage() {
    }

    static LessonLanguageControl forItem(Context c, JSONObject translations, JSONArray glossary,
                                         String itemId, String titleDe, String claimDe) {
        if (c == null || itemId == null || itemId.trim().isEmpty()) return null;
        try {
            JSONObject languageMap = new JSONObject();
            JSONObject lessonLanguage = new JSONObject();
            lessonLanguage.put(itemId, LessonTranslations.DE);
            languageMap.put("lessonLanguage", lessonLanguage);
            return new LessonLanguageControl(c, translations, languageMap, glossary, itemId, titleDe, claimDe);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Opt-in language control for one D-Jugend drill. The translation file is parsed on a
     * background thread and bound on the main thread, so the German page never waits for it. Reads
     * the "drills" map in translations/djugend.json, keyed by drill id. Until it arrives, or when a
     * drill has no entry, the control shows the German text.
     */
    static LessonLanguageControl forDrill(Context c, String drillId, String nameDe, String explanationDe,
                                          String setupDe, String pointsDe) {
        final LessonLanguageControl control = forItem(c, new JSONObject(), new JSONArray(), drillId, nameDe, explanationDe);
        if (control == null) return null;
        control.addField("setup", setupDe);
        control.addField("points", pointsDe);
        final Context app = c.getApplicationContext();
        final JSONObject root = testRootOverride;
        if (root != null) {
            control.setTranslations(drillTranslations(root, drillId));
            return control;
        }
        new Thread(() -> {
            JSONObject mapped = drillTranslations(TranslationAssets.load(app, FILE), drillId);
            new Handler(Looper.getMainLooper()).post(() -> control.setTranslations(mapped));
        }).start();
        return control;
    }

    /**
     * Opt-in English for one D-Jugend track lesson (dj-1..dj-12, wire-all W3).
     * Same async pattern as {@link #forDrill}: German renders first, the curated
     * English (not native-reviewed) binds when the asset arrives. Extra fields
     * why/example/check/lookFor mirror the German lesson body.
     */
    static LessonLanguageControl forLesson(Context c, String lessonId, String titleDe,
                                           String objectiveDe, String whyDe, String exampleDe,
                                           String checkDe, String lookForDe) {
        return forLesson(c, lessonId, titleDe, objectiveDe, whyDe, exampleDe,
                checkDe, lookForDe, "");
    }

    static LessonLanguageControl forLesson(Context c, String lessonId, String titleDe,
                                           String objectiveDe, String whyDe, String exampleDe,
                                           String checkDe, String lookForDe, String quizDe) {
        final LessonLanguageControl control = forItem(c, new JSONObject(), new JSONArray(),
                lessonId, titleDe, objectiveDe);
        if (control == null) return null;
        control.addField("why", whyDe);
        control.addField("example", exampleDe);
        control.addField("check", checkDe);
        control.addField("lookFor", lookForDe);
        if (quizDe != null && !quizDe.trim().isEmpty()) control.addField("quiz", quizDe);
        final Context app = c.getApplicationContext();
        final JSONObject root = testRootOverride;
        if (root != null) {
            control.setTranslations(lessonTranslations(root, lessonId));
            return control;
        }
        new Thread(() -> {
            JSONObject mapped = lessonTranslations(TranslationAssets.load(app, FILE), lessonId);
            new Handler(Looper.getMainLooper()).post(() -> control.setTranslations(mapped));
        }).start();
        return control;
    }

    /** Maps lessons[id].en {title, claim, parts{why,example,check,lookFor}} to control keys. */
    static JSONObject lessonTranslations(JSONObject root, String lessonId) {
        JSONObject out = new JSONObject();
        try {
            JSONObject lessons = root == null ? null : root.optJSONObject("lessons");
            JSONObject item = lessons == null || lessonId == null ? null : lessons.optJSONObject(lessonId);
            JSONObject en = item == null ? null : item.optJSONObject("en");
            if (en == null) return out;
            JSONObject parts = en.optJSONObject("parts");
            JSONObject side = new JSONObject();
            side.put("title", en.optString("title", ""));
            side.put("claim", en.optString("claim", ""));
            for (String key : new String[]{"why", "example", "check", "lookFor"}) {
                side.put(key, parts == null ? "" : parts.optString(key, ""));
            }
            side.put("quiz", quizText(parts == null ? null : parts.optJSONArray("quiz")));
            JSONObject entry = new JSONObject();
            entry.put("primary", LessonTranslations.DE);
            entry.put("en", side);
            out.put(lessonId, entry);
        } catch (Exception e) {
            return new JSONObject();
        }
        return out;
    }

    /** Formats structured EN quiz items as plain text for the language sheet. */
    static String quizText(JSONArray quiz) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; quiz != null && i < quiz.length(); i++) {
            JSONObject item = quiz.optJSONObject(i);
            if (item == null) continue;
            if (sb.length() > 0) sb.append("\n\n");
            sb.append("Quiz ").append(i + 1).append(": ").append(item.optString("q"));
            JSONArray opts = item.optJSONArray("opts");
            for (int j = 0; opts != null && j < opts.length(); j++) {
                sb.append("\n").append(j + 1).append(". ").append(opts.optString(j));
            }
            int correct = item.optInt("correct", -1);
            sb.append("\n").append(opts == null ? "" : opts.optString(correct));
            sb.append("\n").append(item.optString("why"));
        }
        return sb.toString();
    }

    static final String FILE = "translations/djugend.json";

    /** Test seam: a parsed translation root used instead of the asset file. Null in the app. */
    static JSONObject testRootOverride;

    /**
     * Maps one drill from the committed file layout to the control's keys. The file keeps drills at
     * drills.items[id], with an English side that has name and explanation and no German side; the
     * German source is the drill file. Returns {id: {en: {title, claim}, primary: DE}}, or an empty
     * object when the drill has no English entry.
     */
    static JSONObject drillTranslations(JSONObject root, String drillId) {
        JSONObject out = new JSONObject();
        try {
            JSONObject items = root == null ? null : root.optJSONObject("drills") == null
                    ? null : root.optJSONObject("drills").optJSONObject("items");
            JSONObject item = items == null || drillId == null ? null : items.optJSONObject(drillId);
            JSONObject en = item == null ? null : item.optJSONObject("en");
            if (en == null) return out;
            JSONObject side = new JSONObject();
            side.put("title", en.optString("name", ""));
            side.put("claim", en.optString("explanation", ""));
            side.put("setup", en.optString("setup", ""));
            StringBuilder points = new StringBuilder();
            JSONArray list = en.optJSONArray("coachingPoints");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    String point = list.optString(i, "").trim();
                    if (point.isEmpty()) continue;
                    if (points.length() > 0) points.append('\n');
                    points.append("\u2022 ").append(point);
                }
            }
            side.put("points", points.toString());
            JSONObject entry = new JSONObject();
            entry.put("primary", LessonTranslations.DE);
            entry.put("en", side);
            out.put(drillId, entry);
        } catch (Exception e) {
            return new JSONObject();
        }
        return out;
    }
}
