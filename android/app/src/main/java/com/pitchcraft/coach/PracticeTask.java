package com.pitchcraft.coach;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One concrete practice task (Lane 6 deepening 2, 2026-12-03).
 *
 * <p>The product principle: the app must DO the learning. Every feedback moment and
 * debrief ends with a task the user must do next — a decision to defend, a drill to
 * run, a scenario to solve — recorded so the next session can pick it up
 * ({@link PracticeTaskStore}). A task is specific and checkable, never generic
 * "review this": the instruction names the lesson, the exercise or the scenario, and
 * the check names what counts as done. A task with no check is not a task.
 *
 * <p>Pure Java except the {@link JSONObject} storage shape; no Android classes.
 * Implemented, not compiled or run.
 */
final class PracticeTask {

    /** What the user must do. */
    enum Kind {
        /** Defend a decision (or an answer) with reasoning and a falsification. */
        DEFEND_DECISION,
        /** Run a drill: log, watch, or repeat a concrete piece of work. */
        RUN_DRILL,
        /** Solve a decision scenario, in the Decision Trainer. */
        SOLVE_SCENARIO,
        /** Watch a moment (video or scenario) and log what happened around it. */
        WATCH_AND_LOG,
        /** Teach the reading back as the 30-second instruction a teammate could act on. */
        TEACH_BACK,
        /** Find one concrete moment where the reading would fail. */
        FIND_COUNTER_EXAMPLE,
        /** Compare two readings (or two moments) and name the one cue that separates them. */
        COMPARE_TWO
    }

    final String id;
    final Kind kind;
    final String title;
    /** Specific: names the lesson, exercise or scenario. */
    final String instruction;
    /** Checkable: what counts as done. */
    final String check;
    /** Where it points: "quiz:&lt;lesson&gt;:&lt;question&gt;", "loop:&lt;exercise&gt;",
     * "session:&lt;id&gt;", "scenario:&lt;id&gt;". */
    final String sourceRef;
    /** What created it: "knowledge-check:...", "feedback-loop:...", "debrief:...", "scenario:...". */
    final String createdFrom;
    final long createdAtMs;
    final boolean done;

    PracticeTask(String id, Kind kind, String title, String instruction, String check,
                 String sourceRef, String createdFrom, long createdAtMs, boolean done) {
        this.id = id == null ? "" : id;
        this.kind = kind == null ? Kind.RUN_DRILL : kind;
        this.title = title == null ? "" : title;
        this.instruction = instruction == null ? "" : instruction;
        this.check = check == null ? "" : check;
        this.sourceRef = sourceRef == null ? "" : sourceRef;
        this.createdFrom = createdFrom == null ? "" : createdFrom;
        this.createdAtMs = Math.max(0L, createdAtMs);
        this.done = done;
    }

    PracticeTask markedDone() {
        return new PracticeTask(id, kind, title, instruction, check, sourceRef, createdFrom, createdAtMs, true);
    }

