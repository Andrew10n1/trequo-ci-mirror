package com.pitchcraft.coach;

import java.util.Locale;

/**
 * Evidence / adaptation wording for {@link MatchSimulatorDebrief}'s principle
 * audit (german-principle, 2026-12-27), split out so the debrief stays under
 * the god-file cap, following the {@link MatchSimulatorDebriefText} precedent.
 * English output is byte-identical to the strings the audit built inline
 * before; the German twin carries the same counts and the same claims —
 * recorded facts only, never a cause or a prescription, in either language.
 */
final class MatchSimulatorDebriefAuditText {

    private MatchSimulatorDebriefAuditText() {}

    // ---- Opponent adaptations ----

    static String adaptationGoneLong(int stretches, boolean german) {
        if (german) {
            return "Gegner spielte lang über das Pressen nach " + stretches
                    + (stretches == 1 ? " Phase mit hohem Pressen"
                            : " Phasen mit hohem Pressen") + ".";
        }
        return "Opponent went long over the press after " + stretches
                + (stretches == 1 ? " high-press stretch" : " high-press stretches") + ".";
    }

    static String adaptationPinning(int stretches, boolean german) {
        if (german) {
            return "Gegner setzte uns fest nach " + stretches
                    + (stretches == 1 ? " Phase im tiefen Block"
                            : " Phasen im tiefen Block") + ".";
        }
        return "Opponent pinned us in after " + stretches
                + (stretches == 1 ? " deep-block stretch" : " deep-block stretches") + ".";
    }

    static String adaptationDownToTen(boolean german) {
        return german ? "Mit zehn Spielern ab Minute 60." : "Down to ten men at 60'.";
    }

    static String adaptationRestDefenceInstructions(int count, boolean german) {
        if (german) {
            return "Anweisungen zur Restverteidigung zur Halbzeit genutzt: " + count
                    + ". Eine Anweisung im Spiel, keine Änderung am Modell.";
        }
        return "Rest-defence instructions used at half-time: " + count
                + ". An in-match instruction, not a model change.";
    }

    // ---- Press finding ----

    static String pressHeld(String trigger, int triggersFor, boolean german) {
        if (german) {
            return "Pressen geplant bei " + triggerText(trigger, true) + ": "
                    + triggersFor + " Pressing-Trigger "
                    + (triggersFor == 1 ? "hat" : "haben") + " den Ball gewonnen.";
        }
        return "Press planned on " + triggerText(trigger, false) + ": "
                + triggersFor + " pressing trigger"
                + (triggersFor == 1 ? "" : "s") + " won the ball.";
    }

    static String pressExposed(String trigger, boolean hasCue, boolean german) {
        if (german) {
            return hasCue
                    ? "Pressen geplant bei " + triggerText(trigger, true)
                            + ", aber kein Pressing-Trigger hat den Ball gewonnen."
                    : "Pressen ohne gegnerischen Auslöser: kein Pressing-Trigger"
                            + " hat den Ball gewonnen.";
        }
        return hasCue
                ? "Press planned on " + triggerText(trigger, false)
                        + " but no pressing trigger won the ball."
                : "Press with no opponent cue: no pressing trigger won the ball.";
    }

    static String pressNotTested(boolean german) {
        return german
                ? "Das Spiel hat nie hoch gepresst, also wurde dieses Pressen nicht getestet."
                : "The match never pressed high, so this press was not tested.";
    }

    // ---- Rest-defence finding ----

    static String restDefenceExposed(int exposed, int adjustments, boolean german) {
        if (german) {
            return "Restverteidigung " + exposed + " Mal offengelegt."
                    + (adjustments > 0
                            ? " Anweisungen zur Restverteidigung zur Halbzeit: "
                                    + adjustments + "." : "");
        }
        return "Rest defence exposed " + exposed
                + (exposed == 1 ? " time" : " times") + "."
                + (adjustments > 0
                        ? " Half-time rest-defence instructions: " + adjustments + "." : "");
    }

    static String restDefenceHeld(int triggersAgainst, boolean german) {
        if (german) {
            return "Gegner gewann den Ball bei " + triggersAgainst
                    + (triggersAgainst == 1 ? " Trigger" : " Triggern")
                    + " und die Restverteidigung wurde nie offengelegt.";
        }
        return "Opponent won the ball on " + triggersAgainst
                + (triggersAgainst == 1 ? " trigger" : " triggers")
                + " and rest defence was never exposed.";
    }

    static String restDefenceNotTested(boolean german) {
        return german
                ? "Gegner gewann den Ball nie bei einem Trigger, "
                        + "also wurde die Restverteidigung nie getestet."
                : "Opponent never won the ball on a trigger, "
                        + "so rest defence was never tested.";
    }

    // ---- Counter-press finding ----

    static String counterPressNoCoverExposed(int exposed, boolean german) {
        if (german) {
            return "Gegenpressing ohne Absicherung: Restverteidigung " + exposed
                    + " Mal offengelegt.";
        }
        return "Counter-press with no cover: rest defence exposed " + exposed
                + (exposed == 1 ? " time" : " times") + ".";
    }

    static String counterPressNoCoverNotTested(boolean german) {
        return german
                ? "Gegenpressing ohne Absicherung im Modell. "
                        + "Das Protokoll legte die Restverteidigung 0 Mal offen."
                : "Counter-press with no cover in the model. "
                        + "The log exposed rest defence 0 times.";
    }

