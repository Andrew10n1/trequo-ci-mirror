package com.pitchcraft.coach;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * The one capped zip reader (audit C-18/R-03). Both zip callers
 * (11footy CSVs, Wyscout index) go through here so the caps cannot drift:
 * entry-count cap, every decompressed byte counted (wanted or skipped —
 * getNextEntry() decompresses-and-discards, which is the zip-bomb CPU
 * path), per-entry and total caps trip during the read, duplicate base
 * names are first-wins, and traversal-shaped entry names are rejected
 * outright. Entries are never written to disk; the traversal check is
 * defence in depth so no future caller can turn a name into a path.
 * Returns empty on any cap violation or failure — never a partial map
 * a caller could mistake for complete.
 */
final class CappedZip {
    static final int MAX_ENTRIES = 512;

    private CappedZip() {}

    static boolean isTraversalName(String name) {
        if (name == null || name.isEmpty()) return true;
        String n = name.replace('\\', '/');
        if (n.startsWith("/") || n.matches("^[A-Za-z]:/.*")) return true;
        for (String segment : n.split("/")) {
            if (segment.equals("..")) return true;
        }
        return false;
    }

    static String baseName(String name) {
        String n = name.replace('\\', '/');
        int slash = n.lastIndexOf('/');
        return slash >= 0 ? n.substring(slash + 1) : n;
    }

    static Map<String, String> extract(InputStream in, String[] wantedBaseNames,
            long maxTotalBytes, long maxEntryBytes) {
        Map<String, String> out = new LinkedHashMap<>();
        Set<String> wanted = new HashSet<>();
        for (String w : wantedBaseNames) wanted.add(w);
        long total = 0;
        int entries = 0;
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            byte[] chunk = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                if (++entries > MAX_ENTRIES) return new LinkedHashMap<>();
                String name = entry.getName();
                if (isTraversalName(name)) return new LinkedHashMap<>();
                String base = baseName(name);
                boolean keep = wanted.contains(base) && !out.containsKey(base);
                ByteArrayOutputStream buf = keep ? new ByteArrayOutputStream() : null;
                int n;
                while ((n = zip.read(chunk)) > 0) {
                    total += n;
                    if (total > maxTotalBytes) return new LinkedHashMap<>();
                    if (keep) {
                        buf.write(chunk, 0, n);
                        if (buf.size() > maxEntryBytes) return new LinkedHashMap<>();
                    }
                }
                if (keep) out.put(base, buf.toString(StandardCharsets.UTF_8.name()));
            }
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
        return out;
    }
}
