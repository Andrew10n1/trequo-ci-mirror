package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GameLab findings logic, EN/DE (27 Dec 2026): the validate /
 * critique / flag builders, weakest-phase line, next challenge,
 * cover note, status/summary/verdict wording and the stress-test
 * run, moved out of GameLabEngine (at its C-13 god-file ceiling)
 * so every finding and scenario text resolves through
 * german-flag overloads from GameLabCopy / GameLabScenarioCopy.
 * GameLabEngine keeps the public shape: no-flag forms delegate on
 * device locale, EN byte-identical to the former literals.
 * Severities, statuses, phase/trigger/action ids and counts are
 * canonical in both languages; only display copy localises.
 */
final class GameLabFindings {

    private GameLabFindings() { }

    private static String copy(boolean german, int index) {
        return GameLabCopy.copy(german, index);
    }

    private static String fmt(boolean german, int index, Object... args) {
        return GameLabCopy.fmt(german, index, args);
    }

    private static String phaseName(String phase, boolean german) {
        return GameLabCopy.phaseName(phase, german);
    }

    /** One trigger answered two different ways in the same phase, as {phase, trigger, "action1, action2"}. */
    static List<String[]> triggerConflicts(GameLabEngine.Model m, boolean german) {
        List<String[]> out = new ArrayList<>();
        for (String ph : GameLabEngine.PHASES) {
            Map<String, List<String>> byTrigger = new LinkedHashMap<>();
            for (GameLabEngine.Principle p : m.principles.get(ph)) {
                List<String> acts = byTrigger.get(p.trigger);
                if (acts == null) { acts = new ArrayList<>(); byTrigger.put(p.trigger, acts); }
                if (!acts.contains(p.action)) acts.add(p.action);
            }
            for (Map.Entry<String, List<String>> e : byTrigger.entrySet()) {
                if (e.getValue().size() > 1) {
                    StringBuilder sb = new StringBuilder();
                    for (String act : e.getValue()) {
                        if (sb.length() > 0) sb.append(", ");
                        sb.append(GameLabCopy.actionText(act, german));
                    }
                    out.add(new String[]{ph, e.getKey(), sb.toString()});
                }
            }
        }
        return out;
    }

    /** One trigger answered two ways in a phase, as {severity, title, why, tryIt}. */
    static List<String[]> triggerConflictFlags(GameLabEngine.Model m, boolean german) {
        List<String[]> out = new ArrayList<>();
        for (String[] c : triggerConflicts(m, german)) {
            out.add(new String[]{"high",
                    fmt(german, GameLabCopy.C_FLAG_CONFLICT_TITLE, phaseName(c[0], german)),
                    fmt(german, GameLabCopy.C_FLAG_CONFLICT_WHY,
                            GameLabCopy.triggerText(c[1], german), c[2]),
                    copy(german, GameLabCopy.C_FLAG_CONFLICT_TRY)});
        }
        return out;
    }

    /** Two players on the same spot, as {severity, title, why, tryIt}. */
    static List<String[]> duplicateSpotFlags(GameLabEngine.Model m, boolean german) {
        List<String[]> out = new ArrayList<>();
        for (String[] d : GameLabEngine.duplicateSpots(m)) {
            out.add(new String[]{"high",
                    fmt(german, GameLabCopy.C_FLAG_SPOT_TITLE, d[1], d[2], phaseName(d[0], german)),
                    copy(german, GameLabCopy.C_FLAG_SPOT_WHY),
                    copy(german, GameLabCopy.C_FLAG_SPOT_TRY)});
        }
        return out;
    }

    /** Principles in the wrong phase, one flag per principle. */
    static List<String[]> wrongPhaseFlags(GameLabEngine.Model m, boolean german) {
        List<String[]> out = new ArrayList<>();
        for (String[] w : GameLabEngine.wrongPhasePrinciples(m)) {
            out.add(new String[]{"med", copy(german, GameLabCopy.C_FLAG_WRONG_PHASE_TITLE),
                    fmt(german, GameLabCopy.C_FLAG_WRONG_PHASE_WHY,
                            GameLabCopy.triggerText(w[1], german), phaseName(w[0], german),
                            GameLabCopy.actionText(w[2], german),
                            GameLabCopy.fittingPhaseNames(w[1], german)),
                    fmt(german, GameLabCopy.C_FLAG_WRONG_PHASE_TRY,
                            GameLabCopy.fittingPhaseNames(w[1], german))});
        }
        return out;
    }

