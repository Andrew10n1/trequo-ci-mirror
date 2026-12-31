package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Agent layer under the existing stretch/moment shell (detailed-simulation
 * brief addition, 2026-12-31). Extension, not a rebuild: the calibrated
 * event layer in {@link MatchSimulatorEngine} / {@link SimCalibration}
 * still owns chance and goal outcomes. This layer models only how the two
 * teams' shapes behave second by second under the written principles, so a
 * coach can see where a model breaks spatially. It produces no goals, no
 * xG and no win probability, and every number it reports is
 * assumption-driven (see {@link #ASSUMPTION_LABEL}).
 *
 * <p>What is modelled, per agent (22, or 21 when down to ten): position in
 * metres on a 105x68 pitch, body orientation with a limited turn rate, a
 * speed cap scaled by fatigue, per-agent fatigue that rises with running
 * speed and recovers at low speed, and technique parameters (passing,
 * first touch, decision speed) that drive pass choice and errors.
 *
 * <p>Team shape is controlled, not scripted: each agent steers to a target
 * derived from the formation for the current phase, shifted as a block
 * toward the ball, scaled to a width target, capped by a defensive line
 * height when out of possession, capped by the offside line for forwards,
 * and held behind the ball for the rest-defence group when in possession.
 * Line distances, width, compactness, offside line and rest-defence count
 * are measured from the agents every tick, never asserted.
 *
 * <p>Perception: the ball carrier sees a passing lane to a team-mate only
 * if the lane is inside a body-orientation field of view and no opponent
 * (goalkeeper included) occludes the corridor ahead of the carrier.
 * Decisions are principle policies: the written model's trigger/action
 * principles (press on a back pass, counter-press on ball loss, switch
 * play, play through, rest defence, ...) change what agents actually do.
 * There are no hidden defaults: an empty model gets only formation shape,
 * the carrier's dribble and the receiver meeting the ball — no press,
 * contain, rest-defence group, width/line shaping or support runs — and
 * every written principle with no mapped behaviour is reported in
 * {@link Summary#unmappedPrinciplesFor}, never silently dropped. The
 * opponent's policy comes from its archetype style and line height.
 *
 * <p>Movement is simultaneous: every target and every movement delta in a
 * step is computed from start-of-step positions and applied together, so
 * neither team moves first. The outer tick (1s default, 0.5s supported)
 * is integrated in fixed internal steps of at most 0.25s with all rates
 * scaled by the step, so 1s, 0.5s and 0.25s ticks are the same model
 * at the same rates, not three different models.
 *
 * <p>Deterministic: an internal LCG with copyable state, so
 * {@link #snapshot()} / {@link #restore(Snapshot)} branch exactly — pause
 * at any second, move a player or change the instruction, play on, and
 * the pre-branch future is still reproducible from the snapshot.
 *
 * <p>Pure Java, no Android imports.
 */
final class SimAgentLayer {

    /** Shown wherever agent-layer output is displayed. Never optional. */
    static final String ASSUMPTION_LABEL =
            "Agent movement is assumption-driven: it shows how this model behaves "
            + "under authored movement rules, not measured player behaviour. "
            + "Chance and goal outcomes stay with the calibrated event layer; "
            + "the pitch decides.";

    static final double PITCH_LENGTH = 105.0;
    static final double PITCH_WIDTH = 68.0;
    /** Default tick: one simulated second. 0.5 is supported. */
    static final double DEFAULT_TICK_SECONDS = 1.0;

    // ------------------------------------------------------------------
    // Policy: principles as behaviour parameters.
    // ------------------------------------------------------------------

    /**
     * Behaviour parameters for one team. Every field is an authored
     * assumption and every default is ABSENT behaviour (0 / false): a
     * principle in the written model, an opponent archetype or a coach
     * instruction must set a field before that behaviour exists. An empty
     * model therefore presses nobody, contains nobody, holds no
     * rest-defence group and shapes no width or line.
     */
    static final class Policy {
        /** Press only when a written trigger fires (back pass / wide / poor touch). */
        boolean pressOnTrigger;
        /** Coach instruction to press regardless of trigger (press-high). */
        boolean pressAlways;
        /** 0..1: how hard agents close the carrier inside a press window. Never presses alone. */
        double pressIntensity;
        /** Seconds of immediate counter-press after losing the ball. 0 = none. */
        double counterPressSeconds;
        /** Defensive line height in metres from own goal. 0 = no line instruction. */
        double lineHeight;
        /** Target team width in metres when in possession. 0 = formation width. */
        double widthTarget;
        /** Target distance between adjacent lines in metres. 0 = formation spacing. */
        double lineDistanceTarget;
        /** Minimum players held goal-side of the ball while attacking. 0 = none held. */
        int restDefenceMin;
        /** Nearest defender contains goal-side instead of holding shape. */
        boolean contain;
        /** Defenders take goal-side zonal positions on nearby opponents. */
        boolean zonalMark;
        /** Support runs join the attack (forwards ahead, midfield level). */
        boolean supportRuns;
        /** Written principles with no mapped agent behaviour, with the reason. */
        final List<String> unmappedPrinciples = new ArrayList<>();
        /** Biases 0..1 in pass choice. */
        double switchBias;
        double throughBias;
        double longBias;
        double holdBias;
        /** On winning the ball, drive forward immediately. */
        boolean directCounter;
        /** Man-mark nearest opponent instead of zonal shape when defending. */
        boolean manMark;
        /** Extra forwards crash the box in the final third. */
        boolean crowdBox;
        /** Shift extra numbers to the ball side in possession. */
        boolean overloadBallSide;

        Policy copy() {
            Policy p = new Policy();
            p.pressOnTrigger = pressOnTrigger;
            p.pressAlways = pressAlways;
            p.contain = contain;
            p.zonalMark = zonalMark;
            p.supportRuns = supportRuns;
            p.unmappedPrinciples.addAll(unmappedPrinciples);
            p.pressIntensity = pressIntensity;
            p.counterPressSeconds = counterPressSeconds;
            p.lineHeight = lineHeight;
            p.widthTarget = widthTarget;
            p.lineDistanceTarget = lineDistanceTarget;
            p.restDefenceMin = restDefenceMin;
            p.switchBias = switchBias;
            p.throughBias = throughBias;
            p.longBias = longBias;
            p.holdBias = holdBias;
            p.directCounter = directCounter;
            p.manMark = manMark;
            p.crowdBox = crowdBox;
            p.overloadBallSide = overloadBallSide;
            return p;
        }
    }

    /**
     * Policy for our team, read from the written model. Absent principle,
     * absent behaviour; a written principle with no mapped behaviour is
     * listed in {@link Policy#unmappedPrinciples} with the reason.
     * Mapping table (phase/action -> behaviour):
     * defend/press on a cue trigger (backPass, poorTouch, wideReceiver,
     * opponentTurns, keeperHolds, goalKick) -> trigger press + contain +
     * line 42; press on any other trigger or phase -> unmapped (reported);
     * transDef/press and counterPress (any phase but setPiece) ->
     * counter-press window; dropBlock (defend/transDef) -> line 24 +
     * contain + zonal + compact lines; zonalMark/manMark (defend/transDef)
     * -> contain + zonal/man marking + line; restDefence (not setPiece)
     * or a valid cover role -> rest minimum 3; switchPlay/playThrough/
     * holdPossession/overload/longBall (buildUp/attack/transAtt, longBall
     * also defend) -> pass bias + support runs (+ width); crowdBox
     * (attack/transAtt) -> box crash + support; directCounter (not
     * setPiece) -> drive on own ball-win. Every setPiece principle is
     * unmapped: the set-piece phase is not modelled yet. Roles other than
     * cover (holdingSix/coverDefender in a deep slot) are not mapped.
     */
    static Policy policyFromModel(GameLabEngine.Model m) {
        Policy p = new Policy();
        if (m == null) return p;
        for (String phase : GameLabEngine.PHASES) {
            for (GameLabEngine.Principle pr : m.principles.get(phase)) {
                applyPrinciple(p, phase, pr);
            }
        }
        // Valid cover roles (holding six / cover defender starting deep)
        // also provide rest defence, as in the qualitative checker.
        List<String> valid = new ArrayList<>(), invalid = new ArrayList<>();
        m.coverRoles(valid, invalid);
        if (!valid.isEmpty()) p.restDefenceMin = Math.max(p.restDefenceMin, 3);
        return p;
    }

    private static void unmapped(Policy p, String phase, GameLabEngine.Principle pr, String reason) {
        p.unmappedPrinciples.add(phase + "/" + pr.trigger + "/" + pr.action + ": " + reason);
    }

    private static boolean in(String phase, String... phases) {
        for (String ph : phases) if (ph.equals(phase)) return true;
        return false;
    }

    private static void applyPrinciple(Policy p, String phase, GameLabEngine.Principle pr) {
        if ("setPiece".equals(phase)) {
            unmapped(p, phase, pr, "set-piece phase not modelled by the agent layer");
            return;
        }
        switch (pr.action) {
            case "press":
                if ("defend".equals(phase)
                        && in(pr.trigger, GameLabEngine.Model.PRESS_TRIGGERS)) {
                    p.pressOnTrigger = true;
                    p.pressIntensity = Math.max(p.pressIntensity, 0.75);
                    p.contain = true;
                    if (p.lineHeight == 0) p.lineHeight = 42.0;
                    if (p.lineDistanceTarget == 0) p.lineDistanceTarget = 16.0;
                } else if ("transDef".equals(phase)) {
                    p.counterPressSeconds = Math.max(p.counterPressSeconds, 5.0);
                    p.pressIntensity = Math.max(p.pressIntensity, 0.75);
                    p.contain = true;
                } else if ("defend".equals(phase)) {
                    unmapped(p, phase, pr, "press written without a cue trigger "
                            + "(backPass/poorTouch/wideReceiver/opponentTurns/keeperHolds/goalKick): "
                            + "no press behaviour");
                } else {
                    unmapped(p, phase, pr, "press only mapped in defend (cue trigger) or transDef");
                }
                break;
            case "dropBlock":
                if (in(phase, "defend", "transDef")) {
                    p.lineHeight = 24.0;
                    p.contain = true; p.zonalMark = true;
                    p.lineDistanceTarget = 10.0;
                } else unmapped(p, phase, pr, "dropBlock only mapped in defend/transDef");
                break;
            case "zonalMark":
                if (in(phase, "defend", "transDef")) {
                    p.zonalMark = true; p.contain = true;
                    if (p.lineHeight == 0) p.lineHeight = 38.0;
                    if (p.lineDistanceTarget == 0) p.lineDistanceTarget = 14.0;
                } else unmapped(p, phase, pr, "zonalMark only mapped in defend/transDef");
                break;
            case "manMark":
                if (in(phase, "defend", "transDef")) {
                    p.manMark = true; p.contain = true;
                    if (p.lineHeight == 0) p.lineHeight = 36.0;
                } else unmapped(p, phase, pr, "manMark only mapped in defend/transDef");
                break;
            case "counterPress":
                p.counterPressSeconds = Math.max(p.counterPressSeconds, 5.0);
                p.pressIntensity = Math.max(p.pressIntensity, 0.7);
                p.contain = true;
                break;
            case "restDefence":
                p.restDefenceMin = Math.max(p.restDefenceMin, 3);
                break;
            case "directCounter":
                p.directCounter = true; p.supportRuns = true;
                break;
            case "switchPlay":
                if (in(phase, "buildUp", "attack", "transAtt")) {
                    p.switchBias = 0.8; p.supportRuns = true;
                    p.widthTarget = Math.max(p.widthTarget, 58.0);
                } else unmapped(p, phase, pr, "switchPlay only mapped in buildUp/attack/transAtt");
                break;
            case "playThrough":
                if (in(phase, "buildUp", "attack", "transAtt")) {
                    p.throughBias = 0.8; p.supportRuns = true;
                    p.widthTarget = Math.max(p.widthTarget, 52.0);
                } else unmapped(p, phase, pr, "playThrough only mapped in buildUp/attack/transAtt");
                break;
            case "holdPossession":
                if (in(phase, "buildUp", "attack", "transAtt")) {
                    p.holdBias = 0.8; p.supportRuns = true;
                    p.widthTarget = Math.max(p.widthTarget, 54.0);
                } else unmapped(p, phase, pr, "holdPossession only mapped in buildUp/attack/transAtt");
                break;
            case "overload":
                if (in(phase, "buildUp", "attack", "transAtt")) {
                    p.overloadBallSide = true; p.supportRuns = true;
                    p.widthTarget = Math.max(p.widthTarget, 56.0);
                } else unmapped(p, phase, pr, "overload only mapped in buildUp/attack/transAtt");
                break;
            case "longBall":
                if (in(phase, "buildUp", "attack", "transAtt", "defend")) {
                    p.longBias = 0.6; p.supportRuns = true;
                } else unmapped(p, phase, pr, "longBall only mapped in buildUp/attack/transAtt/defend");
                break;
            case "crowdBox":
                if (in(phase, "attack", "transAtt")) {
                    p.crowdBox = true; p.supportRuns = true;
                } else unmapped(p, phase, pr, "crowdBox only mapped in attack/transAtt");
                break;
            default:
                unmapped(p, phase, pr, "no agent behaviour mapped for this action");
                break;
        }
    }

    /**
     * Policy for the opponent, from its archetype style and line height
     * (0..1, capped at halfway). The archetype is the written instruction,
     * so its fields are set explicitly; an unknown style gets no archetype
     * behaviour and says so in {@link Policy#unmappedPrinciples}.
     */
    static Policy policyFromOpponent(OpponentProfile opp) {
        Policy p = new Policy();
        String style = opp == null ? "" : opp.style;
        double line = opp == null ? 0.5 : clamp(opp.lineHeight, 0.0, 1.0);
        p.lineHeight = Math.min(50.0, 18.0 + 42.0 * line);
        if ("highPress".equals(style)) {
            p.pressIntensity = 0.95; p.pressOnTrigger = true; p.counterPressSeconds = 5.0;
            p.restDefenceMin = 2; p.contain = true; p.zonalMark = true; p.supportRuns = true;
            p.widthTarget = 54.0; p.lineDistanceTarget = 16.0;
        } else if ("lowBlock".equals(style)) {
            p.pressIntensity = 0.15; p.lineHeight = Math.min(p.lineHeight, 26.0);
            p.restDefenceMin = 4; p.directCounter = true;
            p.contain = true; p.zonalMark = true; p.supportRuns = true;
            p.widthTarget = 48.0; p.lineDistanceTarget = 10.0;
        } else if ("counter".equals(style)) {
            p.pressIntensity = 0.3; p.directCounter = true; p.longBias = 0.5;
            p.restDefenceMin = 3; p.contain = true; p.zonalMark = true; p.supportRuns = true;
            p.widthTarget = 50.0; p.lineDistanceTarget = 12.0;
        } else if ("possession".equals(style)) {
            p.holdBias = 0.9; p.throughBias = 0.6; p.widthTarget = 58.0;
            p.counterPressSeconds = 4.0; p.restDefenceMin = 3; p.pressIntensity = 0.6;
            p.contain = true; p.zonalMark = true; p.supportRuns = true;
            p.lineDistanceTarget = 14.0;
        } else {
            p.unmappedPrinciples.add("opponent style '" + style
                    + "': no archetype behaviour mapped (line height from profile only)");
        }
        return p;
    }

    /**
     * Apply a coach instruction (a moment option id) to a policy. Unknown
     * ids change nothing. {@link #setInstruction(String)} applies this to
     * a fresh copy of the base policy, so instructions replace rather
     * than ratchet.
     */
    static void applyInstruction(Policy p, String optionId) {
        if (p == null || optionId == null) return;
        switch (optionId) {
            case MatchSimulatorEngine.OPTION_PRESS_HIGH:
                p.pressAlways = true; p.pressIntensity = 0.95;
                p.lineHeight = Math.max(p.lineHeight, 48.0);
                p.contain = true; p.zonalMark = true;
                if (p.lineDistanceTarget == 0) p.lineDistanceTarget = 16.0;
                break;
            case MatchSimulatorEngine.OPTION_COUNTER_PRESS:
                p.counterPressSeconds = Math.max(p.counterPressSeconds, 5.0);
                p.pressIntensity = Math.max(p.pressIntensity, 0.8);
                p.contain = true;
                break;
            case MatchSimulatorEngine.OPTION_DROP_DEEP:
            case MatchSimulatorEngine.OPTION_PROTECT_LEAD:
                p.lineHeight = p.lineHeight == 0 ? 24.0 : Math.min(p.lineHeight, 24.0);
                p.pressAlways = false;
                p.pressIntensity = Math.min(p.pressIntensity, 0.2);
                p.contain = true; p.zonalMark = true;
                p.lineDistanceTarget = 10.0;
                break;
            case MatchSimulatorEngine.OPTION_HOLD_POSSESSION:
                p.holdBias = 0.95; p.supportRuns = true; break;
            case MatchSimulatorEngine.OPTION_PLAY_THROUGH:
                p.throughBias = 0.95; p.supportRuns = true; break;
            case MatchSimulatorEngine.OPTION_GO_LONG:
                p.longBias = 0.95; p.supportRuns = true; break;
            case MatchSimulatorEngine.OPTION_SWITCH_PLAY:
                p.switchBias = 0.95; p.supportRuns = true;
                p.widthTarget = Math.max(p.widthTarget, 58.0);
                break;
            case MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE:
                p.restDefenceMin = Math.max(p.restDefenceMin, 4); break;
            case MatchSimulatorEngine.OPTION_PULL_BACK:
                p.lineHeight = p.lineHeight == 0 ? 33.0 : Math.max(18.0, p.lineHeight - 5.0);
                p.contain = true; p.zonalMark = true;
                break;
            case MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL:
                p.crowdBox = true; p.supportRuns = true;
                p.lineHeight = Math.max(p.lineHeight, 46.0);
                p.restDefenceMin = Math.min(p.restDefenceMin, 2);
                break;
            case MatchSimulatorEngine.OPTION_KEEP_INTENSITY:
                p.pressIntensity = Math.max(p.pressIntensity, 0.85);
                p.contain = true;
                break;
            default:
                break; // keep-shape, sub, unknown: no policy change
        }
    }

    // ------------------------------------------------------------------
    // Agents.
    // ------------------------------------------------------------------

    static final class Agent {
        final int team;      // 0 = us (attack +x), 1 = opponent (attack -x)
        final int slot;      // 0..10 formation slot
        final int line;      // 0 GK, 1 DEF, 2 MID, 3 FWD
        double x, y;
        /** Body orientation, radians, 0 = +x. Turns at a limited rate. */
        double heading;
        double speed;        // current m/s
        /** Fresh speed cap in m/s before fatigue scaling. */
        final double maxSpeed;
        /** 0 fresh .. 100 spent, per agent. */
        double fatigue;
        /** Technique 0..1: passing, first touch, decision speed. */
        final double passTech, touchTech, decisionTech;
        double distanceCovered;
        boolean active = true;

        Agent(int team, int slot, int line, double x, double y, double heading,
              double maxSpeed, double passTech, double touchTech, double decisionTech) {
            this.team = team; this.slot = slot; this.line = line;
            this.x = x; this.y = y; this.heading = heading;
            this.maxSpeed = maxSpeed;
            this.passTech = passTech; this.touchTech = touchTech; this.decisionTech = decisionTech;
        }

        Agent copy() {
            Agent a = new Agent(team, slot, line, x, y, heading, maxSpeed, passTech, touchTech, decisionTech);
            a.speed = speed; a.fatigue = fatigue; a.distanceCovered = distanceCovered; a.active = active;
            return a;
        }

        /** Speed cap right now: fatigue removes up to 35% (assumption). */
        double speedCap() { return maxSpeed * (1.0 - 0.35 * fatigue / 100.0); }

        /** x in this agent's own attacking frame: 0 = own goal line, 105 = opponent goal. */
        double frameX() { return team == 0 ? x : PITCH_LENGTH - x; }
    }

    /** One visible (or occluded) passing lane from the carrier. */
    static final class Lane {
        final int receiverSlot;
        final double distance;
        /** 0 blocked .. 1 fully open, from corridor clearance. */
        final double openness;
        /** Inside the carrier's body-orientation field of view. */
        final boolean visible;
        /** Receiver is beyond the opponent midfield line (line-breaking). */
        final boolean lineBreaking;
        /** Receiver is on the far side from the ball (switch). */
        final boolean farSide;

        Lane(int receiverSlot, double distance, double openness, boolean visible,
             boolean lineBreaking, boolean farSide) {
            this.receiverSlot = receiverSlot; this.distance = distance;
            this.openness = openness; this.visible = visible;
            this.lineBreaking = lineBreaking; this.farSide = farSide;
        }
    }

    /**
     * A spatial break, recorded on the actual event (receipt, turnover,
     * observed press escape, shot-zone entry): exact second, kind, cause,
     * what to try next, and a replay snapshot of the exact moment —
     * {@code restore(break.replay)} then {@code run(...)} replays from it.
     */
    static final class Break {
        final double second;
        final String kind;   // line-broken / rest-defence-exposed / press-beaten / shot-zone-entry
        final int team;      // team that broke through / was exposed, per kind text
        final String cause;
        final String whatToTry;
        /** Exact state at the break second; null only inside a snapshot's stripped break list. */
        final Snapshot replay;

        Break(double second, String kind, int team, String cause, String whatToTry, Snapshot replay) {
            this.second = second; this.kind = kind; this.team = team;
            this.cause = cause; this.whatToTry = whatToTry; this.replay = replay;
        }

        /** Copy without the replay snapshot (snapshot break lists stay shallow). */
        Break stripped() { return new Break(second, kind, team, cause, whatToTry, null); }
    }

    /** Measured shape of one team at one instant. All values measured, none asserted. */
    static final class Shape {
        double defLineX;        // mean DEF x in own frame
        double midLineX;
        double fwdLineX;
        double lineDistanceDefMid;
        double lineDistanceMidFwd;
        double width;           // outfield y range
        double compactness;     // outfield x range in own frame
        double offsideLineX;    // second-last defender, in the attacking team's frame
        int restDefenceCount;   // ALL outfield players goal-side of the ball (actual cover)
        int restGroupGoalSide;  // designated rest group (deepest restDefenceMin) goal-side of the ball
        double restGroupMeanFrameX; // mean frame x of the designated rest group (0 if none)
    }

    /**
     * Summary of ONE {@link #run(double)} call: every counter, average and
     * break describes that call only, never cumulative across calls.
     * Assumption-driven; carries no goal/xG claim.
     */
    static final class Summary {
        final String assumptionLabel = ASSUMPTION_LABEL;
        /** Always false: this layer is not calibrated and must never be read as such. */
        final boolean calibrated = false;
        /** Seconds actually simulated (duration rounded to whole ticks). */
        double seconds;
        int ticks;
        int agentCount;
        int passesAttempted, passesCompleted, interceptions, tacklesWon, turnovers;
        int passesAttemptedFor, passesAttemptedAgainst;
        int passesCompletedFor, passesCompletedAgainst;
        int turnoversFor, turnoversAgainst;
        /** Turnover accounting is exact: turnovers = interceptions + tacklesWon + misplacedPasses + offsides. */
        int misplacedPasses, offsides;
        int pressTriggersFiredFor, pressTriggersFiredAgainst;
        double avgDefLineFor;
        int shotZoneEntriesFor, shotZoneEntriesAgainst;
        double avgVisibleLanes;
        double avgWidthFor, avgCompactnessFor, avgLineDistanceFor;
        /** Mean designated rest-group members goal-side of the ball (attacking-half possession). */
        double avgRestDefenceFor;
        /** Mean metres the designated rest group sat behind the ball (same ticks). */
        double avgRestGroupDepthFor;
        int minRestDefenceFor = Integer.MAX_VALUE;
        double avgOffsideLineFor;
        final List<Break> breaks = new ArrayList<>();
        /** Written principles with no mapped behaviour, per team (never silent). */
        final List<String> unmappedPrinciplesFor = new ArrayList<>();
        final List<String> unmappedPrinciplesAgainst = new ArrayList<>();
        /** Distance covered DURING this call, per our slot. */
        double[] distanceBySlotFor = new double[11];
        /** Fatigue at the end of this call, per our slot. */
        double[] fatigueBySlotFor = new double[11];
    }

    /** Exact branch point: agents, ball, clock, counters and RNG state. */
    static final class Snapshot {
        /** Origin identity: restore into a different formation/tick layer is refused. */
        String[] originFormations;
        double originTickSeconds;
        List<Agent> agents;
        Policy[] policies;
        Policy basePolicyFor;
        String currentInstruction;
        int ballOwner; double ballX, ballY, ballTargetX, ballTargetY;
        int ballReceiver; boolean ballInFlight; int ballPassTeam;
        double clock, decisionCooldown, pressWindowUntil, counterPressUntil;
        int pressTeam, counterPressTeam, lastTriggerTeam;
        long rngState;
        int passesAttempted, passesCompleted, interceptions, tacklesWon, turnovers;
        int passesAttemptedFor, passesAttemptedAgainst;
        int passesCompletedFor, passesCompletedAgainst, turnoversFor, turnoversAgainst;
        int misplacedPasses, offsides;
        int pressTriggersFiredFor, pressTriggersFiredAgainst, shotZoneEntriesFor, shotZoneEntriesAgainst;
        double defLineSum;
        List<Break> breaks;
        double laneSum, widthSum, compactSum, lineDistSum, restSum, restDepthSum, offsideSum;
        int metricTicks, laneTicks, restTicks, minRest;
        double[] ballWonAt;
        boolean pendingLineBreaking, pendingOffside;
        double pendingPassSecond, pendingLaneOpenness;
        int pendingReceiverSlot;
        int pressEngagedTeam, pressEngagedPresserSlot, pressEngagedCarrierSlot;
        double pressEngagedAt;
    }

    // ------------------------------------------------------------------
    // Engine state.
    // ------------------------------------------------------------------

    private final List<Agent> agents = new ArrayList<>();
    private final Policy[] policies = new Policy[2];
    /** Our policy before the current coach instruction (instructions replace, never ratchet). */
    private Policy basePolicyFor;
    private String currentInstruction;
    private final String[] formations = new String[2];
    private final double tickSeconds;
    private long rngState;
    private double clock;
    private int ballOwner;            // index into agents, -1 while in flight
    private double ballX, ballY;
    private boolean ballInFlight;
    private int ballReceiver = -1;
    private int ballPassTeam;
    private double ballTargetX, ballTargetY;
    private double decisionCooldown;
    private double pressWindowUntil = -1;
    private int pressTeam = -1;
    private double counterPressUntil = -1;
    private int counterPressTeam = -1;
    /** When each team last won the ball in open play (-inf = not a win: kickoff/restart). */
    private final double[] ballWonAt = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
    // Pending pass facts, judged on receipt (never at pass start).
    private boolean pendingLineBreaking, pendingOffside;
    private double pendingPassSecond, pendingLaneOpenness;
    private int pendingReceiverSlot = -1;
    // Observed press engagement, for press-beaten as an observed escape.
    private int pressEngagedTeam = -1, pressEngagedPresserSlot = -1, pressEngagedCarrierSlot = -1;
    private double pressEngagedAt = -1;
    // Metric accumulators (reset per run() call: Summary is per-call).
    private double laneSum, widthSum, compactSum, lineDistSum, restSum, restDepthSum, offsideSum;
    private int metricTicks, laneTicks, restTicks, minRest = Integer.MAX_VALUE;
    private int passesAttempted, passesCompleted, interceptions, tacklesWon, turnovers;
    private int passesAttemptedFor, passesAttemptedAgainst;
        int passesCompletedFor, passesCompletedAgainst, turnoversFor, turnoversAgainst;
    private int misplacedPasses, offsides;
    private int pressTriggersFiredFor, pressTriggersFiredAgainst, shotZoneEntriesFor, shotZoneEntriesAgainst;
    private double defLineSum;
    private final List<Break> breaks = new ArrayList<>();

    private SimAgentLayer(String formationFor, String formationAgainst,
                          Policy policyFor, Policy policyAgainst,
                          long seed, double tickSeconds) {
        if (!isKnownFormation(formationFor) || !isKnownFormation(formationAgainst)) {
            throw new IllegalArgumentException("unknown formation: "
                    + formationFor + " / " + formationAgainst);
        }
        if (policyFor == null || policyAgainst == null) {
            throw new IllegalArgumentException("policies must not be null (empty Policy = absent behaviour)");
        }
        if (!Double.isFinite(tickSeconds) || !(tickSeconds > 0)) {
            throw new IllegalArgumentException("tickSeconds must be positive: " + tickSeconds);
        }
        this.formations[0] = formationFor;
        this.formations[1] = formationAgainst;
        this.basePolicyFor = policyFor.copy();
        this.policies[0] = policyFor.copy();
        this.policies[1] = policyAgainst.copy();
        this.tickSeconds = tickSeconds;
        this.rngState = seed == 0 ? 0x9E3779B97F4A7C15L : seed;
        buildTeam(0, formationFor);
        buildTeam(1, formationAgainst);
        resetKickOff(0);
    }

    /**
     * Build from the live match state under the stretch shell: our
     * formation and principles from the written model, opponent from its
     * profile, initial fatigue from the team scalars, ten men honoured.
     * The coach's moment instruction is applied to our policy.
     */
    static SimAgentLayer fromMatchState(MatchState state, SimDecision decision, double tickSeconds) {
        GameLabEngine.Model m = state.model;
        Policy ours = policyFromModel(m);
        String formationFor = m.formation.get("attack");
        String formationAgainst = state.opponent.formation;
        SimAgentLayer layer = new SimAgentLayer(
                isKnownFormation(formationFor) ? formationFor : "4-3-3",
                isKnownFormation(formationAgainst) ? formationAgainst : "4-4-2",
                ours, policyFromOpponent(state.opponent),
                state.seed * 31L + state.minute, tickSeconds);
        if (decision != null) layer.setInstruction(decision.optionId);
        for (Agent a : layer.agents) {
            a.fatigue = a.team == 0 ? state.fatigueFor : state.fatigueAgainst;
        }
        if (state.downToTen) layer.removeOneOutfield(0);
        return layer;
    }

    /** Direct construction for tests and what-if branches. */
    static SimAgentLayer create(String formationFor, String formationAgainst,
                                Policy policyFor, Policy policyAgainst,
                                long seed, double tickSeconds) {
        return new SimAgentLayer(formationFor, formationAgainst, policyFor, policyAgainst, seed, tickSeconds);
    }

    static boolean isKnownFormation(String formation) {
        if (formation == null) return false;
        for (String f : GameLabEngine.FORMATIONS) if (f.equals(formation)) return true;
        return false;
    }

    private void buildTeam(int team, String formation) {
        int[][] base = GameLabEngine.positions(formation);
        int[] lineOf = linesFor(formation);
        for (int slot = 0; slot < 11; slot++) {
            // Formation grid is x 0..100, y 0..64 (centre 32): scale to metres.
            double fx = base[slot][0] / 100.0 * PITCH_LENGTH;
            double fy = base[slot][1] / 64.0 * PITCH_WIDTH;
            double x = team == 0 ? fx : PITCH_LENGTH - fx;
            double heading = team == 0 ? 0.0 : Math.PI;
            int line = lineOf[slot];
            double maxSpeed = line == 0 ? 5.5 : line == 1 ? 8.2 : line == 2 ? 8.6 : 9.2;
            // Wide slots are quicker, central slots pass better (assumption).
            double wide = Math.abs(fy - PITCH_WIDTH / 2.0) / (PITCH_WIDTH / 2.0);
            maxSpeed += 0.5 * wide;
            double pass = line == 2 ? 0.78 : line == 1 ? 0.7 : line == 3 ? 0.68 : 0.6;
            double touch = line == 3 ? 0.76 : 0.72;
            double decision = line == 2 ? 0.78 : 0.7;
            agents.add(new Agent(team, slot, line, x, fy, heading, maxSpeed, pass, touch, decision));
        }
    }

    /** Line index per slot from the formation string, e.g. 4-2-3-1 -> GK,4,2,3,1 grouped to DEF/MID/FWD. */
    static int[] linesFor(String formation) {
        int[] out = new int[11];
        out[0] = 0;
        String[] parts = (formation == null ? "4-3-3" : formation).split("-");
        List<Integer> counts = new ArrayList<>();
        for (String part : parts) {
            try { counts.add(Integer.parseInt(part.trim())); } catch (NumberFormatException ignored) { }
        }
        if (counts.isEmpty()) { counts.add(4); counts.add(3); counts.add(3); }
        int slot = 1;
        for (int li = 0; li < counts.size() && slot < 11; li++) {
            int line = li == 0 ? 1 : (li == counts.size() - 1 ? 3 : 2);
            for (int k = 0; k < counts.get(li) && slot < 11; k++) out[slot++] = line;
        }
        while (slot < 11) out[slot++] = 2;
        return out;
    }

    private void removeOneOutfield(int team) {
        // The sent-off player is a forward: shape keeps its cover, loses an outlet.
        for (int i = agents.size() - 1; i >= 0; i--) {
            Agent a = agents.get(i);
            if (a.team == team && a.line == 3 && a.active) { a.active = false; return; }
        }
    }

    /**
     * Episode restart after a shot-zone entry: the defending team restarts
     * deep from its keeper, as after a goal kick or a save. Restarting at
     * the centre spot every episode made attacks artificially short.
     */
    private void resetDeepRestart(int teamWithBall) {
        resetKickOff(teamWithBall);
        Agent keeper = agentBySlot(teamWithBall, 0);
        ballOwner = agents.indexOf(keeper);
        ballX = keeper.x; ballY = keeper.y;
        decisionCooldown = 2.0;
    }

    private void resetKickOff(int teamWithBall) {
        for (Agent a : agents) {
            int[][] base = GameLabEngine.positions(formations[a.team]);
            double fx = base[a.slot][0] / 100.0 * PITCH_LENGTH;
            a.x = a.team == 0 ? fx : PITCH_LENGTH - fx;
            a.y = base[a.slot][1] / 64.0 * PITCH_WIDTH;
            a.heading = a.team == 0 ? 0.0 : Math.PI;
            a.speed = 0;
        }
        Agent taker = nearestTo(teamWithBall, PITCH_LENGTH / 2.0, PITCH_WIDTH / 2.0, true);
        taker.x = PITCH_LENGTH / 2.0; taker.y = PITCH_WIDTH / 2.0;
        ballOwner = agents.indexOf(taker);
        ballInFlight = false; ballReceiver = -1;
        ballX = taker.x; ballY = taker.y;
        decisionCooldown = 1.0;
        pressWindowUntil = -1; counterPressUntil = -1;
        ballWonAt[0] = Double.NEGATIVE_INFINITY;
        ballWonAt[1] = Double.NEGATIVE_INFINITY;
        pressEngagedTeam = -1;
        pendingLineBreaking = false; pendingOffside = false;
    }

    /** Restart from kickoff with the given team in possession (what-if / symmetry checks). */
    void kickOff(int team) {
        if (team != 0 && team != 1) throw new IllegalArgumentException("team must be 0 or 1: " + team);
        resetKickOff(team);
    }

    // ------------------------------------------------------------------
    // Public control: pause, branch, intervene.
    // ------------------------------------------------------------------

    double clock() { return clock; }
    int agentCount() { int n = 0; for (Agent a : agents) if (a.active) n++; return n; }
    /** Defensive copies: callers cannot move agents by mutating the list entries. */
    List<Agent> agents() {
        List<Agent> out = new ArrayList<>();
        for (Agent a : agents) out.add(a.copy());
        return Collections.unmodifiableList(out);
    }
    /** Defensive copy: mutating the returned policy does not change the layer. */
    Policy policy(int team) { return policies[team].copy(); }
    int ballOwnerTeam() { return ballOwner >= 0 ? agents.get(ballOwner).team : -1; }
    double ballX() { return ballX; }
    double ballY() { return ballY; }

    /** Move one player while paused (brief: pause, move players, play on). */
    void moveAgent(int team, int slot, double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException(
                    "moveAgent coordinates must be finite: " + x + "," + y);
        }
        for (Agent a : agents) {
            if (a.team == team && a.slot == slot) {
                if (!a.active) {
                    throw new IllegalArgumentException(
                            "sent-off player cannot be moved: team=" + team + " slot=" + slot);
                }
                a.x = clamp(x, 0, PITCH_LENGTH);
                a.y = clamp(y, 0, PITCH_WIDTH);
                if (agents.indexOf(a) == ballOwner) { ballX = a.x; ballY = a.y; }
                return;
            }
        }
        throw new IllegalArgumentException("no agent team=" + team + " slot=" + slot);
    }

    /**
     * Change our instruction mid-run. Replace semantics: the instruction
     * is applied to a fresh copy of the base (model) policy, so biases
     * from a previous instruction never ratchet or linger.
     */
    void setInstruction(String optionId) {
        currentInstruction = optionId;
        policies[0] = basePolicyFor.copy();
        applyInstruction(policies[0], optionId);
    }

    String currentInstruction() { return currentInstruction; }

    Snapshot snapshot() {
        Snapshot s = new Snapshot();
        s.originFormations = new String[]{formations[0], formations[1]};
        s.originTickSeconds = tickSeconds;
        s.agents = new ArrayList<>();
        for (Agent a : agents) s.agents.add(a.copy());
        s.policies = new Policy[]{policies[0].copy(), policies[1].copy()};
        s.basePolicyFor = basePolicyFor.copy();
        s.currentInstruction = currentInstruction;
        s.ballOwner = ballOwner; s.ballX = ballX; s.ballY = ballY;
        s.ballInFlight = ballInFlight; s.ballReceiver = ballReceiver; s.ballPassTeam = ballPassTeam;
        s.ballTargetX = ballTargetX; s.ballTargetY = ballTargetY;
        s.clock = clock; s.decisionCooldown = decisionCooldown;
        s.pressWindowUntil = pressWindowUntil; s.pressTeam = pressTeam;
        s.counterPressUntil = counterPressUntil; s.counterPressTeam = counterPressTeam;
        s.rngState = rngState;
        s.passesAttempted = passesAttempted; s.passesCompleted = passesCompleted;
        s.interceptions = interceptions; s.tacklesWon = tacklesWon; s.turnovers = turnovers;
        s.passesAttemptedFor = passesAttemptedFor; s.passesAttemptedAgainst = passesAttemptedAgainst;
        s.passesCompletedFor = passesCompletedFor; s.passesCompletedAgainst = passesCompletedAgainst;
        s.turnoversFor = turnoversFor; s.turnoversAgainst = turnoversAgainst;
        s.misplacedPasses = misplacedPasses; s.offsides = offsides;
        s.pressTriggersFiredFor = pressTriggersFiredFor;
        s.pressTriggersFiredAgainst = pressTriggersFiredAgainst;
        s.defLineSum = defLineSum;
        s.breaks = new ArrayList<>();
        for (Break b : breaks) s.breaks.add(b.stripped());
        s.laneSum = laneSum; s.widthSum = widthSum; s.compactSum = compactSum;
        s.lineDistSum = lineDistSum; s.restSum = restSum; s.restDepthSum = restDepthSum;
        s.offsideSum = offsideSum;
        s.metricTicks = metricTicks; s.laneTicks = laneTicks; s.restTicks = restTicks; s.minRest = minRest;
        s.ballWonAt = ballWonAt.clone();
        s.pendingLineBreaking = pendingLineBreaking; s.pendingOffside = pendingOffside;
        s.pendingPassSecond = pendingPassSecond; s.pendingLaneOpenness = pendingLaneOpenness;
        s.pendingReceiverSlot = pendingReceiverSlot;
        s.pressEngagedTeam = pressEngagedTeam;
        s.pressEngagedPresserSlot = pressEngagedPresserSlot;
        s.pressEngagedCarrierSlot = pressEngagedCarrierSlot;
        s.pressEngagedAt = pressEngagedAt;
        return s;
    }

    /** Record a break on the actual event, with replay snapshot + what to try. */
    private void recordBreak(String kind, int team, String cause, String whatToTry) {
        breaks.add(new Break(clock, kind, team, cause, whatToTry, snapshot()));
    }

    void restore(Snapshot s) {
        if (s == null) throw new IllegalArgumentException("snapshot must not be null");
        if (s.originFormations == null
                || !formations[0].equals(s.originFormations[0])
                || !formations[1].equals(s.originFormations[1])
                || tickSeconds != s.originTickSeconds
                || s.agents == null || s.agents.size() != agents.size()) {
            throw new IllegalArgumentException("foreign snapshot refused: origin "
                    + (s.originFormations == null ? "?" : s.originFormations[0] + "/" + s.originFormations[1])
                    + " tick " + s.originTickSeconds
                    + " does not match this layer " + formations[0] + "/" + formations[1]
                    + " tick " + tickSeconds);
        }
        agents.clear();
        for (Agent a : s.agents) agents.add(a.copy());
        policies[0] = s.policies[0].copy();
        policies[1] = s.policies[1].copy();
        basePolicyFor = s.basePolicyFor.copy();
        currentInstruction = s.currentInstruction;
        ballOwner = s.ballOwner; ballX = s.ballX; ballY = s.ballY;
        ballInFlight = s.ballInFlight; ballReceiver = s.ballReceiver; ballPassTeam = s.ballPassTeam;
        ballTargetX = s.ballTargetX; ballTargetY = s.ballTargetY;
        clock = s.clock; decisionCooldown = s.decisionCooldown;
        pressWindowUntil = s.pressWindowUntil; pressTeam = s.pressTeam;
        counterPressUntil = s.counterPressUntil; counterPressTeam = s.counterPressTeam;
        rngState = s.rngState;
        passesAttempted = s.passesAttempted; passesCompleted = s.passesCompleted;
        interceptions = s.interceptions; tacklesWon = s.tacklesWon; turnovers = s.turnovers;
        passesAttemptedFor = s.passesAttemptedFor; passesAttemptedAgainst = s.passesAttemptedAgainst;
        passesCompletedFor = s.passesCompletedFor; passesCompletedAgainst = s.passesCompletedAgainst;
        turnoversFor = s.turnoversFor; turnoversAgainst = s.turnoversAgainst;
        misplacedPasses = s.misplacedPasses; offsides = s.offsides;
        pressTriggersFiredFor = s.pressTriggersFiredFor;
        pressTriggersFiredAgainst = s.pressTriggersFiredAgainst;
        defLineSum = s.defLineSum;
        shotZoneEntriesFor = s.shotZoneEntriesFor; shotZoneEntriesAgainst = s.shotZoneEntriesAgainst;
        breaks.clear(); breaks.addAll(s.breaks);
        laneSum = s.laneSum; widthSum = s.widthSum; compactSum = s.compactSum;
        lineDistSum = s.lineDistSum; restSum = s.restSum; restDepthSum = s.restDepthSum;
        offsideSum = s.offsideSum;
        metricTicks = s.metricTicks; laneTicks = s.laneTicks; restTicks = s.restTicks; minRest = s.minRest;
        ballWonAt[0] = s.ballWonAt[0]; ballWonAt[1] = s.ballWonAt[1];
        pendingLineBreaking = s.pendingLineBreaking; pendingOffside = s.pendingOffside;
        pendingPassSecond = s.pendingPassSecond; pendingLaneOpenness = s.pendingLaneOpenness;
        pendingReceiverSlot = s.pendingReceiverSlot;
        pressEngagedTeam = s.pressEngagedTeam;
        pressEngagedPresserSlot = s.pressEngagedPresserSlot;
        pressEngagedCarrierSlot = s.pressEngagedCarrierSlot;
        pressEngagedAt = s.pressEngagedAt;
    }

    // ------------------------------------------------------------------
    // Perception: visible passing lanes with occlusion.
    // ------------------------------------------------------------------

    /**
     * Lanes from the current carrier to every active team-mate. A lane is
     * visible only inside a 150-degree body-orientation field of view;
     * openness falls with the closest opponent's distance to the corridor
     * AHEAD of the carrier (projection along the lane in [0,1], goalkeeper
     * included). An opponent behind the carrier cannot block a lane ahead;
     * an opponent tight on the receiver counts as marking, not corridor
     * occlusion. Team-mates on the corridor do not occlude (assumption).
     */
    List<Lane> perceiveLanes() {
        List<Lane> out = new ArrayList<>();
        if (ballOwner < 0) return out;
        Agent carrier = agents.get(ballOwner);
        double oppMidFrameX = meanFrameX(1 - carrier.team, 2);
        double carrierFrame = carrier.frameX();
        for (Agent mate : agents) {
            if (mate.team != carrier.team || mate == carrier || !mate.active) continue;
            double dx = mate.x - carrier.x, dy = mate.y - carrier.y;
            double dist = Math.hypot(dx, dy);
            double angle = Math.abs(angleDiff(Math.atan2(dy, dx), carrier.heading));
            boolean visible = angle <= Math.toRadians(75.0);
            double clearance = Double.MAX_VALUE;
            for (Agent opp : agents) {
                if (opp.team == carrier.team || !opp.active) continue; // GK occludes too
                double t = projectionT(opp.x, opp.y, carrier.x, carrier.y, mate.x, mate.y);
                if (t >= 0.0 && t <= 1.0) {
                    clearance = Math.min(clearance,
                            pointSegmentDistance(opp.x, opp.y, carrier.x, carrier.y, mate.x, mate.y));
                }
                // Marking the receiver: tight opponent on the receiver
                // closes the lane even if just beyond the endpoint.
                double dReceiver = Math.hypot(opp.x - mate.x, opp.y - mate.y);
                if (dReceiver < 1.2) clearance = Math.min(clearance, dReceiver);
            }
            double openness = clamp((clearance - 0.8) / 3.2, 0.0, 1.0);
            // Line-breaking means the PASS crosses the opponent midfield
            // line: carrier behind it, receiver beyond it. A sideways pass
            // to an already-advanced team-mate does not count.
            double mateFrame = carrier.team == 0 ? mate.x : PITCH_LENGTH - mate.x;
            double oppMidInCarrierFrame = PITCH_LENGTH - oppMidFrameX;
            boolean lineBreaking = carrierFrame < oppMidInCarrierFrame
                    && mateFrame > oppMidInCarrierFrame;
            boolean farSide = (carrier.y - PITCH_WIDTH / 2.0) * (mate.y - PITCH_WIDTH / 2.0) < 0
                    && Math.abs(mate.y - carrier.y) > 24.0;
            out.add(new Lane(mate.slot, dist, openness, visible, lineBreaking, farSide));
        }
        return out;
    }

    /** Measured shape of a team right now. */
    Shape shapeOf(int team) {
        Shape s = new Shape();
        s.defLineX = meanFrameX(team, 1);
        s.midLineX = meanFrameX(team, 2);
        s.fwdLineX = meanFrameX(team, 3);
        s.lineDistanceDefMid = Math.abs(s.midLineX - s.defLineX);
        s.lineDistanceMidFwd = Math.abs(s.fwdLineX - s.midLineX);
        double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        int rest = 0;
        double ballFrame = team == 0 ? ballX : PITCH_LENGTH - ballX;
        List<Agent> outfield = new ArrayList<>();
        for (Agent a : agents) {
            if (a.team != team || !a.active || a.line == 0) continue;
            outfield.add(a);
            minY = Math.min(minY, a.y); maxY = Math.max(maxY, a.y);
            minX = Math.min(minX, a.frameX()); maxX = Math.max(maxX, a.frameX());
            if (a.frameX() < ballFrame - 1.0) rest++;
        }
        s.width = maxY - minY;
        s.compactness = maxX - minX;
        s.restDefenceCount = rest;
        // Designated rest group: the deepest restDefenceMin outfielders
        // (the group the controller holds), measured separately from all
        // goal-side players so the metric cannot be diluted by shape.
        outfield.sort((u, v) -> Double.compare(u.frameX(), v.frameX()));
        int group = Math.min(policies[team].restDefenceMin, outfield.size());
        int groupGoalSide = 0;
        double groupSum = 0;
        for (int i = 0; i < group; i++) {
            Agent a = outfield.get(i);
            groupSum += a.frameX();
            if (a.frameX() < ballFrame - 1.0) groupGoalSide++;
        }
        s.restGroupGoalSide = groupGoalSide;
        s.restGroupMeanFrameX = group == 0 ? 0.0 : groupSum / group;
        // Offside line for this team attacking: second-last opponent (incl. GK).
        List<Double> oppFrame = new ArrayList<>();
        for (Agent a : agents) {
            if (a.team == team || !a.active) continue;
            oppFrame.add(team == 0 ? a.x : PITCH_LENGTH - a.x);
        }
        Collections.sort(oppFrame);
        s.offsideLineX = oppFrame.size() >= 2
                ? oppFrame.get(oppFrame.size() - 2) : PITCH_LENGTH;
        return s;
    }

    // ------------------------------------------------------------------
    // Running.
    // ------------------------------------------------------------------

    /**
     * Advance the simulation by the given seconds at the configured tick
     * (rounded to whole ticks; the Summary reports seconds actually
     * simulated). The Summary describes THIS call only. Negative or NaN
     * durations are refused.
     */
    Summary run(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0) {
            throw new IllegalArgumentException("run seconds must be >= 0: " + seconds);
        }
        resetAccumulators();
        double[] distanceStart = new double[agents.size()];
        for (int i = 0; i < agents.size(); i++) distanceStart[i] = agents.get(i).distanceCovered;
        int ticks = (int) Math.round(seconds / tickSeconds);
        for (int i = 0; i < ticks; i++) tick();
        return summary(ticks * tickSeconds, ticks, distanceStart);
    }

    private void resetAccumulators() {
        laneSum = widthSum = compactSum = lineDistSum = restSum = restDepthSum = offsideSum = 0;
        defLineSum = 0;
        metricTicks = laneTicks = restTicks = 0;
        minRest = Integer.MAX_VALUE;
        passesAttempted = passesCompleted = interceptions = tacklesWon = turnovers = 0;
        passesAttemptedFor = passesAttemptedAgainst = 0;
        passesCompletedFor = passesCompletedAgainst = turnoversFor = turnoversAgainst = 0;
        misplacedPasses = offsides = 0;
        pressTriggersFiredFor = pressTriggersFiredAgainst = 0;
        shotZoneEntriesFor = shotZoneEntriesAgainst = 0;
        breaks.clear();
    }

    private Summary summary(double seconds, int ticks, double[] distanceStart) {
        Summary s = new Summary();
        s.seconds = seconds; s.ticks = ticks; s.agentCount = agentCount();
        s.passesAttempted = passesAttempted; s.passesCompleted = passesCompleted;
        s.interceptions = interceptions; s.tacklesWon = tacklesWon; s.turnovers = turnovers;
        s.passesCompletedFor = passesCompletedFor; s.passesCompletedAgainst = passesCompletedAgainst;
        s.passesAttemptedFor = passesAttemptedFor; s.passesAttemptedAgainst = passesAttemptedAgainst;
        s.turnoversFor = turnoversFor; s.turnoversAgainst = turnoversAgainst;
        s.misplacedPasses = misplacedPasses; s.offsides = offsides;
        s.pressTriggersFiredFor = pressTriggersFiredFor;
        s.pressTriggersFiredAgainst = pressTriggersFiredAgainst;
        s.shotZoneEntriesFor = shotZoneEntriesFor; s.shotZoneEntriesAgainst = shotZoneEntriesAgainst;
        if (metricTicks > 0) {
            s.avgVisibleLanes = laneTicks == 0 ? 0.0 : laneSum / laneTicks;
            s.avgWidthFor = widthSum / metricTicks;
            s.avgCompactnessFor = compactSum / metricTicks;
            s.avgLineDistanceFor = lineDistSum / metricTicks;
            s.avgRestDefenceFor = restTicks == 0 ? 0.0 : restSum / restTicks;
            s.avgRestGroupDepthFor = restTicks == 0 ? 0.0 : restDepthSum / restTicks;
            s.avgOffsideLineFor = offsideSum / metricTicks;
            s.avgDefLineFor = defLineSum / metricTicks;
        }
        s.minRestDefenceFor = minRest == Integer.MAX_VALUE ? 0 : minRest;
        s.breaks.addAll(breaks);
        s.unmappedPrinciplesFor.addAll(policies[0].unmappedPrinciples);
        s.unmappedPrinciplesAgainst.addAll(policies[1].unmappedPrinciples);
        for (int i = 0; i < agents.size(); i++) {
            Agent a = agents.get(i);
            if (a.team == 0) {
                s.distanceBySlotFor[a.slot] = a.distanceCovered - distanceStart[i];
                s.fatigueBySlotFor[a.slot] = a.fatigue;
            }
        }
        return s;
    }

    /**
     * One outer tick, integrated in fixed internal steps of at most 0.25s
     * so 1s, 0.5s and 0.25s ticks are the same model at the same rates
     * (every per-step probability and movement term is scaled by the
     * internal step). Movement inside a step is simultaneous: targets
     * AND movement deltas (including the carrier's blocker check) are
     * computed from start-of-step positions and applied together.
     */
    private void tick() {
        int subSteps = Math.max(1, (int) Math.round(tickSeconds / 0.25));
        double h = tickSeconds / subSteps;
        for (int i = 0; i < subSteps; i++) subTick(h);
    }

    private void subTick(double dt) {
        clock += dt;
        int possessionTeam = ballOwner >= 0 ? agents.get(ballOwner).team
                : (ballReceiver >= 0 ? agents.get(ballReceiver).team : 0);

        // Decisions first, then simultaneous movement, then ball flight.
        if (ballOwner >= 0) {
            decisionCooldown -= dt;
            // Pressure forces an earlier decision: no dribbling through a
            // set defence for seconds at a time.
            if (nearestOpponentDistance(agents.get(ballOwner)) < 4.0) {
                decisionCooldown -= dt * 2.0;
            }
            if (decisionCooldown <= 0) decide();
        }
        // Start-of-step snapshot: nothing below reads a moved position.
        int n = agents.size();
        double[] sx = new double[n], sy = new double[n];
        for (int i = 0; i < n; i++) { sx[i] = agents.get(i).x; sy[i] = agents.get(i).y; }
        boolean[] restFlags = restFlags(sx);
        double[] offside = {offsideLineAt(0, sx), offsideLineAt(1, sx)};
        double[] defMean = {meanFrameXAt(0, 1, sx), meanFrameXAt(1, 1, sx)};
        double[][] moves = new double[n][];
        for (int i = 0; i < n; i++) {
            Agent a = agents.get(i);
            if (!a.active) continue;
            double[] target = targetFor(a, i, possessionTeam, sx, sy, restFlags, offside, defMean);
            moves[i] = computeMove(a, i, target[0], target[1], dt, sx, sy);
        }
        // Apply together.
        for (int i = 0; i < n; i++) {
            if (moves[i] == null) continue;
            Agent a = agents.get(i);
            a.x = moves[i][0]; a.y = moves[i][1];
            a.speed = moves[i][2]; a.heading = moves[i][3];
            a.distanceCovered += moves[i][4];
            // Fatigue: rises with speed above jogging, recovers below it.
            if (a.speed > 3.5) a.fatigue += dt * (a.speed - 3.5) * 0.055;
            else a.fatigue -= dt * 0.06;
            a.fatigue = clamp(a.fatigue, 0.0, 100.0);
            // Speed never exceeds the (possibly just-lowered) fatigue cap.
            a.speed = Math.min(a.speed, a.speedCap());
        }
        if (ballInFlight) advanceBallFlight(dt);
        else if (ballOwner >= 0) {
            int carrierIdx = ballOwner;
            Agent carrier = agents.get(carrierIdx);
            ballX = carrier.x; ballY = carrier.y;
            tryTackle(dt);
            if (ballOwner == carrierIdx) checkShotZone(carrier);
        }
        observePressEscape();
        recordMetrics();
    }

    private void recordMetrics() {
        Shape ours = shapeOf(0);
        widthSum += ours.width;
        defLineSum += ours.defLineX;
        compactSum += ours.compactness;
        lineDistSum += (ours.lineDistanceDefMid + ours.lineDistanceMidFwd) / 2.0;
        offsideSum += ours.offsideLineX;
        if (ballOwner >= 0 && agents.get(ballOwner).team == 0) {
            int visible = 0;
            for (Lane l : perceiveLanes()) if (l.visible && l.openness > 0.25) visible++;
            laneSum += visible;
            laneTicks++;
            if (ballX > PITCH_LENGTH / 2.0) {
                // Rest metric measures the designated rest group only.
                restSum += ours.restGroupGoalSide;
                restDepthSum += policies[0].restDefenceMin > 0
                        ? ballX - ours.restGroupMeanFrameX : 0.0;
                restTicks++;
                minRest = Math.min(minRest, ours.restGroupGoalSide);
            }
        }
        metricTicks++;
    }

    // Start-of-step snapshot helpers (simultaneous movement).

    private double frameXAt(Agent a, double x) { return a.team == 0 ? x : PITCH_LENGTH - x; }

    private double meanFrameXAt(int team, int line, double[] sx) {
        double sum = 0; int n = 0;
        for (int i = 0; i < agents.size(); i++) {
            Agent a = agents.get(i);
            if (a.team == team && a.active && a.line == line) { sum += frameXAt(a, sx[i]); n++; }
        }
        return n == 0 ? 0.0 : sum / n;
    }

    private double offsideLineAt(int team, double[] sx) {
        List<Double> oppFrame = new ArrayList<>();
        for (int i = 0; i < agents.size(); i++) {
            Agent a = agents.get(i);
            if (a.team == team || !a.active) continue;
            oppFrame.add(team == 0 ? sx[i] : PITCH_LENGTH - sx[i]);
        }
        Collections.sort(oppFrame);
        return oppFrame.size() >= 2 ? oppFrame.get(oppFrame.size() - 2) : PITCH_LENGTH;
    }

    /** Designated rest group per team at start of step: deepest restDefenceMin outfielders. */
    private boolean[] restFlags(double[] sx) {
        boolean[] flags = new boolean[agents.size()];
        for (int team = 0; team < 2; team++) {
            int count = policies[team].restDefenceMin;
            if (count <= 0) continue;
            List<Integer> outfield = new ArrayList<>();
            for (int i = 0; i < agents.size(); i++) {
                Agent a = agents.get(i);
                if (a.team == team && a.active && a.line >= 1) outfield.add(i);
            }
            outfield.sort((u, v) -> Double.compare(
                    frameXAt(agents.get(u), sx[u]), frameXAt(agents.get(v), sx[v])));
            for (int k = 0; k < Math.min(count, outfield.size()); k++) flags[outfield.get(k)] = true;
        }
        return flags;
    }

    /** Nearest opposing outfielder index at snapshot positions, or -1. */
    private int nearestOpponentIdx(Agent a, int self, double[] sx, double[] sy) {
        int best = -1; double bestD = Double.MAX_VALUE;
        for (int i = 0; i < agents.size(); i++) {
            Agent o = agents.get(i);
            if (o.team == a.team || !o.active || o.line == 0) continue;
            double d = Math.hypot(sx[i] - sx[self], sy[i] - sy[self]);
            if (d < bestD) { bestD = d; best = i; }
        }
        return best;
    }

    /** Rank by distance to carrier among defending outfield at snapshot positions. */
    private int pressRank(Agent a, int self, double[] sx, double[] sy) {
        if (ballOwner < 0) return 99;
        double mine = Math.hypot(sx[self] - sx[ballOwner], sy[self] - sy[ballOwner]);
        int rank = 0;
        for (int i = 0; i < agents.size(); i++) {
            Agent o = agents.get(i);
            if (o.team != a.team || !o.active || o.line == 0 || i == self) continue;
            if (Math.hypot(sx[i] - sx[ballOwner], sy[i] - sy[ballOwner]) < mine) rank++;
        }
        return rank;
    }

    /** Press window active for a team: written trigger, counter-press, or press-high instruction. */
    private boolean pressWindowActive(int team) {
        return policies[team].pressAlways
                || (pressTeam == team && clock <= pressWindowUntil)
                || (counterPressTeam == team && clock <= counterPressUntil);
    }

    // ------------------------------------------------------------------
    // Shape controller.
    // ------------------------------------------------------------------

    /** Target for one agent from current positions (tests / what-if inspection). */
    double[] targetFor(Agent a, int possessionTeam) {
        int n = agents.size();
        double[] sx = new double[n], sy = new double[n];
        for (int i = 0; i < n; i++) { sx[i] = agents.get(i).x; sy[i] = agents.get(i).y; }
        int self = -1;
        for (int i = 0; i < n; i++) {
            Agent o = agents.get(i);
            if (o.team == a.team && o.slot == a.slot) self = i;
        }
        if (self < 0) throw new IllegalArgumentException("no agent team=" + a.team + " slot=" + a.slot);
        return targetFor(a, self, possessionTeam, sx, sy, restFlags(sx),
                new double[]{offsideLineAt(0, sx), offsideLineAt(1, sx)},
                new double[]{meanFrameXAt(0, 1, sx), meanFrameXAt(1, 1, sx)});
    }

    /**
     * Shape-controller target from start-of-step snapshot positions only.
     * Principle behaviours exist only when the policy field is set (empty
     * model: formation shape + block shift, nothing else). The offside cap
     * is applied LAST for every non-carrier outfielder in possession, so
     * support runs and crowdBox can never override it.
     */
    private double[] targetFor(Agent a, int self, int possessionTeam, double[] sx, double[] sy,
                               boolean[] restFlags, double[] offside, double[] defMean) {
        if (ballInFlight && ballReceiver == self) {
            return new double[]{ballTargetX, ballTargetY};
        }
        Policy p = policies[a.team];
        boolean inPossession = a.team == possessionTeam;
        boolean isCarrier = ballOwner == self;
        int[][] base = GameLabEngine.positions(formations[a.team]);
        double baseFrameX = base[a.slot][0] / 100.0 * PITCH_LENGTH;
        double baseY = base[a.slot][1] / 64.0 * PITCH_WIDTH;
        double ballFrame = a.team == 0 ? ballX : PITCH_LENGTH - ballX;
        double effectiveLineDistance = p.lineDistanceTarget > 0 ? p.lineDistanceTarget : 14.0;

        // Block shift: the whole team slides toward the ball (baseline shape).
        double shift = (ballFrame - PITCH_LENGTH / 2.0) * (inPossession ? 0.52 : 0.38);
        double frameX = baseFrameX + shift;
        // Compactness pull only when a line-distance instruction exists.
        if (p.lineDistanceTarget > 0 && a.line != 0) {
            double natural = (a.line - 2) * 17.0;
            double wanted = (a.line - 2) * p.lineDistanceTarget;
            frameX += (wanted - natural) * 0.6;
        }
        // Width shaping only when a width instruction exists; ball-side
        // shift out of possession only with defensive organisation.
        boolean defensiveOrg = p.contain || p.zonalMark || p.manMark;
        double widthScale = p.widthTarget > 0
                ? (inPossession ? p.widthTarget / 52.0 : 0.78) : 1.0;
        double yShift = inPossession
                ? (p.supportRuns ? 0.12 : 0.0)
                : (defensiveOrg ? 0.30 : 0.0);
        double y = PITCH_WIDTH / 2.0 + (baseY - PITCH_WIDTH / 2.0) * widthScale
                + (ballY - PITCH_WIDTH / 2.0) * yShift;
        if (inPossession && p.overloadBallSide && a.line >= 2) {
            y += (ballY - PITCH_WIDTH / 2.0) * 0.25;
        }

        if (!inPossession) {
            // Defensive line anchor: with a line instruction the back line
            // actually sits at that height (adjusted for ball position),
            // so drop-block vs press-high is a measurable separation, not
            // a cap that rarely binds.
            if (a.line == 1 && p.lineHeight > 0) {
                double anchor = clamp(p.lineHeight + (ballFrame - PITCH_LENGTH / 2.0) * 0.30, 8.0, 60.0);
                frameX = 0.45 * frameX + 0.55 * anchor;
            }
            if (defensiveOrg && ballFrame < 42.0) {
                // Defenders drop toward their box when the ball is deep.
                if (a.line == 1) frameX = Math.min(frameX, Math.max(7.0, ballFrame - 5.0));
                if (a.line == 2) frameX = Math.min(frameX, ballFrame + 7.0);
            }
            // Line caps only with a line instruction.
            if (p.lineHeight > 0) {
                if (a.line == 1) frameX = Math.min(frameX, p.lineHeight);
                if (a.line == 2) frameX = Math.min(frameX, p.lineHeight + effectiveLineDistance);
                if (a.line == 3) frameX = Math.min(frameX, p.lineHeight + 2 * effectiveLineDistance + 6);
            }
            if (p.manMark && a.line >= 1 && ballOwner >= 0) {
                int mark = nearestOpponentIdx(a, self, sx, sy);
                if (mark >= 0) {
                    frameX = frameXAt(a, sx[mark]) - 2.0;
                    y = sy[mark];
                }
            }
            // Pressing: nearest two close the carrier ONLY inside a press
            // window (written trigger / counter-press / press-high
            // instruction). Intensity alone never presses.
            if (ballOwner >= 0 && a.line >= 1) {
                boolean window = pressWindowActive(a.team);
                int rank = pressRank(a, self, sx, sy);
                if (window && rank < 2) {
                    return new double[]{sx[ballOwner], sy[ballOwner]};
                }
                if (!window && rank == 0 && p.contain) {
                    // Contain: 2.8m goal-side of the carrier — but a deep
                    // block's nearest defender holds the line instead of
                    // stepping out to a carrier far beyond it.
                    double gx = a.team == 0 ? 0 : PITCH_LENGTH;
                    double dir = Math.signum(gx - sx[ballOwner]);
                    double containX = sx[ballOwner] + dir * 2.8;
                    double containFrame = frameXAt(a, containX);
                    if (p.lineHeight == 0 || containFrame <= p.lineHeight + 10.0) {
                        return new double[]{containX, sy[ballOwner]};
                    }
                }
                if (rank >= 1 && a.line == 1 && p.zonalMark) {
                    // Goal-side of the nearest opponent: cut the lane, not the man.
                    int mark = nearestOpponentIdx(a, self, sx, sy);
                    if (mark >= 0 && Math.hypot(sx[mark] - sx[self], sy[mark] - sy[self]) < 16.0) {
                        double gx = a.team == 0 ? 0 : PITCH_LENGTH;
                        double dir = Math.signum(gx - sx[mark]);
                        double markX = sx[mark] + dir * 2.5;
                        double markFrame = frameXAt(a, markX);
                        if (p.lineHeight == 0 || markFrame <= p.lineHeight + 8.0) {
                            return new double[]{markX, sy[mark]};
                        }
                    }
                }
            }
        } else {
            // Rest defence: designated group stays goal-side of the ball.
            if (restFlags[self]) {
                frameX = Math.min(frameX, ballFrame - 6.0);
            }
            if (p.supportRuns && a.line >= 2) {
                frameX += Math.max(0.0, ballFrame - PITCH_LENGTH / 2.0) * 0.22;
            }
            // Crowd the box (offside cap below still wins).
            if (p.crowdBox && a.line == 3 && ballFrame > 78.0) {
                frameX = Math.max(frameX, 88.0);
                y = PITCH_WIDTH / 2.0 + (y - PITCH_WIDTH / 2.0) * 0.4;
            }
            // Support joins the attack only with a support instruction.
            if (p.supportRuns && !restFlags[self]) {
                if (a.line == 3 && ballFrame > 38.0) frameX = Math.max(frameX, ballFrame + 4.0);
                if (a.line == 2 && ballFrame > 38.0) frameX = Math.max(frameX, ballFrame - 3.0);
                if (a.line == 1 && ballFrame > 55.0) frameX = Math.max(frameX, ballFrame - 10.0);
            }
            // Line discipline in possession only with a line instruction.
            if (p.lineHeight > 0) {
                if (a.line == 1) frameX = Math.min(frameX, p.lineHeight + 14.0);
                if (a.line == 2) frameX = Math.min(frameX, p.lineHeight + 34.0);
            }
            // Carrier dribbles toward goal space (baseline behaviour).
            if (isCarrier) {
                frameX = frameXAt(a, sx[self]) + 9.0;
                y = sy[self] + (PITCH_WIDTH / 2.0 - sy[self]) * 0.15;
                int blocker = nearestOpponentIdx(a, self, sx, sy);
                if (blocker >= 0) {
                    double blockerFrame = frameXAt(a, sx[blocker]);
                    double d = Math.hypot(sx[blocker] - sx[self], sy[blocker] - sy[self]);
                    if (blockerFrame > frameXAt(a, sx[self]) && d < 3.0) {
                        // Cannot run through a goal-side body: veer to the
                        // open side and check the run.
                        frameX = frameXAt(a, sx[self]) + 3.0;
                        y = sy[self] + (sy[self] >= sy[blocker] ? 9.0 : -9.0);
                    }
                }
            }
            // Offside cap LAST: no support/crowdBox/line rule overrides it.
            // Carrier exempt (he has the ball); level with the ball is
            // onside, so the cap is max(offside line, ball) - margin.
            if (!isCarrier && a.line >= 1) {
                double capFrame = Math.max(offside[a.team] - 0.5, ballFrame);
                frameX = Math.min(frameX, capFrame);
            }
        }
        if (a.line == 0) {
            // Keeper sweeps behind the line, follows ball y.
            frameX = inPossession ? 12.0
                    : (p.lineHeight > 0
                            ? clamp(p.lineHeight - 22.0, 6.0, 18.0)
                            : clamp(defMean[a.team] - 16.0, 6.0, 14.0));
            y = PITCH_WIDTH / 2.0 + (ballY - PITCH_WIDTH / 2.0) * 0.35;
        }
        double x = a.team == 0 ? frameX : PITCH_LENGTH - frameX;
        return new double[]{clamp(x, 1.0, PITCH_LENGTH - 1.0), clamp(y, 1.0, PITCH_WIDTH - 1.0)};
    }

    /**
     * Movement delta from start-of-step snapshot positions only (carrier
     * blocker/cap included), returned for simultaneous application:
     * {newX, newY, effectiveSpeed, newHeading, stepMetres}. Desired speed
     * is a dt-independent proportional controller; body orientation
     * constrains movement (moving against the heading is slower until
     * the turn completes), not just perception.
     */
    private double[] computeMove(Agent a, int self, double tx, double ty, double dt,
                                 double[] sx, double[] sy) {
        double dx = tx - sx[self], dy = ty - sy[self];
        double dist = Math.hypot(dx, dy);
        double cap = a.speedCap();
        if (ballOwner == self) {
            cap *= 0.68; // dribbling slows the carrier
            int blocker = nearestOpponentIdx(a, self, sx, sy);
            if (blocker >= 0 && Math.hypot(sx[blocker] - sx[self], sy[blocker] - sy[self]) < 3.0) {
                cap *= 0.55; // checked by a goal-side body
            }
        }
        double desired = dist < 0.6 ? 0.0 : Math.min(cap, dist * 0.9);
        if (dist < 4.0) desired = Math.min(desired, 1.2 + dist);
        double accel = 4.5; // m/s^2, assumption
        double speed = clamp(a.speed + clamp(desired - a.speed, -accel * dt, accel * dt), 0.0, cap);
        double newX = sx[self], newY = sy[self], step = 0.0;
        double headingTarget;
        if (dist > 0.01 && speed > 0.01) {
            double moveDir = Math.atan2(dy, dx);
            headingTarget = moveDir;
            double alignment = 0.4 + 0.6 * Math.max(0.0, Math.cos(angleDiff(moveDir, a.heading)));
            step = Math.min(dist, speed * dt) * alignment;
            newX += dx / dist * step;
            newY += dy / dist * step;
        } else {
            // Settled agents face the ball: orientation is perception.
            headingTarget = Math.atan2(ballY - sy[self], ballX - sx[self]);
        }
        newX = clamp(newX, 0.5, PITCH_LENGTH - 0.5);
        newY = clamp(newY, 0.5, PITCH_WIDTH - 0.5);
        step = Math.hypot(newX - sx[self], newY - sy[self]);
        double effectiveSpeed = dt > 0 ? step / dt : 0.0;
        double maxTurn = Math.toRadians(160.0) * dt; // assumption
        double newHeading = a.heading
                + clamp(angleDiff(headingTarget, a.heading), -maxTurn, maxTurn);
        return new double[]{newX, newY, effectiveSpeed, newHeading, step};
    }

    // ------------------------------------------------------------------
    // Decisions: principles as policies over perceived lanes.
    // ------------------------------------------------------------------

    private void decide() {
        Agent carrier = agents.get(ballOwner);
        Policy p = policies[carrier.team];
        decisionCooldown = 4.2 - 2.2 * carrier.decisionTech; // 2.0..4.2s, assumption
        double pressure = nearestOpponentDistance(carrier);
        List<Lane> lanes = perceiveLanes();

        Lane best = null;
        double bestScore = -1e9;
        for (Lane lane : lanes) {
            if (!lane.visible) continue;
            Agent mate = agentBySlot(carrier.team, lane.receiverSlot);
            double progress = mate.frameX() - carrier.frameX();
            // Every principle bonus is bias-gated: no playThrough written,
            // no line-breaking bonus; likewise switch/hold/long.
            double score = lane.openness * 3.6
                    + progress * 0.03
                    - lane.distance * 0.02
                    + (lane.lineBreaking ? 1.6 * p.throughBias : 0)
                    + (lane.farSide ? 1.4 * p.switchBias : 0)
                    + (progress < -6 ? 0.9 * p.holdBias : 0)
                    + (lane.distance > 34 ? 1.1 * p.longBias : 0)
                    + nextDouble() * 0.35;
            if (mate.line == 0) score -= 1.5; // back to keeper only under pressure
            if (score > bestScore) { bestScore = score; best = lane; }
        }
        boolean mustRelease = pressure < 2.2;
        boolean wantsPass = best != null && (mustRelease || bestScore > 0.4
                || nextDouble() < 0.55 + 0.25 * p.holdBias);
        // Direct counter keys to OUR ball-win, never the opponent's
        // counter-press window: drive first for 6s after we win it.
        if (p.directCounter && clock - ballWonAt[carrier.team] <= 6.0 && pressure > 4.0) {
            wantsPass = best != null && best.lineBreaking; // drive first, pass only through
        }
        if (wantsPass && best != null) {
            Agent mate = agentBySlot(carrier.team, best.receiverSlot);
            startPass(carrier, mate, best);
        }
        // Otherwise dribble: targetFor already drives the carrier forward.
    }

    private void startPass(Agent carrier, Agent mate, Lane lane) {
        passesAttempted++;
        if (carrier.team == 0) passesAttemptedFor++; else passesAttemptedAgainst++;
        ballPassTeam = carrier.team;
        // Pending facts judged on receipt, never recorded at pass start.
        pendingLineBreaking = lane.lineBreaking && lane.openness > 0.35;
        pendingLaneOpenness = lane.openness;
        pendingPassSecond = clock;
        pendingReceiverSlot = mate.slot;
        double offside = shapeOf(carrier.team).offsideLineX;
        pendingOffside = mate.frameX() > offside + 0.1
                && mate.frameX() > carrier.frameX() + 0.1;
        // Pass error grows with distance, pressure and low technique.
        double pressure = nearestOpponentDistance(carrier);
        double error = (1.0 - carrier.passTech) * lane.distance * 0.16
                + (pressure < 2.5 ? 1.6 : 0.0)
                + (1.0 - lane.openness) * 2.2;
        ballTargetX = clamp(mate.x + (nextDouble() - 0.5) * 2 * error, 0.5, PITCH_LENGTH - 0.5);
        ballTargetY = clamp(mate.y + (nextDouble() - 0.5) * 2 * error, 0.5, PITCH_WIDTH - 0.5);
        // A pass into a closed lane under pressure gets cut out: the ball
        // goes to the opponent nearest the corridor (keeper included).
        double cutOut = (1.0 - lane.openness) * 0.34
                + (pressure < 2.5 ? 0.14 : 0.0)
                + (1.0 - carrier.passTech) * 0.18
                + Math.max(0.0, lane.distance - 30.0) * 0.004;
        if (nextDouble() < cutOut) {
            Agent cutter = null; double bestD = Double.MAX_VALUE;
            for (Agent opp : agents) {
                if (opp.team == carrier.team || !opp.active) continue;
                double t = projectionT(opp.x, opp.y, carrier.x, carrier.y, mate.x, mate.y);
                if (t < 0.0 || t > 1.0) continue;
                double d = pointSegmentDistance(opp.x, opp.y, carrier.x, carrier.y, mate.x, mate.y);
                if (d < bestD) { bestD = d; cutter = opp; }
            }
            if (cutter != null) {
                ballTargetX = cutter.x; ballTargetY = cutter.y;
                ballReceiver = agents.indexOf(cutter);
                ballOwner = -1; ballInFlight = true;
                interceptions++;
                countTurnover(carrier.team);
                pendingLineBreaking = false; pendingOffside = false;
                // No trigger or line-broken break: the pass never arrived.
                return;
            }
        }
        ballReceiver = agents.indexOf(mate);
        ballOwner = -1;
        ballInFlight = true;
        // Trigger detection: a back pass or a wide receiver is a written
        // pressing cue for the defending team, if its model says so.
        boolean backPass = mate.frameX() < carrier.frameX() - 6.0;
        boolean wideReceiver = Math.abs(mate.y - PITCH_WIDTH / 2.0) > 24.0;
        int defending = 1 - carrier.team;
        if ((backPass || wideReceiver) && policies[defending].pressOnTrigger) {
            firePressTrigger(defending, backPass ? "back pass" : "wide receiver");
        }
    }

    private void countTurnover(int losingTeam) {
        turnovers++;
        if (losingTeam == 0) turnoversFor++; else turnoversAgainst++;
    }

    private void firePressTrigger(int team, String cue) {
        pressTeam = team;
        pressWindowUntil = clock + 4.0;
        if (team == 0) pressTriggersFiredFor++; else pressTriggersFiredAgainst++;
    }

    private void advanceBallFlight(double dt) {
        double dx = ballTargetX - ballX, dy = ballTargetY - ballY;
        double dist = Math.hypot(dx, dy);
        double ballSpeed = 17.0; // m/s, assumption
        double step = ballSpeed * dt;
        double newX = dist <= step ? ballTargetX : ballX + dx / dist * step;
        double newY = dist <= step ? ballTargetY : ballY + dy / dist * step;
        // Interception on the travelled segment (keeper included), with a
        // dt-scaled hazard so finer ticks sample the same rate: checked
        // before arrival, so a 1s tick cannot jump over an interceptor.
        Agent receiver = agents.get(ballReceiver);
        double pIntercept = 1.0 - Math.pow(1.0 - 0.55, dt);
        for (Agent opp : agents) {
            if (opp.team == receiver.team || !opp.active) continue;
            double t = projectionT(opp.x, opp.y, ballX, ballY, newX, newY);
            if (t < 0.0 || t > 1.0) continue;
            double d = pointSegmentDistance(opp.x, opp.y, ballX, ballY, newX, newY);
            if (d < 1.1 && nextDouble() < pIntercept) {
                interceptions++;
                countTurnover(ballPassTeam);
                pendingLineBreaking = false; pendingOffside = false;
                gainPossession(opp, "interception");
                return;
            }
        }
        ballX = newX; ballY = newY;
        if (dist <= step) receiveBall();
    }

    private void receiveBall() {
        Agent receiver = agents.get(ballReceiver);
        if (receiver.team != ballPassTeam) {
            ballInFlight = false;
            gainPossession(receiver, "interception");
            return;
        }
        double d = Math.hypot(receiver.x - ballX, receiver.y - ballY);
        ballInFlight = false;
        if (d > 3.2) {
            // Misplaced pass: nearest opponent collects.
            Agent collector = nearestTo(1 - receiver.team, ballX, ballY, false);
            misplacedPasses++;
            countTurnover(receiver.team);
            pendingLineBreaking = false; pendingOffside = false;
            gainPossession(collector, "misplaced pass collected");
            return;
        }
        if (pendingOffside) {
            // Receiver was beyond the offside line and ahead of the ball
            // when the pass was played: offence on receipt, ball turned over.
            offsides++;
            countTurnover(receiver.team);
            pendingLineBreaking = false; pendingOffside = false;
            Agent collector = nearestTo(1 - receiver.team, ballX, ballY, false);
            gainPossession(collector, "offside on receipt");
            return;
        }
        passesCompleted++;
        if (receiver.team == 0) passesCompletedFor++; else passesCompletedAgainst++;
        ballOwner = ballReceiver;
        ballReceiver = -1;
        decisionCooldown = 2.6 - 1.2 * receiver.decisionTech;
        // Line-broken recorded on receipt: the pass actually arrived.
        if (pendingLineBreaking) {
            recordBreak("line-broken", receiver.team,
                    "Pass played at " + round2(pendingPassSecond)
                            + "s through the midfield line received by slot "
                            + (receiver.slot + 1) + " at " + round2(clock)
                            + "s, lane openness " + round2(pendingLaneOpenness)
                            + " (assumption-driven).",
                    "Screen the lane into the receiver, or step the midfield line up together; "
                            + "replay from the break second and try the covering midfielder goal-side.");
        }
        pendingLineBreaking = false; pendingOffside = false;
        // Poor touch: a pressing cue, and the ball squirts loose briefly.
        if (nextDouble() > receiver.touchTech + 0.18) {
            int defending = 1 - receiver.team;
            if (policies[defending].pressOnTrigger) firePressTrigger(defending, "poor touch");
            decisionCooldown += 1.2;
        }
    }

    private void gainPossession(Agent winner, String how) {
        int previousTeam = 1 - winner.team;
        ballInFlight = false;
        ballReceiver = -1;
        ballOwner = agents.indexOf(winner);
        ballX = winner.x; ballY = winner.y;
        decisionCooldown = 0.8;
        ballWonAt[winner.team] = clock;
        pressEngagedTeam = -1;
        // Counter-press window for the team that just lost it.
        if (policies[previousTeam].counterPressSeconds > 0) {
            counterPressTeam = previousTeam;
            counterPressUntil = clock + policies[previousTeam].counterPressSeconds;
        }
        // Rest-defence exposure: turnover with too few goal-side (actual
        // cover count, against the written minimum; no minimum, no break).
        Shape shape = shapeOf(previousTeam);
        if (policies[previousTeam].restDefenceMin > 0
                && shape.restDefenceCount < policies[previousTeam].restDefenceMin) {
            recordBreak("rest-defence-exposed", previousTeam,
                    "Turnover (" + how + ") with only " + shape.restDefenceCount
                            + " goal-side against a rest-defence minimum of "
                            + policies[previousTeam].restDefenceMin
                            + " (assumption-driven).",
                    "Hold the rest-defence minimum goal-side before committing support; "
                            + "replay from the break second with one more player behind the ball.");
        }
    }

    private void tryTackle(double dt) {
        Agent carrier = agents.get(ballOwner);
        Agent nearest = nearestOpponent(carrier);
        if (nearest == null) return;
        double d = Math.hypot(nearest.x - carrier.x, nearest.y - carrier.y);
        if (d > 2.0) return;
        boolean pressing = pressWindowActive(nearest.team);
        // Hazard rate per second, dt-scaled: finer ticks, same rate.
        double rate = (pressing ? 0.30 : 0.13)
                * (1.15 - carrier.touchTech)
                * (1.0 - 0.4 * nearest.fatigue / 100.0);
        double pWin = 1.0 - Math.exp(-rate * dt);
        if (nextDouble() < pWin) {
            tacklesWon++;
            countTurnover(carrier.team);
            gainPossession(nearest, "tackle");
        }
        // No random press-beaten roll: that break is observed escape only
        // (see observePressEscape).
    }

    /**
     * Press-beaten as an observed event: a presser engaged the carrier
     * inside a press window (within 2m), and the same carrier still has
     * the ball beyond 4.5m from that presser within 4s. Nothing is
     * recorded on a dice roll.
     */
    private void observePressEscape() {
        if (ballOwner < 0) { pressEngagedTeam = -1; return; }
        Agent carrier = agents.get(ballOwner);
        int defending = 1 - carrier.team;
        if (pressEngagedTeam == defending && pressEngagedCarrierSlot == carrier.slot) {
            Agent presser = agentBySlot(defending, pressEngagedPresserSlot);
            double d = Math.hypot(presser.x - carrier.x, presser.y - carrier.y);
            if (d > 4.5 && clock - pressEngagedAt <= 4.0) {
                recordBreak("press-beaten", carrier.team,
                        "Carrier slot " + (carrier.slot + 1) + " escaped presser slot "
                                + (presser.slot + 1) + ": engaged at " + round2(pressEngagedAt)
                                + "s within 2m, still in possession " + round2(d)
                                + "m clear at " + round2(clock) + "s (observed, assumption-driven).",
                        "Second defender covers the escape lane instead of both committing; "
                                + "replay from the break second with cover goal-side.");
                pressEngagedTeam = -1;
                return;
            }
            if (clock - pressEngagedAt > 4.0) pressEngagedTeam = -1;
            else return;
        } else if (pressEngagedTeam != -1) {
            pressEngagedTeam = -1; // carrier changed: engagement over
        }
        if (pressWindowActive(defending)) {
            Agent nearest = nearestOpponent(carrier);
            if (nearest != null
                    && Math.hypot(nearest.x - carrier.x, nearest.y - carrier.y) < 2.0) {
                pressEngagedTeam = defending;
                pressEngagedPresserSlot = nearest.slot;
                pressEngagedCarrierSlot = carrier.slot;
                pressEngagedAt = clock;
            }
        }
    }

    private void checkShotZone(Agent carrier) {
        double frameX = carrier.frameX();
        boolean central = Math.abs(carrier.y - PITCH_WIDTH / 2.0) < 14.0;
        if (frameX > 90.0 && central) {
            // Episode ends. No shot outcome is invented here: chances and
            // goals belong to the calibrated event layer.
            if (carrier.team == 0) shotZoneEntriesFor++; else shotZoneEntriesAgainst++;
            recordBreak("shot-zone-entry", carrier.team,
                    "Carrier reached the shot zone; outcome not modelled by the "
                            + "agent layer (calibrated event layer owns chances).",
                    "Delay the carrier outside the zone and protect the cutback lane; "
                            + "replay from the break second with the nearest defender goal-side.");
            resetDeepRestart(1 - carrier.team);
        }
    }

    // ------------------------------------------------------------------
    // Helpers.
    // ------------------------------------------------------------------

    private Agent agentBySlot(int team, int slot) {
        for (Agent a : agents) if (a.team == team && a.slot == slot) return a;
        throw new IllegalStateException("no agent team=" + team + " slot=" + slot);
    }

    private Agent nearestTo(int team, double x, double y, boolean outfieldOnly) {
        Agent best = null; double bestD = Double.MAX_VALUE;
        for (Agent a : agents) {
            if (a.team != team || !a.active) continue;
            if (outfieldOnly && a.line == 0) continue;
            double d = Math.hypot(a.x - x, a.y - y);
            if (d < bestD) { bestD = d; best = a; }
        }
        return best;
    }

    private Agent nearestOpponent(Agent a) {
        Agent best = null; double bestD = Double.MAX_VALUE;
        for (Agent o : agents) {
            if (o.team == a.team || !o.active || o.line == 0) continue;
            double d = Math.hypot(o.x - a.x, o.y - a.y);
            if (d < bestD) { bestD = d; best = o; }
        }
        return best;
    }

    private double nearestOpponentDistance(Agent a) {
        Agent n = nearestOpponent(a);
        return n == null ? 99.0 : Math.hypot(n.x - a.x, n.y - a.y);
    }

    private double meanFrameX(int team, int line) {
        double sum = 0; int n = 0;
        for (Agent a : agents) {
            if (a.team == team && a.active && a.line == line) { sum += a.frameX(); n++; }
        }
        return n == 0 ? 0.0 : sum / n;
    }

    static double pointSegmentDistance(double px, double py,
                                       double ax, double ay, double bx, double by) {
        double abx = bx - ax, aby = by - ay;
        double len2 = abx * abx + aby * aby;
        double t = len2 == 0 ? 0 : clamp(((px - ax) * abx + (py - ay) * aby) / len2, 0, 1);
        double cx = ax + t * abx, cy = ay + t * aby;
        return Math.hypot(px - cx, py - cy);
    }

    static double angleDiff(double a, double b) {
        double d = a - b;
        while (d > Math.PI) d -= 2 * Math.PI;
        while (d < -Math.PI) d += 2 * Math.PI;
        return d;
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    /** Projection parameter of P onto segment AB (unclamped: <0 behind A, >1 beyond B). */
    static double projectionT(double px, double py,
                              double ax, double ay, double bx, double by) {
        double abx = bx - ax, aby = by - ay;
        double len2 = abx * abx + aby * aby;
        return len2 == 0 ? 0 : ((px - ax) * abx + (py - ay) * aby) / len2;
    }

    // Package-private test hooks (not a UI API): place exact states so
    // checker cases are deterministic tests, not seed hunts.

    /** Give the ball to a slot, ready to decide immediately. */
    void debugPlaceBall(int team, int slot) {
        Agent a = agentBySlot(team, slot);
        ballOwner = agents.indexOf(a);
        ballInFlight = false; ballReceiver = -1;
        ballX = a.x; ballY = a.y;
        decisionCooldown = 0;
    }

    void debugSetCounterPressWindow(int team, double until) {
        counterPressTeam = team; counterPressUntil = until;
    }

    void debugSetPressWindow(int team, double until) {
        pressTeam = team; pressWindowUntil = until;
    }

    void debugSetBallWonAt(int team, double when) { ballWonAt[team] = when; }

    /** Force the carrier to pass to a team-mate slot now. */
    void debugPassTo(int receiverSlot) {
        Agent carrier = agents.get(ballOwner);
        for (Lane lane : perceiveLanes()) {
            if (lane.receiverSlot == receiverSlot) {
                startPass(carrier, agentBySlot(carrier.team, receiverSlot), lane);
                return;
            }
        }
        throw new IllegalArgumentException("no lane to slot " + receiverSlot);
    }

    boolean debugBallInFlight() { return ballInFlight; }

    void debugSetDecisionCooldown(double seconds) { decisionCooldown = seconds; }

    /** LCG with copyable state: snapshot/restore reproduces the future exactly. */
    private double nextDouble() {
        rngState = rngState * 6364136223846793005L + 1442695040888963407L;
        return ((rngState >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
    }
}
