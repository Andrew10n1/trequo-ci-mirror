package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Intelligence layer of the Trequo experience architecture (2026-11-29): pure, read-only evidence and
 * adaptive recommendations for Home, Learn, Analyse, Tactical Board, Create and Profile. It never calls
 * a model, never writes a key, and never invents a weakness, mastery, feedback or progress. Every
 * recommendation carries a "why" sentence built only from stored counts or an explicit "not recorded".
 * Free text (match observations, workflow notes, lesson answers) is counted but never copied. The
 * bounded context is meant to be embedded by the owner into each environment, so Coach K reads the work
 * in front of the coach instead of living in a separate chat destination. Implemented, not device-verified.
 */
final class CoachIntelligenceEvidence {
    static final String ENV_HOME = "home";
    static final String ENV_LEARN = "learn";
    static final String ENV_ANALYSE = "analyse";
    static final String ENV_BOARD = "board";
    static final String ENV_CREATE = "create";
    static final String ENV_PROFILE = "profile";
    /**
     * Lane E (3 Dec 2026), additive only: the Feedback debrief page collects the same snapshot with
     * feedback-first fact ordering. No existing environment changes: the ranking, reading and
     * questions for home/learn/analyse/board/create/profile are byte-identical.
     */
    static final String ENV_FEEDBACK = "feedback";
    /** Backwards-compatible aliases for the first slice. */
    static final String HUB_LEARN = ENV_LEARN;
    static final String HUB_ANALYSE = ENV_ANALYSE;
    static final String HUB_CREATE = ENV_CREATE;
    static final String HUB_PROFILE = ENV_PROFILE;
    static final String HUB_BOARD = ENV_BOARD;

    static final String NOT_RECORDED = "not recorded";
    static final int MAX_CONTEXT_CHARS = 1200;
    private static final int MAX_CONTEXT_FACTS = 6;
    private static final int MAX_LOW_QUIZ_TITLES = 3;
    private static final double REVISIT_BELOW = ProfileEvidence.REVISIT_BELOW;
    /** Authored Game Model keys only; names taken from GameModelRules, never a user-typed value. */
    private static final String[] MODEL_KEYS = {"model.build", "model.attack", "model.defence",
            "model.transitions", "model.extra.philosophy", "model.extra.core"};

