package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs the coach's own Game Model against real match moments and says where play matched the
 * model and where it broke it. Pure logic: no Views, no Android types.
 *
 * <p>A {@link Moment} is something a data source actually shows: the trigger that happened (one of
 * {@link GameLabEngine#TRIGGERS}), what the team then did (one of {@link GameLabEngine#ACTIONS}, or
 * null when the data cannot tell) and the recorded facts behind that call. Moments are built by
 * {@link ModelMomentStatsBomb} (open event data) and {@link ModelMomentTracking} (tracking data).
 *
 * <p>Honesty: the verdict compares an observed action, inferred by a stated rule from event or
 * tracking data, with the action the model gives. It is a reading to discuss, never a score. A
 * trigger the model has no answer for is {@link Verdict#NO_RULE}, and a moment whose action the data
 * cannot tell is {@link Verdict#UNREAD}; neither is counted as a break.
 */
final class ModelMomentCheck {
    private ModelMomentCheck() {
    }

    enum Verdict { MATCHED, BROKE, NO_RULE, UNREAD }

    /** Source labels shown next to every moment. */
    static final String SOURCE_STATSBOMB = "StatsBomb open data";
    static final String SOURCE_TRACKING = "Tracking data";

    /** The phase a trigger belongs to when the model does not say otherwise. */
    static String defaultPhase(String trigger) {
        switch (trigger) {
            case "ballLoss": return "transDef";
            case "ballWon": return "transAtt";
            case "goalKick": case "keeperHolds": return "buildUp";
            case "setPieceFor": case "setPieceAgainst": return "setPiece";
            default: return "defend";
        }
    }

    static final class Moment {
        final String source;
        final String trigger;
        final String clock;
        final double sortSeconds;
        /** Action key the team was seen taking, or null when the data cannot tell. */
        final String observedAction;
        /** The rule that turned data into the action, in plain words. */
        final String observedText;
        /** Recorded facts behind the call: {label, value} pairs. */
        final List<String[]> evidence;

        Moment(String source, String trigger, String clock, double sortSeconds, String observedAction,
               String observedText, List<String[]> evidence) {
            if (GameLabEngine.indexOf(GameLabEngine.TRIGGERS, trigger) < 0)
                throw new IllegalArgumentException("unknown trigger " + trigger);
            if (observedAction != null && GameLabEngine.indexOf(GameLabEngine.ACTIONS, observedAction) < 0)
                throw new IllegalArgumentException("unknown action " + observedAction);
            this.source = source;
            this.trigger = trigger;
            this.clock = clock;
            this.sortSeconds = sortSeconds;
            this.observedAction = observedAction;
            this.observedText = observedText == null ? "" : observedText;
            this.evidence = evidence == null ? new ArrayList<String[]>() : evidence;
        }
    }

    static final class Finding {
        final Moment moment;
        final String phase;
        /** The action the model gives for this trigger, or null. */
        final String expectedAction;
        final Verdict verdict;
        final String headline;
        final String detail;

        Finding(Moment moment, String phase, String expectedAction, Verdict verdict, String headline, String detail) {
            this.moment = moment;
            this.phase = phase;
            this.expectedAction = expectedAction;
            this.verdict = verdict;
            this.headline = headline;
            this.detail = detail;
        }
    }

    /** Actions that count as the same answer to a trigger. */
    private static boolean sameAnswer(String a, String b) {
        if (a.equals(b)) return true;
        return in(a, "press", "counterPress") && in(b, "press", "counterPress")
                || in(a, "dropBlock", "restDefence") && in(b, "dropBlock", "restDefence");
    }

    private static boolean in(String v, String x, String y) {
        return v.equals(x) || v.equals(y);
    }

    /** The model's answer: the trigger's own phase first, then any phase that answers it. */
    static String[] answerOf(GameLabEngine.Model model, String trigger) {
        String home = defaultPhase(trigger);
        String own = GameScenarioEngine.answerFor(model, home, trigger);
        if (own != null) return new String[]{home, own};
        for (String ph : GameLabEngine.PHASES) {
            String a = GameScenarioEngine.answerFor(model, ph, trigger);
            if (a != null) return new String[]{ph, a};
        }
        return null;
    }

    static List<Finding> evaluate(GameLabEngine.Model model, List<Moment> moments) {
        return evaluateFor(model, moments, AnalysisConfidence.german());
    }

    static List<Finding> evaluateFor(GameLabEngine.Model model, List<Moment> moments,
                                     boolean german) {
        List<Finding> out = new ArrayList<>();
        if (moments == null) return out;
        for (Moment m : moments) {
            if (m == null) continue;
            String[] answer = model == null ? null : answerOf(model, m.trigger);
            String phase = answer != null ? answer[0] : defaultPhase(m.trigger);
            String trig = ModelMomentCopy.momentTriggerText(m.trigger, german);
            String trigSub = ModelMomentCopy.momentTriggerSubordinateText(m.trigger, german);
            if (answer == null) {
                out.add(new Finding(m, phase, null, Verdict.NO_RULE,
                        ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_HEADLINE_NO_RULE),
                        ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_DETAIL_NO_RULE, trig, observedPhrase(m, german))));
                continue;
            }
            String want = ModelMomentCopy.momentActionText(answer[1], german);
            if (m.observedAction == null) {
                out.add(new Finding(m, phase, answer[1], Verdict.UNREAD,
                        ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_HEADLINE_UNREAD),
                        ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_DETAIL_UNREAD, want, trigSub, m.observedText)));
                continue;
            }
            if (sameAnswer(answer[1], m.observedAction)) {
                out.add(new Finding(m, phase, answer[1], Verdict.MATCHED,
                        ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_HEADLINE_MATCHED),
                        ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_DETAIL_MATCHED, want, trigSub, observedPhrase(m, german))));
            } else {
                GameScenarioEngine.Outcome o = GameScenarioEngine.outcome(model, phase, m.trigger, m.observedAction, -1);
                out.add(new Finding(m, phase, answer[1], Verdict.BROKE,
                        ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_HEADLINE_BROKE),
                        ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_DETAIL_BROKE, want, trigSub, observedPhrase(m, german),
                                german ? ModelMomentCopy.momentImmediateText(m.observedAction, true)
                                        : o.immediate,
                                ModelMomentCopy.momentRiskText(o.risk, german))));
            }
        }
        return out;
    }

    private static String observedPhrase(Moment m, boolean german) {
        String text = m.observedAction == null ? ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_OBSERVED_UNREAD)
                : ModelMomentCopy.momentActionText(m.observedAction, german);
        return m.observedText.isEmpty() ? text : text + " (" + m.observedText + ")";
    }

    static int count(List<Finding> findings, Verdict v) {
        int n = 0;
        for (Finding f : findings) if (f.verdict == v) n++;
        return n;
    }

    /** One line for the card header: "6 moments read · 4 matched · 2 broke · 1 not in your model". */
    static String summaryLine(List<Finding> findings) {
        return summaryLineFor(findings, AnalysisConfidence.german());
    }

    static String summaryLineFor(List<Finding> findings, boolean german) {
        if (findings == null || findings.isEmpty()) return ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SUMMARY_EMPTY);
        int read = count(findings, Verdict.MATCHED) + count(findings, Verdict.BROKE);
        return ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SUMMARY_LINE,
                read, count(findings, Verdict.MATCHED), count(findings, Verdict.BROKE),
                count(findings, Verdict.NO_RULE), count(findings, Verdict.UNREAD));
    }

    /** The recorded facts for Coach K: counts and the evidence of the first broken moments. No player names. */
    static List<CoachKGuidedMoment.Evidence> coachEvidence(List<Finding> findings, int maxMoments) {
        return coachEvidenceFor(findings, maxMoments, AnalysisConfidence.german());
    }

    static List<CoachKGuidedMoment.Evidence> coachEvidenceFor(List<Finding> findings, int maxMoments,
                                                              boolean german) {
        List<CoachKGuidedMoment.Evidence> ev = new ArrayList<>();
        if (findings == null || findings.isEmpty()) return ev;
        ev.add(new CoachKGuidedMoment.Evidence(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_COACH_TITLE),
                ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_COACH_LABEL),
                count(findings, Verdict.MATCHED) + " / " + count(findings, Verdict.BROKE)));
        int shown = 0;
        for (Finding f : findings) {
            if (f.verdict != Verdict.BROKE || shown >= maxMoments) continue;
            shown++;
            ev.add(new CoachKGuidedMoment.Evidence(f.moment.source,
                    ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_COACH_BROKEN, f.moment.clock),
                    ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_COACH_DETAIL,
                            ModelMomentCopy.momentTriggerText(f.moment.trigger, german),
                            ModelMomentCopy.momentActionText(f.expectedAction, german),
                            ModelMomentCopy.momentActionText(f.moment.observedAction, german),
                            f.moment.observedText.isEmpty() ? ""
                                    : " (" + f.moment.observedText + ")")));
        }
        return ev;
    }

    /** What Coach K is asked to explain: the reading to discuss, labelled as an interpretation. */
    static String coachReading(List<Finding> findings) {
        return coachReadingFor(findings, AnalysisConfidence.german());
    }

    static String coachReadingFor(List<Finding> findings, boolean german) {
        if (findings == null || findings.isEmpty()) return "";
        return ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_COACH_READING, summaryLineFor(findings, german));
    }
}
