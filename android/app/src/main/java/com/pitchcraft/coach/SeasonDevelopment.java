package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lane S5 — player development over a season, and the state that carries
 * across weeks: injuries, morale, form.
 *
 * Boundary: squad construction and week-to-week squad-state primitives belong
 * to Lane S2. S2 had not landed when this lane was written, so this file
 * defines the MINIMAL state surface the season arc needs (age, rating,
 * potential, morale, form, fitness/injury, minutes, role fit). On merge, if
 * S2 provides equivalents, this surface is adopted onto S2's primitives and
 * the duplicate fields are deleted — the development RULES below stay.
 *
 * Honest modelling: growth/decline curves are labelled simplifications.
 * Real development is not a formula; the teaching point is the direction of
 * the levers a coach actually controls — minutes, role fit, load, and trust —
 * and that consequences persist from week to week.
 */
final class SeasonDevelopment {
    private SeasonDevelopment() {}

    static final class PlayerState {
        final String id;
        final String name;          // fictional
        final int age;
        final String positionGroup; // GK / DEF / MID / FWD
        double rating;              // modelled 40..95
        final double potential;     // modelled ceiling, >= rating at creation
        double morale = 60;         // 0..100
        double form = 0;            // -5..+5, recent performance trend
        int injuryWeeksLeft = 0;
        int minutesThisSeason = 0;
        int minutesLastWeek = 0;
        double roleFit = 0.8;       // 0..1, how well the role suits the player
        final List<Double> ratingHistory = new ArrayList<>(); // per-week, for curves
        PlayerState(String id, String name, int age, String positionGroup,
                    double rating, double potential) {
            this.id = id; this.name = name; this.age = age;
            this.positionGroup = positionGroup;
            this.rating = rating; this.potential = Math.max(potential, rating);
            this.ratingHistory.add(rating);
        }
        boolean available() { return injuryWeeksLeft <= 0; }
        boolean isYouth() { return age <= 21; }
    }

    static final class WeekEvent {
        final String playerId;
        final String kind; // breakthrough / decline / injury / return / morale
        final String text;
        WeekEvent(String playerId, String kind, String text) {
            this.playerId = playerId; this.kind = kind; this.text = text;
        }
    }

    /**
     * One week of development for the whole squad. Deterministic given the
     * seed so a season can be replayed and reviewed. Inputs are the levers:
     * minutes played (set on each player before calling), role fit, and the
     * team result (morale). Returns learner-facing events.
     */
    static List<WeekEvent> advanceWeek(List<PlayerState> squad, int teamGoalsFor,
                                       int teamGoalsAgainst, long seed) {
        List<WeekEvent> events = new ArrayList<>();
        java.util.Random rng = new java.util.Random(seed);
        for (PlayerState p : squad) {
            // --- Injury / return: consequences persist across weeks.
            if (p.injuryWeeksLeft > 0) {
                p.injuryWeeksLeft--;
                p.minutesLastWeek = 0;
                p.morale = clamp(p.morale - 2, 0, 100);
                if (p.injuryWeeksLeft == 0) {
                    events.add(new WeekEvent(p.id, "return",
                            p.name + " is back in full training after injury. "
                                    + "Minutes should be rebuilt, not rushed."));
                    p.morale = clamp(p.morale + 6, 0, 100);
                }
                p.ratingHistory.add(p.rating);
                continue;
            }

            // --- Growth: minutes × role fit, scaled by age curve + headroom.
            double minutesFactor = Math.min(1.0, p.minutesLastWeek / 90.0);
            double ageFactor = p.age <= 21 ? 1.0
                    : p.age <= 24 ? 0.7
                    : p.age <= 27 ? 0.35
                    : p.age <= 30 ? 0.1
                    : 0.0;
            double headroom = Math.max(0, p.potential - p.rating);
            double growth = 0.14 * minutesFactor * p.roleFit * ageFactor
                    * Math.min(1.0, headroom / 8.0);
            // Training-only growth is small but real: no minutes ≠ no development,
            // it is just slower — an honest simplification, stated in the UI.
            if (p.minutesLastWeek == 0 && p.age <= 21) growth += 0.015;

            // --- Decline: age and lost sharpness. Modelled, labelled.
            double decline = 0;
            if (p.age >= 31) decline = 0.03 + (p.age - 31) * 0.012;
            if (p.age >= 29 && p.minutesLastWeek == 0) decline += 0.01;

            double before = p.rating;
            p.rating = clamp(p.rating + growth - decline, 40, 95);
            p.minutesThisSeason += p.minutesLastWeek;

            // Breakthrough: a young player crossing a whole rating band quickly.
            if (p.age <= 23 && Math.floor(p.rating) > Math.floor(before) && growth > 0.08) {
                events.add(new WeekEvent(p.id, "breakthrough",
                        String.format(Locale.US,
                                "%s (age %d) is breaking through: rating %.1f and rising. "
                                        + "Minutes in a fitting role are doing this — protect both.",
                                p.name, p.age, p.rating)));
                p.morale = clamp(p.morale + 8, 0, 100);
            }
            if (decline > 0.05 && Math.floor(p.rating) < Math.floor(before)) {
                events.add(new WeekEvent(p.id, "decline",
                        String.format(Locale.US,
                                "%s (age %d) is declining (rating %.1f). Experience still has "
                                        + "value — role and minutes are now management decisions.",
                                p.name, p.age, p.rating)));
            }

            // --- Form: drifts toward recent performance, decays to neutral.
            double resultSignal = teamGoalsFor > teamGoalsAgainst ? 0.6
                    : teamGoalsFor < teamGoalsAgainst ? -0.6 : 0.0;
            if (p.minutesLastWeek >= 30) {
                p.form = clamp(p.form * 0.7 + resultSignal + (rng.nextDouble() - 0.5) * 0.4, -5, 5);
            } else {
                p.form = clamp(p.form * 0.85, -5, 5);
            }

            // --- Morale: result, minutes vs expectation, role fit.
            double moraleDelta = resultSignal * 4;
            if (p.minutesLastWeek >= 60) moraleDelta += 2;
            else if (p.minutesLastWeek == 0 && p.rating >= 68) moraleDelta -= 3; // senior benched
            else if (p.minutesLastWeek == 0) moraleDelta -= 0.5;
            if (p.roleFit < 0.5 && p.minutesLastWeek > 0) moraleDelta -= 2; // square peg
            p.morale = clamp(p.morale + moraleDelta, 0, 100);
            if (p.morale < 30) {
                events.add(new WeekEvent(p.id, "morale",
                        p.name + "'s morale is low (" + Math.round(p.morale) + "/100). "
                                + "A conversation, a clearer role, or minutes — pick one and log why."));
            }

            // --- Injury risk: load-driven, modelled. Heavy minutes + low
            // sharpness raise risk; this is a simplification, not medicine.
            double load = p.minutesLastWeek / 90.0;
            double injuryChance = 0.012 + Math.max(0, load - 0.85) * 0.05
                    + (p.age >= 32 ? 0.01 : 0);
            if (p.minutesLastWeek > 0 && rng.nextDouble() < injuryChance) {
                p.injuryWeeksLeft = 1 + rng.nextInt(5); // 1..5 weeks
                events.add(new WeekEvent(p.id, "injury",
                        p.name + " is injured and out for about " + p.injuryWeeksLeft
                                + " week(s) (modelled). Squad depth is now a selection problem."));
                p.morale = clamp(p.morale - 6, 0, 100);
            }

            p.ratingHistory.add(p.rating);
        }
        return events;
    }

