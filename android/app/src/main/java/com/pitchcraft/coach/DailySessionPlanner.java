package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* Daily session planner (transform lane 1, flagship, Dec 2026). The daily
   session as one connected loop — Heute → session → study → decide →
   debrief → tomorrow — built by one weighted pick, not by the first lesson
   in authored order.

   Five weighted inputs on DailySession's value densities (stated estimates
   of skill-gain-per-minute from a simulation, DailySession.java — estimates,
   not measured gains): weakness (the triangulated weakest theme,
   DiagnosisLoop, graded by evidence level), SRS-due (LessonReview due
   dates, urgency growing with overdue days), weekly (ids derived from the
   diagnosis/debrief themes), interest (themes the learner follows,
   InterestStore), recent (an item attempted in the last day is
   down-weighted, so the day never repeats itself). The debrief's tomorrow
   focus arrives as a CoachFeedbackPolicy and is a weighted input too.

   Bonus arithmetic (engine lane, 12 Dec 2026): bonuses are TOTAL gains,
   cost-scaled into densities as bonus/cost, and stacked positive bonuses
   are capped. Before this, flat bonuses were added to per-minute densities
   without cost scaling, so the same weakness bonus was worth ~7x as much
   total gain on a lesson as on a 1-minute retrieval, stacked bonuses summed
   unbounded, and W_WEAKNESS equalled VALUE_DUE — weakness did outrank a
   just-due recall, contrary to the old comment. Now the most-faded due
   recall (lowest predicted R, LessonReview.dueLessons order) is protected:
   it is reserved as the first pick whenever one fits and is not deferred,
   so no bonus stack can displace it. That protection, not a density
   comparison, is what "due recall first" means here.

   Phase budgets scale to the session length: 15 / 25 / 35 minutes
   (SHORT / STANDARD / DEEP). Each tier splits into review / study /
   decide phases (30 / 40 / 30 of the budget); an item only enters when
   its phase still has minutes, except the progression guard — a plan
   with no lesson never moves the curriculum, so the weakest-track lesson
   is appended as a stretch item, the same guard the planner keeps.

   Planning is a pure read: it never writes to the store, so calling
   plan() twice returns the same plan, and a learner adjustment that
   re-plans (CoachFeedbackPolicy.replan) changes only the plan, never
   stored evidence. Every picked item carries a why-line naming the
   weight that put it there, so the session can say why it is today's
   session instead of presenting an unexplained list. */
final class DailySessionPlanner {

    /** Session lengths, in minutes: short / standard / deep. */
    static final int TIER_SHORT_MIN = 15;
    static final int TIER_STANDARD_MIN = 25;
    static final int TIER_DEEP_MIN = 35;

    static final String TIER_SHORT = "short";
    static final String TIER_STANDARD = "standard";
    static final String TIER_DEEP = "deep";

    /** Phase shares of the budget: review 30 / study 40 / decide 30. */
    static final double SHARE_REVIEW = 0.30;
    static final double SHARE_STUDY = 0.40;
    static final double SHARE_DECIDE = 0.30;

    /**
     * Bonus weights as TOTAL gain (density x minutes), converted to a density
     * by dividing by the item's minute cost — see {@link #effectiveDensity}.
     * Weakness is graded by evidence: a triangulated DIAGNOSIS earns the full
     * bonus, a single-surface HINT half. These are stated estimates in the
     * same units as DailySession's densities, not measured gains.
     */
    static final double W_WEAKNESS_DIAGNOSIS_TOTAL = 0.036;
    static final double W_WEAKNESS_HINT_TOTAL = 0.018;
    static final double W_WEEKLY_TOTAL = 0.012;
    static final double W_INTEREST_TOTAL = 0.012;
    /** A same-day repeat is practice, not a first attempt — down-weighted (total, cost-scaled). */
    static final double W_RECENT_PENALTY_TOTAL = -0.018;
    /** Stacked positive bonuses never exceed this total, however many inputs fire. */
    static final double MAX_STACKED_BONUS_TOTAL = 0.040;
    /**
     * DebriefPolicy bonuses were authored as density shifts; they are read as
     * totals over this reference length so they cost-scale like every other
     * bonus instead of silently multiplying with item length.
     */
    static final double POLICY_BONUS_REFERENCE_MIN = 4.0;
    /** Evidence levels for weak themes: 1 = HINT (one surface), 2 = DIAGNOSIS (triangulated). */
    static final int EVIDENCE_HINT = 1;
    static final int EVIDENCE_DIAGNOSIS = 2;
    /** Mission slot value: below just-due recall (0.006) and weakest-track
        lesson (0.009), above a decision scenario (0.004). Starting value,
        labelled as such; calibration is the G1 lane's job. */
    static final double VALUE_MISSION = 0.0055;
    /** Tactics slot: same starting value as the mission slot (calibration is the G1 lane's job). */
    static final double VALUE_TACTICS = 0.0055;
    static final int TACTICS_MIN = 8;
    /** Overdue days add to a due recall's value, capped like DailySession. */
    static final double W_DUE_OVERDUE_PER_DAY = 0.002;    static final double W_DUE_OVERDUE_CAP = 0.03;

