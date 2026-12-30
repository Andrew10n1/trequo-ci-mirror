package com.pitchcraft.coach.tracking;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * On-device persistence for imported events and 360 freeze frames
 * (partial #2, 23 Dec 2026).
 *
 * <p>Before this store, a Metrica-format import converted its tracking
 * frames to the replay clip but only <i>counted</i> the frame-anchored
 * events, and a StatsBomb 360 check only <i>counted</i> freeze frames —
 * both were lost on restart, so combined/event analysis after relaunch
 * had nothing to work with. This store persists one bundle per kind in
 * app-private storage ({@code filesDir}, passed in by the caller; pure
 * {@code java.io} here so it is unit-testable without Android), reloads
 * it on restart, and exposes the analysis accessors
 * ({@link Bundle#syncWith}, {@link Bundle#countByType},
 * {@link Bundle#freezeFrameForEvent}, coverage) the replay/analysis
 * surfaces consume.
 *
 * <p><b>Licence / register rules are enforced in the store, not left to
 * callers:</b>
 * <ul>
 *   <li>Metrica is EXCLUDED from the source register (no licence found;
 *       personal use creates no grant). A Metrica bundle is refused
 *       unless it is marked user-files-only and carries
 *       {@link MetricaImport#licenceLabel}. Nothing here fetches or
 *       bundles Metrica data; only files the owner picked are stored,
 *       on this device, and the label travels inside the stored file
 *       and in every {@link Bundle#summary}.</li>
 *   <li>StatsBomb 360 is a registered DATA_PERSONAL source: personal
 *       research on this device, credit StatsBomb, no redistribution
 *       of raw data. A 360 bundle is refused unless its label says
 *       freeze frames / not tracking with StatsBomb credit
 *       ({@link StatsBomb360Import#dataLabel}). Freeze frames stay
 *       sparse event data — missing players are never estimated.</li>
 * </ul>
 * The same gate runs on load, so a tampered or mislabelled file is
 * refused with counts instead of being analysed under a false label.
 *
 * <p><b>Malformed data is refused whole, with counts</b> — never
 * partially saved or silently trimmed: non-finite times/coordinates,
 * duplicate event ids, over-cap bundles and blank provenance all fail
 * {@link #save} before anything is written. Writes are atomic
 * (temp file + rename in the same directory); importing a new bundle
 * of a kind replaces the previous one of that kind (the one-cached-
 * match policy of {@link TrackingCache}), and the two kinds never
 * overwrite each other.
 */
public final class ImportedEventFrameStore {

    /** Stored-file contract; bump only with a reader for the old shape. */
    public static final String CONTRACT = "trequo.imported-events/1";
    /** A full match is ~4k events; this cap is headroom, not a target. */
    public static final int MAX_EVENTS = 20000;
    public static final int MAX_FREEZE_FRAMES = 20000;
    public static final int MAX_PLAYERS = 200;
    /** Stored files larger than this are refused unread. */
    public static final long MAX_FILE_BYTES = 32L * 1024L * 1024L;

    private ImportedEventFrameStore() {}

    public enum Kind {
        /** Owner-picked Metrica-format files; register-EXCLUDED. */
        METRICA_USER_FILES("metrica-user-events.json"),
        /** StatsBomb open-data events + 360 freeze frames; DATA_PERSONAL. */
        STATSBOMB_360("statsbomb-360-events.json");

        public final String fileName;

        Kind(String fileName) {
            this.fileName = fileName;
        }
    }

    /** Refused save/load: message carries the counts behind the refusal. */
    public static final class StoreException extends IOException {
        public StoreException(String message) {
            super(message);
        }
    }

    /** One persisted import: events, optional freeze frames, provenance. */
    public static final class Bundle {
        public final Kind kind;
        public final String matchLabel;
        public final String homeTeamName;
        public final String awayTeamName;
        /** Licence label shown wherever this data is displayed. */
        public final String licenceLabel;
        /** Where the data came from + register status, stored verbatim. */
        public final String provenance;
        /** True only for owner-picked files (required for Metrica). */
        public final boolean userFilesOnly;
        public final long importedAtEpochMs;
        /** Tracking frames kept beside this bundle (Metrica clip; 0 = n/a). */
        public final int framesKept;
        /** Source frames before the replay cap/stride (0 = n/a). */
        public final int sourceFrames;
        /** Frame stride applied by the importer (1 = every frame). */
        public final int stride;
        public final List<TrackingEvent> events;
        /** Sparse 360 snapshots; empty for Metrica (frames live in the clip). */
        public final List<TrackingFrame> freezeFrames;
        /** Event id per freeze frame, aligned with {@link #freezeFrames}. */
        public final List<String> freezeEventIds;
        public final List<TrackedPlayer> players;

        public Bundle(Kind kind, String matchLabel, String homeTeamName,
                      String awayTeamName, String licenceLabel, String provenance,
                      boolean userFilesOnly, long importedAtEpochMs,
                      int framesKept, int sourceFrames, int stride,
                      List<TrackingEvent> events, List<TrackingFrame> freezeFrames,
                      List<String> freezeEventIds, List<TrackedPlayer> players) {
            this.kind = kind;
            this.matchLabel = matchLabel == null ? "" : matchLabel;
            this.homeTeamName = homeTeamName == null ? "" : homeTeamName;
            this.awayTeamName = awayTeamName == null ? "" : awayTeamName;
            this.licenceLabel = licenceLabel == null ? "" : licenceLabel;
            this.provenance = provenance == null ? "" : provenance;
            this.userFilesOnly = userFilesOnly;
            this.importedAtEpochMs = importedAtEpochMs;
            this.framesKept = framesKept;
            this.sourceFrames = sourceFrames;
            this.stride = stride;
            this.events = immutable(events);
            this.freezeFrames = immutable(freezeFrames);
            this.freezeEventIds = immutable(freezeEventIds);
            this.players = immutable(players);
        }

        private static <T> List<T> immutable(List<T> in) {
            return in == null ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(in));
        }

        // ---------------------------------------------------- analysis use --

        /** Event counts by provider type, most frequent first. */
        public Map<String, Integer> countByType() {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (TrackingEvent e : events) {
                counts.merge(e.type == null ? "" : e.type, 1, Integer::sum);
            }
            List<Map.Entry<String, Integer>> sorted =
                    new ArrayList<>(counts.entrySet());
            sorted.sort((a, b) -> b.getValue().compareTo(a.getValue()));
            Map<String, Integer> out = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> e : sorted) {
                out.put(e.getKey(), e.getValue());
            }
            return out;
        }

        public List<TrackingEvent> eventsForTeam(TeamSide side) {
            List<TrackingEvent> out = new ArrayList<>();
            for (TrackingEvent e : events) {
                if (e.team == side) out.add(e);
            }
            return out;
        }

        /** Events that actually have a stored freeze frame. */
        public int eventsWithFreeze() {
            Set<String> ids = new LinkedHashSet<>();
            for (TrackingEvent e : events) ids.add(e.id);
            int n = 0;
            for (String id : freezeEventIds) {
                if (ids.contains(id)) n++;
            }
            return n;
        }

        /** Mean visible players per freeze frame; 0 when there are none. */
        public double meanVisiblePlayers() {
            if (freezeFrames.isEmpty()) return 0.0;
            int total = 0;
            for (TrackingFrame f : freezeFrames) total += f.players.size();
            return total / (double) freezeFrames.size();
        }

        /** The stored freeze frame for one event, or null (never invented). */
        public TrackingFrame freezeFrameForEvent(String eventId) {
            if (eventId == null) return null;
            for (int i = 0; i < freezeEventIds.size()
                    && i < freezeFrames.size(); i++) {
                if (eventId.equals(freezeEventIds.get(i))) {
                    return freezeFrames.get(i);
                }
            }
            return null;
        }

        /** Nearest event to a period clock time, or null when none stored. */
        public TrackingEvent nearestEvent(int period, double timeSeconds) {
            TrackingEvent best = null;
            double bestGap = Double.MAX_VALUE;
            for (TrackingEvent e : events) {
                if (e.period != period) continue;
                double gap = Math.abs(e.timeSeconds - timeSeconds);
                if (gap < bestGap) {
                    bestGap = gap;
                    best = e;
                }
            }
            return best;
        }

        /**
         * Combined-analysis entry point: synchronise the stored events
         * onto replay frames (the Metrica clip frames, or this bundle's
         * own freeze frames when {@code frames} is null/empty). Frame-
         * anchored Metrica events land on their source frame;
         * {@link ReplaySync} withholds what it cannot place honestly.
         */
        public ReplaySync syncWith(List<TrackingFrame> frames,
                                   double offsetSeconds) {
            List<TrackingFrame> use = frames == null || frames.isEmpty()
                    ? freezeFrames : frames;
            return new ReplaySync(use, events, offsetSeconds);
        }

        /** Plain-words reading; the licence label is always included. */
        public String summary(boolean german) {
            String teams = homeTeamName.isEmpty() && awayTeamName.isEmpty()
                    ? matchLabel
                    : homeTeamName + " v " + awayTeamName;
            StringBuilder b = new StringBuilder();
            b.append(german ? "Gespeichert auf diesem Gerät: "
                    : "Stored on this device: ").append(teams).append(". ");
            if (kind == Kind.METRICA_USER_FILES) {
                b.append(german
                        ? events.size() + " frame-verankerte Ereignisse"
                        : events.size() + " frame-anchored events");
                if (framesKept > 0) {
                    b.append(german
                            ? ", " + framesKept + " Tracking-Frames im Clip"
                            : ", " + framesKept + " tracking frames in the clip");
                    if (stride > 1) {
                        b.append(german
                                ? " (jeder " + stride + ". von " + sourceFrames + ")"
                                : " (every " + stride + "th of " + sourceFrames + ")");
                    }
                }
                b.append(". ");
            } else {
                b.append(german
                        ? String.format(Locale.GERMAN,
                                "%d Ereignisse, %d mit 360-Standbild, im Schnitt "
                                        + "%.1f von 22 Spielern sichtbar. Fehlende "
                                        + "Spieler sind nicht geschätzt. ",
                                events.size(), eventsWithFreeze(),
                                meanVisiblePlayers())
                        : String.format(Locale.ROOT,
                                "%d events, %d with a 360 freeze frame, %.1f of "
                                        + "22 players visible on average. Missing "
                                        + "players are not estimated. ",
                                events.size(), eventsWithFreeze(),
                                meanVisiblePlayers()));
            }
            b.append(licenceLabel);
            return b.toString();
        }
    }

    // ------------------------------------------------------------ factories --

    /**
     * Bundle for an owner-picked Metrica-format import. Events only —
     * the tracking frames already persist as the replay clip; this is
     * the frame-anchored event layer beside it. {@code skippedEventRows}
     * is recorded in provenance so a partial events file is never
     * presented as complete.
     */
    public static Bundle metricaBundle(String matchLabel, String homeTeamName,
                                       String awayTeamName,
                                       List<TrackingEvent> events,
                                       int framesKept, int sourceFrames, int stride,
                                       int skippedEventRows,
                                       long importedAtEpochMs) {
        String provenance = "Owner-picked Metrica-format files, read on this "
                + "device only. Metrica is EXCLUDED from the source register "
                + "(no licence found): Trequo bundles and fetches nothing. "
                + "Events frame-anchored at 25 fps"
                + (skippedEventRows > 0
                        ? "; " + skippedEventRows + " malformed event row(s) "
                                + "were skipped on import and are not stored."
                        : ".");
        return new Bundle(Kind.METRICA_USER_FILES, matchLabel, homeTeamName,
                awayTeamName, MetricaImport.licenceLabel(false), provenance,
                true, importedAtEpochMs, framesKept, sourceFrames, stride,
                events, null, null, null);
    }

    /**
     * Bundle for a StatsBomb 360 import. Freeze frames are re-anchored
     * to their event ids by matching the importer's frame order to the
     * events that carry a freeze frame — the importer emits exactly one
     * frame per such event, in event order, so the pairing is by
     * construction, and {@link #validate} refuses any mismatch count.
     * Callers that hold the raw freeze-event ids should build
     * {@link Bundle} directly instead.
     */
    public static Bundle statsBomb360Bundle(StatsBomb360Import.Result parsed,
                                            List<String> freezeEventIds,
                                            long importedAtEpochMs) {
        String provenance = "StatsBomb open data, fetched on pick for "
                + "personal research on this device only (DATA_PERSONAL); "
                + "no redistribution of raw data. Freeze frames are event "
                + "data, not tracking; freeze-frame players are anonymous "
                + "positional ids, not named players.";
        return new Bundle(Kind.STATSBOMB_360, parsed.match.matchId,
                parsed.match.homeTeamName, parsed.match.awayTeamName,
                StatsBomb360Import.dataLabel(false), provenance, false,
                importedAtEpochMs, 0, 0, 1, parsed.events,
                parsed.freezeFrames, freezeEventIds, parsed.match.players);
    }

    /**
     * Event ids that carry a freeze frame, in the order
     * {@link StatsBomb360Import} emits freeze frames (event-file order).
     * Derived from the same two bodies the importer consumed, so the
     * pairing with {@code parsed.freezeFrames} is exact, not guessed
     * from timestamps.
     */
    public static List<String> freezeEventIds(String eventsJson,
                                              String threeSixtyJson) {
        Set<String> withFreeze = new LinkedHashSet<>();
        if (threeSixtyJson != null && !threeSixtyJson.trim().isEmpty()) {
            try {
                JSONArray frames = new JSONArray(threeSixtyJson);
                for (int i = 0; i < frames.length(); i++) {
                    JSONObject frame = frames.optJSONObject(i);
                    if (frame == null) continue;
                    String uuid = frame.optString("event_uuid", "");
                    if (!uuid.isEmpty()
                            && frame.optJSONArray("freeze_frame") != null) {
                        withFreeze.add(uuid);
                    }
                }
            } catch (JSONException ignored) {
                // No readable 360 file: no freeze frames, stated by counts.
            }
        }
        List<String> out = new ArrayList<>();
        if (eventsJson != null && !eventsJson.trim().isEmpty()) {
            try {
                JSONArray events = new JSONArray(eventsJson);
                for (int i = 0; i < events.length(); i++) {
                    JSONObject e = events.optJSONObject(i);
                    if (e == null) continue;
                    String id = e.optString("id", "sb-event-" + i);
                    if (withFreeze.contains(id)) out.add(id);
                }
            } catch (JSONException ignored) {
                // Unreadable events file: importer yields no events either.
            }
        }
        return out;
    }

    /**
     * One-call 360 persistence for the catalogue import route: parse,
     * pair freeze frames to events exactly, validate, store. Returns
     * the stored bundle (its summary carries coverage + licence label).
     * A missing 360 body stores an events-only bundle with that stated
     * in the counts — never an assumed freeze frame.
     */
    public static Bundle saveStatsBomb360(File filesDir, String eventsJson,
                                          String threeSixtyJson,
                                          String homeTeamName,
                                          String matchLabel,
                                          long importedAtEpochMs)
            throws IOException {
        StatsBomb360Import.Result parsed = StatsBomb360Import.importMatch(
                eventsJson, threeSixtyJson, homeTeamName, matchLabel);
        if (!parsed.valid) {
            // Refused imports store nothing (lane C P0.5); any previous
            // bundle stays untouched.
            throw new StoreException(parsed.refusalEn);
        }
        Bundle bundle = statsBomb360Bundle(parsed,
                freezeEventIds(eventsJson, threeSixtyJson), importedAtEpochMs);
        save(filesDir, bundle);
        return bundle;
    }

    // ------------------------------------------------------------------ I/O --

    public static File fileFor(File filesDir, Kind kind) {
        return new File(filesDir, kind.fileName);
    }

    /**
     * Validate then atomically replace the stored bundle of this kind.
     * A refused bundle writes nothing and leaves any previous bundle
     * of the kind untouched.
     */
    public static void save(File filesDir, Bundle bundle) throws IOException {
        validate(bundle);
        if (filesDir == null) throw new StoreException("no storage directory");
        if (!filesDir.isDirectory() && !filesDir.mkdirs()) {
            throw new StoreException("storage directory unavailable: " + filesDir);
        }
        byte[] bytes = toJson(bundle).toString()
                .getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_FILE_BYTES) {
            throw new StoreException("bundle is " + bytes.length
                    + " bytes, over the " + MAX_FILE_BYTES + "-byte store cap; "
                    + "nothing stored");
        }
        File target = fileFor(filesDir, bundle.kind);
        // Unique temp name: a fixed ".tmp" let two concurrent saves of
        // the same kind overwrite each other's temp file (lane C P1.12).
        File tmp = new File(filesDir, bundle.kind.fileName + "."
                + java.util.UUID.randomUUID() + ".tmp");
        Files.write(tmp.toPath(), bytes);
        try {
            Files.move(tmp.toPath(), target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException atomicFailed) {
            Files.move(tmp.toPath(), target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Stored bundle of this kind, or null when none was ever stored.
     * A present-but-corrupt/mislabelled file throws {@link StoreException}
     * with counts — it is never silently treated as "no data" and never
     * deleted behind the owner's back.
     */
    public static Bundle load(File filesDir, Kind kind) throws IOException {
        if (filesDir == null || kind == null) return null;
        File file = fileFor(filesDir, kind);
        if (!file.isFile()) return null;
        if (file.length() > MAX_FILE_BYTES) {
            throw new StoreException("stored " + kind + " file is "
                    + file.length() + " bytes, over the " + MAX_FILE_BYTES
                    + "-byte cap; refusing to read it");
        }
        String text = new String(Files.readAllBytes(file.toPath()),
                StandardCharsets.UTF_8);
        Bundle bundle = fromJson(text);
        if (bundle.kind != kind) {
            throw new StoreException("stored file " + kind.fileName
                    + " holds kind " + bundle.kind + ", expected " + kind
                    + "; refusing to use it");
        }
        validate(bundle);
        return bundle;
    }

    /** Remove the stored bundle of this kind; true when one was removed. */
    public static boolean clear(File filesDir, Kind kind) {
        if (filesDir == null || kind == null) return false;
        return fileFor(filesDir, kind).delete();
    }

    // ------------------------------------------------------------- validate --

    /**
     * Licence/provenance gate + structural validation with counts.
     * Runs on save and on load.
     */
    public static void validate(Bundle b) throws StoreException {
        if (b == null) throw new StoreException("no bundle to store");
        List<String> problems = new ArrayList<>();
        if (b.kind == null) problems.add("bundle kind is missing");
        if (b.framesKept < 0 || b.sourceFrames < 0 || b.stride < 1
                || (b.sourceFrames > 0 && b.framesKept > b.sourceFrames)
                || b.importedAtEpochMs < 0) {
            problems.add("frame counts/stride/import time are inconsistent (kept "
                    + b.framesKept + " of " + b.sourceFrames + ", stride "
                    + b.stride + ")");
        }
        if (b.freezeEventIds.size() != b.freezeFrames.size()) {
            problems.add(b.freezeEventIds.size() + " freeze event id(s) for "
                    + b.freezeFrames.size() + " freeze frame(s)");
        }
        if (b.licenceLabel.trim().isEmpty()) {
            problems.add("licence label is blank");
        }
        if (b.provenance.trim().isEmpty()) {
            problems.add("provenance is blank");
        }
        if (b.kind == Kind.METRICA_USER_FILES) {
            if (!b.userFilesOnly) {
                problems.add("Metrica bundle is not marked user-files-only "
                        + "(register-EXCLUDED source: only owner-picked files "
                        + "may be stored)");
            }
            String label = b.licenceLabel.toLowerCase(Locale.ROOT);
            if (!label.contains("licence unclear")
                    && !label.contains("lizenz ungeklärt")) {
                problems.add("Metrica licence label does not state the "
                        + "licence is unclear");
            }
            if (!b.freezeFrames.isEmpty()) {
                problems.add(b.freezeFrames.size() + " freeze frame(s) in a "
                        + "Metrica bundle (Metrica frames persist as the "
                        + "replay clip, not as 360 freeze frames)");
            }
        } else {
            String label = b.licenceLabel.toLowerCase(Locale.ROOT);
            if (!label.contains("statsbomb")
                    || !(label.contains("not tracking")
                            || label.contains("kein tracking"))) {
                problems.add("360 licence label must credit StatsBomb and "
                        + "state freeze frames are not tracking");
            }
        }
        if (b.events.size() > MAX_EVENTS) {
            problems.add(b.events.size() + " events over the " + MAX_EVENTS
                    + " cap");
        }
        if (b.freezeFrames.size() > MAX_FREEZE_FRAMES) {
            problems.add(b.freezeFrames.size() + " freeze frames over the "
                    + MAX_FREEZE_FRAMES + " cap");
        }
        if (b.players.size() > MAX_PLAYERS) {
            problems.add(b.players.size() + " players over the " + MAX_PLAYERS
                    + " cap");
        }
        if (b.freezeFrames.size() != b.freezeEventIds.size()) {
            problems.add(b.freezeFrames.size() + " freeze frames but "
                    + b.freezeEventIds.size() + " freeze event ids");
        }
        Set<String> seen = new LinkedHashSet<>();
        int duplicateIds = 0;
        int badEvents = 0;
        for (TrackingEvent e : b.events) {
            if (e == null || e.id == null || e.id.isEmpty()
                    || e.type == null || e.type.isEmpty()
                    || !Double.isFinite(e.timeSeconds) || e.timeSeconds < 0
                    || e.period < 1 || e.period > 5
                    || (e.frameStart != null && e.frameStart < 0)
                    || (e.frameEnd != null && e.frameEnd < 0)
                    || (e.frameStart != null && e.frameEnd != null
                            && e.frameEnd < e.frameStart)
                    || !finite(e.start) || !finite(e.end)) {
                badEvents++;
                continue;
            }
            if (!seen.add(e.id)) duplicateIds++;
        }
        if (badEvents > 0) {
            problems.add(badEvents + " of " + b.events.size()
                    + " event(s) malformed (blank id/type, bad period/time, "
                    + "or non-finite coordinates)");
        }
        if (duplicateIds > 0) {
            problems.add(duplicateIds + " duplicate event id(s)");
        }
        int badFrames = 0;
        for (TrackingFrame f : b.freezeFrames) {
            if (f == null || !Double.isFinite(f.timeSeconds)
                    || f.period < 1 || f.period > 5 || f.players == null) {
                badFrames++;
                continue;
            }
            if (f.players.size() > 22) badFrames++;
            for (TrackedObject o : f.players.values()) {
                if (o == null || o.point == null || !finite(o.point)) badFrames++;
            }
            if (f.ball != null && (f.ball.point == null || !finite(f.ball.point))) badFrames++;
        }
        if (badFrames > 0) {
            problems.add(badFrames + " malformed freeze-frame position(s) "
                    + "in " + b.freezeFrames.size() + " freeze frame(s)");
        }
        java.util.Set<String> freezeIds = new java.util.HashSet<>();
        int badFreezeIds = 0;
        for (String id : b.freezeEventIds) {
            if (id == null || id.isEmpty() || !seen.contains(id)
                    || !freezeIds.add(id)) badFreezeIds++;
        }
        if (badFreezeIds > 0) {
            problems.add(badFreezeIds + " freeze frame(s) with a blank, "
                    + "duplicate or unknown event id");
        }
        if (!problems.isEmpty()) {
            throw new StoreException("refused: " + String.join("; ", problems)
                    + ". Nothing stored or used.");
        }
    }

    private static boolean finite(PitchPoint p) {
        return p == null || (Double.isFinite(p.x) && Double.isFinite(p.y));
    }

    // ----------------------------------------------------------------- JSON --

    public static JSONObject toJson(Bundle b) throws StoreException {
        try {
            JSONObject root = new JSONObject();
            root.put("contract", CONTRACT);
            root.put("kind", b.kind.name());
            root.put("matchLabel", b.matchLabel);
            root.put("homeTeamName", b.homeTeamName);
            root.put("awayTeamName", b.awayTeamName);
            root.put("licenceLabel", b.licenceLabel);
            root.put("provenance", b.provenance);
            root.put("userFilesOnly", b.userFilesOnly);
            root.put("importedAtEpochMs", b.importedAtEpochMs);
            root.put("framesKept", b.framesKept);
            root.put("sourceFrames", b.sourceFrames);
            root.put("stride", b.stride);
            JSONArray events = new JSONArray();
            for (TrackingEvent e : b.events) events.put(eventJson(e));
            root.put("events", events);
            JSONArray frames = new JSONArray();
            for (int i = 0; i < b.freezeFrames.size(); i++) {
                JSONObject f = frameJson(b.freezeFrames.get(i));
                f.put("eventId", i < b.freezeEventIds.size()
                        ? b.freezeEventIds.get(i) : JSONObject.NULL);
                frames.put(f);
            }
            root.put("freezeFrames", frames);
            JSONArray players = new JSONArray();
            for (TrackedPlayer p : b.players) players.put(playerJson(p));
            root.put("players", players);
            return root;
        } catch (JSONException e) {
            throw new StoreException("could not serialise bundle: "
                    + e.getMessage());
        }
    }

    public static Bundle fromJson(String text) throws StoreException {
        JSONObject root;
        try {
            root = new JSONObject(text == null ? "" : text);
        } catch (JSONException e) {
            throw new StoreException("stored file is not valid JSON: "
                    + e.getMessage());
        }
        String contract = root.optString("contract", "");
        if (!CONTRACT.equals(contract)) {
            throw new StoreException("stored file contract is \"" + contract
                    + "\", expected \"" + CONTRACT + "\"; refusing to use it");
        }
        Kind kind;
        try {
            kind = Kind.valueOf(root.optString("kind", ""));
        } catch (IllegalArgumentException e) {
            throw new StoreException("stored file kind is \""
                    + root.optString("kind", "") + "\"; refusing to use it");
        }
        List<TrackingEvent> events = new ArrayList<>();
        JSONArray eventArray = root.optJSONArray("events");
        if (eventArray != null) {
            for (int i = 0; i < eventArray.length(); i++) {
                JSONObject e = eventArray.optJSONObject(i);
                if (e == null) {
                    throw new StoreException("event " + i + " of "
                            + eventArray.length() + " is not an object");
                }
                events.add(new TrackingEvent(
                        e.optString("id", ""), e.optInt("period", 0),
                        e.optDouble("timeSeconds", Double.NaN),
                        e.optString("type", ""), optNullable(e, "subtype"),
                        optSide(e, "team"), optNullable(e, "playerId"),
                        optNullable(e, "playerName"),
                        optPoint(e, "start"), optPoint(e, "end"),
                        optLong(e, "frameStart"), optLong(e, "frameEnd")));
            }
        }
        List<TrackingFrame> frames = new ArrayList<>();
        List<String> frameEventIds = new ArrayList<>();
        JSONArray frameArray = root.optJSONArray("freezeFrames");
        if (frameArray != null) {
            for (int i = 0; i < frameArray.length(); i++) {
                JSONObject f = frameArray.optJSONObject(i);
                if (f == null) {
                    throw new StoreException("freeze frame " + i + " of "
                            + frameArray.length() + " is not an object");
                }
                frames.add(frameFrom(f));
                frameEventIds.add(f.optString("eventId", ""));
            }
        }
        List<TrackedPlayer> players = new ArrayList<>();
        JSONArray playerArray = root.optJSONArray("players");
        if (playerArray != null) {
            for (int i = 0; i < playerArray.length(); i++) {
                JSONObject p = playerArray.optJSONObject(i);
                if (p == null) continue;
                players.add(new TrackedPlayer(p.optString("id", ""),
                        optSide(p, "team"), p.optString("teamId", ""),
                        p.has("shirtNumber") && !p.isNull("shirtNumber")
                                ? p.optInt("shirtNumber") : null,
                        p.optString("displayName", ""),
                        p.optString("position", ""),
                        p.optBoolean("isStarter", false)));
            }
        }
        return new Bundle(kind, root.optString("matchLabel", ""),
                root.optString("homeTeamName", ""),
                root.optString("awayTeamName", ""),
                root.optString("licenceLabel", ""),
                root.optString("provenance", ""),
                root.optBoolean("userFilesOnly", false),
                root.optLong("importedAtEpochMs", 0L),
                root.optInt("framesKept", 0), root.optInt("sourceFrames", 0),
                root.optInt("stride", 1), events, frames, frameEventIds,
                players);
    }

    private static JSONObject eventJson(TrackingEvent e) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", e.id);
        o.put("period", e.period);
        o.put("timeSeconds", e.timeSeconds);
        o.put("type", e.type);
        putNullable(o, "subtype", e.subtype);
        putNullable(o, "team", e.team == null ? null : e.team.name());
        putNullable(o, "playerId", e.playerId);
        putNullable(o, "playerName", e.playerName);
        putPoint(o, "start", e.start);
        putPoint(o, "end", e.end);
        putNullable(o, "frameStart", e.frameStart);
        putNullable(o, "frameEnd", e.frameEnd);
        return o;
    }

    private static JSONObject frameJson(TrackingFrame f) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("frameIndex", f.frameIndex);
        o.put("timeSeconds", f.timeSeconds);
        o.put("period", f.period);
        JSONObject players = new JSONObject();
        for (Map.Entry<String, TrackedObject> e : f.players.entrySet()) {
            players.put(e.getKey(), objectJson(e.getValue()));
        }
        o.put("players", players);
        if (f.ball == null) o.put("ball", JSONObject.NULL);
        else o.put("ball", objectJson(f.ball));
        putNullable(o, "possessionTeam",
                f.possessionTeam == null ? null : f.possessionTeam.name());
        putNullable(o, "possessionPlayerId", f.possessionPlayerId);
        return o;
    }

    private static TrackingFrame frameFrom(JSONObject f) {
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        JSONObject playerMap = f.optJSONObject("players");
        if (playerMap != null) {
            java.util.Iterator<String> keys = playerMap.keys();
            while (keys.hasNext()) {
                String id = keys.next();
                JSONObject o = playerMap.optJSONObject(id);
                if (o != null) players.put(id, objectFrom(o));
            }
        }
        JSONObject ball = f.optJSONObject("ball");
        return new TrackingFrame(f.optLong("frameIndex", 0L),
                f.optDouble("timeSeconds", Double.NaN),
                f.optInt("period", 0), players,
                ball == null ? null : objectFrom(ball),
                optSide(f, "possessionTeam"),
                optNullable(f, "possessionPlayerId"));
    }

    private static JSONObject objectJson(TrackedObject o) throws JSONException {
        JSONObject j = new JSONObject();
        j.put("x", o.point.x);
        j.put("y", o.point.y);
        j.put("isDetected", o.isDetected);
        putNullable(j, "speedMps", o.speedMps);
        putNullable(j, "confidence", o.confidence);
        return j;
    }

    private static TrackedObject objectFrom(JSONObject o) {
        return new TrackedObject(new PitchPoint(
                o.optDouble("x", Double.NaN), o.optDouble("y", Double.NaN)),
                o.optBoolean("isDetected", true),
                optDouble(o, "speedMps"), optDouble(o, "confidence"));
    }

    private static JSONObject playerJson(TrackedPlayer p) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", p.id);
        putNullable(o, "team", p.team == null ? null : p.team.name());
        o.put("teamId", p.teamId == null ? "" : p.teamId);
        putNullable(o, "shirtNumber", p.shirtNumber);
        o.put("displayName", p.displayName == null ? "" : p.displayName);
        o.put("position", p.position == null ? "" : p.position);
        o.put("isStarter", p.isStarter);
        return o;
    }

    private static void putNullable(JSONObject o, String name, Object value)
            throws JSONException {
        o.put(name, value == null ? JSONObject.NULL : value);
    }

    private static void putPoint(JSONObject o, String name, PitchPoint p)
            throws JSONException {
        if (p == null) {
            o.put(name, JSONObject.NULL);
            return;
        }
        JSONObject j = new JSONObject();
        j.put("x", p.x);
        j.put("y", p.y);
        o.put(name, j);
    }

    private static String optNullable(JSONObject o, String name) {
        return o.has(name) && !o.isNull(name) ? o.optString(name, null) : null;
    }

    private static TeamSide optSide(JSONObject o, String name) {
        String value = optNullable(o, name);
        if (value == null) return null;
        try {
            return TeamSide.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static PitchPoint optPoint(JSONObject o, String name) {
        JSONObject p = o.optJSONObject(name);
        if (p == null) return null;
        return new PitchPoint(p.optDouble("x", Double.NaN),
                p.optDouble("y", Double.NaN));
    }

    private static Long optLong(JSONObject o, String name) {
        return o.has(name) && !o.isNull(name) ? o.optLong(name) : null;
    }

    private static Double optDouble(JSONObject o, String name) {
        return o.has(name) && !o.isNull(name)
                ? o.optDouble(name, Double.NaN) : null;
    }
}
