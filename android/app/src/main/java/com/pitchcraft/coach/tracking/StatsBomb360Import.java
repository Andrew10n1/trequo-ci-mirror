package com.pitchcraft.coach.tracking;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * StatsBomb open-data events + 360 freeze frames → replay timeline (Lane 9).
 *
 * <p><b>Honesty:</b> this is <i>event data with freeze frames</i>, not
 * tracking. A freeze frame shows only the players inside the broadcast
 * visible area at the event moment; everyone else is absent, not estimated.
 * Frames built here are therefore sparse snapshots (one per event that has a
 * 360 frame), coverage is reported per frame, and pitch control over them is
 * only quotable when {@link PitchControlModel} coverage passes — which it
 * often will not. The UI label is {@link #dataLabel} and must never read
 * "tracking".
 *
 * <p><b>Licence:</b> StatsBomb Public Data User Agreement — research/analysis
 * with credit, no redistribution of raw data, no commercial use. Fetch on
 * pick for the owner's personal unpublished app; never bundle raw files.
 *
 * <p><b>Coordinates:</b> StatsBomb 120x80, attacking left-to-right, y from
 * the top touchline. Canonical: {@code x'=(x/120-0.5)*105},
 * {@code y'=(0.5-y/80)*68}. Freeze-frame players are anonymous in the source
 * (teammate/actor/keeper flags only), so ids are positional
 * ({@code sb-home-3}) and must not be presented as named players.
 *
 * <p><b>Team identity is validated, never guessed</b> (fix-all lane 1,
 * 24 Dec 2026; lane C P0.5): the events must name exactly two teams and
 * the caller's home-team name must match one of them exactly. A null,
 * blank, misspelled or differently-cased home name refuses the whole
 * import with the team names found — before this, every event silently
 * became AWAY. Malformed events/360 JSON likewise refuses instead of
 * reading as "no freeze frames". Per-row damage (blank team, missing
 * or out-of-range period, duplicate event id, out-of-frame freeze
 * coordinates, duplicate freeze UUID, freeze frames over 22 players)
 * is skipped and counted in the result, never relabelled.
 */
public final class StatsBomb360Import {

    private StatsBomb360Import() {}


    public static final class Result {
        /** False = refused whole; match/events/frames are empty and
         *  {@link #refusalEn}/{@link #refusalDe} say why, with counts. */
        public final boolean valid;
        public final String refusalEn;
        public final String refusalDe;
        public final TrackedMatch match;
        /** One sparse snapshot per event that has a 360 freeze frame. */
        public final List<TrackingFrame> freezeFrames;
        /** All imported events (with or without a freeze frame). */
        public final List<TrackingEvent> events;
        public final int eventsWithFreeze;
        /** Mean visible players per freeze frame (of 22). */
        public final double meanVisiblePlayers;
        /** Event rows skipped (blank/unknown team, bad period, dup id). */
        public final int skippedEvents;
        /** Freeze rows skipped (dup UUID, >22 players, bad location). */
        public final int skippedFreezeRows;

        Result(TrackedMatch match, List<TrackingFrame> freezeFrames,
               List<TrackingEvent> events, int eventsWithFreeze,
               double meanVisiblePlayers, int skippedEvents,
               int skippedFreezeRows) {
            this.valid = true;
            this.refusalEn = "";
            this.refusalDe = "";
            this.match = match;
            this.freezeFrames = freezeFrames;
            this.events = events;
            this.eventsWithFreeze = eventsWithFreeze;
            this.meanVisiblePlayers = meanVisiblePlayers;
            this.skippedEvents = skippedEvents;
            this.skippedFreezeRows = skippedFreezeRows;
        }

        private Result(String refusalEn, String refusalDe,
                       String matchLabel) {
            this.valid = false;
            this.refusalEn = refusalEn;
            this.refusalDe = refusalDe;
            this.freezeFrames = new ArrayList<>();
            this.events = new ArrayList<>();
            this.eventsWithFreeze = 0;
            this.meanVisiblePlayers = 0;
            this.skippedEvents = 0;
            this.skippedFreezeRows = 0;
            SnapshotInfo snapshot = new SnapshotInfo(
                    TrackingSource.PITCH_REPLAY,
                    "StatsBomb open data 360 (event data, not tracking)",
                    "", "", "StatsBomb Public Data User Agreement",
                    dataLabel(false), "");
            // Unknown sides stay labelled unknown, never Home/Away.
            this.match = new TrackedMatch(TrackingSource.PITCH_REPLAY,
                    matchLabel == null ? "statsbomb-360" : matchLabel,
                    "Unknown (import refused)",
                    "Unknown (import refused)",
                    "unknown", "unknown", "", null, null, Pitch.STANDARD,
                    new ArrayList<>(), 0.0, AttackDirection.PLUS_X,
                    snapshot);
        }

        static Result refused(String en, String de, String matchLabel) {
            return new Result(en, de, matchLabel);
        }

        public String refusal(boolean german) {
            return german ? refusalDe : refusalEn;
        }

        public String coverageNote(boolean german) {
            if (!valid) return refusal(german);
            String base = german
                    ? String.format(Locale.GERMAN,
                            "%d von %d Ereignissen mit 360-Standbild, im Schnitt "
                                    + "%.1f von 22 Spielern sichtbar. Fehlende "
                                    + "Spieler sind nicht geschätzt.",
                            eventsWithFreeze, events.size(), meanVisiblePlayers)
                    : String.format(Locale.ROOT,
                            "%d of %d events with a 360 freeze frame, %.1f of 22 "
                                    + "players visible on average. Missing players "
                                    + "are not estimated.",
                            eventsWithFreeze, events.size(), meanVisiblePlayers);
            if (skippedEvents > 0 || skippedFreezeRows > 0) {
                base += german
                        ? String.format(Locale.GERMAN,
                                " Übersprungen und gezählt: %d Ereigniszeilen, "
                                        + "%d Standbildzeilen (beschädigt oder "
                                        + "doppelt).",
                                skippedEvents, skippedFreezeRows)
                        : String.format(Locale.ROOT,
                                " Skipped and counted: %d event rows, %d "
                                        + "freeze-frame rows (damaged or "
                                        + "duplicate).",
                                skippedEvents, skippedFreezeRows);
            }
            return base;
        }
    }

    public static String dataLabel(boolean german) {
        return german
                ? "Ereignisdaten · StatsBomb 360-Standbilder (kein Tracking) · "
                        + "Credit: StatsBomb"
                : "Event data · StatsBomb 360 freeze frames (not tracking) · "
                        + "Credit: StatsBomb";
    }

    static PitchPoint toCanonical(double x120, double y80) {
        return new PitchPoint((x120 / 120.0 - 0.5) * 105.0,
                (0.5 - y80 / 80.0) * 68.0);
    }

    /**
     * Import one match. {@code homeTeamName} decides which StatsBomb team is
     * HOME (the events file alone does not say) and must match one of the
     * exactly two team names in the events exactly; otherwise the import
     * is refused whole ({@link Result#valid} false) rather than flipping
     * every event to AWAY. Freeze-frame "teammate" is relative to the
     * event team.
     */
    public static Result importMatch(String eventsJson, String threeSixtyJson,
                                     String homeTeamName, String matchLabel) {
        if (eventsJson == null || eventsJson.trim().isEmpty()) {
            return Result.refused(
                    "StatsBomb 360 import refused: no events file supplied, "
                            + "so home/away cannot be established. Next: "
                            + "supply the match events file.",
                    "StatsBomb-360-Import abgelehnt: keine Ereignisdatei, "
                            + "also kann Heim/Auswärts nicht festgestellt "
                            + "werden. Nächster Schritt: Ereignisdatei des "
                            + "Spiels liefern.",
                    matchLabel);
        }
        JSONArray eventArray;
        try {
            eventArray = new JSONArray(eventsJson);
        } catch (JSONException e) {
            return Result.refused(
                    "StatsBomb 360 import refused: the events file is not "
                            + "readable JSON (" + e.getMessage() + "). "
                            + "Nothing was imported; home/away was not "
                            + "guessed.",
                    "StatsBomb-360-Import abgelehnt: Die Ereignisdatei ist "
                            + "kein lesbares JSON (" + e.getMessage() + "). "
                            + "Nichts importiert; Heim/Auswärts wurde nicht "
                            + "geraten.",
                    matchLabel);
        }
        if (eventArray.length() == 0) {
            return Result.refused(
                    "StatsBomb 360 import refused: the events file holds "
                            + "0 events, so the two teams cannot be "
                            + "established.",
                    "StatsBomb-360-Import abgelehnt: Die Ereignisdatei "
                            + "enthält 0 Ereignisse, also können die beiden "
                            + "Teams nicht festgestellt werden.",
                    matchLabel);
        }
        // Team identity first: exactly two named teams, home among them.
        java.util.LinkedHashSet<String> teamNames =
                new java.util.LinkedHashSet<>();
        for (int i = 0; i < eventArray.length(); i++) {
            JSONObject e = eventArray.optJSONObject(i);
            if (e == null) continue;
            JSONObject team = e.optJSONObject("team");
            String name = team == null ? "" : team.optString("name", "");
            if (!name.trim().isEmpty()) teamNames.add(name);
        }
        String home = homeTeamName == null ? "" : homeTeamName;
        if (home.trim().isEmpty() || teamNames.size() != 2
                || !teamNames.contains(home)) {
            String found = teamNames.isEmpty() ? "none named"
                    : String.join(" / ", teamNames);
            return Result.refused(
                    "StatsBomb 360 import refused: home team \""
                            + (home.trim().isEmpty() ? "(not supplied)"
                                    : home)
                            + "\" does not exactly match one of the "
                            + teamNames.size() + " team(s) in the events ("
                            + found + "). Refusing rather than labelling "
                            + "every event AWAY. Next: check the home-team "
                            + "name against the events file (spelling and "
                            + "case must match).",
                    "StatsBomb-360-Import abgelehnt: Heimteam \""
                            + (home.trim().isEmpty() ? "(nicht angegeben)"
                                    : home)
                            + "\" stimmt nicht exakt mit einem der "
                            + teamNames.size() + " Team(s) in den "
                            + "Ereignissen überein (" + found + "). "
                            + "Abgelehnt, statt jedes Ereignis als "
                            + "AUSWÄRTS zu beschriften. Nächster Schritt: "
                            + "Heimteam-Name gegen die Ereignisdatei "
                            + "prüfen (Schreibweise und Groß-/Kleinschreibung "
                            + "müssen stimmen).",
                    matchLabel);
        }
        String awayTeamName = "";
        for (String name : teamNames) {
            if (!name.equals(home)) awayTeamName = name;
        }

        Map<String, JSONArray> freezeByEvent = new HashMap<>();
        int skippedFreezeRows = 0;
        if (threeSixtyJson != null && !threeSixtyJson.trim().isEmpty()) {
            JSONArray frames;
            try {
                frames = new JSONArray(threeSixtyJson);
            } catch (JSONException e) {
                return Result.refused(
                        "StatsBomb 360 import refused: the 360 file is not "
                                + "readable JSON (" + e.getMessage() + "). "
                                + "That is unreadable data, not \"no freeze "
                                + "frames\"; nothing was imported.",
                        "StatsBomb-360-Import abgelehnt: Die 360-Datei ist "
                                + "kein lesbares JSON (" + e.getMessage()
                                + "). Das sind unlesbare Daten, nicht \"keine "
                                + "Standbilder\"; nichts importiert.",
                        matchLabel);
            }
            for (int i = 0; i < frames.length(); i++) {
                JSONObject frame = frames.optJSONObject(i);
                if (frame == null) { skippedFreezeRows++; continue; }
                String uuid = frame.optString("event_uuid", "");
                JSONArray freeze = frame.optJSONArray("freeze_frame");
                if (uuid.isEmpty() || freeze == null) {
                    skippedFreezeRows++;
                    continue;
                }
                // Duplicate UUID: keep the first, count the rest —
                // never silently overwrite a freeze frame.
                if (freezeByEvent.putIfAbsent(uuid, freeze) != null) {
                    skippedFreezeRows++;
                }
            }
        }

        List<TrackingEvent> events = new ArrayList<>();
        List<TrackingFrame> freezeFrames = new ArrayList<>();
        Map<String, TrackedPlayer> players = new LinkedHashMap<>();
        java.util.Set<String> seenEventIds = new HashSet<>();
        int skippedEvents = 0;
        int visibleTotal = 0;
        long frameIndex = 0;
        for (int i = 0; i < eventArray.length(); i++) {
            JSONObject e = eventArray.optJSONObject(i);
            if (e == null) { skippedEvents++; continue; }
            String id = e.optString("id", "");
            if (id.isEmpty()) id = "sb-event-" + i;
            JSONObject team = e.optJSONObject("team");
            String teamName = team == null ? "" : team.optString("name", "");
            // Blank/third-team rows are skipped and counted; they are
            // never defaulted to AWAY (or HOME).
            if (!teamName.equals(home) && !teamName.equals(awayTeamName)) {
                skippedEvents++;
                continue;
            }
            if (!e.has("period") || e.isNull("period")) {
                skippedEvents++;
                continue;
            }
            int period = e.optInt("period", -1);
            if (period < 1 || period > 5) { skippedEvents++; continue; }
            if (!seenEventIds.add(id)) { skippedEvents++; continue; }
            TeamSide side = teamName.equals(home)
                    ? TeamSide.HOME : TeamSide.AWAY;
            double time = eventTimeSeconds(e);
            JSONObject type = e.optJSONObject("type");
            String typeName = type == null ? "" : type.optString("name", "");
            String subtype = subtypeOf(e, typeName);
            JSONObject player = e.optJSONObject("player");
            // Missing player id stays unknown (null); "-1" merged every
            // anonymous player into one fabricated identity.
            String playerId = null;
            String playerName = null;
            if (player != null) {
                int pid = player.optInt("id", -1);
                if (pid > 0) playerId = String.valueOf(pid);
                String name = player.optString("name", "");
                if (!name.trim().isEmpty()) playerName = name;
            }
            PitchPoint start = location(e.optJSONArray("location"));
            PitchPoint end = endLocation(e, typeName);
            events.add(new TrackingEvent(id, period, time, typeName, subtype,
                    side, playerId, playerName, start, end, null, null));

            JSONArray freeze = freezeByEvent.get(id);
            if (freeze == null) continue;
            Map<String, TrackedObject> objects = new LinkedHashMap<>();
            int homeCount = 0;
            int awayCount = 0;
            String actorPid = null;
            for (int j = 0; j < freeze.length(); j++) {
                JSONObject p = freeze.optJSONObject(j);
                if (p == null) { skippedFreezeRows++; continue; }
                PitchPoint point = location(p.optJSONArray("location"));
                if (point == null) { skippedFreezeRows++; continue; }
                boolean teammate = p.optBoolean("teammate", false);
                TeamSide playerSide = teammate ? side
                        : (side == TeamSide.HOME ? TeamSide.AWAY
                                : TeamSide.HOME);
                boolean keeper = p.optBoolean("keeper", false);
                String pid = playerSide == TeamSide.HOME
                        ? "sb-home-" + (homeCount++)
                        : "sb-away-" + (awayCount++);
                if (p.optBoolean("actor", false)) actorPid = pid;
                players.putIfAbsent(pid, new TrackedPlayer(pid, playerSide,
                        playerSide.name(), null, pid,
                        keeper ? "TW" : "", true));
                objects.put(pid, new TrackedObject(point, true, null, null));
            }
            if (objects.size() > 22) {
                // More visible players than a match has: corrupt frame,
                // refused whole and counted, never truncated to fit.
                skippedFreezeRows++;
                continue;
            }
            visibleTotal += objects.size();
            TrackedObject ball = start == null ? null
                    : new TrackedObject(start, true, null, null);
            // Possession id must name a freeze-frame object (positional
            // actor id), not the real StatsBomb player id, which no
            // freeze object carries.
            freezeFrames.add(new TrackingFrame(frameIndex++, time, period,
                    objects, ball, side, actorPid));
        }
        SnapshotInfo snapshot = new SnapshotInfo(TrackingSource.PITCH_REPLAY,
                "StatsBomb open data 360 (event data, not tracking)",
                "", "", "StatsBomb Public Data User Agreement",
                dataLabel(false), "");
        TrackedMatch match = new TrackedMatch(TrackingSource.PITCH_REPLAY,
                matchLabel == null ? "statsbomb-360" : matchLabel,
                home, awayTeamName,
                "home", "away", "", null, null, Pitch.STANDARD,
                new ArrayList<>(players.values()), 0.0,
                AttackDirection.PLUS_X, snapshot);
        double meanVisible = freezeFrames.isEmpty() ? 0
                : visibleTotal / (double) freezeFrames.size();
        return new Result(match, freezeFrames, events, freezeFrames.size(),
                meanVisible, skippedEvents, skippedFreezeRows);
    }

    private static double eventTimeSeconds(JSONObject e) {
        String timestamp = e.optString("timestamp", "");
        String[] parts = timestamp.split(":");
        if (parts.length == 3) {
            try {
                return Integer.parseInt(parts[0]) * 3600.0
                        + Integer.parseInt(parts[1]) * 60.0
                        + Double.parseDouble(parts[2]);
            } catch (NumberFormatException ignored) {
                // fall through to minute/second
            }
        }
        return e.optInt("minute", 0) * 60.0 + e.optInt("second", 0);
    }

    private static String subtypeOf(JSONObject e, String typeName) {
        String key = typeName.toLowerCase(Locale.ROOT).replace(' ', '_');
        JSONObject detail = e.optJSONObject(key);
        if (detail != null) {
            JSONObject detailType = detail.optJSONObject("type");
            if (detailType != null) return detailType.optString("name", null);
            JSONObject outcome = detail.optJSONObject("outcome");
            if (outcome != null) return outcome.optString("name", null);
        }
        JSONObject playPattern = e.optJSONObject("play_pattern");
        return playPattern == null ? null : playPattern.optString("name", null);
    }

    private static PitchPoint endLocation(JSONObject e, String typeName) {
        String key = typeName.toLowerCase(Locale.ROOT).replace(' ', '_');
        JSONObject detail = e.optJSONObject(key);
        if (detail == null) return null;
        return location(detail.optJSONArray("end_location"));
    }

    private static PitchPoint location(JSONArray array) {
        if (array == null || array.length() < 2) return null;
        double x = array.optDouble(0, Double.NaN);
        double y = array.optDouble(1, Double.NaN);
        // StatsBomb frame is 120x80; outside it the coordinate is
        // corrupt, not a position to clamp into a plausible one.
        if (!Double.isFinite(x) || !Double.isFinite(y)
                || x < 0 || x > 120 || y < 0 || y > 80) return null;
        return toCanonical(x, y);
    }
}
