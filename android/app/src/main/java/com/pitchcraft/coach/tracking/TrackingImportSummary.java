package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Import summary card + human-readable validation errors (Lane D,
 * data-10, 22 Dec 2026).
 *
 * <p>The summary is what the coach sees <em>before</em> any analysis:
 * frames, players, coverage, provenance and the quality gates, so a
 * thin or mislabelled file is visible before a number is read from
 * it. The same lines head every export, so provenance travels with
 * the numbers.
 *
 * <p>Validation failures from {@link PitchReplayClip} and
 * {@link TrackingImport} are translated into plain words with the
 * fix and a retry instruction; the raw detail is kept in brackets so
 * nothing is hidden. A partial import is never stored — that rule
 * lives in the importers; this class only words the refusal.
 */
public final class TrackingImportSummary {

    private TrackingImportSummary() {
    }

    /** Summary-card data for one parsed clip. */
    public static final class Summary {
        public final TrackingProvenance.Info provenance;
        public final TrackingProvenance.FrameCounts counts;
        public final TrackingProvenance.GateVerdict physicalGate;
        public final TrackingProvenance.GateVerdict shapeGate;
        public final int framesWritten;
        public final int framesDeclared;
        public final double fps;
        public final double durationSeconds;
        public final String homeName;
        public final String awayName;
        public final boolean directionStated;

        Summary(PitchReplayClip.Clip clip) {
            this.provenance = clip.provenance;
            this.counts = TrackingProvenance.countFrames(
                    clip.frames, clip.match, clip::usable);
            this.physicalGate = TrackingProvenance.physicalGate(
                    clip.provenance, counts, clip.fps);
            this.shapeGate = TrackingProvenance.shapeGate(clip.provenance, counts);
            this.framesWritten = clip.frames.size();
            this.framesDeclared = clip.nFrames;
            this.fps = clip.fps;
            this.durationSeconds = clip.durationSeconds();
            this.homeName = clip.home.name;
            this.awayName = clip.away.name;
            this.directionStated = clip.homeAttacksStated;
        }

        /** Card lines, short first: provenance, size, coverage, gates. */
        public List<String> linesEn() {
            List<String> lines = new ArrayList<>();
            lines.add("Before analysis — " + homeName + " vs " + awayName);
            lines.add(provenance.labelEn());
            lines.add(provenance.quality.lineEn());
            lines.add(counts.lineEn());
            lines.add("Clip: " + framesWritten + " frames written of "
                    + framesDeclared + " declared, " + num(durationSeconds, 1)
                    + " s at " + num(fps, 1) + " fps; players seen home "
                    + counts.playersSeenHome + ", away " + counts.playersSeenAway
                    + "; attacking direction "
                    + (directionStated ? "stated by the producer"
                            : "not stated — no line-height claim") + ".");
            lines.add(physicalGate.allowed
                    ? "Speed/distance claims allowed (coverage "
                            + pct(physicalGate.effectiveCoverage)
                            + (physicalGate.coverageProducerStated
                                    ? ", producer-stated" : ", computed in app")
                            + ", floor " + pct(TrackingProvenance.MIN_PHYSICAL_COVERAGE)
                            + ")."
                    : physicalGate.refusalEn("Speed/distance claims"));
            lines.add(shapeGate.allowed
                    ? "Team-shape/space claims allowed (coverage "
                            + pct(shapeGate.effectiveCoverage) + ", floor "
                            + pct(TrackingProvenance.MIN_SHAPE_COVERAGE)
                            + "; visible-player denominator stated with each read)."
                    : shapeGate.refusalEn("Team-shape/space claims"));
            return lines;
        }