    /** One line for a list: the title and the check. */
    String line() {
        return title + " — done when: " + check;
    }

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("kind", kind.name());
        o.put("title", title);
        o.put("instruction", instruction);
        o.put("check", check);
        o.put("sourceRef", sourceRef);
        o.put("createdFrom", createdFrom);
        o.put("createdAtMs", createdAtMs);
        o.put("done", done);
        return o;
    }

    /** Never throws; null when there is no usable task in the JSON. */
    static PracticeTask fromJson(JSONObject o) {
        if (o == null) return null;
        try {
            String id = o.optString("id", "");
            String title = o.optString("title", "");
            String instruction = o.optString("instruction", "");
            String check = o.optString("check", "");
            if (id.isEmpty() || title.isEmpty() || instruction.isEmpty() || check.isEmpty()) return null;
            Kind kind;
            try {
                kind = Kind.valueOf(o.optString("kind", "RUN_DRILL"));
            } catch (IllegalArgumentException e) {
                kind = Kind.RUN_DRILL;
            }
            return new PracticeTask(id, kind, title, instruction, check,
                    o.optString("sourceRef", ""), o.optString("createdFrom", ""),
                    o.optLong("createdAtMs", 0L), o.optBoolean("done", false));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * The escalated job for an axis that has been weakest twice running (Lane 6 deepening 4):
     * the single-run job did not move the axis, so the learner does harder, more specific
     * work on it instead of repeating the same task. Each axis gets the job that presses
     * on it — observation goes to watch and log, interpretation to compare two readings,
     * falsification to find the counter-example, principle to teach it back. Null when the
     * axis is unknown: callers then fall back to the single-run task.
     */
    private static Kind escalatedKind(String axis) {
        if ("observation".equals(axis)) return Kind.WATCH_AND_LOG;
        if ("interpretation".equals(axis)) return Kind.COMPARE_TWO;
        if ("falsification".equals(axis)) return Kind.FIND_COUNTER_EXAMPLE;
        if ("principle".equals(axis)) return Kind.TEACH_BACK;
        return null;
    }

    private static String escalatedTitle(String axis, String where) {
        if ("observation".equals(axis)) return "Watch the moment and log it — " + where;
        if ("interpretation".equals(axis)) return "Compare the two readings — " + where;
        if ("falsification".equals(axis)) return "Find the counter-example — " + where;
        if ("principle".equals(axis)) return "Teach it back in 30 seconds — " + where;
        return null;
    }

    private static String escalatedJob(String axis) {
        if ("observation".equals(axis)) {
            return "watch the video of the match you logged, find the minute your reading "
                    + "rests on, and log the 3 events around it — before, at, after — each "
                    + "with minute, type and third";
        }
        if ("interpretation".equals(axis)) {
            return "take your reading and the strongest alternative reading of the same "
                    + "events and write what separates them — the one cue that differs, and "
                    + "what it would take to settle it";
        }
        if ("falsification".equals(axis)) {
            return "search the log for one moment where your reading would fail, write it "
                    + "down, and say why it does or does not overturn the reading — or change "
                    + "the reading if it does";
        }
        if ("principle".equals(axis)) {
            return "teach it back: write the 30-second instruction a teammate could act on "
                    + "— what to do, where, when — and if it cannot be said as an instruction, "
                    + "say what is missing";
        }
        return null;
    }

    private static String escalatedCheck(String axis) {
        if ("observation".equals(axis)) {
            return "3 logged events around the minute, each with minute, type and third.";
        }
        if ("interpretation".equals(axis)) {
            return "The comparison names the one cue that separates the two readings.";
        }
        if ("falsification".equals(axis)) {
            return "A counter-example is written down, with why it does or does not overturn the reading.";
        }
        if ("principle".equals(axis)) {
            return "The instruction names the action, the place and the moment, and fits in 30 seconds.";
        }
        return null;
    }

    /**
     * The task after one lesson knowledge check. A wrong answer is defended, not
     * re-read: the user writes why the right answer is right and what would show it
     * wrong, then re-takes the check. A right answer with a thin axis owes work on
     * that axis — falsification goes to a real scenario, the principle to a defence,
     * observation/interpretation to a written observation.
     */
    static PracticeTask fromKnowledgeCheck(KnowledgeCheckFeedback.Result r) {
        if (r == null) return null;
        long now = System.currentTimeMillis();
        String where = "lesson " + r.lessonId + ", question " + r.questionId;
        String from = "knowledge-check:" + r.lessonId + ":" + r.questionId;
        String ref = "quiz:" + r.lessonId + ":" + r.questionId;
        if (!r.correct) {
            String contradicted = r.verdict == FeedbackDataCheck.Verdict.CONTRADICTS
                    ? " The log disagrees with your answer — say which count it cites before you re-take it."
                    : "";
            return new PracticeTask("pt:kc:" + r.lessonId + ":" + r.questionId + ":" + now,
                    Kind.DEFEND_DECISION,
                    "Defend the right answer — " + where,
                    "In " + where + ": write, in your own words, why the right answer is right and the one "
                            + "observable that would show it wrong." + contradicted + " Then re-take the check.",
                    "The re-take is right, and the reason names the principle and the 'wrong if…' line.",
                    ref, from, now, false);
        }
        if ("falsification".equals(r.weakestAxis)) {
            return new PracticeTask("pt:kc:" + r.lessonId + ":" + r.questionId + ":" + now,
                    Kind.SOLVE_SCENARIO,
                    "Name what would prove you wrong — " + where,
                    "In the Decision Trainer, take the next StatsBomb scenario in your queue and name, "
                            + "before you decide, the one observable that would show your reading wrong.",
                    "A Strong verdict on a scenario attempt with a complete cue reading.",
                    "scenario:statsbomb-next", from, now, false);
        }
        if ("principle".equals(r.weakestAxis)) {
            /* Same dead end as the loop fallback: this task used to say "defend it
               against the Coach K challenge", which cannot happen when the challenge
               is null (unavailable). Then the defence is in writing, with its own check. */
            boolean noChallenge = r.challenge == null;
            return new PracticeTask("pt:kc:" + r.lessonId + ":" + r.questionId + ":" + now,
                    Kind.DEFEND_DECISION,
                    "Name the principle — " + where,
                    noChallenge
                            ? "In " + where + ": name the principle the right answer comes from, in your own words, "
                            + "and write the one observable that would show it wrong — Coach K is unavailable, "
                            + "so the defence is in writing, not in a challenge."
                            : "In " + where + ": name the principle the right answer comes from, in your own words, "
                            + "and defend it against the Coach K challenge on this answer.",
                    noChallenge
                            ? "The principle is named in the lesson's written response, with the 'wrong if…' line."
                            : "The principle is named in the lesson's written response and the challenge is answered.",
                    ref, from, now, false);
        }
        return new PracticeTask("pt:kc:" + r.lessonId + ":" + r.questionId + ":" + now,
                Kind.RUN_DRILL,
                "Write the observation — " + where,
                "In " + where + ": write the concrete fact the answer rests on — the minute, the count "
                        + "or the event — in your own words, not the option text.",
                "The written observation names the concrete fact the answer rests on.",
                ref, from, now, false);
    }

    /**
     * The task after one lesson knowledge check, steered at the tracked weakest axis
     * (Lane 6 deepening 4). A wrong answer is always defended first — the tracked
     * weakness never overrides that. A right answer whose axis has been weakest twice
     * running earns the escalated job for that axis instead of the single-run task.
     * A null summary, or no streak, behaves exactly like {@link #fromKnowledgeCheck(Result)}.
     */
    static PracticeTask fromKnowledgeCheck(KnowledgeCheckFeedback.Result r,
                                           WeakestAxisTracker.Summary summary) {
        if (r == null) return null;
        String steersAt = summary == null ? "" : summary.steersAt();
        if (!steersAt.isEmpty() && r.correct) {
            Kind kind = escalatedKind(steersAt);
            String title = escalatedTitle(steersAt, "lesson " + r.lessonId + ", question " + r.questionId);
            String job = escalatedJob(steersAt);
            String check = escalatedCheck(steersAt);
            if (kind != null && title != null && job != null && check != null) {
                long now = System.currentTimeMillis();
                return new PracticeTask("pt:kc:" + r.lessonId + ":" + r.questionId + ":" + now,
                        kind, title,
                        "In lesson " + r.lessonId + ", question " + r.questionId + ": " + job
                                + ". This axis has been the weakest more than once running, "
                                + "so the job is harder this time.",
                        check,
                        "quiz:" + r.lessonId + ":" + r.questionId,
                        "knowledge-check:" + r.lessonId + ":" + r.questionId, now, false);
            }
        }
        return fromKnowledgeCheck(r);
    }

    /**
     * The task after one feedback-loop run (Decision Trainer, Match Review, session
     * debrief, track level). A contradicted reading is defended against the data; a
     * thin falsification goes to a real scenario; a thin observation goes to the log;
     * anything else is defended in the open.
     */
    static PracticeTask fromLoopResult(FeedbackLoop.Result r) {
        if (r == null) return null;
        long now = System.currentTimeMillis();
        String from = "feedback-loop:" + r.exerciseId;
        String ref = "loop:" + r.exerciseId;
        int weakest = r.rubricVisual == null ? -1 : r.rubricVisual.weakestAxis();
        String axis = weakest >= 0 && weakest < FeedbackLoop.RubricVisual.AXES.length
                ? FeedbackLoop.RubricVisual.AXES[weakest] : "";
        boolean contradicted = "CONTRADICTS".equals(r.verdictName());
        if (contradicted) {
            return new PracticeTask("pt:loop:" + r.exerciseId + ":" + now,
                    Kind.DEFEND_DECISION,
                    "Defend your call against the data — " + r.exerciseId,
                    "Your reading on " + r.exerciseId + " was contradicted by the log. Name the count "
                            + "that contradicts it, say what you would change, and re-run the check.",
                    "The re-run check no longer contradicts the reading, and the change is written down.",
                    ref, from, now, false);
        }
        if ("falsification".equals(axis)) {
            return new PracticeTask("pt:loop:" + r.exerciseId + ":" + now,
                    Kind.SOLVE_SCENARIO,
                    "Name what would prove you wrong — " + r.exerciseId,
                    "In the Decision Trainer, take the next StatsBomb scenario in your queue and name, "
                            + "before you decide, the one observable that would show your reading wrong.",
                    "A Strong verdict on a scenario attempt with a complete cue reading.",
                    "scenario:statsbomb-next", from, now, false);
        }
        if ("observation".equals(axis)) {
            return new PracticeTask("pt:loop:" + r.exerciseId + ":" + now,
                    Kind.RUN_DRILL,
                    "Log the evidence — " + r.exerciseId,
                    "Log the next match (or the same one again) with minute, type and third for every "
                            + "event you claim — at least 5 events behind the reading on " + r.exerciseId + ".",
                    "5 logged events with minute, type and third behind the reading.",
                    ref, from, now, false);
        }
        /* Unavailable Coach K: the fallback below used to say "take the Coach K challenge
           on it" — impossible when the challenge never arrives, which is the common case
           without a TUTOR_TOKEN, so the task was a dead end exactly when the learner most
           needed a next step. The defence then happens in writing, and its check needs
           no challenge. (The contradicted / falsification / observation branches above
           never mention the challenge, so unavailability does not change them.) */
        if (r.challengeUnavailableReason != null) {
            return new PracticeTask("pt:loop:" + r.exerciseId + ":" + now,
                    Kind.DEFEND_DECISION,
                    "Defend your reasoning, in writing — " + r.exerciseId,
                    "Coach K is unavailable, so defend it in writing instead. On " + r.exerciseId
                            + ": write the reasoning behind your call, the strongest alternative "
                            + "reading of the same events, and the one observable that would change "
                            + "your mind.",
                    "The reasoning, the alternative reading and the 'wrong if…' line are written down.",
                    ref, from, now, false);
        }
        return new PracticeTask("pt:loop:" + r.exerciseId + ":" + now,
                Kind.DEFEND_DECISION,
                "Defend your reasoning — " + r.exerciseId,
                "On " + r.exerciseId + ": write the reasoning behind your call and the strongest "
                        + "alternative reading of the same events, then take the Coach K challenge on it.",
                "The reasoning and the alternative are written, and the challenge is answered.",
                ref, from, now, false);
    }

    /**
     * The task after one feedback-loop run, steered at the tracked weakest axis
     * (Lane 6 deepening 4). A contradicted reading is always defended against the data
     * first — the tracked weakness never overrides that. Any other run whose axis has
     * been weakest twice running earns the escalated job for that axis instead of the
     * single-run task. A null summary, or no streak, behaves exactly like
     * {@link #fromLoopResult(FeedbackLoop.Result)}.
     */
    static PracticeTask fromLoopResult(FeedbackLoop.Result r, WeakestAxisTracker.Summary summary) {
        if (r == null) return null;
        String steersAt = summary == null ? "" : summary.steersAt();
        if (!steersAt.isEmpty() && !"CONTRADICTS".equals(r.verdictName())) {
            Kind kind = escalatedKind(steersAt);
            String title = escalatedTitle(steersAt, r.exerciseId);
            String job = escalatedJob(steersAt);
            String check = escalatedCheck(steersAt);
            if (kind != null && title != null && job != null && check != null) {
                long now = System.currentTimeMillis();
                return new PracticeTask("pt:loop:" + r.exerciseId + ":" + now,
                        kind, title,
                        "On " + r.exerciseId + ": " + job + ". This axis has been the weakest "
                                + "more than once running, so the job is harder this time.",
                        check,
                        "loop:" + r.exerciseId, "feedback-loop:" + r.exerciseId, now, false);
            }
        }
        return fromLoopResult(r);
    }

    /**
     * The task after a session debrief: the weakest domain, turned into one concrete
     * job for the next session. The check is the Decision Trainer bar — a Strong
     * verdict with a complete cue reading — so "done" is decided by the trainer, not
     * by a feeling.
     */
    static PracticeTask fromDebrief(String weakestDomain, String exerciseType, String sessionId) {
        if (weakestDomain == null || weakestDomain.isEmpty()) return null;
        long now = System.currentTimeMillis();
        String domain = weakestDomain;
        String type = exerciseType == null || exerciseType.isEmpty() ? "decision" : exerciseType;
        String job;
        Kind kind;
        if ("falsification".equals(domain)) {
            kind = Kind.SOLVE_SCENARIO;
            job = "take the next StatsBomb scenario in the Decision Trainer and name, before you decide, "
                    + "the one observable that would show your reading wrong";
        } else if ("observation".equals(domain)) {
            kind = Kind.RUN_DRILL;
            job = "log the next match with minute, type and third for every event you claim "
                    + "(at least 5 events), then re-run the data check on your reading";
        } else if ("interpretation".equals(domain)) {
            kind = Kind.DEFEND_DECISION;
            job = "take the next " + type + " exercise and write the strongest alternative reading "
                    + "of the same events before you settle on yours";
        } else {
            kind = Kind.DEFEND_DECISION;
            job = "take the next " + type + " exercise and name the principle it comes from, "
                    + "in your own words, before you answer";
        }
        return new PracticeTask("pt:debrief:" + sessionId + ":" + now,
                kind,
                "Next session: " + domain + " — " + type,
                "Next session, " + job + ". This is the weakest domain of session " + sessionId + ".",
                "A Strong verdict on a Decision Trainer attempt with a complete cue reading.",
                "session:" + sessionId, "debrief:" + sessionId, now, false);
    }

    /**
     * The task after a session debrief, with the repeat signal (Lane 6 deepening 4).
     * {@code streak} is 2 when the same domain was weakest last session too (the debrief
     * only knows "weakest again", not a counted streak — see
     * {@link SessionDebrief}); 1 otherwise. A repeated weakest domain earns the
     * escalated job for that domain — with its own check, not the Decision Trainer bar
     * — instead of the single-session job. Any other streak behaves exactly like
     * {@link #fromDebrief(String, String, String)}.
     */
    static PracticeTask fromDebrief(String weakestDomain, String exerciseType, String sessionId,
                                    int streak) {
        if (weakestDomain == null || weakestDomain.isEmpty()) return null;
        if (streak >= WeakestAxisTracker.STEER_STREAK) {
            Kind kind = escalatedKind(weakestDomain);
            String job = escalatedJob(weakestDomain);
            String check = escalatedCheck(weakestDomain);
            if (kind != null && job != null && check != null) {
                long now = System.currentTimeMillis();
                String type = exerciseType == null || exerciseType.isEmpty() ? "decision" : exerciseType;
                return new PracticeTask("pt:debrief:" + sessionId + ":" + now,
                        kind,
                        "Next session: " + weakestDomain + " — " + type,
                        "Next session, " + job + ". This is the weakest domain of session "
                                + sessionId + " — weakest again, so the job is harder this time.",
                        check,
                        "session:" + sessionId, "debrief:" + sessionId, now, false);
            }
        }
        return fromDebrief(weakestDomain, exerciseType, sessionId);
    }

    /**
     * The task for one track (Lane 6 deepening 5): the track's weakest axis, turned into
     * one concrete job. A track with no scored runs yet earns a first-run task — take the
     * next quiz and write the reason — never a pointer at a challenge or a surface that
     * does not exist. A repeated weakest axis ({@code streak} at least 2) earns the
     * escalated job for that axis, with its own check; anything else earns the
     * single-run job for the axis. Null when the track id is blank or the axis is
     * unknown and not blank. Self-contained throughout: no instruction names Coach K.
     */
    static PracticeTask fromTrack(String trackId, String weakestAxis, int streak) {
        if (trackId == null || trackId.trim().isEmpty()) return null;
        String track = trackId.trim();
        long now = System.currentTimeMillis();
        if (weakestAxis == null || weakestAxis.trim().isEmpty()) {
            return new PracticeTask("pt:track:" + track + ":" + now,
                    Kind.RUN_DRILL,
                    "First scored run — track " + track,
                    "In track " + track + ": take the next lesson quiz and write, in your own "
                            + "words, the reason the right answer is right and the one observable "
                            + "that would show it wrong.",
                    "A scored run exists for the track and the reason names the principle and the 'wrong if…' line.",
                    "track:" + track, "track:" + track, now, false);
        }
        String axis = weakestAxis.trim();
        if (streak >= WeakestAxisTracker.STEER_STREAK) {
            Kind kind = escalatedKind(axis);
            String title = escalatedTitle(axis, "track " + track);
            String job = escalatedJob(axis);
            String check = escalatedCheck(axis);
            if (kind != null && title != null && job != null && check != null) {
                return new PracticeTask("pt:track:" + track + ":" + now,
                        kind, title,
                        "In track " + track + ": " + job + ". This axis has been the weakest "
                                + "more than once running, so the job is harder this time.",
                        check,
                        "track:" + track, "track:" + track, now, false);
            }
            return null;
        }
        Kind kind;
        String job;
        String check;
        if ("falsification".equals(axis)) {
            kind = Kind.SOLVE_SCENARIO;
            job = "take the next StatsBomb scenario in the Decision Trainer and name, before you decide, "
                    + "the one observable that would show your reading wrong";
            check = "A Strong verdict on a scenario attempt with a complete cue reading.";
        } else if ("observation".equals(axis)) {
            kind = Kind.RUN_DRILL;
            job = "log the next match with minute, type and third for every event you claim "
                    + "(at least 5 events), then re-run the data check on your reading";
            check = "5 logged events with minute, type and third behind the reading.";
        } else if ("interpretation".equals(axis)) {
            kind = Kind.DEFEND_DECISION;
            job = "take the next decision exercise in this track and write the strongest alternative "
                    + "reading of the same events before you settle on yours";
            check = "The alternative reading is written down, with the cue that separates it.";
        } else if ("principle".equals(axis)) {
            kind = Kind.DEFEND_DECISION;
            job = "take the next exercise in this track and name the principle it comes from, "
                    + "in your own words, before you answer";
            check = "The principle is named in the written response, with the 'wrong if…' line.";
        } else {
            return null;
        }
        return new PracticeTask("pt:track:" + track + ":" + now,
                kind,
                "Track task: " + axis + " — track " + track,
                "In track " + track + ": " + job + ". This is the weakest axis in the track.",
                check,
                "track:" + track, "track:" + track, now, false);
    }

    /**
     * The task after a session debrief with exercises but no rubric scores at all
     * (Lane 6 deepening 5): there is nothing to average, so the debrief cannot name a
     * weakest domain — but it still ends with a task, not a dead end. The learner writes
     * down the one decision they made in the session, its reason, and the observable
     * that would show it wrong. Self-contained: the check needs no challenge and no
     * score. Null when the session id is blank.
     */
    static PracticeTask fromUnscoredDebrief(String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) return null;
        long now = System.currentTimeMillis();
        return new PracticeTask("pt:debrief:" + sessionId.trim() + ":unscored:" + now,
                Kind.DEFEND_DECISION,
                "Write the session down — " + sessionId.trim(),
                "This session has no rubric scores, so there is nothing to average. Write down "
                        + "the one decision you made in session " + sessionId.trim() + ", the reason "
                        + "behind it, and the one observable that would show it wrong.",
                "The decision, its reason and the 'wrong if…' line are written down.",
                "session:" + sessionId.trim(), "debrief:" + sessionId.trim(), now, false);
    }

    /** The task for one real scenario: solve it in the Decision Trainer, then prove it. */
    static PracticeTask fromScenario(String scenarioId, String scenarioTitle, String scenarioCheck) {
        if (scenarioId == null || scenarioId.isEmpty()) return null;
        long now = System.currentTimeMillis();
        String check = scenarioCheck == null || scenarioCheck.isEmpty()
                ? "A Strong verdict on the scenario attempt with a complete cue reading."
                : scenarioCheck;
        return new PracticeTask("pt:scenario:" + scenarioId + ":" + now,
                Kind.SOLVE_SCENARIO,
                "Solve: " + (scenarioTitle == null ? scenarioId : scenarioTitle),
                "In the Decision Trainer, take scenario " + scenarioId + " and decide — with your "
                        + "reasoning written before you see the feedback.",
                check,
                "scenario:" + scenarioId, "scenario:" + scenarioId, now, false);
    }
}