    static String counterPressCover(int exposed, boolean german) {
        if (german) {
            return "Gegenpressing mit Absicherung dahinter: Restverteidigung " + exposed
                    + " Mal offengelegt.";
        }
        return "Counter-press with cover behind it: rest defence exposed " + exposed
                + (exposed == 1 ? " time" : " times") + ".";
    }

    // ---- Low-block finding ----

    static String dropBlockExposed(int stretches, boolean german) {
        if (german) {
            return "Tief gestanden für " + stretches
                    + (stretches == 1 ? " Phase" : " Phasen")
                    + " und der Gegner setzte uns fest.";
        }
        return "Sat deep for " + stretches
                + (stretches == 1 ? " stretch" : " stretches")
                + " and the opponent pinned us in.";
    }

    static String dropBlockHeld(int stretches, boolean german) {
        if (german) {
            return "Tief gestanden für " + stretches
                    + (stretches == 1 ? " Phase" : " Phasen")
                    + " und der Gegner setzte uns nicht fest.";
        }
        return "Sat deep for " + stretches
                + (stretches == 1 ? " stretch" : " stretches")
                + " and the opponent did not pin us in.";
    }

    static String dropBlockNotTested(boolean german) {
        return german
                ? "Das Spiel stand nie tief, also wurde der tiefe Block nicht getestet."
                : "The match never sat deep, so the low block was not tested.";
    }

    // ---- Any other principle ----

    static String otherNotTested(boolean german) {
        return german
                ? "Das Protokoll testet dieses Prinzip nicht direkt."
                : "The log does not test this principle directly.";
    }

    // ---- Missing-cover finding ----

    static String missingCoverText(boolean german) {
        return german ? "Restverteidigung ist nicht im Modell."
                : "Rest defence is not in the model.";
    }

    static String missingCoverExposed(int exposed, boolean german) {
        if (german) {
            return "Pressen ohne Absicherung im Modell: Restverteidigung " + exposed
                    + " Mal offengelegt.";
        }
        return "Press with no cover in the model: rest defence exposed " + exposed
                + (exposed == 1 ? " time" : " times") + ".";
    }

    static String missingCoverNotTested(boolean german) {
        return german
                ? "Keine Absicherung im Modell (kein Prinzip zur Restverteidigung, "
                        + "keine Absicherungsrolle). "
                        + "Das Protokoll legte die Restverteidigung 0 Mal offen."
                : "No cover in the model (no rest-defence principle, no cover role). "
                        + "The log exposed rest defence 0 times.";
    }

    static String coverRoleExposed(int exposed, boolean german) {
        if (german) {
            return "Absicherung ist als Rolle im Modell, nicht als Prinzip: "
                    + "Restverteidigung " + exposed + " Mal offengelegt.";
        }
        return "Cover is in the model as a role, not a principle: rest defence "
                + "exposed " + exposed + (exposed == 1 ? " time" : " times") + ".";
    }

    static String coverRoleHeld(int triggersAgainst, boolean german) {
        if (german) {
            return "Absicherung hielt als Rolle: Gegner gewann den Ball bei "
                    + triggersAgainst
                    + (triggersAgainst == 1 ? " Trigger" : " Triggern")
                    + " und die Restverteidigung wurde nie offengelegt.";
        }
        return "Cover held as a role: opponent won the ball on " + triggersAgainst
                + (triggersAgainst == 1 ? " trigger" : " triggers")
                + " and rest defence was never exposed.";
    }

    static String coverRoleNotTested(boolean german) {
        return german
                ? "Absicherung ist als Rolle im Modell, nicht als Prinzip. "
                        + "Gegner gewann den Ball nie bei einem Trigger, "
                        + "also wurde sie nie getestet."
                : "Cover is in the model as a role, not a principle. "
                        + "Opponent never won the ball on a trigger, so it was never tested.";
    }

    // ---- Set pieces ----

    static String setPiecesText(boolean german) {
        return german ? "Standardsituationen (keine Routine im Modell)."
                : "Set pieces (no routine in the model).";
    }

    static String setPiecesEvidence(int forUs, int against, boolean german) {
        if (german) {
            return forUs + (forUs == 1 ? " Standardsituation" : " Standardsituationen")
                    + " für uns, " + against + " dagegen. "
                    + "Keine Routine im Modell, also war jede improvisiert.";
        }
        return forUs + " set piece" + (forUs == 1 ? "" : "s")
                + " for us, " + against + " against. "
                + "No routine in the model, so each one was improvised.";
    }

    // ---- Calibration sub-line (MatchSimHub) ----

    static String calibrationSub(int held, int tested, boolean german) {
        return german
                ? held + " von " + tested + " getesteten Prinzipien hielten."
                : held + " of " + tested + " tested principles held.";
    }

    /** Trigger wording: the established GameLabCopy German table; English
     *  keeps the audit's historical lower-cased TRIGGER_TEXT byte-identical.
     *  Unknown ids pass through unchanged in both languages. */
    private static String triggerText(String trigger, boolean german) {
        if (german) return GameLabCopy.triggerText(trigger, true);
        int i = GameLabEngine.indexOf(GameLabEngine.TRIGGERS, trigger);
        return i < 0 ? trigger : GameLabEngine.TRIGGER_TEXT[i].toLowerCase(Locale.ROOT);
    }
}
