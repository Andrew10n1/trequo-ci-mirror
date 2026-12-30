package com.pitchcraft.coach;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Practice built from a clip, not more information about it. Everything here is pure logic over
 * the events the coach logged around the clip (type, team, zone, minute) — no Android imports,
 * no network, no footage. Event types are free text the coach typed while logging, so the
 * matching is keyword-based and every path has a fallback: a clip with no usable events still
 * produces a drill, it just recreates the moment instead of naming it.
 *
 * Three things a clip becomes:
 * <ul>
 * <li>a drill to run on the pitch, derived from the dominant event near the clip, with a
 * checkable outcome ("stop the attack 3 times out of 5") so the coach knows whether it worked;</li>
 * <li>a quiz on what happens next — the first logged event after the clip's minute, with the
 * answer hidden until the coach predicts it;</li>
 * <li>a decision to defend — three ways to answer the moment, each checked against the coach's
 * own game model ("your model says …" or "your model says nothing here"), recorded as evidence.</li>
 * </ul>
 * Deepening 4 (4 Dec 2026): more drill variants (the clip can offer a drill per distinct moment
 * it contains, not just the dominant one), a harder three-event quiz chain, and decisions with
 * real consequences — a chosen answer can be written into the game model as a principle (and
 * the model is saved), with a pitch task to test it, instead of only being recorded.
 * Recording is deliberately not done here: the screens write a {@link PracticalPortfolio.LabEntry}
 * when the coach finishes the drill, answers the quiz or records the decision, so nothing is
 * counted that the coach did not actually do.
 *
 * Ported to main 4 Dec 2026 (audit fix #5, branch audit-fixes-practice) from
 * match-game-lab-improvements @ 41eea56f, with the Game Model set-piece phase (6th phase)
 * ported alongside it, so the "opponentOverload" trigger the decisions use exists in the
 * engine. {@link #applyDecision} still refuses an unknown trigger or action in words
 * instead of letting {@code Model.add} throw — a decision screen must never crash on an
 * option the app itself offered.
 */
final class ClipPractice {

    /** A drill the coach can run on the pitch, derived from one clip. */
    static final class Drill {
        final String title;
        /** Concrete setup: numbers, space, starting point — enough to run it without inventing it. */
        final String setup;
        /** How many times to run it. */
        final String reps;
        /** The checkable outcome: how the coach knows whether it worked. */
        final String checkableOutcome;
        /** What the drill is built from, e.g. "3 shots by them, 61'–67'". */
        final String source;

        Drill(String title, String setup, String reps, String checkableOutcome, String source) {
            this.title = title;
            this.setup = setup;
            this.reps = reps;
            this.checkableOutcome = checkableOutcome;
            this.source = source;
        }
    }

    /** The "what happens next" quiz for one clip: the answer and the options to offer. */
    static final class Quiz {
        /** The first logged event after the clip's minute — the answer, hidden until predicted. */
        final MatchDataReport.Event answer;
        /** Distinct event types from the log, answer's type first, at most four. Fewer than two
         * means the log has no variety to quiz on. */
        final List<String> options;

        Quiz(MatchDataReport.Event answer, List<String> options) {
            this.answer = answer;
            this.options = options;
        }
    }

    /** One way to answer the moment in a clip decision. */
    static final class DecisionOption {
        final String label;
        final String phase;
        /** The trigger the answer is written under when it is committed to the game model. Every
         * option's trigger fits its phase ({@link GameLabEngine#triggerFitsPhase}), so committing
         * never writes a principle the app's own validation would flag as wrong-phase. */
        final String trigger;
        final String action;
        /** Why a coach would pick this, in one line. */
        final String why;

        DecisionOption(String label, String phase, String trigger, String action, String why) {
            this.label = label;
            this.phase = phase;
            this.trigger = trigger;
            this.action = action;
            this.why = why;
        }
    }

    /** The "what happens next" quiz, harder: the next three logged events in a row, each with its
     * own options drawn from the event types actually in this log. */
    static final class QuizChain {
        /** The next events after the clip's minute, in minute order — at most three. */
        final List<MatchDataReport.Event> steps;
        /** Options per step, each list holding that step's answer type first, at most four. */
        final List<List<String>> options;

        QuizChain(List<MatchDataReport.Event> steps, List<List<String>> options) {
            this.steps = steps;
            this.options = options;
        }

        int length() { return steps.size(); }
    }

    /** A clip turned into a decision: the situation, the question, three options. */
    static final class Decision {
        final String situation;
        final String question;
        final List<DecisionOption> options = new ArrayList<>();

        Decision(String situation, String question) {
            this.situation = situation;
            this.question = question;
        }
    }

    /** All logged events as {@link MatchDataReport.Event}s, in log order. Minutes of 0 mean unlogged. */
    static List<MatchDataReport.Event> allEvents(JSONArray events) {
        List<MatchDataReport.Event> out = new ArrayList<>();
        if (events == null) return out;
        for (int i = 0; i < events.length(); i++) {
            org.json.JSONObject o = events.optJSONObject(i);
            if (o == null) continue;
            out.add(new MatchDataReport.Event(o.optString("type"), o.optString("team"),
                    o.optString("zone"), o.optInt("minute", 0)));
        }
        return out;
    }

    /** "63' · shot · them · final third" — the one-line read of a logged event. */
    static String eventLine(MatchDataReport.Event e) {
        String type = e.type == null || e.type.trim().isEmpty() ? "event" : e.type.trim();
        String zone = e.zone == null || e.zone.trim().isEmpty() ? "" : " · " + e.zone.trim();
        return e.minute + "' · " + type + " · " + e.team + zone;
    }

    static String norm(String type) {
        return type == null ? "" : type.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * The dominant event near the clip: the most frequent normalized type in the nearby list;
     * ties go to the event nearest the clip's minute. Null when there is nothing usable nearby.
     */
    static MatchDataReport.Event dominant(List<MatchDataReport.Event> nearby, int clipMinute) {
        if (nearby == null || nearby.isEmpty()) return null;
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (MatchDataReport.Event e : nearby) {
            String t = norm(e.type);
            if (t.isEmpty()) continue;
            counts.put(t, counts.containsKey(t) ? counts.get(t) + 1 : 1);
        }
        if (counts.isEmpty()) return null;
        String best = null;
        int bestCount = 0;
        int bestDist = Integer.MAX_VALUE;
        for (MatchDataReport.Event e : nearby) {
            String t = norm(e.type);
            if (t.isEmpty()) continue;
            int c = counts.get(t);
            int d = clipMinute > 0 ? Math.abs(e.minute - clipMinute) : 0;
            if (c > bestCount || (c == bestCount && d < bestDist)) {
                best = t;
                bestCount = c;
                bestDist = d;
            }
        }
        for (MatchDataReport.Event e : nearby) if (best.equals(norm(e.type))) return e;
        return null;
    }

    /**
     * A drill from the clip's nearby events. The dominant event names the drill; the team decides
     * whose side of it the coach practices. With no usable events the drill recreates the moment
     * itself — the clip is the starting point either way, and every drill ends in a checkable
     * outcome, never in "watch it again".
     */
    static Drill deriveDrill(List<MatchDataReport.Event> nearby, int clipMinute) {
        MatchDataReport.Event dom = dominant(nearby, clipMinute);
        if (dom == null) {
            return new Drill("Recreate the moment",
                    "Set up the moment from the clip on the pitch with the same numbers you see in it, and run it live.",
                    "Run it 5 times, then swap the roles.",
                    "The defending side stops the attack 3 times out of 5 — count it, do not guess it.",
                    clipMinute > 0 ? "No events logged near " + clipMinute + "'" : "No events logged near this clip");
        }
        String type = norm(dom.type);
        boolean theirs = "them".equals(dom.team);
        int count = 0;
        int first = Integer.MAX_VALUE, last = 0;
        for (MatchDataReport.Event e : nearby) {
            if (!type.equals(norm(e.type))) continue;
            count++;
            if (e.minute > 0) { first = Math.min(first, e.minute); last = Math.max(last, e.minute); }
        }
        String source = count + " × " + type + (theirs ? " by them" : " by us")
                + (first == Integer.MAX_VALUE ? "" : ", " + first + "'–" + last + "'");
        // "goal kick" contains "goal", so it is matched before the shot branch below.
        if (type.contains("goal kick") || type.contains("keeper") || type.contains("goalkeeper")) {
            if (theirs) return new Drill("Press the goal kick",
                    "Their keeper has the ball. Front two cut the lanes to the centre-backs; the midfield steps up behind them and the far side stays compact.",
                    "Run it 6 times, 3 from each side.",
                    "Force the ball long or win it 4 times out of 6 — count the press forcing the long ball.",
                    source);
            return new Drill("Build out from the keeper",
                    "Keeper plus back line against two pressers, with a holding midfielder dropping to make the extra player. Play through or go long only once the press is beaten.",
                    "Run it 6 times, 3 from each side.",
                    "Reach the midfield facing forward 4 times out of 6 — count the clean exits.",
                    source);
        }
        if (type.contains("shot") || type.contains("goal")) {
            if (theirs) return new Drill("Defend the shot: close the shooter",
                    "Attackers 4v3 in and around the box, ball fed from wide. The nearest defender closes the shooter at pace; the others cut the cut-back.",
                    "Run it 6 times, 3 from each side.",
                    "The shooter is closed down before the shot 4 times out of 6 — count the blocked or rushed shots.",
                    source);
            return new Drill("Finish it: one touch in the box",
                    "Attackers 4v3, ball fed from wide. First-time finish or one touch and shoot — no extra touches in the box.",
                    "Run it 6 times, 3 from each side.",
                    "Score or force a save 4 times out of 6 — count the finishes on target.",
                    source);
        }
        if (type.contains("cross")) {
            if (theirs) return new Drill("Defend the cross: attack the ball",
                    "Winger crosses from each side against a back four plus a holding midfielder. One defender attacks the ball, the rest pick up runners.",
                    "Run it 6 times, 3 from each side.",
                    "Win the first contact 4 times out of 6 — count who gets to the ball first.",
                    source);
            return new Drill("Attack the cross: arrive in the box",
                    "Winger crosses from each side. Two runners attack the near and far post, one arrives late at the edge for the second ball.",
                    "Run it 6 times, 3 from each side.",
                    "Get a first-time finish on target 3 times out of 6 — count the attempts, not the goals.",
                    source);
        }
        if (type.contains("through") || type.contains("offside")) {
            if (theirs) return new Drill("Hold the line: spring the trap",
                    "Back four against two runners and a passer. The line steps up together the moment the pass is played; the keeper sweeps behind.",
                    "Run it 8 times, 4 from each side.",
                    "Catch them offside or force the pass backwards 5 times out of 8 — count the traps that work.",
                    source);
            return new Drill("Beat the line: timed runs",
                    "A passer against a back four, with two runners timing their run behind the line. The run starts as the passer shapes to play, never before.",
                    "Run it 8 times, 4 from each side.",
                    "Time the run onside and receive facing goal 5 times out of 8 — count the clean breaks.",
                    source);
        }
        if (type.contains("counter") || type.contains("break")) {
            return new Drill("Win it and break in three passes",
                    "Small-sided game, 5v5. The moment the ball is won, the team breaks forward and must shoot or reach the final third within three passes — no sideways recycling.",
                    "Play 4 × 3 minutes.",
                    "Reach a shot or the final third within three passes 4 times per game — count the breaks, not the passes.",
                    source);
        }
        if (type.contains("throw")) {
            if (theirs) return new Drill("Squeeze the throw",
                    "Opposition throw in their own half. The nearest player presses the thrower, the rest lock the short options and leave only the long throw.",
                    "Run it 6 times, 3 from each side.",
                    "Force the long throw or win the ball 4 times out of 6 — count the throws that go long.",
                    source);
            return new Drill("Quick throw, keep it",
                    "Your throw, deep in your own half. A short option shows first, a second runner offers the switch — the throw is taken within three seconds, every time.",
                    "Run it 6 times, 3 from each side.",
                    "Keep the ball after the throw 5 times out of 6 — count the throws that stay yours.",
                    source);
        }
        if (type.contains("clearance") || type.contains("clear")) {
            return new Drill("Win the second ball",
                    "A long ball is cleared into midfield. Two midfielders from each side arrive for the loose ball; the winner must play forward first time.",
                    "Run it 8 times.",
                    "Win the second ball and play forward 5 times out of 8 — count the second balls won, not the clearances.",
                    source);
        }
        if (type.contains("header") || type.contains("aerial")) {
            if (theirs) return new Drill("Win the first header",
                    "Long balls into a back four plus a holding midfielder. One defender attacks the ball in the air, the rest pick up the second ball.",
                    "Run it 6 times.",
                    "Win the first header 4 times out of 6 — count who gets to the ball first.",
                    source);
            return new Drill("Attack the first header",
                    "Long balls to a target player with two runners off him. The target wins the header and lays it off; the runners arrive for the second ball.",
                    "Run it 6 times.",
                    "Win the header and keep the second ball 4 times out of 6 — count the attacks that follow.",
                    source);
        }
        if (type.contains("press")) {
            if (theirs) return new Drill("Set the pressing trap",
                    "Opposition build-up 5v4. Show them one side, then spring the trap the moment the ball goes there — one goes, the rest lock the lanes.",
                    "Run it 6 times.",
                    "Force the ball backwards or win it 4 times out of 6 — count the forced errors.",
                    source);
            return new Drill("Escape the press",
                    "Build-up 5v4 against a pressing side. Third-man runs and one-touch combinations to beat the first line, with the keeper as the free player.",
                    "Run it 6 times.",
                    "Beat the first line cleanly 4 times out of 6 — count the passes that reach the midfield facing forward.",
                    source);
        }
        if (type.contains("turnover") || type.contains("loss") || type.contains("lost") || type.contains("intercept")) {
            return new Drill("Win it back in five seconds",
                    "Small-sided game, 5v5 in a tight area. The moment possession is lost, the nearest two players press the ball and the rest cut the forward pass.",
                    "Play 4 × 3 minutes.",
                    "Win the ball back within five seconds at least 5 times per game — count the recoveries out loud.",
                    source);
        }
        if (type.contains("tackle") || type.contains("duel")) {
            return new Drill("Win the duel, keep the shape",
                    "1v1 duels across a channel with a recovering defender behind. Win the ball without diving in; if beaten, the cover takes over.",
                    "Run it 8 times, each player defends twice.",
                    "Win the duel or force the attacker backwards 5 times out of 8 — count the outcomes, not the effort.",
                    source);
        }
        if (type.contains("foul") || type.contains("corner") || type.contains("set piece") || type.contains("free kick")) {
            return new Drill("Set piece: own it, both ways",
                    "Set up the exact set piece from the clip — same taker side, same runners. Defend it once, attack it once, then swap.",
                    "Run it 4 times each way.",
                    "Defending: win the first contact 3 times out of 4. Attacking: get a finish on target twice out of 4.",
                    source);
        }
        if (type.contains("save")) {
            return new Drill("Second ball after the save",
                    "Shooter against the keeper from the edge of the box, two attackers and two defenders arriving for the rebound. The keeper parries wide on purpose.",
                    "Run it 6 times.",
                    "Win the second ball 4 times out of 6 — count who reacts first, not who shouts loudest.",
                    source);
        }
        if (type.contains("pass")) {
            if (theirs) return new Drill("Press the trigger pass",
                    "Opposition build-up 5v4. The press starts the moment the trigger pass goes to a wide player or back to the keeper — one goes, the rest lock the lanes.",
                    "Run it 6 times.",
                    "Force the ball backwards or win it 4 times out of 6 — count the forced errors.",
                    source);
            return new Drill("Play through the press",
                    "Build-up 5v4 against a pressing side. Third-man runs and one-touch combinations to beat the first line — no long ball unless the press is beaten.",
                    "Run it 6 times.",
                    "Beat the first line cleanly 4 times out of 6 — count the passes that reach the midfield facing forward.",
                    source);
        }
        return new Drill("Recreate the moment: " + type,
                "Set up the moment from the clip on the pitch with the same numbers you see in it — " + source + " — and run it live.",
                "Run it 5 times, then swap the roles.",
                "The side practising the moment succeeds 3 times out of 5 — count it, do not guess it.",
                source);
    }

    /**
     * One drill per distinct moment in the clip, in first-seen order, at most three — so the
     * coach can practise a different moment from the same clip instead of only the dominant one.
     * Each drill is built from that type's own events, so its source count is honest. Empty when
     * there are no usable events; {@link #deriveDrill} still covers that case with its fallback.
     */
    static List<Drill> drillVariants(List<MatchDataReport.Event> nearby, int clipMinute) {
        List<Drill> out = new ArrayList<>();
        if (nearby == null) return out;
        List<String> seen = new ArrayList<>();
        for (MatchDataReport.Event e : nearby) {
            String t = norm(e.type);
            if (t.isEmpty() || seen.contains(t)) continue;
            if (seen.size() >= 3) break;
            seen.add(t);
        }
        for (String t : seen) {
            List<MatchDataReport.Event> sub = new ArrayList<>();
            for (MatchDataReport.Event e : nearby) if (t.equals(norm(e.type))) sub.add(e);
            out.add(deriveDrill(sub, clipMinute));
        }
        return out;
    }

    /**
     * The first logged event after the clip's minute — the answer to "what happens next". Null
     * when the clip has no minute tagged or nothing is logged after it.
     */
    static MatchDataReport.Event nextEvent(List<MatchDataReport.Event> all, int clipMinute) {
        if (all == null || clipMinute <= 0) return null;
        MatchDataReport.Event best = null;
        for (MatchDataReport.Event e : all) {
            if (e.minute <= clipMinute) continue;
            if (best == null || e.minute < best.minute) best = e;
        }
        return best;
    }

    /**
     * The quiz for a clip: the next event plus the options. The options are the distinct event
     * types actually in this log, the answer's type first, at most four — so the quiz can only ask
     * about kinds of play this match really had. Null when there is no next event; an options list
     * under two means the log has no variety to quiz on.
     */
    static Quiz quiz(List<MatchDataReport.Event> all, int clipMinute) {
        MatchDataReport.Event answer = nextEvent(all, clipMinute);
        if (answer == null) return null;
        List<String> options = new ArrayList<>();
        String answerType = norm(answer.type);
        if (!answerType.isEmpty()) options.add(answerType);
        for (MatchDataReport.Event e : all) {
            String t = norm(e.type);
            if (t.isEmpty() || options.contains(t)) continue;
            if (options.size() >= 4) break;
            options.add(t);
        }
        return new Quiz(answer, options);
    }

    /** True when the predicted type is the type of the event that actually happened next. */
    static boolean isCorrect(String predicted, MatchDataReport.Event answer) {
        if (answer == null) return false;
        return norm(predicted).equals(norm(answer.type));
    }

    /**
     * The harder quiz: the next three logged events after the clip's minute, in minute order.
     * Each step's options are the distinct event types actually in this log, the answer's type
     * first, at most four — so a step can only ask about kinds of play this match really had,
     * and the distractors are real moments from the same match, not invented ones. Null when
     * there is no next event at all. A chain of fewer than three steps means the log runs out;
     * the screen says how many steps there are instead of inventing more.
     */
    static QuizChain quizChain(List<MatchDataReport.Event> all, int clipMinute) {
        if (all == null || clipMinute <= 0) return null;
        List<MatchDataReport.Event> after = new ArrayList<>();
        for (MatchDataReport.Event e : all) if (e.minute > clipMinute) after.add(e);
        if (after.isEmpty()) return null;
        // Stable sort by minute: log order breaks ties, so the chain follows the log.
        for (int i = 1; i < after.size(); i++) {
            MatchDataReport.Event key = after.get(i);
            int j = i - 1;
            while (j >= 0 && after.get(j).minute > key.minute) { after.set(j + 1, after.get(j)); j--; }
            after.set(j + 1, key);
        }
        List<MatchDataReport.Event> steps = new ArrayList<>();
        for (int i = 0; i < after.size() && steps.size() < 3; i++) steps.add(after.get(i));
        List<List<String>> options = new ArrayList<>();
        for (MatchDataReport.Event step : steps) {
            List<String> opts = new ArrayList<>();
            String answerType = norm(step.type);
            if (!answerType.isEmpty()) opts.add(answerType);
            for (MatchDataReport.Event e : all) {
                String t = norm(e.type);
                if (t.isEmpty() || opts.contains(t)) continue;
                if (opts.size() >= 4) break;
                opts.add(t);
            }
            options.add(opts);
        }
        return new QuizChain(steps, options);
    }

    /** How many of the chain's steps the predictions get right, in step order. Null-safe. */
    static int chainScore(List<String> predictions, QuizChain chain) {
        if (chain == null || predictions == null) return 0;
        int score = 0;
        for (int i = 0; i < chain.steps.size() && i < predictions.size(); i++) {
            if (isCorrect(predictions.get(i), chain.steps.get(i))) score++;
        }
        return score;
    }

    /**
     * A clip turned into a decision. The dominant nearby event decides whose moment it is: their
     * attack means the coach defends it, our moment means the coach uses it. With no usable events
     * the decision is the generic one — defend the moment in front of you. Each option names the
     * phase and action it would write into the game model, so the screen can check it against the
     * model the coach actually holds.
     */
    static Decision decision(List<MatchDataReport.Event> nearby, int clipMinute, String clipLabel) {
        MatchDataReport.Event dom = dominant(nearby, clipMinute);
        String where = clipMinute > 0 ? "At " + clipMinute + "'" : "In this clip";
        String name = clipLabel == null || clipLabel.trim().isEmpty() ? "this clip" : clipLabel.trim();
        StringBuilder situation = new StringBuilder(where + ", " + name + ".");
        if (dom != null) {
            situation.append(" Near it you logged: ");
            int shown = 0;
            for (MatchDataReport.Event e : nearby) {
                if (shown >= 3) break;
                if (shown > 0) situation.append("; ");
                situation.append(eventLine(e));
                shown++;
            }
            situation.append(".");
        } else {
            situation.append(" Nothing is logged near it, so the clip itself is the evidence.");
        }
        Decision d;
        if (dom != null && "them".equals(dom.team)) {
            d = new Decision(situation.toString(), "They are coming at you — what do you do?");
            d.options.add(new DecisionOption("Press the ball", "defend", "backPass", "press",
                    "Jump on the trigger and win it high — but only if the cover behind you holds."));
            d.options.add(new DecisionOption("Drop into a low block", "defend", "opponentTurns", "dropBlock",
                    "Give up the space in front of you and protect the box — safe, but they keep the ball."));
            d.options.add(new DecisionOption("Counter-press the moment it is lost", "transDef", "ballLoss", "counterPress",
                    "Win it back in the first five seconds — high reward, and a break behind you if it fails."));
        } else if (dom != null && "us".equals(dom.team)) {
            d = new Decision(situation.toString(), "You have the moment — what do you do with it?");
            d.options.add(new DecisionOption("Overload the ball side", "attack", "wideReceiver", "overload",
                    "Commit numbers where the ball is and break them down on that side."));
            d.options.add(new DecisionOption("Switch play", "attack", "opponentOverload", "switchPlay",
                    "Move them sideways and attack the space they leave on the far side."));
            d.options.add(new DecisionOption("Counter directly", "transAtt", "ballWon", "directCounter",
                    "Go straight at goal before they recover — fast, and the ball is gone if it breaks down."));
        } else {
            d = new Decision(situation.toString(), "What do you do with this moment?");
            d.options.add(new DecisionOption("Press the ball", "defend", "backPass", "press",
                    "Jump on the trigger and win it high — but only if the cover behind you holds."));
            d.options.add(new DecisionOption("Drop into a low block", "defend", "opponentTurns", "dropBlock",
                    "Give up the space in front of you and protect the box — safe, but they keep the ball."));
            d.options.add(new DecisionOption("Keep the ball", "attack", "opponentOverload", "holdPossession",
                    "Take the sting out of the moment and make them chase — safe, but nothing happens."));
        }
        return d;
    }

    /**
     * The data check on a decision: what the coach's own game model already says about the chosen
     * action in its phase. A principle with that action is quoted; anything else is stated plainly
     * — the model saying nothing is itself the finding, and the honest next step is to add the
     * principle or defend the gap to Coach K.
     */
    static String modelSays(GameLabEngine.Model model, String phase, String action) {
        if (model == null) return "No game model is saved yet, so there is nothing to check this against.";
        List<GameLabEngine.Principle> principles = model.principles.get(phase);
        if (principles == null) return "Your model says nothing about this in " + phase
                + " — either add a principle for it, or defend the gap to Coach K.";
        for (GameLabEngine.Principle p : principles) {
            if (p.action.equals(action)) return "Your model says: " + p.text();
        }
        return "Your model says nothing about this in " + GameLabEngine.phaseName(phase)
                + " — either add a principle for it, or defend the gap to Coach K.";
    }

    /**
     * The consequence of a decision: write the chosen answer into the game model as a principle,
     * so the decision changes something instead of only being recorded. Returns what happened in
     * plain words — added, already there (nothing duplicated), or cannot be written because the
     * trigger does not fit the phase. The caller saves the model only when the result starts
     * with "Added to". Every option's trigger fits its phase, so the third case should not happen
     * for options built by {@link #decision}; it is the guard for anything else.
     */
    static String applyDecision(GameLabEngine.Model model, DecisionOption option) {
        if (model == null || option == null) return "No game model is saved yet, so there is nothing to write this into.";
        if (!model.principles.containsKey(option.phase)) return "Unknown phase " + option.phase + " — nothing was written.";
        for (GameLabEngine.Principle p : model.principles.get(option.phase)) {
            if (p.trigger.equals(option.trigger) && p.action.equals(option.action)) {
                return "Already in your model: " + p.text() + " Nothing was added.";
            }
        }
        // Main's Model.add throws on an unknown trigger or action; refuse in words instead —
        // a decision screen must never crash on an option the app itself offered.
        if (GameLabEngine.indexOf(GameLabEngine.TRIGGERS, option.trigger) < 0
                || GameLabEngine.indexOf(GameLabEngine.ACTIONS, option.action) < 0) {
            return "This answer cannot be written into " + GameLabEngine.phaseName(option.phase)
                    + " as a principle — the game model has no trigger or action for it yet.";
        }
        if (!GameLabEngine.triggerFitsPhase(option.phase, option.trigger)) {
            return "This answer cannot be written into " + GameLabEngine.phaseName(option.phase)
                    + " as a principle — that moment belongs in "
                    + GameLabEngine.fittingPhaseNames(option.trigger) + ".";
        }
        model.add(option.phase, option.trigger, option.action);
        GameLabEngine.Principle added = new GameLabEngine.Principle(option.trigger, option.action);
        return "Added to " + GameLabEngine.phaseName(option.phase) + ": " + added.text()
                + " Test it in the next session — " + practiceTaskFor(option);
    }

    /**
     * The pitch task that tests a committed decision: the coach runs the principle live and
     * counts the outcome, so the new principle earns its place instead of sitting in the model
     * untested. One task per action; anything else recreates the moment from the clip.
     */
    static String practiceTaskFor(DecisionOption option) {
        if (option == null) return "Run the moment from the clip live, with the roles swapped after five reps, and count the outcomes.";
        switch (option.action) {
            case "press":
                return "Set the pressing trigger in a 5v4 build-up game: the first presser goes the moment the back pass is played, and count how often the ball is won or forced backwards.";
            case "dropBlock":
                return "Defend your box 6v5 for ten minutes: the block drops the moment they turn, and count how many attacks end without a shot.";
            case "counterPress":
                return "Play 5v5 in a tight area: the nearest two press the moment the ball is lost, and count the recoveries inside five seconds.";
            case "overload":
                return "Run a 4v3 overload on one side: the ball goes wide, numbers commit, and count the cut-backs created.";
            case "switchPlay":
                return "Play 6v5: the moment they overload one side, switch it, and count the attacks that reach the far side facing forward.";
            case "directCounter":
                return "From a turnover in their half, break in three passes or fewer — count the breaks that end in a shot.";
            case "holdPossession":
                return "Keep the ball 6v4 for three minutes after they overload one side — count the times the ball is kept for eight passes or more.";
            default:
                return "Run the moment from the clip live, with the roles swapped after five reps, and count the outcomes.";
        }
    }
}
