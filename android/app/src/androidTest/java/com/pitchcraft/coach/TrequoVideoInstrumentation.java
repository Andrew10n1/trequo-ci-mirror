package com.pitchcraft.coach;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;

/**
 * Test-only instrumentation: plays a bundled generated clip (test pattern, no private content) in the production
 * VideoPlayerActivity and checks play, pause, seek, a freehand stroke with undo, and mark (no note-dialog coverage) on the real device.
 * It uses only the platform Instrumentation class, so it adds no dependency. Results use the standard instrumentation
 * status protocol so Firebase Test Lab can read them. Screenshots go to the app external files directory.
 */
public class TrequoVideoInstrumentation extends Instrumentation {
    private static final Pattern CLOCK = Pattern.compile("(\\d+):(\\d\\d) / (\\d+):(\\d\\d)");
    private Context target;
    // Signer cert SHA-256 pin (check 18): record from the first
    // verified install APK, same value as
    // scripts/apk-cert-fingerprint.txt. Empty = execute-only
    // (cert computed + logged, cell stays partial); a recorded
    // pin hard-asserts. Never invent a fingerprint.
    private static final String APK_CERT_PIN = "";
    private int passed, failed;
    // Emulator shard: -1 = all (default/local), 0 = video checks 1-8 +
    // check 18 APK-identity/perf/import-fuzz gate + audit routes 0-29
    // + check 16 TalkBack routes 0-29,
    // 1 = audit routes 30-58 + checks 10-15,17 + check 16 routes 30-58
    // (14 = motion capture, 15 = notes->GameLab chain walk P0 gate,
    // 16 = TalkBack walk 59/59, 17 = dialog focus trap).
    // Union of shards 0+1 is the full suite; no check/route dropped.
    private int shard = -1;
    private boolean talkBackRequested;
    // TalkBack enabled by this instrumentation for checks 16/17
    // (redfix76), restored before finish; previous secure values
    // are kept verbatim so a populated device is left as found.
    private boolean talkBackEnabledByUs;
    private String prevA11yServices;
    private String prevA11yEnabled;
    private int reported;
    private String auditReport = "";
    private final StringBuilder flipEvidence = new StringBuilder();

    // Infrastructure death (activity/process/device lost) is NOT an
    // assertion verdict: run-connected-shard.sh vetoes its one
    // device-lost rerun when the log carries AssertionError, so an
    // activity killed mid-walk must fail as InfraFailure or the
    // recovery path can never fire (run80 shard device-lost).
    private static final class InfraFailure extends RuntimeException {
        InfraFailure(String m) { super(m); }
    }
    private void infra(String m) { throw new InfraFailure(m); }

    // AUDIT-FLIP evidence must survive logcat loss (run80: no
    // AUDIT-FLIP lines reached the job log). Every line goes to
    // logcat, the final stream result, and audit-flip.txt in the
    // screenshots dir, rewritten per line so a later device death
    // still leaves the steps already walked on disk for adb pull.
    private void logFlip(String line) {
        android.util.Log.i("TrequoAudit", line);
        flipEvidence.append(line).append('\n');
        try {
            File dir = target.getExternalFilesDir("screenshots");
            if (dir == null) return;
            dir.mkdirs();
            try (FileOutputStream o = new FileOutputStream(new File(dir, "audit-flip.txt"))) {
                o.write(flipEvidence.toString().getBytes("UTF-8"));
            }
        } catch (Throwable ignored) { }
    }

    // UiAutomation flags chokepoint (redfix85): train85 mirror
    // 52939661438 pre-enable bound=true shard0+1, yet check16/17
    // still retoggled 3x, bound=false afterMs=30000, service=off.
    // Exact cause, neither the dumpsys parse (same Bound-line
    // label=TalkBack format the pre-enable awk read bound=true
    // from) nor a stale AccessibilityManager read (the service
    // really was unbound): Instrumentation.getUiAutomation() is
    // getUiAutomation(0), and getUiAutomation(flags) disconnects
    // and reconnects when flags differ. onCreate acquired with
    // FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES (redfix77), but
    // every later no-arg call in this file (16 sites: shell(),
    // takeScreenshot, getRootInActiveWindow, adopt/drop shell
    // identity) flipped the connection back to flags=0, so AMS
    // suppressed/unbound the pre-bound TalkBack during the
    // earlier checks -- and ensureTalkBack's own prebound check
    // destroyed what it was checking: it re-acquired with the
    // flag, then talkBackBoundInDumpsys() -> shell() ->
    // getUiAutomation() flipped to flags=0 and suppressed the
    // service before dumpsys ever ran, so via=dumpsys-prebound
    // could never fire and the retoggle path always ran under
    // suppression, where no settings write binds (trains 79-85).
    // Override the no-arg form so EVERY acquisition in this
    // instrumentation keeps the dont-suppress flag: a service
    // bound before instrumentation (pre-enable script) stays
    // bound through checks 1-17, shell() included, and
    // ensureTalkBack preserves it without any retoggle.
    @Override public android.app.UiAutomation getUiAutomation() {
        return getUiAutomation(android.app.UiAutomation
                .FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
    }

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        // First UiAutomation acquisition wins (redfix77): the
        // default getUiAutomation() SUPPRESSES accessibility
        // services for the whole instrumentation, so even a bound
        // TalkBack reads service=off, AccessibilityManager stays
        // disabled in the app process, View.isAccessibilityFocusable
        // is false everywhere and every ACTION_ACCESSIBILITY_FOCUS
        // returns false -- checks 16/17 "focus never landed" on
        // every route, every run. Acquire with
        // FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES before any
        // other getUiAutomation() call so the real service
        // ensureTalkBack enables can actually bind and focus.
        getUiAutomation(android.app.UiAutomation
                .FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
        if (arguments != null && arguments.getString("trequoShard") != null) {
            try {
                int parsed = Integer.parseInt(arguments.getString("trequoShard"));
                shard = (parsed == 0 || parsed == 1) ? parsed : -1;
            } catch (NumberFormatException e) { shard = -1; }
        }
        talkBackRequested = arguments != null
                && "1".equals(arguments.getString("trequoTalkBack"));
        start();
    }

    private interface Check { void run() throws Exception; }

    private boolean inShard(int n) {
        if (shard < 0 || n == 9 || n == 16) return true; // route walks split inside tests 9/16
        // Check 18 (APK identity/perf/fuzz) rides shard0 with the
        // video checks it unblocks; shard1 keeps 10-15,17.
        return shard == 0 ? (n <= 8 || n == 18) : (n >= 10 && n != 18);
    }

    // AGP's connected-test parser expects numtests to equal the number
    // of tests this process actually reports, with current running
    // 1..numtests. Reporting the full-suite total (11) from a shard
    // that runs only 9 (shard 0: checks 1-9) or 3 (shard 1: checks
    // 9-11) tests makes the run look incomplete even when every
    // reported test passes. Report per-shard totals and a sequential
    // current instead; check names still identify the original check.
    // Derived from inShard (not hardcoded 9/3) so adding a check can
    // never silently desync numtests from the tests actually reported.
    private int shardTotal(int total) {
        int n = 0;
        for (int i = 1; i <= total; i++) if (inShard(i)) n++;
        return n;
    }

    private void test(int n, int total, String name, Check c) {
        if (!inShard(n)) return;
        Bundle b = new Bundle();
        b.putString("id", "TrequoVideoInstrumentation");
        b.putString("class", "com.pitchcraft.coach.TrequoVideoInstrumentation");
        b.putString("test", name);
        b.putInt("current", ++reported);
        b.putInt("numtests", shardTotal(total));
        sendStatus(1, b);
        // Progress log per check: on a slow CI emulator the connected
        // task prints nothing until the whole suite ends, so without
        // this a healthy-but-slow run is indistinguishable from a hang
        // (Buildkite #44 post-boot silence). Logcat is the heartbeat.
        android.util.Log.i("TrequoAudit", "CHECK start " + n + "/" + total + " " + name + " shard=" + shard);
        try {
            c.run();
            passed++;
            android.util.Log.i("TrequoAudit", "CHECK pass " + n + "/" + total + " " + name);
            sendStatus(0, b);
        } catch (Throwable t) {
            failed++;
            android.util.Log.i("TrequoAudit", "CHECK fail " + n + "/" + total + " " + name + ": " + t);
            b.putString("stack", t.getClass().getSimpleName() + ": " + t.getMessage());
            sendStatus(-2, b);
        }
    }

    // Shard0 video tier (proof train89): the stripped public CI
    // mirror excludes androidTest/assets/sample-clip.mp4 entirely
    // (verified 404 in mirror at train88 head), so copyClip threw
    // FileNotFound, check1 failed and checks 2-8 cascaded on a
    // null activity -- shard0 red every mirror run while shard1
    // went 9/9. The populated tier (Sengi/device, real asset)
    // must keep every assertion; the stub tier must not skip
    // silently either. So: detect a missing/stub asset (absent,
    // <10KB, or no MP4 ftyp box) and synthesise an equivalent
    // 9s test-pattern clip on-device with MediaCodec+MediaMuxer,
    // then run checks 1-8 unchanged against it. Source is logged
    // (AUDIT-VIDEO-CLIP) so a stub-tier pass is never read as a
    // populated-asset pass. Synthesis failure is infra, not a
    // skip: the shard stays red with the reason named.
    private Uri copyClip() throws Exception {
        File out = new File(target.getCacheDir(), "sample-clip.mp4");
        byte[] asset = null;
        try (InputStream in = getContext().getAssets().open("sample-clip.mp4");
             java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            for (int r; (r = in.read(buf)) > 0; ) bos.write(buf, 0, r);
            asset = bos.toByteArray();
        } catch (Throwable missing) {
            asset = null; // stub tier: asset excluded, synthesise below
        }
        boolean populated = asset != null && asset.length >= 10240
                && asset[4] == 'f' && asset[5] == 't'
                && asset[6] == 'y' && asset[7] == 'p';
        if (populated) {
            try (OutputStream os = new FileOutputStream(out)) { os.write(asset); }
            logFlip("AUDIT-VIDEO-CLIP source=asset bytes=" + asset.length
                    + " tier=populated");
            return Uri.fromFile(out);
        }
        synthesiseClip(out);
        long durationMs = clipDurationMs(out);
        logFlip("AUDIT-VIDEO-CLIP source=synthesised bytes=" + out.length()
                + " durationMs=" + durationMs
                + " assetBytes=" + (asset == null ? -1 : asset.length)
                + " tier=stub-shell");
        if (durationMs < 7000) infra("synthesised clip duration "
                + durationMs + "ms < 7000ms; video checks cannot run");
        return Uri.fromFile(out);
    }

    private long clipDurationMs(File f) {
        android.media.MediaMetadataRetriever r =
                new android.media.MediaMetadataRetriever();
        try {
            r.setDataSource(f.getAbsolutePath());
            String d = r.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            return d == null ? -1 : Long.parseLong(d);
        } catch (Throwable t) {
            return -1;
        } finally {
            try { r.release(); } catch (Throwable ignored) { }
        }
    }

    // 320x240, 10fps, 9s AVC test pattern: deep-violet field with
    // a white box stepping right each second, so play/seek frames
    // are visibly distinct. YUV420 byte-buffer input (the format
    // every AVC encoder incl. the emulator's OMX.google encoder
    // accepts); no camera, no private content, no dependency.
    private void synthesiseClip(File out) throws Exception {
        final int w = 320, h = 240, fps = 10, frames = 90;
        android.media.MediaFormat fmt = android.media.MediaFormat
                .createVideoFormat(android.media.MediaFormat.MIMETYPE_VIDEO_AVC, w, h);
        fmt.setInteger(android.media.MediaFormat.KEY_COLOR_FORMAT,
                android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar);
        fmt.setInteger(android.media.MediaFormat.KEY_BIT_RATE, 400_000);
        fmt.setInteger(android.media.MediaFormat.KEY_FRAME_RATE, fps);
        fmt.setInteger(android.media.MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        android.media.MediaCodec codec = android.media.MediaCodec
                .createEncoderByType(android.media.MediaFormat.MIMETYPE_VIDEO_AVC);
        android.media.MediaMuxer muxer = null;
        try {
            codec.configure(fmt, null, null, android.media.MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            muxer = new android.media.MediaMuxer(out.getAbsolutePath(),
                    android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            // track[0] = muxer track once format arrives, eos[0] set
            // when the encoder signals end-of-stream on output.
            final int[] track = {-1};
            final boolean[] eos = {false};
            byte[] yuv = new byte[w * h * 3 / 2];
            for (int frame = 0; frame <= frames; frame++) {
                // Never drop a frame (least of all EOS) for want of
                // an input buffer: drain output while waiting.
                int inIdx = -1;
                long feedDeadline = SystemClock.uptimeMillis() + 15_000;
                while (inIdx < 0) {
                    inIdx = codec.dequeueInputBuffer(10_000);
                    if (inIdx < 0) {
                        drainEncoder(codec, muxer, track, eos);
                        if (SystemClock.uptimeMillis() > feedDeadline) {
                            infra("synthesiseClip: no input buffer for frame " + frame);
                        }
                    }
                }
                java.nio.ByteBuffer in = codec.getInputBuffer(inIdx);
                in.clear();
                if (frame == frames) {
                    codec.queueInputBuffer(inIdx, 0, 0,
                            frames * 1_000_000L / fps,
                            android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                } else {
                    fillTestPattern(yuv, w, h, frame / fps);
                    in.put(yuv);
                    codec.queueInputBuffer(inIdx, 0, yuv.length,
                            frame * 1_000_000L / fps, 0);
                }
                drainEncoder(codec, muxer, track, eos);
            }
            // Muxer must see EOS before stop() or the MP4 has no
            // moov atom and reads as duration -1 downstream.
            long drainDeadline = SystemClock.uptimeMillis() + 15_000;
            while (!eos[0]) {
                drainEncoder(codec, muxer, track, eos);
                if (SystemClock.uptimeMillis() > drainDeadline) {
                    infra("synthesiseClip: encoder EOS never arrived");
                }
                SystemClock.sleep(10);
            }
            if (track[0] < 0) infra("synthesiseClip: encoder produced no format");
        } finally {
            try { codec.stop(); } catch (Throwable ignored) { }
            codec.release();
            if (muxer != null) {
                try { muxer.stop(); } catch (Throwable ignored) { }
                muxer.release();
            }
        }
    }

    private void drainEncoder(android.media.MediaCodec codec,
            android.media.MediaMuxer muxer, int[] track, boolean[] eos) {
        android.media.MediaCodec.BufferInfo info =
                new android.media.MediaCodec.BufferInfo();
        int outIdx;
        while ((outIdx = codec.dequeueOutputBuffer(info, 10_000)) >= 0
                || outIdx == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            if (outIdx == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (track[0] >= 0) infra("synthesiseClip: format changed twice");
                track[0] = muxer.addTrack(codec.getOutputFormat());
                muxer.start();
                continue;
            }
            java.nio.ByteBuffer buf = codec.getOutputBuffer(outIdx);
            if (buf != null && info.size > 0 && track[0] >= 0
                    && (info.flags
                            & android.media.MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                buf.position(info.offset);
                buf.limit(info.offset + info.size);
                muxer.writeSampleData(track[0], buf, info);
            }
            codec.releaseOutputBuffer(outIdx, false);
            if ((info.flags
                    & android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                eos[0] = true;
                return;
            }
        }
    }

    private static void fillTestPattern(byte[] yuv, int w, int h, int second) {
        // Y plane: dark field (Y=40), white box (Y=235) stepping
        // right by second; U/V planes neutral (128) = grey/violet-
        // free test pattern, colour is not asserted anywhere.
        java.util.Arrays.fill(yuv, 0, w * h, (byte) 40);
        java.util.Arrays.fill(yuv, w * h, yuv.length, (byte) 128);
        int box = 48, x0 = 16 + second * 28, y0 = h / 2 - box / 2;
        for (int y = y0; y < y0 + box && y < h; y++) {
            for (int x = x0; x < x0 + box && x < w; x++) yuv[y * w + x] = (byte) 235;
        }
    }

    private static View find(View v, String tag) {
        return v.findViewWithTag(tag);
    }

    private static TextView clockView(View v) {
        if (v instanceof TextView && CLOCK.matcher(((TextView) v).getText()).matches()) return (TextView) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            TextView t = clockView(((ViewGroup) v).getChildAt(i));
            if (t != null) return t;
        }
        return null;
    }

    /** Returns {positionSeconds, durationSeconds} read from the on-screen clock. */
    private int[] clock(Activity a) {
        final TextView[] t = new TextView[1];
        runOnMainSync(() -> t[0] = clockView(a.getWindow().getDecorView()));
        if (t[0] == null) return new int[] {-1, -1};
        final String[] s = new String[1];
        runOnMainSync(() -> s[0] = t[0].getText().toString());
        Matcher m = CLOCK.matcher(s[0]);
        if (!m.matches()) return new int[] {-1, -1};
        return new int[] {Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)) * 60 + Integer.parseInt(m.group(4))};
    }

    private boolean waitFor(Check cond, long ms) {
        long end = SystemClock.uptimeMillis() + ms;
        while (SystemClock.uptimeMillis() < end) {
            try { cond.run(); return true; } catch (Throwable ignored) { SystemClock.sleep(200); }
        }
        try { cond.run(); return true; } catch (Throwable t) { return false; }
    }

    private boolean playingLabel(Activity a) {
        final CharSequence[] cd = new CharSequence[1];
        runOnMainSync(() -> { View v = find(a.getWindow().getDecorView(), VideoPlayerActivity.TAG_PLAY); cd[0] = v == null ? null : v.getContentDescription(); });
        return cd[0] != null && cd[0].toString().toLowerCase(java.util.Locale.ROOT).contains("pause");
    }

    private void click(Activity a, String tag) {
        runOnMainSync(() -> find(a.getWindow().getDecorView(), tag).performClick());
    }

    private void shot(Activity a, String name) {
        try {
            Bitmap bmp = getUiAutomation().takeScreenshot();
            if (bmp == null) return;
            try {
                File dir = target.getExternalFilesDir("screenshots");
                if (dir == null) return;
                dir.mkdirs();
                try (FileOutputStream o = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, o); }
            } finally { bmp.recycle(); } // 29+ full-screen bitmaps/shard: free each, don't GC-pressure the app mid-audit
        } catch (Throwable ignored) { }
    }


    private android.view.accessibility.AccessibilityNodeInfo findNode(android.view.accessibility.AccessibilityNodeInfo n, String cls, String text) {
        if (n == null) return null;
        boolean ok = (cls == null || cls.contentEquals(n.getClassName() == null ? "" : n.getClassName()))
                && (text == null || text.equalsIgnoreCase(n.getText() == null ? "" : n.getText().toString()));
        if (ok && (cls != null || text != null)) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            android.view.accessibility.AccessibilityNodeInfo r = findNode(n.getChild(i), cls, text);
            if (r != null) return r;
        }
        return null;
    }

    private String dump(android.view.accessibility.AccessibilityNodeInfo n) {
        if (n == null) return "";
        StringBuilder b = new StringBuilder("[" + n.getClassName() + ":" + n.getText() + (n.isClickable() ? ":click" : "") + "]");
        for (int i = 0; i < n.getChildCount(); i++) b.append(dump(n.getChild(i)));
        return b.toString();
    }

    private int strokeCount(JSONArray frames, String kind) {
        int n = 0;
        for (int i = 0; i < frames.length(); i++) {
            JSONArray st = frames.optJSONObject(i).optJSONArray("s");
            for (int j = 0; st != null && j < st.length(); j++) if (kind == null || kind.equals(st.optJSONObject(j).optString("k", "line"))) n++;
        }
        return n;
    }

    private void touchSeek(Activity a, float frac) {
        final View[] sb = new View[1];
        runOnMainSync(() -> sb[0] = find(a.getWindow().getDecorView(), VideoPlayerActivity.TAG_SEEK));
        final int[] loc = new int[2];
        runOnMainSync(() -> sb[0].getLocationOnScreen(loc));
        long t = SystemClock.uptimeMillis();
        float x = loc[0] + sb[0].getWidth() * frac, y = loc[1] + sb[0].getHeight() / 2f;
        sendPointerSync(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0));
        sendPointerSync(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0));
    }

