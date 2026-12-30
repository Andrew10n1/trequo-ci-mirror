package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Opponent identities for the Match Simulator (Lane S3, 12 Dec 2026).
 *
 * <p>An identity is the tactical signature behind an {@link OpponentProfile}: shape with
 * and without the ball, pressing height and triggers, build-up routes, how chances are
 * created, set-piece threat, and how the side behaves in each game state. Each identity
 * teaches a different problem to solve — that problem is stated in {@link #problemToSolve}
 * and is what the guided brief, the debrief rubric and Coach K all refer back to.
 *
 * <p>Honest modelling: the four identities are <b>archetypes</b>, labelled as such wherever
 * they are shown. They are not scouting reports on real teams and predict nothing. The two
 * StatsBomb-derived profiles (France / Croatia, 2018 final) map onto the archetype their
 * sampled data was read as (counter / possession); the mapping is stated, not hidden, and
 * the profile's own source note stays the authority on where its numbers came from.
 *
 * <p>Boundary: Lane S1 owns engine realism/calibration. This class is policy and teaching
 * content only — it consumes profile/engine state and never rewrites engine internals.
 *
 * <p>Pure Java, no Android imports.
 */
public final class OpponentIdentity {

    public static final String KEY_HIGH_PRESS = "highPress";
    public static final String KEY_DEEP_BLOCK = "deepBlock";
    public static final String KEY_POSSESSION = "possession";
    public static final String KEY_COUNTER = "directCounter";

    /** Engine/GameLab opponent key this identity corresponds to (OPP_KEYS vocabulary). */
    public final String key;
    public final String name;
    /** The one problem this identity sets the coach. The lesson of the fixture. */
    public final String problemToSolve;
    public final String shapeWithBall;
    public final String shapeWithoutBall;
    /** Pressing height 0 (own box) .. 1 (opponent box). Declared, never secretly changed. */
    public final double pressingHeight;
    public final String[] pressingTriggers;
    public final String[] buildUpRoutes;
    public final String chanceCreation;
    /** Set-piece threat 0..1 plus the plain-words reason. */
    public final double setPieceThreat;
    public final String setPieceNote;
    public final String whenLeading;
    public final String whenLevel;
    public final String whenTrailing;
    /** GameLab action this identity is vulnerable to (OPP_WEAKNESS vocabulary). */
    public final String weaknessAction;
    /** Sim option ids that count as reading/answering this identity (rubric input). */
    public final String[] counterOptions;
    /** Assistant-coach prompts for the GUIDED stage. Questions, not answers. */
    public final String[] assistantPrompts;
    /** One worked example: a coach reading this identity well, step by step. */
    public final String workedExample;
    /** Pitch-diagram line positions, opponent defending the left goal, x 0..100. */
    public final int[] lineXs;
    /** Where their press engages on the same 0..100 pitch (for the diagram). */
    public final int pressLineX;

    // German twins of the authored content above (german-engine4b). The English
    // fields stay the authored source and the no-language defaults; callers that
    // render in German use the boolean accessors below. Ids, numbers, shapes'
    // digits and every claim are identical in both languages.
    private String nameDe;
    private String problemToSolveDe;
    private String shapeWithBallDe;
    private String shapeWithoutBallDe;
    private String[] pressingTriggersDe;
    private String[] buildUpRoutesDe;
    private String chanceCreationDe;
    private String setPieceNoteDe;
    private String whenLeadingDe;
    private String whenLevelDe;
    private String whenTrailingDe;
    private String[] assistantPromptsDe;
    private String workedExampleDe;

    private OpponentIdentity withGerman(String nameDe, String problemToSolveDe,
                                        String shapeWithBallDe, String shapeWithoutBallDe,
                                        String[] pressingTriggersDe, String[] buildUpRoutesDe,
                                        String chanceCreationDe, String setPieceNoteDe,
                                        String whenLeadingDe, String whenLevelDe,
                                        String whenTrailingDe, String[] assistantPromptsDe,
                                        String workedExampleDe) {
        this.nameDe = nameDe;
        this.problemToSolveDe = problemToSolveDe;
        this.shapeWithBallDe = shapeWithBallDe;
        this.shapeWithoutBallDe = shapeWithoutBallDe;
        this.pressingTriggersDe = pressingTriggersDe.clone();
        this.buildUpRoutesDe = buildUpRoutesDe.clone();
        this.chanceCreationDe = chanceCreationDe;
        this.setPieceNoteDe = setPieceNoteDe;
        this.whenLeadingDe = whenLeadingDe;
        this.whenLevelDe = whenLevelDe;
        this.whenTrailingDe = whenTrailingDe;
        this.assistantPromptsDe = assistantPromptsDe.clone();
        this.workedExampleDe = workedExampleDe;
        return this;
    }

    public String name(boolean german) { return german ? nameDe : name; }
    public String problemToSolve(boolean german) {
        return german ? problemToSolveDe : problemToSolve;
    }
    public String shapeWithBall(boolean german) {
        return german ? shapeWithBallDe : shapeWithBall;
    }
    public String shapeWithoutBall(boolean german) {
        return german ? shapeWithoutBallDe : shapeWithoutBall;
    }
    public String[] pressingTriggers(boolean german) {
        return (german ? pressingTriggersDe : pressingTriggers).clone();
    }
    public String[] buildUpRoutes(boolean german) {
        return (german ? buildUpRoutesDe : buildUpRoutes).clone();
    }
    public String chanceCreation(boolean german) {
        return german ? chanceCreationDe : chanceCreation;
    }
    public String setPieceNote(boolean german) {
        return german ? setPieceNoteDe : setPieceNote;
    }
    public String whenLeading(boolean german) {
        return german ? whenLeadingDe : whenLeading;
    }
    public String whenLevel(boolean german) { return german ? whenLevelDe : whenLevel; }
    public String whenTrailing(boolean german) {
        return german ? whenTrailingDe : whenTrailing;
    }
    public String[] assistantPrompts(boolean german) {
        return (german ? assistantPromptsDe : assistantPrompts).clone();
    }
    public String workedExample(boolean german) {
        return german ? workedExampleDe : workedExample;
    }

    private OpponentIdentity(String key, String name, String problemToSolve,
                             String shapeWithBall, String shapeWithoutBall,
                             double pressingHeight, String[] pressingTriggers,
                             String[] buildUpRoutes, String chanceCreation,
                             double setPieceThreat, String setPieceNote,
                             String whenLeading, String whenLevel, String whenTrailing,
                             String weaknessAction, String[] counterOptions,
                             String[] assistantPrompts, String workedExample,
                             int[] lineXs, int pressLineX) {
        this.key = key;
        this.name = name;
        this.problemToSolve = problemToSolve;
        this.shapeWithBall = shapeWithBall;
        this.shapeWithoutBall = shapeWithoutBall;
        this.pressingHeight = Math.max(0.0, Math.min(1.0, pressingHeight));
        this.pressingTriggers = pressingTriggers.clone();
        this.buildUpRoutes = buildUpRoutes.clone();
        this.chanceCreation = chanceCreation;
        this.setPieceThreat = Math.max(0.0, Math.min(1.0, setPieceThreat));
        this.setPieceNote = setPieceNote;
        this.whenLeading = whenLeading;
        this.whenLevel = whenLevel;
        this.whenTrailing = whenTrailing;
        this.weaknessAction = weaknessAction;
        this.counterOptions = counterOptions.clone();
        this.assistantPrompts = assistantPrompts.clone();
        this.workedExample = workedExample;
        this.lineXs = lineXs.clone();
        this.pressLineX = pressLineX;
    }

    private static final List<OpponentIdentity> ALL = buildAll();

    public static List<OpponentIdentity> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static OpponentIdentity byKey(String key) {
        if (key != null) for (OpponentIdentity i : ALL) if (i.key.equals(key)) return i;
        return ALL.get(0);
    }

    /**
     * The identity behind a profile. Handles every vocabulary already in the repo:
     * profile ids ("high-press", "low-block", "counter", "possession",
     * "france-2018-final", "croatia-2018-final"), GameLab keys ("highPress", "lowBlock",
     * "counter", "possession") and display styles ("High press", "Low block",
     * "Counter-attack", "Possession"). Unknown input reads as the high-press archetype,
     * matching the engine fallback — callers that must not guess check the profile first.
     */
    public static OpponentIdentity forProfile(OpponentProfile p) {
        if (p == null) return byKey(KEY_HIGH_PRESS);
        String id = p.id == null ? "" : p.id;
        String style = p.style == null ? "" : p.style;
        if (id.contains("france")) return byKey(KEY_COUNTER);
        if (id.contains("croatia")) return byKey(KEY_POSSESSION);
        if (id.equals("high-press") || style.equals(KEY_HIGH_PRESS) || style.equals("High press")) {
            return byKey(KEY_HIGH_PRESS);
        }
        if (id.equals("low-block") || style.equals("lowBlock") || style.equals("Low block")) {
            return byKey(KEY_DEEP_BLOCK);
        }
        if (id.equals("counter") || style.equals("counter") || style.equals("Counter-attack")) {
            return byKey(KEY_COUNTER);
        }
        if (id.equals("possession") || style.equals(KEY_POSSESSION) || style.equals("Possession")) {
            return byKey(KEY_POSSESSION);
        }
        return byKey(KEY_HIGH_PRESS);
    }

    /** True when this profile is a StatsBomb sample read as an archetype (say so in UI). */
    public static boolean isSampleReadAsArchetype(OpponentProfile p) {
        return p != null && p.isStatsBomb();
    }

    public boolean isCounterOption(String optionId) {
        if (optionId == null) return false;
        for (String o : counterOptions) if (o.equals(optionId)) return true;
        return false;
    }

    /** Assistant-coach prompt for a minute (rotates; GUIDED stage only). */
    public String promptForMinute(int minute) {
        return promptForMinute(minute, false);
    }

    /** German twin of {@link #promptForMinute(int)}; same rotation, same prompt. */
    public String promptForMinute(int minute, boolean german) {
        String[] prompts = assistantPrompts(german);
        int idx = Math.abs(minute / 15) % prompts.length;
        return prompts[idx];
    }

    /**
     * Predicted-impact hint for a chosen option against this identity (GUIDED stage, and
     * on demand while fading). A declared expectation from the archetype's rules — what
     * this kind of opponent usually does next — never a prediction about a real team.
     */
    public String predictedImpact(String optionId) {
        return predictedImpact(optionId, false);
    }

    /** German twin of {@link #predictedImpact(String)}; same declared expectation. */
    public String predictedImpact(String optionId, boolean german) {
        if (optionId == null) return "";
        if (german) return predictedImpactDe(optionId);
        switch (optionId) {
            case "press-high":
            case "counter-press":
                return KEY_POSSESSION.equals(key)
                        ? "Expect them to play around the first jump and find the free man behind it. "
                                + "Press on a trigger, not on hope."
                        : "Expect them to go direct over the press once they have seen it twice. "
                                + "Your rest defence is the price of pressing.";
            case "drop-deep":
            case "protect-lead":
                return "Expect their full-backs to push on and pin you in. Deep is safe only "
                        + "if you still have an out-ball.";
            case "switch-play":
                return KEY_DEEP_BLOCK.equals(key)
                        ? "This is the crack in a deep block: move them side to side faster than "
                                + "they can shuffle. Expect them to double up on your strong side."
                        : "Expect them to shift across and double up on the flank you keep using. "
                                + "The far side is where the space moves to.";
            case "go-long":
                return KEY_HIGH_PRESS.equals(key)
                        ? "This bypasses their press — and teaches them to drop their line and "
                                + "screen the second ball. Win the knockdown, not just the header."
                        : "Direct balls give their centre-backs the duel they want. The second ball "
                                + "decides whether this was a plan or a clearance.";
            case "play-through":
                return KEY_HIGH_PRESS.equals(key)
                        ? "Playing through a man-oriented press finds the free man — until they lock "
                                + "your pivot. Have the second route ready."
                        : "Playing through invites their midfield to step onto your pivot. "
                                + "Third-man runs, not straight lines.";
            case "hold-possession":
                return KEY_POSSESSION.equals(key)
                        ? "Keeping the ball starves them of theirs — expect a pressing trap on the "
                                + "touchline once they read the pattern."
                        : "Possession lowers the temperature. Against this identity it also invites "
                                + "them to set their shape — circulate with a purpose.";
            case "add-rest-defence":
                return KEY_COUNTER.equals(key)
                        ? "This is the direct answer to a counter team. Expect them to attack the "
                                + "wide channels instead of the middle you just closed."
                        : "Cover behind the ball buys your press its freedom. It costs you one "
                                + "player in the attack — know what you traded.";
            case "push-for-goal":
                return "Committing forward opens the space behind you. Against this identity, "
                        + "that space is exactly what they are waiting for.";
            default:
                return "Watch what they change after this — their adjustment tells you what "
                        + "they think your plan is.";
        }
    }

    private String predictedImpactDe(String optionId) {
        switch (optionId) {
            case "press-high":
            case "counter-press":
                return KEY_POSSESSION.equals(key)
                        ? "Rechne damit, dass sie um den ersten Sprung herumspielen und den "
                                + "freien Mann dahinter finden. Presse auf einen "
                                + "Pressing-Auslöser, nicht auf Hoffnung."
                        : "Rechne damit, dass sie direkt über das Pressing spielen, sobald "
                                + "sie es zweimal gesehen haben. Deine Restverteidigung ist "
                                + "der Preis des Pressens.";
            case "drop-deep":
            case "protect-lead":
                return "Rechne damit, dass ihre Außenverteidiger vorrücken und dich "
                        + "einschnüren. Tief ist nur sicher, wenn du noch eine "
                        + "Anspielstation hast.";
            case "switch-play":
                return KEY_DEEP_BLOCK.equals(key)
                        ? "Das ist der Riss in einem tiefen Block: Bewege sie schneller von "
                                + "Seite zu Seite, als sie verschieben können. Rechne damit, "
                                + "dass sie deine starke Seite doppelt besetzen."
                        : "Rechne damit, dass sie herüberschieben und die Seite doppelt "
                                + "besetzen, die du immer nutzt. Die ferne Seite ist, wohin "
                                + "der Raum wandert.";
            case "go-long":
                return KEY_HIGH_PRESS.equals(key)
                        ? "Das umgeht ihr Pressing — und lehrt sie, ihre Linie fallen zu "
                                + "lassen und den zweiten Ball abzuschirmen. Gewinne die "
                                + "Verlängerung, nicht nur das Kopfballduell."
                        : "Direkte Bälle geben ihren Innenverteidigern das Duell, das sie "
                                + "wollen. Der zweite Ball entscheidet, ob das ein Plan oder "
                                + "ein Befreiungsschlag war.";
            case "play-through":
                return KEY_HIGH_PRESS.equals(key)
                        ? "Durch ein mannorientiertes Pressing zu spielen findet den freien "
                                + "Mann — bis sie deinen Sechser binden. Halte den zweiten "
                                + "Weg bereit."
                        : "Durchspielen lädt ihr Mittelfeld ein, auf deinen Sechser zu "
                                + "treten. Läufe des dritten Mannes, keine geraden Linien.";
            case "hold-possession":
                return KEY_POSSESSION.equals(key)
                        ? "Den Ball zu behalten hungert sie aus — rechne mit einer "
                                + "Pressingfalle an der Seitenlinie, sobald sie das Muster "
                                + "lesen."
                        : "Ballbesitz senkt die Temperatur. Gegen diese Identität lädt er "
                                + "sie auch ein, ihre Ordnung zu setzen — zirkuliere mit "
                                + "Absicht.";
            case "add-rest-defence":
                return KEY_COUNTER.equals(key)
                        ? "Das ist die direkte Antwort auf eine Kontermannschaft. Rechne "
                                + "damit, dass sie stattdessen die breiten Halbräume angreifen "
                                + "statt der Mitte, die du gerade geschlossen hast."
                        : "Sicherung hinter dem Ball kauft deinem Pressing seine Freiheit. "
                                + "Sie kostet dich einen Spieler im Angriff — wisse, was du "
                                + "getauscht hast.";
            case "push-for-goal":
                return "Nach vorne zu binden öffnet den Raum hinter dir. Gegen diese "
                        + "Identität ist genau dieser Raum das, worauf sie warten.";
            default:
                return "Beobachte, was sie danach ändern — ihre Anpassung verrät dir, "
                        + "was sie für deinen Plan halten.";
        }
    }

    private static List<OpponentIdentity> buildAll() {
        List<OpponentIdentity> out = new ArrayList<>();

        out.add(new OpponentIdentity(
                KEY_HIGH_PRESS, "High-pressing team",
                "Find the free man against a man-oriented press — or bypass it with a plan for the second ball.",
                "4-3-3, full-backs high, pivot between the centre-backs",
                "4-3-3 man-oriented: front three lock your back line, midfield jumps man to man",
                0.85,
                new String[]{"Back pass to a centre-back", "Poor first touch", "Ball to a full-back facing his own goal", "Keeper holds the ball"},
                new String[]{"Short through the pivot when the press is beaten", "Direct to the striker when it is not", "Wide to the full-back, then inside"},
                "Regains in your half, then two passes to a shot. Their best chances start as your build-up mistakes.",
                0.55, "Corners attacked with numbers; the press wins the corners in the first place.",
                "Press drops five metres, protects the middle, still jumps on the back pass.",
                "Full man-oriented press from the first goal kick.",
                "Press becomes a chase: extra forward, line on halfway, space behind them grows.",
                "longBall",
                new String[]{"go-long", "play-through", "switch-play"},
                new String[]{
                        "They press man-oriented — where is the free man?",
                        "Their winger is locked on your full-back. Who drops to make the extra number?",
                        "If you go long, who is set for the second ball — or is it just a clearance?",
                        "They have seen your build-up twice. What is the second route out?"},
                "Worked example: their front three lock both centre-backs and the pivot. "
                        + "The keeper steps up as the free man, the pivot drops between the "
                        + "centre-backs, and the first pass goes wide to the full-back they "
                        + "cannot reach without breaking the lock. Two passes later the ball is "
                        + "past the press with their midfield facing its own goal. The lesson is "
                        + "not 'play out at all costs' — it is counting the numbers before the "
                        + "goal kick, not after it.",
                new int[]{18, 38, 58}, 72).withGerman(
                "Hoch pressende Mannschaft",
                "Finde den freien Mann gegen ein mannorientiertes Pressing — oder umgehe es mit einem Plan für den zweiten Ball.",
                "4-3-3, Außenverteidiger hoch, Sechser zwischen den Innenverteidigern",
                "4-3-3 mannorientiert: vordere Drei binden deine letzte Linie, Mittelfeld springt Mann gegen Mann",
                new String[]{"Rückpass zu einem Innenverteidiger", "Schlechte erste Ballannahme", "Ball zu einem Außenverteidiger mit Blick zum eigenen Tor", "Torwart hält den Ball"},
                new String[]{"Kurz über den Sechser, wenn das Pressing überspielt ist", "Direkt zum Stürmer, wenn nicht", "Breit zum Außenverteidiger, dann nach innen"},
                "Ballgewinne in deiner Hälfte, dann zwei Pässe bis zum Schuss. Ihre besten Chancen beginnen als deine Aufbausfehler.",
                "Ecken werden mit vielen Spielern angegriffen; das Pressing gewinnt die Ecken erst.",
                "Pressing sinkt fünf Meter, schützt die Mitte, springt aber weiter auf den Rückpass.",
                "Volles mannorientiertes Pressing ab dem ersten Abstoß.",
                "Pressing wird zur Jagd: zusätzlicher Stürmer, Linie auf Höhe der Mittellinie, Raum hinter ihnen wächst.",
                new String[]{
                        "Sie pressen mannorientiert — wo ist der freie Mann?",
                        "Ihr Flügelspieler ist an deinen Außenverteidiger gebunden. Wer fällt ab und schafft die Überzahl?",
                        "Wenn du lang spielst, wer ist für den zweiten Ball bereit — oder ist es nur ein Befreiungsschlag?",
                        "Sie haben deinen Aufbau zweimal gesehen. Was ist der zweite Weg hinaus?"},
                "Rechenbeispiel: Ihre vordere Drei binden beide Innenverteidiger und den Sechser. "
                        + "Der Torwart rückt als freier Mann vor, der Sechser fällt zwischen die "
                        + "Innenverteidiger, und der erste Pass geht breit zum Außenverteidiger, den sie "
                        + "nicht erreichen, ohne die Bindung zu lösen. Zwei Pässe später ist der Ball "
                        + "am Pressing vorbei, ihr Mittelfeld schaut zum eigenen Tor. Die Lehre ist "
                        + "nicht ‚um jeden Preis herausspielen‘ — sondern die Zahlen vor dem Abstoß zu "
                        + "zählen, nicht danach."));

        out.add(new OpponentIdentity(
                KEY_DEEP_BLOCK, "Deep block",
                "Move a set defence side to side faster than it can shuffle — patience with width, not hopeful crosses.",
                "5-3-2, wing-backs become the width, two strikers split",
                "5-3-2 / 5-4-1: two compact lines, wide areas conceded on purpose",
                0.25,
                new String[]{"Ball into their final third", "A loose touch in front of the block", "Second ball at the edge of the box"},
                new String[]{"Long diagonal to the far wing-back", "Into the strikers' feet, then support", "Clearances to the channels, not the middle"},
                "Counters into the channels and set pieces. Open-play chances are rare and usually come from your over-commitment.",
                0.7, "Their main weapon: tall back three, near-post flick-ons, second balls at the edge.",
                "Block drops to the edge of the box; strikers stay up as the out-ball.",
                "Compact, patient, happy with 0-0. The wide areas are a trap, not a gift.",
                "Wing-backs push on, a striker joins, the block becomes a chase — space finally opens.",
                "switchPlay",
                new String[]{"switch-play", "hold-possession", "push-for-goal"},
                new String[]{
                        "They are giving you the wide areas. What do they want you to do with them?",
                        "How many switches before their far wing-back is isolated 1v1?",
                        "Who attacks the cutback zone instead of the six-yard box?",
                        "If the cross is the plan, how many of yours are in the box — and who guards the counter?"},
                "Worked example: instead of crossing into three centre-backs, the ball is "
                        + "switched twice in ten seconds. Their block shuffles across, the far "
                        + "wing-back is caught between your winger and full-back, and the cutback "
                        + "finds the midfielder arriving at the edge — the one zone a deep block "
                        + "cannot fill. The lesson: against a set defence, speed of circulation "
                        + "is the penetration.",
                new int[]{10, 24, 40}, 34).withGerman(
                "Tiefer Block",
                "Bewege eine gesetzte Abwehr schneller von Seite zu Seite, als sie verschieben kann — Geduld mit Breite, keine hoffnungsvollen Flanken.",
                "5-3-2, Schienenspieler geben die Breite, zwei Stürmer teilen sich",
                "5-3-2 / 5-4-1: zwei kompakte Linien, Außenräume werden absichtlich hergegeben",
                new String[]{"Ball in ihr letztes Drittel", "Ein loser Kontakt vor dem Block", "Zweiter Ball am Strafraumrand"},
                new String[]{"Lange Diagonale zum fernen Schienenspieler", "In die Füße der Stürmer, dann Unterstützung", "Befreiungsschläge in die Halbräume, nicht in die Mitte"},
                "Konter in die Halbräume und Standardsituationen. Chancen aus dem Spiel sind selten und kommen meist von deiner Überbindung.",
                "Ihre Hauptwaffe: große Dreierkette, Verlängerungen am kurzen Pfosten, zweite Bälle am Strafraumrand.",
                "Block sinkt an den Strafraumrand; Stürmer bleiben oben als Anspielstation.",
                "Kompakt, geduldig, zufrieden mit 0:0. Die Außenräume sind eine Falle, kein Geschenk.",
                "Schienenspieler rücken vor, ein Stürmer kommt dazu, der Block wird zur Jagd — endlich öffnet sich Raum.",
                new String[]{
                        "Sie geben dir die Außenräume. Was wollen sie, dass du damit machst?",
                        "Wie viele Verlagerungen, bis ihr ferner Schienenspieler im 1 gegen 1 isoliert ist?",
                        "Wer greift die Rückraumzone an statt des Fünfmeterraums?",
                        "Wenn die Flanke der Plan ist, wie viele von deinen sind im Strafraum — und wer sichert den Konter?"},
                "Rechenbeispiel: Statt in drei Innenverteidiger zu flanken, wird der Ball "
                        + "zweimal in zehn Sekunden verlagert. Ihr Block verschiebt mit, der ferne "
                        + "Schienenspieler hängt zwischen deinem Flügelspieler und Außenverteidiger, "
                        + "und der Rückpass findet den Mittelfeldspieler am Strafraumrand — die eine "
                        + "Zone, die ein tiefer Block nicht füllen kann. Die Lehre: Gegen eine "
                        + "gesetzte Abwehr ist die Verlagerungsgeschwindigkeit der Durchbruch."));

        out.add(new OpponentIdentity(
                KEY_POSSESSION, "Possession side",
                "Defend the spaces, not the ball: stay compact, press on triggers, and make your rare possession count.",
                "4-3-3 / 3-2-5 in possession, inverted full-back beside the pivot",
                "4-4-2 mid-block, counter-press for five seconds after a loss",
                0.55,
                new String[]{"Loss of possession (counter-press)", "Back pass under pressure", "Ball trapped on the touchline"},
                new String[]{"Through the pivot, third-man combinations", "Switch to the isolated winger", "Full-back inside, winger holds the width"},
                "Cutbacks after sustained pressure: they move you until a lane opens, then play through it.",
                0.45, "Short corners and edge-of-box routines more than aerial power.",
                "Possession becomes control: slower, wider, your press chases shadows.",
                "Circulate, probe, wait for you to step out of shape.",
                "Tempo rises, full-backs become wingers, risk in build-up grows — your counter window opens.",
                "directCounter",
                new String[]{"press-high", "counter-press", "drop-deep", "go-long"},
                new String[]{
                        "You will not have the ball. What does your team do well without it?",
                        "Which pass of theirs is your pressing trigger — and who jumps, who screens?",
                        "When you win it, where is the first forward pass? They counter-press for five seconds.",
                        "Are you chasing the ball, or defending the lane to their pivot?"},
                "Worked example: your front two screen the pivot instead of chasing the "
                        + "centre-backs. The ball is funnelled to their full-back, the touchline "
                        + "becomes the extra defender, and the press jumps on the back pass. "
                        + "Won high, the first pass goes forward immediately — before their "
                        + "counter-press sets. The lesson: against possession, the press is a "
                        + "trap you set, not a chase you run.",
                new int[]{22, 44, 62}, 55).withGerman(
                "Ballbesitzmannschaft",
                "Verteidige die Räume, nicht den Ball: bleib kompakt, presse auf Pressing-Auslöser und mach deinen seltenen Ballbesitz wertvoll.",
                "4-3-3 / 3-2-5 mit Ball, einrückender Außenverteidiger neben dem Sechser",
                "4-4-2-Mittelfeldblock, Gegenpressing für fünf Sekunden nach einem Verlust",
                new String[]{"Ballverlust (Gegenpressing)", "Rückpass unter Druck", "Ball an der Seitenlinie eingesperrt"},
                new String[]{"Über den Sechser, Kombinationen über den dritten Mann", "Verlagerung zum isolierten Flügelspieler", "Außenverteidiger innen, Flügelspieler hält die Breite"},
                "Rückpässe nach anhaltendem Druck: Sie bewegen dich, bis sich eine Linie öffnet, und spielen dann hindurch.",
                "Kurze Ecken und Abläufe am Strafraumrand mehr als Kopfballstärke.",
                "Ballbesitz wird Kontrolle: langsamer, breiter, dein Pressing jagt Schatten.",
                "Zirkulieren, abtasten, warten, bis du aus der Ordnung trittst.",
                "Tempo steigt, Außenverteidiger werden Flügelspieler, Risiko im Aufbau wächst — dein Konterfenster öffnet sich.",
                new String[]{
                        "Du wirst den Ball nicht haben. Was macht deine Mannschaft ohne ihn gut?",
                        "Welcher ihrer Pässe ist dein Pressing-Auslöser — und wer springt, wer schirmt ab?",
                        "Wenn du ihn gewinnst, wo ist der erste Pass nach vorne? Sie spielen fünf Sekunden Gegenpressing.",
                        "Jagst du den Ball, oder verteidigst du die Linie zu ihrem Sechser?"},
                "Rechenbeispiel: Deine vorderen Zwei schirmen den Sechser ab, statt die "
                        + "Innenverteidiger zu jagen. Der Ball wird zu ihrem Außenverteidiger "
                        + "gelenkt, die Seitenlinie wird zum zusätzlichen Verteidiger, und das "
                        + "Pressing springt auf den Rückpass. Hoch gewonnen, geht der erste Pass "
                        + "sofort nach vorne — bevor ihr Gegenpressing steht. Die Lehre: Gegen "
                        + "Ballbesitz ist das Pressing eine Falle, die du stellst, keine Jagd, "
                        + "die du läufst."));

        out.add(new OpponentIdentity(
                KEY_COUNTER, "Direct counter team",
                "Attack with rest defence: every attack is judged by what happens the second you lose it.",
                "4-4-2, strikers split the centre-backs, wingers ready to run",
                "4-4-2 mid-to-low block, compact middle, fastest player on your last line",
                0.4,
                new String[]{"Your full-back caught high", "Loose pass into midfield", "Second ball after their clearance"},
                new String[]{"First pass forward into the channel", "Striker flick-on, winger beyond", "Diagonal switch to the far winger"},
                "Transitions: three passes from their box to yours, shots before your defence resets.",
                0.6, "Long throws and corners attacked early; they play for territory.",
                "Deeper, narrower, counter only — every clearance is an attack.",
                "Let you have the ball; the loss is their trigger.",
                "Forwards multiply, balls go direct earlier, the block stretches — but the counter stays.",
                "restDefence",
                new String[]{"add-rest-defence", "counter-press", "hold-possession"},
                new String[]{
                        "Count your rest defence: who is behind the ball if this attack breaks down?",
                        "Their fastest player is on your last defender. Who is goal-side of him?",
                        "Is your counter-press a five-second rule, or a chase that opens the middle?",
                        "Which of your attacks is worth the risk — and which is just feeding their counter?"},
                "Worked example: both full-backs want to go, so one goes and the far-side "
                        + "full-back tucks in beside the centre-backs — a 3-2 rest defence "
                        + "behind the attack. When the cross is cleared, their striker runs into "
                        + "three set defenders instead of open grass, and the counter dies at "
                        + "halfway. The lesson: against a counter team, the attack is designed "
                        + "backwards from the loss.",
                new int[]{14, 30, 46}, 42).withGerman(
                "Direkte Kontermannschaft",
                "Greife mit Restverteidigung an: Jeder Angriff wird daran gemessen, was in der Sekunde passiert, in der du ihn verlierst.",
                "4-4-2, Stürmer teilen die Innenverteidiger, Flügelspieler bereit zum Laufen",
                "4-4-2-Mittel- bis Tiefblock, kompakte Mitte, schnellster Spieler an deiner letzten Linie",
                new String[]{"Dein Außenverteidiger hoch erwischt", "Loser Pass ins Mittelfeld", "Zweiter Ball nach ihrem Befreiungsschlag"},
                new String[]{"Erster Pass nach vorne in den Halbraum", "Stürmer verlängert, Flügelspieler dahinter", "Diagonale Verlagerung zum fernen Flügelspieler"},
                "Umschaltmomente: drei Pässe von ihrem Strafraum zu deinem, Schüsse, bevor deine Abwehr wieder steht.",
                "Lange Einwürfe und früh angegriffene Ecken; sie spielen auf Raumgewinn.",
                "Tiefer, enger, nur Konter — jeder Befreiungsschlag ist ein Angriff.",
                "Sie lassen dich den Ball haben; der Verlust ist ihr Auslöser.",
                "Mehr Stürmer, Bälle früher direkt, der Block streckt sich — aber der Konter bleibt.",
                new String[]{
                        "Zähle deine Restverteidigung: Wer ist hinter dem Ball, wenn dieser Angriff zusammenbricht?",
                        "Ihr schnellster Spieler steht an deinem letzten Verteidiger. Wer ist torseitig von ihm?",
                        "Ist dein Gegenpressing eine Fünf-Sekunden-Regel oder eine Jagd, die die Mitte öffnet?",
                        "Welcher deiner Angriffe ist das Risiko wert — und welcher füttert nur ihren Konter?"},
                "Rechenbeispiel: Beide Außenverteidiger wollen mit, also geht einer und der "
                        + "ballferne Außenverteidiger rückt neben die Innenverteidiger ein — eine "
                        + "3-2-Restverteidigung hinter dem Angriff. Wird die Flanke geklärt, läuft "
                        + "ihr Stürmer in drei gesetzte Verteidiger statt auf freie Wiese, und der "
                        + "Konter stirbt an der Mittellinie. Die Lehre: Gegen eine "
                        + "Kontermannschaft wird der Angriff rückwärts vom Verlust her "
                        + "entworfen."));

        return out;
    }
}
