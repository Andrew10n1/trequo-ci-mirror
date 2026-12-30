package com.pitchcraft.coach;

/**
 * Rubric depth for the feedback loop (Lane 6 deepening, 2026-12-03).
 *
 * <p>Two gaps in the loop's rubric ({@link FeedbackRubric}) as shipped: the scorer returns a
 * number and a one-line note per axis, but never says what that number means — a 4 on
 * falsification reads the same as a 4 on observation — and the same generic bar is applied
 * to every exercise, so a knowledge check is judged as if it were a match review.
 *
 * <p>This class closes both gaps without touching the scorer or its thresholds:
 * <ul>
 *   <li>Per-level descriptors: {@link #describe(String, int)} says what a score means on
 *       one axis, in five bands (0-2, 3-4, 5-6, 7-8, 9-10). The bands describe the answer
 *       as written, never the learner: "no logged detail stated", not "you are weak at
 *       observing".</li>
 *   <li>Per-exercise calibration: {@link #calibrationFor(ExerciseType)} says what "good"
 *       looks like for THIS exercise type — a decision, a match review, a lesson knowledge
 *       check, a session debrief, a track-level review — and what to look for on each axis.
 *       A knowledge check is not a match review: its falsification bar is one line ("wrong
 *       if…"), while a decision lives or dies on its falsification. The calibration never
 *       changes a score; it changes what the score is read against, and
 *       {@link #calibratedNotes(FeedbackRubric.RubricResult, ExerciseType)} appends that
 *       reading to the scorer's own notes.</li>
 * </ul>
 *
 * <p>Pure Java, no Android classes, no storage. The pass rule and the 0-10 scales stay
 * exactly where {@link FeedbackRubric} defines them; this class only words them.
 * Implemented, not compiled or run.
 */
final class FeedbackRubricDescriptors {

    /** What the loop scores, by exercise type. */
    enum ExerciseType {
        /** A decision-trainer scenario: one call, one alternative, one test. */
        DECISION,
        /** A match review: a reading of a whole match against its log. */
        MATCH_REVIEW,
        /** A lesson knowledge check: the right answer, in the learner's own words. */
        KNOWLEDGE_CHECK,
        /** A daily session debrief: what changed since the last session. */
        SESSION_DEBRIEF,
        /** A track-level review: a pattern across attempts, not one answer. */
        TRACK
    }

    /** What "good" looks like for one exercise type, and what to look for per axis. */
    static final class Calibration {
        /** One line: what a good answer to this exercise type looks like. */
        final String goodLooksLike;
        /** Per axis (observation, interpretation, falsification, principle): what to look for. */
        final String[] axisEmphasis;

        Calibration(String goodLooksLike, String[] axisEmphasis) {
            this.goodLooksLike = goodLooksLike == null ? "" : goodLooksLike;
            this.axisEmphasis = axisEmphasis == null
                    ? new String[]{"", "", "", ""} : axisEmphasis.clone();
        }
    }

    private static final String[] AXES = {"observation", "interpretation", "falsification", "principle"};

    /**
     * Per-level descriptors, per axis, in five bands. Index: 0 = 0-2, 1 = 3-4, 2 = 5-6,
     * 3 = 7-8, 4 = 9-10. Each line describes the answer as written, in observable terms:
     * what is named in the text (a minute, a count, an event, a side, a zone), how many
     * such details appear, and which words mark the claim as a reading or a test. Two
     * neighbouring bands always differ by something countable — a detail present or
     * absent, a qualifier word present or absent, a minute or count present or absent —
     * never by a vague degree ("thin", "weak"). The bands describe the answer, never
     * the learner.
     */
    private static final String[][] DESCRIPTORS = {
            // observation — what is named: minute, count, event, side, zone; a cause claimed or not.
            {
                    "Nothing stated that could be checked against the log — no claim and no logged detail.",
                    "A claim is made, but no logged detail supports it — no minute, count, event or side is named.",
                    "One logged detail is named — a single minute, count, event or side — and nothing else.",
                    "Logged details are named — a minute or a count, plus the side — and no cause is claimed.",
                    "A precise logged event — minute, count, side and zone — stated without claiming a cause."
            },
            // interpretation — a claim tied to a logged detail, marked as a reading or stated as a fact.
            {
                    "No claim made about what the observation means.",
                    "A claim, but untied to the observation — it names no detail from what was logged.",
                    "A claim tied to one logged detail, but stated as a fact — no word like suggests, could or might marks it as a reading.",
                    "A claim tied to a logged detail, stated as a reading — a word like suggests, could or might marks it as a reading, not a fact.",
                    "A reading tied to a precise logged detail, held as a reading, with its limit named — what it does not show."
            },
            // falsification — a test named, an observable named, the flip condition named.
            {
                    "No test named: nothing observable would show this reading wrong.",
                    "A check is named, but no observable is — nothing to count, watch for or look up.",
                    "An observable is named, but not what would make the reading wrong — no minute, count or threshold that flips it.",
                    "A concrete observable that would show the reading wrong, with a minute or a count for where to look.",
                    "A sharp test: the exact observable, where to look for it, and what it would mean if it went the other way."
            },
            // principle — a principle named, tied to the situation, with the action it calls for.
            {
                    "No principle stated, and no action either.",
                    "An action stated, but no principle behind it.",
                    "A principle named, but floating — not tied to this situation or its logged detail.",
                    "A principle stated and tied to the situation, with the action it calls for.",
                    "A principle tied to the observed detail and the action, stated as the team's model, not a slogan."
            }
    };