    /** Principles in the wrong phase, aggregated per phase so the sparring list stays short. */
    static List<String[]> wrongPhaseSummaryFlags(GameLabEngine.Model m, boolean german) {
        List<String[]> out = new ArrayList<>();
        Map<String, Integer> perPhase = new LinkedHashMap<>();
        for (String[] w : GameLabEngine.wrongPhasePrinciples(m)) {
            perPhase.put(w[0], perPhase.containsKey(w[0]) ? perPhase.get(w[0]) + 1 : 1);
        }
        for (Map.Entry<String, Integer> e : perPhase.entrySet()) {
            out.add(new String[]{"med",
                    fmt(german, e.getValue() == 1
                                    ? GameLabCopy.C_FLAG_WRONG_PHASE_SUMMARY_ONE
                                    : GameLabCopy.C_FLAG_WRONG_PHASE_SUMMARY_MANY,
                            e.getValue(), phaseName(e.getKey(), german)),
                    fmt(german, GameLabCopy.C_FLAG_WRONG_PHASE_SUMMARY_WHY,
                            phaseName(e.getKey(), german)),
                    copy(german, GameLabCopy.C_FLAG_WRONG_PHASE_SUMMARY_TRY)});
        }
        return out;
    }

    static List<String[]> misplacedRoleFlags(GameLabEngine.Model m, boolean german) {
        List<String[]> out = new ArrayList<>();
        for (String[] mr : m.misplacedRoles()) {
            boolean keeperRole = "sweeperKeeper".equals(mr[2]);
            out.add(new String[]{"med", copy(german, GameLabCopy.C_FLAG_ROLE_TITLE),
                    fmt(german, keeperRole
                                    ? GameLabCopy.C_FLAG_ROLE_WHY_NOT_KEEPER
                                    : GameLabCopy.C_FLAG_ROLE_WHY_KEEPER,
                            GameLabCopy.roleText(mr[2], german).split(" \\(")[0],
                            mr[1], phaseName(mr[0], german)),
                    copy(german, keeperRole
                            ? GameLabCopy.C_FLAG_ROLE_TRY_KEEPER
                            : GameLabCopy.C_FLAG_ROLE_TRY_OUTFIELD)});
        }
        return out;
    }

    /**
     * Model validation: every structural problem, worst first, as
     * {severity, title, why, tryIt}. An empty model reports only
     * its one high issue.
     */
    static List<String[]> validate(GameLabEngine.Model m, boolean german) {
        List<String[]> out = new ArrayList<>();
        boolean empty = true;
        for (String ph : GameLabEngine.PHASES) {
            if (!m.principles.get(ph).isEmpty()) empty = false;
            if (!"4-3-3".equals(m.formation.get(ph))) empty = false;
        }
        if (empty) {
            out.add(new String[]{"high", copy(german, GameLabCopy.C_VALIDATE_EMPTY_TITLE),
                    copy(german, GameLabCopy.C_VALIDATE_EMPTY_WHY),
                    copy(german, GameLabCopy.C_VALIDATE_EMPTY_TRY)});
            return out;
        }
        out.addAll(triggerConflictFlags(m, german));
        out.addAll(duplicateSpotFlags(m, german));
        out.addAll(misplacedRoleFlags(m, german));
        out.addAll(wrongPhaseFlags(m, german));
        for (String ph : GameLabEngine.PHASES) {
            if (m.principles.get(ph).isEmpty() && !"setPiece".equals(ph)) {
                out.add(new String[]{"low",
                        fmt(german, GameLabCopy.C_VALIDATE_NO_PRINCIPLES_TITLE, phaseName(ph, german)),
                        copy(german, GameLabCopy.C_VALIDATE_NO_PRINCIPLES_WHY),
                        copy(german, GameLabCopy.C_VALIDATE_NO_PRINCIPLES_TRY)});
            }
        }
        if (m.principles.get("setPiece").isEmpty()) {
            out.add(new String[]{"low", copy(german, GameLabCopy.C_SET_PIECE_PLAN_TITLE),
                    copy(german, GameLabCopy.C_SET_PIECE_PLAN_WHY),
                    copy(german, GameLabCopy.C_SET_PIECE_PLAN_TRY)});
        }
        return out;
    }