    static final class Fact {
        final String key;
        final String label;
        final String value;
        /** Compact tile value: a real stored count or ratio, never a grade or invented figure. */
        final String shortValue;
        Fact(String key, String label, String value) {
            this(key, label, value, firstNumber(value));
        }
        Fact(String key, String label, String value, String shortValue) {
            this.key = key;
            this.label = label;
            this.value = value;
            this.shortValue = shortValue;
        }
        private static String firstNumber(String value) {
            String s = value == null ? "" : value.trim();
            int i = 0;
            while (i < s.length() && !Character.isDigit(s.charAt(i))) i++;
            if (i >= s.length()) return "\u2014";
            int j = i;
            while (j < s.length() && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '/')) j++;
            return s.substring(i, j);
        }
    }

    /** One adaptive recommendation. Every field is derived from stored evidence; none is a model reply. */
    static final class Recommendation {
        String title = "";
        String headline = "";
        String why = "";
        String objective = "";
        String experience = "";
        String connection = "";
        /** Uppercase destination for the connected-next chip. */
        String nextEnvironment = "";
    }

    static final class Snapshot {
        String environment = "";
        final List<Fact> facts = new ArrayList<>();
        final List<Recommendation> recommendations = new ArrayList<>();
        final List<String> lowQuizTitles = new ArrayList<>();
        final List<String> lowQuizScores = new ArrayList<>();
        final List<String> questions = new ArrayList<>();
        String reading = "";
        String limit = "";
        String context = "";

        // All counts below come from stored keys. None is a score, grade or inferred competency.
        int lessons;
        int quizzed;
        int practiced;
        int proficient;
        int mastered;
        int recallChecks;
        int boardCurrent;
        int boardScenarios;
        int boardPhases;
        int boardStages;
        int boardObjects;
        int boardArrows;
        int boardZones;
        int matchEvents;
        int matchReviews;
        int analysisNotes;
        int savedPlans;
        int modelLines;
        int coachingCycles;

        boolean hasEvidence() {
            return quizzed > 0 || practiced > 0 || proficient > 0 || mastered > 0 || recallChecks > 0
                    || boardCurrent > 0 || boardScenarios > 0 || boardPhases > 0 || boardStages > 0
                    || matchEvents > 0 || matchReviews > 0 || analysisNotes > 0 || savedPlans > 0
                    || modelLines > 0 || coachingCycles > 0;
        }
    }

    private CoachIntelligenceEvidence() {
    }

    /** Collects a bounded snapshot. {@code tracks} is the existing curriculum JSON; {@code store} is the device store. */
    static Snapshot collect(KeyValueStore store, JSONArray tracks, String environment) {
        return finish(collectCounts(store, tracks), environment);
    }

    /** One count pass shared by several environments. Home used to run a full collect per
        environment (LEARN for the focus panel, HOME for the insight strip): two scans of all 121
        lessons plus two parses of every stored blob (board, match, reviews, sessions, cycles).
        The counts are environment-independent; only the facts order, reading, questions and
        recommendation depend on it, so those are derived per environment from one count pass. */
    static Snapshot[] collectForEnvironments(KeyValueStore store, JSONArray tracks, String... environments) {
        Snapshot counts = collectCounts(store, tracks);
        Snapshot[] out = new Snapshot[environments == null ? 0 : environments.length];
        for (int i = 0; i < out.length; i++) out[i] = finish(counts, environments[i]);
        return out;
    }

    /** The environment-independent part of collect: every stored count, no derived text. */
    private static Snapshot collectCounts(KeyValueStore store, JSONArray tracks) {
        Snapshot s = new Snapshot();
        collectLessons(s, store, tracks);
        collectBoard(s, store);
        collectMatch(s, store);
        collectCreation(s, store);
        return s;
    }

    /** Derives the environment-specific view (facts, reading, questions, recommendation, context)
        from one count pass. Copies the counts: each environment gets its own facts list and
        recommendation, and nothing here mutates the shared counts. */
    private static Snapshot finish(Snapshot counts, String environment) {
        Snapshot s = new Snapshot();
        s.environment = environment == null ? "" : environment.trim().toLowerCase(Locale.ROOT);
        s.lessons = counts.lessons;
        s.quizzed = counts.quizzed;
        s.practiced = counts.practiced;
        s.proficient = counts.proficient;
        s.mastered = counts.mastered;
        s.recallChecks = counts.recallChecks;
        s.boardCurrent = counts.boardCurrent;
        s.boardScenarios = counts.boardScenarios;
        s.boardPhases = counts.boardPhases;
        s.boardStages = counts.boardStages;
        s.boardObjects = counts.boardObjects;
        s.boardArrows = counts.boardArrows;
        s.boardZones = counts.boardZones;
        s.matchEvents = counts.matchEvents;
        s.matchReviews = counts.matchReviews;
        s.analysisNotes = counts.analysisNotes;
        s.savedPlans = counts.savedPlans;
        s.modelLines = counts.modelLines;
        s.coachingCycles = counts.coachingCycles;
        s.lowQuizTitles.addAll(counts.lowQuizTitles);
        s.lowQuizScores.addAll(counts.lowQuizScores);
        buildFacts(s);
        buildReading(s);
        buildQuestions(s);
        buildRecommendations(s);
        s.context = buildContext(s);
        return s;
    }

    private static void collectLessons(Snapshot s, KeyValueStore store, JSONArray tracks) {
        if (tracks == null) return;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track == null) continue;
            JSONArray items = track.optJSONArray("lessons");
            for (int j = 0; items != null && j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                if (item == null) continue;
                s.lessons++;
                String id = item.optString("id");
                if (id.isEmpty()) continue;
                int[] score = LearnRetrieval.parseScore(store.get("quiz." + id, ""));
                if (score != null) {
                    s.quizzed++;
                    if (score[0] * 1.0 / score[1] < REVISIT_BELOW && s.lowQuizTitles.size() < MAX_LOW_QUIZ_TITLES) {
                        s.lowQuizTitles.add(item.optString("name", id));
                        s.lowQuizScores.add(score[0] + "/" + score[1]);
                    }
                }
                /* Typed reads: mastery and practice are stored as ints (putInt). Reading them as
                   strings threw ClassCastException and deleted the key on every collect — every
                   Home/Learn render wiped the learner's progress. See KeyValueStore.getInt. */
                if (store.getInt("practice." + id, 0) > 0) s.practiced++;
                int mastery = store.getInt("mastery." + id, 0);
                if (mastery >= 2) s.proficient++;
                if (mastery >= 3) s.mastered++;
            }
        }
        s.recallChecks = parseArray(store.get(LearnRetrieval.LOG_KEY, "[]")).length();
        s.coachingCycles = parseArray(store.get("workflow.cycles", "[]")).length();
    }

    private static void collectBoard(Snapshot s, KeyValueStore store) {
        JSONObject current = parseObject(store.get("board.scenario", "{}"));
        JSONObject workflow = current.optJSONObject("workflow");
        JSONArray phases = current.optJSONArray("phases");
        s.boardPhases = phases == null ? 0 : phases.length();
        for (int i = 0; phases != null && i < phases.length(); i++) {
            JSONObject phase = phases.optJSONObject(i);
            if (phase == null) continue;
            JSONArray objects = phase.optJSONArray("objects");
            JSONArray arrows = phase.optJSONArray("arrows");
            JSONArray zones = phase.optJSONArray("zones");
            s.boardObjects += objects == null ? 0 : objects.length();
            s.boardArrows += arrows == null ? 0 : arrows.length();
            s.boardZones += zones == null ? 0 : zones.length();
        }
        for (String[] stage : PitchBoardView.WORKFLOW_STAGES) {
            if (workflow != null && !workflow.optString(stage[0], "").trim().isEmpty()) s.boardStages++;
        }
        s.boardCurrent = (s.boardPhases > 0 || s.boardStages > 0 || !current.optString("name", "").trim().isEmpty()) ? 1 : 0;
        s.boardScenarios = GameModelStore.peek(store).snapshots().length();
    }

    private static void collectMatch(Snapshot s, KeyValueStore store) {
        s.matchEvents = parseArray(store.get("match.events", "[]")).length();
        JSONObject reviews = parseObject(store.get(MatchReviewEngine.KEY, "{}"));
        JSONArray list = reviews.optJSONArray("reviews");
        s.matchReviews = list == null ? 0 : list.length();
        JSONObject notes = parseObject(store.get(MatchAnalysisNotes.KEY, "{}"));
        JSONArray sets = notes.optJSONArray("sets");
        for (int i = 0; sets != null && i < sets.length(); i++) {
            JSONObject set = sets.optJSONObject(i);
            if (set == null) continue;
            JSONObject areas = set.optJSONObject("areas");
            if (areas == null) continue;
            java.util.Iterator<String> keys = areas.keys();
            while (keys.hasNext()) if (!areas.optString(keys.next(), "").trim().isEmpty()) s.analysisNotes++;
        }
    }

    private static void collectCreation(Snapshot s, KeyValueStore store) {
        SessionEvidence sessions = SessionEvidence.parse(store.get(SessionEvidence.STORE_KEY, ""));
        s.savedPlans = sessions.plansWithId + sessions.legacyEntries;
        GameModelStore model = GameModelStore.peek(store);
        for (String key : MODEL_KEYS) if (!model.areaTextByKey(key).trim().isEmpty()) s.modelLines++;
    }

    private static void buildFacts(Snapshot s) {
        List<Fact> f = s.facts;
        if (!s.hasEvidence()) {
            f.add(new Fact("empty", "Stored evidence", NOT_RECORDED));
            return;
        }
        if (s.lessons > 0) f.add(new Fact("curriculum", "Curriculum lessons (authored)", String.valueOf(s.lessons)));
        if (s.quizzed > 0) f.add(new Fact("quizzed", "Finished quizzes", s.quizzed + " of " + s.lessons
                + " (completion, not competency)", s.quizzed + "/" + s.lessons));
        if (!s.lowQuizTitles.isEmpty()) f.add(new Fact("revisit", "Quiz under 60% in",
                String.join("; ", s.lowQuizTitles) + " (a stored quiz result, not a weakness finding)",
                String.valueOf(s.lowQuizTitles.size())));
        if (s.practiced > 0) f.add(new Fact("practice", "Assessed practice recorded", s.practiced + " lesson"
                + (s.practiced == 1 ? "" : "s")));
        if (s.proficient > 0) f.add(new Fact("proficient", "Stored mastery at Proficient or above", String.valueOf(s.proficient)));
        if (s.mastered > 0) f.add(new Fact("mastered", "Stored mastery at Master", String.valueOf(s.mastered)));
        if (s.recallChecks > 0) f.add(new Fact("recall", "Recall checks logged", s.recallChecks + " (not a competency score)"));
        if (s.coachingCycles > 0) f.add(new Fact("cycles", "Coaching cycles recorded", String.valueOf(s.coachingCycles)));
        if (s.boardCurrent > 0) f.add(new Fact("board-current", "Board scenario open", "1 (structure only)"));
        if (s.boardScenarios > 0) f.add(new Fact("board-saved", "Board scenarios saved", String.valueOf(s.boardScenarios)));
        if (s.boardStages > 0) f.add(new Fact("board-stages", "Board workflow stages written", String.valueOf(s.boardStages)));
        if (s.boardPhases > 0) f.add(new Fact("board-structure", "Board structure", s.boardPhases + " phase"
                + (s.boardPhases == 1 ? "" : "s") + ", " + s.boardObjects + " objects, " + s.boardArrows
                + " arrows, " + s.boardZones + " zones"));
        if (s.matchEvents > 0) f.add(new Fact("match", "Match events logged", s.matchEvents + " (content not shared)"));
        if (s.matchReviews > 0) f.add(new Fact("reviews", "Match reviews saved", String.valueOf(s.matchReviews)));
        if (s.analysisNotes > 0) f.add(new Fact("observations", "Match observations written", s.analysisNotes + " (text not shared)"));
        if (s.savedPlans > 0) f.add(new Fact("plans", "Session plans saved", s.savedPlans + " (planned, not delivered)"));
        if (s.modelLines > 0) f.add(new Fact("model", "Game Model lines written", String.valueOf(s.modelLines)));
        f.sort(new Comparator<Fact>() {
            @Override
            public int compare(Fact a, Fact b) {
                return Integer.compare(rank(s.environment, a.key), rank(s.environment, b.key));
            }
        });
    }

    private static int rank(String environment, String key) {
        String[] order;
        // Authored curriculum count is secondary context. The coach's own stored results always lead.
        if (ENV_FEEDBACK.equals(environment)) {
            // Lane E: the debrief leads with what was practised and mastered, then the checks behind it.
            order = new String[]{"practice", "proficient", "mastered", "recall", "quizzed", "revisit",
                    "cycles", "match", "reviews", "observations", "plans", "model", "board-current",
                    "board-stages", "board-structure", "board-saved", "curriculum", "empty"};
        } else if (ENV_ANALYSE.equals(environment)) {
            order = new String[]{"match", "reviews", "observations", "quizzed", "revisit", "practice", "proficient",
                    "mastered", "recall", "cycles", "board-current", "board-stages", "board-structure", "board-saved",
                    "plans", "model", "curriculum", "empty"};
        } else if (ENV_BOARD.equals(environment)) {
            order = new String[]{"board-current", "board-stages", "board-structure", "board-saved", "match", "reviews",
                    "quizzed", "revisit", "practice", "proficient", "recall", "cycles", "mastered", "plans", "model",
                    "observations", "curriculum", "empty"};
        } else if (ENV_CREATE.equals(environment)) {
            order = new String[]{"plans", "model", "board-current", "board-stages", "board-structure", "board-saved",
                    "match", "reviews", "quizzed", "revisit", "practice", "proficient", "recall", "cycles", "mastered",
                    "observations", "curriculum", "empty"};
        } else if (ENV_PROFILE.equals(environment) || ENV_HOME.equals(environment)) {
            order = new String[]{"proficient", "mastered", "practice", "recall", "cycles", "quizzed", "revisit",
                    "plans", "model", "match", "reviews", "observations", "board-current", "board-stages",
                    "board-structure", "board-saved", "curriculum", "empty"};
        } else {
            order = new String[]{"quizzed", "revisit", "practice", "proficient", "mastered", "recall", "cycles",
                    "board-current", "board-stages", "board-structure", "board-saved", "match", "reviews",
                    "observations", "plans", "model", "curriculum", "empty"};
        }
        for (int i = 0; i < order.length; i++) if (order[i].equals(key)) return i;
        return order.length;
    }

    private static void buildReading(Snapshot s) {
        if (!s.hasEvidence()) {
            s.reading = "No stored evidence yet in this environment. Opening a lesson, screen or board records nothing on its own.";
        } else if (ENV_ANALYSE.equals(s.environment)) {
            s.reading = s.matchEvents + " match event" + (s.matchEvents == 1 ? "" : "s") + " logged and "
                    + s.matchReviews + " saved review" + (s.matchReviews == 1 ? "" : "s")
                    + ". These are counts from your log, not a reading of the match.";
        } else if (ENV_BOARD.equals(s.environment)) {
            s.reading = s.boardCurrent + " board scenario open, " + s.boardPhases + " phase(s) and " + s.boardStages
                    + " written stage(s). The pitch shows your work; the app does not grade the solution.";
        } else if (ENV_CREATE.equals(s.environment)) {
            int scenarios = s.boardCurrent + s.boardScenarios;
            s.reading = scenarios + " board scenario" + (scenarios == 1 ? "" : "s") + ", " + s.boardStages
                    + " written stage" + (s.boardStages == 1 ? "" : "s") + ", " + s.savedPlans
                    + " saved session plan" + (s.savedPlans == 1 ? "" : "s") + " and " + s.modelLines
                    + " written Game Model line" + (s.modelLines == 1 ? "" : "s") + ". The app does not grade this work.";
        } else if (ENV_PROFILE.equals(s.environment) || ENV_HOME.equals(s.environment)
                || ENV_FEEDBACK.equals(s.environment)) {
            s.reading = s.proficient + " lesson" + (s.proficient == 1 ? "" : "s")
                    + " at Proficient or above from stored mastery, " + s.practiced
                    + " with assessed practice, " + s.recallChecks + " recall check"
                    + (s.recallChecks == 1 ? "" : "s") + "; opening a lesson adds nothing.";
        } else {
            s.reading = s.quizzed + " finished quiz" + (s.quizzed == 1 ? "" : "zes") + ", " + s.practiced
                    + " with assessed practice, " + s.proficient
                    + " at Proficient or above. Finished quizzes show completion, not competency.";
        }
        if (ENV_LEARN.equals(s.environment)) {
            s.limit = "A finished quiz shows completion, not competency; the app does not infer mastery from opening a lesson.";
        } else if (ENV_ANALYSE.equals(s.environment)) {
            s.limit = "The log cannot show cause, opponent shape or events that were not logged; treat patterns as questions.";
        } else if (ENV_BOARD.equals(s.environment)) {
            s.limit = "Board structure records what you placed, not whether the solution works against a real opponent.";
        } else if (ENV_CREATE.equals(s.environment)) {
            s.limit = "Saved plans and written stages are work in progress; the app does not assess their quality or transfer.";
        } else {
            s.limit = "The app does not infer progress, strengths or weaknesses; it reports only stored results.";
        }
    }

    private static void buildQuestions(Snapshot s) {
        if (!s.hasEvidence()) {
            s.questions.add("What one piece of stored evidence should I record before asking for feedback?");
            return;
        }
        if (ENV_ANALYSE.equals(s.environment)) {
            s.questions.add("What should I watch back to check my reading of these logged events?");
            s.questions.add("Which rival explanation fits the same events?");
        } else if (ENV_BOARD.equals(s.environment)) {
            s.questions.add("What would make this shape fail against a numerical overload?");
            s.questions.add("Which phase should I change first, and why?");
        } else if (ENV_CREATE.equals(s.environment)) {
            s.questions.add("What would expose the weakest part of this saved scenario?");
            s.questions.add("How would I know this session transferred to a match?");
        } else if (ENV_PROFILE.equals(s.environment) || ENV_HOME.equals(s.environment)) {
            s.questions.add("Which stored result should I gather next before judging progress?");
            s.questions.add("What would count as evidence of transfer, not just completion?");
        } else if (ENV_FEEDBACK.equals(s.environment)) {
            s.questions.add("Which rubric axis improved since the last assessment, and what proves it?");
            s.questions.add("What would count as evidence of transfer, not just completion?");
        } else {
            s.questions.add("Which finished quiz should I revisit first, and what would test it?");
            s.questions.add("What question would show I can apply this away from the lesson?");
        }
    }

    /** One recommendation per environment, each with an evidence-backed reason and a cross-environment link. */
    private static void buildRecommendations(Snapshot s) {
        Recommendation r = new Recommendation();
        if (ENV_LEARN.equals(s.environment)) {
            if (!s.lowQuizTitles.isEmpty()) {
                String title = s.lowQuizTitles.get(0);
                r.title = "Revisit " + title;
                r.why = "Your stored quiz for " + title + " is " + s.lowQuizScores.get(0)
                        + ". That is a finished quiz result, not a weakness finding.";
            } else if (s.quizzed > 0) {
                r.title = "Consolidate a finished quiz";
                r.why = "You have finished quizzes in " + s.quizzed + " of " + s.lessons
                        + " lessons; opening a lesson records no mastery.";
            } else {
                r.title = "Finish one lesson quiz";
                r.why = "Finished quizzes are " + NOT_RECORDED + ", so there is no stored result to explain yet.";
            }
            r.headline = !s.lowQuizTitles.isEmpty() ? "Revisit " + s.lowQuizTitles.get(0)
                    : (s.quizzed > 0 ? "Consolidate a quiz" : "Next learning step");
            r.nextEnvironment = "ANALYSE";
            r.objective = "Recall the decision without reopening the lesson.";
            r.experience = "One retrieval question from that lesson's existing quiz.";
            r.connection = "Connected to Analyse: check the same idea against a logged match situation.";
        } else if (ENV_ANALYSE.equals(s.environment)) {
            if (s.matchEvents > 0) {
                r.title = "Watch back the moment behind your log";
                r.why = "You logged " + s.matchEvents + " match events; counts describe the log, not cause or opponent shape.";
            } else {
                r.title = "Log one match situation";
                r.why = "Match events are " + NOT_RECORDED + ", so no pattern can be claimed.";
            }
            r.headline = s.matchEvents > 0 ? "Watch back your log" : "Log a match";
            r.nextEnvironment = "CREATE";
            r.objective = "Test one rival explanation against the same events.";
            r.experience = "Read the event timeline, then write what would disprove your reading.";
            r.connection = "Connected to Create: turn the question into a training objective.";
        } else if (ENV_BOARD.equals(s.environment)) {
            int scenarios = s.boardCurrent + s.boardScenarios;
            if (scenarios > 0) {
                r.title = "Stress-test the saved scenario";
                r.why = "You have " + scenarios + " board scenario" + (scenarios == 1 ? "" : "s") + " and "
                        + s.boardStages + " written workflow stage" + (s.boardStages == 1 ? "" : "s")
                        + "; the app does not grade the solution.";
            } else {
                r.title = "Build a first scenario";
                r.why = "Board scenarios are " + NOT_RECORDED + ", so no tactical state can be claimed.";
            }
            r.headline = scenarios > 0 ? "Stress-test the shape" : "Build a scenario";
            r.nextEnvironment = "CREATE";
            r.objective = "Find where the solution breaks.";
            r.experience = "Play the phases, then write the vulnerable moment.";
            r.connection = "Connected to Create: carry the objective into a session plan.";
        } else if (ENV_CREATE.equals(s.environment)) {
            if (s.savedPlans > 0 || s.modelLines > 0) {
                r.title = "Link the plan to a match problem";
                r.why = "You have " + s.savedPlans + " saved session plan" + (s.savedPlans == 1 ? "" : "s")
                        + " and " + s.modelLines + " written Game Model line" + (s.modelLines == 1 ? "" : "s")
                        + "; a plan is not a delivered session.";
            } else {
                r.title = "Create a plan from stored evidence";
                r.why = "Session plans and Game Model lines are " + NOT_RECORDED + ".";
            }
            r.headline = (s.savedPlans > 0 || s.modelLines > 0) ? "Link plan to problem" : "Create from evidence";
            r.nextEnvironment = "ANALYSE";
            r.objective = "Make the training objective traceable to a stored problem.";
            r.experience = "Add the problem and intended principle to the next plan.";
            r.connection = "Connected to Analyse: check it after the next match.";
        } else {
            if (s.proficient > 0) {
                r.title = "Turn stored mastery into transfer";
                r.why = "You have " + s.proficient + " lesson" + (s.proficient == 1 ? "" : "s")
                        + " at Proficient or above from stored mastery; opening a lesson adds nothing.";
            } else if (s.quizzed > 0) {
                r.title = "Convert finished quizzes into evidence";
                r.why = s.quizzed + " finished quiz" + (s.quizzed == 1 ? "" : "zes")
                        + " are stored; completion is not competency.";
            } else {
                r.title = "Record one piece of evidence";
                r.why = "Quiz, assessed practice and cycle evidence are " + NOT_RECORDED + " yet.";
            }
            r.headline = s.proficient > 0 ? "Turn mastery into transfer"
                    : (s.quizzed > 0 ? "Convert quizzes" : "Record evidence");
            r.nextEnvironment = "LEARN";
            r.objective = "Show the idea away from the lesson.";
            r.experience = "Apply it in a stored scenario decision.";
            r.connection = "Connected to Learn and Analyse: carry the question across environments.";
        }
        s.recommendations.add(r);
    }

    private static String buildContext(Snapshot s) {
        StringBuilder out = new StringBuilder("Recorded facts from this " + empty(s.environment, "workspace")
                + " environment. Anything marked " + NOT_RECORDED + " is unknown. Do not estimate it.\n");
        Recommendation r = s.recommendations.get(0);
        out.append("Next challenge: ").append(r.title).append("\n");
        out.append("Why: ").append(r.why).append("\n");
        out.append("Development objective: ").append(r.objective).append("\n");
        out.append("Recommended experience: ").append(r.experience).append("\n");
        out.append("Connected to: ").append(r.connection).append("\n");
        int used = out.length(), skipped = 0, added = 0;
        for (int i = 0; i < s.facts.size(); i++) {
            Fact f = s.facts.get(i);
            if (added >= MAX_CONTEXT_FACTS) { skipped++; continue; }
            String line = "- " + f.label + ": " + f.value + "\n";
            if (used + line.length() + s.limit.length() + 60 > MAX_CONTEXT_CHARS) { skipped++; continue; }
            out.append(line);
            used += line.length();
            added++;
        }
        out.append("Limit: ").append(s.limit).append("\n");
        if (skipped > 0) out.append("Further stored counts omitted to keep this bounded.\n");
        String ctx = out.toString();
        if (ctx.length() > MAX_CONTEXT_CHARS) ctx = ctx.substring(0, MAX_CONTEXT_CHARS - 1) + "\u2026";
        return ctx;
    }

    private static String empty(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private static JSONArray parseArray(String value) {
        try {
            return new JSONArray(value == null || value.trim().isEmpty() ? "[]" : value);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static JSONObject parseObject(String value) {
        try {
            return new JSONObject(value == null || value.trim().isEmpty() ? "{}" : value);
        } catch (Exception e) {
            return new JSONObject();
        }
    }
}
