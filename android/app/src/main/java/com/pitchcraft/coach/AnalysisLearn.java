package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Guided data-analysis learning path (Lane B): twelve short,
 * diagram-first modules that teach reading the numbers the Analyse hub
 * shows — xG, chance quality vs finishing, PPDA, progression/field
 * tilt, sample size/uncertainty, benchmark percentiles, tracking data,
 * xT/VAEP action value, cohort pitfalls, opponent/possession
 * adjustment, set-piece value, goalkeeper/post-shot.
 *
 * <p>Each module is one picture, one line, and one commit-before-reveal
 * check in the spirit of QuizPredict/ReaderQuizChecks: the coach taps an
 * answer, it locks, then the feedback shows. The first committed result
 * is what progress records; re-checking a module clears it first, so a
 * stored result is never a post-reveal edit. Scenario numbers are
 * labelled worked examples in the UI, never presented as match data.
 *
 * <p>Pure logic: module table, progress in {@link KeyValueStore}, and
 * lesson-link resolution. All copy lives in
 * {@code res/values/analysis_learn_strings.xml} (+ values-de); the screen
 * maps module index to string resources, so this class stays JVM-testable.
 * Lesson links resolve against real curriculum titles/outcomes at
 * runtime and stay absent when nothing matches — no invented lesson ids.
 */
final class AnalysisLearn {

    // Diagram kinds, drawn by AnalysisLearnScreen.Diagram.
    static final int DIAGRAM_XG_SHOTS = 0;
    static final int DIAGRAM_CHANCE_BARS = 1;
    static final int DIAGRAM_PPDA_PRESS = 2;
    static final int DIAGRAM_FIELD_TILT = 3;
    static final int DIAGRAM_SAMPLE_INTERVAL = 4;
    static final int DIAGRAM_PERCENTILE_STRIP = 5;
    static final int DIAGRAM_TRACKING_VORONOI = 6;
    static final int DIAGRAM_ACTION_VALUE = 7;
    static final int DIAGRAM_COHORT_FUNNEL = 8;
    static final int DIAGRAM_ADJUSTMENT = 9;
    static final int DIAGRAM_SET_PIECE = 10;
    static final int DIAGRAM_GK_POSTSHOT = 11;

    static final class Module {
        final String id;
        final int diagram;
        /** Index of the correct option (0..2). Options render in authored order. */
        final int correct;
        /** Lowercase phrases matched against lesson title, then outcome. */
        final String[] lessonKeywords;
        /** Existing route where this module is applied next (no dead end). */
        final String applyRoute;

        Module(String id, int diagram, int correct, String applyRoute,
               String... lessonKeywords) {
            this.id = id;
            this.diagram = diagram;
            this.correct = correct;
            this.applyRoute = applyRoute;
            this.lessonKeywords = lessonKeywords;
        }
    }

    private static final List<Module> MODULES = new ArrayList<>();

    static {
        MODULES.add(new Module("read-xg", DIAGRAM_XG_SHOTS, 0, "matchvideo",
                "expected goals", "xg"));
        MODULES.add(new Module("chance-vs-finishing", DIAGRAM_CHANCE_BARS, 1, "guidedmatch",
                "finishing", "chance quality", "expected goals"));
        MODULES.add(new Module("pressing-ppda", DIAGRAM_PPDA_PRESS, 2, "matchvideo",
                "ppda", "pressing", "gegenpress"));
        MODULES.add(new Module("progression-tilt", DIAGRAM_FIELD_TILT, 1, "matchvideo",
                "field tilt", "progression", "final third", "territory"));
        MODULES.add(new Module("sample-uncertainty", DIAGRAM_SAMPLE_INTERVAL, 2, "benchmark",
                "sample size", "uncertainty", "confidence interval", "small sample"));
        MODULES.add(new Module("benchmark-percentile", DIAGRAM_PERCENTILE_STRIP, 0, "benchmark",
                "percentile", "benchmark", "cohort"));
        MODULES.add(new Module("reading-tracking", DIAGRAM_TRACKING_VORONOI, 1, "trackingclip",
                "tracking", "voronoi", "pitch control", "sprint"));
        MODULES.add(new Module("action-value-xt-vaep", DIAGRAM_ACTION_VALUE, 2, "matchvideo",
                "expected threat", "xt", "vaep", "action value"));
        MODULES.add(new Module("cohort-pitfalls", DIAGRAM_COHORT_FUNNEL, 1, "benchmark",
                "cohort", "selection bias", "benchmark", "role"));
        MODULES.add(new Module("opponent-adjustment", DIAGRAM_ADJUSTMENT, 1, "matchlab",
                "opponent adjustment", "possession adjustment", "adjusted", "strength of schedule"));
        MODULES.add(new Module("set-piece-value", DIAGRAM_SET_PIECE, 2, "guidedmatch",
                "set piece", "set-piece", "corner", "free kick"));
        MODULES.add(new Module("gk-post-shot", DIAGRAM_GK_POSTSHOT, 1, "guidedmatch",
                "goalkeeper", "post-shot", "psxg", "shot stopping"));
    }

    private AnalysisLearn() {
    }

    static List<Module> modules() {
        return Collections.unmodifiableList(MODULES);
    }

    static int count() {
        return MODULES.size();
    }

