package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The analysis guide (R16, R23, mockup "Analysis guide"): four moves that take a coach from a clip to coaching
 * evidence, each with one plain sentence. The text is fixed here so a test can pin it. Pure logic.
 */
final class AnalysisGuide {

    /** One move: a title and one plain sentence, and the screen where the move is done. */
    static final class Step {
        final int number;
        final String title;
        final String body;
        /** Page key to open for this move, or "" when the move happens off screen. */
        final String page;
        final String action;

        Step(int number, String title, String body, String page, String action) {
            this.number = number;
            this.title = title;
            this.body = body;
            this.page = page;
            this.action = action;
        }
    }

    private AnalysisGuide() {
    }

    static List<Step> steps() {
        List<Step> out = new ArrayList<>();
        out.add(new Step(1, "Film from the halfway line",
                "Stand high, keep the whole pitch in the frame and hold the phone still. A wide frame is what lets Trequo place players.",
                "", ""));
        out.add(new Step(2, "Mark the pitch corners",
                "Four taps and Trequo knows where every spot on the grass is, in metres. Fit the lines to the grass and adjust until they sit.",
                "clipimport", "Import a clip"));
        out.add(new Step(3, "Tag the moments that matter",
                "Step to a turnover, a press or a chance, say what you see in your own words and save it against the time.",
                "matchvideo", "Open a match"));
        out.add(new Step(4, "Check the evidence, then coach",
                "Each number is labelled. Measured comes from tracked positions. Detected is a rule's call, so look at the clip before you coach from it.",
                "profile", "See saved analyses"));
        return Collections.unmodifiableList(out);
    }

    /**
     * How to read a number once step 4 shows one (analysis-pro upgrade). Kept
     * separate from steps() so the four-move guide and its screen are
     * unchanged; a screen can show these under the evidence step.
     */
    static List<String> confidenceGuide() {
        return confidenceGuide(false);
    }

    /** German confidence guide; same four readings, same order. */
    static List<String> confidenceGuide(boolean german) {
        List<String> out = new ArrayList<>();
        if (german) {
            out.add("Lies zuerst das n. Ein Anteil aus 8 Ereignissen und ein Anteil aus "
                    + "800 Ereignissen sind verschiedene Arten von Belegen, und das "
                    + "Intervall neben dem Anteil zeigt es.");
            out.add("Bedeutet, beweist nicht, nächste Prüfung. Jede Lesart sollte alle "
                    + "drei sagen; eine Zahl, die nur das Erste sagt, lädt dazu ein, "
                    + "überlesen zu werden.");
            out.add("Ereignisdaten sind keine Trackingdaten. Sie zeigen, wo Ereignisse "
                    + "am Ball geschahen, nicht, wo alle anderen standen — Form oder "
                    + "Feldkontrolle können sie also nicht beweisen.");
            out.add("Kleine Stichproben werden zum Durchschnitt gezogen (Shrinkage), "
                    + "und Wahrscheinlichkeiten werden an Ergebnissen geprüft "
                    + "(Kalibrierung). Beide nennen ihre Annahmen dort, wo sie "
                    + "erscheinen, damit du mit ihnen streiten kannst.");
            return Collections.unmodifiableList(out);
        }
        out.add("Read the n first. A share from 8 events and a share from 800 events are "
                + "different kinds of evidence, and the interval beside the share shows it.");
        out.add("Means, does not prove, next check. Every reading should say all three; "
                + "a number that only says the first is asking to be over-read.");
        out.add("Event data is not tracking data. It shows where on-ball events happened, "
                + "not where everyone else stood, so it cannot prove shape or pitch control.");
        out.add("Small samples get pulled toward the average (shrinkage) and probabilities "
                + "get checked against outcomes (calibration). Both name their assumptions "
                + "where they appear, so you can argue with them.");
        return Collections.unmodifiableList(out);
    }

