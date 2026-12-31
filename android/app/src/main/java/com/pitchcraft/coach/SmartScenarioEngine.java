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
        return constraints(solution, bandLabel, squad, false);
    }

    /* German residual7: every generated line EN+DE; the EN wording
       is byte-identical to the pre-residual text, canonical tag
       ids and stored names never change. Pure. */
    static List<String> constraints(Phase solution, String bandLabel, int squad, boolean german) {
        List<String> out = new ArrayList<>();
        if (solution == null) return out;
        if (german) {
            out.add("Autorisierte Lösung: " + solution.us.size() + " deiner Marker, "
                    + solution.them.size() + " Gegnermarker, " + solution.arrows.size()
                    + " Pfeile" + (solution.cones > 0 ? ", " + solution.cones + " Hütchen" : "") + ".");
            int[] thirds = thirds(solution.us);
            out.add("Deine Marker nach Spielfelddrittel in der autorisierten Phase: " + thirds[0]
                    + " defensiv, " + thirds[1] + " Mitte, " + thirds[2]
                    + " offensiv (Vorlagen-Koordinaten).");
            if (squad > 0 && solution.us.size() > squad) {
                out.add("Die Vorlage zeigt " + solution.us.size() + " deiner Marker; du hast " + squad
                        + " Spieler eingestellt. Die Vorlage nennt keine Altersklasse — passe die Zahlen selbst an.");
            } else if (bandLabel != null && !bandLabel.isEmpty()) {
                out.add("Du hast " + bandLabel + " eingestellt; die Vorlage nennt keine Altersklasse, also wird keine Alterspassung behauptet.");
            }
            return out;
        }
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

    /** Display label for a shared theme tag (german-residual7):
        the five tags the three authored template names can share
        showed as raw English ids. Ids stay canonical; a tag
        outside the five shows verbatim. Pure. */
    static String themeLabel(String tag, boolean german) {
        if (!german || tag == null) return tag;
        switch (tag) {
            case "build-up": return "Spielaufbau";
            case "compactness": return "Kompaktheit";
            case "mid-block": return "Mittelfeldblock";
            case "pressing": return "Pressing";
            case "counter-attack": return "Konter";
            default: return tag;
        }
    }

    static String themeLabels(List<String> tags, boolean german) {
        List<String> labels = new ArrayList<>();
        if (tags != null) for (String tag : tags) labels.add(themeLabel(tag, german));
        return String.join(", ", labels);
    }

    /* No reaction is claimed: only the opponent's authored shape and its measured distance
       to the authored pass destinations are reported. If both phases hold the opponent
       still, that is stated plainly instead of inventing movement. */
    static List<String> opponentResponse(Phase setup, Phase solution) {
        return opponentResponse(setup, solution, false);
    }

    static List<String> opponentResponse(Phase setup, Phase solution, boolean german) {
        List<String> out = new ArrayList<>();
        if (solution == null) return out;
        int[] thirds = thirds(solution.them);
        if (german) {
            out.add("Gegnerform in der autorisierten Lösung: " + thirds[0] + " defensiv, "
                    + thirds[1] + " Mitte, " + thirds[2] + " offensives Drittel.");
            if (setup != null && sameMarkers(setup.them, solution.them)) {
                out.add("Die autorisierten Phasen bewegen den Gegner nicht; gezeigt wird seine Form, keine behauptete Reaktion.");
            } else {
                out.add("Die Gegnermarker verändern sich zwischen den beiden autorisierten Phasen; vergleiche die Phasenansichten für die Bewegung.");
            }
        } else {
            out.add("Opponent shape in the authored solution: " + thirds[0] + " defensive, "
                    + thirds[1] + " middle, " + thirds[2] + " attacking third.");
            if (setup != null && sameMarkers(setup.them, solution.them)) {
                out.add("The authored phases do not move the opponent; the response shown is their shape, not a claimed reaction.");
            } else {
                out.add("Opponent markers change between the two authored phases; compare the phase views for the movement.");
            }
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
                out.add(german
                        ? "Autorisierter Pass endet bei (" + coord(a.x2) + "," + coord(a.y2)
                                + "); nächster Gegner ist #" + nearest.number + " bei ("
                                + coord(nearest.x) + "," + coord(nearest.y) + "), " + coord(best) + " Einheiten entfernt."
                        : "Authored pass ends at (" + coord(a.x2) + "," + coord(a.y2)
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
        return evaluate(authored, proposed, false);
    }

    static Evaluation evaluate(Phase authored, Phase proposed, boolean german) {
        List<String> out = new ArrayList<>();
        if (authored == null || proposed == null) {
            return new Evaluation(Collections.singletonList(german
                    ? "Noch nichts zu vergleichen — zeichne zuerst eine Phase auf die Tafel."
                    : "Nothing to compare yet — draw a phase on the board first."));
        }
        int comparable = 0, close = 0;
        for (Marker am : authored.us) {
            Marker pm = find(proposed.us, am.number);
            if (pm == null) continue;
            comparable++;
            if (distance(am.x, am.y, pm.x, pm.y) <= 6) close++;
        }
        if (german) {
            out.add("Bei gleichen Trikotnummern sind " + close + " von " + comparable
                    + " deiner Marker innerhalb von 6 Vorlagen-Einheiten der autorisierten Positionen.");
            out.add("Zahlen: deine Phase " + proposed.us.size() + " deiner Marker / " + proposed.them.size()
                    + " Gegner / " + proposed.arrows.size() + " Pfeile; autorisierte Phase "
                    + authored.us.size() + " / " + authored.them.size() + " / " + authored.arrows.size() + ".");
            out.add("Nur ein Positionsvergleich mit einer autorisierten Vorlage — keine Behauptung, dass die Lösung taktisch richtig ist.");
            return new Evaluation(out);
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
        return decisionQuestion(template, phaseIndex, false);
    }

    static DecisionQuestion decisionQuestion(Template template, int phaseIndex, boolean german) {
        if (template == null || template.phases.isEmpty()) return null;
        Phase phase = template.phases.get(Math.max(0, Math.min(phaseIndex, template.phases.size() - 1)));
        List<String> cues = new ArrayList<>();
        int[] usThirds = thirds(phase.us);
        int[] themThirds = thirds(phase.them);
        if (german) {
            cues.add("Deine Marker nach Drittel: " + usThirds[0] + " defensiv, " + usThirds[1] + " Mitte, "
                    + usThirds[2] + " offensiv.");
            cues.add("Gegnermarker nach Drittel: " + themThirds[0] + " defensiv, " + themThirds[1] + " Mitte, "
                    + themThirds[2] + " offensiv.");
            cues.add("Die autorisierte Phase hat " + phase.arrows.size() + " "
                    + (phase.arrows.size() == 1 ? "Pfeil" : "Pfeile") + " und " + phase.cones + " Hütchen.");
        } else {
            cues.add("Your markers by third: " + usThirds[0] + " defensive, " + usThirds[1] + " middle, "
                    + usThirds[2] + " attacking.");
            cues.add("Opponent markers by third: " + themThirds[0] + " defensive, " + themThirds[1] + " middle, "
                    + themThirds[2] + " attacking.");
            cues.add("The authored phase has " + phase.arrows.size() + " arrow"
                    + (phase.arrows.size() == 1 ? "" : "s") + " and " + phase.cones + " cones.");
        }
        List<String> options = new ArrayList<>();
        List<String> feedback = new ArrayList<>();
        for (Arrow a : phase.arrows) {
            String verb = german
                    ? "pass".equals(a.type) ? "Pass" : "run".equals(a.type) ? "Lauf"
                            : "dribble".equals(a.type) ? "Dribbling" : "shot".equals(a.type) ? "Schuss" : a.type
                    : "pass".equals(a.type) ? "Pass" : "run".equals(a.type) ? "Run" : a.type;
            options.add(verb + (german ? " zu (" : " to (") + coord(a.x2) + "," + coord(a.y2) + ")");
            feedback.add(arrowFeedback(a, phase.them, german));
        }
        if (options.isEmpty()) {
            options.add(german ? "Form halten" : "Hold the shape");
            feedback.add(german
                    ? "Kein autorisierter Pfeil verlässt diese Phase, also ist Halten die einzige Bewegung, die die Vorlage zeigt."
                    : "No authored arrow leaves this phase, so holding is the only move the template shows.");
        }
        return new DecisionQuestion(german
                ? "Aus dieser Phase — "
                        + TacticalBoardTools.boardTemplatePhaseLabel(phase.name, true)
                        + " — was machst du?"
                : "From this phase — " + phase.name + " — what do you do?", cues, options, feedback);
    }

    /** Where an arrow ends, and how close the nearest opponent is: a measurement, not a verdict. */
    private static String arrowFeedback(Arrow a, List<Marker> them, boolean german) {
        String third = german
                ? a.x2 < 100.0 / 3 ? "defensiven" : a.x2 < 200.0 / 3 ? "mittleren" : "offensiven"
                : a.x2 < 100.0 / 3 ? "defensive" : a.x2 < 200.0 / 3 ? "middle" : "attacking";
        StringBuilder out = new StringBuilder(german
                ? "Endet im " + third + " Drittel bei (" + coord(a.x2) + "," + coord(a.y2) + ")."
                : "Ends in the " + third + " third at (" + coord(a.x2) + "," + coord(a.y2) + ").");
        Marker nearest = null;
        double best = Double.MAX_VALUE;
        for (Marker m : them) {
            double d = distance(m.x, m.y, a.x2, a.y2);
            if (d < best) { best = d; nearest = m; }
        }
        if (nearest != null) {
            out.append(german ? " Nächster Gegner ist #" : " Nearest opponent is #")
                    .append(nearest.number).append(", ")
                    .append(coord(best)).append(german ? " Einheiten entfernt." : " units away.");
        } else {
            out.append(german ? " In dieser Phase ist kein Gegnermarker gesetzt."
                    : " No opponent marker is placed in this phase.");
        }
        return out.toString();
    }

    /* ---------- plan coverage: which authored theme the generated drills actually train ---------- */

    static List<String> planCoverage(Match match, List<String> drillIds) {
        return planCoverage(match, drillIds, false);
    }

    static List<String> planCoverage(Match match, List<String> drillIds, boolean german) {
        List<String> out = new ArrayList<>();
        if (match == null) return out;
        Set<String> covered = new LinkedHashSet<>();
        List<String> names = new ArrayList<>();
        if (drillIds != null) {
            for (String id : drillIds) {
                DrillLinkData.DrillLink e = DrillLinkData.entry(id);
                if (e == null) continue;
                for (String p : e.problems) {
                    if (match.sharedTags.contains(p)) {
                        covered.add(p);
                        names.add(e.name + " · " + themeLabel(p, german));
                    }
                }
            }
        }
        if (!names.isEmpty()) {
            out.add(german ? "Dein Plan deckt ab: " + join(names, 3, true) + "."
                    : "Your plan covers: " + join(names, 3) + ".");
        }
        for (String tag : match.sharedTags) {
            if (!covered.contains(tag)) {
                out.add(german
                        ? "Keine Übung in diesem Plan ist für '" + themeLabel(tag, true)
                                + "' markiert, das mit dieser Vorlage geteilte Thema — beurteile diese Lücke selbst."
                        : "No drill in this plan is tagged for '" + tag
                                + "', the theme shared with this template — judge that gap yourself.");
            }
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
        return join(items, max, false);
    }

    private static String join(List<String> items, int max, boolean german) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size() && i < max; i++) {
            if (i > 0) b.append(", ");
            b.append(items.get(i));
        }
        if (items.size() > max) {
            b.append(" +").append(items.size() - max).append(german ? " weitere" : " more");
        }
        return b.toString();
    }

    private SmartScenarioEngine() {}
}