        public List<String> linesDe() {
            List<String> lines = new ArrayList<>();
            lines.add("Vor der Analyse — " + homeName + " gegen " + awayName);
            lines.add(provenance.labelDe());
            lines.add(provenance.quality.lineDe());
            lines.add(counts.lineDe());
            lines.add("Clip: " + framesWritten + " Frames geschrieben von "
                    + framesDeclared + " deklarierten, " + num(durationSeconds, 1)
                    + " s bei " + num(fps, 1) + " fps; gesehene Spieler Heim "
                    + counts.playersSeenHome + ", Auswärts " + counts.playersSeenAway
                    + "; Angriffsrichtung "
                    + (directionStated ? "vom Erzeuger angegeben"
                            : "nicht angegeben — keine Linienhöhen-Behauptung") + ".");
            lines.add(physicalGate.allowed
                    ? "Tempo-/Distanzangaben erlaubt (Abdeckung "
                            + pct(physicalGate.effectiveCoverage)
                            + (physicalGate.coverageProducerStated
                                    ? ", vom Erzeuger angegeben" : ", in der App berechnet")
                            + ", Schwelle " + pct(TrackingProvenance.MIN_PHYSICAL_COVERAGE)
                            + ")."
                    : physicalGate.refusalDe("Tempo-/Distanzangaben"));
            lines.add(shapeGate.allowed
                    ? "Teamform-/Raumangaben erlaubt (Abdeckung "
                            + pct(shapeGate.effectiveCoverage) + ", Schwelle "
                            + pct(TrackingProvenance.MIN_SHAPE_COVERAGE)
                            + "; Nenner sichtbarer Spieler steht bei jeder Lesart)."
                    : shapeGate.refusalDe("Teamform-/Raumangaben"));
            return lines;
        }

        public String headlineEn() {
            return String.join("\n", linesEn());
        }

        public String headlineDe() {
            return String.join("\n", linesDe());
        }
    }

    public static Summary of(PitchReplayClip.Clip clip) {
        return new Summary(clip);
    }

    /**
     * Export/share text: provenance header first, then the summary,
     * then the descriptive reads the gates allow (refusals included,
     * so an exported file never carries a number its gate refused).
     */
    public static String exportTextEn(PitchReplayClip.Clip clip,
                                      TrackingPhysicalAnalytics.Report report) {
        Summary summary = of(clip);
        StringBuilder sb = new StringBuilder();
        sb.append("Trequo tracking summary — ").append(summary.homeName)
                .append(" vs ").append(summary.awayName).append('\n');
        for (String line : summary.provenance.exportLinesEn()) {
            sb.append(line).append('\n');
        }
        for (String line : summary.linesEn()) {
            sb.append(line).append('\n');
        }
        if (report != null) {
            sb.append(report.methodNoteEn()).append('\n');
            if (summary.physicalGate.allowed) {
                for (TrackingPhysicalAnalytics.PlayerLine p : report.players) {
                    sb.append(p.lineEn()).append('\n');
                }
            }
            if (summary.shapeGate.allowed) {
                sb.append(report.home.lineEn(report.directionKnown)).append('\n');
                sb.append(report.away.lineEn(report.directionKnown)).append('\n');
            }
        }
        return sb.toString();
    }

