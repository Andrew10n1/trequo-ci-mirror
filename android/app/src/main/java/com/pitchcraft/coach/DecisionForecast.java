package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Predicted impact, stated <em>before</em> committing (Lane S4, 12 Dec 2026).
 *
 * <p>Every in-match decision shows its modelled estimate first: what it likely buys,
 * what it likely costs, how big the swing is, and how unsure the model is. The
 * estimate is qualitative on purpose — direction + size band + uncertainty band,
 * never a percentage and never a decimal. A training model that prints "63% more
 * likely to score" is inventing precision it does not have; bands are the honest
 * unit. Every forecast line carries its basis (the state facts it read: fatigue,
 * momentum, score, subs left, opponent style, whether the model names the
 * principle) so the learner learns to read the same cues, not to trust a number.
 *
 * <p>Four decision families, matching the simulator's moments plus the two the
 * engine weaves in as events:
 * <ul>
 *   <li><b>half-time team talk</b> — tone + message choices with the predicted
 *       dressing-room effect ({@link #talkChoices}, {@link #forTalk});</li>
 *   <li><b>substitutions</b> — fresh legs vs rhythm loss ({@link #forOption} on
 *       {@code sub-fresh-legs}, and {@link #forSubstitution} for a named change);</li>
 *   <li><b>tactical switches</b> — shape, pressing height, tempo
 *       ({@link #forOption} on the engine's OPTION_* vocabulary);</li>
 *   <li><b>set-piece routines</b> — delivery + target + rest-defence cost
 *       ({@link #routineChoices}, {@link #forRoutine}), composing
 *       {@link SetPieceRoutine}'s delivery vocabulary.</li>
 * </ul>
 *
 * <p>Forecasts never reveal the consequence: they are computed from the
 * pre-decision state only. What actually happens is gated behind commitment
 * ({@link DecisionCommitGate}) and judged afterwards by {@link DecisionDebrief},
 * where decision quality is scored separately from outcome luck — a forecast is a
 * read of the situation, not a promise.
 *
 * <p>Pure Java, no Android imports. Every user-visible string has a German
 * twin (german-engine2, 27 Dec 2026): the {@code german} overloads follow
 * the Settings language choice, the no-language defaults stay English and
 * byte-identical, and an {@link Impact} remembers the language it was
 * created in so headline/line can never mix languages. Same claims and
 * numbers in both languages, du-form.
 */
final class DecisionForecast {

    private DecisionForecast() {
    }

    /** Direction of the modelled swing. */
    enum Direction { HELPS_US, HELPS_THEM, MIXED, NEUTRAL }

    /** Size of the swing, as a band. Deliberately not a number. */
    enum Size { SMALL, MODERATE, LARGE }

    /** How much the model trusts its own read. */
    enum Uncertainty { LOW, MEDIUM, HIGH }

    /** One predicted-impact estimate. Immutable. */
    static final class Impact {
        final Direction direction;
        final Size size;
        final Uncertainty uncertainty;
        /** What it likely buys, in plain words. */
        final String upside;
        /** What it likely costs — every call has one; "" only when genuinely free. */
        final String cost;
        /** The state facts the estimate read, so the learner can check the read. */
        final String basis;
        /** Language the text was created in; headline/line follow it. */
        final boolean german;

        Impact(Direction direction, Size size, Uncertainty uncertainty,
               String upside, String cost, String basis) {
            this(direction, size, uncertainty, upside, cost, basis, false);
        }

        Impact(Direction direction, Size size, Uncertainty uncertainty,
               String upside, String cost, String basis, boolean german) {
            this.direction = direction == null ? Direction.MIXED : direction;
            this.size = size == null ? Size.SMALL : size;
            this.uncertainty = uncertainty == null ? Uncertainty.HIGH : uncertainty;
            this.upside = upside == null ? "" : upside;
            this.cost = cost == null ? "" : cost;
            this.basis = basis == null ? "" : basis;
            this.german = german;
        }

        /** "Modelled estimate — moderate swing our way, medium uncertainty. Not a prediction." */
        String headline() {
            if (german) {
                return "Modellschätzung — " + sizeWord(size, true) + " Ausschlag "
                        + directionWord(direction, true) + ", "
                        + uncertaintyWord(uncertainty, true)
                        + " Unsicherheit. Keine Prognose.";
            }
            return "Modelled estimate — " + sizeWord(size) + " swing " + directionWord(direction)
                    + ", " + uncertaintyWord(uncertainty) + " uncertainty. Not a prediction.";
        }

        /** Full forecast as shown before committing: headline, upside, cost, basis. */
        String line() {
            StringBuilder sb = new StringBuilder(headline());
            if (!upside.isEmpty()) {
                sb.append(german ? "\nBringt wahrscheinlich: " : "\nLikely buys: ").append(upside);
            }
            if (!cost.isEmpty()) {
                sb.append(german ? "\nKostet wahrscheinlich: " : "\nLikely costs: ").append(cost);
            }
            if (!basis.isEmpty()) {
                sb.append(german ? "\nAbgelesen an: " : "\nRead from: ").append(basis);
            }
            return sb.toString();
        }
    }

    static String sizeWord(Size s) {
        return sizeWord(s, false);
    }

    static String sizeWord(Size s, boolean german) {
        if (s == Size.LARGE) return german ? "großer" : "large";
        if (s == Size.MODERATE) return german ? "mittlerer" : "moderate";
        return german ? "kleiner" : "small";
    }

    static String directionWord(Direction d) {
        return directionWord(d, false);
    }

    static String directionWord(Direction d, boolean german) {
        if (d == Direction.HELPS_US) return german ? "zu unseren Gunsten" : "our way";
        if (d == Direction.HELPS_THEM) return german ? "zu ihren Gunsten" : "their way";
        if (d == Direction.NEUTRAL) return german ? "in keine Richtung" : "neither way";
        return german ? "in beide Richtungen" : "both ways";
    }

    static String uncertaintyWord(Uncertainty u) {
        return uncertaintyWord(u, false);
    }

    static String uncertaintyWord(Uncertainty u, boolean german) {
        if (u == Uncertainty.LOW) return german ? "geringe" : "low";
        if (u == Uncertainty.MEDIUM) return german ? "mittlere" : "medium";
        return german ? "hohe" : "high";
    }

    private static Impact impact(boolean german, Direction direction, Size size,
                                 Uncertainty uncertainty, String upside, String cost,
                                 String basis) {
        return new Impact(direction, size, uncertainty, upside, cost, basis, german);
    }

    private static String noState(boolean german) {
        return german ? "kein Spielstand" : "no match state";
    }

    // ---- Tactical switches + substitutions: the engine's option vocabulary ----

    /**
     * Forecast for one engine option at one moment, from the pre-decision state.
     * Unknown option ids get an honest high-uncertainty mixed read, never silence.
     */
    static Impact forOption(MatchState state, SimMoment moment, SimOption option) {
        return forOption(state, moment, option, false);
    }

    static Impact forOption(MatchState state, SimMoment moment, SimOption option,
                            boolean german) {
        String id = option == null ? "" : option.id;
        if (state == null) {
            return impact(german, Direction.MIXED, Size.SMALL, Uncertainty.HIGH,
                    german ? "Kein Spielstand zum Ablesen — die Schätzung kann das "
                                    + "Spiel nicht sehen."
                            : "No state to read — the estimate cannot see the match.",
                    german ? "Blind zu entscheiden ist der Preis."
                            : "Deciding blind is the cost.",
                    noState(german));
        }
        switch (id) {
            case MatchSimulatorEngine.OPTION_PRESS_HIGH:
                return pressForecast(state, false, german);
            case MatchSimulatorEngine.OPTION_COUNTER_PRESS:
                return pressForecast(state, true, german);
            case MatchSimulatorEngine.OPTION_KEEP_INTENSITY:
                return keepIntensityForecast(state, german);
            case MatchSimulatorEngine.OPTION_PULL_BACK:
                return impact(german,
                        state.fatigueFor >= 60 ? Direction.HELPS_US : Direction.MIXED,
                        Size.MODERATE, Uncertainty.MEDIUM,
                        german ? "Die Abstände schrumpfen, Zweikämpfe kommen rechtzeitig, "
                                        + "das Kartenrisiko sinkt."
                                : "Distances shrink, tackles arrive on time, the card risk drops.",
                        german ? "Sie bekommen Raum, vor uns zu zirkulieren und uns "
                                        + "festzupinnen."
                                : "They get room to circulate in front of us and pin us back.",
                        basis(state, german));
            case MatchSimulatorEngine.OPTION_DROP_DEEP:
            case MatchSimulatorEngine.OPTION_PROTECT_LEAD:
                return deepForecast(state, id, german);
            case MatchSimulatorEngine.OPTION_HOLD_POSSESSION:
                return impact(german,
                        state.isLeading() || state.momentum < 0
                                ? Direction.HELPS_US : Direction.MIXED,
                        Size.MODERATE, Uncertainty.MEDIUM,
                        german ? "Das Tempo sinkt, die Beine erholen sich, sie müssen "
                                        + "jagen und sich öffnen."
                                : "Tempo drops, legs recover, they have to chase and open up.",
                        german ? "Wir hören auf, gefährlich zu sein; ein ausgeglichenes "
                                        + "Spiel bleibt ausgeglichen und ihr Block ruht sich "
                                        + "ebenfalls aus."
                                : "We stop threatening; a level game stays level and their block rests too.",
                        basis(state, german));
            case MatchSimulatorEngine.OPTION_PLAY_THROUGH:
                return playThroughForecast(state, german);
            case MatchSimulatorEngine.OPTION_GO_LONG:
                return impact(german, Direction.MIXED, Size.MODERATE, Uncertainty.HIGH,
                        german ? "Umgeht ihr Pressing komplett; zweite Bälle in ihrer Hälfte."
                                : "Bypasses their press entirely; second balls in their half.",
                        german ? "Ballbesitz wird zu einem Duell, das wir verlieren können, "
                                        + "und die Formation zieht sich auseinander."
                                : "Possession becomes a duel we may lose, and the shape stretches.",
                        basis(state, german));
            case MatchSimulatorEngine.OPTION_SWITCH_PLAY:
                return switchForecast(state, german);
            case MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE:
                return restDefenceForecast(state, german);
            case MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS:
                return forSubstitution(state, moment == null ? state.minute : moment.minute,
                        german);
            case MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL:
                return pushForecast(state, german);
            case MatchSimulatorEngine.OPTION_KEEP_SHAPE:
                return keepShapeForecast(state, german);
            default:
                return impact(german, Direction.MIXED, Size.SMALL, Uncertainty.HIGH,
                        german ? "Das Modell hat keine Einschätzung zu dieser Entscheidung."
                                : "The model has no read on this call.",
                        german ? "Unbekannte Entscheidungen tragen unbekannte Kosten — "
                                        + "benenn den Preis selbst, bevor du dich festlegst."
                                : "Unknown calls carry unknown costs — name the cost yourself before committing.",
                        basis(state, german));
        }
    }

    private static Impact pressForecast(MatchState state, boolean counter, boolean german) {
        boolean trigger = state.model != null && state.model.withTrigger("defend", "press");
        boolean tired = state.fatigueFor >= 65;
        boolean theyGoLong = state.opponentGoneLong;
        Direction dir = tired || theyGoLong ? Direction.MIXED
                : trigger ? Direction.HELPS_US : Direction.MIXED;
        String upside = counter
                ? german ? "Gewinnt den Ball zurück, bevor sie sich sortieren, oder "
                                + "erzwingt den langen Ball, den wir wegköpfen können."
                        : "Wins the ball back before they set, or forces the long ball we can head away."
                : trigger
                        ? german ? "Die vorderste Linie springt auf das Signal an, das "
                                        + "dein Modell benennt — Ballgewinne kommen hoch, "
                                        + "nahe an ihrem Tor."
                                : "The front line jumps on the cue your model names — wins come high, near their goal."
                        : german ? "Druck auf ihren Spielaufbau, auch wenn das Anlaufen "
                                        + "nicht synchron ist."
                                : "Pressure on their build-up, even if the jump is not synchronised.";
        String cost = tired
                ? german ? "Die Beine sind schon schwer: Spätes Anlaufen öffnet Räume "
                                + "und lädt zu Karten ein."
                        : "Legs are already heavy: late jumps open lanes and invite cards."
                : theyGoLong
                        ? german ? "Sie haben angefangen, lang über das Pressing zu "
                                        + "spielen — das Anlaufen gewinnt nichts und leert "
                                        + "das Mittelfeld."
                                : "They have started going long over the press — the jump wins nothing and empties midfield."
                        : trigger
                                ? german ? "Raum hinter der Linie, wenn das erste Anlaufen "
                                                + "überspielt wird."
                                        : "Space behind the line if the first jump is beaten."
                                : german ? "Kein benannter Pressing-Auslöser: Das Pressing "
                                                + "startet in Stücken und Passwege öffnen sich."
                                        : "No named trigger: the press starts in pieces and passing lanes open.";
        return impact(german, dir, Size.MODERATE,
                trigger && !tired ? Uncertainty.MEDIUM : Uncertainty.HIGH,
                upside, cost, basis(state, german));
    }

    private static Impact keepIntensityForecast(MatchState state, boolean german) {
        boolean tired = state.fatigueFor >= 65;
        return impact(german, tired ? Direction.HELPS_THEM : Direction.MIXED,
                Size.LARGE, Uncertainty.MEDIUM,
                german ? "Hält das Spiel in ihrer Hälfte und die Wucht des Moments "
                                + "auf unserer Seite."
                        : "Keeps the game in their half and the crowd of the moment on our side.",
                tired
                        ? german ? "Eine Stunde Intensität auf müden Beinen: späte "
                                        + "Zweikämpfe, eine Karte, zehn Mann — genau die "
                                        + "Krise, vor der dieser Moment warnt."
                                : "An hour of intensity on tired legs: late tackles, a card, ten men — the exact crisis this moment warns about."
                        : german ? "Die Müdigkeitsschuld wird in der Schlussphase fällig, "
                                        + "wenn keine Zeit bleibt, sie zurückzuzahlen."
                                : "Fatigue debt comes due in the final stretch, when there is no time to repay it.",
                basis(state, german));
    }

    private static Impact deepForecast(MatchState state, String optionId, boolean german) {
        boolean protecting = MatchSimulatorEngine.OPTION_PROTECT_LEAD.equals(optionId);
        boolean pinning = state.opponentPinning;
        Direction dir = protecting && state.isLeading() ? Direction.HELPS_US
                : state.isTrailing() ? Direction.HELPS_THEM : Direction.MIXED;
        return impact(german, dir, Size.MODERATE, Uncertainty.MEDIUM,
                german ? "Zwei kompakte Linien, kein Raum dahinter, ihre Chancen werden "
                                + "zu Distanzschüssen."
                        : "Two compact lines, no space in behind, their chances become long shots.",
                pinning
                        ? german ? "Sie pinnen uns schon fest; tiefer lädt den Druck ein, "
                                        + "der irgendwann wirkt."
                                : "They are already pinning us in; deeper invites the pressure that eventually tells."
                        : state.isTrailing()
                                ? german ? "Im Rückstand verbraucht tiefes Stehen die "
                                                + "Minuten, die wir zum Jagen brauchen."
                                        : "Behind in the game, sitting deep spends the minutes we need to chase."
                                : german ? "Wir geben Ball und Gebiet her; Klärungen kommen "
                                                + "sofort zurück."
                                        : "We give up the ball and the territory; clearances come straight back.",
                basis(state, german));
    }

    private static Impact playThroughForecast(MatchState state, boolean german) {
        boolean named = state.model != null
                && (state.model.hasOn("buildUp", "playThrough", "goalKick", "keeperHolds")
                || state.model.hasOn("buildUp", "longBall", "goalKick", "keeperHolds"));
        return impact(german, named ? Direction.HELPS_US : Direction.MIXED,
                Size.MODERATE, named ? Uncertainty.MEDIUM : Uncertainty.HIGH,
                named
                        ? german ? "Dein Spielaufbau benennt den Weg heraus — die erste "
                                        + "Linie zu überspielen lässt uns auf ihr Mittelfeld "
                                        + "zulaufen."
                                : "Your build-up names the way out — beating the first line puts us running at their midfield."
                        : german ? "Wenn die erste Linie überspielt ist, öffnet sich das "
                                        + "ganze Spielfeld."
                                : "If the first line is beaten, the whole pitch opens.",
                named
                        ? german ? "Ein loser Pass in unserem Drittel ist eine Chance gegen uns."
                                : "One loose pass in our third is a chance against."
                        : german ? "Nichts im Spielaufbau sagt, wie der Ball die erste Linie "
                                        + "verlässt; Improvisieren unter Pressing ist, wie "
                                        + "Gegentore entstehen."
                                : "Nothing in the build-up says how the ball leaves the first line; improvising under a press is how goals against happen.",
                basis(state, german));
    }

    private static Impact switchForecast(MatchState state, boolean german) {
        boolean named = state.model != null
                && (state.model.has("attack", "switchPlay") || state.model.has("attack", "overload"));
        boolean lowBlock = state.opponent != null && "lowBlock".equals(state.opponent.style);
        return impact(german, lowBlock || named ? Direction.HELPS_US : Direction.MIXED,
                Size.MODERATE, Uncertainty.MEDIUM,
                lowBlock
                        ? german ? "Ihr Block muss von Seite zu Seite schieben; die ferne "
                                        + "Seite ist, wo die Lücke aufgeht."
                                : "Their block has to slide side to side; the far side is where the gap opens."
                        : german ? "Bewegt ihre Formation, statt in sie hineinzulaufen; der "
                                        + "ferne Flügelspieler bekommt sein 1v1."
                                : "Moves their shape instead of running into it; the far winger gets the 1v1.",
                german ? "Langsame Seitenwechsel lassen sie sich neu sortieren; eine lose "
                                + "Diagonale ist ein Konter gegen uns."
                        : "Slow switches let them reset; a loose diagonal is a counter-attack against.",
                basis(state, german));
    }

    private static Impact restDefenceForecast(MatchState state, boolean german) {
        boolean covered = state.model != null && state.model.coverProvided();
        boolean counterOpp = state.opponent != null && "counter".equals(state.opponent.style);
        return impact(german, covered ? Direction.NEUTRAL : Direction.HELPS_US,
                covered ? Size.SMALL : Size.MODERATE, Uncertainty.LOW,
                covered
                        ? german ? "Dein Modell hält schon Absicherung hinter dem Ball; "
                                        + "das wiederholt es nur."
                                : "Your model already keeps cover behind the ball; this restates it."
                        : german ? "Spieler bleiben hinter dem Ball, wenn wir angreifen — "
                                        + "der Verlust hört auf, ein Konter zu sein"
                                        + (counterOpp ? ", gegen die Mannschaft, die genau auf "
                                                + "diesen Verlust wartet." : ".")
                                : "Players stay behind the ball when we attack — the loss stops being a break"
                                        + (counterOpp ? ", against the side waiting exactly for that loss." : "."),
                german ? "Ein Spieler weniger im Angriff; Flanken finden weniger Ziele."
                        : "One fewer player joining the attack; crosses find fewer targets.",
                basis(state, german));
    }

    private static Impact pushForecast(MatchState state, boolean german) {
        boolean covered = state.model != null && state.model.coverProvided();
        boolean late = state.minute >= 70;
        Direction dir = state.isTrailing() || (late && !state.isLeading())
                ? Direction.MIXED : Direction.HELPS_THEM;
        return impact(german, dir, Size.LARGE, Uncertainty.HIGH,
                german ? "Mehr Körper in ihrem Strafraum, mehr zweite Bälle, Ausgleich "
                                + "oder Sieg wird der Art nach wahrscheinlicher — nicht in "
                                + "Zahlen."
                        : "More bodies in their box, more second balls, the equaliser/winner becomes likelier in kind — not in number.",
                covered
                        ? german ? "Selbst mit Absicherung wächst der Raum dahinter; eine "
                                        + "Klärung kann es beenden."
                                : "Even with cover, the space behind grows; one clearance can end it."
                        : german ? "Keine Restverteidigung hinter dem Druck: Der Konter ist "
                                        + "der Preis, und er ist real."
                                : "No rest defence behind the push: the counter-attack is the price, and it is a real one.",
                basis(state, german));
    }

    private static Impact keepShapeForecast(MatchState state, boolean german) {
        boolean exposed = state.model != null && !state.model.coverProvided()
                && state.opponent != null && "counter".equals(state.opponent.style);
        return impact(german, exposed ? Direction.HELPS_THEM : Direction.NEUTRAL,
                Size.SMALL, Uncertainty.MEDIUM,
                german ? "Das Modell spielt weiter wie geschrieben; keine neuen "
                                + "Anweisungen, die man falsch hören kann."
                        : "The model keeps playing as written; no new instructions to mishear.",
                exposed
                        ? german ? "Was nicht funktioniert, funktioniert weiter nicht: Sie "
                                        + "warten auf den Verlust, und nichts hinter dem Ball "
                                        + "stoppt den Konter."
                                : "What is failing keeps failing: they wait for the loss and nothing behind the ball stops the break."
                        : german ? "Wenn sich das Spiel verändert hat, der Plan nicht — die "
                                        + "Anpassung des Gegners bleibt unbeantwortet."
                                : "If the game has changed, the plan has not — the opponent's adjustment stands unanswered.",
                basis(state, german));
    }

    /**
     * Substitution forecast: fresh legs vs rhythm loss, read from minute, fatigue
     * and subs left. The classic trade, stated before committing — never as a
     * percentage.
     */
    static Impact forSubstitution(MatchState state, int minute) {
        return forSubstitution(state, minute, false);
    }

    static Impact forSubstitution(MatchState state, int minute, boolean german) {
        if (state == null) {
            return impact(german, Direction.MIXED, Size.SMALL, Uncertainty.HIGH,
                    german ? "Frische Beine." : "Fresh legs.",
                    german ? "Rhythmusverlust." : "Rhythm loss.", noState(german));
        }
        if (state.subsUsed >= 5) {
            return impact(german, Direction.NEUTRAL, Size.SMALL, Uncertainty.LOW,
                    german ? "Nichts — es sind keine Wechsel mehr übrig."
                            : "Nothing — there are no substitutions left.",
                    german ? "Das zu wählen verbraucht die Entscheidung für eine Option, "
                                    + "die nicht passieren kann."
                            : "Picking this spends the decision on an option that cannot happen.",
                    basis(state, german));
        }
        boolean tired = state.fatigueFor >= 60;
        boolean early = minute < 45;
        boolean late = minute >= 75;
        Direction dir = tired && !early ? Direction.HELPS_US : Direction.MIXED;
        Size size = tired && late ? Size.MODERATE : Size.SMALL;
        String upside = tired
                ? german ? "Frische Beine stellen das Pressing und die Rückwärtsläufe "
                                + "wieder her, die der müde Spieler nicht mehr machen kann."
                        : "Fresh legs restore the press and the recovery runs the tired player can no longer make."
                : german ? "Ein frischer Spieler gegen müde Gegenspieler; ein neues Problem "
                                + "für ihren Außenverteidiger."
                        : "A fresh player against tired markers; a new problem for their full-back.";
        String cost = early
                ? german ? "Vor der Halbzeit liest es sich als Urteil über den Spieler und "
                                + "verbrennt einen Wechsel, den wir für eine Verletzung oder "
                                + "die Aufholjagd brauchen könnten."
                        : "Before half-time it reads as a verdict on the player and burns a change we may need for injury or the chase."
                : late
                        ? german ? "Rhythmusverlust ist real, aber jetzt klein; der größere "
                                        + "Preis ist, dass der letzte Wechsel weg ist, wenn "
                                        + "ein Krampf kommt."
                                : "Rhythm loss is real but small now; the bigger cost is the last change being gone if cramp hits."
                        : german ? "Rhythmusverlust: Der neue Spieler braucht Minuten, um die "
                                        + "Geschwindigkeit des Spiels zu finden, und "
                                        + "Partnerschaften setzen sich zurück."
                                : "Rhythm loss: the new player needs minutes to find the game's speed, and partnerships reset.";
        return impact(german, dir, size, Uncertainty.MEDIUM, upside, cost,
                basis(state, german));
    }

    // ---- Half-time team talk: tone + message ----

    /** One half-time talk: a tone and the one message it carries. Immutable. */
    static final class TalkChoice {
        final String id;
        final String tone;
        final String message;
        final String detail;

        TalkChoice(String id, String tone, String message, String detail) {
            this.id = id;
            this.tone = tone;
            this.message = message;
            this.detail = detail;
        }

        String label() {
            return tone + " — " + message;
        }
    }

    static final String TALK_CALM_FIX = "calm-one-fix";
    static final String TALK_DEMAND_INTENSITY = "demand-intensity";
    static final String TALK_TRUST_MODEL = "trust-model";
    static final String TALK_HONEST_PROBLEM = "honest-problem";

    /**
     * The four talks. Tone and message are one choice on purpose: a dressing room
     * hears one thing, and "calm" carrying three fixes is not calm. Composes with
     * the transform-matchday team-talk trainer (same four postures, there read
     * against the real 2018 final; here forecast against the simulated state).
     */
    static List<TalkChoice> talkChoices() {
        return talkChoices(false);
    }

    static List<TalkChoice> talkChoices(boolean german) {
        List<TalkChoice> out = new ArrayList<>();
        if (german) {
            out.add(new TalkChoice(TALK_CALM_FIX, "Ruhig", "eine klare Korrektur",
                    "Die Temperatur senken, die eine Anpassung benennen, sie "
                            + "hinausschicken, die sie kennen."));
            out.add(new TalkChoice(TALK_DEMAND_INTENSITY, "Fordernd",
                    "die Intensität erhöhen",
                    "Die Zweikämpfe und die Abstände einfordern; die zweite Halbzeit "
                            + "beginnt in unserem Tempo oder gar nicht."));
            out.add(new TalkChoice(TALK_TRUST_MODEL, "Vertrauend",
                    "schützen, was funktioniert",
                    "Benennen, was gehalten hat, nichts Strukturelles ändern, den "
                            + "Glauben an den Plan behalten."));
            out.add(new TalkChoice(TALK_HONEST_PROBLEM, "Ehrlich",
                    "das Problem klar benennen",
                    "In klaren Worten sagen, was nicht funktioniert und wem die "
                            + "Korrektur gehört — kein Verstecken, kein Schuldtheater."));
            return Collections.unmodifiableList(out);
        }
        out.add(new TalkChoice(TALK_CALM_FIX, "Calm", "one clear fix",
                "Lower the temperature, name the single adjustment, send them out knowing it."));
        out.add(new TalkChoice(TALK_DEMAND_INTENSITY, "Demanding", "raise the intensity",
                "Challenge the duels and the distances; the second half starts at our tempo or not at all."));
        out.add(new TalkChoice(TALK_TRUST_MODEL, "Trusting", "protect what is working",
                "Name what held, change nothing structural, keep belief in the plan."));
        out.add(new TalkChoice(TALK_HONEST_PROBLEM, "Honest", "name the problem plainly",
                "Say what is failing in plain words and who owns fixing it — no hiding, no blame theatre."));
        return Collections.unmodifiableList(out);
    }

    static TalkChoice talkById(String id) {
        return talkById(id, false);
    }

    static TalkChoice talkById(String id, boolean german) {
        for (TalkChoice t : talkChoices(german)) if (t.id.equals(id)) return t;
        return null;
    }

    /** Predicted dressing-room effect of a talk, read from score, momentum and fatigue. */
    static Impact forTalk(MatchState state, TalkChoice talk) {
        return forTalk(state, talk, false);
    }

    static Impact forTalk(MatchState state, TalkChoice talk, boolean german) {
        if (state == null || talk == null) {
            return impact(german, Direction.MIXED, Size.SMALL, Uncertainty.HIGH,
                    german ? "Eine klare Botschaft kommt besser an als drei."
                            : "A clear message lands better than three.",
                    german ? "Der falsche Ton schließt Ohren."
                            : "The wrong tone closes ears.",
                    noState(german));
        }
        boolean trailing = state.isTrailing();
        boolean leading = state.isLeading();
        boolean rattled = state.momentum <= -2;
        boolean tired = state.fatigueFor >= 60;
        switch (talk.id) {
            case TALK_CALM_FIX:
                return impact(german, rattled || trailing ? Direction.HELPS_US : Direction.MIXED,
                        Size.MODERATE, Uncertainty.MEDIUM,
                        rattled
                                ? german ? "Eine verunsicherte Kabine hört eine Korrektur; "
                                                + "eine Liste hört sie nicht. Ruhe stellt "
                                                + "zuerst die Abstände wieder her."
                                        : "A rattled room hears one fix; it does not hear a list. Calm restores the distances first."
                                : german ? "Eine klare Anpassung, von allen verstanden, "
                                                + "schlägt drei halb gehörte."
                                        : "One clear adjustment, understood by everyone, beats three half-heard ones.",
                        leading && !rattled
                                ? german ? "Ruhe kann sich als zufrieden lesen; die ersten "
                                                + "zehn Minuten können wegdriften."
                                        : "Calm can read as satisfied; the first ten minutes may drift."
                                : german ? "Wenn das Problem der Einsatz ist, lässt Ruhe ihn "
                                                + "vom Haken."
                                        : "If the problem is effort, calm lets it off the hook.",
                        basis(state, german));
            case TALK_DEMAND_INTENSITY:
                return impact(german, tired ? Direction.MIXED : Direction.HELPS_US,
                        Size.MODERATE, Uncertainty.MEDIUM,
                        german ? "Zweikämpfe und zweite Bälle werden schärfer; der "
                                        + "Wiederbeginn wird in unserem Tempo gespielt."
                                : "Duels and second balls sharpen; the restart is played at our tempo.",
                        tired
                                ? german ? "Intensität von schweren Beinen zu fordern kauft "
                                                + "zehn laute Minuten und eine flache letzte "
                                                + "halbe Stunde."
                                        : "Demanding intensity from heavy legs buys ten loud minutes and a flat final half-hour."
                                : german ? "Fordern ohne Korrektur ist Lärm; Spieler laufen "
                                                + "härter gegen dieselbe Wand."
                                        : "Demand without a fix is noise; players run harder into the same wall.",
                        basis(state, german));
            case TALK_TRUST_MODEL:
                return impact(german, leading ? Direction.HELPS_US
                                : trailing ? Direction.HELPS_THEM : Direction.MIXED,
                        Size.SMALL, Uncertainty.MEDIUM,
                        leading
                                ? german ? "Glaube schützt die Führung besser als Angst; der "
                                                + "Plan, der uns hierher gebracht hat, läuft "
                                                + "weiter."
                                        : "Belief protects the lead better than fear does; the plan that got us here keeps running."
                                : german ? "Kontinuität: Partnerschaften und Automatismen "
                                                + "überstehen die Pause intakt."
                                        : "Continuity: partnerships and automatisms survive the break intact.",
                        trailing
                                ? german ? "Einem Plan zu vertrauen, der verliert, liest sich "
                                                + "als keine Antwort zu haben; der Glaube "
                                                + "schwindet."
                                        : "Trusting a plan that is losing reads as having no answer; belief drains."
                                : german ? "Was der Gegner angepasst hat, bleibt unbeantwortet."
                                        : "What the opponent adjusted stays unanswered.",
                        basis(state, german));
            case TALK_HONEST_PROBLEM:
            default:
                return impact(german, trailing || rattled ? Direction.HELPS_US : Direction.MIXED,
                        Size.MODERATE, Uncertainty.HIGH,
                        german ? "Das Scheitern klar zu benennen gibt der Korrektur einen "
                                        + "Besitzer; Kabinen respektieren es, nicht belogen "
                                        + "zu werden."
                                : "Naming the failure plainly gives the fix an owner; dressing rooms respect not being lied to.",
                        german ? "Ehrlichkeit wird zu Schuld, wenn sie Menschen statt das "
                                        + "Problem benennt — Ohren schließen sich für die "
                                        + "Korrektur, die folgt."
                                : "Honesty curdles into blame if it names people instead of the problem — ears close for the fix that follows.",
                        basis(state, german));
        }
    }

    // ---- Set-piece routines ----

    /** One routine choice: delivery (SetPieceRoutine vocabulary) + target + logic. */
    static final class RoutineChoice {
        final String delivery;
        final String target;
        final String logic;
        final boolean german;

        RoutineChoice(String delivery, String target, String logic) {
            this(delivery, target, logic, false);
        }

        RoutineChoice(String delivery, String target, String logic, boolean german) {
            this.delivery = delivery;
            this.target = target;
            this.logic = logic;
            this.german = german;
        }

        String label() {
            return SetPieceRoutine.deliveryLabel(delivery, german) + " — " + target;
        }
    }

    /** The routine menu: SetPieceRoutine's four deliveries, each with a named target. */
    static List<RoutineChoice> routineChoices() {
        return routineChoices(false);
    }

    static List<RoutineChoice> routineChoices(boolean german) {
        List<RoutineChoice> out = new ArrayList<>();
        if (german) {
            out.add(new RoutineChoice("near-post",
                    "erster Läufer greift die Verlängerung an",
                    "Schlägt eine zonale erste Linie zum Ball; die Verlängerung macht "
                            + "den langen Pfosten zur Einschusszone.", true));
            out.add(new RoutineChoice("far-post",
                    "größter Kopfballspieler isoliert gegen ihren kleinsten Gegenspieler",
                    "Die ferne Seite überladen, den Torwart abschirmen, das Mismatch "
                            + "angreifen.", true));
            out.add(new RoutineChoice("edge-of-box",
                    "Schütze für den zweiten Ball, Restverteidigung dahinter gesetzt",
                    "Ihre Klärung fällt zu unserem besten Schützen eines bewegten "
                            + "Balls; die Absicherung bleibt zu Hause.", true));
            out.add(new RoutineChoice("short",
                    "Zwei-gegen-eins an der Ecke, Flanke aus besserem Winkel",
                    "Zieht zwei Verteidiger aus dem Strafraum und verändert den "
                            + "Flankenwinkel, auf den sie sich eingestellt haben.", true));
            return Collections.unmodifiableList(out);
        }
        out.add(new RoutineChoice("near-post", "first runner attacks the flick-on",
                "Beats a zonal first line to the ball; the flick makes the far post a tap-in zone."));
        out.add(new RoutineChoice("far-post", "tallest header isolated on their smallest marker",
                "Overload the far side, screen the keeper, attack the mismatch."));
        out.add(new RoutineChoice("edge-of-box", "second-ball shooter, rest defence set behind",
                "Their clearance drops to our best striker of a moving ball; cover stays home."));
        out.add(new RoutineChoice("short", "two-v-one at the corner, cross from a better angle",
                "Drags two defenders out of the box and changes the crossing angle they set for."));
        return Collections.unmodifiableList(out);
    }

    /** Predicted impact of a routine, including what it leaves behind us. */
    static Impact forRoutine(MatchState state, RoutineChoice routine) {
        return forRoutine(state, routine, routine != null && routine.german);
    }

    static Impact forRoutine(MatchState state, RoutineChoice routine, boolean german) {
        if (routine == null) {
            return impact(german, Direction.MIXED, Size.SMALL, Uncertainty.HIGH,
                    german ? "Eine einstudierte Routine schlägt eine improvisierte "
                                    + "Hereingabe."
                            : "A rehearsed routine beats an improvised delivery.",
                    german ? "Eine nicht einstudierte ist improvisiert mit zusätzlichen "
                                    + "Schritten."
                            : "An unrehearsed one is improvised with extra steps.",
                    german ? "keine Routine gewählt" : "no routine picked");
        }
        boolean hasRoutine = state != null && state.model != null
                && !state.model.principles.get("setPiece").isEmpty();
        boolean covered = state != null && state.model != null && state.model.coverProvided();
        String cost;
        switch (routine.delivery) {
            case "near-post":
                cost = german ? "Wenn der erste Kontakt ihrer ist, leert sich die "
                                + "Verlängerungszone und der Konter startet zentral."
                        : "If the first contact is theirs, the flick zone empties and the counter starts centrally.";
                break;
            case "far-post":
                cost = german ? "Körper auf der fernen Seite gebunden; eine geköpfte "
                                + "Klärung ist ein Konter über unsere leere Seite"
                                + (covered ? ", abgefedert durch die Absicherung hinter "
                                        + "dem Ball."
                                        : " — und nichts bleibt zu Hause, um ihn zu stoppen.")
                        : "Bodies committed far side; a headed clearance is a break down our empty flank"
                                + (covered ? ", softened by the cover behind the ball." : " — and nothing stays home to stop it.");
                break;
            case "short":
                cost = german ? "Langsamster Weg zum Tor; eine schlechte Berührung an der "
                                + "Eckfahne verschwendet die Standardsituation komplett."
                        : "Slowest route to goal; a poor touch at the corner flag wastes the set piece entirely.";
                break;
            case "edge-of-box":
            default:
                cost = german ? "Braucht, dass die Klärung wirklich dorthin fällt; ein "
                                + "Torwart, der sie fängt, beendet die Routine."
                        : "Needs the clearance to actually drop there; a keeper who claims ends the routine.";
                break;
        }
        return impact(german, hasRoutine ? Direction.HELPS_US : Direction.MIXED,
                Size.SMALL, Uncertainty.HIGH,
                routine.logic + (hasRoutine
                        ? german ? " Dein Modell trägt ein Standardsituations-Prinzip, "
                                        + "also sind die Läufe einstudiert."
                                : " Your model carries a set-piece principle, so the runs are rehearsed."
                        : german ? " Dein Modell benennt keine Standardsituations-Routine, "
                                        + "also ist das jetzt entworfen, nicht einstudiert — "
                                        + "die Ausführung ist die Unsicherheit."
                                : " Your model names no set-piece routine, so this is designed now, not rehearsed — execution is the uncertainty."),
                cost, state == null ? noState(german) : basis(state, german));
    }

    // ---- Assistant-coach prompt (GUIDED stage) ----

    /**
     * The assistant coach's prompt for a moment: the one question that makes the
     * learner read the situation before the options. A question, never the answer.
     */
    static String assistantPrompt(MatchState state, SimMoment moment) {
        return assistantPrompt(state, moment, false);
    }

    static String assistantPrompt(MatchState state, SimMoment moment, boolean german) {
        if (moment == null) {
            return german ? "Was verlangt das Spiel gerade — und was wird es kosten?"
                    : "What is the game asking for right now — and what will it cost?";
        }
        switch (moment.kind == null ? "" : moment.kind) {
            case SimMoment.KIND_KICK_OFF:
                return german ? "Co-Trainer: vor dem Ansatz — was gibt uns ihre "
                                + "Formation, und was nimmt sie weg?"
                        : "Assistant coach: before the approach — what does their shape give us, and what does it take away?";
            case SimMoment.KIND_ADJUSTMENT:
                return german ? "Co-Trainer: Sie haben sich angepasst. Was genau hat "
                                + "sich verändert, und welches unserer Prinzipien "
                                + "antwortet darauf?"
                        : "Assistant coach: they have adjusted. What exactly changed, and which of our principles answers it?";
            case SimMoment.KIND_HALF_TIME:
                return german ? "Co-Trainer: eine Botschaft, eine Korrektur. Was ist die "
                                + "eine Sache, die die zweite Halbzeit anders machen muss "
                                + "— und welcher Ton lässt die Kabine es hören?"
                        : "Assistant coach: one message, one fix. What is the single thing the second half must do differently — and what tone makes the room hear it?";
            case SimMoment.KIND_RED_CARD:
                return german ? "Co-Trainer: Lies die Beine vor der Taktik. Was kann "
                                + "diese Mannschaft ehrlich noch dreißig Minuten tun?"
                        : "Assistant coach: read the legs before the tactics. What can this team still honestly do for thirty minutes?";
            case SimMoment.KIND_CHASE:
                return german ? "Co-Trainer: Jagen heißt Risiko ausgeben. Wo geben wir "
                                + "es aus, und was bleibt hinten, um den Konter zu "
                                + "absichern?"
                        : "Assistant coach: chasing means spending risk. Where do we spend it, and what stays behind to cover the counter?";
            case SimMoment.KIND_PROTECT:
                return german ? "Co-Trainer: Eine Führung zu schützen ist eine "
                                + "Entscheidung, kein Rückzug. Womit bleiben wir "
                                + "gefährlich, damit sie nicht in unserer Hälfte "
                                + "campieren können?"
                        : "Assistant coach: protecting a lead is a decision, not a retreat. What do we keep threatening so they cannot camp in our half?";
            default:
                return german ? "Co-Trainer: Was verlangt das Spiel gerade — und was "
                                + "wird es kosten, darauf zu antworten?"
                        : "Assistant coach: what is the game asking for right now — and what will answering it cost?";
        }
    }

    /**
     * The worked-example half-time (GUIDED stage): a complete, narrated example of
     * reading a half-time and defending one adjustment, shown before the learner's
     * own first half-time. Hypothetical and labelled as such — it teaches the
     * shape of the reasoning, not a real match.
     */
    static String workedExampleHalfTime() {
        return workedExampleHalfTime(false);
    }

    static String workedExampleHalfTime(boolean german) {
        if (german) {
            return "Musterbeispiel (hypothetisch — die Form der Begründung, kein "
                    + "echtes Spiel)\n"
                    + "Situation: 1–1 zur Halbzeit. Ihr Konter ist zweimal durch den "
                    + "Raum gelaufen, den unser linker Außenverteidiger lässt; unser "
                    + "Pressing gewinnt den Ball, aber die Restverteidigung sind zwei "
                    + "Spieler und eine Hoffnung.\n"
                    + "Lesart: Das Problem ist nicht der Einsatz, es ist die "
                    + "Absicherung. Mehr Intensität zu fordern würde die "
                    + "Offenlegung schlimmer machen.\n"
                    + "Ansprache: ruhig, eine klare Korrektur — \u201EWir sind mit dem "
                    + "Ball in Ordnung. Wenn wir ihn verlieren, rückt der ferne "
                    + "Außenverteidiger ein. Das ist die einzige Änderung.\u201C\n"
                    + "Anpassung: Restverteidigung hinzufügen. Vorausgesagte Wirkung "
                    + "vor dem Festlegen: mittlerer Ausschlag zu unseren Gunsten, "
                    + "geringe Unsicherheit — der Konter hört auf, ein Konter zu "
                    + "sein. Preis: ein Spieler weniger im Strafraum, wenn wir "
                    + "flanken.\n"
                    + "Verteidigung in einer Zeile: \u201EIch tausche ein Flankenziel "
                    + "dagegen, nicht den Konter zu kassieren, der uns schon zweimal "
                    + "wehgetan hat.\u201C\n"
                    + "Dann leg dich fest — und beurteile die Entscheidung danach an "
                    + "der Lesart, nicht daran, ob der nächste Abpraller reinging.";
        }
        return "Worked example (hypothetical — the shape of the reasoning, not a real match)\n"
                + "Situation: 1–1 at half-time. Their counter-attack has twice run through the "
                + "space our left-back leaves; our press is winning the ball but the rest "
                + "defence is two players and a hope.\n"
                + "Read: the problem is not effort, it is cover. Demanding more intensity "
                + "would make the exposure worse.\n"
                + "Talk: calm, one clear fix — \"We are fine with the ball. When we lose it, "
                + "the far full-back tucks in. That is the only change.\"\n"
                + "Adjustment: add rest defence. Predicted impact before committing: moderate "
                + "swing our way, low uncertainty — the break stops being a break. Cost: one "
                + "fewer player in the box when we cross.\n"
                + "Defence in one line: \"I am trading a cross target for not conceding the "
                + "counter that has already hurt us twice.\"\n"
                + "Then commit — and judge the call afterwards by the read, not by whether "
                + "the next bounce went in.";
    }

    /** State facts every forecast cites: score, momentum, fatigue, subs, opponent. */
    static String basis(MatchState state) {
        return basis(state, false);
    }

    static String basis(MatchState state, boolean german) {
        if (state == null) return noState(german);
        String opp = state.opponent == null ? (german ? "Gegner" : "opponent")
                : state.opponent.name + " (" + state.opponent.style + ")";
        if (german) {
            return state.minute + "', " + state.goalsFor + "–" + state.goalsAgainst
                    + ", Momentum " + (state.momentum > 0 ? "+" : "") + state.momentum
                    + ", Müdigkeit " + state.fatigueFor + " gegen " + state.fatigueAgainst
                    + ", Wechsel " + state.subsUsed + "/5, gegen " + opp
                    + (state.downToTen ? ", zu zehnt" : "");
        }
        return state.minute + "', " + state.goalsFor + "–" + state.goalsAgainst
                + ", momentum " + (state.momentum > 0 ? "+" : "") + state.momentum
                + ", fatigue " + state.fatigueFor + " vs " + state.fatigueAgainst
                + ", subs " + state.subsUsed + "/5, vs " + opp
                + (state.downToTen ? ", down to ten" : "");
    }
}
