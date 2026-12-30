package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Lane 6 (2026-12-22): graded artefact assignment for every track.
 *
 * <p>Before this, only the four licence-stage tracks (t9–t12) had an
 * assessment ({@link CapstoneProtocol}), and it checked completeness, not
 * quality: no rubric, no grade, no feedback loop. This gives every track a
 * graded artefact assignment: a concrete artefact to produce in an existing
 * in-app surface, a four-criterion rubric the learner scores against
 * descriptors (self-check), a computed grade band, and a Coach K
 * mentor-style feedback flow ({@link CoachKFeedbackPrompt}).
 *
 * <p>Honest limits, stated wherever this appears ({@link #LABEL}): the grade
 * is self-graded against the rubric, Coach K is an AI tutor, there is no
 * human mentor, no human assessor and no credential. A grade is refused —
 * never faked — until a real artefact and all four rubric scores exist.
 *
 * <p>Storage is additive key {@code graded.v1.<trackId>}; resubmission keeps
 * a submission count and the previous Coach K reply until a new one arrives.
 */
final class GradedAssignment {
    private GradedAssignment() {}

    static final String KEY_PREFIX = "graded.v1.";
    /** Same floor as the capstone: shorter is a note, not an artefact. */
    static final int MIN_ARTEFACT_CHARS = 280;
    static final int MAX_ARTEFACT_CHARS = 12_000;
    static final int CRITERIA = 4;
    static final int MAX_SCORE = 3;
    static final int MAX_COACHK_REPLY_CHARS = 8_000;

    static final String LABEL_EN =
            "Self-graded against the rubric, with Coach K (AI tutor) feedback. "
            + "No human mentor, no human assessor, no credential — preparation only.";
    static final String LABEL_DE =
            "Selbst bewertet anhand der Rubrik, mit Feedback von Coach K (KI-Tutor). "
            + "Kein menschlicher Mentor, kein menschlicher Prüfer, kein Zertifikat — nur Vorbereitung.";

    enum ArtefactKind {
        SESSION_PLAN, MATCH_OBSERVATION, BOARD_SCENARIO,
        CLIP_PLAYLIST, DATA_REPORT, REFLECTIVE_LOG
    }

    static final class Assignment {
        final String trackId;
        final String trackName;
        final ArtefactKind kind;
        /** Track capstone text verbatim from the curriculum, or "". */
        final String capstone;

        Assignment(String trackId, String trackName, ArtefactKind kind, String capstone) {
            this.trackId = trackId;
            this.trackName = trackName;
            this.kind = kind;
            this.capstone = capstone == null ? "" : capstone.trim();
        }

        String title(boolean german) {
            return kindTitle(kind, german) + " — " + trackName;
        }

        String brief(boolean german) {
            StringBuilder sb = new StringBuilder(kindBrief(kind, german));
            if (!capstone.isEmpty()) {
                sb.append(german ? "\n\nTrack-Capstone (Wortlaut): " : "\n\nTrack capstone (verbatim): ")
                        .append(capstone);
            }
            sb.append(german
                    ? "\n\nSchreibe das Artefakt hier (mind. " + MIN_ARTEFACT_CHARS
                            + " Zeichen): was du getan/beobachtet hast, die Belege, deine Entscheidung und den nächsten Schritt."
                    : "\n\nWrite the artefact here (at least " + MIN_ARTEFACT_CHARS
                            + " characters): what you did/observed, the evidence, your decision and the next step.");
            return sb.toString();
        }
    }

    /**
     * Deterministic assignment per track: the artefact kind rotates by track
     * number so neighbouring tracks demand different evidence shapes, and the
     * track's own capstone text (when the curriculum carries one) is quoted
     * verbatim rather than paraphrased into a claim.
     */
    static Assignment forTrack(String trackId, String trackName, int trackNum,
                               String capstone) {
        ArtefactKind[] kinds = ArtefactKind.values();
        int index = Math.floorMod(trackNum > 0 ? trackNum : hash(trackId), kinds.length);
        return new Assignment(trackId == null ? "" : trackId,
                trackName == null || trackName.trim().isEmpty() ? "Track" : trackName.trim(),
                kinds[index], capstone);
    }

    private static int hash(String s) {
        int h = 0;
        if (s != null) for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i);
        return h;
    }

    static String kindTitle(ArtefactKind kind, boolean german) {
        switch (kind) {
            case SESSION_PLAN: return german ? "Einheitenplan als Artefakt" : "Session-plan artefact";
            case MATCH_OBSERVATION: return german ? "Spielbeobachtung als Artefakt" : "Match-observation artefact";
            case BOARD_SCENARIO: return german ? "Tafelszenario als Artefakt" : "Board-scenario artefact";
            case CLIP_PLAYLIST: return german ? "Clip-Liste als Artefakt" : "Clip-playlist artefact";
            case DATA_REPORT: return german ? "Datenbericht als Artefakt" : "Data-report artefact";
            default: return german ? "Reflexionsprotokoll als Artefakt" : "Reflective-log artefact";
        }
    }

    static String kindBrief(ArtefactKind kind, boolean german) {
        switch (kind) {
            case SESSION_PLAN:
                return german
                        ? "Plane eine echte Einheit im Session Builder: ein Ziel, Hauptteil als Spielform, Coaching-Punkte und wie du erkennst, ob es funktioniert hat. Exportiere oder beschreibe den Plan und begründe jede Entscheidung aus dem Track."
                        : "Plan one real session in the Session Builder: one objective, a game-form main part, coaching points, and how you will know it worked. Export or describe the plan and justify every decision from this track.";
            case MATCH_OBSERVATION:
                return german
                        ? "Beobachte ein Spiel (Match Study oder eigenes): protokolliere mindestens zehn Ereignisse mit Minute, benenne das Muster und die eine Trainingsaktion, die daraus folgt."
                        : "Observe one match (Match Study or your own): log at least ten events with minutes, name the pattern, and state the one training action that follows from it.";
            case BOARD_SCENARIO:
                return german
                        ? "Baue auf der Taktiktafel ein Szenario mit mindestens drei Phasen (Ausgangslage, Auslöser, Lösung), teile es als GIF/MP4 oder JSON und erkläre schriftlich, was jede Phase beweisen soll."
                        : "Build a board scenario with at least three phases (starting picture, trigger, solution), share it as GIF/MP4 or JSON, and explain in writing what each phase is meant to prove.";
            case CLIP_PLAYLIST:
                return german
                        ? "Baue eine Clip-Liste mit mindestens fünf markierten Momenten, jeder mit Zweckzeile, zeichne auf mindestens einem Frame (Telestration) und begründe die Reihenfolge als Lehrsequenz."
                        : "Build a clip playlist of at least five tagged moments, each with a purpose line, draw telestration on at least one frame, and justify the order as a teaching sequence.";
            case DATA_REPORT:
                return german
                        ? "Erstelle einen einseitigen Datenbericht: eine Frage, die Zahlen mit Quelle und Stichprobe, was sie nicht zeigen, und die Entscheidung, die du daraus ableitest."
                        : "Produce a one-page data report: one question, the numbers with source and sample size, what they do not show, and the decision you take from them.";
            default:
                return german
                        ? "Führe ein Reflexionsprotokoll über eine echte Einheit oder ein Spiel: Plan, was passierte, was du im Moment entschieden hast, und die eine Änderung für das nächste Mal."
                        : "Keep a reflective log of one real session or match: the plan, what happened, what you decided in the moment, and the one change for next time.";
        }
    }

    /**
     * Section checklist per artefact kind (Lane B): the four sections a
     * complete artefact contains, in writing order, EN/DE. A blank page is
     * a dead end; this is the guided scaffold inside the artefact, and the
     * unguided writer can ignore the order but not the sections.
     */
    static List<String> sectionChecklist(ArtefactKind kind, boolean german) {
        List<String> out = new ArrayList<>();
        if (kind == null) kind = ArtefactKind.REFLECTIVE_LOG;
        switch (kind) {
            case SESSION_PLAN:
                out.add(german ? "Ziel und Altersgruppe, ein Satz"
                        : "Aim and age group, one sentence");
                out.add(german ? "Ablauf mit Zeiten und Spielerzahlen"
                        : "Running order with timings and player numbers");
                out.add(german ? "Coaching-Punkte und Anpassung, wenn es kippt"
                        : "Coaching points and the adjustment if it breaks");
                out.add(german ? "Beleg: was gezählt oder beobachtet wird"
                        : "Evidence: what will be counted or observed");
                break;
            case MATCH_OBSERVATION:
                out.add(german ? "Frage und Stichprobe (Spiel, Minuten)"
                        : "Question and sample (match, minutes)");
                out.add(german ? "Beobachtung: Minuten, Zählung, Zonen"
                        : "Observation: minutes, counts, zones");
                out.add(german ? "Deutung mit Mechanismus und Trade-off"
                        : "Reading with mechanism and trade-off");
                out.add(german ? "Falsifikation und nächster Schritt"
                        : "Falsifier and next step");
                break;
            case BOARD_SCENARIO:
                out.add(german ? "Ausgangslage und Spielprinzip"
                        : "Starting picture and the principle");
                out.add(german ? "Zugfolge: wer bewegt sich wohin, wann"
                        : "Sequence: who moves where, and when");
                out.add(german ? "Gegnerreaktion und Antwort darauf"
                        : "Opponent reaction and the answer to it");
                out.add(german ? "Trainingsfolge: eine Übung daraus"
                        : "Training consequence: one practice from it");
                break;
            case CLIP_PLAYLIST:
                out.add(german ? "Auswahlregel, bevor Clips gewählt werden"
                        : "Selection rule, stated before clips are picked");
                out.add(german ? "Jeder Clip: Minute, Beobachtung, Frage"
                        : "Each clip: minute, observation, question");
                out.add(german ? "Gegenbeispiel, das die Lesart prüft"
                        : "Counter-example that tests the reading");
                out.add(german ? "Nächster Schritt für Training oder Spiel"
                        : "Next step for training or the match");
                break;
            case DATA_REPORT:
                out.add(german ? "Frage, Datenquelle, Stichprobe, Lücken"
                        : "Question, data source, sample, gaps");
                out.add(german ? "Zahlen mit Nenner und Unsicherheit"
                        : "Numbers with denominators and uncertainty");
                out.add(german ? "Deutung und was sie widerlegen würde"
                        : "Reading and what would refute it");
                out.add(german ? "Entscheidung und Prüftermin"
                        : "Decision and the date it is re-checked");
                break;
            default:
                out.add(german ? "Plan vor der Einheit oder dem Spiel"
                        : "The plan before the session or match");
                out.add(german ? "Was wirklich geschah, mit Minuten"
                        : "What actually happened, with minutes");
                out.add(german ? "Entscheidung im Moment und ihr Preis"
                        : "The in-the-moment decision and its cost");
                out.add(german ? "Eine Änderung fürs nächste Mal"
                        : "One change for next time");
                break;
        }
        return out;
    }

    /** Rubric criterion names, EN/DE. Index-aligned with submission scores. */
    static String criterionName(int index, boolean german) {
        switch (index) {
            case 0: return german ? "Belege" : "Evidence";
            case 1: return german ? "Begründung" : "Reasoning";
            case 2: return german ? "Coaching-Aktion" : "Coaching action";
            default: return german ? "Reflexion & nächster Schritt" : "Reflection & next step";
        }
    }

    /** Descriptor for one criterion at one score (0..3), EN/DE. */
    static String descriptor(int index, int score, boolean german) {
        String[][] en = {
                {"No concrete evidence named", "Evidence mentioned, not shown",
                 "Concrete evidence (minutes, counts, artefacts) for the main claims",
                 "Evidence for every claim, limits of the evidence named"},
                {"Decisions asserted without reasons", "Reasons given, not linked to the track",
                 "Decisions justified from track principles and the evidence",
                 "Alternatives weighed; why this option, for these players, now"},
                {"No coaching action follows", "Generic action (\"train more\")",
                 "One specific, schedulable coaching action with a success check",
                 "Action sequenced over sessions with adaptation if it fails"},
                {"No reflection", "What happened, retold",
                 "Honest gap named and one change for next time",
                 "Change tested or scheduled, with how its effect will be judged"}};
        String[][] de = {
                {"Keine konkreten Belege genannt", "Belege erwähnt, nicht gezeigt",
                 "Konkrete Belege (Minuten, Zahlen, Artefakte) für die Hauptaussagen",
                 "Belege für jede Aussage, Grenzen der Belege benannt"},
                {"Entscheidungen ohne Begründung", "Gründe genannt, nicht mit dem Track verknüpft",
                 "Entscheidungen aus Track-Prinzipien und Belegen begründet",
                 "Alternativen abgewogen; warum diese Option, für diese Spieler, jetzt"},
                {"Keine Coaching-Aktion folgt", "Allgemeine Aktion (\"mehr trainieren\")",
                 "Eine konkrete, planbare Coaching-Aktion mit Erfolgskontrolle",
                 "Aktion über Einheiten sequenziert, mit Anpassung bei Misserfolg"},
                {"Keine Reflexion", "Nacherzählt, was passierte",
                 "Ehrliche Lücke benannt und eine Änderung für das nächste Mal",
                 "Änderung getestet oder geplant, mit Beurteilung ihrer Wirkung"}};
        int i = Math.max(0, Math.min(CRITERIA - 1, index));
        int s = Math.max(0, Math.min(MAX_SCORE, score));
        return (german ? de : en)[i][s];
    }

    static final class Submission {
        String artefact = "";
        /** -1 = not yet scored; 0..3 per criterion. */
        final int[] scores = {-1, -1, -1, -1};
        String coachKReply = "";
        long submittedAtMs;
        int submissions;
        /** Percent of each graded submission, oldest first (Phase 4 elite
         * feedback loop). Additive storage; old records read as empty. */
        final List<Integer> history = new ArrayList<>();
        /** Hash of artefact+scores at last counted submission (0 = none). */
        int submittedHash;

        boolean artefactReady() {
            return artefact != null && artefact.trim().length() >= MIN_ARTEFACT_CHARS;
        }

        boolean rubricComplete() {
            for (int s : scores) if (s < 0 || s > MAX_SCORE) return false;
            return true;
        }

        /** Percent 0..100, or -1 when no honest grade exists yet. */
        int percent() {
            if (!artefactReady() || !rubricComplete()) return -1;
            int sum = 0;
            for (int s : scores) sum += s;
            return Math.round(100f * sum / (CRITERIA * MAX_SCORE));
        }

        String band(boolean german) {
            int p = percent();
            if (p < 0) return german ? "Noch nicht bewertet" : "Not graded yet";
            if (p >= 85) return german ? "Vorbildlich" : "Exemplary";
            if (p >= 65) return german ? "Sicher" : "Secure";
            if (p >= 45) return german ? "In Entwicklung" : "Developing";
            return german ? "Noch nicht erreicht" : "Not yet";
        }

        /** Why no grade exists, in learner words; empty when graded. */
        List<String> missing(boolean german) {
            List<String> out = new ArrayList<>();
            if (!artefactReady()) {
                int have = artefact == null ? 0 : artefact.trim().length();
                out.add(german
                        ? "Artefakt zu kurz: " + have + "/" + MIN_ARTEFACT_CHARS + " Zeichen."
                        : "Artefact too short: " + have + "/" + MIN_ARTEFACT_CHARS + " characters.");
            }
            for (int i = 0; i < CRITERIA; i++) {
                if (scores[i] < 0 || scores[i] > MAX_SCORE) {
                    out.add(german
                            ? "Rubrik offen: " + criterionName(i, true) + "."
                            : "Rubric open: " + criterionName(i, false) + ".");
                }
            }
            return out;
        }

        /** Weakest scored criterion index, or -1 when rubric incomplete. */
        int weakestCriterion() {
            if (!rubricComplete()) return -1;
            int worst = 0;
            for (int i = 1; i < CRITERIA; i++) {
                if (scores[i] < scores[worst]) worst = i;
            }
            return worst;
        }

        /** Percent change vs the previous graded submission, or MIN_VALUE. */
        int deltaVsPrevious() {
            int p = percent();
            if (p < 0 || history.size() < 2) return Integer.MIN_VALUE;
            return p - history.get(history.size() - 2);
        }

        /**
         * The feedback loop's next action: revise the weakest criterion
         * first, with its next descriptor as the target. Refuses to name
         * a next action before a grade exists (missing() says why).
         */
        String nextAction(boolean german) {
            int p = percent();
            if (p < 0) return String.join(" ", missing(german));
            int w = weakestCriterion();
            if (scores[w] >= MAX_SCORE) {
                return german
                        ? "Alle Kriterien auf höchster Stufe (Selbstbewertung). "
                                + "Nächster Schritt: neues Artefakt unter "
                                + "schwierigeren Bedingungen, oder Coach K um "
                                + "Widerlegung bitten — kein Kompetenzanspruch."
                        : "Every criterion at the top descriptor (self-graded). "
                                + "Next step: a new artefact under harder "
                                + "conditions, or ask Coach K to refute it — "
                                + "not a competence claim.";
            }
            String delta = "";
            int d = deltaVsPrevious();
            if (d != Integer.MIN_VALUE) {
                delta = german
                        ? " Veränderung zur letzten Abgabe: " + (d >= 0 ? "+" : "")
                                + d + " Punkte (" + history.size() + " Abgaben)."
                        : " Change vs previous submission: " + (d >= 0 ? "+" : "")
                                + d + " points (" + history.size() + " submissions).";
            }
            return (german
                    ? "Nächster Schritt: " + criterionName(w, true) + " von "
                            + scores[w] + "/3 auf \"" + descriptor(w, scores[w] + 1, true)
                            + "\" bringen, dann erneut abgeben."
                    : "Next step: lift " + criterionName(w, false) + " from "
                            + scores[w] + "/3 to \"" + descriptor(w, scores[w] + 1, false)
                            + "\", then resubmit.") + delta;
        }

        /**
         * Mastery may only be claimed as a self-graded trend: at least
         * two graded submissions and the latest at Secure or above.
         * One artefact, however good, is not mastery.
         */
        boolean masteryTrend() {
            return history.size() >= 2 && percent() >= 65;
        }

        /**
         * Deterministic local feedback, no AI needed: the weakest scored
         * criterion and the exact descriptor one level above it, so the
         * learner sees what "better" looks like before asking Coach K.
         * Empty until the rubric is complete.
         */
        String nextStep(boolean german) {
            if (!rubricComplete()) return "";
            int weakest = 0;
            for (int i = 1; i < CRITERIA; i++) {
                if (scores[i] < scores[weakest]) weakest = i;
            }
            if (scores[weakest] >= MAX_SCORE) {
                return german
                        ? "Nächster Schritt: alle Kriterien auf Stufe 3 — lege das Artefakt Coach K vor und bitte um Widerspruch."
                        : "Next step: every criterion at level 3 — put the artefact to Coach K and ask to be challenged.";
            }
            return (german ? "Nächster Schritt: " : "Next step: ")
                    + criterionName(weakest, german) + " "
                    + scores[weakest] + "/3 → " + (scores[weakest] + 1) + "/3 — "
                    + descriptor(weakest, scores[weakest] + 1, german) + ".";
        }

        /** Second-weakest scored criterion index, or -1 when incomplete. */
        int secondWeakestCriterion() {
            if (!rubricComplete()) return -1;
            int worst = weakestCriterion();
            int second = -1;
            for (int i = 0; i < CRITERIA; i++) {
                if (i == worst) continue;
                if (second < 0 || scores[i] < scores[second]) second = i;
            }
            return second;
        }

        /**
         * Ordered revision plan (Lane B): the graded loop as steps, not one
         * line. Ungraded artefacts get their missing pieces first (no fake
         * plan); graded ones revise weakest, then second-weakest, against
         * the next descriptor, fix shape signals, and resubmit with the
         * same counting so the trend stays comparable. EN/DE parity.
         */
        List<String> revisionPlan(boolean german) {
            List<String> out = new ArrayList<>();
            if (percent() < 0) {
                out.addAll(missing(german));
                out.add(german
                        ? "Dann erneut abgeben \u2014 erst dann gibt es eine Bewertung."
                        : "Then resubmit \u2014 only then is there a grade.");
                return out;
            }
            int w = weakestCriterion();
            if (scores[w] >= MAX_SCORE) {
                out.add(german
                        ? "Alle Kriterien Stufe 3 (Selbstbewertung): neues Artefakt "
                                + "unter schwierigeren Bedingungen schreiben."
                        : "Every criterion at level 3 (self-graded): write a new "
                                + "artefact under harder conditions.");
                out.add(german
                        ? "Coach K um Widerlegung bitten, bevor du es glaubst."
                        : "Ask Coach K to refute it before you believe it.");
                return out;
            }
            out.add((german ? "1. " : "1. ") + criterionName(w, german) + " "
                    + scores[w] + "/3 \u2192 " + (scores[w] + 1) + "/3: "
                    + descriptor(w, scores[w] + 1, german) + ".");
            int second = secondWeakestCriterion();
            if (second >= 0 && scores[second] < MAX_SCORE) {
                out.add("2. " + criterionName(second, german) + " "
                        + scores[second] + "/3 \u2192 " + (scores[second] + 1)
                        + "/3: " + descriptor(second, scores[second] + 1, german)
                        + ".");
            }
            for (String signal : artefactSignals(german)) out.add(signal);
            out.add(german
                    ? "Erneut abgeben, gleiche Zählweise \u2014 sonst ist der "
                            + "Verlauf nicht vergleichbar."
                    : "Resubmit with the same counting \u2014 otherwise the "
                            + "trend is not comparable.");
            return out;
        }

        /**
         * Honest trend line (Lane B): one submission is not a trend, and a
         * rising self-grade is practice evidence, never mastery or a
         * credential. Empty history says so instead of inventing a line.
         */
        String trendLine(boolean german) {
            if (history.isEmpty()) {
                return german
                        ? "Noch keine bewertete Abgabe \u2014 kein Verlauf."
                        : "No graded submission yet \u2014 no trend.";
            }
            if (history.size() < 2) {
                return german
                        ? "Eine Abgabe (" + history.get(0) + "%) ist kein Verlauf. "
                                + "Nächster Schritt: überarbeiten und erneut abgeben."
                        : "One submission (" + history.get(0) + "%) is not a trend. "
                                + "Next step: revise and resubmit.";
            }
            int first = history.get(0);
            int latest = history.get(history.size() - 1);
            int best = first;
            for (int v : history) if (v > best) best = v;
            int delta = latest - first;
            String core = german
                    ? history.size() + " Abgaben: " + first + "% \u2192 " + latest
                            + "% (" + (delta >= 0 ? "+" : "") + delta
                            + "), bestes " + best + "%."
                    : history.size() + " submissions: " + first + "% \u2192 "
                            + latest + "% (" + (delta >= 0 ? "+" : "") + delta
                            + "), best " + best + "%.";
            return core + (masteryTrend()
                    ? (german
                            ? " Selbstbewerteter Verlauf auf Sicher oder darüber "
                                    + "\u2014 Übungsevidenz, keine Meisterschaft."
                            : " Self-graded trend at Secure or above "
                                    + "\u2014 practice evidence, not mastery.")
                    : (german
                            ? " Nächster Schritt: schwächstes Kriterium anheben."
                            : " Next step: lift the weakest criterion."));
        }

        /**
         * Artefact-shape signals the rubric cannot see: a 280-character
         * artefact with no number, minute or next-step language is thin
         * evidence however it is self-scored. Heuristic and labelled as
         * such; never changes the grade.
         */
        List<String> artefactSignals(boolean german) {
            List<String> out = new ArrayList<>();
            String text = artefact == null ? "" : artefact.trim();
            if (text.isEmpty()) return out;
            boolean hasNumber = false;
            for (int i = 0; i < text.length(); i++) {
                if (Character.isDigit(text.charAt(i))) { hasNumber = true; break; }
            }
            if (!hasNumber) {
                out.add(german
                        ? "Signal: keine Zahl oder Minute im Artefakt — Belege werden greifbarer mit konkreten Werten."
                        : "Signal: no number or minute in the artefact — evidence gets concrete with real values.");
            }
            String lower = text.toLowerCase(java.util.Locale.ROOT);
            boolean hasNext = lower.contains("next") || lower.contains("nächst")
                    || lower.contains("change") || lower.contains("änderung")
                    || lower.contains("will ") || lower.contains("werde");
            if (!hasNext) {
                out.add(german
                        ? "Signal: kein nächster Schritt erkennbar — was änderst du beim nächsten Mal?"
                        : "Signal: no next step visible — what will you change next time?");
            }
            int words = text.split("\\s+").length;
            if (words < 60) {
                out.add(german
                        ? "Signal: sehr kurzes Artefakt (" + words + " Wörter) — mehr Beobachtung, weniger Behauptung."
                        : "Signal: very short artefact (" + words + " words) — more observation, less assertion.");
            }
            return out;
        }

        /**
         * Counts a submission only when artefact or scores actually changed
         * since the last counted one: re-tapping Save must not inflate the
         * submission count. Returns true when this call counted.
         */
        boolean markSubmitted(long nowMs) {
            if (percent() < 0) return false;
            int hash = (artefact == null ? "" : artefact.trim()).hashCode();
            for (int s : scores) hash = hash * 31 + s;
            if (hash == submittedHash && submissions > 0) return false;
            submittedHash = hash;
            submittedAtMs = Math.max(0L, nowMs);
            submissions++;
            history.add(percent());
            while (history.size() > 50) history.remove(0);
            return true;
        }

        String gradeLine(boolean german) {
            int p = percent();
            if (p < 0) return String.join(" ", missing(german));
            return (german ? "Selbstbewertung: " : "Self-graded: ")
                    + p + "% · " + band(german) + ". "
                    + (german ? LABEL_DE : LABEL_EN);
        }
    }

    private static String cap(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    static String storeKey(String trackId) {
        return KEY_PREFIX + (trackId == null ? "" : trackId);
    }

    static Submission load(KeyValueStore store, String trackId) {
        Submission sub = new Submission();
        if (store == null) return sub;
        try {
            JSONObject root = new JSONObject(store.get(storeKey(trackId), "{}"));
            sub.artefact = root.optString("artefact", "");
            JSONArray scores = root.optJSONArray("scores");
            if (scores != null) {
                for (int i = 0; i < CRITERIA && i < scores.length(); i++) {
                    int s = scores.optInt(i, -1);
                    sub.scores[i] = s >= 0 && s <= MAX_SCORE ? s : -1;
                }
            }
            sub.coachKReply = cap(root.optString("coachK", ""), MAX_COACHK_REPLY_CHARS);
            sub.artefact = cap(sub.artefact, MAX_ARTEFACT_CHARS);
            sub.submittedAtMs = Math.max(0L, root.optLong("at", 0));
            sub.submissions = Math.max(0, root.optInt("n", 0));
            sub.submittedHash = root.optInt("hash", 0);
            JSONArray hist = root.optJSONArray("history");
            if (hist != null) {
                for (int i = 0; i < hist.length() && i < 50; i++) {
                    int v = hist.optInt(i, -1);
                    if (v >= 0 && v <= 100) sub.history.add(v);
                }
            }
        } catch (Exception corrupt) {
            // Unreadable record reads as empty; the next save replaces it.
            return new Submission();
        }
        return sub;
    }

    static boolean save(KeyValueStore store, String trackId, Submission sub) {
        if (store == null || sub == null) return false;
        try {
            JSONArray scores = new JSONArray();
            for (int s : sub.scores) scores.put(s);
            JSONArray hist = new JSONArray();
            for (int v : sub.history) hist.put(v);
            JSONObject root = new JSONObject()
                    .put("history", hist)
                    .put("artefact", cap(sub.artefact, MAX_ARTEFACT_CHARS))
                    .put("scores", scores)
                    .put("coachK", cap(sub.coachKReply, MAX_COACHK_REPLY_CHARS))
                    .put("at", Math.max(0L, sub.submittedAtMs))
                    .put("n", Math.max(0, sub.submissions))
                    .put("hash", sub.submittedHash);
            store.put(storeKey(trackId), root.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
