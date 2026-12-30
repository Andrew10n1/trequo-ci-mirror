package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * First-run diagnostic mission (whole-app programme, 12 Dec 2026): onboarding
 * as one guided mission, not a form. Twelve committed answers — three each of
 * decision scenarios, game reading, data literacy and session-design sense —
 * each run as the app's learning loop: 1 GUIDED framing (what to look at)
 * → 2 TRY ON MY OWN (commit one read; no answer is shown first) → 3 FEEDBACK
 * (why, with the misconception named when the read was the tempting wrong one).
 *
 * <p>What the results seed, and how honestly:
 * <ul>
 *   <li>A competency profile per canonical theme (ThemeTags) and per task
 *       kind, always carrying its n. Twelve answers is a starting estimate,
 *       never a grade: every line the UI shows says so
 *       ({@link #HONESTY_LINE}), bands are coarse words, and no percentage
 *       is ever derived from n=3.</li>
 *   <li>The daily-session planner's weakness weight
 *       (DailySessionPlanner.Inputs.weakThemes): the weakest one or two
 *       themes, weakest first — but ONLY while DiagnosisLoop has no real
 *       triangulated evidence yet. The moment training evidence speaks, it
 *       outranks a 12-answer estimate ({@link #mergeWeakThemes}). Due recall
 *       stays protected by the planner itself: its weakness weight never
 *       outranks a due recall's urgency, so seeding focus can never starve
 *       recall.</li>
 *   <li>A scaffolding starting stage per task kind
 *       ({@link #startingStage}): GUIDED, TRY_WITH_HINTS or TRY_ON_MY_OWN.
 *       Scaffolding fades on evidence, not on time —
 *       {@link #stageOnEvidence} promotes only when later first-attempt
 *       evidence (n and strong rate) earns it, and demotes on weak evidence,
 *       so a lucky diagnostic never strands the learner unsupported.</li>
 * </ul>
 *
 * <p>Never blocking: the mission is skippable and resumable
 * ({@link Status#SKIPPED} / {@link Status#IN_PROGRESS} persist per answer),
 * first-run detection only decides how it is <em>offered</em>
 * ({@link #entryFor}) — an existing user gets it as an optional benchmark,
 * never a forced gate. Re-running it compares against the learner's own
 * baseline, which is written once and never overwritten
 * ({@link #recordCompletion}); the comparison is labelled with the
 * same-items caveat ({@link #SAME_ITEMS_CAVEAT}) because familiarity with
 * these exact items inflates a re-run.
 *
 * <p>Pure logic over KeyValueStore, no Android imports, so it compiles and
 * tests on a plain JVM (DiagnosticMissionTest). Corrupt or partial stored
 * state degrades to a fresh state with {@code recovered} set — the mission
 * can always be restarted, and no other store is ever touched. All JSON
 * reads guard {@code isNull} before {@code optString}: on Android,
 * optString on a JSON-null field returns the literal string "null".
 */
final class DiagnosticMission {

    /** Mission state (answers so far, status, timestamps). */
    static final String STATE_KEY = "diagnostic.v1.state";
    /** First completed profile, written once — the benchmark baseline. */
    static final String BASELINE_KEY = "diagnostic.v1.baseline";
    /** Most recent completed profile (equals baseline after the first run). */
    static final String LATEST_KEY = "diagnostic.v1.latest";

    static final int ITEM_COUNT = 12;
    /** Honest small-n label shown wherever the profile is shown. */
    static final String HONESTY_LINE =
            "Starting estimate from 12 answers — the planner refines it as you train.";
    static final String SHARPENS_LINE =
            "This sharpens as you train: real first attempts replace this estimate theme by theme.";
    static final String SAME_ITEMS_CAVEAT =
            "Same 12 items as your baseline, so familiarity alone lifts the score — "
                    + "read the change as a rough direction, not a measurement.";

    static String honestyLine(boolean german) {
        return german ? "Startschätzung aus 12 Antworten — der Planer verfeinert sie, "
                + "während du trainierst." : HONESTY_LINE;
    }

    static String sharpensLine(boolean german) {
        return german ? "Das wird mit deinem Training schärfer: Echte Erstversuche ersetzen "
                + "diese Schätzung Thema für Thema." : SHARPENS_LINE;
    }

    static String sameItemsCaveat(boolean german) {
        return german ? "Dieselben 12 Aufgaben wie in deiner Ausgangsbasis — allein die "
                + "Vertrautheit hebt das Ergebnis. Lies die Veränderung als grobe Richtung, "
                + "nicht als Messung." : SAME_ITEMS_CAVEAT;
    }

    /** Display label for a canonical theme; storage/planner keys stay English. */
    static String themeLabel(String theme, boolean german) {
        if (!german || theme == null) return theme;
        switch (theme) {
            case ThemeTags.FINAL_THIRD: return "Letztes Drittel";
            case ThemeTags.BUILD_UP: return "Spielaufbau";
            case ThemeTags.TRANSITION: return "Umschalten";
            case ThemeTags.GAME_MANAGEMENT: return "Spielsteuerung";
            case ThemeTags.SET_PIECES: return "Standardsituationen";
            case ThemeTags.ATTACK: return "Angriff";
            case ThemeTags.DEFEND: return "Verteidigen";
            default: return theme; // Pressing is the same word in German coaching use.
        }
    }

    /** German display copy of an item (same id/kind/theme/scores); EN returns it unchanged. */
    static Item localized(Item item, boolean german) {
        return german && item != null ? DiagnosticMissionGerman.copy(item) : item;
    }

    /** Existing-evidence keys (DiagnosisLoop surfaces) that mark a returning user. */
    private static final String[] EVIDENCE_KEYS = {
            "decision.v1", DiagnosisLoop.RETRIEVAL_LOG_KEY,
            DiagnosisLoop.REVIEW_KEY, DiagnosisLoop.GAMELAB_RESULTS_KEY};

    enum Kind {
        DECISION("Decision", "Entscheidung"),
        GAME_READING("Game reading", "Spiel lesen"),
        DATA("Data literacy", "Daten verstehen"),
        SESSION_DESIGN("Session design", "Trainingseinheit gestalten");

        final String label;
        private final String labelDe;

        Kind(String label, String labelDe) {
            this.label = label;
            this.labelDe = labelDe;
        }

        String labelFor(boolean german) {
            return german ? labelDe : label;
        }
    }

    /** Scaffolding stage: 1 GUIDED → 2 TRY WITH HINTS → 3 TRY ON MY OWN. */
    enum Stage {
        GUIDED(1, "Guided — worked framing first, then your read",
                "Geführt — erst der ausgearbeitete Rahmen, dann deine Deutung"),
        TRY_WITH_HINTS(2, "Try on your own, hints within reach",
                "Selbst versuchen, Hinweise in Reichweite"),
        TRY_ON_MY_OWN(3, "Try on your own, feedback after you commit",
                "Selbst versuchen, Rückmeldung nach deiner Festlegung");

        final int level;
        final String label;
        private final String labelDe;

        Stage(int level, String label, String labelDe) {
            this.level = level;
            this.label = label;
            this.labelDe = labelDe;
        }

        String labelFor(boolean german) {
            return german ? labelDe : label;
        }

        static Stage ofLevel(int level) {
            for (Stage s : values()) if (s.level == level) return s;
            return GUIDED;
        }
    }

    enum Status { NOT_STARTED, IN_PROGRESS, COMPLETED, SKIPPED }

    /** How Home may offer the mission. Never a gate — every value is an offer. */
    enum Entry {
        /** No evidence anywhere and never offered an answer: the first-run invitation. */
        INVITE_FIRST_RUN,
        /** Started, not finished: pick up where the answers stopped. */
        RESUME,
        /** Returning user who never ran it: optional benchmark, said plainly. */
        OFFER_BENCHMARK,
        /** Skipped or completed: Home stays quiet; the benchmark lives on the mission page. */
        QUIET
    }

    /** One selectable read. Score 2 = model read, 1 = defensible, 0 = misconception. */
    static final class Option {
        final String text;
        final int score;
        /** Named misconception for score-0 reads; "" otherwise. */
        final String misconception;
        /** Why this read earns its score — shown after committing. */
        final String feedback;

        Option(String text, int score, String misconception, String feedback) {
            this.text = text;
            this.score = score;
            this.misconception = misconception;
            this.feedback = feedback;
        }
    }

    static final class Item {
        final String id;
        final Kind kind;
        /** Canonical ThemeTags theme, so the planner seed matches lesson/scenario themes. */
        final String theme;
        /** Step 1 GUIDED: what to look at before committing. Never gives the answer away. */
        final String framing;
        /** The scene / numbers, stated plainly. Hypothetical scenes are labelled as such. */
        final String scene;
        final String prompt;
        final Option[] options;
        /** The model read in one line, shown in feedback whatever was picked. */
        final String modelRead;

        Item(String id, Kind kind, String theme, String framing, String scene,
             String prompt, String modelRead, Option... options) {
            this.id = id;
            this.kind = kind;
            this.theme = theme;
            this.framing = framing;
            this.scene = scene;
            this.prompt = prompt;
            this.modelRead = modelRead;
            this.options = options;
        }

        int maxScore() {
            int max = 0;
            for (Option o : options) max = Math.max(max, o.score);
            return max;
        }
    }

    private DiagnosticMission() {
    }

    /**
     * Display order for an item's options: a permutation of authored indices,
     * shuffled deterministically from the run seed (state.startedAtMs) and the
     * item id. The model read is authored first in all 12 items, so authored
     * order must never reach the screen (owner-approved fix, 2026-12-20).
     * Stable within a run — leaving and resuming shows the same order — and
     * different across runs/items. Scoring is by authored option identity:
     * the screen commits the authored index, never the display position.
     */
    static int[] displayOrder(Item item, long runSeedMs) {
        int n = item == null ? 0 : item.options.length;
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;
        long seed = runSeedMs * 31L + (item == null ? 0 : item.id.hashCode());
        Random random = new Random(seed);
        for (int i = n - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = order[i];
            order[i] = order[j];
            order[j] = tmp;
        }
        return order;
    }

    // ------------------------------------------------------------------ items

    /**
     * The 12 items, in mission order (kinds interleaved so no stretch feels
     * like one exam paper). Every scene is a labelled hypothetical — no real
     * match, player or number is invented and passed off as data. Data items
     * are predict-then-reveal: commit what the number means before the
     * feedback reveals the reading.
     */
    static List<Item> items() {
        List<Item> out = new ArrayList<>();

        out.add(new Item("diag-press-trigger", Kind.DECISION, ThemeTags.PRESSING,
                "Guided: a press is a trap, not a chase. Look for the moment the ball carrier's options shrink — that is the trigger, not the first pass.",
                "Hypothetical scene: you defend in a 4-4-2 mid-block. Their right centre-back has the ball, facing his own goal, and plays a slow, bouncing pass to his full-back, who must take it with his back to the touchline.",
                "Commit your read: what does your team do on that pass?",
                "Model read: the bouncing pass to a full-back pinned by the touchline is the trigger — near striker curves to block the return, winger jumps, midfield locks the inside lane.",
                new Option("Jump as a unit: striker curves to screen the return pass, winger presses the full-back, near midfielder locks the inside lane", 2, "",
                        "That is the trap working: the touchline is an extra defender, the return pass is screened, and the only free lane leads into your midfield."),
                new Option("Hold the block and let him have it — pressing high risks being played through", 1, "",
                        "Defensible caution, but it wastes the one moment his options were smallest. A trigger you never take is just a shape."),
                new Option("Send the nearest striker sprinting straight at the full-back as fast as possible", 0, "Pressing = running at the ball",
                        "Straight-line speed opens the return pass and the inside lane. The curve of the run matters more than its speed — you press to remove options, not to arrive first."),
                new Option("Drop five metres to protect the space behind the defence", 0, "Safety first, always",
                        "Dropping invites them to step in and build with time. The risk here was theirs: a bouncing pass, back to the line, no forward picture.")));

        out.add(new Item("diag-xg-read", Kind.DATA, ThemeTags.FINAL_THIRD,
                "Guided: predict before you reveal. xG prices the chance before the shot is taken — location and situation, not the finish. Commit what the number claims, then check.",
                "Hypothetical numbers: Team A finished a match with 2.4 xG and lost 0–1. Team B scored from their only big chance (0.35 xG in total).",
                "What is the honest reading of that match?",
                "Model read: A created chances worth about two to three goals and scored none; B created little and took it. One match of finishing variance — the process favoured A.",
                new Option("A's chance creation was strong and their finishing (or B's goalkeeping) decided it; over a season, creating 2.4 xG wins most such games", 2, "",
                        "Exactly what xG is for: separating the repeatable process (creating the chances) from the noisy outcome (whether they went in today)."),
                new Option("B were the better team — the scoreboard is the only stat that counts", 1, "",
                        "The scoreboard decides the points, and B earned them. But as a guide to who plays better next week, it is the weakest evidence on the page."),
                new Option("A deserved to win, so the result was unfair and xG proves it", 0, "xG as a deservedness verdict",
                        "xG prices chances; it does not award moral victories. 2.4 xG teams still lose sometimes — that is built into the number, not a flaw in it."),
                new Option("A's strikers are simply bad finishers and should be replaced", 0, "One match, one conclusion",
                        "One match cannot separate finishing skill from variance. Judge finishing over dozens of chances, and even then the spread is wide.")));

        out.add(new Item("diag-overload", Kind.GAME_READING, ThemeTags.BUILD_UP,
                "Guided: count players in the zone, not shirts on the pitch. Where is the spare man, and who is pinned so they cannot help?",
                "Hypothetical scene: building up against a 4-4-2, your two centre-backs split wide, your pivot drops between them, and their two strikers stay narrow and screen the pivot. Your full-backs hold the touchlines.",
                "Where is your free man?",
                "Model read: 3v2 in the first line — one centre-back is free to carry the ball forward until a striker or winger commits, which then frees the full-back or pivot.",
                new Option("A centre-back: it is 3v2 against their strikers, so he can carry forward until someone jumps", 2, "",
                        "Counting the zone is the whole skill: three against two means the spare man exists before anyone moves — carrying forces the next decision onto them."),
                new Option("The pivot — he is between the centre-backs, so he must be free", 0, "Position = free man",
                        "He is screened by both strikers; dropping between the centre-backs made the centre-backs free, not him. Free is a relation, not a position."),
                new Option("Nobody — a 4-4-2 press always matches up", 0, "Shapes match shapes",
                        "Shapes only match where players actually stand. Their strikers chose to screen rather than press, and that choice handed you the spare man."),
                new Option("A full-back, because he is widest", 1, "",
                        "He becomes free once their winger jumps to the carrying centre-back — second in the chain. The first free man is the centre-back.")));

        out.add(new Item("diag-session-goal", Kind.SESSION_DESIGN, ThemeTags.PRESSING,
                "Guided: a session is one idea practised under rising pressure, not a tour of topics. Judge the plan by whether every part serves the same behaviour.",
                "Hypothetical plan: 60 minutes to improve pressing. 10 min warm-up with the ball, 15 min unopposed pressing patterns, 20 min 8v8 where a regain in the final third counts double, 15 min full game with the same scoring rule.",
                "Commit your judgement: what is this plan's biggest strength?",
                "Model read: one behaviour (press to regain high) runs through every block, and the scoring rule makes the game itself coach it — opposition and consequence rise while the idea stays fixed.",
                new Option("One idea throughout, with opposition and consequence rising block by block — the scoring rule coaches the behaviour in the game", 2, "",
                        "That is session design: the constraint (double value for a high regain) does the teaching when you stop talking."),
                new Option("It covers fitness, technique and tactics in one hour", 0, "Coverage = quality",
                        "Covering everything teaches nothing twice. The plan is good precisely because it refuses to cover — one behaviour, repeated under pressure."),
                new Option("The unopposed patterns let players memorise the movements first", 1, "",
                        "Useful as a picture of the shape, but the learning lives in the opposed blocks. Patterns without a decision rehearse choreography, not pressing."),
                new Option("Sixty minutes is the ideal session length", 0, "The container is the content",
                        "Length is logistics. The same hour with four unrelated topics would teach less than thirty focused minutes.")));

        out.add(new Item("diag-counterpress", Kind.DECISION, ThemeTags.TRANSITION,
                "Guided: the seconds after a loss are a decision, not a reflex. Count your numbers around the ball and your rest defence behind it before choosing.",
                "Hypothetical scene: your winger loses the ball near their corner flag. You have four players within ten metres of the ball; behind them, two centre-backs and a pivot face their two strikers. It is the 20th minute, 0–0.",
                "Counterpress or drop?",
                "Model read: counterpress — numbers around the ball plus a 3v2 rest defence is exactly when the five-second hunt is on; the touchline shrinks their escape routes.",
                new Option("Counterpress hard for five seconds: numbers around the ball, touchline as a defender, rest defence still 3v2", 2, "",
                        "Both conditions are met — local superiority and cover behind. That combination, not bravery, is what makes the hunt rational."),
                new Option("Drop into a mid-block immediately — losing it that high means you are exposed", 0, "Loss = retreat",
                        "Exposure is about numbers behind the ball, and yours are fine. Retreating here donates them the transition you were set up to win."),
                new Option("One player presses, the rest recover — a compromise", 1, "",
                        "Safer, but a lone presser is played around and the moment dies. Counterpressing is collective or it is decoration."),
                new Option("Foul immediately to stop the counter", 0, "The tactical foul as default",
                        "A foul near their corner flag buys a booking to stop a counter your structure already covers. Save it for when the rest defence is actually beaten.")));

        out.add(new Item("diag-rest-defence", Kind.GAME_READING, ThemeTags.TRANSITION,
                "Guided: read the picture behind the ball. Rest defence is who is already positioned for the loss that has not happened yet.",
                "Hypothetical scene: you attack down the right. Both full-backs are in the final third, both central midfielders are on the edge of their box, and your two centre-backs stand on halfway, split 25 metres apart. Their striker waits between them.",
                "What is the danger in this picture?",
                "Model read: a 2v1 rest defence with the pair split — one clearance into the channel between the centre-backs and their striker runs at goal with no cover and no delay.",
                new Option("The rest defence is 2v1 and split: one clearance between the centre-backs puts their striker through with nobody to delay him", 2, "",
                        "You read behind the ball — that is the habit. Attacking numbers are only free if the structure behind them survives a loss."),
                new Option("Nothing — committing numbers forward is how you score", 0, "Attack now, worry later",
                        "Commitment is right; uninsured commitment is not. One midfielder holding or a full-back tucking in costs little attack and removes the catastrophe."),
                new Option("The centre-backs are too high — defenders should stay near their own box", 1, "",
                        "Height itself is fine and keeps the team compact. The problem is the split and the missing third man, not the line's position."),
                new Option("The winger should cross earlier before the defence sets", 0, "Only watching the ball",
                        "That may even be true, but it is not the structural danger. Game reading starts with the picture the ball is not in.")));

        out.add(new Item("diag-ppda", Kind.DATA, ThemeTags.PRESSING,
                "Guided: predict, then reveal. PPDA counts how many passes you allow before a defensive action — lower means you engage sooner. It says nothing by itself about whether the press worked.",
                "Hypothetical numbers: over ten matches, Team C's PPDA is 7.1 (among the league's lowest) but they concede the league's most shots from counter-attacks after their press is beaten.",
                "What does that combination tell you?",
                "Model read: C press often and early (low PPDA) but the press is being played through — intensity without compactness behind it. The number measured appetite, not success.",
                new Option("They engage early and often, but the press is beaten too easily — intensity is not the same as effectiveness", 2, "",
                        "Two numbers, one story: PPDA for appetite, counters conceded for outcome. Reading either alone would have lied."),
                new Option("They are the league's best pressing team — lowest PPDA wins", 0, "One metric as a league table",
                        "PPDA rewards chasing. A team can top it by sprinting at everything and being carved open — which is roughly what the second number describes."),
                new Option("PPDA is useless and should be ignored", 1, "",
                        "It measured exactly what it claims — how soon they engage. The error is asking one number to answer a two-part question."),
                new Option("They should press even harder to fix the counters", 0, "More of the cause as the cure",
                        "If the press is beaten because the lines behind it are stretched, more sprinting stretches them further. The fix is compactness and triggers, not effort.")));

        out.add(new Item("diag-xt-read", Kind.DATA, ThemeTags.BUILD_UP,
                "Guided: predict, then reveal. xT (expected threat) values a pass by how much it raises the chance of scoring in the next actions — moving the ball to a more dangerous zone, not just forward.",
                "Hypothetical numbers: two midfielders each complete 60 passes. D's passes gain +0.18 xT in total; E's gain +0.02, though E's pass completion is higher (94% vs 88%).",
                "What is the honest reading?",
                "Model read: D's passing moves the team into danger far more often; E's is safer and more sterile. Completion measures not losing the ball — xT measures what the ball did.",
                new Option("D progresses the attack much more; E keeps the ball without threatening — different jobs, and the numbers show which is which", 2, "",
                        "That is the pair of lenses working: security (completion) versus progression (xT). A midfield needs both, but they are not the same player."),
                new Option("E is better — 94% completion beats 88%", 0, "Completion as quality",
                        "A sideways pass to a marked man completes and changes nothing. Completion without location is bookkeeping, not evaluation."),
                new Option("D is reckless and should be dropped", 0, "Risk read as error",
                        "88% with high progression is a trade most coaches buy. Judge the losses by where they happen, not by their existence."),
                new Option("The numbers are too close to say anything", 1, "",
                        "Caution about sample size is healthy, but +0.18 against +0.02 over the same volume is not close — it is a different passing profile.")));

        out.add(new Item("diag-weak-side", Kind.GAME_READING, ThemeTags.FINAL_THIRD,
                "Guided: when the ball is on one side, the defence slides toward it. Read the far side: who has been left, and what pass finds him before the slide recovers?",
                "Hypothetical scene: your team circulates on the left; their whole block has shifted left, their right-back has tucked in beside his centre-back, and your right winger stands alone on the far touchline, level with their box.",
                "What is the read?",
                "Model read: switch fast to the weak side — the winger receives 1v1 against a recovering full-back with the defence still travelling; speed of the switch is what keeps him free.",
                new Option("Switch the ball quickly to the right winger: he is isolated against a defence still sliding back", 2, "",
                        "You read the far side while the ball was elsewhere — that is game reading. The switch must be fast, or the slide recovers and the free man evaporates."),
                new Option("Keep combining on the left — that is where your numbers are", 0, "More players = more threat",
                        "Your numbers there are matched by theirs; that is why the far side is empty. Overloading one side exists to free the other."),
                new Option("Cross from the left into the crowded box", 1, "",
                        "Possible, but you would cross into the part of the box they have flooded, while your freest player watches from the far side."),
                new Option("Slow down and reset through the centre-backs", 0, "Patience as default",
                        "Resetting lets their block re-centre and deletes the advantage your circulation created. Patience is a tool, not a reflex.")));

        out.add(new Item("diag-progression", Kind.SESSION_DESIGN, ThemeTags.FINAL_THIRD,
                "Guided: progression means the same task gets harder in one controlled way — less space, less time, or a defender added — so success stays earned and visible.",
                "Hypothetical plan: a finishing practice where strikers receive cut-backs unopposed and score almost every time. Players are enjoying it; nobody is being stretched.",
                "Commit your judgement: what is the best next step?",
                "Model read: add one live defender recovering into the box (or shrink the time before the cut-back) — same picture, one new problem, so finishing must now beat pressure, not just the goalkeeper.",
                new Option("Add a recovering defender so the finish must beat pressure — same picture, one harder problem", 2, "",
                        "One variable changed, the behaviour stays the same: that is progression. The practice still looks like the game moment it trains."),
                new Option("Move on to a different topic — they have mastered finishing", 0, "Unopposed success = mastery",
                        "Scoring unopposed proves the technique, not the skill. Mastery is the same action surviving opposition, fatigue and consequence."),
                new Option("Make them sprint before each shot so it is harder", 1, "",
                        "Fatigue is a real variable, but it changes the body's state, not the decision. A defender changes what the striker must perceive and choose."),
                new Option("Keep it exactly as it is — confidence matters most", 0, "Comfort as the goal",
                        "Confidence built on unopposed success breaks on first contact with a defender. Earned success under rising pressure is what transfers.")));

        out.add(new Item("diag-game-management", Kind.DECISION, ThemeTags.GAME_MANAGEMENT,
                "Guided: protecting a lead is controlling where the game is played, not just how many defend. Ask what their best route back into the match is, and close that.",
                "Hypothetical scene: you lead 1–0 in the 85th minute. They have gone direct: two tall strikers, long diagonals, and your midfield is being bypassed. Your bench has a fresh centre-back and a fresh winger who carries the ball well.",
                "Commit your read: what change best protects the lead?",
                "Model read: the extra centre-back matches their two strikers and attacks the first ball, while keeping one outlet matters — but against direct play, winning the first contact and the second ball is the game now.",
                new Option("Fresh centre-back on, back five: match their two strikers, win first contacts, and keep one forward as the outlet", 2, "",
                        "You closed their actual route back — first balls and second balls around your box — without surrendering every outlet."),
                new Option("Fresh winger on to counter-attack and score the second", 1, "",
                        "A real option and it pins their full-backs, but it does nothing about the diagonals landing on your two centre-backs. It answers a question they are not asking."),
                new Option("Everyone behind the ball, no outlet — defend the box for five minutes", 0, "More defenders = safer",
                        "With no outlet every clearance returns, and five minutes of waves eventually breaks something. Territory is protection too."),
                new Option("Keep pressing high exactly as before — do not change what worked", 0, "Identity over game state",
                        "What worked was against a different problem. The game state changed; refusing to answer it is not identity, it is absence.")));

        out.add(new Item("diag-regression", Kind.SESSION_DESIGN, ThemeTags.BUILD_UP,
                "Guided: regression is the same skill made learnable again — more space, more time, or one fewer opponent — not a different, easier topic.",
                "Hypothetical plan: a build-up practice, 7v5 in a tight area, keeps breaking down: the pivot receives facing his own goal and loses it, and frustration is rising.",
                "Commit your judgement: what is the best adjustment?",
                "Model read: enlarge the area (or drop to 7v4) so the pivot can receive side-on with time to scan — same build-up picture, one variable eased, then tighten again as it succeeds.",
                new Option("Make the area bigger so the pivot can receive side-on and scan — same picture, more time, then tighten as it works", 2, "",
                        "That is regression done right: the behaviour and the picture stay, the difficulty dial turns one notch."),
                new Option("Stop and lecture the pivot on body shape for five minutes", 1, "",
                        "The coaching point is right, but a lecture inside a failing practice rarely lands. Fix the practice so he can feel the side-on reception, then name it."),
                new Option("Replace it with unopposed passing drills — back to basics", 0, "Regression = remove the game",
                        "Unopposed passing removes the scanning and pressure that caused the problem. You would rehearse a skill that was never failing."),
                new Option("Push through unchanged — struggle is where learning happens", 0, "Struggle is always productive",
                        "Struggle at the edge of ability teaches; repeated breakdown teaches helplessness. The coach's job is keeping the task at the edge, not beyond it.")));

        return out;
    }

    static Item itemById(String id) {
        if (id == null) return null;
        for (Item item : items()) if (item.id.equals(id)) return item;
        return null;
    }

    // ------------------------------------------------------------------ state

    /** Persisted mission state. Answers are itemId → chosen option index. */
    static final class State {
        Status status = Status.NOT_STARTED;
        final Map<String, Integer> answers = new LinkedHashMap<>();
        long startedAtMs = 0;
        long completedAtMs = 0;
        int runCount = 0;
        /** True when stored state was corrupt/partial and had to be reset. */
        boolean recovered = false;

        int answeredCount() {
            int n = 0;
            for (Item item : items()) if (answers.containsKey(item.id)) n++;
            return n;
        }

        /** Next unanswered item in mission order, or null when all are answered. */
        Item nextItem() {
            for (Item item : items()) if (!answers.containsKey(item.id)) return item;
            return null;
        }

        boolean allAnswered() {
            return nextItem() == null;
        }
    }

    static State loadState(KeyValueStore store) {
        State state = new State();
        if (store == null) return state;
        String raw = store.get(STATE_KEY, "");
        if (raw == null || raw.trim().isEmpty()) return state;
        try {
            JSONObject o = new JSONObject(raw);
            state.status = statusOf(stringField(o, "status"));
            state.startedAtMs = o.optLong("startedAtMs", 0);
            state.completedAtMs = o.optLong("completedAtMs", 0);
            state.runCount = Math.max(0, o.optInt("runCount", 0));
            JSONObject answers = o.isNull("answers") ? null : o.optJSONObject("answers");
            if (answers != null) {
                for (Item item : items()) {
                    if (!answers.has(item.id) || answers.isNull(item.id)) continue;
                    int idx = answers.optInt(item.id, -1);
                    // Partial/corrupt entries are dropped, never guessed at:
                    // an out-of-range index is not an answer the learner gave.
                    if (idx >= 0 && idx < item.options.length) {
                        state.answers.put(item.id, idx);
                    } else {
                        state.recovered = true;
                    }
                }
            }
            // A completed flag without twelve answers is partial state: the
            // mission resumes instead of pretending a profile exists.
            if (state.status == Status.COMPLETED && !state.allAnswered()) {
                state.status = Status.IN_PROGRESS;
                state.recovered = true;
            }
        } catch (Exception e) {
            State fresh = new State();
            fresh.recovered = true;
            return fresh;
        }
        return state;
    }

    static void saveState(KeyValueStore store, State state) {
        if (store == null || state == null) return;
        try {
            JSONObject answers = new JSONObject();
            for (Map.Entry<String, Integer> e : state.answers.entrySet()) {
                answers.put(e.getKey(), e.getValue().intValue());
            }
            JSONObject o = new JSONObject()
                    .put("status", state.status.name())
                    .put("startedAtMs", state.startedAtMs)
                    .put("completedAtMs", state.completedAtMs)
                    .put("runCount", state.runCount)
                    .put("answers", answers);
            store.put(STATE_KEY, o.toString());
        } catch (Exception ignored) {
            // A failed save loses at most the last answer; the mission itself
            // never blocks on storage.
        }
    }

    private static Status statusOf(String name) {
        if (name != null) {
            for (Status s : Status.values()) if (s.name().equals(name)) return s;
        }
        return Status.NOT_STARTED;
    }

    /** JSON-null-safe string read (Android optString returns "null" for JSON null). */
    private static String stringField(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return "";
        return o.optString(key, "");
    }

    // ------------------------------------------------------------- entry offer

    /**
     * True when the store already holds training evidence on any DiagnosisLoop
     * surface. {@code hasLessonActivity} comes from the caller (mastery /
     * practice / quiz keys are per-lesson ids this class does not enumerate).
     */
    static boolean hasExistingEvidence(KeyValueStore store, boolean hasLessonActivity) {
        if (hasLessonActivity) return true;
        if (store == null) return false;
        for (String key : EVIDENCE_KEYS) {
            String raw = store.get(key, "");
            if (raw != null && !raw.trim().isEmpty() && !"{}".equals(raw.trim())
                    && !"[]".equals(raw.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * How Home may offer the mission. First-run detection decides the wording
     * of the offer, never access: a brand-new learner is invited, a returning
     * user is offered an optional benchmark, a skip is respected (QUIET), and
     * nothing here can block the daily session.
     */
    static Entry entryFor(KeyValueStore store, boolean hasLessonActivity) {
        State state = loadState(store);
        if (state.status == Status.IN_PROGRESS && state.answeredCount() > 0) {
            return Entry.RESUME;
        }
        if (state.status == Status.COMPLETED || state.status == Status.SKIPPED) {
            return Entry.QUIET;
        }
        return hasExistingEvidence(store, hasLessonActivity)
                ? Entry.OFFER_BENCHMARK : Entry.INVITE_FIRST_RUN;
    }

    /** Records a skip. Respected until the learner opens the mission themselves. */
    static void skip(KeyValueStore store) {
        State state = loadState(store);
        if (state.status == Status.COMPLETED) return;
        state.status = Status.SKIPPED;
        saveState(store, state);
    }

    /** Starts (or resumes) a run. A re-run after completion is a benchmark run. */
    static State startRun(KeyValueStore store, long nowMs) {
        State state = loadState(store);
        if (state.status == Status.COMPLETED) {
            // Benchmark re-run: fresh answers, baseline untouched.
            state.answers.clear();
            state.completedAtMs = 0;
        }
        state.status = Status.IN_PROGRESS;
        if (state.startedAtMs == 0 || state.answers.isEmpty()) state.startedAtMs = nowMs;
        saveState(store, state);
        return state;
    }

    /**
     * Commits one answer and persists immediately, so leaving mid-mission
     * resumes exactly here. Returns the feedback for the committed read, or
     * null for an unknown item/option (nothing is recorded then).
     */
    static Option commitAnswer(KeyValueStore store, String itemId, int optionIndex, long nowMs) {
        Item item = itemById(itemId);
        if (item == null || optionIndex < 0 || optionIndex >= item.options.length) return null;
        State state = loadState(store);
        if (state.status == Status.NOT_STARTED || state.status == Status.SKIPPED) {
            state.status = Status.IN_PROGRESS;
            if (state.startedAtMs == 0) state.startedAtMs = nowMs;
        }
        state.answers.put(item.id, optionIndex);
        saveState(store, state);
        return item.options[optionIndex];
    }

    // ---------------------------------------------------------------- profile

    /** One profile line: a theme or kind, its score, and its n — always together. */
    static final class Line {
        final String name;
        final int score;
        final int maxScore;
        final int n;

        Line(String name, int score, int maxScore, int n) {
            this.name = name;
            this.score = score;
            this.maxScore = maxScore;
            this.n = n;
        }

        double ratio() {
            return maxScore == 0 ? 0 : (double) score / maxScore;
        }

        /** Coarse honest band. No percentages: n is far too small for them. */
        String band() {
            return band(false);
        }

        String band(boolean german) {
            if (n == 0) return german ? "Noch keine Antworten" : "No answers yet";
            double r = ratio();
            if (r >= 0.75) return german ? "Starker Start" : "Strong start";
            if (r >= 0.45) return german ? "In Entwicklung" : "Developing";
            return german ? "Ausgangspunkt" : "Starting point";
        }

        /** Confidence label that keeps the small n in the sentence. */
        String confidence() {
            return confidence(false);
        }

        String confidence(boolean german) {
            if (n == 0) return german ? "noch keine Belege" : "no evidence yet";
            if (n == 1) return german ? "eine Antwort — kaum ein Hinweis"
                    : "one answer — barely a hint";
            return german ? n + " Antworten — noch eine kleine Stichprobe"
                    : n + " answers — still a small sample";
        }

        String displayLine() {
            return displayLine(false);
        }

        String displayLine(boolean german) {
            String shown = name;
            if (german) {
                shown = themeLabel(name, true);
                for (Kind kind : Kind.values()) {
                    if (kind.label.equals(name)) shown = kind.labelFor(true);
                }
            }
            return shown + " — " + band(german) + " (" + confidence(german) + ")";
        }
    }

    static final class Profile {
        final List<Line> themes = new ArrayList<>(); // weakest first
        final List<Line> kinds = new ArrayList<>();  // mission-kind order
        int answered = 0;
        long completedAtMs = 0;

        boolean complete() {
            return answered >= ITEM_COUNT;
        }

        Line themeLine(String theme) {
            for (Line l : themes) if (l.name.equals(theme)) return l;
            return null;
        }

        Line kindLine(Kind kind) {
            for (Line l : kinds) if (l.name.equals(kind.label)) return l;
            return null;
        }
    }

    /** Builds the profile from committed answers. Unanswered items simply do not count. */
    static Profile profileOf(Map<String, Integer> answers, long completedAtMs) {
        Profile profile = new Profile();
        profile.completedAtMs = completedAtMs;
        Map<String, int[]> byTheme = new LinkedHashMap<>(); // theme -> {score,max,n}
        Map<Kind, int[]> byKind = new LinkedHashMap<>();
        for (Kind k : Kind.values()) byKind.put(k, new int[3]);
        if (answers != null) {
            for (Item item : items()) {
                Integer idx = answers.get(item.id);
                if (idx == null || idx < 0 || idx >= item.options.length) continue;
                int score = item.options[idx].score;
                int max = item.maxScore();
                int[] t = byTheme.get(item.theme);
                if (t == null) {
                    t = new int[3];
                    byTheme.put(item.theme, t);
                }
                t[0] += score;
                t[1] += max;
                t[2] += 1;
                int[] k = byKind.get(item.kind);
                k[0] += score;
                k[1] += max;
                k[2] += 1;
                profile.answered++;
            }
        }
        for (Map.Entry<String, int[]> e : byTheme.entrySet()) {
            int[] v = e.getValue();
            profile.themes.add(new Line(e.getKey(), v[0], v[1], v[2]));
        }
        // Weakest first; ties broken by larger n (more evidence first), then name.
        profile.themes.sort((x, y) -> {
            int byRatio = Double.compare(x.ratio(), y.ratio());
            if (byRatio != 0) return byRatio;
            int byN = Integer.compare(y.n, x.n);
            return byN != 0 ? byN : x.name.compareTo(y.name);
        });
        for (Kind k : Kind.values()) {
            int[] v = byKind.get(k);
            profile.kinds.add(new Line(k.label, v[0], v[1], v[2]));
        }
        return profile;
    }

    /**
     * Records a completed run exactly once per run: latest always updates,
     * baseline is written only when none exists (evidence recorded once —
     * a benchmark re-run can never rewrite the starting point it compares
     * against). Returns the profile, or null when the run is incomplete.
     */
    static Profile recordCompletion(KeyValueStore store, long nowMs) {
        if (store == null) return null;
        State state = loadState(store);
        if (!state.allAnswered()) return null;
        Profile profile = profileOf(state.answers, nowMs);
        state.status = Status.COMPLETED;
        state.completedAtMs = nowMs;
        state.runCount += 1;
        saveState(store, state);
        String json = profileToJson(profile);
        store.put(LATEST_KEY, json);
        String baseline = store.get(BASELINE_KEY, "");
        if (baseline == null || baseline.trim().isEmpty()) {
            store.put(BASELINE_KEY, json);
        }
        return profile;
    }

    static Profile loadProfile(KeyValueStore store, String key) {
        if (store == null) return null;
        String raw = store.get(key, "");
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(raw);
            Profile profile = new Profile();
            profile.answered = Math.max(0, o.optInt("answered", 0));
            profile.completedAtMs = o.optLong("completedAtMs", 0);
            readLines(o, "themes", profile.themes);
            readLines(o, "kinds", profile.kinds);
            return profile;
        } catch (Exception e) {
            return null; // corrupt profile = no profile, never a crash or a guess
        }
    }

    private static void readLines(JSONObject o, String key, List<Line> into) {
        JSONArray arr = o.isNull(key) ? null : o.optJSONArray(key);
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject l = arr.optJSONObject(i);
            if (l == null) continue;
            String name = stringField(l, "name");
            if (name.isEmpty()) continue;
            into.add(new Line(name, Math.max(0, l.optInt("score", 0)),
                    Math.max(0, l.optInt("maxScore", 0)), Math.max(0, l.optInt("n", 0))));
        }
    }

    private static String profileToJson(Profile profile) {
        try {
            JSONObject o = new JSONObject()
                    .put("answered", profile.answered)
                    .put("completedAtMs", profile.completedAtMs)
                    .put("themes", linesToJson(profile.themes))
                    .put("kinds", linesToJson(profile.kinds));
            return o.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    private static JSONArray linesToJson(List<Line> lines) throws Exception {
        JSONArray arr = new JSONArray();
        for (Line l : lines) {
            arr.put(new JSONObject().put("name", l.name).put("score", l.score)
                    .put("maxScore", l.maxScore).put("n", l.n));
        }
        return arr;
    }

    // ------------------------------------------------- planner + scaffolding

    /**
     * Planner seed: the weakest one or two themes (weakest first) whose band
     * is not already a strong start. Capped at two because the planner's
     * weakness weight is flat across listed themes — naming everything weak
     * would focus nothing.
     */
    static List<String> plannerWeakThemes(Profile profile) {
        List<String> out = new ArrayList<>();
        if (profile == null || !profile.complete()) return out;
        for (Line line : profile.themes) {
            if (out.size() >= 2) break;
            if (line.ratio() < 0.75) out.add(line.name);
        }
        return out;
    }

    /**
     * Merges the diagnostic seed under real evidence: when DiagnosisLoop
     * already names weak themes from training, those govern alone and the
     * 12-answer estimate steps aside. Only while training evidence is silent
     * does the starting estimate focus the planner. Due recall is protected
     * inside DailySessionPlanner regardless of what is seeded here.
     */
    static List<String> mergeWeakThemes(List<String> diagnosisWeakThemes, Profile diagnostic) {
        if (diagnosisWeakThemes != null && !diagnosisWeakThemes.isEmpty()) {
            return new ArrayList<>(diagnosisWeakThemes);
        }
        return plannerWeakThemes(diagnostic);
    }

    /** Scaffolding starting stage for a task kind, from its diagnostic line. */
    static Stage startingStage(Profile profile, Kind kind) {
        if (profile == null || kind == null) return Stage.GUIDED;
        Line line = profile.kindLine(kind);
        if (line == null || line.n == 0) return Stage.GUIDED;
        double r = line.ratio();
        if (r >= 0.75) return Stage.TRY_ON_MY_OWN;
        if (r >= 0.45) return Stage.TRY_WITH_HINTS;
        return Stage.GUIDED;
    }

    /**
     * Scaffolding fades on evidence: starting from the diagnostic stage,
     * later first-attempt evidence promotes one stage when n ≥ 5 and the
     * strong rate is ≥ 0.7, and demotes one stage when n ≥ 5 and the rate
     * is below 0.4. Thin evidence changes nothing — support is never
     * withdrawn on a guess, and never kept out of habit once earned away.
     */
    static Stage stageOnEvidence(Stage starting, int firstAttemptN, double strongRate) {
        if (starting == null) starting = Stage.GUIDED;
        if (firstAttemptN < 5 || strongRate < 0) return starting;
        if (strongRate >= 0.7) return Stage.ofLevel(Math.min(3, starting.level + 1));
        if (strongRate < 0.4) return Stage.ofLevel(Math.max(1, starting.level - 1));
        return starting;
    }

    // --------------------------------------------------------------- benchmark

    /** One theme's movement against the learner's own baseline. */
    static final class Movement {
        final String theme;
        final String fromBand;
        final String toBand;
        final int n;

        Movement(String theme, String fromBand, String toBand, int n) {
            this.theme = theme;
            this.fromBand = fromBand;
            this.toBand = toBand;
            this.n = n;
        }

        String displayLine() {
            return displayLine(false);
        }

        String displayLine(boolean german) {
            if (!german) {
                if (fromBand.equals(toBand)) {
                    return theme + " — still " + toBand.toLowerCase(java.util.Locale.ROOT)
                            + " (n=" + n + " each run)";
                }
                return theme + " — " + fromBand + " → " + toBand + " (n=" + n + " each run)";
            }
            String shownTheme = themeLabel(theme, true);
            if (fromBand.equals(toBand)) {
                return shownTheme + " — weiterhin: " + bandLabel(toBand)
                        + " (n=" + n + " je Durchlauf)";
            }
            return shownTheme + " — " + bandLabel(fromBand) + " → " + bandLabel(toBand)
                    + " (n=" + n + " je Durchlauf)";
        }

        private static String bandLabel(String band) {
            switch (band) {
                case "Strong start": return "Starker Start";
                case "Developing": return "In Entwicklung";
                case "Starting point": return "Ausgangspunkt";
                case "No answers yet": return "Noch keine Antworten";
                default: return band;
            }
        }
    }

    /**
     * Benchmark comparison vs the learner's own baseline, theme by theme.
     * Bands only — with n this small, a score delta would be fake precision.
     * The caller must show {@link #SAME_ITEMS_CAVEAT} alongside.
     */
    static List<Movement> compareToBaseline(Profile baseline, Profile latest) {
        List<Movement> out = new ArrayList<>();
        if (baseline == null || latest == null) return out;
        for (Line now : latest.themes) {
            Line then = baseline.themeLine(now.name);
            if (then == null) continue;
            out.add(new Movement(now.name, then.band(), now.band(), Math.min(then.n, now.n)));
        }
        return out;
    }
}
