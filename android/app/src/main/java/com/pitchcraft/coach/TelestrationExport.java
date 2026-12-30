package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lane 6 (2026-12-22): telestration export per tag/frame.
 *
 * <p>Before this, drawings existed only on the clip screen, pinned to the
 * first tag's second, with no way out of the app. This groups marks by the
 * second they belong to (one frame per tag), exports the versioned JSON
 * document ({@code trequo.telestration/1}: shapes in normalised coordinates
 * + cue + tag label, re-importable), and renders the per-frame text summary.
 * The PNG of a single frame is drawn by {@code TelestrationView.renderBitmap}.
 *
 * <p>Shapes only — no footage is stored or exported, stated in the document.
 * Imported JSON is untrusted: marks go back through {@link Telestration#add}
 * validation and invalid ones are skipped and counted.
 */
final class TelestrationExport {
    private TelestrationExport() {}

    static final String SCHEMA = "trequo.telestration/1";
    /** Import caps: imported JSON is untrusted input. */
    static final int MAX_IMPORT_CHARS = 512_000;
    static final int MAX_FRAMES = 200;
    static final int MAX_MARKS = 1000;
    static final int MAX_SECOND = 21_600; // six hours: beyond any match
    static final int MAX_CUE_CHARS = 120;

    /** Marks grouped by second, ascending — one entry per drawn frame. */
    static Map<Integer, List<Telestration.Mark>> bySecond(Telestration marks) {
        Map<Integer, List<Telestration.Mark>> out = new TreeMap<>();
        if (marks == null) return out;
        for (Telestration.Mark m : marks.all()) {
            out.computeIfAbsent(m.atSecond, k -> new ArrayList<>()).add(m);
        }
        return out;
    }

    /** Distinct seconds that carry drawings, ascending. */
    static List<Integer> seconds(Telestration marks) {
        return new ArrayList<>(bySecond(marks).keySet());
    }

    static String toJsonString(String clipName, List<ClipPlaylist.Clip> tags,
                               Telestration marks) {
        JSONObject root = new JSONObject();
        try {
            root.put("schema", SCHEMA);
            root.put("clip", clipName == null ? "" : clipName);
            root.put("note", "Telestration shapes in normalised 0..1 coordinates. "
                    + "No footage included.");
            JSONArray frames = new JSONArray();
            for (Map.Entry<Integer, List<Telestration.Mark>> e : bySecond(marks).entrySet()) {
                JSONObject frame = new JSONObject();
                frame.put("second", e.getKey());
                frame.put("tag", tagLabelAt(tags, e.getKey()));
                JSONArray arr = new JSONArray();
                for (Telestration.Mark m : e.getValue()) {
                    JSONObject mark = new JSONObject();
                    mark.put("shape", m.shape.name());
                    JSONArray pts = new JSONArray();
                    for (double v : m.pts) pts.put(Math.round(v * 10_000.0) / 10_000.0);
                    mark.put("pts", pts);
                    mark.put("cue", m.cue == null ? "" : m.cue);
                    arr.put(mark);
                }
                frame.put("marks", arr);
                frames.put(frame);
            }
            root.put("frames", frames);
        } catch (Exception ignored) {
            // Never share a partial document that looks complete: return an
            // honest empty-frames document the importer refuses as no marks.
            JSONObject empty = new JSONObject();
            try {
                empty.put("schema", SCHEMA);
                empty.put("frames", new JSONArray());
            } catch (Exception impossible) { /* empty object still refuses */ }
            return empty.toString();
        }
        return root.toString();
    }

    static final class ImportResult {
        final Telestration marks = new Telestration();
        int skipped;
        String error = "";
    }

    /** Re-imports an exported document; invalid marks are skipped, not guessed. */
    static ImportResult parseImport(String text) {
        ImportResult result = new ImportResult();
        if (text == null || text.trim().isEmpty()) {
            result.error = "empty";
            return result;
        }
        if (text.length() > MAX_IMPORT_CHARS) {
            result.error = "too-large";
            return result;
        }
        JSONObject root;
        try {
            root = new JSONObject(text.trim());
        } catch (Exception e) {
            result.error = "not-json";
            return result;
        }
        String schema = root.optString("schema", "");
        if (!schema.isEmpty() && !SCHEMA.equals(schema)) {
            result.error = "schema";
            return result;
        }
        JSONArray frames = root.optJSONArray("frames");
        if (frames == null) {
            result.error = "no-frames";
            return result;
        }
        for (int i = 0; i < frames.length() && i < MAX_FRAMES; i++) {
            JSONObject frame = frames.optJSONObject(i);
            if (frame == null) continue;
            int second = frame.optInt("second", -1);
            JSONArray arr = frame.optJSONArray("marks");
            if (arr == null) continue;
            if (second < 0 || second > MAX_SECOND) {
                result.skipped += arr.length();
                continue;
            }
            for (int j = 0; j < arr.length(); j++) {
                if (result.marks.all().size() >= MAX_MARKS) {
                    result.skipped++;
                    continue;
                }
                JSONObject mark = arr.optJSONObject(j);
                if (mark == null) { result.skipped++; continue; }
                try {
                    JSONArray pts = mark.optJSONArray("pts");
                    if (pts == null || pts.length() > 512) {
                        throw new IllegalArgumentException("pts");
                    }
                    double[] values = new double[pts.length()];
                    for (int k = 0; k < pts.length(); k++) values[k] = pts.optDouble(k, -1);
                    result.marks.add(
                            Telestration.Shape.valueOf(mark.optString("shape", "")),
                            values, second, truncateCue(mark.optString("cue", "")));
                } catch (Exception invalid) {
                    result.skipped++;
                }
            }
        }
        if (frames.length() > MAX_FRAMES) result.skipped += frames.length() - MAX_FRAMES;
        return result;
    }

    private static String truncateCue(String cue) {
        String c = cue == null ? "" : cue.trim();
        return c.length() <= MAX_CUE_CHARS ? c : c.substring(0, MAX_CUE_CHARS).trim();
    }

    /** Per-frame text summary for messaging apps. EN/DE. */
    static String text(String clipName, List<ClipPlaylist.Clip> tags,
                       Telestration marks, boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Zeichnungen: " : "Telestration: ")
                .append(clipName == null || clipName.isEmpty() ? "—" : clipName)
                .append('\n');
        for (Map.Entry<Integer, List<Telestration.Mark>> e : bySecond(marks).entrySet()) {
            sb.append(PlaylistExport.clock(e.getKey() * 1000L));
            String tag = tagLabelAt(tags, e.getKey());
            if (!tag.isEmpty()) sb.append("  ").append(tag);
            sb.append(german ? " — " : " — ");
            List<String> parts = new ArrayList<>();
            for (Telestration.Mark m : e.getValue()) {
                String part = shapeLabel(m.shape, german);
                if (m.cue != null && !m.cue.trim().isEmpty()) {
                    part += " (" + m.cue.trim() + ")";
                }
                parts.add(part);
            }
            sb.append(String.join(", ", parts)).append('\n');
        }
        sb.append(german
                ? "Nur Formen in normalisierten Koordinaten; kein Video enthalten.\n"
                : "Shapes in normalised coordinates only; no video included.\n");
        return sb.toString();
    }

    static String shapeLabel(Telestration.Shape shape, boolean german) {
        if (shape == null) return german ? "Freihand" : "freehand";
        switch (shape) {
            case ARROW: return german ? "Pfeil" : "arrow";
            case ZONE: return german ? "Zone" : "zone";
            case SPOTLIGHT: return german ? "Spotlight" : "spotlight";
            default: return german ? "Freihand" : "freehand";
        }
    }

    /** Label of the tag starting at (or nearest before) a second, else "". */
    static String tagLabelAt(List<ClipPlaylist.Clip> tags, int second) {
        if (tags == null) return "";
        String best = "";
        long bestStart = -1;
        for (ClipPlaylist.Clip tag : tags) {
            if (tag == null) continue;
            long startSecond = tag.startMs / 1000L;
            if (startSecond == second) return tag.label == null ? "" : tag.label;
            if (startSecond < second && startSecond > bestStart) {
                bestStart = startSecond;
                best = tag.label == null ? "" : tag.label;
            }
        }
        return best;
    }

    static String frameFileName(int second, long stamp) {
        return ExportFiles.fileName(
                String.format(Locale.ROOT, "trequo-tele-%ds", Math.max(0, second)),
                "png", stamp);
    }
}