    /** "Recent" means attempted inside this window. */
    static final long RECENT_WINDOW_MS = 24L * 60 * 60 * 1000;

    /** The debrief itself (2 min, credited by DailySessionStore) sits
        outside the plan's budget, like the store's DEBRIEF_MINUTES. */

    static final class PhaseBudget {
        final int totalMin;
        final int reviewMin;
        final int studyMin;
        final int decideMin;

        PhaseBudget(int totalMin, int reviewMin, int studyMin, int decideMin) {
            this.totalMin = totalMin;
            this.reviewMin = reviewMin;
            this.studyMin = studyMin;
            this.decideMin = decideMin;
        }

        /** Phase minutes for a budget, rounded so the phases sum to it. */
        static PhaseBudget forBudget(int budgetMin) {
            int total = Math.max(5, Math.min(120, budgetMin));
            int review = (int) Math.round(total * SHARE_REVIEW);
            int study = (int) Math.round(total * SHARE_STUDY);
            int decide = total - review - study;
            if (decide < 0) decide = 0;
            return new PhaseBudget(total, review, study, decide);
        }
        int forKind(String kind) {
            if (DailySession.KIND_DUE.equals(kind) || DailySession.KIND_RETRIEVAL.equals(kind)) return reviewMin;
            if (DailySession.KIND_LESSON.equals(kind)) return studyMin;
            if (DailySession.KIND_DECISION.equals(kind)) return decideMin;
            // Mission slot (W6) shares the decide phase: it can never take
            // review minutes from due recall.
            if (DailySession.KIND_MISSION.equals(kind)) return decideMin;
            if (DailySession.KIND_TACTICS.equals(kind)) return decideMin;
            return 0;
        }
    }

    /** Tier for a budget: 15 or under is short, 25 or under standard, above is deep. */
    static String tierFor(int budgetMin) {
        if (budgetMin <= TIER_SHORT_MIN) return TIER_SHORT;
        if (budgetMin <= TIER_STANDARD_MIN) return TIER_STANDARD;
        return TIER_DEEP;
    }

    /** The five weighted inputs. Every field is optional: an empty list or
        set means that weight simply does not fire. */
    static final class Inputs {
        /** Weakest themes first (DiagnosisLoop theme names, canonicalised). */
        List<String> weakThemes = new ArrayList<>();
        /**
         * Evidence level per weak theme (EVIDENCE_HINT / EVIDENCE_DIAGNOSIS).
         * A theme listed without a level is treated as a HINT — the weaker
         * claim — never silently upgraded to a diagnosis.
         */
        Map<String, Integer> weakThemeEvidence = new LinkedHashMap<>();
        /** Lesson/scenario ids the weekly plan names. */
        Set<String> weeklyFocusIds = new HashSet<>();
        /** Lesson/scenario ids the learner picked as interests. */
        Set<String> interestIds = new HashSet<>();
        long recentWindowMs = RECENT_WINDOW_MS;

        /** Today's mission (MissionScheduler), or null. Null = exact prior
            behaviour: no mission candidate is ever considered. */
        MissionScheduler.Mission mission;

        /** The adult game-model tactics slot. Youth sessions turn it off. Default on. */
        boolean tacticsOn = true;

        Inputs tactics(boolean on) {
            this.tacticsOn = on;
            return this;
        }

        Inputs mission(MissionScheduler.Mission mission) {
            this.mission = mission;
            return this;
        }

        Inputs weakThemes(List<String> themes) {
            this.weakThemes = themes == null ? new ArrayList<String>() : new ArrayList<>(themes);
            return this;
        }

