package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Local backup export and import through the system file picker (Storage Access Framework).
 * Nothing leaves the device: the user chooses where the JSON file goes and where it comes from.
 * Secrets, the sync token and unsent drafts are excluded by {@link PitchCraftStore#snapshot()}.
 */
final class BackupActions {
    static final int REQ_EXPORT = 4701;
    static final int REQ_IMPORT = 4702;

    /** A backup above this is refused rather than parsed: the app's own data is far smaller. */
    private static final int MAX_BYTES = 8 * 1024 * 1024;

    /**
     * The data as it was before the last import or cloud restore, persisted under
     * {@code backup.undo} (excluded from snapshots, preserved across restores) so
     * one wrong file — or one wrong cloud restore — is not irreversible even after
     * process death. Previously this was an in-memory static covering local import
     * only; a cloud restore could not be undone at all (12 Dec 2026).
     */
    static final String KEY_UNDO = "backup.undo";
    static final String KEY_UNDO_SOURCE = "backup.undoSource";

    private BackupActions() {
    }

    static void export(Activity a) {
        String stamp = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "trequo-backup-" + stamp + ".json");
        start(a, i, REQ_EXPORT);
    }

    static void importFrom(Activity a) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
        start(a, i, REQ_IMPORT);
    }

    /** A picker that has no handler must show the reason, not throw ActivityNotFoundException. */
    private static void start(Activity a, Intent i, int code) {
        try {
            a.startActivityForResult(i, code);
        } catch (Exception e) {
            if (a instanceof MainActivity) {
                ((MainActivity) a).onBackupFinished("This device has no file picker available, so the backup was not opened.", false);
            }
        }
    }

    /** Writes the snapshot to the chosen document. Returns the user-facing message. */
    static String write(Activity a, PitchCraftStore store, Uri uri) {
        if (uri == null) return null;
        try {
            JSONObject snapshot = store.snapshotComplete();
            byte[] bytes = snapshot.toString(2).getBytes("UTF-8");
            try (OutputStream out = a.getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) return "The chosen file could not be opened for writing.";
                out.write(bytes);
                out.flush();
            }
            // Health card: an export only counts once the file is written.
            BackupHealth.recordExport(store, snapshot, bytes.length);
            BackupHealth.markGuideSeen(store);
            return "Backup saved (" + BackupHealth.sizeText(bytes.length)
                    + "). Run the restore test in Settings > Your data to check it.";
        } catch (Exception e) {
            return "The backup was not saved: " + e.getMessage();
        }
    }

    /**
     * Import with preview (12 Dec 2026): the chosen file is parsed and
     * validated, then a diff preview (per-store record counts before ->
     * after, replaced/new/removed, refused entries) is shown BEFORE
     * anything is applied. Cancel leaves state untouched — the preview is
     * computed purely and the undo snapshot is only saved on confirm, so a
     * refused or cancelled file cannot clobber an earlier undo snapshot.
     * Returns null: the outcome is reported through the dialog buttons via
     * {@link MainActivity#onBackupFinished}, like the picker-cancel path.
     */
    /**
     * A validated import ready for its preview dialog, or the refusal
     * message. Produced by {@link #prepareImport} off the main thread
     * (bugscan lane 2: SAF read + 8 MB parse + preview compute used to run
     * synchronously in onActivityResult — ANR on a slow/cloud provider).
     */
    static final class PreparedImport {
        final String message; // refusal, or null when preview is ready
        final JSONObject json;
        final BackupPreview.Preview preview;
        private PreparedImport(String message, JSONObject json, BackupPreview.Preview preview) {
            this.message = message;
            this.json = json;
            this.preview = preview;
        }
        static PreparedImport refused(String message) { return new PreparedImport(message, null, null); }
        static PreparedImport ready(JSONObject json, BackupPreview.Preview preview) {
            return new PreparedImport(null, json, preview);
        }
    }

    /** Background-safe: reads, parses, validates and previews. No UI. */
    static PreparedImport prepareImport(Activity a, PitchCraftStore store, Uri uri) {
        if (uri == null) return PreparedImport.refused(null);
        try {
            byte[] bytes = readAll(a, uri);
            if (bytes.length == 0) return PreparedImport.refused("That file is empty, so nothing was imported.");
            if (bytes.length > MAX_BYTES) return PreparedImport.refused("That file is too large to be a Trequo backup, so nothing was imported.");
            JSONObject json = parse(new String(bytes, "UTF-8"));
            if (json == null) return PreparedImport.refused("That file is not readable JSON, so nothing was imported.");
            String refusal = BackupPreview.refusalReason(json);
            if (refusal != null) return PreparedImport.refused(refusal);
            String versionRefusal = importVersionRefusal(json);
            if (versionRefusal != null) return PreparedImport.refused(versionRefusal);
            BackupPreview.Preview preview = BackupPreview.compute(
                    store.snapshotComplete().optJSONObject("data"), json);
            return PreparedImport.ready(json, preview);
        } catch (org.json.JSONException e) {
            return PreparedImport.refused("That file is not a Trequo backup, so nothing was imported.");
        } catch (Exception e) {
            return PreparedImport.refused("The backup was not imported: " + e.getMessage());
        }
    }

    /**
     * Main-thread only: the preview dialog. Confirm hands the validated JSON
     * to {@code apply} (the caller runs {@link #applyImport} in the
     * background and reports the result); cancel reports through
     * {@code cancelled}. Nothing is applied by showing the preview.
     */
    static void showImportPreview(Activity a, PreparedImport prepared,
                                  java.util.function.Consumer<JSONObject> apply,
                                  Runnable cancelled) {
        ActivityStage.confirmSheetDestructive(a, "Import this backup?",
                BackupPreview.describeText(prepared.preview, "This backup"),
                "Import and replace", "Cancel",
                () -> apply.accept(prepared.json), cancelled);
    }

    /**
     * Synchronous form kept for tests/direct callers: prepare + preview +
     * apply on the calling thread. Production picker results go through
     * MainActivity's background import queue instead — do not call this
     * from the main thread with a SAF uri.
     */
    static String read(Activity a, PitchCraftStore store, Uri uri) {
        if (uri == null) return null;
        PreparedImport prepared = prepareImport(a, store, uri);
        if (prepared.message != null) return prepared.message;
        showImportPreview(a, prepared, json -> {
            String message = applyImport(store, json);
            finish(a, message, message.startsWith("Backup imported"));
        }, () -> finish(a,
                "Import cancelled. Nothing on this device was changed.", false));
        return null;
    }

    /**
     * Import-side version gate. {@link BackupPreview#refusalReason} tolerates a legacy copy
     * with no version (a cloud snapshot from an older build), but {@link PitchCraftStore#restore}
     * cannot apply one: without this gate the import is offered, confirmed, and only then refused.
     */
    private static String importVersionRefusal(JSONObject json) {
        Object version = json.opt("version");
        if (json.isNull("version") || !(version instanceof Number)) {
            return "That file has no readable format version, so it is not a Trequo backup"
                    + " this build can import; nothing was imported.";
        }
        return null;
    }

    /** Applies a previewed, validated import: undo snapshot first, then replace. */
    static String applyImport(PitchCraftStore store, JSONObject json) {
        String refusal = BackupPreview.refusalReason(json);
        if (refusal != null) return refusal;
        String versionRefusal = importVersionRefusal(json);
        if (versionRefusal != null) return versionRefusal;
        try {
            if (!saveUndo(store, "import")) {
                return "The pre-import undo snapshot could not be saved, so nothing was imported.";
            }
            store.restore(json);
            BackupHealth.recordImport(store);
            return "Backup imported. Your earlier data on this device was replaced"
                    + (json.optBoolean("complete", false)
                            ? ", including Jugend D and player data."
                            : ". This older backup did not carry Jugend D/player data,"
                                    + " so that data on this device was kept.")
                    + " Undo is in Settings > Your data.";
        } catch (Exception e) {
            return "The backup was not imported: " + e.getMessage();
        }
    }

    private static void finish(Activity a, String message, boolean dataChanged) {
        if (a instanceof MainActivity) {
            if (dataChanged) TrequoTheme.load(new StoreKeyValue(((MainActivity) a).store));
            ((MainActivity) a).onBackupFinished(message, dataChanged);
        }
    }

    /**
     * Persists the current data as the undo snapshot for the restore that is about
     * to happen. Synchronous: returns false when the snapshot is not on disk, and
     * the caller must then refuse the restore rather than do it irreversibly.
     */
    static boolean saveUndo(PitchCraftStore store, String source) {
        try {
            boolean saved = store.putSync(KEY_UNDO, store.snapshotComplete().toString());
            if (saved) saved = store.putSync(KEY_UNDO_SOURCE, source);
            return saved;
        } catch (Exception e) {
            return false;
        }
    }

    static boolean canUndo(PitchCraftStore store) {
        String saved = store.get(KEY_UNDO, "");
        return saved != null && !saved.isEmpty();
    }

    /** What the saved undo snapshot precedes ("import" / "cloud restore"), for labels. */
    static String undoSource(PitchCraftStore store) {
        String source = store.get(KEY_UNDO_SOURCE, "");
        return source == null || source.isEmpty() ? "import" : source;
    }

    /** Puts back the data that was on the device before the last import or cloud restore. */
    static String undo(PitchCraftStore store) {
        String saved = store.get(KEY_UNDO, "");
        if (saved == null || saved.isEmpty()) return "There is no import or restore to undo.";
        String source = undoSource(store);
        try {
            JSONObject previous = new JSONObject(saved);
            store.restore(previous);
            store.removeSync(KEY_UNDO);
            store.removeSync(KEY_UNDO_SOURCE);
            return "Undone. Your data from before the last " + source + " is back.";
        } catch (Exception e) {
            return "The " + source + " could not be undone: " + e.getMessage();
        }
    }

    private static JSONObject parse(String text) {
        try {
            return new JSONObject(text);
        } catch (org.json.JSONException e) {
            return null;
        }
    }

    private static byte[] readAll(Activity a, Uri uri) throws Exception {
        try (InputStream in = a.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("The chosen file could not be opened.");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BYTES) break;
            }
            return out.toByteArray();
        }
    }

    /**
     * Routes the picker result synchronously; returns the message to show,
     * or null when the user cancelled. Kept for tests — MainActivity runs
     * picker IO on its background import queue (bugscan lane 2).
     */
    static String handle(Activity a, PitchCraftStore store, int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_EXPORT && requestCode != REQ_IMPORT) return null;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return null;
        Uri uri = data.getData();
        return requestCode == REQ_EXPORT ? write(a, store, uri) : read(a, store, uri);
    }
}
