package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Legend, reading and source lines for the Analysing diagrams (three-language diagram
 * system, 5 Dec 2026, spec §3.5).
 *
 * <p>Every Analysing pitch carries, under the pitch in the same frame: (1) a legend strip —
 * one row per encoding actually drawn, (2) the overlay's reading sentence, (3) a source
 * line with the event base. The hard rule (§3.7): every number here is a count or a sum
 * computed from stored {@link StatsBombStore.Event}s, and every count carries its
 * denominator — the source line states the event base (sample 78 / full 2,978), so a
 * sample count is never shown as if it were a full-match total. Explaining diagrams get
 * no legend (§5) — this class is Analysing-only.
 *
 * <p>Pure Java, no Android classes; {@code StudyOverlayActivity} renders the lines this
 * class builds. Covered by a plain JUnit test ({@code AnalysingLegendTest}) on the
 * repo's own test fixture.
 */
final class AnalysingLegend {
    /** The forced-turnover rule, in the legend footnote (spec §3.8). */
    static final String TURNOVER_RULE_FOOTNOTE =
            "Turnover = a recovery or failed opponent pass/duel within 5s of a press.";
    static final String TURNOVER_RULE_FOOTNOTE_DE =
            "Ballgewinn = eine Balleroberung oder ein fehlgeschlagener gegnerischer "
                    + "Pass/ein verlorenes Duell innerhalb von 5 s nach einem Pressing.";
    /** Heat grids are 6 x 4 over the pitch (spec §3.3). */
    static final String HEAT_CELL_NOTE = "Each cell = 1/24 of the pitch.";
    static final String HEAT_CELL_NOTE_DE = "Jede Zelle = 1/24 des Spielfelds.";
    /** xG size key, from {@link StatsBombPitchOverlays#radiusForXg}: 3 + 9 * xG dp. */
    static final double[] XG_KEY_VALUES = {0.05, 0.25, 0.75};
    /** Top links / top chances labelled on the pitch (spec §3.2/§3.4). */
    static final int TOP_LABEL_COUNT = 3;

    private AnalysingLegend() {
    }

    /**
     * The source line for one match (spec §3.5): attribution + competition + the event
     * base. Sample: "Event data: StatsBomb Open Data — France v Croatia, 2018 World Cup
     * Final. Sample: 78 of 2,978 events." Full match: "... Final. Full match: 2,978
     * events." Never a sample line on full data, never a full-match claim on a sample.
     * "" when the match is null or has no teams.
     */
    static String sourceLine(StatsBombStore.Match m) {
        return sourceLine(m, false);
    }

