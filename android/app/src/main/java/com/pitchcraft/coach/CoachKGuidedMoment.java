package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Guided teaching through one match moment with evidence (R16 guided learning, 16 Dec 2026).
 *
 * <p>Produces an ordered walk-through: look at the moment, check the recorded facts behind it, read
 * the shape as an interpretation, answer the one fixed question for the session, then save a note.
 * It fails closed: with no moment or no evidence it returns a single step saying the moment cannot
 * be taught yet, and it never invents an interpretation. Facts and readings keep their labels.
 * Pure logic, no UI, no model call.
 */
final class CoachKGuidedMoment {

    /** One recorded fact behind the moment, with where it came from and how it was obtained. */
    static final class Evidence {
        final String source;
        final String label;
        final String fact;

        Evidence(String source, String label, String fact) {
            this.source = blank(source);
            this.label = blank(label);
            this.fact = blank(fact);
        }

        boolean usable() {
            return !fact.equals(CoachContextBuilder.NOT_RECORDED);
        }
    }

    /** One step of the walk-through: a heading and its body. */
    static final class Step {
        final String title;
        final String body;

        Step(String title, String body) {
            this.title = title;
            this.body = body;
        }
    }

    private CoachKGuidedMoment() {
    }

    /**
     * The walk-through for one moment. {@code momentKey} picks the session question, so the same
     * moment always gets the same question. {@code reading} is Coach K's interpretation and may be
     * blank, in which case no reading step is shown.
     */
    static List<Step> plan(String momentTitle, String momentKey, List<Evidence> evidence, String reading) {
        List<Step> steps = new ArrayList<>();
        List<Evidence> usable = new ArrayList<>();
        if (evidence != null) {
            for (Evidence e : evidence) {
                if (e != null && e.usable()) usable.add(e);
            }
        }
        if (blank(momentTitle).equals(CoachContextBuilder.NOT_RECORDED) || usable.isEmpty()) {
            steps.add(new Step("Not enough to teach this moment yet",
                    "Trequo needs a recorded moment and at least one recorded fact before it can guide you through it. "
                            + "Tag it, or pick a moment with event data. Nothing has been guessed."));
            return steps;
        }
        steps.add(new Step("Look at the moment", "Moment: " + momentTitle.trim() + "."));

        StringBuilder facts = new StringBuilder();
        for (Evidence e : usable) {
            facts.append(CoachKEvidenceLabels.FACT_TAG).append(" (").append(e.source)
                    .append(", ").append(e.label).append("): ").append(e.fact).append('\n');
        }
        steps.add(new Step("Check the facts", facts.toString().trim()));

        if (reading != null && !reading.trim().isEmpty()) {
            steps.add(new Step("Read the shape",
                    CoachKEvidenceLabels.INTERPRETATION_TAG + ": " + reading.trim()));
        }

        steps.add(new Step("Answer one question", CoachKSessionQuestion.forSession(momentKey)));
        steps.add(new Step("Save it (optional)",
                "Save a note against this moment, or tag a different match later as practice."));
        return steps;
    }

    private static String blank(String s) {
        return s == null || s.trim().isEmpty() ? CoachContextBuilder.NOT_RECORDED : s.trim();
    }
}
