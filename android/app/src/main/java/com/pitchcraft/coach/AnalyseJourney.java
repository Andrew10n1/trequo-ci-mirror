package com.pitchcraft.coach;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The Analyse guided journey (owner: "data analysis hub guided and make
 * me learn", 2026-12-22): one front-door path instead of a menu of
 * tools — Question -&gt; Pick a match -&gt; Read evidence -&gt;
 * Interpret -&gt; Next step / learn. {@link AnalyseHomeScreen} renders
 * the strip, the question chips and the always-present next-step card
 * from this table, and every action routes to a screen that already
 * exists (catalogues, demo, clip import, guide, analysislearn,
 * session) — nothing is duplicated here.
 *
 * <p>Copy is deliberately short: a question, what to look for, and one
 * interpretation prompt. The evidence itself stays on the match
 * screen, labelled Measured/Detected there; this table makes no
 * football claim of its own. All copy resolves from
 * strings_analyse_journey.xml (EN mirrors the former inline literals,
 * DE the former inline German); stored question ids, routes and
 * metric/phase ids are data and never localised.
 */
final class AnalyseJourney {

    /** Store key for the coach's chosen question (new key, never renamed). */
    static final String QUESTION_KEY = "analyse.journey.question";

    /** The five journey steps, in order, as shown on the strip. */
    static final int[] STEP_RES = {
            R.string.aj_step_question, R.string.aj_step_pick,
            R.string.aj_step_evidence, R.string.aj_step_interpret,
            R.string.aj_step_next};

    static List<String> stepLabels(Context c) {
        List<String> out = new ArrayList<>(STEP_RES.length);
        for (int res : STEP_RES) out.add(c.getString(res));
        return out;
    }

    /** Front-door state the next-step card answers. */
    enum State { READY, NO_RESULTS, OFFLINE }

    /** One coach question: what to look for, how to read it, where to learn it. */
    static final class Question {
        final String id;
        final int labelRes;
        /** Evidence cue, shown while picking and on the match. */
        final int lookForRes;
        /** Interpretation prompt once evidence is on screen. */
        final int interpretRes;
        final int learnLabelRes;
        /** Existing RouteRegistry page key. */
        final String learnRoute;
        // Lane 5 carry-through: the metrics that answer this question
        // (MetricExplainer ids), and the learn module that teaches
        // reading them. The question filters evidence and lands on a
        // named module instead of a generic learn route.
        final String[] metricIds;
        final String learnModuleId;

        Question(String id, int labelRes, int lookForRes, int interpretRes,
                 int learnLabelRes, String learnRoute,
                 String learnModuleId, String... metricIds) {
            this.id = id;
            this.labelRes = labelRes;
            this.lookForRes = lookForRes;
            this.interpretRes = interpretRes;
            this.learnLabelRes = learnLabelRes;
            this.learnRoute = learnRoute;
            this.learnModuleId = learnModuleId;
            this.metricIds = metricIds == null ? new String[0] : metricIds.clone();
        }

        String label(Context c) { return c.getString(labelRes); }
        String lookFor(Context c) { return c.getString(lookForRes); }
        String interpret(Context c) { return c.getString(interpretRes); }
        String learnLabel(Context c) { return c.getString(learnLabelRes); }
    }

    static final List<Question> QUESTIONS = Collections.unmodifiableList(Arrays.asList(
            new Question("concede", R.string.aj_q_concede_label,
                    R.string.aj_q_concede_look_for,
                    R.string.aj_q_concede_interpret,
                    R.string.aj_q_concede_learn, "analysisguide",
                    "read-xg", "xg", "field-tilt", "ppda", "vaep"),
            new Question("space", R.string.aj_q_space_label,
                    R.string.aj_q_space_look_for,
                    R.string.aj_q_space_interpret,
                    R.string.aj_q_space_learn, "analysislearn",
                    "action-value-xt-vaep", "xt", "progression", "field-tilt", "xa"),
            new Question("press", R.string.aj_q_press_label,
                    R.string.aj_q_press_look_for,
                    R.string.aj_q_press_interpret,
                    R.string.aj_q_press_learn, "analysislearn",
                    "pressing-ppda", "ppda", "progression", "vaep", "field-tilt"),
            new Question("train", R.string.aj_q_train_label,
                    R.string.aj_q_train_look_for,
                    R.string.aj_q_train_interpret,
                    R.string.aj_q_train_learn, "session",
                    "benchmark-percentile", "benchmark", "xg", "progression", "tracking-speed"),
            new Question("setpieces", R.string.aj_q_setpieces_label,
                    R.string.aj_q_setpieces_look_for,
                    R.string.aj_q_setpieces_interpret,
                    R.string.aj_q_setpieces_learn, "analysislearn",
                    "set-piece-value", "xg", "counts", "vaep"),
            new Question("buildup", R.string.aj_q_buildup_label,
                    R.string.aj_q_buildup_look_for,
                    R.string.aj_q_buildup_interpret,
                    R.string.aj_q_buildup_learn, "analysislearn",
                    "progression-tilt", "progression", "xt", "network", "field-tilt"),
            new Question("player", R.string.aj_q_player_label,
                    R.string.aj_q_player_look_for,
                    R.string.aj_q_player_interpret,
                    R.string.aj_q_player_learn, "analysislearn",
                    "benchmark-percentile", "benchmark", "progression", "vaep"),
            new Question("opponent", R.string.aj_q_opponent_label,
                    R.string.aj_q_opponent_look_for,
                    R.string.aj_q_opponent_interpret,
                    R.string.aj_q_opponent_learn, "analysislearn",
                    "opponent-adjustment", "field-tilt", "xg", "ppda", "progression")));

    /** The one next action. Route is a page key, or a screen-local
     *  pseudo-route the home screen handles itself: "question" (focus
     *  the chips), "search" (focus the match field), "demo" (open the
     *  tracked demo through the usual selection). */
    static final class Next {
        final String title;
        final String body;
        final String actionLabel;
        final String route;

        Next(String title, String body, String actionLabel, String route) {
            this.title = title;
            this.body = body;
            this.actionLabel = actionLabel;
            this.route = route;
        }
    }

    private AnalyseJourney() {}

    /** The chosen question, or null for none/unknown (never throws). */
    static Question question(String id) {
        if (id == null) return null;
        for (Question q : QUESTIONS) if (q.id.equals(id)) return q;
        return null;
    }

    /** Strip position (0-based) the coach is on: asking, or picking. */
    static int currentStep(String questionId) {
        return question(questionId) == null ? 0 : 1;
    }

    /**
     * The next step is always present — including empty, no-result and
     * offline states, which guide to what still works on this device
     * instead of ending in an error paragraph.
     */
    static Next next(Context c, String questionId, State state,
                     boolean hasMatches, int savedCount) {
        if (state == State.OFFLINE) {
            return new Next(c.getString(R.string.aj_next_offline_title),
                    c.getString(R.string.aj_next_offline_body),
                    c.getString(R.string.aj_open_demo), "demo");
        }
        if (state == State.NO_RESULTS) {
            return new Next(c.getString(R.string.aj_next_none_title),
                    c.getString(R.string.aj_next_none_body),
                    c.getString(R.string.aj_import_clip), "clipimport");
        }
        Question q = question(questionId);
        if (q == null) {
            return new Next(c.getString(R.string.aj_next_start_title),
                    c.getString(R.string.aj_next_start_body),
                    c.getString(R.string.aj_choose_question), "question");
        }
        if (hasMatches) {
            return new Next(c.getString(R.string.aj_next_pick_title),
                    c.getString(R.string.aj_next_pick_body, q.lookFor(c)),
                    c.getString(R.string.aj_search_match), "search");
        }
        if (savedCount > 0) {
            return new Next(c.getString(R.string.aj_next_reopen_title),
                    c.getResources().getQuantityString(R.plurals.aj_next_reopen_body, savedCount, savedCount,
                            q.interpret(c)),
                    c.getString(R.string.aj_saved_analyses), "profile");
        }
        return new Next(c.getString(R.string.aj_next_pick_clip_title),
                c.getString(R.string.aj_next_pick_clip_body, q.lookFor(c)),
                c.getString(R.string.aj_open_demo), "demo");
    }

    /** Guided (question-led) or unguided (free explore); both end in a step. */
    enum Mode { GUIDED, UNGUIDED }

    /**
     * Unguided next step (Lane B): no question required, never a dead end.
     * Free explore still lands somewhere concrete — a match to open,
     * saved evidence to reopen, or, once evidence is on screen, the graded
     * artefact that turns browsing into a coaching decision.
     */
    static Next unguidedNext(Context c, State state, boolean hasMatches,
                             int savedCount, boolean hasEvidence) {
        if (state == State.OFFLINE) {
            return new Next(c.getString(R.string.aj_unguided_offline_title),
                    c.getString(R.string.aj_next_offline_body),
                    c.getString(R.string.aj_open_demo), "demo");
        }
        if (state == State.NO_RESULTS) {
            return new Next(c.getString(R.string.aj_next_none_title),
                    c.getString(R.string.aj_next_none_body),
                    c.getString(R.string.aj_import_clip), "clipimport");
        }
        if (hasEvidence) {
            return new Next(c.getString(R.string.aj_unguided_artefact_title),
                    c.getString(R.string.aj_unguided_artefact_body),
                    c.getString(R.string.aj_write_artefact), "artefacts");
        }
        if (hasMatches) {
            return new Next(c.getString(R.string.aj_unguided_open_title),
                    c.getString(R.string.aj_unguided_open_body),
                    c.getString(R.string.aj_browse_matches), "study");
        }
        if (savedCount > 0) {
            return new Next(c.getString(R.string.aj_unguided_saved_title),
                    c.getResources().getQuantityString(R.plurals.aj_unguided_saved_body, savedCount, savedCount),
                    c.getString(R.string.aj_saved_analyses), "profile");
        }
        return new Next(c.getString(R.string.aj_unguided_demo_title),
                c.getString(R.string.aj_unguided_demo_body),
                c.getString(R.string.aj_open_demo), "demo");
    }

    /** The guided/unguided switch itself is a step, not a settings hunt. */
    static Next switchMode(Context c, Mode from) {
        if (from == Mode.UNGUIDED) {
            return new Next(c.getString(R.string.aj_switch_guided_title),
                    c.getString(R.string.aj_switch_guided_body),
                    c.getString(R.string.aj_choose_question), "question");
        }
        return new Next(c.getString(R.string.aj_switch_free_title),
                c.getString(R.string.aj_switch_free_body),
                c.getString(R.string.aj_explore_unguided), "study");
    }

    /** How many days back still counts as recent for ranking. */
    static final int RECENT_DAYS = 7;

    /**
     * Chosen-question ranking of search results, recent first: a match
     * played within the last {@link #RECENT_DAYS} days leads whatever its
     * data level, so last night's score-only top-5 game is never buried
     * under old event-data matches. The rest rank by the data level that
     * can answer the question (event data first for concede/space/press;
     * input order for train/no question) and the card states the look-for
     * cue. Recent matches order newest first, stable on ties; the rest is
     * stable within a level; no match is hidden by the question.
     */
    static java.util.List<IndexedMatch> rankForQuestion(
            java.util.List<IndexedMatch> matches, String questionId) {
        return rankForQuestion(matches, questionId,
                java.time.LocalDate.now().toString());
    }

    /** As above, with the reference day explicit (tests, fixed clocks). */
    static java.util.List<IndexedMatch> rankForQuestion(
            java.util.List<IndexedMatch> matches, String questionId,
            String todayIso) {
        java.util.List<IndexedMatch> out = new java.util.ArrayList<>();
        if (matches == null) return out;
        java.util.List<IndexedMatch> recent = new java.util.ArrayList<>();
        java.util.List<IndexedMatch> rest = new java.util.ArrayList<>();
        for (IndexedMatch m : matches) {
            if (isRecent(m.date, todayIso)) recent.add(m); else rest.add(m);
        }
        // ISO dates order lexicographically; sort is stable, so ties and
        // the index's own order survive.
        recent.sort((x, y) -> y.date.compareTo(x.date));
        out.addAll(recent);
        Question q = question(questionId);
        if (q == null || "train".equals(q.id)) { out.addAll(rest); return out; }
        for (IndexedMatch.Level level : IndexedMatch.Level.values()) {
            for (IndexedMatch m : rest) if (m.level() == level) out.add(m);
        }
        return out;
    }

    /**
     * Played within the last {@link #RECENT_DAYS} days, today included.
     * Future fixtures, undated rows and unparseable dates are not recent;
     * a missing/invalid reference day disables the recent bucket rather
     * than guessing.
     */
    static boolean isRecent(String dateIso, String todayIso) {
        if (dateIso == null || todayIso == null) return false;
        try {
            long age = java.time.LocalDate.parse(todayIso).toEpochDay()
                    - java.time.LocalDate.parse(dateIso).toEpochDay();
            return age >= 0 && age <= RECENT_DAYS;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** One-line card cue for the chosen question, or "" for none. */
    static String cardCue(Context c, String questionId) {
        Question q = question(questionId);
        if (q == null) return "";
        return c.getString(R.string.aj_card_cue, q.label(c), q.lookFor(c));
    }

    // ---- question carry-through (Lane B): the chosen question filters
    // ---- and highlights evidence, it is not just stored ----

    /**
     * Metric ids (MetricExplainer) this question asks about, in reading
     * order. Empty for no/unknown question: every metric reads equal.
     */
    static List<String> metricIds(String questionId) {
        // One table only: the Question's own ids (Lane B removed a second,
        // divergent switch that disagreed with the question definitions).
        Question q = question(questionId);
        if (q == null) return Collections.emptyList();
        return Collections.unmodifiableList(Arrays.asList(q.metricIds.clone()));
    }

    /** True when this metric answers the chosen question. */
    static boolean highlightsMetric(String questionId, String metricId) {
        return metricId != null && metricIds(questionId).contains(metricId);
    }

    /**
     * Guided-match phase ids this question asks about, in reading order
     * (ids from GuidedMatchAnalysis.phasesFor, both spines).
     */
    static List<String> phaseIds(String questionId) {
        Question q = question(questionId);
        if (q == null) return Collections.emptyList();
        switch (q.id) {
            case "concede":
                return Collections.unmodifiableList(Arrays.asList(
                        "transitions", "finalthird", "setpieces", "chances"));
            case "space":
                return Collections.unmodifiableList(Arrays.asList(
                        "buildup", "finalthird", "shape", "chances"));
            case "press":
                return Collections.unmodifiableList(Arrays.asList(
                        "pressing", "press", "buildup", "transitions"));
            case "train":
                return Collections.unmodifiableList(Arrays.asList(
                        "gamestate", "gameplan", "finalthird", "setpieces"));
            case "setpieces":
                return Collections.unmodifiableList(Arrays.asList(
                        "setpieces", "finalthird", "chances", "transitions"));
            case "buildup":
                return Collections.unmodifiableList(Arrays.asList(
                        "buildup", "shape", "pressing", "transitions"));
            case "player":
                return Collections.unmodifiableList(Arrays.asList(
                        "chances", "finalthird", "shape", "gamestate"));
            case "opponent":
                return Collections.unmodifiableList(Arrays.asList(
                        "gameplan", "pressing", "transitions", "setpieces"));
            default:
                return Collections.emptyList();
        }
    }

    /** True when this guided phase answers the chosen question. */
    static boolean highlightsPhase(String questionId, String phaseId) {
        return phaseId != null && phaseIds(questionId).contains(phaseId);
    }

    /** Extracts the id an item is ordered by. */
    interface IdOf<T> {
        String id(T item);
    }

    /**
     * Stable question ordering: highlighted items first, in the
     * question's reading order; everything else keeps its order after.
     * Nothing is hidden — filtering here means ordering + highlight.
     */
    static <T> List<T> orderForQuestion(List<T> items, String questionId,
                                        IdOf<T> idOf, List<String> priority) {
        List<T> out = new ArrayList<>();
        if (items == null) return out;
        if (priority == null || priority.isEmpty()) {
            out.addAll(items);
            return out;
        }
        for (String id : priority) {
            for (T item : items) {
                if (id.equals(idOf.id(item)) && !out.contains(item)) out.add(item);
            }
        }
        for (T item : items) if (!out.contains(item)) out.add(item);
        return out;
    }

    /** Metric-card ordering for the chosen question. */
    static <T> List<T> orderForQuestion(List<T> items, String questionId,
                                        IdOf<T> idOf) {
        return orderForQuestion(items, questionId, idOf, metricIds(questionId));
    }

    /** Guided-phase ordering for the chosen question. */
    static <T> List<T> orderPhasesForQuestion(List<T> items, String questionId,
                                              IdOf<T> idOf) {
        return orderForQuestion(items, questionId, idOf, phaseIds(questionId));
    }

    /**
     * The one next action after evidence, carrying the question: commit
     * the highlighted phase reads first, then interpret, then the learn
     * route for that question. Always returns an action (no dead end),
     * including video-only (no event data) sessions.
     */
    static Next nextAfterEvidence(Context c, String questionId,
                                  int readsCommitted, boolean hasEventData) {
        Question q = question(questionId);
        if (q == null) {
            return new Next(c.getString(R.string.aj_evidence_pick_title),
                    c.getString(R.string.aj_evidence_pick_body),
                    c.getString(R.string.aj_choose_question), "analysehome");
        }
        if (readsCommitted < 1) {
            return new Next(
                    c.getString(R.string.aj_evidence_answer_title, q.label(c)),
                    c.getString(R.string.aj_evidence_commit_body, q.lookFor(c)),
                    c.getString(R.string.aj_commit_read), "guidedmatch");
        }
        if (!hasEventData) {
            return new Next(q.interpret(c),
                    c.getString(R.string.aj_evidence_video_body, q.lookFor(c)),
                    q.learnLabel(c), q.learnRoute);
        }
        return new Next(q.interpret(c),
                c.getString(R.string.aj_evidence_in_body),
                q.learnLabel(c), q.learnRoute);
    }

    /**
     * Guided flow closes in a graded artefact (Lane B): after a committed
     * read the next step is writing it up against the rubric, not another
     * screen of numbers. Before any read, the artefact would be assertion,
     * so the step sends the coach back to commit the read first.
     */
    static Next artefactNext(Context c, String questionId, int readsCommitted) {
        Question q = question(questionId);
        if (q == null) {
            return new Next(c.getString(R.string.aj_evidence_pick_title),
                    c.getString(R.string.aj_artefact_pick_body),
                    c.getString(R.string.aj_choose_question), "question");
        }
        if (readsCommitted < 1) {
            return new Next(c.getString(R.string.aj_artefact_commit_title),
                    c.getString(R.string.aj_artefact_commit_body, q.lookFor(c)),
                    c.getString(R.string.aj_commit_read), "guidedmatch");
        }
        return new Next(q.interpret(c),
                c.getString(R.string.aj_artefact_write_body),
                c.getString(R.string.aj_write_artefact), "artefacts");
    }

    /** MetricExplainer ids that answer the chosen question (empty = none). */
    static String[] metricIdsFor(String questionId) {
        Question q = question(questionId);
        return q == null ? new String[0] : q.metricIds.clone();
    }

    /** True when a metric card is evidence for the chosen question. */
    static boolean isEvidenceFor(String questionId, String metricId) {
        if (metricId == null) return false;
        for (String id : metricIdsFor(questionId)) {
            if (id.equals(metricId)) return true;
        }
        return false;
    }

    /** AnalysisLearn module that teaches this question's metrics, or "". */
    static String learnModuleFor(String questionId) {
        Question q = question(questionId);
        return q == null ? "" : q.learnModuleId;
    }

    /**
     * The carry-through line shown on every match/evidence screen the
     * question follows the coach to (Lane 5) — question, look-for and
     * interpret prompt, "" when no question is chosen.
     */
    static String carryLine(Context c, String questionId) {
        Question q = question(questionId);
        if (q == null) return "";
        return c.getString(R.string.aj_carry_line, q.label(c), q.lookFor(c),
                q.interpret(c));
    }

    /**
     * Evidence -> interpret -> next-step continuity (Lane 5): after
     * evidence is on screen the coach is never left at a dead end —
     * interpret the chosen question, then the named learn module (or
     * session planning for "train"). Without evidence yet, the next
     * step is picking a match, with the look-for cue attached.
     */
    static Next continuity(Context c, String questionId, boolean hasEvidence) {
        Question q = question(questionId);
        if (q == null) {
            return new Next(c.getString(R.string.aj_next_start_title),
                    c.getString(R.string.aj_next_start_body),
                    c.getString(R.string.aj_choose_question), "question");
        }
        if (!hasEvidence) {
            return new Next(c.getString(R.string.aj_next_pick_title),
                    c.getString(R.string.aj_next_pick_body, q.lookFor(c)),
                    c.getString(R.string.aj_search_match), "search");
        }
        if ("train".equals(q.id)) {
            return new Next(q.interpret(c),
                    c.getString(R.string.aj_continuity_train_body),
                    q.learnLabel(c), q.learnRoute);
        }
        return new Next(q.interpret(c),
                c.getString(R.string.aj_continuity_learn_body, q.learnModuleId),
                q.learnLabel(c), q.learnRoute);
    }

    /** After evidence: interpret, then learn — the step that teaches. */
    static Next learn(Context c, String questionId) {
        Question q = question(questionId);
        if (q == null) {
            return new Next(c.getString(R.string.aj_learn_title),
                    c.getString(R.string.aj_learn_body),
                    c.getString(R.string.aj_learn_data), "analysislearn");
        }
        return new Next(q.interpret(c),
                c.getString(R.string.aj_learn_look_body, q.lookFor(c)),
                q.learnLabel(c), q.learnRoute);
    }
}
