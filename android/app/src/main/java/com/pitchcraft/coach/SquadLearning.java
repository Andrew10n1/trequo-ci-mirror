package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The three-stage learning loop for team building (Lane S2, 12 Dec 2026):
 * 1 GUIDED — assistant-coach prompts, predicted-impact hints, one worked example;
 * 2 TRY ON MY OWN — full control, scaffolding removed;
 * 3 FEEDBACK — rubric debrief, Coach K challenge, decision-portfolio entry.
 *
 * <p>Fade rule (shared spec, implemented locally): fewer than 3 scored decisions of a
 * type = GUIDED; 3–9 = FADING (hints on demand); 10+ with rubric average at/above
 * {@link #OWN_RUBRIC_THRESHOLD} = OWN. A new decision type (first transfer window,
 * first injury crisis) starts at GUIDED by construction, because its count is 0.
 *
 * <p>Evidence storage: {@code SkillEvidenceStore}/{@code ProfileEvidence} are keyed to
 * lesson/skill axes and cannot hold decision-type counts, so counts live via the
 * existing {@link KeyValueStore} pattern under {@link #EVIDENCE_KEY} in a plain
 * delimited format (no org.json, so the logic runs on a plain JVM). Progression is
 * competency evidence, never points pressure: nothing here nags, streaks or guilts.
 */
final class SquadLearning {
    private SquadLearning() {}

    static final String EVIDENCE_KEY = "squadbuild.evidence.v1";
    static final String PORTFOLIO_KEY = "squadbuild.portfolio.v1";
    /** Rubric average (0..5) needed, with 10+ scored decisions, to work unaided. */
    static final double OWN_RUBRIC_THRESHOLD = 3.5;

    enum Stage { GUIDED, FADING, OWN }

    /** Decision types fade independently; a new type reintroduces guidance briefly. */
    static final String BUILD_XI = "buildXi";
    static final String TRANSFER = "transfer";
    static final String INJURY_CRISIS = "injuryCrisis";
    static final String YOUTH_PATHWAY = "youthPathway";
    static final String ROTATION = "rotation";
    static final String[] DECISION_TYPES = {BUILD_XI, TRANSFER, INJURY_CRISIS, YOUTH_PATHWAY, ROTATION};

    static String decisionLabel(String type) {
        if (TRANSFER.equals(type)) return "Transfer window";
        if (INJURY_CRISIS.equals(type)) return "Injury crisis";
        if (YOUTH_PATHWAY.equals(type)) return "Youth pathway";
        if (ROTATION.equals(type)) return "Rotation & load";
        return "Building the XI";
    }

    static final class Evidence {
        int count;
        double rubricSum;
        double average() { return count == 0 ? 0 : rubricSum / count; }
    }

    /** Stage for one decision type from its evidence. Pure; the fade rule in one place. */
    static Stage stageFor(Evidence e) {
        if (e == null || e.count < 3) return Stage.GUIDED;
        if (e.count < 10) return Stage.FADING;
        return e.average() >= OWN_RUBRIC_THRESHOLD ? Stage.OWN : Stage.FADING;
    }

    static String stageLine(String type, Evidence e) {
        Stage s = stageFor(e);
        String base = decisionLabel(type) + ": ";
        if (s == Stage.GUIDED)
            return base + "guided — assistant-coach prompts on (" + (e == null ? 0 : e.count)
                    + " scored decision(s) so far).";
        if (s == Stage.FADING)
            return base + "hints on demand — you lead, help is one tap away ("
                    + e.count + " scored, rubric average " + oneDecimal(e.average()) + "/5).";
        return base + "on your own — scaffolding removed (" + e.count + " scored, rubric average "
                + oneDecimal(e.average()) + "/5). Feedback still follows every build.";
    }

    // ---- Evidence persistence via KeyValueStore: type:count:rubricSumTenths;... ----

    static Map<String, Evidence> loadEvidence(KeyValueStore store) {
        Map<String, Evidence> out = new LinkedHashMap<>();
        for (String t : DECISION_TYPES) out.put(t, new Evidence());
        if (store == null) return out;
        String raw = store.get(EVIDENCE_KEY, "");
        if (raw == null || raw.isEmpty()) return out;
        for (String part : raw.split(";", -1)) {
            String[] f = part.split(":", -1);
            if (f.length != 3 || !out.containsKey(f[0])) continue;
            try {
                Evidence e = out.get(f[0]);
                e.count = Math.max(0, Integer.parseInt(f[1]));
                e.rubricSum = Math.max(0, Integer.parseInt(f[2])) / 10.0;
            } catch (NumberFormatException ignored) {
                // Corrupt entry reads as no evidence — never invents competency.
            }
        }
        return out;
    }

    /** Record one scored decision (rubric 0..5) and return the stage it now sits in. */
    static Stage recordDecision(KeyValueStore store, String type, double rubric) {
        Map<String, Evidence> all = loadEvidence(store);
        Evidence e = all.get(type);
        if (e == null) { e = new Evidence(); all.put(type, e); }
        e.count++;
        e.rubricSum += Math.max(0, Math.min(5, rubric));
        if (store != null) {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, Evidence> en : all.entrySet()) {
                if (sb.length() > 0) sb.append(';');
                sb.append(en.getKey()).append(':').append(en.getValue().count).append(':')
                        .append(Math.round(en.getValue().rubricSum * 10));
            }
            store.put(EVIDENCE_KEY, sb.toString());
        }
        return stageFor(e);
    }

    // ---- Stage 1 GUIDED: prompts, predicted-impact hints, worked example ----

    /**
     * Assistant-coach prompts for the current build, question form, at most three.
     * Derived from the analysis — they point at the decision, never make it for him.
     */
    static List<String> guidedPrompts(SquadBuilder.Analysis an) {
        List<String> out = new ArrayList<>();
        if (an == null || !an.complete) {
            out.add("Start with the spine: keeper, centre-backs, six, nine. Who holds the middle?");
            out.add("Then the flanks: on each side, who provides the width and who comes inside?");
            return out;
        }
        for (String issue : an.issues) {
            if (out.size() >= 3) break;
            out.add(issue);
        }
        if (out.isEmpty())
            out.add("No structural flag in the model. Now predict: where will chances come from, "
                    + "and where will they be conceded? Call it before the match answers.");
        return out;
    }

    /** Predicted-impact hint: what swapping one slot would do, before he commits. */
    static String predictedImpact(Map<String, String> xi, String slotId, String candidateId) {
        SquadBuilder.Slot slot = SquadBuilder.slotById(slotId);
        SquadBuilder.Player cand = SquadBuilder.byId(candidateId);
        if (slot == null || cand == null) return "";
        SquadBuilder.Player current = SquadBuilder.byId(xi == null ? null : xi.get(slotId));
        int candFit = SquadBuilder.fit(cand, slot);
        StringBuilder sb = new StringBuilder();
        sb.append(cand.name).append(" at ").append(slotId).append(": fit ").append(candFit)
                .append(" in the model");
        if (current != null && !current.id.equals(cand.id)) {
            int curFit = SquadBuilder.fit(current, slot);
            sb.append(" vs ").append(current.name).append(" ").append(curFit)
                    .append(" (").append(candFit >= curFit ? "+" : "").append(candFit - curFit).append(")");
            sb.append("; wages ").append(cand.wage >= current.wage ? "+" : "")
                    .append(cand.wage - current.wage)
                    .append(", fee ").append(cand.fee >= current.fee ? "+" : "")
                    .append(cand.fee - current.fee);
        }
        sb.append(". ").append(SquadBuilder.fitReason(cand, slot));
        return sb.toString();
    }

    /** One worked-example build, narrated as decisions — including the accepted weakness. */
    static List<String> workedExample() {
        List<String> steps = new ArrayList<>();
        steps.add("Worked example — one way to build, not the answer. Watch the trade-offs, then build yours.");
        steps.add("1. Spine first: Arden (sweeper keeper) and Ivo + Goran — one plays out, one defends the box. "
                + "Complementary centre-backs, chemistry +3 in the model.");
        steps.add("2. Protection before creation: Luca the destroyer at six, so Noor the creator can play "
                + "without the team losing the middle when he loses it.");
        steps.add("3. Width + inside on the left: Fen (youth, width) behind Quim (inside forward). "
                + "Both lanes occupied — and Fen's pathway is open, not blocked.");
        steps.add("4. Budget honesty: fees land exactly on the 180 budget, wages 65 of 72. "
                + "The saving came from youth starters (Fen, Ivo), not from weakening the spine.");
        steps.add("5. Accepted weakness: build-up passing is ordinary (Goran, Luca). The plan goes "
                + "into Ulf the target nine earlier. Every build accepts something — name yours before kick-off.");
        steps.add("Now predict this team's strength and weakness zones. Then clear it and build your own.");
        return steps;
    }

    // ---- Stage 3 FEEDBACK: rubric debrief + Coach K challenge + portfolio ----

    static final class Debrief {
        final List<String> rubricLines = new ArrayList<>();
        double rubricAverage; // 0..5
        String coachKChallenge = "";
        String portfolioEntry = "";
    }

    /**
     * Score a build decision. Criteria: role fit, balance, budget use, chemistry,
     * youth pathway. Each 0..5 from the analysis; the weakest becomes the Coach K
     * challenge. This scores the decision, not the person — and says what to try next.
     */
    static Debrief debrief(Map<String, String> xi, SquadBuilder.Prediction pred,
                           SquadBuilder.OutcomeEvidence outcome, String dateLabel) {
        SquadBuilder.Analysis an = SquadBuilder.analyse(xi);
        Debrief d = new Debrief();

        double roleFit = clamp5((an.avgFit - 55) / 8.0);
        double balance = clamp5(5 - Math.abs(an.widthLeft - an.widthRight) / 18.0
                - (an.restDefence < 3 ? 1.2 : 0) - (an.pressCapacity < 68 ? 0.8 : 0));
        double budget = !an.complete ? 0
                : an.overWageCap || an.overFeeBudget ? 1.0
                : clamp5(2.5 + (an.wageTotal / (double) SquadBuilder.WAGE_CAP) * 2.5);
        double chemistry = clamp5(2.5 + an.chemistryTotal / 6.0);
        double youth = an.youthStarters >= 2 ? 5 : an.youthStarters == 1 ? 3.5 : 1.5;
        if (!an.complete) { roleFit = Math.min(roleFit, 2); balance = Math.min(balance, 2); }

        d.rubricLines.add("Role fit " + oneDecimal(roleFit) + "/5 — average fit " + an.avgFit
                + " in the model. Wrong-role slots are where this is won or lost.");
        d.rubricLines.add("Balance " + oneDecimal(balance) + "/5 — width L" + an.widthLeft + "/R"
                + an.widthRight + ", rest defence " + an.restDefence + ", press " + an.pressCapacity + ".");
        d.rubricLines.add("Budget use " + oneDecimal(budget) + "/5 — wages " + an.wageTotal + "/"
                + SquadBuilder.WAGE_CAP + ", fees " + an.feeTotal + "/" + SquadBuilder.FEE_BUDGET
                + ". Unspent budget is an unused player; overspent is an invalid build.");
        d.rubricLines.add("Chemistry " + oneDecimal(chemistry) + "/5 — partnerships total "
                + (an.chemistryTotal >= 0 ? "+" : "") + an.chemistryTotal
                + " in the model. Complementary profiles, not eleven best individuals.");
        d.rubricLines.add("Youth pathway " + oneDecimal(youth) + "/5 — " + an.youthStarters
                + " youth starter(s). Minutes grow them; the bench stagnates them.");
        d.rubricAverage = (roleFit + balance + budget + chemistry + youth) / 5.0;

        String weakest = "role fit";
        double worst = roleFit;
        if (balance < worst) { worst = balance; weakest = "balance"; }
        if (budget < worst) { worst = budget; weakest = "budget use"; }
        if (chemistry < worst) { worst = chemistry; weakest = "chemistry"; }
        if (youth < worst) { weakest = "youth pathway"; }
        d.coachKChallenge = "Coach K: your weakest criterion was " + weakest + ". "
                + challengeFor(weakest, an)
                + " Defend the choice in one sentence — or change it and rebuild.";

        StringBuilder entry = new StringBuilder();
        entry.append(dateLabel == null ? "" : dateLabel + " · ")
                .append("Squad build · rubric ").append(oneDecimal(d.rubricAverage)).append("/5")
                .append(" · avg fit ").append(an.avgFit)
                .append(" · chemistry ").append(an.chemistryTotal >= 0 ? "+" : "").append(an.chemistryTotal)
                .append(" · wages ").append(an.wageTotal).append('/').append(SquadBuilder.WAGE_CAP);
        if (pred != null)
            entry.append(" · predicted strength ").append(pred.strengthZone)
                    .append(", weakness ").append(pred.weaknessZone);
        if (outcome != null)
            entry.append(" · evidence: chances from ").append(outcome.topForZone())
                    .append(", conceded from ").append(outcome.topAgainstZone());
        entry.append(" · weakest: ").append(weakest);
        d.portfolioEntry = entry.toString();
        return d;
    }

    private static String challengeFor(String weakest, SquadBuilder.Analysis an) {
        if ("balance".equals(weakest))
            return "Width L" + an.widthLeft + " vs R" + an.widthRight + " and rest defence "
                    + an.restDefence + " — where does the opponent attack you first?";
        if ("budget use".equals(weakest))
            return "Wages " + an.wageTotal + "/" + SquadBuilder.WAGE_CAP + ", fees " + an.feeTotal
                    + "/" + SquadBuilder.FEE_BUDGET + " — which unit buys the least football?";
        if ("chemistry".equals(weakest))
            return "Partnerships total " + an.chemistryTotal
                    + " — which two profiles duplicate each other, and which job goes undone?";
        if ("youth pathway".equals(weakest))
            return an.youthStarters + " youth starter(s) — whose development are you trading for today, "
                    + "and is today worth it?";
        return "Average fit " + an.avgFit + " — which slot is a reputation pick rather than a role pick?";
    }

    /** Append a portfolio entry (newest last, capped) via the store pattern. */
    static void appendPortfolio(KeyValueStore store, String entry) {
        if (store == null || entry == null || entry.isEmpty()) return;
        String raw = store.get(PORTFOLIO_KEY, "");
        List<String> lines = new ArrayList<>();
        if (raw != null && !raw.isEmpty())
            for (String l : raw.split("\n", -1)) if (!l.isEmpty()) lines.add(l);
        lines.add(entry);
        while (lines.size() > 50) lines.remove(0);
        store.put(PORTFOLIO_KEY, String.join("\n", lines));
    }

    static List<String> portfolio(KeyValueStore store) {
        List<String> out = new ArrayList<>();
        if (store == null) return out;
        String raw = store.get(PORTFOLIO_KEY, "");
        if (raw != null && !raw.isEmpty())
            for (String l : raw.split("\n", -1)) if (!l.isEmpty()) out.add(l);
        return out;
    }

    private static double clamp5(double v) { return Math.max(0, Math.min(5, v)); }
    private static String oneDecimal(double v) {
        return String.valueOf(Math.round(v * 10) / 10.0);
    }
}
