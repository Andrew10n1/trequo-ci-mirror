package com.pitchcraft.coach.tracking;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parser for SkillCorner Open Data (v3 format, Sep 2026).
 *
 * Files per match (GitHub SkillCorner/opendata, `data/matches/<id>/`):
 * - `<id>_match.json` — lineups, pitch size, periods, referees, kits
 * - `<id>_tracking_extrapolated.jsonl` — 10 fps, Git LFS (~90 MB/match)
 * - `<id>_dynamic_events.csv` — dynamic events incl. off-ball runs, EPV
 * - `<id>_phases_of_play.csv` — phases of play with team width/length
 *
 * Verified live 5 Dec 2026 against match 2017461 (Melbourne Victory vs
 * Auckland FC, 2025-05-17): match.json keys, a populated tracking frame
 * (frame 2717), dynamic-events header + rows, phases header + rows.
 * See the tracking lane NOTES.md for the exact verified shapes.
 *
 * The tracking file is ~90 MB: never load it whole. {@link #parseTrackingLines}
 * works on a window of lines (the app fetches a byte range and keeps only
 * complete lines), and {@link #parseTrackingChunk} handles the partial first/last
 * lines of a Range fetch.
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
public final class SkillCornerParser {

    /** Metadata parsed from `<id>_match.json`. */
    public static final class MatchMeta {
        public final String matchId;
        public final String dateIso;
        public final String homeTeamId;
        public final String homeShortName;
        public final String homeName;
        public final String awayTeamId;
        public final String awayShortName;
        public final String awayName;
        public final Integer scoreHome;
        public final Integer scoreAway;
        public final double pitchLength;
        public final double pitchWidth;
        /** e.g. ["left_to_right", "right_to_left"] — period 1 first. */
        public final List<String> homeTeamSide;
        /** period -> (startFrame, endFrame). */
        public final Map<Integer, PeriodRange> periods;
        /** trackable_object id -> player. */
        public final Map<String, TrackedPlayer> playersByTrackableId;
        public final String ballTrackableId;

        public MatchMeta(String matchId, String dateIso, String homeTeamId, String homeShortName,
                         String homeName, String awayTeamId, String awayShortName, String awayName,
                         Integer scoreHome, Integer scoreAway, double pitchLength, double pitchWidth,
                         List<String> homeTeamSide, Map<Integer, PeriodRange> periods,
                         Map<String, TrackedPlayer> playersByTrackableId, String ballTrackableId) {
            this.matchId = matchId;
            this.dateIso = dateIso;
            this.homeTeamId = homeTeamId;
            this.homeShortName = homeShortName;
            this.homeName = homeName;
            this.awayTeamId = awayTeamId;
            this.awayShortName = awayShortName;
            this.awayName = awayName;
            this.scoreHome = scoreHome;
            this.scoreAway = scoreAway;
            this.pitchLength = pitchLength;
            this.pitchWidth = pitchWidth;
            this.homeTeamSide = homeTeamSide;
            this.periods = periods;
            this.playersByTrackableId = playersByTrackableId;
            this.ballTrackableId = ballTrackableId;
        }

        /** Home attack direction in period 1, from `home_team_side`. */
        public AttackDirection homeAttacksPeriod1() {
            String first = homeTeamSide.isEmpty() ? null : homeTeamSide.get(0);
            if ("right_to_left".equals(first)) {
                return AttackDirection.MINUS_X;
            }
            // "left_to_right" — and the documented default when absent.
            return AttackDirection.PLUS_X;
        }

        public TrackedMatch toTrackedMatch(SnapshotInfo snapshot) {
            return new TrackedMatch(
                    TrackingSource.SKILLCORNER,
                    matchId,
                    homeName != null ? homeName : homeShortName,
                    awayName != null ? awayName : awayShortName,
                    homeTeamId,
                    awayTeamId,
                    dateIso,
                    scoreHome,
                    scoreAway,
                    Pitch.STANDARD,
                    new ArrayList<>(playersByTrackableId.values()),
                    10.0,
                    homeAttacksPeriod1(),
                    snapshot);
        }
    }

    private SkillCornerParser() {
    }

    static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    // Public for LaneCBugScanTest (coach package); pure parser helper.
    public static Double parseDoubleOrNull(String text) {
        if (text == null) return null;
        try {
            double v = Double.parseDouble(text.trim());
            // "NaN"/"Infinity"/"1e999" parse successfully in Java; a
            // non-finite coordinate/time is malformed, never a value.
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer parseIntOrNull(String text) {
        if (text == null) return null;
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Long parseLongOrNull(String text) {
        if (text == null) return null;
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Parse `<id>_match.json` (whole file is ~28 KB — safe to hold in memory).
     * Null when the payload is malformed, like {@link #parseTrackingLine} —
     * a bad match file has nothing to parse. (android.jar's JSONException is
     * checked; the reference jar's is not, which is why the unguarded
     * constructor only failed in CI.) */
    public static MatchMeta parseMatchJson(String json) {
        JSONObject root;
        try {
            root = new JSONObject(json);
        } catch (Exception e) {
            return null;
        }
        JSONObject homeObj = root.optJSONObject("home_team");
        JSONObject awayObj = root.optJSONObject("away_team");
        if (homeObj == null || awayObj == null
                || !homeObj.has("id") || homeObj.isNull("id")
                || !awayObj.has("id") || awayObj.isNull("id")) return null;
        String homeTeamId = String.valueOf(homeObj.optInt("id"));
        String awayTeamId = String.valueOf(awayObj.optInt("id"));
        if (homeTeamId.equals(awayTeamId)) return null;
        double pitchLength = root.optDouble("pitch_length", 105.0);
        double pitchWidth = root.optDouble("pitch_width", 68.0);
        if (!Double.isFinite(pitchLength) || !Double.isFinite(pitchWidth)
                || pitchLength <= 0 || pitchWidth <= 0) return null;

        List<String> homeTeamSide = new ArrayList<>();
        JSONArray sideArray = root.optJSONArray("home_team_side");
        if (sideArray != null) {
            for (int i = 0; i < sideArray.length(); i++) {
                homeTeamSide.add(sideArray.optString(i));
            }
        }

        Map<Integer, PeriodRange> periods = new LinkedHashMap<>();
        JSONArray periodsArray = root.optJSONArray("match_periods");
        if (periodsArray != null) {
            for (int i = 0; i < periodsArray.length(); i++) {
                JSONObject p = periodsArray.optJSONObject(i);
                if (p == null) continue;
                int period = p.optInt("period", 0);
                if (period > 0) {
                    periods.put(period, new PeriodRange(p.optLong("start_frame"), p.optLong("end_frame")));
                }
            }
        }

        JSONObject ballObj = root.optJSONObject("ball");
        String ballTrackableId = null;
        if (ballObj != null && ballObj.opt("trackable_object") != null) {
            ballTrackableId = ballObj.opt("trackable_object").toString();
        }

        Map<String, TrackedPlayer> players = new LinkedHashMap<>();
        JSONArray playersArray = root.optJSONArray("players");
        if (playersArray != null) {
            for (int i = 0; i < playersArray.length(); i++) {
                JSONObject p = playersArray.optJSONObject(i);
                if (p == null) continue;
                Object trackableObj = p.opt("trackable_object");
                if (trackableObj == null) continue;
                String trackable = trackableObj.toString();
                if (!p.has("team_id") || p.isNull("team_id")) continue;
                String teamId = String.valueOf(p.optInt("team_id"));
                // Unknown/third team is not "away": skip, never fabricate a side.
                if (!teamId.equals(homeTeamId) && !teamId.equals(awayTeamId)) continue;
                if (players.containsKey(trackable)) continue;
                TeamSide team = teamId.equals(homeTeamId) ? TeamSide.HOME : TeamSide.AWAY;
                JSONObject role = p.optJSONObject("player_role");
                String displayName = emptyToNull(p.optString("short_name"));
                if (displayName == null) displayName = emptyToNull(p.optString("first_name"));
                players.put(trackable, new TrackedPlayer(
                        trackable,
                        team,
                        teamId,
                        (p.has("number") && !p.isNull("number")) ? p.optInt("number") : null,
                        displayName,
                        role == null ? null : emptyToNull(role.optString("acronym")),
                        !p.optString("start_time").isEmpty()));
            }
        }

        return new MatchMeta(
                root.opt("id") == null ? "" : root.opt("id").toString(),
                emptyToNull(root.optString("date_time")),
                homeTeamId,
                homeObj == null ? "" : homeObj.optString("short_name"),
                homeObj == null ? null : emptyToNull(homeObj.optString("name")),
                awayTeamId,
                awayObj == null ? "" : awayObj.optString("short_name"),
                awayObj == null ? null : emptyToNull(awayObj.optString("name")),
                (root.has("home_team_score") && !root.isNull("home_team_score"))
                        ? root.optInt("home_team_score") : null,
                (root.has("away_team_score") && !root.isNull("away_team_score"))
                        ? root.optInt("away_team_score") : null,
                pitchLength,
                pitchWidth,
                homeTeamSide,
                periods,
                players,
                ballTrackableId);
    }

    /**
     * Parse one tracking JSONL line into a {@link TrackingFrame}, or null when the
     * line is a pre-match placeholder (timestamp/period null, no players —
     * frames 0..~2510 in match 2017461) or is malformed.
     *
     * Malformed lines are skipped, never thrown: one bad line must not kill
     * a 70k-frame window.
     */
    public static TrackingFrame parseTrackingLine(String line, MatchMeta meta) {
        if (line == null || meta == null) return null;
        String trimmed = line.trim();
        if (trimmed.isEmpty() || !trimmed.startsWith("{")) return null;
        JSONObject obj;
        try {
            obj = new JSONObject(trimmed);
        } catch (Exception e) {
            return null;
        }
        if (obj.isNull("timestamp") || obj.isNull("period")) return null;
        int period = obj.optInt("period", 0);
        if (period <= 0) return null;
        long frameIndex = obj.optLong("frame", -1);
        if (frameIndex < 0) return null;
        double timeSeconds = parseTimestamp(obj.optString("timestamp"));

        JSONObject ballData = obj.optJSONObject("ball_data");
        TrackedObject ball = null;
        if (ballData != null && !ballData.isNull("x") && !ballData.isNull("y")
                && Double.isFinite(ballData.optDouble("x"))
                && Double.isFinite(ballData.optDouble("y"))) {
            PitchPoint mapped = PitchMapping.skillCornerToCanonical(
                    ballData.optDouble("x"), ballData.optDouble("y"),
                    meta.pitchLength, meta.pitchWidth);
            ball = new TrackedObject(mapped, ballData.optBoolean("is_detected", false), null);
        }

        JSONObject possessionObj = obj.optJSONObject("possession");
        String possessionGroup = possessionObj == null ? null : possessionObj.optString("group");
        TeamSide possessionTeam = null;
        if ("home".equals(possessionGroup)) possessionTeam = TeamSide.HOME;
        else if ("away".equals(possessionGroup)) possessionTeam = TeamSide.AWAY;
        Object possessionPlayer = possessionObj == null ? null : possessionObj.opt("player_id");
        String possessionPlayerId = possessionPlayer == null
                || possessionPlayer == JSONObject.NULL ? null : possessionPlayer.toString();

        Map<String, TrackedObject> players = new LinkedHashMap<>();
        JSONArray playerArray = obj.optJSONArray("player_data");
        if (playerArray != null) {
            for (int i = 0; i < playerArray.length(); i++) {
                JSONObject p = playerArray.optJSONObject(i);
                if (p == null) continue;
                if (p.isNull("x") || p.isNull("y")
                        || !Double.isFinite(p.optDouble("x"))
                        || !Double.isFinite(p.optDouble("y"))) continue;
                Object playerIdObj = p.opt("player_id");
                if (playerIdObj == null || playerIdObj == JSONObject.NULL) continue;
                PitchPoint mapped = PitchMapping.skillCornerToCanonical(
                        p.optDouble("x"), p.optDouble("y"), meta.pitchLength, meta.pitchWidth);
                players.put(playerIdObj.toString(),
                        new TrackedObject(mapped, p.optBoolean("is_detected", false), null));
            }
        }
        if (players.isEmpty() && ball == null) return null;

        return new TrackingFrame(frameIndex, timeSeconds, period, players, ball,
                possessionTeam, possessionPlayerId);
    }

    /**
     * Parse a window of tracking lines (already split). Only frames with
     * {@code fromFrame} <= frame <= {@code toFrame} are kept; the rest are skipped
     * without parsing their player arrays.
     */
    public static List<TrackingFrame> parseTrackingLines(Iterable<String> lines, MatchMeta meta) {
        return parseTrackingLines(lines, meta, 0L, Long.MAX_VALUE);
    }

    public static List<TrackingFrame> parseTrackingLines(Iterable<String> lines, MatchMeta meta,
                                                         long fromFrame, long toFrame) {
        List<TrackingFrame> frames = new ArrayList<>();
        for (String line : lines) {
            TrackingFrame frame = parseTrackingLineLight(line, meta, fromFrame, toFrame);
            if (frame == null) continue;
            frames.add(frame);
        }
        return frames;
    }

    /**
     * Light pre-filter: reads only `frame`/`period`/`timestamp` before
     * deciding whether the full line is in-window. Returns null when the
     * line is out of window, a placeholder, or malformed.
     */
    private static TrackingFrame parseTrackingLineLight(String line, MatchMeta meta,
                                                        long fromFrame, long toFrame) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || !trimmed.startsWith("{")) return null;
        // Cheap frame-number check on the raw text before full JSON parsing:
        // every v3 line starts with {"frame": N, ...
        Long frameNumber = extractFrameNumber(trimmed);
        if (frameNumber != null && (frameNumber < fromFrame || frameNumber > toFrame)) return null;
        return parseTrackingLine(trimmed, meta);
    }

    /** Extracts the `frame` value from a v3 JSONL line without a full parse. */
    static Long extractFrameNumber(String line) {
        String key = "\"frame\":";
        int idx = line.indexOf(key);
        if (idx < 0) return null;
        int i = idx + key.length();
        while (i < line.length() && line.charAt(i) == ' ') i++;
        int j = i;
        while (j < line.length() && (Character.isDigit(line.charAt(j)) || line.charAt(j) == '-')) j++;
        if (j == i) return null;
        return parseLongOrNull(line.substring(i, j));
    }

    /**
     * Parse a byte-range chunk of the tracking file: the first and last
     * lines of a Range fetch are usually partial, so only complete lines
     * (those terminated by '\n' inside the chunk, excluding a possibly
     * partial first line) are parsed. Returns the frames plus the trailing
     * partial line, which the caller prepends to the next chunk.
     */
    public static final class ChunkResult {
        public final List<TrackingFrame> frames;
        public final String trailingPartial;

        public ChunkResult(List<TrackingFrame> frames, String trailingPartial) {
            this.frames = frames;
            this.trailingPartial = trailingPartial;
        }
    }

    public static ChunkResult parseTrackingChunk(String chunk, MatchMeta meta) {
        return parseTrackingChunk(chunk, meta, 0L, Long.MAX_VALUE, "");
    }

    public static ChunkResult parseTrackingChunk(String chunk, MatchMeta meta,
                                                 String carriedPartial) {
        return parseTrackingChunk(chunk, meta, 0L, Long.MAX_VALUE, carriedPartial);
    }

    public static ChunkResult parseTrackingChunk(String chunk, MatchMeta meta,
                                                 long fromFrame, long toFrame,
                                                 String carriedPartial) {
        String text = carriedPartial + chunk;
        String[] lines = text.split("\n", -1);
        // Last element is partial unless the chunk ended exactly on '\n'.
        boolean endsOnNewline = text.endsWith("\n");
        List<String> complete = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            if (endsOnNewline || i < lines.length - 1) complete.add(lines[i]);
        }
        String trailing = endsOnNewline ? "" : (lines.length == 0 ? "" : lines[lines.length - 1]);
        List<TrackingFrame> frames = parseTrackingLines(complete, meta, fromFrame, toFrame);
        return new ChunkResult(frames, trailing);
    }

    /**
     * Parse a SkillCorner clock string to seconds.
     *
     * Two shapes occur in the files:
     * - tracking `timestamp`: "HH:MM:SS.cs" (e.g. "00:00:20.70")
     * - dynamic-events / phases `time_start`: "MM:SS.cs" (e.g. "00:00.1")
     * Returns 0.0 when unparseable.
     */
    public static double parseTimestamp(String timestamp) {
        if (timestamp == null || timestamp.isEmpty()) return 0.0;
        String[] parts = timestamp.split(":");
        if (parts.length == 3) {
            Double hours = parseDoubleOrNull(parts[0]);
            Double minutes = parseDoubleOrNull(parts[1]);
            Double seconds = parseDoubleOrNull(parts[2]);
            if (hours == null || minutes == null || seconds == null
                    || hours < 0 || minutes < 0 || minutes >= 60
                    || seconds < 0 || seconds >= 60) return 0.0;
            return hours * 3600.0 + minutes * 60.0 + seconds;
        } else if (parts.length == 2) {
            Double minutes = parseDoubleOrNull(parts[0]);
            Double seconds = parseDoubleOrNull(parts[1]);
            if (minutes == null || seconds == null
                    || minutes < 0 || seconds < 0 || seconds >= 60) return 0.0;
            return minutes * 60.0 + seconds;
        } else {
            return 0.0;
        }
    }

    /** Split one CSV record, honouring double-quoted fields. */
    public static List<String> splitCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        int i = 0;
        while (i < line.length()) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
            i++;
        }
        fields.add(current.toString());
        return fields;
    }

    /** Header-name -> column index, built from the first CSV line. */
    private static Map<String, Integer> headerIndex(String headerLine) {
        Map<String, Integer> map = new LinkedHashMap<>();
        List<String> names = splitCsvLine(headerLine);
        for (int index = 0; index < names.size(); index++) {
            map.put(names.get(index).trim(), index);
        }
        return map;
    }

    private static String csvField(List<String> fields, Map<String, Integer> header, String name) {
        Integer idx = header.get(name);
        if (idx == null) return null;
        if (idx < 0 || idx >= fields.size()) return null;
        String value = fields.get(idx).trim();
        return value.isEmpty() ? null : value;
    }

    static List<String> nonBlankLines(String csv) {
        List<String> lines = new ArrayList<>();
        for (String raw : csv.split("\n", -1)) {
            if (!raw.trim().isEmpty()) lines.add(raw);
        }
        return lines;
    }

    /**
     * Parse `<id>_dynamic_events.csv`.
     *
     * Columns are looked up by header name (the file has ~150 columns incl.
     * EPV + pressure on `player_possession` rows). Coordinates are
     * centre-origin metres on the match pitch and are scaled to canonical.
     * Rows whose coordinates are missing keep null start/end points.
     */
    public static List<TrackingEvent> parseDynamicEventsCsv(String csv, MatchMeta meta) {
        List<String> lines = nonBlankLines(csv);
        if (lines.isEmpty()) return new ArrayList<>();
        Map<String, Integer> header = headerIndex(lines.get(0));
        List<TrackingEvent> events = new ArrayList<>();
        for (int li = 1; li < lines.size(); li++) {
            List<String> fields = splitCsvLine(lines.get(li));
            String eventId = csvField(fields, header, "event_id");
            if (eventId == null) continue;
            String type = csvField(fields, header, "event_type");
            if (type == null) continue;
            Integer period = parseIntOrNull(csvField(fields, header, "period"));
            if (period == null) continue;
            String timeStartRaw = csvField(fields, header, "time_start");
            double timeStart = timeStartRaw == null ? 0.0 : parseTimestamp(timeStartRaw);
            Double xStart = PitchMapping.parseFiniteDouble(csvField(fields, header, "x_start"));
            Double yStart = PitchMapping.parseFiniteDouble(csvField(fields, header, "y_start"));
            Double xEnd = PitchMapping.parseFiniteDouble(csvField(fields, header, "x_end"));
            Double yEnd = PitchMapping.parseFiniteDouble(csvField(fields, header, "y_end"));
            String teamShortname = csvField(fields, header, "team_shortname");
            TeamSide team = null;
            if (teamShortname != null) {
                if (teamShortname.equals(meta.homeShortName)) team = TeamSide.HOME;
                else if (teamShortname.equals(meta.awayShortName)) team = TeamSide.AWAY;
            }
            events.add(new TrackingEvent(
                    eventId,
                    period,
                    timeStart,
                    type,
                    csvField(fields, header, "event_subtype"),
                    team,
                    csvField(fields, header, "player_id"),
                    csvField(fields, header, "player_name"),
                    (xStart != null && yStart != null)
                            ? PitchMapping.skillCornerToCanonical(xStart, yStart, meta.pitchLength, meta.pitchWidth)
                            : null,
                    (xEnd != null && yEnd != null)
                            ? PitchMapping.skillCornerToCanonical(xEnd, yEnd, meta.pitchLength, meta.pitchWidth)
                            : null,
                    parseLongOrNull(csvField(fields, header, "frame_start")),
                    parseLongOrNull(csvField(fields, header, "frame_end"))));
        }
        return events;
    }

    /** Off-ball runs only, from the dynamic-events file. */
    public static List<OffBallRun> parseOffBallRuns(String csv, MatchMeta meta) {
        List<String> lines = nonBlankLines(csv);
        if (lines.isEmpty()) return new ArrayList<>();
        Map<String, Integer> header = headerIndex(lines.get(0));
        List<OffBallRun> runs = new ArrayList<>();
        for (int li = 1; li < lines.size(); li++) {
            List<String> fields = splitCsvLine(lines.get(li));
            if (!"off_ball_run".equals(csvField(fields, header, "event_type"))) continue;
            String eventId = csvField(fields, header, "event_id");
            if (eventId == null) continue;
            Integer period = parseIntOrNull(csvField(fields, header, "period"));
            if (period == null) continue;
            Double xStart = PitchMapping.parseFiniteDouble(csvField(fields, header, "x_start"));
            Double yStart = PitchMapping.parseFiniteDouble(csvField(fields, header, "y_start"));
            Double xEnd = PitchMapping.parseFiniteDouble(csvField(fields, header, "x_end"));
            Double yEnd = PitchMapping.parseFiniteDouble(csvField(fields, header, "y_end"));
            if (xStart == null || yStart == null || xEnd == null || yEnd == null) continue;
            String teamShortname = csvField(fields, header, "team_shortname");
            TeamSide team = null;
            if (meta.homeShortName.equals(teamShortname)) team = TeamSide.HOME;
            else if (meta.awayShortName.equals(teamShortname)) team = TeamSide.AWAY;
            String timeStartRaw = csvField(fields, header, "time_start");
            String timeEndRaw = csvField(fields, header, "time_end");
            Long frameStart = parseLongOrNull(csvField(fields, header, "frame_start"));
            Long frameEnd = parseLongOrNull(csvField(fields, header, "frame_end"));
            String subtype = csvField(fields, header, "event_subtype");
            runs.add(new OffBallRun(
                    eventId,
                    period,
                    frameStart == null ? 0L : frameStart,
                    frameEnd == null ? 0L : frameEnd,
                    timeStartRaw == null ? 0.0 : parseTimestamp(timeStartRaw),
                    timeEndRaw == null ? 0.0 : parseTimestamp(timeEndRaw),
                    csvField(fields, header, "player_id"),
                    csvField(fields, header, "player_name"),
                    team,
                    subtype == null ? "off_ball_run" : subtype,
                    PitchMapping.skillCornerToCanonical(xStart, yStart, meta.pitchLength, meta.pitchWidth),
                    PitchMapping.skillCornerToCanonical(xEnd, yEnd, meta.pitchLength, meta.pitchWidth),
                    null));
        }
        return runs;
    }

    /** Parse `<id>_phases_of_play.csv`. */
    public static List<PhaseOfPlay> parsePhasesCsv(String csv, MatchMeta meta) {
        List<String> lines = nonBlankLines(csv);
        if (lines.isEmpty()) return new ArrayList<>();
        Map<String, Integer> header = headerIndex(lines.get(0));
        List<PhaseOfPlay> phases = new ArrayList<>();
        for (int li = 1; li < lines.size(); li++) {
            List<String> fields = splitCsvLine(lines.get(li));
            Long index = parseLongOrNull(csvField(fields, header, "index"));
            if (index == null) continue;
            Integer period = parseIntOrNull(csvField(fields, header, "period"));
            if (period == null) continue;
            String teamShortname = csvField(fields, header, "team_in_possession_shortname");
            TeamSide team = null;
            if (meta.homeShortName.equals(teamShortname)) team = TeamSide.HOME;
            else if (meta.awayShortName.equals(teamShortname)) team = TeamSide.AWAY;
            String timeStartRaw = csvField(fields, header, "time_start");
            String timeEndRaw = csvField(fields, header, "time_end");
            Long frameStart = parseLongOrNull(csvField(fields, header, "frame_start"));
            Long frameEnd = parseLongOrNull(csvField(fields, header, "frame_end"));
            phases.add(new PhaseOfPlay(
                    index,
                    period,
                    frameStart == null ? 0L : frameStart,
                    frameEnd == null ? 0L : frameEnd,
                    timeStartRaw == null ? 0.0 : parseTimestamp(timeStartRaw),
                    timeEndRaw == null ? 0.0 : parseTimestamp(timeEndRaw),
                    team,
                    csvField(fields, header, "team_in_possession_phase_type"),
                    csvField(fields, header, "team_out_of_possession_phase_type"),
                    parseDoubleOrNull(csvField(fields, header, "team_in_possession_width_start")),
                    parseDoubleOrNull(csvField(fields, header, "team_in_possession_length_start")),
                    parseDoubleOrNull(csvField(fields, header, "team_out_of_possession_width_start")),
                    parseDoubleOrNull(csvField(fields, header, "team_out_of_possession_length_start"))));
        }
        return phases;
    }
}