    /** German mirror of {@link #DESCRIPTORS}, same axis/band indexing. */
    private static final String[][] DESCRIPTORS_DE = {
            {
                    "Nichts genannt, das gegen das Protokoll geprüft werden könnte — keine Aussage und kein protokolliertes Detail.",
                    "Eine Aussage wird gemacht, aber kein protokolliertes Detail stützt sie — keine Minute, Anzahl, kein Ereignis oder keine Seite genannt.",
                    "Ein protokolliertes Detail ist genannt — eine einzelne Minute, Anzahl, ein Ereignis oder eine Seite — und sonst nichts.",
                    "Protokollierte Details sind genannt — eine Minute oder eine Anzahl, plus die Seite — und keine Ursache wird behauptet.",
                    "Ein präzises protokolliertes Ereignis — Minute, Anzahl, Seite und Zone — genannt, ohne eine Ursache zu behaupten."
            },
            {
                    "Keine Aussage darüber, was die Beobachtung bedeutet.",
                    "Eine Aussage, aber ungebunden an die Beobachtung — sie nennt kein Detail aus dem Protokollierten.",
                    "Eine Aussage, an ein protokolliertes Detail gebunden, aber als Fakt formuliert — kein Wort wie deutet, könnte oder vielleicht markiert sie als Deutung.",
                    "Eine Aussage, an ein protokolliertes Detail gebunden, als Deutung formuliert — ein Wort wie deutet, könnte oder vielleicht markiert sie als Deutung, nicht als Fakt.",
                    "Eine Deutung, an ein präzises protokolliertes Detail gebunden, als Deutung gehalten, mit ihrer Grenze genannt — was sie nicht zeigt."
            },
            {
                    "Kein Test genannt: Nichts Beobachtbares würde diese Deutung als falsch zeigen.",
                    "Eine Prüfung ist genannt, aber nichts Beobachtbares — nichts zu zählen, zu beobachten oder nachzuschlagen.",
                    "Etwas Beobachtbares ist genannt, aber nicht, was die Deutung falsch machen würde — keine Minute, Anzahl oder Schwelle, die sie kippt.",
                    "Etwas konkret Beobachtbares, das die Deutung als falsch zeigen würde, mit einer Minute oder Anzahl, wo zu suchen ist.",
                    "Ein scharfer Test: das genaue Beobachtbare, wo es zu suchen ist und was es bedeuten würde, wenn es anders ausginge."
            },
            {
                    "Kein Prinzip genannt, und auch keine Handlung.",
                    "Eine Handlung genannt, aber kein Prinzip dahinter.",
                    "Ein Prinzip genannt, aber schwebend — nicht an diese Situation oder ihr protokolliertes Detail gebunden.",
                    "Ein Prinzip genannt und an die Situation gebunden, mit der Handlung, die es verlangt.",
                    "Ein Prinzip, an das beobachtete Detail und die Handlung gebunden, als Modell des Teams formuliert, nicht als Slogan."
            }
    };

    /** The band index for a 0-10 score (0 = 0-2, 1 = 3-4, 2 = 5-6, 3 = 7-8, 4 = 9-10). */
    static int band(int score) {
        if (score <= 2) return 0;
        if (score <= 4) return 1;
        if (score <= 6) return 2;
        if (score <= 8) return 3;
        return 4;
    }

    /** What a score means on one axis ("observation", "interpretation", "falsification", "principle"). */
    static String describe(String axis, int score) {
        return describe(axis, score, false);
    }

