package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Glossary + next-step index for the 232 licence-path lessons (lane G
 * content, wired in fix-all lane 3). Assets {@code glossary.json} (133
 * terms, DE+EN definitions + misconceptions, lesson links;
 * 51 terms have no lesson links and are never lesson chips) and
 * {@code lesson-next-step.json} (explicit forward pointer, artefact,
 * transfer challenge and lesson-specific feedback prompt per lesson) are
 * merged 85 base + 24 specialist + 24 content-depth terms; this class only
 * parses and answers lookups. Fail-closed: malformed or missing assets
 * yield empty results, never invented terms or pointers. Pure Java
 * (org.json only) so the lookups are JVM-unit-testable.
 */
final class LessonGlossary {

    static final String GLOSSARY_ASSET = "glossary.json";
    static final String NEXT_STEP_ASSET = "lesson-next-step.json";

    static final class Term {
        final String term, en, definitionDe, definitionEn;
        final String misconceptionDe, misconceptionEn;
        final List<String> lessons;
        Term(String term, String en, String de, String enDef, List<String> lessons) {
            this(term, en, de, enDef, "", "", lessons);
        }
        Term(String term, String en, String de, String enDef,
                String misDe, String misEn, List<String> lessons) {
            this.term = term; this.en = en; this.definitionDe = de;
            this.definitionEn = enDef;
            this.misconceptionDe = misDe == null ? "" : misDe;
            this.misconceptionEn = misEn == null ? "" : misEn;
            this.lessons = lessons;
        }
        String misconception(boolean german) {
            String m = german ? misconceptionDe : misconceptionEn;
            return m.trim().isEmpty() ? (german ? misconceptionEn : misconceptionDe) : m;
        }
        String termLabel(boolean german) { return german ? term : en; }
        String definition(boolean german) {
            String d = german ? definitionDe : definitionEn;
            return d == null || d.trim().isEmpty()
                    ? (german ? definitionEn : definitionDe) : d;
        }
        /** Explainer lines: term, definition, where else it is taught. */
        List<String> explainerLines(boolean german, String currentLessonId) {
            List<String> out = new ArrayList<>();
            out.add((german ? term + " (" + en + ")" : en + " (" + term + ")"));
            out.add(definition(german));
            String mis = misconception(german);
            if (!mis.trim().isEmpty())
                out.add((german ? "Häufiger Irrtum: " : "Common misconception: ") + mis);
            List<String> others = new ArrayList<>();
            for (String id : lessons) if (!id.equals(currentLessonId)) others.add(id);
            out.add(german
                    ? "Kommt in " + lessons.size() + " Lizenz-Lektionen vor"
                            + (others.isEmpty() ? "." : ", u. a. " + joinFirst(others, 4) + ".")
                    : "Appears in " + lessons.size() + " licence lessons"
                            + (others.isEmpty() ? "." : ", including " + joinFirst(others, 4) + "."));
            return out;
        }
        private static String joinFirst(List<String> ids, int max) {
            return String.join(", ", ids.subList(0, Math.min(max, ids.size())));
        }
    }

    static final class NextStep {
        final String id, track, licenceStage, artefact, transferChallenge;
        final String feedbackPrompt, nextId, nextTrack, nextKind, nextNote;
        final int quizQuestions;
        NextStep(JSONObject o) {
            id = o.optString("id"); track = o.optString("track");
            licenceStage = o.optString("licenceStage");
            artefact = o.optString("artefact");
            transferChallenge = o.optString("transferChallenge");
            feedbackPrompt = o.optString("feedbackPrompt");
            quizQuestions = o.optInt("quizQuestions", 0);
            JSONObject n = o.optJSONObject("next");
            nextId = n == null || n.isNull("id") ? "" : n.optString("id");
            nextTrack = n == null || n.isNull("track") ? "" : n.optString("track");
            nextKind = n == null ? "" : n.optString("kind");
            nextNote = n == null ? "" : n.optString("note");
        }
        boolean terminal() { return "terminal-artefact".equals(nextKind) || nextId.isEmpty(); }
        /** Card lines (chrome localised; artefact/feedback are the DE licence text). */
        List<String> cardLines(boolean german) {
            List<String> out = new ArrayList<>();
            out.add(german ? "NÄCHSTER SCHRITT" : "NEXT STEP");
            if (terminal()) {
                out.add(german
                        ? "Letzte Lizenz-Lektion: Artefakt und Transfer abschließen, dann Analyse-Hub / Masterclasses als offener nächster Schritt."
                        : "Last licence lesson: finish the artefact and transfer, then the Analyse hub / masterclasses are the open next step.");
            } else if ("next-track-first-lesson".equals(nextKind)) {
                out.add(german ? "Nächste Stufe beginnt mit " + nextId + "."
                        : "The next stage begins with " + nextId + ".");
            } else {
                out.add(german ? "Weiter mit " + nextId + "." : "Continue with " + nextId + ".");
            }
            if (!artefact.trim().isEmpty())
                out.add((german ? "Artefakt: " : "Artefact (licence text, German): ") + artefact);
            if (!feedbackPrompt.trim().isEmpty())
                out.add((german ? "Feedback-Frage: " : "Feedback prompt (German): ") + feedbackPrompt);
            return out;
        }
    }

