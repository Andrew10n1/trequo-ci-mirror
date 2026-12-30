package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lane M4 (12 Dec 2026): a data-backed opposition report built only from imported
 * StatsBomb event files for one team, plus the guided "scout them yourself first"
 * grading that turns it into a learning loop instead of a naked tool.
 *
 * <p>Honesty contract, stated in every export: events only, no tracking data, no
 * pitch-control claim. Shapes are event-location averages for the players with the
 * most located events — labelled event-derived, never a formation read off tracking.
 * Every claim carries its sample (matches, events, minutes). Thin samples warn
 * instead of sounding certain. Existing metrics are reused per match and then
 * summed (pressing triggers/heat, pass network, direction/lanes, set-piece groups,
 * xG context, defensive line) — per match, because event indexes and trigger
 * windows are only meaningful inside one match.
 *
 * <p>Coverage discipline, same as the opponent profile in
 * {@link EngineSurfaceModel}: a trimmed sample (bundled sample, truncated
 * file, or under {@link MatchEngine#MIN_EVENTS_FULL} events) contributes to
 * no aggregate and not to the match count — its counts are the sample's, not
 * the match's. Such matches are counted in {@code trimmedExcluded} and named
 * (EN+DE, with the next step) instead of silently dropped or averaged in.
 *
 * <p>Licence: StatsBomb Open Data under the StatsBomb Public Data User Agreement.
 * Pure Java, no Android classes, so the arithmetic is unit-tested with
 * hand-computed fixtures.
 */
final class OppositionReport {

    static final String LICENCE_LINE =
            "Event data: StatsBomb Open Data (github.com/hudl/open-data), under the "
                    + "StatsBomb Public Data User Agreement. Events only — no tracking data, "
                    + "no pitch-control claim. Shapes are event-derived averages, not formations.";

    static final String LICENCE_LINE_DE =
            "Ereignisdaten: StatsBomb Open Data (github.com/hudl/open-data), unter der "
                    + "StatsBomb Public Data User Agreement. Nur Ereignisse — keine "
                    + "Trackingdaten, kein Pitch-Control-Anspruch. Formen sind aus "
                    + "Ereignissen abgeleitete Mittelwerte, keine Formationen.";

    /** Below this many matches the report warns that one game can swing every share. */
    static final int THIN_MATCHES = 3;

    /** Threat channels: a partition of the team's shots by play pattern, ranked by xG. */
    static final String[] THREAT_IDS = {"regular", "counter", "corner", "freekick", "other"};
    static final String[] THREAT_LABELS = {
            "Regular play", "From counter", "From corner", "From free kick",
            "Other patterns (throw-in / keeper / kick-off)"};
    static final String[] LANES = {"left", "centre", "right"};
    static final String[] THREAT_LABELS_DE = {
            "Offenes Spiel", "Aus Kontern", "Aus Ecken", "Aus Freistößen",
            "Andere Muster (Einwurf / Torwart / Anstoß)"};

    static String threatLabel(String id, boolean german) {
        for (int i = 0; i < THREAT_IDS.length; i++) {
            if (THREAT_IDS[i].equals(id)) return german ? THREAT_LABELS_DE[i] : THREAT_LABELS[i];
        }
        return id == null ? "" : id;
    }

    static String laneLabel(String lane, boolean german) {
        if (!german) return lane == null ? "" : lane;
        if ("left".equals(lane)) return "links";
        if ("centre".equals(lane)) return "Mitte";
        if ("right".equals(lane)) return "rechts";
        return lane == null ? "" : lane;
    }

    /** Provider event-type label in DE for known types; unknown stays as recorded. */
    static String eventTypeLabel(String type, boolean german) {
        if (!german || type == null) return type == null ? "" : type;
        if ("Pass".equals(type)) return "Pass";
        if ("Carry".equals(type)) return "Ballführung";
        if ("Shot".equals(type)) return "Schuss";
        if ("Pressure".equals(type)) return "Pressing";
        if ("Duel".equals(type)) return "Zweikampf";
        if ("Interception".equals(type)) return "Abfangen";
        if ("Ball Recovery".equals(type)) return "Ballgewinn";
        if ("Clearance".equals(type)) return "Klärung";
        if ("Foul Committed".equals(type)) return "Foul";
        if ("Block".equals(type)) return "Block";
        if ("Dribble".equals(type)) return "Dribbling";
        if (type.startsWith("Ball Receipt")) return "Ballannahme";
        return type;
    }

    /** Pressing-trigger outcome label in DE for known outcomes; unknown as recorded. */
    static String outcomeLabel(String outcome, boolean german) {
        if (!german || outcome == null) return outcome == null ? "" : outcome;
        if ("forced error".equals(outcome)) return "Fehler erzwungen";
        if ("played through".equals(outcome)) return "durchgespielt";
        if ("carried out".equals(outcome)) return "herausgeführt";
        if ("received under pressure".equals(outcome)) return "unter Druck angenommen";
        return outcome;
    }

    static String fmt(double v, boolean german) {
        String s = fmt(v);
        return german ? s.replace('.', ',') : s;
    }

    static String fmt1(double v, boolean german) {
        String s = fmt1(v);
        return german ? s.replace('.', ',') : s;
    }

    /**
     * Unknown-xG caveat shared by every xG total in this report: shots
     * without usable provider xG are excluded from the sum and counted
     * here, never silently averaged in as 0. Empty when coverage is full.
     */
    static String xgCoverageCaveat(int shots, int unknown, boolean german) {
        if (unknown <= 0) return "";
        return german
                ? " xG umfasst " + (shots - unknown) + " von " + shots + " Schüssen; "
                        + unknown + " Schuss/Schüsse mit unbekanntem/ungültigem "
                        + "Provider-xG ausgeschlossen, nie als 0 gezählt."
                : " xG covers " + (shots - unknown) + " of " + shots + " shots; "
                        + unknown + " shot(s) had unknown/invalid provider xG and were "
                        + "excluded, never counted as 0.";
    }

    /**
     * A y the lane/central reads may use: recorded, finite, inside the
     * 0..80 frame. Lane and central need y only, so a y-only shot counts;
     * no-y/NaN/out-of-frame shots are excluded and counted by the caller,
     * never assigned a lane or read as non-central.
     */
    static boolean usableY(StatsBombStore.Event e) {
        return e != null && e.y != null && Double.isFinite(e.y)
                && e.y >= 0.0 && e.y <= 80.0;
    }

    static final class ShapePoint {
        final String player; final double x; final double y; final int events;
        ShapePoint(String player, double x, double y, int events) {
            this.player = player == null ? "" : player; this.x = x; this.y = y; this.events = events;
        }
    }

    static final class Threat {
        final String id; final String label; final int shots; final double xg; final int goals;
        /** Shots without usable provider xG: excluded from xg, never 0. */
        final int xgUnknownShots;
        Threat(String id, String label, int shots, double xg, int goals) {
            this(id, label, shots, xg, goals, 0);
        }
        Threat(String id, String label, int shots, double xg, int goals, int xgUnknownShots) {
            this.id = id; this.label = label; this.shots = shots; this.xg = xg;
            this.goals = goals; this.xgUnknownShots = xgUnknownShots;
        }
        String line(String team) { return line(team, false); }
        String line(String team, boolean german) {
            boolean allUnknown = shots > 0 && xgUnknownShots >= shots;
            String base = german
                    ? threatLabel(id, true) + ": "
                            + (allUnknown ? "xG unbekannt" : fmt(xg, true) + " xG")
                            + " aus " + shots + (shots == 1 ? " Schuss" : " Schüssen")
                            + ", " + goals + (goals == 1 ? " Tor" : " Tore")
                            + " (" + team + ")."
                    : label + ": " + (allUnknown ? "xG unknown" : fmt(xg) + " xG")
                            + " from " + shots + (shots == 1 ? " shot" : " shots")
                            + ", " + goals + (goals == 1 ? " goal" : " goals")
                            + " (" + team + ").";
            return base + xgCoverageCaveat(shots, xgUnknownShots, german);
        }
    }

    /** One aggregated set-piece pattern, structured so DE + unknown-xG survive. */
    static final class SetPieceSummary {
        final String pattern; final int events; final int shots; final double xg;
        final int xgUnknownShots; final int goals;
        SetPieceSummary(String pattern, int events, int shots, double xg,
                int xgUnknownShots, int goals) {
            this.pattern = pattern == null ? "" : pattern; this.events = events;
            this.shots = shots; this.xg = xg; this.xgUnknownShots = xgUnknownShots;
            this.goals = goals;
        }
        String line(boolean german) {
            boolean allUnknown = shots > 0 && xgUnknownShots >= shots;
            String base = german
                    ? pattern + " — " + events + (events == 1 ? " Ereignis, " : " Ereignisse, ")
                            + shots + (shots == 1 ? " Schuss, " : " Schüsse, ")
                            + (allUnknown ? "xG unbekannt" : fmt(xg, true) + " xG")
                            + ", " + goals + (goals == 1 ? " Tor." : " Tore.")
                    : pattern + " — " + events + (events == 1 ? " event, " : " events, ")
                            + shots + (shots == 1 ? " shot, " : " shots, ")
                            + (allUnknown ? "xG unknown" : fmt(xg) + " xG")
                            + ", " + goals + (goals == 1 ? " goal." : " goals.");
            return base + xgCoverageCaveat(shots, xgUnknownShots, german);
        }
    }

    static final class Zone {
        final String lane; final int shots; final double xg; final int goals;
        /** Conceded shots without usable provider xG: excluded, never 0. */
        final int xgUnknownShots;
        Zone(String lane, int shots, double xg, int goals) {
            this(lane, shots, xg, goals, 0);
        }
        Zone(String lane, int shots, double xg, int goals, int xgUnknownShots) {
            this.lane = lane; this.shots = shots; this.xg = xg; this.goals = goals;
            this.xgUnknownShots = xgUnknownShots;
        }
    }

    final String team;
    final int matches;
    final int teamEvents;
    final int opponentEvents;
    /** Sum of each match's latest event minute — an approximation, labelled as such. */
    final int minutesApprox;
    /** Trimmed/sample/under-floor matches excluded from every aggregate. */
    final int trimmedExcluded;
    final List<ShapePoint> shapeIn;
    final List<ShapePoint> shapeOut;
    final int pressures;
    final int opponentPasses;
    final int triggersMet;
    final Map<String, Integer> triggerOutcomes;
    final Map<String, Integer> pressurePrecededBy;
    final String pressureCluster;
    final double pressureClusterShare;
    final int[] progressiveByLane; // left, centre, right
    final String topNetworkEdge;
    final int topNetworkEdgeCount;
    final String directionReading;
    final int shots;
    final double xg;
    final int goals;
    final int centralShots;
    final List<Threat> threats; // ranked by xG, most first
    final List<String> setPieceLines;
    final List<SetPieceSummary> setPieceSummaries;
    final List<Zone> weakZones; // conceded, ranked by xG
    final String defensiveLineReading;
    /** Team shots without usable provider xG (excluded from xg). */
    final int xgUnknownShots;
    final int dirPasses;
    final int dirForward;
    final double lineSum;
    final int lineCount;
    /** Defensive actions recorded for the team, located or not (all matches). */
    final int lineRecorded;
    /** Recorded defensive actions excluded from the line mean: no usable x. */
    final int lineExcluded;
    /** Team shots with a usable y: the central-share denominator. */
    final int centralKnownShots;
    /** Opponent shots recorded, located or not: the weak-zone denominator. */
    final int weakZoneRecordedShots;
    /** Recorded opponent shots excluded from weak zones: no usable y. */
    final int weakZoneExcludedShots;
    final int clusterCol;
    final int clusterRow;

    private OppositionReport(String team, int matches, int teamEvents, int opponentEvents,
            int minutesApprox, int trimmedExcluded, List<ShapePoint> shapeIn,
            List<ShapePoint> shapeOut, int pressures, int opponentPasses, int triggersMet,
            Map<String, Integer> triggerOutcomes, Map<String, Integer> pressurePrecededBy,
            String pressureCluster, double pressureClusterShare, int[] progressiveByLane,
            String topNetworkEdge, int topNetworkEdgeCount, String directionReading,
            int shots, double xg, int goals, int centralShots, List<Threat> threats,
            List<String> setPieceLines, List<SetPieceSummary> setPieceSummaries,
            List<Zone> weakZones, String defensiveLineReading, int xgUnknownShots,
            int dirPasses, int dirForward, double lineSum, int lineCount,
            int clusterCol, int clusterRow, int lineRecorded, int lineExcluded,
            int centralKnownShots, int weakZoneRecordedShots,
            int weakZoneExcludedShots) {
        this.team = team; this.matches = matches; this.teamEvents = teamEvents;
        this.opponentEvents = opponentEvents; this.minutesApprox = minutesApprox;
        this.trimmedExcluded = trimmedExcluded; this.shapeIn = shapeIn;
        this.shapeOut = shapeOut; this.pressures = pressures;
        this.opponentPasses = opponentPasses; this.triggersMet = triggersMet;
        this.triggerOutcomes = triggerOutcomes; this.pressurePrecededBy = pressurePrecededBy;
        this.pressureCluster = pressureCluster; this.pressureClusterShare = pressureClusterShare;
        this.progressiveByLane = progressiveByLane; this.topNetworkEdge = topNetworkEdge;
        this.topNetworkEdgeCount = topNetworkEdgeCount; this.directionReading = directionReading;
        this.shots = shots; this.xg = xg; this.goals = goals; this.centralShots = centralShots;
        this.threats = threats; this.setPieceLines = setPieceLines;
        this.setPieceSummaries = setPieceSummaries; this.weakZones = weakZones;
        this.defensiveLineReading = defensiveLineReading;
        this.xgUnknownShots = xgUnknownShots; this.dirPasses = dirPasses;
        this.dirForward = dirForward; this.lineSum = lineSum; this.lineCount = lineCount;
        this.clusterCol = clusterCol; this.clusterRow = clusterRow;
        this.lineRecorded = Math.max(lineCount, lineRecorded);
        this.lineExcluded = Math.max(0, lineExcluded);
        this.centralKnownShots = Math.max(0, centralKnownShots);
        this.weakZoneRecordedShots = Math.max(0, weakZoneRecordedShots);
        this.weakZoneExcludedShots = Math.max(0, weakZoneExcludedShots);
    }

    /** Teams present in the imported matches, most matches first. */
    static List<String> teamsIn(List<StatsBombStore.Match> matches) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (matches != null) {
            for (StatsBombStore.Match m : matches) {
                if (m == null) continue;
                if (m.homeTeam != null && !m.homeTeam.isEmpty()) bump(counts, m.homeTeam);
                if (m.awayTeam != null && !m.awayTeam.isEmpty()) bump(counts, m.awayTeam);
            }
        }
        List<String> out = new ArrayList<>(counts.keySet());
        Collections.sort(out, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                int c = Integer.compare(counts.get(b), counts.get(a));
                return c != 0 ? c : a.compareTo(b);
            }
        });
        return out;
    }

    static OppositionReport build(List<StatsBombStore.Match> all, String team) {
        String name = team == null ? "" : team;
        List<StatsBombStore.Match> mine = new ArrayList<>();
        if (all != null) {
            for (StatsBombStore.Match m : all) {
                if (m != null && (name.equals(m.homeTeam) || name.equals(m.awayTeam))) mine.add(m);
            }
        }
        int teamEvents = 0, oppEvents = 0, minutes = 0;
        int trimmedExcluded = 0, includedMatches = 0;
        Map<String, double[]> inSums = new LinkedHashMap<>(), outSums = new LinkedHashMap<>();
        int pressures = 0, oppPasses = 0, triggersMet = 0;
        Map<String, Integer> outcomes = new LinkedHashMap<>(), preceded = new LinkedHashMap<>();
        int[] heat = new int[StatsBombStore.HEAT_COLS * StatsBombStore.HEAT_ROWS];
        int heatTotal = 0;
        int[] progLane = new int[3];
        Map<String, Integer> edges = new LinkedHashMap<>();
        int dirPasses = 0, dirForward = 0;
        String busiestLane = "";
        int shots = 0, goals = 0, central = 0, centralKnown = 0, xgUnknown = 0;
        int weakRecorded = 0, weakExcluded = 0;
        double xg = 0.0;
        int[] threatShots = new int[THREAT_IDS.length];
        int[] threatGoals = new int[THREAT_IDS.length];
        int[] threatUnknown = new int[THREAT_IDS.length];
        double[] threatXg = new double[THREAT_IDS.length];
        Map<String, int[]> setPieces = new LinkedHashMap<>(); // pattern -> events, shots, goals, xgUnknown
        Map<String, Double> setPieceXg = new LinkedHashMap<>();
        int[] weakShots = new int[3], weakGoals = new int[3], weakUnknown = new int[3];
        double[] weakXg = new double[3];
        double lineSum = 0.0; int lineCount = 0, lineRecorded = 0, lineExcluded = 0;

        for (StatsBombStore.Match m : mine) {
            List<StatsBombStore.Event> events = m.events == null
                    ? Collections.<StatsBombStore.Event>emptyList() : m.events;
            if (m.sample || m.truncated || events.size() < MatchEngine.MIN_EVENTS_FULL) {
                trimmedExcluded++;
                continue;
            }
            includedMatches++;
            int maxMinute = 0;
            for (StatsBombStore.Event e : events) {
                if (e == null) continue;
                if (e.minute > maxMinute) maxMinute = e.minute;
                if (name.equals(e.team)) {
                    teamEvents++;
                    if (e.hasLocation() && e.player != null && !e.player.isEmpty()) {
                        if (isInPossession(e.type)) addPoint(inSums, e);
                        if (isOutOfPossession(e.type)) addPoint(outSums, e);
                    }
                    if ("Shot".equals(e.type)) {
                        shots++;
                        boolean usable = StatsBombAnalysis.usableXg(e);
                        double sx = usable ? e.xg.doubleValue() : 0.0;
                        xg += sx;
                        if (!usable) xgUnknown++;
                        if (StatsBombStore.isGoal(e)) goals++;
                        if (usableY(e)) {
                            centralKnown++;
                            if (Math.abs(40.0 - e.y) <= 12.0) central++;
                        }
                        int t = threatIndex(e.playPattern);
                        threatShots[t]++; threatXg[t] += sx;
                        if (!usable) threatUnknown[t]++;
                        if (StatsBombStore.isGoal(e)) threatGoals[t]++;
                    }
                } else if (e.team != null && !e.team.isEmpty()) {
                    oppEvents++;
                    if ("Pass".equals(e.type)) oppPasses++;
                    if ("Shot".equals(e.type)) {
                        weakRecorded++;
                        if (!usableY(e)) {
                            weakExcluded++;
                        } else {
                            int lane = laneIndex(e.y);
                            weakShots[lane]++;
                            if (StatsBombAnalysis.usableXg(e)) {
                                weakXg[lane] += e.xg.doubleValue();
                            } else {
                                weakUnknown[lane]++;
                            }
                            if (StatsBombStore.isGoal(e)) weakGoals[lane]++;
                        }
                    }
                }
            }
            minutes += maxMinute;

            // Reused metrics, per match, then summed.
            pressures += StatsBombAnalysis.pressures(events, name).size();
            List<StatsBombAnalysis.PressingTrigger> triggers =
                    StatsBombAnalysis.pressingTriggers(events, name);
            triggersMet += triggers.size();
            for (StatsBombAnalysis.PressingTrigger t : triggers) bump(outcomes, t.outcome);
            List<StatsBombStore.Event> ordered = StatsBombAnalysis.ordered(events);
            for (int i = 0; i < ordered.size(); i++) {
                StatsBombStore.Event e = ordered.get(i);
                if (!"Pressure".equals(e.type) || !name.equals(e.team) || i == 0) continue;
                String prev = ordered.get(i - 1).type;
                if (prev != null && !prev.isEmpty()) bump(preceded, prev);
            }
            for (StatsBombStore.HeatCell c : StatsBombAnalysis.pressingHeat(events, name)) {
                heat[c.row * StatsBombStore.HEAT_COLS + c.col] += c.count;
                heatTotal += c.count;
            }
            for (StatsBombStore.MapPoint p : StatsBombAnalysis.progressivePasses(events, name)) {
                progLane[laneIndex(p.y)]++;
            }
            StatsBombAnalysis.PassNetwork network = StatsBombAnalysis.passNetwork(events, name);
            for (StatsBombAnalysis.NetworkEdge edge : network.edges) {
                String key = edge.from + " -> " + edge.to;
                edges.put(key, (edges.containsKey(key) ? edges.get(key) : 0) + edge.count);
            }
            StatsBombAnalysis.DirectionSplit split =
                    StatsBombAnalysis.passDirectionAndLanes(events, name);
            dirPasses += split.total();
            for (StatsBombAnalysis.DirectionCount d : split.byDirection) {
                if ("forward".equals(d.direction)) dirForward += d.passes;
            }
            StatsBombAnalysis.LineHeight line = StatsBombAnalysis.defensiveLineHeight(events, name);
            lineSum += line.meanX * line.count;
            lineCount += line.count;
            lineRecorded += line.recorded;
            lineExcluded += line.excluded;
            for (StatsBombAnalysis.SetPieceGroup g : StatsBombAnalysis.setPieceGroups(events, name)) {
                int[] agg = setPieces.get(g.pattern);
                if (agg == null) { agg = new int[4]; setPieces.put(g.pattern, agg); }
                agg[0] += g.events; agg[1] += g.shots; agg[2] += g.goals;
                agg[3] += g.xgUnknownShots;
                setPieceXg.put(g.pattern,
                        (setPieceXg.containsKey(g.pattern) ? setPieceXg.get(g.pattern) : 0.0) + g.xg);
            }
        }

        int bestCell = -1;
        for (int i = 0; i < heat.length; i++) {
            if (heat[i] > 0 && (bestCell < 0 || heat[i] > heat[bestCell])) bestCell = i;
        }
        int clusterCol = bestCell < 0 ? -1 : bestCell % StatsBombStore.HEAT_COLS;
        int clusterRow = bestCell < 0 ? -1 : bestCell / StatsBombStore.HEAT_COLS;
        String cluster = bestCell < 0 ? "" : cellLabel(clusterCol, clusterRow);
        double clusterShare = bestCell < 0 || heatTotal == 0 ? 0.0
                : (double) heat[bestCell] / heatTotal;

        String topEdge = ""; int topEdgeCount = 0;
        for (Map.Entry<String, Integer> e : edges.entrySet()) {
            if (e.getValue() > topEdgeCount) { topEdgeCount = e.getValue(); topEdge = e.getKey(); }
        }
        int busiest = 0;
        for (int i = 1; i < 3; i++) if (progLane[i] > progLane[busiest]) busiest = i;
        busiestLane = LANES[busiest];
        String direction = dirPasses == 0
                ? name + " made no located passes in this sample."
                : name + " progressed most through the " + busiestLane + " lane ("
                        + progLane[busiest] + " of " + (progLane[0] + progLane[1] + progLane[2])
                        + " progressive passes, 10+ yards toward goal); " + dirForward + " of "
                        + dirPasses + " located passes went forward.";

        List<Threat> threats = new ArrayList<>();
        for (int i = 0; i < THREAT_IDS.length; i++) {
            threats.add(new Threat(THREAT_IDS[i], THREAT_LABELS[i],
                    threatShots[i], threatXg[i], threatGoals[i], threatUnknown[i]));
        }
        Collections.sort(threats, new Comparator<Threat>() {
            @Override public int compare(Threat a, Threat b) {
                int c = Double.compare(b.xg, a.xg);
                return c != 0 ? c : Integer.compare(b.shots, a.shots);
            }
        });
        List<Zone> weak = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            weak.add(new Zone(LANES[i], weakShots[i], weakXg[i], weakGoals[i], weakUnknown[i]));
        }
        Collections.sort(weak, new Comparator<Zone>() {
            @Override public int compare(Zone a, Zone b) {
                int c = Double.compare(b.xg, a.xg);
                return c != 0 ? c : Integer.compare(b.shots, a.shots);
            }
        });
        List<SetPieceSummary> spSummaries = new ArrayList<>();
        for (Map.Entry<String, int[]> e : setPieces.entrySet()) {
            int[] a = e.getValue();
            spSummaries.add(new SetPieceSummary(e.getKey(), a[0], a[1],
                    setPieceXg.get(e.getKey()), a[3], a[2]));
        }
        List<String> spLines = new ArrayList<>();
        for (SetPieceSummary s : spSummaries) spLines.add(s.line(false));
        String lineReading = (lineCount < 5
                ? "Only " + lineCount + " defensive actions"
                        + (lineExcluded > 0 ? " with a usable x" : "")
                        + " in this sample — too few to read a line from."
                : name + "'s defensive actions averaged "
                        + Math.round(lineSum / lineCount) + " yards from their own goal (n="
                        + lineCount + ", event-derived).")
                + lineCoverageCaveat(lineCount, lineRecorded, lineExcluded, false);

        return new OppositionReport(name, includedMatches, teamEvents, oppEvents, minutes,
                trimmedExcluded,
                shape(inSums), shape(outSums), pressures, oppPasses, triggersMet, outcomes,
                preceded, cluster, clusterShare, progLane, topEdge, topEdgeCount, direction,
                shots, xg, goals, central, threats, spLines, spSummaries, weak, lineReading,
                xgUnknown, dirPasses, dirForward, lineSum, lineCount, clusterCol, clusterRow,
                lineRecorded, lineExcluded, centralKnown, weakRecorded, weakExcluded);
    }

    // ---- readings ----

    String sampleLine() { return sampleLine(false); }

    String sampleLine(boolean german) {
        return german
                ? team + " — " + matches + (matches == 1 ? " Spiel" : " Spiele") + ", "
                        + teamEvents + " Team-Ereignisse, " + opponentEvents
                        + " Gegner-Ereignisse, ~" + minutesApprox
                        + " Minuten (Summe der letzten Ereignisminute je Spiel)."
                : team + " — " + matches + (matches == 1 ? " match" : " matches") + ", "
                        + teamEvents + " team events, " + opponentEvents + " opponent events, ~"
                        + minutesApprox + " minutes (sum of each match's latest event minute).";
    }

    List<String> setPieceLines(boolean german) {
        List<String> out = new ArrayList<>();
        for (SetPieceSummary s : setPieceSummaries) out.add(s.line(german));
        return out;
    }

    String directionReading(boolean german) {
        if (!german) return directionReading;
        if (dirPasses == 0) return team + " machte in dieser Stichprobe keine verorteten Pässe.";
        int busiest = 0;
        for (int i = 1; i < 3; i++) {
            if (progressiveByLane[i] > progressiveByLane[busiest]) busiest = i;
        }
        String lane = busiest == 0 ? "linke" : busiest == 1 ? "mittlere" : "rechte";
        return team + " progressierte am meisten durch die " + lane + " Spur ("
                + progressiveByLane[busiest] + " von "
                + (progressiveByLane[0] + progressiveByLane[1] + progressiveByLane[2])
                + " progressiven Pässen, 10+ Yards Richtung Tor); " + dirForward + " von "
                + dirPasses + " verorteten Pässen gingen vorwärts.";
    }

    /**
     * Line-mean coverage: recorded defensive actions without a usable x
     * are excluded and counted here, never assigned a place. Empty when
     * coverage is full, so full-coverage wording is unchanged.
     */
    static String lineCoverageCaveat(int count, int recorded, int excluded,
            boolean german) {
        if (excluded <= 0) return "";
        return german
                ? " Die Zahlen decken " + count + " von " + recorded
                        + " aufgezeichneten Defensivaktionen ab; " + excluded
                        + " ohne nutzbares x ausgeschlossen, nie einem Ort zugeordnet."
                : " Figures cover " + count + " of " + recorded
                        + " recorded defensive actions; " + excluded
                        + " without a usable x were excluded, never assigned a place.";
    }

    String lineCoverageCaveat(boolean german) {
        return lineCoverageCaveat(lineCount, lineRecorded, lineExcluded, german);
    }

    /** Weak-zone coverage, same discipline for opponent shots without a usable y. */
    String weakZoneCoverageCaveat(boolean german) {
        if (weakZoneExcludedShots <= 0) return "";
        int covered = weakZoneRecordedShots - weakZoneExcludedShots;
        return german
                ? " Die Spurwerte decken " + covered + " von " + weakZoneRecordedShots
                        + " aufgezeichneten Gegnerschüssen ab; "
                        + weakZoneExcludedShots
                        + " ohne nutzbares y ausgeschlossen, nie einer Spur zugeordnet."
                : " Lane figures cover " + covered + " of " + weakZoneRecordedShots
                        + " recorded opponent shots; " + weakZoneExcludedShots
                        + " without a usable y were excluded, never assigned a lane.";
    }

    String defensiveLineReading(boolean german) {
        if (!german) return defensiveLineReading;
        if (lineCount < 5) {
            return "Nur " + lineCount + " Defensivaktionen"
                    + (lineExcluded > 0 ? " mit nutzbarem x" : "")
                    + " in dieser Stichprobe — zu wenige, um daraus eine Linie zu lesen."
                    + lineCoverageCaveat(true);
        }
        return "Die Defensivaktionen von " + team + " lagen im Mittel "
                + Math.round(lineSum / lineCount) + " Yards vor dem eigenen Tor (n="
                + lineCount + ", aus Ereignissen abgeleitet)."
                + lineCoverageCaveat(true);
    }

    /** Excluded trimmed samples, named with the route that replaces them. */
    String trimmedExcludedLine(boolean german) {
        if (trimmedExcluded == 0) return "";
        return german
                ? trimmedExcluded + " gekürzte Stichprobe(n) ausgeschlossen (Stichprobe, "
                        + "abgeschnitten oder unter " + MatchEngine.MIN_EVENTS_FULL
                        + " Ereignissen): ihre Zählungen sind die der Stichprobe, nicht des "
                        + "Spiels — kein Aggregat und keine Spielzahl mittelt sie ein. "
                        + "Nächster Schritt: die vollen Spieldateien in Match Study "
                        + "importieren, dann den Bericht erneut lesen."
                : trimmedExcluded + " trimmed sample(s) excluded (sample, truncated or under "
                        + MatchEngine.MIN_EVENTS_FULL + " events): their counts are the "
                        + "sample's, not the match's — no aggregate and no match count "
                        + "averages them in. Next: import the full match files in Match "
                        + "Study, then re-read the report.";
    }

    String thinWarning() { return thinWarning(false); }

    String thinWarning(boolean german) {
        if (matches == 0) {
            if (german) {
                return trimmedExcluded == 0
                        ? "Keine importierten Spiele für " + team + " — nichts zu berichten."
                        : "Keine Spiele mit voller Abdeckung für " + team
                                + " — noch nichts zu berichten. " + trimmedExcludedLine(true);
            }
            return trimmedExcluded == 0
                    ? "No imported matches for " + team + " — nothing to report."
                    : "No full-coverage matches for " + team + " — nothing to report yet. "
                            + trimmedExcludedLine(false);
        }
        StringBuilder w = new StringBuilder();
        if (matches < THIN_MATCHES) {
            if (german) {
                w.append("Kleine Stichprobe: ").append(matches)
                        .append(matches == 1 ? " Spiel" : " Spiele")
                        .append(" — ein Spiel kann jeden Anteil unten drehen. "
                                + "Als Frage lesen, nicht als Urteil. ");
            } else {
                w.append("Thin sample: ").append(matches)
                        .append(matches == 1 ? " match" : " matches")
                        .append(" — one game can swing every share below. Treat this as a question, not a verdict. ");
            }
        }
        if (trimmedExcluded > 0) w.append(trimmedExcludedLine(german)).append(' ');
        if (shots < 10) {
            w.append(german
                    ? "Nur " + shots + " Schüsse — Chancenanteile sind instabil. "
                    : "Only " + shots + " shots — chance shares are unsteady. ");
        }
        return w.toString().trim();
    }

    /** Pressures per 100 opponent passes; -1 when there is nothing to divide by. */
    double pressuresPer100OppPasses() {
        return opponentPasses == 0 ? -1.0 : 100.0 * pressures / opponentPasses;
    }

    /** Reading band for the draft grade. Bands are this report's, not a benchmark. */
    String pressingBand() {
        double p = pressuresPer100OppPasses();
        if (p < 0) return "unknown";
        if (p < 10.0) return "low";
        if (p <= 20.0) return "medium";
        return "high";
    }

    String pressingLine() { return pressingLine(false); }

    String pressingLine(boolean german) {
        double p = pressuresPer100OppPasses();
        if (german) {
            String band = "low".equals(pressingBand()) ? "niedrige"
                    : "medium".equals(pressingBand()) ? "mittlere"
                    : "high".equals(pressingBand()) ? "hohe" : pressingBand();
            String rate = p < 0 ? "keine Gegnerpässe aufgezeichnet, daher keine Rate"
                    : fmt1(p, true) + " Pressings je 100 Gegnerpässe (" + pressures
                            + " Pressings, " + opponentPasses + " Gegnerpässe) — eine "
                            + band + " Lesart auf den Bändern dieses Berichts "
                            + "(niedrig <10, mittel 10–20, hoch >20; Bänder, kein "
                            + "Liga-Maßstab)";
            String cluster = pressureCluster.isEmpty()
                    ? "keine verorteten Pressings zum Clustern"
                    : "Pressings clustern am stärksten: " + cellLabel(clusterCol, clusterRow, true)
                            + " (" + pct(pressureClusterShare) + " der verorteten Pressings)";
            return team + ": " + rate + "; " + cluster + "; " + triggersMet
                    + " Pressings erreichten den Ball innerhalb von 3s/10yd "
                    + "(abgeleitete Trigger-Regel)"
                    + (triggerOutcomes.isEmpty() ? "."
                            : ": " + mapLine(triggerOutcomes, true) + ".")
                    + (pressurePrecededBy.isEmpty() ? ""
                            : " Pressings folgten am häufigsten auf: "
                                    + topLine(pressurePrecededBy, true) + ".");
        }
        String rate = p < 0 ? "no opponent passes recorded, so no rate"
                : fmt1(p) + " pressures per 100 opponent passes (" + pressures + " pressures, "
                        + opponentPasses + " opponent passes) — a " + pressingBand()
                        + " reading on this report's bands (low <10, medium 10–20, high >20; "
                        + "bands, not a league benchmark)";
        String cluster = pressureCluster.isEmpty() ? "no located pressures to cluster"
                : "pressures cluster most in the " + pressureCluster + " (" + pct(pressureClusterShare)
                        + " of located pressures)";
        return team + ": " + rate + "; " + cluster + "; " + triggersMet
                + " presses met the ball within 3s/10yd (derived trigger rule)"
                + (triggerOutcomes.isEmpty() ? "." : ": " + mapLine(triggerOutcomes) + ".")
                + (pressurePrecededBy.isEmpty() ? ""
                        : " Pressures most often followed: " + topLine(pressurePrecededBy) + ".");
    }

    String chanceLine() { return chanceLine(false); }

    String chanceLine(boolean german) {
        if (shots == 0) {
            return german ? team + " hatte in dieser Stichprobe keine Schüsse."
                    : team + " had no shots in this sample.";
        }
        boolean allUnknown = xgUnknownShots >= shots;
        int known = shots - xgUnknownShots;
        String base;
        if (german) {
            base = team + " erzeugte "
                    + (allUnknown ? "xG unbekannt" : fmt(xg, true) + " xG")
                    + " aus " + shots + " Schüssen"
                    + (allUnknown ? "" : " (" + fmt(xg / known, true)
                            + " xG je Schuss mit nutzbarem Provider-xG)")
                    + ", erzielte " + goals + " Tore; " + centralShots + " von "
                    + centralKnownShots
                    + (centralKnownShots < shots
                            ? " Schüssen mit nutzbarem y waren zentral (|y-40| <= 12); "
                                    + (shots - centralKnownShots)
                                    + " Schuss/Schüsse ohne nutzbares y ausgeschlossen, "
                                    + "nie als nicht zentral gezählt."
                            : " Schüssen waren zentral (|y-40| <= 12).");
        } else {
            base = team + " created " + (allUnknown ? "xG unknown" : fmt(xg) + " xG")
                    + " from " + shots + " shots"
                    + (allUnknown ? "" : " (" + fmt(xg / known)
                            + (xgUnknownShots > 0 ? " xG per shot with usable provider xG"
                                    : " xG per shot") + ")")
                    + ", scored " + goals + "; " + centralShots
                    + " of " + centralKnownShots
                    + (centralKnownShots < shots
                            ? " shots with a usable y were central (|y-40| <= 12); "
                                    + (shots - centralKnownShots)
                                    + " shot(s) without a usable y were excluded, "
                                    + "never counted as non-central."
                            : " shots were central (|y-40| <= 12).");
        }
        return base + xgCoverageCaveat(shots, xgUnknownShots, german);
    }

    String weakLine() { return weakLine(false); }

    String weakLine(boolean german) {
        Zone z = weakZones.get(0);
        boolean allUnknown = z.shots > 0 && z.xgUnknownShots >= z.shots;
        int totalShots = 0, totalUnknown = 0;
        for (Zone w : weakZones) { totalShots += w.shots; totalUnknown += w.xgUnknownShots; }
        String base;
        if (totalShots == 0) {
            // No opponent shot carries a usable y: there is no weak lane
            // to read, and a 0.00 xG lane would be a fake number.
            base = german
                    ? "Keine Gegnerschüsse mit nutzbarem y in dieser Stichprobe — "
                            + "keine Schwachspur kann gelesen werden."
                    : "No opponent shots with a usable y in this sample — "
                            + "no weak lane can be read.";
        } else {
            base = german
                    ? "Gegner erzeugten das meiste xG mit Schüssen aus der Spur "
                            + laneLabel(z.lane, true) + " (ihr Angriffsrahmen): "
                            + (allUnknown ? "xG unbekannt" : fmt(z.xg, true) + " xG")
                            + " aus " + z.shots + " Schüssen, " + z.goals
                            + (z.goals == 1 ? " Tor" : " Tore") + ". Alle Spuren: "
                            + zoneList(true) + "."
                    : "Opponents created most xG shooting from the " + z.lane
                            + " lane (their attacking "
                            + "frame): " + (allUnknown ? "xG unknown" : fmt(z.xg) + " xG")
                            + " from " + z.shots + " shots, " + z.goals
                            + (z.goals == 1 ? " goal" : " goals") + ". All lanes: "
                            + zoneList() + ".";
        }
        return base + xgCoverageCaveat(totalShots, totalUnknown, german)
                + weakZoneCoverageCaveat(german);
    }

    String zoneList() { return zoneList(false); }

    String zoneList(boolean german) {
        StringBuilder sb = new StringBuilder();
        for (Zone z : weakZones) {
            if (sb.length() > 0) sb.append("; ");
            boolean allUnknown = z.shots > 0 && z.xgUnknownShots >= z.shots;
            sb.append(laneLabel(z.lane, german)).append(' ')
                    .append(allUnknown ? (german ? "xG unbekannt" : "xG unknown")
                            : fmt(z.xg, german) + " xG")
                    .append('/').append(z.shots).append(german ? " Schüsse" : " shots");
        }
        return sb.toString();
    }

    String topBuildUpLane() {
        int busiest = 0;
        for (int i = 1; i < 3; i++) {
            if (progressiveByLane[i] > progressiveByLane[busiest]) busiest = i;
        }
        return progressiveByLane[busiest] == 0 ? "" : LANES[busiest];
    }

    // ---- three-stage progression (guided -> try on my own -> feedback) ----

    static final int STAGE_GUIDED = 1;
    static final int STAGE_OWN = 2;

    /**
     * Scaffolding fades with competency evidence: a learner with no passed
     * opposition scout on record starts GUIDED (worked example, prompts, hints);
     * one passed scout moves the same task type to TRY ON MY OWN (no scaffolding,
     * weak zone drafted up front too). Feedback (stage 3) follows either draft.
     * A new task type starts guided again — this count is opposition-only.
     */
    static int stageFor(int passedOppositionScouts) {
        return passedOppositionScouts >= 1 ? STAGE_OWN : STAGE_GUIDED;
    }

    static String stageLabel(int stage) { return stageLabel(stage, false); }

    static String stageLabel(int stage, boolean german) {
        if (german) {
            return stage == STAGE_OWN
                    ? "Stufe 2 · Allein versuchen — Gerüst entfernt"
                    : "Stufe 1 · Geführt — Beispiel, Impulse und Hinweise";
        }
        return stage == STAGE_OWN
                ? "Stage 2 · Try on my own — scaffolding removed"
                : "Stage 1 · Guided — worked example, prompts and hints";
    }

    /** Guided scouting questions shown only in stage 1. */
    static final String[] GUIDED_QUESTIONS = {
            "Where do their shots come from — open play, counters, or dead balls?",
            "When they lose it, how quickly does a pressure event follow?",
            "Which lane carries their progressive passes toward goal?",
            "Hint: rank by xG, not by shot count — one big chance outweighs three hopeful ones."};

    static final String[] GUIDED_QUESTIONS_DE = {
            "Woher kommen ihre Schüsse — offenes Spiel, Konter oder ruhende Bälle?",
            "Wie schnell folgt ein Pressing, wenn sie den Ball verlieren?",
            "Welche Spur trägt ihre progressiven Pässe Richtung Tor?",
            "Hinweis: nach xG reihen, nicht nach Schusszahl — eine große Chance "
                    + "wiegt drei hoffnungsvolle auf."};

    // ---- guided grading ----

    /** The learner's draft, made before the report is revealed. */
    static final class Draft {
        final List<String> threatIds; final String pressingBand; final String buildUpLane;
        Draft(List<String> threatIds, String pressingBand, String buildUpLane) {
            this.threatIds = threatIds == null ? Collections.<String>emptyList()
                    : new ArrayList<>(threatIds);
            this.pressingBand = pressingBand == null ? "" : pressingBand;
            this.buildUpLane = buildUpLane == null ? "" : buildUpLane;
        }
    }

    static final class Grade {
        final List<String> lines; final int score; final int max;
        Grade(List<String> lines, int score, int max) {
            this.lines = lines; this.score = score; this.max = max;
        }
        boolean passed() { return max > 0 && score * 2 >= max; }
    }

    /**
     * Grades the draft threat-by-threat against the data. A picked threat scores
     * when it is in the data's top three by xG; pressing and build-up picks score
     * against the measured band/lane. Every line shows the number behind it, and
     * a miss names what the data actually ranked — the gap is the lesson.
     */
    Grade grade(Draft draft) { return grade(draft, false); }

    Grade grade(Draft draft, boolean german) {
        List<String> lines = new ArrayList<>();
        int score = 0, max = 0;
        List<String> top3 = new ArrayList<>();
        for (int i = 0; i < Math.min(3, threats.size()); i++) top3.add(threats.get(i).id);
        for (String pick : draft.threatIds) {
            max++;
            Threat actual = threatById(pick);
            if (top3.contains(pick)) {
                score++;
                lines.add((german ? "Bedrohung gelesen ✓ " : "Threat read ✓ ")
                        + actual.line(team, german));
            } else if (german) {
                lines.add("Bedrohung verfehlt ✗ gewählt: " + threatLabel(actual.id, true)
                        + " (" + fmt(actual.xg, true) + " xG, " + actual.shots
                        + " Schüsse) — die Daten reihen "
                        + threatLabel(threats.get(0).id, true) + " zuerst ("
                        + fmt(threats.get(0).xg, true) + " xG), dann "
                        + threatLabel(threats.get(1).id, true) + " ("
                        + fmt(threats.get(1).xg, true) + " xG), dann "
                        + threatLabel(threats.get(2).id, true) + " ("
                        + fmt(threats.get(2).xg, true) + " xG).");
            } else {
                lines.add("Threat missed ✗ you picked " + actual.label + " (" + fmt(actual.xg)
                        + " xG, " + actual.shots + " shots) — the data ranks "
                        + threats.get(0).label + " first (" + fmt(threats.get(0).xg) + " xG), then "
                        + threats.get(1).label + " (" + fmt(threats.get(1).xg) + " xG), then "
                        + threats.get(2).label + " (" + fmt(threats.get(2).xg) + " xG).");
            }
        }
        max++;
        if (pressingBand().equals(draft.pressingBand)) {
            score++;
            lines.add((german ? "Pressing gelesen ✓ " : "Pressing read ✓ ")
                    + pressingLine(german));
        } else {
            lines.add(german
                    ? "Pressing verfehlt ✗ erwartet: " + draft.pressingBand
                            + "; gemessen: " + pressingLine(true)
                    : "Pressing missed ✗ you expected " + draft.pressingBand + "; measured: "
                            + pressingLine());
        }
        max++;
        String lane = topBuildUpLane();
        if (!lane.isEmpty() && lane.equals(draft.buildUpLane)) {
            score++;
            lines.add((german ? "Aufbau gelesen ✓ " : "Build-up read ✓ ")
                    + directionReading(german));
        } else {
            lines.add(german
                    ? "Aufbau verfehlt ✗ erwartet: Spur " + laneLabel(draft.buildUpLane, true)
                            + "; gemessen: " + directionReading(true)
                    : "Build-up missed ✗ you expected the " + draft.buildUpLane
                            + " lane; measured: " + directionReading);
        }
        String warn = thinWarning(german);
        if (!warn.isEmpty()) {
            lines.add((german ? "Stichproben-Warnung: " : "Sample warning: ") + warn);
        }
        return new Grade(lines, score, max);
    }

    /** Second mission: pick the lane to attack; the conceded-xG ranking checks it. */
    Grade gradeWeakZone(String lanePick) { return gradeWeakZone(lanePick, false); }

    Grade gradeWeakZone(String lanePick, boolean german) {
        List<String> lines = new ArrayList<>();
        Zone top = weakZones.get(0);
        boolean hit = top.lane.equals(lanePick);
        if (german) {
            lines.add((hit ? "Schwachzone gelesen ✓ "
                    : "Schwachzone verfehlt ✗ gewählt: Spur " + laneLabel(lanePick, true)
                            + ". ") + weakLine(true));
            if (!hit && weakZones.size() > 1 && weakZones.get(1).lane.equals(lanePick)) {
                lines.add("Knapp: deine Spur liegt auf Platz zwei — prüfe den xG-Abstand, "
                        + "bevor du sie falsch nennst.");
            }
        } else {
            lines.add((hit ? "Weak-zone read ✓ " : "Weak-zone missed ✗ you picked the " + lanePick
                    + " lane. ") + weakLine());
            if (!hit && weakZones.size() > 1 && weakZones.get(1).lane.equals(lanePick)) {
                lines.add("Close: your lane ranks second — check the xG gap before calling it wrong.");
            }
        }
        return new Grade(lines, hit ? 1 : 0, 1);
    }

    Threat threatById(String id) {
        for (Threat t : threats) if (t.id.equals(id)) return t;
        return new Threat(id == null ? "" : id, id == null ? "" : id, 0, 0.0, 0);
    }

    // ---- export ----

    String toText() { return toText(false); }

    String toText(boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Gegnerbericht — " : "Opposition report — ").append(team)
                .append("\n").append(sampleLine(german)).append('\n');
        String warn = thinWarning(german);
        if (!warn.isEmpty()) sb.append(german ? "WARNUNG: " : "WARNING: ").append(warn).append('\n');
        if (german) {
            sb.append("\nForm (aus Ereignissen abgeleitete Durchschnittsorte, Spieler mit "
                    + "den meisten Ereignissen; kein Tracking, keine Formation)"
                    + "\nIn Ballbesitz: ").append(shapeLine(shapeIn, true))
                    .append("\nGegen den Ball: ").append(shapeLine(shapeOut, true))
                    .append("\n").append(defensiveLineReading(true)).append('\n');
            sb.append("\nPressing\n").append(pressingLine(true)).append('\n');
            sb.append("\nAufbauwege\n").append(directionReading(true));
            if (!topNetworkEdge.isEmpty()) {
                sb.append(" Meistgenutzte Passverbindung (aus Annahmen abgeleitet, "
                        + "eine Untergrenze): ")
                        .append(topNetworkEdge).append(" x").append(topNetworkEdgeCount).append('.');
            }
            sb.append("\n\nChancenerzeugung\n").append(chanceLine(true)).append('\n');
            for (Threat t : threats) sb.append("- ").append(t.line(team, true)).append('\n');
            sb.append("\nRuhende Bälle\n");
            if (setPieceSummaries.isEmpty()) {
                sb.append("Keine Ereignisse außerhalb des offenen Spiels in dieser Stichprobe.\n");
            }
            for (String l : setPieceLines(true)) sb.append("- ").append(l).append('\n');
            sb.append("\nSchwachzonen (wo Gegner xG erzeugen)\n").append(weakLine(true)).append('\n');
            sb.append('\n').append(LICENCE_LINE_DE).append('\n');
            return sb.toString();
        }
        sb.append("\nShape (event-derived average locations, most-event players; not tracking, "
                + "not a formation)\nIn possession: ").append(shapeLine(shapeIn))
                .append("\nOut of possession: ").append(shapeLine(shapeOut))
                .append("\n").append(defensiveLineReading).append('\n');
        sb.append("\nPressing\n").append(pressingLine()).append('\n');
        sb.append("\nBuild-up routes\n").append(directionReading);
        if (!topNetworkEdge.isEmpty()) {
            sb.append(" Most-used pass link (receipt-derived, a lower bound): ")
                    .append(topNetworkEdge).append(" x").append(topNetworkEdgeCount).append('.');
        }
        sb.append("\n\nChance creation\n").append(chanceLine()).append('\n');
        for (Threat t : threats) sb.append("- ").append(t.line(team)).append('\n');
        sb.append("\nSet pieces\n");
        if (setPieceLines.isEmpty()) sb.append("No non-regular-play events in this sample.\n");
        for (String l : setPieceLines) sb.append("- ").append(l).append('\n');
        sb.append("\nWeak zones (where opponents create xG)\n").append(weakLine()).append('\n');
        sb.append('\n').append(LICENCE_LINE).append('\n');
        return sb.toString();
    }

    /** Clean standalone HTML page with inline SVG pitch diagrams; shareable as text. */
    String toHtml() { return toHtml(false); }

    String toHtml(boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><html><head><meta charset=\"utf-8\"><title>")
                .append(german ? "Gegnerbericht — " : "Opposition report — ")
                .append(esc(team)).append("</title><style>body{font-family:sans-serif;max-width:760px;"
                + "margin:24px auto;padding:0 16px;line-height:1.45}svg{width:100%;height:auto;"
                + "background:#17351f;border-radius:8px}.warn{color:#8a5a00}</style></head><body>");
        sb.append(german ? "<h1>Gegnerbericht — " : "<h1>Opposition report — ")
                .append(esc(team)).append("</h1><p>")
                .append(esc(sampleLine(german))).append("</p>");
        String warn = thinWarning(german);
        if (!warn.isEmpty()) {
            sb.append("<p class=\"warn\">").append(german ? "Warnung: " : "Warning: ")
                    .append(esc(warn)).append("</p>");
        }
        sb.append(german ? "<h2>Form — aus Ereignissen abgeleitet, kein Tracking</h2>"
                        : "<h2>Shape — event-derived, not tracking</h2>")
                .append(svgShape(german ? "In Ballbesitz" : "In possession", shapeIn, german))
                .append(svgShape(german ? "Gegen den Ball" : "Out of possession", shapeOut, german))
                .append("<p>").append(esc(defensiveLineReading(german))).append("</p>");
        sb.append("<h2>Pressing</h2><p>").append(esc(pressingLine(german))).append("</p>");
        sb.append(german ? "<h2>Aufbauwege</h2>" : "<h2>Build-up routes</h2>")
                .append(svgRoutes(german))
                .append("<p>").append(esc(directionReading(german))).append("</p>");
        sb.append(german ? "<h2>Chancenerzeugung</h2><p>" : "<h2>Chance creation</h2><p>")
                .append(esc(chanceLine(german))).append("</p><ul>");
        for (Threat t : threats) sb.append("<li>").append(esc(t.line(team, german))).append("</li>");
        sb.append(german ? "</ul><h2>Ruhende Bälle</h2><ul>" : "</ul><h2>Set pieces</h2><ul>");
        if (setPieceSummaries.isEmpty()) {
            sb.append(german
                    ? "<li>Keine Ereignisse außerhalb des offenen Spiels in dieser Stichprobe.</li>"
                    : "<li>No non-regular-play events in this sample.</li>");
        }
        for (String l : setPieceLines(german)) {
            sb.append("<li>").append(esc(l)).append("</li>");
        }
        sb.append(german ? "</ul><h2>Schwachzonen</h2>" : "</ul><h2>Weak zones</h2>")
                .append(svgWeak(german))
                .append("<p>").append(esc(weakLine(german))).append("</p>");
        sb.append("<p><small>").append(esc(german ? LICENCE_LINE_DE : LICENCE_LINE))
                .append("</small></p></body></html>");
        return sb.toString();
    }

    private String svgShape(String title, List<ShapePoint> points, boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append("<p>").append(esc(title))
                .append(german ? " (durchschnittliche Ereignisorte)" : " (average event locations)")
                .append("</p>")
                .append("<svg viewBox=\"0 0 120 80\">").append(pitchLines());
        for (ShapePoint p : points) {
            sb.append("<circle cx=\"").append(fmt1(p.x)).append("\" cy=\"").append(fmt1(p.y))
                    .append("\" r=\"2.2\" fill=\"" + TrequoTokens.GOLD_HEX + "\"/><text x=\"").append(fmt1(p.x))
                    .append("\" y=\"").append(fmt1(p.y - 3))
                    .append("\" font-size=\"3\" fill=\"#fff\" text-anchor=\"middle\">")
                    .append(esc(shortName(p.player))).append(" (").append(p.events).append(")</text>");
        }
        return sb.append("</svg>").toString();
    }

    private String svgRoutes(boolean german) {
        int total = Math.max(1, progressiveByLane[0] + progressiveByLane[1] + progressiveByLane[2]);
        StringBuilder sb = new StringBuilder("<svg viewBox=\"0 0 120 80\">").append(pitchLines());
        double[] ys = {13.3, 40.0, 66.7};
        for (int i = 0; i < 3; i++) {
            double w = 1.0 + 5.0 * progressiveByLane[i] / total;
            sb.append("<line x1=\"20\" y1=\"").append(ys[i]).append("\" x2=\"100\" y2=\"")
                    .append(ys[i]).append("\" stroke=\"" + TrequoTokens.GOLD_HEX + "\" stroke-width=\"").append(fmt1(w))
                    .append("\"/><text x=\"60\" y=\"").append(ys[i] - 2)
                    .append("\" font-size=\"4\" fill=\"#fff\" text-anchor=\"middle\">")
                    .append(laneLabel(LANES[i], german)).append(' ').append(progressiveByLane[i])
                    .append(german ? " progressiv</text>" : " progressive</text>");
        }
        return sb.append("</svg>").toString();
    }

    private String svgWeak(boolean german) {
        double max = Math.max(0.01, weakZones.get(0).xg);
        StringBuilder sb = new StringBuilder("<svg viewBox=\"0 0 120 80\">").append(pitchLines());
        for (Zone z : weakZones) {
            double y0 = "left".equals(z.lane) ? 0 : "centre".equals(z.lane) ? 26.7 : 53.3;
            sb.append("<rect x=\"80\" y=\"").append(fmt1(y0)).append("\" width=\"40\" height=\"26.7\" "
                    + "fill=\"#c0392b\" fill-opacity=\"").append(fmt1(0.15 + 0.7 * z.xg / max))
                    .append("\"/><text x=\"100\" y=\"").append(fmt1(y0 + 15))
                    .append("\" font-size=\"4\" fill=\"#fff\" text-anchor=\"middle\">")
                    .append(laneLabel(z.lane, german)).append(' ')
                    .append(fmt(z.xg, german)).append(" xG</text>");
        }
        return sb.append("</svg>").toString();
    }

    private static String pitchLines() {
        return "<rect x=\"0\" y=\"0\" width=\"120\" height=\"80\" fill=\"none\" stroke=\"#fff\"/>"
                + "<line x1=\"60\" y1=\"0\" x2=\"60\" y2=\"80\" stroke=\"#fff\"/>"
                + "<circle cx=\"60\" cy=\"40\" r=\"10\" fill=\"none\" stroke=\"#fff\"/>";
    }

    // ---- helpers ----

    private static boolean isInPossession(String type) {
        return "Pass".equals(type) || "Carry".equals(type) || "Shot".equals(type)
                || "Dribble".equals(type) || (type != null && type.startsWith("Ball Receipt"));
    }

    private static boolean isOutOfPossession(String type) {
        return "Pressure".equals(type) || "Duel".equals(type) || "Interception".equals(type)
                || "Ball Recovery".equals(type) || "Clearance".equals(type)
                || "Foul Committed".equals(type) || "Block".equals(type);
    }

    private static void addPoint(Map<String, double[]> sums, StatsBombStore.Event e) {
        double[] s = sums.get(e.player);
        if (s == null) { s = new double[3]; sums.put(e.player, s); }
        s[0] += e.x; s[1] += e.y; s[2] += 1;
    }

    private static List<ShapePoint> shape(Map<String, double[]> sums) {
        List<ShapePoint> out = new ArrayList<>();
        for (Map.Entry<String, double[]> e : sums.entrySet()) {
            double[] s = e.getValue();
            out.add(new ShapePoint(e.getKey(), s[0] / s[2], s[1] / s[2], (int) s[2]));
        }
        Collections.sort(out, new Comparator<ShapePoint>() {
            @Override public int compare(ShapePoint a, ShapePoint b) {
                return Integer.compare(b.events, a.events);
            }
        });
        return out.size() > 11 ? new ArrayList<>(out.subList(0, 11)) : out;
    }

    private static String shapeLine(List<ShapePoint> points) {
        return shapeLine(points, false);
    }

    private static String shapeLine(List<ShapePoint> points, boolean german) {
        if (points.isEmpty()) return german ? "keine verorteten Ereignisse." : "no located events.";
        StringBuilder sb = new StringBuilder();
        for (ShapePoint p : points) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(p.player).append(" (").append(Math.round(p.x)).append(',')
                    .append(Math.round(p.y)).append(", n=").append(p.events).append(')');
        }
        return sb.append('.').toString();
    }

    static int threatIndex(String pattern) {
        if (pattern == null || pattern.isEmpty() || "Regular Play".equals(pattern)) return 0;
        if ("From Counter".equals(pattern)) return 1;
        if ("From Corner".equals(pattern)) return 2;
        if ("From Free Kick".equals(pattern)) return 3;
        return 4;
    }

    static int laneIndex(double y) {
        if (y < 80.0 / 3.0) return 0;
        if (y < 2.0 * 80.0 / 3.0) return 1;
        return 2;
    }

    private static String cellLabel(int col, int row) { return cellLabel(col, row, false); }

    private static String cellLabel(int col, int row, boolean german) {
        if (german) {
            String third = col < 2 ? "Abwehrdrittel" : col < 4 ? "Mitteldrittel"
                    : "Angriffsdrittel";
            String lane = row == 0 ? "linke Außenbahn" : row == 1 ? "linke Halbspur"
                    : row == 2 ? "rechte Halbspur" : "rechte Außenbahn";
            return third + ", " + lane;
        }
        String third = col < 2 ? "defensive third" : col < 4 ? "middle third" : "attacking third";
        String lane = row == 0 ? "left touchline" : row == 1 ? "left half"
                : row == 2 ? "right half" : "right touchline";
        return third + ", " + lane;
    }

    private static void bump(Map<String, Integer> map, String key) {
        map.put(key, map.containsKey(key) ? map.get(key) + 1 : 1);
    }

    private static String mapLine(Map<String, Integer> map) { return mapLine(map, false); }

    private static String mapLine(Map<String, Integer> map, boolean german) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(map.entrySet());
        Collections.sort(entries, new Comparator<Map.Entry<String, Integer>>() {
            @Override public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                return Integer.compare(b.getValue(), a.getValue());
            }
        });
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : entries) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(outcomeLabel(e.getKey(), german)).append(" x").append(e.getValue());
        }
        return sb.toString();
    }

    private static String topLine(Map<String, Integer> map) { return topLine(map, false); }

    private static String topLine(Map<String, Integer> map, boolean german) {
        String best = ""; int n = 0;
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (e.getValue() > n) { n = e.getValue(); best = e.getKey(); }
        }
        return eventTypeLabel(best, german) + " x" + n;
    }

    private static String shortName(String player) {
        int i = player.lastIndexOf(' ');
        return i > 0 ? player.substring(i + 1) : player;
    }

    static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    static String fmt(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    static String fmt1(double v) { return String.format(Locale.ROOT, "%.1f", v); }
    private static String pct(double share) { return Math.round(share * 100.0) + "%"; }
}