    static String describe(String axis, int score, boolean german) {
        int index = -1;
        for (int i = 0; i < AXES.length; i++) {
            if (AXES[i].equals(axis)) {
                index = i;
                break;
            }
        }
        if (index < 0) return "";
        int clamped = Math.max(0, Math.min(10, score));
        return (german ? DESCRIPTORS_DE : DESCRIPTORS)[index][band(clamped)];
    }

    /** What "good" looks like for one exercise type, and what to look for on each axis. */
    static Calibration calibrationFor(ExerciseType type) {
        return calibrationFor(type, false);
    }

    static Calibration calibrationFor(ExerciseType type, boolean german) {
        if (type == null) type = ExerciseType.DECISION;
        if (german) return calibrationDe(type);
        switch (type) {
            case MATCH_REVIEW:
                return new Calibration(
                        "A good match review reads the whole match in counts and thirds, not one moment: "
                                + "what happened most, where, and what that suggests — with the test that would overturn it.",
                        new String[]{
                                "Look for counts and thirds, not one moment: how many, where, for which side.",
                                "Look for a reading tied to those counts — what the spread suggests, held as a reading.",
                                "Look for the test across the match, not one incident: what count would have to be different.",
                                "Look for the principle the review is judged against — the team's model, named."
                        });
            case KNOWLEDGE_CHECK:
                return new Calibration(
                        "A good knowledge check is the right answer plus the reason in your own words and "
                                + "the principle it comes from. Falsification counts less here: one line — "
                                + "\"wrong if…\" — is enough, because a quiz answer is a claim about a principle, not a reading of a match.",
                        new String[]{
                                "Look for the fact the answer rests on, stated plainly.",
                                "Look for the reason in the learner's own words, tied to that fact.",
                                "Look for one line only — \"wrong if…\" — a full match test is not expected here.",
                                "Look for the principle by name: the check is passed by knowing why, not only what."
                        });
            case SESSION_DEBRIEF:
                return new Calibration(
                        "A good debrief says what changed since the last session, in numbers, and the one "
                                + "thing to fix next. It compares, it does not just list.",
                        new String[]{
                                "Look for improvement stated in numbers against the last session, not a feeling.",
                                "Look for what the change means — a reading of the session, not a diary entry.",
                                "Look for the one thing to test next session, named as an observable.",
                                "Look for the principle the next session will be judged against."
                        });
            case TRACK:
                return new Calibration(
                        "A good track review is a pattern across attempts, not one answer: where an axis "
                                + "stays weak, and why. One strong answer does not move a track; a repeated weakness does.",
                        new String[]{
                                "Look for the pattern across attempts — the same missing detail, again and again.",
                                "Look for a reading of the pattern, not of one answer.",
                                "Look for the test that would show the pattern breaking — the next attempt, watched for.",
                                "Look for the principle the track is building toward, applied across lessons."
                        });
            case DECISION:
            default:
                return new Calibration(
                        "A good decision is tied to one logged observation, names its alternative, and "
                                + "carries the test that would overturn it. A decision without a test is a guess.",
                        new String[]{
                                "Look for the one logged detail the decision rests on — minute, event, zone.",
                                "Look for the alternative named, not just the chosen call.",
                                "Look for the test first: this axis decides whether the decision is a call or a guess.",
                                "Look for the principle the decision follows — the team's model, applied here."
                        });
        }
    }


