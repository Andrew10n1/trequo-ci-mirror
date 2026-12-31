package com.pitchcraft.coach;

/**
 * Guided learning content for the connected chain (content-next87,
 * 2026-12-31), deepening the train86 chain wiring: notes ->
 * principles -> game model -> Game Lab stress-test -> feedback
 * revision -> retest.
 *
 * <p>The train86 chain named the current step, the stored counts and
 * one generic example per step. It never said what "done" looks like
 * at a station, never contrasted a weak artefact with a strong one,
 * never asked the coach a check question before moving on, and it
 * dropped the coach's own newest note at exactly the hand-off where
 * the note must become a principle. This class is that missing
 * teaching layer, per step, in English and German:
 *
 * <ul>
 *   <li>{@link #doneWhen} — the exit criterion a coach can verify
 *       from their own stored artefact, not from a score;</li>
 *   <li>{@link #weak} / {@link #strong} — one weak and one strong
 *       artefact for the station, so quality is recognisable before
 *       the coach writes their own;</li>
 *   <li>{@link #check} / {@link #checkAnswer} — one self-check
 *       question with its answer guidance; nothing is graded, no
 *       reply is invented, the coach judges their own artefact;</li>
 *   <li>{@link #carryForward} — the coach's own newest note quoted
 *       back at the principle station, so the hand-off carries their
 *       words instead of only a count;</li>
 *   <li>{@link #phaseName} — the first phase without a principle,
 *       named in the coach's language at the model station.</li>
 * </ul>
 *
 * <p>Honesty: every number a caller shows still comes from stored
 * counts in {@link ChainState}; this class invents no score,
 * percentage or probability, and a quoted note is truncated, never
 * rewritten. Pure Java, no Android imports, plain-JUnit testable.
 */
final class ChainGuide {

    private ChainGuide() {
    }