        Inputs weakThemeEvidence(Map<String, Integer> evidence) {
            this.weakThemeEvidence = evidence == null
                    ? new LinkedHashMap<String, Integer>() : new LinkedHashMap<>(evidence);
            return this;
        }

        Inputs weeklyFocusIds(Set<String> ids) {
            this.weeklyFocusIds = ids == null ? new HashSet<String>() : new HashSet<>(ids);
            return this;
        }

        Inputs interestIds(Set<String> ids) {
            this.interestIds = ids == null ? new HashSet<String>() : new HashSet<>(ids);
            return this;
        }
    }

    /** One planned session: the items, their phase budgets, and one
        why-line per item, in item order. */
    static final class Plan {
        final List<DailySession.Item> items = new ArrayList<>();
        final List<String> whyLines = new ArrayList<>();
        int budgetMin;
        String tier = TIER_SHORT;
        PhaseBudget phases;

        double totalMinutes() {
            return DailySession.totalMinutes(items);
        }

        String summaryLine() {
            return DailySession.summaryLine(items);
        }
    }

    private DailySessionPlanner() {
    }

    /** Plans with the stored budget and no policy or weighted inputs. */
    static Plan plan(KeyValueStore store, JSONArray tracks, JSONObject lessons,
                     JSONArray scenarios, long nowMs) {
        return plan(store, tracks, lessons, scenarios, nowMs, null, new Inputs());
    }

    /** Plans with the debrief's tomorrow focus as a weighted input. */
    static Plan plan(KeyValueStore store, JSONArray tracks, JSONObject lessons,
                     JSONArray scenarios, long nowMs, CoachFeedbackPolicy policy) {
        return plan(store, tracks, lessons, scenarios, nowMs, policy, new Inputs());
    }

