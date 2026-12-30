package com.pitchcraft.coach;

import java.util.List;
import java.util.Locale;

/**
 * The four loop texts of {@link MatchSimulatorDebrief} (observation,
 * falsification, principle, exercise context), split out 2026-12-27 when
 * the German twins pushed the debrief past the code-gates god-file cap.
 * Same selection, counts and claims in English and German; the debrief
 * keeps delegating wrappers so callers and tests are unchanged.
 */
final class MatchSimulatorDebriefText {

    private MatchSimulatorDebriefText() {}

    // ---- The four loop texts ----

    /**
     * Second-half facts only, counted from the second-half events (never from the
     * whole-match aggregates), no causal words (because / caused / due to / led to /
     * resulted in / that's why / therefore / blame): the rubric caps a causal
     * observation at 4, and a debrief that claims causes is not reporting the log.
     * A minute is named whenever the second half has an event to name one from.
     */
    static String buildObservation(MatchState finalState, List<SimEvent> secondHalf,
                                   double xgFor, double xgAgainst) {
        return buildObservation(finalState, secondHalf, xgFor, xgAgainst, false);
    }

    /** German twin of the observation (german-debrief): same counts, same
     *  numbers, no causal words in either language. Wording keeps the
     *  rubric's detail points (digit / minute / side / event / zone) and the
     *  principle's shared content words (Restverteidigung, Gegner, lang,
     *  Pressen/Gegenpressing) aligned with the English text. */
    static String buildObservation(MatchState finalState, List<SimEvent> secondHalf,
                                   double xgFor, double xgAgainst, boolean german) {
        int chancesFor = 0, chancesAgainst = 0, goalsFor = 0, goalsAgainst = 0;
        int triggersFor = 0, triggersAgainst = 0, exposures = 0, exposureZone = -1;
        int[] exposureZones = new int[3];
        int lastMinute = -1, lastGoalMinute = -1;
        for (SimEvent e : secondHalf) {
            if (e == null) continue;
            if (e.minute > lastMinute) lastMinute = e.minute;
            if (SimEvent.TYPE_TRIGGER.equals(e.type)) {
                if ("them".equals(e.team)) triggersAgainst++;
                else triggersFor++;
            }
            if (SimEvent.TYPE_CHANCE.equals(e.type)) {
                if ("them".equals(e.team)) chancesAgainst++;
                else chancesFor++;
            }
            if (SimEvent.TYPE_GOAL.equals(e.type)) {
                lastGoalMinute = e.minute;
                if ("them".equals(e.team)) goalsAgainst++;
                else goalsFor++;
            }
            if (SimEvent.TYPE_EXPOSURE.equals(e.type)) {
                exposures++;
                int z = e.x < 34 ? 0 : e.x < 67 ? 1 : 2;
                exposureZones[z]++;
            }
        }
        for (int z = 0; z < 3; z++) {
            if (exposureZone < 0 || exposureZones[z] > exposureZones[exposureZone]) exposureZone = z;
        }
        StringBuilder sb = new StringBuilder(german ? "Zweite Hälfte: " : "Second half: ");
        if (german) {
            sb.append(triggersFor).append(" Pressing-Trigger von uns gewonnen, ")
                    .append(triggersAgainst).append(" von ihnen. ");
            sb.append("Restverteidigung ").append(exposures).append(" Mal offengelegt");
            if (exposures > 0 && exposureZone >= 0) {
                sb.append(", meist im ")
                        .append(exposureZone == 0 ? "defensiven Drittel"
                                : exposureZone == 1 ? "mittleren Drittel"
                                        : "angreifenden Drittel");
            }
            sb.append(". ");
            sb.append("Chancen ").append(chancesFor).append(" für uns, ")
                    .append(chancesAgainst).append(" dagegen. ");
            sb.append("Tore ").append(goalsFor).append(" für uns, ")
                    .append(goalsAgainst).append(" dagegen");
            if (lastGoalMinute >= 0) {
                sb.append(", letzte Tor-Minute ").append(lastGoalMinute);
            } else if (lastMinute >= 0) {
                sb.append(", letztes Ereignis Minute ").append(lastMinute);
            }
            sb.append(". ");
            sb.append("Illustratives xG ").append(oneDecimal(xgFor)).append(" für uns, ")
                    .append(oneDecimal(xgAgainst)).append(" dagegen. ");
            if (finalState != null) {
                sb.append("Ermüdung ").append(finalState.fatigueFor).append("/100, ")
                        .append(finalState.subsUsed).append(" Wechsel genutzt.");
                if (finalState.opponentGoneLong) {
                    sb.append(" Gegner spielte lang über Pressen/Gegenpressing.");
                }
                if (finalState.downToTen) sb.append(" Mit zehn Spielern.");
            }
            return sb.toString();
        }
        sb.append(triggersFor).append(" pressing trigger")
                .append(triggersFor == 1 ? "" : "s").append(" won by us, ")
                .append(triggersAgainst).append(" by them. ");
        sb.append("Rest defence exposed ").append(exposures)
                .append(exposures == 1 ? " time" : " times");
        if (exposures > 0 && exposureZone >= 0) {
            sb.append(", most in the ")
                    .append(exposureZone == 0 ? "defensive third"
                            : exposureZone == 1 ? "middle third" : "attacking third");
        }
        sb.append(". ");
        sb.append("Chances ").append(chancesFor).append(" for us, ")
                .append(chancesAgainst).append(" against. ");
        sb.append("Goals ").append(goalsFor).append(" for us, ")
                .append(goalsAgainst).append(" against");
        if (lastGoalMinute >= 0) {
            sb.append(", last goal minute ").append(lastGoalMinute);
        } else if (lastMinute >= 0) {
            sb.append(", last event minute ").append(lastMinute);
        }
        sb.append(". ");
        sb.append("Illustrative xG ").append(oneDecimal(xgFor)).append(" for us, ")
                .append(oneDecimal(xgAgainst)).append(" against. ");
        if (finalState != null) {
            sb.append("Fatigue ").append(finalState.fatigueFor).append("/100, ")
                    .append(finalState.subsUsed)
                    .append(finalState.subsUsed == 1 ? " sub" : " subs").append(" used.");
            if (finalState.opponentGoneLong) sb.append(" Opponent went long over the press.");
            if (finalState.downToTen) sb.append(" Down to ten men.");
        }
        return sb.toString();
    }

