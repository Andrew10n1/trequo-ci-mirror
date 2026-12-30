package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Event-data board model (R14, R18): a StatsBomb match turned into ordered steps the Analyse board can play on the
 * pitch. Pure logic, no Android classes. Every step is on one fixed pitch in metres (home attacks right), so the
 * view draws both teams the same way. Honesty: these are logged events, not tracking. Positions come from the
 * provider's event log, and a player dot appears only where the provider recorded a freeze frame.
 */
final class EventBoardModel {

    /** A player the provider located at the moment of a shot. */
    static final class Dot {
        final double x;
        final double y;
        final boolean actorTeam;
        final boolean keeper;

        Dot(double x, double y, boolean actorTeam, boolean keeper) {
            this.x = x;
            this.y = y;
            this.actorTeam = actorTeam;
            this.keeper = keeper;
        }
    }

    /** One logged event on the fixed pitch. Coordinates are metres; end values are NaN when the event has none. */
    static final class Step {
        final int index;
        final int seconds;
        final String type;
        final String player;
        final String recipient;
        final String outcome;
        final boolean home;
        final double x;
        final double y;
        final double endX;
        final double endY;
        final Double xg;
        final Boolean underPressure;
        final List<Dot> freeze;

        Step(int index, int seconds, String type, String player, String recipient, String outcome, boolean home,
             double x, double y, double endX, double endY, Double xg, Boolean underPressure, List<Dot> freeze) {
            this.index = index;
            this.seconds = seconds;
            this.type = type;
            this.player = player;
            this.recipient = recipient;
            this.outcome = outcome;
            this.home = home;
            this.x = x;
            this.y = y;
            this.endX = endX;
            this.endY = endY;
            this.xg = xg;
            this.underPressure = underPressure;
            this.freeze = freeze;
        }

        boolean hasEnd() {
            return !Double.isNaN(endX) && !Double.isNaN(endY);
        }

        /** Length of the action in metres, or -1 when it has no end point. */
        double lengthM() {
            return hasEnd() ? Math.hypot(endX - x, endY - y) : -1;
        }

        String clock() {
            return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
        }

        /** One plain line: who did what. */
        String headline() {
            StringBuilder sb = new StringBuilder(type);
            if (!player.isEmpty()) sb.append(" · ").append(player);
            if (!recipient.isEmpty()) sb.append(" to ").append(recipient);
            if (!outcome.isEmpty()) sb.append(" (").append(outcome).append(")");
            return sb.toString();
        }
    }

    /** Event types that count as moments to step to: chances and turnovers. */
    static final Set<String> MOMENT_TYPES = new HashSet<>(java.util.Arrays.asList("Shot", "Dispossessed", "Interception"));

    private static final double TO_M_X = TacticalPitch.LENGTH_M / StatsBombStore.PITCH_LENGTH;
    private static final double TO_M_Y = TacticalPitch.WIDTH_M / StatsBombStore.PITCH_WIDTH;

    final String home;
    final String away;
    final List<Step> steps;

    private EventBoardModel(String home, String away, List<Step> steps) {
        this.home = home;
        this.away = away;
        this.steps = Collections.unmodifiableList(steps);
    }

    /** Steps for a stored match: events with a location, in event order. Never null. */
    static EventBoardModel of(StatsBombStore.Match match) {
        List<Step> out = new ArrayList<>();
        if (match == null) return new EventBoardModel("", "", out);
        List<StatsBombStore.Event> events = new ArrayList<>(match.events);
        Collections.sort(events, (a, b) -> Integer.compare(a.index, b.index));
        for (StatsBombStore.Event e : events) {
            if (e == null || !e.hasLocation() || StatsBombStore.META_TYPES.contains(e.type)) continue;
            boolean isHome = match.homeTeam.isEmpty() || match.homeTeam.equals(e.team);
            double[] s = StatsBombStore.fixedPoint(e.x, e.y, !isHome);
            double[] t = StatsBombStore.fixedPoint(e.endX, e.endY, !isHome);
            List<Dot> dots = new ArrayList<>();
            for (StatsBombStore.FreezePlayer p : e.freezeFrame) {
                double[] f = StatsBombStore.fixedPoint(p.x, p.y, !isHome);
                dots.add(new Dot(f[0] * TO_M_X, f[1] * TO_M_Y, p.teammate, p.isGoalkeeper()));
            }
            out.add(new Step(out.size(), e.minute * 60 + e.second, e.type, e.player, e.recipient, e.outcome, isHome,
                    s[0] * TO_M_X, s[1] * TO_M_Y,
                    Double.isNaN(t[0]) ? Double.NaN : t[0] * TO_M_X, Double.isNaN(t[1]) ? Double.NaN : t[1] * TO_M_Y,
                    e.xg, e.underPressure, dots));
        }
        return new EventBoardModel(match.homeTeam, match.awayTeam, out);
    }

    /** Indexes of the chances and turnovers, in order. */
    List<Integer> moments() {
        List<Integer> out = new ArrayList<>();
        for (Step s : steps) if (MOMENT_TYPES.contains(s.type)) out.add(s.index);
        return out;
    }

    /**
     * Evidence rows for a step. Event data is logged by the provider, so each row is labelled Detected, with the
     * note "event data". Rows say plainly when the provider did not record the input.
     */
    static List<AnalyseEvidence.Row> rowsFor(Step s) {
        List<AnalyseEvidence.Row> rows = new ArrayList<>();
        if (s == null) return rows;
        double len = s.lengthM();
        rows.add(new AnalyseEvidence.Row("Length of the action",
                len < 0 ? "No end point" : String.format(Locale.ROOT, "%.0f m", len),
                AnalyseEvidence.Label.DETECTED, "event data"));
        // The board draws the away side mirrored, so forward for the away team is toward x = 0.
        double gain = s.hasEnd() ? (s.home ? s.endX - s.x : s.x - s.endX) : Double.NaN;
        rows.add(new AnalyseEvidence.Row("Ground gained toward goal",
                s.hasEnd() ? String.format(Locale.ROOT, "%+.0f m", gain) : "No end point",
                AnalyseEvidence.Label.DETECTED, "event data"));
        if ("Shot".equals(s.type)) {
            rows.add(new AnalyseEvidence.Row("Chance quality (xG)",
                    s.xg == null ? "Not recorded" : String.format(Locale.ROOT, "%.2f", s.xg),
                    AnalyseEvidence.Label.DETECTED, "provider model"));
            int between = defendersBetween(s);
            rows.add(new AnalyseEvidence.Row("Defenders between ball and goal",
                    between < 0 ? "No freeze frame" : String.valueOf(between),
                    AnalyseEvidence.Label.DETECTED, "event data, freeze frame"));
        } else {
            String pressure = s.underPressure == null ? "Not recorded" : s.underPressure ? "Yes" : "No";
            rows.add(new AnalyseEvidence.Row("Under pressure", pressure, AnalyseEvidence.Label.DETECTED, "event data"));
            rows.add(new AnalyseEvidence.Row("Clock", s.clock(), AnalyseEvidence.Label.DETECTED, "event data"));
        }
        return rows;
    }

    /** Opponents (keeper included) located between the shooter and the goal line they attack; -1 without a freeze frame. */
    static int defendersBetween(Step s) {
        if (s.freeze.isEmpty()) return -1;
        int n = 0;
        for (Dot d : s.freeze) {
            if (d.actorTeam) continue;
            boolean ahead = s.home ? d.x > s.x : d.x < s.x;
            if (ahead) n++;
        }
        return n;
    }
}