    /** Cover-role descriptions that do not count as cover, EN/DE. */
    static String coverNote(GameLabEngine.Model m, boolean german) {
        StringBuilder sb = new StringBuilder();
        for (String ph : GameLabEngine.PHASES) {
            int[][] pts = m.effective(ph);
            for (Map.Entry<Integer, String> e : m.roles.get(ph).entrySet()) {
                String r = e.getValue();
                if (!r.equals("holdingSix") && !r.equals("coverDefender")) continue;
                int i = e.getKey();
                boolean ok = i > 0 && i < pts.length && pts[i][0] <= GameLabEngine.COVER_MAX_X;
                if (ok) continue;
                String desc = german
                        ? fmt(true, GameLabCopy.C_COVER_ROLE_DESC, i + 1,
                                GameLabCopy.roleText(r, true), phaseName(ph, true))
                        : fmt(false, GameLabCopy.C_COVER_ROLE_DESC, i + 1,
                                GameLabEngine.ROLE_TEXT[GameLabEngine.indexOf(GameLabEngine.ROLES, r)]
                                        .toLowerCase(java.util.Locale.ROOT), ph);
                if (sb.length() > 0) sb.append(' ');
                sb.append(fmt(german, GameLabCopy.C_COVER_NOTE_SUFFIX, desc));
            }
        }
        return sb.toString();
    }

    static String statusLabel(String status, boolean german) {
        return copy(german, "na".equals(status) ? GameLabCopy.C_STATUS_NA
                : "covered".equals(status) ? GameLabCopy.C_STATUS_COVERED
                : "partial".equals(status) ? GameLabCopy.C_STATUS_PARTIAL
                : GameLabCopy.C_STATUS_EXPOSED);
    }

    /** One stress-test run: steps and open questions EN/DE, status canonical. */
    static GameLabEngine.Result run(GameLabEngine.Model m, GameLabEngine.Scenario sc, boolean german) {
        String note = coverNote(m, german);
        List<GameLabEngine.Step> steps = new ArrayList<>();
        List<String> open = new ArrayList<>();
        boolean keyFail = false;
        int failed = 0;
        steps.add(new GameLabEngine.Step(copy(german, GameLabCopy.C_STEP_SITUATION),
                GameLabScenarioCopy.situation(sc, german), null));
        if (sc.applies != null && !sc.applies.test(m)) {
            steps.add(new GameLabEngine.Step(copy(german, GameLabCopy.C_STEP_APPLIES),
                    GameLabScenarioCopy.naText(sc, german), null));
            GameLabEngine.Result na = new GameLabEngine.Result(sc, "na");
            na.steps.addAll(steps);
            return na;
        }
        for (int ci = 0; ci < sc.checks.size(); ci++) {
            GameLabEngine.Check c = sc.checks.get(ci);
            boolean ok = c.pass.test(m);
            String text = GameLabScenarioCopy.checkText(sc, ci, ok ? 1 : 2, german);
            String probe = (c.question + c.ifFail).toLowerCase(java.util.Locale.ROOT);
            if (!ok && !note.isEmpty() && (probe.contains("cover") || probe.contains("rest defence")
                    || probe.contains("stays back") || probe.contains("keeps players back"))) {
                text = text + " " + note;
            }
            steps.add(new GameLabEngine.Step(
                    GameLabScenarioCopy.checkText(sc, ci, 0, german), text, ok));
            if (!ok) {
                failed++;
                open.add(GameLabScenarioCopy.checkText(sc, ci, 0, german));
                if (c.key) keyFail = true;
            }
        }
        GameLabEngine.Result r = new GameLabEngine.Result(sc,
                keyFail ? "exposed" : failed > 0 ? "partial" : "covered");
        r.steps.addAll(steps);
        r.open.addAll(open);
        return r;
    }

