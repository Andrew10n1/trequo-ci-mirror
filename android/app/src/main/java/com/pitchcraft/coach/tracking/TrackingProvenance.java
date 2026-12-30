package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Provenance truth for tracking data (Lane D, data-10, 22 Dec 2026).
 *
 * <p>One classification, used end to end — import, viewer, analytics,
 * export and TalkBack all read the same {@link Info} instead of each
 * surface inventing its own label. The defect this fixes: the tracking
 * clip screen labelled <em>every</em> clip {@code MEASURED_TRACKING},
 * including the bundled synthetic demo and on-device detections.
 *
 * <p>Four kinds, never upgraded:
 * <ul>
 *   <li>{@link Kind#MEASURED_FEED} — a named measured feed (IDSSE/DFL
 *       TRACAB, Metrica sample). Only a file that names such a feed, or
 *       arrives through that feed's own import path, may carry it. A
 *       free-text claim of "measured" from an unnamed producer is
 *       downgraded to {@link Kind#IMPORTED_UNKNOWN} and the downgrade is
 *       stated, never silent.</li>
 *   <li>{@link Kind#DETECTED_FROM_VIDEO} — positions estimated from
 *       video by a detector/tracker (the owner's YOLO+ByteTrack
 *       pipeline, the on-device RF-DETR clip, SkillCorner broadcast
 *       tracking, which its own licence note describes as estimated by
 *       computer vision from broadcast video). Detected is never
 *       labelled measured.</li>
 *   <li>{@link Kind#DEMO_SYNTHETIC} — generated demo data. Numbers
 *       describe the demo, not a match.</li>
 *   <li>{@link Kind#IMPORTED_UNKNOWN} — a user file whose producer the
 *       app cannot name (e.g. a long-format CSV). Shown as unknown,
 *       not credited to a feed.</li>
 * </ul>
 *
 * <p>Quality metadata from the pipeline JSON (coverage, ID
 * fragmentation, calibration error) is carried in {@link Quality},
 * shown wherever the data is shown, and gates analytics: speed and
 * distance claims are refused below the coverage floor, with the
 * counts behind the refusal. Thresholds are named constants and
 * labelled ASSUMED coaching defaults, not physics.
 *
 * <p>English and German carry the same claims; neither adds one.
 * German is CHECKED_PERSONAL_USE (checked in-app, native review 0).
 */
public final class TrackingProvenance {

    /**
     * Coverage floor for per-player speed/distance claims (ASSUMED
     * coaching default): below 80% of expected player-frames detected,
     * a distance total mostly measures who stayed in shot.
     */
    public static final double MIN_PHYSICAL_COVERAGE = 0.80;
    /**
     * Coverage floor for team-shape / space-control reads (ASSUMED):
     * shape from half a team is a picture of the visible half, and is
     * labelled with its visible-player denominator; below half it is
     * refused.
     */
    public static final double MIN_SHAPE_COVERAGE = 0.50;
    /**
     * Calibration (homography) error ceiling for speed/distance, in
     * metres (ASSUMED): a 1 m mapping error swamps sprint distances
     * over short windows.
     */
    public static final double MAX_PHYSICAL_CALIBRATION_ERROR_M = 1.0;
    /** Calibration ceiling for shape/space reads, metres (ASSUMED). */
    public static final double MAX_SHAPE_CALIBRATION_ERROR_M = 2.5;
    /**
     * ID-fragmentation ceiling for per-player claims (ASSUMED): above
     * a mean of 2 track fragments per player, "player 7's distance" is
     * not one player's distance.
     */
    public static final double MAX_ID_FRAGMENTS_PER_PLAYER = 2.0;
    /**
     * Sampling floor for speed claims (ASSUMED): below 5 fps a
     * segment-mean speed cannot see a sprint effort.
     */
    public static final double MIN_PHYSICAL_FPS = 5.0;

    private TrackingProvenance() {
    }

    /** What kind of tracking data this is. Stated, never upgraded. */
    public enum Kind {
        MEASURED_FEED("Measured feed", "Gemessener Feed",
                "positions from a named measured tracking feed",
                "Positionen aus einem benannten gemessenen Tracking-Feed"),
        DETECTED_FROM_VIDEO("Detected from video (not measured)",
                "Aus Video erkannt (nicht gemessen)",
                "positions estimated from video by a detector/tracker; "
                        + "occlusion, ID switches and calibration error are inside every number",
                "Positionen, die ein Detektor/Tracker aus Video geschätzt hat; "
                        + "Verdeckung, ID-Wechsel und Kalibrierfehler stecken in jeder Zahl"),
        DEMO_SYNTHETIC("Demo data (synthetic, not a real match)",
                "Demodaten (synthetisch, kein echtes Spiel)",
                "generated demo positions; numbers describe the demo, not a match",
                "generierte Demopositionen; Zahlen beschreiben die Demo, kein Spiel"),
        IMPORTED_UNKNOWN("Imported file (producer unknown)",
                "Importierte Datei (Erzeuger unbekannt)",
                "a user file whose producer the app cannot name; not credited to any feed",
                "eine Nutzerdatei, deren Erzeuger die App nicht benennen kann; "
                        + "keinem Feed gutgeschrieben");

        public final String labelEn;
        public final String labelDe;
        public final String caveatEn;
        public final String caveatDe;

        Kind(String labelEn, String labelDe, String caveatEn, String caveatDe) {
            this.labelEn = labelEn;
            this.labelDe = labelDe;
            this.caveatEn = caveatEn;
            this.caveatDe = caveatDe;
        }
    }

    /**
     * Producer-stated quality metadata from the pipeline JSON. Every
     * field is nullable: absent means "the producer did not state it",
     * never zero. {@code coverage} is the share (0..1) of expected
     * player-frames the producer detected; {@code idFragmentation} is
     * the mean number of track fragments per player (&gt;= 1);
     * {@code calibrationErrorM} is the mean homography reprojection
     * error in pitch metres.
     */
    public static final class Quality {
        public final Double coverage;
        public final Double ballCoverage;
        public final Double idFragmentation;
        public final Integer idSwitches;
        public final Double calibrationErrorM;
        public final Double meanConfidence;
        public final String producer;
        public final String model;

        public Quality(Double coverage, Double ballCoverage, Double idFragmentation,
                       Integer idSwitches, Double calibrationErrorM,
                       Double meanConfidence, String producer, String model) {
            this.coverage = coverage;
            this.ballCoverage = ballCoverage;
            this.idFragmentation = idFragmentation;
            this.idSwitches = idSwitches;
            this.calibrationErrorM = calibrationErrorM;
            this.meanConfidence = meanConfidence;
            this.producer = producer;
            this.model = model;
        }

        public static Quality unknown() {
            return new Quality(null, null, null, null, null, null, null, null);
        }

        /** True when the producer stated at least one quality number. */
        public boolean stated() {
            return coverage != null || ballCoverage != null || idFragmentation != null
                    || idSwitches != null || calibrationErrorM != null
                    || meanConfidence != null;
        }

        public String lineEn() {
            if (!stated()) {
                return "Quality: producer stated no coverage, ID-fragmentation "
                        + "or calibration numbers.";
            }
            StringBuilder sb = new StringBuilder("Quality (producer-stated):");
            if (coverage != null) sb.append(" coverage ").append(pct(coverage));
            if (ballCoverage != null) sb.append(", ball coverage ").append(pct(ballCoverage));
            if (idFragmentation != null) {
                sb.append(", ID fragmentation ").append(num(idFragmentation, 2))
                        .append(" fragments/player");
            }
            if (idSwitches != null) sb.append(", ID switches ").append(idSwitches);
            if (calibrationErrorM != null) {
                sb.append(", calibration error ").append(num(calibrationErrorM, 2)).append(" m");
            }
            if (meanConfidence != null) {
                sb.append(", mean detection confidence ").append(pct(meanConfidence));
            }
            sb.append('.');
            return sb.toString();
        }

        public String lineDe() {
            if (!stated()) {
                return "Qualität: Der Erzeuger hat keine Abdeckungs-, "
                        + "ID-Fragmentierungs- oder Kalibrierzahlen angegeben.";
            }
            StringBuilder sb = new StringBuilder("Qualität (vom Erzeuger angegeben):");
            if (coverage != null) sb.append(" Abdeckung ").append(pct(coverage));
            if (ballCoverage != null) sb.append(", Ballabdeckung ").append(pct(ballCoverage));
            if (idFragmentation != null) {
                sb.append(", ID-Fragmentierung ").append(num(idFragmentation, 2))
                        .append(" Fragmente/Spieler");
            }
            if (idSwitches != null) sb.append(", ID-Wechsel ").append(idSwitches);
            if (calibrationErrorM != null) {
                sb.append(", Kalibrierfehler ").append(num(calibrationErrorM, 2)).append(" m");
            }
            if (meanConfidence != null) {
                sb.append(", mittlere Erkennungs-Konfidenz ").append(pct(meanConfidence));
            }
            sb.append('.');
            return sb.toString();
        }
    }

    /** The one provenance record every surface reads. */
    public static final class Info {
        public final Kind kind;
        /** The file's own source line, verbatim (may be empty). */
        public final String sourceText;
        /** Producer/model as stated in the file, or null. */
        public final String producer;
        /** True when the file itself declared a provenance kind. */
        public final boolean declaredInFile;
        /**
         * True when the file claimed measured-feed status the app
         * could not verify, so the claim was downgraded. Stated on
         * screen, never silent.
         */
        public final boolean measuredClaimDowngraded;
        /** Owner attested rights to analyse the footage, per the file. */
        public final boolean rightsAttested;
        public final Quality quality;

        Info(Kind kind, String sourceText, String producer, boolean declaredInFile,
             boolean measuredClaimDowngraded, boolean rightsAttested, Quality quality) {
            this.kind = kind;
            this.sourceText = sourceText == null ? "" : sourceText.trim();
            this.producer = producer;
            this.declaredInFile = declaredInFile;
            this.measuredClaimDowngraded = measuredClaimDowngraded;
            this.rightsAttested = rightsAttested;
            this.quality = quality == null ? Quality.unknown() : quality;
        }

        /** Short label, e.g. for headers and TalkBack. */
        public String shortLabelEn() {
            return kind.labelEn;
        }

        public String shortLabelDe() {
            return kind.labelDe;
        }

        /** Full label: kind + the file's own source line + caveat. */
        public String labelEn() {
            StringBuilder sb = new StringBuilder(kind.labelEn);
            if (!sourceText.isEmpty()) sb.append(" · ").append(sourceText);
            if (producer != null && !producer.trim().isEmpty()
                    && !sourceText.contains(producer.trim())) {
                sb.append(" · ").append(producer.trim());
            }
            sb.append(" — ").append(kind.caveatEn).append('.');
            if (measuredClaimDowngraded) {
                sb.append(" The file claimed measured-feed status; the app could not "
                        + "verify a named measured feed, so that claim is not shown.");
            }
            if (kind == Kind.DETECTED_FROM_VIDEO && !rightsAttested) {
                sb.append(" Footage rights are not attested in the file: personal "
                        + "use only, do not share.");
            }
            return sb.toString();
        }

        public String labelDe() {
            StringBuilder sb = new StringBuilder(kind.labelDe);
            if (!sourceText.isEmpty()) sb.append(" · ").append(sourceText);
            if (producer != null && !producer.trim().isEmpty()
                    && !sourceText.contains(producer.trim())) {
                sb.append(" · ").append(producer.trim());
            }
            sb.append(" — ").append(kind.caveatDe).append('.');
            if (measuredClaimDowngraded) {
                sb.append(" Die Datei behauptete einen gemessenen Feed; die App konnte "
                        + "keinen benannten gemessenen Feed verifizieren, also wird diese "
                        + "Behauptung nicht gezeigt.");
            }
            if (kind == Kind.DETECTED_FROM_VIDEO && !rightsAttested) {
                sb.append(" Die Rechte am Videomaterial sind in der Datei nicht "
                        + "bestätigt: nur persönlicher Gebrauch, nicht teilen.");
            }
            return sb.toString();
        }

        /** Spoken label for screen readers; same claims as the text. */
        public String talkBackEn() {
            return "Tracking data. " + labelEn() + " " + quality.lineEn();
        }

        public String talkBackDe() {
            return "Trackingdaten. " + labelDe() + " " + quality.lineDe();
        }

        /** Header lines for any exported/shared summary. */
        public List<String> exportLinesEn() {
            List<String> lines = new ArrayList<>();
            lines.add("Provenance: " + labelEn());
            lines.add(quality.lineEn());
            lines.add("Personal use only; not for distribution.");
            return lines;
        }

        public List<String> exportLinesDe() {
            List<String> lines = new ArrayList<>();
            lines.add("Herkunft: " + labelDe());
            lines.add(quality.lineDe());
            lines.add("Nur persönlicher Gebrauch; keine Weitergabe.");
            return lines;
        }
    }

    /**
     * Classify one clip. {@code declaredKind} is the file's own
     * provenance declaration (pipeline JSON), or null for older files;
     * the source text and import path are cross-checked against it so
     * a detected or synthetic clip can never be relabelled measured.
     */
    public static Info classify(TrackingSource source, String sourceText,
                                String declaredKind, Quality quality,
                                boolean rightsAttested) {
        String text = sourceText == null ? "" : sourceText;
        String lower = text.toLowerCase(Locale.ROOT);
        Kind declared = parseDeclared(declaredKind);
        String producer = quality != null && quality.producer != null
                ? quality.producer
                : (quality != null ? quality.model : null);
        boolean downgraded = false;
        Kind kind;
        if (looksSynthetic(lower)) {
            kind = Kind.DEMO_SYNTHETIC;
            downgraded = declared == Kind.MEASURED_FEED;
        } else if (looksDetected(lower)) {
            kind = Kind.DETECTED_FROM_VIDEO;
            downgraded = declared == Kind.MEASURED_FEED;
        } else if (declared == Kind.DETECTED_FROM_VIDEO
                || declared == Kind.DEMO_SYNTHETIC
                || declared == Kind.IMPORTED_UNKNOWN) {
            kind = declared;
        } else if (declared == Kind.MEASURED_FEED) {
            if (namesMeasuredFeed(lower) || source == TrackingSource.IDSSE
                    || source == TrackingSource.METRICA_CSV
                    || source == TrackingSource.METRICA_EPTS) {
                kind = Kind.MEASURED_FEED;
            } else if (source == TrackingSource.SKILLCORNER
                    || lower.contains("skillcorner") || lower.contains("skill corner")) {
                // Broadcast CV estimate per its own licence note.
                kind = Kind.DETECTED_FROM_VIDEO;
                downgraded = true;
            } else {
                kind = Kind.IMPORTED_UNKNOWN;
                downgraded = true;
            }
        } else if (source == TrackingSource.IDSSE
                || source == TrackingSource.METRICA_CSV
                || source == TrackingSource.METRICA_EPTS
                || namesMeasuredFeed(lower)) {
            kind = Kind.MEASURED_FEED;
        } else if (source == TrackingSource.SKILLCORNER
                || lower.contains("skillcorner") || lower.contains("skill corner")) {
            kind = Kind.DETECTED_FROM_VIDEO;
        } else {
            kind = Kind.IMPORTED_UNKNOWN;
        }
        return new Info(kind, text, producer, declared != null, downgraded,
                rightsAttested, quality);
    }

    /** Parse a declared kind string; null when absent/unrecognised. */
    static Kind parseDeclared(String declaredKind) {
        if (declaredKind == null) return null;
        String k = declaredKind.trim().toLowerCase(Locale.ROOT)
                .replace('-', '_').replace(' ', '_');
        switch (k) {
            case "measured_feed":
            case "measured":
            case "feed":
                return Kind.MEASURED_FEED;
            case "detected_from_video":
            case "detected":
            case "detection":
            case "cv":
                return Kind.DETECTED_FROM_VIDEO;
            case "demo_synthetic":
            case "demo":
            case "synthetic":
                return Kind.DEMO_SYNTHETIC;
            case "imported_unknown":
            case "unknown":
            case "imported":
                return Kind.IMPORTED_UNKNOWN;
            default:
                return null;
        }
    }

    private static boolean looksSynthetic(String lower) {
        return lower.contains("synthetic") || lower.contains("not a real match")
                || lower.contains("demo clip") || lower.contains("demo data")
                || lower.startsWith("demo ") || lower.contains(" demo ");
    }

    private static boolean looksDetected(String lower) {
        return lower.contains("detected") || lower.contains("detection")
                || lower.contains("yolo") || lower.contains("bytetrack")
                || lower.contains("byte track") || lower.contains("rf-detr")
                || lower.contains("rf detr") || lower.contains("computer vision")
                || lower.contains("from video") || lower.contains("from footage");
    }

    private static boolean namesMeasuredFeed(String lower) {
        return lower.contains("idsse") || lower.contains("tracab")
                || lower.contains("metrica") || lower.contains("dfl");
    }

    // ------------------------------------------------------ frame counts --

    /**
     * Counts computed in-app from the frames themselves, so coverage
     * can be stated (and gated) even when the producer stated none.
     * Only usable frames count; extrapolated positions are counted
     * separately and never enter a denominator as observations.
     */
    public static final class FrameCounts {
        public final int usableFrames;
        public final int observedPositions;
        public final int extrapolatedPositions;
        public final int ballObservedFrames;
        public final int playersSeenHome;
        public final int playersSeenAway;
        /** Mean observed players per usable frame; NaN when no frames. */
        public final double meanVisibleHome;
        public final double meanVisibleAway;

        FrameCounts(int usableFrames, int observedPositions, int extrapolatedPositions,
                    int ballObservedFrames, int playersSeenHome, int playersSeenAway,
                    double meanVisibleHome, double meanVisibleAway) {
            this.usableFrames = usableFrames;
            this.observedPositions = observedPositions;
            this.extrapolatedPositions = extrapolatedPositions;
            this.ballObservedFrames = ballObservedFrames;
            this.playersSeenHome = playersSeenHome;
            this.playersSeenAway = playersSeenAway;
            this.meanVisibleHome = meanVisibleHome;
            this.meanVisibleAway = meanVisibleAway;
        }

        /** Observed share of all written player positions; NaN if none. */
        public double observedShare() {
            int total = observedPositions + extrapolatedPositions;
            return total == 0 ? Double.NaN : (double) observedPositions / total;
        }

        public double ballShare() {
            return usableFrames == 0 ? Double.NaN
                    : (double) ballObservedFrames / usableFrames;
        }

        public String lineEn() {
            return "In-app counts (usable frames only): " + usableFrames + " frames, "
                    + observedPositions + " observed positions, "
                    + extrapolatedPositions + " extrapolated (drawn, never counted), "
                    + "ball observed in " + ballObservedFrames + " of " + usableFrames
                    + " frames; mean visible players per frame home "
                    + num(meanVisibleHome, 1) + ", away " + num(meanVisibleAway, 1)
                    + " (off-camera players are absent, not at zero).";
        }

        public String lineDe() {
            return "In der App gezählt (nur nutzbare Frames): " + usableFrames + " Frames, "
                    + observedPositions + " beobachtete Positionen, "
                    + extrapolatedPositions + " extrapoliert (gezeichnet, nie gezählt), "
                    + "Ball in " + ballObservedFrames + " von " + usableFrames
                    + " Frames beobachtet; sichtbar pro Frame im Mittel Heim "
                    + num(meanVisibleHome, 1) + ", Auswärts " + num(meanVisibleAway, 1)
                    + " (Spieler außerhalb des Bildes fehlen, sie stehen nicht auf null).";
        }
    }

    public static FrameCounts countFrames(List<TrackingFrame> frames, TrackedMatch match,
                                          TrackingAnalytics.FrameUse use) {
        int usable = 0;
        int observed = 0;
        int extrapolated = 0;
        int ballObserved = 0;
        long visibleHome = 0;
        long visibleAway = 0;
        java.util.Set<String> seenHome = new java.util.HashSet<>();
        java.util.Set<String> seenAway = new java.util.HashSet<>();
        if (frames != null) {
            for (TrackingFrame frame : frames) {
                if (use != null && !use.usable(frame.frameIndex)) continue;
                usable++;
                if (frame.ball != null && frame.ball.isDetected) ballObserved++;
                for (java.util.Map.Entry<String, TrackedObject> e
                        : frame.players.entrySet()) {
                    TrackedObject obj = e.getValue();
                    if (obj == null) continue;
                    if (obj.isDetected) {
                        observed++;
                    } else {
                        extrapolated++;
                        continue;
                    }
                    TrackedPlayer meta = match == null ? null : match.playerById(e.getKey());
                    if (meta != null && meta.team == TeamSide.HOME) {
                        visibleHome++;
                        seenHome.add(e.getKey());
                    } else if (meta != null && meta.team == TeamSide.AWAY) {
                        visibleAway++;
                        seenAway.add(e.getKey());
                    }
                }
            }
        }
        double meanHome = usable == 0 ? Double.NaN : (double) visibleHome / usable;
        double meanAway = usable == 0 ? Double.NaN : (double) visibleAway / usable;
        return new FrameCounts(usable, observed, extrapolated, ballObserved,
                seenHome.size(), seenAway.size(), meanHome, meanAway);
    }

    // ------------------------------------------------------------ gates --

    /** Whether an analytics family may be claimed, and why not. */
    public static final class GateVerdict {
        public final boolean allowed;
        /** Coverage the gate used; NaN when neither stated nor countable. */
        public final double effectiveCoverage;
        /** True when coverage came from the producer, false when computed. */
        public final boolean coverageProducerStated;
        public final List<String> reasonsEn;
        public final List<String> reasonsDe;

        GateVerdict(boolean allowed, double effectiveCoverage,
                    boolean coverageProducerStated,
                    List<String> reasonsEn, List<String> reasonsDe) {
            this.allowed = allowed;
            this.effectiveCoverage = effectiveCoverage;
            this.coverageProducerStated = coverageProducerStated;
            this.reasonsEn = reasonsEn;
            this.reasonsDe = reasonsDe;
        }

        public String refusalEn(String what) {
            return what + " refused: " + String.join("; ", reasonsEn) + ".";
        }

        public String refusalDe(String what) {
            return what + " verweigert: " + String.join("; ", reasonsDe) + ".";
        }
    }

    private static double effectiveCoverage(Info info, FrameCounts counts,
                                            boolean[] producerStatedOut) {
        if (info != null && info.quality.coverage != null) {
            producerStatedOut[0] = true;
            return info.quality.coverage;
        }
        producerStatedOut[0] = false;
        return counts == null ? Double.NaN : counts.observedShare();
    }

    /**
     * Gate for per-player speed/distance claims. Refusal reasons carry
     * the counts: coverage value and source, observed/total positions,
     * calibration error, fragmentation, sampling rate.
     */
    public static GateVerdict physicalGate(Info info, FrameCounts counts, double fps) {
        List<String> en = new ArrayList<>();
        List<String> de = new ArrayList<>();
        boolean[] stated = new boolean[1];
        double coverage = effectiveCoverage(info, counts, stated);
        if (!Double.isFinite(coverage) || coverage < 0 || coverage > 1) {
            en.add("coverage is neither producer-stated nor countable "
                    + "(no observed positions in usable frames)");
            de.add("Abdeckung ist weder vom Erzeuger angegeben noch zählbar "
                    + "(keine beobachteten Positionen in nutzbaren Frames)");
        } else if (coverage < MIN_PHYSICAL_COVERAGE) {
            String countsText = counts == null ? ""
                    : " (" + counts.observedPositions + " observed of "
                    + (counts.observedPositions + counts.extrapolatedPositions)
                    + " written positions in " + counts.usableFrames + " usable frames)";
            en.add("coverage " + pct(coverage)
                    + (stated[0] ? " (producer-stated)" : " (computed in app)")
                    + " is below the " + pct(MIN_PHYSICAL_COVERAGE) + " floor"
                    + countsText);
            de.add("Abdeckung " + pct(coverage)
                    + (stated[0] ? " (vom Erzeuger angegeben)" : " (in der App berechnet)")
                    + " liegt unter der Schwelle von " + pct(MIN_PHYSICAL_COVERAGE)
                    + countsText);
        }
        Quality q = info == null ? Quality.unknown() : info.quality;
        if (q.calibrationErrorM != null
                && (!Double.isFinite(q.calibrationErrorM)
                        || q.calibrationErrorM < 0
                        || q.calibrationErrorM > MAX_PHYSICAL_CALIBRATION_ERROR_M)) {
            en.add("calibration error " + num(q.calibrationErrorM, 2) + " m exceeds the "
                    + num(MAX_PHYSICAL_CALIBRATION_ERROR_M, 1) + " m ceiling");
            de.add("Kalibrierfehler " + num(q.calibrationErrorM, 2) + " m überschreitet die "
                    + "Obergrenze von " + num(MAX_PHYSICAL_CALIBRATION_ERROR_M, 1) + " m");
        }
        if (q.idFragmentation != null
                && (!Double.isFinite(q.idFragmentation)
                        || q.idFragmentation < 1
                        || q.idFragmentation > MAX_ID_FRAGMENTS_PER_PLAYER)) {
            en.add("ID fragmentation " + num(q.idFragmentation, 2)
                    + " fragments/player exceeds the "
                    + num(MAX_ID_FRAGMENTS_PER_PLAYER, 1)
                    + " ceiling, so a track is not one player");
            de.add("ID-Fragmentierung " + num(q.idFragmentation, 2)
                    + " Fragmente/Spieler überschreitet die Obergrenze von "
                    + num(MAX_ID_FRAGMENTS_PER_PLAYER, 1)
                    + ", ein Track ist also nicht ein Spieler");
        }
        if (!Double.isFinite(fps) || fps < MIN_PHYSICAL_FPS) {
            en.add("sampling rate " + num(fps, 1) + " fps is below the "
                    + num(MIN_PHYSICAL_FPS, 0) + " fps floor for speed claims");
            de.add("Abtastrate " + num(fps, 1) + " fps liegt unter der Schwelle von "
                    + num(MIN_PHYSICAL_FPS, 0) + " fps für Tempoangaben");
        }
        return new GateVerdict(en.isEmpty(), coverage, stated[0], en, de);
    }

    /** Gate for team-shape / space-control reads. */
    public static GateVerdict shapeGate(Info info, FrameCounts counts) {
        List<String> en = new ArrayList<>();
        List<String> de = new ArrayList<>();
        boolean[] stated = new boolean[1];
        double coverage = effectiveCoverage(info, counts, stated);
        if (!Double.isFinite(coverage) || coverage < 0 || coverage > 1) {
            en.add("coverage is neither producer-stated nor countable "
                    + "(no observed positions in usable frames)");
            de.add("Abdeckung ist weder vom Erzeuger angegeben noch zählbar "
                    + "(keine beobachteten Positionen in nutzbaren Frames)");
        } else if (coverage < MIN_SHAPE_COVERAGE) {
            en.add("coverage " + pct(coverage)
                    + (stated[0] ? " (producer-stated)" : " (computed in app)")
                    + " is below the " + pct(MIN_SHAPE_COVERAGE) + " floor for shape reads");
            de.add("Abdeckung " + pct(coverage)
                    + (stated[0] ? " (vom Erzeuger angegeben)" : " (in der App berechnet)")
                    + " liegt unter der Schwelle von " + pct(MIN_SHAPE_COVERAGE)
                    + " für Form-Lesarten");
        }
        Quality q = info == null ? Quality.unknown() : info.quality;
        if (q.calibrationErrorM != null
                && (!Double.isFinite(q.calibrationErrorM)
                        || q.calibrationErrorM < 0
                        || q.calibrationErrorM > MAX_SHAPE_CALIBRATION_ERROR_M)) {
            en.add("calibration error " + num(q.calibrationErrorM, 2) + " m exceeds the "
                    + num(MAX_SHAPE_CALIBRATION_ERROR_M, 1) + " m ceiling");
            de.add("Kalibrierfehler " + num(q.calibrationErrorM, 2) + " m überschreitet die "
                    + "Obergrenze von " + num(MAX_SHAPE_CALIBRATION_ERROR_M, 1) + " m");
        }
        if (counts != null && counts.usableFrames == 0) {
            en.add("0 usable frames");
            de.add("0 nutzbare Frames");
        }
        return new GateVerdict(en.isEmpty(), coverage, stated[0], en, de);
    }

    static String pct(double share) {
        if (!Double.isFinite(share)) return "unknown";
        return Math.round(share * 100.0) + "%";
    }

    static String num(double value, int decimals) {
        if (!Double.isFinite(value)) return "unknown";
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }
}
