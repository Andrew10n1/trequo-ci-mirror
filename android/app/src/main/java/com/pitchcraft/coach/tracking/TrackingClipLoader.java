package com.pitchcraft.coach.tracking;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/**
 * Loads a converted clip ({@code trequo.tracking-clip/1}) from the app's
 * assets. The demo clip lives at {@link #DEMO_ASSET}; a converted clip a
 * learner imports later lands in the same folder.
 *
 * <p>Reading only — parsing and its contract checks live in
 * {@link PitchReplayClip#parse}. A missing or unreadable asset answers null
 * rather than a half-built clip: the tracking clip screen renders an honest
 * "no clip" state instead of invented data.
 */
public final class TrackingClipLoader {

    public static final String DEMO_ASSET = "tracking/pitch-replay-clip-demo.json";

    private TrackingClipLoader() {
    }

    /** The bundled demo clip, or null when it is missing or fails its checks. */
    public static PitchReplayClip.Clip loadBundledDemo(Context context) {
        return loadAsset(context, DEMO_ASSET);
    }

    public static PitchReplayClip.Clip loadAsset(Context context, String assetPath) {
        String json = readAsset(context, assetPath);
        if (json == null) {
            return null;
        }
        try {
            return PitchReplayClip.parse(json, null);
        } catch (RuntimeException error) {
            return null;
        }
    }

    private static String readAsset(Context context, String assetPath) {
        try (InputStream in = context.getAssets().open(assetPath)) {
            boolean gzipped = assetPath.endsWith(".gz");
            InputStream source = gzipped ? new GZIPInputStream(in) : in;
            try {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int read;
                while ((read = source.read(chunk)) != -1) {
                    buffer.write(chunk, 0, read);
                }
                return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            } finally {
                if (gzipped) {
                    source.close();
                }
            }
        } catch (IOException error) {
            return null;
        }
    }
}