    /** The weakest phase in plain words, EN/DE. */
    static String weakestPhaseLine(GameLabEngine.Model m, boolean german) {
        List<GameLabEngine.PhaseReport> reports = GameLabEngine.phaseReports(m);
        String weakest = GameLabEngine.weakestPhaseFrom(reports);
        GameLabEngine.PhaseReport r = GameLabEngine.reportFor(reports, weakest);
        if (r.failed() == 0 && r.principles > 0) {
            return copy(german, GameLabCopy.C_WEAKEST_NONE);
        }
        String suffix = r.principles == 0
                ? copy(german, GameLabCopy.C_WEAKEST_SUFFIX_NONE)
                : fmt(german, r.principles == 1
                                ? GameLabCopy.C_WEAKEST_SUFFIX_ONE
                                : GameLabCopy.C_WEAKEST_SUFFIX_MANY,
                        r.principles);
        return fmt(german, r.failed() == 1
                        ? GameLabCopy.C_WEAKEST_LINE_ONE
                        : GameLabCopy.C_WEAKEST_LINE_MANY,
                phaseName(weakest, german), r.failed(), suffix);
    }

    /** Assessed-run summary line, EN/DE. */
    static String summaryLine(GameLabEngine.AssessedRun run, boolean german) {
        String label = "covered".equals(run.result.status)
                ? copy(german, GameLabCopy.C_SUMMARY_COVERED)
                : statusLabel(run.result.status, german);
        String blocking = run.highIssues == 0
                ? copy(german, GameLabCopy.C_SUMMARY_BLOCKING_NONE)
                : fmt(german, run.highIssues == 1
                                ? GameLabCopy.C_SUMMARY_BLOCKING_ONE
                                : GameLabCopy.C_SUMMARY_BLOCKING_MANY,
                        run.highIssues);
        return fmt(german, GameLabCopy.C_SUMMARY_LINE,
                label, run.checksPassed, run.checksTotal, blocking);
    }

    /** Assessed-run verdict in plain words, EN/DE. */
    static String verdict(GameLabEngine.AssessedRun run, boolean german) {
        if ("na".equals(run.result.status)) return copy(german, GameLabCopy.C_VERDICT_NA);
        if (run.passed) return copy(german, GameLabCopy.C_VERDICT_PASSED);
        if ("covered".equals(run.result.status)) {
            return fmt(german, run.highIssues == 1
                            ? GameLabCopy.C_VERDICT_COVERED_BLOCKED_ONE
                            : GameLabCopy.C_VERDICT_COVERED_BLOCKED_MANY,
                    run.highIssues);
        }
        if ("partial".equals(run.result.status)) {
            return fmt(german, GameLabCopy.C_VERDICT_PARTIAL,
                    run.checksTotal - run.checksPassed, run.checksTotal);
        }
        return copy(german, GameLabCopy.C_VERDICT_EXPOSED);
    }

