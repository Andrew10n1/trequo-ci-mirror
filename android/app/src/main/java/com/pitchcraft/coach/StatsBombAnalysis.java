package com.pitchcraft.coach;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
/**
 * Deeper StatsBomb analysis (Lane 6 deepening, 2026-12-03).
 *
 * <p>Lane 1 shipped the visual aggregates — pass map, shot map, heat zones — as point
 * lists on the pitch. This class answers the questions a coach asks of those points:
 * who progresses the ball, who carries it, where the press bites, how the passing
 * network is wired, and what each shot was actually worth. Every method takes the
 * stored {@link StatsBombStore.Event} list and returns plain data plus one plain-language
 * reading — never a table, never a score, never a claim the events do not support.
 *
 * <p>Two honest limits, stated here so callers do not over-read the results:
 * <ul>
 *   <li>Pressing is derived, not recorded. The stored files carry no
 *       {@code under_pressure} flag (neither parser nor tools/statsbomb-import.js keeps
 *       one), so a pass is "under pressure" only by the derived rule in
 *       {@link #pressingTriggers}: a {@code Pressure} event by the pressing team, then an
 *       opponent pass, carry or receipt within 3 seconds and 10 yards of it. A trigger is
 *       a press that met the ball, not a press that worked — the outcome says what
 *       happened next.</li>
 *   <li>A pass network receiver is read off the next event. StatsBomb passes name no
 *       receiver in the stored file, so an edge counts only when the next event in match
 *       order is a {@code Ball Receipt} by the same team; a completed pass with no
 *       receipt after it draws no edge. Edge counts are therefore a lower bound on the
 *       real network, and the reading says so.</li>
 * </ul>
 *
 * <p>Deepening 2 (2026-12-03) adds direction/lanes, defensive line height, tempo by
 * 15-minute block and set-piece grouping, plus {@link StatsBombScenarios} for decision
 * training. Honest limits for the new methods:
 * <ul>
 *   <li>A defensive line height is read off the team's own defensive actions in the
 *       attacking-right frame (each event is flipped so its team attacks toward x = 120,
 *       so x measures distance from that team's own goal). Fewer than 5 defensive
 *       actions is too few to read a line.</li>
 *   <li>Set-piece groups read play_pattern only. A trimmed sample keeps only some
 *       events, so a group count is the sample's, never the match total.</li>
 *   <li>Scenarios never use the event before or after a moment: a trimmed sample drops
 *       most events, so adjacency in the file is not adjacency in the match.</li>
 * </ul>
 *
 * <p>Coordinates are StatsBomb's 120 x 80 space throughout; the pitch view maps them
 * onto its 100 x 60 canvas. Pure Java, no Android classes. Implemented, not compiled
 * or run.
 */
