package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Week-to-week squad state primitives (Lane S2, 12 Dec 2026): form, fatigue, injuries
 * and youth development across weeks. Pure Java; deterministic given the caller's seed.
 *
 * <p>Honest modelling: load, injury risk and growth are teaching simplifications with
 * hand-set constants, labelled as such in-product. They exist so choices have visible
 * consequences over weeks — rotate or burn out, play the youth or block the pathway —
 * not to predict real bodies. No medical claims are made.
 *
 * <p>Boundary: S5 (season/campaign) owns the calendar and calls {@link #advanceWeek}
 * per player per week with minutes played; this class owns what a week does to a player.
 */
final class SquadWeek {
    private SquadWeek() {}

    static final String MODEL_NOTE = "Modelled simplification: fatigue, injury risk and youth growth "
            + "are teaching weights, not medical or scouting predictions.";

    /** Mutable per-player state across weeks. Serialised one line per player for S5. */
    static final class PlayerState {
        final String playerId;
        double form;          // -2..+2, recent performance trend in the model
        int fatigue;          // 0 fresh .. 100 spent
        int injuredWeeks;     // weeks still unavailable; 0 = available
        int minutesSeason;
        int growthPoints;     // youth development accumulator
        int blockedWeeks;     // consecutive weeks a youth player got no minutes
        int attributeBonus;   // overall points gained from development in this model

        PlayerState(String playerId) { this.playerId = playerId; }

        boolean available() { return injuredWeeks <= 0; }

        /** Readiness 0..100 the coach sees before picking: form lifts, fatigue drags. */
        int readiness() {
            if (!available()) return 0;
            int r = 78 + (int) Math.round(form * 6) - fatigue / 2;
            return Math.max(0, Math.min(100, r));
        }

        String serialize() {
            return playerId + "," + Math.round(form * 100) + "," + fatigue + "," + injuredWeeks
                    + "," + minutesSeason + "," + growthPoints + "," + blockedWeeks + "," + attributeBonus;
        }

        static PlayerState parse(String line) {
            if (line == null) return null;
            String[] f = line.split(",", -1);
            if (f.length != 8 || SquadBuilder.byId(f[0]) == null) return null;
            try {
                PlayerState s = new PlayerState(f[0]);
                s.form = clampForm(Integer.parseInt(f[1]) / 100.0);
                s.fatigue = clamp(Integer.parseInt(f[2]), 0, 100);
                s.injuredWeeks = Math.max(0, Integer.parseInt(f[3]));
                s.minutesSeason = Math.max(0, Integer.parseInt(f[4]));
                s.growthPoints = Math.max(0, Integer.parseInt(f[5]));
                s.blockedWeeks = Math.max(0, Integer.parseInt(f[6]));
                s.attributeBonus = Math.max(0, Integer.parseInt(f[7]));
                return s;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    /**
     * Advance one player one week.
     *
     * @param minutes      minutes played this week (0 if rested/unavailable)
     * @param intensity    0..1 match/training intensity in the model
     * @param performance  -1..+1 how he played (caller/S5 supplies; 0 if he did not play)
     * @param rng          seeded by caller so a season replays identically
     * @return plain-language events worth showing the coach (injury, growth, pathway)
     */
    static List<String> advanceWeek(PlayerState s, int minutes, double intensity,
                                    double performance, Random rng) {
        List<String> events = new ArrayList<>();
        SquadBuilder.Player pl = SquadBuilder.byId(s.playerId);
        if (pl == null) return events;
        minutes = clamp(minutes, 0, 120);
        intensity = Math.max(0, Math.min(1, intensity));

        if (!s.available()) {
            s.injuredWeeks--;
            s.fatigue = Math.max(0, s.fatigue - 25);
            s.form = clampForm(s.form * 0.8); // sharpness fades while out
            if (s.injuredWeeks == 0)
                events.add(pl.name + " is available again — ease him back; readiness is modelled, not medical clearance.");
            return events;
        }

        // Fatigue: load in, recovery out. A full high-intensity match costs ~38;
        // a rested week recovers ~30. Back-to-back full matches therefore accumulate.
        int load = (int) Math.round(minutes / 90.0 * 38 * (0.6 + 0.4 * intensity));
        int recovery = minutes == 0 ? 30 : 14;
        s.fatigue = clamp(s.fatigue + load - recovery, 0, 100);
        s.minutesSeason += minutes;

        // Form follows performance, damped so one match never rewrites a player.
        if (minutes > 0) s.form = clampForm(s.form * 0.65 + clampPerf(performance) * 1.4);
        else s.form = clampForm(s.form * 0.9);

        // Injury risk in the model rises steeply past fatigue 75. Deterministic via rng.
        if (minutes > 0 && s.fatigue > 75) {
            double risk = (s.fatigue - 75) / 25.0 * 0.35; // up to 35% at fatigue 100
            if (rng != null && rng.nextDouble() < risk) {
                s.injuredWeeks = 1 + (rng.nextInt(4)); // 1..4 weeks
                events.add(pl.name + " picked up an injury in the model after weeks of high load — "
                        + s.injuredWeeks + " week(s) out. Rotation was the cheaper option.");
                return events;
            }
        }
        if (s.fatigue >= 85)
            events.add(pl.name + " is running on empty (fatigue " + s.fatigue
                    + " in the model). Another full match risks injury and dulls his pressing.");

        // Youth development: minutes grow, blocked pathways stagnate.
        if (pl.isYouth()) {
            if (minutes >= 60) {
                s.blockedWeeks = 0;
                s.growthPoints += minutes >= 90 ? 2 : 1;
                if (s.growthPoints >= 4 && pl.overall() + s.attributeBonus < pl.potential) {
                    s.growthPoints -= 4;
                    s.attributeBonus++;
                    events.add(pl.name + " is developing: regular minutes moved him toward his modelled "
                            + "potential (" + (pl.overall() + s.attributeBonus) + "/" + pl.potential + ").");
                }
            } else if (minutes == 0) {
                s.blockedWeeks++;
                if (s.blockedWeeks == 3)
                    events.add(pl.name + "'s pathway is blocked: three weeks without minutes. "
                            + "In this model he stagnates — play him, loan the idea, or accept the cost.");
                if (s.blockedWeeks > 3) s.form = clampForm(s.form - 0.2);
            } else {
                s.blockedWeeks = 0; // cameo minutes at least keep the pathway alive
            }
        }
        return events;
    }

    /** Squad-level warnings for the coach before picking next week's XI. */
    static List<String> squadWarnings(List<PlayerState> states) {
        List<String> out = new ArrayList<>();
        int unavailable = 0, spent = 0;
        for (PlayerState s : states) {
            SquadBuilder.Player pl = SquadBuilder.byId(s.playerId);
            if (pl == null) continue;
            if (!s.available()) unavailable++;
            else if (s.fatigue >= 85) spent++;
            if (pl.isYouth() && s.blockedWeeks >= 3)
                out.add(pl.name + ": youth pathway blocked " + s.blockedWeeks + " weeks.");
        }
        if (unavailable >= 3)
            out.add(unavailable + " unavailable — an injury crisis. Guided help returns for crisis decisions.");
        if (spent >= 3)
            out.add(spent + " starters are spent in the model. Rotation is a decision, not a surrender.");
        return out;
    }

    static boolean injuryCrisis(List<PlayerState> states) {
        int n = 0;
        for (PlayerState s : states) if (!s.available()) n++;
        return n >= 3;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static double clampForm(double v) { return Math.max(-2, Math.min(2, v)); }
    private static double clampPerf(double v) { return Math.max(-1, Math.min(1, v)); }
}
