package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Match simulator screen chrome text, English/German twins (C-13 split from
 * {@link MatchSimulatorScreen}, german-simchrome 27 Dec 2026). German follows
 * the Settings language choice via {@link AppLanguage}; English is the
 * default. Same claims and numbers in both languages, du-form, terminology
 * consistent with the simulator debrief (Pressing-Auslöser, Restverteidigung,
 * Chancenqualität, Spielstand). Engine content — moment titles, option
 * labels, event text, stretch summaries — is not chrome and stays as
 * authored by the engine.
 */
final class MatchSimulatorChrome {

    private MatchSimulatorChrome() {
    }

    static String mastheadKicker(boolean german) {
        return german ? "Spiel-Simulator · Trainingsmodell"
                : "Match simulator · training model";
    }

    static String mastheadTitle(boolean german) {
        return german ? "Live-Spiel." : "Live match.";
    }

    static String trainingLabel(boolean german) {
        return german ? "Trainingsmodell — keine Prognose"
                : "Training model — not a prediction";
    }

    static String emptyTitle(boolean german) {
        return german ? "Kein Spiel zu spielen" : "No match to play";
    }

    static String emptyBody(boolean german) {
        return german
                ? "Der Simulator hat diesem Bildschirm keine Momente übergeben. "
                        + "Geh zurück und richte das Spiel neu ein."
                : "The simulator handed this screen no moments. Go back and set "
                        + "the match up again.";
    }

    static String back(boolean german) {
        return german ? "Zurück" : "Back";
    }

    static String you(boolean german) {
        return german ? "Du" : "You";
    }

    static String opponent(boolean german) {
        return german ? "Gegner" : "Opponent";
    }

    static String opponentName(boolean german) {
        return german ? "Gegner" : "Opponent";
    }

    static String subs(boolean german) {
        return german ? " · Wechsel " : " · Subs ";
    }

    static String momentumWord(boolean german) {
        return german ? "Schwung" : "Momentum";
    }

    static String fatigue(boolean german) {
        return german ? " · Ermüdung " : " · Fatigue ";
    }

    static String legend(boolean german) {
        return MatchLabExhibit.legendWords(german);
    }

    static String assistantPrefix(boolean german) {
        return german ? "Co-Trainer: " : "Assistant coach: ";
    }

    static String assistantHint(boolean german) {
        return german ? "Co-Trainer — Hinweis" : "Assistant coach — hint";
    }

    static String commit(boolean german) {
        return german ? "Entscheidung festlegen" : "Commit decision";
    }

    static String pickOption(boolean german) {
        return german ? "Wähle zuerst eine Option." : "Pick an option first.";
    }

    static String noSubs(boolean german) {
        return german ? "Keine Wechsel mehr — wähle eine andere Option."
                : "No subs left — pick another option.";
    }

    static String lockFailed(boolean german) {
        return german ? "Diese Entscheidung konnte nicht festgelegt werden."
                : "That call could not be locked in.";
    }

    static String whatHappened(boolean german) {
        return german ? "Was passiert ist" : "What happened";
    }

    static String stretchLine(boolean german, SimStretch stretch, String signedMomentum) {
        return (german ? "Pressing-Auslöser " : "Triggers ")
                + stretch.triggersFor + " / " + stretch.triggersAgainst
                + (german ? "  ·  Restverteidigung offen " : "  ·  Rest defence exposed ")
                + stretch.restDefenceExposed
                + (german ? "  ·  Schwung " : "  ·  Momentum ") + signedMomentum;
    }

    static String defendedNote(boolean german, boolean present) {
        if (present) {
            return german
                    ? "Verteidigte Notiz für die Halbzeit-Anpassung gespeichert."
                    : "Defended note recorded for the half-time adjustment.";
        }
        return german
                ? "Keine verteidigte Notiz für die Halbzeit-Anpassung gespeichert."
                : "No defended note recorded for the half-time adjustment.";
    }

    static String adapted(boolean german) {
        return german ? "Sie haben sich angepasst — " : "They adapted — ";
    }

    static String whatItOpens(boolean german) {
        return german ? "Was es öffnet: " : "What it opens: ";
    }

    static String continueLabel(boolean german) {
        return german ? "Weiter" : "Continue";
    }

    static String predictedHeading(boolean german) {
        return german
                ? "Erwartete Wirkung jeder Anpassung — bevor du dich festlegst"
                : "Predicted impact of each adjustment — before you commit";
    }

    static String events(boolean german) {
        return german ? "Ereignisse" : "Events";
    }

    /**
     * What is failing, named plainly: the Game Model critique of the coach's
     * own model (high/medium flags only) plus what the stretch log shows.
     * German twin for the two log-derived lines; critique flags stay as
     * authored. Empty when nothing is exposed yet — the half-time view says
     * so rather than inventing a problem.
     */
    static List<String> failingPrinciples(MatchState state, List<SimStretch> log,
                                          boolean german) {
        List<String> out = new ArrayList<>();
        if (state != null && state.model != null) {
            int opp = opponentIndex(state);
            for (String[] flag : GameLabEngine.critique(state.model, opp)) {
                if (flag != null && flag.length > 1
                        && ("high".equals(flag[0]) || "med".equals(flag[0]))) {
                    out.add(flag[1]);
                }
            }
        }
        int exposed = MatchSimulatorHalfTimeView.sumRestDefenceExposed(log);
        if (exposed > 0) {
            out.add(german
                    ? "Restverteidigung " + exposed + " Mal offen"
                            + " — zu viele Spieler vor dem Ball, als er verloren ging."
                    : "Rest defence exposed " + exposed + " time" + (exposed == 1 ? "" : "s")
                            + " — too many players ahead of the ball when it was lost.");
        }
        int forT = MatchSimulatorHalfTimeView.sumTriggersFor(log);
        int againstT = MatchSimulatorHalfTimeView.sumTriggersAgainst(log);
        if (againstT > forT) {
            out.add(german
                    ? "Das Pressing wurde öfter überspielt, als es den Ball gewann ("
                            + againstT + " überspielt, " + forT + " gewonnen)."
                    : "The press was played through more often than it won the ball ("
                            + againstT + " through, " + forT + " won).");
        }
        return out;
    }

    /** Opponent index into GameLabEngine's opponent keys, or -1 for a Lane 2 profile id. */
    private static int opponentIndex(MatchState state) {
        if (state == null || state.opponent == null) return -1;
        int idx = GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, state.opponent.id);
        if (idx >= 0) return idx;
        return GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, state.opponent.style);
    }
}