    /** German mirror of {@link #calibrationFor(ExerciseType, boolean)} English branch. */
    private static Calibration calibrationDe(ExerciseType type) {
        switch (type) {
            case MATCH_REVIEW:
                return new Calibration(
                        "Eine gute Spielanalyse liest das ganze Spiel in Anzahlen und Dritteln, nicht einen Moment: "
                                + "was am häufigsten geschah, wo, und was das andeutet — mit dem Test, der sie umstoßen würde.",
                        new String[]{
                                "Achte auf Anzahlen und Drittel, nicht einen Moment: wie viele, wo, für welche Seite.",
                                "Achte auf eine Deutung, die an diese Anzahlen gebunden ist — was die Verteilung andeutet, als Deutung gehalten.",
                                "Achte auf den Test über das ganze Spiel, nicht einen Vorfall: Welche Anzahl müsste anders sein?",
                                "Achte auf das Prinzip, an dem die Analyse gemessen wird — das Modell des Teams, benannt."
                        });
            case KNOWLEDGE_CHECK:
                return new Calibration(
                        "Ein guter Wissenstest ist die richtige Antwort plus die Begründung in eigenen Worten und "
                                + "das Prinzip, aus dem sie kommt. Widerlegung zählt hier weniger: eine Zeile — "
                                + "\"falsch, wenn…\" — genügt, weil eine Quizantwort eine Aussage über ein Prinzip ist, keine Deutung eines Spiels.",
                        new String[]{
                                "Achte auf den Fakt, auf dem die Antwort ruht, klar genannt.",
                                "Achte auf die Begründung in den eigenen Worten des Lernenden, an diesen Fakt gebunden.",
                                "Achte nur auf eine Zeile — \"falsch, wenn…\" — ein voller Spieltest wird hier nicht erwartet.",
                                "Achte auf das Prinzip beim Namen: Der Test wird durch das Warum bestanden, nicht nur durch das Was."
                        });
            case SESSION_DEBRIEF:
                return new Calibration(
                        "Eine gute Nachbesprechung sagt, was sich seit der letzten Einheit verändert hat, in Zahlen, und die eine "
                                + "Sache, die als Nächstes zu beheben ist. Sie vergleicht, sie listet nicht nur auf.",
                        new String[]{
                                "Achte auf Verbesserung, in Zahlen gegen die letzte Einheit genannt, nicht ein Gefühl.",
                                "Achte darauf, was die Veränderung bedeutet — eine Deutung der Einheit, kein Tagebucheintrag.",
                                "Achte auf die eine Sache, die nächste Einheit zu testen ist, als Beobachtbares benannt.",
                                "Achte auf das Prinzip, an dem die nächste Einheit gemessen wird."
                        });
            case TRACK:
                return new Calibration(
                        "Eine gute Track-Analyse ist ein Muster über Versuche hinweg, nicht eine Antwort: wo eine Achse "
                                + "schwach bleibt und warum. Eine starke Antwort bewegt keinen Track; eine wiederholte Schwäche schon.",
                        new String[]{
                                "Achte auf das Muster über Versuche hinweg — dasselbe fehlende Detail, immer wieder.",
                                "Achte auf eine Deutung des Musters, nicht einer Antwort.",
                                "Achte auf den Test, der zeigen würde, dass das Muster bricht — der nächste Versuch, beobachtet.",
                                "Achte auf das Prinzip, auf das der Track hinarbeitet, über Lektionen hinweg angewandt."
                        });
            case DECISION:
            default:
                return new Calibration(
                        "Eine gute Entscheidung ist an eine protokollierte Beobachtung gebunden, nennt ihre Alternative und "
                                + "trägt den Test, der sie umstoßen würde. Eine Entscheidung ohne Test ist ein Raten.",
                        new String[]{
                                "Achte auf das eine protokollierte Detail, auf dem die Entscheidung ruht — Minute, Ereignis, Zone.",
                                "Achte darauf, dass die Alternative benannt ist, nicht nur die gewählte Entscheidung.",
                                "Achte zuerst auf den Test: Diese Achse entscheidet, ob die Entscheidung ein Urteil oder ein Raten ist.",
                                "Achte auf das Prinzip, dem die Entscheidung folgt — das Modell des Teams, hier angewandt."
                        });
        }
    }

    /** The "what to look for" line for one axis of one exercise type. */
    static String axisEmphasis(ExerciseType type, String axis) {
        return axisEmphasis(type, axis, false);
    }

    static String axisEmphasis(ExerciseType type, String axis, boolean german) {
        Calibration calibration = calibrationFor(type, german);
        for (int i = 0; i < AXES.length; i++) {
            if (AXES[i].equals(axis)) return calibration.axisEmphasis[i];
        }
        return "";
    }

    /**
     * The scorer's four notes, each enriched with the exercise type's reading: the note,
     * then what the score means on that axis ({@link #describe}), then what to look for
     * next time ({@link #axisEmphasis}). The scores are untouched; only the reading is
     * added. Order: observation, interpretation, falsification, principle.
     */
    static String[] calibratedNotes(FeedbackRubric.RubricResult result, ExerciseType type) {
        return calibratedNotes(result, type, false);
    }

    static String[] calibratedNotes(FeedbackRubric.RubricResult result, ExerciseType type,
                                    boolean german) {
        String[] notes = new String[]{"", "", "", ""};
        if (result == null) return notes;
        Calibration calibration = calibrationFor(type, german);
        int[] scores = {result.observation, result.interpretation, result.falsification, result.principle};
        String[] base = {result.observationNote, result.interpretationNote,
                result.falsificationNote, result.principleNote};
        for (int i = 0; i < AXES.length; i++) {
            notes[i] = base[i] + " " + describe(AXES[i], scores[i], german)
                    + (german ? " Nächstes Mal: " : " Next time: ")
                    + calibration.axisEmphasis[i];
        }
        return notes;
    }
}
