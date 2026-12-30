package com.pitchcraft.coach;

/**
 * Guided-decision and half-time chrome text, English/German twins
 * (german-engine1, 27 Dec 2026). German follows the Settings language
 * choice via {@link AppLanguage}; English is the default and stays
 * byte-identical to the pre-lane hardcoded strings. Same claims and
 * numbers in both languages, du-form, terminology consistent with the
 * simulator chrome (Co-Trainer, Pressing-Auslöser, Restverteidigung,
 * Spielstand, Standardsituation). Engine content — moment titles,
 * option labels, event text — is not chrome and stays as authored.
 * DecisionForecast/DecisionDebrief/DecisionCommitGate text got its own
 * German twins in german-engine2.
 */
final class SimGuidedChrome {

    private SimGuidedChrome() {
    }

    // ---- GuidedDecisionView ----

    static String predictedImpactHead(String label, boolean german) {
        return german
                ? "Vorausgesagte Wirkung von \u201E" + label
                        + "\u201C \u2014 bevor du dich festlegst"
                : "Predicted impact of \"" + label + "\" \u2014 before you commit";
    }

    static String pickOptionHint(boolean german) {
        return german
                ? "W\u00E4hl eine Option, und ihre vorausgesagte Wirkung \u2014 was sie "
                        + "wahrscheinlich bringt, was sie wahrscheinlich kostet und wie "
                        + "unsicher das Modell ist \u2014 erscheint hier, bevor du dich festlegst."
                : "Pick an option and its predicted impact \u2014 what it likely buys, "
                        + "what it likely costs, and how unsure the model is \u2014 "
                        + "appears here before you commit.";
    }

    static String askHint(boolean german) {
        return german ? "Frag den Co-Trainer nach einem Hinweis"
                : "Ask the assistant coach for a hint";
    }

    static String ownCall(boolean german) {
        return german
                ? "Deine Entscheidung allein \u2014 keine Hinweise, keine Hilfen. Die "
                        + "Nachbesprechung beurteilt die Entscheidung danach trotzdem."
                : "Your call alone \u2014 no prompts, no hints. The debrief still judges "
                        + "the decision afterwards.";
    }

    static String workedExampleHead(boolean german) {
        return german ? "MUSTERBEISPIEL \u00B7 HALBZEIT" : "WORKED EXAMPLE \u00B7 HALF-TIME";
    }

    static String talkHead(boolean german) {
        return german ? "DIE ANSPRACHE \u00B7 TON + EINE BOTSCHAFT"
                : "THE TALK \u00B7 TONE + ONE MESSAGE";
    }

    static String routineHead(boolean german) {
        return german ? "N\u00C4CHSTE STANDARDSITUATION \u00B7 ROUTINENPLAN (OPTIONAL)"
                : "NEXT SET PIECE \u00B7 ROUTINE PLAN (OPTIONAL)";
    }

    static String selectedSuffix(boolean german) {
        return german ? ". Ausgew\u00E4hlt." : ". Selected.";
    }

    static String debriefHead(boolean german) {
        return german ? "NACHBESPRECHUNG \u00B7 ENTSCHEIDUNG vs. GL\u00DCCK"
                : "DEBRIEF \u00B7 DECISION vs LUCK";
    }

    static String debriefEmpty(boolean german) {
        return german ? "Noch keine Entscheidung zu besprechen."
                : "No decision to debrief yet.";
    }

    static String coachKChallenges(boolean german) {
        return german ? "Coach K hinterfragt die Entscheidung:"
                : "Coach K challenges the call:";
    }

    static String coachKButton(boolean german) {
        return german ? "Coach K \u2014 hinterfrag diese Entscheidung"
                : "Coach K \u2014 challenge this call";
    }

    static String timelineHead(boolean german) {
        return german ? "ZEITLINIE DER ENTSCHEIDUNGEN" : "DECISION TIMELINE";
    }

    static String timelineEmpty(boolean german) {
        return german
                ? "Noch keine besprochenen Entscheidungen \u2014 deine Entscheidungen "
                        + "reihen sich hier ein."
                : "No debriefed decisions yet \u2014 your calls will line up here.";
    }

    static String momentumSummaryEmpty(boolean german) {
        return german ? "Momentum-Diagramm: noch keine Abschnitte gespielt."
                : "Momentum graph: no stretches played yet.";
    }

    static String momentumSummaryHead(boolean german) {
        return german ? "Momentum-Diagramm: startet ausgeglichen"
                : "Momentum graph: starts level";
    }

    static String momentumWord(boolean german) {
        return german ? "' Momentum " : "' momentum ";
    }

    static String pitchStripDescription(String lineWord, String shape, boolean german) {
        if (german) {
            return "Spielfeldstreifen (schematisch): unsere Linie steht bei dieser "
                    + "Entscheidung " + lineWord
                    + (shape.isEmpty() ? "." : ", Formation " + shape + ".");
        }
        return "Pitch strip (schematic): our line sits " + lineWord + " for this call"
                + (shape.isEmpty() ? "." : ", shape " + shape + ".");
    }

