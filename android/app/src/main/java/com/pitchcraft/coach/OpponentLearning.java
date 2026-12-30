package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The learning layer around opponent identities (Lane S3, 12 Dec 2026): the three stages,
 * the evidence-tied difficulty ladder, and the feedback debrief.
 *
 * <p>Three stages everywhere (owner directive):
 * <ol>
 *   <li><b>GUIDED</b> — pre-match opposition brief, assistant-coach prompts,
 *       predicted-impact hints, a worked example.</li>
 *   <li><b>TRY ON MY OWN</b> — no brief hints; he reads them himself.</li>
 *   <li><b>FEEDBACK</b> — consequence + debrief: did he identify the identity and their
 *       adaptations, rubric, Coach K challenge, portfolio entry, evidence recorded.</li>
 * </ol>
 * Fade rule (shared spec, implemented locally): fewer than 3 scored decisions of this type
 * = GUIDED; 3-9 = fading (hints on demand); 10+ with rubric average at/above
 * {@link #OWN_RUBRIC_THRESHOLD} = OWN. A new identity is a new decision type: guidance
 * returns for its first {@link #GUIDED_MEETINGS_NEW_IDENTITY} meetings regardless of
 * overall experience.
 *
 * <p>Difficulty ladder: stronger/more adaptive opponents unlock as competency evidence
 * grows — meetings with distinct identities, scored decisions, rubric average — never by
 * points grinding. All four archetypes are always available to learn against; what
 * unlocks is how fast and how completely they adapt (tier 1..5, declared pre-match).
 *
 * <p>Evidence is stored as plain lines under {@link #EVIDENCE_KEY} in the existing store —
 * no JSON, so no org.json null traps. Portfolio/competency wording names the existing
 * SkillEvidenceStore axes (cue_reading, causal_reasoning, decision_quality) so the
 * debrief evidence can be read alongside the competency profile; this class does not
 * rewrite that store.
 *
 * <p>Pure Java, no Android imports.
 */
public final class OpponentLearning {
    private OpponentLearning() { }

    public static final String EVIDENCE_KEY = "matchsim.opponent.evidence.v1";
    /** Rubric average (0..1) needed, with 10+ scored decisions, to reach OWN. */
    public static final double OWN_RUBRIC_THRESHOLD = 0.60;
    /** First meetings with a new identity are GUIDED, whatever the overall record. */
    public static final int GUIDED_MEETINGS_NEW_IDENTITY = 2;

    public enum Stage { GUIDED, FADING, OWN }

    /** Evidence for one identity. Mutable counters; serialised as one plain line. */
    public static final class Evidence {
        public final String identityKey;
        public int meetings;
        public int scoredDecisions;
        /** Sum of rubric overall scores x1000 (integer storage, no float drift). */
        public int rubricMilliSum;
        public int adaptationsSeen;
        public int adaptationsAnswered;

        public Evidence(String identityKey) {
            this.identityKey = identityKey == null ? "" : identityKey;
        }

        public double rubricAverage() {
            return meetings <= 0 ? 0.0 : (rubricMilliSum / 1000.0) / meetings;
        }

        String serialize() {
            return identityKey + ";" + meetings + ";" + scoredDecisions + ";"
                    + rubricMilliSum + ";" + adaptationsSeen + ";" + adaptationsAnswered;
        }

        static Evidence parse(String line) {
            if (line == null) return null;
            String[] f = line.trim().split(";", -1);
            if (f.length != 6 || f[0].isEmpty()) return null;
            try {
                Evidence e = new Evidence(f[0]);
                e.meetings = Math.max(0, Integer.parseInt(f[1]));
                e.scoredDecisions = Math.max(0, Integer.parseInt(f[2]));
                e.rubricMilliSum = Math.max(0, Integer.parseInt(f[3]));
                e.adaptationsSeen = Math.max(0, Integer.parseInt(f[4]));
                e.adaptationsAnswered = Math.max(0, Integer.parseInt(f[5]));
                return e;
            } catch (NumberFormatException ex) {
                return null;
            }
        }
    }

    /** Parse the stored evidence block (one line per identity). Tolerant of junk lines. */
    public static Map<String, Evidence> parseEvidence(String stored) {
        Map<String, Evidence> out = new LinkedHashMap<>();
        if (stored == null || stored.isEmpty()) return out;
        for (String line : stored.split("\n")) {
            Evidence e = Evidence.parse(line);
            if (e != null) out.put(e.identityKey, e);
        }
        return out;
    }

    public static String serializeEvidence(Map<String, Evidence> evidence) {
        StringBuilder sb = new StringBuilder();
        if (evidence != null) {
            for (Evidence e : evidence.values()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(e.serialize());
            }
        }
        return sb.toString();
    }

    public static Evidence evidenceFor(Map<String, Evidence> all, String identityKey) {
        Evidence e = all == null ? null : all.get(identityKey);
        return e != null ? e : new Evidence(identityKey);
    }

    // ---- Stage / fade ----

    /**
     * Stage for the next meeting with this identity, from its evidence alone.
     * New identity (fewer than 2 meetings) returns to GUIDED briefly, per spec.
     */
    public static Stage stageFor(Evidence e) {
        if (e == null || e.meetings < GUIDED_MEETINGS_NEW_IDENTITY) return Stage.GUIDED;
        if (e.scoredDecisions < 3) return Stage.GUIDED;
        if (e.scoredDecisions >= 10 && e.rubricAverage() >= OWN_RUBRIC_THRESHOLD) return Stage.OWN;
        return Stage.FADING;
    }

    public static String stageLine(Stage stage, OpponentIdentity identity) {
        return stageLine(stage, identity, false);
    }

    /** German twin of {@link #stageLine(Stage, OpponentIdentity)} (german-engine3). */
    public static String stageLine(Stage stage, OpponentIdentity identity, boolean german) {
        if (german) {
            switch (stage) {
                case GUIDED:
                    return "Stufe 1 · Geführt — Gegner-Briefing, Hinweise deines Co-Trainers und "
                            + "Hinweise zur erwarteten Wirkung sind an. Neues Problem, volle Unterstützung.";
                case FADING:
                    return "Stufe 2 · Hinweise auf Abruf — du hast die " + identity.name(true)
                            + " schon gelesen. Hinweise gibt es nur auf Abruf; lies sie erst selbst.";
                default:
                    return "Stufe 2 · Auf dich gestellt — keine Briefing-Hinweise. Du liest die "
                            + identity.name(true) + " selbst; die Nachbesprechung prüft deine Lesart trotzdem.";
            }
        }
        switch (stage) {
            case GUIDED:
                return "Stage 1 · Guided — opposition brief, assistant-coach prompts and "
                        + "predicted-impact hints are on. New problem, full scaffolding.";
            case FADING:
                return "Stage 2 · Fading — you have read the " + identity.name.toLowerCase(java.util.Locale.ROOT)
                        + " before. Hints are on demand only; try reading them yourself first.";
            default:
                return "Stage 2 · On your own — no brief hints. You read the "
                        + identity.name.toLowerCase(java.util.Locale.ROOT) + " yourself; the debrief still checks the reading.";
        }
    }

    // ---- Difficulty ladder (evidence, not grinding) ----

    /** Highest adaptivity tier unlocked by the whole evidence record. */
    public static int unlockedTier(Map<String, Evidence> all) {
        int identitiesMet = 0;
        int scored = 0;
        int meetings = 0;
        int rubricMilli = 0;
        if (all != null) {
            for (Evidence e : all.values()) {
                if (e.meetings > 0) identitiesMet++;
                scored += e.scoredDecisions;
                meetings += e.meetings;
                rubricMilli += e.rubricMilliSum;
            }
        }
        double avg = meetings <= 0 ? 0.0 : (rubricMilli / 1000.0) / meetings;
        if (identitiesMet >= 4 && scored >= 30 && avg >= 0.65) return 5;
        if (identitiesMet >= 3 && scored >= 20 && avg >= 0.60) return 4;
        if (identitiesMet >= 2 && scored >= 10 && avg >= 0.50) return 3;
        if (identitiesMet >= 1 && scored >= 3) return 2;
        return 1;
    }

    /**
     * Tier this meeting runs at: capped by what evidence has unlocked, and gentler on a
     * first meeting with a new identity (new decision type). Declared pre-match.
     */
    public static int recommendedTier(Map<String, Evidence> all, String identityKey) {
        int unlocked = unlockedTier(all);
        Evidence e = evidenceFor(all, identityKey);
        int byFamiliarity = e.meetings <= 0 ? 1 : e.meetings == 1 ? 2 : 5;
        return Math.max(1, Math.min(unlocked, byFamiliarity));
    }

    public static String ladderLine(Map<String, Evidence> all, String identityKey) {
        return ladderLine(all, identityKey, false);
    }

    /** German twin of {@link #ladderLine(Map, String)} (german-engine3). */
    public static String ladderLine(Map<String, Evidence> all, String identityKey, boolean german) {
        int unlocked = unlockedTier(all);
        int tier = recommendedTier(all, identityKey);
        if (german) {
            String nextDe = unlocked >= 5
                    ? "Höchste Stufe freigeschaltet: Sie lesen dich nach einem Blick und reagieren ab der 60. Minute auf eine späte Führung."
                    : "Die nächste Stufe schaltest du mit Belegen frei — mehr Gegner kennengelernt, mehr bewertete Entscheidungen, "
                            + "stärkere Nachbesprechungs-Bewertung — nicht durch Wiederholen desselben Spiels.";
            return "Anpassungsstufe " + tier + " für dieses Aufeinandertreffen (Stufe " + unlocked
                    + " durch deine Belege freigeschaltet). " + nextDe;
        }
        String next = unlocked >= 5
                ? "Top tier unlocked: they read you after one look and react to a late lead from 60'."
                : "Next tier unlocks with evidence — more identities met, more scored decisions, "
                        + "stronger debrief rubric — not by replaying the same match.";
        return "Adaptivity tier " + tier + " for this meeting (tier " + unlocked
                + " unlocked by your evidence). " + next;
    }

    // ---- Guided brief content ----

    /** Pre-match brief lines for the GUIDED stage (also the on-demand hints while fading). */
    public static List<String> briefLines(OpponentIdentity identity, OpponentProfile profile) {
        return briefLines(identity, profile, false);
    }

    /**
     * German twin of {@link #briefLines(OpponentIdentity, OpponentProfile)} (german-engine3).
     * The labels are German; the identity content German since german-engine4b.
     */
    public static List<String> briefLines(OpponentIdentity identity, OpponentProfile profile,
                                          boolean german) {
        List<String> out = new ArrayList<>();
        if (german) {
            out.add("Das Problem, das sie dir stellen: " + identity.problemToSolve(true));
            out.add("Grundordnung: " + identity.shapeWithoutBall(true) + ". Mit Ball: " + identity.shapeWithBall(true) + ".");
            out.add("Pressing: " + pressingLabel(identity.pressingHeight, true) + " — Auslöser: "
                    + join(identity.pressingTriggers(true)) + ".");
            out.add("Aufbauwege: " + join(identity.buildUpRoutes(true)) + ".");
            out.add("So erspielen sie sich Chancen: " + identity.chanceCreation(true));
            out.add("Standardsituationen: " + setPieceLabel(identity.setPieceThreat, true) + " — " + identity.setPieceNote(true));
            out.add("Spielstände — ausgeglichen: " + identity.whenLevel(true)
                    + " In Führung: " + identity.whenLeading(true)
                    + " Im Rückstand: " + identity.whenTrailing(true));
            out.add("Archetyp, kein Scouting-Bericht: Diese Identität ist ein Trainingsmodell "
                    + "einer Gegnerart. Sie sagt nichts über ein echtes Team voraus."
                    + (OpponentIdentity.isSampleReadAsArchetype(profile)
                            ? " Die Stichprobendaten dieses Profils wurden als dieser Archetyp gelesen; "
                                    + "seine Quellenangabe oben ist die Autorität für die Zahlen." : ""));
            return out;
        }
        out.add("The problem they set: " + identity.problemToSolve);
        out.add("Shape: " + identity.shapeWithoutBall + ". With the ball: " + identity.shapeWithBall + ".");
        out.add("Pressing: " + pressingLabel(identity.pressingHeight) + " — triggers: "
                + join(identity.pressingTriggers) + ".");
        out.add("Build-up routes: " + join(identity.buildUpRoutes) + ".");
        out.add("How they create chances: " + identity.chanceCreation);
        out.add("Set pieces: " + setPieceLabel(identity.setPieceThreat) + " — " + identity.setPieceNote);
        out.add("Game states — level: " + identity.whenLevel
                + " Leading: " + identity.whenLeading
                + " Trailing: " + identity.whenTrailing);
        out.add("Archetype, not a scouting report: this identity is a training model of a "
                + "kind of opponent. It predicts nothing about any real team."
                + (OpponentIdentity.isSampleReadAsArchetype(profile)
                        ? " This profile's sampled data was read as this archetype; its source "
                                + "note above is the authority on the numbers." : ""));
        return out;
    }

    /**
     * Predicted-impact hint from the coach's own model: does the written model answer this
     * identity, and what happens if it does not? GUIDED / on-demand only.
     */
    public static String predictedImpactForModel(OpponentIdentity identity, GameLabEngine.Model model) {
        return predictedImpactForModel(identity, model, false);
    }

    /** German twin of {@link #predictedImpactForModel(OpponentIdentity, GameLabEngine.Model)}. */
    public static String predictedImpactForModel(OpponentIdentity identity, GameLabEngine.Model model,
                                                 boolean german) {
        if (identity == null || model == null) return "";
        boolean answersWeakness = model.anyHas(identity.weaknessAction)
                || ("restDefence".equals(identity.weaknessAction) && model.coverProvided());
        String actionText = GameLabEngine.actionText(
                Math.max(0, GameLabEngine.indexOf(GameLabEngine.ACTIONS, identity.weaknessAction)),
                german);
        if (answersWeakness) {
            return german
                    ? "Erwartete Wirkung: Dein Modell nennt die Antwort auf diese Identität schon ("
                            + actionText + "). Rechne damit, dass sie sich anpassen, sobald sie es gesehen "
                            + "haben — plane die zweite Antwort jetzt, nicht zur Halbzeit."
                    : "Predicted impact: your model already names the answer to this identity ("
                            + actionText + "). Expect them to adapt once they have seen it — plan the "
                            + "second answer now, not at half-time.";
        }
        return german
                ? "Erwartete Wirkung: Nichts in deinem Modell sagt bisher, wie du antwortest: " + actionText
                        + " — genau das, wofür diese Identität anfällig ist. Rechne damit, dass ihre "
                        + "Stärke, nicht ihre Schwäche, die Phasen entscheidet, bis du es ergänzt."
                : "Predicted impact: nothing in your model yet says how you " + actionText
                        + " — the exact thing this identity is vulnerable to. Expect their strength, "
                        + "not their weakness, to decide the stretches until you add it.";
    }

    // ---- Feedback: rubric, Coach K, portfolio ----

    /** Debrief rubric for one match against one identity. Scores 0..1, evidence-named. */
    public static final class Rubric {
        public final double identification;
        public final double adaptationResponse;
        public final double gameState;
        public final double overall;
        public final int scoredDecisions;
        public final int adaptationsSeen;
        public final int adaptationsAnswered;
        public final List<String> lines;
        public final String coachKChallenge;
        public final String portfolioEntry;

        Rubric(double identification, double adaptationResponse, double gameState,
               int scoredDecisions, int adaptationsSeen, int adaptationsAnswered,
               List<String> lines, String coachKChallenge, String portfolioEntry) {
            this.identification = identification;
            this.adaptationResponse = adaptationResponse;
            this.gameState = gameState;
            this.overall = (identification + adaptationResponse + gameState) / 3.0;
            this.scoredDecisions = scoredDecisions;
            this.adaptationsSeen = adaptationsSeen;
            this.adaptationsAnswered = adaptationsAnswered;
            this.lines = lines;
            this.coachKChallenge = coachKChallenge;
            this.portfolioEntry = portfolioEntry;
        }
    }

    /**
     * Score the reading, not the scoreline. Identification: share of decisions that answer
     * this identity's problem. Adaptation response: of the adaptations they made, how many
     * the next decision answered (no adaptations = neutral, stated as such, never invented
     * credit). Game state: late decisions matched the score (protect when leading, chase
     * when trailing; level/early = neutral).
     */
    public static Rubric score(OpponentIdentity identity, List<SimDecision> decisions,
                               List<OpponentAdaptationEngine.Adaptation> adaptations,
                               int goalsFor, int goalsAgainst, boolean defendedNotePresent) {
        return score(identity, decisions, adaptations, goalsFor, goalsAgainst,
                defendedNotePresent, false);
    }

    /** German twin of the rubric text (german-engine3); scores are identical. */
    public static Rubric score(OpponentIdentity identity, List<SimDecision> decisions,
                               List<OpponentAdaptationEngine.Adaptation> adaptations,
                               int goalsFor, int goalsAgainst, boolean defendedNotePresent,
                               boolean german) {
        List<String> options = new ArrayList<>();
        if (decisions != null) for (SimDecision d : decisions) if (d != null) options.add(d.optionId);
        int scored = options.size();

        int counter = 0;
        for (String o : options) if (identity.isCounterOption(o)) counter++;
        double identification = scored == 0 ? 0.0 : (double) counter / scored;

        int seen = adaptations == null ? 0 : adaptations.size();
        int answered = 0;
        if (adaptations != null) {
            for (OpponentAdaptationEngine.Adaptation a : adaptations) {
                // Answered if any later decision (after the provoking stretch) matches.
                boolean ok = false;
                for (int i = 0; i < options.size(); i++) {
                    if (a.isAnsweredBy(options.get(i))) { ok = true; break; }
                }
                if (ok) answered++;
            }
        }
        double adaptationResponse = seen == 0 ? 0.5 : (double) answered / seen;

        double gameState = 0.5;
        String gameStateLine = german
                ? "Spielstand: ausgeglichen oder früh — keine späte Führung zu schützen oder aufzuholen, "
                        + "also ist diese Zeile neutral, kein Verdienst."
                : "Game state: level or early — no late lead to protect or chase, "
                        + "so this line is neutral, not credit.";
        if (!options.isEmpty() && goalsFor != goalsAgainst) {
            String last = options.get(options.size() - 1);
            if (goalsFor > goalsAgainst) {
                boolean ok = "protect-lead".equals(last) || "hold-possession".equals(last)
                        || "add-rest-defence".equals(last) || "drop-deep".equals(last);
                gameState = ok ? 1.0 : 0.25;
                gameStateLine = german
                        ? "Spielstand: Du hast spät geführt und " + (ok
                                ? "die Führung mit Ordnung und Ballbesitz geschützt."
                                : "weitergespielt wie bei Gleichstand — gegen diese Identität lädt das zum Ausgleich ein.")
                        : "Game state: you led late and " + (ok
                                ? "protected it with shape and the ball."
                                : "kept playing as if level — against this identity that invites the equaliser.");
            } else {
                boolean ok = "push-for-goal".equals(last) || "go-long".equals(last)
                        || "switch-play".equals(last);
                gameState = ok ? 1.0 : 0.25;
                gameStateLine = german
                        ? "Spielstand: Du lagst spät zurück und " + (ok
                                ? "hast es mit Breite und Entschlossenheit gejagt."
                                : "bist geduldig geblieben, während die Uhr lief — Geduld braucht einen Plan, durchzubrechen.")
                        : "Game state: you trailed late and " + (ok
                                ? "chased it with width and commitment."
                                : "stayed patient while the clock ran — patience needs a penetration plan.");
            }
        }

        List<String> lines = new ArrayList<>();
        if (german) {
            lines.add("Erkennung: " + counter + " von " + scored + " Entscheidungen haben das "
                    + identity.name(true) + "-Problem beantwortet (" + identity.problemToSolve(true) + ")");
            lines.add(seen == 0
                    ? "Anpassungen: Sie mussten sich nie umstellen — entweder hast du genug variiert, "
                            + "dass kein Muster entstand, oder das Spiel war zu kurz, um es zu lesen. Kein Verdienst erfunden."
                    : "Anpassungen: Sie haben sich " + seen + " Mal angepasst"
                            + "; deine Entscheidungen haben " + answered + " davon beantwortet.");
            lines.add(gameStateLine);
            lines.add(defendedNotePresent
                    ? "Halbzeit-Umstellung in deinen eigenen Worten verteidigt — Begründungsbeleg festgehalten."
                    : "Keine verteidigte Halbzeit-Notiz — die Umstellung, falls es eine gab, trägt keinen Begründungsbeleg.");
        } else {
            lines.add("Identification: " + counter + " of " + scored + " decisions answered the "
                    + identity.name.toLowerCase(java.util.Locale.ROOT) + " problem (" + identity.problemToSolve + ")");
            lines.add(seen == 0
                    ? "Adaptations: they never had to change — either you varied enough that no "
                            + "pattern formed, or the match was too short to read. No credit invented."
                    : "Adaptations: they adjusted " + seen + " time" + (seen == 1 ? "" : "s")
                            + "; your decisions answered " + answered + " of them.");
            lines.add(gameStateLine);
            lines.add(defendedNotePresent
                    ? "Half-time adjustment defended in your own words — justification evidence recorded."
                    : "No defended half-time note — the adjustment, if any, carries no justification evidence.");
        }

        String weakest = identification <= adaptationResponse && identification <= gameState
                ? "identification" : adaptationResponse <= gameState ? "adaptation" : "game-state";
        String challenge;
        switch (weakest) {
            case "identification":
                challenge = german
                        ? "Coach K: Du hast dein Spiel gespielt, aber hast du ihres gespielt? Nenne den "
                                + "einen Hinweis, der dir gesagt hat, dass das die " + identity.name(true)
                                + " ist — nächstes Mal vor dem Anpfiff, nicht in der Nachbesprechung."
                        : "Coach K: You played your game, but did you play theirs? Name the "
                                + "one cue that told you this was a " + identity.name.toLowerCase(java.util.Locale.ROOT)
                                + " — before kick-off next time, not in the debrief.";
                break;
            case "adaptation":
                challenge = german
                        ? "Coach K: Sie haben sich umgestellt, und der Verlauf zeigt genau, wann und warum. "
                                + "Welche ihrer Anpassungen hast du live bemerkt, und welche erst jetzt? "
                                + "Diese Lücke ist das Trainingsziel."
                        : "Coach K: They changed, and the timeline shows exactly when and why. "
                                + "Which of their adjustments did you notice live, and which only now? "
                                + "That gap is the training target.";
                break;
            default:
                challenge = german
                        ? "Coach K: Der Spielstand hat das Problem spät verändert. Was sagt dein Modell "
                                + "bei 1:0-Führung und 1:0-Rückstand — oder hat es nur eine Antwort für 0:0?"
                        : "Coach K: The score changed the problem late on. What does your model "
                                + "say at 1-0 up and 1-0 down — or does it only have one answer for 0-0?";
                break;
        }

        String portfolio = german
                ? "Gegen die " + identity.name(true) + " (Archetyp): " + counter + "/" + scored
                        + " Entscheidungen haben das Identitätsproblem beantwortet; " + answered + "/" + seen
                        + " Gegner-Anpassungen beantwortet; Endstand " + goalsFor + ":" + goalsAgainst
                        + ". Belegachsen: cue_reading (Erkennung), causal_reasoning "
                        + "(Anpassungsverlauf), decision_quality (Spielstand)."
                : "Vs " + identity.name + " (archetype): " + counter + "/" + scored
                        + " decisions answered the identity problem; " + answered + "/" + seen
                        + " opponent adaptations answered; final " + goalsFor + "-" + goalsAgainst
                        + ". Evidence axes: cue_reading (identification), causal_reasoning "
                        + "(adaptation timeline), decision_quality (game state).";
        return new Rubric(identification, adaptationResponse, gameState, scored, seen,
                answered, lines, challenge, portfolio);
    }

    /** Fold a finished match into the evidence record (returns the updated map). */
    public static Map<String, Evidence> record(Map<String, Evidence> all, String identityKey,
                                               Rubric rubric) {
        Map<String, Evidence> out = all == null ? new LinkedHashMap<>() : all;
        Evidence e = out.get(identityKey);
        if (e == null) {
            e = new Evidence(identityKey);
            out.put(identityKey, e);
        }
        e.meetings++;
        e.scoredDecisions += rubric.scoredDecisions;
        e.rubricMilliSum += (int) Math.round(rubric.overall * 1000.0);
        e.adaptationsSeen += rubric.adaptationsSeen;
        e.adaptationsAnswered += rubric.adaptationsAnswered;
        return out;
    }

    private static String pressingLabel(double h) {
        return pressingLabel(h, false);
    }

    private static String pressingLabel(double h, boolean german) {
        if (h >= 0.75) return german ? "hoch, mannorientiert" : "high, man-oriented";
        if (h >= 0.5) return german ? "mittel bis hoch, auslöserbasiert" : "mid-to-high, trigger-based";
        if (h >= 0.35) return german ? "Mittelfeldblock, kompakt" : "mid-block, compact";
        return german ? "tief, zwei Linien" : "deep, two lines";
    }

    private static String setPieceLabel(double t) {
        return setPieceLabel(t, false);
    }

    private static String setPieceLabel(double t, boolean german) {
        if (t >= 0.65) return german ? "große Gefahr" : "major threat";
        if (t >= 0.5) return german ? "echte Gefahr" : "real threat";
        return german ? "nachrangige Gefahr" : "secondary threat";
    }

    private static String join(String[] parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(p);
        }
        return sb.toString();
    }
}
