package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Metrica Sports sample format importer (Lane 9): the wide 25 fps tracking
 * CSVs (one per team) plus the synchronised events CSV.
 *
 * <p><b>Licence:</b> the Metrica sample ships with no licence file (README
 * asks for acknowledgement only). This importer exists for format testing and
 * the owner's personal, unpublished use. Nothing from the sample is bundled
 * with the app, and {@link #licenceLabel} must be shown wherever imported
 * Metrica data is displayed. Do not redistribute imported data.
 *
 * <p><b>Format</b> (as published): three header rows — team name repeated,
 * jersey numbers, then {@code Period,Frame,Time [s],Player11,,...,Ball,} —
 * then one row per frame with normalised 0..1 coordinates (top-left origin,
 * y down), {@code NaN} for missing. Events CSV:
 * {@code Team,Type,Subtype,Period,Start Frame,End Frame,From,To,Start X,
 * Start Y,End X,End Y} with the same normalised coordinates; event time is
 * start frame / 25 fps, so events are frame-anchored for {@link ReplaySync}.
 *
 * <p><b>Malformed input:</b> {@link #inspect} counts readable vs
 * skipped rows per file before import; {@link #refusalReason} refuses
 * structurally unusable files with those counts instead of importing
 * an empty or silently partial match. Partially malformed files that
 * still import report their skipped counts — rows are never dropped
 * without a number attached.
 *
 * <p><b>Frame cap:</b> a full match at 25 fps is ~135k frames; the replay
 * window cap is {@link TrackingImport#MAX_FRAMES}. Longer input is
 * stride-downsampled (every Nth frame) and the stride is reported — frames
 * are never silently dropped.
 */
public final class MetricaImport {

    public static final double FPS = 25.0;

    private MetricaImport() {}

    public static final class Result {
        public final TrackedMatch match;
        public final List<TrackingFrame> frames;
        public final List<TrackingEvent> events;
        /** 1 = every frame kept; 18 = every 18th frame kept. */
        public final int stride;
        public final int sourceFrames;

        Result(TrackedMatch match, List<TrackingFrame> frames,
               List<TrackingEvent> events, int stride, int sourceFrames) {
            this.match = match;
            this.frames = frames;
            this.events = events;
            this.stride = stride;
            this.sourceFrames = sourceFrames;
        }

        public String capNote(boolean german) {
            if (stride <= 1) {
                return german
                        ? sourceFrames + " Frames bei 25 fps, alle übernommen."
                        : sourceFrames + " frames at 25 fps, all kept.";
            }
            return german
                    ? String.format(Locale.GERMAN,
                            "%d Quell-Frames über der Replay-Grenze (%d): jeder %d. "
                                    + "Frame übernommen (effektiv %.1f fps).",
                            sourceFrames, TrackingImport.MAX_FRAMES, stride,
                            FPS / stride)
                    : String.format(Locale.ROOT,
                            "%d source frames over the replay cap (%d): every %dth "
                                    + "frame kept (effective %.1f fps).",
                            sourceFrames, TrackingImport.MAX_FRAMES, stride,
                            FPS / stride);
        }
    }

    public static String licenceLabel(boolean german) {
        return german
                ? "Metrica-Beispieldaten: Lizenz ungeklärt — nur persönlicher "
                        + "Gebrauch/Format-Test, nicht bündeln oder weitergeben."
                : "Metrica sample data: licence unclear — personal use / format "
                        + "testing only, do not bundle or redistribute.";
    }

    private static final class TeamFile {
        String teamName = "";
        final List<String> playerIds = new ArrayList<>();
        final Map<Long, double[]> rows = new LinkedHashMap<>(); // frame -> flat xy + ball
        final Map<Long, Integer> periods = new LinkedHashMap<>();
        final Map<Long, Double> times = new LinkedHashMap<>();
        boolean hasBall;
    }

    /**
     * Import the two tracking CSVs and (optionally) the events CSV.
     * {@code eventsCsv} may be null/empty. Home attacks +x in period 1 is
     * ASSUMED (the sample does not state it in the CSVs) and labelled as such
     * in the match metadata snapshot text.
     */
    public static Result importSample(String homeCsv, String awayCsv, String eventsCsv,
                                      String gameLabel) {
        TeamFile home = parseTeamFile(homeCsv, "home");
        TeamFile away = parseTeamFile(awayCsv, "away");
        List<TrackedPlayer> players = new ArrayList<>();
        for (String id : home.playerIds) {
            players.add(new TrackedPlayer(id, TeamSide.HOME, "home", jersey(id),
                    id, "", true));
        }
        for (String id : away.playerIds) {
            players.add(new TrackedPlayer(id, TeamSide.AWAY, "away", jersey(id),
                    id, "", true));
        }
        List<Long> frameIds = new ArrayList<>(home.rows.keySet());
        frameIds.retainAll(away.rows.keySet());
        frameIds.sort(Long::compareTo);
        int sourceFrames = frameIds.size();
        int stride = Math.max(1,
                (int) Math.ceil(sourceFrames / (double) TrackingImport.MAX_FRAMES));
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < frameIds.size(); i += stride) {
            long frameId = frameIds.get(i);
            Map<String, TrackedObject> objects = new LinkedHashMap<>();
            addObjects(objects, home, frameId);
            addObjects(objects, away, frameId);
            TrackedObject ball = ballOf(home, frameId);
            if (ball == null) ball = ballOf(away, frameId);
            frames.add(new TrackingFrame(frameId,
                    home.times.getOrDefault(frameId, frameId / FPS),
                    home.periods.getOrDefault(frameId, 1),
                    objects, ball, null, null));
        }
        SnapshotInfo snapshot = new SnapshotInfo(TrackingSource.METRICA_CSV,
                "Metrica sample (home attacks +x in period 1 ASSUMED)",
                "", "", "licence unclear", licenceLabel(false), "");
        TrackedMatch match = new TrackedMatch(TrackingSource.METRICA_CSV,
                gameLabel == null ? "metrica-sample" : gameLabel,
                home.teamName.isEmpty() ? "Home" : home.teamName,
                away.teamName.isEmpty() ? "Away" : away.teamName,
                "home", "away", "", null, null, Pitch.STANDARD, players,
                FPS / stride, AttackDirection.PLUS_X, snapshot);
        List<TrackingEvent> events = parseEvents(eventsCsv);
        return new Result(match, frames, events, stride, sourceFrames);
    }


    // ------------------------------------------------------- diagnostics --

    /** Row-level counts for one import attempt; nothing is silently dropped. */
    public static final class Diagnostics {
        public final int homePlayers;
        public final int awayPlayers;
        public final int homeRows;
        public final int homeSkippedRows;
        public final int awayRows;
        public final int awaySkippedRows;
        /** Frame ids present in both team files. */
        public final int sharedFrames;
        public final boolean eventsSupplied;
        /** Events header carries the columns the parser needs. */
        public final boolean eventsHeaderOk;
        public final int eventRows;
        public final int eventsKept;
        public final int eventSkippedRows;

        Diagnostics(int homePlayers, int awayPlayers, int homeRows,
                    int homeSkippedRows, int awayRows, int awaySkippedRows,
                    int sharedFrames, boolean eventsSupplied,
                    boolean eventsHeaderOk, int eventRows, int eventsKept,
                    int eventSkippedRows) {
            this.homePlayers = homePlayers;
            this.awayPlayers = awayPlayers;
            this.homeRows = homeRows;
            this.homeSkippedRows = homeSkippedRows;
            this.awayRows = awayRows;
            this.awaySkippedRows = awaySkippedRows;
            this.sharedFrames = sharedFrames;
            this.eventsSupplied = eventsSupplied;
            this.eventsHeaderOk = eventsHeaderOk;
            this.eventRows = eventRows;
            this.eventsKept = eventsKept;
            this.eventSkippedRows = eventSkippedRows;
        }

        /** Skipped-row note for the import reading; "" when nothing skipped. */
        public String skippedNote(boolean german) {
            int skipped = homeSkippedRows + awaySkippedRows + eventSkippedRows;
            if (skipped == 0) return "";
            return german
                    ? "Übersprungene fehlerhafte Zeilen: Heim "
                            + homeSkippedRows + ", Auswärts " + awaySkippedRows
                            + ", Ereignisse " + eventSkippedRows + "."
                    : "Skipped malformed rows: home " + homeSkippedRows
                            + ", away " + awaySkippedRows + ", events "
                            + eventSkippedRows + ".";
        }
    }

    /** Events parse with the counts behind it. */
    public static final class EventParse {
        public final List<TrackingEvent> events;
        public final boolean headerOk;
        public final int rows;
        public final int skippedRows;

        EventParse(List<TrackingEvent> events, boolean headerOk, int rows,
                   int skippedRows) {
            this.events = events;
            this.headerOk = headerOk;
            this.rows = rows;
            this.skippedRows = skippedRows;
        }
    }

    private static final class TeamScan {
        int players;
        int rows;
        int skippedRows;
        final Set<Long> frameIds = new LinkedHashSet<>();
    }

    /**
     * Lightweight pre-import scan: header shape + per-file row counts +
     * shared frames + event counts, without building frame objects.
     * Row readability mirrors {@link #parseTeamFile} (a row counts when
     * its frame cell parses), so the counts match what import would do.
     */
    public static Diagnostics inspect(String homeCsv, String awayCsv,
                                      String eventsCsv) {
        TeamScan home = scanTeamFile(homeCsv);
        TeamScan away = scanTeamFile(awayCsv);
        int shared = 0;
        for (Long id : home.frameIds) {
            if (away.frameIds.contains(id)) shared++;
        }
        boolean supplied = eventsCsv != null && !eventsCsv.trim().isEmpty();
        EventParse events = supplied
                ? parseEventsDetailed(eventsCsv)
                : new EventParse(new ArrayList<>(), true, 0, 0);
        return new Diagnostics(home.players, away.players, home.rows,
                home.skippedRows, away.rows, away.skippedRows, shared,
                supplied, events.headerOk, events.rows, events.events.size(),
                events.skippedRows);
    }

    private static TeamScan scanTeamFile(String csv) {
        TeamScan scan = new TeamScan();
        if (csv == null || csv.trim().isEmpty()) return scan;
        String[] lines = csv.split("\\r?\\n");
        if (lines.length < 4) return scan;
        String[] header = split(lines[2]);
        for (int col = 3; col < header.length; col++) {
            String name = header[col].trim();
            if (!name.isEmpty() && !name.equalsIgnoreCase("Ball")) {
                scan.players++;
            }
        }
        for (int li = 3; li < lines.length; li++) {
            if (lines[li].trim().isEmpty()) continue;
            String frameCell = nthCell(lines[li], 1);
            Double frame = frameCell == null
                    ? null : PitchMapping.parseFiniteDouble(frameCell);
            if (frame == null) {
                scan.skippedRows++;
            } else {
                scan.rows++;
                scan.frameIds.add(Math.round(frame));
            }
        }
        return scan;
    }

    /** nth comma-separated cell without splitting the whole wide row. */
    private static String nthCell(String line, int index) {
        int start = 0;
        for (int i = 0; i < index; i++) {
            int comma = line.indexOf(',', start);
            if (comma < 0) return null;
            start = comma + 1;
        }
        int end = line.indexOf(',', start);
        return (end < 0 ? line.substring(start) : line.substring(start, end))
                .trim();
    }

    /**
     * "" when the files are importable; otherwise the refusal with the
     * counts behind it and the next step. Refuses only structurally
     * unusable input — a team file with no players/rows, no shared
     * frames, or an events file whose header/rows yield no events at
     * all. Partially malformed input imports and reports skipped
     * counts via {@link Diagnostics#skippedNote}.
     */
    public static String refusalReason(Diagnostics d, boolean german) {
        if (d.homePlayers == 0 || d.awayPlayers == 0
                || d.homeRows == 0 || d.awayRows == 0) {
            return german
                    ? "Import abgelehnt: Heim " + d.homePlayers + " Spieler/"
                            + d.homeRows + " lesbare Zeilen, Auswärts "
                            + d.awayPlayers + " Spieler/" + d.awayRows
                            + " lesbare Zeilen. Nächster Schritt: die "
                            + "Tracking-CSVs mit den drei Kopfzeilen "
                            + "(Team, Trikotnummern, Period/Frame/Time) wählen."
                    : "Import refused: home " + d.homePlayers + " players/"
                            + d.homeRows + " readable rows, away "
                            + d.awayPlayers + " players/" + d.awayRows
                            + " readable rows. Next: pick the tracking CSVs "
                            + "with their three header rows (team, jersey "
                            + "numbers, Period/Frame/Time).";
        }
        if (d.sharedFrames == 0) {
            return german
                    ? "Import abgelehnt: 0 gemeinsame Frames (Heim "
                            + d.homeRows + " Zeilen, Auswärts " + d.awayRows
                            + " Zeilen). Nächster Schritt: prüfen, ob beide "
                            + "Dateien zum selben Spiel gehören."
                    : "Import refused: 0 shared frames (home " + d.homeRows
                            + " rows, away " + d.awayRows + " rows). Next: "
                            + "check both files belong to the same match.";
        }
        if (d.eventsSupplied && !d.eventsHeaderOk) {
            return german
                    ? "Import abgelehnt: der Ereignisse-Datei fehlen "
                            + "Pflichtspalten (Team/Type/Period/Start Frame). "
                            + "Nächster Schritt: die Ereignisse-CSV wählen "
                            + "oder den Schritt überspringen (nur Tracking)."
                    : "Import refused: the events file is missing required "
                            + "columns (Team/Type/Period/Start Frame). Next: "
                            + "pick the events CSV, or skip that step for "
                            + "tracking only.";
        }
        if (d.eventsSupplied && d.eventsKept == 0) {
            return german
                    ? "Import abgelehnt: 0 von " + d.eventRows
                            + " Ereigniszeilen lesbar (" + d.eventSkippedRows
                            + " übersprungen). Nächster Schritt: Ereignisse-"
                            + "Datei prüfen oder ohne sie importieren."
                    : "Import refused: 0 of " + d.eventRows
                            + " event rows readable (" + d.eventSkippedRows
                            + " skipped). Next: check the events file, or "
                            + "import without it.";
        }
        return "";
    }

    /** Team name from the first header row; "" when the file has none. */
    public static String teamNameOf(String csv) {
        if (csv == null || csv.trim().isEmpty()) return "";
        String firstLine = csv.split("\\r?\\n", 2)[0];
        String[] teamRow = split(firstLine);
        return teamRow.length > 3 ? teamRow[3].trim() : "";
    }

    private static Integer jersey(String playerId) {
        String digits = playerId.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return null;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void addObjects(Map<String, TrackedObject> objects,
                                   TeamFile file, long frameId) {
        double[] row = file.rows.get(frameId);
        if (row == null) return;
        for (int p = 0; p < file.playerIds.size(); p++) {
            double u = row[p * 2];
            double v = row[p * 2 + 1];
            if (!Double.isFinite(u) || !Double.isFinite(v)) continue;
            objects.put(file.playerIds.get(p), new TrackedObject(
                    PitchMapping.metricaToCanonical(u, v), true, null, null));
        }
    }

    private static TrackedObject ballOf(TeamFile file, long frameId) {
        if (!file.hasBall) return null;
        double[] row = file.rows.get(frameId);
        if (row == null) return null;
        double u = row[file.playerIds.size() * 2];
        double v = row[file.playerIds.size() * 2 + 1];
        if (!Double.isFinite(u) || !Double.isFinite(v)) return null;
        return new TrackedObject(PitchMapping.metricaToCanonical(u, v),
                true, null, null);
    }

    private static TeamFile parseTeamFile(String csv, String side) {
        TeamFile file = new TeamFile();
        if (csv == null || csv.trim().isEmpty()) return file;
        String[] lines = csv.split("\\r?\\n");
        if (lines.length < 4) return file;
        String[] teamRow = split(lines[0]);
        if (teamRow.length > 3 && !teamRow[3].trim().isEmpty()) {
            file.teamName = teamRow[3].trim();
        }
        String[] header = split(lines[2]);
        // Columns 0..2 are Period/Frame/Time; then x/y pairs per player, ball last.
        List<Integer> playerColumns = new ArrayList<>();
        for (int col = 3; col < header.length; col++) {
            String name = header[col].trim();
            if (name.isEmpty()) continue;
            if (name.equalsIgnoreCase("Ball")) {
                file.hasBall = true;
                playerColumns.add(col); // ball pair, handled after players
            } else {
                file.playerIds.add(side + "-" + name);
                playerColumns.add(col);
            }
        }
        int pairs = playerColumns.size();
        for (int li = 3; li < lines.length; li++) {
            if (lines[li].trim().isEmpty()) continue;
            String[] cells = split(lines[li]);
            if (cells.length < 3) continue;
            Double frame = PitchMapping.parseFiniteDouble(cells[1]);
            if (frame == null) continue;
            long frameId = Math.round(frame);
            Double period = PitchMapping.parseFiniteDouble(cells[0]);
            Double time = PitchMapping.parseFiniteDouble(cells[2]);
            file.periods.put(frameId, period == null ? 1 : (int) Math.round(period));
            file.times.put(frameId, time == null ? frameId / FPS : time);
            double[] row = new double[pairs * 2];
            for (int p = 0; p < pairs; p++) {
                int col = playerColumns.get(p);
                Double u = col < cells.length
                        ? PitchMapping.parseFiniteDouble(cells[col]) : null;
                Double v = col + 1 < cells.length
                        ? PitchMapping.parseFiniteDouble(cells[col + 1]) : null;
                row[p * 2] = u == null ? Double.NaN : u;
                row[p * 2 + 1] = v == null ? Double.NaN : v;
            }
            file.rows.put(frameId, row);
        }
        return file;
    }

    /** Events CSV → frame-anchored TrackingEvents (time = start frame / 25). */
    public static List<TrackingEvent> parseEvents(String csv) {
        return parseEventsDetailed(csv).events;
    }

    /**
     * Events CSV with counts: rows seen, rows skipped (no event type),
     * and whether the header carries Team/Type/Period/Start Frame.
     * A missing header column means no event can be frame-anchored
     * honestly, so callers refuse rather than guess.
     */
    public static EventParse parseEventsDetailed(String csv) {
        List<TrackingEvent> events = new ArrayList<>();
        if (csv == null || csv.trim().isEmpty()) {
            return new EventParse(events, true, 0, 0);
        }
        String[] lines = csv.split("\\r?\\n");
        Map<String, Integer> header = new LinkedHashMap<>();
        String[] head = split(lines[0]);
        for (int i = 0; i < head.length; i++) header.put(head[i].trim(), i);
        boolean headerOk = header.containsKey("Team")
                && header.containsKey("Type")
                && header.containsKey("Period")
                && header.containsKey("Start Frame");
        int rows = 0;
        int skipped = 0;
        int n = 0;
        for (int li = 1; li < lines.length; li++) {
            if (lines[li].trim().isEmpty()) continue;
            rows++;
            String[] cells = split(lines[li]);
            String type = cell(cells, header, "Type");
            if (type == null || type.isEmpty()) {
                skipped++;
                continue;
            }
            Double period = PitchMapping.parseFiniteDouble(cell(cells, header, "Period"));
            Double startFrame = PitchMapping.parseFiniteDouble(
                    cell(cells, header, "Start Frame"));
            Double endFrame = PitchMapping.parseFiniteDouble(
                    cell(cells, header, "End Frame"));
            String team = cell(cells, header, "Team");
            TeamSide side = team == null ? null
                    : team.equalsIgnoreCase("Home") ? TeamSide.HOME
                    : team.equalsIgnoreCase("Away") ? TeamSide.AWAY : null;
            PitchPoint start = point(cell(cells, header, "Start X"),
                    cell(cells, header, "Start Y"));
            PitchPoint end = point(cell(cells, header, "End X"),
                    cell(cells, header, "End Y"));
            long startId = startFrame == null ? -1 : Math.round(startFrame);
            events.add(new TrackingEvent("metrica-event-" + (++n),
                    period == null ? 1 : (int) Math.round(period),
                    startId < 0 ? 0 : startId / FPS,
                    type, cell(cells, header, "Subtype"), side,
                    cell(cells, header, "From"), null, start, end,
                    startId < 0 ? null : startId,
                    endFrame == null ? null : Math.round(endFrame)));
        }
        return new EventParse(events, headerOk, rows, skipped);
    }

    private static PitchPoint point(String u, String v) {
        Double uu = PitchMapping.parseFiniteDouble(u);
        Double vv = PitchMapping.parseFiniteDouble(v);
        if (uu == null || vv == null) return null;
        return PitchMapping.metricaToCanonical(uu, vv);
    }

    private static String[] split(String line) {
        return line.split(",", -1);
    }

    private static String cell(String[] cells, Map<String, Integer> header, String name) {
        Integer index = header.get(name);
        if (index == null || index >= cells.length) return null;
        String value = cells[index].trim();
        return value.isEmpty() ? null : value;
    }
}