    /** Full plan: five weighted inputs plus the debrief policy. Pure read. */
    static Plan plan(KeyValueStore store, JSONArray tracks, JSONObject lessons,
                     JSONArray scenarios, long nowMs, CoachFeedbackPolicy policy,
                     Inputs inputs) {
        Plan out = new Plan();
        if (inputs == null) inputs = new Inputs();
        out.budgetMin = DailySession.budgetMin(store);
        out.tier = tierFor(out.budgetMin);
        out.phases = PhaseBudget.forBudget(out.budgetMin);
        if (store == null || tracks == null || lessons == null) return out;
        List<String> ids = DailySession.lessonIdsInOrder(tracks);
        if (ids.isEmpty()) return out;
        DebriefPolicy.Policy debriefPolicy = policy == null ? null : policy.toDebriefPolicy();
        String today = DailySessionStore.dateString(nowMs);
        DecisionEngine engine = null;
        if (scenarios != null) {
            try {
                engine = new DecisionEngine(scenarios, store);
            } catch (Exception ignored) {
                engine = null;
            }
        }
        Map<String, Double> phaseUsed = new LinkedHashMap<>();
        phaseUsed.put(DailySession.KIND_DUE, 0.0);
        phaseUsed.put(DailySession.KIND_LESSON, 0.0);
        phaseUsed.put(DailySession.KIND_DECISION, 0.0);
        Set<String> usedLessons = new HashSet<>();
        Set<String> usedScenarios = new HashSet<>();
        boolean missionUsed = false;
        boolean tacticsUsed = false;
        double used = 0;
        boolean firstPick = true;
        while (used < out.budgetMin) {
            Candidate best = null;
            Candidate protectedDue = null;
            // Due recall: lowest predicted R first (LessonReview order).
            // Value grows with overdue time; the first pick is protected.
            for (String id : LessonReview.dueLessons(ids, store, nowMs)) {
                if (usedLessons.contains(id)) continue;
                if (debriefPolicy != null && debriefPolicy.suppresses(id, "", today)) continue;
                Candidate c = candidate(DailySession.KIND_DUE, id, "",
                        DailySession.lessonTitle(tracks, lessons, id), DailySession.MIN_DUE_RECALL);
                c.value = effectiveDensity(dueValue(store, id, nowMs), c.item.estMinutes,
                        totalBonus(inputs, debriefPolicy, id, "", lessonTheme(tracks, id),
                                store, nowMs, today));
                c.why = whyFor(c, inputs, debriefPolicy, id, "", today, nowMs, store,
                        lessonTheme(tracks, id));
                if (fits(out.phases, phaseUsed, c, used, out.budgetMin)) {
                    best = better(best, c);
                    // dueLessons is lowest-predicted-R first: this candidate is
                    // the most-faded due recall, protected on the first pick.
                    protectedDue = c;
                }
                break; // only the first due lesson is a candidate each round
            }
            // Retrieval: weakest stored quiz ratio first (LearnRetrieval.pick).
            for (LearnRetrieval.Pick pick : LearnRetrieval.pick(ids, lessons, store, 3, 0)) {
                if (usedLessons.contains(pick.lessonId)) continue;
                if (debriefPolicy != null && debriefPolicy.suppresses(pick.lessonId, "", today)) continue;
                Candidate c = candidate(DailySession.KIND_RETRIEVAL, pick.lessonId, "",
                        DailySession.lessonTitle(tracks, lessons, pick.lessonId), DailySession.MIN_RETRIEVAL_Q);
                c.value = effectiveDensity(DailySession.VALUE_RETRIEVAL, c.item.estMinutes,
                        totalBonus(inputs, debriefPolicy, pick.lessonId, "",
                                lessonTheme(tracks, pick.lessonId), store, nowMs, today));
                c.why = whyFor(c, inputs, debriefPolicy, pick.lessonId, "", today, nowMs, store,
                        lessonTheme(tracks, pick.lessonId));
                if (fits(out.phases, phaseUsed, c, used, out.budgetMin)) best = better(best, c);
                break; // only the first unused pick is a candidate each round
            }
            // Decision scenario: the DecisionEngine queue order.
            if (engine != null) {
                for (String scenarioId : engine.queue(nowMs)) {
                    if (usedScenarios.contains(scenarioId)) continue;
                    if (debriefPolicy != null && debriefPolicy.suppresses("", scenarioId, today)) continue;
                    Candidate c = candidate(DailySession.KIND_DECISION, "", scenarioId,
                            scenarioTitle(scenarios, scenarioId), DailySession.MIN_DECISION);
                    c.value = effectiveDensity(DailySession.VALUE_DECISION, c.item.estMinutes,
                            totalBonus(inputs, debriefPolicy, "", scenarioId,
                                    scenarioTheme(scenarios, scenarioId), store, nowMs, today));
                    c.why = whyFor(c, inputs, debriefPolicy, "", scenarioId, today, nowMs, store,
                            scenarioTheme(scenarios, scenarioId));
                    if (fits(out.phases, phaseUsed, c, used, out.budgetMin)) best = better(best, c);
                    break; // only the first unused scenario is a candidate each round
                }
            }
            // Mission slot (W6): one assignable mission, decide phase only.
            // Due retrieval is protected twice: the mission shares the decide
            // phase (never review minutes), and it is only eligible while
            // every remaining due recall still fits the total budget after
            // it — a mission never displaces due recall. Value sits below a
            // just-due recall and a weakest-track lesson, above a decision
            // scenario, so the mission is today's decide work, not an extra.
            if (inputs.mission != null && !missionUsed) {
                double remainingDueMin = 0;
                for (String id : LessonReview.dueLessons(ids, store, nowMs)) {
                    if (usedLessons.contains(id)) continue;
                    if (debriefPolicy != null && debriefPolicy.suppresses(id, "", today)) continue;
                    remainingDueMin += DailySession.MIN_DUE_RECALL;
                }
                double reviewLeft = Math.max(0, out.phases.reviewMin
                        - phaseUsed.get(DailySession.KIND_DUE));
                remainingDueMin = Math.min(remainingDueMin, reviewLeft);
                if (used + inputs.mission.minutes + remainingDueMin <= out.budgetMin + 0.001) {
                    Candidate c = candidate(DailySession.KIND_MISSION, "", "",
                            inputs.mission.title, inputs.mission.minutes);
                    c.item.missionType = inputs.mission.type.name();
                    c.item.missionRoute = inputs.mission.route;
                    c.item.missionStageLine = inputs.mission.stageLine;
                    c.value = VALUE_MISSION;
                    c.why = inputs.mission.whyLine;
                    if (fits(out.phases, phaseUsed, c, used, out.budgetMin)) best = better(best, c);
                }
            }
            // Tactics slot: at most one link per plan to the game model, game lab or board.
            String[] tactics = tacticsUsed || !inputs.tacticsOn ? null : tacticsSlot(store);
            if (tactics != null) {
                Candidate c = candidate(DailySession.KIND_TACTICS, "", "", tactics[1], TACTICS_MIN);
                c.item.route = tactics[0];
                c.value = VALUE_TACTICS;
                c.why = tactics[2];
                if (fits(out.phases, phaseUsed, c, used, out.budgetMin)) best = better(best, c);
            }
            // Weakest-track lesson: lowest mean stored mastery, then authored order.
            String weakest = DailySession.weakestTrackLesson(store, tracks, usedLessons);
            if (weakest != null && !(debriefPolicy != null && debriefPolicy.suppresses(weakest, "", today))) {
                double cost = DailySession.baseLessonCost(tracks, lessons, weakest);
                Candidate c = candidate(DailySession.KIND_LESSON, weakest, "",
                        DailySession.lessonTitle(tracks, lessons, weakest), cost);
                c.value = effectiveDensity(DailySession.VALUE_WEAKEST_LESSON, c.item.estMinutes,
                        totalBonus(inputs, debriefPolicy, weakest, "", lessonTheme(tracks, weakest),
                                store, nowMs, today));
                c.why = whyFor(c, inputs, debriefPolicy, weakest, "", today, nowMs, store,
                        lessonTheme(tracks, weakest));
                if (fits(out.phases, phaseUsed, c, used, out.budgetMin)) best = better(best, c);
            }
            // Next lesson in authored order (the old rule, kept as a candidate).
            String next = DailySession.nextLessonId(store, tracks, usedLessons);
            if (next != null && !(debriefPolicy != null && debriefPolicy.suppresses(next, "", today))) {
                double cost = DailySession.baseLessonCost(tracks, lessons, next);
                Candidate c = candidate(DailySession.KIND_LESSON, next, "",
                        DailySession.lessonTitle(tracks, lessons, next), cost);
                c.value = effectiveDensity(DailySession.VALUE_NEXT_LESSON, c.item.estMinutes,
                        totalBonus(inputs, debriefPolicy, next, "", lessonTheme(tracks, next),
                                store, nowMs, today));
                c.why = whyFor(c, inputs, debriefPolicy, next, "", today, nowMs, store,
                        lessonTheme(tracks, next));
                if (fits(out.phases, phaseUsed, c, used, out.budgetMin)) best = better(best, c);
            }
            // Protected due recall: reserved first, whatever the bonus stack
            // says — a deferred (suppressed) due item is never protected.
            if (firstPick && protectedDue != null) best = protectedDue;
            firstPick = false;
            if (best == null) break;
            if (DailySession.KIND_MISSION.equals(best.item.kind)) missionUsed = true;
            if (DailySession.KIND_TACTICS.equals(best.item.kind)) tacticsUsed = true;
            out.items.add(best.item);
            out.whyLines.add(best.why);
            used += best.item.estMinutes;
            addUsed(phaseUsed, best.item);
            if (!best.item.lessonId.isEmpty()) usedLessons.add(best.item.lessonId);
            if (!best.item.scenarioId.isEmpty()) usedScenarios.add(best.item.scenarioId);
        }
        // Progression guard: a plan with no lesson never
        // moves the curriculum — append the weakest-track lesson (or next
        // lesson) as a stretch item even when its phase is full.
        boolean hasLesson = false;
        for (DailySession.Item item : out.items) {
            if (DailySession.KIND_LESSON.equals(item.kind)) hasLesson = true;
        }
        if (!hasLesson) {
            String lessonId = DailySession.weakestTrackLesson(store, tracks, usedLessons);
            if (lessonId == null) lessonId = DailySession.nextLessonId(store, tracks, usedLessons);
            if (lessonId != null && debriefPolicy != null && debriefPolicy.suppresses(lessonId, "", today)) {
                String fallback = DailySession.nextLessonId(store, tracks, usedLessons);
                if (fallback != null && !debriefPolicy.suppresses(fallback, "", today)) lessonId = fallback;
            }
            if (lessonId != null) {
                DailySession.Item stretch = new DailySession.Item();
                stretch.kind = DailySession.KIND_LESSON;
                stretch.lessonId = lessonId;
                stretch.title = DailySession.lessonTitle(tracks, lessons, lessonId);
                stretch.estMinutes = DailySession.baseLessonCost(tracks, lessons, lessonId);
                stretch.stretch = true;
                out.items.add(stretch);
                out.whyLines.add("Next lesson — the plan always moves the curriculum forward.");
            }
        }
        return out;
    }

