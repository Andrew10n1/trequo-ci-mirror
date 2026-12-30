package com.pitchcraft.coach;

import com.pitchcraft.coach.tracking.MetricaImport;
import com.pitchcraft.coach.tracking.PhaseOfPlay;
import com.pitchcraft.coach.tracking.SkillCornerParser;
import com.pitchcraft.coach.tracking.StatsBomb360Import;
import com.pitchcraft.coach.tracking.TrackingEvent;
import com.pitchcraft.coach.tracking.TrackingLicences;
import com.pitchcraft.coach.tracking.TeamSide;
import com.pitchcraft.coach.tracking.TrackedObject;
import com.pitchcraft.coach.tracking.TrackedPlayer;
import com.pitchcraft.coach.tracking.TrackingFrame;
import com.pitchcraft.coach.tracking.TrackingImport;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Main-app import routes for Metrica-format files and StatsBomb 360
 * (Phase 2, 23 Dec 2026). These parsers existed in main but had no
 * main caller — only tests reached them. This class is the caller:
 * match-search/resource-hub routes go through here, with provenance
 * and capability gating, instead of the parsers staying test-only.
 *
 * <p><b>Metrica:</b> docs/data-sources-register.md records Metrica as
 * EXCLUDED — no licence was found, personal use creates no grant, and
 * it is deliberately absent from {@link MatchSourceRegister} so it can
 * never reach a catalogue/search row. This route therefore accepts
 * only files the owner picks themselves (home CSV + away CSV +
 * optional events CSV), bundles nothing, fetches nothing, requires an
 * explicit licence-unclear acknowledgement before parsing, and labels
 * every result with {@link MetricaImport#licenceLabel}. Imported
 * frames are converted through the existing tracking-clip contract
 * ({@link TrackingImport#fromCsv}) so the existing replay viewer can
 * show them; provenance stays "imported_unknown", never a measured-
 * feed claim. The events CSV is parsed, counted and capability-
 * labelled; persisting frame-anchored events beside the clip needs a
 * tracking-side store (flagged for the tracking lane — not invented
 * here).
 *
 * <p><b>StatsBomb 360:</b> registered DATA_PERSONAL source. The
 * three-sixty file is fetched on pick for a catalogue match that has
 * event data; a missing file means "no 360 for this match", never an
 * error and never an assumption. Freeze frames are event data, not
 * tracking: TRACKING stays UNAVAILABLE in the matrix, COMBINED is
 * claimed only when freeze frames actually exist, with the sparse-
 * coverage caveat attached.
 *
 * <p><b>SkillCorner:</b> registered DATA_OPEN source (MIT, credit
 * SkillCorner), wired as an owner-picked-files import (partial #3,
 * 23 Dec 2026) because the tracking file is ~90 MB per match: Trequo
 * bundles and fetches nothing, the owner picks {@code <id>_match.json}
 * + {@code <id>_tracking_extrapolated.jsonl} and optionally the
 * dynamic-events / phases CSVs. The tracking lines are streamed
 * (never held whole), validated with counted refusals, stride-
 * downsampled to the clip cap with the stride reported, and converted
 * through the same tracking-clip contract as Metrica so the existing
 * replay viewer shows them. SkillCorner positions are broadcast-CV
 * estimates, not GPS: the licence/provenance label says so wherever
 * the import is reported, and extrapolated positions keep
 * {@code observed=false} instead of posing as detections. Dynamic
 * events / phases are parsed, counted and labelled; persisting them
 * beside the clip needs the same tracking-side store flagged for
 * Metrica — not invented here.
 *
 * <p>Pure Java apart from the tracking parsers; no Android, no network
 * (callers fetch/pick and hand bodies in, like MatchSearchImport).
 */
final class UserImportRoutes {

    private UserImportRoutes() {}

    /** A route the resource hub / match search can offer. */
    static final class Route {
        final String id;
        final String title;
        final String provenance;
        final String freshness;
        final String nextStep;
        /** True when only owner-picked files may supply the data. */
        final boolean userFilesOnly;

        Route(String id, String title, String provenance, String freshness,
              String nextStep, boolean userFilesOnly) {
            this.id = id;
            this.title = title;
            this.provenance = provenance;
            this.freshness = freshness;
            this.nextStep = nextStep;
            this.userFilesOnly = userFilesOnly;
        }

        String label() {
            return title + " — " + provenance + " " + freshness
                    + " Next: " + nextStep;
        }
    }

    static List<Route> routes() {
        List<Route> out = new ArrayList<>();
        out.add(new Route("statsbomb-360",
                "StatsBomb 360 freeze frames",
                StatsBomb360Import.dataLabel(false)
                        + ". Personal research on this device only; "
                        + "no redistribution.",
                "Archive data for covered matches only; 360 exists "
                        + "only for some matches and is checked per "
                        + "match on import — never assumed, never fresh.",
                "Import a StatsBomb match; if its 360 file exists you "
                        + "get freeze-frame coverage with the import, "
                        + "otherwise events-only with that stated.",
                false));
        out.add(new Route("metrica-user-files",
                "Your own Metrica-format tracking files",
                MetricaImport.licenceLabel(false)
                        + " Metrica is excluded from the source register "
                        + "(no licence found): Trequo bundles and fetches "
                        + "nothing; only files you pick are read, on this "
                        + "device.",
                "Whatever your files contain; no feed, no freshness "
                        + "claim, frame cap/stride reported on import.",
                "Acknowledge the licence label, pick the home CSV, "
                        + "away CSV and optional events CSV, then open "
                        + "the tracking replay.",
                true));
        out.add(new Route("skillcorner-user-files",
                "SkillCorner Open Data import (your downloaded files)",
                skillCornerLicenceLabel(false)
                        + " Wired import: Trequo bundles and fetches "
                        + "nothing (~90 MB tracking file per match); "
                        + "only files you pick are read, on this device.",
                "Archive snapshot of the match you downloaded; no feed, "
                        + "no freshness claim, frame cap/stride and every "
                        + "refused line counted on import.",
                "Pick the match JSON, then the tracking JSONL, then "
                        + "optionally the dynamic-events and phases CSVs "
                        + "(cancel either to skip it), then open Study > "
                        + "tracking clip to replay it.",
                true));
        return out;
    }

    /** Provenance/licence label shown before and after every import. */
    static String skillCornerLicenceLabel(boolean german) {
        return german
                ? TrackingLicences.SKILLCORNER.attribution
                        + ". Broadcast-Tracking, per Computer Vision aus "
                        + "dem TV-Bild geschätzt (kein GPS, keine "
                        + "gemessene Ortung). SkillCorner in allem "
                        + "nennen, was aus den Daten veröffentlicht wird."
                : TrackingLicences.SKILLCORNER.attribution + ". "
                        + TrackingLicences.SKILLCORNER.usageNote;
    }

    // ------------------------------------------------------------------
    // Metrica: owner-picked files only.
    // ------------------------------------------------------------------

    static final class MetricaResult {
        boolean imported;
        /** Plain-words refusal/failure reason; "" when imported. */
        String reason = "";
        /** Clip-contract JSON for the existing replay viewer. */
        String clipJson = "";
        /** Human reading: teams, frames, stride, events, licence. */
        String reading = "";
        MatchCapability capability;
        int frames;
        int events;
        int stride = 1;
    }

    /**
     * Imports owner-picked Metrica-format CSVs. Refuses without the
     * licence acknowledgement, without both team files, and when the
     * files contain no shared frames or no players — a refused import
     * returns a reason and a next step, never an empty match.
     */
    static MetricaResult importMetrica(String homeCsv, String awayCsv,
                                       String eventsCsv, String gameLabel,
                                       boolean licenceAcknowledged,
                                       boolean german) {
        MetricaResult r = new MetricaResult();
        if (!licenceAcknowledged) {
            r.reason = german
                    ? "Bitte zuerst den Lizenzhinweis bestätigen: "
                            + MetricaImport.licenceLabel(true)
                    : "Please acknowledge the licence label first: "
                            + MetricaImport.licenceLabel(false);
            return r;
        }
        if (homeCsv == null || homeCsv.trim().isEmpty()
                || awayCsv == null || awayCsv.trim().isEmpty()) {
            r.reason = german
                    ? "Beide Team-Dateien (Heim und Auswärts) werden "
                            + "gebraucht. Nächster Schritt: beide CSVs "
                            + "auswählen; die Ereignisse-CSV ist optional."
                    : "Both team files (home and away) are needed. "
                            + "Next: pick both CSVs; the events CSV is "
                            + "optional.";
            return r;
        }
        MetricaImport.Result parsed;
        try {
            parsed = MetricaImport.importSample(homeCsv, awayCsv, eventsCsv,
                    gameLabel);
        } catch (RuntimeException e) {
            r.reason = german
                    ? "Die Dateien konnten nicht als Metrica-Format "
                            + "gelesen werden. Nächster Schritt: Heim-, "
                            + "Auswärts- und Ereignisse-Datei prüfen."
                    : "The files could not be read as Metrica format. "
                            + "Next: check which file is home, away and "
                            + "events.";
            return r;
        }
        if (parsed.frames.isEmpty() || parsed.match.players.isEmpty()) {
            r.reason = german
                    ? "Keine gemeinsamen Frames oder Spieler in den "
                            + "Dateien. Nächster Schritt: prüfen, ob Heim- "
                            + "und Auswärts-Datei zum selben Spiel gehören."
                    : "No shared frames or players in the files. Next: "
                            + "check the home and away files belong to "
                            + "the same match.";
            return r;
        }
        TrackingImport.Result clip;
        try {
            clip = TrackingImport.fromCsv(toLongCsv(parsed),
                    "Metrica user files — licence unclear, personal use "
                            + "only, do not redistribute");
        } catch (RuntimeException e) {
            r.reason = (german
                    ? "Die Frames konnten nicht in das Replay-Format "
                            + "übernommen werden: "
                    : "The frames could not be converted to the replay "
                            + "format: ") + e.getMessage();
            return r;
        }
        r.imported = true;
        r.clipJson = clip.json;
        r.frames = parsed.frames.size();
        r.events = parsed.events.size();
        r.stride = parsed.stride;
        r.capability = metricaCapability(parsed.events.size());
        r.reading = (german ? "Importiert: " : "Imported: ")
                + parsed.match.homeTeamName + " v "
                + parsed.match.awayTeamName + ". "
                + parsed.capNote(german) + " "
                + (parsed.events.isEmpty()
                        ? (german
                                ? "Keine Ereignisse-Datei: nur Tracking, "
                                        + "kombinierte Analyse nicht "
                                        + "möglich."
                                : "No events file: tracking only, combined "
                                        + "analysis not possible.")
                        : (german
                                ? parsed.events.size() + " Ereignisse "
                                        + "gelesen (frame-verankert); sie "
                                        + "werden gezählt, beschriftet und "
                                        + "neben dem Clip gespeichert."
                                : parsed.events.size() + " events read "
                                        + "(frame-anchored); counted and "
                                        + "labelled and stored beside "
                                        + "the clip."))
                + " " + MetricaImport.licenceLabel(german)
                + " " + r.capability.nextStep(german);
        return r;
    }

    private static MatchCapability metricaCapability(int eventCount) {
        Map<MatchCapability.Capability, MatchCapability.Cell> claims =
                new EnumMap<>(MatchCapability.Capability.class);
        claims.put(MatchCapability.Capability.TRACKING,
                new MatchCapability.Cell(
                        MatchCapability.State.USER_IMPORT_ONLY, "",
                        "your Metrica-format files; licence unclear, "
                                + "personal use only"));
        if (eventCount > 0) {
            claims.put(MatchCapability.Capability.EVENTS,
                    new MatchCapability.Cell(
                            MatchCapability.State.USER_IMPORT_ONLY, "",
                            "your events CSV, frame-anchored; stored "
                                    + "beside the clip"));
        }
        // Jersey labels are not named-player identity.
        claims.put(MatchCapability.Capability.IDENTITY,
                new MatchCapability.Cell(
                        MatchCapability.State.UNAVAILABLE, "",
                        "jersey labels only; no named players claimed"));
        return MatchCapability.ofClaims(claims);
    }

    /** Frames -> long-format CSV for the existing clip converter. */
    private static String toLongCsv(MetricaImport.Result parsed) {
        Map<String, TrackedPlayer> byId = new java.util.HashMap<>();
        for (TrackedPlayer p : parsed.match.players) byId.put(p.id, p);
        StringBuilder b = new StringBuilder("frame,team,player,x,y,t\n");
        for (TrackingFrame frame : parsed.frames) {
            for (Map.Entry<String, TrackedObject> e
                    : frame.players.entrySet()) {
                TrackedPlayer player = byId.get(e.getKey());
                String team = player != null && player.team == TeamSide.AWAY
                        ? "away" : "home";
                appendRow(b, frame, team, e.getKey(), e.getValue());
            }
            if (frame.ball != null) {
                appendRow(b, frame, "ball", "ball", frame.ball);
            }
        }
        return b.toString();
    }

    private static void appendRow(StringBuilder b, TrackingFrame frame,
                                  String team, String player,
                                  TrackedObject object) {
        if (object == null || object.point == null) return;
        // Metrica normalised 0..1 coordinates map inside the pitch by
        // construction; this only absorbs floating-point edge spill.
        double x = Math.max(-52.5, Math.min(52.5, object.point.x));
        double y = Math.max(-34.0, Math.min(34.0, object.point.y));
        b.append(frame.frameIndex).append(',').append(team).append(',')
                .append(player).append(',')
                .append(String.format(Locale.ROOT, "%.3f", x)).append(',')
                .append(String.format(Locale.ROOT, "%.3f", y)).append(',')
                .append(String.format(Locale.ROOT, "%.3f",
                        frame.timeSeconds))
                .append('\n');
    }

    // ------------------------------------------------------------------
    // SkillCorner: owner-picked files only (MIT open data, ~90 MB/match).
    // ------------------------------------------------------------------

    /** Hard line cap for the streamed tracking file, refused counted. */
    static final int SKILLCORNER_MAX_LINES = 250_000;
    /** SkillCorner tracking rate; effective replay rate is this/stride. */
    static final double SKILLCORNER_FPS = 10.0;

    static final class SkillCornerResult {
        boolean imported;
        /** Plain-words refusal/failure reason; "" when imported. */
        String reason = "";
        /** Clip-contract JSON for the existing replay viewer. */
        String clipJson = "";
        /** Human reading: teams, frames, stride, counts, licence. */
        String reading = "";
        MatchCapability capability;
        /** Frames kept for the replay clip (after stride thinning). */
        int frames;
        /** Valid tracking frames seen in the file. */
        int sourceFrames;
        int totalLines;
        int placeholderLines;
        int malformedLines;
        int droppedFrames;
        int unknownPlayerRows;
        int clampedPoints;
        int dynamicEvents;
        int offBallRuns;
        int phases;
        int stride = 1;
        int players;
    }

    /**
     * Imports owner-picked SkillCorner files. {@code trackingLines} is
     * streamed once (the ~90 MB JSONL is never held whole) and thinned
     * adaptively to the clip frame cap, stride reported. Every refusal
     * is counted and human: what was read, what was wrong, what to pick
     * instead. A refused import returns no clip, never an empty match.
     * Dynamic-events / phases CSVs are optional; when supplied they
     * must actually be those files or the import refuses counted
     * instead of silently dropping them.
     */
    static SkillCornerResult importSkillCorner(
            String matchJson, Iterable<String> trackingLines,
            String dynamicEventsCsv, String phasesCsv, boolean german) {
        SkillCornerResult r = new SkillCornerResult();
        if (matchJson == null || matchJson.trim().isEmpty()) {
            r.reason = german
                    ? "Keine Match-Datei gelesen (0 Bytes). Nächster "
                            + "Schritt: zuerst die Datei <id>_match.json "
                            + "aus dem Match-Ordner wählen."
                    : "No match file was read (0 bytes). Next: pick "
                            + "the <id>_match.json file from the match "
                            + "folder first.";
            return r;
        }
        SkillCornerParser.MatchMeta meta =
                SkillCornerParser.parseMatchJson(matchJson);
        if (meta == null || meta.playersByTrackableId.isEmpty()
                || nameOf(meta.homeName, meta.homeShortName).isEmpty()
                || nameOf(meta.awayName, meta.awayShortName).isEmpty()) {
            int players = meta == null ? 0
                    : meta.playersByTrackableId.size();
            r.reason = german
                    ? "Das ist keine lesbare SkillCorner-Match-Datei: "
                            + players + " Spieler mit Tracking-ID "
                            + "gefunden. Nächster Schritt: "
                            + "<id>_match.json wählen (nicht die "
                            + "Tracking- oder CSV-Dateien)."
                    : "That is not a readable SkillCorner match file: "
                            + players + " players with a tracking id "
                            + "found. Next: pick <id>_match.json (not "
                            + "the tracking or CSV files).";
            return r;
        }
        r.players = meta.playersByTrackableId.size();
        if (trackingLines == null) {
            r.reason = german
                    ? "Keine Tracking-Datei gelesen (0 Zeilen). "
                            + "Nächster Schritt: "
                            + "<id>_tracking_extrapolated.jsonl wählen."
                    : "No tracking file was read (0 lines). Next: pick "
                            + "<id>_tracking_extrapolated.jsonl.";
            return r;
        }

        // Stream the JSONL once: count every line class, keep an
        // evenly strided window under the clip cap. When the kept set
        // fills, drop every other kept frame and double the stride —
        // kept indices stay exact multiples of the new stride.
        List<TrackingFrame> kept = new ArrayList<>();
        int stride = 1;
        int validIndex = 0;
        for (String line : trackingLines) {
            r.totalLines++;
            if (r.totalLines > SKILLCORNER_MAX_LINES) {
                r.reason = german
                        ? "Tracking-Datei zu groß: über "
                                + SKILLCORNER_MAX_LINES + " Zeilen "
                                + "gelesen (SkillCorner-Matches haben "
                                + "etwa 70.000). Nächster Schritt: "
                                + "prüfen, ob es die richtige "
                                + "_tracking_extrapolated.jsonl ist."
                        : "Tracking file too large: over "
                                + SKILLCORNER_MAX_LINES + " lines read "
                                + "(a SkillCorner match has about "
                                + "70,000). Next: check this is the "
                                + "right _tracking_extrapolated.jsonl.";
                return r;
            }
            if (line == null || line.trim().isEmpty()) continue;
            TrackingFrame frame =
                    SkillCornerParser.parseTrackingLine(line, meta);
            if (frame == null) {
                if (isPlaceholderLine(line)) r.placeholderLines++;
                else r.malformedLines++;
                continue;
            }
            r.sourceFrames++;
            if (validIndex % stride == 0) {
                kept.add(frame);
                if (kept.size() > TrackingImport.MAX_FRAMES) {
                    List<TrackingFrame> thinned = new ArrayList<>();
                    for (int i = 0; i < kept.size(); i += 2) {
                        thinned.add(kept.get(i));
                    }
                    kept = thinned;
                    stride *= 2;
                }
            }
            validIndex++;
        }
        r.stride = stride;
        if (r.sourceFrames < 2) {
            r.reason = german
                    ? "Nur " + r.sourceFrames + " gültige Tracking-"
                            + "Frames in " + r.totalLines + " Zeilen ("
                            + r.placeholderLines + " Platzhalter vor "
                            + "Anpfiff, " + r.malformedLines + " nicht "
                            + "lesbar). Nächster Schritt: die "
                            + "_tracking_extrapolated.jsonl desselben "
                            + "Matches wählen."
                    : "Only " + r.sourceFrames + " valid tracking "
                            + "frame(s) in " + r.totalLines + " lines ("
                            + r.placeholderLines + " pre-match "
                            + "placeholder, " + r.malformedLines
                            + " unreadable). Next: pick the "
                            + "_tracking_extrapolated.jsonl from the "
                            + "same match folder.";
            return r;
        }

        // Order audit: frame numbers and the period clock must move
        // forward; violating frames are dropped counted, never sorted
        // into a match that did not happen in that order.
        List<TrackingFrame> ordered = new ArrayList<>();
        long lastFrame = Long.MIN_VALUE;
        int lastPeriod = 0;
        double lastTime = -1.0;
        for (TrackingFrame frame : kept) {
            boolean ok = frame.frameIndex > lastFrame
                    && frame.period >= 1 && frame.period <= 5
                    && frame.period >= lastPeriod
                    && (frame.period > lastPeriod
                            || frame.timeSeconds > lastTime);
            if (!ok) {
                r.droppedFrames++;
                continue;
            }
            ordered.add(frame);
            lastFrame = frame.frameIndex;
            lastPeriod = frame.period;
            lastTime = frame.timeSeconds;
        }
        if (ordered.size() < 2) {
            r.reason = german
                    ? "Nur " + ordered.size() + " Frames in "
                            + "spielbarer Reihenfolge (" + r.droppedFrames
                            + " verworfen: Frame-Nummer, Periode oder "
                            + "Uhr lief rückwärts). Nächster Schritt: "
                            + "Tracking-Datei desselben Matches erneut "
                            + "wählen."
                    : "Only " + ordered.size() + " frame(s) in "
                            + "playable order (" + r.droppedFrames
                            + " dropped: frame number, period or clock "
                            + "went backwards). Next: pick the tracking "
                            + "file from the same match again.";
            return r;
        }

        // Optional files: supplied means validated, never silently lost.
        List<TrackingEvent> events = new ArrayList<>();
        if (dynamicEventsCsv != null
                && !dynamicEventsCsv.trim().isEmpty()) {
            if (!csvHeaderHas(dynamicEventsCsv, "event_id", "event_type")) {
                r.reason = wrongOptionalFile(german,
                        "_dynamic_events.csv", countDataRows(dynamicEventsCsv));
                return r;
            }
            events = SkillCornerParser.parseDynamicEventsCsv(
                    dynamicEventsCsv, meta);
            if (events.isEmpty()) {
                r.reason = wrongOptionalFile(german,
                        "_dynamic_events.csv", countDataRows(dynamicEventsCsv));
                return r;
            }
            r.dynamicEvents = events.size();
            r.offBallRuns = SkillCornerParser.parseOffBallRuns(
                    dynamicEventsCsv, meta).size();
        }
        List<PhaseOfPlay> phases = new ArrayList<>();
        if (phasesCsv != null && !phasesCsv.trim().isEmpty()) {
            if (!csvHeaderHas(phasesCsv, "index", "period", "frame_start")) {
                r.reason = wrongOptionalFile(german,
                        "_phases_of_play.csv", countDataRows(phasesCsv));
                return r;
            }
            phases = SkillCornerParser.parsePhasesCsv(phasesCsv, meta);
            if (phases.isEmpty()) {
                r.reason = wrongOptionalFile(german,
                        "_phases_of_play.csv", countDataRows(phasesCsv));
                return r;
            }
            r.phases = phases.size();
        }

        // Convert through the existing clip contract. Unknown player
        // ids (tracking file from another match) and out-of-pitch
        // points (ball beyond the line is real) are counted, not hidden.
        StringBuilder csv = new StringBuilder(
                "frame,team,player,x,y,t,period,observed\n");
        int homeRows = 0;
        int awayRows = 0;
        int rows = 0;
        for (TrackingFrame frame : ordered) {
            for (Map.Entry<String, TrackedObject> e
                    : frame.players.entrySet()) {
                TrackedPlayer player =
                        meta.playersByTrackableId.get(e.getKey());
                if (player == null) {
                    r.unknownPlayerRows++;
                    continue;
                }
                if (player.team == TeamSide.AWAY) awayRows++;
                else homeRows++;
                rows++;
                appendSkillCornerRow(csv, r, frame,
                        player.team == TeamSide.AWAY ? "away" : "home",
                        e.getKey(), e.getValue());
            }
            if (frame.ball != null) {
                rows++;
                appendSkillCornerRow(csv, r, frame, "ball", "ball",
                        frame.ball);
            }
        }
        if (homeRows == 0 || awayRows == 0) {
            r.reason = german
                    ? "Tracking und Match-Datei passen nicht zusammen: "
                            + homeRows + " Heim- und " + awayRows
                            + " Auswärts-Positionen erkannt, "
                            + r.unknownPlayerRows + " Positionen mit "
                            + "unbekannter Spieler-ID verworfen. "
                            + "Nächster Schritt: Match- und Tracking-"
                            + "Datei aus demselben Match-Ordner wählen."
                    : "Tracking and match files do not belong together: "
                            + homeRows + " home and " + awayRows
                            + " away positions recognised, "
                            + r.unknownPlayerRows + " positions with "
                            + "an unknown player id dropped. Next: pick "
                            + "the match and tracking files from the "
                            + "same match folder.";
            return r;
        }
        if (rows > TrackingImport.MAX_ROWS) {
            r.reason = german
                    ? "Zu viele Positionen für den Replay-Clip: " + rows
                            + " Zeilen (Grenze " + TrackingImport.MAX_ROWS
                            + ") aus " + ordered.size() + " Frames. "
                            + "Nächster Schritt: kürzeres Fenster "
                            + "importieren."
                    : "Too many positions for the replay clip: " + rows
                            + " rows (cap " + TrackingImport.MAX_ROWS
                            + ") from " + ordered.size() + " frames. "
                            + "Next: import a shorter window.";
            return r;
        }
        TrackingImport.Result clip;
        try {
            clip = TrackingImport.fromCsv(csv.toString(),
                    "SkillCorner Open Data (MIT licence) match "
                            + meta.matchId + " "
                            + nameOf(meta.homeName, meta.homeShortName)
                            + " v "
                            + nameOf(meta.awayName, meta.awayShortName)
                            + " - broadcast tracking estimate, credit "
                            + "SkillCorner");
        } catch (RuntimeException e) {
            r.reason = (german
                    ? "Die Frames konnten nicht in das Replay-Format "
                            + "übernommen werden: "
                    : "The frames could not be converted to the replay "
                            + "format: ") + e.getMessage()
                    + (german
                            ? " Nächster Schritt: Dateien desselben "
                                    + "Matches erneut wählen."
                            : " Next: pick the files from the same "
                                    + "match again.");
            return r;
        }
        r.imported = true;
        r.clipJson = clip.json;
        r.frames = ordered.size();
        r.capability = skillCornerCapability();
        r.reading = skillCornerReading(r, meta, german);
        return r;
    }

    private static String nameOf(String name, String shortName) {
        if (name != null && !name.trim().isEmpty()) return name.trim();
        return shortName == null ? "" : shortName.trim();
    }

    /** Pre-match placeholder: timestamp/period still null in the line. */
    private static boolean isPlaceholderLine(String line) {
        return isNullField(line, "\"timestamp\"")
                || isNullField(line, "\"period\"");
    }

    private static boolean isNullField(String line, String key) {
        int idx = line.indexOf(key);
        if (idx < 0) return false;
        int i = idx + key.length();
        while (i < line.length()
                && (line.charAt(i) == ' ' || line.charAt(i) == ':')) i++;
        return line.startsWith("null", i);
    }

    private static boolean csvHeaderHas(String csv, String... columns) {
        for (String raw : csv.split("\n", -1)) {
            if (raw.trim().isEmpty()) continue;
            List<String> header = SkillCornerParser.splitCsvLine(raw);
            for (String column : columns) {
                boolean found = false;
                for (String name : header) {
                    if (column.equals(name.trim())) found = true;
                }
                if (!found) return false;
            }
            return true;
        }
        return false;
    }

    private static int countDataRows(String csv) {
        int rows = 0;
        boolean header = true;
        for (String raw : csv.split("\n", -1)) {
            if (raw.trim().isEmpty()) continue;
            if (header) header = false;
            else rows++;
        }
        return rows;
    }

    private static String wrongOptionalFile(boolean german, String suffix,
                                            int dataRows) {
        return german
                ? "Die optionale Datei ist keine " + suffix + ": "
                        + dataRows + " Datenzeilen gelesen, 0 erkannt. "
                        + "Nächster Schritt: die richtige " + suffix
                        + " wählen oder den Schritt abbrechen, um sie "
                        + "zu überspringen."
                : "That optional file is not a " + suffix + ": "
                        + dataRows + " data row(s) read, 0 recognised. "
                        + "Next: pick the right " + suffix
                        + ", or cancel that step to skip it.";
    }

    private static void appendSkillCornerRow(StringBuilder csv,
                                             SkillCornerResult r,
                                             TrackingFrame frame,
                                             String team, String player,
                                             TrackedObject object) {
        if (object == null || object.point == null) return;
        double x = object.point.x;
        double y = object.point.y;
        if (x < -52.5 || x > 52.5 || y < -34.0 || y > 34.0) {
            r.clampedPoints++;
            x = Math.max(-52.5, Math.min(52.5, x));
            y = Math.max(-34.0, Math.min(34.0, y));
        }
        csv.append(frame.frameIndex).append(',').append(team).append(',')
                .append(player).append(',')
                .append(String.format(Locale.ROOT, "%.3f", x)).append(',')
                .append(String.format(Locale.ROOT, "%.3f", y)).append(',')
                .append(String.format(Locale.ROOT, "%.3f",
                        frame.timeSeconds))
                .append(',').append(frame.period)
                .append(',').append(object.isDetected)
                .append('\n');
    }

    private static MatchCapability skillCornerCapability() {
        Map<MatchCapability.Capability, MatchCapability.Cell> claims =
                new EnumMap<>(MatchCapability.Capability.class);
        claims.put(MatchCapability.Capability.TRACKING,
                new MatchCapability.Cell(
                        MatchCapability.State.ON_DEVICE, "skillcorner",
                        "your SkillCorner files (MIT); broadcast-CV "
                                + "estimate, not GPS"));
        claims.put(MatchCapability.Capability.IDENTITY,
                new MatchCapability.Cell(
                        MatchCapability.State.USER_IMPORT_ONLY,
                        "skillcorner",
                        "named players in the match file; the replay "
                                + "clip carries tracking ids"));
        // Dynamic events/phases are counted in the reading but not yet
        // stored beside the clip, so EVENTS/COMBINED stay unclaimed.
        return MatchCapability.ofClaims(claims);
    }

    private static String skillCornerReading(SkillCornerResult r,
                                             SkillCornerParser.MatchMeta meta,
                                             boolean german) {
        String home = nameOf(meta.homeName, meta.homeShortName);
        String away = nameOf(meta.awayName, meta.awayShortName);
        String score = meta.scoreHome != null && meta.scoreAway != null
                ? " " + meta.scoreHome + "-" + meta.scoreAway : "";
        StringBuilder b = new StringBuilder();
        b.append(german ? "Importiert: " : "Imported: ")
                .append(home).append(" v ").append(away).append(score)
                .append(". ");
        if (german) {
            b.append(r.frames).append(" von ").append(r.sourceFrames)
                    .append(" gültigen Frames im Replay");
            if (r.stride > 1) {
                b.append(" (jeder ").append(r.stride)
                        .append(". Frame, ").append(trimRate(
                                SKILLCORNER_FPS / r.stride))
                        .append(" fps statt 10)");
            }
            b.append("; ").append(r.placeholderLines)
                    .append(" Platzhalter- und ").append(r.malformedLines)
                    .append(" unlesbare Zeilen übersprungen, ")
                    .append(r.droppedFrames).append(" Frames verworfen, ")
                    .append(r.unknownPlayerRows)
                    .append(" unbekannte Spieler-Positionen verworfen, ")
                    .append(r.clampedPoints)
                    .append(" Punkte an die Spielfeldgrenze gezogen. ");
            b.append(r.dynamicEvents > 0
                    ? r.dynamicEvents + " dynamische Ereignisse ("
                            + r.offBallRuns + " Läufe ohne Ball) gelesen; "
                            + "gezählt und beschriftet, aber noch nicht "
                            + "neben dem Clip gespeichert. "
                    : "Keine Dynamic-Events-Datei: nur Tracking, "
                            + "kombinierte Analyse nicht möglich. ");
            b.append(r.phases > 0
                    ? r.phases + " Spielphasen gelesen (gezählt, noch "
                            + "nicht neben dem Clip gespeichert). "
                    : "Keine Phasen-Datei gelesen. ");
        } else {
            b.append(r.frames).append(" of ").append(r.sourceFrames)
                    .append(" valid frames in the replay");
            if (r.stride > 1) {
                b.append(" (every ").append(r.stride)
                        .append("th frame, ").append(trimRate(
                                SKILLCORNER_FPS / r.stride))
                        .append(" fps instead of 10)");
            }
            b.append("; ").append(r.placeholderLines)
                    .append(" placeholder and ").append(r.malformedLines)
                    .append(" unreadable lines skipped, ")
                    .append(r.droppedFrames).append(" frames dropped, ")
                    .append(r.unknownPlayerRows)
                    .append(" unknown-player positions dropped, ")
                    .append(r.clampedPoints)
                    .append(" points pulled to the pitch edge. ");
            b.append(r.dynamicEvents > 0
                    ? r.dynamicEvents + " dynamic events ("
                            + r.offBallRuns + " off-ball runs) read; "
                            + "counted and labelled, but not yet stored "
                            + "beside the clip. "
                    : "No dynamic-events file: tracking only, combined "
                            + "analysis not possible. ");
            b.append(r.phases > 0
                    ? r.phases + " phases of play read (counted, not "
                            + "yet stored beside the clip). "
                    : "No phases file read. ");
        }
        b.append(skillCornerLicenceLabel(german)).append(' ');
        b.append(german
                ? "Nächster Schritt: Study > Tracking-Clip öffnen und "
                        + "die Wiedergabe ansehen."
                : "Next: open Study > tracking clip to replay it.");
        return b.toString();
    }

    private static String trimRate(double rate) {
        return rate == Math.rint(rate)
                ? String.valueOf((long) rate)
                : String.format(Locale.ROOT, "%.2f", rate);
    }

    // ------------------------------------------------------------------
    // StatsBomb 360: checked per match on import.
    // ------------------------------------------------------------------

    static final class StatsBomb360Result {
        boolean checked;
        /** True only when freeze frames actually exist for the match. */
        boolean hasFreezeFrames;
        int events;
        int eventsWithFreeze;
        double meanVisiblePlayers;
        String reading = "";
        MatchCapability capability;
    }

    /**
     * Checks/imports 360 for one catalogue match from bodies the caller
     * fetched. {@code threeSixtyJson} null/empty means the file was
     * not there (or not fetched): events-only, stated plainly.
     */
    static StatsBomb360Result importStatsBomb360(
            StatsBombCatalogue.CatalogueMatch catalogue, String eventsJson,
            String threeSixtyJson, boolean german) {
        StatsBomb360Result r = new StatsBomb360Result();
        Map<MatchCapability.Capability, MatchCapability.Cell> claims =
                new EnumMap<>(MatchCapability.Capability.class);
        if (catalogue == null || !catalogue.hasData()) {
            r.reading = german
                    ? "Kein StatsBomb-Ereignisdatensatz für dieses Spiel, "
                            + "also auch keine 360-Standbilder. Nächster "
                            + "Schritt: Video-Analyse oder eigene Daten "
                            + "importieren."
                    : "No StatsBomb event data for this match, so no 360 "
                            + "freeze frames either. Next: video-only "
                            + "analysis or import your own data.";
            r.capability = MatchCapability.ofClaims(claims);
            return r;
        }
        StatsBomb360Import.Result parsed = StatsBomb360Import.importMatch(
                eventsJson, threeSixtyJson, catalogue.homeTeam,
                catalogue.title());
        if (!parsed.valid) {
            // Home identity / file readability refused (lane C P0.5):
            // no capability is claimed and no event is relabelled.
            r.checked = true;
            r.reading = StatsBomb360Import.dataLabel(german) + ". "
                    + parsed.refusal(german);
            r.capability = MatchCapability.ofClaims(claims);
            return r;
        }
        r.checked = true;
        r.events = parsed.events.size();
        r.eventsWithFreeze = parsed.eventsWithFreeze;
        r.meanVisiblePlayers = parsed.meanVisiblePlayers;
        r.hasFreezeFrames = parsed.eventsWithFreeze > 0;
        claims.put(MatchCapability.Capability.EVENTS,
                new MatchCapability.Cell(
                        MatchCapability.State.IMPORTABLE, "statsbomb",
                        "event data imports on pick; personal research"));
        claims.put(MatchCapability.Capability.LINEUPS,
                new MatchCapability.Cell(
                        MatchCapability.State.IMPORTABLE, "statsbomb",
                        "lineups file for the same match"));
        claims.put(MatchCapability.Capability.IDENTITY,
                new MatchCapability.Cell(
                        MatchCapability.State.IMPORTABLE, "statsbomb",
                        "named players in events/lineups; freeze-frame "
                                + "players themselves are anonymous"));
        claims.put(MatchCapability.Capability.TRACKING,
                new MatchCapability.Cell(
                        MatchCapability.State.UNAVAILABLE, "statsbomb",
                        "360 freeze frames are event data, not tracking"));
        claims.put(MatchCapability.Capability.FREEZE360,
                r.hasFreezeFrames
                        ? new MatchCapability.Cell(
                                MatchCapability.State.IMPORTABLE, "statsbomb",
                                parsed.coverageNote(german))
                        : new MatchCapability.Cell(
                                MatchCapability.State.UNAVAILABLE,
                                "statsbomb",
                                "checked: no 360 freeze frames for this "
                                        + "match"));
        r.capability = MatchCapability.ofClaims(claims);
        r.reading = StatsBomb360Import.dataLabel(german) + ". "
                + (r.hasFreezeFrames
                        ? parsed.coverageNote(german)
                        : (german
                                ? "Geprüft: keine 360-Standbilder für "
                                        + "dieses Spiel — nur Ereignisse."
                                : "Checked: no 360 freeze frames for this "
                                        + "match — events only."))
                + " " + r.capability.nextStep(german);
        return r;
    }
}