    /**
     * The test the coach stated, quoted from the defended note — the first sentence
     * that names a test (if / would / unless / wrong if / check / look for / watch
     * for / count / would show / would expect / test). Otherwise the plain line that
     * no observable was named. The wording is deliberate: it contains none of the
     * rubric's test markers, so the absence scores 2 instead of passing as a test.
     */
    static String buildFalsification(String defendedNote) {
        return buildFalsification(defendedNote, false);
    }

    /** German twin (german-debrief): the quoted test sentence stays verbatim;
     *  only the frame and the no-observable line switch language. The German
     *  absence line contains none of the rubric's test markers in either
     *  language, so the absence scores the same as in English. */
    static String buildFalsification(String defendedNote, boolean german) {
        String note = defendedNote == null ? "" : defendedNote.trim();
        if (!note.isEmpty()) {
            String[] sentences = note.split("[.!?\\n]");
            // Prefer the sentence that names the test most directly (wrong / count /
            // check / test); fall back to any sentence with a test marker.
            for (int pass = 0; pass < 2; pass++) {
                for (String sentence : sentences) {
                    String s = sentence.trim();
                    if (s.isEmpty()) continue;
                    String low = s.toLowerCase(Locale.ROOT);
                    if (pass == 0) {
                        if (!containsAny(low, new String[]{
                                "wrong", "count", "check", "test",
                                "falsch", "zähle", "prüfe", "widerleg"})
                                || !containsAny(low, MatchSimulatorDebrief.FeedbackRubricTestMarkers.MARKERS)) continue;
                    } else if (!containsAny(low, MatchSimulatorDebrief.FeedbackRubricTestMarkers.MARKERS)) {
                        continue;
                    }
                    if (s.length() > 200) s = s.substring(0, 200).trim();
                    return (german ? "Test zur Halbzeit genannt: "
                            : "Test stated at half-time: ") + s + ".";
                }
            }
        }
        return german
                ? "Zur Halbzeit blieb offen, woran sich eine falsche Anpassung erkennen ließe."
                : "At half-time no observable was named to show the adjustment mistaken.";
    }

    /** The principle under test, quoted from the model: exploited first, else first unheld. */
    static String buildPrinciple(MatchSimulatorDebrief.Audit audit) {
        return buildPrinciple(audit, false);
    }

