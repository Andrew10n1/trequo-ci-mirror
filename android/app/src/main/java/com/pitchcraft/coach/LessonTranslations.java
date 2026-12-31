package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Two-way EN/DE lesson text, read from the shape in content/schemas/lesson-translations.schema.md.
 * Pure logic, no Android imports, so it runs in plain JUnit tests.
 *
 * <p>Rules: the lesson's own text is the primary language (from translations "primary", else
 * lesson-language.json, else EN). The other language is read from the translations entry. A
 * missing or blank translated field falls back to the primary text. Nothing here invents German
 * or English text.
 */
final class LessonTranslations {
    static final String EN = "EN";
    static final String DE = "DE";

    private LessonTranslations() {
    }

    /** "de", "DE" or " De " become DE; anything else becomes EN. */
    static String normalize(String lang) {
        return lang != null && "DE".equalsIgnoreCase(lang.trim()) ? DE : EN;
    }

    /**
     * Primary language of one lesson: its translations "primary", then the lesson-language map,
     * then EN when neither has it.
     */
    static String primaryLanguage(JSONObject translations, JSONObject languageMap, String lessonId) {
        if (lessonId == null) return EN;
        JSONObject entry = translations == null ? null : translations.optJSONObject(lessonId);
        if (entry != null && !entry.optString("primary", "").trim().isEmpty()) {
            return normalize(entry.optString("primary"));
        }
        JSONObject map = languageMap == null ? null : languageMap.optJSONObject("lessonLanguage");
        if (map != null && map.has(lessonId)) return normalize(map.optString(lessonId));
        return EN;
    }

    /**
     * The text to show for one field in the chosen view language. Returns {@code primaryText}
     * when the view is the primary language, or when the translated field is missing or blank.
     */
    static String textFor(JSONObject translations, String lessonId, String view, String primary,
                          String key, String primaryText) {
        String wanted = normalize(view);
        if (wanted.equals(normalize(primary))) return primaryText;
        String st = status(translations, lessonId, wanted);
        if ("source".equals(st) || "missing".equals(st)) return primaryText;
        String translated = field(translations, lessonId, wanted, key);
        return translated.isEmpty() ? primaryText : translated;
    }

    /**
     * The lesson title to show in the view language, for surfaces that only
     * hold the catalogue stub name (track lessons[] rows, next-lesson and
     * revision buttons). The stub name is one language only -- English on
     * tracks t1-t8, German on t9-t12 in the shipped curriculum -- so it
     * cannot be trusted as the primary text: 63 German-primary lessons in
     * t1-t8 carry an English stub while their German title sits on the
     * source side. The view side's title therefore wins whenever that
     * side is curated/reviewed (the same rule overlay() applies to the
     * title field), and also when it is the source side of the primary
     * language, where the title is the primary text itself. A source
     * side in the other language never wins: that is the filed-under-
     * the-wrong-language shape hasTranslation() rejects. A missing side
     * or blank title keeps the stub. Nothing here invents a title.
     */
    static String curatedTitle(JSONObject translations, String lessonId, String view,
                               String fallback) {
        String st = status(translations, lessonId, view);
        boolean curated = "curated".equals(st) || "reviewed".equals(st);
        boolean primarySource = "source".equals(st)
                && normalize(view).equals(primaryLanguage(translations, null, lessonId));
        if (!curated && !primarySource) return fallback;
        String title = field(translations, lessonId, view, "title");
        return title.isEmpty() ? fallback : title;
    }

    /**
     * True when the view language has its own translated text for this field.
     * A side whose translationStatus is "source" or "missing" is never a
     * translation: 73 shipped entries filed the German primary under "en"
     * with en=source, which made the EN toggle show German with no honest
     * fallback label. Rejecting source/missing sides here keeps that data
     * bug (or a future one) from reaching the learner.
     */
    static boolean hasTranslation(JSONObject translations, String lessonId, String view, String key) {
        String st = status(translations, lessonId, view);
        if ("source".equals(st) || "missing".equals(st)) return false;
        return !field(translations, lessonId, normalize(view), key).isEmpty();
    }

