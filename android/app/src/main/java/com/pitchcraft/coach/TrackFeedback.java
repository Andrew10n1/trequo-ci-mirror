package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Per-track feedback (Trequo feedback loop, Lane F, 2026-12-03; revised 2026-12-03 for Lane C).
 *
 * <p>For one track (t1-t8 on main; t9 Foundation lives on the content-redesign branch and is
 * handled by the same code the moment its track object is passed in) this answers, from stored
 * evidence only, "what do I do next in this track": mastery per competency inside the track,
 * which competencies are weak, and the next lesson/exercise, derived from the weakest one.
 *
 * <p>THE SINGLE SYSTEM. There is exactly one scoring system in this file, and it is the
 * feedback loop's rubric (Lane C, {@code FeedbackRubric}), stored in the shape the app
 * already uses. Every number below traces to it; nothing is invented, averaged across
 * systems, or guessed for a lesson with no evidence:
 *
 * <ul>
 *   <li>Competencies are the four loop axes: observation, interpretation, falsification,
 *       principle. Each scored exercise carries all four on a 0-10 scale. They map onto the
 *       stored practice-assessor keys exactly as Lane C stores them (FeedbackRubric record()):
 *       observation -&gt; evidence, interpretation -&gt; application, falsification -&gt;
 *       reflection, principle -&gt; specificity. A lesson's free-text {@code outcome} and a
 *       submission's {@code module}/{@code domain} label are NOT competencies: no shared
 *       taxonomy maps lessons to them and no score attaches to them, so grouping by them
 *       would invent competencies.
 *   <li>Pass lines are the app's own, reused from LearnHub.java:1538-1539 (application &gt;= 7,
 *       evidence &gt;= 7, specificity &gt;= 6, reflection &gt;= 6). In loop terms:
 *       interpretation &gt;= 7, observation &gt;= 7, principle &gt;= 6, falsification &gt;= 6.
 *       A dimension is weak when its mean is below its own line; the weakest is the largest
 *       shortfall.
 *   <li>Source records — Lane C's {@code FeedbackRubric.record(result, exerciseId, domain)}
 *       writes each scored exercise TWICE (one {@code now} timestamp for both), and this view
 *       aggregates both copies without double-counting (see "Two copies, one count" below):
 *       (a) {@code practice.submissions.&lt;exerciseId&gt;} in LearnHub's exact shape
 *       ({@code module: domain}, {@code rubric} with the mapped practice-assessor keys,
 *       {@code passed}, {@code assessedAt}, last 10 kept; {@code practice.&lt;id&gt;}
 *       incremented only on pass); (b) {@code portfolio.v1} under its {@code "rubric"} array
 *       (PracticalPortfolioStore, capped at 100, oldest dropped) as
 *       {@code {id, domain, at, observation, interpretation, falsification, principle, passed}}.
 *       Pre-Lane-C assessed practice written by LearnHub itself lives only in (a) and is read
 *       the same way — same records, same mapped axes, same means.
 *   <li>Lesson knowledge checks feed the view through the same records they already feed:
 *       {@code quiz.&lt;lessonId&gt;} ("right/total", written by LearnHub.finishQuiz) and
 *       {@code mastery.&lt;lessonId&gt;} (0-3; L1 quiz &gt;= 60%, L2 quiz &gt;= 80% + assessed
 *       practice + written answer, L3 adds a current Coach K rubric &gt;= 7 and transfer &gt;= 7).
 *       They supply the counts (quizzed / proficient / mastered), the unlock rule (a lesson
 *       unlocks when the previous lesson is mastery &gt;= 2) and the next-step action
 *       (knowledge check first, then the practice task, then refining it).
 *   <li>NOT used, deliberately: {@code rubric.&lt;lessonId&gt;} and
 *       {@code transfer.rubric.&lt;lessonId&gt;} are single 0-10 aggregates over DIFFERENT
 *       dimensions (knowledge/application/reasoning/transfer) kept only as the Level 3 gate.
 *       Mixing them into the four loop axes would corrupt every mean, so they contribute
 *       nothing here except through the mastery level they already gated.
 *   <li>Every score shown is a rubric/AI estimate made at the time of that attempt, not a
 *       validated measure (same honesty rule as AssessmentHistory and DashboardCompetencyModel).
 *       A lesson with no submission contributes no score to any mean; it is "no evidence",
 *       never a zero.
 * </ul>
 *
 * <p>BASE QUIRK — KEYING (Lane C CONTRACT.md §5, found, not changed).
 * {@code DashboardCompetencyModel.build()} collects practice submissions by TRACK id
 * ({@code lessonIds.add(track.id)} before {@code AssessmentHistory.collect(...)}), while
 * LearnHub and PracticalPortfolioStore.evidence() key submissions by LESSON id. So the
 * Training-methodology radar row only lights from a submission whose key matches a track id.
 * This view keys by what the base actually uses — BOTH: it reads
 * {@code practice.submissions.&lt;lessonId&gt;} for every lesson in the track AND
 * {@code practice.submissions.&lt;trackId&gt;} for the track itself (and the portfolio
 * entries whose id is the track id or one of its lesson ids). A track-keyed exercise is
 * track-level evidence: it counts toward the track's competency means as one more evidence
 * unit (same weight as one lesson's latest score — that is what makes this view agree with
 * the radar row), it is counted separately as {@link Model#trackLevelExercises}, and it never
 * pretends to be a lesson (it adds nothing to lesson coverage, lesson counts, or the
 * next-lesson pick, which still names a lesson). Assuming lesson-id keying alone would make
 * exactly the radar-path exercises invisible here.
 *
 * <p>TWO COPIES, ONE COUNT. {@code record()} writes the submission and the portfolio entry
 * with the same {@code now} timestamp, so a Lane C exercise appears once under each copy
 * with the same (exerciseId, time). This view reads the portfolio copy as canonical (it
 * carries the loop axes natively) and skips the submission copy with the same
 * (exerciseId, assessedAt). If the portfolio save failed (record() writes the submission
 * first), the submission copy stands alone and is still counted. Two copies of one exercise
 * never move a mean twice. The residual risk is a millisecond collision between two
 * genuinely different attempts for the same exercise; that would merge them, and is
 * negligible next to the double-count it prevents.
 *
 * <p>LANE C EXTENSION — RESOLVED, NO CHANGE NEEDED. The brief asked for the record Lane C
 * writes to carry the track id + competency. As delivered, the record carries both, just not
 * as two extra fields: competency is carried per axis (the portfolio entry names all four
 * loop axes; the submission rubric names all four mapped keys), and the track is carried by
 * the exercise id itself — a track-level exercise is recorded with exerciseId == track id
 * (that is how Lane C's radar test keys it), and a lesson-level exercise resolves to its
 * track through the track's own lesson list, which this view is handed. No Lane C file
 * needs editing; CONTRACT.md §5 records the mapping table.
 *
 * <p>Pure logic: no Android imports, so it runs on a plain JVM test exactly like
 * {@link ProfileEvidence} and {@link AssessmentHistory}. The view lives in
 * {@link TrackFeedbackView}. Implemented, not compiled or run.
 */
final class TrackFeedback {
    /** The four loop axes, in FeedbackRubricView axis order (clockwise from the top). */
    static final String[] DIMENSIONS = {"observation", "interpretation", "falsification", "principle"};

    /** Practice-assessor key each loop axis is stored under (FeedbackRubric.record mapping). */
    static final String[] STORED_KEYS = {"evidence", "application", "reflection", "specificity"};

    /** Pass line per loop axis, from LearnHub.java:1538-1539 via the mapping above. */
    static final double[] PASS_LINES = {7.0, 7.0, 6.0, 6.0};

    /** Short labels, matching FeedbackRubricView.AXIS_LABELS. */
    static final String[] SHORT_LABELS = {"Observe", "Interpret", "Test", "Principle"};
    static final String[] SHORT_LABELS_DE = {"Beobachten", "Deuten", "Testen", "Prinzip"};

    private TrackFeedback() {
    }

    static int indexOf(String competency) {
        if (competency == null) return -1;
        for (int i = 0; i < DIMENSIONS.length; i++) if (DIMENSIONS[i].equals(competency)) return i;
        return -1;
    }

    static String label(String competency) {
        return labelFor(competency, false);
    }

    static String labelFor(String competency, boolean german) {
        int i = indexOf(competency);
        if (german) {
            switch (i) {
                case 0: return "Beobachtung";
                case 1: return "Deutung";
                case 2: return "Widerlegung";
                case 3: return "Prinzip";
                default: return competency == null ? "" : competency;
            }
        }
        switch (i) {
            case 0: return "Observation";
            case 1: return "Interpretation";
            case 2: return "Falsification";
            case 3: return "Principle";
            default: return competency == null ? "" : competency;
        }
    }

    static String shortLabel(String competency) {
        return shortLabelFor(competency, false);
    }

    static String shortLabelFor(String competency, boolean german) {
        int i = indexOf(competency);
        return i < 0 ? labelFor(competency, german)
                : (german ? SHORT_LABELS_DE : SHORT_LABELS)[i];
    }

    /** The stored practice-assessor key for a loop axis, or "" for an unknown key. */
    static String storedKey(String competency) {
        int i = indexOf(competency);
        return i < 0 ? "" : STORED_KEYS[i];
    }

    /** The loop axis a stored practice-assessor key maps back to, or "" for an unknown key. */
    static String loopAxis(String storedKey) {
        if (storedKey == null) return "";
        for (int i = 0; i < STORED_KEYS.length; i++) if (STORED_KEYS[i].equals(storedKey)) return DIMENSIONS[i];
        return "";
    }

    /** The pass line for a competency, or -1 for an unknown key. */
    static double passThreshold(String competency) {
        int i = indexOf(competency);
        return i < 0 ? -1 : PASS_LINES[i];
    }

    /**
     * One scored attempt for ONE loop competency. Canonical record of the single rubric
     * system, in loop terms: the portfolio copy carries these axes natively, the submission
     * copy carries them under the mapped practice-assessor keys (see {@link #storedKey}).
     */
    static final class RubricRecord {
        /** Exercise id as written: a lesson id, or the track id for a track-level exercise. */
        String lessonId = "";
        /** True when this record is track-level evidence (exercise id == track id). */
        boolean trackLevel;
        /** One of {@link #DIMENSIONS}. */
        String competency = "";
        /** Score on the 0-10 rubric scale. */
        double score;
        /** score &gt;= {@link #passThreshold(String)} for this competency. */
        boolean passed;
        /** Milliseconds, or 0 when the record has no assessedAt. */
        long assessedAt;
        /** Practice-task label from the stored record ({@code module} / {@code domain}). Not a competency. */
        String module = "";
        /** Where the record came from: "practice" (practice.submissions) or "portfolio" (portfolio.v1 rubric array). */
        String source = "practice";
    }

    /** One competency inside one track: its mean over the latest score per evidence unit, and whether it is weak. */
    static final class Dimension {
        final String key;
        final String label;
        final double threshold;
        /** Mean of the latest recorded score per evidence unit (lessons + the track unit); 0 when there is no evidence. */
        final double mean;
        /** Lessons in the track with a recorded score for this competency (track-level evidence excluded). */
        final int lessonsWithEvidence;
        /** Whether the track-level unit (practice.submissions.&lt;trackId&gt;) has a score for this competency. */
        final boolean trackLevelEvidence;
        /** Scored attempts for this competency in the track (all units, all attempts). */
        final int attempts;
        final boolean hasEvidence;
        /** hasEvidence and mean below the pass line. */
        final boolean weak;
        /** threshold - mean when weak, else 0. */
        final double shortfall;

        Dimension(String key, double threshold, double mean, int lessonsWithEvidence,
                boolean trackLevelEvidence, int attempts) {
            this.key = key;
            this.label = label(key);
            this.threshold = threshold;
            this.mean = mean;
            this.lessonsWithEvidence = lessonsWithEvidence;
            this.trackLevelEvidence = trackLevelEvidence;
            this.attempts = attempts;
            this.hasEvidence = lessonsWithEvidence > 0 || trackLevelEvidence;
            this.weak = hasEvidence && mean < threshold;
            this.shortfall = weak ? threshold - mean : 0;
        }
    }

    /** The next step in this track: one lesson, one action, and the evidence it is derived from. */
    static final class NextStep {
        String lessonId = "";
        String lessonName = "";
        /** Competency driving the step (one of DIMENSIONS), or "" when no rubric evidence drives it. */
        String competencyKey = "";
        /** "quiz" (finish/retake the knowledge check), "practice" (do the practice task), "refine" (refine the scored practice task), "revisit" (track complete: go back to the weakest lesson). */
        String action = "";
        /** One factual line: the weakest score and why this lesson. */
        String reason = "";
        boolean trackComplete;
    }

    /** The whole per-track summary. {@link #dimensions} is ordered weakest first (see class header). */
    static final class Model {
        final Map<String, List<String>> prerequisites = new LinkedHashMap<>();
        String trackId = "";
        String trackName = "";
        int trackNum;
        int lessons;
        int quizzed;
        int withRubric;
        int proficient;
        int mastered;
        /** Track-level scored exercises (exercise id == track id) in this track's evidence. */
        int trackLevelExercises;
        final List<Dimension> dimensions = new ArrayList<>();
        /** Lowest-mean dimension with evidence, or null when the track has no rubric evidence. */
        Dimension weakest;
        boolean hasWeakDimension;
        boolean hasEvidence;
        boolean trackComplete;
        final NextStep next = new NextStep();
        String summaryLine = "";
    }

    /**
     * Builds the model from the records the app already stores: the portfolio.v1 rubric array
     * (Lane C canonical copy) plus practice.submissions keyed by lesson id AND by track id,
     * deduplicated so one Lane C exercise is never counted twice (see class header).
     */
    static Model build(JSONObject track, KeyValueStore store) {
        String trackId = track == null ? "" : track.optString("id", "");
        List<String> lessonIds = lessonIds(track);
        List<RubricRecord> records = new ArrayList<>();
        records.addAll(fromPortfolio(trackId, lessonIds, store));
        Set<String> seen = new HashSet<>();
        for (RubricRecord r : records) seen.add(r.lessonId + "|" + r.assessedAt);
        records.addAll(fromStore(trackId, lessonIds, store, seen));
        return build(track, records, store);
    }

    /**
     * Builds the model from an explicit list of {@link RubricRecord}s — the Lane C path.
     * Records are in loop terms with competency set; a record is track-level when its
     * {@code trackLevel} flag is set or its exercise id equals this track's id. Records for
     * other tracks' lessons, and records whose exercise id is neither this track nor one of
     * its lessons, are ignored. The store is still read for mastery/quiz counts and the
     * unlock rule, which no rubric record carries.
     */
    static Model build(JSONObject track, List<RubricRecord> records, KeyValueStore store) {
        Model model = new Model();
        if (track == null) {
            model.summaryLine = "No track selected.";
            return model;
        }
        model.trackId = track.optString("id", "");
        model.trackName = track.optString("name", "");
        model.trackNum = track.optInt("num", 0);
        List<String> lessonIds = lessonIds(track);
        List<String> lessonNames = lessonNames(track);
        model.lessons = lessonIds.size();
        JSONArray entries = track.optJSONArray("lessons");
        for (int i = 0; entries != null && i < entries.length(); i++) {
            JSONObject e = entries.optJSONObject(i);
            List<String> pr = LessonGate.prerequisitesOf(e);
            if (e != null && pr != null) model.prerequisites.put(e.optString("id"), pr);
        }

        // Latest score per (evidence unit, competency): newest assessedAt wins; a later record wins a tie.
        // Evidence units are the track's lessons plus the track itself (exercise id == track id).
        Map<String, RubricRecord> latest = new LinkedHashMap<>();
        Map<String, Integer> attemptsPerDimension = new LinkedHashMap<>();
        Set<String> trackLevelUnits = new HashSet<>();
        if (records != null) {
            for (RubricRecord r : records) {
                if (r == null) continue;
                boolean trackLevel = r.trackLevel || model.trackId.equals(r.lessonId);
                if (!trackLevel && !lessonIds.contains(r.lessonId)) continue;
                if (indexOf(r.competency) < 0) continue;
                if (Double.isNaN(r.score) || r.score < 0 || r.score > 10) continue;
                attemptsPerDimension.put(r.competency, attemptsPerDimension.get(r.competency) == null
                        ? 1 : attemptsPerDimension.get(r.competency) + 1);
                if (trackLevel) trackLevelUnits.add(r.lessonId + "|" + r.assessedAt);
                String key = r.lessonId + "|" + r.competency;
                RubricRecord prev = latest.get(key);
                if (prev == null || r.assessedAt >= prev.assessedAt) latest.put(key, r);
            }
        }

        for (int d = 0; d < DIMENSIONS.length; d++) {
            String key = DIMENSIONS[d];
            double sum = 0;
            int units = 0;
            int lessonsWithEvidence = 0;
            boolean trackLevelEvidence = false;
            for (String lessonId : lessonIds) {
                RubricRecord r = latest.get(lessonId + "|" + key);
                if (r != null) {
                    sum += r.score;
                    units++;
                    lessonsWithEvidence++;
                }
            }
            RubricRecord trackRecord = latest.get(model.trackId + "|" + key);
            if (trackRecord != null) {
                sum += trackRecord.score;
                units++;
                trackLevelEvidence = true;
            }
            int attempts = attemptsPerDimension.get(key) == null ? 0 : attemptsPerDimension.get(key);
            model.dimensions.add(new Dimension(key, PASS_LINES[d],
                    units == 0 ? 0 : sum / units, lessonsWithEvidence, trackLevelEvidence, attempts));
        }
        // Weakest first: below-threshold dimensions by shortfall, then passing ones by mean
        // (lowest first), then dimensions with no evidence. Position alone marks weak areas.
        model.dimensions.sort((x, y) -> {
            if (x.hasEvidence != y.hasEvidence) return x.hasEvidence ? -1 : 1;
            if (!x.hasEvidence) return Integer.compare(indexOf(x.key), indexOf(y.key));
            if (x.weak != y.weak) return x.weak ? -1 : 1;
            int byShortfall = Double.compare(y.shortfall, x.shortfall);
            if (byShortfall != 0) return byShortfall;
            int byMean = Double.compare(x.mean, y.mean);
            return byMean != 0 ? byMean : Integer.compare(indexOf(x.key), indexOf(y.key));
        });
        for (Dimension dim : model.dimensions) {
            if (dim.hasEvidence) {
                if (model.weakest == null) model.weakest = dim;
                if (dim.weak) model.hasWeakDimension = true;
            }
        }
        model.hasEvidence = model.weakest != null;
        model.trackLevelExercises = trackLevelUnits.size();

        // Counts from mastery.* and quiz.* — the same keys ProfileEvidence and LearnHub read.
        // practice.<lessonId> is incremented only on a passed submission, so a lesson counts as
        // applied only through its own lesson-keyed pass; a track-keyed pass does not mark a lesson.
        int withRubric = 0;
        for (int i = 0; i < lessonIds.size(); i++) {
            String id = lessonIds.get(i);
            int mastery = getInt(store, "mastery." + id, 0);
            if (mastery >= 2) model.proficient++;
            if (mastery >= 3) model.mastered++;
            if (ProfileEvidence.quizRatio(get(store, "quiz." + id, "")) >= 0) model.quizzed++;
            boolean any = false;
            for (String key : DIMENSIONS) if (latest.get(id + "|" + key) != null) { any = true; break; }
            if (any) withRubric++;
        }
        model.withRubric = withRubric;
        model.trackComplete = model.lessons > 0 && model.proficient >= model.lessons;
        model.next.lessonId = "";
        pickNext(model, lessonIds, lessonNames, latest, store);
        model.summaryLine = summaryLine(model);
        return model;
    }

    /**
     * Next-step rule, in order. (1) Track complete (every lesson mastery &gt;= 2): revisit the
     * lesson with the lowest mean latest rubric score. (2) A dimension is below its pass line:
     * the first unlocked lesson in track order whose latest score for that dimension is missing
     * or below the line. (3) All dimensions pass: the first unlocked lesson still below mastery
     * 2. (4) No rubric evidence at all: the first unlocked lesson below mastery 2. Unlocked
     * means the first lesson, or the previous lesson is mastery &gt;= 2 (the LearnHub unlock
     * rule). The action follows what is unfinished for that lesson: no quiz yet means the
     * knowledge check; a quiz but no scored practice means the practice task; a scored practice
     * task means refining it. Track-level evidence can drive which dimension is weakest, but
     * never names the lesson — the pick always uses lesson-level scores.
     */
    private static void pickNext(Model model, List<String> lessonIds, List<String> lessonNames,
            Map<String, RubricRecord> latest, KeyValueStore store) {
        if (lessonIds.isEmpty()) {
            model.next.reason = "This track has no lessons recorded.";
            return;
        }
        if (model.trackComplete) {
            int pick = pickRevisit(lessonIds, latest, store);
            fillNext(model, lessonIds, lessonNames, latest, store, pick, "revisit", null);
            model.next.trackComplete = true;
            return;
        }
        String driver = model.hasWeakDimension && model.weakest != null ? model.weakest.key : "";
        if (!driver.isEmpty()) {
            double line = passThreshold(driver);
            for (int i = 0; i < lessonIds.size(); i++) {
                if (!unlocked(model, lessonIds, store, i)) continue;
                RubricRecord r = latest.get(lessonIds.get(i) + "|" + driver);
                if (r == null || r.score < line) {
                    fillNext(model, lessonIds, lessonNames, latest, store, i, actionFor(lessonIds.get(i), latest, store), driver);
                    return;
                }
            }
        }
        for (int i = 0; i < lessonIds.size(); i++) {
            if (!unlocked(model, lessonIds, store, i)) continue;
            if (getInt(store, "mastery." + lessonIds.get(i), 0) < 2) {
                fillNext(model, lessonIds, lessonNames, latest, store, i,
                        actionFor(lessonIds.get(i), latest, store), driver);
                return;
            }
        }
        // Every unlocked lesson is proficient but the track is not complete (a later lesson is
        // still locked behind one): point at the first lesson below mastery 2 instead.
        for (int i = 0; i < lessonIds.size(); i++) {
            if (getInt(store, "mastery." + lessonIds.get(i), 0) < 2) {
                fillNext(model, lessonIds, lessonNames, latest, store, i,
                        actionFor(lessonIds.get(i), latest, store), driver);
                return;
            }
        }
        fillNext(model, lessonIds, lessonNames, latest, store, 0, "revisit", driver);
    }

    /** Revisit pick: lowest mean latest rubric score across dimensions; with no rubric evidence, the first lesson below Master, else the first lesson. */
    private static int pickRevisit(List<String> lessonIds, Map<String, RubricRecord> latest, KeyValueStore store) {
        int pick = 0;
        double worst = Double.MAX_VALUE;
        boolean anyEvidence = false;
        for (int i = 0; i < lessonIds.size(); i++) {
            double sum = 0;
            int count = 0;
            for (String key : DIMENSIONS) {
                RubricRecord r = latest.get(lessonIds.get(i) + "|" + key);
                if (r != null) {
                    sum += r.score;
                    count++;
                }
            }
            if (count > 0) {
                anyEvidence = true;
                if (sum / count < worst) {
                    worst = sum / count;
                    pick = i;
                }
            }
        }
        if (!anyEvidence) {
            for (int i = 0; i < lessonIds.size(); i++) {
                if (getInt(store, "mastery." + lessonIds.get(i), 0) < 3) return i;
            }
        }
        return pick;
    }

    private static void fillNext(Model model, List<String> lessonIds, List<String> lessonNames,
            Map<String, RubricRecord> latest, KeyValueStore store, int i, String action, String driver) {
        String id = lessonIds.get(i);
        model.next.lessonId = id;
        model.next.lessonName = lessonNames.get(i);
        model.next.action = action;
        model.next.competencyKey = driver == null ? "" : driver;
        model.next.trackComplete = model.trackComplete;
        if (model.trackComplete) {
            RubricRecord worst = null;
            for (String key : DIMENSIONS) {
                RubricRecord r = latest.get(id + "|" + key);
                if (r != null && (worst == null || r.score < worst.score)) worst = r;
            }
            model.next.reason = worst == null
                    ? "Every lesson is Proficient or higher. Revisit " + model.next.lessonName + " to check it again."
                    : "Every lesson is Proficient or higher. Revisit " + model.next.lessonName
                            + " — its lowest score is " + label(worst.competency) + " " + scoreText(worst.score) + "/10.";
            return;
        }
        if (driver != null && !driver.isEmpty() && model.weakest != null) {
            RubricRecord r = latest.get(id + "|" + driver);
            String here = r == null
                    ? "no " + label(driver) + " score recorded yet"
                    : label(driver) + " " + scoreText(r.score) + "/10 (pass line " + scoreText(passThreshold(driver)) + ")";
            model.next.reason = label(driver) + " is " + scoreText(model.weakest.mean) + "/10 in this track"
                    + " — below the " + scoreText(model.weakest.threshold) + " pass line. "
                    + model.next.lessonName + " is next: " + here + ".";
        } else if (model.hasEvidence && model.weakest != null) {
            model.next.reason = "All four areas are above their pass lines — weakest is " + label(model.weakest.key)
                    + " at " + scoreText(model.weakest.mean) + "/10. Next is " + model.next.lessonName + ".";
        } else {
            model.next.reason = "No assessed practice in this track yet. Start with " + model.next.lessonName + ".";
        }
    }

    /** "quiz" when the lesson has no finished quiz, "practice" when it has a quiz but no scored practice, else "refine". */
    private static String actionFor(String lessonId, Map<String, RubricRecord> latest, KeyValueStore store) {
        if (ProfileEvidence.quizRatio(get(store, "quiz." + lessonId, "")) < 0) return "quiz";
        for (String key : DIMENSIONS) if (latest.get(lessonId + "|" + key) != null) return "refine";
        return "practice";
    }

    /** Prerequisite lists from the track entries (lessons.json); an id absent from the map falls back to "previous lesson". */
    private static boolean unlocked(Model model, List<String> lessonIds, KeyValueStore store, int i) {
        List<String> prereqs = model.prerequisites.get(lessonIds.get(i));
        if (prereqs != null) {
            for (String p : prereqs) if (getInt(store, "mastery." + p, 0) < 2) return false;
            return true;
        }
        if (i <= 0) return true;
        return getInt(store, "mastery." + lessonIds.get(i - 1), 0) >= 2;
    }

    private static String summaryLine(Model m) {
        if (m.lessons == 0) return "No lessons in this track.";
        String base = m.quizzed + " of " + m.lessons + " quizzed · " + m.withRubric
                + " with assessed practice · " + m.proficient + " proficient or higher · " + m.mastered + " at Master";
        if (m.trackLevelExercises > 0) {
            base += " · " + m.trackLevelExercises + (m.trackLevelExercises == 1 ? " track-level scored exercise" : " track-level scored exercises");
        }
        if (!m.hasEvidence) return base + " · No rubric scores yet";
        return base + " · Weakest: " + m.weakest.label + " " + scoreText(m.weakest.mean) + "/10"
                + (m.weakest.weak ? " (below the " + scoreText(m.weakest.threshold) + " pass line)" : " (above its pass line)");
    }

    /** One honest line per dimension for spoken/accessibility use. */
    static String dimensionLine(Dimension d) {
        if (!d.hasEvidence) return d.label + ": no evidence yet";
        return d.label + ": " + scoreText(d.mean) + " out of 10, pass line " + scoreText(d.threshold)
                + ", from " + d.lessonsWithEvidence + (d.lessonsWithEvidence == 1 ? " lesson" : " lessons")
                + (d.trackLevelEvidence ? " plus track-level practice" : "")
                + (d.weak ? ", needs work" : ", on track");
    }

    static String scoreText(double value) {
        return value == Math.rint(value) ? String.valueOf((int) value)
                : String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    /**
     * Reads the Lane C portfolio copy: {@code portfolio.v1} under its {@code "rubric"} array,
     * entries {@code {id, domain, at, observation, interpretation, falsification, principle,
     * passed}} (PracticalPortfolioStore). Only entries whose id is this track or one of its
     * lessons are kept. Malformed entries and missing axes are skipped, never zero-filled.
     */
    static List<RubricRecord> fromPortfolio(String trackId, List<String> lessonIds, KeyValueStore store) {
        List<RubricRecord> out = new ArrayList<>();
        String raw = get(store, "portfolio.v1", "");
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray array = root.optJSONArray("rubric");
            if (array == null) return out;
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "");
                if (id.isEmpty()) continue;
                boolean trackLevel = id.equals(trackId);
                if (!trackLevel && (lessonIds == null || !lessonIds.contains(id))) continue;
                long at = Math.max(0L, o.optLong("at", 0L));
                String domain = o.optString("domain", "");
                for (String key : DIMENSIONS) {
                    if (!o.has(key)) continue;
                    double score = o.optDouble(key, Double.NaN);
                    if (Double.isNaN(score) || score < 0 || score > 10) continue;
                    RubricRecord r = new RubricRecord();
                    r.lessonId = id;
                    r.trackLevel = trackLevel;
                    r.competency = key;
                    r.score = score;
                    r.passed = score >= passThreshold(key);
                    r.assessedAt = at;
                    r.module = domain;
                    r.source = "portfolio";
                    out.add(r);
                }
            }
        } catch (org.json.JSONException ignored) {
            // unreadable portfolio is no rubric evidence, not repaired
        }
        return out;
    }

    /**
     * Reads the submission copies: {@code practice.submissions.&lt;lessonId&gt;} for every lesson
     * in the track AND {@code practice.submissions.&lt;trackId&gt;} (the key the base's
     * Training-methodology radar row actually reads — see class header). Entries whose
     * (exerciseId, assessedAt) is in {@code skipKeys} are the portfolio copy already read and
     * are skipped, so one Lane C exercise is never counted twice. {@code skipKeys} may be null.
     */
    static List<RubricRecord> fromStore(String trackId, List<String> lessonIds, KeyValueStore store, Set<String> skipKeys) {
        List<RubricRecord> out = new ArrayList<>();
        if (lessonIds != null) {
            for (String lessonId : lessonIds) {
                out.addAll(fromPracticeSubmissions(lessonId, false,
                        get(store, "practice.submissions." + lessonId, ""), skipKeys));
            }
        }
        if (trackId != null && !trackId.isEmpty()) {
            out.addAll(fromPracticeSubmissions(trackId, true,
                    get(store, "practice.submissions." + trackId, ""), skipKeys));
        }
        return out;
    }

    /**
     * Expands one exercise's stored {@code practice.submissions} array into {@link RubricRecord}s:
     * one per loop competency per submission, mapping the stored practice-assessor keys back to
     * the loop axes (evidence -&gt; observation, application -&gt; interpretation, reflection
     * -&gt; falsification, specificity -&gt; principle). Entries without a rubric object, and
     * scores outside 0-10, produce no record — they are skipped, never repaired or
     * zero-filled. Answer and artifact text are never read.
     */
    static List<RubricRecord> fromPracticeSubmissions(String exerciseId, boolean trackLevel, String stored, Set<String> skipKeys) {
        List<RubricRecord> out = new ArrayList<>();
        if (stored == null || stored.trim().isEmpty()) return out;
        try {
            JSONArray array = new JSONArray(stored);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                JSONObject rubric = item.optJSONObject("rubric");
                if (rubric == null) continue;
                long at = Math.max(0L, item.optLong("assessedAt", 0L));
                if (skipKeys != null && skipKeys.contains(exerciseId + "|" + at)) continue;
                String module = item.optString("module", "");
                for (String storedKey : STORED_KEYS) {
                    if (!rubric.has(storedKey)) continue;
                    double score = rubric.optDouble(storedKey, Double.NaN);
                    if (Double.isNaN(score) || score < 0 || score > 10) continue;
                    String axis = loopAxis(storedKey);
                    RubricRecord r = new RubricRecord();
                    r.lessonId = exerciseId;
                    r.trackLevel = trackLevel;
                    r.competency = axis;
                    r.score = score;
                    r.passed = score >= passThreshold(axis);
                    r.assessedAt = at;
                    r.module = module;
                    r.source = "practice";
                    out.add(r);
                }
            }
        } catch (org.json.JSONException ignored) {
            // unreadable history for one exercise is skipped, not repaired (same rule as AssessmentHistory)
        }
        return out;
    }

    private static List<String> lessonIds(JSONObject track) {
        List<String> ids = new ArrayList<>();
        if (track == null) return ids;
        JSONArray items = track.optJSONArray("lessons");
        if (items == null) return ids;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String id = item.optString("id", "");
            if (!id.isEmpty() && !ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    private static List<String> lessonNames(JSONObject track) {
        List<String> names = new ArrayList<>();
        if (track == null) return names;
        JSONArray items = track.optJSONArray("lessons");
        if (items == null) return names;
        // Positional: one name per lesson id, in lessonIds order; the id itself when unnamed.
        for (String id : lessonIds(track)) {
            String name = id;
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item != null && id.equals(item.optString("id", ""))) {
                    String n = str(item, "name", "");
                    if (!n.isEmpty()) name = n;
                    break;
                }
            }
            names.add(name);
        }
        return names;
    }

    /** Read a string field, treating JSON null as the fallback: Android's JSONObject.optString
     * coerces JSONObject.NULL to the literal string "null", while the reference org.json jar
     * returns the fallback — so a bare optString is runtime-dependent for any field that can
     * hold JSON null (a lesson stub's name here). isNull agrees on both runtimes, so guard on
     * it and delegate the rest to optString (keeps its coercion of numbers/booleans and its
     * fallback for missing keys). */
    private static String str(JSONObject o, String key, String fallback) {
        return o.isNull(key) ? fallback : o.optString(key, fallback);
    }

    private static String get(KeyValueStore store, String key, String fallback) {
        if (store == null) return fallback;
        String value = store.get(key, fallback);
        return value == null ? fallback : value;
    }

    /** Typed int read, mirroring get(): mastery.<id> is stored as an int by LearnHub
        (putInt), so reading it through get() asks SharedPreferences for a String, which
        throws ClassCastException and — via the store's drop() defence — DELETES the key.
        That is how opening Learn used to wipe every rendered track's mastery (K1,
        4 Dec 2026; same class as F1/J3). The J3 fix already gave KeyValueStore this
        typed read; this helper only adds the null-store guard get() has. */
    private static int getInt(KeyValueStore store, String key, int fallback) {
        if (store == null) return fallback;
        return store.getInt(key, fallback);
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
