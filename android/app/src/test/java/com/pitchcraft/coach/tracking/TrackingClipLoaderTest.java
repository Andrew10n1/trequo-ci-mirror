package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;

/**
 * The bundled demo clip: real file in assets/tracking/, produced by
 * tools/make-demo-clip.py, loaded through {@link TrackingClipLoader} and
 * measured with the shipped analytics. Regenerate the asset and this test
 * still holds, because every expected number is derived from the generator's
 * rules (synthetic label, shot segment, extrapolated stretch, sparse writes).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingClipLoaderTest {

    @Test
    public void bundledDemoClipLoadsAndSatisfiesTheContract() {
        org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup();
        Context context = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).get();

        // Robolectric serves this module's assets: the demo clip must be there.
        PitchReplayClip.Clip clip = TrackingClipLoader.loadBundledDemo(context);
        assertNotNull("assets/" + TrackingClipLoader.DEMO_ASSET
                + " is missing; run tools/make-demo-clip.py", clip);

        // The contract the reader enforces, on the real bundled file.
        assertEquals(PitchReplayClip.CONTRACT, clip.contract);
        assertEquals(25.0, clip.fps, 1e-9);
        assertEquals(90, clip.nFrames);
        assertEquals(105.0, clip.pitch.lengthMeters, 1e-9);
        assertEquals(68.0, clip.pitch.widthMeters, 1e-9);
        assertTrue(clip.honestyLabel().startsWith(PitchReplayClip.TRACKING_DATA_KIND));
        // The generator's source line must survive: this is synthetic data.
        assertTrue(clip.honestyLabel() + " / " + clip.source,
                clip.source.contains("Synthetic"));
        assertTrue(clip.provenanceNote().contains("extrapolated"));
    }

    @Test
    public void demoClipAnalyticsSkipTheShotSegment() {
        org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup();
        Context context = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).get();
        PitchReplayClip.Clip clip = TrackingClipLoader.loadBundledDemo(context);
        assertNotNull(clip);

        TrackingAnalytics.PossessionSummary possession =
                TrackingAnalytics.possession(clip.frames, clip.match, clip::usable);
        // Frames 60..89 are the producer's shot segment; the generator writes
        // 81 of 90 frames and drops 3 inside the shot (69, 79, 89), so 27 of
        // the written frames are skipped, never 30.
        assertEquals(27, possession.skippedFrames);
        for (TrackingAnalytics.PossessionFrame reading : possession.frames) {
            assertTrue(reading.frameIndex + " must be inside a usable segment",
                    clip.usable(reading.frameIndex));
        }
        // The ball rides with track 7 inside the 2.5 m radius, so home owns it.
        assertTrue(possession.homeFrames > 0);
        assertTrue(heatmapIsNonEmpty(clip));
    }

    private static boolean heatmapIsNonEmpty(PitchReplayClip.Clip clip) {
        TrackingAnalytics.Heatmap heatmap =
                TrackingAnalytics.heatmap(clip.frames, clip.match, clip::usable);
        return heatmap.homeSamples > 0 && heatmap.awaySamples > 0;
    }

    @Test
    public void missingAssetAnswersNullNotInventedData() {
        org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup();
        Context context = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).get();
        assertNull(TrackingClipLoader.loadAsset(context, "tracking/does-not-exist.json.gz"));
    }

    @Test
    public void corruptFileAnswersNullNotInventedData() throws Exception {
        org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup();
        Context context = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).get();

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(buffer)) {
            gzip.write("{not the contract}".getBytes(StandardCharsets.UTF_8));
        }
        // A wrong-contract file fails with a reason through the reader and can
        // never come back as a clip: the loader parses only through
        // PitchReplayClip.parse, so an unreadable asset degrades to the
        // honest "no clip" state rather than invented data.
        File corrupt = new File(context.getCacheDir(), "corrupt.json.gz");
        try (FileOutputStream out = new FileOutputStream(corrupt)) {
            out.write(buffer.toByteArray());
        }
        try (java.io.FileInputStream in = new java.io.FileInputStream(corrupt)) {
            assertThrowsContract(() -> PitchReplayClip.read(in, true));
        }
        assertNull(TrackingClipLoader.loadAsset(context, "tracking/nothing-here.json.gz"));
    }

    private static void assertThrowsContract(ThrowingRunnable read) {
        try {
            read.run();
            throw new AssertionError("expected ClipFormatException");
        } catch (PitchReplayClip.ClipFormatException expected) {
            // the loader's contract: fail with a reason, never with invented data
        } catch (java.io.IOException unexpected) {
            throw new AssertionError("read failed before the contract check", unexpected);
        }
    }

    private interface ThrowingRunnable {
        void run() throws java.io.IOException;
    }
}
