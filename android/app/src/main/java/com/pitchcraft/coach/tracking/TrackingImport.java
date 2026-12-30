package com.pitchcraft.coach.tracking;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * User-supplied tracking import (D-10, solve-partials 22 Dec 2026):
 * converts a file the owner picked into the app's clip contract
 * ({@link PitchReplayClip#CONTRACT}) so the existing replay viewer and
 * analytics can show it. Three honest inputs, nothing invented:
 *
 * <ul>
 *   <li>a trequo.tracking-clip/1 JSON (validated by PitchReplayClip);</li>
 *   <li>a long-format CSV with header {@code frame,team,player,x,y}
 *       (optional {@code t} seconds, optional {@code period} 1..5):
 *       team is home/away/ball, x/y are
 *       metres in the canonical centre-origin frame (x in [-52.5,52.5],
 *       y in [-34,34]). Coordinates outside the pitch are refused, not
 *       clamped silently. Without {@code t}, fps is ASSUMED 25 and the
 *       reading says so;</li>
 *   <li>IDSSE positions already parsed by {@link IdsseParser} (bundled
 *       teaching snippets or a user file with its matchinformation):
 *       team sides come from the match metadata, fps 25 (DFL TRACAB).</li>
 * </ul>
 *
 * No feed is bundled or fetched here: a commercial tracking feed still
 * needs a licence this personal build does not have, and event data is
 * never relabelled as tracking. Caps: {@link #MAX_FRAMES} frames and
 * {@link #MAX_ROWS} CSV rows, refused with counts above them.
 */
public final class TrackingImport {

    public static final int MAX_FRAMES = 7500;
    public static final int MAX_ROWS = 200000;
    public static final double ASSUMED_CSV_FPS = 25.0;
    /** Leading CSV comment written by tools/tracking/ exports. */
    public static final String BROADCAST_CSV_MARKER = "# source: trequo-broadcast-cv";
    /** Source line stored in the clip for broadcast-pipeline CSVs. */
    public static final String BROADCAST_SOURCE =
            "Trequo broadcast CV estimate (personal use) - "
                    + "single-camera estimate, not GPS or measured tracking";

    private TrackingImport() {
    }

    /** Converted clip plus the contract JSON to persist and a reading. */
    public static final class Result {
        public final PitchReplayClip.Clip clip;
        public final String json;
        public final String reading;
        /** Summary card (frames, players, coverage, provenance, gates). */
        public final TrackingImportSummary.Summary summary;

        Result(PitchReplayClip.Clip clip, String json, String reading) {
            this.clip = clip;
            this.json = json;
            this.reading = reading;
            this.summary = TrackingImportSummary.of(clip);
        }
    }

    /** Validate a user-picked clip-contract JSON file. */
    public static Result fromClipJson(String json, String fileLabel) {
        PitchReplayClip.Clip clip = PitchReplayClip.parse(json);
        return new Result(clip, json,
                "Imported tracking clip " + label(fileLabel) + ". "
                        + TrackingImportSummary.of(clip).headlineEn()
                        + "\nTracking data, not event data.");
    }

    /**
     * Long-format CSV: header frame,team,player,x,y[,t]. One row per
     * object per frame. Throws IllegalArgumentException with the line
     * number on malformed input — a partial import is never stored.
     */
    public static Result fromCsv(String csv, String fileLabel) {
        if (csv == null || csv.trim().isEmpty()) {
            throw new IllegalArgumentException("tracking CSV is empty");
        }
        String[] lines = csv.split("\\r?\\n");
        // Broadcast pipeline CSVs start with a "# source:" comment so
        // the clip is labelled a CV estimate, never measured tracking.
        boolean broadcast = false;
        int headerLine = 0;
        while (headerLine < lines.length
                && lines[headerLine].trim().startsWith("#")) {
            if (lines[headerLine].trim().equals(BROADCAST_CSV_MARKER)) {
                broadcast = true;
            }
            headerLine++;
        }
        if (headerLine >= lines.length) {
            throw new IllegalArgumentException("tracking CSV has no header row");
        }
        String[] header = splitRow(lines[headerLine]);
        Map<String, Integer> col = new LinkedHashMap<>();
        for (int i = 0; i < header.length; i++) {
            col.put(header[i].trim().toLowerCase(Locale.ROOT), i);
        }
        for (String required : new String[]{"frame", "team", "player", "x", "y"}) {
            if (!col.containsKey(required)) {
                throw new IllegalArgumentException(
                        "tracking CSV header must contain frame,team,player,x,y"
                                + " (missing " + required + ")");
            }
        }
        boolean hasTime = col.containsKey("t");
        boolean hasConfidence = col.containsKey("confidence");
        boolean hasObserved = col.containsKey("observed");
        boolean hasPeriod = col.containsKey("period");
        TreeMap<Long, List<String[]>> byFrame = new TreeMap<>();
        Map<Long, Double> timeByFrame = new LinkedHashMap<>();
        Map<Long, Integer> periodByFrame = new LinkedHashMap<>();
        Map<String, String> teamByPlayer = new LinkedHashMap<>();
        java.util.Set<String> seenFramePlayer = new java.util.HashSet<>();
        int rows = 0;
        for (int ln = headerLine + 1; ln < lines.length; ln++) {
            String line = lines[ln].trim();
            if (line.isEmpty()) continue;
            rows++;
            if (rows > MAX_ROWS) {
                throw new IllegalArgumentException("tracking CSV has more than "
                        + MAX_ROWS + " rows; split the file or shorten the window");
            }
            String[] cells = splitRow(line);
            try {
                long frame = Long.parseLong(cell(cells, col.get("frame")).trim());
                String team = cell(cells, col.get("team")).trim()
                        .toLowerCase(Locale.ROOT);
                String player = cell(cells, col.get("player")).trim();
                double x = Double.parseDouble(cell(cells, col.get("x")).trim());
                double y = Double.parseDouble(cell(cells, col.get("y")).trim());
                if (!"home".equals(team) && !"away".equals(team)
                        && !"ball".equals(team) && !"referee".equals(team)
                        && !"unknown".equals(team)) {
                    throw new IllegalArgumentException(
                            "team must be home, away, ball, referee or unknown");
                }
                Double confidence = null;
                if (hasConfidence) {
                    confidence = Double.parseDouble(
                            cell(cells, col.get("confidence")).trim());
                    if (!Double.isFinite(confidence) || confidence < 0.0
                            || confidence > 1.0) {
                        throw new IllegalArgumentException(
                                "confidence must be between 0 and 1");
                    }
                }
                boolean observed = true;
                if (hasObserved) {
                    // Visibility is a gate, not a guess: only explicit
                    // true/false spellings count. "no"/"0"/garbage used to
                    // read as observed and pollute every statistic.
                    String raw = cell(cells, col.get("observed")).trim()
                            .toLowerCase(Locale.ROOT);
                    if (raw.equals("true") || raw.equals("1") || raw.equals("yes")) {
                        observed = true;
                    } else if (raw.equals("false") || raw.equals("0")
                            || raw.equals("no")) {
                        observed = false;
                    } else {
                        throw new IllegalArgumentException(
                                "observed must be true or false, got '" + raw + "'");
                    }
                }
                int period = 1;
                if (hasPeriod) {
                    period = Integer.parseInt(
                            cell(cells, col.get("period")).trim());
                    if (period < ReplaySync.MIN_PERIOD
                            || period > ReplaySync.MAX_PERIOD) {
                        throw new IllegalArgumentException("period " + period
                                + " is outside " + ReplaySync.MIN_PERIOD + ".."
                                + ReplaySync.MAX_PERIOD);
                    }
                    Integer knownPeriod = periodByFrame.putIfAbsent(frame, period);
                    if (knownPeriod != null && knownPeriod != period) {
                        throw new IllegalArgumentException("frame " + frame
                                + " carries two periods (" + knownPeriod
                                + " and " + period + ")");
                    }
                }
                if (!seenFramePlayer.add(frame + ":" + player)) {
                    throw new IllegalArgumentException("duplicate row for player '"
                            + player + "' in frame " + frame);
                }
                String knownTeam = teamByPlayer.putIfAbsent(player, team);
                if (knownTeam != null && !knownTeam.equals(team)) {
                    throw new IllegalArgumentException("player '" + player
                            + "' appears for both " + knownTeam + " and " + team
                            + " — identity/team flip refused");
                }
                if (player.isEmpty()) {
                    throw new IllegalArgumentException("player is empty");
                }
                if (!Double.isFinite(x) || !Double.isFinite(y)
                        || Math.abs(x) > 52.5 || Math.abs(y) > 34.0) {
                    throw new IllegalArgumentException("x,y must be metres in "
                            + "the centre-origin frame (x ±52.5, y ±34); got "
                            + x + "," + y);
                }
                byFrame.computeIfAbsent(frame, k -> new ArrayList<>())
                        .add(new String[]{team, player,
                                String.valueOf(x), String.valueOf(y),
                                confidence == null ? ""
                                        : String.valueOf(confidence),
                                String.valueOf(observed)});
                if (hasTime) {
                    double t = Double.parseDouble(cell(cells, col.get("t")).trim());
                    if (!Double.isFinite(t) || t < 0) {
                        throw new IllegalArgumentException(
                                "t must be finite seconds >= 0, got " + t);
                    }
                    Double knownT = timeByFrame.putIfAbsent(frame, t);
                    if (knownT != null && Math.abs(knownT - t) > 1e-6) {
                        throw new IllegalArgumentException("frame " + frame
                                + " carries two timestamps (" + knownT
                                + " and " + t + ")");
                    }
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "tracking CSV line " + (ln + 1) + " is not numeric");
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(
                        "tracking CSV line " + (ln + 1) + ": " + e.getMessage());
            }
        }
        if (byFrame.isEmpty()) {
            throw new IllegalArgumentException("tracking CSV has no data rows");
        }
        if (byFrame.size() > MAX_FRAMES) {
            throw new IllegalArgumentException("tracking CSV has "
                    + byFrame.size() + " frames (cap " + MAX_FRAMES
                    + "); shorten the window");
        }
        // Sampling audit with counts: period order, timestamp order inside a
        // period, median fps (not the first two frames, which one bad row
        // could poison), missing frame numbers and irregular steps.
        List<Long> orderedKeys = new ArrayList<>(byFrame.keySet());
        int lastPeriodSeen = 1;
        for (Long key : orderedKeys) {
            int period = periodByFrame.getOrDefault(key, 1);
            if (period < lastPeriodSeen) {
                throw new IllegalArgumentException("period goes backwards at "
                        + "frame " + key + " (" + period + " after "
                        + lastPeriodSeen + ")");
            }
            lastPeriodSeen = period;
        }
        long missingFrameNumbers = orderedKeys.isEmpty() ? 0
                : (orderedKeys.get(orderedKeys.size() - 1) - orderedKeys.get(0) + 1)
                        - orderedKeys.size();
        double fps = ASSUMED_CSV_FPS;
        int irregularSteps = 0;
        if (hasTime && byFrame.size() > 1) {
            List<Double> rates = new ArrayList<>();
            for (int i = 1; i < orderedKeys.size(); i++) {
                long prev = orderedKeys.get(i - 1);
                long cur = orderedKeys.get(i);
                if (!periodByFrame.getOrDefault(prev, 1)
                        .equals(periodByFrame.getOrDefault(cur, 1))) {
                    continue;
                }
                double dt = timeByFrame.get(cur) - timeByFrame.get(prev);
                long df = cur - prev;
                if (dt <= 0) {
                    throw new IllegalArgumentException("timestamps do not "
                            + "increase inside a period (frame " + prev + " t="
                            + timeByFrame.get(prev) + ", frame " + cur + " t="
                            + timeByFrame.get(cur) + ")");
                }
                if (df > 0) rates.add(df / dt);
            }
            if (!rates.isEmpty()) {
                java.util.Collections.sort(rates);
                fps = rates.get(rates.size() / 2);
                if (fps < PitchReplayClip.MIN_FPS || fps > PitchReplayClip.MAX_FPS) {
                    throw new IllegalArgumentException("median sampling rate "
                            + trim(fps) + " fps is outside the credible range "
                            + PitchReplayClip.MIN_FPS + ".."
                            + PitchReplayClip.MAX_FPS + " — check t units");
                }
                for (double rate : rates) {
                    if (rate < fps * 0.5 || rate > fps * 2.0) irregularSteps++;
                }
            }
        }
        final long missingFramesFinal = missingFrameNumbers;
        final int irregularStepsFinal = irregularSteps;
        List<FrameTracks> frames = new ArrayList<>();
        long first = byFrame.firstKey();
        for (Map.Entry<Long, List<String[]>> en : byFrame.entrySet()) {
            FrameTracks ft = new FrameTracks();
            ft.frame = (int) (en.getKey() - first);
            ft.period = periodByFrame.getOrDefault(en.getKey(), 1);
            // Period clock: t is rebased only inside the first period; a
            // later period keeps its own clock (the clip parser allows the
            // reset at a period boundary and nowhere else).
            ft.t = hasTime && timeByFrame.containsKey(en.getKey())
                    ? (ft.period == periodByFrame.getOrDefault(first, 1)
                            ? timeByFrame.get(en.getKey())
                                    - timeByFrame.getOrDefault(first, 0.0)
                            : timeByFrame.get(en.getKey()))
                    : ft.frame / fps;
            for (String[] row : en.getValue()) {
                ft.tracks.add(new Track(row[0], row[1],
                        Double.parseDouble(row[2]), Double.parseDouble(row[3]),
                        Boolean.parseBoolean(row[5]),
                        row[4].isEmpty() ? null : Double.valueOf(row[4])));
            }
            frames.add(ft);
        }
        String source = broadcast ? BROADCAST_SOURCE
                : "User-imported tracking CSV " + label(fileLabel);
        String json = toClipJson("Home", "Away", fps, source, frames,
                "imported_unknown", null);
        PitchReplayClip.Clip clip = PitchReplayClip.parse(json);
        return new Result(clip, json,
                "Imported tracking CSV " + label(fileLabel) + ": "
                        + frames.size() + " frames, " + rows + " rows at "
                        + trim(fps) + " fps"
                        + (hasTime ? " (from the t column)"
                                : " (fps ASSUMED 25 — no t column)")
                        + ". Coordinates read as centre-origin metres. "
                        + " Sampling: " + missingFramesFinal
                        + " missing frame number(s), " + irregularStepsFinal
                        + " irregular step(s) (gaps are reported, never "
                        + "interpolated). "
                        + (broadcast
                                ? "Broadcast estimate, not GPS: single-camera "
                                        + "positions, hand calibration, identities "
                                        + "can switch under occlusion; treat "
                                        + "speed/distance as approximate. "
                                : "")
                        + "Tracking data, not event data.\n"
                        + TrackingImportSummary.of(clip).headlineEn());
    }

    /**
     * IDSSE positions (bundled snippet or user file) with match
     * metadata: sides and names from the metadata, fps 25.
     */
    public static Result fromIdsse(IdsseParser.MatchMeta meta,
                                   List<TrackingFrame> frames,
                                   String sourceLabel) {
        if (meta == null || frames == null || frames.isEmpty()) {
            throw new IllegalArgumentException("IDSSE import has no frames");
        }
        if (frames.size() > MAX_FRAMES) {
            throw new IllegalArgumentException("IDSSE import has "
                    + frames.size() + " frames (cap " + MAX_FRAMES
                    + "); shorten the window");
        }
        List<FrameTracks> out = new ArrayList<>();
        int firstPeriod = frames.get(0).period;
        double firstTime = frames.get(0).timeSeconds;
        int droppedUnknown = 0;
        int droppedNoPoint = 0;
        for (TrackingFrame frame : frames) {
            FrameTracks ft = new FrameTracks();
            // Sequential clip frames: provider frame numbers can repeat or
            // jump across periods; period + period clock carry the truth.
            ft.frame = out.size();
            ft.period = frame.period;
            ft.t = frame.period == firstPeriod
                    ? frame.timeSeconds - firstTime : frame.timeSeconds;
            for (Map.Entry<String, TrackedObject> en : frame.players.entrySet()) {
                TrackedPlayer player = meta.playersByPersonId.get(en.getKey());
                if (player == null) {
                    droppedUnknown++;
                    continue;
                }
                if (en.getValue() == null || en.getValue().point == null) {
                    droppedNoPoint++;
                    continue;
                }
                ft.tracks.add(new Track(
                        player.team == TeamSide.HOME ? "home" : "away",
                        en.getKey(), en.getValue().point.x,
                        en.getValue().point.y, en.getValue().isDetected, null));
            }
            if (frame.ball != null && frame.ball.point != null) {
                ft.tracks.add(new Track("ball", "ball", frame.ball.point.x,
                        frame.ball.point.y, frame.ball.isDetected, null));
            }
            if (!ft.tracks.isEmpty()) out.add(ft);
        }
        final int droppedUnknownFinal = droppedUnknown;
        final int droppedNoPointFinal = droppedNoPoint;
        if (out.isEmpty()) {
            throw new IllegalArgumentException(
                    "IDSSE import has no located players");
        }
        String source = "IDSSE (DFL / TRACAB) " + label(sourceLabel)
                + " — CC BY 4.0, credit the DFL";
        String json = toClipJson(meta.homeTeamName, meta.awayTeamName, 25.0,
                source, out, "measured_feed", "IDSSE (DFL / TRACAB)");
        PitchReplayClip.Clip clip = PitchReplayClip.parse(json);
        return new Result(clip, json,
                "Imported IDSSE tracking " + label(sourceLabel) + ": "
                        + out.size() + " frames at 25 fps, "
                        + meta.homeTeamName + " v " + meta.awayTeamName
                        + ". Dropped " + droppedUnknownFinal
                + " position(s) with no match-metadata player and "
                + droppedNoPointFinal + " with no point (counted, never "
                + "placed on a guessed team). CC BY 4.0 (DFL). A window, "
                + "not a full match, "
                        + "unless the file says otherwise. Tracking data, "
                        + "not event data.\n"
                        + TrackingImportSummary.of(clip).headlineEn());
    }

    private static final class Track {
        final String role;
        final String playerKey;
        final double x;
        final double y;
        final boolean observed;
        final Double confidence;

        Track(String role, String playerKey, double x, double y,
              boolean observed, Double confidence) {
            this.role = role;
            this.playerKey = playerKey;
            this.x = x;
            this.y = y;
            this.observed = observed;
            this.confidence = confidence;
        }
    }

    private static final class FrameTracks {
        int frame;
        int period = 1;
        double t;
        final List<Track> tracks = new ArrayList<>();
    }

    /** Build clip-contract JSON; track ids are stable per player key. */
    private static String toClipJson(String home, String away, double fps,
                                     String source, List<FrameTracks> frames,
                                     String provenanceKind, String producer) {
        try {
            JSONObject root = new JSONObject();
            root.put("contract", PitchReplayClip.CONTRACT);
            root.put("fromContract", PitchReplayClip.FROM_CONTRACT);
            root.put("formatVersion", PitchReplayClip.FORMAT_VERSION);
            root.put("fps", fps);
            int nFrames = frames.get(frames.size() - 1).frame + 1;
            root.put("nFrames", nFrames);
            JSONObject pitch = new JSONObject();
            pitch.put("length", PitchReplayClip.PITCH_LENGTH_M);
            pitch.put("width", PitchReplayClip.PITCH_WIDTH_M);
            root.put("pitch", pitch);
            root.put("source", source);
            // Lane D: provenance is written into the stored clip so it
            // survives the round trip and is never re-guessed.
            JSONObject provenance = new JSONObject();
            provenance.put("kind", provenanceKind);
            if (producer != null) provenance.put("producer", producer);
            root.put("provenance", provenance);
            JSONObject homeJson = new JSONObject();
            homeJson.put("name", home == null || home.isEmpty() ? "Home" : home);
            homeJson.put("colour", "#E8B33D");
            root.put("home", homeJson);
            JSONObject awayJson = new JSONObject();
            awayJson.put("name", away == null || away.isEmpty() ? "Away" : away);
            awayJson.put("colour", "#7FB2E5");
            root.put("away", awayJson);
            JSONArray segments = new JSONArray();
            JSONObject segment = new JSONObject();
            segment.put("startFrame", 0);
            segment.put("endFrame", nFrames - 1);
            segment.put("usable", true);
            segments.put(segment);
            root.put("segments", segments);
            Map<String, Integer> ids = new LinkedHashMap<>();
            JSONArray framesJson = new JSONArray();
            for (FrameTracks ft : frames) {
                JSONObject frameJson = new JSONObject();
                frameJson.put("frame", ft.frame);
                frameJson.put("period", ft.period);
                frameJson.put("t", ft.t);
                JSONArray tracks = new JSONArray();
                for (Track track : ft.tracks) {
                    String key = track.role + ":" + track.playerKey;
                    Integer id = ids.get(key);
                    if (id == null) {
                        id = ids.size() + 1;
                        ids.put(key, id);
                    }
                    JSONObject trackJson = new JSONObject();
                    trackJson.put("id", id.intValue());
                    trackJson.put("role", track.role);
                    trackJson.put("x", track.x);
                    trackJson.put("y", track.y);
                    trackJson.put("observed", track.observed);
                    if (track.confidence != null) {
                        trackJson.put("confidence", track.confidence.doubleValue());
                    }
                    tracks.put(trackJson);
                }
                frameJson.put("tracks", tracks);
                framesJson.put(frameJson);
            }
            root.put("frames", framesJson);
            return root.toString();
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "could not build tracking clip: " + e.getMessage());
        }
    }

    private static String[] splitRow(String line) {
        return line.split(",", -1);
    }

    private static String cell(String[] cells, int index) {
        return index >= 0 && index < cells.length ? cells[index] : "";
    }

    private static String label(String fileLabel) {
        return fileLabel == null || fileLabel.trim().isEmpty()
                ? "(unnamed file)" : fileLabel.trim();
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v)
                : String.format(Locale.ROOT, "%.1f", v);
    }
}
