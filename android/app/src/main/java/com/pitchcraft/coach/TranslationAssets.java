package com.pitchcraft.coach;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Loads a translation file from app assets. A missing or unreadable file gives an empty object,
 * so every caller falls back to the primary text instead of failing. Paths are the generated
 * asset paths, e.g. "translations/djugend.json" and "translations/foundation.json".
 */
final class TranslationAssets {
    private TranslationAssets() {
    }

    static JSONObject load(Context c, String path) {
        if (c == null || path == null || path.trim().isEmpty()) return new JSONObject();
        try (InputStream in = c.getAssets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new JSONObject();
        }
    }
}
