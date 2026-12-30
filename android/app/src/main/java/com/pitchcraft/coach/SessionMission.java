package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Session Designer mission mode (upgrade lane 5, 12 Dec 2026): "Design it
 * before we show you". Pure Java, no Android / org.json, JVM-testable.
 *
 * The learner commits to a session shape BEFORE the engine plan is revealed:
 * a progression ordering, one constraint plus the player behaviour it should
 * provoke, and success criteria (required in mission mode). The reveal is a
 * diff against that attempt, not a verdict: matched / differs + why. The
 * existing Coach's-check lines are passed in as explanations.
 *
 * Honesty: rubric lines here are DETERMINISTIC coherence checks (token
 * overlap, ordering, observability markers) and are labelled as such. They
 * do not measure coaching quality. A Coach K estimate is a separate, labelled
 * entry (a prompt to take to Coach K); no estimate is fabricated here.
 */
final class SessionMission {

    static final String COUNT_KEY = "session.mission.count.v1";

    /* ---------- progression choices the learner predicts ---------- */

    static final class Ladder {
        final String id; final String label; final List<String> phases;
        Ladder(String id, String label, String... phases) {
            this.id = id; this.label = label;
            this.phases = Arrays.asList(phases);
        }
    }

    // Phase vocabulary shared with the engine's step kinds (see phaseOf).
    static final Ladder UNOPPOSED_FIRST = new Ladder("unopposed-opposed-game",
            "Unopposed → opposed → game (groove it, pressure it, play it)",
            "unopposed", "opposed", "game");
    static final Ladder GAME_FIRST = new Ladder("game-correct-replay",
            "Game → correct → replay the game (the game teaches first)",
            "game", "opposed", "game");
    static final Ladder OPPOSED_ONLY = new Ladder("opposed-game",
            "Opposed practice → game (no unopposed block)",
            "opposed", "game");
    static final List<Ladder> LADDERS = Arrays.asList(UNOPPOSED_FIRST, GAME_FIRST, OPPOSED_ONLY);

    static Ladder ladder(String id) {
        for (Ladder l : LADDERS) if (l.id.equals(id)) return l;
        return null;
    }

    /** Engine step kind -> mission phase; null = not part of the shape (activation, added drills). */
    static String phaseOf(String stepKind) {
        if (stepKind == null) return null;
        switch (stepKind) {
            case "technique": return "unopposed";
            case "skill": case "correct": return "opposed";
            case "game": case "replay": case "freeplay": return "game";
            default: return null;
        }
    }

    /** Deduped consecutive phases of a plan, in order. */
    static List<String> planPhases(List<String> stepKinds) {
        List<String> out = new ArrayList<>();
        if (stepKinds == null) return out;
        for (String k : stepKinds) {
            String p = phaseOf(k);
            if (p != null && (out.isEmpty() || !out.get(out.size() - 1).equals(p))) out.add(p);
        }
        return out;
    }

    /* ---------- the learner's attempt (committed before reveal) ---------- */

    static final class Attempt {
        String ladderId = "";
        String constraint = "";
        String predictedBehaviour = "";
        String successCriteria = "";
    }

    /** Empty = ready to reveal. Success criteria are REQUIRED in mission mode. */
    static String validate(Attempt a) {
        if (a == null || ladder(a.ladderId) == null) return "Pick the progression shape you expect first.";
        if (nz(a.constraint).trim().length() < 8)
            return "Name one constraint you would set (8+ characters) — e.g. a touch limit, a smaller area, a scoring rule.";
        if (nz(a.predictedBehaviour).trim().length() < 12)
            return "Predict the player behaviour that constraint should provoke (12+ characters).";
        if (nz(a.successCriteria).trim().length() < 12)
            return "Success criteria are required in mission mode: what will you count or see if it worked? (12+ characters)";
        return "";
    }

    /* ---------- scaffolding fades with mission count ---------- */

    /** 0 = guided (worked example + full prompts), 1 = prompts, 2 = labels, 3 = unaided. */
    static int scaffoldLevel(int missionCount) {
        if (missionCount <= 0) return 0;
        if (missionCount == 1) return 1;
        if (missionCount == 2) return 2;
        return 3;
    }

    static boolean showWorkedExample(int missionCount) { return scaffoldLevel(missionCount) == 0; }

    /** Prompt lines shown above the attempt fields; fewer as scaffolding fades. */
    static List<String> prompts(int missionCount) {
        switch (scaffoldLevel(missionCount)) {
            case 0: return Arrays.asList(
                    "1 · Shape: does this problem need unopposed grooving first, or should the game teach first?",
                    "2 · Constraint: change ONE thing (space, touches, numbers, scoring) so the wanted behaviour is the easy option.",
                    "3 · Prediction: what will players do differently because of that constraint?",
                    "4 · Success: what will you count or see? Name a number or an observable moment.");
            case 1: return Arrays.asList(
                    "Shape first, then one constraint and the behaviour it should provoke.",
                    "Success criteria: countable or observable, not a feeling.");
            case 2: return Arrays.asList("Design it before we show you.");
            default: return new ArrayList<>();
        }
    }