    /**
     * One fully worked reading, unguided-style: the coach sees the whole
     * chain (evidence, means, does-not-prove, rival, next check) on
     * numbers that are invented for teaching and labelled as such in the
     * first line. Nothing here is match data, a benchmark or a claim
     * about any real team; the arithmetic is the only thing to copy.
     * Kept separate from steps()/confidenceGuide() so existing screens
     * are unchanged; a screen can show these under the evidence step.
     */
    static List<String> workedExample() {
        List<String> out = new ArrayList<>();
        out.add("EXAMPLE_NOT_MEASUREMENT: invented numbers for teaching. "
                + "Team A took 12 shots totalling 1.80 xG and scored 1. "
                + "Team B took 9 shots totalling 0.90 xG and scored 2.");
        out.add("Do the division before the story: 1.80 / 12 = 0.15 xG per "
                + "shot for A, 0.90 / 9 = 0.10 for B, so A's average chance "
                + "was the better one in this invented match.");
        out.add("Means: on this model's estimate A created the higher-"
                + "quality chances and B took the points. That is a "
                + "description of these 21 shots, nothing wider.");
        out.add("Does not prove: that A played better overall, that B "
                + "finished better as a skill, or that either number will "
                + "repeat. One match is a small sample, xG is a model "
                + "estimate, and the score itself changes how both teams "
                + "play afterwards (game state).");
        out.add("Rival explanation: B led early, so A chased the game and "
                + "shot more while B protected the lead. The same totals "
                + "then describe the scoreline, not superiority.");
        out.add("Next check: look at where the shots came from and when "
                + "they happened, then repeat the same reading over the "
                + "next five matches before coaching from it. If the "
                + "pattern survives the bigger sample and the rival "
                + "explanation, it earns a training action.");
        return Collections.unmodifiableList(out);
    }

    /**
     * The unguided counterpart of the guided path: five moves a coach
     * runs alone on any match, in order, each ending on a route that
     * already exists so the checklist never dead-ends. Pure content;
     * progress is the caller's booleans in nextUnguidedStep().
     */
    static List<Step> unguidedChecklist() {
        List<Step> out = new ArrayList<>();
        out.add(new Step(1, "Write the question first",
                "One sentence, before you open any number: what decision "
                        + "will this analysis change? A question written "
                        + "after the numbers only ever confirms them.",
                "analysehome", "Pick the match"));
        out.add(new Step(2, "Collect evidence with its label",
                "For every number you keep, note what it is (measured, "
                        + "detected, your tags, assumed), the n behind it "
                        + "and where it came from. No label, no finding.",
                "matchvideo", "Open a match"));
        out.add(new Step(3, "Argue the rival explanation",
                "Write the strongest other story the same evidence "
                        + "supports, including game state and sample size. "
                        + "If you cannot, you have not understood it yet.",
                "guidedmatch", "Run it guided once"));
        out.add(new Step(4, "Means, does not prove, next check",
                "Close every reading with all three lines, as in the "
                        + "worked example. The next check names what would "
                        + "change your mind and when you will look.",
                "analysislearn", "Practise the reading"));
        out.add(new Step(5, "Decide, save, review",
                "Turn the surviving reading into one coaching action, "
                        + "save the analysis with its labels, and set the "
                        + "review point where the next check happens.",
                "profile", "See saved analyses"));
        return Collections.unmodifiableList(out);
    }

    /**
     * The one unguided move to do next, from what the coach has already
     * done. Always a real checklist step with a route: finishing the
     * checklist routes to the saved analyses for the review, never to
     * a dead end.
     */
    static Step nextUnguidedStep(boolean hasQuestion, boolean hasEvidence,
                                 boolean hasRival, boolean hasNextCheck) {
        List<Step> steps = unguidedChecklist();
        if (!hasQuestion) return steps.get(0);
        if (!hasEvidence) return steps.get(1);
        if (!hasRival) return steps.get(2);
        if (!hasNextCheck) return steps.get(3);
        return steps.get(4);
    }

    /** The step to show open first: the first one the coach has not done, from how many saved analyses exist. */
    static int openStep(boolean hasImport, boolean hasCalibration, int savedAnalyses) {
        if (savedAnalyses > 0) return 4;
        if (hasImport && hasCalibration) return 3;
        if (hasImport) return 2;
        return 1;
    }
}