    /** As {@link #sourceLine(StatsBombStore.Match)}, in the Settings language. */
    static String sourceLine(StatsBombStore.Match m, boolean german) {
        if (m == null || m.homeTeam == null || m.homeTeam.isEmpty()
                || m.awayTeam == null || m.awayTeam.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(german
                ? "Ereignisdaten: StatsBomb Open Data — "
                : "Event data: StatsBomb Open Data — ");
        sb.append(m.homeTeam).append(german ? " gegen " : " v ").append(m.awayTeam);
        String comp = "";
        if (m.competition != null && !m.competition.isEmpty()) {
            comp = (m.season == null || m.season.isEmpty() ? "" : m.season + " ") + m.competition;
        }
        if (m.stage != null && !m.stage.isEmpty()) {
            comp = comp.isEmpty() ? m.stage : comp + ", " + m.stage;
        }
        if (!comp.isEmpty()) sb.append(", ").append(comp);
        sb.append(". ");
        if (m.sample) {
            sb.append(german ? "Stichprobe: " : "Sample: ")
                    .append(grouped(m.events.size(), german))
                    .append(german ? " von " : " of ")
                    .append(grouped(m.totalEvents, german))
                    .append(german ? " Ereignissen." : " events.");
        } else {
            sb.append(german ? "Gesamtes Spiel: " : "Full match: ")
                    .append(grouped(m.events.size(), german))
                    .append(german ? " Ereignisse." : " events.");
        }
        return sb.toString();
    }

    private static String grouped(int n, boolean german) {
        return String.format(german ? Locale.GERMAN : Locale.ROOT, "%,d", n);
    }

    /** Decimal-comma formatting for German prose numbers; English keeps the point. */
    private static String dec(String formatted, boolean german) {
        return german ? formatted.replace('.', ',') : formatted;
    }

    /** The most-used links, most first (the overlay's edges already arrive sorted). */
    static List<StatsBombPitchOverlays.NetworkEdgeLine> topLinks(
            StatsBombPitchOverlays.PassNetworkOverlay overlay, int n) {
        List<StatsBombPitchOverlays.NetworkEdgeLine> out = new ArrayList<>();
        if (overlay == null || overlay.edges == null) return out;
        for (int i = 0; i < overlay.edges.size() && out.size() < n; i++) out.add(overlay.edges.get(i));
        return out;
    }

    /** The biggest chances, biggest xG first. */
    static List<StatsBombPitchOverlays.XgShotPoint> topShots(
            StatsBombPitchOverlays.ShotXgOverlay overlay, int n) {
        List<StatsBombPitchOverlays.XgShotPoint> out = new ArrayList<>();
        if (overlay == null || overlay.shots == null) return out;
        out.addAll(overlay.shots);
        Collections.sort(out, new Comparator<StatsBombPitchOverlays.XgShotPoint>() {
            @Override
            public int compare(StatsBombPitchOverlays.XgShotPoint a, StatsBombPitchOverlays.XgShotPoint b) {
                return Double.compare(b.xg, a.xg);
            }
        });
        return out.size() > n ? new ArrayList<>(out.subList(0, n)) : out;
    }

    /** One chance as a legend/pitch label: "Mbappé 65' — 0.72 xG" (spec §3.4). */
    static String chanceLabel(StatsBombPitchOverlays.XgShotPoint shot) {
        return chanceLabel(shot, false);
    }

    static String chanceLabel(StatsBombPitchOverlays.XgShotPoint shot, boolean german) {
        if (shot == null) return "";
        String name = shot.player == null || shot.player.isEmpty()
                ? (german ? "Ein Schuss" : "A shot") : shot.player;
        String label = name + " " + shot.minute + "' — "
                + dec(String.format(Locale.ROOT, "%.2f", shot.xg), german) + " xG";
        return shot.goal ? label + (german ? " (Tor)" : " (goal)") : label;
    }

    /**
     * Legend lines for the pass network: the weight key, then every link (at most 12)
     * with its exact count. A link that exists in the data is never hidden from the
     * legend to make the picture cleaner (§3.2).
     */
    static List<String> networkLines(StatsBombPitchOverlays.PassNetworkOverlay overlay) {
        return networkLines(overlay, false);
    }

    static List<String> networkLines(StatsBombPitchOverlays.PassNetworkOverlay overlay,
                                     boolean german) {
        List<String> lines = new ArrayList<>();
        if (overlay == null || overlay.edges.isEmpty()) {
            lines.add(overlay == null ? "" : overlay.reading(german));
            return lines;
        }
        lines.add(german
                ? "Linienstärke ist die Verbindungsanzahl — 1: 1,5 dp · 2–4: 2,5 dp · "
                        + "5–9: 3,5 dp · 10–19: 5 dp · 20+: 6,5 dp."
                : "Line weight is the link count — 1: 1.5 dp · 2–4: 2.5 dp · 5–9: 3.5 dp · "
                        + "10–19: 5 dp · 20+: 6.5 dp.");
        for (StatsBombPitchOverlays.NetworkEdgeLine edge : overlay.edges) {
            lines.add(edge.from + " → " + edge.to + ": " + edge.count
                    + (german ? " Mal" : edge.count == 1 ? " time" : " times"));
        }
        return lines;
    }

    /**
     * Legend lines for pressing heat: the heat key (Pressure events only — never shared
     * with the general heat legend, §3.3) and the forced-turnover rule footnote.
     */
    static List<String> pressingLines(StatsBombPitchOverlays.PressingHeatOverlay overlay) {
        return pressingLines(overlay, false);
    }

    static List<String> pressingLines(StatsBombPitchOverlays.PressingHeatOverlay overlay,
                                      boolean german) {
        List<String> lines = new ArrayList<>();
        if (overlay == null || overlay.isEmpty()) {
            lines.add(overlay == null ? "" : overlay.reading(german));
            return lines;
        }
        int max = 0;
        for (StatsBombStore.HeatCell cell : overlay.cells) max = Math.max(max, cell.count);
        lines.add(german
                ? "Hitze = nur Pressure-Ereignisse. " + HEAT_CELL_NOTE_DE
                        + " Heißeste Zelle: " + max + "."
                : "Heat = Pressure events only. " + HEAT_CELL_NOTE + " Hottest cell: " + max + ".");
        lines.add(german
                ? "Pressing erzwang " + overlay.forcedTurnovers
                        + (overlay.forcedTurnovers == 1 ? " Ballgewinn. " : " Ballgewinne. ")
                        + TURNOVER_RULE_FOOTNOTE_DE
                : "Press forced " + overlay.forcedTurnovers
                        + (overlay.forcedTurnovers == 1 ? " turnover. " : " turnovers. ")
                        + TURNOVER_RULE_FOOTNOTE);
        return lines;
    }

    /** Legend lines for shots by xG: the size key, the total, and the top 3 chances. */
    static List<String> shotXgLines(StatsBombPitchOverlays.ShotXgOverlay overlay) {
        return shotXgLines(overlay, false);
    }

    static List<String> shotXgLines(StatsBombPitchOverlays.ShotXgOverlay overlay,
                                    boolean german) {
        List<String> lines = new ArrayList<>();
        if (overlay == null || overlay.isEmpty()) {
            lines.add(overlay == null ? "" : overlay.reading(german));
            return lines;
        }
        StringBuilder key = new StringBuilder(german ? "Punktgröße = xG — " : "Dot size = xG — ");
        for (int i = 0; i < XG_KEY_VALUES.length; i++) {
            if (i > 0) key.append(" · ");
            key.append(dec(String.format(Locale.ROOT, "%.2f", XG_KEY_VALUES[i]), german))
                    .append(": ")
                    .append(dec(String.format(Locale.ROOT, "%.2f",
                            StatsBombPitchOverlays.radiusForXg(XG_KEY_VALUES[i], false)), german))
                    .append(" dp");
        }
        key.append(".");
        lines.add(key.toString());
        lines.add((german ? "Gesamt " : "Total ")
                + dec(String.format(Locale.ROOT, "%.2f", overlay.totalXg), german) + " xG.");
        for (StatsBombPitchOverlays.XgShotPoint shot : topShots(overlay, TOP_LABEL_COUNT)) {
            lines.add(chanceLabel(shot, german));
        }
        return lines;
    }

    /**
     * Legend lines for Expected Threat (audit item 3): the heat key, the team
     * total with the fit size, and the top 3 most valuable passes. When the
     * grid could not be fitted the single line is the reason — the legend never
     * shows a model that does not exist.
     */
    static List<String> xtLines(StatsBombPitchOverlays.ExpectedThreatOverlay overlay) {
        return xtLines(overlay, false);
    }

    static List<String> xtLines(StatsBombPitchOverlays.ExpectedThreatOverlay overlay,
                                boolean german) {
        List<String> lines = new ArrayList<>();
        if (overlay == null || !overlay.isAvailable()) {
            lines.add(overlay == null ? "" : overlay.reading(german));
            return lines;
        }
        lines.add(german
                ? "Hitze = der xT-Wert, den Ball in dieser Zone zu haben — goldene Pfeile "
                        + "sind die wertvollsten Pässe der Mannschaft. Raster auf diesem Gerät "
                        + "aus den importierten Ereignissen angepasst, keine mitgelieferte Tabelle."
                : "Heat = the xT value of having the ball in that zone — gold arrows are "
                        + "the team's most valuable passes. Grid fitted on the imported events "
                        + "on this device, not a shipped table.");
        lines.add((german ? "Mannschafts-xT " : "Team xT ")
                + dec(String.format(Locale.ROOT, "%.2f", overlay.teamXt), german)
                + (overlay.fitActions > 0
                        ? (german ? " · angepasst an " + overlay.fitActions + " Aktionen."
                                  : " · fitted on " + overlay.fitActions + " actions.")
                        : "."));
        int shown = 0;
        for (StatsBombPitchOverlays.XtPassLine pass : overlay.topPasses) {
            if (shown >= TOP_LABEL_COUNT) break;
            String name = pass.player == null || pass.player.isEmpty()
                    ? (german ? "Ein Pass" : "A pass") : pass.player;
            lines.add(name + " " + pass.minute + "' — +"
                    + dec(String.format(Locale.ROOT, "%.3f", pass.value), german) + " xT");
            shown++;
        }
        return lines;
    }

    /**
     * Legend lines for field tilt (M1): the touch definition, both counts with
     * their base, and the not-pitch-control limit. Thin data: the reason only.
     */
    static List<String> tiltLines(MatchLabSequences.Report report) {
        return tiltLines(report, false);
    }

    static List<String> tiltLines(MatchLabSequences.Report report, boolean german) {
        List<String> lines = new ArrayList<>();
        if (report == null) return lines;
        if (!report.tiltAvailable()) {
            lines.add(tiltReadingLine(report, german));
            return lines;
        }
        lines.add(german
                ? "Goldene Punkte = Kontakte von " + report.focusTeam
                        + " im letzten Drittel, gedämpft = " + report.otherTeam
                        + ". Ein Kontakt ist ein Pass, eine Ballführung, eine Ballannahme, "
                        + "ein Dribbling oder ein Schuss, der im letzten Drittel beginnt "
                        + "(x ≥ 80). Die Bandfärbung ist der Anteil jeder Seite."
                : "Gold dots = " + report.focusTeam + " final-third touches, muted = "
                        + report.otherTeam + ". A touch is a pass, carry, receipt, dribble or shot "
                        + "starting in the final third (x ≥ 80). Band shading is each side's share.");
        lines.add(report.focusTeam + " " + report.focusFinalThirdTouches + " · "
                + report.otherTeam + " " + report.otherFinalThirdTouches
                + (german ? " von " : " of ") + report.tiltBase()
                + (german ? " Kontakten. Eintritte ins letzte Drittel: " : " touches. Entries: ")
                + report.focusTeam + " " + report.focusEntries + ", "
                + report.otherTeam + " " + report.otherEntries + ".");
        return lines;
    }

    /**
     * The tilt reading in the Settings language. English delegates to
     * {@link MatchLabSequences.Report#tiltReading()} so the two never drift;
     * German mirrors its three branches (unnamed teams, too thin, share with base).
     */
    static String tiltReadingLine(MatchLabSequences.Report report, boolean german) {
        if (report == null) return "";
        if (!german) return report.tiltReading();
        if (report.focusTeam.isEmpty() || report.otherTeam.isEmpty()) {
            return "Der Anteil der Kontakte im letzten Drittel braucht beide Mannschaften "
                    + "benannt — dieses Spiel nennt sie nicht.";
        }
        if (!report.tiltAvailable()) {
            return "Zu dünn, um Tilt zu lesen: " + report.tiltBase()
                    + " Kontakte im letzten Drittel gespeichert, "
                    + MatchLabSequences.MIN_TILT_TOUCHES
                    + " nötig. Es wird kein Anteil gezeigt statt eines erfundenen.";
        }
        return "Anteil der Kontakte im letzten Drittel "
                + MatchLabSequences.pct(report.focusTilt()) + " " + report.focusTeam + " — "
                + report.focusFinalThirdTouches + " von " + report.tiltBase()
                + " Kontakten im letzten Drittel. Gelebtes Territorium, keine Pitch Control: "
                + "Ereignisdaten haben kein Tracking.";
    }

    /**
     * Legend lines for possession sequences (M1): what a path is, the profile
     * medians with their base, build-up patterns, progressive counts. On a
     * trimmed sample the single line is why sequences are unavailable.
     */
    static List<String> sequenceLines(MatchLabSequences.Report report) {
        return sequenceLines(report, false);
    }

    static List<String> sequenceLines(MatchLabSequences.Report report, boolean german) {
        List<String> lines = new ArrayList<>();
        if (report == null) return lines;
        if (!report.sequencesAvailable()) {
            lines.add(sequencesUnavailableLine(report, german));
            return lines;
        }
        lines.add(german
                ? "Jeder Pfad ist eine abgeleitete Sequenz (aufeinanderfolgende Ereignisse "
                        + "am Ball von " + report.focusTeam
                        + "; die gespeicherten Daten haben keine Ballbesitz-ID). Gold erreichte "
                        + "das letzte Drittel. Die längsten "
                        + MatchLabSequences.MAX_DRAWN_SEQUENCES + " gezeichnet."
                : "Each path is one derived sequence (consecutive on-ball events by "
                        + report.focusTeam + "; the stored data has no possession id). Gold reached "
                        + "the final third. Longest " + MatchLabSequences.MAX_DRAWN_SEQUENCES
                        + " drawn.");
        StringBuilder patterns = new StringBuilder(
                german ? "Aufbaumuster: " : "Build-up patterns: ");
        int shown = 0;
        for (MatchLabSequences.Pattern pattern : report.focusPatterns) {
            if (shown >= 4) break;
            if (shown > 0) patterns.append(" · ");
            patterns.append(zoneLabel(pattern.startZone, german)).append(" → ")
                    .append(zoneLabel(pattern.endZone, german))
                    .append(" ").append(pattern.count).append("×");
            shown++;
        }
        if (shown > 0) lines.add(patterns.toString());
        int excluded = report.speedExcluded();
        lines.add(german
                ? "Progressiv: " + report.focusProgressivePasses + " Pässe, "
                        + report.focusProgressiveCarries
                        + " Ballführungen (10+ Yards Richtung Tor). "
                        + "Die direkte Geschwindigkeit schließt " + excluded
                        + (excluded == 1 ? " Sequenz" : " Sequenzen") + " unter "
                        + (int) MatchLabSequences.MIN_SPEED_SECONDS + " s aus."
                : "Progressive: " + report.focusProgressivePasses + " passes, "
                        + report.focusProgressiveCarries + " carries (10+ yards toward goal). "
                        + "Direct speed excludes " + excluded + " sequence"
                        + (excluded == 1 ? "" : "s") + " under "
                        + (int) MatchLabSequences.MIN_SPEED_SECONDS + "s.");
        return lines;
    }

    /** Zone word from {@link StatsBombStore#third} in the Settings language. */
    private static String zoneLabel(String zone, boolean german) {
        if (!german || zone == null) return zone == null ? "" : zone;
        if ("defensive".equals(zone)) return "defensives Drittel";
        if ("middle".equals(zone)) return "mittleres Drittel";
        if ("attacking".equals(zone)) return "angreifendes Drittel";
        return zone;
    }

    /**
     * Why sequences are unavailable, in the Settings language. English delegates to
     * {@link MatchLabSequences.Report#sequencesUnavailableReason()}; German mirrors
     * its two branches (trimmed sample, too few sequences).
     */
    static String sequencesUnavailableLine(MatchLabSequences.Report report, boolean german) {
        if (report == null) return "";
        if (!german) return report.sequencesUnavailableReason();
        if (!report.fullStream) {
            return "Sequenzen brauchen den vollständigen Ereignisstrom — dies ist eine "
                    + "gekürzte Stichprobe (" + report.storedEvents
                    + " gespeicherte Ereignisse), also waren benachbarte gespeicherte "
                    + "Ereignisse im Spiel keine Nachbarn. Importiere das vollständige Spiel, "
                    + "um Sequenzen zu lesen.";
        }
        return "Nur " + report.focusSequences.size() + " Sequenzen für " + report.focusTeam
                + " — mindestens " + MatchLabSequences.MIN_SEQUENCES
                + " sind nötig, bevor ein Profil etwas bedeutet.";
    }

    /** Legend lines + reading + source, in display order, skipping blanks. */
    static List<String> block(List<String> legendLines, String reading, String source) {
        List<String> out = new ArrayList<>();
        if (legendLines != null) {
            for (String line : legendLines) if (line != null && !line.isEmpty()) out.add(line);
        }
        if (reading != null && !reading.isEmpty()) out.add(reading);
        if (source != null && !source.isEmpty()) out.add(source);
        return out;
    }

    /** Lines joined for a TextView, one per line. */
    static String joinLines(List<String> lines) {
        if (lines == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            if (line == null || line.isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(line);
        }
        return sb.toString();
    }
}