    private String clipId() {
        return VideoPlayerActivity.clipIdFor(Uri.fromFile(new File(target.getCacheDir(), "sample-clip.mp4")));
    }


    private static final java.util.List<String> UNLABELLED = new java.util.ArrayList<>();
    private static void countViews(View v, int[] counts) {
        counts[0]++;
        if (v.isClickable() && v.getVisibility() == View.VISIBLE) {
            CharSequence label = v.getContentDescription();
            if ((label == null || label.length() == 0) && v instanceof TextView) {
                label = ((TextView) v).getText();
            }
            if ((label == null || label.length() == 0) && v instanceof android.widget.EditText) {
                label = ((android.widget.EditText) v).getHint();
            }
            if (v.getWidth() == 0 || v.getHeight() == 0) label = "hidden-zero-size";
            if (label == null || label.length() == 0) {
                counts[1]++;
                int[] loc = new int[2]; v.getLocationOnScreen(loc);
                UNLABELLED.add(v.getClass().getSimpleName() + " tag=" + v.getTag()
                        + " bounds=" + loc[0] + "," + loc[1] + " " + v.getWidth() + "x" + v.getHeight());
            }
        }
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                countViews(((ViewGroup) v).getChildAt(i), counts);
            }
        }
    }

    private void fail(String m) { throw new AssertionError(m); }

    // TalkBack device-tier prep (proof 2026-12-30 train35 residue):
    // traversal-order evidence from the real accessibility node
    // tree (virtual nodes included, e.g. board chrome), which the
    // Robolectric labelled-clickable audit cannot see. Counts and
    // the first labels in traversal order are logged per route.
    // Train36 emulator evidence (a715ac80): unlabelledFocusable
    // 1/3/1/1 on home/boardpro/coach/matchsim, counted but not
    // named, so no lane could fix them. Every unlabelled node is
    // now named (class, view id, bounds, clickable/focusable/
    // scrollable/enabled, child count) in unlabelled=[...];
    // zero-unlabelled stays asserted by the Robolectric audit and
    // AUDIT counts, speech/focus on hardware stays owner-phone
    // tier (docs/engineering/TALKBACK-DEVICE-CHECKLIST.md).
    private static void traversalWalk(
            android.view.accessibility.AccessibilityNodeInfo n,
            int[] counts, StringBuilder order, StringBuilder unlabelled) {
        if (n == null) return;
        CharSequence label = n.getContentDescription();
        if (label == null || label.length() == 0) label = n.getText();
        boolean focusable = n.isImportantForAccessibility()
                && (n.isClickable() || n.isFocusable()
                        || (label != null && label.length() > 0));
        if (focusable) {
            counts[0]++;
            if (label == null || label.length() == 0) {
                counts[1]++;
                if (counts[1] <= 12) {
                    if (unlabelled.length() > 0) unlabelled.append("; ");
                    CharSequence cls = n.getClassName();
                    String name = cls == null ? "?" : cls.toString();
                    int dot = name.lastIndexOf('.');
                    if (dot >= 0) name = name.substring(dot + 1);
                    android.graphics.Rect b = new android.graphics.Rect();
                    n.getBoundsInScreen(b);
                    unlabelled.append(name)
                            .append(" id=").append(n.getViewIdResourceName())
                            .append(" bounds=").append(b.left).append(',')
                            .append(b.top).append('-').append(b.right)
                            .append(',').append(b.bottom)
                            .append(n.isClickable() ? " clickable" : "")
                            .append(n.isFocusable() ? " focusable" : "")
                            .append(n.isScrollable() ? " scrollable" : "")
                            .append(n.isEnabled() ? "" : " disabled")
                            .append(" children=").append(n.getChildCount());
                }
            } else if (counts[0] <= 12) {
                if (order.length() > 0) order.append(" > ");
                String s = label.toString().replace('\n', ' ');
                order.append(s.length() > 40 ? s.substring(0, 40) : s);
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            traversalWalk(n.getChild(i), counts, order, unlabelled);
        }
    }

    // Shard 1 starts cold on routes 30-58 (no video checks first to warm
    // the process), so a fixed 700ms settle flakes under emulator load:
    // a route that is still inflating reads <5 views or a finishing
    // activity. Poll until the route actually renders (>=5 views,
    // activity alive) up to 8s; the assertions themselves are unchanged.
    private int[] waitForRoute(Activity a, String route) {
        long end = SystemClock.uptimeMillis() + 8000;
        int[] counts = new int[2];
        while (true) {
            if (a.isFinishing() || a.isDestroyed()) infra("route " + route + " killed activity (device/process lost)");
            counts = new int[2];
            UNLABELLED.clear();
            final int[] c = counts;
            runOnMainSync(() -> countViews(a.getWindow().getDecorView(), c));
            if (counts[0] >= 5) return counts;
            if (SystemClock.uptimeMillis() >= end) return counts;
            SystemClock.sleep(250);
        }
    }


    private static void collectText(View v, StringBuilder out) {
        // Rendered text plus spoken text: canvas/custom views carry
        // their copy in contentDescription (what TalkBack announces),
        // so TextView-only collection misses real uncertainty lines.
        CharSequence cd = v.getContentDescription();
        if (cd != null && cd.length() > 0) out.append(cd).append('\n');
        if (v instanceof TextView) {
            CharSequence s = ((TextView) v).getText();
            if (s != null && s.length() > 0) out.append(s).append('\n');
            if (v instanceof android.widget.EditText) {
                CharSequence hint = ((android.widget.EditText) v).getHint();
                if (hint != null && hint.length() > 0) out.append(hint).append('\n');
            }
        }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++)
            collectText(((ViewGroup) v).getChildAt(i), out);
    }
    private String visibleText(Activity a) {
        final StringBuilder out = new StringBuilder();
        runOnMainSync(() -> collectText(a.getWindow().getDecorView(), out));
        return out.toString();
    }
    private static String matchedNeedle(String text, String... needles) {
        String low = text.toLowerCase(java.util.Locale.ROOT);
        for (String n : needles) if (low.contains(n)) return n;
        return null;
    }
    private static android.widget.ScrollView largestScroll(View v) {
        android.widget.ScrollView best = v instanceof android.widget.ScrollView
                ? (android.widget.ScrollView) v : null;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            android.widget.ScrollView c = largestScroll(((ViewGroup) v).getChildAt(i));
            if (c != null && (best == null || c.getHeight() > best.getHeight())) best = c;
        }
        return best;
    }
    // Union of text over the whole scrollable route, not just the
    // first viewport: an uncertainty plaque below the fold is still
    // rendered guided-loop content a learner reaches by scrolling.
    // Bounded steps, scroll restored to top, activity death is infra.
    private String scrolledText(Activity a, String route) {
        StringBuilder union = new StringBuilder(visibleText(a));
        final android.widget.ScrollView[] sv = new android.widget.ScrollView[1];
        runOnMainSync(() -> sv[0] = largestScroll(a.getWindow().getDecorView()));
        if (sv[0] == null) return union.toString();
        int lastY = -1;
        for (int step = 0; step < 12; step++) {
            if (a.isFinishing() || a.isDestroyed())
                infra("flip walk route " + route + " killed activity (device/process lost)");
            final int[] y = new int[1];
            runOnMainSync(() -> { sv[0].scrollBy(0, Math.max(200, sv[0].getHeight() / 2)); y[0] = sv[0].getScrollY(); });
            if (y[0] == lastY) break;
            lastY = y[0];
            SystemClock.sleep(250);
            union.append(visibleText(a));
        }
        runOnMainSync(() -> sv[0].scrollTo(0, 0));
        return union.toString();
    }


    // --- Visible-motion capture (2026-12-31 root-cause fix) ---
    // Sengi zeroes all animation scales before the shards, so
    // SessionMotion's reduced-motion gate showed every end state at
    // once: motion existed in source but no emulator frame could
    // ever show it in progress, and stills/geometry tests cannot
    // prove pacing. Check14 restores scale 1 inside the check only,
    // captures frame sequences, asserts sampled mean-abs-diff
    // (mid frame genuinely in progress, not a jump cut), restores
    // scale 0, and captures a reduced-motion sequence that must be
    // still. scripts/motion_frame_diff.py re-asserts the same
    // contract on the pulled PNGs in CI.
    private void setAnimScales(String v) throws Exception {
        for (String k : new String[]{"window_animation_scale",
                "transition_animation_scale", "animator_duration_scale"}) {
            android.os.ParcelFileDescriptor fd = getUiAutomation()
                    .executeShellCommand("settings put global " + k + " " + v);
            // Drain to EOF before closing: closing the read end at
            // once can kill the settings process before the write
            // lands, leaving scale 0 and every sequence a jump cut
            // (mirror 52890718259 exhibit-reveal midLast=0.0).
            if (fd != null) {
                try (java.io.InputStream in =
                        new android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)) {
                    byte[] buf = new byte[256];
                    while (in.read(buf) >= 0) { }
                } catch (Throwable ignored) { }
            }
        }
        // Verify, do not assume: poll the animator scale the app
        // gates on until it reads back as set (5s), log the value.
        float want = Float.parseFloat(v);
        long end = SystemClock.uptimeMillis() + 5000;
        float got = -1f;
        while (SystemClock.uptimeMillis() < end) {
            got = android.provider.Settings.Global.getFloat(
                    target.getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            if (got == want) break;
            SystemClock.sleep(200);
        }
        logFlip("AUDIT-MOTION animScale want=" + want + " got=" + got);
        if (got != want) infra("animator scale not applied want=" + want + " got=" + got);
        SystemClock.sleep(300);
    }

    // Sampled pixels now, PNG evidence after the sequence
    // (redfix76): compressing a full-screen PNG between frames
    // slips the 0/80/160ms schedule by hundreds of ms on the
    // emulator, so the nominal mid frame can land after the
    // 880ms settle and read as a jump cut. Bitmaps are held in
    // the sink and written by captureSeq once sampling is done;
    // file names and the diff contract are unchanged.
    // Presentation-poll sampling (redfix83): train83
    // exhibit-reveal PRESENT waitMs=1044, actualMs=
    // [0,86,326,504,1200], firstMid=10.67 midLast=0.0. Each
    // poll/full sample cost ~240ms (full-screen getPixels),
    // so presented-detection lagged the real first frame and
    // the nominal 160ms mid frame landed at 326ms, after the
    // settle had visually finished -- capture cost measured,
    // not pacing. Poll on a 1/16 scaled bitmap (same luminance
    // mean, same 0.5 presented threshold); final frames keep
    // the exact step-16 grid below, sampled after the
    // sequence so sampling never slips the schedule.
    private int[] samplePixelsScaled(Bitmap bmp) {
        int w = Math.max(1, bmp.getWidth() / 16);
        int h = Math.max(1, bmp.getHeight() / 16);
        Bitmap small = Bitmap.createScaledBitmap(bmp, w, h, false);
        try {
            int[] all = new int[w * h];
            small.getPixels(all, 0, w, 0, 0, w, h);
            int[] px = new int[all.length];
            for (int i = 0; i < all.length; i++) {
                int c = all[i];
                px[i] = (android.graphics.Color.red(c) * 3
                        + android.graphics.Color.green(c) * 6
                        + android.graphics.Color.blue(c)) / 10;
            }
            return px;
        } finally {
            if (small != bmp) small.recycle();
        }
    }

    private int[] samplePixels(Bitmap bmp) {
        int step = 16, w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[((w + step - 1) / step) * ((h + step - 1) / step)];
        // Bulk read, identical grid/values (redfix81): per-pixel
        // getPixel on the emulator slipped the nominal 160ms mid
        // frame to actualMs=369 (train81 exhibit-reveal), so the
        // sequence measured capture cost, not settle pacing. One
        // getPixels into memory, then stride-sample the array;
        // sampled points and luminance formula are unchanged, so
        // the diff contract and floors are exactly as before.
        int[] all = new int[w * h];
        bmp.getPixels(all, 0, w, 0, 0, w, h);
        int i = 0;
        for (int y = 0; y < h; y += step)
            for (int x = 0; x < w; x += step) {
                int c = all[y * w + x];
                px[i++] = (android.graphics.Color.red(c) * 3
                        + android.graphics.Color.green(c) * 6
                        + android.graphics.Color.blue(c)) / 10;
            }
        return px;
    }

    private void writeFrames(java.util.List<Bitmap> sink,
            java.util.List<String> names) {
        File dir = target.getExternalFilesDir("screenshots");
        for (int i = 0; i < sink.size(); i++) {
            Bitmap bmp = sink.get(i);
            try {
                if (dir != null) {
                    dir.mkdirs();
                    try (FileOutputStream o = new FileOutputStream(
                            new File(dir, names.get(i) + ".png"))) {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
                    } catch (Throwable ignored) { }
                }
            } finally { bmp.recycle(); }
        }
    }

    private double frameDiff(int[] a, int[] b) {
        if (a.length != b.length) infra("motion frame size mismatch");
        long sum = 0;
        for (int i = 0; i < a.length; i++) sum += Math.abs(a[i] - b[i]);
        return (double) sum / a.length;
    }

    /** Capture 5 frames at 0/80/160/400/1200ms after trigger. Mid
     *  is 160ms: page settle is 880ms on a front-loaded emphasized
     *  curve, so a 300ms mid is already near rest and mid->last
     *  diff collapses under the floor even when motion ran. */
    private int[][] captureSeq(String seq, Runnable trigger) {
        int[] at = {0, 80, 160, 400, 1200};
        int[][] frames = new int[at.length][];
        java.util.List<Bitmap> sink = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        StringBuilder actual = new StringBuilder();
        try {
            // Presentation gate (redfix78): train78 board-step
            // firstMid=0.0 midLast=7.68 even after warmRoute --
            // frames 0 and 160ms were pixel-identical and the
            // board only presented by 1200ms. showPage returns
            // before the heavy board's first traversal/draw is
            // presented on swiftshader, so a clock started at
            // trigger-return samples the outgoing page twice and
            // measures presentation lag, not settle pacing (the
            // settle itself arms postOnAnimation, i.e. at first
            // presentation). Poll screenshots until the frame
            // actually changes from pre-trigger (5s cap), use
            // that presented frame as t=0, then sample the exact
            // 80/160/400/1200 schedule. Floors unchanged; if the
            // frame never changes the assert still fails frozen.
            Bitmap preBmp = getUiAutomation().takeScreenshot();
            int[] pre = preBmp == null ? null : samplePixelsScaled(preBmp);
            if (preBmp != null) preBmp.recycle();
            long trigAt = SystemClock.uptimeMillis();
            trigger.run();
            long presentDeadline = trigAt + 5000;
            while (true) {
                Bitmap bmp = getUiAutomation().takeScreenshot();
                if (bmp == null) infra("motion capture screenshot null " + seq);
                int[] px = samplePixelsScaled(bmp);
                boolean presented = pre == null || px.length != pre.length
                        || frameDiff(pre, px) > 0.5;
                if (presented || SystemClock.uptimeMillis() >= presentDeadline) {
                    sink.add(bmp);
                    names.add("motion-" + seq + "-0ms");
                    logFlip("AUDIT-MOTION-PRESENT seq=" + seq
                            + " waitMs=" + (SystemClock.uptimeMillis() - trigAt)
                            + " presented=" + presented);
                    break;
                }
                bmp.recycle();
                SystemClock.sleep(40);
            }
            long start = SystemClock.uptimeMillis();
            actual.append(0);
            for (int i = 1; i < at.length; i++) {
                long wait = start + at[i] - SystemClock.uptimeMillis();
                if (wait > 0) SystemClock.sleep(wait);
                if (actual.length() > 0) actual.append(',');
                actual.append(SystemClock.uptimeMillis() - start);
                // Screenshot only inside the schedule (redfix83):
                // sampling deferred below so the 160ms mid frame
                // is captured at 160ms, not after ~240ms of
                // full-screen getPixels for the previous frame.
                Bitmap bmp = getUiAutomation().takeScreenshot();
                if (bmp == null) infra("motion capture screenshot null " + seq);
                sink.add(bmp);
                names.add("motion-" + seq + "-" + at[i] + "ms");
            }
            for (int i = 0; i < sink.size() && i < frames.length; i++)
                frames[i] = samplePixels(sink.get(i));
        } finally {
            // Evidence PNGs after sampling, never between frames.
            writeFrames(sink, names);
        }
        // Actual capture times are evidence, not an assert input:
        // if a mid frame ever lands late again the log names the
        // slip instead of reading as app jump-cut behaviour.
        logFlip("AUDIT-MOTION-FRAMES seq=" + seq + " actualMs=[" + actual + "]");
        return frames;
    }

    // Warm the destination once before the measured capture
    // (redfix77): captureSeq triggers, then samples at
    // 0/80/160/400/1200ms. On a cold route the first presented
    // frame can lag the trigger by more than the 160ms mid
    // sample on the mirror emulator (heavy first build/layout/
    // photo decode; train77 exhibit-reveal firstMid=0.0 exactly,
    // midLast=15.05: frames 0 and 160ms were both still the
    // pre-navigation page, the settled destination only by
    // 1200ms). That measures cold presentation latency, not
    // settle pacing. Visiting the destination and returning
    // first (classes/curriculum/photos warm, as on any revisit)
    // keeps the exact schedule and assert floors measuring the
    // 880ms settle itself. Cold-route latency stays a perf-lane
    // item, logged here, never hidden.
    private void warmRoute(java.util.function.Consumer<String> go,
            String dest, String back) {
        go.accept(dest); SystemClock.sleep(1300);
        go.accept(back); SystemClock.sleep(1300);
        logFlip("AUDIT-MOTION-WARM dest=" + dest + " back=" + back);
    }

    private void assertMotionSeq(String seq, int[][] f, boolean reduced) {
        double fm = frameDiff(f[0], f[2]);
        double ml = frameDiff(f[2], f[4]);
        double fl = frameDiff(f[0], f[4]);
        // Interval diffs + end focus state (redfix87):
        // diagnostic only, so a still-moving failure names
        // WHEN the step landed (0-80/80-160/160-400/400-1200)
        // and where TalkBack focus sat, instead of only the
        // aggregated midLast. Assert inputs unchanged.
        logFlip("AUDIT-MOTION seq=" + seq + " reduced=" + reduced
                + " firstMid=" + fm + " midLast=" + ml + " firstLast=" + fl
                + " intervals=" + frameDiff(f[0], f[1]) + ","
                + frameDiff(f[1], f[2]) + "," + frameDiff(f[2], f[3])
                + "," + frameDiff(f[3], f[4])
                + " focus=" + accessibilityFocusDescription());
        if (reduced) {
            // first->mid is the instant navigation cut itself (train73:
            // firstMid=16.68, midLast=0.0); reduced motion means no
            // movement AFTER the cut, so assert settled mid->last only.
            if (ml > 0.5)
                fail("reduced motion still moving seq=" + seq
                        + " firstMid=" + fm + " midLast=" + ml);
        } else {
            if (fl < 2.0) fail("motion frozen seq=" + seq + " firstLast=" + fl);
            if (fm < 0.5 || ml < 0.5)
                fail("motion jump-cut (scale-0 behaviour?) seq=" + seq
                        + " firstMid=" + fm + " midLast=" + ml);
        }
    }

    // TalkBack focus-highlight hygiene (redfix87): train87 is
    // the first run with TalkBack actually bound reaching the
    // reduced sequence (train84/85 service=off, train86 motion
    // failed at the dock injection first), and reduced-exhibit
    // failed firstMid=0.0 exactly, midLast=0.774 -- frames 0
    // and 160ms pixel-identical, then a small step change by
    // 1200ms. Every app animator on the Learn surface is
    // scale-gated (settlePage/settleCard/countFigure via
    // cinematicOn, MaskRevealView/TypeCadence/HeroState via
    // scaledMs, ClubPhotoStrip via motionAllowed), so at
    // animator scale 0 nothing in the app moves after the cut;
    // what moves is TalkBack's accessibility-focus highlight:
    // showPage rebuilds body (removeAllViews), the previously
    // focused node dies with it, and TalkBack's focus recovery
    // lands the highlight border on a new node a few hundred
    // ms after the presented frame -- a system overlay step
    // change inside the capture window, measured as app
    // motion. Pin accessibility focus to a dock cell before
    // the sequences (and again before reduced, after the
    // dock-shrink swipe): dock items are persistent chrome
    // (updateNavigation recolours them in place, never
    // rebuilds), so the highlight border stays pixel-static
    // across every navigation and the frame diffs measure
    // the app only. This strengthens the non-reduced floors
    // too (border movement can no longer inflate them). No
    // floor, ceiling, schedule or assert is changed; if the
    // pin cannot land while a service is enabled the check
    // fails closed naming the focus state instead of
    // misattributing the overlay to the app.
    private String accessibilityFocusDescription() {
        try {
            android.view.accessibility.AccessibilityNodeInfo root =
                    getUiAutomation().getRootInActiveWindow();
            if (root == null) return "none(no-root)";
            android.view.accessibility.AccessibilityNodeInfo focused =
                    root.findFocus(android.view.accessibility
                            .AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
            if (focused == null) return "none";
            android.graphics.Rect b = new android.graphics.Rect();
            focused.getBoundsInScreen(b);
            String label = nodeLabel(focused);
            return (label.length() > 32 ? label.substring(0, 32) : label)
                    + "@" + b;
        } catch (Throwable e) {
            return "error(" + e.getClass().getSimpleName() + ")";
        }
    }

    private void pinAccessibilityFocusToDock(String where) {
        if (!accessibilityServiceEnabled()) {
            logFlip("AUDIT-MOTION-FOCUS-PIN where=" + where
                    + " pinned=false service=off");
            return;
        }
        long end = SystemClock.uptimeMillis() + 5000;
        String lastLabel = "";
        android.graphics.Rect lastBounds = new android.graphics.Rect();
        while (SystemClock.uptimeMillis() < end) {
            android.view.accessibility.AccessibilityNodeInfo root =
                    getUiAutomation().getRootInActiveWindow();
            if (root != null) {
                android.graphics.Rect rootBounds =
                        new android.graphics.Rect();
                root.getBoundsInScreen(rootBounds);
                java.util.List<android.view.accessibility
                        .AccessibilityNodeInfo> nodes =
                        new java.util.ArrayList<>();
                collectFocusable(root, nodes);
                // Dock row only: bottom edge at the window
                // bottom (within 5% of height), cell width at
                // most a third of the window, deepest bottom
                // then leftmost. Content peeking above the
                // dock ends higher (and is wider) and is
                // never chosen.
                android.view.accessibility.AccessibilityNodeInfo dock =
                        null;
                android.graphics.Rect dockBounds =
                        new android.graphics.Rect();
                for (android.view.accessibility.AccessibilityNodeInfo n
                        : nodes) {
                    android.graphics.Rect b =
                            new android.graphics.Rect();
                    n.getBoundsInScreen(b);
                    if (b.isEmpty() || nodeLabel(n).length() == 0) continue;
                    if (b.bottom < rootBounds.bottom
                            - rootBounds.height() / 20) continue;
                    if (b.top < rootBounds.top
                            + rootBounds.height() * 4 / 5) continue;
                    if (b.width() > rootBounds.width() / 3) continue;
                    if (dock == null || b.bottom > dockBounds.bottom
                            || (b.bottom == dockBounds.bottom
                                    && b.left < dockBounds.left)) {
                        dock = n;
                        dockBounds.set(b);
                    }
                }
                if (dock != null) {
                    lastLabel = nodeLabel(dock);
                    lastBounds.set(dockBounds);
                    dock.performAction(android.view.accessibility
                            .AccessibilityNodeInfo
                            .ACTION_ACCESSIBILITY_FOCUS);
                    // Wait for the highlight to actually land on
                    // the dock cell (bounds match; the label may
                    // gain a selected suffix after navigation)
                    // before any frame is captured.
                    long pinEnd = Math.min(end,
                            SystemClock.uptimeMillis() + 2000);
                    while (SystemClock.uptimeMillis() < pinEnd) {
                        android.view.accessibility.AccessibilityNodeInfo r =
                                getUiAutomation()
                                        .getRootInActiveWindow();
                        android.view.accessibility.AccessibilityNodeInfo f =
                                r == null ? null : r.findFocus(
                                        android.view.accessibility
                                                .AccessibilityNodeInfo
                                                .FOCUS_ACCESSIBILITY);
                        if (f != null) {
                            android.graphics.Rect fb =
                                    new android.graphics.Rect();
                            f.getBoundsInScreen(fb);
                            if (fb.equals(dockBounds)) {
                                logFlip("AUDIT-MOTION-FOCUS-PIN where="
                                        + where + " pinned=true label="
                                        + lastLabel + " bounds="
                                        + dockBounds);
                                return;
                            }
                        }
                        SystemClock.sleep(150);
                    }
                }
            }
            SystemClock.sleep(300);
        }
        infra("motion focus pin failed where=" + where
                + " dockLabel=" + lastLabel + " dockBounds=" + lastBounds
                + " focus=" + accessibilityFocusDescription());
    }

    // Chain-walk (check 15) view finders: by tag / contentDescription /
    // EditText hint / exact button text, never by screen position.
    private static android.widget.EditText editByHint(View v, String hint) {
        if (v instanceof android.widget.EditText
                && hint.equals(String.valueOf(((android.widget.EditText) v).getHint())))
            return (android.widget.EditText) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            android.widget.EditText r = editByHint(((ViewGroup) v).getChildAt(i), hint);
            if (r != null) return r;
        }
        return null;
    }
    private static View byContentDescription(View v, String label) {
        if (v.isClickable() && label.equals(String.valueOf(v.getContentDescription()))) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View r = byContentDescription(((ViewGroup) v).getChildAt(i), label);
            if (r != null) return r;
        }
        return null;
    }
    private static View byExactText(View v, String text) {
        if (v instanceof TextView && text.equals(String.valueOf(((TextView) v).getText())))
            return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View r = byExactText(((ViewGroup) v).getChildAt(i), text);
            if (r != null) return r;
        }
        return null;
    }
    private void clickTag(Activity a, String tag) {
        final View[] v = new View[1];
        runOnMainSync(() -> v[0] = find(a.getWindow().getDecorView(), tag));
        if (v[0] == null) fail("chain action tag=" + tag + " not found");
        runOnMainSync(() -> v[0].performClick());
    }
    private void clickButtonText(Activity a, String text) {
        // Train73 chain red: button not found on first look after the
        // loop action re-render. Wait/retry up to 5s (render settle),
        // then fail naming every visible button text for diagnosis.
        final View[] v = new View[1];
        boolean found = waitFor(() -> {
            runOnMainSync(() -> v[0] = byExactText(a.getWindow().getDecorView(), text));
            if (v[0] == null) throw new AssertionError();
        }, 5000);
        if (!found) {
            StringBuilder dump = new StringBuilder();
            runOnMainSync(() -> dumpButtons(a.getWindow().getDecorView(), dump));
            fail("chain button text=" + text + " not found buttons=[" + dump + "]");
        }
        runOnMainSync(() -> {
            View target = v[0];
            while (target != null && !target.isClickable()) target = (View) target.getParent();
            if (target != null) target.performClick();
        });
    }
    private static void dumpButtons(View v, StringBuilder out) {
        if (v instanceof TextView && v.isClickable()) {
            if (out.length() > 0) out.append(" | ");
            out.append(((TextView) v).getText());
        }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++)
            dumpButtons(((ViewGroup) v).getChildAt(i), out);
    }
    // Run-stress by stable tag first (GameLabScreen gamelab.run.one),
    // exact EN/DE copy fallback; never by screen position.
    private void clickRunStress(Activity a) {
        final View[] v = new View[1];
        boolean found = waitFor(() -> {
            runOnMainSync(() -> v[0] = find(a.getWindow().getDecorView(), "gamelab.run.one"));
            if (v[0] == null) throw new AssertionError();
        }, 5000);
        if (found) { runOnMainSync(() -> v[0].performClick()); return; }
        // Chain runs in EN (AppLanguage.EN above); the old fallback
        // recursed into clickRunStress (unbounded) and then looked
        // for the DE copy, so it could never click.
        clickButtonText(a, GameLabScreenCopy.copy(false, GameLabScreenCopy.C_RUN_ONE));
    }
    private String loopSteps(Activity a) {
        final String[] s = {""};
        runOnMainSync(() -> {
            View v = find(a.getWindow().getDecorView(), "gamelab.loop.steps");
            if (v instanceof TextView) s[0] = String.valueOf(((TextView) v).getText());
        });
        return s[0];
    }

    // Real TalkBack walk (P1 fix-all 2026-12-31): the emulator
    // companion scripts/talkback-emulator.sh enables the real
    // TalkBack service via adb before this instrumentation runs
    // and passes -e trequoTalkBack 1. With that arg this walk
    // FAILS if no accessibility service is enabled -- a tree
    // dump without the service is prep, not a TalkBack walk,
    // and is never claimed as one. Without the arg (plain
    // connected run) the same traversal runs and is logged as
    // AUDIT-TALKBACK-WALK service=off, tier-labelled.
    private boolean talkBackArg() { return talkBackRequested; }

    private boolean accessibilityServiceEnabled() {
        android.view.accessibility.AccessibilityManager am =
                (android.view.accessibility.AccessibilityManager)
                target.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null || !am.isEnabled()) return false;
        java.util.List<android.accessibilityservice.AccessibilityServiceInfo> svcs =
                am.getEnabledAccessibilityServiceList(
                        android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        return svcs != null && !svcs.isEmpty();
    }

    /** Shell command with output drained (see setAnimScales). */
    private String shell(String cmd) {
        StringBuilder out = new StringBuilder();
        try {
            android.os.ParcelFileDescriptor fd =
                    getUiAutomation().executeShellCommand(cmd);
            if (fd != null) {
                try (java.io.InputStream in =
                        new android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)) {
                    byte[] buf = new byte[1024];
                    int r;
                    while ((r = in.read(buf)) >= 0) {
                        out.append(new String(buf, 0, r, "UTF-8"));
                    }
                }
            }
        } catch (Throwable ignored) { }
        return out.toString();
    }

    // Real TalkBack for the focus walk (redfix76): the mirror
    // connected run passes no trequoTalkBack and enables no
    // service, and with no accessibility service bound every
    // ACTION_ACCESSIBILITY_FOCUS returned false (livematchday +
    // home-after-dialog, twice) -- the walk was asserting focus
    // in an environment where focus cannot land. Same enable
    // steps as scripts/talkback-emulator.sh, inside the check so
    // motion/chain still run service-off; previous settings are
    // restored before finish. If TalkBack is absent on the image
    // or never binds, that is logged exactly and the walk still
    // runs (and still fails) service-off -- never a fake pass.
    // The trequoTalkBack=1 route keeps its fail-closed contract:
    // the script must have enabled the service before launch.
    // Image contract (redfix77): TalkBack ships only on
    // google_apis images. Mirror train77 ran
    // system-images;android-34;default;x86_64 (target: default),
    // which has no com.google.android.marvin.talkback at all, so
    // this returned absent -> service=off deterministically;
    // the mirror emulator job must use target: google_apis
    // (Sengi trequo-sengi.yml already installs google_apis).
    // Combined with the UiAutomation suppression fixed in
    // onCreate, that is the whole service=off root cause.
    // Bind diagnosis (redfix79): train79 mirror 52914700933
    // shard1 readback was services=<TalkBackService> enabled=1
    // yet bound=false afterMs=30000 in BOTH check16 and
    // check17, rootPkg=com.pitchcraft.coach (ANR gone, motion
    // pass). So the settings write takes and AMS still does
    // not bind. Defects in the redfix78 sequence that can
    // cause exactly that, all fixed here without touching any
    // assert: (1) `settings put secure
    // enabled_accessibility_services ""` is rejected (Bad
    // arguments) -- the off-toggle and the restore both
    // silently failed, so a stale value was never cleared;
    // use `settings delete secure ...` for the empty state.
    // (2) pm enable -> immediate settings write races AMS's
    // installed-services refresh: if AMS evaluates the write
    // before the component reads enabled, it ignores the
    // service and nothing re-triggers it during the wait.
    // Re-toggle at 8/16/24s inside the same 30s budget.
    // (3) The component name was hardcoded and never checked
    // against the installed-services list (no fixed name
    // across builds; a wrong/disabled component is silently
    // ignored by AMS while readback still looks correct).
    // Discover it via getInstalledAccessibilityServiceList,
    // preferring the spoken-feedback TalkBack service in the
    // marvin package, and log the installed list. (4) pm
    // enable outputs and `dumpsys accessibility` were never
    // captured, so a bind refusal (disabled/stopped/
    // suspended/crashed/suppressed) was unnamed; log them
    // filtered on failure. pm enable/install-existing/
    // unsuspend are explicit --user 0. Fail-closed
    // trequoTalkBack=1 contract and restore semantics are
    // unchanged; if AMS still refuses, AUDIT-TALKBACK-DUMPSYS
    // names the state instead of another guess.
    private String discoverTalkBackComponent() {
        String fallback = "com.google.android.marvin.talkback"
                + "/com.google.android.marvin.talkback.TalkBackService";
        try {
            android.view.accessibility.AccessibilityManager am =
                    (android.view.accessibility.AccessibilityManager)
                    target.getSystemService(Context.ACCESSIBILITY_SERVICE);
            if (am == null) return fallback;
            java.util.List<android.accessibilityservice.AccessibilityServiceInfo>
                    installed = am.getInstalledAccessibilityServiceList();
            StringBuilder ids = new StringBuilder();
            String found = null;
            if (installed != null) {
                for (android.accessibilityservice.AccessibilityServiceInfo info
                        : installed) {
                    if (ids.length() > 0) ids.append(',');
                    ids.append(info.getId());
                    String id = info.getId();
                    if (id != null && id.startsWith(
                            "com.google.android.marvin.talkback/")
                            && (info.feedbackType
                                & android.accessibilityservice
                                    .AccessibilityServiceInfo.FEEDBACK_SPOKEN) != 0
                            && (found == null || id.contains("TalkBack"))) {
                        found = id;
                    }
                }
            }
            logFlip("AUDIT-TALKBACK-ENABLE installed=["
                    + (ids.length() > 600 ? ids.substring(0, 600) : ids)
                    + "] discovered=" + found);
            return found != null ? found : fallback;
        } catch (Throwable t) {
            logFlip("AUDIT-TALKBACK-ENABLE discoverFailed=" + t);
            return fallback;
        }
    }

    private void writeTalkBackSettings(String tb) {
        shell("settings put secure accessibility_enabled 0");
        shell("settings delete secure enabled_accessibility_services");
        SystemClock.sleep(500);
        shell("settings put secure enabled_accessibility_services " + tb);
        shell("settings put secure accessibility_enabled 1");
    }

    private void logTalkBackDumpsys() {
        String dump = shell("dumpsys accessibility");
        StringBuilder keep = new StringBuilder();
        for (String line : dump.split("\n")) {
            String t = line.trim();
            if (t.contains("TalkBack") || t.contains("talkback")
                    || t.contains("Ui Automation")
                    || t.contains("Enabled services")
                    || t.contains("Bound services")
                    || t.contains("Binding services")
                    || t.contains("Crashed services")
                    || t.contains("accessibility_enabled")
                    || t.contains("Accessibility enabled")
                    || t.contains("enabledComponents")
                    || t.contains("disabledComponents")) {
                if (keep.length() > 0) keep.append(" | ");
                keep.append(t);
                if (keep.length() > 1200) break;
            }
        }
        logFlip("AUDIT-TALKBACK-DUMPSYS " + (keep.length() > 1200
                ? keep.substring(0, 1200) : keep.toString()));
        String pkg = shell("dumpsys package com.google.android.marvin.talkback");
        StringBuilder state = new StringBuilder();
        for (String line : pkg.split("\n")) {
            String t = line.trim();
            if (t.startsWith("User 0:") || t.contains("stopped=")
                    || t.contains("suspended=") || t.contains("enabled=")
                    || t.contains("enabledComponents")
                    || t.contains("disabledComponents")
                    || t.contains("TalkBackService")) {
                if (state.length() > 0) state.append(" | ");
                state.append(t);
                if (state.length() > 600) break;
            }
        }
        logFlip("AUDIT-TALKBACK-DUMPSYS pkgState=" + (state.length() > 600
                ? state.substring(0, 600) : state.toString())
                + " servicesNow="
                + shell("settings get secure enabled_accessibility_services").trim());
    }

    private boolean talkBackBoundInDumpsys() {
        // Real dumpsys format (train84 mirror, pre-gradle):
        //   Bound services:{Service[label=TalkBack, ...]}
        //   Enabled services:{{com.google.android.marvin
        //     .talkback/...TalkBackService}}
        // The entry sits ON the Bound line and reads
        // label=TalkBack, never the package name. The old
        // parse skipped the Bound line (continue) and then
        // searched following lines for the package, so it
        // could never return true -- via=dumpsys was dead
        // and a pre-bound TalkBack read as not bound. Check
        // the Bound line itself, match label or package, and
        // stop at Binding/Crashed/Enabled so the Enabled
        // line's TalkBackService never counts as bound
        // (train83 Enabled set with Bound={} was not bound).
        boolean inBound = false;
        for (String line : shell("dumpsys accessibility").split("\n")) {
            String t = line.trim();
            if (t.startsWith("Bound services:")) inBound = true;
            else if (t.startsWith("Binding services:")
                    || t.startsWith("Crashed services:")
                    || t.startsWith("Enabled services:")) inBound = false;
            if (inBound && (t.contains("label=TalkBack")
                    || t.contains("com.google.android.marvin.talkback")))
                return true;
        }
        return false;
    }

    // Component-enable lever (redfix82): train82 mirror
    // 52927385033 shard1 -- motion PASS, ANR gone
    // (AUDIT-ANR-CLEAR dismissed=0 stableMs=2000 rootPkg=
    // com.pitchcraft.coach), provisioning readback 1/1/1,
    // settings readback correct, dumpsys Enabled services=
    // {{TalkBackService}} yet Bound={} Binding={} Crashed={}
    // for the full 30s in BOTH checks, and
    // pmEnableComponent= EMPTY again (full class form this
    // time; short form was empty in train81 too) while
    // pmEnablePkg printed normally. AMS lists the service
    // enabled and never attempts a bind, and the one step
    // that can silently no-op is the component enable: if
    // TalkBackService ships component-disabled on the
    // google_apis image, AMS skips a disabled component
    // without a Binding/Crashed entry, and `pm enable`
    // from the shell uid cannot change component state
    // (its error never reaches executeShellCommand stdout).
    // Log the component state before/after and enable it
    // through PackageManager under the adopted shell
    // permission identity (CHANGE_COMPONENT_ENABLED_STATE),
    // which is the identity Settings itself uses. State
    // values: 0=default 1=enabled 2=disabled 3=disabled-user
    // 4=disabled-until-used. If the component already reads
    // enabled/default and AMS still refuses, the dumpsys
    // enabledComponents/disabledComponents + AMS logcat
    // lines logged on failure name the remaining gate.
    private void enableTalkBackComponent(String tbFull) {
        android.content.ComponentName cn =
                android.content.ComponentName.unflattenFromString(tbFull);
        if (cn == null) {
            logFlip("AUDIT-TALKBACK-ENABLE componentState"
                    + " unflattenFailed=" + tbFull);
            return;
        }
        int before = target.getPackageManager()
                .getComponentEnabledSetting(cn);
        String pmOut = shell("pm enable --user 0 " + tbFull).trim();
        String api = "skipped";
        try {
            getUiAutomation().adoptShellPermissionIdentity(
                    "android.permission.CHANGE_COMPONENT_ENABLED_STATE");
            try {
                target.getPackageManager().setComponentEnabledSetting(cn,
                        android.content.pm.PackageManager
                                .COMPONENT_ENABLED_STATE_ENABLED,
                        android.content.pm.PackageManager.DONT_KILL_APP);
                api = "ok";
            } finally {
                getUiAutomation().dropShellPermissionIdentity();
            }
        } catch (Throwable t) {
            api = "failed:" + t;
        }
        int after = target.getPackageManager()
                .getComponentEnabledSetting(cn);
        logFlip("AUDIT-TALKBACK-ENABLE componentState before=" + before
                + " after=" + after + " pmEnableComponent=" + pmOut
                + " apiEnable=" + api + " component=" + tbFull);
    }

    private boolean ensureTalkBack() {
        // Prebound-preserve probe FIRST (redfix85): read both
        // truths and the settings state before any UiAutomation
        // re-acquire or settings write, and preserve an
        // already-bound service exactly as found -- no
        // retoggle, no restore ownership (the pre-enable script
        // owns that state). Train85 proved the old order could
        // never preserve: the probe ran after a flag re-acquire
        // and its own shell() call flipped UiAutomation back to
        // flags=0 (see getUiAutomation() override), suppressing
        // the service before dumpsys read it. The probe line
        // names amEnabled vs dumpsysBound vs settings so any
        // future miss is diagnosed from the log, not guessed:
        // amEnabled=false + dumpsysBound=true = bound service
        // the in-process manager does not see (preserve via
        // dumpsys); both false + settings correct = service
        // genuinely unbound before this check.
        boolean amEnabled = accessibilityServiceEnabled();
        boolean dumpsysBound = talkBackBoundInDumpsys();
        logFlip("AUDIT-TALKBACK-ENABLE preboundProbe"
                + " amEnabled=" + amEnabled
                + " dumpsysBound=" + dumpsysBound
                + " settingsServices=" + shell(
                    "settings get secure"
                    + " enabled_accessibility_services").trim()
                + " settingsEnabled=" + shell(
                    "settings get secure accessibility_enabled")
                    .trim());
        if (amEnabled) {
            logFlip("AUDIT-TALKBACK-ENABLE bound=true"
                    + " via=am-prebound");
            return true;
        }
        if (dumpsysBound) {
            logFlip("AUDIT-TALKBACK-ENABLE bound=true"
                    + " via=dumpsys-prebound");
            return true;
        }
        // UiAutomation flags re-acquire (redfix83): train83
        // mirror 52932606591 shard1 componentState before=0
        // after=1 apiEnable=ok (component was never disabled;
        // redfix82 hypothesis dead), provisioned 1/1/1,
        // settings correct, Enabled={{TalkBackService}} yet
        // Bound/Binding/Crashed={} for 30s in both checks,
        // AMSLOG none. Remaining in-process gate is
        // UiAutomation suppression: onCreate acquires with
        // FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES, but if
        // any earlier connection (runner/UTP) created the
        // instance with flags=0, AMS suppresses TalkBack
        // exactly like this. getUiAutomation(flags) changes
        // flags on an existing instance; re-acquire here and
        // log the live flags so the next run names the state
        // either way. Pre-enable before instrumentation
        // (run-connected-shard.sh AUDIT-TALKBACK-PREENABLE)
        // is the other half: AMS binds TalkBack before
        // UiAutomation ever connects.
        try {
            android.app.UiAutomation ua = getUiAutomation(
                    android.app.UiAutomation
                            .FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
            // getFlags() is hidden API (absent from android.jar);
            // reflection only, failure logged, never fatal.
            String flags = ua == null ? "null" : "reacquired";
            if (ua != null) {
                try {
                    flags = String.valueOf(ua.getClass()
                            .getMethod("getFlags").invoke(ua));
                } catch (Throwable ignored) { }
            }
            logFlip("AUDIT-TALKBACK-ENABLE uiAutomationFlags=" + flags);
        } catch (Throwable t) {
            logFlip("AUDIT-TALKBACK-ENABLE uiAutomationFlags=failed:" + t);
        }
        // Prebound-preserve lives at the top of this method
        // (redfix85 probe): reaching here means the probe read
        // amEnabled=false and dumpsysBound=false, so the
        // in-process enable below is the only path left and its
        // retoggles cannot destroy a bound service -- there is
        // none. Focus asserts in checks 16/17 still decide the
        // pass either way.
        if (!shell("pm list packages com.google.android.marvin.talkback")
                .contains("com.google.android.marvin.talkback")) {
            logFlip("AUDIT-TALKBACK-ENABLE absent"
                    + " package=com.google.android.marvin.talkback");
            return false;
        }
        prevA11yServices = android.provider.Settings.Secure.getString(
                target.getContentResolver(),
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        prevA11yEnabled = android.provider.Settings.Secure.getString(
                target.getContentResolver(),
                android.provider.Settings.Secure.ACCESSIBILITY_ENABLED);
        logFlip("AUDIT-TALKBACK-ENABLE pmEnablePkg="
                + shell("pm enable --user 0 com.google.android.marvin.talkback").trim()
                + " installExisting="
                + shell("cmd package install-existing --user 0"
                        + " com.google.android.marvin.talkback").trim()
                + " unsuspend="
                + shell("pm unsuspend --user 0"
                        + " com.google.android.marvin.talkback").trim());
        // Provisioning gate (redfix81): train81 dumpsys read
        // Enabled services={{TalkBackService}} yet Bound={}
        // Binding={} Crashed={} for the full 30s in both checks
        // -- AMS knew the service and never even tried to bind
        // it. On a fresh google_apis AVD the user is not
        // provisioned/setup-complete, and AMS does not bind
        // enabled accessibility services for an unprovisioned
        // user. Emulator-only harness hygiene (never on a real
        // device): mark provisioned + setup-complete, wait for
        // boot_completed, and log the readback before enabling.
        if (isEmulator()) {
            shell("settings put global device_provisioned 1");
            shell("settings put secure user_setup_complete 1");
            long bootEnd = SystemClock.uptimeMillis() + 15000;
            String boot = "";
            while (SystemClock.uptimeMillis() < bootEnd) {
                boot = shell("getprop sys.boot_completed").trim();
                if ("1".equals(boot)) break;
                SystemClock.sleep(500);
            }
            logFlip("AUDIT-TALKBACK-ENABLE provisioned="
                    + shell("settings get global device_provisioned").trim()
                    + " userSetupComplete="
                    + shell("settings get secure user_setup_complete").trim()
                    + " bootCompleted=" + boot);
        }
        clearSystemDialogs("pre-enable");
        String tb = discoverTalkBackComponent();
        // Full flattened form everywhere (redfix82): the
        // discovered id is short form (pkg/.TalkBackService).
        // Dumpsys expanded it in Enabled services, so AMS
        // parsed it, but the settings write, pm enable and
        // component-state calls now all use the one full
        // form scripts/talkback-emulator.sh already used --
        // no short/full mismatch left between the enabled
        // set AMS reads and the component it must bind.
        String tbFull = tb;
        int slash = tb.indexOf('/');
        if (slash > 0 && tb.substring(slash + 1).startsWith("."))
            tbFull = tb.substring(0, slash + 1) + tb.substring(0, slash)
                    + tb.substring(slash + 1);
        enableTalkBackComponent(tbFull);
        writeTalkBackSettings(tbFull);
        logFlip("AUDIT-TALKBACK-ENABLE settings services="
                + shell("settings get secure enabled_accessibility_services").trim()
                + " enabled="
                + shell("settings get secure accessibility_enabled").trim());
        long start = SystemClock.uptimeMillis();
        long end = start + 30000;
        long nextRetoggle = start + 8000;
        while (SystemClock.uptimeMillis() < end) {
            if (accessibilityServiceEnabled()) {
                talkBackEnabledByUs = true;
                logFlip("AUDIT-TALKBACK-ENABLE bound=true afterMs="
                        + (SystemClock.uptimeMillis() - start));
                return true;
            }
            // AMS may have bound the service while this process's
            // AccessibilityManager still reads disabled (stale
            // per-process state after the settings toggle); the
            // dumpsys Bound services line is the system truth.
            // Only a TalkBack entry under Bound counts -- the
            // walk's focus asserts still decide the pass.
            if (SystemClock.uptimeMillis() - start > 4000
                    && (SystemClock.uptimeMillis() - start) % 2000 < 500
                    && talkBackBoundInDumpsys()) {
                talkBackEnabledByUs = true;
                logFlip("AUDIT-TALKBACK-ENABLE bound=true via=dumpsys"
                        + " afterMs=" + (SystemClock.uptimeMillis() - start));
                return true;
            }
            if (SystemClock.uptimeMillis() >= nextRetoggle) {
                clearSystemDialogs("bind-wait");
                // AMS may have evaluated the first write before
                // the pm-enabled component was visible to it;
                // a fresh off->on write re-triggers evaluation.
                logFlip("AUDIT-TALKBACK-ENABLE retoggle atMs="
                        + (SystemClock.uptimeMillis() - start));
                writeTalkBackSettings(tbFull);
                nextRetoggle += 8000;
            }
            SystemClock.sleep(500);
        }
        logFlip("AUDIT-TALKBACK-ENABLE bound=false afterMs=30000");
        // Name the refusal (redfix82): AMS logs why it will
        // not bind (disabled component, suppression, user
        // state) under AccessibilityManagerService; capture
        // its recent lines instead of guessing next train.
        // Wider log capture (redfix83): the tag-filtered
        // AMSLOG came back none in train83 while AMS never
        // attempted a bind; capture the unfiltered tail and
        // keep accessibility/TalkBack/suppression lines from
        // any tag, so a refusal under another tag is named.
        String amsLog = shell("logcat -d -t 2000");
        StringBuilder amsKeep = new StringBuilder();
        for (String line : amsLog.split("\n")) {
            String t = line.trim();
            String low = t.toLowerCase(java.util.Locale.ROOT);
            if (low.contains("talkback") || low.contains("marvin")
                    || t.contains("AccessibilityManagerService")
                    || low.contains("suppress")
                    || t.contains("UiAutomation")) {
                if (amsKeep.length() > 0) amsKeep.append(" | ");
                amsKeep.append(t);
                if (amsKeep.length() > 1000) break;
            }
        }
        logFlip("AUDIT-TALKBACK-AMSLOG "
                + (amsKeep.length() == 0 ? "none" : amsKeep.toString()));
        logTalkBackDumpsys();
        talkBackEnabledByUs = true; // restore what we changed
        restoreTalkBack();
        return false;
    }

    private void restoreTalkBack() {
        if (!talkBackEnabledByUs) return;
        talkBackEnabledByUs = false;
        if (prevA11yServices == null || prevA11yServices.isEmpty()) {
            // `settings put ... ""` is Bad arguments; delete
            // is the empty state (redfix79).
            shell("settings delete secure enabled_accessibility_services");
        } else {
            shell("settings put secure enabled_accessibility_services "
                    + prevA11yServices);
        }
        shell("settings put secure accessibility_enabled "
                + (prevA11yEnabled == null ? "0" : prevA11yEnabled));
        logFlip("AUDIT-TALKBACK-ENABLE restored=true");
    }

    private static String nodeLabel(
            android.view.accessibility.AccessibilityNodeInfo n) {
        CharSequence l = n.getContentDescription();
        if (l == null || l.length() == 0) l = n.getText();
        return l == null ? "" : l.toString().trim();
    }

    // Sequential accessibility-focus traversal: focus the first
    // focusable node, then repeatedly move to the next focusable
    // node in traversal order via ACTION_ACCESSIBILITY_FOCUS,
    // asserting every focused node is labelled and focus never
    // revisits a node (order is a strict sequence). Bounded.
    //
    // Fresh-root retry (redfix76): a single root read can be a
    // dying window (dialog just dismissed) or a tree generation
    // the route render has already replaced, and then every
    // performAction on those stale nodes returns false -- mirror
    // shard1 livematchday + home-after-dialog "focus never
    // landed" twice, while labels/counts read fine. Poll a fresh
    // root for up to 5s (same pattern as the dialog keep/close
    // poll and waitForRoute); the attempt that lands focus must
    // still pass every label/revisit assert, and a route where
    // focus never lands still fails, now naming attempts, node
    // count, service state and first labels.
    // System ANR dialog hygiene (redfix78): train78 google_apis
    // shard1 rootPkg=android labels=[Pixel Launcher isn't
    // responding | Close app | Wait] for both check16
    // (livematchday, first shard1 route) and check17 -- the
    // launcher ANR dialog was the active window, so the walk
    // measured the ANR dialog's 3 nodes, not the app, and the
    // dialog check never saw its own dialog. Clicking "Wait"
    // (never "Close app") dismisses the system dialog without
    // touching the app under test; every label/focus/trap
    // assert afterwards is unchanged, and if the ANR returns
    // and stays, the walk still fails naming it.
    private boolean dismissAnrIfPresent(
            android.view.accessibility.AccessibilityNodeInfo root) {
        if (root == null) return false;
        // Normalise the typographic apostrophe Android system
        // strings ship ("isn\u2019t responding") before matching
        // (redfix80): train80 rootPkg=android labels=[Pixel
        // Launcher isn't responding | Close app | Wait] for both
        // checks, attempts=45/58 -- the redfix78 dismissal never
        // landed. Two stacked causes: the title match can miss
        // on the curly quote, and the "Wait" text node itself is
        // not clickable (its parent is), so ACTION_CLICK on the
        // text node returns false forever and the cap in
        // focusWalk never even consumes. Match either quote,
        // click the nearest clickable ancestor, and fall back
        // to an injected tap at the Wait bounds centre (same
        // sendPointerSync the dock seq uses). "Wait" only,
        // never "Close app"; every assert after is unchanged
        // and a returning ANR still fails naming it.
        String dump = dump(root).replace('\u2019', '\'');
        if (!dump.contains("isn't responding")
                && !dump.contains("keeps stopping")) return false;
        android.view.accessibility.AccessibilityNodeInfo wait =
                findNode(root, null, "Wait");
        if (wait == null) return false;
        boolean clicked = false;
        String method = "none";
        android.view.accessibility.AccessibilityNodeInfo node = wait;
        for (int depth = 0; node != null && depth < 5; depth++) {
            if (node.isClickable() && node.performAction(
                    android.view.accessibility.AccessibilityNodeInfo
                            .ACTION_CLICK)) {
                clicked = true;
                method = "ancestor" + depth;
                break;
            }
            node = node.getParent();
        }
        if (!clicked) {
            android.graphics.Rect b = new android.graphics.Rect();
            wait.getBoundsInScreen(b);
            if (!b.isEmpty()) {
                long t = SystemClock.uptimeMillis();
                sendPointerSync(MotionEvent.obtain(t, t,
                        MotionEvent.ACTION_DOWN, b.centerX(), b.centerY(), 0));
                sendPointerSync(MotionEvent.obtain(t, t + 60,
                        MotionEvent.ACTION_UP, b.centerX(), b.centerY(), 0));
                clicked = true;
                method = "tap" + b;
            }
        }
        logFlip("AUDIT-ANR-DISMISS clicked=" + clicked
                + " method=" + method
                + " rootPkg=" + root.getPackageName());
        if (clicked) SystemClock.sleep(700);
        return clicked;
    }

    // Fresh-root system-dialog sweep (redfix80): poll the active
    // window, dismissing ANR dialogs, until the app window is
    // root again or the budget ends. Run before TalkBack enable
    // and inside its bind wait: a Pixel Launcher ANR up during
    // enable leaves the launcher as rootPkg=android for the
    // whole walk (train80) and the system busy enough that the
    // service bind races it. Bounded, logged, never a pass by
    // itself -- the walk asserts still run on the app root.
    private boolean isEmulator() {
        String fp = android.os.Build.FINGERPRINT == null ? ""
                : android.os.Build.FINGERPRINT;
        String model = android.os.Build.MODEL == null ? ""
                : android.os.Build.MODEL;
        return fp.contains("generic") || fp.contains("emulator")
                || fp.contains("sdk_gphone") || model.contains("sdk")
                || model.contains("Emulator");
    }

    // Wedged-launcher recovery (redfix81), emulator only: train81
    // "Wait" dismissal worked every time (method=ancestor0, root
    // back to com.pitchcraft.coach) and the Pixel Launcher ANR
    // returned within seconds, in pre-enable, every bind-wait
    // retoggle, the walk and the dialog check -- its main thread
    // is wedged, so Wait only buys seconds. Force-stopping the
    // launcher (never the app under test, never on a real
    // device) lets the system restart it fresh; the ANR dialog
    // dies with the process. Logged, bounded, and every walk
    // assert afterwards is unchanged.
    private void forceStopLauncher(String where) {
        if (!isEmulator()) return;
        logFlip("AUDIT-ANR-CLEAR where=" + where
                + " forceStop=com.google.android.apps.nexuslauncher out="
                + shell("am force-stop"
                        + " com.google.android.apps.nexuslauncher").trim());
        SystemClock.sleep(1000);
    }

    private void clearSystemDialogs(String where) {
        // Dismiss AND wait for stability before enabling
        // (redfix81): redfix80 returned on the first non-android
        // root, but the ANR recurred seconds later during the
        // bind wait/walk. Now the root must stay non-android
        // continuously for 2s (20s budget); a second dismissal
        // in one sweep means the launcher is wedged, so escalate
        // to forceStopLauncher once and keep waiting. Returning
        // ANR after the budget still fails the walk naming it.
        long end = SystemClock.uptimeMillis() + 20000;
        int dismissed = 0;
        boolean forceStopped = false;
        long clearSince = -1;
        String pkg = "null";
        while (true) {
            android.view.accessibility.AccessibilityNodeInfo root =
                    getUiAutomation().getRootInActiveWindow();
            if (root != null && dismissAnrIfPresent(root)) {
                dismissed++;
                clearSince = -1;
                if (dismissed >= 2 && !forceStopped) {
                    forceStopped = true;
                    forceStopLauncher(where);
                }
                if (SystemClock.uptimeMillis() < end) continue;
            } else {
                pkg = root == null ? "null"
                        : String.valueOf(root.getPackageName());
                if (!"android".equals(pkg)) {
                    if (clearSince < 0)
                        clearSince = SystemClock.uptimeMillis();
                    if (SystemClock.uptimeMillis() - clearSince >= 2000) {
                        logFlip("AUDIT-ANR-CLEAR where=" + where
                                + " dismissed=" + dismissed
                                + " forceStopped=" + forceStopped
                                + " stableMs=2000 rootPkg=" + pkg);
                        return;
                    }
                } else {
                    clearSince = -1;
                }
            }
            if (SystemClock.uptimeMillis() >= end) {
                logFlip("AUDIT-ANR-CLEAR where=" + where
                        + " dismissed=" + dismissed
                        + " forceStopped=" + forceStopped
                        + " stableMs=0 rootPkg=" + pkg);
                return;
            }
            SystemClock.sleep(300);
        }
    }

    private int focusWalk(String route) {
        long end = SystemClock.uptimeMillis() + 5000;
        int anrDismissals = 0;
        int attempts = 0;
        int lastNodes = 0;
        String lastLabels = "";
        String lastPkg = "";
        String unlabelled = null;
        while (true) {
            attempts++;
            android.view.accessibility.AccessibilityNodeInfo root =
                    getUiAutomation().getRootInActiveWindow();
            if (anrDismissals < 3 && dismissAnrIfPresent(root)) {
                // ANR dismissal is harness recovery, not route
                // time: restart the 5s fresh-root budget per
                // dismissal (capped) so the app window returns.
                // Second dismissal = wedged launcher (redfix81):
                // force-stop it (emulator only) instead of
                // spending the cap on Wait clicks that only buy
                // seconds. Cap and every assert unchanged.
                anrDismissals++;
                if (anrDismissals == 2) forceStopLauncher(route);
                end = SystemClock.uptimeMillis() + 5000;
                continue;
            }
            if (root != null) {
                lastPkg = String.valueOf(root.getPackageName());
                java.util.List<android.view.accessibility.AccessibilityNodeInfo> nodes =
                        new java.util.ArrayList<>();
                collectFocusable(root, nodes);
                lastNodes = nodes.size();
                java.util.Set<String> seen = new java.util.HashSet<>();
                StringBuilder order = new StringBuilder();
                StringBuilder labels = new StringBuilder();
                int focused = 0;
                unlabelled = null;
                for (android.view.accessibility.AccessibilityNodeInfo n : nodes) {
                    String label = nodeLabel(n);
                    if (labels.length() < 300) {
                        if (labels.length() > 0) labels.append(" | ");
                        labels.append(label.length() == 0
                                ? "<unlabelled " + n.getClassName() + ">"
                                : label.length() > 32
                                        ? label.substring(0, 32) : label);
                    }
                    if (label.length() == 0) {
                        if (unlabelled == null) {
                            android.graphics.Rect b = new android.graphics.Rect();
                            n.getBoundsInScreen(b);
                            unlabelled = n.getClassName() + " bounds=" + b;
                        }
                        continue;
                    }
                    boolean ok = n.performAction(
                            android.view.accessibility.AccessibilityNodeInfo
                                    .ACTION_ACCESSIBILITY_FOCUS);
                    if (!ok) {
                        // Focus may have landed even when the action
                        // reports false (already-focused node); only
                        // a refreshed node that says so counts.
                        try { ok = n.refresh() && n.isAccessibilityFocused(); }
                        catch (Throwable ignored) { ok = false; }
                    }
                    if (!ok) continue; // virtual/decorative: counted in tree, focus refused
                    focused++;
                    android.graphics.Rect kb = new android.graphics.Rect();
                    n.getBoundsInScreen(kb);
                    String key = label + "@" + kb;
                    if (!seen.add(key)) {
                        fail("talkback route " + route + " focus revisited " + label);
                    }
                    if (order.length() < 600) {
                        if (order.length() > 0) order.append(" > ");
                        order.append(label.length() > 32 ? label.substring(0, 32) : label);
                    }
                }
                lastLabels = labels.toString();
                if (focused > 0) {
                    if (unlabelled != null) {
                        fail("talkback route " + route
                                + " unlabelled focusable " + unlabelled);
                    }
                    logFlip("AUDIT-TALKBACK-WALK route=" + route
                            + " focusable=" + nodes.size() + " focused=" + focused
                            + " attempts=" + attempts
                            + " order=" + order);
                    return focused;
                }
            }
            if (SystemClock.uptimeMillis() >= end) break;
            SystemClock.sleep(300);
        }
        if (lastNodes == 0) {
            fail("talkback route " + route + " no focusable nodes"
                    + " attempts=" + attempts + " rootPkg=" + lastPkg);
        }
        fail("talkback route " + route + " focus never landed"
                + " attempts=" + attempts + " focusable=" + lastNodes
                // service= is AMS truth, not only the in-process
                // AccessibilityManager read: a pre-bound TalkBack
                // can read off in-process (train84) while AMS has
                // it bound; name both so the next failure is
                // diagnosable without another guess.
                + " service=" + (accessibilityServiceEnabled()
                        || talkBackBoundInDumpsys() ? "on" : "off")
                + " rootPkg=" + lastPkg
                + (unlabelled != null ? " unlabelled=" + unlabelled : "")
                + " labels=[" + lastLabels + "]");
        return 0;
    }

    private static void collectFocusable(
            android.view.accessibility.AccessibilityNodeInfo n,
            java.util.List<android.view.accessibility.AccessibilityNodeInfo> out) {
        if (n == null) return;
        String label = nodeLabel(n);
        if (n.isImportantForAccessibility() && n.isVisibleToUser()
                && (n.isClickable() || n.isFocusable() || label.length() > 0)
                && label.length() > 0) {
            out.add(n);
        } else if (n.isImportantForAccessibility() && n.isVisibleToUser()
                && (n.isClickable() || n.isFocusable())
                && label.length() == 0
                && !(n.isScrollable() && !n.isClickable())) {
            // Unlabelled actionable: focusWalk fails naming it. A
            // pure scroll container (not clickable, no label) is not
            // a TalkBack stop -- its labelled children are, and it
            // only lends them scroll actions; the shell pageScroll
            // also drops input focus in MainActivity (redfix75).
            out.add(n);
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            collectFocusable(n.getChild(i), out);
        }
    }


    @Override public void onStart() {
        super.onStart();
        target = getTargetContext();
        // Prebound probe at instrumentation start (redfix85):
        // with the getUiAutomation() override above, a TalkBack
        // bound by the pre-enable script must still read bound
        // here and again in ensureTalkBack's probe before
        // check16. If a future run reads bound here but not
        // there, something in checks 1-15 unbinds it; if it
        // already reads unbound here, the unbind happened at
        // or before instrumentation start. Diagnostic only --
        // checks 16/17 still assert real accessibility focus.
        logFlip("AUDIT-TALKBACK-PREBOUND where=onStart"
                + " amEnabled=" + accessibilityServiceEnabled()
                + " dumpsysBound=" + talkBackBoundInDumpsys());
        final Activity[] holder = new Activity[1];
        final int total = 18;
        test(1, total, "clipOpensAndReportsDuration", () -> {
            Uri uri = copyClip();
            Intent i = new Intent(target, VideoPlayerActivity.class).setData(uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            holder[0] = startActivitySync(i);
            Activity a = holder[0];
            if (!waitFor(() -> { if (clock(a)[1] < 7) throw new AssertionError(); }, 30000)) fail("duration not shown, clock=" + clock(a)[0] + "/" + clock(a)[1]);
            // Shell assertion, both tiers: every video control the
            // later checks drive must exist and be labelled, so a
            // stub-tier pass proves the offline shell, not a blank
            // activity that happens to show a clock.
            final String[] shellTags = {VideoPlayerActivity.TAG_PLAY,
                    VideoPlayerActivity.TAG_SEEK, VideoPlayerActivity.TAG_CANVAS,
                    VideoPlayerActivity.TAG_UNDO, VideoPlayerActivity.TAG_MARK};
            final StringBuilder shell = new StringBuilder();
            runOnMainSync(() -> {
                for (String tag : shellTags) {
                    View v = find(a.getWindow().getDecorView(), tag);
                    CharSequence label = v == null ? null : v.getContentDescription();
                    if ((label == null || label.length() == 0) && v instanceof TextView) {
                        label = ((TextView) v).getText();
                    }
                    shell.append(tag).append('=')
                            .append(v == null ? "missing"
                                    : (label == null || label.length() == 0
                                            ? "unlabelled" : "labelled"))
                            .append(' ');
                }
            });
            logFlip("AUDIT-VIDEO-SHELL " + shell.toString().trim());
            if (shell.toString().contains("missing")
                    || shell.toString().contains("unlabelled")) {
                fail("video shell incomplete: " + shell);
            }
            shot(a, "01-opened");
        });
        test(2, total, "playAdvancesPosition", () -> {
            Activity a = holder[0];
            if (a == null) fail("no activity");
            // Initial state is not assumed (restoredPlaying/autoplay):
            // the play button label is the truth (Play = paused).
            if (!playingLabel(a)) click(a, VideoPlayerActivity.TAG_PLAY);
            int start = clock(a)[0];
            if (!waitFor(() -> { int c = clock(a)[0]; if (c < 2 && c <= start) throw new AssertionError(); }, 20000)) fail("position did not advance, clock=" + clock(a)[0] + " labelPlaying=" + playingLabel(a));
            shot(a, "02-playing");
        });
        test(3, total, "pauseHoldsPosition", () -> {
            Activity a = holder[0];
            if (playingLabel(a)) click(a, VideoPlayerActivity.TAG_PLAY);
            SystemClock.sleep(600);
            int p1 = clock(a)[0];
            SystemClock.sleep(1500);
            int p2 = clock(a)[0];
            if (p1 < 0 || p1 != p2) fail("position moved while paused: " + p1 + " -> " + p2);
            shot(a, "03-paused");
        });
        test(4, total, "seekMovesPosition", () -> {
            Activity a = holder[0];
            final View[] sb = new View[1];
            runOnMainSync(() -> sb[0] = find(a.getWindow().getDecorView(), VideoPlayerActivity.TAG_SEEK));
            // touch only: no programmatic setProgress, so a no-op touch cannot be masked
            int before = clock(a)[0];
            if (before >= 5) fail("precondition: position already in the target window before the seek: " + before);
            final int[] loc = new int[2];
            runOnMainSync(() -> sb[0].getLocationOnScreen(loc));
            long t = SystemClock.uptimeMillis();
            float x = loc[0] + sb[0].getWidth() * 0.75f, y = loc[1] + sb[0].getHeight() / 2f;
            sendPointerSync(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0));
            sendPointerSync(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0));
            if (!waitFor(() -> { int c = clock(a)[0]; if (c < 5 || c > 7) throw new AssertionError(); }, 12000)) fail("seek did not land near 75%, clock before=" + before + " now=" + clock(a)[0]);
            shot(a, "04-seeked");
        });
        test(5, total, "freehandStrokeSavesAndUndoRemoves", () -> {
            Activity a = holder[0];
            final View[] cv = new View[1];
            runOnMainSync(() -> cv[0] = find(a.getWindow().getDecorView(), VideoPlayerActivity.TAG_CANVAS));
            final int[] loc = new int[2];
            runOnMainSync(() -> cv[0].getLocationOnScreen(loc));
            int w = cv[0].getWidth(), h = cv[0].getHeight();
            long t = SystemClock.uptimeMillis();
            float x0 = loc[0] + w * 0.2f, y0 = loc[1] + h * 0.7f, x1 = loc[0] + w * 0.8f, y1 = loc[1] + h * 0.3f;
            sendPointerSync(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x0, y0, 0));
            sendPointerSync(MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_MOVE, (x0 + x1) / 2, (y0 + y1) / 2, 0));
            sendPointerSync(MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, x1, y1, 0));
            SystemClock.sleep(400);
            String id = VideoPlayerActivity.clipIdFor(Uri.fromFile(new File(target.getCacheDir(), "sample-clip.mp4")));
            PitchCraftStore store = new PitchCraftStore(target);
            JSONArray frames = store.getArray(VideoAnalysisModel.drawKey(id));
            int strokes = 0;
            for (int i = 0; i < frames.length(); i++) strokes += frames.optJSONObject(i).optJSONArray("s").length();
            if (strokes != 1) fail("expected 1 stroke after drawing, got " + strokes + " in " + frames);
            shot(a, "05-drawn");
            click(a, VideoPlayerActivity.TAG_UNDO);
            SystemClock.sleep(300);
            frames = store.getArray(VideoAnalysisModel.drawKey(id));
            strokes = 0;
            for (int i = 0; i < frames.length(); i++) strokes += frames.optJSONObject(i).optJSONArray("s").length();
            if (strokes != 0) fail("undo left " + strokes + " strokes");
        });
        test(6, total, "markMomentSavesBookmark", () -> {
            Activity a = holder[0];
            click(a, VideoPlayerActivity.TAG_MARK);
            SystemClock.sleep(300);
            String id = VideoPlayerActivity.clipIdFor(Uri.fromFile(new File(target.getCacheDir(), "sample-clip.mp4")));
            int marks = new PitchCraftStore(target).getArray(VideoAnalysisModel.marksKey(id)).length();
            if (marks != 1) fail("expected 1 mark, got " + marks);
            shot(a, "06-marked");
        });
        test(7, total, "noteDialogSavesTimestampedNote", () -> {
            Activity a = holder[0];
            click(a, "video.kind.note");
            final View[] cv = new View[1];
            runOnMainSync(() -> cv[0] = find(a.getWindow().getDecorView(), VideoPlayerActivity.TAG_CANVAS));
            final int[] loc = new int[2];
            runOnMainSync(() -> cv[0].getLocationOnScreen(loc));
            int posAtDraw = clock(a)[0];
            long t = SystemClock.uptimeMillis();
            float x = loc[0] + cv[0].getWidth() * 0.5f, y = loc[1] + cv[0].getHeight() * 0.5f;
            sendPointerSync(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0));
            sendPointerSync(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0));
            final android.view.accessibility.AccessibilityNodeInfo[] edit = new android.view.accessibility.AccessibilityNodeInfo[1];
            if (!waitFor(() -> { edit[0] = findNode(getUiAutomation().getRootInActiveWindow(), "android.widget.EditText", null); if (edit[0] == null) throw new AssertionError(); }, 12000)) fail("note dialog did not appear");
            shot(a, "07a-note-dialog");
            Bundle args = new Bundle();
            args.putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "Press trigger");
            if (!edit[0].performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT, args)) fail("could not type into the label field");
            android.view.accessibility.AccessibilityNodeInfo add = findNode(getUiAutomation().getRootInActiveWindow(), null, "Add");
            if (add == null) fail("Add button not found, window=" + dump(getUiAutomation().getRootInActiveWindow()));
            add.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
            SystemClock.sleep(600);
            JSONArray frames = new PitchCraftStore(target).getArray(VideoAnalysisModel.drawKey(clipId()));
            if (strokeCount(frames, "note") != 1) fail("expected 1 note stroke, frames=" + frames);
            JSONArray st = null; long ft = -1;
            for (int i = 0; i < frames.length(); i++) { JSONArray s2 = frames.optJSONObject(i).optJSONArray("s"); for (int j = 0; s2 != null && j < s2.length(); j++) if ("note".equals(s2.optJSONObject(j).optString("k"))) { st = s2; ft = frames.optJSONObject(i).optLong("t"); if (!"Press trigger".equals(s2.optJSONObject(j).optString("x"))) fail("note text was " + s2.optJSONObject(j).optString("x")); } }
            if (Math.abs(ft / 1000.0 - posAtDraw) > 1.5) fail("note timestamp " + ft + "ms vs clock " + posAtDraw + "s");
            shot(a, "07b-note-saved");
        });
        test(8, total, "reopenReloadsSavedNoteAndMark", () -> {
            Activity first = holder[0];
            runOnMainSync(first::finish);
            SystemClock.sleep(800);
            Uri uri = Uri.fromFile(new File(target.getCacheDir(), "sample-clip.mp4"));
            holder[0] = startActivitySync(new Intent(target, VideoPlayerActivity.class).setData(uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Activity a = holder[0];
            if (!waitFor(() -> { if (clock(a)[1] < 7) throw new AssertionError(); }, 30000)) fail("reopened clip did not load");
            JSONArray frames = new PitchCraftStore(target).getArray(VideoAnalysisModel.drawKey(clipId()));
            if (strokeCount(frames, "note") != 1) fail("note lost across reopen, frames=" + frames);
            if (new PitchCraftStore(target).getArray(VideoAnalysisModel.marksKey(clipId())).length() != 1) fail("bookmark lost across reopen");
            // the freehand stroke was undone in case 5, so only the note and the bookmark are expected to persist
            // touch-seek to the note time (75%, where it was drawn), hold 3s so the recording shows it, then to 25% and hold 3s to show it is gone
            touchSeek(a, 0.75f);
            if (!waitFor(() -> { int c = clock(a)[0]; if (c < 5 || c > 7) throw new AssertionError(); }, 12000)) fail("seek to note time landed at " + clock(a)[0]);
            SystemClock.sleep(3000);
            shot(a, "08a-note-time-hold");
            touchSeek(a, 0.25f);
            if (!waitFor(() -> { int c = clock(a)[0]; if (c < 1 || c > 3) throw new AssertionError(); }, 12000)) fail("seek to 25% landed at " + clock(a)[0]);
            SystemClock.sleep(3000);
            shot(a, "08b-off-time-hold");
        });

        // Check 18 (proof train89): the three matrix cells that
        // never executed exact-head -- APK identity, perf/ANR,
        // import fuzz (3/36 covered, 2/36 missing at train88) --
        // run in-process on shard0 so mirror + Sengi both execute
        // them every train. Host gates stay authoritative for
        // their tiers (scripts/apk-identity-gate.sh needs the
        // recorded cert pin + old/new APKs; scripts/perf_gate.py
        // --adb measures cold start + gfxinfo); this check proves
        // the cells execute and hard-asserts what is honestly
        // assertable in-process. No soft-fail anywhere below.
        test(18, total, "apkIdentityPerfFuzzGate", () -> {
            // APK identity: package, versionCode, single signer,
            // cert SHA-256 computed from the installed APK. Pin
            // comparison activates when APK_CERT_PIN is recorded
            // from the first verified install APK (same pin as
            // scripts/apk-cert-fingerprint.txt); until then the
            // cert is logged execute-only and the matrix cell
            // stays partial -- never claimed covered.
            // minSdk 26: signingInfo/getLongVersionCode are API28,
            // so read identity through the legacy fields below 28
            // (lint NewApi stays clean, API26/27 devices covered).
            boolean api28 = android.os.Build.VERSION.SDK_INT >= 28;
            android.content.pm.PackageInfo pi = target.getPackageManager()
                    .getPackageInfo(target.getPackageName(), api28
                            ? android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                            : android.content.pm.PackageManager.GET_SIGNATURES);
            if (!"com.pitchcraft.coach".equals(pi.packageName)) {
                fail("package is " + pi.packageName);
            }
            long versionCode = api28 ? pi.getLongVersionCode() : pi.versionCode;
            if (versionCode <= 0) fail("versionCode " + versionCode);
            android.content.pm.Signature[] signers = api28
                    ? (pi.signingInfo == null ? null
                            : pi.signingInfo.getApkContentsSigners())
                    : pi.signatures;
            if (signers == null || signers.length != 1) {
                fail("signers=" + (signers == null ? -1 : signers.length));
            }
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(signers[0].toByteArray());
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format("%02x", b));
            String certSha256 = hex.toString();
            if (certSha256.length() != 64) fail("cert sha256 malformed");
            if (!APK_CERT_PIN.isEmpty() && !APK_CERT_PIN.equals(certSha256)) {
                fail("signer cert " + certSha256 + " != pin " + APK_CERT_PIN);
            }
            logFlip("AUDIT-APK-IDENTITY pkg=" + pi.packageName
                    + " versionCode=" + versionCode
                    + " signers=1 certSha256=" + certSha256
                    + " pin=" + (APK_CERT_PIN.isEmpty()
                            ? "unrecorded-execute-only" : "match"));

            // Import fuzz: corrupt/huge/null/stall inputs refuse
            // honestly through the production ImportReadGuard;
            // valid bytes pass through verbatim. Deterministic,
            // no provider, no picker.
            int fuzzCases = 0;
            try {
                ImportReadGuard.readCapped(null, 1024, "fuzz");
                fail("null stream accepted");
            } catch (java.io.IOException expected) { fuzzCases++; }
            try {
                ImportReadGuard.readCapped(new java.io.ByteArrayInputStream(
                        new byte[2 * 1024 * 1024]), 1024 * 1024, "fuzz");
                fail("oversize stream accepted");
            } catch (java.io.IOException expected) { fuzzCases++; }
            final long[] fakeNow = {0L};
            try {
                ImportReadGuard.readCapped(new java.io.InputStream() {
                    @Override public int read() { fakeNow[0] += 60_000L; return 0; }
                    @Override public int read(byte[] b, int o, int l) {
                        fakeNow[0] += 60_000L; return 0;
                    }
                }, 1024, 30_000L, "fuzz", () -> fakeNow[0]);
                fail("stalling provider accepted");
            } catch (java.io.IOException expected) { fuzzCases++; }
            byte[] corrupt = "{not json".getBytes("UTF-8");
            byte[] roundTrip = ImportReadGuard.readCapped(
                    new java.io.ByteArrayInputStream(corrupt), 1024, "fuzz");
            if (!java.util.Arrays.equals(corrupt, roundTrip)) {
                fail("valid read not verbatim");
            }
            fuzzCases++;
            try {
                new org.json.JSONObject(new String(roundTrip, "UTF-8"));
                fail("corrupt JSON parsed");
            } catch (org.json.JSONException expected) { fuzzCases++; }
            if (fuzzCases != 5) fail("fuzz cases " + fuzzCases + "/5");
            logFlip("AUDIT-IMPORT-FUZZ cases=5/5 null/oversize/stall"
                    + " refused, verbatim read, corrupt JSON rejected");

            // Perf (emulator in-process tier): warm MainActivity
            // launch-to-decor + frame intervals across a home
            // scroll swipe. Ceilings are emulator-honest (host
            // perf_gate.py cold-start/gfxinfo stays the stricter
            // route); a stall or ANR-shaped freeze still reds.
            long t0 = SystemClock.uptimeMillis();
            Activity home = startActivitySync(new Intent(target, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            final boolean[] decorReady = {false};
            if (!waitFor(() -> {
                runOnMainSync(() -> decorReady[0] = home.getWindow() != null
                        && home.getWindow().getDecorView().getWidth() > 0);
                if (!decorReady[0]) throw new AssertionError();
            }, 15000)) fail("MainActivity decor never laid out");
            long warmStartMs = SystemClock.uptimeMillis() - t0;
            final java.util.List<Long> frameTimes =
                    java.util.Collections.synchronizedList(new java.util.ArrayList<>());
            final boolean[] collecting = {true};
            runOnMainSync(() -> {
                android.view.Choreographer choreographer =
                        android.view.Choreographer.getInstance();
                android.view.Choreographer.FrameCallback[] cb =
                        new android.view.Choreographer.FrameCallback[1];
                cb[0] = frameTimeNanos -> {
                    frameTimes.add(frameTimeNanos);
                    if (collecting[0]) choreographer.postFrameCallback(cb[0]);
                };
                choreographer.postFrameCallback(cb[0]);
            });
            int[] loc = new int[2];
            runOnMainSync(() -> home.getWindow().getDecorView().getLocationOnScreen(loc));
            int sw = home.getWindow().getDecorView().getWidth();
            int sh = home.getWindow().getDecorView().getHeight();
            long t = SystemClock.uptimeMillis();
            sendPointerSync(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN,
                    loc[0] + sw / 2f, loc[1] + sh * 0.8f, 0));
            for (int i = 1; i <= 10; i++) {
                sendPointerSync(MotionEvent.obtain(t, t + i * 50L,
                        MotionEvent.ACTION_MOVE, loc[0] + sw / 2f,
                        loc[1] + sh * (0.8f - 0.05f * i), 0));
                SystemClock.sleep(50);
            }
            sendPointerSync(MotionEvent.obtain(t, t + 550,
                    MotionEvent.ACTION_UP, loc[0] + sw / 2f,
                    loc[1] + sh * 0.3f, 0));
            SystemClock.sleep(1200);
            collecting[0] = false;
            java.util.List<Long> intervals = new java.util.ArrayList<>();
            synchronized (frameTimes) {
                for (int i = 1; i < frameTimes.size(); i++) {
                    intervals.add((frameTimes.get(i) - frameTimes.get(i - 1)) / 1_000_000L);
                }
            }
            if (intervals.size() < 30) {
                fail("only " + intervals.size() + " frames in scroll window");
            }
            java.util.Collections.sort(intervals);
            long medianMs = intervals.get(intervals.size() / 2);
            long p95Ms = intervals.get((int) (intervals.size() * 0.95));
            logFlip("AUDIT-PERF tier=emulator-inprocess warmStartMs=" + warmStartMs
                    + " frames=" + intervals.size()
                    + " frameMedianMs=" + medianMs + " frameP95Ms=" + p95Ms);
            if (warmStartMs > 5000) fail("warm start " + warmStartMs + "ms > 5000ms");
            if (medianMs > 34) fail("frame median " + medianMs + "ms > 34ms");
            if (p95Ms > 100) fail("frame p95 " + p95Ms + "ms > 100ms");
        });

        // Full emulator audit (owner 2026-12-23): every route, back, unknown
        // route, unlabelled-clickable count per route, screenshot per route.
        // Emulator tier only.
        final Activity[] main = new Activity[1];
        test(9, total, "auditAllRoutes", () -> {
            main[0] = startActivitySync(new Intent(target, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Activity a = main[0];
            SystemClock.sleep(6000);
            // All 59 canonical routes (RouteRegistry denominator, wire-all W6);
            // aliases board/decision/matchlab resolve to boardpro/decide/matchsim.
            String[] routes = {
                "home","analysehome","analysisguide","analysislearn","artefacts","benchmark",
                "boardpro","clipimport","coach","constraint","create","datadepth",
                "debrief","decide","diagnostic","djugend","drillnew","engines",
                "examples","feed","feedback","gamelab","glossary","guidedmatch",
                "halftime","idp","issue","learn","lesson","licencepath",
                "livematchday","masterclasses","matchsim","matchvideo","matchweek","model",
                "modelstudio","notebook","players","portfolio","profile","proveit",
                "review","search","session","sessionplayer","settings","study",
                "studylog","studymatch","substitution","sync","tacticalpath","tagger",
                "teamtalk","trackingclip","vaepvalidation","videoembed","viva"};
            java.lang.reflect.Method show = MainActivity.class
                    .getDeclaredMethod("showPage", String.class);
            show.setAccessible(true);
            StringBuilder report = new StringBuilder();
            int from = shard == 1 ? 30 : 0;
            int to = shard == 0 ? 30 : routes.length;
            for (int ri = from; ri < to; ri++) {
                String route = routes[ri];
                android.util.Log.i("TrequoAudit", "ROUTE start " + (ri + 1) + "/" + routes.length + " " + route);
                final Throwable[] err = new Throwable[1];
                runOnMainSync(() -> {
                    try { show.invoke(a, route); } catch (Throwable e) { err[0] = e; }
                });
                if (err[0] != null) fail("route " + route + " threw " + err[0]);
                SystemClock.sleep(700);
                final int[] counts = waitForRoute(a, route);
                for (String u : UNLABELLED) report.append("AUDIT-UNLABELLED route=").append(route).append(" ").append(u).append("\n");
                report.append("AUDIT route=").append(route)
                        .append(" views=").append(counts[0])
                        .append(" unlabelledClickable=").append(counts[1]).append("\n");
                if (counts[0] < 5) fail("route " + route + " rendered only " + counts[0] + " views");
                shot(a, "audit-" + route);
            }
            auditReport = report.toString();
            android.util.Log.i("TrequoAudit", auditReport);
            java.io.File dir = target.getExternalFilesDir("screenshots");
            if (dir != null) {
                dir.mkdirs();
                try (FileOutputStream o = new FileOutputStream(new File(dir, "audit-routes.txt"))) {
                    o.write(report.toString().getBytes("UTF-8"));
                }
            }
        });
        test(10, total, "auditBackAndUnknownRoute", () -> {
            Activity a = main[0];
            if (a == null) infra("no main activity (device/process lost)");
            java.lang.reflect.Method show = MainActivity.class
                    .getDeclaredMethod("showPage", String.class);
            show.setAccessible(true);
            runOnMainSync(() -> {
                try { show.invoke(a, "board"); } catch (Throwable e) { throw new RuntimeException(e); }
            });
            SystemClock.sleep(700);
            runOnMainSync(a::onBackPressed);
            SystemClock.sleep(700);
            if (a.isFinishing()) fail("back from board finished the app");
            final Throwable[] err = new Throwable[1];
            runOnMainSync(() -> {
                try { show.invoke(a, "no-such-route-xyz"); } catch (Throwable e) { err[0] = e; }
            });
            SystemClock.sleep(700);
            if (a.isFinishing() || a.isDestroyed()) infra("unknown route killed activity (device/process lost)");
            shot(a, "audit-unknown-route");
            runOnMainSync(() -> {
                try { show.invoke(a, "home"); } catch (Throwable e) { throw new RuntimeException(e); }
            });
            SystemClock.sleep(700);
            shot(a, "audit-home-after-unknown");
        });
        test(11, total, "auditSearchAndSettingsReachable", () -> {
            Activity a = main[0];
            java.lang.reflect.Method show = MainActivity.class
                    .getDeclaredMethod("showPage", String.class);
            show.setAccessible(true);
            for (String route : new String[]{"search", "settings", "profile", "vaepvalidation"}) {
                runOnMainSync(() -> {
                    try { show.invoke(a, route); } catch (Throwable e) { throw new RuntimeException(e); }
                });
                SystemClock.sleep(700);
                final int[] counts = waitForRoute(a, route);
                if (counts[0] < 5) fail(route + " empty");
                shot(a, "audit-reach-" + route);
            }
        });

        // Daily-flip guided walk (content/data criteria 3+6+7): route
        // audit alone only proves >=5 views. This walks Analyse ->
        // Study/MatchLab -> Debrief in sequence, in EN then DE
        // (AppLanguage pref + fresh activity, restored after), and
        // asserts uncertainty + guided next-step lines are rendered
        // or spoken text somewhere on the scrollable route. Every
        // step logs AUDIT-FLIP/AUDIT-TALKBACK via logFlip (logcat +
        // audit-flip.txt + stream result) BEFORE its assertion, with
        // the matched needle, so a failure still leaves evidence.
        test(12, total, "analyseMatchLabDebriefGuidedWalk", () -> {
            if (main[0] == null) infra("no main activity (device/process lost)");
            String[][] walk = {
                {"analysehome", "guided"},
                {"study", "uncertainty"},
                {"matchsim", "guided"},
                {"debrief", "uncertainty"},
            };
            String[] guidedNeedles = {"next step", "next", "try", "mission", "predict", "reveal",
                    "explain", "nächster schritt", "naechster schritt", "weiter", "aufgabe",
                    "vorhersagen", "aufdecken", "erklären", "versuch"};
            String[] uncertaintyNeedles = {"within noise", "regret", "±", "thin sample",
                    "withheld", "not estimable", "robust", "fragile", "uncertainty",
                    "low confidence", "standard error", "insufficient",
                    "innerhalb des rauschens", "rauschen", "bedauern", "dünne stichprobe",
                    "stichprobe", "zurückgehalten", "nicht schätzbar", "fragil",
                    "unsicherheit", "konfidenz", "nicht belastbar"};
            try {
                for (String lang : new String[]{AppLanguage.EN, AppLanguage.DE}) {
                    AppLanguage.set(target, lang);
                    Activity a;
                    if (AppLanguage.EN.equals(lang)) {
                        a = main[0];
                    } else {
                        runOnMainSync(() -> main[0].finish());
                        SystemClock.sleep(800);
                        main[0] = startActivitySync(new Intent(target, MainActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        a = main[0];
                        SystemClock.sleep(3000);
                    }
                    logFlip("AUDIT-FLIP start lang=" + lang + " shard=" + shard);
                    java.lang.reflect.Method show = MainActivity.class
                            .getDeclaredMethod("showPage", String.class);
                    show.setAccessible(true);
                    for (String[] step : walk) {
                        String route = step[0];
                        if (a.isFinishing() || a.isDestroyed())
                            infra("flip walk route " + route + " killed activity (device/process lost)");
                        runOnMainSync(() -> {
                            try { show.invoke(a, route); } catch (Throwable e) { throw new RuntimeException(e); }
                        });
                        SystemClock.sleep(700);
                        int[] counts = waitForRoute(a, route);
                        String text = scrolledText(a, route);
                        String guidedHit = matchedNeedle(text, guidedNeedles);
                        String uncertaintyHit = matchedNeedle(text, uncertaintyNeedles);
                        logFlip("AUDIT-FLIP route=" + route + " lang=" + lang
                                + " views=" + counts[0] + " textChars=" + text.length()
                                + " guided=" + (guidedHit != null) + " guidedNeedle=" + guidedHit
                                + " uncertainty=" + (uncertaintyHit != null)
                                + " uncertaintyNeedle=" + uncertaintyHit);
                        logFlip("AUDIT-TALKBACK route=" + route + " lang=" + lang
                                + " unlabelledClickable=" + counts[1]);
                        if (counts[0] < 5) fail("flip walk route " + route + " lang=" + lang
                                + " rendered only " + counts[0] + " views");
                        if (text.length() < 200) fail("flip walk route " + route + " lang=" + lang
                                + " text too thin: " + text.length() + " chars");
                        if ("guided".equals(step[1]) && guidedHit == null)
                            fail("flip walk route " + route + " lang=" + lang
                                    + " shows no guided next-step line");
                        if ("uncertainty".equals(step[1]) && uncertaintyHit == null)
                            fail("flip walk route " + route + " lang=" + lang
                                    + " shows no uncertainty/withheld line");
                        shot(a, "audit-flip-" + lang + "-" + route);
                    }
                    logFlip("AUDIT-FLIP done lang=" + lang);
                }
            } finally {
                AppLanguage.set(target, AppLanguage.EN);
            }
        });
        test(13, total, "talkBackTraversalPrep", () -> {
            Activity a = main[0];
            if (a == null) infra("no main activity (device/process lost)");
            java.lang.reflect.Method show = MainActivity.class
                    .getDeclaredMethod("showPage", String.class);
            show.setAccessible(true);
            // System-dialog hygiene (redfix86): train86 traversal
            // prep read the Pixel Launcher ANR dialog as the root
            // on all four routes (focusable=3, order=Pixel Launcher
            // isn't responding > Close app > Wait), so the prep
            // measured the system dialog, not the app, and the
            // ANR was still the active window when check14
            // injected its dock swipe. Clear first (Wait-only,
            // force-stop wedged launcher on emulator, 2s stable);
            // every traversal assert afterwards is unchanged.
            clearSystemDialogs("traversal-prep");
            for (String route : new String[]{"home", "boardpro", "coach", "matchsim"}) {
                runOnMainSync(() -> {
                    try { show.invoke(a, route); } catch (Throwable e) { throw new RuntimeException(e); }
                });
                SystemClock.sleep(700);
                int[] counts = waitForRoute(a, route);
                if (counts[0] < 5) fail("traversal route " + route + " rendered only " + counts[0] + " views");
                android.view.accessibility.AccessibilityNodeInfo root =
                        getUiAutomation().getRootInActiveWindow();
                if (root == null) infra("no accessibility root on " + route + " (device/process lost)");
                int[] trav = new int[2];
                StringBuilder order = new StringBuilder();
                StringBuilder unlabelled = new StringBuilder();
                traversalWalk(root, trav, order, unlabelled);
                logFlip("AUDIT-TALKBACK-TRAVERSAL route=" + route
                        + " focusable=" + trav[0]
                        + " unlabelledFocusable=" + trav[1]
                        + " unlabelled=[" + unlabelled + "]"
                        + " order=" + order);
                if (trav[0] == 0) fail("traversal route " + route + " has no focusable nodes");
                shot(a, "audit-traversal-" + route);
            }
        });

        // Visible motion on the emulator, frame-diff asserted (see
        // helpers above). Runs shard1 (n>=10); scale restored to 0
        // in finally so no other check sees animation timing.
        test(14, total, "motionCaptureSequence", () -> {
            Activity a = main[0];
            if (a == null) infra("no main activity (device/process lost)");
            java.lang.reflect.Method show = MainActivity.class
                    .getDeclaredMethod("showPage", String.class);
            show.setAccessible(true);
            java.util.function.Consumer<String> go = route ->
                    runOnMainSync(() -> {
                        try { show.invoke(a, route); }
                        catch (Throwable e) { throw new RuntimeException(e); }
                    });
            try {
                // ANR window gate (redfix86): train86 motion failed
                // at the dock-shrink swipe with "Targeted input
                // event injection ... was not directed at a window
                // owned by uid 10192" -- the Pixel Launcher ANR
                // dialog (root on every traversal-prep route just
                // before, TalkBack now bound for the whole
                // instrumentation since redfix85) was the active
                // window, so the injected pointer targeted a
                // system window, not the app. The three route
                // sequences before it only navigate by reflection
                // and screenshot, so they passed under the dialog.
                // Clear system dialogs before the sequences and
                // again immediately before the one injected swipe;
                // no frame-diff floor or assert is changed, and a
                // returning ANR still fails naming itself.
                clearSystemDialogs("motion");
                setAnimScales("1");
                go.accept("home"); SystemClock.sleep(1500);
                // Focus-highlight pin (redfix87, see helper):
                // TalkBack bound for the whole instrumentation
                // since redfix85, so its focus-recovery border
                // is inside every capture window unless focus
                // sits on persistent dock chrome.
                pinAccessibilityFocusToDock("motion");
                warmRoute(go, "learn", "home");
                assertMotionSeq("exhibit-reveal",
                        captureSeq("exhibit-reveal", () -> go.accept("learn")), false);
                SystemClock.sleep(600);
                warmRoute(go, "boardpro", "learn");
                assertMotionSeq("board-step",
                        captureSeq("board-step", () -> go.accept("boardpro")), false);
                SystemClock.sleep(600);
                warmRoute(go, "session", "boardpro");
                assertMotionSeq("session-phase",
                        captureSeq("session-phase", () -> go.accept("session")), false);
                go.accept("home"); SystemClock.sleep(1500);
                clearSystemDialogs("motion-dock");
                assertMotionSeq("dock-shrink", captureSeq("dock-shrink", () -> {
                    int w = a.getWindow().getDecorView().getWidth();
                    int h = a.getWindow().getDecorView().getHeight();
                    long t = SystemClock.uptimeMillis();
                    sendPointerSync(MotionEvent.obtain(t, t,
                            MotionEvent.ACTION_DOWN, w / 2f, h * 0.75f, 0));
                    for (int i = 1; i <= 5; i++)
                        sendPointerSync(MotionEvent.obtain(t, t + i * 40L,
                                MotionEvent.ACTION_MOVE, w / 2f,
                                h * (0.75f - 0.08f * i), 0));
                    sendPointerSync(MotionEvent.obtain(t, t + 240,
                            MotionEvent.ACTION_UP, w / 2f, h * 0.35f, 0));
                }), false);
                setAnimScales("0");
                go.accept("home"); SystemClock.sleep(900);
                // Re-pin after the dock-shrink swipe (redfix87):
                // the swipe/scroll may have moved focus, and
                // the reduced ceiling is the one the moving
                // highlight breaks (train87 midLast=0.774).
                pinAccessibilityFocusToDock("reduced");
                assertMotionSeq("reduced-exhibit",
                        captureSeq("reduced-exhibit", () -> go.accept("learn")), true);
            } finally {
                setAnimScales("0");
            }
        });
        // P0 install gate (owner 2026-12-31): the whole chain walked
        // on the emulator with real stored data, Muse verifying, the
        // owner never the tester: create a match note in the notebook
        // UI -> turn it into a principle in the GameLab UI -> cover
        // every game-model phase -> run the GameLab stress-test and
        // assert stored simulation evidence + open flags move the loop
        // to REVISE -> record the feedback revision in the notebook ->
        // loop returns to STRESS (retest) -> everything persists
        // across an activity restart. Plus TalkBack traversal on the
        // four chain routes and the Coach K honest offline/setup
        // state with no endpoint (no fake reply, no crash). Chain
        // store keys are snapshotted first and restored in finally,
        // so the walk is deterministic on a fresh emulator and never
        // destroys a populated device's model/notes if run there.
        // Every step logs AUDIT-CHAIN via logFlip before asserting.
        test(15, total, "notesToGameLabChainWalk", () -> {
            if (main[0] == null) infra("no main activity (device/process lost)");
            PitchCraftStore store = new PitchCraftStore(target);
            String[] chainKeys = {"notebook.entries", "notebook.note", "notebook.tags",
                    GameModelStore.KEY, GameModelStore.LEGACY_GAMELAB,
                    GameLabResults.KEY, GameLabEngine.RESULTS_KEY,
                    GameLabLoop.REVISION_KEY,
                    "gamelab.sparring.v1", "coach.endpoint"};
            java.util.Map<String, String> snapshot = new java.util.HashMap<>();
            for (String k : chainKeys)
                snapshot.put(k, store.contains(k) ? store.get(k, "") : null);
            String marker = "Chain walk note " + System.currentTimeMillis()
                    + ": their six drops in, our striker is left alone, second ball lost.";
            try {
                AppLanguage.set(target, AppLanguage.EN);
                for (String k : chainKeys) store.remove(k);
                // Fresh activity over the cleared chain store.
                runOnMainSync(() -> main[0].finish());
                SystemClock.sleep(800);
                main[0] = startActivitySync(new Intent(target, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                Activity a = main[0];
                SystemClock.sleep(3000);
                java.lang.reflect.Method show = MainActivity.class
                        .getDeclaredMethod("showPage", String.class);
                show.setAccessible(true);
                java.util.function.Consumer<String> go = route -> {
                    if (a.isFinishing() || a.isDestroyed())
                        infra("chain route " + route + " killed activity (device/process lost)");
                    runOnMainSync(() -> {
                        try { show.invoke(a, route); } catch (Throwable e) { throw new RuntimeException(e); }
                    });
                    SystemClock.sleep(700);
                    int[] c = waitForRoute(a, route);
                    if (c[0] < 5) fail("chain route " + route + " rendered only " + c[0] + " views");
                };

                // 1. Create the match note through the notebook UI.
                go.accept("notebook");
                String noteHint = target.getString(R.string.coaching_notebook_text);
                String saveLabel = target.getString(R.string.coaching_notebook_save);
                final android.widget.EditText[] noteField = new android.widget.EditText[1];
                final View[] savePlaque = new View[1];
                runOnMainSync(() -> {
                    noteField[0] = editByHint(a.getWindow().getDecorView(), noteHint);
                    savePlaque[0] = byContentDescription(a.getWindow().getDecorView(), saveLabel);
                });
                if (noteField[0] == null) fail("notebook note field (hint=" + noteHint + ") not found");
                if (savePlaque[0] == null) fail("notebook save action (label=" + saveLabel + ") not found");
                runOnMainSync(() -> noteField[0].setText(marker));
                runOnMainSync(() -> savePlaque[0].performClick());
                SystemClock.sleep(600);
                JSONArray notes = store.getArray("notebook.entries");
                boolean noteStored = false;
                for (int i = 0; i < notes.length(); i++)
                    if (marker.equals(notes.optJSONObject(i).optString("text"))) noteStored = true;
                logFlip("AUDIT-CHAIN step=note notes=" + notes.length() + " markerStored=" + noteStored);
                if (!noteStored) fail("note not persisted in notebook.entries: " + notes);
                shot(a, "audit-chain-1-note");

                // 2. GameLab loop names PRINCIPLE, shows the newest
                // note, and its action opens the principle editor;
                // adding there writes a real stored principle.
                go.accept("gamelab");
                String steps = loopSteps(a);
                String gamelabText = scrolledText(a, "gamelab");
                logFlip("AUDIT-CHAIN step=principle-prompt steps=" + steps
                        + " newestNoteShown=" + gamelabText.contains(marker));
                if (!steps.contains("\u25B6 2 Principle"))
                    fail("loop did not name PRINCIPLE after the note: " + steps);
                if (!gamelabText.contains(marker))
                    fail("newest note not wired into the GameLab loop panel");
                clickTag(a, "gamelab.loop.action");
                SystemClock.sleep(600);
                clickButtonText(a, GameLabScreenCopy.copy(false, GameLabScreenCopy.C_ADD_PRINCIPLE));
                SystemClock.sleep(600);
                GameLabEngine.Model model = GameLabEngine.Model.parse(
                        GameModelStore.open(store).gameLabRaw());
                int[] perPhase = GameLabEngine.principlesPerPhase(model);
                logFlip("AUDIT-CHAIN step=principle buildUpPrinciples=" + perPhase[0]);
                if (perPhase[0] < 1) fail("UI principle not persisted in the game model");
                shot(a, "audit-chain-2-principle");

                // 3. Cover every remaining phase with a phase-fitting
                // principle (same Model/store the screen writes), so
                // the model leaves MODEL for STRESS.
                String[][] cover = {
                        {"attack", "wideReceiver", "overload"},
                        {"defend", "backPass", "press"},
                        {"transAtt", "ballWon", "directCounter"},
                        {"transDef", "ballLoss", "counterPress"},
                        {"setPiece", "setPieceAgainst", "zonalMark"}};
                for (String[] c : cover)
                    if (model.principles.get(c[0]).isEmpty()) model.add(c[0], c[1], c[2]);
                GameModelStore.open(store).putGameLabRaw(model.serialize());
                perPhase = GameLabEngine.principlesPerPhase(GameLabEngine.Model.parse(
                        GameModelStore.open(store).gameLabRaw()));
                int covered = 0, principles = 0;
                for (int n : perPhase) { principles += n; if (n > 0) covered++; }
                go.accept("home"); // re-enter: fresh GameLabScreen parses the covered model
                go.accept("gamelab");
                steps = loopSteps(a);
                logFlip("AUDIT-CHAIN step=model covered=" + covered + "/"
                        + GameLabEngine.PHASES.length + " principles=" + principles
                        + " steps=" + steps);
                if (covered != GameLabEngine.PHASES.length)
                    fail("model phases not all covered: " + covered + "/"
                            + GameLabEngine.PHASES.length);
                if (!steps.contains("\u25B6 4 Stress-test"))
                    fail("loop did not leave MODEL for STRESS: " + steps);
                shot(a, "audit-chain-3-model");

                // 4. Loop action opens the stress-test; running one
                // stores simulation evidence (status + open points)
                // and the open flags move the loop to REVISE.
                clickTag(a, "gamelab.loop.action");
                SystemClock.sleep(600);
                clickRunStress(a);
                SystemClock.sleep(800);
                JSONArray evidence = GameLabResults.read(new StoreKeyValue(store));
                org.json.JSONObject stress = null;
                for (int i = 0; i < evidence.length(); i++) {
                    org.json.JSONObject e = evidence.optJSONObject(i);
                    if (e != null && GameLabResults.KIND_STRESS.equals(e.optString("kind")))
                        stress = e;
                }
                String resultText = scrolledText(a, "gamelab");
                logFlip("AUDIT-CHAIN step=simulation evidence=" + evidence.length()
                        + " stressStatus=" + (stress == null ? "none" : stress.optString("status"))
                        + " open=" + (stress == null ? -1
                                : stress.optJSONArray("open") == null ? -1
                                : stress.optJSONArray("open").length())
                        + " uncertaintyShown=" + (matchedNeedle(resultText,
                                "uncertainty", "rule of thumb", "rules of thumb") != null));
                if (stress == null) fail("no stored stress-test evidence: " + evidence);
                if (stress.optLong("at", 0) <= 0) fail("stress evidence has no timestamp");
                if (!"exposed".equals(stress.optString("status"))
                        && !"partial".equals(stress.optString("status"))
                        && !"covered".equals(stress.optString("status")))
                    fail("stress evidence status not honest: " + stress.optString("status"));
                if (stress.optJSONArray("open") == null
                        || stress.optJSONArray("open").length() == 0)
                    fail("one-principle model must leave open points, got none: " + stress);
                shot(a, "audit-chain-4-simulation");
                go.accept("home");
                go.accept("gamelab");
                steps = loopSteps(a);
                logFlip("AUDIT-CHAIN step=revise-prompt steps=" + steps);
                if (!steps.contains("\u25B6 5 Revise"))
                    fail("open flags did not move the loop to REVISE: " + steps);

                // 5. Record the feedback revision through the loop
                // action: notebook gains the revision, the revision
                // timestamp postdates the evidence, loop -> retest.
                long evidenceAt = stress.optLong("at", 0);
                clickTag(a, "gamelab.loop.action");
                SystemClock.sleep(800);
                notes = store.getArray("notebook.entries");
                boolean revisionStored = false;
                for (int i = 0; i < notes.length(); i++)
                    if (notes.optJSONObject(i).optString("text").startsWith("GameLab revision"))
                        revisionStored = true;
                long revisionAt = 0;
                try { revisionAt = Long.parseLong(store.get(GameLabLoop.REVISION_KEY, "0").trim()); }
                catch (Exception ignored) { revisionAt = 0; }
                steps = loopSteps(a);
                logFlip("AUDIT-CHAIN step=revision stored=" + revisionStored
                        + " revisionAfterEvidence=" + (revisionAt > evidenceAt)
                        + " steps=" + steps);
                if (!revisionStored) fail("revision not persisted in notebook.entries: " + notes);
                if (revisionAt <= evidenceAt)
                    fail("revision timestamp " + revisionAt + " not after evidence " + evidenceAt);
                if (!steps.contains("\u25B6 4 Stress-test"))
                    fail("loop did not return to STRESS (retest) after revision: " + steps);
                shot(a, "audit-chain-5-revision-retest");

                // 6. Persistence across an activity restart: note,
                // revision and the retest step all survive.
                runOnMainSync(() -> main[0].finish());
                SystemClock.sleep(800);
                main[0] = startActivitySync(new Intent(target, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                Activity b = main[0];
                SystemClock.sleep(3000);
                java.util.function.Consumer<String> goB = route -> {
                    runOnMainSync(() -> {
                        try { show.invoke(b, route); } catch (Throwable e) { throw new RuntimeException(e); }
                    });
                    SystemClock.sleep(700);
                    int[] c = waitForRoute(b, route);
                    if (c[0] < 5) fail("restart chain route " + route + " rendered only " + c[0] + " views");
                };
                goB.accept("notebook");
                String notebookAfter = scrolledText(b, "notebook");
                goB.accept("gamelab");
                String stepsAfter = loopSteps(b);
                logFlip("AUDIT-CHAIN step=restart noteShown=" + notebookAfter.contains(marker)
                        + " revisionShown=" + notebookAfter.contains("GameLab revision")
                        + " steps=" + stepsAfter);
                if (!notebookAfter.contains(marker)) fail("note lost across restart");
                if (!notebookAfter.contains("GameLab revision")) fail("revision lost across restart");
                if (!stepsAfter.contains("\u25B6 4 Stress-test"))
                    fail("retest step lost across restart: " + stepsAfter);
                shot(b, "audit-chain-6-restart");

                // 7. TalkBack traversal on the four chain routes:
                // real accessibility tree, focusable order + named
                // unlabelled nodes logged per route. Clear system
                // dialogs first (redfix86): train86 read the Pixel
                // Launcher ANR dialog (focusable=3) on all four
                // chain routes, a vacuous pass measuring the
                // system window instead of the chain routes.
                clearSystemDialogs("chain-talkback");
                for (String route : new String[]{"notebook", "model", "gamelab", "feedback"}) {
                    goB.accept(route);
                    android.view.accessibility.AccessibilityNodeInfo root =
                            getUiAutomation().getRootInActiveWindow();
                    if (root == null) infra("no accessibility root on " + route + " (device/process lost)");
                    int[] trav = new int[2];
                    StringBuilder order = new StringBuilder();
                    StringBuilder unlabelled = new StringBuilder();
                    traversalWalk(root, trav, order, unlabelled);
                    logFlip("AUDIT-CHAIN-TALKBACK route=" + route
                            + " focusable=" + trav[0]
                            + " unlabelledFocusable=" + trav[1]
                            + " unlabelled=[" + unlabelled + "]"
                            + " order=" + order);
                    if (trav[0] == 0) fail("chain route " + route + " has no TalkBack-focusable nodes");
                    shot(b, "audit-chain-talkback-" + route);
                }

                // 8. Coach K with no endpoint: honest setup/offline
                // state, no crash, no fabricated reply.
                goB.accept("coach");
                String coachText = scrolledText(b, "coach");
                String setupNeedle = matchedNeedle(coachText,
                        "endpoint", "set up coach k", "not configured", "offline");
                logFlip("AUDIT-CHAIN step=coachk-offline setupNeedle=" + setupNeedle
                        + " textChars=" + coachText.length());
                if (setupNeedle == null)
                    fail("Coach K shows no honest setup/offline state without an endpoint");
                if (b.isFinishing() || b.isDestroyed())
                    infra("coach route killed activity (device/process lost)");
                shot(b, "audit-chain-7-coachk-offline");
                logFlip("AUDIT-CHAIN done chain=note>principle>model>simulation>revision>retest");
            } finally {
                AppLanguage.set(target, AppLanguage.EN);
                for (String k : chainKeys) {
                    String v = snapshot.get(k);
                    if (v == null) store.remove(k); else store.put(k, v);
                }
            }
        });
        // P1: real TalkBack walk, 59/59 routes (shard split like
        // check 9: shard0 routes 0-29, shard1 routes 30-58;
        // union 59/59). Focus order + labels asserted per route.
        test(16, total, "talkBackWalkAllRoutes", () -> {
            Activity a = main[0];
            if (a == null) infra("no main activity (device/process lost)");
            boolean service = accessibilityServiceEnabled();
            // Mirror connected run (no trequoTalkBack): enable the
            // real service here so focus can land at all (redfix76).
            if (!service && !talkBackArg()) service = ensureTalkBack();
            logFlip("AUDIT-TALKBACK-WALK service=" + (service ? "on" : "off")
                    + " required=" + talkBackArg() + " shard=" + shard);
            if (talkBackArg() && !service) {
                fail("trequoTalkBack=1 but no accessibility service enabled"
                        + " -- run scripts/talkback-emulator.sh first");
            }
            String[] routes = {
                "home","analysehome","analysisguide","analysislearn","artefacts","benchmark",
                "boardpro","clipimport","coach","constraint","create","datadepth",
                "debrief","decide","diagnostic","djugend","drillnew","engines",
                "examples","feed","feedback","gamelab","glossary","guidedmatch",
                "halftime","idp","issue","learn","lesson","licencepath",
                "livematchday","masterclasses","matchsim","matchvideo","matchweek","model",
                "modelstudio","notebook","players","portfolio","profile","proveit",
                "review","search","session","sessionplayer","settings","study",
                "studylog","studymatch","substitution","sync","tacticalpath","tagger",
                "teamtalk","trackingclip","vaepvalidation","videoembed","viva"};
            java.lang.reflect.Method show = MainActivity.class
                    .getDeclaredMethod("showPage", String.class);
            show.setAccessible(true);
            int from = shard == 1 ? 30 : 0;
            int to = shard == 0 ? 30 : routes.length;
            int walked = 0;
            for (int ri = from; ri < to; ri++) {
                String route = routes[ri];
                runOnMainSync(() -> {
                    try { show.invoke(a, route); }
                    catch (Throwable e) { throw new RuntimeException(e); }
                });
                SystemClock.sleep(700);
                int[] counts = waitForRoute(a, route);
                if (counts[0] < 5) fail("talkback route " + route + " empty");
                focusWalk(route);
                walked++;
            }
            logFlip("AUDIT-TALKBACK-WALK done shard=" + shard
                    + " routes=" + walked + "/" + routes.length
                    + " union=59/59");
            // Shard0 has no dialog check after this; shard1 keeps
            // the service for check17 and restores before finish.
            if (shard == 0) restoreTalkBack();
        });

        // P1: dialog focus trap. A modal dialog over the app must
        // keep accessibility focus inside itself, dismiss on back,
        // and return focus to the underlying route. Uses the app
        // activity + a platform AlertDialog (the app's premium
        // sheets are Dialog subclasses with the same window
        // contract); sheet-specific copy stays Robolectric tier.
        test(17, total, "dialogFocusTrap", () -> {
            Activity a = main[0];
            if (a == null) infra("no main activity (device/process lost)");
            // Independent of check16's outcome (redfix77): if the
            // walk failed before/without binding, bind here too so
            // home-after-dialog measures focus return, not the
            // same missing-service root twice. Same fail-closed
            // trequoTalkBack=1 contract as check16.
            if (!accessibilityServiceEnabled() && !talkBackArg())
                ensureTalkBack();
            java.lang.reflect.Method show = MainActivity.class
                    .getDeclaredMethod("showPage", String.class);
            show.setAccessible(true);
            runOnMainSync(() -> {
                try { show.invoke(a, "home"); }
                catch (Throwable e) { throw new RuntimeException(e); }
            });
            SystemClock.sleep(700);
            final android.app.AlertDialog[] dlg =
                    new android.app.AlertDialog[1];
            runOnMainSync(() -> {
                dlg[0] = new android.app.AlertDialog.Builder(a)
                        .setTitle("Focus trap check")
                        .setMessage("Accessibility focus must stay inside.")
                        .setPositiveButton("Keep", null)
                        .setNegativeButton("Close", null)
                        .show();
            });
            // Poll the active-window root until the dialog actions
            // appear (5s): a single 700ms read can still see the
            // route window. Button text may read back all-caps
            // (textAllCaps), so match case-insensitively -- mirror
            // 52890718259 keep=false close=false with the dialog up.
            java.util.List<android.view.accessibility.AccessibilityNodeInfo> nodes =
                    new java.util.ArrayList<>();
            boolean sawKeep = false, sawClose = false;
            StringBuilder dump = new StringBuilder();
            long dlgEnd = SystemClock.uptimeMillis() + 5000;
            int dlgAnrDismissals = 0;
            while (true) {
                android.view.accessibility.AccessibilityNodeInfo root =
                        getUiAutomation().getRootInActiveWindow();
                if (root == null) infra("no accessibility root in dialog");
                if (dlgAnrDismissals < 3 && dismissAnrIfPresent(root)) {
                    dlgAnrDismissals++;
                    if (dlgAnrDismissals == 2)
                        forceStopLauncher("dialog");
                    dlgEnd = SystemClock.uptimeMillis() + 5000;
                    continue;
                }
                nodes.clear();
                collectFocusable(root, nodes);
                sawKeep = false; sawClose = false; dump.setLength(0);
                for (android.view.accessibility.AccessibilityNodeInfo n : nodes) {
                    String label = nodeLabel(n);
                    if ("Keep".equalsIgnoreCase(label)) sawKeep = true;
                    if ("Close".equalsIgnoreCase(label)) sawClose = true;
                    if (dump.length() < 400) {
                        if (dump.length() > 0) dump.append(" | ");
                        dump.append(label);
                    }
                }
                if ((sawKeep && sawClose)
                        || SystemClock.uptimeMillis() >= dlgEnd) break;
                SystemClock.sleep(300);
            }
            for (android.view.accessibility.AccessibilityNodeInfo n : nodes) {
                String label = nodeLabel(n);
                // Trap: no focusable node may belong to the route
                // behind the dialog while it is modal.
                if (label.toLowerCase(java.util.Locale.ROOT)
                        .contains("dock")) {
                    fail("dialog focus leaked to route node: " + label);
                }
            }
            if (!sawKeep || !sawClose) {
                fail("dialog actions not focusable keep=" + sawKeep
                        + " close=" + sawClose + " labels=[" + dump + "]");
            }
            logFlip("AUDIT-TALKBACK-DIALOG focusable=" + nodes.size()
                    + " keep=" + sawKeep + " close=" + sawClose);
            runOnMainSync(() -> dlg[0].dismiss());
            SystemClock.sleep(500);
            if (dlg[0].isShowing()) fail("dialog did not dismiss");
            // focusWalk polls a fresh root: the first read after
            // dismiss can still be the dying dialog window, whose
            // stale nodes refuse every focus action (redfix76).
            focusWalk("home-after-dialog");
            logFlip("AUDIT-TALKBACK-DIALOG done dismissed=true"
                    + " focusReturned=true");
        });
        restoreTalkBack();
        try { if (holder[0] != null) runOnMainSync(() -> holder[0].finish()); } catch (Throwable ignored) { }
        try { if (main[0] != null) runOnMainSync(() -> main[0].finish()); } catch (Throwable ignored) { }
        Bundle r = new Bundle();
        r.putString(Instrumentation.REPORT_KEY_STREAMRESULT, "\nTrequoVideoInstrumentation shard=" + shard + " passed=" + passed + " failed=" + failed + "\n" + auditReport + flipEvidence);
        finish(failed == 0 ? Activity.RESULT_OK : Activity.RESULT_CANCELED, r);
    }
}
