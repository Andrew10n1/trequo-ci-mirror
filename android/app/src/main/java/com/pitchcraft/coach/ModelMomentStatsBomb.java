package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Finds the moments in a StatsBomb open-data match that match the triggers of a Game Model, and
 * reads what the chosen team did next. Pure Java.
 *
 * <p>Every rule is a stated reading of event data, not a measurement of intent. Coordinates are
 * StatsBomb's 120 x 80 grid, and each team's own events point towards the goal it attacks.
 * <ul>
 * <li>ballLoss: our Dispossessed, Miscontrol or incomplete Pass. Counter-press when we make at
 *     least {@link #COUNTERPRESS_MIN_PRESSURES} Pressure events or win the ball back within
 *     {@link #WINDOW_S} s, otherwise rest defence (we did not go for it).</li>
 * <li>ballWon: our Ball Recovery. Direct counter when our next pass or carry gains at least
 *     {@link #DIRECT_GAIN} units forward, or a shot follows within {@link #SHOT_WINDOW_S} s;
 *     otherwise keeping the ball.</li>
 * <li>goalKick: our goal-kick pass. Long ball from {@link #LONG_GOAL_KICK} units, otherwise play
 *     through.</li>
 * <li>backPass: an opponent pass that travels at least {@link #BACK_PASS_DROP} units backwards. Press
 *     when we put a Pressure event within {@link #PRESS_RADIUS} units of where it ended inside
 *     {@link #BACK_PASS_WINDOW_S} s, otherwise drop block.</li>
 * </ul>
 */
final class ModelMomentStatsBomb {
    private ModelMomentStatsBomb() {
    }

    static final int WINDOW_S = 6;
    static final int COUNTERPRESS_MIN_PRESSURES = 2;
    static final double DIRECT_GAIN = 15.0;
    static final int SHOT_WINDOW_S = 10;
    static final double LONG_GOAL_KICK = 35.0;
    static final double BACK_PASS_DROP = 5.0;
    static final int BACK_PASS_WINDOW_S = 4;
    static final double PRESS_RADIUS = 20.0;
    /** Same-trigger moments closer than this are one moment. */
    static final int MERGE_S = 6;

    static List<ModelMomentCheck.Moment> moments(List<StatsBombStore.Event> events, String team) {
        return momentsFor(events, team, AnalysisConfidence.german());
    }

    static List<ModelMomentCheck.Moment> momentsFor(List<StatsBombStore.Event> events, String team,
                                                    boolean german) {
        List<ModelMomentCheck.Moment> out = new ArrayList<>();
        if (team == null || team.isEmpty()) return out;
        List<StatsBombStore.Event> ev = StatsBombAnalysis.ordered(events);
        long lastLoss = Long.MIN_VALUE / 2, lastWon = Long.MIN_VALUE / 2;
        for (int i = 0; i < ev.size(); i++) {
            StatsBombStore.Event e = ev.get(i);
            int t = StatsBombAnalysis.timeSeconds(e);
            boolean ours = team.equals(e.team);
            if (ours && isLoss(e)) {
                if (t - lastLoss >= MERGE_S) {
                    out.add(ballLoss(ev, i, team, t, german));
                    lastLoss = t;
                }
            } else if (ours && "Ball Recovery".equals(e.type)) {
                if (t - lastWon >= MERGE_S) {
                    out.add(ballWon(ev, i, team, t, german));
                    lastWon = t;
                }
            } else if (ours && "Pass".equals(e.type) && "Goal Kick".equals(e.passType) && e.hasLocation()
                    && e.endX != null && e.endY != null) {
                out.add(goalKick(e, t, german));
            } else if (!ours && "Pass".equals(e.type) && e.hasLocation() && e.endX != null && e.endY != null
                    && e.x - e.endX >= BACK_PASS_DROP) {
                out.add(backPass(ev, i, team, e, t, german));
            }
        }
        return out;
    }

    private static boolean isLoss(StatsBombStore.Event e) {
        return "Dispossessed".equals(e.type) || "Miscontrol".equals(e.type)
                || ("Pass".equals(e.type) && !StatsBombStore.isCompletePass(e));
    }

    private static ModelMomentCheck.Moment ballLoss(List<StatsBombStore.Event> ev, int i, String team,
                                                    int t, boolean german) {
        int pressures = 0;
        boolean regained = false;
        for (int j = i + 1; j < ev.size(); j++) {
            StatsBombStore.Event n = ev.get(j);
            if (n.period != ev.get(i).period) break;
            if (StatsBombAnalysis.timeSeconds(n) - t > WINDOW_S) break;
            if (!team.equals(n.team)) continue;
            if ("Pressure".equals(n.type)) pressures++;
            else if ("Ball Recovery".equals(n.type) || "Interception".equals(n.type)) regained = true;
        }
        boolean press = pressures >= COUNTERPRESS_MIN_PRESSURES || regained;
        List<String[]> facts = new ArrayList<>();
        facts.add(new String[]{ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_PRESSURES_IN, WINDOW_S),
                String.valueOf(pressures)});
        facts.add(new String[]{ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_BALL_WON_BACK_IN, WINDOW_S),
                ModelMomentCopy.momentCopy(german, regained ? ModelMomentCopy.C_YES : ModelMomentCopy.C_NO)});
        return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_STATSBOMB), "ballLoss",
                clock(ev.get(i)), t,
                press ? "counterPress" : "restDefence",
                press ? ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_PRESSURES_OBSERVED, pressures,
                                ModelMomentCopy.momentCopy(german, regained ? ModelMomentCopy.C_YES : ModelMomentCopy.C_NO))
                        : ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_NO_COUNTERPRESS, WINDOW_S), facts);
    }

    private static ModelMomentCheck.Moment ballWon(List<StatsBombStore.Event> ev, int i, String team,
                                                   int t, boolean german) {
        StatsBombStore.Event first = null;
        boolean shot = false;
        for (int j = i + 1; j < ev.size(); j++) {
            StatsBombStore.Event n = ev.get(j);
            if (n.period != ev.get(i).period) break;
            int dt = StatsBombAnalysis.timeSeconds(n) - t;
            if (dt > SHOT_WINDOW_S) break;
            if (!team.equals(n.team)) {
                if ("Pass".equals(n.type) || "Shot".equals(n.type)) break; // they have it again
                continue;
            }
            if ("Shot".equals(n.type)) { shot = true; break; }
            if (first == null && ("Pass".equals(n.type) || "Carry".equals(n.type))
                    && n.x != null && n.endX != null && dt <= WINDOW_S) first = n;
        }
        String clock = clock(ev.get(i));
        List<String[]> facts = new ArrayList<>();
        if (shot) {
            facts.add(new String[]{ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_SHOT_WITHIN_LABEL, SHOT_WINDOW_S),
                    ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_YES)});
            return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_STATSBOMB), "ballWon", clock, t,
                    "directCounter", ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_SHOT_WITHIN, SHOT_WINDOW_S), facts);
        }
        if (first == null) {
            return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_STATSBOMB), "ballWon", clock, t, null,
                    ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_NO_PASS_CARRY, WINDOW_S), facts);
        }
        double gain = first.endX - first.x;
        facts.add(new String[]{ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_FIRST_GAIN_LABEL,
                        ModelMomentCopy.momentSbTypeText(first.type, german)),
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_UNITS, gain)});
        boolean direct = gain >= DIRECT_GAIN;
        return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_STATSBOMB), "ballWon", clock, t,
                direct ? "directCounter" : "holdPossession",
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_FIRST_GAINED,
                        ModelMomentCopy.momentSbTypeText(first.type, german), gain),
                facts);
    }

    private static ModelMomentCheck.Moment goalKick(StatsBombStore.Event e, int t, boolean german) {
        double len = Math.hypot(e.endX - e.x, e.endY - e.y);
        boolean longKick = len >= LONG_GOAL_KICK;
        List<String[]> facts = new ArrayList<>();
        facts.add(new String[]{ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SB_GOAL_KICK_LENGTH), ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_UNITS, len)});
        return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_STATSBOMB), "goalKick", clock(e), t,
                longKick ? "longBall" : "playThrough",
                ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_GOAL_KICK_OF, len), facts);
    }

    private static ModelMomentCheck.Moment backPass(List<StatsBombStore.Event> ev, int i, String team,
                                                    StatsBombStore.Event pass, int t, boolean german) {
        double bx = StatsBombStore.PITCH_LENGTH - pass.endX;
        double by = StatsBombStore.PITCH_WIDTH - pass.endY;
        boolean pressed = false;
        for (int j = i + 1; j < ev.size(); j++) {
            StatsBombStore.Event n = ev.get(j);
            if (n.period != pass.period) break;
            if (StatsBombAnalysis.timeSeconds(n) - t > BACK_PASS_WINDOW_S) break;
            if (team.equals(n.team) && "Pressure".equals(n.type) && n.hasLocation()
                    && Math.hypot(n.x - bx, n.y - by) <= PRESS_RADIUS) {
                pressed = true;
                break;
            }
        }
        List<String[]> facts = new ArrayList<>();
        facts.add(new String[]{ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_PRESSURE_NEAR_LABEL, BACK_PASS_WINDOW_S),
                ModelMomentCopy.momentCopy(german, pressed ? ModelMomentCopy.C_YES : ModelMomentCopy.C_NO)});
        return new ModelMomentCheck.Moment(ModelMomentCopy.momentCopy(german, ModelMomentCopy.C_SOURCE_STATSBOMB), "backPass", clock(pass), t,
                pressed ? "press" : "dropBlock",
                pressed ? ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_PRESSURE_WITHIN, (int) PRESS_RADIUS)
                        : ModelMomentCopy.momentFmt(german, ModelMomentCopy.C_SB_NO_PRESSURE_NEAR, BACK_PASS_WINDOW_S), facts);
    }

    private static String clock(StatsBombStore.Event e) {
        return String.format(Locale.ROOT, "%d:%02d", e.minute, e.second);
    }
}
