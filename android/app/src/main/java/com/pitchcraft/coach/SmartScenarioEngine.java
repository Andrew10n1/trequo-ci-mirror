package com.pitchcraft.coach;

/* Intelligent scenario reasoning over AUTHORED board templates only (2026-11-29).
   Pure Java: no Android, no persistence, no network, no AI call. Every line this
   class returns is either a tag from DrillLinkData / the template's own name or a
   geometric fact computed from stored coordinates. It never invents a player, a
   match event, a weakness, a coaching outcome or a success score. A "match" is a
   keyword overlap, not a claim that a scenario is right for the coach. */

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class SmartScenarioEngine {

    /* ---------- value objects: plain data parsed from the authored assets ---------- */

    static final class Marker {
        final double x; final double y; final int number;
        Marker(double x, double y, int number) { this.x = x; this.y = y; this.number = number; }
    }

    static final class Arrow {
        final String type; final double x1; final double y1; final double x2; final double y2;
        Arrow(String type, double x1, double y1, double x2, double y2) {
            this.type = type; this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2;
        }
    }

    static final class Phase {
        final String name;
        final List<Marker> us;
        final List<Marker> them;
        final List<Arrow> arrows;
        final int cones;
        Phase(String name, List<Marker> us, List<Marker> them, List<Arrow> arrows, int cones) {
            this.name = name;
            this.us = Collections.unmodifiableList(us);
            this.them = Collections.unmodifiableList(them);
            this.arrows = Collections.unmodifiableList(arrows);
            this.cones = cones;
        }
    }

    static final class Template {
        final String name;
        final List<Phase> phases;
        Template(String name, List<Phase> phases) {
            this.name = name;
            this.phases = Collections.unmodifiableList(phases);
        }
    }

    /* ---------- selection: keyword overlap with the template's own authored name ---------- */

    static final class Match {
        final Template template;
        final List<String> sharedTags;
        Match(Template template, List<String> sharedTags) {
            this.template = template;
            this.sharedTags = Collections.unmodifiableList(sharedTags);
        }
    }

    static Match match(List<Template> templates, String problem, List<String> problemTags) {
        if (templates == null || templates.isEmpty() || problemTags == null || problemTags.isEmpty()) return null;
        Match best = null;
        for (Template t : templates) {
            if (t == null) continue;
            List<String> own = DrillLinkData.problemTags(t.name); // authored name, not a hand-made mapping
            Set<String> shared = new LinkedHashSet<>();
            for (String tag : own) if (problemTags.contains(tag)) shared.add(tag);
            if (shared.isEmpty()) continue;
            if (best == null || shared.size() > best.sharedTags.size()) best = new Match(t, new ArrayList<>(shared));
        }
        return best;
    }

    /* ---------- constraints and opponent shape, computed from authored coordinates ---------- */

    static List<String> constraints(Phase solution, String bandLabel, int squad) {
        List<String> out = new ArrayList<>();
        if (solution == null) return out;
        out.add("Authored solution: " + solution.us.size() + " of your markers, "
                + solution.them.size() + " opponent markers, " + solution.arrows.size()
                + " arrows" + (solution.cones > 0 ? ", " + solution.cones + " cones" : "") + ".");
        int[] thirds = thirds(solution.us);
        out.add("Your markers by pitch third in the authored phase: " + thirds[0] + " defensive, "
                + thirds[1] + " middle, " + thirds[2] + " attacking (template coordinates).");
        if (squad > 0 && solution.us.size() > squad) {
            out.add("The template shows " + solution.us.size() + " of your markers; you set " + squad
                    + " players. The template states no age band — scale the numbers yourself.");
        } else if (bandLabel != null && !bandLabel.isEmpty()) {
            out.add("You set " + bandLabel + "; the template states no age band, so no age fit is claimed.");
        }
        return out;
    }

    /* No reaction is claimed: only the opponent's authored shape and its measured distance
       to the authored pass destinations are reported. If both phases hold the opponent
       still, that is stated plainly instead of inventing movement. */
    static List<String> opponentResponse(Phase setup, Phase solution) {
        List<String> out = new ArrayList<>();
        if (solution == null) return out;
        int[] thirds = thirds(solution.them);
        out.add("Opponent shape in the authored solution: " + thirds[0] + " defensive, "
                + thirds[1] + " middle, " + thirds[2] + " attacking third.");
        if (setup != null && sameMarkers(setup.them, solution.them)) {
            out.add("The authored phases do not move the opponent; the response shown is their shape, not a claimed reaction.");
        } else {
            out.add("Opponent markers change between the two authored phases; compare the phase views for the movement.");
        }
        int shown = 0;
        for (Arrow a : solution.arrows) {
            if (!"pass".equals(a.type) || shown >= 2) continue;
            Marker nearest = null; double best = Double.MAX_VALUE;
            for (Marker m : solution.them) {
                double d = distance(m.x, m.y, a.x2, a.y2);
                if (d < best) { best = d; nearest = m; }
            }
            if (nearest != null) {
                out.add("Authored pass ends at (" + coord(a.x2) + "," + coord(a.y2)
                        + "); nearest opponent is #" + nearest.number + " at ("
                        + coord(nearest.x) + "," + coord(nearest.y) + "), " + coord(best) + " units away.");
                shown++;
            }
        }
        return out;
    }

    /* ---------- evaluation of a COACH'S PROPOSED phase against the authored phase ---------- */

    static final class Evaluation {
        final List<String> lines;
        Evaluation(List<String> lines) { this.lines = Collections.unmodifiableList(lines); }
    }

    /* A measurement, never a verdict: matching shirt numbers within 6 template units,
       marker counts and arrow-type counts. No score, no mastery, no success claim. */
    static Evaluation evaluate(Phase authored, Phase proposed) {
        List<String> out = new ArrayList<>();
        if (authored == null || proposed == null) {
            return new Evaluation(Collections.singletonList("Nothing to compare yet — draw a phase on the board first."));
        }
        int comparable = 0, close = 0;
        for (Marker am : authored.us) {
            Marker pm = find(proposed.us, am.number);
            if (pm == null) continue;
            comparable++;
            if (distance(am.x, am.y, pm.x, pm.y) <= 6) close++;
        }
        out.add("With matching shirt numbers, " + close + " of " + comparable
                + " of your markers are within 6 template units of the authored positions.");
        out.add("Counts: your phase " + proposed.us.size() + " of your markers / " + proposed.them.size()
                + " opponents / " + proposed.arrows.size() + " arrows; authored phase "
                + authored.us.size() + " / " + authored.them.size() + " / " + authored.arrows.size() + ".");
        out.add("Position comparison with an authored template only — not a claim that the solution is tactically correct.");
        return new Evaluation(out);
    }

    /* ---------- a decision question per authored phase (audit fix #28) ---------- */

    static final class DecisionQuestion {
        final String question;
        final List<String> cues;
        /** One option per authored arrow, plus "Hold the shape" when the phase has none. */
        final List<String> options;
        /** One measurement per option, in the same order — never a right/wrong verdict. */
        final List<String> feedback;
        DecisionQuestion(String question, List<String> cues, List<String> options, List<String> feedback) {
            this.question = question;
            this.cues = Collections.unmodifiableList(cues);
            this.options = Collections.unmodifiableList(options);
            this.feedback = Collections.unmodifiableList(feedback);
        }
    }

    /**
     * A decision question for one authored phase: the cues are measured facts from the
     * template's own coordinates (thirds, marker counts, nearest opponent to each authored
     * destination), the options are the authored arrows themselves, and the feedback for
     * each option is the geometry of that choice — where it ends, and how close the nearest
     * opponent is. Nothing here says which option is right: the template shows a solution,
     * it does not grade the coach. Null when the template has no phases.
     */
    static DecisionQuestion decisionQuestion(Template template, int phaseIndex) {
        if (template == null || template.phases.isEmpty()) return null;
        Phase phase = template.phases.get(Math.max(0, Math.min(phaseIndex, template.phases.size() - 1)));
        List<String> cues = new ArrayList<>();
        int[] usThirds = thirds(phase.us);
        int[] themThirds = thirds(phase.them);
        cues.add("Your markers by third: " + usThirds[0] + " defensive, " + usThirds[1] + " middle, "
                + usThirds[2] + " attacking.");
        cues.add("Opponent markers by third: " + themThirds[0] + " defensive, " + themThirds[1] + " middle, "
                + themThirds[2] + " attacking.");
        cues.add("The authored phase has " + phase.arrows.size() + " arrow"
                + (phase.arrows.size() == 1 ? "" : "s") + " and " + phase.cones + " cones.");
        List<String> options = new ArrayList<>();
        List<String> feedback = new ArrayList<>();
        for (Arrow a : phase.arrows) {
            String verb = "pass".equals(a.type) ? "Pass" : "run".equals(a.type) ? "Run" : a.type;
            options.add(verb + " to (" + coord(a.x2) + "," + coord(a.y2) + ")");
            feedback.add(arrowFeedback(a, phase.them));
        }
        if (options.isEmpty()) {
            options.add("Hold the shape");
            feedback.add("No authored arrow leaves this phase, so holding is the only move the template shows.");
        }
        return new DecisionQuestion("From this phase — " + phase.name + " — what do you do?", cues, options, feedback);
    }

    /** Where an arrow ends, and how close the nearest opponent is: a measurement, not a verdict. */
    private static String arrowFeedback(Arrow a, List<Marker> them) {
        String third = a.x2 < 100.0 / 3 ? "defensive" : a.x2 < 200.0 / 3 ? "middle" : "attacking";
        StringBuilder out = new StringBuilder("Ends in the " + third + " third at ("
                + coord(a.x2) + "," + coord(a.y2) + ").");
        Marker nearest = null;
        double best = Double.MAX_VALUE;
        for (Marker m : them) {
            double d = distance(m.x, m.y, a.x2, a.y2);
            if (d < best) { best = d; nearest = m; }
        }
        if (nearest != null) {
            out.append(" Nearest opponent is #").append(nearest.number).append(", ")
                    .append(coord(best)).append(" units away.");
        } else {
            out.append(" No opponent marker is placed in this phase.");
        }
        return out.toString();
    }

    /* ---------- plan coverage: which authored theme the generated drills actually train ---------- */

    static List<String> planCoverage(Match match, List<String> drillIds) {
        List<String> out = new ArrayList<>();
        if (match == null) return out;
        Set<String> covered = new LinkedHashSet<>();
        List<String> names = new ArrayList<>();
        if (drillIds != null) {
            for (String id : drillIds) {
                DrillLinkData.DrillLink e = DrillLinkData.entry(id);
                if (e == null) continue;
                for (String p : e.problems) {
                    if (match.sharedTags.contains(p)) { covered.add(p); names.add(e.name + " · " + p); }
                }
            }
        }
        if (!names.isEmpty()) out.add("Your plan covers: " + join(names, 3) + ".");
        for (String tag : match.sharedTags) {
            if (!covered.contains(tag)) out.add("No drill in this plan is tagged for '" + tag
                    + "', the theme shared with this template — judge that gap yourself.");
        }
        return out;
    }

    /* ---------- helpers ---------- */

    private static Marker find(List<Marker> markers, int number) {
        for (Marker m : markers) if (m.number == number) return m;
        return null;
    }

    private static boolean sameMarkers(List<Marker> a, List<Marker> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            Marker x = a.get(i), y = b.get(i);
            if (x.number != y.number || distance(x.x, x.y, y.x, y.y) > 0.01) return false;
        }
        return true;
    }

    private static int[] thirds(List<Marker> markers) {
        int[] out = new int[3];
        for (Marker m : markers) out[m.x < 100.0 / 3 ? 0 : m.x < 200.0 / 3 ? 1 : 2]++;
        return out;
    }

    private static double distance(double x1, double y1, double x2, double y2) {
        double dx = x1 - x2, dy = y1 - y2;
        return Math.sqrt(dx * dx + dy * dy);
    }

    private static String coord(double v) { return Math.round(v) == v ? Integer.toString((int) Math.round(v)) : String.format(java.util.Locale.ROOT, "%.1f", v); }

    private static String join(List<String> items, int max) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size() && i < max; i++) {
            if (i > 0) b.append(", ");
            b.append(items.get(i));
        }
        if (items.size() > max) b.append(" +").append(items.size() - max).append(" more");
        return b.toString();
    }

    private SmartScenarioEngine() {}
}
