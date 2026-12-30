package com.pitchcraft.coach.tracking;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * Reader for the clip JSON produced by {@code tools/pitch-replay-clip.py}, which
 * converts a pitch-replay clip folder ({@code match.json} + {@code frames.parquet})
 * into the one file this app can read — parquet is not readable on the phone.
 *
 * <p>The file keeps the producer's contract verbatim: frame times, roles, team
 * colours, usable/shot/mapping segments, and the per-position {@code observed}
 * flag with its {@code confidence}. Nothing here invents a position, a player
 * name or a possession claim: possession is computed by
 * {@link TrackingAnalytics#possession(PitchReplayClip.Clip)} from observed
 * positions only, and frames the producer marked unusable stay unusable.
 *
 * <p>Honesty split with event data: this is tracking data. {@code EventReplay}
 * deliberately says "this is NOT player tracking"; a clip must never be shown
 * under that wording, which is why {@link Clip#honestyLabel()} and
 * {@link Clip#dataKind()} exist and are asserted apart in the tests.
 */
public final class PitchReplayClip {

    /** The converter's output contract; bump together with the tool. */
    public static final String CONTRACT = "trequo.tracking-clip/1";
    /** The upstream contract this file was converted from. */
    public static final String FROM_CONTRACT = "pitch-replay/match.json@1";
    public static final int FORMAT_VERSION = 1;
    /** Label prefix for anything rendered from a clip. */
    public static final String TRACKING_DATA_KIND = "Tracking data";
    public static final double PITCH_LENGTH_M = 105.0;
    public static final double PITCH_WIDTH_M = 68.0;
    public static final Set<String> ROLES = Collections.unmodifiableSet(
            new LinkedHashSet<>(List.of("home", "away", "referee", "ball", "unknown")));
    public static final Set<String> SEGMENT_REASONS = Collections.unmodifiableSet(
            new LinkedHashSet<>(List.of("shot", "mapping")));
    private static final Pattern COLOUR = Pattern.compile("#[0-9A-Fa-f]{6}");
    private static final double PITCH_TOLERANCE_M = 1e-6;
    private static final double TIME_TOLERANCE_S = 1e-6;
    /** Sampling bounds: outside these the fps/unit claim is not credible. */
    public static final double MIN_FPS = 0.5;
    public static final double MAX_FPS = 120.0;
    /** Declared frame bound cap (a full match at 25 fps is ~135k). */
    public static final int MAX_N_FRAMES = 200000;
    /** Written-frame cap: the replay window, not a whole-match dump. */
    public static final int MAX_WRITTEN_FRAMES = 30000;
    /** Positions may sit this far into the run-off, no further. */
    public static final double POSITION_MARGIN_M = 5.0;
    public static final int MAX_PER_TEAM_PER_FRAME = 11;
    private static final long MAX_CLIP_BYTES = 64L * 1024 * 1024;

    private PitchReplayClip() {
    }

    /** The clip does not conform to the contract. */
    public static final class ClipFormatException extends IllegalArgumentException {
        public ClipFormatException(String message) {
            super(message);
        }
    }

    /** One usable/shot/mapping window of the clip, in absolute frame numbers. */
    public static final class Segment {
        public final int startFrame;
        public final int endFrame;
        public final boolean usable;
        /** null, "shot" or "mapping". */
        public final String reason;

        Segment(int startFrame, int endFrame, boolean usable, String reason) {
            this.startFrame = startFrame;
            this.endFrame = endFrame;
            this.usable = usable;
            this.reason = reason;
        }

        public boolean contains(long frame) {
            return frame >= startFrame && frame <= endFrame;
        }

        @Override
        public String toString() {
            return "Segment(" + startFrame + ".." + endFrame + ", usable=" + usable
                    + (reason == null ? "" : ", reason=" + reason) + ")";
        }
    }

    /** Team name + colour as the producer stated them. */
    public static final class Team {
        public final String name;
        public final String colourHex;

        Team(String name, String colourHex) {
            this.name = name;
            this.colourHex = colourHex;
        }
    }

    /** A parsed, validated clip. */
    public static final class Clip {
        public final String contract;
        public final String fromContract;
        public final int formatVersion;
        public final double fps;
        /** Contractual frame bound; {@link #frames} may be sparse after a window. */
        public final int nFrames;
        public final Pitch pitch;
        /** "left", "right" or null when the producer did not state it. */
        public final String homeAttacks;
        /** False when {@link #homeAttacks} is null: do not assert a direction. */
        public final boolean homeAttacksStated;
        public final String source;
        public final String sourceVideo;
        public final Team home;
        public final Team away;
        public final List<Segment> segments;
        public final List<TrackingFrame> frames;
        /** Metadata in the app's normalised shape (players, pitch, fps, snapshot). */
        public final TrackedMatch match;
        /** Camera footprint rows, present only when converted with --with-view. */
        public final List<double[]> view;
        /**
         * Provenance truth for this clip (Lane D): measured feed vs
         * detected-from-video vs demo-synthetic vs imported-unknown,
         * plus producer quality metadata. Every surface (viewer,
         * analytics, export, TalkBack) reads this, never a hardcoded
         * label.
         */
        public final TrackingProvenance.Info provenance;

        Clip(String contract, String fromContract, int formatVersion, double fps, int nFrames,
             Pitch pitch, String homeAttacks, String source, String sourceVideo,
             Team home, Team away, List<Segment> segments, List<TrackingFrame> frames,
             TrackedMatch match, List<double[]> view,
             TrackingProvenance.Info provenance) {
            this.contract = contract;
            this.fromContract = fromContract;
            this.formatVersion = formatVersion;
            this.fps = fps;
            this.nFrames = nFrames;
            this.pitch = pitch;
            this.homeAttacks = homeAttacks;
            this.homeAttacksStated = homeAttacks != null;
            this.source = source;
            this.sourceVideo = sourceVideo;
            this.home = home;
            this.away = away;
            this.segments = Collections.unmodifiableList(segments);
            this.frames = Collections.unmodifiableList(frames);
            this.match = match;
            this.view = Collections.unmodifiableList(view);
            this.provenance = provenance;
        }

        /**
         * What kind of data this is, for labels. Never "event data": a clip is
         * tracking, and event pages say they are not tracking.
         */
        public String dataKind() {
            return "tracking";
        }

        /** Label to show wherever a clip is drawn, e.g. "Tracking data · <source>". */
        public String honestyLabel() {
            // Lane D: the kind comes from provenance classification, so
            // detected/demo/unknown clips are never labelled measured.
            return TRACKING_DATA_KIND + " · " + provenance.shortLabelEn()
                    + " · " + source;
        }

        /**
         * Lane C data-layer source decision for this clip: the label
         * follows the producer source text (demo/detected/imported/
         * measured/unknown), never a hardcoded MEASURED_TRACKING.
         * Detection confidence is the mean producer confidence in the
         * file (NaN when none recorded); footage rights are NOT
         * attested here — the screen (Lane D) must supply the owner's
         * attestation before a DETECTED clip is showable.
         */
        public PitchSourceLabel.Decision sourceLabel() {
            double sum = 0;
            int n = 0;
            for (TrackingFrame frame : frames) {
                for (TrackedObject object : frame.players.values()) {
                    if (object.confidence != null
                            && Double.isFinite(object.confidence)) {
                        sum += object.confidence;
                        n++;
                    }
                }
            }
            return PitchSourceLabel.decide(new PitchSourceLabel.Feed(
                    PitchSourceLabel.classifyClipSource(source),
                    source, n == 0 ? Double.NaN : sum / n, false,
                    match.snapshot == null ? ""
                            : match.snapshot.attribution));
        }

        /**
         * One-line provenance note: what was observed, what was extrapolated and
         * excluded from statistics, and whether the attacking direction is known.
         */
        public String provenanceNote() {
            int observed = 0;
            int extrapolated = 0;
            for (TrackingFrame frame : frames) {
                for (TrackedObject object : frame.players.values()) {
                    if (object.isDetected) {
                        observed++;
                    } else {
                        extrapolated++;
                    }
                }
            }
            StringBuilder note = new StringBuilder();
            note.append(provenance.labelEn()).append(' ')
                    .append(provenance.quality.lineEn()).append(' ');
            note.append("Observed position ").append(observed)
                    .append(" · extrapolated ").append(extrapolated)
                    .append(" (extrapolated positions are drawn, never counted in statistics)");
            int missing = nFrames - frames.size();
            if (missing > 0) {
                note.append(" · ").append(missing)
                        .append(" declared frames not written (sampling gaps, "
                                + "never interpolated)");
            }
            int unusable = 0;
            for (Segment segment : segments) {
                if (!segment.usable) {
                    unusable += segment.endFrame - segment.startFrame + 1;
                }
            }
            if (unusable > 0) {
                note.append(" · ").append(unusable).append(" frames marked unusable by the producer");
            }
            if (!homeAttacksStated) {
                note.append(" · attacking direction not stated by the producer");
            }
            return note.toString();
        }

        /** True when every segment covering {@code frame} is marked usable. */
        public boolean usable(long frame) {
            boolean covered = false;
            for (Segment segment : segments) {
                if (segment.contains(frame)) {
                    covered = true;
                    if (!segment.usable) {
                        return false;
                    }
                }
            }
            // A frame outside every segment has no playable claim: not usable.
            return covered;
        }

        /** The reason an unusable frame is excluded ("shot", "mapping"), else null. */
        public String unusableReason(long frame) {
            for (Segment segment : segments) {
                if (segment.contains(frame) && !segment.usable) {
                    return segment.reason;
                }
            }
            return null;
        }

        public double durationSeconds() {
            return nFrames / fps;
        }

        /** The parsed frame with this absolute index, or null when not written. */
        public TrackingFrame frameAt(long frameIndex) {
            int low = 0;
            int high = frames.size() - 1;
            while (low <= high) {
                int mid = (low + high) >>> 1;
                long value = frames.get(mid).frameIndex;
                if (value == frameIndex) {
                    return frames.get(mid);
                }
                if (value < frameIndex) {
                    low = mid + 1;
                } else {
                    high = mid - 1;
                }
            }
            return null;
        }

        /** Frames inside usable segments only, in order. */
        public List<TrackingFrame> usableFrames() {
            List<TrackingFrame> out = new ArrayList<>();
            for (TrackingFrame frame : frames) {
                if (usable(frame.frameIndex)) {
                    out.add(frame);
                }
            }
            return out;
        }
    }

    /** Parse plain clip JSON. */
    public static Clip parse(String json) {
        return parse(json, null);
    }

    /**
     * Parse clip JSON, recording the date this device copied the file as the
     * snapshot date (pass null when unknown rather than inventing one).
     */
    public static Clip parse(String json, String fetchedDateIso) {
        if (json == null || json.trim().isEmpty()) {
            throw new ClipFormatException("clip JSON is empty");
        }
        JSONObject root;
        try {
            root = new JSONObject(json);
        } catch (JSONException error) {
            throw new ClipFormatException("invalid clip JSON: " + error.getMessage());
        }
        String contract = requireString(root, "contract");
        if (!CONTRACT.equals(contract)) {
            throw new ClipFormatException("unsupported contract: " + contract
                    + " (expected " + CONTRACT + ")");
        }
        String fromContract = requireString(root, "fromContract");
        if (!FROM_CONTRACT.equals(fromContract)) {
            throw new ClipFormatException("unsupported source contract: " + fromContract
                    + " (expected " + FROM_CONTRACT + ")");
        }
        int formatVersion = root.has("formatVersion") ? requireInt(root, "formatVersion") : -1;
        if (formatVersion != FORMAT_VERSION) {
            throw new ClipFormatException("unsupported formatVersion: " + formatVersion
                    + " (expected " + FORMAT_VERSION + ")");
        }
        double fps = requireFinite(root, "fps");
        if (fps < MIN_FPS || fps > MAX_FPS) {
            throw new ClipFormatException("fps " + fps + " is outside the "
                    + "credible sampling range " + MIN_FPS + ".." + MAX_FPS
                    + " — check the producer's units");
        }
        int nFrames = requireInt(root, "nFrames");
        if (nFrames < 1 || nFrames > MAX_N_FRAMES) {
            throw new ClipFormatException("nFrames " + nFrames
                    + " is outside 1.." + MAX_N_FRAMES);
        }
        JSONObject pitchJson = requireObject(root, "pitch");
        double length = requireFinite(pitchJson, "length");
        double width = requireFinite(pitchJson, "width");
        if (Math.abs(length - PITCH_LENGTH_M) > PITCH_TOLERANCE_M
                || Math.abs(width - PITCH_WIDTH_M) > PITCH_TOLERANCE_M) {
            throw new ClipFormatException("pitch is " + length + "x" + width
                    + " m; the app's geometry is " + PITCH_LENGTH_M + "x" + PITCH_WIDTH_M + " m");
        }
        String homeAttacks = null;
        if (root.has("homeAttacks") && !root.isNull("homeAttacks")) {
            homeAttacks = optionalString(root, "homeAttacks");
            if (!"left".equals(homeAttacks) && !"right".equals(homeAttacks)) {
                throw new ClipFormatException("homeAttacks must be left, right or null");
            }
        }
        String source = requireString(root, "source").trim();
        if (source.isEmpty()) {
            throw new ClipFormatException("source must be a non-empty string");
        }
        String sourceVideo = optionalString(root, "sourceVideo");
        DeclaredProvenance declared = readProvenance(root);
        Team home = readTeam(root, "home");
        Team away = readTeam(root, "away");
        List<Segment> segments = readSegments(root, nFrames);
        Map<String, TeamSide> sides = new LinkedHashMap<>();
        List<TrackingFrame> frames = readFrames(root, nFrames, fps, sides);
        List<double[]> view = readView(root, nFrames);
        TrackingSource trackingSource = trackingSourceFor(source);
        TrackedMatch match = buildMatch(trackingSource, source, home, away, fps, sides,
                homeAttacks, fetchedDateIso);
        TrackingProvenance.Info provenance = TrackingProvenance.classify(
                trackingSource, source, declared.kind, declared.quality,
                declared.rightsAttested);
        return new Clip(contract, fromContract, formatVersion, fps, nFrames,
                new Pitch(length, width), homeAttacks, source, sourceVideo,
                home, away, segments, frames, match, view, provenance);
    }

    /** Parse a plain or gzip-compressed clip file. */
    public static Clip read(InputStream in, boolean gzipped) throws IOException {
        byte[] bytes = readAll(gzipped ? new GZIPInputStream(in) : in);
        return parse(new String(bytes, StandardCharsets.UTF_8));
    }

    /**
     * Map the producer's free-text source onto an import source. Known open
     * feeds keep their own attribution; anything else is labelled as a clip so
     * the app never credits a feed it cannot name.
     */
    static TrackingSource trackingSourceFor(String source) {
        String lower = source.toLowerCase(Locale.ROOT);
        if (lower.contains("detected_from_video") || lower.contains("detected from video")) {
            return TrackingSource.DETECTED_FROM_VIDEO;
        }
        if (lower.contains("broadcast cv") || lower.contains("trequo-broadcast")) {
            return TrackingSource.BROADCAST_CV;
        }
        if (lower.contains("skillcorner") || lower.contains("skill corner")) {
            return TrackingSource.SKILLCORNER;
        }
        if (lower.contains("metrica")) {
            return TrackingSource.METRICA_CSV;
        }
        if (lower.contains("idsse") || lower.contains("tracab") || lower.contains("dfl")) {
            return TrackingSource.IDSSE;
        }
        return TrackingSource.PITCH_REPLAY;
    }

    private static TrackedMatch buildMatch(TrackingSource source, String sourceText, Team home,
                                           Team away, double fps, Map<String, TeamSide> sides,
                                           String homeAttacks, String fetchedDateIso) {
        List<TrackedPlayer> players = new ArrayList<>();
        for (Map.Entry<String, TeamSide> entry : sides.entrySet()) {
            players.add(new TrackedPlayer(entry.getKey(), entry.getValue(), null, null,
                    null, null, false));
        }
        TrackingLicences.LicenceInfo licence = TrackingLicences.forSource(source);
        // A copied file with no known copy date must say so rather than "null".
        String copied = fetchedDateIso == null ? "date unknown" : fetchedDateIso;
        SnapshotInfo snapshot = new SnapshotInfo(source, sourceText, null, copied,
                licence.licenceShort, licence.attribution, TrackingSources.repoUrl(source));
        return new TrackedMatch(source, null, home.name, away.name, null, null, null, null, null,
                new Pitch(PITCH_LENGTH_M, PITCH_WIDTH_M), players, fps,
                attackDirection(homeAttacks), snapshot);
    }

    /**
     * The producer's "left"/"right" is which side home attacks in period 1, and
     * the app's enum is which end of the x-axis that is: left of the canonical
     * frame is -x. A clip that does not state it is read as PLUS_X while
     * {@code homeAttacksStated} stays false, so no screen may assert a direction
     * for that clip.
     */
    private static AttackDirection attackDirection(String homeAttacks) {
        return "left".equals(homeAttacks) ? AttackDirection.MINUS_X : AttackDirection.PLUS_X;
    }

    /**
     * Optional pipeline provenance/quality blocks (Lane D). The
     * tracking pipeline emits, beside the clip contract:
     * <pre>
     * "provenance": {"kind": "detected_from_video",
     *                "producer": "trequo-tracking", "model": "yolo+bytetrack",
     *                "rightsAttested": true},
     * "quality": {"coverage": 0.93, "ballCoverage": 0.88,
     *             "idFragmentation": 1.4, "idSwitches": 12,
     *             "calibrationErrorM": 0.35, "meanConfidence": 0.81}
     * </pre>
     * Aliases accepted: trackFragmentsPerPlayer / fragmentsPerPlayer
     * for idFragmentation; calibrationErrorMeters / homographyErrorM
     * for calibrationErrorM. Absent blocks stay absent (quality
     * unknown), and a declared "measured_feed" is cross-checked in
     * {@link TrackingProvenance#classify} — it is never taken on trust
     * from an unnamed producer. Out-of-range values are refused.
     */
    private static final class DeclaredProvenance {
        final String kind;
        final TrackingProvenance.Quality quality;
        final boolean rightsAttested;

        DeclaredProvenance(String kind, TrackingProvenance.Quality quality,
                           boolean rightsAttested) {
            this.kind = kind;
            this.quality = quality;
            this.rightsAttested = rightsAttested;
        }
    }

    private static DeclaredProvenance readProvenance(JSONObject root) {
        String kind = null;
        String producer = null;
        String model = null;
        boolean rightsAttested = false;
        if (root.has("provenance") && !root.isNull("provenance")) {
            JSONObject prov = requireObject(root, "provenance");
            if (prov.has("kind") && !prov.isNull("kind")) {
                kind = optionalString(prov, "kind");
            }
            if (prov.has("producer") && !prov.isNull("producer")) {
                producer = optionalString(prov, "producer");
            }
            if (prov.has("model") && !prov.isNull("model")) {
                model = optionalString(prov, "model");
            }
            if (prov.has("rightsAttested") && !prov.isNull("rightsAttested")) {
                rightsAttested = requireBoolean(prov, "rightsAttested");
            }
        }
        Double coverage = null;
        Double ballCoverage = null;
        Double idFragmentation = null;
        Integer idSwitches = null;
        Double calibrationErrorM = null;
        Double meanConfidence = null;
        if (root.has("quality") && !root.isNull("quality")) {
            JSONObject q = requireObject(root, "quality");
            coverage = optionalShare(q, "coverage");
            ballCoverage = optionalShare(q, "ballCoverage");
            meanConfidence = optionalShare(q, "meanConfidence");
            idFragmentation = optionalFinite(q, "idFragmentation",
                    "trackFragmentsPerPlayer", "fragmentsPerPlayer");
            if (idFragmentation != null && idFragmentation < 1.0) {
                throw new ClipFormatException(
                        "quality.idFragmentation must be at least 1 fragment/player");
            }
            calibrationErrorM = optionalFinite(q, "calibrationErrorM",
                    "calibrationErrorMeters", "homographyErrorM");
            if (calibrationErrorM != null && calibrationErrorM < 0.0) {
                throw new ClipFormatException(
                        "quality.calibrationErrorM must be at least 0");
            }
            if (q.has("idSwitches") && !q.isNull("idSwitches")) {
                idSwitches = requireInt(q, "idSwitches");
                if (idSwitches < 0) {
                    throw new ClipFormatException("quality.idSwitches must be at least 0");
                }
            }
            if (producer == null && q.has("producer") && !q.isNull("producer")) {
                producer = optionalString(q, "producer");
            }
            if (model == null && q.has("model") && !q.isNull("model")) {
                model = optionalString(q, "model");
            }
        }
        return new DeclaredProvenance(kind, new TrackingProvenance.Quality(
                coverage, ballCoverage, idFragmentation, idSwitches,
                calibrationErrorM, meanConfidence, producer, model), rightsAttested);
    }

    /** Optional 0..1 share; refused outside that range, never clamped. */
    private static Double optionalShare(JSONObject object, String key) {
        Double value = optionalFinite(object, key);
        if (value != null && (value < 0.0 || value > 1.0)) {
            throw new ClipFormatException("quality." + key + " must be between 0 and 1");
        }
        return value;
    }

    private static Double optionalFinite(JSONObject object, String... keys) {
        for (String key : keys) {
            if (object.has(key) && !object.isNull(key)) {
                return requireFinite(object, key);
            }
        }
        return null;
    }

    private static Team readTeam(JSONObject root, String key) {
        JSONObject team = requireObject(root, key);
        String name = team.has("name") && !team.isNull("name")
                ? optionalString(team, "name") : "";
        String colour = requireString(team, "colour");
        if (!COLOUR.matcher(colour).matches()) {
            throw new ClipFormatException(key + ".colour must be #RRGGBB");
        }
        return new Team(name, colour);
    }

    private static List<Segment> readSegments(JSONObject root, int nFrames) {
        JSONArray array = requireArray(root, "segments");
        if (array.length() == 0) {
            throw new ClipFormatException("segments must not be empty");
        }
        List<Segment> segments = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject raw = array.optJSONObject(i);
            if (raw == null) {
                throw new ClipFormatException("segments[" + i + "] must be an object");
            }
            int start = requireInt(raw, "startFrame");
            int end = requireInt(raw, "endFrame");
            boolean usable = requireBoolean(raw, "usable");
            String reason = raw.has("reason") && !raw.isNull("reason")
                    ? optionalString(raw, "reason") : null;
            if (reason != null && !SEGMENT_REASONS.contains(reason)) {
                throw new ClipFormatException("segments[" + i
                        + "].reason must be shot, mapping or null");
            }
            if (start < 0 || end < start || end >= nFrames) {
                throw new ClipFormatException("segments[" + i
                        + "] bounds must satisfy 0 <= start <= end < nFrames");
            }
            segments.add(new Segment(start, end, usable, reason));
        }
        int contradictions = 0;
        for (int i = 0; i < segments.size(); i++) {
            for (int j = i + 1; j < segments.size(); j++) {
                Segment a = segments.get(i);
                Segment b = segments.get(j);
                if (a.usable != b.usable && a.startFrame <= b.endFrame
                        && b.startFrame <= a.endFrame) {
                    contradictions++;
                }
            }
        }
        if (contradictions > 0) {
            throw new ClipFormatException(contradictions
                    + " segment pair(s) contradict each other (usable and "
                    + "unusable over the same frames); refusing to guess");
        }
        return segments;
    }

    /**
     * Frames with full validation and counted refusals: coordinates must be
     * pitch metres (run-off margin only — a 0..105 or pixel frame is refused,
     * not silently drawn wrong), confidence 0..1, track ids non-negative and
     * role-stable across the clip, at most 11 per team per frame, one ball,
     * period 1..5 non-decreasing (optional, default 1), timestamps finite,
     * non-negative and strictly increasing inside a period, and sampling
     * consistent with the declared fps (generous factor, catches unit
     * errors). Violations are counted across the whole file and refused
     * together, so the producer sees every class of problem at once.
     */
    private static List<TrackingFrame> readFrames(JSONObject root, int nFrames,
                                                  double fps,
                                                  Map<String, TeamSide> sides) {
        JSONArray array = requireArray(root, "frames");
        if (array.length() == 0) {
            throw new ClipFormatException("the clip has no frames");
        }
        if (array.length() > MAX_WRITTEN_FRAMES) {
            throw new ClipFormatException("the clip writes " + array.length()
                    + " frames (cap " + MAX_WRITTEN_FRAMES
                    + "); shorten the window");
        }
        List<TrackingFrame> frames = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Map<Integer, String> roleById = new LinkedHashMap<>();
        long lastFrame = -1;
        int lastPeriod = 1;
        double lastTime = -1;
        int badCoords = 0;
        int badConfidence = 0;
        int badIds = 0;
        int roleFlips = 0;
        int teamOverflowFrames = 0;
        int badTimes = 0;
        int badSampling = 0;
        for (int i = 0; i < array.length(); i++) {
            JSONObject raw = array.optJSONObject(i);
            if (raw == null) {
                throw new ClipFormatException("frames[" + i + "] must be an object");
            }
            int frameIndex = requireInt(raw, "frame");
            if (frameIndex < 0 || frameIndex >= nFrames) {
                throw new ClipFormatException("frames[" + i + "].frame " + frameIndex
                        + " outside clip bounds 0.." + (nFrames - 1));
            }
            if (frameIndex <= lastFrame) {
                throw new ClipFormatException("frames must be ordered by frame ("
                        + frameIndex + " after " + lastFrame + ")");
            }
            int period = raw.has("period") && !raw.isNull("period")
                    ? requireInt(raw, "period") : 1;
            if (period < ReplaySync.MIN_PERIOD || period > ReplaySync.MAX_PERIOD) {
                throw new ClipFormatException("frames[" + i + "].period " + period
                        + " is outside " + ReplaySync.MIN_PERIOD + ".."
                        + ReplaySync.MAX_PERIOD);
            }
            if (period < lastPeriod) {
                throw new ClipFormatException("frames[" + i + "].period goes "
                        + "backwards (" + period + " after " + lastPeriod + ")");
            }
            double time = requireFinite(raw, "t");
            if (time < 0) {
                badTimes++;
            } else if (lastFrame >= 0 && period == lastPeriod) {
                double dt = time - lastTime;
                double expected = (frameIndex - lastFrame) / fps;
                if (dt <= 0) {
                    badTimes++;
                } else if (dt < expected * 0.25 - TIME_TOLERANCE_S
                        || dt > expected * 4.0 + 1.0) {
                    // Timestamp step and frame step disagree by far more
                    // than stoppage/sparsity explains: wrong fps or units.
                    badSampling++;
                }
            }
            lastFrame = frameIndex;
            lastPeriod = period;
            lastTime = time;
            JSONArray tracks = requireArray(raw, "tracks");
            if (tracks.length() == 0) {
                throw new ClipFormatException("frames[" + i + "] has no tracks");
            }
            Map<String, TrackedObject> players = new LinkedHashMap<>();
            TrackedObject ball = null;
            int homeCount = 0;
            int awayCount = 0;
            for (int j = 0; j < tracks.length(); j++) {
                JSONObject track = tracks.optJSONObject(j);
                if (track == null) {
                    throw new ClipFormatException("frames[" + i + "].tracks[" + j
                            + "] must be an object");
                }
                int id = requireInt(track, "id");
                if (id < 0) badIds++;
                String role = requireString(track, "role");
                if (!ROLES.contains(role)) {
                    throw new ClipFormatException("role " + role + " must be one of "
                            + String.join(", ", ROLES));
                }
                String previousRole = roleById.putIfAbsent(id, role);
                if (previousRole != null && !previousRole.equals(role)) {
                    roleFlips++;
                }
                String key = frameIndex + ":" + id;
                if (!seen.add(key)) {
                    throw new ClipFormatException("duplicate (frame, track_id) = ("
                            + frameIndex + ", " + id + ")");
                }
                double x = requireFinite(track, "x");
                double y = requireFinite(track, "y");
                if (Math.abs(x) > PITCH_LENGTH_M / 2.0 + POSITION_MARGIN_M
                        || Math.abs(y) > PITCH_WIDTH_M / 2.0 + POSITION_MARGIN_M) {
                    badCoords++;
                }
                boolean observed = requireBoolean(track, "observed");
                Double confidence = track.has("confidence") && !track.isNull("confidence")
                        ? requireFinite(track, "confidence") : null;
                if (confidence != null && (confidence < 0.0 || confidence > 1.0)) {
                    badConfidence++;
                }
                TrackedObject object = new TrackedObject(new PitchPoint(x, y), observed,
                        null, confidence);
                if ("ball".equals(role)) {
                    if (ball != null) {
                        throw new ClipFormatException("frames[" + i + "] has more than one ball");
                    }
                    ball = object;
                } else if ("home".equals(role) || "away".equals(role)) {
                    if ("home".equals(role)) homeCount++; else awayCount++;
                    players.put(String.valueOf(id), object);
                    sides.putIfAbsent(String.valueOf(id),
                            "home".equals(role) ? TeamSide.HOME : TeamSide.AWAY);
                }
                // referee and unknown tracks are validated but not placed on a
                // team: the clip does not say which side they belong to.
            }
            if (homeCount > MAX_PER_TEAM_PER_FRAME
                    || awayCount > MAX_PER_TEAM_PER_FRAME) {
                teamOverflowFrames++;
            }
            frames.add(new TrackingFrame(frameIndex, time, period, players, ball,
                    null, null));
        }
        int violations = badCoords + badConfidence + badIds + roleFlips
                + teamOverflowFrames + badTimes + badSampling;
        if (violations > 0) {
            throw new ClipFormatException("clip validation refused " + violations
                    + " violation(s): " + badCoords + " position(s) outside pitch "
                    + "metres (±" + (PITCH_LENGTH_M / 2.0 + POSITION_MARGIN_M)
                    + " x, ±" + (PITCH_WIDTH_M / 2.0 + POSITION_MARGIN_M)
                    + " y — wrong coordinate frame?), " + badConfidence
                    + " confidence value(s) outside 0..1, " + badIds
                    + " negative track id(s), " + roleFlips
                    + " track role flip(s) (same id, different role), "
                    + teamOverflowFrames + " frame(s) with more than "
                    + MAX_PER_TEAM_PER_FRAME + " players on a team, " + badTimes
                    + " bad timestamp(s) (negative or not increasing), "
                    + badSampling + " sampling step(s) inconsistent with fps "
                    + fps + ". Fix the producer file; nothing was imported.");
        }
        return frames;
    }

    private static List<double[]> readView(JSONObject root, int nFrames) {
        if (!root.has("view") || root.isNull("view")) {
            return new ArrayList<>();
        }
        JSONArray array = requireArray(root, "view");
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONArray entry = array.optJSONArray(i);
            if (entry == null || entry.length() != 2 || entry.optJSONArray(1) == null) {
                throw new ClipFormatException("view[" + i + "] must be [frame, [x,y,...]]");
            }
            JSONArray polygon = entry.optJSONArray(1);
            if (polygon.length() % 2 != 0 || polygon.length() < 6 || polygon.length() > 16) {
                throw new ClipFormatException("view[" + i
                        + "] polygon needs 3 to 8 x,y pairs");
            }
            double[] row = new double[polygon.length() + 1];
            double frame = entry.optDouble(0, Double.NaN);
            if (!Double.isFinite(frame) || frame != Math.rint(frame) || frame < 0
                    || frame >= nFrames) {
                throw new ClipFormatException("view[" + i + "] frame " + frame
                        + " is outside the clip bounds 0.." + (nFrames - 1));
            }
            row[0] = frame;
            for (int v = 0; v < polygon.length(); v++) {
                double value = polygon.optDouble(v, Double.NaN);
                double limit = (v % 2 == 0 ? PITCH_LENGTH_M / 2.0 : PITCH_WIDTH_M / 2.0)
                        + POSITION_MARGIN_M;
                if (!Double.isFinite(value) || Math.abs(value) > limit) {
                    throw new ClipFormatException("view[" + i + "] polygon point "
                            + value + " is not a finite pitch coordinate");
                }
                row[v + 1] = value;
            }
            out.add(row);
        }
        return out;
    }

    private static String requireString(JSONObject object, String key) {
        if (!object.has(key) || object.isNull(key)) {
            throw new ClipFormatException("missing " + key);
        }
        try {
            return object.getString(key);
        } catch (JSONException error) {
            throw new ClipFormatException(key + " must be a string");
        }
    }

    private static String optionalString(JSONObject object, String key) {
        if (!object.has(key) || object.isNull(key)) {
            return null;
        }
        try {
            return object.getString(key);
        } catch (JSONException error) {
            throw new ClipFormatException(key + " must be a string");
        }
    }

    private static int requireInt(JSONObject object, String key) {
        if (!object.has(key) || object.isNull(key)) {
            throw new ClipFormatException("missing " + key);
        }
        double value;
        try {
            value = object.getDouble(key);
        } catch (JSONException error) {
            throw new ClipFormatException(key + " must be an integer");
        }
        if (!Double.isFinite(value) || value != Math.rint(value)) {
            throw new ClipFormatException(key + " must be an integer");
        }
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new ClipFormatException(key + " is outside int range");
        }
        return (int) value;
    }

    private static double requireFinite(JSONObject object, String key) {
        if (!object.has(key) || object.isNull(key)) {
            throw new ClipFormatException("missing " + key);
        }
        double value;
        try {
            value = object.getDouble(key);
        } catch (JSONException error) {
            throw new ClipFormatException(key + " must be a number");
        }
        if (!Double.isFinite(value)) {
            throw new ClipFormatException(key + " must be finite");
        }
        return value;
    }

    private static boolean requireBoolean(JSONObject object, String key) {
        if (!object.has(key) || object.isNull(key)) {
            throw new ClipFormatException("missing " + key);
        }
        try {
            return object.getBoolean(key);
        } catch (JSONException error) {
            throw new ClipFormatException(key + " must be a boolean");
        }
    }

    private static JSONObject requireObject(JSONObject object, String key) {
        JSONObject nested = object.optJSONObject(key);
        if (nested == null) {
            throw new ClipFormatException("missing " + key + " object");
        }
        return nested;
    }

    private static JSONArray requireArray(JSONObject object, String key) {
        JSONArray nested = object.optJSONArray(key);
        if (nested == null) {
            throw new ClipFormatException("missing " + key + " array");
        }
        return nested;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        long total = 0;
        while ((read = in.read(chunk)) != -1) {
            total += read;
            if (total > MAX_CLIP_BYTES) {
                throw new ClipFormatException("clip file exceeds "
                        + (MAX_CLIP_BYTES / (1024 * 1024))
                        + " MB; shorten the window");
            }
            buffer.write(chunk, 0, read);
        }
        return buffer.toByteArray();
    }
}