    /** Exit criterion for the station: what the coach can verify. */
    static String doneWhen(GameLabLoop.Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Fertig, wenn deine Notiz Auslöser, Raum und Reaktion nennt "
                                + "und du sagen kannst, wie oft es passiert ist."
                        : "Done when your note names the trigger, the space and the "
                                + "reaction, and you can say how often it happened.";
            case PRINCIPLE:
                return german
                        ? "Fertig, wenn dein Prinzip als Wenn-dann-Satz steht: ein "
                                + "erkennbarer Auslöser, eine Aktion, ein Verantwortlicher."
                        : "Done when your principle reads as an if-then sentence: one "
                                + "recognisable trigger, one action, one owner.";
            case MODEL:
                return german
                        ? "Fertig, wenn jede Phase mindestens ein Prinzip hat und kein "
                                + "Prinzip einem anderen widerspricht."
                        : "Done when every phase holds at least one principle and no "
                                + "principle contradicts another.";
            case REVISE:
                return german
                        ? "Fertig, wenn die Überarbeitung benennt, welches Prinzip sich "
                                + "ändert und woran du im nächsten Spiel die Wirkung erkennst."
                        : "Done when the revision names which principle changes and how "
                                + "you will see the effect in the next match.";
            case STRESS:
            default:
                return german
                        ? "Fertig, wenn du die offenen Punkte gelesen hast und für jeden "
                                + "sagen kannst: Modellfehler oder Grenze der Faustregel."
                        : "Done when you have read the open points and can say for each: "
                                + "flaw in the model, or limit of the rule of thumb.";
        }
    }

    /** One weak artefact for the station: recognisable, not mocking. */
    static String weak(GameLabLoop.Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Schwach: \u201EWir waren schlecht im Pressing.\u201C Kein Auslöser, "
                                + "kein Raum, keine Wiederholung \u2013 daraus wird kein Prinzip."
                        : "Weak: \u201CWe were bad at pressing.\u201D No trigger, no space, "
                                + "no repetition \u2013 no principle can grow from that.";
            case PRINCIPLE:
                return german
                        ? "Schwach: \u201EAggressiv pressen.\u201C Eine Absicht ohne Auslöser: "
                                + "Jeder Spieler entscheidet selbst, wann es beginnt."
                        : "Weak: \u201CPress aggressively.\u201D An intention with no trigger: "
                                + "every player decides alone when it starts.";
            case MODEL:
                return german
                        ? "Schwach: Fünf Phasen voller Prinzipien, aber nichts für den "
                                + "Moment nach dem Ballverlust \u2013 dort improvisiert die Mannschaft."
                        : "Weak: five phases full of principles, but nothing for the moment "
                                + "after losing the ball \u2013 there the team improvises.";
            case REVISE:
                return german
                        ? "Schwach: \u201EBeim nächsten Mal besser stehen.\u201C Nichts wurde "
                                + "geändert, also kann der erneute Test nichts zeigen."
                        : "Weak: \u201CStand better next time.\u201D Nothing was changed, so "
                                + "the retest can show nothing.";
            case STRESS:
            default:
                return german
                        ? "Schwach: Nur die bestandenen Situationen lesen und den Rest als "
                                + "\u201Epasst schon\u201C abhaken."
                        : "Weak: reading only the situations you passed and filing the rest "
                                + "as \u201Cclose enough\u201D.";
        }
    }

    /** One strong artefact for the station, in a different phase each. */
    static String strong(GameLabLoop.Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Stark: \u201EDreimal spielte ihr linker Verteidiger den Ball "
                                + "zurück zum Torwart, unser Flügel kam zu spät, und sie "
                                + "verlagerten frei auf die andere Seite.\u201C"
                        : "Strong: \u201CThree times their left back played back to the "
                                + "keeper, our winger arrived late, and they switched play "
                                + "freely to the far side.\u201D";
            case PRINCIPLE:
                return german
                        ? "Stark: \u201EWenn der Ball zum Torwart zurückgeht, sprintet "
                                + "unser Flügel auf ihn, der Stürmer sperrt den Pass zum "
                                + "rechten Verteidiger.\u201C"
                        : "Strong: \u201CWhen the ball goes back to their keeper, our "
                                + "winger sprints at him and the striker screens the pass "
                                + "to the right back.\u201D";
            case MODEL:
                return german
                        ? "Stark: Das Pressing-Prinzip und das Prinzip nach Ballverlust "
                                + "nennen denselben Auslöser, also greifen sie ineinander "
                                + "statt sich zu widersprechen."
                        : "Strong: the pressing principle and the after-loss principle name "
                                + "the same trigger, so they interlock instead of "
                                + "contradicting each other.";
            case REVISE:
                return german
                        ? "Stark: \u201EStatt \u201Akompakt\u2018 steht jetzt: Bei Ball auf "
                                + "dem Flügel schließt unser Sechser den Raum vor der Abwehr. "
                                + "Erkennbar daran, dass Rückpässe an die Strafraumkante "
                                + "seltener frei sind.\u201C"
                        : "Strong: \u201CInstead of \u2018stay compact\u2019 it now reads: "
                                + "when the ball is wide, our six closes the space in front "
                                + "of the defence. Visible when cut-backs to the edge of the "
                                + "box stop being free.\u201D";
            case STRESS:
            default:
                return german
                        ? "Stark: Den schwersten offenen Punkt zuerst nehmen, ein Prinzip "
                                + "ändern, dieselbe Situation erneut fahren und vergleichen."
                        : "Strong: taking the hardest open point first, changing one "
                                + "principle, rerunning the same situation and comparing.";
        }
    }

    /** One self-check question for the station; never auto-graded. */
    static String check(GameLabLoop.Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Selbstcheck: Könnte ein anderer Trainer aus deiner Notiz allein "
                                + "die Szene auf dem Platz wiederfinden?"
                        : "Self-check: could another coach find the scene on the pitch "
                                + "from your note alone?";
            case PRINCIPLE:
                return german
                        ? "Selbstcheck: Erkennt dein Spieler den Auslöser im Tempo, ohne "
                                + "dass du von der Seitenlinie rufst?"
                        : "Self-check: will your player recognise the trigger at match "
                                + "speed, without you shouting from the touchline?";
            case MODEL:
                return german
                        ? "Selbstcheck: Wenn der Gegner genau das Gegenteil deiner "
                                + "Stärke tut, welche Phase antwortet zuerst?"
                        : "Self-check: if the opponent does the exact opposite of your "
                                + "strength, which phase answers first?";
            case REVISE:
                return german
                        ? "Selbstcheck: Hast du genau eine Sache geändert, sodass der "
                                + "erneute Test dir etwas beibringen kann?"
                        : "Self-check: did you change exactly one thing, so the retest "
                                + "can actually teach you something?";
            case STRESS:
            default:
                return german
                        ? "Selbstcheck: Welcher offene Punkt würde dich am Samstag am "
                                + "meisten kosten, wenn er echt ist?"
                        : "Self-check: which open point would cost you most on Saturday "
                                + "if it is real?";
        }
    }

    /** Answer guidance for {@link #check}: what a good answer contains. */
    static String checkAnswer(GameLabLoop.Step step, boolean german) {
        switch (step) {
            case OBSERVE:
                return german
                        ? "Gute Antwort: Auslöser, Raum und Reaktion stehen in der Notiz, "
                                + "und eine andere Erklärung ist ausgeschlossen oder notiert."
                        : "Good answer: trigger, space and reaction are in the note, and "
                                + "one alternative explanation is ruled out or written down.";
            case PRINCIPLE:
                return german
                        ? "Gute Antwort: Der Auslöser ist ein Ball- oder Gegnerereignis, "
                                + "kein Gefühl \u2013 Rückpass, schlechter Kontakt, Ball auf "
                                + "dem Flügel."
                        : "Good answer: the trigger is a ball or opponent event, not a "
                                + "feeling \u2013 a back pass, a poor touch, the ball going wide.";
            case MODEL:
                return german
                        ? "Gute Antwort: Du kannst die Phase und ihr Prinzip nennen, ohne "
                                + "im Modell zu blättern."
                        : "Good answer: you can name the phase and its principle without "
                                + "scrolling through the model.";
            case REVISE:
                return german
                        ? "Gute Antwort: Eine Änderung, ein erkennbares Zeichen im Spiel, "
                                + "ein erneuter Test derselben Situation."
                        : "Good answer: one change, one visible sign in the match, one "
                                + "retest of the same situation.";
            case STRESS:
            default:
                return german
                        ? "Gute Antwort: Der Punkt mit dem klarsten Spielmoment, nicht der "
                                + "mit der lautesten Formulierung."
                        : "Good answer: the point with the clearest match moment, not the "
                                + "one with the loudest wording.";
        }
    }

    /**
     * The hand-off line: the coach's own newest note quoted back at the
     * principle station, so the principle is written from their words.
     * Empty outside PRINCIPLE or when no note exists; the note is
     * flattened and truncated, never rewritten or completed.
     */
    static String carryForward(GameLabLoop.Step step, String newestNote, boolean german) {
        if (step != GameLabLoop.Step.PRINCIPLE || newestNote == null) return "";
        String flat = newestNote.replaceAll("\\s+", " ").trim();
        if (flat.isEmpty()) return "";
        if (flat.length() > 90) flat = flat.substring(0, 87).trim() + "\u2026";
        return german
                ? "Deine neueste Notiz: \u201E" + flat + "\u201C \u2013 mache daraus "
                        + "einen Wenn-dann-Satz."
                : "Your newest note: \u201C" + flat + "\u201D \u2013 turn it into an "
                        + "if-then sentence.";
    }

    /**
     * First-test versus retest wording at the stress station, from the
     * stored timestamps only. A revision newer than the last evidence
     * means retest the same situation; no evidence yet means first
     * test; clear evidence means a harder retest, never "done".
     */
    static String stressKind(long evidenceAt, long revisionAt, boolean german) {
        if (evidenceAt > 0 && revisionAt > evidenceAt) {
            return german
                    ? "Erneuter Test: Fahre dieselbe Situation wie vor der "
                            + "Überarbeitung, sonst vergleichst du zwei verschiedene Fragen."
                    : "Retest: run the same situation as before the revision, or you "
                            + "are comparing two different questions.";
        }
        if (evidenceAt <= 0) {
            return german
                    ? "Erster Test: Es gibt noch kein gespeichertes Ergebnis, also ist "
                            + "jeder offene Punkt eine neue Frage an dein Modell."
                    : "First test: there is no stored result yet, so every open point "
                            + "is a new question to your model.";
        }
        return german
                ? "Härterer erneuter Test: Das letzte Ergebnis war klar, also nimm "
                        + "eine schwerere Situation statt derselben."
                : "Harder retest: the last result was clear, so take a harder "
                        + "situation instead of the same one.";
    }

    /** Phase display name in the coach's language; unknown ids pass through. */
    static String phaseName(String phaseId, boolean german) {
        if (phaseId == null) return "";
        if (!german) {
            int i = indexOfPhase(phaseId);
            return i >= 0 ? GameLabEngine.PHASE_NAMES[i] : phaseId;
        }
        switch (phaseId) {
            case "buildUp": return "Spielaufbau";
            case "attack": return "Angriff";
            case "defend": return "Verteidigen";
            case "transAtt": return "Ballgewinn";
            case "transDef": return "Ballverlust";
            case "setPiece": return "Standards";
            default: return phaseId;
        }
    }

    private static int indexOfPhase(String phaseId) {
        for (int i = 0; i < GameLabEngine.PHASES.length; i++) {
            if (GameLabEngine.PHASES[i].equals(phaseId)) return i;
        }
        return -1;
    }
}
