package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Skill-gated mastery (Dec 2026, engine-optimization lane).
 *
 * What it fixes (proven by simulation; see the record at
 * ~/workspace/trequo-merge-pipeline/branch-engine-optimization.md):
 * progress was overwhelmingly completion-based — Level 1 for a 60% recall quiz
 * with no application, mastery never decreased, retrieval answers were scored
 * and then thrown away, decision quality was measured and then quarantined
 * from mastery, and Levels 2-3 rested on an AI estimate that does not exist
 * for the default user (no configured Coach K endpoint → no practice pass →
 * mastery silently caps at 1 → the first lesson is the next lesson forever).
 *
 * The gates below use only signals the app already stores, checked
 * deterministically and locally — no endpoint, no new keys:
 * - L1 Developing: quiz ratio >= 0.6 (unchanged — recognition is enough here).
 * - L2 Proficient: ratio >= 0.8 AND a correct recall check on the lesson
 *   (retrieval.log.v1) AND a saved written answer AND a passed practice
 *   artefact (an AI pass when one exists, else a deterministic completeness
 *   check on the stored submission).
 * - L3 Master: L2 AND (Coach K rubric + transfer >= 7 on the current text,
 *   as before, OR retention proven: a correct recall check recorded after
 *   the lesson's due date).
 * - Demotion: a failed recall check on a due lesson (ratio < 0.6) lowers
 *   mastery by 1, so mastery tracks current retrievability, not best-ever.
 *
 * Honest limits, stated in the code: the deterministic practice check is a
 * COMPLETENESS check (a non-trivial answer + a non-trivial artefact), not a
 * quality assessment — it unblocks progression without an endpoint, it does
 * not validate competence. Coach K remains the quality path when configured,
 * and every AI score stays labelled an estimate. The retention proof is a
 * real signal (a correct recall after the scheduled interval) but a narrow
 * one (one question, one lesson).
 */
final class SkillGate {
    static final double RATIO_L1 = 0.6;
    static final double RATIO_L2 = 0.8;
    static final int MIN_PRACTICE_ANSWER_CHARS = 40;
    static final int MIN_PRACTICE_ARTIFACT_CHARS = 60;

    private SkillGate() {
    }

    /**
     * Skill-gated mastery level for a finished quiz. aiPracticePass is
     * practice.<id> > 0 (an AI-assessed pass); aiRubricOk / aiTransferOk are
     * the existing LearnHub rubricQualifies / transferQualifies answers.
     * The level never exceeds what the signals support; callers keep
     * Math.max(old, level) for the stored value — demotion is separate (see below).
     */
    static int levelFor(KeyValueStore store, String lessonId, double ratio,
                        boolean aiPracticePass, boolean aiRubricOk, boolean aiTransferOk, long nowMs) {
        return levelFor(store, lessonId, ratio, aiPracticePass, aiRubricOk, aiTransferOk,
                Collections.<String>emptyList(), nowMs);
    }

    /**
     * Same evidence gates as {@link #levelFor(KeyValueStore, String, double, boolean, boolean, boolean, long)},
     * with the relevant scenario principles supplied by the curriculum/source map. When a lesson is
     * linked to a skill profile, L2/L3 also need the profile's two-axis evidence threshold and a fresh
     * first-attempt transfer pass. Lessons with no explicit skill mapping keep the existing gates.
     */
    static int levelFor(KeyValueStore store, String lessonId, double ratio,
                        boolean aiPracticePass, boolean aiRubricOk, boolean aiTransferOk,
                        List<String> skillIds, long nowMs) {
        if (store == null || lessonId == null || lessonId.isEmpty()) return 0;
        int level = ratio >= RATIO_L1 ? 1 : 0;
        if (ratio < RATIO_L2) return level;
        boolean recall = retrievalPassed(store, lessonId);
        boolean answer = !store.get("answer." + lessonId, "").trim().isEmpty();
        boolean practice = aiPracticePass || practiceStructurePassed(latestPracticeSubmission(store, lessonId));
        if (!recall || !answer || !practice) return level;
        level = 2;
        boolean aiMaster = aiRubricOk && aiTransferOk;
        boolean retained = retentionProven(store, lessonId, nowMs);
        if (aiMaster || retained) level = 3;
        if (level >= 2 && skillIds != null && !skillIds.isEmpty()
                && !SkillEvidenceStore.anyGateReady(store, skillIds, nowMs)) return 1;
        return level;
    }


    /** One visible rung of the ladder: what is done, what is missing, next task. */
    static final class LadderRow {
        final int level;
        final String title;
        final boolean done;
        final List<String> missing;
        final String nextTask;
        final String nextPage;

        LadderRow(int level, String title, boolean done, List<String> missing,
                  String nextTask, String nextPage) {
            this.level = level;
            this.title = title;
            this.done = done;
            this.missing = missing;
            this.nextTask = nextTask;
            this.nextPage = nextPage;
        }

        String line() {
            return "Level " + level + " · " + title + " · " + (done ? "done"
                    : "missing: " + String.join("; ", missing));
        }
    }

    /**
     * The gate as a visible ladder for one lesson (lane 9): per level what is
     * done/missing from the same stored signals levelFor() judges, plus the
     * next evidence task and where it lives. Honest limits stay in the copy:
     * the L2 practice floor is completeness, not quality; L3 retention is one
     * correct recall after the due date, a narrow signal.
     */
    static List<LadderRow> ladder(KeyValueStore store, String lessonId, double ratio,
                                  boolean aiPracticePass, boolean aiRubricOk, boolean aiTransferOk,
                                  List<String> skillIds, long nowMs) {
        List<LadderRow> rows = new ArrayList<>();
        int mastery = store == null || lessonId == null ? 0 : store.getInt("mastery." + lessonId, 0);
        List<String> m1 = new ArrayList<>();
        if (ratio < RATIO_L1 && mastery < 1) m1.add("quiz at 60% or more (recognition check)");
        rows.add(new LadderRow(1, "Developing", m1.isEmpty(), m1,
                "Finish the lesson quiz — 60% is recognition, not application.", "learn"));

        boolean recall = store != null && retrievalPassed(store, lessonId);
        boolean answer = store != null && !store.get("answer." + lessonId, "").trim().isEmpty();
        boolean practice = aiPracticePass
                || (store != null && practiceStructurePassed(latestPracticeSubmission(store, lessonId)));
        boolean axes = skillIds == null || skillIds.isEmpty()
                || (store != null && SkillEvidenceStore.anyGateReady(store, skillIds, nowMs));
        List<String> m2 = new ArrayList<>();
        if (ratio < RATIO_L2 && mastery < 2) m2.add("quiz at 80% or more");
        if (!recall) m2.add("one correct recall check on this lesson");
        if (!answer) m2.add("a saved written answer");
        if (!practice) m2.add("a practice artefact (completeness floor: "
                + MIN_PRACTICE_ANSWER_CHARS + "+ char explanation, " + MIN_PRACTICE_ARTIFACT_CHARS
                + "+ char artefact — completeness, not quality)");
        if (!axes) m2.add("two skill axes at weighted level 2+ with a current transfer pass");
        rows.add(new LadderRow(2, "Proficient", m2.isEmpty(), m2,
                !recall ? "Answer a recall check for this lesson."
                        : !practice ? "Save a practice artefact for this lesson."
                        : "Re-check the missing signal above.",
                !practice && recall ? "create" : "learn"));

        boolean aiMaster = aiRubricOk && aiTransferOk;
        boolean retained = store != null && retentionProven(store, lessonId, nowMs);
        List<String> m3 = new ArrayList<>();
        if (!m2.isEmpty()) m3.add("Level 2 first");
        if (!aiMaster && !retained) m3.add("Coach K rubric + transfer at 7+ on the current text, "
                + "or one correct recall after the due date (retention proof — one question, narrow signal)");
        rows.add(new LadderRow(3, "Master", m3.isEmpty(), m3,
                "Wait for the due date, then pass the recall check; or ask Coach K to assess the current text.",
                "learn"));
        return rows;
    }

    /** True when the most recent retrieval-log entry for the lesson is correct. */
    static boolean retrievalPassed(KeyValueStore store, String lessonId) {
        JSONObject entry = latestRetrievalEntry(store, lessonId);
        return entry != null && entry.optBoolean("correct", false);
    }

    /**
     * True when a correct recall check for the lesson was recorded after its
     * scheduled due date — retention across the interval, not same-day recall.
     */
    static boolean retentionProven(KeyValueStore store, String lessonId, long nowMs) {
        long due = LessonReview.due(store, lessonId);
        if (due <= 0) return false;
        try {
            JSONArray log = new JSONArray(store.get(LearnRetrieval.LOG_KEY, "[]"));
            for (int i = log.length() - 1; i >= 0; i--) {
                JSONObject entry = log.optJSONObject(i);
                if (entry == null) continue;
                if (!lessonId.equals(entry.optString("lessonId"))) continue;
                if (entry.optBoolean("correct", false) && entry.optLong("at", 0) > due) return true;
            }
        } catch (Exception ignored) {
            return false;
        }
        return false;
    }

    /** Latest stored practice submission for the lesson, or null. */
    static JSONObject latestPracticeSubmission(KeyValueStore store, String lessonId) {
        if (store == null || lessonId == null) return null;
        try {
            JSONArray submissions = new JSONArray(store.get("practice.submissions." + lessonId, "[]"));
            if (submissions.length() == 0) return null;
            return submissions.optJSONObject(submissions.length() - 1);
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * Deterministic completeness check on a stored practice submission.
     * Passes when the learner's explanation is non-trivial (>= 40 chars) and
     * the artefact carries non-trivial content (>= 60 chars). This is a floor
     * that unblocks progression without an endpoint — it is NOT a quality
     * assessment and must never be presented as one.
     */
    static boolean practiceStructurePassed(JSONObject submission) {
        if (submission == null) return false;
        String answer = submission.optString("answer", "").trim();
        if (answer.length() < MIN_PRACTICE_ANSWER_CHARS) return false;
        Object artifact = submission.opt("artifact");
        String artifactText = artifact == null ? "" : artifact.toString();
        return artifactText.length() >= MIN_PRACTICE_ARTIFACT_CHARS;
    }

    /**
     * Demotion on a failed due recall, as a pure function (it returns the mastery
     * to store; the caller writes it with its own typed putInt — KeyValueStore
     * has no putInt, and a String write of an int-typed key would delete it on
     * the typed read path). The quiz that was just finished was for a lesson
     * whose recall check had come due, and the ratio is below the revisit line.
     * Mastery drops by 1 (never below 0) so it tracks current retrievability.
     * Callers pass wasDue captured BEFORE the new schedule().
     */
    static int demotedMastery(KeyValueStore store, String lessonId, double ratio, boolean wasDue) {
        int mastery = store == null || lessonId == null ? 0 : store.getInt("mastery." + lessonId, 0);
        if (!wasDue || ratio >= RATIO_L1 || mastery <= 0) return mastery;
        return mastery - 1;
    }

    private static JSONObject latestRetrievalEntry(KeyValueStore store, String lessonId) {
        if (store == null || lessonId == null) return null;
        try {
            JSONArray log = new JSONArray(store.get(LearnRetrieval.LOG_KEY, "[]"));
            for (int i = log.length() - 1; i >= 0; i--) {
                JSONObject entry = log.optJSONObject(i);
                if (entry == null) continue;
                if (lessonId.equals(entry.optString("lessonId"))) return entry;
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }
}