    /** Share of season minutes given to U21 players (board youth indicator). */
    static double youthMinutesShare(List<PlayerState> squad) {
        long youth = 0, total = 0;
        for (PlayerState p : squad) {
            total += p.minutesThisSeason;
            if (p.isYouth()) youth += p.minutesThisSeason;
        }
        return total == 0 ? -1 : (double) youth / total;
    }

    /** Effective strength for selection hints: rating bent by form/morale/fitness. */
    static double effectiveRating(PlayerState p) {
        if (!p.available()) return 0;
        double moraleBend = (p.morale - 60) * 0.03;   // -1.8 .. +1.2
        return p.rating + p.form * 0.35 + moraleBend;
    }

    /**
     * Fictional default squad (18 players) for a mid-table club: a spine of
     * seniors, a youth cohort worth developing, one ageing star whose decline
     * must be managed. All names invented.
     */
    static List<PlayerState> defaultSquad() {
        List<PlayerState> squad = new ArrayList<>();
        Object[][] rows = {
            {"gk1", "Tomas Lindqvist", 29, "GK", 72.0, 74.0},
            {"gk2", "Emre Kaya", 20, "GK", 61.0, 76.0},
            {"d1", "Marco Bianchi", 31, "DEF", 74.0, 74.0},
            {"d2", "Jonas Weber", 26, "DEF", 71.0, 75.0},
            {"d3", "Luka Horvat", 24, "DEF", 69.0, 76.0},
            {"d4", "Felix Adeyemi", 21, "DEF", 65.0, 80.0},
            {"d5", "Ruben Costa", 28, "DEF", 70.0, 72.0},
            {"d6", "Nils Bergström", 19, "DEF", 60.0, 78.0},
            {"m1", "Andrés Vidal", 32, "MID", 76.0, 76.0},
            {"m2", "Kofi Mensah", 25, "MID", 72.0, 78.0},
            {"m3", "Piotr Nowak", 27, "MID", 70.0, 73.0},
            {"m4", "Yusuf Demir", 20, "MID", 64.0, 82.0},
            {"m5", "Hugo Laurent", 23, "MID", 68.0, 77.0},
            {"m6", "Sander Vos", 30, "MID", 69.0, 70.0},
            {"f1", "Diego Ferreira", 28, "FWD", 75.0, 77.0},
            {"f2", "Ivan Petrov", 22, "FWD", 67.0, 81.0},
            {"f3", "Callum Reid", 26, "FWD", 69.0, 74.0},
            {"f4", "Milan Jurić", 18, "FWD", 59.0, 84.0},
        };
        for (Object[] r : rows) {
            squad.add(new PlayerState((String) r[0], (String) r[1], (Integer) r[2],
                    (String) r[3], (Double) r[4], (Double) r[5]));
        }
        return squad;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
