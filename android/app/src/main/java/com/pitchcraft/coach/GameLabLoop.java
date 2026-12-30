package com.pitchcraft.coach;

/**
 * The owner's GameLab loop as one wired chain, not five separate rooms:
 * match notes / observations -> principles -> game model -> Game Lab AI
 * sparring + simulation stress-tests -> feedback revises the principles /
 * model -> retest. This class is the pure state machine behind the loop
 * panel on GameLabScreen: given only counts and timestamps that already
 * exist on the device (notebook entries, written principles, covered
 * phases, stored stress/sparring evidence, the last recorded revision),
 * it names the one step the coach is actually on and the guided
 * explain / example / next move for that step, in English and German.
 *
 * <p>Honesty rules, same as the rest of GameLab: no score, no percentage,
 * no invented probability. The only numbers shown are the coach's own
 * stored counts, passed in by the caller. A stress-test or sparring flag
 * is a rule-of-thumb challenge to a written model, not evidence about a
 * real opponent, and every step says so where it matters. Nothing here
 * advances the loop by itself: each step's action is a real tap on the
 * screen (save an observation prompt to the notebook, open the principle
 * editor, open the first empty phase, open the stress tests, or record
 * a revision back into the notebook), and recording a revision moves
 * the loop to retest instead of leaving feedback as dead text.
 *
 * <p>Pure Java, no Android and no org.json imports, so it is plain-JUnit
 * testable. The screen owns all storage reads and writes.
 */
final class GameLabLoop {

    /** The five stations of the loop, in order. REVISE loops back to STRESS. */
    enum Step { OBSERVE, PRINCIPLE, MODEL, STRESS, REVISE }

    /** What the panel's one action button does for the current step. */
    enum Action { SAVE_OBSERVATION_PROMPT, OPEN_PRINCIPLES, OPEN_EMPTY_PHASE, OPEN_TEST, RECORD_REVISION }

    /** Store key for the last revision timestamp (epoch millis as text). */
    static final String REVISION_KEY = "gamelab.loop.revision.v1";
    /** Notebook tag for entries this loop writes, so they are findable. */
    static final String NOTE_TAG = "gamelab-loop";

    private GameLabLoop() {
    }

    /**
     * The step the coach is on, from stored evidence only.
     *
     * @param notes          notebook entries on the device
     * @param principles     principles written across all phases
     * @param phasesCovered  phases with at least one principle
     * @param phasesTotal    phases in the model (GameLabEngine.PHASES.length)
     * @param openFlags      current sparring flags plus exposed/partial
     *                       scenarios in the stored evidence
     * @param evidenceAt     newest stored stress/sparring timestamp, 0 if none
     * @param revisionAt     last recorded revision timestamp, 0 if none
     */
    static Step step(int notes, int principles, int phasesCovered, int phasesTotal,
                     int openFlags, long evidenceAt, long revisionAt) {
        if (notes <= 0 && principles <= 0) return Step.OBSERVE;
        if (principles <= 0) return Step.PRINCIPLE;
        if (phasesTotal > 0 && phasesCovered < phasesTotal) return Step.MODEL;
        // No test evidence yet, or the model was revised after the last
        // evidence: the honest next move is to stress-test what is written
        // now, never to judge it from the older run.
        if (evidenceAt <= 0 || revisionAt > evidenceAt) return Step.STRESS;
        if (openFlags > 0) return Step.REVISE;
        // Evidence exists and nothing is open in it: not "done" — the loop
        // asks for a harder retest, because a clear rule-of-thumb run is
        // weak evidence, not proof the model holds against a real team.
        return Step.STRESS;
    }

    static Action actionFor(Step step) {
        switch (step) {
            case OBSERVE: return Action.SAVE_OBSERVATION_PROMPT;
            case PRINCIPLE: return Action.OPEN_PRINCIPLES;
            case MODEL: return Action.OPEN_EMPTY_PHASE;
            case REVISE: return Action.RECORD_REVISION;
            case STRESS:
            default: return Action.OPEN_TEST;
        }
    }