    private static final class Candidate {
        DailySession.Item item;
        double value;
        String why = "";
    }

    private static Candidate candidate(String kind, String lessonId, String scenarioId,
                                       String title, double minutes) {
        Candidate c = new Candidate();
        c.item = new DailySession.Item();
        c.item.kind = kind;
        c.item.lessonId = lessonId == null ? "" : lessonId;
        c.item.scenarioId = scenarioId == null ? "" : scenarioId;
        c.item.title = title == null ? "" : title;
        c.item.estMinutes = minutes;
        return c;
    }

    private static Candidate better(Candidate best, Candidate c) {
        return best == null || c.value > best.value ? c : best;
    }

    /** True when the candidate fits: its phase still has minutes — or the
        phase is still empty, so every phase gets at least one item even
        when a single item (a 6-minute decision) is larger than its phase
        share — and the session total stays inside the budget. */
    /**
     * The one tactics link for today, or null. The connected chain
     * (ChainState: notes -> principles -> model -> Game Lab -> feedback)
     * names the step; the board mapping is only the fallback when the
     * chain evidence is clear. Returns {route, title, why}. Reads
     * stored state only.
     */
    static String[] tacticsSlot(KeyValueStore store) {
        if (store == null) return null;
        // Connected chain first (t71-content): the daily slot names the
        // same step GameLab/notebook/model/feedback name, from the same
        // persisted evidence (ChainState), instead of the old separate
        // three-state guess. The board mapping stays as the fallback
        // only when the chain has clear stored evidence and no open
        // points, so feedback/revision is never displaced by the board.
        ChainState chain = ChainState.read(store);
        boolean clearEvidence = chain.step == GameLabLoop.Step.STRESS
                && chain.evidenceAt > 0 && chain.openFlags == 0
                && chain.revisionAt <= chain.evidenceAt;
        if (!clearEvidence) {
            boolean german = AnalysisConfidence.german();
            // Daily slot teaches, not only points (content-next87):
            // why (with the coach's own note carried forward at the
            // principle station) plus the station self-check.
            return new String[]{chain.route(), chain.title(german),
                    chain.why(german) + " " + chain.check(german)};
        }
        try {
            int events = new JSONArray(store.get("match.events", "[]")).length();
            int snapshots = GameModelStore.peek(store).snapshots().length();
            if (events > 0 && snapshots == 0) {
                return new String[]{"boardpro", "Map one moment on the Tactical Board",
                        "Matches are logged, but no tactical board snapshot is saved yet."};
            }
        } catch (JSONException ignored) {
            // Unreadable stored state gives no board slot, never a crash.
        }
        return null;
    }