    /** translationStatus for one language: "source", "curated", "reviewed", or "" when unknown. */
    static String status(JSONObject translations, String lessonId, String lang) {
        JSONObject entry = entry(translations, lessonId);
        if (entry == null) return "";
        JSONObject statuses = entry.optJSONObject("translationStatus");
        return statuses == null ? "" : statuses.optString(sideKey(lang), "").trim();
    }

    /**
     * Lesson copy with the view-language side overlaid on the primary text, so a
     * Deutsch reader sees the curated German title/body/quiz (and an English
     * reader the curated English side of a German-primary lesson), not only
     * German chrome around an English lesson. Only curated/reviewed sides
     * overlay; source/missing sides and the primary view return the lesson
     * unchanged. Scene/situation text (cap, read, diagram node title/sub,
     * concept-visual title/caption/label/items/points) overlays text-only:
     * geometry, animation, edges, visual type/basis/source/locator and
     * scoring keys always stay primary, so the board a learner sees never moves. The shared
     * curriculum object is never mutated.
     */
    static JSONObject overlay(JSONObject lesson, JSONObject translations,
                              String lessonId, String view) {
        if (lesson == null || lessonId == null) return lesson;
        String wanted = normalize(view);
        String primary = primaryLanguage(translations, null, lessonId);
        String st = status(translations, lessonId, wanted);
        if (!"curated".equals(st) && !"reviewed".equals(st)) return lesson;
        JSONObject entry = entry(translations, lessonId);
        JSONObject side = entry == null ? null : entry.optJSONObject(sideKey(wanted));
        if (side == null) return lesson;
        // Primary view normally shows the lesson unchanged. Exception: a
        // curated side for the primary language itself (7 lessons whose
        // body is EN but whose shipped quiz is DE, audit 2026-12-30) --
        // overlay title+quiz only, so the EN reader gets the EN quiz
        // instead of German quiz text, and the body stays primary.
        boolean primaryView = wanted.equals(primary);
        String[] fields = primaryView
                ? new String[]{"title", "quiz"}
                : new String[]{"title", "outcome", "whyItMatters", "teachingPoints",
                        "professional", "practicalTask", "transferChallenge", "critique",
                        "apply", "quiz"};
        boolean any = false;
        for (String f : fields) if (side.has(f) && !side.isNull(f)) { any = true; break; }
        if (!any && !primaryView && (side.has("scenes") || side.has("situationScene"))) any = true;
        if (!any) return lesson;
        JSONObject copy = new JSONObject();
        java.util.Iterator<String> keys = lesson.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            putQuiet(copy, k, lesson.opt(k));
        }
        for (String f : fields) {
            if (!side.has(f) || side.isNull(f)) continue;
            putQuiet(copy, f, side.opt(f));
        }
        // Scenario/scene text is lesson body too: without this the Deutsch
        // reader got a German title over an English scenario statement and
        // English diagram labels (a731f813 render cells, 2026-12-28).
        if (primaryView) return copy;
        JSONObject situation = mergedScene(lesson.optJSONObject("situationScene"),
                side.optJSONObject("situationScene"));
        if (situation != null) {
            putQuiet(copy, "situationScene", situation);
        }
        JSONArray scenes = lesson.optJSONArray("scenes");
        JSONArray sideScenes = side.optJSONArray("scenes");
        if (scenes != null && sideScenes != null && scenes.length() == sideScenes.length()) {
            JSONArray merged = new JSONArray();
            for (int i = 0; i < scenes.length(); i++) {
                JSONObject scene = mergedScene(scenes.optJSONObject(i),
                        sideScenes.optJSONObject(i));
                merged.put(scene == null ? scenes.opt(i) : scene);
            }
            putQuiet(copy, "scenes", merged);
        }
        return copy;
    }

    /** Primary scene with translated cap/read, diagram node labels and
     *  concept-visual text; all geometry, animation, visual metadata and
     *  other keys stay primary. Null when either side is missing, so the
     *  caller keeps the primary scene. */
    private static JSONObject mergedScene(JSONObject primary, JSONObject translated) {
        if (primary == null || translated == null) return null;
        JSONObject copy = shallowCopy(primary);
        for (String f : new String[]{"cap", "read"}) {
            String text = translated.optString(f, "").trim();
            if (!text.isEmpty()) {
                putQuiet(copy, f, translated.optString(f));
            }
        }
        JSONObject diagram = primary.optJSONObject("diagram");
        JSONObject sideDiagram = translated.optJSONObject("diagram");
        if (diagram != null && sideDiagram != null) {
            JSONArray nodes = diagram.optJSONArray("nodes");
            JSONArray sideNodes = sideDiagram.optJSONArray("nodes");
            if (nodes != null && sideNodes != null && nodes.length() == sideNodes.length()) {
                JSONObject diagramCopy = shallowCopy(diagram);
                JSONArray mergedNodes = new JSONArray();
                for (int i = 0; i < nodes.length(); i++) {
                    JSONObject node = nodes.optJSONObject(i);
                    JSONObject sideNode = sideNodes.optJSONObject(i);
                    if (node == null || sideNode == null) {
                        mergedNodes.put(nodes.opt(i));
                        continue;
                    }
                    JSONObject nodeCopy = shallowCopy(node);
                    for (String f : new String[]{"title", "sub"}) {
                        if (!sideNode.optString(f, "").trim().isEmpty()) {
putQuiet(nodeCopy, f, sideNode.optString(f));
                        }
                    }
                    mergedNodes.put(nodeCopy);
                }
                putQuiet(diagramCopy, "nodes", mergedNodes);
                putQuiet(copy, "diagram", diagramCopy);
            }
        }
        // Concept-visual labels are lesson body too (residual audit
        // 2026-12-30: 141 visual scenes, all DE-primary, only f-35 had an
        // EN visual side and even that never overlaid, so the EN reader
        // got an English title/quiz over a German tree/comparison/
        // before-after). Merge text leaves only; a translated side may
        // carry just {visual:{title,caption,root/columns/before/after}}
        // with empty scene placeholders keeping scene indices aligned.
        JSONObject visual = primary.optJSONObject("visual");
        JSONObject sideVisual = translated.optJSONObject("visual");
        if (visual != null && sideVisual != null) {
            putQuiet(copy, "visual", mergedVisual(visual, sideVisual));
        }
        return copy;
    }

    /** Primary concept visual with translated text leaves. Only
     *  title/caption/label strings and items/points string arrays overlay,
     *  recursing into root/children/columns/before/after; type, basis,
     *  authored, source and locator always stay primary, and any array
     *  whose length differs from the primary keeps the primary array, so
     *  a stale translation can never reshape the visual. */
    private static JSONObject mergedVisual(JSONObject primary, JSONObject translated) {
        JSONObject copy = shallowCopy(primary);
        for (String f : new String[]{"title", "caption", "label"}) {
            if (!translated.optString(f, "").trim().isEmpty()) {
                putQuiet(copy, f, translated.optString(f));
            }
        }
        for (String f : new String[]{"items", "points"}) {
            JSONArray primaryItems = primary.optJSONArray(f);
            JSONArray sideItems = translated.optJSONArray(f);
            if (primaryItems == null || sideItems == null
                    || primaryItems.length() != sideItems.length()) continue;
            JSONArray merged = new JSONArray();
            for (int i = 0; i < primaryItems.length(); i++) {
                String text = sideItems.optString(i, "");
                merged.put(text.trim().isEmpty() ? primaryItems.opt(i) : text);
            }
            putQuiet(copy, f, merged);
        }
        for (String f : new String[]{"root", "before", "after"}) {
            JSONObject primaryNode = primary.optJSONObject(f);
            JSONObject sideNode = translated.optJSONObject(f);
            if (primaryNode != null && sideNode != null) {
                putQuiet(copy, f, mergedVisual(primaryNode, sideNode));
            }
        }
        for (String f : new String[]{"children", "columns"}) {
            JSONArray primaryNodes = primary.optJSONArray(f);
            JSONArray sideNodes = translated.optJSONArray(f);
            if (primaryNodes == null || sideNodes == null
                    || primaryNodes.length() != sideNodes.length()) continue;
            JSONArray merged = new JSONArray();
            for (int i = 0; i < primaryNodes.length(); i++) {
                JSONObject node = primaryNodes.optJSONObject(i);
                JSONObject sideNode = sideNodes.optJSONObject(i);
                merged.put(node == null || sideNode == null
                        ? primaryNodes.opt(i) : mergedVisual(node, sideNode));
            }
            putQuiet(copy, f, merged);
        }
        return copy;
    }

    /** JSONObject.put only throws on a null key (never here); log, never
     *  crash the reader over one overlay field. */
    private static void putQuiet(JSONObject target, String key, Object value) {
        try { target.put(key, value); }
        catch (Exception e) { android.util.Log.w("LessonTranslations", "overlay put " + key, e); }
    }

    private static JSONObject shallowCopy(JSONObject source) {
        JSONObject copy = new JSONObject();
        java.util.Iterator<String> keys = source.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            putQuiet(copy, k, source.opt(k));
        }
        return copy;
    }

    /**
     * Glossary lookup for a term the learner taps. Matches "en" or "de" case-insensitively and
     * ignores surrounding space. Returns the entry, or null when nothing matches.
     */
    static JSONObject glossaryEntry(JSONArray glossary, String term) {
        if (glossary == null || term == null) return null;
        String wanted = term.trim().toLowerCase(java.util.Locale.ROOT);
        if (wanted.isEmpty()) return null;
        for (int i = 0; i < glossary.length(); i++) {
            JSONObject item = glossary.optJSONObject(i);
            if (item == null) continue;
            if (wanted.equals(item.optString("en", "").trim().toLowerCase(java.util.Locale.ROOT))
                    || wanted.equals(item.optString("de", "").trim().toLowerCase(java.util.Locale.ROOT))) {
                return item;
            }
        }
        return null;
    }

    /** The language the opt-in icon offers: the one that is not the primary. "DE" for EN primary. */
    static String otherLanguage(String primary) {
        return DE.equals(normalize(primary)) ? EN : DE;
    }

    /**
     * One glossary line for a tapped term, in the chosen view language first: "Gegenpressing ·
     * counter-pressing. Win it back fast." Empty when the entry is null. The note is optional.
     */
    static String termLine(JSONObject entry, String view) {
        if (entry == null) return "";
        boolean german = DE.equals(normalize(view));
        String first = entry.optString(german ? "de" : "en", "").trim();
        String second = entry.optString(german ? "en" : "de", "").trim();
        // Committed glossary uses note_en / note_de; "note" is accepted as a plain fallback.
        String note = entry.optString(german ? "note_de" : "note_en", "").trim();
        if (note.isEmpty()) note = entry.optString("note", "").trim();
        StringBuilder sb = new StringBuilder(first);
        if (!second.isEmpty()) sb.append(" · ").append(second);
        if (!note.isEmpty()) sb.append(". ").append(note);
        return sb.toString();
    }

    private static JSONObject entry(JSONObject translations, String lessonId) {
        if (translations == null || lessonId == null) return null;
        return translations.optJSONObject(lessonId);
    }

    private static String field(JSONObject translations, String lessonId, String lang, String key) {
        JSONObject entry = entry(translations, lessonId);
        if (entry == null || key == null) return "";
        JSONObject side = entry.optJSONObject(sideKey(lang));
        return side == null ? "" : side.optString(key, "").trim();
    }

    /** The schema keys each side as lowercase "en" or "de". */
    private static String sideKey(String lang) {
        return normalize(lang).toLowerCase(java.util.Locale.ROOT);
    }
}