    // ---- progress (first committed answer is the record) ----

    private static String key(String moduleId) {
        return "analysislearn.v1." + moduleId;
    }

    /** True once the module has a committed answer. */
    static boolean isDone(KeyValueStore kv, String moduleId) {
        return kv != null && !kv.get(key(moduleId), "").isEmpty();
    }

    /** True when the committed answer was correct; false when wrong or not done. */
    static boolean wasCorrect(KeyValueStore kv, String moduleId) {
        return kv != null && "1".equals(kv.get(key(moduleId), ""));
    }

    /**
     * Record a committed answer. Only the first commit counts: returns
     * false and changes nothing when the module is already done, so the
     * reveal can never rewrite the record.
     */
    static boolean record(KeyValueStore kv, String moduleId, boolean correct) {
        if (kv == null || isDone(kv, moduleId)) return false;
        kv.put(key(moduleId), correct ? "1" : "0");
        return true;
    }

    /** Clear one module so it can be re-checked with a fresh commit. */
    static void clear(KeyValueStore kv, String moduleId) {
        if (kv != null) kv.put(key(moduleId), "");
    }

    static void resetAll(KeyValueStore kv) {
        for (Module m : MODULES) clear(kv, m.id);
    }

    static int doneCount(KeyValueStore kv) {
        int n = 0;
        for (Module m : MODULES) if (isDone(kv, m.id)) n++;
        return n;
    }

    static int correctCount(KeyValueStore kv) {
        int n = 0;
        for (Module m : MODULES) if (wasCorrect(kv, m.id)) n++;
        return n;
    }

    /** Index of the first unfinished module, or -1 when the path is complete. */
    static int nextModule(KeyValueStore kv) {
        for (int i = 0; i < MODULES.size(); i++) {
            if (!isDone(kv, MODULES.get(i).id)) return i;
        }
        return -1;
    }

    // ---- mastery / recommended next (Lane B): every state has one action ----

    static final int MASTERY_NOT_STARTED = 0;
    static final int MASTERY_IN_PROGRESS = 1;
    /** All done, but a first answer was wrong: re-check before applying. */
    static final int MASTERY_COMPLETE_WITH_GAPS = 2;
    static final int MASTERY_MASTERED = 3;

    static int mastery(KeyValueStore kv) {
        int done = doneCount(kv);
        if (done == 0) return MASTERY_NOT_STARTED;
        if (done < MODULES.size()) return MASTERY_IN_PROGRESS;
        return correctCount(kv) == MODULES.size()
                ? MASTERY_MASTERED : MASTERY_COMPLETE_WITH_GAPS;
    }

    /**
     * The recommended next module index: first unfinished; when all are
     * done, the first module whose first answer was wrong (re-check it);
     * -1 only when mastered, where the next action leaves the path.
     */
    static int recommendedModule(KeyValueStore kv) {
        int next = nextModule(kv);
        if (next >= 0) return next;
        for (int i = 0; i < MODULES.size(); i++) {
            if (!wasCorrect(kv, MODULES.get(i).id)) return i;
        }
        return -1;
    }

    /** True when the recommendation is a re-check, not a first attempt. */
    static boolean recommendedIsRecheck(KeyValueStore kv) {
        int i = recommendedModule(kv);
        return i >= 0 && isDone(kv, MODULES.get(i).id);
    }

    /**
     * The one concrete next action route from any progress state:
     * unfinished/re-check stays in analysislearn; mastered applies the
     * path in a guided match analysis. Never empty (no dead end).
     */
    static String nextActionRoute(KeyValueStore kv) {
        return recommendedModule(kv) >= 0 ? "analysislearn" : "guidedmatch";
    }

    /** Module by id, or null. */
    static Module module(String id) {
        if (id == null) return null;
        for (Module m : MODULES) if (m.id.equals(id)) return m;
        return null;
    }

    // ---- lesson links (resolved against the real curriculum, never invented) ----

    /**
     * First lesson id whose title matches a keyword, else first whose
     * outcome matches, else null. {@code titles} and {@code outcomes} are
     * id-keyed maps in curriculum order (use a LinkedHashMap); either may
     * be null. Keywords of three letters or fewer (xg) must match a whole
     * token, so "boxing" never links the xG module.
     */
    static String resolveLesson(Module module, Map<String, String> titles,
                                Map<String, String> outcomes) {
        String hit = matchIn(module, titles);
        return hit != null ? hit : matchIn(module, outcomes);
    }

    private static String matchIn(Module module, Map<String, String> byId) {
        if (module == null || byId == null) return null;
        for (String keyword : module.lessonKeywords) {
            for (Map.Entry<String, String> e : byId.entrySet()) {
                if (e.getKey() != null && matches(e.getValue(), keyword)) return e.getKey();
            }
        }
        return null;
    }

    static boolean matches(String text, String keyword) {
        if (text == null || keyword == null || keyword.isEmpty()) return false;
        String hay = text.toLowerCase(Locale.ROOT);
        String needle = keyword.toLowerCase(Locale.ROOT);
        if (needle.length() > 3) return hay.contains(needle);
        for (String token : hay.split("[^a-z0-9]+")) {
            if (token.equals(needle)) return true;
        }
        return false;
    }
}
