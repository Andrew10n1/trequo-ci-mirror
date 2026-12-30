package com.pitchcraft.coach;

import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Lane 6 (2026-12-22): write-then-share for coaching exports (playlist JSON,
 * telestration JSON/PNG). Files land in cache/exports and leave through
 * {@link ExportProvider} with a temporary read grant — the same route the
 * board PNG/GIF/MP4 use. Writing happens on the worker thread; the chooser
 * opens on the UI thread. Failures toast honestly, never a dead button.
 */
final class CoachingExportShare {
    private CoachingExportShare() {}

    static void shareTextFile(MainActivity a, String fileName, String content,
                              String chooserTitle) {
        // An empty export shared as success is a dead end for the receiver:
        // fail honestly here, before any file is written.
        if (content == null || content.trim().isEmpty()
                || !ExportFiles.isShareableName(fileName)) {
            a.toastError(a.getString(R.string.coaching_export_failed));
            return;
        }
        final byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        shareBytes(a, fileName, bytes, chooserTitle);
    }

    static void sharePng(MainActivity a, String fileName, Bitmap bitmap,
                         String chooserTitle) {
        if (bitmap == null || bitmap.isRecycled()
                || !ExportFiles.isShareableName(fileName)) {
            if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
            a.toastError(a.getString(R.string.coaching_export_failed));
            return;
        }
        final File dir = ExportProvider.exportDir(a);
        try {
            a.submitWorker(() -> {
                File file = new File(dir, fileName);
                boolean ok = false;
                try (FileOutputStream out = new FileOutputStream(file)) {
                    ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                } catch (Exception e) {
                    ok = false;
                } finally {
                    if (!ok || !file.isFile() || file.length() == 0) {
                        ok = false;
                        if (file.exists()) file.delete();
                    }
                    bitmap.recycle();
                }
                final boolean success = ok;
                a.runOnUiThread(() -> {
                    if (!success) {
                        a.toastError(a.getString(R.string.coaching_export_failed));
                        return;
                    }
                    openChooser(a, file, chooserTitle);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            bitmap.recycle();
            a.toastError(a.getString(R.string.coaching_export_failed));
        }
    }

    private static void shareBytes(MainActivity a, String fileName, byte[] bytes,
                                   String chooserTitle) {
        final File dir = ExportProvider.exportDir(a);
        try {
            a.submitWorker(() -> {
                File file = new File(dir, fileName);
                boolean ok = false;
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(bytes);
                    out.flush();
                    ok = file.isFile() && file.length() == bytes.length;
                } catch (Exception e) {
                    ok = false;
                }
                if (!ok && file.exists()) file.delete();
                final boolean success = ok;
                a.runOnUiThread(() -> {
                    if (!success) {
                        a.toastError(a.getString(R.string.coaching_export_failed));
                        return;
                    }
                    openChooser(a, file, chooserTitle);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            a.toastError(a.getString(R.string.coaching_export_failed));
        }
    }

    static void openChooser(MainActivity a, File file, String chooserTitle) {
        if (a.isFinishing() || a.isDestroyed()) return;
        String mime = file == null ? null : ExportFiles.mimeFor(file.getName());
        if (mime == null || !file.isFile() || file.length() == 0) {
            a.toastError(a.getString(R.string.coaching_export_failed));
            return;
        }
        try {
            Uri uri = ExportProvider.uriFor(file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(mime);
            send.putExtra(Intent.EXTRA_SUBJECT, chooserTitle);
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.setClipData(ClipData.newRawUri(chooserTitle, uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(send, chooserTitle));
        } catch (RuntimeException e) {
            a.toastError(a.getString(R.string.coaching_export_failed));
        }
    }
}