    /** German twin (german-debrief, the german-actiontext remainder): same
     *  selection, same claims. The principle sentence and the action words
     *  come from the established GameLabCopy / ACTION_TEXT_DE tables; the
     *  frame uses the rubric's German principle markers ("unser modell",
     *  "wir wollen") so the stored evidence scores as a stated principle in
     *  German mode too. The no-rule line avoids every principle marker and
     *  action verb in both languages, exactly like the English one. */
    static String buildPrinciple(MatchSimulatorDebrief.Audit audit, boolean german) {
        MatchSimulatorDebrief.PrincipleFinding underTest = audit.exploited;
        if (underTest == null) {
            for (MatchSimulatorDebrief.PrincipleFinding f : audit.findings) {
                if (f.status != MatchSimulatorDebrief.FindingStatus.HELD && !"setpiece".equals(f.action)) {
                    underTest = f;
                    break;
                }
            }
        }
        if (underTest == null && !audit.findings.isEmpty()) underTest = audit.findings.get(0);
        if (underTest == null || underTest.action.isEmpty()) {
            return german ? "Das Modell nennt keine Regel für dieses Spiel."
                    : "The model names no rule for this match.";
        }
        int i = GameLabEngine.indexOf(GameLabEngine.ACTIONS, underTest.action);
        if (!german) {
            String actionWords = i < 0
                    ? underTest.action : GameLabEngine.ACTION_TEXT[i].toLowerCase(Locale.ROOT);
            return "Our model: " + underTest.text + " We aim to " + actionWords + ".";
        }
        String actionWords = i < 0
                ? underTest.action : GameLabEngine.actionText(i, true);
        return "Unser Modell: " + principleTextDe(underTest)
                + " Wir wollen " + actionWords + ".";
    }

    /** The finding's principle sentence in German: the GameLabCopy twin when
     *  trigger and action are known ids, the German form of the two synthetic
     *  audit sentences, else the stored text unchanged (unknown ids pass
     *  through, as elsewhere). */
    private static String principleTextDe(MatchSimulatorDebrief.PrincipleFinding finding) {
        if (GameLabEngine.indexOf(GameLabEngine.TRIGGERS, finding.trigger) >= 0
                && GameLabEngine.indexOf(GameLabEngine.ACTIONS, finding.action) >= 0) {
            return GameLabCopy.principleText(
                    new GameLabEngine.Principle(finding.trigger, finding.action), true);
        }
        if ("Rest defence is not in the model.".equals(finding.text)) {
            return "Restverteidigung ist nicht im Modell.";
        }
        if ("Set pieces (no routine in the model).".equals(finding.text)) {
            return "Standardsituationen (keine Routine im Modell).";
        }
        return finding.text;
    }

    /** "Match simulator vs High-press team (highPress, 4-4-2) · cup semi-final, away · ...". */
    static String buildExerciseContext(MatchState finalState, String matchContext) {
        return buildExerciseContext(finalState, matchContext, false);
    }

    /** German twin of the exercise context (german-debrief): same facts, the
     *  opponent name from the GameLabCopy table when its id is known. */
    static String buildExerciseContext(MatchState finalState, String matchContext,
                                       boolean german) {
        StringBuilder sb = new StringBuilder(
                german ? "Match-Simulator gegen " : "Match simulator vs ");
        if (finalState != null && finalState.opponent != null
                && !finalState.opponent.name.isEmpty()) {
            int oppIndex = german
                    ? GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, finalState.opponent.id) : -1;
            sb.append(oppIndex >= 0 ? GameLabCopy.oppName(oppIndex, true)
                    : finalState.opponent.name);
            sb.append(" (").append(finalState.opponent.id).append(", ")
                    .append(finalState.opponent.formation).append(")");
        } else {
            sb.append(german ? "Gegner" : "opponent");
        }
        String context = matchContext == null ? "" : matchContext.trim();
        if (!context.isEmpty()) sb.append(" · ").append(context);
        if (finalState != null) {
            sb.append(german ? " · Endstand " : " · full time ").append(finalState.goalsFor)
                    .append("-").append(finalState.goalsAgainst);
            sb.append(german ? " · Form " : " · shape ").append(finalState.shape);
            sb.append(german ? " · Schwierigkeit " : " · difficulty ")
                    .append(finalState.difficulty);
        }
        sb.append(german ? ". Trainingsmodell — keine Prognose."
                : ". Training model — not a prediction.");
        return sb.toString();
    }

    private static String oneDecimal(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static boolean containsAny(String haystack, String[] needles) {
        for (String n : needles) if (haystack.contains(n)) return true;
        return false;
    }
}