    private static boolean fits(PhaseBudget phases, Map<String, Double> phaseUsed,
                                Candidate c, double usedTotal, int budgetMin) {
        if (usedTotal + c.item.estMinutes > budgetMin + 0.001) return false;
        String phase = phaseOf(c.item.kind);
        double used = phaseUsed.containsKey(phase) ? phaseUsed.get(phase) : 0;
        return used <= 0 || used + c.item.estMinutes <= phases.forKind(c.item.kind) + 0.001;
    }

    private static void addUsed(Map<String, Double> phaseUsed, DailySession.Item item) {
        String phase = phaseOf(item.kind);
        double used = phaseUsed.containsKey(phase) ? phaseUsed.get(phase) : 0;
        phaseUsed.put(phase, used + item.estMinutes);
    }

    private static String phaseOf(String kind) {
        if (DailySession.KIND_LESSON.equals(kind)) return DailySession.KIND_LESSON;
        if (DailySession.KIND_DECISION.equals(kind)) return DailySession.KIND_DECISION;
        if (DailySession.KIND_MISSION.equals(kind)) return DailySession.KIND_DECISION;
        if (DailySession.KIND_TACTICS.equals(kind)) return DailySession.KIND_DECISION;
        return DailySession.KIND_DUE; // due + retrieval share the review phase
    }

    /** Due-recall value with the overdue urgency the planner uses. */
    private static double dueValue(KeyValueStore store, String lessonId, long nowMs) {
        double value = DailySession.VALUE_DUE;
        long dueAt = LessonReview.due(store, lessonId);
        if (dueAt > 0 && nowMs > dueAt) {
            long overdueDays = (nowMs - dueAt) / LessonReview.DAY_MS;
            value = Math.min(W_DUE_OVERDUE_CAP, DailySession.VALUE_DUE + W_DUE_OVERDUE_PER_DAY * overdueDays);
        }
        return value;
    }