    private final List<Term> terms;
    private final Map<String, NextStep> nextById;

    private LessonGlossary(List<Term> terms, Map<String, NextStep> nextById) {
        this.terms = terms; this.nextById = nextById;
    }

    static LessonGlossary parse(String glossaryJson, String nextStepJson) {
        List<Term> terms = new ArrayList<>();
        Map<String, NextStep> next = new LinkedHashMap<>();
        try {
            JSONArray arr = new JSONObject(glossaryJson == null ? "{}" : glossaryJson)
                    .optJSONArray("terms");
            if (arr != null) for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                String term = o == null ? "" : o.optString("term", o.optString("termDe"));
                if (o == null || term.isEmpty()) continue;
                List<String> lessons = new ArrayList<>();
                JSONArray ls = o.optJSONArray("lessons");
                if (ls != null) for (int k = 0; k < ls.length(); k++) lessons.add(ls.optString(k));
                // Unified glossary (integration 2026-12-24): definition is a
                // bilingual {en,de} object; definitionDe/En mirror it.
                JSONObject def = o.optJSONObject("definition");
                String defDe = def != null ? def.optString("de") : o.optString("definition");
                JSONObject mis = o.optJSONObject("misconception");
                terms.add(new Term(term, o.optString("en", o.optString("termEn")),
                        defDe, def != null ? def.optString("en")
                                : o.optString("definitionEn"),
                        mis == null ? "" : mis.optString("de"),
                        mis == null ? "" : mis.optString("en"), lessons));
            }
        } catch (Exception ignored) { terms.clear(); }
        try {
            JSONArray arr = new JSONObject(nextStepJson == null ? "{}" : nextStepJson)
                    .optJSONArray("lessons");
            if (arr != null) for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !o.optString("id").isEmpty())
                    next.put(o.optString("id"), new NextStep(o));
            }
        } catch (Exception ignored) { next.clear(); }
        return new LessonGlossary(terms, next);
    }

    /** Load both assets; empty (never crashing) when absent/malformed. */
    static LessonGlossary load(android.content.Context c) {
        return parse(readAsset(c, GLOSSARY_ASSET), readAsset(c, NEXT_STEP_ASSET));
    }

    private static String readAsset(android.content.Context c, String name) {
        if (c == null) return "";
        try (java.io.InputStream in = c.getAssets().open(name)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) { return ""; }
    }

    List<Term> allTerms() { return Collections.unmodifiableList(terms); }
    int nextStepCount() { return nextById.size(); }

    /** Terms taught/used in this lesson, in glossary order. */
    List<Term> termsForLesson(String lessonId) {
        List<Term> out = new ArrayList<>();
        if (lessonId == null) return out;
        for (Term t : terms) if (t.lessons.contains(lessonId)) out.add(t);
        return out;
    }

    NextStep nextStepFor(String lessonId) {
        return lessonId == null ? null : nextById.get(lessonId);
    }

    /** True when every term carries both definitions (EN/DE parity). */
    boolean definitionsParity() {
        if (terms.isEmpty()) return false;
        for (Term t : terms)
            if (t.definitionDe.trim().isEmpty() || t.definitionEn.trim().isEmpty()
                    || t.en.trim().isEmpty()) return false;
        return true;
    }

    /** True when every term carries both misconceptions (EN/DE parity). */
    boolean misconceptionsParity() {
        if (terms.isEmpty()) return false;
        for (Term t : terms)
            if (t.misconceptionDe.trim().isEmpty()
                    || t.misconceptionEn.trim().isEmpty()) return false;
        return true;
    }
}
