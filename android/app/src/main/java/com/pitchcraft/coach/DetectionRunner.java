package com.pitchcraft.coach;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.File;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs the detector on an imported clip: frame at each sample time, 2x2 tiles through RF-DETR Small INT8,
 * merge, pitch mask and tracker, then stores the replay clip. Blocking; call it off the main thread.
 * Not run on a device yet: no emulator is available in this environment.
 */
final class DetectionRunner {
    interface Progress { void onProgress(double fraction); }

    static final int INPUT = 512;
    static final double SCORE_THRESHOLD = 0.35;
    private static final double TILE_NMS = 0.5;
    private static final int TILE_OVERLAP = 64;

    private DetectionRunner() { }

    /**
     * @param corners pitch corners as normalised x,y pairs: top-left, top-right, bottom-right, bottom-left
     * @param fps     analysis rate in samples per second of video
     * @param cancel  checked before each sample; when set, nothing is stored and CancellationException is thrown
     */
    static void run(Context context, Uri video, double[] corners, double fps, AtomicBoolean cancel,
                    Progress progress) throws Exception {
        File dir = context.getFilesDir();
        if (DetectorModelStore.state(dir) != DetectorModelStore.State.READY) {
            throw new IllegalStateException("detector model is not installed");
        }
        // C-06: ONNX is compileOnly while the detector is dormant; fail
        // with words, not NoClassDefFoundError, if ever reached unshipped.
        try {
            Class.forName("ai.onnxruntime.OrtEnvironment");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(
                    "detector runtime is not shipped in this build");
        }
        PitchCornerCalibration pitch = PitchCornerCalibration.fromCorners(corners);
        if (pitch == null) throw new IllegalArgumentException("pitch corners are not a valid quadrilateral");

        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        OrtEnvironment env = OrtEnvironment.getEnvironment();
        try (OrtSession session = env.createSession(new File(dir, DetectorModelStore.MODEL_FILE).getPath(),
                new OrtSession.SessionOptions())) {
            retriever.setDataSource(context, video);
            long durationUs = Long.parseLong(retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION)) * 1000L;
            int w = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            int h = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            int tileW = (w + 1) / 2 + TILE_OVERLAP;
            int tileH = (h + 1) / 2 + TILE_OVERLAP;
            List<Long> times = DetectionFrameSchedule.sampleTimesUs(durationUs, fps);

            DetectionPipeline.State state = new DetectionPipeline.State();
            List<DetectionReplay.Frame> frames = new ArrayList<>();
            for (int i = 0; i < times.size(); i++) {
                if (cancel.get()) throw new CancellationException("analysis cancelled");
                Bitmap bmp = retriever.getFrameAtTime(times.get(i), MediaMetadataRetriever.OPTION_CLOSEST);
                if (bmp != null) {
                    int[] argb = new int[bmp.getWidth() * bmp.getHeight()];
                    bmp.getPixels(argb, 0, bmp.getWidth(), 0, 0, bmp.getWidth(), bmp.getHeight());
                    int fw = bmp.getWidth();
                    int fh = bmp.getHeight();
                    bmp.recycle();
                    int[] rgb = DetectionFrames.toRgb(argb);
                    List<DetectorPrePost.Det> dets = detectFrame(session, env, rgb, fw, fh, tileW, tileH);
                    List<double[]> colours = new ArrayList<>();
                    for (DetectorPrePost.Det d : dets) colours.add(TeamColours.torsoMean(rgb, fw, fh, d.box));
                    frames.add(DetectionReplay.frame(state, i, dets, colours, pitch, fw, fh));
                }
                progress.onProgress(DetectionFrameSchedule.progress(i + 1, times.size()));
            }
            String json = DetectionReplay.toClipJson(frames, pitch, w, h, fps);
            DetectionReplay.store(dir, json);
        } finally {
            retriever.release();
        }
    }

    /** Tiles one frame, runs the model on each tile, and merges the person detections in frame pixels. */
    static List<DetectorPrePost.Det> detectFrame(OrtSession session, OrtEnvironment env, int[] rgb, int w, int h,
                                                 int tileW, int tileH) throws Exception {
        List<DetectorTiling.Det> all = new ArrayList<>();
        for (int[] o : DetectorTiling.origins(w, h, tileW, tileH)) {
            int cw = Math.min(tileW, w - o[0]);
            int ch = Math.min(tileH, h - o[1]);
            int[] crop = DetectionFrames.crop(rgb, w, o[0], o[1], cw, ch);
            float[] input = DetectorPrePost.preprocess(crop, cw, ch, INPUT);
            try (OnnxTensor t = OnnxTensor.createTensor(env, FloatBuffer.wrap(input),
                         new long[] {1, 3, INPUT, INPUT});
                 OrtSession.Result out = session.run(Collections.singletonMap("input", t))) {
                float[][][] boxes = (float[][][]) out.get(0).getValue();
                float[][][] logits = (float[][][]) out.get(1).getValue();
                List<DetectorTiling.Det> tile = new ArrayList<>();
                for (DetectorPrePost.Det d : DetectorPrePost.decodePersons(boxes[0], logits[0], cw, ch,
                        SCORE_THRESHOLD)) {
                    tile.add(new DetectorTiling.Det(d.box, d.score));
                }
                all.addAll(DetectorTiling.shift(tile, o[0], o[1]));
            }
        }
        List<DetectorPrePost.Det> out = new ArrayList<>();
        for (DetectorTiling.Det d : DetectorTiling.nms(all, TILE_NMS)) {
            out.add(new DetectorPrePost.Det(d.box, d.score));
        }
        return out;
    }
}