    private static double bonus(DebriefPolicy.Policy policy, String lessonId, String scenarioId, String today) {
        return policy == null ? 0 : policy.bonus(lessonId, scenarioId, today);
    }

    /**
     * Effective density for ranking: base density (stated estimate, per
     * minute) plus the item's total bonus spread over its minute cost.
     * Total gain = density x cost + total bonuses; ranking by effective
     * density keeps the per-minute comparison honest across item lengths.
     */
    static double effectiveDensity(double baseDensity, double costMinutes, double totalBonus) {
        double cost = Math.max(0.5, costMinutes);
        return baseDensity + totalBonus / cost;
    }

    /**
     * The item's total bonus: weakness (graded by evidence level), weekly,
     * interest and the debrief-policy bonus, with stacked positives capped
     * at {@link #MAX_STACKED_BONUS_TOTAL}; the recent penalty then applies
     * in full (a penalty is never capped away).
     */
    private static double totalBonus(Inputs inputs, DebriefPolicy.Policy policy,
                                     String lessonId, String scenarioId, String theme,
                                     KeyValueStore store, long nowMs, String today) {
        double positive = 0;
        if (theme != null && !theme.isEmpty() && inputs.weakThemes.contains(theme)) {
            Integer level = inputs.weakThemeEvidence.get(theme);
            positive += level != null && level >= EVIDENCE_DIAGNOSIS
                    ? W_WEAKNESS_DIAGNOSIS_TOTAL : W_WEAKNESS_HINT_TOTAL;
        }
        String id = !lessonId.isEmpty() ? lessonId : scenarioId;
        if (!id.isEmpty()) {
            if (inputs.weeklyFocusIds.contains(id)) positive += W_WEEKLY_TOTAL;
            if (inputs.interestIds.contains(id)) positive += W_INTEREST_TOTAL;
        }
        positive += bonus(policy, lessonId, scenarioId, today) * POLICY_BONUS_REFERENCE_MIN;
        double total = Math.min(MAX_STACKED_BONUS_TOTAL, positive);
        if (recentlyAttempted(store, lessonId, scenarioId, nowMs, inputs.recentWindowMs)) {
            total += W_RECENT_PENALTY_TOTAL;
        }
        return total;
    }

