package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Daily session debrief (feedback loop, Lane E, 3 Dec 2026).
 *
 * <p>Runs at the end of every daily session — the immersive lesson session
 * ({@code ImmersivePhaseSession}: ENTER / SEE / DECIDE / RETAIN / APPLY, which ends on the
 * RETAIN "Finish" button) or a Session Designer plan run — and aggregates that session's
 * feedback-loop results into one visual summary: per-domain bars, what improved vs the
 * previous session, and what to work on next.</p>
 *
 * <p>Where the session's results come from (Lane C + Lane D, read 3 Dec 2026):</p>
 * <ul>
 *   <li>in memory, a Lane D {@code FeedbackLoop.Result} per exercise — its {@code toJson()}
 *       keys are read by {@link LoopResult#fromJson(JSONObject)} (verdict SUPPORTS /
 *       CONTRADICTS / INCONCLUSIVE / TOO_THIN, nested rubric, nested challenge object,
 *       {@code challengeUnavailable});</li>
 *   <li>from storage, the records Lane C {@code FeedbackRubric.record()} wrote during the
 *       session: the {@code "rubric"} array under {@code portfolio.v1}
 *       ({@code id, domain, at, observation, interpretation, falsification, principle,
 *       passed, verdict, verdictLines, challenge {text, anchor}, challengeUnavailable},
 *       capped at 100, oldest dropped) and the {@code practice.submissions}
 *       entry ({@code module, rubric {application, specificity, evidence, reflection},
 *       {@code feedback, passed, assessedAt}}, last 10 kept). See
 *       {@link #collect(KeyValueStore, List)} and {@link #closeSessionFromStore}.</li>
 * </ul>
 * <p>Session totals are keyed by exercise id, from those record locations as written. They
 * deliberately do NOT go through {@code DashboardCompetencyModel.build()}: that method
 * collects practice submissions by track id, not lesson/exercise id (Lane C CONTRACT §5),
 * so a lesson-keyed submission would not move its Training-methodology row. The debrief
 * counts what was recorded for the session's exercises, whatever the radar's keying.</p>
 * <p>One honest limit of the stored path: the verdict and the challenge are only there when
 * they were written at production time (stage 1 / stage 2, since the stored-debrief fix of
 * 3 Dec 2026). A record written before that change carries neither field, so a debrief
 * built from storage alone reads its verdict as unavailable and shows no challenge — and a
 * debrief built from storage before stage 2 landed will not retroactively gain the
 * challenge, because debriefs are snapshots. The submission under
 * {@code practice.submissions.<exerciseId>} still carries neither (it keeps LearnHub's
 * exact shape), so a debrief built from submissions alone always reads unavailable / none.</p>
 *
 * <p>Rubric domains are observation / interpretation / falsification / principle, each 0-10.
 * They are NOT the portfolio self-audit areas (application / specificity / evidence /
 * reflection, 0-5) and the two are never mixed: a debrief mean is a mean of recorded rubric
 * scores only, and a session with no rubric results has no mean and no focus, stated plainly
 * instead of invented.</p>
 *
 * <p>Pure logic, no Android views and no storage of its own. Persistence is through
 * {@link PracticalPortfolioStore} under the existing {@code portfolio.v1} key.</p>
 */
final class SessionDebrief {
    /** Rubric domains, in fixed order (also the tie-break order for weakest-first). */
    static final String[] DOMAINS = {"observation", "interpretation", "falsification", "principle"};
    /** One-word labels for the radar and bars. Same words as {@code FeedbackRubricView.AXIS_LABELS}. */
    static final String[] SHORT_LABELS = {"Observe", "Interpret", "Test", "Principle"};
    static final String[] SHORT_LABELS_DE = {"Beobachten", "Deuten", "Testen", "Prinzip"};
    /** A domain delta of at least this many points counts as improved / declined. */
    static final double CHANGE_THRESHOLD = 1.0;
    /** Debriefs kept in the portfolio; older ones drop off the front. */
    static final int MAX_DEBRIEFS = 30;
    /** Challenges shown on the debrief; the rest stay recorded in the JSON. */
    static final int MAX_CHALLENGES_SHOWN = 2;
    static final int MAX_EXERCISE_TYPES = 4;
    static final int FOCUS_DOMAINS = 2;

    /** Recommended next exercise types per weakest domain. Types that exist in the app. */
    static final String[][] EXERCISE_TYPES = {
            {"Match Review - log what happened", "Decision Trainer - spot the trigger"},
            {"Decision Trainer - explain the choice", "Match Review - why it happened"},
            {"Coach K challenge - test the claim", "Decision Trainer - find the counter-example"},
            {"Lesson - revisit the principle", "Session Builder - drill the principle"},
    };

    /**
     * One feedback-loop result for one exercise. Two sources, same shape:
     * <ul>
     *   <li>in memory, a Lane D {@code FeedbackLoop.Result} — see {@link #fromJson(JSONObject)},
     *       which reads its {@code toJson()} keys;</li>
     *   <li>from storage, the records Lane C {@code FeedbackRubric.record()} wrote — see
     *       {@link #fromRubricExercise(PracticalPortfolio.RubricExercise)} (the
     *       {@code "rubric"} array under {@code portfolio.v1}) and
     *       {@link #fromSubmission(JSONObject, String)} (the {@code practice.submissions}
     *       entry, whose rubric uses the practice-assessor keys).</li>
     * </ul>
     */
    static final class LoopResult {
        final String exerciseId;
        /** Primary domain of this exercise, one of {@link #DOMAINS} or "" when unscoped. */
        final String domain;
        final int observation;
        final int interpretation;
        final int falsification;
        final int principle;
        /** True when this result carried rubric scores at all; false means "not scored". */
        final boolean hasRubric;
        /** LearnHub pass rule on the mapped axes (Lane C); false when unscored. */
        final boolean passed;
        /** Epoch millis the exercise ran, 0 when the record carries no time. */
        final long at;
        /** Normalised: "confirmed", "challenged" or "unavailable". */
        final String dataVerdict;
        /** The Coach K challenge text, "" when none was issued. */
        final String challenge;
        /** Plain reason Coach K was unavailable, "" when not applicable. */
        final String challengeUnavailable;
        /** True when no data was available to check this exercise against. */
        final boolean dataUnavailable;

        LoopResult(String exerciseId, String domain, int observation, int interpretation,
                   int falsification, int principle, String dataVerdict, String challenge,
                   boolean dataUnavailable) {
            this(exerciseId, domain, observation, interpretation, falsification, principle,
                    false, 0L, dataVerdict, challenge, "", dataUnavailable, true);
        }

        private LoopResult(String exerciseId, String domain, int observation, int interpretation,
                           int falsification, int principle, boolean passed, long at,
                           String dataVerdict, String challenge, String challengeUnavailable,
                           boolean dataUnavailable, boolean hasRubric) {
            this.exerciseId = exerciseId == null ? "" : exerciseId.trim();
            this.domain = normaliseDomain(domain);
            this.observation = clamp(observation);
            this.interpretation = clamp(interpretation);
            this.falsification = clamp(falsification);
            this.principle = clamp(principle);
            this.hasRubric = hasRubric;
            this.passed = hasRubric && passed;
            this.at = Math.max(0L, at);
            this.dataVerdict = normaliseVerdict(dataVerdict);
            this.challenge = challenge == null ? "" : challenge.trim();
            this.challengeUnavailable = challengeUnavailable == null ? "" : challengeUnavailable.trim();
            this.dataUnavailable = dataUnavailable || "unavailable".equals(this.dataVerdict)
                    || !this.challengeUnavailable.isEmpty();
        }

        /** A result with no rubric scores: counts as an exercise done, never as a 0. */
        static LoopResult unscored(String exerciseId, String domain, String dataVerdict,
                                   String challenge, boolean dataUnavailable) {
            return new LoopResult(exerciseId, domain, 0, 0, 0, 0, false, 0L,
                    dataVerdict, challenge, "", dataUnavailable, false);
        }

        /** Direct loop scores from the portfolio {@code "rubric"} array (Lane C record).
         * Reads the data verdict and the Coach K challenge from the entry when they were
         * stored (stage 1 / stage 2, written at production time); a record written before
         * verdict/challenge storage has neither field and reads as unavailable / none —
         * never faked. */
        static LoopResult fromRubricExercise(PracticalPortfolio.RubricExercise e) {
            if (e == null || e.exerciseId == null || e.exerciseId.trim().isEmpty()) return null;
            return new LoopResult(e.exerciseId, e.domain, e.observation, e.interpretation,
                    e.falsification, e.principle, e.passed, e.at,
                    e.dataVerdict, e.challengeText, e.challengeUnavailable, false, true);
        }

        /**
         * One {@code practice.submissions.<exerciseId>} entry (Lane C record, LearnHub shape).
         * The stored rubric uses the practice-assessor keys, mapped back per Lane C §3:
         * evidence -&gt; observation, application -&gt; interpretation,
         * reflection -&gt; falsification, specificity -&gt; principle. The submission carries
         * no data verdict and no challenge, so both read as unavailable / none. Returns null
         * when the entry has no rubric object.
         */
        static LoopResult fromSubmission(JSONObject submission, String exerciseId) {
            if (submission == null) return null;
            JSONObject rubric = submission.optJSONObject("rubric");
            if (rubric == null) return null;
            return new LoopResult(exerciseId, submission.optString("module", ""),
                    rubric.optInt("evidence", 0), rubric.optInt("application", 0),
                    rubric.optInt("reflection", 0), rubric.optInt("specificity", 0),
                    submission.optBoolean("passed", false),
                    submission.optLong("assessedAt", 0L),
                    "unavailable", "", "", true, true);
        }

        int score(int domainIndex) {
            switch (domainIndex) {
                case 0: return observation;
                case 1: return interpretation;
                case 2: return falsification;
                default: return principle;
            }
        }

        /**
         * Reads a Lane D {@code FeedbackLoop.Result#toJson()} record tolerantly. Rubric scores
         * come from the nested {@code "rubric"} object when present, else from flat
         * {@code observation} / {@code interpretation} / {@code falsification} /
         * {@code principle} fields. Verdict is read from {@code "verdict"} (Lane A enum:
         * SUPPORTS / CONTRADICTS / INCONCLUSIVE / TOO_THIN) or {@code "dataVerdict"}.
         * Challenge is read from a nested {@code "challenge"} object ({@code text}) or a flat
         * {@code "challenge"} string; {@code "challengeUnavailable"} marks Coach K
         * unavailable. Time is read from {@code "ranAt"}, {@code "assessedAt"} or
         * {@code "at"}. Anything missing degrades to unscored / unavailable instead of
         * throwing. Returns null only when the record has no exercise id at all.
         */
        static LoopResult fromJson(JSONObject o) {
            if (o == null) return null;
            String exerciseId = o.optString("exerciseId", "").trim();
            if (exerciseId.isEmpty()) exerciseId = o.optString("exercise", "").trim();
            if (exerciseId.isEmpty()) exerciseId = o.optString("id", "").trim();
            if (exerciseId.isEmpty()) return null;
            String domain = o.optString("domain", "");
            JSONObject rubric = o.optJSONObject("rubric");
            JSONObject src = rubric == null ? o : rubric;
            boolean hasRubric = rubric != null
                    || o.has("observation") || o.has("interpretation")
                    || o.has("falsification") || o.has("principle");
            String verdict = o.optString("dataVerdict", o.optString("verdict", ""));
            String challenge = "";
            JSONObject challengeObj = o.optJSONObject("challenge");
            if (challengeObj != null) challenge = challengeObj.optString("text", "");
            if (challenge.isEmpty()) challenge = o.optString("challenge", "");
            String unavailableReason = o.optString("challengeUnavailable", "");
            boolean unavailable = o.optBoolean("unavailable", o.optBoolean("dataUnavailable", false))
                    || !unavailableReason.isEmpty();
            long at = o.optLong("ranAt", o.optLong("assessedAt", o.optLong("at", 0L)));
            boolean passed = o.optBoolean("passed", false);
            if (hasRubric) {
                return new LoopResult(exerciseId, domain,
                        src.optInt("observation", 0), src.optInt("interpretation", 0),
                        src.optInt("falsification", 0), src.optInt("principle", 0),
                        passed, at, verdict, challenge, unavailableReason, unavailable, true);
            }
            return new LoopResult(exerciseId, domain, 0, 0, 0, 0, false, at,
                    verdict, challenge, unavailableReason, unavailable, false);
        }
    }

    /** One judged axis of the five-axis evidence profile (transform lane 1,
     * FEAT-14): cue reading, causal reasoning, data check, decision quality
     * (first attempts only) and justification. The five axes replace the
     * single mastery integer as the displayed truth — each carries its n
     * and its last-evidence date, and an axis with no evidence says so
     * ("No evidence yet") instead of showing a 0. Aggregated across
     * skills from SkillEvidenceStore.profiles: n is the count of judged
     * records for the axis, lastAt the newest of them. */
    static final class EvidenceAxis {
        final String id;
        final String label;
        int n;
        long lastAt;

        EvidenceAxis(String id, String label) {
            this.id = id == null ? "" : id;
            this.label = label == null ? "" : label;
        }

        /** "Cue reading · n=3 · last 12 Dec 2026" or "Cue reading · No evidence yet". */
        String displayLine() {
            return displayLine("No evidence yet");
        }

        /** Same line with the caller's "no evidence yet" wording (the
            localised string, when the line is shown on screen). */
        String displayLine(String noEvidenceText) {
            String none = noEvidenceText == null || noEvidenceText.isEmpty() ? "No evidence yet" : noEvidenceText;
            if (n == 0) return label + " · " + none;
            String date = lastAt > 0
                    ? java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new java.util.Date(lastAt))
                    : "date not recorded";
            return label + " · n=" + n + " · last " + date;
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("label", label);
            o.put("n", n);
            o.put("lastAt", lastAt);
            return o;
        }

        static EvidenceAxis fromJson(JSONObject o) {
            if (o == null) return null;
            EvidenceAxis axis = new EvidenceAxis(o.optString("id", ""), o.optString("label", ""));
            axis.n = Math.max(0, o.optInt("n", 0));
            axis.lastAt = Math.max(0L, o.optLong("lastAt", 0L));
            return axis.id.isEmpty() ? null : axis;
        }
    }

    /** The five axis ids and labels, in display order — the same words
        SkillEvidenceStore uses, so the debrief and the competency map
        never disagree about an axis's name. */
    static final String[][] EVIDENCE_AXES = {
            {SkillEvidenceStore.CUE_READING, "Cue reading"},
            {SkillEvidenceStore.CAUSAL_REASONING, "Causal reasoning"},
            {SkillEvidenceStore.DATA_CHECK, "Data check"},
            {SkillEvidenceStore.DECISION_QUALITY, "Decision quality · first attempt"},
            {SkillEvidenceStore.JUSTIFICATION, "Justification & communication"},
    };

    /** The learner-level five-axis profile from stored evidence: one
        EvidenceAxis per axis, aggregated across all skill profiles. An
        empty store yields five axes with n=0 — "No evidence yet" on each —
        never an invented level. Pure read (profiles() syncs the store's
        own evidence, the same call the competency map makes). */
    static List<EvidenceAxis> evidenceAxes(KeyValueStore store, JSONArray scenarios,
                                           List<String> lessonIds, long now) {
        List<EvidenceAxis> out = new ArrayList<>();
        for (String[] axis : EVIDENCE_AXES) out.add(new EvidenceAxis(axis[0], axis[1]));
        if (store == null) return out;
        List<SkillEvidenceStore.Profile> profiles;
        try {
            profiles = SkillEvidenceStore.profiles(scenarios, store, now, lessonIds);
        } catch (Exception e) {
            return out;
        }
        for (SkillEvidenceStore.Profile profile : profiles) {
            if (profile == null) continue;
            for (EvidenceAxis axis : out) {
                SkillEvidenceStore.AxisProfile p = profile.axis(axis.id);
                if (p == null) continue;
                axis.n += p.n;
                if (p.lastAt > axis.lastAt) axis.lastAt = p.lastAt;
            }
        }
        return out;
    }

    /** Display lines for the five axes, in order. */
    static List<String> evidenceAxesLines(KeyValueStore store, JSONArray scenarios,
                                          List<String> lessonIds, long now) {
        List<String> out = new ArrayList<>();
        for (EvidenceAxis axis : evidenceAxes(store, scenarios, lessonIds, now)) {
            out.add(axis.displayLine());
        }
        return out;
    }

    /** True when at least one axis has judged evidence. */
    static boolean hasEvidenceAxes(List<EvidenceAxis> axes) {
        if (axes == null) return false;
        for (EvidenceAxis axis : axes) if (axis != null && axis.n > 0) return true;
        return false;
    }

    /** What the next session should work on, stored so the session flow can read it. */
    static final class NextSessionFocus {
        final String fromSessionId;
        final long createdAt;
        /** Weakest domains first, at most {@link #FOCUS_DOMAINS}. */
        final List<String> domains = new ArrayList<>();
        /** Recommended exercise types for those domains, in order, at most 4. */
        final List<String> exerciseTypes = new ArrayList<>();
        /**
         * The concrete practice task for the next session (Lane 6 deepening 2): the
         * weakest domain turned into one job with a checkable bar. Null when the
         * session scored nothing to build a task from.
         */
        PracticeTask practiceTask;
        /**
         * What counts as improvement on the weakest domain next session (Lane 6 deepening 4):
         * reaching its pass line from where it is now. "" when nothing was scored.
         */
        String improvementBar = "";

        NextSessionFocus(String fromSessionId, long createdAt) {
            this.fromSessionId = fromSessionId == null ? "" : fromSessionId;
            this.createdAt = Math.max(0L, createdAt);
        }

        boolean isEmpty() {
            return domains.isEmpty();
        }

        /** One line per focus domain: "Falsification · 4/10 · Test the claim next". */
        List<String> lines(SessionDebrief debrief) {
            return lines(debrief, "de".equals(Locale.getDefault().getLanguage()));
        }

        List<String> lines(SessionDebrief debrief, boolean german) {
            List<String> out = new ArrayList<>();
            for (String domain : domains) {
                int d = indexOf(domain);
                String mean = d < 0 || debrief == null || debrief.domainMean[d] < 0
                        ? (german ? "nicht bewertet" : "not scored")
                        : ((int) Math.round(debrief.domainMean[d])) + "/10";
                out.add(labelFor(d, german) + " · " + mean + " · " + nextVerb(d, german));
                // Lane 6 deepening 5: the line quotes what the score means on this axis —
                // the rewritten rubric descriptor for the domain's mean band — so the
                // debrief says what the number means instead of leaving it bare. The
                // domain line itself is unchanged (callers pin its exact shape).
                if (d >= 0 && debrief != null && debrief.domainMean[d] >= 0) {
                    out.add(labelFor(d, german) + " " + mean
                            + (german ? " bedeutet: " : " means: ")
                            + FeedbackRubricDescriptors.describe(domain,
                                    (int) Math.round(debrief.domainMean[d]), german));
                }
            }
            // Lane 6 deepening 4: what would count as improvement, named before the task —
            // the task stays the last line of the focus.
            if (improvementBar != null && !improvementBar.isEmpty()) {
                out.add(improvementBar);
            }
            // Lane 6 deepening 2: the debrief ends with the concrete practice task.
            if (practiceTask != null) {
                out.add((german ? "Übungsaufgabe: " : "Practice task: ") + practiceTask.line());
            }
            return out;
        }

        private static String nextVerb(int d, boolean german) {
            if (german) {
                switch (d) {
                    case 0: return "Nächstes Mal genauer hinsehen";
                    case 1: return "Nächstes Mal das Warum erklären";
                    case 2: return "Nächstes Mal die Aussage testen";
                    default: return "Nächstes Mal das Prinzip wiederholen";
                }
            }
            switch (d) {
                case 0: return "Watch closer next";
                case 1: return "Explain the why next";
                case 2: return "Test the claim next";
                default: return "Revisit the principle next";
            }
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("fromSession", fromSessionId);
            o.put("createdAt", createdAt);
            o.put("domains", new JSONArray(domains));
            o.put("types", new JSONArray(exerciseTypes));
            if (practiceTask != null) o.put("practiceTask", practiceTask.toJson());
            if (improvementBar != null && !improvementBar.isEmpty()) o.put("improvementBar", improvementBar);
            return o;
        }

        /** Never throws; null when there is no usable focus in the JSON. */
        static NextSessionFocus fromJson(JSONObject o) {
            if (o == null) return null;
            try {
                NextSessionFocus f = new NextSessionFocus(o.optString("fromSession", ""),
                        o.optLong("createdAt", 0L));
                JSONArray domains = o.optJSONArray("domains");
                for (int i = 0; domains != null && i < domains.length(); i++) {
                    String d = normaliseDomain(domains.optString(i, ""));
                    if (!d.isEmpty() && !f.domains.contains(d)) f.domains.add(d);
                }
                JSONArray types = o.optJSONArray("types");
                for (int i = 0; types != null && i < types.length()
                        && f.exerciseTypes.size() < MAX_EXERCISE_TYPES; i++) {
                    String t = types.optString(i, "").trim();
                    if (!t.isEmpty() && !f.exerciseTypes.contains(t)) f.exerciseTypes.add(t);
                }
                f.practiceTask = PracticeTask.fromJson(o.optJSONObject("practiceTask"));
                f.improvementBar = o.optString("improvementBar", "");
                return f.domains.isEmpty() ? null : f;
            } catch (Exception e) {
                return null;
            }
        }
    }

    final String sessionId;
    final long finishedAt;
    /** Exercise ids in the order they were done. */
    final List<String> exerciseIds = new ArrayList<>();
    /** Exercises per primary domain, same order as {@link #DOMAINS}. */
    final int[] exercisesByDomain = new int[DOMAINS.length];
    /** Mean rubric score per domain, -1 when the session has no rubric results. */
    final double[] domainMean = new double[DOMAINS.length];
    /** Rubric results aggregated; exercises without scores are not in this count. */
    int rubricResults;
    int exercises;
    int dataConfirmed;
    int dataChallenged;
    int dataUnavailable;
    /** Challenge texts issued this session, in order, capped in display only. */
    final List<String> challenges = new ArrayList<>();
    final NextSessionFocus focus;
    /** The five-axis evidence profile attached at close time (FEAT-14):
        the displayed truth for this debrief, not a single mastery number.
        Empty when the debrief was built without evidence axes. */
    final List<EvidenceAxis> evidenceAxes = new ArrayList<>();

    /** Attaches the five-axis profile built from stored evidence, for
        chaining after build(). Returns this debrief. */
    SessionDebrief attachEvidenceAxes(List<EvidenceAxis> axes) {
        evidenceAxes.clear();
        if (axes != null) for (EvidenceAxis axis : axes) if (axis != null) evidenceAxes.add(axis);
        return this;
    }

    private SessionDebrief(String sessionId, long finishedAt, NextSessionFocus focus) {
        this.sessionId = sessionId == null ? "" : sessionId;
        this.finishedAt = Math.max(0L, finishedAt);
        Arrays.fill(domainMean, -1);
        this.focus = focus;
    }

    /**
     * Aggregates one finished session. {@code previous} is the immediately previous debrief
     * (or null); it is used only for the per-domain deltas, never for the means. Never throws.
     */
    static SessionDebrief build(String sessionId, List<LoopResult> results,
                                SessionDebrief previous, long finishedAt) {
        List<LoopResult> in = results == null ? new ArrayList<LoopResult>() : results;
        SessionDebrief out = new SessionDebrief(sessionId, finishedAt, null);
        double[] sums = new double[DOMAINS.length];
        Set<String> seen = new HashSet<>();
        for (LoopResult r : in) {
            if (r == null) continue;
            out.exercises++;
            if (!r.exerciseId.isEmpty() && seen.add(r.exerciseId)) out.exerciseIds.add(r.exerciseId);
            int d = indexOf(r.domain);
            if (d >= 0) out.exercisesByDomain[d]++;
            if (r.hasRubric) {
                out.rubricResults++;
                for (int i = 0; i < DOMAINS.length; i++) sums[i] += r.score(i);
            }
            if ("confirmed".equals(r.dataVerdict)) out.dataConfirmed++;
            else if ("challenged".equals(r.dataVerdict)) out.dataChallenged++;
            else out.dataUnavailable++;
            if (!r.challenge.isEmpty() && !out.challenges.contains(r.challenge)) {
                out.challenges.add(r.challenge);
            }
        }
        if (out.rubricResults > 0) {
            for (int i = 0; i < DOMAINS.length; i++) out.domainMean[i] = sums[i] / out.rubricResults;
        }
        NextSessionFocus focus = buildFocus(out, previous, finishedAt);
        return new SessionDebrief(out, focus);
    }

    private SessionDebrief(SessionDebrief built, NextSessionFocus focus) {
        this.sessionId = built.sessionId;
        this.finishedAt = built.finishedAt;
        this.exerciseIds.addAll(built.exerciseIds);
        System.arraycopy(built.exercisesByDomain, 0, this.exercisesByDomain, 0, DOMAINS.length);
        System.arraycopy(built.domainMean, 0, this.domainMean, 0, DOMAINS.length);
        this.rubricResults = built.rubricResults;
        this.exercises = built.exercises;
        this.dataConfirmed = built.dataConfirmed;
        this.dataChallenged = built.dataChallenged;
        this.dataUnavailable = built.dataUnavailable;
        this.challenges.addAll(built.challenges);
        this.evidenceAxes.addAll(built.evidenceAxes);
        this.focus = focus;
    }

    boolean hasRubric() {
        return rubricResults > 0;
    }

    /** Whole-session mean across the four domains, -1 when the session has no rubric results. */
    double overallMean() {
        if (!hasRubric()) return -1;
        double sum = 0;
        for (double m : domainMean) sum += m;
        return sum / DOMAINS.length;
    }

    /** Whole-session score 0-10, -1 when the session has no rubric results. */
    int overallScore() {
        double mean = overallMean();
        return mean < 0 ? -1 : (int) Math.round(mean);
    }

    /** Per-domain delta vs the previous debrief, null when there is no previous session to compare. */
    double[] deltaVs(SessionDebrief previous) {
        if (previous == null || !hasRubric() || !previous.hasRubric()) return null;
        double[] delta = new double[DOMAINS.length];
        for (int i = 0; i < DOMAINS.length; i++) delta[i] = domainMean[i] - previous.domainMean[i];
        return delta;
    }

    /** "improved", "declined", "steady", or "first session" when there is nothing to compare. */
    static String trend(double delta, boolean hasPrevious) {
        if (!hasPrevious) return "first session";
        if (delta >= CHANGE_THRESHOLD) return "improved";
        if (delta <= -CHANGE_THRESHOLD) return "declined";
        return "steady";
    }

    /**
     * Domain indices weakest first. Ties break towards the domain that fell furthest vs the
     * previous session, then towards the fixed domain order. Empty when nothing was scored.
     */
    int[] weakestDomains(SessionDebrief previous) {
        if (!hasRubric()) return new int[0];
        double[] delta = deltaVs(previous);
        Integer[] order = {0, 1, 2, 3};
        Arrays.sort(order, (a, b) -> {
            int byMean = Double.compare(domainMean[a], domainMean[b]);
            if (byMean != 0) return byMean;
            double da = delta == null ? 0 : delta[a];
            double db = delta == null ? 0 : delta[b];
            int byDelta = Double.compare(da, db);
            if (byDelta != 0) return byDelta;
            return Integer.compare(a, b);
        });
        int[] out = new int[order.length];
        for (int i = 0; i < order.length; i++) out[i] = order[i];
        return out;
    }

    /** "Session 7/10 · 4 exercises" or, with no scores, "No rubric scores · 4 exercises". */
    String headline() {
        if (!hasRubric()) return "No rubric scores · " + exercises + (exercises == 1 ? " exercise" : " exercises");
        return "Session " + overallScore() + "/10 · " + exercises + (exercises == 1 ? " exercise" : " exercises");
    }

    /** One line: "Falsification 4/10 · -1 vs last session" (or "· same as last session" / "· first session"). */
    String domainLine(int domainIndex, SessionDebrief previous) {
        if (domainIndex < 0 || domainIndex >= DOMAINS.length) return "";
        String score = domainMean[domainIndex] < 0 ? "not scored"
                : ((int) Math.round(domainMean[domainIndex])) + "/10";
        String line = SHORT_LABELS[domainIndex] + " " + score;
        double[] delta = deltaVs(previous);
        if (delta == null) return line + " · first session";
        int d = (int) Math.round(delta[domainIndex]);
        if (d > 0) return line + " · +" + d + " vs last session";
        if (d < 0) return line + " · " + d + " vs last session";
        return line + " · same as last session";
    }

    /** One line: "Data · 2 confirmed · 1 challenged · 1 unavailable". */
    String verdictLine() {
        return "Data · " + dataConfirmed + " confirmed · " + dataChallenged + " challenged · "
                + dataUnavailable + " unavailable";
    }

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("v", 1);
        o.put("sessionId", sessionId);
        o.put("finishedAt", finishedAt);
        o.put("exercises", new JSONArray(exerciseIds));
        o.put("exercisesDone", exercises);
        JSONObject means = new JSONObject();
        for (int i = 0; i < DOMAINS.length; i++) {
            means.put(DOMAINS[i], domainMean[i] < 0 ? JSONObject.NULL
                    : Math.round(domainMean[i] * 10) / 10.0);
        }
        o.put("means", means);
        o.put("rubricResults", rubricResults);
        o.put("confirmed", dataConfirmed);
        o.put("challenged", dataChallenged);
        o.put("unavailable", dataUnavailable);
        o.put("challenges", new JSONArray(challenges));
        if (!evidenceAxes.isEmpty()) {
            JSONArray axes = new JSONArray();
            for (EvidenceAxis axis : evidenceAxes) axes.put(axis.toJson());
            o.put("evidenceAxes", axes);
        }
        if (focus != null && !focus.isEmpty()) o.put("focus", focus.toJson());
        return o;
    }

    /** Never throws; null when the JSON has no usable session id. */
    static SessionDebrief fromJson(JSONObject o) {
        if (o == null) return null;
        try {
            String sessionId = o.optString("sessionId", "").trim();
            if (sessionId.isEmpty()) return null;
            NextSessionFocus focus = NextSessionFocus.fromJson(o.optJSONObject("focus"));
            SessionDebrief out = new SessionDebrief(sessionId, o.optLong("finishedAt", 0L), focus);
            JSONArray exercises = o.optJSONArray("exercises");
            for (int i = 0; exercises != null && i < exercises.length(); i++) {
                String id = exercises.optString(i, "").trim();
                if (!id.isEmpty()) out.exerciseIds.add(id);
            }
            out.exercises = Math.max(out.exerciseIds.size(), o.optInt("exercisesDone", out.exerciseIds.size()));
            JSONObject means = o.optJSONObject("means");
            for (int i = 0; i < DOMAINS.length; i++) {
                if (means != null && !means.isNull(DOMAINS[i])) {
                    out.domainMean[i] = Math.max(0, Math.min(10, means.optDouble(DOMAINS[i], -1)));
                }
            }
            out.rubricResults = Math.max(0, o.optInt("rubricResults", 0));
            if (out.rubricResults > 0) {
                for (int i = 0; i < DOMAINS.length; i++) {
                    if (out.domainMean[i] < 0) out.domainMean[i] = 0;
                }
            }
            out.dataConfirmed = Math.max(0, o.optInt("confirmed", 0));
            out.dataChallenged = Math.max(0, o.optInt("challenged", 0));
            out.dataUnavailable = Math.max(0, o.optInt("unavailable", 0));
            JSONArray challenges = o.optJSONArray("challenges");
            for (int i = 0; challenges != null && i < challenges.length(); i++) {
                String c = challenges.optString(i, "").trim();
                if (!c.isEmpty()) out.challenges.add(c);
            }
            JSONArray axes = o.optJSONArray("evidenceAxes");
            for (int i = 0; axes != null && i < axes.length(); i++) {
                EvidenceAxis axis = EvidenceAxis.fromJson(axes.optJSONObject(i));
                if (axis != null) out.evidenceAxes.add(axis);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** Never throws; null when the stored text is not a debrief. */
    static SessionDebrief fromJson(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return fromJson(new JSONObject(raw));
        } catch (Exception e) {
            return null;
        }
    }

    // ---- Portfolio recording + next-session handoff ----

    /**
     * Records this debrief in the portfolio (newest last, capped at {@link #MAX_DEBRIEFS})
     * and stores its focus as the next session's focus. A debrief with no focus leaves a
     * previously stored focus in place. Returns the debrief, for chaining.
     */
    static SessionDebrief record(PracticalPortfolio portfolio, SessionDebrief debrief) {
        if (portfolio == null || debrief == null) return debrief;
        while (portfolio.debriefs.size() >= MAX_DEBRIEFS) portfolio.debriefs.remove(0);
        portfolio.debriefs.add(debrief);
        if (debrief.focus != null && !debrief.focus.isEmpty()) portfolio.nextFocus = debrief.focus;
        return debrief;
    }

    /** Full close-session step: build the debrief from this session's results, record it, save. */
    static SessionDebrief closeSession(KeyValueStore store, String sessionId,
                                       List<LoopResult> results, long finishedAt) {
        if (store == null) return build(sessionId, results, null, finishedAt);
        PracticalPortfolioStore portfolioStore = new PracticalPortfolioStore(store);
        PracticalPortfolio portfolio = portfolioStore.load();
        SessionDebrief debrief = build(sessionId, results, portfolio.latestDebrief(), finishedAt);
        record(portfolio, debrief);
        portfolioStore.save(portfolio);
        return debrief;
    }

    /**
     * Collects this session's results from the records Lane C wrote, for the given exercise
     * ids, in session order. Per exercise the latest portfolio {@code "rubric"} record wins;
     * when there is none, the latest {@code practice.submissions.<exerciseId>} entry is
     * mapped back to loop axes; when there is neither, the exercise is listed as unscored
     * (ran, nothing recorded) rather than invented as a 0. Pass {@code sessionStartedAt}
     * to ignore records older than the session: a stale record from an earlier session must
     * never count as this session's score. Never throws; a missing store reads as no records.
     */
    static List<LoopResult> collect(KeyValueStore store, List<String> exerciseIds) {
        return collectSince(store, exerciseIds, 0L);
    }

    static List<LoopResult> collectSince(KeyValueStore store, List<String> exerciseIds,
                                         long sessionStartedAt) {
        List<LoopResult> out = new ArrayList<>();
        if (exerciseIds == null) return out;
        PracticalPortfolio portfolio = store == null ? new PracticalPortfolio()
                : new PracticalPortfolioStore(store).load();
        for (String id : exerciseIds) {
            if (id == null || id.trim().isEmpty()) continue;
            LoopResult result = latestRubricRecord(portfolio, id.trim(), sessionStartedAt);
            if (result == null && store != null) {
                result = latestSubmission(store, id.trim(), sessionStartedAt);
            }
            out.add(result == null
                    ? LoopResult.unscored(id.trim(), "", "unavailable", "", true) : result);
        }
        return out;
    }

    /** Latest portfolio rubric record for the exercise at or after {@code sinceAt}, or null. */
    private static LoopResult latestRubricRecord(PracticalPortfolio portfolio, String exerciseId,
                                                 long sinceAt) {
        LoopResult found = null;
        for (PracticalPortfolio.RubricExercise e : portfolio.rubricExercises) {
            if (e == null || !exerciseId.equals(e.exerciseId)) continue;
            if (e.at < sessionStartedAt(sinceAt)) continue;
            LoopResult r = LoopResult.fromRubricExercise(e);
            if (r != null) found = r;
        }
        return found;
    }

    /** Latest submission for the exercise at or after {@code sinceAt}, mapped back, or null. */
    private static LoopResult latestSubmission(KeyValueStore store, String exerciseId, long sinceAt) {
        try {
            JSONArray attempts = new JSONArray(store.get("practice.submissions." + exerciseId, "[]"));
            for (int i = attempts.length() - 1; i >= 0; i--) {
                JSONObject submission = attempts.optJSONObject(i);
                if (submission == null) continue;
                if (submission.optLong("assessedAt", 0L) < sessionStartedAt(sinceAt)) continue;
                LoopResult r = LoopResult.fromSubmission(submission, exerciseId);
                if (r != null) return r;
            }
        } catch (Exception e) {
            return null;
        }
        return null;
    }

    private static long sessionStartedAt(long sinceAt) {
        return Math.max(0L, sinceAt);
    }

    /**
     * Builds the debrief from the stored records (no in-memory results needed). The session
     * flow calls this at the end of the session with the exercise ids it ran and the time
     * the session started, so only this session's records count.
     */
    static SessionDebrief buildFromStore(KeyValueStore store, String sessionId,
                                         List<String> exerciseIds, long sessionStartedAt,
                                         long finishedAt) {
        PracticalPortfolio portfolio = store == null ? new PracticalPortfolio()
                : new PracticalPortfolioStore(store).load();
        return build(sessionId, collectSince(store, exerciseIds, sessionStartedAt),
                portfolio.latestDebrief(), finishedAt);
    }

    /** Full close-session step from stored records: collect, build, record, save. */
    static SessionDebrief closeSessionFromStore(KeyValueStore store, String sessionId,
                                                List<String> exerciseIds, long sessionStartedAt,
                                                long finishedAt) {
        if (store == null) return build(sessionId, new ArrayList<LoopResult>(), null, finishedAt);
        PracticalPortfolioStore portfolioStore = new PracticalPortfolioStore(store);
        PracticalPortfolio portfolio = portfolioStore.load();
        SessionDebrief debrief = build(sessionId,
                collectSince(store, exerciseIds, sessionStartedAt),
                portfolio.latestDebrief(), finishedAt);
        record(portfolio, debrief);
        portfolioStore.save(portfolio);
        return debrief;
    }

    /** History for comparison, newest last; a copy, never the stored list. */
    static List<SessionDebrief> history(KeyValueStore store) {
        if (store == null) return new ArrayList<>();
        return new ArrayList<>(new PracticalPortfolioStore(store).load().debriefs);
    }

    /**
     * Selector the daily-session builder calls: the stored next-session focus, or null when
     * no session has produced one yet. Read it before building the next session and use
     * {@code focus.domains} (weakest first) and {@code focus.exerciseTypes} to pick exercises.
     */
    static NextSessionFocus nextFocus(KeyValueStore store) {
        if (store == null) return null;
        return new PracticalPortfolioStore(store).load().nextFocus;
    }

    static int indexOf(String domain) {
        String d = normaliseDomain(domain);
        for (int i = 0; i < DOMAINS.length; i++) if (DOMAINS[i].equals(d)) return i;
        return -1;
    }

    static String label(int domainIndex) {
        return labelFor(domainIndex, false);
    }

    static String labelFor(int domainIndex, boolean german) {
        if (domainIndex < 0 || domainIndex >= DOMAINS.length) return "";
        return (german ? SHORT_LABELS_DE : SHORT_LABELS)[domainIndex];
    }

    static String domainName(int domainIndex) {
        if (domainIndex < 0 || domainIndex >= DOMAINS.length) return "";
        return DOMAINS[domainIndex];
    }

    static int clamp(int value) {
        return Math.max(0, Math.min(10, value));
    }

    static String normaliseDomain(String domain) {
        if (domain == null) return "";
        String d = domain.trim().toLowerCase(Locale.ROOT);
        for (String known : DOMAINS) if (known.equals(d)) return d;
        return "";
    }

    /**
     * Lane A verdicts map onto the debrief's three-way count: SUPPORTS -&gt; confirmed,
     * CONTRADICTS -&gt; challenged, INCONCLUSIVE / TOO_THIN -&gt; unavailable (the log did
     * not settle the reading, or was too thin to check it). The plain words "confirmed",
     * "challenged", "supported", "contradicted" map the same way.
     */
    static String normaliseVerdict(String verdict) {
        if (verdict == null) return "unavailable";
        String v = verdict.trim().toLowerCase(Locale.ROOT);
        if ("confirmed".equals(v) || "supports".equals(v) || "supported".equals(v)
                || "matches".equals(v)) return "confirmed";
        if ("challenged".equals(v) || "contradicts".equals(v) || "contradicted".equals(v)
                || "refuted".equals(v) || "disputed".equals(v)) return "challenged";
        return "unavailable";
    }

    /** Focus for one debrief: its two weakest domains with their recommended exercise types. */
    private static NextSessionFocus buildFocus(SessionDebrief debrief, SessionDebrief previous,
                                               long finishedAt) {
        NextSessionFocus focus = new NextSessionFocus(debrief.sessionId, finishedAt);
        for (int d : debrief.weakestDomains(previous)) {
            if (focus.domains.size() >= FOCUS_DOMAINS) break;
            focus.domains.add(DOMAINS[d]);
            for (String type : EXERCISE_TYPES[d]) {
                if (focus.exerciseTypes.size() < MAX_EXERCISE_TYPES
                        && !focus.exerciseTypes.contains(type)) {
                    focus.exerciseTypes.add(type);
                }
            }
        }
        // Lane 6 deepening 2: the debrief ends with one concrete practice task for the
        // next session — the weakest domain, with a checkable bar — stored on the focus
        // so the session flow reads it with the domains.
        if (!focus.domains.isEmpty()) {
            int weakest = indexOf(focus.domains.get(0));
            focus.improvementBar = improvementBarFor(weakest,
                    weakest >= 0 ? debrief.domainMean[weakest] : -1,
                    "de".equals(Locale.getDefault().getLanguage()));
            // Lane 6 deepening 4: the same domain weakest again last session earns the
            // harder job. The debrief only knows "weakest again", so it passes 2 as the
            // repeat signal, not a counted streak.
            boolean weakestAgain = previous != null && previous.focus != null
                    && !previous.focus.domains.isEmpty()
                    && previous.focus.domains.get(0).equals(focus.domains.get(0));
            focus.practiceTask = PracticeTask.fromDebrief(focus.domains.get(0),
                    focus.exerciseTypes.isEmpty() ? null : focus.exerciseTypes.get(0),
                    debrief.sessionId, weakestAgain ? 2 : 1);
        } else if (debrief.exercises > 0) {
            // Lane 6 deepening 5: exercises ran but none was scored, so there is no
            // weakest domain to build a task from — the debrief still ends with a task
            // (write the session down), not a dead end. A session with no exercises at
            // all keeps no task: there is nothing to write about.
            focus.practiceTask = PracticeTask.fromUnscoredDebrief(debrief.sessionId);
        }
        return focus;
    }

    /**
     * What counts as improvement on one domain next session (Lane 6 deepening 4): reaching
     * its pass line — 7/10 for observation and interpretation, 6/10 for falsification and
     * principle, the {@link FeedbackRubric.RubricResult#passed()} lines — from where it is
     * now. A domain already above its line counts as improvement by staying there. Empty
     * when the domain was not scored.
     */
    static String improvementBarFor(int domainIndex, double mean) {
        return improvementBarFor(domainIndex, mean, false);
    }

    static String improvementBarFor(int domainIndex, double mean, boolean german) {
        if (domainIndex < 0 || domainIndex >= DOMAINS.length || mean < 0) return "";
        int target = (domainIndex == 2 || domainIndex == 3) ? 6 : 7;
        int was = (int) Math.round(mean);
        String what = labelFor(domainIndex, german);
        if (german) {
            if (was >= target) {
                return "Verbesserung zählt, wenn " + what + " nächste Einheit über " + target
                        + "/10 bleibt (war " + was + "/10).";
            }
            return "Verbesserung zählt, wenn " + what + " nächste Einheit " + target
                    + "/10 erreicht (war " + was + "/10).";
        }
        if (was >= target) {
            return "Improvement counts when " + what + " stays above " + target
                    + "/10 next session (was " + was + "/10).";
        }
        return "Improvement counts when " + what + " reaches " + target
                + "/10 next session (was " + was + "/10).";
    }
}
