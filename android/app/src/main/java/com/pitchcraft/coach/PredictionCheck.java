package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Grounded prediction checks (P0-8, 5 Dec 2026): freeze a moment in a real match,
 * predict what happens next, score the prediction deterministically against the
 * actual event stream. Pure Java; operates on {@link StatsBombStore.Event} lists.
 *
 * <p>Three check types, all scored against the shot/goal stream of the event list:
 * <ul>
 *   <li>{@code NEXT_SHOT_TEAM} — which team takes the next shot after the freeze.</li>
 *   <li>{@code NEXT_SHOT_OUTCOME} — what happens to the next shot (Goal / Saved /
 *       Off T / Blocked / Wayward, whichever outcomes the stream actually holds).</li>
 *   <li>{@code NEXT_GOAL_TEAM} — which team scores the next goal (a Shot with outcome
 *       Goal) after the freeze.</li>
 * </ul>
 *
 * <p>Honest limits — read before building on this:
 * <ul>
 *   <li>The bundled sample is TRIMMED (78 of 2,978 events), so adjacency in the file
 *       is not adjacency in the match (see {@link StatsBombScenarios}). No check type
 *       reads the next pass or carry, because those are incomplete in a trimmed
 *       sample. Shots and shot-goals ARE complete in the bundled France v Croatia
 *       2018 final sample: 23 shots (France 8, Croatia 15) and 5 shot-goals, with
 *       total provider xG 2.578 — the match totals — so the next shot and the next
 *       shot-goal in the stream are the next shot and the next shot-goal of the
 *       match, not just of the sample. The tests pin those totals.</li>
 *   <li>The own-goal blind spot: France scored 4 in the match but only 3 of them
 *       were shots, so one goal (the Mandžukić own goal) is invisible to every
 *       check built on the shot stream. {@code NEXT_GOAL_TEAM} therefore offers
 *       freeze points only at or after the first shot-goal in the stream — earlier
 *       freeze points would score the learner against the next shot-goal when the
 *       real next goal was the own goal. The freeze rule is stream-only (no
 *       hard-coded minute), and the scope note says so.</li>
 *   <li>Base rates are computed from the stream itself (see {@link #baseRate}): the
 *       share of valid freeze points where an answer is the true one. Guessing the
 *       most common answer scores the base rate; a rolling rate above it is the
 *       skill signal. Base rates on this sample are skewed — e.g. the next shot is
 *       Croatia's on 69 of 77 freeze points, because the first 55 freeze points all
 *       resolve to the same first shot (Vida, 20:51). That is the truth of the
 *       trimmed sample, not a bug; the record states it.</li>
 * </ul>
 *
 * <p>A freeze point is a 0-based position in the parsed event list. The learner sees
 * the match up to and including that event; the prediction is about events after it.
 * {@link #resolve} returns "" when the freeze point is invalid or nothing of the
 * asked kind follows it, and a prediction is never correct then.
 *
 * <p>Lane 6 — Data Depth (11 Dec 2026) adds two check types (FEAT-15), both scored
 * against the same event stream and the same base-rate rule:
 * <ul>
 *   <li>{@code NEXT_EVENT_TYPE} — what type is the next event after the freeze
 *       (Pass, Carry, Shot, …). FULL STREAM ONLY: a trimmed sample drops most
 *       events, so adjacency in the file is not adjacency in the match, and a
 *       "next event" read off a sample would be wrong. Every method takes a
 *       {@code fullStream} flag; with {@code false} this type offers no freeze
 *       points and resolves to "". Callers pass {@link #isFullStream} on the
 *       stored match. The three older types are unaffected: shots and shot-goals
 *       are complete in the bundled sample, so they keep their old behaviour
 *       with either flag value.</li>
 *   <li>{@code NEXT_SHOT_XG_OVER_UNDER} — is the provider xG of the next shot
 *       over or under the median provider xG of this stream's shots
 *       ({@link #xgThreshold})? Answers are the stable tokens {@link #OVER} and
 *       {@link #UNDER}; a UI localises them (strings prediction_xg_over /
 *       prediction_xg_under). Only shots WITH a provider xG count as "the next
 *       shot"; a shot without one is skipped, never guessed at. A tie at exactly
 *       the median resolves to Under, and the base rate carries that choice, so
 *       the two base rates still sum to 1.0 over the freeze points.</li>
 * </ul>
 *
 * <p>Rolling rates are scored in {@link PredictionCheckStore} and read against the
 * base rate in {@link PredictionCheckSignal}: a rate only counts as a signal once
 * at least {@link PredictionCheckSignal#MIN_ATTEMPTS_FOR_SIGNAL} predictions of
 * that type are in.
 */
final class PredictionCheck {

    /** The check types: the three P0-8 types, plus the two Lane 6 types. */
    enum Type {
        NEXT_SHOT_TEAM,
        NEXT_SHOT_OUTCOME,
        NEXT_GOAL_TEAM,
        NEXT_EVENT_TYPE,
        NEXT_SHOT_XG_OVER_UNDER
    }

    /** No answer: invalid freeze point, or nothing of the asked kind follows it. */
    static final String NO_ANSWER = "";

    /** Stable answer tokens for NEXT_SHOT_XG_OVER_UNDER (a UI localises them). */
    static final String OVER = "Over";
    static final String UNDER = "Under";

    private PredictionCheck() {
    }

    static boolean isShot(StatsBombStore.Event e) {
        return e != null && "Shot".equals(e.type);
    }

    static boolean isGoal(StatsBombStore.Event e) {
        return StatsBombStore.isGoal(e);
    }

    /** Last list position holding a Shot, or -1 when the list holds no shot. */
    static int lastShotPosition(List<StatsBombStore.Event> events) {
        if (events == null) return -1;
        for (int i = events.size() - 1; i >= 0; i--) {
            if (isShot(events.get(i))) return i;
        }
        return -1;
    }

    /** First list position holding a goal (a Shot with outcome Goal), or -1. */
    static int firstGoalPosition(List<StatsBombStore.Event> events) {
        if (events == null) return -1;
        for (int i = 0; i < events.size(); i++) {
            if (isGoal(events.get(i))) return i;
        }
        return -1;
    }

    /** Last list position holding a goal, or -1 when the list holds no goal. */
    static int lastGoalPosition(List<StatsBombStore.Event> events) {
        if (events == null) return -1;
        for (int i = events.size() - 1; i >= 0; i--) {
            if (isGoal(events.get(i))) return i;
        }
        return -1;
    }

    /**
     * True when a stored match holds its full event stream: not the trimmed
     * sample, a known full count, and at least that many events stored. Only a
     * full stream may back NEXT_EVENT_TYPE — adjacency in a trimmed sample is
     * not adjacency in the match.
     */
    static boolean isFullStream(StatsBombStore.Match match) {
        return match != null && !match.sample && match.totalEvents > 0
                && match.events.size() >= match.totalEvents;
    }

    /**
     * The median provider xG of the stream's shots that carry one, or -1 when no
     * shot has a provider xG. The median — not a fixed number — so the
     * over/under line follows the match: a 0.06 xG shot is a good chance in a
     * cagey game and a poor one in a shootout. Even count takes the mean of the
     * two middle values. On the bundled sample the median is 0.055 (23 shots,
     * total provider xG 2.578).
     */
    static double xgThreshold(List<StatsBombStore.Event> events) {
        if (events == null) return -1.0;
        List<Double> xgs = new ArrayList<>();
        for (StatsBombStore.Event e : events) {
            if (e != null && isShot(e) && e.xg != null) xgs.add(e.xg.doubleValue());
        }
        if (xgs.isEmpty()) return -1.0;
        Collections.sort(xgs);
        int n = xgs.size();
        if (n % 2 == 1) return xgs.get(n / 2);
        return (xgs.get(n / 2 - 1) + xgs.get(n / 2)) / 2.0;
    }

    /** First position after the freeze holding a Shot with a provider xG, or -1. */
    static int nextXgShotPosition(List<StatsBombStore.Event> events, int freezePosition) {
        if (events == null) return -1;
        for (int i = freezePosition + 1; i < events.size(); i++) {
            StatsBombStore.Event e = events.get(i);
            if (isShot(e) && e.xg != null) return i;
        }
        return -1;
    }

    /** Last list position holding a Shot with a provider xG, or -1. */
    static int lastXgShotPosition(List<StatsBombStore.Event> events) {
        if (events == null) return -1;
        for (int i = events.size() - 1; i >= 0; i--) {
            StatsBombStore.Event e = events.get(i);
            if (isShot(e) && e.xg != null) return i;
        }
        return -1;
    }

    /** First position after the freeze holding any event, or -1. */
    static int nextEventPosition(List<StatsBombStore.Event> events, int freezePosition) {
        if (events == null) return -1;
        for (int i = freezePosition + 1; i < events.size(); i++) {
            if (events.get(i) != null) return i;
        }
        return -1;
    }

    /**
     * Valid freeze positions for a check type, in list order. NEXT_SHOT_* takes every
     * position before the last shot; NEXT_GOAL_TEAM takes positions from the first
     * goal up to (not including) the last goal — the stream-only form of the
     * own-goal blind-spot rule (see the class note). Null or empty input, a null
     * type, or a stream with nothing to predict all give an empty list, never a
     * crash. The two Lane 6 types live in the {@code fullStream} overload; this
     * method keeps the P0-8 behaviour (NEXT_EVENT_TYPE offers nothing without a
     * full stream, NEXT_SHOT_XG_OVER_UNDER behaves the same either way).
     */
    static List<Integer> freezePositions(List<StatsBombStore.Event> events, Type type) {
        return freezePositions(events, type, false);
    }

    /**
     * Valid freeze positions with the stream's completeness stated.
     * NEXT_EVENT_TYPE offers every position before the last event, but only on a
     * full stream; NEXT_SHOT_XG_OVER_UNDER offers every position before the last
     * shot that carries a provider xG.
     */
    static List<Integer> freezePositions(List<StatsBombStore.Event> events, Type type,
                                         boolean fullStream) {
        List<Integer> out = new ArrayList<>();
        if (events == null || type == null) return out;
        switch (type) {
            case NEXT_SHOT_TEAM:
            case NEXT_SHOT_OUTCOME: {
                int lastShot = lastShotPosition(events);
                for (int i = 0; i < lastShot; i++) out.add(i);
                return out;
            }
            case NEXT_GOAL_TEAM: {
                int firstGoal = firstGoalPosition(events);
                int lastGoal = lastGoalPosition(events);
                if (firstGoal < 0 || lastGoal < 0) return out;
                for (int i = firstGoal; i < lastGoal; i++) out.add(i);
                return out;
            }
            case NEXT_EVENT_TYPE: {
                if (!fullStream) return out;
                for (int i = 0; i < events.size() - 1; i++) out.add(i);
                return out;
            }
            case NEXT_SHOT_XG_OVER_UNDER: {
                int lastXgShot = lastXgShotPosition(events);
                for (int i = 0; i < lastXgShot; i++) out.add(i);
                return out;
            }
            default:
                return out;
        }
    }

    /**
     * The actual outcome at a freeze point: the team of the next shot, the outcome
     * of the next shot, or the team of the next goal — or "" when the freeze point
     * is invalid or nothing of the asked kind follows it. For NEXT_GOAL_TEAM a
     * freeze before the first goal in the stream is invalid (own-goal blind spot).
     * The two Lane 6 types live in the {@code fullStream} overload; this method
     * keeps the P0-8 behaviour.
     */
    static String resolve(List<StatsBombStore.Event> events, Type type, int freezePosition) {
        return resolve(events, type, freezePosition, false);
    }

    /**
     * The actual outcome with the stream's completeness stated. NEXT_EVENT_TYPE
     * returns the next event's type, full stream only. NEXT_SHOT_XG_OVER_UNDER
     * returns Over when the next shot's provider xG is strictly above the
     * stream's median shot xG, Under otherwise (a tie at the median is Under).
     */
    static String resolve(List<StatsBombStore.Event> events, Type type, int freezePosition,
                          boolean fullStream) {
        if (events == null || type == null) return NO_ANSWER;
        if (freezePosition < 0 || freezePosition >= events.size()) return NO_ANSWER;
        switch (type) {
            case NEXT_SHOT_TEAM: {
                int next = nextShotPosition(events, freezePosition);
                if (next < 0) return NO_ANSWER;
                StatsBombStore.Event e = events.get(next);
                return e == null || e.team == null ? NO_ANSWER : e.team;
            }
            case NEXT_SHOT_OUTCOME: {
                int next = nextShotPosition(events, freezePosition);
                if (next < 0) return NO_ANSWER;
                StatsBombStore.Event e = events.get(next);
                return e == null || e.outcome == null ? NO_ANSWER : e.outcome;
            }
            case NEXT_GOAL_TEAM: {
                int firstGoal = firstGoalPosition(events);
                if (firstGoal < 0 || freezePosition < firstGoal) return NO_ANSWER;
                int next = nextGoalPosition(events, freezePosition);
                if (next < 0) return NO_ANSWER;
                StatsBombStore.Event e = events.get(next);
                return e == null || e.team == null ? NO_ANSWER : e.team;
            }
            case NEXT_EVENT_TYPE: {
                if (!fullStream) return NO_ANSWER;
                int next = nextEventPosition(events, freezePosition);
                if (next < 0) return NO_ANSWER;
                StatsBombStore.Event e = events.get(next);
                return e == null || e.type == null || e.type.isEmpty() ? NO_ANSWER : e.type;
            }
            case NEXT_SHOT_XG_OVER_UNDER: {
                double threshold = xgThreshold(events);
                if (threshold < 0) return NO_ANSWER;
                int next = nextXgShotPosition(events, freezePosition);
                if (next < 0) return NO_ANSWER;
                StatsBombStore.Event e = events.get(next);
                if (e == null || e.xg == null) return NO_ANSWER;
                return e.xg.doubleValue() > threshold ? OVER : UNDER;
            }
            default:
                return NO_ANSWER;
        }
    }

    /** First position after the freeze holding a Shot, or -1. */
    static int nextShotPosition(List<StatsBombStore.Event> events, int freezePosition) {
        if (events == null) return -1;
        for (int i = freezePosition + 1; i < events.size(); i++) {
            if (isShot(events.get(i))) return i;
        }
        return -1;
    }

    /** First position after the freeze holding a goal, or -1. */
    static int nextGoalPosition(List<StatsBombStore.Event> events, int freezePosition) {
        if (events == null) return -1;
        for (int i = freezePosition + 1; i < events.size(); i++) {
            if (isGoal(events.get(i))) return i;
        }
        return -1;
    }

    /** True only when the prediction equals the resolved outcome (never on ""). */
    static boolean isCorrect(List<StatsBombStore.Event> events, Type type,
                             int freezePosition, String predicted) {
        return isCorrect(events, type, freezePosition, predicted, false);
    }

    /** True only when the prediction equals the resolved outcome (never on ""). */
    static boolean isCorrect(List<StatsBombStore.Event> events, Type type,
                             int freezePosition, String predicted, boolean fullStream) {
        if (predicted == null || predicted.isEmpty()) return false;
        return predicted.equals(resolve(events, type, freezePosition, fullStream));
    }

    /**
     * The answers a check type can take on this stream, in first-appearance order:
     * the teams that take shots, the outcomes shots actually have, or the teams
     * that score goals. A UI must offer only these — never an answer the stream
     * cannot produce. Empty when the stream holds nothing of the asked kind.
     * The two Lane 6 types live in the {@code fullStream} overload.
     */
    static List<String> values(List<StatsBombStore.Event> events, Type type) {
        return values(events, type, false);
    }

    /**
     * The answers a check type can take, with the stream's completeness stated.
     * NEXT_EVENT_TYPE lists the event types that can follow a freeze point, full
     * stream only. NEXT_SHOT_XG_OVER_UNDER lists Over and Under when at least one
     * shot carries a provider xG.
     */
    static List<String> values(List<StatsBombStore.Event> events, Type type, boolean fullStream) {
        Set<String> seen = new LinkedHashSet<>();
        if (events == null || type == null) return new ArrayList<>(seen);
        if (type == Type.NEXT_EVENT_TYPE) {
            if (!fullStream) return new ArrayList<>(seen);
            for (int i = 1; i < events.size(); i++) {
                StatsBombStore.Event e = events.get(i);
                if (e != null && e.type != null && !e.type.isEmpty()) seen.add(e.type);
            }
            return new ArrayList<>(seen);
        }
        if (type == Type.NEXT_SHOT_XG_OVER_UNDER) {
            if (xgThreshold(events) >= 0) {
                seen.add(OVER);
                seen.add(UNDER);
            }
            return new ArrayList<>(seen);
        }
        for (StatsBombStore.Event e : events) {
            if (e == null) continue;
            switch (type) {
                case NEXT_SHOT_TEAM:
                    if (isShot(e) && e.team != null && !e.team.isEmpty()) seen.add(e.team);
                    break;
                case NEXT_SHOT_OUTCOME:
                    if (isShot(e) && e.outcome != null && !e.outcome.isEmpty()) seen.add(e.outcome);
                    break;
                case NEXT_GOAL_TEAM:
                    if (isGoal(e) && e.team != null && !e.team.isEmpty()) seen.add(e.team);
                    break;
                default:
                    break;
            }
        }
        return new ArrayList<>(seen);
    }

    /**
     * Base rate: the share of valid freeze points where {@code value} is the true
     * outcome — what guessing that answer scores. 0.0 when there is no valid freeze
     * point or the value can never be true on this stream. Compare a learner's
     * rolling rate against this, not against 50%: on the bundled sample the base
     * rate of "Croatia takes the next shot" is 69/77. The two Lane 6 types live
     * in the {@code fullStream} overload.
     */
    static double baseRate(List<StatsBombStore.Event> events, Type type, String value) {
        return baseRate(events, type, value, false);
    }

    /** Base rate with the stream's completeness stated. */
    static double baseRate(List<StatsBombStore.Event> events, Type type, String value,
                           boolean fullStream) {
        if (value == null || value.isEmpty()) return 0.0;
        List<Integer> points = freezePositions(events, type, fullStream);
        if (points.isEmpty()) return 0.0;
        int hits = 0;
        for (int p : points) {
            if (value.equals(resolve(events, type, p, fullStream))) hits++;
        }
        return (double) hits / points.size();
    }

    /**
     * One readable line for a freeze moment: the minute, the frozen event, and the
     * ask. No scoreline is shown — a sample-derived scoreline would be wrong (the
     * own goal is not in the shot stream), so the question never states one.
     * The xG question names the median without a number here; the overload with a
     * threshold names the number (rounded to 3 decimals — the resolve itself uses
     * the exact median, and the scope note says so).
     */
    static String question(Type type, StatsBombStore.Event freezeEvent,
                           String homeTeam, String awayTeam) {
        return question(type, freezeEvent, homeTeam, awayTeam, -1.0);
    }

    /** The question with the xG threshold stated when it is known (>= 0). */
    static String question(Type type, StatsBombStore.Event freezeEvent,
                           String homeTeam, String awayTeam, double xgThreshold) {
        if (type == null) return "";
        String teams = (homeTeam == null ? "" : homeTeam) + " v " + (awayTeam == null ? "" : awayTeam);
        String minute = freezeEvent == null ? "?" : String.valueOf(Math.max(0, freezeEvent.minute));
        String frozen = freezeEvent == null || freezeEvent.type == null || freezeEvent.type.isEmpty()
                ? "this moment"
                : freezeEvent.type + " by " + (freezeEvent.player == null ? "" : freezeEvent.player);
        switch (type) {
            case NEXT_SHOT_TEAM:
                return "Minute " + minute + " · " + teams + " — after this " + frozen
                        + ", which team takes the next shot?";
            case NEXT_SHOT_OUTCOME:
                return "Minute " + minute + " · " + teams + " — after this " + frozen
                        + ", what happens to the next shot?";
            case NEXT_GOAL_TEAM:
                return "Minute " + minute + " · " + teams + " — after this " + frozen
                        + ", which team scores the next goal (from a shot)?";
            case NEXT_EVENT_TYPE:
                return "Minute " + minute + " · " + teams + " — after this " + frozen
                        + ", what happens next?";
            case NEXT_SHOT_XG_OVER_UNDER: {
                String line = xgThreshold >= 0
                        ? "over or under " + formatXg3(xgThreshold) + " xG"
                        : "over or under this match's median shot xG";
                return "Minute " + minute + " · " + teams + " — after this " + frozen
                        + ", is the next shot " + line + "?";
            }
            default:
                return "";
        }
    }

    /** The honesty line a UI shows under a check of this type. */
    static String scopeNote(Type type) {
        return scopeNote(type, false);
    }

    /** The honesty line, with the stream's completeness stated. */
    static String scopeNote(Type type, boolean fullStream) {
        if (type == null) return "";
        switch (type) {
            case NEXT_SHOT_TEAM:
            case NEXT_SHOT_OUTCOME:
                return "Checked against the StatsBomb event stream: every shot of this "
                        + "match is in the sample, so the next shot here is the next shot "
                        + "of the match.";
            case NEXT_GOAL_TEAM:
                return "Checked against the StatsBomb sample's shot-goals only. One goal "
                        + "of this match was an own goal, which is not a Shot event, so it "
                        + "is invisible here — freeze points start at the first shot-goal.";
            case NEXT_EVENT_TYPE:
                return fullStream
                        ? "Checked against the full StatsBomb event stream: every event "
                        + "of this match is in, so the next event here is the next event "
                        + "of the match."
                        : "This check needs the full event stream. The bundled sample "
                        + "keeps only some events, so the next event in the file is not "
                        + "the next event of the match — fetch the full match first.";
            case NEXT_SHOT_XG_OVER_UNDER:
                return "Checked against the provider xG of the next shot (StatsBomb "
                        + "statsbomb_xg). The line is the median xG of this match's shots, "
                        + "so about half the shots fall each side; the shown line is "
                        + "rounded, the check uses the exact median.";
            default:
                return "";
        }
    }

    /** Unmodifiable view of the valid freeze positions (callers must not mutate). */
    static List<Integer> freezePositionsView(List<StatsBombStore.Event> events, Type type) {
        return Collections.unmodifiableList(freezePositions(events, type));
    }

    /** Unmodifiable view of the valid freeze positions, full-stream aware. */
    static List<Integer> freezePositionsView(List<StatsBombStore.Event> events, Type type,
                                             boolean fullStream) {
        return Collections.unmodifiableList(freezePositions(events, type, fullStream));
    }

    /** xG to 3 decimals for the question line (0.055, not 0.06 — the line matters). */
    private static String formatXg3(double xg) {
        return String.format(java.util.Locale.ROOT, "%.3f", xg);
    }
}
