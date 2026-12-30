package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Stage 3 — feedback for one in-match decision (Lane S4, 12 Dec 2026):
 * rubric-scored decision review, Coach K challenge with real context, decision
 * portfolio entry, and evidence for the competency profile.
 *
 * <p><b>Decision quality is scored separately from outcome luck, and the debrief
 * says so in plain words.</b> A good call can concede; a bad call can score. The
 * rubric reads only what was knowable at commit time — the read of the situation
 * (the same forecast shown before committing), the fit to the game state, whether
 * the coach named the cost, and how clearly the call was defended. The outcome
 * (goals, illustrative xG, momentum in the stretch that followed) is reported
 * beside it as luck, never folded into the score. That separation is the whole
 * point: it stops a kind bounce teaching the wrong lesson and a cruel bounce
 * punishing the right read. The debrief judges decisions, never the coach —
 * no shame, no guilt, no streaks.
 *
 * <p>Rubric axes, each 0..10, deterministic and explained line by line:
 * <ul>
 *   <li><b>Read</b> — did the call answer the situation the forecast described?</li>
 *   <li><b>Game-state fit</b> — did it match the score and the clock?</li>
 *   <li><b>Cost awareness</b> — did the defence name what the call spends
 *       (space, legs, cover, the opponent's reply)?</li>
 *   <li><b>Clarity</b> — could the team execute it from the words given?
 *       (half-time: tone + one message chosen, adjustment defended)</li>
 * </ul>
 * The overall is the mean. It is a training rubric, not a verdict on the coach
 * and not proof match performance improved — the same honesty
 * {@link RubricScorer} states for lesson answers.
 *
 * <p>Pure Java, no Android imports. Persistence is the caller's one-liner through
 * {@link #record(KeyValueStore, String, long, boolean)}. Every user-visible
 * string has a German twin (german-engine2, 27 Dec 2026): the
 * {@code german} overloads follow the Settings language choice, the
 * no-language defaults stay English and byte-identical, and a
 * {@link Review} remembers its language. The stored {@code luckWord} stays
 * the canonical English constant in both languages (portfolio/timeline
 * compatibility); only its display form is translated. Same scores and
 * numbers in both languages, du-form.
 */
final class DecisionDebrief {

    private DecisionDebrief() {
    }

    /** Luck words: what the bounce did with the call. Stored on the portfolio entry. */
    static final String LUCK_GOOD_REWARDED = "good call, rewarded";
    static final String LUCK_GOOD_CRUEL = "good call, cruel bounce";
    static final String LUCK_SHAKY_KIND = "shaky call, kind bounce";
    static final String LUCK_SHAKY_PUNISHED = "shaky call, punished";
    static final String LUCK_FAIR = "fair call, fair bounce";

    /** Quality bar for "good call" in the luck read. Stated, not hidden. */
    static final double GOOD_CALL_FROM = 6.5;
    /** Quality bar below which a call is "shaky" in the luck read. */
    static final double SHAKY_CALL_BELOW = 4.5;

    /** The scored review of one decision. Immutable. */
    static final class Review {
        final String type;
        final int minute;
        final String momentTitle;
        final String optionLabel;
        final double readScore;
        final double fitScore;
        final double costScore;
        final double clarityScore;
        /** Mean of the four axes, 0..10. Decision quality only — luck excluded. */
        final double overall;
        final String luckWord;
        final String outcomeLine;
        final List<String> axisLines;
        /** The coach's defence, verbatim ("" when none). */
        final String defendedNote;
        /** Language the review text was created in; headline/text follow it. */
        final boolean german;

        Review(String type, int minute, String momentTitle, String optionLabel,
               double readScore, double fitScore, double costScore, double clarityScore,
               String luckWord, String outcomeLine, List<String> axisLines, String defendedNote) {
            this(type, minute, momentTitle, optionLabel, readScore, fitScore, costScore,
                    clarityScore, luckWord, outcomeLine, axisLines, defendedNote, false);
        }

        Review(String type, int minute, String momentTitle, String optionLabel,
               double readScore, double fitScore, double costScore, double clarityScore,
               String luckWord, String outcomeLine, List<String> axisLines, String defendedNote,
               boolean german) {
            this.type = type;
            this.minute = minute;
            this.momentTitle = momentTitle;
            this.optionLabel = optionLabel;
            this.readScore = readScore;
            this.fitScore = fitScore;
            this.costScore = costScore;
            this.clarityScore = clarityScore;
            this.overall = round1((readScore + fitScore + costScore + clarityScore) / 4.0);
            this.luckWord = luckWord;
            this.outcomeLine = outcomeLine;
            this.axisLines = axisLines;
            this.defendedNote = defendedNote == null ? "" : defendedNote;
            this.german = german;
        }

        /** Luck read as displayed; the stored {@link #luckWord} stays canonical. */
        String luckDisplay() {
            return luckDisplay(german);
        }

        String luckDisplay(boolean german) {
            if (!german) return luckWord;
            switch (luckWord) {
                case LUCK_GOOD_REWARDED: return "gute Entscheidung, belohnt";
                case LUCK_GOOD_CRUEL: return "gute Entscheidung, grausamer Ausgang";
                case LUCK_SHAKY_KIND: return "wacklige Entscheidung, freundlicher Ausgang";
                case LUCK_SHAKY_PUNISHED: return "wacklige Entscheidung, bestraft";
                default: return "faire Entscheidung, fairer Ausgang";
            }
        }

        /** Headline: quality and luck side by side, explicitly separated. */
        String headline() {
            if (german) {
                return "Entscheidung " + fmt(overall) + "/10 · " + luckDisplay()
                        + ". Die Wertung beurteilt die Entscheidung mit dem, was "
                        + "wissenbar war, als du dich festgelegt hast; der Ausgang "
                        + "wird getrennt berichtet — eine gute Entscheidung kann ein "
                        + "Gegentor kassieren und eine schlechte ein Tor erzielen.";
            }
            return "Decision " + fmt(overall) + "/10 · " + luckWord
                    + ". The score judges the call with what was knowable when you "
                    + "committed; the bounce is reported separately — a good call can "
                    + "concede and a bad call can score.";
        }

        /** Full debrief text: headline, axes, outcome, and the lesson to keep. */
        String text() {
            StringBuilder sb = new StringBuilder(headline());
            for (String line : axisLines) sb.append("\n").append(line);
            sb.append(german ? "\nWas als Nächstes passierte: "
                    : "\nWhat happened next: ").append(outcomeLine);
            sb.append("\n").append(lessonLine());
            return sb.toString();
        }

        /** The one lesson, matched to the luck read. Never shaming. */
        String lessonLine() {
            switch (luckWord) {
                case LUCK_GOOD_CRUEL:
                    return german ? "Behalte die Lesart. Dieselbe Entscheidung, auf "
                                    + "dieselbe Weise getroffen, ist immer noch die "
                                    + "Entscheidung, die zu treffen ist — das Gegentor "
                                    + "ist Information über Varianz, nicht über dein "
                                    + "Urteil."
                            : "Keep the read. The same call, made the same way, is still the "
                                    + "call to make — the goal against is information about variance, "
                                    + "not about your judgement.";
                case LUCK_SHAKY_KIND:
                    return german ? "Genieß den Ausgang, lern nicht aus ihm. Das Tor "
                                    + "macht die Lesart nicht richtig; schau dir wieder "
                                    + "an, was die Situation verlangt hat."
                            : "Enjoy the bounce, do not learn from it. The goal does not make "
                                    + "the read right; revisit what the situation was asking for.";
                case LUCK_SHAKY_PUNISHED:
                    return german ? "Der Abschnitt hat die Entscheidung bestraft, aber "
                                    + "die Wertung hat die Geschichte schon vor dem "
                                    + "Ausgang erzählt. Schau dir die Lesart wieder an, "
                                    + "nicht das Ergebnis."
                            : "The stretch punished the call, but the score was already telling "
                                    + "the story before the bounce. Revisit the read, not the result.";
                case LUCK_GOOD_REWARDED:
                    return german ? "Lesart und Ausgang waren sich einig. Notiere, "
                                    + "welches Signal du gelesen hast — dieses Signal ist "
                                    + "der übertragbare Teil."
                            : "Read and bounce agreed. Note what cue you read — that cue is "
                                    + "the transferable part.";
                default:
                    return german ? "Eine faire Lesart und ein fairer Ausgang. Der "
                                    + "nächste Schritt ist, den Preis zu benennen, bevor "
                                    + "du dich festlegst, jedes Mal."
                            : "A fair read and a fair bounce. The next step is naming the cost "
                                    + "before committing, every time.";
            }
        }
    }

    /**
     * Scores one committed decision after its consequence played out.
     *
     * @param before   state at commit time (the read is judged against this)
     * @param moment   the decision point
     * @param option   the chosen option
     * @param decision the committed decision, with the defended note
     * @param forecast the predicted impact shown before committing (may be null;
     *                 recomputed from {@code before} when absent)
     * @param stretch  the consequence that followed (outcome/luck only)
     * @param talk     half-time talk chosen, or null
     * @param routine  set-piece routine chosen, or null
     */
    static Review review(MatchState before, SimMoment moment, SimOption option,
                         SimDecision decision, DecisionForecast.Impact forecast,
                         SimStretch stretch, DecisionForecast.TalkChoice talk,
                         DecisionForecast.RoutineChoice routine) {
        return review(before, moment, option, decision, forecast, stretch, talk, routine,
                false);
    }

    static Review review(MatchState before, SimMoment moment, SimOption option,
                         SimDecision decision, DecisionForecast.Impact forecast,
                         SimStretch stretch, DecisionForecast.TalkChoice talk,
                         DecisionForecast.RoutineChoice routine, boolean german) {
        String type = ScaffoldingPolicy.typeForMoment(moment,
                option == null ? "" : option.id);
        if (talk != null && moment != null && moment.requiresDefendedNote()) {
            type = ScaffoldingPolicy.TYPE_HALF_TIME_TALK;
        }
        DecisionForecast.Impact impact = forecast != null ? forecast
                : DecisionForecast.forOption(before, moment, option, german);
        String note = decision == null ? "" : decision.defendedNote;

        double read = readScore(impact);
        double fit = fitScore(before, moment, option);
        double cost = costScore(note, moment, routine);
        double clarity = clarityScore(note, moment, talk, routine);

        List<String> lines = new ArrayList<>();
        lines.add((german ? "Lesart " : "Read ") + fmt(read) + "/10 — "
                + readLine(impact, german));
        lines.add((german ? "Passung zum Spielstand " : "Game-state fit ") + fmt(fit)
                + "/10 — " + fitLine(before, option, german));
        lines.add((german ? "Kostenbewusstsein " : "Cost awareness ") + fmt(cost)
                + "/10 — " + costLine(note, impact, german));
        lines.add((german ? "Klarheit " : "Clarity ") + fmt(clarity) + "/10 — "
                + clarityLine(note, moment, talk, routine, german));
        if (talk != null) {
            lines.add((german ? "Ansprache: " : "Talk: ") + talk.label() + ". "
                    + DecisionForecast.forTalk(before, talk, german).headline());
        }
        if (routine != null) {
            lines.add((german ? "Standardsituationsplan: " : "Set-piece plan: ")
                    + routine.label() + " — " + setPieceOutcomeLine(stretch, german));
        }

        double overall = round1((read + fit + cost + clarity) / 4.0);
        String outcome = outcomeLine(before, stretch, german);
        String luck = luckWord(overall, before, stretch);
        return new Review(type,
                moment == null ? (before == null ? 0 : before.minute) : moment.minute,
                moment == null ? "" : moment.title,
                option == null ? "" : option.label,
                read, fit, cost, clarity, luck, outcome, lines, note, german);
    }

    /** Convenience: no talk/routine attached. */
    static Review review(MatchState before, SimMoment moment, SimOption option,
                         SimDecision decision, DecisionForecast.Impact forecast,
                         SimStretch stretch) {
        return review(before, moment, option, decision, forecast, stretch, null, null);
    }

    static Review review(MatchState before, SimMoment moment, SimOption option,
                         SimDecision decision, DecisionForecast.Impact forecast,
                         SimStretch stretch, boolean german) {
        return review(before, moment, option, decision, forecast, stretch, null, null,
                german);
    }

    // ---- Rubric axes (commit-time knowledge only) ----

    private static double readScore(DecisionForecast.Impact impact) {
        if (impact == null) return 5.0;
        switch (impact.direction) {
            case HELPS_US: return impact.size == DecisionForecast.Size.LARGE ? 9.0 : 8.0;
            case MIXED: return 6.0;
            case NEUTRAL: return 5.0;
            default: return 3.0;
        }
    }

    private static String readLine(DecisionForecast.Impact impact, boolean german) {
        if (impact == null) {
            return german ? "Es wurde keine Prognose gezeigt, also wird die Lesart "
                            + "neutral gewertet."
                    : "no forecast was shown, so the read is scored neutrally.";
        }
        switch (impact.direction) {
            case HELPS_US:
                return german ? "Die Entscheidung hat beantwortet, was die Situation "
                                + "angeboten hat (" + impact.headline() + ")."
                        : "the call answered what the situation offered ("
                                + impact.headline().toLowerCase(Locale.US) + ").";
            case MIXED:
                return german ? "Ein echter Tausch: " + impact.upside + " Dagegen: "
                                + impact.cost
                        : "a genuine trade: " + impact.upside + " Against that: " + impact.cost;
            case NEUTRAL:
                return german ? "Die Entscheidung hat in keine Richtung viel verändert; "
                                + "die Situation hat mehr verlangt."
                        : "the call changed little either way; the situation asked for more.";
            default:
                return german ? "Die Prognose hat schon zu ihren Gunsten gezeigt: "
                                + impact.cost
                        : "the forecast already pointed their way: " + impact.cost;
        }
    }

    private static double fitScore(MatchState before, SimMoment moment, SimOption option) {
        if (before == null || option == null) return 5.0;
        String id = option.id;
        boolean late = before.minute >= 70;
        // Intensity on spent legs fights the clock whatever the score says.
        if (before.fatigueFor >= 75 && isOne(id,
                MatchSimulatorEngine.OPTION_KEEP_INTENSITY,
                MatchSimulatorEngine.OPTION_PRESS_HIGH,
                MatchSimulatorEngine.OPTION_COUNTER_PRESS)) return 3.5;
        if (before.isTrailing()) {
            if (isOne(id, MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL,
                    MatchSimulatorEngine.OPTION_SWITCH_PLAY,
                    MatchSimulatorEngine.OPTION_GO_LONG,
                    MatchSimulatorEngine.OPTION_PRESS_HIGH,
                    MatchSimulatorEngine.OPTION_COUNTER_PRESS)) return late ? 9.0 : 7.0;
            if (isOne(id, MatchSimulatorEngine.OPTION_DROP_DEEP,
                    MatchSimulatorEngine.OPTION_PROTECT_LEAD,
                    MatchSimulatorEngine.OPTION_PULL_BACK)) return 3.0;
            return 5.5;
        }
        if (before.isLeading()) {
            if (isOne(id, MatchSimulatorEngine.OPTION_PROTECT_LEAD,
                    MatchSimulatorEngine.OPTION_HOLD_POSSESSION,
                    MatchSimulatorEngine.OPTION_DROP_DEEP,
                    MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE)) return late ? 9.0 : 7.0;
            if (isOne(id, MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL,
                    MatchSimulatorEngine.OPTION_KEEP_INTENSITY)) return late ? 3.5 : 5.0;
            return 6.0;
        }
        // Level: answering the opponent's adjustment fits; freezing does not.
        if (MatchSimulatorEngine.OPTION_KEEP_SHAPE.equals(id)) return 5.0;
        if (MatchSimulatorEngine.OPTION_PROTECT_LEAD.equals(id)) return 4.0;
        return 7.0;
    }

    private static String fitLine(MatchState before, SimOption option, boolean german) {
        if (before == null || option == null) {
            return german ? "Kein Spielstand, an dem die Passung zu beurteilen wäre."
                    : "no state to judge the fit against.";
        }
        String state = before.isTrailing() ? (german ? "im Rückstand" : "behind")
                : before.isLeading() ? (german ? "in Führung" : "ahead")
                : (german ? "ausgeglichen" : "level");
        if (german) {
            return "In der " + before.minute + ". Minute, " + state + " ("
                    + before.goalsFor + "–" + before.goalsAgainst + "), \u201E"
                    + option.label + "\u201C "
                    + (fitScore(before, null, option) >= 7.0
                            ? "passte zu dem, was Spielstand und Uhr verlangt haben."
                            : fitScore(before, null, option) <= 4.0
                                    ? "kämpfte gegen Spielstand und Uhr."
                                    : "war für Spielstand und Uhr vertretbar, nicht von "
                                            + "ihnen erzwungen.");
        }
        return "at " + before.minute + "', " + state + " (" + before.goalsFor + "–"
                + before.goalsAgainst + "), \"" + option.label + "\" "
                + (fitScore(before, null, option) >= 7.0
                        ? "matched what the score and clock asked for."
                        : fitScore(before, null, option) <= 4.0
                                ? "fought the score and the clock."
                                : "was defensible for the score and clock, not forced by them.");
    }

    /**
     * Cost awareness from the coach's own words: distinct cost categories named
     * (space/cover, legs/fatigue, opponent reply, risk/card, trade-off language).
     * No note at a moment that requires one scores low; elsewhere a silent call
     * is neutral-low, never punished as a failure.
     */
    private static double costScore(String note, SimMoment moment,
                                    DecisionForecast.RoutineChoice routine) {
        int categories = costCategories(note);
        double base;
        if (categories >= 3) base = 9.0;
        else if (categories == 2) base = 7.5;
        else if (categories == 1) base = 6.0;
        else if (note == null || note.trim().isEmpty()) {
            base = moment != null && moment.requiresDefendedNote() ? 2.0 : 4.0;
        } else base = 4.5;
        if (routine != null) base = Math.min(10.0, base + 0.5);
        return base;
    }

    private static int costCategories(String note) {
        if (note == null) return 0;
        String n = " " + note.toLowerCase(Locale.US) + " ";
        int count = 0;
        if (containsAny(n, "space", "behind", "cover", "counter", "exposed", "rest defence",
                "rest defense", "raum", "hinter", "absicherung", "konter", "offen",
                "restverteidigung")) count++;
        if (containsAny(n, "leg", "fatigue", "tired", "energy", "intensity", "tempo",
                "beine", "müdigkeit", "müde", "energie", "intensität")) count++;
        if (containsAny(n, "they ", "opponent", "their ", "reply", "adjust", "long ball",
                "pin", "sie ", "gegner", "ihre ", "antwort", "anpass", "langer ball",
                "festpinnen")) count++;
        if (containsAny(n, "risk", "card", "cost", "trade", "but ", "however", "price",
                "give up", "sacrifice", "risiko", "karte", "kosten", "tausch", "aber ",
                "jedoch", "preis", "aufgeben", "opfern")) count++;
        return count;
    }

    private static String costLine(String note, DecisionForecast.Impact impact,
                                   boolean german) {
        int categories = costCategories(note);
        if (categories >= 2) {
            return german ? "Deine Verteidigung hat den Preis benannt, bevor sie ihn "
                            + "bezahlt hat — das ist die Gewohnheit, die sich überträgt."
                    : "your defence named the price before paying it — that is the habit "
                            + "that transfers.";
        }
        if (categories == 1) {
            return german ? "Ein Preis benannt. Die Prognose hat auch markiert: "
                            + (impact == null ? "die andere Seite des Tauschs." : impact.cost)
                    : "one cost named. The forecast also flagged: "
                            + (impact == null ? "the other side of the trade." : impact.cost);
        }
        return german ? "Der Preis blieb unbenannt. Er war trotzdem da: "
                        + (impact == null ? "Jede Entscheidung gibt etwas aus."
                                : impact.cost)
                        + " Ihn zu benennen, bevor du dich festlegst, ist das Upgrade "
                        + "fürs nächste Mal."
                : "the cost went unnamed. It was there anyway: "
                        + (impact == null ? "every call spends something." : impact.cost)
                        + " Naming it before committing is next time's upgrade.";
    }

    private static double clarityScore(String note, SimMoment moment,
                                       DecisionForecast.TalkChoice talk,
                                       DecisionForecast.RoutineChoice routine) {
        String n = note == null ? "" : note.trim();
        double base;
        if (n.length() >= 120) base = 8.0;
        else if (n.length() >= 60) base = 7.0;
        else if (n.length() >= 25) base = 5.5;
        else if (!n.isEmpty()) base = 4.0;
        else base = moment != null && moment.requiresDefendedNote() ? 2.0 : 5.0;
        String lower = " " + n.toLowerCase(Locale.US) + " ";
        if (containsAny(lower, "because", "so that", "when ", "if ", "then ", "weil",
                "damit", "wenn ", "falls ", "dann ")) {
            base = Math.min(10.0, base + 1.0);
        }
        if (talk != null) base = Math.min(10.0, base + 1.0);
        if (routine != null) base = Math.min(10.0, base + 0.5);
        return base;
    }

    private static String clarityLine(String note, SimMoment moment,
                                      DecisionForecast.TalkChoice talk,
                                      DecisionForecast.RoutineChoice routine,
                                      boolean german) {
        if (talk != null) {
            return german ? "Ein Ton, eine Botschaft (\u201E" + talk.label()
                            + "\u201C) — eine Kabine kann das ausführen."
                    : "one tone, one message (\"" + talk.label()
                            + "\") — a room can execute that.";
        }
        if (note != null && note.trim().length() >= 60) {
            return german ? "Die Verteidigung ist konkret genug, dass eine Mannschaft "
                            + "danach handeln kann."
                    : "the defence is specific enough for a team to act on.";
        }
        if (moment != null && moment.requiresDefendedNote()) {
            return german ? "Die Halbzeit braucht die Anpassung in Worten verteidigt, "
                            + "die eine Mannschaft wiederholen könnte."
                    : "half-time needs the adjustment defended in words a team could repeat back.";
        }
        return german ? "Die Entscheidung war klar; die Begründung dahinter ist diesmal "
                        + "in deinem Kopf geblieben."
                : "the call was clear; the reasoning behind it stayed in your head this time.";
    }

    // ---- Outcome + luck (reported, never scored) ----

    /** What the stretch did, in plain words with illustrative numbers labelled. */
    static String outcomeLine(MatchState before, SimStretch stretch) {
        return outcomeLine(before, stretch, false);
    }

    static String outcomeLine(MatchState before, SimStretch stretch, boolean german) {
        if (stretch == null) {
            return german ? "Keine Konsequenz festgehalten." : "no consequence recorded.";
        }
        int goalsFor = before == null ? 0
                : stretch.nextState.goalsFor - before.goalsFor;
        int goalsAgainst = before == null ? 0
                : stretch.nextState.goalsAgainst - before.goalsAgainst;
        StringBuilder sb = new StringBuilder();
        if (german) {
            if (goalsFor > 0) sb.append(goalsFor).append(" erzielt. ");
            if (goalsAgainst > 0) sb.append(goalsAgainst).append(" kassiert. ");
            if (goalsFor == 0 && goalsAgainst == 0) sb.append("Keine Tore auf beiden Seiten. ");
            sb.append("Illustratives xG ").append(fmt(stretch.xgIllustrativeFor))
                    .append(" für uns, ").append(fmt(stretch.xgIllustrativeAgainst))
                    .append(" gegen uns; Momentum jetzt ")
                    .append(stretch.momentum > 0 ? "+" : "").append(stretch.momentum)
                    .append("; Restverteidigung ").append(stretch.restDefenceExposed)
                    .append("-mal offengelegt.");
            return sb.toString();
        }
        if (goalsFor > 0) sb.append("scored ").append(goalsFor).append(". ");
        if (goalsAgainst > 0) sb.append("conceded ").append(goalsAgainst).append(". ");
        if (goalsFor == 0 && goalsAgainst == 0) sb.append("no goals either way. ");
        sb.append("Illustrative xG ").append(fmt(stretch.xgIllustrativeFor))
                .append(" for, ").append(fmt(stretch.xgIllustrativeAgainst))
                .append(" against; momentum now ")
                .append(stretch.momentum > 0 ? "+" : "").append(stretch.momentum)
                .append("; rest defence exposed ").append(stretch.restDefenceExposed)
                .append(" time").append(stretch.restDefenceExposed == 1 ? "" : "s").append(".");
        return sb.toString();
    }

    private static String setPieceOutcomeLine(SimStretch stretch, boolean german) {
        if (stretch == null) {
            return german ? "Kein Abschnitt folgte, also wurde die Routine nicht getestet."
                    : "no stretch followed, so the routine was not tested.";
        }
        for (SimEvent e : stretch.events) {
            if (e != null && SimEvent.TYPE_SETPIECE.equals(e.type)) {
                return german ? "Eine Standardsituation kam (" + e.minute + "', "
                                + ("us".equals(e.team) ? "unsere" : "ihre")
                                + ") — beurteile den Plan an ihr, nicht umgekehrt."
                        : "a set piece came (" + e.minute + "', "
                                + ("us".equals(e.team) ? "ours" : "theirs")
                                + ") — judge the plan against it, not the other way round.";
            }
        }
        return german ? "Keine Standardsituation kam in dem Abschnitt, der folgte, also "
                        + "ist die Routine entworfen, nicht getestet — die App sagt das, "
                        + "statt ein Ergebnis zu erfinden."
                : "no set piece came in the stretch that followed, so the routine is "
                        + "designed, not tested — the app says so instead of inventing a result.";
    }

    /**
     * Luck read: quality (commit-time) against outcome (what followed). Outcome is
     * favourable when we outscored them in the stretch or clearly out-created them
     * on illustrative xG; cruel/shaky mirrors that. Everything else is fair.
     */
    static String luckWord(double overall, MatchState before, SimStretch stretch) {
        if (stretch == null) return LUCK_FAIR;
        int goalDiff = before == null ? 0
                : (stretch.nextState.goalsFor - before.goalsFor)
                - (stretch.nextState.goalsAgainst - before.goalsAgainst);
        double xgDiff = stretch.xgIllustrativeFor - stretch.xgIllustrativeAgainst;
        boolean favourable = goalDiff > 0 || (goalDiff == 0 && xgDiff >= 0.35);
        boolean cruel = goalDiff < 0 || (goalDiff == 0 && xgDiff <= -0.35);
        if (overall >= GOOD_CALL_FROM && cruel) return LUCK_GOOD_CRUEL;
        if (overall >= GOOD_CALL_FROM && favourable) return LUCK_GOOD_REWARDED;
        if (overall < SHAKY_CALL_BELOW && favourable) return LUCK_SHAKY_KIND;
        if (overall < SHAKY_CALL_BELOW && cruel) return LUCK_SHAKY_PUNISHED;
        return LUCK_FAIR;
    }

    // ---- Coach K challenge, portfolio, evidence ----

    /**
     * Coach K challenge with real context: the coach's actual defence (or the call
     * itself when no defence was written), the moment, the forecast shown before
     * committing, and the outcome — anchored to the rubric so the card docks beside
     * the score it disputes. Fail-closed through {@link CoachKChallenge}: no reply
     * means "unavailable", never a synthesised challenge.
     */
    static void requestChallenge(Challenger challenger, Review review,
                                 MatchState before, SimMoment moment,
                                 DecisionForecast.Impact forecast, Challenger.Callback cb) {
        requestChallenge(challenger, review, before, moment, forecast, cb, false);
    }

    static void requestChallenge(Challenger challenger, Review review,
                                 MatchState before, SimMoment moment,
                                 DecisionForecast.Impact forecast, Challenger.Callback cb,
                                 boolean german) {
        if (challenger == null || review == null || cb == null) return;
        String answer = !review.defendedNote.isEmpty() ? review.defendedNote
                : german ? "Ich habe in der " + review.minute + ". Minute \u201E"
                                + review.optionLabel + "\u201C gewählt."
                        : "I chose \"" + review.optionLabel + "\" at " + review.minute + "'.";
        String exercise = german
                ? "Entscheidung im Spielsimulator: " + review.momentTitle
                        + " (" + ScaffoldingPolicy.typeLabel(review.type, true)
                        + "). Gewählt: " + review.optionLabel
                        + ". Entscheidungsqualität gewertet " + fmt(review.overall)
                        + "/10 (Lesart " + fmt(review.readScore) + ", Passung "
                        + fmt(review.fitScore) + ", Kostenbewusstsein "
                        + fmt(review.costScore) + ", Klarheit " + fmt(review.clarityScore)
                        + "); Glückslesart: " + review.luckDisplay(true) + "."
                : "Match simulator decision: " + review.momentTitle
                        + " (" + ScaffoldingPolicy.typeLabel(review.type) + "). Chosen: "
                        + review.optionLabel + ". Decision quality scored " + fmt(review.overall)
                        + "/10 (read " + fmt(review.readScore) + ", fit " + fmt(review.fitScore)
                        + ", cost awareness " + fmt(review.costScore) + ", clarity "
                        + fmt(review.clarityScore) + "); luck read: " + review.luckWord + ".";
        List<String> data = new ArrayList<>();
        if (before != null) {
            data.add((german ? "Spielstand beim Festlegen: " : "State at commit: ")
                    + DecisionForecast.basis(before, german));
        }
        if (forecast != null) {
            data.add(german
                    ? "Prognose vor dem Festlegen gezeigt: " + forecast.headline()
                            + " Bringt: " + forecast.upside + " Kostet: " + forecast.cost
                    : "Forecast shown before committing: " + forecast.headline()
                            + " Buys: " + forecast.upside + " Costs: " + forecast.cost);
        }
        data.add((german ? "Was als Nächstes passierte: " : "What happened next: ")
                + review.outcomeLine);
        challenger.request(answer, "rubric:decision-quality", exercise, data, cb);
    }

    /**
     * Records the debrief: a portfolio entry always, scaffolding/competency
     * evidence only for a first attempt (the store enforces it too). Returns true
     * when the portfolio entry landed.
     */
    static boolean record(KeyValueStore store, Review review, String context,
                          long now, boolean firstAttempt) {
        if (store == null || review == null) return false;
        boolean portfolio = ScaffoldingEvidenceStore.addPortfolio(store,
                new ScaffoldingEvidenceStore.PortfolioEntry(
                        review.type, context, review.minute, review.momentTitle,
                        review.optionLabel, review.defendedNote, review.overall,
                        review.luckWord, review.outcomeLine, firstAttempt, now));
        ScaffoldingEvidenceStore.record(store, new ScaffoldingPolicy.Record(
                review.type, context, review.overall, now, firstAttempt));
        return portfolio;
    }

    // ---- Helpers ----

    private static boolean isOne(String id, String... options) {
        for (String o : options) if (o.equals(id)) return true;
        return false;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) if (haystack.contains(n)) return true;
        return false;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }
}
