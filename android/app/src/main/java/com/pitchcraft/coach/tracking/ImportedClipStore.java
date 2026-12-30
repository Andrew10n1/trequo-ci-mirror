package com.pitchcraft.coach.tracking;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Atomic commit for the shared imported tracking clip and the Metrica
 * event bundle that belongs beside it (fix-all lane 1, 24 Dec 2026;
 * lane C P0.1).
 *
 * <p>Before this store, Metrica and SkillCorner imports both wrote
 * {@code tracking-import-clip.json} with a plain {@code Files.write}:
 * a truncated/failed write destroyed the previous clip, a SkillCorner
 * (or generic CSV/JSON) import left the previous Metrica event bundle
 * sitting beside a clip it did not belong to, the Metrica bundle was
 * saved only after the clip (so a bundle failure left new clip + old
 * events), and background imports checked their generation only before
 * UI updates, so two imports could interleave clip and events.
 *
 * <p>Commit protocol, all under one process-wide lock so concurrent
 * imports serialise instead of interleaving:
 * <ol>
 *   <li>The caller's generation check runs inside the lock, before any
 *       file is touched; a superseded import writes nothing.</li>
 *   <li>Previous clip, Metrica bundle and pairing marker are snapshotted
 *       in memory for rollback.</li>
 *   <li>Bundle first: a Metrica bundle is saved via
 *       {@link ImportedEventFrameStore#save} (its own temp+rename); a
 *       clip-only import instead clears any stale Metrica bundle, so
 *       events from a previous clip never sit beside a new one. The
 *       StatsBomb 360 bundle is a different kind and is untouched.</li>
 *   <li>The clip is written to a unique temp file in the same directory,
 *       fsynced, then renamed over the target (atomic where the
 *       filesystem allows), so readers see the old clip or the new one,
 *       never a truncated mix.</li>
 *   <li>A pairing marker (import id, kind, clip SHA-256 + length) is
 *       renamed into place last; it is the commit point
 *       {@link #pairingState} verifies.</li>
 *   <li>Any failure rolls clip, bundle and marker back to the snapshot
 *       and rethrows; the previous pair stays intact and readable.</li>
 * </ol>
 *
 * <p>Pure {@code java.io}/{@code java.nio} (filesDir passed in), like
 * {@link ImportedEventFrameStore}, so it is unit-testable without
 * Android. Personal unpublished build; nothing here fetches or bundles
 * data — it only persists what the owner picked.
 */
public final class ImportedClipStore {

    /** Shared imported-clip file in filesDir (name unchanged). */
    public static final String CLIP_FILE = "tracking-import-clip.json";
    /** Pairing marker written last at each commit. */
    public static final String PAIR_FILE = "tracking-import-clip.pair";

    private static final Object LOCK = new Object();

    private ImportedClipStore() {}

    /** Thrown when the caller's generation check fails inside the lock. */
    public static final class SupersededException extends IOException {
        public SupersededException(String message) {
            super(message);
        }
    }

    /** What a commit did, for honest status wording. */
    public static final class CommitResult {
        public final String importId;
        /** True when a stale Metrica bundle was cleared (clip-only). */
        public final boolean clearedStaleBundle;

        CommitResult(String importId, boolean clearedStaleBundle) {
            this.importId = importId;
            this.clearedStaleBundle = clearedStaleBundle;
        }
    }

    /** Clip↔bundle pairing as found on disk. */
    public enum PairingState {
        /** No imported clip stored. */
        NO_CLIP,
        /** Clip present but no marker (pre-fix import, or marker lost):
         *  pairing with any stored bundle is unverified. */
        UNVERIFIED_LEGACY,
        /** Marker hash matches the clip and the bundle kind agrees. */
        MATCHED,
        /** Marker exists but the clip bytes or bundle kind disagree:
         *  the stored events must not be read as belonging to the clip. */
        MISMATCHED
    }

    /**
     * Commit a clip together with its Metrica event bundle, or
     * ({@code bundle == null}) as a clip-only import that clears any
     * stale Metrica bundle. {@code stillCurrent} is the caller's
     * generation check, evaluated inside the lock before any write;
     * pass {@code null} when the caller has no generation (synchronous
     * UI-thread imports still serialise on the lock).
     */
    public static CommitResult commit(File filesDir, String clipJson,
                                      ImportedEventFrameStore.Bundle bundle,
                                      BooleanSupplier stillCurrent)
            throws IOException {
        if (filesDir == null) throw new IOException("no storage directory");
        if (clipJson == null || clipJson.trim().isEmpty()) {
            throw new IOException("empty clip; nothing stored");
        }
        if (bundle != null
                && bundle.kind != ImportedEventFrameStore.Kind.METRICA_USER_FILES) {
            throw new IOException("only a Metrica bundle pairs with the "
                    + "imported clip; got " + bundle.kind);
        }
        synchronized (LOCK) {
            if (stillCurrent != null && !stillCurrent.getAsBoolean()) {
                throw new SupersededException(
                        "import superseded before save; nothing written");
            }
            if (!filesDir.isDirectory() && !filesDir.mkdirs()) {
                throw new IOException(
                        "storage directory unavailable: " + filesDir);
            }
            File clipFile = new File(filesDir, CLIP_FILE);
            File pairFile = new File(filesDir, PAIR_FILE);
            File bundleFile = ImportedEventFrameStore.fileFor(filesDir,
                    ImportedEventFrameStore.Kind.METRICA_USER_FILES);
            byte[] prevClip = readOrNull(clipFile);
            byte[] prevPair = readOrNull(pairFile);
            byte[] prevBundle = readOrNull(bundleFile);
            String importId = UUID.randomUUID().toString();
            byte[] clipBytes = clipJson.getBytes(StandardCharsets.UTF_8);
            boolean clearedStale = false;
            try {
                // Bundle first: if this fails, the old clip is untouched.
                if (bundle != null) {
                    ImportedEventFrameStore.save(filesDir, bundle);
                } else if (prevBundle != null) {
                    Files.deleteIfExists(bundleFile.toPath());
                    clearedStale = true;
                }
                writeAtomically(clipFile, clipBytes);
                String marker = "trequo.imported-clip-pair/1\n"
                        + "importId=" + importId + "\n"
                        + "kind=" + (bundle != null
                                ? "METRICA_USER_FILES" : "CLIP_ONLY") + "\n"
                        + "clipBytes=" + clipBytes.length + "\n"
                        + "clipSha256=" + sha256Hex(clipBytes) + "\n"
                        + "committedAtEpochMs="
                        + System.currentTimeMillis() + "\n";
                writeAtomically(pairFile,
                        marker.getBytes(StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException e) {
                // Roll the whole pair back; a failed import must leave
                // the previous clip + events exactly as they were.
                restoreQuietly(clipFile, prevClip);
                restoreQuietly(bundleFile, prevBundle);
                restoreQuietly(pairFile, prevPair);
                throw e;
            }
            return new CommitResult(importId, clearedStale);
        }
    }

    /** Verify the stored clip against its pairing marker and bundle. */
    public static PairingState pairingState(File filesDir) {
        if (filesDir == null) return PairingState.NO_CLIP;
        synchronized (LOCK) {
            File clipFile = new File(filesDir, CLIP_FILE);
            if (!clipFile.isFile()) return PairingState.NO_CLIP;
            File pairFile = new File(filesDir, PAIR_FILE);
            if (!pairFile.isFile()) return PairingState.UNVERIFIED_LEGACY;
            try {
                String marker = new String(Files.readAllBytes(
                        pairFile.toPath()), StandardCharsets.UTF_8);
                String kind = markerValue(marker, "kind");
                String sha = markerValue(marker, "clipSha256");
                byte[] clipBytes = Files.readAllBytes(clipFile.toPath());
                if (sha == null || !sha.equals(sha256Hex(clipBytes))) {
                    return PairingState.MISMATCHED;
                }
                boolean bundlePresent = ImportedEventFrameStore.fileFor(
                        filesDir,
                        ImportedEventFrameStore.Kind.METRICA_USER_FILES)
                        .isFile();
                if ("METRICA_USER_FILES".equals(kind)) {
                    return bundlePresent ? PairingState.MATCHED
                            : PairingState.MISMATCHED;
                }
                if ("CLIP_ONLY".equals(kind)) {
                    return bundlePresent ? PairingState.MISMATCHED
                            : PairingState.MATCHED;
                }
                return PairingState.MISMATCHED;
            } catch (IOException e) {
                return PairingState.MISMATCHED;
            }
        }
    }

    /**
     * Clear the imported clip, its pairing marker and the Metrica
     * bundle paired with it, under the same lock. True when a clip was
     * present. The StatsBomb 360 bundle is not touched.
     */
    public static boolean clear(File filesDir) {
        if (filesDir == null) return false;
        synchronized (LOCK) {
            boolean hadClip = new File(filesDir, CLIP_FILE).delete();
            new File(filesDir, PAIR_FILE).delete();
            ImportedEventFrameStore.clear(filesDir,
                    ImportedEventFrameStore.Kind.METRICA_USER_FILES);
            return hadClip;
        }
    }

    // ------------------------------------------------------------ internals --

    private static byte[] readOrNull(File file) throws IOException {
        return file.isFile() ? Files.readAllBytes(file.toPath()) : null;
    }

    private static void restoreQuietly(File file, byte[] previous) {
        try {
            if (previous == null) {
                Files.deleteIfExists(file.toPath());
            } else {
                writeAtomically(file, previous);
            }
        } catch (IOException e) {
            // Rollback is best-effort; pairingState() will report a
            // mismatch rather than let stale events read as paired.
            android.util.Log.w("Trequo", "clip store rollback failed", e);
        }
    }

    /** Unique temp file + fsync + rename; never truncates the target. */
    static void writeAtomically(File target, byte[] bytes)
            throws IOException {
        File dir = target.getParentFile();
        File tmp = new File(dir, target.getName() + "."
                + UUID.randomUUID() + ".tmp");
        try {
            Files.write(tmp.toPath(), bytes);
            try (java.io.FileOutputStream out =
                         new java.io.FileOutputStream(tmp, true)) {
                out.getFD().sync();
            }
            try {
                Files.move(tmp.toPath(), target.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicFailed) {
                Files.move(tmp.toPath(), target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp.toPath());
        }
    }

    private static String markerValue(String marker, String key) {
        for (String line : marker.split("\n")) {
            if (line.startsWith(key + "=")) {
                return line.substring(key.length() + 1).trim();
            }
        }
        return null;
    }

    static String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(bytes);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is mandatory on every Java/Android runtime.
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