    /** "1 Observe -> 2 Principle -> ..." with the current step marked. */
    static String stepLine(Step current, boolean german) {
        String[] names = german
                ? new String[]{"Beobachten", "Prinzip", "Spielmodell", "Stresstest", "Überarbeiten"}
                : new String[]{"Observe", "Principle", "Game model", "Stress-test", "Revise"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            if (i > 0) sb.append("  \u2192  ");
            if (Step.values()[i] == current) sb.append("\u25B6 ");
            sb.append(i + 1).append(' ').append(names[i]);
        }
        return sb.toString();
    }

    static String heading(boolean german) {
        return german ? "Deine GameLab-Schleife" : "Your GameLab loop";
    }

    /** Guided explanation of the current step, using only the real counts. */
    static String explain(Step step, int notes, int principles, int phasesCovered,
                          int phasesTotal, int openFlags, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Alles beginnt mit einer Spielbeobachtung, nicht mit einer Formation. "
                                + "Notiere, was du wirklich gesehen hast: Auslöser, Raum, Reaktion. "
                                + "Ohne Beobachtung ist jedes Prinzip nur eine Meinung."
                        : "Everything starts with a match observation, not a formation. "
                                + "Write what you actually saw: the trigger, the space, the reaction. "
                                + "Without an observation, every principle is only an opinion.";
            case PRINCIPLE:
                return german
                        ? "Du hast " + notes + " Notiz(en), aber noch kein Prinzip. Verdichte eine "
                                + "Beobachtung zu einem Wenn-dann-Satz: Wenn der Auslöser kommt, dann "
                                + "tun wir das. Ein Prinzip muss so klar sein, dass ein Spieler es im "
                                + "Spiel wiedererkennt."
                        : "You have " + notes + " note(s) but no principle yet. Compress one "
                                + "observation into an if-then sentence: when the trigger comes, we do "
                                + "this. A principle must be clear enough for a player to recognise it "
                                + "in the match.";
            case MODEL:
                return german
                        ? "Dein Spielmodell hat " + principles + " Prinzip(ien) in " + phasesCovered
                                + " von " + phasesTotal + " Phasen. Eine leere Phase ist keine neutrale "
                                + "Phase: Dort entscheidet der Gegner, was passiert. Schließe die erste "
                                + "leere Phase, bevor du testest."
                        : "Your game model has " + principles + " principle(s) across " + phasesCovered
                                + " of " + phasesTotal + " phases. An empty phase is not a neutral "
                                + "phase: there, the opponent decides what happens. Close the first "
                                + "empty phase before you test.";
            case REVISE:
                return german
                        ? "Der Stresstest und der Sparring-Partner lassen " + openFlags + " offene(n) "
                                + "Punkt(e) stehen. Das ist kein Urteil über deine Mannschaft, sondern "
                                + "eine Herausforderung an den geschriebenen Text: Welches Prinzip "
                                + "änderst du, und woran erkennst du im nächsten Spiel, ob es hilft?"
                        : "The stress-test and the sparring partner leave " + openFlags + " open "
                                + "point(s). That is not a verdict on your team; it is a challenge to "
                                + "the written text: which principle do you change, and how will you "
                                + "see in the next match whether it helped?";
            case STRESS:
            default:
                return german
                        ? "Dein Modell ist geschrieben. Jetzt muss es gegen Widerstand bestehen: "
                                + "Stresstest-Situationen und der KI-Sparring-Partner greifen die "
                                + "schwächste Phase an. Das sind Faustregeln gegen deinen Text, keine "
                                + "Vorhersage über einen echten Gegner."
                        : "Your model is written. Now it has to hold against resistance: stress-test "
                                + "situations and the AI sparring partner attack the weakest phase. "
                                + "These are rules of thumb against your text, not a prediction about "
                                + "a real opponent.";
        }
    }

    /** One concrete worked example per step, so the move is never abstract. */
    static String example(Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Beispiel: \u201EImmer wenn ihr Sechser sich fallen ließ, wurde unser "
                                + "Stürmer allein gelassen und der zweite Ball ging an sie.\u201C"
                        : "Example: \u201CEvery time their six dropped in, our striker was left "
                                + "alone and the second ball went to them.\u201D";
            case PRINCIPLE:
                return german
                        ? "Beispiel: Aus der Notiz wird \u201EWenn ihr Sechser sich fallen lässt, "
                                + "rückt unser Zehner auf ihn und der Stürmer sperrt den Rückpass.\u201C"
                        : "Example: the note becomes \u201CWhen their six drops in, our ten steps "
                                + "onto him and the striker screens the return pass.\u201D";
            case MODEL:
                return german
                        ? "Beispiel: Pressing ohne Prinzip für den Moment nach dem Ballverlust "
                                + "heißt: Der erste Pass des Gegners geht in offenen Raum."
                        : "Example: pressing with no principle for the moment after losing the "
                                + "ball means their first pass goes into open space.";
            case REVISE:
                return german
                        ? "Beispiel: Statt \u201Ekompakt stehen\u201C schreibst du, wer den Raum "
                                + "vor der Abwehr schließt, wenn der Ball auf dem Flügel ist \u2013 "
                                + "und testest genau diese Situation erneut."
                        : "Example: instead of \u201Cstay compact\u201D you write who closes the "
                                + "space in front of the defence when the ball is wide \u2013 then you "
                                + "retest exactly that situation.";
            case STRESS:
            default:
                return german
                        ? "Beispiel: Die Situation \u201Ehohes Pressing gegen einen ruhigen "
                                + "Spielaufbau\u201C zeigt, ob dein Pressing-Prinzip einen Auslöser "
                                + "nennt oder nur eine Absicht."
                        : "Example: the \u201Chigh press against a calm build-up\u201D situation "
                                + "shows whether your pressing principle names a trigger or only an "
                                + "intention.";
        }
    }

    /** The single next move, matching actionFor(step). */
    static String next(Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Nächster Schritt: Speichere die Beobachtungsfrage in dein Notizbuch und "
                                + "beantworte sie nach dem nächsten Spiel oder Video."
                        : "Next step: save the observation prompt to your notebook and answer it "
                                + "after the next match or video.";
            case PRINCIPLE:
                return german
                        ? "Nächster Schritt: Öffne die Prinzipien und wähle Auslöser und Aktion, "
                                + "die zu deiner neuesten Notiz passen."
                        : "Next step: open Principles and pick the trigger and action that match "
                                + "your newest note.";
            case MODEL:
                return german
                        ? "Nächster Schritt: Öffne die erste leere Phase und schreibe dort ein "
                                + "Prinzip, bevor du weiter testest."
                        : "Next step: open the first empty phase and write one principle there "
                                + "before you test further.";
            case REVISE:
                return german
                        ? "Nächster Schritt: Halte die Überarbeitung im Notizbuch fest. Danach "
                                + "fordert dich die Schleife zum erneuten Test auf \u2013 Feedback wird "
                                + "so zur Änderung, nicht zu totem Text."
                        : "Next step: record the revision in your notebook. The loop then asks "
                                + "you to retest \u2013 feedback becomes a change, not dead text.";
            case STRESS:
            default:
                return german
                        ? "Nächster Schritt: Öffne den Test, fahre die Situationen und lies die "
                                + "offenen Punkte als Fragen an dein Modell."
                        : "Next step: open Test, run the situations, and read the open points as "
                                + "questions to your model.";
        }
    }

    /** Honest uncertainty for the current step; never a fake number. */
    static String uncertainty(Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Unsicherheit: Eine Beobachtung ist ein Ausschnitt. Sie kann Zufall, "
                                + "Gegner oder Spielstand sein \u2013 erst Wiederholung macht sie belastbar."
                        : "Uncertainty: one observation is a slice. It may be chance, the opponent "
                                + "or the score \u2013 only repetition makes it trustworthy.";
            case PRINCIPLE:
                return german
                        ? "Unsicherheit: Das Prinzip ist eine Hypothese. Ob Spieler den Auslöser "
                                + "im Tempo erkennen, zeigt erst Training und Spiel."
                        : "Uncertainty: the principle is a hypothesis. Whether players spot the "
                                + "trigger at match speed only shows in training and matches.";
            case MODEL:
                return german
                        ? "Unsicherheit: Phasen abdecken heißt nicht, dass die Prinzipien "
                                + "zusammenpassen. Widersprüche findet erst der Stresstest."
                        : "Uncertainty: covering every phase does not mean the principles fit "
                                + "together. Contradictions only surface under stress.";
            case REVISE:
                return german
                        ? "Unsicherheit: Ein offener Punkt kann ein Fehler im Modell oder eine "
                                + "Grenze der Faustregel sein. Ändere eines, teste erneut, vergleiche."
                        : "Uncertainty: an open point may be a flaw in the model or a limit of "
                                + "the rule of thumb. Change one thing, retest, compare.";
            case STRESS:
            default:
                return german
                        ? "Unsicherheit: Bestandene Situationen beweisen nichts über Samstag. "
                                + "Sie zeigen nur, dass der geschriebene Text in sich stimmig ist."
                        : "Uncertainty: passing situations proves nothing about Saturday. It only "
                                + "shows the written text is internally consistent.";
        }
    }

    static String actionLabel(Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german ? "Beobachtungsfrage ins Notizbuch" : "Save observation prompt to notebook";
            case PRINCIPLE:
                return german ? "Prinzip aus der Notiz schreiben" : "Write a principle from the note";
            case MODEL:
                return german ? "Erste leere Phase öffnen" : "Open the first empty phase";
            case REVISE:
                return german ? "Überarbeitung im Notizbuch festhalten" : "Record revision in notebook";
            case STRESS:
            default:
                return german ? "Stresstest öffnen" : "Open the stress-test";
        }
    }

    /** Notebook text saved at OBSERVE: a question to answer, never a fake note. */
    static String observationPrompt(boolean german) {
        return german
                ? "GameLab-Beobachtung (nach dem Spiel ausfüllen): Was hast du gesehen? "
                        + "Auslöser: \u2026 Raum: \u2026 Reaktion unserer Mannschaft: \u2026 "
                        + "Wie oft ist es passiert, und was könnte es sonst erklären?"
                : "GameLab observation (fill in after the match): what did you see? "
                        + "Trigger: \u2026 Space: \u2026 Our reaction: \u2026 "
                        + "How often did it happen, and what else could explain it?";
    }

    /**
     * Notebook text saved at REVISE: the top open point in the sparring
     * partner's own words plus the change the coach commits to checking.
     * Empty flag text stays empty-handed rather than inventing a finding.
     */
    static String revisionNote(String flagTitle, String flagTry, boolean german) {
        String title = flagTitle == null ? "" : flagTitle.trim();
        String tryIt = flagTry == null ? "" : flagTry.trim();
        if (german) {
            return "GameLab-Überarbeitung: Offener Punkt aus Stresstest/Sparring: "
                    + (title.isEmpty() ? "(kein einzelner Punkt gespeichert)" : title)
                    + (tryIt.isEmpty() ? "" : " Vorschlag: " + tryIt)
                    + " Meine Änderung am Prinzip/Modell: \u2026 "
                    + "Woran ich im nächsten Spiel erkenne, ob sie hilft: \u2026 "
                    + "Danach: dieselbe Situation erneut testen.";
        }
        return "GameLab revision: open point from stress-test/sparring: "
                + (title.isEmpty() ? "(no single point stored)" : title)
                + (tryIt.isEmpty() ? "" : " Suggested try: " + tryIt)
                + " My change to the principle/model: \u2026 "
                + "How I will see in the next match whether it helped: \u2026 "
                + "Then: retest the same situation.";
    }

    static String savedToast(boolean german) {
        return german ? "Im Notizbuch gespeichert" : "Saved to your notebook";
    }
}
