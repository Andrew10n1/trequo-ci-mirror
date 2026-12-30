package com.pitchcraft.coach.tracking;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Replay export (Lane 9): one frame or a whole window as JSON the coach can
 * share/save, carrying its honesty labels with it. The export is a
 * {@code trequo.replay-export/1} document — frames in canonical metres,
 * synchronised events with their kinds, the sync offset, and the pitch
 * control reading with its assumptions — so an exported number can never be
 * separated from the caveats that produced it. Personal use; exporting
 * provider data the owner imported does not create a redistribution right,
 * and the licence label of the source travels in the document.
 */
public final class ReplayExport {

    public static final String CONTRACT = "trequo.replay-export/1";

    private ReplayExport() {}

    /** Export the frame at {@code position} plus its synced context. */
    public static String frameJson(List<TrackingFrame> frames, int position,
                                   TrackedMatch match, ReplaySync sync,
                                   PitchControlModel.Result control,
                                   String sourceLabel) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        header(sb, match, sync, sourceLabel);
        sb.append("  \"frame\": ");
        if (frames == null || frames.isEmpty()) {
            sb.append("null");
        } else {
            int pos = Math.max(0, Math.min(position, frames.size() - 1));
            appendFrame(sb, frames.get(pos), match);
        }
        sb.append(",\n");
        appendControl(sb, control);
        sb.append(",\n");
        appendEvents(sb, sync);
        sb.append("\n}\n");
        return sb.toString();
    }

    /** Export a whole window (capped at the replay frame cap). */
    public static String clipJson(List<TrackingFrame> frames, TrackedMatch match,
                                  ReplaySync sync, String sourceLabel) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        header(sb, match, sync, sourceLabel);
        int total = frames == null ? 0 : frames.size();
        int kept = Math.min(total, TrackingImport.MAX_FRAMES);
        sb.append("  \"framesTotal\": ").append(total)
                .append(", \"framesExported\": ").append(kept).append(",\n");
        sb.append("  \"frames\": [");
        for (int i = 0; i < kept; i++) {
            if (i > 0) sb.append(',');
            sb.append('\n').append("    ");
            appendFrame(sb, frames.get(i), match);
        }
        sb.append(kept == 0 ? "],\n" : "\n  ],\n");
        appendEvents(sb, sync);
        sb.append("\n}\n");
        return sb.toString();
    }

    private static void header(StringBuilder sb, TrackedMatch match, ReplaySync sync,
                               String sourceLabel) {
        sb.append("  \"contract\": \"").append(CONTRACT).append("\",\n");
        sb.append("  \"source\": \"").append(escape(sourceLabel)).append("\",\n");
        sb.append("  \"personalUseOnly\": true,\n");
        if (match != null) {
            sb.append("  \"match\": {\"home\": \"").append(escape(match.homeTeamName))
                    .append("\", \"away\": \"").append(escape(match.awayTeamName))
                    .append("\", \"fps\": ").append(num(match.fps))
                    .append(", \"feed\": \"").append(match.source.name()).append("\"},\n");
        }
        sb.append("  \"syncOffsetSeconds\": ")
                .append(num(sync == null ? 0 : sync.offsetSeconds())).append(",\n");
        if (sync != null) {
            ReplaySync.Reliability reliability = sync.reliability();
            sb.append("  \"syncReliability\": {\"total\": ")
                    .append(reliability.total)
                    .append(", \"placed\": ").append(reliability.placed)
                    .append(", \"frameAnchored\": ")
                    .append(reliability.frameAnchored)
                    .append(", \"clockPlaced\": ")
                    .append(reliability.clockPlaced)
                    .append(", \"withheld\": ").append(reliability.withheld())
                    .append(", \"withheldOutsideWindow\": ")
                    .append(reliability.withheldOutside)
                    .append(", \"combinedAllowed\": ")
                    .append(reliability.combinedAllowed)
                    .append(", \"note\": \"")
                    .append(escape(reliability.line(false))).append("\"},\n");
        }
        sb.append("  \"pitchControlAssumptions\": \"")
                .append(escape(PitchControlModel.assumptions(false))).append("\",\n");
    }

    private static void appendFrame(StringBuilder sb, TrackingFrame frame,
                                    TrackedMatch match) {
        sb.append("{\"frameIndex\": ").append(frame.frameIndex)
                .append(", \"period\": ").append(frame.period)
                .append(", \"timeSeconds\": ").append(num(frame.timeSeconds))
                .append(", \"players\": [");
        boolean first = true;
        for (Map.Entry<String, TrackedObject> entry : frame.players.entrySet()) {
            TrackedObject object = entry.getValue();
            if (object == null || object.point == null) continue;
            TrackedPlayer meta = match == null ? null : match.playerById(entry.getKey());
            if (!first) sb.append(", ");
            first = false;
            sb.append("{\"id\": \"").append(escape(entry.getKey())).append("\", \"team\": \"")
                    .append(meta == null || meta.team == null ? "unknown"
                            : meta.team.name().toLowerCase(Locale.ROOT))
                    .append("\", \"x\": ").append(num(object.point.x))
                    .append(", \"y\": ").append(num(object.point.y))
                    .append(", \"observed\": ").append(object.isDetected).append('}');
        }
        sb.append(']');
        if (frame.ball != null && frame.ball.point != null) {
            sb.append(", \"ball\": {\"x\": ").append(num(frame.ball.point.x))
                    .append(", \"y\": ").append(num(frame.ball.point.y))
                    .append(", \"observed\": ").append(frame.ball.isDetected).append('}');
        }
        sb.append('}');
    }

    private static void appendControl(StringBuilder sb, PitchControlModel.Result control) {
        sb.append("  \"pitchControl\": ");
        if (control == null) {
            sb.append("null");
            return;
        }
        sb.append("{\"mode\": \"").append(control.mode.name())
                .append("\", \"sufficient\": ").append(control.sufficient)
                .append(", \"homeShare\": ").append(num(control.homeShare))
                .append(", \"homeFinalThird\": ").append(num(control.homeShareFinalThird))
                .append(", \"homeAtBall\": ")
                .append(Double.isNaN(control.homeControlAtBall) ? "null"
                        : num(control.homeControlAtBall))
                .append(", \"coverage\": ").append(num(control.coverage))
                .append(", \"observedHome\": ").append(control.observedHome)
                .append(", \"observedAway\": ").append(control.observedAway)
                .append(", \"velocityKnown\": ").append(control.velocityKnown)
                .append(", \"velocityGlitchExcluded\": ")
                .append(control.velocityGlitchExcluded)
                .append(", \"invalidExcluded\": ")
                .append(control.invalidExcluded)
                .append(", \"readout\": \"")
                .append(escape(control.readout(false))).append("\"")
                .append('}');
    }

    private static void appendEvents(StringBuilder sb, ReplaySync sync) {
        sb.append("  \"events\": [");
        if (sync != null) {
            boolean first = true;
            for (ReplaySync.Marker marker : sync.markers()) {
                TrackingEvent e = marker.event;
                if (!first) sb.append(',');
                first = false;
                sb.append("\n    {\"id\": \"").append(escape(e.id))
                        .append("\", \"period\": ").append(e.period)
                        .append(", \"timeSeconds\": ").append(num(e.timeSeconds))
                        .append(", \"type\": \"").append(escape(e.type))
                        .append("\", \"kind\": \"").append(marker.kind.name())
                        .append("\", \"team\": \"")
                        .append(e.team == null ? "unknown"
                                : e.team.name().toLowerCase(Locale.ROOT))
                        .append("\", \"position\": ").append(marker.position)
                        .append(", \"frameAnchored\": ").append(marker.frameAnchored)
                        .append(", \"reliable\": ").append(marker.reliable)
                        .append(", \"withhold\": \"")
                        .append(marker.withhold.name()).append("\"")
                        .append('}');
            }
            if (!sync.markers().isEmpty()) sb.append("\n  ");
        }
        sb.append(']');
    }

    private static String num(double value) {
        if (!Double.isFinite(value)) return "null";
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String escape(String value) {
        if (value == null) return "";
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.toString();
    }
}
