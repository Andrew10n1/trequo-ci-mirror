package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Freeze-frame shot analysis + the guided "Score or save?" mission (Match Study M2,
 * 12 Dec 2026).
 *
 * <p>What the data is: StatsBomb open data is event data. A shot event may carry a
 * {@code freeze_frame} — the players StatsBomb located at the moment of the shot.
 * That is one located frame, not tracking data: no velocities, no continuous
 * positions, and nothing here is or claims pitch control. The bundled trimmed
 * France–Croatia sample dropped every freeze frame in trimming (its sample_note
 * says so); a refreshed or fully imported match carries them (22 of the 23 shots
 * in the full 8658 file). Absence is reported as absence.
 *
 * <p>Definitions, stated so a learner can check them on the pitch view:
 * <ul>
 *   <li><b>In the shooting lane</b>: an opponent (goalkeeper excluded, counted
 *       separately) whose projection onto the shooter → goal-centre (120, 40)
 *       segment falls strictly between shooter and goal and whose perpendicular
 *       distance to that segment is at most {@link #LANE_HALF_WIDTH_YARDS} yards.
 *       A geometric lane to the centre, not a claim the shot would hit them.</li>
 *   <li><b>Nearest defender</b>: nearest opponent outfield player in the frame,
 *       straight-line yards from the shooter.</li>
 *   <li><b>Goalkeeper position</b>: the opponent whose position names a
 *       goalkeeper; yards off the goal line (120 − x) and yards off centre
 *       (y − 40, signed). No goalkeeper in the frame is said, not guessed.</li>
 *   <li><b>Big-chance profile</b>: StatsBomb open data has no big-chance field
 *       (that is another provider's label). {@link #BIG_CHANCE_XG} is a
 *       Trequo-derived xG threshold and is labelled derived wherever shown.</li>
 * </ul>
 *
 * <p>The learning loop is the product, not an add-on: predict → reveal → explain.
 * {@link Mission} hides outcome and xG, the learner commits goal / save / miss
 * with a confidence and a reason (lane, goalkeeper, nearest defender, angle),
 * then {@link #grade} answers back from the real outcome, the provider xG and
 * the freeze-frame numbers — including when the reason they picked does not match
 * what the frame shows. Attempts are evidence in {@link Store} (own additive key,
 * corrupt-blob refusal like the other stores); the rolling rate is read against
 * the outcome base rate of the same shot list, never as a bare percentage.
 * Licence: StatsBomb Public Data User Agreement.
 */
final class FreezeFrameShot {

    /** Half-width of the geometric shooting lane, yards either side of shooter→centre. */
    static final double LANE_HALF_WIDTH_YARDS = 2.0;
    /** Trequo-derived big-chance profile threshold on provider xG (not a provider field). */
    static final double BIG_CHANCE_XG = 0.30;
    static final double GOAL_X = 120.0;
    static final double GOAL_CENTRE_Y = 40.0;

    private FreezeFrameShot() {
    }

    /** One shot read through its freeze frame (or honestly without one). */
    static final class Analysis {
        final StatsBombStore.Event shot;
        final boolean freezeAvailable;
        final int teammatesInFrame;
        final int opponentsInFrame;
        /** Opponent outfielders in the shooting lane, nearest the shooter first. */
        final List<StatsBombStore.FreezePlayer> laneDefenders;
        /** Nearest opponent outfielder, or null when the frame has none / no frame. */
        final StatsBombStore.FreezePlayer nearestDefender;
        final double nearestDefenderYards;
        /** Opponent goalkeeper in the frame, or null. */
        final StatsBombStore.FreezePlayer goalkeeper;
        final double goalkeeperOffLineYards;
        final double goalkeeperOffCentreYards;
        final double distanceYards;
        final double angleDegrees;
        final boolean bigChanceProfile;

        Analysis(StatsBombStore.Event shot, boolean freezeAvailable, int teammates,
                 int opponents, List<StatsBombStore.FreezePlayer> lane,
                 StatsBombStore.FreezePlayer nearest, double nearestYards,
                 StatsBombStore.FreezePlayer gk, double gkOffLine, double gkOffCentre,
                 double distance, double angle, boolean bigChance) {
            this.shot = shot;
            this.freezeAvailable = freezeAvailable;
            this.teammatesInFrame = teammates;
            this.opponentsInFrame = opponents;
            this.laneDefenders = Collections.unmodifiableList(new ArrayList<>(lane));
            this.nearestDefender = nearest;
            this.nearestDefenderYards = nearestYards;
            this.goalkeeper = gk;
            this.goalkeeperOffLineYards = gkOffLine;
            this.goalkeeperOffCentreYards = gkOffCentre;
            this.distanceYards = distance;
            this.angleDegrees = angle;
            this.bigChanceProfile = bigChance;
        }

        /** Shot context beyond xG, only what the event actually records. */
        String contextLine() {
            StringBuilder b = new StringBuilder();
            b.append(shot.player.isEmpty() ? "Shot" : shot.player)
                    .append(" ").append(shot.minute).append("'");
            if (!shot.bodyPart.isEmpty()) b.append(" · ").append(shot.bodyPart);
            if (!shot.shotTechnique.isEmpty() && !"Normal".equals(shot.shotTechnique)) {
                b.append(" · ").append(shot.shotTechnique);
            }
            if (!shot.shotType.isEmpty() && !"Open Play".equals(shot.shotType)) {
                b.append(" · ").append(shot.shotType);
            }
            if (Boolean.TRUE.equals(shot.firstTime)) b.append(" · first time");
            if (Boolean.TRUE.equals(shot.underPressure)) b.append(" · under pressure");
            else if (Boolean.FALSE.equals(shot.underPressure)) b.append(" · not under pressure");
            if (!shot.playPattern.isEmpty()) b.append(" · ").append(shot.playPattern);
            b.append(" · ").append(Math.round(distanceYards)).append(" yd, ")
                    .append(Math.round(angleDegrees)).append("° to goal");
            if (shot.xg != null) {
                b.append(" · xG ").append(String.format(Locale.ROOT, "%.2f", shot.xg));
                if (bigChanceProfile) b.append(" (big-chance profile, derived)");
            } else {
                b.append(" · no xG recorded");
            }
            return b.toString();
        }

        /** What the frame says, or the honest unavailable state. */
        String freezeLine() {
            if (!freezeAvailable) {
                return "No freeze frame in this file for this shot — defenders in the lane, "
                        + "the goalkeeper and the nearest defender cannot be read here. "
                        + "Refresh or import the full match to get them; nothing is estimated.";
            }
            StringBuilder b = new StringBuilder();
            b.append(laneDefenders.size())
                    .append(laneDefenders.size() == 1 ? " defender" : " defenders")
                    .append(" in the shooting lane");
            if (!laneDefenders.isEmpty()) {
                b.append(" (");
                for (int i = 0; i < laneDefenders.size(); i++) {
                    if (i > 0) b.append(", ");
                    String n = laneDefenders.get(i).player;
                    b.append(n.isEmpty() ? "unnamed" : n);
                }
                b.append(")");
            }
            b.append(" · nearest defender ");
            if (nearestDefender == null) {
                b.append("none in frame");
            } else {
                b.append(String.format(Locale.ROOT, "%.1f yd", nearestDefenderYards));
                if (!nearestDefender.player.isEmpty()) {
                    b.append(" (").append(nearestDefender.player).append(")");
                }
            }
            b.append(" · goalkeeper ");
            if (goalkeeper == null) {
                b.append("not in frame");
            } else {
                b.append(String.format(Locale.ROOT, "%.1f yd off the line, %.1f yd %s centre",
                        goalkeeperOffLineYards, Math.abs(goalkeeperOffCentreYards),
                        Math.abs(goalkeeperOffCentreYards) < 0.05 ? "on"
                                : goalkeeperOffCentreYards > 0 ? "right of" : "left of"));
            }
            b.append(" · frame holds ").append(teammatesInFrame)
                    .append(teammatesInFrame == 1 ? " teammate, " : " teammates, ")
                    .append(opponentsInFrame)
                    .append(opponentsInFrame == 1 ? " opponent." : " opponents.");
            return b.toString();
        }
    }

    /** Analyse one shot event; null when it is not a located shot. */
    static Analysis analyse(StatsBombStore.Event shot) {
        if (shot == null || !"Shot".equals(shot.type) || !shot.hasLocation()) return null;
        double sx = shot.x;
        double sy = shot.y;
        double distance = Math.hypot(GOAL_X - sx, GOAL_CENTRE_Y - sy);
        double angle = goalAngle(sx, sy);
        boolean big = shot.xg != null && shot.xg >= BIG_CHANCE_XG;
        if (shot.freezeFrame.isEmpty()) {
            return new Analysis(shot, false, 0, 0,
                    Collections.<StatsBombStore.FreezePlayer>emptyList(),
                    null, -1, null, -1, 0, distance, angle, big);
        }
        int teammates = 0;
        int opponents = 0;
        List<StatsBombStore.FreezePlayer> lane = new ArrayList<>();
        StatsBombStore.FreezePlayer nearest = null;
        double nearestYards = -1;
        StatsBombStore.FreezePlayer gk = null;
        for (StatsBombStore.FreezePlayer f : shot.freezeFrame) {
            if (f == null) continue;
            if (f.teammate) {
                teammates++;
                continue;
            }
            opponents++;
            if (f.isGoalkeeper()) {
                if (gk == null) gk = f;
                continue;
            }
            double d = Math.hypot(f.x - sx, f.y - sy);
            if (nearest == null || d < nearestYards) {
                nearest = f;
                nearestYards = d;
            }
            if (inLane(sx, sy, f.x, f.y)) lane.add(f);
        }
        // Nearest the shooter first, so the reading names the first body in the way.
        lane.sort((p, q) -> Double.compare(Math.hypot(p.x - sx, p.y - sy),
                Math.hypot(q.x - sx, q.y - sy)));
        double gkOffLine = gk == null ? -1 : GOAL_X - gk.x;
        double gkOffCentre = gk == null ? 0 : gk.y - GOAL_CENTRE_Y;
        return new Analysis(shot, true, teammates, opponents, lane, nearest, nearestYards,
                gk, gkOffLine, gkOffCentre, distance, angle, big);
    }

    /**
     * Geometric lane test: projection strictly between shooter and goal centre and
     * perpendicular distance within the lane half-width. A defender behind the
     * shooter or beyond the goal line is never "between shooter and goal".
     */
    static boolean inLane(double sx, double sy, double px, double py) {
        double dx = GOAL_X - sx;
        double dy = GOAL_CENTRE_Y - sy;
        double len2 = dx * dx + dy * dy;
        if (len2 <= 0) return false;
        double t = ((px - sx) * dx + (py - sy) * dy) / len2;
        if (t <= 0.0 || t >= 1.0) return false;
        double projX = sx + t * dx;
        double projY = sy + t * dy;
        return Math.hypot(px - projX, py - projY) <= LANE_HALF_WIDTH_YARDS;
    }

    /** Angle subtended by the posts (120, 36) and (120, 44), as StatsBombAnalysis. */
    static double goalAngle(double x, double y) {
        double ax = GOAL_X - x;
        double ay = 36.0 - y;
        double bx = GOAL_X - x;
        double by = 44.0 - y;
        double dot = ax * bx + ay * by;
        double la = Math.hypot(ax, ay);
        double lb = Math.hypot(bx, by);
        if (la <= 0 || lb <= 0) return 0;
        double cos = Math.max(-1.0, Math.min(1.0, dot / (la * lb)));
        return Math.toDegrees(Math.acos(cos));
    }

    /** Every located shot in match order (period, minute, second, index). */
    static List<Analysis> analyses(List<StatsBombStore.Event> events) {
        List<StatsBombStore.Event> shots = new ArrayList<>();
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e != null && "Shot".equals(e.type) && e.hasLocation()) shots.add(e);
            }
        }
        shots.sort((p, q) -> {
            if (p.period != q.period) return Integer.compare(p.period, q.period);
            if (p.minute != q.minute) return Integer.compare(p.minute, q.minute);
            if (p.second != q.second) return Integer.compare(p.second, q.second);
            return Integer.compare(p.index, q.index);
        });
        List<Analysis> out = new ArrayList<>();
        for (StatsBombStore.Event e : shots) {
            Analysis a = analyse(e);
            if (a != null) out.add(a);
        }
        return out;
    }

    /** One-line aggregate over a shot list; counts only shots that carry a frame. */
    static String summaryLine(List<Analysis> all) {
        if (all == null || all.isEmpty()) return "No located shots in this file.";
        int withFrame = 0;
        int laneTotal = 0;
        int clearLane = 0;
        double nearestSum = 0;
        int nearestN = 0;
        for (Analysis a : all) {
            if (!a.freezeAvailable) continue;
            withFrame++;
            laneTotal += a.laneDefenders.size();
            if (a.laneDefenders.isEmpty()) clearLane++;
            if (a.nearestDefender != null) {
                nearestSum += a.nearestDefenderYards;
                nearestN++;
            }
        }
        if (withFrame == 0) {
            return all.size() + " shots, none with a freeze frame in this file — "
                    + "the trimmed sample drops them. Refresh or import the full match; "
                    + "lane, goalkeeper and nearest-defender reads need the frame.";
        }
        StringBuilder b = new StringBuilder();
        b.append(withFrame).append(" of ").append(all.size())
                .append(" shots carry a freeze frame · clear lane on ").append(clearLane)
                .append(" · ").append(String.format(Locale.ROOT, "%.1f",
                        (double) laneTotal / withFrame))
                .append(" defenders in the lane on average");
        if (nearestN > 0) {
            b.append(" · nearest defender ")
                    .append(String.format(Locale.ROOT, "%.1f yd", nearestSum / nearestN))
                    .append(" away on average");
        }
        b.append(". One located frame per shot — not tracking, not pitch control.");
        return b.toString();
    }

    // ---- Guided mission: predict → reveal → explain ----

    /** The three committed judgements. SAVE is a shot on target stopped by the keeper. */
    enum Call { GOAL, SAVE, MISS }

    /** Why the learner made the call — graded against what the frame/context shows. */
    enum Reason { LANE, GOALKEEPER, NEAREST_DEFENDER, ANGLE_AND_DISTANCE }

    /** Actual call class of a shot outcome; Blocked/Off T/Wayward/Post are a miss. */
    static Call actualCall(StatsBombStore.Event shot) {
        if (shot == null) return Call.MISS;
        if ("Goal".equals(shot.outcome)) return Call.GOAL;
        if ("Saved".equals(shot.outcome) || "Saved to Post".equals(shot.outcome)) return Call.SAVE;
        return Call.MISS;
    }

    /**
     * One mission round: a worked example (fully revealed, read first) and the
     * attempt shot (outcome and xG hidden until commit). Deterministic rotation
     * by attempt count, so the learner meets a new shot each round and the same
     * round re-renders identically. Null when there are fewer than two shots.
     */
    static final class Mission {
        final Analysis workedExample;
        final Analysis attempt;
        final int round;

        Mission(Analysis workedExample, Analysis attempt, int round) {
            this.workedExample = workedExample;
            this.attempt = attempt;
            this.round = round;
        }
    }

    /**
     * Three-stage progression (owner learning model, 12 Dec 2026): GUIDED
     * (worked example + annotated prompts + freeze numbers shown), then TRY
     * ON MY OWN (same task, scaffolding removed — board only, numbers hidden
     * until commit), then FEEDBACK after every commit (outcome, xG, frame
     * facts, Coach K challenge, evidence). Scaffolding fades on evidence:
     * {@link #GUIDED_ROUNDS} committed rounds, or sooner only in the sense
     * that a new task type would restart guided — this surface is one task
     * type, so its own attempt count is the ladder rung. Feedback is not a
     * stage you graduate from; it follows every attempt at every stage.
     */
    enum Stage { GUIDED, TRY_ON_MY_OWN }

    static final int GUIDED_ROUNDS = 4;

    static Stage stageFor(int attemptsSoFar) {
        return attemptsSoFar < GUIDED_ROUNDS ? Stage.GUIDED : Stage.TRY_ON_MY_OWN;
    }

    static String stageLine(int attemptsSoFar) {
        return stageFor(attemptsSoFar) == Stage.GUIDED
                ? "Stage 1 of 3 — Guided: worked example first, prompts on the frame, "
                        + "numbers shown. Stage 2 removes the scaffolding; stage 3, "
                        + "feedback, follows every commit."
                : "Stage 2 of 3 — Try on my own: no worked example, no prompts, "
                        + "frame numbers hidden until you commit. Stage 3, feedback, "
                        + "follows every commit.";
    }

    /** Guided prompts: what to look at, in order, before calling. Stage 1 only. */
    static String guidedPrompts(Analysis a) {
        if (a == null || !a.freezeAvailable) {
            return "Guided prompts: 1) How far out, how wide is the angle? "
                    + "2) Body part and technique — clean strike or snatched? "
                    + "3) This file has no frame, so say what you cannot judge.";
        }
        return "Guided prompts: 1) Count the gold-ringed defenders in the lane. "
                + "2) Where is the squared goalkeeper — off the line, off centre? "
                + "3) How close is the nearest hollow defender — can he rush the strike? "
                + "Then call it and name the cue that decided you.";
    }

    static Mission mission(List<Analysis> all, int attemptsSoFar) {
        if (all == null || all.size() < 2) return null;
        int round = Math.max(0, attemptsSoFar);
        Analysis attempt = all.get(round % all.size());
        Analysis worked = all.get((round + all.size() - 1) % all.size());
        return new Mission(worked, attempt, round);
    }

    /** The worked example, fully explained — the canonical brief before the attempt. */
    static String workedExampleLine(Analysis a) {
        if (a == null) return "";
        return "Worked example — read this one first. " + a.contextLine() + ". "
                + a.freezeLine() + " Outcome: "
                + (a.shot.outcome.isEmpty() ? "not recorded" : a.shot.outcome) + ". "
                + lessonLine(a);
    }

    /** The transferable read of one shot, from its own numbers only. */
    static String lessonLine(Analysis a) {
        if (a == null) return "";
        if (!a.freezeAvailable) {
            return "Without the frame you can judge distance, angle and technique — "
                    + "not the lane or the keeper. Say which one you are missing.";
        }
        if (!a.laneDefenders.isEmpty()) {
            return "A body in the lane changes the shot before the keeper does: "
                    + "the finish has to beat the block first.";
        }
        if (a.nearestDefender != null && a.nearestDefenderYards <= 2.0) {
            return "Clear lane, but a defender within two yards rushes the strike — "
                    + "pressure, not bodies, is the story.";
        }
        if (a.goalkeeper != null && a.goalkeeperOffLineYards >= 4.0) {
            return "Clear lane and the keeper is well off the line: the angle is "
                    + "smaller than the distance suggests.";
        }
        return "Clear lane and time to strike: this is the chance profile a coach "
                + "wants manufactured, whatever this one did.";
    }

    /** Grade of one committed call. */
    static final class Grade {
        final boolean correct;
        final Call actual;
        final String explain;

        Grade(boolean correct, Call actual, String explain) {
            this.correct = correct;
            this.actual = actual;
            this.explain = explain;
        }
    }

    /**
     * Grade a committed call against the real outcome, provider xG and the frame.
     * Confidence is 1 (guess) to 3 (sure); a sure wrong call is named as the
     * calibration lesson, a guessed right call is not dressed up as reading.
     */
    static Grade grade(Analysis a, Call call, int confidence, Reason reason) {
        Call actual = actualCall(a == null ? null : a.shot);
        boolean correct = call != null && call == actual;
        StringBuilder b = new StringBuilder();
        b.append(correct ? "Right. " : "Not this time. ");
        b.append("It was ").append(actualWord(actual));
        if (a != null && !a.shot.outcome.isEmpty()) {
            b.append(" (").append(a.shot.outcome).append(")");
        }
        b.append(". ");
        if (a != null && a.shot.xg != null) {
            b.append("Provider xG ").append(String.format(Locale.ROOT, "%.2f", a.shot.xg))
                    .append(" — a chance like this scores about ")
                    .append(Math.round(a.shot.xg * 100)).append(" times in 100, so ")
                    .append(actual == Call.GOAL
                            ? "the goal was " + (a.shot.xg >= 0.5 ? "the likely outcome."
                                    : "the less likely outcome; do not read it as inevitable.")
                            : "no goal was " + (a.shot.xg >= 0.5
                                    ? "the less likely outcome; the chance was still good."
                                    : "the likely outcome."))
                    .append(" ");
        }
        b.append(reasonCheck(a, reason)).append(" ");
        if (!correct && confidence >= 3) {
            b.append("You were sure — that gap between confidence and outcome is the lesson. ");
        } else if (correct && confidence <= 1) {
            b.append("Right, but you called it a guess — name the cue next time so it transfers. ");
        }
        if (a != null) b.append(lessonLine(a));
        return new Grade(correct, actual, b.toString().trim());
    }

    private static String actualWord(Call c) {
        return c == Call.GOAL ? "a goal" : c == Call.SAVE ? "saved" : "not on target / blocked";
    }

    /** Did the cue the learner named match what the frame/context actually shows? */
    static String reasonCheck(Analysis a, Reason reason) {
        if (a == null || reason == null) return "No reason named — name the cue next time.";
        switch (reason) {
            case LANE:
                if (!a.freezeAvailable) {
                    return "You read the lane, but this file has no freeze frame — "
                            + "that cue was not available to read.";
                }
                return a.laneDefenders.isEmpty()
                        ? "You read the lane: it was clear — no defender between shooter and goal."
                        : "You read the lane: " + a.laneDefenders.size()
                                + " defender(s) stood in it.";
            case GOALKEEPER:
                if (!a.freezeAvailable || a.goalkeeper == null) {
                    return "You read the goalkeeper, but no keeper is located in this data — "
                            + "that cue was not available to read.";
                }
                return "You read the goalkeeper: "
                        + String.format(Locale.ROOT, "%.1f yd off the line, %.1f yd %s centre.",
                                a.goalkeeperOffLineYards, Math.abs(a.goalkeeperOffCentreYards),
                                Math.abs(a.goalkeeperOffCentreYards) < 0.05 ? "on"
                                        : a.goalkeeperOffCentreYards > 0 ? "right of" : "left of");
            case NEAREST_DEFENDER:
                if (!a.freezeAvailable || a.nearestDefender == null) {
                    return "You read the nearest defender, but none is located in this data — "
                            + "that cue was not available to read.";
                }
                return "You read the nearest defender: "
                        + String.format(Locale.ROOT, "%.1f yd away%s.", a.nearestDefenderYards,
                                a.nearestDefenderYards <= 2.0
                                        ? " — close enough to rush the strike" : "");
            default:
                return "You read angle and distance: "
                        + Math.round(a.distanceYards) + " yd out, "
                        + Math.round(a.angleDegrees) + "° to goal.";
        }
    }

    /** Outcome base rate of a shot list — what always calling the commonest outcome scores. */
    static double baseRate(List<Analysis> all) {
        if (all == null || all.isEmpty()) return -1;
        int[] counts = new int[Call.values().length];
        for (Analysis a : all) counts[actualCall(a.shot).ordinal()]++;
        int best = 0;
        for (int c : counts) best = Math.max(best, c);
        return (double) best / all.size();
    }

    /** Coach K challenge prompt for one graded round (hook text; no data leaves the device here). */
    static String coachKPrompt(Analysis a, Call call, Reason reason, Grade g) {
        if (a == null) return "";
        return "Challenge my freeze-frame reading. Shot: " + a.contextLine() + ". "
                + a.freezeLine() + " I called " + (call == null ? "nothing" : call.name())
                + " because of " + (reason == null ? "no named cue" : reason.name())
                + "; it was " + (g == null ? "ungraded" : g.actual.name())
                + ". What cue should I have weighted more, and what would change the call?";
    }

    /**
     * Mission evidence: every committed call, device-only, additive key. Same
     * storage discipline as PredictionCheckStore — a corrupt blob reads as no
     * attempts and {@link #record} refuses to overwrite it. Correctness is
     * derived from predicted vs actual at record time, never trusted.
     * (Merge note: transform-data-depth adds PredictionCheckStore.recordByName;
     * this store can fold into it then — until that lands, own key, no conflict.)
     */
    static final class Store {
        static final String KEY = "freezeframe.mission.v1";
        static final int MAX_ATTEMPTS = 200;

        private final KeyValueStore store;

        Store(KeyValueStore store) {
            this.store = store;
        }

        int count() {
            return parse(store.get(KEY, "")).size();
        }

        int correctCount() {
            int n = 0;
            for (JSONObject o : parse(store.get(KEY, ""))) {
                if (o.optBoolean("correct", false)) n++;
            }
            return n;
        }

        /** Rolling accuracy, -1 when no attempts yet (never a misleading 0%). */
        double rollingRate() {
            List<JSONObject> all = parse(store.get(KEY, ""));
            if (all.isEmpty()) return -1;
            int correct = 0;
            for (JSONObject o : all) if (o.optBoolean("correct", false)) correct++;
            return (double) correct / all.size();
        }

        boolean record(long matchId, String eventId, Call predicted, Call actual,
                       int confidence, Reason reason, boolean freezeAvailable,
                       Double xg, long at) {
            if (predicted == null || actual == null) return false;
            List<JSONObject> list = parseStrict(store.get(KEY, ""));
            if (list == null) return false;
            try {
                JSONObject o = new JSONObject();
                o.put("v", 1);
                o.put("matchId", matchId);
                o.put("eventId", eventId == null ? "" : eventId);
                o.put("predicted", predicted.name());
                o.put("actual", actual.name());
                o.put("correct", predicted == actual);
                o.put("confidence", Math.max(1, Math.min(3, confidence)));
                o.put("reason", reason == null ? "" : reason.name());
                o.put("freeze", freezeAvailable);
                if (xg != null) o.put("xg", xg.doubleValue());
                o.put("at", at);
                list.add(o);
                while (list.size() > MAX_ATTEMPTS) list.remove(0);
                JSONArray arr = new JSONArray();
                for (JSONObject item : list) arr.put(item);
                JSONObject root = new JSONObject();
                root.put("v", 1);
                root.put("attempts", arr);
                store.put(KEY, root.toString());
                return true;
            } catch (JSONException e) {
                return false;
            }
        }

        static List<JSONObject> parse(String raw) {
            List<JSONObject> parsed = parseStrict(raw);
            return parsed == null ? new ArrayList<>() : parsed;
        }

        /** Null on corrupt/non-blank-wrong-shape, so record() never wipes evidence. */
        static List<JSONObject> parseStrict(String raw) {
            if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
            try {
                JSONObject root = new JSONObject(raw);
                if (!root.has("attempts")) return null;
                JSONArray arr = root.optJSONArray("attempts");
                if (arr == null) return null;
                List<JSONObject> out = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) out.add(o);
                }
                return out;
            } catch (Exception e) {
                return null;
            }
        }
    }
}
