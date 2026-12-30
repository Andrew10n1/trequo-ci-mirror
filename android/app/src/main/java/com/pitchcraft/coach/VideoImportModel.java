package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Local video import (R11, R17): a video the coach picks with the file picker stays on the device. Only its
 * content URI, metadata and pitch-corner calibration are stored; the bytes are never uploaded, downloaded or
 * analysed here. Pure logic: the caller reads the picker result and the media metadata, and persists the JSON.
 *
 * <p>Accepted sources are {@code content://} URIs from the picker, with persistable read permission taken by
 * the UI layer. {@code http} and {@code https} links are refused, because a link is not a local file.
 */
final class VideoImportModel {

    static final String KEY = "video.import.v1";
    static final int MAX_IMPORTS = 50;
    static final int MAX_NAME = 120;
    static final long MAX_DURATION_MS = 12L * 60 * 60 * 1000;
    static final int MAX_DIMENSION = 8192;

    private VideoImportModel() {
    }

    /** One imported video. The file itself stays where it is on the device. */
    static final class Import {
        final String id;
        final String uri;
        final String displayName;
        final String mimeType;
        final long durationMs;
        final int width;
        final int height;
        final long sizeBytes;
        /** Null when the coach has not calibrated the pitch yet. */
        final PitchCornerCalibration calibration;

        Import(String id, String uri, String displayName, String mimeType, long durationMs, int width,
               int height, long sizeBytes, PitchCornerCalibration calibration) {
            this.id = id;
            this.uri = uri;
            this.displayName = displayName;
            this.mimeType = mimeType;
            this.durationMs = durationMs;
            this.width = width;
            this.height = height;
            this.sizeBytes = sizeBytes;
            this.calibration = calibration;
        }

        Import withCalibration(PitchCornerCalibration c) {
            return new Import(id, uri, displayName, mimeType, durationMs, width, height, sizeBytes, c);
        }
    }

    /** Validation result: the import, or the reason it was refused. */
    static final class Result {
        final Import value;
        final String error;

        private Result(Import value, String error) {
            this.value = value;
            this.error = error;
        }

        boolean ok() {
            return value != null;
        }
    }

    /** Checks the picker result and metadata at the boundary. Untrusted input: every field is range-checked. */
    static Result validate(String id, String uri, String name, String mime, long durationMs, int width,
                           int height, long sizeBytes) {
        if (id == null || id.trim().isEmpty() || id.length() > 64) return error("missing import id");
        if (uri == null || uri.trim().isEmpty()) return error("no video was picked");
        String trimmedUri = uri.trim();
        if (!trimmedUri.startsWith("content://")) return error("only a local file from the picker can be imported");
        if (trimmedUri.length() > 2048) return error("the file link is too long");
        if (mime == null || !mime.toLowerCase(Locale.ROOT).startsWith("video/")) {
            return error("the file is not a video");
        }
        if (durationMs <= 0 || durationMs > MAX_DURATION_MS) return error("the video length is not usable");
        if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
            return error("the video size is not usable");
        }
        if (sizeBytes <= 0) return error("the file size is not usable");
        String cleanName = cleanName(name);
        return new Result(new Import(id.trim(), trimmedUri, cleanName, mime.toLowerCase(Locale.ROOT),
                durationMs, width, height, sizeBytes, null), null);
    }

    private static Result error(String message) {
        return new Result(null, message);
    }

    /** Removes control characters and caps the length of a display name from the file system. */
    static String cleanName(String name) {
        if (name == null) return "Untitled video";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length() && sb.length() < MAX_NAME; i++) {
            char c = name.charAt(i);
            if (!Character.isISOControl(c)) sb.append(c);
        }
        String out = sb.toString().trim();
        return out.isEmpty() ? "Untitled video" : out;
    }

    /** Adds an import, replacing one with the same id, and keeps only the newest MAX_IMPORTS. */
    static List<Import> add(List<Import> all, Import item) {
        List<Import> out = new ArrayList<>();
        for (Import i : all) if (!i.id.equals(item.id)) out.add(i);
        out.add(0, item);
        while (out.size() > MAX_IMPORTS) out.remove(out.size() - 1);
        return out;
    }

    static List<Import> remove(List<Import> all, String id) {
        List<Import> out = new ArrayList<>();
        for (Import i : all) if (!i.id.equals(id)) out.add(i);
        return out;
    }

    static String toJson(List<Import> all) {
        JSONArray arr = new JSONArray();
        for (Import i : all) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", i.id);
                o.put("uri", i.uri);
                o.put("name", i.displayName);
                o.put("mime", i.mimeType);
                o.put("durationMs", i.durationMs);
                o.put("width", i.width);
                o.put("height", i.height);
                o.put("sizeBytes", i.sizeBytes);
                if (i.calibration != null) {
                    JSONArray c = new JSONArray();
                    for (double v : i.calibration.corners) c.put(v);
                    o.put("corners", c);
                }
                arr.put(o);
            } catch (JSONException ignored) {
                // a field that cannot be encoded is skipped; the rest of the list is kept
            }
        }
        return arr.toString();
    }

    /** Reads the stored list. Bad entries are dropped, never half-loaded. */
    static List<Import> fromJson(String json) {
        List<Import> out = new ArrayList<>();
        if (json == null || json.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(json);
            for (int k = 0; k < arr.length() && out.size() < MAX_IMPORTS; k++) {
                JSONObject o = arr.optJSONObject(k);
                if (o == null) continue;
                PitchCornerCalibration cal = null;
                JSONArray c = o.optJSONArray("corners");
                if (c != null && c.length() == 8) {
                    double[] v = new double[8];
                    for (int i = 0; i < 8; i++) v[i] = c.optDouble(i, Double.NaN);
                    cal = PitchCornerCalibration.fromCorners(v);
                }
                Result r = validate(o.optString("id", ""), o.optString("uri", ""), o.optString("name", ""),
                        o.optString("mime", ""), o.optLong("durationMs", 0), o.optInt("width", 0),
                        o.optInt("height", 0), o.optLong("sizeBytes", 0));
                if (r.ok()) out.add(cal == null ? r.value : r.value.withCalibration(cal));
            }
        } catch (JSONException ignored) {
            // unreadable store: nothing is imported
        }
        return out;
    }
}