    public static String exportTextDe(PitchReplayClip.Clip clip,
                                      TrackingPhysicalAnalytics.Report report) {
        Summary summary = of(clip);
        StringBuilder sb = new StringBuilder();
        sb.append("Trequo Tracking-Zusammenfassung — ").append(summary.homeName)
                .append(" gegen ").append(summary.awayName).append('\n');
        for (String line : summary.provenance.exportLinesDe()) {
            sb.append(line).append('\n');
        }
        for (String line : summary.linesDe()) {
            sb.append(line).append('\n');
        }
        if (report != null) {
            sb.append(report.methodNoteDe()).append('\n');
            if (summary.physicalGate.allowed) {
                for (TrackingPhysicalAnalytics.PlayerLine p : report.players) {
                    sb.append(p.lineDe()).append('\n');
                }
            }
            if (summary.shapeGate.allowed) {
                sb.append(report.home.lineDe(report.directionKnown)).append('\n');
                sb.append(report.away.lineDe(report.directionKnown)).append('\n');
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------ human errors --

    /**
     * Plain-words import failure with the fix and a retry step. The
     * raw validator message stays in brackets; nothing is hidden and
     * no partial import was stored.
     */
    public static String humanErrorEn(String rawMessage) {
        String raw = rawMessage == null ? "" : rawMessage.trim();
        String lower = raw.toLowerCase(Locale.ROOT);
        String headline;
        String fix;
        if (lower.contains("empty")) {
            headline = "That file is empty.";
            fix = "Pick the tracking JSON or CSV the pipeline wrote, then import again.";
        } else if (lower.contains("unsupported contract")
                || lower.contains("unsupported source contract")
                || lower.contains("unsupported formatversion")) {
            headline = "That JSON is not a Trequo tracking clip "
                    + "(trequo.tracking-clip/1).";
            fix = "Re-export from the tracking pipeline, or import a long-format "
                    + "CSV (frame,team,player,x,y), then try again.";
        } else if (lower.contains("invalid clip json") || lower.contains("not numeric")) {
            headline = "That file could not be read as tracking data — "
                    + "it looks damaged or truncated.";
            fix = "Copy the file again in full, then import again.";
        } else if (lower.contains("header must contain")) {
            headline = "That CSV is missing a required column.";
            fix = "The header must contain frame,team,player,x,y (optional t). "
                    + "Fix the header, then import again.";
        } else if (lower.contains("centre-origin") || lower.contains("pitch is")) {
            headline = "Those coordinates are not centre-origin pitch metres "
                    + "(x ±52.5, y ±34).";
            fix = "Convert to metres from the centre spot — pixel or 0..1 "
                    + "coordinates are refused, not rescaled — then import again.";
        } else if (lower.contains("more than") || lower.contains("cap ")
                || lower.contains("over 16 mb")) {
            headline = "That tracking file is too large for one import.";
            fix = "Shorten the window (cap " + TrackingImport.MAX_FRAMES
                    + " frames / 16 MB), then import again.";
        } else if (lower.contains("timed out") || lower.contains("cancelled")) {
            headline = lower.contains("cancelled")
                    ? "That import was cancelled."
                    : "The file provider stopped sending data, so the import timed out.";
            fix = "Pick the file again; a local copy imports fastest.";
        } else if (lower.contains("idsse xml") || lower.contains("matchinformation")) {
            headline = "IDSSE XML needs its matchinformation file for team sides.";
            fix = "Open the bundled IDSSE snippet, or import clip JSON / CSV instead.";
        } else if (lower.contains("no tracking file was picked")
                || lower.contains("could not be opened")
                || lower.contains("no file picker")) {
            headline = "No tracking file was opened.";
            fix = "Pick the pipeline JSON or CSV again.";
        } else if (lower.contains("frames must be ordered")
                || lower.contains("duplicate")) {
            headline = "The frames in that file are out of order or duplicated.";
            fix = "Re-export with one row set per frame, in frame order, "
                    + "then import again.";
        } else if (lower.contains("missing") || lower.contains("must be")) {
            headline = "That file is missing something the tracking format requires.";
            fix = "Check the pipeline output against trequo.tracking-clip/1, "
                    + "then import again.";
        } else {
            headline = "That tracking file could not be imported.";
            fix = "Check it is pipeline JSON (trequo.tracking-clip/1) or "
                    + "long-format CSV, then import again.";
        }
        return headline + " " + fix + " Nothing was stored."
                + (raw.isEmpty() ? "" : " [" + raw + "]");
    }

    public static String humanErrorDe(String rawMessage) {
        String raw = rawMessage == null ? "" : rawMessage.trim();
        String lower = raw.toLowerCase(Locale.ROOT);
        String headline;
        String fix;
        if (lower.contains("empty")) {
            headline = "Diese Datei ist leer.";
            fix = "Wähle die Tracking-JSON oder CSV aus der Pipeline und importiere erneut.";
        } else if (lower.contains("unsupported contract")
                || lower.contains("unsupported source contract")
                || lower.contains("unsupported formatversion")) {
            headline = "Diese JSON ist kein Trequo-Tracking-Clip "
                    + "(trequo.tracking-clip/1).";
            fix = "Exportiere erneut aus der Tracking-Pipeline oder importiere eine "
                    + "CSV im Langformat (frame,team,player,x,y) und versuche es erneut.";
        } else if (lower.contains("invalid clip json") || lower.contains("not numeric")) {
            headline = "Diese Datei konnte nicht als Trackingdaten gelesen werden — "
                    + "sie wirkt beschädigt oder abgeschnitten.";
            fix = "Kopiere die Datei noch einmal vollständig und importiere erneut.";
        } else if (lower.contains("header must contain")) {
            headline = "Dieser CSV fehlt eine Pflichtspalte.";
            fix = "Die Kopfzeile muss frame,team,player,x,y enthalten (optional t). "
                    + "Korrigiere die Kopfzeile und importiere erneut.";
        } else if (lower.contains("centre-origin") || lower.contains("pitch is")) {
            headline = "Diese Koordinaten sind keine Platzmeter vom Mittelpunkt "
                    + "(x ±52,5, y ±34).";
            fix = "Rechne in Meter vom Anstoßpunkt um — Pixel- oder 0..1-Koordinaten "
                    + "werden verweigert, nicht umskaliert — und importiere erneut.";
        } else if (lower.contains("more than") || lower.contains("cap ")
                || lower.contains("over 16 mb")) {
            headline = "Diese Trackingdatei ist zu groß für einen Import.";
            fix = "Verkürze das Fenster (Grenze " + TrackingImport.MAX_FRAMES
                    + " Frames / 16 MB) und importiere erneut.";
        } else if (lower.contains("timed out") || lower.contains("cancelled")) {
            headline = lower.contains("cancelled")
                    ? "Dieser Import wurde abgebrochen."
                    : "Der Dateianbieter hat aufgehört, Daten zu senden; der Import ist abgelaufen.";
            fix = "Wähle die Datei erneut; eine lokale Kopie importiert am schnellsten.";
        } else if (lower.contains("idsse xml") || lower.contains("matchinformation")) {
            headline = "IDSSE-XML braucht seine Matchinformation-Datei für die Teamseiten.";
            fix = "Öffne den mitgelieferten IDSSE-Ausschnitt oder importiere "
                    + "stattdessen Clip-JSON / CSV.";
        } else if (lower.contains("no tracking file was picked")
                || lower.contains("could not be opened")
                || lower.contains("no file picker")) {
            headline = "Es wurde keine Trackingdatei geöffnet.";
            fix = "Wähle die Pipeline-JSON oder CSV noch einmal.";
        } else if (lower.contains("frames must be ordered")
                || lower.contains("duplicate")) {
            headline = "Die Frames in dieser Datei sind unsortiert oder doppelt.";
            fix = "Exportiere erneut mit einem Zeilensatz pro Frame, in Frame-Reihenfolge, "
                    + "und importiere erneut.";
        } else if (lower.contains("missing") || lower.contains("must be")) {
            headline = "Dieser Datei fehlt etwas, das das Trackingformat verlangt.";
            fix = "Prüfe die Pipeline-Ausgabe gegen trequo.tracking-clip/1 "
                    + "und importiere erneut.";
        } else {
            headline = "Diese Trackingdatei konnte nicht importiert werden.";
            fix = "Prüfe, ob es Pipeline-JSON (trequo.tracking-clip/1) oder CSV im "
                    + "Langformat ist, und importiere erneut.";
        }
        return headline + " " + fix + " Es wurde nichts gespeichert."
                + (raw.isEmpty() ? "" : " [" + raw + "]");
    }

    private static String pct(double share) {
        return TrackingProvenance.pct(share);
    }

    private static String num(double value, int decimals) {
        return TrackingProvenance.num(value, decimals);
    }
}
