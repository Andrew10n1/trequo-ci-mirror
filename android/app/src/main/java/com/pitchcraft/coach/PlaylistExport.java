package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lane 6 (2026-12-22): clip playlist share/import as a file, not only text.
 *
 * <p>Before this, a playlist could leave the app only as a plain-text list
 * (minute + label + purpose, no end times, nothing re-importable). This adds
 * the versioned JSON document ({@code trequo.playlist/1}) a coach can send
 * to staff or move between devices, a validating importer for it (imported
 * JSON is untrusted input: caps, clamps and skips, never a crash, never a
 * silent overwrite — import merges and de-duplicates), and a detailed text
 * form with exact mm:ss–mm:ss windows for messaging apps.
 *
 * <p>No video ever travels in the export: timestamps, labels and purposes
 * from the coach's own tags only, stated inside the document itself.
 */
final class PlaylistExport {
    private PlaylistExport() {}

    static final String SCHEMA = "trequo.playlist/1";
    static final int MAX_LABEL_CHARS = 120;
    static final int MAX_PURPOSE_CHARS = 300;
    /** A clip window longer than ten minutes is a tagging error, not a clip. */
    static final long MAX_CLIP_MS = 10L * 60L * 1000L;
    /** Imported text is untrusted: refuse documents far larger than any real
     *  playlist (40 clips) instead of parsing megabytes on the UI thread. */
    static final int MAX_IMPORT_CHARS = 512_000;
    /** A start beyond six hours is not a match timestamp; skip, never clamp
     *  it into a fabricated minute. */
    static final long MAX_START_MS = 6L * 60L * 60L * 1000L;

    static final class ImportResult {
        final List<ClipPlaylist.Clip> clips = new ArrayList<>();
        String name = "";
        int skipped;
        String error = "";
    }

    static String toJsonString(String name, List<ClipPlaylist.Clip> clips) {
        JSONObject root = ClipPlaylist.toJson(name, "", clips);
        try {
            root.put("schema", SCHEMA);
            root.put("note", "Timestamps, labels and purposes from the coach's own tags. "
                    + "No video included.");
        } catch (Exception ignored) {
            // toJson already produced a usable document; schema is additive.
        }
        return root.toString();
    }

    /**
     * Parses an exported playlist. Accepts the versioned document and the
     * bare stored form ({@code {name, clips:[...]}}); refuses a document
     * whose schema names something else. Malformed clips are skipped and
     * counted, never guessed into shape.
     */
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
        result.name = truncate(root.optString("name", "").trim(), MAX_LABEL_CHARS);
        JSONArray arr = root.optJSONArray("clips");
        if (arr == null) {
            result.error = "no-clips";
            return result;
        }
        for (int i = 0; i < arr.length(); i++) {
            if (result.clips.size() >= ClipPlaylist.MAX_CLIPS) {
                result.skipped++;
                continue;
            }
            ClipPlaylist.Clip clip = sanitise(ClipPlaylist.Clip.fromJson(arr.optJSONObject(i)));
            if (clip == null) result.skipped++;
            else result.clips.add(clip);
        }
        if (result.clips.isEmpty() && result.error.isEmpty()) result.error = "no-clips";
        return result;
    }

    private static ClipPlaylist.Clip sanitise(ClipPlaylist.Clip clip) {
        if (clip == null) return null;
        clip.label = truncate(clip.label == null ? "" : clip.label.trim(), MAX_LABEL_CHARS);
        if (clip.label.isEmpty()) return null;
        clip.purpose = truncate(clip.purpose == null ? "" : clip.purpose.trim(),
                MAX_PURPOSE_CHARS);
        clip.kind = truncate(clip.kind == null ? "" : clip.kind.trim(), 40);
        clip.eventId = truncate(clip.eventId == null ? "" : clip.eventId.trim(), 80);
        if (clip.startMs > MAX_START_MS) return null;
        clip.startMs = Math.max(0, clip.startMs);
        clip.endMs = Math.max(clip.startMs + 1,
                Math.min(clip.endMs, clip.startMs + MAX_CLIP_MS));
        clip.minute = (int) Math.max(0, Math.min(130, clip.startMs / 60_000L));
        return clip;
    }

    /**
     * Merges imported clips into the existing list: existing tags are never
     * overwritten or reordered, duplicates (same start + same label) are
     * dropped, the list stays capped and sorted by start time.
     * Returns how many clips were actually added.
     */
    static int mergeInto(List<ClipPlaylist.Clip> existing,
                         List<ClipPlaylist.Clip> imported) {
        if (existing == null || imported == null) return 0;
        existing.removeIf(c -> c == null);
        Set<String> seen = new HashSet<>();
        for (ClipPlaylist.Clip c : existing) if (c != null) seen.add(key(c));
        int added = 0;
        for (ClipPlaylist.Clip c : imported) {
            if (existing.size() >= ClipPlaylist.MAX_CLIPS) break;
            if (c == null || !seen.add(key(c))) continue;
            existing.add(c);
            added++;
        }
        existing.sort((x, y) -> Long.compare(x.startMs, y.startMs));
        return added;
    }

    private static String key(ClipPlaylist.Clip c) {
        return c.startMs + "|" + (c.label == null ? ""
                : c.label.trim().toLowerCase(Locale.ROOT));
    }

    /** Detailed share text: exact windows, kind, purpose. EN/DE. */
    static String detailedText(String name, List<ClipPlaylist.Clip> clips, boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(german ? "Clip-Liste: " : "Clip playlist: ")
                .append(name == null || name.isEmpty() ? "—" : name).append('\n');
        if (clips != null) {
            for (ClipPlaylist.Clip c : clips) {
                if (c == null) continue;
                sb.append(clock(c.startMs)).append('–').append(clock(c.endMs))
                        .append("  ").append(c.label == null ? "" : c.label);
                if (c.kind != null && !c.kind.trim().isEmpty()) {
                    sb.append(" [").append(c.kind.trim()).append(']');
                }
                if (c.purpose != null && !c.purpose.trim().isEmpty()) {
                    sb.append(" — ").append(c.purpose.trim());
                }
                sb.append('\n');
            }
        }
        sb.append(german
                ? "Zeitfenster und Zweck aus deinen eigenen Markierungen; kein Video enthalten.\n"
                : "Windows and purposes from your own tags; no video included.\n");
        return sb.toString();
    }

    static String clock(long ms) {
        long totalSeconds = Math.max(0, ms) / 1000L;
        if (totalSeconds >= 3600) {
            return String.format(Locale.ROOT, "%d:%02d:%02d",
                    totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60);
        }
        return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max).trim();
    }
}