    /** Sparring partner flags (rule of thumb, offline), as {severity, title, why, tryIt}. */
    static List<String[]> critique(GameLabEngine.Model m, int oppIndex, boolean german) {
        List<String[]> out = new ArrayList<>();
        if (m.has("defend", "press") && m.has("defend", "dropBlock")) {
            out.add(new String[]{"high", copy(german, GameLabCopy.C_CRITIQUE_PRESS_DROP_TITLE),
                    copy(german, GameLabCopy.C_CRITIQUE_PRESS_DROP_WHY),
                    copy(german, GameLabCopy.C_CRITIQUE_PRESS_DROP_TRY)});
        }
        if (m.has("defend", "press") && !m.coverProvided()) {
            out.add(new String[]{"high", copy(german, GameLabCopy.C_CRITIQUE_PRESS_COVER_TITLE),
                    copy(german, GameLabCopy.C_CRITIQUE_PRESS_COVER_WHY),
                    copy(german, GameLabCopy.C_CRITIQUE_PRESS_COVER_TRY)});
        }
        if (m.has("buildUp", "playThrough") && !m.has("buildUp", "longBall")
                && m.principles.get("buildUp").size() == 1) {
            out.add(new String[]{"low", copy(german, GameLabCopy.C_CRITIQUE_SINGLE_BUILDUP_TITLE),
                    copy(german, GameLabCopy.C_CRITIQUE_SINGLE_BUILDUP_WHY),
                    copy(german, GameLabCopy.C_CRITIQUE_SINGLE_BUILDUP_TRY)});
        }
        out.addAll(misplacedRoleFlags(m, german));
        out.addAll(triggerConflictFlags(m, german));
        out.addAll(duplicateSpotFlags(m, german));
        out.addAll(wrongPhaseSummaryFlags(m, german));
        boolean anyPrinciple = false;
        for (String ph : GameLabEngine.PHASES) if (!m.principles.get(ph).isEmpty()) anyPrinciple = true;
        if (anyPrinciple && m.principles.get("setPiece").isEmpty()) {
            out.add(new String[]{"low", copy(german, GameLabCopy.C_SET_PIECE_PLAN_TITLE),
                    copy(german, GameLabCopy.C_SET_PIECE_PLAN_WHY),
                    copy(german, GameLabCopy.C_SET_PIECE_PLAN_TRY)});
        }
        if (m.has("defend", "press") && !m.withTrigger("defend", "press")) {
            out.add(new String[]{"med", copy(german, GameLabCopy.C_CRITIQUE_PRESS_CUE_TITLE),
                    copy(german, GameLabCopy.C_CRITIQUE_PRESS_CUE_WHY),
                    copy(german, GameLabCopy.C_CRITIQUE_PRESS_CUE_TRY)});
        }
        String note = coverNote(m, german);
        if (!note.isEmpty()) {
            out.add(new String[]{"med", copy(german, GameLabCopy.C_CRITIQUE_COVER_ADVANCED_TITLE),
                    note, copy(german, GameLabCopy.C_CRITIQUE_COVER_ADVANCED_TRY)});
        }
        if (m.principles.get("buildUp").size() + m.principles.get("defend").size() == 0) {
            out.add(new String[]{"med", copy(german, GameLabCopy.C_CRITIQUE_EMPTY_CORE_TITLE),
                    copy(german, GameLabCopy.C_CRITIQUE_EMPTY_CORE_WHY),
                    copy(german, GameLabCopy.C_CRITIQUE_EMPTY_CORE_TRY)});
        }
        List<GameLabEngine.PhaseReport> reports = GameLabEngine.phaseReports(m);
        String weakest = GameLabEngine.weakestPhaseFrom(reports);
        GameLabEngine.PhaseReport wr = GameLabEngine.reportFor(reports, weakest);
        if (wr.failed() > 0 || wr.principles == 0) {
            out.add(new String[]{"med",
                    fmt(german, GameLabCopy.C_CRITIQUE_WEAKEST_TITLE, phaseName(weakest, german)),
                    weakestPhaseLine(m, german),
                    fmt(german, GameLabCopy.C_CRITIQUE_WEAKEST_TRY, phaseName(weakest, german))});
        }
        for (GameLabEngine.PhaseReport r : reports) {
            if (r.principles > 0 && r.checksTotal > 0 && r.checksPassed == 0) {
                out.add(new String[]{"med",
                        fmt(german, GameLabCopy.C_CRITIQUE_NO_PASS_TITLE, phaseName(r.phase, german)),
                        fmt(german, r.principles == 1
                                        ? GameLabCopy.C_CRITIQUE_NO_PASS_WHY_ONE
                                        : GameLabCopy.C_CRITIQUE_NO_PASS_WHY_MANY,
                                r.principles, phaseName(r.phase, german), r.checksTotal),
                        fmt(german, GameLabCopy.C_CRITIQUE_NO_PASS_TRY, phaseName(r.phase, german))});
            }
        }
        if (oppIndex >= 0) {
            String w = GameLabEngine.OPP_WEAKNESS[oppIndex];
            boolean used = "restDefence".equals(w) ? m.coverProvided() : m.anyHas(w);
            if (!used) {
                out.add(new String[]{"med",
                        fmt(german, GameLabCopy.C_CRITIQUE_OPP_WEAKNESS_TITLE,
                                GameLabCopy.oppName(oppIndex, german)),
                        fmt(german, GameLabCopy.C_CRITIQUE_OPP_WEAKNESS_WHY,
                                GameLabCopy.weaknessLabel(w, german)),
                        fmt(german, GameLabCopy.C_CRITIQUE_OPP_WEAKNESS_TRY,
                                GameLabCopy.weaknessLabel(w, german))});
            }
        }
        return out;
    }

    /**
     * The next-level challenge once the sparring flags are clear:
     * the first open question from the stress test, in scenario
     * order. "" when every scenario is covered or the model is null.
     */
    static String nextChallenge(GameLabEngine.Model m, boolean german) {
        if (m == null) return "";
        for (GameLabEngine.Scenario s : GameLabEngine.SCENARIOS) {
            GameLabEngine.Result r = run(m, s, german);
            if (!r.open.isEmpty()) {
                return fmt(german, GameLabCopy.C_NEXT_CHALLENGE, r.open.get(0));
            }
        }
        return "";
    }
}
