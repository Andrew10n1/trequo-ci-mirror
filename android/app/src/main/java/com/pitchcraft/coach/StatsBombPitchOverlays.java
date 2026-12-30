package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Richer pitch overlays for the study view (Lane 6 deepening, 2026-12-03).
 *
 * <p>Lane 1's {@link StudyPitchView} plots three modes on the pitch canvas — passes,
 * shots, heat — and that is where analysis should live: the pitch is the canvas, not
 * tables. This class builds four more overlays from the same stored events, in the
 * same 120 x 80 StatsBomb space the view already maps onto its 100 x 60 canvas
 * (see {@link StudyPitchView#toPitchX} / {@link StudyPitchView#toPitchY} — the
 * mapping is x * 100/120, y * 60/80):
 * <ul>
 *   <li>Pass network: nodes at each player's average pass origin, edges for the
 *       most-used links ({@link StatsBombAnalysis#passNetwork}).</li>
 *   <li>Pressing heat: the 6 x 4 grid over one team's {@code Pressure} events only
 *       ({@link StatsBombAnalysis#pressingHeat}) — where the press actually happens,
 *       not where the ball happens to be.</li>
 *   <li>Shot map with xG sizing: every shot drawn with a radius that grows with its
 *       xG, so the eye finds the chances that mattered ({@link #radiusForXg}).</li>
 *   <li>Expected Threat (audit item 3): the fitted xT zone values as heat, plus
 *       the team's most valuable passes ({@link #expectedThreat}).</li>
 * </ul>
 *
 * <p>Events arrive here already on the fixed pitch — callers pass
 * {@link StudyPitchView#plottedEvents()}, where the away team's points are flipped
 * so the home team attacks right all match. The overlays carry no team flip of
 * their own. Pure Java, no Android classes; {@link StudyPitchView} draws these
 * (modes {@code MODE_NETWORK}, {@code MODE_PRESSING}, {@code MODE_SHOTS_XG},
 * {@code MODE_XT}).
 * Implemented, not compiled or run.
 *
 * <p>Audit item 3 (10 Dec 2026): a fourth overlay, Expected Threat
 * ({@link #expectedThreat}) — the fitted zone values as heat plus the team's
 * most valuable passes. The grid is fitted on the imported events on the
 * device ({@link ExpectedThreat}); when the data is too thin the overlay is
 * unavailable with a reason, never a made-up model.
 */
final class StatsBombPitchOverlays {

    /** German decimal comma for a ROOT-formatted number ("0.25" -> "0,25"). */
    static String deNum(String formatted) {
        return formatted.replace('.', ',');
    }

    /** German adjective for a pitch third ("defensive"/"middle"/"attacking"). */
    static String thirdDe(String third, boolean dative) {
        if ("defensive".equals(third)) return dative ? "defensiven" : "defensive";
        if ("middle".equals(third)) return dative ? "mittleren" : "mittlere";
        if ("attacking".equals(third)) return dative ? "angreifenden" : "angreifende";
        return third;
    }

    /** One pass-network node on the pitch: a player, their average pass origin, their volume. */
    static final class NetworkNodePoint {
        final String player;
        final double x;
        final double y;
        final int passes;

        NetworkNodePoint(String player, double x, double y, int passes) {
            this.player = player == null ? "" : player;
            this.x = x;
            this.y = y;
            this.passes = passes;
        }
    }

    /** One pass-network edge on the pitch: from one node's origin to the other's. */
    static final class NetworkEdgeLine {
        final String from;
        final String to;
        final double x1;
        final double y1;
        final double x2;
        final double y2;
        final int count;

        NetworkEdgeLine(String from, String to, double x1, double y1, double x2, double y2, int count) {
            this.from = from == null ? "" : from;
            this.to = to == null ? "" : to;
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.count = count;
        }
    }

    /** A pass network drawn on the pitch: nodes plus the edges between them. */
    static final class PassNetworkOverlay {
        final List<NetworkNodePoint> nodes;
        final List<NetworkEdgeLine> edges;

        PassNetworkOverlay(List<NetworkNodePoint> nodes, List<NetworkEdgeLine> edges) {
            this.nodes = nodes == null ? Collections.<NetworkNodePoint>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(nodes));
            this.edges = edges == null ? Collections.<NetworkEdgeLine>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(edges));
        }

        boolean isEmpty() {
            return nodes.isEmpty();
        }

        /** The most-used link, or "" when the network has no edge. */
        String reading() {
            return reading(false);
        }

        String reading(boolean german) {
            if (edges.isEmpty()) {
                return german
                        ? "Keine Passverbindung zu zeichnen — kein Pass wurde von einer Ballannahme gefolgt."
                        : "No pass link to draw — no pass was followed by a receipt.";
            }
            NetworkEdgeLine top = edges.get(0);
            if (german) {
                return top.from + " → " + top.to + " " + top.count
                        + " Mal — die dickste Linie auf diesem Platz.";
            }
            return top.from + " → " + top.to + " " + top.count
                    + (top.count == 1 ? " time" : " times") + " — the thickest line on this pitch.";
        }
    }

    /** Pressing heat: the 6 x 4 grid over Pressure events, hottest cell first in the reading. */
    static final class PressingHeatOverlay {
        final List<StatsBombStore.HeatCell> cells;
        final int total;
        /** Forced turnovers (spec §3.8): presses that won the ball back within 5 seconds. */
        final int forcedTurnovers;

        PressingHeatOverlay(List<StatsBombStore.HeatCell> cells, int total) {
            this(cells, total, 0);
        }

        PressingHeatOverlay(List<StatsBombStore.HeatCell> cells, int total, int forcedTurnovers) {
            this.cells = cells == null ? Collections.<StatsBombStore.HeatCell>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(cells));
            this.total = total;
            this.forcedTurnovers = Math.max(0, forcedTurnovers);
        }

        boolean isEmpty() {
            return total == 0;
        }

        /** Where the press lives: the hottest cell's third, or "" when there is no press. */
        String reading() {
            return reading(false);
        }

        String reading(boolean german) {
            String empty = german
                    ? "Kein Druck für dieses Team aufgezeichnet — nichts zu erwärmen."
                    : "No pressure recorded for this team — nothing to heat.";
            if (total == 0) return empty;
            StatsBombStore.HeatCell hot = null;
            for (StatsBombStore.HeatCell cell : cells) {
                if (hot == null || cell.count > hot.count) hot = cell;
            }
            if (hot == null || hot.count == 0) return empty;
            String third = StatsBombStore.third((hot.x0 + hot.x1) / 2.0);
            if (german) {
                return "Der Druck lebt im " + thirdDe(third, true) + " Drittel — "
                        + hot.count + " von " + total
                        + " Pressingaktionen passierten dort. Pressing erzwang "
                        + forcedTurnovers
                        + (forcedTurnovers == 1 ? " Balleroberung." : " Balleroberungen.");
            }
            return "The press lives in the " + third + " third — " + hot.count + " of " + total
                    + " pressures happened there. Press forced " + forcedTurnovers
                    + (forcedTurnovers == 1 ? " turnover." : " turnovers.");
        }
    }

    /** One shot on the pitch, sized by its xG. */
    static final class XgShotPoint {
        final String player;
        final int minute;
        final double x;
        final double y;
        final double xg;
        final boolean goal;
        final String bodyPart;
        /** Draw radius in dp: bigger chances draw bigger. See {@link #radiusForXg}. */
        final double radiusDp;

        XgShotPoint(String player, int minute, double x, double y, double xg,
                    boolean goal, String bodyPart, double radiusDp) {
            this.player = player == null ? "" : player;
            this.minute = minute;
            this.x = x;
            this.y = y;
            this.xg = xg;
            this.goal = goal;
            this.bodyPart = bodyPart == null ? "" : bodyPart;
            this.radiusDp = radiusDp;
        }
    }

    /** A shot map where the dot size is the chance: bigger xG, bigger dot. */
    static final class ShotXgOverlay {
        final List<XgShotPoint> shots;
        final double totalXg;

        ShotXgOverlay(List<XgShotPoint> shots, double totalXg) {
            this.shots = shots == null ? Collections.<XgShotPoint>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(shots));
            this.totalXg = totalXg;
        }

        boolean isEmpty() {
            return shots.isEmpty();
        }

        /** The biggest chance on the map, or "" when there are no shots. */
        String reading() {
            return reading(false);
        }

        String reading(boolean german) {
            if (shots.isEmpty()) {
                return german
                        ? "Keine Schüsse zu bemessen — nichts auf dieser Karte."
                        : "No shots to size — nothing on this map.";
            }
            XgShotPoint biggest = shots.get(0);
            for (XgShotPoint shot : shots) if (shot.xg > biggest.xg) biggest = shot;
            String name = biggest.player.isEmpty()
                    ? (german ? "Ein Schuss" : "A shot") : biggest.player;
            String xg = String.format(java.util.Locale.ROOT, "%.2f", biggest.xg);
            String total = String.format(java.util.Locale.ROOT, "%.2f", totalXg);
            if (german) {
                return "Größte Chance: " + name + ", " + biggest.minute + "' — "
                        + deNum(xg) + " xG. Gesamt " + deNum(total) + " xG.";
            }
            return "Biggest chance: " + name + ", " + biggest.minute + "' — "
                    + xg + " xG. Total " + total + " xG.";
        }
    }

    /**
     * Draw radius in dp for a shot's xG: 3 dp for a 0.00 chance, growing 9 dp per 1.00
     * xG, capped at 12 dp so one chance never swallows the pitch. A goal always draws
     * at least 6 dp, so a finished chance is never the smallest dot on the map.
     */
    static double radiusForXg(double xg, boolean goal) {
        double radius = 3.0 + 9.0 * Math.max(0.0, xg);
        if (goal) radius = Math.max(radius, 6.0);
        return Math.min(12.0, radius);
    }

    /**
     * Analysing edge width in dp (spec §3.2): ABSOLUTE bands, so the same count is the
     * same width in every match — a pass that happened 40 times reads as 40 times, not
     * as "the thickest of this match". This replaces the relative scale for Analysing
     * only; Explaining keeps {@link TifoDiagram#edgeWidthDp} (1–3 dp, relative) and that
     * function is untouched. Width tops out at 6.5 dp: above that the exact count carries
     * the information, not more width.
     */
    static double dataEdgeWidthDp(int count) {
        if (count <= 1) return 1.5;
        if (count <= 4) return 2.5;
        if (count <= 9) return 3.5;
        if (count <= 19) return 5.0;
        return 6.5;
    }

    /** Analysing arrowhead barb length in dp for an edge of {@code edgeWidthDp}: scaled, never below 5 dp. */
    static double dataBarbDp(double edgeWidthDp) {
        return Math.max(5.0, 2.0 * edgeWidthDp);
    }

    /** True when a link of {@code count} draws in gold: 20+ uses, the heaviest band (§3.2). */
    static boolean isGoldLink(int count) {
        return count >= 20;
    }

    /**
     * Pass-network overlay for one team, from fixed-pitch events (see the class note).
     * Nodes sit at each player's average pass origin; edges join the most-used links.
     * At most 12 edges are kept, so the pitch stays readable. An edge whose receiver
     * never passed has no node, so its far end falls back to that player's average
     * Ball Receipt location instead of dropping the link silently — the network
     * counts the link, so the overlay must draw it.
     */
    static PassNetworkOverlay passNetwork(List<StatsBombStore.Event> fixedEvents, String team) {
        StatsBombAnalysis.PassNetwork network = StatsBombAnalysis.passNetwork(fixedEvents, team);
        List<NetworkNodePoint> nodes = new ArrayList<>();
        for (StatsBombAnalysis.NetworkNode node : network.nodes) {
            nodes.add(new NetworkNodePoint(node.player, node.x, node.y, node.passes));
        }
        java.util.Map<String, StatsBombAnalysis.NetworkNode> byPlayer = new java.util.HashMap<>();
        for (StatsBombAnalysis.NetworkNode node : network.nodes) byPlayer.put(node.player, node);
        List<NetworkEdgeLine> edges = new ArrayList<>();
        for (StatsBombAnalysis.NetworkEdge edge : network.edges) {
            if (edges.size() >= 12) break;
            StatsBombAnalysis.NetworkNode from = byPlayer.get(edge.from);
            if (from == null) continue;
            StatsBombAnalysis.NetworkNode to = byPlayer.get(edge.to);
            double x2;
            double y2;
            if (to != null) {
                x2 = to.x;
                y2 = to.y;
            } else {
                // Receiver-only player: no pass origin exists, so end the line where
                // they received the ball (their average receipt location).
                double[] receipt = averageReceiptLocation(fixedEvents, team, edge.to);
                if (receipt == null) continue;
                x2 = receipt[0];
                y2 = receipt[1];
            }
            edges.add(new NetworkEdgeLine(edge.from, edge.to, from.x, from.y, x2, y2, edge.count));
        }
        return new PassNetworkOverlay(nodes, edges);
    }

    /** Average location of one player's Ball Receipt events, or null when there is none. */
    private static double[] averageReceiptLocation(List<StatsBombStore.Event> events, String team,
                                                   String player) {
        if (events == null || player == null || player.isEmpty()) return null;
        double sx = 0.0;
        double sy = 0.0;
        int n = 0;
        for (StatsBombStore.Event e : events) {
            if (e == null || e.type == null || !e.type.startsWith("Ball Receipt")
                    || !team.equals(e.team)
                    || !player.equals(e.player) || !e.hasLocation()) continue;
            sx += e.x;
            sy += e.y;
            n++;
        }
        return n == 0 ? null : new double[]{sx / n, sy / n};
    }

    /** Pressing-heat overlay for one team, from fixed-pitch events (see the class note). */
    static PressingHeatOverlay pressingHeat(List<StatsBombStore.Event> fixedEvents, String team) {
        List<StatsBombStore.HeatCell> cells = StatsBombAnalysis.pressingHeat(fixedEvents, team);
        int total = 0;
        for (StatsBombStore.HeatCell cell : cells) total += cell.count;
        // Forced turnovers (spec §3.8) come from the same events: 0 when there is no press.
        int forced = StatsBombAnalysis.forcedTurnovers(fixedEvents, team).size();
        return new PressingHeatOverlay(cells, total, forced);
    }

    /** xG-sized shot overlay for one team, from fixed-pitch events (see the class note). */
    static ShotXgOverlay shotXg(List<StatsBombStore.Event> fixedEvents, String team) {
        List<XgShotPoint> shots = new ArrayList<>();
        double total = 0.0;
        for (StatsBombStore.MapPoint p : StatsBombStore.shotMap(fixedEvents, team)) {
            total += p.xg;
            shots.add(new XgShotPoint(p.player, p.minute, p.x, p.y, p.xg, p.goal, p.bodyPart,
                    radiusForXg(p.xg, p.goal)));
        }
        return new ShotXgOverlay(shots, total);
    }

    /** One xT zone cell: a 10 x 10-yard zone and the threat of having the ball there. */
    static final class XtZoneCell {
        final int col;
        final int row;
        final double x0;
        final double y0;
        final double x1;
        final double y1;
        final double value;

        XtZoneCell(int col, int row, double x0, double y0, double x1, double y1, double value) {
            this.col = col;
            this.row = row;
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
            this.value = value;
        }
    }

    /** One of the team's most valuable passes/carries, drawn as an arrow. */
    static final class XtPassLine {
        final String player;
        final int minute;
        final double x1;
        final double y1;
        final double x2;
        final double y2;
        final double value;

        XtPassLine(String player, int minute, double x1, double y1, double x2, double y2, double value) {
            this.player = player == null ? "" : player;
            this.minute = minute;
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.value = value;
        }
    }

    /**
     * Expected Threat on the pitch: the fitted zone values as heat, plus the
     * team's most valuable passes as arrows. Unavailable when the imported
     * data is too thin to fit a grid — then the mode draws nothing and the
     * reading says why, instead of showing a made-up model.
     */
    static final class ExpectedThreatOverlay {
        final List<XtZoneCell> cells;
        final List<XtPassLine> topPasses;
        final double teamXt;
        final double maxValue;
        /** Located actions the grid was fitted on (0 when unavailable). */
        final int fitActions;
        /** "" when available; the plain-language reason when not. */
        final String unavailableReason;

        ExpectedThreatOverlay(List<XtZoneCell> cells, List<XtPassLine> topPasses,
                              double teamXt, double maxValue, String unavailableReason) {
            this(cells, topPasses, teamXt, maxValue, 0, unavailableReason);
        }

        ExpectedThreatOverlay(List<XtZoneCell> cells, List<XtPassLine> topPasses,
                              double teamXt, double maxValue, int fitActions, String unavailableReason) {
            this.cells = cells == null ? Collections.<XtZoneCell>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(cells));
            this.topPasses = topPasses == null ? Collections.<XtPassLine>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(topPasses));
            this.teamXt = teamXt;
            this.maxValue = maxValue;
            this.fitActions = Math.max(0, fitActions);
            this.unavailableReason = unavailableReason == null ? "" : unavailableReason;
        }

        boolean isEmpty() {
            return cells.isEmpty();
        }

        boolean isAvailable() {
            return unavailableReason.isEmpty();
        }

        /** The most valuable zone's third, or "" when there is no grid. */
        String reading() {
            return reading(false);
        }

        String reading(boolean german) {
            // unavailableReason is built EN-only in ExpectedThreat; it is shown
            // as-is in both languages until that builder gains a german flag.
            if (!isAvailable()) return unavailableReason;
            String total = String.format(java.util.Locale.ROOT, "%.2f", teamXt);
            if (german) total = deNum(total);
            if (cells.isEmpty()) {
                return german
                        ? "xT " + total + " — kein Zug oder Schuss in den importierten Daten erhöhte die Gefahr."
                        : "xT " + total + " — no move or shot in the imported data added threat.";
            }
            XtZoneCell hot = null;
            for (XtZoneCell cell : cells) {
                if (hot == null || cell.value > hot.value) hot = cell;
            }
            if (hot == null || hot.value <= 0) {
                return german
                        ? "xT " + total + " — keine Zone stach heraus."
                        : "xT " + total + " — no zone stood out.";
            }
            String third = StatsBombStore.third((hot.x0 + hot.x1) / 2.0);
            String value = String.format(java.util.Locale.ROOT, "%.3f", hot.value);
            if (german) {
                String fittedDe = fitActions > 0
                        ? " Raster auf " + fitActions + " importierten Aktionen angepasst." : "";
                return "xT " + total + " — der wertvollste Boden ist das "
                        + thirdDe(third, false) + " Drittel (" + deNum(value)
                        + " pro Ballbesitz dort)." + fittedDe;
            }
            String fitted = fitActions > 0
                    ? " Grid fitted on " + fitActions + " imported actions." : "";
            return "xT " + total + " — the most valuable ground is the " + third
                    + " third (" + value + " per possession there)." + fitted;
        }
    }

    /**
     * xT overlay for one team, from fixed-pitch events (see the class note).
     * The grid is fitted on all the events (both teams — the attacking frame
     * is team-independent); the team total and top passes are that team's.
     * At most 12 cells carry the heat in the reading's top list; the drawing
     * uses every positive cell.
     */
    static ExpectedThreatOverlay expectedThreat(List<StatsBombStore.Event> fixedEvents, String team) {
        return expectedThreat(fixedEvents, team, null);
    }

    /** D-07: pooled fit when the caller has the imported-match pool; a
        single-match call refuses below the pooled floor (counts in reading). */
    static ExpectedThreatOverlay expectedThreat(List<StatsBombStore.Event> fixedEvents,
                                                String team,
                                                List<StatsBombStore.Match> pool) {
        ExpectedThreat.Fit fit = pool == null || pool.isEmpty()
                ? ExpectedThreat.fit(fixedEvents)
                : ExpectedThreat.fitPooled(pool);
        if (!fit.available) {
            return new ExpectedThreatOverlay(new ArrayList<XtZoneCell>(),
                    new ArrayList<XtPassLine>(), 0.0, 0.0, fit.unavailableReason);
        }
        List<XtZoneCell> cells = new ArrayList<>();
        double cellW = StatsBombStore.PITCH_LENGTH / ExpectedThreat.COLS;
        double cellH = StatsBombStore.PITCH_WIDTH / ExpectedThreat.ROWS;
        for (int row = 0; row < ExpectedThreat.ROWS; row++) {
            for (int col = 0; col < ExpectedThreat.COLS; col++) {
                double value = fit.values[row * ExpectedThreat.COLS + col];
                if (value <= 0) continue;
                cells.add(new XtZoneCell(col, row, col * cellW, row * cellH,
                        (col + 1) * cellW, (row + 1) * cellH, value));
            }
        }
        List<XtPassLine> passes = new ArrayList<>();
        for (ExpectedThreat.ValuedPass p
                : ExpectedThreat.topPasses(fit, fixedEvents, team, 12)) {
            passes.add(new XtPassLine(p.player, p.minute, p.startX, p.startY,
                    p.endX, p.endY, p.value));
        }
        return new ExpectedThreatOverlay(cells, passes,
                ExpectedThreat.teamXt(fit, fixedEvents, team), fit.maxValue(), fit.fitActions, "");
    }
}
