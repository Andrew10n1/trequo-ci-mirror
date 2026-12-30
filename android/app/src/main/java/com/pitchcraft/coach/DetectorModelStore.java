package com.pitchcraft.coach;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * On-device detector model, downloaded on first use and checked against a pinned SHA-256 before it is used.
 * Not bundled in the APK. The hosting URL is a config value: while it is empty the store reports NOT_CONFIGURED
 * and never touches the network. Pure Java apart from the file and HTTP calls.
 */
final class DetectorModelStore {
    private DetectorModelStore() { }

    /** Model file name on device. RF-DETR Small, INT8 dynamic quantisation (Apache-2.0 weights). */
    static final String MODEL_FILE = "rfdetr-small-int8.onnx";
    /** SHA-256 of the exact file, pinned. A download that does not match is deleted. */
    static final String MODEL_SHA256 = "344d1b78b63ac526636e23b0b21c8b77d38e96a2e96ca7df9f413fdd63365a33";
    /** Hosting location. Owner config, deliberately empty until a host is chosen. */
    static final String MODEL_URL = "";

    enum State { NOT_CONFIGURED, MISSING, READY, CHECKSUM_FAILED }

    static State state(File dir) {
        if (MODEL_URL.isEmpty()) return State.NOT_CONFIGURED;
        File f = new File(dir, MODEL_FILE);
        if (!f.isFile()) return State.MISSING;
        try {
            return MODEL_SHA256.equals(sha256(f)) ? State.READY : State.CHECKSUM_FAILED;
        } catch (Exception e) {
            return State.CHECKSUM_FAILED;
        }
    }

    /** One plain line for the screen. Says what is used; never implies detection ran when it did not. */
    static String statusLine(State s) {
        switch (s) {
            case READY: return "On-device detector: model ready (RF-DETR Small, INT8).";
            case MISSING: return "On-device detector: model not downloaded. The demo clip is shown.";
            case CHECKSUM_FAILED: return "On-device detector: the model file failed its checksum and is not used.";
            default: return "On-device detector: not configured. Hosting address not set; the demo clip is shown.";
        }
    }

    static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
        return sb.toString();
    }

    /** Downloads to a temporary file, checks the pinned hash, then renames into place. Returns the state after. */
    /** Hard cap so a wrong/hostile URL cannot fill the disk. The pinned
        INT8 model is far below this; the hash check is the real gate. */
    static final long MAX_DOWNLOAD_BYTES = 128L * 1024L * 1024L; // audit C-23

    static State download(File dir, ProgressListener progress) {
        if (MODEL_URL.isEmpty()) return State.NOT_CONFIGURED;
        if (dir == null) return State.MISSING;
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) return State.MISSING;
        File tmp = new File(dir, MODEL_FILE + ".part");
        File dest = new File(dir, MODEL_FILE);
        HttpURLConnection c = null;
        try {
            URL modelUrl = new URL(MODEL_URL);
            if (!"https".equalsIgnoreCase(modelUrl.getProtocol())) return State.MISSING;
            c = (HttpURLConnection) modelUrl.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            if (c.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return State.MISSING;
            }
            long total = c.getContentLengthLong();
            if (total > MAX_DOWNLOAD_BYTES) return State.MISSING;
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[1 << 16];
                long done = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    done += n;
                    if (done > MAX_DOWNLOAD_BYTES) {
                        out.close();
                        tmp.delete();
                        return State.MISSING;
                    }
                    if (progress != null) progress.onProgress(done, total);
                }
            }
            if (!MODEL_SHA256.equals(sha256(tmp))) {
                tmp.delete();
                return State.CHECKSUM_FAILED;
            }
            // renameTo replaces an existing dest on Android/Linux; deleting
            // dest first left no model at all if the rename then failed.
            if (!tmp.renameTo(dest)) {
                tmp.delete();
                return State.MISSING;
            }
            return State.READY;
        } catch (Exception e) {
            tmp.delete();
            return State.MISSING; // offline or server error: the app keeps working without the detector
        } finally {
            if (c != null) c.disconnect();
        }
    }

    interface ProgressListener {
        void onProgress(long done, long total);
    }
}