    /** One fully-annotated worked example, authored and labelled as such. Shown first mission only. */
    static List<String> workedExample() {
        return Arrays.asList(
                "Worked example (authored by Trequo, not your session) — read the annotations, then design yours.",
                "Problem: “We lose the ball within 5 seconds of winning it — nobody offers a forward option.”",
                "Shape chosen: game → correct → replay. Annotation: this is a decision/behaviour problem, so the game exposes it first; unopposed passing would groove a technique the players may already have.",
                "Constraint: a goal only counts if the attack started with a regain and reached the final third in under 8 seconds. Annotation: the scoring rule makes the forward option valuable, so support runners sprint ahead instead of dropping safe.",
                "Predicted behaviour: the nearest two players offer forward angles immediately after a regain; the ball-winner looks up before the second touch.",
                "Success criteria: count regains that become a final-third entry within 8 seconds — 6 or more in the final game means it worked. Annotation: countable in the game form, not in a drill.",
                "What the reveal would diff: if the engine plan instead opened unopposed, that difference is the lesson — ask whether technique or decisions were really the limiter.");
    }

    /* ---------- reveal diff: matched / differs + why ---------- */

    static final class DiffLine {
        final boolean matched; final String text;
        DiffLine(boolean matched, String text) { this.matched = matched; this.text = text; }
    }

    private static final String[] CONSTRAINT_CUES = {
            "touch", "second", "area", "space", "pitch", "zone", "number", "overload",
            "underload", "score", "goal counts", "point", "rule", "limit", "width", "narrow"};

    static boolean constraintIsConcrete(String constraint) {
        String c = nz(constraint).toLowerCase(Locale.ROOT);
        for (String cue : CONSTRAINT_CUES) if (c.contains(cue)) return true;
        return c.matches(".*\\d.*");
    }

    /**
     * @param stepKinds engine plan step kinds in order
     * @param checkTexts existing Coach's-check lines, reused as explanations
     */
    static List<DiffLine> diff(Attempt a, List<String> stepKinds, List<String> checkTexts) {
        List<DiffLine> out = new ArrayList<>();
        Ladder predicted = a == null ? null : ladder(a.ladderId);
        List<String> actual = planPhases(stepKinds);
        if (predicted != null) {
            if (predicted.phases.equals(actual)) {
                out.add(new DiffLine(true, "Progression matched: you predicted "
                        + join(predicted.phases) + " and the plan runs exactly that shape."));
            } else {
                out.add(new DiffLine(false, "Progression differs: you predicted "
                        + join(predicted.phases) + "; the plan runs " + join(actual)
                        + ". Why it matters: opening unopposed grooves technique but delays decisions; "
                        + "opening in the game exposes the behaviour but can overwhelm a missing technique. "
                        + "Which was the real limiter in your problem?"));
            }
        }
        if (a != null && constraintIsConcrete(a.constraint)) {
            out.add(new DiffLine(true, "Constraint is concrete (“" + a.constraint.trim()
                    + "”) — it changes space, time, numbers or scoring, so it can actually provoke behaviour. "
                    + "The engine does not set your constraint for you: write it into the step details so it survives into the session."));
        } else if (a != null) {
            out.add(new DiffLine(false, "Constraint differs from a working constraint: “"
                    + nz(a.constraint).trim() + "” names no space/time/numbers/scoring lever the players can feel. "
                    + "Re-write it as a rule they cannot ignore, then add it to the step details."));
        }
        if (a != null && !nz(a.predictedBehaviour).trim().isEmpty()) {
            out.add(new DiffLine(true, "Your predicted behaviour is on record: “"
                    + a.predictedBehaviour.trim() + "” — the post-session review is where you check it against what you saw."));
        }
        if (a != null && !nz(a.successCriteria).trim().isEmpty()) {
            out.add(new DiffLine(true, "Success criteria saved with the plan: “"
                    + a.successCriteria.trim() + "” — judge the session by this, not by how the drills felt."));
        }
        if (checkTexts != null) {
            for (String c : checkTexts) {
                if (c != null && !c.trim().isEmpty())
                    out.add(new DiffLine(true, "Coach's check (explanation): " + c.trim()));
            }
        }
        return out;
    }

    /* ---------- rubric: deterministic coherence only, labelled ---------- */

