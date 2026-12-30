package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;


/**
 * Lane E (UI/UX transformation, 3 Dec 2026): Coach K IS the editor — the daily note for Heute.
 *
 * Creative direction (owner, 3 Dec 2026 — BUILD IT): Trequo is a daily football magazine you train
 * from. The references ARE magazines, and Heute should "feel like an issue prepared specifically for
 * today's learner". The issue's cover story is always the next learning step — and the editor writes
 * the daily note.
 *
 * Guardrail, hard: the editor must never invent a match or a number. Every note grounds in one of
 * two things only:
 * 1. Stored evidence — the coach's own latest decision attempt, latest assessed practice, due
 *    reviews, a low quiz. All real, all already on the device.
 * 2. The editor's view — a clearly labelled view about a REAL match the app studies (France–Croatia,
 *    the 2018 World Cup final). The view names the match and nothing else: no score, no statistic,
 *    no StatsBomb number. Any number the note needs comes from stored evidence or it does not appear.
 *
 * The note is deterministic: it needs no model, no endpoint and no token, so it works with Coach K
 * unconfigured and says so. When Coach K IS configured, the note carries an "Ask the editor"
 * affordance that opens CoachKScreen with the note's moment as context.
 *
 * Pure logic, no Android, no network, no model call.
 */
final class EditorsNote {
    /** The one real-match anchor the editor may refer to. A real match, named, never numbered. */
    static final String ANCHOR_MATCH = "France–Croatia, the 2018 World Cup final";
    static final String EDITORS_VIEW_LABEL = "Editor's view";

    static final class Note {
        String headline = "";
        String standfirst = "";
        /** The stored fact the note is grounded in, in plain words. Empty when there is no evidence. */
        String grounding = "";
        /** The editor's view about the anchor match, labelled as a view. Empty when there is no evidence. */
        String view = "";
        String question = "";
        boolean hasEvidence;
        /** The session this note belongs to — the editor writes today's session's note, not a free note. */
        String sessionLabel = "";
        /** Scenario id behind the note, or "" when the note is not about a decision. */
        String scenarioId = "";
        /** The Coach K context for "Ask the editor", or free context when there is no moment. */
        CoachKContext context = CoachKContext.free();
    }

    private EditorsNote() {
    }

    /**
     * Derives the note from already-read records. {@code latestPractice} is the newest
     * AssessmentHistory entry (or null); {@code lowQuizTitle} is the first lesson title whose
     * finished quiz is under 60% (or ""). Nothing is read from anywhere else.
     */
    static Note derive(DecisionEngine engine, JSONArray scenarios,
                       AssessmentHistory.Entry latestPractice, int dueCount, String lowQuizTitle, long now) {
        Note note = new Note();
        note.sessionLabel = DecisionTrainerScreen.sessionLabel(now);
        JSONObject lastAttempt = null;
        String scenarioTitle = "";
        String scenarioId = "";
        if (engine != null && scenarios != null) {
            long lastAt = -1;
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject s = scenarios.optJSONObject(i);
                if (s == null) continue;
                JSONObject attempt = engine.last(s.optString("id"));
                if (attempt != null && attempt.optLong("at", 0) > lastAt) {
                    lastAt = attempt.optLong("at", 0);
                    lastAttempt = attempt;
                    scenarioTitle = s.optString("title");
                    scenarioId = s.optString("id");
                }
            }
        }
        if (lastAttempt != null) {
            note.hasEvidence = true;
            note.scenarioId = scenarioId;
            note.context = CoachKContext.forDecision(engine, scenarioId);
            String verdict = DecisionEngine.verdictLabel(lastAttempt.optString("verdict"));
            String reading = lastAttempt.optString("cueReading");
            note.grounding = "Your call on “" + scenarioTitle + "” was a " + verdict.toLowerCase(java.util.Locale.ROOT)
                    + " fit, with a " + reading + " cue reading.";
            if ("strong".equals(lastAttempt.optString("verdict"))) {
                note.headline = "You read it right.";
                note.standfirst = note.grounding + " The question now is whether you can read it again, away from the page.";
            } else if ("defensible".equals(lastAttempt.optString("verdict"))) {
                note.headline = "A defensible call — with a cost.";
                note.standfirst = note.grounding + " It holds up. The cost is what the editor wants you to see.";
            } else {
                note.headline = "Risky here. That is the lesson.";
                note.standfirst = note.grounding + " The situation punished the call — which is exactly why it is worth a second look.";
            }
            note.view = EDITORS_VIEW_LABEL + ": the same kind of trigger decided " + ANCHOR_MATCH
                    + ". Watch the study match and ask what your striker would have done.";
            note.question = "What would change your decision here?";
            return note;
        }
        if (latestPractice != null) {
            note.hasEvidence = true;
            String module = latestPractice.module.isEmpty() ? latestPractice.lessonId : latestPractice.module;
            note.grounding = "Your latest assessed practice, " + module + ", "
                    + (latestPractice.passed ? "passed" : "still needs refining") + " (AI estimate).";
            note.headline = latestPractice.passed ? "Passed. Now prove it transfers." : "Keep refining — the gap is specific.";
            note.standfirst = note.grounding + " The rubric below says which axis to work on.";
            note.view = EDITORS_VIEW_LABEL + ": assessed practice is the closest thing to the real job. "
                    + ANCHOR_MATCH + " was decided by coaches who had rehearsed the moment, not by the moment itself.";
            note.question = "Which rubric axis would you defend first, and with what evidence?";
            return note;
        }
        if (dueCount > 0) {
            note.hasEvidence = true;
            note.grounding = dueCount + " review" + (dueCount == 1 ? " is" : "s are") + " due.";
            note.headline = "Something is due.";
            note.standfirst = note.grounding + " The oldest one first — a revisit is where a decision becomes a habit.";
            note.view = EDITORS_VIEW_LABEL + ": " + ANCHOR_MATCH + " rewarded the team that had revisited its plan most recently.";
            note.question = "What would you do differently on the revisit?";
            return note;
        }
        if (lowQuizTitle != null && !lowQuizTitle.trim().isEmpty()) {
            note.hasEvidence = true;
            note.grounding = "Your finished quiz for “" + lowQuizTitle.trim() + "” is under 60%.";
            note.headline = "One lesson is asking to be revisited.";
            note.standfirst = note.grounding + " A finished quiz shows completion, not competency — the revisit is where the learning happens.";
            note.view = EDITORS_VIEW_LABEL + ": the coaches in " + ANCHOR_MATCH + " did not win on talent alone; they won on the ideas they had revisited.";
            note.question = "What would test whether you can apply this away from the lesson?";
            return note;
        }
        note.headline = "The editor has nothing to write yet.";
        note.standfirst = "No decision attempt, no assessed practice and no due review is stored. "
                + "Decide one real scenario — a pressing trigger is the fastest way to create evidence — and the note writes itself.";
        note.question = "Which scenario will you decide first?";
        return note;
    }

    /** True when the note's view line names the anchor match and carries no figure. Used by tests. */
    static boolean viewIsLabelledAndNumberFree(Note note) {
        if (note == null || note.view.isEmpty()) return false;
        if (!note.view.startsWith(EDITORS_VIEW_LABEL)) return false;
        if (!note.view.contains(ANCHOR_MATCH)) return false;
        // The anchor's own year ("2018") is a name, not a stat; every other digit still fails the check.
        String rest = note.view.replace(ANCHOR_MATCH, "");
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c >= '0' && c <= '9') return false;
        }
        return true;
    }
}
