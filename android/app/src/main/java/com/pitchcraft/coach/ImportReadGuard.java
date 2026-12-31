package com.pitchcraft.coach;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Guarded read of a user-picked import file (P2 import fuzz, 2026-12-31).
 *
 * <p>SAF providers are untrusted and can be slow, huge, corrupt or gone.
 * Every failure is an honest {@link IOException} the caller turns into a
 * banner with a retry step; nothing partial is returned, so nothing
 * partial can be stored and no data is invented to fill a gap.
 *
 * <ul>
 *   <li>Size cap: reading stops and refuses once {@code maxBytes} is
 *       exceeded; the whole file is never buffered beyond the cap.</li>
 *   <li>Provider stall: if no chunk arrives within
 *       {@code stallMillis} of the previous chunk (checked between
 *       chunks, the only portable point), the import refuses as timed
 *       out instead of holding the serialised import queue forever.</li>
 *   <li>Cancel: thread interruption between chunks refuses as
 *       cancelled; the caller states nothing was changed.</li>
 *   <li>Null stream (provider returned nothing) refuses, never NPEs.</li>
 * </ul>
 *
 * Pure Java with an injectable clock so every branch is JVM-testable
 * without a device, a picker, or a real provider.
 */
final class ImportReadGuard {

    /** Default stall budget for a SAF provider between chunks. */
    static final long STALL_MILLIS = 30_000L;

    interface Clock {
        long nowMillis();
    }

    private ImportReadGuard() {
    }

    static byte[] readCapped(InputStream in, int maxBytes, String label)
            throws IOException {
        return readCapped(in, maxBytes, STALL_MILLIS, label,
                System::currentTimeMillis);
    }

    static byte[] readCapped(InputStream in, int maxBytes, long stallMillis,
                             String label, Clock clock) throws IOException {
        String name = label == null || label.trim().isEmpty()
                ? "Import file" : label.trim();
        if (in == null) {
            throw new IOException(name + " could not be opened. "
                    + "The file provider returned nothing; pick the file again.");
        }
        if (maxBytes <= 0) {
            throw new IOException(name + " has no usable size limit; "
                    + "nothing was imported.");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        long lastChunkAt = clock.nowMillis();
        while (true) {
            if (Thread.currentThread().isInterrupted()) {
                throw new IOException("Import cancelled. "
                        + "Nothing on this device was changed.");
            }
            int n = in.read(buf);
            long now = clock.nowMillis();
            if (n < 0) break;
            if (n == 0) {
                // A provider returning 0-byte reads forever must not
                // spin the import queue; treat it as a stall.
                if (now - lastChunkAt > stallMillis) {
                    throw new IOException(name + " timed out: the file "
                            + "provider stopped sending data. "
                            + "Nothing was imported; pick the file again.");
                }
                try {
                    Thread.sleep(10L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Import cancelled. "
                            + "Nothing on this device was changed.");
                }
                continue;
            }
            if (now - lastChunkAt > stallMillis) {
                throw new IOException(name + " timed out: the file "
                        + "provider stopped sending data. "
                        + "Nothing was imported; pick the file again.");
            }
            lastChunkAt = now;
            if (out.size() + n > maxBytes) {
                String cap = maxBytes >= 1024 * 1024
                        ? (maxBytes / (1024 * 1024)) + " MB"
                        : maxBytes + " bytes";
                throw new IOException(name + " is over " + cap + "; "
                        + "shorten the window and import again. "
                        + "Nothing was imported.");
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }
}
