package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.List;

/**
 * Lane 6 (2026-12-22): board phase animation as a real MP4 (H.264 via
 * MediaCodec + MediaMuxer), the export coaches actually send to staff and
 * players. Frames are the board's own phase renders — nothing is
 * interpolated or invented between phases, same honesty rule as the GIF.
 *
 * <p>Byte-buffer input in {@code COLOR_FormatYUV420Flexible}: planes are
 * written through {@link MediaCodec#getInputImage} so row/pixel strides of
 * whatever encoder the device offers are honoured. Each phase is held for
 * {@link #FRAMES_PER_PHASE} frames at {@link #FPS} (one second per phase,
 * matching the GIF delay).
 *
 * <p>Failure is a value, not a crash: any codec/muxer problem returns false,
 * deletes the partial file, and the caller falls back to the GIF with an
 * honest label. No MP4 is ever faked from another format.
 */
final class BoardMp4Export {
    private BoardMp4Export() {}

    static final int FPS = 2;
    static final int FRAMES_PER_PHASE = 2;
    static final int MAX_PHASES = 24;
    private static final long DEQUEUE_TIMEOUT_US = 10_000L;
    private static final int MAX_STALLS = 200;

    /**
     * Encodes phase bitmaps to {@code out}. All bitmaps must share dimensions;
     * odd dimensions are scaled down to even. Returns true only when a
     * complete, muxed MP4 was written. Runs on the caller's (worker) thread;
     * does not recycle the caller's bitmaps.
     */
    static boolean encode(List<Bitmap> phases, File out) {
        if (phases == null || phases.isEmpty() || out == null) return false;
        int count = Math.min(phases.size(), MAX_PHASES);
        Bitmap first = phases.get(0);
        // Failure is a value: a recycled first phase must not throw here,
        // before the try block that converts codec failures to false.
        if (first == null || first.isRecycled()) return false;
        int width = first.getWidth() & ~1;
        int height = first.getHeight() & ~1;
        if (width < 16 || height < 16) return false;

        MediaCodec codec = null;
        MediaMuxer muxer = null;
        boolean muxerStarted = false;
        try {
            MediaFormat format = MediaFormat.createVideoFormat(
                    MediaFormat.MIMETYPE_VIDEO_AVC, width, height);
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            long bitRate = (long) width * height * FPS / 2L;
            format.setInteger(MediaFormat.KEY_BIT_RATE,
                    (int) Math.max(400_000L, Math.min(8_000_000L, bitRate)));
            format.setInteger(MediaFormat.KEY_FRAME_RATE, FPS);
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            muxer = new MediaMuxer(out.getAbsolutePath(),
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

            int trackIndex = -1;
            long frameUs = 1_000_000L / FPS;
            int totalFrames = count * FRAMES_PER_PHASE;
            int inputFrame = 0;
            int stalls = 0;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            boolean outputDone = false;
            int samplesWritten = 0;
            while (!outputDone) {
                if (!inputDone) {
                    int inIndex = codec.dequeueInputBuffer(DEQUEUE_TIMEOUT_US);
                    if (inIndex >= 0) {
                        if (inputFrame < totalFrames) {
                            Bitmap phase = phases.get(inputFrame / FRAMES_PER_PHASE);
                            if (phase == null || phase.isRecycled()) {
                                return fail(codec, muxer, muxerStarted, out);
                            }
                            Image image = codec.getInputImage(inIndex);
                            if (image == null) return fail(codec, muxer, muxerStarted, out);
                            writeFrame(image, phase, width, height);
                            codec.queueInputBuffer(inIndex, 0, 0,
                                    inputFrame * frameUs, 0);
                            inputFrame++;
                        } else {
                            codec.queueInputBuffer(inIndex, 0, 0,
                                    inputFrame * frameUs,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        }
                        stalls = 0;
                    }
                }
                int outIndex = codec.dequeueOutputBuffer(info, DEQUEUE_TIMEOUT_US);
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (muxerStarted) return fail(codec, muxer, muxerStarted, out);
                    trackIndex = muxer.addTrack(codec.getOutputFormat());
                    muxer.start();
                    muxerStarted = true;
                } else if (outIndex >= 0) {
                    ByteBuffer encoded = codec.getOutputBuffer(outIndex);
                    if (encoded != null && info.size > 0 && muxerStarted
                            && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        encoded.position(info.offset);
                        encoded.limit(info.offset + info.size);
                        muxer.writeSampleData(trackIndex, encoded, info);
                        samplesWritten++;
                    }
                    boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    codec.releaseOutputBuffer(outIndex, false);
                    if (eos) outputDone = true;
                    stalls = 0;
                } else if (++stalls > MAX_STALLS) {
                    return fail(codec, muxer, muxerStarted, out);
                }
            }
            if (!muxerStarted || samplesWritten == 0) {
                return fail(codec, muxer, muxerStarted, out);
            }
            muxer.stop();
            muxerStarted = false;
            return out.isFile() && out.length() > 0;
        } catch (Exception | OutOfMemoryError e) {
            return fail(codec, muxer, muxerStarted, out);
        } finally {
            if (codec != null) {
                try { codec.stop(); } catch (Exception ignored) { /* release best-effort */ }
                try { codec.release(); } catch (Exception ignored) { /* release best-effort */ }
            }
            if (muxer != null) {
                try { muxer.release(); } catch (Exception ignored) { /* release best-effort */ }
            }
        }
    }

    private static boolean fail(MediaCodec codec, MediaMuxer muxer,
                                boolean muxerStarted, File out) {
        if (muxer != null && muxerStarted) {
            try { muxer.stop(); } catch (Exception ignored) { /* release best-effort */ }
        }
        if (out != null && out.exists()) out.delete();
        return false;
    }

    /** Copies one phase bitmap into the codec input image, stride-aware. */
    private static void writeFrame(Image image, Bitmap phase, int width, int height) {
        Bitmap scaled = phase;
        if (phase.getWidth() != width || phase.getHeight() != height) {
            scaled = Bitmap.createScaledBitmap(phase, width, height, true);
        }
        try {
            int[] argb = new int[width * height];
            scaled.getPixels(argb, 0, width, 0, 0, width, height);
            Yuv420.Planes planes = Yuv420.fromArgb(argb, width, height);
            Image.Plane[] dst = image.getPlanes();
            copyPlane(planes.y, width, height, dst[0]);
            copyPlane(planes.u, width / 2, height / 2, dst[1]);
            copyPlane(planes.v, width / 2, height / 2, dst[2]);
        } finally {
            if (scaled != phase) scaled.recycle();
        }
    }

    private static void copyPlane(byte[] src, int w, int h, Image.Plane plane) {
        ByteBuffer buffer = plane.getBuffer();
        int rowStride = plane.getRowStride();
        int pixelStride = plane.getPixelStride();
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                buffer.put(row * rowStride + col * pixelStride, src[row * w + col]);
            }
        }
    }
}
