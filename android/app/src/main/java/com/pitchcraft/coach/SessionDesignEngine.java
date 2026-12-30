package com.pitchcraft.coach;

/* Session Designer engine, native port of js/session-design.js (2026-11-25, Instinct).
   Pure Java with no Android or org.json dependencies, so it can be unit-tested
   on the JVM. The persistence/handoff boundary lives in SessionDesignStore.
   Keep behavior in sync with the web engine. */

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class SessionDesignEngine {

    /* ---------- age bands (curriculum l4-10, l4-18; numeric caps are heuristics) ---------- */

    static final class AgeBand {
        final String id; final String label; final int maxBlock; final String note;
        AgeBand(String id, String label, int maxBlock, String note) {
            this.id = id; this.label = label; this.maxBlock = maxBlock; this.note = note;
        }
    }

    static final List<AgeBand> AGE_BANDS = Collections.unmodifiableList(Arrays.asList(
        new AgeBand("u9", "U8–U10", 12, "A ball for every child, many small games."),
        new AgeBand("u11", "U11–U13", 15, "Small-sided games remain the development engine (l4-3)."),
        new AgeBand("u15", "U14–U16", 20, "Full themes, longer opposed work; keep games representative (l6-3)."),
        new AgeBand("adult", "U17+ / Adult", 25, "Phase-of-play and tactical periodization scales (l7-2).")
    ));

    /* ---------- approaches: both are first-class, the coach chooses ---------- */

    static final class Approach {
        final String id; final String label; final String source; final String bestFor; final List<String> steps;
        Approach(String id, String label, String source, String bestFor, String... steps) {
            this.id = id; this.label = label; this.source = source; this.bestFor = bestFor;
            this.steps = Collections.unmodifiableList(Arrays.asList(steps));
        }
    }

    static final Approach GAME_FIRST = new Approach("game-first",
        "Game first (diagnose → correct → replay)",
        "Seeger, “Spielnahes Fußballtraining” (l3-1) · correction cycle (l4-21) · Wein, decisions before techniques (l4-19)",
        "Decision-making, game-reading and behaviour problems — the game itself is the teacher.",
        "activation", "game", "correct", "replay");

    static final Approach LADDER = new Approach("ladder",
        "Progression ladder (technique → opposed → game)",
        "l6-6 “Playing versus Practicing” · l4-9 “IDEA and Shaping”",
        "The group lacks the technique to attempt the behaviour at all — groove it, then pressure it, then play.",
        "activation", "technique", "skill", "game");

    static Approach approach(String id) {
        return "ladder".equals(id) ? LADDER : GAME_FIRST;
    }

    /* ---------- steps ---------- */

    static final String[] COACH_PLAN_KEYS = {"diagnosis", "constraints", "progression", "regression", "evaluation", "matchTransfer"};
    static final String[] COACH_PLAN_LABELS = {"Diagnosis (what you think the problem is)", "Constraints you will set", "Progression", "Regression", "How you will evaluate it", "How it should transfer to the match"};
    static final String[] COACH_STEP_KEYS = {"area", "equipment", "rules", "scoring", "workRest"};
    static final String[] COACH_STEP_LABELS = {"Area", "Equipment", "Rules", "Scoring", "Work / rest"};

    static final class Step {
        String step; String label; int minutes; String kind; String name; String detail;
        String drillId; Integer players; List<String> lessonIds = new ArrayList<>();
        // optional coach-written step detail (Nov 26 2026, Instinct): the coach's own words, never source evidence.
        // keys: area, equipment, rules, scoring, workRest
        java.util.Map<String, String> coachExtra = new java.util.LinkedHashMap<>();
        int hiddenRelaxed; // empty steps: older/bigger-group drills hidden by the strict filters
        List<String> points = new ArrayList<>(); List<String> alternatives = new ArrayList<>();
    }

    static final class CheckLine {
        final String level; final String text; final boolean sourced;
        CheckLine(String level, String text, boolean sourced) {
            this.level = level; this.text = text; this.sourced = sourced;
        }
    }

    static final class ReviewContext {
        String source; String principle; String interpretation; String rival;
        String disconfirming; String measure;
    }

    static final class Plan {
        List<Step> steps = new ArrayList<>();
        List<CheckLine> checks = new ArrayList<>();
        List<String> tags = new ArrayList<>();
        List<String> relaxNotes = new ArrayList<>();
        Approach approachMeta;
        String approach;
        ReviewContext reviewContext; // set on imported drafts only
        boolean imported;
        boolean shortOk; // coach marked the shorter plan as deliberate
        // persistence + coach-authored fields (Nov 26 2026, Instinct); none of these come from sources
        String sid;                          // stable id of a saved session, assigned by the store on first save
        String coachObjective = "";          // the coach's own words, shown apart from source-backed drill text
        String coachSuccess = "";
        String coachReflection = "";
        // The daily issue this plan is: its date and its four parts (owner,
        // 3 Dec 2026). Parts not filled yet stay empty — the plan stays open
        // and the session screen adds them later. Never invented.
        String date = "";
        String lessonId = "";
        String matchRef = "";
        String decision = "";
        String debrief = "";
        // optional coach-written plan depth (own words, not source evidence). keys: see COACH_PLAN_KEYS
        java.util.Map<String, String> coachExtra = new java.util.LinkedHashMap<>();
        boolean legacyRestore;               // reopened from an older save that stored only names and minutes
    }

    static final class Input {
        String problem = "";
        String approach = "game-first";
        String band = "u15";
        int minutes = 75;
        int squad = 12;
    }

    /* Import contract (2026-11-25, Instinct), native twin of SessionDesign.importDraft.
       JSON parsing lives in SessionDesignStore; the engine sees this struct only.
       Rules: stored as an editable plan in the session-design store only;
       pitchcraft.session.v1 is never read or written; existing plans are never
       overwritten; explicit steps keep the caller's order (variable/game-first
       orderings are first-class); unknown drillIds degrade to text steps. */
    static final class Draft {
        int version = 1;                 // required, must be 1
        String source;                   // e.g. "match-review"
        String problem;                  // required, >= 12 chars
        String principle;                // required, >= 8 chars
        String interpretation;           // optional
        String rival;                    // optional
        String disconfirming;            // optional
        String measure;                  // optional
        String date; String lessonId; String matchRef; String decision; String debrief; // the issue fields, optional
        String approach;                 // optional, default game-first
        String band; int minutes; int squad; // optional
        List<DraftStep> steps;           // optional explicit steps, any order
    }

    static final class DraftStep {
        String name; int minutes; String detail; String drillId;
    }

    /* ---------- helpers ---------- */

    private static AgeBand band(String id) {
        for (AgeBand b : AGE_BANDS) if (b.id.equals(id)) return b;
        return AGE_BANDS.get(1); // u11
    }

    private static boolean fitsAge(DrillLinkData.DrillLink e, String bandId) {
        if (bandId == null) return true;
        List<String> order = DrillLinkData.AGE_BANDS;
        return order.indexOf(e.ageFrom) <= order.indexOf(bandId);
    }

    private static boolean fitsSquad(int players, int squad) {
        return squad <= 0 || players <= squad;
    }

    private static final class Ranked {
        final DrillLinkData.DrillLink entry; final int score;
        Ranked(DrillLinkData.DrillLink entry, int score) { this.entry = entry; this.score = score; }
    }

    /* Rank drills for a problem: keyword hits drive the base score, matching the
       requested stage adds 3, representative game forms get +1 (Seeger). */
    private static List<Ranked> rankDrills(String problemText, String band, int squad,
                                           String stage, boolean relaxed) {
        final List<String> tags = DrillLinkData.problemTags(problemText);
        List<Ranked> out = new ArrayList<>();
        for (DrillLinkData.DrillLink e : DrillLinkData.forProblems(tags)) {
            int hits = 0;
            for (String p : e.problems) if (tags.contains(p)) hits++;
            int score = hits * 2;
            if (stage != null && e.stages.contains(stage)) score += 3;
            if (e.stages.contains("game")) score += 1;
            if (!relaxed && (!fitsAge(e, band) || !fitsSquad(e.players, squad))) continue;
            out.add(new Ranked(e, score));
        }
        out.sort((a, b) -> b.score != a.score
                ? Integer.compare(b.score, a.score) : a.entry.id.compareTo(b.entry.id));
        return out;
    }

    /* ---------- propose ---------- */

    /* opts.allowRelaxed (default false via propose(in)): the coach's explicit
       choice to also consider drills tagged for older or bigger groups. Never
       defaulted on: age fit is a development judgement (bands from l4-10/l4-18),
       so a drill past the chosen band is only ever offered, never substituted. */
    static Plan propose(Input in) { return propose(in, false); }

    static Plan propose(Input in, boolean allowRelaxed) {
        final String problem = in.problem == null ? "" : in.problem.trim();
        final Approach meta = approach(in.approach);
        final AgeBand band = band(in.band);
        final int target = Math.max(30, Math.min(120, in.minutes <= 0 ? 75 : in.minutes));
        final int squad = Math.max(4, Math.min(30, in.squad <= 0 ? 12 : in.squad));
        final Plan plan = new Plan();
        plan.approachMeta = meta;
        plan.approach = meta.id;
        plan.tags = DrillLinkData.problemTags(problem);

        List<Ranked> ranked = rankDrills(problem, band.id, squad, null, false);
        if (ranked.isEmpty() && allowRelaxed) {
            ranked = rankDrills(problem, band.id, squad, null, true);
            if (!ranked.isEmpty()) {
                plan.relaxNotes.add("No drill fit every constraint — age or squad-size filters were relaxed at the coach's explicit choice. Check the flagged steps yourself.");
            }
        }

        final Set<String> used = new HashSet<>();
        List<Ranked> rankedRelaxed = null;   // lazy: only ranked when a strict stage pick fails
        final List<String> relaxedSteps = new ArrayList<>();
        final int n = meta.steps.size();
        final int actMins = Math.max(8, Math.round(target * 0.15f));
        final int bodyMins = target - actMins;
        final int per = Math.round((float) bodyMins / (n - 1));

        for (String stepName : meta.steps) {
            Step s = new Step();
            s.step = stepName;
            switch (stepName) {
                case "activation":
                    s.label = "Activation"; s.minutes = actMins; s.kind = "warmup";
                    s.name = "Themed activation";
                    s.detail = "A warm-up game that already touches the session theme — not a generic jog. Warm-up games can teach (l4-2); load variation protects players (Seeger, cited in the Session Builder's coach check).";
                    s.lessonIds.add("l4-2");
                    plan.steps.add(s);
                    continue;
                case "replay": {
                    Step gameStep = null;
                    for (Step prev : plan.steps) if ("game".equals(prev.step)) { gameStep = prev; break; }
                    s.label = "Replay the game"; s.minutes = per; s.kind = "replay";
                    s.name = gameStep != null && gameStep.drillId != null ? "Replay: " + gameStep.name : "Replay the game form";
                    s.detail = "Same game, same problem — did the correction hold? The correction cycle only counts if the game comes back (l4-21).";
                    s.drillId = gameStep != null ? gameStep.drillId : null;
                    s.lessonIds.add("l4-21");
                    plan.steps.add(s);
                    continue;
                }
                default: break;
            }

            final String stage = "technique".equals(stepName) ? "technique"
                    : "game".equals(stepName) ? "game" : "skill";
            s.label = "technique".equals(stage) ? "Unopposed technique"
                    : "game".equals(stage) ? "Game form"
                    : "correct".equals(stepName) ? "Correction step" : "Opposed skill";

            Ranked chosen = null;
            for (Ranked r : ranked) {
                if (r.entry.stages.contains(stage) && !used.contains(r.entry.id)) { chosen = r; break; }
            }
            Ranked loose = null;
            if (chosen == null && !"game".equals(stage)) {
                for (Ranked r : ranked) {
                    if (!used.contains(r.entry.id)) { loose = r; break; }
                }
                if (loose != null) chosen = loose;
            }
            boolean ageRelaxed = false;
            int hiddenRelaxed = 0;
            if (chosen == null) {
                /* Strict filters left this stage empty (the whole game-form shelf
                   is u12+, so u9/u11 bands hit this often). Drills tagged for older
                   or bigger groups are only offered, never substituted: with
                   allowRelaxed the coach has explicitly asked to see them, and the
                   fill is labelled; without it the empty step counts them so the UI
                   can offer the choice. A technique drill never poses as a game
                   form either way — only a real same-stage drill can fill the step. */
                if (rankedRelaxed == null) rankedRelaxed = rankDrills(problem, band.id, squad, null, true);
                if (allowRelaxed) {
                    for (Ranked r : rankedRelaxed) {
                        if (r.entry.stages.contains(stage) && !used.contains(r.entry.id)) { chosen = r; break; }
                    }
                    ageRelaxed = chosen != null;
                    if (chosen != null) relaxedSteps.add(s.label);
                } else {
                    for (Ranked r : rankedRelaxed) {
                        if (r.entry.stages.contains(stage) && !used.contains(r.entry.id)) hiddenRelaxed++;
                    }
                }
            }
            if (chosen == null) {
                s.minutes = per; s.kind = "empty";
                String hiddenNote = hiddenRelaxed > 0
                        ? " " + hiddenRelaxed + (hiddenRelaxed == 1 ? " drill" : " drills")
                          + " tagged for older or bigger groups would fit this stage — hidden because of the age band or squad size you set. Your call whether they suit your players."
                        : "";
                s.hiddenRelaxed = hiddenRelaxed;
                if ("game".equals(stage)) {
                    s.name = "No game-form drill found";
                    s.detail = "The library has no game-like drill tagged for this problem and these constraints — write the game form yourself (constraints and scoring make it spielnah, l3-1) or loosen age/squad." + hiddenNote;
                } else {
                    s.name = "No linked drill found";
                    s.detail = "The library has no drill tagged for this problem yet. Write this step yourself or broaden the problem description." + hiddenNote;
                }
                plan.steps.add(s);
                continue;
            }
            used.add(chosen.entry.id);
            s.minutes = Math.min(per, band.maxBlock + ("game".equals(stage) ? 5 : 0));
            s.kind = "drill";
            s.name = chosen.entry.name;
            s.drillId = chosen.entry.id;
            s.players = chosen.entry.players;
            s.detail = chosen.entry.linkWhy + (loose != null
                    ? " (closest available fit — this drill is tagged " + String.join("/", chosen.entry.stages)
                      + ", not " + s.label.toLowerCase(Locale.ROOT) + " — adapt it yourself)"
                    : "")
                    + (ageRelaxed
                      ? " (right stage, but tagged for an older or bigger group — adapt the numbers and space to your players)"
                      : "");
            s.lessonIds.addAll(chosen.entry.lessons);
            s.points.addAll(chosen.entry.points);
            final List<Ranked> pool = ageRelaxed ? rankedRelaxed : ranked;
            for (Ranked r : pool) {
                if (s.alternatives.size() >= 3) break;
                if (!r.entry.id.equals(chosen.entry.id) && !used.contains(r.entry.id)
                        && r.entry.stages.contains(stage)) {
                    s.alternatives.add(r.entry.id);
                }
            }
            plan.steps.add(s);
        }

        if (!relaxedSteps.isEmpty()) {
            plan.relaxNotes.add("Shown at your choice: " + String.join(", ", relaxedSteps)
                    + (relaxedSteps.size() == 1 ? " uses" : " use")
                    + " a drill tagged for an older or bigger group. Adapt numbers and space to your players yourself.");
        }

        int built = 0;
        for (Step s : plan.steps) built += s.minutes;
        int leftover = target - built;
        if (leftover > 10) {
            Step s = new Step();
            s.step = "freeplay"; s.label = "Free play";
            s.minutes = Math.min(leftover, band.maxBlock + 5); s.kind = "freeplay";
            s.name = "Free play / scrimmage";
            s.detail = "Unstructured play — the coach observes and does not steer. Whatever remains of the problem shows up here, and feeds the post-session review.";
            plan.steps.add(s);
        }

        plan.checks = check(plan.steps, target, band, squad, meta.id, problem);
        plan.date = today();
        if (plan.lessonId == null || plan.lessonId.isEmpty()) {
            for (Step s : plan.steps) if (!s.lessonIds.isEmpty()) { plan.lessonId = s.lessonIds.get(0); break; }
        }
        return plan;
    }

    /* ---------- check: honest plan critique, evaluates the FINAL step ---------- */

    private static boolean isGameForm(Step s) {
        if (s == null) return false;
        if ("freeplay".equals(s.step)) return true;
        if (s.drillId == null) return false; // text-only steps are unverified, never a game form
        DrillLinkData.DrillLink e = DrillLinkData.entry(s.drillId);
        return e != null && e.stages.contains("game");
    }

    static List<CheckLine> check(List<Step> steps, int target, AgeBand band, int squad,
                                 String approachId, String problem) {
        return check(steps, target, band, squad, approachId, problem, false);
    }

    /* deliberateShort: the coach explicitly chose a shorter plan, so a small
       shortfall is noted as a choice instead of flagged as a gap. */
    static List<CheckLine> check(List<Step> steps, int target, AgeBand band, int squad,
                                 String approachId, String problem, boolean deliberateShort) {
        List<CheckLine> out = new ArrayList<>();
        int total = 0;
        for (Step s : steps) total += s.minutes;

        final int diff = target - total;
        if (diff == 0) {
            out.add(new CheckLine("ok", "Total " + total + " min matches the " + target + " min target.", false));
        } else if (deliberateShort && diff > 0 && diff <= 15) {
            out.add(new CheckLine("info", "Deliberately " + diff + " min short of the " + target + " min target — coach's choice, noted. (heuristic)", false));
        } else if (Math.abs(diff) <= 10) {
            out.add(new CheckLine("warn", diff > 0
                    ? total + " of " + target + " min allocated — " + diff + " min unassigned. Edit a step's minutes or mark the shorter plan as deliberate. (heuristic)"
                    : "Plan runs " + (-diff) + " min over the " + target + " min target — trim a step's minutes. (heuristic)", false));
        } else {
            out.add(new CheckLine("warn", "Plan totals " + total + " min against a " + target
                    + " min target — edit a step's minutes to close the gap. (heuristic)", false));
        }

        Step last = steps.isEmpty() ? null : steps.get(steps.size() - 1);
        boolean anyGame = false;
        for (Step s : steps) if (isGameForm(s)) { anyGame = true; break; }
        if (last != null && isGameForm(last)) {
            out.add(new CheckLine("ok", "Ends in a representative game form — spielnah, so the theme transfers (Seeger, l3-1).", true));
        } else if (anyGame) {
            out.add(new CheckLine("warn", "The plan contains a game form but does not end on it — finish on the game so the theme transfers (Seeger, l3-1).", true));
        } else {
            out.add(new CheckLine("warn", "No game form in the plan — without a spielnah end, transfer to the match is unlikely (Seeger, l3-1).", true));
        }

        final List<String> tags = DrillLinkData.problemTags(problem);
        final Set<String> behaviour = new HashSet<>(Arrays.asList(
                "decision", "scanning", "pressing", "transition", "compactness", "speed-of-play"));
        final Set<String> technique = new HashSet<>(Arrays.asList("first-touch", "repetition"));
        if ("ladder".equals(approachId) && !Collections.disjoint(tags, behaviour)) {
            out.add(new CheckLine("warn", "This problem is a decision/behaviour problem, and the ladder spends its early minutes unopposed — consider game-first instead (l4-8 guided discovery, l4-19 decisions before techniques, l6-6 when drilling earns its place).", true));
        }
        if ("game-first".equals(approachId) && !Collections.disjoint(tags, technique)) {
            out.add(new CheckLine("info", "A pure technique gap can justify an unopposed block before the game (l6-6, l4-9) — the ladder may fit better here.", true));
        }

        for (Step s : steps) {
            if (!"drill".equals(s.kind) || s.drillId == null) continue;
            DrillLinkData.DrillLink e = DrillLinkData.entry(s.drillId);
            if (e == null) continue;
            if (!fitsAge(e, band.id)) {
                out.add(new CheckLine("warn", "“" + e.name + "” is tagged " + e.ageFrom
                        + " and up — for " + band.label + ", shrink the space and numbers rather than dropping the idea (fit the game to the child). Age tags are heuristics.", false));
            }
            if (!fitsSquad(e.players, squad)) {
                out.add(new CheckLine("warn", "“" + e.name + "” is written for " + e.players
                        + " players but the squad is " + squad + " — run two groups or adapt numbers. (heuristic)", false));
            }
            if (s.minutes > band.maxBlock + 5) {
                out.add(new CheckLine("info", "“" + e.name + "” runs " + s.minutes + " min; for "
                        + band.label + " prefer blocks near " + band.maxBlock + " min with rotations. (heuristic)", false));
            }
        }

        if (tags.isEmpty()) {
            out.add(new CheckLine("info", "Problem description matched no known tags — drill picks are generic. Name what you saw (e.g. “losing the ball 5 seconds after winning it”) for sharper links.", false));
        }
        return out;
    }

    /* ---------- import contract ---------- */

    static Plan importDraft(Draft draft) {
        if (draft == null) throw new IllegalArgumentException("Import draft is missing.");
        if (draft.version != 1) throw new IllegalArgumentException("Unsupported import contract version.");
        final String problem = draft.problem == null ? "" : draft.problem.trim();
        final String principle = draft.principle == null ? "" : draft.principle.trim();
        if (problem.length() < 12) throw new IllegalArgumentException("Imported draft needs the problem under review (12+ characters).");
        if (principle.length() < 8) throw new IllegalArgumentException("Imported draft needs the principle being tested (8+ characters).");

        ReviewContext ctx = new ReviewContext();
        ctx.source = cut(draft.source == null ? "external" : draft.source, 40);
        ctx.principle = principle;
        ctx.interpretation = cut(trim(draft.interpretation), 600);
        ctx.rival = cut(trim(draft.rival), 600);
        ctx.disconfirming = cut(trim(draft.disconfirming), 600);
        ctx.measure = cut(trim(draft.measure), 300);

        Input input = new Input();
        input.problem = problem;
        input.approach = draft.approach;
        input.band = draft.band == null ? "u15" : draft.band;
        input.minutes = draft.minutes <= 0 ? 75 : draft.minutes;
        input.squad = draft.squad <= 0 ? 12 : draft.squad;
        final Approach meta = approach(input.approach);

        Plan plan;
        if (draft.steps != null && !draft.steps.isEmpty()) {
            // explicit steps: preserve the caller's order and content exactly;
            // unknown drill ids degrade to text steps rather than failing
            plan = new Plan();
            plan.approachMeta = meta;
            plan.approach = meta.id;
            plan.tags = DrillLinkData.problemTags(problem);
            int i = 0;
            for (DraftStep ds : draft.steps) {
                if (++i > 10) break;
                Step s = new Step();
                s.step = "imported-" + i;
                DrillLinkData.DrillLink e = ds.drillId == null ? null : DrillLinkData.entry(ds.drillId);
                boolean game = e != null && e.stages.contains("game");
                s.label = e != null ? (game ? "Game form" : "Practice step") : "Practice step";
                s.minutes = Math.max(3, Math.min(60, ds.minutes <= 0 ? 15 : ds.minutes));
                s.kind = e != null ? "drill" : "imported";
                s.name = cut(ds.name == null || ds.name.isEmpty()
                        ? (e != null ? e.name : "Step " + i) : ds.name, 80);
                s.detail = cut(ds.detail == null ? "" : ds.detail, 400);
                s.drillId = e != null ? e.id : null;
                if (e != null) {
                    s.players = e.players;
                    s.lessonIds.addAll(e.lessons);
                    s.points.addAll(e.points);
                }
                plan.steps.add(s);
            }
            plan.checks = check(plan.steps, input.minutes, band(input.band), input.squad, meta.id, problem);
        } else {
            plan = propose(input);
        }
        plan.date = draft.date == null || draft.date.isEmpty() ? today() : draft.date;
        plan.lessonId = draft.lessonId == null ? "" : draft.lessonId;
        plan.matchRef = draft.matchRef == null ? "" : draft.matchRef;
        plan.decision = draft.decision == null ? "" : draft.decision;
        plan.debrief = draft.debrief == null ? "" : draft.debrief;
        if (plan.lessonId.isEmpty()) {
            for (Step s : plan.steps) if (!s.lessonIds.isEmpty()) { plan.lessonId = s.lessonIds.get(0); break; }
        }
        plan.reviewContext = ctx;
        plan.imported = true;
        return plan;
    }

    /** Today's date as yyyy-MM-dd, the session's issue date. */
    static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
    }

    /** "2026-12-03" -> "3 December 2026". Unparseable input is returned unchanged. */
    static String displayDate(String iso) {
        try {
            java.util.Date d = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).parse(iso);
            return new java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale.ENGLISH).format(d);
        } catch (Exception e) {
            return iso == null ? "" : iso;
        }
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }

    private static String cut(String s, int max) {
        return s == null ? "" : (s.length() <= max ? s : s.substring(0, max));
    }

    private SessionDesignEngine() {}
}
