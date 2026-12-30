package com.pitchcraft.coach;

import java.util.Locale;

/**
 * Lane 6 (2026-12-22): which export files may leave the app through
 * {@link ExportProvider}, and their MIME types. Pure logic, JVM-testable.
 *
 * <p>Before this, the provider served {@code .png} only, so the board GIF
 * export (F-12) wrote a {@code .gif} into cache/exports and shared a content
 * URI the provider then refused to resolve — the receiving app got nothing.
 * The allowlist stays tight: plain file names, no dotfiles, no paths, only
 * the export formats the app itself produces. Anything else resolves to
 * null in the provider, exactly as before.
 */
final class ExportFiles {
    private ExportFiles() {}

    /** MIME type for a shareable export file name, or null when not shareable. */
    static String mimeFor(String name) {
        if (!isShareableName(name)) return null;
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".mp4")) return "video/mp4";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".zip")) return "application/zip";
        return null;
    }

    /**
     * A plain file name inside cache/exports: no separators, no dotfile,
     * bounded length, allowlisted extension. The provider additionally
     * canonicalises and checks the parent directory.
     */
    static boolean isShareableName(String name) {
        if (name == null || name.isEmpty() || name.length() > 128) return false;
        if (name.startsWith(".") || name.contains("/") || name.contains("\\")
                || name.contains("..")) return false;
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".png") || lower.endsWith(".gif")
                || lower.endsWith(".mp4") || lower.endsWith(".json")
                || lower.endsWith(".zip");
    }

    /** Deterministic export file name: {@code prefix-stamp.ext}, sanitised. */
    static String fileName(String prefix, String ext, long stamp) {
        String p = prefix == null ? "trequo" : prefix.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9-]", "-").replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        if (p.length() > 48) p = p.substring(0, 48).replaceAll("-+$", "");
        if (p.isEmpty() || "-".equals(p)) p = "trequo";
        String e = ext == null ? "json" : ext.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
        if (e.isEmpty()) e = "json";
        return p + "-" + Math.max(0L, stamp) + "." + e;
    }
}