    static String lineWord(float height, boolean german) {
        if (height >= 0.65f) {
            return german ? "hoch, presst nahe am gegnerischen Strafraum"
                    : "high, pressing near their box";
        }
        if (height >= 0.52f) return german ? "mittelhoch" : "mid-high";
        if (height >= 0.42f) return german ? "in unserer Formation" : "in our shape";
        if (height >= 0.32f) {
            return german ? "f\u00FCnf Meter zur\u00FCckgezogen" : "dropped five metres";
        }
        return german ? "tief, zwei kompakte Linien" : "deep, two compact lines";
    }

    static String ourLine(boolean german) {
        return german ? "unsere Linie \u00B7 " : "our line \u00B7 ";
    }

    // ---- MatchSimulatorHalfTimeView ----

    static String halfTimeKicker(boolean german) {
        return german ? "HALBZEIT \u00B7 TRAININGSMODELL" : "HALF-TIME \u00B7 TRAINING MODEL";
    }

    static String halfTimeTitle(boolean german) {
        return german ? "Halbzeit" : "Half-time";
    }

    static String halfTimeSub(boolean german) {
        return german
                ? "Trainingsmodell \u2014 keine Prognose. Was die erste Halbzeit sagt, "
                        + "und eine \u00C4nderung, die du verteidigen musst."
                : "Training model \u2014 not a prediction. What the first half says, "
                        + "and one change you must defend.";
    }

    static String dataHead(boolean german) {
        return german ? "Was die Daten bisher sagen" : "What the data says so far";
    }

    static String triggersRow(boolean german) {
        return german ? "Ausgef\u00FChrte Pressing-Ausl\u00F6ser"
                : "Pressing triggers executed";
    }

    static String playedThroughRow(boolean german) {
        return german ? "Pressing \u00FCberspielt" : "Played through the press";
    }

    static String restDefenceRow(boolean german) {
        return german ? "Restverteidigung offengelegt" : "Rest defence exposed";
    }

    static String restDefenceSuffix(boolean german) {
        return german ? " \u2014 Spieler vor dem Ball, als er verloren ging"
                : " \u2014 players ahead of the ball when it was lost";
    }

    static String xgRow(boolean german) {
        return german ? "Illustratives xG" : "Illustrative xG";
    }

    static String fatigueRow(boolean german) {
        return german ? "M\u00FCdigkeit \u2014 wir / sie" : "Fatigue \u2014 us / them";
    }

    static String scoreRow(boolean german) {
        return german ? "Spielstand" : "Score";
    }

    static String xgNote(boolean german) {
        return german
                ? "xG ist hier illustrativ \u2014 eine Trainingsmodell-Skizze, keine Messung."
                : "xG here is illustrative \u2014 a training-model sketch, not a measurement.";
    }

    static String failingHead(boolean german) {
        return german ? "Was nicht funktioniert" : "What is failing";
    }

    static String failingEmpty(boolean german) {
        return german
                ? "Keine offengelegten Prinzipien in den bisherigen Pr\u00FCfungen \u2014 "
                        + "die erste Halbzeit hat dein Modell noch nicht gebrochen."
                : "No exposed principles in the checks so far \u2014 the first half "
                        + "has not broken your model yet.";
    }

    static String adjustHead(boolean german) {
        return german ? "Eine Anpassung" : "One adjustment";
    }

    static String adjustFallback(boolean german) {
        return german ? "\u00C4ndere eine Sache f\u00FCr die zweite Halbzeit."
                : "Change one thing for the second half.";
    }

    static String defendHead(boolean german) {
        return german
                ? "Verteidige sie \u2014 warum diese \u00C4nderung, und was k\u00F6nnte schiefgehen?"
                : "Defend it \u2014 why this change, and what could go wrong?";
    }

    static String noteHint(boolean german) {
        return german ? "Deine Begr\u00FCndung, in deinen eigenen Worten\u2026"
                : "Your reasoning, in your own words\u2026";
    }

    static String noteRequired(boolean german) {
        return german
                ? "Eine kurze Notiz ist erforderlich \u2014 du kannst nicht weiter, "
                        + "ohne die \u00C4nderung zu verteidigen."
                : "A short note is required \u2014 you cannot continue without "
                        + "defending the change.";
    }

    static String continueButton(boolean german) {
        return german ? "Weiter zur zweiten Halbzeit" : "Continue to the second half";
    }

    static String selectedCommaSuffix(boolean german) {
        return german ? ", ausgew\u00E4hlt" : ", selected";
    }

    static String toastPickFirst(boolean german) {
        return german ? "W\u00E4hl zuerst die eine Anpassung."
                : "Pick the one adjustment first.";
    }

    static String toastDefendFirst(boolean german) {
        return german
                ? "Verteidige zuerst die \u00C4nderung \u2014 eine kurze Notiz ist erforderlich."
                : "Defend the change first \u2014 a short note is required.";
    }
}