    /**
     * Weekly focus ids derived from evidence, not invented: every lesson and
     * scenario carrying a diagnosed/hinted weak theme, plus the debrief's
     * focus lesson when it names one. This is what populates
     * {@code Inputs.weeklyFocusIds} in HomeHub.planToday (previously never
     * populated — WeeklyPlan.build returns minutes/blocks, no ids).
     */
    static Set<String> weeklyFocusIds(JSONArray tracks, JSONArray scenarios,
                                      List<String> weakThemes, String debriefFocusLessonId) {
        Set<String> out = new LinkedHashSet<>();
        if (debriefFocusLessonId != null && !debriefFocusLessonId.isEmpty()) {
            out.add(debriefFocusLessonId);
        }
        if (weakThemes == null || weakThemes.isEmpty()) return out;
        if (tracks != null) {
            for (int i = 0; i < tracks.length(); i++) {
                JSONObject track = tracks.optJSONObject(i);
                if (track == null || !weakThemes.contains(ThemeTags.canonical(track.optString("name")))) {
                    continue;
                }
                JSONArray lessons = track.optJSONArray("lessons");
                if (lessons == null) continue;
                for (int j = 0; j < lessons.length(); j++) {
                    JSONObject lesson = lessons.optJSONObject(j);
                    if (lesson != null && !lesson.optString("id").isEmpty()) {
                        out.add(lesson.optString("id"));
                    }
                }
            }
        }
        if (scenarios != null) {
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject scenario = scenarios.optJSONObject(i);
                if (scenario != null && !scenario.optString("id").isEmpty()
                        && weakThemes.contains(ThemeTags.canonical(scenario.optString("theme")))) {
                    out.add(scenario.optString("id"));
                }
            }
        }
        return out;
    }

    /** True when the lesson was assessed or the scenario attempted inside the recent window. */
    private static boolean recentlyAttempted(KeyValueStore store, String lessonId, String scenarioId,
                                             long nowMs, long windowMs) {
        if (store == null || windowMs <= 0) return false;
        long since = nowMs - windowMs;
        if (lessonId != null && !lessonId.isEmpty()) {
            long last = LessonReview.last(store, lessonId);
            if (last > 0 && last >= since) return true;
        }
        if (scenarioId != null && !scenarioId.isEmpty()) {
            try {
                JSONArray attempts = new JSONObject(store.get(DecisionEngine.KEY, "{}"))
                        .optJSONArray("attempts");
                if (attempts != null) {
                    for (int i = attempts.length() - 1; i >= 0; i--) {
                        JSONObject a = attempts.optJSONObject(i);
                        if (a != null && scenarioId.equals(a.optString("scenarioId"))) {
                            return a.optLong("at", 0) >= since;
                        }
                    }
                }
            } catch (Exception ignored) {
                return false;
            }
        }
        return false;
    }

    /** The one line that put this item in the plan: the strongest positive
        contributor wins; a due recall names its overdue days. */
    private static String whyFor(Candidate c, Inputs inputs, DebriefPolicy.Policy policy,
                                 String lessonId, String scenarioId, String today,
                                 long nowMs, KeyValueStore store, String theme) {
        String id = !lessonId.isEmpty() ? lessonId : scenarioId;
        if (policy != null && policy.bonus(lessonId, scenarioId, today) > 0) {
            DebriefPolicy.Item focus = policy.focus;
            if (focus != null && focus.active() && id.equals(focus.id)) {
                return "Coach focus: " + focus.label + " — yesterday's debrief named it.";
            }
            return "Coach focus — yesterday's debrief named it.";
        }
        if (DailySession.KIND_DUE.equals(c.item.kind)) {
            String line = LessonReview.dueRecallLine(store, lessonId, nowMs);
            long dueAt = LessonReview.due(store, lessonId);
            if (dueAt > 0 && nowMs > dueAt) {
                long days = (nowMs - dueAt) / LessonReview.DAY_MS;
                String overdue = days + (days == 1 ? " day" : " days") + " overdue";
                return line.isEmpty() ? "Due recall — " + overdue + "."
                        : line.replace("Due recall —", "Due recall (" + overdue + ") —");
            }
            return line.isEmpty() ? "Due recall — scheduled today." : line;
        }
        if (theme != null && !theme.isEmpty() && inputs.weakThemes.contains(theme)) {
            Integer level = inputs.weakThemeEvidence.get(theme);
            return level != null && level >= EVIDENCE_DIAGNOSIS
                    ? "Weakest theme: " + theme + " — diagnosed weak across surfaces."
                    : "Possible weak spot: " + theme + " — one surface hints at it, not a diagnosis yet.";
        }
        if (!id.isEmpty() && inputs.interestIds.contains(id)) return "Your pick — you follow this.";
        if (!id.isEmpty() && inputs.weeklyFocusIds.contains(id)) return "Weekly focus — this week's plan names it.";
        return "Next in line — the plan's best next step.";
    }

    /** Theme of a lesson: its track's name, canonicalised like DiagnosisLoop. */
    private static String lessonTheme(JSONArray tracks, String lessonId) {
        if (tracks == null || lessonId == null || lessonId.isEmpty()) return "";
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            if (items == null) continue;
            for (int j = 0; j < items.length(); j++) {
                JSONObject lesson = items.optJSONObject(j);
                if (lesson != null && lessonId.equals(lesson.optString("id"))) {
                    return ThemeTags.canonical(track.optString("name"));
                }
            }
        }
        return "";
    }

    /** Theme of a decision scenario, canonicalised like DiagnosisLoop. */
    private static String scenarioTheme(JSONArray scenarios, String scenarioId) {
        if (scenarios == null || scenarioId == null || scenarioId.isEmpty()) return "";
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject scenario = scenarios.optJSONObject(i);
            if (scenario != null && scenarioId.equals(scenario.optString("id"))) {
                return ThemeTags.canonical(scenario.optString("theme"));
            }
        }
        return "";
    }

    private static String scenarioTitle(JSONArray scenarios, String scenarioId) {
        if (scenarios == null) return scenarioId;
        for (int i = 0; i < scenarios.length(); i++) {
            JSONObject scenario = scenarios.optJSONObject(i);
            if (scenario == null) continue;
            if (scenarioId.equals(scenario.optString("id"))) {
                String title = scenario.optString("t", "").trim();
                if (!title.isEmpty()) return title;
                return scenario.optString("title", scenarioId);
            }
        }
        return scenarioId;
    }
}