final class StatsBombAnalysis {
    /** A player and a count (progressive passes, carries, pressures). */
    static final class PlayerCount {
        final String player;
        final int count;
        PlayerCount(String player, int count) {
            this.player = player == null ? "" : player;
            this.count = count;
        }
    }
    /** One carry: where it started, where it ended, how far, whether it progressed. */
    static final class CarryStat {
        final String player;
        final int minute;
        final int second;
        final double x;
        final double y;
        final double endX;
        final double endY;
        final double distance;
        final boolean progressive;
        CarryStat(String player, int minute, int second, double x, double y,
                  double endX, double endY, double distance, boolean progressive) {
            this.player = player == null ? "" : player;
            this.minute = minute;
            this.second = second;
            this.x = x;
            this.y = y;
            this.endX = endX;
            this.endY = endY;
            this.distance = distance;
            this.progressive = progressive;
        }
    }
    /** One passing-network node: a player's average pass origin and how often they passed. */
    static final class NetworkNode {
        final String player;
        final double x;
        final double y;
        final int passes;
        NetworkNode(String player, double x, double y, int passes) {
            this.player = player == null ? "" : player;
            this.x = x;
            this.y = y;
            this.passes = passes;
        }
    }
    /** One passing-network edge: completed passes from one player to another (see class note). */
    static final class NetworkEdge {
        final String from;
        final String to;
        final int count;
        NetworkEdge(String from, int count, String to) {
            this.from = from == null ? "" : from;
            this.to = to == null ? "" : to;
            this.count = count;
        }
    }
    /** A team's passing network: nodes, edges, and the one-line reading. */
    static final class PassNetwork {
        final List<NetworkNode> nodes;
        final List<NetworkEdge> edges;
        PassNetwork(List<NetworkNode> nodes, List<NetworkEdge> edges) {
            this.nodes = nodes == null ? Collections.<NetworkNode>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(nodes));
            this.edges = edges == null ? Collections.<NetworkEdge>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(edges));
        }
        /** The most-used link, or "" when the network has no edge. */
        String reading() { return reading(false); }

        String reading(boolean german) {
            if (edges.isEmpty()) return german
                    ? "Keine abgeschlossene Passverbindung konnte nachverfolgt werden"
                            + " — kein Pass wurde von einer Ballannahme gefolgt."
                    : "No completed pass link could be traced — no pass was followed by a receipt.";
            NetworkEdge top = edges.get(0);
            String line = german
                    ? top.from + " → " + top.to + " " + top.count + "-mal"
                            + " — die meistgenutzte Verbindung."
                    : top.from + " → " + top.to + " " + top.count
                            + (top.count == 1 ? " time" : " times") + " — the most-used link.";
            if (edges.size() > 1) {
                NetworkEdge second = edges.get(1);
                line += german
                        ? " Danach: " + second.from + " → " + second.to + " " + second.count + "."
                        : " Next: " + second.from + " → " + second.to + " " + second.count + ".";
            }
            return line + (german
                    ? " Verbindungen zählen nur Pässe, denen eine Ballannahme folgte,"
                            + " also ist das eine Untergrenze."
                    : " Links count only passes followed by a receipt, so this is a lower bound.");
        }

        /**
         * Centrality readout: who the ball went through, from explicit receipt-followed links only.
         * Degree = distinct traced partners, not "players beaten"; the lower-bound rule stays.
         * Returns "" when there is no traceable link or too few links to name anyone.
         */
        String centralityReading() { return centralityReading(false); }

        String centralityReading(boolean german) {
            if (edges.size() < 2) return "";
            Map<String, Integer> degree = new HashMap<>();
            Map<String, Integer> involvements = new HashMap<>();
            int tracedPasses = 0;
            for (NetworkEdge e : edges) {
                degree.put(e.from, degree.containsKey(e.from) ? degree.get(e.from) + 1 : 1);
                degree.put(e.to, degree.containsKey(e.to) ? degree.get(e.to) + 1 : 1);
                involvements.put(e.from,
                        involvements.containsKey(e.from) ? involvements.get(e.from) + e.count : e.count);
                involvements.put(e.to,
                        involvements.containsKey(e.to) ? involvements.get(e.to) + e.count : e.count);
                tracedPasses += e.count;
            }
            String hub = "";
            int best = 0;
            for (Map.Entry<String, Integer> e : degree.entrySet()) {
                if (e.getValue() > best) { best = e.getValue(); hub = e.getKey(); }
            }
            if (hub.isEmpty() || tracedPasses == 0) return "";
            // D-27: normalised rate beside the distinct-links count.
            double per100 = 100.0 * involvements.get(hub) / tracedPasses;
            if (german) {
                return "Nachverfolgter Knotenpunkt: " + hub + " in " + best
                        + " verschiedenen Verbindungen von " + edges.size() + ", "
                        + String.format(java.util.Locale.ROOT, "%.1f", per100).replace('.', ',')
                        + " nachverfolgte Beteiligungen pro 100 nachverfolgten"
                        + " Verbindungspässen (" + tracedPasses
                        + ") — Untergrenze, nie 'überspielte Spieler'. Die Knotenposition"
                        + " ist der durchschnittliche Passursprung, also sitzen"
                        + " Aufbauspieler tiefer als bei ihrer durchschnittlichen"
                        + " Ballberührung (Ursprungs-Bias).";
            }
            return "Traced hub: " + hub + " in " + best + " distinct links of " + edges.size()
                    + ", " + String.format(java.util.Locale.ROOT, "%.1f", per100)
                    + " traced involvements per 100 traced link passes (" + tracedPasses
                    + ") — lower bound, never 'players beaten'. Node position is the "
                    + "average pass origin, so build-up players sit deeper than their "
                    + "average touch (origin bias).";
        }
    }

    /** One pressing trigger: a press that met the ball, and what happened next. */
    static final class PressingTrigger {
        final String pressurePlayer;
        final String pressedPlayer;
        final int minute;
        final int second;
        /** "played through", "forced error", "carried out", "received under pressure". */
        final String outcome;
        final double x;
        final double y;
        /** The StatsBomb id of the pressed event, "" when unknown. */
        final String eventId;

        PressingTrigger(String pressurePlayer, String pressedPlayer, int minute, int second,
                        String outcome, double x, double y, String eventId) {
            this.pressurePlayer = pressurePlayer == null ? "" : pressurePlayer;
            this.pressedPlayer = pressedPlayer == null ? "" : pressedPlayer;
            this.minute = minute;
            this.second = second;
            this.outcome = outcome == null ? "" : outcome;
            this.x = x;
            this.y = y;
            this.eventId = eventId == null ? "" : eventId;
        }
    }

    /** One shot with its context: where, how far, how tight the angle, off what, after what. */
    static final class ShotContext {
        final String player;
        final int minute;
        final int second;
        final double xg;
        final boolean hasXg;
        final double distanceYards;
        final double angleDegrees;
        final String bodyPart;
        /** The previous event in match order ("a Modric pass", "a clearance", or ""). */
        final String precedingAction;
        final boolean goal;
        /** True when the shot was taken within 12 yards of the goal's centre line. */
        final boolean central;
        /** The StatsBomb id of the shot, "" when unknown. */
        final String eventId;

        ShotContext(String player, int minute, int second, double xg, boolean hasXg,
                    double distanceYards, double angleDegrees, String bodyPart,
                    String precedingAction, boolean goal, boolean central, String eventId) {
            this.player = player == null ? "" : player;
            this.minute = minute;
            this.second = second;
            this.xg = xg;
            this.hasXg = hasXg;
            this.distanceYards = distanceYards;
            this.angleDegrees = angleDegrees;
            this.bodyPart = bodyPart == null ? "" : bodyPart;
            this.precedingAction = precedingAction == null ? "" : precedingAction;
            this.goal = goal;
            this.central = central;
            this.eventId = eventId == null ? "" : eventId;
        }

        /** Plain-language reading: what the chance was, not just its number. */
        String reading() {
            return reading(false);
        }

        /**
         * German form: same distance, angle, xG and frequency statement with
         * decimal commas; the no-xG refusal is kept, never replaced by a zero.
         * Body-part and preceding-action labels are translated for the known
         * provider values; an unknown label stays as recorded (data, not copy).
         */
        String reading(boolean german) {
            if (!hasXg) {
                return german
                        ? "Kein xG für diesen Schuss verwertbar aufgezeichnet — die Daten sagen"
                                + " nicht, wie gut die Chance war."
                        : "No xG recorded for this shot that can be used — the data does not say"
                                + " how good a chance it was.";
            }
            String where = german ? (central ? "zentral" : "aus spitzem Winkel")
                    : (central ? "central" : "wide");
            String part = bodyPart.isEmpty() ? (german ? "Schuss" : "Shot")
                    : german ? bodyPartDe(bodyPart) : bodyPart;
            int yards = (int) Math.round(distanceYards);
            String line = german
                    ? part + " aus " + yards + (yards == 1 ? " Yard, " : " Yards, ") + where
                            + ", " + Math.round(angleDegrees) + "\u00b0 Torwinkel"
                            + " — " + formatXg(xg).replace('.', ',') + " xG."
                    : part + " from " + StatsBombAnalysis.plural(yards,
                            "yard", "yards") + ", " + where
                            + ", " + Math.round(angleDegrees) + "\u00b0 goal angle"
                            + " — " + formatXg(xg) + " xG.";
            if (xg <= 0.0) {
                line += german ? " Eine Chance von hier geht fast nie rein."
                        : " A chance from here almost never goes in.";
            } else {
                int tries = (int) Math.round(1.0 / xg);
                if (tries <= 1) {
                    line += german ? " So eine Chance geht meistens rein."
                            : " A chance like this goes in most of the time.";
                } else {
                    line += german
                            ? " So eine Chance geht etwa einmal in " + tries + " Versuchen rein."
                            : " A chance like this goes in about once in " + tries + " tries.";
                }
            }
            if (!precedingAction.isEmpty()) {
                line += german ? " Davor " + precedingActionDe(precedingAction) + "."
                        : " After " + precedingAction + ".";
            }
            if (goal) line += german ? " Und er war drin." : " And it went in.";
            return line;
        }

        private static String bodyPartDe(String part) {
            if ("Head".equals(part)) return "Kopfball";
            if ("Right Foot".equals(part)) return "Rechter Fuß";
            if ("Left Foot".equals(part)) return "Linker Fuß";
            if ("Other".equals(part)) return "Anderer Körperteil";
            return part;
        }

        /** Translate the fixed precedingAction patterns; player names stay. */
        private static String precedingActionDe(String action) {
            String[][] kinds = {
                    {" pass", "Pass"}, {" carry", "Dribbling"}, {" duel", "Zweikampf"},
                    {" recovery", "Balleroberung"}, {" interception", "Abfangen"},
                    {" clearance", "Klärung"}};
            if (action.startsWith("a ")) {
                String rest = action.substring(2);
                for (String[] kind : kinds) {
                    if (rest.endsWith(kind[0])) {
                        String player = rest.substring(0, rest.length() - kind[0].length());
                        return kind[1] + " von "
                                + ("an opponent".equals(player) ? "einem Gegner" : player);
                    }
                }
                int by = rest.lastIndexOf(" by ");
                if (by > 0) {
                    String player = rest.substring(by + 4);
                    return "ein Ereignis (" + rest.substring(0, by) + ") von "
                            + ("an opponent".equals(player) ? "einem Gegner" : player);
                }
            }
            return action;
        }
    }

    /** Seconds from the start of the match (periods are not offset — see pressingTriggers). */
    static int timeSeconds(StatsBombStore.Event e) {
        if (e == null) return 0;
        return e.minute * 60 + e.second;
    }

    /** Progressive passes for one team (start -> end at least 10 yards toward goal). */
    static List<StatsBombStore.MapPoint> progressivePasses(List<StatsBombStore.Event> events, String team) {
        List<StatsBombStore.MapPoint> out = new ArrayList<>();
        for (StatsBombStore.MapPoint p : StatsBombStore.passMap(events, team)) {
            if (p.progressive) out.add(p);
        }
        return out;
    }

    /** Most progressive passes by player, most first, at most {@code limit}. */
    static List<PlayerCount> topProgressivePassers(List<StatsBombStore.Event> events, String team, int limit) {
        Map<String, Integer> counts = new HashMap<>();
        for (StatsBombStore.MapPoint p : progressivePasses(events, team)) {
            if (p.player == null || p.player.isEmpty()) continue;
            counts.put(p.player, counts.containsKey(p.player) ? counts.get(p.player) + 1 : 1);
        }
        return topCounts(counts, limit);
    }

    /** Carries for one team: every located Carry, with distance and progression. */
    static List<CarryStat> carries(List<StatsBombStore.Event> events, String team) {
        List<CarryStat> out = new ArrayList<>();
        // K16: a null team must degrade to empty, not NPE on team.equals(e.team) —
        // StatsBombScenarios calls this outside its null-team guard.
        if (events == null || team == null) return out;
        for (StatsBombStore.Event e : events) {
            if (e == null || !"Carry".equals(e.type) || !team.equals(e.team)) continue;
            if (!e.hasLocation() || e.endX == null || e.endY == null) continue;
            double distance = Math.hypot(e.endX - e.x, e.endY - e.y);
            out.add(new CarryStat(e.player, e.minute, e.second, e.x, e.y,
                    e.endX, e.endY, distance,
                    StatsBombStore.isProgressive(e.x, e.y, e.endX, e.endY, true)));
        }
        return out;
    }

    /** Most progressive carries by player, most first, at most {@code limit}. */
    static List<PlayerCount> topProgressiveCarriers(List<StatsBombStore.Event> events, String team, int limit) {
        Map<String, Integer> counts = new HashMap<>();
        for (CarryStat c : carries(events, team)) {
            if (!c.progressive || c.player.isEmpty()) continue;
            counts.put(c.player, counts.containsKey(c.player) ? counts.get(c.player) + 1 : 1);
        }
        return topCounts(counts, limit);
    }

    /** Pressure events for one team (the raw material of the press). */
    static List<StatsBombStore.Event> pressures(List<StatsBombStore.Event> events, String team) {
        List<StatsBombStore.Event> out = new ArrayList<>();
        // K16 sibling: a null team must degrade to empty, not NPE on team.equals(e.team).
        if (events == null || team == null) return out;
        for (StatsBombStore.Event e : events) {
            if (e != null && "Pressure".equals(e.type) && team.equals(e.team)) out.add(e);
        }
        return out;
    }

    /** Most pressures by player, most first, at most {@code limit}. */
    static List<PlayerCount> topPressers(List<StatsBombStore.Event> events, String team, int limit) {
        Map<String, Integer> counts = new HashMap<>();
        for (StatsBombStore.Event e : pressures(events, team)) {
            if (e.player == null || e.player.isEmpty()) continue;
            counts.put(e.player, counts.containsKey(e.player) ? counts.get(e.player) + 1 : 1);
        }
        return topCounts(counts, limit);
    }

    /** Pressing heat: the 6 x 4 grid over one team's Pressure events only. */
    static List<StatsBombStore.HeatCell> pressingHeat(List<StatsBombStore.Event> events, String team) {
        return StatsBombStore.heatZones(pressures(events, team), team);
    }

    /**
     * A team's passing network. Nodes sit at each player's average pass origin; an edge
     * counts a completed pass whose next event in match order is a Ball Receipt by the
     * same team (see the class note — a lower bound, never the full network). Edges are
     * sorted most-used first.
     */
    static PassNetwork passNetwork(List<StatsBombStore.Event> events, String team) {
        // K16 sibling: a null team must degrade to an empty network, not NPE on
        // team.equals(e.team) in the node/edge loops below.
        if (team == null) return new PassNetwork(new ArrayList<NetworkNode>(), new ArrayList<NetworkEdge>());
        List<StatsBombStore.Event> ordered = ordered(events);
        Map<String, double[]> sums = new LinkedHashMap<>();
        Map<String, Integer> passCounts = new HashMap<>();
        for (StatsBombStore.Event e : ordered) {
            if (e == null || !"Pass".equals(e.type) || !team.equals(e.team) || !e.hasLocation()) continue;
            double[] sum = sums.get(e.player);
            if (sum == null) {
                sum = new double[]{0.0, 0.0};
                sums.put(e.player, sum);
            }
            sum[0] += e.x;
            sum[1] += e.y;
            passCounts.put(e.player, passCounts.containsKey(e.player) ? passCounts.get(e.player) + 1 : 1);
        }
        List<NetworkNode> nodes = new ArrayList<>();
        for (Map.Entry<String, double[]> entry : sums.entrySet()) {
            String player = entry.getKey();
            double[] sum = entry.getValue();
            int n = passCounts.get(player);
            nodes.add(new NetworkNode(player, sum[0] / n, sum[1] / n, n));
        }
        Map<String, Integer> edges = new HashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            StatsBombStore.Event e = ordered.get(i);
            if (e == null || !"Pass".equals(e.type) || !team.equals(e.team)) continue;
            if (!StatsBombStore.isCompletePass(e)) continue;
            if (e.player == null || e.player.isEmpty()) continue;
            if (i + 1 >= ordered.size()) continue;
            StatsBombStore.Event next = ordered.get(i + 1);
            if (next == null || !isBallReceipt(next) || !team.equals(next.team)) continue;
            if (next.player == null || next.player.isEmpty()) continue;
            String key = e.player + "\u0000" + next.player;
            edges.put(key, edges.containsKey(key) ? edges.get(key) + 1 : 1);
        }
        List<NetworkEdge> edgeList = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : edges.entrySet()) {
            String[] parts = entry.getKey().split("\u0000", -1);
            edgeList.add(new NetworkEdge(parts[0], entry.getValue(), parts[1]));
        }
        Collections.sort(edgeList, new Comparator<NetworkEdge>() {
            @Override
            public int compare(NetworkEdge a, NetworkEdge b) {
                return Integer.compare(b.count, a.count);
            }
        });
        return new PassNetwork(nodes, edgeList);
    }

    /**
     * Pressing triggers for one team (derived — see the class note). A trigger is a
     * {@code Pressure} event by the pressing team followed, in the same period, by an
     * opponent pass, carry or receipt within 3 seconds and 10 yards of the pressure
     * location. The outcome says what happened next: a completed pass played through
     * the press, an incomplete pass forced an error, a carry carried out of it, a
     * receipt received under pressure. One trigger per pressure event at most.
     */
    static List<PressingTrigger> pressingTriggers(List<StatsBombStore.Event> events, String pressingTeam) {
        List<PressingTrigger> out = new ArrayList<>();
        List<StatsBombStore.Event> ordered = ordered(events);
        if (pressingTeam == null) return out;
        for (int i = 0; i < ordered.size(); i++) {
            StatsBombStore.Event pressure = ordered.get(i);
            if (pressure == null || !"Pressure".equals(pressure.type)
                    || !pressingTeam.equals(pressure.team) || !pressure.hasLocation()) continue;
            int pressTime = timeSeconds(pressure);
            for (int j = i + 1; j < ordered.size(); j++) {
                StatsBombStore.Event next = ordered.get(j);
                if (next == null) continue;
                if (next.period != pressure.period) break;
                int dt = timeSeconds(next) - pressTime;
                if (dt > 3) break;
                if (dt <= 0) continue;
                if (pressingTeam.equals(next.team)) continue;
                if (!isPressedAction(next) || !next.hasLocation()) continue;
                double distance = Math.hypot(next.x - pressure.x, next.y - pressure.y);
                if (distance > 10.0) continue;
                String outcome;
                if ("Pass".equals(next.type)) {
                    outcome = StatsBombStore.isCompletePass(next) ? "played through" : "forced error";
                } else if ("Carry".equals(next.type)) {
                    outcome = "carried out";
                } else {
                    outcome = "received under pressure";
                }
                out.add(new PressingTrigger(pressure.player, next.player, next.minute, next.second,
                        outcome, next.x, next.y, next.id == null ? "" : next.id));
                break; // one trigger per pressure event
            }
        }
        return out;
    }

    /** One line on a team's pressing: how often it met the ball, and what that won. */
    static String pressingReading(List<PressingTrigger> triggers, int pressureCount, String team) {
        return pressingReading(triggers, pressureCount, team, false);
    }

    /**
     * German form: same counts, same 3-second/10-yard derived rule and the
     * same Wilson-interval proportion readings — the interval and the
     * "derived, not recorded" label are kept in DE, never dropped.
     */
    static String pressingReading(List<PressingTrigger> triggers, int pressureCount,
                                  String team, boolean german) {
        String name = team == null ? (german ? "Dieses Team" : "This team") : team;
        if (triggers == null || triggers.isEmpty()) {
            String line = german
                    ? name + " presste " + pressureCount
                            + (pressureCount == 1 ? "-mal" : "-mal")
                            + ", und kein Pressing erreichte den Ball innerhalb von"
                            + " 3 Sekunden und 10 Yards."
                    : name + " pressed " + pressureCount
                            + (pressureCount == 1 ? " time" : " times")
                            + ", and no press met the ball within 3 seconds and 10 yards.";
            if (pressureCount > 0) {
                line += " " + AnalysisConfidence.proportionReading(
                        german ? "Pressings, die den Ball erreichten (abgeleitete Regel)"
                                : "Presses that met the ball (derived rule)",
                        0, pressureCount, german);
            }
            return line;
        }
        int forced = 0;
        for (PressingTrigger t : triggers) if ("forced error".equals(t.outcome)) forced++;
        String line = german
                ? name + " presste " + pressureCount + "-mal; " + triggers.size()
                        + (triggers.size() == 1
                                ? " Pressing erreichte den Ball"
                                : " Pressings erreichten den Ball")
                        + ", und " + forced
                        + (forced == 1 ? " erzwang einen Fehler." : " erzwangen Fehler.")
                : name + " pressed " + pressureCount
                        + (pressureCount == 1 ? " time" : " times") + "; " + triggers.size()
                        + (triggers.size() == 1 ? " press met the ball" : " presses met the ball")
                        + ", and " + forced + (forced == 1 ? " forced an error." : " forced errors.");
        // The forced-error share is a proportion of derived triggers, so it
        // carries its interval; the trigger rule itself is derived, not
        // recorded (see class note), which the label keeps visible.
        line += " " + AnalysisConfidence.proportionReading(
                german ? "Abgeleitete Auslöser, die einen Fehler erzwangen"
                        : "Derived triggers that forced an error",
                forced, triggers.size(), german);
        if (pressureCount >= triggers.size() && pressureCount > 0) {
            line += " " + AnalysisConfidence.proportionReading(
                    german ? "Pressings, die den Ball erreichten (abgeleitete Regel)"
                            : "Presses that met the ball (derived rule)",
                    triggers.size(), pressureCount, german);
        }
        return line;
    }

    /**
     * Forced turnovers for one team (three-language diagram system, 5 Dec 2026, spec §3.8).
     * Deterministic, no tuning: a turnover is counted for team T when a {@code Pressure}
     * event by T at match time <i>t</i> is followed, within {@link #FORCED_TURNOVER_WINDOW_SECONDS}
     * seconds after <i>t</i>, by one of: (a) a Ball Recovery by T, (b) a Pass by the opponent
     * with an unsuccessful outcome, (c) a Duel lost by the opponent (outcome starting
     * "Lost": "Lost In Play", "Lost Out"). One Pressure event counts at most one turnover
     * (the first qualifying event wins); a qualifying event that follows two presses counts
     * for both — the rule is per press, and that reading is flagged to the owner, not
     * silently deduped. Same period only (minute/second reset each half, so a cross-period
     * match would be a false one); a same-second follow-up (dt == 0) does not count, since
     * whole-second clocks cannot say it came after the press.
     *
     * <p>This is deliberately NOT {@link #pressingTriggers}: that rule is 3 seconds and
     * 10 yards to an opponent pass, carry or receipt, and says what the press met. This
     * rule is 5 seconds to a recovery, a failed opponent pass or a lost opponent duel, and
     * says what the press forced. If the 5 s window proves noisy on real data, the window
     * is not retuned here — the owner picks from two candidate windows (spec §3.8).
     */
    static final int FORCED_TURNOVER_WINDOW_SECONDS = 5;

    /** One forced turnover: which press forced it, when, and what it forced. */
    static final class ForcedTurnover {
        /** "recovery", "failed pass" or "lost duel" — the qualifying event's kind. */
        final String kind;
        final String pressPlayer;
        final String player;
        final int minute;
        final int second;

        ForcedTurnover(String kind, String pressPlayer, String player, int minute, int second) {
            this.kind = kind == null ? "" : kind;
            this.pressPlayer = pressPlayer == null ? "" : pressPlayer;
            this.player = player == null ? "" : player;
            this.minute = minute;
            this.second = second;
        }
    }

    static List<ForcedTurnover> forcedTurnovers(List<StatsBombStore.Event> events, String team) {
        List<ForcedTurnover> out = new ArrayList<>();
        List<StatsBombStore.Event> ordered = ordered(events);
        if (team == null) return out;
        for (int i = 0; i < ordered.size(); i++) {
            StatsBombStore.Event pressure = ordered.get(i);
            if (pressure == null || !"Pressure".equals(pressure.type)
                    || !team.equals(pressure.team)) continue;
            int pressTime = timeSeconds(pressure);
            for (int j = i + 1; j < ordered.size(); j++) {
                StatsBombStore.Event next = ordered.get(j);
                if (next == null) continue;
                if (next.period != pressure.period) break;
                int dt = timeSeconds(next) - pressTime;
                if (dt > FORCED_TURNOVER_WINDOW_SECONDS) break;
                if (dt <= 0) continue;
                String kind = forcedTurnoverKind(next, team);
                if (kind == null) continue;
                out.add(new ForcedTurnover(kind, pressure.player, next.player,
                        next.minute, next.second));
                break; // one turnover per press: the first qualifying event wins
            }
        }
        return out;
    }

    /** The turnover kind a follow-up event is, or null when it qualifies for nothing. */
    private static String forcedTurnoverKind(StatsBombStore.Event next, String team) {
        if (next == null || next.type == null) return null;
        if ("Ball Recovery".equals(next.type) && team.equals(next.team)) return "recovery";
        if (!team.equals(next.team)) {
            if ("Pass".equals(next.type) && !StatsBombStore.isCompletePass(next)) return "failed pass";
            if ("Duel".equals(next.type) && next.outcome != null && next.outcome.startsWith("Lost")) {
                return "lost duel";
            }
        }
        return null;
    }

    /**
     * Every shot for one team with its context: distance to the goal centre, the angle
     * subtended at the posts, body part, the preceding action, and the plain-language
     * reading. Shots are in match order.
     */
    static List<ShotContext> xgContext(List<StatsBombStore.Event> events, String team) {
        List<ShotContext> out = new ArrayList<>();
        // K16: null team degrades to empty, as in carries() below.
        if (team == null) return out;
        List<StatsBombStore.Event> ordered = ordered(events);
        for (int i = 0; i < ordered.size(); i++) {
            StatsBombStore.Event e = ordered.get(i);
            if (e == null || !"Shot".equals(e.type) || !team.equals(e.team) || !e.hasLocation()
                    || !Double.isFinite(e.x) || !Double.isFinite(e.y)) continue;
            double distance = Math.hypot(120.0 - e.x, 40.0 - e.y);
            double angle = goalAngle(e.x, e.y);
            String preceding = "";
            for (int j = i - 1; j >= 0; j--) {
                StatsBombStore.Event prev = ordered.get(j);
                if (prev == null || prev.type == null || prev.type.isEmpty()) continue;
                preceding = precedingAction(prev);
                break;
            }
            // hasXg means usable provider xG (finite, 0..1): a NaN/>1/negative
            // import must read as the refusal above, never as a formatted
            // "NaN xG" / "most of the time" chance. Recorded 0.00 stays usable.
            double xg = usableXg(e) ? e.xg.doubleValue() : 0.0;
            out.add(new ShotContext(e.player, e.minute, e.second, xg, usableXg(e),
                    distance, angle, e.bodyPart, preceding, StatsBombStore.isGoal(e),
                    Math.abs(40.0 - e.y) <= 12.0, e.id == null ? "" : e.id));
        }
        return out;
    }

    /** A team's total xG and its plain reading ("about two goals' worth of chances"). */
    static String teamXgReading(List<StatsBombStore.Event> events, String team) {
        return teamXgReading(events, team, false);
    }

    /**
     * German form: same total, same approx. range, same calibration gate and
     * same zero-xG exclusion count, stated in DE with decimal commas — the
     * uncertainty parts are never dropped in translation. The sub-readings
     * take the explicit flag, not the device locale, so EN and DE never mix.
     */
    static String teamXgReading(List<StatsBombStore.Event> events, String team,
                                boolean german) {
        List<StatsBombStore.MapPoint> shots = StatsBombStore.shotMap(events, team);
        double total = 0.0;
        int goals = 0;
        for (StatsBombStore.MapPoint p : shots) {
            total += p.xg;
            if (p.goal) goals++;
        }
        String name = team == null || team.isEmpty()
                ? (german ? "Dieses Team" : "This team") : team;
        if (shots.isEmpty()) {
            return german ? name + " hatte in dieser Datei keine Schüsse."
                    : name + " had no shots in this file.";
        }
        long worth = Math.round(total);
        String totalText = german ? formatXg(total).replace('.', ',')
                : formatXg(total);
        String line;
        if (german) {
            String worthText = worth == 0 ? "weniger als ein Tor"
                    : worth == 1 ? "etwa ein Tor" : "etwa " + worth + " Tore";
            line = name + " erzeugte " + totalText + " xG aus " + shots.size()
                    + (shots.size() == 1 ? " Schuss" : " Schüssen") + " — "
                    + worthText + " an Chancen — und erzielte "
                    + goals + (goals == 1 ? " Tor." : " Tore.");
        } else {
            String worthText = worth == 0 ? "less than a goal's"
                    : worth == 1 ? "one goal's" : worth + " goals'";
            line = name + " created " + totalText + " xG from " + shots.size()
                    + (shots.size() == 1 ? " shot" : " shots") + " — about "
                    + worthText + " worth of chances — and scored "
                    + goals + ".";
        }
        // Approx. goal-count range around the total. Shots whose provider xG
        // is missing reach the shot map as 0.0 and cannot be told from a
        // genuine near-zero chance, so only xG > 0 shots enter the range
        // and the excluded count is stated, never silently absorbed.
        List<Double> values = new ArrayList<>();
        int zeroXg = 0;
        for (StatsBombStore.MapPoint p : shots) {
            if (p.xg > 0) values.add(p.xg);
            else zeroXg++;
        }
        if (!values.isEmpty()) {
            AnalysisConfidence.XgSum sum = AnalysisConfidence.xgSum(values);
            double[] probabilities = new double[values.size()];
            boolean[] outcomes = new boolean[values.size()];
            int i = 0;
            for (StatsBombStore.MapPoint p : shots) {
                if (p.xg <= 0) continue;
                probabilities[i] = Math.min(1.0, p.xg);
                outcomes[i] = p.goal;
                i++;
            }
            line += " " + sum.reading(name + (german ? " xG-Bereich" : " xG range"),
                    german);
            // D-18: Brier/ECE on one team-match (~10-25 shots, 10 bins) is
            // noise; gate at 200 pooled shots and say so with the count.
            if (values.size() >= 200) {
                line += " " + AnalysisConfidence.calibration(probabilities, outcomes, 10)
                        .reading(name + (german
                                ? " Provider-xG-Kalibrierung auf diesen Schüssen"
                                : " provider xG calibration on these shots"), german);
            } else {
                line += german
                        ? " Kalibrierung nicht gezeigt: " + values.size()
                                + " Schüsse sind zu wenige für Brier/ECE"
                                + " (200 gepoolt nötig)."
                        : " Calibration not shown: " + values.size()
                                + " shots is too few for Brier/ECE (need 200 pooled).";
            }
            line += " " + AnalysisConfidence.xgInterpretation(name, sum, goals, german)
                    .textFor(german);
        }
        if (zeroXg > 0) {
            line += german
                    ? " " + zeroXg + (zeroXg == 1 ? " Schuss trägt" : " Schüsse tragen")
                            + " in dieser Datei kein Provider-xG über null und"
                            + " liegen außerhalb des Bereichs."
                    : " " + zeroXg + (zeroXg == 1 ? " shot carries" : " shots carry")
                            + " no provider xG above zero in this file and sit outside the range.";
        }
        return line;
    }


    static List<ExpectedAssists.Input> xaInputs(List<StatsBombStore.Event> events) {
        return StatsBombDeepRead.xaInputs(events);
    }

    static String xaReading(List<StatsBombStore.Event> events) {
        return StatsBombDeepRead.xaReading(events);
    }

    static String xaReading(List<StatsBombStore.Event> events, boolean german) {
        return StatsBombDeepRead.xaReading(events, german);
    }


    // ---- Metric explainer wiring + VAEP reading ----
    // Bodies live in StatsBombDeepRead (god-file split); signatures here
    // are unchanged so callers and tests do not move.

    static MetricExplainer.Explanation countsExplanation(List<StatsBombStore.Event> e, String t, String s) { return StatsBombDeepRead.countsExplanation(e, t, s); }
    static MetricExplainer.Explanation networkExplanation(List<StatsBombStore.Event> e, String t, String s) { return StatsBombDeepRead.networkExplanation(e, t, s); }
    static MetricExplainer.Explanation xaExplanation(List<StatsBombStore.Event> events,
                                                     String sourceLabel) {
        return StatsBombDeepRead.xaExplanation(events, sourceLabel);
    }

    static MetricExplainer.Explanation ppdaExplanation(List<StatsBombStore.Event> events,
                                                       String team, String sourceLabel) {
        return StatsBombDeepRead.ppdaExplanation(events, team, sourceLabel);
    }

    static MetricExplainer.Explanation progressionExplanation(List<StatsBombStore.Event> events,
                                                              String team, String sourceLabel) {
        return StatsBombDeepRead.progressionExplanation(events, team, sourceLabel);
    }

    static MetricExplainer.Explanation xgExplanation(List<StatsBombStore.Event> events,
                                                     String team, String sourceLabel) {
        return StatsBombDeepRead.xgExplanation(events, team, sourceLabel);
    }

    static MetricExplainer.Explanation fieldTiltExplanation(List<StatsBombStore.Event> events,
                                                            String team, String sourceLabel) {
        return StatsBombDeepRead.fieldTiltExplanation(events, team, sourceLabel);
    }

    static MetricExplainer.Explanation xtExplanation(List<StatsBombStore.Event> events,
                                                     String team, String sourceLabel) {
        return StatsBombDeepRead.xtExplanation(events, team, sourceLabel);
    }

    static MetricExplainer.Explanation vaepExplanation(List<StatsBombStore.Event> events,
                                                       String matchLabel, boolean truncated,
                                                       String sourceLabel) {
        return StatsBombDeepRead.vaepExplanation(events, matchLabel, truncated, sourceLabel);
    }

    static MetricExplainer.Explanation xtExplanation(ExpectedThreat.Fit fit,
            List<StatsBombStore.Event> events, String team, String sourceLabel) {
        return StatsBombDeepRead.xtExplanation(fit, events, team, sourceLabel);
    }

    static MetricExplainer.Explanation vaepExplanation(
            List<StatsBombStore.Event> events, String matchLabel,
            boolean truncated, List<StatsBombStore.Match> pool,
            String sourceLabel) {
        return StatsBombDeepRead.vaepExplanation(events, matchLabel, truncated,
                pool, sourceLabel);
    }

    static List<MetricExplainer.Explanation> metricCards(
            List<StatsBombStore.Event> events, String team, String sourceLabel,
            String questionId) {
        return StatsBombDeepRead.metricCards(events, team, sourceLabel, questionId);
    }

    static String vaepReading(List<StatsBombStore.Event> events, String matchLabel,
                              boolean truncated) {
        return StatsBombDeepRead.vaepReading(events, matchLabel, truncated);
    }

    static String vaepReading(List<StatsBombStore.Event> events, String matchLabel,
                              boolean truncated, List<StatsBombStore.Match> pool) {
        return StatsBombDeepRead.vaepReading(events, matchLabel, truncated, pool);
    }

    static String vaepReading(List<StatsBombStore.Event> events, String matchLabel,
                              boolean truncated, boolean german) {
        return StatsBombDeepRead.vaepReading(events, matchLabel, truncated, german);
    }

    static String vaepReading(List<StatsBombStore.Event> events, String matchLabel,
                              boolean truncated, List<StatsBombStore.Match> pool,
                              boolean german) {
        return StatsBombDeepRead.vaepReading(events, matchLabel, truncated, pool, german);
    }


    // ---- Deepening 2: direction/lanes, line height, tempo, set pieces ----

    /** One lane's pass count and completion. */
    static final class LaneCount {
        final String lane;
        final int passes;
        final int complete;
        final int completePct;

        LaneCount(String lane, int passes, int complete) {
            this.lane = lane == null ? "" : lane;
            this.passes = passes;
            this.complete = complete;
            this.completePct = passes == 0 ? 0 : (100 * complete) / passes;
        }
    }

    /** One direction's pass count and completion. */
    static final class DirectionCount {
        final String direction;
        final int passes;
        final int complete;

        DirectionCount(String direction, int passes, int complete) {
            this.direction = direction == null ? "" : direction;
            this.passes = passes;
            this.complete = complete;
        }
    }

    /** A team's pass direction and lane split, with its one-line reading. */
    static final class DirectionSplit {
        final String team;
        final List<LaneCount> byLane;
        final List<DirectionCount> byDirection;

        DirectionSplit(String team, List<LaneCount> byLane, List<DirectionCount> byDirection) {
            this.team = team == null ? "" : team;
            this.byLane = byLane == null ? Collections.<LaneCount>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(byLane));
            this.byDirection = byDirection == null ? Collections.<DirectionCount>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(byDirection));
        }

        int total() {
            int n = 0;
            for (LaneCount l : byLane) n += l.passes;
            return n;
        }

        String reading() {
            return reading(false);
        }

        /** German form: same lane/forward counts and Wilson interval in DE. */
        String reading(boolean german) {
            int total = total();
            String name = team.isEmpty() ? (german ? "Dieses Team" : "This team") : team;
            if (total == 0) {
                return german ? name + " spielte in dieser Datei keine Pässe mit Ort."
                        : name + " made no located passes in this file.";
            }
            LaneCount busiest = null;
            for (LaneCount l : byLane) {
                if (busiest == null || l.passes > busiest.passes) busiest = l;
            }
            int forward = 0;
            for (DirectionCount d : byDirection) {
                if ("forward".equals(d.direction)) forward = d.passes;
            }
            if (german) {
                String laneDe = "left".equals(busiest.lane) ? "linke Bahn"
                        : "right".equals(busiest.lane) ? "rechte Bahn" : "Mittelbahn";
                return name + " passte am meisten über die " + laneDe + " (" + busiest.passes
                        + " von " + total + ", " + busiest.complete + " angekommen). "
                        + forward + " von " + total + " gingen nach vorne. "
                        + AnalysisConfidence.proportionReading(
                                "Vorwärtsanteil der Pässe mit Ort und Endpunkt",
                                forward, total, true);
            }
            return name + " passed most through the " + busiest.lane + " (" + busiest.passes
                    + " of " + total + ", " + busiest.complete + " completed). "
                    + forward + " of " + total + " went forward. "
                    + AnalysisConfidence.proportionReading(
                            "Forward share of located passes with an end point",
                            forward, total, false);
        }
    }

    /** Which width lane a y coordinate sits in, from the attacking team's view. */
    static String lane(double y) {
        if (y < 80.0 / 3.0) return "left";
        if (y < 2.0 * 80.0 / 3.0) return "centre";
        return "right";
    }

    /** Pass direction by end point: forward is 2+ yards toward goal, backward 2+ yards back. */
    static String passDirection(StatsBombStore.MapPoint pass) {
        if (pass == null || pass.endX == null) return "";
        double dx = pass.endX.doubleValue() - pass.x;
        if (dx > 2.0) return "forward";
        if (dx < -2.0) return "backward";
        return "lateral";
    }

    /**
     * Pass direction and lane split for one team: counts and completion by lane
     * (left/centre/right by origin) and by direction (forward/backward/lateral).
     * Passes with no end point are not split (they have no direction).
     */
    static DirectionSplit passDirectionAndLanes(List<StatsBombStore.Event> events, String team) {
        List<StatsBombStore.MapPoint> passes = new ArrayList<>();
        for (StatsBombStore.MapPoint p : StatsBombStore.passMap(events, team)) {
            if (p.endX != null) passes.add(p);
        }
        List<LaneCount> byLane = new ArrayList<>();
        for (String laneName : new String[]{"left", "centre", "right"}) {
            int n = 0, complete = 0;
            for (StatsBombStore.MapPoint p : passes) {
                if (!laneName.equals(lane(p.y))) continue;
                n++;
                if (p.complete) complete++;
            }
            byLane.add(new LaneCount(laneName, n, complete));
        }
        List<DirectionCount> byDirection = new ArrayList<>();
        for (String dirName : new String[]{"forward", "backward", "lateral"}) {
            int n = 0, complete = 0;
            for (StatsBombStore.MapPoint p : passes) {
                if (!dirName.equals(passDirection(p))) continue;
                n++;
                if (p.complete) complete++;
            }
            byDirection.add(new DirectionCount(dirName, n, complete));
        }
        return new DirectionSplit(team, byLane, byDirection);
    }

    /** The event types a defensive line is read off. Pressure is not one of them — the press has its own analysis. */
    static final String[] DEFENSIVE_ACTION_TYPES =
            {"Duel", "Interception", "Ball Recovery", "Clearance", "Foul Committed"};

    /** One period's share of the defensive line. */
    static final class PeriodLine {
        final int period;
        final int count;
        final double meanX;

        PeriodLine(int period, int count, double meanX) {
            this.period = period;
            this.count = count;
            this.meanX = meanX;
        }
    }

    /** A team's defensive line height, with its one-line reading. */
    static final class LineHeight {
        final String team;
        /** Defensive actions with a usable x (finite, 0..120); y is not needed. */
        final int count;
        /** Defensive actions recorded for the team in this file, located or not. */
        final int recorded;
        /** Recorded defensive actions excluded: no usable x, never assigned a place. */
        final int excluded;
        final double meanX;
        final double highestX;
        final List<PeriodLine> byPeriod;

        LineHeight(String team, int count, double meanX, double highestX, List<PeriodLine> byPeriod) {
            this(team, count, count, 0, meanX, highestX, byPeriod);
        }

        LineHeight(String team, int count, int recorded, int excluded,
                   double meanX, double highestX, List<PeriodLine> byPeriod) {
            this.team = team == null ? "" : team;
            this.count = count;
            this.recorded = Math.max(count, recorded);
            this.excluded = Math.max(0, excluded);
            this.meanX = meanX;
            this.highestX = highestX;
            this.byPeriod = byPeriod == null ? Collections.<PeriodLine>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(byPeriod));
        }

        private String coverage(boolean german) {
            if (excluded <= 0) return "";
            return german
                    ? " Die Zahlen decken " + count + " von " + recorded
                            + " aufgezeichneten Defensivaktionen ab; " + excluded
                            + " ohne brauchbares x wurden ausgeschlossen, nie einem Ort"
                            + " zugeordnet."
                    : " Figures cover " + count + " of " + recorded
                            + " recorded defensive actions; " + excluded
                            + " without a usable x were excluded, never assigned a place.";
        }

        String reading() { return reading(false); }

        String reading(boolean german) {
            String name = team.isEmpty() ? (german ? "Dieses Team" : "This team") : team;
            if (count < 15) {
                return (german
                        ? name + " hat in dieser Datei nur " + count
                                + (count == 1 ? " Defensivaktion" : " Defensivaktionen")
                                + " mit brauchbarem x — zu wenige, um eine Linie zu lesen"
                                + " (nötig: 15)."
                        : name + " has only " + StatsBombAnalysis.plural(count,
                                "defensive action", "defensive actions")
                                + (excluded > 0 ? " with a usable x" : "")
                                + " in this file — too few to read a line from (need 15).")
                        + coverage(german);
            }
            if (german) {
                String bandDe = meanX < 40.0 ? "tief" : meanX < 80.0 ? "im mittleren Drittel" : "hoch";
                return name + " verteidigte " + bandDe + " — " + count
                        + " Defensivaktionen lagen im Schnitt " + Math.round(meanX)
                        + " Yards vor dem eigenen Tor (höchste " + Math.round(highestX) + "). "
                        + AnalysisConfidence.reliabilityReading(
                                "diese Linienhöhen-Lesung", count, Double.NaN, null, true)
                        + " Nur Ereignisorte: Das ist, wo Defensivaktionen geschahen, "
                        + "nicht die getrackte Position der Abwehrlinie."
                        + coverage(true);
            }
            String band = meanX < 40.0 ? "deep" : meanX < 80.0 ? "in the middle third" : "high";
            return name + " defended " + band + " — " + count + " defensive actions averaged "
                    + Math.round(meanX) + " yards from their own goal (highest "
                    + Math.round(highestX) + "). "
                    + AnalysisConfidence.reliabilityReading(
                            "this line-height read", count, Double.NaN, null, false)
                    + " Event locations only: this is where defensive actions happened, "
                    + "not the tracked position of the defensive line."
                    + coverage(false);
        }
    }

    private static boolean isDefensiveAction(StatsBombStore.Event e) {
        if (e == null || e.type == null) return false;
        for (String t : DEFENSIVE_ACTION_TYPES) {
            if (t.equals(e.type)) return true;
        }
        return false;
    }

    /**
     * Defensive line height for one team: the mean x of its defensive actions
     * (0 = on its own goal line, 120 = on the opponent's), the highest action, and the
     * split by period. Under 15 located actions the numbers are returned but the
     * reading says the line cannot be read. Actions without a usable x are
     * excluded and counted in the reading, never silently dropped.
     */
    static LineHeight defensiveLineHeight(List<StatsBombStore.Event> events, String team) {
        List<StatsBombStore.Event> actions = new ArrayList<>();
        int recorded = 0;
        int excluded = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e != null && team != null && team.equals(e.team)
                        && isDefensiveAction(e)) {
                    recorded++;
                    // Line height needs x only: a missing y must not drop the
                    // action, and a missing/NaN/infinite/out-of-frame x must
                    // never be read as deep or high — it is excluded and counted.
                    if (e.x != null && !e.x.isNaN() && !e.x.isInfinite()
                            && e.x >= 0.0 && e.x <= 120.0) {
                        actions.add(e);
                    } else {
                        excluded++;
                    }
                }
            }
        }
        double sum = 0.0;
        double highest = 0.0;
        for (StatsBombStore.Event e : actions) {
            sum += e.x;
            if (e.x > highest) highest = e.x;
        }
        double mean = actions.isEmpty() ? 0.0 : sum / actions.size();
        List<Integer> periods = new ArrayList<>();
        for (StatsBombStore.Event e : actions) {
            if (!periods.contains(e.period)) periods.add(e.period);
        }
        Collections.sort(periods);
        List<PeriodLine> byPeriod = new ArrayList<>();
        for (int period : periods) {
            double psum = 0.0;
            int n = 0;
            for (StatsBombStore.Event e : actions) {
                if (e.period == period) {
                    psum += e.x;
                    n++;
                }
            }
            byPeriod.add(new PeriodLine(period, n, n == 0 ? 0.0 : psum / n));
        }
        return new LineHeight(team, actions.size(), recorded, excluded, mean, highest, byPeriod);
    }

    /** One fifteen-minute block of tempo. */
    static final class TempoBlock {
        final int band;
        final String label;
        final int events;
        final int passes;
        final int completePasses;

        TempoBlock(int band, String label, int events, int passes, int completePasses) {
            this.band = band;
            this.label = label == null ? "" : label;
            this.events = events;
            this.passes = passes;
            this.completePasses = completePasses;
        }
    }

    /** A team's tempo by 15-minute block, with its one-line reading. */
    static final class Tempo {
        final String team;
        final List<TempoBlock> blocks;
        final int unknownMinute;
        /** Busiest band (0-5), or -1 when no event has a minute. */
        final int busiest;
        /** Quietest band with events (0-5), or -1. */
        final int quietest;

        Tempo(String team, List<TempoBlock> blocks, int unknownMinute, int busiest, int quietest) {
            this.team = team == null ? "" : team;
            this.blocks = blocks == null ? Collections.<TempoBlock>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(blocks));
            this.unknownMinute = unknownMinute;
            this.busiest = busiest;
            this.quietest = quietest;
        }

        String reading() {
            return reading(false);
        }

        /**
         * German form: same blocks and counts; the n, the unplaced-minute
         * count and the trimmed-sample caveat stay in DE.
         */
        String reading(boolean german) {
            String name = team.isEmpty() ? (german ? "Dieses Team" : "This team") : team;
            if (busiest < 0 || busiest >= blocks.size()) {
                return german
                        ? name + " hat in dieser Datei keine Ereignisse mit Minute."
                        : name + " has no events with a minute in this file.";
            }
            TempoBlock b = blocks.get(busiest);
            String line = german
                    ? name + " war am aktivsten in " + b.label + " ("
                            + b.events + (b.events == 1 ? " Ereignis, " : " Ereignisse, ")
                            + b.passes + (b.passes == 1 ? " Pass" : " Pässe") + ")"
                    : name + " were busiest in " + b.label + " ("
                            + StatsBombAnalysis.plural(b.events, "event", "events") + ", "
                            + StatsBombAnalysis.plural(b.passes, "pass", "passes") + ")";
            if (quietest >= 0 && quietest < blocks.size() && quietest != busiest) {
                TempoBlock q = blocks.get(quietest);
                line += german
                        ? " und am ruhigsten in " + q.label + " ("
                                + q.events + (q.events == 1 ? " Ereignis" : " Ereignisse") + ")"
                        : " and quietest in " + q.label + " ("
                                + StatsBombAnalysis.plural(q.events, "event", "events") + ")";
            }
            int timed = 0;
            for (TempoBlock block : blocks) timed += block.events;
            line += german
                    ? " (n=" + timed + " Ereignisse mit Minute"
                            + (unknownMinute > 0
                                    ? ", " + unknownMinute + " ohne Minute, nicht eingeordnet" : "")
                            + "; in einer gekürzten Stichprobe beschreiben die Blöcke"
                            + " die Stichprobe, nicht das Spiel)"
                    : " (n=" + timed + " events with a minute"
                            + (unknownMinute > 0 ? ", " + unknownMinute + " without one, unplaced" : "")
                            + "; on a trimmed sample the blocks describe the sample, not the match)";
            return line + ".";
        }
    }

    static final String[] TEMPO_LABELS = {"0–15", "15–30", "30–45", "45–60", "60–75", "75–90"};

    /**
     * Tempo by 15-minute block for one team: events, passes and completed passes per band.
     * Minutes past 90 sit in the last band; events with no minute are counted, not placed.
     * Minute 0 counts as no minute here, deliberately: the normalized model defaults a
     * missing minute to 0, so 0 cannot be told apart from the opening minute — and the
     * bundled sample's minute-0 cluster is the trimming artifact (the first 30 passes,
     * 29 of them Croatia's), so counting it would manufacture a tempo swing from the
     * sample's shape, not the match's.
     */
    static Tempo tempoByBlock(List<StatsBombStore.Event> events, String team) {
        int[] blockEvents = new int[6];
        int[] blockPasses = new int[6];
        int[] blockComplete = new int[6];
        int unknownMinute = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || team == null || !team.equals(e.team)) continue;
                if (e.minute <= 0) {
                    unknownMinute++;
                    continue;
                }
                int band = Math.min(5, (e.minute - 1) / 15);
                blockEvents[band]++;
                if ("Pass".equals(e.type)) {
                    blockPasses[band]++;
                    if (StatsBombStore.isCompletePass(e)) blockComplete[band]++;
                }
            }
        }
        List<TempoBlock> blocks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            blocks.add(new TempoBlock(i, TEMPO_LABELS[i], blockEvents[i], blockPasses[i], blockComplete[i]));
        }
        int busiest = -1;
        int quietest = -1;
        for (int i = 0; i < 6; i++) {
            if (blockEvents[i] == 0) continue;
            if (busiest < 0 || blockEvents[i] > blockEvents[busiest]) busiest = i;
            if (quietest < 0 || blockEvents[i] < blockEvents[quietest]) quietest = i;
        }
        return new Tempo(team, blocks, unknownMinute, busiest, quietest);
    }

    /** One set-piece group: a play pattern and what it produced. */
    static final class SetPieceGroup {
        final String pattern;
        final int events;
        /** Minutes of every event in the group (minute > 0 only), in order. */
        final List<Integer> minutes;
        final int shots;
        /** Minutes of the shots only (minute > 0 only), in order. */
        final List<Integer> shotMinutes;
        final double xg;
        /** Shots whose provider xG is unknown/invalid: excluded, never 0. */
        final int xgUnknownShots;
        final int goals;

        SetPieceGroup(String pattern, int events, List<Integer> minutes, int shots,
                      List<Integer> shotMinutes, double xg, int goals) {
            this(pattern, events, minutes, shots, shotMinutes, xg, 0, goals);
        }

        SetPieceGroup(String pattern, int events, List<Integer> minutes, int shots,
                      List<Integer> shotMinutes, double xg, int xgUnknownShots, int goals) {
            this.pattern = pattern == null ? "" : pattern;
            this.events = events;
            this.minutes = minutes == null ? Collections.<Integer>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(minutes));
            this.shots = shots;
            this.shotMinutes = shotMinutes == null ? Collections.<Integer>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(shotMinutes));
            this.xg = xg;
            this.xgUnknownShots = xgUnknownShots;
            this.goals = goals;
        }

        String reading() { return reading(false); }

        String reading(boolean german) {
            // All shots unknown: the summed 0.00 would be a fake zero total.
            boolean xgAllUnknown = shots > 0 && xgUnknownShots >= shots;
            String line = german
                    ? pattern + " — " + events + (events == 1 ? " Ereignis, " : " Ereignisse, ")
                            + shots + (shots == 1 ? " Schuss, " : " Schüsse, ")
                            + (xgAllUnknown ? "xG unbekannt"
                                    : formatXg(xg).replace('.', ',') + " xG")
                            + ", " + goals + (goals == 1 ? " Tor." : " Tore.")
                    : pattern + " — " + StatsBombAnalysis.plural(events, "event", "events")
                            + ", " + shots + (shots == 1 ? " shot, " : " shots, ")
                            + (xgAllUnknown ? "xG unknown" : formatXg(xg) + " xG")
                            + ", " + goals + (goals == 1 ? " goal." : " goals.");
            if (xgUnknownShots > 0) {
                line += german
                        ? " xG umfasst " + (shots - xgUnknownShots) + " von " + shots
                                + " Schüssen; " + xgUnknownShots
                                + " Schuss/Schüsse mit unbekanntem/ungültigem Provider-xG"
                                + " ausgeschlossen, nie als 0 gezählt."
                        : " xG covers " + (shots - xgUnknownShots) + " of " + shots
                                + " shots; " + xgUnknownShots
                                + " shot(s) had unknown/invalid provider xG and were"
                                + " excluded, never counted as 0.";
            }
            if (shots > 0) {
                // No per-shot values are kept on the group, so no range is
                // faked from the total; the grade says how thin the xG is.
                line += " " + AnalysisConfidence.reliabilityReading(
                        german ? "diese Standardsituations-xG-Summe"
                                : "this set-piece xG total",
                        shots, Double.NaN, null, german);
            }
            return line;
        }
    }

    /**
     * Set-piece groups for one team, by play_pattern (anything but Regular Play or blank).
     * Each group: its events, the minutes they fell in, and the shots, xG and goals it
     * produced. Most events first.
     */
    static List<SetPieceGroup> setPieceGroups(List<StatsBombStore.Event> events, String team) {
        Map<String, List<StatsBombStore.Event>> byPattern = new LinkedHashMap<>();
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || team == null || !team.equals(e.team)) continue;
                String pattern = e.playPattern == null ? "" : e.playPattern;
                if (pattern.isEmpty() || "Regular Play".equals(pattern)) continue;
                List<StatsBombStore.Event> list = byPattern.get(pattern);
                if (list == null) {
                    list = new ArrayList<>();
                    byPattern.put(pattern, list);
                }
                list.add(e);
            }
        }
        List<SetPieceGroup> out = new ArrayList<>();
        for (Map.Entry<String, List<StatsBombStore.Event>> entry : byPattern.entrySet()) {
            List<Integer> minutes = new ArrayList<>();
            List<Integer> shotMinutes = new ArrayList<>();
            int shots = 0;
            double xg = 0.0;
            int xgUnknown = 0;
            int goals = 0;
            for (StatsBombStore.Event e : entry.getValue()) {
                if (e.minute > 0) minutes.add(e.minute);
                if ("Shot".equals(e.type)) {
                    shots++;
                    if (e.minute > 0) shotMinutes.add(e.minute);
                    if (usableXg(e)) xg += e.xg.doubleValue(); else xgUnknown++;
                    if (StatsBombStore.isGoal(e)) goals++;
                }
            }
            Collections.sort(minutes);
            Collections.sort(shotMinutes);
            out.add(new SetPieceGroup(entry.getKey(), entry.getValue().size(), minutes, shots,
                    shotMinutes, xg, xgUnknown, goals));
        }
        Collections.sort(out, new Comparator<SetPieceGroup>() {
            @Override
            public int compare(SetPieceGroup a, SetPieceGroup b) {
                return Integer.compare(b.events, a.events);
            }
        });
        return out;
    }

    // ---- Lane 6 — Data Depth (11 Dec 2026): PPDA, field tilt, provider counts ----
    //
    // The data-depth ladder (DataDepthLadder) runs on these three rungs, and each
    // one states its provenance in its reading: PPDA and field tilt are
    // TREQUO-COMPUTED from the stored event stream (definitions below, so a
    // reader can check them); the counts and the xG total are the PROVIDER's
    // numbers, summed from the stream, never re-modelled. All four degrade to
    // empty / undefined on a null or empty stream, never a crash, and all four
    // say "in this file" — on a trimmed sample the numbers are the sample's,
    // never the match total.

    /** A team's provider counts, for rung 1 of the ladder (hand log vs StatsBomb). */
    static final class TeamCounts {
        final String team;
        final int shots;
        final int passes;
        final int completePasses;
        /** Shot-goals only: an own goal is not a Shot event, so it is invisible here. */
        final int goals;
        /** Total provider xG over shots with a usable value (finite, 0..1). */
        final double xg;
        /** Shots whose provider xG is unknown/invalid: excluded, never 0. */
        final int xgUnknownShots;

        TeamCounts(String team, int shots, int passes, int completePasses, int goals, double xg,
                   int xgUnknownShots) {
            this.team = team == null ? "" : team;
            this.shots = shots;
            this.passes = passes;
            this.completePasses = completePasses;
            this.goals = goals;
            this.xg = xg;
            this.xgUnknownShots = xgUnknownShots;
        }

        String reading() { return reading(false); }

        String reading(boolean german) {
            String name = team.isEmpty() ? (german ? "Dieses Team" : "This team") : team;
            // All shots unknown: the summed 0.00 is no measurement, so the
            // headline says unknown instead of printing a fake zero total.
            boolean xgAllUnknown = shots > 0 && xgUnknownShots >= shots;
            String line;
            if (german) {
                line = name + " in dieser Datei: " + shots
                        + (shots == 1 ? " Schuss, " : " Schüsse, ")
                        + passes + (passes == 1 ? " Pass (" : " Pässe (") + completePasses + " angekommen), "
                        + goals + (goals == 1 ? " Schusstor, " : " Schusstore, ")
                        + (xgAllUnknown ? "xG unbekannt"
                                : formatXg(xg).replace('.', ',') + " xG")
                        + ". Anbieterzahlen — vergleiche dein Handprotokoll damit, "
                        + "nicht mit dem Spielstand.";
            } else {
                line = name + " in this file: " + StatsBombAnalysis.plural(shots, "shot", "shots")
                        + ", " + passes + " passes (" + completePasses + " completed), "
                        + goals + " shot-goals, "
                        + (xgAllUnknown ? "xG unknown" : formatXg(xg) + " xG")
                        + ". Provider counts — "
                        + "compare your hand log against these, not against the scoreline.";
            }
            if (xgUnknownShots > 0) {
                line += german
                        ? " xG umfasst " + (shots - xgUnknownShots) + " von " + shots
                                + " Schüssen; " + xgUnknownShots
                                + " Schuss/Schüsse hatten unbekanntes/ungültiges "
                                + "Anbieter-xG und wurden ausgeschlossen, nie als 0 gezählt."
                        : " xG covers " + (shots - xgUnknownShots) + " of " + shots
                                + " shots; " + xgUnknownShots
                                + " shot(s) had unknown/invalid provider xG and were excluded,"
                                + " never counted as 0.";
            }
            if (passes > 0) {
                line += " " + AnalysisConfidence.proportionReading(
                        german ? "Passquote in dieser Datei"
                                : "Pass completion in this file",
                        completePasses, passes, german);
            }
            return line;
        }
    }

    /**
     * A team's counts straight from the stored stream: shots, passes, completed
     * passes, shot-goals and total provider xG. These are StatsBomb's numbers
     * summed, not Trequo's model — the ladder's rung 1 compares the learner's
     * hand-logged counts against them.
     */
    static TeamCounts providerCounts(List<StatsBombStore.Event> events, String team) {
        int shots = 0, passes = 0, complete = 0, goals = 0, xgUnknown = 0;
        double xg = 0.0;
        if (events != null && team != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !team.equals(e.team)) continue;
                if ("Shot".equals(e.type)) {
                    shots++;
                    // Unknown/invalid xG is excluded and counted, never
                    // guessed as 0 and never allowed to poison the sum
                    // (NaN/Infinity/out-of-range from a corrupted import).
                    if (usableXg(e)) {
                        xg += e.xg.doubleValue();
                    } else {
                        xgUnknown++;
                    }
                    if (StatsBombStore.isGoal(e)) goals++;
                } else if ("Pass".equals(e.type)) {
                    passes++;
                    if (StatsBombStore.isCompletePass(e)) complete++;
                }
            }
        }
        return new TeamCounts(team, shots, passes, complete, goals, xg, xgUnknown);
    }

    /**
     * Provider xG usable in a sum: present, finite, 0..1. Unknown/invalid
     * is excluded and counted by every caller, never guessed as 0 and
     * never allowed to poison a sum (NaN/Infinity/out-of-range import).
     */
    static boolean usableXg(StatsBombStore.Event e) {
        return e != null && e.xg != null && Double.isFinite(e.xg)
                && e.xg >= 0.0 && e.xg <= 1.0;
    }

    /** A team's total provider xG (rung 2's quantity, as a number). */
    static double teamXg(List<StatsBombStore.Event> events, String team) {
        return providerCounts(events, team).xg;
    }

    /** A team's PPDA: opponent passes allowed per defensive action in the final 60%. */
    static final class Ppda {
        final String team;
        /** Opponent passes starting at x <= 72 in the opponent's own frame
            (their defensive 60%: StatsBomb orients each event from the
            acting team's attacking direction). */
        final int opponentPasses;
        /** Team's defensive actions at x >= 48 in the team's own frame
            (the same physical zone: the opponent's defensive 60%). */
        final int defensiveActions;
        /** Passes per defensive action, or -1 when there is no defensive action to divide by. */
        final double value;
        /** Readable only from 15 defensive actions (D-26) — same floor as LineHeight. */
        final boolean readable;

        Ppda(String team, int opponentPasses, int defensiveActions) {
            this.team = team == null ? "" : team;
            this.opponentPasses = opponentPasses;
            this.defensiveActions = defensiveActions;
            this.value = defensiveActions == 0
                    ? -1.0 : (double) opponentPasses / defensiveActions;
            this.readable = defensiveActions >= 15;
        }

        String reading() { return reading(false); }

        String reading(boolean german) {
            String name = team.isEmpty() ? (german ? "Dieses Team" : "This team") : team;
            if (defensiveActions == 0) {
                return german
                        ? name + " hatte in dieser Datei keine Defensivaktion in den "
                                + "vorderen 60 % — kein PPDA zu lesen."
                        : name + " made no defensive action in the final 60% in this file — "
                                + "no PPDA to read.";
            }
            String valueText = String.format(java.util.Locale.ROOT, "%.1f", value);
            String line = german
                    ? name + " ließ " + opponentPasses + " Gegnerpässe gegen "
                            + defensiveActions + " Defensivaktionen in den vorderen 60 % "
                            + "zu — PPDA " + valueText.replace('.', ',')
                            + " (niedriger presst härter). Von Trequo aus Eventdaten "
                            + "berechnet, kein Tracking; Pressure-Ereignisse zählen nicht "
                            + "als Defensivaktionen, anders als in manchen veröffentlichten "
                            + "PPDA-Definitionen."
                    : name + " allowed " + opponentPasses + " opponent passes against "
                            + defensiveActions + " defensive actions in the final 60% — PPDA "
                            + valueText
                            + " (lower presses harder). Trequo-computed from event data, "
                            + "not tracking; Pressure events are excluded from the "
                            + "defensive-action count, unlike some published PPDA definitions.";
            if (!readable) {
                line += german
                        ? " Nur " + defensiveActions + " Defensivaktionen — zu wenige, "
                                + "um daraus ein Pressing zu lesen."
                        : " Only " + defensiveActions + " defensive actions — too few to read "
                                + "a press from.";
            }
            // PPDA is a ratio of two counts, not a proportion, so it gets a
            // reliability grade on its denominator, never a Wilson interval.
            line += " " + AnalysisConfidence.reliabilityReading(
                    german ? "diesem PPDA (Nenner: Defensivaktionen)"
                            : "this PPDA (denominator: defensive actions)",
                    defensiveActions, Double.NaN, null, german);
            return line;
        }
    }

    /**
     * PPDA for one team (Trequo-computed): the opponent's passes starting in
     * their own defensive 60% divided by the team's defensive actions
     * (Duel, Interception, Ball Recovery, Clearance, Foul Committed; Pressure
     * events are not counted, unlike some published definitions) in that same
     * physical zone. Lower presses harder. StatsBomb orients every event from
     * the acting team's attacking direction, so the zone is x &lt;= 72 in the
     * opponent's frame for their passes and x &gt;= 48 in the pressing team's
     * frame for its defensive actions (audit D-01: counting opponent passes
     * at x &gt;= 48 measured the mirror-image zone near the pressing team's
     * goal). Needs a full stream to mean the match's press: on a trimmed
     * sample the counts are the sample's.
     */
    static Ppda ppda(List<StatsBombStore.Event> events, String team) {
        int opponentPasses = 0;
        int defensiveActions = 0;
        if (events != null && team != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || e.x == null) continue;
                if (team.equals(e.team)) {
                    // Pressing team's frame: the opponent's defensive 60% is
                    // the final 60% of this team's pitch, x >= 48.
                    if (e.x.doubleValue() >= 48.0 && isDefensiveAction(e)) defensiveActions++;
                } else if ("Pass".equals(e.type) && e.x.doubleValue() <= 72.0) {
                    // Opponent's frame: their defensive 60% is x <= 72.
                    opponentPasses++;
                }
            }
        }
        return new Ppda(team, opponentPasses, defensiveActions);
    }

    /** A team's field tilt: its share of all final-third passes in the match. */
    static final class FieldTilt {
        final String team;
        /** The team's passes starting at x >= 80 (its own attacking third). */
        final int teamFinalThirdPasses;
        /** The other team's passes starting at x >= 80. */
        final int opponentFinalThirdPasses;
        /** Team share of final-third passes, or -1 when neither team has one. */
        final double tilt;
        final boolean defined;

        FieldTilt(String team, int teamFinalThirdPasses, int opponentFinalThirdPasses) {
            this.team = team == null ? "" : team;
            this.teamFinalThirdPasses = teamFinalThirdPasses;
            this.opponentFinalThirdPasses = opponentFinalThirdPasses;
            int total = teamFinalThirdPasses + opponentFinalThirdPasses;
            this.defined = total > 0;
            this.tilt = defined ? (double) teamFinalThirdPasses / total : -1.0;
        }

        String reading() { return reading(false); }

        String reading(boolean german) {
            String name = team.isEmpty() ? (german ? "Dieses Team" : "This team") : team;
            if (!defined) {
                return german
                        ? name + " — keine Pässe im letzten Drittel von einem der beiden "
                                + "Teams in dieser Datei, also keine Feldneigung zu lesen."
                        : name + " — no final-third passes from either team in this file, "
                                + "so there is no tilt to read.";
            }
            int total = teamFinalThirdPasses + opponentFinalThirdPasses;
            if (german) {
                return name + " spielte " + teamFinalThirdPasses + " von "
                        + total
                        + " Pässen im letzten Drittel — Feldneigung "
                        + Math.round(tilt * 100) + " %. Von Trequo berechnet. "
                        + AnalysisConfidence.proportionReading(
                                "Anteil Feldneigung", teamFinalThirdPasses, total, true)
                        + " " + AnalysisConfidence.reliabilityReading(
                                "dieser Feldneigung", total, Double.NaN, null, true)
                        + " Nur Passorte, kein Tracking: Die Feldneigung sagt, wo Pässe "
                        + "im letzten Drittel begannen, nicht, wer den Raum zwischen "
                        + "den Ereignissen kontrollierte.";
            }
            return name + " played " + teamFinalThirdPasses + " of "
                    + total
                    + " final-third passes — field tilt "
                    + Math.round(tilt * 100) + "%. Trequo-computed. "
                    + AnalysisConfidence.proportionReading(
                            "Field-tilt share", teamFinalThirdPasses, total, false)
                    + " " + AnalysisConfidence.reliabilityReading(
                            "this field tilt", total, Double.NaN, null, false)
                    + " Pass locations only, not tracking: tilt says where final-third "
                    + "passes started, not who controlled the territory between events.";
        }
    }

    /**
     * Field tilt for one team (Trequo-computed): the team's share of all passes
     * starting in the final third (x &gt;= 80). Each team's passes are read in
     * its own attacking frame — a team in possession attacks toward x = 120, so
     * x &gt;= 80 is that team's final third whichever end it attacks. The
     * opponent is the other team in the stream. 50% is even; above it the game
     * lived in the opponent's third. Undefined when neither team has a
     * final-third pass in the file (the bundled sample has none).
     */
    static FieldTilt fieldTilt(List<StatsBombStore.Event> events, String team) {
        int teamPasses = 0;
        int opponentPasses = 0;
        if (events != null && team != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !"Pass".equals(e.type) || e.x == null
                        || e.x.doubleValue() < 80.0) continue;
                if (team.equals(e.team)) teamPasses++;
                else opponentPasses++;
            }
        }
        return new FieldTilt(team, teamPasses, opponentPasses);
    }

    /**
     * D-16 v1 adjustment: possession-denominator rates + score-state xG
     * split, raw counts beside them. Opponent-strength adjustment is NOT
     * claimed (no Elo/prior on device) and the reading says so.
     */
    static String adjustedRatesReading(List<StatsBombStore.Event> events, String team) {
        return adjustedRatesReading(events, team, false);
    }

    static String adjustedRatesReading(List<StatsBombStore.Event> events, String team,
                                       boolean german) {
        if (events == null || team == null) {
            return german ? "Keine bereinigten Raten: keine Ereignisse."
                    : "No adjusted rates: no events.";
        }
        int oppPasses = 0, touches = 0;
        for (StatsBombStore.Event e : events) {
            if (e == null) continue;
            if ("Pass".equals(e.type) && !team.equals(e.team)) oppPasses++;
            if (team.equals(e.team) && ("Pass".equals(e.type) || "Carry".equals(e.type)
                    || (e.type != null && e.type.startsWith("Ball Receipt")))) touches++;
        }
        int pressures = pressures(events, team).size();
        int progressive = progressivePasses(events, team).size();
        StringBuilder sb = new StringBuilder(team)
                .append(german ? " bereinigt (roh daneben): " : " adjusted (raw beside): ");
        sb.append(pressures).append(german ? " Pressingaktionen" : " pressures");
        if (oppPasses >= 50) {
            sb.append(" = ").append(rate(100.0 * pressures / oppPasses, german))
                    .append(german ? " pro 100 gegnerische Pässe (" : " per 100 opponent passes (")
                    .append(oppPasses).append(")");
        } else {
            sb.append(german ? " (pro-100 verweigert: nur " : " (per-100 refused: only ")
                    .append(oppPasses)
                    .append(german ? " gegnerische Pässe)" : " opponent passes)");
        }
        sb.append("; ").append(progressive)
                .append(german ? " progressive Pässe" : " progressive passes");
        if (touches >= 50) {
            sb.append(" = ").append(rate(100.0 * progressive / touches, german))
                    .append(german ? " pro 100 Ballkontakte (" : " per 100 touches (")
                    .append(touches).append(")");
        } else {
            sb.append(german ? " (pro-100 verweigert: nur " : " (per-100 refused: only ")
                    .append(touches).append(german ? " Ballkontakte)" : " touches)");
        }
        sb.append(". ").append(scoreStateXgReading(events, team, german));
        sb.append(german
                ? " In dieser Zeile nicht um Gegnerstärke bereinigt: "
                        + "deskriptive Elo-artige Stärke (angenommene Konstanten) steht "
                        + "in der Tiefenmodell-Lesart, der Vergleich zwischen Gegnern "
                        + "bleibt hier roh."
                : " Not opponent-strength adjusted in this line: "
                        + "descriptive Elo-style strength (assumed constants) is "
                        + "in the deep-model reading, so cross-opponent "
                        + "comparison here stays raw.");
        return sb.toString();
    }

    private static String rate(double value, boolean german) {
        String text = String.format(java.util.Locale.ROOT, "%.1f", value);
        return german ? text.replace('.', ',') : text;
    }

    /** xG split by score state at shot time (goals before the shot). */
    static String scoreStateXgReading(List<StatsBombStore.Event> events, String team) {
        return scoreStateXgReading(events, team, false);
    }

    static String scoreStateXgReading(List<StatsBombStore.Event> events, String team,
                                      boolean german) {
        double[] xg = new double[3]; int[] shots = new int[3]; int[] unknown = new int[3];
        int gf = 0, ga = 0;
        for (StatsBombStore.Event e : ordered(events)) {
            if (e == null) continue;
            boolean mine = team != null && team.equals(e.team);
            if ("Shot".equals(e.type) && mine) {
                int state = gf > ga ? 0 : gf == ga ? 1 : 2;
                shots[state]++;
                // Unknown/invalid provider xG excluded + counted, never 0:
                // a split that silently zeroes it understates that state.
                if (usableXg(e)) xg[state] += e.xg.doubleValue();
                else unknown[state]++;
            }
            if (StatsBombStore.isGoal(e)) { if (mine) gf++; else ga++; }
        }
        int unknownTotal = unknown[0] + unknown[1] + unknown[2];
        int shotTotal = shots[0] + shots[1] + shots[2];
        String line = german
                ? "xG nach Spielstand — führend " + formatXg(xg[0]).replace('.', ',')
                        + " (" + shots[0] + " Schüsse), unentschieden "
                        + formatXg(xg[1]).replace('.', ',') + " (" + shots[1]
                        + "), zurückliegend " + formatXg(xg[2]).replace('.', ',')
                        + " (" + shots[2] + ")."
                : "xG by score state — leading " + formatXg(xg[0]) + " (" + shots[0]
                        + " shots), drawing " + formatXg(xg[1]) + " (" + shots[1]
                        + "), trailing " + formatXg(xg[2]) + " (" + shots[2] + ").";
        if (unknownTotal > 0) {
            line += german
                    ? " xG umfasst " + (shotTotal - unknownTotal) + " von " + shotTotal
                            + " Schüssen; " + unknownTotal
                            + " Schuss/Schüsse mit unbekanntem/ungültigem Provider-xG"
                            + " ausgeschlossen, nie als 0 gezählt — der betroffene"
                            + " Spielstand ist eine Untergrenze, kein Vergleichswert."
                    : " xG covers " + (shotTotal - unknownTotal) + " of " + shotTotal
                            + " shots; " + unknownTotal
                            + " shot(s) had unknown/invalid provider xG and were"
                            + " excluded, never counted as 0 — the affected score"
                            + " state is a lower bound, not a comparable total.";
        }
        return line;
    }

    /** D-16 unified opponent-prior floor, every surface (was 3 vs 2). */
    static final int MIN_OPPONENT_MATCHES = 3;
    /** ASSUMED shrinkage when the pool cannot fit k (see fitShrinkageK). */
    static final double ASSUMED_SHRINKAGE_K = 3.0;

    /** Minutes + provenance for a match: lineup when stored, else estimate. */
    static final class Minutes {
        final java.util.Map<String, Double> byPlayer;
        final boolean lineup;

        Minutes(java.util.Map<String, Double> byPlayer, boolean lineup) {
            this.byPlayer = byPlayer;
            this.lineup = lineup;
        }

        double of(String player) {
            Double v = byPlayer.get(player);
            return v == null ? 0 : v;
        }

        String sourceLabel() {
            return lineup ? "lineup minutes (Starting XI + substitutions)"
                    : "event-span estimate, not lineup minutes";
        }
    }

    // Per-90/shrinkage bodies live in StatsBombPer90 (god-file split); signatures here unchanged.
    static java.util.Map<String, Double> playerMinutesEstimate(
            List<StatsBombStore.Event> events) {
        return StatsBombPer90.playerMinutesEstimate(events);
    }
    static Minutes playerMinutes(StatsBombStore.Match match) {
        return StatsBombPer90.playerMinutes(match);
    }
    static String per90LeaderReading(List<StatsBombStore.Event> events, String team) {
        return StatsBombPer90.per90LeaderReading(events, team);
    }
    static String per90LeaderReading(List<StatsBombStore.Event> events, String team,
                                     boolean german) {
        return StatsBombPer90.per90LeaderReading(events, team, german);
    }
    static String per90LeaderReading(StatsBombStore.Match match, String team) {
        return StatsBombPer90.per90LeaderReading(match, team);
    }
    static String per90LeaderReading(StatsBombStore.Match match, String team,
                                     boolean german) {
        return StatsBombPer90.per90LeaderReading(match, team, german);
    }
    static double[] fitShrinkageK(List<double[]> rows) {
        return StatsBombPer90.fitShrinkageK(rows);
    }
    static String opponentAdjustedXgReading(List<StatsBombStore.Match> pool,
                                            StatsBombStore.Match match, String team) {
        return StatsBombPer90.opponentAdjustedXgReading(pool, match, team);
    }
    static String opponentAdjustedXgReading(List<StatsBombStore.Match> pool,
                                            StatsBombStore.Match match, String team,
                                            boolean german) {
        return StatsBombPer90.opponentAdjustedXgReading(pool, match, team, german);
    }
    static String deepModelsReading(List<StatsBombStore.Match> pool,
                                    StatsBombStore.Match match, String team, boolean german) {
        return StatsBombPer90.deepModelsReading(pool, match, team, german);
    }
    static String exportBundleJson(List<StatsBombStore.Match> pool,
                                   StatsBombStore.Match match, String team, String sourceLabel) {
        return StatsBombPer90.exportBundleJson(pool, match, team, sourceLabel);
    }
    static String trimK(double k) {
        return StatsBombPer90.trimK(k);
    }
    static String per90Reading(String player, String metric, int count, double minutes) {
        return StatsBombPer90.per90Reading(player, metric, count, minutes);
    }
    static String per90Reading(String player, String metric, int count,
                               double minutes, boolean lineupMinutes) {
        return StatsBombPer90.per90Reading(player, metric, count, minutes, lineupMinutes);
    }
    static String per90Reading(String player, String metric, int count,
                               double minutes, boolean lineupMinutes, boolean german) {
        return StatsBombPer90.per90Reading(player, metric, count, minutes,
                lineupMinutes, german);
    }
    // ---- helpers ----

    private static boolean isBallReceipt(StatsBombStore.Event e) {
        return e != null && e.type != null && e.type.startsWith("Ball Receipt");
    }

    private static boolean isPressedAction(StatsBombStore.Event e) {
        return "Pass".equals(e.type) || "Carry".equals(e.type) || isBallReceipt(e);
    }

    private static String precedingAction(StatsBombStore.Event prev) {
        String player = prev.player == null || prev.player.isEmpty() ? "an opponent" : prev.player;
        if ("Pass".equals(prev.type)) return "a " + player + " pass";
        if ("Carry".equals(prev.type)) return "a " + player + " carry";
        if ("Duel".equals(prev.type)) return "a " + player + " duel";
        if ("Ball Recovery".equals(prev.type)) return "a " + player + " recovery";
        if ("Interception".equals(prev.type)) return "a " + player + " interception";
        if ("Clearance".equals(prev.type)) return "a " + player + " clearance";
        if (prev.type != null && !prev.type.isEmpty()) {
            return "a " + prev.type.toLowerCase(java.util.Locale.ROOT) + " by " + player;
        }
        return "";
    }

    /** Angle subtended at the goalposts (120, 36) and (120, 44), in degrees. */
    static double goalAngle(double x, double y) {
        double ax = 120.0 - x;
        double ay = 36.0 - y;
        double bx = 120.0 - x;
        double by = 44.0 - y;
        double dot = ax * bx + ay * by;
        double la = Math.hypot(ax, ay);
        double lb = Math.hypot(bx, by);
        if (la == 0.0 || lb == 0.0) return 0.0;
        double cos = Math.max(-1.0, Math.min(1.0, dot / (la * lb)));
        return Math.toDegrees(Math.acos(cos));
    }

    /**
     * xG headline for one team: all-unknown shots read "xG unknown", never a
     * fake summed 0.00; no shots at all is stated, not zeroed either.
     */
    static String xgHeadline(TeamCounts counts, boolean german) {
        if (counts.shots == 0) return german ? "keine Schüsse" : "no shots";
        if (counts.xgUnknownShots >= counts.shots) {
            return german ? "xG unbekannt" : "xG unknown";
        }
        String value = formatXg(counts.xg);
        return (german ? value.replace('.', ',') : value) + " xG";
    }

    static String formatXg(double xg) {
        // Never render a valid-looking "NaN"/"Infinity" xG to the learner.
        if (!Double.isFinite(xg) || xg < 0.0) return "unknown";
        return String.format(java.util.Locale.ROOT, "%.2f", xg);
    }

    /**
     * "1 event" / "N events" — counts are rendered in learner-facing text, so the
     * singular must be right at the source (deepening 4: the tempo scenario said
     * "1 events"). Integer counts go through this helper; decimals keep the plural
     * ("1.0 yards" is correct English, "1 yards" is not).
     */
    static String plural(int n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    static List<PlayerCount> topCounts(Map<String, Integer> counts, int limit) {
        List<PlayerCount> out = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            out.add(new PlayerCount(entry.getKey(), entry.getValue()));
        }
        Collections.sort(out, new Comparator<PlayerCount>() {
            @Override
            public int compare(PlayerCount a, PlayerCount b) {
                int c = Integer.compare(b.count, a.count);
                // Deterministic ties: HashMap order must not pick leaders.
                return c != 0 ? c : a.player.compareTo(b.player);
            }
        });
        if (limit > 0 && out.size() > limit) return new ArrayList<>(out.subList(0, limit));
        return out;
    }

    /** Events in match order (by index; unknown index keeps file order). */
    static List<StatsBombStore.Event> ordered(List<StatsBombStore.Event> events) {
        List<StatsBombStore.Event> out = new ArrayList<>();
        if (events == null) return out;
        for (StatsBombStore.Event e : events) if (e != null) out.add(e);
        Collections.sort(out, new Comparator<StatsBombStore.Event>() {
            @Override
            public int compare(StatsBombStore.Event a, StatsBombStore.Event b) {
                return Integer.compare(a.index, b.index);
            }
        });
        return out;
    }
}