    static final class RubricLine {
        final String axis; final boolean pass; final String text;
        RubricLine(String axis, boolean pass, String text) {
            this.axis = axis; this.pass = pass; this.text = text;
        }
    }

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "the", "and", "with", "that", "this", "they", "them", "then", "when", "will",
            "from", "into", "after", "before", "players", "player", "ball", "session"));

    static Set<String> contentTokens(String s) {
        Set<String> out = new HashSet<>();
        for (String w : nz(s).toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (w.length() >= 4 && !STOP.contains(w)) out.add(w);
        }
        return out;
    }

    static boolean observable(String success) {
        String s = nz(success).toLowerCase(Locale.ROOT);
        return s.matches(".*\\d.*") || s.contains("count") || s.contains("see ")
                || s.contains("times") || s.contains("every") || s.contains("at least");
    }

    /**
     * Objective–constraint–progression coherence. Every line is a deterministic
     * text/shape check — labelled in the UI as such; it is NOT a judgement of
     * coaching quality and NOT a Coach K estimate.
     */
    static List<RubricLine> rubric(String problem, Attempt a, List<String> stepKinds) {
        List<RubricLine> out = new ArrayList<>();
        if (a == null) return out;
        Set<String> shared = contentTokens(problem);
        shared.retainAll(contentTokens(a.successCriteria + " " + a.predictedBehaviour));
        out.add(new RubricLine("objective", !shared.isEmpty(),
                shared.isEmpty()
                        ? "Objective link: your success criteria / predicted behaviour share no content word with the problem — check you are training the problem you named."
                        : "Objective link: your criteria/behaviour speak to the problem (shared: " + join(new ArrayList<>(shared)) + ")."));
        boolean concrete = constraintIsConcrete(a.constraint);
        out.add(new RubricLine("constraint", concrete,
                concrete ? "Constraint lever: concrete (space/time/numbers/scoring)."
                        : "Constraint lever: no concrete lever named — players cannot feel it."));
        Set<String> link = contentTokens(a.constraint);
        link.retainAll(contentTokens(a.predictedBehaviour));
        out.add(new RubricLine("constraint-behaviour", !link.isEmpty() || concrete,
                !link.isEmpty()
                        ? "Constraint → behaviour link is explicit (shared: " + join(new ArrayList<>(link)) + ")."
                        : concrete
                            ? "Constraint → behaviour: lever is concrete; make the causal link explicit in your prediction next time."
                            : "Constraint → behaviour: neither a concrete lever nor an explicit link."));
        List<String> phases = planPhases(stepKinds);
        boolean endsGame = !phases.isEmpty() && "game".equals(phases.get(phases.size() - 1));
        out.add(new RubricLine("progression", endsGame,
                endsGame ? "Progression ends in a game form — the theme can transfer."
                        : "Progression does not end in a game form — transfer is at risk."));
        boolean obs = observable(a.successCriteria);
        out.add(new RubricLine("success", obs,
                obs ? "Success criteria are observable/countable."
                        : "Success criteria name nothing countable or observable — add a number or a moment you can see."));
        return out;
    }

    static int rubricPassed(List<RubricLine> lines) {
        int n = 0;
        if (lines != null) for (RubricLine l : lines) if (l.pass) n++;
        return n;
    }

    /** Labelled Coach K estimate entry: a prompt to take to Coach K. No estimate is made here. */
    static String coachKPrompt(String problem, Attempt a, List<String> stepKinds) {
        Ladder l = a == null ? null : ladder(a.ladderId);
        return "Coach K estimate (separate from the deterministic checks above — ask Coach K, "
                + "this screen does not estimate): “Judge my session design. Problem: " + nz(problem).trim()
                + " My predicted shape: " + (l == null ? "(none)" : l.label)
                + ". My constraint: " + (a == null ? "" : nz(a.constraint).trim())
                + ". Behaviour I predicted: " + (a == null ? "" : nz(a.predictedBehaviour).trim())
                + ". Success criteria: " + (a == null ? "" : nz(a.successCriteria).trim())
                + ". The revealed plan runs: " + join(planPhases(stepKinds))
                + ". Where is my design weakest, and what would you change first?”";
    }

    /* ---------- evidence filed via PracticeTask store (fields only; pure) ---------- */

    static String evidenceTitle(String problem) {
        String p = nz(problem).trim();
        if (p.length() > 60) p = p.substring(0, 57) + "...";
        return "Session-design mission — " + p;
    }

    static String evidenceInstruction(Attempt a, int passed, int total) {
        return "You designed before the reveal (deterministic coherence " + passed + "/" + total
                + " — a text/shape check, not a coaching grade). Constraint: "
                + (a == null ? "" : nz(a.constraint).trim())
                + " Predicted behaviour: " + (a == null ? "" : nz(a.predictedBehaviour).trim());
    }

    static String evidenceCheck(Attempt a) {
        return "After the session, log whether your success criteria were met: "
                + (a == null ? "" : nz(a.successCriteria).trim());
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private static String join(List<String> xs) {
        if (xs == null || xs.isEmpty()) return "(no shaped steps)";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < xs.size(); i++) {
            if (i > 0) sb.append(" → ");
            sb.append(xs.get(i));
        }
        return sb.toString();
    }
}
